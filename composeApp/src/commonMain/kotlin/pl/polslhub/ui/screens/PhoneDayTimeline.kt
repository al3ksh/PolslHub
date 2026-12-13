package pl.polslhub.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.LocalDate
import pl.polslhub.model.Lesson
import pl.polslhub.model.MoodleAssignment
import pl.polslhub.ui.components.GlassEmptyState
import pl.polslhub.ui.components.LessonTypeTag
import pl.polslhub.ui.components.LongPressAction
import pl.polslhub.ui.components.LongPressMenuBox
import pl.polslhub.ui.components.ProminentCard
import pl.polslhub.ui.components.rememberEmptyDayArt
import pl.polslhub.ui.components.roomForClipboard
import pl.polslhub.ui.components.shortLocation
import pl.polslhub.ui.components.shortTeachers
import pl.polslhub.ui.components.typeTagLabel
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters

private val TIME_COL = 44.dp
private val RAIL_COL = 16.dp

/** One line of the phone timeline. */
private sealed interface TimelineEntry {
    val key: String

    data class Past(val lesson: Lesson) : TimelineEntry { override val key = "p_${lesson.id}" }
    data class Gap(val minutes: Int, val after: String) : TimelineEntry { override val key = "g_$after" }
    data object Now : TimelineEntry { override val key = "now" }
    data class Next(val lesson: Lesson) : TimelineEntry { override val key = "n_${lesson.id}" }
    data class Plain(val lesson: Lesson) : TimelineEntry { override val key = "l_${lesson.id}" }
}

private fun buildTimeline(lessons: List<Lesson>, isToday: Boolean, nowMs: Long): List<TimelineEntry> {
    val out = ArrayList<TimelineEntry>(lessons.size * 2 + 1)
    // The first lesson that has not ended yet is the live / next one (today only).
    val focusId = if (isToday) lessons.firstOrNull { it.endEpochMs > nowMs }?.id else null
    var nowPlaced = !isToday || lessons.any { it.startEpochMs <= nowMs && it.endEpochMs > nowMs }
    lessons.forEachIndexed { i, lesson ->
        val prev = lessons.getOrNull(i - 1)
        if (prev != null) {
            val gap = ((lesson.startEpochMs - prev.endEpochMs) / 60_000L).toInt()
            if (gap > 0) out += TimelineEntry.Gap(gap, prev.id)
        }
        val live = lesson.startEpochMs <= nowMs && lesson.endEpochMs > nowMs
        if (!nowPlaced && !live && nowMs < lesson.startEpochMs) {
            out += TimelineEntry.Now
            nowPlaced = true
        }
        out += when {
            isToday && lesson.endEpochMs <= nowMs -> TimelineEntry.Past(lesson)
            lesson.id == focusId -> TimelineEntry.Next(lesson)
            else -> TimelineEntry.Plain(lesson)
        }
    }
    if (!nowPlaced && lessons.isNotEmpty() && lessons.none { it.startEpochMs <= nowMs && nowMs < it.endEpochMs }) {
        out += TimelineEntry.Now
    }
    return out
}

/** "za 1 h 03 min" / "za 25 min". */
internal fun countdownLabel(minutes: Long): String = when {
    minutes < 1 -> "za chwilę"
    minutes < 60 -> "za $minutes min"
    else -> "za ${minutes / 60} h ${(minutes % 60).toString().padStart(2, '0')} min"
}

