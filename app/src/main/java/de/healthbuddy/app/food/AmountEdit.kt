package de.healthbuddy.app.food

import de.healthbuddy.app.ai.NutritionTable
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Menge eines gespeicherten Eintrags nachträglich ändern. Einträge heißen „Brötchen, 120 g“ (KI)
 * oder „Käse, 2 Scheiben“ (von Hand). Aus dem Namen lesen wir die Menge, aus kcal und Makros die
 * Nährwerte je 100 g; ändert man die Menge, wird alles anteilig umgerechnet. Steht keine Menge im
 * Namen, zählt man in „Portionen“ (1 = so wie eingetragen).
 */
internal object AmountEdit {

    /** Name ohne Mengenangabe, Zahl und Einheitswort (falls vorhanden). */
    data class Split(val base: String, val number: Double?, val unitWord: String?)

    private val SUFFIX = Regex("^(.*?),\\s*(\\d+(?:[.,]\\d+)?|½)\\s*(\\p{L}.*)$")

    /** „Linsensuppe (1½ Portionen)“, so heißt ein Eintrag aus einem eigenen Rezept. */
    private val RECIPE = Regex("^(.+?)\\s*\\((\\d+)?(½)?\\s*(Portion|Portionen)\\)$")

    fun split(name: String): Split {
        val n = name.trim()
        RECIPE.find(n)?.let { m ->
            val num = (m.groupValues[2].toDoubleOrNull() ?: 0.0) + if (m.groupValues[3].isEmpty()) 0.0 else 0.5
            if (num > 0) return Split(m.groupValues[1].trim(), num, m.groupValues[4])
        }
        val m = SUFFIX.find(n) ?: return Split(n, null, null)
        val num = m.groupValues[2].let { if (it == "½") 0.5 else it.replace(',', '.').toDoubleOrNull() }
        return Split(m.groupValues[1].trim(), num, m.groupValues[3].trim())
    }

    /** Eine Portion „so wie eingetragen“, wenn wir die Grammzahl nicht kennen. */
    val PORTION = PortionUnit("Portion", "Portionen", 100.0, "🍽️")
    /** Stück mit geschätztem Gewicht, wenn wir keins kennen (selbst änderbar). */
    val PIECE = PortionUnit("Stück", "Stück", 50.0, "✋")

    data class Amount(
        val base: String,
        val units: List<PortionUnit>,
        val unitIndex: Int,
        val count: Double,
        val per: NutritionTable.Per100,
        /** false: nur relative Portionen, keine echten Gramm bekannt. */
        val realGrams: Boolean,
    )

    fun forEntry(name: String, kcal: Double, protein: Double, carbs: Double, fat: Double, density: NutritionTable.Per100? = null, sugar: Double = 0.0): Amount {
        val s = split(name)
        val word = s.unitWord?.lowercase()
        val units = Portions.unitsFor(s.base).ifEmpty { listOf(Portions.gramUnit(s.base), PIECE) }
        val gramIdx = units.indexOfFirst { it.grams <= 1.0 }
        var idx = -1
        var count = 0.0
        var grams: Double? = null
        if (s.number != null && word != null) {
            when {
                word in setOf("g", "gramm", "ml", "milliliter") -> { grams = s.number }
                word == "portion" || word == "portionen" -> return portions(s.base, s.number, kcal, protein, carbs, fat, sugar)
                else -> units.forEachIndexed { i, u ->
                    if (idx < 0 && u.grams > 1.0 && (u.singular.equals(word, true) || u.plural.equals(word, true))) {
                        idx = i; count = s.number; grams = s.number * u.grams
                    }
                }
            }
        }
        if (grams == null && density != null && density.kcal > 0 && kcal > 0) {
            grams = (kcal * 100 / density.kcal / 5).roundToInt() * 5.0
        }
        val g = grams?.takeIf { it > 0 } ?: return portions(s.base, s.number?.takeIf { word == null } ?: 1.0, kcal, protein, carbs, fat, sugar)
        if (idx < 0) {
            // „Macarons, 45 g“ lieber als 3 Stück zeigen, wenn es glatt aufgeht
            val cu = Portions.countUnit(s.base)
            val c = cu?.let { g / it.grams }
            val r = c?.let { Math.round(it * 2) / 2.0 }
            if (cu != null && r != null && r >= 0.5 && abs(c - r) / r < 0.12) {
                idx = units.indexOf(cu); count = r
            } else {
                idx = gramIdx.coerceAtLeast(0); count = g.roundToInt().toDouble()
            }
        }
        val f = 100 / g
        return Amount(s.base, units, idx, count, NutritionTable.Per100(kcal * f, protein * f, carbs * f, fat * f, sugar * f), true)
    }

    private fun portions(base: String, n: Double, kcal: Double, protein: Double, carbs: Double, fat: Double, sugar: Double): Amount {
        val g = n.coerceAtLeast(0.25) * PORTION.grams
        val f = 100 / g
        return Amount(base, listOf(PORTION), 0, n.coerceAtLeast(0.25), NutritionTable.Per100(kcal * f, protein * f, carbs * f, fat * f, sugar * f), false)
    }

    /** Neuer Name mit Menge: „Brötchen, 2 Stück“, „Quark, 250 g“, „Pizza, 1,5 Portionen“. */
    fun label(base: String, count: Double, unit: PortionUnit): String = when {
        unit.grams <= 1.0 -> "$base, ${count.roundToInt()} ${Units.short(base)}"
        unit == PORTION && count == 1.0 -> base
        else -> "$base, ${Portions.formatCount(count)} ${unit.label(count)}"
    }
}
