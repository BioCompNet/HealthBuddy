package de.healthbuddy.app.analysis

import java.time.LocalDate
import kotlin.math.roundToInt

data class SleepHungerReport(
    /** Paare (Schlaf in Stunden, gegessene kcal am Tag danach). */
    val pairs: List<Pair<Double, Double>>,
    val shortNights: Int,
    val longNights: Int,
    val kcalAfterShort: Double?,
    val kcalAfterLong: Double?,
    /** Mehr-kcal nach kurzen Nächten (null = noch zu wenig Daten). */
    val extraKcal: Double?,
    val text: String,
)

/**
 * Schlaf & Hunger: Was isst du am Tag nach einer kurzen Nacht (< 6,5 h) im Vergleich zu einer
 * ausreichenden (≥ 7 h)? Studienlage: Schlafmangel erhöht die Aufnahme am Folgetag um rund
 * 250 kcal (Al Khatib et al. 2017, Metaanalyse), u. a. über mehr Ghrelin und weniger Leptin
 * (Spiegel 2004). Nur Tage mit mindestens 800 kcal eingetragen zählen (sonst unvollständig).
 */
object SleepHungerAnalysis {
    const val SHORT_H = 6.5
    const val LONG_H = 7.0

    fun analyze(nights: List<SleepNight>, eatenByDay: Map<LocalDate, Double>, today: LocalDate = LocalDate.now()): SleepHungerReport? {
        val pairs = nights.filter { it.date.isBefore(today) }.mapNotNull { n ->
            val kcal = eatenByDay[n.date]?.takeIf { it >= 800 } ?: return@mapNotNull null
            n.asleepMin / 60.0 to kcal
        }
        if (pairs.size < 5) return null
        val short = pairs.filter { it.first < SHORT_H }.map { it.second }
        val long = pairs.filter { it.first >= LONG_H }.map { it.second }
        val s = short.takeIf { it.size >= 2 }?.average()
        val l = long.takeIf { it.size >= 2 }?.average()
        val extra = if (s != null && l != null) s - l else null
        val text = when {
            extra == null -> "Noch zu wenig Vergleich: Ich brauche je 2 Tage nach kurzen (unter 6,5 h) und langen Nächten (ab 7 h)."
            extra >= 150 -> "Nach kurzen Nächten isst du im Schnitt ${extra.roundToInt()} kcal mehr. Das ist typisch: Schlafmangel macht hungrig. Mehr Schlaf ist hier dein einfachster Hebel."
            extra <= -150 -> "Nach kurzen Nächten isst du sogar weniger (${(-extra).roundToInt()} kcal). Achte trotzdem auf genug Eiweiß, sonst leiden die Muskeln."
            else -> "Kein großer Unterschied (${if (extra >= 0) "+" else "−"}${kotlin.math.abs(extra).roundToInt()} kcal). Du hast deinen Hunger nach kurzen Nächten gut im Griff."
        }
        return SleepHungerReport(pairs, short.size, long.size, s, l, extra, text)
    }

    /** Hinweis für heute nach einer kurzen Nacht (null = Nacht war okay). */
    fun todayHint(lastNightMin: Long?, report: SleepHungerReport?, lose: Boolean): Pair<String, String>? {
        val h = (lastNightMin ?: return null) / 60.0
        if (h >= 6.0 || h < 1.0) return null
        val hours = String.format(java.util.Locale.GERMANY, "%.1f", h)
        val own = report?.extraKcal?.takeIf { it >= 100 }?.let { " Bei dir sind es nach kurzen Nächten etwa ${it.roundToInt()} kcal mehr." } ?: ""
        val tips = if (lose) " Was hilft: Eiweiß zum Frühstück, viel Gemüse, ein großes Glas Wasser vor dem Essen, Tageslicht und Kaffee nur bis 14 Uhr. Ein kleineres Defizit ist heute völlig okay."
            else " Heute trotzdem regelmäßig essen und früh ins Bett, im Schlaf wachsen die Muskeln."
        return "Nur $hours h geschlafen: mehr Hunger ist heute normal" to ("Schlafmangel macht hungrig, das ist Biologie, keine Schwäche.$own$tips")
    }
}
