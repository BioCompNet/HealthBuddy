package de.healthbuddy.app.goal

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Bedarfsrechnung nach dem Stand der Ernährungswissenschaft:
 * - Grundumsatz nach Mifflin-St Jeor (mit Körperfett: Katch-McArdle)
 * - Alltag als PAL-Faktor ohne Sport (DGE-Stufen)
 * - Sport wird NICHT im PAL gezählt, sondern an Trainingstagen anteilig
 *   aus den gemessenen Werten der Uhr gutgeschrieben (Standard 50 %), damit
 *   nichts doppelt zählt und Überschätzungen der Uhr abgefedert werden.
 * - Abnehmen höchstens 1 % des Körpergewichts pro Woche, nie unter den Grundumsatz
 *   und nie unter 1.500 kcal (Männer) bzw. 1.200 kcal (Frauen).
 * - Zunehmen langsam (+0,1 bis +0,25 kg pro Woche) mit Krafttraining.
 */
enum class Sex(val label: String) { MALE("Männlich"), FEMALE("Weiblich") }

enum class GoalDirection(val label: String, val icon: String) {
    LOSE("Abnehmen", "⬇️"), HOLD("Halten", "⏸️"), GAIN("Zunehmen", "⬆️"),
}

/** Alltag ohne Sport, PAL-Werte angelehnt an die DGE. */
enum class DailyActivity(val pal: Double, val icon: String, val label: String, val example: String) {
    LOW(1.3, "🛋️", "Kaum Bewegung", "fast nur sitzen oder liegen"),
    SITTING(1.45, "💻", "Überwiegend sitzend", "Büro, wenig Wege zu Fuß"),
    MIXED(1.65, "🚶", "Sitzen, gehen, stehen", "z. B. Labor, Lehre, Verkauf"),
    HEAVY(1.85, "🔨", "Körperlich anstrengend", "Handwerk, Pflege, Bau"),
}

data class PlanInput(
    val sex: Sex,
    val age: Int,
    val heightCm: Double,
    val weightKg: Double,
    val bodyFatPct: Double? = null,
    val activity: DailyActivity = DailyActivity.SITTING,
    val sportSessionsPerWeek: Int = 0,
    val sportMinutes: Int = 45,
    val direction: GoalDirection = GoalDirection.LOSE,
    val targetKg: Double = weightKg,
    /** Gewünschtes Tempo in kg pro Woche (immer positiv). */
    val paceKgPerWeek: Double = 0.5,
    /** Schwangerschaft, Stillzeit oder Essstörung: kein Defizit, ärztlich begleiten. */
    val medicalCaution: Boolean = false,
    /** Abnehmspritze (GLP-1): Eiweiß und Krafttraining besonders wichtig. */
    val glp1: Boolean = false,
    /** Essstörung jetzt oder früher: kein Defizit, Begleitung empfehlen. */
    val eatingDisorder: Boolean = false,
    /** Krafttrainings pro Woche (geplant). */
    val strengthPerWeek: Int = 2,
)

data class EnergyPlan(
    val bmr: Int,
    /** Bedarf an einem Tag ohne Sport (Grundumsatz × PAL). */
    val dailyNoSport: Int,
    /** Durchschnittlicher Bedarf mit dem angegebenen Sport (nur zur Info). */
    val averageWithSport: Int,
    /** Tägliche Änderung durch das Ziel (negativ = Defizit). */
    val adjustment: Int,
    /** Tagesziel an einem Tag ohne Sport. */
    val targetKcal: Int,
    val floorKcal: Int,
    val proteinG: Int,
    val direction: GoalDirection,
    val paceKgPerWeek: Double,
    val weeksToGoal: Int?,
    val usedKatch: Boolean,
    /** Hinweise für den Nutzer (Sicherheit, Anpassungen). */
    val notes: List<String>,
)

