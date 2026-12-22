package de.healthbuddy.app.sport

import kotlin.math.roundToInt

/** Schwimmlage mit MET-Werten (Freizeit, Training) aus dem Compendium 2024 (Codes 18230–18270). */
enum class Stroke(val label: String, val emoji: String, val easy: Double, val hard: Double) {
    CRAWL("Kraul", "🏊", 5.8, 9.8),
    BREAST("Brust", "🐸", 5.3, 10.3),
    BACK("Rücken", "🔙", 4.8, 9.5),
    FLY("Delfin", "🦋", 13.8, 13.8),
}

/**
 * Was man über ein Training genauer weiß. Alles optional: ohne Angaben zählt nur das Gefühl
 * (locker, mittel, hart).
 */
data class SportDetail(
    val speedKmh: Double? = null,
    val inclinePct: Double? = null,
    val watts: Int? = null,
    val distanceKm: Double? = null,
    val stroke: Stroke? = null,
) {
    val isEmpty get() = speedKmh == null && inclinePct == null && watts == null && distanceKm == null && stroke == null
}

/** Ergebnis: aktive kcal (über Ruhe), MET und woher die Zahl kommt. */
data class Burn(val activeKcal: Double, val met: Double, val method: String)

/** Welche genaueren Angaben zu einer Sportart passen. */
enum class DetailKind { TREADMILL, RUN_WALK, BIKE, ERGO, ROW, SWIM, NONE }

/**
 * Energieverbrauch beim Sport, wissenschaftlich belegt:
 *  - Gehen und Laufen nach Tempo und Steigung: ACSM-Gleichungen (ACSM's Guidelines, 11. Aufl.),
 *    draußen +1 % Steigung für den Luftwiderstand (Jones & Doust 1996).
 *  - Ergometer nach Watt: ACSM-Gleichung fürs Beinergometer.
 *  - Rudergerät nach Watt: Concept2-Formel.
 *  - Radfahren nach Tempo, Schwimmen nach Lage und Tempo, alles andere: MET aus dem
 *    Compendium of Physical Activities 2024 (Herrmann et al.).
 * Aktive kcal = Gesamtverbrauch − eigener Ruheumsatz (Mifflin-St Jeor, sonst 1 MET).
 */
object EnergyCost {

    fun kind(sport: Sport): DetailKind = when (sport.key) {
        "laufband" -> DetailKind.TREADMILL
        "laufen", "gehen", "wandern" -> DetailKind.RUN_WALK
        "rad" -> DetailKind.BIKE
        "ergometer" -> DetailKind.ERGO
        "rudergeraet" -> DetailKind.ROW
        "schwimmen", "freiwasser" -> DetailKind.SWIM
        else -> DetailKind.NONE
    }

    /** Ruheumsatz in kcal pro Minute: eigener Wert oder 1 MET (3,5 ml O₂/kg/min). */
    private fun restPerMin(weightKg: Double, restKcalPerDay: Double?) =
        restKcalPerDay?.takeIf { it > 500 }?.div(1440.0) ?: (3.5 * weightKg / 200.0)

    /** Gesamtverbrauch in kcal/min aus MET (Compendium: MET × 3,5 × kg / 200). */
    private fun grossFromMet(met: Double, kg: Double) = met * 3.5 * kg / 200.0

    /** Gesamtverbrauch in kcal/min aus Sauerstoff in ml/kg/min (5 kcal pro Liter O₂). */
    private fun grossFromVo2(vo2: Double, kg: Double) = vo2 * kg * 5.0 / 1000.0

    /** ACSM: Gehen bis 6,5 km/h, darüber Laufen. Ergebnis in ml O₂/kg/min. */
    fun vo2WalkRun(speedKmh: Double, gradePct: Double): Double {
        val v = speedKmh * 1000.0 / 60.0  // m/min
        val g = (gradePct / 100.0).coerceIn(0.0, 0.4)
        return if (speedKmh <= 6.5) 0.1 * v + 1.8 * v * g + 3.5
        else 0.2 * v + 0.9 * v * g + 3.5
    }

    /** ACSM Beinergometer: VO₂ = 1,8 × Arbeit(kg·m/min) / kg + 7. */
    fun vo2Ergometer(watts: Int, kg: Double) = 1.8 * watts * 6.12 / kg + 7.0

    /** Compendium 2024, Radfahren nach Tempo (Codes 01010–01066). */
    fun metBike(kmh: Double) = when {
        kmh < 16 -> 4.0
        kmh < 19 -> 6.8
        kmh < 22 -> 8.0
        kmh < 25.5 -> 10.0
        kmh < 30.5 -> 12.0
        kmh < 32 -> 14.0
        else -> 15.8
    }

