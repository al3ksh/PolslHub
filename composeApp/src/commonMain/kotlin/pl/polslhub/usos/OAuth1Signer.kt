package pl.polslhub.usos

import kotlin.random.Random

/**
 * Pure-Kotlin RFC 5849 OAuth 1.0a HMAC-SHA1 signer and cryptographic utilities.
 *
 * Never logs or exposes consumer secrets, token secrets, or access tokens.
 */
class OAuth1Signer(
    private val timestampProvider: () -> Long = { currentEpochSeconds() },
    private val nonceProvider: () -> String = { generateNonce() },
) {
    /**
     * Generates an RFC 5849 `Authorization: OAuth ...` header value for an HTTP request.
     *
     * @param method HTTP method (e.g. `"GET"`, `"POST"`).
     * @param url Request URL (may include query parameters, which are normalized into the base string).
     * @param consumerKey OAuth consumer key.
     * @param consumerSecret OAuth consumer secret.
     * @param token OAuth request/access token, or `null` for 2-legged requests.
     * @param tokenSecret OAuth token secret, or `null` if [token] is `null`.
     * @param callback Optional `oauth_callback` (used for `request_token`).
     * @param verifier Optional `oauth_verifier` (used for `access_token`).
     * @param formParams Optional `application/x-www-form-urlencoded` body parameters to include in signature.
     */
    fun buildAuthorizationHeader(
        method: String,
        url: String,
        consumerKey: String,
        consumerSecret: String,
        token: String? = null,
        tokenSecret: String? = null,
        callback: String? = null,
        verifier: String? = null,
        formParams: Map<String, String> = emptyMap(),
    ): String {
        val timestamp = timestampProvider().toString()
        val nonce = nonceProvider()

        val oauthParams = linkedMapOf(
            "oauth_consumer_key" to consumerKey,
            "oauth_nonce" to nonce,
            "oauth_signature_method" to "HMAC-SHA1",
            "oauth_timestamp" to timestamp,
            "oauth_version" to "1.0",
        )
        if (!callback.isNullOrEmpty()) {
            oauthParams["oauth_callback"] = callback
        }
        if (!token.isNullOrEmpty()) {
            oauthParams["oauth_token"] = token
        }
        if (!verifier.isNullOrEmpty()) {
            oauthParams["oauth_verifier"] = verifier
        }

        val signature = sign(
            method = method,
            url = url,
            oauthParams = oauthParams,
            formParams = formParams,
            consumerSecret = consumerSecret,
            tokenSecret = tokenSecret,
        )

        val headerParams = LinkedHashMap<String, String>(oauthParams.size + 1).apply {
            putAll(oauthParams)
            put("oauth_signature", signature)
        }

        return "OAuth " + headerParams.entries
            .sortedBy { it.key }
            .joinToString(", ") { (k, v) ->
                "${percentEncode(k)}=\"${percentEncode(v)}\""
            }
    }

    internal fun buildSignatureBaseString(
        method: String,
        url: String,
        oauthParams: Map<String, String>,
        formParams: Map<String, String> = emptyMap(),
    ): String {
        val (baseUrl, queryParams) = splitAndNormalizeUrl(url)

        val collected = ArrayList<Pair<String, String>>(
            oauthParams.size + queryParams.size + formParams.size,
        )
        for ((k, v) in oauthParams) {
            if (k != "oauth_signature") {
                collected.add(percentEncode(k) to percentEncode(v))
            }
        }
        for ((k, v) in queryParams) {
            collected.add(percentEncode(k) to percentEncode(v))
        }
        for ((k, v) in formParams) {
            collected.add(percentEncode(k) to percentEncode(v))
        }

        collected.sortWith(compareBy<Pair<String, String>> { it.first }.thenBy { it.second })

        val normalizedParams = collected.joinToString("&") { (k, v) -> "$k=$v" }
        return "${method.uppercase()}&${percentEncode(baseUrl)}&${percentEncode(normalizedParams)}"
    }

    internal fun sign(
        method: String,
        url: String,
        oauthParams: Map<String, String>,
        formParams: Map<String, String>,
        consumerSecret: String,
        tokenSecret: String?,
    ): String {
        val baseString = buildSignatureBaseString(method, url, oauthParams, formParams)
        val signingKey = "${percentEncode(consumerSecret)}&${percentEncode(tokenSecret.orEmpty())}"
        val digest = hmacSha1(signingKey.encodeToByteArray(), baseString.encodeToByteArray())
        return base64Encode(digest)
    }

    companion object {
        /**
         * RFC 3986 percent-encoding: unreserved `[A-Za-z0-9\-._~]` remain literal;
         * all other UTF-8 bytes are encoded as `%XX` with uppercase hex digits.
         */
        fun percentEncode(value: String): String {
            val bytes = value.encodeToByteArray()
            val sb = StringBuilder(bytes.size)
            for (b in bytes) {
                val code = b.toInt() and 0xFF
                if (isUnreserved(code)) {
                    sb.append(code.toChar())
                } else {
                    sb.append('%')
                    sb.append(HEX_CHARS[code ushr 4])
                    sb.append(HEX_CHARS[code and 0x0F])
                }
            }
            return sb.toString()
        }

        /**
         * Decodes an RFC 3986 / `application/x-www-form-urlencoded` component.
         */
        fun percentDecode(value: String, plusAsSpace: Boolean = false): String {
            val out = ByteArray(value.length)
            var outIdx = 0
            var i = 0
            while (i < value.length) {
                val ch = value[i]
                when {
                    plusAsSpace && ch == '+' -> {
                        out[outIdx++] = ' '.code.toByte()
                        i++
                    }
                    ch == '%' && i + 2 < value.length -> {
                        val hi = hexDigit(value[i + 1])
                        val lo = hexDigit(value[i + 2])
                        if (hi >= 0 && lo >= 0) {
                            out[outIdx++] = ((hi shl 4) or lo).toByte()
                            i += 3
                        } else {
                            val utf8 = ch.toString().encodeToByteArray()
                            utf8.copyInto(out, outIdx)
                            outIdx += utf8.size
                            i++
                        }
                    }
                    else -> {
                        val utf8 = ch.toString().encodeToByteArray()
                        if (outIdx + utf8.size > out.size) {
                            // Multi-byte UTF-8 sequence where 1 char -> up to 4 bytes
                            return decodeUtf8WithResize(value, plusAsSpace)
                        }
                        utf8.copyInto(out, outIdx)
                        outIdx += utf8.size
                        i++
                    }
                }
            }
            return out.decodeToString(0, outIdx)
        }

        private fun decodeUtf8WithResize(value: String, plusAsSpace: Boolean): String {
            val bytes = ArrayList<Byte>(value.length * 2)
            var i = 0
            while (i < value.length) {
                val ch = value[i]
                when {
                    plusAsSpace && ch == '+' -> {
                        bytes.add(' '.code.toByte())
                        i++
                    }
                    ch == '%' && i + 2 < value.length -> {
                        val hi = hexDigit(value[i + 1])
                        val lo = hexDigit(value[i + 2])
                        if (hi >= 0 && lo >= 0) {
                            bytes.add(((hi shl 4) or lo).toByte())
                            i += 3
                        } else {
                            for (b in ch.toString().encodeToByteArray()) bytes.add(b)
                            i++
                        }
                    }
                    else -> {
                        for (b in ch.toString().encodeToByteArray()) bytes.add(b)
                        i++
                    }
                }
            }
            return bytes.toByteArray().decodeToString()
        }

        /**
         * Splits a URL into normalized base URL (RFC 5849 Section 3.4.1.2) and decoded query pairs.
         */
        internal fun splitAndNormalizeUrl(url: String): Pair<String, List<Pair<String, String>>> {
            val noFragment = url.substringBefore('#')
            val queryIdx = noFragment.indexOf('?')
            val rawBase = if (queryIdx >= 0) noFragment.substring(0, queryIdx) else noFragment
            val rawQuery = if (queryIdx >= 0) noFragment.substring(queryIdx + 1) else ""

            val schemeEnd = rawBase.indexOf("://")
            val normalizedBase = if (schemeEnd > 0) {
                val scheme = rawBase.substring(0, schemeEnd).lowercase()
                val rest = rawBase.substring(schemeEnd + 3)
                val slashIdx = rest.indexOf('/')
                val authority = if (slashIdx >= 0) rest.substring(0, slashIdx) else rest
                val path = if (slashIdx >= 0) rest.substring(slashIdx) else "/"

                val normalizedAuthority = normalizeAuthority(scheme, authority.lowercase())
                "$scheme://$normalizedAuthority$path"
            } else {
                rawBase
            }

            val queryParams = if (rawQuery.isEmpty()) {
                emptyList()
            } else {
                rawQuery.split('&')
                    .filter { it.isNotEmpty() }
                    .map { part ->
                        val eqIdx = part.indexOf('=')
                        if (eqIdx >= 0) {
                            percentDecode(part.substring(0, eqIdx), plusAsSpace = true) to
                                percentDecode(part.substring(eqIdx + 1), plusAsSpace = true)
                        } else {
                            percentDecode(part, plusAsSpace = true) to ""
                        }
                    }
            }

            return normalizedBase to queryParams
        }

        private fun normalizeAuthority(scheme: String, authority: String): String {
            if (authority.startsWith("[")) {
                // IPv6 host
                val closeBracket = authority.indexOf(']')
                if (closeBracket < 0) return authority
                val hostPart = authority.substring(0, closeBracket + 1)
                val portPart = authority.substring(closeBracket + 1)
                return if ((scheme == "http" && portPart == ":80") || (scheme == "https" && portPart == ":443")) {
                    hostPart
                } else {
                    authority
                }
            }
            val colonIdx = authority.lastIndexOf(':')
            if (colonIdx < 0) return authority
            val host = authority.substring(0, colonIdx)
            val port = authority.substring(colonIdx + 1)
            return if ((scheme == "http" && port == "80") || (scheme == "https" && port == "443")) {
                host
            } else {
                authority
            }
        }

        /**
         * Computes HMAC-SHA1(key, data) returning 20 bytes.
         */
        fun hmacSha1(key: ByteArray, data: ByteArray): ByteArray {
            val blockSize = 64
            val normalizedKey = if (key.size > blockSize) sha1(key) else key
            val paddedKey = ByteArray(blockSize)
            normalizedKey.copyInto(paddedKey)

            val innerPad = ByteArray(blockSize)
            val outerPad = ByteArray(blockSize)
            for (i in 0 until blockSize) {
                val b = paddedKey[i].toInt() and 0xFF
                innerPad[i] = (b xor 0x36).toByte()
                outerPad[i] = (b xor 0x5C).toByte()
            }

            val innerInput = ByteArray(blockSize + data.size)
            innerPad.copyInto(innerInput, 0)
            data.copyInto(innerInput, blockSize)
            val innerHash = sha1(innerInput)

            val outerInput = ByteArray(blockSize + innerHash.size)
            outerPad.copyInto(outerInput, 0)
            innerHash.copyInto(outerInput, blockSize)
            return sha1(outerInput)
        }

        /**
         * Pure-Kotlin FIPS 180-4 SHA-1 digest returning 20 bytes.
         */
        fun sha1(input: ByteArray): ByteArray {
            val bitLen = input.size.toLong() * 8L
            val padZeros = (56 - (input.size + 1) % 64 + 64) % 64
            val padded = ByteArray(input.size + 1 + padZeros + 8)
            input.copyInto(padded, 0)
            padded[input.size] = 0x80.toByte()

            val lenOffset = padded.size - 8
            for (i in 0 until 8) {
                padded[lenOffset + i] = ((bitLen ushr ((7 - i) * 8)) and 0xFFL).toByte()
            }

            var h0 = 0x67452301
            var h1 = 0xEFCDAB89.toInt()
            var h2 = 0x98BADCFE.toInt()
            var h3 = 0x10325476
            var h4 = 0xC3D2E1F0.toInt()

            val w = IntArray(80)
            var offset = 0
            while (offset < padded.size) {
                for (i in 0 until 16) {
                    val j = offset + i * 4
                    w[i] = ((padded[j].toInt() and 0xFF) shl 24) or
                        ((padded[j + 1].toInt() and 0xFF) shl 16) or
                        ((padded[j + 2].toInt() and 0xFF) shl 8) or
                        (padded[j + 3].toInt() and 0xFF)
                }
                for (i in 16 until 80) {
                    val x = w[i - 3] xor w[i - 8] xor w[i - 14] xor w[i - 16]
                    w[i] = (x shl 1) or (x ushr 31)
                }

                var a = h0
                var b = h1
                var c = h2
                var d = h3
                var e = h4

                for (i in 0 until 80) {
                    val f: Int
                    val k: Int
                    when {
                        i < 20 -> {
                            f = (b and c) or (b.inv() and d)
                            k = 0x5A827999
                        }
                        i < 40 -> {
                            f = b xor c xor d
                            k = 0x6ED9EBA1
                        }
                        i < 60 -> {
                            f = (b and c) or (b and d) or (c and d)
                            k = 0x8F1BBCDC.toInt()
                        }
                        else -> {
                            f = b xor c xor d
                            k = 0xCA62C1D6.toInt()
                        }
                    }
                    val temp = ((a shl 5) or (a ushr 27)) + f + e + k + w[i]
                    e = d
                    d = c
                    c = (b shl 30) or (b ushr 2)
                    b = a
                    a = temp
                }

                h0 += a
                h1 += b
                h2 += c
                h3 += d
                h4 += e
                offset += 64
            }

            val out = ByteArray(20)
            val hs = intArrayOf(h0, h1, h2, h3, h4)
            for (i in hs.indices) {
                val v = hs[i]
                out[i * 4] = ((v ushr 24) and 0xFF).toByte()
                out[i * 4 + 1] = ((v ushr 16) and 0xFF).toByte()
                out[i * 4 + 2] = ((v ushr 8) and 0xFF).toByte()
                out[i * 4 + 3] = (v and 0xFF).toByte()
            }
            return out
        }

        fun sha1Hex(input: String): String {
            val digest = sha1(input.encodeToByteArray())
            return buildString(digest.size * 2) {
                for (b in digest) {
                    val v = b.toInt() and 0xFF
                    append(HEX_CHARS[v ushr 4].lowercaseChar())
                    append(HEX_CHARS[v and 0x0F].lowercaseChar())
                }
            }
        }

        fun base64Encode(bytes: ByteArray): String {
            if (bytes.isEmpty()) return ""
            val sb = StringBuilder(((bytes.size + 2) / 3) * 4)
            var i = 0
            while (i < bytes.size) {
                val b0 = bytes[i].toInt() and 0xFF
                val hasB1 = i + 1 < bytes.size
                val hasB2 = i + 2 < bytes.size
                val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
                val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0

                val triple = (b0 shl 16) or (b1 shl 8) or b2
                sb.append(BASE64_CHARS[(triple ushr 18) and 0x3F])
                sb.append(BASE64_CHARS[(triple ushr 12) and 0x3F])
                sb.append(if (hasB1) BASE64_CHARS[(triple ushr 6) and 0x3F] else '=')
                sb.append(if (hasB2) BASE64_CHARS[triple and 0x3F] else '=')
                i += 3
            }
            return sb.toString()
        }

        private fun isUnreserved(code: Int): Boolean =
            (code in 'A'.code..'Z'.code) ||
                (code in 'a'.code..'z'.code) ||
                (code in '0'.code..'9'.code) ||
                code == '-'.code ||
                code == '.'.code ||
                code == '_'.code ||
                code == '~'.code

        private fun hexDigit(ch: Char): Int = when (ch) {
            in '0'..'9' -> ch - '0'
            in 'A'..'F' -> ch - 'A' + 10
            in 'a'..'f' -> ch - 'a' + 10
            else -> -1
        }

        private fun currentEpochSeconds(): Long =
            kotlinx.datetime.Clock.System.now().epochSeconds

        private fun generateNonce(): String {
            val chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
            return buildString(24) {
                repeat(24) {
                    append(chars[Random.nextInt(chars.length)])
                }
            }
        }

        private const val HEX_CHARS = "0123456789ABCDEF"
        private const val BASE64_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    }
}
