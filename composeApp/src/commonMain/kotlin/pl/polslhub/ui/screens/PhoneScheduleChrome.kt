package pl.polslhub.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import pl.polslhub.model.Lesson
import pl.polslhub.model.MoodleAssignment
import pl.polslhub.model.Plan
import pl.polslhub.model.PlanKind
import pl.polslhub.ui.ScheduleViewMode
import pl.polslhub.ui.components.LargeTitleHeader
import pl.polslhub.ui.components.WeekPickerPopup
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.components.planKindIcon
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.ui.components.overlayCard
import pl.polslhub.ui.components.rememberOverlayFade
import pl.polslhub.ui.components.overlayContainerColor

/** Up to two initials from a display name, skipping titles such as "dr" / "prof." / "inż.". */
private fun initialsOf(name: String): String? {
    val parts = name.trim().split(' ').filter { it.isNotEmpty() && it.first().isLetter() && !it.endsWith(".") }
    return when {
        parts.size >= 2 -> "${parts.first().first().uppercaseChar()}${parts.last().first().uppercaseChar()}"
        parts.size == 1 -> parts.first().take(2).uppercase()
        else -> null
    }
}

private fun String.capFirst(): String = replaceFirstChar { it.uppercase() }

private fun zajeciaLabel(n: Int): String = when {
    n == 0 -> "brak zajęć"
    n == 1 -> "1 zajęcie"
    n % 10 in 2..4 && n % 100 !in 12..14 -> "$n zajęcia"
    else -> "$n zajęć"
}

/** Phone Plan header: eyebrow (relative day), weekday title, "30 listopada · 3 zajęcia", avatar menu. */
@Composable
internal fun PhoneScheduleHeader(
    mode: ScheduleViewMode,
    shownDate: LocalDate,
    todayDate: LocalDate,
    periodLabel: String,
    lessonCount: Int,
    plans: List<Plan>,
    activePlan: Plan?,
    usosDisplayName: String? = null,
    unseenNotifications: Int,
    hasPendingUpdate: Boolean,
    onSelectPlan: (String) -> Unit,
    onOpenAddPlan: () -> Unit,
    onOpenManagePlans: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    collapse: () -> Float = { 0f },
) {
    val colors = LocalPolslColors.current
    val eyebrow: String
    val title: String
    val subtitle: String
    if (mode == ScheduleViewMode.DAY) {
        val parts = DateTimeFormatters.formatFullDate(shownDate).split(", ")
        val dayMonth = parts.getOrNull(1).orEmpty()
        eyebrow = when (shownDate) {
            todayDate -> "DZIŚ"
            todayDate.plus(1, DateTimeUnit.DAY) -> "JUTRO"
            todayDate.plus(-1, DateTimeUnit.DAY) -> "WCZORAJ"
            else -> dayMonth.uppercase()
        }
        title = parts.firstOrNull().orEmpty().capFirst()
        subtitle = dayMonth + " · " + zajeciaLabel(lessonCount)
    } else {
        eyebrow = "TYDZIEŃ"
        title = periodLabel
        subtitle = zajeciaLabel(lessonCount)
    }
    var menu by remember { mutableStateOf(false) }
    val otherPlan = activePlan?.takeIf { it.kind != PlanKind.ME }
    LargeTitleHeader(
        eyebrow = if (otherPlan != null) "$eyebrow · PLAN: ${otherPlan.name}" else eyebrow,
        title = title,
        subtitle = subtitle,
        modifier = Modifier.padding(horizontal = 4.dp),
        collapse = collapse,
        compactTitle = if (mode == ScheduleViewMode.DAY) {
            title + ", " + DateTimeFormatters.formatFullDate(shownDate).split(", ").getOrNull(1).orEmpty()
                .split(" ").let { p -> if (p.size >= 2) p[0] + " " + p[1].take(3) else p.joinToString(" ") }
        } else null,
        trailing = {
            Box {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.26f))
                        .interactiveClick { menu = true },
                    contentAlignment = Alignment.Center,
                ) {
                    val label = if (otherPlan != null) {
                        if (otherPlan.kind == PlanKind.LECTURER) initialsOf(otherPlan.name) else null
                    } else {
                        usosDisplayName?.let { initialsOf(it) }
                    }
                    if (label != null) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = colors.accent,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    } else {
                        Icon(
                            planKindIcon(otherPlan?.kind ?: PlanKind.ME),
                            "Menu",
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (unseenNotifications > 0 || hasPendingUpdate) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(colors.accentRose),
                    )
                }
                val menuFade = rememberOverlayFade(menu)
                DropdownMenu(
                    expanded = menuFade.expanded,
                    onDismissRequest = { menu = false },
                    containerColor = overlayContainerColor(),
                    shadowElevation = 0.dp, // shadow is outside the faded card and would linger after close
                    tonalElevation = 0.dp,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.overlayCard(RoundedCornerShape(18.dp), menuFade.alpha),
                    offset = DpOffset(0.dp, 6.dp),
                ) {
                    Column(
                        modifier = Modifier.width(260.dp).padding(horizontal = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "PLAN",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = colors.textTertiary,
                                fontWeight = FontWeight.Bold,
                            ),
                            modifier = Modifier.padding(start = 10.dp, top = 2.dp, bottom = 2.dp),
                        )
                        plans.forEach { plan ->
                            val selected = plan.id == activePlan?.id
                            MenuLine(
                                icon = planKindIcon(plan.kind),
                                text = plan.name,
                                selected = selected,
                                trailing = if (selected) Icons.Outlined.Check else null,
                            ) {
                                menu = false
                                if (!selected) onSelectPlan(plan.id)
                            }
                        }
                        MenuLine(icon = Icons.Outlined.Add, text = "Dodaj plan") { menu = false; onOpenAddPlan() }
                        Box(
                            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).height(1.dp)
                                .background(colors.divider),
                        )
                        MenuLine(
                            icon = Icons.Outlined.Notifications,
                            text = "Powiadomienia",
                            badge = unseenNotifications > 0,
                        ) { menu = false; onOpenNotifications() }
                        MenuLine(
                            icon = Icons.Outlined.Settings,
                            text = "Ustawienia",
                            badge = hasPendingUpdate,
                        ) { menu = false; onOpenSettings() }
                        MenuLine(icon = Icons.Outlined.Settings, text = "Zarządzaj planami") {
                            menu = false
                            onOpenManagePlans()
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun MenuLine(
    icon: ImageVector,
    text: String,
    selected: Boolean = false,
    badge: Boolean = false,
    trailing: ImageVector? = null,
    onClick: () -> Unit,
) {
    val colors = LocalPolslColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .interactiveClick(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (selected) colors.accent else colors.textSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = if (selected) colors.accent else colors.textPrimary,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (badge) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(7.dp).clip(CircleShape).background(colors.accentRose))
        }
        if (trailing != null) {
            Spacer(Modifier.weight(1f))
            Icon(trailing, null, tint = colors.accent, modifier = Modifier.size(16.dp))
        }
    }
}

