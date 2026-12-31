package de.healthbuddy.app.gym

import de.healthbuddy.app.food.TextRow
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs

/** Ein Gerät aus dem Bildschirmfoto. [n] und [sets] sind null, wenn sie nicht zu lesen waren; [sure] ist falsch, wenn man noch einmal hinschauen sollte. */
data class ScanRow(val lift: Lift, val kg: Double? = null, val n: Int? = null, val sets: Int? = null, val sure: Boolean = true)

/** Was auf einem Bildschirmfoto der EGYM-App steht. [test]: Werte vom Krafttest statt eines Trainings. [dated]: Das Datum stand im Bild. */
data class EgymScan(val test: Boolean, val date: LocalDate, val dated: Boolean, val minutes: Int?, val rows: List<ScanRow>) {
    val ready get() = rows.count { it.kg != null }
    fun with(r: ScanRow) = copy(rows = if (rows.any { it.lift == r.lift }) rows.map { if (it.lift == r.lift) r else it } else rows + r)
    fun without(l: Lift) = copy(rows = rows.filter { it.lift != l })
    /** Noch ein Bild vom selben Training: Geräte kommen dazu, was neu gelesen wurde, ersetzt Unlesbares. */
    fun plus(o: EgymScan): EgymScan = o.rows.fold(this) { s, r -> if (r.kg == null && s.rows.any { it.lift == r.lift }) s else s.with(r) }
        .copy(date = if (dated || !o.dated) date else o.date, dated = dated || o.dated, minutes = minutes ?: o.minutes)

    companion object {
        /** Gehört das geteilte Bild zu EGYM? */
        fun fits(all: List<TextRow>, today: LocalDate): Boolean {
            val with = EgymReader.read(all, today)?.ready ?: return false
            return with >= 3 || with >= 1 && all.any { "egym" in plain(it.text).replace(" ", "") }
        }
    }
}

/** Eine Messung der Maximalkraft an einem Gerät. */
data class StrengthTest(val day: LocalDate, val lift: Lift, val kg: Double)

/** Wie sich die Maximalkraft seit dem ersten Test entwickelt hat, in Prozent im Schnitt über alle Geräte mit mindestens zwei Tests. */
class Strength(tests: List<StrengthTest>) {
    val lifts: List<Pair<Lift, List<StrengthTest>>> = tests.groupBy { it.lift }.map { (l, t) -> l to t.sortedBy { it.day } }.sortedBy { (l, _) -> l.ordinal }
    val last: LocalDate? = tests.maxOfOrNull { it.day }
    val percent: Double? = lifts.mapNotNull { (_, t) -> change(t) }.takeIf { it.isNotEmpty() }?.average()
    companion object { fun change(t: List<StrengthTest>): Double? = if (t.size < 2 || t.first().kg <= 0) null else (t.last().kg / t.first().kg - 1) * 100 }
}

internal fun plain(s: String): String = s.lowercase().replace('ä', 'a').replace('ö', 'o').replace('ü', 'u').replace("ß", "ss").replace(Regex("[^a-z0-9]+"), " ").trim()

/**
 * Liest Geräte, Gewichte, Wiederholungen und Datum aus der Texterkennung.
 * Der Aufbau der EGYM-App ist nicht festgeschrieben, darum zählt nur die Lage: Ein Wert gehört zum Gerät in derselben Zeile oder zum nächsten darüber.
 */
