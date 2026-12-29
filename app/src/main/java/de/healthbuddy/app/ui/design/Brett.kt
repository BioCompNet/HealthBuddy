package de.healthbuddy.app.ui.design

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Crop169
import androidx.compose.material.icons.rounded.CropPortrait
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Sichtbarer Ausschnitt eines Bretts: Beim Ziehen an den Rand läuft es weiter. */
internal class Port(val scroll: ScrollState) { var top = 0f; var bottom = 0f }
@Composable internal fun rememberPort(): Port { val s = rememberScrollState(); return remember(s) { Port(s) } }
internal fun Modifier.port(p: Port) = onGloballyPositioned { val b = it.boundsInRoot(); p.top = b.top; p.bottom = b.bottom }

/** Größen, die eine Kachel haben kann. */
internal class TileSize(val label: String, val w: Int, val h: Int, val icon: ImageVector)
internal val SIZES = listOf(TileSize("Klein", 1, 1, Icons.Rounded.CropSquare), TileSize("Breit", 2, 1, Icons.Rounded.Crop169), TileSize("Hoch", 1, 2, Icons.Rounded.CropPortrait), TileSize("Groß", 2, 2, Icons.Rounded.Fullscreen))
internal fun sizesFor(maxH: Int) = if (maxH > 2) SIZES + TileSize("Höher", 1, 3, Icons.Rounded.Height) else SIZES

/**
 * Kacheln im zweispaltigen Raster. Gedrückt halten greift eine Kachel, sofort und ohne eigene Seite: [onHold] schaltet das Umbauen ein.
 * Beim Umbauen wählt ein Tipp eine Kachel aus, statt sie zu öffnen. [hidden]: so viel deckt unten das Rad ab.
 */
@Composable
internal fun <K : Enum<K>> TileBoard(
    board: Board<K>, edit: Boolean, chosen: K?, port: Port, unit: Int, ink: Color, radius: Int, hidden: Int = 0, onHold: (K) -> Unit, onChoose: (K?) -> Unit, onMove: (Board<K>) -> Unit, name: (K) -> String, tile: @Composable (Tile<K>) -> Unit,
) {
    val dens = LocalDensity.current; val haptic = LocalHapticFeedback.current
    var held by remember { mutableStateOf<K?>(null) }
    var pos by remember { mutableStateOf(Offset.Zero) }
    var dragged by remember { mutableStateOf(false) }
    var grip by remember { mutableStateOf<Board<K>?>(null) }
    val top = remember { floatArrayOf(0f) }; val last = remember { longArrayOf(0L) }
    val now by rememberUpdatedState(board); val move by rememberUpdatedState(onMove); val hold by rememberUpdatedState(onHold)
    BoxWithConstraints(Modifier.fillMaxWidth().height((board.rows * (unit + SPACE)).dp).onGloballyPositioned { top[0] = it.positionInRoot().y }) {
        val col = (maxWidth - SPACE.dp) / 2; val full = maxWidth
        val stepX = with(dens) { (col + SPACE.dp).toPx() }; val stepY = with(dens) { (unit + SPACE).dp.toPx() }
        val cover = with(dens) { hidden.dp.toPx() }; val pull = with(dens) { 6.dp.toPx() }; val gap = with(dens) { SPACE.dp.toPx() }
        fun size(t: Tile<K>) = Offset(stepX * t.w - gap, stepY * t.h - gap)
        // Die Mitte der gezogenen Kachel bestimmt ihren Platz, gerechnet immer von der Anordnung beim Greifen aus
        fun settle() {
            val k = held ?: return; val mine = now.tiles.firstOrNull { it.kind == k } ?: return
            val time = System.currentTimeMillis(); if (time - last[0] < 120) return
            last[0] = time
            val c = pos + size(mine) / 2f; val x = (c.x + gap / 2) / stepX; val y = (c.y + gap / 2) / stepY
            val best = (grip ?: now).place(k, x, y)
            if (best != now && best.away(k, x, y) < now.away(k, x, y) - .15f) move(best)
        }
        LaunchedEffect(held) {
            while (held != null) {
                withFrameNanos { }
                val mine = now.tiles.firstOrNull { it.kind == held } ?: break
                if (!dragged) continue
                val y = top[0] + pos.y
                val by = if (y < port.top) port.scroll.dispatchRawDelta(-pull) else if (y + size(mine).y > port.bottom - cover) port.scroll.dispatchRawDelta(pull) else 0f
                if (by != 0f) pos += Offset(0f, by)
                settle()
            }
        }
        val picked = board.spots().firstOrNull { it.tile.kind == chosen }
        // Die gewählte Kachel soll ganz zu sehen sein, auch wenn sie gerade gewachsen ist
        LaunchedEffect(picked, held) {
            if (!edit || picked == null || held != null) return@LaunchedEffect
            delay(260)
            val y = top[0] + stepY * picked.row; val low = y + size(picked.tile).y - (port.bottom - cover)
            if (low > 0) port.scroll.animateScrollBy(minOf(low, y - port.top)) else if (y < port.top) port.scroll.animateScrollBy(y - port.top)
        }
        board.spots().forEach { s -> key(s.tile.kind) {
            val k = s.tile.kind; val on = held == k
            val home = IntOffset((stepX * s.col).roundToInt(), (stepY * s.row).roundToInt())
            val place by animateIntOffsetAsState(home, label = "Platz")
            val w by animateDpAsState(if (s.tile.w == 2) full else col, label = "Breite"); val h by animateDpAsState((unit * s.tile.h + SPACE * (s.tile.h - 1)).dp, label = "Höhe")
            val here by rememberUpdatedState(home)
            if (on) Box(Modifier.offset { home }.size(w, h).drawBehind {
                val r = radius.dp.toPx(); drawRoundRect(ink.copy(alpha = .35f), cornerRadius = CornerRadius(r, r), style = Stroke(3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 7.dp.toPx()))))
            })
            Box(
                Modifier.zIndex(if (on) 2f else 0f).offset { if (on) IntOffset(pos.x.roundToInt(), pos.y.roundToInt()) else place }.size(w, h)
                    .pointerInput(k) {
                        awaitEachGesture {
                            // Vor allen anderen mithören: Erst wenn der Finger ruhig liegen bleibt, gehört die Berührung dem Brett
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            val other = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                var gone = false
                                while (!gone) {
                                    val e = awaitPointerEvent(PointerEventPass.Initial); val c = e.changes.firstOrNull { it.id == down.id }
                                    gone = c == null || !c.pressed || e.changes.size > 1 || (c.position - down.position).getDistance() > viewConfiguration.touchSlop
                                }
                                gone
                            }
                            if (other != null) return@awaitEachGesture
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            pos = Offset(here.x.toFloat(), here.y.toFloat()); dragged = false; grip = now; held = k; hold(k)
                            try {
                                while (true) {
                                    val e = awaitPointerEvent(PointerEventPass.Initial); val c = e.changes.firstOrNull { it.id == down.id }
                                    val by = c?.positionChange() ?: Offset.Zero
                                    e.changes.forEach { it.consume() }
                                    if (c == null || !c.pressed) break
                                    if (by != Offset.Zero) { pos += by; dragged = true }
                                }
                            } finally { held = null }
                        }
                    }
                    .then(if (on) Modifier.scale(1.04f).rotate(2f).shadow(16.dp, RoundedCornerShape(radius.dp)) else if (edit && k != chosen) Modifier.rotate(if ((s.row + s.col) % 2 == 0) -.5f else .5f) else Modifier),
            ) {
                tile(s.tile)
                if (edit) Box(Modifier.matchParentSize().clip(RoundedCornerShape(radius.dp)).then(if (chosen == k) Modifier.border(4.dp, ink, RoundedCornerShape(radius.dp)) else Modifier).clickable(onClickLabel = "${name(k)} auswählen") { onChoose(if (chosen == k) null else k) })
            }
        } }
    }
}