/** Row under the header: calendar picker icon on the left, "Dzień · Tydzień" text toggle on the right. */
@Composable
internal fun PhoneModeRow(
    mode: ScheduleViewMode,
    selectedDate: LocalDate,
    todayDate: LocalDate,
    datesWithEvents: Set<LocalDate>,
    onPickDate: (LocalDate) -> Unit,
    onSelectMode: (ScheduleViewMode) -> Unit,
) {
    val colors = LocalPolslColors.current
    var picker by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp).height(32.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Box(
                modifier = Modifier.clip(CircleShape).interactiveClick { picker = true }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
            ) {
                // Both day and week titles already show the active date / range in the header above.
                Icon(
                    Icons.Outlined.CalendarMonth,
                    contentDescription = if (mode == ScheduleViewMode.WEEK) "Wybierz tydzień" else "Wybierz dzień",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
            WeekPickerPopup(
                expanded = picker,
                selectedDate = selectedDate,
                todayDate = todayDate,
                pickWholeWeek = mode == ScheduleViewMode.WEEK,
                datesWithEvents = datesWithEvents,
                onPick = onPickDate,
                onDismiss = { picker = false },
            )
        }
        Spacer(Modifier.weight(1f))
        ModeWord("Dzień", mode == ScheduleViewMode.DAY) { onSelectMode(ScheduleViewMode.DAY) }
        Text(" · ", style = MaterialTheme.typography.labelLarge.copy(color = colors.textTertiary))
        ModeWord("Tydzień", mode == ScheduleViewMode.WEEK) { onSelectMode(ScheduleViewMode.WEEK) }
    }
}

@Composable
private fun ModeWord(text: String, active: Boolean, onClick: () -> Unit) {
    val colors = LocalPolslColors.current
    val fg by animateColorAsState(if (active) colors.accent else colors.textTertiary, tween(140), label = "modeWord")
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(
            color = fg,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
        ),
        modifier = Modifier.clip(CircleShape).interactiveClick(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
    )
}

