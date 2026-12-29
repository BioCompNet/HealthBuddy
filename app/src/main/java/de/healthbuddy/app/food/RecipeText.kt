package de.healthbuddy.app.food

import de.healthbuddy.app.ai.Bls
import de.healthbuddy.app.ai.FoodItem
import kotlin.math.max
import kotlin.math.min

/** Eine Zeile aus der Texterkennung mit ihrer Lage im Bild. */
data class TextRow(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val height get() = bottom - top
}

/**
 * Liest eine Zutatenliste aus erkanntem Text, ganz ohne KI. So klappen Screenshots von Webseiten
 * und gedruckte Rezepte auch ohne Schlüssel und ohne Netz.
 */
object RecipeText {
    /** Ab so vielen Zutaten gilt ein geteiltes Bild als Rezept. */
    const val SURE = 3

    private const val NUM = "(?:\\d{1,4}\\s*[½¼¾⅓⅔]|\\d{1,2}\\s+\\d\\s*/\\s*\\d|\\d\\s*/\\s*\\d|\\d{1,5}(?:[.,]\\d{1,3})?|[½¼¾⅓⅔])"
    private const val COUNT = "(?:$NUM(?:\\s*(?:-|–|—|bis)\\s*$NUM)?|ein(?:e[nmrs]?)?(?=\\s)|halbe[rs]?(?=\\s)|zwei(?=\\s)|drei(?=\\s)|vier(?=\\s))"
    private const val UNIT = "kg|gramm|gr|g|ml|cl|dl|liter|l|el|esslöffel|tl|teelöffel|prisen?|päckchen|pckg|pck|pkt|pk|packungen|packung|beutel|dosen?|gläser|glas|becher|tassen?|bund|zehen?|" +
        "stücke?|stück|stk|st|scheiben?|zweige?|blätter|blatt|stangen?|würfel|msp|messerspitzen?|handvoll|schuss|spritzer|kugeln?|tropfen|stiele?|knollen?|köpfe|kopf"
    private val LINE = Regex("^(?:ca\\.?|etwa|circa)?\\s*($COUNT)\\s*(?:(${UNIT})\\b\\.?)?\\s*(\\p{L}.*)$", RegexOption.IGNORE_CASE)
    private val ONLY_AMOUNT = Regex("^$COUNT\\s*(?:(?:$UNIT)\\.?)?$", RegexOption.IGNORE_CASE)
    private val BULLET = Regex("^[\\s•·∙●▪■○◦□☐☑✓✔*»>.\\-–—]+(?=[\\p{L}\\d½¼¾⅓⅔])")
    private val OPEN = Regex("^(?:etwas\\s+(\\p{L}.*)|((?:\\p{L}+\\s)?\\p{L}*(?:öl|butter|butterschmalz|margarine|fett))\\s+(?:zum|für|zur)\\s.*)$", RegexOption.IGNORE_CASE)

    /** Danach steht keine Zutat, sondern eine Zeit, eine Portion oder Beiwerk der Webseite. */
    private val NOT_FOOD = Regex(
        "^(?:min\\b|minuten?|std\\b|stunden?|sek|tage?\\b|wochen?\\b|uhr|grad|°|person|portion|kcal|kj|kalorien|euro|sterne|bewertung|kommentar|rezepte?\\b|schritt|bilder|fotos?\\b|" +
            "x\\b|cm\\b|mm\\b|mal\\b|bis\\b|von\\b|und\\b|oder\\b|mio|waffeln\\b|muffins\\b|teller\\b|bleche?\\b|springform|januar|februar|märz|april|mai\\b|juni|juli|august|september|oktober|november|dezember)",
        RegexOption.IGNORE_CASE,
    )
    private val NUTRIENT = Regex("^(?:fett|eiweiß|protein|kohlenhydrate?|zucker davon|ballaststoffe)$", RegexOption.IGNORE_CASE)

