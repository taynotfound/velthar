package app.velthar.ui

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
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
import androidx.compose.ui.unit.IntSize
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
    val talks: String? = null,             // what they are saying when a page shows it and no bubble has to
    val does: String? = null,              // what they do meanwhile, in the words of the page; their body and face follow it
    val body: String? = null,              // whose body this is when the id is another here (the same person in the street and in a story)
    val badge: String? = null,             // a small sign over the head (a gift)
    val bleeds: app.velthar.game.Wounds.Wound? = null,  // seen on them in 3D
    val beast: String? = null,             // an animal of a story, in the words of its register
) { enum class Kind { ME, FRIEND, PLAYER, COMPANION, FOLK } }
/** The [Figure.place] of whoever walks beside you instead of standing somewhere. */
const val WITH_ME = "@me"
/** Somebody who came here with you and stands about near you. */
const val NEAR = "@near"

/** What a building looks like from outside. */
enum class Look {
    COTTAGE, STONE, HUT, MANOR, SHOP, BLOCK, INN, TOWER, SPIRE, HALL, THEATRE, BARN, GATE, FOUNTAIN, WELL, STALLS, GROVE, WATERSIDE,
    GARDEN, LOT, BATH, STAGE, DOME, LOOKOUT, TENTS, RUINS, CRATER, BUNKER, TREEHOUSE, TOWNHALL, FIELD, WINDMILL;
    /** Wide things get a wide tap target and room for a longer name. */
    val wide get() = this in setOf(GATE, FOUNTAIN, STALLS, GARDEN, GROVE, WATERSIDE, HALL, THEATRE, INN, MANOR, BATH, STAGE, TOWNHALL)
    /** How many house sizes the model needs to be seen whole. */
    val span get() = when (this) {
        FOUNTAIN, STALLS -> 4.3f; GATE -> 3.8f
        TOWNHALL -> 3.0f
        MANOR, WATERSIDE, CRATER, BATH -> 3.4f
        WELL, GARDEN, TENTS, RUINS, TREEHOUSE -> 3.2f
        INN, GROVE, TOWER, SPIRE, LOOKOUT, STAGE, BUNKER -> 2.8f
        FIELD, WINDMILL -> 3.4f
        else -> 2.3f
    }
}

/** Something that stands in a town: a building, a house, an empty lot. [lit]: someone is in (windows glow, the chimney smokes). */
data class Site(
    val id: String, val x: Float, val y: Float, val look: Look, val name: String, val seed: Int = id.hashCode(),
    val scale: Float = 1f, val badge: String? = null, val lit: Boolean = true,
    /** What the sign under it says, when the whole name is too long for one. */
    val sign: String = name,
    /** Garlands, lanterns and fireworks: something is being celebrated here. */
    val feast: Boolean = false,
) {
    /** Every other house shows its other side, so a street is not one house many times. */
    val flip get() = look in setOf(Look.COTTAGE, Look.STONE, Look.HUT) && Math.floorMod(seed, 2) == 1
}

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
internal data class Land(
    val near: Color, val far: Color, val path: Color, val edge: Color, val leaf: Color, val leafLight: Color, val tuft: Color, val flowers: Boolean, val pines: Boolean,
    val pave: Color = Color(0xFFCFC3A8), val glow: List<Color> = listOf(GLOW),   // what a walled city is paved with, and the colours its windows and lanterns burn in
    val blossom: Color? = null,                                                  // some trees are in bloom
    val airships: Boolean = false,
    val aloft: Boolean = false,                                                  // ships sail through the air here
)

internal fun landOf(world: String) = when (world) {
    "neonia" -> Land(Color(0xFF6F7F86), Color(0xFF5C6B78), Color(0xFF9A9CAB), Color(0xFF6C6E80), Color(0xFF3F6E63), Color(0xFF5C9480), Color(0xFF5F7078), true, false,
        Color(0xFF7D7F92), listOf(Color(0xFFFF5FA8), Color(0xFF4FE3F0), Color(0xFFFFD27A), Color(0xFFB07BFF)))
    "halvern", "wahrstadt" -> Land(Color(0xFF93A383), Color(0xFF82937A), Color(0xFFD3CFC6), Color(0xFFA9A59B), Color(0xFF4D7A52), Color(0xFF6A9862), Color(0xFF7F9072), true, false, Color(0xFFC6C2B8))
    "aschezeit" -> Land(Color(0xFFB89E77), Color(0xFFA58A64), Color(0xFF8F785A), Color(0xFF6F5B44), Color(0xFF77703F), Color(0xFF948B50), Color(0xFF9C8662), false, false)
    "carmesin" -> Land(Color(0xFF87806A), Color(0xFF73665F), Color(0xFFD8B9A6), Color(0xFFA17F74), Color(0xFF6E3B45), Color(0xFF9A5058), Color(0xFF7C7462), true, false,
        Color(0xFFC4A69A), listOf(Color(0xFFFF8A5C), Color(0xFFFFC27A), Color(0xFFFF6B6B)), Color(0xFFD9738A))
    "liedmark" -> Land(Color(0xFF8FB07A), Color(0xFF7AA07E), Color(0xFFE9D9B8), Color(0xFFC0A57C), Color(0xFF4C8560), Color(0xFF74AE74), Color(0xFF7BA468), true, true, Color(0xFFDCCBAA), blossom = Color(0xFFB9A2E0))
    "bruchkante" -> Land(Color(0xFF8FA88C), Color(0xFF7C9698), Color(0xFFD9D2C0), Color(0xFFA39C8E), Color(0xFF3F6F63), Color(0xFF63978A), Color(0xFF7B9A8E), true, true, Color(0xFFC9C3B4), blossom = Color(0xFFBFD9E8), airships = true, aloft = true)
    "schlund" -> Land(Color(0xFF7FAE83), Color(0xFF5F9482), Color(0xFFDCCDA8), Color(0xFFA8926B), Color(0xFF2F6E5A), Color(0xFF58A07E), Color(0xFF66946F), true, true, Color(0xFFCBBB98), blossom = Color(0xFFF0C48A))
    "himmelsgrund" -> Land(Color(0xFF7D97A8), Color(0xFF66829B), Color(0xFFD6CDBB), Color(0xFF9A9186), Color(0xFF35625F), Color(0xFF5B9592), Color(0xFF6E8E95), true, true, Color(0xFFC4BCAE), blossom = Color(0xFFE3C9F2), airships = true, aloft = true)
    "schleife" -> Land(Color(0xFF9DB56A), Color(0xFF8BA662), Color(0xFFF0DDAE), Color(0xFFC8AC76), Color(0xFF6B8A3E), Color(0xFF9CB653), Color(0xFF86A052), true, false, Color(0xFFE2D0A6), blossom = Color(0xFFF2B5C4))
    else -> Land(Color(0xFF8BB061), Color(0xFF719B5B), Color(0xFFE6D5AC), Color(0xFFB79C6C), Color(0xFF447A48), Color(0xFF6BA257), Color(0xFF6F9A50), true, true, blossom = Color(0xFFEFB6C6), airships = true)
}

/** The same colour as the light goes: darker and bluer. */
internal fun dusk(c: Color, t: Float) = lerp(c, Color(c.red * 0.30f, c.green * 0.36f, c.blue * 0.52f, c.alpha), t)
private fun shade(c: Color, k: Float = 0.14f) = lerp(c, Color.Black, k)
private fun light(c: Color, k: Float = 0.12f) = lerp(c, Color.White, k)

// ---------------------------------------------------------------------------------------------- the models

