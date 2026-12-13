package pl.polslhub.ui.theme

import pl.polslhub.app.ThemePreset
import kotlin.test.Test
import kotlin.test.assertTrue

class PrimaryButtonContrastTest {
    @Test
    fun accentButtonTextIsReadableInEveryTheme() {
        for (preset in ThemePreset.entries) {
            val accent = polslColorsFor(preset).accent
            val ratio = contrastRatio(readableOn(accent), accent)
            assertTrue(ratio >= 4.5f, "$preset: contrast $ratio < 4.5 for accent $accent")
        }
    }
}
