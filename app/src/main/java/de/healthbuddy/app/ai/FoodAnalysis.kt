package de.healthbuddy.app.ai

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/** Ein erkanntes Lebensmittel mit geschätzten Nährwerten. */
data class FoodItem(
    val name: String,
    val grams: Double,
    val kcal: Double,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    /** Suchname für die Nährwerttabelle, von der KI (z. B. „Kartoffel gekocht“). */
    val search: String? = null,
    /** Marke, wenn die KI ein Markenprodukt erkannt hat (dann Open Food Facts). */
    val brand: String? = null,
    /** Woher die Nährwerte kommen, z. B. BLS-Name; null = KI-Schätzung. */
    val ref: String? = null,
    /** Gesagte Stückzahl („2 Zimtsterne“), falls erkannt. */
    val count: Double? = null,
    /** Davon Zucker, nur bei eigenen Lebensmitteln bekannt. */
    val sugarG: Double = 0.0,
)

/** Ergebnis einer Analyse (Text oder Foto). */
data class FoodAnalysis(
    val isFood: Boolean,
    val title: String,
    val items: List<FoodItem>,
    /** Wer die Schätzung gemacht hat, z. B. "Gemini Nano (lokal)". */
    val source: String,
    /** Kosten dieser Anfrage in US-Dollar (0 bei lokal). */
    val costUsd: Double = 0.0,
) {
    val totalKcal: Double get() = items.sumOf { it.kcal }
    val totalProtein: Double get() = items.sumOf { it.proteinG }
    val totalCarbs: Double get() = items.sumOf { it.carbsG }
    val totalFat: Double get() = items.sumOf { it.fatG }
    val totalSugar: Double get() = items.sumOf { it.sugarG }

    /** Kurzer Satz zum Vorlesen. */
    fun spokenSummary(): String =
        if (!isFood || items.isEmpty()) "Ich habe kein Essen erkannt."
        else if (totalKcal <= 0) "Ich habe $title verstanden, konnte die Kalorien aber nicht schätzen. Bitte trag sie selbst ein."
        else "$title, etwa ${totalKcal.roundToInt()} Kilokalorien. Soll ich das eintragen?"
}

class AiUnavailableException(message: String) : Exception(message)

object FoodPrompt {

    private const val JSON_FORMAT = """
Antworte NUR mit JSON in genau diesem Format, ohne weiteren Text:
{"is_food": true, "title": "kurzer deutscher Titel der Mahlzeit",
 "items": [{"name": "Lebensmittel", "bls": "Suchname", "marke": "", "grams": 0, "kcal": 0, "protein_g": 0, "carbs_g": 0, "fat_g": 0}]}
"bls" ist der Name wie in der deutschen Nährwerttabelle (Bundeslebensmittelschlüssel): Grundlebensmittel
zuerst, dann Zubereitung, z. B. "Kartoffel gekocht", "Hähnchen Brustfilet gebraten", "Apfel roh",
"Weizenbrötchen", "Gouda", "Pommes frites", "Lachs gebraten". "name" bleibt kurz und alltagsnah.
"marke" nur bei Markenprodukten, sonst "" (z. B. "Snickers", "Haribo", "Müller", "Ehrmann", "Coca-Cola").
Regeln: Schätze realistische deutsche Portionsgrößen, wenn keine Menge genannt ist.
"2 Brötchen" bedeutet zwei Stück. Zahlen ohne Einheit. "grams" ist immer das Gewicht in Gramm, nie die Stückzahl
(z. B. "3 Macarons" = grams 45, "2 Pralinen" = grams 24). Bei Nudeln, Reis und Kartoffeln ist grams
immer das gekochte Gewicht (125 g trockene Nudeln = etwa 300 g gekocht). kcal ist für die gesamte Menge des Eintrags.
Vergiss versteckte Kalorien nicht: Bratfett oder Öl beim Gebratenen, Butter oder Aufstrich,
Soßen und Dressings als eigene Einträge, wenn sie üblich sind. Getränke (z. B. Saft, Bier, Wein)
ebenfalls als eigenen Eintrag, wenn sie genannt oder zu sehen sind.
Fertige Gerichte, die man als Ganzes kennt, bleiben EIN Eintrag mit dem Gerichtnamen: "Pizza Margherita"
(ganze Pizza etwa 400 g), "Döner", "Lasagne", "Currywurst", "Käsespätzle", "Kartoffelsalat", "Big Mac".
Fast-Food-Ketten (McDonald's, Burger King, KFC, Subway): "marke" ist die Kette; Pommes klein 80 g,
mittel 115 g, groß 150 g (Fast-Food-Pommes etwa 320 kcal pro 100 g).
Getränke-Kurzwörter: "ein Weizen" = Weizenbier 500 ml, "ein Radler" = 500 ml, "ein Pils" = 330 ml.
Phantasie-Gerichtnamen ohne festes Rezept: "Hamburger Bowl", "Burrito Bowl", "Toast Hawaii", "Pizza Salami"
werden in ihre echten Zutaten zerlegt (z. B. Hamburger Bowl = Rinderhack, Reis oder Salat, Cheddar,
Gurke, Tomate, Burgersoße), nie in Einträge wie "Hamburger" und "Bowl".
Übliche Portionen (deutsch, satt machend): Hauptgericht 600–1000 kcal; Fleisch 150–200 g; Pommes 200 g;
Kartoffeln 250 g; Reis gekocht 200 g; Nudeln gekocht 300 g; Stück Kuchen 120–150 g; Salat als
Hauptgericht 350 g mit Dressing; Glas Saft 200 ml; Suppe 350 ml; halbe Tüte Chips 75 g; Tafel Schokolade 100 g.
kcal je 100 g wie in deutschen Nährwerttabellen, eher nicht zu niedrig schätzen
(z. B. Brötchen 270, Pommes 290, Chips 540, Orangensaft 45, paniertes Schnitzel 250, Kartoffelsalat 140).
"""

