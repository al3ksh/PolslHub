package pl.polslhub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.App
import pl.polslhub.AppDestination
import pl.polslhub.app.AppContainer
import pl.polslhub.app.ThemeAccent
import pl.polslhub.app.ThemeMode
import pl.polslhub.app.ThemePreset
import pl.polslhub.db.InMemoryDatabaseDriverFactory
import pl.polslhub.model.PlanKind
import pl.polslhub.platform.AppIconVariant
import pl.polslhub.platform.FileSaver
import pl.polslhub.platform.LocalOAuthServerHandle
import pl.polslhub.platform.OAuthCallbackProvider
import pl.polslhub.platform.OAuthCallbackResult
import pl.polslhub.platform.PlatformBridge
import pl.polslhub.platform.SecretStore
import pl.polslhub.ui.components.GlassDialog
import pl.polslhub.ui.components.GlassIconButton
import pl.polslhub.ui.screens.AppIconPickerRow
import pl.polslhub.ui.screens.AppearanceContent
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.PolslHubTheme
import pl.polslhub.ui.theme.presetBackgroundColor
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.usos.UsosOAuthClient
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class Look18VisualQaRenderTest {

    private class MemorySecrets : SecretStore {
        private val map = mutableMapOf<String, String>()
        override suspend fun get(key: String): String? = map[key]
        override suspend fun put(key: String, value: String) { map[key] = value }
        override suspend fun delete(key: String) { map.remove(key) }
        override suspend fun clearAll() { map.clear() }
    }

    private class StubBridge : PlatformBridge, FileSaver {
        override fun openBrowser(url: String) = Unit
        override suspend fun exportIcs(filename: String, icsContent: String): Boolean = true
        override fun showNotification(title: String, body: String, notificationId: Int) = Unit
        override fun scheduleBackgroundSync(intervalHours: Long) = Unit
        override fun cancelBackgroundSync() = Unit
        override suspend fun saveAndOpenFile(filename: String, bytes: ByteArray, mimeType: String?): Boolean = true
    }

    private class StubOAuth : OAuthCallbackProvider {
        override val supportsCallbackUri: Boolean = false
        override val defaultCallbackUri: String = "oob"
        override suspend fun startLocalCallbackServer(): LocalOAuthServerHandle? = null
        override val incomingCallbacks: Flow<OAuthCallbackResult> = emptyFlow()
    }

    private fun saveScene(
        dir: File,
        fileName: String,
        widthDp: Int,
        heightDp: Int,
        density: Float,
        content: @androidx.compose.runtime.Composable () -> Unit,
    ) {
        val scene = ImageComposeScene(
            width = (widthDp * density).toInt(),
            height = (heightDp * density).toInt(),
            density = Density(density),
            coroutineContext = Dispatchers.Unconfined,
            content = content,
        )
        try {
            var t = 0L
            repeat(4) {
                scene.render(t)
                t += 200_000_000L
            }
            val bytes = scene.render(t).encodeToData(EncodedImageFormat.PNG)?.bytes
            assertTrue(bytes != null && bytes.isNotEmpty(), "Failed to encode $fileName")
            File(dir, fileName).writeBytes(bytes)
        } finally {
            scene.close()
        }
    }

    @Test
    fun renderLook18VerificationShots() = runBlocking {
        val dirPath = System.getProperty("polslhub.qa.screenshotDir")?.takeIf { it.isNotBlank() }
            ?: System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")?.takeIf { it.isNotBlank() }
            ?: return@runBlocking
        val dir = File(dirPath).apply { mkdirs() }

        // 1. Wygląd (Blue, Mono, Green in dark & light) + desktop dialog
        for (preset in listOf(ThemePreset.OBSIDIAN, ThemePreset.LIGHT)) {
            val modeTag = if (preset.isLight) "light" else "dark"
            val mode = if (preset.isLight) ThemeMode.LIGHT else ThemeMode.DARK
            for (accent in listOf(ThemeAccent.BLUE, ThemeAccent.MONO, ThemeAccent.GREEN)) {
                saveScene(dir, "wyglad_${modeTag}_${accent.dbValue}.png", 390, 760, 2f) {
                    PolslHubTheme(preset = preset, backdropHazeState = null, chromeHazeState = null, accent = accent) {
                        val c = LocalPolslColors.current
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(presetBackgroundColor(preset))
                                .padding(horizontal = 16.dp, vertical = 22.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Wygląd",
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        color = c.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 26.sp,
                                    ),
                                )
                                GlassIconButton(
                                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = "Wróć",
                                    onClick = {},
                                    size = 38.dp,
                                )
                            }
                            val shownMode = if (preset.isLight) ThemeMode.LIGHT else ThemeMode.DARK
                            AppearanceContent(
                                selectedMode = ThemeMode.SYSTEM,
                                selectedAccent = accent,
                                onSelectMode = {},
                                onSelectAccent = {},
                                initialSelectedIcon = AppIconVariant.DEFAULT,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(c.accent)
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Synchronizuj teraz",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = c.onAccent,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            // 2. Icon picker close-up
            saveScene(dir, "icon_picker_${modeTag}.png", 380, 175, 2f) {
                PolslHubTheme(preset = preset, backdropHazeState = null, chromeHazeState = null, accent = ThemeAccent.BLUE) {
                    val c = LocalPolslColors.current
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(presetBackgroundColor(preset))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(c.surfaceCard)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Ikona aplikacji",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = c.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                            AppIconPickerRow(initialSelected = AppIconVariant.DEFAULT)
                        }
                    }
                }
            }
        }

        // Desktop dialog shot
        saveScene(dir, "desktop_wyglad_dark_blue.png", 920, 680, 1.25f) {
            PolslHubTheme(preset = ThemePreset.OBSIDIAN, backdropHazeState = null, chromeHazeState = null, accent = ThemeAccent.BLUE) {
                Box(modifier = Modifier.fillMaxSize().background(presetBackgroundColor(ThemePreset.OBSIDIAN))) {
                    GlassDialog(visible = true, onDismissRequest = {}, title = "Wygląd") {
                        AppearanceContent(
                            selectedMode = ThemeMode.SYSTEM,
                            selectedAccent = ThemeAccent.BLUE,
                            onSelectMode = {},
                            onSelectAccent = {},
                            initialSelectedIcon = AppIconVariant.DEFAULT,
                        )
                    }
                }
            }
        }

        // 3. Plan & Grades in both modes with Blue, Mono, Orange
        val mockHttp = HttpClient(MockEngine) {
            expectSuccess = false
            engine { addHandler { respond("{}", HttpStatusCode.OK) } }
        }
        val secrets = MemorySecrets().apply {
            put(UsosOAuthClient.KEY_ACCESS_TOKEN, "qa-token")
            put(UsosOAuthClient.KEY_ACCESS_SECRET, "qa-secret")
        }
        val bridge = StubBridge()
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = secrets,
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = StubOAuth(),
            customHttpClient = mockHttp,
        )
        val nowMs = DateTimeFormatters.nowMs()
        val today = DateTimeFormatters.today(nowMs)
        fun at(hour: Int, minute: Int) =
            today.atTime(hour, minute, 0).toInstant(DateTimeFormatters.WARSAW_TZ).toEpochMilliseconds()

        try {
            val db = container.database
            db.planQueries.upsertPlan("me", "Mój plan", PlanKind.ME.dbValue, "me", 1L, nowMs - 600_000L)
            db.planQueries.upsertLesson("l1", "me", "INF-1", "Algorytmy i Struktury Danych", "Wykład", 1L, at(10, 15), at(11, 45), "102", "AEiI", "dr Marek Nowak", "u1", nowMs)
            db.planQueries.upsertLesson("l2", "me", "INF-2", "Bazy Danych", "Laboratorium", 2L, at(12, 15), at(13, 45), "412", "AEiI", "dr Anna Kowalczyk", "u2", nowMs)
            db.planQueries.upsertLesson("l3", "me", "INF-3", "Inżynieria Oprogramowania", "Projekt", 2L, at(14, 15), at(15, 45), "314", "AEiI", "dr Piotr Wiśniewski", "u3", nowMs)
            db.usosGradeQueries.upsertUsosGrade("g1", "2026/2027-Z", "Semestr zimowy 2026/2027", "INF-1", "Algorytmy i Struktury Danych", 1L, "5.0", "bardzo dobry", 1L, null, "2026-12-10", 1L, nowMs, 5.0)
            db.usosGradeQueries.upsertUsosGrade("g2", "2026/2027-Z", "Semestr zimowy 2026/2027", "INF-2", "Bazy Danych", 1L, "4.5", "dobry plus", 1L, null, "2026-12-08", 0L, nowMs, 4.0)
            db.usosGradeQueries.upsertUsosGrade("g3", "2025/2026-L", "Semestr letni 2025/2026", "INF-3", "Architektura Komputerów", 1L, "4.0", "dobry", 1L, null, "2026-06-22", 0L, nowMs, 4.0)

            val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val vm = PolslHubViewModel(container = container, clockMillis = { nowMs }, externalScope = vmScope)
            try {
                vm.completeOnboarding()
                vm.selectScheduleMode(ScheduleViewMode.DAY)
                withTimeout(3_000L) {
                    vm.uiState.first { it.activePlanLessons.size == 3 && it.usosGrades.size == 3 }
                }

                for (preset in listOf(ThemePreset.OBSIDIAN, ThemePreset.LIGHT)) {
                    val modeTag = if (preset.isLight) "light" else "dark"
                    for (accent in listOf(ThemeAccent.BLUE, ThemeAccent.MONO, ThemeAccent.ORANGE)) {
                        vm.setThemePreset(preset)
                        vm.setThemeAccent(accent)
                        vm.selectDestination(AppDestination.TIMETABLE)
                        saveScene(dir, "plan_${modeTag}_${accent.dbValue}.png", 390, 820, 2f) {
                            App(container = container, viewModelOverride = vm)
                        }
                        vm.selectDestination(AppDestination.GRADES)
                        saveScene(dir, "grades_${modeTag}_${accent.dbValue}.png", 390, 820, 2f) {
                            App(container = container, viewModelOverride = vm)
                        }
                    }
                }
            } finally {
                vm.close()
                vmScope.cancel()
            }
        } finally {
            container.close()
            mockHttp.close()
        }
    }
}
