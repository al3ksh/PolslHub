package pl.polslhub.platform

import okhttp3.OkHttpClient
import java.net.Socket
import java.security.KeyStore
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509ExtendedTrustManager
import javax.net.ssl.X509TrustManager

/**
 * Builds a composite [X509TrustManager] combining the Android platform trust store with ONLY
 * Politechnika Śląska's official HARICA/GEANT public CA certificates.
 *
 * Full cryptographic chain validation and hostname verification remain enabled at all times.
 */
internal object PolslAcademicTrust {

    fun loadCertificates(): List<X509Certificate> {
        val cf = CertificateFactory.getInstance("X.509")
        return PolslAcademicCerts.allPems.map { (_, pem) ->
            pem.byteInputStream().use { stream ->
                cf.generateCertificate(stream) as X509Certificate
            }
        }
    }

    fun createCompositeTrustManager(): X509ExtendedTrustManager {
        val defaultTmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply {
            init(null as KeyStore?)
        }
        val defaultTm = defaultTmf.trustManagers.filterIsInstance<X509TrustManager>().first()

        val customKeyStore = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null, null)
            val cf = CertificateFactory.getInstance("X.509")
            PolslAcademicCerts.allPems.forEach { (alias, pem) ->
                val cert = pem.byteInputStream().use { cf.generateCertificate(it) }
                setCertificateEntry(alias, cert)
            }
        }
        val customTmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply {
            init(customKeyStore)
        }
        val customTm = customTmf.trustManagers.filterIsInstance<X509TrustManager>().first()

        return CompositeX509TrustManager(defaultTm, customTm)
    }

    fun createSslContext(trustManager: X509TrustManager = createCompositeTrustManager()): SSLContext {
        return SSLContext.getInstance("TLS").apply {
            init(null, arrayOf(trustManager), null)
        }
    }

    fun createOkHttpClient(): OkHttpClient {
        val trustManager = createCompositeTrustManager()
        val sslContext = createSslContext(trustManager)
        return OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            .build()
    }

    private class CompositeX509TrustManager(
        private val defaultTm: X509TrustManager,
        private val customTm: X509TrustManager,
    ) : X509ExtendedTrustManager() {

        override fun getAcceptedIssuers(): Array<X509Certificate> =
            (defaultTm.acceptedIssuers.toList() + customTm.acceptedIssuers.toList())
                .distinct()
                .toTypedArray()

        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            defaultTm.checkClientTrusted(chain, authType)
        }

        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?, socket: Socket?) {
            if (defaultTm is X509ExtendedTrustManager) {
                defaultTm.checkClientTrusted(chain, authType, socket)
            } else {
                defaultTm.checkClientTrusted(chain, authType)
            }
        }

        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?, engine: SSLEngine?) {
            if (defaultTm is X509ExtendedTrustManager) {
                defaultTm.checkClientTrusted(chain, authType, engine)
            } else {
                defaultTm.checkClientTrusted(chain, authType)
            }
        }

        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            tryWithFallback(
                primary = { defaultTm.checkServerTrusted(chain, authType) },
                fallback = { customTm.checkServerTrusted(chain, authType) },
            )
        }

        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?, socket: Socket?) {
            tryWithFallback(
                primary = {
                    if (defaultTm is X509ExtendedTrustManager) {
                        defaultTm.checkServerTrusted(chain, authType, socket)
                    } else {
                        defaultTm.checkServerTrusted(chain, authType)
                    }
                },
                fallback = {
                    if (customTm is X509ExtendedTrustManager) {
                        customTm.checkServerTrusted(chain, authType, socket)
                    } else {
                        customTm.checkServerTrusted(chain, authType)
                    }
                },
            )
        }

        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?, engine: SSLEngine?) {
            tryWithFallback(
                primary = {
                    if (defaultTm is X509ExtendedTrustManager) {
                        defaultTm.checkServerTrusted(chain, authType, engine)
                    } else {
                        defaultTm.checkServerTrusted(chain, authType)
                    }
                },
                fallback = {
                    if (customTm is X509ExtendedTrustManager) {
                        customTm.checkServerTrusted(chain, authType, engine)
                    } else {
                        customTm.checkServerTrusted(chain, authType)
                    }
                },
            )
        }

        private inline fun tryWithFallback(primary: () -> Unit, fallback: () -> Unit) {
            try {
                primary()
            } catch (primaryEx: CertificateException) {
                try {
                    fallback()
                } catch (fallbackEx: CertificateException) {
                    fallbackEx.addSuppressed(primaryEx)
                    throw fallbackEx
                }
            }
        }
    }
}
