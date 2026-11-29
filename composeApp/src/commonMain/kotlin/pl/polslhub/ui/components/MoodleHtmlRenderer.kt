package pl.polslhub.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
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
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.PolslColors

data class MoodleInlineSpan(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val linkUrl: String? = null,
)

data class MoodleTableCell(
    val spans: List<MoodleInlineSpan>,
    val isHeader: Boolean = false,
)

data class MoodleTableRow(
    val cells: List<MoodleTableCell>,
    val isHeaderRow: Boolean = false,
)

sealed interface MoodleHtmlBlock {
    data class Heading(val level: Int, val spans: List<MoodleInlineSpan>) : MoodleHtmlBlock
    data class Paragraph(val spans: List<MoodleInlineSpan>) : MoodleHtmlBlock
    data class BulletList(val items: List<List<MoodleInlineSpan>>, val ordered: Boolean) : MoodleHtmlBlock
    data class Table(val rows: List<MoodleTableRow>) : MoodleHtmlBlock
}

/**
 * Lightweight zero-dependency Moodle HTML parser producing structured blocks for Compose UI.
 */
object MoodleHtmlParser {

    private val htmlTagDetectRegex = Regex("<[a-zA-Z!/][^>]*>")
    private val escapedHtmlDetectRegex = Regex(
        "&lt;(?:table|tr|td|th|thead|tbody|tfoot|p|div|ul|ol|li|br|strong|b|em|i|h[1-6]|a)(?:\\s|&gt;|/)",
        RegexOption.IGNORE_CASE,
    )
    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'=<>`]+))""")

    fun parse(raw: String): List<MoodleHtmlBlock> {
        var source = raw.trim()
        if (source.isEmpty()) return emptyList()

        if (!source.contains("<table", ignoreCase = true) && escapedHtmlDetectRegex.containsMatchIn(source)) {
            source = decodeEntities(source).trim()
        }

        if (!htmlTagDetectRegex.containsMatchIn(source)) {
            return parsePlainText(source)
        }

        val tokens = tokenize(source)
        val parser = TokenParser(tokens)
        return parser.parseDocument()
    }

    fun decodeEntities(input: String): String {
        if ('&' !in input) return input
        var out = input
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&ndash;", "–")
            .replace("&mdash;", "—")
            .replace("&hellip;", "...")
            .replace("&laquo;", "«")
            .replace("&raquo;", "»")
            .replace("&bull;", "•")

        out = Regex("&#(\\d+);").replace(out) { match ->
            val code = match.groupValues[1].toIntOrNull()
            if (code != null && code in 1..0x10FFFF) Char(code).toString() else match.value
        }
        out = Regex("&#x([0-9a-fA-F]+);").replace(out) { match ->
            val code = match.groupValues[1].toIntOrNull(16)
            if (code != null && code in 1..0x10FFFF) Char(code).toString() else match.value
        }
        return out
    }

    private fun parsePlainText(text: String): List<MoodleHtmlBlock> {
        val normalized = text.replace("\r\n", "\n").replace('\r', '\n')
        val paragraphs = normalized.split(Regex("\n\\s*\n"))
        val blocks = mutableListOf<MoodleHtmlBlock>()
        for (chunk in paragraphs) {
            val lines = chunk.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            val allBullets = lines.all { it.startsWith("• ") || it.startsWith("- ") }
            if (allBullets) {
                val items = lines.map { line ->
                    val content = line.removePrefix("• ").removePrefix("- ").trim()
                    listOf(MoodleInlineSpan(content))
                }
                blocks += MoodleHtmlBlock.BulletList(items, ordered = false)
            } else {
                blocks += MoodleHtmlBlock.Paragraph(listOf(MoodleInlineSpan(lines.joinToString("\n"))))
            }
        }
        return blocks
    }

    private sealed interface Token {
        data class Text(val raw: String) : Token
        data class Tag(
            val name: String,
            val isClosing: Boolean,
            val isSelfClosing: Boolean,
            val attrs: Map<String, String>,
        ) : Token
    }

