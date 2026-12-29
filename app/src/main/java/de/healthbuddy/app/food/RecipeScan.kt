package de.healthbuddy.app.food

import de.healthbuddy.app.ai.Bls
import de.healthbuddy.app.ai.FoodItem
import de.healthbuddy.app.coach.Coach
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

/** Eine Zutat vom Rezeptfoto. [food] trägt Menge und Nährwerte für das ganze Rezept. */
data class Ingredient(
    val food: FoodItem,
    /** So steht es im Rezept („3 Karotten“); nach einer Änderung aus Menge und Name gebildet. */
    val text: String,
    val emoji: String = "🥣",
    /** false: Im Rezept steht keine Menge („Öl zum Anbraten“), dann fragt die App nach. */
    val hasAmount: Boolean = true,
    /** false: schlecht lesbar, bitte prüfen. */
    val sure: Boolean = true,
    val sugarG: Double? = null,
    val fiberG: Double? = null,
) {
    /** Werte stammen aus einer Tabelle oder von der Packung, nicht aus einer Schätzung. */
    val known: Boolean get() = food.ref != null

    /** Neue Menge, Nährwerte im Verhältnis mitgerechnet. */
    fun withGrams(g: Double, label: String = "${g.roundToInt()} ${Units.short(food.name)} ${food.name}"): Ingredient {
        val f = if (food.grams > 0) g / food.grams else 0.0
        return copy(
            food = food.copy(grams = g, kcal = food.kcal * f, proteinG = food.proteinG * f, carbsG = food.carbsG * f, fatG = food.fatG * f),
            text = label, sure = true, sugarG = sugarG?.times(f), fiberG = fiberG?.times(f),
        )
    }

    fun asRecipeItem() = RecipeItem(food.name, food.grams, food.kcal, food.proteinG, food.carbsG, food.fatG, sugarG, fiberG)
}

/** Alles, was vom Foto kam und noch geprüft wird. */
data class RecipeDraft(
    val name: String,
    /** Portionen laut Rezept, null = steht nicht da. */
    val portions: Double?,
    /** Wörtlich, z. B. „für 4 Personen“. */
    val portionsText: String,
    val items: List<Ingredient>,
) {
    /** Zweite Seite: was schon da ist, bleibt; Neues kommt dazu. */
    operator fun plus(o: RecipeDraft): RecipeDraft {
        val have = items.map { it.text.lowercase() }.toSet()
        return RecipeDraft(
            name.ifBlank { o.name }, portions ?: o.portions, portionsText.ifBlank { o.portionsText },
            items + o.items.filter { it.text.lowercase() !in have },
        )
    }

    /** Das ganze Rezept in anderer Menge gemacht, z. B. 2.0 = doppelt. */
    fun times(f: Double): RecipeDraft = if (f == 1.0) this else copy(items = items.map { it.withGrams(it.food.grams * f, RecipeText.scaled(it, f)).copy(sure = it.sure) })

    fun recipe(portions: Double, id: Long = System.currentTimeMillis()) =
        Recipe(id, name.trim(), portions, items.map { it.asRecipeItem() }, Recipes.emojiFor(name))
}

/** Rezept fotografieren: Anfrage an die KI, Antwort lesen, Nährwerte für rohe Zutaten. */
object RecipeScan {
    const val MAX_PORTIONS = 60.0
    /** Darunter lohnt sich keine Rückfrage nach der Menge (Petersilie, Zitronensaft). */
    private const val ASK_FROM_KCAL = 25.0
    private const val SPOON_G = 10.0

