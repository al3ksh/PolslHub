package pl.polslhub.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Refresh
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import kotlinx.serialization.json.Json
import pl.polslhub.model.AppNotification
import pl.polslhub.model.ChangeKind
import pl.polslhub.model.Lesson
import pl.polslhub.model.PlanChange
import pl.polslhub.platform.NotificationChannelKind
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.components.EmptyState
import pl.polslhub.ui.components.GlassActionButton
import pl.polslhub.ui.components.GlassDialog
import pl.polslhub.ui.components.LargeTitleHeader
import pl.polslhub.ui.components.LongPressAction
import pl.polslhub.ui.components.LongPressMenuBox
import pl.polslhub.ui.components.TypeTag
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.components.lightRow
import pl.polslhub.ui.theme.LocalCompactTopEndReserve
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters

private val changeJsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

private val Tabular = TextStyle(fontFeatureSettings = "tnum")

private enum class NotificationFilter(val label: String) {
    ALL("Wszystko"),
    PLAN("Plan"),
    GRADES("Oceny"),
    DEADLINES("Terminy"),
    MAIL("Poczta"),
}

private fun AppNotification.filterBucket(): NotificationFilter = when (channelKind) {
    NotificationChannelKind.PLAN_CHANGES, NotificationChannelKind.LESSONS -> NotificationFilter.PLAN
    NotificationChannelKind.GRADES, NotificationChannelKind.TESTS -> NotificationFilter.GRADES
    NotificationChannelKind.DEADLINES -> NotificationFilter.DEADLINES
    NotificationChannelKind.MAIL -> NotificationFilter.MAIL
    null -> NotificationFilter.ALL
}

private fun NotificationFilter.tagLabel(): String = when (this) {
    NotificationFilter.PLAN -> "PLAN"
    NotificationFilter.GRADES -> "OCENA"
    NotificationFilter.DEADLINES -> "TERMIN"
    NotificationFilter.MAIL -> "POCZTA"
    NotificationFilter.ALL -> "INNE"
}

