package de.healthbuddy.app.food

import de.healthbuddy.app.FoodEntry
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/** Ein gesammeltes, noch nicht eingetragenes Essen. */
data class BasketItem(val food: FoodTemplate, /** reine KI-Schätzung, abends zum Prüfen anbieten */ val guessed: Boolean = false)

/** Mehrere Sachen für eine Mahlzeit sammeln und am Ende einmal bestätigen. */
data class Basket(
    val meal: Int = 0,
    /** Wann gegessen (ms). */
    val at: Long = 0,
    val items: List<BasketItem> = emptyList(),
) {
    val isEmpty get() = items.isEmpty()
    val kcal get() = items.sumOf { it.food.kcal }
    val proteinG get() = items.sumOf { it.food.proteinG }
    /** Namen ohne Menge, für die Häkchen. */
    val keys: Set<String> get() = items.map { it.food.key }.toSet()

    /** „1 Sache“, „3 Sachen“. */
    val countText get() = if (items.size == 1) "1 Sache" else "${items.size} Sachen"

    /** Die erste Sache legt Mahlzeit und Uhrzeit fest. */
    fun add(more: List<BasketItem>, mealType: Int, now: Long = System.currentTimeMillis()): Basket =
        if (isEmpty) Basket(mealType, now, more) else copy(items = items + more)

    fun replace(index: Int, food: FoodTemplate) = copy(items = items.mapIndexed { i, it -> if (i == index) BasketItem(food) else it })

    fun removeAt(index: Int) = copy(items = items.filterIndexed { i, _ -> i != index })

    fun removeKey(key: String) = copy(items = items.filterNot { it.food.key == key })

    /** Fertige Einträge; 1 ms Abstand hält die Reihenfolge stabil. */
    fun entries(): List<FoodEntry> = items.mapIndexed { i, it ->
        val f = it.food
        FoodEntry("", f.name, f.kcal, Instant.ofEpochMilli(at + i), meal, true, f.proteinG, f.carbsG, f.fatG, f.sugarG, f.extra)
    }

    fun toJson(): String = JSONObject().put("meal", meal).put("at", at).put("guessed", JSONArray(items.map { it.guessed }))
        .put("items", JSONArray(FoodTemplates.toJson(items.map { it.food }))).toString()

    companion object {
        fun fromJson(json: String): Basket = runCatching {
            val o = JSONObject(json)
            val foods = FoodTemplates.fromJson(o.getJSONArray("items").toString())
            val g = o.getJSONArray("guessed")
            Basket(o.getInt("meal"), o.getLong("at"), foods.mapIndexed { i, f -> BasketItem(f, g.optBoolean(i)) })
        }.getOrDefault(Basket())
    }
}
