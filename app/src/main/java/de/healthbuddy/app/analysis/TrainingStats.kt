package de.healthbuddy.app.analysis

import de.healthbuddy.app.sport.SportCatalog
import de.healthbuddy.app.sport.SportGroup
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** Eine Runde oder Bahn, die die Uhr mitgeschickt hat. */
data class Lap(val seconds: Int, val meters: Double)

/** Welche Kennzahlen zu einer Sportart passen. [per]: Meter, auf die sich das Tempo bezieht; 0 = km/h. */
enum class TrainingKind(val distance: Boolean, val per: Int) {
    SWIM(true, 100), RUN(true, 0), RIDE(true, 0), ROW(true, 500), GYM(false, 0), GAME(false, 0), CALM(false, 0);

    companion object {
        fun of(w: Workout): TrainingKind {
            val s = SportCatalog.all.firstOrNull { it.name == w.type }
            return when {
                s?.key == "schwimmen" || s?.key == "freiwasser" -> SWIM
                s?.key == "rudergeraet" || s?.key == "rudern" -> ROW
                s?.key == "rad" || s?.key == "ergometer" -> RIDE
                s?.key in setOf("laufen", "laufband", "gehen", "wandern") -> RUN
                w.strength || s?.strength == true -> GYM
                s?.group == SportGroup.MIND -> CALM
                else -> GAME
            }
        }
    }
}

val Workout.startMs: Long get() = entry?.start?.toEpochMilli() ?: start.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

/** Ein Training mit dem, was man selbst dazu angegeben hat. */
class Session(val w: Workout, val note: TrainingNote?) {
    val date: LocalDate get() = w.start.toLocalDate()
    val meters: Double? = note?.meters?.toDouble() ?: w.distanceKm?.let { it * 1000 }
    val style: SwimStyle? = note?.style ?: w.style
    /** Tempo in km/h; null ohne Strecke oder wenn es nicht stimmen kann. */
    val kmh: Double? = meters?.takeIf { it >= 50 && w.minutes >= 3 }?.let { it / 1000 / (w.minutes / 60.0) }?.takeIf { it in .4..80.0 }
}

enum class Mood3 { UP, SAME, DOWN }

/** Vergleich mit früher: fertiger Text und ob es besser wurde. */
data class Versus(val text: String, val dir: Mood3)

/** Weg vom ersten zum letzten Drittel der Einheiten. */
data class Progress(val points: List<Pair<LocalDate, Double>>, val before: Double, val now: Double) { val change get() = now - before }

data class Best(val label: String, val value: String, val session: Session, val before: Session?, val beforeText: String?)

/** Nächstes erreichbares Ziel. */
data class Goal(val title: String, val text: String, val share: Float)

enum class PlanType { REST, EASY, FASTER, LONGER, STEADY }
data class Proposal(val type: PlanType, val title: String, val size: String, val steps: List<Pair<String, String>>, val why: String, val minutes: Int, val day: LocalDate, val at: Int)

/** Was außer den Trainings in den Vorschlag eingeht. */
data class Shape(val ill: Boolean = false, val tired: Boolean = false, val teen: Boolean = false, val strengthDone: Int = 0, val strengthGoal: Int = 2, val busy: Set<LocalDate> = emptySet())

/**
 * Alles über ein Training und seine Sportart, gerechnet nur aus vorhandenen Werten; was fehlt, ist null oder leer.
 * Verglichen wird mit den Trainings derselben Sportart aus den gelesenen zwölf Wochen, beim Schwimmen nur im selben Stil.
 * Fortschritt heißt: Schnitt des letzten Drittels gegen den des ersten, ab vier Einheiten (wie [FitnessAnalysis]).
 */
class TrainingStats(val w: Workout, trainings: List<Workout>, val notes: TrainingNotes, val zones: List<Zone>, val hrRest: Int, val hrMax: Int, val today: LocalDate) {
    val kind = TrainingKind.of(w)
    val now = session(w)
    private fun session(x: Workout) = Session(x, notes.on(x.startMs, x.type))
    /** Diese Sportart, älteste zuerst. */
    val all: List<Session> = (trainings.filter { it.type == w.type && it.startMs != w.startMs } + w).sortedBy { it.start }.map { if (it === w) now else session(it) }
    private val allWorkouts = (trainings.filter { it.startMs != w.startMs } + w).sortedBy { it.start }
    val before: List<Session> = all.filter { it.w.start < w.start }
    val count get() = before.size + 1
    val first get() = before.isEmpty()
    val latest get() = all.last() === now
    val hasDistance get() = kind.distance && now.meters != null
    private fun sameStyle(s: Session) = kind != TrainingKind.SWIM || s.style == null || now.style == null || s.style == now.style
    val refHr get() = (hrRest + .6 * (hrMax - hrRest)).roundToInt()

