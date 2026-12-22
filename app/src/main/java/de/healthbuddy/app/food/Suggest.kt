package de.healthbuddy.app.food

import kotlin.math.abs

/** Ein Vorschlag für „Was esse ich noch?“. */
data class Suggestion(
    val emoji: String,
    val template: FoodTemplate,
    /** "deine" = aus eigenen Einträgen/Rezepten, "idee" = Grundliste, "ki" = von der KI. */
    val from: String,
    val why: String = "",
)

/**
 * Vorschläge passend zu den restlichen kcal und dem fehlenden Eiweiß. Erst eigene Essen
 * (Favoriten, zuletzt gegessen, Rezepte), dann bewährte eiweißreiche Ideen. Werte der
 * Grundliste nach BLS (gerundet).
 */
object Suggest {
    private val IDEAS_LOSE = listOf(
        Suggestion("🥣", FoodTemplate("Magerquark 250 g mit Beeren", 220.0, 31.0, 18.0, 1.0), "idee"),
        Suggestion("🥛", FoodTemplate("Skyr 200 g", 130.0, 22.0, 8.0, 0.4), "idee"),
        Suggestion("🍗", FoodTemplate("Hähnchenbrust 150 g mit Gemüse", 300.0, 45.0, 12.0, 6.0), "idee"),
        Suggestion("🐟", FoodTemplate("Thunfisch-Salat (1 Dose, Joghurt-Dressing)", 260.0, 32.0, 10.0, 8.0), "idee"),
        Suggestion("🍳", FoodTemplate("Omelett aus 3 Eiern mit Gemüse", 300.0, 21.0, 6.0, 21.0), "idee"),
        Suggestion("🧀", FoodTemplate("Hüttenkäse 200 g mit Gurke", 200.0, 25.0, 9.0, 9.0), "idee"),
        Suggestion("🍲", FoodTemplate("Linsensuppe, 1 Teller", 330.0, 19.0, 45.0, 6.0), "idee"),
        Suggestion("🍣", FoodTemplate("Lachs 125 g mit Brokkoli", 340.0, 29.0, 8.0, 21.0), "idee"),
        Suggestion("🥗", FoodTemplate("Salat mit Feta und Kichererbsen", 380.0, 18.0, 28.0, 21.0), "idee"),
        Suggestion("🥤", FoodTemplate("Eiweißshake mit Milch (300 ml)", 230.0, 30.0, 15.0, 5.0), "idee"),
        Suggestion("🍞", FoodTemplate("Vollkornbrot mit Hüttenkäse und Tomate", 210.0, 14.0, 26.0, 5.0), "idee"),
        Suggestion("🍎", FoodTemplate("Apfel", 80.0, 0.4, 19.0, 0.2), "idee"),
    )
    private val IDEAS_GAIN = listOf(
        Suggestion("🥣", FoodTemplate("Haferflocken 80 g mit Milch und Banane", 560.0, 20.0, 88.0, 12.0), "idee"),
        Suggestion("🥜", FoodTemplate("Erdnussbutterbrot (2 Scheiben)", 520.0, 20.0, 50.0, 26.0), "idee"),
        Suggestion("🍝", FoodTemplate("Nudeln mit Hähnchen und Pesto", 750.0, 45.0, 80.0, 25.0), "idee"),
        Suggestion("🥤", FoodTemplate("Bananen-Milchshake (400 ml)", 380.0, 14.0, 60.0, 9.0), "idee"),
        Suggestion("🧀", FoodTemplate("Käsebrot (2 Scheiben)", 450.0, 22.0, 40.0, 22.0), "idee"),
        Suggestion("🥛", FoodTemplate("Griechischer Joghurt mit Honig und Nüssen", 420.0, 16.0, 30.0, 26.0), "idee"),
        Suggestion("🍳", FoodTemplate("Rührei aus 3 Eiern mit Brot", 480.0, 27.0, 30.0, 27.0), "idee"),
        Suggestion("🥨", FoodTemplate("Studentenfutter 50 g", 240.0, 7.0, 18.0, 15.0), "idee"),
    )

    /**
     * [kcalLeft] freie kcal, [proteinLeft] fehlendes Eiweiß (g). Beim Zunehmen zählt mehr als genug.
     * Liefert höchstens [limit] Vorschläge, eigene zuerst.
     */
    fun suggest(
        kcalLeft: Double,
        proteinLeft: Double,
        own: List<FoodTemplate>,
        recipes: List<Recipe>,
        gain: Boolean = false,
        limit: Int = 6,
    ): List<Suggestion> {
        val room = kcalLeft.coerceAtLeast(0.0)
        fun fits(t: FoodTemplate) = t.kcal >= 40 && if (gain) t.kcal <= room * 1.4 + 150 else t.kcal <= room * 1.05 + 20
        // Punkte: Eiweiß pro kcal (wenn Eiweiß fehlt), und wie gut die Menge den Rest füllt
        fun score(t: FoodTemplate): Double {
            val proteinDensity = t.proteinG / t.kcal.coerceAtLeast(1.0) * 100 // g pro 100 kcal
            val fill = 1 - abs(t.kcal - room * 0.8) / room.coerceAtLeast(100.0)
            return (if (proteinLeft > 10) proteinDensity * 0.6 else 0.0) + fill * 2
        }
        val ownSugg = (recipes.map { Suggestion(it.emoji, it.template(1.0), "deine", "dein Rezept") } +
            own.map { Suggestion(Portions.unitsFor(AmountEdit.split(it.name).base).firstOrNull()?.emoji?.takeIf { e -> e.isNotBlank() } ?: "🍽️", it, "deine") })
            .distinctBy { it.template.key }
            .filter { fits(it.template) }
            .sortedByDescending { score(it.template) }
            .take(limit / 2)
        val ideas = (if (gain) IDEAS_GAIN else IDEAS_LOSE)
            .filter { fits(it.template) && ownSugg.none { o -> o.template.key == it.template.key } }
            .sortedByDescending { score(it.template) }
        return (ownSugg + ideas).take(limit).map { s ->
            s.copy(why = s.why.ifEmpty { if (proteinLeft > 10 && s.template.proteinG >= 15) "viel Eiweiß" else "" })
        }
    }
}
