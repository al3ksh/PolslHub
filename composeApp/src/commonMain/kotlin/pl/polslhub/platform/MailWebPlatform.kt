package pl.polslhub.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

expect val supportsEmbeddedOutlookWebView: Boolean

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