    private fun quoted(names: List<String>) = names.joinToString(", ") { "\"" + it.replace(Regex("[\"\\s]+"), " ").trim().take(40) + "\"" }

    /** [own]: selbst angelegte Lebensmittel, die zum Satz passen könnten. */
    fun forText(text: String, own: List<String> = emptyList()) = """
Du bist ein Ernährungsassistent. Zerlege die folgende Beschreibung einer Mahlzeit in einzelne
Lebensmittel und schätze Menge und Nährwerte. Die Beschreibung kommt oft aus der Spracherkennung
und kann Hörfehler enthalten: nimm dann das ähnlich klingende Lebensmittel (z. B. "Matt" = Mett,
"Brezen" = Brezel). Der Nutzer beschreibt immer etwas, das er gegessen oder getrunken hat:
"is_food" ist also true, und items enthält mindestens einen Eintrag.
Beschreibung: "$text"
${if (own.isNotEmpty()) "Der Nutzer hat eigene Lebensmittel angelegt: ${quoted(own)}. Nennt er eines davon, ist es EIN Eintrag, und \"name\" ist genau dieser Name. Sonst beachte die Liste nicht." else ""}
$JSON_FORMAT
""".trimIndent()

    /** Kürzeres Format für einen zweiten Versuch, wenn das kleine Modell kein JSON liefert. */
    fun forTextSimple(text: String) = """
Liste die Lebensmittel aus dieser Mahlzeit auf, eine Zeile pro Lebensmittel, genau so:
Name; Gramm; kcal; Eiweiß in g
Nur Zahlen ohne Einheit, keine anderen Wörter. Hörfehler sinnvoll korrigieren (z. B. "Matt" = Mett).
Mahlzeit: "$text"
""".trimIndent()

    fun forPhoto(hint: String?, own: List<String> = emptyList()) = """
Du bist ein Ernährungsassistent. Prüfe, ob auf dem Foto Essen oder ein Getränk zu sehen ist.
Wenn ja, erkenne die einzelnen Bestandteile und schätze Menge und Nährwerte der sichtbaren Portion.
Wenn nein, setze "is_food" auf false und "items" auf [].
${if (!hint.isNullOrBlank()) "Der Nutzer sagt dazu: \"$hint\". Das ist verlässlich: Er sagt, WAS es ist (Gericht, Sorte, Marke) und manchmal wie viel. Übernimm seine Namen und genannten Mengen; schätze nur, was er nicht sagt, aus dem Foto (Portionsgröße, Beilagen, Soßen). Dann ist \"is_food\" true." else ""}
${if (own.isNotEmpty()) "Der Nutzer hat eigene Lebensmittel angelegt: ${quoted(own)}. Nur wenn eines davon eindeutig zu sehen ist (zum Beispiel an der Packung) oder genannt wird, ist \"name\" genau dieser Name. Im Zweifel nimm den normalen Namen." else ""}
$JSON_FORMAT
""".trimIndent()

