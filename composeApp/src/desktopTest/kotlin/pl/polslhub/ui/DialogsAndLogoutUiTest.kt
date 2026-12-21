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
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import pl.polslhub.app.ThemePreset
import pl.polslhub.model.AppNotification
import pl.polslhub.model.MoodleAssignment
import pl.polslhub.model.MoodleAssignmentSource
import pl.polslhub.model.MoodleInstance
import pl.polslhub.model.Plan
import pl.polslhub.model.PlanKind
import pl.polslhub.model.StudentNote
import pl.polslhub.platform.NotificationChannelKind
import pl.polslhub.ui.components.AboutAppDialog
import pl.polslhub.ui.components.AddPlanDialog
import pl.polslhub.ui.components.ApiKeysDialog
import pl.polslhub.ui.components.AssignmentDetailDialog
import pl.polslhub.ui.components.GlassDialog
import pl.polslhub.ui.components.MoodleLoginDialog
import pl.polslhub.ui.components.UpdateDetailsDialog
import pl.polslhub.ui.components.UsosOAuthDialog
import pl.polslhub.ui.screens.ChangesScreen
import pl.polslhub.ui.screens.NotesScreen
import pl.polslhub.ui.screens.SettingsScreen
import pl.polslhub.ui.theme.PolslHubTheme
import pl.polslhub.update.ReleaseInfo
import pl.polslhub.update.UpdateUiState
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

        onNodeWithText("Konta").performClick()
        waitForIdle()
        onNodeWithText("Jan Kowalski").performClick()
        waitForIdle()
        onNodeWithText("Wyloguj z USOS").performClick()
        waitForIdle()

        assertEquals(0, logoutCount, "Clicking USOS logout should open confirmation, not log out immediately")
        onNodeWithText("Wylogować z USOS?").assertIsDisplayed()

        onNodeWithText("Anuluj").performClick()
        waitForIdle()

        assertEquals(0, logoutCount)
        onNodeWithText("Wylogować z USOS?").assertDoesNotExist()

        onNodeWithText("Jan Kowalski").performClick()
        waitForIdle()
        onNodeWithText("Wyloguj z USOS").performClick()
        waitForIdle()
        onNodeWithText("Wylogować z USOS?").assertIsDisplayed()

        onNodeWithText("Wyloguj").performClick()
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

        onNodeWithText("Konta").performClick()
        waitForIdle()
        onNodeWithText("Wydział Automatyki, Elektroniki i Informatyki").performClick()
        waitForIdle()
        onNodeWithText("Odłącz wydział").performClick()
        waitForIdle()

        assertTrue(loggedOutIds.isEmpty())
        onNodeWithText("Wylogować z Moodle?").assertIsDisplayed()
        onNodeWithText("Wydział Automatyki, Elektroniki i Informatyki · AEI").assertIsDisplayed()

        onNodeWithText("Anuluj").performClick()
        waitForIdle()
        assertTrue(loggedOutIds.isEmpty())
        onNodeWithText("Wylogować z Moodle?").assertDoesNotExist()

        onNodeWithText("Wydział Automatyki, Elektroniki i Informatyki").performClick()
        waitForIdle()
        onNodeWithText("Odłącz wydział").performClick()
        waitForIdle()
        onNodeWithText("Wyloguj").performClick()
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

        onNodeWithText("Konta").performClick()
        waitForIdle()
        onNodeWithText("jan.kowalski@student.polsl.pl").performClick()
        waitForIdle()
        onNodeWithText("Odłącz pocztę").performClick()
        waitForIdle()

        assertEquals(0, outlookLogoutCount)
        onNodeWithText("Wylogować z Outlooka?").assertIsDisplayed()

        onNodeWithText("Anuluj").performClick()
        waitForIdle()
        assertEquals(0, outlookLogoutCount)
        onNodeWithText("Wylogować z Outlooka?").assertDoesNotExist()

        onNodeWithText("jan.kowalski@student.polsl.pl").performClick()
        waitForIdle()
        onNodeWithText("Odłącz pocztę").performClick()
        waitForIdle()
        onNodeWithText("Wyloguj").performClick()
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
    fun updateAndAssignmentDialogsKeepComposedDuringCloseAnimationAndFinishUnmounting() = runComposeUiTest {
        mainClock.autoAdvance = false
        val release = ReleaseInfo(
            tag = "v1.6.0",
            version = "1.6.0",
            notes = "Poprawki animacji dialogów.",
            htmlUrl = "https://github.com/al3ksh/PolslHub/releases/tag/v1.6.0",
            assets = emptyList(),
        )
        val assignment = MoodleAssignment(
            id = "a1",
            instanceId = "inst-aei",
            courseId = 42L,
            courseName = "Algorytmy i Struktury Danych",
            name = "Lista zadań 3",
            description = "Rozwiąż zadania 1-5.",
            dueEpochMs = 1_800_000_000_000L,
            submitted = false,
            source = MoodleAssignmentSource.ASSIGN,
            fetchedAtEpochMs = 1_799_000_000_000L,
        )
        var showUpdate by mutableStateOf(false)
        var inspectedAssignment by mutableStateOf<MoodleAssignment?>(null)

        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                Box(modifier = Modifier.size(800.dp, 700.dp)) {
                    UpdateDetailsDialog(
                        state = UpdateUiState(
                            supported = true,
                            currentVersion = "1.5.1",
                            available = release,
                            showDetails = showUpdate,
                        ),
                        onDismiss = { showUpdate = false },
                        onDownload = {},
                        onInstall = {},
                        onSkip = {},
                    )
                    AssignmentDetailDialog(
                        assignment = inspectedAssignment,
                        instanceDisplayName = "AEI",
                        onDismiss = { inspectedAssignment = null },
                        onOpenUrl = {},
                    )
                }
            }
        }

        mainClock.advanceTimeByFrame()
        onNodeWithText("Wersja 1.6.0").assertDoesNotExist()
        onNodeWithText("Lista zadań 3").assertDoesNotExist()

        showUpdate = true
        mainClock.advanceTimeBy(250)
        onNodeWithText("Wersja 1.6.0").assertIsDisplayed()

        showUpdate = false
        mainClock.advanceTimeBy(60)
        onNodeWithText("Wersja 1.6.0").assertExists()
        mainClock.advanceTimeBy(200)
        onNodeWithText("Wersja 1.6.0").assertDoesNotExist()

        inspectedAssignment = assignment
        mainClock.advanceTimeBy(250)
        onNodeWithText("Lista zadań 3").assertIsDisplayed()

        inspectedAssignment = null
        mainClock.advanceTimeBy(60)
        onNodeWithText("Lista zadań 3").assertExists()
        mainClock.advanceTimeBy(200)
        onNodeWithText("Lista zadań 3").assertDoesNotExist()
    }

    @Test
    fun noteDialogsAnimateOpenCloseAndSupportDismissalAndReset() = runComposeUiTest {
        mainClock.autoAdvance = false
        val sampleNote = StudentNote(
            id = "n1",
            title = "Kolokwium z Algorytmów",
            body = "Powtórzyć grafy i drzewa BST.",
            updatedAtEpochMs = 1_799_000_000_000L,
        )
        var notes by mutableStateOf(listOf(sampleNote))
        var selectedNoteId by mutableStateOf<String?>(null)
        val deletedIds = mutableListOf<String>()

        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                Box(modifier = Modifier.size(1000.dp, 760.dp)) {
                    NotesScreen(
                        state = PolslHubUiState(
                            themePreset = ThemePreset.OBSIDIAN,
                            notes = notes,
                            selectedNoteId = selectedNoteId,
                        ),
                        isWide = true,
                        contentBottomPadding = PaddingValues(bottom = 24.dp),
                        onSelectNote = { selectedNoteId = it },
                        onSaveNote = { _, _, _, _, _, _, _ -> },
                        onTogglePin = {},
                        onDeleteNote = { id ->
                            deletedIds += id
                            notes = notes.filterNot { it.id == id }
                        },
                        onSyncNow = {},
                    )
                }
            }
        }

        mainClock.advanceTimeByFrame()
        onNode(isDialog()).assertDoesNotExist()
        onNodeWithText("Edytuj notatkę").assertDoesNotExist()
        onNodeWithText("Usunąć notatkę?").assertDoesNotExist()

        // 1. Open New Note, type draft text, cancel -> exit animation retains dialog before unmounting
        val dialogNewNoteTitle = hasText("Nowa notatka") and hasAnyAncestor(isDialog())
        selectedNoteId = PolslHubViewModel.NEW_NOTE_ID
        mainClock.advanceTimeBy(250)
        onNode(dialogNewNoteTitle).assertIsDisplayed()
        onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))[0].performTextInput("Roboczy tytuł")
        onNodeWithText("Roboczy tytuł").assertIsDisplayed()

        onNodeWithText("Anuluj").performClick()
        mainClock.advanceTimeBy(60)
        onNode(dialogNewNoteTitle).assertExists()
        mainClock.advanceTimeBy(200)
        onNode(dialogNewNoteTitle).assertDoesNotExist()

        // 2. Reopen New Note -> canceled draft is cleared; dismiss via Esc plays exit animation
        selectedNoteId = PolslHubViewModel.NEW_NOTE_ID
        mainClock.advanceTimeBy(250)
        onNode(dialogNewNoteTitle).assertIsDisplayed()
        onNodeWithText("Roboczy tytuł").assertDoesNotExist()

        onNode(dialogNewNoteTitle).performKeyInput { pressKey(Key.Escape) }
        mainClock.advanceTimeBy(60)
        onNode(dialogNewNoteTitle).assertExists()
        mainClock.advanceTimeBy(200)
        onNode(dialogNewNoteTitle).assertDoesNotExist()

        // 3. Open existing note -> outside click dismisses with exit animation
        selectedNoteId = "n1"
        mainClock.advanceTimeBy(250)
        onNodeWithText("Edytuj notatkę").assertIsDisplayed()

        onNode(isDialog()).performMouseInput { click(Offset(5f, 5f)) }
        mainClock.advanceTimeBy(60)
        onNodeWithText("Edytuj notatkę").assertExists()
        mainClock.advanceTimeBy(200)
        onNodeWithText("Edytuj notatkę").assertDoesNotExist()

        // 4. Open existing note -> open course picker dialog on wide -> Esc dismisses picker with exit animation
        selectedNoteId = "n1"
        mainClock.advanceTimeBy(250)
        onNodeWithText("Edytuj notatkę").assertIsDisplayed()
        onNodeWithText("Brak powiązania").performClick()
        mainClock.advanceTimeBy(250)
        onNodeWithText("Przypisz przedmiot").assertIsDisplayed()

        onNodeWithText("Przypisz przedmiot").performKeyInput { pressKey(Key.Escape) }
        mainClock.advanceTimeBy(60)
        onNodeWithText("Przypisz przedmiot").assertExists()
        mainClock.advanceTimeBy(200)
        onNodeWithText("Przypisz przedmiot").assertDoesNotExist()
        onNodeWithText("Edytuj notatkę").assertIsDisplayed()

        // 5. Open DeleteNoteDialog from NoteEditorDialog -> cancel keeps editor open and animates delete dialog out
        onNodeWithText("Usuń").performClick()
        mainClock.advanceTimeBy(250)
        onNodeWithText("Usunąć notatkę?").assertIsDisplayed()

        onAllNodesWithText("Anuluj")[1].performClick()
        mainClock.advanceTimeBy(60)
        onNodeWithText("Usunąć notatkę?").assertExists()
        mainClock.advanceTimeBy(200)
        onNodeWithText("Usunąć notatkę?").assertDoesNotExist()
        assertTrue(deletedIds.isEmpty())
        onNodeWithText("Edytuj notatkę").assertIsDisplayed()

        // 6. Confirm delete -> deletes note and animates both dialogs out cleanly
        onNodeWithText("Usuń").performClick()
        mainClock.advanceTimeBy(250)
        onNodeWithText("Usunąć notatkę?").assertIsDisplayed()

        onAllNodesWithText("Usuń")[1].performClick()
        mainClock.advanceTimeBy(60)
        assertEquals(listOf("n1"), deletedIds)
        onNodeWithText("Usunąć notatkę?").assertExists()
        onNodeWithText("Edytuj notatkę").assertExists()

        mainClock.advanceTimeBy(200)
        onNodeWithText("Usunąć notatkę?").assertDoesNotExist()
        onNodeWithText("Edytuj notatkę").assertDoesNotExist()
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

    @Test
    fun planDeletionRequiresConfirmationAndAnimatesExit() = runComposeUiTest {
        mainClock.autoAdvance = false
        val deletedIds = mutableListOf<String>()
        val extraPlan = Plan(
            id = "lecturer:108",
            name = "dr hab. inż. Marek Nowak",
            kind = PlanKind.LECTURER,
            source = "108",
            isActive = false,
        )
        val settingsState = loggedInSettingsState().copy(
            plans = listOf(
                Plan(id = "me", name = "Mój plan", kind = PlanKind.ME, source = "me", isActive = true),
                extraPlan,
            ),
        )

        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                Box(modifier = Modifier.size(900.dp, 850.dp)) {
                    SettingsScreen(
                        state = settingsState,
                        isWide = true,
                        contentBottomPadding = PaddingValues(bottom = 24.dp),
                        onStartUsosLogin = {},
                        onLogoutUsos = {},
                        onSaveConsumerKeys = { _, _ -> },
                        onClearConsumerOverride = {},
                        onSelectPlan = {},
                        onDeletePlan = { deletedIds += it },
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
        mainClock.advanceTimeByFrame()

        onNodeWithText("Plany zajęć").performClick()
        mainClock.advanceTimeBy(100)
        onNodeWithText("dr hab. inż. Marek Nowak").performClick()
        mainClock.advanceTimeBy(250)
        onNodeWithText("Usuń plan").performClick()
        mainClock.advanceTimeBy(250)

        assertTrue(deletedIds.isEmpty())
        onNodeWithText("Usunąć plan „dr hab. inż. Marek Nowak”?").assertIsDisplayed()

        onNodeWithText("Anuluj").performClick()
        mainClock.advanceTimeBy(60)
        onNodeWithText("Usunąć plan „dr hab. inż. Marek Nowak”?").assertExists()
        mainClock.advanceTimeBy(200)
        onNodeWithText("Usunąć plan „dr hab. inż. Marek Nowak”?").assertDoesNotExist()
        assertTrue(deletedIds.isEmpty())

        onNodeWithText("dr hab. inż. Marek Nowak").performClick()
        mainClock.advanceTimeBy(250)
        onNodeWithText("Usuń plan").performClick()
        mainClock.advanceTimeBy(250)
        onNodeWithText("Usuń").performClick()
        mainClock.advanceTimeBy(60)
        assertEquals(listOf("lecturer:108"), deletedIds)
        onNodeWithText("Usunąć plan „dr hab. inż. Marek Nowak”?").assertExists()
        mainClock.advanceTimeBy(200)
        onNodeWithText("Usunąć plan „dr hab. inż. Marek Nowak”?").assertDoesNotExist()
    }

    @Test
    fun changesClearHistoryUsesIconButtonAndRequiresConfirmation() = runComposeUiTest {
        mainClock.autoAdvance = false
        var clearCount = 0
        var history by mutableStateOf(
            listOf(
                AppNotification(
                    id = 1L,
                    channel = NotificationChannelKind.PLAN_CHANGES.name,
                    title = "Zmiana w planie",
                    body = "Bazy Danych (WYK): zajęcia odwołane",
                    timestampMs = 1_800_000_000_000L,
                    seen = false,
                ),
            ),
        )

        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                Box(modifier = Modifier.size(900.dp, 700.dp)) {
                    ChangesScreen(
                        state = PolslHubUiState(
                            themePreset = ThemePreset.OBSIDIAN,
                            notificationHistory = history,
                        ),
                        isWide = true,
                        contentBottomPadding = PaddingValues(bottom = 24.dp),
                        onMarkAllSeen = {},
                        onMarkChangeSeen = {},
                        onRefresh = {},
                        onClearHistory = {
                            clearCount++
                            history = emptyList()
                        },
                    )
                }
            }
        }
        mainClock.advanceTimeByFrame()

        onNodeWithText("Wyczyść").assertDoesNotExist()
        onNodeWithContentDescription("Wyczyść historię").assertIsDisplayed().performClick()
        mainClock.advanceTimeBy(250)

        assertEquals(0, clearCount)
        onNodeWithText("Wyczyścić historię?").assertIsDisplayed()

        onNodeWithText("Anuluj").performClick()
        mainClock.advanceTimeBy(60)
        onNodeWithText("Wyczyścić historię?").assertExists()
        mainClock.advanceTimeBy(200)
        onNodeWithText("Wyczyścić historię?").assertDoesNotExist()
        assertEquals(0, clearCount)

        onNodeWithContentDescription("Wyczyść historię").performClick()
        mainClock.advanceTimeBy(250)
        onNodeWithText("Wyczyść").performClick()
        mainClock.advanceTimeBy(60)
        assertEquals(1, clearCount)
        onNodeWithText("Wyczyścić historię?").assertExists()
        mainClock.advanceTimeBy(200)
        onNodeWithText("Wyczyścić historię?").assertDoesNotExist()
    }

    @Test
    fun appearancePageAndSyncPickerDialogOnDesktop() = runComposeUiTest {
        mainClock.autoAdvance = false

        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                Box(modifier = Modifier.size(1000.dp, 900.dp)) {
                    SettingsScreen(
                        state = loggedInSettingsState(),
                        isWide = true,
                        contentBottomPadding = PaddingValues(bottom = 24.dp),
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
        mainClock.advanceTimeByFrame()

        onNodeWithText("Motyw").assertDoesNotExist()
        onNodeWithText("Wygląd").performClick()
        mainClock.advanceTimeBy(250)
        onNodeWithText("Motyw").assertIsDisplayed()

        onNodeWithText("Synchronizacja").performClick()
        mainClock.advanceTimeBy(250)
        onNodeWithText("Motyw").assertDoesNotExist()
        onNodeWithText("Odświeżanie planu").performClick()
        mainClock.advanceTimeBy(250)
        onNodeWithText("codziennie").assertIsDisplayed()

        onNodeWithText("codziennie").performKeyInput { pressKey(Key.Escape) }
        mainClock.advanceTimeBy(60)
        onNodeWithText("codziennie").assertExists()
        mainClock.advanceTimeBy(200)
        onNodeWithText("codziennie").assertDoesNotExist()
    }
}
