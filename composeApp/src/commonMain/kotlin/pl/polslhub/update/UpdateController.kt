package pl.polslhub.update

import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** UI-facing state of the updater. */
data class UpdateUiState(
    /** False when the platform bridge has no updater (tests, unknown platform): the whole feature is hidden. */
    val supported: Boolean = false,
    val currentVersion: String = "",
    val autoCheckEnabled: Boolean = true,
    val isChecking: Boolean = false,
    val available: ReleaseInfo? = null,
    /** Banner closed for this session (the settings row still shows the update). */
    val bannerDismissed: Boolean = false,
    val showDetails: Boolean = false,
    /** 0..1 while downloading, null otherwise. */
    val downloadProgress: Float? = null,
    val isInstalling: Boolean = false,
    /** Linux & co: the update is installed manually from the release page. */
    val opensReleasePage: Boolean = false,
) {
    val showBanner: Boolean get() = supported && available != null && (!bannerDismissed || isBusy)
    val isBusy: Boolean get() = downloadProgress != null || isInstalling
}

/** Simple string key-value storage for updater preferences. */
interface UpdateSettingsStore {
    fun get(key: String): String?
    fun put(key: String, value: String)
}

class UpdateController(
    private val scope: CoroutineScope,
    private val httpClient: HttpClient,
    private val installer: UpdateInstaller?,
    private val settings: UpdateSettingsStore,
    private val currentVersion: String,
    private val openUrl: (String) -> Unit,
    private val clockMillis: () -> Long,
    /** Feedback for user-visible outcomes (text, isError). */
    private val onMessage: (String, Boolean) -> Unit,
) {
    private val checker = UpdateChecker(httpClient, currentVersion)

    private val _state = MutableStateFlow(
        UpdateUiState(
            supported = installer != null,
            currentVersion = currentVersion,
            autoCheckEnabled = settings.get(KEY_AUTO_CHECK)?.toBooleanStrictOrNull() ?: true,
            opensReleasePage = installer?.installExtension == null,
        ),
    )
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private var checkJob: Job? = null
    private var installJob: Job? = null

    fun setAutoCheckEnabled(enabled: Boolean) {
        settings.put(KEY_AUTO_CHECK, enabled.toString())
        _state.update { it.copy(autoCheckEnabled = enabled) }
    }

    /** App-start check: at most once per 24h, silent on failure, respects the skipped version. */
    fun autoCheck() {
        val s = _state.value
        if (!s.supported || !s.autoCheckEnabled) return
        val last = settings.get(KEY_LAST_CHECK_MS)?.toLongOrNull() ?: 0L
        val now = clockMillis()
        if (now - last in 0 until CHECK_INTERVAL_MS) return
        runCheck(manual = false)
    }

    fun checkNow() {
        if (!_state.value.supported) return
        runCheck(manual = true)
    }

    private fun runCheck(manual: Boolean) {
        if (checkJob?.isActive == true) return
        _state.update { it.copy(isChecking = true) }
        checkJob = scope.launch {
            try {
                val release = withContext(Dispatchers.IO) { checker.checkForUpdate() }
                settings.put(KEY_LAST_CHECK_MS, clockMillis().toString())
                val skipped = settings.get(KEY_SKIPPED_VERSION)
                when {
                    release == null -> {
                        _state.update { it.copy(available = null) }
                        if (manual) onMessage("Masz najnowszą wersję (v$currentVersion)", false)
                    }
                    !manual && release.version == skipped -> Unit
                    else -> _state.update { it.copy(available = release, bannerDismissed = false) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                if (manual) onMessage("Nie udało się sprawdzić aktualizacji. Spróbuj ponownie później.", true)
            } finally {
                _state.update { it.copy(isChecking = false) }
            }
        }
    }

    fun dismissBanner() = _state.update { it.copy(bannerDismissed = true) }

    fun skipVersion() {
        val version = _state.value.available?.version ?: return
        settings.put(KEY_SKIPPED_VERSION, version)
        _state.update { it.copy(bannerDismissed = true, showDetails = false) }
    }

    fun showDetails(show: Boolean) = _state.update { it.copy(showDetails = show) }

    /** Download + verify + install (Windows/Android) or open the release page (Linux). */
    fun update() {
        val release = _state.value.available ?: return
        val platform = installer ?: return
        if (_state.value.isBusy) return
        if (platform.installExtension == null) {
            openUrl(release.htmlUrl)
            return
        }
        installJob = scope.launch {
            try {
                downloadAndInstall(platform, release)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                onMessage("Aktualizacja nie powiodła się: ${t.message ?: "nieznany błąd"}", true)
            } finally {
                _state.update { it.copy(downloadProgress = null, isInstalling = false) }
            }
        }
    }

    private suspend fun downloadAndInstall(platform: UpdateInstaller, release: ReleaseInfo) {
        val asset = UpdateChecker.selectAsset(release.assets, platform.installExtension)
        if (asset == null) {
            onMessage("Brak pliku instalacyjnego dla tej platformy. Otwieram stronę wydania.", true)
            openUrl(release.htmlUrl)
            return
        }
        _state.update { it.copy(downloadProgress = 0f, bannerDismissed = false) }
        val checksums = checker.fetchChecksums(release)
        val sink = withContext(Dispatchers.IO) { platform.createSink(asset.name) }
        var completed = false
        try {
            withContext(Dispatchers.IO) { download(asset, sink) }
            sink.close()
            val expected = checksums?.get(asset.name)
            if (expected != null && !expected.equals(sink.sha256Hex(), ignoreCase = true)) {
                onMessage("Suma kontrolna pobranego pliku się nie zgadza. Aktualizacja przerwana.", true)
                return
            }
            _state.update { it.copy(downloadProgress = null, isInstalling = true) }
            when (val outcome = withContext(Dispatchers.IO) { platform.install(sink.path) }) {
                InstallOutcome.Started -> completed = true
                is InstallOutcome.NeedsPermission -> onMessage(outcome.message, false)
                is InstallOutcome.Failed -> onMessage(outcome.message, true)
            }
        } finally {
            // Keep the file only when the OS installer may still be reading it.
            if (!completed) {
                runCatching { sink.close() }
                runCatching { sink.delete() }
            }
        }
    }

    private suspend fun download(asset: ReleaseAsset, sink: UpdateSink) {
        httpClient.prepareGet(asset.downloadUrl) {
            header(HttpHeaders.UserAgent, "PolslHub-Updater")
            timeout { requestTimeoutMillis = 15 * 60_000L; socketTimeoutMillis = 60_000L }
        }.execute { response ->
            if (!response.status.isSuccess()) error("HTTP ${response.status.value}")
            val total = response.headers[HttpHeaders.ContentLength]?.toLongOrNull()?.takeIf { it > 0 }
                ?: asset.size.takeIf { it > 0 }
            val channel = response.bodyAsChannel()
            val buffer = ByteArray(64 * 1024)
            var received = 0L
            var lastReported = -1
            while (true) {
                val n = channel.readAvailable(buffer, 0, buffer.size)
                if (n < 0) break
                if (n == 0) continue
                sink.write(buffer, 0, n)
                received += n
                if (total != null) {
                    val percent = ((received * 100) / total).toInt().coerceIn(0, 100)
                    if (percent != lastReported) {
                        lastReported = percent
                        _state.update { it.copy(downloadProgress = percent / 100f) }
                    }
                }
            }
            if (total != null && received != total) error("Pobrano niepełny plik")
        }
    }

    companion object {
        const val KEY_AUTO_CHECK = "update_auto_check"
        const val KEY_LAST_CHECK_MS = "update_last_check_ms"
        const val KEY_SKIPPED_VERSION = "update_skipped_version"
        const val CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000
    }
}
