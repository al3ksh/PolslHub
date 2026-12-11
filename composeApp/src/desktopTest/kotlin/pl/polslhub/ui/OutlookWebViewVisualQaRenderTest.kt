package pl.polslhub.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.app.ThemePreset
import pl.polslhub.platform.OutlookWebViewSession
import pl.polslhub.ui.components.GlassDialog
import pl.polslhub.ui.components.LocalSuppressHeavyweightOverlays
import pl.polslhub.ui.components.OverlayVisibilityTracker
import pl.polslhub.ui.screens.MailScreen
import pl.polslhub.ui.theme.PolslHubTheme
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue

class OutlookWebViewVisualQaRenderTest {

    @AfterTest
    fun resetSessionFlags() {
        OutlookWebViewSession.isRuntimeInitFailed = false
        OutlookWebViewSession.fallbackNotice = null
        OverlayVisibilityTracker.clearForTests()
    }

    @Test
    fun renderOutlookMailAndOverlayPlaceholderQa() {
        val outputDirProp = System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")?.takeIf { it.isNotBlank() }
            ?: System.getProperty("polslhub.qa.screenshotDir")?.takeIf { it.isNotBlank() }
        val outputDir = outputDirProp?.let { File(it).apply { mkdirs() } }

        fun renderPng(
            name: String,
            suppressOverlay: Boolean,
            initFailed: Boolean,
            showDialog: Boolean,
        ) {
            OutlookWebViewSession.isRuntimeInitFailed = initFailed
            OutlookWebViewSession.fallbackNotice = if (initFailed) {
                "Nie wykryto środowiska Microsoft Edge WebView2 — otwórz Outlooka w osobnym oknie lub przeglądarce."
            } else {
                null
            }
            val scene = ImageComposeScene(
                width = 1220,
                height = 760,
                density = Density(1f),
                coroutineContext = Dispatchers.Unconfined,
            ) {
                PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                    CompositionLocalProvider(LocalSuppressHeavyweightOverlays provides suppressOverlay) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            MailScreen(
                                state = PolslHubUiState(
                                    themePreset = ThemePreset.OBSIDIAN,
                                    isOutlookLoggedIn = false,
                                ),
                                isWide = true,
                                contentBottomPadding = PaddingValues(bottom = 14.dp),
                                onStartOutlookLogin = {},
                                onRefreshMail = {},
                                onSelectMessage = {},
                                onUnreadOnlyChange = {},
                                onSearchQueryChange = {},
                                onOpenOutlookWeb = {},
                                onOpenMailInBrowser = {},
                            )
                            GlassDialog(
                                visible = showDialog,
                                onDismissRequest = {},
                                title = "Przykładowa nakładka",
                                subtitle = "WebView2 chowa się pod oknem dialogowym.",
                            ) {
                                Text("Dialog renderuje się czysto nad miejscem WebView2.")
                            }
                        }
                    }
                }
            }
            try {
                var t = 0L
                repeat(4) {
                    scene.render(t)
                    t += 200_000_000L
                }
                val bytes = scene.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes
                assertTrue(bytes.isNotEmpty())
                if (outputDir != null) {
                    File(outputDir, "$name.png").writeBytes(bytes)
                }
            } finally {
                scene.close()
            }
        }

        renderPng("outlook_mail_embedded_overlay_hidden", suppressOverlay = true, initFailed = false, showDialog = true)
        renderPng("outlook_mail_fallback_notice", suppressOverlay = false, initFailed = true, showDialog = false)
    }
}