sealed interface PlanResult {
    data class Ok(val plan: EnergyPlan) : PlanResult
    data class Blocked(val reason: String) : PlanResult
}

object EnergyCalc {
    /** kcal je kg Körpergewicht (Mischgewebe), Näherung für die Tempo-Rechnung. */
    const val KCAL_PER_KG = 7700.0

    /** Erlaubte Tempo-Stufen in kg pro Woche. */
    val LOSE_PACES = listOf(0.25, 0.5, 0.75, 1.0)
    val GAIN_PACES = listOf(0.1, 0.25)

    fun bmi(weightKg: Double, heightCm: Double) = weightKg / ((heightCm / 100) * (heightCm / 100))

    fun mifflin(sex: Sex, age: Int, heightCm: Double, weightKg: Double): Double =
        10 * weightKg + 6.25 * heightCm - 5 * age + if (sex == Sex.MALE) 5 else -161

    fun katch(weightKg: Double, bodyFatPct: Double): Double = 370 + 21.6 * weightKg * (1 - bodyFatPct / 100)

    /** Grobe Sport-kcal pro Tag im Wochenschnitt (MET ~6 minus Ruhe ~1 → 5 kcal/kg/h). */
    fun sportPerDay(weightKg: Double, sessions: Int, minutes: Int): Double = 5.0 * weightKg * (sessions * minutes / 60.0) / 7.0

    fun minimumKcal(sex: Sex) = if (sex == Sex.MALE) 1500 else 1200

    /** Höchstes erlaubtes Abnehm-Tempo: 1 % des Körpergewichts pro Woche. */
    fun maxLosePace(weightKg: Double) = weightKg * 0.01

    /**
     * Energiebedarf für 3- bis 18-Jährige nach den Dietary Reference Intakes for Energy der
     * National Academies (NASEM 2023), inklusive Energie für das Wachstum. Aktivitätsstufen:
     * inaktiv, wenig aktiv, aktiv, sehr aktiv.
     */
    fun eerYouth(sex: Sex, age: Int, heightCm: Double, weightKg: Double, activity: DailyActivity): Double {
        val male = sex == Sex.MALE
        val c = if (male) when (age) { in 0..3 -> 20; in 4..8 -> 15; in 9..13 -> 25; else -> 20 }
        else when (age) { in 0..8 -> 15; in 9..13 -> 30; else -> 20 }
        return if (male) when (activity) {
            DailyActivity.LOW -> -447.51 + 3.68 * age + 13.01 * heightCm + 13.15 * weightKg
            DailyActivity.SITTING -> 19.12 + 3.68 * age + 8.62 * heightCm + 20.28 * weightKg
            DailyActivity.MIXED -> -388.19 + 3.68 * age + 12.66 * heightCm + 20.46 * weightKg
            DailyActivity.HEAVY -> -671.75 + 3.68 * age + 15.38 * heightCm + 23.25 * weightKg
        } + c else when (activity) {
            DailyActivity.LOW -> 55.59 - 22.25 * age + 8.43 * heightCm + 17.07 * weightKg
            DailyActivity.SITTING -> -297.54 - 22.25 * age + 12.77 * heightCm + 14.73 * weightKg
            DailyActivity.MIXED -> -189.55 - 22.25 * age + 11.74 * heightCm + 18.34 * weightKg
            DailyActivity.HEAVY -> -709.59 - 22.25 * age + 18.22 * heightCm + 14.25 * weightKg
        } + c
    }

    /** Grundumsatz 10–17 Jahre nach Schofield (1985), nur zur Info. */
    fun schofieldYouth(sex: Sex, weightKg: Double) = if (sex == Sex.MALE) 17.686 * weightKg + 658.2 else 13.384 * weightKg + 692.6