@Composable
internal fun PhoneDayTimeline(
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
    onAddNote: (Lesson) -> Unit,
    onOpenCourse: ((Lesson) -> Unit)?,
    /** Receives the header collapse progress 0..1 derived from the list scroll (state write only, no recomposition). */
    onCollapse: ((Float) -> Unit)? = null,
    /** "Następne zajęcia: wtorek, 1 gru" shown under "Wolne" on an empty day. */
    nextLessonHint: String? = null,
    /** Only the page that is currently shown drives the header collapse. */
    active: Boolean = true,
    /** One-shot request to scroll the (today) timeline to the live / next lesson. */
    scrollToNow: Boolean = false,
    onScrollToNowConsumed: () -> Unit = {},
) {
    if (dayLessons.isEmpty() && dayAssignments.isEmpty()) {
        val latestEmpty by rememberUpdatedState(onCollapse)
        LaunchedEffect(active) { if (active) latestEmpty?.invoke(0f) }
        FreeDayState(hint = nextLessonHint, selectedDate = selectedDate)
        return
    }
    val isToday = selectedDate == todayDate
    val entries = remember(dayLessons, isToday, nowMs) { buildTimeline(dayLessons, isToday, nowMs) }
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    if (onCollapse != null) {
        val thresholdPx = with(LocalDensity.current) { 56.dp.toPx() }
        val latest by rememberUpdatedState(onCollapse)
        LaunchedEffect(listState, thresholdPx, active) {
            if (!active) return@LaunchedEffect
            snapshotFlow {
                if (listState.firstVisibleItemIndex > 0) 1f
                else (listState.firstVisibleItemScrollOffset / thresholdPx).coerceIn(0f, 1f)
            }.collect { latest(it) }
        }
    }

    val latestConsumed by rememberUpdatedState(onScrollToNowConsumed)
    LaunchedEffect(scrollToNow, active, isToday) {
        if (!scrollToNow || !active || !isToday) return@LaunchedEffect
        val bannerOffset = if (dayAssignments.isNotEmpty()) 1 else 0
        val idx = entries.indexOfFirst { it is TimelineEntry.Next }
            .takeIf { it >= 0 } ?: entries.indexOfFirst { it is TimelineEntry.Now }
        listState.animateScrollToItem(if (idx >= 0) (idx + bannerOffset).coerceAtLeast(0) else 0)
        latestConsumed()
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 12.dp),
    ) {
        if (dayAssignments.isNotEmpty()) {
            item(key = "moodle_banner") {
                Box(modifier = Modifier.padding(bottom = 10.dp)) {
                    DayMoodleBanner(assignments = dayAssignments, nowMs = nowMs, onAssignmentClick = onAssignmentClick)
                }
            }
        }
        items(entries, key = { it.key }) { entry ->
            when (entry) {
                is TimelineEntry.Gap -> GapRow(entry.minutes)
                TimelineEntry.Now -> NowRow(nowMs)
                is TimelineEntry.Past -> LessonLine(
                    lesson = entry.lesson,
                    kind = LineKind.PAST,
                    nowMs = nowMs,
                    hasNote = false,
                    clipboard = { clipboard.setText(AnnotatedString(it)) },
                    onClick = onLessonClick,
                    onAddNote = onAddNote,
                    onOpenCourse = onOpenCourse,
                )
                is TimelineEntry.Next -> LessonLine(
                    lesson = entry.lesson,
                    kind = LineKind.NEXT,
                    nowMs = nowMs,
                    hasNote = lessonHasNote(entry.lesson, lessonIdsWithNotes, courseIdsWithNotes, courseNamesWithNotes),
                    clipboard = { clipboard.setText(AnnotatedString(it)) },
                    onClick = onLessonClick,
                    onAddNote = onAddNote,
                    onOpenCourse = onOpenCourse,
                )
                is TimelineEntry.Plain -> LessonLine(
                    lesson = entry.lesson,
                    kind = LineKind.PLAIN,
                    nowMs = nowMs,
                    hasNote = lessonHasNote(entry.lesson, lessonIdsWithNotes, courseIdsWithNotes, courseNamesWithNotes),
                    clipboard = { clipboard.setText(AnnotatedString(it)) },
                    onClick = onLessonClick,
                    onAddNote = onAddNote,
                    onOpenCourse = onOpenCourse,
                )
            }
        }
    }
}

/** Long-press / right-click menu of a lesson, shared by the Day timeline and the Week grids. */
internal fun lessonLongPressActions(
    lesson: Lesson,
    onAddNote: (Lesson) -> Unit,
    onOpenCourse: ((Lesson) -> Unit)?,
    clipboard: (String) -> Unit,
): List<LongPressAction> {
    val copyable = roomForClipboard(lesson.room)
    return buildList {
        add(LongPressAction("Dodaj notatkę", Icons.Outlined.StickyNote2) { onAddNote(lesson) })
        if (onOpenCourse != null) {
            add(LongPressAction("Otwórz kurs Moodle", Icons.Outlined.School) { onOpenCourse(lesson) })
        }
        if (copyable != null) {
            add(LongPressAction("Kopiuj salę", Icons.Outlined.ContentCopy) { clipboard(copyable) })
        }
    }
}

