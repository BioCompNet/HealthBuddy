package de.healthbuddy.app.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val Green = Color(0xFF2E7D5B)

/**
 * Farben, die nicht aus dem Material-Schema kommen: Ringe, Akzente der Startseite, Mahlzeiten,
 * Kacheln und die Bereichsfarben ([Palette]). Jedes Farbschema bringt einen eigenen Satz mit.
 */
data class AppColors(
    val kcal: Color, val protein: Color, val steps: Color, val active: Color, val sleep: Color,
    val ink: Color, val muted: Color, val good: Color, val mint: Color, val sky: Color,
    val lilac: Color, val coral: Color, val amber: Color,
    /** Hintergrund und Schrift von Serie, kleinem Schritt usw. (hell). */
    val warmBg: Color, val warmBg2: Color, val warmText: Color,
    /** Mahlzeiten: Kachel hinter dem Symbol und Balken (Frühstück, Mittag, Abend, Snacks). */
    val mealTints: List<Color>, val mealBars: List<Color>,
    /** Kacheln unter dem Avatar: Schlaf, Wasser, Sport, Woche, sonstige. */
    val tileSleep: Color, val tileWater: Color, val tileSport: Color, val tileWeek: Color, val tileOther: Color,
    val food: Color, val foodDark: Color, val sport: Color, val sportDark: Color,
    val weight: Color, val weightDark: Color, val stepsP: Color, val stepsDark: Color,
    val voice: Color, val voiceDark: Color,
)

/** Die bisherigen Farben (Standard und „Automatisch“). */
val ClassicColors = AppColors(
    kcal = Color(0xFFFF8A70), protein = Color(0xFFF4B400), steps = Color(0xFF4CB782), active = Color(0xFF42A5F5), sleep = Color(0xFFA77FF0),
    ink = Color(0xFF2E2850), muted = Color(0xFF7A7399), good = Color(0xFF2E8A5E), mint = Color(0xFF4FC6B3), sky = Color(0xFF86A8F0),
    lilac = Color(0xFFB48CF0), coral = Color(0xFFFF9A7A), amber = Color(0xFFF2A93B),
    warmBg = Color(0xFFFFF4EC), warmBg2 = Color(0xFFFFE9F0), warmText = Color(0xFFD0611A),
    mealTints = listOf(Color(0xFFFFF1E6), Color(0xFFFDEEF0), Color(0xFFEDEBFB), Color(0xFFEEF9F5)),
    mealBars = listOf(Color(0xFFFFA45B), Color(0xFFF06A86), Color(0xFF8C7BEA), Color(0xFF3DBE9A)),
    tileSleep = Color(0xFFF1EBFD), tileWater = Color(0xFFE6F4FD), tileSport = Color(0xFFE3F6EE), tileWeek = Color(0xFFEDE9FF), tileOther = Color(0xFFF4F1FA),
    food = Color(0xFFFF7043), foodDark = Color(0xFFE64A19), sport = Color(0xFF42A5F5), sportDark = Color(0xFF1565C0),
    weight = Color(0xFFAB47BC), weightDark = Color(0xFF6A1B9A), stepsP = Color(0xFF66BB6A), stepsDark = Color(0xFF2E7D32),
    voice = Color(0xFF26A69A), voiceDark = Color(0xFF00695C),
)

/** Farbschemas zur Wahl in den Einstellungen. */
enum class ThemeChoice(val label: String, val hint: String) {
    AUTO("Automatisch", "Farben vom Hintergrundbild"),
    OCEAN("Ozean", "Kühles Blau und Türkis"),
    SUNSET("Sonnenuntergang", "Warmes Koralle, Pink und Gold"),
    NIGHT("Mitternacht", "Immer dunkel, mit Neon-Akzenten"),
}

internal val OceanColors = AppColors(
    kcal = Color(0xFF2F7DE1), protein = Color(0xFF00B3C7), steps = Color(0xFF2BC48A), active = Color(0xFF5B6CF0), sleep = Color(0xFF7FA6FF),
    ink = Color(0xFF0F2A4A), muted = Color(0xFF5B7290), good = Color(0xFF0E8A6A), mint = Color(0xFF14B8C4), sky = Color(0xFF3F7BEA),
    lilac = Color(0xFF7FA6FF), coral = Color(0xFF4AA3F0), amber = Color(0xFFF2B33B),
    warmBg = Color(0xFFE6F3FF), warmBg2 = Color(0xFFE3FAF8), warmText = Color(0xFF1C64C8),
    mealTints = listOf(Color(0xFFE5F1FF), Color(0xFFE2F7FA), Color(0xFFE8EBFF), Color(0xFFE4F8F0)),
    mealBars = listOf(Color(0xFF4A90E8), Color(0xFF14B8C4), Color(0xFF5B6CF0), Color(0xFF2BC48A)),
    tileSleep = Color(0xFFE8ECFF), tileWater = Color(0xFFE0F3FF), tileSport = Color(0xFFE0F7F0), tileWeek = Color(0xFFE5EEFF), tileOther = Color(0xFFEEF3FA),
    food = Color(0xFF2F7DE1), foodDark = Color(0xFF1C5FB8), sport = Color(0xFF5B6CF0), sportDark = Color(0xFF3443B8),
    weight = Color(0xFF00A0B4), weightDark = Color(0xFF007585), stepsP = Color(0xFF2BC48A), stepsDark = Color(0xFF0E8A6A),
    voice = Color(0xFF14B8C4), voiceDark = Color(0xFF0B7F8A),
)

