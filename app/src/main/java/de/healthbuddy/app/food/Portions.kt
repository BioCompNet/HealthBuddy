package de.healthbuddy.app.food

/** Eine Portionseinheit, z. B. "Scheibe" mit 25 g. */
data class PortionUnit(val singular: String, val plural: String, val grams: Double, val emoji: String = "") {
    fun label(count: Double): String = if (count == 1.0) singular else plural
}

/**
 * Übliche Portionsgrößen für häufige Lebensmittel (Durchschnittswerte aus deutschen Packungen
 * und Nährwerttabellen). Damit kann man "2 Scheiben Käse" antippen statt Gramm zu schätzen.
 */
object Portions {

    private val GRAM = PortionUnit("Gramm", "Gramm", 1.0)
    private val ML = PortionUnit("Milliliter", "Milliliter", 1.0)

    private val table: List<Pair<List<String>, List<PortionUnit>>> = listOf(
        listOf("käse", "gouda", "emmentaler") to listOf(PortionUnit("Scheibe", "Scheiben", 25.0, "🧀"), PortionUnit("Packung", "Packungen", 150.0, "📦")),
        listOf("salami") to listOf(PortionUnit("Scheibe", "Scheiben", 8.0, "🍕"), PortionUnit("Packung", "Packungen", 100.0, "📦")),
        listOf("schinken") to listOf(PortionUnit("Scheibe", "Scheiben", 20.0, "🥓"), PortionUnit("Packung", "Packungen", 100.0, "📦")),
        listOf("leberwurst") to listOf(PortionUnit("Brot-Portion", "Brot-Portionen", 20.0, "🍞")),
        listOf("vollkornbrot") to listOf(PortionUnit("Scheibe", "Scheiben", 50.0, "🍞")),
        listOf("toast") to listOf(PortionUnit("Scheibe", "Scheiben", 25.0, "🍞")),
        listOf("brot") to listOf(PortionUnit("Scheibe", "Scheiben", 45.0, "🍞")),
        listOf("vollkornbrötchen") to listOf(PortionUnit("Stück", "Stück", 70.0, "🥖")),
        listOf("brötchen", "semmel", "schrippe") to listOf(PortionUnit("Stück", "Stück", 60.0, "🥖")),
        listOf("croissant") to listOf(PortionUnit("Stück", "Stück", 60.0, "🥐")),
        listOf("ei", "eier") to listOf(PortionUnit("Ei", "Eier", 60.0, "🥚")),
        listOf("butter", "margarine") to listOf(PortionUnit("Brot-Portion", "Brot-Portionen", 8.0, "🧈"), PortionUnit("Teelöffel", "Teelöffel", 5.0, "🥄")),
        listOf("marmelade", "konfitüre", "honig", "nutella", "nuss-nougat") to listOf(PortionUnit("Teelöffel", "Teelöffel", 10.0, "🥄"), PortionUnit("Brot-Portion", "Brot-Portionen", 20.0, "🍞")),
        listOf("erdnussbutter", "nussbutter", "mandelmus", "nussmus") to listOf(PortionUnit("Esslöffel", "Esslöffel", 15.0, "🥄")),
        listOf("frischkäse", "hüttenkäse", "körniger frischkäse") to listOf(PortionUnit("Esslöffel", "Esslöffel", 30.0, "🥄"), PortionUnit("Becher", "Becher", 200.0, "🥛")),
        listOf("joghurt") to listOf(PortionUnit("Becher", "Becher", 150.0, "🥛"), PortionUnit("Esslöffel", "Esslöffel", 15.0, "🥄")),
        listOf("quark") to listOf(PortionUnit("Becher", "Becher", 250.0, "🥛"), PortionUnit("Esslöffel", "Esslöffel", 30.0, "🥄")),
        listOf("milch") to listOf(PortionUnit("Glas", "Gläser", 200.0, "🥛"), PortionUnit("Schuss", "Schuss", 30.0, "☕")),
        listOf("müsli", "haferflocken") to listOf(PortionUnit("Schüssel", "Schüsseln", 50.0, "🥣"), PortionUnit("Esslöffel", "Esslöffel", 10.0, "🥄")),
        listOf("apfel") to listOf(PortionUnit("Apfel", "Äpfel", 180.0, "🍎")),
        listOf("banane") to listOf(PortionUnit("Banane", "Bananen", 120.0, "🍌")),
        listOf("orange") to listOf(PortionUnit("Orange", "Orangen", 150.0, "🍊")),
        listOf("mandarine") to listOf(PortionUnit("Mandarine", "Mandarinen", 70.0, "🍊")),
        listOf("tomate") to listOf(PortionUnit("Tomate", "Tomaten", 80.0, "🍅")),
        listOf("gurke") to listOf(PortionUnit("halbe Gurke", "halbe Gurken", 200.0, "🥒")),
        listOf("nudeln", "pasta", "spaghetti") to listOf(PortionUnit("Teller", "Teller", 250.0, "🍝")),
        listOf("reis", "basmatireis", "jasminreis", "milchreis") to listOf(PortionUnit("Portion", "Portionen", 200.0, "🍚")),
        listOf("kartoffel") to listOf(PortionUnit("Kartoffel", "Kartoffeln", 80.0, "🥔")),
        listOf("pommes") to listOf(PortionUnit("Portion", "Portionen", 150.0, "🍟")),
        listOf("bratwurst") to listOf(PortionUnit("Wurst", "Würste", 120.0, "🌭")),
        listOf("currywurst") to listOf(PortionUnit("Portion", "Portionen", 250.0, "🌭")),
        listOf("schnitzel") to listOf(PortionUnit("Schnitzel", "Schnitzel", 150.0, "🍖")),
        listOf("hähnchen", "huhn", "hühnchen", "chicken") to listOf(PortionUnit("Portion", "Portionen", 150.0, "🍗")),
        listOf("lachs") to listOf(PortionUnit("Filet", "Filets", 125.0, "🐟")),
        listOf("thunfisch") to listOf(PortionUnit("Dose", "Dosen", 150.0, "🥫")),
        listOf("pizza") to listOf(PortionUnit("ganze Pizza", "ganze Pizzen", 350.0, "🍕"), PortionUnit("Stück", "Stück", 60.0, "🍕")),
        listOf("döner") to listOf(PortionUnit("Döner", "Döner", 350.0, "🥙")),
        listOf("burger") to listOf(PortionUnit("Burger", "Burger", 230.0, "🍔")),
        listOf("schokolade") to listOf(PortionUnit("Rippe", "Rippen", 6.0, "🍫"), PortionUnit("Tafel", "Tafeln", 100.0, "🍫")),
        listOf("keks", "kekse") to listOf(PortionUnit("Keks", "Kekse", 10.0, "🍪")),
        listOf("chips") to listOf(PortionUnit("Handvoll", "Handvoll", 25.0, "✋"), PortionUnit("Tüte", "Tüten", 175.0, "🛍️")),
        listOf("nüsse", "mandeln") to listOf(PortionUnit("Handvoll", "Handvoll", 25.0, "🥜")),
        listOf("kuchen", "apfelkuchen", "marmorkuchen", "käsekuchen") to listOf(PortionUnit("Stück", "Stück", 100.0, "🍰")),
        listOf("pfannkuchen", "eierkuchen", "crepe", "crêpe") to listOf(PortionUnit("Pfannkuchen", "Pfannkuchen", 70.0, "🥞")),
        listOf("eis", "speiseeis", "eiscreme") to listOf(PortionUnit("Kugel", "Kugeln", 60.0, "🍨")),
        listOf("bier") to listOf(PortionUnit("Flasche (0,5 l)", "Flaschen (0,5 l)", 500.0, "🍺"), PortionUnit("Glas (0,3 l)", "Gläser (0,3 l)", 300.0, "🍺")),
        listOf("wein") to listOf(PortionUnit("Glas (0,2 l)", "Gläser (0,2 l)", 200.0, "🍷")),
        listOf("cola") to listOf(PortionUnit("Glas", "Gläser", 250.0, "🥤"), PortionUnit("Flasche (0,5 l)", "Flaschen (0,5 l)", 500.0, "🥤")),
        listOf("orangensaft", "apfelsaft", "saft") to listOf(PortionUnit("Glas", "Gläser", 200.0, "🧃")),
        listOf("cappuccino", "latte") to listOf(PortionUnit("Tasse", "Tassen", 200.0, "☕")),
        listOf("kakao", "heiße schokolade", "trinkschokolade") to listOf(PortionUnit("Tasse", "Tassen", 250.0, "☕")),
    )

