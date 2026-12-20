package pl.polslhub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.LocalDate
import pl.polslhub.model.MoodleAssignment
import pl.polslhub.ui.DeadlineFilter
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.components.EmptyState
import pl.polslhub.ui.components.HairlineDivider
import pl.polslhub.ui.components.LargeTitleHeader
import pl.polslhub.ui.components.LongPressAction
import pl.polslhub.ui.components.LongPressMenuBox
import pl.polslhub.ui.components.ProminentCard
import pl.polslhub.ui.components.SkeletonCardList
import pl.polslhub.ui.components.SubtleSegmentSwitch
import pl.polslhub.ui.components.TypeTag
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.app.ThemePreset
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.floatingGlassBevel
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.ui.util.rememberMinuteTickerMs

private const val DAY_MS = 86_400_000L
private const val HOUR_MS = 3_600_000L
private const val MINUTE_MS = 60_000L

/** Flat list model: day headers followed by their rows. */
private sealed interface DeadlineEntry {
    val key: String

    data class Header(val label: String, val overdue: Boolean, override val key: String) : DeadlineEntry
    data class Row(val assignment: MoodleAssignment, val last: Boolean) : DeadlineEntry {
        override val key: String get() = "a_${assignment.id}"
    }
}

private val MONTHS_SHORT = listOf("sty", "lut", "mar", "kwi", "maj", "cze", "lip", "sie", "wrz", "paź", "lis", "gru")

private fun dayLabel(date: LocalDate, today: LocalDate): String {
    val rel = DateTimeFormatters.formatRelativeDayLabel(date, today)
    if (rel == "Dziś" || rel == "Jutro" || rel == "Wczoraj") return rel
    return "${DateTimeFormatters.shortWeekdayTitle(date.dayOfWeek)}, ${date.dayOfMonth} ${MONTHS_SHORT[date.monthNumber - 1]}"
}

/** "za 2 dni 4 h", "za 5 h 12 min", "za 12 min". */
private fun countdownLabel(dueMs: Long, nowMs: Long): String {
    val diff = dueMs - nowMs
    if (diff <= 0L) return "po terminie"
    val days = diff / DAY_MS
    val hours = (diff % DAY_MS) / HOUR_MS
    val minutes = (diff % HOUR_MS) / MINUTE_MS
    return when {
        days >= 1L -> {
            val d = if (days == 1L) "1 dzień" else "$days dni"
            if (hours > 0L) "za $d $hours h" else "za $d"
        }
        hours >= 1L -> if (minutes > 0L) "za $hours h $minutes min" else "za $hours h"
        else -> "za ${minutes.coerceAtLeast(1L)} min"
    }
}

private fun doOddaniaLabel(n: Int): String =
    if (n == 0) "Nic do oddania w tym tygodniu" else "$n do oddania w tym tygodniu"

private fun isSafeMoodleUrl(url: String?): Boolean = url != null && url.startsWith("https://platforma.polsl.pl/")

