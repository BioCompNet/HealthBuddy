package de.healthbuddy.app.food

import de.healthbuddy.app.ai.NutritionTable.Per100

/** Eine Sorte eines Lebensmittels mit Nährwerten pro 100 g bzw. 100 ml. */
internal data class Variant(val name: String, val per100: Per100, val keys: List<String> = emptyList())

/**
 * Lebensmittel, die es in verschiedenen Fettstufen oder Sorten gibt. Sagt man nur „Quark“ oder
 * „Milch“, kann man im Dialog die Sorte wählen. Werte: Bundeslebensmittelschlüssel und übliche
 * Packungsangaben, gerundet.
 */
internal object Variants {
    private data class Group(val heads: List<String>, val exclude: List<String>, val variants: List<Variant>)

    private val groups = listOf(
        Group(
            listOf("quark", "skyr"), emptyList(),
            listOf(
                Variant("Magerquark", Per100(67.0, 12.0, 4.0, 0.2), listOf("mager")),
                Variant("Speisequark 20 %", Per100(109.0, 12.5, 3.5, 5.0), listOf("20")),
                Variant("Speisequark 40 %", Per100(160.0, 11.0, 3.0, 11.4), listOf("40", "sahnequark")),
                Variant("Skyr", Per100(63.0, 11.0, 4.0, 0.2), listOf("skyr")),
            ),
        ),
        Group(
            listOf("milch"), listOf("milchreis", "milchshake", "milchschokolade", "milchbrötchen", "milchschnitte", "kondensmilch"),
            listOf(
                Variant("Magermilch 0,3 %", Per100(35.0, 3.4, 4.8, 0.3), listOf("mager", "entrahmt", "0,3")),
                Variant("Fettarme Milch 1,5 %", Per100(47.0, 3.4, 4.8, 1.5), listOf("fettarm", "1,5", "halbfett")),
                Variant("Vollmilch 3,5 %", Per100(64.0, 3.3, 4.8, 3.5), listOf("voll", "3,5", "3,8")),
                Variant("Haferdrink", Per100(46.0, 1.0, 6.7, 1.5), listOf("hafer")),
                Variant("Sojadrink", Per100(39.0, 3.3, 2.5, 1.8), listOf("soja")),
                Variant("Mandeldrink", Per100(24.0, 0.5, 3.0, 1.1), listOf("mandel")),
            ),
        ),
        Group(
            listOf("joghurt", "jogurt"), listOf("joghurtdrink"),
            listOf(
                Variant("Magerjoghurt 0,1 %", Per100(35.0, 4.3, 4.0, 0.1), listOf("mager", "0,1")),
                Variant("Joghurt 1,5 %", Per100(47.0, 3.5, 4.5, 1.5), listOf("1,5", "fettarm")),
                Variant("Joghurt 3,5 %", Per100(65.0, 3.5, 4.5, 3.5), listOf("3,5", "voll", "natur")),
                Variant("Griechischer Joghurt 10 %", Per100(120.0, 4.0, 4.0, 10.0), listOf("griech")),
                Variant("Skyr", Per100(63.0, 11.0, 4.0, 0.2), listOf("skyr")),
            ),
        ),
        Group(
            listOf("sahne", "schmand"), listOf("sahnequark", "sahnetorte"),
            listOf(
                Variant("Kochsahne 15 %", Per100(160.0, 3.0, 4.0, 15.0), listOf("koch", "15")),
                Variant("Schlagsahne 30 %", Per100(300.0, 2.4, 3.0, 31.0), listOf("schlag", "30")),
                Variant("Saure Sahne 10 %", Per100(115.0, 3.0, 4.0, 10.0), listOf("saure", "sauer")),
                Variant("Schmand 24 %", Per100(240.0, 2.5, 3.5, 24.0), listOf("schmand")),
            ),
        ),
        Group(
            listOf("frischkäse"), listOf("körnig"),
            listOf(
                Variant("Frischkäse Doppelrahm", Per100(250.0, 6.0, 3.0, 24.0), listOf("doppelrahm")),
                Variant("Frischkäse leicht", Per100(160.0, 8.0, 4.0, 12.0), listOf("leicht", "light")),
                Variant("Frischkäse 0,2 %", Per100(70.0, 12.0, 4.0, 0.2), listOf("0,2", "mager")),
            ),
        ),
        Group(
            listOf("hack", "hackfleisch", "gehacktes"), emptyList(),
            listOf(
                Variant("Rinderhack", Per100(210.0, 20.0, 0.0, 15.0), listOf("rind")),
                Variant("Hack gemischt", Per100(250.0, 18.0, 0.0, 20.0), listOf("gemischt", "halb")),
                Variant("Schweinehack", Per100(260.0, 17.0, 0.0, 21.0), listOf("schwein")),
                Variant("Tatar", Per100(115.0, 21.0, 0.0, 3.0), listOf("tatar")),
                Variant("Geflügelhack", Per100(150.0, 20.0, 0.0, 8.0), listOf("geflügel", "pute", "hähnchen")),
            ),
        ),
        Group(
            listOf("mozzarella"), emptyList(),
            listOf(
                Variant("Mozzarella", Per100(250.0, 18.0, 1.0, 19.0), listOf("normal")),
                Variant("Mozzarella light", Per100(160.0, 19.0, 1.0, 9.0), listOf("light", "leicht")),
            ),
        ),
        Group(
            listOf("cola"), emptyList(),
            listOf(
                Variant("Cola", Per100(42.0, 0.0, 10.6, 0.0), listOf("normal")),
                Variant("Cola Zero", Per100(0.3, 0.0, 0.0, 0.0), listOf("zero", "light", "diät")),
            ),
        ),
        Group(
            listOf("butter"), listOf("erdnussbutter", "nussbutter", "butterkeks", "buttermilch", "butterbrot"),
            listOf(
                Variant("Butter", Per100(740.0, 0.7, 0.6, 83.0), listOf("normal")),
                Variant("Halbfettbutter", Per100(380.0, 3.0, 2.0, 40.0), listOf("halbfett", "leicht", "light")),
            ),
        ),
    )

    private fun group(name: String): Group? {
        val n = name.lowercase()
        // „Kaffee mit Milch“ ist Kaffee, keine Milch: nur der Teil vor „mit“ zählt
        val words = n.substringBefore(" mit ").split(' ', ',', '-', '/', '(', ')').filter { it.isNotBlank() }
        return groups.firstOrNull { g ->
            g.exclude.none { n.contains(it) } && words.any { w -> g.heads.any { h -> w.endsWith(h) } }
        }
    }

    /** Alle Sorten für ein Lebensmittel, leer wenn es keine gibt. */
    fun forName(name: String): List<Variant> = group(name)?.variants.orEmpty()

    /** Sorte, die der Name schon eindeutig nennt („Magerquark“), sonst null. */
    fun matching(name: String): Variant? {
        val n = name.lowercase()
        val list = forName(name)
        list.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }?.let { return it }
        return list.filter { v -> v.keys.any { k -> k != "normal" && n.contains(k) } }.singleOrNull()
    }
}
