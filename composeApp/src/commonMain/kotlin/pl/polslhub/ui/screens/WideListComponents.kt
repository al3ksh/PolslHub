package pl.polslhub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.PolslShapes

/**
 * Selected state of a master list row: accent tint and a left accent bar, cut to the row shape.
 * Hover is drawn by [pl.polslhub.ui.components.LongPressMenuBox].
 */
@Composable
internal fun Modifier.selectedRow(selected: Boolean): Modifier {
    if (!selected) return this
    val colors = LocalPolslColors.current
    val accent = colors.accent
    return this
        .clip(PolslShapes.Row)
        .background(accent.copy(alpha = if (colors.isLight) 0.10f else 0.14f))
        .drawBehind {
            val barW = 3.dp.toPx()
            val insetY = 8.dp.toPx()
            drawRoundRect(
                color = accent,
                topLeft = Offset(-barW, insetY),
                size = Size(barW * 2f, (size.height - insetY * 2f).coerceAtLeast(0f)),
                cornerRadius = CornerRadius(barW, barW),
            )
        }
}

/** Quiet bordered header action button for wide screens (matches the desktop mockup). */
@Composable
internal fun WideHeaderButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
) {
    val colors = LocalPolslColors.current
    val shape = RoundedCornerShape(10.dp)
    val borderColor = if (accent) colors.accent.copy(alpha = 0.45f) else colors.divider
    val bgColor = if (accent) colors.accent.copy(alpha = if (colors.isLight) 0.10f else 0.16f) else Color.Transparent
    val fg = if (accent) colors.accent else colors.textSecondary
    Row(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .interactiveClick(onClick = onClick)
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                color = if (accent) fg else colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** Quiet rounded-square icon button for wide headers (refresh, open external, etc.). */
@Composable
internal fun WideHeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
    isLoading: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = LocalPolslColors.current
    val focusManager = LocalFocusManager.current
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .interactiveClick(enabled = enabled && !isLoading) {
                focusManager.clearFocus(force = true)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(15.dp),
                color = colors.textSecondary,
                strokeWidth = 2.dp,
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) colors.textSecondary else colors.textTertiary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
