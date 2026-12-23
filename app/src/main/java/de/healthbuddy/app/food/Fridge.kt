package de.healthbuddy.app.food

import de.healthbuddy.app.ai.FoodItem
import de.healthbuddy.app.coach.Coach
import kotlin.math.roundToInt

/** Ein Lebensmittel auf dem Kühlschrankfoto. [food] sind Menge und Nährwerte einer Portion. */
data class FridgeItem(
    val food: FoodItem,
    /** Wie oft es zu sehen ist (Becher, Dosen …). */
    val count: Int,
    /** false: Die KI rät nur. So etwas wird erst nach Rückfrage vorgeschlagen. */
    val sure: Boolean,
    val use: Use,
    val emoji: String = "🍽️",
    /** Zum Einsetzen in den Satz: „einen Pudding“ und „Puddings“. */
    val one: String = "",
    val many: String = "",
) {
    /** SOLO isst man so, COOK muss man zubereiten, PART ist nur Zutat (Butter, Ketchup) und wird nie vorgeschlagen. */
    enum class Use { SOLO, COOK, PART }

    val name: String get() = food.name
}

/** [n] Portionen von [item]. */
data class FridgePick(val item: FridgeItem, val n: Int) {
    val kcal get() = item.food.kcal * n
    val proteinG get() = item.food.proteinG * n

    /** „Iss doch die 2 Puddings.“ */
    val sentence: String
        get() {
            val verb = if (Units.isLiquid(item.name)) "Trink" else "Iss"
            return when {
                n > 1 && item.many.isNotBlank() -> "$verb doch ${if (n == item.count) "die " else ""}$n ${item.many}."
                n > 1 -> "$verb doch $n × ${item.name}."
                item.one.isNotBlank() -> "$verb doch ${item.one}."
                else -> "Wie wäre es mit ${item.name}?"
            }
        }

    fun template(): FoodTemplate = item.food.let { f ->
        val unit = if (Units.isLiquid(f.name)) "ml" else "g"
        FoodTemplate(
            "${f.name}, ${(f.grams * n).roundToInt()} $unit", f.kcal * n, f.proteinG * n, f.carbsG * n, f.fatG * n, sugarG = f.sugarG * n,
        )
    }
}

/** Ergebnis: entweder ein Vorschlag ([best]) oder ein ehrlicher Grund, warum nichts passt ([why]). */
data class FridgeVerdict(
    val best: FridgePick?,
    val also: List<FridgePick>,
    /** Unsicher erkannt, würde aber passen: nachfragen. */
    val ask: FridgeItem?,
    val why: Why?,
) {
    enum class Why { BUDGET, PROTEIN_DONE, TOO_MUCH, NO_PROTEIN }
}

/** Kühlschrank- oder Vorratsfoto. Die KI zählt nur auf, was da ist; ob etwas passt, rechnet [judge]. */
object Fridge {
    /** Ab so viel fehlendem Eiweiß wird nach Eiweiß gesucht. */
    const val PROTEIN_GAP = 10.0
    private const val MIN_ROOM = 50.0
    /** Ist das Eiweiß geschafft, gibt es beim Abnehmen nur bei viel freiem Budget noch einen Vorschlag. */
    private const val ROOM_WITHOUT_GAP = 300.0
    private const val MAX_PORTIONS = 3

    fun prompt(): Pair<String, String> {
        val system = "Du erkennst Lebensmittel auf Fotos von Kühlschrank und Vorrat. Du nennst nur, was wirklich zu sehen ist. Antworte nur mit JSON."
        val user = buildString {
            appendLine("Zähle die Lebensmittel und Getränke auf diesem Foto auf (höchstens 20, jedes nur einmal). Erfinde nichts und schlage nichts vor.")
            appendLine("name: kurzer deutscher Name. \"Protein\" oder \"High Protein\" nur, wenn es auf der Packung zu lesen ist.")
            appendLine("marke: nur, wenn sie zu lesen ist, sonst \"\".")
            appendLine("sicher: true nur, wenn du es klar erkennst oder lesen kannst. Bei verdeckten oder undurchsichtigen Packungen false.")
            appendLine("anzahl: wie viele Stück, Becher oder Dosen zu sehen sind.")
            appendLine("gramm: was man davon auf einmal isst; bei Bechern, Dosen und Stücken der Inhalt von einem, bei großen Packungen eine übliche Portion.")
            appendLine("kcal, protein, carbs, fat: Werte für genau diese Menge (gramm).")
            appendLine("art: \"direkt\" (isst man so), \"kochen\" (muss zubereitet werden), \"zutat\" (isst man nicht allein: Butter, Soßen, Senf, Marmelade, Öl, Gewürze).")
            appendLine("eins und viele: passend zum Satz \"Iss doch …\", z. B. \"einen Pudding\" und \"Puddings\", \"eine Dose Thunfisch\" und \"Dosen Thunfisch\".")
            append("""Format: {"items":[{"name":"…","marke":"","sicher":true,"anzahl":1,"gramm":0,"kcal":0,"protein":0,"carbs":0,"fat":0,"art":"direkt","eins":"…","viele":"…","emoji":"🍮"}]}. Ist kein Lebensmittel zu sehen: {"items":[]}""")
        }
        return system to user
    }

