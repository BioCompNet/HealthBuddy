package de.healthbuddy.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import de.healthbuddy.app.MainActivity
import de.healthbuddy.app.R

/** Homescreen-Widget: übrige Kalorien und zwei große Knöpfe (Sprechen, Foto). */
class QuickAddWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, views(context)) }
    }

    companion object {
        private fun launch(context: Context, action: String, code: Int): PendingIntent =
            PendingIntent.getActivity(
                context, code,
                Intent(context, MainActivity::class.java).setAction(action)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        private fun views(context: Context): RemoteViews {
            val sp = context.getSharedPreferences("healthbuddy", Context.MODE_PRIVATE)
            // Wert von gestern nicht als heute zeigen
            val fresh = sp.getString("widget_date", "") == java.time.LocalDate.now().toString()
            val remaining = if (fresh) sp.getInt("widget_remaining", Int.MIN_VALUE) else Int.MIN_VALUE
            val gain = sp.getString("direction", "") == "GAIN"
            return RemoteViews(context.packageName, R.layout.widget_quick).apply {
                setTextViewText(
                    R.id.widget_remaining,
                    when {
                        remaining == Int.MIN_VALUE -> "HealthBuddy"
                        gain && remaining > 0 -> "Noch $remaining kcal bis zum Ziel"
                        gain -> "Tagesziel erreicht ✓"
                        remaining >= 0 -> "Noch $remaining kcal frei"
                        else -> "${-remaining} kcal über Plan"
                    },
                )
                setOnClickPendingIntent(R.id.widget_speak, launch(context, MainActivity.ACTION_VOICE_FOOD, 1))
                setOnClickPendingIntent(R.id.widget_photo, launch(context, MainActivity.ACTION_PHOTO_FOOD, 2))
                setOnClickPendingIntent(R.id.widget_remaining, launch(context, Intent.ACTION_MAIN, 3))
            }
        }

        /** Von der App aufgerufen, wenn sich die Tagesbilanz geändert hat. */
        fun update(context: Context, remainingKcal: Int) {
            context.getSharedPreferences("healthbuddy", Context.MODE_PRIVATE)
                .edit().putInt("widget_remaining", remainingKcal)
                .putString("widget_date", java.time.LocalDate.now().toString()).apply()
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, QuickAddWidget::class.java))
            ids.forEach { manager.updateAppWidget(it, views(context)) }
        }
    }
}
