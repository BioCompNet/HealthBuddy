package de.healthbuddy.app.gym

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/** Was bei einer Übung gezählt wird: Gewicht und Wiederholungen, nur Wiederholungen oder Sekunden. */
enum class Count { KG, REPS, TIME }

/**
 * Eine Kraftübung. [goal]: Wiederholungen oder Sekunden je Satz, [first]: Gewicht, bei dem das Rad beim ersten Mal steht.
 * [egym]: Nummer des Geräts im EGYM-Zirkel.
 */
enum class Lift(val title: String, val muscle: String, val how: String, val egym: String? = null, val count: Count = Count.KG, val goal: Int = 10, val first: Double = 20.0) {
    LEG_PRESS("Beinpresse", "Oberschenkel und Po", "Füße hüftbreit auf die Platte. Drück sie weg und lass die Knie am Ende leicht gebeugt.", "M9", first = 40.0),
    SQUAT("Kniebeuge", "Oberschenkel und Po", "Füße schulterbreit, Rücken gerade. Setz dich nach hinten und unten, die Knie zeigen zu den Zehen.", "M20"),
    LEG_EXTENSION("Beinstrecker", "Oberschenkel vorn", "Knie an der Kante, Polster über dem Fuß. Streck die Beine und lass sie langsam wieder ab.", "M1"),
    LEG_CURL("Beinbeuger", "Oberschenkel hinten", "Zieh das Polster nach unten und hinten. Das Becken bleibt fest im Sitz.", "M4"),
    ABDUCTOR("Abduktor", "Po, außen", "Drück die Knie langsam auseinander und führ sie gebremst zurück.", "M10"),
    ADDUCTOR("Adduktor", "Oberschenkel innen", "Drück die Knie langsam zusammen und lass sie gebremst wieder auf.", "M11"),
    GLUTE("Gluteus", "Po", "Drück ein Bein nach hinten, ohne ins Hohlkreuz zu gehen. Dann die andere Seite.", "M8"),
    HIP_THRUST("Hip Thrust", "Po", "Schulterblätter aufs Polster, Füße fest. Heb die Hüfte, bis Rumpf und Oberschenkel eine Linie sind.", "M19", first = 30.0),
    CALF("Wadenheben", "Waden", "Geh langsam auf die Zehenspitzen und lass die Fersen wieder sinken.", "M16", goal = 12),
    CHEST_PRESS("Brustpresse", "Brust und Arme hinten", "Schulterblätter an die Lehne. Drück die Griffe nach vorn, die Ellbogen bleiben leicht gebeugt.", "M5"),
    BUTTERFLY("Butterfly", "Brust", "Führ die Griffe vor der Brust zusammen, die Schultern bleiben unten.", "M13", first = 15.0),
    PUSH_UP("Liegestütz", "Brust und Arme hinten", "Körper wie ein Brett. Geh so tief, wie es sauber klappt, gern auch auf den Knien.", count = Count.REPS),
    ROW("Rudern", "Oberer Rücken", "Brust raus. Zieh die Griffe zum Bauch und die Schulterblätter zusammen.", "M6", goal = 12),
    LAT_PULL("Latzug", "Breiter Rücken", "Zieh die Stange bis zum Kinn und lass sie gebremst nach oben.", "M7"),
    REVERSE_FLY("Butterfly Reverse", "Schulter hinten", "Führ die Arme nach außen und hinten, die Schultern bleiben unten.", "M14", goal = 12, first = 10.0),
    SHOULDER_PRESS("Schulterdrücken", "Schultern", "Drück die Griffe nach oben, ohne ins Hohlkreuz zu gehen.", "M17", first = 10.0),
    BICEPS("Bizeps", "Oberarm vorn", "Beug die Arme, die Ellbogen bleiben an ihrem Platz.", "M15", first = 10.0),
    TRICEPS("Trizeps", "Oberarm hinten", "Streck die Arme gegen den Widerstand, die Ellbogen bleiben an ihrem Platz.", "M18", first = 10.0),
    ABS("Bauchtrainer", "Bauch", "Roll den Oberkörper nach vorn ein, der Zug kommt aus dem Bauch.", "M2", goal = 12, first = 15.0),
    BACK("Rückentrainer", "Unterer Rücken", "Drück den Oberkörper langsam nach hinten, bis du aufrecht sitzt.", "M3", goal = 12),
    ROTATION("Rotator", "Seitlicher Bauch", "Dreh dich langsam zur Seite und gebremst zurück. Dann die andere Seite.", "M12", goal = 12, first = 15.0),
    PLANK("Unterarmstütz", "Rumpf", "Unterarme auf den Boden, Körper wie ein Brett. Atme ruhig weiter.", count = Count.TIME, goal = 30);
}