    fun prompt(): Pair<String, String> {
        val system = "Du liest Kochrezepte von Fotos ab, gedruckt oder handgeschrieben. Du erfindest keine Zutaten. Antworte nur mit JSON."
        val user = """
Lies das Rezept auf dem Foto. Nimm nur Zutaten, die dort stehen, auch wenn sie erst im Text der Zubereitung genannt werden, jede nur einmal.
Lass Wasser, Salz, Pfeffer und Gewürze in kleinen Mengen weg.
name: Name des Gerichts wie im Rezept, sonst ein kurzer passender Name.
portionen: Zahl, wenn im Rezept steht, wie viele Portionen, Personen oder Stück es ergibt (bei "4 bis 6" die kleinere), sonst null. Rate nicht.
portionen_text: diese Stelle wörtlich, z. B. "für 4 Personen", sonst "".
zutaten, je Zutat für das GANZE Rezept, nicht je Portion:
- text: Menge und Zutat kurz wie im Rezept, z. B. "300 g Linsen", "3 Karotten", "1 Dose Mais".
- name: nur das Lebensmittel, z. B. "Karotten".
- marke: nur, wenn eine Marke dasteht, sonst "".
- bls: Name wie in der deutschen Nährwerttabelle, im Zustand der Zutat vor dem Kochen, z. B. "Kartoffel geschält, roh", "Teigwaren eifrei, roh", "Linse reif".
- gramm: Gewicht der ganzen Menge in Gramm oder ml. Rechne Stück, EL (Öl 10 g), TL, Tassen, Bund und Dosen (Abtropfgewicht) um. Nudeln, Reis und Hülsenfrüchte trocken wiegen, wenn sie trocken hineinkommen.
- menge: false, wenn keine Menge dasteht ("Öl zum Anbraten"); gramm ist dann die übliche Menge.
- sicher: false, wenn du Zutat oder Zahl nicht sicher lesen kannst.
- kcal, protein, carbs, fat, zucker, ballaststoffe: für genau diese gramm.
- emoji: ein passendes Emoji.
Format: {"name":"…","portionen":null,"portionen_text":"","zutaten":[{"text":"…","name":"…","marke":"","bls":"…","gramm":0,"menge":true,"sicher":true,"kcal":0,"protein":0,"carbs":0,"fat":0,"zucker":0,"ballaststoffe":0,"emoji":"🥕"}]}
Ist kein Rezept zu sehen: {"zutaten":[]}
""".trim()
        return system to user
    }

    /** Dieselbe Aufgabe für eine KI, die nur Text liest: [text] kommt aus der Texterkennung. */
    fun promptText(text: String): Pair<String, String> {
        val (_, user) = prompt()
        return "Du liest Kochrezepte aus erkanntem Text ab. Du erfindest keine Zutaten. Antworte nur mit JSON." to
            user.replace("Lies das Rezept auf dem Foto.", "Unten steht der Text eines Rezeptfotos, Zeile für Zeile, mit möglichen Lesefehlern und Beiwerk der Webseite (Menü, Werbung). Lies daraus das Rezept.") +
            "\n\nText vom Foto:\n" + text.take(5000)
    }

    /** Für die kleine KI auf dem Handy: nur abschreiben, [RecipeText] macht den Rest. */
    const val COPY = "Schreibe die Zutaten aus dem Rezept auf dem Foto ab, eine pro Zeile, mit Menge, zum Beispiel:\n300 g Linsen\n3 Karotten\n" +
        "Steht dort, für wie viele Personen, schreibe als erste Zeile zum Beispiel: für 4 Personen\nNichts anderes schreiben, nichts erfinden. Ist kein Rezept zu sehen, schreibe: kein Rezept"

    private fun JSONObject.num(key: String): Double? = when (val v = opt(key)) {
        is Number -> v.toDouble()
        is String -> Regex("\\d+(?:[.,]\\d+)?").find(v)?.value?.replace(',', '.')?.toDoubleOrNull()
        else -> null
    }?.takeIf { it.isFinite() && it >= 0 }

    private fun JSONObject.word(key: String) = optString(key).trim().takeIf { it != "null" }.orEmpty()

