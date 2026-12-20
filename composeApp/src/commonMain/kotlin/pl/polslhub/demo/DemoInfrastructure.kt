package pl.polslhub.demo

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngineBase
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.callContext
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpProtocolVersion
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.util.date.GMTDate
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.InternalAPI
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.serialization.json.Json
import pl.polslhub.platform.FileSaver
import pl.polslhub.platform.InAppNotification
import pl.polslhub.platform.InAppNotificationSource
import pl.polslhub.platform.NotificationBridge
import pl.polslhub.platform.NotificationChannelKind
import pl.polslhub.platform.PlatformBridge
import pl.polslhub.platform.SavedDownload
import pl.polslhub.platform.SecretStore

/**
 * Isolated in-memory [SecretStore] for demo mode. Never reads or writes the OS keyring or Android Keystore.
 */
class InMemorySecretStore(initialValues: Map<String, String> = emptyMap()) : SecretStore {
    private val map = LinkedHashMap<String, String>(initialValues)

    override suspend fun get(key: String): String? = map[key]

    override suspend fun put(key: String, value: String) {
        map[key] = value
    }

    override suspend fun delete(key: String) {
        map.remove(key)
    }

    override suspend fun clearAll() {
        map.clear()
    }
}

/**
 * Offline Ktor engine for demo mode. Zero sockets are opened; PDF URLs return a locally generated
 * valid PDF document and all other URLs return harmless empty JSON or text payloads.
 */
private class DemoOfflineHttpEngine : HttpClientEngineBase("polslhub-demo-offline") {
    override val config: HttpClientEngineConfig = HttpClientEngineConfig()
    override val dispatcher: CoroutineDispatcher = Dispatchers.Default

    @InternalAPI
    override suspend fun execute(data: HttpRequestData): HttpResponseData {
        val url = data.url.toString()
        val path = data.url.encodedPath.lowercase()
        val (contentType, body) = when {
            path.endsWith(".pdf") || url.contains(".pdf", ignoreCase = true) -> {
                val fileName = data.url.segments.lastOrNull { it.isNotBlank() }
                    ?.substringBefore('?')
                    ?: "material_demo.pdf"
                ContentType.Application.Pdf to DemoPdfGenerator.generate(
                    title = "PolslHub Demo: $fileName",
                    lines = listOf(
                        "Politechnika Slaska - Wydzial AEiI",
                        "Plik: $fileName",
                        "",
                        "Ten dokument PDF zostal wygenerowany lokalnie w trybie demo.",
                        "Aplikacja nie wykonala zadnego zapytania sieciowego.",
                        "",
                        "Lista zagadnien do powtorki:",
                        "- Definicje i zalozenia teoretyczne z wykladu",
                        "- Przyklady rozwiazan z cwiczen i laboratorium",
                        "- Zadanie domowe i kryteria oceniania",
                        "- Literatura uzupelniajaca na platformie Moodle",
                    ),
                )
            }
            path.endsWith(".txt") -> {
                ContentType.Text.Plain to (
                    "PolslHub — tryb demo\n" +
                        "Plik wygenerowany lokalnie bez połączenia z siecią.\n"
                    ).encodeToByteArray()
            }
            path.endsWith(".zip") || path.endsWith(".pptx") || path.endsWith(".docx") -> {
                ContentType.Application.OctetStream to "POLSLHUB-DEMO-FILE".encodeToByteArray()
            }
            else -> {
                ContentType.Application.Json to "{}".encodeToByteArray()
            }
        }
        val requestCallContext = callContext()
        return HttpResponseData(
            statusCode = HttpStatusCode.OK,
            requestTime = GMTDate(),
            headers = headersOf(
                HttpHeaders.ContentType to listOf(contentType.toString()),
                HttpHeaders.ContentLength to listOf(body.size.toString()),
            ),
            version = HttpProtocolVersion.HTTP_1_1,
            body = ByteReadChannel(body),
            callContext = requestCallContext,
        )
    }
}

fun createDemoHttpClient(): HttpClient = HttpClient(DemoOfflineHttpEngine()) {
    expectSuccess = false
    install(ContentNegotiation) {
        json(
            Json {
                ignoreUnknownKeys = true
                isLenient = true
            },
        )
    }
}

/**
 * Wraps the real platform bridge in demo mode so:
 * - Notifications still post real OS/in-app notifications (for "Symuluj powiadomienie").
 * - File downloads/ICS exports still work locally.
 * - Background sync scheduling is completely disabled (no WorkManager/timer hitting network).
 * - External browser launches are suppressed by default in demo mode.
 */
class DemoPlatformBridge(
    private val delegate: PlatformBridge,
    private val fileSaverDelegate: FileSaver = delegate as FileSaver,
) : PlatformBridge, FileSaver, NotificationBridge, InAppNotificationSource {

    override val notifications: Flow<InAppNotification>
        get() = (delegate as? InAppNotificationSource)?.notifications ?: emptyFlow()

    override fun openBrowser(url: String) {
        // Intentionally suppressed in demo mode.
    }

    override suspend fun exportIcs(filename: String, icsContent: String): Boolean =
        delegate.exportIcs(filename, icsContent)

    override fun showNotification(title: String, body: String, notificationId: Int) {
        delegate.showNotification(title, body, notificationId)
    }

    override fun showNotification(
        title: String,
        body: String,
        notificationId: Int,
        channel: NotificationChannelKind,
    ) {
        val nb = delegate as? NotificationBridge
        if (nb != null) {
            nb.showNotification(title, body, notificationId, channel)
        } else {
            delegate.showNotification(title, body, notificationId)
        }
    }

    override fun showNotification(
        title: String,
        body: String,
        notificationId: Int,
        channel: NotificationChannelKind,
        targetId: String?,
    ) {
        val nb = delegate as? NotificationBridge
        if (nb != null) {
            nb.showNotification(title, body, notificationId, channel, targetId)
        } else {
            delegate.showNotification(title, body, notificationId)
        }
    }

    override fun scheduleBackgroundSync(intervalHours: Long) {
        // Never schedule network background sync while in demo mode.
    }

    override fun cancelBackgroundSync() {
        // No-op in demo mode (must not cancel the user's real background sync schedule).
    }

    override suspend fun saveAndOpenFile(filename: String, bytes: ByteArray, mimeType: String?): Boolean =
        fileSaverDelegate.saveAndOpenFile(filename, bytes, mimeType)

    override suspend fun saveToDownloads(filename: String, bytes: ByteArray, mimeType: String?): SavedDownload? =
        fileSaverDelegate.saveToDownloads(filename, bytes, mimeType)

    override fun revealDownload(saved: SavedDownload): Boolean =
        fileSaverDelegate.revealDownload(saved)

    override fun openDownload(saved: SavedDownload): Boolean =
        fileSaverDelegate.openDownload(saved)
}
