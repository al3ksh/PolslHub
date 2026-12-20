package pl.polslhub.demo

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.App
import pl.polslhub.AppDestination
import pl.polslhub.app.AppContainer
import pl.polslhub.app.ThemePreset
import pl.polslhub.db.InMemoryDatabaseDriverFactory
import pl.polslhub.platform.FileSaver
import pl.polslhub.platform.LocalOAuthServerHandle
import pl.polslhub.platform.OAuthCallbackProvider
import pl.polslhub.platform.OAuthCallbackResult
import pl.polslhub.platform.PlatformBridge
import pl.polslhub.ui.GradesTab
import pl.polslhub.ui.PolslHubViewModel
import pl.polslhub.ui.ScheduleViewMode
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

private class RenderNoOpBridge : PlatformBridge, FileSaver {
    override fun openBrowser(url: String) = Unit
    override suspend fun exportIcs(filename: String, icsContent: String): Boolean = true
    override fun showNotification(title: String, body: String, notificationId: Int) = Unit
    override fun scheduleBackgroundSync(intervalHours: Long) = Unit
    override fun cancelBackgroundSync() = Unit
    override suspend fun saveAndOpenFile(filename: String, bytes: ByteArray, mimeType: String?): Boolean = true
}

private class RenderNoOpOAuth : OAuthCallbackProvider {
    override val supportsCallbackUri: Boolean = false
    override val defaultCallbackUri: String = "oob"
    override suspend fun startLocalCallbackServer(): LocalOAuthServerHandle? = null
    override val incomingCallbacks: Flow<OAuthCallbackResult> = emptyFlow()
}

class DemoModeRenderTest {

    @Test
    fun renderDemoScreensToPng() = runBlocking {
        val outputDirProp = System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")?.takeIf { it.isNotBlank() }
            ?: System.getProperty("polslhub.qa.screenshotDir")?.takeIf { it.isNotBlank() }
        val outputDir = outputDirProp?.let { File(it).apply { mkdirs() } }

        val prevProp = System.getProperty("POLSLHUB_DEMO")
        System.setProperty("POLSLHUB_DEMO", "1")
        val demoHttp = createDemoHttpClient()
        val bridge = DemoPlatformBridge(RenderNoOpBridge())
        val secrets = InMemorySecretStore()
        DemoDataSeeder.seedCredentials(secrets)

        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = secrets,
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = RenderNoOpOAuth(),
            customHttpClient = demoHttp,
            isDemoMode = true,
        )
        val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var viewModel: PolslHubViewModel? = null

