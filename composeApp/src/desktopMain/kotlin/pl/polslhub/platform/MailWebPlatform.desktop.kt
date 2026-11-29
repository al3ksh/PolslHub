package pl.polslhub.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import java.io.File

actual val supportsEmbeddedOutlookWebView: Boolean = false

@Composable
actual fun EmbeddedOutlookWebView(
    url: String,
    reloadTrigger: Int,
    backTrigger: Int,
    modifier: Modifier,
    onLoadingChanged: (Boolean) -> Unit,
    onCanGoBackChanged: (Boolean) -> Unit,
    onExternalUrl: (String) -> Unit,
) {
    // Desktop opens Outlook in a standalone Chromium --app window instead of an embedded WebView.
}

actual fun openOutlookStandaloneWindow(
    url: String,
    fallbackOpenBrowser: (String) -> Unit,
) {
    val trimmed = url.trim()
    if (!isAllowedOutlookAppUrl(trimmed)) {
        fallbackOpenBrowser(url)
        return
    }

    val isWindows = System.getProperty("os.name", "").contains("Windows", ignoreCase = true)
    if (!isWindows) {
        fallbackOpenBrowser(trimmed)
        return
    }

    val browserExe = findWindowsAppBrowserExecutable()
    if (browserExe == null) {
        fallbackOpenBrowser(trimmed)
        return
    }

    val launched = runCatching {
        ProcessBuilder(browserExe.absolutePath, "--app=$trimmed").start()
        true
    }.getOrDefault(false)

    if (!launched) {
        fallbackOpenBrowser(trimmed)
    }
}

internal fun isAllowedOutlookAppUrl(url: String): Boolean =
    url.startsWith("https://outlook.office.com/", ignoreCase = true) ||
        url.startsWith("https://outlook.office365.com/", ignoreCase = true)

private fun findWindowsAppBrowserExecutable(): File? {
    val programFilesX86 = System.getenv("ProgramFiles(x86)")?.takeIf { it.isNotBlank() } ?: "C:\\Program Files (x86)"
    val programFiles = System.getenv("ProgramFiles")?.takeIf { it.isNotBlank() } ?: "C:\\Program Files"
    val localAppData = System.getenv("LOCALAPPDATA")?.takeIf { it.isNotBlank() }

    val candidates = buildList {
        add(File(programFilesX86, "Microsoft\\Edge\\Application\\msedge.exe"))
        add(File(programFiles, "Microsoft\\Edge\\Application\\msedge.exe"))
        if (localAppData != null) {
            add(File(localAppData, "Microsoft\\Edge\\Application\\msedge.exe"))
        }
        add(File(programFiles, "Google\\Chrome\\Application\\chrome.exe"))
        add(File(programFilesX86, "Google\\Chrome\\Application\\chrome.exe"))
        if (localAppData != null) {
            add(File(localAppData, "Google\\Chrome\\Application\\chrome.exe"))
        }
    }
    return candidates.firstOrNull { it.isFile }
}
