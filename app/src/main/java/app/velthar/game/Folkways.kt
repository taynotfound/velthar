package app.velthar.game

import app.velthar.data.tr

/**
 * How a village is built: walls, roofs and the plan of its streets come from the peoples its names come from (data/PeopleNames.kt).
 * Who lives there, what they do and what they want is worked out as ever.
 */
object Folkways {
    /** How the streets run. */
    enum class Plan { SQUARE, STREET, RING, GRID }
    /** [pools]: the peoples in PeopleNames.POOLS who build like that. */
    enum class Way(private val de: String, private val en: String, val pools: List<Int>, val plan: Plan) {
        TIMBER("Fachwerk und steile Ziegeldächer", "half-timbered houses under steep tiles", listOf(16, 17, 20), Plan.SQUARE),
        HALL("lange Hallen mit Grasdächern", "long halls roofed with turf", listOf(0, 1), Plan.STREET),
        ROUND("Rundhäuser aus Flechtwerk mit Strohkegeln", "round houses of wattle under cones of thatch", listOf(2, 3, 4, 15), Plan.RING),
        CLAY("Lehmziegel, Flachdächer und Treppen in der Sonne", "mud brick, flat roofs and stairs in the sun", listOf(11, 12, 19), Plan.SQUARE),
        COLUMN("weiße Säulenhallen und flache rote Dächer", "white colonnades and low red roofs", listOf(13, 14), Plan.GRID),
        BAY("Holzhäuser, deren Erker über die Gassen ragen", "timber houses whose bays lean over the lanes", listOf(18), Plan.SQUARE),
        JALI("Sandstein, Erker mit Kuppelchen und Spitzbögen", "sandstone, little domed balconies and pointed arches", listOf(7, 8), Plan.GRID),
        FITTED("fugenlose Steinmauern unter dickem Stroh", "seamless stone walls under deep thatch", listOf(6), Plan.GRID),
        PATIO("bunter Putz, Bogengänge und Tonziegel", "coloured plaster, arcades and clay tiles", listOf(5), Plan.GRID),
        PALM("Palmdachhäuser auf Steinplattformen", "palm-thatched houses on platforms of stone", listOf(9), Plan.STREET),
        SHUTTER("bunte Bretterhäuser mit Veranda und Fensterläden", "bright board houses with porches and shutters", listOf(10), Plan.STREET);
        val label get() = tr(de, en) }

    /** The same village is built the same way for ever. */
    fun of(villageId: String): Way { var h = 7; for (c in villageId) h = h * 31 + c.code; h = h xor (h ushr 15); h *= -0x7a143589; h = h xor (h ushr 13); return Way.entries[Math.floorMod(h, Way.entries.size)] }
    private const val MARK = "~"
    /** What the drawing needs to know, all in the name of the world. */
    fun world(villageId: String) = villageId + MARK + of(villageId).name
    fun inWorld(world: String): Way? = world.substringAfterLast(MARK, "").let { n -> Way.entries.firstOrNull { it.name == n } }

    private fun at(t: String) = t.split(' ').associate { e -> val (id, x, y) = e.split(':'); id to (x.toFloat() to y.toFloat()) }
    private val PLANS = mapOf(
        Plan.STREET to at("square:0.50:0.64 market:0.24:0.60 tavern:0.76:0.60 townhall:0.50:0.40 magic:0.24:0.36 guild:0.77:0.37 manor:0.50:0.14 tavern2:0.80:0.80 show:0.21:0.80 den:0.90:0.48 forest:0.09:0.92 landmark:0.22:0.12"),
        Plan.RING to at("square:0.50:0.52 market:0.21:0.60 tavern:0.79:0.60 townhall:0.50:0.27 magic:0.19:0.35 guild:0.81:0.35 manor:0.33:0.12 tavern2:0.73:0.81 show:0.27:0.81 den:0.92:0.70 forest:0.08:0.92 landmark:0.68:0.12"),
        Plan.GRID to at("square:0.50:0.60 market:0.20:0.60 tavern:0.80:0.60 townhall:0.50:0.36 magic:0.20:0.36 guild:0.80:0.36 manor:0.50:0.12 tavern2:0.80:0.82 show:0.20:0.80 den:0.92:0.47 forest:0.08:0.93 landmark:0.80:0.12"))
    fun place(villageId: String, site: String, x: Float, y: Float) = PLANS[of(villageId).plan]?.get(site) ?: (x to y)
    /** The streets of this plan, out of the usual ones [base] and the places [ids] there are. A ring runs round the houses, not through the middle. */
    fun roads(villageId: String, base: List<Pair<String, String>>, ids: Set<String>): List<Pair<String, String>> { fun first(vararg of: String) = of.first { it in ids }
        val more = listOf("gate" to "tavern2", "gate" to "show").filter { it.second in ids }
        return when (of(villageId).plan) { Plan.SQUARE -> base; Plan.STREET -> base; Plan.GRID -> (base + more).distinct()
            Plan.RING -> (base.filter { it != "townhall" to "manor" && it != "townhall" to "landmark" } + more + listOf("manor" to first("magic", "market"), "landmark" to first("guild", "tavern"), "manor" to "landmark")).filter { (a, b) -> a in ids && b in ids }.distinct() } }
}
