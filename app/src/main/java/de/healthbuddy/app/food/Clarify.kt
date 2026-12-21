package de.healthbuddy.app.food

/**
 * Rückfrage statt Raten: Bei Sammelbegriffen („Brötchen“, „Käse“, „Saft“) zeigt der Dialog
 * zwei bis vier Knöpfe, statt still eine Sorte anzunehmen. Jede Antwort ist ein Name,
 * den die Nährwerttabelle sicher kennt.
 */
internal object Clarify {

    private val TABLE: Map<String, List<String>> = listOf(
        "brötchen|semmel|semmeln|schrippe|schrippen" to listOf("Weizenbrötchen", "Vollkornbrötchen", "Laugenbrötchen", "Mehrkornbrötchen"),
        "brot|scheibe brot|scheiben brot|brotscheibe" to listOf("Mischbrot", "Vollkornbrot", "Weißbrot", "Toast"),
        "käse|scheibe käse|scheiben käse|käsescheibe" to listOf("Gouda", "Emmentaler", "Camembert", "Frischkäse"),
        "saft|glas saft|fruchtsaft" to listOf("Orangensaft", "Apfelsaft", "Traubensaft"),
        "bier|flasche bier|glas bier" to listOf("Pils", "Weizenbier", "Alkoholfreies Bier"),
        "schokolade|schoki" to listOf("Vollmilchschokolade", "Zartbitterschokolade", "Weiße Schokolade"),
        "reis" to listOf("Reis", "Vollkornreis"),
        "nudeln|pasta" to listOf("Nudeln", "Vollkornnudeln"),
        "wurst|aufschnitt|wurstaufschnitt" to listOf("Salami", "Fleischwurst", "Kochschinken", "Leberwurst"),
        "kaffee" to listOf("Kaffee schwarz", "Kaffee mit Milch", "Cappuccino", "Latte macchiato"),
        "müsli" to listOf("Müsli", "Knuspermüsli", "Haferflocken", "Cornflakes"),
        "kuchen|stück kuchen" to listOf("Marmorkuchen", "Käsekuchen", "Obstkuchen", "Streuselkuchen"),
        "wein|glas wein" to listOf("Weißwein", "Rotwein", "Sekt"),
    ).flatMap { (keys, opts) -> keys.split('|').map { it to opts } }.toMap()

    /** Antwort-Knöpfe für einen zu allgemeinen Namen, sonst leer. */
    fun options(name: String): List<String> {
        val n = name.lowercase().trim()
            .replace(Regex("^(\\d+([.,]\\d+)?|ein|eine|einen|zwei|drei|vier|fünf)\\s+"), "")
            .replace(Regex("\\s+"), " ")
        return TABLE[n].orEmpty()
    }

    /** Alle Antworten (für den Test, dass die Tabelle jede kennt). */
    internal fun allOptions(): Set<String> = TABLE.values.flatten().toSet()
}