    /** JSON-Schema für Gemini (Cloud), damit die Antwort sicher passt. */
    fun responseSchema(): JSONObject {
        fun num() = JSONObject().put("type", "NUMBER")
        val item = JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties", JSONObject()
                    .put("name", JSONObject().put("type", "STRING"))
                    .put("bls", JSONObject().put("type", "STRING"))
                    .put("marke", JSONObject().put("type", "STRING"))
                    .put("grams", num())
                    .put("kcal", num())
                    .put("protein_g", num())
                    .put("carbs_g", num())
                    .put("fat_g", num())
            )
            .put("required", JSONArray(listOf("name", "grams", "kcal")))
        return JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties", JSONObject()
                    .put("is_food", JSONObject().put("type", "BOOLEAN"))
                    .put("title", JSONObject().put("type", "STRING"))
                    .put("items", JSONObject().put("type", "ARRAY").put("items", item))
            )
            .put("required", JSONArray(listOf("is_food", "title", "items")))
    }

    /** Liest die Modellantwort, auch wenn drumherum noch Text oder ```json steht. */
    fun parse(raw: String, source: String, costUsd: Double = 0.0): FoodAnalysis {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        val obj = (if (start >= 0 && end > start) runCatching { JSONObject(raw.substring(start, end + 1)) }.getOrNull() else null)
            ?: salvage(raw)
            ?: parseLines(raw)
            ?: throw IllegalStateException(
                "Die KI hat keine verwertbare Antwort geliefert" +
                    (raw.trim().take(80).takeIf { it.isNotEmpty() }?.let { ": „$it…“" } ?: " (leere Antwort)."),
            )
        val arr = obj.optJSONArray("items") ?: JSONArray()
        val items = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val name = o.optString("name").ifBlank { return@mapNotNull null }
            FoodItem(
                name = name,
                grams = num(o, "grams"),
                kcal = num(o, "kcal"),
                proteinG = num(o, "protein_g"),
                carbsG = num(o, "carbs_g"),
                fatG = num(o, "fat_g"),
                search = o.optString("bls").trim().ifBlank { null },
                brand = o.optString("marke").trim().ifBlank { null },
            )
        }
        return FoodAnalysis(
            isFood = obj.optBoolean("is_food", items.isNotEmpty()),
            title = obj.optString("title").ifBlank { items.joinToString(", ") { it.name } },
            items = items,
            source = source,
            costUsd = costUsd,
        )
    }

    /** Abgeschnittenes JSON retten: einzelne {"name": …}-Objekte einsammeln. */
    private fun salvage(raw: String): JSONObject? {
        val objs = Regex("""\{[^{}]*"name"[^{}]*\}""").findAll(raw).mapNotNull { runCatching { JSONObject(it.value) }.getOrNull() }.toList()
        if (objs.isEmpty()) return null
        val title = Regex(""""title"\s*:\s*"([^"]*)"""").find(raw)?.groupValues?.get(1).orEmpty()
        return JSONObject().put("is_food", true).put("title", title).put("items", JSONArray(objs))
    }

    /** Einfaches Zeilenformat "Name; Gramm; kcal; Eiweiß" (Notlösung für das kleine Modell). */
    private fun parseLines(raw: String): JSONObject? {
        val items = raw.lines().mapNotNull { line ->
            val p = line.trim().trimStart('-', '*', '•', ' ').split(';').map { it.trim() }
            if (p.size < 3 || p[0].isBlank()) return@mapNotNull null
            JSONObject().put("name", p[0]).put("grams", p[1]).put("kcal", p[2]).put("protein_g", p.getOrElse(3) { "0" })
        }
        if (items.isEmpty()) return null
        return JSONObject().put("is_food", true).put("items", JSONArray(items))
    }

    /**
     * Zahl auch aus Texten wie "150 g", "12,5" oder "ca. 300" lesen. Mengen wie "2 Stück" oder
     * "1 Scheibe" sind keine Gramm und zählen als 0 (dann bleibt die kcal-Schätzung des Modells).
     */
    private fun num(o: JSONObject, key: String): Double {
        val v = o.opt(key) ?: return 0.0
        if (v is Number) return v.toDouble().orZero()
        val m = Regex("""(-?\d+(?:[.,]\d+)?)\s*([a-zäöüß]*)""", RegexOption.IGNORE_CASE).find(v.toString()) ?: return 0.0
        val raw = m.groupValues[1]
        // "1.000" mit Tausenderpunkt ist 1000, nicht 1
        val x = (if (Regex("""^\d{1,3}\.\d{3}$""").matches(raw)) raw.replace(".", "").toDoubleOrNull() ?: 0.0
            else raw.replace(',', '.').toDoubleOrNull() ?: 0.0).orZero()
        return when (m.groupValues[2].lowercase()) {
            "", "g", "gr", "gramm", "ml", "kcal" -> x
            "l", "liter", "kg" -> x * 1000
            "cl" -> x * 10
            else -> 0.0
        }
    }

    private fun Double.orZero() = if (isNaN() || this < 0) 0.0 else this
}