private val SunsetColors = AppColors(
    kcal = Color(0xFFFF5E7E), protein = Color(0xFFFFB020), steps = Color(0xFFFF8A3D), active = Color(0xFFD94BA8), sleep = Color(0xFF9A6BE0),
    ink = Color(0xFF4A1830), muted = Color(0xFF94606F), good = Color(0xFFC2410C), mint = Color(0xFFFF7A59), sky = Color(0xFFE24C8C),
    lilac = Color(0xFFC77DDB), coral = Color(0xFFFF7A59), amber = Color(0xFFFFB020),
    warmBg = Color(0xFFFFF0E0), warmBg2 = Color(0xFFFFE4EC), warmText = Color(0xFFD2491D),
    mealTints = listOf(Color(0xFFFFF0D9), Color(0xFFFFE6E0), Color(0xFFFBE3F1), Color(0xFFFFEFE3)),
    mealBars = listOf(Color(0xFFFFB020), Color(0xFFFF5E7E), Color(0xFFD94BA8), Color(0xFFFF8A3D)),
    tileSleep = Color(0xFFF6E8FB), tileWater = Color(0xFFFFEDE6), tileSport = Color(0xFFFFF0DE), tileWeek = Color(0xFFFCE4EE), tileOther = Color(0xFFFFF3EE),
    food = Color(0xFFFF5E7E), foodDark = Color(0xFFD12E55), sport = Color(0xFFD94BA8), sportDark = Color(0xFFA0287A),
    weight = Color(0xFF9A6BE0), weightDark = Color(0xFF6B3DB0), stepsP = Color(0xFFFF8A3D), stepsDark = Color(0xFFC2410C),
    voice = Color(0xFFFF7A59), voiceDark = Color(0xFFC24A2C),
)

internal val NightColors = AppColors(
    kcal = Color(0xFFFF4FD8), protein = Color(0xFFFFE14D), steps = Color(0xFFB6F24A), active = Color(0xFF3FE0FF), sleep = Color(0xFFA78BFA),
    ink = Color(0xFFF2F0FF), muted = Color(0xFFA6A3C8), good = Color(0xFFB6F24A), mint = Color(0xFF3FE0D0), sky = Color(0xFF7C6CFF),
    lilac = Color(0xFFA78BFA), coral = Color(0xFFFF4FD8), amber = Color(0xFFFFE14D),
    warmBg = Color(0xFF1E2140), warmBg2 = Color(0xFF261C3E), warmText = Color(0xFFB6F24A),
    mealTints = listOf(Color(0xFF2A2440), Color(0xFF30203C), Color(0xFF22264A), Color(0xFF1E3036)),
    mealBars = listOf(Color(0xFFFFE14D), Color(0xFFFF4FD8), Color(0xFFA78BFA), Color(0xFFB6F24A)),
    tileSleep = Color(0xFF241F44), tileWater = Color(0xFF162A40), tileSport = Color(0xFF1C3226), tileWeek = Color(0xFF29213F), tileOther = Color(0xFF1F2238),
    food = Color(0xFFFF4FD8), foodDark = Color(0xFFFF8AE6), sport = Color(0xFF3FE0FF), sportDark = Color(0xFF8AEEFF),
    weight = Color(0xFFA78BFA), weightDark = Color(0xFFC9B8FF), stepsP = Color(0xFFB6F24A), stepsDark = Color(0xFFCFFF7A),
    voice = Color(0xFF3FE0D0), voiceDark = Color(0xFF8AF2E8),
)

/** Aktuelles Schema: von MainActivity aus den Einstellungen gesetzt, in den Einstellungen sofort umschaltbar. */
object AppTheme {
    var choice by mutableStateOf(ThemeChoice.AUTO)
    /** Design der ganzen App; das Farbschema oben gilt nur für [AppDesign.CLASSIC]. */
    var design by mutableStateOf(AppDesign.CLASSIC)

    /** Gilt für Code außerhalb von @Composable (Palette) ebenso; Compose liest es als State mit. */
    val colors: AppColors
        get() = if (design != AppDesign.CLASSIC) design.colors else when (choice) {
            ThemeChoice.AUTO -> ClassicColors
            ThemeChoice.OCEAN -> OceanColors
            ThemeChoice.SUNSET -> SunsetColors
            ThemeChoice.NIGHT -> NightColors
        }
}