    /** Compendium 2024, Kraul nach Tempo (18292, 18290, 18280, 18294), in m/min. */
    fun metCrawl(mPerMin: Double) = when {
        mPerMin < 30 -> 5.8
        mPerMin < 46 -> 5.8 + (mPerMin - 30) / 16.0 * (8.0 - 5.8)
        mPerMin < 69 -> 8.0 + (mPerMin - 46) / 23.0 * (10.5 - 8.0)
        mPerMin < 82 -> 10.5 + (mPerMin - 69) / 13.0 * (14.5 - 10.5)
        else -> 14.5
    }

    private fun metSwim(stroke: Stroke, intensity: Intensity, mPerMin: Double?): Double {
        if (stroke == Stroke.CRAWL && mPerMin != null) return metCrawl(mPerMin)
        // andere Lagen: zügiges Tempo (ab ~45 m/min) zählt als Training
        if (mPerMin != null) return if (mPerMin >= 45) stroke.hard else stroke.easy
        return when (intensity) {
            Intensity.EASY -> stroke.easy
            Intensity.MEDIUM -> (stroke.easy + stroke.hard) / 2
            Intensity.HARD -> stroke.hard
        }
    }

    /** Tempo in km/h aus Angabe oder aus Strecke und Dauer. */
    fun speed(detail: SportDetail, minutes: Long): Double? =
        detail.speedKmh ?: detail.distanceKm?.takeIf { minutes > 0 && it > 0 }?.let { it / (minutes / 60.0) }

    fun estimate(
        sport: Sport,
        intensity: Intensity,
        minutes: Long,
        weightKg: Double,
        detail: SportDetail = SportDetail(),
        restKcalPerDay: Double? = null,
    ): Burn {
        val kg = weightKg.coerceAtLeast(20.0)
        val rest = restPerMin(kg, restKcalPerDay)
        val metUnit = grossFromMet(1.0, kg)
        val speed = speed(detail, minutes)
        var method = "Compendium 2024, Gefühl „${intensity.label}“"
        val gross: Double = when (kind(sport)) {
            DetailKind.TREADMILL, DetailKind.RUN_WALK -> if (speed != null && speed in 2.0..30.0) {
                val outdoor = kind(sport) == DetailKind.RUN_WALK
                var grade = detail.inclinePct ?: 0.0
                if (outdoor && speed > 6.5) grade += 1.0
                var vo2 = vo2WalkRun(speed, grade)
                // Wandern: unebener Weg kostet ~20 % mehr (Pandolf-Geländefaktor 1,2)
                if (sport.key == "wandern") vo2 = 3.5 + (vo2 - 3.5) * 1.2
                method = "ACSM-Formel: ${fmt(speed)} km/h" + (detail.inclinePct?.takeIf { it > 0 }?.let { ", ${fmt(it)} % Steigung" } ?: "")
                grossFromVo2(vo2, kg)
            } else grossFromMet(sport.met(intensity), kg)
            DetailKind.BIKE, DetailKind.ERGO -> when {
                detail.watts != null && detail.watts in 10..600 -> {
                    method = "ACSM-Formel: ${detail.watts} Watt"
                    grossFromVo2(vo2Ergometer(detail.watts, kg), kg)
                }
                speed != null && speed in 5.0..60.0 && kind(sport) == DetailKind.BIKE -> {
                    method = "Compendium 2024: ${fmt(speed)} km/h"
                    grossFromMet(metBike(speed), kg)
                }
                else -> grossFromMet(sport.met(intensity), kg)
            }
            DetailKind.ROW -> if (detail.watts != null && detail.watts in 10..600) {
                method = "Concept2-Formel: ${detail.watts} Watt"
                (3.44 * detail.watts + 300.0) / 60.0  // kcal/h → kcal/min, inkl. Ruhe
            } else grossFromMet(sport.met(intensity), kg)
            DetailKind.SWIM -> {
                val mPerMin = detail.distanceKm?.takeIf { minutes > 0 }?.let { it * 1000.0 / minutes }
                val stroke = detail.stroke ?: Stroke.CRAWL
                if (detail.stroke != null || mPerMin != null) {
                    method = "Compendium 2024: ${stroke.label}" + (mPerMin?.let { ", ${(it * 100 / 100).roundToInt()} m/min" } ?: ", ${intensity.label}")
                }
                grossFromMet(metSwim(stroke, intensity, mPerMin), kg)
            }
            DetailKind.NONE -> grossFromMet(sport.met(intensity), kg)
        }
        val active = ((gross - rest) * minutes).coerceAtLeast(0.0)
        return Burn(active, gross / metUnit, method)
    }

    private fun fmt(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else String.format(java.util.Locale.GERMANY, "%.1f", d)
}
