package pl.polslhub.ui.theme

import androidx.compose.ui.graphics.compositeOver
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

    @Test
    fun translucentAccentButtonTextIsReadableInEveryTheme() {
        for (preset in ThemePreset.entries) {
            val colors = polslColorsFor(preset)
            val backdrop = colors.surfaceCard.compositeOver(presetBackgroundColor(preset))
            for (alpha in listOf(0.30f, 0.45f, 1.0f)) {
                val fill = colors.accent.copy(alpha = alpha)
                val fg = readableOn(fill, backdrop = backdrop)
                val effectiveBg = fill.compositeOver(backdrop)
                val ratio = contrastRatio(fg, effectiveBg)
                assertTrue(
                    ratio >= 4.5f,
                    "$preset (alpha=$alpha): contrast $ratio < 4.5 for fg=$fg on effectiveBg=$effectiveBg",
                )
            }
        }
    }
}
