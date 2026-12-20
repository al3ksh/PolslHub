package pl.polslhub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pl.polslhub.app.ThemePreset
import pl.polslhub.platform.AppIconPlatform
import pl.polslhub.ui.components.GlassDialog
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.components.OverlayModalBottomSheet
import pl.polslhub.ui.components.overlayContainerColor

/**
 * Settings "Wygląd": one compact row (current theme swatch + app icon thumbnail as trailing preview)
 * that opens [AppearanceSheet]. Replaces the former inline theme grid + icon picker.
 */
@Composable
internal fun AppearanceRow(
    selectedPreset: ThemePreset,
    isWide: Boolean,
    onSelectTheme: (ThemePreset) -> Unit,
    allowIconSwitch: Boolean = true,
) {
    val colors = LocalPolslColors.current
    var open by remember { mutableStateOf(false) }
    // Re-read after the sheet closes so the thumbnail follows icon changes made inside it.
    var iconRevision by remember { mutableStateOf(0) }
    val iconSupported = allowIconSwitch && AppIconPlatform.isSupported
    val iconVariant = if (iconSupported) remember(iconRevision) { AppIconPlatform.current() } else null
    SettingsRow(
        title = "Wygląd",
        subtitle = if (iconVariant != null) {
            "${selectedPreset.displayName} · ikona ${iconVariant.label}"
        } else {
            selectedPreset.displayName
        },
        icon = Icons.Outlined.Palette,
        iconTint = colors.accentCoral,
        onClick = { open = true },
        trailing = {
            ThemeSwatchDot(selectedPreset, size = 22.dp)
            if (iconVariant != null) AppIconPreview(iconVariant, size = 24.dp)
        },
    )
    val dismiss: () -> Unit = {
        open = false
        iconRevision += 1
    }
    if (isWide) {
        GlassDialog(visible = open, onDismissRequest = dismiss, title = "Wygląd") {
            AppearanceContent(
                selectedPreset = selectedPreset,
                onSelectTheme = onSelectTheme,
                onIconChanged = { iconRevision += 1 },
                allowIconSwitch = allowIconSwitch,
            )
        }
    } else if (open) {
        @OptIn(ExperimentalMaterial3Api::class)
        OverlayModalBottomSheet(onDismissRequest = dismiss) {
            Text(
                text = "Wygląd",
                style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary, fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 4.dp),
            )
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                AppearanceContent(
                    selectedPreset = selectedPreset,
                    onSelectTheme = onSelectTheme,
                    onIconChanged = { iconRevision += 1 },
                    allowIconSwitch = allowIconSwitch,
                )
            }
        }
    }
}

/** Sheet body: "Motyw" (light + dark swatches) and "Ikona aplikacji". Changes apply live. */
@Composable
internal fun AppearanceContent(
    selectedPreset: ThemePreset,
    onSelectTheme: (ThemePreset) -> Unit,
    onIconChanged: () -> Unit,
    initialSelectedIcon: pl.polslhub.platform.AppIconVariant = AppIconPlatform.current(),
    allowIconSwitch: Boolean = true,
) {
    val lightPresets = remember { ThemePreset.entries.filter { it.isLight } }
    val darkPresets = remember { ThemePreset.entries.filter { !it.isLight } }
    AppearanceSectionTitle("Motyw")
    ThemePresetGroup("Jasne", lightPresets, selectedPreset, onSelectTheme)
    ThemePresetGroup("Ciemne", darkPresets, selectedPreset, onSelectTheme)
    if (allowIconSwitch && AppIconPlatform.isSupported) {
        AppearanceSectionTitle("Ikona aplikacji")
        AppIconPickerRow(initialSelected = initialSelectedIcon, onChanged = onIconChanged)
    }
}

@Composable
private fun AppearanceSectionTitle(text: String) {
    val colors = LocalPolslColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(color = colors.textPrimary, fontWeight = FontWeight.Bold),
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 2.dp),
    )
}

private fun themeSwatchColors(preset: ThemePreset): List<Color> = when (preset) {
    ThemePreset.LIGHT -> listOf(Color(0xFFEEF3FA), Color(0xFFBFDBFE), Color(0xFF2563EB))
    ThemePreset.LIGHT_PEACH -> listOf(Color(0xFFEAF2FF), Color(0xFFFCE6D8), Color(0xFFEA580C))
    ThemePreset.LIGHT_MINT -> listOf(Color(0xFFECF8F4), Color(0xFFA7F3D0), Color(0xFF059669))
    ThemePreset.LIGHT_LAVENDER -> listOf(Color(0xFFF4EFFD), Color(0xFFDDD6FE), Color(0xFF7C3AED))
    ThemePreset.LIGHT_PAPER -> listOf(Color(0xFFF7F4ED), Color(0xFFEADBC4), Color(0xFFB45309))
    ThemePreset.OBSIDIAN -> listOf(Color(0xFF040507), Color(0xFF11141B), Color(0xFF60A5FA))
    ThemePreset.GRAPHITE -> listOf(Color(0xFF101010), Color(0xFF1E1E1E), Color(0xFF2C2C2C))
    ThemePreset.MIDNIGHT -> listOf(Color(0xFF070D1C), Color(0xFF0E2046), Color(0xFF60A5FA))
    ThemePreset.EMERALD -> listOf(Color(0xFF051210), Color(0xFF0B221D), Color(0xFF34D399))
    ThemePreset.AMETHYST -> listOf(Color(0xFF0B0714), Color(0xFF180F2D), Color(0xFFA78BFA))
}

@Composable
private fun ThemeSwatchDot(preset: ThemePreset, size: androidx.compose.ui.unit.Dp, content: @Composable () -> Unit = {}) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(themeSwatchColors(preset)))
            .border(
                width = 1.dp,
                color = if (preset.isLight) Color(0xFF0F172A).copy(alpha = 0.18f) else Color.White.copy(alpha = 0.45f),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun ThemePresetGroup(
    title: String,
    presets: List<ThemePreset>,
    selectedPreset: ThemePreset,
    onSelectTheme: (ThemePreset) -> Unit,
) {
    val colors = LocalPolslColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(
                color = colors.textSecondary,
                fontWeight = FontWeight.SemiBold,
            ),
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columns = if (maxWidth >= 430.dp) 5 else 3
            val rows = presets.chunked(columns)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                rows.forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        rowPresets.forEach { preset ->
                            ThemeSwatchTile(
                                preset = preset,
                                selected = preset == selectedPreset,
                                onClick = { onSelectTheme(preset) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat((columns - rowPresets.size).coerceAtLeast(0)) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatchTile(
    preset: ThemePreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (selected) {
                    Modifier.border(1.5.dp, colors.accent, RoundedCornerShape(14.dp))
                } else {
                    Modifier
                },
            )
            .interactiveClick(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        ThemeSwatchDot(preset, size = 28.dp) {
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Wybrano",
                    tint = if (preset.isLight) Color(0xFF0F172A) else Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Text(
            text = preset.displayName,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (selected) colors.textPrimary else colors.textSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
        )
    }
}
