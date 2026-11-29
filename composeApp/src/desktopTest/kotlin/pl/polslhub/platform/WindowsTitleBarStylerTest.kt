package pl.polslhub.platform

import pl.polslhub.app.OneUiThemePreset
import pl.polslhub.renderPolslHubIconImage
import pl.polslhub.ui.theme.polslColorsFor
import kotlin.test.Test
import kotlin.test.assertEquals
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
    fun windowsNativeTrayMenuInitializationAndDisposalDoNotThrow() {
        try {
            WindowsNativeTrayMenu.warmUpForTheme(isLight = false)
            WindowsNativeTrayMenu.warmUpForTheme(isLight = true)
        } finally {
            WindowsNativeTrayMenu.dispose()
        }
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
    fun graphiteThemeUsesPureMonochromeCharcoalPalette() {
        val graphite = polslColorsFor(OneUiThemePreset.GRAPHITE)
        assertEquals(0xFFD4D4D8.toInt(), graphite.accent.toArgbCompat())
        assertEquals(0xFF111111.toInt(), graphite.onAccent.toArgbCompat())
    }

    @Test
    fun renderPolslHubIconImageSupportsAllTenThemes() {
        assertEquals(10, OneUiThemePreset.entries.size)
        for (preset in OneUiThemePreset.entries) {
            val image = renderPolslHubIconImage(preset, 64)
            assertEquals(64, image.width)
            assertEquals(64, image.height)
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
