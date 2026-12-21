package pl.polslhub.platform

/** Returns [size] cryptographically strong random bytes from the platform CSPRNG. */
internal expect fun secureRandomBytes(size: Int): ByteArray
