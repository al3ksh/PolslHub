package pl.polslhub.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import pl.polslhub.app.ThemePreset
import pl.polslhub.model.StudentNote
import pl.polslhub.ui.screens.NotesScreen
import pl.polslhub.ui.theme.PolslHubTheme
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class NotesCourseFilterTest {
    @Test
    fun pickingCourseLeavesPinnedOnlyFilter() = runComposeUiTest {
        val state = PolslHubUiState(
            notes = listOf(
                StudentNote(id = "1", title = "Przypięta", body = "", courseName = "Algebra", pinned = true, updatedAtEpochMs = 1),
                StudentNote(id = "2", title = "Luźna", body = "", courseName = "Fizyka", updatedAtEpochMs = 1),
            ),
        )
        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                Box(modifier = Modifier.size(900.dp, 700.dp)) {
                    NotesScreen(
                        state = state,
                        isWide = true,
                        contentBottomPadding = PaddingValues(),
                        onSelectNote = {},
                        onSaveNote = { _, _, _, _, _, _, _ -> },
                        onTogglePin = {},
                        onDeleteNote = {},
                        onSyncNow = {},
                    )
                }
            }
        }
        waitForIdle()
        onNode(hasText("Przypięte") and hasClickAction()).performClick()
        waitForIdle()
        onNodeWithText("Luźna").assertDoesNotExist()
        onNodeWithText("Przedmiot ▾").performClick()
        waitForIdle()
        onNode(hasText("Fizyka") and hasClickAction()).performClick()
        waitForIdle()
        onNodeWithText("Luźna").assertExists()
    }
}
