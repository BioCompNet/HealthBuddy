package de.healthbuddy.app.goal

/**
 * Tagesbudget, überall gleich gerechnet (Startseite, Widget, Sprachbefehle):
 * Tagesziel ohne Sport plus der eingestellte Anteil der gemessenen Trainings-kcal.
 */
fun dayBudget(goalKcal: Int, workoutKcal: Double, creditPct: Int): Double = goalKcal + workoutKcal * creditPct / 100.0
