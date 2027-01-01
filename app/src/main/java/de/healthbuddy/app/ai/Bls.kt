package de.healthbuddy.app.ai

import de.healthbuddy.app.food.Variants

/**
 * Bundeslebensmittelschlüssel (BLS) 4.0 des Max Rubner-Instituts: 7140 Lebensmittel und Gerichte
 * mit Nährwerten pro 100 g, offline in der App (assets/bls.tsv).
 *
 * Quelle: Max Rubner-Institut (2025): Bundeslebensmittelschlüssel (BLS), Version 4.0 —
 * Deutsche Nährstoffdatenbank. Karlsruhe. DOI 10.25826/Data20251217-134202-0. Lizenz CC BY 4.0.
 *
 * Die KI zerlegt den Satz in Zutaten und Mengen; die Nährwerte pro 100 g kommen dann, wenn möglich,
 * aus dem BLS. Nur sichere Treffer werden genommen, sonst bleibt die KI-Schätzung.
 */
object Bls {
    const val CITATION = "Bundeslebensmittelschlüssel (BLS) 4.0, Max Rubner-Institut 2025, CC BY 4.0"

    data class Food(
        val code: String,
        val name: String,
        val kcal: Double,
        val protein: Double,
        val fat: Double,
        val carbs: Double,
        val sugar: Double = 0.0,
        val fiber: Double = 0.0,
    ) {
        internal val per100 get() = NutritionTable.Per100(kcal, protein, carbs, fat, sugar)
        internal val toks: List<String> by lazy { tokens(name) }
    }

    @Volatile private var foods: List<Food> = emptyList()
    @Volatile private var byName: Map<String, Food> = emptyMap()

    val isLoaded get() = foods.isNotEmpty()
    val size get() = foods.size

    /** Zeilen: Code, Name DE, Name EN, kcal, Eiweiß, Fett, Kohlenhydrate, Zucker, Ballaststoffe, Wasser. */
    @Synchronized
    fun load(lines: Sequence<String>) {
        if (isLoaded) return
        val list = lines.mapNotNull { l ->
            val p = l.split('\t')
            if (p.size < 7) return@mapNotNull null
            fun d(i: Int) = p.getOrNull(i)?.toDoubleOrNull() ?: 0.0
            Food(p[0], p[1], d(3), d(4), d(5), d(6), d(7), d(8))
        }.toList()
        byName = list.associateBy { it.name.lowercase() }
        foods = list
    }

    fun load(context: android.content.Context) {
        if (isLoaded) return
        runCatching { context.assets.open("bls.tsv").bufferedReader().useLines { load(it) } }
        runCatching { context.assets.open("baecker.tsv").bufferedReader().useLines { de.healthbuddy.app.food.Bakery.load(it) } }
    }

