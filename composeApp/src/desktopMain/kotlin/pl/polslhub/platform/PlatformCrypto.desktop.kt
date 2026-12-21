package pl.polslhub.platform

import java.security.MessageDigest
import java.security.SecureRandom

private val csprng = SecureRandom()

internal actual fun secureRandomBytes(size: Int): ByteArray =
    ByteArray(size).also { csprng.nextBytes(it) }

internal actual fun sha256(input: ByteArray): ByteArray =
    MessageDigest.getInstance("SHA-256").digest(input)
