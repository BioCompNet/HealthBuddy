package de.healthbuddy.app.trainer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import de.healthbuddy.app.MainActivity
import de.healthbuddy.app.R
import java.util.Locale

/** Ein Lauf, der gerade läuft oder eben zu Ende ging. [start]: Uhrzeit des Beginns. */
data class LiveRun(val clock: RunClock, val goal: RunGoal, val step: Int, val easy: Boolean, val start: Long, val ended: Boolean = false) {
    val over get() = ended || clock.over
    val plan get() = clock.plan
    /** Kurzform zum Merken, falls Android die App nach dem Lauf beendet, bevor man sie wieder öffnet. */
    fun save() = listOf(goal.name, step, easy, start, clock.ms, clock.ran, clock.active).joinToString(";")
    companion object {
        fun read(text: String?): LiveRun? = runCatching {
            val p = text!!.split(";"); val goal = RunGoal.valueOf(p[0]); val step = p[1].toInt(); val easy = p[2].toBoolean()
            LiveRun(RunClock(RunPlan(if (easy) RunGoal.easy(step) else goal.steps[step]), p[4].toLong(), 0, false, p[5].toLong(), p[6].toLong()), goal, step, easy, p[3].toLong(), ended = true)
        }.getOrNull()
    }
}

/** Der Lauf gehört nicht zu einer Seite: Er geht weiter, wenn der Bildschirm aus ist oder eine andere App offen ist. Alles auf dem Haupt-Thread. */
object RunLive {
    var run by mutableStateOf<LiveRun?>(null)
        internal set
    var voice by mutableStateOf(true)
    private fun now() = SystemClock.elapsedRealtime()
    private var store: SharedPreferences? = null
    // Nur bis zur Auswertung; danach steht der Lauf im Trainer und damit auch in der Sicherung
    private fun open(c: Context) = c.applicationContext.getSharedPreferences("run_left", Context.MODE_PRIVATE).also { store = it }
    internal fun keep() { run?.let { store?.edit()?.putString("run", it.save())?.apply() } }
    /** Beim Öffnen der App: ein Lauf, der noch nicht ausgewertet ist. */
    fun restore(c: Context) { if (run == null) run = LiveRun.read(open(c).getString("run", null)) }

    fun start(c: Context, goal: RunGoal, step: Int, easy: Boolean, plan: RunPlan, voice: Boolean) {
        this.voice = voice
        run = LiveRun(RunClock(plan, at = now()), goal, step, easy, System.currentTimeMillis())
        open(c); keep()
        // Ohne den Dienst liefe die Zeit nur bei offener App; das ist besser als gar kein Lauf
        runCatching { ContextCompat.startForegroundService(c, Intent(c, RunService::class.java)) }
    }
    private fun change(f: (RunClock) -> RunClock) { run = run?.takeIf { !it.over }?.let { it.copy(clock = f(it.clock)) } ?: run }
    fun tick() = change { it.tick(now()) }
    fun toggle() = change { if (it.on) it.pause(now()) else it.resume(now()) }
    fun skip() = change { it.skip(now()) }
    fun back() = change { it.back(now()) }
    fun end() { tick(); run = run?.copy(ended = true); keep() }
    /** Fertig ausgewertet: Platz für den nächsten Lauf. */
    fun clear() { run = null; store?.edit()?.remove("run")?.apply() }
}