    /** Alltagswörter → genauer BLS-Name (der BLS sagt „Weizenbrötchen“, wir „Brötchen“). */
    private val ALIASES: Map<String, String> = listOf(
        "brötchen|semmel|weizenbrötchen|schrippe|hamburger brötchen|burger brötchen|burgerbrötchen" to "Weizenbrötchen",
        "käse|scheibe käse|käsescheibe" to "Gouda 48 % Fett i. Tr.",
        "ei|eier|gekochtes ei|ei gekocht|hühnerei|frühstücksei" to "Hühnerei gekocht",
        "milch|vollmilch|kuhmilch" to "Vollmilch frisch, 3,5 % Fett, pasteurisiert",
        "fettarme milch|milch 1,5 %" to "Milch fettarm, frisch, 1,5 % Fett, pasteurisiert",
        "nudeln|nudeln gekocht|pasta|spaghetti|spaghetti gekocht|penne|fusilli|makkaroni|teigwaren" to "Teigwaren eifrei, gekocht",
        "eiernudeln|bandnudeln|tagliatelle" to "Eierteigwaren gekocht",
        "reis|reis gekocht|basmatireis|jasminreis" to "Reis gekocht",
        "kartoffeln|kartoffel|salzkartoffeln|kartoffeln gekocht|pellkartoffeln" to "Kartoffel geschält, gekocht",
        "cola" to "Colagetränk koffeinhaltig",
        "cola zero|cola light" to "Colagetränk koffeinhaltig, mit Süßungsmitteln",
        "bier|pils|pilsener|pils bier" to "Pilsner Bier",
        "alkoholfreies bier" to "Pilsner Bier, alkoholfrei",
        "joghurt|naturjoghurt|joghurt natur" to "Joghurt mild, mind. 3,5 % Fett",
        "brezel|laugenbrezel|breze|brezn" to "Laugengebäck (Hagelsalz entfernt)",
        "toast|toastbrot|weizentoast|toastscheibe" to "Weizentoastbrot/Buttertoastbrot",
        "nutella|nuss-nougat-creme|nussnougatcreme" to "Nuss-Nougat-Creme",
        "marmelade|konfitüre|erdbeermarmelade" to "Konfitüre extra",
        "chips|kartoffelchips" to "Kartoffelchips/Stapelchips, diverse Sorten",
        "gummibärchen|gummibären|fruchtgummi" to "Fruchtgummi (Gummibonbon)",
        "sahne|schlagsahne" to "Schlagsahne mind. 30 % Fett",
        "wasser|mineralwasser|leitungswasser" to "Trinkwasser",
        "brokkoli|broccoli" to "Broccoli gekocht",
        "hackfleisch|gemischtes hack|hack" to "Schwein Hackfleisch, gebraten ohne Fett (Pfanne)",
        "rinderhack|rinderhackfleisch|hackfleisch vom rind" to "Rind Hackfleisch, roh",
        "mett|hackepeter|schweinemett" to "Schwein Hackfleisch, roh",
        "ketchup|tomatenketchup" to "Tomatenketchup",
        "magerquark|quark" to "Speisequark Magerstufe, Magerquark < 10 % Fett i. Tr.",
        "spiegeleier|spiegelei" to "Spiegelei gebraten",
        "würstchen|wiener|wienerle|wiener würstchen|wiener würstchen gekocht" to "Wiener Würstchen",
        "bolognese|bolognese sauce|bolognese soße|bolognesesoße|bolognesesauce|bologneser sauce|hackfleischsoße|hackfleischsauce" to "Bologneser Sauce mit Rinderhackfleisch",
        "salat gemischt|gemischter salat|beilagensalat|blattsalat" to "Gemischter Salat ohne Salatmarinade",
        "weizen|hefeweizen bier" to "Weizenbier kristallklar",
        "käsekuchen|quarkkuchen|käsesahnekuchen" to "Käsekuchen/Quarkkuchen (Mürbeteig)",
        "cheddar" to "Chester (Cheddar) mind. 50 % Fett i. Tr.",
        "apfelschorle|apfelsaftschorle|fruchtsaftschorle apfel" to "Fruchtsaftschorle Apfel",
        "orangenschorle|orangensaftschorle" to "Fruchtsaftschorle Orange",
        "weinschorle|weißweinschorle" to "Weißwein-Schorle mit Mineralwasser",
        "sekt|prosecco|sekt trocken" to "Qualitätsschaumwein, Sekt, trocken",
        "vollkorntoast|vollkorntoastbrot|weizenvollkorntoast" to "Weizenvollkorntoastbrot",
        "margarine|pflanzenmargarine" to "Pflanzenmargarine Vollfett, angereichert mit Vitaminen",
        "halbfettmargarine|halbfett margarine" to "Pflanzenmargarine Halbfett, angereichert mit Vitaminen",
        "schinken|kochschinken|gekochter schinken|schinken gekocht" to "Schwein Kochschinken, Kochpökelware",
        "rohschinken|roher schinken|schwarzwälder schinken|serrano|serranoschinken" to "Schwein Rohschinken, mager, Rohpökelware, geräuchert",
        "speck|bacon|frühstücksspeck|speck gebraten|bacon gebraten|bauchspeck" to "Schwein Frühstücksspeck, Rohpökelware, geräuchert",
        "kartoffelpüree|kartoffelbrei|püree|stampfkartoffeln" to "Kartoffelpüree mit Milch 3,5 % Fett",
        "kroketten|kartoffelkroketten" to "Kartoffelkroketten tiefgefroren, gebacken",
        "bratkartoffeln" to "Bratkartoffeln aus Pellkartoffeln, mit Zwiebeln",
        "spätzle|spätzle gekocht|eierspätzle" to "Eierteigwaren gekocht",
        "käsespätzle" to "Eier-Frischteigwaren Spätzle mit Käse (Käsespätzle)",
        "knödel|kartoffelknödel|kartoffelklöße|klöße|kloß" to "Kartoffelkloß halb und halb, tiefgefroren, gargezogen",
        "griechischer joghurt|joghurt griechisch|joghurt griechischer art|sahnejoghurt" to "Sahnejoghurt mind. 10 % Fett",
        "hüttenkäse|körniger frischkäse|cottage cheese" to "Körniger Frischkäse mind. 20 % Fett i. Tr.",
        "frischkäse|doppelrahmfrischkäse|philadelphia" to "Frischkäsezubereitung Natur, mind. 60 % Fett i. Tr.",
        "currywurst" to "Currywurst mit Curryketchup",
        "currywurst mit pommes" to "Currywurst mit Pommes frites",
        "steak|rindersteak|rumpsteak|hüftsteak|entrecote|rindersteak gebraten" to "Rindersteak gebraten (mit Fett und Salz)",
        "fischstäbchen" to "Fischstäbchen (mit Alaska-Seelachs) gebraten",
        "bratensoße|bratensauce|soße|sauce|braune soße" to "Bratensoße dunkel, Konserve",
        "tomatensoße|tomatensauce" to "Tomatensauce von heller/weißer Grundsauce",
        "zartbitterschokolade|zartbitter|halbbitterschokolade|dunkle schokolade" to "Zartbitter-/Halbbitterschokolade",
        "bitterschokolade" to "Bitterschokolade",
        "erdnüsse|erdnuss|erdnüsse geröstet|erdnüsse gesalzen" to "Erdnuss geröstet, gesalzen",
        "erdnussbutter|erdnusscreme" to "Erdnussbutter/Erdnusscreme",
        "walnüsse|walnuss|walnusskerne" to "Walnuss",
        "cashews|cashewnüsse|cashewkerne|cashew" to "Cashewkern geröstet mit Fett, gesalzen",
        "berliner|krapfen|berliner pfannkuchen" to "Berliner/Pfannkuchen/Krapfen (Hefeteig) frittiert, gefüllt mit Pflaumenmus",
        "muffin|muffins|schokomuffin|schokoladenmuffin" to "Schokoladen-Muffins (Rührmasse)",
        "blaubeermuffin|heidelbeermuffin" to "Heidelbeer-Muffins (Rührmasse)",
        "eis|speiseeis|eiscreme|kugel eis|eiskugel" to "Speiseeis (Schoko, Vanille) gemischt",
        "milchreis" to "Milchreis gesüßt, mit Milch 3,5 % Fett",
        "pfannkuchen|eierkuchen|crêpes|crepes|pfannkuchen gebraten" to "Pfannkuchen/Eierkuchen, ungesüßt, mit Milch 3,5 % Fett, gebraten",
        "pizza|pizza margherita|margherita" to "Pizza Margherita (mit Tomatensauce, Mozzarella)",
        "döner|döner kebab|dönerkebab" to "Döner Kebab, Fladenbrot gefüllt mit Grillfleisch (Kalb/Rind), Rohkost und Sauce",
        "hähnchendöner|chicken döner" to "Döner Kebab, Fladenbrot gefüllt mit Grillfleisch (Geflügel), Rohkost und Sauce",
        "lasagne" to "Lasagne al forno, Teigwaren geschichtet mit Bechamel- und Bologneser Sauce, mit Käse überbacken",
        "kartoffelsalat|kartoffelsalat mit mayo|kartoffelsalat mit mayonnaise" to "Kartoffelsalat mit Mayonnaise",
        "schwäbischer kartoffelsalat|kartoffelsalat mit essig und öl" to "Kartoffelsalat mit Marinade (Gemüsebrühe)",
        "linsensuppe|linseneintopf" to "Linsensuppe mit Gemüse",
        "linsensuppe mit würstchen|linseneintopf mit würstchen" to "Linsensuppe mit Gemüse und Wiener Würstchen",
        "rosinen|sultaninen" to "Rosine/Sultanine (Weinbeere getrocknet)",
        "edamame|sojabohnen grün" to "Sojabohnen (Edamame) gedünstet (mit Fett und Salz)",
        "putenbrust|putenbrustfilet|pute|putenfleisch|putenbrust gebraten|pute brustfilet gebraten" to "Pute Brust, ohne Haut, roh",
        "putenbrust aufschnitt|putenaufschnitt" to "Putenbrust, Kochpökelware, geräuchert",
        "hähnchenkeule|hähnchenschenkel|chicken wings|hähnchenflügel" to "Hähnchenschenkel/Hähnchenkeule, gebraten im Ofen",
        "zwiebeln gebraten|zwiebel gebraten|gebratene zwiebeln|röstzwiebeln" to "Zwiebeln gebraten",
        "vanillepudding|pudding|schokopudding|schokoladenpudding" to "Vanilleflammeri/Vanillepudding, mit Eigelb",
        "marmorkuchen|rührkuchen" to "Marmorkuchen (Rührmasse)",
        "gyros" to "Gyros (Schweinefleisch) gebraten",
        "tortellini" to "Eierteigwaren Tortellini (Fleischfüllung) getrocknet, gekocht",
        "ravioli" to "Eier-Frischteigwaren Ravioli (Fleischfüllung) gedämpft",
        "chicken nuggets|nuggets|hähnchen nuggets|chicken nugget" to "Hähnchenbrustfilet paniert, gebraten",
        "rotkohl|rotkraut|blaukraut" to "Rotkohl gedünstet",
        "sauerkraut" to "Sauerkraut gedünstet",
        "apfelsaft" to "Apfelsaft",
        "kaffee|kaffee schwarz" to "Kaffee (Getränk)",
        "kaffee mit milch|kaffee mit schuss milch" to "Kaffee (Getränk) mit Milch 3,5 % Fett",
        "milchkaffee|café au lait|cafe au lait" to "Kaffee (Getränk) halb und halb, mit Milch 3,5 % Fett",
        "tee mit milch|schwarztee mit milch" to "Schwarztee (Getränk) mit Milch 3,5 % Fett",
        "cappuccino" to "Cappuccino (Getränk) mit Milch 3,5 % Fett",
        "latte macchiato" to "Latte macchiato (Getränk) mit Milch 3,5 % Fett",
        "weißbrot|baguette" to "Weizenbrot/Weißbrot",
        "spaghetti bolognese|spaghetti bolognaise|nudeln mit bolognese|nudeln bolognese|pasta bolognese" to "Eierteigwaren mit Bologneser Sauce",
        "laugenbrötchen|laugenstange" to "Laugengebäck (Hagelsalz entfernt)",
        "weiße schokolade" to "Schokolade weiß",
        "vollkornreis|naturreis" to "Reis unpoliert, gekocht",
        "vollkornnudeln|vollkornpasta|vollkornspaghetti" to "Vollkornteigwaren eifrei, gekocht",
        "knuspermüsli|granola|crunchy müsli" to "Knuspermüsli (Granola) gesüßt, gebacken",
        "obstkuchen|thüringer obstkuchen" to "Thüringer Obstkuchen (Hefeteig)",
        "streuselkuchen" to "Streuselkuchen (Hefeteig)",
        "traubensaft" to "Traubensaft",
        "brot|mischbrot|graubrot" to "Roggenmischbrot",
        "weißwein|wein" to "Weißwein trocken",
        "rotwein" to "Rotwein trocken",
        "hähnchenbrust|hähnchenbrustfilet|hähnchenbrust gebraten|hühnchenbrust|hähnchen" to "Hähnchen Brustfilet, gebraten ohne Fett (Pfanne)",
        "mayonnaise|mayo" to "Mayonnaise (Fertigprodukt)",
        "senf" to "Senf mittelscharf",
        "zucker" to "Zucker weiß (Raffinadezucker/Weißzucker)",
        "cornflakes" to "Cornflakes gesüßt",
        "remoulade" to "Remoulade (Fertigprodukt)",
        "grillsoße|bbq soße|barbecuesoße|bbq sauce" to "Barbecuesauce/Grillsauce",
        "mais" to "Mais gekocht",
        "pommes|pommes frites|fritten" to "Pommes frites",
        "haferflocken" to "Hafer Flocken",
        "butter" to "Butter mild gesäuert",
        "apfel" to "Apfel roh",
        "banane" to "Banane roh",
        "paprika|rote paprika|paprika rot" to "Gemüsepaprika rot, roh",
        "zwiebel|zwiebeln" to "Speisezwiebel roh",
        "weißbier|weizenbier|hefeweizen" to "Weizenbier kristallklar",
        "tee|kräutertee|früchtetee" to "Kräutertee (Getränk)"
    ).flatMap { (keys, name) -> keys.split('|').map { it to name } }.toMap()

