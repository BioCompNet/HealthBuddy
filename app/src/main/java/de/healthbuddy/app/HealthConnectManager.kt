package de.healthbuddy.app

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.MealType
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Mass
import de.healthbuddy.app.food.Extras
import de.healthbuddy.app.food.Macro
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import java.time.ZoneOffset

/** Zusammenfassung eines Tages, wie sie die Startseite anzeigt. */
data class DaySummary(
    val steps: Long = 0,
    val eatenKcal: Double = 0.0,
    val totalBurnedKcal: Double = 0.0,
    val activeBurnedKcal: Double = 0.0,
    val foods: List<FoodEntry> = emptyList(),
    val workouts: List<WorkoutEntry> = emptyList(),
    /** Eiweiß des Tages in Gramm. */
    val proteinG: Double = 0.0,
    /** Schlaf der letzten Nacht in Minuten, null = keine Berechtigung. */
    val sleepMinutes: Long? = null,
    /** kcal aller Trainings, überlappende Trainings nur einmal gezählt (null = Summe der Trainings). */
    val mergedWorkoutKcal: Double? = null,
) {
    /** Von der Uhr (oder von Hand) gemessene kcal während der Trainings. */
    val workoutKcal: Double get() = mergedWorkoutKcal ?: workouts.sumOf { it.kcal }
}

/** Fügt überlappende Zeitfenster zusammen. */
internal fun mergeIntervals(list: List<Pair<Instant, Instant>>): List<Pair<Instant, Instant>> {
    val merged = mutableListOf<Pair<Instant, Instant>>()
    list.sortedBy { it.first }.forEach { s ->
        val last = merged.lastOrNull()
        if (last != null && !s.first.isAfter(last.second)) merged[merged.size - 1] = last.first to maxOf(last.second, s.second)
        else merged += s
    }
    return merged
}

/** Minuten einer Nacht, in denen man wirklich schlief; ohne Schlafphasen die ganze Zeit. */
internal fun asleepMinutes(start: Instant, end: Instant, stages: List<Triple<Instant, Instant, Int>>): Long {
    fun min(t: Instant) = Duration.between(start, t).toMinutes()
    if (stages.isEmpty()) return min(end)
    return stages.filter { it.third !in AWAKE_STAGES }.sumOf { min(it.second) - min(it.first) }
}
private val AWAKE_STAGES = setOf(SleepSessionRecord.STAGE_TYPE_AWAKE, SleepSessionRecord.STAGE_TYPE_OUT_OF_BED, SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED)

data class FoodEntry(
    val id: String,
    val name: String,
    val kcal: Double,
    val time: Instant,
    val mealType: Int,
    val ownEntry: Boolean,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    /** Davon Zucker (Teil der Kohlenhydrate). */
    val sugarG: Double = 0.0,
    /** Nur bei Einträgen aus dem Kochbuch. */
    val extra: de.healthbuddy.app.food.Extras? = null,
)

data class WorkoutEntry(
    val id: String,
    val title: String,
    val exerciseType: Int,
    val start: Instant,
    val end: Instant,
    val ownEntry: Boolean,
    val clientRecordId: String? = null,
    /** Aktive kcal während des Trainings. */
    val kcal: Double = 0.0,
    /** true: keine Messung gefunden, kcal aus Sportart, Dauer, Strecke und Gewicht geschätzt. */
    val kcalEstimated: Boolean = false,
)

data class WeightPoint(val time: Instant, val kg: Double)

data class DayTotals(val date: LocalDate, val eatenKcal: Double, val activeKcal: Double, val steps: Long, val proteinG: Double = 0.0)

/**
 * Alles, was mit Health Connect zu tun hat.
 * Tracker-Daten (z. B. von der Zepp-App der Amazfit-Uhr) werden gelesen,
 * eigene Einträge (Essen, Sport, Gewicht) werden nach Health Connect geschrieben.
 */
class HealthConnectManager(private val context: Context) {

    /** Für Schätzungen, wenn eine Quelle keine aktiven kcal schreibt (vom ViewModel gesetzt). */
    @Volatile var weightKg: Double = 75.0
    /** Ruheumsatz pro Tag (Mifflin); null = Schätzung über das Gewicht. */
    @Volatile var restKcalPerDay: Double? = null

    val availability: Int
        get() = HealthConnectClient.getSdkStatus(context)

    val isAvailable: Boolean
        get() = availability == HealthConnectClient.SDK_AVAILABLE

    private val client by lazy { HealthConnectClient.getOrCreate(context) }

    suspend fun hasAllPermissions(): Boolean =
        client.permissionController.getGrantedPermissions().containsAll(PERMISSIONS)