    /** Zählt bei den Kalorien nicht. */
    private val SKIP = Regex(
        "^(?:\\p{L}+\\s)?(?:\\p{L}*salz|\\p{L}*pfeffer|wasser|mineralwasser|leitungswasser|eiswürfel|zimt|muskat\\p{L}*|kümmel|kreuzkümmel|curry|currypulver|paprikapulver|chilipulver|chiliflocken|oregano|thymian|" +
            "rosmarin|majoran|lorbeer\\p{L}*|nelken?|kardamom|kurkuma|vanilleextrakt|vanillearoma|vanilleschote|vanillemark|rumaroma|bittermandelaroma|backaroma|lebensmittelfarbe|natron|gewürze?)(?:\\s+(?:und|oder|,).*)?$",
        RegexOption.IGNORE_CASE,
    )

    private fun number(s: String): Double? {
        val t = s.trim().lowercase()
        WORDS[t]?.let { return it }
        Regex("^(\\d+)?\\s*([½¼¾⅓⅔])$").find(t)?.let { return (it.groupValues[1].toDoubleOrNull() ?: 0.0) + FRACTIONS.getValue(it.groupValues[2]) }
        Regex("^(?:(\\d+)\\s+)?(\\d)\\s*/\\s*(\\d)$").find(t)?.let { m ->
            val d = m.groupValues[3].toDouble().takeIf { it > 0 } ?: return null
            return (m.groupValues[1].toDoubleOrNull() ?: 0.0) + m.groupValues[2].toDouble() / d
        }
        // „1.000 g“ ist tausend
        if (Regex("\\d{1,2}\\.\\d{3}").matches(t)) return t.replace(".", "").toDouble()
        return t.replace(',', '.').toDoubleOrNull()
    }

    private val WORDS = mapOf("ein" to 1.0, "eine" to 1.0, "einen" to 1.0, "einem" to 1.0, "einer" to 1.0, "eines" to 1.0, "halbe" to 0.5, "halber" to 0.5, "halbes" to 0.5, "zwei" to 2.0, "drei" to 3.0, "vier" to 4.0)
    private val FRACTIONS = mapOf("½" to 0.5, "¼" to 0.25, "¾" to 0.75, "⅓" to 1 / 3.0, "⅔" to 2 / 3.0)

    /** „2-3“ und „2 bis 3“: die Mitte. */
    private fun count(s: String): Double? {
        val p = s.split(Regex("\\s*(?:-|–|—|bis)\\s*")).mapNotNull(::number)
        return if (p.isEmpty()) null else p.average().takeIf { it > 0 }
    }

    /** „2 Eier (Größe M)“ doppelt: „4 Eier“. Ohne Zahl im Rezept steht das Gewicht da. */
    fun scaled(i: Ingredient, f: Double): String {
        val t = i.text.replace(Regex("\\s*\\([^)]*\\)?"), "").trim()
        val m = Regex("^$NUM(?:\\s*(?:-|–|—|bis)\\s*$NUM)?").find(t)
        val n = m?.let { count(it.value) } ?: return "${Math.round(i.food.grams * f)} ${Units.short(i.food.name)} ${i.food.name}"
        val rest = t.substring(m.range.last + 1)
        // „1 Zwiebel“ doppelt sind „2 Zwiebeln“
        return amount(n * f) + if (n <= 1 && n * f > 1) rest.replace(ONE) { it.value + "n" } else rest
    }

    private val ONE = Regex("^\\s*(?:\\p{Ll}+\\s)?(?:\\p{L}*zwiebel|Kartoffel|Karotte|Möhre|\\p{L}*[Tt]omate|Zitrone|Limette|Banane|Gurke|Aubergine|Schalotte|Zehe|Dose|Scheibe|Tasse|Stange|Prise)\\b", RegexOption.IGNORE_CASE)

    private fun amount(v: Double): String {
        val whole = v.toInt()
        val part = FRACTIONS.entries.firstOrNull { kotlin.math.abs(v - whole - it.value) < 0.02 }?.key
        return when {
            v >= 10 || kotlin.math.abs(v - Math.round(v)) < 0.02 -> "${Math.round(v)}"
            part != null -> if (whole == 0) part else "$whole$part"
            else -> "%.1f".format(java.util.Locale.GERMANY, v)
        }
    }

    // ---- Zeilen ordnen ----