    private fun tokenize(html: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var idx = 0
        val len = html.length
        while (idx < len) {
            val lt = html.indexOf('<', idx)
            if (lt < 0) {
                if (idx < len) tokens += Token.Text(html.substring(idx))
                break
            }
            if (lt > idx) {
                tokens += Token.Text(html.substring(idx, lt))
            }
            if (html.startsWith("<!--", lt)) {
                val commentEnd = html.indexOf("-->", lt + 4)
                idx = if (commentEnd >= 0) commentEnd + 3 else len
                continue
            }
            val gt = html.indexOf('>', lt + 1)
            if (gt < 0) {
                tokens += Token.Text(html.substring(lt))
                break
            }
            val inside = html.substring(lt + 1, gt).trim()
            if (inside.isEmpty()) {
                idx = gt + 1
                continue
            }
            if (inside.startsWith("!")) {
                idx = gt + 1
                continue
            }

            val isClosing = inside.startsWith("/")
            val isSelfClosing = inside.endsWith("/")
            val body = inside
                .removePrefix("/")
                .removeSuffix("/")
                .trim()
            val spaceIdx = body.indexOfFirst { it.isWhitespace() }
            val name = (if (spaceIdx >= 0) body.substring(0, spaceIdx) else body).lowercase()
            if (name.isEmpty() || !name.first().isLetter()) {
                tokens += Token.Text("<")
                idx = lt + 1
                continue
            }
            idx = gt + 1

            val attrs = if (!isClosing && spaceIdx >= 0) {
                parseAttributes(body.substring(spaceIdx + 1))
            } else {
                emptyMap()
            }
            tokens += Token.Tag(name, isClosing, isSelfClosing, attrs)
        }
        return tokens
    }

    private fun parseAttributes(raw: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        for (match in attrRegex.findAll(raw)) {
            val key = match.groupValues[1].lowercase()
            val value = match.groupValues[2].ifEmpty {
                match.groupValues[3].ifEmpty { match.groupValues[4] }
            }
            map[key] = decodeEntities(value)
        }
        return map
    }

    private class TokenParser(private val tokens: List<Token>) {
        private var pos = 0

        fun parseDocument(): List<MoodleHtmlBlock> {
            val blocks = mutableListOf<MoodleHtmlBlock>()
            val pendingSpans = mutableListOf<MoodleInlineSpan>()
            var boldDepth = 0
            var italicDepth = 0
            val linkStack = ArrayDeque<String>()

            fun flushParagraph() {
                val cleaned = normalizeInlineSpans(pendingSpans)
                pendingSpans.clear()
                if (cleaned.isNotEmpty()) {
                    blocks += MoodleHtmlBlock.Paragraph(cleaned)
                }
            }

            while (pos < tokens.size) {
                when (val token = tokens[pos]) {
                    is Token.Text -> {
                        pos++
                        appendTextSpan(pendingSpans, token.raw, boldDepth > 0, italicDepth > 0, linkStack.lastOrNull())
                    }
                    is Token.Tag -> {
                        when (token.name) {
                            "script", "style", "head" -> {
                                pos++
                                if (!token.isClosing && !token.isSelfClosing) {
                                    skipUntilClosing(token.name)
                                }
                            }
                            "h1", "h2", "h3", "h4", "h5", "h6" -> {
                                if (!token.isClosing) {
                                    flushParagraph()
                                    val level = token.name.drop(1).toIntOrNull()?.coerceIn(1, 4) ?: 3
                                    pos++
                                    val spans = collectSpansUntil(consumeClosingTags = setOf(token.name))
                                    if (spans.isNotEmpty()) {
                                        blocks += MoodleHtmlBlock.Heading(level, spans)
                                    }
                                } else {
                                    pos++
                                }
                            }
                            "ul", "ol" -> {
                                if (!token.isClosing) {
                                    flushParagraph()
                                    val ordered = token.name == "ol"
                                    pos++
                                    val items = parseList(token.name)
                                    if (items.isNotEmpty()) {
                                        blocks += MoodleHtmlBlock.BulletList(items, ordered)
                                    }
                                } else {
                                    pos++
                                }
                            }
                            "table" -> {
                                if (!token.isClosing) {
                                    flushParagraph()
                                    pos++
                                    val rows = parseTable()
                                    if (rows.isNotEmpty()) {
                                        blocks += MoodleHtmlBlock.Table(rows)
                                    }
                                } else {
                                    pos++
                                }
                            }
                            "p", "div", "blockquote", "section", "article" -> {
                                pos++
                                flushParagraph()
                            }
                            "br", "hr" -> {
                                pos++
                                if (pendingSpans.isNotEmpty()) {
                                    pendingSpans += MoodleInlineSpan("\n", linkUrl = linkStack.lastOrNull())
                                }
                            }
                            "strong", "b" -> {
                                pos++
                                if (token.isClosing) {
                                    if (boldDepth > 0) boldDepth--
                                } else if (!token.isSelfClosing) {
                                    boldDepth++
                                }
                            }
                            "em", "i" -> {
                                pos++
                                if (token.isClosing) {
                                    if (italicDepth > 0) italicDepth--
                                } else if (!token.isSelfClosing) {
                                    italicDepth++
                                }
                            }
                            "a" -> {
                                pos++
                                if (token.isClosing) {
                                    if (linkStack.isNotEmpty()) linkStack.removeLast()
                                } else if (!token.isSelfClosing) {
                                    val href = token.attrs["href"]?.trim()?.takeIf { it.isNotEmpty() }
                                    if (href != null) {
                                        linkStack.addLast(href)
                                    }
                                }
                            }
                            else -> pos++
                        }
                    }
                }
            }
            flushParagraph()
            return blocks
        }