    suspend fun readDay(date: LocalDate = LocalDate.now()): DaySummary {
        val zone = ZoneId.systemDefault()
        val start = date.atStartOfDay(zone).toInstant()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant()
        val range = TimeRangeFilter.between(start, end)

        val agg = client.aggregate(
            AggregateRequest(
                metrics = setOf(
                    StepsRecord.COUNT_TOTAL,
                    NutritionRecord.ENERGY_TOTAL,
                    NutritionRecord.PROTEIN_TOTAL,
                    ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL,
                ),
                timeRangeFilter = range,
            )
        )

        val ownPackage = context.packageName
        val foods = readFoods(range)

        // auch Trainings, die gestern begonnen haben und in den Tag hineinreichen (z. B. 23:45–00:15)
        val workouts = readAll(ExerciseSessionRecord::class, TimeRangeFilter.between(start.minus(Duration.ofDays(1)), end))
            .filter { it.endTime.isAfter(start) && it.startTime.isBefore(end) }
            .map {
                WorkoutEntry(
                    id = it.metadata.id,
                    title = it.title ?: exerciseName(it.exerciseType),
                    exerciseType = it.exerciseType,
                    start = it.startTime,
                    end = it.endTime,
                    ownEntry = it.metadata.dataOrigin.packageName == ownPackage,
                    clientRecordId = it.metadata.clientRecordId,
                )
            }
            .sortedBy { it.start }
            // aktive kcal im Zeitraum des Trainings (alle Quellen, siehe sessionKcal)
            .map { w -> workoutKcal(w) }
        // Gutschrift nur für den Teil, der heute liegt
        val mergedKcal = try {
            mergeIntervals(workouts.map { maxOf(it.start, start) to minOf(it.end, end) })
                .sumOf { (a, b) ->
                    // geschätzte Trainings (ohne Messung) anteilig mitzählen
                    val est = workouts.filter { it.kcalEstimated && it.start < b && it.end > a }.sumOf { w ->
                        val total = Duration.between(w.start, w.end).seconds.coerceAtLeast(1)
                        w.kcal * Duration.between(maxOf(w.start, a), minOf(w.end, b)).seconds / total
                    }
                    maxOf(sessionKcalStrict(a, b), est)
                }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            null // Lesefehler: lieber die Einzelwerte nehmen als 0
        }

        val sleepPerm = HealthPermission.getReadPermission(SleepSessionRecord::class)
        val sleep = if (sleepPerm in client.permissionController.getGrantedPermissions()) {
            // Nacht = Schlaf ab 18 Uhr am Vortag, der heute bis 14 Uhr endet (kein Mittagsschlaf);
            // mehrere Quellen (Uhr + Ring) überlappen und werden zusammengeführt
            val from = date.minusDays(1).atTime(18, 0).atZone(zone).toInstant()
            val until = date.atTime(14, 0).atZone(zone).toInstant()
            sleepMinutesOf(readAll(SleepSessionRecord::class, TimeRangeFilter.between(from, end))
                .filter { it.endTime.isAfter(from) && !it.endTime.isAfter(until) })
        } else {
            null
        }

        return DaySummary(
            sleepMinutes = sleep,
            proteinG = agg[NutritionRecord.PROTEIN_TOTAL]?.inGrams ?: 0.0,
            steps = agg[StepsRecord.COUNT_TOTAL] ?: 0L,
            eatenKcal = agg[NutritionRecord.ENERGY_TOTAL]?.inKilocalories ?: 0.0,
            // App außerhalb der Health-Connect-Prioritäten? Dann zählt die Quelle mit dem höchsten Wert
            activeBurnedKcal = maxOf(
                agg[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories ?: 0.0,
                runCatching { maxByOrigin(readAll(ActiveCaloriesBurnedRecord::class, range).parts(), start, end) }.getOrDefault(0.0),
                mergedKcal ?: 0.0,
            ),
            foods = foods,
            workouts = workouts,
            mergedWorkoutKcal = mergedKcal,
        )
    }

    /** Liest alle Seiten (Health Connect liefert höchstens 1000 Einträge pro Abfrage). */
    private suspend fun <T : androidx.health.connect.client.records.Record> readAll(
        type: kotlin.reflect.KClass<T>,
        range: TimeRangeFilter,
        origins: Set<DataOrigin> = emptySet(),
    ): List<T> {
        val out = mutableListOf<T>()
        var token: String? = null
        do {
            val r = client.readRecords(ReadRecordsRequest(type, range, dataOriginFilter = origins, pageToken = token))
            out += r.records
            token = r.pageToken
        } while (!token.isNullOrEmpty())
        return out
    }

    /** Aktive kcal in einem Zeitfenster, über alle Apps ohne Doppelte (Health-Connect-Priorität). */
    private suspend fun activeKcalStrict(from: Instant, to: Instant): Double =
        if (!to.isAfter(from)) 0.0
        else client.aggregate(
            AggregateRequest(setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL), TimeRangeFilter.between(from, to)),
        )[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories ?: 0.0

    /** Ruheumsatz pro Minute (zieht man von Gesamt-kcal ab, um aktive kcal zu bekommen). */
    private fun restPerMin(): Double = (restKcalPerDay ?: (weightKg * 22.0)) / 1440.0

    /**
     * kcal je Quelle in einem Zeitfenster, anteilig zugeschnitten; die Quelle mit dem höchsten Wert
     * zählt. Hilft, wenn eine App (z. B. Google Health, Fitbit) nicht in der Prioritätenliste von
     * Health Connect steht: dann liefert aggregate nur die Werte der anderen Apps.
     */
    private class Part(val origin: String, val start: Instant, val end: Instant, val value: Double)

    private fun maxByOrigin(records: List<Part>, from: Instant, to: Instant): Double =
        records.groupBy { it.origin }.values.maxOfOrNull { list ->
            list.sumOf { r ->
                val len = Duration.between(r.start, r.end).seconds
                val ov = Duration.between(maxOf(r.start, from), minOf(r.end, to)).seconds
                if (len <= 0) r.value else r.value * ov.coerceAtLeast(0) / len
            }
        } ?: 0.0

    private fun List<ActiveCaloriesBurnedRecord>.parts() = map { Part(it.metadata.dataOrigin.packageName, it.startTime, it.endTime, it.energy.inKilocalories) }
    @JvmName("totalParts") private fun List<TotalCaloriesBurnedRecord>.parts() = map { Part(it.metadata.dataOrigin.packageName, it.startTime, it.endTime, it.energy.inKilocalories) }
    @JvmName("distanceParts") private fun List<DistanceRecord>.parts() = map { Part(it.metadata.dataOrigin.packageName, it.startTime, it.endTime, it.distance.inKilometers) }

    /**
     * Aktive kcal eines Trainings, robust über alle Quellen:
     * 1. aktive kcal (Health-Connect-Summe oder die Quelle mit dem höchsten Wert),
     * 2. Gesamt-kcal minus Ruheumsatz, falls eine Uhr nur Gesamt-kcal schreibt.
     */
    private suspend fun sessionKcalStrict(from: Instant, to: Instant): Double {
        if (!to.isAfter(from)) return 0.0
        val range = TimeRangeFilter.between(from, to)
        val agg = activeKcalStrict(from, to)
        val raw = maxByOrigin(readAll(ActiveCaloriesBurnedRecord::class, range).parts(), from, to)
        val granted = client.permissionController.getGrantedPermissions()
        val fromTotal = if (HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class) in granted) {
            val total = maxByOrigin(readAll(TotalCaloriesBurnedRecord::class, range).parts(), from, to)
            val minutes = Duration.between(from, to).seconds / 60.0
            (total - restPerMin() * minutes).coerceAtLeast(0.0)
        } else 0.0
        return maxOf(agg, raw, fromTotal)
    }