    /** Einheiten für ein Lebensmittel (spezifische zuerst), immer mit "Gramm" am Ende; leer, wenn unbekannt. */
    fun unitsFor(name: String): List<PortionUnit> {
        val n = name.lowercase().trim()
        if (n.isEmpty()) return emptyList()
        val words = n.split(' ', '-', ',', '/', '(', ')').filter { it.isNotBlank() }
        val hit = table.firstOrNull { (keys, _) -> keys.any { k -> (' ' in k && n.contains(k)) || words.any { it == k } } }
            ?: table.filter { (keys, _) -> keys.any { k -> k.length >= 4 && words.any { it.endsWith(k) } } }
                .maxByOrNull { (keys, _) -> keys.filter { k -> words.any { it.endsWith(k) } }.maxOf { it.length } }
        return hit?.second?.plus(if (Units.isLiquid(name)) ML else GRAM) ?: emptyList()
    }

    /** Belag und Löffelmengen: im KI-Dialog lieber in Gramm als in diesen Einheiten. */
    private val SPREAD_UNITS = setOf("Brot-Portion", "Teelöffel", "Esslöffel", "Handvoll", "Portion", "Teller")

    /** Erste Einheit, in der man das Lebensmittel zählt (Brötchen, Ei, Scheibe, Glas …), sonst null. */
    fun countUnit(name: String): PortionUnit? =
        unitsFor(name).firstOrNull()?.takeIf { it.grams > 1.0 && it.singular !in SPREAD_UNITS }

