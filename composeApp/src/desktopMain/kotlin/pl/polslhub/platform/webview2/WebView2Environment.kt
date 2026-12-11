package pl.polslhub.platform.webview2

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.WinReg
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

internal object WebView2Environment {
    private const val EDGE_UPDATE_CLIENT_GUID = "{F3017226-FE2A-4295-8BDF-00C3A9A7E4C5}"
    private const val WEBVIEW2_ENV_USER_DATA_FOLDER = "WEBVIEW2_USER_DATA_FOLDER"
    private const val WEBVIEW2_ENV_DEFAULT_BG_COLOR = "WEBVIEW2_DEFAULT_BACKGROUND_COLOR"
    const val DISABLE_PROPERTY = "polslhub.webview2.disabled"

    private val REGISTRY_LOCATIONS: List<Pair<WinReg.HKEY, String>> = listOf(
        WinReg.HKEY_LOCAL_MACHINE to "SOFTWARE\\WOW6432Node\\Microsoft\\EdgeUpdate\\Clients\\$EDGE_UPDATE_CLIENT_GUID",
        WinReg.HKEY_CURRENT_USER to "SOFTWARE\\Microsoft\\EdgeUpdate\\Clients\\$EDGE_UPDATE_CLIENT_GUID",
        WinReg.HKEY_LOCAL_MACHINE to "SOFTWARE\\Microsoft\\EdgeUpdate\\Clients\\$EDGE_UPDATE_CLIENT_GUID",
    )

    fun isWindowsOs(osName: String = System.getProperty("os.name", "")): Boolean =
        osName.contains("Windows", ignoreCase = true)

    fun isDisabledByProperty(): Boolean =
        java.lang.Boolean.getBoolean(DISABLE_PROPERTY)

    /**
     * Checks the official Microsoft Edge WebView2 Evergreen Runtime registry locations on Windows.
     * Returns the installed version string, or null when missing or running on non-Windows.
     */
    fun detectWebView2RuntimeVersion(): String? {
        if (!isWindowsOs() || isDisabledByProperty()) return null
        for ((root, subkey) in REGISTRY_LOCATIONS) {
            val version = runCatching {
                if (Advapi32Util.registryValueExists(root, subkey, "pv")) {
                    Advapi32Util.registryGetStringValue(root, subkey, "pv")
                } else {
                    null
                }
            }.getOrNull()?.trim()
            if (!version.isNullOrEmpty() && version != "0.0.0.0") {
                return version
            }
        }
        return null
    }

    fun isRuntimeAvailable(): Boolean = detectWebView2RuntimeVersion() != null

    /** Test hook: when set, the WebView2 profile lives in this folder instead of `%LOCALAPPDATA%`. */
    const val USER_DATA_DIR_PROPERTY = "polslhub.webview2.userDataDir"

    fun resolveUserDataDir(
        localAppDataOverride: String? = System.getenv("LOCALAPPDATA"),
        userHomeOverride: String? = System.getProperty("user.home", "."),
    ): Path {
        System.getProperty(USER_DATA_DIR_PROPERTY)?.trim()?.takeIf { it.isNotEmpty() }?.let { return Paths.get(it) }
        val base = localAppDataOverride?.trim()?.takeIf { it.isNotEmpty() }?.let { Paths.get(it) }
            ?: Paths.get(userHomeOverride?.takeIf { it.isNotBlank() } ?: ".", "AppData", "Local")
        return base.resolve("PolslHub").resolve("webview2")
    }

    /**
     * Ensures `%LOCALAPPDATA%\PolslHub\webview2` exists and exports `WEBVIEW2_USER_DATA_FOLDER`
     * into the Win32 process environment before the WebView2 native loader initializes.
     */
    fun configureUserDataFolder(dir: Path = resolveUserDataDir()): Path {
        runCatching { Files.createDirectories(dir) }
        if (isWindowsOs()) {
            runCatching {
                Kernel32.INSTANCE.SetEnvironmentVariable(
                    WEBVIEW2_ENV_USER_DATA_FOLDER,
                    dir.toAbsolutePath().toString(),
                )
            }
        }
        return dir
    }

    /**
     * Formats an ARGB integer as an 8-digit opaque `AARRGGBB` hex string for WebView2's
     * `WEBVIEW2_DEFAULT_BACKGROUND_COLOR` environment variable. WebView2 only accepts fully opaque
     * (`FF`) or fully transparent (`00`) alpha; forcing `FF` prevents white flashes before first paint.
     */
    fun formatDefaultBackgroundColorHex(argb: Int): String {
        val opaque = argb or (0xFF shl 24)
        return String.format("%08X", opaque)
    }

    /**
     * Sets `WEBVIEW2_DEFAULT_BACKGROUND_COLOR` in the Win32 process environment before WebView2
     * creates its controller so initial and transitioning frames match the app surface color.
     */
    fun configureDefaultBackgroundColor(argb: Int): String {
        val hex = formatDefaultBackgroundColorHex(argb)
        if (isWindowsOs()) {
            runCatching {
                Kernel32.INSTANCE.SetEnvironmentVariable(
                    WEBVIEW2_ENV_DEFAULT_BG_COLOR,
                    hex,
                )
            }
        }
        return hex
    }

    fun hasPersistedSession(dir: Path = resolveUserDataDir()): Boolean =
        runCatching {
            if (!Files.isDirectory(dir)) return false
            Files.list(dir).use { stream -> stream.findAny().isPresent }
        }.getOrDefault(false)

    /**
     * Deletes the persistent WebView2 profile folder. Retries briefly in case child WebView2
     * browser processes are still releasing file locks right after `dispose()`.
     */
    fun clearUserDataDir(
        dir: Path = resolveUserDataDir(),
        maxAttempts: Int = 10,
        retryDelayMs: Long = 120L,
    ): Boolean {
        if (!Files.exists(dir)) return true
        repeat(maxAttempts.coerceAtLeast(1)) { attempt ->
            val deletedAll = runCatching {
                Files.walk(dir).use { paths ->
                    paths.sorted(Comparator.reverseOrder()).forEach { path ->
                        Files.deleteIfExists(path)
                    }
                }
                !Files.exists(dir)
            }.getOrDefault(false)
            if (deletedAll) return true
            if (attempt < maxAttempts - 1 && retryDelayMs > 0L) {
                runCatching { Thread.sleep(retryDelayMs) }
            }
        }
        return !Files.exists(dir)
    }
}
