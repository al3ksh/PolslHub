package pl.polslhub.platform

/** Returns [size] cryptographically strong random bytes from the platform CSPRNG. */
internal expect fun secureRandomBytes(size: Int): ByteArray

/** Returns the 32-byte FIPS 180-4 SHA-256 digest of [input]. */
internal expect fun sha256(input: ByteArray): ByteArray
