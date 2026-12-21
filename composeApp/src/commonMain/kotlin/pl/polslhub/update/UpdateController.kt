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

/** Where the update flow currently is. Download and install are separate user actions. */
sealed interface UpdatePhase {
    /** Nothing in progress: either no update, or one is available and waiting for "Pobierz". */
    data object Idle : UpdatePhase

    /** [progress] is 0..1, or null when the total size is unknown. */
    data class Downloading(val progress: Float?) : UpdatePhase

    /** File downloaded and checksum-verified at [path]; waiting for the user to press "Zainstaluj". */
    data class Downloaded(val path: String) : UpdatePhase

    /** Handing the file over to the OS installer. */
    data object Installing : UpdatePhase

    /** Download or install failed; the user can retry. */
    data class Error(val message: String) : UpdatePhase
}

/** Result of the most recent finished check. */
enum class UpdateCheckOutcome { UP_TO_DATE, NEWER_FOUND, FAILED }

/** UI-facing state of the updater. */
data class UpdateUiState(
    /** False when the platform bridge has no updater (tests, unknown platform): the whole feature is hidden. */
    val supported: Boolean = false,
    val currentVersion: String = "",
    val autoCheckEnabled: Boolean = true,
    val isChecking: Boolean = false,
    /** Null until a check has finished in this session. A skipped version still counts as [UpdateCheckOutcome.NEWER_FOUND]. */
    val lastCheck: UpdateCheckOutcome? = null,
    val available: ReleaseInfo? = null,
    val showDetails: Boolean = false,
    val phase: UpdatePhase = UpdatePhase.Idle,
    /** Linux & co: the update is installed manually from the release page. */
    val opensReleasePage: Boolean = false,
) {
    /** Drives the dot badge on the Settings entry point: update available, downloading or ready to install. */
    val hasPendingUpdate: Boolean get() = supported && available != null
    val isBusy: Boolean get() = phase is UpdatePhase.Downloading || phase is UpdatePhase.Installing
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
    private var downloadedSink: UpdateSink? = null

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
                val outcome = if (release == null) UpdateCheckOutcome.UP_TO_DATE else UpdateCheckOutcome.NEWER_FOUND
                _state.update { it.copy(lastCheck = outcome) }
                when {
                    release == null -> {
                        _state.update { it.copy(available = null) }
                        if (manual) onMessage("Masz najnowszą wersję (v$currentVersion)", false)
                    }
                    !manual && release.version == skipped -> Unit
                    else -> {
                        if (_state.value.available?.version != release.version && !_state.value.isBusy) discardDownload()
                        _state.update { it.copy(available = release) }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                _state.update { it.copy(lastCheck = UpdateCheckOutcome.FAILED) }
                if (manual) onMessage("Nie udało się sprawdzić aktualizacji. Spróbuj ponownie później.", true)
            } finally {
                _state.update { it.copy(isChecking = false) }
            }
        }
    }

    fun skipVersion() {
        val version = _state.value.available?.version ?: return
        settings.put(KEY_SKIPPED_VERSION, version)
        _state.update { it.copy(available = null, showDetails = false, phase = UpdatePhase.Idle) }
    }

    fun showDetails(show: Boolean) = _state.update { it.copy(showDetails = show) }

    private fun discardDownload() {
        val sink = downloadedSink
        downloadedSink = null
        if (sink != null) {
            runCatching { sink.close() }
            runCatching { sink.delete() }
        }
        _state.update { if (it.phase is UpdatePhase.Downloaded) it.copy(phase = UpdatePhase.Idle) else it }
    }

    /** Download + verify (Windows/Android) or open the release page (Linux). Does not install. Also the retry action. */
    fun startDownload() {
        val release = _state.value.available ?: return
        val platform = installer ?: return
        if (_state.value.isBusy || _state.value.phase is UpdatePhase.Downloaded) return
        if (platform.installExtension == null) {
            openUrl(release.htmlUrl)
            return
        }
        installJob = scope.launch {
            try {
                download(platform, release)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                fail("Pobieranie nie powiodło się: ${t.message ?: "nieznany błąd"}")
            }
        }
    }

    /** Separate user action: hands the already downloaded file to the OS installer. */
    fun install() {
        val platform = installer ?: return
        val sink = downloadedSink ?: return
        if (_state.value.phase !is UpdatePhase.Downloaded) return
        _state.update { it.copy(phase = UpdatePhase.Installing) }
        installJob = scope.launch {
            try {
                when (val outcome = withContext(Dispatchers.IO) { platform.install(sink.path) }) {
                    // The OS installer owns the file now; stay in Downloaded so the user can retry if it was cancelled.
                    InstallOutcome.Started -> _state.update { it.copy(phase = UpdatePhase.Downloaded(sink.path)) }
                    is InstallOutcome.NeedsPermission -> {
                        onMessage(outcome.message, false)
                        _state.update { it.copy(phase = UpdatePhase.Downloaded(sink.path)) }
                    }
                    is InstallOutcome.Failed -> fail(outcome.message)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                fail("Instalacja nie powiodła się: ${t.message ?: "nieznany błąd"}")
            }
        }
    }

    private fun fail(message: String) {
        discardDownload()
        _state.update { it.copy(phase = UpdatePhase.Error(message)) }
    }

    private suspend fun download(platform: UpdateInstaller, release: ReleaseInfo) {
        val asset = UpdateChecker.selectAsset(release.assets, platform.installExtension)
        if (asset == null) {
            onMessage("Brak pliku instalacyjnego dla tej platformy. Otwieram stronę wydania.", true)
            openUrl(release.htmlUrl)
            return
        }
        _state.update { it.copy(phase = UpdatePhase.Downloading(0f)) }
        val checksums = checker.fetchChecksums(release)
        val expected = if (checksums != null) {
            checksums[asset.name] ?: run {
                fail("Brak sumy kontrolnej dla pliku ${asset.name} w $CHECKSUMS_ASSET_NAME.")
                return
            }
        } else {
            null
        }
        val sink = withContext(Dispatchers.IO) { platform.createSink(asset.name) }
        var ok = false
        try {
            withContext(Dispatchers.IO) { downloadAsset(asset, sink) }
            sink.close()
            if (expected != null && !expected.equals(sink.sha256Hex(), ignoreCase = true)) {
                fail("Suma kontrolna pobranego pliku się nie zgadza.")
                return
            }
            downloadedSink = sink
            _state.update { it.copy(phase = UpdatePhase.Downloaded(sink.path)) }
            ok = true
        } finally {
            if (!ok) {
                runCatching { sink.close() }
                runCatching { sink.delete() }
            }
        }
    }

    private suspend fun downloadAsset(asset: ReleaseAsset, sink: UpdateSink) {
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
                        _state.update { it.copy(phase = UpdatePhase.Downloading(percent / 100f)) }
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
