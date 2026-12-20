import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
}

abstract class GenerateUsosConfigTask : DefaultTask() {
    @get:InputFile
    @get:Optional
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val localPropertiesFile: RegularFileProperty

    @get:Input
    @get:Optional
    abstract val envConsumerKey: Property<String>

    @get:Input
    @get:Optional
    abstract val envConsumerSecret: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val props = Properties()
        val propFile = localPropertiesFile.orNull?.asFile
        if (propFile != null && propFile.isFile) {
            propFile.inputStream().use { props.load(it) }
        }

        val consumerKey = props.getProperty("USOS_CONSUMER_KEY", "").trim()
            .ifEmpty { envConsumerKey.orNull.orEmpty().trim() }
        val consumerSecret = props.getProperty("USOS_CONSUMER_SECRET", "").trim()
            .ifEmpty { envConsumerSecret.orNull.orEmpty().trim() }

        val targetFile = outputDir.file("pl/polslhub/config/UsosBuildConfig.kt").get().asFile
        targetFile.parentFile.mkdirs()
        targetFile.writeText(
            """
            |package pl.polslhub.config
            |
            |/**
            | * Generated from local.properties or CI environment variables at build time.
            | * Never log or commit secret values.
            | */
            |object UsosBuildConfig {
            |    const val CONSUMER_KEY: String = "${escapeKotlinString(consumerKey)}"
            |    const val CONSUMER_SECRET: String = "${escapeKotlinString(consumerSecret)}"
            |}
            |""".trimMargin(),
            Charsets.UTF_8,
        )
    }

    private fun escapeKotlinString(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '$' -> append("\\$")
                else -> append(ch)
            }
        }
    }
}

val generateUsosConfig = tasks.register<GenerateUsosConfigTask>("generateUsosConfig") {
    val localProps = rootProject.layout.projectDirectory.file("local.properties")
    if (localProps.asFile.exists()) {
        localPropertiesFile.set(localProps)
    }
    envConsumerKey.set(providers.environmentVariable("USOS_CONSUMER_KEY"))
    envConsumerSecret.set(providers.environmentVariable("USOS_CONSUMER_SECRET"))
    outputDir.set(layout.buildDirectory.dir("generated/usosConfig/kotlin"))
}

// Single version source: -Ppolslhub.version=X.Y.Z (release CI passes the git tag without the leading "v").
val appVersion: String = providers.gradleProperty("polslhub.version").orNull?.trim()?.removePrefix("v")
    ?.takeIf { Regex("""\d+\.\d+\.\d+""").matches(it) }
    ?: "1.0.0"
val appVersionCode: Int = appVersion.split(".").map { it.toInt() }.let { (major, minor, patch) ->
    major * 10000 + minor * 100 + patch
}

abstract class GenerateAppVersionTask : DefaultTask() {
    @get:Input
    abstract val version: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val targetFile = outputDir.file("pl/polslhub/config/AppBuildConfig.kt").get().asFile
        targetFile.parentFile.mkdirs()
        targetFile.writeText(
            """
            |package pl.polslhub.config
            |
            |/** Generated at build time from the polslhub.version Gradle property. */
            |object AppBuildConfig {
            |    const val VERSION: String = "${version.get()}"
            |}
            |""".trimMargin(),
            Charsets.UTF_8,
        )
    }
}

val generateAppVersion = tasks.register<GenerateAppVersionTask>("generateAppVersion") {
    version.set(appVersion)
    outputDir.set(layout.buildDirectory.dir("generated/appVersion/kotlin"))
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    sourceSets {
        commonMain {
            kotlin.srcDir(generateUsosConfig.flatMap { it.outputDir })
            kotlin.srcDir(generateAppVersion.flatMap { it.outputDir })
            dependencies {
                implementation(projects.sharedDb)
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
                implementation(compose.ui)
                implementation(compose.components.resources)
                implementation(compose.materialIconsExtended)
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.kotlinx.datetime)
                implementation(libs.ktor.client.core)
                implementation(libs.ktor.client.content.negotiation)
                implementation(libs.ktor.serialization.kotlinx.json)
                implementation(libs.haze)
            }
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.browser)
            implementation("androidx.profileinstaller:profileinstaller:1.4.1")
            implementation(libs.androidx.work.runtime.ktx)
            implementation(libs.androidx.datastore.preferences)
            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.ktor.client.okhttp)
        }
        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.kotlinx.coroutines.swing)
                implementation(libs.ktor.client.okhttp)
                implementation(libs.java.keyring)
                implementation(libs.jna.platform)
                implementation(libs.pdfbox)
                implementation("ca.weblite:webview:1.16.0")
            }
        }
        val desktopTest by getting {
            dependencies {
                implementation(kotlin("test"))
                @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
                implementation(compose.uiTest)
            }
        }
    }
}