/** Führt den Lauf: Ansagen und Vibration bei jedem Wechsel, dazu die Anzeige oben in der Statusleiste. */
class RunService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private var lock: PowerManager.WakeLock? = null
    private var voice: RunVoice? = null
    private var said = -1
    private var last = 0L
    private var shown = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) { TOGGLE -> RunLive.toggle(); END -> RunLive.end() }
        val run = RunLive.run
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL, "Lauftrainer", NotificationManager.IMPORTANCE_LOW))
        // Android verlangt die Anzeige sofort nach dem Start, auch wenn es nichts mehr zu tun gibt
        val ok = runCatching { ServiceCompat.startForeground(this, ID, note(run), if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0) }.isSuccess
        if (!ok || run == null || run.over) { finish(); return START_NOT_STICKY }
        if (intent?.action == null) {
            // neuer Lauf
            said = -1; last = 0
            lock?.let { if (it.isHeld) it.release() }
            lock = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HealthBuddy:Lauf").apply { setReferenceCounted(false); acquire(run.plan.total + 60 * 60_000L) }
            if (voice == null) voice = RunVoice(this)
        }
        main.removeCallbacksAndMessages(null); main.post(::beat)
        return START_NOT_STICKY
    }

    private fun beat() {
        RunLive.tick()
        val r = RunLive.run ?: return finish()
        val c = r.clock
        if (r.over) {
            RunLive.keep()
            if (!r.ended) { buzz(longArrayOf(0, 300, 150, 300, 150, 600)); say("Fertig. Gut gemacht!") }
            // erst ausreden lassen
            main.postDelayed(::finish, if (r.ended) 0 else 4000)
            return
        }
        val leg = r.plan.at(c.ms) ?: return finish()
        if (leg.index != said) {
            // Laufen: zweimal kurz, Gehen: einmal lang. So weiß man es auch ohne Ton
            buzz(if (leg.pace.run && leg.n > 0) longArrayOf(0, 250, 150, 250) else longArrayOf(0, 700))
            say(r.plan.speech(leg)); said = leg.index
        } else r.plan.extra(last, c.ms)?.let(::say)
        last = c.ms
        val text = "${leg.index}${c.on}${c.ms / 60_000}"
        if (text != shown) { shown = text; RunLive.keep(); getSystemService(NotificationManager::class.java).notify(ID, note(r)) }
        main.postDelayed(::beat, 250)
    }

    private fun say(text: String) { if (RunLive.voice) voice?.speak(text) }

    private fun buzz(pattern: LongArray) {
        val v = if (Build.VERSION.SDK_INT >= 31) getSystemService(VibratorManager::class.java)?.defaultVibrator else @Suppress("DEPRECATION") (getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)
        // als Wecker, damit es auch bei ausgeschaltetem Bildschirm vibriert
        @Suppress("DEPRECATION")
        runCatching { v?.vibrate(VibrationEffect.createWaveform(pattern, -1), AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()) }
    }

    private fun open() = PendingIntent.getActivity(this, 73, Intent(this, MainActivity::class.java).setAction(MainActivity.ACTION_RUN).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun note(r: LiveRun?): Notification {
        val c = r?.clock; val leg = c?.let { r.plan.at(it.ms) }
        fun act(a: String, n: Int) = PendingIntent.getService(this, n, Intent(this, RunService::class.java).setAction(a), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_stat_food).setOngoing(true).setOnlyAlertOnce(true).setSilent(true).setContentIntent(open())
            .setCategory(NotificationCompat.CATEGORY_WORKOUT).setVisibility(NotificationCompat.VISIBILITY_PUBLIC).setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentTitle(if (leg == null) "Lauftrainer" else if (c.on) "${leg.pace.word}, ${r.plan.then(leg)}" else "Pause").apply {
                if (leg == null || c == null) return@apply
                setContentText("${r.plan.title(leg)}, noch ${(r.plan.total - c.ms + 59_999) / 60_000} min")
                // Android zählt selbst herunter, die Anzeige muss dafür nicht jede Sekunde neu
                if (c.on) setUsesChronometer(true).setChronometerCountDown(true).setShowWhen(true).setWhen(System.currentTimeMillis() + leg.to - c.ms)
                addAction(0, if (c.on) "Pause" else "Weiter", act(TOGGLE, 74)); addAction(0, "Beenden", act(END, 75))
            }.build()
    }

    private fun finish() {
        val r = RunLive.run
        if (r != null && r.clock.over && !r.ended) getSystemService(NotificationManager::class.java).notify(ID + 1, NotificationCompat.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_stat_food).setAutoCancel(true).setContentIntent(open())
            .setContentTitle("Lauf geschafft!").setContentText("Wie war es? Tippe hier, dann passt sich dein Plan an.").build())
        main.removeCallbacksAndMessages(null)
        lock?.let { if (it.isHeld) it.release() }; lock = null
        voice?.shutdown(); voice = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE); stopSelf()
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null); lock?.let { if (it.isHeld) it.release() }; voice?.shutdown(); voice = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "run"
        private const val ID = 73
        const val TOGGLE = "de.healthbuddy.app.RUN_TOGGLE"
        const val END = "de.healthbuddy.app.RUN_END"
    }
}

/** Spricht über Musik hinweg: Sie wird für die Ansage kurz leiser. Was vor dem Start der Sprachausgabe kommt, wird nachgeholt. */
private class RunVoice(context: Context) : TextToSpeech.OnInitListener {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val looks = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(looks).build()
    private val tts = TextToSpeech(context.applicationContext, this)
    private var ready = false
    private var waiting: String? = null
    private var count = 0

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        tts.language = Locale.GERMANY; tts.setAudioAttributes(looks)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) = quiet(id)
            @Deprecated("Deprecated in Java") override fun onError(id: String?) = quiet(id)
        })
        ready = true; waiting?.let(::speak); waiting = null
    }
    private fun quiet(id: String?) { if (id == "r$count") audio.abandonAudioFocusRequest(focus) }

    fun speak(text: String) {
        if (!ready) { waiting = text; return }
        audio.requestAudioFocus(focus); count++
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "r$count")
    }
    fun shutdown() { audio.abandonAudioFocusRequest(focus); tts.stop(); tts.shutdown() }
}
