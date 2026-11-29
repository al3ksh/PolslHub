package pl.polslhub.platform

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

actual val supportsEmbeddedOutlookWebView: Boolean = true

private val INTERNAL_OUTLOOK_AUTH_HOSTS = listOf(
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

private fun isInternalOutlookOrAuthHost(host: String): Boolean {
    val normalized = host.trim().lowercase().trimEnd('.')
    if (normalized.isEmpty()) return false
    return INTERNAL_OUTLOOK_AUTH_HOSTS.any { allowed ->
        normalized == allowed || normalized.endsWith(".$allowed")
    }
}

private fun sanitizeMobileChromeUserAgent(rawUa: String?): String {
    val ua = rawUa?.trim().orEmpty()
    if (ua.isEmpty()) {
        return "Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    }
    // Strip WebView markers (`; wv` and `Version/4.0 `) so Microsoft Entra / Outlook Web
    // renders the normal mobile web app instead of hanging on WebView checks.
    return ua
        .replace("; wv)", ")")
        .replace("; wv;", ";")
        .replace(Regex("""Version/\d+\.\d+\s+"""), "")
}

@SuppressLint("SetJavaScriptEnabled")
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
    val latestOnLoadingChanged by rememberUpdatedState(onLoadingChanged)
    val latestOnCanGoBackChanged by rememberUpdatedState(onCanGoBackChanged)
    val latestOnExternalUrl by rememberUpdatedState(onExternalUrl)

    // Plain holder so storing the WebView inside AndroidView.factory never triggers recomposition.
    val webViewHolder = remember { arrayOfNulls<WebView>(1) }
    var lastHandledReload by remember { mutableIntStateOf(reloadTrigger) }
    var lastHandledBack by remember { mutableIntStateOf(backTrigger) }

    LaunchedEffect(reloadTrigger) {
        val webView = webViewHolder[0] ?: return@LaunchedEffect
        if (reloadTrigger != lastHandledReload) {
            lastHandledReload = reloadTrigger
            latestOnLoadingChanged(true)
            webView.reload()
        }
    }

    LaunchedEffect(backTrigger) {
        val webView = webViewHolder[0] ?: return@LaunchedEffect
        if (backTrigger != lastHandledBack) {
            lastHandledBack = backTrigger
            if (webView.canGoBack()) {
                webView.goBack()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val view = webViewHolder[0]
            webViewHolder[0] = null
            view?.stopLoading()
            view?.destroy()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setBackgroundColor(Color.TRANSPARENT)

                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.javaScriptCanOpenWindowsAutomatically = true
                settings.setSupportMultipleWindows(false)
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                settings.userAgentString = sanitizeMobileChromeUserAgent(settings.userAgentString)

                val webView = this
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(webView, true)
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        super.onProgressChanged(view, newProgress)
                        latestOnLoadingChanged(newProgress < 95)
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): Boolean {
                        val uri = request?.url ?: return false
                        if (!request.isForMainFrame) return false
                        val scheme = uri.scheme?.lowercase().orEmpty()
                        if (scheme != "http" && scheme != "https") {
                            latestOnLoadingChanged(false)
                            latestOnExternalUrl(uri.toString())
                            return true
                        }
                        val host = uri.host.orEmpty()
                        if (isInternalOutlookOrAuthHost(host) || !request.hasGesture()) {
                            return false
                        }
                        latestOnLoadingChanged(false)
                        latestOnExternalUrl(uri.toString())
                        return true
                    }

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        latestOnLoadingChanged(true)
                        latestOnCanGoBackChanged(view?.canGoBack() == true)
                    }

                    override fun onPageCommitVisible(view: WebView?, url: String?) {
                        super.onPageCommitVisible(view, url)
                        latestOnCanGoBackChanged(view?.canGoBack() == true)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        latestOnLoadingChanged(false)
                        latestOnCanGoBackChanged(view?.canGoBack() == true)
                        runCatching { CookieManager.getInstance().flush() }
                    }

                    override fun doUpdateVisitedHistory(
                        view: WebView?,
                        url: String?,
                        isReload: Boolean,
                    ) {
                        super.doUpdateVisitedHistory(view, url, isReload)
                        latestOnCanGoBackChanged(view?.canGoBack() == true)
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?,
                    ) {
                        super.onReceivedError(view, request, error)
                        if (request?.isForMainFrame == true) {
                            latestOnLoadingChanged(false)
                        }
                    }

                    override fun onReceivedHttpError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        errorResponse: WebResourceResponse?,
                    ) {
                        super.onReceivedHttpError(view, request, errorResponse)
                        if (request?.isForMainFrame == true) {
                            latestOnLoadingChanged(false)
                        }
                    }
                }

                webViewHolder[0] = this
                loadUrl(url)
            }
        },
        update = { webView ->
            webViewHolder[0] = webView
            latestOnCanGoBackChanged(webView.canGoBack())
        },
    )
}

actual fun openOutlookStandaloneWindow(
    url: String,
    fallbackOpenBrowser: (String) -> Unit,
) {
    fallbackOpenBrowser(url)
}
