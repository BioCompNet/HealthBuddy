package de.healthbuddy.app.ai

import de.healthbuddy.app.food.Units
import de.healthbuddy.app.food.Variants

/**
 * Plausibilitätscheck für KI-Schätzungen: Nichts hat mehr als ~900 kcal pro 100 g (reines Fett),
 * Getränke liegen meist unter 100 kcal pro 100 ml. Kennt die App das Lebensmittel, wird eine
 * stark abweichende Schätzung durch Tabellenwerte ersetzt.
 */
internal object Plausibility {
    private const val MAX_DENSITY = 900.0
    private const val MAX_DRINK_DENSITY = 120.0
    private val RICH_LIQUIDS = listOf("sahne", "öl", "likör", "schnaps", "sirup", "sauce", "soße", "dressing", "kokosmilch", "kondensmilch")

    private fun maxDensity(name: String): Double {
        val n = name.lowercase()
        return if (Units.isLiquid(name) && RICH_LIQUIDS.none { n.contains(it) }) MAX_DRINK_DENSITY else MAX_DENSITY
    }

    private fun reference(name: String): NutritionTable.Per100? =
        Variants.matching(name)?.per100 ?: NutritionTable.lookup(name)

    /** Korrigiert offensichtlich falsche kcal (z. B. 6000 kcal für ein Glas Milch). */
    fun fix(item: FoodItem): FoodItem {
        if (item.grams <= 0 || item.kcal <= 0) return item
        // Werte aus dem Bundeslebensmittelschlüssel sind gemessen, nicht geschätzt
        if (item.ref != null) return item
        val density = item.kcal / item.grams * 100
        val ref = reference(item.name)
        val target = when {
            // Sorten mit Fettstufen (Milch, Quark …) dürfen deutlich leichter sein; sonst schätzt die KI eher zu niedrig
            ref != null && (density > ref.kcal * 2.0 || density < ref.kcal * (if (Variants.forName(item.name).isNotEmpty()) 0.4 else 0.75)) -> ref.kcal
            density > maxDensity(item.name) -> maxDensity(item.name)
            else -> return item
        }
        val g = item.grams
        return if (ref != null && target == ref.kcal) {
            item.copy(kcal = ref.kcal * g / 100, proteinG = ref.protein * g / 100, carbsG = ref.carbs * g / 100, fatG = ref.fat * g / 100)
        } else {
            val f = target / density
            item.copy(kcal = item.kcal * f, proteinG = item.proteinG * f, carbsG = item.carbsG * f, fatG = item.fatG * f)
        }
    }

    fun fix(a: FoodAnalysis): FoodAnalysis = a.copy(items = a.items.map { fix(it) })

    /**
     * Sanfte Rückfrage für den Dialog, wenn eine Zeile ungewöhnlich wirkt, sonst null.
     * [typical100]: kcal pro 100 g laut Tabelle, falls bekannt.
     */
    fun warning(name: String, grams: Double?, kcal: Double?, typical100: Double? = null): String? {
        if (grams == null || kcal == null || kcal <= 0) return null
        val k = kcal.toInt()
        val u = Units.short(name)
        val what = name.trim().ifBlank { "das" }
        if (grams > 0 && kcal / grams * 100 > maxDensity(name) * 1.05) return "$k kcal für ${grams.toInt()} $u $what, stimmt das? Mehr als ${maxDensity(name).toInt()} kcal pro 100 $u gibt es kaum."
        if (kcal > 1500) return "$k kcal für $what, stimmt das? Das ist so viel wie zwei Hauptgerichte."
        if (grams > 2500) return "${grams.toInt()} $u $what, stimmt das? Das ist ungewöhnlich viel."
        if (typical100 != null && typical100 > 0 && grams > 0) {
            val usual = typical100 * grams / 100
            if ((kcal > usual * 2.5 || kcal < usual * 0.4) && kotlin.math.abs(kcal - usual) > 60)
                return "$k kcal für ${grams.toInt()} $u $what? Üblich wären etwa ${usual.toInt()} kcal."
        }
        return null
    }

    /** Rückfrage zur ganzen Mahlzeit. */
    fun mealWarning(total: Double): String? =
        if (total > 2000) "${total.toInt()} kcal für eine Mahlzeit, stimmt das? Das ist fast ein ganzer Tagesbedarf." else null
}
