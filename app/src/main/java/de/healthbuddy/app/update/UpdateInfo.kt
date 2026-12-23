package de.healthbuddy.app.update

import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/** Eine Version, die auf GitHub bereitliegt (Inhalt von version.json, siehe .github/workflows/android.yml). */
data class UpdateInfo(
    val code: Long,
    val name: String,
    val url: String,
    /** Prüfsumme der Zip-Datei. */
    val sha256: String,
    /** Größe des Downloads in Bytes. */
    val size: Long,
    /** Bauzeit in Millisekunden. */
    val builtAt: Long,
    /** Kurz für den Streifen auf der Startseite. */
    val title: String,
    val notes: List<String>,
) {
    companion object {
        /** Alles, was von GitHub kommt, muss von dieser Adresse stammen. */
        const val BASE = "https://github.com/BioCompNet/HealthBuddy/releases/download/app/"

        /** Liest version.json; null, wenn etwas fehlt oder die Datei von woanders käme. */
        fun parse(json: String): UpdateInfo? = runCatching {
            val o = JSONObject(json)
            val notes = o.optJSONArray("notes")
            UpdateInfo(
                code = o.getLong("code"),
                name = o.getString("name"),
                url = o.getString("url"),
                sha256 = o.getString("sha256").lowercase(),
                size = o.getLong("size"),
                builtAt = o.getLong("builtAt"),
                title = o.optString("title"),
                notes = (0 until (notes?.length() ?: 0)).map { notes!!.getString(it) }.filter { it.isNotBlank() },
            ).takeIf { it.code > 0 && it.size > 0 && it.url.startsWith(BASE) && it.sha256.length == 64 }
        }.getOrNull()

        fun sha256(file: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { s ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = s.read(buf)
                    if (n < 0) break
                    md.update(buf, 0, n)
                }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
    }
}

/** Wo das Update gerade steht. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    /** Android erlaubt der App noch nicht, etwas zu installieren. */
    data class NeedsPermission(val info: UpdateInfo) : UpdateState
    data class Loading(val info: UpdateInfo, val done: Long) : UpdateState
    data class Installing(val info: UpdateInfo) : UpdateState
    /** [info] ist gesetzt, wenn ein neuer Versuch möglich ist. */
    data class Failed(val message: String, val info: UpdateInfo?) : UpdateState
}
