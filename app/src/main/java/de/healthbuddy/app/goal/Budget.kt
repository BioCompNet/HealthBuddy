package de.healthbuddy.app.goal

/**
 * Tagesbudget, überall gleich gerechnet (Startseite, Widget, Sprachbefehle):
 * Tagesziel ohne Sport plus der eingestellte Anteil der gemessenen Trainings-kcal.
 */
fun dayBudget(goalKcal: Int, workoutKcal: Double, creditPct: Int): Double = goalKcal + workoutKcal * creditPct / 100.0

/** Eingetippter Anteil („37“, „37 %“) als ganze Prozent; null, wenn er nicht zwischen 0 und 100 liegt. */
fun parseCreditPct(text: String): Int? = text.trim().removeSuffix("%").trim().toIntOrNull()?.takeIf { it in 0..100 }
