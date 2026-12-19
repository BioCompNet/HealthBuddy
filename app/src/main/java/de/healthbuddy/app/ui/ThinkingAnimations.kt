package de.healthbuddy.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Vier Vorschläge für die „KI denkt nach“-Animation. */
enum class ThinkingStyle { ORB, BUBBLE, PLATE, WORDS, CAULDRON }

private val FOODS = listOf("🥖", "🧀", "🍎", "🥗", "🍳", "🥩", "🍝", "🥑")

/** Läuft endlos; [t] geht dabei immer wieder von 0 bis 1. */
@Composable
fun ThinkingAnimation(style: ThinkingStyle, spoken: String, modifier: Modifier = Modifier) {
    val tr = rememberInfiniteTransition(label = "thinking")
    val ms = if (style == ThinkingStyle.CAULDRON) 4800 else 2400
    val t by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = LinearEasing), RepeatMode.Restart), label = "t")
    ThinkingFrame(style, spoken, t, modifier)
}

/** Ein einzelnes Bild der Animation (für Vorschaubilder). */
@Composable
fun ThinkingFrame(style: ThinkingStyle, spoken: String, t: Float, modifier: Modifier = Modifier) {
    when (style) {
        ThinkingStyle.ORB -> OrbThinking(t, modifier)
        ThinkingStyle.BUBBLE -> BubbleThinking(t, modifier)
        ThinkingStyle.PLATE -> PlateThinking(t, modifier)
        ThinkingStyle.WORDS -> WordsThinking(spoken, t, modifier)
        ThinkingStyle.CAULDRON -> CauldronThinking(spoken, t, modifier)
    }
}

@Composable
private fun Caption(title: String, sub: String) {
    Text(title, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E2850))
    Text(sub, fontSize = 13.sp, color = Color(0xFF6E6890))
}

private fun pulse(t: Float, phase: Float = 0f) = (sin((t + phase) * 2 * PI).toFloat() + 1f) / 2f

/** A: Leuchtende Kugel, um die Essens-Emojis kreisen. */
@Composable
private fun OrbThinking(t: Float, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(200.dp)) {
                val c = center
                // Glühen
                drawCircle(
                    Brush.radialGradient(listOf(Color(0x66FF8A65), Color(0x33AB47BC), Color.Transparent), c, size.minDimension / 2),
                    radius = size.minDimension / 2 * (0.85f + 0.15f * pulse(t)),
                )
                // Umlaufbahn
                drawCircle(Color(0x33AB47BC), radius = size.minDimension * 0.38f, style = Stroke(2.dp.toPx()))
                // Kern
                drawCircle(
                    Brush.linearGradient(listOf(Color(0xFFFF7043), Color(0xFFAB47BC), Color(0xFF42A5F5)), Offset(c.x - 60f, c.y - 60f), Offset(c.x + 60f, c.y + 60f)),
                    radius = size.minDimension * (0.17f + 0.02f * pulse(t)),
                )
                drawCircle(Color.White.copy(alpha = 0.35f), radius = size.minDimension * 0.06f, center = Offset(c.x - 18f, c.y - 18f))
            }
            FOODS.take(6).forEachIndexed { i, e ->
                val a = (t + i / 6f) * 2 * PI
                val r = 76f
                Text(
                    e, fontSize = 24.sp,
                    modifier = Modifier.offset((cos(a) * r).dp, (sin(a) * r).dp).scale(0.8f + 0.3f * pulse(t, i / 6f)),
                )
            }
            Text("✨", fontSize = 22.sp)
        }
        Spacer(Modifier.height(8.dp))
        Caption("Ich denke nach …", "Ich zerlege dein Essen in Zutaten")
    }
}

/** B: Gedankenblase über dem Avatar mit wechselnden Emojis. */
@Composable
private fun BubbleThinking(t: Float, modifier: Modifier) {
    val idx = (t * FOODS.size).toInt().coerceIn(0, FOODS.size - 1)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(220.dp)) {
            Image(
                painterResource(R.drawable.avatar_lowpoly), null,
                Modifier.size(150.dp).align(Alignment.BottomStart).offset(x = 6.dp),
            )
            // kleine Bläschen zur Wolke
            listOf(Triple(98, 120, 10), Triple(116, 100, 15), Triple(136, 78, 20)).forEachIndexed { i, (x, y, s) ->
                Box(
                    Modifier.offset(x.dp, y.dp).size(s.dp).alpha(0.5f + 0.5f * pulse(t, i * 0.2f)).clip(CircleShape).background(Color(0xFFF1EDFF)),
                )
            }
            Box(
                Modifier.offset(108.dp, 0.dp).size(108.dp, 76.dp).clip(RoundedCornerShape(40.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFF1EDFF), Color(0xFFFFF0EA)))),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(FOODS[idx], fontSize = 30.sp, modifier = Modifier.scale(0.85f + 0.25f * pulse(t * FOODS.size)))
                    Spacer(Modifier.width(4.dp))
                    repeat(3) { i ->
                        Box(
                            Modifier.padding(horizontal = 2.dp).size(7.dp).alpha(0.3f + 0.7f * pulse(t * 3, i / 3f))
                                .clip(CircleShape).background(Color(0xFFAB47BC)),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Caption("Hmm, lass mich überlegen …", "Wie viel steckt da drin?")
    }
}