    /** Strecke eines Trainings in km (null, wenn keine oder kein Recht). */
    private suspend fun distanceKm(from: Instant, to: Instant): Double? = try {
        val granted = client.permissionController.getGrantedPermissions()
        if (HealthPermission.getReadPermission(DistanceRecord::class) !in granted) null
        else maxByOrigin(readAll(DistanceRecord::class, TimeRangeFilter.between(from, to)).parts(), from, to).takeIf { it > 0.05 }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    /** kcal eines Trainings; ohne brauchbare Messung aus Sportart, Dauer und Strecke geschätzt. */
    private suspend fun workoutKcal(w: WorkoutEntry): WorkoutEntry {
        val measured = try {
            sessionKcalStrict(w.start, w.end)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            activeKcal(w.start, w.end)
        }
        val minutes = Duration.between(w.start, w.end).toMinutes()
        // unter 1 kcal pro Minute ist bei echtem Training praktisch unmöglich: Messung fehlt
        if (minutes < 5 || measured >= minutes * 1.0) return w.copy(kcal = measured)
        val sport = de.healthbuddy.app.sport.SportCatalog.byType(w.exerciseType) ?: return w.copy(kcal = measured)
        val detail = de.healthbuddy.app.sport.SportDetail(distanceKm = distanceKm(w.start, w.end))
        val est = de.healthbuddy.app.sport.EnergyCost.estimate(
            sport, de.healthbuddy.app.sport.Intensity.MEDIUM, minutes, weightKg, detail, restKcalPerDay,
        ).activeKcal
        return if (est > measured) w.copy(kcal = est, kcalEstimated = true) else w.copy(kcal = measured)
    }

    /** Wie [activeKcalStrict], aber ein Lesefehler zählt als 0 (nur für die Anzeige). */
    private suspend fun activeKcal(from: Instant, to: Instant): Double =
        try {
            activeKcalStrict(from, to)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e // abgebrochen: nicht als 0 kcal werten
        } catch (e: Exception) {
            0.0
        }

    /** Geschlafene Minuten ohne Wachzeiten, wie auf der Schlafseite; aus mehreren Quellen zählt die längste Aufzeichnung. */
    private fun sleepMinutesOf(sessions: List<SleepSessionRecord>): Long =
        mergeIntervals(sessions.map { it.startTime to it.endTime }).sumOf { (a, b) ->
            val s = sessions.filter { !it.startTime.isBefore(a) && !it.endTime.isAfter(b) }.maxBy { Duration.between(it.startTime, it.endTime) }
            asleepMinutes(s.startTime, s.endTime, s.stages.map { Triple(it.startTime, it.endTime, it.stage) })
        }

    private suspend fun readFoods(range: TimeRangeFilter): List<FoodEntry> {
        val ownPackage = context.packageName
        return readAll(NutritionRecord::class, range)
            .map {
                FoodEntry(
                    id = it.metadata.id,
                    name = it.name ?: "Essen",
                    kcal = it.energy?.inKilocalories ?: 0.0,
                    time = it.endTime,
                    mealType = it.mealType,
                    ownEntry = it.metadata.dataOrigin.packageName == ownPackage,
                    proteinG = it.protein?.inGrams ?: 0.0,
                    carbsG = it.totalCarbohydrate?.inGrams ?: 0.0,
                    fatG = it.totalFat?.inGrams ?: 0.0,
                    sugarG = it.sugar?.inGrams ?: 0.0,
                    extra = extraOf(it),
                )
            }
            .sortedBy { it.time }
    }

    /** Trainings-kcal pro Tag (für das Nachjustieren), überlappende Trainings zählen einmal. */
    suspend fun workoutKcalByDay(days: Long): Map<LocalDate, Double> {
        val zone = ZoneId.systemDefault()
        val end = LocalDate.now().plusDays(1).atStartOfDay(zone).toInstant()
        val start = LocalDate.now().minusDays(days).atStartOfDay(zone).toInstant()
        val range = TimeRangeFilter.between(start, end)
        val sessions = readAll(ExerciseSessionRecord::class, range)
        // Zeitfenster zusammenführen, damit Uhr + Handeintrag nicht doppelt zählen,
        // und an Mitternacht teilen, damit jeder Tag nur seinen Teil bekommt (wie in readDay)
        val merged = mergeIntervals(sessions.map { it.startTime to it.endTime }).flatMap { (a, b) ->
            val parts = mutableListOf<Pair<Instant, Instant>>()
            var s = a
            while (s.isBefore(b)) {
                val midnight = s.atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant()
                val e = minOf(b, midnight)
                parts += s to e
                s = e
            }
            parts
        }
        return merged.groupBy { it.first.atZone(zone).toLocalDate() }
            // Fehler nicht als 0 kcal werten: lieber gar nicht laden (der Aufrufer behält den alten Stand)
            .mapValues { (_, w) -> w.sumOf { sessionKcalStrict(it.first, it.second) } }
    }

    /** Alle Mahlzeiten eines Tages. */
    suspend fun readFoodsOn(date: LocalDate): List<FoodEntry> {
        val zone = ZoneId.systemDefault()
        return readFoods(TimeRangeFilter.between(date.atStartOfDay(zone).toInstant(), date.plusDays(1).atStartOfDay(zone).toInstant()))
    }

    /** Mahlzeiten der letzten Tage, für "Zuletzt gegessen". */
    suspend fun readRecentFoods(days: Long = 21): List<FoodEntry> {
        val end = Instant.now()
        return readFoods(TimeRangeFilter.between(end.minus(Duration.ofDays(days)), end))
    }

    /** Schlaf der letzten Nächte in Minuten (neueste zuerst), leer ohne Berechtigung. */
    suspend fun readSleepNights(nights: Int = 3, today: LocalDate = LocalDate.now()): List<Long> {
        val perm = HealthPermission.getReadPermission(SleepSessionRecord::class)
        if (perm !in client.permissionController.getGrantedPermissions()) return emptyList()
        val zone = ZoneId.systemDefault()
        val from = today.minusDays(nights.toLong()).atTime(18, 0).atZone(zone).toInstant()
        val to = today.plusDays(1).atStartOfDay(zone).toInstant()
        val sessions = readAll(SleepSessionRecord::class, TimeRangeFilter.between(from, to))
        return (0 until nights).map { i ->
            val day = today.minusDays(i.toLong())
            val s = day.minusDays(1).atTime(18, 0).atZone(zone).toInstant()
            val e = day.atTime(14, 0).atZone(zone).toInstant()
            sleepMinutesOf(sessions.filter { it.endTime.isAfter(s) && !it.endTime.isAfter(e) })
        }.filter { it > 0 }
    }

    /** Ausdauer-Minuten seit Montag dieser Woche. */
    suspend fun enduranceMinutesThisWeek(today: LocalDate = LocalDate.now()): Int {
        val zone = ZoneId.systemDefault()
        val monday = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        val range = TimeRangeFilter.between(monday.atStartOfDay(zone).toInstant(), today.plusDays(1).atStartOfDay(zone).toInstant())
        // Uhr + zweite App oder Handeintrag für dasselbe Training zählen einmal
        return mergeIntervals(
            readAll(ExerciseSessionRecord::class, range).filter { it.exerciseType in ENDURANCE_TYPES }.map { it.startTime to it.endTime },
        ).sumOf { Duration.between(it.first, it.second).toMinutes() }.toInt()
    }

    /** Krafttrainings seit Montag dieser Woche (von der Uhr oder eingetragen). */
    suspend fun countStrengthThisWeek(today: LocalDate = LocalDate.now()): Int {
        val zone = ZoneId.systemDefault()
        val monday = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        val range = TimeRangeFilter.between(monday.atStartOfDay(zone).toInstant(), today.plusDays(1).atStartOfDay(zone).toInstant())
        return readAll(ExerciseSessionRecord::class, range)
            .filter { it.exerciseType in STRENGTH_TYPES }
            .map { it.startTime.atZone(zone).toLocalDate() }
            .distinct()
            .size
    }

    /** Körpertemperatur und Sauerstoffsättigung als Tagesmittel (für die Krank-Frühwarnung). */
    suspend fun readTempAndSpo2(days: Long = 35): Pair<List<de.healthbuddy.app.analysis.DayValue>, List<de.healthbuddy.app.analysis.DayValue>> {
        val g = client.permissionController.getGrantedPermissions()
        val zone = ZoneId.systemDefault()
        val end = Instant.now()
        val range = TimeRangeFilter.between(end.minus(Duration.ofDays(days)), end)
        val temp = if (has(androidx.health.connect.client.records.BodyTemperatureRecord::class, g))
            readAll(androidx.health.connect.client.records.BodyTemperatureRecord::class, range).groupBy { it.time.atZone(zone).toLocalDate() }
                .map { (d, r) -> de.healthbuddy.app.analysis.DayValue(d, r.map { it.temperature.inCelsius }.average()) } else emptyList()
        val o2 = if (has(androidx.health.connect.client.records.OxygenSaturationRecord::class, g))
            readAll(androidx.health.connect.client.records.OxygenSaturationRecord::class, range).groupBy { it.time.atZone(zone).toLocalDate() }
                .map { (d, r) -> de.healthbuddy.app.analysis.DayValue(d, r.map { it.percentage.value }.average()) } else emptyList()
        return temp.sortedBy { it.date } to o2.sortedBy { it.date }
    }

    /** Blutungstage aus anderen Apps; leer ohne Recht. */
    suspend fun readMenstruation(days: Long = 365): Map<LocalDate, de.healthbuddy.app.mind.Flow> {
        if (CYCLE_PERMISSION !in client.permissionController.getGrantedPermissions()) return emptyMap()
        val zone = ZoneId.systemDefault()
        val end = Instant.now()
        val range = TimeRangeFilter.between(end.minus(Duration.ofDays(days)), end)
        val out = mutableMapOf<LocalDate, de.healthbuddy.app.mind.Flow>()
        // Zeiträume ohne Stärke zählen als leicht, einzelne Tage mit Stärke gehen vor
        readAll(androidx.health.connect.client.records.MenstruationPeriodRecord::class, range).forEach { p ->
            val last = p.endTime.minusMillis(1).atZone(zone).toLocalDate()
            generateSequence(p.startTime.atZone(zone).toLocalDate()) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.take(31).forEach { out[it] = de.healthbuddy.app.mind.Flow.LIGHT }
        }
        readAll(androidx.health.connect.client.records.MenstruationFlowRecord::class, range).forEach { r ->
            val day = r.time.atZone(zone).toLocalDate()
            out[day] = when (r.flow) {
                androidx.health.connect.client.records.MenstruationFlowRecord.FLOW_MEDIUM -> de.healthbuddy.app.mind.Flow.MEDIUM
                androidx.health.connect.client.records.MenstruationFlowRecord.FLOW_HEAVY -> de.healthbuddy.app.mind.Flow.HEAVY
                else -> de.healthbuddy.app.mind.Flow.LIGHT
            }
        }
        return out
    }

    /** Waagen-Messungen mit Körperfett und Magermasse (je Tag zusammengeführt). */
    suspend fun readComposition(days: Long = 120): List<de.healthbuddy.app.analysis.CompPoint> {
        val g = client.permissionController.getGrantedPermissions()
        val zone = ZoneId.systemDefault()
        val end = Instant.now()
        val range = TimeRangeFilter.between(end.minus(Duration.ofDays(days)), end)
        val fat = if (has(androidx.health.connect.client.records.BodyFatRecord::class, g))
            readAll(androidx.health.connect.client.records.BodyFatRecord::class, range).groupBy { it.time.atZone(zone).toLocalDate() }
                .mapValues { (_, r) -> r.map { it.percentage.value }.average() } else emptyMap()
        val lean = if (has(androidx.health.connect.client.records.LeanBodyMassRecord::class, g))
            readAll(androidx.health.connect.client.records.LeanBodyMassRecord::class, range).groupBy { it.time.atZone(zone).toLocalDate() }
                .mapValues { (_, r) -> r.map { it.mass.inKilograms }.average() } else emptyMap()
        if (fat.isEmpty() && lean.isEmpty()) return emptyList()
        val weights = readAll(WeightRecord::class, range).groupBy { it.time.atZone(zone).toLocalDate() }
            .mapValues { (_, r) -> r.map { it.weight.inKilograms }.average() }
        return weights.map { (d, w) -> de.healthbuddy.app.analysis.CompPoint(d, w, fat[d], lean[d]) }
            .filter { it.fatPct != null || it.leanKg != null }.sortedBy { it.date }
    }

    /** Getränke, die andere Apps (z. B. Zepp) in Health Connect eingetragen haben, in ml. */
    suspend fun readHydrationMl(date: LocalDate = LocalDate.now()): Int = try {
        val g = client.permissionController.getGrantedPermissions()
        if (!has(androidx.health.connect.client.records.HydrationRecord::class, g)) 0
        else {
            val zone = ZoneId.systemDefault()
            readAll(androidx.health.connect.client.records.HydrationRecord::class,
                TimeRangeFilter.between(date.atStartOfDay(zone).toInstant(), date.plusDays(1).atStartOfDay(zone).toInstant()))
                .sumOf { it.volume.inMilliliters }.toInt()
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        0
    }

    /** Letzter Blutdruck der letzten 60 Tage: Tag, systolisch, diastolisch (null = keiner oder keine Berechtigung). */
    suspend fun readLastBloodPressure(days: Long = 60): Triple<LocalDate, Int, Int>? {
        val type = androidx.health.connect.client.records.BloodPressureRecord::class
        if (!has(type, client.permissionController.getGrantedPermissions())) return null
        val end = Instant.now()
        return readAll(type, TimeRangeFilter.between(end.minus(Duration.ofDays(days)), end)).maxByOrNull { it.time }?.let {
            Triple(it.time.atZone(ZoneId.systemDefault()).toLocalDate(), it.systolic.inMillimetersOfMercury.toInt(), it.diastolic.inMillimetersOfMercury.toInt())
        }
    }

    suspend fun readWeights(days: Long = 90): List<WeightPoint> {
        val end = Instant.now()
        val start = end.minus(Duration.ofDays(days))
        val list = readAll(WeightRecord::class, TimeRangeFilter.between(start, end))
            .map { WeightPoint(it.time, it.weight.inKilograms) }
            .sortedBy { it.time }
        if (list.isNotEmpty()) return list
        // länger nicht gewogen: wenigstens das letzte bekannte Gewicht
        return client.readRecords(
            ReadRecordsRequest(WeightRecord::class, TimeRangeFilter.before(end), ascendingOrder = false, pageSize = 1),
        ).records.map { WeightPoint(it.time, it.weight.inKilograms) }
    }

    /** Tage mit Essens-Einträgen (für Serie und Wiedereinstieg), länger als der Verlauf. */
    suspend fun readLoggedDays(days: Int = 400): Set<LocalDate> {
        val today = LocalDate.now()
        val start = today.minusDays(days.toLong() - 1).atStartOfDay()
        val end = today.plusDays(1).atStartOfDay()
        return client.aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                metrics = setOf(NutritionRecord.ENERGY_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(start, end),
                timeRangeSlicer = Period.ofDays(1),
            )
        ).filter { (it.result[NutritionRecord.ENERGY_TOTAL]?.inKilocalories ?: 0.0) > 0 }
            .map { it.startTime.toLocalDate() }
            .toSet()
    }

    suspend fun readDailyTotals(days: Int): List<DayTotals> {
        val today = LocalDate.now()
        val start = today.minusDays(days.toLong() - 1).atStartOfDay()
        val end = today.plusDays(1).atStartOfDay()
        val groups = client.aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                metrics = setOf(
                    NutritionRecord.ENERGY_TOTAL,
                    ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL,
                    StepsRecord.COUNT_TOTAL,
                    NutritionRecord.PROTEIN_TOTAL,
                ),
                timeRangeFilter = TimeRangeFilter.between(start, end),
                timeRangeSlicer = Period.ofDays(1),
            )
        )
        val byDate = groups.associateBy { it.startTime.toLocalDate() }
        return (0 until days).map { i ->
            val d = start.toLocalDate().plusDays(i.toLong())
            val r = byDate[d]?.result
            DayTotals(
                date = d,
                eatenKcal = r?.get(NutritionRecord.ENERGY_TOTAL)?.inKilocalories ?: 0.0,
                activeKcal = r?.get(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)?.inKilocalories ?: 0.0,
                steps = r?.get(StepsRecord.COUNT_TOTAL) ?: 0L,
                proteinG = r?.get(NutritionRecord.PROTEIN_TOTAL)?.inGrams ?: 0.0,
            )
        }
    }

    suspend fun addFood(
        name: String,
        kcal: Double,
        proteinG: Double? = null,
        carbsG: Double? = null,
        fatG: Double? = null,
        mealType: Int = guessMealType(),
        time: Instant = Instant.now(),
        sugarG: Double? = null,
        extra: de.healthbuddy.app.food.Extras? = null,
    ) = addFoods(listOf(FoodEntry("", name, kcal, time, mealType, true, proteinG ?: 0.0, carbsG ?: 0.0, fatG ?: 0.0, sugarG ?: 0.0, extra)))

    /** Mehrere Einträge in einem Schritt: entweder kommen alle an oder keiner. */
    suspend fun addFoods(list: List<FoodEntry>) {
        client.insertRecords(list.map { foodRecord(it, ZoneId.systemDefault().rules.getOffset(it.time)) })
    }

    /**
     * Ohne [Extras] heißt 0 „keine Angabe“ und wird weggelassen. Aus dem Kochbuch ist 0 wirklich 0, und nur
     * Unbekanntes fehlt; an der Kennung erkennt [extraOf] das beim Lesen wieder.
     */
    private fun foodRecord(f: FoodEntry, offset: ZoneOffset): NutritionRecord {
        val x = f.extra
        fun grams(v: Double, m: Macro) = v.takeIf { if (x == null) it > 0 else m !in x.unknown }?.let { Mass.grams(it) }
        return NutritionRecord(
            startTime = f.time.minusSeconds(60),
            startZoneOffset = offset,
            endTime = f.time,
            endZoneOffset = offset,
            metadata = if (x == null) Metadata.manualEntry() else Metadata.manualEntry(clientRecordId = COOKBOOK + java.util.UUID.randomUUID()),
            name = f.name,
            energy = Energy.kilocalories(f.kcal),
            protein = grams(f.proteinG, Macro.PROTEIN),
            totalCarbohydrate = grams(f.carbsG, Macro.CARBS),
            totalFat = grams(f.fatG, Macro.FAT),
            sugar = grams(f.sugarG, Macro.SUGAR),
            saturatedFat = x?.satFatG?.let { Mass.grams(it) },
            dietaryFiber = x?.fiberG?.let { Mass.grams(it) },
            // Health Connect kennt nur Natrium; Salz = Natrium mal 2,5 (EU-Kennzeichnung)
            sodium = x?.saltG?.let { Mass.grams(it / SALT_PER_SODIUM) },
            mealType = f.mealType,
        )
    }

    private fun extraOf(r: NutritionRecord): Extras? {
        if (r.metadata.dataOrigin.packageName != context.packageName || r.metadata.clientRecordId?.startsWith(COOKBOOK) != true) return null
        return Extras(
            r.saturatedFat?.inGrams, r.dietaryFiber?.inGrams, r.sodium?.inGrams?.times(SALT_PER_SODIUM),
            listOfNotNull(
                Macro.PROTEIN.takeIf { r.protein == null }, Macro.CARBS.takeIf { r.totalCarbohydrate == null },
                Macro.FAT.takeIf { r.totalFat == null }, Macro.SUGAR.takeIf { r.sugar == null },
            ).toSet(),
        )
    }

    suspend fun addWorkout(exerciseType: Int, minutes: Long, kcal: Double?, start: Instant = Instant.now().minus(Duration.ofMinutes(minutes))) {
        val end = start.plus(Duration.ofMinutes(minutes))
        val offset = ZoneId.systemDefault().rules.getOffset(start)
        // Gemeinsame ID, damit beim Löschen die zugehörigen Kalorien mit verschwinden
        val clientId = "workout-" + java.util.UUID.randomUUID()
        val records = mutableListOf<androidx.health.connect.client.records.Record>(
            ExerciseSessionRecord(
                startTime = start,
                startZoneOffset = offset,
                endTime = end,
                endZoneOffset = offset,
                metadata = Metadata.manualEntry(clientRecordId = clientId),
                exerciseType = exerciseType,
                title = exerciseName(exerciseType),
            )
        )
        if (kcal != null && kcal > 0) {
            records += ActiveCaloriesBurnedRecord(
                startTime = start,
                startZoneOffset = offset,
                endTime = end,
                endZoneOffset = offset,
                energy = Energy.kilocalories(kcal),
                metadata = Metadata.manualEntry(clientRecordId = "$clientId-kcal"),
            )
        }
        client.insertRecords(records)
    }

    suspend fun addWeight(kg: Double) {
        client.insertRecords(
            listOf(
                WeightRecord(
                    time = Instant.now(),
                    zoneOffset = offsetNow(),
                    weight = Mass.kilograms(kg),
                    metadata = Metadata.manualEntry(),
                )
            )
        )
    }

    // ---------- Sicherung (DataBackup) ----------

    /**
     * Alles selbst Eingetragene, ohne Zeitgrenze, dazu jedes Gewicht (auch von der Waage).
     * Lesefehler werden durchgereicht, damit eine Sicherung nie unbemerkt unvollständig ist.
     */
    suspend fun exportOwn(): HealthData {
        val own = setOf(DataOrigin(context.packageName))
        val now = Instant.now()
        val always = TimeRangeFilter.before(now.plus(Duration.ofDays(1)))
        val foods = readAll(NutritionRecord::class, always, own).map {
            SavedFood(
                it.endTime.toEpochMilli(), offsetOf(it.endZoneOffset, it.endTime), it.name ?: "Essen", it.energy?.inKilocalories ?: 0.0, it.mealType,
                it.protein?.inGrams ?: 0.0, it.totalCarbohydrate?.inGrams ?: 0.0, it.totalFat?.inGrams ?: 0.0, it.sugar?.inGrams ?: 0.0, extraOf(it),
            )
        }
        val kcal = readAll(ActiveCaloriesBurnedRecord::class, always, own).associate { it.metadata.clientRecordId to it.energy.inKilocalories }
        val workouts = readAll(ExerciseSessionRecord::class, always, own).map {
            val id = it.metadata.clientRecordId
            SavedWorkout(
                it.startTime.toEpochMilli(), it.endTime.toEpochMilli(), offsetOf(it.startZoneOffset, it.startTime), it.exerciseType,
                it.title ?: exerciseName(it.exerciseType), id?.let { c -> kcal["$c-kcal"] }, id,
            )
        }
        // Werte anderer Apps, die älter als 30 Tage sind, gibt es nur mit dem Recht auf den ganzen Verlauf
        val history = HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in client.permissionController.getGrantedPermissions()
        val others = if (history) always else TimeRangeFilter.between(now.minus(Duration.ofDays(29)), now.plus(Duration.ofDays(1)))
        val weights = (readAll(WeightRecord::class, always, own) + readAll(WeightRecord::class, others))
            .distinctBy { it.metadata.id }
            .map { SavedWeight(it.time.toEpochMilli(), offsetOf(it.zoneOffset, it.time), it.weight.inKilograms) }
        return HealthData(foods.sortedBy { it.time }, workouts.sortedBy { it.start }, weights.sortedBy { it.time })
    }

    private fun offsetOf(offset: ZoneOffset?, t: Instant): Int = (offset ?: ZoneId.systemDefault().rules.getOffset(t)).totalSeconds

    /** Schreibt aus einer Sicherung, was hier noch fehlt, und gibt genau das zurück. */
    suspend fun importOwn(saved: HealthData): HealthData {
        val new = HealthBackup.missing(saved, exportOwn())
        val records = mutableListOf<androidx.health.connect.client.records.Record>()
        new.foods.forEach {
            val f = FoodEntry("", it.name, it.kcal, Instant.ofEpochMilli(it.time), it.mealType, true, it.proteinG, it.carbsG, it.fatG, it.sugarG, it.extra)
            records += foodRecord(f, ZoneOffset.ofTotalSeconds(it.offset))
        }
        new.workouts.forEach {
            val a = Instant.ofEpochMilli(it.start)
            val b = Instant.ofEpochMilli(it.end)
            val o = ZoneOffset.ofTotalSeconds(it.offset)
            val id = it.clientId ?: ("workout-" + java.util.UUID.randomUUID())
            // kcal zuerst: bricht das Schreiben dazwischen ab, holt ein zweites Einlesen das Training samt kcal nach
            if (it.kcal != null && it.kcal > 0) records += ActiveCaloriesBurnedRecord(
                startTime = a, startZoneOffset = o, endTime = b, endZoneOffset = o,
                energy = Energy.kilocalories(it.kcal), metadata = Metadata.manualEntry(clientRecordId = "$id-kcal"),
            )
            records += ExerciseSessionRecord(
                startTime = a, startZoneOffset = o, endTime = b, endZoneOffset = o,
                metadata = Metadata.manualEntry(clientRecordId = id), exerciseType = it.type, title = it.title,
            )
        }
        new.weights.forEach {
            records += WeightRecord(
                time = Instant.ofEpochMilli(it.time), zoneOffset = ZoneOffset.ofTotalSeconds(it.offset),
                weight = Mass.kilograms(it.kg), metadata = Metadata.manualEntry(),
            )
        }
        records.chunked(500).forEach { client.insertRecords(it) }
        return new
    }

    suspend fun deleteFood(id: String) {
        client.deleteRecords(NutritionRecord::class, listOf(id), emptyList())
    }

    /**
     * Löscht ein eigenes Training samt eigenen kcal und gibt diese kcal zurück (null = keine eingetragen),
     * damit „Rückgängig“ nicht die kcal der Uhr als eigene Werte doppelt speichert.
     */
    suspend fun deleteWorkout(id: String, clientRecordId: String?, start: Instant, end: Instant): Double? {
        var own: Double? = null
        if (clientRecordId != null) {
            own = runCatching {
                client.readRecords(
                    ReadRecordsRequest(ActiveCaloriesBurnedRecord::class, TimeRangeFilter.between(start, end)),
                ).records.filter { it.metadata.clientRecordId == "$clientRecordId-kcal" }
                    .sumOf { it.energy.inKilocalories }.takeIf { it > 0 }
            }.getOrNull()
        }
        client.deleteRecords(ExerciseSessionRecord::class, listOf(id), emptyList())
        if (clientRecordId != null) {
            client.deleteRecords(ActiveCaloriesBurnedRecord::class, emptyList(), listOf("$clientRecordId-kcal"))
        }
        return own
    }

    // ---------- Schlaf- und Sportanalyse ----------

    /** Übersicht aller Gesundheitsdaten der letzten 30 Tage. */
    suspend fun inventory(): List<DataStat> = HealthInventory.load(client)

    /** Wie viele der nützlichen Leserechte fehlen noch? */
    suspend fun missingReadPermissions(): Int =
        (HealthInventory.READ_PERMISSIONS - client.permissionController.getGrantedPermissions()).size

    /** Fehlen Rechte für Gesamt-kcal oder Strecke der Trainings? */
    suspend fun missingWorkoutPermissions(): Boolean =
        !client.permissionController.getGrantedPermissions().containsAll(WORKOUT_PERMISSIONS)

    /** Fehlen Rechte, die die Analyse-Seiten nutzen könnten (Puls, HRV, VO₂max …)? */
    suspend fun missingAnalysisPermissions(): Boolean =
        !client.permissionController.getGrantedPermissions().containsAll(ANALYSIS_PERMISSIONS)

    private fun has(type: kotlin.reflect.KClass<out androidx.health.connect.client.records.Record>, granted: Set<String>) =
        HealthPermission.getReadPermission(type) in granted

    private suspend fun heartSamples(from: Instant, to: Instant): List<HeartRateRecord.Sample> =
        readAll(HeartRateRecord::class, TimeRangeFilter.between(from, to)).flatMap { it.samples }
            .filter { !it.time.isBefore(from) && it.time.isBefore(to) }.sortedBy { it.time }

    /** Nächte mit Schlafphasen und Körperwerten, älteste zuerst. */
    suspend fun readAnalysisNights(days: Long = 30): List<de.healthbuddy.app.analysis.SleepNight> {
        val g = client.permissionController.getGrantedPermissions()
        if (!has(SleepSessionRecord::class, g)) return emptyList()
        val zone = ZoneId.systemDefault()
        val end = Instant.now()
        val range = TimeRangeFilter.between(end.minus(Duration.ofDays(days)), end)
        val sessions = readAll(SleepSessionRecord::class, range).filter { Duration.between(it.startTime, it.endTime).toMinutes() >= 120 }
        val rhr = if (has(RestingHeartRateRecord::class, g)) readAll(RestingHeartRateRecord::class, range) else emptyList()
        val hrv = if (has(HeartRateVariabilityRmssdRecord::class, g)) readAll(HeartRateVariabilityRmssdRecord::class, range) else emptyList()
        val resp = if (has(RespiratoryRateRecord::class, g)) readAll(RespiratoryRateRecord::class, range) else emptyList()
        val hasHr = has(HeartRateRecord::class, g)
        return sessions.groupBy { it.endTime.atZone(zone).toLocalDate() }.map { (date, list) ->
            val s = list.maxBy { Duration.between(it.startTime, it.endTime) }
            fun inNight(t: Instant) = !t.isBefore(s.startTime) && !t.isAfter(s.endTime)
            val stages = s.stages.sortedBy { it.startTime }.map { st ->
                de.healthbuddy.app.analysis.StageSpan(
                    Duration.between(s.startTime, st.startTime).toMinutes().toInt(),
                    Duration.between(s.startTime, st.endTime).toMinutes().toInt(),
                    when (st.stage) {
                        SleepSessionRecord.STAGE_TYPE_AWAKE, SleepSessionRecord.STAGE_TYPE_OUT_OF_BED, SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED -> de.healthbuddy.app.analysis.SleepStage.AWAKE
                        SleepSessionRecord.STAGE_TYPE_LIGHT -> de.healthbuddy.app.analysis.SleepStage.LIGHT
                        SleepSessionRecord.STAGE_TYPE_DEEP -> de.healthbuddy.app.analysis.SleepStage.DEEP
                        SleepSessionRecord.STAGE_TYPE_REM -> de.healthbuddy.app.analysis.SleepStage.REM
                        else -> de.healthbuddy.app.analysis.SleepStage.UNKNOWN
                    },
                )
            }.filter { it.minutes > 0 }
            // Ruhepuls: Wert der Uhr für diesen Tag, sonst aus dem Puls der Nacht (unteres Zehntel)
            val rest = rhr.filter { it.time.atZone(zone).toLocalDate() == date }.map { it.beatsPerMinute.toDouble() }.takeIf { it.isNotEmpty() }?.average()?.toInt()
                ?: if (hasHr) heartSamples(s.startTime, s.endTime).map { it.beatsPerMinute }.sorted().let { l ->
                    if (l.size < 20) null else l.take((l.size / 10).coerceAtLeast(3)).average().toInt()
                } else null
            de.healthbuddy.app.analysis.SleepNight(
                date = date,
                start = s.startTime.atZone(zone).toLocalDateTime(),
                end = s.endTime.atZone(zone).toLocalDateTime(),
                stages = stages,
                restingHr = rest,
                hrvMs = (hrv.filter { inNight(it.time) }.takeIf { it.isNotEmpty() } ?: hrv.filter { it.time.atZone(zone).toLocalDate() == date })
                    .map { it.heartRateVariabilityMillis }.takeIf { it.isNotEmpty() }?.average(),
                breathsPerMin = (resp.filter { inNight(it.time) }.takeIf { it.isNotEmpty() } ?: resp.filter { it.time.atZone(zone).toLocalDate() == date })
                    .map { it.rate }.takeIf { it.isNotEmpty() }?.average(),
            )
        }.sortedBy { it.date }
    }

    /** Trainings der letzten Wochen mit Puls pro Minute und Erholungspuls; ohne [details] nur Art, Zeit und Dauer (eine Abfrage). */
    suspend fun readAnalysisWorkouts(days: Long = 84, details: Boolean = true): List<de.healthbuddy.app.analysis.Workout> {
        val g = client.permissionController.getGrantedPermissions()
        val zone = ZoneId.systemDefault()
        val end = Instant.now()
        val all = readAll(ExerciseSessionRecord::class, TimeRangeFilter.between(end.minus(Duration.ofDays(days)), end)).sortedBy { it.startTime }
        // Doppelte (Uhr + Handeintrag) nur einmal: die längere Einheit behalten
        val kept = mutableListOf<ExerciseSessionRecord>()
        all.forEach { s ->
            val i = kept.indexOfFirst { k -> de.healthbuddy.app.sport.SameWorkout.twice(s.startTime, s.endTime, k.startTime, k.endTime) }
            if (i < 0) kept += s
            else if (Duration.between(s.startTime, s.endTime) > Duration.between(kept[i].startTime, kept[i].endTime)) kept[i] = s
        }
        val hasHr = has(HeartRateRecord::class, g)
        return kept.map { s ->
            val minutes = Duration.between(s.startTime, s.endTime).toMinutes().toInt().coerceAtLeast(1)
            // ein einzelnes unlesbares Training darf nicht die ganze Liste kosten
            val samples = if (hasHr && details) try {
                heartSamples(s.startTime, s.endTime.plusSeconds(120))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            } else emptyList()
            val during = samples.filter { it.time.isBefore(s.endTime) }
            val perMin = (0 until minutes).mapNotNull { m ->
                val a = s.startTime.plusSeconds(60L * m); val b = a.plusSeconds(60)
                during.filter { !it.time.isBefore(a) && it.time.isBefore(b) }.map { it.beatsPerMinute }.takeIf { it.isNotEmpty() }?.average()?.toInt()
            }
            fun avgAround(t: Instant, sec: Long) = samples.filter { kotlin.math.abs(Duration.between(t, it.time).seconds) <= sec }.map { it.beatsPerMinute }.takeIf { it.isNotEmpty() }?.average()
            val atEnd = avgAround(s.endTime.minusSeconds(10), 20)
            val after = avgAround(s.endTime.plusSeconds(60), 12)
            val kcal = if (!details) null else runCatching {
                workoutKcal(WorkoutEntry(s.metadata.id, "", s.exerciseType, s.startTime, s.endTime, false))
            }.getOrNull()?.takeIf { it.kcal >= 1 }
            val sport = de.healthbuddy.app.sport.SportCatalog.byType(s.exerciseType)
            val entry = WorkoutEntry(
                s.metadata.id, s.title ?: sport?.name ?: exerciseName(s.exerciseType), s.exerciseType, s.startTime, s.endTime,
                ownEntry = s.metadata.dataOrigin.packageName == context.packageName, clientRecordId = s.metadata.clientRecordId,
            )
            de.healthbuddy.app.analysis.Workout(
                type = sport?.name ?: exerciseName(s.exerciseType),
                emoji = sport?.emoji ?: "💪",
                start = s.startTime.atZone(zone).toLocalDateTime(),
                minutes = minutes,
                kcal = kcal?.kcal?.toInt(),
                kcalEstimated = kcal?.kcalEstimated == true,
                hrPerMin = if (perMin.size >= minutes / 3) perMin else emptyList(),
                recoveryDrop1Min = if (atEnd != null && after != null && atEnd > 100) (atEnd - after).toInt().takeIf { it in 0..80 } else null,
                strength = s.exerciseType in STRENGTH_TYPES,
                distanceKm = if (details && s.exerciseType !in STRENGTH_TYPES) distanceKm(s.startTime, s.endTime) else null,
                entry = entry,
                laps = s.laps.mapNotNull { l -> l.length?.inMeters?.takeIf { it > 0 }?.let { de.healthbuddy.app.analysis.Lap(Duration.between(l.startTime, l.endTime).seconds.toInt(), it) } },
                style = swimStyle(s.segments),
            )
        }
    }

    /** Schwimmstil aus den Abschnitten der Uhr; mehrere Stile sind „gemischt“. */
    private fun swimStyle(segments: List<androidx.health.connect.client.records.ExerciseSegment>): de.healthbuddy.app.analysis.SwimStyle? = segments.mapNotNull {
        when (it.segmentType) {
            androidx.health.connect.client.records.ExerciseSegment.EXERCISE_SEGMENT_TYPE_SWIMMING_FREESTYLE -> de.healthbuddy.app.analysis.SwimStyle.CRAWL
            androidx.health.connect.client.records.ExerciseSegment.EXERCISE_SEGMENT_TYPE_SWIMMING_BREASTSTROKE -> de.healthbuddy.app.analysis.SwimStyle.BREAST
            androidx.health.connect.client.records.ExerciseSegment.EXERCISE_SEGMENT_TYPE_SWIMMING_BACKSTROKE -> de.healthbuddy.app.analysis.SwimStyle.BACK
            androidx.health.connect.client.records.ExerciseSegment.EXERCISE_SEGMENT_TYPE_SWIMMING_BUTTERFLY -> de.healthbuddy.app.analysis.SwimStyle.FLY
            androidx.health.connect.client.records.ExerciseSegment.EXERCISE_SEGMENT_TYPE_SWIMMING_MIXED -> de.healthbuddy.app.analysis.SwimStyle.MIXED
            else -> null
        }
    }.distinct().let { if (it.size > 1) de.healthbuddy.app.analysis.SwimStyle.MIXED else it.firstOrNull() }

    /** Puls von heute als Mittel je Viertelstunde: Minute seit Mitternacht und Schläge. */
    suspend fun readDayPulse(date: LocalDate = LocalDate.now()): List<Pair<Int, Int>> {
        if (!has(HeartRateRecord::class, client.permissionController.getGrantedPermissions())) return emptyList()
        val start = date.atStartOfDay(ZoneId.systemDefault()).toInstant()
        return heartSamples(start, minOf(Instant.now(), start.plus(Duration.ofDays(1))))
            .groupBy { (Duration.between(start, it.time).toMinutes() / 15).toInt() }
            .filterKeys { it in 0..95 }.toSortedMap()
            .map { (q, s) -> q * 15 + 7 to s.map { it.beatsPerMinute }.average().let { v -> Math.round(v).toInt() } }
    }

    /** Ruhepuls pro Tag; ohne Ruhepuls-Werte der niedrigste Tagespuls. */
    suspend fun readRestingSeries(days: Long = 90): List<de.healthbuddy.app.analysis.DayValue> {
        val g = client.permissionController.getGrantedPermissions()
        val zone = ZoneId.systemDefault()
        val end = Instant.now()
        val range = TimeRangeFilter.between(end.minus(Duration.ofDays(days)), end)
        if (has(RestingHeartRateRecord::class, g)) {
            val l = readAll(RestingHeartRateRecord::class, range).groupBy { it.time.atZone(zone).toLocalDate() }
                .map { (d, r) -> de.healthbuddy.app.analysis.DayValue(d, r.map { it.beatsPerMinute.toDouble() }.average()) }
            if (l.size >= 5) return l.sortedBy { it.date }
        }
        if (!has(HeartRateRecord::class, g)) return emptyList()
        val today = LocalDate.now()
        return client.aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                setOf(HeartRateRecord.BPM_MIN),
                TimeRangeFilter.between(today.minusDays(days).atStartOfDay(), today.plusDays(1).atStartOfDay()),
                Period.ofDays(1),
            )
        ).mapNotNull { b -> b.result[HeartRateRecord.BPM_MIN]?.let { de.healthbuddy.app.analysis.DayValue(b.startTime.toLocalDate(), it.toDouble()) } }
    }

    suspend fun readVo2(days: Long = 180): List<de.healthbuddy.app.analysis.DayValue> {
        val g = client.permissionController.getGrantedPermissions()
        if (!has(Vo2MaxRecord::class, g)) return emptyList()
        val zone = ZoneId.systemDefault()
        val end = Instant.now()
        return readAll(Vo2MaxRecord::class, TimeRangeFilter.between(end.minus(Duration.ofDays(days)), end))
            .groupBy { it.time.atZone(zone).toLocalDate() }
            .map { (d, r) -> de.healthbuddy.app.analysis.DayValue(d, r.map { it.vo2MillilitersPerMinuteKilogram }.average()) }
            .sortedBy { it.date }
    }

    private fun offsetNow(): ZoneOffset = ZoneId.systemDefault().rules.getOffset(Instant.now())

    companion object {
        /** Anfang der Kennung von Einträgen aus dem Kochbuch. */
        private const val COOKBOOK = "kochbuch-"
        private const val SALT_PER_SODIUM = 2.5
        /** Wird nur gefragt, wenn man es bei „Deine Daten“ einschaltet. */
        val CYCLE_PERMISSION = HealthPermission.getReadPermission(androidx.health.connect.client.records.MenstruationPeriodRecord::class)
        val PERMISSIONS = setOf(
            HealthPermission.getReadPermission(StepsRecord::class),
            HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
            HealthPermission.getReadPermission(ExerciseSessionRecord::class),
            HealthPermission.getReadPermission(WeightRecord::class),
            HealthPermission.getReadPermission(NutritionRecord::class),
            HealthPermission.getWritePermission(NutritionRecord::class),
            HealthPermission.getWritePermission(ExerciseSessionRecord::class),
            HealthPermission.getWritePermission(ActiveCaloriesBurnedRecord::class),
            HealthPermission.getWritePermission(WeightRecord::class),
        )

        /** Wird mit angefragt, ist aber nicht zwingend (Schlafring). */
        val ANALYSIS_PERMISSIONS = setOf(
            HealthPermission.getReadPermission(SleepSessionRecord::class),
            HealthPermission.getReadPermission(HeartRateRecord::class),
            HealthPermission.getReadPermission(RestingHeartRateRecord::class),
            HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class),
            HealthPermission.getReadPermission(RespiratoryRateRecord::class),
            HealthPermission.getReadPermission(Vo2MaxRecord::class),
        )

        /** Wird mit angefragt, ist aber nicht zwingend (Schlafring, Schlaf- und Sportanalyse, Verlauf älter als 30 Tage). */
        /** Für Trainings ohne aktive kcal (Uhren, die nur Gesamt-kcal schreiben) und für Strecken. */
        val WORKOUT_PERMISSIONS = setOf(
            HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
            HealthPermission.getReadPermission(DistanceRecord::class),
        )
        val OPTIONAL_PERMISSIONS = ANALYSIS_PERMISSIONS + WORKOUT_PERMISSIONS + HealthInventory.READ_PERMISSIONS +
            HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY

        /** Zählt als Krafttraining (ein Tag = eine Einheit). */
        val STRENGTH_TYPES = setOf(
            ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
            ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING,
            ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS,
        )

        /** Zählt als Ausdauer (Minuten pro Woche). */
        val ENDURANCE_TYPES = setOf(
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL,
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY,
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER,
            ExerciseSessionRecord.EXERCISE_TYPE_HIKING,
            ExerciseSessionRecord.EXERCISE_TYPE_WALKING,
            ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE,
            ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL,
            ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING,
            ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE,
            ExerciseSessionRecord.EXERCISE_TYPE_ROWING,
            ExerciseSessionRecord.EXERCISE_TYPE_DANCING,
        )

        /** Sportarten, die man in der App von Hand auswählen kann. */
        val WORKOUT_TYPES = listOf(
            ExerciseSessionRecord.EXERCISE_TYPE_WALKING,
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
            ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
            ExerciseSessionRecord.EXERCISE_TYPE_HIKING,
            ExerciseSessionRecord.EXERCISE_TYPE_YOGA,
            ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT,
        )

        fun exerciseName(type: Int): String = de.healthbuddy.app.sport.SportCatalog.name(type)

        fun mealName(type: Int): String = when (type) {
            MealType.MEAL_TYPE_BREAKFAST -> "Frühstück"
            MealType.MEAL_TYPE_LUNCH -> "Mittagessen"
            MealType.MEAL_TYPE_DINNER -> "Abendessen"
            MealType.MEAL_TYPE_SNACK -> "Snack"
            else -> "Essen"
        }

        fun guessMealType(hour: Int = java.time.LocalTime.now().hour): Int = when (hour) {
            in 4..10 -> MealType.MEAL_TYPE_BREAKFAST
            in 11..14 -> MealType.MEAL_TYPE_LUNCH
            in 17..21 -> MealType.MEAL_TYPE_DINNER
            else -> MealType.MEAL_TYPE_SNACK
        }
    }
}
