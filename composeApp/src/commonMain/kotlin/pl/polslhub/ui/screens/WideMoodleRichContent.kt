package pl.polslhub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.polslhub.ui.components.HairlineDivider
import pl.polslhub.ui.components.MoodleHtmlBlock
import pl.polslhub.ui.components.MoodleHtmlParser
import pl.polslhub.ui.components.MoodleInlineSpan
import pl.polslhub.ui.components.MoodleTableRow
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.PolslColors

/**
 * Wide-layout Moodle HTML renderer: flat typography and hairline tables without zebra striping,
 * matching the desktop redesign mockup.
 */
@Composable
internal fun WideMoodleRichContent(
    html: String,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    val blocks = remember(html) { MoodleHtmlParser.parse(html) }
    if (blocks.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        blocks.forEach { block ->
            when (block) {
                is MoodleHtmlBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        2 -> MaterialTheme.typography.titleMedium.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        else -> MaterialTheme.typography.bodyLarge.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    WideRichSpanText(
                        spans = block.spans,
                        baseStyle = style,
                        colors = colors,
                        onOpenUrl = onOpenUrl,
                    )
                }

                is MoodleHtmlBlock.Paragraph -> {
                    WideRichSpanText(
                        spans = block.spans,
                        baseStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                        ),
                        colors = colors,
                        onOpenUrl = onOpenUrl,
                    )
                }

                is MoodleHtmlBlock.BulletList -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        block.items.forEachIndexed { idx, itemSpans ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = if (block.ordered) "${idx + 1}." else "•",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = colors.accent,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    modifier = Modifier.width(if (block.ordered) 22.dp else 14.dp),
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    WideRichSpanText(
                                        spans = itemSpans,
                                        baseStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = colors.textSecondary,
                                            fontSize = 13.sp,
                                            lineHeight = 19.sp,
                                        ),
                                        colors = colors,
                                        onOpenUrl = onOpenUrl,
                                    )
                                }
                            }
                        }
                    }
                }

                is MoodleHtmlBlock.Table -> {
                    WideFlatTable(
                        rows = block.rows,
                        onOpenUrl = onOpenUrl,
                    )
                }
            }
        }
    }
}

@Composable
private fun WideRichSpanText(
    spans: List<MoodleInlineSpan>,
    baseStyle: TextStyle,
    colors: PolslColors,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    uppercase: Boolean = false,
) {
    val annotated = remember(spans, colors.accent, colors.textPrimary, baseStyle.color, uppercase) {
        buildAnnotatedString {
            for (span in spans) {
                val safeHref = span.linkUrl?.takeIf {
                    it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
                }
                val style = SpanStyle(
                    fontWeight = if (span.bold) FontWeight.SemiBold else null,
                    fontStyle = if (span.italic) FontStyle.Italic else null,
                    color = when {
                        safeHref != null -> colors.accent
                        span.bold -> colors.textPrimary
                        else -> baseStyle.color
                    },
                    textDecoration = if (safeHref != null) TextDecoration.Underline else null,
                )
                val text = if (uppercase) span.text.uppercase() else span.text
                if (safeHref != null) {
                    withLink(
                        LinkAnnotation.Clickable(
                            tag = safeHref,
                            styles = TextLinkStyles(style = style),
                            linkInteractionListener = { onOpenUrl(safeHref) },
                        ),
                    ) {
                        append(text)
                    }
                } else {
                    withStyle(style) {
                        append(text)
                    }
                }
            }
        }
    }
    Text(
        text = annotated,
        style = baseStyle,
        modifier = modifier,
    )
}

@Composable
private fun WideFlatTable(
    rows: List<MoodleTableRow>,
    onOpenUrl: (String) -> Unit,
) {
    val colors = LocalPolslColors.current
    val columnCount = remember(rows) { rows.maxOfOrNull { it.cells.size } ?: 0 }
    if (columnCount == 0) return

    val columnWeights = remember(rows, columnCount) {
        val maxLens = IntArray(columnCount) { 8 }
        for (row in rows) {
            row.cells.forEachIndexed { colIdx, cell ->
                val textLen = cell.spans.sumOf { it.text.length }.coerceIn(6, 36)
                if (textLen > maxLens[colIdx]) maxLens[colIdx] = textLen
            }
        }
        maxLens
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val availableWidth = maxWidth
        val colWidths: List<Dp> = remember(columnWeights, availableWidth) {
            val naturalWidths = columnWeights.map { len ->
                (len * 8.5f + 28f).dp.coerceIn(88.dp, 260.dp)
            }
            val naturalTotal = naturalWidths.fold(0.dp) { acc, w -> acc + w }
            if (naturalTotal < availableWidth && availableWidth.value.isFinite()) {
                val scale = availableWidth.value / naturalTotal.value
                naturalWidths.map { (it.value * scale).dp }
            } else {
                naturalWidths
            }
        }
        val tableWidth = colWidths.fold(0.dp) { acc, w -> acc + w }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            Column(modifier = Modifier.width(tableWidth)) {
                rows.forEach { row ->
                    val interactionSource = remember { MutableInteractionSource() }
                    val hovered by interactionSource.collectIsHoveredAsState()
                    val rowBg = if (!row.isHeaderRow && hovered) colors.hoverFill else Color.Transparent

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .then(
                                if (row.isHeaderRow) Modifier
                                else Modifier.hoverable(interactionSource),
                            )
                            .background(rowBg),
                    ) {
                        for (colIdx in 0 until columnCount) {
                            val cell = row.cells.getOrNull(colIdx)
                            val isHeaderCell = row.isHeaderRow || (cell?.isHeader == true)
                            Box(
                                modifier = Modifier
                                    .width(colWidths[colIdx])
                                    .fillMaxHeight()
                                    .padding(horizontal = 8.dp, vertical = if (isHeaderCell) 8.dp else 9.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (cell != null && cell.spans.isNotEmpty()) {
                                    WideRichSpanText(
                                        spans = cell.spans,
                                        uppercase = isHeaderCell,
                                        baseStyle = if (isHeaderCell) {
                                            MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                lineHeight = 14.sp,
                                                letterSpacing = 0.8.sp,
                                                color = colors.textTertiary,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        } else {
                                            MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = 12.5.sp,
                                                lineHeight = 17.sp,
                                                color = colors.textPrimary.copy(alpha = 0.90f),
                                                fontWeight = FontWeight.Normal,
                                                fontFeatureSettings = "tnum",
                                            )
                                        },
                                        colors = colors,
                                        onOpenUrl = onOpenUrl,
                                    )
                                }
                            }
                        }
                    }
                    HairlineDivider()
                }
            }
        }
    }
}
