package de.healthbuddy.app

import android.content.Context
import android.net.Uri
import de.healthbuddy.app.analysis.Hydration
import de.healthbuddy.app.food.AmountEdit
import de.healthbuddy.app.photos.ProgressPhotos
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Sichert alles Eingetragene in eine Zip-Datei und liest sie wieder ein: Einstellungen, Plan, Körpermaße,
 * Rezepte usw. ("prefs"), Essen, Sport und Gewicht aus Health Connect ("health") und die Fortschrittsfotos.
 * Ältere Sicherungen (nur JSON, ohne "health" und Fotos) bleiben lesbar.
 * Die KI-Schlüssel werden bewusst nicht exportiert.
 */
object DataBackup {
    /** Neue SharedPreferences-Dateien hier eintragen, sonst fehlen sie beim Umzug (BackupTest prüft das). */
    internal val FILES = listOf("healthbuddy", "healthbuddy_costs", "healthbuddy_body")
    /** Bewusst nicht gesichert: der Stand der Update-Suche und ein noch nicht ausgewerteter Lauf auf diesem Handy. */
    internal val NOT_SAVED = setOf("healthbuddy_update", "run_left")
    private val SECRET_KEYS = setOf("gemini_key", "groq_key")
    /** Gilt nur für das Handy, auf dem es entstand (Foto-Nummern, erteilte Rechte, halb fertige Eingaben). */
    private val DEVICE_KEYS = setOf("last_photo_check", "last_photo_id", "watch_photos", "asked_workout_perms", "dishes_scanned", "basket", "bed_reminder", "stretch_reminder")

    private const val JSON_ENTRY = "sicherung.json"
    private const val PHOTO_DIR = "fotos/"
    private val PHOTO_NAME = Regex("\\d{4}-\\d{2}-\\d{2}_\\d+\\.jpg")

    class Content(val prefs: JSONObject, /** null: ältere Datei oder ohne Zugriff auf Health Connect gesichert. */ val health: HealthData?, val hadKeys: Boolean)

    // ---- Schreiben ----

    /** Schreibt die Sicherung und gibt die Zahl der Fotos zurück. */
    fun write(context: Context, uri: Uri, health: HealthData?): Int {
        val prefs = FILES.associateWith { context.getSharedPreferences(it, Context.MODE_PRIVATE).all }
        val photos = ProgressPhotos(context).all().map { it.file }
        context.contentResolver.openOutputStream(uri, "wt")!!.use { writeZip(it, toJson(prefs, health), photos) }
        return photos.size
    }

    internal fun toJson(prefs: Map<String, Map<String, *>>, health: HealthData?): String {
        val files = JSONObject()
        prefs.forEach { (name, values) ->
            val obj = JSONObject()
            values.forEach { (k, v) ->
                if (k in SECRET_KEYS || k in DEVICE_KEYS) return@forEach
                val typed = JSONObject()
                when (v) {
                    is Boolean -> typed.put("t", "b").put("v", v)
                    is Int -> typed.put("t", "i").put("v", v)
                    is Long -> typed.put("t", "l").put("v", v)
                    is Float -> typed.put("t", "f").put("v", v.toDouble())
                    is String -> typed.put("t", "s").put("v", v)
                    is Set<*> -> typed.put("t", "set").put("v", JSONArray(v.map { it.toString() }))
                    else -> return@forEach
                }
                obj.put(k, typed)
            }
            files.put(name, obj)
        }
        val keys = prefs.values.any { m -> SECRET_KEYS.any { !(m[it] as? String).isNullOrBlank() } }
        return JSONObject().put("app", "HealthBuddy").put("version", 2).put("hadKeys", keys)
            .put("prefs", files)
            .apply { health?.let { put("health", HealthBackup.toJson(it)) } }.toString()
    }

