package app.velthar.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.velthar.data.Character
import app.velthar.data.Kind
import app.velthar.data.kindOf
import app.velthar.game.Place
import app.velthar.game.Town
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import app.velthar.game.LifeMap as TownPlan

/*
 * The painted town (CONCEPT.md 4a, 4b): one set of models for Velthar, where every player stands, and for your
 * own town, where your companions live. Buildings have walls with a shaded side, tiled roofs, doors, windows and
 * chimneys; people are little figures in cloaks whose head is their portrait. Smoke rises, water glitters, and
 * as the real evening comes the colours sink and the windows start to glow.
 */

/** Someone standing in a painted town: a player, one of your companions or one of the townsfolk. */
data class Figure(
    val id: String, val name: String, val place: String, val kind: Kind,
    val face: String = "",                 // an emoji; blank shows the first letter
    val character: Character? = null,      // companions show their portrait
    val buddy: String? = null,             // emoji of the companion walking with a player
    val says: String? = null,              // speech bubble right now
    val about: String = "",                // for screen readers: where they are, what they do
    val pet: Boolean = false,              // animals have a low body instead of a cloak
    val badge: String? = null,             // a small sign over the head (a gift)
) { enum class Kind { ME, FRIEND, PLAYER, COMPANION, FOLK } }

/** What a building looks like from outside. */
enum class Look {
    COTTAGE, STONE, HUT, MANOR, SHOP, BLOCK, INN, TOWER, SPIRE, HALL, THEATRE, BARN, GATE, FOUNTAIN, WELL, STALLS, GROVE, WATERSIDE,
    GARDEN, LOT, BATH, STAGE, DOME, LOOKOUT, TENTS, RUINS, CRATER, BUNKER, TREEHOUSE, TOWNHALL;
    /** Wide things get a wide tap target and room for a longer name. */
    val wide get() = this in setOf(GATE, FOUNTAIN, STALLS, GARDEN, GROVE, WATERSIDE, HALL, THEATRE, INN, MANOR, BATH, STAGE, TOWNHALL)
    /** How many house sizes the model needs to be seen whole. */
    val span get() = when (this) {
        FOUNTAIN, STALLS -> 4.3f; GATE -> 3.8f
        TOWNHALL -> 3.0f
        MANOR, WATERSIDE, CRATER, BATH -> 3.4f
        WELL, GARDEN, TENTS, RUINS, TREEHOUSE -> 3.2f
        INN, GROVE, TOWER, SPIRE, LOOKOUT, STAGE, BUNKER -> 2.8f
        else -> 2.3f
    }
}

/** Something that stands in a town: a building, a house, an empty lot. [lit]: someone is in (windows glow, the chimney smokes). */
data class Site(
    val id: String, val x: Float, val y: Float, val look: Look, val name: String, val seed: Int = id.hashCode(),
    val scale: Float = 1f, val badge: String? = null, val lit: Boolean = true,
)

/** The model a place on a map is built from. */
fun lookOf(p: Place): Look = when (p.id) {
    "square" -> Look.FOUNTAIN
    "market", "scrap" -> Look.STALLS
    "gate" -> Look.GATE
    "tavern" -> Look.INN
    "cafe", "spaeti", "bakery" -> Look.SHOP
    "raven" -> Look.TOWER
    "temple" -> Look.SPIRE
    "library", "uni", "church" -> Look.HALL
    "masks" -> Look.THEATRE
    "workshop", "studio", "gym", "stable" -> Look.BARN
    "forest", "park" -> Look.GROVE
    "river" -> Look.WATERSIDE
    "garden" -> Look.GARDEN
    "office", "club", "flat" -> Look.BLOCK
    "shelter" -> Look.HUT
    "pump", "well" -> Look.WELL
    "bunker" -> Look.BUNKER
    "ruins" -> Look.RUINS
    "glimmer" -> Look.CRATER
    "caravan" -> Look.TENTS
    "tower", "lookout" -> Look.LOOKOUT
    "bath" -> Look.BATH
    "stage" -> Look.STAGE
    "observatory" -> Look.DOME
    "townhall" -> Look.TOWNHALL
    // Only in villages and the cities of other worlds (game/Travel.kt).
    "guild" -> Look.BARN
    "magic" -> Look.TOWER
    "manor" -> Look.MANOR
    "den" -> Look.HUT
    "riverbank" -> Look.WATERSIDE
    else -> when { "home" in p.tags -> Look.COTTAGE; "outdoor" in p.tags -> Look.GROVE; else -> Look.STONE }
}

fun sitesOf(plan: TownPlan) = plan.places.map { Site(it.id, it.x, it.y, lookOf(it), it.name) }
fun roadsOf(plan: TownPlan) = plan.roads.map { (a, b) -> Offset(a.x, a.y) to Offset(b.x, b.y) }

/** How many stand side by side in front of a place, and in how many rows: a city has room for a crowd. */
private fun crowdRow(site: Site, city: Boolean) = if (site.look.wide) (if (city) 6 else 4) else (if (city) 4 else 2)
private fun crowdRows(city: Boolean) = if (city) 3 else 2

/** Velthar's districts stand larger than the houses around them, so you find them from afar. */
internal const val DISTRICT = 1.45f
private val PAVE = Color(0xFFCFC3A8)

/**
 * The houses that fill Velthar between its districts: nobody lives there, but without them the city would be empty.
 * They keep off the roads, the river and the room in front of every place, where the crowd stands. [lot]: house size in dp.
 */
internal fun cityHouses(city: Town.City, lot: Float): List<Site> {
    val plan = city.plan
    val w = city.w.toFloat(); val h = city.h.toFloat()
    val roads = plan.roads.map { (a, b) -> Offset(a.x * w, a.y * h) to Offset(b.x * w, b.y * h) }
    val river = plan.places.firstOrNull { it.id == "river" }?.let { it.x * w + lot * 2.4f }
    val rnd = kotlin.random.Random(7)
    val out = mutableListOf<Site>()
    var y = h * city.top + lot * 1.6f; var row = 0
    while (y < h * city.bottom - lot * 0.6f) {
        var x = w * city.left + lot * (0.8f + (row % 2) * 0.6f)
        while (x < w * city.right - lot * 0.7f) {
            val o = Offset(x + (rnd.nextFloat() - 0.5f) * lot * 0.3f, y + (rnd.nextFloat() - 0.5f) * lot * 0.2f)
            val free = plan.places.none { p ->
                val dx = o.x - p.x * w; val dy = o.y - p.y * h
                abs(dx) < lot * (if (lookOf(p).wide) 2.6f else 2.0f) * DISTRICT && dy > -lot * 1.7f * DISTRICT && dy < lot * 4.2f
            } && roads.none { (a, b) -> toSegment(o, a, b).first < lot * 0.72f } && (river == null || o.x < river - lot * 2.9f)
            val look = if (rnd.nextInt(4) == 0) Look.STONE else Look.COTTAGE
            if (free && rnd.nextInt(10) < 9) out += Site("house${out.size}", o.x / w, o.y / h, look, "", rnd.nextInt(), scale = 0.8f, lit = rnd.nextInt(3) == 0)
            x += lot * 1.25f
        }
        y += lot * 1.15f; row++
    }
    return out
}

// ---------------------------------------------------------------------------------------------- colours

private val ROOFS = listOf(0xFFB5533C, 0xFF5E7184, 0xFFC08A3E, 0xFF7A4B6B, 0xFF4F7A5B, 0xFF9A6A4A).map { Color(it) }
private val CLOTH = listOf(0xFFC0473A, 0xFF3E7CB1, 0xFFE0B03C, 0xFF4C9A6A).map { Color(it) }
private val WALL = Color(0xFFF2E6CC)
private val STONEWALL = Color(0xFFD9D2C3)
private val MUD = Color(0xFFCDB592)
private val WOODWALL = Color(0xFFA47C56)
private val WOOD = Color(0xFF6B4A32)
private val DOOR = Color(0xFF5A3D28)
private val STONE = Color(0xFFBDB5A4)
private val FRAME = Color(0xFF4A3A2C)
private val PANE = Color(0xFF7FA0B0)
private val THATCH = Color(0xFFC9A86A)
private val CONCRETE = Color(0xFF9FA3A1)
private val EARTH = Color(0xFFB79A6E)
private val WATER = Color(0xFF6FA9CB)
private val WATER_LIGHT = Color(0xFFB5DCEE)
private val GLOW = Color(0xFFFFD27A)

/** The ground of a world: Velthar is green, Halvern is paved, the Ash Age is dust. */
internal class Land(val near: Color, val far: Color, val path: Color, val edge: Color, val leaf: Color, val leafLight: Color, val tuft: Color, val flowers: Boolean, val pines: Boolean)

internal fun landOf(world: String) = when (world) {
    "halvern", "neonia", "wahrstadt" -> Land(Color(0xFF93A383), Color(0xFF82937A), Color(0xFFD3CFC6), Color(0xFFA9A59B), Color(0xFF4D7A52), Color(0xFF6A9862), Color(0xFF7F9072), true, false)
    "aschezeit" -> Land(Color(0xFFB89E77), Color(0xFFA58A64), Color(0xFF8F785A), Color(0xFF6F5B44), Color(0xFF77703F), Color(0xFF948B50), Color(0xFF9C8662), false, false)
    else -> Land(Color(0xFF8DAA68), Color(0xFF7B9A5A), Color(0xFFE6D5AC), Color(0xFFBFA878), Color(0xFF4F7F4A), Color(0xFF6C9A58), Color(0xFF799A56), true, true)
}

/** The same colour as the light goes: darker and bluer. */
private fun dusk(c: Color, t: Float) = lerp(c, Color(c.red * 0.30f, c.green * 0.36f, c.blue * 0.52f, c.alpha), t)
private fun shade(c: Color, k: Float = 0.14f) = lerp(c, Color.Black, k)