@Composable
fun ChangesScreen(
    state: PolslHubUiState,
    isWide: Boolean,
    contentBottomPadding: PaddingValues,
    onMarkAllSeen: () -> Unit,
    onMarkChangeSeen: (Long) -> Unit,
    onRefresh: () -> Unit,
    onClearHistory: () -> Unit = {},
    onOpenGrades: () -> Unit = {},
    onOpenTimetable: () -> Unit = {},
    onOpenDeadlines: () -> Unit = {},
    onOpenMail: () -> Unit = {},
) {
    val colors = LocalPolslColors.current
    var selected by remember { mutableStateOf(NotificationFilter.ALL) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val history = state.notificationHistory
    val hasPlanDetails = state.changes.isNotEmpty()
    val availableFilters = remember(history, hasPlanDetails) {
        val buckets = history.map { it.filterBucket() }.toSet()
        NotificationFilter.entries.filter { f ->
            f == NotificationFilter.ALL ||
                f in buckets ||
                (f == NotificationFilter.PLAN && hasPlanDetails)
        }
    }
    val filter = if (selected in availableFilters) selected else NotificationFilter.ALL
    val filtered = remember(history, filter) {
        if (filter == NotificationFilter.ALL) history else history.filter { it.filterBucket() == filter }
    }
    val groups = remember(filtered) { groupByDay(filtered) { it.timestampMs } }
    val showPlanDetails = filter == NotificationFilter.PLAN && hasPlanDetails
    val changeGroups = remember(state.changes, showPlanDetails) {
        if (showPlanDetails) groupByDay(state.changes) { it.detectedAtEpochMs } else emptyList()
    }
    val isEmpty = history.isEmpty() && !hasPlanDetails
    val unseen = state.unseenNotificationsCount

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = if (isWide) 28.dp else 16.dp,
            end = if (isWide) 28.dp else 16.dp,
            top = if (isWide) 16.dp else 12.dp,
            bottom = contentBottomPadding.calculateBottomPadding() + if (isWide) 24.dp else 18.dp,
        ),
    ) {
        item {
            LargeTitleHeader(
                eyebrow = "HISTORIA",
                title = "Zmiany",
                subtitle = when {
                    unseen > 0 -> "Nowe: $unseen"
                    history.isNotEmpty() -> countLabel(history.size)
                    else -> state.activePlan?.name ?: "Plan, oceny, terminy i poczta"
                },
                modifier = Modifier
                    .padding(horizontal = if (isWide) 0.dp else 4.dp)
                    .padding(bottom = 14.dp)
                    .padding(end = if (isWide) 0.dp else LocalCompactTopEndReserve.current),
                trailing = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (history.isNotEmpty()) {
                            WideHeaderIconButton(
                                icon = Icons.Outlined.DeleteOutline,
                                contentDescription = "Wyczyść historię",
                                onClick = { showClearConfirm = true },
                            )
                        }
                        if (isWide) {
                            WideHeaderIconButton(
                                icon = Icons.Outlined.Refresh,
                                contentDescription = "Odśwież",
                                onClick = onRefresh,
                                isLoading = state.isSyncing,
                            )
                        }
                    }
                },
            )
        }

        if (isEmpty) {
            item {
                EmptyState(
                    icon = Icons.Outlined.NotificationsActive,
                    title = "Brak powiadomień",
                    message = "Zmiany w planie, nowe oceny, zbliżające się terminy i wiadomości pojawią się tutaj.",
                    actionLabel = if (state.isSyncing) "Sprawdzam…" else "Sprawdź teraz",
                    onAction = onRefresh,
                    actionLoading = state.isSyncing,
                    footnote = when {
                        state.isSyncing -> "Pobieram plan i porównuję z poprzednią wersją"
                        state.lastManualSyncAtEpochMs != null ->
                            "Sprawdzono o ${DateTimeFormatters.formatTime(state.lastManualSyncAtEpochMs)}, bez nowych zmian"
                        else -> null
                    },
                    modifier = Modifier.fillParentMaxHeight(0.65f),
                )
            }
        } else {
            if (availableFilters.size > 1) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        availableFilters.forEach { f ->
                            ChangesFilterChip(f.label, f == filter) { selected = f }
                        }
                    }
                }
            }

            groups.forEach { (label, entries) ->
                item(key = "hdr_$label") { DayHeader(label) }
                items(entries.size, key = { "n_${entries[it].id}" }) { idx ->
                    val entry = entries[idx]
                    NotificationRow(
                        entry = entry,
                        highlighted = !entry.seen || entry.id in state.highlightedNotificationIds,
                        hairline = idx < entries.lastIndex,
                        isWide = isWide,
                        onClick = {
                            when (entry.filterBucket()) {
                                NotificationFilter.GRADES -> onOpenGrades()
                                NotificationFilter.PLAN -> onOpenTimetable()
                                NotificationFilter.DEADLINES -> onOpenDeadlines()
                                NotificationFilter.MAIL -> onOpenMail()
                                NotificationFilter.ALL -> Unit
                            }
                        },
                    )
                }
            }

            if (filtered.isEmpty() && !showPlanDetails) {
                item {
                    EmptyState(
                        icon = Icons.Outlined.NotificationsNone,
                        title = "Brak powiadomień w tej kategorii",
                        message = "Wybierz inną kategorię powyżej, aby zobaczyć wcześniejsze zdarzenia.",
                        modifier = Modifier.fillParentMaxHeight(0.55f),
                    )
                }
            }

            if (showPlanDetails) {
                item(key = "plan_details_hdr") { DayHeader("Szczegóły zmian w planie", topPadding = 22.dp) }
                changeGroups.forEach { (label, entries) ->
                    item(key = "chdr_$label") { DayHeader(label, topPadding = 6.dp) }
                    items(entries.size, key = { "c_${entries[it].id}" }) { idx ->
                        val change = entries[idx]
                        ChangeRow(
                            change = change,
                            highlighted = !change.seen || change.id in state.highlightedChangeIds,
                            hairline = idx < entries.lastIndex,
                            isWide = isWide,
                            onMarkSeen = { onMarkChangeSeen(change.id) },
                        )
                    }
                }
                if (state.changes.any { !it.seen }) {
                    item(key = "mark_all") {
                        Box(modifier = Modifier.padding(top = 10.dp)) {
                            HeaderTextAction("Oznacz wszystko jako przeczytane", onMarkAllSeen)
                        }
                    }
                }
            }
        }
    }

    ClearHistoryConfirmationDialog(
        visible = showClearConfirm,
        count = history.size,
        onDismiss = { showClearConfirm = false },
        onConfirm = {
            showClearConfirm = false
            onClearHistory()
        },
    )
}