/** Calm empty day: no card, a random student illustration, "Wolne", its caption and a hint about the next lesson day. */
@Composable
private fun FreeDayState(hint: String?, selectedDate: LocalDate) {
    val colors = LocalPolslColors.current
    val art = rememberEmptyDayArt(selectedDate)
    Column(
        modifier = Modifier.fillMaxSize().padding(bottom = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            imageVector = art.image,
            contentDescription = null,
            modifier = Modifier.width(220.dp).aspectRatio(1.6f),
        )
        Text(
            text = "Wolne",
            style = MaterialTheme.typography.headlineSmall.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.4).sp,
            ),
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(
            text = art.caption,
            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp, start = 24.dp, end = 24.dp),
        )
        if (hint != null) {
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall.copy(color = colors.textTertiary),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp, start = 24.dp, end = 24.dp),
            )
        }
    }
}

private enum class LineKind { PAST, NEXT, PLAIN }

private enum class Marker { NONE, DOT, DOT_ACCENT, NOW }

/** Shared 3-column row: time | rail (thin vertical line + marker) | content. */
@Composable
private fun TimelineRow(
    marker: Marker,
    dotted: Boolean = false,
    dotTop: Dp = 8.dp,
    time: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val colors = LocalPolslColors.current
    val lineColor = if (marker == Marker.NOW) colors.accentRose.copy(alpha = 0.35f) else colors.divider
    val ringColor = colors.textTertiary.copy(alpha = 0.7f)
    val bg = colors.surfaceGlass
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier.width(TIME_COL).fillMaxHeight(),
            contentAlignment = Alignment.TopEnd,
        ) { time() }
        Box(
            modifier = Modifier
                .width(RAIL_COL)
                .fillMaxHeight()
                .drawBehind {
                    val x = size.width / 2f
                    val w = 1.5.dp.toPx()
                    drawLine(
                        color = lineColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = w,
                        pathEffect = if (dotted) PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx())) else null,
                    )
                    val cy = dotTop.toPx() + 4.dp.toPx()
                    when (marker) {
                        Marker.DOT -> {
                            drawCircle(bg, radius = 4.dp.toPx(), center = Offset(x, cy))
                            drawCircle(ringColor, radius = 4.dp.toPx(), center = Offset(x, cy), style = Stroke(1.5.dp.toPx()))
                        }
                        Marker.DOT_ACCENT -> drawCircle(colors.accent, radius = 5.dp.toPx(), center = Offset(x, cy))
                        Marker.NOW -> drawCircle(colors.accentRose, radius = 5.dp.toPx(), center = Offset(x, size.height / 2f))
                        Marker.NONE -> Unit
                    }
                },
        )
        Box(modifier = Modifier.weight(1f).padding(start = 6.dp)) { content() }
    }
}

@Composable
private fun GapRow(minutes: Int) {
    val colors = LocalPolslColors.current
    val height = (22 + minutes * 0.22f).coerceIn(28f, 84f).dp
    val label = if (minutes >= 45) {
        val h = minutes / 60
        val m = minutes % 60
        "okienko " + when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "$m min"
        }
    } else {
        "przerwa $minutes min"
    }
    TimelineRow(marker = Marker.NONE, dotted = true) {
        Box(modifier = Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.CenterStart) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = colors.textTertiary,
                    fontSize = 11.sp,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                ),
            )
        }
    }
}

