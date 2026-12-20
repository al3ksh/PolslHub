package pl.polslhub.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.AppDestination
import pl.polslhub.PhoneFloatingBottomNav
import pl.polslhub.app.ThemePreset
import pl.polslhub.ui.components.ProgressiveBlurEdge
import pl.polslhub.ui.components.ProgressiveEdgeBlur
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.PerfFlags
import pl.polslhub.ui.theme.PolslHubTheme
import pl.polslhub.ui.theme.presetBackgroundColor
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Renders the phone floating bottom navbar ([PhoneFloatingBottomNav]) over colourful content and
 * high-contrast test patterns, writes QA PNGs when `POLSLHUB_QA_SCREENSHOT_DIR` is set, and verifies:
 *  - rows above the pill top edge are pixel-identical to the no-nav reference (no blur band above the pill)
 *  - the pill interior is strongly blurred (low horizontal contrast) while lightly tinted so behind-content
 *    colours (hue/chroma) visibly bleed through
 *  - bottom-edge rows (below the pill / behind the gesture bar) are blurred in live mode
 *  - fallback mode (no live blur / [PerfFlags.noBlur]) renders an opaque pill with no background band
 */
class ProgressiveNavBlurRenderTest {

    private val widthDp = 390
    private val heightDp = 844
    private val density = 2f
    private val navInsetDp = 28.dp

    private val widthPx = (widthDp * density).toInt()
    private val heightPx = (heightDp * density).toInt()

    private data class RenderedNav(
        val bitmap: Bitmap,
        val navTopY: Int,
        val navBottomY: Int,
    )

    private fun outputDir(): File? =
        System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")
            ?.takeIf { it.isNotBlank() }
            ?.let { File(it).apply { mkdirs() } }

