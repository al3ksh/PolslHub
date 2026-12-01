package pl.polslhub.platform

import java.io.File
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import kotlin.concurrent.thread

/**
 * Keeps one running copy of the desktop app. The first instance holds a file lock and listens on a
 * loopback port; a second launch finds the lock taken, asks the first one to show its window and exits.
 */
internal object SingleInstance {
    private const val SHOW_COMMAND = "show"

    @Volatile
    private var lock: FileLock? = null
    private var channel: FileChannel? = null
    private var server: ServerSocket? = null

    /** Called (on a background thread) when another launch asked this instance to show itself. */
    @Volatile
    var onShowRequested: (() -> Unit)? = null

    private fun dataDir(): File {
        val appData = System.getenv("APPDATA")
        val dir = if (!appData.isNullOrBlank()) File(appData, "PolslHub")
        else File(System.getProperty("user.home", "."), ".polslhub")
        return dir.apply { mkdirs() }
    }

    /**
     * Returns true when this process is the only instance (and should run the app).
     * Returns false after signalling the already running instance; the caller should exit.
     * Any unexpected error lets the app start rather than blocking the user.
     */
    fun acquire(): Boolean {
        return try {
            val dir = dataDir()
            val portFile = File(dir, "instance.port")
            val ch = RandomAccessFile(File(dir, "instance.lock"), "rw").channel
            val acquired = ch.tryLock()
            if (acquired == null) {
                ch.close()
                signalRunningInstance(portFile)
                return false
            }
            channel = ch
            lock = acquired
            val srv = ServerSocket(0, 8, InetAddress.getLoopbackAddress())
            server = srv
            portFile.writeText(srv.localPort.toString())
            thread(isDaemon = true, name = "polslhub-single-instance") {
                while (!srv.isClosed) {
                    val client = runCatching { srv.accept() }.getOrNull() ?: break
                    runCatching {
                        client.use { socket ->
                            socket.soTimeout = 2_000
                            val line = socket.getInputStream().bufferedReader().readLine()
                            if (line == SHOW_COMMAND) onShowRequested?.invoke()
                        }
                    }
                }
            }
            true
        } catch (_: Throwable) {
            true
        }
    }

    private fun signalRunningInstance(portFile: File) {
        runCatching {
            val port = portFile.readText().trim().toInt()
            Socket(InetAddress.getLoopbackAddress(), port).use { socket ->
                socket.soTimeout = 2_000
                socket.getOutputStream().apply {
                    write("$SHOW_COMMAND\n".toByteArray())
                    flush()
                }
            }
        }
    }

    /** Frees the lock before exit (e.g. so a relaunched copy after an update can start right away). */
    fun release() {
        runCatching { server?.close() }
        runCatching { lock?.release() }
        runCatching { channel?.close() }
        server = null
        lock = null
        channel = null
    }
}
