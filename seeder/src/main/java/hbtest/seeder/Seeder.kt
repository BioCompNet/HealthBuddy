package hbtest.seeder

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.inputmethodservice.InputMethodService
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.util.Base64
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.*
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Length
import androidx.health.connect.client.units.Percentage
import androidx.lifecycle.lifecycleScope
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.random.Random
import kotlinx.coroutines.launch

/** Schreibt erfundene Uhrdaten in Health Connect. */
class SeedActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val days = intent.getIntExtra("days", 30)
        lifecycleScope.launch {
            try { seed(days); Log.i("SEED", "FERTIG") } catch (e: Throwable) { Log.e("SEED", "FEHLER $e", e) }
            finish()
        }
    }

    private suspend fun seed(days: Int) {
        val c = HealthConnectClient.getOrCreate(this)
        val z = ZoneId.systemDefault(); val now = ZonedDateTime.now(z); val r = Random(7)
        val m = { Metadata.autoRecorded(Device(type = Device.TYPE_WATCH, manufacturer = "Test", model = "Uhr")) }
        val stages = listOf(4, 5, 4, 6, 4, 5, 4, 6, 4, 1, 4, 6)
        for (i in days downTo 0) {
            val d = LocalDate.now().minusDays(i.toLong()); val out = mutableListOf<Record>()
            fun at(h: Int, min: Int = 0) = d.atTime(h, min).atZone(z)
            for (h in 8..21) {
                val a = at(h); val e = at(h, 50); if (e.isAfter(now)) break
                out += StepsRecord(a.toInstant(), a.offset, e.toInstant(), e.offset, 300L + r.nextInt(700), m())
                out += HeartRateRecord(a.toInstant(), a.offset, e.toInstant(), e.offset, (0 until 10).map { HeartRateRecord.Sample(a.plusMinutes(it * 5L).toInstant(), 65L + r.nextInt(25)) }, m())
            }
            // Nacht von 23 Uhr am Vortag bis etwa 6:30
            val s0 = d.minusDays(1).atTime(23, r.nextInt(45)).atZone(z); var t = s0; val st = mutableListOf<SleepSessionRecord.Stage>()
            stages.forEach { k -> val n = t.plusMinutes(20L + r.nextInt(30)); st += SleepSessionRecord.Stage(t.toInstant(), n.toInstant(), k); t = n }
            if (t.isBefore(now)) {
                out += SleepSessionRecord(s0.toInstant(), s0.offset, t.toInstant(), t.offset, m(), null, null, st)
                out += HeartRateRecord(s0.toInstant(), s0.offset, t.toInstant(), t.offset, (0 until 60).map { HeartRateRecord.Sample(s0.plusMinutes(it * 5L).toInstant(), 50L + r.nextInt(8)) }, m())
                out += HeartRateVariabilityRmssdRecord(t.toInstant(), t.offset, 38.0 + r.nextInt(20), m())
                out += RestingHeartRateRecord(t.toInstant(), t.offset, 53L + r.nextInt(5), m())
            }
            if (i % 3 == 0) {
                val a = at(17); val e = at(17, 45)
                if (e.isBefore(now)) {
                    val run = i % 2 == 0
                    out += ExerciseSessionRecord(a.toInstant(), a.offset, e.toInstant(), e.offset, m(), if (run) ExerciseSessionRecord.EXERCISE_TYPE_RUNNING else ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, null, null)
                    out += ActiveCaloriesBurnedRecord(a.toInstant(), a.offset, e.toInstant(), e.offset, Energy.kilocalories(if (run) 430.0 else 240.0), m())
                    if (run) out += DistanceRecord(a.toInstant(), a.offset, e.toInstant(), e.offset, Length.kilometers(6.4), m())
                    out += HeartRateRecord(a.toInstant(), a.offset, e.toInstant(), e.offset, (0 until 45).map { HeartRateRecord.Sample(a.plusMinutes(it.toLong()).toInstant(), 115L + r.nextInt(45)) }, m())
                }
            }
            // Schwimmen wie von einer Uhr: Strecke, Bahnen und Stil; vor 14 Tagen nur die Zeit
            if (i % 7 == 0) {
                val a = at(15); val e = at(15, 45); val far = 1500 - i * 18 / 25 * 25; val n = far / 25; val sec = 2520L / n
                val laps = (0 until n).map { k -> val x = a.plusSeconds(k * sec + (k / 4) * 5L); ExerciseLap(x.toInstant(), x.plusSeconds(sec).toInstant(), Length.meters(25.0)) }.filter { it.endTime.isBefore(e.toInstant()) }
                val seg = listOf(ExerciseSegment(a.toInstant(), e.toInstant(), ExerciseSegment.EXERCISE_SEGMENT_TYPE_SWIMMING_FREESTYLE))
                val bare = i == 14
                out += ExerciseSessionRecord(startTime = a.toInstant(), startZoneOffset = a.offset, endTime = e.toInstant(), endZoneOffset = e.offset, metadata = m(), exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL, title = null, notes = null, segments = if (bare) emptyList() else seg, laps = if (bare) emptyList() else laps)
                out += ActiveCaloriesBurnedRecord(a.toInstant(), a.offset, e.toInstant(), e.offset, Energy.kilocalories(386.0), m())
                if (!bare) out += DistanceRecord(a.toInstant(), a.offset, e.toInstant(), e.offset, Length.meters(far.toDouble()), m())
                if (i != 7) out += HeartRateRecord(a.toInstant(), a.offset, e.toInstant(), e.offset, (0 until 45).map { HeartRateRecord.Sample(a.plusMinutes(it.toLong()).toInstant(), 120L + r.nextInt(25)) }, m())
            }
            if (i % 7 == 1) out += BodyFatRecord(at(7).toInstant(), at(7).offset, Percentage(27.0 + i * 0.05), m())
            c.insertRecords(out)
        }
    }
}

/** Ersetzt die Spracheingabe: gibt den Text aus der Einstellung hb_say zurück. */
class SpeechActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val t = Settings.Global.getString(contentResolver, "hb_say")?.takeIf { it.isNotBlank() && it != "null" }?.let { String(Base64.decode(it, Base64.DEFAULT)) }
        Log.i("SEED", "SPRACHE prompt=${intent.getStringExtra(RecognizerIntent.EXTRA_PROMPT)} antwort=$t")
        if (t == null) setResult(RESULT_CANCELED) else setResult(RESULT_OK, Intent().putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, arrayListOf(t)))
        finish()
    }
}

/** Tippt Text mit Umlauten. */
class TypeIme : InputMethodService() {
    private val rx = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { currentInputConnection?.commitText(String(Base64.decode(i.getStringExtra("t"), Base64.DEFAULT)), 1) }
    }
    override fun onCreate() { super.onCreate(); registerReceiver(rx, IntentFilter("hbtest.TYPE"), RECEIVER_EXPORTED) }
    override fun onDestroy() { unregisterReceiver(rx); super.onDestroy() }
}
