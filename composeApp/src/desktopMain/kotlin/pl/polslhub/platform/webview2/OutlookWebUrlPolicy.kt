package pl.polslhub.platform.webview2

import java.net.URI

/**
 * Hosts allowed to load inside the embedded Outlook WebView without kicking out
 * to the external system browser. Kept aligned with the Android allow-list so
 * Microsoft Entra / SSO / PolSl CAS / Outlook Web redirects stay embedded.
 */
internal val INTERNAL_OUTLOOK_AUTH_HOSTS: List<String> = listOf(
    "outlook.office.com",
    "outlook.office365.com",
    "outlook.cloud.microsoft",
    "outlook.live.com",
    "office.com",
    "office365.com",
    "office.net",
    "cloud.microsoft",
    "microsoft.com",
    "microsoftonline.com",
    "microsoftonline-p.com",
    "msftauth.net",
    "msauth.net",
    "msftidentity.com",
    "live.com",
    "sharepoint.com",
    "windows.net",
    "polsl.pl",
)

internal enum class OutlookNavigationAction {
    ALLOW_INTERNAL,
    BLOCK_SILENT,
    OPEN_EXTERNAL,
}

internal fun isInternalOutlookOrAuthHost(host: String): Boolean {
    val normalized = host.trim().lowercase().trimEnd('.')
    if (normalized.isEmpty()) return false
    return INTERNAL_OUTLOOK_AUTH_HOSTS.any { allowed ->
        normalized == allowed || normalized.endsWith(".$allowed")
    }
}

internal fun isAllowedOutlookAppUrl(url: String): Boolean {
    val trimmed = url.trim()
    return trimmed.startsWith("https://outlook.office.com/", ignoreCase = true) ||
        trimmed.startsWith("https://outlook.office365.com/", ignoreCase = true) ||
        trimmed.startsWith("https://outlook.cloud.microsoft/", ignoreCase = true)
}

internal fun classifyOutlookNavigation(
    rawUrl: String,
    isPopup: Boolean = false,
): OutlookNavigationAction {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) {
        return if (isPopup) OutlookNavigationAction.BLOCK_SILENT else OutlookNavigationAction.ALLOW_INTERNAL
    }
    val lower = trimmed.lowercase()
    if (lower == "about:blank" || lower == "about:srcdoc") {
        return if (isPopup) OutlookNavigationAction.BLOCK_SILENT else OutlookNavigationAction.ALLOW_INTERNAL
    }
    if (lower.startsWith("blob:") || lower.startsWith("data:") || lower.startsWith("javascript:")) {
        return if (isPopup) OutlookNavigationAction.BLOCK_SILENT else OutlookNavigationAction.ALLOW_INTERNAL
    }

    val uri = runCatching { URI(trimmed) }.getOrNull()
    val scheme = uri?.scheme?.lowercase()
        ?: trimmed.substringBefore(':', missingDelimiterValue = "").lowercase().takeIf { it.isNotEmpty() }
        ?: return OutlookNavigationAction.BLOCK_SILENT

    if (scheme != "http" && scheme != "https") {
        return OutlookNavigationAction.OPEN_EXTERNAL
    }

    val host = uri?.host?.takeIf { it.isNotBlank() } ?: return OutlookNavigationAction.BLOCK_SILENT
    return if (isInternalOutlookOrAuthHost(host)) {
        OutlookNavigationAction.ALLOW_INTERNAL
    } else {
        OutlookNavigationAction.OPEN_EXTERNAL
    }
}
