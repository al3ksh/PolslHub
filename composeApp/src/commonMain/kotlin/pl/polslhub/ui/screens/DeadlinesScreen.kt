package pl.polslhub.ui.screens

import pl.polslhub.ui.components.SkeletonCardList
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.polslhub.model.MoodleAssignment
import pl.polslhub.ui.DeadlineFilter
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.components.GlassBadge
import pl.polslhub.ui.components.GlassCard
import pl.polslhub.ui.components.GlassEmptyState
import pl.polslhub.ui.components.GlassHeader
import pl.polslhub.ui.components.GlassIconButton
import pl.polslhub.ui.components.GlassPill
import pl.polslhub.ui.components.SegmentedPillBar
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.ui.util.rememberMinuteTickerMs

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
    val colors = LocalPolslColors.current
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
                DeadlineFilter.NEXT_24H -> item.dueEpochMs in nowMs..(nowMs + 86_400_000L)
                DeadlineFilter.NEXT_7D -> item.dueEpochMs in nowMs..(nowMs + 7L * 86_400_000L)
            }
            instanceOk && filterOk
        }
    }

    val nextUpcoming = remember(filteredAssignments, nowMs) {
        filteredAssignments.firstOrNull { !it.submitted && it.dueEpochMs >= nowMs }
    }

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
        item(key = "courses_deadlines_switch") {
            CoursesDeadlinesSwitch(
                showDeadlines = true,
                onSelect = { toDeadlines -> if (toDeadlines != true) onOpenCourses() },
                isWide = isWide,
            )
        }

        item {
            GlassHeader(
                eyebrow = "MOODLE · ZADANIA",
                title = "Terminy",
                subtitle = if (state.moodleInstances.isEmpty()) {
                    "Brak połączonych wydziałów"
                } else {
                    "Połączonych wydziałów: ${state.moodleInstances.size}"
                },
            ) {
                // Phone refreshes via pull-to-refresh.
                if (isWide) {
                    GlassIconButton(
                        icon = Icons.Outlined.Refresh,
                        contentDescription = "Odśwież terminy",
                        onClick = onRefresh,
                        isLoading = state.isSyncing,
                    )
                }
            }
        }

        if (state.moodleInstances.isEmpty()) {
            item {
                GlassEmptyState(
                    icon = Icons.Outlined.School,
                    title = "Połącz wydział Moodle",
                    message = "Zaloguj się na swoją platformę wydziałową (np. platforma.polsl.pl/rau), aby widzieć terminy zadań i nakładać je na plan.",
                    actionLabel = "Dodaj wydział Moodle",
                    onAction = onOpenMoodleLogin,
                )
            }
        } else {
            if (nextUpcoming != null) {
                item {
                    DeadlineCountdownHero(
                        assignment = nextUpcoming,
                        instanceLabel = instanceNames[nextUpcoming.instanceId],
                        nowMs = nowMs,
                        onClick = { onInspectAssignment(nextUpcoming) },
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SegmentedPillBar(
                        options = DeadlineFilter.entries.map { it to it.label },
                        selected = state.deadlineFilter,
                        onSelect = onSelectFilter,
                    )

                    if (state.moodleInstances.size > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val allSelected = state.selectedDeadlineInstanceId == null
                            GlassPill(
                                onClick = { onSelectInstance(null) },
                                tint = if (allSelected) colors.accentCoral.copy(alpha = if (colors.isLight) 0.16f else 0.34f) else colors.glassSubtleTint,
                                strongBorder = allSelected,
                            ) {
                                Text(
                                    text = "Wszystkie wydziały",
                                    style = MaterialTheme.typography.labelMedium.copy(color = colors.textPrimary),
                                )
                            }
                            state.moodleInstances.forEach { inst ->
                                val selected = state.selectedDeadlineInstanceId == inst.id
                                GlassPill(
                                    onClick = { onSelectInstance(inst.id) },
                                    tint = if (selected) colors.accentCoral.copy(alpha = if (colors.isLight) 0.16f else 0.34f) else colors.glassSubtleTint,
                                    strongBorder = selected,
                                ) {
                                    Text(
                                        text = inst.slug.uppercase(),
                                        style = MaterialTheme.typography.labelMedium.copy(color = colors.textPrimary),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (filteredAssignments.isEmpty() && state.moodleAssignments.isEmpty() && state.isSyncing) {
                item { SkeletonCardList(count = 4) }
            } else if (filteredAssignments.isEmpty()) {
                item {
                    GlassEmptyState(
                        icon = Icons.Outlined.CheckCircle,
                        title = "Brak terminów w tym filtrze",
                        message = "Wszystko nadrobione lub brak zadań spełniających wybrane kryterium.",
                    )
                }
            } else {
                items(filteredAssignments, key = { it.id }) { assignment ->
                    DeadlineListCard(
                        assignment = assignment,
                        instanceLabel = instanceNames[assignment.instanceId],
                        nowMs = nowMs,
                        onClick = { onInspectAssignment(assignment) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DeadlineCountdownHero(
    assignment: MoodleAssignment,
    instanceLabel: String?,
    nowMs: Long,
    onClick: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val countdown = DateTimeFormatters.countdown(assignment.dueEpochMs, nowMs)

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        tint = if (countdown.isUrgent24h) colors.urgentTint else colors.moodleTint,
        contentPadding = PaddingValues(20.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassBadge(
                        text = if (countdown.isUrgent24h) "PILNE · < 24H" else "NAJBLIŻSZY TERMIN",
                        backgroundColor = if (countdown.isUrgent24h) {
                            colors.accentRose.copy(alpha = if (colors.isLight) 0.16f else 0.36f)
                        } else {
                            colors.accentCoral.copy(alpha = if (colors.isLight) 0.16f else 0.34f)
                        },
                    )
                    instanceLabel?.let { GlassBadge(text = it) }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = assignment.name,
                    style = MaterialTheme.typography.headlineMedium.copy(color = colors.textPrimary),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                assignment.courseName?.takeIf { it.isNotBlank() }?.let { course ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = course,
                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = DateTimeFormatters.formatShortDateTime(assignment.dueEpochMs),
                    style = MaterialTheme.typography.labelLarge.copy(color = colors.textSecondary),
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = countdown.bigValue,
                    style = MaterialTheme.typography.displayMedium.copy(
                        color = colors.textPrimary,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(
                    text = countdown.unitLabel,
                    style = MaterialTheme.typography.labelLarge.copy(color = colors.textSecondary),
                )
            }
        }
    }
}

@Composable
private fun DeadlineListCard(
    assignment: MoodleAssignment,
    instanceLabel: String?,
    nowMs: Long,
    onClick: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val countdown = DateTimeFormatters.countdown(assignment.dueEpochMs, nowMs)

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        tint = when {
            countdown.isUrgent24h && !assignment.submitted -> colors.urgentTint
            !countdown.isOverdue && !assignment.submitted -> colors.surfaceElevated
            else -> colors.surfaceCard
        },
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    instanceLabel?.let { GlassBadge(text = it) }
                    if (assignment.submitted) {
                        GlassBadge(
                            text = "Wysłano",
                            backgroundColor = colors.accentEmerald.copy(alpha = if (colors.isLight) 0.14f else 0.28f),
                        )
                    } else if (countdown.isUrgent24h) {
                        GlassBadge(
                            text = "Za < 24h",
                            backgroundColor = colors.accentRose.copy(alpha = if (colors.isLight) 0.14f else 0.34f),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = assignment.name,
                    style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                assignment.courseName?.takeIf { it.isNotBlank() }?.let { course ->
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = course,
                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = colors.textTertiary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = DateTimeFormatters.formatShortDateTime(assignment.dueEpochMs),
                        style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary),
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            GlassBadge(
                text = countdown.compactLabel,
                backgroundColor = if (countdown.isUrgent24h) {
                    colors.accentRose.copy(alpha = if (colors.isLight) 0.14f else 0.32f)
                } else {
                    colors.glassSubtleTint
                },
                icon = Icons.AutoMirrored.Outlined.EventNote,
            )
        }
    }
}
