package de.healthbuddy.app.stretch

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToInt

/** Eine Dehnübung. [breaths] gilt je Seite, wenn sie zwei [sides] hat. */
enum class Move(val title: String, val how: String, val inhale: String, val exhale: String, val breaths: Int, val sides: Boolean = false, val floor: Boolean = false, val seat: Boolean = false) {
    REACH("Lang machen", "Stell dich hüftbreit hin und streck beide Arme nach oben.", "Arme nach oben ziehen", "Schultern sinken lassen", 4),
    NECK("Nacken", "Lass das Ohr zur Schulter sinken. Die andere Schulter bleibt unten.", "Kopf bleibt, wo er ist", "Schulter schwer werden lassen", 3, sides = true),
    SHOULDERS("Schultern", "Kreise die Schultern langsam nach hinten.", "Schultern nach oben", "nach hinten und unten", 4),
    CHEST("Brust öffnen", "Streck die Arme zur Seite und zieh die Schulterblätter sanft zusammen.", "Brust weit machen", "Arme locker nach vorn", 4),
    SIDE("Seitbeuge", "Streck einen Arm nach oben und neig dich zur anderen Seite.", "Arm lang, Hüfte gerade", "ein Stück weiter neigen", 3, sides = true),
    CALF("Wade", "Stütz dich an der Wand ab, ein Bein nach hinten. Die Ferse bleibt am Boden.", "Rücken lang", "Ferse in den Boden drücken", 3, sides = true),
    THIGH("Oberschenkel vorn", "Halt dich fest und zieh eine Ferse zum Po. Die Knie bleiben nebeneinander.", "Aufrecht stehen", "Hüfte sanft nach vorn", 3, sides = true),
    HAMSTRING("Oberschenkel hinten", "Stell eine Ferse vor dich, das Bein fast gestreckt, und beug dich mit geradem Rücken vor.", "Rücken lang", "aus der Hüfte weiter vor", 3, sides = true),
    HIP("Hüfte", "Mach einen großen Schritt nach vorn und lass das hintere Knie auf den Boden.", "Aufrichten", "Hüfte sinken lassen", 3, sides = true, floor = true),
    SHOULDER_PULL("Schulter quer", "Zieh einen Arm vor der Brust zur anderen Seite.", "Schulter bleibt unten", "Arm sanft heranziehen", 3, sides = true),
    TRICEPS("Oberarm hinten", "Heb einen Arm, leg die Hand in den Nacken und fass mit der anderen den Ellbogen.", "Aufrecht bleiben", "Ellbogen sanft zur Mitte", 3, sides = true),
    LAT("Lange Flanke", "Stell dich mit Abstand vor eine Wand, Hände auf Brusthöhe, und schieb den Po nach hinten.", "Rücken lang", "Brust sinken lassen", 4),
    FOREARM("Unterarm", "Streck einen Arm vor, Finger nach oben, und zieh sie mit der anderen Hand zu dir.", "Arm lang, Schulter tief", "Finger sanft heranziehen", 2, sides = true),
    ADDUCTOR("Innenschenkel", "Mach einen großen Schritt zur Seite. Ein Knie beugt sich, das andere Bein bleibt lang.", "Rücken gerade", "Po ein Stück tiefer", 3, sides = true),
    SIT_BACK("Rücken im Sitzen", "Setz dich vorn auf den Stuhl, Hände auf die Knie. Der Rücken bewegt sich mit dem Atem.", "Brust nach vorn, Blick hoch", "Rücken rund, Kopf hängt", 4, seat = true),
    SIT_TWIST("Drehung im Sitzen", "Dreh dich zur Seite, eine Hand an die Lehne, die andere ans Knie.", "Lang nach oben wachsen", "ein Stück weiter drehen", 2, sides = true, seat = true),
    SIT_SIDE("Seitbeuge im Sitzen", "Halt dich am Sitz fest, streck einen Arm nach oben und neig dich zur anderen Seite.", "Arm lang, Po bleibt sitzen", "ein Stück weiter neigen", 2, sides = true, seat = true),
    SIT_HIP("Gesäß im Sitzen", "Leg einen Knöchel auf das andere Knie und beug dich mit geradem Rücken vor.", "Aufrichten", "aus der Hüfte weiter vor", 2, sides = true, seat = true),
    CAT_COW("Katze und Kuh", "Geh auf Hände und Knie. Der Rücken bewegt sich mit dem Atem.", "Bauch sinkt, Blick nach vorn", "Rücken rund, Kopf hängt", 5, floor = true),
    CHILD("Kindhaltung", "Setz dich auf die Fersen und leg den Oberkörper nach vorn ab, die Arme lang.", "In den Rücken atmen", "Po zu den Fersen", 5, floor = true),
    KNEE("Knie zur Brust", "Leg dich auf den Rücken und zieh ein Knie heran.", "Locker halten", "Knie ein Stück näher", 3, sides = true, floor = true),
    GLUTE("Gesäß", "Leg dich auf den Rücken, ein Knöchel auf das andere Knie, und zieh den Oberschenkel heran.", "Kopf bleibt liegen", "Bein ein Stück näher", 3, sides = true, floor = true),
    TWIST("Drehung im Liegen", "Leg dich auf den Rücken und lass beide Knie zu einer Seite sinken.", "Schultern bleiben liegen", "Knie sinken lassen", 4, sides = true, floor = true),
    BUTTERFLY("Schmetterling", "Setz dich hin, Fußsohlen aneinander, Knie nach außen.", "Rücken lang", "Knie sinken lassen", 4, floor = true),
}