/** C: Ein Teller, auf den die Zutaten fallen; die kcal zählen hoch. */
@Composable
private fun PlateThinking(t: Float, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(200.dp)) {
                val c = Offset(center.x, center.y + 30f)
                drawOval(Color(0x22000000), topLeft = Offset(c.x - 150f, c.y + 40f), size = androidx.compose.ui.geometry.Size(300f, 60f))
                drawOval(Color(0xFFFFFFFF), topLeft = Offset(c.x - 160f, c.y - 50f), size = androidx.compose.ui.geometry.Size(320f, 130f))
                drawOval(Color(0xFFE8E4F5), topLeft = Offset(c.x - 160f, c.y - 50f), size = androidx.compose.ui.geometry.Size(320f, 130f), style = Stroke(6f))
                drawOval(Color(0xFFF6F3FF), topLeft = Offset(c.x - 110f, c.y - 28f), size = androidx.compose.ui.geometry.Size(220f, 86f))
                // Dampf
                repeat(3) { i ->
                    val p = (t + i / 3f) % 1f
                    drawCircle(Color(0xFFB0A8D0).copy(alpha = (1f - p) * 0.5f), radius = 8f + 10f * p, center = Offset(c.x - 60f + i * 60f, c.y - 90f - 140f * p))
                }
            }
            val landed = listOf("🥖" to (-40 to 18), "🥩" to (8 to 22), "🥗" to (44 to 14))
            landed.forEachIndexed { i, (e, xy) ->
                val start = i / 3f
                val p = ((t - start) * 3f).coerceIn(0f, 1f)
                if (t >= start) {
                    Text(e, fontSize = 30.sp, modifier = Modifier.offset(xy.first.dp, (xy.second - 90 * (1 - p)).dp).alpha(0.4f + 0.6f * p))
                }
            }
        }
        Text("≈ ${(t * 640).roundToInt()} kcal", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Palette.FoodDark)
        Spacer(Modifier.height(4.dp))
        Caption("Ich decke deinen Teller …", "Zutaten werden gewogen")
    }
}

/** D: Deine Worte werden zu Zutaten-Chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordsThinking(spoken: String, t: Float, modifier: Modifier) {
    val words = spoken.split(" ").filter { it.length > 2 && it.lowercase() !in setOf("mit", "und", "ein", "eine", "dazu") }
    Column(modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🎙️", fontSize = 40.sp, modifier = Modifier.scale(0.9f + 0.15f * pulse(t * 2)))
        Spacer(Modifier.height(6.dp))
        Text(
            "„$spoken“", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF2E2850),
            modifier = Modifier.alpha(0.55f),
        )
        Spacer(Modifier.height(12.dp))
        // Schimmer-Balken
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFFF1EDFF))) {
            Box(
                Modifier.fillMaxWidth(0.35f).height(6.dp).offset(x = (260 * t - 80).dp).clip(RoundedCornerShape(3.dp))
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFAB47BC), Color(0xFFFF7043), Color.Transparent))),
            )
        }
        Spacer(Modifier.height(14.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            words.forEachIndexed { i, w ->
                val show = ((t * (words.size + 1)) - i).coerceIn(0f, 1f)
                Row(
                    Modifier.alpha(0.25f + 0.75f * show).scale(0.85f + 0.15f * show).clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFFFFF0EA), Color(0xFFF1EDFF)))).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val emoji = de.healthbuddy.app.food.Portions.unitsFor(w).firstOrNull { it.singular != "Gramm" && it.emoji.isNotEmpty() }?.emoji ?: "🍽️"
                    Text(emoji, fontSize = 18.sp)
                    Spacer(Modifier.width(6.dp))
                    Text(w, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF2E2850))
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("≈ ${(t * 520).roundToInt()} kcal", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Palette.FoodDark)
        Text("Ich rechne mit …", fontSize = 13.sp, color = Color(0xFF6E6890))
    }
}

/** Low-Poly-Bild (Meshy) passend zu einem Wort, sonst null. */
internal fun foodArt(word: String): Int? {
    val w = word.lowercase()
    fun has(vararg k: String) = k.any { w.contains(it) }
    return when {
        has("burger", "pommes", "nugget", "hotdog", "döner", "pizza") -> R.drawable.food_burger
        has("suppe", "brühe", "eintopf") -> R.drawable.food_suppe
        has("kaffee", "tee", "cappuccino", "latte", "espresso", "kakao", "schokolade") && !has("teig", "wurst") -> R.drawable.food_kaffee
        has("shake", "smoothie", "milch", "saft", "cola", "limo", "drink") && !has("reis", "brötchen") -> R.drawable.food_shake
        has("brötchen", "brot", "semmel", "toast", "croissant", "baguette", "brezel", "kuchen", "waffel") -> R.drawable.food_brot
        has("mett", "hack", "fleisch", "wurst", "salami", "schinken", "schnitzel", "steak", "hähnchen", "huhn", "chicken", "speck", "bacon", "frikadelle") -> R.drawable.food_fleisch
        has("lachs", "fisch", "thunfisch", "garnele", "hering", "forelle") -> R.drawable.food_fisch
        has("käse", "gouda", "mozzarella", "feta", "camembert", "quark", "joghurt") -> R.drawable.food_kaese
        w == "ei" || w == "eier" || has("omelett", "rührei", "spiegelei") -> R.drawable.food_ei
        has("nudel", "pasta", "spaghetti", "penne", "lasagne", "reis", "kartoffel") -> R.drawable.food_nudeln
        has("salat", "gemüse", "gurke", "tomate", "zwiebel", "paprika", "karotte", "möhre", "brokkoli", "spinat") -> R.drawable.food_salat
        has("apfel", "banane", "birne", "obst", "beere", "orange", "traube", "kiwi", "mango", "ananas", "melone") -> R.drawable.food_obst
        else -> null
    }
}

