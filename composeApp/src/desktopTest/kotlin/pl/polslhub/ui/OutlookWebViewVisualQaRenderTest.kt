package pl.polslhub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.app.ThemePreset
import pl.polslhub.platform.OutlookWebViewSession
import pl.polslhub.platform.WebViewFreezeFrameSurface
import pl.polslhub.platform.webview2.WebViewFreezeState
import pl.polslhub.ui.components.CommandPaletteDialog
import pl.polslhub.ui.components.GlassDialog
import pl.polslhub.ui.components.LocalOverlayHazeState
import pl.polslhub.ui.components.LocalSuppressHeavyweightOverlays
import pl.polslhub.ui.components.OverlayVisibilityTracker
import pl.polslhub.ui.screens.MailScreen
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.PolslFrostedBackdrop
import pl.polslhub.ui.theme.PolslHubTheme
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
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

    @Test
    fun renderOutlookMailFreezeFrameCommandPaletteQa() {
        val outputDirProp = System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")?.takeIf { it.isNotBlank() }
            ?: System.getProperty("polslhub.qa.screenshotDir")?.takeIf { it.isNotBlank() }
        val outputDir = outputDirProp?.let { File(it).apply { mkdirs() } }

        val fakeOutlookSnap = createSyntheticOutlookSnapshot(560, 300)
        val scene = ImageComposeScene(
            width = 760,
            height = 460,
            density = Density(1f),
            coroutineContext = Dispatchers.Unconfined,
        ) {
            val hazeState = remember { HazeState() }
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                val colors = LocalPolslColors.current
                CompositionLocalProvider(LocalOverlayHazeState provides hazeState) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.fillMaxSize().hazeSource(hazeState)) {
                            PolslFrostedBackdrop(
                                preset = ThemePreset.OBSIDIAN,
                                solid = true,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Row(modifier = Modifier.fillMaxSize()) {
                                Box(
                                    modifier = Modifier
                                        .width(80.dp)
                                        .fillMaxHeight()
                                        .background(Color.Black.copy(alpha = 0.22f)),
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .padding(horizontal = 24.dp, vertical = 16.dp),
                                ) {
                                    Spacer(modifier = Modifier.height(42.dp))
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(colors.surfaceCard)
                                            .border(0.75.dp, colors.borderTop, RoundedCornerShape(18.dp)),
                                    ) {
                                        WebViewFreezeFrameSurface(
                                            freezeState = WebViewFreezeState.Frozen(
                                                snapshot = fakeOutlookSnap,
                                                nativeHidden = true,
                                            ),
                                            cardBackground = colors.surfaceCard,
                                            iconTint = colors.textTertiary,
                                            textColor = colors.textSecondary,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            }
                        }
                        CommandPaletteDialog(
                            state = PolslHubUiState(
                                themePreset = ThemePreset.OBSIDIAN,
                                showCommandPalette = true,
                            ),
                            onDismiss = {},
                            onInspectLesson = {},
                            onSelectCourse = {},
                            onOpenNote = {},
                            onNewNote = {},
                            onOpenGradesTab = {},
                            onSyncAll = {},
                            onOpenOutlookWeb = {},
                            onOpenSettings = {},
                            onToggleScheduleMode = {},
                        )
                    }
                }
            }
        }
        try {
            var t = 0L
            // Bounded: Haze blur is CPU-rendered here, so keep the scene small and use only a few
            // frames with large time steps (dialog enter animation settles after ~2 frames).
            repeat(2) {
                scene.render(t)
                t += 600_000_000L
            }
            val bytes = scene.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes
            assertTrue(bytes.isNotEmpty())
            if (outputDir != null) {
                File(outputDir, "outlook_mail_freeze_frame_palette.png").writeBytes(bytes)
            }
        } finally {
            scene.close()
        }
    }

    private fun createSyntheticOutlookSnapshot(width: Int, height: Int): ImageBitmap {
        val img = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            // Outlook dark shell background
            g.color = java.awt.Color(0x1E, 0x22, 0x2A)
            g.fillRect(0, 0, width, height)
            // Top Outlook ribbon
            g.color = java.awt.Color(0x0F, 0x6C, 0xBD)
            g.fillRect(0, 0, width, 44)
            g.color = java.awt.Color.WHITE
            g.font = Font("SansSerif", Font.BOLD, 16)
            g.drawString("Outlook  |  Skrzynka odbiorcza", 20, 28)
            // Left folder pane
            g.color = java.awt.Color(0x25, 0x29, 0x33)
            g.fillRect(0, 44, 190, height - 44)
            // Message list rows
            g.color = java.awt.Color(0x2B, 0x30, 0x3C)
            g.fillRect(191, 44, 310, height - 44)
            for (i in 0..7) {
                val y = 60 + i * 70
                g.color = if (i == 1) java.awt.Color(0x1E, 0x45, 0x72) else java.awt.Color(0x33, 0x39, 0x47)
                g.fillRoundRect(202, y, 286, 58, 10, 10)
                g.color = java.awt.Color(0xEA, 0xEE, 0xF5)
                g.font = Font("SansSerif", Font.BOLD, 13)
                g.drawString("Dziekanat Politechniki Śląskiej", 214, y + 22)
                g.color = java.awt.Color(0xA6, 0xB3, 0xC6)
                g.font = Font("SansSerif", Font.PLAIN, 12)
                g.drawString("Zmiana sali wykładowej w planie zajęć", 214, y + 42)
            }
            // Reading pane
            g.color = java.awt.Color(0x20, 0x24, 0x2D)
            g.fillRect(502, 44, width - 502, height - 44)
            g.color = java.awt.Color(0xF1, 0xF5, 0xF9)
            g.font = Font("SansSerif", Font.BOLD, 18)
            g.drawString("Informacja dotycząca harmonogramu", 528, 92)
            g.color = java.awt.Color(0xC2, 0xCC, 0xDA)
            g.font = Font("SansSerif", Font.PLAIN, 14)
            g.drawString("Szanowni Studenci, zajęcia zostały przeniesione do nowej sali.", 528, 132)
        } finally {
            g.dispose()
        }
        return img.toComposeImageBitmap()
    }
}
