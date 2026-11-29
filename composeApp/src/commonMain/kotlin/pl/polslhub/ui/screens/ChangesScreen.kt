package pl.polslhub.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import pl.polslhub.ui.components.GlassActionButton
import pl.polslhub.ui.components.GlassBadge
import pl.polslhub.ui.components.GlassCard
import pl.polslhub.ui.components.GlassEmptyState
import pl.polslhub.ui.components.GlassHeader
import pl.polslhub.ui.components.GlassPill
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters

private val changeJsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

private enum class NotificationFilter(val label: String) {
    ALL("Wszystko"),
    PLAN("Plan"),
    GRADES("Oceny"),
    DEADLINES("Terminy"),
    MAIL("Poczta"),
}

private fun AppNotification.filterBucket(): NotificationFilter = when (channelKind) {
    NotificationChannelKind.PLAN_CHANGES, NotificationChannelKind.LESSONS -> NotificationFilter.PLAN
    NotificationChannelKind.GRADES -> NotificationFilter.GRADES
    NotificationChannelKind.DEADLINES -> NotificationFilter.DEADLINES
    NotificationChannelKind.MAIL -> NotificationFilter.MAIL
    null -> NotificationFilter.ALL
}

private fun NotificationFilter.icon(): ImageVector = when (this) {
    NotificationFilter.ALL -> Icons.Outlined.NotificationsActive
    NotificationFilter.PLAN -> Icons.Outlined.CalendarMonth
    NotificationFilter.GRADES -> Icons.Outlined.School
    NotificationFilter.DEADLINES -> Icons.Outlined.Assignment
    NotificationFilter.MAIL -> Icons.Outlined.Mail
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
    val groups = remember(filtered) { groupByDay(filtered) }
    val showPlanDetails = filter == NotificationFilter.PLAN && hasPlanDetails
    val isEmpty = history.isEmpty() && !hasPlanDetails

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = if (isWide) 24.dp else 16.dp,
            end = if (isWide) 24.dp else 16.dp,
            top = 12.dp,
            bottom = contentBottomPadding.calculateBottomPadding() + 18.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            // GlassHeader already reserves LocalCompactTopEndReserve at the end of the trailing row.
            GlassHeader(
                eyebrow = "HISTORIA",
                title = "Powiadomienia",
                subtitle = when {
                    state.unseenNotificationsCount > 0 -> "Nowe: ${state.unseenNotificationsCount}"
                    else -> state.activePlan?.name ?: "Plan, oceny, terminy i poczta"
                },
            ) {
                if (history.isNotEmpty()) {
                    GlassPill(
                        onClick = onClearHistory,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Wyczyść",
                            style = MaterialTheme.typography.labelLarge.copy(color = colors.textSecondary),
                        )
                    }
                }
                if (isWide) {
                    GlassActionButton(
                        text = if (state.isSyncing) "Sprawdzam…" else "Odśwież",
                        icon = Icons.Outlined.Refresh,
                        onClick = onRefresh,
                        isLoading = state.isSyncing,
                        compact = true,
                    )
                }
            }
        }

        if (isEmpty) {
            item {
                GlassEmptyState(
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
                )
            }
        } else {
            if (availableFilters.size > 1) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(availableFilters, key = { it.name }) { f ->
                            val active = f == filter
                            GlassPill(
                                onClick = { selected = f },
                                tint = if (active) {
                                    colors.accent.copy(alpha = if (colors.isLight) 0.16f else 0.30f)
                                } else {
                                    null
                                },
                                strongBorder = active,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Icon(
                                    imageVector = f.icon(),
                                    contentDescription = null,
                                    tint = if (active && colors.isLight) colors.accent else colors.textPrimary,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = f.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = if (active && colors.isLight) colors.accent else colors.textPrimary,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            groups.forEach { (label, entries) ->
                item(key = "hdr_$label") {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = colors.textTertiary,
                            fontWeight = FontWeight.Bold,
                        ),
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                    )
                }
                items(entries, key = { "n_${it.id}" }) { entry ->
                    NotificationRow(
                        entry = entry,
                        highlighted = !entry.seen || entry.id in state.highlightedNotificationIds,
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
                    Text(
                        text = "Brak powiadomień w tej kategorii.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                        modifier = Modifier.padding(4.dp),
                    )
                }
            }

            if (showPlanDetails) {
                item(key = "plan_details_hdr") {
                    Text(
                        text = "Szczegóły zmian w planie",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = colors.textTertiary,
                            fontWeight = FontWeight.Bold,
                        ),
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                    )
                }
                items(state.changes, key = { "c_${it.id}" }) { change ->
                    ChangeCard(
                        change = change,
                        highlighted = !change.seen || change.id in state.highlightedChangeIds,
                        onClick = {
                            if (!change.seen) {
                                onMarkChangeSeen(change.id)
                            }
                        },
                    )
                }
            }
        }
    }
}