    /**
     * Jugendliche (10–17): Sie wachsen noch. Leitlinien (AWMF S3 Adipositas im Kindes- und
     * Jugendalter, AAP 2023) raten von Diäten mit Kaloriendefizit ohne ärztliche Begleitung ab;
     * Ziel ist, das Gewicht zu halten, während man in die Länge wächst. Deshalb kein Defizit,
     * beim Zunehmen nur ein kleiner Zuschlag.
     */
    private fun computeYouth(i: PlanInput): PlanResult {
        if (i.heightCm !in 120.0..210.0 || i.weightKg !in 25.0..200.0) return PlanResult.Blocked("Bitte prüf Größe und Gewicht.")
        val notes = mutableListOf<String>()
        val daily = eerYouth(i.sex, i.age, i.heightCm, i.weightKg, i.activity)
        var direction = i.direction
        if (direction == GoalDirection.LOSE) {
            direction = GoalDirection.HOLD
            notes += "Du wächst noch. Statt abzunehmen ist das Ziel, dein Gewicht zu halten, während du größer wirst. So wird dein Körper ganz von allein schlanker. Abnehmen bitte nur mit Kinderarzt oder Kinderärztin."
        }
        val adjustment = if (direction == GoalDirection.GAIN) (daily * 0.1).coerceAtMost(250.0) else 0.0
        if (direction == GoalDirection.GAIN) notes += "Zunehmen am besten mit regelmäßigen Mahlzeiten, Snacks dazwischen und Sport. Sprich bei Untergewicht bitte mit deinem Kinderarzt oder deiner Kinderärztin."
        if (i.eatingDisorder || i.medicalCaution) notes += "Bitte nutze die App nur zusammen mit deiner Ärztin, deinem Arzt oder einer Beratungsstelle."
        notes += "Tipp: Im Modus „Ohne Zahlen“ siehst du nur grün, orange oder rot statt Kalorien."
        val withSport = daily + sportPerDay(i.weightKg, i.sportSessionsPerWeek, i.sportMinutes)
        return PlanResult.Ok(
            EnergyPlan(
                bmr = schofieldYouth(i.sex, i.weightKg).roundToInt(),
                dailyNoSport = round10(daily),
                averageWithSport = round10(withSport),
                adjustment = round10(adjustment),
                targetKcal = round10(daily + adjustment),
                floorKcal = round10(daily),
                // DGE: Jugendliche ca. 0,9 g pro kg; mit Sport etwas mehr
                proteinG = (i.weightKg * if (i.sportSessionsPerWeek > 0) 1.2 else 1.0).roundToInt(),
                direction = direction,
                paceKgPerWeek = 0.0,
                weeksToGoal = null,
                usedKatch = false,
                notes = notes,
            ),
        )
    }

