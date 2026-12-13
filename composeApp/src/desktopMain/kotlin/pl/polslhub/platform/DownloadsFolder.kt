package pl.polslhub.platform

import java.io.File

/** Pure helpers for locating the user's Downloads folder and naming saved files. Environment is injected for tests. */
internal object DownloadsFolder {
    /** Windows Known Folder GUID of "Downloads" (value name under User Shell Folders). */
    const val WINDOWS_KNOWN_FOLDER_ID = "{374DE290-123F-4565-9164-39C4925E467B}"

    /** Expands %VAR% references (case-insensitive names, as on Windows). Unknown variables stay untouched. */
    fun expandEnv(value: String, env: Map<String, String>): String {
        val lower = env.mapKeys { it.key.lowercase() }
        return Regex("%([^%]+)%").replace(value) { m -> lower[m.groupValues[1].lowercase()] ?: m.value }
    }

    /** Pulls the REG_SZ / REG_EXPAND_SZ data out of `reg query ... /v <name>` output. */
    fun parseRegQueryValue(output: String): String? =
        output.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.contains("REG_EXPAND_SZ") || it.contains("REG_SZ") }
            ?.let { line ->
                val idx = line.indexOf("REG_EXPAND_SZ").takeIf { it >= 0 }?.plus("REG_EXPAND_SZ".length)
                    ?: (line.indexOf("REG_SZ") + "REG_SZ".length)
                line.substring(idx).trim().takeIf { it.isNotEmpty() }
            }

    /**
     * Candidate Downloads directories, best first: the Known Folder from the registry (it may be
     * redirected to another drive), then %USERPROFILE%\Downloads, then `user.home`/Downloads.
     * Returns the first candidate that [isDirectory], or the first candidate otherwise.
     */
    fun resolve(
        registryValue: String?,
        env: Map<String, String>,
        userHome: String,
        isDirectory: (String) -> Boolean = { File(it).isDirectory },
    ): String {
        val candidates = buildList {
            registryValue?.takeIf { it.isNotBlank() }
                ?.let { expandEnv(it, env) }
                ?.takeIf { !it.contains('%') }
                ?.let { add(it) }
            val profile = env.entries.firstOrNull { it.key.equals("USERPROFILE", ignoreCase = true) }?.value
            profile?.takeIf { it.isNotBlank() }?.let { add(File(it, "Downloads").path) }
            add(File(userHome, "Downloads").path)
        }
        return candidates.firstOrNull(isDirectory) ?: candidates.first()
    }

    /** Keeps Unicode letters (ć, ł...) but removes path separators, Windows-reserved characters and control chars. */
    fun safeFileName(raw: String, fallback: String = "plik"): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[<>:\"|?*\\u0000-\\u001F]"), "_")
            .trim()
            .trimEnd('.', ' ')
        val cleaned = if (base.all { it == '.' || it == '_' }) "" else base
        return cleaned.ifEmpty { fallback }
    }
}
