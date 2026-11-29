package pl.polslhub.platform

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import pl.polslhub.update.InstallOutcome
import pl.polslhub.update.UpdateInstaller
import pl.polslhub.update.UpdateSink
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

internal class AndroidFileUpdateSink(private val file: File) : UpdateSink {
    private val digest = MessageDigest.getInstance("SHA-256")
    private val out = FileOutputStream(file)
    private var closed = false

    override val path: String get() = file.absolutePath

    override fun write(buffer: ByteArray, offset: Int, length: Int) {
        out.write(buffer, offset, length)
        digest.update(buffer, offset, length)
    }

    override fun close() {
        if (closed) return
        closed = true
        out.flush()
        out.close()
    }

    override fun sha256Hex(): String =
        (digest.clone() as MessageDigest).digest().joinToString("") { "%02x".format(it) }

    override fun delete() {
        runCatching { file.delete() }
    }
}

/** Downloads the .apk into cacheDir/updates and installs it through a PackageInstaller session. */
internal class AndroidUpdateInstaller(context: Context) : UpdateInstaller {
    private val appContext = context.applicationContext

    override val installExtension: String? = ".apk"

    override fun createSink(fileName: String): UpdateSink {
        val dir = File(appContext.cacheDir, UPDATES_DIR).apply { mkdirs() }
        dir.listFiles()?.forEach { runCatching { it.delete() } }
        val safe = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return AndroidFileUpdateSink(File(dir, safe))
    }

    override fun install(path: String): InstallOutcome {
        val packageManager = appContext.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { appContext.startActivity(intent) }
            return InstallOutcome.NeedsPermission(
                "Zezwól PolslHub na instalowanie aplikacji w ustawieniach, a następnie spróbuj ponownie.",
            )
        }
        val file = File(path)
        if (!file.exists()) return InstallOutcome.Failed("Brak pobranego pliku aktualizacji.")
        return try {
            val installer = packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            params.setSize(file.length())
            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                file.inputStream().use { input ->
                    session.openWrite("polslhub-update", 0, file.length()).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }
                val callback = Intent(appContext, UpdateInstallReceiver::class.java)
                    .setAction(UpdateInstallReceiver.ACTION)
                    .setPackage(appContext.packageName)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
                val pending = PendingIntent.getBroadcast(appContext, sessionId, callback, flags)
                session.commit(pending.intentSender)
            }
            InstallOutcome.Started
        } catch (t: Throwable) {
            InstallOutcome.Failed("Nie udało się rozpocząć instalacji: ${t.message ?: "nieznany błąd"}")
        }
    }

    companion object {
        const val UPDATES_DIR = "updates"
    }
}

/** Receives PackageInstaller session results; shows the system confirmation when required. */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                confirm?.let {
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(it) }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Toast.makeText(
                    context,
                    "Instalacja aktualizacji nie powiodła się" + (message?.let { ": $it" } ?: ""),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    companion object {
        const val ACTION = "pl.polslhub.UPDATE_INSTALL_RESULT"
    }
}
