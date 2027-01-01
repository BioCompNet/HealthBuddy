package de.healthbuddy.app.food

import de.healthbuddy.app.FoodEntry
import de.healthbuddy.app.ai.FoodAnalysis
import de.healthbuddy.app.ai.FoodItem
import org.json.JSONArray
import org.json.JSONObject

/** Ein dauerhaft gemerktes Gericht mit der zuletzt gegessenen Menge. */
data class Dish(
    val food: FoodTemplate,
    /** Zuletzt gegessen (ms). */
    val last: Long,
    /** Aus der Liste entfernt; taucht erst wieder auf, wenn man es erneut isst. */
    val hidden: Boolean = false,
) {
    val key: String get() = food.key
}

/** „Meine Gerichte“: alles, was man je eingetragen hat, ohne Ablauf nach Tagen. */
object Dishes {
    enum class Sort(val label: String) { OFTEN("Am häufigsten"), NEWEST("Neueste"), NAME("A bis Z") }

    private const val MAX = 1000

    /**
     * Tagebuch-Einträge übernehmen. Gezählt wird nur, was nach dem gemerkten Stand gegessen wurde,
     * deshalb darf man dieselben Tage beliebig oft einlesen. Die neuesten Werte gewinnen.
     */
    fun merge(stored: List<Dish>, entries: List<FoodEntry>): List<Dish> {
        val byKey = stored.associateByTo(LinkedHashMap()) { it.key }
        entries.filter { it.ownEntry && it.kcal > 0 && it.name.isNotBlank() }.groupBy { it.toTemplate().key }.forEach { (key, list) ->
            val newest = list.maxBy { it.time }
            val old = byKey[key]
            val fresh = list.count { old == null || it.time.toEpochMilli() > old.last }
            byKey[key] = Dish(
                newest.toTemplate().copy(count = (old?.food?.count ?: 0) + fresh),
                maxOf(old?.last ?: 0L, newest.time.toEpochMilli()),
                hidden = old?.hidden == true && fresh == 0,
            )
        }
        return byKey.values.sortedByDescending { it.last }.take(MAX)
    }

    fun visible(list: List<Dish>): List<Dish> = list.filterNot { it.hidden }

    fun forget(list: List<Dish>, key: String): List<Dish> = list.map { if (it.key == key) it.copy(hidden = true) else it }

    /** Suche: jedes getippte Wort muss am Anfang eines Wortes im Namen stehen. */
    fun find(list: List<Dish>, query: String, sort: Sort): List<Dish> {
        val q = query.lowercase().split(' ').filter { it.isNotBlank() }
        val hits = visible(list).filter { d ->
            val words = d.key.split(' ', ',', '-', '(')
            q.all { p -> words.any { it.startsWith(p) } }
        }
        return when (sort) {
            Sort.OFTEN -> hits.sortedWith(compareByDescending<Dish> { it.food.count }.thenByDescending { it.last })
            Sort.NEWEST -> hits.sortedByDescending { it.last }
            Sort.NAME -> hits.sortedWith(compareBy(java.text.Collator.getInstance(java.util.Locale.GERMAN)) { it.key })
        }
    }

    /**
     * Kurze Liste im Eintragen-Fenster: Favoriten zuerst, dann bis zu drei gescannte oder selbst angelegte
     * Lebensmittel ([own]) der letzten Wochen, dann was man gerade oft isst, dann der Rest.
     */
    fun short(
        favorites: List<FoodTemplate>, recent: List<FoodTemplate>, all: List<Dish>, rows: Int = 5,
        own: Set<String> = emptySet(), now: Long = System.currentTimeMillis(),
    ): List<FoodTemplate> =
        (favorites + (mine(favorites, all, own, now) + recent + find(all, "", Sort.OFTEN).map { it.food }).distinctBy { it.key }.filter { r -> favorites.none { it.key == r.key } })
            .take(maxOf(rows, favorites.size))

    private fun mine(favorites: List<FoodTemplate>, all: List<Dish>, own: Set<String>, now: Long): List<FoodTemplate> =
        find(all.filter { d -> d.key in own && now - d.last < 21 * 86_400_000L && favorites.none { it.key == d.key } }, "", Sort.OFTEN).take(3).map { it.food }

    /** „vor 5 Wo.“ (kurz, damit es in die Zeile passt), erst ab zwei Wochen, sonst null. */
    fun ago(last: Long, now: Long = System.currentTimeMillis()): String? {
        val days = (now - last) / 86_400_000L
        return when {
            days < 14 -> null
            days < 60 -> "vor ${days / 7} Wo."
            days < 730 -> "vor ${days / 30} Mon."
            else -> "vor ${days / 365} Jahren"
        }
    }

