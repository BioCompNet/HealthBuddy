package de.healthbuddy.app.plan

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
import java.time.LocalDateTime
import java.time.LocalTime

/** Erinnert eine halbe Stunde vor der geplanten Schlafenszeit. Android darf ein paar Minuten später liefern. */
object BedReminder {
    const val BEFORE_MIN = 30
    private const val WORK = "bed-reminder"
    internal const val CHANNEL = "bed"

    /** Nächster Zeitpunkt der Erinnerung. */
    fun next(bedMin: Int, now: LocalDateTime): LocalDateTime {
        val t = now.toLocalDate().atTime(LocalTime.ofSecondOfDay(((bedMin - BEFORE_MIN + 1440) % 1440) * 60L))
        return if (t.isAfter(now)) t else t.plusDays(1)
    }

    fun schedule(context: Context, fromWorker: Boolean = false) {
        val bed = WeekPlan.fromJson(Prefs(context).weekPlanJson).bedMin
        val now = LocalDateTime.now()
        val request = OneTimeWorkRequestBuilder<BedReminderWorker>().setInitialDelay(Duration.between(now, next(bed, now))).build()
        // aus dem laufenden Worker anhängen, sonst würde er sich selbst abbrechen
        WorkManager.getInstance(context).enqueueUniqueWork(WORK, if (fromWorker) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(context: Context) { WorkManager.getInstance(context).cancelUniqueWork(WORK) }
}

class BedReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext
        val prefs = Prefs(c)
        if (!prefs.bedReminder) return Result.success()
        val bed = WeekPlan.fromJson(prefs.weekPlanJson).bedMin
        val allowed = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        // kam es viel zu spät (Handy war aus), lieber still bleiben
        val now = LocalTime.now().let { it.hour * 60 + it.minute }
        val late = (now - (bed - BedReminder.BEFORE_MIN) + 2880) % 1440
        if (allowed && late < 60) {
            c.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(BedReminder.CHANNEL, "Schlafenszeit", NotificationManager.IMPORTANCE_DEFAULT))
            val open = PendingIntent.getActivity(
                c, 71, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            @Suppress("MissingPermission")
            NotificationManagerCompat.from(c).notify(
                71,
                NotificationCompat.Builder(c, BedReminder.CHANNEL).setSmallIcon(R.drawable.ic_stat_food)
                    .setContentTitle("Um ${"%d:%02d".format(bed / 60, bed % 60)} Uhr ins Bett 🌙")
                    .setContentText("Noch eine halbe Stunde. Licht dimmen, Handy weglegen.")
                    .setContentIntent(open).setAutoCancel(true).build(),
            )
        }
        BedReminder.schedule(c, fromWorker = true)
        return Result.success()
    }
}
