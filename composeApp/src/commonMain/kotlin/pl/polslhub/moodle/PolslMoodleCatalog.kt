package pl.polslhub.moodle

import io.ktor.http.URLProtocol
import io.ktor.http.Url

/**
 * Metadata for a live-verified mobile-enabled Polsl Moodle instance under platforma.polsl.pl.
 */
data class MoodleFacultyPreset(
    val slug: String,
    val displayName: String,
    val baseUrl: String,
    val category: String,
)

/**
 * Catalog of Polsl Moodle instances with strict host validation (platforma.polsl.pl only).
 */
object PolslMoodleCatalog {

    const val ALLOWED_HOST: String = "platforma.polsl.pl"
    const val CATEGORY_FACULTIES: String = "Wydziały"
    const val CATEGORY_UNITS: String = "Jednostki i centra"

    /**
     * Instances where mobile web services are confirmed disabled (`enablemobilewebservice = 0`)
     * or that redirect to a disabled instance (`rr9` -> `bkzp`).
     */
    val disabledSlugs: Set<String> = setOf("ks", "cos", "bkzp", "rr9")

    private val slugRegex = Regex("^[a-z0-9][a-z0-9_-]*$")

    /**
     * All 29 live-verified mobile-enabled Polsl Moodle instances (`enablemobilewebservice = 1`).
     */
    val presets: List<MoodleFacultyPreset> = listOf(
        // Academic Faculties (13 faculties + 3 additional AEiI instances)
        MoodleFacultyPreset(
            slug = "rar",
            displayName = "Wydział Architektury",
            baseUrl = "https://platforma.polsl.pl/rar",
            category = CATEGORY_FACULTIES,
        ),
        MoodleFacultyPreset(
            slug = "rau",
            displayName = "Wydział AEiI (rau)",
            baseUrl = "https://platforma.polsl.pl/rau",
            category = CATEGORY_FACULTIES,
        ),
        MoodleFacultyPreset(
            slug = "rau1",
            displayName = "Wydział AEiI — rau1",
            baseUrl = "https://platforma.polsl.pl/rau1",
            category = CATEGORY_FACULTIES,
        ),
        MoodleFacultyPreset(
            slug = "rau2",
            displayName = "Wydział AEiI — rau2",
            baseUrl = "https://platforma.polsl.pl/rau2",
            category = CATEGORY_FACULTIES,
        ),
        MoodleFacultyPreset(
            slug = "rau3",
            displayName = "Wydział AEiI — rau3",
            baseUrl = "https://platforma.polsl.pl/rau3",
            category = CATEGORY_FACULTIES,
        ),
        MoodleFacultyPreset(
            slug = "rb",
            displayName = "Wydział Budownictwa",
            baseUrl = "https://platforma.polsl.pl/rb",
            category = CATEGORY_FACULTIES,
        ),
        MoodleFacultyPreset(
            slug = "rch",
            displayName = "Wydział Chemiczny",
            baseUrl = "https://platforma.polsl.pl/rch",
            category = CATEGORY_FACULTIES,
        ),
        MoodleFacultyPreset(
            slug = "re",
            displayName = "Wydział Elektryczny",
            baseUrl = "https://platforma.polsl.pl/re",
            category = CATEGORY_FACULTIES,
        ),
        MoodleFacultyPreset(
            slug = "rg",
            displayName = "Wydział Górnictwa, Inżynierii Bezpieczeństwa i Automatyki Przemysłowej",
            baseUrl = "https://platforma.polsl.pl/rg",
            category = CATEGORY_FACULTIES,
        ),
        MoodleFacultyPreset(
            slug = "rib",
            displayName = "Wydział Inżynierii Biomedycznej",
            baseUrl = "https://platforma.polsl.pl/rib",
            category = CATEGORY_FACULTIES,
        ),
        MoodleFacultyPreset(
            slug = "rm",
            displayName = "Wydział Inżynierii Materiałowej i Cyfryzacji Przemysłu",
            baseUrl = "https://platforma.polsl.pl/rm",
            category = CATEGORY_FACULTIES,
        ),
        MoodleFacultyPreset(
            slug = "rie",
            displayName = "Wydział Inżynierii Środowiska i Energetyki",
            baseUrl = "https://platforma.polsl.pl/rie",
            category = CATEGORY_FACULTIES,
        ),
        MoodleFacultyPreset(
            slug = "rms",
            displayName = "Wydział Matematyki Stosowanej",
            baseUrl = "https://platforma.polsl.pl/rms",
            category = CATEGORY_FACULTIES,
        ),
        MoodleFacultyPreset(
            slug = "rmt",
            displayName = "Wydział Mechaniczny Technologiczny",
            baseUrl = "https://platforma.polsl.pl/rmt",
            category = CATEGORY_FACULTIES,
        ),
        MoodleFacultyPreset(
            slug = "roz",
            displayName = "Wydział Organizacji i Zarządzania",
            baseUrl = "https://platforma.polsl.pl/roz",
            category = CATEGORY_FACULTIES,
        ),
        MoodleFacultyPreset(
            slug = "rt",
            displayName = "Wydział Transportu i Inżynierii Lotniczej",
            baseUrl = "https://platforma.polsl.pl/rt",
            category = CATEGORY_FACULTIES,
        ),
        // 13 Institutes, Centers & Other Active Units
        MoodleFacultyPreset(
            slug = "rif",
            displayName = "Instytut Fizyki - Centrum Naukowo-Dydaktyczne",
            baseUrl = "https://platforma.polsl.pl/rif",
            category = CATEGORY_UNITS,
        ),
        MoodleFacultyPreset(
            slug = "sjo",
            displayName = "Studium Języków Obcych",
            baseUrl = "https://platforma.polsl.pl/sjo",
            category = CATEGORY_UNITS,
        ),
        MoodleFacultyPreset(
            slug = "bps",
            displayName = "Biblioteka Politechniki Śląskiej",
            baseUrl = "https://platforma.polsl.pl/bps",
            category = CATEGORY_UNITS,
        ),
        MoodleFacultyPreset(
            slug = "os",
            displayName = "Ośrodek Sportu",
            baseUrl = "https://platforma.polsl.pl/os",
            category = CATEGORY_UNITS,
        ),
        MoodleFacultyPreset(
            slug = "sbiz",
            displayName = "Szkoła Biznesu",
            baseUrl = "https://platforma.polsl.pl/sbiz",
            category = CATEGORY_UNITS,
        ),
        MoodleFacultyPreset(
            slug = "sd",
            displayName = "Szkoła Doktorów",
            baseUrl = "https://platforma.polsl.pl/sd",
            category = CATEGORY_UNITS,
        ),
        MoodleFacultyPreset(
            slug = "cpn",
            displayName = "Centrum Popularyzacji Nauki",
            baseUrl = "https://platforma.polsl.pl/cpn",
            category = CATEGORY_UNITS,
        ),
        MoodleFacultyPreset(
            slug = "cnk",
            displayName = "Centrum Nowoczesnego Kształcenia",
            baseUrl = "https://platforma.polsl.pl/cnk",
            category = CATEGORY_UNITS,
        ),
        MoodleFacultyPreset(
            slug = "ckklc",
            displayName = "Centrum Kształcenia Kadr Lotnictwa Cywilnego Europy Środkowo-Wschodniej",
            baseUrl = "https://platforma.polsl.pl/ckklc",
            category = CATEGORY_UNITS,
        ),
        MoodleFacultyPreset(
            slug = "cze",
            displayName = "Centrum Zdalnej Edukacji",
            baseUrl = "https://platforma.polsl.pl/cze",
            category = CATEGORY_UNITS,
        ),
        MoodleFacultyPreset(
            slug = "bhp",
            displayName = "Inspektorat BHP",
            baseUrl = "https://platforma.polsl.pl/bhp",
            category = CATEGORY_UNITS,
        ),
        MoodleFacultyPreset(
            slug = "bk",
            displayName = "Biuro Karier",
            baseUrl = "https://platforma.polsl.pl/bk",
            category = CATEGORY_UNITS,
        ),
        MoodleFacultyPreset(
            slug = "rr",
            displayName = "Projekty POWER 3.5",
            baseUrl = "https://platforma.polsl.pl/rr",
            category = CATEGORY_UNITS,
        ),
    )

