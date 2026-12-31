package de.healthbuddy.app.stretch

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.healthbuddy.app.MainActivity
import de.healthbuddy.app.Prefs
import de.healthbuddy.app.R
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Erinnert täglich zur gewählten Zeit ans Dehnen, außer man hat an dem Tag schon gedehnt. Android darf ein paar Minuten später liefern. */
object StretchReminder {
    private const val WORK = "stretch-reminder"
    internal const val CHANNEL = "stretch"

    fun next(min: Int, now: LocalDateTime): LocalDateTime = now.toLocalDate().atTime(LocalTime.ofSecondOfDay(min * 60L)).let { if (it.isAfter(now)) it else it.plusDays(1) }

    /** Plant die nächste Erinnerung oder nimmt sie weg, wenn sie aus ist. */
    fun schedule(context: Context, fromWorker: Boolean = false) {
        val p = Prefs(context)
        if (!p.stretchReminder) { WorkManager.getInstance(context).cancelUniqueWork(WORK); return }
        val now = LocalDateTime.now()
        val request = OneTimeWorkRequestBuilder<StretchReminderWorker>().setInitialDelay(Duration.between(now, next(p.stretchReminderMin, now))).build()
        // aus dem laufenden Worker anhängen, sonst würde er sich selbst abbrechen
        WorkManager.getInstance(context).enqueueUniqueWork(WORK, if (fromWorker) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.REPLACE, request)
    }
}

class StretchReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext
        val prefs = Prefs(c)
        if (!prefs.stretchReminder) return Result.success()
        val allowed = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        // kam es viel zu spät (Handy war aus), lieber still bleiben
        val late = (LocalTime.now().let { it.hour * 60 + it.minute } - prefs.stretchReminderMin + 1440) % 1440
        val done = LocalDate.now() in StretchState.fromJson(prefs.stretch).days
        if (allowed && late < 60 && !done) {
            c.getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(StretchReminder.CHANNEL, "Dehnen", NotificationManager.IMPORTANCE_DEFAULT))
            val open = PendingIntent.getActivity(
                c, 72, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            @Suppress("MissingPermission")
            NotificationManagerCompat.from(c).notify(
                72,
                NotificationCompat.Builder(c, StretchReminder.CHANNEL).setSmallIcon(R.drawable.ic_stat_food).setContentTitle("Zeit zum Dehnen 🙆")
                    .setContentText("Fünf Minuten reichen. Du findest es unter Sport.").setContentIntent(open).setAutoCancel(true).build(),
            )
        }
        StretchReminder.schedule(c, fromWorker = true)
        return Result.success()
    }
}
