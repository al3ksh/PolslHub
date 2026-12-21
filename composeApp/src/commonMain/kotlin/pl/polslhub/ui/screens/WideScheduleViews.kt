package pl.polslhub.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.delay
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import pl.polslhub.model.Lesson
import pl.polslhub.model.MoodleAssignment
import pl.polslhub.model.Plan
import pl.polslhub.model.PlanKind
import pl.polslhub.ui.ScheduleViewMode
import pl.polslhub.ui.components.EmptyDayWideCard
import pl.polslhub.ui.components.HairlineDivider
import pl.polslhub.ui.components.LessonTypeTag
import pl.polslhub.ui.components.LongPressMenuBox
import pl.polslhub.ui.components.PlanPickerPopup
import pl.polslhub.ui.components.SubtleSegmentSwitch
import pl.polslhub.ui.components.WeekPickerPopup
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.components.lessonStyleFor
import pl.polslhub.ui.components.overlayCard
import pl.polslhub.ui.components.rememberEmptyDayScene
import pl.polslhub.ui.components.rememberOverlayBlur
import pl.polslhub.ui.components.shortLocation
import pl.polslhub.ui.components.shortTeachers
import pl.polslhub.ui.components.typeTagLabel
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters
import kotlin.math.roundToInt

private val WIDE_HOUR_RULER_WIDTH = 48.dp
/** Below this the week grid scrolls instead of squeezing lessons further. */
private val WIDE_WEEK_MIN_HOUR_HEIGHT = 40.dp

internal fun isoWeekNumber(date: LocalDate): Int {
    val thursday = date.plus(4 - date.dayOfWeek.isoDayNumber, DateTimeUnit.DAY)
    val jan1 = LocalDate(thursday.year, 1, 1)
    return jan1.daysUntil(thursday) / 7 + 1
}

private fun wideShortMonthUpper(month: Month): String = when (month) {
    Month.JANUARY -> "STY"
    Month.FEBRUARY -> "LUT"
    Month.MARCH -> "MAR"
    Month.APRIL -> "KWI"
    Month.MAY -> "MAJ"
    Month.JUNE -> "CZE"
    Month.JULY -> "LIP"
    Month.AUGUST -> "SIE"
    Month.SEPTEMBER -> "WRZ"
    Month.OCTOBER -> "PAŹ"
    Month.NOVEMBER -> "LIS"
    Month.DECEMBER -> "GRU"
}

private fun formatUpperWeekRange(monday: LocalDate): String {
    val sunday = monday.plus(6, DateTimeUnit.DAY)
    return if (monday.month == sunday.month) {
        "${monday.dayOfMonth}–${sunday.dayOfMonth} ${wideShortMonthUpper(sunday.month)}"
    } else {
        "${monday.dayOfMonth} ${wideShortMonthUpper(monday.month)} – ${sunday.dayOfMonth} ${wideShortMonthUpper(sunday.month)}"
    }
}

private fun wideZajeciaLabel(n: Int): String = when {
    n == 0 -> "brak zajęć"
    n == 1 -> "1 zajęcie"
    n % 10 in 2..4 && n % 100 !in 12..14 -> "$n zajęcia"
    else -> "$n zajęć"
}

