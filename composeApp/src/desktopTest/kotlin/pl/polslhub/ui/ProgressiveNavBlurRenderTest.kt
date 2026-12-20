package pl.polslhub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.AppDestination
import pl.polslhub.FloatingGlassPillBottomBar
import pl.polslhub.app.ThemePreset
import pl.polslhub.ui.components.ProgressiveBlurEdge
import pl.polslhub.ui.components.ProgressiveEdgeBlur
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.PolslHubTheme
import pl.polslhub.ui.theme.presetBackgroundColor
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Renders the phone bottom navigation bar over colourful scrolling content with [ProgressiveEdgeBlur]
 * in light, dark, and fallback modes, writes PNGs when POLSLHUB_QA_SCREENSHOT_DIR is set, and asserts:
 *  - rows above the band are untouched vs. a no-scrim reference
 *  - rows at the bottom (behind the gesture bar inset) are blended toward the theme background
 *  - live progressive blur actually reduces high-frequency horizontal contrast vs. gradient-only fallback
 *  - no hard horizontal seam: adjacent-row luminance delta across the fade stays small
 */
class ProgressiveNavBlurRenderTest {

    private val widthDp = 390
    private val heightDp = 844
    private val density = 2f
    private val navInsetDp = 28.dp
    private val fadeHeightDp = 116.dp

    private val widthPx = (widthDp * density).toInt()
    private val heightPx = (heightDp * density).toInt()
    private val bandHeightPx = ((fadeHeightDp + navInsetDp).value * density).toInt()
    private val bandTopY = heightPx - bandHeightPx

    private fun outputDir(): File? =
        System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")
            ?.takeIf { it.isNotBlank() }
            ?.let { File(it).apply { mkdirs() } }

