package pl.polslhub.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.polslhub.model.MoodleGrade
import pl.polslhub.model.UsosGrade
import pl.polslhub.model.UsosTestNode
import pl.polslhub.ui.GradesTab
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.components.GlassActionButton
import pl.polslhub.ui.components.GlassBadge
import pl.polslhub.ui.components.GlassCard
import pl.polslhub.ui.components.GlassEmptyState
import pl.polslhub.ui.components.GlassGroupCard
import pl.polslhub.ui.components.GlassHeader
import pl.polslhub.ui.components.GlassIconButton
import pl.polslhub.ui.components.GlassPill
import pl.polslhub.ui.components.GlassTextField
import pl.polslhub.ui.components.HairlineDivider
import pl.polslhub.ui.components.SegmentedPillBar
import pl.polslhub.ui.components.SubtleSegmentSwitch
import pl.polslhub.ui.components.SkeletonCardList
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.theme.LocalPolslColors
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class MoodleCourseGradeGroup(
    val key: String,
    val instanceSlug: String,
    val courseName: String,
    val items: List<MoodleGrade>,
    val totalDisplay: String?,
)

internal data class UsosTermGradeGroup(
    val key: String,
    val label: String,
    val grades: List<UsosGrade>,
    val averageDisplay: String?,
    val isWeighted: Boolean,
    val ectsTotal: Double,
)

internal data class GradeAverageMetrics(
    val average: Double?,
    val isWeighted: Boolean,
    val totalEcts: Double,
    val weightedEctsDenominator: Double,
    val weightedNumerator: Double,
)

private data class SimulatedGradeRow(
    val id: Int,
    val courseName: String,
    val grade: Double,
    val ects: Int,
)

internal data class IndentedTestNode(
    val node: UsosTestNode,
    val depth: Int,
)

internal data class UsosTestRootGroup(
    val rootId: String,
    val courseName: String,
    val termLabel: String,
    val rootNode: UsosTestNode?,
    val items: List<IndentedTestNode>,
    val earnedPoints: Double?,
    val maxPoints: Double?,
    val gradeSymbol: String?,
)