    /**
     * Von oben nach unten; stehen Menge und Zutat in zwei Spalten („250 g | Mehl“), werden sie verbunden.
     * Zwei Zutaten nebeneinander bleiben getrennt.
     */
    fun order(rows: List<TextRow>): List<String> {
        val lines = ArrayList<MutableList<TextRow>>()
        for (r in rows.filter { it.text.isNotBlank() }.sortedBy { it.top + it.bottom }) {
            val same = lines.lastOrNull()?.takeIf { l ->
                val o = min(l.maxOf { it.bottom }, r.bottom) - max(l.minOf { it.top }, r.top)
                o > 0.5 * min(r.height, l.minOf { it.height })
            }
            if (same != null) same += r else lines += mutableListOf(r)
        }
        return lines.flatMap { l ->
            val out = ArrayList<String>()
            for (r in l.sortedBy { it.left }) {
                val t = r.text.trim()
                val before = out.lastOrNull()
                if (before != null && ONLY_AMOUNT.matches(before.replace(BULLET, "")) && t.first().isLetter()) out[out.size - 1] = "$before $t" else out += t
            }
            out
        }
    }

    // ---- Zutaten ----

    /** null, wenn sich keine zwei Zutaten mit Menge finden. Die Nährwerte kommen danach aus der Tabelle. */
    fun parse(rows: List<TextRow>): RecipeDraft? {
        val d = parseLines(order(rows)) ?: return null
        return d.copy(name = title(rows) ?: d.name)
    }

    fun parseLines(lines: List<String>): RecipeDraft? {
        val items = lines.flatMap { it.split(Regex(",\\s+(?=(?:$NUM)\\s*\\p{L})")) }.mapNotNull(::ingredient).distinctBy { it.text.lowercase() }.take(40)
        if (items.count { it.hasAmount } < 2) return null
        val (n, text, what) = portions(lines) ?: Triple(null, "", "")
        return RecipeDraft(what, n, text, items)
    }

    /** Salz, Wasser, Gewürze: ohne Bedeutung für die Kalorien. */
    fun negligible(name: String) = SKIP.matches(name.trim())

    fun ingredient(raw: String): Ingredient? {
        val line = raw.trim().replace(BULLET, "").replace(Regex("^[lI](?=\\d)"), "1").replace(Regex("\\s+"), " ").trimEnd(',', ';', '.', ' ')
        // „1. Mehl sieben“ ist ein Arbeitsschritt
        if (line.length !in 3..90 || Regex("^\\d{1,2}[.)]\\s").containsMatchIn(line)) return null
        val m = LINE.find(line)
        if (m == null) {
            val o = OPEN.find(line) ?: return null
            val name = o.groupValues[1].ifBlank { o.groupValues[2] }.trim().takeIf { it.split(' ').size <= 3 } ?: return null
            if (SKIP.matches(name)) return null
            val food = known(name)
            return Ingredient(food.copy(grams = 10.0), line, emojiOf(food.name), hasAmount = false)
        }
        val n = count(m.groupValues[1]) ?: return null
        val unit = m.groupValues[2].lowercase()
        val rest = m.groupValues[3].trim()
        if (NOT_FOOD.containsMatchIn(rest)) return null
        // Klammern und Nachsätze gehören nicht zum Namen, Fettstufen schon
        val inner = Regex("\\(([^)]*)\\)?").findAll(rest).map { it.groupValues[1] }.toList()
        var name = rest.replace(Regex("\\([^)]*\\)?"), " ").substringBefore(',').substringBefore(" oder ").replace(Regex("\\s+"), " ").trim().trimEnd('*', '.', ':', '-', ' ')
        inner.firstOrNull { it.contains('%') }?.let { name += " " + it.replace(Regex("(?i)\\s*fett.*"), "") }
        if (name.length < 2 || name.split(' ').size > 6 || SKIP.matches(name)) return null
        if ((unit == "g" || unit == "gr") && NUTRIENT.matches(name)) return null
        // ohne Einheit muss etwas Zählbares dastehen, kein Satz („2 bis 3 mal wenden“, „3 große Fehler beim …“)
        if (unit.isEmpty() && (name.split(' ').size > 3 || name.split(' ').none { it.first().isUpperCase() })) return null
        // „1 l Brühe“ wird leicht als „11 Brühe“ gelesen
        val litres = if (unit.isEmpty()) Regex("^(\\d)1$").find(m.groupValues[1].trim())?.takeIf { Units.isLiquid(name) }?.groupValues?.get(1) else null
        if (litres != null) return ingredient("$litres l $rest")?.copy(sure = false)
        val food = known(name)
        val each = inner.firstNotNullOfOrNull { Regex("(\\d+(?:[.,]\\d+)?)\\s*(kg|g|ml)\\b", RegexOption.IGNORE_CASE).find(it) }
            ?.let { g -> number(g.groupValues[1])?.times(if (g.groupValues[2].lowercase() == "kg") 1000 else 1) }
        val grams = grams(n, unit, food.name, each) ?: 0.0
        return Ingredient(food.copy(grams = grams.coerceAtMost(20_000.0)), line, emojiOf(food.name), hasAmount = grams > 0)
    }