    internal fun writeZip(out: OutputStream, json: String, photos: List<File>) {
        val zip = ZipOutputStream(out.buffered())
        zip.putNextEntry(ZipEntry(JSON_ENTRY))
        zip.write(json.toByteArray())
        zip.closeEntry()
        photos.forEach { f ->
            zip.putNextEntry(ZipEntry(PHOTO_DIR + f.name))
            f.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
        zip.finish()
        zip.flush()
    }

    // ---- Einlesen ----

    /** Übernimmt Einstellungen und Fotos; Health Connect schreibt danach das ViewModel. Gibt auch die Zahl neuer Fotos zurück. */
    fun read(context: Context, uri: Uri): Pair<Content, Int> =
        context.contentResolver.openInputStream(uri)!!.use { input ->
            readFile(input, ProgressPhotos(context).dir) { applyPrefs(context, it.prefs) }
        }

    /** [onContent] läuft vor dem ersten Foto, damit eine fremde Datei nichts verändert. */
    internal fun readFile(input: InputStream, photoDir: File, onContent: (Content) -> Unit): Pair<Content, Int> {
        val buf = BufferedInputStream(input)
        buf.mark(4)
        val isZip = buf.read() == 'P'.code && buf.read() == 'K'.code
        buf.reset()
        if (!isZip) return parse(buf.readBytes().decodeToString()).also(onContent) to 0

        val zip = ZipInputStream(buf)
        require(zip.nextEntry?.name == JSON_ENTRY) { NOT_OURS }
        val content = parse(zip.readBytes().decodeToString()).also(onContent)
        var photos = 0
        while (true) {
            val name = (zip.nextEntry ?: break).name.removePrefix(PHOTO_DIR)
            val target = File(photoDir, name)
            if (!PHOTO_NAME.matches(name) || target.exists()) continue
            // erst fertig schreiben, dann umbenennen: bricht es ab, bleibt kein halbes Foto liegen
            val tmp = File(photoDir, "$name.tmp")
            try {
                tmp.outputStream().use { zip.copyTo(it) }
                if (tmp.renameTo(target)) photos++
            } finally {
                tmp.delete()
            }
        }
        return content to photos
    }

    private const val NOT_OURS = "Das ist keine HealthBuddy-Sicherung."

    internal fun parse(json: String): Content {
        val root = runCatching { JSONObject(json) }.getOrNull()
        require(root != null && root.optString("app") == "HealthBuddy") { NOT_OURS }
        return Content(root.getJSONObject("prefs"), root.optJSONObject("health")?.let(HealthBackup::fromJson), root.optBoolean("hadKeys"))
    }

    private fun applyPrefs(context: Context, files: JSONObject) {
        // erst alles lesen, dann speichern: eine beschädigte Datei ändert so nichts
        val merged = FILES.associateWith { name ->
            files.optJSONObject(name)?.let { mergePrefs(context.getSharedPreferences(name, Context.MODE_PRIVATE).all, it) }.orEmpty()
        }
        merged.forEach { (name, values) ->
            val ed = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit()
            values.forEach { (k, v) ->
                when (v) {
                    is Boolean -> ed.putBoolean(k, v)
                    is Int -> ed.putInt(k, v)
                    is Long -> ed.putLong(k, v)
                    is Float -> ed.putFloat(k, v)
                    is String -> ed.putString(k, v)
                    is Set<*> -> ed.putStringSet(k, v.map { it.toString() }.toSet())
                }
            }
            // ältere Sicherungen brachten die Foto-Nummer des alten Handys mit; damit würden neue Fotos hier übersehen
            if (name == "healthbuddy") ed.remove("last_photo_id").remove("asked_workout_perms").putLong("last_photo_check", System.currentTimeMillis())
            check(ed.commit()) { "Der Speicher ist voll oder nicht beschreibbar." }
        }
    }

    /** Einstellungen kommen aus der Datei, Listen werden zusammengeführt. */
    internal fun mergePrefs(here: Map<String, *>, file: JSONObject): Map<String, Any> {
        val out = mutableMapOf<String, Any>()
        file.keys().forEach { k ->
            if (k in SECRET_KEYS || k in DEVICE_KEYS) return@forEach
            val typed = file.getJSONObject(k)
            out[k] = when (typed.getString("t")) {
                "b" -> typed.getBoolean("v")
                "i" -> typed.getInt("v")
                "l" -> typed.getLong("v")
                "f" -> typed.getDouble("v").toFloat()
                "s" -> mergeText(k, here[k] as? String, typed.getString("v"))
                "set" -> typed.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
                else -> return@forEach
            }
        }
        return out
    }

    /** Steht etwas auf beiden Seiten, gewinnt dieses Handy: hier Eingetragenes geht nie verloren. */
    private fun mergeText(key: String, here: String?, file: String): String {
        if (here.isNullOrBlank()) return file
        fun name(o: JSONObject, k: String) = o.optString(k).trim().lowercase()
        return when (key) {
            "measurements" -> union(here, file) { listOf("id" + it.optLong("id"), it.optString("d") + values(it.optJSONObject("v"))) }
            "dishes" -> union(here, file) { listOf(AmountEdit.split(it.optString("name")).base.lowercase()) }
            "favorites" -> union(here, file) { listOf(name(it, "name")) }
            "recipes" -> union(here, file) { listOf("id" + it.optLong("id")) }
            "own_foods" -> union(here, file) { listOf("id" + it.optLong("id"), name(it, "name")) }
            "learned_foods" -> union(here, file) { listOf(it.optString("k")) }
            "to_review" -> union(here, file) { listOf(it.optString("n") + it.optLong("t")) }
            "entries" -> union(here, file, sortBy = "t") { listOf("${it.optLong("t")} ${it.optString("m")} ${it.optString("k")}") }
            "coach_chat" -> if (array(here).length() > 0) here else file
            "custom_pieces" -> (pieces(file) + pieces(here)).entries.joinToString(";") { "${it.key}=${it.value}" }
            "water_log" -> {
                val a = Hydration.parse(here)
                val b = Hydration.parse(file)
                Hydration.format((a.keys + b.keys).associateWith { maxOf(a[it] ?: 0, b[it] ?: 0) }, LocalDate.now())
            }
            "mind_log" -> de.healthbuddy.app.mind.MindLog.merge(de.healthbuddy.app.mind.MindLog.fromJson(here), de.healthbuddy.app.mind.MindLog.fromJson(file)).toJson()
            "training_notes" -> de.healthbuddy.app.analysis.TrainingNotes.fromJson(here).let { h -> de.healthbuddy.app.analysis.TrainingNotes.merge(h, de.healthbuddy.app.analysis.TrainingNotes.fromJson(file)).toJson() }
            "start_stars" -> (here.split(',') + file.split(',')).filter { it.isNotEmpty() }.distinct().joinToString(",")
            "stretch" -> de.healthbuddy.app.stretch.StretchState.run { merge(fromJson(here), fromJson(file)) }.toJson()
            "gym" -> de.healthbuddy.app.gym.GymState.run { merge(fromJson(here), fromJson(file)) }.toJson()
            "trainer" -> de.healthbuddy.app.trainer.TrainerState.run { merge(fromJson(here), fromJson(file)) }.toJson()
            "measurements_backup" -> here
            else -> file
        }
    }

    private fun values(v: JSONObject?) = v?.keys()?.asSequence()?.sorted()?.joinToString { "$it=${v.optDouble(it)}" }

    private fun pieces(s: String) = s.split(';').filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=') }

    private fun array(s: String) = runCatching { JSONArray(s) }.getOrElse { JSONArray() }

    private fun objects(s: String) = array(s).let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }

    /** Alles von hier plus das aus der Datei, das hier unter keinem seiner Schlüssel vorkommt. */
    private fun union(here: String, file: String, sortBy: String? = null, keys: (JSONObject) -> List<String>): String {
        val mine = objects(here)
        val known = mine.flatMap(keys).toSet()
        val all = mine + objects(file).filter { o -> keys(o).none { it in known } }
        return JSONArray(if (sortBy == null) all else all.sortedBy { it.optLong(sortBy) }).toString()
    }
}