    /** Zusätze, die nichts am Lebensmittel ändern. */
    private val NEUTRAL = setOf(
        "roh", "frisch", "pasteurisiert", "natur", "fett", "i", "tr", "mind", "ganz", "ungesüßt", "salz",
        "und", "ohne", "geschält", "diverse", "sorten", "getränk", "art", "deutsche",
    )

    /** Treffer mit diesen Wörtern nur, wenn sie auch gesagt wurden. */
    private val SPECIAL = listOf(
        "pulver", "getrocknet", "konserve", "glutenfrei", "laktosefrei", "energiereduziert", "trockenprodukt",
        "instant", "vegan", "süßungsmittel", "tiefgefroren", "kohlenhydratreduziert", "alternative", "mehl",
        "stärke", "grieß", "kleie", "herz", "leber", "magen", "zunge", "niere", "angereichert", "fettreduziert",
        "alkoholfrei", "suppeneinlage", "säuglings", "kinder", "riegel", "dekor", "füllung", "glasur",
    )

    private fun tokens(s: String) = s.lowercase().split(Regex("[^a-zäöüß0-9]+")).filter { it.isNotBlank() }

    private fun stem(t: String): String {
        for (suf in listOf("en", "n", "e", "s")) if (t.length > 4 && t.endsWith(suf)) return t.dropLast(suf.length)
        return t
    }