@Composable
fun DeadlinesScreen(
    state: PolslHubUiState,
    isWide: Boolean,
    contentBottomPadding: PaddingValues,
    onSelectFilter: (DeadlineFilter) -> Unit,
    onSelectInstance: (String?) -> Unit,
    onRefresh: () -> Unit,
    onOpenMoodleLogin: () -> Unit,
    onInspectAssignment: (MoodleAssignment) -> Unit,
    onOpenCourses: () -> Unit,
) {
    val nowMs by rememberMinuteTickerMs()
    val instanceNames = remember(state.moodleInstances) {
        state.moodleInstances.associate { it.id to it.slug.uppercase() }
    }

    val filteredAssignments = remember(
        state.moodleAssignments,
        state.deadlineFilter,
        state.selectedDeadlineInstanceId,
        nowMs,
    ) {
        state.moodleAssignments.filter { item ->
            val instanceOk = state.selectedDeadlineInstanceId == null || item.instanceId == state.selectedDeadlineInstanceId
            val filterOk = when (state.deadlineFilter) {
                DeadlineFilter.ALL -> true
                DeadlineFilter.NEXT_24H -> item.dueEpochMs in nowMs..(nowMs + DAY_MS)
                DeadlineFilter.NEXT_7D -> item.dueEpochMs in nowMs..(nowMs + 7L * DAY_MS)
            }
            instanceOk && filterOk
        }.sortedBy { it.dueEpochMs }
    }

    val nextUpcoming = remember(filteredAssignments, nowMs) {
        filteredAssignments.firstOrNull { !it.submitted && it.dueEpochMs >= nowMs }
    }

    val weekCount = remember(state.moodleAssignments, nowMs) {
        state.moodleAssignments.count { !it.submitted && it.dueEpochMs in nowMs..(nowMs + 7L * DAY_MS) }
    }

    // Everything except the hero, grouped by day; unsubmitted overdue items form a trailing red group.
    val entries = remember(filteredAssignments, nextUpcoming, nowMs) {
        val today = DateTimeFormatters.today(nowMs)
        val rest = filteredAssignments.filter { it.id != nextUpcoming?.id }
        val overdue = rest.filter { !it.submitted && it.dueEpochMs < nowMs }
        val regular = rest.filter { it.submitted || it.dueEpochMs >= nowMs }
        buildList {
            regular.groupBy { DateTimeFormatters.toLocalDate(it.dueEpochMs) }.forEach { (date, list) ->
                add(DeadlineEntry.Header(dayLabel(date, today), overdue = false, key = "h_$date"))
                list.forEachIndexed { i, a -> add(DeadlineEntry.Row(a, last = i == list.lastIndex)) }
            }
            if (overdue.isNotEmpty()) {
                add(DeadlineEntry.Header("Po terminie", overdue = true, key = "h_overdue"))
                overdue.forEachIndexed { i, a -> add(DeadlineEntry.Row(a, last = i == overdue.lastIndex)) }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = if (isWide) 28.dp else 16.dp,
            end = if (isWide) 28.dp else 16.dp,
            top = if (isWide) 16.dp else 12.dp,
            bottom = contentBottomPadding.calculateBottomPadding() + if (isWide) 24.dp else 18.dp,
        ),
        verticalArrangement = Arrangement.Top,
    ) {
        if (isWide) {
            item(key = "wide_header") {
                LargeTitleHeader(
                    eyebrow = "MOODLE",
                    title = "Terminy",
                    subtitle = if (state.moodleInstances.isEmpty()) {
                        "Brak połączonych wydziałów"
                    } else {
                        doOddaniaLabel(weekCount)
                    },
                    modifier = Modifier.padding(bottom = 10.dp),
                    trailing = {
                        WideHeaderIconButton(
                            icon = Icons.Outlined.Refresh,
                            contentDescription = "Odśwież terminy",
                            onClick = onRefresh,
                            isLoading = state.isSyncing,
                        )
                    },
                )
            }
        } else {
            item(key = "phone_header") {
                LargeTitleHeader(
                    eyebrow = "MOODLE",
                    title = "Terminy",
                    subtitle = if (state.moodleInstances.isEmpty()) {
                        "Brak połączonych wydziałów"
                    } else {
                        doOddaniaLabel(weekCount)
                    },
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 12.dp),
                )
            }
        }

        item(key = "courses_deadlines_switch") {
            CoursesDeadlinesSwitch(
                showDeadlines = true,
                onSelect = { toDeadlines -> if (toDeadlines != true) onOpenCourses() },
                isWide = isWide,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }

        if (state.moodleInstances.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.School,
                    title = "Połącz wydział Moodle",
                    message = "Zaloguj się na swoją platformę wydziałową (np. platforma.polsl.pl/rau), aby widzieć terminy zadań i nakładać je na plan.",
                    actionLabel = "Dodaj wydział Moodle",
                    onAction = onOpenMoodleLogin,
                    modifier = Modifier.fillParentMaxHeight(0.62f),
                )
            }
        } else {
            if (nextUpcoming != null) {
                item(key = "hero") {
                    DeadlineHero(
                        assignment = nextUpcoming,
                        instanceLabel = instanceNames[nextUpcoming.instanceId],
                        nowMs = nowMs,
                        isWide = isWide,
                        allowExternalOpen = !state.isDemoMode,
                        onClick = { onInspectAssignment(nextUpcoming) },
                        modifier = Modifier.padding(bottom = if (isWide) 12.dp else 8.dp),
                    )
                }
            }

            item(key = "filters") {
                DeadlineFilters(
                    state = state,
                    isWide = isWide,
                    onSelectFilter = onSelectFilter,
                    onSelectInstance = onSelectInstance,
                )
            }

            if (filteredAssignments.isEmpty() && state.moodleAssignments.isEmpty() && state.isSyncing) {
                item { SkeletonCardList(count = 4) }
            } else if (filteredAssignments.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Outlined.CheckCircle,
                        title = "Brak terminów w tym filtrze",
                        message = "Wszystko nadrobione lub brak zadań spełniających wybrane kryterium.",
                        modifier = Modifier.fillParentMaxHeight(if (nextUpcoming == null) 0.55f else 0.35f),
                    )
                }
            } else {
                items(entries, key = { it.key }) { entry ->
                    when (entry) {
                        is DeadlineEntry.Header -> DayHeader(entry.label, entry.overdue)
                        is DeadlineEntry.Row -> {
                            DeadlineRow(
                                assignment = entry.assignment,
                                instanceLabel = instanceNames[entry.assignment.instanceId],
                                nowMs = nowMs,
                                isWide = isWide,
                                allowExternalOpen = !state.isDemoMode,
                                onClick = { onInspectAssignment(entry.assignment) },
                            )
                            if (!entry.last) HairlineDivider(modifier = Modifier.padding(horizontal = 4.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeadlineFilters(
    state: PolslHubUiState,
    isWide: Boolean,
    onSelectFilter: (DeadlineFilter) -> Unit,
    onSelectInstance: (String?) -> Unit,
) {
    if (isWide) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 6.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SubtleSegmentSwitch(
                options = DeadlineFilter.entries.map { it to it.label },
                selected = state.deadlineFilter,
                onSelect = onSelectFilter,
            )
            if (state.moodleInstances.size > 1) {
                Spacer(Modifier.width(4.dp))
                Box(Modifier.width(1.dp).height(18.dp).background(LocalPolslColors.current.divider))
                Spacer(Modifier.width(4.dp))
                InstanceChipsContent(state, onSelectInstance)
            }
        }
        return
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DeadlineFilter.entries.forEach { f ->
            TextChip(f.label, selected = state.deadlineFilter == f) { onSelectFilter(f) }
        }
        if (state.moodleInstances.size > 1) {
            Spacer(Modifier.width(6.dp))
            Box(Modifier.width(1.dp).height(16.dp).background(LocalPolslColors.current.divider))
            Spacer(Modifier.width(6.dp))
            InstanceChipsContent(state, onSelectInstance)
        }
    }
}

@Composable
private fun InstanceChipsContent(state: PolslHubUiState, onSelectInstance: (String?) -> Unit) {
    TextChip("Wszystkie wydziały", selected = state.selectedDeadlineInstanceId == null) { onSelectInstance(null) }
    state.moodleInstances.forEach { inst ->
        TextChip(inst.slug.uppercase(), selected = state.selectedDeadlineInstanceId == inst.id) { onSelectInstance(inst.id) }
    }
}

@Composable
private fun TextChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalPolslColors.current
    val chipShape = RoundedCornerShape(10.dp)
    val selectedFg = if (colors.preset == ThemePreset.GRAPHITE) Color.White else colors.accent
    val selectedBg = if (colors.preset == ThemePreset.GRAPHITE) {
        Color.White.copy(alpha = 0.14f)
    } else {
        colors.accent.copy(alpha = if (colors.isLight) 0.12f else 0.22f)
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(
            color = if (selected) selectedFg else colors.textSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 13.sp,
        ),
        maxLines = 1,
        modifier = Modifier
            .clip(chipShape)
            .then(
                if (selected) {
                    Modifier
                        .background(selectedBg, chipShape)
                        .border(0.75.dp, floatingGlassBevel(colors), chipShape)
                } else {
                    Modifier
                },
            )
            .interactiveClick(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun DayHeader(label: String, overdue: Boolean) {
    val colors = LocalPolslColors.current
    Text(
        text = label,
        style = MaterialTheme.typography.titleSmall.copy(
            color = if (overdue) colors.accentRose else colors.textPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
        ),
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 18.dp, bottom = 4.dp),
        maxLines = 1,
    )
}

@Composable
private fun assignmentActions(
    assignment: MoodleAssignment,
    onOpenDetails: () -> Unit,
    allowExternalOpen: Boolean = true,
): List<LongPressAction> {
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val url = assignment.url?.takeIf { isSafeMoodleUrl(it) }
    return remember(assignment.id, url, allowExternalOpen) {
        buildList {
            add(LongPressAction("Szczegóły", Icons.Outlined.Info, onClick = onOpenDetails))
            if (url != null) {
                if (allowExternalOpen) {
                    add(LongPressAction("Otwórz w Moodle", Icons.AutoMirrored.Outlined.OpenInNew, onClick = { uriHandler.openUri(url) }))
                }
                add(LongPressAction("Kopiuj link", Icons.Outlined.ContentCopy, onClick = { clipboard.setText(AnnotatedString(url)) }))
            }
        }
    }
}

@Composable
private fun DeadlineHero(
    assignment: MoodleAssignment,
    instanceLabel: String?,
    nowMs: Long,
    isWide: Boolean,
    allowExternalOpen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    val urgent = assignment.dueEpochMs - nowMs <= DAY_MS
    val tint = if (urgent) colors.accentRose else colors.accent
    val due = DateTimeFormatters.toLocalDateTime(assignment.dueEpochMs)
    val dayText = dayLabel(DateTimeFormatters.toLocalDate(assignment.dueEpochMs), DateTimeFormatters.today(nowMs))

    LongPressMenuBox(
        actions = assignmentActions(assignment, onClick, allowExternalOpen = allowExternalOpen),
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
    ) {
        ProminentCard(modifier = Modifier.fillMaxWidth(), tint = tint) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isWide) Modifier.wideHoverRow(enabled = true, showHandCursor = true) else Modifier)
                    .padding(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (urgent) "PILNE" else "NAJBLIŻSZY TERMIN",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = tint,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            fontSize = 11.sp,
                        ),
                    )
                    instanceLabel?.let { TypeTag(it, colors.textSecondary) }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = assignment.name,
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        lineHeight = 25.sp,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                assignment.courseName?.takeIf { it.isNotBlank() }?.let { course ->
                    Text(
                        text = course,
                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary, fontSize = 13.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = countdownLabel(assignment.dueEpochMs, nowMs),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = tint,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 28.sp,
                        letterSpacing = (-0.4).sp,
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1,
                )
                Text(
                    text = "$dayText · ${DateTimeFormatters.formatTime(assignment.dueEpochMs)}",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = colors.textSecondary,
                        fontFeatureSettings = "tnum",
                    ),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun DeadlineRow(
    assignment: MoodleAssignment,
    instanceLabel: String?,
    nowMs: Long,
    isWide: Boolean,
    allowExternalOpen: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val done = assignment.submitted
    val overdue = !done && assignment.dueEpochMs < nowMs
    val urgent = !done && !overdue && assignment.dueEpochMs - nowMs <= DAY_MS

    LongPressMenuBox(
        actions = assignmentActions(assignment, onClick, allowExternalOpen = allowExternalOpen),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = if (isWide) RoundedCornerShape(10.dp) else RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isWide) Modifier.wideHoverRow(enabled = true, showHandCursor = true) else Modifier)
                .alpha(if (done) 0.5f else 1f)
                .padding(horizontal = 4.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = DateTimeFormatters.formatTime(assignment.dueEpochMs),
                style = MaterialTheme.typography.labelLarge.copy(
                    color = if (overdue) colors.accentRose else colors.textSecondary,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.SemiBold,
                ),
                modifier = Modifier.width(50.dp),
                maxLines = 1,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = assignment.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = if (overdue) colors.accentRose else colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = listOfNotNull(assignment.courseName?.takeIf { it.isNotBlank() }, instanceLabel).joinToString(" · ")
                if (sub.isNotEmpty()) {
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.labelMedium.copy(color = colors.textTertiary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            when {
                done -> {
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Outlined.CheckCircle, contentDescription = "Oddano", tint = colors.accentEmerald, modifier = Modifier.size(18.dp))
                }
                overdue -> {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "po terminie",
                        style = MaterialTheme.typography.labelMedium.copy(color = colors.accentRose, fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                    )
                }
                urgent -> {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        countdownLabel(assignment.dueEpochMs, nowMs),
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = colors.accentAmber,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
