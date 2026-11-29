package pl.polslhub.platform

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * OAuth 1.0a authorization callback payload received from USOS.
 */
data class OAuthCallbackResult(
    val oauthToken: String,
    val oauthVerifier: String,
)

/**
 * OAuth 2.0 PKCE authorization callback payload received from Microsoft Entra ID.
 */
data class OAuth2CallbackResult(
    val code: String?,
    val state: String?,
    val error: String? = null,
    val errorDescription: String? = null,
)

/**
 * Active local HTTP loopback server handle used on Desktop to receive OAuth callbacks.
 */
interface LocalOAuthServerHandle : AutoCloseable {
    val callbackUrl: String
    suspend fun awaitCallback(timeoutMs: Long = 300_000L): OAuthCallbackResult?
    override fun close()
}

/**
 * Active local HTTP loopback server handle used on Desktop to receive OAuth 2.0 PKCE callbacks.
 */
interface LocalOAuth2ServerHandle : AutoCloseable {
    val callbackUrl: String
    suspend fun awaitCallback(timeoutMs: Long = 180_000L): OAuth2CallbackResult?
    override fun close()
}

/**
 * Platform OAuth callback provider.
 *
 * - Android uses custom URI schemes `polslhub://oauth` (USOS) and `polslhub://outlook-oauth` (Outlook).
 * - Desktop supports both `oob` PIN flow and local loopback servers via [startLocalCallbackServer] / [startLocalOAuth2Server].
 */
interface OAuthCallbackProvider {
    val supportsCallbackUri: Boolean
    val defaultCallbackUri: String
    suspend fun startLocalCallbackServer(): LocalOAuthServerHandle?
    val incomingCallbacks: Flow<OAuthCallbackResult>

    val defaultOAuth2RedirectUri: String
        get() = "http://localhost"

    suspend fun startLocalOAuth2Server(): LocalOAuth2ServerHandle? = null

    val incomingOAuth2Callbacks: Flow<OAuth2CallbackResult>
        get() = emptyFlow()
}
