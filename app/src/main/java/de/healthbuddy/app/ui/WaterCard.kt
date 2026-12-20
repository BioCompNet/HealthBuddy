package de.healthbuddy.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.analysis.Hydration
import java.util.Locale

private val WaterBlue = Color(0xFF2D9CDB)
private val WaterLight = Color(0xFFDCEFFB)

/** Kompakte Trink-Zeile: Tropfen füllen sich, ein Tipp auf + = ein Glas (250 ml). */
@Composable
internal fun WaterCard(ml: Int, goalMl: Int, onAdd: (Int) -> Unit) {
    val glasses = (goalMl + Hydration.GLASS_ML - 1) / Hydration.GLASS_ML
    val full = ml.toFloat() / Hydration.GLASS_ML
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xFFF0F8FE)).padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                String.format(Locale.GERMANY, "Trinken  %.2f von %.1f l", ml / 1000.0, goalMl / 1000.0).replace(",00 ", ",0 "),
                fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = Color(0xFF1B4F72),
            )
            Spacer(Modifier.height(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(glasses.coerceAtMost(14)) { i -> Drop((full - i).coerceIn(0f, 1f)) }
            }
        }
        if (ml > 0) Box(
            Modifier.size(40.dp).clip(CircleShape).clickable(onClickLabel = "Ein Glas weniger") { onAdd(-Hydration.GLASS_ML) },
            contentAlignment = Alignment.Center,
        ) { Text("−", fontSize = 22.sp, color = WaterBlue) }
        Box(
            Modifier.padding(start = 2.dp).clip(RoundedCornerShape(16.dp)).background(WaterBlue)
                .clickable(onClickLabel = "Ein Glas trinken") { onAdd(Hydration.GLASS_ML) }.padding(horizontal = 12.dp, vertical = 9.dp),
        ) { Text("+ Glas", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
    }
}

/** Tropfen, von unten gefüllt (0..1). */
@Composable
private fun Drop(fill: Float) {
    Canvas(Modifier.width(14.dp).height(18.dp)) {
        val w = size.width; val h = size.height
        val p = Path().apply {
            moveTo(w / 2, 0f)
            cubicTo(w * 0.15f, h * 0.38f, 0f, h * 0.55f, 0f, h * 0.68f)
            cubicTo(0f, h * 0.88f, w * 0.22f, h, w / 2, h)
            cubicTo(w * 0.78f, h, w, h * 0.88f, w, h * 0.68f)
            cubicTo(w, h * 0.55f, w * 0.85f, h * 0.38f, w / 2, 0f)
            close()
        }
        drawPath(p, WaterLight)
        if (fill > 0f) clipRect(top = h * (1 - fill)) { drawPath(p, WaterBlue) }
    }
}
