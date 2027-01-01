package de.healthbuddy.app.food

import de.healthbuddy.app.ai.Bls
import de.healthbuddy.app.ai.NutritionTable
import kotlin.math.abs
import kotlin.math.roundToInt

/** Ein Maß zum Antippen: „Handvoll 25 g“, „Packung 150 g“ oder mit [part] 0,5 „½ Filet 75 g“. */
internal data class Measure(val unit: PortionUnit, val part: Double = 1.0) {
    val grams: Double get() = unit.grams * part
    val whole: Boolean get() = part == 1.0
    fun label(n: Int): String = if (whole) (if (n == 1) unit.singular else "$n ${unit.plural}") else "½ ${unit.singular.replace(Regex("^ganzer? |^ganzes "), "")}"
    /** „1 Handvoll“, „2 Handvoll“, „½ Filet“ */
    fun text(n: Int): String = if (whole) "$n ${unit.label(n.toDouble())}" else label(n)
    val emoji: String get() = when {
        unit.singular == "Handvoll" -> "🤏"
        unit.emoji.isNotBlank() -> unit.emoji
        else -> "🍽️"
    }
}

/** Alltagsmaße, passend zum Lebensmittel, damit man beim Einstellen der Menge nicht in Gramm denken muss. */
internal object Measures {
    private val PACKS = setOf("Packung", "Tüte", "Tafel", "Dose", "ganze Pizza")
    private val SIDES = setOf("Portion", "Teller", "Kartoffel")
    private val HAND = PortionUnit("Handvoll", "Handvoll", 30.0, "🤏")
    private val SPOON = PortionUnit("Esslöffel", "Esslöffel", 15.0, "🥄")
    private val FIST = PortionUnit("Faust", "Fäuste", 150.0, "✊")
    private val PLATE = PortionUnit("Teller", "Teller", 300.0, "🍽️")
    private val DRINKS = listOf(PortionUnit("Tasse", "Tassen", 200.0, "☕"), PortionUnit("Glas", "Gläser", 250.0, "🥛"), PortionUnit("Flasche", "Flaschen", 500.0, "🍶"))
    private val SKYR = listOf(PortionUnit("Esslöffel", "Esslöffel", 30.0, "🥄"), PortionUnit("Schale", "Schalen", 150.0, "🥣"))
    private const val MOST = 4

    fun of(base: String, product: Product? = null): List<Measure> {
        // vom Bäcker: Scheibe, halber und ganzer Zopf, oder Stück und halbes Stück
        if (product != null && product.sizes.isNotEmpty()) {
            val all = product.sizes.map { Measure(it) }
            return (all + all.last().copy(part = 0.5)).filter { it.whole || it.grams >= 20 }.distinctBy { it.grams.roundToInt() }.sortedBy { it.grams }.take(MOST)
        }
        val known = Portions.unitsFor(base).filter { it.grams > 1.0 }.ifEmpty { if ("skyr" in base.lowercase()) SKYR else emptyList() }
        val pack = product?.packG?.takeIf { it > 0 }
        // „Tüte“ und „Tafel“ behalten ihren Namen, wiegen aber so viel, wie auf der Packung steht
        val real = listOfNotNull(
            product?.servingG?.takeIf { it >= 2 && it != pack }?.let { PortionUnit("Portion", "Portionen", it, "🍽️") },
            pack?.takeIf { it in 2.0..1000.0 }?.let { g -> (known.firstOrNull { it.singular in PACKS } ?: PortionUnit("Packung", "Packungen", g, "📦")).copy(grams = g) },
        )
        val names = real.map { it.singular }
        val list = (known.filter { it.singular !in names && (pack == null || it.singular !in PACKS) } + real).distinctBy { it.grams.roundToInt() }.toMutableList()
        val more = when {
            known.isEmpty() -> if (product?.liquid ?: Units.isLiquid(base)) DRINKS else listOf(HAND, SPOON, FIST, PLATE)
            known.first().singular in SIDES -> listOf(FIST, PLATE)
            else -> emptyList()
        }
        more.forEach { m -> if (list.size < MOST && list.none { it.singular == m.singular || it.grams.roundToInt() == m.grams.roundToInt() }) list += m }
        val all = list.map { Measure(it) }
        val half = all.singleOrNull()?.takeIf { it.grams >= 40 }?.copy(part = 0.5)
        return (all + listOfNotNull(half)).sortedBy { it.grams }.take(MOST)
    }

    /** Gramm der jetzigen Menge; null, wenn nur „1 Schale“ oder „1 Portion“ ohne Gewicht bekannt ist. */
    fun grams(a: Amounts): Double? {
        if (a.unit != AmountEdit.PORTION) return if (a.sure) a.count * a.unit.grams else null
        // „Reis, 1 Portion“: die übliche Portion nur dann, wenn die Kalorien dazu passen
        val u = Portions.unitsFor(a.base).firstOrNull { it.singular == "Portion" } ?: return null
        val per = NutritionTable.lookup(a.base) ?: Bls.lookup(a.base)?.per100 ?: return null
        val g = a.count * u.grams; val kcal = per.kcal * g / 100
        return g.takeIf { kcal > 0 && abs(a.food.kcal - kcal) / kcal < 0.03 }
    }

    /** Wie oft das Maß genau hineinpasst, sonst null. */
    private fun times(m: Measure, grams: Double): Int? {
        val n = (grams / m.grams).roundToInt()
        return n.takeIf { it in 1..(if (m.whole) 20 else 1) && abs(it * m.grams - grams) <= 0.51 }
    }

    /** Das markierte Maß: das zuletzt angetippte ([tapped]), sonst das, das am seltensten hineinpasst. */
    fun active(list: List<Measure>, grams: Double, tapped: Measure? = null): Pair<Measure, Int>? {
        tapped?.takeIf { it in list }?.let { m -> times(m, grams)?.let { return m to it } }
        return list.mapNotNull { m -> times(m, grams)?.let { m to it } }.minByOrNull { it.second }
    }

    /** Antippen stellt das Maß ein; ist es schon gewählt, kommt noch eins dazu. */
    fun tap(a: Amounts, m: Measure, now: Pair<Measure, Int>?): FoodTemplate {
        val g = grams(a) ?: return a.food
        val n = if (now?.first == m && m.whole) now.second + 1 else 1
        // Gezähltes bleibt gezählt („2 Scheiben“), alles andere steht in Gramm da, so wie am Rad
        return if (!a.grams && m.unit in Portions.unitsFor(a.base)) a.scaled(n * m.grams / g, n * m.part, m.unit)
        else a.scaled(n * m.grams / g, n * m.grams, Portions.gramUnit(a.base))
    }

    /** Dieselbe Menge in Gramm, zum genauen Einstellen. */
    fun inGrams(a: Amounts): FoodTemplate = grams(a)?.let { a.scaled(1.0, it, Portions.gramUnit(a.base)) } ?: a.food
}