    /** null, wenn auf dem Foto keine Zutaten zu lesen waren. */
    fun parse(text: String): RecipeDraft? {
        val o = Coach.jsonObject(text) ?: return null
        val arr = o.optJSONArray("zutaten") ?: return null
        val items = (0 until arr.length()).mapNotNull { i ->
            val z = arr.optJSONObject(i) ?: return@mapNotNull null
            val name = z.word("name").ifBlank { z.word("text") }.ifBlank { return@mapNotNull null }
            if (RecipeText.negligible(name)) return@mapNotNull null
            val g = z.num("gramm")?.takeIf { it in 0.5..20_000.0 }
            val food = FoodItem(
                name, g ?: 0.0, z.num("kcal") ?: 0.0, z.num("protein") ?: 0.0, z.num("carbs") ?: 0.0, z.num("fat") ?: 0.0,
                search = z.word("bls").ifBlank { null }, brand = z.word("marke").ifBlank { null },
            )
            Ingredient(
                food, z.word("text").ifBlank { name }, z.word("emoji").ifBlank { "🥣" },
                hasAmount = z.optBoolean("menge", true) && g != null, sure = z.optBoolean("sicher", true),
                sugarG = z.num("zucker"), fiberG = z.num("ballaststoffe"),
            )
        }.distinctBy { it.text.lowercase() }.take(40)
        if (items.isEmpty()) return null
        return RecipeDraft(o.word("name"), o.num("portionen")?.takeIf { it in 1.0..MAX_PORTIONS }, o.word("portionen_text"), items)
    }

    // ---- Nährwerte: im Rezept stehen rohe Zutaten, im Alltag sagt man „Nudeln“ und meint gekochte ----

