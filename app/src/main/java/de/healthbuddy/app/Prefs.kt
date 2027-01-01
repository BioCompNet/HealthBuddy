package de.healthbuddy.app

import android.content.Context

/** Welche KI die Essens-Erkennung übernimmt. */
enum class AiProvider(val label: String) {
    AUTO("Automatisch (lokal, sonst Cloud)"),
    NANO("Nur lokal (Gemini Nano)"),
    CLOUD("Nur Cloud (Gemini API)"),
    GROQ("Groq für Text (schnell, kostenlos), Fotos lokal oder Gemini"),
}

/** Einfache Einstellungen der App. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("healthbuddy", Context.MODE_PRIVATE)

    /** Tagesbudget in kcal (was man essen möchte). */
    var dailyKcalGoal: Int
        get() = sp.getInt("daily_kcal_goal", 2000)
        set(value) = sp.edit().putInt("daily_kcal_goal", value).apply()

    /** Zielgewicht in kg, 0 = nicht gesetzt. */
    var targetWeightKg: Float
        get() = sp.getFloat("target_weight", 0f)
        set(value) = sp.edit().putFloat("target_weight", value).apply()

    /** Beim Öffnen der App sofort zuhören ("Hey Google, öffne HealthBuddy"). */
    var listenOnOpen: Boolean
        get() = sp.getBoolean("listen_on_open", true)
        set(value) = sp.edit().putBoolean("listen_on_open", value).apply()

    /** Ergebnis vorlesen und per "Ja"/"Nein" bestätigen lassen. */
    var voiceConfirm: Boolean
        get() = sp.getBoolean("voice_confirm", true)
        set(value) = sp.edit().putBoolean("voice_confirm", value).apply()

    /** Neue Kamerafotos auf Essen prüfen und nachfragen. */
    var watchPhotos: Boolean
        get() = sp.getBoolean("watch_photos", false)
        set(value) = sp.edit().putBoolean("watch_photos", value).apply()

    /** Zeitpunkt (ms) des zuletzt geprüften Kamerafotos. */
    var lastPhotoCheckMs: Long
        get() = sp.getLong("last_photo_check", 0L)
        set(value) = sp.edit().putLong("last_photo_check", value).apply()
    /** Größte schon geprüfte Foto-ID (damit Fotos derselben Sekunde nicht verloren gehen). */
    var lastPhotoId: Long
        get() = sp.getLong("last_photo_id", 0L)
        set(value) = sp.edit().putLong("last_photo_id", value).apply()

    var aiProvider: AiProvider
        get() = runCatching { AiProvider.valueOf(sp.getString("ai_provider", null) ?: "") }
            .getOrDefault(AiProvider.AUTO)
        set(value) = sp.edit().putString("ai_provider", value.name).apply()

    /** Groq-API-Schlüssel (console.groq.com), nie in der Datensicherung. */
    var groqApiKey: String
        get() = sp.getString("groq_key", "") ?: ""
        set(value) = sp.edit().putString("groq_key", value.trim()).apply()

    var groqModel: String
        get() = sp.getString("groq_model", null)?.takeIf { it.isNotBlank() } ?: de.healthbuddy.app.ai.GroqAnalyzer.DEFAULT_MODEL
        set(value) = sp.edit().putString("groq_model", value.trim()).apply()

    /** Unter 18: bestätigt, dass der Groq-Schlüssel einem Elternteil gehört (Groq verlangt 18+). */
    var groqParentKey: Boolean
        get() = sp.getBoolean("groq_parent_key", false)
        set(value) = sp.edit().putBoolean("groq_parent_key", value).apply()

    /** Darf Groq genutzt werden? Ab 18 immer, darunter nur mit Eltern-Schlüssel. */
    val groqAllowed: Boolean get() = age <= 0 || age >= 18 || groqParentKey

    /** Häkchen „Beim Start nicht mehr zeigen“ in der Anleitung für die kostenlose KI. */
    var guideHidden: Boolean
        get() = sp.getBoolean("guide_hidden", false)
        set(value) = sp.edit().putBoolean("guide_hidden", value).apply()

    /** Gemini-API-Schlüssel aus Google AI Studio. */
    var geminiApiKey: String
        get() = sp.getString("gemini_key", "") ?: ""
        set(value) = sp.edit().putString("gemini_key", value.trim()).apply()

    /** Cloud-Modell für Text (günstig). */
    var textModel: String
        get() = sp.getString("text_model", DEFAULT_TEXT_MODEL) ?: DEFAULT_TEXT_MODEL
        set(value) = sp.edit().putString("text_model", value.trim()).apply()

    /** Cloud-Modell für Fotos (genauer). */
    var photoModel: String
        get() = sp.getString("photo_model", DEFAULT_PHOTO_MODEL) ?: DEFAULT_PHOTO_MODEL
        set(value) = sp.edit().putString("photo_model", value.trim()).apply()

    /** Preise in US-Dollar je 1 Mio. Tokens, anpassbar, weil Google sie ändert. */
    var textPriceIn: Float
        get() = sp.getFloat("text_price_in", 0.25f)
        set(value) = sp.edit().putFloat("text_price_in", value).apply()
    var textPriceOut: Float
        get() = sp.getFloat("text_price_out", 1.50f)
        set(value) = sp.edit().putFloat("text_price_out", value).apply()
    var photoPriceIn: Float
        get() = sp.getFloat("photo_price_in", 1.50f)
        set(value) = sp.edit().putFloat("photo_price_in", value).apply()
    var photoPriceOut: Float
        get() = sp.getFloat("photo_price_out", 7.50f)
        set(value) = sp.edit().putFloat("photo_price_out", value).apply()

    /** Monatslimit für Cloud-Kosten in US-Dollar. */
    var monthlyLimitUsd: Float
        get() = sp.getFloat("monthly_limit", 5f)
        set(value) = sp.edit().putFloat("monthly_limit", value).apply()

    /** Tagesziele für die Ringe. */
    var stepGoal: Int
        get() = sp.getInt("step_goal", 10000)
        set(value) = sp.edit().putInt("step_goal", value).apply()
    var activeGoalKcal: Int
        get() = sp.getInt("active_goal", 300)
        set(value) = sp.edit().putInt("active_goal", value).apply()
    var sleepGoalHours: Float
        get() = sp.getFloat("sleep_goal", 8f)
        set(value) = sp.edit().putFloat("sleep_goal", value).apply()

    /** Eiweißziel in g pro Tag, 0 = automatisch (1,8 g je kg Zielgewicht). */
    var proteinGoalG: Int
        get() = sp.getInt("protein_goal", 0)
        set(value) = sp.edit().putInt("protein_goal", value).apply()

    /** Zuletzt eingetragene Sportarten (Schlüssel aus dem SportCatalog), neueste zuerst. */
    var recentSports: List<String>
        get() = sp.getString("recent_sports", "")!!.split(',').filter { it.isNotBlank() }
        set(value) = sp.edit().putString("recent_sports", value.joinToString(",")).apply()

    /** Ziel für Krafttrainings pro Woche. */
    var strengthPerWeek: Int
        get() = sp.getInt("strength_week", 2)
        set(value) = sp.edit().putInt("strength_week", value).apply()

    /** Wirksames Eiweißziel. */
    val effectiveProteinG: Int
        get() = proteinGoalG.takeIf { it > 0 }
            ?: planProteinG.takeIf { it > 0 }
            ?: targetWeightKg.takeIf { it > 0 }?.let { (it * 1.8f).toInt() }
            ?: 130

    /** Eiweißziel aus dem Fragebogen (0 = noch nicht berechnet). */
    var planProteinG: Int
        get() = sp.getInt("plan_protein", 0)
        set(value) = sp.edit().putInt("plan_protein", value).apply()

    /** Vorname für die Begrüßung (leer = ohne Namen). */
    var userName: String
        get() = sp.getString("user_name", "") ?: ""
        set(value) = sp.edit().putString("user_name", value.trim()).apply()

    /** Startgewicht für Meilensteine (0 = noch nicht bekannt, wird beim ersten Wert gesetzt). */
    var startWeightKg: Float
        get() = sp.getFloat("start_weight", 0f)
        set(value) = sp.edit().putFloat("start_weight", value).apply()

    /** Verschiebung für "Anderer Vorschlag" beim kleinen Schritt. */
    var stepShift: Int
        get() = sp.getInt("step_shift", 0)
        set(value) = sp.edit().putInt("step_shift", value).apply()

    /** Datum (ISO), an dem der kleine Schritt abgehakt wurde. */
    var stepDoneDate: String
        get() = sp.getString("step_done", "") ?: ""
        set(value) = sp.edit().putString("step_done", value).apply()

    /** Zuletzt gefeierter Meilenstein in kg Abnahme. */
    var celebratedKg: Int
        get() = sp.getInt("celebrated_kg", 0)
        set(value) = sp.edit().putInt("celebrated_kg", value).apply()

    // ---- Bedarfs-Fragebogen ----
    var planDone: Boolean
        get() = sp.getBoolean("plan_done", false)
        set(value) = sp.edit().putBoolean("plan_done", value).apply()
    var sex: de.healthbuddy.app.goal.Sex
        get() = runCatching { de.healthbuddy.app.goal.Sex.valueOf(sp.getString("sex", null) ?: "") }.getOrDefault(de.healthbuddy.app.goal.Sex.MALE)
        set(value) = sp.edit().putString("sex", value.name).apply()
    var age: Int
        get() = sp.getInt("age", 0)
        set(value) = sp.edit().putInt("age", value).apply()
    var heightCm: Float
        get() = sp.getFloat("height_cm", 0f)
        set(value) = sp.edit().putFloat("height_cm", value).apply()
    /** Körperfett in %, 0 = unbekannt. */
    var bodyFatPct: Float
        get() = sp.getFloat("body_fat", 0f)
        set(value) = sp.edit().putFloat("body_fat", value).apply()
    var dailyActivity: de.healthbuddy.app.goal.DailyActivity
        get() = runCatching { de.healthbuddy.app.goal.DailyActivity.valueOf(sp.getString("activity", null) ?: "") }.getOrDefault(de.healthbuddy.app.goal.DailyActivity.SITTING)
        set(value) = sp.edit().putString("activity", value.name).apply()
    var sportSessions: Int
        get() = sp.getInt("sport_sessions", 2)
        set(value) = sp.edit().putInt("sport_sessions", value).apply()
    var sportMinutes: Int
        get() = sp.getInt("sport_minutes", 45)
        set(value) = sp.edit().putInt("sport_minutes", value).apply()
    var direction: de.healthbuddy.app.goal.GoalDirection
        get() = runCatching { de.healthbuddy.app.goal.GoalDirection.valueOf(sp.getString("direction", null) ?: "") }.getOrDefault(de.healthbuddy.app.goal.GoalDirection.LOSE)
        set(value) = sp.edit().putString("direction", value.name).apply()
    var paceKgPerWeek: Float
        get() = sp.getFloat("pace", 0.5f)
        set(value) = sp.edit().putFloat("pace", value).apply()
    var medicalCaution: Boolean
        get() = sp.getBoolean("medical_caution", false)
        set(value) = sp.edit().putBoolean("medical_caution", value).apply()
    var eatingDisorder: Boolean
        get() = sp.getBoolean("eating_disorder", false)
        set(value) = sp.edit().putBoolean("eating_disorder", value).apply()
    var glp1: Boolean
        get() = sp.getBoolean("glp1", false)
        set(value) = sp.edit().putBoolean("glp1", value).apply()
    /** Geplante Änderung je Tag (negativ = Defizit), für das Nachjustieren. */
    var planAdjustment: Int
        get() = sp.getInt("plan_adjust", -500)
        set(value) = sp.edit().putInt("plan_adjust", value).apply()
    /** Untergrenze für das Tagesziel. */
    var planFloorKcal: Int
        get() = sp.getInt("plan_floor", 1500)
        set(value) = sp.edit().putInt("plan_floor", value).apply()
    /** Anteil der Sport-kcal der Uhr, der an Trainingstagen gutgeschrieben wird: 0 bis 100, frei wählbar. */
    var sportCreditPct: Int
        get() = sp.getInt("sport_credit", 50).coerceIn(0, 100)
        set(value) = sp.edit().putInt("sport_credit", value.coerceIn(0, 100)).apply()
    /** Letztes Nachjustieren (ISO-Datum) und die Erklärung dazu. */
    var lastAdjustDate: String
        get() = sp.getString("last_adjust", "") ?: ""
        set(value) = sp.edit().putString("last_adjust", value).apply()
    var lastAdjustText: String
        get() = sp.getString("last_adjust_text", "") ?: ""
        set(value) = sp.edit().putString("last_adjust_text", value).apply()
    /** Tagesziel laut Formel beim letzten Fragebogen (um Gelerntes beim Neu-Ausfüllen zu behalten). */
    var planFormulaKcal: Int
        get() = sp.getInt("plan_formula_kcal", 0)
        set(value) = sp.edit().putInt("plan_formula_kcal", value).apply()
    /** Tagesziel, gegen das der offene Vorschlag gerechnet wurde. */
    var pendingAdjustBase: Int
        get() = sp.getInt("pending_adjust_base", 0)
        set(value) = sp.edit().putInt("pending_adjust_base", value).apply()
    /** Vorgeschlagenes neues Tagesziel (0 = kein offener Vorschlag). */
    var pendingAdjustKcal: Int
        get() = sp.getInt("pending_adjust", 0)
        set(value) = sp.edit().putInt("pending_adjust", value).apply()
    /** Gewicht, mit dem Eiweiß und Untergrenze zuletzt berechnet wurden. */
    var planWeightKg: Float
        get() = sp.getFloat("plan_weight", 0f)
        set(value) = sp.edit().putFloat("plan_weight", value).apply()
    /** Hinweis zum Nachjustieren gesehen. */
    var adjustSeen: Boolean
        get() = sp.getBoolean("adjust_seen", true)
        set(value) = sp.edit().putBoolean("adjust_seen", value).apply()

    // ---- Darstellung ----
    /** Einfach-Modus: nur Kalorienring, Mahlzeiten und kleiner Schritt. */
    var simpleMode: Boolean
        get() = sp.getBoolean("simple_mode", false)
        set(value) = sp.edit().putBoolean("simple_mode", value).apply()
    /** Mahlzeiten-Karte auf der Startseite ganz zugeklappt. */
    var mealsCollapsed: Boolean
        get() = sp.getBoolean("meals_collapsed", false)
        set(value) = sp.edit().putBoolean("meals_collapsed", value).apply()
    /** Farbschema (Name aus ThemeChoice). */
    var themeChoice: String
        get() = sp.getString("theme_choice", "AUTO") ?: "AUTO"
        set(value) = sp.edit().putString("theme_choice", value).apply()
    /** Design der ganzen App (Name aus AppDesign). */
    var designChoice: String
        get() = sp.getString("design_choice", "CLASSIC") ?: "CLASSIC"
        set(value) = sp.edit().putString("design_choice", value).apply()
    /** Anordnung der Kacheln im Design „Bausteine“ (ui/design/Board). */
    var boardText: String
        get() = sp.getString("board", "") ?: ""
        set(value) = sp.edit().putString("board", value).apply()
    /** Kacheln je Bereich im Design „Kachelrad“ (ui/design/Boards). */
    var wheelBoards: String
        get() = sp.getString("wheel_boards", "") ?: ""
        set(value) = sp.edit().putString("wheel_boards", value).apply()
    /** Sterne auf der Seite „Starten“, mit Komma getrennt (ui/design/Starten). */
    var startStars: String
        get() = sp.getString("start_stars", "") ?: ""
        set(value) = sp.edit().putString("start_stars", value).apply()
    /** Wochenplan mit Essen, Sport, Schlafzeiten und Einkaufsliste (plan/WeekPlan). */
    var weekPlanJson: String
        get() = sp.getString("week_plan", "") ?: ""
        set(value) = sp.edit().putString("week_plan", value).apply()
    /** Abends ans Schlafengehen erinnern. */
    var bedReminder: Boolean
        get() = sp.getBoolean("bed_reminder", false)
        set(value) = sp.edit().putBoolean("bed_reminder", value).apply()
    /** Dehnen: Ansage, eigenes Programm, Länge und Tage (stretch/StretchState). */
    var stretch: String
        get() = sp.getString("stretch", "") ?: ""
        set(value) = sp.edit().putString("stretch", value).apply()
    /** Gym: Pläne, Trainings mit allen Sätzen und das laufende Training (gym/GymState). */
    var gym: String
        get() = sp.getString("gym", "") ?: ""
        set(value) = sp.edit().putString("gym", value).apply()
    /** Lauf- und Schwimmtrainer (trainer/TrainerState). */
    var trainer: String
        get() = sp.getString("trainer", "") ?: ""
        set(value) = sp.edit().putString("trainer", value).apply()
    var stretchReminder: Boolean
        get() = sp.getBoolean("stretch_reminder", false)
        set(value) = sp.edit().putBoolean("stretch_reminder", value).apply()
    var stretchReminderMin: Int
        get() = sp.getInt("stretch_reminder_min", 7 * 60)
        set(value) = sp.edit().putInt("stretch_reminder_min", value).apply()
    /** Gestrichelten Vorher-Umriss am Avatar zeigen. */
    var showPreviousOutline: Boolean
        get() = sp.getBoolean("show_prev_outline", true)
        set(value) = sp.edit().putBoolean("show_prev_outline", value).apply()
    /** Schrittziel automatisch aus dem eigenen Schnitt. */
    var stepGoalAuto: Boolean
        get() = sp.getBoolean("step_auto", true)
        set(value) = sp.edit().putBoolean("step_auto", value).apply()
    /** Ausdauer-Ziel in Minuten pro Woche (WHO: 150). */
    var enduranceMinutesGoal: Int
        get() = sp.getInt("endurance_goal", 150)
        set(value) = sp.edit().putInt("endurance_goal", value).apply()

    /** Rechte für Gesamt-kcal/Strecke schon einmal über „Neu laden“ angefragt. */
    var askedWorkoutPerms: Boolean
        get() = sp.getBoolean("asked_workout_perms", false)
        set(value) = sp.edit().putBoolean("asked_workout_perms", value).apply()

    /** Stimmung und Zyklus (mind/MindLog) und was damit geschehen darf (mind/MindSettings). */
    /** Eigene Angaben zu Trainings: Strecke, Schwimmstil, „Wie war es?“ */
    var trainingNotes: String
        get() = sp.getString("training_notes", "") ?: ""
        set(value) = sp.edit().putString("training_notes", value).apply()

    var mindLog: String
        get() = sp.getString("mind_log", "") ?: ""
        set(value) = sp.edit().putString("mind_log", value).apply()
    var mindSettings: String
        get() = sp.getString("mind_settings", "") ?: ""
        set(value) = sp.edit().putString("mind_settings", value).apply()

    /** Eigene Stückgewichte („zimtstern=12.0;…“). */
    var waterLog: String
        get() = sp.getString("water_log", "") ?: ""
        set(value) = sp.edit().putString("water_log", value).apply()

    /** Von der KI geschätzte, gespeicherte Einträge, die abends geprüft werden sollen: [{n, t}]. */
    var toReview: String
        get() = sp.getString("to_review", "") ?: ""
        set(value) = sp.edit().putString("to_review", value).apply()

    /** Aus Korrekturen gelernte Lebensmittel (food/Learned). */
    var learnedFoods: String
        get() = sp.getString("learned_foods", "") ?: ""
        set(value) = sp.edit().putString("learned_foods", value).apply()

    var customPieces: String
        get() = sp.getString("custom_pieces", "") ?: ""
        set(value) = sp.edit().putString("custom_pieces", value).apply()

    /** Lieblingsessen als JSON-Liste. */
    var favoritesJson: String
        get() = sp.getString("favorites", "[]") ?: "[]"
        set(value) = sp.edit().putString("favorites", value).apply()

    /** „Meine Gerichte“ als JSON (food/Dishes). */
    var dishesJson: String
        get() = sp.getString("dishes", "[]") ?: "[]"
        set(value) = sp.edit().putString("dishes", value).apply()

    /** Das ganze Tagebuch wurde einmal nach Gerichten durchsucht; danach reichen die letzten Wochen. */
    var dishesScanned: Boolean
        get() = sp.getBoolean("dishes_scanned", false)
        set(value) = sp.edit().putBoolean("dishes_scanned", value).apply()

    /** Gesammeltes, noch nicht eingetragenes Essen (food/Basket). */
    var basketJson: String
        get() = sp.getString("basket", "") ?: ""
        set(value) = sp.edit().putString("basket", value).apply()

    // ---- Neue Funktionen (Rezepte, Coach, Fasten) ----
    /** Eigene Rezepte als JSON (food/Recipes). */
    var recipesJson: String
        get() = sp.getString("recipes", "[]") ?: "[]"
        set(value) = sp.edit().putString("recipes", value).apply()
    /** Selbst angelegte Lebensmittel mit Werten je 100 g als JSON (food/OwnFoods). */
    var ownFoodsJson: String
        get() = sp.getString("own_foods", "[]") ?: "[]"
        set(value) = sp.edit().putString("own_foods", value).apply()
    /** Verlauf des KI-Coach-Chats (letzte Nachrichten) als JSON. */
    var coachChat: String
        get() = sp.getString("coach_chat", "[]") ?: "[]"
        set(value) = sp.edit().putString("coach_chat", value).apply()
    /** Fastenfenster-Timer anzeigen (freiwillig, aus = Standard). */
    var fastingEnabled: Boolean
        get() = sp.getBoolean("fasting_on", false)
        set(value) = sp.edit().putBoolean("fasting_on", value).apply()
    /** Fastenziel in Stunden (12, 14, 16, 18). */
    var fastingHours: Int
        get() = sp.getInt("fasting_hours", 16)
        set(value) = sp.edit().putInt("fasting_hours", value).apply()

    companion object {
        const val DEFAULT_TEXT_MODEL = "gemini-flash-lite-latest"
        const val DEFAULT_PHOTO_MODEL = "gemini-flash-latest"
    }
}