    fun toJson(list: List<Dish>): String = JSONArray(
        list.map { d ->
            val f = d.food
            JSONObject().put("name", f.name).put("kcal", f.kcal).put("p", f.proteinG).put("c", f.carbsG).put("f", f.fatG).put("s", f.sugarG)
                .put("n", f.count).put("t", d.last).apply { if (d.hidden) put("h", true); f.extra?.let { x -> put("x", x.toJson()) } }
        },
    ).toString()

    fun fromJson(json: String): List<Dish> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val f = FoodTemplate(
                o.optString("name"), o.optDouble("kcal", 0.0), o.optDouble("p", 0.0), o.optDouble("c", 0.0), o.optDouble("f", 0.0),
                o.optInt("n", 1), o.optDouble("s", 0.0), Extras.fromJson(o.optJSONObject("x")),
            )
            Dish(f, o.optLong("t"), o.optBoolean("h")).takeIf { f.name.isNotBlank() }
        }
    }.getOrDefault(emptyList())

    // ---- Erkennen in Sprache und Text ----

    /** Kennzeichen in [FoodItem.ref]: Werte stammen aus einem eigenen Gericht. */
    const val REF = "Dein Gericht: "

    fun isDish(ref: String?): Boolean = ref?.startsWith(REF) == true

    /** Ein Gericht mit der Menge, die im Satz gesagt wurde. */
    data class Spoken(val base: String, val item: FoodItem)

    /**
     * Gerichte, die für diesen Satz ihre eigenen Werte liefern dürfen: Favoriten und alles, was als ganze
     * Portion eingetragen wurde. Was nur mit Gramm im Tagebuch steht, kennt die Tabelle schon.
     */
    fun forSpeech(favorites: List<FoodTemplate>, dishes: List<Dish>, own: List<OwnFood>, text: String): List<Spoken> {
        val fav = favorites.map { it.key }.toSet()
        return (favorites + visible(dishes).map { it.food }).distinctBy { it.key }
            .filter { it.kcal > 0 && '(' !in it.name }
            .filter { t -> own.none { it.key == t.key } }
            .mapNotNull { spoken(it, text, it.key in fav) }
    }

    private fun spoken(t: FoodTemplate, text: String, favorite: Boolean): Spoken? {
        val a = AmountEdit.forEntry(t.name, t.kcal, t.proteinG, t.carbsG, t.fatG, null, t.sugarG)
        if (a.realGrams && !favorite) return null
        val words = Portions.nameWords(a.base)
        val saidGrams = words.firstNotNullOfOrNull { Portions.spokenAmount(text, it) }
        val said = words.firstNotNullOfOrNull { Portions.spokenCount(text, it) }
        val unit = a.units[a.unitIndex]
        val grams = when {
            !a.realGrams -> {
                // Gewicht unbekannt: „300 g Auflauf“ lässt sich nicht umrechnen
                if (saidGrams != null) return null
                // „Brötchen“ ohne Menge gemerkt: Waren das eins oder zwei? Dann rechnet lieber die Tabelle
                if (said != null && said != 1.0 && Portions.countUnit(a.base) != null) return null
                (said ?: a.count) * unit.grams
            }
            saidGrams != null -> saidGrams
            said != null && unit.grams > 1 -> said * unit.grams
            else -> (said ?: 1.0) * a.count * unit.grams
        }
        val f = grams / 100
        val name = if (a.realGrams) a.base else AmountEdit.label(a.base, grams / unit.grams, unit)
        return Spoken(
            a.base,
            FoodItem(name, if (a.realGrams) grams else 0.0, a.per.kcal * f, a.per.protein * f, a.per.carbs * f, a.per.fat * f, ref = REF + a.base, sugarG = a.per.sugar * f),
        )
    }

    /** Gerichte wie eigene Lebensmittel behandeln, damit dieselbe Namenssuche ([OwnFoods.recognize]) gilt. */
    fun asOwn(spoken: List<Spoken>): List<OwnFood> = spoken.map { OwnFood(0, it.base, 0.0) }

    /** Nach dem Erkennen: die Werte der gefundenen Gerichte einsetzen. */
    fun values(a: FoodAnalysis, spoken: List<Spoken>): FoodAnalysis {
        if (spoken.isEmpty()) return a
        val byRef = spoken.associateBy { OwnFoods.REF + it.base }
        return a.copy(items = a.items.map { byRef[it.ref]?.item ?: it })
    }
}
