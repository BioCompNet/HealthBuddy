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
            val remaining = context.getSharedPreferences("healthbuddy", Context.MODE_PRIVATE)
                .getInt("widget_remaining", Int.MIN_VALUE)
            return RemoteViews(context.packageName, R.layout.widget_quick).apply {
                setTextViewText(
                    R.id.widget_remaining,
                    if (remaining == Int.MIN_VALUE) "HealthBuddy" else "Noch $remaining kcal übrig",
                )
                setOnClickPendingIntent(R.id.widget_speak, launch(context, MainActivity.ACTION_VOICE_FOOD, 1))
                setOnClickPendingIntent(R.id.widget_photo, launch(context, MainActivity.ACTION_PHOTO_FOOD, 2))
                setOnClickPendingIntent(R.id.widget_remaining, launch(context, Intent.ACTION_MAIN, 3))
            }
        }

        /** Von der App aufgerufen, wenn sich die Tagesbilanz geändert hat. */
        fun update(context: Context, remainingKcal: Int) {
            context.getSharedPreferences("healthbuddy", Context.MODE_PRIVATE)
                .edit().putInt("widget_remaining", remainingKcal).apply()
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, QuickAddWidget::class.java))
            ids.forEach { manager.updateAppWidget(it, views(context)) }
        }
    }
}
