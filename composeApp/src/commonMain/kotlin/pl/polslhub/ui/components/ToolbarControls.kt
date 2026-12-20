package pl.polslhub.ui.components

import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.polslhub.model.Plan
import pl.polslhub.model.PlanKind
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.LocalBackdropHazeState
import pl.polslhub.ui.theme.PolslShapes
import pl.polslhub.ui.theme.frostedGlass
import pl.polslhub.ui.util.DateTimeFormatters

/** Every control in the schedule toolbar shares this height so the row reads as one bar. */
val ToolbarHeight = 38.dp
private val ToolbarInnerButton = 32.dp

/** Frosted pill that holds several [ToolbarGroupIcon]s / labels as one control. */
@Composable
fun ToolbarGroup(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = LocalPolslColors.current
    Row(
        modifier = modifier
            .height(ToolbarHeight)
            .frostedGlass(
                hazeState = LocalBackdropHazeState.current,
                shape = PolslShapes.Pill,
                tint = colors.glassPillTint,
                bevelBrush = SolidColor(colors.textPrimary.copy(alpha = 0.10f)),
                blurRadius = 20.dp,
                sheen = false,
            )
            .padding(horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
fun ToolbarGroupIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isLoading: Boolean = false,
) {
    val colors = LocalPolslColors.current
    Box(
        modifier = Modifier
            .size(ToolbarInnerButton)
            .clip(CircleShape)
            .interactiveClick(enabled = enabled && !isLoading, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(15.dp),
                color = colors.textPrimary,
                strokeWidth = 2.dp,
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) colors.textPrimary else colors.textTertiary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * Period label whose text change slides + fades in the direction of [order] (e.g. epoch day),
 * without animating the container size so neighbouring controls never jump.
 */
@Composable
fun AnimatedPeriodText(
    text: String,
    order: Long,
    style: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
) {
    androidx.compose.animation.AnimatedContent(
        targetState = text to order,
        transitionSpec = {
            val dir = if (targetState.second >= initialState.second) 1 else -1
            (
                androidx.compose.animation.slideInHorizontally(tween(220)) { dir * it / 3 } +
                    androidx.compose.animation.fadeIn(tween(200))
                ).togetherWith(
                androidx.compose.animation.slideOutHorizontally(tween(160)) { -dir * it / 3 } +
                    androidx.compose.animation.fadeOut(tween(120)),
            ).using(androidx.compose.animation.SizeTransform(clip = false) { _, _ ->
                androidx.compose.animation.core.snap()
            })
        },
        contentAlignment = Alignment.Center,
        label = "periodText",
        modifier = modifier,
    ) { (t, _) ->
        Text(text = t, style = style, maxLines = 1, softWrap = false)
    }
}

/** Clickable label inside a [ToolbarGroup] (e.g. the period with its calendar icon). */
@Composable
fun ToolbarGroupLabel(
    text: String,
    onClick: () -> Unit,
    leadingIcon: ImageVector? = null,
    minWidth: androidx.compose.ui.unit.Dp = 0.dp,
    modifier: Modifier = Modifier,
    order: Long = 0L,
) {
    val colors = LocalPolslColors.current
    Row(
        modifier = modifier
            .height(ToolbarInnerButton)
            .widthIn(min = minWidth)
            .clip(CircleShape)
            .interactiveClick(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, null, tint = colors.accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
        }
        AnimatedPeriodText(
            text = text,
            order = order,
            style = MaterialTheme.typography.labelLarge.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
            ),
        )
    }
}

fun planKindIcon(kind: PlanKind): ImageVector = when (kind) {
    PlanKind.ME -> Icons.Outlined.Person
    PlanKind.GROUP -> Icons.Outlined.Groups
    PlanKind.LECTURER -> Icons.Outlined.School
    PlanKind.ROOM -> Icons.Outlined.MeetingRoom
}

private fun planKindLabel(kind: PlanKind): String = when (kind) {
    PlanKind.ME -> "Mój plan"
    PlanKind.GROUP -> "Grupa"
    PlanKind.LECTURER -> "Prowadzący"
    PlanKind.ROOM -> "Sala"
}

/** The toolbar's plan switcher: kind icon, name, chevron that flips while the menu is open. */
@Composable
fun PlanSwitcherPill(
    activePlan: Plan?,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    val chevron by animateFloatAsState(if (expanded) 180f else 0f, tween(200), label = "planChevron")
    Row(
        modifier = modifier
            .height(ToolbarHeight)
            .frostedGlass(
                hazeState = LocalBackdropHazeState.current,
                shape = PolslShapes.Pill,
                tint = colors.glassPillTint,
                bevelBrush = SolidColor(colors.textPrimary.copy(alpha = 0.10f)),
                blurRadius = 20.dp,
                sheen = false,
            )
            .interactiveClick(onClick = onClick)
            .padding(start = 4.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.24f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = activePlan?.let { planKindIcon(it.kind) } ?: Icons.Outlined.Person,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.width(9.dp))
        Text(
            text = activePlan?.name ?: "Wybierz plan",
            style = MaterialTheme.typography.labelLarge.copy(
                color = colors.textPrimary,
                lineHeight = 15.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.Both,
                ),
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(5.dp))
        Icon(
            imageVector = Icons.Outlined.ExpandMore,
            contentDescription = "Zmień plan",
            tint = colors.textSecondary,
            modifier = Modifier.size(17.dp).graphicsLayer { rotationZ = chevron },
        )
    }
}

/** Rounded plan menu, styled like [WeekPickerPopup]. */
@Composable
fun PlanPickerPopup(
    expanded: Boolean,
    plans: List<Plan>,
    activePlanId: String?,
    onSelect: (String) -> Unit,
    onAddPlan: () -> Unit,
    onManagePlans: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val haptics = LocalHapticFeedback.current
    val fade = rememberOverlayFade(expanded)
    DropdownMenu(
        expanded = fade.expanded,
        onDismissRequest = onDismiss,
        containerColor = overlayContainerColor(),
        shadowElevation = 0.dp, // shadow is outside the faded card and would linger after close
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.overlayCard(RoundedCornerShape(22.dp), fade.alpha),
        offset = DpOffset(0.dp, 6.dp),
    ) {
        Column(
            modifier = Modifier.width(290.dp).padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "PLANY",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = colors.textTertiary,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = Modifier.padding(start = 10.dp, top = 2.dp, bottom = 4.dp),
            )
            plans.forEach { plan ->
                val selected = plan.id == activePlanId
                PlanRow(plan = plan, selected = selected) {
                    if (!selected) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDismiss()
                    onSelect(plan.id)
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .height(1.dp)
                    .background(colors.divider),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MenuChip(
                    text = "Dodaj plan",
                    icon = Icons.Outlined.Add,
                    accent = true,
                    modifier = Modifier.weight(1f),
                ) {
                    onDismiss()
                    onAddPlan()
                }
                MenuChip(
                    text = "Zarządzaj",
                    icon = Icons.Outlined.Settings,
                    accent = false,
                    modifier = Modifier.weight(1f),
                ) {
                    onDismiss()
                    onManagePlans()
                }
            }
        }
    }
}

@Composable
private fun PlanRow(plan: Plan, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalPolslColors.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) colors.accent.copy(alpha = if (colors.isLight) 0.10f else 0.16f) else Color.Transparent)
            .interactiveClick(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (selected) colors.accent else colors.glassSubtleTint)
                .border(0.75.dp, if (selected) Color.Transparent else colors.borderTop, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = planKindIcon(plan.kind),
                contentDescription = null,
                tint = if (selected) colors.onAccent else colors.textSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = plan.name,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = colors.textPrimary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${planKindLabel(plan.kind)} · ${DateTimeFormatters.formatRelativeSync(plan.lastSyncedAtEpochMs)}",
                style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) {
            Icon(Icons.Outlined.Check, null, tint = colors.accent, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun MenuChip(
    text: String,
    icon: ImageVector,
    accent: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val fg = if (accent) colors.accent else colors.textSecondary
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(CircleShape)
            .background(if (accent) colors.accent.copy(alpha = if (colors.isLight) 0.10f else 0.16f) else colors.glassSubtleTint)
            .interactiveClick(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(color = fg, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
        )
    }
}
