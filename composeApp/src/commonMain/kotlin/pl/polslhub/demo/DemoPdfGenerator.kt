package pl.polslhub.demo

/**
 * Pure-Kotlin generator for a small, valid PDF 1.4 document used by demo mode when a user
 * opens or saves a fake Moodle PDF attachment (no network calls, no bundled binary file).
 */
object DemoPdfGenerator {

    fun generate(
        title: String,
        lines: List<String> = defaultLines(),
    ): ByteArray {
        val sanitizedTitle = toPdfAscii(title)
        val bodyLines = lines.map { toPdfAscii(it) }

        val contentStream = buildString {
            appendLine("BT")
            appendLine("/F1 18 Tf")
            appendLine("50 780 Td")
            appendLine("(${escapePdfString(sanitizedTitle)}) Tj")
            appendLine("/F1 11 Tf")
            appendLine("0 -28 Td")
            appendLine("16 TL")
            for (line in bodyLines) {
                appendLine("(${escapePdfString(line)}) Tj T*")
            }
            appendLine("ET")
        }.encodeToByteArray()

        val objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R >>".encodeToByteArray(),
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>".encodeToByteArray(),
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>"
                .encodeToByteArray(),
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>".encodeToByteArray(),
            buildStreamObject(contentStream),
        )

        val header = "%PDF-1.4\n".encodeToByteArray()
        val offsets = IntArray(objects.size + 1)
        val chunks = mutableListOf(header)
        var cursor = header.size

        objects.forEachIndexed { index, objBody ->
            offsets[index + 1] = cursor
            val prefix = "${index + 1} 0 obj\n".encodeToByteArray()
            val suffix = "\nendobj\n".encodeToByteArray()
            chunks.add(prefix)
            chunks.add(objBody)
            chunks.add(suffix)
            cursor += prefix.size + objBody.size + suffix.size
        }

        val xrefOffset = cursor
        val xref = buildString {
            append("xref\n")
            append("0 ${objects.size + 1}\n")
            append("0000000000 65535 f \n")
            for (i in 1..objects.size) {
                append(offsets[i].toString().padStart(10, '0'))
                append(" 00000 n \n")
            }
            append("trailer\n")
            append("<< /Size ${objects.size + 1} /Root 1 0 R >>\n")
            append("startxref\n")
            append("$xrefOffset\n")
            append("%%EOF\n")
        }.encodeToByteArray()
        chunks.add(xref)

        val totalSize = chunks.sumOf { it.size }
        val result = ByteArray(totalSize)
        var pos = 0
        for (chunk in chunks) {
            chunk.copyInto(result, destinationOffset = pos)
            pos += chunk.size
        }
        return result
    }

    private fun buildStreamObject(stream: ByteArray): ByteArray {
        val head = "<< /Length ${stream.size} >>\nstream\n".encodeToByteArray()
        val tail = "\nendstream".encodeToByteArray()
        val out = ByteArray(head.size + stream.size + tail.size)
        head.copyInto(out, 0)
        stream.copyInto(out, head.size)
        tail.copyInto(out, head.size + stream.size)
        return out
    }

    private fun escapePdfString(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '(' -> append("\\(")
                ')' -> append("\\)")
                else -> append(ch)
            }
        }
    }

    /** Maps Polish diacritics to ASCII so standard Helvetica Type1 renders cleanly everywhere. */
    internal fun toPdfAscii(value: String): String = buildString(value.length) {
        for (ch in value) {
            append(
                when (ch) {
                    'ą' -> 'a'
                    'ć' -> 'c'
                    'ę' -> 'e'
                    'ł' -> 'l'
                    'ń' -> 'n'
                    'ó' -> 'o'
                    'ś' -> 's'
                    'ź', 'ż' -> 'z'
                    'Ą' -> 'A'
                    'Ć' -> 'C'
                    'Ę' -> 'E'
                    'Ł' -> 'L'
                    'Ń' -> 'N'
                    'Ó' -> 'O'
                    'Ś' -> 'S'
                    'Ź', 'Ż' -> 'Z'
                    '—', '–' -> '-'
                    '„', '”' -> '"'
                    '’' -> '\''
                    '•' -> '*'
                    else -> if (ch.code in 32..126) ch else ' '
                },
            )
        }
    }

    private fun defaultLines(): List<String> = listOf(
        "Politechnika Slaska - Wydzial AEiI",
        "Informatyka, semestr 5 (TRYB DEMO)",
        "",
        "Ten dokument PDF zostal wygenerowany lokalnie przez tryb demo.",
        "Nie wykonano zadnego polaczenia sieciowego do Moodle ani USOS.",
        "",
        "Zakres przykladowych materialow:",
        "1. Algorytmy grafowe - najkrotsze sciezki i drzewa rozpinajace",
        "2. Normalizacja baz danych oraz indeksy B-tree",
        "3. Synchronizacja watkow i zakleszczenia w systemach operacyjnych",
        "4. Protokoly warstwy transportowej TCP/UDP i routing",
    )
}
