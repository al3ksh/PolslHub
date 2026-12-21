package pl.polslhub.update

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

const val RELEASES_REPO = "al3ksh/PolslHub"
const val LATEST_RELEASE_URL = "https://api.github.com/repos/$RELEASES_REPO/releases/latest"
const val CHECKSUMS_ASSET_NAME = "SHA256SUMS.txt"

data class ReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val size: Long,
)

data class ReleaseInfo(
    val tag: String,
    val version: String,
    val notes: String,
    val htmlUrl: String,
    val assets: List<ReleaseAsset>,
)

@Serializable
private data class GhAsset(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0,
)

@Serializable
private data class GhRelease(
    @SerialName("tag_name") val tagName: String = "",
    val body: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GhAsset> = emptyList(),
)

/** Talks to the GitHub Releases API. Pure parsing helpers live in the companion for unit testing. */
class UpdateChecker(
    private val httpClient: HttpClient,
    private val currentVersion: String,
    private val latestUrl: String = LATEST_RELEASE_URL,
) {
    /**
     * Returns the latest release if it is newer than [currentVersion], null when up to date.
     * Throws on network / HTTP / parsing failure so callers can decide whether to surface it.
     */
    suspend fun checkForUpdate(): ReleaseInfo? = withContext(Dispatchers.IO) {
        val response = httpClient.get(latestUrl) {
            header(HttpHeaders.Accept, "application/vnd.github+json")
            header(HttpHeaders.UserAgent, "PolslHub-Updater")
        }
        if (!response.status.isSuccess()) {
            error("GitHub API: HTTP ${response.status.value}")
        }
        val release = parseRelease(response.bodyAsText()) ?: return@withContext null
        release.takeIf { SemVer.isNewer(it.version, currentVersion) }
    }

    /**
     * Downloads and parses SHA256SUMS.txt. Returns null only when the release lists no checksums
     * asset; throws when the asset is listed but untrusted or cannot be fetched.
     */
    suspend fun fetchChecksums(release: ReleaseInfo): Map<String, String>? = withContext(Dispatchers.IO) {
        val asset = release.assets.firstOrNull { it.name == CHECKSUMS_ASSET_NAME } ?: return@withContext null
        if (!isTrustedDownloadUrl(asset.downloadUrl)) {
            error("Nieprawidłowy adres pliku sum kontrolnych ($CHECKSUMS_ASSET_NAME).")
        }
        val response = try {
            httpClient.get(asset.downloadUrl) {
                header(HttpHeaders.UserAgent, "PolslHub-Updater")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            throw IllegalStateException("Nie udało się pobrać pliku sum kontrolnych ($CHECKSUMS_ASSET_NAME).", t)
        }
        if (!response.status.isSuccess()) {
            error("Nie udało się pobrać pliku sum kontrolnych ($CHECKSUMS_ASSET_NAME, HTTP ${response.status.value}).")
        }
        parseSha256Sums(response.bodyAsText())
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true; isLenient = true }
        private val SUM_LINE = Regex("""^([0-9a-fA-F]{64})\s+\*?(.+)$""")

        /** Parses a "releases/latest" payload. Drafts, pre-releases and unparsable tags yield null. */
        fun parseRelease(payload: String): ReleaseInfo? {
            val gh = runCatching { json.decodeFromString(GhRelease.serializer(), payload) }.getOrNull() ?: return null
            if (gh.draft || gh.prerelease) return null
            val version = SemVer.parse(gh.tagName)?.toString() ?: return null
            return ReleaseInfo(
                tag = gh.tagName,
                version = version,
                notes = gh.body.orEmpty().trim(),
                htmlUrl = gh.htmlUrl,
                assets = gh.assets.map { ReleaseAsset(it.name, it.browserDownloadUrl, it.size) },
            )
        }

        /** Picks the installable asset for a platform by file extension (e.g. ".msi", ".apk"). */
        fun selectAsset(assets: List<ReleaseAsset>, extension: String?): ReleaseAsset? {
            if (extension.isNullOrBlank()) return null
            return assets.firstOrNull {
                it.name.endsWith(extension, ignoreCase = true) && isTrustedDownloadUrl(it.downloadUrl)
            }
        }

        /** Parses `sha256sum` output ("<hex>  <name>" or "<hex> *<name>") into name -> lowercase hex. */
        fun parseSha256Sums(text: String): Map<String, String> {
            val result = LinkedHashMap<String, String>()
            for (line in text.lineSequence()) {
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
                val m = SUM_LINE.matchEntire(trimmed) ?: continue
                val name = m.groupValues[2].trim().removePrefix("./")
                result[name] = m.groupValues[1].lowercase()
            }
            return result
        }

        /** Only HTTPS downloads from this repository's GitHub releases are accepted as update payloads. */
        fun isTrustedDownloadUrl(url: String): Boolean =
            url.startsWith("https://github.com/$RELEASES_REPO/releases/download/")
    }
}
