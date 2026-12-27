package de.healthbuddy.app.photos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import java.io.File
import java.time.LocalDate

/** Ein Fortschrittsfoto (liegt nur in der App, nicht in der Galerie). */
data class ProgressPhoto(val file: File, val date: LocalDate) {
    val id: String get() = file.name
}

/**
 * Fortschrittsfotos im privaten App-Speicher (files/progress). Sie erscheinen nicht in Google Fotos,
 * werden aber mit der Android-Sicherung und beim Umzug aufs neue Handy mitgenommen.
 */
class ProgressPhotos(context: Context) {
    private val app = context.applicationContext
    internal val dir = File(app.filesDir, "progress").apply { mkdirs() }

    fun all(): List<ProgressPhoto> = dir.listFiles { f -> f.extension == "jpg" }.orEmpty()
        .mapNotNull { f -> runCatching { ProgressPhoto(f, LocalDate.parse(f.name.take(10))) }.getOrNull() }
        .sortedBy { it.file.name }

    /** Foto verkleinert (max. 1600 px) speichern; Drehung aus den Kameradaten übernimmt ImageDecoder. */
    fun add(uri: Uri, date: LocalDate = LocalDate.now()): ProgressPhoto {
        val bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(app.contentResolver, uri)) { decoder, info, _ ->
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > MAX_SIDE) {
                val f = MAX_SIDE.toFloat() / longest
                decoder.setTargetSize((info.size.width * f).toInt(), (info.size.height * f).toInt())
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val file = File(dir, "${date}_${System.currentTimeMillis()}.jpg")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        return ProgressPhoto(file, date)
    }

    fun delete(p: ProgressPhoto) { p.file.delete() }

    /** Kleines Vorschaubild zum Anzeigen. */
    fun load(p: ProgressPhoto, maxSide: Int = 900): Bitmap? = runCatching {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(p.file)) { decoder, info, _ ->
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > maxSide) {
                val f = maxSide.toFloat() / longest
                decoder.setTargetSize((info.size.width * f).toInt(), (info.size.height * f).toInt())
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }.getOrNull()

    /** Leere Datei für die Kamera-App (wird nach dem Foto gelesen und gelöscht). */
    fun cameraTarget(): Pair<File, Uri> {
        val camDir = File(app.cacheDir, "camera").apply { mkdirs() }
        val f = File(camDir, "shot_${System.currentTimeMillis()}.jpg")
        return f to androidx.core.content.FileProvider.getUriForFile(app, "${app.packageName}.files", f)
    }

    companion object {
        const val MAX_SIDE = 1600
        /** Ein Foto pro Monat reicht; ab 28 Tagen ist das nächste fällig. */
        const val DUE_DAYS = 28L
    }
}