    val faculties: List<MoodleFacultyPreset>
        get() = presets.filter { it.category == CATEGORY_FACULTIES }

    val units: List<MoodleFacultyPreset>
        get() = presets.filter { it.category == CATEGORY_UNITS }

    fun findBySlug(slug: String): MoodleFacultyPreset? {
        val normalized = slug.trim().trim('/').lowercase()
        return presets.firstOrNull { it.slug == normalized }
    }

    fun isDisabledSlug(slug: String): Boolean =
        slug.trim().trim('/').lowercase() in disabledSlugs

    /**
     * Normalizes either a faculty slug (e.g. `"rau"`) or a full/deep URL
     * (e.g. `"https://platforma.polsl.pl/rau2/my/courses.php"`) into `"https://platforma.polsl.pl/<slug>"`.
     *
     * Strictly rejects non-`platforma.polsl.pl` hosts, userinfo, queries, fragments, empty root paths,
     * traversal segments, and known mobile-disabled slugs (`ks`, `cos`, `bkzp`, `rr9`).
     */
    fun normalizeBaseUrl(input: String): String {
        val trimmed = input.trim()
        require(trimmed.isNotEmpty()) { "Adres lub identyfikator wydziału Moodle nie może być pusty." }

        val slug = if ("://" !in trimmed) {
            if (trimmed.startsWith("$ALLOWED_HOST/", ignoreCase = true)) {
                extractSlugFromUrl("https://$trimmed")
            } else {
                require(!trimmed.equals(ALLOWED_HOST, ignoreCase = true)) {
                    "Adres Moodle musi wskazywać konkretną instancję wydziałową, np. https://$ALLOWED_HOST/rau"
                }
                val candidate = trimmed.trim('/').lowercase()
                require(candidate.isNotEmpty() && slugRegex.matches(candidate)) {
                    "Nieprawidłowy adres lub slug Moodle: '$trimmed'. Dozwolony jest wyłącznie host $ALLOWED_HOST."
                }
                candidate
            }
        } else {
            extractSlugFromUrl(trimmed)
        }

        require(!isDisabledSlug(slug)) {
            "Instancja Moodle '$slug' ma wyłączone usługi mobilne (Web Services) na $ALLOWED_HOST."
        }

        return "https://$ALLOWED_HOST/$slug"
    }

