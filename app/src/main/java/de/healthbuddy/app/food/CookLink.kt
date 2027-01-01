package de.healthbuddy.app.food

import de.healthbuddy.app.FoodEntry
import org.json.JSONObject
import java.net.URLDecoder
import java.time.Instant
import java.time.LocalDate

/** Nährwerte, die in einem [Extras] als unbekannt gelten können. */
enum class Macro(val code: Char, val label: String) { PROTEIN('p', "Eiweiß"), CARBS('c', "Kohlenhydrate"), FAT('f', "Fett"), SUGAR('s', "Zucker") }

/**
 * Was ein Eintrag aus dem Kochbuch zusätzlich weiß, in Gramm; null = unbekannt. [unknown] nennt die Hauptwerte,
 * die im Code fehlten: Sie stehen im Eintrag als 0, sind aber nicht 0. Ohne [Extras] gilt wie bisher „0 = keine Angabe“.
 */
data class Extras(val satFatG: Double? = null, val fiberG: Double? = null, val saltG: Double? = null, val unknown: Set<Macro> = emptySet()) {
    fun scaled(f: Double) = copy(satFatG = satFatG?.times(f), fiberG = fiberG?.times(f), saltG = saltG?.times(f))

    /** Nach dem Bearbeiten: Was jetzt einen Wert hat, ist nicht mehr unbekannt. */
    fun known(protein: Double, carbs: Double, fat: Double, sugar: Double): Extras {
        val now = mapOf(Macro.PROTEIN to protein, Macro.CARBS to carbs, Macro.FAT to fat, Macro.SUGAR to sugar)
        return copy(unknown = unknown.filter { now.getValue(it) <= 0 }.toSet())
    }

    fun toJson(): JSONObject = JSONObject().put("u", unknown.sorted().map { it.code }.joinToString("")).apply {
        satFatG?.let { put("a", it) }; fiberG?.let { put("b", it) }; saltG?.let { put("z", it) }
    }

    companion object {
        /** null auch bei unbrauchbaren Zahlen, damit eine kaputte Datei nichts verfälscht. */
        fun fromJson(o: JSONObject?): Extras? {
            if (o == null) return null
            fun g(k: String): Double? = if (o.has(k)) o.optDouble(k).takeIf { it in 0.0..CookMeal.MAX_G } else null
            val u = o.optString("u")
            return Extras(g("a"), g("b"), g("z"), Macro.entries.filter { it.code in u }.toSet())
        }
    }
}

/** Ein Gericht aus dem Kochbuch, Werte für eine Portion (oder nach [times] für die gewählte Menge). null = unbekannt, nie 0. */
data class CookMeal(
    val name: String?, val grams: Double? = null, val kcal: Double? = null, val proteinG: Double? = null, val carbsG: Double? = null, val sugarG: Double? = null,
    val fatG: Double? = null, val satFatG: Double? = null, val fiberG: Double? = null, val saltG: Double? = null,
) {
    /** In Gramm wählen geht nur, wenn das Gewicht der Portion bekannt ist. */
    val weighable: Boolean get() = grams != null && grams > 0

    fun times(f: Double) = copy(
        grams = grams?.times(f), kcal = kcal?.times(f), proteinG = proteinG?.times(f), carbsG = carbsG?.times(f), sugarG = sugarG?.times(f),
        fatG = fatG?.times(f), satFatG = satFatG?.times(f), fiberG = fiberG?.times(f), saltG = saltG?.times(f),
    )

    /** Mehr nimmt Health Connect für einen Eintrag nicht an. */
    val fits: Boolean get() = (kcal ?: 0.0) <= MAX_KCAL && listOf(proteinG, carbsG, sugarG, fatG, satFatG, fiberG).all { (it ?: 0.0) <= MAX_G } && (saltG ?: 0.0) <= MAX_SALT

    /** Der fertige Eintrag für [amount]; null, solange Name oder Kalorien fehlen oder die Menge nicht geht. */
    fun entry(amount: CookAmount, mealType: Int, time: Instant): FoodEntry? {
        val n = name?.takeIf { it.isNotBlank() } ?: return null
        val x = times(amount.factor(this) ?: return null).takeIf { it.fits } ?: return null
        val unknown = listOfNotNull(
            Macro.PROTEIN.takeIf { proteinG == null }, Macro.CARBS.takeIf { carbsG == null }, Macro.FAT.takeIf { fatG == null }, Macro.SUGAR.takeIf { sugarG == null },
        ).toSet()
        return FoodEntry(
            "", amount.label(n), x.kcal ?: return null, time, mealType, true, x.proteinG ?: 0.0, x.carbsG ?: 0.0, x.fatG ?: 0.0, x.sugarG ?: 0.0,
            extra = Extras(x.satFatG, x.fiberG, x.saltG, unknown),
        )
    }

    companion object {
        const val MAX_KCAL = 100_000.0
        const val MAX_G = 100_000.0
        /** 100 g Natrium. */
        const val MAX_SALT = 250.0
    }
}

/** Gewählte Menge: Portionen in halben Schritten oder Gramm. */
data class CookAmount(val count: Double = 1.0, val inGrams: Boolean = false) {
    /** Wie viele Portionen das sind; null, wenn es sich nicht ausrechnen lässt. */
    fun factor(m: CookMeal): Double? = when {
        !count.isFinite() || count <= 0 -> null
        !inGrams -> count
        m.weighable -> count / m.grams!!
        else -> null
    }

    /** So heißt der Eintrag; die App liest die Menge daraus später wieder ab. */
    internal fun label(name: String): String = when {
        inGrams -> "$name, ${Math.round(count)} g"
        count == 0.5 -> "$name, ½ Portion"
        else -> AmountEdit.label(name, count, AmountEdit.PORTION)
    }

