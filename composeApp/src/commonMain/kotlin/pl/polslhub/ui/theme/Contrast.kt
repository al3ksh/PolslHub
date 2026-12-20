package pl.polslhub.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import kotlin.math.pow

/** WCAG relative luminance of an opaque colour. */
fun relativeLuminance(c: Color): Float {
    fun lin(v: Float): Float = if (v <= 0.03928f) v / 12.92f else ((v + 0.055f) / 1.055f).toDouble().pow(2.4).toFloat()
    return 0.2126f * lin(c.red) + 0.7152f * lin(c.green) + 0.0722f * lin(c.blue)
}

/** WCAG contrast ratio (1..21) between two opaque colours. */
fun contrastRatio(a: Color, b: Color): Float {
    val la = relativeLuminance(a)
    val lb = relativeLuminance(b)
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

private val DarkOnFill = Color(0xFF0A0A0C)

/** Text/icon colour for a solid [fill]: white when it reads at >= 4.5:1, otherwise near-black. */
fun readableOn(fill: Color): Color =
    if (contrastRatio(Color.White, fill) >= 4.5f) Color.White else DarkOnFill

/**
 * Text/icon colour for [fill] drawn over [backdrop]: when [fill] is translucent, composites it
 * over [backdrop] first so contrast is evaluated against the actual rendered surface.
 */
fun readableOn(fill: Color, backdrop: Color): Color {
    val effective = if (fill.alpha < 0.999f) fill.compositeOver(backdrop) else fill
    return readableOn(effective)
}
