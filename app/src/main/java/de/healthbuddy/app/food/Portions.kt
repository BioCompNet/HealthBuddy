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
    /** Gramm oder Milliliter, je nachdem ob man es trinkt. */
    fun gramUnit(name: String): PortionUnit = if (Units.isLiquid(name)) ML else GRAM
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
        listOf("pommes") to listOf(PortionUnit("Portion", "Portionen", 180.0, "🍟")),
        listOf("bratwurst") to listOf(PortionUnit("Wurst", "Würste", 120.0, "🌭")),
        listOf("würstchen", "wiener", "wienerle", "frankfurter", "wiener würstchen") to listOf(PortionUnit("Würstchen", "Würstchen", 50.0, "🌭")),
        listOf("currywurst") to listOf(PortionUnit("Portion", "Portionen", 250.0, "🌭")),
        listOf("schnitzel") to listOf(PortionUnit("Schnitzel", "Schnitzel", 180.0, "🍖")),
        listOf("hähnchen", "huhn", "hühnchen", "chicken") to listOf(PortionUnit("Portion", "Portionen", 150.0, "🍗")),
        listOf("lachs") to listOf(PortionUnit("Filet", "Filets", 150.0, "🐟")),
        listOf("thunfisch") to listOf(PortionUnit("Dose", "Dosen", 150.0, "🥫")),
        listOf("pizza") to listOf(PortionUnit("ganze Pizza", "ganze Pizzen", 450.0, "🍕"), PortionUnit("Stück", "Stück", 75.0, "🍕")),
        listOf("döner") to listOf(PortionUnit("Döner", "Döner", 350.0, "🥙")),
        listOf("burger") to listOf(PortionUnit("Burger", "Burger", 230.0, "🍔")),
        listOf("schokolade") to listOf(PortionUnit("Rippe", "Rippen", 6.0, "🍫"), PortionUnit("Tafel", "Tafeln", 100.0, "🍫")),
        listOf("keks", "kekse") to listOf(PortionUnit("Keks", "Kekse", 10.0, "🍪")),
        listOf("zimtschnecke", "zimtschnecken", "franzbrötchen", "zimtbrötchen", "nussschnecke", "nussschnecken", "mohnschnecke", "mohnschnecken", "rosinenschnecke", "rosinenschnecken", "puddingschnecke", "puddingschnecken") to listOf(PortionUnit("Stück", "Stück", 90.0, "🥐")),
        listOf("plunder", "plunderteilchen", "puddingteilchen", "quarktasche", "quarktaschen", "apfeltasche", "apfeltaschen") to listOf(PortionUnit("Stück", "Stück", 100.0, "🥐")),
        listOf("brezel", "brezeln", "breze", "brezn", "laugenbrezel", "laugenbrezeln") to listOf(PortionUnit("Brezel", "Brezeln", 80.0, "🥨")),
        listOf("laugenstange", "laugenstangen", "laugenbrötchen") to listOf(PortionUnit("Stück", "Stück", 75.0, "🥨")),
        listOf("rosinenbrötchen", "milchbrötchen") to listOf(PortionUnit("Stück", "Stück", 60.0, "🥖")),
        listOf("amerikaner") to listOf(PortionUnit("Amerikaner", "Amerikaner", 70.0, "🍪")),
        listOf("quarkbällchen") to listOf(PortionUnit("Stück", "Stück", 20.0, "🍩")),
        listOf("hefezopf") to listOf(PortionUnit("Scheibe", "Scheiben", 40.0, "🍞")),
        listOf("zimtstern", "zimtsterne") to listOf(PortionUnit("Zimtstern", "Zimtsterne", 10.0, "⭐")),
        listOf("vanillekipferl") to listOf(PortionUnit("Kipferl", "Kipferl", 8.0, "🌙")),
        listOf("spekulatius") to listOf(PortionUnit("Stück", "Stück", 8.0, "🍪")),
        listOf("dominostein", "dominosteine") to listOf(PortionUnit("Stück", "Stück", 10.0, "🍫")),
        listOf("lebkuchen", "elisenlebkuchen") to listOf(PortionUnit("Stück", "Stück", 40.0, "🍪")),
        listOf("printe", "printen") to listOf(PortionUnit("Stück", "Stück", 30.0, "🍪")),
        listOf("plätzchen", "weihnachtsplätzchen", "butterplätzchen") to listOf(PortionUnit("Plätzchen", "Plätzchen", 10.0, "🍪")),
        listOf("stollen", "christstollen") to listOf(PortionUnit("Scheibe", "Scheiben", 50.0, "🍞")),
        listOf("macaron", "macarons", "makrone", "makronen") to listOf(PortionUnit("Macaron", "Macarons", 15.0, "🍪")),
        listOf("cookie", "cookies") to listOf(PortionUnit("Cookie", "Cookies", 30.0, "🍪")),
        listOf("praline", "pralinen", "trüffel") to listOf(PortionUnit("Praline", "Pralinen", 12.0, "🍫")),
        listOf("muffin", "muffins", "cupcake") to listOf(PortionUnit("Muffin", "Muffins", 85.0, "🧁")),
        listOf("donut", "donuts", "doughnut") to listOf(PortionUnit("Donut", "Donuts", 60.0, "🍩")),
        listOf("berliner", "krapfen", "kreppel", "pfannkuchen berliner") to listOf(PortionUnit("Berliner", "Berliner", 70.0, "🍩")),
        listOf("croissant", "croissants", "hörnchen") to listOf(PortionUnit("Croissant", "Croissants", 60.0, "🥐")),
        listOf("riegel", "müsliriegel", "schokoriegel", "proteinriegel") to listOf(PortionUnit("Riegel", "Riegel", 45.0, "🍫")),
        listOf("waffel", "waffeln") to listOf(PortionUnit("Waffel", "Waffeln", 60.0, "🧇")),
        listOf("frikadelle", "frikadellen", "bulette", "buletten") to listOf(PortionUnit("Frikadelle", "Frikadellen", 90.0, "🍖")),
        listOf("chips") to listOf(PortionUnit("Handvoll", "Handvoll", 25.0, "✋"), PortionUnit("Tüte", "Tüten", 175.0, "🛍️")),
        listOf("nüsse", "mandeln") to listOf(PortionUnit("Handvoll", "Handvoll", 25.0, "🥜")),
        listOf("kuchen", "apfelkuchen", "marmorkuchen", "käsekuchen") to listOf(PortionUnit("Stück", "Stück", 120.0, "🍰")),
        listOf("pfannkuchen", "eierkuchen", "crepe", "crêpe") to listOf(PortionUnit("Pfannkuchen", "Pfannkuchen", 70.0, "🥞")),
        listOf("eis", "speiseeis", "eiscreme", "vanilleeis", "schokoeis", "schokoladeneis", "erdbeereis", "stracciatella", "nusseis", "zitroneneis", "eiskugel", "kugel eis") to listOf(PortionUnit("Kugel", "Kugeln", 60.0, "🍨")),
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
        val own = customPiece(name)?.let { g ->
            val known = tableUnits(n)
            val u = known.firstOrNull { it.grams > 1.0 && it.singular !in SPREAD_UNITS }
            // selbst festgelegtes Stückgewicht zuerst
            listOf(u?.copy(grams = g) ?: PortionUnit("Stück", "Stück", g, "✋")) + known.filter { it.singular != u?.singular }.ifEmpty { listOf(gramUnit(name)) }
        }
        return own ?: tableUnits(n)
    }

    private fun tableUnits(n: String): List<PortionUnit> {
        // Das Hauptgericht bestimmt die Einheit: „Brötchen mit Quark“ ist ein Brötchen, kein Becher
        val head = n.substringBefore(" mit ")
        return matchUnits(head).ifEmpty { if (head == n) emptyList() else matchUnits(n) }
    }

    private fun matchUnits(n: String): List<PortionUnit> {
        val name = n
        if (n.isBlank()) return emptyList()
        // Bei Wörtern mit Bindestrich zählt der letzte Teil („Quark-Plunder“ = Plunder); Zusätze in Klammern nicht
        val words = n.substringBefore('(').split(' ', ',', '/').map { it.substringAfterLast('-') }.filter { it.isNotBlank() }
        // „Pizza Salami“ ist Pizza: das erste Wort bestimmt das Gericht, sonst irgendein Wort
        val hit = table.firstOrNull { (keys, _) -> keys.any { k -> ' ' in k && n.contains(k) } }
            ?: table.firstOrNull { (keys, _) -> keys.any { k -> words.firstOrNull() == k } }
            ?: table.firstOrNull { (keys, _) -> keys.any { k -> words.any { it == k } } }
            ?: table.filter { (keys, _) -> keys.any { k -> k.length >= 4 && words.any { it.endsWith(k) } } }
                .maxByOrNull { (keys, _) -> keys.filter { k -> words.any { it.endsWith(k) } }.maxOf { it.length } }
        return hit?.second?.plus(if (Units.isLiquid(name)) ML else GRAM) ?: emptyList()
    }

    // Eigene Stückgewichte („1 Zimtstern wiegt 12 g“), die man im Dialog festlegt.
    private val custom = java.util.concurrent.ConcurrentHashMap<String, Double>()
    /** Wird bei jeder Änderung mit dem neuen Text aufgerufen (zum Speichern). */
    @Volatile var onCustomChanged: ((String) -> Unit)? = null

    private fun customKey(name: String): String {
        var k = name.lowercase().trim().replace(Regex("[;=]"), " ").replace(Regex("\\s+"), " ")
        if (k.length > 5) k = k.removeSuffix("en").removeSuffix("e").removeSuffix("n").removeSuffix("s")
        return k
    }

    fun customPiece(name: String): Double? = if (name.isBlank()) null else custom[customKey(name)]

    fun setCustomPiece(name: String, grams: Double) {
        if (name.isBlank() || grams !in 0.5..5000.0) return
        if (custom[customKey(name)] == grams) return
        custom[customKey(name)] = grams
        onCustomChanged?.invoke(customText())
    }

    fun customText(): String = custom.entries.sortedBy { it.key }.joinToString(";") { "${it.key}=${it.value}" }

    fun loadCustom(text: String) {
        custom.clear()
        text.split(';').forEach { p ->
            val k = p.substringBefore('=', "").trim(); val v = p.substringAfter('=', "").toDoubleOrNull()
            if (k.isNotEmpty() && v != null) custom[k] = v
        }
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
        "anderthalb" to 1.5, "eineinhalb" to 1.5, "zweieinhalb" to 2.5, "dreieinhalb" to 3.5,
        "sieben" to 7.0, "acht" to 8.0, "neun" to 9.0, "zehn" to 10.0, "elf" to 11.0, "zwölf" to 12.0,
        "fünfzehn" to 15.0, "zwanzig" to 20.0, "dutzend" to 12.0,
    )

    /** Diese Wörter trennen zwei Lebensmittel: „200 g Quark mit Beeren“ – die 200 g gehören nicht zu den Beeren. */
    private val SEPARATORS = setOf("mit", "und", "oder", "dazu", "sowie", "plus", "ohne")

    /** Passt ein gesprochenes Wort zum Lebensmittel-Wort? Kurze Wörter („Ei“) nur genau oder als Mehrzahl. */
    private fun wordMatches(tok: String, w: String): Boolean {
        val t = tok.trimEnd(',', '.', '!', '?')
        if (w.length < 3) return t == w || t == w + "er" || t == w + "s"
        if (t.startsWith(w)) return true
        // zusammengesetzt: „Nutellabrote“ enthält „brot“, „Käsebrötchen“ enthält „brötchen“
        return w.length >= 4 && (t.endsWith(w) || t.dropLast(1).endsWith(w) || t.dropLast(2).endsWith(w))
    }

    /** Wörter des Namens, nach denen im Satz gesucht wird (kurze Namen wie „Ei“ zählen mit). */
    internal fun nameWords(name: String): List<String> {
        val all = name.lowercase().split(' ', ',', '-').filter { it.isNotBlank() }
        return all.filter { it.length > 2 }.ifEmpty { all.filter { it.length == 2 } }
    }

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
            if (!wordMatches(tokens[i], w)) continue
            // Einheit höchstens zwei Wörter vor dem Lebensmittel („250 ml fettarme Milch“)
            for (back in 1..3) {
                val tok = tokens.getOrNull(i - back) ?: break
                if (tok in SEPARATORS || tok.endsWith(',')) break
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
            if (!wordMatches(tokens[i], w)) continue
            // direkt davor oder mit einem Eigenschaftswort dazwischen („zwei große Brötchen“)
            val prev = tokens.getOrNull(i - 1)
            return num(prev) ?: (if (prev in SEPARATORS) null else num(tokens.getOrNull(i - 2))) ?: continue
        }
        return null
    }

    /** Worauf der Belag kommt: Scheibe Toast, Scheibe Brot, Knäckebrot oder ein ganzes Brötchen. */
    private enum class Carrier { TOAST, BREAD, CRISP, ROLL }

    private val CARRIER_WORDS = listOf(
        "knäckebrot" to Carrier.CRISP, "knäcke" to Carrier.CRISP, "toast" to Carrier.TOAST,
        "brötchen" to Carrier.ROLL, "semmel" to Carrier.ROLL, "schrippe" to Carrier.ROLL, "weck" to Carrier.ROLL, "brezel" to Carrier.ROLL,
        "brotscheibe" to Carrier.BREAD, "brot" to Carrier.BREAD, "stulle" to Carrier.BREAD,
    )

    /**
     * Übliche Belagmengen in Gramm pro Toast-Scheibe, Brotscheibe, Knäckebrot und ganzem Brötchen
     * (zwei Hälften). Orientiert an Portionsangaben der Hersteller und Ernährungsprotokollen:
     * dünn gestrichene Butter ≈ 5–10 g, ein Teelöffel Marmelade ≈ 10–15 g, eine Scheibe Käse ≈ 20–25 g.
     */
    private val TOPPINGS: List<Pair<List<String>, Map<Carrier, Double>>> = listOf(
        listOf("butter", "margarine") to mapOf(Carrier.TOAST to 5.0, Carrier.BREAD to 7.0, Carrier.CRISP to 3.0, Carrier.ROLL to 10.0),
        listOf("marmelade", "konfitüre", "honig", "gelee") to mapOf(Carrier.TOAST to 12.0, Carrier.BREAD to 15.0, Carrier.CRISP to 8.0, Carrier.ROLL to 25.0),
        listOf("nutella", "nuss-nougat", "nougatcreme", "schokocreme") to mapOf(Carrier.TOAST to 12.0, Carrier.BREAD to 15.0, Carrier.CRISP to 8.0, Carrier.ROLL to 25.0),
        listOf("erdnussbutter", "nussmus", "mandelmus") to mapOf(Carrier.TOAST to 15.0, Carrier.BREAD to 15.0, Carrier.CRISP to 10.0, Carrier.ROLL to 25.0),
        listOf("frischkäse") to mapOf(Carrier.TOAST to 15.0, Carrier.BREAD to 20.0, Carrier.CRISP to 10.0, Carrier.ROLL to 30.0),
        listOf("käse", "gouda", "emmentaler", "edamer", "tilsiter", "butterkäse") to mapOf(Carrier.TOAST to 20.0, Carrier.BREAD to 25.0, Carrier.CRISP to 15.0, Carrier.ROLL to 45.0),
        listOf("salami") to mapOf(Carrier.TOAST to 12.0, Carrier.BREAD to 15.0, Carrier.CRISP to 8.0, Carrier.ROLL to 25.0),
        listOf("schinken") to mapOf(Carrier.TOAST to 15.0, Carrier.BREAD to 20.0, Carrier.CRISP to 10.0, Carrier.ROLL to 35.0),
        listOf("wurst", "aufschnitt", "mortadella", "lyoner", "fleischwurst", "leberwurst", "teewurst") to mapOf(Carrier.TOAST to 15.0, Carrier.BREAD to 20.0, Carrier.CRISP to 10.0, Carrier.ROLL to 30.0),
        listOf("mett", "hackepeter") to mapOf(Carrier.TOAST to 25.0, Carrier.BREAD to 30.0, Carrier.CRISP to 20.0, Carrier.ROLL to 50.0),
    )

    private fun carrierIn(text: String): Pair<Carrier, Double>? {
        val t = text.lowercase()
        val tokens = t.split(Regex("[\\s,;]+"))
        for ((w, c) in CARRIER_WORDS) {
            // auch zusammengesetzt: „Mettbrötchen“, „Käsetoast“, „Nutellabrot“
            if (tokens.none { wordMatches(it, w) }) continue
            val n = spokenCount(t, w) ?: 1.0
            return c to n
        }
        return null
    }

    /** Standard-Belagmenge für „Toast mit Butter“, „2 Brötchen mit Käse“ …, sonst null. */
    /** Ganze Würste und dicke Scheiben sind kein Aufschnitt-Belag („Bratwurst im Brötchen“, „Leberkäsbrötchen“). */
    private val WHOLE_SAUSAGES = listOf(
        "bratwurst", "currywurst", "bockwurst", "weißwurst", "weisswurst", "wiener", "würstchen", "knackwurst", "grillwurst",
        "krakauer", "käsekrainer", "frankfurter", "rindswurst", "leberkäs", "fleischkäs", "frikadelle", "bulette", "schnitzel",
    )

    fun toppingGrams(itemName: String, text: String): Double? {
        val n = itemName.lowercase()
        if (WHOLE_SAUSAGES.any { n.contains(it) }) return null
        // „Brot“ selbst ist kein Belag; „Butterkäse“ ist Käse, „Erdnussbutter“ ist Nussmus
        if (CARRIER_WORDS.any { (w, _) -> n.split(' ').any { it.startsWith(w) || it.endsWith(w) } }) return null
        val per = TOPPINGS.filter { (keys, _) -> keys.any { k -> n.split(' ', '-').any { it.endsWith(k) } } }
            .maxByOrNull { (keys, _) -> keys.maxOf { k -> if (n.contains(k)) k.length else 0 } }?.second ?: return null
        val (carrier, all) = carrierIn(text) ?: return null
        // „zwei Brötchen, eins mit Käse und eins mit Marmelade“: der Belag gehört nur auf eins
        val t = text.lowercase()
        val keyWords = TOPPINGS.first { it.second == per }.first
        val onlyOne = Regex("(eins|eines|einer|eine|einmal|ein) mit ([\\p{L}-]+ ){0,2}?(${keyWords.joinToString("|") { Regex.escape(it) }})").containsMatchIn(t)
        val count = if (onlyOne && all > 1) 1.0 else all
        return per.getValue(carrier) * count
    }

    private fun isCarrier(name: String) = CARRIER_WORDS.any { (w, _) -> name.lowercase().split(' ').any { it.startsWith(w) } }

    /**
     * Mengen der KI an das Gesagte anpassen: „Brötchen mit Mett“ heißt 1 Brötchen (nicht 100 g),
     * „2 Brötchen mit Mett“ heißt 2 Brötchen und Mett für 2 Brötchen. kcal und Nährwerte
     * werden mit der Dichte der KI-Schätzung umgerechnet.
     */
    /** Einheit, die direkt vor dem Lebensmittel gesagt wurde („zwei Stück Pizza“), mit Anzahl. */
    internal fun spokenUnit(t: String, nameWords: List<String>, units: List<PortionUnit>): Pair<PortionUnit, Double>? {
        val tokens = t.split(Regex("[\\s,;]+")).filter { it.isNotBlank() }
        val named = units.filter { it.grams > 1.0 && ' ' !in it.singular && it.singular != "g" && it.singular != "ml" }
        for (i in tokens.indices) {
            if (nameWords.none { w -> tokens[i].startsWith(w) || w.startsWith(tokens[i]) && tokens[i].length >= 4 }) continue
            for (back in 1..2) {
                val tok = tokens.getOrNull(i - back) ?: break
                val u = named.firstOrNull { tok == it.singular.lowercase() || tok == it.plural.lowercase() } ?: continue
                val before = tokens.getOrNull(i - back - 1)
                val n = before?.replace(',', '.')?.toDoubleOrNull() ?: NUMBER_WORDS[before] ?: 1.0
                return u to n
            }
        }
        return null
    }

    /** Übliches Gewicht eines Stücks, wenn die App das Lebensmittel nicht kennt. */
    private const val UNKNOWN_PIECE_G = 30.0

    /**
     * Die KI schreibt manchmal die Stückzahl als Gramm („3 Macarons“ → 3 g). Steht die Zahl so
     * im Satz und ist das Gewicht winzig, wird es aus den kcal oder einem üblichen Stückgewicht
     * neu berechnet.
     */
    internal fun countAsGrams(item: de.healthbuddy.app.ai.FoodItem, nameWords: List<String>, t: String): de.healthbuddy.app.ai.FoodItem {
        val n = nameWords.firstNotNullOfOrNull { spokenCount(t, it) } ?: return item
        if (item.grams <= 0 || item.grams > n * 1.5 || item.grams >= 15) return item
        val unitG = countUnit(item.name)?.grams
        val density = item.kcal / item.grams * 100
        val (g, kcal) = when {
            unitG != null -> n * unitG to (if (density in 20.0..900.0) density * n * unitG / 100 else item.kcal)
            // kcal gelten schon für die ganze Menge (Dichte unmöglich hoch): Gewicht daraus schätzen
            density > 900 -> {
                val per100 = de.healthbuddy.app.ai.Bls.lookup(item.name, item.search)?.kcal?.takeIf { it > 50 } ?: 350.0
                item.kcal / per100 * 100 to item.kcal
            }
            else -> n * UNKNOWN_PIECE_G to density * n * UNKNOWN_PIECE_G / 100
        }
        val f = if (item.kcal > 0) kcal / item.kcal else 0.0
        return item.copy(grams = g, kcal = kcal, proteinG = item.proteinG * f, carbsG = item.carbsG * f, fatG = item.fatG * f)
    }

    fun fitToSpoken(items: List<de.healthbuddy.app.ai.FoodItem>, text: String): List<de.healthbuddy.app.ai.FoodItem> {
        val t = text.lowercase()
        return fitAll(items, t).map { item ->
            // gesagte Stückzahl merken: daraus schätzt der Dialog das Stückgewicht
            val n = nameWords(item.name).firstNotNullOfOrNull { spokenCount(t, it) }
            if (n != null) item.copy(count = n) else item
        }
    }

    private fun fitAll(items: List<de.healthbuddy.app.ai.FoodItem>, t: String): List<de.healthbuddy.app.ai.FoodItem> {
        return items.map { raw ->
            val nameWords = nameWords(raw.name)
            val item = countAsGrams(raw, nameWords, t)
            // Gesagte Menge in g oder ml gilt immer: „300 ml Milch“, „200 g Magerquark“
            nameWords.firstNotNullOfOrNull { spokenAmount(t, it) }?.let { g ->
                if (item.grams > 0 && item.kcal > 0) {
                    val f = g / item.grams
                    return@map item.copy(grams = g, kcal = item.kcal * f, proteinG = item.proteinG * f, carbsG = item.carbsG * f, fatG = item.fatG * f)
                }
                return@map item.copy(grams = g)
            }
            // Gesagte Einheit gewinnt: „eine Tafel Schokolade“, „zwei Stück Pizza“, „zwei Scheiben Käse“
            if (item.grams > 0 && item.kcal > 0) spokenUnit(t, nameWords, unitsFor(item.name))?.let { (u, n) ->
                val g = n * u.grams
                val f = g / item.grams
                return@map item.copy(grams = g, kcal = item.kcal * f, proteinG = item.proteinG * f, carbsG = item.carbsG * f, fatG = item.fatG * f)
            }
            // Belag ohne gesagte Menge: übliche Menge pro Scheibe bzw. Brötchen
            toppingGrams(item.name, t)?.let { g ->
                if (item.grams > 0 && item.kcal > 0) {
                    val f = g / item.grams
                    return@map item.copy(grams = g, kcal = item.kcal * f, proteinG = item.proteinG * f, carbsG = item.carbsG * f, fatG = item.fatG * f)
                }
                return@map item.copy(grams = g)
            }
            val unit = countUnit(item.name) ?: return@map item
            if (item.grams <= 0 || item.kcal <= 0) return@map item
            val spoken = nameWords.firstNotNullOfOrNull { spokenCount(t, it) }
            val measure = unit.singular in MEASURES && !isCarrier(item.name)
            val mentioned = t.split(Regex("[\\s,;]+")).any { tok -> nameWords.any { wordMatches(tok, it) } }
            val count = when {
                // „zehn Mandeln“ sind zehn Stück, nicht zehn Handvoll: KI-Menge behalten
                spoken != null && measure -> return@map item
                spoken != null -> spoken
                // Zutat, die nicht gesagt wurde (Gurke in der Bowl): die KI-Menge gilt
                !mentioned -> return@map item
                // „Würstchen“, „Brötchen“: Einzahl und Mehrzahl gleich, dann zählt die KI-Menge in ganzen Stück
                !measure && unit.singular == unit.plural && !isCarrier(item.name) -> countFor(item.grams, unit).let { Math.round(it).toDouble() }.coerceAtLeast(1.0)
                !measure -> 1.0  // ganze Dinge: ein Ei, ein Apfel; „Toast mit Butter“ = eine Scheibe
                else -> return@map item  // Glas, Dose, Handvoll … ohne Zahl: KI-Menge nicht auf halbe Einheiten runden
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