    private fun renderScene(
        preset: ThemePreset,
        blurEnabled: Boolean,
        withScrim: Boolean,
        withPill: Boolean,
        stripeContent: Boolean = false,
        saveName: String? = null,
    ): Bitmap {
        val scene = ImageComposeScene(
            width = widthPx,
            height = heightPx,
            density = Density(density),
            coroutineContext = Dispatchers.Unconfined,
            content = {
                val hazeState = remember { HazeState() }
                val uiState = remember {
                    PolslHubUiState(
                        currentDestination = AppDestination.TIMETABLE,
                        themePreset = preset,
                    )
                }
                PolslHubTheme(
                    preset = preset,
                    backdropHazeState = null,
                    chromeHazeState = if (blurEnabled) hazeState else null,
                ) {
                    val colors = LocalPolslColors.current
                    val insets = WindowInsets(bottom = navInsetDp)
                    Box(Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .hazeSource(state = hazeState)
                                .background(presetBackgroundColor(preset)),
                        ) {
                            if (stripeContent) {
                                VerticalHighContrastStripes()
                            } else {
                                ColourfulFeedCards(colors.textPrimary, colors.textSecondary, colors.isLight)
                            }
                        }

                        if (withScrim) {
                            ProgressiveEdgeBlur(
                                hazeState = if (blurEnabled) hazeState else null,
                                edge = ProgressiveBlurEdge.Bottom,
                                contentHeight = fadeHeightDp,
                                systemInsets = insets,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth(),
                            )
                        }

                        if (withPill) {
                            FloatingGlassPillBottomBar(
                                state = uiState,
                                onSelectDestination = {},
                                blurScrimActive = withScrim && blurEnabled,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .windowInsetsPadding(insets)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .fillMaxWidth(),
                            )
                        }

                        // Gesture handle indicator for visual inspection of bottom-edge reach
                        if (withPill) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 10.dp)
                                    .width(124.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (colors.isLight) Color(0xFF0F172A).copy(alpha = 0.35f)
                                        else Color.White.copy(alpha = 0.42f),
                                    ),
                            )
                        }
                    }
                }
            },
        )
        try {
            var t = 0L
            repeat(5) {
                scene.render(t)
                t += 16_000_000L
            }
            val img = scene.render(t)
            val dir = outputDir()
            if (dir != null && saveName != null) {
                val bytes = img.encodeToData(EncodedImageFormat.PNG)!!.bytes
                File(dir, saveName).writeBytes(bytes)
            }
            return Bitmap.makeFromImage(img)
        } finally {
            scene.close()
        }
    }

    @Composable
    private fun VerticalHighContrastStripes() {
        val stripeColors = listOf(
            Color(0xFFEF4444),
            Color(0xFFFDE047),
            Color(0xFF2563EB),
            Color(0xFF10B981),
            Color(0xFFF97316),
            Color(0xFFEC4899),
        )
        Row(modifier = Modifier.fillMaxSize()) {
            repeat(30) { idx ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(stripeColors[idx % stripeColors.size]),
                )
            }
        }
    }

    @Composable
    private fun ColourfulFeedCards(textPrimary: Color, textSecondary: Color, isLight: Boolean) {
        val accents = listOf(
            Color(0xFF2563EB),
            Color(0xFF059669),
            Color(0xFFEA580C),
            Color(0xFF7C3AED),
            Color(0xFFE11D48),
            Color(0xFF0891B2),
            Color(0xFFD97706),
            Color(0xFF4F46E5),
            Color(0xFF16A34A),
            Color(0xFFDB2777),
        )
        val titles = listOf(
            "Algorytmy i struktury danych",
            "Analiza matematyczna II",
            "Architektura komputerów",
            "Bazy danych — laboratorium",
            "Sieci komputerowe",
            "Inżynieria oprogramowania",
            "Programowanie obiektowe",
            "Systemy operacyjne",
            "Metody numeryczne",
            "Bezpieczeństwo systemów",
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Plan zajęć — Poniedziałek",
                color = textPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            repeat(10) { idx ->
                val accent = accents[idx % accents.size]
                val cardBg = if (isLight) accent.copy(alpha = 0.22f) else accent.copy(alpha = 0.36f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardBg)
                        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 6.dp, height = 46.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = titles[idx % titles.size],
                            color = textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${8 + idx}:15 – ${9 + idx}:45  •  bud. B, sala ${204 + idx}",
                            color = textSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accent)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (idx % 2 == 0) "WYK" else "LAB",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    private fun argb(c: Int): Triple<Int, Int, Int> =
        Triple((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)

    private fun luminance(c: Int): Double {
        val (r, g, b) = argb(c)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun colorDistance(a: Int, b: Int): Double {
        val (ar, ag, ab) = argb(a)
        val (br, bg, bb) = argb(b)
        return (abs(ar - br) + abs(ag - bg) + abs(ab - bb)) / 3.0
    }

    private fun rowHorizontalGradient(bmp: Bitmap, y: Int): Double {
        var sum = 0.0
        for (x in 1 until bmp.width) {
            sum += abs(luminance(bmp.getColor(x, y)) - luminance(bmp.getColor(x - 1, y)))
        }
        return sum / (bmp.width - 1)
    }

    private fun meanRowLuminance(bmp: Bitmap, y: Int): Double {
        var sum = 0.0
        val step = 4
        var count = 0
        for (x in 0 until bmp.width step step) {
            sum += luminance(bmp.getColor(x, y))
            count++
        }
        return sum / count
    }

    @Test
    fun renderAndVerifyProgressiveBlurLightAndDark() {
        // Save full realistic mockups for visual inspection
        renderScene(ThemePreset.LIGHT, blurEnabled = true, withScrim = true, withPill = true, saveName = "nav-blur-light.png")
        renderScene(ThemePreset.OBSIDIAN, blurEnabled = true, withScrim = true, withPill = true, saveName = "nav-blur-dark.png")
        renderScene(ThemePreset.MIDNIGHT, blurEnabled = true, withScrim = true, withPill = true, saveName = "nav-blur-midnight.png")
        renderScene(ThemePreset.LIGHT, blurEnabled = false, withScrim = true, withPill = true, saveName = "nav-fallback-light.png")
        renderScene(ThemePreset.OBSIDIAN, blurEnabled = false, withScrim = true, withPill = true, saveName = "nav-fallback-dark.png")

        // Verify math on high-contrast vertical stripes without the pill
        verifyEdgeMetrics(ThemePreset.LIGHT, "light")
        verifyEdgeMetrics(ThemePreset.OBSIDIAN, "dark")
    }

    private fun verifyEdgeMetrics(preset: ThemePreset, label: String) {
        val ref = renderScene(
            preset = preset,
            blurEnabled = false,
            withScrim = false,
            withPill = false,
            stripeContent = true,
        )
        val blurred = renderScene(
            preset = preset,
            blurEnabled = true,
            withScrim = true,
            withPill = false,
            stripeContent = true,
            saveName = "nav-band-stripes-blur-$label.png",
        )
        val fallback = renderScene(
            preset = preset,
            blurEnabled = false,
            withScrim = true,
            withPill = false,
            stripeContent = true,
            saveName = "nav-band-stripes-fallback-$label.png",
        )

        // 1. Pixel rows above the band must remain unchanged vs no-scrim reference
        val aboveYs = listOf(bandTopY - 40, bandTopY - 8, bandTopY - 2)
        for (y in aboveYs) {
            var maxDiff = 0.0
            for (x in 0 until widthPx step 12) {
                val d = colorDistance(ref.getColor(x, y), blurred.getColor(x, y))
                if (d > maxDiff) maxDiff = d
            }
            assertTrue(
                maxDiff < 1.5,
                "[$label] row y=$y above band (top=$bandTopY) changed by $maxDiff vs reference",
            )
        }

        // 2. Bottom row (inside gesture bar inset) must be strongly blended toward theme background
        val bg = presetBackgroundColor(preset)
        val bgInt = (0xFF shl 24) or
            (((bg.red * 255f).toInt().coerceIn(0, 255)) shl 16) or
            (((bg.green * 255f).toInt().coerceIn(0, 255)) shl 8) or
            ((bg.blue * 255f).toInt().coerceIn(0, 255))
        val bottomY = heightPx - 2
        val sampleXs = (20 until widthPx - 20 step 20)
        val refDist = sampleXs.map { colorDistance(ref.getColor(it, bottomY), bgInt) }.average()
        val blurDist = sampleXs.map { colorDistance(blurred.getColor(it, bottomY), bgInt) }.average()
        val fallbackDist = sampleXs.map { colorDistance(fallback.getColor(it, bottomY), bgInt) }.average()
        assertTrue(
            blurDist < refDist * 0.55,
            "[$label] bottom row not sufficiently blended toward background: blurDist=$blurDist, refDist=$refDist",
        )
        assertTrue(
            fallbackDist < refDist * 0.30,
            "[$label] fallback bottom row not sufficiently tinted: fallbackDist=$fallbackDist, refDist=$refDist",
        )

        // 3. Live blur must attenuate horizontal stripe edges more than the tint-only fallback
        // Compare normalized contrast at y inside lower half of band (wait: tint alone scales delta by 1-alpha,
        // so compare ratio of contrast(blurred) / contrast(ref) vs contrast(fallback) / contrast(ref)!)
        val midY = bandTopY + (bandHeightPx * 0.72).toInt()
        val refContrast = rowHorizontalGradient(ref, midY)
        val blurContrast = rowHorizontalGradient(blurred, midY)
        val fallbackContrast = rowHorizontalGradient(fallback, midY)
        val topQuarterY = bandTopY + (bandHeightPx * 0.18).toInt()
        val upperContrast = rowHorizontalGradient(blurred, topQuarterY)

        var maxRowDelta = 0.0
        var maxRowDeltaY = -1
        for (y in (bandTopY - 4) until (heightPx - 1)) {
            val delta = abs(meanRowLuminance(blurred, y) - meanRowLuminance(blurred, y - 1))
            if (delta > maxRowDelta) {
                maxRowDelta = delta
                maxRowDeltaY = y
            }
        }
        println(
            "[$label] refContrast=${"%.3f".format(refContrast)} upperBlur=${"%.3f".format(upperContrast)} " +
                "lowerBlur=${"%.3f".format(blurContrast)} fallbackLower=${"%.3f".format(fallbackContrast)} " +
                "blurDist=${"%.2f".format(blurDist)} refDist=${"%.2f".format(refDist)} " +
                "fallbackDist=${"%.2f".format(fallbackDist)} maxRowDelta=${"%.3f".format(maxRowDelta)}@y=$maxRowDeltaY",
        )

        // Even though fallback has higher tint alpha (0.90 vs 0.66), blur kills sharp edges so blurContrast
        // should be dramatically smaller than refContrast and smaller than the tint-only fallback.
        assertTrue(
            blurContrast < refContrast * 0.18,
            "[$label] live progressive blur did not soften horizontal contrast at y=$midY: blur=$blurContrast, fallback=$fallbackContrast, ref=$refContrast",
        )
        assertTrue(
            blurContrast < fallbackContrast,
            "[$label] live progressive blur ($blurContrast) should soften horizontal edges more than tint-only fallback ($fallbackContrast)",
        )
        // Also check blur increases progressively: upper band contrast > lower band contrast
        assertTrue(
            upperContrast > blurContrast * 2.5,
            "[$label] blur is not progressive: upper($topQuarterY)=$upperContrast should be >> lower($midY)=$blurContrast",
        )

        // 4. No hard horizontal seam: adjacent-row mean luminance delta across the whole band stays small
        assertTrue(
            maxRowDelta < 3.0,
            "[$label] hard horizontal edge detected at y=$maxRowDeltaY (bandTop=$bandTopY): delta=$maxRowDelta",
        )
    }
}
