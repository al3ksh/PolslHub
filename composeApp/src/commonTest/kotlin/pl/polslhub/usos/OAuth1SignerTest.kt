package pl.polslhub.usos

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OAuth1SignerTest {

    @Test
    fun rfc5849Section12CanonicalSignatureMatchesVector() {
        val signer = OAuth1Signer(
            timestampProvider = { 1191242096L },
            nonceProvider = { "kllo9940pd9333jh" },
        )

        val baseString = signer.buildSignatureBaseString(
            method = "GET",
            url = "http://photos.example.net/photos?file=vacation.jpg&size=original",
            oauthParams = mapOf(
                "oauth_consumer_key" to "dpf43f3p2l4k3l03",
                "oauth_nonce" to "kllo9940pd9333jh",
                "oauth_signature_method" to "HMAC-SHA1",
                "oauth_timestamp" to "1191242096",
                "oauth_token" to "nnch734d00sl2jdk",
                "oauth_version" to "1.0",
            ),
        )

        assertEquals(
            "GET&http%3A%2F%2Fphotos.example.net%2Fphotos&" +
                "file%3Dvacation.jpg%26oauth_consumer_key%3Ddpf43f3p2l4k3l03%26" +
                "oauth_nonce%3Dkllo9940pd9333jh%26oauth_signature_method%3DHMAC-SHA1%26" +
                "oauth_timestamp%3D1191242096%26oauth_token%3Dnnch734d00sl2jdk%26" +
                "oauth_version%3D1.0%26size%3Doriginal",
            baseString,
        )

        val header = signer.buildAuthorizationHeader(
            method = "GET",
            url = "http://photos.example.net/photos?file=vacation.jpg&size=original",
            consumerKey = "dpf43f3p2l4k3l03",
            consumerSecret = "kd94hf93k423kf44",
            token = "nnch734d00sl2jdk",
            tokenSecret = "pfkkdhi9sl3r4s00",
        )

        assertTrue(header.startsWith("OAuth "))
        assertTrue(header.contains("""oauth_signature="tR3%2BTy81lMeYAr%2FFid0kMTYa%2FWM%3D""""))
        assertTrue(header.contains("""oauth_token="nnch734d00sl2jdk""""))
        assertTrue(header.contains("""oauth_signature_method="HMAC-SHA1""""))
    }

    @Test
    fun sha1AndHmacSha1MatchStandardVectors() {
        assertEquals(
            "da39a3ee5e6b4b0d3255bfef95601890afd80709",
            OAuth1Signer.sha1Hex(""),
        )
        assertEquals(
            "a9993e364706816aba3e25717850c26c9cd0d89d",
            OAuth1Signer.sha1Hex("abc"),
        )

        // RFC 2202 Test Case 2: key = "Jefe", data = "what do ya want for nothing?"
        val hmac = OAuth1Signer.hmacSha1(
            key = "Jefe".encodeToByteArray(),
            data = "what do ya want for nothing?".encodeToByteArray(),
        )
        val hex = hmac.joinToString("") { b ->
            ((b.toInt() and 0xFF).toString(16)).padStart(2, '0')
        }
        assertEquals("effcdf6ae5eb2fa2d27416d5f184df9c259a7c79", hex)
    }

    @Test
    fun percentEncodingFollowsRfc3986Strictly() {
        assertEquals("abcXYZ019-._~", OAuth1Signer.percentEncode("abcXYZ019-._~"))
        assertEquals("hello%20world%2Bplus%21", OAuth1Signer.percentEncode("hello world+plus!"))
        assertEquals("studies%7Cgrades%7Coffline_access", OAuth1Signer.percentEncode("studies|grades|offline_access"))
        assertEquals("%C5%81%C3%B3d%C5%BA", OAuth1Signer.percentEncode("Łódź"))
    }

    @Test
    fun headerNormalizesDefaultPortsAndDoesNotLeakSecrets() {
        val signer = OAuth1Signer(
            timestampProvider = { 1700000000L },
            nonceProvider = { "fixednonce123" },
        )
        val headerDefaultPort = signer.buildAuthorizationHeader(
            method = "POST",
            url = "https://usosapi.polsl.pl:443/services/oauth/request_token",
            consumerKey = "my_key",
            consumerSecret = "super_secret_consumer_value",
            callback = "polslhub://oauth",
            formParams = mapOf("scopes" to "studies|grades|offline_access"),
        )
        val headerWithoutPort = signer.buildAuthorizationHeader(
            method = "POST",
            url = "https://usosapi.polsl.pl/services/oauth/request_token",
            consumerKey = "my_key",
            consumerSecret = "super_secret_consumer_value",
            callback = "polslhub://oauth",
            formParams = mapOf("scopes" to "studies|grades|offline_access"),
        )

        assertEquals(headerWithoutPort, headerDefaultPort)
        assertFalse(headerDefaultPort.contains("super_secret_consumer_value"))
        assertTrue(headerDefaultPort.contains("""oauth_callback="polslhub%3A%2F%2Foauth""""))
    }

    @Test
    fun defaultNonceIsUniqueHexString() {
        val signer = OAuth1Signer(timestampProvider = { 1700000000L })
        val h1 = signer.buildAuthorizationHeader("GET", "https://usosapi.polsl.pl/x", "k", "s")
        val h2 = signer.buildAuthorizationHeader("GET", "https://usosapi.polsl.pl/x", "k", "s")
        val rx = Regex("""oauth_nonce="([0-9a-f]{32})"""")
        val n1 = rx.find(h1)?.groupValues?.get(1)
        val n2 = rx.find(h2)?.groupValues?.get(1)
        assertTrue(n1 != null && n2 != null && n1 != n2)
    }
}