    private val RAW: Map<String, List<String>> = listOf(
        "nudeln|pasta|spaghetti|penne|fusilli|makkaroni|farfalle|rigatoni|linguine|lasagneplatten|lasagneblätter|suppennudeln|teigwaren" to "Teigwaren eifrei, roh",
        "vollkornnudeln|vollkornspaghetti|vollkornpasta" to "Vollkornteigwaren eifrei, roh",
        "eiernudeln|bandnudeln|tagliatelle" to "Eierteigwaren roh",
        "reis|basmatireis|jasminreis|langkornreis|risottoreis|rundkornreis|milchreis|parboiled reis" to "Reis poliert, roh",
        "naturreis|vollkornreis" to "Reis unpoliert, roh",
        "linsen|tellerlinsen|berglinsen|braune linsen|grüne linsen|belugalinsen" to "Linse reif",
        "rote linsen" to "Linse rot reif",
        "couscous" to "Couscous (Hartweizen) roh", "bulgur" to "Bulgur (Hartweizen) roh", "quinoa" to "Quinoa weiß, roh",
        "kartoffeln|kartoffel|festkochende kartoffeln|mehligkochende kartoffeln" to "Kartoffel geschält, roh",
        "karotten|karotte|möhren|möhre" to "Karotte/Möhre, roh",
        "lauch|porree|lauchstange" to "Porree/Lauch, roh",
        "knoblauch|knoblauchzehe|knoblauchzehen" to "Knoblauch roh",
        "tomaten|tomate|kirschtomaten|cocktailtomaten" to "Tomate roh",
        "champignons|champignon" to "Champignon roh", "spinat|blattspinat" to "Spinat roh", "brokkoli|broccoli" to "Broccoli roh",
        "passierte tomaten|tomatenpassata|passata" to "Tomaten passiert/Tomatenpüree",
        "gehackte tomaten|stückige tomaten|geschälte tomaten|dosentomaten" to "Tomate geschält, Konserve",
        "ei|eier" to "Hühnerei roh", "eigelb|eigelbe" to "Hühnerei Eigelb, roh", "eiweiß|eiklar" to "Hühnerei Eiklar, roh",
        "mehl|weizenmehl" to "Weizen Mehl, Type 405", "dinkelmehl" to "Dinkel Mehl, Type 630",
        "öl|pflanzenöl|speiseöl|rapsöl|bratöl" to "Rapsöl/Rüböl", "olivenöl" to "Olivenöl", "sonnenblumenöl" to "Sonnenblumenöl",
        "speisestärke|stärke|maisstärke" to "Mais Stärke", "kartoffelstärke" to "Kartoffelstärke (Kartoffelmehl)",
        "puddingpulver|vanillepuddingpulver|vanille-puddingpulver|puddingpulver vanille" to "Puddingpulver Vanille, ungezuckert", "schokoladenpuddingpulver" to "Puddingpulver Schokolade, ungezuckert",
        "brauner zucker|rohrzucker|rohzucker" to "Zucker braun (Kandisfarin/Rohzucker)", "vanillinzucker" to "Vanillezucker",
        "trockenhefe" to "Backhefe getrocknet (Trockenbackhefe)", "hefe|frische hefe" to "Backhefe frisch (Frischbackhefe)",
        "kakao|kakaopulver|backkakao" to "Kakaopulver schwach entölt", "zartbitterschokolade" to "Zartbitter-/Halbbitterschokolade",
        "mandeln|gemahlene mandeln|gehackte mandeln|mandelblättchen" to "Mandel süß", "haselnüsse|gemahlene haselnüsse" to "Haselnuss", "walnüsse" to "Walnuss",
        "rosinen" to "Rosine/Sultanine (Weinbeere getrocknet)", "kokosmilch" to "Kokosmilch/Kokosnussmilch", "petersilie" to "Petersilienblatt roh",
        "parmesan" to "Parmesan mind. 30 % Fett i. Tr.", "mozzarella" to "Mozzarella mind. 45 % Fett i. Tr.", "feta" to "Feta mind. 45 % Fett i. Tr.",
        "zucchini" to "Zucchini roh", "aubergine|auberginen" to "Aubergine roh", "zitrone|zitronen" to "Zitrone roh",
        "rinderhack|rinderhackfleisch" to "Rind Hackfleisch, roh", "schweinehack|schweinehackfleisch" to "Schwein Hackfleisch, roh",
        "hähnchenbrust|hähnchenbrustfilet|hähnchenbrustfilets|hühnerbrust|hähnchenfilet" to "Hähnchen Brustfilet, roh",
        "lachs|lachsfilet|lachsfilets" to "Lachs roh",
        "schmand" to "Sauerrahm/Schmand, mind. 20 % Fett", "saure sahne|sauerrahm" to "Sauerrahm/Saure Sahne, mind. 10 % Fett",
        "crème fraîche|creme fraiche|crème fraiche" to "Sauerrahm/Creme fraiche, 30 % Fett",
    ).flatMap { (keys, n) -> keys.split('|').map { it to listOf(n) } }.toMap() + mapOf(
        // halb und halb: Mittelwert aus Rind und Schwein
        "hackfleisch" to listOf("Schwein Hackfleisch, roh", "Rind Hackfleisch, roh"),
        "gemischtes hackfleisch" to listOf("Schwein Hackfleisch, roh", "Rind Hackfleisch, roh"),
        "gemischtes hack" to listOf("Schwein Hackfleisch, roh", "Rind Hackfleisch, roh"),
    )

    private val CANNED: Map<String, String> = listOf(
        "kichererbsen" to "Kichererbse reif, gekocht", "kidneybohnen" to "Kidneybohne reif, gekocht", "linsen" to "Linse reif, gekocht",
        "mais" to "Zuckermais Konserve, abgetropft", "tomaten" to "Tomate geschält, Konserve",
    ).toMap()

    private val COOKED = Regex("gekocht|gegart|vorgegart|vom vortag|gebraten|fertig|frische nudeln")
    private val CAN = Regex("\\b(dosen?|gläser|glas|konserve|büchsen?|abgetropft)\\b")