    /** Fehlt eine Angabe, gilt die vorsichtige Lesart: unsicher bzw. nur Zutat. */
    fun parse(text: String): List<FridgeItem> {
        val arr = Coach.jsonObject(text)?.optJSONArray("items") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            fun num(key: String) = o.optDouble(key, 0.0).takeIf { it.isFinite() && it > 0 } ?: 0.0
            fun str(key: String) = if (o.isNull(key)) "" else o.optString(key).trim()
            val name = str("name")
            if (name.isBlank()) return@mapNotNull null
            val kcal = num("kcal")
            FridgeItem(
                // mehr Eiweiß als Kalorien geht nicht (1 g = 4 kcal)
                FoodItem(name, num("gramm"), kcal, num("protein").coerceAtMost(kcal / 4), num("carbs"), num("fat"), brand = str("marke").ifBlank { null }),
                count = o.optInt("anzahl", 1).coerceIn(1, 20),
                sure = o.optBoolean("sicher", false),
                use = when (str("art").lowercase()) {
                    "direkt" -> FridgeItem.Use.SOLO
                    "kochen" -> FridgeItem.Use.COOK
                    else -> FridgeItem.Use.PART
                },
                emoji = str("emoji").takeIf { it.isNotBlank() && it.length <= 4 } ?: "🍽️",
                one = str("eins").takeIf { Regex("(ein|eine|einen|etwas)\\s.+", RegexOption.IGNORE_CASE).matches(it) }.orEmpty().trimEnd('.'),
                many = str("viele").trimEnd('.'),
            )
        }.distinctBy { it.name.lowercase() }.take(20)
    }

    /** „Protein-Pudding“ darf nicht die Werte vom normalen Pudding aus der Nährwerttabelle bekommen. */
    fun isProteinProduct(name: String): Boolean = name.lowercase().let { "protein" in it || "eiweiß" in it }

    fun judge(items: List<FridgeItem>, kcalLeft: Double, proteinLeft: Double, gain: Boolean): FridgeVerdict {
        val needsProtein = proteinLeft >= PROTEIN_GAP
        val room = if (gain) kcalLeft.coerceAtLeast(0.0) * 1.4 + 150 else kcalLeft

        fun helps(p: FridgePick): Boolean {
            val level = Protein.level(p.kcal, p.proteinG) ?: return false
            return level == ProteinLevel.HIGH || (level == ProteinLevel.SOME && (gain || !needsProtein))
        }
        fun score(p: FridgePick): Double {
            val protein = if (needsProtein) minOf(p.proteinG, proteinLeft) else p.proteinG
            return protein + p.kcal * (if (gain) 0.01 else -0.02) - (if (p.item.use == FridgeItem.Use.COOK) 3 else 0)
        }
        fun best(item: FridgeItem): FridgePick? {
            if (item.use == FridgeItem.Use.PART || item.food.kcal <= 0 || item.food.grams <= 0) return null
            if (!gain && (room < MIN_ROOM || (!needsProtein && room < ROOM_WITHOUT_GAP))) return null
            return (1..minOf(item.count, MAX_PORTIONS)).map { FridgePick(item, it) }
                .filter { it.kcal <= room && helps(it) }.maxByOrNull(::score)
        }

        val picks = items.filter { it.sure }.mapNotNull(::best).sortedByDescending(::score)
        val ask = items.filter { !it.sure }.mapNotNull(::best).maxByOrNull(::score)?.item
        val why = when {
            picks.isNotEmpty() -> null
            !gain && room < MIN_ROOM -> FridgeVerdict.Why.BUDGET
            !gain && !needsProtein && room < ROOM_WITHOUT_GAP -> FridgeVerdict.Why.PROTEIN_DONE
            items.any { it.sure && it.use != FridgeItem.Use.PART && it.food.kcal > room && helps(FridgePick(it, 1)) } -> FridgeVerdict.Why.TOO_MUCH
            else -> FridgeVerdict.Why.NO_PROTEIN
        }
        return FridgeVerdict(picks.firstOrNull(), picks.drop(1).take(2), ask, why)
    }
}
