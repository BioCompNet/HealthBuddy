package de.healthbuddy.app.ui.design

/** Kacheln im Design „Bausteine“. */
enum class TileKind(val label: String) {
    KCAL("Noch frei"), PROTEIN("Eiweiß"), WATER("Wasser"), SLEEP("Schlaf"), STEPS("Schritte"), WEIGHT("Gewicht"), SPORT("Sport"), RECOVERY("Erholung"),
    FASTING("Fasten"), GOAL("Ziel"), COACH("Coach"), COSTS("KI-Kosten"), PHOTOS("Fotos"), FRIDGE("Kühlschrank"), WEEK("Woche"),
    MEALS("Mahlzeiten"), TRAININGS("Trainings"),
}

/** Kachel mit Größe in Rasterfeldern: 1 oder 2 breit, 1 oder 2 hoch. */
data class Tile(val kind: TileKind, val w: Int = 1, val h: Int = 1) {
    /** Nächste Größe beim Tippen auf den Griff: klein, breit, groß, hoch, wieder klein. */
    fun next(): Tile = when {
        w == 1 && h == 1 -> copy(w = 2); w == 2 && h == 1 -> copy(h = 2); w == 2 -> copy(w = 1); else -> copy(w = 1, h = 1)
    }
}

data class Spot(val tile: Tile, val col: Int, val row: Int)

/** Reihenfolge und Größe der Kacheln; der Platz ergibt sich daraus von selbst. */
data class Board(val tiles: List<Tile>) {
    /** Jede Kachel kommt an die oberste freie Stelle des zweispaltigen Rasters. */
    fun spots(): List<Spot> {
        val used = HashSet<Pair<Int, Int>>()
        return tiles.map { t ->
            fun free(row: Int) = (0..2 - t.w).firstOrNull { c -> (0 until t.w).all { x -> (0 until t.h).all { y -> ((c + x) to (row + y)) !in used } } }
            val row = generateSequence(0) { it + 1 }.first { free(it) != null }
            val col = free(row)!!
            for (x in 0 until t.w) for (y in 0 until t.h) used += ((col + x) to (row + y))
            Spot(t, col, row)
        }
    }
    val rows: Int get() = spots().maxOfOrNull { it.row + it.tile.h } ?: 0

    fun remove(k: TileKind) = Board(tiles.filterNot { it.kind == k })
    fun add(k: TileKind) = if (tiles.any { it.kind == k }) this else Board(tiles + Tile(k))
    fun resize(k: TileKind) = Board(tiles.map { if (it.kind == k) it.next() else it })
    /** [k] an die Stelle von [target] setzen. */
    fun move(k: TileKind, target: TileKind): Board {
        val from = tiles.indexOfFirst { it.kind == k }; val to = tiles.indexOfFirst { it.kind == target }
        if (from < 0 || to < 0 || from == to) return this
        return Board(tiles.toMutableList().apply { add(to, removeAt(from)) })
    }
    fun toText() = if (tiles.isEmpty()) "-" else tiles.joinToString(",") { "${it.kind.name}:${it.w}x${it.h}" }

    companion object {
        val DEFAULT = Board(listOf(Tile(TileKind.KCAL, 2, 2), Tile(TileKind.SLEEP), Tile(TileKind.SPORT), Tile(TileKind.PROTEIN, 1, 2), Tile(TileKind.WATER, 1, 2), Tile(TileKind.WEIGHT), Tile(TileKind.STEPS), Tile(TileKind.TRAININGS, 2, 2), Tile(TileKind.RECOVERY), Tile(TileKind.GOAL), Tile(TileKind.MEALS, 2, 2)))

        /** Leer = Grundstellung; unbekannte Kacheln (ältere oder neuere Version) werden übersprungen. */
        fun fromText(s: String): Board = if (s.isBlank()) DEFAULT else Board(
            s.split(",").mapNotNull { p ->
                val kind = TileKind.entries.firstOrNull { it.name == p.substringBefore(":") } ?: return@mapNotNull null
                val size = p.substringAfter(":", "1x1")
                Tile(kind, size.substringBefore("x").toIntOrNull()?.coerceIn(1, 2) ?: 1, size.substringAfter("x").toIntOrNull()?.coerceIn(1, 2) ?: 1)
            }.distinctBy { it.kind },
        )
    }
}
