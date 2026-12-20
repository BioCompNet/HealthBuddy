package de.healthbuddy.app.analysis

import java.time.LocalDate
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class Light(val word: String, val emoji: String) { GREEN("Grün", "🟢"), YELLOW("Gelb", "🟡"), RED("Rot", "🔴") }

/** Ein Baustein der Erholung: heutiger Wert, dein Normalbereich, 0–100 Punkte. */
data class ReadinessFactor(
    val emoji: String,
    val label: String,
    val value: String,
    val normal: String?,
    val note: String,
    val score: Int?,
)

data class Readiness(
    val date: LocalDate,
    val score: Int,
    val light: Light,
    val title: String,
    val advice: String,
    val factors: List<ReadinessFactor>,
    /** Werte der letzten Tage (älteste zuerst), für den Verlauf. */
    val history: List<Pair<LocalDate, Int>> = emptyList(),
    val sickHint: Boolean = false,
)

/**
 * Erholungs-Ampel am Morgen, aus deinen eigenen Normalwerten:
 * - HRV (rMSSD) als ln-Wert gegen Mittel und Streuung der letzten 30 Nächte (Plews et al. 2012,
 *   Kiviniemi et al. 2007: Training nach HRV; Werte unter dem Normalbereich = weniger erholt),
 * - Ruhepuls gegen den 30-Tage-Schnitt (+5 Schläge und mehr gilt als Warnzeichen für Stress/Infekt),
 * - Schlafdauer gegen dein Schlafziel,
 * - Trainingslast gestern gegen deinen Schnitt (akut zu chronisch, Gabbett 2016).
 * Gewichte 40/25/25/10; fehlt ein Baustein, zählen die anderen anteilig mehr.
 */
object ReadinessAnalysis {

    private fun mean(xs: List<Double>) = xs.average()
    private fun sd(xs: List<Double>): Double {
        val m = mean(xs)
        return sqrt(xs.sumOf { (it - m) * (it - m) } / (xs.size - 1).coerceAtLeast(1))
    }

    private fun clamp(v: Double) = v.coerceIn(0.0, 100.0)

