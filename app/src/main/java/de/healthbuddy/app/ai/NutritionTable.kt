package de.healthbuddy.app.ai

/**
 * Kleine eingebaute Nährwerttabelle (Durchschnittswerte je 100 g) für häufige Lebensmittel.
 * Das kleine lokale Modell schätzt Mengen meist gut, Kalorien aber ungenau. Wenn ein
 * Lebensmittel hier bekannt ist, werden die Nährwerte aus Menge × Tabelle berechnet.
 */
object NutritionTable {

    internal data class Per100(val kcal: Double, val protein: Double, val carbs: Double, val fat: Double, val sugar: Double = 0.0)

    // Schlüsselwörter (klein geschrieben) -> Werte je 100 g. Spezifische Einträge zuerst.
    private val table: List<Pair<List<String>, Per100>> = listOf(
        listOf("vollkornbrötchen") to Per100(240.0, 9.0, 41.0, 3.5),
        listOf("brötchen", "semmel", "schrippe") to Per100(270.0, 9.0, 53.0, 1.5),
        listOf("croissant") to Per100(410.0, 8.0, 45.0, 21.0),
        listOf("vollkornbrot") to Per100(220.0, 7.5, 39.0, 1.8),
        listOf("toast") to Per100(265.0, 8.0, 48.0, 3.5),
        listOf("brot") to Per100(240.0, 8.0, 46.0, 1.5),
        listOf("salami") to Per100(380.0, 21.0, 1.0, 33.0),
        listOf("schinken") to Per100(120.0, 20.0, 1.0, 4.0),
        listOf("leberwurst") to Per100(300.0, 14.0, 1.5, 27.0),
        listOf("gouda", "käse", "emmentaler") to Per100(360.0, 25.0, 0.0, 29.0),
        listOf("erdnussbutter", "nussbutter", "mandelmus", "nussmus") to Per100(600.0, 25.0, 12.0, 50.0),
        listOf("kokosmilch") to Per100(180.0, 2.0, 3.0, 18.0),
        listOf("leberkäse", "fleischkäse") to Per100(290.0, 12.0, 1.0, 27.0),
        listOf("hüttenkäse", "körniger frischkäse", "cottage cheese") to Per100(100.0, 12.0, 3.0, 4.5),
        listOf("frischkäse") to Per100(250.0, 6.0, 3.0, 24.0),
        listOf("butter") to Per100(740.0, 0.7, 0.6, 83.0),
        listOf("margarine") to Per100(720.0, 0.2, 0.4, 80.0),
        listOf("marmelade", "konfitüre") to Per100(250.0, 0.4, 60.0, 0.1),
        listOf("nutella", "nuss-nougat") to Per100(540.0, 6.0, 57.0, 31.0),
        listOf("honig") to Per100(305.0, 0.4, 76.0, 0.0),
        listOf("ei", "eier") to Per100(155.0, 13.0, 1.1, 11.0),
        listOf("müsli") to Per100(370.0, 10.0, 60.0, 8.0),
        listOf("haferflocken") to Per100(370.0, 13.5, 59.0, 7.0),
        listOf("joghurt") to Per100(65.0, 4.0, 5.0, 3.5),
        listOf("quark") to Per100(70.0, 12.0, 4.0, 0.3),
        listOf("milch") to Per100(64.0, 3.4, 4.8, 3.5),
        listOf("apfel") to Per100(54.0, 0.3, 12.0, 0.2),
        listOf("banane") to Per100(93.0, 1.1, 21.0, 0.2),
        listOf("orange", "mandarine") to Per100(47.0, 0.9, 9.0, 0.2),
        listOf("nudeln", "pasta", "spaghetti") to Per100(150.0, 5.5, 30.0, 0.9),
        listOf("reis", "basmatireis", "jasminreis", "langkornreis", "naturreis", "vollkornreis") to Per100(130.0, 2.7, 28.0, 0.3),
        listOf("milchreis") to Per100(120.0, 3.5, 20.0, 3.0),
        listOf("eis", "speiseeis", "eiscreme", "vanilleeis", "schokoeis") to Per100(200.0, 3.5, 24.0, 10.0),
        listOf("kartoffel") to Per100(75.0, 2.0, 16.0, 0.1),
        listOf("pommes") to Per100(290.0, 3.5, 36.0, 15.0),
        listOf("bratwurst") to Per100(300.0, 13.0, 1.0, 27.0),
        listOf("currywurst") to Per100(260.0, 11.0, 8.0, 20.0),
        listOf("schnitzel") to Per100(250.0, 19.0, 12.0, 14.0),
        listOf("käsespätzle", "kässpätzle") to Per100(230.0, 10.0, 22.0, 11.0),
        listOf("spätzle") to Per100(150.0, 5.5, 27.0, 2.5),
        listOf("kartoffelpüree", "kartoffelbrei", "püree") to Per100(100.0, 2.0, 13.0, 4.5),
        listOf("gemüsesuppe") to Per100(40.0, 1.5, 5.0, 1.5),
        listOf("frikadelle", "bulette", "fleischpflanzerl") to Per100(240.0, 15.0, 8.0, 16.0),
        listOf("gyros") to Per100(230.0, 20.0, 2.0, 16.0),
        listOf("bratkartoffeln") to Per100(150.0, 2.5, 20.0, 7.0),
        listOf("hähnchen", "huhn", "hühnchen", "chicken") to Per100(165.0, 31.0, 0.0, 3.6),
        listOf("mett", "hackepeter", "zwiebelmett") to Per100(250.0, 18.0, 0.5, 20.0),
        listOf("hackfleisch") to Per100(250.0, 18.0, 0.0, 20.0),
        listOf("lachs") to Per100(200.0, 20.0, 0.0, 13.0),
        listOf("thunfisch") to Per100(115.0, 26.0, 0.0, 1.0),
        listOf("pizza") to Per100(260.0, 11.0, 32.0, 10.0),
        listOf("döner") to Per100(215.0, 12.0, 20.0, 10.0),
        listOf("burger") to Per100(250.0, 13.0, 24.0, 11.0),
        listOf("nudelsalat") to Per100(170.0, 4.0, 18.0, 9.0),
        listOf("kartoffelsalat") to Per100(140.0, 2.0, 14.0, 8.0),
        listOf("wurstsalat") to Per100(220.0, 10.0, 3.0, 19.0),
        listOf("obstsalat") to Per100(55.0, 0.6, 12.0, 0.2),
        listOf("käsekuchen") to Per100(230.0, 7.0, 25.0, 11.0),
        listOf("salat", "blattsalat") to Per100(20.0, 1.3, 2.5, 0.2),
        listOf("tomate") to Per100(18.0, 0.9, 3.0, 0.2),
        listOf("gurke") to Per100(15.0, 0.6, 2.0, 0.1),
        listOf("heiße schokolade", "heisse schokolade", "trinkschokolade", "kakao") to Per100(85.0, 3.5, 11.0, 3.0),
        listOf("schokolade") to Per100(540.0, 7.0, 55.0, 32.0),
        listOf("pfannkuchen", "eierkuchen", "crêpe", "crepe") to Per100(220.0, 7.0, 28.0, 9.0),
        listOf("reibekuchen", "kartoffelpuffer") to Per100(230.0, 3.0, 25.0, 13.0),
        listOf("flammkuchen") to Per100(260.0, 8.0, 28.0, 13.0),
        listOf("kuchen", "apfelkuchen", "marmorkuchen", "rührkuchen", "streuselkuchen", "zitronenkuchen") to Per100(350.0, 5.0, 45.0, 17.0),
        listOf("keks", "kekse") to Per100(480.0, 6.0, 65.0, 21.0),
        listOf("chips") to Per100(540.0, 6.0, 50.0, 34.0),
        listOf("nüsse", "mandeln") to Per100(600.0, 20.0, 10.0, 52.0),
        listOf("bier") to Per100(43.0, 0.5, 3.0, 0.0),
        listOf("wein") to Per100(80.0, 0.1, 2.5, 0.0),
        listOf("cola") to Per100(42.0, 0.0, 10.6, 0.0),
        listOf("orangensaft", "apfelsaft", "saft") to Per100(45.0, 0.5, 10.0, 0.1),
        listOf("cappuccino", "latte") to Per100(40.0, 2.2, 3.2, 2.0),
    )