enum class Program(val label: String, val title: String, val moves: List<Move>) {
    MORNING("Morgens", "Morgens dehnen", listOf(Move.REACH, Move.NECK, Move.SHOULDERS, Move.CHEST, Move.SIDE)),
    AFTER("Nach Sport", "Nach dem Sport", listOf(Move.CALF, Move.THIGH, Move.HAMSTRING, Move.HIP, Move.SHOULDER_PULL, Move.CHEST)),
    GYM("Gym", "Nach dem Gym", listOf(Move.CHEST, Move.TRICEPS, Move.SHOULDER_PULL, Move.THIGH, Move.HAMSTRING, Move.GLUTE, Move.CHILD)),
    SWIM("Schwimmen", "Nach dem Schwimmen", listOf(Move.LAT, Move.TRICEPS, Move.SHOULDER_PULL, Move.CHEST, Move.SIDE, Move.CALF)),
    VOLLEY("Volleyball", "Nach dem Volleyball", listOf(Move.CALF, Move.THIGH, Move.HAMSTRING, Move.ADDUCTOR, Move.HIP, Move.SHOULDER_PULL, Move.FOREARM)),
    OFFICE("Büro", "Im Büro", listOf(Move.NECK, Move.SHOULDERS, Move.SIT_BACK, Move.SIT_TWIST, Move.SIT_SIDE, Move.FOREARM, Move.SIT_HIP)),
    EVENING("Abends", "Abends dehnen", listOf(Move.CAT_COW, Move.CHILD, Move.BUTTERFLY, Move.KNEE, Move.TWIST)),
    BACK("Rücken", "Für den Rücken", listOf(Move.SIDE, Move.CAT_COW, Move.CHILD, Move.KNEE, Move.TWIST)),
    OWN("Eigenes", "Dein Programm", emptyList());

    /** Für nach dem Training, auf der Seite unter „Nach Sport“ zusammengefasst. */
    val after get() = this in AFTERS

    companion object {
        val AFTERS = listOf(AFTER, GYM, SWIM, VOLLEY)
        fun of(key: String?) = entries.firstOrNull { it.name == key }

        /** Das Programm zur Sportart, sonst das allgemeine. */
        fun forSport(type: String?): Program = type.orEmpty().lowercase().let { t -> when {
            "volleyball" in t -> VOLLEY
            "schwimm" in t -> SWIM
            listOf("gym", "kraft", "gewicht", "fitnessstudio").any { it in t } -> GYM
            else -> AFTER
        } }

        /** Was gerade passt: bis drei Stunden nach einem Training dafür, sonst nach der Uhrzeit. */
        fun suggest(now: LocalDateTime, trainingEnd: LocalDateTime?, sport: String? = null): Program = when {
            trainingEnd != null && !trainingEnd.isAfter(now) && trainingEnd.isAfter(now.minusHours(3)) -> forSport(sport)
            now.hour in 4..10 -> MORNING
            now.hour >= 19 || now.hour < 4 -> EVENING
            now.dayOfWeek.value <= 5 && now.hour in 11..16 -> OFFICE
            else -> BACK
        }
    }
}

enum class Feel(val label: String, val change: Int) { EASY("zu leicht", 1), GOOD("passt", 0), HARD("zu viel", -1) }

