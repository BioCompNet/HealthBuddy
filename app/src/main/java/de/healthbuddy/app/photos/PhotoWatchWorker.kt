package de.healthbuddy.app.photos

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import de.healthbuddy.app.MainActivity
import de.healthbuddy.app.Prefs
import de.healthbuddy.app.R
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.Duration
import kotlin.coroutines.resume

/**
 * Wird ausgelöst, sobald neue Bilder auf dem Handy landen. Prüft neue Kamerafotos
 * lokal (ML Kit Bilderkennung, ohne Internet) auf Essen und fragt per Benachrichtigung nach.
 * Die eigentliche Kalorien-Schätzung passiert erst, wenn man die Benachrichtigung antippt.
 */
class PhotoWatchWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val prefs = Prefs(applicationContext)
        if (!prefs.watchPhotos) return Result.success()
        if (!hasReadPermission(applicationContext)) {
            // Zugriff entzogen (oder nur "Fotos auswählen"): Schalter nicht weiter "an" zeigen
            prefs.watchPhotos = false
            return Result.success()
        }
        try {
            val since = prefs.lastPhotoCheckMs.takeIf { it > 0 } ?: (System.currentTimeMillis() - 60_000)
            val lastId = prefs.lastPhotoId
            val photos = newCameraPhotos(since).filter { it.first > lastId }
            var newest = since
            var newestId = lastId
            for ((id, addedMs) in photos) {
                newest = maxOf(newest, addedMs)
                newestId = maxOf(newestId, id)
                val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                val thumb = runCatching {
                    if (android.os.Build.VERSION.SDK_INT >= 29) {
                        applicationContext.contentResolver.loadThumbnail(uri, Size(512, 512), null)
                    } else {
                        // Android 9 kennt loadThumbnail nicht: verkleinert dekodieren
                        android.graphics.ImageDecoder.decodeBitmap(
                            android.graphics.ImageDecoder.createSource(applicationContext.contentResolver, uri),
                        ) { decoder, info, _ ->
                            val s = 512.0 / maxOf(info.size.width, info.size.height)
                            if (s < 1) decoder.setTargetSize((info.size.width * s).toInt().coerceAtLeast(1), (info.size.height * s).toInt().coerceAtLeast(1))
                            decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                        }
                    }
                }.getOrNull() ?: continue
                if (looksLikeFood(thumb)) notifyFood(uri, thumb, id.toInt())
            }
            // nur bis zum neuesten geprüften Foto vorrücken, nie auf "jetzt" (sonst gehen Fotos verloren,
            // die während der Prüfung oder als "pending" eingetroffen sind)
            prefs.lastPhotoCheckMs = newest
            prefs.lastPhotoId = newestId
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // ein Fehler darf die Kette nicht beenden (sonst kommt nie wieder eine Nachfrage)
        } finally {
            // Content-URI-Trigger gelten nur einmal: für das nächste Foto neu einplanen
            schedule(applicationContext, fromWorker = true)
        }
        return Result.success()
    }

    private fun newCameraPhotos(sinceMs: Long): List<Pair<Long, Long>> {
        val projection = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DATE_ADDED)
        // >= statt >: Fotos aus derselben Sekunde; doppelte filtert die ID. RELATIVE_PATH gibt es erst ab Android 10.
        val selection = if (Build.VERSION.SDK_INT >= 29) "${MediaStore.Images.Media.DATE_ADDED} >= ? AND ${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
        else "${MediaStore.Images.Media.DATE_ADDED} >= ? AND ${MediaStore.Images.Media.DATA} LIKE ?"
        val args = arrayOf((sinceMs / 1000).toString(), if (Build.VERSION.SDK_INT >= 29) "DCIM/%" else "%/DCIM/%")
        val out = mutableListOf<Pair<Long, Long>>()
        applicationContext.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, selection, args,
            "${MediaStore.Images.Media.DATE_ADDED} DESC",
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val dateCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            while (c.moveToNext() && out.size < 5) {
                out += c.getLong(idCol) to c.getLong(dateCol) * 1000
            }
        }
        return out
    }

    private suspend fun looksLikeFood(bitmap: Bitmap): Boolean {
        val labeler = ImageLabeling.getClient(ImageLabelerOptions.Builder().setConfidenceThreshold(0.55f).build())
        return try {
            suspendCancellableCoroutine { cont ->
                labeler.process(InputImage.fromBitmap(bitmap, 0))
                    .addOnSuccessListener { labels ->
                        cont.resume(labels.any { it.text.lowercase() in FOOD_LABELS })
                    }
                    .addOnFailureListener { cont.resume(false) }
            }
        } finally {
            labeler.close()
        }
    }

    private fun notifyFood(uri: android.net.Uri, thumb: Bitmap, id: Int) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(applicationContext)
        val open = Intent(applicationContext, MainActivity::class.java).apply {
            action = MainActivity.ACTION_ANALYZE_PHOTO
            data = uri
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val pi = PendingIntent.getActivity(
            applicationContext, id, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_food)
            .setContentTitle("Essen erkannt 🍽️")
            .setContentText("Soll ich das als Mahlzeit eintragen? Antippen zum Prüfen.")
            .setLargeIcon(thumb)
            .setStyle(NotificationCompat.BigPictureStyle().bigPicture(thumb))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(applicationContext).notify(id, n)
    }

    companion object {
        private const val WORK = "photo-watch"
        private const val CHANNEL = "food-photos"

        private val FOOD_LABELS = setOf(
            "food", "dish", "cuisine", "meal", "fast food", "baked goods", "bread", "dessert",
            "cake", "pizza", "salad", "fruit", "vegetable", "sandwich", "hamburger", "pasta",
            "soup", "breakfast", "lunch", "dinner", "snack", "cookie", "sushi", "meat", "noodle",
        )

        fun hasReadPermission(context: Context): Boolean {
            val perm = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES
            else Manifest.permission.READ_EXTERNAL_STORAGE
            return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }

        fun schedule(context: Context, fromWorker: Boolean = false) {
            val constraints = Constraints.Builder()
                .addContentUriTrigger(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true)
                .setTriggerContentUpdateDelay(Duration.ofSeconds(5))
                .setTriggerContentMaxDelay(Duration.ofSeconds(30))
                .build()
            val request = OneTimeWorkRequestBuilder<PhotoWatchWorker>().setConstraints(constraints).build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK,
                // aus dem laufenden Worker anhängen, sonst würde er sich selbst abbrechen
                if (fromWorker) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP,
                request,
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK)
        }

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL, "Essensfotos", NotificationManager.IMPORTANCE_DEFAULT).apply {
                        description = "Fragt nach, wenn ein neues Foto nach Essen aussieht"
                    }
                )
            }
        }
    }
}