    /** Zubereitung, die die Tabellenwerte (roh/einfach) unbrauchbar macht. */
    private val PREPARED = listOf("gebraten", "frittiert", "paniert", "überbacken", "sahne", "soße", "sauce", "mit öl", "in öl", "gratin")

    /** Gerichte aus mehreren Teilen oder Light-Varianten: ein Tabellenwert passt dann nicht für alles. */
    private val MIXED = listOf(" mit ", " und ", "&", "+", "zero", "light", "diät", "ohne zucker", "zuckerfrei", "fettarm")

    /** Grundwörter, deren Zusammensetzungen sehr unterschiedlich sind ("Fleischsalat" ≠ Blattsalat). */
    private val HARMLESS = setOf(
        "natur", "frisch", "frische", "frischer", "frisches", "gekocht", "gekochte", "gekochter", "gekochtes", "roh", "rohe",
        "klein", "kleine", "kleiner", "kleines", "groß", "große", "großer", "großes", "ein", "eine", "einen", "stück", "stk",
        "scheibe", "scheiben", "portion", "portionen", "g", "ml", "gramm", "becher", "glas", "tasse", "halbe", "halber", "halbes",
    )

    private val NO_COMPOUND = setOf("salat", "milch", "reis", "kuchen", "latte", "wein", "bier", "saft", "cola", "tee", "kaffee", "wasser")