    private fun tokMatch(q: String, e: String): Double {
        val qs = stem(q); val es = stem(e)
        return when {
            qs == es -> 3.0
            qs.length >= 4 && es.endsWith(qs) -> 2.0       // Vollmilch ~ Milch
            qs.length >= 4 && es.startsWith(qs) -> 1.5     // Hähnchenbrustfilet ~ Hähnchenbrust
            es.length >= 4 && qs.startsWith(es) -> 1.5
            else -> 0.0
        }
    }

    /** Punkte für einen Kandidaten; ab [MIN_SCORE] gilt der Treffer als sicher. */
    internal fun score(query: String, name: String, nt: List<String> = tokens(name), qt: List<String> = tokens(query)): Double {
        if (qt.isEmpty() || nt.isEmpty()) return -99.0
        var got = 0.0
        val used = HashSet<Int>()
        for (t in qt) {
            var best = 0.0; var bj = -1
            nt.forEachIndexed { j, e -> val m = tokMatch(t, e); if (m > best) { best = m; bj = j } }
            if (best == 0.0) return -99.0  // jedes gesagte Wort muss vorkommen
            got += best; used += bj
        }
        var s = got / qt.size * 10
        if (tokMatch(qt[0], nt[0]) == 0.0) s -= 6  // Hauptwort zuerst: „Apfel roh“, nicht „Pommes mit Apfel“
        val extra = nt.filterIndexed { j, e -> j !in used && e !in NEUTRAL && e.any { !it.isDigit() } }
        s -= 1.2 * extra.size
        if ("mit" in nt && "mit" !in qt) s -= 3  // „Bratwurst mit Senf“ ist ein anderes Gericht
        // „Paprika-Gurkengemüse“ ist ein Gericht, keine Paprika
        if (name.substringBefore(' ').contains('-') && !query.contains('-')) s -= 3
        val low = name.lowercase(); val q = query.lowercase()
        SPECIAL.forEach { if (low.contains(it) && !q.contains(it)) s -= 4 }
        return s
    }