/** Paints with the light of the hour. [s]: the size of an ordinary house in px · [t]: how dark it is, 0 day … 1 night. */
internal class Pen(val d: DrawScope, val s: Float, val t: Float, val land: Land) {
    fun c(color: Color) = dusk(color, t)
    /** Large faces are a little lighter at the top than at the foot; that alone takes the flatness out of them. */
    fun rect(x: Float, y: Float, w: Float, h: Float, color: Color) =
        if (w * h < s * s * 0.06f || h <= 0f) d.drawRect(c(color), Offset(x, y), Size(w, h)) else d.drawRect(down(color, y, y + h), Offset(x, y), Size(w, h))
    fun down(color: Color, y1: Float, y2: Float) = Brush.verticalGradient(listOf(c(light(color, 0.10f)), c(color), c(shade(color, 0.16f))), y1, y2)
    fun across(color: Color, x1: Float, x2: Float) = Brush.horizontalGradient(listOf(c(shade(color, 0.08f)), c(light(color, 0.16f)), c(color), c(shade(color, 0.34f))), x1, x2)
    fun path(vararg p: Float) = Path().apply { moveTo(p[0], p[1]); var i = 2; while (i < p.size) { lineTo(p[i], p[i + 1]); i += 2 }; close() }
    fun face(brush: Brush, vararg p: Float) = d.drawPath(path(*p), brush)
    private fun glowOf(i: Int) = land.glow[Math.floorMod(i, land.glow.size)]
    fun round(x: Float, y: Float, w: Float, h: Float, r: Float, color: Color) = d.drawRoundRect(c(color), Offset(x, y), Size(w, h), CornerRadius(r))
    fun oval(x: Float, y: Float, w: Float, h: Float, color: Color) = d.drawOval(c(color), Offset(x, y), Size(w, h))
    fun dot(x: Float, y: Float, r: Float, color: Color) = d.drawCircle(c(color), r, Offset(x, y))
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, w: Float, color: Color) = d.drawLine(c(color), Offset(x1, y1), Offset(x2, y2), w, StrokeCap.Round)
    fun poly(color: Color, vararg p: Float) = d.drawPath(Path().apply { moveTo(p[0], p[1]); var i = 2; while (i < p.size) { lineTo(p[i], p[i + 1]); i += 2 }; close() }, c(color))
    /** Soft where it lies, longer to the right: the light comes from the upper left. */
    fun shadow(cx: Float, y: Float, rx: Float) {
        val a = 0.13f * (1f - t * 0.35f)
        d.drawOval(Color.Black.copy(alpha = a), Offset(cx - rx, y - rx * 0.2f), Size(rx * 2.5f, rx * 0.42f))
        d.drawOval(Color.Black.copy(alpha = a), Offset(cx - rx * 0.9f, y - rx * 0.16f), Size(rx * 1.95f, rx * 0.3f))
    }

    /** A window with a frame and a cross: dull by day, warm at night when someone is in. */
    fun window(x: Float, y: Float, w: Float, h: Float, lit: Boolean = true) {
        d.drawRect(c(FRAME), Offset(x - w * 0.14f, y - h * 0.14f), Size(w * 1.28f, h * 1.28f))
        d.drawRect(if (lit) lerp(PANE, glowOf((x + y * 3).toInt() / 7), t) else c(shade(PANE, 0.2f)), Offset(x, y), Size(w, h))
        d.drawPath(path(x, y, x + w * 0.6f, y, x, y + h * 0.6f), Color.White.copy(alpha = 0.22f * (1f - t)))
        d.drawLine(c(FRAME), Offset(x + w / 2, y), Offset(x + w / 2, y + h), w * 0.12f)
        d.drawLine(c(FRAME), Offset(x, y + h / 2), Offset(x + w, y + h / 2), w * 0.12f)
    }

    /** A door with a round top; [x], [y] is its top left corner. */
    fun door(x: Float, y: Float, w: Float, h: Float, color: Color = DOOR) {
        dot(x + w / 2, y + w / 2, w / 2, color); rect(x, y + w / 2, w, h - w / 2, color)
        dot(x + w * 0.76f, y + h * 0.6f, w * 0.08f, GLOW)
    }

    /** A pointed round roof: lit on the left, curved at the eave, rows of tiles. */
    fun roof(cx: Float, top: Float, w: Float, h: Float, color: Color) {
        val l = cx - w / 2; val r = cx + w / 2; val b = top + h; val sag = w * 0.07f
        d.drawPath(Path().apply { moveTo(l, b); quadraticTo(cx - w * 0.16f, top + h * 0.6f, cx, top); quadraticTo(cx + w * 0.16f, top + h * 0.6f, r, b); quadraticTo(cx, b + sag * 2, l, b); close() }, across(color, l, r))
        for (k in 1..4) {
            val f = k / 5f; val half = w / 2 * (f * 0.55f + f * f * 0.45f); val y = top + h * f
            d.drawPath(Path().apply { moveTo(cx - half, y); quadraticTo(cx, y + sag * 2 * f, cx + half, y) }, c(shade(color, 0.3f)).copy(alpha = 0.7f), style = Stroke(s * 0.022f))
        }
        d.drawPath(Path().apply { moveTo(l, b); quadraticTo(cx, b + sag * 2, r, b) }, c(shade(color, 0.42f)), style = Stroke(s * 0.045f))
    }

    /** A roof slope seen from the side, ridge (r0 → r1) above eave (e0 → e1): rows of staggered tiles, a few of them odd ones. */
    fun slope(color: Color, r0: Offset, r1: Offset, e1: Offset, e0: Offset, rows: Int, seed: Int = 0) {
        fun at(u: Float, v: Float): Offset { val a = lerp2(r0, r1, u); val b = lerp2(e0, e1, u); return lerp2(a, b, v) }
        d.drawPath(path(r0.x, r0.y, r1.x, r1.y, e1.x, e1.y, e0.x, e0.y), Brush.linearGradient(listOf(c(light(color, 0.16f)), c(color), c(shade(color, 0.2f))), r0, e1))
        val rnd = kotlin.random.Random(seed)
        val n = ((r1 - r0).getDistance() / (s * 0.12f)).toInt().coerceIn(3, 16)
        for (v in 0 until rows) {
            val v0 = v / rows.toFloat(); val v1 = (v + 1f) / rows
            for (i in 0 until n) {
                val u = (i + (v % 2) * 0.5f) / n; val u1 = (u + 1f / n).coerceAtMost(1f)
                val odd = rnd.nextInt(7)
                if (odd < 2) { val a = at(u, v0); val b = at(u1, v0); val e = at(u1, v1); val g = at(u, v1); d.drawPath(path(a.x, a.y, b.x, b.y, e.x, e.y, g.x, g.y), c(if (odd == 0) light(color, 0.16f) else shade(color, 0.18f)).copy(alpha = 0.6f)) }
                d.drawLine(c(shade(color, 0.32f)).copy(alpha = 0.55f), at(u, v0), at(u, v1), s * 0.014f)
            }
            d.drawLine(c(shade(color, 0.36f)).copy(alpha = 0.8f), at(0f, v1), at(1f, v1), s * 0.02f)
        }
        d.drawLine(c(shade(color, 0.45f)), e0, e1, s * 0.055f, StrokeCap.Round)
        d.drawLine(c(light(color, 0.22f)), r0, r1, s * 0.04f, StrokeCap.Round)
    }
    private fun lerp2(a: Offset, b: Offset, f: Float) = Offset(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)

    /** Where the chimney of a [house] ends, seen from its foot. */
    fun stack(w: Float, h: Float, floors: Int): Offset {
        val wallH = h * (if (floors > 1) 0.62f else 0.5f)
        return Offset(w * 0.17f, -h * 0.62f - wallH * 0.38f - h * 0.27f)
    }

    /**
     * A house standing on [by], seen from its corner: the gable with the door in front, the long side running back,
     * the tiled slope of the roof above it. [flip] turns it the other way round.
     */
    fun house(cx: Float, by: Float, w: Float, h: Float, roof: Color, wall: Color = WALL, lit: Boolean = true, timber: Boolean = false, floors: Int = 1, chimney: Boolean = true, flip: Boolean = false) {
        if (flip) { d.withTransform({ scale(-1f, 1f, Offset(cx, by)) }) { house(cx, by, w, h, roof, wall, lit, timber, floors, chimney) }; return }
        val fw = w * 0.62f; val sw = w * 0.6f; val x0 = cx - (fw + sw) / 2; val x1 = x0 + fw; val dr = sw * 0.24f
        val wh = h * (if (floors > 1) 0.62f else 0.5f); val top = by - wh; val px = x0 + fw / 2; val py = by - h
        val seed = (w * 13 + cx + by).toInt()
        fun side(u: Float, v: Float) = Offset(x1 + sw * u, by - dr * u - wh * v)
        // The shadow it throws over the grass.
        d.drawPath(path(x0 + fw * 0.1f, by, x1, by + s * 0.07f, x1 + sw + wh * 0.42f, by - dr + s * 0.1f, x1 + sw + wh * 0.2f, by - dr - s * 0.12f, x1 + sw, by - dr), Color.Black.copy(alpha = 0.2f * (1f - t * 0.4f)))
        shadow(cx, by, w * 0.56f)
        // Walls: the side lies in the shade.
        face(down(shade(wall, 0.2f), top - dr, by), x1, by, x1 + sw, by - dr, x1 + sw, top - dr, x1, top)
        face(down(wall, py, by), x0, by, x1, by, x1, top, px, py, x0, top)
        if (!timber && wall == STONEWALL) {
            val rnd = kotlin.random.Random(seed)
            repeat(12) { round(x0 + rnd.nextFloat() * fw * 0.82f, top + rnd.nextFloat() * wh * 0.88f, w * 0.1f, w * 0.05f, w * 0.015f, shade(wall, 0.1f)) }
            repeat(8) { val o = side(rnd.nextFloat() * 0.86f, 0.1f + rnd.nextFloat() * 0.8f); face(androidx.compose.ui.graphics.SolidColor(c(shade(wall, 0.3f))), o.x, o.y, o.x + w * 0.08f, o.y - w * 0.02f, o.x + w * 0.08f, o.y + w * 0.02f, o.x, o.y + w * 0.04f) }
        }
        val fh = h * 0.07f
        rect(x0 - s * 0.01f, by - fh, fw + s * 0.01f, fh, shade(STONE, 0.18f)); poly(shade(STONE, 0.36f), x1, by, x1 + sw, by - dr, x1 + sw, by - dr - fh, x1, by - fh)
        if (timber) {
            val k = s * 0.038f; val dark = shade(WOOD, 0.25f)
            for (f in listOf(0.03f, 0.97f)) line(x0 + fw * f, top, x0 + fw * f, by - fh, k, WOOD)
            line(x0, top, x1, top, k, WOOD); line(px, top, px, py + h * 0.1f, k * 0.9f, WOOD)
            line(px, top - (h - wh) * 0.42f, x0 + fw * 0.2f, top, k * 0.8f, WOOD); line(px, top - (h - wh) * 0.42f, x1 - fw * 0.2f, top, k * 0.8f, WOOD)
            if (floors > 1) line(x0, by - wh * 0.5f, x1, by - wh * 0.5f, k, WOOD)
            for (u in listOf(0.0f, 0.34f, 0.67f, 0.98f)) { val a = side(u, 0f); val b = side(u, 1f); line(a.x, a.y - fh, b.x, b.y, k, dark) }
            if (floors > 1) { val a = side(0f, 0.5f); val b = side(1f, 0.5f); line(a.x, a.y, b.x, b.y, k, dark) }
            val a = side(0.67f, 0.06f); val b = side(0.98f, if (floors > 1) 0.5f else 0.95f); line(a.x, a.y - fh * 0.5f, b.x, b.y, k * 0.8f, dark)
        }
        // Windows with shutters and a flower box; along the side they run with the wall.
        val ww = fw * 0.2f; val shutter = shade(roof, 0.25f)
        fun shuttered(x: Float, y: Float) {
            rect(x - ww * 0.55f, y - ww * 0.1f, ww * 0.42f, ww * 1.2f, shutter); rect(x + ww * 1.13f, y - ww * 0.1f, ww * 0.42f, ww * 1.2f, shutter)
            window(x, y, ww, ww, lit)
            if (land.flowers) { rect(x - ww * 0.2f, y + ww * 1.12f, ww * 1.4f, ww * 0.24f, WOOD); for (i in 0..3) dot(x + ww * (0.02f + i * 0.32f), y + ww * 1.08f, ww * 0.16f, if (i % 2 == 0) CLOTH[Math.floorMod(seed, CLOTH.size)] else land.leafLight) }
        }
        if (floors > 1) { shuttered(x0 + fw * 0.18f, top + wh * 0.13f); shuttered(x0 + fw * 0.62f, top + wh * 0.13f); shuttered(x0 + fw * 0.64f, top + wh * 0.6f) }
        else shuttered(x0 + fw * 0.62f, top + wh * 0.24f)
        dot(px, py + (h - wh) * 0.58f, fw * 0.085f, FRAME); d.drawCircle(if (lit) lerp(PANE, glowOf(seed), t) else c(shade(PANE, 0.2f)), fw * 0.06f, Offset(px, py + (h - wh) * 0.58f))
        for (f in 0 until floors) for (u in listOf(0.1f, 0.44f, 0.75f)) {
            if (f == 0 && floors > 1 && u == 0.44f) continue
            val v = if (floors > 1) 0.18f + f * 0.45f else 0.34f; val vh = if (floors > 1) 0.24f else 0.4f; val uw = 0.17f
            fun quad(e: Float, col: Color) { val a = side(u - e, v - e); val b = side(u + uw + e, v - e); val g = side(u + uw + e, v + vh + e); val i = side(u - e, v + vh + e); d.drawPath(path(a.x, a.y, b.x, b.y, g.x, g.y, i.x, i.y), col) }
            quad(0.035f, c(shade(FRAME, 0.15f))); quad(0f, if (lit) lerp(shade(PANE, 0.22f), glowOf(seed + f + (u * 9).toInt()), t) else c(shade(PANE, 0.36f)))
            val a = side(u + uw / 2, v); val b = side(u + uw / 2, v + vh); d.drawLine(c(FRAME), a, b, s * 0.02f)
        }
        val dw = fw * 0.27f; val dh = wh * (if (floors > 1) 0.42f else 0.7f); val dx = x0 + fw * 0.13f
        dot(dx + dw / 2, by - dh + dw * 0.45f, dw * 0.64f, shade(STONE, 0.12f)); rect(dx - dw * 0.14f, by - dh + dw * 0.45f, dw * 1.28f, dh - dw * 0.45f, shade(STONE, 0.12f))
        door(dx, by - dh, dw, dh, shade(roof, 0.35f)); rect(dx - dw * 0.25f, by - s * 0.03f, dw * 1.5f, s * 0.05f, light(STONE, 0.1f))
        // The eave darkens the wall under it, then the roof: the slope towards us, the boards along the gable.
        d.drawPath(path(x1, top, x1 + sw, top - dr, x1 + sw, top - dr + wh * 0.17f, x1, top + wh * 0.17f), Color.Black.copy(alpha = 0.22f))
        val ov = w * 0.075f; val drop = ov * (h - wh) / (fw / 2)
        val ridge0 = Offset(px - sw * 0.07f, py + dr * 0.07f - s * 0.02f); val eave0 = Offset(x1 + ov - sw * 0.07f, top + drop + dr * 0.07f)
        val run = Offset(sw * 1.14f, -dr * 1.14f)
        poly(shade(roof, 0.4f), x0 - ov, top + drop, px, py - s * 0.03f, px, py + s * 0.09f, x0 - ov + s * 0.07f, top + drop + s * 0.05f)
        slope(roof, ridge0, ridge0 + run, eave0 + run, eave0, if (floors > 1) 5 else 6, seed)
        line(x0 - ov, top + drop, px, py, s * 0.06f, light(WOOD, 0.12f)); line(px, py, x1 + ov, top + drop, s * 0.06f, light(WOOD, 0.04f))
        if (chimney) {
            val e = stack(w, h, floors); val mx = cx + e.x; val my = by + e.y; val mw = w * 0.13f; val mh = h * 0.3f
            face(across(shade(STONE, 0.05f), mx - mw / 2, mx + mw / 2), mx - mw / 2, my, mx + mw / 2, my, mx + mw / 2, my + mh, mx - mw / 2, my + mh * 0.84f)
            for (i in 1..3) line(mx - mw * 0.45f, my + mh * i * 0.21f, mx + mw * 0.45f, my + mh * i * 0.21f, s * 0.012f, shade(STONE, 0.3f))
            rect(mx - mw * 0.66f, my - h * 0.03f, mw * 1.32f, h * 0.05f, shade(STONE, 0.3f))
        }
    }

    /** A round tower: light rolls around it, a few courses of stone, a wider foot. */
    fun tower(cx: Float, by: Float, w: Float, h: Float, wall: Color = STONEWALL) {
        val l = cx - w / 2; val r = cx + w / 2; val sag = w * 0.12f
        shadow(cx, by, w * 0.7f)
        d.drawPath(Path().apply { moveTo(l, by - h); lineTo(r, by - h); lineTo(r + w * 0.05f, by - sag * 0.4f); quadraticTo(cx, by + sag, l - w * 0.05f, by - sag * 0.4f); close() }, across(wall, l, r))
        val rnd = kotlin.random.Random((cx + h * 7).toInt())
        repeat((h / w * 6).toInt()) { val x = l + w * (0.06f + rnd.nextFloat() * 0.7f); val y = by - h * (0.08f + rnd.nextFloat() * 0.86f); round(x, y, w * 0.19f, w * 0.09f, w * 0.03f, shade(wall, if (x > cx) 0.26f else 0.1f)) }
    }

    /** A hall with columns, steps, a gable in front and its roof running back: libraries, schools, theatres. */
    fun hall(cx: Float, by: Float, k: Float, roof: Color, lit: Boolean) {
        val w = k * 1.36f; val l = cx - w * 0.62f; val r = l + w; val top = by - k * 0.78f; val back = k * 0.42f; val dr = k * 0.16f; val mid = (l + r) / 2
        shadow(cx, by, w * 0.7f)
        face(down(shade(WALL, 0.24f), top - dr, by), r, by, r + back, by - dr, r + back, top - dr, r, top)
        rect(l, top, w, by - top, shade(WALL, 0.1f))
        window(l + w * 0.17f, by - k * 0.56f, k * 0.15f, k * 0.26f, lit); window(l + w * 0.72f, by - k * 0.56f, k * 0.15f, k * 0.26f, lit)
        rect(mid - k * 0.17f, by - k * 0.5f, k * 0.34f, k * 0.5f, shade(STONE, 0.2f)); door(mid - k * 0.13f, by - k * 0.46f, k * 0.26f, k * 0.46f)
        slope(roof, Offset(mid, top - k * 0.42f), Offset(mid + back, top - k * 0.42f - dr), Offset(r + back + k * 0.08f, top - dr + k * 0.03f), Offset(r + k * 0.08f, top + k * 0.03f), 5, (cx + by).toInt())
        poly(shade(roof, 0.3f), l - k * 0.1f, top + k * 0.03f, mid, top - k * 0.46f, r + k * 0.1f, top + k * 0.03f)
        face(down(light(WALL, 0.1f), top - k * 0.38f, top), l + k * 0.02f, top - k * 0.02f, mid, top - k * 0.37f, r - k * 0.02f, top - k * 0.02f)
        dot(mid, top - k * 0.14f, k * 0.085f, Color(0xFFC9A44C)); dot(mid, top - k * 0.14f, k * 0.055f, light(roof, 0.1f))
        for (i in 0..3) {
            val x = l + w * (0.02f + i * 0.293f); val cw = k * 0.115f
            d.drawRect(across(light(STONEWALL, 0.2f), x, x + cw), Offset(x, top + k * 0.02f), Size(cw, by - top - k * 0.1f))
            rect(x - cw * 0.2f, top, cw * 1.4f, k * 0.05f, light(STONEWALL, 0.2f)); rect(x - cw * 0.2f, by - k * 0.13f, cw * 1.4f, k * 0.05f, STONEWALL)
        }
        for (i in 0..2) rect(l - k * (0.03f + i * 0.045f), by - k * (0.09f - i * 0.045f), w + k * (0.06f + i * 0.09f), k * 0.047f, light(STONE, 0.14f - i * 0.1f))
    }

    fun tree(cx: Float, by: Float, r: Float, pine: Boolean = false) {
        val seed = Math.floorMod((cx * 7 + by * 13).toInt(), 1000)
        shadow(cx, by, r * 0.95f)
        if (pine) {
            rect(cx - r * 0.1f, by - r * 0.5f, r * 0.2f, r * 0.5f, WOOD)
            for (i in 0..3) {
                val y = by - r * (0.35f + i * 0.55f); val half = r * (0.86f - i * 0.19f); val tip = y - r * 0.95f
                val leaf = lerp(land.leaf, Color(0xFF2F5F4F), 0.35f)
                d.drawPath(Path().apply { moveTo(cx - half, y); quadraticTo(cx - half * 0.25f, y - r * 0.3f, cx, tip); quadraticTo(cx + half * 0.25f, y - r * 0.3f, cx + half, y); quadraticTo(cx, y + r * 0.2f, cx - half, y); close() },
                    Brush.horizontalGradient(listOf(c(light(leaf, 0.2f)), c(leaf), c(shade(leaf, 0.3f))), cx - half, cx + half))
            }
            return
        }
        face(across(WOOD, cx - r * 0.16f, cx + r * 0.16f), cx - r * 0.2f, by, cx - r * 0.09f, by - r * 0.9f, cx + r * 0.09f, by - r * 0.9f, cx + r * 0.2f, by)
        val bloom = land.blossom?.takeIf { seed % 6 == 0 }
        val leaf = bloom ?: lerp(land.leaf, land.leafLight, (seed % 5) / 9f)
        val lit = if (bloom != null) light(bloom, 0.35f) else land.leafLight
        dot(cx, by - r * 1.2f, r * 1.02f, shade(leaf, 0.3f))
        dot(cx + r * 0.52f, by - r * 1.0f, r * 0.56f, shade(leaf, 0.26f)); dot(cx - r * 0.55f, by - r * 1.05f, r * 0.55f, shade(leaf, 0.12f))
        dot(cx - r * 0.1f, by - r * 1.36f, r * 0.84f, leaf); dot(cx + r * 0.36f, by - r * 1.5f, r * 0.46f, leaf)
        dot(cx - r * 0.32f, by - r * 1.58f, r * 0.5f, lit); dot(cx - r * 0.62f, by - r * 1.2f, r * 0.27f, lit); dot(cx + r * 0.3f, by - r * 1.66f, r * 0.24f, lit)
        val rnd = kotlin.random.Random(seed)
        repeat(9) { val a = rnd.nextFloat() * 6.28f; val q = rnd.nextFloat() * r * 0.75f; dot(cx - r * 0.12f + cos(a) * q, by - r * 1.38f + sin(a) * q, r * 0.075f, if (it % 3 == 0) shade(leaf, 0.2f) else light(lit, 0.18f)) }
    }
    /** A street lantern; its light lies on the ground around it once it gets dark. */
    fun lamp(x: Float, y: Float, i: Int) {
        val g = land.glow[Math.floorMod(i, land.glow.size)]
        d.drawOval(Color.Black.copy(alpha = 0.18f), Offset(x - s * 0.05f, y - s * 0.03f), Size(s * 0.22f, s * 0.06f))
        line(x, y, x, y - s * 0.5f, s * 0.035f, FRAME); round(x - s * 0.055f, y - s * 0.64f, s * 0.11f, s * 0.15f, s * 0.03f, FRAME)
        d.drawRect(lerp(Color(0xFFE9DDB8), g, t), Offset(x - s * 0.032f, y - s * 0.61f), Size(s * 0.064f, s * 0.095f))
        if (t > 0.15f) {
            val o = Offset(x, y - s * 0.55f)
            d.drawCircle(Brush.radialGradient(listOf(g.copy(alpha = 0.5f * t), g.copy(alpha = 0.14f * t), Color.Transparent), o, s * 0.95f), s * 0.95f, o)
            d.drawOval(Brush.radialGradient(listOf(g.copy(alpha = 0.3f * t), Color.Transparent), Offset(x, y), s * 0.8f), Offset(x - s * 0.8f, y - s * 0.35f), Size(s * 1.6f, s * 0.7f))
        }
    }
    fun bush(cx: Float, by: Float, r: Float) { d.drawOval(Color.Black.copy(alpha = 0.14f), Offset(cx - r, by - r * 0.2f), Size(r * 2.6f, r * 0.45f)); dot(cx + r * 0.35f, by - r * 0.6f, r * 0.85f, shade(land.leaf, 0.2f)); dot(cx, by - r * 0.75f, r, land.leaf); dot(cx - r * 0.4f, by - r * 0.85f, r * 0.62f, land.leafLight) }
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
        tower(cx, by, w, h)
        window(cx - w * 0.12f, by - h * 0.68f, w * 0.24f, w * 0.3f)
        roof(cx, by - h - s * 0.8f, w * 1.3f, s * 0.82f, ROOFS[1])
    }

    /** Paved ground under a fountain or a market, with a few cobbles. */
    fun plaza(cx: Float, cy: Float, rx: Float, ry: Float, seed: Int) {
        oval(cx - rx, cy - ry, rx * 2, ry * 2, land.path)
        d.drawOval(c(land.edge), Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2), style = Stroke(s * 0.05f))
        d.drawOval(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.16f * (1f - t)), Color.Transparent), Offset(cx - rx * 0.3f, cy - ry * 0.3f), rx), Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2))
        for (ring in 1..4) {                                                                       // cobbles, laid in rings
            val q = 0.2f + ring * 0.185f; val n = (rx * q * 6.28f / (s * 0.24f)).toInt().coerceAtLeast(6)
            for (i in 0 until n) { val a = (i + (ring % 2) * 0.5f) / n * 6.283f; oval(cx + cos(a) * rx * q - s * 0.085f, cy + sin(a) * ry * q - s * 0.04f, s * 0.17f, s * 0.085f, shade(land.path, 0.07f + Math.floorMod(i * 7 + seed + ring, 4) * 0.03f)) }
        }
    }

    /** One building, standing with its foot on [cx], [by]. */
    fun model(site: Site, cx: Float, by: Float) {
        val k = s * site.scale
        val roof = ROOFS[Math.floorMod(site.seed, ROOFS.size)]
        val lit = site.lit
        when (site.look) {
            Look.COTTAGE -> { house(cx, by, k * 1.0f, k * 1.0f, roof, lit = lit, timber = true, flip = site.flip); bush(cx - k * 0.66f, by, k * 0.15f) }
            Look.STONE -> { house(cx, by, k * 0.95f, k * 1.18f, roof, STONEWALL, lit, floors = 2, flip = site.flip); bush(cx + k * 0.62f, by, k * 0.14f) }
            Look.HUT -> house(cx, by, k * 0.85f, k * 0.76f, THATCH, MUD, lit, chimney = false, flip = site.flip)
            Look.TREEHOUSE -> {
                // Pip's home, the one house that is not like the others: an old tree with a crooked little house in
                // its crown, a ladder up, a lantern on a branch, a letterbox for questions – and the owl herself.
                val plum = Color(0xFF7A4E8C)
                shadow(cx, by, k * 0.95f)
                val rnd = kotlin.random.Random(11)
                for (layer in 0..2) repeat(16) {   // the crown: dark leaves behind, bright ones in front and above
                    val a = rnd.nextFloat() * 6.283f; val q = 0.35f + rnd.nextFloat() * 0.65f
                    dot(cx + cos(a) * q * k * 0.92f - layer * k * 0.06f, by - k * 1.78f + sin(a) * q * k * 0.62f - layer * k * 0.12f, k * (0.34f - layer * 0.08f), when (layer) { 0 -> shade(land.leaf, 0.28f); 1 -> land.leaf; else -> if (it % 2 == 0) land.leafLight else light(land.leaf, 0.06f) })
                }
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
                tower(tx, by, k * 0.46f, k * 1.42f)
                roof(tx, by - k * 1.9f, k * 0.62f, k * 0.5f, ROOFS[0])
                window(tx - k * 0.08f, by - k * 1.16f, k * 0.15f, k * 0.2f, lit); window(tx - k * 0.08f, by - k * 0.7f, k * 0.15f, k * 0.2f, lit)
                line(tx, by - k * 1.9f, tx, by - k * 2.28f, k * 0.035f, FRAME)
                house(cx - k * 0.2f, by, k * 1.25f, k * 1.25f, ROOFS[0], lit = lit, timber = true, floors = 2)
            }
            Look.SHOP -> {
                house(cx, by, k * 1.05f, k * 0.95f, roof, lit = lit)
                val l = cx - k * 0.7f; val y = by - k * 0.52f      // a striped awning over the front
                for (i in 0 until 6) { val x = l + i * k * 0.125f; poly(if (i % 2 == 0) CLOTH[Math.floorMod(site.seed, CLOTH.size)] else WALL, x + k * 0.03f, y, x + k * 0.155f, y, x + k * 0.125f, y + k * 0.17f, x, y + k * 0.17f) }
                crate(cx - k * 0.74f, by, k * 0.11f); crate(cx + k * 0.7f, by, k * 0.1f)
            }
            Look.BLOCK -> {
                val w = k * 1.0f; val h = k * 1.55f; val l = cx - w / 2
                shadow(cx, by, w * 0.62f)
                val wall = listOf(STONEWALL, Color(0xFFC9A58E), Color(0xFFB9C2C4))[Math.floorMod(site.seed, 3)]; val b = k * 0.3f; val up = k * 0.12f
                face(down(shade(wall, 0.3f), by - h - up, by), l + w, by, l + w + b, by - up, l + w + b, by - h - up, l + w, by - h)
                poly(shade(STONE, 0.12f), l, by - h, l + w, by - h, l + w + b, by - h - up, l + b, by - h - up)
                rect(l + b + w * 0.4f, by - h - up - k * 0.14f, k * 0.2f, k * 0.2f, WOODWALL); line(l + b * 1.2f, by - h - up * 0.5f, l + b * 1.2f, by - h - k * 0.42f, k * 0.02f, FRAME)
                for (row in 0..2) for (col in 0..0) { val y = by - h + k * (0.12f + row * 0.4f); face(androidx.compose.ui.graphics.SolidColor(if (lit && (row + site.seed) % 2 == 0) lerp(shade(PANE, 0.2f), glowOf(row + site.seed), t) else c(shade(PANE, 0.4f))), l + w + b * 0.3f, y, l + w + b * 0.7f, y - up * 0.4f, l + w + b * 0.7f, y + k * 0.18f - up * 0.4f, l + w + b * 0.3f, y + k * 0.18f) }
                rect(l, by - h, w, h, wall)
                rect(l - k * 0.03f, by - h - k * 0.02f, w + k * 0.04f, k * 0.06f, shade(STONE, 0.3f))
                if (land.glow.size > 1) {   // a neon sign down the corner
                    val g = glowOf(site.seed / 3); val o = Offset(l - k * 0.04f, by - h * 0.62f)
                    round(o.x - k * 0.07f, o.y - k * 0.32f, k * 0.14f, k * 0.64f, k * 0.03f, FRAME); for (i in 0..2) d.drawCircle(lerp(shade(g, 0.25f), g, t), k * 0.045f, Offset(o.x, o.y + (i - 1) * k * 0.2f))
                    d.drawCircle(Brush.radialGradient(listOf(g.copy(alpha = 0.12f + 0.4f * t), Color.Transparent), o, k * 0.8f), k * 0.8f, o)
                }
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
                tower(cx, by, k * 0.56f, k * 1.36f)
                rect(cx - k * 0.34f, by - k * 1.42f, k * 0.68f, k * 0.09f, shade(STONE, 0.2f))            // a ledge for the ravens
                roof(cx, by - k * 1.98f, k * 0.76f, k * 0.58f, roof)
                window(cx - k * 0.09f, by - k * 1.12f, k * 0.17f, k * 0.22f, lit); window(cx - k * 0.09f, by - k * 0.68f, k * 0.17f, k * 0.22f, lit)
                door(cx - k * 0.1f, by - k * 0.32f, k * 0.2f, k * 0.32f)
            }
            Look.SPIRE -> {
                house(cx + k * 0.22f, by, k * 1.0f, k * 0.95f, roof, STONEWALL, lit, chimney = false)
                tower(cx - k * 0.49f, by, k * 0.42f, k * 1.32f)
                roof(cx - k * 0.49f, by - k * 2.05f, k * 0.52f, k * 0.76f, roof)
                d.drawCircle(lerp(PANE, GLOW, t), k * 0.09f, Offset(cx - k * 0.5f, by - k * 0.98f))
                door(cx - k * 0.59f, by - k * 0.3f, k * 0.18f, k * 0.3f)
            }
            Look.HALL -> hall(cx, by, k, roof, lit)
            Look.TOWNHALL -> {
                // Two wings, a gable in the middle and a clock tower over the door: the one house everybody in town knows.
                val red = ROOFS[0]
                shadow(cx, by, k * 1.15f)
                rect(cx - k * 1.05f, by - k * 0.72f, k * 2.1f, k * 0.72f, WALL); rect(cx - k * 1.05f, by - k * 0.07f, k * 2.1f, k * 0.07f, shade(STONE, 0.2f))
                for (dx in listOf(-1.02f, -0.68f, 0.63f, 1.0f)) line(cx + k * dx, by - k * 0.68f, cx + k * dx, by - k * 0.06f, k * 0.04f, WOOD)
                slope(red, Offset(cx - k * 0.95f, by - k * 1.1f), Offset(cx + k * 0.95f, by - k * 1.1f), Offset(cx + k * 1.16f, by - k * 0.68f), Offset(cx - k * 1.16f, by - k * 0.68f), 5, site.seed)
                for (dx in listOf(-0.72f, 0.62f)) { rect(cx + k * (dx - 0.08f), by - k * 0.98f, k * 0.26f, k * 0.2f, WALL); window(cx + k * (dx - 0.01f), by - k * 0.94f, k * 0.12f, k * 0.12f, lit); poly(shade(red, 0.2f), cx + k * (dx - 0.13f), by - k * 0.96f, cx + k * (dx + 0.05f), by - k * 1.12f, cx + k * (dx + 0.23f), by - k * 0.96f) }
                for (dx in listOf(-0.9f, -0.56f, 0.4f, 0.74f)) window(cx + k * dx, by - k * 0.52f, k * 0.15f, k * 0.24f, lit)
                tower(cx, by, k * 0.6f, k * 1.55f)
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
                wall(cx - k * 1.5f, cx + k * 1.5f, by)                                                       // the town wall on both sides
                for (dx in listOf(-0.68f, 0.32f)) {
                    tower(cx + k * (dx + 0.18f), by, k * 0.4f, k * 1.26f)
                    roof(cx + k * (dx + 0.18f), by - k * 1.7f, k * 0.5f, k * 0.46f, ROOFS[1])
                    window(cx + k * (dx + 0.11f), by - k * 0.98f, k * 0.13f, k * 0.18f, lit)
                }
                rect(cx - k * 0.32f, by - k * 0.9f, k * 0.64f, k * 0.9f, STONEWALL)
                dot(cx, by - k * 0.46f, k * 0.21f, DOOR); rect(cx - k * 0.21f, by - k * 0.46f, k * 0.42f, k * 0.46f, DOOR)
                for (i in -1..1) line(cx + i * k * 0.11f, by - k * 0.62f, cx + i * k * 0.11f, by, k * 0.02f, STONE)
                for (dx in listOf(-0.27f, 0.27f)) { val o = Offset(cx + k * dx, by - k * 0.5f); dot(o.x, o.y, k * 0.04f, GLOW); d.drawCircle(Brush.radialGradient(listOf(GLOW.copy(alpha = 0.15f + 0.4f * t), Color.Transparent), o, k * 0.5f), k * 0.5f, o) }
                poly(CLOTH[0], cx - k * 0.1f, by - k * 0.88f, cx + k * 0.1f, by - k * 0.88f, cx + k * 0.1f, by - k * 0.7f, cx, by - k * 0.64f, cx - k * 0.1f, by - k * 0.7f)
            }
            Look.FOUNTAIN -> {
                plaza(cx, by - k * 0.22f, k * 1.7f, k * 1.0f, site.seed)
                oval(cx - k * 0.56f, by - k * 0.64f, k * 1.12f, k * 0.64f, STONE); oval(cx - k * 0.56f, by - k * 0.58f, k * 1.12f, k * 0.6f, shade(STONE, 0.12f))
                oval(cx - k * 0.45f, by - k * 0.58f, k * 0.9f, k * 0.46f, WATER)
                oval(cx - k * 0.38f, by - k * 0.55f, k * 0.5f, k * 0.2f, WATER_LIGHT)
                rect(cx - k * 0.06f, by - k * 0.98f, k * 0.12f, k * 0.62f, STONE); oval(cx - k * 0.26f, by - k * 0.86f, k * 0.52f, k * 0.17f, shade(STONE, 0.1f)); oval(cx - k * 0.21f, by - k * 0.85f, k * 0.42f, k * 0.11f, WATER_LIGHT)
                rect(cx - k * 0.045f, by - k * 1.16f, k * 0.09f, k * 0.3f, light(STONE, 0.1f)); dot(cx, by - k * 1.2f, k * 0.07f, Color(0xFFC9A44C))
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
            Look.GROVE -> listOf(-0.4f to -0.95f, 0.45f to -0.9f, -0.85f to -0.55f, 0.05f to -0.75f, 0.9f to -0.45f, -0.45f to -0.25f, 0.45f to -0.2f, -0.95f to 0.02f, 0.0f to 0.05f, 0.85f to 0.1f)
                .forEachIndexed { i, (dx, dy) -> tree(cx + k * dx, by + k * dy, k * (0.3f + (i % 3) * 0.04f), land.pines && i % 2 == 0) }
            Look.WATERSIDE -> {
                // A pond with a sandy rim, shallows and depth, lilies, a jetty and a boat tied to it.
                oval(cx - k * 0.62f, by - k * 0.9f, k * 2.44f, k * 1.26f, lerp(EARTH, land.leafLight, 0.35f)); oval(cx - k * 0.56f, by - k * 0.86f, k * 2.32f, k * 1.18f, lerp(EARTH, WALL, 0.35f))
                oval(cx - k * 0.5f, by - k * 0.82f, k * 2.2f, k * 1.1f, lerp(WATER, WATER_LIGHT, 0.45f)); oval(cx - k * 0.4f, by - k * 0.78f, k * 2.0f, k * 0.96f, WATER); oval(cx - k * 0.05f, by - k * 0.66f, k * 1.35f, k * 0.66f, shade(WATER, 0.14f))
                for (i in 0..4) { val a = i * 1.27f + site.seed % 5; val x = cx + k * (0.6f + cos(a) * 0.72f); val y = by - k * (0.3f - sin(a) * 0.3f); oval(x, y, k * 0.16f, k * 0.075f, land.leafLight); if (i % 2 == 0) dot(x + k * 0.08f, y + k * 0.02f, k * 0.035f, Color(0xFFF2A9C4)) }
                for (i in 0..6) { val x = cx - k * (0.68f - i * 0.055f); val y = by - k * (0.5f + (i % 3) * 0.12f); line(x, by - k * 0.1f, x - k * 0.03f, y, k * 0.026f, land.leaf); if (i % 2 == 0) line(x - k * 0.025f, y + k * 0.03f, x - k * 0.03f, y - k * 0.08f, k * 0.05f, WOOD) }
                for (i in 0..2) line(cx - k * 0.25f + i * k * 0.4f, by - k * 0.3f, cx - k * 0.25f + i * k * 0.4f, by - k * 0.02f, k * 0.05f, DOOR)
                rect(cx - k * 0.3f, by - k * 0.3f, k * 0.95f, k * 0.13f, WOOD); for (i in 1..8) line(cx - k * 0.3f + i * k * 0.105f, by - k * 0.3f, cx - k * 0.3f + i * k * 0.105f, by - k * 0.17f, k * 0.014f, shade(WOOD, 0.3f)); line(cx - k * 0.3f, by - k * 0.3f, cx + k * 0.65f, by - k * 0.3f, k * 0.022f, light(WOOD, 0.25f))
                oval(cx + k * 0.78f, by - k * 0.38f, k * 0.56f, k * 0.14f, shade(WATER, 0.3f)); poly(WOOD, cx + k * 0.74f, by - k * 0.5f, cx + k * 1.3f, by - k * 0.5f, cx + k * 1.2f, by - k * 0.32f, cx + k * 0.84f, by - k * 0.32f)
                oval(cx + k * 0.74f, by - k * 0.55f, k * 0.56f, k * 0.11f, shade(WOOD, 0.35f)); line(cx + k * 0.92f, by - k * 0.53f, cx + k * 0.92f, by - k * 0.45f, k * 0.05f, light(WOOD, 0.2f)); line(cx + k * 0.64f, by - k * 0.24f, cx + k * 0.76f, by - k * 0.46f, k * 0.016f, THATCH)
            }
            Look.GARDEN -> {
                // Beds behind a clipped hedge, a path to an arch full of roses, a bench under the tree.
                shadow(cx, by, k * 1.1f)
                round(cx - k * 0.98f, by - k * 0.86f, k * 1.96f, k * 0.96f, k * 0.2f, shade(land.leaf, 0.22f)); round(cx - k * 0.98f, by - k * 0.9f, k * 1.96f, k * 0.94f, k * 0.2f, land.leaf)
                for (i in 0..15) dot(cx - k * 0.88f + i * k * 0.117f, by - k * 0.86f, k * 0.07f, land.leafLight)
                round(cx - k * 0.8f, by - k * 0.76f, k * 1.6f, k * 0.72f, k * 0.1f, land.path)
                for (side in 0..1) for (row in 0..2) {
                    val x = cx - k * 0.72f + side * k * 0.82f; val y = by - k * (0.7f - row * 0.22f)
                    round(x, y, k * 0.62f, k * 0.17f, k * 0.05f, EARTH); for (i in 0..6) { val fx = x + k * (0.05f + i * 0.087f); line(fx, y + k * 0.12f, fx, y + k * 0.03f, k * 0.025f, land.leaf); dot(fx, y + k * 0.02f, k * 0.042f, if (land.flowers) CLOTH[(row + side * 2) % CLOTH.size].let { if (i % 2 == 0) it else light(it, 0.25f) } else land.leafLight) }
                }
                for (i in 0..10) { val a = 3.1416f * (1f + i / 10f); dot(cx + cos(a) * k * 0.2f, by - k * 0.32f + sin(a) * k * 0.34f, k * 0.065f, if (i % 2 == 0) land.leaf else land.leafLight); if (land.flowers && i % 3 == 0) dot(cx + cos(a) * k * 0.2f, by - k * 0.34f + sin(a) * k * 0.34f, k * 0.032f, CLOTH[0]) }
                for (side in listOf(-1f, 1f)) line(cx + side * k * 0.2f, by, cx + side * k * 0.2f, by - k * 0.34f, k * 0.05f, light(WOOD, 0.1f))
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
                // A pool set in stone, columns round it, the bath house behind.
                house(cx - k * 0.62f, by - k * 0.5f, k * 0.78f, k * 0.8f, roof, STONEWALL, lit, chimney = false)
                shadow(cx + k * 0.1f, by, k * 0.95f)
                oval(cx - k * 0.78f, by - k * 0.68f, k * 1.76f, k * 0.86f, shade(STONE, 0.25f)); oval(cx - k * 0.78f, by - k * 0.74f, k * 1.76f, k * 0.86f, light(STONE, 0.08f))
                oval(cx - k * 0.62f, by - k * 0.65f, k * 1.44f, k * 0.66f, shade(WATER, 0.25f)); oval(cx - k * 0.6f, by - k * 0.6f, k * 1.4f, k * 0.6f, lerp(WATER, WATER_LIGHT, 0.4f)); oval(cx - k * 0.3f, by - k * 0.5f, k * 0.8f, k * 0.3f, lerp(WATER, WATER_LIGHT, 0.75f))
                for (dx in listOf(0.28f, 0.68f, 0.98f)) { val x = cx + k * dx; val y = by - k * (0.62f - (dx - 0.28f) * 0.42f); face(across(WALL, x - k * 0.05f, x + k * 0.05f), x - k * 0.05f, y, x - k * 0.05f, y - k * 0.6f, x + k * 0.05f, y - k * 0.6f, x + k * 0.05f, y); rect(x - k * 0.08f, y - k * 0.65f, k * 0.16f, k * 0.06f, STONE); rect(x - k * 0.08f, y - k * 0.03f, k * 0.16f, k * 0.05f, STONE) }
            }
            Look.STAGE -> {
                // A stage of boards with a painted cloth, gathered curtains and a peaked canopy.
                shadow(cx, by, k * 1.0f)
                rect(cx - k * 0.78f, by - k * 1.08f, k * 1.56f, k * 0.82f, Color(0xFF2C2740))
                oval(cx + k * 0.18f, by - k * 0.98f, k * 0.24f, k * 0.24f, Color(0xFFF1E3B0)); poly(Color(0xFF453C63), cx - k * 0.78f, by - k * 0.26f, cx - k * 0.5f, by - k * 0.66f, cx - k * 0.2f, by - k * 0.42f, cx + k * 0.12f, by - k * 0.74f, cx + k * 0.46f, by - k * 0.4f, cx + k * 0.78f, by - k * 0.62f, cx + k * 0.78f, by - k * 0.26f)
                poly(light(WOODWALL, 0.12f), cx - k * 0.78f, by - k * 0.42f, cx + k * 0.78f, by - k * 0.42f, cx + k * 0.92f, by - k * 0.24f, cx - k * 0.92f, by - k * 0.24f)
                rect(cx - k * 0.92f, by - k * 0.24f, k * 1.84f, k * 0.24f, WOODWALL); for (i in 0..11) line(cx - k * 0.92f + i * k * 0.167f, by - k * 0.24f, cx - k * 0.92f + i * k * 0.167f, by, k * 0.016f, shade(WOODWALL, 0.35f))
                for (side in listOf(-1f, 1f)) for (i in 0..3) { val x = cx + side * k * (0.88f - i * 0.085f); poly(if (i % 2 == 0) CLOTH[0] else shade(CLOTH[0], 0.2f), x, by - k * 1.2f, x - side * k * 0.13f, by - k * 1.2f, x - side * k * 0.02f + side * i * k * 0.03f, by - k * 0.62f, x - side * k * 0.09f + side * i * k * 0.03f, by - k * 0.28f, x + side * i * k * 0.03f, by - k * 0.28f) }
                poly(shade(CLOTH[0], 0.12f), cx - k * 1.02f, by - k * 1.16f, cx, by - k * 1.62f, cx + k * 1.02f, by - k * 1.16f)
                for (i in 0..5) if (i % 2 == 0) poly(WALL, cx - k * 1.02f + i * k * 0.34f, by - k * 1.16f, cx, by - k * 1.62f, cx - k * 1.02f + (i + 1) * k * 0.34f, by - k * 1.16f)
                for (i in 0..11) dot(cx - k * 0.935f + i * k * 0.17f, by - k * 1.15f, k * 0.085f, if (i % 2 == 0) CLOTH[0] else WALL)
                for (i in 0..6) dot(cx - k * 0.75f + i * k * 0.25f, by - k * 0.25f, k * 0.035f, GLOW)
                line(cx, by - k * 1.62f, cx, by - k * 1.84f, k * 0.03f, WOOD); poly(CLOTH[1], cx, by - k * 1.84f, cx + k * 0.24f, by - k * 1.77f, cx, by - k * 1.7f)
            }
            Look.DOME -> {
                shadow(cx, by, k * 0.5f)
                tower(cx, by, k * 0.8f, k * 0.8f)
                d.drawArc(across(Color(0xFF8FA3AD), cx - k * 0.46f, cx + k * 0.46f), 180f, 180f, true, Offset(cx - k * 0.46f, by - k * 1.26f), Size(k * 0.92f, k * 0.92f))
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
                shadow(cx, by, k * 1.15f)
                listOf(-0.6f to 1.05f, 0.56f to 0.86f).forEachIndexed { i, (dx, sz) ->
                    val x = cx + k * dx; val h = k * 0.98f * sz; val w = k * 0.56f * sz; val c = CLOTH[(i * 2 + 2) % CLOTH.size]
                    // Striped canvas, with a side that runs back into the shade.
                    poly(shade(c, 0.35f), x, by - h, x + w * 0.5f, by - h * 1.04f, x + w * 1.45f, by - k * 0.1f, x + w, by)
                    for (j in 0..5) poly(if (j % 2 == 0) c else light(WALL, 0.05f), x - w + j * w / 3f, by, x, by - h, x - w + (j + 1) * w / 3f, by)
                    poly(FRAME, x - w * 0.24f, by, x, by - h * 0.62f, x + w * 0.24f, by); poly(light(c, 0.15f), x - w * 0.24f, by, x, by - h * 0.62f, x - w * 0.36f, by - h * 0.1f)
                    line(x, by - h, x, by - h - k * 0.22f, k * 0.03f, WOOD); poly(CLOTH[(i + 1) % CLOTH.size], x, by - h - k * 0.22f, x + k * 0.2f, by - h - k * 0.16f, x, by - h - k * 0.1f)
                    for (q in listOf(-1f, 1f)) line(x + q * w, by, x + q * w * 1.18f, by + k * 0.04f, k * 0.03f, WOOD)
                }
                for (i in 0..6) { val a = i / 7f * 6.283f; oval(cx + cos(a) * k * 0.17f - k * 0.045f, by + k * 0.05f + sin(a) * k * 0.07f - k * 0.03f, k * 0.09f, k * 0.06f, shade(STONE, 0.15f)) }
                line(cx - k * 0.11f, by + k * 0.07f, cx + k * 0.09f, by, k * 0.06f, WOOD); line(cx + k * 0.11f, by + k * 0.07f, cx - k * 0.09f, by, k * 0.06f, WOOD)
            }
            Look.RUINS -> {
                // What is left of a hall: a gable with an empty arch, broken columns, ivy.
                shadow(cx, by, k * 1.05f)
                face(down(STONE, by - k * 1.2f, by), cx - k * 0.95f, by, cx - k * 0.95f, by - k * 0.95f, cx - k * 0.82f, by - k * 1.0f, cx - k * 0.72f, by - k * 1.22f, cx - k * 0.52f, by - k * 1.1f, cx - k * 0.4f, by - k * 0.78f, cx - k * 0.22f, by - k * 0.7f, cx - k * 0.14f, by - k * 0.34f, cx - k * 0.14f, by)
                poly(shade(STONE, 0.32f), cx - k * 0.14f, by, cx - k * 0.14f, by - k * 0.34f, cx, by - k * 0.28f, cx, by - k * 0.06f)
                for (r in 0..4) for (i in 0..3) if ((r * 3 + i + site.seed) % 3 != 0) round(cx - k * (0.9f - i * 0.19f - (r % 2) * 0.06f), by - k * (0.17f + r * 0.17f), k * 0.15f, k * 0.08f, k * 0.02f, if ((r + i) % 2 == 0) shade(STONE, 0.13f) else light(STONE, 0.1f))
                oval(cx - k * 0.68f, by - k * 0.82f, k * 0.28f, k * 0.3f, FRAME); rect(cx - k * 0.68f, by - k * 0.67f, k * 0.28f, k * 0.26f, FRAME)
                listOf(0.18f to 0.72f, 0.5f to 0.4f, 0.84f to 0.95f).forEach { (dx, h) -> val x = cx + k * dx; face(across(STONE, x - k * 0.09f, x + k * 0.09f), x - k * 0.09f, by, x - k * 0.09f, by - k * h, x - k * 0.02f, by - k * (h + 0.09f), x + k * 0.04f, by - k * (h - 0.03f), x + k * 0.09f, by - k * (h + 0.04f), x + k * 0.09f, by); rect(x - k * 0.13f, by - k * 0.08f, k * 0.26f, k * 0.09f, shade(STONE, 0.12f)); line(x - k * 0.02f, by - k * 0.1f, x - k * 0.02f, by - k * (h - 0.04f), k * 0.014f, shade(STONE, 0.25f)) }
                face(across(shade(STONE, 0.06f), cx + k * 0.24f, cx + k * 0.7f), cx + k * 0.24f, by + k * 0.14f, cx + k * 0.24f, by, cx + k * 0.7f, by + k * 0.05f, cx + k * 0.7f, by + k * 0.18f)
                for (i in 0..12) dot(cx - k * (0.93f - (i % 4) * 0.045f), by - k * (0.04f + i * 0.07f), k * 0.055f, if (i % 2 == 0) land.leaf else land.leafLight)
                for (i in 0..5) dot(cx - k * 0.5f + i * k * 0.22f, by + k * (0.05f + (i % 2) * 0.05f), k * 0.05f, shade(STONE, 0.2f))
            }
            Look.FIELD -> {
                // Rows of grain or greens behind a fence, a stack of hay beside them.
                val crop = listOf(Color(0xFFE0B94F), Color(0xFF7FA84A), Color(0xFFB98BC4))[Math.floorMod(site.seed, if (land.flowers) 3 else 1)]
                poly(shade(EARTH, 0.12f), cx - k * 1.15f, by, cx - k * 0.85f, by - k * 1.05f, cx + k * 1.15f, by - k * 1.05f, cx + k * 1.0f, by)
                for (row in 0..6) { val f = row / 6f; val y = by - k * (0.98f - f * 0.88f); val x0 = cx - k * (0.84f + f * 0.27f); val x1 = cx + k * (1.12f - f * 0.13f); var x = x0
                    while (x < x1) { val n = ((x - x0) / (k * 0.06f)).toInt(); val lean = k * 0.03f * ((n * 7 + row) % 3 - 1); line(x, y, x + lean, y - k * 0.09f, k * 0.022f, shade(crop, 0.22f)); oval(x + lean - k * 0.024f, y - k * 0.15f, k * 0.048f, k * 0.085f, if ((n + row) % 3 == 0) light(crop, 0.25f) else crop); x += k * 0.062f } }
                for (i in 0..8) { val x = cx - k * 1.18f + i * k * 0.275f; line(x, by + k * 0.06f, x, by - k * 0.16f, k * 0.04f, WOOD) }
                line(cx - k * 1.18f, by - k * 0.08f, cx + k * 1.02f, by - k * 0.08f, k * 0.03f, light(WOOD, 0.1f))
            }
            Look.WINDMILL -> {
                shadow(cx, by, k * 0.55f)
                face(across(WALL, cx - k * 0.4f, cx + k * 0.4f), cx - k * 0.4f, by, cx - k * 0.25f, by - k * 1.35f, cx + k * 0.25f, by - k * 1.35f, cx + k * 0.4f, by)
                rect(cx - k * 0.4f, by - k * 0.09f, k * 0.8f, k * 0.09f, shade(STONE, 0.2f))
                rect(cx - k * 0.42f, by - k * 0.62f, k * 0.84f, k * 0.06f, WOOD); for (i in 0..5) line(cx - k * 0.4f + i * k * 0.16f, by - k * 0.62f, cx - k * 0.4f + i * k * 0.16f, by - k * 0.76f, k * 0.025f, WOOD); line(cx - k * 0.42f, by - k * 0.76f, cx + k * 0.42f, by - k * 0.76f, k * 0.025f, WOOD)
                roof(cx, by - k * 1.78f, k * 0.66f, k * 0.46f, roof); window(cx - k * 0.07f, by - k * 1.08f, k * 0.14f, k * 0.17f, lit); door(cx - k * 0.1f, by - k * 0.38f, k * 0.2f, k * 0.38f)
                oval(cx + k * 0.48f, by - k * 0.22f, k * 0.4f, k * 0.28f, THATCH)
            }
            Look.CRATER -> {
                // The rim is thrown-up earth, the bowl glows, crystals have grown out of it.
                oval(cx - k * 1.08f, by - k * 0.72f, k * 2.16f, k * 0.98f, shade(EARTH, 0.22f)); oval(cx - k * 0.98f, by - k * 0.68f, k * 1.96f, k * 0.82f, light(EARTH, 0.05f))
                oval(cx - k * 0.84f, by - k * 0.6f, k * 1.68f, k * 0.66f, shade(EARTH, 0.55f)); oval(cx - k * 0.66f, by - k * 0.46f, k * 1.32f, k * 0.48f, Color(0xFF3F7A45)); oval(cx - k * 0.42f, by - k * 0.38f, k * 0.84f, k * 0.3f, Color(0xFF8CF06A))
                for ((dx, dy, h) in listOf(Triple(-0.5f, -0.22f, 0.5f), Triple(-0.28f, -0.3f, 0.75f), Triple(0.1f, -0.34f, 0.95f), Triple(0.36f, -0.24f, 0.6f), Triple(0.62f, -0.16f, 0.36f), Triple(-0.08f, -0.08f, 0.4f))) {
                    val x = cx + k * dx; val y = by + k * dy; val w = k * h * 0.16f; val gem = Color(0xFF7FE0A0)
                    poly(gem, x - w, y, x - w * 0.8f, y - k * h * 0.7f, x, y - k * h, x + w * 0.1f, y); poly(shade(gem, 0.32f), x + w * 0.1f, y, x, y - k * h, x + w, y - k * h * 0.66f, x + w, y); line(x - w * 0.5f, y - k * h * 0.12f, x - w * 0.45f, y - k * h * 0.66f, k * 0.02f, light(gem, 0.6f))
                }
                for (i in 0..7) { val a = i / 8f * 6.283f; dot(cx + cos(a) * k * 1.0f, by - k * 0.24f + sin(a) * k * 0.42f, k * (0.05f + (i % 3) * 0.02f), shade(STONE, 0.25f)) }
            }
            Look.BUNKER -> {
                // Concrete grown into the hill: a round steel door, a vent, a mast, warning stripes.
                shadow(cx, by, k * 1.1f)
                poly(shade(land.leaf, 0.05f), cx - k * 1.1f, by, cx - k * 0.95f, by - k * 0.42f, cx - k * 0.6f, by - k * 0.78f, cx, by - k * 0.92f, cx + k * 0.6f, by - k * 0.78f, cx + k * 0.95f, by - k * 0.42f, cx + k * 1.1f, by)
                for (i in 0..8) dot(cx - k * 0.8f + i * k * 0.2f, by - k * (0.52f + sin(i / 8f * 3.14f) * 0.36f), k * 0.09f, if (i % 2 == 0) land.leafLight else land.leaf)
                face(down(CONCRETE, by - k * 0.68f, by), cx - k * 0.78f, by, cx - k * 0.62f, by - k * 0.62f, cx + k * 0.62f, by - k * 0.62f, cx + k * 0.78f, by); rect(cx - k * 0.68f, by - k * 0.7f, k * 1.36f, k * 0.1f, light(CONCRETE, 0.12f)); line(cx - k * 0.68f, by - k * 0.6f, cx + k * 0.68f, by - k * 0.6f, k * 0.025f, shade(CONCRETE, 0.35f))
                dot(cx, by - k * 0.27f, k * 0.31f, shade(CONCRETE, 0.4f)); dot(cx, by - k * 0.27f, k * 0.26f, Color(0xFF6F7F86)); dot(cx, by - k * 0.27f, k * 0.17f, Color(0xFF55646B)); for (i in 0..7) { val a = i / 8f * 6.283f; dot(cx + cos(a) * k * 0.215f, by - k * 0.27f + sin(a) * k * 0.215f, k * 0.022f, shade(CONCRETE, 0.5f)) }
                for (i in 0..1) line(cx + (if (i == 0) -k * 0.1f else 0f), by - k * (if (i == 0) 0.27f else 0.37f), cx + (if (i == 0) k * 0.1f else 0f), by - k * (if (i == 0) 0.27f else 0.17f), k * 0.035f, light(CONCRETE, 0.2f))
                for (side in listOf(-1f, 1f)) for (i in 0..3) rect(cx + side * k * 0.52f - k * 0.07f, by - k * (0.12f + i * 0.1f), k * 0.14f, k * 0.05f, if (i % 2 == 0) Color(0xFFE0B23C) else FRAME)
                rect(cx - k * 0.46f, by - k * 1.02f, k * 0.12f, k * 0.32f, shade(CONCRETE, 0.25f)); oval(cx - k * 0.5f, by - k * 1.06f, k * 0.2f, k * 0.1f, shade(CONCRETE, 0.1f)); line(cx + k * 0.4f, by - k * 0.7f, cx + k * 0.4f, by - k * 1.4f, k * 0.025f, FRAME); line(cx + k * 0.28f, by - k * 1.25f, cx + k * 0.52f, by - k * 1.25f, k * 0.02f, FRAME); dot(cx + k * 0.4f, by - k * 1.4f, k * 0.035f, CLOTH[0]); dot(cx, by - k * 0.62f, k * 0.045f, GLOW)
            }
        }
        // Lantern light around anything with windows once it gets dark.
        if (t > 0.15f && lit && site.look !in setOf(Look.GROVE, Look.WATERSIDE, Look.GARDEN, Look.LOT, Look.RUINS, Look.CRATER, Look.FIELD)) {
            val o = Offset(cx, by - k * 0.4f); val g = glowOf(site.seed)
            d.drawCircle(Brush.radialGradient(listOf(g.copy(alpha = 0.3f * t), g.copy(alpha = 0.1f * t), Color.Transparent), o, k * 1.7f), k * 1.7f, o)
            d.drawOval(Brush.radialGradient(listOf(g.copy(alpha = 0.34f * t), Color.Transparent), Offset(cx, by + k * 0.1f), k * 0.9f), Offset(cx - k * 0.9f, by - k * 0.2f), Size(k * 1.8f, k * 0.6f))   // on the ground
        }
    }

    /** Where the smoke leaves a model, in house sizes from its foot; null where there is no chimney. */
    private fun chimney(site: Site): Offset? = when (site.look) {
        Look.COTTAGE -> stack(1.0f, 1.0f, 1)
        Look.STONE -> stack(0.95f, 1.18f, 2)
        Look.MANOR -> stack(1.25f, 1.25f, 2) + Offset(-0.2f, 0f)
        Look.SHOP -> stack(1.05f, 0.95f, 1)
        Look.INN -> stack(1.45f, 1.15f, 2)
        Look.BARN -> stack(1.3f, 1.0f, 1)
        else -> null
    }?.let { if (site.flip) Offset(-it.x, it.y) else it }

    private fun puffs(x: Float, y: Float, k: Float, clock: Float, seed: Int, color: Color, rise: Float = 1f) {
        for (i in 0..4) {
            val p = (clock * 0.16f + i / 5f + Math.floorMod(seed, 97) / 97f) % 1f
            d.drawCircle(color.copy(alpha = (1f - p) * 0.42f * (1f - t * 0.4f)), k * (0.07f + p * 0.13f), Offset(x + k * (p * 0.3f + sin(p * 5f + i) * 0.05f), y - k * p * 0.95f * rise))
        }
    }

    /** What moves on a model: smoke, glitter, a flag, a fire. */
    fun life(site: Site, cx: Float, by: Float, clock: Float) {
        val k = s * site.scale
        if (site.lit) chimney(site)?.let { puffs(cx + k * it.x, by + k * it.y, k, clock, site.seed, Color.White) }
        when (site.look) {
            Look.FOUNTAIN -> for (i in 0..3) {
                val a = clock * 1.4f + i * 1.57f
                d.drawCircle(Color.White.copy(alpha = 0.6f * (1f - t * 0.5f)), k * 0.03f, Offset(cx + cos(a) * k * 0.26f, by - k * 0.36f + sin(a) * k * 0.1f))
            }
            Look.MANOR -> {   // your flag in the wind
                val x = cx + k * 0.66f; val y = by - k * 2.26f; val wave = sin(clock * 3f) * k * 0.05f
                d.drawPath(Path().apply { moveTo(x, y); lineTo(x + k * 0.36f, y + k * 0.08f + wave); lineTo(x, y + k * 0.2f); close() }, c(CLOTH[0]))
            }
            Look.WINDMILL -> {   // four sails, turning
                val o = Offset(cx, by - k * 1.38f)
                for (i in 0..3) {
                    val a = clock * 0.5f + i * 1.5708f; val dx = cos(a); val dy = sin(a); val nx = -dy * k * 0.17f; val ny = dx * k * 0.17f
                    d.drawPath(path(o.x + dx * k * 0.16f, o.y + dy * k * 0.16f, o.x + dx * k * 0.92f, o.y + dy * k * 0.92f, o.x + dx * k * 0.92f + nx, o.y + dy * k * 0.92f + ny, o.x + dx * k * 0.16f + nx, o.y + dy * k * 0.16f + ny), c(Color(0xFFEFE4CB)))
                    for (j in 1..4) { val q = k * (0.16f + j * 0.17f); d.drawLine(c(WOOD), Offset(o.x + dx * q, o.y + dy * q), Offset(o.x + dx * q + nx, o.y + dy * q + ny), k * 0.015f) }
                    d.drawLine(c(WOOD), o, Offset(o.x + dx * k * 0.95f, o.y + dy * k * 0.95f), k * 0.04f, StrokeCap.Round)
                }
                d.drawCircle(c(FRAME), k * 0.06f, o)
            }
            Look.GATE -> for (dx in listOf(-0.5f, 0.5f)) {   // pennants on the towers
                val x = cx + k * dx; val y = by - k * 1.86f; val wave = sin(clock * 3f + dx * 4f) * k * 0.05f
                d.drawLine(c(FRAME), Offset(x, by - k * 1.68f), Offset(x, y), k * 0.025f); d.drawPath(path(x, y, x + k * 0.3f, y + k * 0.07f + wave, x, y + k * 0.15f), c(CLOTH[0]))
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

/** Velthar's own way of travelling: a hull under a striped balloon, brass and canvas. Its shadow runs over the roofs below it. */
private fun Pen.airship(x: Float, y: Float, k: Float, clock: Float) {
    val red = Color(0xFFB5533C); val brass = Color(0xFFC9A44C)
    d.drawOval(Color.Black.copy(alpha = 0.13f * (1f - t * 0.5f)), Offset(x - k * 0.7f + k * 0.8f, y + k * 2.3f), Size(k * 1.9f, k * 0.42f))
    for (i in listOf(-0.5f, -0.18f, 0.18f, 0.5f)) line(x + i * k, y + k * 0.25f, x + i * k * 0.7f, y + k * 0.78f, k * 0.02f, FRAME)
    d.drawPath(Path().apply { moveTo(x - k * 1.0f, y); cubicTo(x - k * 0.8f, y - k * 0.56f, x + k * 0.7f, y - k * 0.56f, x + k * 1.1f, y); cubicTo(x + k * 0.7f, y + k * 0.5f, x - k * 0.8f, y + k * 0.5f, x - k * 1.0f, y); close() }, down(Color(0xFFEBDDBB), y - k * 0.5f, y + k * 0.45f))
    for (i in -1..1) d.drawPath(Path().apply { val m = x + i * k * 0.52f; moveTo(m - k * 0.11f, y - k * 0.4f); quadraticTo(m + k * 0.02f, y, m - k * 0.11f, y + k * 0.36f); lineTo(m + k * 0.11f, y + k * 0.36f); quadraticTo(m + k * 0.24f, y, m + k * 0.11f, y - k * 0.4f); close() }, down(red, y - k * 0.4f, y + k * 0.4f))
    poly(red, x - k * 0.95f, y - k * 0.04f, x - k * 1.36f, y - k * 0.36f, x - k * 1.24f, y, x - k * 1.36f, y + k * 0.3f, x - k * 0.95f, y + k * 0.08f)
    d.drawPath(Path().apply { moveTo(x - k * 0.5f, y + k * 0.7f); lineTo(x + k * 0.62f, y + k * 0.7f); quadraticTo(x + k * 0.5f, y + k * 1.0f, x + k * 0.2f, y + k * 1.0f); lineTo(x - k * 0.3f, y + k * 1.0f); close() }, down(WOOD, y + k * 0.7f, y + k))
    line(x - k * 0.5f, y + k * 0.7f, x + k * 0.62f, y + k * 0.7f, k * 0.05f, brass)
    for (i in 0..3) d.drawCircle(lerp(PANE, GLOW, 0.3f + t * 0.7f), k * 0.045f, Offset(x - k * 0.2f + i * k * 0.18f, y + k * 0.84f))
    val f = sin(clock * 16f) * k * 0.2f; line(x - k * 0.56f, y + k * 0.84f - f, x - k * 0.56f, y + k * 0.84f + f, k * 0.05f, brass)
    if (t > 0.3f) { val o = Offset(x, y + k * 0.8f); d.drawCircle(Brush.radialGradient(listOf(GLOW.copy(alpha = 0.3f * t), Color.Transparent), o, k * 1.2f), k * 1.2f, o) }
}

/** Someone passing by, too small for a face: a cloak, a hood, a basket or a lantern. */
private fun Pen.folk(o: Offset, k: Float, i: Int, clock: Float, lantern: Boolean) {
    val step = sin(clock * 7f + i); val y = o.y - abs(step) * k * 0.05f; val cloak = shade(ROOFS[Math.floorMod(i * 5, ROOFS.size)], 0.12f); val x = o.x
    d.drawOval(Color.Black.copy(alpha = 0.18f), Offset(x - k * 0.22f, o.y - k * 0.06f), Size(k * 0.62f, k * 0.14f))
    line(x - k * 0.07f, y - k * 0.14f, x - k * 0.07f + step * k * 0.06f, o.y, k * 0.07f, FRAME); line(x + k * 0.07f, y - k * 0.14f, x + k * 0.07f - step * k * 0.06f, o.y, k * 0.07f, FRAME)
    face(across(cloak, x - k * 0.24f, x + k * 0.24f), x - k * 0.1f, y - k * 0.68f, x + k * 0.1f, y - k * 0.68f, x + k * 0.23f, y - k * 0.1f, x - k * 0.23f, y - k * 0.1f)
    dot(x, y - k * 0.78f, k * 0.15f, if (i % 3 == 0) shade(cloak, 0.2f) else WOOD); dot(x, y - k * 0.76f, k * 0.105f, Color(0xFFE3B78F))
    if (i % 3 == 1) oval(x - k * 0.24f, y - k * 0.96f + k * 0.08f, k * 0.48f, k * 0.12f, THATCH)
    if (lantern) { val g = Offset(x + k * 0.3f, y - k * 0.36f); d.drawCircle(Brush.radialGradient(listOf(GLOW.copy(alpha = 0.5f), Color.Transparent), g, k * 1.3f), k * 1.3f, g); d.drawCircle(GLOW, k * 0.06f, g) }
    else if (i % 3 == 0) oval(x + k * 0.16f, y - k * 0.36f, k * 0.2f, k * 0.14f, THATCH)
}

/** What one can walk across. */
private val OPEN = setOf(Look.FOUNTAIN, Look.STALLS, Look.GROVE, Look.WELL, Look.LOT, Look.TENTS, Look.CRATER, Look.GATE, Look.FIELD, Look.GARDEN, Look.WATERSIDE)

private class Slot(val f: Figure, val x: Dp, val y: Dp, val below: Boolean)   // below: there is room for the speech bubble under the feet

/** Distance from a point to the line between two others, and the nearest point on it. */
internal fun toSegment(p: Offset, a: Offset, b: Offset): Pair<Float, Offset> {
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
    walker: Walker? = null,   // you, on your own feet: tap and go; without one, tapping is immediate
    longest: Float = 2.4f,    // no walk takes longer than this many seconds
    greet: Boolean = false,   // a person answers once you have reached them, not from afar
    walls: Rect? = null,   // Velthar: its walls as parts of the map; inside them paving, and room for a crowd in front of every place
) {
    val city = walls != null
    val cs = MaterialTheme.colorScheme
    val t = rememberNight()
    val head = (if (compact) 20.dp else 26.dp) * scale
    val lot = (if (compact) 24.dp else 34.dp) * scale
    val land = remember(world) { landOf(world) }
    // The town breathes: smoke, water, fireflies. Twenty pictures a second are plenty and easy on the battery.
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { while (true) { delay(50); clock.floatValue += 0.05f } }
    val shape = MaterialTheme.shapes.large
    BoxWithConstraints(if (framed) modifier.clip(shape).border(1.dp, cs.outlineVariant, shape) else modifier) {
        val w = maxWidth; val h = maxHeight
        // What stands still is painted once, away from the screen, and kept as a picture; only what moves is painted again.
        val margin = if (framed) 0.dp else 220.dp
        val order = PictureOrder(sites, roads, w, h, margin, lot, world, (t * 16).toInt() / 16f, walls, LocalDensity.current)
        val picture = rememberPicture(order)
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            // Without a frame the land runs on past the edge, so the camera may look a little beyond the town.
            val past = if (framed) 0f else 420.dp.toPx()
            drawRect(Brush.verticalGradient(listOf(dusk(land.far, t), dusk(land.near, t)), 0f, size.height), Offset(-past, -past), Size(size.width + past * 2, size.height + past * 2))
            picture?.let { val m = margin.roundToPx(); drawImage(it, dstOffset = IntOffset(0, -m), dstSize = IntSize(size.width.toInt(), size.height.toInt() + 2 * m), filterQuality = FilterQuality.Medium) }
        }
        val tw = w.value; val th = h.value
        val ways = remember(roads, w, h) { roads.map { (a, b) -> Offset(a.x * tw, a.y * th) to Offset(b.x * tw, b.y * th) } }
        val doorOf = { site: Site -> Offset(site.x * tw - lot.value * site.scale * (if (site.look.wide) 1.5f else 1.0f), site.y * th + lot.value * 0.75f) }
        if (walker != null) {
            if (walker.at == null) (sites.firstOrNull { it.id == "me" } ?: sites.firstOrNull { it.id == "gate" } ?: sites.firstOrNull())?.let { walker.at = doorOf(it) }
            val river = sites.firstOrNull { it.id == "river" }?.let { it.x * tw + lot.value * 1.1f }
            LaunchedEffect(walker, walker.moving, sites) {
                var last = 0L
                while (walker.moving) withFrameNanos { now ->
                    val dt = if (last == 0L) 0.016f else ((now - last) / 1e9f).coerceIn(0f, 0.05f); last = now
                    walker.step(dt, { o -> (river != null && o.x > river) || sites.any { val k = lot.value * it.scale; it.look !in OPEN && abs(o.x - it.x * tw) < k * (if (it.look.wide) 0.85f else 0.55f) && o.y - it.y * th in -k * 0.7f..k * 0.12f } },
                        { o -> Offset(o.x.coerceIn(12f, tw - 12f), o.y.coerceIn(lot.value, th - 8f)) })
                    if (walker.stick == Offset.Zero && walker.goal == null && walker.idle) walker.moving = false
                }
            }
            // Tap the ground: go there.
            Box(Modifier.fillMaxSize().pointerInput(walker, ways) { detectTapGestures { p -> walker.go(Offset(p.x.toDp().value, p.y.toDp().value), ways, longest = longest) } })
        }
        val enter: ((Site) -> Unit)? = onSite?.let { on -> { site -> if (walker == null || walker.goal == site.id) { walker?.stop(); on(site) } else walker.go(doorOf(site), ways, site.id, longest) { on(site) } } }
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val s = lot.toPx(); val c = clock.floatValue
            val pen = Pen(this, s, t, land)
            sites.forEach { pen.life(it, it.x * size.width, it.y * size.height, c) }
            if (!compact) for (i in 0..2) {   // the shadows of clouds drift over the roofs
                val x = ((c * 0.008f + i * 0.37f) % 1.5f - 0.25f) * size.width; val o = Offset(x, size.height * (0.2f + i * 0.31f)); val r = s * (4.2f + i)
                drawOval(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.13f * (1f - t * 0.6f)), Color.Transparent), o, r), Offset(o.x - r, o.y - r * 0.5f), Size(r * 2, r))
            }
            // People on their errands, and at night a watchman with a lantern: they belong to nobody and want nothing.
            if (!compact && roads.isNotEmpty()) for (i in 0 until (if (t > 0.6f) 3 else min(9, roads.size))) {
                val (a, b) = roads[(i * 5 + 1) % roads.size]; val from = Offset(a.x * size.width, a.y * size.height); val to = Offset(b.x * size.width, b.y * size.height)
                val len = (to - from).getDistance().coerceAtLeast(1f); val q = (c * s * (0.2f + i % 3 * 0.05f) / len + i * 0.37f) % 2f; val f = if (q < 1f) q else 2f - q
                val side = (if (q < 1f) 1f else -1f) * s * 0.13f; val n = Offset(-(to.y - from.y), to.x - from.x) / len
                pen.folk(from + (to - from) * f + n * side, s * (0.4f + i % 2 * 0.03f), i + world.length, c, t > 0.6f)
            }
            if (land.airships && !framed) pen.airship(((c * 0.007f + 0.55f) % 1.5f - 0.25f) * size.width, size.height * 0.2f + sin(c * 0.5f) * s * 0.12f, s * 1.15f, c)
            if (t < 0.5f) for (i in 0..5) {   // birds cross the town by day
                val x = ((c * 0.018f + (i / 3) * 0.47f) % 1.2f - 0.1f) * size.width - (i % 3) * s * 0.45f; val y = size.height * (0.16f + (i / 3) * 0.33f) + sin(c * 0.8f + i) * s * 0.2f + (i % 3) * s * 0.24f
                val flap = sin(c * 7f + i) * s * 0.07f
                drawLine(Color(0xFF3A3A3A).copy(alpha = 0.6f), Offset(x - s * 0.14f, y - flap), Offset(x, y), s * 0.035f, StrokeCap.Round); drawLine(Color(0xFF3A3A3A).copy(alpha = 0.6f), Offset(x, y), Offset(x + s * 0.14f, y - flap), s * 0.035f, StrokeCap.Round)
            } else for (i in 0 until 26) {    // fireflies at night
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
                .then(if (enter != null) Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = site.name) { enter(site) } else Modifier)) {
                if (site.name.isNotBlank() && (!compact || here > 0)) Text(site.sign, Modifier.align(Alignment.BottomCenter).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.42f)).padding(horizontal = 5.dp),
                    style = MaterialTheme.typography.labelSmall, color = OnImage, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = if (' ' in site.sign) 2 else 1, softWrap = ' ' in site.sign,   // one long name gets smaller instead of breaking apart
                    autoSize = if (' ' in site.sign) null else androidx.compose.foundation.text.TextAutoSize.StepBased(7.sp, MaterialTheme.typography.labelSmall.fontSize, 0.5.sp), overflow = TextOverflow.Ellipsis)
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
                    val here = figures.filter { it.place == site.id && (walker == null || it.kind != Figure.Kind.ME) }.sortedBy { it.kind.ordinal }.take(perRow * crowdRows(city))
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
                }, picked == s.f.id) {
                    if (walker == null || s.f.kind == Figure.Kind.ME) onFigure(s.f)
                    else { val to = Offset(s.x.value - head.value * 1.1f, s.y.value + head.value * 1.5f); if (greet) walker.go(to, ways, s.f.id, longest) { onFigure(s.f) } else { onFigure(s.f); walker.go(to, ways, s.f.id, longest) } }
                }
        } }
        // You, wherever you have walked to.
        val me = figures.firstOrNull { it.kind == Figure.Kind.ME }
        if (walker != null && me != null) Figurine(me, head * 1.08f, Modifier.offset { val o = walker.at ?: Offset.Zero; IntOffset((o.x.dp - head * 0.65f).roundToPx(), (o.y.dp - head * 1.75f).roundToPx()) }.zIndex(2f)
            .graphicsLayer {
                val c = clock.floatValue
                transformOrigin = TransformOrigin(0.5f, 1f)
                if (walker.moving) { val o = walker.at ?: Offset.Zero; val f = (o.x + o.y) * 0.11f; translationY = -abs(sin(f)) * 4.dp.toPx(); rotationZ = sin(f) * 4f + (if (walker.left) -3f else 3f) } else { translationY = sin(c * 1.4f) * 0.6.dp.toPx() }
            }, true) { onFigure(me) }
        // Your companion, a step behind you, and what they say above both of you.
        val mate = figures.firstOrNull { it.place == WITH_ME }
        if (walker != null && mate != null) {
            Figurine(mate, head * 0.98f, Modifier.offset { val o = walker.at ?: Offset.Zero; IntOffset((o.x.dp + head * (if (walker.left) 0.35f else -1.6f)).roundToPx(), (o.y.dp - head * 1.7f).roundToPx()) }.zIndex(1.9f)
                .graphicsLayer {
                    val c = clock.floatValue; transformOrigin = TransformOrigin(0.5f, 1f)
                    if (walker.moving) { val o = walker.at ?: Offset.Zero; val f = (o.x + o.y) * 0.11f + 1.3f; translationY = -abs(sin(f)) * 4.dp.toPx(); rotationZ = sin(f) * 4f + (if (walker.left) -3f else 3f) } else translationY = sin(c * 1.4f + 1f) * 0.6.dp.toPx()
                }) { onFigure(mate) }
            if (!mate.says.isNullOrBlank()) Box(Modifier.offset { val o = walker.at ?: Offset.Zero; IntOffset((o.x.dp - 110.dp).coerceIn(4.dp, (w - 224.dp).coerceAtLeast(4.dp)).roundToPx(), (o.y.dp - head * 1.95f).roundToPx()) }.width(220.dp).height(0.dp).zIndex(3f), contentAlignment = Alignment.BottomCenter) {
                Surface(Modifier.wrapContentHeight(Alignment.Bottom, unbounded = true), shape = RoundedCornerShape(12.dp), color = cs.surface, shadowElevation = 3.dp) {
                    Text(mate.says, Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium, maxLines = 4, overflow = TextOverflow.Ellipsis) }
            }
        }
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