    // ---- Texte für Strecke und Tempo ----
    fun dist(m: Double): String = when {
        kind == TrainingKind.SWIM && m < 10_000 -> "${int(m)} m"
        m < 1000 -> "${int(m)} m"
        else -> "${one(m / 1000)} km"
    }
    fun long(m: Double): String = if (m >= 10_000) "${one(m / 1000)} km" else dist(m)
    /** „3:04“ je 100 m, „9,6 km/h“ */
    fun pace(kmh: Double): String = if (kind.per > 0) ms(secPer(kmh)) else "${one(kmh)} km/h"
    val paceUnit get() = when (kind.per) { 100 -> "je 100 m"; 500 -> "je 500 m"; else -> "" }
    fun secPer(kmh: Double) = kind.per / (kmh / 3.6)
    /** „12 s schneller“; kleine Unterschiede sind „wie sonst“. */
    fun paceDiff(from: Double, to: Double): Versus {
        if (kind.per > 0) {
            val s = (secPer(from) - secPer(to)).roundToInt()
            return if (abs(s) < 2) Versus("wie sonst", Mood3.SAME) else Versus((if (abs(s) >= 60) "${ms(abs(s).toDouble())} min" else "${abs(s)} s") + if (s > 0) " schneller" else " ruhiger", if (s > 0) Mood3.UP else Mood3.DOWN)
        }
        val v = to - from
        return if (abs(v) < .1) Versus("wie sonst", Mood3.SAME) else Versus("${one(abs(v))} km/h ${if (v > 0) "schneller" else "ruhiger"}", if (v > 0) Mood3.UP else Mood3.DOWN)
    }

    // ---- Vergleich mit den letzten vier Malen ----
    private fun usual(f: (Session) -> Double?) = before.takeLast(4).mapNotNull(f).takeIf { it.isNotEmpty() }?.average()
    val paceVs: Versus? get() = now.kmh?.let { k -> before.filter(::sameStyle).takeLast(4).mapNotNull { it.kmh }.takeIf { it.isNotEmpty() }?.average()?.let { paceDiff(it, k) } }
    val minutesVs: Versus? get() = usual { it.w.minutes.toDouble() }?.let { u -> val d = w.minutes - u.roundToInt(); if (abs(d) < 2) Versus("wie sonst", Mood3.SAME) else Versus("${abs(d)} min ${if (d > 0) "mehr" else "kürzer"}", if (d > 0) Mood3.UP else Mood3.DOWN) }
    /** Minuten in „Tempo“ oder höher. */
    fun hard(x: Workout): Int? = if (x.hrPerMin.isEmpty() || zones.size < 5) null else x.hrPerMin.count { it >= zones[2].fromBpm }
    val hardVs: Versus? get() = hard(w)?.let { h -> usual { hard(it.w)?.toDouble() }?.let { u -> val d = h - u.roundToInt(); if (abs(d) < 2) Versus("wie sonst", Mood3.SAME) else Versus("${abs(d)} min ${if (d > 0) "mehr" else "weniger"} als sonst", if (d > 0) Mood3.UP else Mood3.DOWN) } }
    /** Minuten je Pulszone 1 bis 5; was darunter liegt, zählt zu Zone 1. Leer ohne Puls. */
    val zoneMinutes: List<Int> = if (w.hrPerMin.isEmpty() || zones.size < 5) emptyList() else IntArray(5).also { o -> w.hrPerMin.forEach { b -> o[zones.indexOfLast { z -> b >= z.fromBpm }.coerceIn(0, 4)]++ } }.toList()

    /** Belastung (Minuten mal Pulszone) gegen die letzten Male; nur mit Puls auf beiden Seiten. */
    fun load(x: Workout): Double? = if (x.hrPerMin.isEmpty() || zones.isEmpty()) null else SportAnalysis.trimp(x, zones)
    val loads: List<Pair<Session, Double>> = (before.takeLast(5) + now).mapNotNull { s -> load(s.w)?.let { s to it } }
    val loadVs: Mood3? get() = load(w)?.let { l -> usual { load(it.w) }?.takeIf { it > 0 }?.let { u -> if (l > u * 1.15) Mood3.UP else if (l < u * .85) Mood3.DOWN else Mood3.SAME } }