    private fun extractSlugFromUrl(rawUrl: String): String {
        val parsed = parseStrictPolslUrl(rawUrl)
        require(parsed.parameters.isEmpty() && parsed.fragment.isEmpty()) {
            "Bazowy adres Moodle nie może zawierać parametrów ani fragmentu URL."
        }
        require(".." !in parsed.encodedPath) {
            "Nieprawidłowa ścieżka instancji Moodle."
        }
        val segments = parsed.segments.filter { it.isNotEmpty() }
        require(segments.isNotEmpty()) {
            "Adres Moodle musi wskazywać konkretną instancję wydziałową, np. https://$ALLOWED_HOST/rau"
        }
        require(segments.none { it == "." || it == ".." }) {
            "Nieprawidłowa ścieżka instancji Moodle."
        }
        val candidate = segments.first().lowercase()
        require(slugRegex.matches(candidate)) {
            "Nieprawidłowa ścieżka instancji Moodle: '$candidate'."
        }
        return candidate
    }

    /**
     * Extracts the validated lowercase slug from a slug or `platforma.polsl.pl` base URL.
     */
    fun extractSlug(input: String): String =
        normalizeBaseUrl(input).substringAfterLast('/')

    /**
     * Validates that a file or endpoint URL strictly targets `https://platforma.polsl.pl/...`
     * with no userinfo/credentials embedded in the URL.
     */
    fun validatePolslUrl(url: String): String {
        val trimmed = url.trim()
        require(trimmed.isNotEmpty()) { "Adres URL Moodle nie może być pusty." }
        parseStrictPolslUrl(trimmed, requireHttps = true)
        return trimmed
    }

    private fun parseStrictPolslUrl(rawUrl: String, requireHttps: Boolean = false): Url {
        val parsed = try {
            Url(rawUrl)
        } catch (e: Exception) {
            throw IllegalArgumentException("Nieprawidłowy adres URL Moodle.", e)
        }
        val validProtocol = if (requireHttps) {
            parsed.protocol == URLProtocol.HTTPS
        } else {
            parsed.protocol == URLProtocol.HTTPS || parsed.protocol == URLProtocol.HTTP
        }
        require(validProtocol) {
            if (requireHttps) {
                "Dozwolony jest wyłącznie bezpieczny protokół HTTPS dla $ALLOWED_HOST."
            } else {
                "Dozwolony jest wyłącznie protokół HTTPS/HTTP dla $ALLOWED_HOST."
            }
        }
        require(parsed.host.equals(ALLOWED_HOST, ignoreCase = true)) {
            "Niedozwolony host '${parsed.host}'. PolslHub łączy się wyłącznie z $ALLOWED_HOST."
        }
        require(parsed.user == null && parsed.password == null) {
            "Adres URL Moodle nie może zawierać danych logowania."
        }
        val port = parsed.specifiedPort
        require(port == 0 || port == parsed.protocol.defaultPort) {
            "Niedozwolony port w adresie Moodle."
        }
        return parsed
    }
}
