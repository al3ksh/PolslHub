package pl.polslhub.usos

import io.ktor.client.HttpClient
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.http.Url
import pl.polslhub.config.UsosBuildConfig
import pl.polslhub.platform.SecretStore

data class UsosConsumerCredentials(
    val consumerKey: String,
    val consumerSecret: String,
)

data class UsosAccessTokenPair(
    val accessToken: String,
    val accessTokenSecret: String,
)

data class UsosRequestTokenResult(
    val requestToken: String,
    val requestTokenSecret: String,
    val callbackConfirmed: Boolean,
    val authorizeUrl: String,
)

/**
 * OAuth 1.0a client for `https://usosapi.polsl.pl/`.
 *
 * Only requests scopes `studies|grades|crstests|offline_access`, stores access tokens in [SecretStore],
 * and never logs consumer secrets, token secrets, or access tokens.
 */
class UsosOAuthClient(
    private val httpClient: HttpClient,
    private val secretStore: SecretStore,
    private val signer: OAuth1Signer = OAuth1Signer(),
    private val baseUrl: String = DEFAULT_BASE_URL,
) {
    init {
        validateUsosBaseUrl(baseUrl)
    }

    /**
     * Resolves USOS Consumer Key and Consumer Secret from [SecretStore] overrides if present,
     * otherwise from [UsosBuildConfig].
     */
    suspend fun getConsumerCredentials(): UsosConsumerCredentials {
        val overrideKey = secretStore.get(KEY_CONSUMER_KEY)?.trim().orEmpty()
        val overrideSecret = secretStore.get(KEY_CONSUMER_SECRET)?.trim().orEmpty()
        val key = overrideKey.ifEmpty { UsosBuildConfig.CONSUMER_KEY.trim() }
        val secret = overrideSecret.ifEmpty { UsosBuildConfig.CONSUMER_SECRET.trim() }
        if (key.isEmpty() || secret.isEmpty()) {
            throw UsosAuthExpiredException(
                message = "Brak klucza aplikacji USOS (Consumer Key / Secret).",
                errorCode = "consumer_missing",
            )
        }
        return UsosConsumerCredentials(consumerKey = key, consumerSecret = secret)
    }

    suspend fun hasConsumerCredentials(): Boolean {
        val overrideKey = secretStore.get(KEY_CONSUMER_KEY)?.trim().orEmpty()
        val overrideSecret = secretStore.get(KEY_CONSUMER_SECRET)?.trim().orEmpty()
        val key = overrideKey.ifEmpty { UsosBuildConfig.CONSUMER_KEY.trim() }
        val secret = overrideSecret.ifEmpty { UsosBuildConfig.CONSUMER_SECRET.trim() }
        return key.isNotEmpty() && secret.isNotEmpty()
    }

    suspend fun setConsumerCredentialsOverride(consumerKey: String, consumerSecret: String) {
        secretStore.put(KEY_CONSUMER_KEY, consumerKey.trim())
        secretStore.put(KEY_CONSUMER_SECRET, consumerSecret.trim())
    }

    suspend fun clearConsumerCredentialsOverride() {
        secretStore.delete(KEY_CONSUMER_KEY)
        secretStore.delete(KEY_CONSUMER_SECRET)
    }

    suspend fun getAccessTokenPair(): UsosAccessTokenPair? {
        val token = secretStore.get(KEY_ACCESS_TOKEN)?.trim().orEmpty()
        val secret = secretStore.get(KEY_ACCESS_SECRET)?.trim().orEmpty()
        return if (token.isNotEmpty() && secret.isNotEmpty()) {
            UsosAccessTokenPair(accessToken = token, accessTokenSecret = secret)
        } else {
            null
        }
    }

    suspend fun isLoggedIn(): Boolean = getAccessTokenPair() != null

    /**
     * Step 1: Requests an unauthorized OAuth 1.0a request token with scopes `studies|grades|crstests|offline_access`.
     */
    suspend fun fetchRequestToken(
        oauthCallback: String = CALLBACK_OOB,
    ): UsosRequestTokenResult {
        val credentials = getConsumerCredentials()
        val endpoint = "${normalizedBase()}services/oauth/request_token"
        val formParams = linkedMapOf(
            "scopes" to REQUIRED_SCOPES,
        )
        val authHeader = signer.buildAuthorizationHeader(
            method = "POST",
            url = endpoint,
            consumerKey = credentials.consumerKey,
            consumerSecret = credentials.consumerSecret,
            callback = oauthCallback,
            formParams = formParams,
        )

        val response = try {
            httpClient.post(endpoint) {
                header(HttpHeaders.Authorization, authHeader)
                setBody(
                    FormDataContent(
                        Parameters.build {
                            append("scopes", REQUIRED_SCOPES)
                        },
                    ),
                )
            }
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            throw UsosNetworkException("Błąd połączenia podczas uzyskiwania request tokena USOS.", cause = e)
        }

        val bodyText = response.bodyAsText()
        if (response.status != HttpStatusCode.OK) {
            throw parseOAuthHttpError(response.status.value, bodyText)
        }

        val parsed = parseFormUrlEncoded(bodyText)
        val token = parsed["oauth_token"]?.takeIf { it.isNotBlank() }
            ?: throw UsosParseException("Brak oauth_token w odpowiedzi USOS request_token.")
        val tokenSecret = parsed["oauth_token_secret"]?.takeIf { it.isNotBlank() }
            ?: throw UsosParseException("Brak oauth_token_secret w odpowiedzi USOS request_token.")
        val confirmed = parsed["oauth_callback_confirmed"]?.equals("true", ignoreCase = true) ?: false

        return UsosRequestTokenResult(
            requestToken = token,
            requestTokenSecret = tokenSecret,
            callbackConfirmed = confirmed,
            authorizeUrl = buildAuthorizeUrl(token),
        )
    }

    /**
     * Step 2: Builds the browser authorization URL on `https://usosapi.polsl.pl/services/oauth/authorize`.
     */
    fun buildAuthorizeUrl(requestToken: String, interactivity: String? = null): String {
        val encodedToken = OAuth1Signer.percentEncode(requestToken)
        return buildString {
            append(normalizedBase())
            append("services/oauth/authorize?oauth_token=")
            append(encodedToken)
            if (!interactivity.isNullOrBlank()) {
                append("&interactivity=")
                append(OAuth1Signer.percentEncode(interactivity))
            }
        }
    }

    /**
     * Step 3: Exchanges the authorized request token and verifier for a long-lived access token
     * (`offline_access`) and stores it in [SecretStore].
     */
    suspend fun exchangeAccessToken(
        requestToken: String,
        requestTokenSecret: String,
        verifier: String,
    ): UsosAccessTokenPair {
        val cleanVerifier = verifier.trim()
        if (cleanVerifier.isEmpty()) {
            throw UsosApiException("Kod weryfikacyjny (PIN) jest pusty.")
        }
        val credentials = getConsumerCredentials()
        val endpoint = "${normalizedBase()}services/oauth/access_token"
        val authHeader = signer.buildAuthorizationHeader(
            method = "POST",
            url = endpoint,
            consumerKey = credentials.consumerKey,
            consumerSecret = credentials.consumerSecret,
            token = requestToken,
            tokenSecret = requestTokenSecret,
            verifier = cleanVerifier,
        )

        val response = try {
            httpClient.post(endpoint) {
                header(HttpHeaders.Authorization, authHeader)
            }
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            throw UsosNetworkException("Błąd połączenia podczas wymiany tokena USOS.", cause = e)
        }

        val bodyText = response.bodyAsText()
        if (response.status != HttpStatusCode.OK) {
            throw parseOAuthHttpError(response.status.value, bodyText)
        }

        val parsed = parseFormUrlEncoded(bodyText)
        val accessToken = parsed["oauth_token"]?.takeIf { it.isNotBlank() }
            ?: throw UsosParseException("Brak oauth_token w odpowiedzi USOS access_token.")
        val accessSecret = parsed["oauth_token_secret"]?.takeIf { it.isNotBlank() }
            ?: throw UsosParseException("Brak oauth_token_secret w odpowiedzi USOS access_token.")

        secretStore.put(KEY_ACCESS_TOKEN, accessToken)
        secretStore.put(KEY_ACCESS_SECRET, accessSecret)

        return UsosAccessTokenPair(accessToken = accessToken, accessTokenSecret = accessSecret)
    }

    /**
     * Clears stored USOS access token and secret from [SecretStore].
     * Optionally attempts a best-effort `services/oauth/revoke_token` call first.
     */
    suspend fun logout(revokeOnServer: Boolean = false) {
        if (revokeOnServer) {
            runCatching {
                val credentials = getConsumerCredentials()
                val tokenPair = getAccessTokenPair() ?: return@runCatching
                val endpoint = "${normalizedBase()}services/oauth/revoke_token"
                val authHeader = signer.buildAuthorizationHeader(
                    method = "POST",
                    url = endpoint,
                    consumerKey = credentials.consumerKey,
                    consumerSecret = credentials.consumerSecret,
                    token = tokenPair.accessToken,
                    tokenSecret = tokenPair.accessTokenSecret,
                )
                httpClient.post(endpoint) {
                    header(HttpHeaders.Authorization, authHeader)
                }
            }
        }
        secretStore.delete(KEY_ACCESS_TOKEN)
        secretStore.delete(KEY_ACCESS_SECRET)
    }

    private fun normalizedBase(): String =
        if (baseUrl.endsWith('/')) baseUrl else "$baseUrl/"

    private fun parseOAuthHttpError(statusCode: Int, bodyText: String): UsosApiException {
        if (statusCode == 401) {
            return UsosAuthExpiredException(
                message = "Błąd autoryzacji USOS (HTTP 401). Sprawdź klucz aplikacji lub kod weryfikacyjny.",
                statusCode = statusCode,
            )
        }
        if (statusCode >= 500) {
            return UsosNetworkException(
                message = "Serwer USOS zwrócił błąd HTTP $statusCode.",
                statusCode = statusCode,
            )
        }
        return UsosApiException(
            message = "Błąd USOS OAuth (HTTP $statusCode): ${bodyText.take(200)}",
            statusCode = statusCode,
        )
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://usosapi.polsl.pl/"
        const val REQUIRED_SCOPES = "studies|grades|crstests|offline_access"
        const val CALLBACK_OOB = "oob"
        const val CALLBACK_ANDROID = "polslhub://oauth"

        const val KEY_CONSUMER_KEY = "usos_consumer_key"
        const val KEY_CONSUMER_SECRET = "usos_consumer_secret"
        const val KEY_ACCESS_TOKEN = "usos_access_token"
        const val KEY_ACCESS_SECRET = "usos_access_secret"

        internal fun validateUsosBaseUrl(rawUrl: String) {
            val parsed = Url(rawUrl)
            require(parsed.protocol.name == "https") {
                "USOS baseUrl must use HTTPS: $rawUrl"
            }
            require(parsed.host.equals("usosapi.polsl.pl", ignoreCase = true)) {
                "USOS baseUrl must target usosapi.polsl.pl only: $rawUrl"
            }
        }

        internal fun parseFormUrlEncoded(body: String): Map<String, String> {
            val result = linkedMapOf<String, String>()
            for (part in body.split('&')) {
                if (part.isBlank()) continue
                val eqIdx = part.indexOf('=')
                if (eqIdx >= 0) {
                    val k = OAuth1Signer.percentDecode(part.substring(0, eqIdx), plusAsSpace = true)
                    val v = OAuth1Signer.percentDecode(part.substring(eqIdx + 1), plusAsSpace = true)
                    result[k] = v
                }
            }
            return result
        }
    }
}