    // ---- Der eine ehrliche Satz ----
    private val record get() = before.size >= 2
    val longest get() = record && now.meters != null && before.mapNotNull { it.meters }.let { l -> l.size >= 2 && now.meters > l.max() * 1.005 }
    val fastest get() = record && now.kmh != null && before.filter(::sameStyle).mapNotNull { it.kmh }.let { l -> l.size >= 2 && paceDiff(l.max(), now.kmh).dir == Mood3.UP }
    private val longestTime get() = record && w.minutes > before.maxOf { it.w.minutes }
    private val hardest get() = load(w)?.let { l -> before.mapNotNull { load(it.w) }.let { o -> o.size >= 2 && l > o.max() * 1.02 } } == true
    val strengthOfWeek: Int get() = allWorkouts.filter { it.strength && it.start.toLocalDate() <= now.date && week(it.start.toLocalDate()) == week(now.date) }.map { it.start.toLocalDate() }.distinct().size
    fun headline(strengthGoal: Int = 2): String = when {
        first -> "Dein erstes Mal in den letzten 12 Wochen."
        kind == TrainingKind.GYM -> "Dein $strengthOfWeek. Krafttraining der Woche" + if (strengthOfWeek == strengthGoal) ", Ziel erreicht." else "."
        longest && fastest -> "Längste Strecke und bestes Tempo seit 12 Wochen."
        longest -> "Deine längste Strecke seit 12 Wochen."
        fastest -> "Dein bestes Tempo seit 12 Wochen."
        kind == TrainingKind.GAME && hardest -> "Dein intensivstes Mal seit 12 Wochen."
        longestTime -> "So lange wie seit 12 Wochen nicht."
        samePulse?.let { it.change >= .2 } == true && kind == TrainingKind.RUN && latest -> "Gleicher Puls, mehr Tempo als ${since(samePulse!!.points.first().first)}."
        else -> all.count { it.w.start <= w.start && YearMonth.from(it.date) == YearMonth.from(now.date) }.let { n -> if (n == 1) "Dein ${count}. Mal in 12 Wochen." else "Dein $n. Mal im ${month(now.date)}." }
    }

    // ---- Fortschritt ----
    private fun progress(list: List<Pair<LocalDate, Double>>): Progress? {
        if (list.size < 4) return null
        val k = (list.size / 3).coerceAtLeast(2)
        return Progress(list, list.take(k).map { it.second }.average(), list.takeLast(k).map { it.second }.average())
    }
    val paces: List<Pair<LocalDate, Double>> = all.filter(::sameStyle).mapNotNull { s -> s.kmh?.let { s.date to it } }
    val paceProgress: Progress? = progress(paces)
    val distProgress: Progress? = progress(all.mapNotNull { s -> s.meters?.let { s.date to it } })
    /** Tempo, umgerechnet auf denselben Puls ([refHr]); im Wasser misst das Handgelenk zu ungenau dafür. */
    val samePulse: Progress? = if (kind != TrainingKind.RUN && kind != TrainingKind.RIDE && kind != TrainingKind.ROW) null
        else progress(all.mapNotNull { s -> FitnessAnalysis.normalizedSpeed(s.w.copy(distanceKm = s.meters?.let { it / 1000 }), hrRest, hrMax)?.let { s.date to it } })
    val recovery: Progress? = progress(all.mapNotNull { s -> s.w.recoveryDrop1Min?.let { s.date to it.toDouble() } })
    val hardProgress: Progress? = progress(all.mapNotNull { s -> hard(s.w)?.let { s.date to it.toDouble() } })
    val totalMeters: Double? get() = all.mapNotNull { it.meters }.takeIf { it.isNotEmpty() }?.sum()
    val totalMinutes: Int get() = all.sumOf { it.w.minutes }

    /** Bekannte Strecke, für die das Tempo in Zeit umgerechnet wird. */
    val sample: Double get() = when (kind) { TrainingKind.SWIM -> 1000.0; TrainingKind.ROW -> 2000.0; TrainingKind.RIDE -> 20_000.0; else -> 5000.0 }
    fun sampleTime(kmh: Double): Int = (sample / (kmh / 3.6)).roundToInt()

