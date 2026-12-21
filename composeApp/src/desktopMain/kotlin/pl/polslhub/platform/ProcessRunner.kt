package pl.polslhub.platform

import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

internal data class ProcessResult(
    val exitCode: Int,
    val output: String,
    val timedOut: Boolean,
)

/**
 * Runs [command] with merged stdout/stderr drained on a daemon thread so [timeoutSeconds]
 * always applies even if the child stalls or fills the pipe buffer.
 */
internal fun runProcessWithTimeout(
    command: List<String>,
    timeoutSeconds: Long,
    stdinBytes: ByteArray? = null,
): ProcessResult {
    val process = ProcessBuilder(command)
        .redirectErrorStream(true)
        .start()
    val outputRef = AtomicReference("")
    val reader = Thread {
        val text = runCatching {
            process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrDefault("")
        outputRef.set(text)
    }.apply {
        isDaemon = true
        name = "polslhub-proc-reader"
        start()
    }
    if (stdinBytes != null) {
        runCatching {
            process.outputStream.use { out ->
                out.write(stdinBytes)
                out.flush()
            }
        }
    }
    val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
    if (!finished) {
        process.destroyForcibly()
        runCatching { process.inputStream.close() }
        reader.join(250L)
        return ProcessResult(exitCode = -1, output = outputRef.get(), timedOut = true)
    }
    reader.join(1_000L)
    return ProcessResult(exitCode = process.exitValue(), output = outputRef.get(), timedOut = false)
}