@Composable
private fun ClearHistoryConfirmationDialog(
    visible: Boolean,
    count: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    var retainedCount by remember { mutableStateOf(count) }
    if (visible) retainedCount = count

    val colors = LocalPolslColors.current
    GlassDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "Wyczyścić historię?",
        subtitle = if (retainedCount > 0) countLabel(retainedCount) else null,
    ) {
        Text(
            text = "Zapisana historia powiadomień zostanie usunięta z tego urządzenia. Twoje zajęcia, oceny, terminy i wiadomości pozostaną nienaruszone.",
            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassActionButton(text = "Anuluj", onClick = onDismiss)
            GlassActionButton(
                text = "Wyczyść",
                onClick = { if (visible) onConfirm() },
                accent = colors.accentRose,
            )
        }
    }
}

private fun countLabel(n: Int): String = when {
    n == 1 -> "1 powiadomienie"
    n % 10 in 2..4 && n % 100 !in 12..14 -> "$n powiadomienia"
    else -> "$n powiadomień"
}

@Composable
private fun HeaderTextAction(label: String, onClick: () -> Unit) {
    val colors = LocalPolslColors.current
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(color = colors.accent, fontWeight = FontWeight.SemiBold),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .interactiveClick(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}

@Composable
private fun ChangesFilterChip(label: String, active: Boolean, onClick: () -> Unit) {
    val colors = LocalPolslColors.current
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(
            color = if (active) colors.accent else colors.textSecondary,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
        ),
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) colors.accent.copy(alpha = 0.14f) else colors.glassSubtleTint)
            .interactiveClick(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    )
}

@Composable
private fun DayHeader(label: String, topPadding: Dp = 14.dp) {
    val colors = LocalPolslColors.current
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(
            color = colors.textTertiary,
            fontWeight = FontWeight.Bold,
        ),
        modifier = Modifier.padding(start = 4.dp, top = topPadding, bottom = 4.dp),
    )
}

private fun <T> groupByDay(entries: List<T>, ts: (T) -> Long): List<Pair<String, List<T>>> {
    if (entries.isEmpty()) return emptyList()
    val today = DateTimeFormatters.today()
    val todayStart = DateTimeFormatters.dayBounds(today).first
    val yesterdayStart = DateTimeFormatters.dayBounds(today.minus(1, DateTimeUnit.DAY)).first
    val buckets = linkedMapOf<String, MutableList<T>>()
    for (e in entries.sortedByDescending(ts)) {
        val t = ts(e)
        val label = when {
            t >= todayStart -> "Dziś"
            t >= yesterdayStart -> "Wczoraj"
            else -> "Wcześniej"
        }
        buckets.getOrPut(label) { mutableListOf() }.add(e)
    }
    return buckets.map { it.key to it.value }
}