        try {
            DemoDataSeeder.seedDatabase(container.database)
            container.notificationHistory.reload()
            container.setThemePreset(ThemePreset.OBSIDIAN)
            viewModel = PolslHubViewModel(
                container = container,
                externalScope = vmScope,
            )
            val vm = viewModel

            withTimeout(5_000L) {
                vm.uiState.first {
                    it.activePlanLessons.isNotEmpty() &&
                        it.usosGrades.isNotEmpty() &&
                        it.moodleCourses.isNotEmpty() &&
                        it.mailMessages.size == 15 &&
                        it.notes.isNotEmpty() &&
                        it.isUsosLoggedIn &&
                        it.isOutlookLoggedIn
                }
            }

            fun renderScreens(
                widthDp: Int,
                heightDp: Int,
                density: Float,
                steps: List<Pair<String, suspend () -> Unit>>,
            ) {
                val scene = ImageComposeScene(
                    width = (widthDp * density).toInt(),
                    height = (heightDp * density).toInt(),
                    density = Density(density),
                    coroutineContext = Dispatchers.Unconfined,
                )
                try {
                    scene.setContent {
                        App(
                            container = container,
                            viewModelOverride = vm,
                            onEnterDemoMode = {},
                            onExitDemoMode = {},
                        )
                    }
                    var nanoTime = 0L
                    for ((fileName, setup) in steps) {
                        runBlocking { setup() }
                        repeat(12) {
                            nanoTime += 40_000_000L
                            scene.render(nanoTime)
                        }
                        val image = scene.render(nanoTime + 40_000_000L)
                        val bytes = image.encodeToData(EncodedImageFormat.PNG)?.bytes
                        assertTrue(bytes != null && bytes.isNotEmpty(), "Failed to encode $fileName")
                        if (outputDir != null) {
                            File(outputDir, fileName).writeBytes(bytes)
                        }
                    }
                } finally {
                    scene.close()
                }
            }

            // Phone viewport (Schedule DAY + Onboarding with demo button)
            renderScreens(
                widthDp = 412,
                heightDp = 915,
                density = 2f,
                steps = listOf(
                    "01-schedule-day-phone.png" to {
                        vm.applyResponsiveDefaultScheduleMode(isWide = false)
                        vm.selectScheduleMode(ScheduleViewMode.DAY)
                        vm.selectDestination(AppDestination.TIMETABLE)
                    },
                    "12-onboarding-demo-phone.png" to {
                        vm.reopenOnboarding()
                    },
                ),
            )

            // Also render Onboarding when NOT in demo mode so we verify the "Tryb demo (dev)" entry button.
            val nonDemoHttp = createDemoHttpClient()
            val nonDemoContainer = AppContainer(
                driverFactory = InMemoryDatabaseDriverFactory(),
                secretStore = InMemorySecretStore(),
                platformBridge = bridge,
                fileSaver = bridge,
                oauthCallbackProvider = RenderNoOpOAuth(),
                customHttpClient = nonDemoHttp,
                isDemoMode = false,
            )
            nonDemoContainer.setDevOptionsUnlocked(true)
            val nonDemoScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val nonDemoVm = PolslHubViewModel(container = nonDemoContainer, externalScope = nonDemoScope)
            try {
                val scene = ImageComposeScene(
                    width = (412 * 2f).toInt(),
                    height = (915 * 2f).toInt(),
                    density = Density(2f),
                    coroutineContext = Dispatchers.Unconfined,
                )
                try {
                    nonDemoVm.reopenOnboarding()
                    scene.setContent {
                        App(
                            container = nonDemoContainer,
                            viewModelOverride = nonDemoVm,
                            onEnterDemoMode = {},
                            onExitDemoMode = {},
                        )
                    }
                    var t = 0L
                    repeat(12) {
                        t += 40_000_000L
                        scene.render(t)
                    }
                    val img = scene.render(t + 40_000_000L)
                    val bytes = img.encodeToData(EncodedImageFormat.PNG)?.bytes
                    assertTrue(bytes != null && bytes.isNotEmpty(), "Failed to encode 12-onboarding-entry-phone.png")
                    if (outputDir != null) {
                        File(outputDir, "12-onboarding-entry-phone.png").writeBytes(bytes)
                    }
                } finally {
                    scene.close()
                }
            } finally {
                nonDemoVm.close()
                nonDemoScope.cancel()
                nonDemoContainer.close()
                nonDemoHttp.close()
            }

            // Desktop viewport (all main demo screens)
            renderScreens(
                widthDp = 1220,
                heightDp = 820,
                density = 1.5f,
                steps = listOf(
                    "02-schedule-week-desktop.png" to {
                        vm.completeOnboarding()
                        vm.applyResponsiveDefaultScheduleMode(isWide = true)
                        vm.selectScheduleMode(ScheduleViewMode.WEEK)
                        vm.selectDestination(AppDestination.TIMETABLE)
                    },
                    "03-grades-usos.png" to {
                        vm.selectDestination(AppDestination.GRADES)
                        vm.selectGradesTab(GradesTab.USOS)
                    },
                    "04-grades-tests.png" to {
                        vm.selectDestination(AppDestination.GRADES)
                        vm.selectGradesTab(GradesTab.TESTS)
                    },
                    "05-grades-moodle.png" to {
                        vm.selectDestination(AppDestination.GRADES)
                        vm.selectGradesTab(GradesTab.MOODLE)
                    },
                    "06-courses.png" to {
                        vm.selectDestination(AppDestination.COURSES)
                        vm.selectCourse(vm.uiState.value.moodleCourses.firstOrNull())
                    },
                    "07-deadlines.png" to {
                        vm.selectDestination(AppDestination.DEADLINES)
                    },
                    "08-notes.png" to {
                        vm.selectDestination(AppDestination.NOTES)
                        vm.selectNote(null)
                    },
                    "09-notifications.png" to {
                        vm.selectDestination(AppDestination.CHANGES)
                    },
                    "10-mail.png" to {
                        vm.selectDestination(AppDestination.MAIL)
                        vm.selectMailMessage(vm.uiState.value.mailMessages.firstOrNull())
                    },
                    "11-settings-demo.png" to {
                        vm.selectDestination(AppDestination.SETTINGS)
                    },
                ),
            )

            // Tall viewport to capture the bottom Settings -> Zaawansowane section without manual scrolling.
            renderScreens(
                widthDp = 1220,
                heightDp = 2800,
                density = 1f,
                steps = listOf(
                    "11b-settings-advanced-demo.png" to {
                        vm.selectDestination(AppDestination.SETTINGS)
                    },
                ),
            )
        } finally {
            viewModel?.close()
            vmScope.cancel()
            container.close()
            demoHttp.close()
            if (prevProp == null) {
                System.clearProperty("POLSLHUB_DEMO")
            } else {
                System.setProperty("POLSLHUB_DEMO", prevProp)
            }
        }
    }
}
