package pl.polslhub.ui

import androidx.compose.ui.graphics.Color
import pl.polslhub.platform.PlatformInfo
import pl.polslhub.ui.components.overlaySurfaceColor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OverlayBlurColorTest {
    private val base = Color(0xFAFFFFFF)

    @Test
    fun desktopSupportsOverlayBlurAndSetting() {
        assertTrue(PlatformInfo.hasOverlayBlurSetting)
        assertTrue(PlatformInfo.supportsOverlayBlur)
    }

    @Test
    fun blurActiveIsTranslucent() {
        val light = overlaySurfaceColor(base, blurActive = true, isLightTheme = true)
        val dark = overlaySurfaceColor(base, blurActive = true, isLightTheme = false)
        assertEquals(0.72f, light.alpha, 0.01f)
        assertEquals(0.6f, dark.alpha, 0.01f)
        assertTrue(light.alpha < 1f && dark.alpha < 1f)
    }

    @Test
    fun blurInactiveIsOpaqueForBothThemes() {
        assertEquals(1f, overlaySurfaceColor(base, blurActive = false, isLightTheme = true).alpha)
        assertEquals(1f, overlaySurfaceColor(base, blurActive = false, isLightTheme = false).alpha)
    }

    @Test
    fun keepsRgbOfBaseColor() {
        val c = overlaySurfaceColor(Color(0xFF123456), blurActive = true, isLightTheme = false)
        assertEquals(Color(0xFF123456).red, c.red)
        assertEquals(Color(0xFF123456).blue, c.blue)
    }
}