    /**
     * Tabellenwerte für eine Zutat, wie sie in den Topf kommt; null, wenn der normale Weg gilt.
     * [text] ist die Zeile im Rezept: „1 Dose Linsen“ sind keine trockenen Linsen.
     */
    fun raw(item: FoodItem, text: String = ""): FoodItem? {
        if (item.grams <= 0 || !Bls.isLoaded) return null
        val n = item.name.lowercase().replace(Regex("\\(.*?\\)"), "").trim().replace(Regex("\\s+"), " ")
        val line = "${item.name} $text".lowercase()
        if (COOKED.containsMatchIn(line)) return null
        val canned = CAN.containsMatchIn(line)
        val named = item.search?.takeIf { !canned && !COOKED.containsMatchIn(it.lowercase()) }?.let(Bls::named)?.takeIf { f ->
            // die Kalorien der KI müssen ungefähr passen, sonst hat sie das falsche Lebensmittel genannt
            val ai = item.kcal / item.grams * 100
            f.kcal > 0 && (item.kcal <= 0 || ai / f.kcal in 0.4..2.5)
        }
        if (named != null) return item.of(listOf(named))
        val names = if (canned) CANNED[n]?.let(::listOf) ?: RAW[n]?.takeIf { n !in DRY } else RAW[n]
        val foods = names?.mapNotNull(Bls::named)?.takeIf { it.isNotEmpty() } ?: return null
        return item.of(foods)
    }

    private fun FoodItem.of(foods: List<Bls.Food>): FoodItem {
        val x = grams / 100
        return copy(
            kcal = foods.map { it.kcal }.average() * x, proteinG = foods.map { it.protein }.average() * x,
            carbsG = foods.map { it.carbs }.average() * x, fatG = foods.map { it.fat }.average() * x, ref = foods.first().name,
        )
    }

    /** Trocken ganz anders als aus der Dose. */
    private val DRY = setOf("nudeln", "reis", "linsen", "tellerlinsen", "berglinsen", "braune linsen", "grüne linsen", "belugalinsen", "rote linsen", "couscous", "bulgur", "quinoa")

    /** Zucker und Ballaststoffe zur Tabellenzeile in [FoodItem.ref]; sonst bleibt die Angabe der KI. */
    fun details(i: Ingredient): Ingredient {
        val own = i.food.sugarG.takeIf { OwnFoods.isOwn(i.food.ref) }
        if (own != null) return i.copy(sugarG = own)
        val f = i.food.ref?.let(Bls::named) ?: return i
        val x = i.food.grams / 100
        return i.copy(sugarG = f.sugar * x, fiberG = f.fiber * x)
    }

    // ---- Rückfrage bei fehlender Menge ----

    /** Zutaten ohne Menge, bei denen die Antwort für die Kalorien zählt. */
    fun toAsk(d: RecipeDraft): List<Int> =
        d.items.indices.filter { !d.items[it].hasAmount && (d.items[it].food.kcal >= ASK_FROM_KCAL || d.items[it].food.grams <= 0) }

    private val FAT = Regex("öl$|öl |^butter|butterschmalz|margarine|schmalz|fett")

    /** Auswahl zur fehlenden Menge: Esslöffel bei Fett, sonst um die übliche Menge herum. */
    fun choices(i: Ingredient): List<Pair<String, Double>> {
        if (FAT.containsMatchIn(i.food.name.lowercase())) return (1..3).map { "$it EL" to it * SPOON_G }
        val g = i.food.grams.takeIf { it > 0 } ?: return emptyList()
        val step = if (g >= 100) 50 else if (g >= 20) 10 else 5
        return listOf(0.5, 1.0, 2.0).map { ((g * it / step).roundToInt() * step).coerceAtLeast(step) }.distinct()
            .map { "$it ${Units.short(i.food.name)}" to it.toDouble() }
    }

    /** Die übliche Menge auf eine der Auswahlmöglichkeiten legen, damit eine davon schon gewählt ist. */
    fun preselect(i: Ingredient): Ingredient {
        if (i.hasAmount || i.food.grams <= 0) return i
        val g = choices(i).minByOrNull { abs(it.second - i.food.grams) }?.second ?: return i
        return i.withGrams(g, i.text).copy(sure = i.sure)
    }
}
