package pl.polslhub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.polslhub.ui.components.HairlineDivider
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.theme.LocalPolslColors

/** Start indent of text in a [SettingsRow] with leading icon (16dp padding + 22dp icon + 14dp gap). */
internal val SettingsTextIndent = 52.dp

/** Flat rounded card hosting settings rows separated by hairlines. */
@Composable
internal fun SettingsCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalPolslColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceCard),
        content = content,
    )
}

/** Settings section: a sentence-case caption above one flat [SettingsCard]. */
@Composable
internal fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalPolslColors.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = colors.textSecondary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                ),
            )
            trailingAction?.invoke()
        }
        SettingsCard(content = content)
    }
}

@Composable
internal fun SettingsDivider(startIndent: Dp = SettingsTextIndent) {
    HairlineDivider(startIndent = startIndent)
}

/**
 * One settings row: optional monochrome leading icon, title + optional subtitle, optional [value]
 * text, then a [trailing] slot or a chevron when clickable.
 */
@Composable
internal fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = LocalPolslColors.current.textPrimary,
    value: String? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    chevron: Boolean = onClick != null,
    maxSubtitleLines: Int = 2,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = LocalPolslColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .interactiveClick(enabled = enabled, highlightInset = 5.dp, onClick = onClick)
            .padding(PaddingValues(horizontal = 16.dp, vertical = 12.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) iconTint else colors.textTertiary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = if (enabled) colors.textPrimary else colors.textTertiary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                    ),
                    maxLines = maxSubtitleLines,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
        }
        if (value != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = colors.textSecondary,
                    fontSize = 14.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                trailing()
            }
        } else if (chevron) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.textTertiary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Row that opens a choice picker sheet/dialog, displaying the current value + up/down icon. */
@Composable
internal fun SettingsPickerRow(
    title: String,
    valueLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    val colors = LocalPolslColors.current
    SettingsRow(
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        enabled = enabled,
        chevron = false,
        modifier = modifier,
        trailing = {
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = if (enabled) colors.textPrimary else colors.textTertiary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                ),
                maxLines = 1,
            )
            Icon(
                imageVector = Icons.Outlined.UnfoldMore,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        },
    )
}

/** Row for an account or plan item whose actions live inside a sheet/dialog opened by tapping. */
@Composable
internal fun SettingsItemRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = LocalPolslColors.current.textPrimary,
    trailingText: String? = null,
    moreDescription: String = "Więcej opcji",
) {
    val colors = LocalPolslColors.current
    SettingsRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        iconTint = iconTint,
        value = trailingText,
        onClick = onClick,
        chevron = false,
        modifier = modifier,
        trailing = {
            Icon(
                imageVector = Icons.Outlined.MoreHoriz,
                contentDescription = moreDescription,
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        },
    )
}

/** Full-width action row used inside cards, picker sheets, and item action dialogs. */
@Composable
internal fun SettingsActionLinkRow(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    isDestructive: Boolean = false,
    isAccentLink: Boolean = false,
    isSelected: Boolean = false,
    isLoading: Boolean = false,
    enabled: Boolean = true,
    useRegularWeight: Boolean = false,
) {
    val colors = LocalPolslColors.current
    val fg = when {
        !enabled -> colors.textTertiary
        isDestructive -> colors.accentRose
        isAccentLink -> colors.accent
        else -> colors.textPrimary
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .interactiveClick(enabled = enabled && !isLoading, highlightInset = 5.dp, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = colors.accent,
                strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.width(14.dp))
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = fg,
                    fontSize = 15.sp,
                    fontWeight = if (useRegularWeight && !isSelected) FontWeight.Normal else FontWeight.SemiBold,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = colors.textSecondary,
                        fontSize = 12.5.sp,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
        }
        if (isSelected) {
            Spacer(modifier = Modifier.width(10.dp))
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = "Wybrano",
                tint = colors.accent,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

/** Toggle row without an icon tile. Leading icon is optional and defaults to none for sub-screens. */
@Composable
internal fun SwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val colors = LocalPolslColors.current
    val haptics = LocalHapticFeedback.current
    val toggle: (Boolean) -> Unit = { value ->
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onCheckedChange(value)
    }
    SettingsRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        enabled = enabled,
        chevron = false,
        onClick = if (enabled) ({ toggle(!checked) }) else null,
        modifier = modifier,
        trailing = {
            Switch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = toggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onAccent,
                    checkedTrackColor = colors.accent,
                    checkedBorderColor = colors.accent,
                    uncheckedThumbColor = colors.textSecondary,
                    uncheckedTrackColor = colors.glassSubtleTint,
                    uncheckedBorderColor = colors.borderTop,
                    disabledCheckedThumbColor = colors.onAccent.copy(alpha = 0.6f),
                    disabledCheckedTrackColor = colors.accent.copy(alpha = 0.35f),
                    disabledCheckedBorderColor = colors.accent.copy(alpha = 0.35f),
                    disabledUncheckedThumbColor = colors.textTertiary,
                    disabledUncheckedTrackColor = colors.glassSubtleTint,
                    disabledUncheckedBorderColor = colors.borderTop.copy(alpha = 0.5f),
                ),
            )
        },
    )
}

/** Free-form block inside a section (text fields, status hints) with standard horizontal padding. */
@Composable
internal fun SettingsBlock(
    modifier: Modifier = Modifier,
    verticalSpacing: Dp = 10.dp,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing),
    ) { content() }
}
