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
        val per = mine?.per100 ?: NutritionTable.lookup(p.name) ?: Bls.lookup(p.name)?.per100
        if (per == null) return dish?.let { scale(it, p) }
        val name = mine?.name ?: p.name.replaceFirstChar { it.uppercase() }
        val units = Portions.unitsFor(name)
        val piece = units.firstOrNull { it.grams > 1.0 }
        val pieces = p.unit?.startsWith("st") == true || p.unit?.startsWith("sch") == true || (p.unit == null && p.amount != null && p.amount <= 12 && piece != null)
        val unit = if ((pieces || p.amount == null) && piece != null) piece else Portions.gramUnit(name)
        val count = p.amount ?: if (piece != null) 1.0 else 100.0
        val f = count * unit.grams / 100
        return FoodTemplate(AmountEdit.label(name, count, unit), per.kcal * f, per.protein * f, per.carbs * f, per.fat * f, sugarG = per.sugar * f)
    }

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
    /** „150 g“, „2 Stück“, „1 Portion“ */
    val text: String get() = if (grams) "${Math.round(count)} ${Units.short(base)}" else "${Portions.formatCount(count)} ${unit.label(count)}"
    /** Übliche Mengen zum Antippen. */
    val quick: List<Double> get() = if (grams) listOf(100.0, 125.0, 150.0, 200.0) else listOf(0.5, 1.0, 2.0, 3.0)
    val step: Double get() = if (grams) 10.0 else 0.5

    fun with(n: Double): FoodTemplate {
        if (n <= 0 || count <= 0) return food
        val f = n / count
        return food.copy(
            name = AmountEdit.label(base, n, unit), kcal = food.kcal * f, proteinG = food.proteinG * f, carbsG = food.carbsG * f, fatG = food.fatG * f, sugarG = food.sugarG * f,
        )
    }
}