object EgymReader {
    /** Namen auf Deutsch und Englisch. „Butterfly Reverse“ steht vor „Butterfly“, damit der längere Name gewinnt. */
    private val NAMES: List<Pair<Lift, Regex>> = listOf(
        Lift.LEG_PRESS to "beinpresse|leg press", Lift.SQUAT to "kniebeugen?|squats?( press)?", Lift.LEG_EXTENSION to "beinstrecker|beinstreckung|leg extensions?",
        Lift.LEG_CURL to "beinbeuger|beinbeugung|beincurls?|(seated )?leg curls?", Lift.ABDUCTOR to "abdu[kc]tor(en|s)?|abdu[kc]tion|hip abduction", Lift.ADDUCTOR to "addu[kc]tor(en|s)?|addu[kc]tion|hip adduction",
        Lift.GLUTE to "gluta?eus|glutes?", Lift.HIP_THRUST to "hip thrusts?", Lift.CALF to "wadenheben|wadenpresse|wadentrainer|calf raises?|calf press|calf",
        Lift.CHEST_PRESS to "brustpresse|chest press", Lift.REVERSE_FLY to "butterfly reverse?|reverse butterfly|reverse fl(y|ies)|rear delt( fly)?", Lift.BUTTERFLY to "butterfly|chest fly|pec fly",
        Lift.ROW to "ruderzug|rudern|rudermaschine|seated rows?|rowing", Lift.LAT_PULL to "latzug|latziehen|lat pull ?downs?|lat pull",
        Lift.SHOULDER_PRESS to "schulterdrucken|schulterpresse|shoulder press|overhead press", Lift.BICEPS to "bizeps( ?curls?)?|biceps( curls?)?", Lift.TRICEPS to "trizeps( ?(strecker|presse|dips?))?|triceps( (extension|press|dips?))?",
        Lift.ABS to "bauchtrainer|bauchpresse|abdominal( crunch| trainer)?|crunch", Lift.BACK to "ruckentrainer|ruckenstrecker|back extension|lower back", Lift.ROTATION to "rotator|rumpfrotation|rumpfrotator|rotary torso|torso rotation",
    ).map { (l, r) -> l to Regex("\\b(${r.replace(" ", " ?")})\\b") }

    private val TEST = Regex("krafttest|kraftmessung|maximalkraft|max(imale)? kraft|kraftwerte|strength (test|measurement)|max(imum)? strength|\\b1 ?rm\\b")
    /** Zahlen neben diesen Wörtern sind kein eingestelltes Gewicht. */
    private val OTHER = Regex("\\b(gesamt\\w*|insgesamt|total|bewegt\\w*|volumen|volume|moved|lifted|vorher\\w*|previous|ziel\\w*|target|goal|korpergewicht|body ?weight)\\b")
    private val KG = Regex("(?<![\\d.,+\\-−–])(?<!\\+ )(\\d{1,3}(?:[.,]\\d)?)\\s?kg\\b", RegexOption.IGNORE_CASE)
    private val NUMBER = Regex("(\\d{1,3}(?:[.,]\\d)?)")
    private val REPS = Regex("(\\d{1,3})\\s*(?:wdh|wiederholung|reps?\\b|repetition|mal\\b)", RegexOption.IGNORE_CASE)
    private val SETS = Regex("(\\d{1,2})\\s*(?:runden?\\b|sätze?\\b|satz\\b|sets?\\b|rounds?\\b)", RegexOption.IGNORE_CASE)
    private val KG_X_N = Regex("kg\\s*[x×*]\\s*(\\d{1,3})\\b", RegexOption.IGNORE_CASE)
    private val N_X_KG = Regex("(\\d{1,3})\\s*[x×*]\\s*\\d{1,3}(?:[.,]\\d)?\\s?kg", RegexOption.IGNORE_CASE)
    private val SETS_X_N = Regex("(?<![\\d.,])(\\d)\\s*[x×*]\\s*(\\d{1,3})\\b(?!\\s?kg|[.,]\\d)", RegexOption.IGNORE_CASE)
    private val MINUTES = Regex("(\\d{1,3})\\s*(?:min|minuten|minutes)\\b", RegexOption.IGNORE_CASE)

    private class Anchor(val lift: Lift, val left: Int, val row: TextRow)
    private class Found { val kg = ArrayList<Double>(); val weak = ArrayList<Double>(); val n = ArrayList<Int>(); val sets = ArrayList<Int>(); var pairs = 0; var places = 0 }

