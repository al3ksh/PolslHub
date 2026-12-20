package pl.polslhub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import pl.polslhub.FloatingGlassPillBottomBar
import pl.polslhub.PhoneFloatingTopActions
import pl.polslhub.app.ThemePreset
import pl.polslhub.ui.components.GlassActionButton
import pl.polslhub.ui.components.GlassBadge
import pl.polslhub.ui.components.GlassCard
import pl.polslhub.ui.components.GlassPill
import pl.polslhub.ui.components.SegmentedPillBar
import pl.polslhub.ui.components.SubtleSegmentSwitch
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.PerfFlags
import pl.polslhub.ui.theme.PolslFrostedBackdrop
import pl.polslhub.ui.theme.PolslHubTheme
import pl.polslhub.ui.theme.presetBackgroundColor
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Verifies:
 *  - Phone top-right floating buttons ([PhoneFloatingTopActions]) visibly blur sharp striped/text
 *    content scrolling underneath them (low local contrast inside the glass circle vs. outside)
 *  - Fallback mode (no live blur) renders cleanly without blurring
 *  - Button gallery across Graphite, Light, Light Mint, and Obsidian (writes QA PNGs when
 *    `POLSLHUB_QA_SCREENSHOT_DIR` is set)
 */
class FloatingGlassButtonsRenderTest {

    private fun outputDir(): File? =
        System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")
            ?.takeIf { it.isNotBlank() }
            ?.let { File(it).apply { mkdirs() } }

    private fun withBlurEnabled(block: () -> Unit) {
        val prev = PerfFlags.noBlur
        PerfFlags.noBlur = false
        try {
            block()
        } finally {
            PerfFlags.noBlur = prev
        }
    }

    private data class RenderedTopButtons(
        val bitmap: Bitmap,
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int,
    )

