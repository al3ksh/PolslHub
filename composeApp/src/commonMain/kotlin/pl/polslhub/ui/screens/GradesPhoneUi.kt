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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.polslhub.model.MoodleGrade
import pl.polslhub.model.UsosGrade
import pl.polslhub.ui.GradesTab
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.components.GlassEmptyState
import pl.polslhub.ui.components.LargeTitleHeader
import pl.polslhub.ui.components.LongPressAction
import pl.polslhub.ui.components.LongPressMenuBox
import pl.polslhub.ui.components.ProminentCard
import pl.polslhub.ui.components.SegmentedPillBar
import pl.polslhub.ui.components.SkeletonCardList
import pl.polslhub.ui.components.TypeTag
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.components.lightRow
import pl.polslhub.ui.theme.LocalPolslColors
import kotlin.math.roundToInt

private val TNUM = "tnum"

/** Polish decimal comma for display ("4.21" -> "4,21"). */
private fun String.pl(): String = replace('.', ',')

private val EnterAnim = expandVertically(tween(200, easing = FastOutSlowInEasing)) + fadeIn(tween(160))
private val ExitAnim = shrinkVertically(tween(160, easing = FastOutSlowInEasing)) + fadeOut(tween(110))

/** Phone layout of the Oceny screen (redesign phase 2). Expansion state is owned by [GradesScreen]. */
@Composable
internal fun GradesPhoneContent(
    state: PolslHubUiState,
    contentBottomPadding: PaddingValues,
    usosTermGroups: List<UsosTermGradeGroup>,
    testRootGroups: List<UsosTestRootGroup>,
    moodleCourseGroups: List<MoodleCourseGradeGroup>,
    expandedUsosTerms: Set<String>,
    expandedTestRoots: Set<String>,
    expandedMoodleCourses: Set<String>,
    onToggleUsosTerm: (String) -> Unit,
    onToggleTestRoot: (String) -> Unit,
    onToggleMoodleCourse: (String) -> Unit,
    showExpandAllToggle: Boolean,
    activeAllExpanded: Boolean,
    onToggleExpandAll: () -> Unit,
    onSelectTab: (GradesTab) -> Unit,
    onMarkUsosGradesSeen: () -> Unit,
    onRefresh: () -> Unit,
    onStartUsosLogin: () -> Unit,
    onReauthorizeUsosForCrstests: () -> Unit,
    onOpenMoodleLogin: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val listState = rememberLazyListState()
    val usosMetrics = remember(state.usosGrades) { computeGradeMetrics(state.usosGrades) }

    val subtitle = when (state.gradesTab) {
        GradesTab.USOS -> {
            val avg = formatAverage(usosMetrics.average)?.pl()
            val ects = if (usosMetrics.totalEcts > 0.0) "${formatEcts(usosMetrics.totalEcts).pl()} ECTS" else null
            listOfNotNull(avg?.let { "średnia $it" }, ects).joinToString(" · ")
                .ifEmpty { "Oceny końcowe z USOS" }
        }
        GradesTab.TESTS -> if (testRootGroups.isEmpty()) "Kolokwia i laboratoria" else
            "${testRootGroups.size} ${if (testRootGroups.size == 1) "przedmiot" else "przedmiotów"} ze sprawdzianami"
        GradesTab.MOODLE -> if (moodleCourseGroups.isEmpty()) "Oceny z kursów" else
            "${moodleCourseGroups.size} ${if (moodleCourseGroups.size == 1) "kurs" else "kursów"} w dzienniku"
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = contentBottomPadding.calculateBottomPadding() + 18.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item(key = "header") {
            LargeTitleHeader(
                eyebrow = "USOS · MOODLE",
                title = "Oceny",
                subtitle = subtitle,
                modifier = Modifier.padding(horizontal = 2.dp),
                collapse = {
                    if (listState.firstVisibleItemIndex > 0) 1f
                    else (listState.firstVisibleItemScrollOffset / 120f).coerceIn(0f, 1f)
                },
            )
        }

        item(key = "tabs") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SegmentedPillBar(
                    options = GradesTab.entries.map { it to it.label },
                    selected = state.gradesTab,
                    onSelect = onSelectTab,
                    compact = true,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.gradesTab == GradesTab.USOS && state.newUsosGradesCount > 0) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.accent.copy(alpha = if (colors.isLight) 0.12f else 0.22f))
                                .interactiveClick(onClick = onMarkUsosGradesSeen)
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.DoneAll,
                                contentDescription = "Oznacz jako przeczytane",
                                tint = colors.accent,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                "${state.newUsosGradesCount}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = colors.accent,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = TNUM,
                                ),
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    if (showExpandAllToggle) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .interactiveClick(onClick = onToggleExpandAll),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (activeAllExpanded) Icons.Outlined.UnfoldLess else Icons.Outlined.UnfoldMore,
                                contentDescription = if (activeAllExpanded) "Zwiń wszystkie" else "Rozwiń wszystkie",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }
            }
        }

        when (state.gradesTab) {
            GradesTab.USOS -> {
                if (state.usosGrades.isEmpty()) {
                    item(key = "usos_empty") {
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
                    item(key = "usos_summary") {
                        GradesPhoneSummary(grades = state.usosGrades, metrics = usosMetrics)
                    }
                    item(key = "usos_sim") {
                        Box(Modifier.padding(top = 12.dp, bottom = 6.dp)) {
                            WhatIfSimulatorCard(grades = state.usosGrades)
                        }
                    }
                    items(usosTermGroups, key = { "usos_term_${it.key}" }) { group ->
                        UsosTermSection(
                            group = group,
                            isExpanded = group.key in expandedUsosTerms,
                            onToggle = { onToggleUsosTerm(group.key) },
                        )
                    }
                }
            }

            GradesTab.TESTS -> {
                if (!state.isUsosLoggedIn) {
                    item(key = "tests_login") {
                        GlassEmptyState(
                            icon = Icons.AutoMirrored.Outlined.Login,
                            title = "Połącz z kontem USOS",
                            message = "Zaloguj się do USOS, aby pobierać punkty z kolokwiów, laboratoriów i sprawdzianów.",
                            actionLabel = "Zaloguj do USOS",
                            onAction = onStartUsosLogin,
                        )
                    }
                } else if (state.crstestsScopeMissing) {
                    item(key = "tests_scope") {
                        GlassEmptyState(
                            icon = Icons.Outlined.LockOpen,
                            title = "Wymagana zgoda na Sprawdziany USOS",
                            message = "Aby wyświetlać punkty ze sprawdzianów i kolokwiów, odśwież jednorazowo zgodę USOS dla zakresu „crstests”. Twoje lokalne dane zostaną zachowane.",
                            actionLabel = "Odśwież zgodę USOS",
                            onAction = onReauthorizeUsosForCrstests,
                        )
                    }
                } else if (testRootGroups.isEmpty()) {
                    item(key = "tests_empty") {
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
                        TestRootSection(
                            group = group,
                            isExpanded = group.rootId in expandedTestRoots,
                            onToggle = { onToggleTestRoot(group.rootId) },
                        )
                    }
                }
            }

            GradesTab.MOODLE -> {
                if (state.moodleGrades.isEmpty()) {
                    item(key = "moodle_empty") {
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
                        MoodleCourseSection(
                            group = group,
                            isExpanded = group.key in expandedMoodleCourses,
                            onToggle = { onToggleMoodleCourse(group.key) },
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Summary (the one prominent element)
// ---------------------------------------------------------------------------------------------

@Composable
private fun GradesPhoneSummary(grades: List<UsosGrade>, metrics: GradeAverageMetrics) {
    val colors = LocalPolslColors.current
    val passed = grades.count { it.passes == true }
    val latest = remember(grades) {
        grades.firstOrNull { it.isNew } ?: grades.filter { !it.dateModified.isNullOrBlank() }
            .maxByOrNull { it.dateModified.orEmpty() }
    }
    ProminentCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (metrics.isWeighted) "ŚREDNIA WAŻONA" else "ŚREDNIA",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = colors.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                        ),
                    )
                    Text(
                        text = formatAverage(metrics.average)?.pl() ?: "—",
                        style = MaterialTheme.typography.displaySmall.copy(
                            color = colors.textPrimary,
                            fontSize = 44.sp,
                            lineHeight = 48.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = TNUM,
                        ),
                    )
                }
                SummaryStat(
                    value = if (metrics.totalEcts > 0.0) formatEcts(metrics.totalEcts).pl() else "—",
                    label = "ECTS",
                )
                Spacer(Modifier.width(22.dp))
                SummaryStat(value = "$passed/${grades.size}", label = "ZALICZONE")
            }
            if (latest != null) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (latest.isNew) "NOWA" else "OSTATNIA",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = colors.accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                        ),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = latest.valueSymbol.pl(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = gradeColor(latest.valueSymbol, latest.passes),
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TNUM,
                        ),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = latest.courseName,
                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryStat(value: String, label: String) {
    val colors = LocalPolslColors.current
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = colors.textSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            ),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = TNUM,
            ),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Shared pieces
// ---------------------------------------------------------------------------------------------

/** Fail -> red, top grades -> accent, rest neutral. */
@Composable
private fun gradeColor(symbol: String, passes: Boolean?): Color {
    val colors = LocalPolslColors.current
    val n = parseNumericGrade(symbol)
    return when {
        passes == false || (n != null && n <= 2.0) -> colors.accentRose
        n != null && n >= 4.5 -> colors.accent
        else -> colors.textPrimary
    }
}

@Composable
private fun ChevronToggle(expanded: Boolean, label: String) {
    val colors = LocalPolslColors.current
    val angle by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = tween(180),
        label = label,
    )
    Icon(
        imageVector = Icons.Outlined.ChevronRight,
        contentDescription = null,
        tint = colors.textTertiary,
        modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = angle },
    )
}

