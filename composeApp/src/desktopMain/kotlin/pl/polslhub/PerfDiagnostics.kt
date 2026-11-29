package pl.polslhub

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.awt.ComposeWindow
import org.jetbrains.skiko.SkiaLayer
import java.awt.Component
import java.awt.Container

/**
 * Opt-in desktop performance diagnostics. Everything here is inert unless the env var is set:
 *  - POLSLHUB_FPS=1      logs render API + adapter at startup and fps / max frame ms / slow frames each second
 *  - POLSLHUB_NO_BLUR=1  disables Haze live blur (see [pl.polslhub.ui.theme.PerfFlags])
 */
internal object DesktopPerf {
    val fpsEnabled: Boolean = System.getenv("POLSLHUB_FPS") == "1"

    fun logRenderInfo(window: ComposeWindow) {
        if (!fpsEnabled) return
        val layer = findSkiaLayer(window)
        println("[perf] skiko.renderApi property = ${System.getProperty("skiko.renderApi") ?: "<unset>"}")
        println("[perf] ComposeWindow.renderApi = ${runCatching { window.renderApi }.getOrNull()}")
        println("[perf] SkiaLayer.renderApi = ${layer?.renderApi}")
        println("[perf] SkiaLayer.renderInfo = ${runCatching { layer?.renderInfo }.getOrNull()}")
        println("[perf] os=${System.getProperty("os.name")} java=${System.getProperty("java.version")} noBlur=${pl.polslhub.ui.theme.PerfFlags.noBlur}")
        println("[perf] windowHandle=${runCatching { window.windowHandle }.getOrNull()} contentScale=${layer?.contentScale}")
    }

    private fun findSkiaLayer(c: Component): SkiaLayer? {
        if (c is SkiaLayer) return c
        if (c is Container) for (child in c.components) findSkiaLayer(child)?.let { return it }
        return null
    }
}

/** Leaf composable: only ever composed when POLSLHUB_FPS=1. Loops on frame clock and prints stats once a second. */
@Composable
internal fun FpsLogger() {
    LaunchedEffect(Unit) {
        var windowStart = 0L
        var last = 0L
        var frames = 0
        var maxMs = 0.0
        var slow = 0
        while (true) {
            val now = withFrameNanos { it }
            if (last != 0L) {
                val ms = (now - last) / 1_000_000.0
                if (ms > maxMs) maxMs = ms
                if (ms > 20.0) slow++
                frames++
            } else {
                windowStart = now
            }
            last = now
            if (now - windowStart >= 1_000_000_000L) {
                val secs = (now - windowStart) / 1e9
                println("[perf] fps=%.1f maxFrameMs=%.1f framesOver20ms=%d".format(frames / secs, maxMs, slow))
                windowStart = now
                frames = 0
                maxMs = 0.0
                slow = 0
            }
        }
    }
}
