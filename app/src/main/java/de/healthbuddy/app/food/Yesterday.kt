package de.healthbuddy.app.food

import androidx.health.connect.client.records.MealType
import de.healthbuddy.app.FoodEntry
import de.healthbuddy.app.ai.FoodAnalysis
import de.healthbuddy.app.ai.FoodItem
import de.healthbuddy.app.ui.YESTERDAY_REF
import de.healthbuddy.app.ui.YESTERDAY_SOURCE

/** „Wie gestern“ per Sprache: „Frühstück wie gestern“, „das Gleiche wie gestern Abend“. */
internal object Yesterday {
    private val PHRASE = Regex("\\b(wie gestern|gleiche wie gestern|gleiche von gestern|selbe wie gestern|dasselbe wie gestern|wie am vortag)\\b")

    /** Erkannte Bitte; [meal] null = Mahlzeit nicht genannt. */
    data class Ask(val meal: Int?)

    fun request(text: String): Ask? {
        val t = text.lowercase()
        if (!PHRASE.containsMatchIn(t)) return null
        return Ask(meal(t))
    }

    private fun meal(t: String): Int? = when {
        "frühstück" in t || "morgen" in t -> MealType.MEAL_TYPE_BREAKFAST
        "mittag" in t -> MealType.MEAL_TYPE_LUNCH
        "abend" in t -> MealType.MEAL_TYPE_DINNER
        "snack" in t || "zwischendurch" in t -> MealType.MEAL_TYPE_SNACK
        else -> null
    }

    fun analysis(foods: List<FoodEntry>, meal: Int): FoodAnalysis? {
        val same = foods.filter { it.mealType == meal || (meal == MealType.MEAL_TYPE_SNACK && it.mealType == MealType.MEAL_TYPE_UNKNOWN) }
        if (same.isEmpty()) return null
        val items = same.sortedBy { it.time }.map { e ->
            val s = AmountEdit.split(e.name)
            val g = s.number?.takeIf { s.unitWord in setOf("g", "ml") } ?: 0.0
            FoodItem(s.base, g, e.kcal, e.proteinG, e.carbsG, e.fatG, ref = YESTERDAY_REF + s.base, sugarG = e.sugarG)
        }
        val title = when (meal) {
            MealType.MEAL_TYPE_BREAKFAST -> "Frühstück wie gestern"
            MealType.MEAL_TYPE_LUNCH -> "Mittagessen wie gestern"
            MealType.MEAL_TYPE_DINNER -> "Abendessen wie gestern"
            else -> "Snack wie gestern"
        }
        return FoodAnalysis(true, title, items, YESTERDAY_SOURCE)
    }
}
