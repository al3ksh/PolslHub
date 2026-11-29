package pl.polslhub.platform

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout

actual fun createPolslHttpClient(): HttpClient = HttpClient(OkHttp) {
    engine {
        preconfigured = PolslAcademicTrust.createOkHttpClient()
    }
    install(HttpTimeout) {
        requestTimeoutMillis = 25_000L
        connectTimeoutMillis = 10_000L
        socketTimeoutMillis = 25_000L
    }
}