    /** Typische Einheiten, die man nicht „ganz“ isst (Belag, Löffel, Gläser …). */
    private val MEASURES = setOf(
        "Scheibe", "Portion", "Brot-Portion", "Brötchen-Portion", "Teelöffel", "Esslöffel", "Handvoll", "Rippe", "Tafel",
        "Packung", "Teller", "Glas", "Tasse", "Becher", "Dose", "Tüte", "halbe Gurke", "ganze Pizza",
    )

    private val NUMBER_WORDS = mapOf(
        "ein" to 1.0, "eine" to 1.0, "einen" to 1.0, "einem" to 1.0, "zwei" to 2.0, "drei" to 3.0, "vier" to 4.0,
        "fünf" to 5.0, "sechs" to 6.0, "halb" to 0.5, "halbe" to 0.5, "halbes" to 0.5, "halben" to 0.5,
        "anderthalb" to 1.5, "eineinhalb" to 1.5,
    )

    private val AMOUNT_UNITS = mapOf(
        "g" to 1.0, "gr" to 1.0, "gramm" to 1.0, "kg" to 1000.0, "kilo" to 1000.0, "kilogramm" to 1000.0,
        "ml" to 1.0, "milliliter" to 1.0, "cl" to 10.0, "zentiliter" to 10.0, "l" to 1000.0, "liter" to 1000.0,
    )

    /**
     * Gesprochene Menge in Gramm oder Milliliter vor einem Wort: „300 ml Milch“, „200g Quark“,
     * „einen halben Liter fettarme Milch“, „0,5 l Milch“. Gibt Gramm bzw. ml zurück.
     */
    fun spokenAmount(text: String, word: String): Double? {
        val w = word.lowercase()
        val tokens = text.lowercase().split(Regex("[\\s;]+")).filter { it.isNotBlank() }
        fun num(s: String?): Double? = s?.let { it.replace(',', '.').toDoubleOrNull() ?: NUMBER_WORDS[it] }
        for (i in tokens.indices) {
            if (!tokens[i].trimEnd(',').startsWith(w)) continue
            // Einheit höchstens zwei Wörter vor dem Lebensmittel („250 ml fettarme Milch“)
            for (back in 1..3) {
                val tok = tokens.getOrNull(i - back) ?: break
                val glued = Regex("^(\\d+(?:[.,]\\d+)?)([a-z]+)$").find(tok)  // „200g“
                val (n, unit) = if (glued != null) num(glued.groupValues[1]) to glued.groupValues[2]
                else {
                    var before = num(tokens.getOrNull(i - back - 1))
                    // „einen halben Liter“
                    if (tokens.getOrNull(i - back - 1) in setOf("halben", "halbe", "halber") && num(tokens.getOrNull(i - back - 2)) != null) before = 0.5
                    before to tok
                }
                val factor = AMOUNT_UNITS[unit] ?: continue
                if (n == null) continue
                return (n * factor).takeIf { it in 1.0..5000.0 }
            }
        }
        return null
    }

    /** Gesprochene Anzahl vor einem Wort: „2 Brötchen“, „zwei große Brötchen“ → 2. */
    fun spokenCount(text: String, word: String): Double? {
        val w = word.lowercase()
        val tokens = text.lowercase().split(Regex("[\\s,;]+")).filter { it.isNotBlank() }
        fun num(s: String?) = s?.let { it.replace(',', '.').toDoubleOrNull()?.takeIf { n -> n in 0.25..50.0 } ?: NUMBER_WORDS[it] }
        for (i in tokens.indices) {
            if (!tokens[i].startsWith(w)) continue
            // direkt davor oder mit einem Eigenschaftswort dazwischen („zwei große Brötchen“)
            return num(tokens.getOrNull(i - 1)) ?: num(tokens.getOrNull(i - 2)) ?: continue
        }
        return null
    }

