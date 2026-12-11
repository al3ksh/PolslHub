package pl.polslhub.platform

import androidx.compose.ui.graphics.ImageBitmap
import ca.weblite.webview.EmbeddedWebView
import ca.weblite.webview.Snapshots
import ca.weblite.webview.WebView
import ca.weblite.webview.WebViewAttachListener
import pl.polslhub.platform.webview2.WebView2Environment
import pl.polslhub.platform.webview2.WebViewCaptureAttempt
import pl.polslhub.platform.webview2.WebViewSnapshotCapturer
import java.awt.BorderLayout
import java.awt.Canvas
import java.awt.Color
import java.awt.GraphicsEnvironment
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import javax.swing.JFrame
import javax.swing.SwingUtilities
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Integration test against the real Microsoft Edge WebView2 runtime on Windows.
 * Automatically skipped on non-Windows, headless environments, or machines without WebView2.
 */
class RealWebView2CaptureTest {

    @Test
    fun capturesRealWebView2SurfaceWithMatchingPixels() {
        if (!WebView2Environment.isWindowsOs() ||
            GraphicsEnvironment.isHeadless() ||
            !WebView2Environment.isRuntimeAvailable()
        ) {
            println("[RealWebView2CaptureTest] Skipping: Windows/GUI/WebView2 runtime unavailable.")
            return
        }

        val tempDir = Files.createTempDirectory("polslhub-real-wv2-capture")
        val userDataDir = tempDir.resolve("profile")
        val htmlFile = tempDir.resolve("test-page.html")
        // Distinct solid blue background (#1E88E5 -> R=30, G=136, B=229) with high-contrast text.
        Files.writeString(
            htmlFile,
            """
            <!doctype html>
            <html>
            <head>
              <meta charset="utf-8" />
              <style>
                html, body {
                  margin: 0;
                  padding: 0;
                  width: 100%;
                  height: 100%;
                  background: #1E88E5;
                  color: #FFFFFF;
                  font-family: sans-serif;
                  display: flex;
                  align-items: center;
                  justify-content: center;
                }
              </style>
            </head>
            <body>
              <h1>PolslHub WebView2 Freeze-Frame Test</h1>
            </body>
            </html>
            """.trimIndent(),
        )

        var frame: JFrame? = null
        var peer: EmbeddedWebView? = null
        val attachedLatch = CountDownLatch(1)
        val attachError = AtomicReference<Throwable?>(null)
        val paintedLatch = CountDownLatch(1)

        try {
            WebView2Environment.configureUserDataFolder(userDataDir)
            WebView2Environment.configureDefaultBackgroundColor(0xFF141820.toInt())

            val canvasRef = AtomicReference<Canvas>()
            SwingUtilities.invokeAndWait {
                val canvas = Canvas().apply {
                    background = Color(0x14, 0x18, 0x20)
                }
                canvasRef.set(canvas)
                val f = JFrame("PolslHub WebView2 Real Capture Test").apply {
                    isUndecorated = true
                    isAutoRequestFocus = false
                    focusableWindowState = false
                    defaultCloseOperation = JFrame.DISPOSE_ON_CLOSE
                    layout = BorderLayout()
                    setSize(480, 360)
                    setLocation(60, 60)
                    add(canvas, BorderLayout.CENTER)
                    isVisible = true
                }
                frame = f

                val wv = EmbeddedWebView.attach(canvas, false, false)
                peer = wv
                wv.addOnBeforeLoad(
                    """
                    (function(){
                      var notify = function() {
                        if (typeof window.__polslhub_test_painted === 'function') {
                          if (typeof window.requestAnimationFrame === 'function') {
                            window.requestAnimationFrame(function() {
                              window.requestAnimationFrame(function() {
                                window.__polslhub_test_painted('ready');
                              });
                            });
                          } else {
                            window.__polslhub_test_painted('ready');
                          }
                        }
                      };
                      if (document.readyState === 'complete') {
                        notify();
                      } else {
                        window.addEventListener('load', notify);
                      }
                    })();
                    """.trimIndent(),
                )
                wv.addJavascriptCallback(
                    "__polslhub_test_painted",
                    WebView.JavascriptCallback { paintedLatch.countDown() },
                )
                wv.addOnAttachComplete(
                    object : WebViewAttachListener {
                        override fun onAttached(webView: EmbeddedWebView) {
                            webView.setBounds(0, 0, canvas.width, canvas.height)
                            webView.setVisible(true)
                            attachedLatch.countDown()
                        }

                        override fun onAttachFailed(webView: EmbeddedWebView, cause: Throwable?) {
                            attachError.set(cause ?: IllegalStateException("attach failed"))
                            attachedLatch.countDown()
                        }
                    },
                )
                wv.setBounds(0, 0, canvas.width, canvas.height)
                wv.setVisible(true)
                wv.navigate(htmlFile.toUri().toString())
            }

            assertTrue(
                attachedLatch.await(15, TimeUnit.SECONDS),
                "WebView2 did not finish attaching within 15s",
            )
            val err = attachError.get()
            assertTrue(err == null, "WebView2 attach failed: ${err?.message}")
            assertTrue(
                paintedLatch.await(15, TimeUnit.SECONDS),
                "Test HTML page did not finish load + paint within 15s",
            )
            // Let DirectComposition commit the rendered frame.
            Thread.sleep(250)

            val activeFrame = assertNotNull(frame)
            val activeCanvas = assertNotNull(canvasRef.get())
            val activePeer = assertNotNull(peer)

            val snapshotsAvailable = runCatching { Snapshots.isAvailable() }.getOrDefault(false)
            println("[RealWebView2CaptureTest] Snapshots.isAvailable()=$snapshotsAvailable, canvas=${activeCanvas.width}x${activeCanvas.height}")

            // 1. Run production WebViewSnapshotCapturer.startCapture (CapturePreview primary path).
            val prodLatch = CountDownLatch(1)
            val prodBitmapRef = AtomicReference<ImageBitmap?>(null)
            var prodElapsedMs = -1L
            val prodStartNs = System.nanoTime()

            SwingUtilities.invokeAndWait {
                val attempt = WebViewSnapshotCapturer.startCapture(
                    peer = activePeer,
                    window = activeFrame,
                    awtCanvas = activeCanvas,
                    onAsyncResult = { bmp ->
                        prodElapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - prodStartNs)
                        prodBitmapRef.set(bmp)
                        prodLatch.countDown()
                    },
                )
                if (attempt is WebViewCaptureAttempt.Immediate) {
                    prodElapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - prodStartNs)
                    prodBitmapRef.set(attempt.bitmap)
                    prodLatch.countDown()
                }
            }

