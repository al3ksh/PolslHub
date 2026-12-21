package pl.polslhub.platform

import kotlinx.datetime.LocalDate
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import pl.polslhub.app.ThemeAccent
import pl.polslhub.app.ThemePreset
import pl.polslhub.model.Lesson
import pl.polslhub.ui.theme.polslColorsFor
import pl.polslhub.ui.theme.presetBackgroundColor
import pl.polslhub.ui.util.DateTimeFormatters
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WindowsTitleBarStylerTest {

    @Test
    fun applyNativeMenuThemeHandlesLightAndDarkWithoutThrowing() {
        WindowsTitleBarStyler.applyNativeMenuTheme(isLight = true)
        WindowsTitleBarStyler.applyNativeMenuTheme(isLight = false)
        WindowsTitleBarStyler.applyNativeMenuThemeForWindow(hwnd = null, isLight = true)
        WindowsTitleBarStyler.applyNativeMenuThemeForWindow(hwnd = null, isLight = false)
    }

    @Test
    fun windowsNativeTrayMenuMapsPolishLabelsSeparatorsAndDisabledItems() {
        var opened = false
        var synced = false
        var quit = false

        val mapped = WindowsNativeTrayMenu.mapMenuItems(
            listOf(
                NativeTrayMenuItem.Action("Otwórz PolslHub") { opened = true },
                NativeTrayMenuItem.Action("Synchronizuj teraz") { synced = true },
                NativeTrayMenuItem.Separator,
                NativeTrayMenuItem.Action("Wyłączone", enabled = false) { },
                NativeTrayMenuItem.Action("Zakończ") { quit = true },
            ),
        )

        assertEquals(5, mapped.size)

        assertEquals(1, mapped[0].commandId)
        assertEquals(WindowsNativeTrayMenu.MF_STRING, mapped[0].flags)
        assertEquals("Otwórz PolslHub", mapped[0].label)
        assertNotNull(mapped[0].onClick)

        assertEquals(2, mapped[1].commandId)
        assertEquals(WindowsNativeTrayMenu.MF_STRING, mapped[1].flags)
        assertEquals("Synchronizuj teraz", mapped[1].label)

        assertEquals(0, mapped[2].commandId)
        assertEquals(WindowsNativeTrayMenu.MF_SEPARATOR, mapped[2].flags)
        assertNull(mapped[2].label)
        assertNull(mapped[2].onClick)

        assertEquals(3, mapped[3].commandId)
        assertEquals(WindowsNativeTrayMenu.MF_STRING or WindowsNativeTrayMenu.MF_GRAYED, mapped[3].flags)
        assertNull(mapped[3].onClick)

        assertEquals(4, mapped[4].commandId)
        assertEquals("Zakończ", mapped[4].label)

        mapped[0].onClick?.invoke()
        mapped[1].onClick?.invoke()
        mapped[4].onClick?.invoke()
        assertTrue(opened && synced && quit)
    }

    @Test
    fun windowsNativeTrayMenuMapsDefaultAndCheckboxItems() {
        var toggled = false
        val mapped = WindowsNativeTrayMenu.mapMenuItems(
            listOf(
                NativeTrayMenuItem.Action("Pokaż PolslHub", isDefault = true) {},
                NativeTrayMenuItem.Checkbox("Uruchamiaj z systemem", checked = true) { toggled = true },
                NativeTrayMenuItem.Checkbox("Wyłączony", checked = false) {},
            ),
        )

        assertEquals(3, mapped.size)
        assertTrue(mapped[0].isDefault)
        assertEquals(WindowsNativeTrayMenu.MF_STRING or WindowsNativeTrayMenu.MF_CHECKED, mapped[1].flags)
        assertFalse(mapped[1].isDefault)
        assertEquals(WindowsNativeTrayMenu.MF_STRING or WindowsNativeTrayMenu.MF_UNCHECKED, mapped[2].flags)
        mapped[1].onClick?.invoke()
        assertTrue(toggled)
    }

    private fun trayLine(now: Long, vararg starts: Long): String =
        DesktopPlatformBridge.formatTrayNextLessonLine(
            lessons = starts.map { start ->
                Lesson(
                    id = "l$start",
                    planId = "me",
                    courseName = "Bazy Danych",
                    startEpochMs = start,
                    endEpochMs = start + 90 * 60_000L,
                    room = "204",
                    fetchedAtEpochMs = 0L,
                )
            },
            nowMs = now,
        )

    private fun warsawMs(date: LocalDate, hour: Int, minute: Int): Long =
        date.atTime(hour, minute, 0).toInstant(DateTimeFormatters.WARSAW_TZ).toEpochMilliseconds()

    @Test
    fun trayLineOnSaturdayShowsMondayLesson() {
        assertEquals(
            "Pon. 08:00 Bazy Danych · s. 204",
            trayLine(warsawMs(LocalDate(2026, 12, 5), 10, 0), warsawMs(LocalDate(2026, 12, 7), 8, 0)),
        )
    }

    @Test
    fun trayLineOnSundayShowsTomorrowLesson() {
        assertEquals(
            "Jutro 08:00 Bazy Danych · s. 204",
            trayLine(warsawMs(LocalDate(2026, 12, 6), 23, 30), warsawMs(LocalDate(2026, 12, 7), 8, 0)),
        )
    }

    @Test
    fun trayLineAddsDateFromSevenDaysAhead() {
        val monday = warsawMs(LocalDate(2026, 12, 28), 12, 0)
        assertEquals(
            "Nd. 08:00 Bazy Danych · s. 204",
            trayLine(monday, warsawMs(LocalDate(2027, 1, 3), 8, 0)),
        )
        assertEquals(
            "Pon. 04.01, 08:00 Bazy Danych · s. 204",
            trayLine(monday, warsawMs(LocalDate(2027, 1, 4), 8, 0)),
        )
    }

    @Test
    fun trayLineReportsNoUpcomingLessons() {
        val now = warsawMs(LocalDate(2026, 12, 5), 10, 0)
        assertEquals("Brak nadchodzących zajęć", trayLine(now))
        assertEquals("Brak nadchodzących zajęć", trayLine(now, warsawMs(LocalDate(2026, 12, 4), 8, 0)))
    }

    @Test
    fun trayNextLessonLineAndMenuItemsMatchAllStates() {
        fun ms(date: LocalDate, hour: Int, minute: Int): Long =
            date.atTime(hour, minute, 0).toInstant(DateTimeFormatters.WARSAW_TZ).toEpochMilliseconds()

        val tuesday = LocalDate(2026, 12, 1)
        val wednesday = LocalDate(2026, 12, 2)
        val nextMonday = LocalDate(2026, 12, 7)

        val upcomingToday = Lesson(
            id = "l1",
            planId = "me",
            courseName = "Bazy Danych",
            startEpochMs = ms(tuesday, 12, 15),
            endEpochMs = ms(tuesday, 13, 45),
            room = "204",
            fetchedAtEpochMs = 0L,
        )
        val laterWeek = upcomingToday.copy(
            id = "l2",
            startEpochMs = ms(wednesday, 10, 0),
            endEpochMs = ms(wednesday, 11, 30),
        )
        val nextWeek = upcomingToday.copy(
            id = "l3",
            startEpochMs = ms(nextMonday, 8, 30),
            endEpochMs = ms(nextMonday, 10, 0),
        )

        assertEquals(
            "Następne: 12:15 Bazy Danych · s. 204",
            DesktopPlatformBridge.formatTrayNextLessonLine(
                lessons = listOf(upcomingToday, laterWeek),
                nowMs = ms(tuesday, 11, 0),
            ),
        )
        assertEquals(
            "Następne: 12:15 Bazy Danych",
            DesktopPlatformBridge.formatTrayNextLessonLine(
                lessons = listOf(upcomingToday.copy(room = null)),
                nowMs = ms(tuesday, 11, 0),
            ),
        )
        assertEquals(
            "Jutro 10:00 Bazy Danych · s. 204",
            DesktopPlatformBridge.formatTrayNextLessonLine(
                lessons = listOf(nextWeek, laterWeek, upcomingToday),
                nowMs = ms(tuesday, 15, 0),
            ),
        )
        assertEquals(
            "Pon. 08:30 Bazy Danych · s. 204",
            DesktopPlatformBridge.formatTrayNextLessonLine(
                lessons = listOf(upcomingToday, nextWeek),
                nowMs = ms(tuesday, 15, 0),
            ),
        )

        val withAutostart = DesktopPlatformBridge.buildTrayMenuItems(
            nextLessonLine = "Następne: 12:15 Bazy Danych · s. 204",
            autostartAvailable = true,
            autostartEnabled = true,
            onOpen = {},
            onSyncNow = {},
            onResetWindowBounds = {},
            onToggleAutostart = {},
            onQuit = {},
        )
        assertEquals(9, withAutostart.size)
        assertTrue((withAutostart[0] as NativeTrayMenuItem.Action).isDefault)
        assertEquals("Pokaż PolslHub", (withAutostart[0] as NativeTrayMenuItem.Action).label)
        assertFalse((withAutostart[2] as NativeTrayMenuItem.Action).enabled)
        assertEquals("Uruchamiaj z systemem", (withAutostart[6] as NativeTrayMenuItem.Checkbox).label)
        assertTrue((withAutostart[6] as NativeTrayMenuItem.Checkbox).checked)

        val withoutAutostart = DesktopPlatformBridge.buildTrayMenuItems(
            nextLessonLine = "Brak nadchodzących zajęć",
            autostartAvailable = false,
            autostartEnabled = false,
            onOpen = {},
            onSyncNow = {},
            onResetWindowBounds = {},
            onToggleAutostart = {},
            onQuit = {},
        )
        assertEquals(7, withoutAutostart.size)
        assertEquals(NativeTrayMenuItem.Separator, withoutAutostart[5])
        assertEquals("Zakończ", (withoutAutostart[6] as NativeTrayMenuItem.Action).label)
    }

    @Test
    fun monoAccentInDarkAndLightHasReadableOnAccent() {
        val darkMono = polslColorsFor(ThemePreset.OBSIDIAN, ThemeAccent.MONO)
        assertEquals(0xFFF1F5F9.toInt(), darkMono.accent.toArgbCompat())
        assertEquals(0xFF0A0A0C.toInt(), darkMono.onAccent.toArgbCompat())

        val lightMono = polslColorsFor(ThemePreset.LIGHT, ThemeAccent.MONO)
        assertEquals(0xFF0F172A.toInt(), lightMono.accent.toArgbCompat())
        assertEquals(0xFFFFFFFF.toInt(), lightMono.onAccent.toArgbCompat())
    }

    @Test
    fun captionColorMatchesAwtBackgroundAndPresetBackgroundForAllPresets() {
        for (preset in ThemePreset.entries) {
            val bg = WindowsTitleBarStyler.awtBackgroundColorFor(preset)
            val expected = ((bg.blue and 0xFF) shl 16) or ((bg.green and 0xFF) shl 8) or (bg.red and 0xFF)
            assertEquals(expected, WindowsTitleBarStyler.captionColorRefFor(preset), "Mismatch for $preset")
            val themeBg = presetBackgroundColor(preset)
            assertEquals((themeBg.red * 255f + 0.5f).toInt(), bg.red, "Red mismatch for $preset")
            assertEquals((themeBg.green * 255f + 0.5f).toInt(), bg.green, "Green mismatch for $preset")
            assertEquals((themeBg.blue * 255f + 0.5f).toInt(), bg.blue, "Blue mismatch for $preset")
        }
    }

    private fun androidx.compose.ui.graphics.Color.toArgbCompat(): Int {
        val a = (alpha * 255f + 0.5f).toInt() and 0xFF
        val r = (red * 255f + 0.5f).toInt() and 0xFF
        val g = (green * 255f + 0.5f).toInt() and 0xFF
        val b = (blue * 255f + 0.5f).toInt() and 0xFF
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }
}