/** Everything a town picture depends on; equal orders give the same picture. */
internal data class PictureOrder(
    val sites: List<Site>, val roads: List<Pair<Offset, Offset>>, val w: Dp, val h: Dp, val margin: Dp, val lot: Dp,
    val world: String, val t: Float, val walls: Rect?, val density: androidx.compose.ui.unit.Density,
)

/** Screenshot tests want the picture at once instead of a moment later. */
internal var paintInline = false
private val houses = setOf(Look.COTTAGE, Look.STONE, Look.HUT, Look.LOT)

/** The last few towns, so that stepping out of a house shows the street at once. */
private object Pictures {
    private val kept = object : LinkedHashMap<PictureOrder, androidx.compose.ui.graphics.ImageBitmap>(4, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<PictureOrder, androidx.compose.ui.graphics.ImageBitmap>) = size > 2
    }
    @Synchronized operator fun get(o: PictureOrder) = kept[o]
    @Synchronized operator fun set(o: PictureOrder, p: androidx.compose.ui.graphics.ImageBitmap) { kept[o] = p }
}

/** The painted town for [order]: painted off the main thread; until it is ready the last one (or only the ground) shows. */
@Composable
internal fun rememberPicture(order: PictureOrder): androidx.compose.ui.graphics.ImageBitmap? {
    if (paintInline) return remember(order) { paintTown(order) }
    var shown by remember(order.world, order.w, order.h) { mutableStateOf(Pictures[order]) }
    LaunchedEffect(order) {
        shown = Pictures[order] ?: kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { paintTown(order)?.also { Pictures[order] = it } } ?: shown
    }
    return shown
}

