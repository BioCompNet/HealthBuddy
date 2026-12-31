package de.healthbuddy.app.trainer

import de.healthbuddy.app.analysis.Feel
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class Pain(val label: String) { NO("nein"), LITTLE("ein wenig"), YES("ja") }

/** „Wie viel vom Plan?“ */
enum class Part(val label: String) { ALL("alles"), MOST("fast alles"), LESS("weniger") }

/** Ein Lauf mit dem Handy. [ran]: gelaufene Millisekunden; [enough]: genug davon, dass die Einheit zählt. */
data class RunLog(val start: Long, val goal: RunGoal, val step: Int, val ran: Long, val enough: Boolean, val feel: Feel? = null, val pain: Pain? = null, val easy: Boolean = false) {
    val date: LocalDate get() = dayOf(start)
}

data class SwimLog(val start: Long, val goal: SwimGoal, val step: Int, val meters: Int, val extra: Boolean = false, val part: Part = Part.ALL, val feel: Feel? = null) {
    val date: LocalDate get() = dayOf(start)
}

private fun dayOf(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()

/** Wo man im Plan steht. [done]: Einheiten auf dieser Stufe; [why]: warum gerade diese Stufe, für den Menschen. */
data class Place(val step: Int, val done: Int, val why: String, val extra: Boolean = false)

/** Alles, was sich die Trainer merken. Der Stand wird aus den Einheiten gerechnet, deshalb darf man Antworten auch später ändern. */
data class TrainerState(
    val run: RunGoal? = null, val runStart: Int = 0, val runFrom: Long = 0, val runWeek: Int = 2, val runs: List<RunLog> = emptyList(),
    /** Seitdem tut nichts mehr weh. */
    val healed: Long = 0,
    val swim: SwimGoal? = null, val swimLevel: SwimLevel = SwimLevel.MIDDLE, val swimFrom: Long = 0, val swimWeek: Int = 1, val swims: List<SwimLog> = emptyList(),
    val pool: Int = 25, val voice: Boolean = true,
    /** Tage, die man sich freihält: Dort plant der Trainer nichts. */
    val off: Set<LocalDate> = emptySet(),
) {
    /** Einen Tag freihalten oder wieder freigeben; Vergangenes fällt weg. */
    fun keepFree(day: LocalDate, free: Boolean, today: LocalDate) = copy(off = (if (free) off + day else off - day).filter { it >= today }.toSet())

    // ---- Laufen ----
    /** Beim letzten Lauf tat etwas weh, und man hat noch nicht gesagt, dass es wieder gut ist. */
    val hurt: Boolean get() = runs.lastOrNull()?.let { it.pain == Pain.YES && healed <= it.start } == true
    private val course get() = runs.filter { it.goal == run && it.start >= runFrom }

    /**
     * Regeln, keine KI: leicht = eine Stufe weiter (nie zweimal hintereinander früher als geplant), gut = nach allen Läufen der Woche weiter,
     * hart = noch einmal, zweimal hart oder Schmerz = eine Stufe leichter, lange Pause = leichter wieder einsteigen.
     */
    fun runPlace(today: LocalDate): Place {
        val goal = run ?: return Place(0, 0, "")
        var step = runStart; var done = 0; var early = false; var hard = 0; var why = "Dein Einstieg. Ruhig anfangen ist der sicherste Weg."
        course.forEach { l ->
            if (l.step != step) { step = l.step; done = 0; hard = 0 }
            fun down(n: Int, text: String) { step = (step - n).coerceAtLeast(0); done = 0; hard = 0; early = false; why = text }
            when {
                l.pain == Pain.YES || l.pain == Pain.LITTLE -> down(1, "Eine Stufe leichter, weil etwas weh getan hat.")
                !l.enough -> why = "Der letzte Lauf war kürzer als geplant. Deshalb kommt er noch einmal."
                l.feel == Feel.HARD -> if (++hard >= 2) down(1, "Zweimal hart: eine Stufe leichter, dann geht es wieder aufwärts.") else { done = 0; early = false; why = "Es war hart. Dieselbe Stufe noch einmal, ohne Zeitdruck." }
                else -> {
                    hard = 0; done++
                    val jump = l.feel == Feel.EASY && !early && done < runWeek
                    if (jump || done >= runWeek) { step++; done = 0; early = jump; why = if (jump) "Eine Stufe weiter, weil es leicht war." else "Eine Stufe weiter, die Woche ist geschafft." }
                    else why = "Noch einmal gleich, dann geht es eine Stufe weiter."
                }
            }
        }
        course.lastOrNull()?.takeIf { step < goal.steps.size }?.let { l ->
            val back = easier(ChronoUnit.DAYS.between(l.date, today)).coerceAtMost(step)
            if (back > 0) return Place(step - back, 0, "Nach der Pause ${if (back == 1) "eine Stufe" else "$back Stufen"} leichter. Nichts ist verloren.")
        }
        return Place(step, done, why)
    }
    /** Das Ziel ist erreicht: alle Stufen geschafft. */
    fun runDone(today: LocalDate) = run?.let { runPlace(today).step >= it.steps.size } == true
    /** Der nächste Lauf und die danach, wenn alles gut läuft. */
    fun runAhead(today: LocalDate, count: Int): List<RunStep> {
        val goal = run ?: return emptyList(); val p = runPlace(today); var step = p.step; var done = p.done
        return List(count) { runStep(goal, step, done).also { if (++done >= runWeek) { done = 0; step++ } } }
    }
    private fun runStep(goal: RunGoal, step: Int, done: Int): RunStep {
        val s = step.coerceAtMost(goal.steps.size - 1)
        return if (goal == RunGoal.FASTER && done == 1) RunGoal.easy(s) else goal.steps[s]
    }
    fun nextRun(today: LocalDate): RunStep = runAhead(today, 1).firstOrNull() ?: RunGoal.START.steps[0]

    /** Dieselbe Einheit nicht zweimal: Eine neuere Fassung ersetzt die alte. */
    fun ran(l: RunLog) = copy(runs = (runs.filter { it.start != l.start } + l).sortedBy { it.start }.takeLast(KEEP))
    fun startRun(goal: RunGoal, level: RunLevel, now: Long) = copy(run = goal, runStart = if (goal == RunGoal.FASTER) 0 else level.step.coerceAtMost(goal.steps.size - 1), runFrom = now)

    // ---- Schwimmen ----
    fun swimPlace(today: LocalDate): Place {
        val goal = swim ?: return Place(0, 0, "")
        var step = 0; var extra = false; var why = "Dein Einstieg, passend zu dem, was du jetzt schwimmst."
        val l = swims.filter { it.goal == swim && it.start >= swimFrom }
        l.forEach { x ->
            step = x.step
            if (x.part == Part.LESS) { extra = false; why = "Das letzte Mal war kürzer. Dieselbe Einheit noch einmal." }
            else if (x.feel == Feel.HARD) { extra = false; why = "Es war hart. Dieselbe Einheit noch einmal, mit mehr Ruhe." }
            else { step++; extra = x.feel == Feel.EASY && x.part == Part.ALL; why = if (extra) "Ein Stück mehr, weil es leicht war." else "Die nächste Stufe, weil es gepasst hat." }
        }
        l.lastOrNull()?.takeIf { step < goal.size }?.let { x ->
            val back = easier(ChronoUnit.DAYS.between(x.date, today) - 3).coerceAtMost(step)
            if (back > 0) return Place(step - back, 0, "Nach der Pause ${if (back == 1) "eine Stufe" else "$back Stufen"} leichter. Nichts ist verloren.")
        }
        return Place(step, 0, why, extra && step < goal.size)
    }
    fun swimDone(today: LocalDate) = swim?.let { swimPlace(today).step >= it.size } == true
    fun swimAhead(today: LocalDate, count: Int): List<SwimPlan> {
        val goal = swim ?: return emptyList(); val p = swimPlace(today); val n = swims.count { it.goal == goal && it.start >= swimFrom }
        return List(count) { i -> SwimPlan(goal, (p.step + i).coerceAtMost(goal.size - 1), swimLevel, i == 0 && p.extra, Drill.entries[(n + i + 2) % Drill.entries.size]) }
    }
    fun nextSwim(today: LocalDate): SwimPlan = swimAhead(today, 1).firstOrNull() ?: SwimPlan(SwimGoal.KM1, 0, swimLevel, false, Drill.CATCH_UP)
    fun swam(l: SwimLog) = copy(swims = (swims.filter { it.start != l.start } + l).sortedBy { it.start }.takeLast(KEEP))

    fun toJson(): String = JSONObject().apply {
        run?.let { put("run", it.name) }; put("rs", runStart).put("rf", runFrom).put("rw", runWeek).put("heal", healed)
        swim?.let { put("swim", it.name) }; put("sl", swimLevel.name).put("sf", swimFrom).put("sw", swimWeek).put("off", JSONArray(off.map { it.toString() })).put("pool", pool).put("voice", voice)
        put("runs", JSONArray(runs.map { l -> JSONObject().put("t", l.start).put("g", l.goal.name).put("s", l.step).put("r", l.ran).put("ok", l.enough).put("e", l.easy).apply { l.feel?.let { put("f", it.name) }; l.pain?.let { put("p", it.name) } } }))
        put("swims", JSONArray(swims.map { l -> JSONObject().put("t", l.start).put("g", l.goal.name).put("s", l.step).put("m", l.meters).put("x", l.extra).put("p", l.part.name).apply { l.feel?.let { put("f", it.name) } } }))
    }.toString()

    companion object {
        private const val KEEP = 300

        /** Um wie viele Stufen es nach so vielen Tagen ohne Training leichter wird. */
        internal fun easier(days: Long): Int = when { days < 11 -> 0; days < 22 -> 1; days < 43 -> 2; else -> 4 }

        private inline fun <reified E : Enum<E>> of(s: String?): E? = enumValues<E>().firstOrNull { it.name == s }
        private fun <T> JSONArray?.each(f: (JSONObject) -> T?): List<T> = if (this == null) emptyList() else (0 until length()).mapNotNull { i -> optJSONObject(i)?.let(f) }

        fun fromJson(s: String): TrainerState = runCatching {
            val o = JSONObject(s)
            TrainerState(
                of<RunGoal>(o.optString("run")), o.optInt("rs"), o.optLong("rf"), o.optInt("rw", 2).coerceIn(2, 3),
                o.optJSONArray("runs").each { l -> RunLog(l.optLong("t"), of<RunGoal>(l.optString("g")) ?: return@each null, l.optInt("s"), l.optLong("r"), l.optBoolean("ok"), of<Feel>(l.optString("f")), of<Pain>(l.optString("p")), l.optBoolean("e")) }.sortedBy { it.start },
                o.optLong("heal"),
                of<SwimGoal>(o.optString("swim")), of<SwimLevel>(o.optString("sl")) ?: SwimLevel.MIDDLE, o.optLong("sf"), o.optInt("sw", 1).coerceIn(1, 2),
                o.optJSONArray("swims").each { l -> SwimLog(l.optLong("t"), of<SwimGoal>(l.optString("g")) ?: return@each null, l.optInt("s"), l.optInt("m"), l.optBoolean("x"), of<Part>(l.optString("p")) ?: Part.ALL, of<Feel>(l.optString("f"))) }.sortedBy { it.start },
                if (o.optInt("pool", 25) == 50) 50 else 25, o.optBoolean("voice", true),
                o.optJSONArray("off")?.let { a -> (0 until a.length()).mapNotNull { i -> runCatching { LocalDate.parse(a.optString(i)) }.getOrNull() } }.orEmpty().toSet(),
            )
        }.getOrDefault(TrainerState())

        /** Sicherung einlesen: Einheiten beider Seiten zählen, bei den Zielen gewinnt dieses Handy. */
        fun merge(here: TrainerState, file: TrainerState): TrainerState {
            val r = if (here.run != null) here else file; val w = if (here.swim != null) here else file
            val base = if (here.run == null && here.swim == null) file else here
            return TrainerState(
                r.run, r.runStart, r.runFrom, r.runWeek, (file.runs + here.runs).associateBy { it.start }.values.sortedBy { it.start }.takeLast(KEEP), maxOf(here.healed, file.healed),
                w.swim, w.swimLevel, w.swimFrom, w.swimWeek, (file.swims + here.swims).associateBy { it.start }.values.sortedBy { it.start }.takeLast(KEEP), base.pool, base.voice, here.off + file.off,
            )
        }
    }
}
