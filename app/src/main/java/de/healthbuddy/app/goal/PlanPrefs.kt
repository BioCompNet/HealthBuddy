package de.healthbuddy.app.goal

import de.healthbuddy.app.Prefs

/** Liest die Antworten des Fragebogens aus den Einstellungen. */
fun Prefs.planInput(weightKg: Double?): PlanInput = PlanInput(
    sex = sex,
    age = age,
    heightCm = heightCm.toDouble(),
    weightKg = weightKg ?: startWeightKg.takeIf { it > 0 }?.toDouble() ?: 80.0,
    bodyFatPct = bodyFatPct.takeIf { it > 0 }?.toDouble(),
    activity = dailyActivity,
    sportSessionsPerWeek = sportSessions,
    sportMinutes = sportMinutes,
    direction = direction,
    targetKg = targetWeightKg.takeIf { it > 0 }?.toDouble() ?: (weightKg ?: 80.0),
    paceKgPerWeek = paceKgPerWeek.toDouble(),
    medicalCaution = medicalCaution,
    glp1 = glp1,
    eatingDisorder = eatingDisorder,
    strengthPerWeek = strengthPerWeek,
)

/** Speichert Antworten und Ergebnis. */
fun Prefs.applyPlan(input: PlanInput, plan: EnergyPlan) {
    // Neue Richtung = neuer Start für Meilensteine
    if (startWeightKg <= 0f || (planDone && direction != plan.direction)) {
        startWeightKg = input.weightKg.toFloat()
        celebratedKg = 0
    }
    sex = input.sex
    age = input.age
    heightCm = input.heightCm.toFloat()
    bodyFatPct = (input.bodyFatPct ?: 0.0).toFloat()
    dailyActivity = input.activity
    sportSessions = input.sportSessionsPerWeek
    sportMinutes = input.sportMinutes
    direction = plan.direction
    targetWeightKg = input.targetKg.toFloat()
    // das tatsächlich geplante Tempo (nach Deckel und Untergrenze)
    paceKgPerWeek = plan.paceKgPerWeek.toFloat()
    medicalCaution = input.medicalCaution
    glp1 = input.glp1
    eatingDisorder = input.eatingDisorder
    strengthPerWeek = input.strengthPerWeek
    planWeightKg = input.weightKg.toFloat()
    pendingAdjustKcal = 0
    dailyKcalGoal = plan.targetKcal
    planAdjustment = plan.adjustment
    planFloorKcal = plan.floorKcal
    planProteinG = plan.proteinG
    proteinGoalG = 0
    // erstes Nachjustieren frühestens nach 4 Wochen (Wasser und Glykogen am Anfang verfälschen sonst)
    lastAdjustDate = java.time.LocalDate.now().plusDays(14).toString()
    planDone = true
}
