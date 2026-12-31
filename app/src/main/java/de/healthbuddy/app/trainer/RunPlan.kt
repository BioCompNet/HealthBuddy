package de.healthbuddy.app.trainer

import kotlin.math.ceil

/** Was gerade zu tun ist. [run]: zählt als Laufzeit. */
enum class Pace(val word: String, val doing: String, val run: Boolean) {
    WALK("Gehen", "gehen", false), RUN("Laufen", "laufen", true), JOG("Locker traben", "locker traben", true), FAST("Zügig laufen", "zügig laufen", true),
}

/** Ein Abschnitt des Laufs. [n] von [of]: der wievielte Lauf; 0 beim Ein- und Ausgehen und in den Pausen. */
class Leg(val pace: Pace, val index: Int, val n: Int, val of: Int, val from: Long, val ms: Long) { val to get() = from + ms }

/** Eine Stufe: [reps]-mal [work] Sekunden, dazwischen [rest] Sekunden. [warm]: Minuten davor und danach. */
data class RunStep(val reps: Int, val work: Int, val rest: Int, val pace: Pace = Pace.RUN, val between: Pace = Pace.WALK, val warm: Int = 5, val warmPace: Pace = Pace.WALK) {
    /** Reine Laufzeit der Stufe ohne Ein- und Ausgehen, in Minuten. */
    val minutes: Double get() = reps * work / 60.0
    /** „6 × 2 min“ oder „30 min“ */
    val size: String get() = if (reps == 1) "${dur(work)}" else "$reps × ${dur(work)}"
    /** „6-mal 2 Minuten laufen“ */
    val text: String get() = if (reps == 1) "${long(work)} am Stück" else "$reps-mal ${long(work)} ${pace.doing}"

    companion object {
        fun dur(sec: Int) = if (sec % 60 == 0) "${sec / 60} min" else "${sec / 60}:%02d min".format(sec % 60)
        /** Zum Vorlesen und für Sätze: „anderthalb Minuten“ */
        fun long(sec: Int) = when { sec == 60 -> "1 Minute"; sec == 90 -> "1½ Minuten"; sec < 60 -> "$sec Sekunden"; sec % 60 == 0 -> "${sec / 60} Minuten"; else -> "${sec / 60} Minuten ${sec % 60}" }
        fun spoken(sec: Int) = when (sec) { 60 -> "eine Minute"; 90 -> "anderthalb Minuten"; 120 -> "zwei Minuten"; 180 -> "drei Minuten"; else -> long(sec) }
    }
}

enum class RunGoal(val title: String, val short: String, val sub: String) {
    START("30 min am Stück laufen", "30 min", "Vom Gehen zum Laufen, 12 Wochen"),
    KM5("5 km schaffen", "5 km", "Baut auf den 30 Minuten auf"),
    FASTER("Fitter und schneller", "schneller", "Wenn du schon länger läufst");

    val steps: List<RunStep> get() = when (this) { START -> BASE; KM5 -> BASE + LONGER; FASTER -> TEMPO }

    companion object {
        /** Vom Gehen zum Laufen: Die Laufzeit wächst von Stufe zu Stufe, in Woche 1 sind es zusammen etwa 2 km. */
        private val BASE = listOf(8 to 60 to 90, 6 to 90 to 120, 6 to 120 to 120, 5 to 180 to 120, 4 to 240 to 120, 4 to 300 to 120, 3 to 420 to 120, 3 to 480 to 120, 2 to 720 to 120, 2 to 780 to 120, 1 to 1620 to 0, 1 to 1800 to 0)
            .map { (a, rest) -> RunStep(a.first, a.second, rest) }
        private val LONGER = listOf(33, 36, 39, 42).map { RunStep(1, it * 60, 0) }
        private val TEMPO = listOf(6 to 60, 8 to 60, 5 to 120, 6 to 120, 4 to 180, 5 to 180, 4 to 240, 5 to 240)
            .map { (n, s) -> RunStep(n, s, if (s <= 60) 120 else s.coerceAtMost(150), Pace.FAST, Pace.JOG, 8, Pace.JOG) }
        /** Der ruhige zweite Lauf der Woche beim Ziel „schneller“. */
        fun easy(step: Int) = RunStep(1, (25 + step) * 60, 0)
    }
}

/** Wo man anfängt. */
enum class RunLevel(val label: String, val step: Int) { NEW("ganz neu", 0), SOME("ein paar Minuten", 3), HALF("schon 30 Minuten", 11) }

/** Der ganze Lauf mit festen Zeiten. Nur Rechnen, damit er sich prüfen lässt. */
class RunPlan(val step: RunStep) {
    val legs: List<Leg> = buildList {
        var t = 0L; var i = 0
        fun put(p: Pace, n: Int, sec: Int) { if (sec > 0) { add(Leg(p, i++, n, step.reps, t, sec * 1000L)); t += sec * 1000L } }
        put(step.warmPace, 0, step.warm * 60)
        repeat(step.reps) { r -> put(step.pace, r + 1, step.work); if (r < step.reps - 1) put(step.between, 0, step.rest) }
        put(Pace.WALK, 0, 5 * 60)
    }
    val total: Long = legs.last().to
    val minutes: Int get() = ceil(total / 60_000.0).toInt()
    fun sum(run: Boolean): Int = (legs.filter { it.pace.run == run }.sumOf { it.ms } / 60_000.0).let { Math.round(it).toInt() }

