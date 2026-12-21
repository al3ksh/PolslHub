package pl.polslhub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.app.ThemeAccent
import pl.polslhub.app.ThemePreset
import pl.polslhub.ui.components.EmptyDayScene
import pl.polslhub.ui.components.EverydayEmptyDayScenes
import pl.polslhub.ui.components.LocalEmptyDayScene
import pl.polslhub.ui.components.easterSunday
import pl.polslhub.ui.components.emptyDayAccentTint
import pl.polslhub.ui.components.everydayEmptyDayPool
import pl.polslhub.ui.components.seasonalEmptyDayScene
import pl.polslhub.ui.components.selectEmptyDayScene
import pl.polslhub.ui.screens.OnboardingScreen
import pl.polslhub.ui.screens.PhoneDayTimeline
import pl.polslhub.ui.screens.WideDayDiaryView
import pl.polslhub.ui.theme.PolslHubTheme
import pl.polslhub.ui.theme.presetBackgroundColor
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Unit tests and QA screenshot renders for the empty-day alpha-mask scenes and onboarding greeting. */
class EmptyDayRenderTest {

    private fun renderToPng(
        widthPx: Int,
        heightPx: Int,
        density: Float,
        preset: ThemePreset,
        sceneValue: EmptyDayScene? = null,
        onboarding: Boolean = false,
        isWide: Boolean = false,
        file: File,
    ) {
        val date = LocalDate(2026, 12, 13)
        val composeScene = ImageComposeScene(
            width = widthPx,
            height = heightPx,
            density = Density(density),
            coroutineContext = Dispatchers.Unconfined,
            content = {
                PolslHubTheme(preset = preset, backdropHazeState = null, chromeHazeState = null) {
                    if (onboarding) {
                        OnboardingScreen(
                            state = PolslHubUiState(themePreset = preset),
                            isWide = isWide,
                            onStartUsosLogin = {},
                            onOpenMoodleLogin = {},
                            onOpenOutlookWeb = {},
                            onSelectThemeMode = {},
                            onSelectThemeAccent = {},
                            onUpdateNotificationPrefs = {},
                            onSetCloseToTray = {},
                            onSetAutostart = {},
                            onSendTestNotification = {},
                            onFinish = {},
                        )
                    } else {
                        CompositionLocalProvider(LocalEmptyDayScene provides sceneValue) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(presetBackgroundColor(preset))
                                    .padding(16.dp),
                            ) {
                                if (isWide) {
                                    WideDayDiaryView(
                                        selectedDate = date,
                                        todayDate = date,
                                        inspectedLessonId = null,
                                        lessonIdsWithNotes = emptySet(),
                                        courseIdsWithNotes = emptySet(),
                                        courseNamesWithNotes = emptySet(),
                                        dayLessons = emptyList(),
                                        dayAssignments = emptyList(),
                                        nowMs = 0L,
                                        onLessonClick = {},
                                        onAssignmentClick = {},
                                    )
                                } else {
                                    PhoneDayTimeline(
                                        selectedDate = date,
                                        todayDate = date,
                                        inspectedLessonId = null,
                                        lessonIdsWithNotes = emptySet(),
                                        courseIdsWithNotes = emptySet(),
                                        courseNamesWithNotes = emptySet(),
                                        dayLessons = emptyList(),
                                        dayAssignments = emptyList(),
                                        nowMs = 0L,
                                        onLessonClick = {},
                                        onAssignmentClick = {},
                                        onAddNote = {},
                                        onOpenCourse = null,
                                        nextLessonHint = "Następne zajęcia: poniedziałek, 14 gru",
                                    )
                                }
                            }
                        }
                    }
                }
            },
        )
        try {
            var t = 0L
            repeat(6) {
                composeScene.render(t)
                t += 120_000_000L
            }
            val img = composeScene.render(t)
            val bytes = img.encodeToData(EncodedImageFormat.PNG)!!.bytes
            file.parentFile.mkdirs()
            file.writeBytes(bytes)
            assertTrue(bytes.size > 2000, "Rendered PNG unexpectedly small: ${file.name}")
        } finally {
            composeScene.close()
        }
    }

    @Test
    fun easterSundayMatchesKnownYears() {
        assertEquals(LocalDate(2025, 4, 20), easterSunday(2025))
        assertEquals(LocalDate(2026, 4, 5), easterSunday(2026))
        assertEquals(LocalDate(2027, 3, 28), easterSunday(2027))
        assertEquals(LocalDate(2038, 4, 25), easterSunday(2038))
    }

    @Test
    fun seasonalRangesAndBoundaries() {
        // Christmas: 18-29 Dec
        assertNull(seasonalEmptyDayScene(LocalDate(2026, 12, 17)))
        assertEquals(EmptyDayScene.XMAS, seasonalEmptyDayScene(LocalDate(2026, 12, 18)))
        assertEquals(EmptyDayScene.XMAS, seasonalEmptyDayScene(LocalDate(2026, 12, 24)))
        assertEquals(EmptyDayScene.XMAS, seasonalEmptyDayScene(LocalDate(2026, 12, 29)))

        // New Year: 30 Dec - 2 Jan
        assertEquals(EmptyDayScene.NEWYEAR, seasonalEmptyDayScene(LocalDate(2026, 12, 30)))
        assertEquals(EmptyDayScene.NEWYEAR, seasonalEmptyDayScene(LocalDate(2026, 12, 31)))
        assertEquals(EmptyDayScene.NEWYEAR, seasonalEmptyDayScene(LocalDate(2027, 1, 1)))
        assertEquals(EmptyDayScene.NEWYEAR, seasonalEmptyDayScene(LocalDate(2027, 1, 2)))
        assertNull(seasonalEmptyDayScene(LocalDate(2027, 1, 3)))

        // Easter: Maundy Thursday (Easter - 3) through Easter Monday (Easter + 1)
        val easterDates = listOf(
            LocalDate(2025, 4, 20),
            LocalDate(2026, 4, 5),
            LocalDate(2027, 3, 28),
            LocalDate(2038, 4, 25),
        )
        for (easter in easterDates) {
            assertNull(seasonalEmptyDayScene(easter.minus(4, DateTimeUnit.DAY)))
            for (offset in -3..1) {
                assertEquals(
                    EmptyDayScene.EASTER,
                    seasonalEmptyDayScene(easter.plus(offset, DateTimeUnit.DAY)),
                )
            }
            assertNull(seasonalEmptyDayScene(easter.plus(2, DateTimeUnit.DAY)))
        }

        // Halloween: 30-31 Oct; 1 Nov is a day of remembrance (ordinary scene)
        assertNull(seasonalEmptyDayScene(LocalDate(2026, 10, 29)))
        assertEquals(EmptyDayScene.HALLOWEEN, seasonalEmptyDayScene(LocalDate(2026, 10, 30)))
        assertEquals(EmptyDayScene.HALLOWEEN, seasonalEmptyDayScene(LocalDate(2026, 10, 31)))
        assertNull(seasonalEmptyDayScene(LocalDate(2026, 11, 1)))
        assertTrue(selectEmptyDayScene(LocalDate(2026, 11, 1), Random(42)) in EverydayEmptyDayScenes)

        // Juwenalia joins the everyday pool only in May
        val aprPool = everydayEmptyDayPool(LocalDate(2026, 4, 30))
        val mayStartPool = everydayEmptyDayPool(LocalDate(2026, 5, 1))
        val mayEndPool = everydayEmptyDayPool(LocalDate(2026, 5, 31))
        val junPool = everydayEmptyDayPool(LocalDate(2026, 6, 1))
        assertEquals(6, aprPool.size)
        assertFalse(EmptyDayScene.JUWENALIA in aprPool)
        assertEquals(7, mayStartPool.size)
        assertTrue(EmptyDayScene.JUWENALIA in mayStartPool)
        assertEquals(7, mayEndPool.size)
        assertTrue(EmptyDayScene.JUWENALIA in mayEndPool)
        assertEquals(6, junPool.size)
        assertFalse(EmptyDayScene.JUWENALIA in junPool)
        assertEquals(EmptyDayScene.XMAS, selectEmptyDayScene(LocalDate(2026, 12, 24), Random(7)))
    }

    @Test
    fun sceneMetadataAndAccentTint() {
        assertEquals(12, EmptyDayScene.entries.size)
        for (isLight in listOf(false, true)) {
            assertEquals(Color(0xFF60A5FA), emptyDayAccentTint(ThemeAccent.BLUE, isLight))
            assertEquals(Color(0xFFFB923C), emptyDayAccentTint(ThemeAccent.ORANGE, isLight))
        }
        assertEquals(Color(0xFFF4F4F5), emptyDayAccentTint(ThemeAccent.MONO, isLight = false))
        assertEquals(Color.White, emptyDayAccentTint(ThemeAccent.MONO, isLight = true))
        val emptyDayScenes = EmptyDayScene.entries.filter { it != EmptyDayScene.HELLO }
        assertEquals(11, emptyDayScenes.size)
        for (scene in emptyDayScenes) {
            assertTrue(scene.caption.isNotBlank(), "Blank caption for $scene")
            assertTrue(
                !scene.caption.contains("dziś", ignoreCase = true),
                "Empty-day caption must be day-neutral (no 'dziś'): ${scene.caption}",
            )
        }
    }

    @Test
    fun rendersAllScenesAndOnboarding() {
        val qaProp = System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")?.takeIf { it.isNotBlank() }
            ?: System.getProperty("polslhub.qa.screenshotDir")?.takeIf { it.isNotBlank() }
        val dir = File(qaProp ?: "build/empty-day-qa")
        val presets = listOf(ThemePreset.LIGHT to "light", ThemePreset.OBSIDIAN to "obsidian")
        for ((preset, presetTag) in presets) {
            for (scene in EmptyDayScene.entries) {
                val sceneTag = scene.name.lowercase()
                renderToPng(
                    widthPx = 900,
                    heightPx = 320,
                    density = 1f,
                    preset = preset,
                    sceneValue = scene,
                    isWide = true,
                    file = File(dir, "empty_${presetTag}_desktop_$sceneTag.png"),
                )
                renderToPng(
                    widthPx = 390,
                    heightPx = 600,
                    density = 1f,
                    preset = preset,
                    sceneValue = scene,
                    isWide = false,
                    file = File(dir, "empty_${presetTag}_phone_$sceneTag.png"),
                )
            }
            renderToPng(
                widthPx = 360 * 2,
                heightPx = 740 * 2,
                density = 2f,
                preset = preset,
                onboarding = true,
                isWide = false,
                file = File(dir, "onboarding_${presetTag}_phone_360.png"),
            )
            renderToPng(
                widthPx = 411 * 2,
                heightPx = 891 * 2,
                density = 2f,
                preset = preset,
                onboarding = true,
                isWide = false,
                file = File(dir, "onboarding_${presetTag}_phone_411.png"),
            )
            renderToPng(
                widthPx = 1080,
                heightPx = 760,
                density = 1f,
                preset = preset,
                onboarding = true,
                isWide = true,
                file = File(dir, "onboarding_${presetTag}_desktop.png"),
            )
        }
    }
}
