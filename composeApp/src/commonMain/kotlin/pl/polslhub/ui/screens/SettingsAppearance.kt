package pl.polslhub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pl.polslhub.app.ThemeAccent
import pl.polslhub.app.ThemeMode
import pl.polslhub.platform.AppIconPlatform
import pl.polslhub.platform.AppIconVariant
import pl.polslhub.platform.PlatformInfo
import pl.polslhub.ui.components.SubtleSegmentSwitch
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.theme.LocalPolslColors

/**
 * Reusable appearance controls hostable as a full Settings page, dialog, or bottom sheet:
 * "Motyw" (system / light / dark), "Akcent" (6 dots), and "Ikona aplikacji".
 */
@Composable
internal fun AppearanceContent(
    selectedMode: ThemeMode,
    selectedAccent: ThemeAccent,
    onSelectMode: (ThemeMode) -> Unit,
    onSelectAccent: (ThemeAccent) -> Unit,
    onIconChanged: () -> Unit = {},
    initialSelectedIcon: AppIconVariant = AppIconPlatform.current(),
    allowIconSwitch: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppearanceCard(title = "Motyw") {
            ThemeModePicker(
                selectedMode = selectedMode,
                onSelectMode = onSelectMode,
            )
            Text(
                text = selectedMode.hint(colors.isLight, PlatformInfo.systemThemeSubject),
                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                modifier = Modifier.padding(top = 9.dp),
            )
        }

        AppearanceCard(title = "Akcent") {
            ThemeAccentDots(
                selectedAccent = selectedAccent,
                isLight = colors.isLight,
                onSelectAccent = onSelectAccent,
            )
            Text(
                text = selectedAccent.displayName,
                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                modifier = Modifier.padding(top = 9.dp),
            )
        }

        if (allowIconSwitch && AppIconPlatform.isSupported) {
            AppearanceCard(title = "Ikona aplikacji") {
                AppIconPickerRow(
                    initialSelected = initialSelectedIcon,
                    onChanged = onIconChanged,
                )
            }
        }
    }
}

@Composable
private fun AppearanceCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val colors = LocalPolslColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceCard)
            .padding(14.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
            ),
            modifier = Modifier.padding(bottom = 10.dp),
        )
        content()
    }
}

@Composable
internal fun ThemeModePicker(
    selectedMode: ThemeMode,
    onSelectMode: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = remember {
        ThemeMode.entries.map { it to it.label(PlatformInfo.systemThemeModeLabel) }
    }
    SubtleSegmentSwitch(
        options = options,
        selected = selectedMode,
        onSelect = onSelectMode,
        itemHorizontalPadding = 8.dp,
        fillWidth = true,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
internal fun ThemeAccentDots(
    selectedAccent: ThemeAccent,
    isLight: Boolean,
    onSelectAccent: (ThemeAccent) -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.foundation.layout.Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThemeAccent.entries.forEach { accent ->
            val isSelected = accent == selectedAccent
            val dotColor = Color(accent.hexFor(isLight))
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .then(
                        if (isSelected) {
                            Modifier.border(2.dp, dotColor, CircleShape)
                        } else {
                            Modifier
                        },
                    )
                    .semantics {
                        contentDescription = accent.displayName
                        selected = isSelected
                    }
                    .interactiveClick { onSelectAccent(accent) },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
        }
    }
}
