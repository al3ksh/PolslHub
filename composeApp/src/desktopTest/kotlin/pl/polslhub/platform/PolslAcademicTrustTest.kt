package pl.polslhub.platform

import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PolslAcademicTrustTest {

    @Test
    fun loadsOfficialHaricaAndGeantCertificatesAndBuildsPolslHttpClient() {
        val certs = PolslAcademicTrust.loadCertificates()
        assertEquals(2, certs.size)

        val harica = certs.first { it.subjectX500Principal.name.contains("HARICA TLS RSA Root CA 2021") }
        val geant = certs.first { it.subjectX500Principal.name.contains("GEANT TLS RSA 1") }

        // Cryptographic signature check: GEANT intermediate is issued by HARICA root
        geant.verify(harica.publicKey)

        val trustManager = PolslAcademicTrust.createCompositeTrustManager()
        val issuerDns = trustManager.acceptedIssuers.map { it.subjectX500Principal.name }
        assertTrue(issuerDns.any { it.contains("HARICA TLS RSA Root CA 2021") })

        // Validates chain anchored at HARICA root
        trustManager.checkServerTrusted(arrayOf(geant, harica), "RSA")

        // Rejects an arbitrary untrusted self-signed certificate (TLS verification remains strictly enabled)
        val untrustedCert = CertificateFactory.getInstance("X.509")
            .generateCertificate(UNTRUSTED_SELF_SIGNED_TEST_PEM.byteInputStream()) as X509Certificate
        assertFailsWith<CertificateException> {
            trustManager.checkServerTrusted(arrayOf(untrustedCert), "RSA")
        }

        // SSLContext & createPolslHttpClient() build cleanly
        val sslContext = PolslAcademicTrust.createSslContext(trustManager)
        assertEquals("TLS", sslContext.protocol)

        val client = createPolslHttpClient()
        client.close()
    }

    private companion object {
        // Public self-signed test certificate for CN=untrusted.example.invalid (not trusted by any CA).
        val UNTRUSTED_SELF_SIGNED_TEST_PEM = """-----BEGIN CERTIFICATE-----
MIIC7DCCAdSgAwIBAgIJAKezZSFQhj3hMA0GCSqGSIb3DQEBDAUAMCQxIjAgBgNV
BAMTGXVudHJ1c3RlZC5leGFtcGxlLmludmFsaWQwHhcNMjYxMTI4MjA1MDIzWhcN
MjcxMTI4MjA1MDIzWjAkMSIwIAYDVQQDExl1bnRydXN0ZWQuZXhhbXBsZS5pbnZh
bGlkMIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAp4CiDUo1Agt/GgIz
btEY18K9C86nefax1zh361hIKy5F989KQZ4lSPg188/eIvHFXQZV84w9S9xD4FXt
c5scD/I779/3X20tJVi4tocov8dwHyPGzKW3bjkFYkHWc+M6rEH1dfxRfngqzs0Z
JxIxU6zuNdlcaoXGR2ESxBl0lRMZuVPFnpUVQfse9a0v7wKZgu6SgWM1NR3tugpw
wl916PcrhFRvWvZAzAzag68H9HgXan43+VxBakA9pLEmcwBv8hcZcTOewUmc3Vac
dVdcHIGcM/8bOXfRWKo2zcIcSocenK8ZpjDN2+h84jrYWP2ReSt0Gwmb8AbgqBZa
Y4MI1QIDAQABoyEwHzAdBgNVHQ4EFgQU3C9Qjpr/hdYdXqQ/dbuLZQjKfhAwDQYJ
KoZIhvcNAQEMBQADggEBAAtKUVO/WmM79i1LQAxX4cRYLYBmIvw8vbhbUzUJyj+w
Fcoyy2WflLLiabyI+jE4H/pGCloDsUEaggudYEG9VzWSRySmUPXMSJpaM3VvG7qH
jEyUz3taEHAL23mwCcRFkXq5bJyzbsQjtoWNNiehlmDNTX2U50QyfPTPfo9xHfLw
tNHGi4zKb9gvjQBdNYIR7NBh9ShmrHqw5spJB4Ztgi0jeJhhZyTUjF9TX7+bV9X4
+uP6ScQ79VZONXEJgDHyv5zvNSetkutRV6m2bSE3PwxTsB6zk6mLIH8BinH1HOrU
49Tvs7ZS+45rzeTFIDGBYbpY9zjGb5tX1YmVnl0E5gQ=
-----END CERTIFICATE-----"""
    }
}
