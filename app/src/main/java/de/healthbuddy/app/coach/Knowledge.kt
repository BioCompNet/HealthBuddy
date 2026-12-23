package de.healthbuddy.app.coach

/** Fachgebiete des Coaches. GENERAL = keins erkannt oder reine Auswertung der eigenen Daten. */
enum class CoachTopic(val label: String, val emoji: String, val expert: String, val blurb: String) {
    NUTRITION("Ernährung", "🥗", "Experte für Ernährung", "Protein, Abnehmen, Mahlzeiten"),
    FITNESS("Fitness", "💪", "Experte für Fitness", "Kraft, Ausdauer, Pausen"),
    SLEEP("Schlaf", "😴", "Experte für Schlaf", "Ein- und Durchschlafen, Rhythmus"),
    HEALTH("Gesundheit", "❤️", "Experte für Gesundheit", "Blutdruck, Puls, Stress, Rücken"),
    ROUTINE("Routine", "🔁", "Experte für Routine", "Damit es im Alltag auch klappt"),
    GENERAL("Überblick", "💬", "Dein Coach", ""),
}

data class Source(val title: String, val url: String)

/** Eine geprüfte Regel: kurzer Titel und Erklärung. */
data class Rule(val title: String, val text: String)

/** Antippbare Rückfrage: kurzer Knopf, ganze Frage. */
data class Chip(val label: String, val question: String)

/**
 * Geprüftes Fachwissen zu einem Thema. Die KI bekommt nur die Karten, die zur Frage passen. Quellen, Arzt-Hinweis
 * und Rückfrage kommen immer von hier und nie von der KI, damit sie nicht erfunden sein können.
 */
data class KnowledgeCard(
    val id: String,
    val topic: CoachTopic,
    /** Suchmuster für die klein geschriebene Frage. */
    val patterns: List<String>,
    val lead: String,
    val rules: List<Rule>,
    val sources: List<Source>,
    /** Wann ärztlicher Rat nötig ist; steht unter jeder Antwort. */
    val care: String? = null,
    val followUp: String? = null,
    val chips: List<Chip> = emptyList(),
    /** Nicht für Jugendliche (Abnehmen, Fasten). */
    val adultOnly: Boolean = false,
) {
    private val regexes by lazy { patterns.map { Regex(it) } }
    fun score(question: String): Int = regexes.count { it.containsMatchIn(question) }
}

