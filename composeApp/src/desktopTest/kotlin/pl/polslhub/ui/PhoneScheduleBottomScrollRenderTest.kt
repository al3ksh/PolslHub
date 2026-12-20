package pl.polslhub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.AppDestination
import pl.polslhub.PhoneFloatingBottomNav
import pl.polslhub.app.ThemePreset
import pl.polslhub.model.Lesson
import pl.polslhub.model.Plan
import pl.polslhub.model.PlanKind
import pl.polslhub.ui.screens.ScheduleScreen
import pl.polslhub.ui.theme.LocalBottomChromePadding
import pl.polslhub.ui.theme.LocalChromeHazeState
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.PerfFlags
import pl.polslhub.ui.theme.PolslFrostedBackdrop
import pl.polslhub.ui.theme.PolslHubTheme
import pl.polslhub.ui.theme.presetBackgroundColor
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Verifies that phone schedule screens (day timeline & week overview) draw all the way down to the
 * physical bottom edge behind [PhoneFloatingBottomNav] without any horizontal clip above the pill,
 * and that the glass pill visibly samples the scrolled content passing underneath it.
 */
class PhoneScheduleBottomScrollRenderTest {

    private val widthDp = 390
    private val heightDp = 844
    private val density = 2f
    private val navInsetDp = 24.dp
    private val bottomChromePadding = 92.dp + navInsetDp

    private val widthPx = (widthDp * density).toInt()
    private val heightPx = (heightDp * density).toInt()

    private val testDate = LocalDate(2026, 12, 21)

    private data class RenderedScene(
        val bitmap: Bitmap,
        val navTopY: Int,
        val navBottomY: Int,
    )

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

    private fun sampleDayLessons(): List<Lesson> {
        val tz = TimeZone.currentSystemDefault()
        fun ms(h: Int, m: Int): Long =
            LocalDateTime(testDate.year, testDate.monthNumber, testDate.dayOfMonth, h, m).toInstant(tz).toEpochMilliseconds()

        return listOf(
            Lesson("l1", "me", "c1", "Fizyka", "LAB", 1, ms(8, 0), ms(9, 30), "1083", "WIMiC", "dr hab. A. Starczewska", null, 0L),
            Lesson("l2", "me", "c2", "Konstrukcja układów cyfrowych", "CW", 2, ms(9, 45), ms(11, 15), "211", "WTiIL", "dr hab. inż. B. Zieliński", null, 0L),
            Lesson("l3", "me", "c3", "Analiza matematyczna", "WYK", 1, ms(11, 30), ms(13, 0), "301", "MS", "prof. dr hab. J. Kowalski", null, 0L),
            Lesson("l4", "me", "c4", "Konstrukcja układów cyfrowych", "WYK", 1, ms(13, 15), ms(14, 45), "4001 OLIMP", "WIMiC", "dr inż. A. Opara +1", null, 0L),
            Lesson("l5", "me", "c5", "Sieci komputerowe", "WYK", 1, ms(15, 0), ms(16, 30), "4001 OLIMP", "WIMiC", "dr hab. inż. A. Domański", null, 0L),
            Lesson("l6", "me", "c6", "Konstrukcja układów cyfrowych", "LAB", 2, ms(16, 45), ms(18, 15), "4001 OLIMP", "WIMiC", "dr inż. M. Nowak", null, 0L),
            Lesson("l7", "me", "c7", "Bazy danych i systemy rozproszone", "PRO", 1, ms(18, 30), ms(20, 0), "512", "AEiI", "dr inż. K. Wiśniewski", null, 0L),
            Lesson("l8", "me", "c8", "Inżynieria oprogramowania", "SEM", 1, ms(20, 15), ms(21, 30), "104", "AEiI", "dr inż. P. Wójcik", null, 0L),
        )
    }