@Composable
private fun NotificationRow(
    entry: AppNotification,
    highlighted: Boolean,
    hairline: Boolean,
    isWide: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val bucket = entry.filterBucket()
    val tint = when (bucket) {
        NotificationFilter.PLAN -> colors.accentAmber
        NotificationFilter.GRADES -> colors.accentEmerald
        NotificationFilter.DEADLINES -> colors.accentRose
        NotificationFilter.MAIL -> colors.accentBlue
        NotificationFilter.ALL -> colors.accent
    }
    val rowShape = RoundedCornerShape(if (isWide) 10.dp else 12.dp)
    Column(modifier = Modifier.fillMaxWidth().lightRow(hairline)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(rowShape)
                .interactiveClick(onClick = onClick)
                .padding(horizontal = if (isWide) 10.dp else 4.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TypeTag(bucket.tagLabel(), tint)
                if (highlighted) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(colors.accent))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = DateTimeFormatters.formatShortDateTime(entry.timestampMs),
                    style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary).merge(Tabular),
                )
            }
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = colors.textPrimary,
                    fontWeight = if (highlighted) FontWeight.Bold else FontWeight.SemiBold,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
            if (entry.body.isNotBlank()) {
                Text(
                    text = entry.body,
                    style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun ChangeRow(
    change: PlanChange,
    highlighted: Boolean,
    hairline: Boolean,
    isWide: Boolean = false,
    onMarkSeen: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val beforeLesson = remember(change.beforeJson) {
        change.beforeJson?.let { runCatching { changeJsonParser.decodeFromString<Lesson>(it) }.getOrNull() }
    }
    val afterLesson = remember(change.afterJson) {
        change.afterJson?.let { runCatching { changeJsonParser.decodeFromString<Lesson>(it) }.getOrNull() }
    }
    val (tagLabel, tagTint) = when (change.kind) {
        ChangeKind.ADDED -> "NOWE" to colors.accent
        ChangeKind.REMOVED -> "ODWOŁANE" to colors.accentRose
        ChangeKind.MOVED -> "PRZENIESIONE" to colors.accentAmber
        ChangeKind.ROOM -> "SALA" to colors.accentBlue
    }
    val actions = remember(change.id, change.seen) {
        if (change.seen) emptyList() else listOf(
            LongPressAction("Oznacz jako przeczytane", Icons.Outlined.DoneAll, onClick = onMarkSeen),
        )
    }
    val rowShape = RoundedCornerShape(if (isWide) 10.dp else 12.dp)
    Column(modifier = Modifier.fillMaxWidth().lightRow(hairline)) {
        LongPressMenuBox(
            actions = actions,
            onClick = { if (!change.seen) onMarkSeen() },
            modifier = Modifier.fillMaxWidth(),
            shape = rowShape,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .padding(horizontal = if (isWide) 10.dp else 4.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TypeTag(tagLabel, tagTint)
                    if (highlighted) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(colors.accent))
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = DateTimeFormatters.formatShortDateTime(change.detectedAtEpochMs),
                        style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary).merge(Tabular),
                    )
                }
                Text(
                    text = change.summary,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = colors.textPrimary,
                        fontWeight = if (highlighted) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    modifier = Modifier.padding(top = 6.dp),
                )
                if (beforeLesson != null || afterLesson != null) {
                    OldNewLine(change.kind, beforeLesson, afterLesson)
                }
            }
        }
    }
}

private fun Lesson.whenLabel(): String =
    "${DateTimeFormatters.formatShortDate(DateTimeFormatters.toLocalDate(startEpochMs))} " +
        DateTimeFormatters.formatTimeRange(startEpochMs, endEpochMs)

@Composable
private fun OldNewLine(kind: ChangeKind, before: Lesson?, after: Lesson?) {
    val colors = LocalPolslColors.current
    fun label(l: Lesson): String =
        if (kind == ChangeKind.ROOM) {
            l.room?.takeIf { it.isNotBlank() }?.let { "sala $it" } ?: "brak sali"
        } else {
            l.whenLabel()
        }
    Row(
        modifier = Modifier.padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (before != null) {
            Text(
                text = label(before),
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = colors.textTertiary,
                    textDecoration = if (kind == ChangeKind.ROOM) null else TextDecoration.LineThrough,
                ).merge(Tabular),
            )
        }
        if (before != null && after != null) {
            Text("→", style = MaterialTheme.typography.bodyMedium.copy(color = colors.textTertiary))
        }
        if (after != null) {
            Text(
                text = label(after),
                style = MaterialTheme.typography.bodyMedium
                    .copy(color = colors.textPrimary, fontWeight = FontWeight.SemiBold).merge(Tabular),
            )
        }
    }
}