    fun compute(i: PlanInput): PlanResult {
        if (i.age < 10) return PlanResult.Blocked(
            "Für Kinder unter 10 Jahren rechnet die App keinen Bedarf. Bitte frag deinen Kinderarzt oder deine Kinderärztin.",
        )
        if (i.age < 18) return computeYouth(i)
        if (i.heightCm !in 120.0..230.0 || i.weightKg !in 30.0..350.0 || i.age > 110) return PlanResult.Blocked(
            "Bitte prüf Alter, Größe und Gewicht.",
        )
        val bmi = bmi(i.weightKg, i.heightCm)
        if (i.direction == GoalDirection.LOSE && bmi < 18.5) return PlanResult.Blocked(
            "Mit einem BMI unter 18,5 ist Abnehmen nicht gesund. Wähl „Halten“ oder „Zunehmen“.",
        )
        if (i.direction == GoalDirection.LOSE && i.targetKg > 0 && i.targetKg < i.weightKg && bmi(i.targetKg, i.heightCm) < 18.5) return PlanResult.Blocked(
            "Dieses Zielgewicht läge unter BMI 18,5. Bitte wähl ein höheres Ziel.",
        )
        val notes = mutableListOf<String>()
        var direction = i.direction
        if ((i.medicalCaution || i.eatingDisorder) && direction == GoalDirection.LOSE) {
            direction = GoalDirection.HOLD
            notes += "Ich rechne ohne Defizit. Abnehmen bitte nur mit ärztlicher Begleitung."
        }
        if (i.eatingDisorder) {
            notes += "Bei einer Essstörung kann Kalorienzählen schaden. Sprich bitte mit deiner Ärztin, deinem Arzt oder einer Beratungsstelle, bevor du die App so nutzt."
        }

        val katch = i.bodyFatPct?.takeIf { it in 3.0..70.0 }
        val bmr = katch?.let { katch(i.weightKg, it) } ?: mifflin(i.sex, i.age, i.heightCm, i.weightKg)
        val daily = bmr * i.activity.pal
        val withSport = daily + sportPerDay(i.weightKg, i.sportSessionsPerWeek, i.sportMinutes)

        var pace = when (direction) {
            GoalDirection.LOSE -> i.paceKgPerWeek.coerceIn(0.1, 1.0)
            GoalDirection.GAIN -> i.paceKgPerWeek.coerceIn(0.05, 0.25)
            GoalDirection.HOLD -> 0.0
        }
        if (direction == GoalDirection.LOSE && pace > maxLosePace(i.weightKg)) {
            pace = maxLosePace(i.weightKg)
            notes += "Tempo auf 1 % deines Gewichts pro Woche begrenzt (" + de1(pace) + " kg), damit Muskeln erhalten bleiben."
        }
        var adjustment = when (direction) {
            GoalDirection.LOSE -> -pace * KCAL_PER_KG / 7
            GoalDirection.GAIN -> (pace * KCAL_PER_KG / 7).coerceAtMost(300.0)
            GoalDirection.HOLD -> 0.0
        }
        val floor = maxOf(bmr, minimumKcal(i.sex).toDouble())
        if (direction == GoalDirection.LOSE && daily <= floor + 50) {
            // Bedarf liegt schon an der Untergrenze: kein sicheres Defizit möglich
            direction = GoalDirection.HOLD
            pace = 0.0
            adjustment = 0.0
            notes += "Dein Bedarf liegt schon nahe an der Untergrenze (${floor.roundToInt()} kcal). Ein Defizit über das Essen wäre nicht gesund; mehr Bewegung ist hier der bessere Weg."
        }
        var target = daily + adjustment
        if (direction == GoalDirection.LOSE && target < floor) {
            target = floor
            adjustment = target - daily
            pace = (-adjustment * 7 / KCAL_PER_KG).coerceAtLeast(0.0)
            notes += "Dein Tagesziel geht nicht unter ${floor.roundToInt()} kcal. Dafür dauert es etwas länger."
        }
        val proteinBase = when (direction) {
            // bei Übergewicht auf das Zielgewicht beziehen, sonst überschätzt
            // bei starkem Übergewicht höchstens das Gewicht bei BMI 25 (sonst überschätzt)
            GoalDirection.LOSE -> minOf(if (i.targetKg in 35.0..i.weightKg) i.targetKg else i.weightKg, referenceWeight(i.heightCm))
            // Halten: bei Übergewicht auf ein Referenzgewicht (BMI 25) beziehen
            GoalDirection.HOLD -> minOf(i.weightKg, referenceWeight(i.heightCm))
            GoalDirection.GAIN -> i.weightKg
        }
        val proteinPerKg = when (direction) {
            GoalDirection.HOLD -> 1.6
            else -> 1.8
        } + if (i.glp1) 0.2 else 0.0
        if (i.glp1) notes += "Mit Abnehmspritze gehen leicht Muskeln verloren: Eiweiß und Krafttraining haben Vorrang."
        if (i.strengthPerWeek == 0 && direction != GoalDirection.HOLD) {
            notes += "Tipp: 2× Krafttraining pro Woche sorgt dafür, dass " +
                (if (direction == GoalDirection.LOSE) "du Fett statt Muskeln verlierst." else "du Muskeln statt Fett aufbaust.")
        }
        if (direction == GoalDirection.GAIN) notes += "Zunehmen klappt mit Krafttraining am besten, sonst wird es vor allem Fett."

        val weeks = when {
            direction == GoalDirection.HOLD || pace <= 0 -> null
            direction == GoalDirection.LOSE && i.targetKg >= i.weightKg -> null
            direction == GoalDirection.GAIN && i.targetKg <= i.weightKg -> null
            else -> ceil(abs(i.weightKg - i.targetKg) / pace).toInt()
        }
        return PlanResult.Ok(
            EnergyPlan(
                bmr = bmr.roundToInt(),
                dailyNoSport = round10(daily),
                averageWithSport = round10(withSport),
                adjustment = round10(adjustment),
                targetKcal = round10(target),
                floorKcal = floor.roundToInt(),
                proteinG = (proteinBase * proteinPerKg).roundToInt(),
                direction = direction,
                paceKgPerWeek = pace,
                weeksToGoal = weeks,
                usedKatch = katch != null,
                notes = notes,
            ),
        )
    }

