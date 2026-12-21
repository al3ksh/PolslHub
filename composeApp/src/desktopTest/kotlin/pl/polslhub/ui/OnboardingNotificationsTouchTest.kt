package pl.polslhub.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.down
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.up
import pl.polslhub.app.ThemePreset
import pl.polslhub.platform.NotificationPreferences
import pl.polslhub.ui.screens.OnboardingScreen
import pl.polslhub.ui.theme.PolslHubTheme
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class OnboardingNotificationsTouchTest {
    private fun ComposeUiTest.openNotificationsStep(onPrefs: (NotificationPreferences) -> Unit) {
        setContent {
            var s by mutableStateOf(PolslHubUiState(themePreset = ThemePreset.OBSIDIAN))
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                OnboardingScreen(
                    state = s, isWide = false,
                    onSelectThemeMode = {}, onSelectThemeAccent = {}, onStartUsosLogin = {}, onOpenMoodleLogin = {}, onOpenOutlookWeb = {},
                    onUpdateNotificationPrefs = { f ->
                        val next = f(s.notificationPreferences)
                        s = s.copy(notificationPreferences = next)
                        onPrefs(next)
                    },
                    onSetCloseToTray = {}, onSetAutostart = {}, onSendTestNotification = {}, onFinish = {},
                )
            }
        }
        waitForIdle()
        onNodeWithText("Zaczynamy").performClick()
        mainClock.advanceTimeBy(1500)
        repeat(4) {
            onNodeWithText("Dalej").performClick()
            mainClock.advanceTimeBy(1500)
        }
        mainClock.advanceTimeBy(2000)
    }

    @Test
    fun tapWithFingerJitterTogglesSwitchRow() = runComposeUiTest {
        var prefs = NotificationPreferences()
        openNotificationsStep { prefs = it }
        onNodeWithText("Nowe oceny").assertExists()
        // A real finger always drifts a few pixels between down and up.
        onNodeWithText("Nowe oceny").performTouchInput {
            down(center)
            moveBy(Offset(3f, 2f))
            moveBy(Offset(-1f, 3f))
            up()
        }
        mainClock.advanceTimeBy(300)
        assertFalse(prefs.gradesEnabled, "tap with small finger drift must toggle the row")
    }

    @Test
    fun plainTapTogglesSwitchRow() = runComposeUiTest {
        var prefs = NotificationPreferences()
        openNotificationsStep { prefs = it }
        assertTrue(prefs.gradesEnabled)
        onNodeWithText("Nowe oceny").performClick()
        mainClock.advanceTimeBy(300)
        assertFalse(prefs.gradesEnabled)
    }
}