        private fun skipUntilClosing(tagName: String, stopOnTags: Set<String> = emptySet()) {
            while (pos < tokens.size) {
                val t = tokens[pos]
                if (t is Token.Tag && t.name in stopOnTags) break
                pos++
                if (t is Token.Tag && t.isClosing && t.name == tagName) break
            }
        }

        private fun collectSpansUntil(
            consumeClosingTags: Set<String>,
            breakBeforeClosingTags: Set<String> = emptySet(),
            breakBeforeOpeningTags: Set<String> = emptySet(),
            allowNestedLists: Boolean = false,
        ): List<MoodleInlineSpan> {
            val spans = mutableListOf<MoodleInlineSpan>()
            var boldDepth = 0
            var italicDepth = 0
            val linkStack = ArrayDeque<String>()

            while (pos < tokens.size) {
                when (val token = tokens[pos]) {
                    is Token.Text -> {
                        pos++
                        appendTextSpan(spans, token.raw, boldDepth > 0, italicDepth > 0, linkStack.lastOrNull())
                    }
                    is Token.Tag -> {
                        if (token.isClosing && token.name in consumeClosingTags) {
                            pos++
                            break
                        }
                        if (token.isClosing && token.name in breakBeforeClosingTags) {
                            break
                        }
                        if (!token.isClosing && token.name in breakBeforeOpeningTags) {
                            break
                        }
                        if (!token.isClosing && (token.name == "table" || (!allowNestedLists && (token.name == "ul" || token.name == "ol")))) {
                            // Stop implicit block before nested structural element
                            break
                        }
                        when (token.name) {
                            "script", "style" -> {
                                pos++
                                if (!token.isClosing && !token.isSelfClosing) skipUntilClosing(token.name)
                            }
                            "br" -> {
                                pos++
                                spans += MoodleInlineSpan("\n", linkUrl = linkStack.lastOrNull())
                            }
                            "p", "div", "blockquote", "section", "article" -> {
                                pos++
                                if (spans.isNotEmpty() && !spans.last().text.endsWith("\n") && !spans.last().text.endsWith("• ")) {
                                    spans += MoodleInlineSpan("\n", linkUrl = linkStack.lastOrNull())
                                }
                            }
                            "li" -> {
                                pos++
                                if (!token.isClosing) {
                                    if (spans.isNotEmpty() && !spans.last().text.endsWith("\n")) {
                                        spans += MoodleInlineSpan("\n", linkUrl = linkStack.lastOrNull())
                                    }
                                    spans += MoodleInlineSpan("• ", linkUrl = linkStack.lastOrNull())
                                } else if (spans.isNotEmpty() && !spans.last().text.endsWith("\n")) {
                                    spans += MoodleInlineSpan("\n", linkUrl = linkStack.lastOrNull())
                                }
                            }
                            "strong", "b" -> {
                                pos++
                                if (token.isClosing) {
                                    if (boldDepth > 0) boldDepth--
                                } else if (!token.isSelfClosing) {
                                    boldDepth++
                                }
                            }
                            "em", "i" -> {
                                pos++
                                if (token.isClosing) {
                                    if (italicDepth > 0) italicDepth--
                                } else if (!token.isSelfClosing) {
                                    italicDepth++
                                }
                            }
                            "a" -> {
                                pos++
                                if (token.isClosing) {
                                    if (linkStack.isNotEmpty()) linkStack.removeLast()
                                } else if (!token.isSelfClosing) {
                                    val href = token.attrs["href"]?.trim()?.takeIf { it.isNotEmpty() }
                                    if (href != null) linkStack.addLast(href)
                                }
                            }
                            else -> pos++
                        }
                    }
                }
            }
            return normalizeInlineSpans(spans)
        }

