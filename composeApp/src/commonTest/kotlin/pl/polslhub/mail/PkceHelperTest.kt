package pl.polslhub.mail

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PkceHelperTest {

    @Test
    fun computesRfc7636AppendixBTestVector() {
        // RFC 7636 Appendix B exact S256 test vector
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val expectedChallenge = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
        assertEquals(expectedChallenge, PkceHelper.computeChallenge(verifier))
    }

    @Test
    fun sha256MatchesNistVector() {
        val digest = PkceHelper.sha256("abc".encodeToByteArray())
        val hex = digest.joinToString("") { b ->
            val v = b.toInt() and 0xFF
            v.toString(16).padStart(2, '0')
        }
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hex)
    }

    @Test
    fun generatesValidUrlSafeVerifierAndStateWithoutPadding() {
        val verifier1 = PkceHelper.generateVerifier()
        val verifier2 = PkceHelper.generateVerifier()
        assertTrue(verifier1.length in 43..128)
        assertFalse('=' in verifier1)
        assertTrue(verifier1.all { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '-' || it == '_' })
        assertNotEquals(verifier1, verifier2)

        val state = PkceHelper.generateState()
        assertTrue(state.length >= 22)
        assertFalse('=' in state)
        assertTrue(state.all { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '-' || it == '_' })
    }
}