    fun at(ms: Long): Leg? = legs.firstOrNull { ms < it.to }
    fun next(ms: Long): Long = at(ms)?.to ?: total
    /** Beginn des Abschnitts; kurz nach dem Anfang der davor. */
    fun back(ms: Long): Long { val l = at(ms) ?: return legs.last().from; return if (ms - l.from > 4000 || l.index == 0) l.from else legs[l.index - 1].from }

    /** Überschrift unterwegs: „Lauf 4 von 6“. */
    fun title(l: Leg): String = when {
        l.index == 0 -> "Warm werden"
        l.index == legs.lastIndex -> "Ausklingen"
        l.n > 0 && l.of > 1 -> "Lauf ${l.n} von ${l.of}"
        l.n > 0 -> "Dein Lauf"
        else -> "Pause nach Lauf ${legs[l.index - 1].n}"
    }
    fun hint(l: Leg): String = when {
        l.index == 0 -> if (l.pace == Pace.WALK) "Zügig gehen, die Arme schwingen mit." else "Ganz locker lostraben."
        l.index == legs.lastIndex -> "Langsam ausgehen, der Puls kommt runter."
        l.pace == Pace.WALK -> "Weitergehen und durchatmen."
        l.pace == Pace.JOG -> "Locker traben, bis der Atem ruhiger wird."
        l.pace == Pace.FAST -> "Zügig, aber sauber. Kein Sprint."
        else -> "Ganz locker. Kannst du noch reden?"
    }
    fun then(l: Leg): String = legs.getOrNull(l.index + 1)?.let { "dann ${RunStep.dur((it.ms / 1000).toInt())} ${it.pace.doing}" } ?: "dann bist du fertig"

    /** Ansage beim Beginn eines Abschnitts. */
    fun speech(l: Leg): String {
        val time = RunStep.spoken((l.ms / 1000).toInt()).replaceFirstChar { it.uppercase() }
        return when {
            l.index == 0 -> "Los geht es. $time ${l.pace.doing}, zum Warmwerden."
            l.index == legs.lastIndex -> "Geschafft, das war dein letzter Lauf. $time ausgehen."
            l.n > 0 -> (if (l.of > 1) "Lauf ${l.n} von ${l.of}. " else "") + "$time ${l.pace.doing}." + if (l.n == 1 && l.pace == Pace.RUN) " So langsam, dass du noch reden kannst." else if (l.n == l.of && l.of > 1) " Der letzte." else ""
            else -> "$time ${l.pace.doing}."
        }
    }
    /** Ansagen mitten in langen Läufen: Hälfte und letzte Minute. */
    fun extra(before: Long, now: Long): String? {
        val l = at(now) ?: return null
        if (l.n == 0 || now - before !in 1..3000 || before < l.from) return null
        fun passed(t: Long) = before < t && now >= t
        return when {
            l.ms >= 300_000 && passed(l.to - 60_000) -> "Noch eine Minute."
            l.ms >= 600_000 && passed(l.from + l.ms / 2) -> "Die Hälfte ist geschafft."
            else -> null
        }
    }
}

/**
 * Die Uhr des Laufs. Zeiten in Millisekunden aus einer Uhr, die auch bei ausgeschaltetem Bildschirm weiterzählt.
 * [ran]: wirklich gelaufene Zeit, ohne Übersprungenes und Pausen; [active] mit dem Gehen dazwischen.
 */
data class RunClock(val plan: RunPlan, val ms: Long = 0, val at: Long, val on: Boolean = true, val ran: Long = 0, val active: Long = 0) {
    val over get() = ms >= plan.total
    /** Bis [now] weiterzählen, über alle Abschnitte hinweg. */
    fun tick(now: Long): RunClock {
        if (!on || over) return copy(at = now)
        val to = (ms + (now - at).coerceAtLeast(0)).coerceAtMost(plan.total)
        val run = plan.legs.filter { it.pace.run }.sumOf { (minOf(to, it.to) - maxOf(ms, it.from)).coerceAtLeast(0) }
        return copy(ms = to, at = now, ran = ran + run, active = active + to - ms)
    }
    fun pause(now: Long) = tick(now).copy(on = false)
    fun resume(now: Long) = copy(at = now, on = true)
    fun skip(now: Long) = tick(now).let { it.copy(ms = plan.next(it.ms)) }
    fun back(now: Long) = tick(now).let { it.copy(ms = plan.back(it.ms)) }
    /** Mindestens vier Fünftel der Laufzeit geschafft: Die Einheit zählt. */
    val enough: Boolean get() = ran * 5 >= plan.legs.filter { it.pace.run }.sumOf { it.ms } * 4
}