object Knowledge {
    private val S3_SLEEP = Source("S3-Leitlinie Insomnie bei Erwachsenen (2025)", "https://register.awmf.org/assets/guidelines/063-003l_S3_Insomnie-bei-Erwachsenen_2025-04.pdf")
    private val EU_SLEEP = Source("Europäische Insomnie-Leitlinie (2023)", "https://doi.org/10.1111/jsr.14035")
    private val CAFFEINE = Source("Koffein und Schlaf, 24 Studien (2023)", "https://doi.org/10.1016/j.smrv.2023.101764")
    private val ALCOHOL = Source("Alkohol und Schlaf, 27 Studien (2025)", "https://doi.org/10.1016/j.smrv.2024.102030")
    private val EVENING_SPORT = Source("Sport am Abend und Schlaf, 23 Studien (2019)", "https://doi.org/10.1007/s40279-018-1015-0")
    private val SLEEP_AMOUNT = Source("Empfohlene Schlafdauer, AASM und SRS (2015)", "https://doi.org/10.5665/sleep.4716")
    private val PROTEIN_WEIGHT = Source("Protein beim Abnehmen (2015)", "https://doi.org/10.3945/ajcn.114.084038")
    private val PROTEIN_DIET = Source("Proteinreiche Diäten, 24 Studien (2012)", "https://doi.org/10.3945/ajcn.112.044321")
    private val PROTEIN_MUSCLE = Source("Protein und Krafttraining, 49 Studien (2018)", "https://doi.org/10.1136/bjsports-2017-097608")
    private val DGE_PROTEIN = Source("DGE: Fragen und Antworten zu Protein", "https://www.dge.de/fileadmin/dok/gesunde-ernaehrung/faq/DGE-FAQ-Protein-2021.pdf")
    private val DGE_FOOD = Source("DGE-Empfehlungen „Gut essen und trinken“", "https://www.uniklinik-freiburg.de/fileadmin/mediapool/10_andere/gastronomie/DGE/Infoblatt-DGE-Empfehlungen.pdf")
    private val S3_WEIGHT = Source("S3-Leitlinie Adipositas (2024)", "https://register.awmf.org/assets/guidelines/050-001l_S3_Praevention-Therapie-Adipositas_2024-10.pdf")
    private val FASTING = Source("Intervallfasten, 99 Studien (BMJ 2025)", "https://doi.org/10.1136/bmj-2024-082007")
    private val WHO = Source("WHO-Empfehlungen zu Bewegung (2020)", "https://doi.org/10.1136/bjsports-2020-102955")
    private val SNACKS = Source("Kurze Übungen über den Tag, 11 Studien (2026)", "https://doi.org/10.1136/bjsports-2025-110027")
    private val MIN_DOSE = Source("Wie wenig Krafttraining reicht? (2020)", "https://doi.org/10.1007/s40279-019-01236-0")
    private val HABIT = Source("Wie lange Gewohnheiten brauchen, 20 Studien (2024)", "https://doi.org/10.3390/healthcare12232488")
    private val IF_THEN = Source("Wenn-dann-Pläne und Bewegung, 13 Studien (2018)", "https://doi.org/10.1371/journal.pone.0206294")
    private val BUND_BP = Source("gesund.bund.de: Bluthochdruck", "https://gesund.bund.de/bluthochdruck")
    private val BUND_BACK = Source("gesund.bund.de: Rücken- und Kreuzschmerzen", "https://gesund.bund.de/ruecken-und-kreuzschmerzen")
    private val BUND_STRESS = Source("gesund.bund.de: Stress", "https://gesund.bund.de/stress")
    private val BUND_RELAX = Source("gesund.bund.de: Entspannungsmethoden", "https://gesund.bund.de/entspannungsmethoden")
    private val BUND_CHOL = Source("gesund.bund.de: Erhöhte Cholesterinwerte", "https://gesund.bund.de/hypercholesterinaemie")
    private val DAK_PULSE = Source("DAK: Der Ruhepuls", "https://www.dak.de/dak/gesundheit/erkrankungen/herz-kreislauf-erkrankungen/ruhepuls_81604")

    private const val DOCTOR_SLEEP = "Geht das schon drei Monate so, mehrmals pro Woche? Dann hilft eine Verhaltenstherapie für Schlaf (KVT-I) am besten. " +
        "Sprich deine Arztpraxis an, auch bei Atemaussetzern oder starker Müdigkeit am Tag."
    private val SLEEP_CHIPS = listOf(
        Chip("Einschlafen", "Ich kann schlecht einschlafen. Was hilft?"),
        Chip("Durchschlafen", "Ich wache nachts auf und liege wach. Was hilft?"),
        Chip("Zu früh wach", "Ich wache morgens zu früh auf. Was hilft?"),
    )

