package de.healthbuddy.app.ui.design

/** Kacheln im Design „Bausteine“. */
enum class TileKind(val label: String) {
    KCAL("Noch frei"), PROTEIN("Eiweiß"), WATER("Wasser"), SLEEP("Schlaf"), STEPS("Schritte"), WEIGHT("Gewicht"), SPORT("Sport"), RECOVERY("Erholung"),
    FASTING("Fasten"), GOAL("Ziel"), COACH("Coach"), COSTS("KI-Kosten"), PHOTOS("Fotos"), FRIDGE("Kühlschrank"), WEEK("Woche"),
    MEALS("Mahlzeiten"), TRAININGS("Trainings"), MOOD("Stimmung"), CYCLE("Zyklus"),
}

/** Kachel mit Größe in Rasterfeldern: 1 oder 2 breit, 1 oder 2 hoch (einzelne Kacheln auch 3). */
data class Tile<K : Enum<K>>(val kind: K, val w: Int = 1, val h: Int = 1) {
    /** Nächste Größe beim Tippen auf den Griff: klein, breit, groß, hoch, wieder klein. */
    fun next(maxH: Int = 2): Tile<K> = when {
        w == 1 && h == 1 -> copy(w = 2); w == 2 && h == 1 -> copy(h = 2); w == 2 -> copy(w = 1); h < maxH -> copy(h = h + 1); else -> copy(h = 1)
    }
}

data class Spot<K : Enum<K>>(val tile: Tile<K>, val col: Int, val row: Int)

/** Reihenfolge und Größe der Kacheln; der Platz ergibt sich daraus von selbst. */
data class Board<K : Enum<K>>(val tiles: List<Tile<K>>) {
    /** Jede Kachel kommt an die oberste freie Stelle des zweispaltigen Rasters. */
    fun spots(): List<Spot<K>> {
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

    fun remove(k: K) = Board(tiles.filterNot { it.kind == k })
    fun add(k: K) = if (tiles.any { it.kind == k }) this else Board(tiles + Tile(k))
    fun put(t: Tile<K>) = if (tiles.any { it.kind == t.kind }) this else Board(tiles + t)
    fun resize(k: K, maxH: Int = 2) = Board(tiles.map { if (it.kind == k) it.next(maxH) else it })
    fun size(k: K, w: Int, h: Int) = Board(tiles.map { if (it.kind == k) it.copy(w = w, h = h) else it })
    /** [k] an die Stelle von [target] setzen. */
    fun move(k: K, target: K): Board<K> {
        val from = tiles.indexOfFirst { it.kind == k }; val to = tiles.indexOfFirst { it.kind == target }
        if (from < 0 || to < 0 || from == to) return this
        return Board(tiles.toMutableList().apply { add(to, removeAt(from)) })
    }
    fun toText() = if (tiles.isEmpty()) "-" else tiles.joinToString(",") { "${it.kind.name}:${it.w}x${it.h}" }

    companion object {
        val DEFAULT = Board(listOf(Tile(TileKind.KCAL, 2, 2), Tile(TileKind.SLEEP), Tile(TileKind.SPORT), Tile(TileKind.MOOD), Tile(TileKind.CYCLE), Tile(TileKind.PROTEIN, 1, 2), Tile(TileKind.WATER, 1, 2), Tile(TileKind.WEIGHT), Tile(TileKind.STEPS), Tile(TileKind.TRAININGS, 2, 2), Tile(TileKind.RECOVERY), Tile(TileKind.GOAL), Tile(TileKind.MEALS, 2, 2)))

        fun fromText(s: String): Board<TileKind> = parse(s, DEFAULT, TileKind.entries)

        /** Leer = Grundstellung; unbekannte Kacheln (ältere oder neuere Version) werden übersprungen. */
        fun <K : Enum<K>> parse(s: String, start: Board<K>, kinds: List<K>, maxH: Int = 2): Board<K> = if (s.isBlank()) start else Board(
            s.split(",").mapNotNull { p ->
                val kind = kinds.firstOrNull { it.name == p.substringBefore(":") } ?: return@mapNotNull null
                val size = p.substringAfter(":", "1x1")
                Tile(kind, size.substringBefore("x").toIntOrNull()?.coerceIn(1, 2) ?: 1, size.substringAfter("x").toIntOrNull()?.coerceIn(1, maxH) ?: 1)
            }.distinctBy { it.kind },
        )
    }
}

/** Je Bereich des Kachelrads ein eigenes Brett, zusammen in einer Zeile gespeichert: „ESSEN=…;SPORT=…“. */
data class Boards(private val texts: Map<Area, String> = emptyMap()) {
    fun of(a: Area): Board<Brick> = Board.parse(texts[a].orEmpty(), a.start, Brick.entries, 3)
    /** null = zurück zur Grundstellung. */
    fun with(a: Area, b: Board<Brick>?) = Boards(if (b == null || b == a.start) texts - a else texts + (a to b.toText()))
    fun changed(a: Area) = a in texts
    fun toText() = texts.entries.joinToString(";") { "${it.key.name}=${it.value}" }

    companion object {
        fun fromText(s: String) = Boards(s.split(";").mapNotNull { p ->
            val a = Area.entries.firstOrNull { it.name == p.substringBefore("=") } ?: return@mapNotNull null
            p.substringAfter("=", "").takeIf { it.isNotBlank() }?.let { a to it }
        }.toMap())
    }
}
