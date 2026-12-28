package app.velthar.ui.street

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Who gets which parts of [Figures]: the trade decides the clothes, the description the head and what is worn on it, and for
 * everybody else the number that is theirs alone, so that two farmers are two people.
 */
internal object Cast {
    /** The meshes of one person: numbers of [Figures] parts, then [WORN]. */
    private val EARS = Figures.COUNT; val MOUTH = EARS + Extra.entries.size; val COUNT = MOUTH + 1
    private val cache = HashMap<String, IntArray>()
    fun mesh(i: Int): FloatArray = if (i == MOUTH) Figures.mouth else if (i >= EARS) worn(Extra.entries[i - EARS]) else Figures.mesh(i)
    /** Null for a mesh whose corners are already in order. */
    fun index(i: Int): ShortArray? = if (i < Figures.COUNT) Figures.index(i) else null

    fun of(folk: Folk, extras: List<Extra>, female: Boolean, h: Int): IntArray = synchronized(cache) { cache.getOrPut("$folk $extras $female ${h % 60}") { parts(folk, extras, female, h).toIntArray() } }
    private fun parts(folk: Folk, extras: List<Extra>, female: Boolean, h: Int): List<Int> {
        val body: String; var cape: String? = null; val more = ArrayList<String>(); var hat: String? = null; var beard: String? = null
        when (folk) {
            Folk.MAN -> { body = listOf("ranger", "rogue")[h % 2] }
            Folk.WOMAN -> { body = listOf("rogue", "mage", "ranger")[h % 3] }
            Folk.ROVER -> { body = "rogue"; cape = "rogue" }
            Folk.RANGER -> { body = "ranger"; cape = "ranger"; more += "ranger:quiver" }
            Folk.KEEPER -> { body = "engineer"; if (h % 3 != 0) beard = "ranger" }
            Folk.COOK -> { body = "ranger" }
            Folk.FARMER -> { body = listOf("ranger", "engineer")[h % 2] }
            Folk.SMITH -> { body = "engineer"; more += "engineer:goggles" }
            Folk.GUARD -> { body = "knight"; cape = "knight"; hat = "knight:helmet" }
            Folk.ELDER -> { body = "mage"; beard = "barbarian" }
            Folk.GRANNY -> { body = "mage" }
            Folk.MAGE -> { body = "mage"; cape = "mage"; hat = "mage:hat" }
            Folk.NOBLE -> { body = "mage"; cape = "mage"; if (h % 2 == 0) beard = "ranger" }
            Folk.CHILD -> { body = listOf("rogue", "ranger")[h % 2] }
            Folk.CITY_MAN -> { body = listOf("engineer", "rogue")[h % 2] }
            Folk.CITY_WOMAN -> { body = listOf("rogue", "mage")[h % 2] }
        }
        if (Extra.HELMET in extras) hat = "knight:helmet"; if (Extra.POINTED in extras) hat = "mage:hat"; if (Extra.HOOD in extras || Extra.HAT in extras || (Extra.LONG in extras || Extra.SHORT in extras) && folk != Folk.GUARD) hat = null
        if (Extra.BEARD in extras) beard = if (h % 2 == 0) "barbarian" else "ranger"; if (female) beard = null
        val beast = Extra.WOLF in extras || Extra.LIZARD in extras
        val head = when {
            Extra.HOOD in extras -> { more += "rogue-hooded:cowl"; "rogue-hooded" }
            hat == "knight:helmet" -> "knight"
            Extra.SHORT in extras -> if (h % 2 == 0) "knight" else "ranger"
            Extra.LONG in extras -> if (h % 2 == 0) "rogue" else "mage"
            folk == Folk.ELDER -> "barbarian"
            folk == Folk.SMITH && !female -> { beard = null; "engineer" }
            folk == Folk.KEEPER && beard == null && !female -> "engineer"
            female -> if (h / 2 % 2 == 0) "rogue" else "mage"
            else -> listOf("ranger", "knight", "ranger", "engineer")[if (beard != null || folk == Folk.CHILD) h % 2 else h / 2 % 4]
        }
        val eyes = if (female) listOf("rogue", "mage")[h % 2] else when (folk) { Folk.ELDER, Folk.SMITH, Folk.KEEPER -> "barbarian"; Folk.CHILD -> "rogue-hooded"; else -> listOf("knight", "ranger", "engineer")[h / 3 % 3] }
        if (beast) { more.clear(); more += if (Extra.WOLF in extras) "beast:wolf" else "beast:lizard" }
        return buildList {
            add(Figures.part("$body:body")); if (cape != null) add(Figures.part("$cape:cape"))
            if (!beast) { add(Figures.part("$head:head")); add(Figures.part("$eyes:eyes")); add(MOUTH); if (beard != null) add(Figures.part("$beard:beard")); hat?.let { add(Figures.part(it)) } }
            more.forEach { add(Figures.part(it)) }; (if (Extra.WOLF in extras) extras + Extra.FOX else extras).filter { it in WORN }.distinct().forEach { add(EARS + it.ordinal) }
        }
    }
    /** What the models have no part for is made here and worn on the head's bone. */
    private val WORN = setOf(Extra.HAT, Extra.HORNS, Extra.EARS, Extra.FOX, Extra.TUSKS, Extra.SMALL_HORNS, Extra.SMALL_EARS, Extra.SMALL_FOX)
    private fun worn(e: Extra): FloatArray { val big = when (e) { Extra.SMALL_HORNS -> Extra.HORNS; Extra.SMALL_EARS -> Extra.EARS; Extra.SMALL_FOX -> Extra.FOX; else -> e }; val m = PersonMesh.of(2 * PersonMesh.FOLK + big.ordinal).copyOf(); val s = Mesh.STRIDE
        // How wide, how high, how deep; where its lowest corner sits on the large head; how far apart the two of a pair are.
        val (w, u, d, low, apart) = when (big) { Extra.HAT -> listOf(4.5f, 3.7f, 4.9f, 1.93f, 0f); Extra.HORNS -> listOf(3.6f, 2.5f, 3.4f, 2.02f, 0.12f); Extra.EARS -> listOf(3.7f, 4.0f, 4f, 1.48f, 0.21f); Extra.FOX -> listOf(4.3f, 3.0f, 4f, 1.93f, 0f); else -> listOf(4.0f, 3.2f, 4.0f, 1.33f, 0f) }
        var foot = 9f; for (o in m.indices step s) foot = minOf(foot, m[o + 1])
        for (o in m.indices step s) { m[o] = m[o] * w + if (m[o] > 0) apart else -apart; m[o + 1] = low + (m[o + 1] - foot) * u; m[o + 2] *= d; m[o + 9] = 27f; m[o + 10] = 255f }; return m }
}
