package pl.polslhub.mail

import io.ktor.client.HttpClient
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import pl.polslhub.platform.OAuth2CallbackResult
import pl.polslhub.platform.SecretStore

const val OUTLOOK_WEB_URL: String = "https://outlook.office.com/mail/"

open class OutlookException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

class OutlookAdminConsentRequiredException(
    val details: String,
    message: String = "Administrator uczelni wymaga zatwierdzenia dostępu aplikacji do poczty Polsl.",
) : OutlookException(message)

class OutlookAuthExpiredException(
    message: String,
    cause: Throwable? = null,
) : OutlookException(message, cause)

class OutlookApiException(
    message: String,
    val httpStatus: Int? = null,
    val errorCode: String? = null,
    cause: Throwable? = null,
) : OutlookException(message, cause)

@Serializable
data class OutlookTokenSet(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresInSec: Long = 3600L,
    @SerialName("token_type") val tokenType: String = "Bearer",
    val scope: String? = null,
)

/**
 * Microsoft Entra ID (Azure AD) OAuth 2.0 + PKCE client for `@student.polsl.pl` mailboxes.
 *
 * Talks exclusively to `https://login.microsoftonline.com/{tenant}/oauth2/v2.0/...`,
 * requests minimal read-only scopes (`openid profile email offline_access User.Read Mail.Read`),
 * persists tokens in [SecretStore], and never logs secrets or tokens.
 */
