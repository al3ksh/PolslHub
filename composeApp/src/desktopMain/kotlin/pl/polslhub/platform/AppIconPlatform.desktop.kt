package pl.polslhub.platform

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import java.awt.BasicStroke
import java.awt.Color
import java.awt.GraphicsEnvironment
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.Taskbar
import java.awt.Window
import java.awt.geom.Arc2D
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.File
import java.util.prefs.Preferences
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val WINDOW_ICON_SIZES = listOf(16, 20, 24, 32, 40, 48, 64, 128, 256)

internal class DesktopIconPreferenceStore(
    private val file: File,
    private val prefsFallbackRead: () -> String? = { null },
    private val prefsWrite: (String) -> Unit = {},
) {
    fun read(): AppIconVariant {
        val fromFile = runCatching {
            if (file.isFile) file.readText(Charsets.UTF_8).trim().takeIf { it.isNotEmpty() } else null
        }.getOrNull()
        val raw = fromFile ?: runCatching { prefsFallbackRead()?.trim()?.takeIf { it.isNotEmpty() } }.getOrNull()
        return AppIconVariant.fromId(raw)
    }

    fun write(variant: AppIconVariant): Boolean {
        val fileOk = runCatching {
            file.parentFile?.mkdirs()
            file.writeText(variant.id, Charsets.UTF_8)
            true
        }.getOrDefault(false)
        val prefsOk = runCatching {
            prefsWrite(variant.id)
            true
        }.getOrDefault(false)
        return fileOk || prefsOk
    }
}

private fun defaultDesktopIconFile(): File {
    val appData = System.getenv("APPDATA")
    val dir = if (!appData.isNullOrBlank()) {
        File(appData, "PolslHub")
    } else {
        File(System.getProperty("user.home", "."), ".polslhub")
    }
    return File(dir, "app-icon.txt")
}

actual object AppIconPlatform {
    private const val KEY = "app_icon_variant"
    private val prefs: Preferences? = runCatching { Preferences.userRoot().node("pl/polslhub") }.getOrNull()
    private val store = DesktopIconPreferenceStore(
        file = defaultDesktopIconFile(),
        prefsFallbackRead = { prefs?.get(KEY, null) },
        prefsWrite = { id ->
            prefs?.put(KEY, id)
            prefs?.flush()
        },
    )
    private val selected = mutableStateOf(store.read())

    /** Observable by the desktop window / tray wiring in Main.kt. */
    val selectedState: State<AppIconVariant> get() = selected

    actual val isSupported: Boolean = true

    actual fun current(): AppIconVariant = selected.value

    actual fun apply(variant: AppIconVariant): Boolean {
        selected.value = variant
        store.write(variant)
        return true
    }
}

internal fun desktopIconResourcePath(variant: AppIconVariant, tray: Boolean = false): String {
    val size = if (tray) 64 else 256
    return "/icons/polslhub_${variant.id}_$size.png"
}

internal fun loadDesktopIconImage(variant: AppIconVariant, tray: Boolean = false): BufferedImage {
    val path = desktopIconResourcePath(variant, tray)
    val loaded = runCatching {
        AppIconPlatform::class.java.getResourceAsStream(path)?.use { stream ->
            ImageIO.read(stream)
        }
    }.getOrNull()
    return loaded ?: renderDesktopIconFallback(variant, if (tray) 64 else 256)
}

internal fun loadDesktopWindowIcons(variant: AppIconVariant): List<BufferedImage> {
    val base256 = loadDesktopIconImage(variant, tray = false)
    val base64 = loadDesktopIconImage(variant, tray = true)
    return WINDOW_ICON_SIZES.map { target ->
        when {
            target == base256.width && target == base256.height -> base256
            target == base64.width && target == base64.height -> base64
            target < base64.width -> downscaleIcon(base64, target, target)
            else -> downscaleIcon(base256, target, target)
        }
    }
}

internal fun loadDesktopTrayIconImage(variant: AppIconVariant): BufferedImage {
    val base = loadDesktopIconImage(variant, tray = true)
    if (GraphicsEnvironment.isHeadless() || !runCatching { SystemTray.isSupported() }.getOrDefault(false)) {
        return base
    }
    val traySize = runCatching { SystemTray.getSystemTray().trayIconSize }.getOrNull() ?: return base
    val targetW = traySize.width
    val targetH = traySize.height
    if (targetW <= 0 || targetH <= 0 || (targetW == base.width && targetH == base.height)) {
        return base
    }
    return downscaleIcon(base, targetW, targetH)
}

internal fun createDesktopWindowPainter(variant: AppIconVariant): BitmapPainter =
    BitmapPainter(loadDesktopIconImage(variant, tray = false).toComposeImageBitmap())

/**
 * Applies multi-resolution window icons (title bar + taskbar) and updates the platform Taskbar
 * icon when supported. Called directly because Compose Desktop's `Window(icon = ...)` caches its
 * update lambda and skips updating `icon` after initial window creation.
 */
