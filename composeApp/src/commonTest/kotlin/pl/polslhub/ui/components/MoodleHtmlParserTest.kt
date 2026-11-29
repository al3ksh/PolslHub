package pl.polslhub.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MoodleHtmlParserTest {

    @Test
    fun parsesMoodleSectionIntroWithScheduleTableAndEntities() {
        val html = """
            <p>Ćwiczenia laboratoryjne realizowane w trybie kontaktowym zgodnie z planem zajęć. Uczestnictwo we wprowadzeniu jest warunkiem przystąpienia do kolejnych zajęć.</p>
            <p><strong>Harmonogram szczegółowy zajęć poniżej.</strong></p>
            <table>
              <tbody>
                <tr>
                  <th>Termin</th>
                  <th>Ćwiczenie</th>
                  <th>Prowadzący</th>
                </tr>
                <tr>
                  <td>1.10.2026</td>
                  <td>Wprowadzenie 1</td>
                  <td>&nbsp;</td>
                </tr>
                <tr>
                  <td>15.10.2026</td>
                  <td>1</td>
                  <td>US</td>
                </tr>
                <tr>
                  <td>12.11.2026</td>
                  <td>4 &ndash; Układy</td>
                  <td>DP</td>
                </tr>
              </tbody>
            </table>
        """.trimIndent()

        val blocks = MoodleHtmlParser.parse(html)
        assertEquals(3, blocks.size)

        val p1 = assertIs<MoodleHtmlBlock.Paragraph>(blocks[0])
        assertTrue(p1.spans.first().text.startsWith("Ćwiczenia laboratoryjne"))

        val p2 = assertIs<MoodleHtmlBlock.Paragraph>(blocks[1])
        assertEquals("Harmonogram szczegółowy zajęć poniżej.", p2.spans.first().text)
        assertTrue(p2.spans.first().bold)

        val table = assertIs<MoodleHtmlBlock.Table>(blocks[2])
        assertEquals(4, table.rows.size)
        assertTrue(table.rows[0].isHeaderRow)
        assertEquals("Termin", table.rows[0].cells[0].spans.first().text)
        assertEquals("Ćwiczenie", table.rows[0].cells[1].spans.first().text)
        assertEquals("Prowadzący", table.rows[0].cells[2].spans.first().text)

        assertEquals("1.10.2026", table.rows[1].cells[0].spans.first().text)
        assertEquals("Wprowadzenie 1", table.rows[1].cells[1].spans.first().text)
        assertTrue(table.rows[1].cells[2].spans.isEmpty())

        assertEquals("15.10.2026", table.rows[2].cells[0].spans.first().text)
        assertEquals("US", table.rows[2].cells[2].spans.first().text)

        assertEquals("4 – Układy", table.rows[3].cells[1].spans.first().text)
    }

    @Test
    fun parsesHeadingsListsLinksAndInlineFormatting() {
        val html = """
            <h3>Materiały pomocnicze</h3>
            <p>Zobacz <a href="https://platforma.polsl.pl/rau/course/view.php?id=10">stronę kursu</a> oraz <em>notatki</em>.</p>
            <ul>
              <li><strong>Instrukcja 1</strong> &amp; kod</li>
              <li>Zadanie &#x2014; termin 10.11</li>
            </ul>
        """.trimIndent()

        val blocks = MoodleHtmlParser.parse(html)
        assertEquals(3, blocks.size)

        val heading = assertIs<MoodleHtmlBlock.Heading>(blocks[0])
        assertEquals(3, heading.level)
        assertEquals("Materiały pomocnicze", heading.spans.first().text)

        val para = assertIs<MoodleHtmlBlock.Paragraph>(blocks[1])
        val linkSpan = para.spans.firstOrNull { it.linkUrl != null }
        assertEquals("https://platforma.polsl.pl/rau/course/view.php?id=10", linkSpan?.linkUrl)
        assertEquals("stronę kursu", linkSpan?.text)
        assertTrue(para.spans.any { it.italic && it.text == "notatki" })

        val list = assertIs<MoodleHtmlBlock.BulletList>(blocks[2])
        assertEquals(2, list.items.size)
        assertTrue(list.items[0].first().bold)
        assertEquals("Instrukcja 1", list.items[0].first().text)
        assertEquals(" & kod", list.items[0][1].text)
        assertEquals("Zadanie — termin 10.11", list.items[1].first().text)
    }

    @Test
    fun parsesAttoTinyMceTdParagraphTableAndEscapedTableVariant() {
        val attoHtml = """
            <table>
              <caption>Harmonogram</caption>
              <colgroup><col><col><col></colgroup>
              <tbody>
                <tr><td><p>Termin</p></td><td><p>Ćwiczenie</p></td><td><p>Prowadzący</p></td></tr>
                <tr><td><p>1.10.2026</p></td><td><p>Wprowadzenie 1</p></td><td><p><br></p></td></tr>
                <tr><td><p>8.10.2026</p></td><td><div><span><font>Lab 1</font></span></div></td><td></td></tr>
                <tr><td><p>15.10.2026</p></td><td><p>Lab 2</p></td><td>&nbsp;</td></tr>
              </tbody>
            </table>
        """.trimIndent()

        val escapedHtml = attoHtml
            .replace("<", "&lt;")
            .replace(">", "&gt;")

        for (input in listOf(attoHtml, escapedHtml)) {
            val blocks = MoodleHtmlParser.parse(input)
            assertEquals(1, blocks.size)
            val table = assertIs<MoodleHtmlBlock.Table>(blocks[0])
            assertEquals(4, table.rows.size)

            assertEquals(3, table.rows[0].cells.size)
            assertEquals("Termin", table.rows[0].cells[0].spans.first().text)
            assertEquals("Ćwiczenie", table.rows[0].cells[1].spans.first().text)
            assertEquals("Prowadzący", table.rows[0].cells[2].spans.first().text)

            assertEquals(3, table.rows[1].cells.size)
            assertEquals("1.10.2026", table.rows[1].cells[0].spans.first().text)
            assertEquals("Wprowadzenie 1", table.rows[1].cells[1].spans.first().text)
            assertTrue(table.rows[1].cells[2].spans.isEmpty())

            assertEquals(3, table.rows[2].cells.size)
            assertEquals("8.10.2026", table.rows[2].cells[0].spans.first().text)
            assertEquals("Lab 1", table.rows[2].cells[1].spans.first().text)
            assertTrue(table.rows[2].cells[2].spans.isEmpty())

            assertEquals(3, table.rows[3].cells.size)
            assertEquals("15.10.2026", table.rows[3].cells[0].spans.first().text)
            assertEquals("Lab 2", table.rows[3].cells[1].spans.first().text)
            assertTrue(table.rows[3].cells[2].spans.isEmpty())
        }
    }

    @Test
    fun parsesUnclosedTdAndTrTagsWithoutCollapsingColumns() {
        val malformed = """
            <table>
              <tr><td>Termin<td>Ćwiczenie<td>Prowadzący
              <tr><td>1.10.2026<td>Wprowadzenie 1<td>JK
            </table>
        """.trimIndent()

        val blocks = MoodleHtmlParser.parse(malformed)
        assertEquals(1, blocks.size)
        val table = assertIs<MoodleHtmlBlock.Table>(blocks[0])
        assertEquals(2, table.rows.size)
        assertEquals(listOf("Termin", "Ćwiczenie", "Prowadzący"), table.rows[0].cells.map { it.spans.first().text })
        assertEquals(listOf("1.10.2026", "Wprowadzenie 1", "JK"), table.rows[1].cells.map { it.spans.first().text })
    }
}