    private fun emojiOf(name: String) = EMOJI.firstOrNull { (r, _) -> r.containsMatchIn(name.lowercase()) }?.second ?: "🥣"
    private val EMOJI = listOf(
        "eier|^ei$|eigelb|eiweiß" to "🥚", "mehl|stärke|grieß|haferflocken" to "🌾", "zucker|puddingpulver|backpulver|sirup" to "🥄", "honig" to "🍯", "milch|sahne|joghurt|quark|schmand|rahm" to "🥛",
        "olivenöl|öl$" to "🫒", "butter|margarine" to "🧈", "käse|mozzarella|parmesan|feta|gouda" to "🧀", "kartoffel" to "🥔", "karotte|möhre" to "🥕", "zwiebel|schalotte" to "🧅", "knoblauch" to "🧄",
        "tomate" to "🍅", "paprika" to "🫑", "linsen|bohnen|erbsen" to "🫘", "reis" to "🍚", "nudel|spaghetti|penne|pasta" to "🍝", "hack|rind|schwein|steak" to "🥩", "hähnchen|huhn|pute" to "🍗", "speck|schinken" to "🥓",
        "würst|wurst" to "🌭", "lachs|fisch|thunfisch" to "🐟", "garnele" to "🦐", "schoko|kakao|kuvertüre" to "🍫", "mandel|nuss|nüsse" to "🥜", "apfel|äpfel" to "🍎", "zitrone" to "🍋", "banane" to "🍌", "beere" to "🍓",
        "petersilie|basilikum|spinat|schnittlauch" to "🌿", "brokkoli" to "🥦", "champignon|pilz" to "🍄", "brot|brötchen|toast" to "🍞",
    ).map { (r, e) -> Regex(r) to e }

    /** Ohne genauere Angabe ist im Rezept das gemeint. */
    private val USUAL: Map<String, String> = listOf(
        "milch|vollmilch|kuhmilch|warme milch|lauwarme milch" to "Vollmilch frisch, 3,5 % Fett, pasteurisiert",
        "sahne|schlagsahne|süße sahne|schlagrahm" to "Schlagsahne mind. 30 % Fett",
        "quark|magerquark" to "Speisequark Magerstufe, Magerquark < 10 % Fett i. Tr.", "frischkäse" to "Frischkäsezubereitung Natur, mind. 60 % Fett i. Tr.",
    ).flatMap { (k, v) -> k.split('|').map { it to v } }.toMap()

    /** Kürzester Name, zu dem es Tabellenwerte gibt: „neutrales Öl“ → „Öl“, aber „rote Linsen“ bleibt. */
    private fun known(name: String): FoodItem {
        val words = name.split(' ')
        // höchstens Eigenschaftswörter am Anfang weglassen („große“, „neutrales“, „frisch gemahlener“)
        val adjectives = words.takeWhile { it.first().isLowerCase() || it.endsWith('.') }.size.coerceAtMost(words.size - 1)
        for (i in 0..adjectives) {
            val n = words.drop(i).joinToString(" ")
            val usual = USUAL[n.lowercase()]
            val f = FoodItem(n, 100.0, 0.0, search = usual)
            if (usual != null || RecipeScan.raw(f)?.ref != null || Bls.apply(f).ref != null) return f
        }
        return FoodItem(words.drop(adjectives).joinToString(" "), 0.0, 0.0)
    }

    // ---- Mengen ----

