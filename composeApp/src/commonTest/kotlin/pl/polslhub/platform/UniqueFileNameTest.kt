package pl.polslhub.platform

import kotlin.test.Test
import kotlin.test.assertEquals

class UniqueFileNameTest {
    @Test fun freeNameIsKept() = assertEquals("a.pdf", uniqueFileName("a.pdf") { false })

    @Test fun takenNameGetsCounter() =
        assertEquals("a (1).pdf", uniqueFileName("a.pdf") { it == "a.pdf" })

    @Test fun counterSkipsTakenOnes() {
        val taken = setOf("a.pdf", "a (1).pdf", "a (2).pdf")
        assertEquals("a (3).pdf", uniqueFileName("a.pdf") { it in taken })
    }

    @Test fun noExtension() = assertEquals("notes (1)", uniqueFileName("notes") { it == "notes" })

    @Test fun onlyLastExtensionSplit() =
        assertEquals("a.tar (1).gz", uniqueFileName("a.tar.gz") { it == "a.tar.gz" })

    @Test fun dotfileHasNoExtension() = assertEquals(".bashrc (1)", uniqueFileName(".bashrc") { it == ".bashrc" })
}
