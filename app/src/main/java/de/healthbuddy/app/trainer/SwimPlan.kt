package de.healthbuddy.app.trainer

import kotlin.math.ceil

enum class SetKind(val word: String, val text: String) { WARM("ruhig", "ruhig einschwimmen"), DRILL("Technik", "Technik"), STEADY("gleichmäßig", "gleichmäßig"), FAST("zügig", "zügig"), COOL("ganz locker", "ganz locker") }

/** Ein Block: [reps]-mal [meters] Meter mit [pause] Sekunden dazwischen. */
data class SwimSet(val kind: SetKind, val reps: Int, val meters: Int, val pause: Int = 0, val drill: Drill? = null) {
    val total get() = reps * meters
    val size get() = if (reps == 1) "$meters m" else "$reps × $meters m"
    val label get() = drill?.label ?: kind.word
    fun lanes(pool: Int): String { val n = ceil(meters / pool.toDouble()).toInt(); return (if (reps > 1) "je " else "") + if (n == 1) "1 Bahn" else "$n Bahnen" }
}

/** Technikübungen fürs Kraulen. [film]: Bilder der Figur. */
enum class Drill(val label: String, val title: String, val steps: List<String>, val why: String, val film: String) {
    KICK("Beine", "Nur die Beine arbeiten", listOf("Beide Arme lang nach vorn strecken, gern mit Brett", "Kleine, schnelle Schläge aus der Hüfte", "Die Füße locker lassen, die Knie fast gerade"), "Die Beine halten dich flach im Wasser, dann kostet jeder Zug weniger Kraft.", "beine"),
    BREATH("Atmen", "Zur Seite atmen, nicht nach oben", listOf("Ins Wasser ausatmen, die ganze Zeit", "Kopf mit der Schulter zur Seite drehen, ein Auge bleibt im Wasser", "Kurz einatmen, der Kopf geht vor dem Arm zurück"), "Wer den Kopf hebt, dessen Beine sinken. Zur Seite bleibst du flach.", "atmen"),
    CATCH_UP("Abschlag", "Eine Hand wartet vorn", listOf("Beide Arme lang nach vorn strecken", "Ein Arm zieht, der andere bleibt vorn liegen", "Erst wenn die Hände sich treffen, wechseln"), "Du gleitest länger und brauchst weniger Züge pro Bahn.", "abschlag"),
    SIDE("Lage", "Auf der Seite gleiten", listOf("Auf die Seite drehen, unterer Arm lang nach vorn", "Der obere Arm liegt am Körper, die Beine schlagen locker", "Nach einer halben Bahn die Seite wechseln"), "Du lernst, dich beim Ziehen zu drehen. Das schont die Schultern.", "seite"),
    COUNT("Zählen", "Züge je Bahn zählen", listOf("Eine Bahn normal schwimmen und die Züge zählen", "Nächste Bahn: ein Zug weniger, dafür länger gleiten", "Aufhören, wenn es sich gehetzt anfühlt"), "Weniger Züge bei gleichem Tempo heißt: Jeder Zug bringt dich weiter.", "kraul"),
}

enum class SwimGoal(val title: String, val short: String, val sub: String) {
    KM1("1.000 m am Stück", "1.000 m", "Immer längere Stücke, 8 Wochen"),
    FASTER("Schneller schwimmen", "schneller", "Kurze zügige Stücke, 8 Wochen"),
    STYLE("Schöner kraulen", "Technik", "Mehr Technik, weniger Züge, 8 Wochen");

