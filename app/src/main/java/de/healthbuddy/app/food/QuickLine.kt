package de.healthbuddy.app.food

import de.healthbuddy.app.ai.Bls
import de.healthbuddy.app.ai.NutritionTable

/**
 * Eine getippte Zeile wie „lachs 150 kartoffeln 250 salat“ ohne KI in Lebensmittel zerlegen.
 * Eigene Lebensmittel und Gerichte gehen vor, danach zählt die Nährwerttabelle.
 */
internal object QuickLine {
    data class Part(val name: String, val amount: Double?, val unit: String?)

    private val TOKEN = Regex("(\\d+(?:[.,]\\d+)?)\\s*(g|gramm|ml|stück|scheiben?)?(?=\\s|,|$)|([^\\s,\\d]+)|(,)", RegexOption.IGNORE_CASE)

    fun split(line: String): List<Part> {
        val out = mutableListOf<Part>()
        var words = mutableListOf<String>()
        var lead: Pair<Double, String?>? = null
        fun flush(n: Double? = null, u: String? = null) {
            if (words.isNotEmpty()) out += Part(words.joinToString(" "), n ?: lead?.first, if (n != null) u else lead?.second)
            words = mutableListOf(); lead = null
        }
        for (m in TOKEN.findAll(line.trim())) {
            val num = m.groupValues[1].replace(',', '.').toDoubleOrNull()
            val word = m.groupValues[3]
            when {
                num != null && words.isEmpty() -> lead = num to m.groupValues[2].lowercase().ifBlank { null }
                // „2 eier 150 lachs“: die Menge steht vorn, also gehört die nächste Zahl zum nächsten Namen
                num != null && lead != null -> { flush(); lead = num to m.groupValues[2].lowercase().ifBlank { null } }
                num != null -> flush(num, m.groupValues[2].lowercase().ifBlank { null })
                m.groupValues[4].isNotEmpty() || word.lowercase() in setOf("und", "plus", "+") -> flush()
                word.isNotBlank() -> words += word
            }
        }
        flush()
        return out
    }

    /** Ein Teil mit Nährwerten, oder null, wenn das Lebensmittel unbekannt ist. */
    fun resolve(p: Part, own: List<OwnFood>, dishes: List<FoodTemplate>): FoodTemplate? {
        val mine = OwnFoods.find(own, p.name) ?: OwnFoods.search(own, p.name, 1).firstOrNull()
        val dish = dishes.firstOrNull { it.key == p.name.lowercase() } ?: dishes.firstOrNull { d -> p.name.length >= 4 && d.key.startsWith(p.name.lowercase()) }
        // ohne Mengenangabe: so wie zuletzt gegessen
        if (dish != null && p.amount == null) return dish
        val baked = if (mine == null) Bakery.named(p.name) else null
        val per = mine?.per100 ?: NutritionTable.lookup(p.name) ?: baked?.per100 ?: Bls.lookup(p.name)?.per100
        if (per == null) return dish?.let { scale(it, p) }
        val name = mine?.name ?: p.name.replaceFirstChar { it.uppercase() }
        val units = Portions.unitsFor(name)
        val piece = units.firstOrNull { it.grams > 1.0 }
        val pieces = p.unit?.startsWith("st") == true || p.unit?.startsWith("sch") == true || (p.unit == null && p.amount != null && p.amount <= 12 && piece != null)
        val unit = if ((pieces || p.amount == null) && piece != null) piece else Portions.gramUnit(name)
        val count = p.amount ?: if (piece != null) 1.0 else baked?.servingG ?: 100.0
        val f = count * unit.grams / 100
        return FoodTemplate(AmountEdit.label(name, count, unit), per.kcal * f, per.protein * f, per.carbs * f, per.fat * f, sugarG = per.sugar * f)
    }

    /** Was gerade gesucht wird; [grams] nur, wenn sie eindeutig dabeistehen („skyr 200“). */
    data class Ask(val name: String, val grams: Double?)

    /** null, wenn zu wenig dasteht oder mehrere Sachen auf einmal; die legt „Dazulegen“ zusammen dazu. */
    fun ask(line: String): Ask? {
        val p = split(line).singleOrNull() ?: return null
        val weighed = p.unit == "g" || p.unit == "gramm" || p.unit == "ml" || (p.unit == null && (p.amount ?: 0.0) > 12)
        return Ask(p.name, p.amount?.takeIf { weighed && it > 0 }).takeIf { it.name.length >= 2 }
    }