    /** null, wenn kein Gerät zu erkennen ist. */
    fun read(all: List<TextRow>, today: LocalDate): EgymScan? {
        val anchors = all.flatMap(::anchors); if (anchors.isEmpty()) return null
        val found = LinkedHashMap<Lift, Found>()
        anchors.sortedWith(compareBy({ it.row.mid }, { it.left })).forEach { found.getOrPut(it.lift) { Found() }.places++ }
        val other = all.filter { OTHER.containsMatchIn(plain(it.text)) }
        all.forEach { v ->
            if (v in other || other.any { it.labels(v) }) return@forEach
            val f = owner(v, anchors)?.let { found.getValue(it.lift) } ?: return@forEach
            val s = v.text
            KG.findAll(s).mapNotNull { num(it.groupValues[1]) }.forEach { f.kg += it }
            NUMBER.matchEntire(s.trim())?.let { m -> num(m.value) }?.let { x -> if (all.any { it.text.trim().equals("kg", true) && it.follows(v) }) f.kg += x else f.weak += x }
            (KG_X_N.findAll(s) + N_X_KG.findAll(s)).forEach { f.pairs++; f.n += it.groupValues[1].toInt() }
            REPS.findAll(s).forEach { f.n += it.groupValues[1].toInt() }
            SETS.findAll(s).forEach { f.sets += it.groupValues[1].toInt() }
            if (!KG_X_N.containsMatchIn(s) && !N_X_KG.containsMatchIn(s)) SETS_X_N.findAll(s).forEach { f.sets += it.groupValues[1].toInt(); f.n += it.groupValues[2].toInt() }
        }
        val rows = found.map { (l, f) ->
            val kg = f.kg.maxOrNull() ?: f.weak.singleOrNull()
            val n = f.n.filter { it in 1..100 }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
            val sets = f.sets.filter { it in 1..10 }.maxOrNull() ?: maxOf(f.pairs, if (f.kg.size >= f.places) f.places else 1).takeIf { it in 2..10 }
            ScanRow(l, kg, n, sets, sure = f.kg.isNotEmpty() && (f.kg.distinct().size == 1 || f.pairs == f.kg.size))
        }
        val text = all.sortedBy { it.top }
        val date = text.firstNotNullOfOrNull { dateIn(it.text, today) }
        val minutes = text.filter { it !in other }.firstNotNullOfOrNull { r -> MINUTES.find(r.text)?.groupValues?.get(1)?.toInt()?.takeIf { it in 10..240 } }
        return EgymScan(all.any { TEST.containsMatchIn(plain(it.text)) }, date ?: today, date != null, minutes, rows)
    }

    private val TextRow.mid get() = (top + bottom) / 2
    private fun num(s: String) = s.replace(',', '.').toDoubleOrNull()?.takeIf { it in 1.0..400.0 }

    /** Geräte in einer Zeile; stehen mehrere nebeneinander, wird die Stelle nach der Länge des Textes geschätzt. */
    private fun anchors(r: TextRow): List<Anchor> {
        var s = plain(r.text); val out = ArrayList<Anchor>()
        NAMES.forEach { (l, re) -> re.findAll(s).toList().forEach { m -> out += Anchor(l, r.left + (r.right - r.left) * m.range.first / s.length.coerceAtLeast(1), r); s = s.replaceRange(m.range, "#".repeat(m.value.length)) } }
        return out
    }

    /** Das Gerät zu einem Wert: das unterste, das nicht tiefer steht, und davon das nächste links. */
    private fun owner(v: TextRow, anchors: List<Anchor>): Anchor? {
        val near = anchors.filter { a -> val h = maxOf(a.row.height, v.height).coerceAtLeast(1); val dy = v.mid - a.row.mid; dy >= -.6 * h && dy <= 10 * h }
        val low = near.maxByOrNull { it.row.mid } ?: return null
        val line = near.filter { abs(it.row.mid - low.row.mid) <= .6 * maxOf(it.row.height, low.row.height) }
        return line.filter { it.left <= v.left + v.height }.maxByOrNull { it.left } ?: line.minByOrNull { it.left }
    }

    /** Beschriftung links in derselben Zeile oder direkt über dem Wert. */
    private fun TextRow.labels(v: TextRow): Boolean {
        val h = maxOf(height, v.height)
        if (abs(mid - v.mid) <= .6 * h) return right <= v.left + h && v.left - right < 8 * h
        return v.mid - mid in 0..(1.8 * h).toInt() && left < v.right && right > v.left && plain(text).split(' ').size <= 3
    }
    private fun TextRow.follows(v: TextRow) = abs(mid - v.mid) <= maxOf(height, v.height) && left >= v.right - height && left - v.right < 2 * maxOf(height, v.height)

