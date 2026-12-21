package pl.polslhub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.app.ThemePreset
import pl.polslhub.model.Lesson
import pl.polslhub.model.MoodleInstance
import pl.polslhub.model.Plan
import pl.polslhub.model.PlanKind
import pl.polslhub.notes.NotesSyncConfig
import pl.polslhub.notes.NotesSyncMode
import pl.polslhub.platform.NotificationPreferences
import pl.polslhub.ui.components.AboutAppDialog
import pl.polslhub.ui.components.ApiKeysDialog
import pl.polslhub.ui.components.GlassIconButton
import pl.polslhub.ui.screens.DeletePlanConfirmationDialog
import pl.polslhub.ui.screens.LogoutConfirmationDialog
import pl.polslhub.ui.screens.PendingLogout
import pl.polslhub.ui.screens.SettingsActionLinkRow
import pl.polslhub.ui.screens.SettingsActionSpec
import pl.polslhub.ui.screens.SettingsItemActionsSheet
import pl.polslhub.ui.screens.SettingsOptionSheet
import pl.polslhub.ui.screens.SettingsScreen
import pl.polslhub.ui.theme.LocalCompactTopEndReserve
import pl.polslhub.ui.theme.PolslHubTheme
import pl.polslhub.ui.theme.presetBackgroundColor
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.update.ReleaseInfo
import pl.polslhub.update.UpdateUiState
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SettingsVisualQaRenderTest {

    private fun sampleState(preset: ThemePreset, nowMs: Long): PolslHubUiState {
        val aei = MoodleInstance(
            id = "inst-aei",
            slug = "aei",
            displayName = "Automatyka, Elektronika i Informatyka",
            baseUrl = "https://platforma.polsl.pl/aei",
            username = "jkowalski",
            fullName = "Jan Kowalski",
            lastSyncedAtEpochMs = nowMs - 15 * 60_000L,
        )
        val sjo = MoodleInstance(
            id = "inst-sjo",
            slug = "sjo",
            displayName = "Studium Języków Obcych",
            baseUrl = "https://platforma.polsl.pl/sjo",
            username = "jkowalski",
            fullName = "Jan Kowalski",
            lastSyncedAtEpochMs = nowMs - 30 * 60_000L,
        )
        val sampleLesson = Lesson(
            id = "l1",
            planId = "me",
            courseName = "Bazy danych",
            classType = "WYK",
            startEpochMs = nowMs + 3_600_000L,
            endEpochMs = nowMs + 9_000_000L,
            room = "428",
            building = "MS",
            lecturers = "dr Kowalski",
            fetchedAtEpochMs = nowMs,
        )
        return PolslHubUiState(
            themePreset = preset,
            isUsosLoggedIn = true,
            usosUserDisplayName = "Jan Kowalski",
            lastManualSyncAtEpochMs = nowMs - 15 * 60_000L,
            lastLightSyncAtEpochMs = nowMs - 15 * 60_000L,
            lastFullSyncAtEpochMs = nowMs - 6 * 3_600_000L,
            moodleInstances = listOf(aei, sjo),
            isOutlookLoggedIn = true,
            outlookEmail = "jan.kowalski@student.polsl.pl",
            plans = listOf(
                Plan("me", "Mój plan", PlanKind.ME, "me", isActive = true, lastSyncedAtEpochMs = nowMs - 15 * 60_000L),
                Plan("lecturer:108", "dr hab. inż. Marek Nowak", PlanKind.LECTURER, "108", isActive = false, lastSyncedAtEpochMs = nowMs - 2 * 3_600_000L),
            ),
            activePlanLessons = listOf(sampleLesson),
            notificationPreferences = NotificationPreferences(
                planChangesEnabled = true,
                gradesEnabled = true,
                testsEnabled = true,
                mailEnabled = false,
                deadlinesEnabled = true,
                deadlineLeadHours = 24,
                lessonReminderMinutes = 15,
                quietHoursEnabled = true,
                quietHoursStart = 22,
                quietHoursEnd = 7,
            ),
            syncIntervalDays = 3,
            notesSyncConfig = NotesSyncConfig(NotesSyncMode.DISABLED, "", false),
            hasConsumerCredentials = true,
            autostartSupported = true,
            autostartAvailable = true,
            update = UpdateUiState(supported = true, currentVersion = "1.7.0"),
        )
    }

    @Composable
    private fun HostedSettings(
        state: PolslHubUiState,
        isWide: Boolean,
        category: SettingsCategory?,
        overlay: @Composable () -> Unit = {},
    ) {
        PolslHubTheme(state.themePreset, null, null) {
            CompositionLocalProvider(LocalCompactTopEndReserve provides if (isWide) 0.dp else 46.dp) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(presetBackgroundColor(state.themePreset)),
                ) {
                    SettingsScreen(
                        state = state,
                        isWide = isWide,
                        contentBottomPadding = PaddingValues(bottom = if (isWide) 24.dp else 32.dp),
                        selectedCategory = category,
                        onSelectCategory = {},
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
                    if (!isWide) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 12.dp, end = 12.dp),
                        ) {
                            GlassIconButton(
                                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Wróć",
                                onClick = {},
                                size = 34.dp,
                            )
                        }
                    }
                    overlay()
                }
            }
        }
    }

    @Test
    fun renderAllSettingsCategoriesAndOverlays() {
        val outputDirProp = System.getProperty("polslhub.qa.screenshotDir")?.takeIf { it.isNotBlank() }
            ?: System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")?.takeIf { it.isNotBlank() }
        val outputDir = outputDirProp?.let { File(it).apply { mkdirs() } } ?: return

        val prevNow = DateTimeFormatters.fixedNowMsForTests
        val fixedNow = 1_766_314_800_000L // 2025-12-21 11:00 UTC (12:00 CET)
        DateTimeFormatters.fixedNowMsForTests = fixedNow

        fun renderPng(
            fileName: String,
            widthDp: Int,
            heightDp: Int,
            density: Float,
            content: @Composable () -> Unit,
        ) {
            val scene = ImageComposeScene(
                width = (widthDp * density).toInt(),
                height = (heightDp * density).toInt(),
                density = Density(density),
                coroutineContext = Dispatchers.Unconfined,
            ) { content() }
            try {
                var t = 0L
                repeat(5) {
                    scene.render(t)
                    t += 100_000_000L
                }
                val bytes = scene.render(t).encodeToData(EncodedImageFormat.PNG)?.bytes
                assertTrue(bytes != null && bytes.isNotEmpty(), "PNG failed for $fileName")
                File(outputDir, fileName).writeBytes(bytes)
            } finally {
                scene.close()
            }
        }

        try {
            val themes = listOf("light" to ThemePreset.LIGHT, "obsidian" to ThemePreset.OBSIDIAN)
            val phoneCategories: List<Pair<String, SettingsCategory?>> = listOf(
                "overview" to null,
                "accounts" to SettingsCategory.ACCOUNTS,
                "plans" to SettingsCategory.PLANS,
                "notifications" to SettingsCategory.NOTIFICATIONS,
                "sync" to SettingsCategory.SYNC,
                "appearance" to SettingsCategory.APPEARANCE,
                "about" to SettingsCategory.ABOUT,
            )

            for ((themeTag, preset) in themes) {
                val baseState = sampleState(preset, fixedNow)
                for ((catTag, cat) in phoneCategories) {
                    val h = if (cat == SettingsCategory.NOTIFICATIONS) 1180 else if (cat == SettingsCategory.APPEARANCE) 1040 else 860
                    renderPng("phone_${themeTag}_$catTag.png", 390, h, 2f) {
                        HostedSettings(baseState, isWide = false, category = cat)
                    }
                }
                for (cat in SettingsCategory.entries) {
                    val catTag = cat.name.lowercase()
                    renderPng("desktop_${themeTag}_$catTag.png", 1120, 820, 1.5f) {
                        HostedSettings(baseState, isWide = true, category = cat)
                    }
                }
            }

            // Extra state coverage: logged-out hero, notes sync expanded, dev options unlocked, update available
            renderPng("phone_obsidian_overview_loggedout.png", 390, 860, 2f) {
                HostedSettings(
                    sampleState(ThemePreset.OBSIDIAN, fixedNow).copy(
                        isUsosLoggedIn = false,
                        usosUserDisplayName = null,
                        lastManualSyncAtEpochMs = null,
                        lastLightSyncAtEpochMs = null,
                        lastFullSyncAtEpochMs = null,
                        moodleInstances = emptyList(),
                        isOutlookLoggedIn = false,
                        outlookEmail = null,
                    ),
                    isWide = false,
                    category = null,
                )
            }
            renderPng("phone_light_sync_notes_webdav.png", 390, 960, 2f) {
                HostedSettings(
                    sampleState(ThemePreset.LIGHT, fixedNow).copy(
                        notesSyncConfig = NotesSyncConfig(NotesSyncMode.WEBDAV_JSON, "https://notes.example.pl/notes", true),
                        lastNotesSyncAtEpochMs = fixedNow - 4 * 60_000L,
                    ),
                    isWide = false,
                    category = SettingsCategory.SYNC,
                )
            }
            renderPng("desktop_obsidian_about_dev_update.png", 1120, 1140, 1.5f) {
                HostedSettings(
                    sampleState(ThemePreset.OBSIDIAN, fixedNow).copy(
                        devOptionsUnlocked = true,
                        update = UpdateUiState(
                            supported = true,
                            currentVersion = "1.7.0",
                            available = ReleaseInfo("v1.8.0", "1.8.0", "Nowe Ustawienia", "https://example.com", emptyList()),
                        ),
                    ),
                    isWide = true,
                    category = SettingsCategory.ABOUT,
                )
            }

            // Sheets & dialogs (desktop uses GlassDialog; phone uses OverlayModalBottomSheet)
            val obsState = sampleState(ThemePreset.OBSIDIAN, fixedNow)
            val lightState = sampleState(ThemePreset.LIGHT, fixedNow)
            val aei = obsState.moodleInstances.first()
            val extraPlan = obsState.plans.last()

            renderPng("desktop_obsidian_sheet_picker.png", 1120, 760, 1.5f) {
                HostedSettings(obsState, isWide = true, category = SettingsCategory.SYNC) {
                    SettingsOptionSheet(
                        visible = true,
                        isWide = true,
                        title = "Odświeżanie planu",
                        options = listOf(1 to "codziennie", 3 to "co 3 dni", 7 to "co tydzień", 14 to "co 2 tygodnie"),
                        selected = 3,
                        onSelect = {},
                        onDismiss = {},
                    )
                }
            }
            renderPng("phone_light_sheet_picker.png", 390, 820, 2f) {
                HostedSettings(lightState, isWide = false, category = SettingsCategory.NOTIFICATIONS) {
                    SettingsOptionSheet(
                        visible = true,
                        isWide = false,
                        title = "Przed zajęciami",
                        options = listOf(0 to "Wył.", 5 to "5 min", 10 to "10 min", 15 to "15 min", 30 to "30 min", 60 to "60 min"),
                        selected = 15,
                        onSelect = {},
                        onDismiss = {},
                    )
                }
            }
            renderPng("phone_obsidian_sheet_plan_actions.png", 390, 820, 2f) {
                HostedSettings(obsState, isWide = false, category = SettingsCategory.PLANS) {
                    SettingsItemActionsSheet(
                        visible = true,
                        isWide = false,
                        title = extraPlan.name,
                        subtitle = "Prowadzący, 2 godz. temu",
                        actions = listOf(
                            SettingsActionSpec("Pokaż ten plan", Icons.Outlined.Visibility) {},
                            SettingsActionSpec("Odśwież", Icons.Outlined.Refresh) {},
                            SettingsActionSpec("Usuń plan", Icons.Outlined.DeleteOutline, isDestructive = true) {},
                        ),
                        onDismiss = {},
                    )
                }
            }
            renderPng("desktop_light_sheet_moodle_actions.png", 1120, 760, 1.5f) {
                HostedSettings(lightState, isWide = true, category = SettingsCategory.ACCOUNTS) {
                    SettingsItemActionsSheet(
                        visible = true,
                        isWide = true,
                        title = aei.displayName,
                        subtitle = "AEI · 15 min temu",
                        actions = listOf(
                            SettingsActionSpec("Odśwież", Icons.Outlined.Refresh) {},
                            SettingsActionSpec("Odłącz wydział", Icons.Outlined.LinkOff, isDestructive = true) {},
                        ),
                        onDismiss = {},
                    )
                }
            }
            renderPng("desktop_obsidian_dialog_logout_usos.png", 1120, 760, 1.5f) {
                HostedSettings(obsState, isWide = true, category = SettingsCategory.ACCOUNTS) {
                    LogoutConfirmationDialog(PendingLogout.Usos, onDismiss = {}, onConfirm = {})
                }
            }
            renderPng("desktop_light_dialog_logout_moodle.png", 1120, 760, 1.5f) {
                HostedSettings(lightState, isWide = true, category = SettingsCategory.ACCOUNTS) {
                    LogoutConfirmationDialog(PendingLogout.Moodle(aei), onDismiss = {}, onConfirm = {})
                }
            }
            renderPng("desktop_obsidian_dialog_delete_plan.png", 1120, 760, 1.5f) {
                HostedSettings(obsState, isWide = true, category = SettingsCategory.PLANS) {
                    DeletePlanConfirmationDialog(extraPlan, onDismiss = {}, onConfirm = {})
                }
            }
            renderPng("desktop_obsidian_dialog_api_keys.png", 1120, 760, 1.5f) {
                HostedSettings(obsState, isWide = true, category = SettingsCategory.ABOUT) {
                    ApiKeysDialog(
                        visible = true,
                        hasConsumerCredentials = true,
                        hasConsumerOverride = true,
                        onSaveConsumerKeys = { _, _ -> },
                        onClearConsumerOverride = {},
                        onDismiss = {},
                    )
                }
            }
            renderPng("desktop_light_dialog_about.png", 1120, 760, 1.5f) {
                HostedSettings(lightState, isWide = true, category = SettingsCategory.ABOUT) {
                    AboutAppDialog(visible = true, onDismiss = {})
                }
            }
            // Fallback preview of phone sheet row styling check
            renderPng("phone_obsidian_dialog_api_keys.png", 390, 820, 2f) {
                HostedSettings(obsState, isWide = false, category = SettingsCategory.ABOUT) {
                    ApiKeysDialog(
                        visible = true,
                        hasConsumerCredentials = true,
                        hasConsumerOverride = false,
                        onSaveConsumerKeys = { _, _ -> },
                        onClearConsumerOverride = {},
                        onDismiss = {},
                    )
                }
            }
        } finally {
            DateTimeFormatters.fixedNowMsForTests = prevNow
        }
    }

    @Test
    fun phoneCategoryTitlesNeverOverlapTopRightBackButton() = runComposeUiTest {
        var category by mutableStateOf<SettingsCategory?>(null)
        val state = sampleState(ThemePreset.OBSIDIAN, 1_766_314_800_000L)

        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                CompositionLocalProvider(LocalCompactTopEndReserve provides 46.dp) {
                    Box(modifier = Modifier.size(390.dp, 820.dp)) {
                        SettingsScreen(
                            state = state,
                            isWide = false,
                            contentBottomPadding = PaddingValues(bottom = 24.dp),
                            selectedCategory = category,
                            onSelectCategory = { category = it },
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
                        Box(modifier = Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 12.dp)) {
                            GlassIconButton(
                                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Wróć",
                                onClick = { category = null },
                                size = 34.dp,
                            )
                        }
                    }
                }
            }
        }

        val backBounds = onNodeWithContentDescription("Wróć").getUnclippedBoundsInRoot()
        for (cat in SettingsCategory.entries) {
            category = cat
            waitForIdle()
            val titleBounds = onNodeWithText(cat.title).getUnclippedBoundsInRoot()
            assertTrue(titleBounds.right <= backBounds.left, "${cat.title} right ${titleBounds.right} overlaps back left ${backBounds.left}")
            onNodeWithContentDescription("Wróć").performClick()
            waitForIdle()
            assertEquals(null, category)
        }
    }
}
