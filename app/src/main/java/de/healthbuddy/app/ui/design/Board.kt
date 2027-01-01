package de.healthbuddy.app.ui.design

import kotlin.math.abs
import kotlin.math.hypot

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
    /**
     * [k] so einsortieren, dass ihre Mitte möglichst nah an ([x], [y]) liegt (in Rasterfeldern); die anderen rücken so wenig wie möglich.
     * Nur vom Ziel abhängig, nicht vom Weg dorthin: Beim Ziehen springt deshalb nichts hin und her.
     */
    fun place(k: K, x: Float, y: Float): Board<K> {
        val from = tiles.indexOfFirst { it.kind == k }; if (from < 0) return this
        val old = spots().associateBy { it.tile.kind }; val rest = tiles.filterNot { it.kind == k }
        val ways = (0..rest.size).map { i -> rest.toMutableList().apply { add(i, tiles[from]) } } + tiles.indices.filter { it != from }.map { i -> tiles.toMutableList().apply { this[from] = tiles[i]; this[i] = tiles[from] } }
        return ways.map { Board<K>(it) }.minBy { b ->
            val s = b.spots()
            b.away(k, x, y, s) + .001f * s.sumOf { p -> if (p.tile.kind == k) 0 else old.getValue(p.tile.kind).let { abs(it.col - p.col) + abs(it.row - p.row) } }
        }
    }
    /** Abstand der Mitte von [k] zu ([x], [y]). */
    fun away(k: K, x: Float, y: Float, at: List<Spot<K>> = spots()): Float = at.firstOrNull { it.tile.kind == k }?.let { hypot(it.col + it.tile.w / 2f - x, it.row + it.tile.h / 2f - y) } ?: 0f
    /** Reihenfolge von [other] übernehmen; Kacheln, die dort fehlen, behalten ihren Platz in der Liste. */
    fun like(other: Board<K>): Board<K> { val next = other.tiles.filter { o -> tiles.any { it.kind == o.kind } }.iterator(); val known = other.tiles.map { it.kind }.toSet(); return Board(tiles.map { if (it.kind in known) next.next() else it }) }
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
        private const val TIDY = ";V=2"
        private val MOVED = setOf(Brick.GYM, Brick.RUN, Brick.SWIM, Brick.STRETCH)

        /** Zum Speichern; der Zusatz merkt sich, dass die Sportseite schon aufgeräumt ist. Er reist auch in der Sicherung mit. */
        fun store(s: String) = if (s.isBlank()) "" else s.removeSuffix(TIDY) + TIDY
        /** Gespeichertes lesen. Einmalig zieht eine selbst gebaute Sportseite um: Programme liegen jetzt hinter „Starten“, der Rest bleibt, wie er war. */
        fun load(s: String): String {
            if (s.endsWith(TIDY)) return s.removeSuffix(TIDY)
            val b = fromText(s); val t = b.of(Area.SPORT).tiles
            return if (!b.changed(Area.SPORT) || t.isEmpty()) s else b.with(Area.SPORT, Board(listOf(Tile(Brick.NOW, 2, 2)) + t.filter { it.kind !in MOVED && it.kind != Brick.NOW })).toText()
        }

        fun fromText(s: String) = Boards(s.split(";").mapNotNull { p ->
            val a = Area.entries.firstOrNull { it.name == p.substringBefore("=") } ?: return@mapNotNull null
            p.substringAfter("=", "").takeIf { it.isNotBlank() }?.let { a to it }
        }.toMap())
    }
}