/** Das Rad mit den Größen einer Kachel: Drehen ändert sie sofort, „Weg“ und „Neue“ brauchen noch einen Tipp. */
@Composable
internal fun SizeWheel(t: Tile<*>, maxH: Int, label: String, ground: Color, onSize: (Int, Int) -> Unit, onRemove: () -> Unit, onNew: () -> Unit, onDone: () -> Unit) {
    // Hoch steht links von Klein: So sind von Klein aus alle vier Größen zu sehen.
    val all = sizesFor(maxH); val tall = all.first { it.w == 1 && it.h == 2 }; val sizes = all - tall
    val gone = sizes.size; val fresh = gone + 1; val last = gone + 2
    var extra by remember(t.kind) { mutableIntStateOf(-1) }
    val colors = listOf(Lavender, Sun, Mint, Rose)
    val items = remember(maxH) { sizes.mapIndexed { i, s -> Spoke(s.label, s.icon, colors[i]) } + Spoke("Weg", Icons.Rounded.Delete, Apricot) + Spoke("Neue", Icons.Rounded.Add, Color.White) + Spoke(tall.label, tall.icon, Sky) }
    val at = if (extra >= 0) extra else if (t.w == 1 && t.h == 2) last else sizes.indexOfFirst { it.w == t.w && it.h == t.h }.let { if (it < 0) 2 else it }
    val pick = { i: Int -> if (i == gone || i == fresh) extra = i else { extra = -1; val s = if (i == last) tall else sizes[i]; onSize(s.w, s.h) } }
    Wheel(items, at, pick, if (at == gone) Icons.Rounded.Delete else if (at == fresh) Icons.Rounded.Add else Icons.Rounded.Check, if (at == gone) "$label wegnehmen" else if (at == fresh) "Neue Kachel holen" else "Fertig",
        { if (at == gone) onRemove() else if (at == fresh) onNew() else onDone() }, onTap = { i -> if (i == gone) onRemove() else if (i == fresh) onNew() else pick(i) }, look = RAD_WHEEL, ground = ground)
}