@Composable
fun GradesScreen(
    state: PolslHubUiState,
    isWide: Boolean,
    contentBottomPadding: PaddingValues,
    onSelectTab: (GradesTab) -> Unit,
    onMarkUsosGradesSeen: () -> Unit,
    onRefresh: () -> Unit,
    onStartUsosLogin: () -> Unit,
    onReauthorizeUsosForCrstests: () -> Unit = onStartUsosLogin,
    onOpenMoodleLogin: () -> Unit,
) {
    val colors = LocalPolslColors.current

    val usosTermGroups = remember(state.usosGrades) {
        state.usosGrades
            .groupBy { it.termName ?: it.termId }
            .map { (termLabel, grades) ->
                val metrics = computeGradeMetrics(grades)
                UsosTermGradeGroup(
                    key = termLabel,
                    label = termLabel,
                    grades = grades,
                    averageDisplay = formatAverage(metrics.average),
                    isWeighted = metrics.isWeighted,
                    ectsTotal = metrics.totalEcts,
                )
            }
    }

    val testRootGroups = remember(state.usosTestNodes) {
        buildUsosTestGroups(state.usosTestNodes)
    }

    val moodleCourseGroups = remember(state.moodleGrades) {
        state.moodleGrades
            .groupBy { it.instanceId to it.courseId }
            .map { (pair, grades) ->
                val (instanceId, courseId) = pair
                val courseName = grades.firstOrNull { !it.courseName.isNullOrBlank() }?.courseName
                    ?: "Kurs $courseId"
                val totalRow = grades.firstOrNull { isMoodleCourseTotalRow(it.itemName) }
                MoodleCourseGradeGroup(
                    key = "$instanceId:$courseId",
                    instanceSlug = instanceId.uppercase(),
                    courseName = courseName,
                    items = grades,
                    totalDisplay = totalRow?.let(::formatMoodleGradeDisplay),
                )
            }
    }

    val usosKeysSignature = remember(usosTermGroups) { usosTermGroups.map { it.key } }
    var expandedUsosTerms by remember(usosKeysSignature) {
        mutableStateOf(
            usosTermGroups.firstOrNull()?.let { setOf(it.key) } ?: emptySet(),
        )
    }

    val testKeysSignature = remember(testRootGroups) { testRootGroups.map { it.rootId } }
    var expandedTestRoots by remember(testKeysSignature) {
        mutableStateOf(
            if (testRootGroups.size <= 2) {
                testRootGroups.map { it.rootId }.toSet()
            } else {
                testRootGroups.firstOrNull()?.let { setOf(it.rootId) } ?: emptySet()
            },
        )
    }

    val moodleKeysSignature = remember(moodleCourseGroups) { moodleCourseGroups.map { it.key } }
    var expandedMoodleCourses by remember(moodleKeysSignature) {
        mutableStateOf(
            if (moodleCourseGroups.size <= 2) {
                moodleCourseGroups.firstOrNull()?.let { setOf(it.key) } ?: emptySet()
            } else {
                emptySet()
            },
        )
    }

    // "Collapse" whenever anything is open: expanding groups below the fold looked like a no-op.
    val activeAllExpanded = when (state.gradesTab) {
        GradesTab.USOS -> usosTermGroups.any { it.key in expandedUsosTerms }
        GradesTab.TESTS -> testRootGroups.any { it.rootId in expandedTestRoots }
        GradesTab.MOODLE -> moodleCourseGroups.any { it.key in expandedMoodleCourses }
    }
    val showExpandAllToggle = when (state.gradesTab) {
        GradesTab.USOS -> usosTermGroups.size > 1
        GradesTab.TESTS -> testRootGroups.size > 1
        GradesTab.MOODLE -> moodleCourseGroups.isNotEmpty()
    }

    val toggleExpandAll: () -> Unit = {
        when (state.gradesTab) {
            GradesTab.USOS -> {
                expandedUsosTerms = if (activeAllExpanded) {
                    emptySet()
                } else {
                    usosTermGroups.map { it.key }.toSet()
                }
            }
            GradesTab.TESTS -> {
                expandedTestRoots = if (activeAllExpanded) {
                    emptySet()
                } else {
                    testRootGroups.map { it.rootId }.toSet()
                }
            }
            GradesTab.MOODLE -> {
                expandedMoodleCourses = if (activeAllExpanded) {
                    emptySet()
                } else {
                    moodleCourseGroups.map { it.key }.toSet()
                }
            }
        }
    }

    if (!isWide) {
        fun <T> Set<T>.toggled(item: T): Set<T> = if (item in this) this - item else this + item
        GradesPhoneContent(
            state = state,
            contentBottomPadding = contentBottomPadding,
            usosTermGroups = usosTermGroups,
            testRootGroups = testRootGroups,
            moodleCourseGroups = moodleCourseGroups,
            expandedUsosTerms = expandedUsosTerms,
            expandedTestRoots = expandedTestRoots,
            expandedMoodleCourses = expandedMoodleCourses,
            onToggleUsosTerm = { expandedUsosTerms = expandedUsosTerms.toggled(it) },
            onToggleTestRoot = { expandedTestRoots = expandedTestRoots.toggled(it) },
            onToggleMoodleCourse = { expandedMoodleCourses = expandedMoodleCourses.toggled(it) },
            showExpandAllToggle = showExpandAllToggle,
            activeAllExpanded = activeAllExpanded,
            onToggleExpandAll = toggleExpandAll,
            onSelectTab = onSelectTab,
            onMarkUsosGradesSeen = onMarkUsosGradesSeen,
            onRefresh = onRefresh,
            onStartUsosLogin = onStartUsosLogin,
            onReauthorizeUsosForCrstests = onReauthorizeUsosForCrstests,
            onOpenMoodleLogin = onOpenMoodleLogin,
        )
        return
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
        item {
            GlassHeader(
                eyebrow = "WYNIKI NAUKI",
                title = "Oceny",
                subtitle = when (state.gradesTab) {
                    GradesTab.USOS -> "Oceny końcowe, punkty ECTS i symulator średniej"
                    GradesTab.TESTS -> "Kolokwia, laboratoria i punkty ze sprawdzianów USOS"
                    GradesTab.MOODLE -> "Oceny cząstkowe i końcowe z Moodle"
                },
            ) {
                if (state.gradesTab == GradesTab.USOS && state.newUsosGradesCount > 0) {
                    GlassPill(
                        onClick = onMarkUsosGradesSeen,
                        tint = colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.30f),
                        strongBorder = true,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DoneAll,
                            contentDescription = null,
                            tint = if (colors.isLight) colors.accent else colors.textPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Nowe (${state.newUsosGradesCount})",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = if (colors.isLight) colors.accent else colors.textPrimary,
                            ),
                        )
                    }
                }
                if (isWide && showExpandAllToggle) {
                    ExpandCollapseAllPill(
                        allExpanded = activeAllExpanded,
                        onToggle = toggleExpandAll,
                    )
                }
                if (isWide) {
                    GlassIconButton(
                        icon = Icons.Outlined.Refresh,
                        contentDescription = "Odśwież oceny",
                        onClick = onRefresh,
                        isLoading = state.isSyncing,
                    )
                }
            }
        }

        item {
            if (isWide) {
                SegmentedPillBar(
                    options = GradesTab.entries.map { it to it.label },
                    selected = state.gradesTab,
                    onSelect = onSelectTab,
                    compact = false,
                )
            } else {
                // Phone refreshes via pull-to-refresh. Expand/collapse-all is an icon-only button
                // at the end of the tab row so nothing wraps onto a second line.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SubtleSegmentSwitch(
                        options = GradesTab.entries.map { it to it.label },
                        selected = state.gradesTab,
                        onSelect = onSelectTab,
                    )
                    if (showExpandAllToggle) {
                        GlassIconButton(
                            icon = if (activeAllExpanded) Icons.Outlined.UnfoldLess else Icons.Outlined.UnfoldMore,
                            contentDescription = if (activeAllExpanded) "Zwiń wszystkie" else "Rozwiń wszystkie",
                            onClick = toggleExpandAll,
                            size = 34.dp,
                        )
                    }
                }
            }
        }

        when (state.gradesTab) {
            GradesTab.USOS -> {
                if (state.usosGrades.isEmpty()) {
                    item {
                        if (state.isUsosLoggedIn && state.isSyncing) {
                            SkeletonCardList(count = 4)
                        } else if (!state.isUsosLoggedIn) {
                            GlassEmptyState(
                                icon = Icons.AutoMirrored.Outlined.Login,
                                title = "Połącz z kontem USOS",
                                message = "Zaloguj się do USOS, aby pobrać swoje oceny i otrzymywać powiadomienia o nowych wpisach.",
                                actionLabel = "Zaloguj do USOS",
                                onAction = onStartUsosLogin,
                            )
                        } else {
                            GlassEmptyState(
                                icon = Icons.Outlined.School,
                                title = "Brak ocen w USOS",
                                message = "Nie znaleziono jeszcze ocen dla ostatnich semestrów. Odśwież dane, aby sprawdzić ponownie.",
                                actionLabel = "Odśwież teraz",
                                onAction = onRefresh,
                            )
                        }
                    }
                } else {
                    item {
                        UsosGradesSummaryCard(grades = state.usosGrades)
                    }

                    item {
                        WhatIfSimulatorCard(grades = state.usosGrades)
                    }

                    items(usosTermGroups, key = { "usos_term_${it.key}" }) { group ->
                        val isExpanded = group.key in expandedUsosTerms
                        UsosTermAccordionCard(
                            group = group,
                            isExpanded = isExpanded,
                            onToggle = {
                                expandedUsosTerms = if (isExpanded) {
                                    expandedUsosTerms - group.key
                                } else {
                                    expandedUsosTerms + group.key
                                }
                            },
                        )
                    }
                }
            }

            GradesTab.TESTS -> {
                if (!state.isUsosLoggedIn) {
                    item {
                        GlassEmptyState(
                            icon = Icons.AutoMirrored.Outlined.Login,
                            title = "Połącz z kontem USOS",
                            message = "Zaloguj się do USOS, aby pobierać punkty z kolokwiów, laboratoriów i sprawdzianów.",
                            actionLabel = "Zaloguj do USOS",
                            onAction = onStartUsosLogin,
                        )
                    }
                } else if (state.crstestsScopeMissing) {
                    item {
                        GlassEmptyState(
                            icon = Icons.Outlined.LockOpen,
                            title = "Wymagana zgoda na Sprawdziany USOS",
                            message = "Aby wyświetlać punkty ze sprawdzianów i kolokwiów, odśwież jednorazowo zgodę USOS dla zakresu „crstests”. Twoje lokalne dane zostaną zachowane.",
                            actionLabel = "Odśwież zgodę USOS",
                            onAction = onReauthorizeUsosForCrstests,
                        )
                    }
                } else if (testRootGroups.isEmpty()) {
                    item {
                        if (state.isSyncing) {
                            SkeletonCardList(count = 4)
                        } else {
                            GlassEmptyState(
                                icon = Icons.AutoMirrored.Outlined.Assignment,
                                title = "Brak sprawdzianów w USOS",
                                message = "Twoje przedmioty nie mają jeszcze wpisów w module Sprawdziany USOS. Odśwież, aby sprawdzić ponownie.",
                                actionLabel = "Odśwież teraz",
                                onAction = onRefresh,
                            )
                        }
                    }
                } else {
                    items(testRootGroups, key = { "usos_test_${it.rootId}" }) { group ->
                        val isExpanded = group.rootId in expandedTestRoots
                        UsosTestAccordionCard(
                            group = group,
                            isExpanded = isExpanded,
                            onToggle = {
                                expandedTestRoots = if (isExpanded) {
                                    expandedTestRoots - group.rootId
                                } else {
                                    expandedTestRoots + group.rootId
                                }
                            },
                        )
                    }
                }
            }

            GradesTab.MOODLE -> {
                if (state.moodleGrades.isEmpty()) {
                    item {
                        if (state.moodleInstances.isNotEmpty() && state.isSyncing) {
                            SkeletonCardList(count = 4)
                        } else if (state.moodleInstances.isEmpty()) {
                            GlassEmptyState(
                                icon = Icons.Outlined.School,
                                title = "Brak połączonego Moodle",
                                message = "Dodaj swój wydział (np. platforma.polsl.pl/rau), aby przeglądać oceny z kursów Moodle.",
                                actionLabel = "Dodaj wydział Moodle",
                                onAction = onOpenMoodleLogin,
                            )
                        } else {
                            GlassEmptyState(
                                icon = Icons.Outlined.School,
                                title = "Brak ocen na Moodle",
                                message = "Połączone wydziały nie mają jeszcze opublikowanych ocen w dzienniku.",
                                actionLabel = "Odśwież",
                                onAction = onRefresh,
                            )
                        }
                    }
                } else {
                    items(moodleCourseGroups, key = { "moodle_course_${it.key}" }) { group ->
                        val isExpanded = group.key in expandedMoodleCourses
                        MoodleCourseAccordionCard(
                            group = group,
                            isExpanded = isExpanded,
                            onToggle = {
                                expandedMoodleCourses = if (isExpanded) {
                                    expandedMoodleCourses - group.key
                                } else {
                                    expandedMoodleCourses + group.key
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandCollapseAllPill(
    allExpanded: Boolean,
    onToggle: () -> Unit,
    compact: Boolean = false,
) {
    val colors = LocalPolslColors.current
    GlassPill(
        onClick = onToggle,
        contentPadding = if (compact) {
            PaddingValues(horizontal = 10.dp, vertical = 6.dp)
        } else {
            PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        },
    ) {
        Icon(
            imageVector = if (allExpanded) Icons.Outlined.UnfoldLess else Icons.Outlined.UnfoldMore,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(15.dp),
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = if (allExpanded) "Zwiń wszystkie" else "Rozwiń wszystkie",
            style = MaterialTheme.typography.labelMedium.copy(
                color = colors.textSecondary,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WhatIfSimulatorCard(grades: List<UsosGrade>) {
    val colors = LocalPolslColors.current
    val focusManager = LocalFocusManager.current
    val baseMetrics = remember(grades) { computeGradeMetrics(grades) }

    var expanded by remember { mutableStateOf(false) }
    var rows by remember { mutableStateOf<List<SimulatedGradeRow>>(emptyList()) }
    var draftName by remember { mutableStateOf("") }
    var draftGrade by remember { mutableStateOf(4.5) }
    var draftEcts by remember { mutableStateOf(4) }
    var nextId by remember { mutableStateOf(1) }

    val chevronAngle by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "simulator_chevron",
    )

    val simulatedAvg = remember(grades, baseMetrics, rows) {
        computeSimulatedAverage(grades, baseMetrics, rows)
    }
    val currentText = formatAverage(baseMetrics.average) ?: "—"
    val simulatedText = formatAverage(simulatedAvg) ?: "—"
    val delta = if (baseMetrics.average != null && simulatedAvg != null) {
        simulatedAvg - baseMetrics.average
    } else {
        null
    }

    GlassGroupCard(
        modifier = Modifier.fillMaxWidth(),
        tint = colors.surfaceCard,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .interactiveClick { expanded = !expanded }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = if (expanded) "Zwiń symulator" else "Rozwiń symulator",
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = chevronAngle },
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Outlined.Calculate,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(19.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Symulator średniej („Co jeśli?”)",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                Text(
                    text = if (rows.isEmpty()) {
                        "Dodaj planowane oceny i ECTS, aby sprawdzić wpływ na średnią"
                    } else {
                        "Aktualna: $currentText → Po symulacji: $simulatedText (${formatSignedDelta(delta)})"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (rows.isNotEmpty() && delta != null && delta > 0.004) {
                            colors.accentEmerald
                        } else if (rows.isNotEmpty() && delta != null && delta < -0.004) {
                            colors.accentRose
                        } else {
                            colors.textTertiary
                        },
                    ),
                )
            }
            if (rows.isNotEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
                GlassBadge(
                    text = "${rows.size} sym.",
                    backgroundColor = colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.28f),
                    textColor = if (colors.isLight) colors.accent else colors.textPrimary,
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(animationSpec = tween(200, easing = FastOutSlowInEasing)) + fadeIn(tween(160)),
            exit = shrinkVertically(animationSpec = tween(160, easing = FastOutSlowInEasing)) + fadeOut(tween(110)),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HairlineDivider()

                // Live comparison summary strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.glassSubtleTint)
                        .border(0.75.dp, colors.borderTop, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val deltaColor = when {
                        delta == null || abs(delta) < 0.005 -> colors.textSecondary
                        delta > 0.0 -> colors.accentEmerald
                        else -> colors.accentRose
                    }
                    Text(
                        text = if (rows.isEmpty()) {
                            "Aktualna: $currentText"
                        } else {
                            "Aktualna: $currentText → Po symulacji: $simulatedText"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    if (rows.isNotEmpty() && delta != null) {
                        GlassBadge(
                            text = formatSignedDelta(delta),
                            backgroundColor = deltaColor.copy(alpha = if (colors.isLight) 0.14f else 0.26f),
                            textColor = if (colors.isLight) deltaColor else colors.textPrimary,
                        )
                    }
                }

                GlassTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    label = "Nazwa przedmiotu (opcjonalnie)",
                    placeholder = "np. Projekt zespołowy",
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Ocena",
                        style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SIMULATOR_GRADES.forEach { g ->
                            val selected = draftGrade == g
                            GlassPill(
                                onClick = { draftGrade = g },
                                tint = if (selected) {
                                    colors.accent.copy(alpha = if (colors.isLight) 0.18f else 0.36f)
                                } else {
                                    colors.glassSubtleTint
                                },
                                strongBorder = selected,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = formatGradeOption(g),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = if (selected && colors.isLight) colors.accent else colors.textPrimary,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Waga ECTS:",
                            style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary),
                        )
                        GlassIconButton(
                            icon = Icons.Outlined.Remove,
                            contentDescription = "Zmniejsz ECTS",
                            onClick = { if (draftEcts > 1) draftEcts-- },
                            enabled = draftEcts > 1,
                            size = 30.dp,
                            hazeState = null,
                        )
                        Text(
                            text = "$draftEcts ECTS",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                        GlassIconButton(
                            icon = Icons.Outlined.Add,
                            contentDescription = "Zwiększ ECTS",
                            onClick = { if (draftEcts < 10) draftEcts++ },
                            enabled = draftEcts < 10,
                            size = 30.dp,
                            hazeState = null,
                        )
                    }

                    GlassActionButton(
                        text = "Dodaj",
                        icon = Icons.Outlined.Add,
                        compact = true,
                        accent = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.45f),
                        onClick = {
                            focusManager.clearFocus(force = true)
                            val label = draftName.trim().ifEmpty { "Przedmiot #$nextId" }
                            rows = rows + SimulatedGradeRow(
                                id = nextId++,
                                courseName = label,
                                grade = draftGrade,
                                ects = draftEcts,
                            )
                            draftName = ""
                        },
                    )
                }

                if (rows.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.glassSubtleTint)
                            .border(0.75.dp, colors.borderTop, RoundedCornerShape(14.dp)),
                    ) {
                        rows.forEachIndexed { idx, row ->
                            if (idx > 0) HairlineDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = row.courseName,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                GlassBadge(text = formatGradeOption(row.grade))
                                Spacer(modifier = Modifier.width(6.dp))
                                GlassBadge(text = "${row.ects} ECTS")
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .focusProperties { canFocus = false }
                                        .interactiveClick { rows = rows.filterNot { it.id == row.id } },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Usuń wiersz",
                                        tint = colors.accentRose,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        GlassPill(
                            onClick = { rows = emptyList() },
                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "Wyczyść symulację",
                                style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UsosTermAccordionCard(
    group: UsosTermGradeGroup,
    isExpanded: Boolean,
    onToggle: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val newInTerm = group.grades.count { it.isNew }
    val chevronAngle by animateFloatAsState(
        targetValue = if (isExpanded) 90f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "usos_term_chevron",
    )

    GlassGroupCard(
        modifier = Modifier.fillMaxWidth(),
        tint = colors.surfaceCard,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .interactiveClick(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = if (isExpanded) "Zwiń semestr" else "Rozwiń semestr",
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = chevronAngle },
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.label,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formatPolishGradesCount(group.grades.size),
                    style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (newInTerm > 0) {
                    GlassBadge(
                        text = "$newInTerm nowe",
                        backgroundColor = colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.30f),
                        textColor = if (colors.isLight) colors.accent else colors.textPrimary,
                    )
                }
                if (group.ectsTotal > 0.0) {
                    GlassBadge(text = "${formatEcts(group.ectsTotal)} ECTS")
                }
                group.averageDisplay?.let { avg ->
                    GlassBadge(
                        text = if (group.isWeighted) "Śr. waż. $avg" else "Śr. $avg",
                        backgroundColor = colors.accentEmerald.copy(alpha = if (colors.isLight) 0.14f else 0.24f),
                        textColor = if (colors.isLight) colors.accentEmerald else colors.textPrimary,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(animationSpec = tween(200, easing = FastOutSlowInEasing)) + fadeIn(tween(160)),
            exit = shrinkVertically(animationSpec = tween(160, easing = FastOutSlowInEasing)) + fadeOut(tween(110)),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                group.grades.forEach { grade ->
                    HairlineDivider()
                    UsosGradeFlatRow(grade = grade)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UsosGradeFlatRow(grade: UsosGrade) {
    val colors = LocalPolslColors.current
    val gradeAccent = when (grade.passes) {
        true -> colors.accentEmerald
        false -> colors.accentRose
        null -> colors.accentBlue
    }
    val badgeBg = gradeAccent.copy(alpha = if (colors.isLight) 0.14f else 0.24f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (grade.isNew) Modifier.background(colors.accent.copy(alpha = 0.06f)) else Modifier)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 56.dp, height = 48.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(badgeBg),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = grade.valueSymbol,
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = if (colors.isLight) gradeAccent else colors.textPrimary,
                    fontSize = if (grade.valueSymbol.length > 3) 15.sp else 20.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            val hasEcts = (grade.ects ?: 0.0) > 0.0
            if (grade.isNew || grade.examSessionNumber != null || hasEcts) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (grade.isNew) {
                        GlassBadge(
                            text = "NOWA",
                            backgroundColor = colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.32f),
                            textColor = if (colors.isLight) colors.accent else colors.textPrimary,
                        )
                    }
                    grade.examSessionNumber?.let { session ->
                        GlassBadge(text = "Termin $session")
                    }
                    if (hasEcts) {
                        GlassBadge(text = "${formatEcts(grade.ects!!)} ECTS")
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
            Text(
                text = grade.courseName,
                style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            grade.valueDescription?.takeIf { it.isNotBlank() }?.let { desc ->
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            grade.comment?.takeIf { it.isNotBlank() }?.let { comment ->
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = comment,
                    style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary),
                )
            }
            grade.dateModified?.takeIf { it.isNotBlank() }?.let { dateMod ->
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Zmodyfikowano: $dateMod",
                    style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UsosTestAccordionCard(
    group: UsosTestRootGroup,
    isExpanded: Boolean,
    onToggle: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val chevronAngle by animateFloatAsState(
        targetValue = if (isExpanded) 90f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "usos_test_chevron",
    )

    GlassGroupCard(
        modifier = Modifier.fillMaxWidth(),
        tint = colors.surfaceCard,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .interactiveClick(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = if (isExpanded) "Zwiń sprawdzian" else "Rozwiń sprawdzian",
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = chevronAngle },
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.courseName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    GlassBadge(text = group.termLabel)
                    if (group.rootNode != null && group.rootNode.name != group.courseName) {
                        Text(
                            text = group.rootNode.name,
                            style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.CenterVertically),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                formatPointsPill(group.earnedPoints, group.maxPoints)?.let { pts ->
                    GlassBadge(
                        text = pts,
                        backgroundColor = colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.28f),
                        textColor = if (colors.isLight) colors.accent else colors.textPrimary,
                    )
                }
                group.gradeSymbol?.let { sym ->
                    GlassBadge(
                        text = sym,
                        backgroundColor = colors.accentEmerald.copy(alpha = if (colors.isLight) 0.14f else 0.26f),
                        textColor = if (colors.isLight) colors.accentEmerald else colors.textPrimary,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(animationSpec = tween(200, easing = FastOutSlowInEasing)) + fadeIn(tween(160)),
            exit = shrinkVertically(animationSpec = tween(160, easing = FastOutSlowInEasing)) + fadeOut(tween(110)),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (group.items.isEmpty()) {
                    HairlineDivider()
                    Text(
                        text = "Brak szczegółowych pozycji w tym sprawdzianie.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                } else {
                    group.items.forEach { item ->
                        HairlineDivider(startIndent = (16 + item.depth * 14).dp)
                        UsosTestNodeRow(item = item)
                    }
                }
            }
        }
    }
}

@Composable
private fun UsosTestNodeRow(item: IndentedTestNode) {
    val colors = LocalPolslColors.current
    val node = item.node
    val isFolder = node.nodeType == "folder"
    val startPad = (16 + item.depth.coerceIn(0, 4) * 14).dp
    val maxPts = node.maxPoints?.takeIf { it > 0.0 }
    val earnedPts = node.points
    val ratio = if (earnedPts != null && maxPts != null) {
        (earnedPts / maxPts).toFloat().coerceIn(0f, 1f)
    } else {
        null
    }
    val pct = ratio?.let { (it * 100f).roundToInt().coerceIn(0, 999) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isFolder) Modifier.background(colors.glassSubtleTint) else Modifier)
            .padding(start = startPad, end = 16.dp, top = 11.dp, bottom = 11.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isFolder) {
                    Icon(
                        imageVector = Icons.Outlined.FolderOpen,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = node.name,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = colors.textPrimary,
                        fontWeight = if (isFolder) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                formatPointsPill(earnedPts, node.maxPoints)?.let { pts ->
                    GlassBadge(
                        text = if (pct != null) "$pts · $pct%" else pts,
                        backgroundColor = if (isFolder) colors.glassSubtleTint else colors.accent.copy(alpha = if (colors.isLight) 0.12f else 0.24f),
                        textColor = if (!isFolder && colors.isLight) colors.accent else colors.textPrimary,
                    )
                }
                node.gradeSymbol?.takeIf { it.isNotBlank() }?.let { sym ->
                    GlassBadge(
                        text = sym,
                        backgroundColor = colors.accentEmerald.copy(alpha = if (colors.isLight) 0.14f else 0.26f),
                        textColor = if (colors.isLight) colors.accentEmerald else colors.textPrimary,
                    )
                }
            }
        }

        if (ratio != null) {
            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape),
                color = when {
                    ratio >= 0.5f -> colors.accentEmerald
                    else -> colors.accentAmber
                },
                trackColor = colors.divider,
            )
        }

        node.comment?.takeIf { it.isNotBlank() }?.let { comment ->
            Text(
                text = comment,
                style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
            )
        }

        node.lastChanged?.takeIf { it.isNotBlank() }?.let { changed ->
            Text(
                text = "Zmieniono: $changed",
                style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoodleCourseAccordionCard(
    group: MoodleCourseGradeGroup,
    isExpanded: Boolean,
    onToggle: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val chevronAngle by animateFloatAsState(
        targetValue = if (isExpanded) 90f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "moodle_course_chevron",
    )
    GlassGroupCard(
        modifier = Modifier.fillMaxWidth(),
        tint = colors.surfaceCard,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .interactiveClick(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = if (isExpanded) "Zwiń kurs" else "Rozwiń kurs",
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = chevronAngle },
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.courseName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    GlassBadge(
                        text = group.instanceSlug,
                        backgroundColor = colors.accentCoral.copy(alpha = if (colors.isLight) 0.14f else 0.26f),
                        textColor = if (colors.isLight) colors.accentCoral else colors.textPrimary,
                    )
                    Text(
                        text = formatPolishItemsCount(group.items.size),
                        style = MaterialTheme.typography.labelMedium.copy(color = colors.textTertiary),
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
            }
            group.totalDisplay?.let { total ->
                Spacer(modifier = Modifier.width(10.dp))
                GlassBadge(
                    text = total,
                    backgroundColor = colors.accentEmerald.copy(alpha = if (colors.isLight) 0.14f else 0.26f),
                    textColor = if (colors.isLight) colors.accentEmerald else colors.textPrimary,
                )
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(animationSpec = tween(200, easing = FastOutSlowInEasing)) + fadeIn(tween(160)),
            exit = shrinkVertically(animationSpec = tween(160, easing = FastOutSlowInEasing)) + fadeOut(tween(110)),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                group.items.forEach { grade ->
                    HairlineDivider()
                    MoodleGradeFlatRow(grade = grade)
                }
            }
        }
    }
}

@Composable
private fun MoodleGradeFlatRow(grade: MoodleGrade) {
    val colors = LocalPolslColors.current
    val gradeDisplay = formatMoodleGradeDisplay(grade)
    val isTotal = isMoodleCourseTotalRow(grade.itemName)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isTotal) Modifier.background(colors.glassSubtleTint) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = grade.itemName.ifBlank { "Suma w kursie" },
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = colors.textPrimary,
                    fontWeight = if (isTotal) FontWeight.SemiBold else FontWeight.Medium,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            grade.feedback?.takeIf { it.isNotBlank() }?.let { feedback ->
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = feedback,
                    style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(horizontalAlignment = Alignment.End) {
            GlassBadge(
                text = gradeDisplay,
                backgroundColor = if (isTotal) {
                    colors.accentEmerald.copy(alpha = if (colors.isLight) 0.14f else 0.28f)
                } else {
                    colors.accentCoral.copy(alpha = if (colors.isLight) 0.14f else 0.28f)
                },
                textColor = if (colors.isLight) {
                    if (isTotal) colors.accentEmerald else colors.accentCoral
                } else {
                    colors.textPrimary
                },
            )
            grade.percentage?.takeIf { it.isNotBlank() }?.let { pct ->
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = pct,
                    style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary),
                )
            }
        }
    }
}

@Composable
private fun UsosGradesSummaryCard(grades: List<UsosGrade>) {
    val colors = LocalPolslColors.current
    val passedCount = grades.count { it.passes == true }
    val metrics = remember(grades) { computeGradeMetrics(grades) }
    val avgFormatted = formatAverage(metrics.average) ?: "—"
    val ectsFormatted = if (metrics.totalEcts > 0.0) formatEcts(metrics.totalEcts) else "—"

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        tint = colors.surfaceElevated,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatColumn(
                value = avgFormatted,
                label = if (metrics.isWeighted) "Średnia ważona" else "Średnia",
            )
            StatColumn(value = ectsFormatted, label = "Suma ECTS")
            StatColumn(value = passedCount.toString(), label = "Zaliczonych")
            StatColumn(value = grades.size.toString(), label = "Wszystkich")
        }
        if (!metrics.isWeighted && metrics.average != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Średnia arytmetyczna — wagi ECTS pojawią się po odświeżeniu ocen z USOS.",
                style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
            )
        }
    }
}

@Composable
private fun StatColumn(value: String, label: String) {
    val colors = LocalPolslColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary),
        )
    }
}

private val SIMULATOR_GRADES: List<Double> = listOf(2.0, 3.0, 3.5, 4.0, 4.5, 5.0)

internal fun parseNumericGrade(symbol: String): Double? =
    symbol.replace(',', '.').toDoubleOrNull()?.takeIf { it in 2.0..5.5 }

internal fun computeGradeMetrics(grades: List<UsosGrade>): GradeAverageMetrics {
    val weightedItems = grades.mapNotNull { g ->
        val numeric = parseNumericGrade(g.valueSymbol)
        val ects = g.ects?.takeIf { it > 0.0 }
        if (numeric != null && ects != null) numeric to ects else null
    }
    val earnedEcts = grades
        .filter { it.passes == true }
        .mapNotNull { it.ects?.takeIf { e -> e > 0.0 } }
        .sum()
    val fallbackAllEcts = grades
        .filter { it.passes != false }
        .mapNotNull { it.ects?.takeIf { e -> e > 0.0 } }
        .sum()
    val displayEcts = if (earnedEcts > 0.0) earnedEcts else fallbackAllEcts

    return if (weightedItems.isNotEmpty()) {
        val numerator = weightedItems.sumOf { it.first * it.second }
        val denominator = weightedItems.sumOf { it.second }
        GradeAverageMetrics(
            average = numerator / denominator,
            isWeighted = true,
            totalEcts = displayEcts,
            weightedEctsDenominator = denominator,
            weightedNumerator = numerator,
        )
    } else {
        val numeric = grades.mapNotNull { parseNumericGrade(it.valueSymbol) }
        GradeAverageMetrics(
            average = if (numeric.isEmpty()) null else numeric.average(),
            isWeighted = false,
            totalEcts = displayEcts,
            weightedEctsDenominator = 0.0,
            weightedNumerator = 0.0,
        )
    }
}

private fun computeSimulatedAverage(
    grades: List<UsosGrade>,
    baseMetrics: GradeAverageMetrics,
    rows: List<SimulatedGradeRow>,
): Double? {
    if (rows.isEmpty()) return baseMetrics.average
    if (baseMetrics.isWeighted) {
        val simNumerator = rows.sumOf { it.grade * it.ects }
        val simDenominator = rows.sumOf { it.ects.toDouble() }
        val totalDen = baseMetrics.weightedEctsDenominator + simDenominator
        return if (totalDen > 0.0) (baseMetrics.weightedNumerator + simNumerator) / totalDen else null
    }
    val existingNumeric = grades.mapNotNull { parseNumericGrade(it.valueSymbol) }
    if (existingNumeric.isEmpty()) {
        val simDen = rows.sumOf { it.ects.toDouble() }
        return if (simDen > 0.0) rows.sumOf { it.grade * it.ects } / simDen else null
    }
    val combined = existingNumeric + rows.map { it.grade }
    return combined.average()
}

internal fun formatAverage(value: Double?): String? {
    if (value == null || !value.isFinite()) return null
    val hundredths = ((value * 100.0) + 0.5).toInt()
    return "${hundredths / 100}.${(hundredths % 100).toString().padStart(2, '0')}"
}

private fun formatSignedDelta(delta: Double?): String {
    if (delta == null || !delta.isFinite()) return "0.00"
    val rounded = ((abs(delta) * 100.0) + 0.5).toInt()
    if (rounded == 0) return "0.00"
    val sign = if (delta > 0) "+" else "-"
    return "$sign${rounded / 100}.${(rounded % 100).toString().padStart(2, '0')}"
}

private fun formatGradeOption(grade: Double): String {
    val tenths = (grade * 10.0).roundToInt()
    return "${tenths / 10}.${tenths % 10}"
}

internal fun formatEcts(ects: Double): String {
    val tenths = (ects * 10.0).roundToInt()
    return if (tenths % 10 == 0) {
        (tenths / 10).toString()
    } else {
        "${tenths / 10}.${tenths % 10}"
    }
}

internal fun formatNumberCompact(value: Double): String {
    val hundredths = (value * 100.0).roundToInt()
    return when {
        hundredths % 100 == 0 -> (hundredths / 100).toString()
        hundredths % 10 == 0 -> "${hundredths / 100}.${(hundredths % 100) / 10}"
        else -> "${hundredths / 100}.${(hundredths % 100).toString().padStart(2, '0')}"
    }
}

internal fun formatPointsPill(earned: Double?, max: Double?): String? = when {
    earned != null && max != null -> "${formatNumberCompact(earned)} / ${formatNumberCompact(max)} pkt"
    earned != null -> "${formatNumberCompact(earned)} pkt"
    max != null -> "0 / ${formatNumberCompact(max)} pkt"
    else -> null
}

private fun buildUsosTestGroups(nodes: List<UsosTestNode>): List<UsosTestRootGroup> {
    if (nodes.isEmpty()) return emptyList()
    return nodes
        .groupBy { it.rootId }
        .map { (rootId, groupNodes) ->
            val rootNode = groupNodes.firstOrNull { it.id == rootId || it.nodeType == "root" }
            val sample = rootNode ?: groupNodes.first()
            val nonRootNodes = groupNodes.filter { it.id != rootId && it.nodeType != "root" }
            val byParent = nonRootNodes.groupBy { node ->
                val pid = node.parentId
                if (pid.isNullOrBlank() || pid == rootId || groupNodes.none { it.id == pid }) {
                    rootId
                } else {
                    pid
                }
            }
            val ordered = mutableListOf<IndentedTestNode>()
            val visited = HashSet<String>()

            fun walk(parentId: String, depth: Int) {
                val children = byParent[parentId].orEmpty()
                    .sortedWith(compareBy<UsosTestNode> { it.nodeOrder }.thenBy { it.name })
                for (child in children) {
                    if (!visited.add(child.id)) continue
                    ordered += IndentedTestNode(node = child, depth = depth)
                    walk(child.id, depth + 1)
                }
            }
            walk(rootId, 0)
            for (orphan in nonRootNodes.sortedBy { it.nodeOrder }) {
                if (visited.add(orphan.id)) {
                    ordered += IndentedTestNode(node = orphan, depth = 0)
                }
            }

            val leafTasks = nonRootNodes.filter { it.nodeType != "folder" }
            val summedEarned = leafTasks.mapNotNull { it.points }.takeIf { it.isNotEmpty() }?.sum()
            val summedMax = leafTasks.mapNotNull { it.maxPoints }.takeIf { it.isNotEmpty() }?.sum()

            UsosTestRootGroup(
                rootId = rootId,
                courseName = sample.courseName,
                termLabel = sample.termName ?: sample.termId,
                rootNode = rootNode,
                items = ordered,
                earnedPoints = rootNode?.points ?: summedEarned,
                maxPoints = rootNode?.maxPoints ?: summedMax,
                gradeSymbol = rootNode?.gradeSymbol,
            )
        }
        .sortedWith(compareByDescending<UsosTestRootGroup> { it.termLabel }.thenBy { it.courseName })
}

internal fun isMoodleCourseTotalRow(itemName: String): Boolean {
    val norm = itemName.trim().lowercase()
    return norm.isEmpty() ||
        norm == "ocena końcowa" ||
        norm == "suma w kursie" ||
        norm == "course total"
}

internal fun formatMoodleGradeDisplay(grade: MoodleGrade): String =
    grade.gradeFormatted?.takeIf { it.isNotBlank() }
        ?: if (grade.gradeRaw != null && grade.gradeMax != null) {
            "${grade.gradeRaw}/${grade.gradeMax}"
        } else {
            "—"
        }

internal fun formatPolishItemsCount(count: Int): String = when {
    count == 1 -> "1 pozycja"
    count % 10 in 2..4 && count % 100 !in 12..14 -> "$count pozycje"
    else -> "$count pozycji"
}

internal fun formatPolishGradesCount(count: Int): String = when {
    count == 1 -> "1 ocena"
    count % 10 in 2..4 && count % 100 !in 12..14 -> "$count oceny"
    else -> "$count ocen"
}