@Composable
private fun NowRow(nowMs: Long) {
    val colors = LocalPolslColors.current
    TimelineRow(
        marker = Marker.NOW,
        time = {
            Text(
                text = DateTimeFormatters.formatTime(nowMs),
                style = MaterialTheme.typography.labelMedium.copy(
                    color = colors.accentRose,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                modifier = Modifier.padding(top = 3.dp),
            )
        },
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(22.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Teraz",
                style = MaterialTheme.typography.labelSmall.copy(color = colors.accentRose, fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(end = 8.dp),
            )
            Box(modifier = Modifier.weight(1f).height(1.dp).background(colors.accentRose.copy(alpha = 0.7f)))
        }
    }
}

@Composable
private fun LessonLine(
    lesson: Lesson,
    kind: LineKind,
    nowMs: Long,
    hasNote: Boolean,
    clipboard: (String) -> Unit,
    onClick: (Lesson) -> Unit,
    onAddNote: (Lesson) -> Unit,
    onOpenCourse: ((Lesson) -> Unit)?,
) {
    val colors = LocalPolslColors.current
    val copyable = roomForClipboard(lesson.room)
    val actions = remember(lesson.id, copyable, onOpenCourse != null) {
        lessonLongPressActions(lesson, onAddNote, onOpenCourse, clipboard)
    }
    val shape = RoundedCornerShape(if (kind == LineKind.NEXT) 20.dp else 16.dp)
    val location = shortLocation(lesson.room, lesson.building)
    val teachers = shortTeachers(lesson.lecturers)

    when (kind) {
        LineKind.PAST -> TimelineRow(
            marker = Marker.DOT,
            time = {
                Text(
                    text = DateTimeFormatters.formatTime(lesson.startEpochMs),
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = colors.textSecondary,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    modifier = Modifier.padding(top = 5.dp).graphicsLayer { alpha = 0.55f },
                )
            },
        ) {
            LongPressMenuBox(actions = actions, onClick = { onClick(lesson) }, shape = RoundedCornerShape(12.dp)) {
                Text(
                    text = listOf(lesson.courseName, typeTagLabel(lesson.classType), location)
                        .filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = 0.55f }.padding(vertical = 5.dp, horizontal = 4.dp),
                )
            }
        }

        LineKind.NEXT -> {
            val live = lesson.startEpochMs <= nowMs && lesson.endEpochMs > nowMs
            TimelineRow(
                marker = Marker.DOT_ACCENT,
                dotTop = 14.dp,
                time = {
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(top = 14.dp)) {
                        Text(
                            text = DateTimeFormatters.formatTime(lesson.startEpochMs),
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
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
                    }
                },
            ) {
                LongPressMenuBox(
                    actions = actions,
                    onClick = { onClick(lesson) },
                    shape = shape,
                    modifier = Modifier.padding(vertical = 4.dp),
                ) {
                    ProminentCard(shape = shape) {
                        Column(modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
                            Row(verticalAlignment = Alignment.Top) {
                                Text(
                                    text = lesson.courseName,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        lineHeight = 22.sp,
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (hasNote) NoteGlyph()
                            }
                            MetaLine(lesson, location, Modifier.padding(top = 6.dp))
                            if (!teachers.isNullOrBlank()) {
                                Text(
                                    text = teachers,
                                    style = MaterialTheme.typography.bodySmall.copy(color = colors.textTertiary, fontSize = 12.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            val label = if (live) {
                                "zostało ${((lesson.endEpochMs - nowMs) / 60_000L).coerceAtLeast(1L)} min"
                            } else {
                                countdownLabel((lesson.startEpochMs - nowMs) / 60_000L)
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = colors.onAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                modifier = Modifier
                                    .padding(top = 10.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.accent)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                            if (live) {
                                val total = (lesson.endEpochMs - lesson.startEpochMs).coerceAtLeast(1L).toFloat()
                                val frac = ((nowMs - lesson.startEpochMs) / total).coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .padding(top = 10.dp)
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent.copy(alpha = 0.15f)),
                                ) {
                                    Box(modifier = Modifier.fillMaxWidth(frac).fillMaxHeight().background(colors.accent))
                                }
                            }
                        }
                    }
                }
            }
        }

        LineKind.PLAIN -> TimelineRow(
            marker = Marker.DOT,
            dotTop = 10.dp,
            time = {
                Text(
                    text = DateTimeFormatters.formatTime(lesson.startEpochMs),
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = colors.textSecondary,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    textAlign = TextAlign.End,
                    modifier = Modifier.padding(top = 10.dp),
                )
            },
        ) {
            LongPressMenuBox(actions = actions, onClick = { onClick(lesson) }, shape = shape, modifier = Modifier.padding(vertical = 2.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = lesson.courseName,
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (hasNote) NoteGlyph()
                    }
                    MetaLine(lesson, location, Modifier.padding(top = 2.dp))
                    if (!teachers.isNullOrBlank()) {
                        Text(
                            text = teachers,
                            style = MaterialTheme.typography.bodySmall.copy(color = colors.textTertiary, fontSize = 12.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteGlyph() {
    Icon(
        imageVector = Icons.Outlined.StickyNote2,
        contentDescription = "Zajęcia mają notatkę",
        tint = LocalPolslColors.current.accent,
        modifier = Modifier.padding(start = 6.dp, top = 3.dp).size(13.dp),
    )
}

@Composable
private fun MetaLine(lesson: Lesson, location: String, modifier: Modifier = Modifier) {
    val colors = LocalPolslColors.current
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        LessonTypeTag(lesson.classType)
        if (location.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = location,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum",
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
