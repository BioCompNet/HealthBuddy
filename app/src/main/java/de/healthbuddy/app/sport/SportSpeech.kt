package de.healthbuddy.app.sport

/** Was aus einem gesprochenen Satz über Sport herausgelesen wurde. */
data class SpokenSport(val sport: Sport, val minutes: Long?, val intensity: Intensity?, val detail: SportDetail = SportDetail(), /** genannter oder offener Tag, null = heute */ val day: java.time.LocalDate? = null)

/**
 * Erkennt Sport in gesprochenen oder getippten Sätzen wie „30 Minuten geschwommen“ oder
 * „eine Stunde Volleyball, war hart“. Läuft lokal ohne KI. Bei Sätzen übers Essen gibt es null.
 */
object SportSpeech {

    /** Wortanfänge, die sicher Sport bedeuten (keine Wörter, die auch beim Essen vorkommen). */
    private val CUES: List<Pair<String, String>> = listOf(
        "schwimm" to "schwimmen", "geschwomm" to "schwimmen", "bahnen" to "schwimmen", "kraulen" to "schwimmen", "hallenbad" to "schwimmen",
        "volleyball" to "volleyball", "beachvolley" to "volleyball",
        "gym" to "gym", "fitnessstudio" to "gym", "krafttraining" to "gym", "studio" to "gym",
        "crosstrainer" to "crosstrainer", "cross-trainer" to "crosstrainer", "ellipse" to "crosstrainer",
        "hantel" to "hanteln", "laufband" to "laufband", "laufbahn" to "laufband", "ergometer" to "ergometer", "spinning" to "ergometer", "heimtrainer" to "ergometer",
        "rudergerät" to "rudergeraet", "stepper" to "stepper", "hiit" to "hiit", "intervalltraining" to "hiit", "tabata" to "hiit", "zirkeltraining" to "hiit",
        "liegestütz" to "calisthenics", "klimmzüg" to "calisthenics", "calisthenics" to "calisthenics",
        "spazier" to "gehen", "walking" to "gehen", "nordic" to "gehen",
        "jogg" to "laufen", "gejoggt" to "laufen", "joggen" to "laufen", "laufen" to "laufen", "gelaufen" to "laufen", "rennen" to "laufen",
        "radfahr" to "rad", "rad gefahren" to "rad", "fahrrad" to "rad", "radeln" to "rad", "geradelt" to "rad", "mountainbike" to "rad",
        "wander" to "wandern", "gewandert" to "wandern", "tanz" to "tanzen", "getanzt" to "tanzen", "zumba" to "tanzen",
        "boxen" to "boxen", "geboxt" to "boxen", "karate" to "kampfsport", "judo" to "kampfsport", "taekwondo" to "kampfsport", "kampfsport" to "kampfsport",
        "kletter" to "klettern", "geklettert" to "klettern", "bouldern" to "klettern", "gebouldert" to "klettern",
        "fußball" to "fussball", "fussball" to "fussball", "gekickt" to "fussball", "basketball" to "basketball", "handball" to "handball",
        "tennis" to "tennis", "badminton" to "badminton", "federball" to "badminton", "tischtennis" to "tischtennis", "squash" to "squash", "golf" to "golf",
        "wasserball" to "wasserball", "aquafitness" to "wasserball", "aquajogging" to "wasserball",
        "rudern" to "rudern", "gerudert" to "rudern", "kanu" to "rudern", "kajak" to "rudern", "paddel" to "rudern",
        "ski" to "ski", "langlauf" to "ski", "snowboard" to "snowboard", "eislauf" to "eislaufen", "schlittschuh" to "eislaufen",
        "yoga" to "yoga", "pilates" to "pilates", "dehn" to "dehnen", "stretching" to "dehnen", "gymnastik" to "gymnastik",
        "sport" to "sonstiges", "training" to "sonstiges", "trainiert" to "sonstiges", "workout" to "sonstiges",
    )

    private val FOOD_WORDS = listOf("gegessen", "getrunken", "essen", "trinken", "frühstück", "mittagessen", "abendessen", "snack", "kcal", "kalorien")

    private val NUMBER_WORDS = mapOf(
        "eine" to 1.0, "einer" to 1.0, "ein" to 1.0, "zwei" to 2.0, "drei" to 3.0, "vier" to 4.0, "fünf" to 5.0,
        "zehn" to 10.0, "fünfzehn" to 15.0, "zwanzig" to 20.0, "dreißig" to 30.0, "vierzig" to 40.0, "fünfzig" to 50.0, "sechzig" to 60.0,
        "anderthalb" to 1.5, "eineinhalb" to 1.5, "zweieinhalb" to 2.5,
    )

