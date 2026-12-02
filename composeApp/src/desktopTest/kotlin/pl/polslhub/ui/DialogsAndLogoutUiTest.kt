package pl.polslhub.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import pl.polslhub.app.ThemePreset
import pl.polslhub.model.MoodleInstance
import pl.polslhub.ui.components.AboutAppDialog
import pl.polslhub.ui.components.AddPlanDialog
import pl.polslhub.ui.components.ApiKeysDialog
import pl.polslhub.ui.components.GlassDialog
import pl.polslhub.ui.components.MoodleLoginDialog
import pl.polslhub.ui.components.UsosOAuthDialog
import pl.polslhub.ui.screens.SettingsScreen
import pl.polslhub.ui.theme.PolslHubTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class DialogsAndLogoutUiTest {

    private fun loggedInSettingsState(): PolslHubUiState = PolslHubUiState(
        themePreset = ThemePreset.OBSIDIAN,
        isUsosLoggedIn = true,
        usosUserDisplayName = "Jan Kowalski",
        moodleInstances = listOf(
            MoodleInstance(
                id = "inst-aei",
                slug = "aei",
                displayName = "Wydział Automatyki, Elektroniki i Informatyki",
                baseUrl = "https://platforma.polsl.pl/aei",
                username = "jkowalski",
            ),
        ),
        isOutlookLoggedIn = true,
        outlookEmail = "jan.kowalski@student.polsl.pl",
    )

    @Test
    fun usosLogoutRequiresConfirmationAndCancelsCleanly() = runComposeUiTest {
        var logoutCount = 0

        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                Box(modifier = Modifier.size(412.dp, 800.dp)) {
                    SettingsScreen(
                        state = loggedInSettingsState(),
                        isWide = false,
                        contentBottomPadding = PaddingValues(bottom = 84.dp),
                        onStartUsosLogin = {},
                        onLogoutUsos = { logoutCount++ },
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

        onNodeWithText("Wyloguj").performClick()
        waitForIdle()

        assertEquals(0, logoutCount, "Clicking USOS logout should open confirmation, not log out immediately")
        onNodeWithText("Wylogować z USOS?").assertIsDisplayed()

        onNodeWithText("Anuluj").performClick()
        waitForIdle()

        assertEquals(0, logoutCount)
        onNodeWithText("Wylogować z USOS?").assertDoesNotExist()

        onNodeWithText("Wyloguj").performClick()
        waitForIdle()
        onNodeWithText("Wylogować z USOS?").assertIsDisplayed()

        // Both the profile card button and dialog confirm button read "Wyloguj"; the dialog button is the second node.
        onAllNodesWithText("Wyloguj")[1].performClick()
        waitForIdle()

        assertEquals(1, logoutCount)
        onNodeWithText("Wylogować z USOS?").assertDoesNotExist()
    }

    @Test
    fun moodleLogoutNamesInstanceAndRequiresConfirmation() = runComposeUiTest {
        val loggedOutIds = mutableListOf<String>()

        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                Box(modifier = Modifier.size(412.dp, 800.dp)) {
                    SettingsScreen(
                        state = loggedInSettingsState(),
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
                        onLogoutMoodleInstance = { loggedOutIds += it },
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

        onNodeWithContentDescription("Odłącz wydział").performClick()
        waitForIdle()

        assertTrue(loggedOutIds.isEmpty())
        onNodeWithText("Wylogować z Moodle?").assertIsDisplayed()
        onNodeWithText("Wydział Automatyki, Elektroniki i Informatyki · AEI").assertIsDisplayed()

        onNodeWithText("Anuluj").performClick()
        waitForIdle()
        assertTrue(loggedOutIds.isEmpty())
        onNodeWithText("Wylogować z Moodle?").assertDoesNotExist()

        onNodeWithContentDescription("Odłącz wydział").performClick()
        waitForIdle()
        onAllNodesWithText("Wyloguj")[1].performClick()
        waitForIdle()

        assertEquals(listOf("inst-aei"), loggedOutIds)
        onNodeWithText("Wylogować z Moodle?").assertDoesNotExist()
    }

    @Test
    fun outlookLogoutRequiresConfirmationAndCancelsCleanly() = runComposeUiTest {
        var outlookLogoutCount = 0

        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                Box(modifier = Modifier.size(412.dp, 800.dp)) {
                    SettingsScreen(
                        state = loggedInSettingsState(),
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
                        onLogoutOutlook = { outlookLogoutCount++ },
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

        onNodeWithContentDescription("Wyloguj z Outlooka").performClick()
        waitForIdle()

        assertEquals(0, outlookLogoutCount)
        onNodeWithText("Wylogować z Outlooka?").assertIsDisplayed()

        onNodeWithText("Anuluj").performClick()
        waitForIdle()
        assertEquals(0, outlookLogoutCount)
        onNodeWithText("Wylogować z Outlooka?").assertDoesNotExist()

        onNodeWithContentDescription("Wyloguj z Outlooka").performClick()
        waitForIdle()
        onAllNodesWithText("Wyloguj")[1].performClick()
        waitForIdle()

        assertEquals(1, outlookLogoutCount)
        onNodeWithText("Wylogować z Outlooka?").assertDoesNotExist()
    }

    @Test
    fun visibleDialogsKeepComposedDuringCloseAnimationAndFinishUnmounting() = runComposeUiTest {
        mainClock.autoAdvance = false
        var showAbout by mutableStateOf(false)
        var showApiKeys by mutableStateOf(false)
        var showMoodle by mutableStateOf(false)
        var showAddPlan by mutableStateOf(false)
        var oauthState by mutableStateOf<UsosOAuthDialogState>(UsosOAuthDialogState.Hidden)

        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                Box(modifier = Modifier.size(800.dp, 700.dp)) {
                    AboutAppDialog(visible = showAbout, onDismiss = { showAbout = false })
                    ApiKeysDialog(
                        visible = showApiKeys,
                        hasConsumerCredentials = true,
                        hasConsumerOverride = false,
                        onSaveConsumerKeys = { _, _ -> },
                        onClearConsumerOverride = {},
                        onDismiss = { showApiKeys = false },
                    )
                    MoodleLoginDialog(
                        visible = showMoodle,
                        preselectedSlug = null,
                        isSubmitting = false,
                        errorMessage = null,
                        onDismiss = { showMoodle = false },
                        onLogin = { _, _, _, _ -> },
                    )
                    AddPlanDialog(
                        state = PolslHubUiState(showAddPlanDialog = showAddPlan),
                        onDismiss = { showAddPlan = false },
                        onSelectTab = {},
                        onTeacherQueryChange = {},
                        onSearchTeachers = {},
                        onAddLecturer = {},
                        onSelectBuilding = {},
                        onAddRoom = { _, _ -> },
                        onAddGroup = { _, _, _ -> },
                    )
                    UsosOAuthDialog(
                        dialogState = oauthState,
                        hasConsumerCredentials = true,
                        onStartLogin = {},
                        onSubmitPin = {},
                        onReopenBrowser = {},
                        onSaveConsumerKeys = { _, _ -> },
                        onDismiss = { oauthState = UsosOAuthDialogState.Hidden },
                    )
                }
            }
        }

        mainClock.advanceTimeByFrame()
        onNodeWithText("O aplikacji PolslHub").assertDoesNotExist()
        onNodeWithText("Klucze USOS API").assertDoesNotExist()
        onNodeWithText("Połącz wydział Moodle").assertDoesNotExist()
        onNodeWithText("Dodaj dodatkowy plan").assertDoesNotExist()
        onNodeWithText("Logowanie do USOS").assertDoesNotExist()

        // 1. AboutAppDialog open -> close keeps composed during exit
        showAbout = true
        mainClock.advanceTimeBy(250)
        onNodeWithText("O aplikacji PolslHub").assertIsDisplayed()

        showAbout = false
        mainClock.advanceTimeBy(60)
        onNodeWithText("O aplikacji PolslHub").assertExists()
        mainClock.advanceTimeBy(200)
        onNodeWithText("O aplikacji PolslHub").assertDoesNotExist()

        // 2. ApiKeysDialog open -> close keeps composed during exit
        showApiKeys = true
        mainClock.advanceTimeBy(250)
        onNodeWithText("Klucze USOS API").assertIsDisplayed()

        showApiKeys = false
        mainClock.advanceTimeBy(60)
        onNodeWithText("Klucze USOS API").assertExists()
        mainClock.advanceTimeBy(200)
        onNodeWithText("Klucze USOS API").assertDoesNotExist()

        // 3. MoodleLoginDialog open -> close keeps composed during exit
        showMoodle = true
        mainClock.advanceTimeBy(250)
        onNodeWithText("Połącz wydział Moodle").assertIsDisplayed()

        showMoodle = false
        mainClock.advanceTimeBy(60)
        onNodeWithText("Połącz wydział Moodle").assertExists()
        mainClock.advanceTimeBy(200)
        onNodeWithText("Połącz wydział Moodle").assertDoesNotExist()

        // 4. AddPlanDialog open -> close keeps composed during exit
        showAddPlan = true
        mainClock.advanceTimeBy(250)
        onNodeWithText("Dodaj dodatkowy plan").assertIsDisplayed()

        showAddPlan = false
        mainClock.advanceTimeBy(60)
        onNodeWithText("Dodaj dodatkowy plan").assertExists()
        mainClock.advanceTimeBy(200)
        onNodeWithText("Dodaj dodatkowy plan").assertDoesNotExist()

        // 5. UsosOAuthDialog open -> close retains content during exit
        oauthState = UsosOAuthDialogState.Starting
        mainClock.advanceTimeBy(250)
        onNodeWithText("Przygotowuję połączenie z USOS...").assertIsDisplayed()

        oauthState = UsosOAuthDialogState.Hidden
        mainClock.advanceTimeBy(60)
        onNodeWithText("Przygotowuję połączenie z USOS...").assertExists()
        mainClock.advanceTimeBy(200)
        onNodeWithText("Przygotowuję połączenie z USOS...").assertDoesNotExist()
    }

    @Test
    fun glassDialogDismissesViaEscapeAndOutsideClickWithExitAnimation() = runComposeUiTest {
        mainClock.autoAdvance = false
        var visible by mutableStateOf(true)
        var dismissCount = 0

        setContent {
            PolslHubTheme(ThemePreset.LIGHT, null, null) {
                Box(modifier = Modifier.size(900.dp, 700.dp)) {
                    GlassDialog(
                        visible = visible,
                        onDismissRequest = {
                            dismissCount++
                            visible = false
                        },
                        title = "Testowy dialog",
                    ) {
                        Text("Treść testowa")
                    }
                }
            }
        }

        mainClock.advanceTimeBy(250)
        onNodeWithText("Testowy dialog").assertIsDisplayed()

        // Escape dismisses and plays close animation before unmounting
        onNodeWithText("Testowy dialog").performKeyInput { pressKey(Key.Escape) }
        mainClock.advanceTimeBy(60)
        assertEquals(1, dismissCount)
        onNodeWithText("Testowy dialog").assertExists()

        mainClock.advanceTimeBy(200)
        onNodeWithText("Testowy dialog").assertDoesNotExist()

        // Reopen and verify outside click dismissal
        visible = true
        mainClock.advanceTimeBy(250)
        onNodeWithText("Testowy dialog").assertIsDisplayed()

        onNode(isDialog()).performMouseInput { click(Offset(5f, 5f)) }
        mainClock.advanceTimeBy(60)
        assertEquals(2, dismissCount)
        onNodeWithText("Testowy dialog").assertExists()

        mainClock.advanceTimeBy(200)
        onNodeWithText("Testowy dialog").assertDoesNotExist()
    }
}