class OutlookAuthClient(
    private val httpClient: HttpClient,
    private val secretStore: SecretStore,
    private val defaultTenantId: String = DEFAULT_TENANT_ID,
    private val clockMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {
    private val refreshMutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    init {
        validateTenantId(defaultTenantId)
    }

    suspend fun getClientId(): String? =
        secretStore.get(KEY_CLIENT_ID)?.trim()?.takeIf { it.isNotEmpty() }

    suspend fun setClientId(clientId: String) {
        val trimmed = clientId.trim()
        if (trimmed.isEmpty()) {
            secretStore.delete(KEY_CLIENT_ID)
        } else {
            secretStore.put(KEY_CLIENT_ID, trimmed)
        }
    }

    suspend fun isLoggedIn(): Boolean {
        val access = secretStore.get(KEY_ACCESS_TOKEN)?.trim().orEmpty()
        val refresh = secretStore.get(KEY_REFRESH_TOKEN)?.trim().orEmpty()
        return access.isNotEmpty() || refresh.isNotEmpty()
    }

    suspend fun getAccountEmail(): String? =
        secretStore.get(KEY_ACCOUNT_EMAIL)?.trim()?.takeIf { it.isNotEmpty() }

    suspend fun getAccountName(): String? =
        secretStore.get(KEY_ACCOUNT_NAME)?.trim()?.takeIf { it.isNotEmpty() }

    suspend fun saveAccountInfo(email: String?, name: String?) {
        val cleanEmail = email?.trim()?.takeIf { it.isNotEmpty() }
        val cleanName = name?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanEmail != null) {
            secretStore.put(KEY_ACCOUNT_EMAIL, cleanEmail)
        } else {
            secretStore.delete(KEY_ACCOUNT_EMAIL)
        }
        if (cleanName != null) {
            secretStore.put(KEY_ACCOUNT_NAME, cleanName)
        } else {
            secretStore.delete(KEY_ACCOUNT_NAME)
        }
    }

    fun buildAuthorizeUrl(
        clientId: String,
        redirectUri: String,
        codeChallenge: String,
        state: String,
        loginHint: String? = null,
        tenantId: String = defaultTenantId,
    ): String {
        val cleanClientId = clientId.trim()
        require(cleanClientId.isNotEmpty()) { "Wymagany jest identyfikator aplikacji (Client ID)." }
        val cleanRedirect = redirectUri.trim()
        require(cleanRedirect.isNotEmpty()) { "Wymagany jest adres przekierowania (redirect_uri)." }
        val cleanChallenge = codeChallenge.trim()
        require(cleanChallenge.isNotEmpty()) { "Wymagany jest code_challenge PKCE." }
        val cleanState = state.trim()
        require(cleanState.isNotEmpty()) { "Wymagany jest parametr state OAuth 2.0." }

        val validTenant = validateTenantId(tenantId)
        val params = buildList {
            add("client_id" to cleanClientId)
            add("response_type" to "code")
            add("redirect_uri" to cleanRedirect)
            add("response_mode" to "query")
            add("scope" to SCOPES)
            add("state" to cleanState)
            add("code_challenge" to cleanChallenge)
            add("code_challenge_method" to "S256")
            val hint = loginHint?.trim()?.takeIf { it.isNotEmpty() }
            if (hint != null) {
                add("login_hint" to hint)
            }
        }
        val query = params.joinToString("&") { (k, v) ->
            "${k.encodeURLParameter()}=${v.encodeURLParameter()}"
        }
        return "$ENTRA_BASE_URL/$validTenant/oauth2/v2.0/authorize?$query"
    }

    /**
     * Validates an [OAuth2CallbackResult] received from desktop loopback or Android deep link,
     * throwing [OutlookAdminConsentRequiredException] when tenant admin approval is required.
     */
    fun extractAuthorizationCode(
        result: OAuth2CallbackResult,
        expectedState: String? = null,
    ): String {
        if (!result.error.isNullOrBlank() || !result.errorDescription.isNullOrBlank()) {
            throw classifyOAuthError(
                error = result.error,
                errorDescription = result.errorDescription,
            )
        }
        if (expectedState != null && result.state != expectedState) {
            throw OutlookApiException("Niezgodny parametr state odpowiedzi logowania Outlook.")
        }
        return result.code?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw OutlookApiException("Brak kodu autoryzacyjnego w odpowiedzi Microsoft.")
    }

    suspend fun exchangeCodeForTokens(
        clientId: String,
        code: String,
        redirectUri: String,
        codeVerifier: String,
        tenantId: String = defaultTenantId,
    ): OutlookTokenSet {
        val cleanClientId = clientId.trim()
        if (cleanClientId.isEmpty()) {
            throw OutlookApiException("Brak identyfikatora aplikacji (Client ID).")
        }
        val cleanCode = code.trim()
        if (cleanCode.isEmpty()) {
            throw OutlookApiException("Brak kodu autoryzacyjnego OAuth 2.0.")
        }

        val tokenSet = postTokenRequest(
            tenantId = tenantId,
            formParams = listOf(
                "client_id" to cleanClientId,
                "grant_type" to "authorization_code",
                "code" to cleanCode,
                "redirect_uri" to redirectUri.trim(),
                "code_verifier" to codeVerifier,
                "scope" to SCOPES,
            ),
        )
        persistTokens(cleanClientId, tokenSet)
        return tokenSet
    }

    /**
     * Returns a valid access token from [SecretStore], silently refreshing via `refresh_token`
     * when the token is within 60 seconds of expiration.
     */
    suspend fun getValidAccessToken(): String = refreshMutex.withLock {
        val accessToken = secretStore.get(KEY_ACCESS_TOKEN)?.trim()?.takeIf { it.isNotEmpty() }
        val refreshToken = secretStore.get(KEY_REFRESH_TOKEN)?.trim()?.takeIf { it.isNotEmpty() }
        val clientId = getClientId()
        val expiresAtMs = secretStore.get(KEY_EXPIRES_AT)?.trim()?.toLongOrNull()
        val nowMs = clockMillis()

        if (accessToken != null) {
            val isFresh = expiresAtMs == null || (expiresAtMs - nowMs > REFRESH_WINDOW_MS)
            if (isFresh) {
                return@withLock accessToken
            }
            if (refreshToken != null && clientId != null) {
                return@withLock refreshAccessTokenLocked(clientId, refreshToken).accessToken
            }
            if (expiresAtMs > nowMs) {
                return@withLock accessToken
            }
            throw OutlookAuthExpiredException("Sesja Outlook wygasła. Zaloguj się ponownie.")
        }

        if (refreshToken != null && clientId != null) {
            return@withLock refreshAccessTokenLocked(clientId, refreshToken).accessToken
        }

        throw OutlookAuthExpiredException("Konto Outlook nie jest zalogowane.")
    }

    /**
     * Forces an OAuth 2.0 `refresh_token` exchange (e.g. after a 401 from Microsoft Graph).
     */
    suspend fun refreshAccessToken(): String = refreshMutex.withLock {
        val clientId = getClientId()
            ?: throw OutlookAuthExpiredException("Brak zapisanego Client ID dla konta Outlook.")
        val refreshToken = secretStore.get(KEY_REFRESH_TOKEN)?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw OutlookAuthExpiredException("Brak refresh tokena Outlook. Zaloguj się ponownie.")
        refreshAccessTokenLocked(clientId, refreshToken).accessToken
    }

    suspend fun logout(clearClientId: Boolean = false) {
        secretStore.delete(KEY_ACCESS_TOKEN)
        secretStore.delete(KEY_REFRESH_TOKEN)
        secretStore.delete(KEY_EXPIRES_AT)
        secretStore.delete(KEY_ACCOUNT_EMAIL)
        secretStore.delete(KEY_ACCOUNT_NAME)
        if (clearClientId) {
            secretStore.delete(KEY_CLIENT_ID)
        }
    }

    private suspend fun refreshAccessTokenLocked(
        clientId: String,
        refreshToken: String,
        tenantId: String = defaultTenantId,
    ): OutlookTokenSet {
        val tokenSet = postTokenRequest(
            tenantId = tenantId,
            formParams = listOf(
                "client_id" to clientId,
                "grant_type" to "refresh_token",
                "refresh_token" to refreshToken,
                "scope" to SCOPES,
            ),
        )
        persistTokens(clientId, tokenSet, fallbackRefreshToken = refreshToken)
        return tokenSet
    }

    private suspend fun persistTokens(
        clientId: String,
        tokenSet: OutlookTokenSet,
        fallbackRefreshToken: String? = null,
    ) {
        val expiresAtMs = clockMillis() + tokenSet.expiresInSec.coerceAtLeast(1L) * 1000L
        secretStore.put(KEY_CLIENT_ID, clientId)
        secretStore.put(KEY_ACCESS_TOKEN, tokenSet.accessToken)
        val refreshToStore = tokenSet.refreshToken?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackRefreshToken
        if (refreshToStore != null) {
            secretStore.put(KEY_REFRESH_TOKEN, refreshToStore)
        }
        secretStore.put(KEY_EXPIRES_AT, expiresAtMs.toString())
    }

    private suspend fun postTokenRequest(
        tenantId: String,
        formParams: List<Pair<String, String>>,
    ): OutlookTokenSet {
        val validTenant = validateTenantId(tenantId)
        val endpoint = "$ENTRA_BASE_URL/$validTenant/oauth2/v2.0/token"

        val response = try {
            httpClient.post(endpoint) {
                setBody(
                    FormDataContent(
                        Parameters.build {
                            for ((k, v) in formParams) {
                                append(k, v)
                            }
                        },
                    ),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            throw OutlookApiException(
                message = "Błąd połączenia z serwerem logowania Microsoft.",
                cause = e,
            )
        }

        val bodyText = response.bodyAsText()
        if (response.status != HttpStatusCode.OK) {
            throw parseTokenErrorResponse(response.status.value, bodyText)
        }

        val parsed = try {
            json.decodeFromString<OutlookTokenSet>(bodyText)
        } catch (e: SerializationException) {
            throw OutlookApiException("Niepoprawna odpowiedź tokenu z Microsoft Entra.", cause = e)
        } catch (e: IllegalArgumentException) {
            throw OutlookApiException("Niepoprawny format tokenu Microsoft Entra.", cause = e)
        }

        if (parsed.accessToken.isBlank()) {
            throw OutlookApiException("Serwer Microsoft nie zwrócił tokenu dostępu.")
        }
        return parsed
    }

    private fun parseTokenErrorResponse(httpStatus: Int, bodyText: String): OutlookException {
        val obj = runCatching { json.parseToJsonElement(bodyText) as? JsonObject }.getOrNull()
        val error = obj?.get("error")?.jsonPrimitive?.contentOrNull
        val errorDescription = obj?.get("error_description")?.jsonPrimitive?.contentOrNull
        val errorCodes = (obj?.get("error_codes") as? JsonArray)
            ?.mapNotNull { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
            .orEmpty()

        return classifyOAuthError(
            error = error,
            errorDescription = errorDescription,
            errorCodes = errorCodes,
            rawBody = bodyText,
            httpStatus = httpStatus,
        )
    }

    companion object {
        const val DEFAULT_TENANT_ID: String = "ab840be7-206b-432c-bd22-4c20fdc1b261"
        const val SCOPES: String = "openid profile email offline_access User.Read Mail.Read"
        const val ENTRA_BASE_URL: String = "https://login.microsoftonline.com"
        const val REFRESH_WINDOW_MS: Long = 60_000L

        const val KEY_CLIENT_ID: String = "outlook_client_id"
        const val KEY_ACCESS_TOKEN: String = "outlook_access_token"
        const val KEY_REFRESH_TOKEN: String = "outlook_refresh_token"
        const val KEY_EXPIRES_AT: String = "outlook_expires_at"
        const val KEY_ACCOUNT_EMAIL: String = "outlook_account_email"
        const val KEY_ACCOUNT_NAME: String = "outlook_account_name"

        internal fun validateTenantId(tenantId: String): String {
            val trimmed = tenantId.trim()
            require(
                trimmed.isNotEmpty() &&
                    trimmed.none { it == '/' || it == '?' || it == '#' || it.isWhitespace() },
            ) {
                "Nieprawidłowy identyfikator tenanta Microsoft Entra."
            }
            return trimmed
        }

        internal fun classifyOAuthError(
            error: String?,
            errorDescription: String?,
            errorCodes: List<String> = emptyList(),
            rawBody: String? = null,
            httpStatus: Int? = null,
        ): OutlookException {
            val combined = listOfNotNull(
                error,
                errorDescription,
                errorCodes.joinToString(" ").takeIf { it.isNotEmpty() },
                rawBody,
            ).joinToString(" ").lowercase()

            val isAdminConsent =
                "aadsts65001" in combined ||
                    "aadsts90094" in combined ||
                    "65001" in errorCodes ||
                    "90094" in errorCodes ||
                    "consent_required" in combined ||
                    ("interaction_required" in combined && ("admin" in combined || "consent" in combined || "administrator" in combined)) ||
                    ("access_denied" in combined && ("admin" in combined || "administrator" in combined || "approval" in combined || "zatwierdz" in combined))

            if (isAdminConsent) {
                val details = listOfNotNull(
                    error?.takeIf { it.isNotBlank() },
                    errorDescription?.takeIf { it.isNotBlank() },
                ).joinToString(": ").ifBlank {
                    rawBody?.takeIf { it.isNotBlank() } ?: "Admin consent required (AADSTS65001/AADSTS90094)."
                }
                return OutlookAdminConsentRequiredException(details = details)
            }

            val normalizedError = error?.trim()?.lowercase()
            val isExpiredOrInvalidGrant =
                httpStatus == 401 ||
                    normalizedError == "invalid_grant" ||
                    normalizedError == "expired_token" ||
                    "aadsts70008" in combined ||
                    "aadsts50173" in combined

            if (isExpiredOrInvalidGrant) {
                return OutlookAuthExpiredException(
                    message = errorDescription?.takeIf { it.isNotBlank() }
                        ?: "Sesja Outlook wygasła lub została unieważniona. Zaloguj się ponownie.",
                )
            }

            val message = errorDescription?.takeIf { it.isNotBlank() }
                ?: error?.takeIf { it.isNotBlank() }
                ?: "Błąd autoryzacji Microsoft Entra${httpStatus?.let { " (HTTP $it)" } ?: ""}."
            return OutlookApiException(
                message = message,
                httpStatus = httpStatus,
                errorCode = error,
            )
        }
    }
}