            assertTrue(
                prodLatch.await(5, TimeUnit.SECONDS),
                "Production capturer did not complete within 5s",
            )
            val prodBitmap = assertNotNull(
                prodBitmapRef.get(),
                "Production capturer returned null bitmap (elapsed=${prodElapsedMs}ms)",
            )
            assertTrue(
                prodBitmap.width >= 200 && prodBitmap.height >= 150,
                "Unexpected production bitmap size: ${prodBitmap.width}x${prodBitmap.height}",
            )

            val prodMatchRatio = measureBlueBackgroundMatch(prodBitmap)
            println(
                "[RealWebView2CaptureTest] Production capture: ${prodBitmap.width}x${prodBitmap.height} " +
                    "in ${prodElapsedMs}ms, blueMatchRatio=${"%.2f".format(prodMatchRatio)}",
            )
            assertTrue(
                prodMatchRatio >= 0.50,
                "Captured bitmap appears blank or wrong color (blueMatchRatio=$prodMatchRatio, size=${prodBitmap.width}x${prodBitmap.height})",
            )

            // 2. Also measure Win32 fallback path for timing/diagnostics.
            var win32ElapsedMs = -1L
            var win32Summary = "null"
            SwingUtilities.invokeAndWait {
                val t0 = System.nanoTime()
                val win32Bmp = WebViewSnapshotCapturer.captureWithWin32(activeFrame, activeCanvas)
                win32ElapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - t0)
                if (win32Bmp != null) {
                    val ratio = measureBlueBackgroundMatch(win32Bmp)
                    win32Summary = "${win32Bmp.width}x${win32Bmp.height}, blueMatchRatio=${"%.2f".format(ratio)}"
                }
            }
            println("[RealWebView2CaptureTest] Win32 fallback diagnostic: $win32Summary in ${win32ElapsedMs}ms")
        } finally {
            runCatching {
                SwingUtilities.invokeAndWait {
                    runCatching { peer?.dispose() }
                    runCatching { frame?.dispose() }
                }
            }
            // Restore default user data folder env var for any subsequent tests.
            WebView2Environment.configureUserDataFolder()
            runCatching { WebView2Environment.clearUserDataDir(tempDir, maxAttempts = 5, retryDelayMs = 100L) }
        }
    }

    /**
     * Samples a grid of points across the bitmap and returns the fraction whose RGB matches
     * `#1E88E5` (R=30, G=136, B=229) within a generous ±24 per-channel tolerance.
     */
    private fun measureBlueBackgroundMatch(bitmap: ImageBitmap): Double {
        val w = bitmap.width
        val h = bitmap.height
        val buffer = IntArray(w * h)
        bitmap.readPixels(buffer)

        var sampled = 0
        var matched = 0
        val stepX = (w / 10).coerceAtLeast(1)
        val stepY = (h / 10).coerceAtLeast(1)
        for (y in stepY until h - stepY step stepY) {
            for (x in stepX until w - stepX step stepX) {
                val argb = buffer[y * w + x]
                val r = (argb ushr 16) and 0xFF
                val g = (argb ushr 8) and 0xFF
                val b = argb and 0xFF
                sampled++
                if (abs(r - 0x1E) <= 24 && abs(g - 0x88) <= 24 && abs(b - 0xE5) <= 24) {
                    matched++
                }
            }
        }
        return if (sampled == 0) 0.0 else matched.toDouble() / sampled.toDouble()
    }
}
