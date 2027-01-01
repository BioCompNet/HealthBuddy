package de.healthbuddy.app.food

import de.healthbuddy.app.ai.FoodItem
import de.healthbuddy.app.ai.NutritionTable
import org.json.JSONArray
import org.json.JSONObject

/**
 * Selbst angelegtes Lebensmittel mit den Nährwerten je 100 g (oder 100 ml) von der Packung.
 * Beim Eintragen gibt man danach nur noch die Menge an. 0 bei den Makros heißt „keine Angabe“.
 */
data class OwnFood(
    val id: Long,
    val name: String,
    val kcal: Double,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val sugarG: Double = 0.0,
    val fatG: Double = 0.0,
    /** Barcode der Packung (nur Ziffern), leer = unbekannt. */
    val code: String = "",
) {
    val key: String get() = OwnFoods.key(name)
    internal val per100 get() = NutritionTable.Per100(kcal, proteinG, carbsG, fatG, sugarG)
}

object OwnFoods {
    fun key(name: String): String = name.trim().lowercase().replace(Regex("\\s+"), " ")

    fun find(list: List<OwnFood>, name: String): OwnFood? = key(name).let { k -> list.firstOrNull { it.key == k } }

    /**
     * Treffer beim Tippen: der Name oder eines seiner Wörter beginnt mit [query]; ab vier Buchstaben zählt
     * auch die Wortmitte („Schnittgouda“). Was man oft isst ([used]), steht oben.
     */
    fun search(list: List<OwnFood>, query: String, limit: Int = 5, used: (OwnFood) -> Int = { 0 }): List<OwnFood> {
        val q = key(query)
        if (q.length < 2) return emptyList()
        val start = list.filter { f -> f.key.startsWith(q) || f.key.split(' ', ',', '-').any { it.startsWith(q) } }
        val middle = if (q.length < 4) emptyList() else (list - start.toSet()).filter { q in it.key }
        return (start.sortedByDescending(used) + middle.sortedByDescending(used)).take(limit)
    }

    /**
     * Bestätigtes Produkt aus der Produktdatenbank merken, je 100 g umgerechnet. Heißt schon etwas anderes
     * so (zweiter „Gouda jung“), bleiben beide: das neue bekommt die letzten Ziffern des Barcodes dazu.
     */
    fun fromScan(list: List<OwnFood>, item: FoodItem, code: String, id: Long): OwnFood? {
        if (item.name.isBlank() || item.grams <= 0 || item.kcal < 0 || cleanCode(code).isEmpty()) return null
        val x = 100 / item.grams
        val same = byCode(list, code)
        val taken = find(list, item.name)?.let { it.id != same?.id } == true
        val name = item.name.trim() + if (taken) " (${cleanCode(code).takeLast(4)})" else ""
        return OwnFood(same?.id ?: id, name, item.kcal * x, item.proteinG * x, item.carbsG * x, item.sugarG * x, item.fatG * x, code)
    }

    /** Beim Tippen gewählte Supermarkt-Produkte, die jetzt wirklich eingetragen werden ([keys]) und noch nicht gemerkt sind. */
    fun fromPicked(list: List<OwnFood>, picked: Collection<Product>, keys: Set<String>, id: Long): List<OwnFood> =
        picked.distinctBy { it.code to it.title }.filter { key(it.title) in keys && find(list, it.title) == null && byCode(list, it.code) == null }
            .mapIndexed { i, p -> p.toOwn(id + i) }

    /** Gescanntes Produkt; führende Nullen zählen nicht (UPC „0123…“ und EAN „00123…“ meinen dasselbe). */
    fun byCode(list: List<OwnFood>, code: String): OwnFood? =
        cleanCode(code).takeIf { it.isNotEmpty() }?.let { c -> list.firstOrNull { cleanCode(it.code) == c } }

    private fun cleanCode(code: String) = code.filter { it.isDigit() }.trimStart('0')

    /**
     * Speichern: gleiche id oder gleicher Name ersetzt den alten Eintrag, sortiert nach Name.
     * Ein gemerkter Barcode bleibt beim Ändern erhalten und gehört immer nur zu einem Lebensmittel.
     */
    fun put(list: List<OwnFood>, f: OwnFood): List<OwnFood> {
        val old = list.filter { it.id == f.id || it.key == f.key }
        val code = f.code.ifBlank { old.firstOrNull { it.id == f.id && it.code.isNotBlank() }?.code ?: old.firstOrNull { it.code.isNotBlank() }?.code ?: "" }
        val rest = (list - old.toSet()).map { if (code.isNotBlank() && cleanCode(it.code) == cleanCode(code)) it.copy(code = "") else it }
        return (rest + f.copy(name = f.name.trim(), code = code)).sortedBy { it.key }
    }

    fun toJson(list: List<OwnFood>): String = JSONArray(
        list.map {
            JSONObject().put("id", it.id).put("name", it.name).put("kcal", it.kcal)
                .put("p", it.proteinG).put("c", it.carbsG).put("s", it.sugarG).put("f", it.fatG)
                .apply { if (it.code.isNotBlank()) put("b", it.code) }
        },
    ).toString()