private const val PIXELS = 7_000_000f   // 28 MB: sharp on a phone, bearable for an old one
private const val SIDE = 4096f          // the largest texture every graphics chip takes

private fun paintTown(o: PictureOrder): androidx.compose.ui.graphics.ImageBitmap? {
    val dp = o.density.density
    val w = o.w.value * dp; val h = o.h.value * dp; val margin = o.margin.value * dp; val all = h + margin * 2
    if (w < 1f || h < 1f) return null
    var q = min(1f, kotlin.math.sqrt(PIXELS / (w * all))); q = min(q, SIDE / maxOf(w, all))
    repeat(3) {
        try {
            val bitmap = androidx.compose.ui.graphics.ImageBitmap((w * q).toInt().coerceAtLeast(1), (all * q).toInt().coerceAtLeast(1))
            androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(o.density, androidx.compose.ui.unit.LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(bitmap), Size(bitmap.width.toFloat(), bitmap.height.toFloat())) {
                withTransform({ scale(q, q, Offset.Zero); translate(0f, margin) }) { paintLand(o, Size(w, h), margin) }
            }
            return bitmap
        } catch (_: OutOfMemoryError) { q *= 0.6f }
    }
    return null
}

private fun DrawScope.paintLand(o: PictureOrder, full: Size, margin: Float) {
    val sites = o.sites; val roads = o.roads; val walls = o.walls; val t = o.t; val world = o.world; val city = walls != null
    val land = landOf(world)
    val s = o.lot.value * o.density.density
    drawRect(Brush.verticalGradient(listOf(dusk(land.far, t), dusk(land.near, t)), 0f, full.height), Offset(0f, -margin), Size(full.width, full.height + margin * 2))
    val pen = Pen(this, s, t, land)
    val px = { o: Offset -> Offset(o.x * full.width, o.y * full.height) }
    val rnd = kotlin.random.Random(world.hashCode())
    val room = full.width * full.height / (s * s)                                   // how many houses would fit
    repeat((room / 6f).toInt().coerceAtMost(120)) { i ->                             // the ground is not one colour: soft light and dark meadows
        val o = Offset(rnd.nextFloat() * full.width, rnd.nextFloat() * full.height); val r = s * (1.4f + rnd.nextFloat() * 2.6f)
        val col = when (i % 3) { 0 -> pen.c(land.leafLight).copy(alpha = 0.26f); 1 -> pen.c(land.leaf).copy(alpha = 0.18f); else -> Color.White.copy(alpha = 0.07f * (1f - t)) }
        withTransform({ scale(1f, 0.5f, o) }) { drawCircle(Brush.radialGradient(listOf(col, Color.Transparent), o, r), r, o) }
    }
    // The city: paved inside its walls, the gate in the south wall.
    val inner = walls?.let { Rect(full.width * it.left, full.height * it.top, full.width * it.right, full.height * it.bottom) } ?: Rect.Zero
    if (city) {
        drawRect(pen.c(land.pave), inner.topLeft, inner.size)
        repeat((room * 1.2f).toInt().coerceAtMost(2600)) {
            val x = inner.left + rnd.nextFloat() * inner.width; val y = inner.top + rnd.nextFloat() * inner.height
            pen.oval(x, y, s * 0.16f, s * 0.08f, shade(land.pave, if (it % 3 == 0) 0.12f else 0.06f))
        }
        // Every district has a square in front of it, where its crowd stands.
        sites.filter { it.name.isNotBlank() && it.look != Look.GATE && it.look != Look.FOUNTAIN && it.look != Look.STALLS }.forEach { pen.plaza(it.x * full.width, it.y * full.height + s * 0.5f, s * (if (it.look.wide) 1.75f else 1.4f), s * 0.8f, it.seed) }
    }
    repeat((room * 1.6f).toInt().coerceAtMost(1800)) {                                // tufts of grass
        val x = rnd.nextFloat() * full.width; val y = rnd.nextFloat() * full.height
        if (city && inner.contains(Offset(x, y))) return@repeat
        pen.line(x, y, x + s * 0.05f, y - s * 0.11f, s * 0.03f, land.tuft); pen.line(x + s * 0.09f, y, x + s * 0.07f, y - s * 0.13f, s * 0.03f, land.tuft)
    }
    // The river runs past the riverbank and out of the picture.
    sites.firstOrNull { it.id == "river" }?.let { r ->
        val x = r.x * full.width + s * 2.4f
        val p = Path().apply {
            moveTo(x + s * 0.8f, -s); cubicTo(x - s * 1.4f, full.height * 0.25f, x + s * 1.6f, full.height * 0.45f, x, full.height * 0.66f)
            cubicTo(x - s * 1.2f, full.height * 0.82f, x + s * 0.6f, full.height * 0.94f, x + s * 0.3f, full.height + s)
        }
        val sand = lerp(land.path, land.edge, 0.4f)
        for ((wide, col) in listOf(2.75f to pen.c(shade(land.far, 0.16f)), 2.55f to pen.c(sand), 2.22f to pen.c(light(WATER, 0.5f)), 2.1f to pen.c(WATER), 1.6f to pen.c(shade(WATER, 0.1f)), 1.0f to pen.c(shade(WATER, 0.2f)))) drawPath(p, col, style = Stroke(s * wide))
        val measure = androidx.compose.ui.graphics.PathMeasure().apply { setPath(p, false) }
        repeat((measure.length / (s * 0.35f)).toInt()) { i ->                         // ripples run with the current, stones and reeds line the banks
            val at = measure.length * i / (measure.length / (s * 0.35f)); val o = measure.getPosition(at); val dx = (rnd.nextFloat() - 0.5f) * s * 1.7f
            drawLine(pen.c(WATER_LIGHT).copy(alpha = 0.5f), o + Offset(dx, 0f), o + Offset(dx + s * 0.05f, s * (0.12f + rnd.nextFloat() * 0.16f)), s * 0.025f, StrokeCap.Round)
            if (i % 3 == 0) { val side = if (rnd.nextBoolean()) 1f else -1f; pen.oval(o.x + side * s * 1.2f - s * 0.08f, o.y, s * (0.12f + rnd.nextFloat() * 0.12f), s * 0.09f, STONE) }
        }
    }
    // Paths: a darker edge under a lighter middle; a footpath from every house to the nearest one.
    val lines = roads.map { (a, b) -> px(a) to px(b) }
    val doors = sites.filter { it.look in houses && !(city && it.name.isBlank()) }.mapNotNull { site ->
        val from = Offset(site.x * full.width, site.y * full.height)
        lines.map { (a, b) -> toSegment(from, a, b) }.minByOrNull { it.first }?.let { from to it.second }
    }
    // No road was ever laid with a ruler: each bends a little, the big ones are paved, the footpaths trodden.
    val bend = { a: Offset, b: Offset ->
        val v = b - a; val len = v.getDistance().coerceAtLeast(1f); val side = if (((a.x + b.y) / s).toInt() % 2 == 0) 1f else -1f
        val k = min(len * 0.06f, s * 0.42f) * side; val m = (a + b) / 2f + Offset(-v.y / len * k, v.x / len * k)
        Path().apply { moveTo(a.x, a.y); quadraticTo(m.x, m.y, b.x, b.y) } to { f: Float -> a * ((1 - f) * (1 - f)) + m * (2 * f * (1 - f)) + b * (f * f) }
    }
    val ways = lines.map { (a, b) -> bend(a, b) to (b - a) }
    for ((wide, narrow, color) in listOf(Triple(s * 0.62f, s * 0.34f, shade(land.edge, 0.12f)), Triple(s * 0.53f, s * 0.27f, land.edge), Triple(s * 0.42f, s * 0.19f, land.path))) {
        ways.forEach { (way, _) -> drawPath(way.first, pen.c(color), style = Stroke(wide, cap = StrokeCap.Round)) }
        doors.forEach { (a, b) -> drawPath(bend(a, b).first, pen.c(color), style = Stroke(narrow, cap = StrokeCap.Round)) }
    }
    ways.forEach { (way, v) ->
        val len = v.getDistance(); val n = Offset(-v.y, v.x) / len.coerceAtLeast(1f)
        repeat((len / (s * 0.13f)).toInt()) { i ->
            val o = way.second(i * s * 0.13f / len); val row = (i % 3 - 1) * s * 0.13f
            pen.oval(o.x + n.x * row - s * 0.06f, o.y + n.y * row - s * 0.032f, s * 0.13f, s * 0.066f, if (rnd.nextInt(3) == 0) light(land.path, 0.18f) else shade(land.path, 0.06f + rnd.nextFloat() * 0.08f))
        }
    }
    // Trees, bushes and flowers where nothing else is; everything from back to front so nearer things cover farther ones.
    val things = mutableListOf<Pair<Float, () -> Unit>>()
    val river = sites.firstOrNull { it.id == "river" }?.let { it.x * full.width + s * 2.4f }
    // Nothing grows on a building, on a path, in the river – or where people stand in front of a door.
    val clear = { o: Offset ->
        sites.none { val r = s * it.scale * (if (it.look.wide) 2.3f else 1.5f); val dy = o.y - it.y * full.height; abs(o.x - it.x * full.width) < r && dy > -r && dy < r + s * 1.7f } &&
            lines.none { (a, b) -> toSegment(o, a, b).first < s * 0.75f } && (river == null || o.x < river - s * 2.7f)
    }
    repeat((room / 1.5f).toInt().coerceAtMost(620)) { i ->
        val o = Offset(rnd.nextFloat() * full.width, s + rnd.nextFloat() * (full.height - s)); val kind = rnd.nextInt(10); val r = s * (0.2f + rnd.nextFloat() * 0.14f)
        // Woods stand close at the edge of the map and thin out towards the middle of town.
        val middle = 1f - maxOf(abs(o.x / full.width - 0.5f), abs(o.y / full.height - 0.5f)) * 2f
        if (clear(o) && rnd.nextFloat() > middle * 0.75f) things += o.y to {
            when {
                kind < 6 -> pen.tree(o.x, o.y, r, land.pines && i % 3 == 0)
                kind < 8 -> pen.bush(o.x, o.y, r * 0.6f)
                land.flowers -> for (f in 0..3) pen.dot(o.x + (f - 1.5f) * s * 0.12f, o.y - (f % 2) * s * 0.08f, s * 0.04f, CLOTH[(i + f) % CLOTH.size])
                else -> pen.oval(o.x - r * 0.6f, o.y - r * 0.5f, r * 1.2f, r * 0.7f, shade(STONE, 0.2f))
            }
        }
    }
    // Beyond the edge the wood simply goes on.
    for (dy in listOf(-margin, full.height)) repeat((full.width * margin / (s * s) * 0.9f).toInt()) { i ->
        val o = Offset(rnd.nextFloat() * full.width, dy + rnd.nextFloat() * margin); val r = s * (0.24f + rnd.nextFloat() * 0.16f)
        if (river == null || abs(o.x - river) > s * 2f) things += o.y to { pen.tree(o.x, o.y, r, land.pines && i % 3 == 0) }
    }
    // Lanterns along the roads.
    if (sites.size > 3) ways.forEach { (way, v) ->
        val len = v.getDistance(); val n = Offset(-v.y, v.x) / len.coerceAtLeast(1f); val count = (len / (s * 2.6f)).toInt()
        for (i in 1..count) { val side = if (i % 2 == 0) 1f else -1f; val o = way.second(i / (count + 1f)) + n * (s * 0.46f * side)
            if (sites.none { abs(o.x - it.x * full.width) < s * it.scale * 0.9f && o.y - it.y * full.height in -s..s * 1.3f }) things += o.y to { pen.lamp(o.x, o.y, i + (o.x / s).toInt()) } }
    }
    sites.forEach { site -> things += site.y * full.height to { pen.model(site, site.x * full.width, site.y * full.height) } }
    if (city) {
        pen.sideWall(inner.left, inner.top, inner.bottom); pen.sideWall(inner.right, inner.top, inner.bottom)
        things += inner.top to { pen.wall(inner.left, inner.right, inner.top) }
        val gate = sites.firstOrNull { it.look == Look.GATE }?.let { it.x * full.width }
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
    // The hour colours everything: gold while the light goes, blue moonlight afterwards.
    val whole = Size(full.width, full.height + margin * 2); val from = Offset(0f, -margin)
    val gold = 4f * t * (1f - t)
    if (gold > 0.02f) drawRect(Brush.linearGradient(listOf(Color(0xFFFFB45A).copy(alpha = 0.34f * gold), Color(0xFFE0607A).copy(alpha = 0.18f * gold)), from, Offset(full.width, full.height)), from, whole)
    else if (t < 0.02f) drawRect(Brush.linearGradient(listOf(Color(0xFFFFF0B8).copy(alpha = 0.16f), Color.Transparent), from, Offset(full.width, full.height)), from, whole)
    if (t > 0.5f) drawRect(Brush.linearGradient(listOf(Color(0xFF9FC4FF).copy(alpha = 0.13f * t), Color.Transparent), from, Offset(full.width * 0.8f, full.height * 0.8f)), from, whole)
}

/** Homespun: what people wear who are not from the story. */
private val FOLK_CLOTH = listOf(Color(0xFF8C7458), Color(0xFF6F7D5E), Color(0xFF7A6A80), Color(0xFF8A5F52), Color(0xFF5F7686), Color(0xFF9A8450))

/** Is a line of [f] being read aloud right now? */
internal fun isTalking(f: Figure): Boolean { val by = app.velthar.ai.Speech.by ?: return false
    return by == f.character?.name || app.velthar.game.Met.calls(by).any { it in app.velthar.game.Met.calls(f.name) } }

/**
 * A little figure: a cloak in the person's own colour, the portrait (or emoji, or first letter) as the head.
 * Animals lie low. The companion walking with a player is a smaller face at their side.
 */
@Composable
fun Figurine(f: Figure, head: Dp, modifier: Modifier = Modifier, picked: Boolean = false, onClick: (() -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    val me = f.kind == Figure.Kind.ME
    val talking = isTalking(f)   // whose line is being read aloud stands out, and hops a little
    val hop = if (talking) androidx.compose.animation.core.rememberInfiniteTransition(label = "talk").animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(420), androidx.compose.animation.core.RepeatMode.Reverse), label = "hop") else null
    val ring = when { picked || me || talking -> cs.primary; f.kind == Figure.Kind.FRIEND -> cs.tertiary; f.kind == Figure.Kind.FOLK -> cs.outline; else -> cs.surface }
    val fill = when (f.kind) {
        Figure.Kind.ME -> cs.primaryContainer
        Figure.Kind.FOLK -> cs.surfaceContainerHighest
        Figure.Kind.COMPANION -> cs.secondaryContainer
        else -> cs.tertiaryContainer
    }
    val own = remember(f.id) { Color.hsv(Math.floorMod(f.id.hashCode(), 360).toFloat(), 0.42f, 0.74f) }
    val cloak = when (f.kind) { Figure.Kind.ME -> cs.primary; Figure.Kind.FOLK -> FOLK_CLOTH[Math.floorMod(f.id.hashCode(), FOLK_CLOTH.size)]; else -> own }
    Box(modifier.then(if (hop != null) Modifier.graphicsLayer { translationY = -hop.value * head.toPx() * 0.07f } else Modifier).size(head * 1.2f, head * 1.62f).then(if (onClick != null) Modifier.clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, androidx.compose.material3.ripple(bounded = false, radius = head * 0.8f), onClick = onClick) else Modifier).semantics(mergeDescendants = true) { contentDescription = f.name + if (f.about.isNotBlank()) " · " + f.about else "" }.drawBehind {
        val hd = head.toPx(); val cx = size.width / 2; val foot = size.height
        drawOval(Color.Black.copy(alpha = 0.2f), Offset(cx - hd * 0.42f, foot - hd * 0.16f), Size(hd * 0.84f, hd * 0.18f))
        val dark = lerp(cloak, Color.Black, 0.36f); val bright = lerp(cloak, Color.White, 0.22f); val gold = Color(0xFFE3BE6A)
        if (f.pet) {
            drawPath(Path().apply { moveTo(cx + hd * 0.36f, hd * 1.24f); quadraticTo(cx + hd * 0.78f, hd * 1.2f, cx + hd * 0.56f, hd * 0.8f) }, dark, style = Stroke(hd * 0.13f, cap = StrokeCap.Round))
            for (dx in listOf(-0.3f, 0.12f)) drawOval(dark, Offset(cx + hd * dx, hd * 1.38f), Size(hd * 0.22f, hd * 0.16f))
            drawOval(Brush.verticalGradient(listOf(bright, cloak, dark), hd * 0.84f, hd * 1.5f), Offset(cx - hd * 0.46f, hd * 0.84f), Size(hd * 0.92f, hd * 0.64f))
        } else {
            // A cloak that falls in folds, sleeves, a hood laid back round the neck, a hem and a clasp in gold.
            val hem = foot - hd * 0.1f; val top = hd * 0.78f
            for (dx in listOf(-0.3f, 0.06f)) drawOval(Color(0xFF3A2E26), Offset(cx + hd * dx, hem - hd * 0.05f), Size(hd * 0.24f, hd * 0.12f))
            for (side in listOf(-1f, 1f)) { drawLine(if (side < 0) cloak else dark, Offset(cx + side * hd * 0.25f, top + hd * 0.16f), Offset(cx + side * hd * 0.4f, hem - hd * 0.24f), hd * 0.17f, StrokeCap.Round); drawCircle(Color(0xFFE8C3A0), hd * 0.06f, Offset(cx + side * hd * 0.42f, hem - hd * 0.18f)) }
            val robe = Path().apply { moveTo(cx - hd * 0.26f, top); lineTo(cx + hd * 0.26f, top); quadraticTo(cx + hd * 0.34f, hem - hd * 0.3f, cx + hd * 0.42f, hem - hd * 0.02f); quadraticTo(cx, hem + hd * 0.08f, cx - hd * 0.42f, hem - hd * 0.02f); quadraticTo(cx - hd * 0.34f, hem - hd * 0.3f, cx - hd * 0.26f, top); close() }
            drawPath(robe, Brush.horizontalGradient(listOf(cloak, bright, cloak, dark), cx - hd * 0.42f, cx + hd * 0.42f))
            drawPath(Path().apply { moveTo(cx - hd * 0.05f, top); lineTo(cx + hd * 0.05f, top); lineTo(cx + hd * 0.11f, hem + hd * 0.02f); lineTo(cx - hd * 0.11f, hem + hd * 0.02f); close() }, dark.copy(alpha = 0.55f))
            drawPath(Path().apply { moveTo(cx - hd * 0.405f, hem - hd * 0.07f); quadraticTo(cx, hem + hd * 0.03f, cx + hd * 0.405f, hem - hd * 0.07f) }, if (f.kind == Figure.Kind.FOLK) bright else gold, style = Stroke(hd * 0.045f))
            drawOval(dark, Offset(cx - hd * 0.36f, top - hd * 0.02f), Size(hd * 0.72f, hd * 0.3f)); drawOval(cloak, Offset(cx - hd * 0.32f, top - hd * 0.02f), Size(hd * 0.64f, hd * 0.22f))
            drawCircle(gold, hd * 0.05f, Offset(cx, top + hd * 0.25f))
        }
    }) {
        Box(Modifier.align(Alignment.TopCenter).size(head).clip(CircleShape).background(fill).border(if (talking) 3.5.dp else if (me || picked) 2.5.dp else 1.5.dp, ring, CircleShape), contentAlignment = Alignment.Center) {
            if (f.character != null) CharacterAvatar(f.character, head) else Text(f.face.ifBlank { f.name.take(1).uppercase() }, fontSize = (head.value * 0.5f).sp)
        }
        if (!f.buddy.isNullOrBlank()) Box(Modifier.align(Alignment.BottomEnd).offset(head * 0.2f, 0.dp).size(head * 0.62f).clip(CircleShape)
            .background(cs.secondaryContainer).border(1.dp, cs.surface, CircleShape), contentAlignment = Alignment.Center) { Text(f.buddy, fontSize = (head.value * 0.3f).sp) }
        val badge = if (talking) "🔊" else f.badge
        if (!badge.isNullOrBlank()) Box(Modifier.align(Alignment.TopCenter).offset(y = -head * 0.5f).size(head * 0.62f).clip(CircleShape).background(cs.surface).border(1.5.dp, cs.primary, CircleShape), contentAlignment = Alignment.Center) {   // above the head: next to it a neighbour would hide it
            Text(badge, fontSize = (head.value * 0.36f).sp) }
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
fun PanZoom(content: DpSize, cam: FloatArray, focus: Offset, modifier: Modifier = Modifier, jump: Offset? = null, top: Dp = 0.dp, bottom: Dp = 0.dp, walker: Walker? = null, body: @Composable () -> Unit) {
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
        // The view goes along with you while you walk.
        if (walker != null) LaunchedEffect(walker, walker.moving) {
            while (walker.moving) withFrameNanos {
                walker.at?.let { at ->
                    val to = centred(Offset(at.x / content.width.value, at.y / content.height.value), zoom)
                    off = clamp(off + (to - off) * 0.09f, zoom); cam[0] = off.x; cam[1] = off.y; cam[2] = zoom
                }
            }
        }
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
            // Darker towards the corners: the eye stays with the town.
            Box(Modifier.fillMaxSize().drawBehind { drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.32f)), center, size.maxDimension * 0.62f)) })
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