enum class GymPlan(val label: String, val title: String, val lifts: List<Lift>) {
    A("Plan A", "Ganzkörper A", listOf(Lift.LEG_PRESS, Lift.CHEST_PRESS, Lift.ROW, Lift.SHOULDER_PRESS, Lift.PLANK)),
    B("Plan B", "Ganzkörper B", listOf(Lift.SQUAT, Lift.LAT_PULL, Lift.BUTTERFLY, Lift.LEG_CURL, Lift.ABS)),
    EGYM("EGYM", "EGYM-Zirkel", listOf(Lift.LEG_PRESS, Lift.CHEST_PRESS, Lift.ROW, Lift.LEG_EXTENSION, Lift.LAT_PULL, Lift.ABS)),
    /** Ohne Plan: Man wählt vor jeder Übung selbst. */
    FREE("Frei", "Ohne Plan", emptyList()),
    OWN("Eigener", "Dein Plan", emptyList());

    /** Im Zirkel geht es nach jedem Satz ans nächste Gerät, sonst erst nach allen Sätzen. */
    val circuit get() = this == EGYM
    val rounds get() = if (circuit) 2 else 3
    /** EGYM-Geräte stellen in ganzen Kilo, Gewichtsblöcke in Schritten. */
    val step get() = if (circuit) 1.0 else 2.5
    /** Was zur Auswahl steht. */
    val choice get() = Lift.entries.filter { !circuit || it.egym != null }

    companion object { fun of(key: String?) = entries.firstOrNull { it.name == key } }
}

/** Ein geschaffter Satz: Gewicht (0 ohne) und Wiederholungen oder Sekunden. */
data class SetDone(val lift: Lift, val kg: Double, val n: Int) {
    val moved get() = if (lift.count == Count.KG) kg * n else 0.0
}

/** Ein ganzes Training. Zeiten in Millisekunden. */
data class GymSession(val start: Long, val end: Long, val plan: GymPlan, val sets: List<SetDone>) {
    val date: LocalDate get() = Instant.ofEpochMilli(start).atZone(ZoneId.systemDefault()).toLocalDate()
    val minutes get() = ((end - start) / 60_000.0).roundToInt().coerceAtLeast(1)
    val moved get() = sets.sumOf { it.moved }
    fun of(l: Lift) = sets.filter { it.lift == l }
}

/** Das laufende Training. Es wird nach jedem Satz gespeichert, damit nichts verloren geht, wenn das Handy die App schließt. */
data class GymRun(val plan: GymPlan, val start: Long, val lifts: List<Lift>, val at: Int = 0, val sets: List<SetDone> = emptyList(), /** Ende der Pause, 0 = keine. */ val rest: Long = 0, /** Letzter Satz. */ val last: Long = start) {
    /** Die Übung, die gerade dran ist; null, solange im freien Training noch keine gewählt ist. */
    val now get() = lifts.getOrNull(at)
    val lift get() = lifts[at]
    fun done(l: Lift) = sets.count { it.lift == l }
    fun full(l: Lift) = done(l) >= plan.rounds
    /** Nummer des Satzes, der gerade dran ist. */
    val round get() = done(lift) + 1
    val complete get() = lifts.isNotEmpty() && lifts.all { full(it) }
    val total get() = lifts.size * plan.rounds
    /** Lange nichts eingetragen: Dann ist das Training vorbei, auch wenn niemand „Fertig“ gesagt hat. */
    fun stale(now: Long) = now - last > STALE

    /** Wer nach dieser Übung drankommt; null, wenn alles geschafft ist. */
    fun next(): Int? {
        val order = lifts.indices.map { (at + it) % lifts.size }
        if (!plan.circuit) return order.firstOrNull { !full(lifts[it]) }
        // im Zirkel: erst alle Geräte der Runde, dann die nächste
        return order.drop(1).plus(order.take(1)).filter { !full(lifts[it]) }.minByOrNull { done(lifts[it]) }
    }