/** Was sich die App zum Dehnen merkt. [extra]: Atemzüge mehr oder weniger je Übung eines Programms. */
data class StretchState(val voice: Boolean = true, val extra: Map<Program, Int> = emptyMap(), val own: List<Move> = emptyList(), val days: Map<LocalDate, Set<Program>> = emptyMap()) {
    fun moves(p: Program) = if (p == Program.OWN) own else p.moves
    fun breaths(p: Program, m: Move) = (m.breaths + (extra[p] ?: 0)).coerceIn(2, 8)
    fun feel(p: Program, f: Feel) = if (f.change == 0) this else copy(extra = extra + (p to ((extra[p] ?: 0) + f.change).coerceIn(-2, 3)))
    /** Übung dazu oder weg; die Reihenfolge bleibt die der Liste: erst im Stehen, dann am Boden. */
    fun toggle(m: Move) = copy(own = (if (m in own) own - m else own + m).sorted())
    fun did(p: Program, day: LocalDate) = copy(days = (days + (day to days[day].orEmpty() + p)).filterKeys { it.isAfter(day.minusDays(KEEP)) })
    /** Tage dieser Woche (ab Montag), an denen gedehnt wurde. */
    fun week(today: LocalDate) = today.minusDays(today.dayOfWeek.value - 1L).let { mon -> days.keys.count { !it.isBefore(mon) && !it.isAfter(today) } }
    fun minutes(p: Program) = (StretchPlan(this, p).total / 60_000.0).roundToInt()

    fun toJson(): String = JSONObject().put("voice", voice)
        .put("extra", JSONObject().also { o -> extra.forEach { (p, n) -> o.put(p.name, n) } })
        .put("own", JSONArray(own.map { it.name }))
        .put("days", JSONObject().also { o -> days.forEach { (d, l) -> o.put(d.toString(), JSONArray(l.map { it.name })) } }).toString()

    companion object {
        private const val KEEP = 120L
        private fun JSONArray?.names() = if (this == null) emptyList() else (0 until length()).map { optString(it) }

        fun fromJson(s: String): StretchState = runCatching {
            val o = JSONObject(s)
            val extra = o.optJSONObject("extra"); val days = o.optJSONObject("days")
            StretchState(
                o.optBoolean("voice", true),
                extra?.keys()?.asSequence()?.mapNotNull { k -> Program.of(k)?.let { it to extra.optInt(k) } }?.toMap().orEmpty(),
                o.optJSONArray("own").names().mapNotNull { n -> Move.entries.firstOrNull { it.name == n } }.distinct().sorted(),
                days?.keys()?.asSequence()?.mapNotNull { k -> runCatching { LocalDate.parse(k) }.getOrNull()?.let { d -> d to days.optJSONArray(k).names().mapNotNull { Program.of(it) }.toSet() } }?.toMap().orEmpty(),
            )
        }.getOrDefault(StretchState())

        /** Sicherung einlesen: Tage beider Seiten zählen, sonst gewinnt dieses Handy. */
        fun merge(here: StretchState, file: StretchState) = here.copy(
            extra = file.extra + here.extra, own = here.own.ifEmpty { file.own },
            days = (here.days.keys + file.days.keys).associateWith { here.days[it].orEmpty() + file.days[it].orEmpty() },
        )
    }
}

enum class StepKind { READY, SWITCH, BREATH }

/** Ein Abschnitt des Ablaufs. [side] ist 0 ohne Seiten, sonst 1 oder 2; [breath] zählt ab 1. */
class Step(val kind: StepKind, val move: Move, val index: Int, val side: Int, val breath: Int, val of: Int, val from: Long, val ms: Long) { val to get() = from + ms }

/** Der ganze Ablauf mit festen Zeiten: Vorbereiten, Atemzüge, Seitenwechsel. Nur Rechnen, damit er sich prüfen lässt. */
class StretchPlan(val moves: List<Move>, breaths: (Move) -> Int) {
    constructor(s: StretchState, p: Program) : this(s.moves(p), { s.breaths(p, it) })

    val steps: List<Step> = buildList {
        var t = 0L
        fun put(kind: StepKind, m: Move, i: Int, side: Int, breath: Int, of: Int, ms: Long) { add(Step(kind, m, i, side, breath, of, t, ms)); t += ms }
        moves.forEachIndexed { i, m ->
            val n = breaths(m)
            put(StepKind.READY, m, i, if (m.sides) 1 else 0, 0, n, READY)
            (if (m.sides) 1..2 else 0..0).forEach { side ->
                if (side == 2) put(StepKind.SWITCH, m, i, 2, 0, n, SWITCH)
                (1..n).forEach { put(StepKind.BREATH, m, i, side, it, n, IN + OUT) }
            }
        }
    }
    val total: Long = steps.lastOrNull()?.to ?: 0L

