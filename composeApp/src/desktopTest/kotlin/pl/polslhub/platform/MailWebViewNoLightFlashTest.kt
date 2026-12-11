package pl.polslhub.platform

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import pl.polslhub.app.ThemePreset
import pl.polslhub.platform.webview2.WebView2Environment
import pl.polslhub.ui.components.GlassDialog
import pl.polslhub.ui.components.LocalOverlayHazeState
import pl.polslhub.ui.components.OverlayVisibilityTracker
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.PolslHubTheme
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Robot
import java.awt.image.BufferedImage
import java.net.URLEncoder
import java.nio.file.Files
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Real-window regression test (Windows + WebView2 only): hosts the production
 * [EmbeddedOutlookWebView] in a visible [ComposeWindow] with a dark local page and samples the
 * actual screen with [Robot] while the Mail area goes through: first open, overlay open/close,
 * dialog open/close, and "switch to another tab and back". No light pixel may ever appear in the
 * mail area, and while an overlay is open the area must still show the (frozen) page colors.
 */
class MailWebViewNoLightFlashTest {

    private val pageBg = intArrayOf(0x10, 0x18, 0x26)
    private val pageBlock = intArrayOf(0x1E, 0x4A, 0x82)
    private val otherTabBg = Color(0xFF0D1117)

    private class Sample(val label: String, val maxChannel: Int, val brightFraction: Double, val blueFraction: Double, val avg: IntArray)