    fun add(kg: Double, n: Int, now: Long, restMs: Long): GymRun {
        val r = copy(sets = sets + SetDone(lift, kg, n), last = now)
        val to = r.next()
        return r.copy(at = to ?: at, rest = if (to == null || plan.circuit) 0 else now + restMs)
    }
    /** Letzten Satz zurücknehmen und noch einmal eintragen. */
    fun undo(): GymRun = if (sets.isEmpty()) this else copy(sets = sets.dropLast(1), at = lifts.indexOf(sets.last().lift).coerceAtLeast(0), rest = 0)
    /** Zu dieser Übung wechseln; ist sie noch nicht dabei, kommt sie dazu. */
    fun go(l: Lift): GymRun { val all = if (l in lifts) lifts else lifts + l; return copy(lifts = all, at = all.indexOf(l), rest = 0) }
    fun session() = GymSession(start, maxOf(last, start + 60_000), plan, sets)

    companion object { const val STALE = 3 * 3600_000L }
}

/** Alles, was sich die App zum Gym merkt. [lists]: geänderte Pläne, [tests]: Maximalkraft aus den EGYM-Krafttests. */
data class GymState(val sound: Boolean = true, val rest: Int = 90, val lists: Map<GymPlan, List<Lift>> = emptyMap(), val sessions: List<GymSession> = emptyList(), val run: GymRun? = null, val tests: List<StrengthTest> = emptyList()) {
    fun lifts(p: GymPlan) = lists[p] ?: p.lifts
    fun toggle(p: GymPlan, l: Lift): GymState { val now = lifts(p); return copy(lists = lists + (p to if (l in now) now - l else now + l)) }
    fun move(p: GymPlan, l: Lift): GymState { val now = lifts(p); val i = now.indexOf(l); return if (i < 1) this else copy(lists = lists + (p to now.toMutableList().apply { removeAt(i); add(i - 1, l) })) }
    fun reset(p: GymPlan) = copy(lists = lists - p)
    fun minutes(p: GymPlan) = (lifts(p).size * p.rounds * (if (p.circuit) 100 else 45 + rest) / 60.0 + 5).roundToInt()
    fun lastOf(p: GymPlan) = sessions.lastOrNull { it.plan == p }

    /** Der Plan, der länger nicht dran war; wer im Zirkel trainiert, bleibt dabei. */
    fun suggest(): GymPlan = when (sessions.lastOrNull()?.plan) { null -> GymPlan.A; GymPlan.A -> GymPlan.B; GymPlan.B -> GymPlan.A; else -> sessions.last().plan }.let { if (lifts(it).isEmpty()) GymPlan.A else it }

    /** Trainings mit dieser Übung, älteste zuerst. EGYM-Gewichte zählen getrennt: 40 kg sind dort etwas anderes. */
    fun history(l: Lift, egym: Boolean) = sessions.filter { it.plan.circuit == egym && it.sets.any { s -> s.lift == l } }
    fun before(l: Lift, egym: Boolean): List<SetDone> = history(l, egym).lastOrNull()?.of(l).orEmpty()

    /** Womit das Rad anfängt: letzter Satz von heute, sonst letztes Mal. */
    fun preset(r: GymRun, l: Lift = r.lift): SetDone = r.sets.lastOrNull { it.lift == l } ?: before(l, r.plan.circuit).let { b -> b.maxByOrNull { it.kg }?.copy(n = if (l.count == Count.KG && !r.plan.circuit) l.goal else b.maxOf { it.n }) } ?: SetDone(l, if (l.count == Count.KG) l.first else 0.0, l.goal)

    /** Neues Gewicht zum Ausprobieren: letztes Mal in allen Sätzen mindestens zwei Wiederholungen mehr als nötig. */
    fun raise(l: Lift, p: GymPlan): Double? {
        val b = before(l, p.circuit); if (l.count != Count.KG || b.size < p.rounds) return null
        val kg = b.minOf { it.kg }
        return if (b.all { it.n >= l.goal + 2 } && kg > 0) kg + p.step else null
    }

    fun begin(p: GymPlan, now: Long) = copy(run = GymRun(p, now, lifts(p)))
    fun finish(): GymState = run?.takeIf { it.sets.isNotEmpty() }?.let { r -> copy(run = null, sessions = (sessions + r.session()).sortedBy { it.start }.takeLast(KEEP)) } ?: copy(run = null)

    fun toJson(): String = JSONObject().put("sound", sound).put("rest", rest)
        .put("lists", JSONObject().also { o -> lists.forEach { (p, l) -> o.put(p.name, JSONArray(l.map { it.name })) } })
        .put("sessions", JSONArray(sessions.map { JSONObject().put("s", it.start).put("e", it.end).put("p", it.plan.name).put("l", sets(it.sets)) }))
        .put("tests", JSONArray(tests.map { JSONArray().put(it.day.toString()).put(it.lift.name).put(it.kg) }))
        .also { o -> run?.let { r -> o.put("run", JSONObject().put("p", r.plan.name).put("s", r.start).put("x", JSONArray(r.lifts.map { it.name })).put("at", r.at).put("l", sets(r.sets)).put("r", r.rest).put("e", r.last)) } }.toString()

