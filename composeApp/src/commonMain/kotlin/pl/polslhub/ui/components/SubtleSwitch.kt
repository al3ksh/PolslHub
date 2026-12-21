package pl.polslhub.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.floatingGlassBevel

/**
 * Quiet segmented text switch used for primary tab switching on phone screens
 * (Kursy | Terminy, USOS | Sprawdziany | Moodle, ...). The big glass [SegmentedPillBar] stays in Settings.
 */
@Composable
fun <T> SubtleSegmentSwitch(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    itemHorizontalPadding: Dp = 14.dp,
    fillWidth: Boolean = false,
    onReselect: ((T) -> Unit)? = null,
) {
    val colors = LocalPolslColors.current
    val glassBevel = remember(colors.isLight, colors.textPrimary) { floatingGlassBevel(colors) }
    val trackShape = RoundedCornerShape(12.dp)
    val itemShape = RoundedCornerShape(10.dp)
    val selectedBg = if (colors.isLight) {
        colors.surfaceElevated
    } else {
        Color.White.copy(alpha = 0.13f)
    }
    Row(
        modifier = modifier
            .clip(trackShape)
            .background(colors.glassSubtleTint, trackShape)
            .border(0.75.dp, colors.bevelBrush, trackShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier = (if (fillWidth) Modifier.weight(1f) else Modifier)
                    .clip(itemShape)
                    .then(
                        if (isSelected) {
                            Modifier
                                .background(selectedBg, itemShape)
                                .border(0.75.dp, glassBevel, itemShape)
                        } else {
                            Modifier
                        },
                    )
                    .interactiveClick { if (!isSelected) onSelect(value) else onReselect?.invoke(value) }
                    .padding(horizontal = itemHorizontalPadding, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = if (isSelected) colors.textPrimary else colors.textSecondary,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}
