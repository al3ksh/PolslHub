package pl.polslhub.platform

import io.ktor.client.HttpClient

/**
 * Creates the platform-configured [HttpClient] with standard timeouts and full TLS validation
 * augmented with Politechnika Śląska's official HARICA/GEANT academic CA certificates.
 */
expect fun createPolslHttpClient(): HttpClient