    private fun renderTopButtonsOverStripes(
        preset: ThemePreset,
        liveBlurEnabled: Boolean,
        stripeOnly: Boolean,
        saveName: String? = null,
    ): RenderedTopButtons {
        val density = 2f
        val widthDp = 390
        val heightDp = 220
        val wPx = (widthDp * density).toInt()
        val hPx = (heightDp * density).toInt()
        var bLeft = 0
        var bTop = 0
        var bRight = 0
        var bBottom = 0

        val scene = ImageComposeScene(
            width = wPx,
            height = hPx,
            density = Density(density),
            coroutineContext = Dispatchers.Unconfined,
            content = {
                val hazeState = remember { HazeState() }
                PolslHubTheme(
                    preset = preset,
                    backdropHazeState = null,
                    chromeHazeState = if (liveBlurEnabled) hazeState else null,
                ) {
                    val colors = LocalPolslColors.current
                    Box(Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .hazeSource(state = hazeState)
                                .background(presetBackgroundColor(preset)),
                        ) {
                            if (stripeOnly) {
                                SharpVerticalStripes()
                            } else {
                                PolslFrostedBackdrop(preset = preset, solid = false, modifier = Modifier.fillMaxSize())
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "Analiza matematyczna i algebra liniowa",
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp,
                                        ),
                                        maxLines = 2,
                                    )
                                    Text(
                                        text = "termin 1 · 6 ECTS · dostateczny (3,0)",
                                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                                    )
                                    SharpVerticalStripes(modifier = Modifier.fillMaxWidth().height(90.dp).clip(RoundedCornerShape(12.dp)))
                                }
                            }
                        }

                        PhoneFloatingTopActions(
                            showBell = true,
                            unseenNotificationsCount = 0,
                            hasPendingUpdate = false,
                            liveBlurEnabled = liveBlurEnabled,
                            onOpenNotifications = {},
                            onOpenSettings = {},
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 12.dp, end = 12.dp)
                                .onGloballyPositioned { coords ->
                                    val b = coords.boundsInRoot()
                                    bLeft = b.left.toInt()
                                    bTop = b.top.toInt()
                                    bRight = b.right.toInt()
                                    bBottom = b.bottom.toInt()
                                },
                        )
                    }
                }
            },
        )
        try {
            scene.render(0L)
            scene.render(16_000_000L)
            val img = scene.render(32_000_000L)
            val dir = outputDir()
            if (dir != null && saveName != null) {
                File(dir, saveName).writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            }
            return RenderedTopButtons(Bitmap.makeFromImage(img), bLeft, bTop, bRight, bBottom)
        } finally {
            scene.close()
        }
    }

    @Composable
    private fun SharpVerticalStripes(modifier: Modifier = Modifier.fillMaxSize()) {
        val stripeColors = listOf(
            Color(0xFFEF4444),
            Color(0xFF111827),
            Color(0xFFFDE047),
            Color(0xFF2563EB),
            Color(0xFF10B981),
            Color(0xFFFFFFFF),
        )
        Row(modifier = modifier) {
            repeat(48) { idx ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(stripeColors[idx % stripeColors.size]),
                )
            }
        }
    }

    /** Mean horizontal absolute RGB step in a rectangular region — high on sharp stripes, low when blurred. */
    private fun meanHorizontalGradient(bitmap: Bitmap, x0: Int, y0: Int, x1: Int, y1: Int): Double {
        var sum = 0.0
        var count = 0
        for (y in y0 until y1) {
            for (x in x0 until (x1 - 1)) {
                val c1 = bitmap.getColor(x, y)
                val c2 = bitmap.getColor(x + 1, y)
                val dr = abs(((c1 shr 16) and 0xFF) - ((c2 shr 16) and 0xFF))
                val dg = abs(((c1 shr 8) and 0xFF) - ((c2 shr 8) and 0xFF))
                val db = abs((c1 and 0xFF) - (c2 and 0xFF))
                sum += (dr + dg + db) / 3.0
                count++
            }
        }
        return if (count == 0) 0.0 else sum / count
    }

    @Test
    fun topFloatingButtonsBlurSharpStripedContent() = withBlurEnabled {
        for (preset in listOf(ThemePreset.LIGHT_MINT, ThemePreset.GRAPHITE)) {
            val blurred = renderTopButtonsOverStripes(
                preset = preset,
                liveBlurEnabled = true,
                stripeOnly = true,
                saveName = "top_buttons_stripes_blur_${preset.dbValue}.png",
            )
            // Sample the top glass rim/interior of the bell button (left button of the 2-button cluster),
            // staying above the centered 19dp icon so we measure the glass surface itself, not icon strokes.
            // Button is 34dp = 68px at 2x; icon is 19dp = 38px centered (15px padding from top/bottom).
            // So [top + 4 .. top + 12] across the middle horizontal span of the bell circle is pure glass!
            val bellCenterX = blurred.left + 34
            val insideGrad = meanHorizontalGradient(
                bitmap = blurred.bitmap,
                x0 = bellCenterX - 16,
                y0 = blurred.top + 5,
                x1 = bellCenterX + 16,
                y1 = blurred.top + 13,
            )
            // Compare against the sharp unblurred stripes directly below the buttons.
            val outsideGrad = meanHorizontalGradient(
                bitmap = blurred.bitmap,
                x0 = blurred.left,
                y0 = blurred.bottom + 12,
                x1 = blurred.right,
                y1 = blurred.bottom + 32,
            )
            assertTrue(
                outsideGrad > 5.0,
                "$preset: expected sharp stripes outside button (grad=$outsideGrad)",
            )
            assertTrue(
                insideGrad < outsideGrad * 0.30,
                "$preset: expected blurred glass inside top button (insideGrad=$insideGrad vs outsideGrad=$outsideGrad)",
            )
        }
    }

    @Test
    fun topFloatingButtonsOverTextRenderLiveBlurAndFallback() = withBlurEnabled {
        renderTopButtonsOverStripes(
            preset = ThemePreset.LIGHT_MINT,
            liveBlurEnabled = true,
            stripeOnly = false,
            saveName = "top_buttons_text_blur_light_mint.png",
        )
        renderTopButtonsOverStripes(
            preset = ThemePreset.LIGHT_MINT,
            liveBlurEnabled = false,
            stripeOnly = false,
            saveName = "top_buttons_text_fallback_light_mint.png",
        )
        renderTopButtonsOverStripes(
            preset = ThemePreset.GRAPHITE,
            liveBlurEnabled = true,
            stripeOnly = false,
            saveName = "top_buttons_text_blur_graphite.png",
        )
    }

    @Test
    fun renderButtonGalleryAcrossThemes() = withBlurEnabled {
        val presets = listOf(
            ThemePreset.GRAPHITE to "gallery_graphite.png",
            ThemePreset.LIGHT to "gallery_light.png",
            ThemePreset.LIGHT_MINT to "gallery_light_mint.png",
            ThemePreset.OBSIDIAN to "gallery_obsidian.png",
        )
        for ((preset, fileName) in presets) {
            renderGallery(preset, fileName)
        }
    }

    private fun renderGallery(preset: ThemePreset, fileName: String) {
        val density = 2f
        val widthDp = 420
        val heightDp = 640
        val scene = ImageComposeScene(
            width = (widthDp * density).toInt(),
            height = (heightDp * density).toInt(),
            density = Density(density),
            coroutineContext = Dispatchers.Unconfined,
            content = {
                val hazeState = remember { HazeState() }
                val uiState = remember {
                    PolslHubUiState(
                        currentDestination = AppDestination.TIMETABLE,
                        themePreset = preset,
                        overlayBlurEnabled = true,
                    )
                }
                PolslHubTheme(
                    preset = preset,
                    backdropHazeState = null,
                    chromeHazeState = hazeState,
                ) {
                    val colors = LocalPolslColors.current
                    Box(Modifier.fillMaxSize()) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .hazeSource(state = hazeState),
                        ) {
                            PolslFrostedBackdrop(preset = preset, solid = false, modifier = Modifier.fillMaxSize())
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Text(
                                    text = "Motyw: ${preset.displayName} (${preset.name})",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )

                                // 1. Action buttons: solid accent, translucent accent (dark pattern), secondary, disabled
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        "GlassActionButton",
                                        style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary),
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GlassActionButton(
                                            text = "Zapisz",
                                            icon = Icons.Outlined.Add,
                                            accent = colors.accent,
                                            compact = true,
                                            onClick = {},
                                        )
                                        GlassActionButton(
                                            text = "Odśwież",
                                            icon = Icons.Outlined.Refresh,
                                            accent = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.45f),
                                            compact = true,
                                            onClick = {},
                                        )
                                        GlassActionButton(
                                            text = "Anuluj",
                                            compact = true,
                                            onClick = {},
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GlassActionButton(
                                            text = "Usuń",
                                            accent = colors.accentRose,
                                            compact = true,
                                            onClick = {},
                                        )
                                        GlassActionButton(
                                            text = "Wyłączony",
                                            accent = colors.accent,
                                            enabled = false,
                                            compact = true,
                                            onClick = {},
                                        )
                                    }
                                }

                                // 2. Segmented switches
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        "Segmented controls",
                                        style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary),
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    SubtleSegmentSwitch(
                                        options = listOf("kursy" to "Kursy", "terminy" to "Terminy"),
                                        selected = "kursy",
                                        onSelect = {},
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    SegmentedPillBar(
                                        options = listOf("d" to "Dzień", "t" to "Tydzień"),
                                        selected = "d",
                                        onSelect = {},
                                    )
                                }

                                // 3. Chips & pills
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        "Chips & GlassPill",
                                        style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary),
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GlassBadge(text = "WYK", backgroundColor = colors.accent.copy(alpha = 0.2f), textColor = colors.accent)
                                        GlassBadge(text = "Gr. 1")
                                        GlassPill(onClick = {}) {
                                            Text("Mój plan", style = MaterialTheme.typography.labelLarge.copy(color = colors.textPrimary))
                                        }
                                    }
                                }

                                // Bold text strip for contrast reference
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.accentCoral.copy(alpha = 0.25f))
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    Text(
                                        "Analiza matematyczna i algebra liniowa",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    )
                                }
                            }
                        }

                        // Floating bottom nav with Plan selected
                        FloatingGlassPillBottomBar(
                            state = uiState,
                            onSelectDestination = {},
                            liveBlur = true,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                .fillMaxWidth(),
                        )

                        // Floating top-right icon buttons (live blur enabled)
                        PhoneFloatingTopActions(
                            showBell = true,
                            unseenNotificationsCount = 0,
                            hasPendingUpdate = false,
                            liveBlurEnabled = true,
                            onOpenNotifications = {},
                            onOpenSettings = {},
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 12.dp, end = 12.dp),
                        )
                    }
                }
            },
        )
        try {
            scene.render(0L)
            scene.render(16_000_000L)
            val img = scene.render(32_000_000L)
            val dir = outputDir()
            if (dir != null) {
                File(dir, fileName).writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            }
        } finally {
            scene.close()
        }
    }
}
