package pl.polslhub.mail

import pl.polslhub.platform.secureRandomBytes
import pl.polslhub.platform.sha256 as platformSha256
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * RFC 7636 PKCE (`S256`) helper backed by Ktor SHA-256 and stdlib unpadded Base64URL encoding.
 */
object PkceHelper {

    /**
     * Generates a cryptographically-sized RFC 7636 `code_verifier` (43..128 URL-safe characters).
     */
    fun generateVerifier(byteLength: Int = 32): String {
        require(byteLength in 32..96) {
            "PKCE verifier byteLength must be in 32..96 to produce 43..128 characters."
        }
        return base64UrlEncode(secureRandomBytes(byteLength))
    }

    /**
     * Computes the RFC 7636 `S256` `code_challenge = BASE64URL(SHA256(ASCII(code_verifier)))`.
     */
    fun computeChallenge(verifier: String): String {
        require(verifier.isNotEmpty()) { "PKCE verifier must not be empty." }
        val digest = sha256(verifier.encodeToByteArray())
        return base64UrlEncode(digest)
    }

    /**
     * Generates a URL-safe random OAuth 2.0 `state` token.
     */
    fun generateState(byteLength: Int = 24): String {
        require(byteLength >= 16) { "OAuth state byteLength must be at least 16." }
        return base64UrlEncode(secureRandomBytes(byteLength))
    }

    /**
     * Computes the FIPS 180-4 SHA-256 digest returning 32 bytes.
     */
    fun sha256(input: ByteArray): ByteArray = platformSha256(input)

    /**
     * Encodes [bytes] using RFC 4648 Section 5 Base64URL without `=` padding.
     */
    @OptIn(ExperimentalEncodingApi::class)
    fun base64UrlEncode(bytes: ByteArray): String =
        Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(bytes)
}