        private fun parseList(closingListTag: String): List<List<MoodleInlineSpan>> {
            val items = mutableListOf<List<MoodleInlineSpan>>()
            while (pos < tokens.size) {
                val token = tokens[pos]
                if (token is Token.Tag && token.isClosing && token.name == closingListTag) {
                    pos++
                    break
                }
                if (token is Token.Tag && !token.isClosing && token.name == "li") {
                    pos++
                    val itemSpans = collectSpansUntil(
                        consumeClosingTags = setOf("li"),
                        breakBeforeClosingTags = setOf(closingListTag),
                        breakBeforeOpeningTags = setOf("li"),
                    )
                    if (itemSpans.isNotEmpty()) {
                        items += itemSpans
                    }
                } else {
                    pos++
                }
            }
            return items
        }

        private fun parseTable(): List<MoodleTableRow> {
            val rows = mutableListOf<MoodleTableRow>()
            var inThead = false

            while (pos < tokens.size) {
                val token = tokens[pos]
                if (token is Token.Tag && token.isClosing && token.name == "table") {
                    pos++
                    break
                }
                if (token is Token.Tag) {
                    when (token.name) {
                        "colgroup", "caption" -> {
                            pos++
                            if (!token.isClosing && !token.isSelfClosing) {
                                skipUntilClosing(token.name, stopOnTags = setOf("tr", "thead", "tbody", "tfoot", "table"))
                            }
                        }
                        "col" -> pos++
                        "thead" -> {
                            inThead = !token.isClosing
                            pos++
                        }
                        "tbody", "tfoot" -> {
                            if (!token.isClosing && token.name == "tbody") inThead = false
                            pos++
                        }
                        "tr" -> {
                            if (!token.isClosing) {
                                pos++
                                val row = parseTableRow(inThead)
                                if (row.cells.isNotEmpty()) {
                                    rows += row
                                }
                            } else {
                                pos++
                            }
                        }
                        else -> pos++
                    }
                } else {
                    pos++
                }
            }
            return rows
        }

        private fun parseTableRow(inThead: Boolean): MoodleTableRow {
            val cells = mutableListOf<MoodleTableCell>()
            while (pos < tokens.size) {
                val token = tokens[pos]
                if (token is Token.Tag && token.isClosing && token.name == "tr") {
                    pos++
                    break
                }
                if (token is Token.Tag && token.isClosing && token.name in setOf("table", "thead", "tbody", "tfoot")) {
                    break
                }
                if (token is Token.Tag && !token.isClosing && token.name in setOf("tr", "thead", "tbody", "tfoot")) {
                    break
                }
                if (token is Token.Tag && !token.isClosing && (token.name == "th" || token.name == "td")) {
                    val isTh = token.name == "th"
                    pos++
                    val spans = collectSpansUntil(
                        consumeClosingTags = setOf(token.name),
                        breakBeforeClosingTags = setOf("tr", "table", "thead", "tbody", "tfoot"),
                        breakBeforeOpeningTags = setOf("td", "th", "tr", "thead", "tbody", "tfoot", "caption", "colgroup"),
                        allowNestedLists = true,
                    )
                    cells += MoodleTableCell(
                        spans = spans,
                        isHeader = isTh || inThead,
                    )
                } else {
                    pos++
                }
            }
            val isHeaderRow = inThead || (cells.isNotEmpty() && cells.all { it.isHeader })
            return MoodleTableRow(cells = cells, isHeaderRow = isHeaderRow)
        }

        private fun appendTextSpan(
            target: MutableList<MoodleInlineSpan>,
            raw: String,
            bold: Boolean,
            italic: Boolean,
            linkUrl: String?,
        ) {
            val decoded = decodeEntities(raw)
                .replace('\r', ' ')
                .replace('\n', ' ')
                .replace('\t', ' ')
                .replace('\u00A0', ' ')
                .replace(Regex(" {2,}"), " ")

            if (decoded.isEmpty()) return
            if (decoded == " " && (target.isEmpty() || target.last().text.endsWith(" ") || target.last().text.endsWith("\n"))) {
                return
            }
            val last = target.lastOrNull()
            if (last != null && last.bold == bold && last.italic == italic && last.linkUrl == linkUrl) {
                target[target.lastIndex] = last.copy(text = last.text + decoded)
            } else {
                target += MoodleInlineSpan(decoded, bold = bold, italic = italic, linkUrl = linkUrl)
            }
        }

