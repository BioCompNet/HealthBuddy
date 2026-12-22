package de.healthbuddy.app.coach

import de.healthbuddy.app.food.FoodTemplate
import org.json.JSONObject
import java.util.Locale

/** Ein Gericht von der Speisekarte mit Schätzung und Ampel ohne Rot. */
data class MenuDish(
    val name: String,
    val kcal: Double,
    val proteinG: Double,
    /** 2 = passt gut, 1 = geht, 0 = lieber selten. */
    val fit: Int,
    val tip: String,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
) {
    fun template() = FoodTemplate(name, kcal, proteinG, carbsG, fatG)
}

data class MenuResult(val dishes: List<MenuDish>, val kcalLeft: Int, val proteinLeft: Int, val source: String, val costUsd: Double)

object Menu {
    fun prompt(kcalLeft: Int, proteinLeft: Int, gain: Boolean, teen: Boolean): Pair<String, String> {
        val system = "Du liest Speisekarten von Fotos und schätzt Nährwerte wie eine Ernährungsberaterin. Antworte nur mit JSON."
        val user = buildString {
            appendLine("Lies alle Gerichte auf diesem Foto einer Speisekarte (höchstens 15, Getränke weglassen).")
            appendLine("Schätze für eine übliche Restaurant-Portion kcal, Eiweiß, Kohlenhydrate und Fett in g.")
            if (gain) appendLine("Die Person möchte zunehmen; noch offen: $kcalLeft kcal, $proteinLeft g Eiweiß. Gut passt, was viel Energie und Eiweiß hat.")
            else appendLine("Die Person möchte abnehmen; heute noch frei: $kcalLeft kcal, noch $proteinLeft g Eiweiß bis zum Ziel. Gut passt, was ins Budget passt und satt macht (Eiweiß, Gemüse).")
            if (teen) appendLine("Die Person ist jugendlich: freundlich, kein Diät-Ton.")
            appendLine("fit: 2 = passt gut, 1 = geht, 0 = lieber selten. tip: ein kurzer Bestell-Tipp auf Deutsch (max. 12 Wörter), z. B. \"Soße extra, Salat statt Pommes\".")
            append("""Format: {"dishes":[{"name":"…","kcal":0,"protein":0,"carbs":0,"fat":0,"fit":2,"tip":"…"}]}. Ist kein Menü zu sehen: {"dishes":[]}""")
        }
        return system to user
    }

    fun parse(text: String): List<MenuDish> {
        val o: JSONObject = Coach.jsonObject(text) ?: return emptyList()
        val arr = o.optJSONArray("dishes") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val d = arr.optJSONObject(i) ?: return@mapNotNull null
            val name = d.optString("name").trim()
            val kcal = d.optDouble("kcal", 0.0)
            if (name.isBlank() || kcal.isNaN() || kcal <= 0) return@mapNotNull null
            MenuDish(
                name, kcal, d.optDouble("protein", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                d.optInt("fit", 1).coerceIn(0, 2), d.optString("tip").trim(),
                d.optDouble("carbs", 0.0).takeIf { !it.isNaN() } ?: 0.0, d.optDouble("fat", 0.0).takeIf { !it.isNaN() } ?: 0.0,
            )
        }
    }

    /** Beste zuerst: Ampel, dann Eiweiß pro kcal. */
    fun sorted(dishes: List<MenuDish>): List<MenuDish> =
        dishes.sortedWith(compareByDescending<MenuDish> { it.fit }.thenByDescending { it.proteinG / it.kcal.coerceAtLeast(1.0) })

    fun kcalText(v: Double) = String.format(Locale.GERMANY, "%,.0f kcal", v)
}

/** KI-Ideen für „Was esse ich noch?“. */
object IdeaPrompt {
    fun prompt(kcalLeft: Int, proteinLeft: Int, liked: List<String>, gain: Boolean, hour: Int): Pair<String, String> {
        val system = "Du bist Ernährungsberaterin und schlägst einfache, alltagstaugliche deutsche Gerichte vor. Antworte nur mit JSON."
        val user = buildString {
            appendLine("Es ist $hour Uhr. Heute noch ${if (gain) "offen" else "frei"}: $kcalLeft kcal, Eiweiß fehlt noch: $proteinLeft g.")
            if (liked.isNotEmpty()) appendLine("Diese Dinge isst die Person gern: ${liked.take(15).joinToString(", ")}.")
            appendLine("Schlag 3 konkrete Mahlzeiten mit Mengen vor, die zusammen nicht mehr als die freien kcal haben${if (gain) " (beim Zunehmen darf es etwas mehr sein)" else ""} und viel Eiweiß bringen. Schnell zuzubereiten.")
            append("""Format: {"ideas":[{"name":"… mit Mengen","kcal":0,"protein":0,"carbs":0,"fat":0,"emoji":"🍳","why":"max 8 Wörter"}]}""")
        }
        return system to user
    }

    fun parse(text: String): List<de.healthbuddy.app.food.Suggestion> {
        val arr = Coach.jsonObject(text)?.optJSONArray("ideas") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val d = arr.optJSONObject(i) ?: return@mapNotNull null
            val name = d.optString("name").trim()
            val kcal = d.optDouble("kcal", 0.0)
            if (name.isBlank() || kcal.isNaN() || kcal <= 0) return@mapNotNull null
            de.healthbuddy.app.food.Suggestion(
                d.optString("emoji").takeIf { it.isNotBlank() && it.length <= 4 } ?: "✨",
                FoodTemplate(name, kcal, d.optDouble("protein", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                    d.optDouble("carbs", 0.0).takeIf { !it.isNaN() } ?: 0.0, d.optDouble("fat", 0.0).takeIf { !it.isNaN() } ?: 0.0),
                "ki", d.optString("why").trim(),
            )
        }
    }
}