    /** Löffel, Stück und Packung in Gramm; null, wenn es dafür kein übliches Gewicht gibt. */
    private fun grams(n: Double, unit: String, name: String, each: Double?): Double? {
        val low = name.lowercase()
        return when (unit) {
            "g", "gr", "gramm", "ml" -> n
            "kg", "l", "liter" -> n * 1000
            "cl" -> n * 10
            "dl" -> n * 100
            "el", "esslöffel" -> n * (SPOON.firstOrNull { (r, _) -> r.containsMatchIn(low) }?.second ?: 15.0)
            "tl", "teelöffel" -> n * (SPOON.firstOrNull { (r, _) -> r.containsMatchIn(low) }?.second ?: 15.0) / 3
            "prise", "prisen", "msp", "messerspitze", "messerspitzen", "tropfen" -> n * 0.5
            "spritzer" -> n * 3
            "schuss" -> n * 20
            "handvoll" -> n * 30
            else -> (each ?: piece(unit, low, name))?.let { it * n }
        }
    }

    private val SPOON = listOf(
        "öl$|schmalz" to 10.0, "mehl|stärke|puddingpulver|kakao|paniermehl|semmelbrösel|haferflocken|parmesan|nüsse|mandeln|puderzucker" to 10.0, "backpulver" to 9.0, "honig|sirup|marmelade|mus$|nutella" to 20.0,
    ).map { (r, g) -> Regex(r) to g }

    private val PACK = listOf(
        "backpulver" to 15.0, "vanillezucker|vanillinzucker" to 8.0, "trockenhefe|hefe" to 7.0, "puddingpulver" to 37.0, "sahnesteif" to 8.0, "gelatine" to 9.0, "butter|frischkäse|feta" to 200.0,
        "mozzarella" to 125.0, "sahne|schmand|crème fraîche|creme fraiche|saure" to 200.0, "quark" to 250.0, "joghurt" to 150.0, "blätterteig" to 275.0, "nudel|spaghetti" to 500.0,
    ).map { (r, g) -> Regex(r) to g }

    private val PIECE = listOf(
        "eigelb" to 18.0, "eiweiß|eiklar" to 33.0, "^ei$|eier$|hühnerei" to 60.0, "frühlingszwiebel|lauchzwiebel" to 15.0, "schalotte" to 25.0, "zwiebel" to 80.0, "knoblauch" to 3.0, "karotte|möhre" to 80.0,
        "süßkartoffel" to 200.0, "kartoffel" to 80.0, "kirschtomate|cocktailtomate" to 15.0, "tomate" to 80.0, "paprika" to 150.0, "zucchini" to 200.0, "aubergine" to 250.0, "gurke" to 400.0, "lauch|porree" to 150.0,
        "champignon" to 15.0, "brokkoli|broccoli" to 400.0, "blumenkohl" to 700.0, "avocado" to 150.0, "zitrone" to 80.0, "limette" to 50.0, "orange" to 150.0, "apfel|äpfel" to 180.0, "birne" to 170.0, "banane" to 120.0,
        "chili|peperoni" to 10.0, "würstchen|wiener" to 70.0, "bratwurst|bratwürste" to 120.0, "schnitzel|hähnchenbrust|filet" to 150.0, "brötchen" to 60.0, "mozzarella" to 125.0, "tortilla|wrap" to 60.0,
    ).map { (r, g) -> Regex(r) to g }

    private fun List<Pair<Regex, Double>>.of(low: String) = firstOrNull { (r, _) -> r.containsMatchIn(low) }?.second