    /** Gewicht bei BMI 25 für diese Größe. */
    fun referenceWeight(heightCm: Double) = 25.0 * (heightCm / 100) * (heightCm / 100)

    private fun round10(v: Double) = (v / 10).roundToInt() * 10
    private fun de1(v: Double) = String.format(java.util.Locale.GERMANY, "%.2f", v).trimEnd('0').trimEnd(',')
}

/**
 * Geglätteter Gewichtstrend (exponentiell, wie eine "Waage ohne Wasser-Schwankungen").
 * Gibt pro Messung den Trendwert zurück.
 */
fun ewmaTrend(points: List<Pair<java.time.LocalDate, Double>>, halfLifeDays: Double = 7.0): List<Pair<java.time.LocalDate, Double>> {
    if (points.isEmpty()) return emptyList()
    // mehrere Wiegungen am selben Tag = ein Tageswert
    val sorted = points.groupBy { it.first }.map { (d, l) -> d to l.map { it.second }.average() }.sortedBy { it.first }
    var trend = sorted.first().second
    var last = sorted.first().first
    val out = mutableListOf(last to trend)
    for ((d, kg) in sorted.drop(1)) {
        val days = java.time.temporal.ChronoUnit.DAYS.between(last, d).coerceAtLeast(0).toDouble()
        // Gewicht der neuen Messung wächst mit dem Abstand, maximal 1
        val alpha = 1 - Math.pow(0.5, (days.coerceAtLeast(1.0)) / halfLifeDays)
        trend += alpha * (kg - trend)
        last = d
        out += d to trend
    }
    return out
}

/** Trend in kg pro Woche über die letzten [days] Tage, null bei zu wenig Daten. */
fun trendPerWeek(points: List<Pair<java.time.LocalDate, Double>>, days: Long = 28, today: java.time.LocalDate = java.time.LocalDate.now()): Double? {
    val t = ewmaTrend(points)
    val from = today.minusDays(days)
    val window = t.filter { !it.first.isBefore(from) }
    if (window.size < 3) return null
    val span = java.time.temporal.ChronoUnit.DAYS.between(window.first().first, window.last().first)
    if (span < 7) return null
    return (window.last().second - window.first().second) / span * 7
}

/** Steigung (kg pro Tag) der Ausgleichsgeraden durch die Punkte, null bei zu wenig Spannweite. */
fun slopePerDay(points: List<Pair<java.time.LocalDate, Double>>): Double? {
    if (points.size < 2) return null
    val x0 = points.minOf { it.first }
    val xs = points.map { java.time.temporal.ChronoUnit.DAYS.between(x0, it.first).toDouble() }
    val ys = points.map { it.second }
    val mx = xs.average()
    val my = ys.average()
    val sxx = xs.sumOf { (it - mx) * (it - mx) }
    if (sxx < 1e-9 || xs.max() - xs.min() < 7) return null
    return xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) } / sxx
}