    /** Trainingstage je Kalenderwoche, die letzten acht; bei Kraft zählt jedes Krafttraining. */
    val weeks: List<Pair<LocalDate, Int>> = (7L downTo 0L).map { n ->
        val mon = week(today).minusWeeks(n)
        mon to (if (kind == TrainingKind.GYM) allWorkouts.filter { it.strength } else all.map { it.w }).map { it.start.toLocalDate() }.filter { week(it) == mon }.distinct().size
    }

    /** Nächste runde Strecke oder Zeit. */
    val milestone: Goal? get() {
        if (kind == TrainingKind.GYM) return null
        val far = all.mapNotNull { it.meters }.maxOrNull()
        if (kind.distance && far == null) return null
        if (far != null) {
            val steps = when (kind) {
                TrainingKind.SWIM -> listOf(200, 400, 500, 750, 1000, 1500, 2000, 2500, 3000, 4000, 5000, 7500, 10_000)
                TrainingKind.RIDE -> listOf(5000, 10_000, 15_000, 20_000, 30_000, 40_000, 50_000, 75_000, 100_000, 150_000, 200_000)
                else -> listOf(1000, 2000, 3000, 5000, 7500, 10_000, 12_500, 15_000, 21_100, 25_000, 30_000, 42_200)
            }
            val next = steps.firstOrNull { it > far + 1 } ?: return null
            return Goal(dist(next.toDouble()), "noch ${dist(next - far)}", (far / next).toFloat())
        }
        val best = all.maxOf { it.w.minutes }
        val next = listOf(15, 20, 30, 45, 60, 75, 90, 120, 150, 180).firstOrNull { it > best } ?: return null
        return Goal("$next min", "noch ${next - best} min", best.toFloat() / next)
    }

    // ---- Bestwerte der zwölf Wochen ----
    private fun best(label: String, f: (Session) -> Double?, text: (Double) -> String): Best? {
        val l = all.mapNotNull { s -> f(s)?.let { s to it } }
        val top = l.maxByOrNull { it.second } ?: return null
        val old = l.filter { it.first.w.start < top.first.w.start }.maxByOrNull { it.second }
        return Best(label, text(top.second), top.first, old?.first, old?.second?.let(text))
    }
    val bestDistance get() = if (kind.distance) best("Längste Strecke", { it.meters }, ::dist) else null
    val bestPace get() = if (kind.distance) best(if (kind == TrainingKind.SWIM && now.style != null) "Bestes Tempo, ${now.style.label}" else "Bestes Tempo", { s -> s.kmh?.takeIf { sameStyle(s) } }, ::pace) else null
    val bestTime get() = best("Längste Zeit", { it.w.minutes.toDouble() }, { "${it.roundToInt()} min" })!!
    /** Bei gleich vielen harten Minuten zählt die höhere Belastung, sonst widerspräche die Kachel der Überschrift. */
    val bestLoad get() = if (kind == TrainingKind.GAME) best("Am intensivsten", { s -> hard(s.w)?.takeIf { it > 0 }?.let { it + (load(s.w) ?: 0.0) / 100_000 } }, { "${it.roundToInt()} min" }) else null
    val bestDrop get() = best("Beste Erholung", { it.w.recoveryDrop1Min?.toDouble()?.takeIf { x -> x > 0 } }, { "−${it.roundToInt()}" })

    /** Meter je Monat, ohne Strecke Minuten; ältester Monat zuerst. */
    val months: List<Pair<YearMonth, Double>> = (3L downTo 0L).map { YearMonth.from(today).minusMonths(it) }.map { m ->
        m to all.filter { YearMonth.from(it.date) == m }.sumOf { s -> if (kind.distance && totalMeters != null) s.meters ?: 0.0 else s.w.minutes.toDouble() }
    }.dropWhile { it.second <= 0 }
    fun monthText(v: Double) = if (kind.distance && totalMeters != null) long(v) else "${int(v)} min"

