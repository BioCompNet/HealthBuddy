package de.healthbuddy.app

import android.content.Context

/** Welche KI die Essens-Erkennung übernimmt. */
enum class AiProvider(val label: String) {
    AUTO("Automatisch (lokal, sonst Cloud)"),
    NANO("Nur lokal (Gemini Nano)"),
    CLOUD("Nur Cloud (Gemini API)"),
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

    var aiProvider: AiProvider
        get() = runCatching { AiProvider.valueOf(sp.getString("ai_provider", null) ?: "") }
            .getOrDefault(AiProvider.AUTO)
        set(value) = sp.edit().putString("ai_provider", value.name).apply()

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

    companion object {
        const val DEFAULT_TEXT_MODEL = "gemini-flash-lite-latest"
        const val DEFAULT_PHOTO_MODEL = "gemini-flash-latest"
    }
}
