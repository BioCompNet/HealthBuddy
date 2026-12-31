package de.healthbuddy.app.ui.design

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import de.healthbuddy.app.stretch.Move
import de.healthbuddy.app.stretch.Shot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/** Die Modellpuppe beim Dehnen: vorab gerenderte Bilder, je Übung eine Datei in assets/dehnen und assets/kraft (gebaut mit packen.py). */

/** Breite zu Höhe der Bilder. */
internal const val FIGURE_ASPECT = 644f / 598f

/** Eine Datei: Anzahl Bilder für den Weg hinein, Anzahl für den Atem, alle Längen, dann die WebP-Bilder hintereinander. */
internal class Film(private val data: ByteArray, private val loop: Boolean) {
    val enter: Int; val breath: Int
    private val from: IntArray
    init {
        val b = ByteBuffer.wrap(data); enter = b.int; breath = b.int
        val sizes = IntArray(enter + breath) { b.int }
        from = IntArray(sizes.size + 1).also { it[0] = b.position(); sizes.forEachIndexed { i, n -> it[i + 1] = it[i] + n } }
    }
    val size get() = enter + breath
    // Ein Bild braucht entpackt 1,5 MB: nur die Nachbarn behalten
    private val cache = object : LinkedHashMap<Int, ImageBitmap>(20, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<Int, ImageBitmap>?) = size > KEEP }

    fun cached(i: Int): ImageBitmap? = synchronized(cache) { cache[i] }
    fun load(i: Int): ImageBitmap? = cached(i) ?: BitmapFactory.decodeByteArray(data, from[i], from[i + 1] - from[i])?.asImageBitmap()?.also { synchronized(cache) { cache[i] = it } }

    /** Stelle im Film; der Atem schließt nahtlos an den Weg hinein an. */
    fun position(s: Shot): Float = if (s.enter < 1f) s.enter * enter else enter + s.breath * if (loop) breath else breath - 1
    fun wrap(i: Int): Int = if (i < size) i.coerceAtLeast(0) else if (loop) enter + (i - enter) % breath else size - 1

    companion object {
        private const val KEEP = 14
        fun open(c: Context, path: String, loop: Boolean): Film? = runCatching { Film(c.assets.open("$path.film").use { it.readBytes() }, loop) }.getOrNull()
    }
}

/** Die Figur macht die Übung vor. Zwischen zwei Bildern wird weich überblendet. */
@Composable
internal fun Figure(move: Move, shot: Shot, modifier: Modifier = Modifier) = Figure("dehnen/${move.name.lowercase()}", shot, modifier, move == Move.SHOULDERS)

@Composable
internal fun Figure(path: String, shot: Shot, modifier: Modifier = Modifier, loop: Boolean = false) {
    val c = LocalContext.current
    val film = remember(path) { Film.open(c, path, loop) } ?: return
    val at = film.position(shot); val i = film.wrap(at.toInt()); val j = film.wrap(at.toInt() + 1)
    var loaded by remember(film) { mutableIntStateOf(0) }
    LaunchedEffect(film, i) { withContext(Dispatchers.Default) { listOf(i, j, film.wrap(j + 1), film.wrap(j + 2), film.wrap(i - 1), film.wrap(i - 2)).forEach { film.load(it) } }; loaded++ }
    val last = remember(film) { arrayOfNulls<ImageBitmap>(1) }
    val a = loaded.let { film.cached(i) } ?: last[0] ?: film.load(i) ?: return
    last[0] = a
    val b = film.cached(j); val f = if (b == null) 0f else at - at.toInt()
    Canvas(modifier.graphicsLayer { scaleX = if (shot.mirrored) -1f else 1f; alpha = shot.alpha; compositingStrategy = CompositingStrategy.Offscreen }) {
        val s = minOf(size.width / a.width, size.height / a.height); val w = a.width * s; val h = a.height * s
        val o = IntOffset(((size.width - w) / 2).roundToInt(), (size.height - h).roundToInt()); val z = IntSize(w.roundToInt(), h.roundToInt())
        drawImage(a, dstOffset = o, dstSize = z, alpha = 1 - f)
        if (b != null && f > 0f) drawImage(b, dstOffset = o, dstSize = z, alpha = f, blendMode = BlendMode.Plus)
    }
}

/** Standbild für die Kacheln, eng beschnitten. */
@Composable
internal fun FigureStill(move: Move, modifier: Modifier = Modifier) = FigureStill("dehnen/${move.name.lowercase()}", modifier)

@Composable
internal fun FigureStill(path: String, modifier: Modifier = Modifier) {
    val c = LocalContext.current
    val img = remember(path) { runCatching { c.assets.open("$path.webp").use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull() } ?: return
    Image(img, null, modifier, alignment = Alignment.BottomCenter, contentScale = ContentScale.Fit)
}
