package de.healthbuddy.app.analysis

import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Eine Kachel im Wochenbericht: z. B. „Eiweiß 5/7 Tage“. good = Ziel an mind. 5 von 7 Tagen erreicht. */
data class WeekTile(val emoji: String, val label: String, val value: String, val sub: String, val good: Boolean?)

data class WeekReport(
    val from: LocalDate, val to: LocalDate,
    val loggedDays: Int,
    val balanceKcal: Double,      // Summe (Budget − gegessen); positiv = Defizit
    val fatKg: Double,            // balance / 7700 (≈ kcal je kg Körperfett)
    val weightChange: Double?,    // Ø dieser Woche − Ø Vorwoche
    val tiles: List<WeekTile>,
    val praise: String,
    val focus: String,
)

/**
 * Wochenbericht: die letzten 7 Tage (heute zählt, sobald es nach Abendessen aussieht).
 * Energiebilanz über das eigene Budget (inkl. Sport-Gutschrift), 7 700 kcal ≈ 1 kg Fettgewebe
 * (Wishnofsky 1958; Hall 2008: grobe Näherung, für eine Woche ausreichend).
 * Gewichtsvergleich als Wochenmittel gegen Vorwochenmittel, das glättet Wasserschwankungen.
 */
object WeekAnalysis {
    private fun de1(v: Double) = String.format(Locale.GERMANY, "%.1f", v)

    fun build(
        today: LocalDate,
        eaten: Map<LocalDate, Double>, protein: Map<LocalDate, Double>, steps: Map<LocalDate, Long>,
        sportKcal: Map<LocalDate, Double>, credit: Map<LocalDate, Double>,
        sleepMin: Map<LocalDate, Int>, weights: List<Pair<LocalDate, Double>>, water: Map<LocalDate, Int>,
        kcalGoal: Int, proteinGoal: Int, stepGoal: Int, sleepGoalH: Double, waterGoal: Int, gain: Boolean,
    ): WeekReport? {
        val includeToday = (eaten[today] ?: 0.0) >= kcalGoal * 0.7
        val to = if (includeToday) today else today.minusDays(1)
        val from = to.minusDays(6)
        val days = (0L..6L).map { from.plusDays(it) }
        val logged = days.filter { (eaten[it] ?: 0.0) >= 800 }
        if (logged.size < 3) return null

        fun budget(d: LocalDate) = kcalGoal + (credit[d] ?: 0.0)
        val balance = logged.sumOf { budget(it) - (eaten[it] ?: 0.0) }
        val onPlan = logged.count { d -> val e = eaten[d] ?: 0.0; if (gain) e >= budget(d) * 0.95 else e <= budget(d) * 1.05 }
        val avgKcal = logged.map { eaten[it] ?: 0.0 }.average()
        val protDays = logged.count { (protein[it] ?: 0.0) >= proteinGoal * 0.9 }
        val stepDays = days.mapNotNull { steps[it] }.filter { it > 0 }
        val stepAvg = stepDays.takeIf { it.isNotEmpty() }?.average()
        val sleeps = days.mapNotNull { sleepMin[it] }.filter { it > 120 }
        val sleepAvg = sleeps.takeIf { it.isNotEmpty() }?.average()?.div(60.0)
        val sportDays = days.count { (sportKcal[it] ?: 0.0) >= 50 }
        val sportSum = days.sumOf { sportKcal[it] ?: 0.0 }
        val waterDays = days.count { (water[it] ?: 0) >= waterGoal }
        val anyWater = days.any { (water[it] ?: 0) > 0 }

        fun meanIn(a: LocalDate, b: LocalDate) = weights.filter { !it.first.isBefore(a) && !it.first.isAfter(b) }.map { it.second }.takeIf { it.isNotEmpty() }?.average()
        val wNow = meanIn(from, to); val wPrev = meanIn(from.minusDays(7), from.minusDays(1))
        val wChange = if (wNow != null && wPrev != null) wNow - wPrev else null

        val n = logged.size
        val tiles = buildList {
            add(WeekTile("🍽️", "Im Plan", "$onPlan/$n Tage", "Ø ${avgKcal.roundToInt()} kcal", onPlan >= (n * 5 + 6) / 7))
            add(WeekTile("🥚", "Eiweiß", "$protDays/$n Tage", "Ziel $proteinGoal g", protDays >= (n * 5 + 6) / 7))
            stepAvg?.let { add(WeekTile("👟", "Schritte", String.format(Locale.GERMANY, "%,.0f", it), "Ø pro Tag", it >= stepGoal * 0.9)) }
            sleepAvg?.let { add(WeekTile("🌙", "Schlaf", "${de1(it)} h", "Ø pro Nacht", it >= sleepGoalH - 0.5)) }
            add(WeekTile("🏃", "Sport", "$sportDays Tage", "${sportSum.roundToInt()} kcal", if (sportDays == 0) null else sportDays >= 3))
            if (anyWater) add(WeekTile("💧", "Trinken", "$waterDays/7 Tage", "Ziel erreicht", waterDays >= 5))
        }
        val good = tiles.filter { it.good == true }
        val weak = tiles.filter { it.good == false }
        val praise = when {
            !gain && balance > 1500 -> "Rund ${de1(balance / 7700)} kg Fett weniger, ganz ohne Hungerkur."
            gain && balance < -1500 -> "Rund ${de1(-balance / 7700)} kg Aufbau-Überschuss geschafft."
            good.isNotEmpty() -> "Stark: ${good.joinToString(", ") { it.label }}."
            else -> "Du hast $n Tage eingetragen. Dranbleiben ist der wichtigste Schritt."
        }
        val focus = when (weak.firstOrNull()?.label) {
            "Eiweiß" -> "Fokus: zu jeder Mahlzeit eine Eiweißquelle (Quark, Ei, Hähnchen, Linsen). Schützt die Muskeln."
            "Schlaf" -> "Fokus: 30 Minuten früher ins Bett. Wer genug schläft, hat weniger Heißhunger."
            "Im Plan" -> if (gain) "Fokus: eine kleine Extra-Mahlzeit am Nachmittag." else "Fokus: die Abende. Plan dir einen festen Snack ein, statt spontan zu naschen."
            "Schritte" -> "Fokus: ein 15-Minuten-Spaziergang nach dem Mittagessen."
            "Trinken" -> "Fokus: zu jeder Mahlzeit ein großes Glas Wasser."
            else -> "Weiter so, nächste Woche genauso."
        }
        return WeekReport(from, to, n, balance, balance / 7700.0, wChange, tiles, praise, focus)
    }

    fun fatText(r: WeekReport, gain: Boolean): String {
        val kg = abs(r.fatKg)
        return when {
            gain -> (if (r.fatKg <= 0) "+" else "−") + de1(kg) + " kg"
            else -> (if (r.fatKg >= 0) "−" else "+") + de1(kg) + " kg"
        }
    }
}