    private fun piece(unit: String, low: String, name: String): Double? = when {
        unit.startsWith("dose") -> if ("thunfisch" in low) 150.0 else if ("tomate" in low) 400.0 else if ("mais" in low) 285.0 else if ("kokosmilch" in low) 400.0 else 240.0
        unit == "glas" || unit == "gläser" -> 200.0
        unit == "becher" -> PACK.of(low) ?: 200.0
        unit.startsWith("tasse") -> if (Units.isLiquid(name)) 150.0 else if ("zucker" in low || "reis" in low) 150.0 else 100.0
        unit == "würfel" -> if ("hefe" in low) 42.0 else 10.0
        unit in setOf("päckchen", "pckg", "pck", "pkt", "pk", "packung", "packungen", "beutel", "kugel", "kugeln") -> PACK.of(low)
        unit == "bund" -> if ("zwiebel" in low) 120.0 else if ("suppen" in low) 300.0 else if ("karotte" in low || "möhre" in low) 500.0 else 30.0
        unit.startsWith("zweig") || unit.startsWith("blatt") || unit == "blätter" || unit.startsWith("stiel") -> if ("gelatine" in low) 2.0 else 1.0
        unit.startsWith("zehe") -> 3.0
        unit.startsWith("knolle") -> if ("knoblauch" in low) 40.0 else PIECE.of(low)
        unit.startsWith("scheibe") -> Portions.unitsFor(name).firstOrNull { it.singular == "Scheibe" }?.grams ?: 20.0
        else -> PIECE.of(low) ?: Portions.unitsFor(name).firstOrNull { it.grams > 1 && it.singular !in setOf("Portion", "Teller", "Handvoll", "Glas", "Packung", "Becher", "Esslöffel", "Teelöffel", "Brot-Portion") }?.grams
    }

    // ---- Portionen und Name ----

    private val NUMBERED = "(\\d{1,2})(?:\\s*(?:-|–|—|bis)\\s*\\d{1,2})?"
    private val PEOPLE = Regex("(?:für|ergibt|reicht für)?\\s*(?:etwa|ca\\.?|circa|rund|ungefähr)?\\s*$NUMBERED\\s*(Personen|Person|Portionen|Portion|Stücke?|Pers\\.?)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val MAKES = Regex("(?:[Ff]ür|[Ee]rgibt)\\s+(?:etwa|ca\\.?|circa|rund|ungefähr)?\\s*$NUMBERED\\s+((?:\\p{Ll}+\\s)?\\p{Lu}\\p{L}+|(?:große|kleine|mittlere|mittelgroße|dicke|dünne)\\b)")
    private val LABEL = Regex("(?:Portionen|Personen)\\s*:?\\s*(\\d{1,2})(?!\\d)", RegexOption.IGNORE_CASE)
    private val TIME = Regex("minute|stunde|tage?\\b|woche|grad|euro|std|jahre|monate", RegexOption.IGNORE_CASE)

    /** Zahl, wörtliche Stelle und bei „3 große Waffeln“ das Gericht. */
    private fun portions(lines: List<String>): Triple<Double, String, String>? {
        fun ok(s: String) = s.toDoubleOrNull()?.takeIf { it in 1.0..RecipeScan.MAX_PORTIONS }
        for (l in lines) {
            PEOPLE.find(l)?.let { m -> ok(m.groupValues[1])?.let { return Triple(it, tidy(m.value), "") } }
            MAKES.find(l)?.takeIf { !TIME.containsMatchIn(it.groupValues[2]) }?.let { m ->
                ok(m.groupValues[1])?.let { return Triple(it, tidy(m.value), m.groupValues[2].substringAfterLast(' ').takeIf { w -> w.first().isUpperCase() }.orEmpty()) }
            }
            LABEL.find(l)?.let { m -> ok(m.groupValues[1])?.let { return Triple(it, tidy(m.value), "") } }
        }
        return null
    }

    private fun tidy(s: String) = s.trim().replace(Regex("^(Für|Ergibt)")) { it.value.lowercase() }

    /** Überschrift: deutlich größer als der Text und über der ersten Zutat. */
    private fun title(rows: List<TextRow>): String? {
        if (rows.isEmpty()) return null
        val middle = rows.map { it.height }.sorted()[rows.size / 2]
        val first = rows.filter { ingredient(it.text)?.hasAmount == true || ONLY_AMOUNT.matches(it.text.trim()) }.minOfOrNull { it.top } ?: return null
        return rows.filter { r ->
            val t = r.text.trim()
            r.bottom <= first + middle / 2 && r.height >= 1.35 * middle && t.length in 4..60 && t.first().isUpperCase() && t.any { it.isLowerCase() } &&
                !Regex("zutaten|zubereitung|rezepte?$|portion|personen|menü|https?|www|\\.(?:de|com)|\\d", RegexOption.IGNORE_CASE).containsMatchIn(t)
        }.maxByOrNull { it.height }?.text?.trim()
    }
}
