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
    ) {
        internal val per100 get() = NutritionTable.Per100(kcal, protein, carbs, fat)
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
            Food(p[0], p[1], d(3), d(4), d(5), d(6))
        }.toList()
        byName = list.associateBy { it.name.lowercase() }
        foods = list
    }

    fun load(context: android.content.Context) {
        if (isLoaded) return
        runCatching { context.assets.open("bls.tsv").bufferedReader().useLines { load(it) } }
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
        "cheddar" to "Chester (Cheddar) mind. 50 % Fett i. Tr.",
        "apfelschorle|apfelsaftschorle" to "Apfelsaft",
        "apfelsaft" to "Apfelsaft",
        "kaffee|kaffee schwarz" to "Kaffee (Getränk)",
        "kaffee mit milch|milchkaffee" to "Kaffee (Getränk) mit Milch 3,5 % Fett",
        "cappuccino" to "Cappuccino (Getränk) mit Milch 3,5 % Fett",
        "latte macchiato" to "Latte macchiato (Getränk) mit Milch 3,5 % Fett",
        "weißbrot|baguette" to "Weizenbrot/Weißbrot",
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

    /** Sicherer BLS-Treffer für einen Lebensmittelnamen oder null. */
    fun lookup(name: String, search: String? = null): Food? {
        if (!isLoaded) return null
        for (q in listOfNotNull(search, name)) {
            val n = q.lowercase().trim().replace(Regex("\\s+"), " ")
            ALIASES[n]?.let { byName[it.lowercase()] }?.let { return it }
            byName[n]?.let { return it }
        }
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
        // Milch, Quark … haben eigene Fettstufen zum Auswählen
        if (Variants.forName(item.name).isNotEmpty()) return item
        val f = lookup(item.name, item.search) ?: return item
        if (item.kcal > 0 && f.kcal > 0) {
            val ratio = (item.kcal / item.grams * 100) / f.kcal
            if (ratio < 0.4 || ratio > 2.5) return item
        }
        if (f.kcal == 0.0 && item.kcal / item.grams * 100 > 15) return item
        val g = item.grams / 100
        return item.copy(kcal = f.kcal * g, proteinG = f.protein * g, carbsG = f.carbs * g, fatG = f.fat * g, ref = f.name)
    }
}
