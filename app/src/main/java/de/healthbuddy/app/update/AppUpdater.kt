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
import kotlinx.coroutines.delay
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
    /** Laden und Installieren. */
    private var job: Job? = null
    private var checkJob: Job? = null

    var state: UpdateState
        get() = Companion.state
        private set(value) { Companion.state = value }

    /** Beim Öffnen nachsehen und bei einer neuen Version fragen. */
    var auto by mutableStateOf(sp.getBoolean("auto", true))
        private set
    /** Neue Version, nach der die App gleich von selbst fragen soll. */
    var ask by mutableStateOf<UpdateInfo?>(null)
        private set
    private var lastOk by mutableStateOf(sp.getLong("checked_at", 0))
    private var lastFail by mutableStateOf(sp.getLong("failed_at", 0))
    /** Für die Einstellungen: wann zuletzt nachgesehen wurde und ob es geklappt hat. */
    val lastCheck: String? get() = UpdateRules.lastCheckText(lastOk, lastFail)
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
        if (on) checkOnOpen() else ask = null
    }

    fun later() {
        val today = LocalDate.now().toString()
        laterDay = today
        sp.edit().putString("later_day", today).apply()
    }

    /** Das Fenster ist offen: für diese Version nicht noch einmal von selbst fragen. */
    fun asked() {
        ask?.let { sp.edit().putLong("asked_code", it.code).apply() }
        ask = null
    }

    /** Bei jedem Öffnen: ein schon gefundenes Update zeigen und nachsehen, ob es etwas Neueres gibt. */
    fun checkOnOpen() {
        val s = state
        if (!auto || s is UpdateState.NeedsPermission || s is UpdateState.Loading || s is UpdateState.Installing) return
        if (s !is UpdateState.Available) sp.getString("found", null)?.let(UpdateInfo::parse)?.let(::offer)
        if (UpdateRules.due(System.currentTimeMillis(), lastOk)) check(quiet = true)
    }

    private fun offer(info: UpdateInfo) {
        if (info.code <= installedCode) return
        state = UpdateState.Available(info)
        if (auto && UpdateRules.shouldAsk(info.code, installedCode, sp.getLong("asked_code", 0))) ask = info
    }

    /** [quiet]: läuft nebenbei. Klappt es nicht, steht das nur in den Einstellungen. */
    fun check(quiet: Boolean = false) {
        if (job?.isActive == true) return
        if (checkJob?.isActive == true) { if (quiet) return else checkJob?.cancel() }
        if (!quiet) state = UpdateState.Checking
        checkJob = scope.launch {
            var info = latest()
            // direkt nach dem Entsperren ist das Netz oft noch nicht da
            for (wait in if (quiet) listOf(3_000L, 10_000L) else emptyList()) {
                if (info != null) break
                delay(wait)
                info = latest()
            }
            when {
                info == null -> if (!quiet) state = UpdateState.Failed("Ich konnte gerade nicht nachsehen. Bist du online?", null)
                info.code > installedCode -> offer(info)
                else -> state = UpdateState.UpToDate
            }
            // von Hand gesucht: das Ergebnis steht schon da, kein Fenster darüber
            if (!quiet) asked()
        }
    }

    /** Fragt GitHub und merkt sich, ob es geklappt hat. */
    private suspend fun latest(): UpdateInfo? {
        val json = withContext(Dispatchers.IO) { runCatching { fetchText(UpdateInfo.BASE + "version.json") }.getOrNull() }
        val info = json?.let(UpdateInfo::parse)
        val now = System.currentTimeMillis()
        if (info != null) {
            lastOk = now
            lastFail = 0
            sp.edit().putString("found", json).putLong("checked_at", now).putLong("failed_at", 0).apply()
        } else {
            lastFail = now
            sp.edit().putLong("failed_at", now).apply()
        }
        return info
    }

    fun start(found: UpdateInfo) {
        if (job?.isActive == true) return
        checkJob?.cancel()
        var info = found
        if (!context.packageManager.canRequestPackageInstalls()) {
            state = UpdateState.NeedsPermission(info)
            return
        }
        state = UpdateState.Loading(info, 0)
        job = scope.launch {
            try {
                // inzwischen kann es eine noch neuere Version geben, alte Dateien werden auf GitHub gelöscht
                latest()?.takeIf { it.code > info.code }?.let { info = it; state = UpdateState.Loading(it, 0) }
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
