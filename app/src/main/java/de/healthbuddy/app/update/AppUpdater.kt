package de.healthbuddy.app.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.zip.ZipInputStream

/**
 * Sucht auf GitHub nach einer neuen Version, lädt sie und übergibt sie an Android zum Installieren.
 * Angeboten wird nur, was auf main zusammengeführt ist (Release "app"). Ob die Datei wirklich von uns
 * kommt, prüft Android an der Signatur; Daten und Einstellungen bleiben beim Update erhalten.
 */
class AppUpdater(private val context: Context, private val scope: CoroutineScope) {
    private val sp = context.getSharedPreferences("healthbuddy_update", Context.MODE_PRIVATE)
    private var job: Job? = null

    var state: UpdateState
        get() = Companion.state
        private set(value) { Companion.state = value }

    /** Einmal am Tag beim Öffnen nachsehen. */
    var auto by mutableStateOf(sp.getBoolean("auto", true))
        private set
    /** An diesem Tag wurde „Später“ getippt: der Streifen kommt erst morgen wieder. */
    private var laterDay by mutableStateOf(sp.getString("later_day", null))

    private val installedCode: Long = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
    }.getOrDefault(Long.MAX_VALUE)

    /** Für den Streifen auf der Startseite. */
    val offer: UpdateInfo?
        get() = (state as? UpdateState.Available)?.info?.takeIf { auto && laterDay != LocalDate.now().toString() }

    fun changeAuto(on: Boolean) {
        auto = on
        sp.edit().putBoolean("auto", on).apply()
        if (on) checkDaily()
    }

    fun later() {
        val today = LocalDate.now().toString()
        laterDay = today
        sp.edit().putString("later_day", today).apply()
    }

    /** Beim Öffnen: ein schon gefundenes Update zeigen, sonst höchstens einmal am Tag fragen. */
    fun checkDaily() {
        if (!auto || state != UpdateState.Idle && state != UpdateState.UpToDate) return
        sp.getString("found", null)?.let(UpdateInfo::parse)?.takeIf { it.code > installedCode }?.let { state = UpdateState.Available(it) }
        if (sp.getString("checked_day", null) != LocalDate.now().toString()) check(quiet = true)
    }

    /** [quiet]: ohne Netz oder bei Fehlern nichts melden. */
    fun check(quiet: Boolean = false) {
        if (job?.isActive == true) return
        val before = state
        if (!quiet) state = UpdateState.Checking
        job = scope.launch {
            val json = withContext(Dispatchers.IO) { runCatching { fetchText(UpdateInfo.BASE + "version.json") } }
            val info = json.getOrNull()?.let(UpdateInfo::parse)
            if (info == null) {
                state = if (quiet) before else UpdateState.Failed("Ich konnte gerade nicht nachsehen. Bist du online?", null)
                return@launch
            }
            sp.edit().putString("found", json.getOrNull()).putString("checked_day", LocalDate.now().toString()).apply()
            state = if (info.code > installedCode) UpdateState.Available(info) else UpdateState.UpToDate
        }
    }

    fun start(info: UpdateInfo) {
        if (job?.isActive == true) return
        if (!context.packageManager.canRequestPackageInstalls()) {
            state = UpdateState.NeedsPermission(info)
            return
        }
        state = UpdateState.Loading(info, 0)
        job = scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val zip = download(info)
                    state = UpdateState.Installing(info)
                    install(zip)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state = UpdateState.Failed(
                    if (e is BadDownload) "Die Datei kam beschädigt an. Bitte noch einmal versuchen."
                    else "Das Laden hat nicht geklappt. Bitte noch einmal versuchen.", info,
                )
            }
        }
    }

    fun cancel() {
        val info = (state as? UpdateState.Loading)?.info ?: return
        job?.cancel()
        job = null
        state = UpdateState.Available(info)
    }

    /** Android-Seite „Unbekannte Apps installieren“ für HealthBuddy. */
    fun openPermission() {
        val i = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
        runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /** Zurück in der App: mit frischer Erlaubnis gleich weitermachen. */
    fun resume() {
        val s = state
        if (s is UpdateState.NeedsPermission && context.packageManager.canRequestPackageInstalls()) start(s.info)
    }

    private fun open(url: String): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 20_000
        c.useCaches = false
        c.setRequestProperty("User-Agent", "HealthBuddy (Android)")
        if (c.responseCode != 200) {
            c.disconnect()
            throw IOException("HTTP ${c.responseCode}")
        }
        return c
    }

    private fun fetchText(url: String): String {
        val c = open(url)
        return try { c.inputStream.bufferedReader().readText() } finally { c.disconnect() }
    }

    private suspend fun download(info: UpdateInfo): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "update").apply { deleteRecursively(); mkdirs() }
        val file = File(dir, "update.zip")
        val c = open(info.url)
        try {
            c.inputStream.use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var shown = 0L
                    while (true) {
                        ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (done > info.size) throw BadDownload()
                        if (done - shown > 256 * 1024) {
                            shown = done
                            withContext(Dispatchers.Main) { if (isActive) state = UpdateState.Loading(info, done) }
                        }
                    }
                }
            }
        } finally {
            c.disconnect()
        }
        if (UpdateInfo.sha256(file) != info.sha256) throw BadDownload()
        file
    }

    private fun install(zip: File) {
        val installer = context.packageManager.packageInstaller
        // liegengebliebene Versuche aufräumen
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            // ab dem zweiten Update ohne Nachfrage, wenn Android das zulässt
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                ZipInputStream(zip.inputStream().buffered()).use { z ->
                    var entry = z.nextEntry
                    while (entry != null && !entry.name.endsWith(".apk")) entry = z.nextEntry
                    if (entry == null) throw BadDownload()
                    session.openWrite("HealthBuddy.apk", 0, -1).use { out ->
                        z.copyTo(out, 256 * 1024)
                        session.fsync(out)
                    }
                }
                zip.delete()
                val intent = Intent(context, UpdateReceiver::class.java).setAction(UpdateReceiver.ACTION_STATUS)
                // Android trägt das Ergebnis in den Intent ein, dafür muss er veränderbar sein
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                session.commit(PendingIntent.getBroadcast(context, id, intent, flags).intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }

    private class BadDownload : IOException()

    companion object {
        /** Gemeinsam mit [UpdateReceiver], der das Ergebnis von Android bekommt. */
        private var state by mutableStateOf<UpdateState>(UpdateState.Idle)

        internal fun installFailed(message: String?) {
            val info = (state as? UpdateState.Installing)?.info
            state = if (message == null && info != null) UpdateState.Available(info)
            else UpdateState.Failed(message ?: "Die Installation wurde abgebrochen.", info)
        }
    }
}