    private val DAY = Regex("(?<![\\d.,])(\\d{1,2})\\.\\s?(\\d{1,2})\\.(?:\\s?(\\d{4}|\\d{2}(?![\\d:])))?")
    private val MONTHS = listOf("jan", "feb", "mar|mrz|maer", "apr", "mai|may", "jun", "jul", "aug", "sep", "okt|oct", "nov", "dez|dec")
    private const val MONTH = "(jan|feb|mar|mrz|maer|apr|mai|may|jun|jul|aug|sep|okt|oct|nov|dez|dec)[a-z]*"
    private val DAY_MONTH = Regex("\\b(\\d{1,2}) $MONTH(?: (\\d{4}))?\\b")
    private val MONTH_DAY = Regex("\\b$MONTH (\\d{1,2})(?: (\\d{4}))?\\b")

    /** Ohne Jahr ist das letzte Mal gemeint; Tage in der Zukunft zählen nicht. */
    internal fun dateIn(s: String, today: LocalDate): LocalDate? {
        fun of(d: String, m: Int, y: String): LocalDate? {
            val year = y.toIntOrNull()?.let { if (it < 100) 2000 + it else it }
            val t = runCatching { LocalDate.of(year ?: today.year, m, d.toInt()) }.getOrNull() ?: return null
            return (if (year == null && t > today) t.minusYears(1) else t).takeIf { it <= today && it > today.minusYears(10) }
        }
        fun month(x: String) = MONTHS.indexOfFirst { x in it.split('|') } + 1
        DAY.find(s)?.destructured?.let { (d, m, y) -> of(d, m.toInt(), y) }?.let { return it }
        val p = plain(s)
        DAY_MONTH.find(p)?.destructured?.let { (d, m, y) -> of(d, month(m), y) }?.let { return it }
        MONTH_DAY.find(p)?.destructured?.let { (m, d, y) -> of(d, month(m), y) }?.let { return it }
        return when { Regex("\\b(heute|today)\\b").containsMatchIn(p) -> today; Regex("\\b(gestern|yesterday)\\b").containsMatchIn(p) -> today.minusDays(1); else -> null }
    }
}

/** Runden und Wiederholungen für ein eingelesenes Gerät; was nicht zu lesen war, kommt vom letzten Mal. */
fun GymState.filled(r: ScanRow): Pair<Int, Int> {
    val b = before(r.lift, true)
    return (r.sets ?: b.size.takeIf { it > 0 } ?: GymPlan.EGYM.rounds) to (r.n ?: b.maxOfOrNull { it.n } ?: r.lift.goal)
}

/** Schon eingetragenes EGYM-Training an diesem Tag. */
fun GymState.egymOn(day: LocalDate) = sessions.lastOrNull { it.plan == GymPlan.EGYM && it.date == day }

/** Beginn und Ende, wenn keine Uhr dabei war: heute bis jetzt, an anderen Tagen mittags. */
fun EgymScan.time(now: Long): Pair<Long, Long> {
    val zone = ZoneId.systemDefault(); val ms = (minutes ?: 25) * 60_000L; val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    if (date == today) return now - ms to now
    val start = date.atTime(LocalTime.NOON).atZone(zone).toInstant().toEpochMilli()
    return start to start + ms
}

/** Eingelesenes Training übernehmen. Ist der Tag schon da, werden nur die Geräte aus dem Bild ersetzt, damit nichts doppelt zählt. */
fun GymState.take(scan: EgymScan, start: Long, end: Long): GymState {
    val rows = scan.rows.filter { it.kg != null }; if (rows.isEmpty()) return this
    val full = rows.map { it to filled(it) }
    val new = (0 until full.maxOf { it.second.first }).flatMap { i -> full.filter { i < it.second.first }.map { (r, x) -> SetDone(r.lift, r.kg!!, x.second) } }
    val there = egymOn(scan.date); val mine = rows.map { it.lift }.toSet()
    val s = if (there != null) there.copy(sets = there.sets.filter { it.lift !in mine } + new) else GymSession(start, end, GymPlan.EGYM, new)
    return copy(sessions = (sessions.filter { it !== there } + s).sortedBy { it.start })
}

/** Werte vom Krafttest dazu; je Tag und Gerät gilt der neueste. */
fun GymState.tested(new: List<StrengthTest>) = copy(tests = (tests.filter { t -> new.none { it.day == t.day && it.lift == t.lift } } + new).sortedBy { it.day })
