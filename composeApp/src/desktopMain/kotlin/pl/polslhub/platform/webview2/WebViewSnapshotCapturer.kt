package pl.polslhub.platform.webview2

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import ca.weblite.webview.AttachState
import ca.weblite.webview.EmbeddedWebView
import ca.weblite.webview.Snapshots
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.GDI32
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinGDI
import com.sun.jna.ptr.PointerByReference
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import pl.polslhub.platform.DesktopOs
import java.awt.Component
import java.awt.Frame
import java.awt.Window
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import javax.swing.SwingUtilities
import kotlin.math.roundToInt

/**
 * Captures the live WebView2 surface into an in-memory [ImageBitmap] without ever touching disk.
 * Uses WebView2 CapturePreview via [EmbeddedWebView.takeSnapshot] when available and falls back
 * to Win32 `PrintWindow(PW_RENDERFULLCONTENT)` / `BitBlt` via JNA if needed.
 */
internal object WebViewSnapshotCapturer {
    private const val PW_CLIENTONLY = 0x00000001
    private const val PW_RENDERFULLCONTENT = 0x00000002

    private val decodeExecutor: Executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "polslhub-wv2-snapshot").apply { isDaemon = true }
    }

    fun startCapture(
        peer: EmbeddedWebView?,
        window: Window?,
        awtCanvas: Component?,
        onAsyncResult: (ImageBitmap?) -> Unit,
    ): WebViewCaptureAttempt {
        if (peer == null || window == null || awtCanvas == null) {
            return WebViewCaptureAttempt.Immediate(null)
        }
        if (!window.isShowing || !awtCanvas.isShowing || awtCanvas.width <= 1 || awtCanvas.height <= 1) {
            return WebViewCaptureAttempt.Immediate(null)
        }
        if ((window as? Frame)?.extendedState?.and(Frame.ICONIFIED) != 0) {
            return WebViewCaptureAttempt.Immediate(null)
        }
        if (runCatching { peer.attachState }.getOrNull() != AttachState.ATTACHED) {
            return WebViewCaptureAttempt.Immediate(null)
        }

        val capturePreviewAvailable = runCatching { Snapshots.isAvailable() }.getOrDefault(false)
        if (capturePreviewAvailable) {
            val cancel = capturePreviewAsync(
                peer = peer,
                onResult = { bitmap ->
                    if (bitmap != null) {
                        onAsyncResult(bitmap)
                    } else {
                        onAsyncResult(captureWithWin32(window, awtCanvas))
                    }
                },
            )
            if (cancel != null) {
                return WebViewCaptureAttempt.Async(onCancel = cancel)
            }
        }

        return WebViewCaptureAttempt.Immediate(captureWithWin32(window, awtCanvas))
    }

    /**
     * Asynchronously captures the WebView2 surface via `ICoreWebView2::CapturePreview` (PNG stream),
     * decoding off the EDT and delivering the resulting [ImageBitmap] back on the EDT.
     * Returns a cancellation callback, or `null` if CapturePreview is unavailable or could not start.
     */
    fun capturePreviewAsync(
        peer: EmbeddedWebView?,
        onResult: (ImageBitmap?) -> Unit,
    ): (() -> Unit)? {
        if (peer == null) return null
        if (runCatching { peer.attachState }.getOrNull() != AttachState.ATTACHED) return null
        if (!runCatching { Snapshots.isAvailable() }.getOrDefault(false)) return null

        val cancelled = AtomicBoolean(false)
        val future = runCatching { peer.takeSnapshot() }.getOrNull() ?: return null
        future.whenCompleteAsync(
            { buffered, err ->
                if (cancelled.get()) return@whenCompleteAsync
                val bitmap = if (err == null && buffered != null && buffered.width > 0 && buffered.height > 0) {
                    runCatching { toOpaqueBuffered(buffered).toComposeImageBitmap() }.getOrNull()
                } else {
                    null
                }
                if (cancelled.get()) return@whenCompleteAsync
                val deliver = Runnable {
                    if (!cancelled.get()) {
                        onResult(bitmap)
                    }
                }
                if (SwingUtilities.isEventDispatchThread()) {
                    deliver.run()
                } else {
                    SwingUtilities.invokeLater(deliver)
                }
            },
            decodeExecutor,
        )
        return {
            cancelled.set(true)
            future.cancel(false)
        }
    }

    /**
     * Flattens any alpha channel onto an opaque dark backing so a freeze-frame can never be
     * (partly) transparent and let a light Swing/layered-pane background show through.
     */
    internal fun toOpaqueBuffered(src: java.awt.image.BufferedImage): java.awt.image.BufferedImage {
        if (!src.colorModel.hasAlpha()) return src
        val out = java.awt.image.BufferedImage(src.width, src.height, java.awt.image.BufferedImage.TYPE_INT_RGB)
        val g = out.createGraphics()
        try {
            g.color = java.awt.Color(0x10, 0x10, 0x14)
            g.fillRect(0, 0, src.width, src.height)
            g.drawImage(src, 0, 0, null)
        } finally {
            g.dispose()
        }
        return out
    }

    internal fun captureWithWin32(window: Window, awtCanvas: Component): ImageBitmap? {
        if (!DesktopOs.isWindows) return null
        if (!window.isShowing || !awtCanvas.isShowing) return null
        if ((window as? Frame)?.extendedState?.and(Frame.ICONIFIED) != 0) return null
        if (awtCanvas.width <= 1 || awtCanvas.height <= 1) return null

        val rawPtr = runCatching { Native.getComponentPointer(window) }.getOrNull() ?: return null
        if (Pointer.nativeValue(rawPtr) == 0L) return null
        val windowHwnd = WinDef.HWND(rawPtr)

        val user32 = User32.INSTANCE
        val gdi32 = GDI32.INSTANCE
        if (!user32.IsWindowVisible(windowHwnd)) return null

        val clientRect = WinDef.RECT()
        if (!user32.GetClientRect(windowHwnd, clientRect)) return null
        val clientW = clientRect.right - clientRect.left
        val clientH = clientRect.bottom - clientRect.top
        if (clientW <= 1 || clientH <= 1) return null

        val insets = window.insets
        val logicalClientW = (window.width - insets.left - insets.right).coerceAtLeast(1)
        val logicalClientH = (window.height - insets.top - insets.bottom).coerceAtLeast(1)
        val scaleX = clientW.toDouble() / logicalClientW.toDouble()
        val scaleY = clientH.toDouble() / logicalClientH.toDouble()

        val inWindow = SwingUtilities.convertPoint(awtCanvas, 0, 0, window)
        val physX = ((inWindow.x - insets.left) * scaleX).roundToInt().coerceIn(0, clientW - 1)
        val physY = ((inWindow.y - insets.top) * scaleY).roundToInt().coerceIn(0, clientH - 1)
        val physW = (awtCanvas.width * scaleX).roundToInt().coerceIn(1, clientW - physX)
        val physH = (awtCanvas.height * scaleY).roundToInt().coerceIn(1, clientH - physY)
        if (physW <= 1 || physH <= 1) return null

        var hdcWindow: WinDef.HDC? = null
        var hdcMem: WinDef.HDC? = null
        var hBitmap: WinDef.HBITMAP? = null
        var oldObj: com.sun.jna.platform.win32.WinNT.HANDLE? = null

        return try {
            hdcWindow = user32.GetDC(windowHwnd) ?: return null
            hdcMem = gdi32.CreateCompatibleDC(hdcWindow) ?: return null

            val bmi = WinGDI.BITMAPINFO(1)
            bmi.bmiHeader.biSize = bmi.bmiHeader.size()
            bmi.bmiHeader.biWidth = clientW
            bmi.bmiHeader.biHeight = -clientH // top-down DIB
            bmi.bmiHeader.biPlanes = 1
            bmi.bmiHeader.biBitCount = 32
            bmi.bmiHeader.biCompression = WinGDI.BI_RGB

            val ppvBits = PointerByReference()
            hBitmap = gdi32.CreateDIBSection(hdcMem, bmi, WinGDI.DIB_RGB_COLORS, ppvBits, null, 0)
                ?: return null
            oldObj = gdi32.SelectObject(hdcMem, hBitmap)

            val captured = user32.PrintWindow(windowHwnd, hdcMem, PW_CLIENTONLY or PW_RENDERFULLCONTENT) ||
                gdi32.BitBlt(hdcMem, 0, 0, clientW, clientH, hdcWindow, 0, 0, GDI32.SRCCOPY)
            if (!captured) return null

            val bitsPtr = ppvBits.value ?: return null
            val rowBytes = physW * 4
            val strideBytes = clientW.toLong() * 4L
            val xOffsetBytes = physX.toLong() * 4L
            val pixels = ByteArray(physH * rowBytes)
            for (row in 0 until physH) {
                bitsPtr.read(
                    (physY + row).toLong() * strideBytes + xOffsetBytes,
                    pixels,
                    row * rowBytes,
                    rowBytes,
                )
            }

            val imageInfo = ImageInfo(
                width = physW,
                height = physH,
                colorType = ColorType.BGRA_8888,
                alphaType = ColorAlphaType.OPAQUE,
            )
            val skiaBitmap = Bitmap()
            if (!skiaBitmap.installPixels(imageInfo, pixels, rowBytes)) {
                skiaBitmap.close()
                return null
            }
            skiaBitmap.setImmutable()
            skiaBitmap.asComposeImageBitmap()
        } catch (_: Throwable) {
            null
        } finally {
            if (hdcMem != null && oldObj != null) {
                runCatching { gdi32.SelectObject(hdcMem, oldObj) }
            }
            if (hBitmap != null) {
                runCatching { gdi32.DeleteObject(hBitmap) }
            }
            if (hdcMem != null) {
                runCatching { gdi32.DeleteDC(hdcMem) }
            }
            if (hdcWindow != null) {
                runCatching { user32.ReleaseDC(windowHwnd, hdcWindow) }
            }
        }
    }
}
