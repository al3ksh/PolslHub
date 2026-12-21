package pl.polslhub.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import pl.polslhub.app.ThemePreset
import pl.polslhub.model.Plan
import pl.polslhub.model.PlanKind
import pl.polslhub.ui.components.LongPressAction
import pl.polslhub.ui.components.LongPressMenuBox
import pl.polslhub.ui.screens.SettingsScreen
import pl.polslhub.ui.theme.PolslHubTheme
import pl.polslhub.update.ReleaseInfo
import pl.polslhub.update.UpdateUiState
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class ShellRedesignUiTest {

    @Test
    fun longPressMenuBoxOpensOnRightClickAndTriggersShortcut() = runComposeUiTest {
        var clicked = false
        var noted = false
        var copied = false

        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                Box(modifier = Modifier.size(300.dp)) {
                    LongPressMenuBox(
                        actions = listOf(
                            LongPressAction(
                                label = "Dodaj notatkę",
                                icon = Icons.AutoMirrored.Outlined.StickyNote2,
                                shortcut = "N",
                                onClick = { noted = true },
                            ),
                            LongPressAction(
                                label = "Kopiuj salę",
                                icon = Icons.Outlined.ContentCopy,
                                shortcut = "C",
                                onClick = { copied = true },
                            ),
                        ),
                        onClick = { clicked = true },
                    ) {
                        Text("Bazy Danych")
                    }
                }
            }
        }
        waitForIdle()

        onNodeWithText("Bazy Danych").performMouseInput { rightClick() }
        waitForIdle()

        onNodeWithText("Dodaj notatkę").assertExists()
        onNodeWithText("N").assertExists()
        onNodeWithText("C").assertExists()
        assertFalse(clicked, "right click should open menu without triggering primary click")

        onNodeWithText("Dodaj notatkę").performKeyInput { pressKey(Key.N) }
        waitForIdle()

        assertTrue(noted, "pressing N while menu is open should trigger the shortcut action")
        assertFalse(copied)
        onNodeWithText("Dodaj notatkę").assertDoesNotExist()
    }

    @Test
    fun settingsStaysInPlaceWhenUpdateAppears() = runComposeUiTest {
        var state by mutableStateOf(
            PolslHubUiState(
                themePreset = ThemePreset.OBSIDIAN,
                update = UpdateUiState(supported = true, currentVersion = "1.4.0"),
                plans = listOf(Plan("me", "Mój plan", PlanKind.ME, "me", isActive = true, lastSyncedAtEpochMs = null)),
            ),
        )

        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                Box(modifier = Modifier.size(412.dp, 700.dp)) {
                    SettingsScreen(
                        state = state,
                        isWide = false,
                        contentBottomPadding = PaddingValues(bottom = 84.dp),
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
                }
            }
        }
        waitForIdle()

        onNodeWithText("O aplikacji").performClick()
        waitForIdle()
        onNodeWithText("Sprawdź aktualizacje").assertIsDisplayed()

        // Simulate manual update check completing with an available release.
        state = state.copy(
            update = state.update.copy(
                available = ReleaseInfo(
                    tag = "v9.9.9",
                    version = "9.9.9",
                    notes = "",
                    htmlUrl = "",
                    assets = emptyList(),
                ),
            ),
        )
        mainClock.advanceTimeBy(3000)
        waitForIdle()

        // No jump to the top: the single update row switches state in place (stays on screen).
        onNode(hasText("Dostępna wersja 9.9.9") and hasText("Obecnie 1.4.0")).assertIsDisplayed()
        onNodeWithText("Automatycznie sprawdzaj aktualizacje").assertIsDisplayed()
    }

    @Test
    fun settingsScrollsToPlansWhenRequested() = runComposeUiTest {
        var consumed = false
        val state = PolslHubUiState(
            themePreset = ThemePreset.OBSIDIAN,
            update = UpdateUiState(
                supported = true,
                currentVersion = "1.4.0",
                available = ReleaseInfo("v9.9.9", "9.9.9", "", "", emptyList()),
            ),
            plans = listOf(Plan("me", "Mój plan", PlanKind.ME, "me", isActive = true, lastSyncedAtEpochMs = null)),
            settingsScrollTarget = SettingsScrollTarget.PLANS,
        )

        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                Box(modifier = Modifier.size(412.dp, 700.dp)) {
                    SettingsScreen(
                        state = state,
                        isWide = false,
                        contentBottomPadding = PaddingValues(bottom = 84.dp),
                        scrollTarget = state.settingsScrollTarget,
                        onScrollTargetConsumed = { consumed = true },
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
                }
            }
        }
        mainClock.advanceTimeBy(3000)
        waitForIdle()

        onNodeWithText("Plany zajęć").assertIsDisplayed()
        onNodeWithText("Mój plan").assertIsDisplayed()
        assertTrue(consumed)
    }
}
