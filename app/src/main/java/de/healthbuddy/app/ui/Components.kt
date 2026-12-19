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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Farben je Bereich, damit man sofort sieht, worum es geht. */
object Palette {
    val Food = Color(0xFFFF7043)
    val FoodDark = Color(0xFFE64A19)
    val Sport = Color(0xFF42A5F5)
    val SportDark = Color(0xFF1565C0)
    val Weight = Color(0xFFAB47BC)
    val WeightDark = Color(0xFF6A1B9A)
    val Steps = Color(0xFF66BB6A)
    val StepsDark = Color(0xFF2E7D32)
    val Voice = Color(0xFF26A69A)
    val VoiceDark = Color(0xFF00695C)
    val Money = Color(0xFFFFCA28)
    val MoneyDark = Color(0xFFF57F17)
    val Over = Color(0xFFE53935)

    fun gradient(a: Color, b: Color) = Brush.linearGradient(listOf(a, b))
}

/** Großer farbiger Knopf mit Symbol. */
@Composable
fun ColorTile(
    label: String,
    icon: ImageVector,
    light: Color,
    dark: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Palette.gradient(light, dark))
            .clickable(onClick = onClick)
            .padding(vertical = 18.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(label, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

/** Farbige Karte mit Kopfzeile. */
@Composable
fun SectionCard(
    title: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(color),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

/**
 * Kalorien-Ring: orange = gegessen, im Verhältnis zum Budget (plus Sport).
 * Wird rot, wenn das Budget überschritten ist.
 */
@Composable
fun CalorieRing(
    eaten: Double,
    budget: Double,
    remaining: Double,
    modifier: Modifier = Modifier,
) {
    val share = if (budget <= 0) 0f else (eaten / budget).toFloat()
    val over = remaining < 0
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier.size(200.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(200.dp)) {
            val stroke = 22.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(track, 135f, 270f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(
                brush = if (over) Brush.sweepGradient(listOf(Palette.Over, Palette.Over))
                else Brush.sweepGradient(listOf(Palette.Steps, Palette.Food, Palette.FoodDark, Palette.Steps)),
                startAngle = 135f,
                sweepAngle = 270f * share.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                String.format(java.util.Locale.GERMANY, "%,d", kotlin.math.abs(remaining).toInt()),
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                color = if (over) Palette.Over else MaterialTheme.colorScheme.onSurface,
            )
            Text(if (over) "kcal zu viel" else "kcal übrig", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Kleine Kennzahl mit farbigem Punkt. */
@Composable
fun Stat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(6.dp))
            Text(value, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}
