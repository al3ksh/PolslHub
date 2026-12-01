package pl.polslhub.ui.screens

import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FolderOpen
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
import pl.polslhub.ui.components.LongPressAction
import pl.polslhub.ui.components.LongPressMenuBox
import pl.polslhub.ui.components.ProminentCard
import pl.polslhub.ui.components.TypeTag
import pl.polslhub.ui.components.lightRow
import pl.polslhub.ui.theme.LocalPolslColors
import kotlin.math.roundToInt

private const val WIDE_TNUM = "tnum"
private fun String.plComma(): String = replace('.', ',')

private val WideEnterAnim = expandVertically(tween(200, easing = FastOutSlowInEasing)) + fadeIn(tween(160))
private val WideExitAnim = shrinkVertically(tween(160, easing = FastOutSlowInEasing)) + fadeOut(tween(110))

@Composable
internal fun WideUsosSummaryCard(grades: List<UsosGrade>, metrics: GradeAverageMetrics) {
    val colors = LocalPolslColors.current
    val passed = grades.count { it.passes == true }
    val latest = remember(grades) {
        grades.firstOrNull { it.isNew } ?: grades.filter { !it.dateModified.isNullOrBlank() }
            .maxByOrNull { it.dateModified.orEmpty() }
    }
    ProminentCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp)) {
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
                        text = formatAverage(metrics.average)?.plComma() ?: "—",
                        style = MaterialTheme.typography.displaySmall.copy(
                            color = colors.textPrimary,
                            fontSize = 42.sp,
                            lineHeight = 46.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = WIDE_TNUM,
                        ),
                    )
                }
                WideSummaryStat(
                    value = if (metrics.totalEcts > 0.0) formatEcts(metrics.totalEcts).plComma() else "—",
                    label = "ECTS",
                )
                Spacer(Modifier.width(28.dp))
                WideSummaryStat(value = "$passed/${grades.size}", label = "ZALICZONE")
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
                        text = latest.valueSymbol.plComma(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = wideGradeColor(latest.valueSymbol, latest.passes),
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = WIDE_TNUM,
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
private fun WideSummaryStat(value: String, label: String) {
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
                fontFeatureSettings = WIDE_TNUM,
            ),
        )
    }
}

@Composable
private fun wideGradeColor(symbol: String, passes: Boolean?): Color {
    val colors = LocalPolslColors.current
    val n = parseNumericGrade(symbol)
    return when {
        passes == false || (n != null && n <= 2.0) -> colors.accentRose
        n != null && n >= 4.5 -> colors.accent
        else -> colors.textPrimary
    }
}

@Composable
private fun wideToggleAction(expanded: Boolean, onToggle: () -> Unit) = LongPressAction(
    label = if (expanded) "Zwiń" else "Rozwiń",
    icon = if (expanded) Icons.Outlined.UnfoldLess else Icons.Outlined.UnfoldMore,
    onClick = onToggle,
)

@Composable
private fun wideCopyAction(label: String, text: String): LongPressAction {
    val clipboard = LocalClipboardManager.current
    return LongPressAction(
        label = label,
        icon = Icons.Outlined.ContentCopy,
        onClick = { clipboard.setText(AnnotatedString(text)) },
    )
}

