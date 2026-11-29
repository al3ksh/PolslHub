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
import java.nio.file.attribute.PosixFilePermissions
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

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

/**
 * POSIX/Linux/macOS encrypted-file protector used when OS Secret Service (`gnome-keyring` /
 * `kwallet`) is unavailable (e.g. minimalist Hyprland / Omarchy setups). Stores a random
 * 256-bit AES key in a `0600` owner-only key file beside the fallback vault and encrypts
 * each secret with AES-256-GCM + random 96-bit IV.
 */
internal class LocalAesGcmProtector(
    private val keyFile: Path,
) : DpapiProtector {
    private val random = SecureRandom()

    override fun protect(data: ByteArray): ByteArray {
        val key = loadOrCreateKey()
        val iv = ByteArray(GCM_IV_BYTES).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(data)
        return ByteArray(iv.size + ciphertext.size).apply {
            System.arraycopy(iv, 0, this, 0, iv.size)
            System.arraycopy(ciphertext, 0, this, iv.size, ciphertext.size)
        }
    }

    override fun unprotect(encrypted: ByteArray): ByteArray {
        require(encrypted.size > GCM_IV_BYTES) { "Encrypted payload too short" }
        val key = loadKeyOrThrow()
        val iv = encrypted.copyOfRange(0, GCM_IV_BYTES)
        val ciphertext = encrypted.copyOfRange(GCM_IV_BYTES, encrypted.size)
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    @Synchronized
    private fun loadOrCreateKey(): ByteArray {
        if (Files.isRegularFile(keyFile)) {
            val existing = runCatching {
                Base64.getDecoder().decode(Files.readString(keyFile, Charsets.UTF_8).trim())
            }.getOrNull()
            if (existing != null && existing.size == AES_KEY_BYTES) {
                return existing
            }
        }
        val key = ByteArray(AES_KEY_BYTES).also { random.nextBytes(it) }
        keyFile.parent?.let { parent ->
            Files.createDirectories(parent)
            applyOwnerOnlyDirPermissions(parent)
        }
        Files.writeString(keyFile, Base64.getEncoder().encodeToString(key), Charsets.UTF_8)
        applyOwnerOnlyFilePermissions(keyFile)
        return key
    }

    @Synchronized
    private fun loadKeyOrThrow(): ByteArray {
        val bytes = Base64.getDecoder().decode(Files.readString(keyFile, Charsets.UTF_8).trim())
        require(bytes.size == AES_KEY_BYTES) { "Invalid local vault key length" }
        return bytes
    }

    companion object {
        private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val AES_KEY_BYTES = 32
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
    }
}

private fun applyOwnerOnlyFilePermissions(path: Path) {
    runCatching {
        Files.setPosixFilePermissions(path, PosixFilePermissions.fromString("rw-------"))
    }
}

private fun applyOwnerOnlyDirPermissions(path: Path) {
    runCatching {
        Files.setPosixFilePermissions(path, PosixFilePermissions.fromString("rwx------"))
    }
}

@Serializable
internal data class DpapiStorePayload(
    val keyringKeys: Set<String> = emptySet(),
    val dpapiEntries: Map<String, String> = emptyMap(),
)

/**
 * Desktop [SecretStore] (Windows + Linux + macOS).
 *
 * Primary backend: OS credential store via `java-keyring` (service `"PolslHub"`).
 * Resilient fallback:
 * - Windows: DPAPI (`Crypt32Util`) encrypted blobs stored in `%APPDATA%\PolslHub\secrets.dpapi.json`.
 * - Linux/macOS (e.g. headless/Hyprland without Secret Service): AES-256-GCM encrypted blobs in
 *   `${XDG_CONFIG_HOME:-~/.config}/PolslHub/secrets.enc.json` with `0600` key file permissions.
 * Never writes plaintext secrets to disk or logs them.
 */
class DesktopSecretStore internal constructor(
    private val serviceName: String = DEFAULT_SERVICE_NAME,
    private val fallbackFile: Path = defaultFallbackFile(),
    private val keyringClient: KeyringClient = JavaKeyringClient(),
    private val dpapiProtector: DpapiProtector = defaultProtector(fallbackFile),
) : SecretStore {

    constructor(
        serviceName: String = DEFAULT_SERVICE_NAME,
        fallbackFile: Path = defaultFallbackFile(),
    ) : this(
        serviceName = serviceName,
        fallbackFile = fallbackFile,
        keyringClient = JavaKeyringClient(),
        dpapiProtector = defaultProtector(fallbackFile),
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
            applyOwnerOnlyDirPermissions(parent)
        }
        val serialized = json.encodeToString(DpapiStorePayload.serializer(), payload)
        Files.writeString(fallbackFile, serialized, Charsets.UTF_8)
        applyOwnerOnlyFilePermissions(fallbackFile)
    }

    companion object {
        const val DEFAULT_SERVICE_NAME = "PolslHub"
        private const val MAX_KEYRING_CHARS = 1000
        private const val MAX_KEY_LENGTH = 200

        internal fun defaultProtector(fallbackFile: Path): DpapiProtector =
            if (DesktopOs.isWindows) {
                WindowsDpapiProtector
            } else {
                val keyFile = fallbackFile.resolveSibling(".vault.key")
                LocalAesGcmProtector(keyFile)
            }

        fun defaultFallbackFile(): Path = defaultFallbackFileFor(
            isWindows = DesktopOs.isWindows,
            isMac = DesktopOs.isMac,
            appData = System.getenv("APPDATA"),
            xdgConfigHome = System.getenv("XDG_CONFIG_HOME"),
            userHome = System.getProperty("user.home", "."),
        )

        internal fun defaultFallbackFileFor(
            isWindows: Boolean,
            isMac: Boolean,
            appData: String?,
            xdgConfigHome: String?,
            userHome: String,
        ): Path = when {
            isWindows -> {
                val base = appData?.takeIf { it.isNotBlank() } ?: userHome
                Paths.get(base, "PolslHub", "secrets.dpapi.json")
            }
            isMac -> Paths.get(userHome, "Library", "Application Support", "PolslHub", "secrets.enc.json")
            else -> {
                val configBase = xdgConfigHome?.takeIf { it.isNotBlank() }
                    ?.let { Paths.get(it) }
                    ?: Paths.get(userHome, ".config")
                configBase.resolve("PolslHub").resolve("secrets.enc.json")
            }
        }
    }
}