android {
    namespace = "pl.polslhub"
    compileSdk = 35

    defaultConfig {
        applicationId = "pl.polslhub"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersion
    }

    // Release signing: CI passes the keystore through env vars (see docs/RELEASING.md). Nothing is committed.
    val releaseKeystorePath = System.getenv("POLSLHUB_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
    signingConfigs {
        if (releaseKeystorePath != null) {
            create("release") {
                storeFile = file(releaseKeystorePath)
                storePassword = System.getenv("POLSLHUB_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("POLSLHUB_KEY_ALIAS")
                keyPassword = System.getenv("POLSLHUB_KEY_PASSWORD")
            }
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Local perf testing only: ./gradlew :composeApp:assembleRelease -Ppolslhub.debugSignRelease=true
            if (providers.gradleProperty("polslhub.debugSignRelease").orNull == "true") {
                signingConfig = signingConfigs.getByName("debug")
            } else if (releaseKeystorePath != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

compose.desktop {
    application {
        mainClass = "pl.polslhub.MainKt"
        // Desktop frame-pacing: pre-size the heap so G1 does not resize/stop-the-world during the first transitions,
        // and keep GC pauses well under a 60 Hz frame. Skiko render API is NOT forced (default Direct3D on Windows);
        // override at runtime with -Dskiko.renderApi=OPENGL|SOFTWARE_FAST if a driver misbehaves.
        jvmArgs += listOf("-Dsun.awt.noerasebackground=true", "-Dsun.awt.erasebackgroundonresize=false", "-Xms256m", "-XX:+UseG1GC", "-XX:MaxGCPauseMillis=15", "-XX:-UsePerfData")
        // Touchpad pager diagnostics: env POLSLHUB_TOUCHPAD_LOG=1 (inherited by the forked JVM) or -Ppolslhub.touchpadLog=1.
        if (providers.gradleProperty("polslhub.touchpadLog").orNull == "1") {
            jvmArgs += "-DPOLSLHUB_TOUCHPAD_LOG=1"
        }
        // Developer demo mode: env POLSLHUB_DEMO=1 (inherited by the forked JVM) or -Ppolslhub.demo=1.
        // Packaged desktop builds ignore this flag at runtime (jpackage.app-path check).
        if (providers.gradleProperty("polslhub.demo").orNull == "1") {
            jvmArgs += "-DPOLSLHUB_DEMO=1"
        }
        val jpackageJavaHome = providers.gradleProperty("polslhub.jpackage.javaHome")
            .orElse(providers.environmentVariable("JPACKAGE_JAVA_HOME"))
            .orNull
        if (!jpackageJavaHome.isNullOrBlank()) {
            javaHome = jpackageJavaHome
        }
        nativeDistributions {
            modules(
                "java.sql",
                "jdk.httpserver",
                "java.naming",
                "jdk.crypto.ec",
                "java.management",
            )
            targetFormats(TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Deb)
            packageName = "PolslHub"
            packageVersion = appVersion
            windows {
                iconFile.set(project.file("src/desktopMain/resources/polslhub.ico"))
                // Fixed UUID: lets a newer MSI upgrade (replace) the installed version. Never change it.
                upgradeUuid = "a7d6abb9-46dd-4f5a-a555-78d78f249c38"
                menu = true
                menuGroup = "PolslHub"
                shortcut = true
                dirChooser = true
            }
            linux {
                packageName = "polslhub"
                debMaintainer = "al3ksh@users.noreply.github.com"
                appCategory = "Education"
                shortcut = true
            }
        }
    }
}
