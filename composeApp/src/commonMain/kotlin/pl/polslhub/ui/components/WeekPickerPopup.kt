package pl.polslhub.ui.components

import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters

/**
 * Month calendar shown as a dropdown under the period switcher. In week mode a click
 * highlights and picks the whole week row; in day mode it picks the single day.
 */
@Composable
fun WeekPickerPopup(
    expanded: Boolean,
    selectedDate: LocalDate,
    todayDate: LocalDate,
    pickWholeWeek: Boolean,
    datesWithEvents: Set<LocalDate>,
    onPick: (LocalDate) -> Unit,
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
        var visibleMonth by remember { mutableStateOf(firstOfMonth(selectedDate)) }
        LaunchedEffect(expanded, selectedDate) {
            if (expanded) visibleMonth = firstOfMonth(selectedDate)
        }

        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp).width(296.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = DateTimeFormatters.formatMonthYear(visibleMonth),
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                    ),
                    modifier = Modifier.weight(1f).padding(start = 6.dp),
                )
                if (firstOfMonth(todayDate) != visibleMonth) {
                    Text(
                        text = "Dziś",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = colors.accent,
                            fontWeight = FontWeight.Bold,
                        ),
                        modifier = Modifier
                            .clip(CircleShape)
                            .interactiveClick { visibleMonth = firstOfMonth(todayDate) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                MonthArrow(left = true) { visibleMonth = visibleMonth.minus(1, DateTimeUnit.MONTH) }
                MonthArrow(left = false) { visibleMonth = visibleMonth.plus(1, DateTimeUnit.MONTH) }
            }

            Row(modifier = Modifier.padding(top = 4.dp)) {
                DayOfWeek.entries.forEach { dow ->
                    Text(
                        text = DateTimeFormatters.shortWeekdayTitle(dow),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) {
                                colors.textTertiary
                            } else {
                                colors.textSecondary
                            },
                            fontWeight = FontWeight.SemiBold,
                        ),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            AnimatedContent(
                targetState = visibleMonth,
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally(tween(220)) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(220)))
                        .togetherWith(
                            slideOutHorizontally(tween(160)) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(160)),
                        )
                },
                label = "monthGrid",
            ) { month ->
                MonthGrid(
                    month = month,
                    selectedDate = selectedDate,
                    todayDate = todayDate,
                    pickWholeWeek = pickWholeWeek,
                    datesWithEvents = datesWithEvents,
                    onPick = { date ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPick(date)
                        onDismiss()
                    },
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

@Composable
private fun MonthArrow(left: Boolean, onClick: () -> Unit) {
    val colors = LocalPolslColors.current
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .interactiveClick(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (left) {
                Icons.AutoMirrored.Outlined.KeyboardArrowLeft
            } else {
                Icons.AutoMirrored.Outlined.KeyboardArrowRight
            },
            contentDescription = if (left) "Poprzedni miesiąc" else "Następny miesiąc",
            tint = colors.textPrimary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun MonthGrid(
    month: LocalDate,
    selectedDate: LocalDate,
    todayDate: LocalDate,
    pickWholeWeek: Boolean,
    datesWithEvents: Set<LocalDate>,
    onPick: (LocalDate) -> Unit,
) {
    val colors = LocalPolslColors.current
    val weeks = remember(month) { monthWeeks(month) }
    val selectedMonday = DateTimeFormatters.weekMonday(selectedDate)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        weeks.forEach { monday ->
            val isSelectedWeek = pickWholeWeek && monday == selectedMonday
            val rowShape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .clip(rowShape)
                    .then(
                        if (isSelectedWeek) {
                            Modifier
                                .background(colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.26f))
                                .border(0.75.dp, colors.accent.copy(alpha = 0.45f), rowShape)
                        } else {
                            Modifier
                        },
                    )
                    .then(if (pickWholeWeek) Modifier.interactiveClick { onPick(monday) } else Modifier),
            ) {
                (0..6).forEach { offset ->
                    val date = monday.plus(offset, DateTimeUnit.DAY)
                    DayCell(
                        date = date,
                        inMonth = date.month == month.month,
                        isToday = date == todayDate,
                        isSelectedDay = !pickWholeWeek && date == selectedDate,
                        hasEvents = date in datesWithEvents,
                        onClick = if (pickWholeWeek) null else ({ onPick(date) }),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    inMonth: Boolean,
    isToday: Boolean,
    isSelectedDay: Boolean,
    hasEvents: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    Box(
        modifier = modifier.height(38.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .then(
                    when {
                        isSelectedDay -> Modifier.background(colors.accent)
                        isToday -> Modifier.border(1.25.dp, colors.accent, CircleShape)
                        else -> Modifier
                    },
                )
                .then(if (onClick != null) Modifier.interactiveClick(onClick = onClick) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelLarge.copy(
                    color = when {
                        isSelectedDay -> colors.onAccent
                        !inMonth -> colors.textTertiary.copy(alpha = 0.55f)
                        isToday -> colors.accent
                        else -> colors.textPrimary
                    },
                    lineHeight = 14.sp,
                    fontWeight = if (isToday || isSelectedDay) FontWeight.Bold else FontWeight.Medium,
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.Both,
                    ),
                ),
                modifier = Modifier.offset(y = (-1).dp),
            )
            if (hasEvents) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 3.5.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelectedDay) colors.onAccent else colors.accent.copy(alpha = if (inMonth) 0.9f else 0.4f),
                        ),
                )
            }
        }
    }
}

private fun firstOfMonth(date: LocalDate): LocalDate = LocalDate(date.year, date.month, 1)

/** Mondays of every week that touches [month] (always 6 rows so the popup never jumps in height). */
private fun monthWeeks(month: LocalDate): List<LocalDate> {
    val firstMonday = DateTimeFormatters.weekMonday(firstOfMonth(month))
    return (0 until 6).map { firstMonday.plus(it * 7, DateTimeUnit.DAY) }
}

