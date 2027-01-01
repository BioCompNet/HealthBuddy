package de.healthbuddy.app.plan

import androidx.health.connect.client.records.MealType
import de.healthbuddy.app.food.AmountEdit
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.food.Portions
import de.healthbuddy.app.food.Recipe
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PlanKind { MEAL, SPORT }

/** Etwas Geplantes: eine Mahlzeit ([food]) oder ein Training ([sport] = Schlüssel aus dem SportCatalog). */
data class PlanItem(
    val id: Long,
    val date: LocalDate,
    val kind: PlanKind,
    val meal: Int = MealType.MEAL_TYPE_DINNER,
    val food: FoodTemplate? = null,
    /** Rezept oder Grundgericht, aus dem die Einkaufsliste die Zutaten nimmt. */
    val source: String = "",
    val sport: String = "",
    val minutes: Int = 0,
    /** Uhrzeit in Minuten seit Mitternacht (nur Sport). */
    val at: Int = 0,
    val done: Boolean = false,
)

/** Wochenplan mit Essen, Sport und Schlafzeiten. Reine Daten, damit sich alles ohne Handy testen lässt. */
data class WeekPlan(
    val items: List<PlanItem> = emptyList(),
    val bedMin: Int = 22 * 60 + 30,
    val wakeMin: Int = 6 * 60 + 30,
    val persons: Int = 1,
    /** Schon im Einkaufswagen. */
    val bought: Set<String> = emptySet(),
    /** Von Hand auf die Einkaufsliste gesetzt. */
    val extra: List<String> = emptyList(),
) {
    fun on(d: LocalDate) = items.filter { it.date == d }
    fun dinner(d: LocalDate) = items.firstOrNull { it.date == d && it.kind == PlanKind.MEAL && it.meal == MealType.MEAL_TYPE_DINNER }
    fun sport(d: LocalDate) = items.firstOrNull { it.date == d && it.kind == PlanKind.SPORT }
    /** Geplante Zeit im Bett in Minuten. */
    val nightMin: Int get() = ((wakeMin - bedMin) + 1440) % 1440

    private fun nextId() = (items.maxOfOrNull { it.id } ?: 0L) + 1

    /** Je Tag gibt es höchstens ein Training und eine Mahlzeit jeder Art; Neues ersetzt das Alte. */
    fun put(item: PlanItem): WeekPlan {
        val id = if (item.id == 0L) nextId() else item.id
        val rest = items.filterNot { it.id == id || (it.date == item.date && it.kind == item.kind && (it.kind == PlanKind.SPORT || it.meal == item.meal)) }
        return copy(items = (rest + item.copy(id = id)).sortedBy { it.date })
    }

    fun remove(id: Long) = copy(items = items.filterNot { it.id == id })
    fun done(id: Long, done: Boolean = true) = copy(items = items.map { if (it.id == id) it.copy(done = done) else it })

    /** Auf einen anderen Tag ziehen. Liegt dort schon dasselbe (z. B. ein Abendessen), tauschen beide den Tag. */
    fun move(id: Long, to: LocalDate): WeekPlan {
        val a = items.firstOrNull { it.id == id } ?: return this
        if (a.date == to) return this
        val b = items.firstOrNull { it.id != id && it.date == to && it.kind == a.kind && (a.kind == PlanKind.SPORT || it.meal == a.meal) }
        // Gegessenes und Erledigtes bleibt, wo es war
        if (a.done || b?.done == true) return this
        return copy(items = items.map {
            when (it.id) { a.id -> a.copy(date = to); b?.id -> it.copy(date = a.date); else -> it }
        }.sortedBy { it.date })
    }

    fun toJson(): String = JSONObject()
        .put("bed", bedMin).put("wake", wakeMin).put("n", persons)
        .put("bought", JSONArray(bought.toList())).put("extra", JSONArray(extra))
        .put("items", JSONArray(items.map { i ->
            JSONObject().put("id", i.id).put("d", i.date.toString()).put("k", i.kind.name).put("m", i.meal).put("src", i.source)
                .put("s", i.sport).put("min", i.minutes).put("at", i.at).put("ok", i.done).apply {
                    i.food?.let { f ->
                        put("f", JSONObject().put("n", f.name).put("k", f.kcal).put("p", f.proteinG).put("c", f.carbsG).put("f", f.fatG).put("z", f.sugarG).apply { f.extra?.let { x -> put("x", x.toJson()) } })
                    }
                }
        })).toString()

    companion object {
        /** Älteres als vier Wochen wird beim Laden vergessen. */
        fun fromJson(json: String, today: LocalDate = LocalDate.now()): WeekPlan = runCatching {
            val o = JSONObject(json)
            fun strings(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
            val a = o.optJSONArray("items") ?: JSONArray()
            WeekPlan(
                (0 until a.length()).mapNotNull { n ->
                    runCatching {
                        val i = a.getJSONObject(n)
                        PlanItem(
                            i.getLong("id"), LocalDate.parse(i.getString("d")), PlanKind.valueOf(i.getString("k")), i.optInt("m"),
                            i.optJSONObject("f")?.let { f ->
                                FoodTemplate(f.getString("n"), f.getDouble("k"), f.optDouble("p", 0.0), f.optDouble("c", 0.0), f.optDouble("f", 0.0), sugarG = f.optDouble("z", 0.0), extra = de.healthbuddy.app.food.Extras.fromJson(f.optJSONObject("x")))
                            },
                            i.optString("src"), i.optString("s"), i.optInt("min"), i.optInt("at"), i.optBoolean("ok"),
                        )
                    }.getOrNull()
                }.filter { it.date >= today.minusDays(28) },
                o.optInt("bed", 22 * 60 + 30), o.optInt("wake", 6 * 60 + 30), o.optInt("n", 1).coerceIn(1, 8),
                strings("bought").toSet(), strings("extra"),
            )
        }.getOrDefault(WeekPlan())
    }
}

enum class ShopGroup(val label: String) { FRESH("Gemüse und Obst"), COLD("Fleisch und Kühlregal"), STORE("Vorrat"), OTHER("Für deine Gerichte") }

data class ShopItem(val name: String, val amount: String, val group: ShopGroup) { val key get() = name.lowercase() }

/** Zutat eines Grundgerichts, Werte je 100 g (gerundet nach BLS). */
data class Ingredient(val name: String, val grams: Double, val group: ShopGroup, val kcal: Double, val protein: Double, val carbs: Double, val fat: Double)

/** Einfaches Abendessen, falls die eigenen Gerichte noch nicht für eine Woche reichen. */
data class BasicDish(val key: String, val name: String, val parts: List<Ingredient>) {
    private fun sum(f: (Ingredient) -> Double) = parts.sumOf { f(it) * it.grams / 100 }
    val food get() = FoodTemplate(name, sum { it.kcal }, sum { it.protein }, sum { it.carbs }, sum { it.fat })
}

object Planner {
    private fun fresh(n: String, g: Int, k: Int, p: Double, c: Double, f: Double) = Ingredient(n, g.toDouble(), ShopGroup.FRESH, k.toDouble(), p, c, f)
    private fun cold(n: String, g: Int, k: Int, p: Double, c: Double, f: Double) = Ingredient(n, g.toDouble(), ShopGroup.COLD, k.toDouble(), p, c, f)
    private fun store(n: String, g: Int, k: Int, p: Double, c: Double, f: Double) = Ingredient(n, g.toDouble(), ShopGroup.STORE, k.toDouble(), p, c, f)
    private fun oil(g: Int) = store("Olivenöl", g, 884, 0.0, 0.0, 100.0)

    val BASICS = listOf(
        BasicDish("lachs", "Lachs mit Kartoffeln", listOf(cold("Lachsfilet", 150, 202, 20.0, 0.0, 13.5), fresh("Kartoffeln", 250, 74, 2.0, 15.5, 0.1), fresh("Zitronen", 20, 35, 0.7, 3.0, 0.3))),
        BasicDish("linsensuppe", "Linsensuppe", listOf(store("Rote Linsen", 75, 336, 25.0, 50.0, 1.6), fresh("Möhren", 120, 39, 0.8, 6.8, 0.3), fresh("Zwiebeln", 50, 30, 1.2, 4.9, 0.3), oil(5))),
        BasicDish("ruehrei", "Rührei mit Brot", listOf(cold("Eier", 180, 137, 12.0, 1.5, 9.3), store("Vollkornbrot", 90, 220, 7.5, 39.0, 1.8), fresh("Tomaten", 100, 21, 0.9, 2.6, 0.2))),
        BasicDish("bolognese", "Spaghetti Bolognese", listOf(store("Spaghetti", 90, 355, 12.5, 71.0, 1.5), cold("Hackfleisch, mager", 110, 190, 20.5, 0.0, 12.0), store("Passierte Tomaten", 150, 32, 1.4, 5.0, 0.2))),
        BasicDish("hackpfanne", "Hackpfanne mit Paprika und Reis", listOf(cold("Hackfleisch, mager", 125, 190, 20.5, 0.0, 12.0), fresh("Paprika", 200, 33, 1.1, 5.3, 0.3), store("Reis", 60, 350, 7.5, 77.0, 0.6))),
        BasicDish("salat", "Großer Salat mit Käse", listOf(fresh("Kopfsalat", 120, 13, 1.3, 1.1, 0.2), fresh("Tomaten", 150, 21, 0.9, 2.6, 0.2), fresh("Gurken", 100, 13, 0.6, 1.8, 0.2), cold("Gouda", 60, 356, 24.0, 0.0, 29.0), store("Vollkornbrot", 50, 220, 7.5, 39.0, 1.8), oil(8))),
        BasicDish("haehnchen", "Hähnchen mit Gemüse und Reis", listOf(cold("Hähnchenbrust", 160, 106, 23.5, 0.0, 1.2), fresh("Brokkoli", 200, 34, 3.5, 2.7, 0.2), store("Reis", 65, 350, 7.5, 77.0, 0.6), oil(7))),
        BasicDish("ofenkartoffel", "Ofenkartoffeln mit Quark", listOf(fresh("Kartoffeln", 350, 74, 2.0, 15.5, 0.1), cold("Magerquark", 250, 67, 12.0, 4.0, 0.2), fresh("Gurken", 100, 13, 0.6, 1.8, 0.2), oil(5))),
        BasicDish("burger", "Hamburger", listOf(cold("Hackfleisch, mager", 125, 190, 20.5, 0.0, 12.0), store("Burgerbrötchen", 60, 275, 8.5, 48.0, 4.5), cold("Gouda", 25, 356, 24.0, 0.0, 29.0), fresh("Tomaten", 60, 21, 0.9, 2.6, 0.2), fresh("Kopfsalat", 20, 13, 1.3, 1.1, 0.2))),
    )

    /** Ein Gericht, das sich einplanen lässt. */
    data class Option(val food: FoodTemplate, val source: String)

    /** Was als Abendessen passt: eigene Rezepte und Gerichte zuerst, dann die Grundgerichte. */
    fun options(own: List<FoodTemplate>, recipes: List<Recipe>, dinnerKcal: Double): List<Option> {
        val fits = { k: Double -> k in dinnerKcal * 0.5..dinnerKcal * 1.35 }
        val mine = recipes.map { Option(it.template(1.0), "r${it.id}") } +
            own.filter { t -> recipes.none { it.name.equals(AmountEdit.split(t.name).base, true) } }.map { Option(it, "") }
        val basics = BASICS.map { Option(it.food, "b${it.key}") }
        return (mine.filter { fits(it.food.kcal) } + basics).distinctBy { it.food.key }
    }

    /**
     * Leere Abende von [from] an füllen und das Krafttraining verteilen. Bereits Geplantes bleibt stehen;
     * [again] = true ersetzt alles, was noch nicht erledigt ist. [shift] sorgt für Abwechslung bei jedem Tipp.
     */
    fun suggest(
        plan: WeekPlan, from: LocalDate, options: List<Option>, dinnerKcal: Double, strengthGoal: Int, again: Boolean = false, shift: Int = 0,
        busyDays: Set<LocalDate> = emptySet(), dinnerDone: Boolean = false,
    ): WeekPlan {
        val days = (0L..6L).map { from.plusDays(it) }
        var p = if (again) plan.copy(items = plan.items.filterNot { it.date in days && !it.done && ((it.kind == PlanKind.SPORT && it.source != "t") || it.meal == MealType.MEAL_TYPE_DINNER) }) else plan
        // eigene Gerichte zuerst, innerhalb davon das, was am besten zum Abend passt
        val mine = options.filter { !it.source.startsWith("b") }.take(12).sortedBy { abs(it.food.kcal - dinnerKcal) }.take(5)
        val pool = (mine + options.filter { it.source.startsWith("b") }).ifEmpty { return p }
        var n = shift
        days.forEach { d ->
            if (p.dinner(d) != null || (dinnerDone && d == from)) return@forEach
            val used = days.mapNotNull { p.dinner(it)?.food?.key }.toSet()
            val o = (pool.indices).map { pool[(n + it) % pool.size] }.firstOrNull { it.food.key !in used } ?: pool[n % pool.size]
            n++
            p = p.put(PlanItem(0, d, PlanKind.MEAL, food = o.food, source = o.source))
        }
        // Krafttage mit mindestens einem Ruhetag dazwischen
        val planned = days.count { d -> p.sport(d)?.let { it.source != "t" } == true }
        var open = (strengthGoal - planned).coerceAtLeast(0)
        val gap = if (strengthGoal >= 4) 1 else 2
        days.drop(1).forEach { d ->
            val near = (1 until gap).flatMap { listOf(d.minusDays(it.toLong()), d.plusDays(it.toLong())) } + d
            if (open > 0 && near.none { p.sport(it) != null || it in busyDays }) {
                p = p.put(PlanItem(0, d, PlanKind.SPORT, meal = 0, sport = "gym", minutes = 40, at = 17 * 60 + 30))
                open--
            }
        }
        return p
    }

    private val COLD_WORDS = listOf("fleisch", "hack", "wurst", "schinken", "speck", "hähnchen", "huhn", "pute", "fisch", "lachs", "garnele", "käse", "gouda", "feta", "mozzarella", "milch", "joghurt", "quark", "skyr", "sahne", "butter", "ei", "eier", "tofu")
    private val FRESH_WORDS = listOf("kartoffel", "tomate", "zwiebel", "möhre", "karotte", "paprika", "gurke", "salat", "spinat", "brokkoli", "zucchini", "aubergine", "pilz", "champignon", "lauch", "kohl", "knoblauch", "apfel", "äpfel", "banane", "beere", "zitrone", "orange", "avocado", "kürbis", "sellerie", "ingwer", "gemüse", "obst")

    internal fun groupOf(name: String): ShopGroup {
        val n = name.lowercase()
        if (listOf("passiert", "dose", "getrocknet", "pulver", "brühe", "essig", "nudel", "brot").any { it in n }) return ShopGroup.STORE
        if (FRESH_WORDS.any { it in n }) return ShopGroup.FRESH
        val words = n.split(' ', ',', '-')
        return if (COLD_WORDS.any { if (it.length <= 4) it in words else it in n }) ShopGroup.COLD else ShopGroup.STORE
    }

    internal fun amountText(name: String, grams: Double): String {
        // Eier zählt man, alles andere wiegt man; auf 5 g gerundet
        if (name.equals("Eier", true) || name.equals("Ei", true)) return "${Math.ceil(grams / 60).toInt()} Stück"
        val g = ((grams / 5).roundToInt() * 5).coerceAtLeast(5)
        return if (g >= 1000) Portions.formatCount(Math.round(g / 100.0) / 10.0) + " kg" else "$g g"
    }

    /** Einkaufsliste aus allem, was ab heute noch geplant und nicht gegessen ist. */
    fun shopping(plan: WeekPlan, today: LocalDate, recipes: List<Recipe>, days: Long = 7): List<ShopItem> {
        val open = plan.items.filter { it.kind == PlanKind.MEAL && !it.done && it.date >= today && it.date < today.plusDays(days) && it.food != null }
        val sums = LinkedHashMap<String, Triple<String, Double, ShopGroup>>()
        val dishes = LinkedHashMap<String, Int>()
        fun add(name: String, grams: Double, group: ShopGroup) {
            val k = name.trim().lowercase()
            sums[k] = Triple(name.trim(), (sums[k]?.second ?: 0.0) + grams * plan.persons, group)
        }
        open.forEach { i ->
            val basic = BASICS.firstOrNull { "b${it.key}" == i.source }
            val recipe = recipes.firstOrNull { "r${it.id}" == i.source }
            when {
                basic != null -> basic.parts.forEach { add(it.name, it.grams, it.group) }
                recipe != null -> recipe.items.forEach { add(it.name, it.grams / recipe.portions.coerceAtLeast(0.1), groupOf(it.name)) }
                else -> AmountEdit.split(i.food!!.name).base.let { dishes[it] = (dishes[it] ?: 0) + plan.persons }
            }
        }
        return (sums.values.map { (n, g, gr) -> ShopItem(n, amountText(n, g), gr) } +
            dishes.map { (n, c) -> ShopItem(n, if (c == 1) "1 Portion" else "$c Portionen", ShopGroup.OTHER) } +
            plan.extra.map { ShopItem(it, "", groupOf(it)) }).distinctBy { it.key }.sortedBy { it.group.ordinal }
    }
}
