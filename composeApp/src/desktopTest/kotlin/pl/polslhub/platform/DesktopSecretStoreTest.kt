package pl.polslhub.platform

import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopSecretStoreTest {

    private val tempDirs = mutableListOf<Path>()
    private val storesToClean = mutableListOf<DesktopSecretStore>()

    @AfterTest
    fun cleanup() = runBlocking {
        for (store in storesToClean) {
            runCatching { store.clearAll() }
        }
        storesToClean.clear()
        for (dir in tempDirs) {
            runCatching { dir.toFile().deleteRecursively() }
        }
        tempDirs.clear()
    }

    @Test
    fun putGetDeleteClearAllRoundTripWithIsolatedService() = runBlocking {
        val tempDir = Files.createTempDirectory("polslhub-secret-test-")
        tempDirs.add(tempDir)
        val fallbackFile = tempDir.resolve("secrets.dpapi.json")
        val isolatedService = "PolslHubTest-${UUID.randomUUID()}"

        val store = DesktopSecretStore(
            serviceName = isolatedService,
            fallbackFile = fallbackFile,
        )
        storesToClean.add(store)

        assertNull(store.get("missing_key"))

        store.put("usos_access_token", "token-secret-value-123")
        store.put("moodle_token_rau", "moodle-secret-value-456")

        assertEquals("token-secret-value-123", store.get("usos_access_token"))
        assertEquals("moodle-secret-value-456", store.get("moodle_token_rau"))

        if (Files.isRegularFile(fallbackFile)) {
            val rawDiskContent = Files.readString(fallbackFile, Charsets.UTF_8)
            assertFalse(rawDiskContent.contains("token-secret-value-123"))
            assertFalse(rawDiskContent.contains("moodle-secret-value-456"))
        }

        store.delete("usos_access_token")
        assertNull(store.get("usos_access_token"))
        assertEquals("moodle-secret-value-456", store.get("moodle_token_rau"))

        store.clearAll()
        assertNull(store.get("usos_access_token"))
        assertNull(store.get("moodle_token_rau"))
        assertFalse(Files.exists(fallbackFile))
    }

    @Test
    fun dpapiFallbackEncryptsSecretsAndClearsCleanlyWhenKeyringFails() = runBlocking {
        val tempDir = Files.createTempDirectory("polslhub-dpapi-test-")
        tempDirs.add(tempDir)
        val fallbackFile = tempDir.resolve("secrets.dpapi.json")

        val failingKeyring = object : KeyringClient {
            override fun getPassword(service: String, account: String): String? {
                error("Simulated keyring unavailable")
            }

            override fun setPassword(service: String, account: String, password: String) {
                error("Simulated keyring unavailable")
            }

            override fun deletePassword(service: String, account: String) {
                error("Simulated keyring unavailable")
            }
        }

        val store = DesktopSecretStore(
            serviceName = "PolslHubTest-DPAPI-${UUID.randomUUID()}",
            fallbackFile = fallbackFile,
            keyringClient = failingKeyring,
        )
        storesToClean.add(store)

        val secretA = "super-secret-oauth-token-abc"
        val secretB = "super-secret-moodle-token-xyz"

        store.put("k1", secretA)
        store.put("k2", secretB)

        assertTrue(Files.isRegularFile(fallbackFile))
        val rawDiskContent = Files.readString(fallbackFile, Charsets.UTF_8)
        assertFalse(rawDiskContent.contains(secretA), "Plaintext secret must never appear on disk")
        assertFalse(rawDiskContent.contains(secretB), "Plaintext secret must never appear on disk")

        assertEquals(secretA, store.get("k1"))
        assertEquals(secretB, store.get("k2"))

        store.delete("k1")
        assertNull(store.get("k1"))
        assertEquals(secretB, store.get("k2"))

        store.clearAll()
        assertNull(store.get("k2"))
        assertFalse(Files.exists(fallbackFile))
    }

    @Test
    fun localAesGcmProtectorNeverOverwritesUnreadableExistingKeyFile() {
        val tempDir = Files.createTempDirectory("polslhub-badkey-test-")
        tempDirs.add(tempDir)
        val keyFile = tempDir.resolve(".vault.key")
        val original = "corrupted-not-base64-key!!!"
        Files.writeString(keyFile, original, Charsets.UTF_8)

        val protector = LocalAesGcmProtector(keyFile)
        assertFailsWith<Exception> {
            protector.protect("secret".toByteArray(Charsets.UTF_8))
        }
        assertEquals(original, Files.readString(keyFile, Charsets.UTF_8))
    }
}
