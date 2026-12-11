package pl.polslhub.platform

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import pl.polslhub.app.ThemePreset
import pl.polslhub.platform.webview2.OutlookNavigationAction
import pl.polslhub.platform.webview2.WebView2Environment
import pl.polslhub.platform.webview2.classifyOutlookNavigation
import pl.polslhub.platform.webview2.isAllowedOutlookAppUrl
import pl.polslhub.platform.webview2.isInternalOutlookOrAuthHost
import pl.polslhub.ui.components.GlassDialog
import pl.polslhub.ui.components.LocalSuppressHeavyweightOverlays
import pl.polslhub.ui.components.OverlayVisibilityTracker
import pl.polslhub.ui.components.overlayCard
import pl.polslhub.ui.components.rememberOverlayFade
import pl.polslhub.ui.components.rememberShouldHideHeavyweightWebView
import pl.polslhub.ui.theme.PolslHubTheme
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class OutlookWebView2Test {

    @BeforeTest
    fun setUp() {
        OverlayVisibilityTracker.clearForTests()
    }

    @AfterTest
    fun tearDown() {
        OverlayVisibilityTracker.clearForTests()
    }

    @Test
    fun allowListMatchesOutlookMicrosoftAuthAndPolslHosts() {
        assertTrue(isInternalOutlookOrAuthHost("outlook.office.com"))
        assertTrue(isInternalOutlookOrAuthHost("OUTLOOK.CLOUD.MICROSOFT."))
        assertTrue(isInternalOutlookOrAuthHost("login.microsoftonline.com"))
        assertTrue(isInternalOutlookOrAuthHost("usoscas.polsl.pl"))
        assertTrue(isInternalOutlookOrAuthHost("aadcdn.msftauth.net"))
        assertTrue(isInternalOutlookOrAuthHost("polsl.pl"))

        assertFalse(isInternalOutlookOrAuthHost(""))
        assertFalse(isInternalOutlookOrAuthHost("evil-microsoft.com"))
        assertFalse(isInternalOutlookOrAuthHost("outlook.office.com.attacker.example"))
        assertFalse(isInternalOutlookOrAuthHost("github.com"))
    }

    @Test
    fun isAllowedOutlookAppUrlCoversOfficialOutlookEntryUrls() {
        assertTrue(isAllowedOutlookAppUrl("https://outlook.office.com/mail/"))
        assertTrue(isAllowedOutlookAppUrl("  https://outlook.office365.com/mail/inbox  "))
        assertTrue(isAllowedOutlookAppUrl("https://outlook.cloud.microsoft/mail/"))
        assertFalse(isAllowedOutlookAppUrl("https://example.com/mail/"))
        assertFalse(isAllowedOutlookAppUrl("http://outlook.office.com/mail/"))
    }

    @Test
    fun navigationClassifierRoutesExternalAndSpecialSchemesCorrectly() {
        assertEquals(
            OutlookNavigationAction.ALLOW_INTERNAL,
            classifyOutlookNavigation("https://outlook.office.com/mail/"),
        )
        assertEquals(
            OutlookNavigationAction.ALLOW_INTERNAL,
            classifyOutlookNavigation("https://login.microsoftonline.com/common/oauth2/v2.0/authorize"),
        )
        assertEquals(
            OutlookNavigationAction.ALLOW_INTERNAL,
            classifyOutlookNavigation("https://usoscas.polsl.pl/cas/login"),
        )
        assertEquals(
            OutlookNavigationAction.ALLOW_INTERNAL,
            classifyOutlookNavigation("about:blank", isPopup = false),
        )
        assertEquals(
            OutlookNavigationAction.BLOCK_SILENT,
            classifyOutlookNavigation("about:blank", isPopup = true),
        )
        assertEquals(
            OutlookNavigationAction.OPEN_EXTERNAL,
            classifyOutlookNavigation("https://github.com/al3ksh/PolslHub"),
        )
        assertEquals(
            OutlookNavigationAction.OPEN_EXTERNAL,
            classifyOutlookNavigation("https://example.org/attachment", isPopup = true),
        )
        assertEquals(
            OutlookNavigationAction.OPEN_EXTERNAL,
            classifyOutlookNavigation("mailto:dziekanat@polsl.pl"),
        )
        assertEquals(
            OutlookNavigationAction.ALLOW_INTERNAL,
            classifyOutlookNavigation("https://outlook.cloud.microsoft/mail/", isPopup = true),
        )
    }

    @Test
    fun defaultBackgroundColorHexForcesOpaqueAlpha() {
        assertEquals("FF141820", WebView2Environment.formatDefaultBackgroundColorHex(0xFF141820.toInt()))
        assertEquals("FF141820", WebView2Environment.formatDefaultBackgroundColorHex(0x00141820))
        assertEquals("FF141820", WebView2Environment.formatDefaultBackgroundColorHex(0x80141820.toInt()))
        assertEquals("FFFFFFFF", WebView2Environment.formatDefaultBackgroundColorHex(0xFFFFFFFF.toInt()))
    }

    @Test
    fun webView2UserDataDirResolvesUnderLocalAppDataAndClearsCleanly() {
        val tempRoot = Files.createTempDirectory("polslhub-wv2-test")
        try {
            val resolved = WebView2Environment.resolveUserDataDir(
                localAppDataOverride = tempRoot.toAbsolutePath().toString(),
            )
            assertEquals(tempRoot.resolve("PolslHub").resolve("webview2"), resolved)
            assertFalse(WebView2Environment.hasPersistedSession(resolved))

            val nested = resolved.resolve("EBWebView").resolve("Default")
            Files.createDirectories(nested)
            Files.writeString(nested.resolve("Cookies"), "dummy")
            assertTrue(WebView2Environment.hasPersistedSession(resolved))

            assertTrue(WebView2Environment.clearUserDataDir(resolved, maxAttempts = 2, retryDelayMs = 0L))
            assertFalse(Files.exists(resolved))
            assertFalse(WebView2Environment.hasPersistedSession(resolved))
        } finally {
            tempRoot.toFile().deleteRecursively()
        }
    }

    @Test
    fun overlayHideFlagTracksGlassDialogAndOverlayCardLifecycle() = runComposeUiTest {
        mainClock.autoAdvance = false
        var showDialog by mutableStateOf(false)
        var showMenu by mutableStateOf(false)
        var forceSuppress by mutableStateOf(false)

        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                CompositionLocalProvider(LocalSuppressHeavyweightOverlays provides forceSuppress) {
                    val shouldHide = rememberShouldHideHeavyweightWebView()
                    Box(modifier = Modifier.size(600.dp, 400.dp)) {
                        Text(if (shouldHide) "WEBVIEW_HIDDEN" else "WEBVIEW_VISIBLE")
                        GlassDialog(
                            visible = showDialog,
                            onDismissRequest = { showDialog = false },
                            title = "Test",
                        ) {
                            Text("Treść")
                        }
                        val fade = rememberOverlayFade(showMenu, durationMillis = 16)
                        DropdownMenu(
                            expanded = fade.expanded,
                            onDismissRequest = { showMenu = false },
                            modifier = Modifier.overlayCard(RoundedCornerShape(16.dp), fade.alpha),
                        ) {
                            Text("Opcja")
                        }
                    }
                }
            }
        }

        mainClock.advanceTimeByFrame()
        waitForIdle()
        assertFalse(OverlayVisibilityTracker.hasActiveOverlay, "Initial overlay tracker should be false")
        assertEquals(
            1,
            onAllNodesWithText("WEBVIEW_VISIBLE").fetchSemanticsNodes().size,
            "Tree: ${onRoot().printToString()}",
        )

        showDialog = true
        mainClock.advanceTimeBy(250)
        mainClock.advanceTimeByFrame()
        waitForIdle()
        assertTrue(OverlayVisibilityTracker.hasActiveOverlay)
        assertEquals(1, onAllNodesWithText("WEBVIEW_HIDDEN").fetchSemanticsNodes().size)

        showDialog = false
        mainClock.advanceTimeBy(60)
        waitForIdle()
        mainClock.advanceTimeBy(250)
        mainClock.advanceTimeByFrame()
        waitForIdle()
        assertEquals(0, onAllNodesWithText("Test").fetchSemanticsNodes().size, "Dialog should have unmounted")
        assertFalse(OverlayVisibilityTracker.hasActiveOverlay, "Active overlay tracker should be empty after dialog exit")
        assertEquals(1, onAllNodesWithText("WEBVIEW_VISIBLE").fetchSemanticsNodes().size)

        showMenu = true
        mainClock.advanceTimeBy(60)
        mainClock.advanceTimeByFrame()
        waitForIdle()
        assertTrue(OverlayVisibilityTracker.hasActiveOverlay)
        assertEquals(1, onAllNodesWithText("WEBVIEW_HIDDEN").fetchSemanticsNodes().size)

        showMenu = false
        repeat(25) {
            mainClock.advanceTimeByFrame()
            waitForIdle()
        }
        assertEquals(0, onAllNodesWithText("Opcja").fetchSemanticsNodes().size, "DropdownMenu should have unmounted")
        assertFalse(OverlayVisibilityTracker.hasActiveOverlay)
        assertEquals(1, onAllNodesWithText("WEBVIEW_VISIBLE").fetchSemanticsNodes().size)

        forceSuppress = true
        mainClock.advanceTimeByFrame()
        waitForIdle()
        assertEquals(1, onAllNodesWithText("WEBVIEW_HIDDEN").fetchSemanticsNodes().size)
    }
}