    val CARDS: List<KnowledgeCard> = listOf(
        // ---- Schlaf ----
        KnowledgeCard(
            "schlaf", CoachTopic.SLEEP,
            listOf("schlaf", "schlaef", "schläf", "\\bwach", "\\bbett", "nachts", "einschlaf", "insomnie", "\\bmüde"),
            "Zwei Dinge helfen am meisten: eine feste Aufstehzeit und das Bett nur zum Schlafen.",
            listOf(
                Rule("Feste Aufstehzeit", "Jeden Morgen zur gleichen Zeit aufstehen, auch am Wochenende."),
                Rule("Erst müde ins Bett", "Nur ins Bett gehen, wenn du schläfrig bist. Nach etwa 15 Minuten noch wach: aufstehen, bei wenig Licht etwas Ruhiges tun, erst schläfrig zurück."),
                Rule("Kein Koffein nach dem Mittagessen", "Eine Tasse Kaffee sollte rund 9 Stunden vor dem Schlafengehen liegen."),
                Rule("Alkohol nicht als Einschlafhilfe", "Schon etwa zwei Gläser verkürzen den Traumschlaf (REM)."),
                Rule("Abends leicht", "Keine schweren Mahlzeiten, kein helles Licht und nichts Aufregendes direkt vor dem Schlafen."),
                Rule("Nicht auf die Uhr schauen", "Uhr und Handy nachts außer Sicht legen."),
                Rule("Tagsüber nicht hinlegen", "Bei schlechtem Nachtschlaf auf Nickerchen verzichten, dann ist der Schlafdruck abends größer."),
                Rule("Schlafzimmer", "Kühl, ruhig und dunkel."),
            ),
            listOf(S3_SLEEP, EU_SLEEP, CAFFEINE, ALCOHOL), DOCTOR_SLEEP, "Was stört dich am meisten?", SLEEP_CHIPS,
        ),
        KnowledgeCard(
            "schlafdauer", CoachTopic.SLEEP,
            listOf("wie viel(e)? (stunden )?(schlaf|sollte ich schlafen|muss ich schlafen)", "schlafdauer", "genug schlaf", "zu wenig schlaf", "stunden schlaf", "tiefschlaf", "mittagsschlaf", "nickerchen"),
            "Erwachsene brauchen in der Regel mindestens 7 Stunden Schlaf.",
            listOf(
                Rule("Mindestens 7 Stunden", "Das gilt für Erwachsene, regelmäßig. Jugendliche brauchen 8 bis 10 Stunden."),
                Rule("Vom Aufstehen rückwärts rechnen", "Lege die Aufstehzeit fest und gehe abends früh genug schlafen, sobald du müde bist."),
                Rule("In kleinen Schritten", "Verschiebe die Bettzeit alle paar Tage um etwa 15 Minuten."),
                Rule("Einzelne Phasen nicht überbewerten", "Uhren schätzen Tief- und Traumschlaf nur. Wichtiger ist, ob du tagsüber wach und fit bist."),
            ),
            listOf(SLEEP_AMOUNT, S3_SLEEP), DOCTOR_SLEEP, "Wobei soll ich helfen?", SLEEP_CHIPS,
        ),
        KnowledgeCard(
            "sport_abends", CoachTopic.SLEEP,
            listOf("(sport|training|trainieren|joggen).*(abend|spät|vor dem schlaf)", "(abend|spät).*(sport|training|trainieren|joggen)"),
            "Sport am Abend stört den Schlaf meistens nicht.",
            listOf(
                Rule("Abends ist in Ordnung", "In Studien war der Schlaf nach Abendsport nicht schlechter."),
                Rule("Eine Stunde Abstand", "Sehr anstrengendes Training sollte mindestens eine Stunde vor dem Schlafengehen enden."),
                Rule("Langsam ausklingen", "Danach duschen, wenig Licht, etwas Ruhiges."),
            ),
            listOf(EVENING_SPORT, S3_SLEEP),
        ),
        // ---- Ernährung ----
        KnowledgeCard(
            "protein", CoachTopic.NUTRITION,
            listOf("protein", "eiwei(ß|ss)", "\\bskyr", "\\bquark"),
            "Plane zu jeder Hauptmahlzeit eine Proteinquelle ein, vor allem beim Frühstück.",
            listOf(
                Rule("Auf Mahlzeiten verteilen", "Etwa 25 bis 30 g je Hauptmahlzeit sättigen gut."),
                Rule("Erst die Proteinquelle", "Zuerst Skyr, Quark, Eier, Fisch, Fleisch, Tofu oder Hülsenfrüchte wählen, dann Gemüse und Beilage."),
                Rule("Beim Abnehmen etwas mehr", "1,2 bis 1,6 g je kg Körpergewicht am Tag helfen, satt zu bleiben und Muskeln zu halten."),
                Rule("Mehr ist nicht immer besser", "Über etwa 1,6 g je kg bringt beim Krafttraining kaum noch Muskeln."),
                Rule("Pflanzlich kombinieren", "Hülsenfrüchte mit Getreide ergänzen sich, zum Beispiel Linsen mit Reis."),
                Rule("Shakes sind kein Muss", "Normales Essen reicht, ein Shake ist nur bequem."),
            ),
            listOf(PROTEIN_WEIGHT, PROTEIN_DIET, PROTEIN_MUSCLE, DGE_PROTEIN),
            "Bei einer Nierenerkrankung die Proteinmenge bitte vorher ärztlich klären.", "Wobei soll ich helfen?",
            listOf(
                Chip("Frühstück", "Wie bekomme ich mehr Protein ins Frühstück?"),
                Chip("Snacks", "Welche Snacks haben viel Protein?"),
                Chip("Ohne Fleisch", "Wie esse ich ohne Fleisch genug Protein?"),
            ),
        ),
        KnowledgeCard(
            "abnehmen", CoachTopic.NUTRITION,
            listOf("abnehm", "nehme ich.*\\bab\\b", "nehm.*nicht ab", "gewicht", "waage", "auf kurs", "\\bdiät", "\\bkilos?\\b", "plateau", "\\bbauch", "stillstand"),
            "Entscheidend ist der Trend über Wochen, nicht die Waage von heute.",
            listOf(
                Rule("Trend statt Tageswert", "Wasser, Salz und Kohlenhydrate lassen die Waage um ein bis zwei Kilo schwanken. Schau auf den geglätteten Trend."),
                Rule("Moderates Defizit", "Etwa 500 bis 600 kcal weniger am Tag sind ein übliches Ziel. Einseitige Diäten sind nicht empfohlen."),
                Rule("Form frei wählen", "Mediterran, weniger Fett oder weniger Kohlenhydrate: am besten passt, was du durchhältst."),
                Rule("Satt bleiben", "Zu jeder Mahlzeit Protein und viel Gemüse."),
                Rule("Muskeln behalten", "Zweimal pro Woche Kraft und genug Protein."),
                Rule("Ehrlich eintragen", "Auch Öl, Getränke und Snacks. Tage ohne Eintrag machen jede Rechnung ungenau."),
            ),
            listOf(S3_WEIGHT, PROTEIN_WEIGHT, WHO),
            "Bei starkem Übergewicht, Vorerkrankungen oder Medikamenten bitte ärztlich begleiten lassen.", "Was ist gerade am schwersten?",
            listOf(
                Chip("Hunger", "Ich habe beim Abnehmen oft Hunger. Was hilft?"),
                Chip("Naschen", "Wie höre ich abends mit dem Naschen auf?"),
                Chip("Stillstand", "Mein Gewicht steht still. Woran liegt das?"),
            ),
            adultOnly = true,
        ),
        KnowledgeCard(
            "zunehmen", CoachTopic.NUTRITION,
            listOf("zunehm", "nehme ich.*\\bzu\\b", "nehm.*nicht zu", "muskeln aufbau", "muskelaufbau", "völlegefühl", "mehr kcal"),
            "Mehr kleine Mahlzeiten und dazu Krafttraining bringen am meisten.",
            listOf(
                Rule("Öfter essen", "Zwischen den Hauptmahlzeiten einen Snack einplanen, das macht weniger voll als große Portionen."),
                Rule("Gute Kalorien", "Nüsse, Rapsöl, Vollkorn, Milchprodukte und Hülsenfrüchte liefern viel und sind gesund."),
                Rule("Krafttraining dazu", "Alle großen Muskelgruppen, zweimal pro Woche."),
                Rule("Protein verteilen", "Bis etwa 1,6 g je kg Körpergewicht am Tag hilft beim Muskelaufbau, darüber kaum."),
            ),
            listOf(PROTEIN_MUSCLE, DGE_FOOD, WHO), "Ungewollter Gewichtsverlust gehört ärztlich abgeklärt.",
        ),
        KnowledgeCard(
            "naschen", CoachTopic.NUTRITION,
            listOf("nasch", "hei(ß|ss)hunger", "\\bhunger", "sü(ß|ss)", "zucker", "schokolade", "\\bsatt\\b", "chips", "snack"),
            "Wer tagsüber genug isst, hat abends weniger Heißhunger.",
            listOf(
                Rule("Tagsüber genug", "Regelmäßig essen, mit Protein und Gemüse. Mahlzeiten auslassen rächt sich oft am Abend."),
                Rule("Wenn-dann-Plan", "Zum Beispiel: Wenn ich nach dem Abendessen Lust auf Süßes habe, dann mache ich mir erst einen Tee."),
                Rule("Portion statt Packung", "Eine kleine Menge in eine Schale, die Packung wegräumen."),
                Rule("Bewusst genießen", "Nichts ist verboten. Süßes in Ruhe und ohne Bildschirm essen."),
                Rule("Schlaf beachten", "Nach kurzen Nächten ist der Appetit oft größer."),
            ),
            listOf(PROTEIN_WEIGHT, DGE_FOOD, IF_THEN),
            "Essanfälle, die du nicht steuern kannst, sind keine Frage der Disziplin. Sprich darüber mit deiner Arztpraxis.", "Wann passiert es am ehesten?",
            listOf(
                Chip("Nachmittags", "Was hilft gegen Heißhunger am Nachmittag?"),
                Chip("Abends", "Was hilft gegen Naschen am Abend?"),
                Chip("Bei Stress", "Ich esse bei Stress zu viel. Was hilft?"),
            ),
        ),
        KnowledgeCard(
            "gesund_essen", CoachTopic.NUTRITION,
            listOf("gesund.{0,12}(essen|ernähr|koch)", "ernähr", "gemüse", "\\bobst", "vitamin", "ballaststoff", "vollkorn", "\\bfett", "kohlenhydrat", "\\bessen\\b", "\\besse\\b", "frühstück", "abendessen", "mittagessen", "\\bkoch"),
            "Viel Pflanzliches, dazu gute Proteinquellen: damit liegst du richtig.",
            listOf(
                Rule("Fünfmal am Tag Obst und Gemüse", "Bunt und nach Saison."),
                Rule("Vollkorn bevorzugen", "Bei Brot, Nudeln und Reis."),
                Rule("Hülsenfrüchte und Nüsse", "Mindestens einmal pro Woche Hülsenfrüchte, täglich eine kleine Handvoll Nüsse."),
                Rule("Fisch", "Ein- bis zweimal pro Woche, gern Lachs, Makrele oder Hering."),
                Rule("Wenig Fleisch und Wurst", "Höchstens 300 g pro Woche."),
                Rule("Gute Öle", "Rapsöl bevorzugen."),
                Rule("In Ruhe essen", "Sich Zeit nehmen, am liebsten gemeinsam."),
            ),
            listOf(DGE_FOOD), "Bei Diabetes, Unverträglichkeiten oder in der Schwangerschaft bitte ärztlich beraten lassen.",
            "Wobei soll ich helfen?",
            listOf(
                Chip("Heute noch", "Was soll ich heute noch essen?"),
                Chip("Schnell kochen", "Was kann ich schnell und gesund kochen?"),
                Chip("Mehr Gemüse", "Wie esse ich mehr Gemüse?"),
            ),
        ),
        KnowledgeCard(
            "fasten", CoachTopic.NUTRITION,
            listOf("fasten", "\\b16.?8\\b"),
            "Fasten wirkt beim Abnehmen etwa so gut wie normales Kaloriensparen.",
            listOf(
                Rule("Kein Vorteil, kein Nachteil", "In 99 Studien war Fasten insgesamt ähnlich wirksam wie eine tägliche Kalorienbremse."),
                Rule("Nur wenn es passt", "Gut, wenn dir feste Essenszeiten leichtfallen. Sonst lass es."),
                Rule("Im Essensfenster normal essen", "Genug Protein und Gemüse, nicht alles nachholen."),
            ),
            listOf(FASTING, S3_WEIGHT),
            "Nicht fasten in Schwangerschaft und Stillzeit oder bei Essstörungen. Bei Diabetes oder Medikamenten vorher ärztlich fragen.",
            adultOnly = true,
        ),
        KnowledgeCard(
            "trinken", CoachTopic.HEALTH,
            listOf("trink", "\\bwasser\\b", "\\bdurst", "flüssigkeit"),
            "Rund 1,5 Liter am Tag sind ein guter Richtwert, bei Sport und Hitze mehr.",
            listOf(
                Rule("Rund 1,5 Liter", "Am besten Wasser oder ungesüßter Tee."),
                Rule("An Festes koppeln", "Ein Glas zu jeder Mahlzeit und eins nach dem Aufstehen."),
                Rule("Süße Getränke selten", "Limo, Saft und Alkohol zählen nicht als Durstlöscher."),
            ),
            listOf(DGE_FOOD), "Bei Herz- oder Nierenerkrankungen die Trinkmenge ärztlich klären.",
        ),
        // ---- Fitness ----
        KnowledgeCard(
            "ausdauer", CoachTopic.FITNESS,
            listOf("\\bfit", "ausdauer", "kondition", "jogg", "\\blauf", "radfahr", "schwimm", "wenig zeit", "\\bbeweg", "schritte", "\\bsport", "treppe", "vo2"),
            "Schon wenige zügige Minuten am Tag verbessern deine Ausdauer.",
            listOf(
                Rule("Wochenziel", "150 bis 300 Minuten mittlere Bewegung oder 75 bis 150 Minuten anstrengende. Jede Minute zählt."),
                Rule("Anstrengend zählt doppelt", "Eine Minute, bei der du kaum noch reden kannst, ersetzt etwa zwei mittlere."),
                Rule("Mini-Einheiten", "Bis zu 5 Minuten, mindestens zweimal am Tag, verbessern die Ausdauer, wenn du sonst wenig machst. Zum Beispiel zügig Treppen steigen."),
                Rule("Langsam steigern", "Erst öfter, dann länger, dann schneller."),
                Rule("Weniger sitzen", "Langes Sitzen immer wieder kurz unterbrechen."),
            ),
            listOf(WHO, SNACKS), "Lange pausiert, herzkrank oder Beschwerden? Vor sehr anstrengendem Training ärztlich abklären.", "Was passt dir am besten?",
            listOf(
                Chip("Zu Hause", "Gib mir ein kurzes Training für zu Hause."),
                Chip("Draußen", "Gib mir ein kurzes Training für draußen."),
                Chip("Im Gym", "Gib mir ein kurzes Training fürs Gym."),
            ),
        ),
        KnowledgeCard(
            "kraft", CoachTopic.FITNESS,
            listOf("\\bkraft", "muskel", "hantel", "\\bgym", "liegestütz", "kniebeuge", "krafttraining", "\\bsätze", "training für", "trainingsplan"),
            "Zwei kurze Krafteinheiten pro Woche reichen für spürbare Fortschritte.",
            listOf(
                Rule("Zweimal pro Woche", "Alle großen Muskelgruppen: Beine, Brust, Rücken, Schultern, Rumpf."),
                Rule("Wenige große Übungen", "Kniebeuge, Liegestütz oder Drücken, Rudern. Das trifft fast alles."),
                Rule("Wenig reicht zum Start", "Schon ein anstrengender Satz mit 6 bis 12 Wiederholungen je Übung, zwei- bis dreimal pro Woche, macht stärker. Mehr Sätze bringen etwas mehr."),
                Rule("Steigern", "Schaffst du alle Wiederholungen sauber, nimm etwas mehr Gewicht oder eine schwerere Variante."),
                Rule("Genug Protein", "Bis etwa 1,6 g je kg Körpergewicht am Tag unterstützt den Muskelaufbau."),
            ),
            listOf(WHO, MIN_DOSE, PROTEIN_MUSCLE), "Bei Schmerzen in Gelenken oder Rücken aufhören und abklären lassen.", "Womit willst du trainieren?",
            listOf(
                Chip("Ohne Geräte", "Gib mir ein kurzes Krafttraining ohne Geräte."),
                Chip("Mit Hanteln", "Gib mir ein kurzes Krafttraining mit Hanteln."),
                Chip("Im Gym", "Gib mir ein kurzes Krafttraining fürs Gym."),
            ),
        ),
        // ---- Gesundheit ----
        KnowledgeCard(
            "blutdruck", CoachTopic.HEALTH,
            listOf("blutdruck", "hypertonie"),
            "Am meisten kannst du mit Bewegung, Gewicht und weniger Salz tun.",
            listOf(
                Rule("Mehr bewegen", "150 Minuten mittlere Bewegung pro Woche sind ein gutes Ziel."),
                Rule("Gewicht", "Bei Übergewicht helfen schon ein paar Kilo weniger."),
                Rule("Weniger Salz", "Öfter selbst kochen, seltener Fertiggerichte, Wurst und Chips."),
                Rule("Wenig oder kein Alkohol", "Und nicht rauchen."),
                Rule("Werte einordnen", "Als erhöht gilt ab 140 zu 90. Ein einzelner Wert sagt wenig, mehrere Messungen zählen."),
            ),
            listOf(BUND_BP, WHO),
            "Erhöhte Werte bitte ärztlich abklären. Medikamente nie allein ändern. Bei Brustschmerz oder Atemnot sofort 112.",
        ),
        KnowledgeCard(
            "puls", CoachTopic.HEALTH,
            listOf("\\bpuls", "ruhepuls", "herzfrequenz", "herzschlag", "\\bhrv\\b", "herzrasen"),
            "Mehr Ausdauer, genug Schlaf und weniger Stress senken den Ruhepuls.",
            listOf(
                Rule("Üblicher Bereich", "Bei Erwachsenen meist 60 bis 80 Schläge pro Minute, bei Trainierten oft weniger."),
                Rule("Kurz erhöht ist oft harmlos", "Schlafmangel, Alkohol, Koffein, Stress oder ein Infekt treiben ihn hoch."),
                Rule("Ausdauer senkt ihn", "Etwa 150 Minuten mittlere Bewegung pro Woche."),
                Rule("Bei Infekt Pause", "Fühlst du dich krank, lass das Training ausfallen."),
            ),
            listOf(DAK_PULSE, WHO),
            "Dauerhaft über 100 in Ruhe oder Herzrasen mit Schwindel bitte ärztlich abklären. Bei Druck auf der Brust oder Atemnot sofort 112.",
        ),
        KnowledgeCard(
            "stress", CoachTopic.HEALTH,
            listOf("stress", "entspann", "nervös", "überforder", "erschöpf", "abschalten", "grübel", "unruhig"),
            "Kurze feste Pausen helfen mehr als der eine freie Tag irgendwann.",
            listOf(
                Rule("Ruhig atmen", "Ein paar Minuten langsam und tief atmen, das beruhigt sofort."),
                Rule("Muskeln anspannen und lösen", "Progressive Muskelentspannung ist am besten belegt: Muskelgruppe ein paar Sekunden anspannen, etwa 30 Sekunden lösen."),
                Rule("Bewegung", "Ein Spaziergang in der Natur zählt schon."),
                Rule("Auslöser finden", "Notiere, was dich stresst, sprich darüber und ändere eine Sache davon."),
                Rule("Echte Pausen einplanen", "Lesen, Hobby oder einfach nichts tun, fest im Kalender."),
            ),
            listOf(BUND_STRESS, BUND_RELAX),
            "Hält es länger an oder schläfst du schlecht, sprich mit deiner Arztpraxis. Zum Reden: Telefonseelsorge 116 123, kostenlos.",
            "Was brauchst du gerade?",
            listOf(
                Chip("5 Minuten jetzt", "Gib mir eine Entspannungsübung für 5 Minuten."),
                Chip("Abends abschalten", "Wie kann ich abends besser abschalten?"),
            ),
        ),
        KnowledgeCard(
            "ruecken", CoachTopic.HEALTH,
            listOf("rücken", "kreuzschmerz", "hexenschuss", "\\bnacken", "verspann"),
            "In Bewegung bleiben hilft Rückenschmerzen besser als Schonung.",
            listOf(
                Rule("Aktiv bleiben", "Spazieren, schwimmen, lockere Übungen. Bettruhe verzögert die Besserung."),
                Rule("Wärme", "Eine Wärmflasche tut vielen gut."),
                Rule("Bei starken Schmerzen vorsichtig", "Nicht schwer heben und langsam bücken."),
                Rule("Vorbeugen", "Regelmäßig bewegen und zweimal pro Woche die Muskeln kräftigen."),
            ),
            listOf(BUND_BACK, WHO),
            "Taubheit, Lähmung, Ausstrahlung ins Bein oder Schmerzen nach einem Unfall gehören gleich in ärztliche Hände.",
        ),
        KnowledgeCard(
            "cholesterin", CoachTopic.HEALTH,
            listOf("cholesterin", "\\bldl\\b", "blutfett"),
            "Das Gesamtrisiko zählt, nicht nur der eine Wert.",
            listOf(
                Rule("Fette tauschen", "Weniger gesättigte Fette aus Wurst, Butter und Gebäck, dafür Rapsöl, Nüsse und Fisch."),
                Rule("Bewegen", "Rund 150 Minuten mittlere Bewegung pro Woche."),
                Rule("Nicht rauchen", "Das senkt das Herzrisiko oft stärker als der Cholesterinwert selbst."),
                Rule("Keine Kapseln nötig", "Nahrungsergänzung schützt nicht nachweislich vor Herzkrankheiten."),
            ),
            listOf(BUND_CHOL, DGE_FOOD), "Lass dein persönliches Risiko ärztlich einschätzen. Ab 35 gibt es alle drei Jahre den Check-up.",
        ),
        // ---- Routine ----
        KnowledgeCard(
            "routine", CoachTopic.ROUTINE,
            listOf("routine", "gewohnheit", "dranbleib", "bleib.*\\bdran", "durchhalt", "motivation", "motivier", "aufraff", "schweinehund", "regelmäßig", "in gang", "disziplin"),
            "Fang mit 5 Minuten an und häng sie an etwas, das du sowieso tust.",
            listOf(
                Rule("Jetzt gleich klein starten", "5 Minuten reichen, zum Beispiel 10 Kniebeugen, 10 Liegestütze an der Wand, 30 Sekunden Unterarmstütz, das Ganze zweimal."),
                Rule("Wenn-dann-Satz", "Feste Auslöser helfen: Wenn der Kaffee durchläuft, dann mache ich meine 5 Minuten."),
                Rule("Am besten morgens", "Gewohnheiten am Morgen und selbst gewählte setzen sich eher fest."),
                Rule("Geduld", "Bis es von allein läuft, dauert es oft rund zwei Monate, bei manchen deutlich länger."),
                Rule("Ausfall ist normal", "Ein Tag verpasst? Am nächsten einfach weitermachen."),
                Rule("Nur eine Sache", "Erst wenn die erste Gewohnheit sitzt, kommt die nächste."),
            ),
            listOf(HABIT, IF_THEN, SNACKS, WHO), null, "Was soll zur Routine werden?",
            listOf(
                Chip("Bewegung", "Wie mache ich Bewegung zur Routine?"),
                Chip("Essen", "Wie mache ich gesundes Essen zur Routine?"),
                Chip("Abend & Schlaf", "Wie baue ich mir eine Abendroutine für besseren Schlaf auf?"),
            ),
        ),
    )

