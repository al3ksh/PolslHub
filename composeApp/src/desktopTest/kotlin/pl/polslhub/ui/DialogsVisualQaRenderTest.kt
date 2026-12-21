package pl.polslhub.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.app.ThemeAccent
import pl.polslhub.app.ThemeMode
import pl.polslhub.app.ThemePreset
import pl.polslhub.model.MoodleAssignment
import pl.polslhub.model.MoodleAssignmentSource
import pl.polslhub.model.MoodleInstance
import pl.polslhub.model.Plan
import pl.polslhub.model.PlanKind
import pl.polslhub.model.StudentNote
import pl.polslhub.platform.AppIconVariant
import pl.polslhub.ui.components.AboutAppDialog
import pl.polslhub.ui.components.AssignmentDetailDialog
import pl.polslhub.ui.components.GlassDialog
import pl.polslhub.ui.components.OverlaySheetBody
import pl.polslhub.ui.components.UpdateDetailsDialog
import pl.polslhub.ui.screens.AppearanceContent
import pl.polslhub.ui.screens.DeletePlanConfirmationDialog
import pl.polslhub.ui.screens.LogoutConfirmationDialog
import pl.polslhub.ui.screens.NotesScreen
import pl.polslhub.ui.screens.PendingLogout
import pl.polslhub.ui.screens.SettingsScreen
import pl.polslhub.ui.theme.PolslHubTheme
import pl.polslhub.update.ReleaseInfo
import pl.polslhub.update.UpdateUiState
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
            fileName = "desktop_delete_plan_dialog.png",
            widthDp = 1220,
            heightDp = 820,
            density = 1.5f,
            preset = ThemePreset.OBSIDIAN,
            isWide = true,
        ) {
            DeletePlanConfirmationDialog(
                plan = Plan(
                    id = "lecturer:108",
                    name = "dr hab. inż. Marek Nowak",
                    kind = PlanKind.LECTURER,
                    source = "108",
                    isActive = false,
                ),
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

        renderSnapshot(
            fileName = "desktop_update_details_dialog.png",
            widthDp = 1220,
            heightDp = 820,
            density = 1.5f,
            preset = ThemePreset.OBSIDIAN,
            isWide = true,
        ) {
            UpdateDetailsDialog(
                state = UpdateUiState(
                    supported = true,
                    currentVersion = "1.5.1",
                    available = ReleaseInfo(
                        tag = "v1.6.0",
                        version = "1.6.0",
                        notes = "• Płynne animacje otwierania i zamykania okien dialogowych\n• Potwierdzenie wylogowania",
                        htmlUrl = "https://github.com/al3ksh/PolslHub/releases/tag/v1.6.0",
                        assets = emptyList(),
                    ),
                    showDetails = true,
                ),
                onDismiss = {},
                onDownload = {},
                onInstall = {},
                onSkip = {},
            )
        }

        renderSnapshot(
            fileName = "phone_assignment_detail_dialog.png",
            widthDp = 412,
            heightDp = 915,
            density = 2f,
            preset = ThemePreset.LIGHT,
            isWide = false,
        ) {
            AssignmentDetailDialog(
                assignment = MoodleAssignment(
                    id = "a1",
                    instanceId = "inst-aei",
                    courseId = 1L,
                    courseName = "Algorytmy i Struktury Danych",
                    name = "Lista zadań 3 – Grafy",
                    description = "Zaimplementuj BFS, DFS oraz algorytm Dijkstry i oddaj raport w PDF.",
                    dueEpochMs = 1_800_000_000_000L,
                    submitted = false,
                    source = MoodleAssignmentSource.ASSIGN,
                    fetchedAtEpochMs = 1_799_000_000_000L,
                ),
                instanceDisplayName = "AEI",
                onDismiss = {},
                onOpenUrl = {},
            )
        }

        val sampleNote = StudentNote(
            id = "n1",
            title = "Kolokwium z Algorytmów",
            body = "Termin 12.12, sala 4001. Powtórzyć grafy, drzewa BST i złożoność.",
            courseName = "Algorytmy i Struktury Danych",
            pinned = true,
            updatedAtEpochMs = 1_799_000_000_000L,
        )
        fun renderNotesSnapshot(fileName: String, widthDp: Int, heightDp: Int, density: Float, isWide: Boolean) {
            val scene = ImageComposeScene(
                width = (widthDp * density).toInt(),
                height = (heightDp * density).toInt(),
                density = Density(density),
                coroutineContext = Dispatchers.Unconfined,
            ) {
                PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        NotesScreen(
                            state = PolslHubUiState(
                                themePreset = ThemePreset.OBSIDIAN,
                                notes = listOf(sampleNote),
                                selectedNoteId = "n1",
                            ),
                            isWide = isWide,
                            contentBottomPadding = PaddingValues(bottom = if (isWide) 24.dp else 88.dp),
                            onSelectNote = {},
                            onSaveNote = { _, _, _, _, _, _, _ -> },
                            onTogglePin = {},
                            onDeleteNote = {},
                            onSyncNow = {},
                        )
                    }
                }
            }
            try {
                var nanoTime = 0L
                repeat(4) {
                    scene.render(nanoTime)
                    nanoTime += 100_000_000L
                }
                val png = scene.render(nanoTime).encodeToData(EncodedImageFormat.PNG)?.bytes
                assertTrue(png != null && png.isNotEmpty(), "PNG encoding failed for $fileName")
                outputDir?.let { File(it, fileName).writeBytes(png) }
            } finally {
                scene.close()
            }
        }
        renderNotesSnapshot("phone_note_editor_dialog.png", 412, 915, 2f, isWide = false)
        renderNotesSnapshot("desktop_note_editor_dialog.png", 1220, 820, 1.5f, isWide = true)

        renderSnapshot(
            fileName = "desktop_appearance_dialog_peach.png",
            widthDp = 1220,
            heightDp = 820,
            density = 1.5f,
            preset = ThemePreset.OBSIDIAN,
            isWide = true,
        ) {
            GlassDialog(visible = true, onDismissRequest = {}, title = "Wygląd") {
                AppearanceContent(
                    selectedMode = ThemeMode.SYSTEM,
                    selectedAccent = ThemeAccent.ORANGE,
                    onSelectMode = {},
                    onSelectAccent = {},
                    onIconChanged = {},
                    initialSelectedIcon = AppIconVariant.DEFAULT,
                )
            }
        }

        listOf(360 to "phone_appearance_sheet_360_peach.png", 412 to "phone_appearance_sheet_412_peach.png").forEach { (w, name) ->
            renderSnapshot(
                fileName = name,
                widthDp = w,
                heightDp = 915,
                density = 2f,
                preset = ThemePreset.OBSIDIAN,
                isWide = false,
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    OverlaySheetBody {
                        Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp)) {
                            AppearanceContent(
                                selectedMode = ThemeMode.SYSTEM,
                                selectedAccent = ThemeAccent.ORANGE,
                                onSelectMode = {},
                                onSelectAccent = {},
                                onIconChanged = {},
                                initialSelectedIcon = AppIconVariant.DEFAULT,
                            )
                        }
                    }
                }
            }
        }
    }
}
