import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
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
        val consumerSecret = props.getProperty("USOS_CONSUMER_SECRET", "").trim()

        val targetFile = outputDir.file("pl/polslhub/config/UsosBuildConfig.kt").get().asFile
        targetFile.parentFile.mkdirs()
        targetFile.writeText(
            """
            |package pl.polslhub.config
            |
            |/**
            | * Generated from local.properties at build time.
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
    outputDir.set(layout.buildDirectory.dir("generated/usosConfig/kotlin"))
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
            implementation(libs.androidx.glance.appwidget)
            implementation(libs.androidx.glance.material3)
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
            }
        }
        val desktopTest by getting {
            dependencies {
                implementation(kotlin("test"))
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
        versionCode = 1
        versionName = "1.0.0"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Local perf testing only: ./gradlew :composeApp:assembleRelease -Ppolslhub.debugSignRelease=true
            if (providers.gradleProperty("polslhub.debugSignRelease").orNull == "true") {
                signingConfig = signingConfigs.getByName("debug")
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
        jvmArgs += listOf("-Xms256m", "-XX:+UseG1GC", "-XX:MaxGCPauseMillis=15", "-XX:-UsePerfData")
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
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            packageName = "PolslHub"
            packageVersion = "1.0.0"
            windows {
                iconFile.set(project.file("src/desktopMain/resources/polslhub.ico"))
            }
        }
    }
}