    /**
     * Mengen der KI an das Gesagte anpassen: „Brötchen mit Mett“ heißt 1 Brötchen (nicht 100 g),
     * „2 Brötchen mit Mett“ heißt 2 Brötchen und Mett für 2 Brötchen. kcal und Nährwerte
     * werden mit der Dichte der KI-Schätzung umgerechnet.
     */
    fun fitToSpoken(items: List<de.healthbuddy.app.ai.FoodItem>, text: String): List<de.healthbuddy.app.ai.FoodItem> {
        val t = text.lowercase()
        return items.map { item ->
            val nameWords = item.name.lowercase().split(' ', ',', '-').filter { it.length > 2 }
            // Gesagte Menge in g oder ml gilt immer: „300 ml Milch“, „200 g Magerquark“
            nameWords.firstNotNullOfOrNull { spokenAmount(t, it) }?.let { g ->
                if (item.grams > 0 && item.kcal > 0) {
                    val f = g / item.grams
                    return@map item.copy(grams = g, kcal = item.kcal * f, proteinG = item.proteinG * f, carbsG = item.carbsG * f, fatG = item.fatG * f)
                }
                return@map item.copy(grams = g)
            }
            val unit = countUnit(item.name) ?: return@map item
            if (item.grams <= 0 || item.kcal <= 0) return@map item
            val spoken = nameWords.firstNotNullOfOrNull { spokenCount(t, it) }
            val count = when {
                spoken != null -> spoken
                unit.singular !in MEASURES -> 1.0  // ganze Dinge: ein Brötchen, ein Ei, ein Apfel
                else -> countFor(item.grams, unit).coerceAtLeast(0.5)
            }
            val g = count * unit.grams
            val f = g / item.grams
            item.copy(grams = g, kcal = item.kcal * f, proteinG = item.proteinG * f, carbsG = item.carbsG * f, fatG = item.fatG * f)
        }
    }

    /** Anzahl in einer Einheit, auf halbe Stück gerundet (für "≈ 2 Scheiben"). */
    fun countFor(grams: Double, unit: PortionUnit): Double =
        if (unit.grams <= 1.0) grams else (Math.round(grams / unit.grams * 2) / 2.0)

    /** "2", "1,5" oder "½" – kurz und deutsch. */
    fun formatCount(c: Double): String = when {
        c == 0.5 -> "½"
        c % 1.0 == 0.0 -> c.toInt().toString()
        else -> String.format(java.util.Locale.GERMANY, "%.1f", c)
    }
}

/**
 * Richtige Mengeneinheit: Getränke, Suppen und andere flüssige Speisen in Milliliter, alles andere
 * in Gramm. Für die kcal-Rechnung gilt näherungsweise 1 ml ≈ 1 g.
 */
object Units {
    /** Wortenden, die etwas Flüssiges bezeichnen („Tomatensuppe“, „Vollmilch“, „Milchshake“). */
    private val LIQUID_ENDINGS = listOf(
        "milch", "shake", "kaffee", "tee", "saft", "wasser", "cola", "limo", "limonade", "bier", "wein", "sekt", "schorle",
        "suppe", "brühe", "bouillon", "smoothie", "latte", "cappuccino", "espresso", "macchiato", "kakao", "chai",
        "trinkschokolade", "drink", "getränk", "eistee", "kefir", "ayran", "lassi", "fanta", "sprite", "energy", "radler",
        "spezi", "gazpacho", "sojadrink", "haferdrink", "mandeldrink", "proteinshake",
    )
    private val LIQUID_PHRASES = listOf("heiße schokolade", "warme schokolade", "red bull", "eis tee")

    fun isLiquid(name: String): Boolean {
        val n = name.lowercase().trim()
        // Nur das Hauptwort zählt: „Müsli mit Milch“ ist fest, „Kaffee mit Milch“ flüssig
        val head = n.split(" mit ", " und ", ",", "(").first()
        if (LIQUID_PHRASES.any { head.contains(it) }) return true
        val words = head.split(' ', '-', '/').filter { it.isNotBlank() }
        return words.any { w -> LIQUID_ENDINGS.any { w.endsWith(it) } }
    }

    /** „ml“ oder „g“. */
    fun short(name: String) = if (isLiquid(name)) "ml" else "g"

    /** „Milliliter“ oder „Gramm“. */
    fun long(name: String) = if (isLiquid(name)) "Milliliter" else "Gramm"
}