@Composable
internal fun WideScheduleHeader(
    plans: List<Plan>,
    activePlan: Plan?,
    scheduleMode: ScheduleViewMode,
    shownDate: LocalDate,
    shownMonday: LocalDate,
    todayDate: LocalDate,
    lessonCount: Int,
    showTodayButton: Boolean,
    isSyncing: Boolean,
    datesWithEvents: Set<LocalDate>,
    onSelectPlan: (String) -> Unit,
    onOpenAddPlan: () -> Unit,
    onOpenManagePlans: () -> Unit,
    onPrevPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onJumpToday: () -> Unit,
    onSelectMode: (ScheduleViewMode) -> Unit,
    onPickDate: (LocalDate) -> Unit,
    onRefresh: () -> Unit,
) {
    val colors = LocalPolslColors.current
    var planMenuExpanded by remember { mutableStateOf(false) }
    var calendarExpanded by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (planMenuExpanded) 180f else 0f,
        animationSpec = tween(180),
        label = "widePlanChevron",
    )

    val isoWeek = isoWeekNumber(shownDate)
    val baseEyebrow = if (scheduleMode == ScheduleViewMode.WEEK) {
        "TYDZIEŃ $isoWeek · ${formatUpperWeekRange(shownMonday)}"
    } else {
        "TYDZIEŃ $isoWeek · ${DateTimeFormatters.formatHeaderDate(shownDate)}"
    }
    val otherPlan = activePlan?.takeIf { it.kind != PlanKind.ME }
    val eyebrow = if (otherPlan != null) {
        "$baseEyebrow · PLAN: ${otherPlan.name.uppercase()}"
    } else {
        baseEyebrow
    }

    val summaryText = if (scheduleMode == ScheduleViewMode.WEEK) {
        "${wideZajeciaLabel(lessonCount)} w tym tygodniu"
    } else {
        "${DateTimeFormatters.formatFullDate(shownDate)} · ${wideZajeciaLabel(lessonCount)}"
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = colors.accent,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.3.sp,
                    fontSize = 11.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Plan zajęć",
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = colors.textPrimary,
                    fontSize = 30.sp,
                    lineHeight = 35.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.6).sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
            val planPillPadH = 10.dp
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 3.dp),
            ) {
                // Keep the plan name aligned with "Plan zajęć" while letting the hover pill extend left.
                Box(
                    modifier = Modifier.layout { measurable, constraints ->
                        val padPx = planPillPadH.roundToPx()
                        val loose = if (constraints.hasBoundedWidth) {
                            constraints.copy(maxWidth = (constraints.maxWidth + padPx).coerceAtLeast(0))
                        } else {
                            constraints
                        }
                        val placeable = measurable.measure(loose)
                        layout((placeable.width - padPx).coerceAtLeast(0), placeable.height) {
                            placeable.placeRelative(-padPx, 0)
                        }
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .interactiveClick { planMenuExpanded = true }
                            .padding(horizontal = planPillPadH, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = activePlan?.name ?: "Mój plan",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = colors.textSecondary,
                                fontSize = 13.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Medium,
                                lineHeightStyle = LineHeightStyle(
                                    alignment = LineHeightStyle.Alignment.Center,
                                    trim = LineHeightStyle.Trim.Both,
                                ),
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(
                            imageVector = Icons.Outlined.ExpandMore,
                            contentDescription = "Zmień plan",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(15.dp).graphicsLayer { rotationZ = chevronRotation },
                        )
                    }
                    PlanPickerPopup(
                        expanded = planMenuExpanded,
                        plans = plans,
                        activePlanId = activePlan?.id,
                        onSelect = onSelectPlan,
                        onAddPlan = onOpenAddPlan,
                        onManagePlans = onOpenManagePlans,
                        onDismiss = { planMenuExpanded = false },
                    )
                }
                Text(
                    text = " · $summaryText",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = colors.textTertiary,
                        fontSize = 13.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                WideIconButton(
                    icon = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                    contentDescription = "Poprzedni okres",
                    onClick = onPrevPeriod,
                )
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .interactiveClick(onClick = onJumpToday)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Dziś",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = if (showTodayButton) colors.accent else colors.textPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                    )
                }
                WideIconButton(
                    icon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = "Następny okres",
                    onClick = onNextPeriod,
                )
                Box {
                    WideIconButton(
                        icon = Icons.Outlined.CalendarMonth,
                        contentDescription = "Wybierz termin",
                        onClick = { calendarExpanded = true },
                    )
                    WeekPickerPopup(
                        expanded = calendarExpanded,
                        selectedDate = shownDate,
                        todayDate = todayDate,
                        pickWholeWeek = scheduleMode == ScheduleViewMode.WEEK,
                        datesWithEvents = datesWithEvents,
                        onPick = onPickDate,
                        onDismiss = { calendarExpanded = false },
                    )
                }
            }

            SubtleSegmentSwitch(
                options = listOf(
                    ScheduleViewMode.DAY to "Dzień",
                    ScheduleViewMode.WEEK to "Tydzień",
                ),
                selected = scheduleMode,
                onSelect = onSelectMode,
            )

            WideIconButton(
                icon = Icons.Outlined.Refresh,
                contentDescription = "Odśwież plan",
                onClick = onRefresh,
                isLoading = isSyncing,
            )
        }
    }
}

