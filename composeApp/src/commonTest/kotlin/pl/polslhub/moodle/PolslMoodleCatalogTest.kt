package pl.polslhub.moodle

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PolslMoodleCatalogTest {

    @Test
    fun catalogContainsAllExpectedFacultiesAndActiveUnitsAndExcludesDisabled() {
        val slugs = PolslMoodleCatalog.presets.map { it.slug }.toSet()

        val expectedFaculties = listOf(
            "rar", "rau", "rau1", "rau2", "rau3", "rb", "rch", "re", "rg", "rib",
            "rm", "rie", "rms", "rmt", "roz", "rt",
        )
        for (faculty in expectedFaculties) {
            assertTrue(faculty in slugs, "Expected faculty '$faculty' to be in catalog")
        }
        assertEquals(16, PolslMoodleCatalog.faculties.size)

        val expectedUnits = listOf(
            "rif", "sjo", "bps", "os", "sbiz", "sd", "cpn",
            "cnk", "ckklc", "cze", "bhp", "bk", "rr",
        )
        for (unit in expectedUnits) {
            assertTrue(unit in slugs, "Expected unit '$unit' to be in catalog")
        }
        assertEquals(13, PolslMoodleCatalog.units.size)
        assertEquals(29, PolslMoodleCatalog.presets.size)

        for (disabled in listOf("ks", "cos", "bkzp", "rr9")) {
            assertFalse(disabled in slugs, "Disabled slug '$disabled' must not be in presets")
            assertTrue(PolslMoodleCatalog.isDisabledSlug(disabled))
            assertNull(PolslMoodleCatalog.findBySlug(disabled))
        }

        val rau = PolslMoodleCatalog.findBySlug("rau")
        assertNotNull(rau)
        assertEquals("https://platforma.polsl.pl/rau", rau.baseUrl)
        assertEquals(PolslMoodleCatalog.CATEGORY_FACULTIES, rau.category)

        val rau2 = PolslMoodleCatalog.findBySlug("rau2")
        assertNotNull(rau2)
        assertEquals("https://platforma.polsl.pl/rau2", rau2.baseUrl)
        assertEquals(PolslMoodleCatalog.CATEGORY_FACULTIES, rau2.category)
    }

    @Test
    fun normalizeBaseUrlAcceptsSlugsAndValidUrls() {
        assertEquals("https://platforma.polsl.pl/rau", PolslMoodleCatalog.normalizeBaseUrl("rau"))
        assertEquals("https://platforma.polsl.pl/rau", PolslMoodleCatalog.normalizeBaseUrl(" /RAU/ "))
        assertEquals("https://platforma.polsl.pl/rau2", PolslMoodleCatalog.normalizeBaseUrl("rau2"))
        assertEquals(
            "https://platforma.polsl.pl/rau",
            PolslMoodleCatalog.normalizeBaseUrl("https://platforma.polsl.pl/rau/"),
        )
        assertEquals(
            "https://platforma.polsl.pl/rau2",
            PolslMoodleCatalog.normalizeBaseUrl("https://platforma.polsl.pl/rau2/my/courses.php"),
        )
        assertEquals(
            "https://platforma.polsl.pl/rau2",
            PolslMoodleCatalog.normalizeBaseUrl("platforma.polsl.pl/rau2/my/courses.php"),
        )
        assertEquals(
            "https://platforma.polsl.pl/sjo",
            PolslMoodleCatalog.normalizeBaseUrl("http://platforma.polsl.pl/sjo/"),
        )
        assertEquals(
            "https://platforma.polsl.pl/rm",
            PolslMoodleCatalog.normalizeBaseUrl("platforma.polsl.pl/rm"),
        )
        assertEquals("rau", PolslMoodleCatalog.extractSlug("https://platforma.polsl.pl/rau/"))
        assertEquals(
            "rau2",
            PolslMoodleCatalog.extractSlug("https://platforma.polsl.pl/rau2/my/courses.php"),
        )
    }

    @Test
    fun normalizeBaseUrlRejectsExternalHostsDisabledSlugsAndMalformedInputs() {
        val invalidInputs = listOf(
            "",
            "   ",
            "https://evil.com/rau",
            "https://platforma.polsl.pl.evil.com/rau",
            "https://user:pass@platforma.polsl.pl/rau",
            "https://platforma.polsl.pl/",
            "https://platforma.polsl.pl",
            "https://platforma.polsl.pl/rau/../admin",
            "https://platforma.polsl.pl/rau?token=abc",
            "https://platforma.polsl.pl/rau#frag",
            "ftp://platforma.polsl.pl/rau",
            "rau/../admin",
            "ks",
            "cos",
            "bkzp",
            "rr9",
            "https://platforma.polsl.pl/ks/",
            "https://platforma.polsl.pl/ks/my/courses.php",
        )
        for (input in invalidInputs) {
            assertFailsWith<IllegalArgumentException>("Expected rejection for '$input'") {
                PolslMoodleCatalog.normalizeBaseUrl(input)
            }
        }
    }

    @Test
    fun validatePolslUrlRequiresHttpsAndPolslHost() {
        val valid = "https://platforma.polsl.pl/rau/webservice/pluginfile.php/123/file.pdf?forcedownload=1"
        assertEquals(valid, PolslMoodleCatalog.validatePolslUrl(valid))

        assertFailsWith<IllegalArgumentException> {
            PolslMoodleCatalog.validatePolslUrl("http://platforma.polsl.pl/rau/file.pdf")
        }
        assertFailsWith<IllegalArgumentException> {
            PolslMoodleCatalog.validatePolslUrl("https://attacker.example/file.pdf")
        }
        assertFailsWith<IllegalArgumentException> {
            PolslMoodleCatalog.validatePolslUrl("https://u:p@platforma.polsl.pl/rau/file.pdf")
        }
    }
}
