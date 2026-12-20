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

    /** Hinweis für den Dialog, wenn eine Zeile unrealistisch wirkt, sonst null. */
    fun warning(name: String, grams: Double?, kcal: Double?): String? {
        if (grams == null || kcal == null || kcal <= 0) return null
        if (grams > 0 && kcal / grams * 100 > maxDensity(name) * 1.05) return "Mehr als ${maxDensity(name).toInt()} kcal pro 100 ${Units.short(name)} gibt es kaum. Bitte prüfen."
        if (kcal > 1500) return "Über 1500 kcal für ein Lebensmittel ist sehr viel. Bitte prüfen."
        if (grams > 2500) return "Über 2,5 kg bzw. 2,5 Liter ist ungewöhnlich viel. Bitte prüfen."
        return null
    }
}
