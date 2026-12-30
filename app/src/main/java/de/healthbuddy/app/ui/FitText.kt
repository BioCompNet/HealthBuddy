package de.healthbuddy.app.ui

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp

/** So weit darf eine Schrift schrumpfen, bevor doch „…“ kommt. */
internal const val FIT = 0.68f

/** Größen, zwischen denen eine Zeile mit Platzmangel wählt: von [size] bis hinunter zu [least] davon. */
internal fun fitSizes(size: Float, least: Float = FIT) = TextAutoSize.StepBased(minFontSize = (size * least).coerceAtLeast(9f).coerceAtMost(size).sp, maxFontSize = size.sp, stepSize = 0.5.sp)

/**
 * Text mit begrenzter Zeilenzahl, der bei wenig Platz oder großer Systemschrift erst kleiner wird,
 * statt gleich mit „…“ abzubrechen. Passt er, sieht er aus wie [androidx.compose.material3.Text].
 */
@Composable
internal fun FitText(
    text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified, fontSize: TextUnit = TextUnit.Unspecified, fontWeight: FontWeight? = null,
    lineHeight: TextUnit = TextUnit.Unspecified, textAlign: TextAlign = TextAlign.Unspecified, maxLines: Int = 1, least: Float = FIT,
) {
    val base = LocalTextStyle.current
    val size = if (fontSize.isSpecified) fontSize.value else if (base.fontSize.isSpecified) base.fontSize.value else 14f
    val style = base.merge(color = color.takeOrElse { base.color.takeOrElse { LocalContentColor.current } }, fontSize = size.sp, fontWeight = fontWeight, lineHeight = lineHeight, textAlign = textAlign)
    BasicText(text, modifier, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis, autoSize = fitSizes(size, least))
}
