package de.healthbuddy.app.analysis

import java.time.LocalDate
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class IllnessSignal(val emoji: String, val label: String, val text: String)

data class IllnessWarning(val level: Int, val title: String, val signals: List<IllnessSignal>, val advice: String)

/**
 * Krank-Frühwarnung: mehrere Körperwerte weichen gleichzeitig von deinem Normalbereich ab.
 * Smartwatch-Studien zeigen, dass Ruhepuls, HRV, Atemfrequenz und Hauttemperatur sich oft schon
 * 1–3 Tage vor Symptomen verändern (Mishra 2020 Nat Biomed Eng, Radin 2020 Lancet Digit Health,
 * Natarajan 2020 npj Digit Med). Ein Signal allein ist oft Alltag (Alkohol, Stress, spätes Essen),
 * deshalb warnen wir erst ab zwei gleichzeitigen Abweichungen.
 */
object IllnessAnalysis {

    private fun stats(xs: List<Double>): Pair<Double, Double>? {
        if (xs.size < 7) return null
        val m = xs.average()
        return m to sqrt(xs.sumOf { (it - m) * (it - m) } / (xs.size - 1))
    }

    fun check(
        nights: List<SleepNight>,
        resting: List<DayValue>,
        temperature: List<DayValue>,
        spo2: List<DayValue>,
        today: LocalDate = LocalDate.now(),
        /** Zweite Zyklushälfte: Temperatur (+0,3 bis 0,6 °C), Ruhepuls und Atmung liegen dann ohne Krankheit höher (10.2196/13404). */
        secondHalf: Boolean = false,
    ): IllnessWarning? {
        val signals = mutableListOf<IllnessSignal>()
        val night = nights.firstOrNull { it.date == today }
        val base = nights.filter { it.date.isBefore(today) && !it.date.isBefore(today.minusDays(30)) }
        fun past(series: List<DayValue>) = series.filter { it.date.isBefore(today) && !it.date.isBefore(today.minusDays(30)) }.map { it.value }
        // Ruhepuls
        val rhr = night?.restingHr?.toDouble() ?: resting.firstOrNull { it.date == today }?.value
        val rhrBase = base.mapNotNull { it.restingHr?.toDouble() }.takeIf { it.size >= 7 } ?: past(resting)
        stats(rhrBase)?.let { (m, s) ->
            if (rhr != null && rhr - m >= maxOf(if (secondHalf) 8.0 else 5.0, 2 * s)) signals += IllnessSignal("💓", "Ruhepuls", "${rhr.roundToInt()} statt Ø ${m.roundToInt()} bpm")
        }
        // HRV
        val hrv = night?.hrvMs?.takeIf { it > 0 }
        stats(base.mapNotNull { it.hrvMs?.takeIf { v -> v > 0 }?.let { v -> ln(v) } })?.let { (m, s) ->
            if (hrv != null && (ln(hrv) - m) / s.coerceAtLeast(0.05) <= -1.5) signals += IllnessSignal("〰️", "HRV", "${hrv.roundToInt()} ms, deutlich unter normal (${kotlin.math.exp(m).roundToInt()} ms)")
        }
        // Atemfrequenz
        val br = night?.breathsPerMin
        stats(base.mapNotNull { it.breathsPerMin })?.let { (m, s) ->
            if (br != null && br - m >= maxOf(if (secondHalf) 2.0 else 1.5, 2 * s)) signals += IllnessSignal("🌬️", "Atemfrequenz", String.format(java.util.Locale.GERMANY, "%.1f statt Ø %.1f pro Minute", br, m))
        }
        // Temperatur
        val t = temperature.firstOrNull { it.date == today }?.value
        stats(past(temperature))?.let { (m, _) ->
            if (t != null && t - m >= (if (secondHalf) 0.9 else 0.5)) signals += IllnessSignal("🌡️", "Temperatur", String.format(java.util.Locale.GERMANY, "+%.1f °C über normal", t - m))
        }
        // Sauerstoff
        val o = spo2.firstOrNull { it.date == today }?.value
        stats(past(spo2))?.let { (m, _) ->
            if (o != null && m - o >= 2.0) signals += IllnessSignal("🩸", "Sauerstoff", String.format(java.util.Locale.GERMANY, "%.0f %% statt Ø %.0f %%", o, m))
        }
        if (signals.size < 2) return null
        val level = if (signals.size >= 3) 2 else 1
        return IllnessWarning(
            level,
            if (level == 2) "Dein Körper kämpft vermutlich gegen etwas" else "Dein Körper zeigt Stresszeichen",
            signals,
            "Heute schonen: kein hartes Training, viel trinken, früh schlafen. Iss ruhig so viel wie dein Bedarf ohne Defizit, " +
                "zum Gesundwerden braucht der Körper Energie. Wenn du dich krank fühlst oder es schlimmer wird, ärztlich abklären. " +
                "Alkohol, Stress oder spätes Essen können die Werte auch verändern.",
        )
    }
}
