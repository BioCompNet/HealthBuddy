package de.healthbuddy.app.food

import de.healthbuddy.app.ai.Bls

/**
 * Lose Ware vom Bäcker und aus dem Backshop (assets/baecker.tsv). Dafür gibt es keine Packung und keinen Strichcode:
 * Die Nährwerte sind Durchschnittswerte aus dem BLS, teils gemischt („Hefezopf mit Marzipanfüllung“), die Größen übliche
 * Gewichte. Nach außen sieht jede Sache aus wie ein Supermarkt-Produkt, damit Menge und Merken genauso gehen.
 */
object Bakery {
    const val SHOP = "Bäcker"

    private class Item(val product: Product, val words: List<String>, val heads: List<String>, val code: String?)

    @Volatile private var items: List<Item> = emptyList()
    val size: Int get() = items.size

    private val ASKED = setOf("backer", "backerei", "backshop")
    /** Beschreibt nur die Füllung: „käse“ meint Käse und nicht zuerst die Käsestange. */
    private val EXTRA = setOf("mit", "kase", "butter", "nuss", "mohn", "pudding", "marzipan", "pizza", "wurst", "im", "in", "vom", "teig", "turkische", "weisser", "schlafrock", "blatterteig")
    private val PLURAL = mapOf("Scheibe" to "Scheiben", "ganzer Zopf" to "ganze Zöpfe", "ganzes Baguette" to "ganze Baguettes", "ganzes Ciabatta" to "ganze Ciabattas", "ganzes Fladenbrot" to "ganze Fladenbrote")

    private fun words(s: String) = Products.fold(s).replace("-", "").split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }

    /** Braucht den geladenen BLS; Zeilen mit unbekanntem BLS-Schlüssel fallen weg (BakeryTest prüft, dass es keine gibt). */
    fun load(lines: Sequence<String>) {
        if (items.isNotEmpty() || !Bls.isLoaded) return
        items = lines.filter { it.isNotBlank() && !it.startsWith("#") }.mapNotNull(::parse).toList()
    }

    private fun parse(line: String): Item? {
        val p = line.split('|'); if (p.size < 4) return null
        val mix = p[3].split(',').map { it.trim().split(' ') }.map { (Bls.coded(it[0]) ?: return null) to (it.getOrNull(1)?.toDouble() ?: 100.0) / 100 }
        fun sum(v: (Bls.Food) -> Double) = mix.sumOf { (f, part) -> v(f) * part }
        val name = p[0]; val look = emoji(name)
        val sizes = p[2].split(',').map { it.trim() }.map { s -> s.substringBeforeLast(' ').let { PortionUnit(it, PLURAL[it] ?: it, s.substringAfterLast(' ').toDouble(), look) } }
        val product = Product("", name, "", listOf(SHOP), sum { it.kcal }, sum { it.protein }, sum { it.carbs }, sum { it.fat }, sum { it.sugar }, sizes.first().grams, sizes = sizes, note = p.getOrElse(4) { "" })
        val own = words(name); val also = words(p[1])
        return Item(product, own + also, (own.take(1) + also) - EXTRA, mix.singleOrNull()?.first?.code)
    }

    private fun emoji(name: String): String = name.lowercase().let { n ->
        when {
            "brezel" in n || "laugen" in n && "croissant" !in n -> "🥨"
            "leberkäse" in n || "würstchen" in n -> "🌭"
            listOf("pizza", "flammkuchen", "lahmacun", "zwiebelkuchen", "quiche").any { it in n } -> "🍕"
            "berliner" in n || "donut" in n || "bällchen" in n || "spritzkuchen" in n -> "🍩"
            "muffin" in n -> "🧁"
            "waffel" in n -> "🧇"
            listOf("kuchen", "torte", "stich", "eierschecke", "welle", "kranz", "gugelhupf", "strudel").any { it in n } && "rosenkuchen" !in n && "butterkuchen" !in n -> "🍰"
            listOf("amerikaner", "nussecke", "makrone", "florentiner", "brownie", "schweineohr").any { it in n } -> "🍪"
            "zopf" in n || "brötchen" in n || "baguette" in n || "ciabatta" in n -> "🥖"
            "brot" in n || "stuten" in n || "stollen" in n || "pumpernickel" in n || "brioche" in n -> "🍞"
            else -> "🥐"
        }
    }

    /** „bäcker“ oder „hefezopf bäcker“: nur dort suchen. */
    fun asked(query: String): Boolean = words(query).any { it in ASKED }

    /** Treffer, die passendsten zuerst; „bäcker“ allein zeigt alles. */
    fun search(query: String, limit: Int = 3): List<Product> = ranked(query).take(limit).map { it.product }

    private fun ranked(query: String): List<Item> {
        val asked = asked(query); val q = words(query).filter { it !in ASKED && it != "vom" }
        if (q.isEmpty()) return if (asked) items else emptyList()
        if (q.sumOf { it.length } < 2) return emptyList()
        return items.mapNotNull { i ->
            val name = words(i.product.name); var score = 0
            for (w in q) score += when {
                name.first() == w -> 60
                w in name -> 50
                w in i.words -> 45
                name.first().startsWith(w) -> 40
                i.words.any { it.startsWith(w) } -> 30
                w.length >= 4 && i.words.any { w in it } -> 15
                else -> return@mapNotNull null
            }
            i to score - name.size
        }.sortedByDescending { it.second }.map { it.first }
    }

    /** Ist klar Gebäck gemeint („hefezopf“, „brötch“)? Dann steht der Bäcker über den allgemeinen Lebensmitteln, bei „käse“ darunter. */
    fun meant(query: String): Boolean {
        val w = words(query).firstOrNull { it !in ASKED } ?: return asked(query)
        return w.length >= 4 && items.any { i -> i.heads.any { it.startsWith(w) && it.length - w.length <= 3 } }
    }

    /** BLS-Schlüssel, die schon als Bäcker-Sache dastehen und nicht doppelt erscheinen sollen. */
    fun covered(query: String): Set<String> = ranked(query).mapNotNull { it.code }.toSet()

    fun named(name: String): Product? = OwnFoods.key(name).let { k -> items.firstOrNull { OwnFoods.key(it.product.name) == k }?.product }
}