@Composable
private fun WideSectionHeaderRow(
    expanded: Boolean,
    chevronLabel: String,
    actions: List<LongPressAction>,
    onToggle: () -> Unit,
    content: @Composable (Modifier) -> Unit,
    trailing: @Composable () -> Unit,
) {
    val colors = LocalPolslColors.current
    val angle by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = tween(180),
        label = chevronLabel,
    )
    LongPressMenuBox(
        actions = actions,
        onClick = onToggle,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .wideHoverRow(enabled = true, showHandCursor = true)
                .padding(horizontal = 4.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = colors.textTertiary,
                modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = angle },
            )
            Spacer(Modifier.width(10.dp))
            content(Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
internal fun WideUsosTermSection(
    group: UsosTermGradeGroup,
    isExpanded: Boolean,
    onToggle: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val newCount = group.grades.count { it.isNew }
    val avg = group.averageDisplay?.plComma()
    val actions = listOfNotNull(
        wideToggleAction(isExpanded, onToggle),
        avg?.let { wideCopyAction("Kopiuj średnią", "${group.label}: $it") },
    )
    Column(modifier = Modifier.fillMaxWidth().lightRow(hairline = true)) {
        WideSectionHeaderRow(
            expanded = isExpanded,
            chevronLabel = "wide_usos_term_chevron",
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
                        if (group.ectsTotal > 0.0) add("${formatEcts(group.ectsTotal).plComma()} ECTS")
                    }.joinToString(" · ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colors.textTertiary,
                            fontFeatureSettings = WIDE_TNUM,
                        ),
                    )
                }
            },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (newCount > 0) {
                        TypeTag("$newCount nowe", colors.accent)
                        Spacer(Modifier.width(10.dp))
                    }
                    if (avg != null) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = avg,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = WIDE_TNUM,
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
        AnimatedVisibility(visible = isExpanded, enter = WideEnterAnim, exit = WideExitAnim) {
            Column(modifier = Modifier.fillMaxWidth()) {
                group.grades.forEachIndexed { idx, grade ->
                    WideUsosGradeRow(grade = grade, hairline = idx < group.grades.lastIndex)
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun WideUsosGradeRow(grade: UsosGrade, hairline: Boolean) {
    val colors = LocalPolslColors.current
    val actions = listOf(
        wideCopyAction("Kopiuj ocenę", "${grade.courseName}: ${grade.valueSymbol}"),
        wideCopyAction("Kopiuj przedmiot", grade.courseName),
    )
    LongPressMenuBox(
        actions = actions,
        onClick = {},
        modifier = Modifier.fillMaxWidth().padding(start = 28.dp).lightRow(hairline),
        shape = RoundedCornerShape(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .wideHoverRow(enabled = true, showHandCursor = false)
                .then(if (grade.isNew) Modifier.background(colors.accent.copy(alpha = 0.06f)) else Modifier)
                .padding(horizontal = 4.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = grade.valueSymbol.plComma(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleLarge.copy(
                    color = wideGradeColor(grade.valueSymbol, grade.passes),
                    fontSize = if (grade.valueSymbol.length > 3) 14.sp else 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = WIDE_TNUM,
                ),
                maxLines = 1,
                modifier = Modifier.width(50.dp),
            )
            Spacer(Modifier.width(10.dp))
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
                    if ((grade.ects ?: 0.0) > 0.0) add("${formatEcts(grade.ects!!).plComma()} ECTS")
                    grade.valueDescription?.takeIf { it.isNotBlank() }?.let { add(it) }
                }.joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colors.textSecondary,
                            fontFeatureSettings = WIDE_TNUM,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                grade.comment?.takeIf { it.isNotBlank() }?.let { comment ->
                    Text(
                        text = comment,
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textTertiary),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            grade.dateModified?.takeIf { it.isNotBlank() }?.let { dateMod ->
                Spacer(Modifier.width(12.dp))
                Text(
                    text = dateMod,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colors.textTertiary,
                        fontFeatureSettings = WIDE_TNUM,
                    ),
                )
            }
            if (grade.isNew) {
                Spacer(Modifier.width(10.dp))
                TypeTag("NOWA", colors.accent)
            }
        }
    }
}

@Composable
internal fun WideTestRootSection(
    group: UsosTestRootGroup,
    isExpanded: Boolean,
    onToggle: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val points = formatPointsPill(group.earnedPoints, group.maxPoints)?.plComma()
    val actions = listOfNotNull(
        wideToggleAction(isExpanded, onToggle),
        points?.let { wideCopyAction("Kopiuj punkty", "${group.courseName}: $it") },
    )
    Column(modifier = Modifier.fillMaxWidth().lightRow(hairline = true)) {
        WideSectionHeaderRow(
            expanded = isExpanded,
            chevronLabel = "wide_usos_test_chevron",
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
                                fontFeatureSettings = WIDE_TNUM,
                            ),
                        )
                    }
                    group.gradeSymbol?.let { sym ->
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = sym.plComma(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = wideGradeColor(sym, null),
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = WIDE_TNUM,
                            ),
                        )
                    }
                }
            },
        )
        AnimatedVisibility(visible = isExpanded, enter = WideEnterAnim, exit = WideExitAnim) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (group.items.isEmpty()) {
                    Text(
                        text = "Brak szczegółowych pozycji w tym sprawdzianie.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                        modifier = Modifier.padding(start = 32.dp, bottom = 12.dp),
                    )
                } else {
                    group.items.forEachIndexed { idx, item ->
                        WideTestNodeRow(item = item, hairline = idx < group.items.lastIndex)
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
private fun WideTestNodeRow(item: IndentedTestNode, hairline: Boolean) {
    val colors = LocalPolslColors.current
    val node = item.node
    val isFolder = node.nodeType == "folder"
    val maxPts = node.maxPoints?.takeIf { it > 0.0 }
    val ratio = if (node.points != null && maxPts != null) {
        (node.points / maxPts).toFloat().coerceIn(0f, 1f)
    } else {
        null
    }
    val points = formatPointsPill(node.points, node.maxPoints)?.plComma()
    val actions = listOfNotNull(
        wideCopyAction("Kopiuj nazwę", node.name),
        points?.let { wideCopyAction("Kopiuj punkty", "${node.name}: $it") },
    )
    LongPressMenuBox(
        actions = actions,
        onClick = {},
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (28 + item.depth.coerceIn(0, 4) * 14).dp)
            .lightRow(hairline),
        shape = RectangleShape,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wideHoverRow(enabled = true, showHandCursor = false)
                .padding(horizontal = 4.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    if (isFolder) {
                        Icon(
                            imageVector = Icons.Outlined.FolderOpen,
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
                            fontFeatureSettings = WIDE_TNUM,
                        ),
                    )
                }
                node.gradeSymbol?.takeIf { it.isNotBlank() }?.let { sym ->
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = sym.plComma(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = wideGradeColor(sym, null),
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = WIDE_TNUM,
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

@Composable
internal fun WideMoodleCourseSection(
    group: MoodleCourseGradeGroup,
    isExpanded: Boolean,
    onToggle: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val actions = listOfNotNull(
        wideToggleAction(isExpanded, onToggle),
        group.totalDisplay?.let { wideCopyAction("Kopiuj sumę", "${group.courseName}: $it") },
        wideCopyAction("Kopiuj nazwę kursu", group.courseName),
    )
    Column(modifier = Modifier.fillMaxWidth().lightRow(hairline = true)) {
        WideSectionHeaderRow(
            expanded = isExpanded,
            chevronLabel = "wide_moodle_course_chevron",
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
                                fontFeatureSettings = WIDE_TNUM,
                            ),
                        )
                    }
                }
            },
            trailing = {
                group.totalDisplay?.let { total ->
                    Text(
                        text = total.plComma(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = WIDE_TNUM,
                        ),
                    )
                }
            },
        )
        AnimatedVisibility(visible = isExpanded, enter = WideEnterAnim, exit = WideExitAnim) {
            Column(modifier = Modifier.fillMaxWidth()) {
                group.items.forEachIndexed { idx, grade ->
                    WideMoodleGradeRow(grade = grade, hairline = idx < group.items.lastIndex)
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun WideMoodleGradeRow(grade: MoodleGrade, hairline: Boolean) {
    val colors = LocalPolslColors.current
    val display = formatMoodleGradeDisplay(grade).plComma()
    val isTotal = isMoodleCourseTotalRow(grade.itemName)
    val name = grade.itemName.ifBlank { "Suma w kursie" }
    LongPressMenuBox(
        actions = listOf(
            wideCopyAction("Kopiuj ocenę", "$name: $display"),
            wideCopyAction("Kopiuj nazwę", name),
        ),
        onClick = {},
        modifier = Modifier.fillMaxWidth().padding(start = 28.dp).lightRow(hairline),
        shape = RectangleShape,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .wideHoverRow(enabled = true, showHandCursor = false)
                .padding(horizontal = 4.dp, vertical = 11.dp),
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
                        fontFeatureSettings = WIDE_TNUM,
                    ),
                )
                grade.percentage?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it.plComma(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = colors.textTertiary,
                            fontFeatureSettings = WIDE_TNUM,
                        ),
                    )
                }
            }
        }
    }
}