private val STOP = setOf("mit", "und", "ein", "eine", "einen", "einem", "dazu", "noch", "habe", "hab", "ich", "gegessen", "getrunken", "zum", "zur", "beim", "etwas", "bisschen", "dem", "der", "die", "das", "auf", "von")

/** E: Zauberkessel (Meshy Low-Poly): deine Worte werden Zutaten und fliegen in den Kessel. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CauldronThinking(spoken: String, t: Float, modifier: Modifier) {
    val words = spoken.split(Regex("[\\s,]+")).filter { it.length > 1 && it.lowercase() !in STOP && it.any { c -> c.isLetter() } }
        .ifEmpty { listOf("Essen") }
    val n = words.size
    Column(modifier.fillMaxWidth().padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        // Zutaten-Chips: leuchten nacheinander auf, wenn sie in den Kessel fliegen
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            words.forEachIndexed { i, w ->
                val lit = ((t * n) - i).let { it in 0f..1f }
                val art = foodArt(w)
                Row(
                    Modifier.scale(if (lit) 1.08f else 1f).clip(RoundedCornerShape(16.dp))
                        .background(
                            if (lit) Brush.linearGradient(listOf(Color(0xFFFFD9C7), Color(0xFFE6DAFF)))
                            else Brush.linearGradient(listOf(Color(0xFFFFF4EE), Color(0xFFF4F0FF))),
                        )
                        .padding(start = 4.dp, end = 12.dp, top = 3.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (art != null) Image(painterResource(art), null, Modifier.size(30.dp)) else Text("✨", fontSize = 18.sp, modifier = Modifier.padding(4.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(w, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF2E2850))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.BottomCenter) {
            // Glühen hinter dem Kessel
            Canvas(Modifier.size(240.dp).offset(y = 10.dp)) {
                val c = Offset(center.x, center.y + 20f)
                drawCircle(
                    Brush.radialGradient(listOf(Color(0x88C77DFF), Color(0x33FF8A65), Color.Transparent), c, size.minDimension / 2),
                    radius = size.minDimension / 2 * (0.8f + 0.2f * pulse(t * 4)), center = c,
                )
                // aufsteigende Funken
                repeat(9) { i ->
                    val p = (t * 3 + i / 9f) % 1f
                    val x = c.x + sin((i * 1.7 + p * 5).toDouble()).toFloat() * 70f
                    val y = c.y - 40f - p * 260f
                    drawCircle(
                        if (i % 2 == 0) Color(0xFFFFC94D) else Color(0xFFC77DFF),
                        radius = (4f + 5f * (1 - p)), center = Offset(x, y), alpha = (1 - p),
                    )
                }
            }
            Image(
                painterResource(R.drawable.kessel), null,
                Modifier.size(170.dp).scale(1f + 0.03f * pulse(t * 4)),
            )
            // Die Zutat fliegt im Bogen von oben in den Kessel
            val i = (t * n).toInt().coerceIn(0, n - 1)
            val p = (t * n - i).coerceIn(0f, 1f)
            val art = foodArt(words[i])
            val side = if (i % 2 == 0) -1f else 1f
            val x = side * 110f * (1 - p)
            val y = -170f + 150f * p - 70f * sin(p * PI).toFloat()
            Box(Modifier.offset(x.dp, y.dp).scale(1.1f - 0.7f * p).alpha(if (p > 0.85f) (1 - p) / 0.15f else 1f)) {
                if (art != null) Image(painterResource(art), null, Modifier.size(64.dp)) else Text("✨", fontSize = 36.sp)
            }
        }
        Spacer(Modifier.height(6.dp))
        // Ehrliche Anzeige: rollende Ziffern statt einer erfundenen Zahl
        val roll = (t * 40).toInt()
        Text(
            "≈ ${(roll * 7) % 10}${(roll * 3 + 4) % 10}${(roll + 7) % 10} kcal",
            fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Palette.FoodDark.copy(alpha = 0.55f),
        )
        Text("Ich braue deine Kalorien zusammen …", fontSize = 13.sp, color = Color(0xFF6E6890))
    }
}