    fun detect(text: String): SpokenSport? {
        val t = text.lowercase().replace(Regex("[!?;:]|\\.(?!\\d)"), " ")
        val tokens = t.split(Regex("[\\s,]+")).filter { it.isNotBlank() }
        if (tokens.any { tok -> FOOD_WORDS.any { tok.startsWith(it) } }) return null
        // Spezifische Sportarten gewinnen vor allgemeinen Wörtern wie „Training“
        val hits = CUES.filter { (cue, key) ->
            when {
                cue.contains(' ') -> t.contains(cue)
                key == "sonstiges" -> tokens.any { it == cue }  // „Sportlerriegel“ ist kein Sport
                else -> tokens.any { it.startsWith(cue) }
            }
        }
        // Längster Treffer gewinnt („Gymnastik“ vor „Gym“), allgemeine Wörter wie „Training“ zuletzt
        val key = hits.filter { it.second != "sonstiges" }.maxByOrNull { it.first.length }?.second
            ?: hits.firstOrNull()?.second ?: return null
        val sport = SportCatalog.byKey(key) ?: return null
        // Tempoangaben vorher entfernen, sonst wird „km pro Stunde“ zu einer Stunde Dauer
        val noSpeed = t.replace(SPEED, " ")
        val restTokens = noSpeed.split(Regex("[\\s,]+")).filter { it.isNotBlank() }
        return SpokenSport(sport, minutes(noSpeed, restTokens), intensity(tokens), detail(t, tokens))
    }

    private const val NUM = "(\\d+(?:[.,]\\d+)?)"
    private val SPEED = Regex("$NUM\\s*(?:km/h|kmh|km\\s*/\\s*h|stundenkilometer|km pro stunde|kilometer pro stunde|kilometer die stunde|sachen)")

    private fun num(s: String) = s.replace(',', '.').toDoubleOrNull()

    /** Tempo, Steigung, Watt, Strecke und Schwimmlage aus dem Satz. */
    internal fun detail(t: String, tokens: List<String>): SportDetail {
        val speed = SPEED.find(t)?.groupValues?.get(1)?.let(::num)
            ?: Regex("tempo\\s*$NUM").find(t)?.groupValues?.get(1)?.let(::num)
        val incline = Regex("$NUM\\s*(?:%|prozent)").find(t)?.groupValues?.get(1)?.let(::num)
            ?.takeIf { t.contains("steig") || t.contains("%") || t.contains("prozent") }
            ?: Regex("steigung\\s*(?:von\\s*)?$NUM").find(t)?.groupValues?.get(1)?.let(::num)
        val watts = Regex("$NUM\\s*(?:watt|w)\\b").find(t)?.groupValues?.get(1)?.let(::num)?.toInt()
        val noSpeed = t.replace(SPEED, " ")
        val km = Regex("$NUM\\s*(?:km|kilometer)\\b").find(noSpeed)?.groupValues?.get(1)?.let(::num)
        val meters = Regex("$NUM\\s*(?:m|meter)\\b").find(noSpeed)?.groupValues?.get(1)?.let(::num)
        // Bahnen im Hallenbad: meist 25 m
        val lanes = Regex("(\\d+)\\s*bahnen").find(noSpeed)?.groupValues?.get(1)?.toIntOrNull()
        val distance = km ?: meters?.div(1000.0) ?: lanes?.let { it * 25 / 1000.0 }
        val stroke = when {
            tokens.any { it.startsWith("kraul") || it.startsWith("freistil") } -> Stroke.CRAWL
            tokens.any { it.startsWith("brust") } -> Stroke.BREAST
            tokens.any { it.startsWith("rücken") } -> Stroke.BACK
            tokens.any { it.startsWith("delfin") || it.startsWith("delphin") || it.startsWith("schmetterling") } -> Stroke.FLY
            else -> null
        }
        return SportDetail(
            speedKmh = speed?.takeIf { it in 1.0..60.0 },
            inclinePct = incline?.takeIf { it in 0.0..40.0 },
            watts = watts?.takeIf { it in 10..1000 },
            distanceKm = distance?.takeIf { it > 0 && it < 300 },
            stroke = stroke,
        )
    }

    internal fun minutes(t: String, tokens: List<String>): Long? {
        if (Regex("\\bhalbe(n)? stunde").containsMatchIn(t)) return 30
        if (Regex("\\bviertelstunde").containsMatchIn(t)) return 15
        if (Regex("\\bdreiviertel ?stunde").containsMatchIn(t)) return 45
        val m = Regex("(\\d+(?:[.,]\\d+)?|[a-zäöüß]+)\\s*(minuten|minute|min|stunden|stunde|std|h)\\b").findAll(t)
        for (r in m) {
            val raw = r.groupValues[1]
            val n = raw.replace(',', '.').toDoubleOrNull() ?: NUMBER_WORDS[raw] ?: continue
            val unit = r.groupValues[2]
            val mins = if (unit.startsWith("min")) n else n * 60
            return mins.toLong().takeIf { it in 1..600 }
        }
        // „Stunde Volleyball“ ohne Zahl = eine Stunde
        if (tokens.any { it == "stunde" }) return 60
        return null
    }

    private fun intensity(tokens: List<String>): Intensity? = when {
        tokens.any { it.startsWith("lock") || it.startsWith("leicht") || it.startsWith("entspann") || it == "gemütlich" } -> Intensity.EASY
        tokens.any { it.startsWith("hart") || it.startsWith("intensiv") || it.startsWith("anstreng") || it == "krass" || it.startsWith("power") } -> Intensity.HARD
        tokens.any { it == "mittel" || it == "normal" } -> Intensity.MEDIUM
        else -> null
    }
}