    /** Hauptteil je Stufe. */
    internal val main: List<SwimSet> get() = when (this) {
        KM1 -> listOf(8 to 50 to 20, 5 to 100 to 30, 6 to 100 to 30, 4 to 150 to 30, 4 to 200 to 40, 3 to 300 to 45, 2 to 500 to 60, 1 to 1000 to 0).map { (a, p) -> SwimSet(SetKind.STEADY, a.first, a.second, p) }
        FASTER -> listOf(6 to 50 to 30, 8 to 50 to 30, 4 to 100 to 40, 10 to 50 to 30, 5 to 100 to 40, 12 to 50 to 20, 6 to 100 to 30, 1 to 400 to 0).map { (a, p) -> SwimSet(SetKind.FAST, a.first, a.second, p) }
        STYLE -> listOf(4 to 50 to 30, 6 to 50 to 30, 8 to 50 to 20, 4 to 100 to 30, 5 to 100 to 30, 3 to 200 to 40, 2 to 300 to 45, 1 to 400 to 0).map { (a, p) -> SwimSet(SetKind.STEADY, a.first, a.second, p) }
    }
    val size get() = main.size
}

/** Wie viel man jetzt schwimmt. */
enum class SwimLevel(val label: String) { LITTLE("bis 500 m"), MIDDLE("etwa 1.000 m"), MUCH("mehr") ;
    companion object { fun of(meters: Double?) = when { meters == null -> MIDDLE; meters < 700 -> LITTLE; meters < 1500 -> MIDDLE; else -> MUCH } }
}

/** Eine Einheit: einschwimmen, Technik, Hauptteil, ausschwimmen. [extra]: ein Stück mehr, weil es zuletzt leicht war. */
class SwimPlan(val goal: SwimGoal, val step: Int, val level: SwimLevel, val extra: Boolean, val drill: Drill) {
    val sets: List<SwimSet> = run {
        val m = goal.main[step.coerceIn(0, goal.size - 1)]
        val last = m.reps == 1
        val share = when (level) { SwimLevel.LITTLE -> .5 + .5 * step / (goal.size - 1); SwimLevel.MIDDLE -> 1.0; SwimLevel.MUCH -> 1.3 }
        val n = (if (last) 1 else Math.round(m.reps * share).toInt().coerceAtLeast(2)) + if (extra && !last && m.meters <= 200) 1 else 0
        val small = level == SwimLevel.LITTLE || last || m.meters >= 500
        val d = if (goal == SwimGoal.STYLE) (if (small) 4 else 6) else if (small) 2 else 4
        listOf(SwimSet(SetKind.WARM, 1, if (level == SwimLevel.LITTLE) 100 else 200), SwimSet(SetKind.DRILL, d, 50, 20, drill), m.copy(reps = n), SwimSet(SetKind.COOL, 1, if (small) 100 else 200))
    }
    val main get() = sets[2]
    val meters: Int = sets.sumOf { it.total }
    /** Geschätzte Dauer; [per100]: Sekunden je 100 m aus deinen bisherigen Malen. */
    fun minutes(per100: Double?): Int {
        val p = (per100 ?: 165.0).coerceIn(80.0, 300.0)
        val sec = meters / 100.0 * p + sets.sumOf { it.reps * it.pause } + 120
        return ((sec / 300).let { Math.round(it) } * 5).toInt().coerceAtLeast(10)
    }
    /** Zum Merken: „Ruhig, Abschlag, sechs Hunderter, locker“ */
    val words: String get() = "Ruhig, ${drill.label}, ${if (main.reps == 1) "${m(main.meters)} am Stück" else "${NUMBERS.getOrElse(main.reps) { "${main.reps}" }} ${PIECES[main.meters] ?: "mal ${main.meters}"}"}, locker"

    companion object {
        private val NUMBERS = listOf("null", "einmal", "zwei", "drei", "vier", "fünf", "sechs", "sieben", "acht", "neun", "zehn", "elf", "zwölf")
        private val PIECES = mapOf(50 to "Fünfziger", 100 to "Hunderter", 150 to "Hundertfünfziger", 200 to "Zweihunderter", 300 to "Dreihunderter", 500 to "Fünfhunderter")
        fun m(v: Int): String = String.format(java.util.Locale.GERMANY, "%,d m", v)
    }
}