private fun groupByDay(entries: List<AppNotification>): List<Pair<String, List<AppNotification>>> {
    if (entries.isEmpty()) return emptyList()
    val today = DateTimeFormatters.today()
    val todayStart = DateTimeFormatters.dayBounds(today).first
    val yesterdayStart = DateTimeFormatters.dayBounds(today.minus(1, DateTimeUnit.DAY)).first
    val buckets = linkedMapOf<String, MutableList<AppNotification>>()
    for (e in entries) {
        val label = when {
            e.timestampMs >= todayStart -> "Dziś"
            e.timestampMs >= yesterdayStart -> "Wczoraj"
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
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        tint = if (highlighted) colors.surfaceElevated else colors.surfaceCard,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = if (colors.isLight) 0.14f else 0.28f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = bucket.icon(),
                    contentDescription = null,
                    tint = if (colors.isLight) tint else colors.textPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = colors.textPrimary,
                            fontWeight = if (highlighted) FontWeight.Bold else FontWeight.SemiBold,
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (highlighted) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(colors.accent),
                        )
                    }
                }
                if (entry.body.isNotBlank()) {
                    Text(
                        text = entry.body,
                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = DateTimeFormatters.formatShortDateTime(entry.timestampMs),
                    style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ChangeCard(
    change: PlanChange,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val beforeLesson = remember(change.beforeJson) {
        change.beforeJson?.let { runCatching { changeJsonParser.decodeFromString<Lesson>(it) }.getOrNull() }
    }
    val afterLesson = remember(change.afterJson) {
        change.afterJson?.let { runCatching { changeJsonParser.decodeFromString<Lesson>(it) }.getOrNull() }
    }

    val badgeAlpha = if (colors.isLight) 0.14f else 0.28f
    val (badgeLabel, badgeTint, icon) = when (change.kind) {
        ChangeKind.ADDED -> Triple("Dodano", colors.accentEmerald, Icons.Outlined.AddCircleOutline)
        ChangeKind.REMOVED -> Triple("Odwołano", colors.accentRose, Icons.Outlined.RemoveCircleOutline)
        ChangeKind.MOVED -> Triple("Przeniesiono", colors.accentAmber, Icons.Outlined.Schedule)
        ChangeKind.ROOM -> Triple("Zmiana sali", colors.accentBlue, Icons.Outlined.MeetingRoom)
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        tint = if (highlighted) colors.surfaceElevated else colors.surfaceCard,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlassBadge(
                    text = badgeLabel,
                    backgroundColor = badgeTint.copy(alpha = badgeAlpha),
                    textColor = if (colors.isLight) badgeTint else colors.textPrimary,
                    icon = icon,
                )
                if (highlighted) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(colors.accent),
                    )
                }
            }
            Text(
                text = DateTimeFormatters.formatShortDateTime(change.detectedAtEpochMs),
                style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = change.summary,
            style = MaterialTheme.typography.titleMedium.copy(
                color = colors.textPrimary,
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.SemiBold,
            ),
        )

        if (beforeLesson != null || afterLesson != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (beforeLesson != null) {
                    LessonSnapshotPill(
                        label = "Przed",
                        lesson = beforeLesson,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (beforeLesson != null && afterLesson != null) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                if (afterLesson != null) {
                    LessonSnapshotPill(
                        label = "Po",
                        lesson = afterLesson,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun LessonSnapshotPill(
    label: String,
    lesson: Lesson,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.glassSubtleTint)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
        )
        Text(
            text = "${DateTimeFormatters.formatShortDate(DateTimeFormatters.toLocalDate(lesson.startEpochMs))} · ${DateTimeFormatters.formatTimeRange(lesson.startEpochMs, lesson.endEpochMs)}",
            style = MaterialTheme.typography.labelLarge.copy(color = colors.textPrimary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        lesson.room?.takeIf { it.isNotBlank() }?.let { room ->
            Text(
                text = "Sala $room",
                style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary),
                maxLines = 1,
            )
        }
    }
}