    internal fun lookup(name: String): Per100? {
        val n = name.lowercase()
        if (MIXED.any { n.contains(it) }) return null
        val words = n.split(' ', '-', ',', '/', '(', ')').filter { it.isNotBlank() }
        val all = table.flatMap { (keys, per) -> keys.map { it to per } }
        // 0. feste Wortgruppen ("körniger Frischkäse")
        all.filter { (k, _) -> ' ' in k && n.contains(k) }.maxByOrNull { it.first.length }?.let { return it.second }
        // 1. ganzes Wort (damit "ei" nicht in "Reis" passt); passen mehrere verschiedene Einträge
        //    ("Pizza Salami"), ist es ein Gericht: dann bleibt die Schätzung des Modells
        val hits = all.filter { (k, _) -> words.any { it == k } }.map { it.second }.distinct()
        if (hits.size > 1) return null
        // weitere Wörter, die das Lebensmittel ändern ("Chicken Nuggets", "Griechischer Joghurt"):
        // dann bleibt die Schätzung des Modells; harmlose Zusätze ("frisch", "2 Stück") sind okay
        val keys = all.map { it.first }.toSet()
        if (hits.size == 1 && words.any { w -> w !in keys && w !in HARMLESS && w.any { it.isLetter() } }) return null
        hits.firstOrNull()?.let { return it }
        // 2. zusammengesetzte Wörter: im Deutschen bestimmt das Grundwort am Ende, was es ist
        //    ("Kartoffelchips" = Chips, nicht Kartoffel); der längste passende Begriff gewinnt
        return all.filter { (k, _) -> k.length >= 4 && k !in NO_COMPOUND && words.any { it.endsWith(k) } }
            .maxByOrNull { it.first.length }?.second
    }

    fun refine(analysis: FoodAnalysis): FoodAnalysis {
        val items = analysis.items.map { item ->
            val per = lookup(item.name)
            val prepared = PREPARED.any { item.name.lowercase().contains(it) }
            if (per == null || item.grams <= 0 || prepared) item
            else item.copy(
                kcal = per.kcal * item.grams / 100.0,
                proteinG = per.protein * item.grams / 100.0,
                carbsG = per.carbs * item.grams / 100.0,
                fatG = per.fat * item.grams / 100.0,
            )
        }
        return analysis.copy(items = items)
    }
}