    fun at(ms: Long): Step? = steps.firstOrNull { ms < it.to }
    /** Beginn der nächsten Übung, am Ende das Ende. */
    fun next(ms: Long): Long = at(ms)?.let { now -> steps.firstOrNull { it.index > now.index }?.from } ?: total
    /** Beginn dieser Übung; kurz nach dem Anfang der der Übung davor. */
    fun back(ms: Long): Long {
        val now = at(ms) ?: steps.lastOrNull() ?: return 0
        val start = steps.first { it.index == now.index }.from
        return if (ms - start > 3000 || now.index == 0) start else steps.first { it.index == now.index - 1 }.from
    }

    companion object {
        const val IN = 4000L
        const val OUT = 6000L
        const val READY = 11_000L
        const val SWITCH = 5000L
    }
}

/** Was im Augenblick zu tun ist; ändert sich [key], kommt Ansage und Vibration. */
class Cue(val step: Step, ms: Long) {
    private val into = ms - step.from
    val inhale = step.kind == StepKind.BREATH && into < StretchPlan.IN
    /** Volle Sekunden bis zum nächsten Wechsel. */
    val seconds: Int = (((if (inhale) StretchPlan.IN else step.ms) - into + 999) / 1000).toInt()
    /** Wie weit das Atemrad offen ist, 0 bis 1. */
    val open: Float = if (step.kind != StepKind.BREATH) 0f else {
        val x = if (inhale) into / StretchPlan.IN.toDouble() else 1 - (into - StretchPlan.IN) / StretchPlan.OUT.toDouble()
        ((1 - kotlin.math.cos(x * Math.PI)) / 2).toFloat()
    }
    val key = "${step.from}$inhale"
    val word = when { step.kind == StepKind.READY -> "Mach dich bereit"; step.kind == StepKind.SWITCH -> "Seite wechseln"; inhale -> "Einatmen"; else -> "Ausatmen" }
    val hint = when { step.kind == StepKind.READY -> step.move.how; step.kind == StepKind.SWITCH -> "Dasselbe auf der anderen Seite"; inhale -> step.move.inhale; else -> step.move.exhale }
    val count = when {
        step.kind == StepKind.READY -> if (step.move.sides) "Zwei Seiten, je ${step.of} Atemzüge" else "${step.of} Atemzüge"
        step.side > 0 -> "Seite ${step.side} von 2, Atemzug ${step.breath.coerceAtLeast(1)} von ${step.of}"
        else -> "Atemzug ${step.breath} von ${step.of}"
    }
    /** Ansage; nur beim ersten Atemzug je Seite, danach reicht die Vibration. */
    val speech: String? = when {
        step.kind == StepKind.READY -> "${step.move.title}. ${step.move.how}"
        step.kind == StepKind.SWITCH -> "Seite wechseln."
        step.breath > 1 -> null
        else -> "$word."
    }
}

/**
 * Welches Bild der Figur gerade dran ist: erst hinein in die Übung ([enter] 0 bis 1), dann der Atem ([breath] 0 bis 1).
 * Die Bilder zeigen immer die erste Seite, für die zweite werden sie gespiegelt.
 */
data class Shot(val enter: Float, val breath: Float, val mirrored: Boolean, val alpha: Float) {
    companion object {
        /** Kurz stehen, dann in die Haltung gehen und sie bis zum Start zeigen. */
        private const val REST = 1500f
        private const val GO = 2600f
        private const val OUT = 2000f
        private const val FADE = 350f

        fun of(step: Step, ms: Long): Shot {
            val t = (ms - step.from).toFloat()
            fun part(from: Float, len: Float) = ((t - from) / len).coerceIn(0f, 1f)
            return when (step.kind) {
                StepKind.READY -> Shot(part(REST, GO), 0f, false, .4f + .6f * part(0f, FADE)) // nie ganz weg, auch in der Pause
                StepKind.SWITCH -> if (t < OUT + FADE) Shot(1 - part(0f, OUT), 0f, false, 1 - part(OUT, FADE)) else Shot(part(OUT + 2 * FADE, 2200f), 0f, true, part(OUT + FADE, FADE))
                StepKind.BREATH -> {
                    val open = Cue(step, ms).open
                    // Schultern kreisen einmal herum, statt denselben Weg zurückzugehen
                    val round = step.move == Move.SHOULDERS && t >= StretchPlan.IN
                    Shot(1f, when { step.move != Move.SHOULDERS -> open; round -> 1 - open / 2; else -> open / 2 }, step.side == 2, 1f)
                }
            }
        }
    }
}