        private fun normalizeInlineSpans(spans: List<MoodleInlineSpan>): List<MoodleInlineSpan> {
            if (spans.isEmpty()) return emptyList()
            val cleaned = mutableListOf<MoodleInlineSpan>()
            for (span in spans) {
                var text = span.text
                if (cleaned.isEmpty()) {
                    text = text.trimStart()
                }
                if (text.isEmpty()) continue
                val prev = cleaned.lastOrNull()
                if (prev != null && prev.text.endsWith("\n")) {
                    text = text.trimStart(' ')
                }
                if (text.isEmpty()) continue
                cleaned += span.copy(text = text)
            }
            while (cleaned.isNotEmpty()) {
                val last = cleaned.last()
                val trimmedEnd = last.text.trimEnd()
                if (trimmedEnd.isEmpty()) {
                    cleaned.removeAt(cleaned.lastIndex)
                } else {
                    cleaned[cleaned.lastIndex] = last.copy(text = trimmedEnd)
                    break
                }
            }
            return cleaned
        }
    }
}

@Composable
fun MoodleRichContent(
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
                    RichSpanText(
                        spans = block.spans,
                        baseStyle = style,
                        colors = colors,
                        onOpenUrl = onOpenUrl,
                    )
                }

                is MoodleHtmlBlock.Paragraph -> {
                    RichSpanText(
                        spans = block.spans,
                        baseStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = colors.textSecondary,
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
                                    RichSpanText(
                                        spans = itemSpans,
                                        baseStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = colors.textSecondary,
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
                    MoodleFrostedTable(
                        rows = block.rows,
                        onOpenUrl = onOpenUrl,
                    )
                }
            }
        }
    }
}

@Composable
private fun RichSpanText(
    spans: List<MoodleInlineSpan>,
    baseStyle: TextStyle,
    colors: PolslColors,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val annotated = remember(spans, colors.accent, colors.textPrimary) {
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
                if (safeHref != null) {
                    withLink(
                        LinkAnnotation.Clickable(
                            tag = safeHref,
                            styles = TextLinkStyles(style = style),
                            linkInteractionListener = { onOpenUrl(safeHref) },
                        ),
                    ) {
                        append(span.text)
                    }
                } else {
                    withStyle(style) {
                        append(span.text)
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
private fun MoodleFrostedTable(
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

    val shape = RoundedCornerShape(14.dp)
    val tableBg = if (colors.isLight) colors.surfaceCard else colors.inputFill
    val headerBg = if (colors.isLight) {
        colors.accent.copy(alpha = 0.11f)
    } else {
        colors.surfaceElevated
    }
    val zebraBg = colors.hoverFill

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
                .clip(shape)
                .background(tableBg, shape)
                .border(0.75.dp, colors.divider, shape)
                .horizontalScroll(rememberScrollState()),
        ) {
            Column(modifier = Modifier.width(tableWidth)) {
                rows.forEachIndexed { rowIdx, row ->
                    if (rowIdx > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.75.dp)
                                .background(colors.divider),
                        )
                    }
                    val rowBg = when {
                        row.isHeaderRow -> headerBg
                        rowIdx % 2 == 1 -> zebraBg
                        else -> Color.Transparent
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .background(rowBg),
                    ) {
                        for (colIdx in 0 until columnCount) {
                            if (colIdx > 0) {
                                Box(
                                    modifier = Modifier
                                        .width(0.75.dp)
                                        .fillMaxHeight()
                                        .background(colors.divider),
                                )
                            }
                            val cell = row.cells.getOrNull(colIdx)
                            val isHeaderCell = row.isHeaderRow || (cell?.isHeader == true)
                            Box(
                                modifier = Modifier
                                    .width(colWidths[colIdx])
                                    .fillMaxHeight()
                                    .padding(horizontal = 11.dp, vertical = 8.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (cell != null && cell.spans.isNotEmpty()) {
                                    RichSpanText(
                                        spans = cell.spans,
                                        baseStyle = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 12.5.sp,
                                            lineHeight = 17.sp,
                                            color = if (isHeaderCell) colors.textPrimary else colors.textSecondary,
                                            fontWeight = if (isHeaderCell) FontWeight.SemiBold else FontWeight.Normal,
                                        ),
                                        colors = colors,
                                        onOpenUrl = onOpenUrl,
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
