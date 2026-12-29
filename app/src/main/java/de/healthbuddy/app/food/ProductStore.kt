package de.healthbuddy.app.food

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Was auf GitHub als Produktdatei bereitliegt (produkte.json, geschrieben von scripts/build_products.py). */
data class ProductsInfo(val date: String, val count: Int, val size: Long, val sha256: String) {
    companion object {
        /** Ordner „produkte“ im Repo: getrennt von der App, damit deren Updates klein bleiben. */
        const val BASE = "https://raw.githubusercontent.com/BioCompNet/HealthBuddy/main/produkte/"

        fun parse(json: String): ProductsInfo? = runCatching {
            val o = JSONObject(json)
            ProductsInfo(o.getString("date"), o.getInt("count"), o.getLong("size"), o.getString("sha256").lowercase())
                .takeIf { it.count > 0 && it.size in 1..60_000_000 && it.sha256.length == 64 }
        }.getOrNull()
    }
}

/**
 * Holt die Supermarkt-Produkte einmal aufs Handy und schaut jede Woche und nach jedem App-Update nach, ob es neuere gibt. Die Datei
 * lässt sich jederzeit neu laden, deshalb liegt sie außerhalb der Sicherung. Ohne sie sucht die App wie bisher.
 */
class ProductStore(private val context: Context, private val scope: CoroutineScope) {
    sealed interface State {
        data object Empty : State
        /** 0 bis 1. */
        data class Loading(val part: Float) : State
        data object Ready : State
        data class Failed(val message: String) : State
    }

    var products by mutableStateOf<Products?>(null)
        private set
    var state by mutableStateOf<State>(State.Empty)
        private set
    var sizeMb by mutableStateOf(0.0)
        private set

    private val dir get() = File(context.noBackupFilesDir, "produkte")
    private val file get() = File(dir, "produkte.tsv.gz")
    /** Prüfsumme der geladenen Datei; ihr Änderungsdatum sagt, wann zuletzt nachgesehen wurde. */
    private val mark get() = File(dir, "stand.txt")
    private var job: Job? = null

    /** Beim Öffnen der App: vom Speicher lesen, beim ersten Mal und dann wöchentlich im Netz nachsehen. */
    fun onOpen() {
        if (job?.isActive == true) return
        job = scope.launch {
            if (products == null) readFile()
            // nach einem App-Update sofort: es kann neue Läden mitbringen
            val updated = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime }.getOrDefault(0L)
            val due = System.currentTimeMillis() - mark.lastModified() > WEEK || updated > mark.lastModified()
            if (products == null || due) fetch(quiet = true)
        }
    }

    /** Knopf in den Einstellungen. */
    fun refresh() {
        if (job?.isActive == true) return
        job = scope.launch { fetch(quiet = false) }
    }

    private suspend fun readFile() {
        val p = withContext(Dispatchers.IO) { runCatching { if (file.exists()) Products.read(file.inputStream()) else null }.getOrNull() }
        if (p != null) show(p)
    }

    private fun show(p: Products) {
        products = p
        sizeMb = file.length() / 1e6
        state = State.Ready
    }

    private suspend fun fetch(quiet: Boolean) {
        val before = state
        if (!quiet) state = State.Loading(0f)
        try {
            val fresh = withContext(Dispatchers.IO) {
                val info = open("produkte.json").let { c -> try { c.inputStream.bufferedReader().readText() } finally { c.disconnect() } }
                    .let(ProductsInfo::parse) ?: throw IOException("produkte.json")
                if (products != null && mark.exists() && mark.readText() == info.sha256) null
                else download(info)
            }
            withContext(Dispatchers.IO) { if (mark.exists()) mark.setLastModified(System.currentTimeMillis()) }
            if (fresh != null) show(fresh) else state = State.Ready
        } catch (e: IOException) {
            // im Hintergrund still bleiben: die Suche geht mit den alten Produkten oder wie bisher weiter
            state = if (quiet) before else State.Failed("Das Laden hat nicht geklappt. Bist du online?")
        } catch (e: IllegalArgumentException) {
            state = if (quiet) before else State.Failed("Die Datei kam beschädigt an. Bitte noch einmal versuchen.")
        }
    }

    private suspend fun download(info: ProductsInfo): Products {
        dir.mkdirs()
        val part = File(dir, "neu.part")
        val c = open("produkte.tsv.gz")
        try {
            c.inputStream.use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        require(done <= info.size)
                        withContext(Dispatchers.Main) { state = State.Loading(done.toFloat() / info.size) }
                    }
                }
            }
        } finally {
            c.disconnect()
        }
        require(de.healthbuddy.app.update.UpdateInfo.sha256(part) == info.sha256)
        // erst lesen, dann ersetzen: eine kaputte Datei verdrängt nie die funktionierende
        val p = Products.read(part.inputStream())
        if (!part.renameTo(file)) throw IOException("umbenennen")
        mark.writeText(info.sha256)
        return p
    }

    private fun open(name: String): HttpURLConnection {
        val c = URL(ProductsInfo.BASE + name).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 20_000
        c.setRequestProperty("User-Agent", "HealthBuddy (Android)")
        // die Datei ist schon gepackt und wird genau so geprüft
        c.setRequestProperty("Accept-Encoding", "identity")
        if (c.responseCode != 200) {
            c.disconnect()
            throw IOException("HTTP ${c.responseCode}")
        }
        return c
    }

    private companion object {
        const val WEEK = 7 * 24 * 3_600_000L
    }
}