    private fun buildUiState(
        preset: ThemePreset,
        mode: ScheduleViewMode = ScheduleViewMode.DAY,
        lessons: List<Lesson> = sampleDayLessons(),
    ): PolslHubUiState = PolslHubUiState(
        currentDestination = AppDestination.TIMETABLE,
        themePreset = preset,
        overlayBlurEnabled = true,
        isUsosLoggedIn = true,
        usosUserDisplayName = "Aleks Szotek",
        plans = listOf(Plan("me", "Mój plan", PlanKind.ME, "usos", isActive = true)),
        activePlanLessons = lessons,
        selectedDate = testDate,
        todayDate = LocalDate(2026, 12, 20),
        scheduleMode = mode,
        scheduleModeUserSelected = true,
    )

    private fun renderPhoneSchedule(
        preset: ThemePreset,
        mode: ScheduleViewMode = ScheduleViewMode.DAY,
        lessons: List<Lesson> = sampleDayLessons(),
        withNav: Boolean = true,
        scrollSteps: Int = 0,
        saveName: String? = null,
    ): RenderedScene {
        var navTop = -1
        var navBottom = -1
        val uiState = buildUiState(preset = preset, mode = mode, lessons = lessons)
        val scene = ImageComposeScene(
            width = widthPx,
            height = heightPx,
            density = Density(density),
            coroutineContext = Dispatchers.Unconfined,
            content = {
                val chromeHazeState = remember { HazeState() }
                PolslHubTheme(
                    preset = preset,
                    backdropHazeState = null,
                    chromeHazeState = chromeHazeState,
                ) {
                    CompositionLocalProvider(
                        LocalChromeHazeState provides chromeHazeState,
                        LocalBottomChromePadding provides bottomChromePadding,
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .hazeSource(state = chromeHazeState),
                            ) {
                                PolslFrostedBackdrop(
                                    preset = preset,
                                    solid = false,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                ScheduleScreen(
                                    state = uiState,
                                    isWide = false,
                                    useDockedInspector = false,
                                    contentBottomPadding = PaddingValues(bottom = bottomChromePadding),
                                    onRefresh = {},
                                    onSelectMode = {},
                                    onSelectDate = {},
                                    onShiftDays = {},
                                    onJumpToday = {},
                                    onSelectPlan = {},
                                    onOpenAddPlan = {},
                                    onOpenManagePlans = {},
                                    onStartUsosLogin = {},
                                    onInspectLesson = {},
                                    onInspectAssignment = {},
                                    onCheckLecturerPlan = {},
                                    onCheckRoomPlan = { _, _ -> },
                                    onSaveNote = { _, _, _, _, _, _, _ -> },
                                    onSavePreview = {},
                                    onClosePreview = {},
                                )
                            }

                            if (withNav) {
                                PhoneFloatingBottomNav(
                                    state = uiState,
                                    onSelectDestination = {},
                                    liveBlurEnabled = true,
                                    navigationBarsInsets = WindowInsets(bottom = navInsetDp),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .onGloballyPositioned { coords ->
                                            val b = coords.boundsInRoot()
                                            navTop = b.top.toInt()
                                            navBottom = b.bottom.toInt()
                                        },
                                )
                                val colors = LocalPolslColors.current
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 8.dp)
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
                }
            },
        )
        try {
            var t = 0L
            repeat(3) {
                scene.render(t)
                t += 16_000_000L
            }
            if (scrollSteps > 0) {
                val center = Offset(widthPx * 0.5f, heightPx * 0.55f)
                repeat(scrollSteps) {
                    scene.sendPointerEvent(
                        eventType = PointerEventType.Scroll,
                        position = center,
                        scrollDelta = Offset(0f, 3.0f),
                        timeMillis = t / 1_000_000L,
                    )
                    t += 16_000_000L
                    scene.render(t)
                }
                repeat(2) {
                    t += 16_000_000L
                    scene.render(t)
                }
            }
            val img = scene.render(t)
            val dir = outputDir()
            if (dir != null && saveName != null) {
                File(dir, saveName).writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            }
            return RenderedScene(Bitmap.makeFromImage(img), navTop, navBottom)
        } finally {
            scene.close()
        }
    }

    private fun renderPhoneFeedWithColoredCard(
        preset: ThemePreset,
        cardColor: Color,
        withNav: Boolean,
        saveName: String? = null,
    ): RenderedScene {
        var navTop = -1
        var navBottom = -1
        val uiState = buildUiState(preset = preset)
        val scene = ImageComposeScene(
            width = widthPx,
            height = heightPx,
            density = Density(density),
            coroutineContext = Dispatchers.Unconfined,
            content = {
                val chromeHazeState = remember { HazeState() }
                PolslHubTheme(
                    preset = preset,
                    backdropHazeState = null,
                    chromeHazeState = chromeHazeState,
                ) {
                    CompositionLocalProvider(
                        LocalChromeHazeState provides chromeHazeState,
                        LocalBottomChromePadding provides bottomChromePadding,
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .hazeSource(state = chromeHazeState),
                            ) {
                                PolslFrostedBackdrop(
                                    preset = preset,
                                    solid = false,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                val listState = rememberLazyListState(initialFirstVisibleItemIndex = 2)
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 24.dp,
                                        bottom = LocalBottomChromePadding.current + 12.dp,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items((0..9).toList()) { idx ->
                                        ColoredLessonCard(
                                            title = "Zajęcia ${idx + 1}: Konstrukcja układów cyfrowych",
                                            subtitle = "4001 OLIMP · WIMiC · 16:45–18:15",
                                            cardColor = cardColor,
                                        )
                                    }
                                }
                            }

                            if (withNav) {
                                PhoneFloatingBottomNav(
                                    state = uiState,
                                    onSelectDestination = {},
                                    liveBlurEnabled = true,
                                    navigationBarsInsets = WindowInsets(bottom = navInsetDp),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .onGloballyPositioned { coords ->
                                            val b = coords.boundsInRoot()
                                            navTop = b.top.toInt()
                                            navBottom = b.bottom.toInt()
                                        },
                                )
                            }
                        }
                    }
                }
            },
        )
        try {
            var t = 0L
            repeat(3) {
                scene.render(t)
                t += 16_000_000L
            }
            val img = scene.render(t)
            val dir = outputDir()
            if (dir != null && saveName != null) {
                File(dir, saveName).writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            }
            return RenderedScene(Bitmap.makeFromImage(img), navTop, navBottom)
        } finally {
            scene.close()
        }
    }

    @Composable
    private fun ColoredLessonCard(title: String, subtitle: String, cardColor: Color) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(cardColor)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(text = subtitle, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
        }
    }

    private fun argb(c: Int): Triple<Int, Int, Int> =
        Triple((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)

    private fun colorDistance(c1: Int, c2: Int): Double {
        val (r1, g1, b1) = argb(c1)
        val (r2, g2, b2) = argb(c2)
        val dr = (r1 - r2).toDouble()
        val dg = (g1 - g2).toDouble()
        val db = (b1 - b2).toDouble()
        return sqrt(dr * dr + dg * dg + db * db)
    }

    private fun countNonBackdropPixels(
        bitmap: Bitmap,
        backdrop: Bitmap,
        yStart: Int,
        yEnd: Int,
        xStart: Int = (widthPx * 0.10f).toInt(),
        xEnd: Int = (widthPx * 0.90f).toInt(),
        threshold: Double = 14.0,
    ): Int {
        var count = 0
        for (y in yStart.coerceAtLeast(0) until yEnd.coerceAtMost(heightPx) step 2) {
            for (x in xStart until xEnd step 2) {
                if (colorDistance(bitmap.getColor(x, y), backdrop.getColor(x, y)) > threshold) {
                    count++
                }
            }
        }
        return count
    }

    private fun renderSolidBackdropOnly(preset: ThemePreset): Bitmap {
        val scene = ImageComposeScene(
            width = widthPx,
            height = heightPx,
            density = Density(density),
            coroutineContext = Dispatchers.Unconfined,
            content = {
                PolslHubTheme(preset = preset, backdropHazeState = null, chromeHazeState = null) {
                    PolslFrostedBackdrop(preset = preset, solid = false, modifier = Modifier.fillMaxSize())
                }
            },
        )
        try {
            scene.render(0L)
            return Bitmap.makeFromImage(scene.render(16_000_000L))
        } finally {
            scene.close()
        }
    }

    @Test
    fun phoneScheduleDayContentFlowsBehindGlassPillWithoutClipping() = withBlurEnabled {
        val preset = ThemePreset.OBSIDIAN
        val backdrop = renderSolidBackdropOnly(preset)

        // Render real ScheduleScreen scrolled to the middle with and without the floating bottom pill.
        val withNav = renderPhoneSchedule(
            preset = preset,
            mode = ScheduleViewMode.DAY,
            withNav = true,
            scrollSteps = 3,
            saveName = "phone-schedule-day-obsidian.png",
        )
        val withoutNav = renderPhoneSchedule(
            preset = preset,
            mode = ScheduleViewMode.DAY,
            withNav = false,
            scrollSteps = 3,
            saveName = "phone-schedule-day-no-nav.png",
        )
        // Also save a Light theme screenshot for visual inspection.
        renderPhoneSchedule(
            preset = ThemePreset.LIGHT,
            mode = ScheduleViewMode.DAY,
            withNav = true,
            scrollSteps = 3,
            saveName = "phone-schedule-day-light.png",
        )

        val navTopY = withNav.navTopY
        val navBottomY = withNav.navBottomY
        assertTrue(navTopY in (heightPx / 2) until heightPx, "Unexpected navTopY=$navTopY")
        assertTrue(navBottomY >= heightPx - 2, "Nav should reach bottom edge: navBottomY=$navBottomY vs $heightPx")

        // 1. In the no-nav render, real schedule pixels MUST exist directly behind the pill band
        //    (if ScheduleScreen had bottom layout padding, this region would be pure backdrop = 0 pixels).
        val behindPillPixels = countNonBackdropPixels(
            bitmap = withoutNav.bitmap,
            backdrop = backdrop,
            yStart = navTopY + (6f * density).toInt(),
            yEnd = heightPx - (12f * density).toInt(),
        )
        assertTrue(
            behindPillPixels > 80,
            "Schedule day content is clipped above the bottom pill! Found only $behindPillPixels content pixels behind pill ($navTopY..$heightPx)",
        )

        // 2. No hard horizontal clip gap immediately above the pill: content must also be present
        //    in the 36dp band directly above navTopY.
        val justAbovePillPixels = countNonBackdropPixels(
            bitmap = withoutNav.bitmap,
            backdrop = backdrop,
            yStart = navTopY - (36f * density).toInt(),
            yEnd = navTopY - 2,
        )
        assertTrue(
            justAbovePillPixels > 60,
            "Hard horizontal clip/gap detected above pill top ($navTopY): only $justAbovePillPixels content pixels in 36dp strip above pill",
        )

        // 3. Above the pill top edge, adding PhoneFloatingBottomNav must NOT modify schedule pixels.
        val aboveCheckY = navTopY - (4f * density).toInt()
        var maxAboveDiff = 0.0
        for (x in 0 until widthPx step 8) {
            val d = colorDistance(withoutNav.bitmap.getColor(x, aboveCheckY), withNav.bitmap.getColor(x, aboveCheckY))
            if (d > maxAboveDiff) maxAboveDiff = d
        }
        assertTrue(
            maxAboveDiff < 1.5,
            "Bottom nav altered schedule pixels above pill top (y=$aboveCheckY): maxDiff=$maxAboveDiff",
        )
    }

    @Test
    fun phoneGlassPillInteriorColorVariesWithRedVsBlueContentBehindIt() = withBlurEnabled {
        val redCard = Color(0xFFDC2626)
        val blueCard = Color(0xFF2563EB)

        val redScene = renderPhoneFeedWithColoredCard(
            preset = ThemePreset.OBSIDIAN,
            cardColor = redCard,
            withNav = true,
            saveName = "phone-pill-red-card.png",
        )
        val blueScene = renderPhoneFeedWithColoredCard(
            preset = ThemePreset.OBSIDIAN,
            cardColor = blueCard,
            withNav = true,
            saveName = "phone-pill-blue-card.png",
        )
        val redNoNav = renderPhoneFeedWithColoredCard(
            preset = ThemePreset.OBSIDIAN,
            cardColor = redCard,
            withNav = false,
        )

        val navTopY = redScene.navTopY
        assertTrue(navTopY in (heightPx / 2) until heightPx, "Unexpected navTopY=$navTopY")

        // Sample pill interior between the top bevel and the icon row (clear of icon/label ink).
        val pillInteriorY = navTopY + (5f * density).toInt()
        val sampleXs = (widthPx / 5 until widthPx * 4 / 5 step 8)

        val redRMinusB = sampleXs.map { x ->
            val (r, _, b) = argb(redScene.bitmap.getColor(x, pillInteriorY))
            (r - b).toDouble()
        }.average()
        val blueRMinusB = sampleXs.map { x ->
            val (r, _, b) = argb(blueScene.bitmap.getColor(x, pillInteriorY))
            (r - b).toDouble()
        }.average()
        val avgColorDiff = sampleXs.map { x ->
            colorDistance(redScene.bitmap.getColor(x, pillInteriorY), blueScene.bitmap.getColor(x, pillInteriorY))
        }.average()

        assertTrue(
            redRMinusB > 25.0 && blueRMinusB < -25.0,
            "Pill interior did not reflect red vs blue content behind it: red(R-B)=$redRMinusB, blue(R-B)=$blueRMinusB",
        )
        assertTrue(
            avgColorDiff > 45.0,
            "Pill interior colour difference too small between red and blue cards: avgDiff=$avgColorDiff",
        )

        // No hard horizontal clip edge above the pill: row 3dp above navTopY matches the no-nav reference.
        val aboveY = navTopY - (3f * density).toInt()
        val maxAboveDiff = (24 until widthPx - 24 step 8).maxOf { x ->
            colorDistance(redNoNav.bitmap.getColor(x, aboveY), redScene.bitmap.getColor(x, aboveY))
        }
        assertTrue(
            maxAboveDiff < 1.5,
            "Unexpected band or clip edge above pill at y=$aboveY: maxDiff=$maxAboveDiff",
        )
    }

    @Test
    fun phoneScheduleWeekGridFlowsBehindGlassPillWithoutClipping() = withBlurEnabled {
        val preset = ThemePreset.OBSIDIAN
        val backdrop = renderSolidBackdropOnly(preset)

        val withNav = renderPhoneSchedule(
            preset = preset,
            mode = ScheduleViewMode.WEEK,
            withNav = true,
            saveName = "phone-schedule-week-obsidian.png",
        )
        val withoutNav = renderPhoneSchedule(
            preset = preset,
            mode = ScheduleViewMode.WEEK,
            withNav = false,
        )

        val behindPillPixels = countNonBackdropPixels(
            bitmap = withoutNav.bitmap,
            backdrop = backdrop,
            yStart = withNav.navTopY + (6f * density).toInt(),
            yEnd = heightPx - (12f * density).toInt(),
            threshold = 8.0,
        )
        assertTrue(
            behindPillPixels > 100,
            "Phone week grid is clipped above the bottom pill! Found only $behindPillPixels grid pixels behind pill",
        )
    }
}