    fun compute(
        nights: List<SleepNight>,
        resting: List<DayValue>,
        loadByDay: Map<LocalDate, Double>,
        sleepGoalH: Double,
        today: LocalDate,
        withHistory: Boolean = true,
    ): Readiness? {
        val night = nights.firstOrNull { it.date == today }
        val before = nights.filter { it.date.isBefore(today) && !it.date.isBefore(today.minusDays(30)) }
        val factors = mutableListOf<Pair<ReadinessFactor, Double>>()  // Faktor + Gewicht

        // HRV
        val hrv = night?.hrvMs?.takeIf { it > 0 }
        val hrvBase = before.mapNotNull { it.hrvMs?.takeIf { v -> v > 0 } }
        var hrvZ: Double? = null
        if (hrv != null) {
            if (hrvBase.size >= 5) {
                val l = hrvBase.map { ln(it) }
                val m = mean(l); val s = sd(l).coerceAtLeast(0.05)
                val z = (ln(hrv) - m) / s
                hrvZ = z
                val score = if (z >= 0) clamp(85 + 10 * z) else clamp(85 + 25 * z)
                val lo = kotlin.math.exp(m - 0.5 * s).roundToInt(); val hi = kotlin.math.exp(m + 0.5 * s).roundToInt()
                val note = when {
                    z >= -0.5 -> "Im Normalbereich: dein Nervensystem ist gut erholt."
                    z >= -1.5 -> "Etwas unter deinem Normalbereich: der Körper arbeitet noch an der Erholung."
                    else -> "Deutlich unter normal: Stress, wenig Schlaf, Alkohol oder ein Infekt?"
                }
                factors += ReadinessFactor("〰️", "HRV", "${hrv.roundToInt()} ms", "$lo–$hi ms", note, score.roundToInt()) to 40.0
            } else {
                factors += ReadinessFactor("〰️", "HRV", "${hrv.roundToInt()} ms", null, "Ich lerne noch deinen Normalbereich (${hrvBase.size}/5 Nächte).", null) to 0.0
            }
        }

        // Ruhepuls
        val rhr = night?.restingHr?.toDouble() ?: resting.firstOrNull { it.date == today }?.value
        val rhrBase = (before.mapNotNull { it.restingHr?.toDouble() }.takeIf { it.size >= 5 }
            ?: resting.filter { it.date.isBefore(today) && !it.date.isBefore(today.minusDays(30)) }.map { it.value })
        var rhrDiff: Double? = null
        if (rhr != null) {
            if (rhrBase.size >= 5) {
                val m = mean(rhrBase)
                val d = rhr - m
                rhrDiff = d
                val score = clamp(100 - 12 * (d - 1).coerceAtLeast(0.0) + 3 * (-d - 1).coerceAtLeast(0.0).coerceAtMost(3.0))
                val note = when {
                    d <= 2 -> "Normal: kein Zeichen von Überlastung."
                    d <= 5 -> "Etwas erhöht: der Körper ist noch beschäftigt (Training, Stress, spätes Essen)."
                    else -> "Deutlich erhöht: oft ein Zeichen für Infekt, Alkohol oder Übertraining."
                }
                factors += ReadinessFactor("💓", "Ruhepuls", "${rhr.roundToInt()} bpm", "Ø ${m.roundToInt()} bpm", note, score.roundToInt()) to 25.0
            } else {
                factors += ReadinessFactor("💓", "Ruhepuls", "${rhr.roundToInt()} bpm", null, "Ich lerne noch deinen Normalwert (${rhrBase.size}/5 Tage).", null) to 0.0
            }
        }

        // Schlaf
        if (night != null) {
            val h = night.asleepMin / 60.0
            val r = h / sleepGoalH.coerceAtLeast(5.0)
            val score = clamp((r - 0.6) / 0.35 * 100)
            val note = when {
                r >= 0.95 -> "Genug geschlafen."
                r >= 0.8 -> "Etwas kurz. Ein früherer Abend heute hilft."
                else -> "Deutlich zu kurz: heute lieber nicht hart trainieren."
            }
            factors += ReadinessFactor("😴", "Schlaf", SleepAnalysis.fmtH(night.asleepMin.toDouble()), "Ziel ${fmt(sleepGoalH)} h", note, score.roundToInt()) to 25.0
        }

        // Trainingslast gestern
        val y = loadByDay[today.minusDays(1)] ?: 0.0
        val days = (1..28L).map { loadByDay[today.minusDays(it)] ?: 0.0 }
        val chronic = days.average()
        if (chronic > 20) {
            val ratio = y / chronic
            val score = clamp(100 - 22 * (ratio - 1.2).coerceAtLeast(0.0))
            val note = when {
                y < 1 -> "Gestern Pause: gut für die Erholung."
                ratio <= 1.5 -> "Normale Belastung gestern."
                ratio <= 2.5 -> "Gestern viel trainiert: Muskeln brauchen Zeit."
                else -> "Gestern sehr viel mehr als sonst: heute Erholung einplanen."
            }
            factors += ReadinessFactor("🏋️", "Training gestern", "${y.roundToInt()} kcal", "Ø ${chronic.roundToInt()} kcal", note, score.roundToInt()) to 10.0
        }

        val scored = factors.filter { it.first.score != null && it.second > 0 }
        if (scored.isEmpty()) return null
        val total = (scored.sumOf { it.first.score!! * it.second } / scored.sumOf { it.second }).roundToInt()
        // Sehr niedrige HRV oder stark erhöhter Ruhepuls bremsen die Ampel, auch wenn der Rest gut ist
        var light = when {
            total >= 70 -> Light.GREEN
            total >= 45 -> Light.YELLOW
            else -> Light.RED
        }
        if (light == Light.GREEN && ((hrvZ ?: 0.0) < -1.5 || (rhrDiff ?: 0.0) > 6)) light = Light.YELLOW
        val sick = (rhrDiff ?: 0.0) >= 5 && (hrvZ ?: 0.0) <= -1.0
        val (title, advice) = when (light) {
            Light.GREEN -> "Gut erholt" to "Heute passt auch hartes Training: Intervalle, schwere Sätze oder eine lange Einheit."
            Light.YELLOW -> "Halb erholt" to "Lieber locker: ruhiger Ausdauersport in Zone 2, Technik oder Mobilität."
            Light.RED -> "Erholung zuerst" to "Heute Spaziergang, Dehnen oder Pause. Genug trinken, Eiweiß essen, früh schlafen."
        }
        val history = if (!withHistory) emptyList() else (13 downTo 1).mapNotNull { back ->
            val d = today.minusDays(back.toLong())
            compute(nights, resting, loadByDay, sleepGoalH, d, withHistory = false)?.let { d to it.score }
        }
        return Readiness(
            today, total, light, title,
            if (sick) "$advice Ruhepuls hoch und HRV niedrig zugleich: Wirst du vielleicht krank? Dann schonen." else advice,
            factors.map { it.first }, history, sick,
        )
    }

    private fun fmt(v: Double) = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(java.util.Locale.GERMANY, "%.1f", v)
}