    /** Zwischen Portionen und Gramm wechseln, ohne dass sich die Menge spürbar ändert. */
    fun switched(m: CookMeal): CookAmount {
        val f = factor(m) ?: return CookAmount()
        return if (inGrams) CookAmount((Math.round(f * 2) / 2.0).coerceIn(0.5, MAX_PORTIONS))
        else if (m.weighable) CookAmount(Math.round(f * m.grams!!).toDouble().coerceAtLeast(1.0), true) else this
    }

    companion object { const val MAX_PORTIONS = 10.0 }
}

/** Die offene Bestätigung: das Gericht je Portion, die gewählte Menge und was im Code fehlte und hier ergänzt wird. */
data class CookDraft(
    val code: CookMeal, val mealType: Int, val day: LocalDate, val amount: CookAmount = CookAmount(),
    val typedName: String = "", val typedKcal: String = "",
) {
    /** Mit dem Ergänzten; nur Name und Kalorien lassen sich nachtragen. */
    fun meal(kcal: Double?): CookMeal = code.copy(name = code.name ?: CookLink.shorten(typedName.trim()).ifEmpty { null }, kcal = code.kcal ?: kcal)
}

/**
 * Liest „healthbuddy://essen?v=1&name=…“ aus dem Familien-Kochbuch. Der Link kommt von außen (QR-Code, Webseite,
 * andere App): Jeder unklare Wert führt zu einer Meldung, gespeichert wird hier nichts.
 */
object CookLink {
    const val PREFIX = "healthbuddy://essen?"
    const val MAX_NAME = 200
    private const val MAX_VALUE = 10_000.0
    private const val MAX_LENGTH = 8_000

    sealed interface Result {
        data class Ok(val meal: CookMeal) : Result
        data class Bad(val title: String, val message: String) : Result
    }

    /** Gehört der gescannte Text dem Kochbuch und nicht der Produktsuche? */
    fun isLink(text: String): Boolean = text.trim().startsWith(PREFIX, ignoreCase = true)

    private val FIELDS = linkedMapOf(
        "g" to "Gewicht", "kcal" to "Kalorien", "eiweiss" to "Eiweiß", "kh" to "Kohlenhydrate", "zucker" to "Zucker",
        "fett" to "Fett", "gesfett" to "gesättigte Fettsäuren", "ballast" to "Ballaststoffe", "salz" to "Salz",
    )
    // nur einfache Dezimalzahlen: kein Minus, kein „NaN“, „Infinity“, „1e9“ oder „1d“
    private val NUMBER = Regex("[0-9]+(\\.[0-9]+)?")

    private fun broken(why: String) = Result.Bad("Der Kochbuch-Code ist fehlerhaft", "$why Es wurde nichts eingetragen.")

    fun parse(text: String): Result {
        val link = text.trim()
        if (!isLink(link)) return broken("Das ist kein Rezept-Code aus dem Kochbuch.")
        if (link.length > MAX_LENGTH) return broken("Er ist viel zu lang.")
        val raw = HashMap<String, String>()
        for (part in link.substring(PREFIX.length).substringBefore('#').split('&')) {
            if (part.isEmpty()) continue
            // aus HTML-Quelltext kopiert steht „&amp;“ statt „&“ im Link
            val key = part.substringBefore('=').removePrefix("amp;")
            if (raw.put(key, part.substringAfter('=', "")) != null) return broken("Eine Angabe steht doppelt darin.")
        }
        val version = raw["v"].orEmpty()
        if (version != "1") return when {
            version.isEmpty() -> broken("Die Versionsnummer fehlt.")
            version.length <= 6 && version.all { it in '0'..'9' } && version.toInt() > 1 -> Result.Bad(
                "Dieser Kochbuch-Code ist zu neu",
                "Der Code hat Version ${version.toInt()}, diese App kennt nur Version 1. Aktualisiere HealthBuddy und scanne ihn dann noch einmal. Es wurde nichts eingetragen.",
            )
            else -> broken("Diese Version kennt die App nicht.")
        }
        val name = try { raw["name"]?.let(::cleanName) } catch (e: IllegalArgumentException) { return broken("Der Name ist nicht lesbar.") }
        val v = HashMap<String, Double>()
        for ((key, label) in FIELDS) {
            val t = raw[key]?.takeIf { it.isNotEmpty() } ?: continue // fehlt: bleibt unbekannt
            val n = t.takeIf { NUMBER.matches(it) }?.toDoubleOrNull()?.takeIf { it.isFinite() } ?: return broken("Bei „$label“ steht keine gültige Zahl.")
            if (n > MAX_VALUE) return broken("Der Wert bei „$label“ ist zu groß, erlaubt sind höchstens 10.000.")
            v[key] = n
        }
        return Result.Ok(CookMeal(name, v["g"], v["kcal"], v["eiweiss"], v["kh"], v["zucker"], v["fett"], v["gesfett"], v["ballast"], v["salz"]))
    }

    /** Steuerzeichen und Schreibrichtungs-Tricks raus, höchstens [MAX_NAME] Zeichen, ohne ein Emoji zu zerschneiden. */
    private fun cleanName(encoded: String): String? = shorten(
        URLDecoder.decode(encoded, "UTF-8").replace(Regex("[\\u202A-\\u202E\\u2066-\\u2069\\uFFFD]"), "").replace(Regex("[\\p{Cc}\\s]+"), " ").trim(),
    ).ifEmpty { null }

    fun shorten(name: String): String =
        if (name.length <= MAX_NAME) name else name.take(if (name[MAX_NAME - 1].isHighSurrogate()) MAX_NAME - 1 else MAX_NAME).trim()
}
