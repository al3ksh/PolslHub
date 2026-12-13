package pl.polslhub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.app.ThemePreset
import pl.polslhub.model.MoodleInstance
import pl.polslhub.ui.components.UpdateDetailsDialog
import pl.polslhub.ui.screens.SettingsScreen
import pl.polslhub.ui.theme.PolslHubTheme
import pl.polslhub.update.ReleaseInfo
import pl.polslhub.update.UpdatePhase
import pl.polslhub.update.UpdateUiState
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class UpdateUiVisualQaRenderTest {
    private val notes = File("../CHANGELOG.md").takeIf { it.exists() }
        ?.readText()?.substringAfter("## 1.6.0")?.substringAfter("\n")?.substringBefore("\n## ")?.trim()
        ?: "- **Wolny dzień:** zamiast suchego napisu losowa ilustracja.\n- **Sprawdzanie w tle** co godzinę."

    private fun update(phase: UpdatePhase = UpdatePhase.Idle, details: Boolean = false) = UpdateUiState(
        supported = true,
        currentVersion = "1.5.3",
        available = ReleaseInfo("v1.6.0", "1.6.0", notes, "https://github.com/al3ksh/PolslHub/releases/tag/v1.6.0", emptyList()),
        showDetails = details,
        phase = phase,
    )

    private fun render(
        name: String, w: Int, h: Int, density: Float, preset: ThemePreset, wide: Boolean,
        upd: UpdateUiState, withSettings: Boolean = true, scrollToEnd: Boolean = false,
    ) {
        val dir = File("build/update-ui-qa").apply { mkdirs() }
        val state = PolslHubUiState(
            isUsosLoggedIn = true, usosUserDisplayName = "Jan Kowalski", themePreset = preset,
            moodleInstances = listOf(MoodleInstance(id = "i", slug = "aei", displayName = "Wydział AEI", baseUrl = "https://platforma.polsl.pl/aei", username = "jk")),
            update = upd,
        )
        val scene = ImageComposeScene(
            width = (w * density).toInt(), height = (h * density).toInt(),
            density = Density(density), coroutineContext = Dispatchers.Unconfined,
        ) {
            PolslHubTheme(preset, null, null) {
                Box(Modifier.fillMaxSize().background(pl.polslhub.ui.theme.presetBackgroundColor(preset))) {
                    if (withSettings) {
                        SettingsScreen(
                            state = state, isWide = wide,
                            contentBottomPadding = PaddingValues(bottom = if (wide) 24.dp else 88.dp),
                            onBack = if (wide) null else ({}),
                            onStartUsosLogin = {}, onLogoutUsos = {}, onSaveConsumerKeys = { _, _ -> },
                            onClearConsumerOverride = {}, onSelectPlan = {}, onDeletePlan = {}, onOpenAddPlan = {},
                            onOpenMoodleLogin = {}, onSyncMoodleInstance = {}, onLogoutMoodleInstance = {},
                            onOpenMailSetup = {}, onLogoutOutlook = {}, onOpenOutlookWeb = {}, onSelectTheme = {},
                            onSelectSyncIntervalDays = {}, onSyncAllNow = {}, onExportIcs = {},
                        )
                    }
                    UpdateDetailsDialog(upd, {}, {}, {}, {})
                }
            }
        }
        try {
            var t = 0L
            repeat(6) { scene.render(t); t += 100_000_000L }
            val png = scene.render(t).encodeToData(EncodedImageFormat.PNG)?.bytes
            assertTrue(png != null && png.isNotEmpty())
            File(dir, name).writeBytes(png)
        } finally { scene.close() }
    }

    @Test
    fun renderUpdateUi() {
        for ((tag, preset) in listOf("graphite" to ThemePreset.GRAPHITE, "light" to ThemePreset.LIGHT)) {
            render("desktop_settings_$tag.png", 1100, 2300, 1.25f, preset, true, update())
            render("phone_settings_$tag.png", 390, 2400, 2f, preset, false, update())
            render("desktop_dialog_$tag.png", 1100, 760, 1.25f, preset, true, update(details = true))
            render("phone_dialog_$tag.png", 390, 800, 2f, preset, false, update(details = true), withSettings = false)
        }
        render("desktop_settings_downloaded_graphite.png", 1100, 2300, 1.25f, ThemePreset.GRAPHITE, true,
            update(UpdatePhase.Downloaded("x")))
    }
}
