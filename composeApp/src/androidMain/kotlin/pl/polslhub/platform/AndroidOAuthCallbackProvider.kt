package pl.polslhub.platform

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Process-wide bus populated by [pl.polslhub.MainActivity] when a `polslhub://oauth`
 * or `polslhub://outlook-oauth` redirect arrives.
 */
object AndroidOAuthCallbackBus {
    private val _callbacks = MutableSharedFlow<OAuthCallbackResult>(
        replay = 1,
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    val callbacks: Flow<OAuthCallbackResult> = _callbacks.asSharedFlow()

    private val _oauth2Callbacks = MutableSharedFlow<OAuth2CallbackResult>(
        replay = 1,
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    val oauth2Callbacks: Flow<OAuth2CallbackResult> = _oauth2Callbacks.asSharedFlow()

    fun handleRedirectUri(uri: Uri?): Boolean {
        if (uri == null) return false
        if (!uri.scheme.equals(CALLBACK_SCHEME, ignoreCase = true)) {
            return false
        }

        return when {
            uri.host.equals(CALLBACK_HOST, ignoreCase = true) -> {
                val token = uri.getQueryParameter("oauth_token")?.trim().orEmpty()
                val verifier = uri.getQueryParameter("oauth_verifier")?.trim().orEmpty()
                if (token.isEmpty() || verifier.isEmpty()) {
                    false
                } else {
                    _callbacks.tryEmit(
                        OAuthCallbackResult(
                            oauthToken = token,
                            oauthVerifier = verifier,
                        ),
                    )
                    true
                }
            }
            uri.host.equals(OAUTH2_CALLBACK_HOST, ignoreCase = true) -> {
                val code = uri.getQueryParameter("code")?.trim()?.takeIf { it.isNotEmpty() }
                val state = uri.getQueryParameter("state")?.trim()?.takeIf { it.isNotEmpty() }
                val error = uri.getQueryParameter("error")?.trim()?.takeIf { it.isNotEmpty() }
                val errorDescription = uri.getQueryParameter("error_description")?.trim()?.takeIf { it.isNotEmpty() }
                if (code == null && error == null) {
                    false
                } else {
                    _oauth2Callbacks.tryEmit(
                        OAuth2CallbackResult(
                            code = code,
                            state = state,
                            error = error,
                            errorDescription = errorDescription,
                        ),
                    )
                    true
                }
            }
            else -> false
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun clearPendingCallback() {
        _callbacks.resetReplayCache()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun clearPendingOAuth2Callback() {
        _oauth2Callbacks.resetReplayCache()
    }

    const val CALLBACK_SCHEME = "polslhub"
    const val CALLBACK_HOST = "oauth"
    const val CALLBACK_URI = "polslhub://oauth"
    const val OAUTH2_CALLBACK_HOST = "outlook-oauth"
    const val OAUTH2_CALLBACK_URI = "polslhub://outlook-oauth"
}

/**
 * Android [OAuthCallbackProvider] using Custom Tabs + `polslhub://oauth` and `polslhub://outlook-oauth` deep-link callbacks.
 */
class AndroidOAuthCallbackProvider(
    private val context: Context? = null,
) : OAuthCallbackProvider {

    override val supportsCallbackUri: Boolean = true
    override val defaultCallbackUri: String = AndroidOAuthCallbackBus.CALLBACK_URI
    override val incomingCallbacks: Flow<OAuthCallbackResult> = AndroidOAuthCallbackBus.callbacks

    override val defaultOAuth2RedirectUri: String = AndroidOAuthCallbackBus.OAUTH2_CALLBACK_URI
    override val incomingOAuth2Callbacks: Flow<OAuth2CallbackResult> = AndroidOAuthCallbackBus.oauth2Callbacks

    override suspend fun startLocalCallbackServer(): LocalOAuthServerHandle? = null
    override suspend fun startLocalOAuth2Server(): LocalOAuth2ServerHandle? = null

    fun openBrowser(url: String) {
        val ctx = context ?: return
        openInCustomTabsOrBrowser(ctx, url)
    }

    companion object {
        fun openInCustomTabsOrBrowser(context: Context, url: String) {
            val uri = Uri.parse(url)
            val customTabsIntent = CustomTabsIntent.Builder()
                .setShowTitle(true)
                .build()
            if (context !is Activity) {
                customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                customTabsIntent.launchUrl(context, uri)
            } catch (_: ActivityNotFoundException) {
                launchFallbackBrowser(context, uri)
            } catch (_: SecurityException) {
                launchFallbackBrowser(context, uri)
            }
        }

        private fun launchFallbackBrowser(context: Context, uri: Uri) {
            val viewIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            runCatching { context.startActivity(viewIntent) }
        }
    }
}