private val OceanLight = lightColorScheme(
    primary = Color(0xFF1C64C8), onPrimary = Color.White, primaryContainer = Color(0xFFD6E6FF), onPrimaryContainer = Color(0xFF0A2E5C),
    secondary = Color(0xFF0B8A96), secondaryContainer = Color(0xFFCDF3F4), onSecondaryContainer = Color(0xFF00363B),
    tertiary = Color(0xFF5B6CF0), tertiaryContainer = Color(0xFFE0E3FF),
    background = Color(0xFFF2F8FF), onBackground = Color(0xFF0F2A4A),
    surface = Color(0xFFF2F8FF), onSurface = Color(0xFF0F2A4A),
    surfaceVariant = Color(0xFFDDE9F7), onSurfaceVariant = Color(0xFF4A6180),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFFFFFF), surfaceContainer = Color(0xFFEAF2FC),
    surfaceContainerHigh = Color(0xFFE3EDFA), surfaceContainerHighest = Color(0xFFDCE7F6),
    outline = Color(0xFF8AA0BC), outlineVariant = Color(0xFFC8D6E8),
)

private val OceanDark = darkColorScheme(
    primary = Color(0xFF8EC1FF), onPrimary = Color(0xFF00315F), primaryContainer = Color(0xFF0F4A8A),
    secondary = Color(0xFF6FE0E8), tertiary = Color(0xFFB8C0FF),
    background = Color(0xFF0B1626), surface = Color(0xFF0B1626), surfaceVariant = Color(0xFF223550),
    surfaceContainerLow = Color(0xFF122238), surfaceContainer = Color(0xFF162840), surfaceContainerHigh = Color(0xFF1C3049),
)

private val SunsetLight = lightColorScheme(
    primary = Color(0xFFD12E55), onPrimary = Color.White, primaryContainer = Color(0xFFFFD9E0), onPrimaryContainer = Color(0xFF4A0A1C),
    secondary = Color(0xFFE0611F), secondaryContainer = Color(0xFFFFDCC8), onSecondaryContainer = Color(0xFF3A1400),
    tertiary = Color(0xFF9A3FA8), tertiaryContainer = Color(0xFFF8D8FF),
    background = Color(0xFFFFF7F1), onBackground = Color(0xFF3A1626),
    surface = Color(0xFFFFF7F1), onSurface = Color(0xFF3A1626),
    surfaceVariant = Color(0xFFF7E1DC), onSurfaceVariant = Color(0xFF7A5060),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFFFFFF), surfaceContainer = Color(0xFFFFEEE6),
    surfaceContainerHigh = Color(0xFFFCE6DE), surfaceContainerHighest = Color(0xFFF8DFD6),
    outline = Color(0xFFC0959E), outlineVariant = Color(0xFFEFCFC9),
)

private val SunsetDark = darkColorScheme(
    primary = Color(0xFFFF9BB0), onPrimary = Color(0xFF5E0A24), primaryContainer = Color(0xFF8A1F3D),
    secondary = Color(0xFFFFB68A), tertiary = Color(0xFFF0A8FF),
    background = Color(0xFF1E1014), surface = Color(0xFF1E1014), surfaceVariant = Color(0xFF4A2F36),
    surfaceContainerLow = Color(0xFF2A171D), surfaceContainer = Color(0xFF301B22), surfaceContainerHigh = Color(0xFF3A2129),
)

internal val NightScheme = darkColorScheme(
    primary = Color(0xFFB6F24A), onPrimary = Color(0xFF1A2600), primaryContainer = Color(0xFF3A5410), onPrimaryContainer = Color(0xFFDDFFA6),
    secondary = Color(0xFF3FE0D0), onSecondary = Color(0xFF003732), secondaryContainer = Color(0xFF0F4A45),
    tertiary = Color(0xFFFF4FD8), tertiaryContainer = Color(0xFF5A1A4E),
    background = Color(0xFF0B0C1A), onBackground = Color(0xFFF2F0FF),
    surface = Color(0xFF0B0C1A), onSurface = Color(0xFFF2F0FF),
    surfaceVariant = Color(0xFF262842), onSurfaceVariant = Color(0xFFB4B1D6),
    surfaceContainerLowest = Color(0xFF07080F), surfaceContainerLow = Color(0xFF15172B), surfaceContainer = Color(0xFF1A1C33),
    surfaceContainerHigh = Color(0xFF20233D), surfaceContainerHighest = Color(0xFF282B48),
    outline = Color(0xFF5E6090), outlineVariant = Color(0xFF34365A),
)

@Composable
fun HealthBuddyTheme(
    dark: Boolean = isSystemInDarkTheme(),
    dynamic: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colors: ColorScheme = AppTheme.design.scheme ?: when (AppTheme.choice) {
        ThemeChoice.OCEAN -> if (dark) OceanDark else OceanLight
        ThemeChoice.SUNSET -> if (dark) SunsetDark else SunsetLight
        ThemeChoice.NIGHT -> NightScheme
        ThemeChoice.AUTO -> when {
            dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            dark -> darkColorScheme(primary = Color(0xFF6FD39C), onPrimary = Color(0xFF00391F))
            else -> lightColorScheme(primary = Green)
        }
    }
    MaterialTheme(colorScheme = colors, content = content)
}
