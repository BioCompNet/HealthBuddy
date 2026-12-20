package de.healthbuddy.app

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.*
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.reflect.KClass

/** Eine Datenart aus Health Connect mit Anzahl der Werte (null = kein Zugriff) und letztem Wert. */
data class DataStat(val emoji: String, val label: String, val count: Int?, val latest: String? = null, val group: String = "")

/**
 * Alles, was Health Connect lesen kann und für Gewicht, Fitness und Erholung nützlich ist.
 * Fortpflanzungs-Daten (Zyklus usw.) liest die App bewusst nicht.
 */
object HealthInventory {

    private class Spec<T : Record>(
        val emoji: String, val label: String, val group: String, val type: KClass<T>,
        val latest: (T) -> Pair<Instant, String>,
    )

    private fun de(f: String, v: Double) = String.format(Locale.GERMANY, f, v)

    private val SPECS: List<Spec<out Record>> = listOf(
        Spec("👣", "Schritte", "Bewegung", StepsRecord::class) { it.endTime to "${it.count} Schritte" },
        Spec("📏", "Strecke", "Bewegung", DistanceRecord::class) { it.endTime to de("%.2f km", it.distance.inKilometers) },
        Spec("🪜", "Stockwerke", "Bewegung", FloorsClimbedRecord::class) { it.endTime to de("%.0f Stockwerke", it.floors) },
        Spec("⛰️", "Höhenmeter", "Bewegung", ElevationGainedRecord::class) { it.endTime to de("%.0f m", it.elevation.inMeters) },
        Spec("🏃", "Trainings", "Bewegung", ExerciseSessionRecord::class) { it.endTime to (it.title ?: HealthConnectManager.exerciseName(it.exerciseType)) },
        Spec("💨", "Tempo", "Bewegung", SpeedRecord::class) { r -> r.endTime to (r.samples.lastOrNull()?.let { de("%.1f km/h", it.speed.inKilometersPerHour) } ?: "–") },
        Spec("⚡", "Leistung (Watt)", "Bewegung", PowerRecord::class) { r -> r.endTime to (r.samples.lastOrNull()?.let { de("%.0f W", it.power.inWatts) } ?: "–") },
        Spec("🔥", "Aktive kcal", "Energie", ActiveCaloriesBurnedRecord::class) { it.endTime to de("%.0f kcal", it.energy.inKilocalories) },
        Spec("🔋", "Gesamt-kcal", "Energie", TotalCaloriesBurnedRecord::class) { it.endTime to de("%.0f kcal", it.energy.inKilocalories) },
        Spec("😴", "Grundumsatz", "Energie", BasalMetabolicRateRecord::class) { it.time to de("%.0f kcal/Tag", it.basalMetabolicRate.inKilocaloriesPerDay) },
        Spec("🍽️", "Essen", "Energie", NutritionRecord::class) { it.endTime to (it.name ?: "Essen") },
        Spec("💧", "Trinken", "Energie", HydrationRecord::class) { it.endTime to de("%.2f l", it.volume.inLiters) },
        Spec("⚖️", "Gewicht", "Körper", WeightRecord::class) { it.time to de("%.1f kg", it.weight.inKilograms) },
        Spec("📐", "Größe", "Körper", HeightRecord::class) { it.time to de("%.0f cm", it.height.inMeters * 100) },
        Spec("🧈", "Körperfett", "Körper", BodyFatRecord::class) { it.time to de("%.1f %%", it.percentage.value) },
        Spec("💪", "Magermasse", "Körper", LeanBodyMassRecord::class) { it.time to de("%.1f kg", it.mass.inKilograms) },
        Spec("🦴", "Knochenmasse", "Körper", BoneMassRecord::class) { it.time to de("%.1f kg", it.mass.inKilograms) },
        Spec("🌊", "Körperwasser", "Körper", BodyWaterMassRecord::class) { it.time to de("%.1f kg", it.mass.inKilograms) },
        Spec("❤️", "Puls", "Herz & Kreislauf", HeartRateRecord::class) { r -> r.endTime to (r.samples.lastOrNull()?.let { "${it.beatsPerMinute} bpm" } ?: "–") },
        Spec("💤", "Ruhepuls", "Herz & Kreislauf", RestingHeartRateRecord::class) { it.time to "${it.beatsPerMinute} bpm" },
        Spec("〰️", "HRV", "Herz & Kreislauf", HeartRateVariabilityRmssdRecord::class) { it.time to de("%.0f ms", it.heartRateVariabilityMillis) },
        Spec("🫁", "VO₂max", "Herz & Kreislauf", Vo2MaxRecord::class) { it.time to de("%.1f", it.vo2MillilitersPerMinuteKilogram) },
        Spec("🩸", "Sauerstoff (SpO₂)", "Herz & Kreislauf", OxygenSaturationRecord::class) { it.time to de("%.0f %%", it.percentage.value) },
        Spec("🩺", "Blutdruck", "Herz & Kreislauf", BloodPressureRecord::class) {
            it.time to "${it.systolic.inMillimetersOfMercury.toInt()}/${it.diastolic.inMillimetersOfMercury.toInt()} mmHg"
        },
        Spec("🍬", "Blutzucker", "Herz & Kreislauf", BloodGlucoseRecord::class) { it.time to de("%.0f mg/dl", it.level.inMilligramsPerDeciliter) },
        Spec("🌬️", "Atemfrequenz", "Herz & Kreislauf", RespiratoryRateRecord::class) { it.time to de("%.0f /min", it.rate) },
        Spec("🌡️", "Körpertemperatur", "Herz & Kreislauf", BodyTemperatureRecord::class) { it.time to de("%.1f °C", it.temperature.inCelsius) },
        Spec("🛌", "Schlaf", "Schlaf", SleepSessionRecord::class) {
            val m = java.time.Duration.between(it.startTime, it.endTime).toMinutes()
            it.endTime to "${m / 60} h ${m % 60} min"
        },
    )

    /** Alle Leserechte, die die Übersicht (und spätere Auswertungen) nutzen können. */
    val READ_PERMISSIONS: Set<String> = SPECS.map { HealthPermission.getReadPermission(it.type) }.toSet()

    private val dateFmt = DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN)

    suspend fun load(client: HealthConnectClient, days: Long = 30): List<DataStat> {
        val granted = client.permissionController.getGrantedPermissions()
        val end = Instant.now()
        val range = TimeRangeFilter.between(end.minus(java.time.Duration.ofDays(days)), end)
        val zone = ZoneId.systemDefault()
        return SPECS.map { spec -> stat(client, spec, granted, range, zone) }
    }

    private suspend fun <T : Record> stat(client: HealthConnectClient, spec: Spec<T>, granted: Set<String>, range: TimeRangeFilter, zone: ZoneId): DataStat {
        if (HealthPermission.getReadPermission(spec.type) !in granted) return DataStat(spec.emoji, spec.label, null, group = spec.group)
        return try {
            var count = 0
            var last: Pair<Instant, String>? = null
            var token: String? = null
            do {
                val r = client.readRecords(ReadRecordsRequest(spec.type, range, pageToken = token))
                count += r.records.size
                r.records.forEach { rec -> val l = spec.latest(rec); if (last == null || l.first > last!!.first) last = l }
                token = r.pageToken
            } while (token != null && count < 20000)
            DataStat(spec.emoji, spec.label, count, last?.let { "${it.second} · ${it.first.atZone(zone).format(dateFmt)}" }, spec.group)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            DataStat(spec.emoji, spec.label, 0, "nicht lesbar", spec.group)
        }
    }
}