// ---------------------------------------------------------------------------------------------- the models

/** Paints with the light of the hour. [s]: the size of an ordinary house in px · [t]: how dark it is, 0 day … 1 night. */
private class Pen(val d: DrawScope, val s: Float, val t: Float, val land: Land) {
    fun c(color: Color) = dusk(color, t)
    fun rect(x: Float, y: Float, w: Float, h: Float, color: Color) = d.drawRect(c(color), Offset(x, y), Size(w, h))
    fun round(x: Float, y: Float, w: Float, h: Float, r: Float, color: Color) = d.drawRoundRect(c(color), Offset(x, y), Size(w, h), CornerRadius(r))
    fun oval(x: Float, y: Float, w: Float, h: Float, color: Color) = d.drawOval(c(color), Offset(x, y), Size(w, h))
    fun dot(x: Float, y: Float, r: Float, color: Color) = d.drawCircle(c(color), r, Offset(x, y))
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, w: Float, color: Color) = d.drawLine(c(color), Offset(x1, y1), Offset(x2, y2), w, StrokeCap.Round)
    fun poly(color: Color, vararg p: Float) = d.drawPath(Path().apply { moveTo(p[0], p[1]); var i = 2; while (i < p.size) { lineTo(p[i], p[i + 1]); i += 2 }; close() }, c(color))
    fun shadow(cx: Float, y: Float, rx: Float) = d.drawOval(Color.Black.copy(alpha = 0.16f), Offset(cx - rx, y - rx * 0.22f), Size(rx * 2, rx * 0.44f))

    /** A window with a frame and a cross: dull by day, warm at night when someone is in. */
    fun window(x: Float, y: Float, w: Float, h: Float, lit: Boolean = true) {
        d.drawRect(c(FRAME), Offset(x - w * 0.14f, y - h * 0.14f), Size(w * 1.28f, h * 1.28f))
        d.drawRect(if (lit) lerp(PANE, GLOW, t) else c(shade(PANE, 0.2f)), Offset(x, y), Size(w, h))
        d.drawLine(c(FRAME), Offset(x + w / 2, y), Offset(x + w / 2, y + h), w * 0.12f)
        d.drawLine(c(FRAME), Offset(x, y + h / 2), Offset(x + w, y + h / 2), w * 0.12f)
    }

    /** A door with a round top; [x], [y] is its top left corner. */
    fun door(x: Float, y: Float, w: Float, h: Float, color: Color = DOOR) {
        dot(x + w / 2, y + w / 2, w / 2, color); rect(x, y + w / 2, w, h - w / 2, color)
        dot(x + w * 0.76f, y + h * 0.6f, w * 0.08f, GLOW)
    }

    /** A gable roof: a lit and a shaded side, two rows of tiles, a dark eave. */
    fun roof(cx: Float, top: Float, w: Float, h: Float, color: Color) {
        val l = cx - w / 2; val r = cx + w / 2; val b = top + h
        poly(color, l, b, cx, top, r, b)
        poly(shade(color), cx, top, r, b, cx, b)
        for (k in 1..2) { val y = top + h * k / 3f; val half = w / 2 * k / 3f; d.drawLine(c(shade(color, 0.24f)), Offset(cx - half, y), Offset(cx + half, y), s * 0.03f) }
        d.drawLine(c(shade(color, 0.34f)), Offset(l, b), Offset(r, b), s * 0.06f)
    }

    /** A house standing on [by]: wall with a shaded side, foundation, door, windows, roof, chimney. */
    fun house(cx: Float, by: Float, w: Float, h: Float, roof: Color, wall: Color = WALL, lit: Boolean = true, timber: Boolean = false, floors: Int = 1, chimney: Boolean = true) {
        val wallH = h * (if (floors > 1) 0.62f else 0.5f)
        val l = cx - w / 2; val top = by - wallH
        shadow(cx, by, w * 0.64f)
        if (chimney) { rect(cx + w * 0.2f, by - h * 0.97f, w * 0.14f, h * 0.4f, STONE); rect(cx + w * 0.18f, by - h, w * 0.18f, h * 0.05f, shade(STONE, 0.28f)) }
        rect(l, top, w, wallH, wall)
        rect(l + w * 0.82f, top, w * 0.18f, wallH, shade(wall))
        rect(l, by - h * 0.05f, w, h * 0.05f, shade(STONE, 0.22f))
        if (timber) {
            val k = s * 0.035f
            for (f in listOf(0.01f, 0.36f, 0.64f, 0.99f)) line(l + w * f, top, l + w * f, by - h * 0.05f, k, WOOD)
            line(l, top + k, l + w, top + k, k, WOOD)
            if (floors > 1) line(l, top + wallH * 0.5f, l + w, top + wallH * 0.5f, k, WOOD)
        }
        val ww = w * 0.17f
        for (f in 0 until floors) {
            val wy = top + wallH * (if (floors > 1) 0.1f + f * 0.5f else 0.22f)
            window(l + w * 0.12f, wy, ww, ww, lit); window(l + w * 0.6f, wy, ww, ww, lit)
        }
        val dw = w * 0.2f; val dh = wallH * (if (floors > 1) 0.4f else 0.64f)
        door(cx - dw / 2 - w * 0.02f, by - dh, dw, dh)
        roof(cx, by - h, w * 1.26f, h - wallH + s * 0.03f, roof)
    }

    /** A hall with columns, a step and a low gable: libraries, schools, theatres. */
    fun hall(cx: Float, by: Float, k: Float, roof: Color, lit: Boolean) {
        val w = k * 1.5f; val l = cx - w / 2
        shadow(cx, by, w * 0.62f)
        rect(l, by - k * 0.72f, w, k * 0.72f, WALL); rect(l + w * 0.88f, by - k * 0.72f, w * 0.12f, k * 0.72f, shade(WALL))
        window(l + w * 0.17f, by - k * 0.54f, k * 0.15f, k * 0.22f, lit); window(l + w * 0.73f, by - k * 0.54f, k * 0.15f, k * 0.22f, lit)
        door(cx - k * 0.12f, by - k * 0.42f, k * 0.24f, k * 0.42f)
        for (i in 0..3) { rect(l + w * (0.04f + i * 0.285f), by - k * 0.7f, k * 0.09f, k * 0.64f, STONEWALL); rect(l + w * (0.04f + i * 0.285f) + k * 0.06f, by - k * 0.7f, k * 0.03f, k * 0.64f, shade(STONEWALL)) }
        rect(l - k * 0.06f, by - k * 0.07f, w + k * 0.12f, k * 0.07f, shade(STONE, 0.2f))
        roof(cx, by - k * 1.12f, w * 1.1f, k * 0.42f, roof)
    }

    fun tree(cx: Float, by: Float, r: Float, pine: Boolean = false) {
        shadow(cx, by, r * 0.9f)
        rect(cx - r * 0.13f, by - r * 0.7f, r * 0.26f, r * 0.7f, WOOD)
        if (pine) {
            poly(land.leaf, cx - r * 0.8f, by - r * 0.5f, cx, by - r * 1.7f, cx + r * 0.8f, by - r * 0.5f)
            poly(land.leafLight, cx - r * 0.6f, by - r * 1.2f, cx, by - r * 2.3f, cx + r * 0.6f, by - r * 1.2f)
            poly(shade(land.leaf, 0.1f), cx, by - r * 1.7f, cx + r * 0.8f, by - r * 0.5f, cx, by - r * 0.5f)
        } else {
            dot(cx, by - r * 1.25f, r, land.leaf)
            dot(cx + r * 0.3f, by - r * 1.05f, r * 0.72f, shade(land.leaf, 0.12f))
            dot(cx - r * 0.28f, by - r * 1.5f, r * 0.6f, land.leafLight)
        }
    }
    fun bush(cx: Float, by: Float, r: Float) { dot(cx, by - r * 0.7f, r, land.leaf); dot(cx - r * 0.5f, by - r * 0.5f, r * 0.7f, land.leafLight) }
    fun barrel(cx: Float, by: Float, r: Float) { rect(cx - r, by - r * 2.2f, r * 2, r * 2.2f, WOOD); rect(cx - r, by - r * 1.6f, r * 2, r * 0.22f, FRAME); rect(cx - r, by - r * 0.8f, r * 2, r * 0.22f, FRAME) }
    fun crate(cx: Float, by: Float, r: Float) { rect(cx - r, by - r * 1.6f, r * 2, r * 1.6f, shade(THATCH, 0.2f)); line(cx - r, by - r * 1.6f, cx + r, by, r * 0.16f, WOOD) }

    /** A stretch of town wall seen from the front, with battlements; its foot on [by]. */
    fun wall(x1: Float, x2: Float, by: Float) {
        val h = s * 0.62f
        rect(x1, by - h, x2 - x1, h, STONEWALL)
        rect(x1, by - h * 0.2f, x2 - x1, h * 0.2f, shade(STONEWALL, 0.18f))
        var x = x1
        while (x < x2 - s * 0.08f) { rect(x, by - h - s * 0.14f, min(s * 0.16f, x2 - x), s * 0.14f, STONEWALL); x += s * 0.3f }
        var y = by - h + s * 0.16f; var row = 0
        while (y < by - s * 0.14f) {
            line(x1, y, x2, y, s * 0.015f, shade(STONEWALL, 0.2f))
            var jx = x1 + (row % 2) * s * 0.2f
            while (jx < x2) { line(jx, y, jx, y + s * 0.15f, s * 0.015f, shade(STONEWALL, 0.2f)); jx += s * 0.4f }
            y += s * 0.15f; row++
        }
    }
    /** The wall running away from you along the side: a strip with its walk on top. */
    fun sideWall(x: Float, y1: Float, y2: Float) {
        rect(x - s * 0.2f, y1 - s * 0.62f, s * 0.4f, y2 - y1, shade(STONEWALL, 0.12f)); rect(x - s * 0.2f, y1 - s * 0.62f, s * 0.12f, y2 - y1, STONEWALL)
    }
    /** A wall tower with a pointed roof and a lit window. */
    fun keep(cx: Float, by: Float) {
        val w = s * 0.72f; val h = s * 1.2f
        shadow(cx, by, w * 0.7f)
        rect(cx - w / 2, by - h, w, h, STONEWALL); rect(cx + w * 0.22f, by - h, w * 0.28f, h, shade(STONEWALL))
        window(cx - w * 0.12f, by - h * 0.68f, w * 0.24f, w * 0.3f)
        poly(ROOFS[1], cx - w * 0.64f, by - h, cx, by - h - s * 0.8f, cx + w * 0.64f, by - h)
        poly(shade(ROOFS[1], 0.18f), cx, by - h - s * 0.8f, cx + w * 0.64f, by - h, cx, by - h)
    }

    /** Paved ground under a fountain or a market, with a few cobbles. */
    fun plaza(cx: Float, cy: Float, rx: Float, ry: Float, seed: Int) {
        oval(cx - rx, cy - ry, rx * 2, ry * 2, land.path)
        d.drawOval(c(land.edge), Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2), style = Stroke(s * 0.05f))
        val rnd = kotlin.random.Random(seed)
        repeat(14) {
            val a = rnd.nextFloat() * 6.283f; val q = 0.25f + rnd.nextFloat() * 0.6f
            oval(cx + cos(a) * rx * q - s * 0.07f, cy + sin(a) * ry * q - s * 0.035f, s * 0.14f, s * 0.07f, shade(land.path, 0.1f))
        }
    }

    /** One building, standing with its foot on [cx], [by]. */
    fun model(site: Site, cx: Float, by: Float) {
        val k = s * site.scale
        val roof = ROOFS[Math.floorMod(site.seed, ROOFS.size)]
        val lit = site.lit
        when (site.look) {
            Look.COTTAGE -> { house(cx, by, k * 0.95f, k * 0.9f, roof, lit = lit, timber = true); bush(cx - k * 0.66f, by, k * 0.15f) }
            Look.STONE -> { house(cx, by, k * 0.9f, k * 1.08f, roof, STONEWALL, lit, floors = 2); bush(cx + k * 0.62f, by, k * 0.14f) }
            Look.HUT -> house(cx, by, k * 0.8f, k * 0.72f, THATCH, MUD, lit, chimney = false)
            Look.TREEHOUSE -> {
                // Pip's home, the one house that is not like the others: an old tree with a crooked little house in
                // its crown, a ladder up, a lantern on a branch, a letterbox for questions – and the owl herself.
                val plum = Color(0xFF7A4E8C)
                shadow(cx, by, k * 0.95f)
                dot(cx - k * 0.56f, by - k * 1.5f, k * 0.56f, land.leaf); dot(cx + k * 0.58f, by - k * 1.46f, k * 0.6f, shade(land.leaf, 0.12f))
                dot(cx, by - k * 1.98f, k * 0.72f, land.leaf); dot(cx - k * 0.34f, by - k * 2.2f, k * 0.42f, land.leafLight)
                poly(WOOD, cx - k * 0.36f, by, cx - k * 0.19f, by - k * 1.28f, cx + k * 0.19f, by - k * 1.28f, cx + k * 0.36f, by)
                poly(shade(WOOD, 0.22f), cx + k * 0.05f, by - k * 1.28f, cx + k * 0.19f, by - k * 1.28f, cx + k * 0.36f, by, cx + k * 0.1f, by)
                door(cx - k * 0.12f, by - k * 0.4f, k * 0.2f, k * 0.4f)
                line(cx + k * 0.12f, by - k * 1.08f, cx + k * 0.84f, by - k * 1.3f, k * 0.09f, WOOD)
                line(cx + k * 0.74f, by - k * 1.26f, cx + k * 0.74f, by - k * 1.1f, k * 0.025f, FRAME)
                rect(cx + k * 0.68f, by - k * 1.1f, k * 0.12f, k * 0.15f, FRAME)
                d.drawCircle(GLOW.copy(alpha = 0.25f + 0.2f * t), k * 0.2f, Offset(cx + k * 0.74f, by - k * 1.03f))
                d.drawRect(GLOW, Offset(cx + k * 0.7f, by - k * 1.08f), Size(k * 0.08f, k * 0.11f))
                rect(cx - k * 0.52f, by - k * 1.33f, k * 1.02f, k * 0.07f, shade(WOOD, 0.3f))
                poly(WALL, cx - k * 0.36f, by - k * 1.33f, cx - k * 0.41f, by - k * 1.8f, cx + k * 0.33f, by - k * 1.85f, cx + k * 0.36f, by - k * 1.33f)
                poly(shade(WALL), cx + k * 0.22f, by - k * 1.33f, cx + k * 0.2f, by - k * 1.84f, cx + k * 0.33f, by - k * 1.85f, cx + k * 0.36f, by - k * 1.33f)
                window(cx - k * 0.02f, by - k * 1.7f, k * 0.17f, k * 0.17f)
                door(cx - k * 0.3f, by - k * 1.6f, k * 0.15f, k * 0.27f, plum)
                poly(plum, cx - k * 0.58f, by - k * 1.76f, cx - k * 0.1f, by - k * 2.42f, cx + k * 0.52f, by - k * 1.83f)
                poly(shade(plum, 0.2f), cx - k * 0.1f, by - k * 2.42f, cx + k * 0.52f, by - k * 1.83f, cx - k * 0.04f, by - k * 1.79f)
                line(cx - k * 0.1f, by - k * 2.42f, cx - k * 0.02f, by - k * 2.6f, k * 0.03f, FRAME)
                for (i in 0..1) line(cx - k * (0.6f - i * 0.17f), by, cx - k * (0.47f - i * 0.17f), by - k * 1.33f, k * 0.035f, FRAME)
                for (i in 1..6) { val f = i / 7f; line(cx - k * 0.6f + k * 0.13f * f, by - k * 1.33f * f, cx - k * 0.43f + k * 0.13f * f, by - k * 1.33f * f, k * 0.03f, FRAME) }
                rect(cx + k * 0.66f, by - k * 0.44f, k * 0.045f, k * 0.44f, WOOD); round(cx + k * 0.56f, by - k * 0.6f, k * 0.24f, k * 0.17f, k * 0.06f, Color(0xFFB5483A))
                rect(cx + k * 0.61f, by - k * 0.53f, k * 0.14f, k * 0.025f, shade(Color(0xFFB5483A), 0.45f))
                oval(cx + k * 0.38f, by - k * 1.44f, k * 0.17f, k * 0.22f, Color(0xFF8B6B4A)); oval(cx + k * 0.42f, by - k * 1.36f, k * 0.09f, k * 0.12f, Color(0xFFD8C3A0))
                for (e in listOf(0.425f, 0.505f)) { d.drawCircle(Color.White, k * 0.035f, Offset(cx + k * e, by - k * 1.39f)); d.drawCircle(Color.Black, k * 0.016f, Offset(cx + k * e, by - k * 1.39f)) }
                dot(cx + k * 0.7f, by - k * 1.88f, k * 0.3f, land.leafLight)
                bush(cx - k * 0.78f, by, k * 0.16f)
            }
            Look.MANOR -> {
                // Your own house: a tower with a flag beside a timbered hall.
                val tx = cx + k * 0.66f
                shadow(tx, by, k * 0.36f)
                rect(tx - k * 0.23f, by - k * 1.42f, k * 0.46f, k * 1.42f, STONEWALL); rect(tx + k * 0.11f, by - k * 1.42f, k * 0.12f, k * 1.42f, shade(STONEWALL))
                roof(tx, by - k * 1.9f, k * 0.62f, k * 0.5f, ROOFS[0])
                window(tx - k * 0.08f, by - k * 1.16f, k * 0.15f, k * 0.2f, lit); window(tx - k * 0.08f, by - k * 0.7f, k * 0.15f, k * 0.2f, lit)
                line(tx, by - k * 1.9f, tx, by - k * 2.28f, k * 0.035f, FRAME)
                house(cx - k * 0.14f, by, k * 1.25f, k * 1.2f, ROOFS[0], lit = lit, timber = true, floors = 2)
            }
            Look.SHOP -> {
                house(cx, by, k * 1.05f, k * 0.95f, roof, lit = lit)
                val l = cx - k * 0.56f; val y = by - k * 0.5f      // a striped awning over the front
                for (i in 0 until 7) rect(l + i * k * 0.16f, y, k * 0.16f, k * 0.11f, if (i % 2 == 0) CLOTH[Math.floorMod(site.seed, CLOTH.size)] else WALL)
                crate(cx - k * 0.74f, by, k * 0.11f); crate(cx + k * 0.7f, by, k * 0.1f)
            }
            Look.BLOCK -> {
                val w = k * 1.0f; val h = k * 1.55f; val l = cx - w / 2
                shadow(cx, by, w * 0.62f)
                rect(l, by - h, w, h, STONEWALL); rect(l + w * 0.84f, by - h, w * 0.16f, h, shade(STONEWALL))
                rect(l - k * 0.04f, by - h - k * 0.07f, w + k * 0.08f, k * 0.09f, shade(STONE, 0.3f))
                for (row in 0..2) for (col in 0..2) window(l + w * (0.09f + col * 0.26f), by - h + k * (0.14f + row * 0.4f), w * 0.15f, k * 0.2f, lit && Math.floorMod(row * 3 + col + site.seed, 4) != 0)
                door(cx - w * 0.11f, by - k * 0.3f, w * 0.22f, k * 0.3f)
            }
            Look.INN -> {
                house(cx, by, k * 1.45f, k * 1.15f, roof, lit = true, timber = true, floors = 2)
                line(cx - k * 0.74f, by - k * 0.74f, cx - k * 1.0f, by - k * 0.74f, k * 0.045f, WOOD)   // the sign
                rect(cx - k * 1.08f, by - k * 0.7f, k * 0.24f, k * 0.2f, Color(0xFFE2BE78)); dot(cx - k * 0.96f, by - k * 0.6f, k * 0.05f, WOOD)
                barrel(cx + k * 0.88f, by, k * 0.1f); barrel(cx + k * 1.07f, by + k * 0.03f, k * 0.09f)
            }
            Look.TOWER -> {
                shadow(cx, by, k * 0.44f)
                rect(cx - k * 0.27f, by - k * 1.36f, k * 0.54f, k * 1.36f, STONEWALL); rect(cx + k * 0.13f, by - k * 1.36f, k * 0.14f, k * 1.36f, shade(STONEWALL))
                rect(cx - k * 0.34f, by - k * 1.42f, k * 0.68f, k * 0.09f, shade(STONE, 0.2f))            // a ledge for the ravens
                roof(cx, by - k * 1.98f, k * 0.76f, k * 0.58f, roof)
                window(cx - k * 0.09f, by - k * 1.12f, k * 0.17f, k * 0.22f, lit); window(cx - k * 0.09f, by - k * 0.68f, k * 0.17f, k * 0.22f, lit)
                door(cx - k * 0.1f, by - k * 0.32f, k * 0.2f, k * 0.32f)
            }
            Look.SPIRE -> {
                house(cx + k * 0.22f, by, k * 1.0f, k * 0.95f, roof, STONEWALL, lit, chimney = false)
                shadow(cx - k * 0.5f, by, k * 0.32f)
                rect(cx - k * 0.69f, by - k * 1.3f, k * 0.4f, k * 1.3f, STONEWALL); rect(cx - k * 0.4f, by - k * 1.3f, k * 0.11f, k * 1.3f, shade(STONEWALL))
                roof(cx - k * 0.49f, by - k * 2.05f, k * 0.52f, k * 0.76f, roof)
                d.drawCircle(lerp(PANE, GLOW, t), k * 0.09f, Offset(cx - k * 0.5f, by - k * 0.98f))
                door(cx - k * 0.59f, by - k * 0.3f, k * 0.18f, k * 0.3f)
            }
            Look.HALL -> hall(cx, by, k, roof, lit)
            Look.TOWNHALL -> {
                // Two wings, a gable in the middle and a clock tower over the door: the one house everybody in town knows.
                val red = ROOFS[0]
                shadow(cx, by, k * 1.15f)
                rect(cx - k * 1.05f, by - k * 0.72f, k * 2.1f, k * 0.72f, WALL); rect(cx + k * 0.9f, by - k * 0.72f, k * 0.15f, k * 0.72f, shade(WALL))
                poly(red, cx - k * 1.16f, by - k * 0.7f, cx - k * 0.95f, by - k * 1.08f, cx + k * 0.95f, by - k * 1.08f, cx + k * 1.16f, by - k * 0.7f)
                line(cx - k * 1.16f, by - k * 0.7f, cx + k * 1.16f, by - k * 0.7f, k * 0.05f, shade(red, 0.34f))
                for (dx in listOf(-0.9f, -0.56f, 0.4f, 0.74f)) window(cx + k * dx, by - k * 0.52f, k * 0.15f, k * 0.24f, lit)
                rect(cx - k * 0.3f, by - k * 1.55f, k * 0.6f, k * 1.55f, STONEWALL); rect(cx + k * 0.17f, by - k * 1.55f, k * 0.13f, k * 1.55f, shade(STONEWALL))
                roof(cx, by - k * 2.2f, k * 0.82f, k * 0.66f, red)
                line(cx, by - k * 2.2f, cx, by - k * 2.42f, k * 0.03f, FRAME); dot(cx, by - k * 2.44f, k * 0.045f, GLOW)
                dot(cx, by - k * 1.25f, k * 0.19f, FRAME); d.drawCircle(lerp(WALL, GLOW, t), k * 0.155f, Offset(cx, by - k * 1.25f))   // the clock
                line(cx, by - k * 1.25f, cx, by - k * 1.36f, k * 0.025f, FRAME); line(cx, by - k * 1.25f, cx + k * 0.08f, by - k * 1.21f, k * 0.025f, FRAME)
                window(cx - k * 0.08f, by - k * 0.93f, k * 0.16f, k * 0.2f, lit)
                door(cx - k * 0.15f, by - k * 0.5f, k * 0.3f, k * 0.5f)
                rect(cx - k * 0.42f, by - k * 0.05f, k * 0.84f, k * 0.07f, shade(STONE, 0.15f))
                rect(cx - k * 0.98f, by - k * 0.4f, k * 0.045f, k * 0.42f, WOOD); rect(cx - k * 1.18f, by - k * 0.52f, k * 0.42f, k * 0.28f, WOOD); rect(cx - k * 1.13f, by - k * 0.48f, k * 0.14f, k * 0.18f, WALL); rect(cx - k * 0.96f, by - k * 0.46f, k * 0.14f, k * 0.16f, WALL)   // the notice board
            }
            Look.THEATRE -> {
                hall(cx, by, k, Color(0xFF7A4B6B), lit)
                dot(cx - k * 0.15f, by - k * 0.9f, k * 0.085f, WALL); dot(cx + k * 0.15f, by - k * 0.9f, k * 0.085f, Color(0xFF2E2A33))   // the two masks
            }
            Look.BARN -> {
                house(cx, by, k * 1.3f, k * 1.0f, Color(0xFF8A5A3C), WOODWALL, lit)
                rect(cx - k * 0.26f, by - k * 0.42f, k * 0.52f, k * 0.42f, DOOR); line(cx, by - k * 0.42f, cx, by, k * 0.03f, WOOD)   // a door wide enough for a cart
                oval(cx + k * 0.74f, by - k * 0.22f, k * 0.36f, k * 0.26f, THATCH)
            }
            Look.GATE -> {
                shadow(cx, by, k * 1.2f)
                rect(cx - k * 1.5f, by - k * 0.55f, k * 3.0f, k * 0.55f, STONEWALL)                          // the town wall on both sides
                for (i in 0 until 10) rect(cx - k * 1.5f + i * k * 0.305f, by - k * 0.66f, k * 0.17f, k * 0.12f, STONEWALL)
                for (dx in listOf(-0.68f, 0.32f)) {
                    rect(cx + k * dx, by - k * 1.26f, k * 0.36f, k * 1.26f, STONEWALL); rect(cx + k * (dx + 0.26f), by - k * 1.26f, k * 0.1f, k * 1.26f, shade(STONEWALL))
                    roof(cx + k * (dx + 0.18f), by - k * 1.7f, k * 0.5f, k * 0.46f, ROOFS[1])
                    window(cx + k * (dx + 0.11f), by - k * 0.98f, k * 0.13f, k * 0.18f, lit)
                }
                rect(cx - k * 0.32f, by - k * 0.9f, k * 0.64f, k * 0.9f, STONEWALL)
                dot(cx, by - k * 0.46f, k * 0.21f, DOOR); rect(cx - k * 0.21f, by - k * 0.46f, k * 0.42f, k * 0.46f, DOOR)
                for (i in -1..1) line(cx + i * k * 0.11f, by - k * 0.62f, cx + i * k * 0.11f, by, k * 0.02f, STONE)
            }
            Look.FOUNTAIN -> {
                plaza(cx, by - k * 0.22f, k * 1.7f, k * 1.0f, site.seed)
                oval(cx - k * 0.56f, by - k * 0.64f, k * 1.12f, k * 0.64f, STONE); oval(cx - k * 0.56f, by - k * 0.58f, k * 1.12f, k * 0.6f, shade(STONE, 0.12f))
                oval(cx - k * 0.45f, by - k * 0.58f, k * 0.9f, k * 0.46f, WATER)
                rect(cx - k * 0.05f, by - k * 0.98f, k * 0.1f, k * 0.62f, STONE); oval(cx - k * 0.2f, by - k * 1.04f, k * 0.4f, k * 0.14f, STONE)
            }
            Look.WELL -> {
                plaza(cx, by - k * 0.12f, k * 0.95f, k * 0.56f, site.seed)
                line(cx - k * 0.3f, by - k * 0.2f, cx - k * 0.3f, by - k * 0.86f, k * 0.06f, WOOD); line(cx + k * 0.3f, by - k * 0.2f, cx + k * 0.3f, by - k * 0.86f, k * 0.06f, WOOD)
                oval(cx - k * 0.34f, by - k * 0.46f, k * 0.68f, k * 0.4f, STONE); oval(cx - k * 0.25f, by - k * 0.42f, k * 0.5f, k * 0.26f, shade(WATER, 0.3f))
                roof(cx, by - k * 1.12f, k * 0.9f, k * 0.3f, roof)
            }
            Look.STALLS -> {
                plaza(cx, by - k * 0.18f, k * 1.55f, k * 0.9f, site.seed)
                listOf(-0.9f, -0.14f, 0.5f).forEachIndexed { i, dx ->
                    val x = cx + k * dx; val y = by - if (i == 1) k * 0.28f else 0f
                    line(x + k * 0.03f, y - k * 0.75f, x + k * 0.03f, y - k * 0.2f, k * 0.035f, WOOD); line(x + k * 0.57f, y - k * 0.75f, x + k * 0.57f, y - k * 0.2f, k * 0.035f, WOOD)
                    rect(x, y - k * 0.42f, k * 0.6f, k * 0.3f, WOOD)
                    for (g in 0..3) dot(x + k * (0.09f + g * 0.14f), y - k * 0.45f, k * 0.05f, CLOTH[(g + i) % CLOTH.size])
                    for (j in 0 until 4) rect(x - k * 0.04f + j * k * 0.17f, y - k * 0.86f, k * 0.17f, k * 0.2f, if (j % 2 == 0) CLOTH[i % CLOTH.size] else WALL)
                }
            }
            Look.GROVE -> listOf(-0.75f to -0.5f, 0.05f to -0.75f, 0.72f to -0.42f, -0.38f to -0.08f, 0.4f to 0.02f, -0.02f to 0.25f)
                .forEachIndexed { i, (dx, dy) -> tree(cx + k * dx, by + k * dy, k * (0.3f + (i % 3) * 0.04f), land.pines && i % 2 == 0) }
            Look.WATERSIDE -> {
                oval(cx - k * 0.5f, by - k * 0.82f, k * 2.2f, k * 1.1f, WATER)
                oval(cx - k * 0.1f, by - k * 0.62f, k * 1.4f, k * 0.5f, lerp(WATER, WATER_LIGHT, 0.35f))
                for (i in 0..4) line(cx - k * (0.62f - i * 0.07f), by - k * 0.1f, cx - k * (0.66f - i * 0.07f), by - k * (0.5f + (i % 2) * 0.12f), k * 0.03f, land.leaf)   // reeds
                rect(cx - k * 0.3f, by - k * 0.3f, k * 0.95f, k * 0.13f, WOOD)                                // the jetty
                for (i in 0..2) line(cx - k * 0.25f + i * k * 0.4f, by - k * 0.3f, cx - k * 0.25f + i * k * 0.4f, by - k * 0.04f, k * 0.04f, DOOR)
                oval(cx + k * 0.75f, by - k * 0.5f, k * 0.5f, k * 0.18f, WOOD)                                // a boat
            }
            Look.GARDEN -> {
                round(cx - k * 0.95f, by - k * 0.8f, k * 1.9f, k * 0.9f, k * 0.2f, shade(land.leaf, 0.1f))
                round(cx - k * 0.82f, by - k * 0.7f, k * 1.64f, k * 0.7f, k * 0.14f, EARTH)
                for (row in 0..2) for (col in 0..7) dot(cx - k * 0.7f + col * k * 0.2f, by - k * (0.58f - row * 0.2f), k * 0.055f, if (land.flowers) CLOTH[(row + col) % CLOTH.size] else land.leafLight)
                tree(cx + k * 1.12f, by - k * 0.1f, k * 0.3f)
            }
            Look.LOT -> {
                oval(cx - k * 0.62f, by - k * 0.52f, k * 1.24f, k * 0.62f, EARTH)
                for (i in 0..4) line(cx - k * 0.6f + i * k * 0.3f, by - k * 0.06f, cx - k * 0.6f + i * k * 0.3f, by - k * 0.3f, k * 0.04f, WOOD)   // a fence in front
                line(cx - k * 0.6f, by - k * 0.2f, cx + k * 0.6f, by - k * 0.2f, k * 0.035f, WOOD)
                for (i in 0..2) line(cx - k * 0.2f, by - k * (0.34f + i * 0.06f), cx + k * 0.42f, by - k * (0.38f + i * 0.06f), k * 0.05f, THATCH)   // planks, ready
                line(cx - k * 0.42f, by - k * 0.3f, cx - k * 0.42f, by - k * 0.82f, k * 0.04f, WOOD); rect(cx - k * 0.6f, by - k * 0.96f, k * 0.36f, k * 0.24f, WALL)   // the sign
            }
            Look.BATH -> {
                house(cx - k * 0.55f, by - k * 0.42f, k * 0.72f, k * 0.74f, roof, STONEWALL, lit, chimney = false)
                round(cx - k * 0.75f, by - k * 0.6f, k * 1.6f, k * 0.7f, k * 0.22f, STONE)
                round(cx - k * 0.64f, by - k * 0.52f, k * 1.38f, k * 0.52f, k * 0.18f, lerp(WATER, WATER_LIGHT, 0.4f))
            }
            Look.STAGE -> {
                shadow(cx, by, k * 0.9f)
                rect(cx - k * 0.75f, by - k * 1.05f, k * 1.5f, k * 0.8f, Color(0xFF3B2F3A))                   // the back cloth
                rect(cx - k * 0.85f, by - k * 0.3f, k * 1.7f, k * 0.3f, WOODWALL); rect(cx - k * 0.85f, by - k * 0.3f, k * 1.7f, k * 0.06f, shade(WOODWALL, 0.25f))
                rect(cx - k * 0.85f, by - k * 1.15f, k * 0.26f, k * 0.86f, CLOTH[0]); rect(cx + k * 0.59f, by - k * 1.15f, k * 0.26f, k * 0.86f, CLOTH[0])
                rect(cx - k * 0.85f, by - k * 1.22f, k * 1.7f, k * 0.14f, shade(CLOTH[0], 0.2f))
                for (i in 0..5) dot(cx - k * 0.62f + i * k * 0.25f, by - k * 1.06f, k * 0.04f, GLOW)
            }
            Look.DOME -> {
                shadow(cx, by, k * 0.5f)
                rect(cx - k * 0.4f, by - k * 0.8f, k * 0.8f, k * 0.8f, STONEWALL); rect(cx + k * 0.24f, by - k * 0.8f, k * 0.16f, k * 0.8f, shade(STONEWALL))
                d.drawArc(c(Color(0xFF8FA3AD)), 180f, 180f, true, Offset(cx - k * 0.46f, by - k * 1.26f), Size(k * 0.92f, k * 0.92f))
                line(cx + k * 0.05f, by - k * 1.2f, cx + k * 0.05f, by - k * 0.82f, k * 0.07f, FRAME)       // the slit
                line(cx + k * 0.05f, by - k * 1.1f, cx + k * 0.42f, by - k * 1.42f, k * 0.06f, Color(0xFFC9A44C))   // the telescope
                window(cx - k * 0.27f, by - k * 0.6f, k * 0.14f, k * 0.18f, lit); door(cx - k * 0.02f, by - k * 0.34f, k * 0.2f, k * 0.34f)
            }
            Look.LOOKOUT -> {
                shadow(cx, by, k * 0.5f)
                line(cx - k * 0.36f, by, cx - k * 0.22f, by - k * 1.3f, k * 0.06f, WOOD); line(cx + k * 0.36f, by, cx + k * 0.22f, by - k * 1.3f, k * 0.06f, WOOD)
                line(cx - k * 0.33f, by - k * 0.3f, cx + k * 0.27f, by - k * 0.85f, k * 0.035f, WOOD); line(cx + k * 0.33f, by - k * 0.3f, cx - k * 0.27f, by - k * 0.85f, k * 0.035f, WOOD)
                rect(cx - k * 0.42f, by - k * 1.38f, k * 0.84f, k * 0.1f, WOODWALL)
                rect(cx - k * 0.38f, by - k * 1.62f, k * 0.76f, k * 0.24f, shade(WOODWALL, 0.15f)); window(cx - k * 0.08f, by - k * 1.58f, k * 0.16f, k * 0.14f, lit)
                roof(cx, by - k * 1.98f, k * 1.0f, k * 0.38f, roof)
            }
            Look.TENTS -> {
                shadow(cx, by, k * 1.0f)
                listOf(-0.55f to 0.95f, 0.5f to 0.8f).forEachIndexed { i, (dx, sz) ->
                    val x = cx + k * dx; val h = k * 0.9f * sz; val w = k * 0.6f * sz
                    poly(CLOTH[(i * 2 + 2) % CLOTH.size], x - w, by, x, by - h, x + w, by)
                    poly(shade(CLOTH[(i * 2 + 2) % CLOTH.size]), x, by - h, x + w, by, x, by)
                    poly(FRAME, x - w * 0.22f, by, x, by - h * 0.5f, x + w * 0.22f, by)
                }
                line(cx - k * 0.12f, by + k * 0.06f, cx + k * 0.1f, by - k * 0.02f, k * 0.06f, WOOD); line(cx + k * 0.12f, by + k * 0.06f, cx - k * 0.1f, by - k * 0.02f, k * 0.06f, WOOD)
            }
            Look.RUINS -> {
                shadow(cx, by, k * 0.9f)
                poly(STONE, cx - k * 0.85f, by, cx - k * 0.85f, by - k * 0.9f, cx - k * 0.6f, by - k * 0.7f, cx - k * 0.45f, by - k * 0.95f, cx - k * 0.3f, by - k * 0.4f, cx - k * 0.3f, by)
                poly(shade(STONE, 0.12f), cx, by, cx, by - k * 0.5f, cx + k * 0.3f, by - k * 0.72f, cx + k * 0.5f, by - k * 0.3f, cx + k * 0.82f, by - k * 0.45f, cx + k * 0.82f, by)
                window(cx - k * 0.72f, by - k * 0.56f, k * 0.14f, k * 0.18f, false)
                for (i in 0..5) dot(cx - k * 0.5f + i * k * 0.22f, by + k * (0.04f + (i % 2) * 0.05f), k * 0.06f, shade(STONE, 0.2f))
            }
            Look.CRATER -> {
                oval(cx - k * 0.95f, by - k * 0.62f, k * 1.9f, k * 0.8f, shade(EARTH, 0.4f))
                oval(cx - k * 0.7f, by - k * 0.5f, k * 1.4f, k * 0.52f, Color(0xFF4E7A45))
                for (i in 0..3) poly(shade(STONE, 0.3f), cx - k * (0.9f - i * 0.55f), by + k * 0.1f, cx - k * (0.8f - i * 0.55f), by - k * 0.25f, cx - k * (0.68f - i * 0.55f), by + k * 0.1f)
            }
            Look.BUNKER -> {
                shadow(cx, by, k * 0.9f)
                poly(CONCRETE, cx - k * 0.85f, by, cx - k * 0.65f, by - k * 0.6f, cx + k * 0.65f, by - k * 0.6f, cx + k * 0.85f, by)
                poly(shade(CONCRETE), cx + k * 0.4f, by - k * 0.6f, cx + k * 0.65f, by - k * 0.6f, cx + k * 0.85f, by, cx + k * 0.55f, by)
                rect(cx - k * 0.16f, by - k * 0.42f, k * 0.32f, k * 0.42f, FRAME); dot(cx + k * 0.07f, by - k * 0.2f, k * 0.035f, GLOW)
                rect(cx - k * 0.5f, by - k * 0.82f, k * 0.1f, k * 0.24f, shade(CONCRETE, 0.3f))
            }
        }
        // Lantern light around anything with windows once it gets dark.
        if (t > 0.15f && lit && site.look !in setOf(Look.GROVE, Look.WATERSIDE, Look.GARDEN, Look.LOT, Look.RUINS, Look.CRATER)) {
            val o = Offset(cx, by - k * 0.4f)
            d.drawCircle(Brush.radialGradient(listOf(GLOW.copy(alpha = 0.26f * t), Color.Transparent), o, k * 1.6f), k * 1.6f, o)
        }
    }

    /** Where the smoke leaves a model, in house sizes from its foot; null where there is no chimney. */
    private fun chimney(look: Look): Offset? = when (look) {
        Look.COTTAGE -> Offset(0.257f, -0.9f)
        Look.STONE -> Offset(0.243f, -1.08f)
        Look.MANOR -> Offset(0.198f, -1.2f)
        Look.SHOP -> Offset(0.284f, -0.95f)
        Look.INN -> Offset(0.392f, -1.15f)
        Look.BARN -> Offset(0.351f, -1.0f)
        else -> null
    }

    private fun puffs(x: Float, y: Float, k: Float, clock: Float, seed: Int, color: Color, rise: Float = 1f) {
        for (i in 0..2) {
            val p = (clock * 0.22f + i / 3f + Math.floorMod(seed, 97) / 97f) % 1f
            d.drawCircle(color.copy(alpha = (1f - p) * 0.42f * (1f - t * 0.4f)), k * (0.07f + p * 0.13f), Offset(x + k * (p * 0.3f + sin(p * 5f + i) * 0.05f), y - k * p * 0.95f * rise))
        }
    }

    /** What moves on a model: smoke, glitter, a flag, a fire. */
    fun life(site: Site, cx: Float, by: Float, clock: Float) {
        val k = s * site.scale
        if (site.lit) chimney(site.look)?.let { puffs(cx + k * it.x, by + k * it.y, k, clock, site.seed, Color.White) }
        when (site.look) {
            Look.FOUNTAIN -> for (i in 0..3) {
                val a = clock * 1.4f + i * 1.57f
                d.drawCircle(Color.White.copy(alpha = 0.6f * (1f - t * 0.5f)), k * 0.03f, Offset(cx + cos(a) * k * 0.26f, by - k * 0.36f + sin(a) * k * 0.1f))
            }
            Look.MANOR -> {   // your flag in the wind
                val x = cx + k * 0.66f; val y = by - k * 2.26f; val wave = sin(clock * 3f) * k * 0.05f
                d.drawPath(Path().apply { moveTo(x, y); lineTo(x + k * 0.36f, y + k * 0.08f + wave); lineTo(x, y + k * 0.2f); close() }, c(CLOTH[0]))
            }
            Look.BATH -> puffs(cx + k * 0.1f, by - k * 0.4f, k * 1.3f, clock, site.seed, Color.White, 0.8f)
            Look.TENTS -> {   // the camp fire
                val f = 0.8f + sin(clock * 9f) * 0.2f
                d.drawCircle(GLOW.copy(alpha = 0.3f), k * 0.3f * f, Offset(cx, by - k * 0.05f))
                d.drawPath(Path().apply { moveTo(cx - k * 0.09f, by); lineTo(cx, by - k * 0.3f * f); lineTo(cx + k * 0.09f, by); close() }, Color(0xFFF08A2E))
            }
            Look.CRATER -> { val o = Offset(cx, by - k * 0.24f); val r = k * (1.0f + sin(clock * 1.2f) * 0.12f); d.drawCircle(Brush.radialGradient(listOf(Color(0xFF8CF06A).copy(alpha = 0.3f), Color.Transparent), o, r), r, o) }
            Look.WATERSIDE -> for (i in 0..2) {
                val p = (clock * 0.12f + i / 3f) % 1f
                d.drawLine(Color.White.copy(alpha = 0.35f * sin(p * 3.14f) * (1f - t * 0.6f)), Offset(cx + k * (0.1f + i * 0.35f) + p * k * 0.3f, by - k * (0.42f + i * 0.08f)), Offset(cx + k * (0.32f + i * 0.35f) + p * k * 0.3f, by - k * (0.42f + i * 0.08f)), k * 0.03f, StrokeCap.Round)
            }
            else -> {}
        }
    }
}