    companion object {
        private const val KEEP = 600
        private fun sets(l: List<SetDone>) = JSONArray(l.map { JSONArray().put(it.lift.name).put(it.kg).put(it.n) })
        private fun lift(name: String) = Lift.entries.firstOrNull { it.name == name }
        private fun lifts(a: JSONArray?) = if (a == null) emptyList() else (0 until a.length()).mapNotNull { lift(a.optString(it)) }.distinct()
        private fun sets(a: JSONArray?) = if (a == null) emptyList() else (0 until a.length()).mapNotNull { i ->
            a.optJSONArray(i)?.let { s -> lift(s.optString(0))?.let { l -> SetDone(l, s.optDouble(1, 0.0), s.optInt(2)) } }
        }

        fun fromJson(s: String): GymState = runCatching {
            val o = JSONObject(s); val lists = o.optJSONObject("lists"); val all = o.optJSONArray("sessions")
            GymState(
                o.optBoolean("sound", true), o.optInt("rest", 90).coerceIn(15, 600),
                lists?.keys()?.asSequence()?.mapNotNull { k -> GymPlan.of(k)?.let { it to lifts(lists.optJSONArray(k)) } }?.toMap().orEmpty(),
                if (all == null) emptyList() else (0 until all.length()).mapNotNull { i -> all.optJSONObject(i)?.let { x -> GymPlan.of(x.optString("p"))?.let { p -> GymSession(x.optLong("s"), x.optLong("e"), p, sets(x.optJSONArray("l"))) } } }.filter { it.sets.isNotEmpty() },
                o.optJSONObject("run")?.let { x -> GymPlan.of(x.optString("p"))?.let { p -> GymRun(p, x.optLong("s"), lifts(x.optJSONArray("x")), x.optInt("at"), sets(x.optJSONArray("l")), x.optLong("r"), x.optLong("e")) } }?.let { r -> r.copy(at = r.at.coerceIn(0, (r.lifts.size - 1).coerceAtLeast(0))) }?.takeIf { it.lifts.isNotEmpty() || it.plan == GymPlan.FREE },
                o.optJSONArray("tests")?.let { a -> (0 until a.length()).mapNotNull { i -> a.optJSONArray(i)?.let { t -> lift(t.optString(1))?.let { l -> runCatching { StrengthTest(LocalDate.parse(t.optString(0)), l, t.optDouble(2, 0.0)) }.getOrNull() } } } }.orEmpty(),
            )
        }.getOrDefault(GymState())

        /** Sicherung einlesen: Trainings beider Seiten zählen, dasselbe nur einmal; sonst gewinnt dieses Handy. */
        fun merge(here: GymState, file: GymState) = here.copy(lists = file.lists + here.lists, sessions = (here.sessions + file.sessions).distinctBy { it.start }.sortedBy { it.start }.takeLast(KEEP), tests = (here.tests + file.tests).distinctBy { it.day to it.lift }.sortedBy { it.day })
    }
}

/** Auswertung eines Trainings gegen das, was davor war. */
class GymReport(val session: GymSession, state: GymState) {
    private val earlier = state.copy(sessions = state.sessions.filter { it.start < session.start }, run = null)
    val previous: GymSession? = earlier.lastOf(session.plan)
    val moved = session.moved
    /** Mehr oder weniger kg als beim letzten Mal mit demselben Plan und denselben Übungen. */
    val diff: Double? = previous?.takeIf { p -> p.moved > 0 && p.sets.map { it.lift }.toSet() == session.sets.map { it.lift }.toSet() }?.let { moved - it.moved }
    /** Übungen mit mehr Gewicht als je zuvor: vorher und jetzt. */
    val best: List<Triple<Lift, Double, Double>> = session.sets.filter { it.lift.count == Count.KG }.groupBy { it.lift }.mapNotNull { (l, s) ->
        val was = earlier.history(l, session.plan.circuit).flatMap { it.of(l) }.maxOfOrNull { it.kg } ?: return@mapNotNull null
        s.maxOf { it.kg }.takeIf { it > was }?.let { Triple(l, was, it) }
    }.sortedByDescending { it.third / it.second }
}
