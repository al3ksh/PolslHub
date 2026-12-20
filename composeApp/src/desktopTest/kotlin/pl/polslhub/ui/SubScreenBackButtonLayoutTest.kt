package pl.polslhub.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import pl.polslhub.app.ThemePreset
import pl.polslhub.ui.components.GlassIconButton
import pl.polslhub.ui.components.LargeTitleHeader
import pl.polslhub.ui.theme.LocalCompactTopEndReserve
import pl.polslhub.ui.theme.PolslHubTheme
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SubScreenBackButtonLayoutTest {
    /** Settings and Zmiany both render their titles through LargeTitleHeader, so this covers both. */
    @Test
    fun largeTitleNeverReachesFloatingBackButton() = runComposeUiTest {
        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                CompositionLocalProvider(LocalCompactTopEndReserve provides 46.dp) {
                    Box(modifier = Modifier.size(412.dp, 700.dp)) {
                        LargeTitleHeader(
                            eyebrow = "HISTORIA",
                            title = "Bardzo długi tytuł ekranu który musi się zawinąć przed przyciskiem",
                            modifier = Modifier.padding(horizontal = 4.dp).padding(end = LocalCompactTopEndReserve.current),
                        )
                        Box(modifier = Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 12.dp)) {
                            GlassIconButton(
                                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Wróć",
                                onClick = {},
                                size = 34.dp,
                            )
                        }
                    }
                }
            }
        }
        waitForIdle()
        val back = onNodeWithContentDescription("Wróć").getUnclippedBoundsInRoot()
        val title = onNodeWithText("Bardzo długi tytuł", substring = true).getUnclippedBoundsInRoot()
        assertTrue(title.right <= back.left, "title right ${title.right} overlaps back button left ${back.left}")
    }
}