    private const val MIN_SCORE = 27.0

    /** Vorsilbe für Werte aus der Sortentabelle (Fettstufen) statt aus dem BLS. */
    const val TABLE = "Sorte: "

    /**
     * Vorschläge beim Tippen („zimt“ → Zimtstern, Zimtschnecke …): jedes getippte Wort muss
     * vorne an ein Wort im Namen passen (oder in einem zusammengesetzten Wort stecken).
     */
    fun suggest(query: String, limit: Int = 6): List<Food> {
        if (!isLoaded) return emptyList()
        val q = query.lowercase().trim().replace(Regex("\\s+"), " ")
        val qt = tokens(q)
        if (qt.isEmpty() || q.length < 2) return emptyList()
        val out = LinkedHashMap<String, Pair<Food, Double>>()
        // Alltagswörter zuerst („brötchen“ → Weizenbrötchen)
        ALIASES.entries.filter { it.key.startsWith(q) }.sortedBy { it.key.length }.take(2).forEach { (_, v) ->
            byName[v.lowercase()]?.let { out[it.code] = it to 100.0 }
        }
        for (f in foods) {
            if (f.code in out) continue
            val nt = f.toks
            var s = 0.0
            var ok = true
            qt.forEachIndexed { i, t ->
                val j = nt.indexOfFirst { it.startsWith(t) }
                when {
                    j == 0 -> s += if (i == 0) 12.0 else 6.0
                    j > 0 -> s += 4.0
                    t.length >= 3 && nt.any { it.contains(t) } -> s += 1.5
                    else -> ok = false
                }
            }
            if (!ok) continue
            if (nt.firstOrNull() == qt.first()) s += 4
            if ("roh" in nt || "gekocht" in nt) s += 1.5
            s -= f.name.length * 0.06 + f.name.count { it == ',' } * 1.0
            SPECIAL.forEach { if (f.name.lowercase().contains(it) && !q.contains(it)) s -= 2 }
            out[f.code] = f to s
        }
        return out.values.sortedByDescending { it.second }.take(limit).map { it.first }
    }

