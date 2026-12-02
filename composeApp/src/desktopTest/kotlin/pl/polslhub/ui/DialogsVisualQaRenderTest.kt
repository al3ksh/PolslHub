package pl.polslhub.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.app.ThemePreset
import pl.polslhub.model.MoodleInstance
import pl.polslhub.ui.components.AboutAppDialog
import pl.polslhub.ui.screens.LogoutConfirmationDialog
import pl.polslhub.ui.screens.PendingLogout
import pl.polslhub.ui.screens.SettingsScreen
import pl.polslhub.ui.theme.PolslHubTheme
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class DialogsVisualQaRenderTest {

    @Test
    fun renderDialogsVisualQa() {
        val outputDirProp = System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")?.takeIf { it.isNotBlank() }
            ?: System.getProperty("polslhub.qa.screenshotDir")?.takeIf { it.isNotBlank() }
        val outputDir = outputDirProp?.let { File(it).apply { mkdirs() } }

        val sampleInstance = MoodleInstance(
            id = "inst-aei",
            slug = "aei",
            displayName = "Wydział Automatyki, Elektroniki i Informatyki",
            baseUrl = "https://platforma.polsl.pl/aei",
            username = "jkowalski",
        )
        val state = PolslHubUiState(
            isUsosLoggedIn = true,
            usosUserDisplayName = "Jan Kowalski",
            moodleInstances = listOf(sampleInstance),
            isOutlookLoggedIn = true,
            outlookEmail = "jan.kowalski@student.polsl.pl",
        )

        fun renderSnapshot(
            fileName: String,
            widthDp: Int,
            heightDp: Int,
            density: Float,
            preset: ThemePreset,
            isWide: Boolean,
            dialogOverlay: @androidx.compose.runtime.Composable () -> Unit,
        ) {
            val scene = ImageComposeScene(
                width = (widthDp * density).toInt(),
                height = (heightDp * density).toInt(),
                density = Density(density),
                coroutineContext = Dispatchers.Unconfined,
            ) {
                PolslHubTheme(preset, null, null) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        SettingsScreen(
                            state = state.copy(themePreset = preset),
                            isWide = isWide,
                            contentBottomPadding = PaddingValues(bottom = if (isWide) 24.dp else 88.dp),
                            onStartUsosLogin = {},
                            onLogoutUsos = {},
                            onSaveConsumerKeys = { _, _ -> },
                            onClearConsumerOverride = {},
                            onSelectPlan = {},
                            onDeletePlan = {},
                            onOpenAddPlan = {},
                            onOpenMoodleLogin = {},
                            onSyncMoodleInstance = {},
                            onLogoutMoodleInstance = {},
                            onOpenMailSetup = {},
                            onLogoutOutlook = {},
                            onOpenOutlookWeb = {},
                            onSelectTheme = {},
                            onSelectSyncIntervalDays = {},
                            onSyncAllNow = {},
                            onExportIcs = {},
                        )
                        dialogOverlay()
                    }
                }
            }
            try {
                var nanoTime = 0L
                repeat(4) {
                    scene.render(nanoTime)
                    nanoTime += 100_000_000L
                }
                val image = scene.render(nanoTime)
                val png = image.encodeToData(EncodedImageFormat.PNG)?.bytes
                assertTrue(png != null && png.isNotEmpty(), "PNG encoding failed for $fileName")
                if (outputDir != null) {
                    File(outputDir, fileName).writeBytes(png)
                }
            } finally {
                scene.close()
            }
        }

        renderSnapshot(
            fileName = "phone_logout_usos_dialog.png",
            widthDp = 412,
            heightDp = 915,
            density = 2f,
            preset = ThemePreset.OBSIDIAN,
            isWide = false,
        ) {
            LogoutConfirmationDialog(
                pendingLogout = PendingLogout.Usos,
                onDismiss = {},
                onConfirm = {},
            )
        }

        renderSnapshot(
            fileName = "desktop_logout_moodle_light.png",
            widthDp = 1220,
            heightDp = 820,
            density = 1.5f,
            preset = ThemePreset.LIGHT,
            isWide = true,
        ) {
            LogoutConfirmationDialog(
                pendingLogout = PendingLogout.Moodle(sampleInstance),
                onDismiss = {},
                onConfirm = {},
            )
        }

        renderSnapshot(
            fileName = "desktop_about_dialog.png",
            widthDp = 1220,
            heightDp = 820,
            density = 1.5f,
            preset = ThemePreset.OBSIDIAN,
            isWide = true,
        ) {
            AboutAppDialog(visible = true, onDismiss = {})
        }
    }
}
