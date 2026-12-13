package pl.polslhub.ui.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/** One rendered block of release notes. [level] is the heading level (1..6) or the bullet nesting depth (0..). */
sealed interface NotesBlock {
    data class Heading(val level: Int, val text: AnnotatedString) : NotesBlock
    /** [marker] is "•" for unordered items or "1." style for numbered ones. */
    data class Bullet(val level: Int, val marker: String, val text: AnnotatedString) : NotesBlock
    data class Paragraph(val text: AnnotatedString) : NotesBlock
    /** Blank line(s) in the source: vertical spacing. */
    data object Gap : NotesBlock
}

/**
 * Tiny Markdown subset for GitHub release notes: headings (#..######), bullets (- * +, nested by
 * indentation), numbered items, paragraphs, **bold**, `code`, [text](url) (shown as text) and
 * blank lines as spacing. Unsupported syntax is kept as plain text; unmatched markers stay literal.
 */
object ReleaseNotesMarkdown {
    private val headingRe = Regex("""^(#{1,6})\s+(.*?)\s*#*\s*$""")
    private val bulletRe = Regex("""^(\s*)[-*+]\s+(.*)$""")
    private val numberedRe = Regex("""^(\s*)(\d+)[.)]\s+(.*)$""")
    private val ruleRe = Regex("""^\s*([-*_])(\s*\1){2,}\s*$""")
    private val linkRe = Regex("""\[([^\]]+)]\(([^)\s]+)\)""")

    fun parse(markdown: String, codeBackground: Color = Color.Unspecified): List<NotesBlock> {
        val out = mutableListOf<NotesBlock>()
        // Raw text of the block being built, so continuation lines can be appended before inline parsing.
        var pendingKind: (String) -> NotesBlock? = { null }
        var pendingText: StringBuilder? = null
        var pendingIsParagraph = false
        fun flush() {
            val t = pendingText ?: return
            pendingKind(t.toString())?.let { out += it }
            pendingText = null
        }
        fun startBlock(text: String, paragraph: Boolean = false, make: (String) -> NotesBlock) {
            flush()
            pendingText = StringBuilder(text)
            pendingIsParagraph = paragraph
            pendingKind = make
        }
        fun gap() {
            flush()
            if (out.isNotEmpty() && out.last() !is NotesBlock.Gap) out += NotesBlock.Gap
        }
        fun inline(s: String) = parseInline(s, codeBackground)

        for (rawLine in markdown.replace("\r\n", "\n").replace('\r', '\n').lines()) {
            val line = rawLine.replace("\t", "    ").trimEnd()
            if (line.isBlank()) { gap(); continue }
            if (ruleRe.matches(line)) { gap(); continue }
            val heading = headingRe.matchEntire(line)
            if (heading != null) {
                val level = heading.groupValues[1].length
                startBlock(heading.groupValues[2]) { NotesBlock.Heading(level, inline(it)) }
                flush()
                continue
            }
            val bullet = bulletRe.matchEntire(line)
            if (bullet != null) {
                val depth = bullet.groupValues[1].length / 2
                startBlock(bullet.groupValues[2]) { NotesBlock.Bullet(depth, "•", inline(it)) }
                continue
            }
            val numbered = numberedRe.matchEntire(line)
            if (numbered != null) {
                val depth = numbered.groupValues[1].length / 2
                val marker = numbered.groupValues[2] + "."
                startBlock(numbered.groupValues[3]) { NotesBlock.Bullet(depth, marker, inline(it)) }
                continue
            }
            val current = pendingText
            if (current != null && line.first().isWhitespace()) {
                // Indented continuation of the previous bullet / paragraph.
                current.append(' ').append(line.trim())
            } else if (current != null && pendingIsParagraph) {
                current.append(' ').append(line.trim())
            } else {
                startBlock(line.trim(), paragraph = true) { NotesBlock.Paragraph(inline(it)) }
            }
        }
        flush()
        while (out.lastOrNull() is NotesBlock.Gap) out.removeAt(out.lastIndex)
        return out
    }

    /** Inline: **bold**, `code`, [text](url). Unmatched markers are kept literally. */
    fun parseInline(text: String, codeBackground: Color = Color.Unspecified): AnnotatedString =
        buildAnnotatedString { appendInline(text.replace(linkRe, "$1"), codeBackground) }

    private fun AnnotatedString.Builder.appendInline(s: String, codeBg: Color) {
        var i = 0
        while (i < s.length) {
            if (s.startsWith("**", i)) {
                val end = s.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { appendInline(s.substring(i + 2, end), codeBg) }
                    i = end + 2
                    continue
                }
            }
            if (s[i] == '`') {
                val end = s.indexOf('`', i + 1)
                if (end > i + 1) {
                    withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg)) {
                        append(s.substring(i + 1, end))
                    }
                    i = end + 1
                    continue
                }
            }
            append(s[i])
            i++
        }
    }
}