    /** Nächster Bestwert, der wirklich nah ist. */
    val inReach: Goal? get() {
        val p = all.filter(::sameStyle).mapNotNull { it.kmh }
        if (p.size >= 3) {
            val top = p.max()
            if (kind.per > 0) {
                val s = secPer(top); var goal = floor(s / 5) * 5
                if (s - goal < 1.5) goal -= 5
                if (goal > 30) return Goal("Tempo unter ${ms(goal)}", "dir fehlen ${ceil(s - goal).toInt()} Sekunden $paceUnit", (goal / s).toFloat())
            } else {
                var goal = ceil(top * 2) / 2
                if (goal - top < .1) goal += .5
                return Goal("${one(goal)} km/h im Schnitt", "dir fehlen ${one(goal - top)} km/h", (top / goal).toFloat())
            }
        }
        return milestone?.let { Goal(if (kind.distance) "${it.title} am Stück" else it.title, it.text, it.share) }
    }

    // ---- Verlauf ----
    /** Zeit je Abschnitt (100 m, 500 m, 1 km, 5 km), nur wenn die Uhr Runden mit Länge schickt. */
    val splitMeters get() = when (kind) { TrainingKind.SWIM -> 100; TrainingKind.ROW -> 500; TrainingKind.RIDE -> 5000; else -> 1000 }
    val splits: List<Double> = buildList {
        if (!kind.distance) return@buildList
        var sec = 0.0; var m = 0.0
        w.laps.filter { it.meters > 0 && it.seconds > 0 }.forEach { l -> sec += l.seconds; m += l.meters; if (m >= splitMeters * .98) { add(sec * splitMeters / m); sec = 0.0; m = 0.0 } }
    }.takeIf { it.size >= 2 }.orEmpty()
    val pauses: Int? get() = if (splits.isEmpty()) null else (w.minutes * 60 - w.laps.sumOf { it.seconds }).takeIf { it >= 30 }
    /** Was am Pulsverlauf auffällt. */
    val pulseNote: String? get() {
        val h = w.hrPerMin; if (h.size < 9) return null
        val k = h.size / 3; val a = h.drop(2).take(k).average(); val c = h.takeLast(k).average(); val top = h.indexOf(h.max())
        return when {
            top >= h.size * .75 -> "Am Ende noch einmal kräftig: ${h.max()}"
            c - a >= 8 -> "Zum Ende hin höher: ${a.roundToInt()} auf ${c.roundToInt()}"
            a - c >= 8 -> "Zum Ende hin ruhiger: ${a.roundToInt()} auf ${c.roundToInt()}"
            h.max() - h.drop(4).min() >= 40 -> "Auf und ab: ${h.drop(4).min()} bis ${h.max()}"
            else -> "Gleichmäßig, höchstens ${h.max()}"
        }
    }