/**
 * Flat week strip: no card, no arrows. Selected day = accent filled circle (slides with the pager via
 * [pillPos], read in graphicsLayer only), under each day a load bar proportional to lesson hours.
 */
@Composable
internal fun PhoneWeekStrip(
    selectedDate: LocalDate,
    pillPos: (LocalDate) -> Float,
    todayDate: LocalDate,
    lessonsByDay: Map<LocalDate, List<Lesson>>,
    assignmentsByDay: Map<LocalDate, List<MoodleAssignment>>,
    onSelectDate: (LocalDate) -> Unit,
) {
    val colors = LocalPolslColors.current
    val shownMonday = DateTimeFormatters.weekMonday(selectedDate)
    AnimatedContent(
        targetState = shownMonday,
        transitionSpec = {
            val dir = if (targetState > initialState) 1 else -1
            (slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { dir * it } + fadeIn(tween(220)))
                .togetherWith(
                    slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { -dir * it } + fadeOut(tween(160)),
                )
        },
        label = "phoneStripWeek",
        modifier = Modifier.fillMaxWidth().clipToBounds(),
    ) { mon ->
        val weekDates = remember(mon) { (0..6).map { mon.plus(it, DateTimeUnit.DAY) } }
        val loads = remember(mon, lessonsByDay) {
            weekDates.map { d ->
                lessonsByDay[d].orEmpty().sumOf { it.endEpochMs - it.startEpochMs } / 3_600_000f
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            // Sliding circle: a 1/7-wide slot whose centred disc moves with the pager (draw phase only).
            Box(
                modifier = Modifier
                    .fillMaxWidth(1f / 7f)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = pillPos(mon).coerceIn(0f, 6f) * size.width },
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 22.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.accent),
                )
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                weekDates.forEachIndexed { i, date ->
                    val isSelected = date == selectedDate
                    val isToday = date == todayDate
                    val hasAssignments = assignmentsByDay[date]?.isNotEmpty() == true
                    val load = (loads[i] / 8f).coerceIn(0f, 1f)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .interactiveClick { onSelectDate(date) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier.height(14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = DateTimeFormatters.shortWeekdayTitle(date.dayOfWeek).uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = colors.textTertiary,
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeightStyle = LineHeightStyle(
                                        alignment = LineHeightStyle.Alignment.Center,
                                        trim = LineHeightStyle.Trim.Both,
                                    ),
                                ),
                            )
                        }
                        Box(modifier = Modifier.padding(top = 4.dp).size(36.dp), contentAlignment = Alignment.Center) {
                            val dayStyle = MaterialTheme.typography.titleMedium.copy(
                                lineHeight = 16.sp,
                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                                lineHeightStyle = LineHeightStyle(
                                    alignment = LineHeightStyle.Alignment.Center,
                                    trim = LineHeightStyle.Trim.Both,
                                ),
                            )
                            // Two stacked labels cross-faded by how much the sliding circle actually covers
                            // this day (draw phase only), so digits stay readable mid-swipe.
                            Text(
                                text = date.dayOfMonth.toString(),
                                style = dayStyle.copy(color = if (isToday) colors.accent else colors.textPrimary),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.offset(y = (-0.75).dp)
                                    .graphicsLayer { alpha = 1f - pillOverlap(pillPos(mon), i) },
                            )
                            Text(
                                text = date.dayOfMonth.toString(),
                                style = dayStyle.copy(color = colors.onAccent),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.offset(y = (-0.75).dp)
                                    .graphicsLayer { alpha = pillOverlap(pillPos(mon), i) },
                            )
                        }
                        Box(
                            modifier = Modifier
                                .padding(top = 3.dp)
                                .width(22.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(colors.textTertiary.copy(alpha = 0.18f)),
                        ) {
                            if (load > 0f || hasAssignments) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(if (load > 0f) 0.25f + 0.75f * load else 0.25f)
                                        .fillMaxHeight()
                                        .background(
                                            if (isSelected) colors.accent else colors.textTertiary.copy(alpha = 0.55f),
                                        ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Fraction (0..1) of day slot [index] covered by the sliding circle at fractional position [pos]. */
internal fun pillOverlap(pos: Float, index: Int): Float =
    (1f - kotlin.math.abs(pos.coerceIn(0f, 6f) - index)).coerceIn(0f, 1f)
