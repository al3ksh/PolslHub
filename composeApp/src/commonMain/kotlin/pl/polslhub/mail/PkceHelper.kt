package pl.polslhub.mail

import kotlin.random.Random

/**
 * Pure-Kotlin RFC 7636 PKCE (`S256`) helper with FIPS 180-4 SHA-256 and unpadded Base64URL encoding.
 */
object PkceHelper {

    /**
     * Generates a cryptographically-sized RFC 7636 `code_verifier` (43..128 URL-safe characters).
     */
    fun generateVerifier(byteLength: Int = 32): String {
        require(byteLength in 32..96) {
            "PKCE verifier byteLength must be in 32..96 to produce 43..128 characters."
        }
        return base64UrlEncode(Random.nextBytes(byteLength))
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
        return base64UrlEncode(Random.nextBytes(byteLength))
    }

    /**
     * Pure-Kotlin FIPS 180-4 SHA-256 digest returning 32 bytes.
     */
    fun sha256(input: ByteArray): ByteArray {
        val bitLen = input.size.toLong() * 8L
        val padZeros = (56 - (input.size + 1) % 64 + 64) % 64
        val padded = ByteArray(input.size + 1 + padZeros + 8)
        input.copyInto(padded, 0)
        padded[input.size] = 0x80.toByte()

        val lenOffset = padded.size - 8
        for (i in 0 until 8) {
            padded[lenOffset + i] = ((bitLen ushr ((7 - i) * 8)) and 0xFFL).toByte()
        }

        var h0 = 0x6A09E667
        var h1 = 0xBB67AE85.toInt()
        var h2 = 0x3C6EF372
        var h3 = 0xA54FF53A.toInt()
        var h4 = 0x510E527F
        var h5 = 0x9B05688C.toInt()
        var h6 = 0x1F83D9AB
        var h7 = 0x5BE0CD19

        val w = IntArray(64)
        var offset = 0
        while (offset < padded.size) {
            for (i in 0 until 16) {
                val j = offset + i * 4
                w[i] = ((padded[j].toInt() and 0xFF) shl 24) or
                    ((padded[j + 1].toInt() and 0xFF) shl 16) or
                    ((padded[j + 2].toInt() and 0xFF) shl 8) or
                    (padded[j + 3].toInt() and 0xFF)
            }
            for (i in 16 until 64) {
                val s0 = w[i - 15].rotateRight(7) xor w[i - 15].rotateRight(18) xor (w[i - 15] ushr 3)
                val s1 = w[i - 2].rotateRight(17) xor w[i - 2].rotateRight(19) xor (w[i - 2] ushr 10)
                w[i] = w[i - 16] + s0 + w[i - 7] + s1
            }

            var a = h0
            var b = h1
            var c = h2
            var d = h3
            var e = h4
            var f = h5
            var g = h6
            var h = h7

            for (i in 0 until 64) {
                val s1 = e.rotateRight(6) xor e.rotateRight(11) xor e.rotateRight(25)
                val ch = (e and f) xor (e.inv() and g)
                val temp1 = h + s1 + ch + SHA256_K[i] + w[i]
                val s0 = a.rotateRight(2) xor a.rotateRight(13) xor a.rotateRight(22)
                val maj = (a and b) xor (a and c) xor (b and c)
                val temp2 = s0 + maj

                h = g
                g = f
                f = e
                e = d + temp1
                d = c
                c = b
                b = a
                a = temp1 + temp2
            }

            h0 += a
            h1 += b
            h2 += c
            h3 += d
            h4 += e
            h5 += f
            h6 += g
            h7 += h
            offset += 64
        }

        val out = ByteArray(32)
        val hs = intArrayOf(h0, h1, h2, h3, h4, h5, h6, h7)
        for (i in hs.indices) {
            val v = hs[i]
            out[i * 4] = ((v ushr 24) and 0xFF).toByte()
            out[i * 4 + 1] = ((v ushr 16) and 0xFF).toByte()
            out[i * 4 + 2] = ((v ushr 8) and 0xFF).toByte()
            out[i * 4 + 3] = (v and 0xFF).toByte()
        }
        return out
    }

    /**
     * Encodes [bytes] using RFC 4648 Section 5 Base64URL without `=` padding.
     */
    fun base64UrlEncode(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val sb = StringBuilder(((bytes.size * 4) + 2) / 3)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0

            val triple = (b0 shl 16) or (b1 shl 8) or b2
            sb.append(BASE64URL_CHARS[(triple ushr 18) and 0x3F])
            sb.append(BASE64URL_CHARS[(triple ushr 12) and 0x3F])
            if (hasB1) {
                sb.append(BASE64URL_CHARS[(triple ushr 6) and 0x3F])
            }
            if (hasB2) {
                sb.append(BASE64URL_CHARS[triple and 0x3F])
            }
            i += 3
        }
        return sb.toString()
    }

    private fun Int.rotateRight(bits: Int): Int = (this ushr bits) or (this shl (32 - bits))

    private const val BASE64URL_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    private val SHA256_K = intArrayOf(
        0x428A2F98, 0x71374491, 0xB5C0FBCF.toInt(), 0xE9B5DBA5.toInt(),
        0x3956C25B, 0x59F111F1, 0x923F82A4.toInt(), 0xAB1C5ED5.toInt(),
        0xD807AA98.toInt(), 0x12835B01, 0x243185BE, 0x550C7DC3,
        0x72BE5D74, 0x80DEB1FE.toInt(), 0x9BDC06A7.toInt(), 0xC19BF174.toInt(),
        0xE49B69C1.toInt(), 0xEFBE4786.toInt(), 0x0FC19DC6, 0x240CA1CC,
        0x2DE92C6F, 0x4A7484AA, 0x5CB0A9DC, 0x76F988DA,
        0x983E5152.toInt(), 0xA831C66D.toInt(), 0xB00327C8.toInt(), 0xBF597FC7.toInt(),
        0xC6E00BF3.toInt(), 0xD5A79147.toInt(), 0x06CA6351, 0x14292967,
        0x27B70A85, 0x2E1B2138, 0x4D2C6DFC, 0x53380D13,
        0x650A7354, 0x766A0ABB, 0x81C2C92E.toInt(), 0x92722C85.toInt(),
        0xA2BFE8A1.toInt(), 0xA81A664B.toInt(), 0xC24B8B70.toInt(), 0xC76C51A3.toInt(),
        0xD192E819.toInt(), 0xD6990624.toInt(), 0xF40E3585.toInt(), 0x106AA070,
        0x19A4C116, 0x1E376C08, 0x2748774C, 0x34B0BCB5,
        0x391C0CB3, 0x4ED8AA4A, 0x5B9CCA4F, 0x682E6FF3,
        0x748F82EE, 0x78A5636F, 0x84C87814.toInt(), 0x8CC70208.toInt(),
        0x90BEFFFA.toInt(), 0xA4506CEB.toInt(), 0xBEF9A3F7.toInt(), 0xC67178F2.toInt(),
    )
}
