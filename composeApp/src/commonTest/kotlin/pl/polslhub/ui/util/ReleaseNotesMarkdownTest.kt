package pl.polslhub.ui.util

import androidx.compose.ui.text.font.FontWeight
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReleaseNotesMarkdownTest {

    @Test
    fun boldBecomesSpanWithoutMarkers() {
        val text = ReleaseNotesMarkdown.parseInline("- x **Wolny dzień:** zamiast".removePrefix("- x "))
        assertEquals("Wolny dzień: zamiast", text.text)
        val span = text.spanStyles.single()
        assertEquals(FontWeight.Bold, span.item.fontWeight)
        assertEquals(0, span.start)
        assertEquals("Wolny dzień:".length, span.end)
    }

    @Test
    fun bulletsBecomeBlocksWithMarker() {
        val blocks = ReleaseNotesMarkdown.parse("- **A:** jeden\n- dwa\n\n- trzy")
        val bullets = blocks.filterIsInstance<NotesBlock.Bullet>()
        assertEquals(3, bullets.size)
        assertEquals("A: jeden", bullets[0].text.text)
        assertEquals("•", bullets[0].marker)
        assertEquals("dwa", bullets[1].text.text)
        assertTrue(blocks[2] is NotesBlock.Gap)
    }

    @Test
    fun nestedBulletsGetDepthAndContinuationJoins() {
        val blocks = ReleaseNotesMarkdown.parse("- a\n  - b\n    - c\n- d wiersz\n  dalej")
        val bullets = blocks.filterIsInstance<NotesBlock.Bullet>()
        assertEquals(listOf(0, 1, 2, 0), bullets.map { it.level })
        assertEquals("d wiersz dalej", bullets[3].text.text)
    }

    @Test
    fun unmatchedBoldStaysLiteral() {
        val text = ReleaseNotesMarkdown.parseInline("pół **otwarte i `kod")
        assertEquals("pół **otwarte i `kod", text.text)
        assertTrue(text.spanStyles.isEmpty())
    }

    @Test
    fun codeAndNestedBoldCode() {
        val text = ReleaseNotesMarkdown.parseInline("**ustaw `x` teraz** i `y`")
        assertEquals("ustaw x teraz i y", text.text)
        assertEquals(3, text.spanStyles.size)
    }

    @Test
    fun headingsAndParagraphsAndRules() {
        val blocks = ReleaseNotesMarkdown.parse("## Zmiany ##\nTekst\nciąg dalszy\n---\n# Duży")
        val h = blocks.first() as NotesBlock.Heading
        assertEquals(2, h.level)
        assertEquals("Zmiany", h.text.text)
        assertEquals("Tekst ciąg dalszy", (blocks[1] as NotesBlock.Paragraph).text.text)
        assertEquals("Duży", (blocks.last() as NotesBlock.Heading).text.text)
    }

    @Test
    fun linksReducedToTextAndEmptyInputIsEmpty() {
        assertEquals("zobacz tu", ReleaseNotesMarkdown.parseInline("zobacz [tu](https://x.y/z)").text)
        assertTrue(ReleaseNotesMarkdown.parse("  \n\n").isEmpty())
    }

    @Test
    fun numberedItemsKeepNumber() {
        val b = ReleaseNotesMarkdown.parse("1. pierwszy\n2. drugi").filterIsInstance<NotesBlock.Bullet>()
        assertEquals(listOf("1.", "2."), b.map { it.marker })
    }
}