data class Adjustment(val oldKcal: Int, val newKcal: Int, val observedTdee: Int, val reason: String)

/**
 * Nachjustieren alle 2 Wochen (adaptiver Bedarf): vergleicht, was gegessen wurde, mit dem
 * geglätteten Gewichtstrend der letzten 3 Wochen. Ändert höchstens ±150 kcal pro Schritt
 * und nur, wenn an mindestens 70 % der Tage eingetragen und mindestens 8-mal gewogen wurde.
 */
object AdaptiveTdee {
    const val WINDOW_DAYS = 21
    const val MAX_STEP = 150
    const val MIN_LOGGED_SHARE = 0.7
    const val MIN_WEIGHINGS = 8
    /** Tage unter diesem Anteil des Ziels gelten als unvollständig eingetragen. */
    const val COMPLETE_SHARE = 0.6

    /**
     * [creditByDay] = an Trainingstagen gutgeschriebene kcal. Sie stecken in der gegessenen Menge
     * und damit im gemessenen Bedarf, werden aber an Trainingstagen extra dazugegeben. Darum
     * werden sie abgezogen, bevor daraus das Ziel für Tage ohne Sport wird.
     */
    fun evaluate(
        intakeByDay: Map<java.time.LocalDate, Double>,
        weights: List<Pair<java.time.LocalDate, Double>>,
        currentTarget: Int,
        plannedAdjustment: Int,
        floorKcal: Int,
        today: java.time.LocalDate = java.time.LocalDate.now(),
        creditByDay: Map<java.time.LocalDate, Double> = emptyMap(),
    ): Adjustment? {
        val from = today.minusDays(WINDOW_DAYS.toLong())
        val days = (1..WINDOW_DAYS).map { today.minusDays(it.toLong()) }
        val complete = days.filter { d -> (intakeByDay[d] ?: 0.0) >= currentTarget * COMPLETE_SHARE }
        val logged = complete.map { intakeByDay.getValue(it) }
        if (logged.size < WINDOW_DAYS * MIN_LOGGED_SHARE) return null
        val avgCredit = days.sumOf { creditByDay[it] ?: 0.0 } / days.size
        // eine Wiegung pro Tag (Mittelwert), langer Vorlauf für den Trend
        val w = weights.filter { !it.first.isBefore(from.minusDays(28)) }
            .groupBy { it.first }.map { (d, l) -> d to l.map { it.second }.average() }
        if (w.count { !it.first.isBefore(from) } < MIN_WEIGHINGS) return null
        // Steigung per Ausgleichsgerade über die Tageswerte im Fenster: ohne die Verzögerung eines
        // geglätteten Trends (der sonst bei wenig Vorlauf das Tempo unterschätzt)
        val inWindow = w.filter { !it.first.isBefore(from) }
        val changePerDay = slopePerDay(inWindow) ?: return null
        val avgIntake = logged.average()
        val tdee = avgIntake - changePerDay * EnergyCalc.KCAL_PER_KG
        val ideal = tdee - avgCredit + plannedAdjustment
        val step = (ideal - currentTarget).coerceIn(-MAX_STEP.toDouble(), MAX_STEP.toDouble())
        val next = (((currentTarget + step) / 10).roundToInt() * 10).coerceAtLeast(floorKcal)
        if (abs(next - currentTarget) < 30) return null
        val reason = String.format(
            java.util.Locale.GERMANY,
            "In 3 Wochen hast du im Schnitt %,.0f kcal gegessen und dein Trend lag bei %+.2f kg pro Woche. Dein echter Bedarf liegt damit bei etwa %,.0f kcal.",
            avgIntake, changePerDay * 7, tdee,
        )
        return Adjustment(currentTarget, next, tdee.roundToInt(), reason)
    }
}