private class Slot(val f: Figure, val x: Dp, val y: Dp, val below: Boolean)   // below: there is room for the speech bubble under the feet

/** Distance from a point to the line between two others, and the nearest point on it. */
private fun toSegment(p: Offset, a: Offset, b: Offset): Pair<Float, Offset> {
    val v = b - a
    val k = (((p.x - a.x) * v.x + (p.y - a.y) * v.y) / (v.x * v.x + v.y * v.y).coerceAtLeast(1e-3f)).coerceIn(0f, 1f)
    val q = Offset(a.x + k * v.x, a.y + k * v.y)
    return hypot(p.x - q.x, p.y - q.y) to q
}

/** Screenshot tests set the light by hand (0 day … 1 night); null follows the real clock. */
internal var forcedNight: Float? = null

/** How dark it is right now, 0 day … 1 night, by the real clock; follows it while the screen is open. */
@Composable
internal fun rememberNight(): Float {
    forcedNight?.let { return it }
    val now = rememberNow()
    return remember(now) { java.util.Calendar.getInstance().let { Town.night(it.get(java.util.Calendar.HOUR_OF_DAY) + it.get(java.util.Calendar.MINUTE) / 60f) } }
}

/**
 * A town from above. [figures] stand in rows in front of the site they're at and walk when it changes.
 * [onSite] makes buildings tappable. With [framed] off the town fills its box edge to edge (the home screen);
 * [scale] makes models and people larger on a town that is larger than the screen.
 */