    // ---- Lob und Luft nach oben ----
    private val gaps = all.zipWithNext { a, b -> ChronoUnit.DAYS.between(a.date, b.date).toInt() }.filter { it > 0 }
    val good: String get() {
        val p = paceProgress; val dp = distProgress; val v = paceVs
        return when {
            longest && v?.dir == Mood3.UP -> "Die längste Strecke und trotzdem ${v.text} als bei den letzten Malen."
            longest -> "Mit ${dist(now.meters!!)} warst du so weit wie seit 12 Wochen nicht."
            fastest -> "Dein bestes Tempo seit 12 Wochen: ${pace(now.kmh!!)}${if (paceUnit.isEmpty()) "" else " $paceUnit"}."
            samePulse != null && samePulse.change >= .2 -> "Bei gleichem Puls bist du ${one(samePulse.change)} km/h schneller als ${since(samePulse.points.first().first)}. Das ist echte Ausdauer."
            p != null && paceDiff(p.before, p.now).dir == Mood3.UP -> "Dein Tempo ist seit ${sinceDat(p.points.first().first)} gestiegen: ${paceDiff(p.before, p.now).text}."
            dp != null && dp.change > dp.before * .08 -> "Deine Strecken werden länger: im Schnitt ${dist(dp.change)} mehr als ${since(dp.points.first().first)}."
            recovery != null && recovery.change >= 3 -> "Dein Puls sinkt nach dem Training schneller als ${since(recovery.points.first().first)}. Das spricht für mehr Fitness."
            kind == TrainingKind.GYM && weeks.count { it.second >= 2 } >= 3 -> "In ${weeks.count { it.second >= 2 }} von 8 Wochen warst du mindestens zweimal beim Krafttraining."
            weeks.count { it.second > 0 } >= 5 -> "Du bleibst dran: in ${weeks.count { it.second > 0 }} von 8 Wochen warst du dabei."
            minutesVs?.dir == Mood3.UP -> "Du warst ${minutesVs!!.text.replace("mehr", "länger")} dabei als bei den letzten Malen."
            first -> "Du hast angefangen. Ab jetzt hast du einen Startwert, mit dem du dich vergleichen kannst."
            else -> "$count-mal in 12 Wochen. Jedes Mal zählt, auch die ruhigen."
        }
    }
    val more: String get() {
        val gap = gaps.lastOrNull(); val z = zoneMinutes; val long = splits
        return when {
            kind.distance && now.meters == null -> "Trag die Strecke ein, dann siehst du dein Tempo und deinen Fortschritt."
            first -> "Beim zweiten Mal siehst du den Vergleich, ab dem vierten Mal deinen Fortschritt."
            gap != null && gap > 10 && latest -> "Zuletzt lagen $gap Tage dazwischen. Mit einmal pro Woche kommst du schneller voran."
            kind == TrainingKind.GYM && weeks.takeLast(4).count { it.second >= 2 } < 3 -> "Zwei Krafttrainings pro Woche bringen am meisten für deine Muskeln."
            long.size >= 4 && long.takeLast(long.size / 3).average() > long.take(long.size / 3).average() * 1.05 -> "Zum Ende wurdest du langsamer. Fang etwas ruhiger an, dann bleibt das Tempo gleichmäßig."
            kind != TrainingKind.SWIM && z.sum() >= 15 && (z[3] + z[4]) > z.sum() * .5 -> "Mehr als die Hälfte war hart. Mit einer ruhigen Einheit dazwischen erholst du dich besser."
            kind.distance && kind != TrainingKind.SWIM && z.sum() >= 15 && (z[2] + z[3] + z[4]) < z.sum() * .1 -> "Fast alles war locker. Ein paar zügige Minuten setzen einen neuen Reiz."
            paceProgress != null && paceDiff(paceProgress.before, paceProgress.now).dir != Mood3.UP -> "Dein Tempo bleibt gleich. Kurze schnelle Stücke bringen oft wieder Bewegung hinein."
            distProgress != null && distProgress.change < distProgress.before * .05 -> "Deine Strecken sind gleich lang. Jede Woche ein kleines Stück mehr reicht schon."
            else -> "Bleib bei deinem Rhythmus und steigere nur eine Sache auf einmal: Strecke oder Tempo."
        }
    }