    @Test
    fun mailAreaNeverShowsLightPixelsAndFreezeFrameStaysVisible() {
        System.setProperty("sun.awt.noerasebackground", "true")
        System.setProperty("sun.awt.erasebackgroundonresize", "false")
        if (!WebView2Environment.isWindowsOs() ||
            GraphicsEnvironment.isHeadless() ||
            !WebView2Environment.isRuntimeAvailable()
        ) {
            println("[MailWebViewNoLightFlashTest] Skipping: Windows/GUI/WebView2 runtime unavailable.")
            return
        }

        val tempDir = Files.createTempDirectory("polslhub-mail-noflash")
        System.setProperty(WebView2Environment.USER_DATA_DIR_PROPERTY, tempDir.resolve("profile").toString())
        val html = "<!doctype html><html><body style=\"margin:0;background:#101826\">" +
            "<div style=\"position:fixed;left:8%;top:10%;width:40%;height:55%;background:#1E4A82\"></div>" +
            "<div style=\"position:fixed;left:55%;top:40%;width:35%;height:45%;background:#16324F\"></div>" +
            "</body></html>"
        val url = "data:text/html;charset=utf-8," + URLEncoder.encode(html, "UTF-8").replace("+", "%20")

        var tab by mutableStateOf("mail")
        var showDialog by mutableStateOf(false)
        val mailBounds = java.util.concurrent.atomic.AtomicReference<Rectangle?>(null)
        var window: ComposeWindow? = null
        val robot = Robot()
        val samples = mutableListOf<Sample>()
        val failures = mutableListOf<String>()

        try {
            SwingUtilities.invokeAndWait {
                val w = ComposeWindow()
                window = w
                w.title = "PolslHub mail flash test"
                w.setSize(1000, 680)
                w.setLocation(40, 40)
                w.background = java.awt.Color(0x0D, 0x11, 0x17)
                w.contentPane.background = java.awt.Color(0x0D, 0x11, 0x17)
                w.setContent {
                    PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                        val colors = LocalPolslColors.current
                        val hazeState = remember { HazeState() }
                        CompositionLocalProvider(LocalOverlayHazeState provides hazeState) {
                            Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0D1117))) {
                                Box(modifier = Modifier.fillMaxSize().hazeSource(hazeState)) {
                                    if (tab == "mail") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 24.dp)
                                                .background(colors.surfaceCard)
                                                .onGloballyPositioned { c ->
                                                    val p = c.positionInWindow()
                                                    mailBounds.set(
                                                        Rectangle(p.x.toInt(), p.y.toInt(), c.size.width, c.size.height),
                                                    )
                                                },
                                        ) {
                                            EmbeddedOutlookWebView(
                                                url = url,
                                                reloadTrigger = 0,
                                                backTrigger = 0,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    } else {
                                        Box(modifier = Modifier.fillMaxSize().background(otherTabBg))
                                    }
                                }
                                GlassDialog(
                                    visible = showDialog,
                                    onDismissRequest = { showDialog = false },
                                    title = "Test",
                                    subtitle = "Dialog nad poczta",
                                ) { Text("x") }
                            }
                        }
                    }
                }
                w.isAlwaysOnTop = true // keep other apps from covering the captured screen area
                w.isVisible = true
                w.toFront()
            }

            val win = window!!

            fun mailRectOnScreen(): Rectangle? {
                val b = mailBounds.get() ?: return null
                var origin = java.awt.Point(0, 0)
                SwingUtilities.invokeAndWait { origin = win.contentPane.locationOnScreen }
                val scale = win.graphicsConfiguration?.defaultTransform?.scaleX ?: 1.0
                return Rectangle(
                    origin.x + (b.x / scale).toInt(),
                    origin.y + (b.y / scale).toInt(),
                    (b.width / scale).toInt(),
                    (b.height / scale).toInt(),
                )
            }

            fun analyse(label: String, img: BufferedImage, inner: Rectangle? = null): Sample {
                val r = inner ?: Rectangle(0, 0, img.width, img.height)
                var maxCh = 0
                var bright = 0
                var blue = 0
                var n = 0
                var sr = 0L
                var sg = 0L
                var sb = 0L
                var y = r.y
                while (y < r.y + r.height) {
                    var x = r.x
                    while (x < r.x + r.width) {
                        val p = img.getRGB(x, y)
                        val rr = (p shr 16) and 0xFF
                        val gg = (p shr 8) and 0xFF
                        val bb = p and 0xFF
                        val m = maxOf(rr, gg, bb)
                        if (m > maxCh) maxCh = m
                        if (m > BRIGHT_THRESHOLD) bright++
                        if (bb > rr + 30 && bb > 70) blue++
                        sr += rr
                        sg += gg
                        sb += bb
                        n++
                        x += 3
                    }
                    y += 3
                }
                return Sample(
                    label, maxCh, bright.toDouble() / n, blue.toDouble() / n,
                    intArrayOf((sr / n).toInt(), (sg / n).toInt(), (sb / n).toInt()),
                )
            }

            // Never sample a minimized/occluded window: restore it and retry instead of judging garbage.
            fun ensureFront() {
                repeat(20) {
                    var ok = false
                    SwingUtilities.invokeAndWait {
                        if ((win.extendedState and java.awt.Frame.ICONIFIED) != 0) {
                            win.extendedState = win.extendedState and java.awt.Frame.ICONIFIED.inv()
                        }
                        if (!win.isAlwaysOnTop) win.isAlwaysOnTop = true
                        win.toFront()
                        ok = win.isShowing && (win.extendedState and java.awt.Frame.ICONIFIED) == 0
                    }
                    if (ok) return
                    Thread.sleep(100)
                }
                error("Test window could not be restored from minimized state")
            }

            fun capture(label: String): Sample {
                ensureFront()
                val rect = mailRectOnScreen() ?: Rectangle(60, 100, 600, 400)
                // inset a few px to ignore rounded corners / border anti-aliasing at the card edge
                val img = robot.createScreenCapture(rect)
                val s = analyse(label, img, Rectangle(6, 6, img.width - 12, img.height - 12))
                samples += s
                return s
            }

            fun burst(label: String, durationMs: Long, expectNoLight: Boolean = true) {
                val end = System.nanoTime() + durationMs * 1_000_000
                var i = 0
                while (System.nanoTime() < end) {
                    val s = capture("$label#$i")
                    if (expectNoLight && s.brightFraction > MAX_BRIGHT_FRACTION) {
                        failures += "${s.label}: light pixel max=${s.maxChannel} frac=${"%.3f".format(s.brightFraction)} avg=${s.avg.joinToString()}"
                    }
                    i++
                }
            }


            // Tight-loop sampler: one Robot, small region, no sleeps, no EDT round trips. Catches 1-2 frame flashes.
            fun fastBurst(label: String, durationMs: Long, trigger: () -> Unit) {
                ensureFront()
                val full = mailRectOnScreen() ?: Rectangle(60, 100, 600, 400)
                val region = Rectangle(full.x + 12, full.y + full.height - 150, minOf(170, full.width / 4), 130)
                trigger()
                val end = System.nanoTime() + durationMs * 1_000_000
                var frames = 0
                var flashFrames = 0
                var worst = 0.0
                var firstFlashMs = -1L
                val t0 = System.nanoTime()
                val px = IntArray(region.width * region.height)
                while (System.nanoTime() < end) {
                    val img = robot.createScreenCapture(region)
                    img.getRGB(0, 0, region.width, region.height, px, 0, region.width)
                    var bright = 0
                    for (p in px) {
                        if (maxOf((p shr 16) and 0xFF, (p shr 8) and 0xFF, p and 0xFF) > BRIGHT_THRESHOLD) bright++
                    }
                    val frac = bright.toDouble() / px.size
                    frames++
                    if (frac > MAX_BRIGHT_FRACTION) {
                        flashFrames++
                        if (firstFlashMs < 0) firstFlashMs = (System.nanoTime() - t0) / 1_000_000
                        if (frac > worst) worst = frac
                    }
                }
                println("[MailWebViewNoLightFlashTest] FAST $label: frames=$frames flashFrames=$flashFrames worstBright=${"%.3f".format(worst)} firstFlashAtMs=$firstFlashMs")
                if (flashFrames > 0) failures += "FAST $label: $flashFrames/$frames frames with >2% bright pixels (worst ${"%.3f".format(worst)}, first at ${firstFlashMs}ms)"
            }

            // --- First open: sample from the very beginning until the page is visibly painted.
            val openDeadline = System.nanoTime() + 25_000L * 1_000_000
            var painted = false
            var openIdx = 0
            while (System.nanoTime() < openDeadline) {
                if (mailBounds.get() == null) {
                    Thread.sleep(20)
                    continue
                }
                val s = capture("first-open#$openIdx")
                openIdx++
                if (s.brightFraction > MAX_BRIGHT_FRACTION) {
                    failures += "${s.label}: light pixel max=${s.maxChannel} frac=${"%.3f".format(s.brightFraction)} avg=${s.avg.joinToString()}"
                }
                if (s.blueFraction > 0.15) {
                    painted = true
                    break
                }
            }
            assertTrue(painted, "WebView page did not become visible within 25s. Samples: ${describe(samples)}")
            Thread.sleep(400)
            val baseline = capture("baseline")
            println("[MailWebViewNoLightFlashTest] baseline avg=${baseline.avg.joinToString()} blue=${"%.2f".format(baseline.blueFraction)} max=${baseline.maxChannel}")

            // --- (a) overlay open (dialog -> OverlayVisibilityTracker -> freeze-frame path)
            fastBurst("dialog-open", 500) { SwingUtilities.invokeLater { showDialog = true } }
            burst("dialog-open", 700)
            val underOverlay = capture("dialog-steady")
            println("[MailWebViewNoLightFlashTest] under dialog avg=${underOverlay.avg.joinToString()} blue=${"%.2f".format(underOverlay.blueFraction)} max=${underOverlay.maxChannel}")
            // Frozen+blurred page: dimmed but still tinted like the page (blue > red), not a flat box.
            assertTrue(
                underOverlay.avg[2] - underOverlay.avg[0] >= 16 && underOverlay.avg[2] < 120,
                "Under overlay the frozen page is not visible (gray/blank box?): avg=${underOverlay.avg.joinToString()} baseline=${baseline.avg.joinToString()}",
            )

            fastBurst("dialog-close", 500) { SwingUtilities.invokeLater { showDialog = false } }
            burst("dialog-close", 700)
            val afterClose = capture("after-dialog-close")
            assertTrue(afterClose.blueFraction > baseline.blueFraction * 0.5, "Page not restored after dialog close: ${afterClose.blueFraction}")

            // --- (b) switch away and back
            fastBurst("tab-away", 500) { SwingUtilities.invokeLater { tab = "other" } }
            burst("tab-away", 700)
            fastBurst("tab-back", 800) { SwingUtilities.invokeLater { tab = "mail" } }
            burst("tab-back", 2000)
            val afterBack = capture("after-back")
            println("[MailWebViewNoLightFlashTest] after back avg=${afterBack.avg.joinToString()} blue=${"%.2f".format(afterBack.blueFraction)}")

            // --- overlay once more with Ctrl-K-like pure tracker overlay (no dialog window)
            val id = 424242
            fastBurst("tracker-open", 500) { SwingUtilities.invokeLater { OverlayVisibilityTracker.setActive(id, true) } }
            burst("tracker-open", 600)
            val trackerSteady = capture("tracker-steady")
            fastBurst("tracker-close", 500) { SwingUtilities.invokeLater { OverlayVisibilityTracker.setActive(id, false) } }
            burst("tracker-close", 600)

            val maxSeen = samples.maxOf { it.maxChannel }
            println(
                "[MailWebViewNoLightFlashTest] samples=${samples.size} maxChannelSeen=$maxSeen " +
                    "trackerSteady(blue=${"%.2f".format(trackerSteady.blueFraction)}, avg=${trackerSteady.avg.joinToString()}) " +
                    "failures=${failures.size}",
            )
            assertTrue(failures.isEmpty(), "Light pixels appeared in mail area:\n" + failures.take(15).joinToString("\n"))
        } finally {
            runCatching { SwingUtilities.invokeAndWait { OverlayVisibilityTracker.setActive(424242, false) } }
            runCatching { SwingUtilities.invokeAndWait { window?.dispose() } }
            System.clearProperty(WebView2Environment.USER_DATA_DIR_PROPERTY)
            WebView2Environment.configureUserDataFolder()
            runCatching { WebView2Environment.clearUserDataDir(tempDir, maxAttempts = 5, retryDelayMs = 100L) }
        }
    }

    private fun describe(samples: List<Sample>): String =
        samples.takeLast(8).joinToString { "${it.label}(max=${it.maxChannel},blue=${"%.2f".format(it.blueFraction)})" }

    private companion object {
        const val BRIGHT_THRESHOLD = 140

        /** Dialog title/text may legitimately be bright; a flat light box would be ~1.0. */
        const val MAX_BRIGHT_FRACTION = 0.02
    }
}
