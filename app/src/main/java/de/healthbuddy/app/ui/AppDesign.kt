package de.healthbuddy.app.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Die Designs der App. Alle zeigen dieselben Daten und nutzen dieselben Fenster zum Eintragen,
 * nur die Seiten sehen anders aus. [dark] = null: folgt dem Handy.
 */
enum class AppDesign(val label: String, val hint: String, val dark: Boolean?, val swatches: List<Color>) {
    CLASSIC("Bisheriges Design", "So, wie du es kennst", null, listOf(Color(0xFFF4F1FA), Color(0xFFFF8A70), Color(0xFFF4B400), Color(0xFF4CB782))),
    COCKPIT("Cockpit", "Dunkel, alle Werte auf einen Blick", true, listOf(Color(0xFF0B0E10), Color(0xFFC6FF3D), Color(0xFF36D6FF), Color(0xFFFF8A3D))),
    DREHRAD("Drehrad", "Alles mit einem Daumen", false, listOf(Color(0xFFFCE9D2), Color(0xFFF4502F), Color(0xFFFFC83D), Color(0xFFA9C7F5))),
    BAUSTEINE("Bausteine", "Kacheln, die du selbst anordnest", false, listOf(Color(0xFFECE8F6), Color(0xFFFF7A4D), Color(0xFFFFD23F), Color(0xFFB9A4FF))),
    KACHELRAD("Kachelrad", "Rad unten, eigene Kacheln je Bereich", false, listOf(Color(0xFFFFD23F), Color(0xFFFF7A4D), Color(0xFF6FDDA0), Color(0xFFFF9CC6)));

    /** Farben der gemeinsamen Fenster und der bisherigen Seiten, passend zum Design. */
    val scheme: ColorScheme? get() = SCHEMES[this]
    val colors: AppColors get() = when (this) { COCKPIT -> NightColors; else -> ClassicColors }

    companion object {
        /** Das Kachelrad hat den Wochenplan abgelöst: Wer ihn gewählt hatte, landet dort. */
        fun of(name: String): AppDesign = entries.firstOrNull { it.name == name } ?: if (name == "WOCHENPLAN") KACHELRAD else CLASSIC

        private fun light(primary: Long, soft: Long, bg: Long, ink: Long, muted: Long) = lightColorScheme(
            primary = Color(primary), onPrimary = Color.White, primaryContainer = Color(soft), onPrimaryContainer = Color(ink),
            secondary = Color(primary), secondaryContainer = Color(soft), onSecondaryContainer = Color(ink),
            background = Color(bg), onBackground = Color(ink), surface = Color(bg), onSurface = Color(ink),
            surfaceVariant = Color(soft), onSurfaceVariant = Color(muted),
            surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color(bg),
            surfaceContainerHigh = Color(bg), surfaceContainerHighest = Color(soft),
        )

        private val SCHEMES = mapOf(
            COCKPIT to NightScheme.copy(
                primary = Color(0xFFC6FF3D), onPrimary = Color(0xFF0B0E10), background = Color(0xFF0B0E10), surface = Color(0xFF0B0E10),
                surfaceVariant = Color(0xFF222A2F), onSurfaceVariant = Color(0xFF9FB0B8), secondary = Color(0xFF36D6FF),
                surfaceContainerLow = Color(0xFF161B1F), surfaceContainer = Color(0xFF161B1F), surfaceContainerHigh = Color(0xFF1C2328), surfaceContainerHighest = Color(0xFF222A2F),
            ),
            DREHRAD to light(0xFFC93A1D, 0xFFF6DDC0, 0xFFFFF7EC, 0xFF173B35, 0xFF4C6A64),
            BAUSTEINE to light(0xFF5B3FD0, 0xFFE2DBF6, 0xFFF7F5FC, 0xFF15131F, 0xFF5B5670),
            KACHELRAD to light(0xFF5B3FD0, 0xFFEAE4FF, 0xFFFBF9FF, 0xFF1A1530, 0xFF5D5775),
        )
    }
}