    /** Selbst Angelegtes und schon Gegessenes, mit der letzten Menge; jedes nur einmal. */
    fun mine(a: Ask, own: List<OwnFood>, eaten: List<FoodTemplate>, limit: Int = 3): List<FoodTemplate> {
        val q = a.name.lowercase()
        val dishes = eaten.distinctBy { it.key }
        val saved = OwnFoods.search(own, q, limit) { f -> dishes.firstOrNull { it.key == f.key }?.count ?: 0 }
        val first = saved.map { f -> dishes.firstOrNull { it.key == f.key } ?: portion(f.name, f.per100, a.grams) }
        val rest = dishes.filter { t -> first.none { it.key == t.key } && (t.key.startsWith(q) || t.key.split(' ', ',', '-').any { it.startsWith(q) } || (q.length >= 4 && q in t.key)) }
        return (first + rest).take(limit).map { t -> if (a.grams == null) t else scale(t, Part(a.name, a.grams, "g")) }
    }

    /** Eine Portion mit Menge im Namen: [grams], sonst ein übliches Stück, sonst 100 g. */
    fun portion(name: String, per: NutritionTable.Per100, grams: Double?): FoodTemplate {
        val piece = Portions.unitsFor(name).firstOrNull { it.grams > 1.0 }.takeIf { grams == null }
        val g = grams ?: piece?.grams ?: 100.0
        val f = g / 100
        return FoodTemplate(
            if (piece != null) AmountEdit.label(name, 1.0, piece) else AmountEdit.label(name, g, Portions.gramUnit(name)),
            per.kcal * f, per.protein * f, per.carbs * f, per.fat * f, sugarG = per.sugar * f,
        )
    }

    /**
     * Womit das Einstellen der Menge beginnt: so viel wie beim letzten Mal ([eaten]), sonst eine übliche Portion.
     * Gerechnet wird immer mit [per], auch wenn die Werte seitdem geändert wurden.
     */
    fun start(name: String, per: NutritionTable.Per100, eaten: List<FoodTemplate>, usualG: Double? = null): FoodTemplate {
        val n = name.trim()
        val last = eaten.firstOrNull { it.key == n.lowercase() }?.let { Amounts(it) }?.takeIf { it.sure } ?: return portion(n, per, usualG)
        val f = last.count * last.unit.grams / 100
        return FoodTemplate(AmountEdit.label(n, last.count, last.unit), per.kcal * f, per.protein * f, per.carbs * f, per.fat * f, sugarG = per.sugar * f)
    }

    /** Übliche Menge eines Produkts in Gramm: laut Packung, sonst wie bei ähnlichen Lebensmitteln. */
    fun usual(p: Product): Double = p.usualG ?: Protein.usualGrams(p.name)

    private fun scale(t: FoodTemplate, p: Part): FoodTemplate {
        val a = Amounts(t)
        return if (p.amount != null && a.unit.grams <= 1.0) a.with(p.amount) else t
    }
}

/** Menge eines gesammelten Lebensmittels ablesen und anteilig ändern. */
internal class Amounts(val food: FoodTemplate) {
    private val a = AmountEdit.forEntry(food.name, food.kcal, food.proteinG, food.carbsG, food.fatG, NutritionTable.lookup(AmountEdit.split(food.name).base), food.sugarG)
    val base: String get() = a.base
    private val said = AmountEdit.split(food.name)
    private val word = said.unitWord?.lowercase()
    private val typed = said.number?.takeIf { it > 0 && word != null }
    private val known = a.units[a.unitIndex].takeIf { u -> u.singular.equals(word, true) || u.plural.equals(word, true) }
    /** Die Menge steht so da, wie sie eingetragen wurde: „150 g“ wird nicht zu „1 Filet“ und „1 Schale“ nicht zu geschätzten Gramm. */
    val count: Double = if (known != null) a.count else typed ?: 1.0
    val unit: PortionUnit = when {
        known != null -> known
        typed == null || word == null -> AmountEdit.PORTION
        word in setOf("g", "gramm", "ml", "milliliter") -> Portions.gramUnit(a.base)
        else -> PortionUnit(said.unitWord!!, said.unitWord, 100.0)
    }
    val grams: Boolean get() = unit.grams <= 1.0
    /** false: „1 Schale“, das Gewicht ist nur angenommen. */
    val sure: Boolean = grams || known != null
    /** „150 g“, „2 Stück“, „1 Portion“ */
    val text: String get() = if (grams) "${Math.round(count)} ${Units.short(base)}" else "${Portions.formatCount(count)} ${unit.label(count)}"
    /** Übliche Mengen zum Antippen. */
    val quick: List<Double> get() = if (grams) listOf(100.0, 125.0, 150.0, 200.0) else listOf(0.5, 1.0, 2.0, 3.0)
    val step: Double get() = if (grams) 10.0 else 0.5

    fun with(n: Double): FoodTemplate = if (n <= 0 || count <= 0) food else scaled(n / count, n, unit)

    /** [f]-mal so viel, im Namen steht [n] [u]. */
    fun scaled(f: Double, n: Double, u: PortionUnit): FoodTemplate {
        return food.copy(
            name = AmountEdit.label(base, n, u), kcal = food.kcal * f, proteinG = food.proteinG * f, carbsG = food.carbsG * f, fatG = food.fatG * f, sugarG = food.sugarG * f, extra = food.extra?.scaled(f),
        )
    }
}
