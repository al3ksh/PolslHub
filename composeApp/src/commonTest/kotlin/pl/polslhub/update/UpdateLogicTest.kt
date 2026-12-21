package pl.polslhub.update

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpdateLogicTest {

    @Test
    fun semverParsesPrefixAndPartialVersions() {
        assertEquals(SemVer(1, 2, 3), SemVer.parse("v1.2.3"))
        assertEquals(SemVer(1, 2, 0), SemVer.parse("1.2"))
        assertEquals(SemVer(1, 0, 0, "rc.1"), SemVer.parse("1.0.0-rc.1+build5"))
        assertNull(SemVer.parse("abc"))
        assertNull(SemVer.parse(null))
    }

    @Test
    fun semverComparison() {
        assertTrue(SemVer.isNewer("1.1.0", "1.0.0"))
        assertTrue(SemVer.isNewer("v1.0.10", "1.0.9"))
        assertTrue(SemVer.isNewer("2.0.0", "1.99.99"))
        assertFalse(SemVer.isNewer("1.0.0", "1.0.0"))
        assertFalse(SemVer.isNewer("0.9.0", "1.0.0"))
        assertFalse(SemVer.isNewer("garbage", "1.0.0"))
        // pre-release is older than its release
        assertTrue(SemVer.isNewer("1.0.0", "1.0.0-rc.1"))
        assertFalse(SemVer.isNewer("1.0.0-rc.1", "1.0.0"))
        assertTrue(SemVer.isNewer("1.0.0-rc.2", "1.0.0-rc.1"))
    }

    private val base = "https://github.com/al3ksh/PolslHub/releases/download/v1.1.0/"

    private fun asset(name: String, url: String = base + name) = ReleaseAsset(name, url, 10)

    @Test
    fun selectAssetByExtension() {
        val assets = listOf(
            asset("PolslHub-1.1.0.deb"),
            asset("PolslHub-1.1.0.msi"),
            asset("PolslHub-1.1.0.apk"),
            asset("SHA256SUMS.txt"),
        )
        assertEquals("PolslHub-1.1.0.msi", UpdateChecker.selectAsset(assets, ".msi")?.name)
        assertEquals("PolslHub-1.1.0.apk", UpdateChecker.selectAsset(assets, ".APK")?.name)
        assertNull(UpdateChecker.selectAsset(assets, ".exe"))
        assertNull(UpdateChecker.selectAsset(assets, null))
    }

    @Test
    fun selectAssetRejectsUntrustedUrls() {
        val evil = asset("PolslHub-1.1.0.msi", "https://evil.example.com/PolslHub-1.1.0.msi")
        assertNull(UpdateChecker.selectAsset(listOf(evil), ".msi"))
    }

    @Test
    fun parseSha256Sums() {
        val hash1 = "a".repeat(64)
        val hash2 = "B".repeat(64)
        val text = """
            # comment
            $hash1  PolslHub-1.1.0.msi
            $hash2 *PolslHub-1.1.0.apk

            not a hash line
            ${"c".repeat(63)}  too-short.bin
        """.trimIndent()
        val sums = UpdateChecker.parseSha256Sums(text)
        assertEquals(2, sums.size)
        assertEquals(hash1, sums["PolslHub-1.1.0.msi"])
        assertEquals("b".repeat(64), sums["PolslHub-1.1.0.apk"])
    }

    private fun payload(tag: String, draft: Boolean = false, prerelease: Boolean = false) = """
        {"tag_name":"$tag","draft":$draft,"prerelease":$prerelease,"body":"Notes","html_url":"https://github.com/al3ksh/PolslHub/releases/tag/$tag",
         "assets":[{"name":"PolslHub-1.1.0.msi","browser_download_url":"${base}PolslHub-1.1.0.msi","size":123}],
         "unknown":"ignored"}
    """.trimIndent()

    @Test
    fun parseReleaseAcceptsStable() {
        val release = assertNotNull(UpdateChecker.parseRelease(payload("v1.1.0")))
        assertEquals("1.1.0", release.version)
        assertEquals("Notes", release.notes)
        assertEquals(1, release.assets.size)
    }

    @Test
    fun parseReleaseIgnoresDraftsPrereleasesAndBadTags() {
        assertNull(UpdateChecker.parseRelease(payload("v1.1.0", draft = true)))
        assertNull(UpdateChecker.parseRelease(payload("v1.1.0", prerelease = true)))
        assertNull(UpdateChecker.parseRelease(payload("nightly")))
        assertNull(UpdateChecker.parseRelease("not json"))
    }

    @Test
    fun pendingUpdateBadgeAndBusyFollowPhase() {
        val release = assertNotNull(UpdateChecker.parseRelease(payload("v1.1.1")))
        val idle = UpdateUiState(supported = true, currentVersion = "1.1.0", available = release)
        assertTrue(idle.hasPendingUpdate)
        assertFalse(idle.isBusy)
        assertTrue(idle.copy(phase = UpdatePhase.Downloading(0.25f)).isBusy)
        assertTrue(idle.copy(phase = UpdatePhase.Installing).isBusy)
        assertFalse(idle.copy(phase = UpdatePhase.Downloaded("x.apk")).isBusy)
        assertTrue(idle.copy(phase = UpdatePhase.Downloaded("x.apk")).hasPendingUpdate)
        assertFalse(idle.copy(available = null).hasPendingUpdate)
        assertFalse(idle.copy(supported = false).hasPendingUpdate)
    }

    @Test
    fun fetchChecksumsRejectsFailedOrUntrustedAssetAndRethrowsCancellation() = runTest {
        val msiUrl = "${base}PolslHub-1.1.0.msi"
        val sumsUrl = "${base}SHA256SUMS.txt"

        // No SHA256SUMS.txt listed -> null (keeps existing behaviour)
        val noSumsRelease = ReleaseInfo("v1.1.0", "1.1.0", "", "https://github.com/al3ksh/PolslHub/releases/tag/v1.1.0", listOf(ReleaseAsset("PolslHub-1.1.0.msi", msiUrl, 4)))
        val okClient = HttpClient(MockEngine { respond("ok", HttpStatusCode.OK) })
        assertNull(UpdateChecker(okClient, "1.0.0").fetchChecksums(noSumsRelease))

        // Listed SHA256SUMS.txt with HTTP 500 -> throws
        val withSums = noSumsRelease.copy(assets = noSumsRelease.assets + ReleaseAsset(CHECKSUMS_ASSET_NAME, sumsUrl, 100))
        val failClient = HttpClient(MockEngine { respond("err", HttpStatusCode.InternalServerError) })
        assertFailsWith<IllegalStateException> {
            UpdateChecker(failClient, "1.0.0").fetchChecksums(withSums)
        }

        // Listed SHA256SUMS.txt with untrusted URL -> throws
        val untrusted = noSumsRelease.copy(assets = noSumsRelease.assets + ReleaseAsset(CHECKSUMS_ASSET_NAME, "https://evil.example.com/SHA256SUMS.txt", 100))
        assertFailsWith<IllegalStateException> {
            UpdateChecker(okClient, "1.0.0").fetchChecksums(untrusted)
        }

        // CancellationException is rethrown instead of swallowed
        val cancelClient = HttpClient(MockEngine { throw CancellationException("cancelled") })
        assertFailsWith<CancellationException> {
            UpdateChecker(cancelClient, "1.0.0").fetchChecksums(withSums)
        }
    }

    @Test
    fun controllerFailsWhenListedChecksumsLackAssetLine() = runTest {
        val msiUrl = "${base}PolslHub-1.1.0.msi"
        val sumsUrl = "${base}SHA256SUMS.txt"
        val releaseJson = """
            {"tag_name":"v1.1.0","body":"Notes","html_url":"https://github.com/al3ksh/PolslHub/releases/tag/v1.1.0",
             "assets":[
               {"name":"PolslHub-1.1.0.msi","browser_download_url":"$msiUrl","size":4},
               {"name":"SHA256SUMS.txt","browser_download_url":"$sumsUrl","size":100}
             ]}
        """.trimIndent()
        val client = HttpClient(MockEngine { req ->
            when (req.url.toString()) {
                LATEST_RELEASE_URL -> respond(releaseJson, HttpStatusCode.OK)
                sumsUrl -> respond("${"a".repeat(64)}  PolslHub-1.1.0.apk\n", HttpStatusCode.OK)
                msiUrl -> respond(byteArrayOf(1, 2, 3, 4), HttpStatusCode.OK)
                else -> respond("missing", HttpStatusCode.NotFound)
            }
        })
        val fakeSink = object : UpdateSink {
            override val path: String = "fake.msi"
            override fun write(buffer: ByteArray, offset: Int, length: Int) = Unit
            override fun close() = Unit
            override fun sha256Hex(): String = "b".repeat(64)
            override fun delete() = Unit
        }
        val fakeInstaller = object : UpdateInstaller {
            override val installExtension: String = ".msi"
            override fun createSink(fileName: String): UpdateSink = fakeSink
            override fun install(path: String): InstallOutcome = InstallOutcome.Started
        }
        val memSettings = object : UpdateSettingsStore {
            private val map = mutableMapOf<String, String>()
            override fun get(key: String): String? = map[key]
            override fun put(key: String, value: String) { map[key] = value }
        }
        val controller = UpdateController(
            scope = this,
            httpClient = client,
            installer = fakeInstaller,
            settings = memSettings,
            currentVersion = "1.0.0",
            openUrl = {},
            clockMillis = { 1000L },
            onMessage = { _, _ -> },
        )
        controller.checkNow()
        withContext(Dispatchers.Default) {
            withTimeout(5_000L) {
                controller.state.first { it.available != null && !it.isChecking }
            }
        }
        controller.startDownload()
        val phase = withContext(Dispatchers.Default) {
            withTimeout(5_000L) {
                controller.state.first { it.phase is UpdatePhase.Error || it.phase is UpdatePhase.Downloaded }.phase
            }
        }
        assertTrue(phase is UpdatePhase.Error, "Expected Error when asset hash is missing, got $phase")
    }
}
