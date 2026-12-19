package de.healthbuddy.app

import android.content.Context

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
}
