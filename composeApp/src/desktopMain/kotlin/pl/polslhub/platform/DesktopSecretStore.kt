package pl.polslhub.platform

import com.github.javakeyring.Keyring
import com.sun.jna.platform.win32.Crypt32Util
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Base64

internal interface KeyringClient {
    fun getPassword(service: String, account: String): String?
    fun setPassword(service: String, account: String, password: String)
    fun deletePassword(service: String, account: String)
}

internal class JavaKeyringClient : KeyringClient {
    override fun getPassword(service: String, account: String): String? =
        Keyring.create().use { keyring ->
            keyring.getPassword(service, account)
        }

    override fun setPassword(service: String, account: String, password: String) {
        Keyring.create().use { keyring ->
            keyring.setPassword(service, account, password)
        }
    }

    override fun deletePassword(service: String, account: String) {
        Keyring.create().use { keyring ->
            keyring.deletePassword(service, account)
        }
    }
}

internal interface DpapiProtector {
    fun protect(data: ByteArray): ByteArray
    fun unprotect(encrypted: ByteArray): ByteArray
}

internal object WindowsDpapiProtector : DpapiProtector {
    override fun protect(data: ByteArray): ByteArray = Crypt32Util.cryptProtectData(data)
    override fun unprotect(encrypted: ByteArray): ByteArray = Crypt32Util.cryptUnprotectData(encrypted)
}

@Serializable
internal data class DpapiStorePayload(
    val keyringKeys: Set<String> = emptySet(),
    val dpapiEntries: Map<String, String> = emptyMap(),
)

/**
 * Windows Desktop [SecretStore].
 *
 * Primary backend: Windows Credential Manager via `java-keyring` (service `"PolslHub"`).
 * Resilient fallback: Windows DPAPI (`Crypt32Util`) encrypted blobs stored in
 * `%APPDATA%\PolslHub\secrets.dpapi.json`. Never writes plaintext secrets to disk or logs them.
 */
class DesktopSecretStore internal constructor(
    private val serviceName: String = DEFAULT_SERVICE_NAME,
    private val fallbackFile: Path = defaultFallbackFile(),
    private val keyringClient: KeyringClient = JavaKeyringClient(),
    private val dpapiProtector: DpapiProtector = WindowsDpapiProtector,
) : SecretStore {

    constructor(
        serviceName: String = DEFAULT_SERVICE_NAME,
        fallbackFile: Path = defaultFallbackFile(),
    ) : this(
        serviceName = serviceName,
        fallbackFile = fallbackFile,
        keyringClient = JavaKeyringClient(),
        dpapiProtector = WindowsDpapiProtector,
    )

    private val mutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    override suspend fun get(key: String): String? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val state = loadState()
            val dpapiBlob = state.dpapiEntries[key]
            if (dpapiBlob != null) {
                return@withLock runCatching {
                    val encrypted = Base64.getDecoder().decode(dpapiBlob)
                    String(dpapiProtector.unprotect(encrypted), Charsets.UTF_8)
                }.getOrNull()
            }

            runCatching {
                keyringClient.getPassword(serviceName, key)
            }.getOrNull()
        }
    }

    override suspend fun put(key: String, value: String) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val state = loadState()
                val keyringKeys = state.keyringKeys.toMutableSet()
                val dpapiEntries = state.dpapiEntries.toMutableMap()

                val canUseKeyring = value.length <= MAX_KEYRING_CHARS &&
                    key.length <= MAX_KEY_LENGTH &&
                    runCatching {
                        keyringClient.setPassword(serviceName, key, value)
                        true
                    }.getOrDefault(false)

                if (canUseKeyring) {
                    keyringKeys.add(key)
                    dpapiEntries.remove(key)
                } else {
                    if (keyringKeys.remove(key)) {
                        runCatching { keyringClient.deletePassword(serviceName, key) }
                    }
                    val protectedBytes = dpapiProtector.protect(value.toByteArray(Charsets.UTF_8))
                    dpapiEntries[key] = Base64.getEncoder().encodeToString(protectedBytes)
                }

                saveState(DpapiStorePayload(keyringKeys = keyringKeys, dpapiEntries = dpapiEntries))
            }
        }
    }

    override suspend fun delete(key: String) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val state = loadState()
                val keyringKeys = state.keyringKeys.toMutableSet()
                val dpapiEntries = state.dpapiEntries.toMutableMap()

                runCatching { keyringClient.deletePassword(serviceName, key) }
                keyringKeys.remove(key)
                dpapiEntries.remove(key)

                saveState(DpapiStorePayload(keyringKeys = keyringKeys, dpapiEntries = dpapiEntries))
            }
        }
    }

    override suspend fun clearAll() {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val state = loadState()
                val allKeys = state.keyringKeys + state.dpapiEntries.keys
                for (key in allKeys) {
                    runCatching { keyringClient.deletePassword(serviceName, key) }
                }
                runCatching { Files.deleteIfExists(fallbackFile) }
            }
        }
    }

    private fun loadState(): DpapiStorePayload {
        if (!Files.isRegularFile(fallbackFile)) {
            return DpapiStorePayload()
        }
        return runCatching {
            val content = Files.readString(fallbackFile, Charsets.UTF_8)
            json.decodeFromString(DpapiStorePayload.serializer(), content)
        }.getOrDefault(DpapiStorePayload())
    }

    private fun saveState(payload: DpapiStorePayload) {
        if (payload.keyringKeys.isEmpty() && payload.dpapiEntries.isEmpty()) {
            runCatching { Files.deleteIfExists(fallbackFile) }
            return
        }
        val parent = fallbackFile.parent
        if (parent != null) {
            Files.createDirectories(parent)
        }
        val serialized = json.encodeToString(DpapiStorePayload.serializer(), payload)
        Files.writeString(fallbackFile, serialized, Charsets.UTF_8)
    }

    companion object {
        const val DEFAULT_SERVICE_NAME = "PolslHub"
        private const val MAX_KEYRING_CHARS = 1000
        private const val MAX_KEY_LENGTH = 200

        fun defaultFallbackFile(): Path {
            val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() }
                ?: System.getProperty("user.home", ".")
            return Paths.get(appData, "PolslHub", "secrets.dpapi.json")
        }
    }
}