    fun fromJson(json: String): List<OwnFood> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            OwnFood(
                o.optLong("id"), o.optString("name"), o.optDouble("kcal", 0.0),
                o.optDouble("p", 0.0), o.optDouble("c", 0.0), o.optDouble("s", 0.0), o.optDouble("f", 0.0), o.optString("b"),
            ).takeIf { it.name.isNotBlank() }
        }
    }.getOrDefault(emptyList())

    // ---- Erkennen in Sprache, Text und Foto ----

    /** Kennzeichen in [FoodItem.ref]: Werte stammen aus einem eigenen Lebensmittel. */
    const val REF = "Eigenes: "

    fun isOwn(ref: String?): Boolean = ref?.startsWith(REF) == true

    private val FILLERS = setOf("mit", "vom", "von", "der", "die", "das", "und", "aus", "dem", "mein", "meine", "meinen", "meinem")

    private fun words(t: String): List<String> = t.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotBlank() }

    /** Einzahl und Mehrzahl gleich behandeln („Käsestange“, „Käsestangen“). */
    private fun stem(w: String): String =
        if (w.length <= 4) w else listOf("en", "er", "e", "n", "s").firstOrNull { w.endsWith(it) }?.let { w.removeSuffix(it) } ?: w

    private fun stems(t: String): Set<String> = words(t).filter { it !in FILLERS }.map(::stem).toSet()

    /** Stelle des vollständigen Namens im gesagten Satz, sonst null. */
    private fun phrase(name: String, said: List<String>): IntRange? {
        val n = words(name).map(::stem)
        if (n.isEmpty()) return null
        return (0..said.size - n.size).firstOrNull { i -> said.subList(i, i + n.size) == n }?.let { it until it + n.size }
    }

    /** Namen, die für diesen Satz in Frage kommen (gemeinsames Wort); nur die gehen als Hinweis an die KI. */
    fun relevantNames(list: List<OwnFood>, text: String, limit: Int = 10): List<String> {
        val said = stems(text).filter { it.length >= 3 }.toSet()
        return list.filter { f -> stems(f.name).any { it in said } }.map { it.name }.take(limit)
    }

    /**
     * Erkannte Lebensmittel den eigenen zuordnen: Der KI-Name (gern mit Marke) meint dasselbe, oder der
     * volle eigene Name steht im Satz und die KI hat ihn nur verkürzt („Skyr“ statt „Skyr Vanille“).
     * „Skyr“ allein bleibt der normale Skyr. Setzt Name und [REF]; die Werte rechnet [values] aus.
     */
    fun recognize(items: List<FoodItem>, text: String?, list: List<OwnFood>): List<FoodItem> {
        if (list.isEmpty()) return items
        val out = items.toMutableList<FoodItem?>()
        fun take(i: Int, f: OwnFood) { out[i] = items[i].copy(name = f.name, ref = REF + f.name, search = null, brand = null) }
        items.forEachIndexed { i, it ->
            val names = listOfNotNull(stems(it.name), it.brand?.let { b -> stems(b + " " + it.name) })
            list.firstOrNull { f -> f.key == key(it.name) || (stems(f.name).isNotEmpty() && stems(f.name) in names) }?.let { f -> take(i, f) }
        }
        val said = words(text.orEmpty()).map(::stem)
        val used = BooleanArray(said.size)
        // längere Namen zuerst: „Skyr Vanille Light“ vor „Skyr Vanille“
        for (f in list.sortedByDescending { words(it.name).size }) {
            val at = phrase(f.name, said) ?: continue
            if (at.any { used[it] }) continue
            at.forEach { used[it] = true }
            val own = stems(f.name)
            val rest = said.filterIndexed { i, _ -> i !in at }.toSet()
            // Teile des Namens, die sonst nirgends im Satz vorkommen
            val parts = items.indices.filter { i ->
                out[i]?.ref == null && stems(items[i].name).let { s -> s.isNotEmpty() && own.containsAll(s) && s.none { it in rest } }
            }
            val known = out.any { it?.ref == REF + f.name }
            if (!known) parts.firstOrNull()?.let { take(it, f) }
            // „Skyr“ und „Vanille“ getrennt erkannt: der zweite Teil gehört schon dazu
            parts.drop(if (known) 0 else 1).forEach { out[it] = null }
        }
        return out.filterNotNull()
    }

    /** Im Satz genannte eigene Lebensmittel, falls die KI gar nichts erkannt hat. */
    fun fromText(text: String, list: List<OwnFood>): List<FoodItem> {
        val said = words(text).map(::stem)
        val used = BooleanArray(said.size)
        return list.sortedByDescending { words(it.name).size }.mapNotNull { f ->
            val at = phrase(f.name, said)?.takeIf { r -> r.none { used[it] } } ?: return@mapNotNull null
            at.forEach { used[it] = true }
            at.first to FoodItem(f.name, 0.0, 0.0, ref = REF + f.name)
        }.sortedBy { it.first }.map { it.second }
    }

    /** Nährwerte aus den eigenen Werten je 100 g; ohne erkannte Menge gilt die übliche Portion. */
    fun values(item: FoodItem, list: List<OwnFood>): FoodItem {
        val f = find(list, item.name) ?: return item
        val g = item.grams.takeIf { it > 0 } ?: Protein.usualGrams(f.name)
        val x = g / 100
        return item.copy(
            name = f.name, grams = g, kcal = f.kcal * x, proteinG = f.proteinG * x, carbsG = f.carbsG * x,
            fatG = f.fatG * x, sugarG = f.sugarG * x, ref = REF + f.name,
        )
    }
}
