package de.healthbuddy.app.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import de.healthbuddy.app.MainActivity
import de.healthbuddy.app.R

/** Ergebnis der Installation und, nach dem Update, die Nachricht zum Wiederöffnen. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_MY_PACKAGE_REPLACED -> notifyDone(context)
            ACTION_STATUS -> when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                    else @Suppress("DEPRECATION") (intent.getParcelableExtra(Intent.EXTRA_INTENT) as? Intent)
                    runCatching { context.startActivity(confirm!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onFailure { AppUpdater.installFailed("Android hat die Bestätigung nicht geöffnet. Bitte noch einmal versuchen.") }
                }
                PackageInstaller.STATUS_SUCCESS -> Unit
                PackageInstaller.STATUS_FAILURE_ABORTED -> AppUpdater.installFailed(null)
                PackageInstaller.STATUS_FAILURE_STORAGE -> AppUpdater.installFailed("Auf dem Handy ist zu wenig Speicher frei.")
                PackageInstaller.STATUS_FAILURE_BLOCKED -> AppUpdater.installFailed(
                    "Android hat die Installation blockiert. Vielleicht musst du nicht geprüfte Apps in den Android-Einstellungen freischalten.",
                )
                PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                    AppUpdater.installFailed("Diese Version passt nicht zur installierten App.")
                else -> AppUpdater.installFailed("Android konnte das Update nicht installieren.")
            }
        }
    }

    private fun notifyDone(context: Context) {
        val nm = NotificationManagerCompat.from(context)
        if (!nm.areNotificationsEnabled()) return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "App-Updates", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_food)
            .setContentTitle("HealthBuddy ist aktuell ✨")
            .setContentText("Antippen zum Öffnen.")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { @Suppress("MissingPermission") nm.notify(NOTIFICATION, n) }
    }

    companion object {
        const val ACTION_STATUS = "de.healthbuddy.app.UPDATE_STATUS"
        private const val CHANNEL = "app-updates"
        private const val NOTIFICATION = 990_001
    }
}