    private fun renderNavScene(
        preset: ThemePreset,
        blurEnabled: Boolean,
        withNav: Boolean,
        stripeContent: Boolean = false,
        solidBackdrop: Color? = null,
        sceneWidthDp: Int = widthDp,
        sceneHeightDp: Int = heightDp,
        sceneDensity: Float = density,
        settleFrames: Int = 2,
        saveName: String? = null,
    ): RenderedNav {
        val wPx = (sceneWidthDp * sceneDensity).toInt()
        val hPx = (sceneHeightDp * sceneDensity).toInt()
        var navTop = -1
        var navBottom = -1
        val scene = ImageComposeScene(
            width = wPx,
            height = hPx,
            density = Density(sceneDensity),
            coroutineContext = Dispatchers.Unconfined,
            content = {
                val hazeState = remember { HazeState() }
                val uiState = remember {
                    PolslHubUiState(
                        currentDestination = AppDestination.TIMETABLE,
                        themePreset = preset,
                        overlayBlurEnabled = blurEnabled,
                    )
                }
                PolslHubTheme(
                    preset = preset,
                    backdropHazeState = null,
                    chromeHazeState = if (blurEnabled) hazeState else null,
                ) {
                    val colors = LocalPolslColors.current
                    Box(Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .hazeSource(state = hazeState)
                                .background(solidBackdrop ?: presetBackgroundColor(preset)),
                        ) {
                            when {
                                solidBackdrop != null -> Unit
                                stripeContent -> VerticalHighContrastStripes()
                                else -> ColourfulPhotoFeed(colors.textPrimary, colors.textSecondary, colors.isLight)
                            }
                        }

                        if (withNav) {
                            PhoneFloatingBottomNav(
                                state = uiState,
                                onSelectDestination = {},
                                liveBlurEnabled = blurEnabled,
                                navigationBarsInsets = WindowInsets(bottom = navInsetDp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .onGloballyPositioned { coords ->
                                        val b = coords.boundsInRoot()
                                        navTop = b.top.toInt()
                                        navBottom = b.bottom.toInt()
                                    },
                            )

                            // Gesture handle indicator for visual inspection of bottom-edge reach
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
            repeat(settleFrames) {
                scene.render(t)
                t += 16_000_000L
            }
            val img = scene.render(t)
            val dir = outputDir()
            if (dir != null && saveName != null) {
                val bytes = img.encodeToData(EncodedImageFormat.PNG)!!.bytes
                File(dir, saveName).writeBytes(bytes)
            }
            return RenderedNav(Bitmap.makeFromImage(img), navTop, navBottom)
        } finally {
            scene.close()
        }
    }

    private fun renderTopEdgeScene(
        preset: ThemePreset,
        blurEnabled: Boolean,
        withScrim: Boolean,
    ): Bitmap {
        val scene = ImageComposeScene(
            width = widthPx,
            height = heightPx,
            density = Density(density),
            coroutineContext = Dispatchers.Unconfined,
            content = {
                val hazeState = remember { HazeState() }
                PolslHubTheme(
                    preset = preset,
                    backdropHazeState = null,
                    chromeHazeState = if (blurEnabled) hazeState else null,
                ) {
                    Box(Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .hazeSource(state = hazeState)
                                .background(presetBackgroundColor(preset)),
                        ) {
                            VerticalHighContrastStripes()
                        }
                        if (withScrim) {
                            ProgressiveEdgeBlur(
                                hazeState = if (blurEnabled) hazeState else null,
                                edge = ProgressiveBlurEdge.Top,
                                contentHeight = 72.dp,
                                systemInsets = WindowInsets(top = navInsetDp),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth(),
                            )
                        }
                    }
                }
            },
        )
        try {
            scene.render(0L)
            scene.render(16_000_000L)
            return Bitmap.makeFromImage(scene.render(32_000_000L))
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

    /**
     * Realistic phone feed with colourful lesson cards above and a vivid photo-like multi-hue
     * graphic card running directly behind the floating bottom pill so colour bleed-through and
     * sharp-to-blurred boundaries are immediately visible in QA PNGs.
     */
    @Composable
    private fun ColourfulPhotoFeed(textPrimary: Color, textSecondary: Color, isLight: Boolean) {
        val accents = listOf(
            Color(0xFF2563EB),
            Color(0xFF059669),
            Color(0xFFEA580C),
            Color(0xFF7C3AED),
            Color(0xFFE11D48),
            Color(0xFF0891B2),
        )
        val titles = listOf(
            "Algorytmy i struktury danych",
            "Analiza matematyczna II",
            "Architektura komputerów",
            "Bazy danych — laboratorium",
            "Sieci komputerowe",
            "Inżynieria oprogramowania",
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
            repeat(5) { idx ->
                val accent = accents[idx % accents.size]
                val cardBg = if (isLight) accent.copy(alpha = 0.22f) else accent.copy(alpha = 0.34f)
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
                            .size(width = 6.dp, height = 44.dp)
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

            // Photo-like vivid colour card spanning across the bottom pill & gesture area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp)),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    drawRect(
                        brush = Brush.linearGradient(
                            colorStops = arrayOf(
                                0.00f to Color(0xFF1D4ED8),
                                0.32f to Color(0xFF7C3AED),
                                0.62f to Color(0xFFEA580C),
                                1.00f to Color(0xFFF59E0B),
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(w, h),
                        ),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFF97316), Color(0xFFDC2626).copy(alpha = 0.65f), Color.Transparent),
                            center = Offset(w * 0.24f, h * 0.68f),
                            radius = w * 0.45f,
                        ),
                        center = Offset(w * 0.24f, h * 0.68f),
                        radius = w * 0.45f,
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF38BDF8), Color(0xFF2563EB).copy(alpha = 0.7f), Color.Transparent),
                            center = Offset(w * 0.78f, h * 0.72f),
                            radius = w * 0.48f,
                        ),
                        center = Offset(w * 0.78f, h * 0.72f),
                        radius = w * 0.48f,
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFDE047), Color(0xFFFB923C).copy(alpha = 0.5f), Color.Transparent),
                            center = Offset(w * 0.52f, h * 0.55f),
                            radius = w * 0.32f,
                        ),
                        center = Offset(w * 0.52f, h * 0.55f),
                        radius = w * 0.32f,
                    )
                    // Sharp geometric stripes in the photo so sharp-vs-blurred boundary at pill top is unmistakable
                    val stripeCount = 12
                    for (i in 0 until stripeCount) {
                        val x = w * (i + 0.5f) / stripeCount
                        drawLine(
                            color = Color.White.copy(alpha = 0.35f),
                            start = Offset(x, 0f),
                            end = Offset(x, h),
                            strokeWidth = 3f,
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp),
                ) {
                    Text(
                        text = "Kampus Politechniki Śląskiej",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Wydarzenie studenckie • Gliwice, ul. Akademicka 2A",
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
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

    private fun chroma(c: Int): Int {
        val (r, g, b) = argb(c)
        return max(r, max(g, b)) - min(r, min(g, b))
    }

    private fun colorDistance(a: Int, b: Int): Double {
        val (ar, ag, ab) = argb(a)
        val (br, bg, bb) = argb(b)
        return (abs(ar - br) + abs(ag - bg) + abs(ab - bb)) / 3.0
    }

    private fun rowHorizontalGradient(bmp: Bitmap, y: Int, xStart: Int = 1, xEnd: Int = bmp.width): Double {
        var sum = 0.0
        val start = xStart.coerceAtLeast(1)
        val end = xEnd.coerceAtMost(bmp.width)
        for (x in start until end) {
            sum += abs(luminance(bmp.getColor(x, y)) - luminance(bmp.getColor(x - 1, y)))
        }
        return sum / (end - start).coerceAtLeast(1)
    }

    private fun withBlurFlag(noBlur: Boolean, block: () -> Unit) {
        val previous = PerfFlags.noBlur
        PerfFlags.noBlur = noBlur
        try {
            block()
        } finally {
            PerfFlags.noBlur = previous
        }
    }

    private fun presetBackgroundArgb(preset: ThemePreset): Int {
        val bg = presetBackgroundColor(preset)
        return (0xFF shl 24) or
            (((bg.red * 255f).toInt().coerceIn(0, 255)) shl 16) or
            (((bg.green * 255f).toInt().coerceIn(0, 255)) shl 8) or
            ((bg.blue * 255f).toInt().coerceIn(0, 255))
    }

    @Test
    fun renderAndVerifyPillBlurLightDarkAndMidnight() = withBlurFlag(noBlur = false) {
        if (outputDir() != null) {
            renderNavScene(ThemePreset.LIGHT, blurEnabled = true, withNav = true, saveName = "nav-blur-light.png")
            renderNavScene(ThemePreset.OBSIDIAN, blurEnabled = true, withNav = true, saveName = "nav-blur-dark.png")
            renderNavScene(ThemePreset.MIDNIGHT, blurEnabled = true, withNav = true, saveName = "nav-blur-midnight.png")
            renderNavScene(ThemePreset.LIGHT, blurEnabled = false, withNav = true, saveName = "nav-fallback-light.png")
            renderNavScene(ThemePreset.OBSIDIAN, blurEnabled = false, withNav = true, saveName = "nav-fallback-dark.png")
        }

        verifyLiveNavBlur(ThemePreset.LIGHT, "light")
        verifyLiveNavBlur(ThemePreset.OBSIDIAN, "dark")
        verifyLiveNavBlur(ThemePreset.MIDNIGHT, "midnight")
    }

    private fun verifyLiveNavBlur(preset: ThemePreset, label: String) {
        val ref = renderNavScene(
            preset = preset,
            blurEnabled = false,
            withNav = false,
            stripeContent = true,
        )
        val live = renderNavScene(
            preset = preset,
            blurEnabled = true,
            withNav = true,
            stripeContent = true,
            saveName = "nav-stripes-blur-$label.png",
        )
        assertTrue(live.navTopY > 0 && live.navTopY < heightPx, "[$label] invalid navTopY=${live.navTopY}")

        // 1. Rows above the pill top edge (allowing <=4dp feather) must be pixel-identical to no-blur reference
        val maxFeatherPx = (4f * density).toInt()
        val aboveYs = listOf(
            live.navTopY - 40,
            live.navTopY - maxFeatherPx - 2,
            live.navTopY - 2,
        )
        for (y in aboveYs) {
            var maxDiff = 0.0
            for (x in 0 until widthPx step 8) {
                val d = colorDistance(ref.bitmap.getColor(x, y), live.bitmap.getColor(x, y))
                if (d > maxDiff) maxDiff = d
            }
            assertTrue(
                maxDiff < 1.5,
                "[$label] row y=$y above pill top (${live.navTopY}) changed by $maxDiff vs reference (blur leaked above pill)",
            )
        }

        // 2. Pill interior must be strongly blurred (low horizontal contrast on stripes).
        // Sample near the bottom edge inside the pill (below text baseline, above border) so icons/text don't skew contrast.
        val pillInteriorY = live.navTopY + (4f * density).toInt()
        val pillXStart = (28f * density).toInt()
        val pillXEnd = widthPx - (28f * density).toInt()
        val refPillContrast = rowHorizontalGradient(ref.bitmap, pillInteriorY, pillXStart, pillXEnd)
        val blurPillContrast = rowHorizontalGradient(live.bitmap, pillInteriorY, pillXStart, pillXEnd)
        assertTrue(
            blurPillContrast < refPillContrast * 0.22,
            "[$label] pill interior at y=$pillInteriorY not sufficiently blurred: blur=$blurPillContrast, ref=$refPillContrast",
        )

        // 3. Bottom-edge rows (below pill, behind gesture bar inset) must be blurred too
        val bottomY = heightPx - 4
        val refBottomContrast = rowHorizontalGradient(ref.bitmap, bottomY)
        val blurBottomContrast = rowHorizontalGradient(live.bitmap, bottomY)
        assertTrue(
            blurBottomContrast < refBottomContrast * 0.22,
            "[$label] bottom-edge row y=$bottomY not sufficiently blurred: blur=$blurBottomContrast, ref=$refBottomContrast",
        )

        // 4. Behind-content colour (hue & chroma) must visibly bleed through the translucent glass pill
        val vividOrange = Color(0xFFF97316)
        val vividBlue = Color(0xFF2563EB)
        val overOrange = renderNavScene(preset, blurEnabled = true, withNav = true, solidBackdrop = vividOrange)
        val overBlue = renderNavScene(preset, blurEnabled = true, withNav = true, solidBackdrop = vividBlue)

        // Sample across the horizontal strip inside the pill (top glass strip above icons, y = navTop + 4dp)
        val sampleXs = (pillXStart until pillXEnd step 16)
        val orangeChroma = sampleXs.map { chroma(overOrange.bitmap.getColor(it, pillInteriorY)) }.average()
        val blueChroma = sampleXs.map { chroma(overBlue.bitmap.getColor(it, pillInteriorY)) }.average()
        val orangeRMinusB = sampleXs.map {
            val (r, _, b) = argb(overOrange.bitmap.getColor(it, pillInteriorY))
            r - b
        }.average()
        val blueRMinusB = sampleXs.map {
            val (r, _, b) = argb(overBlue.bitmap.getColor(it, pillInteriorY))
            r - b
        }.average()
        val colorSeparation = sampleXs.map {
            colorDistance(overOrange.bitmap.getColor(it, pillInteriorY), overBlue.bitmap.getColor(it, pillInteriorY))
        }.average()

        println(
            String.format(
                Locale.US,
                "[%s] navTopY=%d refPillC=%.2f blurPillC=%.2f refBotC=%.2f blurBotC=%.2f " +
                    "orangeChroma=%.1f blueChroma=%.1f orange(R-B)=%.1f blue(R-B)=%.1f sep=%.1f",
                label,
                live.navTopY,
                refPillContrast,
                blurPillContrast,
                refBottomContrast,
                blurBottomContrast,
                orangeChroma,
                blueChroma,
                orangeRMinusB,
                blueRMinusB,
                colorSeparation,
            ),
        )

        assertTrue(
            orangeChroma > 35.0 && blueChroma > 35.0,
            "[$label] behind-content chroma lost inside glass pill: orangeChroma=$orangeChroma, blueChroma=$blueChroma",
        )
        assertTrue(
            orangeRMinusB > 30.0 && blueRMinusB < -30.0,
            "[$label] behind-content hue did not survive through glass pill: orange(R-B)=$orangeRMinusB, blue(R-B)=$blueRMinusB",
        )
        assertTrue(
            colorSeparation > 35.0,
            "[$label] pill tint too opaque (behind-content colours barely visible): sep=$colorSeparation",
        )

        // 5. Readability / contrast check: foreground labels/icons must keep clear contrast over the
        // rendered tinted glass surface (checked against the theme's own backdrop behind the pill).
        val overThemeBg = renderNavScene(
            preset = preset,
            blurEnabled = true,
            withNav = true,
            solidBackdrop = presetBackgroundColor(preset),
        )
        val palette = pl.polslhub.ui.theme.polslPalette(preset)
        val pillBgColor = overThemeBg.bitmap.getColor(widthPx / 2, pillInteriorY)
        val unselectedFg = palette.textPrimary.copy(alpha = if (palette.isLight) 0.74f else 0.78f)
        val activeContrast = wcagContrastRatio(palette.accent, pillBgColor)
        val inactiveContrast = wcagContrastRatio(unselectedFg, pillBgColor)
        assertTrue(
            activeContrast >= 3.0,
            "[$label] active tab contrast too low over glass pill: $activeContrast",
        )
        assertTrue(
            inactiveContrast >= 4.5,
            "[$label] inactive tab contrast too low over glass pill: $inactiveContrast",
        )
    }

    private fun relativeLuminance(r: Double, g: Double, b: Double): Double {
        fun linear(c: Double): Double = if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        return 0.2126 * linear(r) + 0.7152 * linear(g) + 0.0722 * linear(b)
    }

    private fun wcagContrastRatio(fg: Color, bgArgb: Int): Double {
        val (br, bg, bb) = argb(bgArgb)
        val bgR = br / 255.0
        val bgG = bg / 255.0
        val bgB = bb / 255.0
        val a = fg.alpha.toDouble()
        val compR = fg.red * a + bgR * (1.0 - a)
        val compG = fg.green * a + bgG * (1.0 - a)
        val compB = fg.blue * a + bgB * (1.0 - a)
        val l1 = relativeLuminance(compR, compG, compB)
        val l2 = relativeLuminance(bgR, bgG, bgB)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    @Test
    fun fallbackModeHasOpaquePillAndNoBand() {
        val ref = renderNavScene(
            preset = ThemePreset.OBSIDIAN,
            blurEnabled = false,
            withNav = false,
            stripeContent = true,
        )
        val fallbackNull = renderNavScene(
            preset = ThemePreset.OBSIDIAN,
            blurEnabled = false,
            withNav = true,
            stripeContent = true,
        )
        lateinit var fallbackPerfFlag: RenderedNav
        withBlurFlag(noBlur = true) {
            fallbackPerfFlag = renderNavScene(
                preset = ThemePreset.OBSIDIAN,
                blurEnabled = true,
                withNav = true,
                stripeContent = true,
            )
        }

        // Above the pill (allowing drop shadow margin on fallback): untouched
        val aboveY = fallbackNull.navTopY - (14f * density).toInt()
        for (x in 0 until widthPx step 12) {
            val d = colorDistance(ref.bitmap.getColor(x, aboveY), fallbackNull.bitmap.getColor(x, aboveY))
            assertTrue(d < 1.5, "Fallback changed pixel above pill at ($x,$aboveY): diff=$d")
        }

        // Below the pill (side of gesture bar, outside gesture handle): NO band -> untouched vs reference
        val bottomY = heightPx - 4
        for (x in 16 until (widthPx / 4) step 8) {
            val dNull = colorDistance(ref.bitmap.getColor(x, bottomY), fallbackNull.bitmap.getColor(x, bottomY))
            val dFlag = colorDistance(ref.bitmap.getColor(x, bottomY), fallbackPerfFlag.bitmap.getColor(x, bottomY))
            assertTrue(dNull < 1.5, "Fallback rendered a band at bottom ($x,$bottomY): diff=$dNull")
            assertTrue(dFlag < 1.5, "PerfFlags.noBlur rendered a band at bottom ($x,$bottomY): diff=$dFlag")
        }

        // Pill interior in fallback must be opaque (backdrop color does not leak through)
        val sampleY = fallbackNull.navTopY + (4f * density).toInt()
        val sampleXs = (widthPx / 4 until widthPx * 3 / 4 step 12)
        val opaqueOrange = renderNavScene(ThemePreset.LIGHT, blurEnabled = false, withNav = true, solidBackdrop = Color(0xFFF97316))
        val opaqueBlue = renderNavScene(ThemePreset.LIGHT, blurEnabled = false, withNav = true, solidBackdrop = Color(0xFF2563EB))
        val maxOpaqueDiff = sampleXs.maxOf {
            colorDistance(opaqueOrange.bitmap.getColor(it, sampleY), opaqueBlue.bitmap.getColor(it, sampleY))
        }
        assertTrue(
            maxOpaqueDiff < 1.0,
            "Opaque fallback pill leaked backdrop color at y=$sampleY: maxDiff=$maxOpaqueDiff",
        )
    }

    @Test
    fun allThemePresetsBlurPillAndKeepAboveSharp() = withBlurFlag(noBlur = false) {
        val compactW = 360
        val compactH = 260
        val ref = renderNavScene(
            preset = ThemePreset.LIGHT,
            blurEnabled = false,
            withNav = false,
            stripeContent = true,
            sceneWidthDp = compactW,
            sceneHeightDp = compactH,
            sceneDensity = 1f,
        )
        for (preset in ThemePreset.entries) {
            val live = renderNavScene(
                preset = preset,
                blurEnabled = true,
                withNav = true,
                stripeContent = true,
                sceneWidthDp = compactW,
                sceneHeightDp = compactH,
                sceneDensity = 1f,
            )
            // Above pill top: untouched
            val aboveY = live.navTopY - 3
            var maxAboveDiff = 0.0
            for (x in 0 until compactW step 10) {
                val d = colorDistance(ref.bitmap.getColor(x, aboveY), live.bitmap.getColor(x, aboveY))
                if (d > maxAboveDiff) maxAboveDiff = d
            }
            assertTrue(
                maxAboveDiff < 1.5,
                "[${preset.name}] pixel above pill top (${live.navTopY}) changed by $maxAboveDiff",
            )
            // Pill interior blurred
            val pillY = live.navTopY + 4
            val refC = rowHorizontalGradient(ref.bitmap, pillY, 28, compactW - 28)
            val blurC = rowHorizontalGradient(live.bitmap, pillY, 28, compactW - 28)
            assertTrue(
                blurC < refC * 0.25,
                "[${preset.name}] pill interior not blurred: blur=$blurC, ref=$refC",
            )
            // Bottom edge blurred
            val botY = compactH - 3
            val refBotC = rowHorizontalGradient(ref.bitmap, botY)
            val blurBotC = rowHorizontalGradient(live.bitmap, botY)
            assertTrue(
                blurBotC < refBotC * 0.25,
                "[${preset.name}] bottom edge not blurred: blur=$blurBotC, ref=$refBotC",
            )
        }
    }

    @Test
    fun topEdgeProgressiveBlurFadesTopAndLeavesBottomUntouched() = withBlurFlag(noBlur = false) {
        val ref = renderTopEdgeScene(ThemePreset.OBSIDIAN, blurEnabled = false, withScrim = false)
        val topBlur = renderTopEdgeScene(ThemePreset.OBSIDIAN, blurEnabled = true, withScrim = true)
        val bgInt = presetBackgroundArgb(ThemePreset.OBSIDIAN)
        val sampleXs = (20 until widthPx - 20 step 20)
        val refTopDist = sampleXs.map { colorDistance(ref.getColor(it, 2), bgInt) }.average()
        val blurTopDist = sampleXs.map { colorDistance(topBlur.getColor(it, 2), bgInt) }.average()
        assertTrue(
            blurTopDist < refTopDist * 0.55,
            "Top edge row was not sufficiently blended toward background: blurTopDist=$blurTopDist, refTopDist=$refTopDist",
        )
        var maxBottomDiff = 0.0
        for (x in 0 until widthPx step 12) {
            val d = colorDistance(ref.getColor(x, heightPx - 10), topBlur.getColor(x, heightPx - 10))
            if (d > maxBottomDiff) maxBottomDiff = d
        }
        assertTrue(
            maxBottomDiff < 1.5,
            "Bottom row should be untouched for ProgressiveBlurEdge.Top, maxBottomDiff=$maxBottomDiff",
        )
    }
}