@Composable
private fun WideIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    isLoading: Boolean = false,
) {
    val colors = LocalPolslColors.current
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .interactiveClick(enabled = !isLoading, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(15.dp),
                color = colors.accent,
                strokeWidth = 2.dp,
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = colors.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
internal fun WideNowNextLine(
    lesson: Lesson,
    nowMs: Long,
    onClick: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val isLive = lesson.startEpochMs <= nowMs && lesson.endEpochMs > nowMs
    val totalMs = (lesson.endEpochMs - lesson.startEpochMs).coerceAtLeast(1L)
    val elapsedMs = (nowMs - lesson.startEpochMs).coerceIn(0L, totalMs)
    val progress = if (isLive) (elapsedMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) else 0f
    val diffMinutes = (((if (isLive) lesson.endEpochMs else lesson.startEpochMs) - nowMs) / 60_000L).coerceAtLeast(1L)
    val roomPart = lesson.room?.takeIf { it.isNotBlank() }?.let { " · Sala $it" }.orEmpty()
    val tag = typeTagLabel(lesson.classType)

    val lineText = buildAnnotatedString {
        if (isLive) {
            append("Teraz: ")
            withStyle(SpanStyle(color = colors.textPrimary, fontWeight = FontWeight.Bold)) {
                append(lesson.courseName)
            }
            append(" · $tag$roomPart · jeszcze $diffMinutes min")
        } else {
            append("Następne ")
            withStyle(SpanStyle(color = colors.textPrimary, fontWeight = FontWeight.Bold)) {
                append(countdownLabel(diffMinutes))
            }
            append(": ${lesson.courseName} · $tag$roomPart")
        }
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .interactiveClick(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (isLive) colors.accentEmerald else colors.accent),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = lineText,
            style = MaterialTheme.typography.bodySmall.copy(
                color = colors.textSecondary,
                fontSize = 12.5.sp,
                fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (isLive) {
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(colors.accentEmerald.copy(alpha = 0.2f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .background(colors.accentEmerald),
                )
            }
        }
    }
}

@Composable
internal fun WideWeekTimetable(
    weekDates: List<LocalDate>,
    todayDate: LocalDate,
    selectedDate: LocalDate,
    inspectedLessonId: String?,
    lessonsByDay: Map<LocalDate, List<Lesson>>,
    assignmentsByDay: Map<LocalDate, List<MoodleAssignment>>,
    lessonIdsWithNotes: Set<String>,
    courseIdsWithNotes: Set<String>,
    courseNamesWithNotes: Set<String>,
    nowMs: Long,
    onSelectDay: (LocalDate) -> Unit,
    onLessonClick: (Lesson) -> Unit,
    onAssignmentClick: (MoodleAssignment) -> Unit,
    onAddNote: (Lesson) -> Unit = {},
    onOpenCourse: ((Lesson) -> Unit)? = null,
) {
    val colors = LocalPolslColors.current
    val density = LocalDensity.current

    val allWeekLessons = remember(weekDates, lessonsByDay) {
        weekDates.flatMap { lessonsByDay[it].orEmpty() }
    }
    val hasAnyDeadlines = remember(weekDates, assignmentsByDay) {
        weekDates.any { assignmentsByDay[it]?.isNotEmpty() == true }
    }

    val (startHour, endHour) = remember(allWeekLessons) { computePhoneWeekHourRange(allWeekLessons) }

    val totalHours = (endHour - startHour).coerceAtLeast(1)
    val gridStartMinutes = startHour * 60
    val gridEndMinutes = endHour * 60

    val scrollVertical = rememberScrollState()
    val scrollHorizontal = rememberScrollState()

    val earliestLessonHour = remember(allWeekLessons) {
        allWeekLessons.minOfOrNull { minuteOfDay(it.startEpochMs) / 60 }
    }
    val placedByDay = remember(weekDates, lessonsByDay) {
        weekDates.associateWith { date -> layoutDayLessons(lessonsByDay[date].orEmpty()) }
    }
    val dayLoads = remember(weekDates, lessonsByDay) {
        weekDates.associateWith { date ->
            val hours = lessonsByDay[date].orEmpty().sumOf { it.endEpochMs - it.startEpochMs } / 3_600_000f
            (hours / 8f).coerceIn(0f, 1f)
        }
    }

    val nowDt = DateTimeFormatters.toLocalDateTime(nowMs)
    val nowMinutes = nowDt.hour * 60 + nowDt.minute
    val isTodayVisibleInWeek = todayDate in weekDates
    val isNowInGrid = isTodayVisibleInWeek && nowMinutes in gridStartMinutes..gridEndMinutes
    val nowTimeLabel = DateTimeFormatters.formatTime(nowMs)

    Column(modifier = Modifier.fillMaxSize()) {
        HairlineDivider()

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val availableWidth = maxWidth - WIDE_HOUR_RULER_WIDTH
            val columnWidth: Dp = (availableWidth / weekDates.size).coerceAtLeast(94.dp)
            val gridColumnsTotalWidth = columnWidth * weekDates.size
            val needHorizontalScroll = gridColumnsTotalWidth > availableWidth + 1.dp

            Column(modifier = Modifier.fillMaxSize()) {
                // Sticky flat column header: weekday, circle date, day load bar
                Row(
                    modifier = Modifier.fillMaxWidth().height(62.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(modifier = Modifier.width(WIDE_HOUR_RULER_WIDTH))
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(if (needHorizontalScroll) Modifier.horizontalScroll(scrollHorizontal) else Modifier),
                    ) {
                        weekDates.forEach { date ->
                            val isToday = date == todayDate
                            val isSelected = date == selectedDate
                            val load = dayLoads[date] ?: 0f
                            val hasAssignments = assignmentsByDay[date]?.isNotEmpty() == true
                            Column(
                                modifier = Modifier
                                    .width(columnWidth)
                                    .fillMaxHeight()
                                    .interactiveClick { onSelectDay(date) }
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = DateTimeFormatters.shortWeekdayTitle(date.dayOfWeek),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (isToday) colors.accent else colors.textTertiary,
                                        fontSize = 11.sp,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    maxLines = 1,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isToday -> colors.accent
                                                isSelected -> colors.glassSubtleTint
                                                else -> Color.Transparent
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = if (isToday) colors.onAccent else colors.textPrimary,
                                            fontSize = 13.5.sp,
                                            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        maxLines = 1,
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .width(20.dp)
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(colors.textTertiary.copy(alpha = 0.16f)),
                                ) {
                                    if (load > 0f || hasAssignments) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(if (load > 0f) (0.25f + 0.75f * load).coerceAtMost(1f) else 0.25f)
                                                .fillMaxHeight()
                                                .background(
                                                    if (isToday) colors.accent else colors.textTertiary.copy(alpha = 0.55f),
                                                ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HairlineDivider()

                // Flat Moodle deadlines strip
                if (hasAnyDeadlines) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.moodleTint.copy(alpha = if (colors.isLight) 0.06f else 0.10f)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(WIDE_HOUR_RULER_WIDTH)
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Moodle",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = colors.accentCoral,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                ),
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .then(if (needHorizontalScroll) Modifier.horizontalScroll(scrollHorizontal) else Modifier),
                        ) {
                            weekDates.forEach { date ->
                                val dayAssigns = assignmentsByDay[date].orEmpty().sortedBy { it.dueEpochMs }
                                Box(modifier = Modifier.width(columnWidth)) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .width(0.75.dp)
                                            .matchParentSize()
                                            .background(colors.divider),
                                    )
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        dayAssigns.forEach { assignment ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(colors.accentCoral.copy(alpha = if (colors.isLight) 0.14f else 0.22f))
                                                    .interactiveClick { onAssignmentClick(assignment) },
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(2.5.dp)
                                                        .height(20.dp)
                                                        .background(colors.accentCoral),
                                                )
                                                Text(
                                                    text = "${DateTimeFormatters.formatTime(assignment.dueEpochMs)} ${assignment.name}",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = colors.textPrimary,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 10.5.sp,
                                                    ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    HairlineDivider()
                }

                // The whole week fits the window; only a very low window scrolls.
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val sizing = computePhoneWeekHourHeight(maxHeight, totalHours, WIDE_WEEK_MIN_HOUR_HEIGHT)
                    val hourHeight = sizing.hourHeight
                    val totalGridHeight = hourHeight * totalHours
                    val nowY = hourHeight * ((nowMinutes - gridStartMinutes) / 60f)

                    LaunchedEffect(startHour, earliestLessonHour, sizing.needsVerticalScroll) {
                        if (!sizing.needsVerticalScroll) return@LaunchedEffect
                        val targetHour = ((earliestLessonHour ?: 8) - 0.25f).coerceAtLeast(startHour.toFloat())
                        val offsetPx = with(density) { (hourHeight * (targetHour - startHour)).toPx().roundToInt() }
                        withFrameNanos { }
                        scrollVertical.scrollTo(offsetPx.coerceAtLeast(0))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollVertical, enabled = sizing.needsVerticalScroll),
                    ) {
                        // Left Hour Ruler
                        Box(
                            modifier = Modifier
                                .width(WIDE_HOUR_RULER_WIDTH)
                                .height(totalGridHeight),
                        ) {
                            for (h in startHour until endHour) {
                                val i = h - startHour
                                val labelY = if (i == 0) 2.dp else hourHeight * i - 7.dp
                                val overlapsNow = isNowInGrid && kotlin.math.abs((nowY - labelY).value) < 13f
                                if (!overlapsNow) {
                                    Text(
                                        text = "${h.toString().padStart(2, '0')}:00",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = colors.textTertiary,
                                            fontSize = 10.sp,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        textAlign = TextAlign.End,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .offset(y = labelY)
                                            .padding(end = 8.dp),
                                    )
                                }
                            }

                            if (isNowInGrid) {
                                val pillY = (nowY - 9.dp).coerceIn(0.dp, (totalGridHeight - 18.dp).coerceAtLeast(0.dp))
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(y = pillY)
                                        .padding(end = 5.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(colors.accentRose)
                                        .padding(horizontal = 5.dp, vertical = 1.5.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = nowTimeLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }

                        // Day Columns
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(totalGridHeight)
                                .then(if (needHorizontalScroll) Modifier.horizontalScroll(scrollHorizontal) else Modifier),
                        ) {
                            weekDates.forEach { date ->
                                val isToday = date == todayDate
                                val placed = placedByDay[date].orEmpty()

                                Box(
                                    modifier = Modifier
                                        .width(columnWidth)
                                        .height(totalGridHeight)
                                        .then(
                                            if (isToday) {
                                                Modifier.background(colors.accent.copy(alpha = if (colors.isLight) 0.035f else 0.045f))
                                            } else {
                                                Modifier
                                            },
                                        ),
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val w = size.width
                                        val hourPx = hourHeight.toPx()
                                        val hairlinePx = 1f
                                        // Vertical column hairline (starts at col 0 to separate ruler cleanly)
                                        drawLine(
                                            color = colors.divider,
                                            start = Offset(0f, 0f),
                                            end = Offset(0f, size.height),
                                            strokeWidth = hairlinePx,
                                        )
                                        for (i in 1 until totalHours) {
                                            val yHour = i * hourPx
                                            drawLine(
                                                color = colors.gridLine,
                                                start = Offset(0f, yHour),
                                                end = Offset(w, yHour),
                                                strokeWidth = hairlinePx,
                                            )
                                        }
                                    }

                                    placed.forEach { item ->
                                        val clippedStart = item.startMinutes.coerceIn(gridStartMinutes, gridEndMinutes)
                                        val clippedEnd = item.endMinutes.coerceIn(clippedStart + 20, gridEndMinutes)
                                        val topDp = hourHeight * ((clippedStart - gridStartMinutes) / 60f)
                                        val blockHeight = (hourHeight * ((clippedEnd - clippedStart) / 60f)).coerceAtLeast(30.dp)
                                        val xFraction = item.colIndex.toFloat() / item.totalCols.toFloat()
                                        val wFraction = 1f / item.totalCols.toFloat()
                                        val leftOffset = columnWidth * xFraction + 3.dp
                                        val blockWidth = (columnWidth * wFraction - 6.dp).coerceAtLeast(44.dp)
                                        val isLive = item.lesson.startEpochMs <= nowMs && item.lesson.endEpochMs > nowMs
                                        val liveProgress = if (isLive) {
                                            ((nowMs - item.lesson.startEpochMs).toFloat() /
                                                (item.lesson.endEpochMs - item.lesson.startEpochMs).coerceAtLeast(1L))
                                                .coerceIn(0f, 1f)
                                        } else {
                                            null
                                        }
                                        val remainingMinutes = if (isLive) {
                                            ((item.lesson.endEpochMs - nowMs) / 60_000L).coerceAtLeast(1L)
                                        } else {
                                            null
                                        }

                                        WideTimetableLessonBlock(
                                            lesson = item.lesson,
                                            blockWidth = blockWidth,
                                            blockHeight = blockHeight - 3.dp,
                                            isSelected = item.lesson.id == inspectedLessonId,
                                            isPast = item.lesson.endEpochMs <= nowMs,
                                            isLive = isLive,
                                            hasNote = lessonHasNote(
                                                lesson = item.lesson,
                                                lessonIdsWithNotes = lessonIdsWithNotes,
                                                courseIdsWithNotes = courseIdsWithNotes,
                                                courseNamesWithNotes = courseNamesWithNotes,
                                            ),
                                            liveProgress = liveProgress,
                                            remainingMinutes = remainingMinutes,
                                            onClick = { onLessonClick(item.lesson) },
                                            onAddNote = onAddNote,
                                            onOpenCourse = onOpenCourse,
                                            modifier = Modifier
                                                .offset(x = leftOffset, y = topDp + 1.dp)
                                                .width(blockWidth)
                                                .height((blockHeight - 3.dp).coerceAtLeast(28.dp)),
                                        )
                                    }

                                    if (isNowInGrid && isToday) {
                                        Box(
                                            modifier = Modifier
                                                .offset(y = nowY - 5.dp)
                                                .fillMaxWidth()
                                                .height(10.dp),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(1.5.dp)
                                                    .background(colors.accentRose),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .offset(x = (-4.5).dp)
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.accentRose),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WideTimetableLessonBlock(
    lesson: Lesson,
    blockWidth: Dp,
    blockHeight: Dp,
    isSelected: Boolean,
    isPast: Boolean,
    isLive: Boolean,
    hasNote: Boolean,
    liveProgress: Float?,
    remainingMinutes: Long?,
    onClick: () -> Unit,
    onAddNote: (Lesson) -> Unit,
    onOpenCourse: ((Lesson) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val actions = remember(lesson.id, onOpenCourse != null) {
        lessonLongPressActions(lesson, onAddNote, onOpenCourse) { clipboard.setText(AnnotatedString(it)) }
    }
    val shape = RoundedCornerShape(8.dp)
    val hoverSource = remember { MutableInteractionSource() }
    val hovered by hoverSource.collectIsHoveredAsState()
    var tooltipSuppressed by remember { mutableStateOf(false) }

    LaunchedEffect(hovered) {
        if (!hovered) tooltipSuppressed = false
    }

    LongPressMenuBox(
        actions = actions,
        onClick = {
            tooltipSuppressed = true
            onClick()
        },
        shape = shape,
        modifier = modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .hoverable(hoverSource)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        if (ev.type == PointerEventType.Press) {
                            tooltipSuppressed = true
                        }
                    }
                }
            },
    ) {
        WideTimetableLessonBlockBody(
            lesson = lesson,
            blockWidth = blockWidth,
            blockHeight = blockHeight,
            hovered = hovered,
            isSelected = isSelected,
            isPast = isPast,
            isLive = isLive,
            hasNote = hasNote,
            liveProgress = liveProgress,
            remainingMinutes = remainingMinutes,
            modifier = Modifier.fillMaxSize(),
        )
        LessonHoverTooltip(
            lesson = lesson,
            hovered = hovered && !tooltipSuppressed,
        )
    }
}

@Composable
private fun WideTimetableLessonBlockBody(
    lesson: Lesson,
    blockWidth: Dp,
    blockHeight: Dp,
    hovered: Boolean,
    isSelected: Boolean,
    isPast: Boolean,
    isLive: Boolean,
    hasNote: Boolean,
    liveProgress: Float?,
    remainingMinutes: Long?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    val style = lessonStyleFor(lesson.classType, colors.isLight)
    val shape = RoundedCornerShape(8.dp)

    val blockFill = when {
        isSelected -> style.color.copy(alpha = if (colors.isLight) 0.22f else 0.28f)
        hovered -> style.color.copy(alpha = if (colors.isLight) 0.18f else 0.25f)
        else -> style.color.copy(alpha = if (colors.isLight) 0.11f else 0.14f)
    }
    val borderMod = when {
        isSelected -> Modifier.border(1.5.dp, style.color, shape)
        hovered -> Modifier.border(1.dp, style.color.copy(alpha = 0.55f), shape)
        isLive -> Modifier.border(1.dp, colors.accentEmerald.copy(alpha = 0.7f), shape)
        else -> Modifier
    }
    val blockAlpha = when {
        isSelected -> 1f
        isPast && hovered -> 0.78f
        isPast -> 0.50f
        else -> 1f
    }

    Box(
        modifier = modifier
            .graphicsLayer { alpha = blockAlpha }
            .clip(shape)
            .background(blockFill)
            .then(borderMod),
    ) {
        if (liveProgress != null) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val progressY = (size.height * liveProgress).coerceIn(0f, size.height)
                if (progressY > 0f) {
                    drawRect(
                        color = colors.accentEmerald.copy(alpha = if (colors.isLight) 0.12f else 0.16f),
                        topLeft = Offset.Zero,
                        size = Size(size.width, progressY),
                    )
                }
                drawLine(
                    color = colors.accentEmerald.copy(alpha = 0.85f),
                    start = Offset(0f, progressY),
                    end = Offset(size.width, progressY),
                    strokeWidth = 1.5.dp.toPx(),
                )
            }
        }

        Row(modifier = Modifier.fillMaxSize()) {
            // Left 3.dp color bar
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(style.color),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val timeMinWidth = if (hasNote) 144.dp else 130.dp
                        LessonTypeTag(lesson.classType, compact = blockWidth < 120.dp)
                        if (blockWidth >= timeMinWidth) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = DateTimeFormatters.formatTimeRange(lesson.startEpochMs, lesson.endEpochMs),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = colors.textSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                ),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        if (hasNote) {
                            Spacer(modifier = Modifier.weight(1f))
                            Icon(
                                imageVector = Icons.Outlined.StickyNote2,
                                contentDescription = "Zajęcia mają notatkę",
                                tint = colors.accent,
                                modifier = Modifier.size(11.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = lesson.courseName,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = colors.textPrimary,
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = if (blockHeight >= 86.dp) 3 else if (blockHeight >= 66.dp) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (blockHeight >= 52.dp && blockWidth >= 84.dp) {
                    val roomText = lesson.room?.takeIf { it.isNotBlank() }?.let { "Sala $it" }
                    val groupText = lesson.groupNo?.takeIf { blockHeight >= 76.dp && blockWidth >= 115.dp }?.let { "Gr. $it" }
                    val bottomLine = listOfNotNull(roomText, groupText).joinToString(" · ")
                    if (bottomLine.isNotEmpty() || remainingMinutes != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (bottomLine.isNotEmpty()) {
                                Text(
                                    text = bottomLine,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = colors.textSecondary,
                                        fontSize = 10.sp,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                            if (remainingMinutes != null) {
                                if (bottomLine.isNotEmpty()) Spacer(modifier = Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(colors.accentEmerald.copy(alpha = if (colors.isLight) 0.15f else 0.24f))
                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                ) {
                                    Text(
                                        text = "• ${remainingMinutes}m",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = colors.accentEmerald,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LessonHoverTooltip(
    lesson: Lesson,
    hovered: Boolean,
    delayMs: Long = 260L,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(hovered) {
        if (hovered) {
            delay(delayMs)
            visible = true
        } else {
            visible = false
        }
    }
    if (!visible) return

    val colors = LocalPolslColors.current
    val density = LocalDensity.current
    val positionProvider = remember(density) {
        with(density) {
            TooltipPopupPositionProvider(
                gapPx = 8.dp.roundToPx(),
                marginPx = 12.dp.roundToPx(),
            )
        }
    }
    val typeName = lesson.classType?.takeIf { it.isNotBlank() } ?: typeTagLabel(lesson.classType)
    val timeRange = DateTimeFormatters.formatTimeRange(lesson.startEpochMs, lesson.endEpochMs)
    val groupPart = lesson.groupNo?.let { " · Gr. $it" }.orEmpty()
    val metaLine = "$typeName · $timeRange$groupPart"
    val roomPart = lesson.room?.takeIf { it.isNotBlank() }?.let { "Sala $it" }
    val teacherPart = shortTeachers(lesson.lecturers) ?: lesson.lecturers?.takeIf { it.isNotBlank() }
    val detailLine = listOfNotNull(roomPart, teacherPart).joinToString(" · ")
    val shape = RoundedCornerShape(10.dp)
    val blurActive = rememberOverlayBlur()

    Popup(
        popupPositionProvider = positionProvider,
        properties = PopupProperties(focusable = false),
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 236.dp)
                .then(
                    if (blurActive) {
                        Modifier
                    } else {
                        Modifier.shadow(10.dp, shape, clip = false)
                    },
                )
                .overlayCard(shape)
                .border(1.dp, if (blurActive) colors.strongBevelBrush else SolidColor(colors.divider), shape)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = lesson.courseName,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = metaLine,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontFeatureSettings = "tnum",
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (detailLine.isNotEmpty()) {
                Text(
                    text = detailLine,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colors.textTertiary,
                        fontSize = 11.sp,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private class TooltipPopupPositionProvider(
    private val gapPx: Int,
    private val marginPx: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val rightX = anchorBounds.right + gapPx
        val leftX = anchorBounds.left - popupContentSize.width - gapPx
        val x = when {
            rightX + popupContentSize.width + marginPx <= windowSize.width -> rightX
            leftX >= marginPx -> leftX
            else -> (anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2)
                .coerceIn(marginPx, (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx))
        }
        val preferredY = anchorBounds.top + (anchorBounds.height / 5).coerceAtMost(20)
        val y = preferredY.coerceIn(
            marginPx,
            (windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(marginPx),
        )
        return IntOffset(x, y)
    }
}

@Composable
internal fun WideDayWeekStrip(
    selectedDate: LocalDate,
    todayDate: LocalDate,
    lessonsByDay: Map<LocalDate, List<Lesson>>,
    assignmentsByDay: Map<LocalDate, List<MoodleAssignment>>,
    onSelectDate: (LocalDate) -> Unit,
) {
    val colors = LocalPolslColors.current
    val shownMonday = DateTimeFormatters.weekMonday(selectedDate)

    Column(modifier = Modifier.fillMaxWidth()) {
        HairlineDivider()
        AnimatedContent(
            targetState = shownMonday,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { dir * it / 4 } + fadeIn(tween(200)))
                    .togetherWith(
                        slideOutHorizontally(tween(200)) { -dir * it / 4 } + fadeOut(tween(140)),
                    )
            },
            label = "wideStripWeek",
            modifier = Modifier.fillMaxWidth().clipToBounds(),
        ) { mon ->
            val weekDates = remember(mon) { (0..6).map { mon.plus(it, DateTimeUnit.DAY) } }
            val loads = remember(mon, lessonsByDay) {
                weekDates.map { d ->
                    val hours = lessonsByDay[d].orEmpty().sumOf { it.endEpochMs - it.startEpochMs } / 3_600_000f
                    (hours / 8f).coerceIn(0f, 1f)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                weekDates.forEachIndexed { i, date ->
                    val isSelected = date == selectedDate
                    val isToday = date == todayDate
                    val load = loads[i]
                    val hasAssignments = assignmentsByDay[date]?.isNotEmpty() == true
                    val dayFg by animateColorAsState(
                        when {
                            isSelected -> colors.onAccent
                            isToday -> colors.accent
                            else -> colors.textPrimary
                        },
                        tween(140),
                        label = "wideStripDayFg",
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .interactiveClick { onSelectDate(date) }
                            .padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = DateTimeFormatters.shortWeekdayTitle(date.dayOfWeek),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (isSelected || isToday) colors.accent else colors.textTertiary,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                            ),
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isSelected -> colors.accent
                                        isToday -> colors.accent.copy(alpha = if (colors.isLight) 0.12f else 0.18f)
                                        else -> Color.Transparent
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = date.dayOfMonth.toString(),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = dayFg,
                                    fontSize = 13.5.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                    lineHeightStyle = LineHeightStyle(
                                        alignment = LineHeightStyle.Alignment.Center,
                                        trim = LineHeightStyle.Trim.Both,
                                    ),
                                ),
                                modifier = Modifier.offset(y = (-1).dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .width(20.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(colors.textTertiary.copy(alpha = 0.16f)),
                        ) {
                            if (load > 0f || hasAssignments) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(if (load > 0f) (0.25f + 0.75f * load).coerceAtMost(1f) else 0.25f)
                                        .fillMaxHeight()
                                        .background(
                                            if (isSelected || isToday) colors.accent else colors.textTertiary.copy(alpha = 0.55f),
                                        ),
                                )
                            }
                        }
                    }
                }
            }
        }
        HairlineDivider()
    }
}

@Composable
internal fun WideDayDiaryView(
    selectedDate: LocalDate,
    todayDate: LocalDate,
    inspectedLessonId: String?,
    lessonIdsWithNotes: Set<String>,
    courseIdsWithNotes: Set<String>,
    courseNamesWithNotes: Set<String>,
    dayLessons: List<Lesson>,
    dayAssignments: List<MoodleAssignment>,
    nowMs: Long,
    onLessonClick: (Lesson) -> Unit,
    onAssignmentClick: (MoodleAssignment) -> Unit,
    onAddNote: (Lesson) -> Unit = {},
    onOpenCourse: ((Lesson) -> Unit)? = null,
) {
    if (dayLessons.isEmpty() && dayAssignments.isEmpty()) {
        EmptyDayWideCard(
            scene = rememberEmptyDayScene(selectedDate),
            title = "Brak zajęć",
            dateLine = DateTimeFormatters.formatEmptyDayDateLine(selectedDate, todayDate),
        )
        return
    }

    val isTodaySelected = selectedDate == todayDate
    val showNowBeforeFirst = isTodaySelected && dayLessons.isNotEmpty() && nowMs < dayLessons.first().startEpochMs
    val nowBetweenIndex = if (isTodaySelected && dayLessons.size >= 2) {
        (1 until dayLessons.size).firstOrNull { idx ->
            dayLessons[idx - 1].endEpochMs <= nowMs && nowMs < dayLessons[idx].startEpochMs
        }
    } else {
        null
    }
    val showNowAfterLast = isTodaySelected &&
        dayLessons.isNotEmpty() &&
        !showNowBeforeFirst &&
        nowBetweenIndex == null &&
        dayLessons.none { it.startEpochMs <= nowMs && nowMs < it.endEpochMs } &&
        nowMs >= dayLessons.last().endEpochMs

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (dayAssignments.isNotEmpty()) {
            item(key = "wide_day_moodle_banner") {
                DayMoodleBanner(
                    assignments = dayAssignments,
                    nowMs = nowMs,
                    onAssignmentClick = onAssignmentClick,
                )
            }
        }

        if (showNowBeforeFirst) {
            item(key = "wide_day_now_divider") {
                WideNowTimeDivider(nowMs = nowMs)
            }
        }

        itemsIndexed(dayLessons, key = { _, l -> l.id }) { index, lesson ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (index > 0) {
                    val prev = dayLessons[index - 1]
                    val gapMins = ((lesson.startEpochMs - prev.endEpochMs) / 60_000L).toInt()
                    if (gapMins >= 15) {
                        WideBreakGapDivider(gapMinutes = gapMins)
                    }
                }
                if (index == nowBetweenIndex) {
                    WideNowTimeDivider(nowMs = nowMs)
                }
                WideDiaryLessonRow(
                    lesson = lesson,
                    isSelected = lesson.id == inspectedLessonId,
                    hasNote = lessonHasNote(
                        lesson = lesson,
                        lessonIdsWithNotes = lessonIdsWithNotes,
                        courseIdsWithNotes = courseIdsWithNotes,
                        courseNamesWithNotes = courseNamesWithNotes,
                    ),
                    nowMs = nowMs,
                    onClick = { onLessonClick(lesson) },
                    onAddNote = onAddNote,
                    onOpenCourse = onOpenCourse,
                )
            }
        }

        if (showNowAfterLast) {
            item(key = "wide_day_now_divider") {
                WideNowTimeDivider(nowMs = nowMs)
            }
        }
    }
}

@Composable
private fun WideNowTimeDivider(nowMs: Long) {
    val colors = LocalPolslColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(colors.accentRose),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "Teraz · ${DateTimeFormatters.formatTime(nowMs)}",
            style = MaterialTheme.typography.labelMedium.copy(
                color = colors.accentRose,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f).height(1.5.dp).background(colors.accentRose.copy(alpha = 0.65f)))
    }
}

@Composable
private fun WideBreakGapDivider(gapMinutes: Int) {
    val colors = LocalPolslColors.current
    val label = if (gapMinutes >= 45) {
        val h = gapMinutes / 60
        val m = gapMinutes % 60
        val dur = when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "$m min"
        }
        "Okienko $dur"
    } else {
        "Przerwa $gapMinutes min"
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f).height(0.75.dp).background(colors.divider))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = colors.textTertiary,
                fontWeight = FontWeight.Medium,
            ),
            modifier = Modifier.padding(horizontal = 10.dp),
        )
        Box(modifier = Modifier.weight(1f).height(0.75.dp).background(colors.divider))
    }
}

@Composable
private fun WideDiaryLessonRow(
    lesson: Lesson,
    isSelected: Boolean,
    hasNote: Boolean,
    nowMs: Long,
    onClick: () -> Unit,
    onAddNote: (Lesson) -> Unit,
    onOpenCourse: ((Lesson) -> Unit)?,
) {
    val colors = LocalPolslColors.current
    val style = lessonStyleFor(lesson.classType, colors.isLight)
    val isLive = lesson.startEpochMs <= nowMs && lesson.endEpochMs > nowMs
    val isPast = lesson.endEpochMs <= nowMs
    val durationLabel = DateTimeFormatters.formatDuration(lesson.startEpochMs, lesson.endEpochMs)
    val clipboard = LocalClipboardManager.current
    val actions = remember(lesson.id, onOpenCourse != null) {
        lessonLongPressActions(lesson, onAddNote, onOpenCourse) { clipboard.setText(AnnotatedString(it)) }
    }
    val shape = RoundedCornerShape(10.dp)
    val hoverSource = remember { MutableInteractionSource() }
    val hovered by hoverSource.collectIsHoveredAsState()
    var tooltipSuppressed by remember { mutableStateOf(false) }

    LaunchedEffect(hovered) {
        if (!hovered) tooltipSuppressed = false
    }

    val blockFill = when {
        isSelected -> style.color.copy(alpha = if (colors.isLight) 0.18f else 0.24f)
        hovered -> style.color.copy(alpha = if (colors.isLight) 0.14f else 0.20f)
        else -> style.color.copy(alpha = if (colors.isLight) 0.08f else 0.12f)
    }
    val borderMod = when {
        isSelected -> Modifier.border(1.5.dp, style.color, shape)
        hovered -> Modifier.border(1.dp, style.color.copy(alpha = 0.55f), shape)
        isLive -> Modifier.border(1.dp, colors.accentEmerald.copy(alpha = 0.7f), shape)
        else -> Modifier
    }
    val rowAlpha = when {
        isSelected -> 1f
        isPast && hovered -> 0.78f
        isPast -> 0.52f
        else -> 1f
    }

    LongPressMenuBox(
        actions = actions,
        onClick = {
            tooltipSuppressed = true
            onClick()
        },
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .pointerHoverIcon(PointerIcon.Hand)
            .hoverable(hoverSource)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        if (ev.type == PointerEventType.Press) tooltipSuppressed = true
                    }
                }
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .graphicsLayer { alpha = rowAlpha }
                .clip(shape)
                .background(blockFill)
                .then(borderMod),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left 3.dp class color bar
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(style.color),
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.width(64.dp)) {
                    Text(
                        text = DateTimeFormatters.formatTime(lesson.startEpochMs),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    Text(
                        text = DateTimeFormatters.formatTime(lesson.endEpochMs),
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = colors.textTertiary,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    Text(
                        text = durationLabel,
                        style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LessonTypeTag(lesson.classType)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = lesson.courseName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (hasNote) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Outlined.StickyNote2,
                                contentDescription = "Zajęcia mają notatkę",
                                tint = colors.accent,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }

                    val loc = shortLocation(lesson.room, lesson.building)
                    val group = lesson.groupNo?.let { "Gr. $it" }
                    val teachers = shortTeachers(lesson.lecturers) ?: lesson.lecturers?.takeIf { it.isNotBlank() }
                    val meta = listOfNotNull(loc.takeIf { it.isNotEmpty() }, group, teachers).joinToString(" · ")
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = colors.textSecondary,
                                fontSize = 12.5.sp,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }

                    if (isLive) {
                        val total = (lesson.endEpochMs - lesson.startEpochMs).coerceAtLeast(1L)
                        val elapsed = (nowMs - lesson.startEpochMs).coerceIn(0L, total)
                        val remainingMins = ((lesson.endEpochMs - nowMs) / 60_000L).coerceAtLeast(1L)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentEmerald.copy(alpha = 0.2f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((elapsed.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                                        .fillMaxHeight()
                                        .background(colors.accentEmerald),
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Trwa · jeszcze $remainingMins min",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = colors.accentEmerald,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                        }
                    }
                }
            }
        }
        LessonHoverTooltip(
            lesson = lesson,
            hovered = hovered && !tooltipSuppressed,
        )
    }
}