@Composable
fun TownScene(
    sites: List<Site>, roads: List<Pair<Offset, Offset>>, figures: List<Figure>, modifier: Modifier = Modifier, world: String = "velthar",
    picked: String? = null, compact: Boolean = false, framed: Boolean = true, scale: Float = 1f, onSite: ((Site) -> Unit)? = null, onFigure: (Figure) -> Unit = {},
    walls: Rect? = null,   // Velthar: its walls as parts of the map; inside them paving, and room for a crowd in front of every place
) {
    val city = walls != null
    val cs = MaterialTheme.colorScheme
    val t = rememberNight()
    val head = (if (compact) 20.dp else 26.dp) * scale
    val lot = (if (compact) 24.dp else 34.dp) * scale
    val land = remember(world) { landOf(world) }
    val houses = remember { setOf(Look.COTTAGE, Look.STONE, Look.HUT, Look.LOT) }
    // The town breathes: smoke, water, fireflies. Twenty pictures a second are plenty and easy on the battery.
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { while (true) { delay(50); clock.floatValue += 0.05f } }
    val shape = MaterialTheme.shapes.large
    BoxWithConstraints(if (framed) modifier.clip(shape).border(1.dp, cs.outlineVariant, shape) else modifier) {
        val w = maxWidth; val h = maxHeight
        // What stands still is painted once and kept (its own layer); only what moves is painted again.
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val s = lot.toPx()
            val pen = Pen(this, s, t, land)
            val px = { o: Offset -> Offset(o.x * size.width, o.y * size.height) }
            // Without a frame the land runs on past the edge, so the camera may look a little beyond the town.
            val past = if (framed) 0f else 420.dp.toPx()
            drawRect(Brush.verticalGradient(listOf(dusk(land.far, t), dusk(land.near, t)), 0f, size.height), Offset(-past, -past), Size(size.width + past * 2, size.height + past * 2))
            val rnd = kotlin.random.Random(world.hashCode())
            val room = size.width * size.height / (s * s)                                   // how many houses would fit
            repeat((room / 9f).toInt().coerceAtMost(90)) { i ->                              // the ground is not one colour: lighter and darker patches
                val x = rnd.nextFloat() * size.width; val y = rnd.nextFloat() * size.height; val r = s * (0.8f + rnd.nextFloat() * 1.4f)
                drawOval((if (i % 2 == 0) Color.White else Color.Black).copy(alpha = 0.04f), Offset(x - r, y - r * 0.5f), Size(r * 2, r))
            }
            // The city: paved inside its walls, the gate in the south wall.
            val inner = walls?.let { Rect(size.width * it.left, size.height * it.top, size.width * it.right, size.height * it.bottom) } ?: Rect.Zero
            if (city) {
                drawRect(pen.c(PAVE), inner.topLeft, inner.size)
                repeat((room * 1.2f).toInt().coerceAtMost(2600)) {
                    val x = inner.left + rnd.nextFloat() * inner.width; val y = inner.top + rnd.nextFloat() * inner.height
                    pen.oval(x, y, s * 0.16f, s * 0.08f, shade(PAVE, if (it % 3 == 0) 0.12f else 0.06f))
                }
                // Every district has a square in front of it, where its crowd stands.
                sites.filter { it.name.isNotBlank() }.forEach { pen.plaza(it.x * size.width, it.y * size.height + s * 1.3f, s * (if (it.look.wide) 3.3f else 2.6f), s * 1.6f, it.seed) }
            }
            repeat((room / 2.5f).toInt().coerceAtMost(420)) {                                // tufts of grass
                val x = rnd.nextFloat() * size.width; val y = rnd.nextFloat() * size.height
                if (city && inner.contains(Offset(x, y))) return@repeat
                pen.line(x, y, x + s * 0.05f, y - s * 0.11f, s * 0.03f, land.tuft); pen.line(x + s * 0.09f, y, x + s * 0.07f, y - s * 0.13f, s * 0.03f, land.tuft)
            }
            // The river runs past the riverbank and out of the picture.
            sites.firstOrNull { it.id == "river" }?.let { r ->
                val x = r.x * size.width + s * 2.4f
                val p = Path().apply {
                    moveTo(x + s * 0.8f, -s); cubicTo(x - s * 1.4f, size.height * 0.25f, x + s * 1.6f, size.height * 0.45f, x, size.height * 0.66f)
                    cubicTo(x - s * 1.2f, size.height * 0.82f, x + s * 0.6f, size.height * 0.94f, x + s * 0.3f, size.height + s)
                }
                drawPath(p, pen.c(land.edge), style = Stroke(s * 2.5f)); drawPath(p, pen.c(WATER), style = Stroke(s * 2.1f)); drawPath(p, pen.c(WATER_LIGHT).copy(alpha = 0.4f), style = Stroke(s * 0.7f))
            }
            // Paths: a darker edge under a lighter middle; a footpath from every house to the nearest one.
            val lines = roads.map { (a, b) -> px(a) to px(b) }
            val doors = sites.filter { it.look in houses }.mapNotNull { site ->
                val from = Offset(site.x * size.width, site.y * size.height)
                lines.map { (a, b) -> toSegment(from, a, b) }.minByOrNull { it.first }?.let { from to it.second }
            }
            for ((wide, narrow, color) in listOf(Triple(s * 0.5f, s * 0.26f, land.edge), Triple(s * 0.36f, s * 0.16f, land.path))) {
                lines.forEach { (a, b) -> drawLine(pen.c(color), a, b, wide, StrokeCap.Round) }
                doors.forEach { (a, b) -> drawLine(pen.c(color), a, b, narrow, StrokeCap.Round) }
            }
            // Trees, bushes and flowers where nothing else is; everything from back to front so nearer things cover farther ones.
            val things = mutableListOf<Pair<Float, () -> Unit>>()
            val river = sites.firstOrNull { it.id == "river" }?.let { it.x * size.width + s * 2.4f }
            // Nothing grows on a building, on a path, in the river – or where people stand in front of a door.
            val clear = { o: Offset ->
                sites.none { val r = s * it.scale * (if (it.look.wide) 2.3f else 1.5f); val dy = o.y - it.y * size.height; abs(o.x - it.x * size.width) < r && dy > -r && dy < r + s * 1.7f } &&
                    lines.none { (a, b) -> toSegment(o, a, b).first < s * 0.75f } && (river == null || o.x < river - s * 2.7f)
            }
            repeat((room / 2.6f).toInt().coerceAtMost(300)) { i ->
                val o = Offset(rnd.nextFloat() * size.width, s + rnd.nextFloat() * (size.height - s)); val kind = rnd.nextInt(10); val r = s * (0.2f + rnd.nextFloat() * 0.12f)
                if (clear(o)) things += o.y to {
                    when {
                        kind < 6 -> pen.tree(o.x, o.y, r, land.pines && i % 3 == 0)
                        kind < 8 -> pen.bush(o.x, o.y, r * 0.6f)
                        land.flowers -> for (f in 0..3) pen.dot(o.x + (f - 1.5f) * s * 0.12f, o.y - (f % 2) * s * 0.08f, s * 0.04f, CLOTH[(i + f) % CLOTH.size])
                        else -> pen.oval(o.x - r * 0.6f, o.y - r * 0.5f, r * 1.2f, r * 0.7f, shade(STONE, 0.2f))
                    }
                }
            }
            sites.forEach { site -> things += site.y * size.height to { pen.model(site, site.x * size.width, site.y * size.height) } }
            if (city) {
                pen.sideWall(inner.left, inner.top, inner.bottom); pen.sideWall(inner.right, inner.top, inner.bottom)
                things += inner.top to { pen.wall(inner.left, inner.right, inner.top) }
                val gate = sites.firstOrNull { it.look == Look.GATE }?.let { it.x * size.width }
                val gap = s * 1.7f
                things += inner.bottom to {
                    if (gate == null) pen.wall(inner.left, inner.right, inner.bottom)
                    else { pen.wall(inner.left, gate - gap, inner.bottom); pen.wall(gate + gap, inner.right, inner.bottom) }
                }
                val towers = ((inner.width / (s * 4.5f)).toInt()).coerceAtLeast(2)
                for (i in 0..towers) {
                    val x = inner.left + inner.width * i / towers
                    things += inner.top + 1f to { pen.keep(x, inner.top) }
                    if (gate == null || abs(x - gate) > gap + s * 0.5f) things += inner.bottom + 1f to { pen.keep(x, inner.bottom) }
                }
            }
            things.sortedBy { it.first }.forEach { it.second() }
        }
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val s = lot.toPx(); val c = clock.floatValue
            val pen = Pen(this, s, t, land)
            sites.forEach { pen.life(it, it.x * size.width, it.y * size.height, c) }
            if (t < 0.5f) for (i in 0..1) {   // two birds cross the town by day
                val x = ((c * 0.018f + i * 0.47f) % 1.2f - 0.1f) * size.width; val y = size.height * (0.16f + i * 0.33f) + sin(c * 0.8f + i) * s * 0.3f
                val flap = sin(c * 7f + i) * s * 0.07f
                drawLine(Color(0xFF3A3A3A).copy(alpha = 0.6f), Offset(x - s * 0.14f, y - flap), Offset(x, y), s * 0.035f, StrokeCap.Round); drawLine(Color(0xFF3A3A3A).copy(alpha = 0.6f), Offset(x, y), Offset(x + s * 0.14f, y - flap), s * 0.035f, StrokeCap.Round)
            } else for (i in 0 until 14) {    // fireflies at night
                val bx = (Math.floorMod(i * 7919 + world.hashCode(), 1000) / 1000f) * size.width; val by = (Math.floorMod(i * 104729 + 13, 1000) / 1000f) * size.height
                drawCircle(GLOW.copy(alpha = t * (0.25f + 0.55f * abs(sin(c * 1.7f + i)))), s * 0.045f, Offset(bx + sin(c * 0.6f + i) * s * 0.5f, by + cos(c * 0.8f + i * 2f) * s * 0.35f))
            }
        }
        // Buildings: a name under each, a tap target over it.
        sites.forEach { site ->
            if (site.name.isBlank()) return@forEach   // the city's houses are scenery
            val bw = (if (site.look.wide) 124.dp else 74.dp) * scale
            val here = figures.count { it.place == site.id }
            Box(Modifier.offset(w * site.x - bw / 2, h * site.y - lot * 1.5f).size(bw, lot * 1.5f + 15.dp)
                .then(if (onSite != null) Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = site.name) { onSite(site) } else Modifier)) {
                if (site.name.isNotBlank() && (!compact || here > 0)) Text(site.name, Modifier.align(Alignment.BottomCenter).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.42f)).padding(horizontal = 5.dp),
                    style = MaterialTheme.typography.labelSmall, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis)
                site.badge?.let { b ->
                    Text(b, Modifier.align(Alignment.TopEnd).clip(CircleShape).background(cs.primary).padding(horizontal = 6.dp), style = MaterialTheme.typography.labelSmall, color = cs.onPrimary)
                }
            }
        }
        // People stand in rows in front of their building: you first, then friends, so they are never the ones left out.
        val slots = remember(sites, figures, w, h, compact) {
            buildList {
                sites.forEach { site ->
                    val perRow = crowdRow(site, city)
                    val here = figures.filter { it.place == site.id }.sortedBy { it.kind.ordinal }.take(perRow * crowdRows(city))
                    here.forEachIndexed { i, f ->
                        val row = i / perRow
                        val inRow = min(perRow, here.size - row * perRow)
                        val y = h * site.y + (if (compact) 4.dp else 16.dp * scale) + head * 0.7f * row
                        add(Slot(f, w * site.x + head * 0.98f * (i % perRow - (inRow - 1) / 2f), y, below = row == (here.size - 1) / perRow && y + head * 1.62f + 60.dp < h))
                    }
                }
            }
        }
        slots.forEach { s -> key(s.f.id) {   // the walk follows the person, not the slot
            val x = animateDpAsState(s.x, spring(stiffness = 30f), label = "x")
            val y = animateDpAsState(s.y, spring(stiffness = 30f), label = "y")
            val seed = remember { Math.floorMod(s.f.id.hashCode(), 628) / 100f }
            Figurine(s.f, head, Modifier.offset { IntOffset((x.value - head * 0.6f).roundToPx(), y.value.roundToPx()) }
                .zIndex(if (s.f.kind == Figure.Kind.ME) 2f else if (s.f.buddy != null) 1f else 0f)
                .graphicsLayer {
                    // Walking bobs, standing breathes: read here so only this little layer moves, nothing is laid out again.
                    val walking = abs((x.value - s.x).value) > 1.5f || abs((y.value - s.y).value) > 1.5f
                    val c = clock.floatValue
                    translationY = if (walking) -abs(sin(c * 9f + seed)) * 3.dp.toPx() else sin(c * 1.4f + seed) * 0.6.dp.toPx()
                    rotationZ = if (walking) sin(c * 9f + seed) * 5f else 0f
                }, picked == s.f.id) { onFigure(s.f) }
        } }
        sites.forEach { site ->
            val more = figures.count { it.place == site.id } - crowdRow(site, city) * crowdRows(city)
            if (more > 0) Text("+$more", Modifier.offset(w * site.x + head * 2.2f, h * site.y + head).clip(CircleShape).background(cs.surface).padding(horizontal = 6.dp), style = MaterialTheme.typography.labelSmall)
        }
        // What someone says hangs under their feet, where it hides no building; over their head only where there is no room below.
        // Either way it grows from a box without height.
        slots.filter { !it.f.says.isNullOrBlank() }.forEach { s -> key("says" + s.f.id) {
            Box(Modifier.offset((s.x - 78.dp).coerceIn(4.dp, (w - 160.dp).coerceAtLeast(4.dp)), if (s.below) s.y + head * 1.62f + 2.dp else s.y - 3.dp).width(156.dp).height(0.dp).zIndex(3f),
                contentAlignment = if (s.below) Alignment.TopCenter else Alignment.BottomCenter) {
                Surface(Modifier.wrapContentHeight(if (s.below) Alignment.Top else Alignment.Bottom, unbounded = true), shape = RoundedCornerShape(12.dp), color = cs.surface, shadowElevation = 3.dp) {
                    Text(s.f.says.orEmpty(), Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
        } }
    }
}

/**
 * A little figure: a cloak in the person's own colour, the portrait (or emoji, or first letter) as the head.
 * Animals lie low. The companion walking with a player is a smaller face at their side.
 */
@Composable
fun Figurine(f: Figure, head: Dp, modifier: Modifier = Modifier, picked: Boolean = false, onClick: (() -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    val me = f.kind == Figure.Kind.ME
    val ring = when { picked || me -> cs.primary; f.kind == Figure.Kind.FRIEND -> cs.tertiary; f.kind == Figure.Kind.FOLK -> cs.outline; else -> cs.surface }
    val fill = when (f.kind) {
        Figure.Kind.ME -> cs.primaryContainer
        Figure.Kind.FOLK -> cs.surfaceContainerHighest
        Figure.Kind.COMPANION -> cs.secondaryContainer
        else -> cs.tertiaryContainer
    }
    val own = remember(f.id) { Color.hsv(Math.floorMod(f.id.hashCode(), 360).toFloat(), 0.42f, 0.74f) }
    val cloak = when (f.kind) { Figure.Kind.ME -> cs.primary; Figure.Kind.FOLK -> Color(0xFF8C8172); else -> own }
    Box(modifier.size(head * 1.2f, head * 1.62f).semantics(mergeDescendants = true) { contentDescription = f.name + if (f.about.isNotBlank()) " · " + f.about else "" }.drawBehind {
        val hd = head.toPx(); val cx = size.width / 2; val foot = size.height
        drawOval(Color.Black.copy(alpha = 0.2f), Offset(cx - hd * 0.42f, foot - hd * 0.16f), Size(hd * 0.84f, hd * 0.18f))
        if (f.pet) {
            drawOval(cloak, Offset(cx - hd * 0.46f, hd * 0.84f), Size(hd * 0.92f, hd * 0.66f))
            drawCircle(cloak, hd * 0.12f, Offset(cx + hd * 0.5f, hd * 1.0f))   // a tail
        } else {
            val hem = foot - hd * 0.1f
            drawPath(Path().apply { moveTo(cx - hd * 0.24f, hd * 0.8f); lineTo(cx + hd * 0.24f, hd * 0.8f); lineTo(cx + hd * 0.42f, hem); lineTo(cx - hd * 0.42f, hem); close() }, cloak)
            drawPath(Path().apply { moveTo(cx + hd * 0.06f, hd * 0.8f); lineTo(cx + hd * 0.24f, hd * 0.8f); lineTo(cx + hd * 0.42f, hem); lineTo(cx + hd * 0.12f, hem); close() }, Color.Black.copy(alpha = 0.16f))
            drawOval(Color(0xFF3A2E26), Offset(cx - hd * 0.3f, hem - hd * 0.04f), Size(hd * 0.24f, hd * 0.1f)); drawOval(Color(0xFF3A2E26), Offset(cx + hd * 0.06f, hem - hd * 0.04f), Size(hd * 0.24f, hd * 0.1f))
        }
    }) {
        Box(Modifier.align(Alignment.TopCenter).size(head).clip(CircleShape).background(fill).border(if (me || picked) 2.5.dp else 1.5.dp, ring, CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier), contentAlignment = Alignment.Center) {
            if (f.character != null) CharacterAvatar(f.character, head) else Text(f.face.ifBlank { f.name.take(1).uppercase() }, fontSize = (head.value * 0.5f).sp)
        }
        if (!f.buddy.isNullOrBlank()) Box(Modifier.align(Alignment.BottomEnd).offset(head * 0.2f, 0.dp).size(head * 0.62f).clip(CircleShape)
            .background(cs.secondaryContainer).border(1.dp, cs.surface, CircleShape), contentAlignment = Alignment.Center) { Text(f.buddy, fontSize = (head.value * 0.3f).sp) }
        if (!f.badge.isNullOrBlank()) Text(f.badge, Modifier.align(Alignment.TopEnd).offset(head * 0.18f, -head * 0.2f), fontSize = (head.value * 0.42f).sp)
    }
}

/** One model on its own: a building as a small picture, for lists and headers. */
@Composable
fun Model(look: Look, modifier: Modifier = Modifier, seed: Int = 0, world: String = "velthar") {
    val t = rememberNight()
    val land = remember(world) { landOf(world) }
    Canvas(modifier) {   // not clipped: the lantern light at night fades out past the edge instead of ending in a square
        val s = size.minDimension / look.span
        Pen(this, s, t, land).model(Site("", 0.5f, 0.5f, look, "", seed), size.width / 2, size.height * (if (look in setOf(Look.GROVE, Look.WATERSIDE, Look.GARDEN)) 0.7f else 0.9f))
    }
}

/**
 * A window onto something larger than the screen: drag to move, pinch to zoom. [cam] holds x, y and zoom
 * so the picture is where you left it when you come back; [focus] (0..1) is what a first look centres on,
 * and a change of [jump] moves the view there.
 */
@Composable
fun PanZoom(content: DpSize, cam: FloatArray, focus: Offset, modifier: Modifier = Modifier, jump: Offset? = null, top: Dp = 0.dp, bottom: Dp = 0.dp, body: @Composable () -> Unit) {
    BoxWithConstraints(modifier.clipToBounds()) {
        val density = LocalDensity.current
        val vw = constraints.maxWidth.toFloat(); val vh = constraints.maxHeight.toFloat()
        val cw = with(density) { content.width.toPx() }; val ch = with(density) { content.height.toPx() }
        // [top] and [bottom] are covered by something else: the content may be pulled out from under them, and "centre" means the middle of what is left.
        val over = with(density) { top.toPx() }; val under = with(density) { bottom.toPx() }
        val least = maxOf(vw / cw, vh / ch)
        val most = maxOf(least, 2.2f)
        fun clamp(o: Offset, z: Float) = Offset(o.x.coerceIn(minOf(vw - cw * z, 0f), 0f), o.y.coerceIn(minOf(vh - ch * z, 0f) - under, over))
        fun centred(on: Offset, z: Float) = clamp(Offset(vw / 2 - on.x * cw * z, over + (vh - over - under) / 2 - on.y * ch * z), z)
        var zoom by remember { mutableFloatStateOf(if (cam[0].isNaN()) maxOf(1f, least) else cam[2].coerceIn(least, most)) }
        var off by remember(vw, vh) { mutableStateOf(if (cam[0].isNaN()) centred(focus, zoom) else clamp(Offset(cam[0], cam[1]), zoom)) }
        LaunchedEffect(jump) { if (jump != null) { off = centred(jump, zoom); cam[0] = off.x; cam[1] = off.y; cam[2] = zoom } }
        Box(Modifier.fillMaxSize().pointerInput(vw, vh) {
            detectTransformGestures { centroid, pan, pinch, _ ->
                val z = (zoom * pinch).coerceIn(least, most)
                off = clamp(centroid - (centroid - off) * (z / zoom) + pan, z); zoom = z   // what is under the fingers stays under them
                cam[0] = off.x; cam[1] = off.y; cam[2] = z
            }
        }) {
            Box(Modifier.layout { measurable, _ ->
                val p = measurable.measure(Constraints.fixed(cw.toInt(), ch.toInt()))
                layout(vw.toInt(), vh.toInt()) { p.place(0, 0) }
            }.graphicsLayer { transformOrigin = TransformOrigin(0f, 0f); scaleX = zoom; scaleY = zoom; translationX = off.x; translationY = off.y }) { body() }
        }
    }
}

/**
 * A companions' map as a small painted town (the day-plan screen): everyone at the place they are right now,
 * walking when they move. Every few seconds another one shows what they're doing.
 */
@Composable
fun TownMap(map: TownPlan, spots: List<Spot>, picked: String?, onPick: (String) -> Unit, modifier: Modifier = Modifier, compact: Boolean = false) {
    var turn by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(4_500); turn++ } }
    val out = spots.filter { it.place != null }
    val figures = out.mapIndexed { i, s ->
        Figure(s.c.id, s.c.name, s.place!!.id, Figure.Kind.COMPANION, character = s.c, about = s.line(), pet = s.c.kindOf == Kind.PET,
            says = if (picked == s.c.id || (picked == null && turn % (out.size + 1) == i)) s.doing else null)
    }
    TownScene(remember(map) { sitesOf(map) }, remember(map) { roadsOf(map) }, figures, modifier, map.id, picked, compact || map.places.size > 10, onFigure = { onPick(it.id) })
}
