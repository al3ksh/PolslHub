package pl.polslhub.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlin.concurrent.Volatile

expect val supportsEmbeddedOutlookWebView: Boolean

/**
 * Coordinates embedded Outlook WebView session lifecycle (logout clearing and runtime fallback
 * status) between `commonMain` UI/ViewModel code and desktop platform implementations.
 */
object OutlookWebViewSession {
    @Volatile
    var onClearSession: (suspend () -> Unit)? = null

    var isRuntimeInitFailed: Boolean by mutableStateOf(false)

    var fallbackNotice: String? by mutableStateOf(null)

    suspend fun clear() {
        onClearSession?.invoke()
    }
}

@Composable
expect fun EmbeddedOutlookWebView(
    url: String,
    reloadTrigger: Int,
    backTrigger: Int,
    modifier: Modifier = Modifier,
    onLoadingChanged: (Boolean) -> Unit = {},
    onCanGoBackChanged: (Boolean) -> Unit = {},
    onExternalUrl: (String) -> Unit = {},
)

expect fun openOutlookStandaloneWindow(
    url: String,
    fallbackOpenBrowser: (String) -> Unit,
)