    private val byId = CARDS.associateBy { it.id }
    fun card(id: String): KnowledgeCard? = byId[id]

    /** Fragen zur eigenen Auswertung: hier zählen die Daten, nicht Fachregeln. */
    private val REVIEW = Regex("wie war (meine|die|mein) |wochenrückblick|auswertung|zusammenfass")

    fun isReview(question: String): Boolean = REVIEW.containsMatchIn(question.lowercase())

    private val SPECIAL = setOf("schlafdauer", "sport_abends", "fasten")
    private val BROAD = setOf("gesund_essen", "ausdauer")

    /** Kurze Anschlussfragen ohne eigenes Thema („und am Wochenende?“). */
    private val FOLLOW = Regex("^(und|oder|aber|warum|wieso|noch|mehr|genauer|ja|nein|ok|okay|wie genau|was noch|welche|kannst du|gib mir)\\b")

    /**
     * Passende Karten zur Frage, beste zuerst, höchstens [max]. Bei kurzen Anschlussfragen gelten die Karten
     * der letzten Antwort ([previous]) weiter. Leer = kein geprüftes Wissen dazu.
     */
    fun pick(question: String, previous: List<String> = emptyList(), teen: Boolean = false, max: Int = 2): List<KnowledgeCard> {
        val q = question.lowercase().trim()
        if (isReview(q)) return emptyList()
        val allowed = CARDS.filter { !(teen && it.adultOnly) }
        // Bei Gleichstand gewinnt die speziellere Karte, die mit allgemeinen Wörtern ist nur der Auffang
        val hits = allowed.map { it to it.score(q).let { n -> if (n == 0) 0 else n * 2 + (when (it.id) { in SPECIAL -> 1; in BROAD -> -1; else -> 0 }) } }
            .filter { it.second > 0 }.sortedByDescending { it.second }
        if (hits.isEmpty()) {
            val short = q.split(Regex("\\s+")).size <= 6
            return if (short && FOLLOW.containsMatchIn(q)) previous.mapNotNull(::card).filter { it in allowed }.take(max) else emptyList()
        }
        // Weitere Karten nur, wenn sie fast so gut passen; die allgemeinen nie zusätzlich
        val best = hits.first()
        return (listOf(best) + hits.drop(1).filter { it.first.id !in BROAD && it.second * 2 >= best.second }).take(max).map { it.first }
    }
}