    /** Eintrag mit diesem BLS-Schlüssel. */
    fun coded(code: String): Food? = foods.firstOrNull { it.code == code }

    /** Eintrag mit genau diesem Namen. */
    fun named(name: String): Food? = byName[name.lowercase()]

    /** Sicherer BLS-Treffer für einen Lebensmittelnamen oder null. */
    fun lookup(name: String, search: String? = null): Food? = exact(name, search) ?: scored(name, search)

    /** Treffer über die Alltagswörter-Liste oder den genauen Namen: sicher, auch wenn die KI weit daneben liegt. */
    private fun exact(name: String, search: String?): Food? {
        if (!isLoaded) return null
        for (q in listOfNotNull(search, name)) {
            val n = q.lowercase().trim().replace(Regex("\\s+"), " ")
            ALIASES[n]?.let { byName[it.lowercase()] }?.let { return it }
            byName[n]?.let { return it }
        }
        return null
    }

    private fun scored(name: String, search: String?): Food? {
        if (!isLoaded) return null
        for (q in listOfNotNull(search, name)) {
            var best: Food? = null; var bs = -99.0
            val qt = tokens(q)
            for (f in foods) {
                val s = score(q, f.name, f.toks, qt)
                if (s > bs || (s == bs && best != null && f.name.length < best.name.length)) { bs = s; best = f }
            }
            if (best != null && bs >= MIN_SCORE) return best
        }
        return null
    }

    /**
     * Nährwerte eines KI-Eintrags aus dem BLS übernehmen (Menge bleibt). Weicht der BLS-Wert sehr
     * stark von der KI ab, ist der Treffer vermutlich falsch und die KI-Schätzung bleibt.
     */
    fun apply(item: FoodItem): FoodItem {
        if (item.grams <= 0 || !isLoaded || item.ref != null) return item
        // Milch, Quark … haben eigene Fettstufen: eindeutige Sorte aus der Sortentabelle, sonst Auswahl im Dialog
        if (Variants.forName(item.name).isNotEmpty()) {
            val v = Variants.matching(item.name) ?: item.search?.let { Variants.matching(it) } ?: return item
            val g = item.grams / 100
            return item.copy(kcal = v.per100.kcal * g, proteinG = v.per100.protein * g, carbsG = v.per100.carbs * g, fatG = v.per100.fat * g, ref = "$TABLE${v.name}")
        }
        val sure = exact(item.name, item.search)
        val f = sure ?: scored(item.name, item.search) ?: return item
        if (item.kcal > 0 && f.kcal > 0) {
            // ungefährer Treffer und KI weit weg: vermutlich falsches Lebensmittel; sicherer Treffer: nur bei Extremen
            val ai100 = item.kcal / item.grams * 100
            val ratio = ai100 / f.kcal
            val (lo, hi) = if (sure != null) 0.15 to 6.0 else 0.4 to 2.5
            // sicherer Treffer mit kleinem absolutem Abstand (Kaffee 3 vs. KI 40 kcal/100 ml) zählt trotzdem
            // Getränk, dessen Alltagsname wörtlich in unserer Zuordnung steht („Kaffee mit Milch“): dann gilt die Tabelle
            val named = de.healthbuddy.app.food.Units.isLiquid(item.name) && ALIASES.containsKey(item.name.lowercase().trim().replace(Regex("\\s+"), " "))
            val small = sure != null && (named || kotlin.math.abs(ai100 - f.kcal) < 40)
            if ((ratio < lo || ratio > hi) && !small) return item
        }
        if (f.kcal == 0.0 && item.kcal / item.grams * 100 > 15) return item
        val g = item.grams / 100
        return item.copy(kcal = f.kcal * g, proteinG = f.protein * g, carbsG = f.carbs * g, fatG = f.fat * g, ref = f.name)
    }
}
