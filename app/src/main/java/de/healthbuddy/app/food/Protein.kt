package de.healthbuddy.app.food

/** Wie viel Eiweiß ein Lebensmittel liefert. Bewusst kein „schlecht“: wenig Eiweiß heißt nur, es liefert anderes. */
enum class ProteinLevel(val label: String, val dots: Int) { HIGH("viel", 3), SOME("etwas", 2), LOW("wenig", 1) }

/**
 * Eiweiß-Ampel. Der Anteil an den Kalorien folgt den EU-Angaben für Lebensmittel (VO 1924/2006):
 * ab 20 % „hoher Proteingehalt“, ab 12 % „Proteinquelle“. Damit z. B. Brokkoli (viel Anteil, aber
 * kaum Menge) nicht als Eiweißquelle zählt, muss auch die Portion genug Gramm liefern
 * (eigene Festlegung: 10 g bzw. 5 g).
 */
object Protein {
    const val HIGH_SHARE = 0.20
    const val SOME_SHARE = 0.12
    const val HIGH_GRAMS = 10.0
    const val SOME_GRAMS = 5.0

    /** 1 g Eiweiß = 4 kcal. null, wenn keine Eiweißangabe vorliegt. */
    fun level(kcal: Double, proteinG: Double): ProteinLevel? {
        if (proteinG <= 0) return null
        val share = if (kcal > 0) proteinG * 4 / kcal else 1.0
        return when {
            share >= HIGH_SHARE && proteinG >= HIGH_GRAMS -> ProteinLevel.HIGH
            share >= SOME_SHARE && proteinG >= SOME_GRAMS -> ProteinLevel.SOME
            else -> ProteinLevel.LOW
        }
    }

    /**
     * Richtwert je Hauptmahlzeit: ein Viertel des Tagesziels. Bei 1,6–1,8 g je kg am Tag sind das
     * etwa 0,4 g je kg (Schoenfeld & Aragon 2018); der Rest kommt über Snacks.
     */
    fun mealTarget(dailyGoalG: Int): Double = dailyGoalG / 4.0

    private val SPREADS = setOf("Esslöffel", "Teelöffel", "Schuss")

    /** Übliche Portion in Gramm für die Suche (Becher, Stück, Scheibe …), sonst 100 g. */
    fun usualGrams(name: String): Double {
        // Nur das Hauptwort zählt: „Nusskranz (Quark-Öl-Teig)“ ist kein Becher Quark
        val head = name.substringBefore('(').substringBefore(" mit ").trim()
        val units = Portions.unitsFor(head).filter { it.grams > 1.0 }
        val first = units.firstOrNull() ?: return 100.0
        return if (first.singular in SPREADS) (units.firstOrNull { it.singular !in SPREADS } ?: first).grams else first.grams
    }
}
