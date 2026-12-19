package de.healthbuddy.app

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.MealType
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Mass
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
)

data class WeightPoint(val time: Instant, val kg: Double)

data class DayTotals(val date: LocalDate, val eatenKcal: Double, val activeKcal: Double, val steps: Long, val proteinG: Double = 0.0)

/**
 * Alles, was mit Health Connect zu tun hat.
 * Tracker-Daten (z. B. von der Zepp-App der Amazfit-Uhr) werden gelesen,
 * eigene Einträge (Essen, Sport, Gewicht) werden nach Health Connect geschrieben.
 */
class HealthConnectManager(private val context: Context) {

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
            // aktive kcal im Zeitraum des Trainings; aggregate entfernt Doppelte aus mehreren Apps
            .map { w -> w.copy(kcal = activeKcal(w.start, w.end)) }
        // Gutschrift nur für den Teil, der heute liegt
        val mergedKcal = try {
            mergeIntervals(workouts.map { maxOf(it.start, start) to minOf(it.end, end) })
                .sumOf { activeKcalStrict(it.first, it.second) }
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
            activeBurnedKcal = agg[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories ?: 0.0,
            foods = foods,
            workouts = workouts,
            mergedWorkoutKcal = mergedKcal,
        )
    }

    /** Liest alle Seiten (Health Connect liefert höchstens 1000 Einträge pro Abfrage). */
    private suspend fun <T : androidx.health.connect.client.records.Record> readAll(
        type: kotlin.reflect.KClass<T>,
        range: TimeRangeFilter,
    ): List<T> {
        val out = mutableListOf<T>()
        var token: String? = null
        do {
            val r = client.readRecords(ReadRecordsRequest(type, range, pageToken = token))
            out += r.records
            token = r.pageToken
        } while (token != null)
        return out
    }

    /** Aktive kcal in einem Zeitfenster, über alle Apps ohne Doppelte (Health-Connect-Priorität). */
    private suspend fun activeKcalStrict(from: Instant, to: Instant): Double =
        if (!to.isAfter(from)) 0.0
        else client.aggregate(
            AggregateRequest(setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL), TimeRangeFilter.between(from, to)),
        )[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories ?: 0.0

    /** Wie [activeKcalStrict], aber ein Lesefehler zählt als 0 (nur für die Anzeige). */
    private suspend fun activeKcal(from: Instant, to: Instant): Double =
        try {
            activeKcalStrict(from, to)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e // abgebrochen: nicht als 0 kcal werten
        } catch (e: Exception) {
            0.0
        }

    private fun sleepMinutesOf(sessions: List<SleepSessionRecord>): Long =
        mergeIntervals(sessions.map { it.startTime to it.endTime }).sumOf { Duration.between(it.first, it.second).toMinutes() }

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
            .mapValues { (_, w) -> w.sumOf { activeKcalStrict(it.first, it.second) } }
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
    ) {
        val now = time
        val offset = ZoneId.systemDefault().rules.getOffset(time)
        client.insertRecords(
            listOf(
                NutritionRecord(
                    startTime = now.minusSeconds(60),
                    startZoneOffset = offset,
                    endTime = now,
                    endZoneOffset = offset,
                    metadata = Metadata.manualEntry(),
                    name = name,
                    energy = Energy.kilocalories(kcal),
                    protein = proteinG?.takeIf { it > 0 }?.let { Mass.grams(it) },
                    totalCarbohydrate = carbsG?.takeIf { it > 0 }?.let { Mass.grams(it) },
                    totalFat = fatG?.takeIf { it > 0 }?.let { Mass.grams(it) },
                    mealType = mealType,
                )
            )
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

    private fun offsetNow(): ZoneOffset = ZoneId.systemDefault().rules.getOffset(Instant.now())

    companion object {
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
        val OPTIONAL_PERMISSIONS = setOf(
            HealthPermission.getReadPermission(SleepSessionRecord::class),
        )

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

        fun exerciseName(type: Int): String = when (type) {
            ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Gehen"
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING -> "Laufen"
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING -> "Radfahren"
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL -> "Schwimmen"
            ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING -> "Krafttraining"
            ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "Wandern"
            ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> "Yoga"
            else -> "Training"
        }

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
