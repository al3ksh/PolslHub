package pl.polslhub.ui.theme

import androidx.compose.ui.graphics.compositeOver
import pl.polslhub.app.ThemeAccent
import pl.polslhub.app.ThemeMode
import pl.polslhub.app.ThemePreference
import pl.polslhub.app.ThemePreset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PrimaryButtonContrastTest {
    @Test
    fun accentButtonTextIsReadableInEveryModeAndAccent() {
        for (preset in ThemePreset.entries) {
            for (accent in ThemeAccent.entries) {
                val colors = polslColorsFor(preset, accent)
                val onAccentRatio = contrastRatio(colors.onAccent, colors.accent)
                assertTrue(
                    onAccentRatio >= 4.5f,
                    "$preset / $accent: onAccent contrast $onAccentRatio < 4.5 (fg=${colors.onAccent}, bg=${colors.accent})",
                )
                val readableRatio = contrastRatio(readableOn(colors.accent), colors.accent)
                assertTrue(
                    readableRatio >= 4.5f,
                    "$preset / $accent: readableOn contrast $readableRatio < 4.5 for accent ${colors.accent}",
                )
            }
        }
    }

    @Test
    fun translucentAccentButtonTextIsReadableInEveryModeAndAccent() {
        for (preset in ThemePreset.entries) {
            for (accent in ThemeAccent.entries) {
                val colors = polslColorsFor(preset, accent)
                val backdrop = colors.surfaceCard.compositeOver(presetBackgroundColor(preset))
                for (alpha in listOf(0.30f, 0.45f, 1.0f)) {
                    val fill = colors.accent.copy(alpha = alpha)
                    val fg = readableOn(fill, backdrop = backdrop)
                    val effectiveBg = fill.compositeOver(backdrop)
                    val ratio = contrastRatio(fg, effectiveBg)
                    assertTrue(
                        ratio >= 4.5f,
                        "$preset / $accent (alpha=$alpha): contrast $ratio < 4.5 for fg=$fg on effectiveBg=$effectiveBg",
                    )
                }
            }
        }
    }

    @Test
    fun legacyThemePresetMigrationMapsEveryValue() {
        assertEquals(ThemePreference(ThemeMode.SYSTEM, ThemeAccent.BLUE), ThemePreference.migrateFromLegacyPreset(null))
        assertEquals(ThemePreference(ThemeMode.SYSTEM, ThemeAccent.BLUE), ThemePreference.migrateFromLegacyPreset(""))
        assertEquals(ThemePreference(ThemeMode.SYSTEM, ThemeAccent.BLUE), ThemePreference.migrateFromLegacyPreset("unknown"))
        assertEquals(ThemePreference(ThemeMode.LIGHT, ThemeAccent.BLUE), ThemePreference.migrateFromLegacyPreset("light"))
        assertEquals(ThemePreference(ThemeMode.LIGHT, ThemeAccent.ORANGE), ThemePreference.migrateFromLegacyPreset("light_peach"))
        assertEquals(ThemePreference(ThemeMode.LIGHT, ThemeAccent.GREEN), ThemePreference.migrateFromLegacyPreset("light_mint"))
        assertEquals(ThemePreference(ThemeMode.LIGHT, ThemeAccent.VIOLET), ThemePreference.migrateFromLegacyPreset("light_lavender"))
        assertEquals(ThemePreference(ThemeMode.LIGHT, ThemeAccent.AMBER), ThemePreference.migrateFromLegacyPreset("light_paper"))
        assertEquals(ThemePreference(ThemeMode.DARK, ThemeAccent.BLUE), ThemePreference.migrateFromLegacyPreset("obsidian"))
        assertEquals(ThemePreference(ThemeMode.DARK, ThemeAccent.BLUE), ThemePreference.migrateFromLegacyPreset("midnight"))
        assertEquals(ThemePreference(ThemeMode.DARK, ThemeAccent.MONO), ThemePreference.migrateFromLegacyPreset("graphite"))
        assertEquals(ThemePreference(ThemeMode.DARK, ThemeAccent.GREEN), ThemePreference.migrateFromLegacyPreset("emerald"))
        assertEquals(ThemePreference(ThemeMode.DARK, ThemeAccent.VIOLET), ThemePreference.migrateFromLegacyPreset("amethyst"))
        assertEquals(ThemePreference(ThemeMode.LIGHT, ThemeAccent.ORANGE), ThemePreference.migrateFromLegacyPreset("sunset"))
        assertEquals(ThemePreference(ThemeMode.DARK, ThemeAccent.BLUE), ThemePreference.migrateFromLegacyPreset("aurora"))

        // Explicit new keys override legacy preset.
        assertEquals(
            ThemePreference(ThemeMode.LIGHT, ThemeAccent.GREEN),
            ThemePreference.resolve(rawMode = "light", rawAccent = "green", rawLegacyPreset = "obsidian"),
        )
        assertEquals(
            ThemePreference(ThemeMode.SYSTEM, ThemeAccent.BLUE),
            ThemePreference.resolve(rawMode = "system", rawAccent = null, rawLegacyPreset = "light_peach"),
        )
    }

    @Test
    fun semanticColoursDoNotChangeWithAccent() {
        for (preset in ThemePreset.entries) {
            val base = polslColorsFor(preset, ThemeAccent.BLUE)
            for (accent in ThemeAccent.entries) {
                val c = polslColorsFor(preset, accent)
                assertEquals(base.accentBlue, c.accentBlue)
                assertEquals(base.accentCoral, c.accentCoral)
                assertEquals(base.accentEmerald, c.accentEmerald)
                assertEquals(base.accentAmber, c.accentAmber)
                assertEquals(base.accentRose, c.accentRose)
                assertEquals(base.moodleTint, c.moodleTint)
                assertEquals(base.urgentTint, c.urgentTint)
            }
        }
    }
}