    // ---- Nächstes Mal ----
    /** Regeln, keine KI: krank vor müde vor hart, sonst abwechselnd Tempo und Umfang, höchstens ein Zehntel mehr. */
    fun next(s: Shape): Proposal {
        val recent = all.takeLast(4)
        val min = five(recent.map { it.w.minutes }.average())
        val m = recent.mapNotNull { it.meters }.takeIf { it.isNotEmpty() }?.average()
        val last = all.last()
        val rhythm = gaps.takeLast(5).sorted().let { if (it.isEmpty()) 7 else it[it.size / 2] }.coerceIn(2, 7)
        val tough = last.note?.feel == Feel.HARD || (latest && loadVs == Mood3.UP)
        val grew = distProgress?.let { it.change > it.before * .08 } == true || longest
        val faster = paceProgress?.let { paceDiff(it.before, it.now).dir == Mood3.UP } == true
        val type = when {
            s.ill -> PlanType.REST
            s.tired || tough -> PlanType.EASY
            all.size < 3 || kind == TrainingKind.CALM || kind == TrainingKind.GYM || kind == TrainingKind.GAME -> PlanType.STEADY
            kind.distance && m == null -> PlanType.STEADY
            grew || !faster && all.size % 2 == 0 -> PlanType.FASTER
            else -> PlanType.LONGER
        }
        var day = maxOf(last.date.plusDays((if (type == PlanType.REST) 7 else if (tough) maxOf(rhythm, 3) else rhythm).toLong()), today.plusDays(if (type == PlanType.REST) 4 else 1))
        repeat(7) { if (day in s.busy) day = day.plusDays(1) }
        val at = all.takeLast(5).map { it.w.start.hour * 60 + it.w.start.minute }.sorted().let { it[it.size / 2] } / 15 * 15
        fun out(title: String, size: String, why: String, minutes: Int, vararg steps: Pair<String, String>) = Proposal(type, title, size, steps.toList(), why, minutes.coerceAtLeast(10), day, at)
        if (type == PlanType.REST) return out("Erst gesund werden", "Pause", "Deine Werte sehen nach einem Infekt aus. Training wartet, bis es dir wieder gut geht.", five(min * .6), "Jetzt" to "ausruhen und viel trinken", "Danach" to "locker und kurz wieder einsteigen")
        val swim = kind == TrainingKind.SWIM
        // Strecke in runden Stücken: Bahnen bei Schwimmen, sonst halbe Kilometer
        fun r(x: Double) = if (swim) ((x / 50).roundToInt() * 50).coerceAtLeast(50).toDouble() else if (kind == TrainingKind.RIDE) (x / 1000).roundToInt().coerceAtLeast(1) * 1000.0 else ((x / 500).roundToInt() * 500).coerceAtLeast(500).toDouble()
        val easyWhy = if (s.tired) "Deine Erholung ist gerade niedrig. Locker trainiert bringt heute mehr als hart." else if (last.note?.feel == Feel.HARD) "Das letzte Mal war hart. Nach einem harten Training macht dich das lockere stärker." else "Das letzte Mal war fordernder als sonst. Eine lockere Einheit danach hilft beim Erholen."
        return when (kind) {
            TrainingKind.SWIM -> if (m == null) out("Ruhig und gleichmäßig", "$min min", "Mit der Strecke dazu kann ich dir das nächste Mal genauer etwas vorschlagen.", min, "5 min" to "locker einschwimmen", "${min - 10} min" to "ruhig, nach Bedarf Pause am Rand", "5 min" to "ganz locker ausschwimmen")
                else when (type) {
                    PlanType.EASY -> r(m * .7).let { t -> val a = r(t * .25); out("Locker bleiben", dist(t), easyWhy, five(min * .75), dist(a) to "ruhig einschwimmen", dist(t - a) to "locker, mit Pausen wie du magst") }
                    PlanType.FASTER -> { val n = (m * .22 / 50).roundToInt().coerceIn(4, 10); val a = r(m * .2); val c = r((m * .93 - a - n * 50).coerceAtLeast(100.0))
                        out("Kurz und schnell", dist(a + c + n * 50), if (grew) "Deine Strecke ist gewachsen. Kurze, schnelle Stücke bringen jetzt mehr Tempo." else "Dein Tempo war zuletzt gleich. Kurze, schnelle Stücke setzen einen neuen Reiz.", min, dist(a) to "ruhig einschwimmen", "$n × 50 m" to "zügig, dazwischen je 30 s Pause", dist(c) to "ruhig zu Ende") }
                    PlanType.LONGER -> { val t = maxOf(r(m * 1.08), r(m) + 50); val a = r(t * .2); out("Ein Stück weiter", dist(t), "Dein Tempo passt. Jetzt etwas mehr Strecke, höchstens ein Zehntel, damit Schultern und Rücken mitkommen.", five(min * t / m), dist(a) to "ruhig einschwimmen", dist(r((t - a) / 2)) to "gleichmäßig, dann 1 min Pause", dist(t - a - r((t - a) / 2)) to "im selben Tempo zu Ende") }
                    else -> { val t = r(m); val a = r(t * .25); out("Gleich noch einmal", dist(t), "Du bist am Anfang. Dieselbe Strecke noch einmal gibt dir einen guten Vergleich.", min, dist(a) to "ruhig einschwimmen", dist(t - a) to "gleichmäßig, Pausen nach Bedarf") }
                }
            TrainingKind.RUN, TrainingKind.RIDE, TrainingKind.ROW -> {
                val warm = if (min < 25) 5 else 10
                when (type) {
                    PlanType.EASY -> five(min * .75).let { t -> out("Locker bleiben", "$t min", easyWhy, t, "$t min" to "so ruhig, dass du dich dabei unterhalten kannst") }
                    PlanType.FASTER -> { val n = ((min - warm - 5) / 4).coerceIn(3, 8); val t = warm + n * 4 + 5
                        out("Schnelle Minuten", "$t min", if (grew) "Deine Strecke ist gewachsen. Schnelle Minuten bringen jetzt mehr Tempo." else "Dein Tempo war zuletzt gleich. Schnelle Minuten setzen einen neuen Reiz.", t, "$warm min" to "locker anfangen", "$n × 2 min" to "zügig, dazwischen je 2 min locker", "5 min" to "locker ausklingen") }
                    PlanType.LONGER -> if (m != null) { val t = maxOf(r(m * 1.08), r(m) + if (kind == TrainingKind.RIDE) 1000 else 500).coerceAtMost(maxOf(m * 1.12, m + 500)); val mm = five(min * t / m); out("Ein Stück weiter", dist(t), "Dein Tempo passt. Jetzt etwas mehr Strecke, höchstens ein Zehntel, damit Sehnen und Gelenke mitkommen.", mm, "$warm min" to "locker anfangen", dist(t) to "insgesamt, ruhig und gleichmäßig") } else out("Etwas länger", "${min + 5} min", "Fünf Minuten mehr reichen für einen neuen Reiz.", min + 5, "${min + 5} min" to "ruhig und gleichmäßig")
                    else -> out("Ruhig und gleichmäßig", "$min min", if (all.size < 3) "Du bist am Anfang. Dieselbe Zeit noch einmal gibt dir einen guten Vergleich." else "Mit der Strecke dazu kann ich dir das nächste Mal genauer etwas vorschlagen.", min, "$warm min" to "locker anfangen", "${(min - warm).coerceAtLeast(5)} min" to "gleichmäßig, noch gut zu reden")
                }
            }
            TrainingKind.GYM -> if (type == PlanType.EASY) out("Leichter Tag", "$min min", easyWhy, min, "10 min" to "aufwärmen", "6 Übungen" to "weniger Gewicht, 2 Sätze, sauber ausführen", "5 min" to "dehnen")
                else out(if (week(day) == week(today) && s.strengthDone < s.strengthGoal) "Dein ${s.strengthDone + 1}. Mal diese Woche" else "Ganzer Körper", "$min min", if (s.teen) "Saubere Ausführung zählt mehr als Gewicht. Lass dir neue Übungen zeigen." else "Für Muskeln und Knochen werden zwei Krafttrainings pro Woche empfohlen, mit mindestens einem Tag Pause dazwischen.", min, "10 min" to "aufwärmen", "6 bis 8 Übungen" to "Beine, Rücken, Brust, Schultern, Rumpf", "2 bis 3 Sätze" to if (s.teen) "mit 10 bis 15 leichten Wiederholungen" else "mit 8 bis 12 Wiederholungen")
            TrainingKind.CALM -> out("Genauso weiter", "$min min", "Hier zählt die Regelmäßigkeit: lieber öfter kurz als selten lang.", min, "$min min" to "in Ruhe, ohne Schmerz")
            TrainingKind.GAME -> if (type == PlanType.EASY) out("Mit angezogener Bremse", "$min min", easyWhy, min, "10 min" to "ruhig aufwärmen", "${(min - 15).coerceAtLeast(10)} min" to "bewusst lockerer als zuletzt", "5 min" to "ausklingen lassen")
                else out("Gut aufgewärmt starten", "$min min", "Vor schnellen Bewegungen schützt Aufwärmen Muskeln und Gelenke. Den Rest gibt das Training selbst vor.", min, "10 min" to "einlaufen, Schultern und Hüfte bewegen", "${(min - 15).coerceAtLeast(10)} min" to "wie gewohnt", "5 min" to "locker ausklingen")
        }
    }

    companion object {
        private fun int(v: Double) = String.format(Locale.GERMANY, "%,d", v.roundToInt())
        private fun one(v: Double) = String.format(Locale.GERMANY, "%.1f", v)
        /** 184 Sekunden: „3:04“, über einer Stunde „1:02:10“ */
        fun ms(sec: Double): String { val s = sec.roundToInt(); return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60) }
        private fun five(v: Double) = ((v / 5).roundToInt() * 5).coerceAtLeast(5)
        fun week(d: LocalDate): LocalDate = d.minusDays(d.dayOfWeek.value - 1L)
        fun weekNumber(d: LocalDate) = d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        fun month(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("LLLL", Locale.GERMAN))
        private val DAY = DateTimeFormatter.ofPattern("d. MMMM", Locale.GERMAN)
    }
    /** „im Oktober“, im selben Monat „am 3. Dezember“ */
    fun since(d: LocalDate) = if (YearMonth.from(d) == YearMonth.from(today)) "am ${d.format(DAY)}" else "im ${month(d)}"
    fun sinceDat(d: LocalDate) = if (YearMonth.from(d) == YearMonth.from(today)) "dem ${d.format(DAY)}" else month(d)
}