@Composable
private fun SectionHeaderRow(
    expanded: Boolean,
    chevronLabel: String,
    actions: List<LongPressAction>,
    onToggle: () -> Unit,
    content: @Composable (Modifier) -> Unit,
    trailing: @Composable () -> Unit,
) {
    LongPressMenuBox(
        actions = actions,
        onClick = onToggle,
        modifier = Modifier.fillMaxWidth(),
        shape = RectangleShape,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChevronToggle(expanded, chevronLabel)
            Spacer(Modifier.width(8.dp))
            content(Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

@Composable
private fun toggleAction(expanded: Boolean, onToggle: () -> Unit) = LongPressAction(
    label = if (expanded) "Zwiń" else "Rozwiń",
    icon = if (expanded) Icons.Outlined.UnfoldLess else Icons.Outlined.UnfoldMore,
    onClick = onToggle,
)

@Composable
private fun copyAction(label: String, text: String): LongPressAction {
    val clipboard = LocalClipboardManager.current
    return LongPressAction(
        label = label,
        icon = Icons.Outlined.ContentCopy,
        onClick = { clipboard.setText(AnnotatedString(text)) },
    )
}

@Composable
private fun SectionBody(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(visible = visible, enter = EnterAnim, exit = ExitAnim) {
        Column(modifier = Modifier.fillMaxWidth()) { content() }
    }
}

// ---------------------------------------------------------------------------------------------
// USOS
// ---------------------------------------------------------------------------------------------

@Composable
private fun UsosTermSection(group: UsosTermGradeGroup, isExpanded: Boolean, onToggle: () -> Unit) {
    val colors = LocalPolslColors.current
    val newCount = group.grades.count { it.isNew }
    val avg = group.averageDisplay?.pl()
    val actions = listOfNotNull(
        toggleAction(isExpanded, onToggle),
        avg?.let { copyAction("Kopiuj średnią", "${group.label}: $it") },
    )
    Column(modifier = Modifier.fillMaxWidth().lightRow(hairline = true)) {
        SectionHeaderRow(
            expanded = isExpanded,
            chevronLabel = "usos_term_chevron",
            actions = actions,
            onToggle = onToggle,
            content = { mod ->
                Column(modifier = mod) {
                    Text(
                        text = group.label,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = buildList {
                        add(formatPolishGradesCount(group.grades.size))
                        if (group.ectsTotal > 0.0) add("${formatEcts(group.ectsTotal).pl()} ECTS")
                    }.joinToString(" · ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colors.textTertiary,
                            fontFeatureSettings = TNUM,
                        ),
                    )
                }
            },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (newCount > 0) {
                        TypeTag("$newCount nowe", colors.accent)
                        Spacer(Modifier.width(8.dp))
                    }
                    if (avg != null) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = avg,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = TNUM,
                                ),
                            )
                            Text(
                                text = if (group.isWeighted) "śr. waż." else "śr.",
                                style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
                            )
                        }
                    }
                }
            },
        )
        SectionBody(isExpanded) {
            group.grades.forEachIndexed { idx, grade ->
                UsosGradeRow(grade = grade, hairline = idx < group.grades.lastIndex)
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun UsosGradeRow(grade: UsosGrade, hairline: Boolean) {
    val colors = LocalPolslColors.current
    val actions = listOf(
        copyAction("Kopiuj ocenę", "${grade.courseName}: ${grade.valueSymbol}"),
        copyAction("Kopiuj przedmiot", grade.courseName),
    )
    LongPressMenuBox(
        actions = actions,
        onClick = {},
        modifier = Modifier.fillMaxWidth().padding(start = 26.dp).lightRow(hairline),
        shape = RectangleShape,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (grade.isNew) Modifier.background(colors.accent.copy(alpha = 0.06f)) else Modifier)
                .padding(horizontal = 2.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = grade.valueSymbol.pl(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleLarge.copy(
                    color = gradeColor(grade.valueSymbol, grade.passes),
                    fontSize = if (grade.valueSymbol.length > 3) 14.sp else 21.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = TNUM,
                ),
                maxLines = 1,
                modifier = Modifier.width(48.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = grade.courseName,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = buildList {
                    grade.examSessionNumber?.let { add("termin $it") }
                    if ((grade.ects ?: 0.0) > 0.0) add("${formatEcts(grade.ects!!).pl()} ECTS")
                    grade.valueDescription?.takeIf { it.isNotBlank() }?.let { add(it) }
                }.joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colors.textSecondary,
                            fontFeatureSettings = TNUM,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                grade.comment?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textTertiary),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (grade.isNew) {
                Spacer(Modifier.width(8.dp))
                TypeTag("NOWA", colors.accent)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// USOS tests (kolokwia)
// ---------------------------------------------------------------------------------------------

@Composable
private fun TestRootSection(group: UsosTestRootGroup, isExpanded: Boolean, onToggle: () -> Unit) {
    val colors = LocalPolslColors.current
    val points = formatPointsPill(group.earnedPoints, group.maxPoints)?.pl()
    val actions = listOfNotNull(
        toggleAction(isExpanded, onToggle),
        points?.let { copyAction("Kopiuj punkty", "${group.courseName}: $it") },
    )
    Column(modifier = Modifier.fillMaxWidth().lightRow(hairline = true)) {
        SectionHeaderRow(
            expanded = isExpanded,
            chevronLabel = "usos_test_chevron",
            actions = actions,
            onToggle = onToggle,
            content = { mod ->
                Column(modifier = mod) {
                    Text(
                        text = group.courseName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = group.termLabel,
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textTertiary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (points != null) {
                        Text(
                            text = points,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = TNUM,
                            ),
                        )
                    }
                    group.gradeSymbol?.let { sym ->
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = sym.pl(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = gradeColor(sym, null),
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TNUM,
                            ),
                        )
                    }
                }
            },
        )
        SectionBody(isExpanded) {
            if (group.items.isEmpty()) {
                Text(
                    text = "Brak szczegółowych pozycji w tym sprawdzianie.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                    modifier = Modifier.padding(start = 28.dp, bottom = 12.dp),
                )
            } else {
                group.items.forEachIndexed { idx, item ->
                    TestNodeRow(item = item, hairline = idx < group.items.lastIndex)
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun TestNodeRow(item: IndentedTestNode, hairline: Boolean) {
    val colors = LocalPolslColors.current
    val node = item.node
    val isFolder = node.nodeType == "folder"
    val maxPts = node.maxPoints?.takeIf { it > 0.0 }
    val ratio = if (node.points != null && maxPts != null) {
        (node.points!! / maxPts).toFloat().coerceIn(0f, 1f)
    } else null
    val points = formatPointsPill(node.points, node.maxPoints)?.pl()
    val actions = listOfNotNull(
        copyAction("Kopiuj nazwę", node.name),
        points?.let { copyAction("Kopiuj punkty", "${node.name}: $it") },
    )
    LongPressMenuBox(
        actions = actions,
        onClick = {},
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (26 + item.depth.coerceIn(0, 4) * 14).dp)
            .lightRow(hairline),
        shape = RectangleShape,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    if (isFolder) {
                        Icon(
                            Icons.Outlined.FolderOpen,
                            contentDescription = null,
                            tint = colors.textTertiary,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(7.dp))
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
                Spacer(Modifier.width(10.dp))
                if (points != null) {
                    Text(
                        text = points.removeSuffix(" pkt") + if (ratio != null) " · ${(ratio * 100f).roundToInt()}%" else "",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = colors.textSecondary,
                            fontFeatureSettings = TNUM,
                        ),
                    )
                }
                node.gradeSymbol?.takeIf { it.isNotBlank() }?.let { sym ->
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = sym.pl(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = gradeColor(sym, null),
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TNUM,
                        ),
                    )
                }
            }
            if (ratio != null) {
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                    color = if (ratio >= 0.5f) colors.accent else colors.textTertiary,
                    trackColor = colors.divider,
                )
            }
            node.comment?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary))
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Moodle
// ---------------------------------------------------------------------------------------------

@Composable
private fun MoodleCourseSection(group: MoodleCourseGradeGroup, isExpanded: Boolean, onToggle: () -> Unit) {
    val colors = LocalPolslColors.current
    val actions = listOfNotNull(
        toggleAction(isExpanded, onToggle),
        group.totalDisplay?.let { copyAction("Kopiuj sumę", "${group.courseName}: $it") },
        copyAction("Kopiuj nazwę kursu", group.courseName),
    )
    Column(modifier = Modifier.fillMaxWidth().lightRow(hairline = true)) {
        SectionHeaderRow(
            expanded = isExpanded,
            chevronLabel = "moodle_course_chevron",
            actions = actions,
            onToggle = onToggle,
            content = { mod ->
                Column(modifier = mod) {
                    Text(
                        text = group.courseName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TypeTag(group.instanceSlug, colors.textSecondary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = formatPolishItemsCount(group.items.size),
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = colors.textTertiary,
                                fontFeatureSettings = TNUM,
                            ),
                        )
                    }
                }
            },
            trailing = {
                group.totalDisplay?.let { total ->
                    Text(
                        text = total.pl(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TNUM,
                        ),
                    )
                }
            },
        )
        SectionBody(isExpanded) {
            group.items.forEachIndexed { idx, grade ->
                MoodleGradeRow(grade = grade, hairline = idx < group.items.lastIndex)
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun MoodleGradeRow(grade: MoodleGrade, hairline: Boolean) {
    val colors = LocalPolslColors.current
    val display = formatMoodleGradeDisplay(grade).pl()
    val isTotal = isMoodleCourseTotalRow(grade.itemName)
    val name = grade.itemName.ifBlank { "Suma w kursie" }
    LongPressMenuBox(
        actions = listOf(
            copyAction("Kopiuj ocenę", "$name: $display"),
            copyAction("Kopiuj nazwę", name),
        ),
        onClick = {},
        modifier = Modifier.fillMaxWidth().padding(start = 26.dp).lightRow(hairline),
        shape = RectangleShape,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = colors.textPrimary,
                        fontWeight = if (isTotal) FontWeight.Bold else FontWeight.Medium,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                grade.feedback?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = display,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = if (isTotal) colors.accent else colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = TNUM,
                    ),
                )
                grade.percentage?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it.pl(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = colors.textTertiary,
                            fontFeatureSettings = TNUM,
                        ),
                    )
                }
            }
        }
    }
}