internal fun applyDesktopWindowIcon(window: Window, variant: AppIconVariant) {
    val icons = loadDesktopWindowIcons(variant)
    val largeIcon = icons.last()
    val applyBlock = {
        runCatching { window.iconImages = icons }
        runCatching {
            if (Taskbar.isTaskbarSupported()) {
                val taskbar = Taskbar.getTaskbar()
                if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) {
                    taskbar.setIconImage(largeIcon)
                }
            }
        }
        Unit
    }
    if (SwingUtilities.isEventDispatchThread()) {
        applyBlock()
    } else {
        SwingUtilities.invokeLater(applyBlock)
    }
}

private fun downscaleIcon(src: BufferedImage, targetW: Int, targetH: Int): BufferedImage {
    var current = src
    var w = src.width
    var h = src.height
    while (w / 2 >= targetW && h / 2 >= targetH) {
        w /= 2
        h /= 2
        current = scaleStep(current, w, h)
    }
    if (w != targetW || h != targetH) {
        current = scaleStep(current, targetW, targetH)
    }
    return current
}

private fun scaleStep(src: BufferedImage, w: Int, h: Int): BufferedImage {
    val dst = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
    val g = dst.createGraphics()
    try {
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.drawImage(src, 0, 0, w, h, null)
    } finally {
        g.dispose()
    }
    return dst
}

private fun renderDesktopIconFallback(variant: AppIconVariant, size: Int): BufferedImage {
    val bg = Color(variant.background.toInt(), false)
    val fg = Color(variant.gear.toInt(), false)
    val pivot = variant.pivot?.let { Color(it.toInt(), false) }
    val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val g = image.createGraphics()
    try {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)

        val s = size.toFloat()
        val pad = s * 0.04f
        val rectSize = s - pad * 2f
        val arc = rectSize * 0.46f
        val squircle = RoundRectangle2D.Float(pad, pad, rectSize, rectSize, arc, arc)
        g.paint = bg
        g.fill(squircle)

        val cx = s * 0.5f
        val cy = s * 0.5f
        val rOuter = rectSize * 0.395f
        val rRoot = rectSize * 0.335f
        val rInner = rectSize * 0.255f
        val toothHalfAngle = 6.2
        val baseHalfAngle = 8.2

        val gearPath = Path2D.Float(Path2D.WIND_EVEN_ODD)
        for (k in 0 until 12) {
            val centerDeg = -90.0 + k * 30.0
            val a1 = centerDeg - baseHalfAngle
            val a2 = centerDeg - toothHalfAngle
            val a3 = centerDeg + toothHalfAngle
            val a4 = centerDeg + baseHalfAngle

            val p1x = cx + (rRoot * cos(a1 * PI / 180.0)).toFloat()
            val p1y = cy + (rRoot * sin(a1 * PI / 180.0)).toFloat()
            if (k == 0) {
                gearPath.moveTo(p1x, p1y)
            } else {
                val prevEnd = centerDeg - 30.0 + baseHalfAngle
                gearPath.append(
                    Arc2D.Float(cx - rRoot, cy - rRoot, rRoot * 2f, rRoot * 2f, (-prevEnd).toFloat(), (-(30.0 - 2.0 * baseHalfAngle)).toFloat(), Arc2D.OPEN),
                    true,
                )
            }
            gearPath.lineTo(cx + (rOuter * cos(a2 * PI / 180.0)).toFloat(), cy + (rOuter * sin(a2 * PI / 180.0)).toFloat())
            gearPath.append(
                Arc2D.Float(cx - rOuter, cy - rOuter, rOuter * 2f, rOuter * 2f, (-a2).toFloat(), (-(a3 - a2)).toFloat(), Arc2D.OPEN),
                true,
            )
            gearPath.lineTo(cx + (rRoot * cos(a4 * PI / 180.0)).toFloat(), cy + (rRoot * sin(a4 * PI / 180.0)).toFloat())
        }
        gearPath.append(
            Arc2D.Float(cx - rRoot, cy - rRoot, rRoot * 2f, rRoot * 2f, (-(-90.0 + 11 * 30.0 + baseHalfAngle)).toFloat(), (-(30.0 - 2.0 * baseHalfAngle)).toFloat(), Arc2D.OPEN),
            true,
        )
        gearPath.closePath()
        gearPath.append(Ellipse2D.Float(cx - rInner, cy - rInner, rInner * 2f, rInner * 2f), false)
        g.paint = fg
        g.fill(gearPath)

        g.stroke = BasicStroke(rectSize * 0.044f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(Line2D.Float(cx, cy, cx, cy - rectSize * 0.165f))
        g.draw(Line2D.Float(cx, cy, cx + rectSize * 0.135f, cy - rectSize * 0.075f))

        if (pivot != null) {
            val rPivot = rectSize * 0.042f
            g.paint = pivot
            g.fill(Ellipse2D.Float(cx - rPivot, cy - rPivot, rPivot * 2f, rPivot * 2f))
        }
    } finally {
        g.dispose()
    }
    return image
}
