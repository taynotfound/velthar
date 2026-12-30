package app.velthar.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import app.velthar.data.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/*
 * Inside (CONCEPT.md 4b): what you see when you step into a building – a wall, floorboards, a window with the
 * sky of the real hour, and the furniture that belongs there. Places under the open sky get a view instead of
 * a room. Whoever is there stands in the picture.
 */

/** What a place looks like from within. The ones after [MARKET] are under the open sky. */
enum class Room {
    HALL, CHAMBER, TAVERN, LIBRARY, WORKSHOP, TEMPLE, RAVENRY, THEATRE, SHOP, BAKERY, BATH, OBSERVATORY, STABLE, OFFICE, BUNKER, COURT, COUNCIL,
    MARKET, WOODS, WATERSIDE, GARDEN, GATEWAY, PLAZA, CAMP, RUINS, STAGE, LOOKOUT,
    CAVE, SHIP, DESERT, PASS, HARBOUR, BRIDGE, ALLEY, GRAVEYARD, DUNGEON,   // only adventures lead here
    STARSHIP, CORRIDOR, NEON, CLASSROOM, WARD, STORE, PLATFORM, COMPARTMENT,             // … and into other times (ModernRooms.kt)
}

/** The inside that belongs to a place: by what it is, and failing that by the model it is built from. */
fun roomOf(id: String, look: Look): Room = when (id) {
    "me" -> Room.HALL
    "guild" -> Room.WORKSHOP
    "magic" -> Room.SHOP
    "den" -> Room.TAVERN
    "cafe", "club" -> Room.TAVERN
    "spaeti" -> Room.SHOP
    "bakery" -> Room.BAKERY
    "stable" -> Room.STABLE
    "temple", "church" -> Room.TEMPLE
    "pump", "well" -> Room.PLAZA
    "flat", "shelter" -> Room.CHAMBER
    else -> when (look) {
        Look.MANOR -> Room.HALL
        Look.COTTAGE, Look.STONE, Look.HUT -> Room.CHAMBER
        Look.SHOP -> Room.SHOP
        Look.BLOCK -> Room.OFFICE
        Look.INN -> Room.TAVERN
        Look.TOWER -> Room.RAVENRY
        Look.SPIRE -> Room.TEMPLE
        Look.HALL -> Room.LIBRARY
        Look.THEATRE -> Room.THEATRE
        Look.BARN -> Room.WORKSHOP
        Look.GATE -> Room.GATEWAY
        Look.FOUNTAIN, Look.WELL -> Room.PLAZA
        Look.STALLS -> Room.MARKET
        Look.GROVE, Look.TREEHOUSE -> Room.WOODS
        Look.WATERSIDE -> Room.WATERSIDE
        Look.GARDEN, Look.LOT -> Room.GARDEN
        Look.BATH -> Room.BATH
        Look.STAGE -> Room.STAGE
        Look.DOME -> Room.OBSERVATORY
        Look.LOOKOUT -> Room.LOOKOUT
        Look.TENTS -> Room.CAMP
        Look.RUINS, Look.CRATER -> Room.RUINS
        Look.BUNKER -> Room.BUNKER
        Look.TOWNHALL -> Room.COUNCIL
        Look.FIELD -> Room.GARDEN
        Look.WINDMILL -> Room.BAKERY
    }
}

private val PLASTER = Color(0xFFE8D9BC)
private val STONEWORK = Color(0xFFB7AE9F)
private val BRICK = Color(0xFFA9654A)
private val TIMBER = Color(0xFF5E4130)
private val OAK = Color(0xFF9A6E48)
private val PLANKS = Color(0xFFB08458)
private val FLAGSTONE = Color(0xFF9C968A)
internal val LINEN = Color(0xFFF1E9D8)
private val IRON = Color(0xFF4A4A50)
private val GOLD = Color(0xFFD9B45A)
private val FIRE = Color(0xFFF08A2E)
private val FLAME = Color(0xFFFFD56B)
private val LAMP = Color(0xFFFFC66B)
private val AQUA = Color(0xFF6FA9CB)
private val STRAW = Color(0xFFD4B25E)
private val SOOT = Color(0xFF241812)
private val RAVEN = Color(0xFF23232B)
private val SPINES = listOf(0xFF8E3B34, 0xFF2F5D7C, 0xFF4F7A4E, 0xFFB98A3A, 0xFF6B4A7A, 0xFF3F3A36).map { Color(it) }
internal val DYES = listOf(0xFFB5483C, 0xFF3E6F9E, 0xFF5B8C5A, 0xFFC89B3C, 0xFF7A5490).map { Color(it) }

/**
 * Paints one room. [t]: how dark it is outside, 0 day … 1 night · [clock]: seconds, for what flickers ·
 * [seed]: whose room it is, so no two look alike.
 */
internal class Scene(val d: DrawScope, val t: Float, val clock: Float, val seed: Int, val land: Land, val snow: Boolean = false) {
    val w = d.size.width
    val h = d.size.height
    val u = h / 8.5f                // one unit of furniture: a little more than a tenth of the picture's height
    var fl = h * 0.7f               // where the wall meets the floor; outdoors the horizon
    var aboard = false              // plates, pipes and stars instead of timber and meadows (RoomsElsewhere.kt)
    var city = false                // houses across the street, lamps on cables
    var dim = 0.5f                  // indoors the night only dims, lamps are lit; outdoors it falls fully

    fun c(color: Color, k: Float = dim) = lerp(color, Color(color.red * 0.34f, color.green * 0.38f, color.blue * 0.54f, color.alpha), (t * k).coerceAtMost(1f))
    fun sh(color: Color, k: Float = 0.15f) = lerp(color, Color.Black, k)
    fun li(color: Color, k: Float = 0.12f) = lerp(color, Color.White, k)
    /** Large faces catch the light at the top and lose it at the foot. */
    fun rect(x: Float, y: Float, rw: Float, rh: Float, color: Color) =
        if (rw * rh < u * u * 0.5f) d.drawRect(c(color), Offset(x, y), Size(rw, rh)) else d.drawRect(down(color, y, y + rh), Offset(x, y), Size(rw, rh))
    fun down(color: Color, y1: Float, y2: Float) = Brush.verticalGradient(listOf(c(li(color, 0.08f)), c(color), c(sh(color, 0.14f))), y1, y2)
    fun across(color: Color, x1: Float, x2: Float) = Brush.horizontalGradient(listOf(c(sh(color, 0.1f)), c(li(color, 0.14f)), c(color), c(sh(color, 0.3f))), x1, x2)
    /** Windows of this picture, so that at the end the light can fall in through them; and where a fire burns. */
    val panes = mutableListOf<Rect>()
    var blaze: Offset? = null
    val inside get() = dim < 0.9f
    fun round(x: Float, y: Float, rw: Float, rh: Float, r: Float, color: Color) = d.drawRoundRect(c(color), Offset(x, y), Size(rw, rh), CornerRadius(r))
    fun oval(x: Float, y: Float, rw: Float, rh: Float, color: Color) = d.drawOval(c(color), Offset(x, y), Size(rw, rh))
    fun dot(x: Float, y: Float, r: Float, color: Color) = d.drawCircle(c(color), r, Offset(x, y))
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, lw: Float, color: Color) = d.drawLine(c(color), Offset(x1, y1), Offset(x2, y2), lw, StrokeCap.Round)
    fun poly(color: Color, vararg p: Float) = d.drawPath(Path().apply { moveTo(p[0], p[1]); var i = 2; while (i < p.size) { lineTo(p[i], p[i + 1]); i += 2 }; close() }, c(color))
    fun shadow(x: Float, y: Float, rx: Float) = d.drawOval(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.38f), Color.Transparent), Offset(x, y), rx * 1.15f), Offset(x - rx * 1.15f, y - rx * 0.17f), Size(rx * 2.3f, rx * 0.34f))
    /** Warm light around a flame: faint by day, strong at night. */
    fun light(x: Float, y: Float, r: Float, strength: Float = 1f) {
        val o = Offset(x, y)
        d.drawCircle(Brush.radialGradient(listOf(LAMP.copy(alpha = ((0.16f + 0.34f * t) * strength * (0.94f + 0.06f * sin(clock * 7f + x))).coerceIn(0f, 0.6f)), Color.Transparent), o, r), r, o)
    }
    val sky get() = lerp(Color(0xFF9CCBE8), Color(0xFF131B34), t)
    fun stars(x: Float, y: Float, sw: Float, sh: Float, n: Int) {
        if (t <= 0.45f) return
        val rnd = Random(seed + n)
        repeat(n) { i -> d.drawCircle(Color.White.copy(alpha = (t - 0.45f) * 1.6f * (0.45f + 0.55f * abs(sin(clock * 1.3f + i)))), u * 0.035f, Offset(x + rnd.nextFloat() * sw, y + rnd.nextFloat() * sh)) }
    }

    // ------------------------------------------------------------------------------------------ indoors

    fun walls(wall: Color, floor: Color, posts: Boolean = true, stone: Boolean = false) {
        if (aboard) return hull()
        rect(0f, 0f, w, fl, wall)
        val rnd = Random(seed)
        if (stone) { var y = u * 0.1f; var row = 0; while (y < fl) { var x = -(row % 2) * u * 0.55f; while (x < w) { val bw = u * (0.9f + rnd.nextFloat() * 0.35f); round(x, y, bw, u * 0.46f, u * 0.08f, if (rnd.nextInt(3) == 0) li(wall, 0.07f) else sh(wall, 0.04f + rnd.nextFloat() * 0.1f)); x += bw + u * 0.07f }; y += u * 0.53f; row++ } }
        else repeat(9) { val x = rnd.nextFloat() * w; val y = rnd.nextFloat() * fl * 0.6f; d.drawOval(c(if (it % 2 == 0) li(wall, 0.3f) else sh(wall, 0.2f)).copy(alpha = 0.13f), Offset(x, y), Size(u * (1.4f + rnd.nextFloat() * 1.6f), u * (0.5f + rnd.nextFloat() * 0.7f))) }   // old plaster
        // Panelling along the foot of the wall.
        rect(0f, fl - u * 1.5f, w, u * 1.5f, if (stone) sh(wall, 0.16f) else lerp(wall, TIMBER, 0.42f))
        if (!stone) { var x = u * 0.2f; while (x < w) { rect(x, fl - u * 1.32f, u * 1.1f, u * 1.02f, lerp(wall, TIMBER, 0.52f)); line(x, fl - u * 1.32f, x + u * 1.1f, fl - u * 1.32f, u * 0.03f, sh(TIMBER, 0.2f)); line(x, fl - u * 0.3f, x + u * 1.1f, fl - u * 0.3f, u * 0.03f, li(lerp(wall, TIMBER, 0.4f), 0.2f)); x += u * 1.35f } }
        rect(0f, fl - u * 1.6f, w, u * 0.14f, TIMBER); line(0f, fl - u * 1.6f, w, fl - u * 1.6f, u * 0.03f, li(TIMBER, 0.25f))
        if (posts) {
            for (i in 0..3) { val x = w * i / 3f; d.drawRect(across(TIMBER, x - u * 0.16f, x + u * 0.16f), Offset(x - u * 0.16f, 0f), Size(u * 0.32f, fl)); if (i in 1..2) for (side in listOf(-1f, 1f)) poly(sh(TIMBER, 0.08f), x + side * u * 0.14f, u * 1.35f, x + side * u * 0.85f, u * 0.4f, x + side * u * 1.1f, u * 0.4f, x + side * u * 0.14f, u * 1.65f) }
            rect(0f, 0f, w, u * 0.5f, TIMBER); line(0f, u * 0.5f, w, u * 0.5f, u * 0.05f, sh(TIMBER, 0.35f))
            for (i in 0..8) { val x = w * (i + 0.5f) / 9f; val out = (x - w / 2) * 0.12f; poly(sh(TIMBER, 0.22f), x - u * 0.17f, u * 0.62f, x + u * 0.17f, u * 0.62f, x + out + u * 0.26f, 0f, x + out - u * 0.26f, 0f) }   // the beams come towards you
        }
        // The floor runs towards you: boards that spread, or flagstones that grow.
        d.drawRect(Brush.verticalGradient(listOf(c(sh(floor, 0.3f)), c(floor), c(li(floor, 0.08f))), fl, h), Offset(0f, fl), Size(w, h - fl))
        val cx = w / 2; val spread = 2.1f
        if (floor == PLANKS || floor == OAK) {
            val n = 17
            for (i in 0..n) {
                val x = w * (i / n.toFloat() * 1.0f); val far = cx + (x - cx); val near = cx + (x - cx) * spread; val far2 = far + w / n; val near2 = cx + (far2 - cx) * spread
                if (rnd.nextInt(3) != 0) poly(if (rnd.nextBoolean()) li(floor, 0.05f) else sh(floor, 0.07f), far, fl, far2, fl, near2, h, near, h)
                line(far, fl, near, h, u * 0.035f, sh(floor, 0.36f))
                val q = 0.15f + rnd.nextFloat() * 0.75f; val y = fl + (h - fl) * q; line(far + (near - far) * q, y, far2 + (near2 - far2) * q, y, u * 0.03f, sh(floor, 0.36f))
            }
        } else for (r in 0..4) {
            val y0 = fl + (h - fl) * (r * r) / 25f; val y1 = fl + (h - fl) * ((r + 1f) * (r + 1f)) / 25f; val g0 = 1f + (spread - 1f) * (y0 - fl) / (h - fl); val g1 = 1f + (spread - 1f) * (y1 - fl) / (h - fl)
            for (i in -1..12) { val a = (i + (r % 2) * 0.5f) / 12f * w - cx; val b = a + w / 12f - u * 0.05f; poly(if (rnd.nextInt(3) == 0) li(floor, 0.09f) else sh(floor, rnd.nextFloat() * 0.13f), cx + a * g0, y0 + u * 0.03f, cx + b * g0, y0 + u * 0.03f, cx + b * g1, y1 - u * 0.02f, cx + a * g1, y1 - u * 0.02f) }
        }
        rect(0f, fl - u * 0.1f, w, u * 0.2f, sh(TIMBER, 0.15f))                     // skirting board
        d.drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.3f), Color.Transparent), fl + u * 0.1f, fl + u * 1.1f), Offset(0f, fl + u * 0.1f), Size(w, u))
        for (left in listOf(true, false)) d.drawRect(Brush.horizontalGradient(if (left) listOf(Color.Black.copy(alpha = 0.34f), Color.Transparent) else listOf(Color.Transparent, Color.Black.copy(alpha = 0.34f)), if (left) 0f else w - u * 2.4f, if (left) u * 2.4f else w), Offset(if (left) 0f else w - u * 2.4f, 0f), Size(u * 2.4f, fl))
        d.drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.34f), Color.Transparent), u * 0.5f, u * 2.2f), Offset(0f, u * 0.5f), Size(w, u * 1.7f))
    }

    /** Rain, snow, fog, lightning – under the open sky only; indoors one sees it through the windows. */
    fun fall(weather: Weather) {
        if (weather == Weather.CLEAR) return
        fun drops() {
            val rnd = Random(3)
            if (weather == Weather.FOG) for (i in 0..5) { val x = ((i * 0.23f + clock * 0.012f) % 1.4f - 0.2f) * w; val o = Offset(x, fl + (i % 3) * u * 0.7f); d.drawOval(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.3f - 0.12f * t), Color.Transparent), o, u * 4f), Offset(o.x - u * 4f, o.y - u * 1.3f), Size(u * 8f, u * 2.6f)) }
            else repeat(if (weather == Weather.SNOW) 90 else 130) {
                val x0 = rnd.nextFloat(); val v = 0.6f + rnd.nextFloat() * 0.6f; val q = (rnd.nextFloat() + clock * v * (if (weather == Weather.SNOW) 0.12f else 1.5f)) % 1f
                if (weather == Weather.SNOW) d.drawCircle(Color.White.copy(alpha = 0.85f), u * 0.035f + v * u * 0.03f, Offset((x0 + sin(clock * 0.6f + it) * 0.02f) * w, q * h))
                else { val x = ((x0 - q * 0.12f + 1f) % 1f) * w; d.drawLine(Color(0xFFCFE2F5).copy(alpha = 0.42f), Offset(x, q * h), Offset(x - u * 0.09f, q * h + u * 0.5f * v), u * 0.025f) }
            }
        }
        if (inside) { if (panes.isNotEmpty()) d.clipPath(Path().apply { panes.forEach { addRect(it) } }) { drops() }; return }
        if (weather != Weather.SNOW) d.drawRect(Color(0xFF2A3346).copy(alpha = if (weather == Weather.FOG) 0.12f else 0.34f))
        drops()
        if (weather == Weather.STORM && clock % 7f < 0.18f) d.drawRect(Color.White.copy(alpha = 0.4f))
    }

    /** Light and air over the finished picture: sun or moon through the windows, dust in it, the glow of the fire, darker corners. */
    fun finish() {
        if (inside) {
            val beam = if (t < 0.5f) Color(0xFFFFE9B0).copy(alpha = 0.26f * (1f - t * 1.6f)) else Color(0xFF9DBBFF).copy(alpha = 0.15f * t)
            panes.forEach { p ->
                val slide = u * 2.6f; val foot = fl + (h - fl) * 0.85f
                d.drawPath(Path().apply { moveTo(p.left, p.top); lineTo(p.right, p.top); lineTo(p.right + slide + u * 0.8f, foot); lineTo(p.left + slide - u * 0.4f, foot); close() }, Brush.linearGradient(listOf(beam, beam.copy(alpha = beam.alpha * 0.15f)), p.topLeft, Offset(p.right + slide, foot)))
                for (i in 0..8) { val q = (i * 0.137f + clock * 0.012f * (1 + i % 3)) % 1f; val x = p.left + slide * q + (p.width + u * 0.4f) * ((i * 0.31f) % 1f) + sin(clock * 0.6f + i) * u * 0.1f; d.drawCircle(Color(0xFFFFF4D0).copy(alpha = (if (t < 0.5f) 0.5f else 0.22f) * sin(q * 3.14f)), u * 0.03f, Offset(x, p.top + (foot - p.top) * q)) }
            }
            blaze?.let { b -> val r = w * 0.62f * (0.97f + 0.03f * sin(clock * 6.3f)); d.drawCircle(Brush.radialGradient(listOf(Color(0xFFFF9A3C).copy(alpha = 0.2f + 0.14f * t), Color(0xFFFF7A2C).copy(alpha = 0.06f), Color.Transparent), b, r), r, b)
                for (i in 0..6) { val q = (clock * 0.3f + i / 7f) % 1f; d.drawCircle(FLAME.copy(alpha = (1f - q) * 0.8f), u * 0.035f, Offset(b.x + sin(clock * 2f + i * 2f) * u * 0.4f * (0.4f + q), b.y - q * u * 1.9f)) } }
        } else {
            val gold = 4f * t * (1f - t); if (gold > 0.02f) d.drawRect(Brush.verticalGradient(listOf(Color(0xFFFF9A4C).copy(alpha = 0.34f * gold), Color(0xFFFFC27A).copy(alpha = 0.12f * gold))))
        }
        val o = Offset(w / 2, h * 0.52f); d.drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Transparent, Color(0xFF0A0612).copy(alpha = if (inside) 0.5f else 0.34f)), o, w * 0.66f))
    }

    /** A wheel of candles under the ceiling. */
    fun chandelier(x: Float, y: Float, r: Float = u * 1.3f) {
        if (aboard) return tubeLight(x, r); if (city) return pendants(x, y, r)
        line(x, 0f, x, y - u * 0.5f, u * 0.05f, IRON); line(x, y - u * 0.5f, x - r, y, u * 0.035f, IRON); line(x, y - u * 0.5f, x + r, y, u * 0.035f, IRON)
        d.drawOval(c(IRON), Offset(x - r, y - r * 0.14f), Size(r * 2, r * 0.3f), style = Stroke(u * 0.1f))
        for (i in 0..4) candle(x - r + i * r / 2f, y + (if (i in 1..3) u * 0.12f else 0f))
    }
    /** A tapestry with a crest. */
    fun tapestry(x: Float, y: Float, tw: Float, th: Float, color: Color) {
        rect(x - tw * 0.56f, y - u * 0.1f, tw * 1.12f, u * 0.12f, GOLD); rect(x - tw / 2, y, tw, th, color)
        for (q in listOf(0.06f, 0.9f)) rect(x - tw / 2 + tw * q, y, tw * 0.05f, th, GOLD); rect(x - tw / 2, y + th * 0.9f, tw, th * 0.04f, GOLD)
        poly(GOLD, x, y + th * 0.2f, x + tw * 0.24f, y + th * 0.42f, x, y + th * 0.72f, x - tw * 0.24f, y + th * 0.42f); poly(sh(color, 0.25f), x, y + th * 0.29f, x + tw * 0.15f, y + th * 0.43f, x, y + th * 0.61f, x - tw * 0.15f, y + th * 0.43f)
        for (i in 0..6) line(x - tw / 2 + tw * i / 6f, y + th, x - tw / 2 + tw * i / 6f, y + th + u * 0.14f, u * 0.04f, GOLD)
    }
    /** Herbs, sausages and garlic hung from the beam. */
    fun hanging(x: Float, n: Int) { for (i in 0 until n) { val hx = x + i * u * 0.42f; line(hx, u * 0.5f, hx, u * 0.8f, u * 0.025f, STRAW); when ((i + seed) % 3) { 0 -> for (j in -1..1) line(hx, u * 0.8f, hx + j * u * 0.12f, u * 1.35f, u * 0.09f, land.leaf); 1 -> for (j in 0..2) oval(hx - u * 0.1f, u * (0.78f + j * 0.2f), u * 0.2f, u * 0.2f, LINEN); else -> round(hx - u * 0.09f, u * 0.78f, u * 0.18f, u * 0.6f, u * 0.09f, BRICK) } } }
    /** Asleep, of course. */
    fun cat(x: Float, by: Float) {
        val fur = listOf(Color(0xFF3A3436), Color(0xFFC98A4B), Color(0xFFB9B2AA))[Math.floorMod(seed, 3)]; val b = sin(clock * 1.6f) * u * 0.02f
        shadow(x, by, u * 0.6f); oval(x - u * 0.5f, by - u * 0.42f - b, u * 1.0f, u * 0.44f + b, fur); dot(x - u * 0.38f, by - u * 0.26f, u * 0.2f, li(fur, 0.05f))
        poly(fur, x - u * 0.55f, by - u * 0.36f, x - u * 0.52f, by - u * 0.56f, x - u * 0.42f, by - u * 0.43f); poly(fur, x - u * 0.34f, by - u * 0.42f, x - u * 0.26f, by - u * 0.56f, x - u * 0.22f, by - u * 0.36f)
        d.drawArc(c(sh(fur, 0.15f)), 20f, 150f, false, Offset(x - u * 0.3f, by - u * 0.34f), Size(u * 0.82f, u * 0.34f), style = Stroke(u * 0.11f, cap = StrokeCap.Round))
    }

    /** A window onto the sky of the real hour: a cloud by day, stars at night. */
    fun window(x: Float, y: Float, ww: Float, wh: Float) {
        if (aboard) return porthole(x, y + wh * 0.4f, minOf(ww, wh) * 0.56f)
        val l = x - ww / 2
        val arch = ww / 2; panes += Rect(l, y, l + ww, y + wh)
        // A deep stone frame with a round top, a view outside, leaded panes, curtains.
        d.drawPath(Path().apply { moveTo(l - u * 0.24f, y + wh + u * 0.1f); lineTo(l - u * 0.24f, y); arcTo(Rect(l - u * 0.24f, y - arch * 0.62f - u * 0.2f, l + ww + u * 0.24f, y + arch * 0.62f + u * 0.2f), 180f, 180f, false); lineTo(l + ww + u * 0.24f, y + wh + u * 0.1f); close() }, across(STONEWORK, l - u * 0.3f, l + ww + u * 0.3f))
        val glass = Path().apply { moveTo(l, y + wh); lineTo(l, y); arcTo(Rect(l, y - arch * 0.6f, l + ww, y + arch * 0.6f), 180f, 180f, false); lineTo(l + ww, y + wh); close() }
        d.clipPath(glass) {
            d.drawRect(Brush.verticalGradient(listOf(sky, lerp(sky, Color(0xFFF7E3BE), 0.5f * (1f - t))), y - arch, y + wh), Offset(l, y - arch), Size(ww, wh + arch))
            if (t < 0.5f) for (i in 0..1) d.drawOval(Color.White.copy(alpha = 0.6f * (1f - t * 2f)), Offset(l + ww * (0.1f + i * 0.4f) + sin(clock * 0.05f + i) * ww * 0.14f, y + wh * (0.1f + i * 0.17f)), Size(ww * 0.52f, wh * 0.13f))
            else { d.drawCircle(Color(0xFFF2EFDF), ww * 0.13f, Offset(l + ww * 0.7f, y + wh * 0.12f)); stars(l, y - arch * 0.4f, ww, wh * 0.8f, 9) }
            if (city) skyline(l, y, ww, wh) else { d.drawOval(lerp(lerp(land.far, sky, 0.4f), Color(0xFF101626), t * 0.7f), Offset(l - ww * 0.3f, y + wh * 0.68f), Size(ww * 1.1f, wh * 0.8f)); d.drawOval(lerp(land.leaf, Color(0xFF0C1220), t * 0.8f), Offset(l + ww * 0.3f, y + wh * 0.78f), Size(ww * 1.1f, wh * 0.7f)) }
        }
        line(x, y - arch * 0.56f, x, y + wh, u * 0.07f, TIMBER); line(l, y + wh * 0.36f, l + ww, y + wh * 0.36f, u * 0.06f, TIMBER)
        for (i in 1..3) if (i != 2) line(l + ww * i / 4f, y - arch * 0.42f, l + ww * i / 4f, y + wh, u * 0.022f, IRON)
        for (i in 1..4) line(l, y + wh * i * 0.2f, l + ww, y + wh * i * 0.2f, u * 0.022f, IRON)
        rect(l - u * 0.34f, y + wh + u * 0.06f, ww + u * 0.68f, u * 0.2f, li(STONEWORK, 0.1f))
        val dye = DYES[Math.floorMod(seed / 5, DYES.size)]
        if (inside && dim == 0.5f) {
            for (side in listOf(-1f, 1f)) { val ex = x + side * (ww / 2 + u * 0.3f); d.drawPath(Path().apply { moveTo(ex - side * u * 0.5f, y - arch * 0.6f - u * 0.18f); lineTo(ex + side * u * 0.28f, y - arch * 0.6f - u * 0.18f); lineTo(ex + side * u * 0.3f, y + wh + u * 0.3f); lineTo(ex - side * u * 0.06f, y + wh + u * 0.3f); quadraticTo(ex - side * u * 0.02f, y + wh * 0.4f, ex - side * u * 0.5f, y - arch * 0.5f); close() }, across(dye, ex - u * 0.4f, ex + u * 0.4f)) }
            line(l - u * 0.7f, y - arch * 0.6f - u * 0.2f, l + ww + u * 0.7f, y - arch * 0.6f - u * 0.2f, u * 0.08f, GOLD)
        }
    }

    fun fire(x: Float, y: Float, k: Float) {
        fun tongue(dx: Float, half: Float, tall: Float, sway: Float, brush: Brush) = d.drawPath(Path().apply {
            val tip = Offset(x + dx + sway, y - tall)
            moveTo(x + dx - half, y); cubicTo(x + dx - half * 1.3f, y - tall * 0.45f, tip.x - half * 0.3f, tip.y + tall * 0.35f, tip.x, tip.y); cubicTo(tip.x + half * 0.2f, tip.y + tall * 0.4f, x + dx + half * 1.4f, y - tall * 0.4f, x + dx + half, y); close()
        }, brush)
        for (i in -2..2) {
            val f = 0.74f + 0.26f * sin(clock * (7f + i * 1.3f) + i * 2f); val tall = k * f * (1.15f - abs(i) * 0.26f)
            tongue(i * k * 0.17f, k * 0.17f, tall, sin(clock * 4f + i) * k * 0.07f, Brush.verticalGradient(listOf(Color(0xFFE0461E).copy(alpha = 0.75f), FIRE, FLAME), y - tall, y))
        }
        for (i in -1..1) { val tall = k * (0.5f - abs(i) * 0.12f) * (0.8f + 0.2f * sin(clock * 11f + i)); tongue(i * k * 0.12f, k * 0.09f, tall, 0f, Brush.verticalGradient(listOf(FLAME, Color(0xFFFFF6D8)), y - tall, y)) }
    }

    fun hearth(x: Float, wide: Float = 1f) {
        if (aboard) return boiler(x)
        val bw = u * 2.9f * wide; val bh = u * 3.1f
        rect(x - bw * 0.3f, 0f, bw * 0.6f, fl - bh, sh(STONEWORK, 0.06f))                         // the chimney breast
        rect(x - bw / 2, fl - bh, bw, bh, STONEWORK)
        val rnd = Random(seed + 3)
        repeat(8) { round(x - bw / 2 + rnd.nextFloat() * (bw - u * 0.7f), fl - bh + rnd.nextFloat() * (bh - u * 0.4f), u * 0.6f, u * 0.3f, u * 0.08f, sh(STONEWORK, 0.1f)) }
        rect(x - bw / 2 - u * 0.2f, fl - bh - u * 0.24f, bw + u * 0.4f, u * 0.3f, TIMBER)          // the mantel, and what stands on it
        line(x - bw / 2 - u * 0.2f, fl - bh - u * 0.23f, x + bw / 2 + u * 0.2f, fl - bh - u * 0.23f, u * 0.04f, li(TIMBER, 0.3f))
        candle(x - bw * 0.4f, fl - bh - u * 0.24f); candle(x + bw * 0.4f, fl - bh - u * 0.24f)
        round(x - u * 0.55f, fl - bh - u * 1.35f, u * 1.1f, u * 0.95f, u * 0.08f, GOLD); round(x - u * 0.45f, fl - bh - u * 1.25f, u * 0.9f, u * 0.75f, u * 0.05f, DYES[Math.floorMod(seed, DYES.size)]); dot(x, fl - bh - u * 0.95f, u * 0.2f, li(PLASTER, 0.2f)); oval(x - u * 0.27f, fl - bh - u * 0.76f, u * 0.54f, u * 0.3f, li(PLASTER, 0.05f))
        val ow = bw * 0.6f; val oh = bh * 0.64f
        for (i in 0..8) { val a = 3.1416f * (1f + i / 8f); val r = ow * 0.6f; dot(x + cos(a) * r, fl - oh + ow / 2 + sin(a) * r, u * 0.21f, if (i % 2 == 0) sh(STONEWORK, 0.2f) else sh(STONEWORK, 0.08f)) }
        d.drawPath(Path().apply { moveTo(x - ow / 2, fl); lineTo(x - ow / 2, fl - oh + ow / 2); arcTo(Rect(x - ow / 2, fl - oh, x + ow / 2, fl - oh + ow), 180f, 180f, false); lineTo(x + ow / 2, fl); close() }, Brush.radialGradient(listOf(Color(0xFF7A2E12), SOOT), Offset(x, fl), oh))
        line(x - ow * 0.34f, fl - u * 0.1f, x + ow * 0.34f, fl - u * 0.18f, u * 0.2f, TIMBER); line(x - ow * 0.28f, fl - u * 0.24f, x + ow * 0.32f, fl - u * 0.08f, u * 0.18f, sh(TIMBER, 0.2f))
        fire(x, fl - u * 0.14f, oh * 0.66f); blaze = Offset(x, fl - oh * 0.4f)
        d.drawOval(Brush.radialGradient(listOf(Color(0xFFFFA24A).copy(alpha = 0.34f), Color.Transparent), Offset(x, fl + u * 0.7f), bw), Offset(x - bw, fl + u * 0.1f), Size(bw * 2, u * 1.6f))
        light(x, fl - oh * 0.4f, u * 5f, 1.3f)
    }

    /** A case of books, or of wares when [goods]. */
    fun shelves(x: Float, bw: Float, bh: Float, rows: Int, goods: Boolean = false, by: Float = fl) {
        rect(x - bw / 2, by - bh, bw, bh, TIMBER)
        val rnd = Random(seed + x.toInt())
        val rh = (bh - u * 0.14f) / rows
        for (r in 0 until rows) {
            val top = by - bh + u * 0.14f + r * rh; val inner = rh - u * 0.14f
            rect(x - bw / 2 + u * 0.12f, top, bw - u * 0.24f, inner, sh(TIMBER, 0.4f))
            var bx = x - bw / 2 + u * 0.16f
            while (bx < x + bw / 2 - u * 0.4f) {
                if (goods) { val r2 = u * (0.13f + rnd.nextFloat() * 0.07f); dot(bx + r2, top + inner - r2, r2, DYES[rnd.nextInt(DYES.size)]); bx += r2 * 2.5f }
                else {
                    val sw = u * (0.13f + rnd.nextFloat() * 0.1f); val tall = inner * (0.62f + rnd.nextFloat() * 0.33f)
                    rect(bx, top + inner - tall, sw, tall, SPINES[rnd.nextInt(SPINES.size)]); bx += sw + u * 0.025f
                    if (rnd.nextInt(7) == 0) bx += u * 0.2f
                }
            }
        }
    }

    fun table(x: Float, tw: Float, by: Float, th: Float = u * 1.25f, top: Color = OAK) {
        shadow(x, by, tw * 0.55f)
        rect(x - tw * 0.42f, by - th, u * 0.16f, th, sh(top, 0.3f)); rect(x + tw * 0.42f - u * 0.16f, by - th, u * 0.16f, th, sh(top, 0.3f))
        rect(x - tw / 2, by - th, tw, u * 0.2f, top); rect(x - tw / 2, by - th + u * 0.2f, tw, u * 0.07f, sh(top, 0.25f))
    }
    /** A candle standing on [y]. */
    fun candle(x: Float, y: Float) {
        rect(x - u * 0.05f, y - u * 0.34f, u * 0.1f, u * 0.34f, LINEN)
        val f = 0.85f + 0.15f * sin(clock * 9f + x)
        d.drawOval(FLAME, Offset(x - u * 0.06f, y - u * 0.34f - u * 0.2f * f), Size(u * 0.12f, u * 0.2f * f))
        light(x, y - u * 0.4f, u * 2.2f)
    }
    fun mug(x: Float, y: Float) { rect(x - u * 0.09f, y - u * 0.22f, u * 0.18f, u * 0.22f, sh(OAK, 0.25f)); rect(x - u * 0.09f, y - u * 0.26f, u * 0.18f, u * 0.05f, LINEN) }
    fun book(x: Float, y: Float) { poly(LINEN, x - u * 0.34f, y - u * 0.06f, x, y - u * 0.12f, x + u * 0.34f, y - u * 0.06f, x + u * 0.34f, y, x - u * 0.34f, y); line(x, y - u * 0.12f, x, y, u * 0.025f, TIMBER) }
    fun stool(x: Float, by: Float) { rect(x - u * 0.28f, by - u * 0.62f, u * 0.56f, u * 0.12f, OAK); rect(x - u * 0.22f, by - u * 0.5f, u * 0.08f, u * 0.5f, sh(OAK, 0.3f)); rect(x + u * 0.14f, by - u * 0.5f, u * 0.08f, u * 0.5f, sh(OAK, 0.3f)) }
    fun rug(x: Float, y: Float, rw: Float, color: Color) {
        val rh = rw * 0.28f; val l = x - rw / 2; val top = y - rh / 2; val inset = rw * 0.07f
        fun quad(k: Float, col: Color) = poly(col, l + inset + rw * k * 0.8f, top + rh * k, x + rw / 2 - inset - rw * k * 0.8f, top + rh * k, x + rw / 2 - rw * k * 0.9f, top + rh * (1 - k), l + rw * k * 0.9f, top + rh * (1 - k))
        d.drawOval(Color.Black.copy(alpha = 0.16f), Offset(l, top + rh * 0.7f), Size(rw, rh * 0.42f))
        quad(0f, sh(color, 0.12f)); quad(0.06f, GOLD); quad(0.09f, color); quad(0.2f, li(color, 0.18f)); quad(0.23f, sh(color, 0.1f))
        for (i in -2..2) { val cx = x + i * rw * 0.13f; poly(GOLD, cx, y - rh * 0.13f, cx + rw * 0.04f, y, cx, y + rh * 0.13f, cx - rw * 0.04f, y) }
        for (i in 0..16) line(l + rw * i / 16f, top + rh, l + rw * i / 16f, top + rh + u * 0.09f, u * 0.03f, LINEN)
    }
    fun bed(x: Float, by: Float, blanket: Color) {
        val bw = u * 3.2f
        rect(x - bw / 2, by - u * 1.5f, u * 0.22f, u * 1.5f, TIMBER); rect(x - bw / 2, by - u * 1.5f, u * 0.8f, u * 0.2f, TIMBER)   // the headboard
        rect(x + bw / 2 - u * 0.2f, by - u * 0.9f, u * 0.2f, u * 0.9f, TIMBER)
        rect(x - bw / 2, by - u * 0.55f, bw, u * 0.3f, sh(TIMBER, 0.1f))
        round(x - bw / 2 + u * 0.15f, by - u * 0.95f, bw - u * 0.3f, u * 0.45f, u * 0.12f, LINEN)
        round(x - bw / 2 + u * 0.25f, by - u * 1.15f, u * 0.75f, u * 0.32f, u * 0.14f, Color.White)
        round(x - bw / 2 + u * 1.1f, by - u * 1.02f, bw - u * 1.25f, u * 0.56f, u * 0.14f, blanket)
    }
    /** Where an animal sleeps. */
    fun basket(x: Float, by: Float, cushion: Color) { oval(x - u * 0.95f, by - u * 0.55f, u * 1.9f, u * 0.65f, sh(OAK, 0.25f)); oval(x - u * 0.75f, by - u * 0.55f, u * 1.5f, u * 0.42f, cushion); dot(x + u * 1.3f, by - u * 0.12f, u * 0.14f, DYES[0]) }
    fun chest(x: Float, by: Float) { round(x - u * 0.7f, by - u * 0.8f, u * 1.4f, u * 0.8f, u * 0.12f, OAK); rect(x - u * 0.7f, by - u * 0.52f, u * 1.4f, u * 0.08f, IRON); rect(x - u * 0.08f, by - u * 0.56f, u * 0.16f, u * 0.2f, GOLD) }
    fun keg(x: Float, by: Float, r: Float = u * 0.5f) { round(x - r, by - r * 2.1f, r * 2, r * 2.1f, r * 0.4f, OAK); rect(x - r, by - r * 1.6f, r * 2, r * 0.16f, IRON); rect(x - r, by - r * 0.7f, r * 2, r * 0.16f, IRON); dot(x, by - r * 1.1f, r * 0.12f, TIMBER) }
    fun crate(x: Float, by: Float, r: Float = u * 0.45f) { rect(x - r, by - r * 1.6f, r * 2, r * 1.6f, sh(STRAW, 0.25f)); line(x - r, by - r * 1.6f, x + r, by, r * 0.14f, TIMBER); line(x + r, by - r * 1.6f, x - r, by, r * 0.14f, TIMBER) }
    fun counter(x: Float, cw: Float, by: Float) {
        rect(x - cw / 2, by - u * 1.5f, cw, u * 1.5f, OAK)
        var px = x - cw / 2 + u * 0.5f
        while (px < x + cw / 2) { line(px, by - u * 1.3f, px, by, u * 0.04f, sh(OAK, 0.3f)); px += u * 0.6f }
        rect(x - cw / 2 - u * 0.12f, by - u * 1.62f, cw + u * 0.24f, u * 0.2f, TIMBER)
    }
    fun bench(x: Float, bw: Float, by: Float) { rect(x - bw / 2, by - u * 0.6f, bw, u * 0.14f, OAK); rect(x - bw * 0.42f, by - u * 0.46f, u * 0.12f, u * 0.46f, sh(OAK, 0.3f)); rect(x + bw * 0.42f - u * 0.12f, by - u * 0.46f, u * 0.12f, u * 0.46f, sh(OAK, 0.3f)) }
    fun plant(x: Float, by: Float) {
        poly(BRICK, x - u * 0.26f, by - u * 0.5f, x + u * 0.26f, by - u * 0.5f, x + u * 0.18f, by, x - u * 0.18f, by)
        for (i in -2..2) line(x, by - u * 0.5f, x + i * u * 0.2f, by - u * (1.25f - abs(i) * 0.15f), u * 0.09f, land.leaf)
    }
    fun banner(x: Float, y: Float, color: Color) {
        rect(x - u * 0.5f, y, u * 1.0f, u * 0.08f, TIMBER)
        poly(color, x - u * 0.42f, y + u * 0.08f, x + u * 0.42f, y + u * 0.08f, x + u * 0.42f, y + u * 1.5f, x, y + u * 1.2f, x - u * 0.42f, y + u * 1.5f)
        dot(x, y + u * 0.6f, u * 0.16f, GOLD)
    }
    /** A small painting on the wall: a bit of sky over a bit of land. */
    fun picture(x: Float, y: Float) {
        rect(x - u * 0.6f, y, u * 1.2f, u * 0.9f, GOLD); rect(x - u * 0.5f, y + u * 0.1f, u * 1.0f, u * 0.7f, Color(0xFF9CCBE8))
        poly(land.leaf, x - u * 0.5f, y + u * 0.8f, x - u * 0.15f, y + u * 0.4f, x + u * 0.15f, y + u * 0.62f, x + u * 0.35f, y + u * 0.48f, x + u * 0.5f, y + u * 0.8f)
    }
    fun lantern(x: Float, y: Float) {
        if (aboard) return tubeLight(x, u * 0.8f)
        line(x, 0f, x, y, u * 0.03f, IRON); round(x - u * 0.14f, y, u * 0.28f, u * 0.36f, u * 0.06f, IRON)
        d.drawRect(FLAME, Offset(x - u * 0.08f, y + u * 0.07f), Size(u * 0.16f, u * 0.22f)); light(x, y + u * 0.2f, u * 2.6f)
    }
    fun tools(x: Float, y: Float) {
        rect(x - u * 1.3f, y, u * 2.6f, u * 0.1f, TIMBER)
        line(x - u * 1.0f, y + u * 0.15f, x - u * 1.0f, y + u * 0.95f, u * 0.08f, OAK); rect(x - u * 1.2f, y + u * 0.15f, u * 0.4f, u * 0.2f, IRON)   // a hammer
        line(x - u * 0.3f, y + u * 0.15f, x - u * 0.3f, y + u * 0.5f, u * 0.1f, OAK)
        poly(IRON, x - u * 0.42f, y + u * 0.5f, x - u * 0.18f, y + u * 0.5f, x - u * 0.12f, y + u * 1.1f, x - u * 0.48f, y + u * 1.1f)               // a saw
        line(x + u * 0.35f, y + u * 0.15f, x + u * 0.25f, y + u * 1.0f, u * 0.06f, IRON); line(x + u * 0.5f, y + u * 0.15f, x + u * 0.6f, y + u * 1.0f, u * 0.06f, IRON)   // tongs
        d.drawCircle(c(IRON), u * 0.28f, Offset(x + u * 1.05f, y + u * 0.5f), style = Stroke(u * 0.07f))                                             // a coil of wire
    }
    fun anvil(x: Float, by: Float) {
        rect(x - u * 0.3f, by - u * 0.7f, u * 0.6f, u * 0.7f, TIMBER)
        poly(IRON, x - u * 0.7f, by - u * 1.1f, x + u * 0.5f, by - u * 1.1f, x + u * 0.5f, by - u * 0.9f, x + u * 0.25f, by - u * 0.7f, x - u * 0.25f, by - u * 0.7f, x - u * 0.35f, by - u * 0.9f)
    }
    fun forge(x: Float) {
        if (aboard) return boiler(x, 1.25f)
        rect(x - u * 0.9f, 0f, u * 1.8f, fl - u * 2.6f, sh(BRICK, 0.15f))
        poly(sh(BRICK, 0.15f), x - u * 1.3f, fl - u * 2.0f, x - u * 0.9f, fl - u * 2.6f, x + u * 0.9f, fl - u * 2.6f, x + u * 1.3f, fl - u * 2.0f)   // the hood
        rect(x - u * 1.1f, fl - u * 1.4f, u * 2.2f, u * 1.4f, BRICK)
        d.drawOval(FIRE, Offset(x - u * 0.8f, fl - u * 1.55f), Size(u * 1.6f, u * 0.35f)); fire(x, fl - u * 1.45f, u * 0.7f); light(x, fl - u * 1.6f, u * 4.2f, 1.2f)
    }
    fun altar(x: Float, by: Float) {
        rect(x - u * 1.2f, by - u * 1.2f, u * 2.4f, u * 1.2f, STONEWORK); rect(x - u * 1.35f, by - u * 1.34f, u * 2.7f, u * 0.18f, sh(STONEWORK, 0.2f))
        poly(DYES[4], x - u * 0.5f, by - u * 1.34f, x + u * 0.5f, by - u * 1.34f, x + u * 0.5f, by - u * 0.5f, x, by - u * 0.3f, x - u * 0.5f, by - u * 0.5f)
        candle(x - u * 0.95f, by - u * 1.34f); candle(x + u * 0.95f, by - u * 1.34f)
    }
    /** A round window of coloured glass. */
    fun rose(x: Float, y: Float, r: Float) {
        dot(x, y, r * 1.12f, TIMBER)
        for (i in 0 until 8) d.drawArc(lerp(DYES[i % DYES.size], sky, 0.25f + t * 0.3f), i * 45f, 45f, true, Offset(x - r, y - r), Size(r * 2, r * 2))
        for (i in 0 until 4) line(x - cos(i * 0.785f) * r, y - sin(i * 0.785f) * r, x + cos(i * 0.785f) * r, y + sin(i * 0.785f) * r, u * 0.05f, TIMBER)
        dot(x, y, r * 0.22f, GOLD)
    }
    fun column(x: Float, top: Float = u * 0.3f) {
        rect(x - u * 0.28f, top, u * 0.56f, fl - top, LINEN); rect(x + u * 0.1f, top, u * 0.18f, fl - top, sh(LINEN, 0.12f))
        rect(x - u * 0.4f, top, u * 0.8f, u * 0.22f, sh(LINEN, 0.1f)); rect(x - u * 0.4f, fl - u * 0.22f, u * 0.8f, u * 0.22f, sh(LINEN, 0.1f))
    }
    /** Where the letters wait: a wall of compartments, some with a letter, some of those sealed. */
    fun pigeonholes(x: Float, pw: Float, ph: Float) {
        rect(x - pw / 2, fl - ph, pw, ph, TIMBER)
        val cols = 5; val rows = 4; val cw = (pw - u * 0.12f) / cols; val ch = (ph - u * 0.12f) / rows; val rnd = Random(seed + 11)
        for (r in 0 until rows) for (k in 0 until cols) {
            val cx = x - pw / 2 + u * 0.12f + k * cw; val cy = fl - ph + u * 0.12f + r * ch
            rect(cx, cy, cw - u * 0.12f, ch - u * 0.12f, sh(TIMBER, 0.45f))
            if (rnd.nextInt(3) != 0) { rect(cx + u * 0.05f, cy + ch * 0.4f, cw * 0.6f, ch * 0.32f, LINEN); if (rnd.nextBoolean()) dot(cx + cw * 0.34f, cy + ch * 0.56f, u * 0.05f, DYES[0]) }
        }
    }
    fun raven(x: Float, y: Float) {
        line(x - u * 0.7f, y, x + u * 0.7f, y, u * 0.1f, TIMBER); line(x, y, x, fl, u * 0.1f, TIMBER)
        val nod = sin(clock * 1.1f) * u * 0.04f
        oval(x - u * 0.34f, y - u * 0.62f, u * 0.62f, u * 0.56f, RAVEN); dot(x + u * 0.2f, y - u * 0.66f + nod, u * 0.17f, RAVEN)
        poly(GOLD, x + u * 0.34f, y - u * 0.7f + nod, x + u * 0.56f, y - u * 0.62f + nod, x + u * 0.34f, y - u * 0.58f + nod)
        poly(RAVEN, x - u * 0.3f, y - u * 0.3f, x - u * 0.66f, y - u * 0.02f, x - u * 0.2f, y - u * 0.12f)
    }
    fun mask(x: Float, y: Float, color: Color, sad: Boolean) {
        oval(x - u * 0.3f, y - u * 0.38f, u * 0.6f, u * 0.76f, color)
        dot(x - u * 0.11f, y - u * 0.1f, u * 0.05f, TIMBER); dot(x + u * 0.11f, y - u * 0.1f, u * 0.05f, TIMBER)
        d.drawArc(c(TIMBER), if (sad) 200f else 20f, 140f, false, Offset(x - u * 0.14f, y + (if (sad) u * 0.12f else 0f)), Size(u * 0.28f, u * 0.2f), style = Stroke(u * 0.04f))
    }
    fun curtains(color: Color, top: Float = 0f, bottom: Float = fl) {
        for (x0 in listOf(0f, w - u * 1.5f)) {
            rect(x0, top, u * 1.5f, bottom - top, color)
            for (i in 1..3) line(x0 + i * u * 0.38f, top + u * 0.1f, x0 + i * u * 0.38f, bottom - u * 0.1f, u * 0.05f, sh(color, 0.25f))
        }
        rect(0f, top, w, u * 0.7f, sh(color, 0.12f))
        var x = 0f
        while (x < w) { d.drawArc(c(sh(color, 0.12f)), 0f, 180f, true, Offset(x, top + u * 0.4f), Size(u * 1.0f, u * 0.6f)); x += u * 1.0f }
    }
    fun oven(x: Float) {
        rect(x - u * 0.4f, 0f, u * 0.8f, fl - u * 2.9f, sh(BRICK, 0.15f))
        d.drawArc(c(BRICK), 180f, 180f, true, Offset(x - u * 1.5f, fl - u * 3.0f), Size(u * 3.0f, u * 3.0f)); rect(x - u * 1.5f, fl - u * 1.5f, u * 3.0f, u * 1.5f, BRICK)
        d.drawArc(SOOT, 180f, 180f, true, Offset(x - u * 0.7f, fl - u * 2.0f), Size(u * 1.4f, u * 1.1f)); d.drawRect(SOOT, Offset(x - u * 0.7f, fl - u * 1.46f), Size(u * 1.4f, u * 0.36f))
        d.drawOval(FIRE.copy(alpha = 0.7f + 0.2f * sin(clock * 3f)), Offset(x - u * 0.55f, fl - u * 1.4f), Size(u * 1.1f, u * 0.28f))
        light(x, fl - u * 1.4f, u * 3.6f, 1.1f)
        rect(x - u * 1.7f, fl - u * 1.1f, u * 3.4f, u * 0.14f, STONEWORK)
    }
    fun loaves(x: Float, y: Float, n: Int) { for (i in 0 until n) oval(x + i * u * 0.5f, y - u * 0.24f, u * 0.44f, u * 0.24f, Color(0xFFC98B4A)) }
    /** A basin in the floor; steam rises from it. */
    fun pool(x: Float, pw: Float, y: Float) {
        oval(x - pw / 2 - u * 0.25f, y - u * 0.75f, pw + u * 0.5f, u * 1.5f, STONEWORK)
        oval(x - pw / 2, y - u * 0.55f, pw, u * 1.1f, AQUA)
        d.drawOval(Color.White.copy(alpha = 0.25f), Offset(x - pw * 0.3f + sin(clock * 0.7f) * u * 0.2f, y - u * 0.2f), Size(pw * 0.4f, u * 0.2f))
        for (i in 0..3) {
            val p = (clock * 0.18f + i / 4f) % 1f
            d.drawCircle(Color.White.copy(alpha = (1f - p) * 0.32f), u * (0.25f + p * 0.45f), Offset(x - pw * 0.3f + i * pw * 0.2f + sin(p * 6f + i) * u * 0.15f, y - u * 0.5f - p * u * 2.6f))
        }
    }
    fun telescope(x: Float, by: Float) {
        line(x, by - u * 1.5f, x - u * 0.6f, by, u * 0.1f, TIMBER); line(x, by - u * 1.5f, x + u * 0.6f, by, u * 0.1f, TIMBER); line(x, by - u * 1.5f, x, by - u * 0.2f, u * 0.08f, TIMBER)
        line(x - u * 0.9f, by - u * 1.1f, x + u * 1.3f, by - u * 2.3f, u * 0.3f, GOLD); line(x + u * 1.0f, by - u * 2.14f, x + u * 1.3f, by - u * 2.3f, u * 0.4f, sh(GOLD, 0.2f))
        dot(x - u * 0.9f, by - u * 1.1f, u * 0.12f, IRON)
    }
    /** A horse box: a half door, and someone looking over it. */
    fun box(x: Float, sw: Float, coat: Color) {
        rect(x - sw / 2, fl - u * 2.7f, sw, u * 2.7f, sh(OAK, 0.45f))
        val nod = sin(clock * 0.9f + x) * u * 0.05f; val y = fl - u * 2.1f
        poly(coat, x - u * 0.3f, y + u * 0.8f, x - u * 0.2f, y - u * 0.2f + nod, x + u * 0.5f, y - u * 0.05f + nod, x + u * 0.56f, y + u * 0.22f + nod, x + u * 0.2f, y + u * 0.3f, x + u * 0.25f, y + u * 0.8f)
        poly(sh(coat, 0.3f), x - u * 0.22f, y - u * 0.16f + nod, x - u * 0.12f, y - u * 0.45f + nod, x - u * 0.02f, y - u * 0.16f + nod)
        dot(x + u * 0.22f, y + u * 0.02f + nod, u * 0.045f, TIMBER)
        rect(x - sw / 2, fl - u * 1.3f, sw, u * 1.3f, OAK)
        line(x - sw / 2, fl - u * 1.3f, x + sw / 2, fl, u * 0.07f, sh(OAK, 0.3f)); line(x + sw / 2, fl - u * 1.3f, x - sw / 2, fl, u * 0.07f, sh(OAK, 0.3f))
        rect(x - sw / 2 - u * 0.1f, fl - u * 2.8f, u * 0.2f, u * 2.8f, TIMBER); rect(x + sw / 2 - u * 0.1f, fl - u * 2.8f, u * 0.2f, u * 2.8f, TIMBER)
    }
    fun hay(x: Float, by: Float) { round(x - u * 0.8f, by - u * 0.8f, u * 1.6f, u * 0.8f, u * 0.2f, STRAW); for (i in 0..2) line(x - u * 0.6f, by - u * (0.2f + i * 0.2f), x + u * 0.6f, by - u * (0.2f + i * 0.2f), u * 0.03f, sh(STRAW, 0.2f)) }
    fun desk(x: Float, by: Float) {
        table(x, u * 2.6f, by, u * 1.2f, Color(0xFFB9B4AA))
        rect(x - u * 0.5f, by - u * 2.0f, u * 1.0f, u * 0.7f, IRON)
        d.drawRect(lerp(Color(0xFF9FD0E8), Color(0xFFCFE8F5), 0.5f + 0.5f * sin(clock * 0.8f + x)), Offset(x - u * 0.42f, by - u * 1.93f), Size(u * 0.84f, u * 0.56f))
        rect(x - u * 0.08f, by - u * 1.3f, u * 0.16f, u * 0.1f, IRON)
    }
    fun lockers(x: Float, n: Int) {
        for (i in 0 until n) {
            val lx = x + i * u * 0.9f
            rect(lx, fl - u * 3.0f, u * 0.82f, u * 3.0f, Color(0xFF6E7B7A)); rect(lx + u * 0.12f, fl - u * 2.7f, u * 0.58f, u * 0.1f, IRON); rect(lx + u * 0.12f, fl - u * 2.5f, u * 0.58f, u * 0.1f, IRON)
            dot(lx + u * 0.66f, fl - u * 1.5f, u * 0.05f, GOLD)
        }
    }
    /** A wide window onto the city: towers against the sky, their windows lit at night. */
    fun skyline(x: Float, y: Float, ww: Float, wh: Float) {
        rect(x - ww / 2 - u * 0.1f, y - u * 0.1f, ww + u * 0.2f, wh + u * 0.2f, IRON)
        d.drawRect(sky, Offset(x - ww / 2, y), Size(ww, wh)); stars(x - ww / 2, y, ww, wh * 0.5f, 6)
        val rnd = Random(seed + 5)
        var bx = x - ww / 2
        while (bx < x + ww / 2 - u * 0.3f) {
            val bw = minOf(u * (0.5f + rnd.nextFloat() * 0.5f), x + ww / 2 - bx); val bh = wh * (0.3f + rnd.nextFloat() * 0.5f)
            d.drawRect(lerp(Color(0xFF7D8894), Color(0xFF1E2433), t), Offset(bx, y + wh - bh), Size(bw, bh))
            if (t > 0.3f) for (k in 0..2) d.drawRect(LAMP.copy(alpha = t * 0.8f), Offset(bx + bw * 0.25f, y + wh - bh + bh * (0.15f + k * 0.25f)), Size(bw * 0.2f, bh * 0.08f))
            bx += bw + u * 0.06f
        }
        for (i in 1..2) line(x - ww / 2 + ww * i / 3f, y, x - ww / 2 + ww * i / 3f, y + wh, u * 0.06f, IRON)
    }

    // ------------------------------------------------------------------------------------------ under the open sky

    /** Sky, sun or moon, far hills, the ground of this world. */
    fun open(horizon: Float, hills: Boolean = true) {
        fl = h * horizon; dim = 1.0f
        d.drawRect(Brush.verticalGradient(listOf(lerp(sky, Color(0xFF3F7FC4), 0.35f * (1f - t)), sky, lerp(sky, Color(0xFFFFE2B4), 0.7f * (1f - t))), endY = fl), size = Size(w, fl))
        val dusk = ((4f * t * (1f - t)) - 0.35f).coerceAtLeast(0f) / 0.65f   // when the sun goes the sky burns: violet above, rose, then gold
        if (dusk > 0f) d.drawRect(Brush.verticalGradient(0f to Color(0xFF3F3A7A).copy(alpha = 0.75f * dusk), 0.45f to Color(0xFFB0567F).copy(alpha = 0.72f * dusk), 0.8f to Color(0xFFF58A5A).copy(alpha = 0.85f * dusk), 1f to Color(0xFFFFCB78).copy(alpha = 0.9f * dusk), endY = fl), size = Size(w, fl))
        stars(0f, 0f, w, fl * 0.8f, 46)
        val sun = Offset(w * 0.84f, u * 1.5f)
        d.drawCircle(Brush.radialGradient(listOf((if (t < 0.5f) Color(0xFFFFF0B8) else Color(0xFFBFD0FF)).copy(alpha = 0.55f), Color.Transparent), sun, u * 3.2f), u * 3.2f, sun)
        if (t < 0.5f) d.drawCircle(Color(0xFFFFF7DC), u * 0.55f, sun) else { d.drawCircle(Color(0xFFF2EFDF), u * 0.56f, sun); for ((dx, dy, r) in listOf(Triple(-0.2f, -0.12f, 0.12f), Triple(0.16f, 0.1f, 0.16f), Triple(-0.05f, 0.24f, 0.08f))) d.drawCircle(Color(0xFFD5D0BE), u * r, sun + Offset(u * dx, u * dy)) }
        for (i in 0..3) {   // clouds, slowly
            val x = ((i * 0.31f + clock * 0.004f * (1 + i % 2)) % 1.3f - 0.2f) * w; val y = u * (0.5f + (i * 1.7f) % 1.9f); val col = lerp(Color.White, Color(0xFF4A5578), t).copy(alpha = 0.72f - 0.3f * t)
            for ((dx, r) in listOf(0f to 0.34f, 0.45f to 0.5f, 0.95f to 0.42f, 1.4f to 0.28f)) d.drawCircle(col, u * r, Offset(x + dx * u, y - r * u * 0.5f)); d.drawRoundRect(col, Offset(x - u * 0.3f, y - u * 0.22f), Size(u * 2.0f, u * 0.26f), CornerRadius(u * 0.13f))
        }
        val haze = lerp(Color(0xFFB9D3E6), Color(0xFF26304E), t); val rnd = Random(seed + 2)
        if (hills) {
            // Three ranges, paler the farther; on the middle one a castle keeps watch.
            for (range in 0..1) d.drawPath(Path().apply { moveTo(-u, fl); var x = -u; while (x < w + u * 2) { lineTo(x + u * 0.9f, fl - u * (2.7f - range * 0.9f) * (0.55f + rnd.nextFloat() * 0.5f)); x += u * 1.7f; lineTo(x, fl - u * (0.9f - range * 0.3f)) }; lineTo(w + u * 2, fl); close() }, Brush.verticalGradient(listOf(lerp(haze, c(Color(0xFF6E86A8)), 0.3f + range * 0.35f), haze), fl - u * 2.7f, fl))
            val kx = w * 0.27f; val ky = fl - u * 1.0f; val far = lerp(haze, c(Color(0xFF55647F)), 0.75f)
            if (land.pines) { for ((dx, tw, th) in listOf(Triple(-0.6f, 0.3f, 1.1f), Triple(0f, 0.42f, 1.7f), Triple(0.55f, 0.3f, 1.2f))) { d.drawRect(far, Offset(kx + u * (dx - tw / 2), ky - u * th), Size(u * tw, u * th)); d.drawPath(Path().apply { moveTo(kx + u * (dx - tw * 0.7f), ky - u * th); lineTo(kx + u * dx, ky - u * (th + 0.6f)); lineTo(kx + u * (dx + tw * 0.7f), ky - u * th); close() }, far) }
                d.drawRect(far, Offset(kx - u * 0.6f, ky - u * 0.6f), Size(u * 1.2f, u * 0.7f)); if (t > 0.3f) for (i in -1..1) d.drawCircle(LAMP.copy(alpha = t), u * 0.05f, Offset(kx + i * u * 0.5f, ky - u * 0.8f)) }
            oval(-w * 0.2f, fl - u * 1.2f, w * 0.8f, u * 2.6f, lerp(land.leaf, Color(0xFF9CCBE8), 0.4f)); oval(w * 0.4f, fl - u * 0.8f, w * 0.9f, u * 1.8f, lerp(land.leaf, Color(0xFF9CCBE8), 0.22f))
        }
        d.drawRect(Brush.verticalGradient(listOf(haze.copy(alpha = 0f), haze.copy(alpha = 0.5f)), fl - u * 0.9f, fl), Offset(0f, fl - u * 0.9f), Size(w, u * 0.9f))
        d.drawRect(Brush.verticalGradient(listOf(c(lerp(land.far, land.leafLight, 0.3f)), c(land.near), c(sh(land.near, 0.16f))), startY = fl, endY = h), Offset(0f, fl), Size(w, h - fl))
        repeat(130) { val q = rnd.nextFloat(); val y = fl + (h - fl) * q * q; val k = 0.3f + 0.8f * (y - fl) / (h - fl); val x = rnd.nextFloat() * w; val sway = sin(clock * 1.2f + x) * u * 0.02f; line(x, y, x + u * 0.07f * k + sway, y - u * 0.26f * k, u * 0.045f * k, if (it % 3 == 0) land.leafLight else land.tuft); if (land.flowers && it % 11 == 0) dot(x, y - u * 0.2f * k, u * 0.07f * k, DYES[it % DYES.size]) }
    }
    /** Cobbles instead of grass. */
    fun paved() {
        rect(0f, fl, w, h - fl, land.path)
        val rnd = Random(seed + 9)
        repeat(46) { val y = fl + rnd.nextFloat() * (h - fl); val k = 0.5f + (y - fl) / (h - fl); oval(rnd.nextFloat() * w, y, u * 0.5f * k, u * 0.2f * k, sh(land.path, 0.1f)) }
    }
    /** The same scene under other colours: sand, or snow. */
    private fun under(l: Land, white: Boolean, horizon: Float) { fl = h * horizon; dim = 1f; Scene(d, t, clock, seed, l, white).open(horizon, hills = false) }

    /** Rock that hangs down or stands up: ragged, lit on one side. [up]: from the floor. */
    private fun spike(x: Float, base: Float, half: Float, long: Float, rock: Color, up: Boolean) { val s = if (up) -1f else 1f
        d.drawPath(Path().apply { moveTo(x - half, base); quadraticTo(x - half * 0.35f, base + s * long * 0.35f, x + half * 0.05f, base + s * long); quadraticTo(x + half * 0.3f, base + s * long * 0.4f, x + half, base); close() }, across(rock, x - half, x + half))
        for (q in listOf(0.16f, 0.34f)) line(x - half * (0.72f - q), base + s * long * q, x + half * (0.62f - q), base + s * long * (q + 0.04f), u * 0.03f, sh(rock, 0.25f)) }
    /** Crystals that glow by themselves. */
    private fun crystals(x: Float, by: Float, k: Float, color: Color) { val o = Offset(x, by - k * 0.5f); val beat = 0.85f + 0.15f * sin(clock * 1.1f + x)
        d.drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.5f * beat), Color.Transparent), o, k * 2.6f), k * 2.6f, o)
        for ((dx, tall, lean) in listOf(Triple(-0.42f, 0.7f, -0.28f), Triple(0.4f, 0.82f, 0.24f), Triple(0f, 1.3f, 0.02f))) { val bx = x + dx * k; val hw = k * 0.19f; val tx = bx + lean * k; val ty = by - tall * k
            val left = Path().apply { moveTo(bx - hw, by); lineTo(tx - hw, ty + k * 0.24f); lineTo(tx, ty); lineTo(tx, by); close() }; val right = Path().apply { moveTo(tx, by); lineTo(tx, ty); lineTo(tx + hw, ty + k * 0.24f); lineTo(bx + hw, by); close() }
            d.drawPath(left, lerp(color, Color.White, 0.42f)); d.drawPath(right, lerp(color, Color(0xFF101830), 0.22f)); d.drawLine(Color.White.copy(alpha = 0.7f * beat), Offset(tx, ty), Offset(tx, by), u * 0.025f) } }

    /** Deep under the hill: a hall of stone, a still pool, crystals for light. */
    fun cave() {
        fl = h * 0.66f; dim = 0.35f; val rock = Color(0xFF4C5068); val rnd = Random(seed + 21); val glow = listOf(Color(0xFF58D6E8), Color(0xFFB183F2), Color(0xFF6FE0A4))[Math.floorMod(seed, 3)]; val other = listOf(Color(0xFFB183F2), Color(0xFF58D6E8), Color(0xFFFFC66B))[Math.floorMod(seed, 3)]
        d.drawRect(Brush.verticalGradient(listOf(Color(0xFF12131F), Color(0xFF262A40), Color(0xFF191B2A)))); val eye = Offset(w * 0.52f, fl - u * 1.6f)
        d.drawRect(Brush.radialGradient(listOf(lerp(glow, Color.White, 0.25f).copy(alpha = 0.42f), glow.copy(alpha = 0.14f), Color.Transparent), eye, w * 0.42f))
        for (range in 0..2) { val col = lerp(Color(0xFF39405C), rock, range / 2.4f); val gap = w * (0.16f + range * 0.11f)   // walls that draw back towards the light
            for (side in listOf(-1f, 1f)) d.drawPath(Path().apply { val ex = if (side < 0) 0f else w; moveTo(ex, 0f); val x0 = w * 0.52f + side * gap; lineTo(x0 + side * u * 0.5f, 0f); var y = 0f; while (y < fl + u * 0.3f) { lineTo(x0 + side * u * (rnd.nextFloat() * 1.1f - 0.2f), y); y += u * 0.7f }; lineTo(x0 + side * u * 0.2f, fl + u * 0.4f); lineTo(ex, fl + u * 0.4f); close() },
                Brush.horizontalGradient(if (side < 0) listOf(c(sh(col, 0.42f)), c(li(col, 0.06f))) else listOf(c(li(col, 0.06f)), c(sh(col, 0.42f))), if (side < 0) 0f else w * 0.52f + gap, if (side < 0) w * 0.52f - gap else w)) }
        d.drawRect(Brush.verticalGradient(listOf(c(lerp(rock, glow, 0.16f)), c(sh(rock, 0.2f)), c(sh(rock, 0.5f))), fl, h), Offset(0f, fl), Size(w, h - fl))
        repeat(26) { val q = rnd.nextFloat(); val y = fl + (h - fl) * q; oval(rnd.nextFloat() * w, y, u * (0.4f + q), u * (0.1f + q * 0.16f), if (it % 2 == 0) sh(rock, 0.34f) else li(rock, 0.05f)) }
        // The pool holds the light of the hall; now and then a drop falls into it.
        val px = w * 0.52f; val py = fl + u * 0.75f; d.drawOval(Brush.radialGradient(listOf(lerp(glow, Color.White, 0.35f).copy(alpha = 0.85f), lerp(glow, Color(0xFF14304A), 0.6f), Color(0xFF14233A)), Offset(px, py), w * 0.2f), Offset(px - w * 0.19f, py - u * 0.5f), Size(w * 0.38f, u))
        val p = (clock * 0.45f) % 1f; d.drawOval(Color.White.copy(alpha = (1f - p) * 0.5f), Offset(px - u * 1.7f * p, py - u * 0.36f * p), Size(u * 3.4f * p, u * 0.72f * p), style = Stroke(u * 0.03f)); if (p > 0.8f) d.drawLine(Color.White.copy(alpha = 0.6f), Offset(px, py * (p - 0.8f) * 5f), Offset(px, py * (p - 0.8f) * 5f + u * 0.2f), u * 0.03f)
        for (i in 0..13) { val x = w * (i + rnd.nextFloat() * 0.8f) / 14f; val near = i % 3 == 0; spike(x, -u * 0.1f, u * (if (near) 0.42f else 0.26f), u * ((if (near) 1.5f else 0.8f) + rnd.nextFloat() * 1.3f), if (near) sh(rock, 0.22f) else rock, up = false) }
        crystals(w * 0.2f, fl + u * 0.45f, u * 1.05f, glow); crystals(w * 0.82f, fl + u * 0.8f, u * 1.3f, other); crystals(w * 0.7f, fl + u * 0.15f, u * 0.6f, glow)
        for ((x, k) in listOf(0.05f to 1.5f, 0.3f to 0.8f, 0.94f to 1.9f)) spike(w * x, fl + u * (0.5f + k * 0.5f), u * 0.5f * k, u * 1.5f * k, sh(rock, 0.12f), up = true)
        for (i in 0..3) { val x = w * (0.36f + i * 0.022f); val y = fl + u * (1.9f + (i % 2) * 0.2f); val r = u * (0.16f + (i % 3) * 0.05f); line(x, y, x, y - r * 1.8f, r * 0.4f, LINEN); d.drawArc(lerp(other, Color.White, 0.15f), 180f, 180f, true, Offset(x - r, y - r * 2.7f), Size(r * 2, r * 1.9f)); d.drawCircle(Brush.radialGradient(listOf(other.copy(alpha = 0.35f), Color.Transparent), Offset(x, y - r * 2), r * 4), r * 4, Offset(x, y - r * 2)) }
        for (i in 0..9) d.drawCircle(lerp(glow, Color.White, 0.5f).copy(alpha = 0.25f + 0.45f * abs(sin(clock * 0.9f + i * 1.7f))), u * 0.045f, Offset(w * ((i * 0.107f + clock * 0.004f) % 1f), fl - u * (0.2f + (i * 1.37f) % 3.6f) + sin(clock * 0.5f + i) * u * 0.2f))
    }

    /** Beneath a sky ship: no sea, but islands that hang in the air and banks of cloud, the nearer the larger. */
    private fun depths(deck: Float, sway: Float) {
        d.drawRect(Brush.verticalGradient(listOf(lerp(sky, Color(0xFFFFE2B4), 0.35f * (1f - t)), c(Color(0xFF9FB6CF)), c(Color(0xFF6C86AE))), fl - u * 0.2f, deck), Offset(0f, fl - u * 0.2f), Size(w, deck - fl + u * 1.2f))
        for ((k, spot) in listOf(Triple(0.13f, 0.05f, 1.5f), Triple(0.60f, -0.22f, 0.9f), Triple(0.93f, 0.30f, 1.2f)).withIndex()) { val r = u * spot.third; val x = w * spot.first; val y = fl + u * 1.2f * spot.second + sin(clock * 0.5f + k) * u * 0.08f
            d.drawPath(Path().apply { moveTo(x - r, y); lineTo(x - r * 0.62f, y + r * 0.5f); lineTo(x - r * 0.3f, y + r * 0.62f); lineTo(x - r * 0.05f, y + r * 1.25f); lineTo(x + r * 0.28f, y + r * 0.6f); lineTo(x + r * 0.7f, y + r * 0.42f); lineTo(x + r, y); close() }, c(lerp(Color(0xFF8A7C70), sky, 0.28f)))
            d.drawPath(Path().apply { moveTo(x - r * 1.04f, y + r * 0.06f); quadraticTo(x - r * 0.5f, y - r * 0.42f, x, y - r * 0.2f); quadraticTo(x + r * 0.55f, y - r * 0.5f, x + r * 1.04f, y + r * 0.06f); close() }, c(lerp(land.leaf, sky, 0.22f)))
            if (k != 1) d.drawLine(Color.White.copy(alpha = 0.55f * (1f - t * 0.5f)), Offset(x + r * 0.45f, y + r * 0.1f), Offset(x + r * 0.45f, y + r * 1.9f), u * 0.07f, StrokeCap.Round) }
        for (row in 0..3) { val y = fl + (deck - fl) * (0.34f + row * 0.24f) + sway * (0.3f + row * 0.3f); val r = u * (0.34f + row * 0.17f); val step = r * 1.5f; val shift = (clock * (0.05f + row * 0.04f) * u) % (step * 4)
            val col = lerp(lerp(Color.White, Color(0xFFFFE3C8), 0.35f), Color(0xFF39456B), t * 0.85f).copy(alpha = 0.5f + row * 0.13f); var x = -step * 4 + shift; var n = 0
            while (x < w + step * 2) { d.drawCircle(col, r * (0.8f + 0.45f * sin((n % 4) * 1.7f + row)), Offset(x, y)); x += step; n++ }; d.drawRect(col, Offset(0f, y), Size(w, r * 2.4f)) } }
    /** On deck, the sea all around, wind in the sail. */
    fun ship() {
        open(0.4f, hills = false); val sway = sin(clock * 0.7f) * u * 0.1f; val deck = h - u * 2.5f
        if (land.aloft) depths(deck, sway) else {
        d.drawRect(Brush.verticalGradient(listOf(c(lerp(AQUA, sky, 0.55f)), c(lerp(AQUA, Color(0xFF1E5A86), 0.45f)), c(lerp(AQUA, Color(0xFF12395C), 0.75f))), fl, deck), Offset(0f, fl - u * 0.12f), Size(w, deck - fl + u))
        val isle = lerp(land.leaf, sky, 0.55f); d.drawPath(Path().apply { moveTo(w * 0.06f, fl); quadraticTo(w * 0.12f, fl - u * 1.0f, w * 0.17f, fl - u * 0.7f); quadraticTo(w * 0.2f, fl - u * 1.5f, w * 0.24f, fl - u * 0.6f); quadraticTo(w * 0.28f, fl - u * 0.4f, w * 0.31f, fl); close() }, c(isle, 0.6f))
        val sun = w * 0.84f; for (i in 0..9) { val q = i / 9f; val half = u * (0.3f + q * 0.9f) * (0.8f + 0.2f * sin(clock * 2f + i)); val y = fl + (deck - fl) * (0.06f + q * 0.8f); d.drawLine((if (t < 0.5f) Color(0xFFFFF3C4) else Color(0xFFD5DEFF)).copy(alpha = 0.55f - q * 0.3f), Offset(sun - half, y), Offset(sun + half, y), u * 0.05f, StrokeCap.Round) }
        for (row in 0..3) { val y = fl + (deck - fl) * (0.16f + row * 0.24f) + sway * 0.6f; val step = u * (0.9f + row * 0.5f); val shift = (clock * (0.12f + row * 0.05f) * u) % (step * 2)   // waves, larger the nearer
            d.drawPath(Path().apply { moveTo(-step * 2 + shift, y); var x = -step * 2 + shift; while (x < w + step * 2) { quadraticTo(x + step * 0.5f, y - u * (0.1f + row * 0.07f), x + step, y); quadraticTo(x + step * 1.5f, y + u * (0.06f + row * 0.05f), x + step * 2, y); x += step * 2 } }, Color.White.copy(alpha = (0.2f + row * 0.07f) * (1f - t * 0.55f)), style = Stroke(u * 0.045f)) } }
        if (t < 0.7f) for (i in 0..3) { val x = w * ((0.12f + i * 0.17f + clock * 0.006f * (1 + i % 2)) % 1f); val y = u * (1.4f + (i * 0.8f) % 1.7f); val f = sin(clock * 5f + i) * u * 0.1f; d.drawPath(Path().apply { moveTo(x - u * 0.3f, y - f); quadraticTo(x - u * 0.12f, y - u * 0.16f, x, y); quadraticTo(x + u * 0.12f, y - u * 0.16f, x + u * 0.3f, y - f) }, c(LINEN), style = Stroke(u * 0.055f, cap = StrokeCap.Round)) }
        // The rail and the deck run towards you.
        rect(0f, deck - u * 0.95f, w, u * 0.2f, TIMBER); line(0f, deck - u * 0.95f, w, deck - u * 0.95f, u * 0.04f, li(TIMBER, 0.3f)); var x = u * 0.35f; while (x < w) { round(x, deck - u * 0.8f, u * 0.2f, u * 0.9f, u * 0.08f, OAK); x += u * 0.95f }
        d.drawRect(Brush.verticalGradient(listOf(c(sh(PLANKS, 0.24f)), c(PLANKS), c(li(PLANKS, 0.08f))), deck, h), Offset(0f, deck), Size(w, h - deck)); for (i in 0..18) { val a = w * i / 18f; line(a, deck, w / 2 + (a - w / 2) * 1.8f, h, u * 0.035f, sh(PLANKS, 0.36f)) }; rect(0f, deck - u * 0.02f, w, u * 0.16f, sh(TIMBER, 0.15f))
        // The mast with its yard, a full sail and the shrouds.
        val mx = w * 0.3f; val top = -u * 0.4f; val belly = u * (0.75f + 0.12f * sin(clock * 1.1f)); for (i in -2..2) if (i != 0) line(mx, u * 0.4f, mx + i * u * 1.15f, deck - u * 0.85f, u * 0.03f, sh(STRAW, 0.42f)); for (i in 1..5) { val q = i / 6f; line(mx - u * 2.3f * q, u * 0.4f + (deck - u * 1.25f) * q, mx - u * 1.15f * q, u * 0.4f + (deck - u * 1.25f) * q, u * 0.022f, sh(STRAW, 0.42f)) }
        d.drawPath(Path().apply { moveTo(mx - u * 2.0f, u * 0.75f); lineTo(mx + u * 2.2f, u * 0.75f); quadraticTo(mx + u * 2.2f + belly, u * 1.9f, mx + u * 2.0f, u * 3.1f); quadraticTo(mx + u * 0.2f, u * 2.65f, mx - u * 1.9f, u * 3.1f); quadraticTo(mx - u * 2.0f + belly * 0.5f, u * 1.9f, mx - u * 2.0f, u * 0.75f); close() }, across(LINEN, mx - u * 2.2f, mx + u * 2.7f))
        val dye = DYES[Math.floorMod(seed, DYES.size)]; for (q in listOf(0.22f, 0.62f)) d.drawPath(Path().apply { val a = mx - u * 2.0f + u * 4.2f * q; moveTo(a, u * 0.75f); lineTo(a + u * 0.6f, u * 0.75f); quadraticTo(a + u * 0.6f + belly * q, u * 1.9f, a + u * 0.55f, u * 2.86f); lineTo(a, u * 2.84f); quadraticTo(a + belly * q, u * 1.9f, a, u * 0.75f); close() }, c(dye).copy(alpha = 0.85f))
        d.drawRect(across(TIMBER, mx - u * 0.2f, mx + u * 0.2f), Offset(mx - u * 0.18f, top), Size(u * 0.36f, deck + u * 0.5f - top)); line(mx - u * 2.3f, u * 0.68f, mx + u * 2.5f, u * 0.68f, u * 0.2f, TIMBER); oval(mx - u * 0.42f, deck + u * 0.36f, u * 0.84f, u * 0.26f, sh(TIMBER, 0.3f))
        // The wheel, and what one has on deck.
        val wx = w * 0.72f; val wy = deck - u * 0.45f; val turn = sin(clock * 0.5f) * 0.5f; poly(OAK, wx - u * 0.24f, deck + u * 0.9f, wx - u * 0.14f, wy, wx + u * 0.14f, wy, wx + u * 0.24f, deck + u * 0.9f)
        for (i in 0..7) { val a = turn + i * 0.7854f; line(wx, wy, wx + cos(a) * u * 0.98f, wy + sin(a) * u * 0.98f, u * 0.09f, OAK); dot(wx + cos(a) * u * 0.98f, wy + sin(a) * u * 0.98f, u * 0.08f, li(OAK, 0.2f)) }; d.drawCircle(c(TIMBER), u * 0.7f, Offset(wx, wy), style = Stroke(u * 0.15f)); d.drawCircle(c(GOLD), u * 0.7f, Offset(wx, wy), style = Stroke(u * 0.035f)); dot(wx, wy, u * 0.17f, GOLD)
        keg(w * 0.9f, deck + u * 1.15f, u * 0.46f); crate(w * 0.1f, deck + u * 1.35f); for (i in 0..2) d.drawOval(c(sh(STRAW, 0.12f + i * 0.08f)), Offset(w * 0.5f - u * (0.62f - i * 0.14f), deck + u * (0.72f - i * 0.09f)), Size(u * (1.24f - i * 0.28f), u * (0.42f - i * 0.08f)), style = Stroke(u * 0.09f))
        val lx = mx + u * 0.62f; line(mx, deck - u * 1.9f, lx, deck - u * 1.9f, u * 0.06f, IRON); round(lx - u * 0.14f, deck - u * 1.82f, u * 0.28f, u * 0.42f, u * 0.08f, IRON); d.drawCircle(FLAME, u * 0.1f, Offset(lx, deck - u * 1.6f)); light(lx, deck - u * 1.6f, u * 2.2f)
    }

    /** Dunes to the horizon, a well under palms, something old half in the sand. */
    fun desert() {
        val sand = Color(0xFFDDB878); under(land.copy(near = sand, far = Color(0xFFE8CB95), path = Color(0xFFEFD7A4), leaf = Color(0xFFD9B274), leafLight = Color(0xFFF0D6A0), tuft = Color(0xFFC49D5E), flowers = false, pines = false), false, 0.5f)
        val rnd = Random(seed + 31); val haze = lerp(Color(0xFFF3DDB0), sky, 0.25f)
        for (i in 0..1) { val x = w * (0.2f + i * 0.2f); val k = u * (1.5f - i * 0.5f); poly(lerp(sand, haze, 0.55f), x - k, fl + u * 0.1f, x, fl - k * 0.95f, x + k * 0.2f, fl + u * 0.1f); poly(lerp(sh(sand, 0.24f), haze, 0.45f), x, fl - k * 0.95f, x + k, fl + u * 0.1f, x + k * 0.2f, fl + u * 0.1f) }   // tombs of kings nobody remembers
        for (r in 0..3) { val y = fl + u * (0.1f + r * r * 0.42f + r * 0.3f); val tall = u * (0.7f + r * 0.35f); val x0 = w * (rnd.nextFloat() * 0.5f - 0.1f); val lw = w * (0.8f + rnd.nextFloat() * 0.3f); val crest = x0 + lw * (0.35f + rnd.nextFloat() * 0.25f)
            for ((a, b) in listOf(x0 to x0 + lw, x0 - lw * 0.94f to x0 + lw * 0.06f, x0 + lw * 0.9f to x0 + lw * 1.9f)) { val cr = a + (crest - x0); d.drawPath(Path().apply { moveTo(a, y + tall); quadraticTo(a + (cr - a) * 0.6f, y + tall * 0.7f, cr, y); quadraticTo(cr + (b - cr) * 0.3f, y + tall * 0.75f, b, y + tall); lineTo(b, h); lineTo(a, h); close() }, Brush.verticalGradient(listOf(c(lerp(li(sand, 0.24f), haze, 0.4f - r * 0.12f)), c(sand), c(sh(sand, 0.08f))), y, y + tall * 2.4f))
                d.drawPath(Path().apply { moveTo(cr, y); quadraticTo(cr + (b - cr) * 0.3f, y + tall * 0.75f, b, y + tall); lineTo(cr + (b - cr) * 0.1f, y + tall); quadraticTo(cr - u * 0.3f, y + tall * 0.5f, cr, y); close() }, Brush.verticalGradient(listOf(c(sh(sand, 0.26f)).copy(alpha = 0.6f), c(sh(sand, 0.2f)).copy(alpha = 0f)), y, y + tall)) } }
        for (i in 0..13) { val y = h - u * (0.2f + (i % 7) * 0.24f); val x = rnd.nextFloat() * w; d.drawPath(Path().apply { moveTo(x, y); quadraticTo(x + u * 0.6f, y - u * 0.1f, x + u * 1.3f, y) }, c(sh(sand, 0.14f)), style = Stroke(u * 0.035f, cap = StrokeCap.Round)) }
        // The well.
        val ox = w * 0.76f; val oy = fl + u * 2.1f; d.drawOval(Brush.verticalGradient(listOf(c(lerp(AQUA, sky, 0.4f)), c(sh(AQUA, 0.2f))), oy - u * 0.35f, oy + u * 0.35f), Offset(ox - u * 1.7f, oy - u * 0.32f), Size(u * 3.4f, u * 0.7f)); d.drawOval(c(Color(0xFF8FA45A)), Offset(ox - u * 1.8f, oy - u * 0.36f), Size(u * 3.6f, u * 0.78f), style = Stroke(u * 0.12f))
        for ((dx, tall) in listOf(-1.25f to 2.9f, 1.15f to 3.5f)) { val bx = ox + dx * u; val by = oy - u * 0.1f; val lean = -dx * 0.42f * u; val tx = bx + lean; val ty = by - tall * u; val bark = Color(0xFF8B6540)
            d.drawPath(Path().apply { moveTo(bx, by); quadraticTo(bx - lean * 0.4f, by - tall * u * 0.5f, tx, ty) }, c(bark), style = Stroke(u * 0.24f, cap = StrokeCap.Round)); for (i in 1..6) { val q = i / 7f; val yy = by - tall * u * q; val xx = (1 - q) * (1 - q) * bx + 2 * q * (1 - q) * (bx - lean * 0.4f) + q * q * tx; line(xx - u * 0.1f, yy, xx + u * 0.1f, yy + u * 0.03f, u * 0.03f, sh(bark, 0.35f)) }
            for (i in 0..6) { val a = 3.1416f + i * 0.5236f; val sw = sin(clock * 0.9f + i) * u * 0.07f; val ex = tx + cos(a) * u * 1.35f; val ey = ty + sin(a) * u * 0.55f + u * 0.5f + sw; d.drawPath(Path().apply { moveTo(tx, ty); quadraticTo(tx + cos(a) * u * 0.7f, ty + sin(a) * u * 0.95f - u * 0.15f, ex, ey); quadraticTo(tx + cos(a) * u * 0.6f, ty + sin(a) * u * 0.5f + u * 0.05f, tx, ty); close() }, c(if (i % 2 == 0) Color(0xFF5F8F45) else Color(0xFF7DAA55))) }; for (i in -1..1) dot(tx + i * u * 0.14f, ty + u * 0.16f, u * 0.09f, Color(0xFF7A4B2A)) }
        // A head of stone, asleep for a thousand years.
        val sx = w * 0.2f; val sy = h - u * 1.15f; val st = Color(0xFFC9A873); d.drawPath(Path().apply { moveTo(sx - u * 1.1f, sy); quadraticTo(sx - u * 1.3f, sy - u * 1.9f, sx, sy - u * 2.0f); quadraticTo(sx + u * 1.0f, sy - u * 1.95f, sx + u * 0.95f, sy - u * 1.0f); lineTo(sx + u * 1.15f, sy - u * 0.62f); lineTo(sx + u * 0.9f, sy - u * 0.5f); lineTo(sx + u * 0.85f, sy); close() }, across(st, sx - u * 1.2f, sx + u * 1.1f))
        for (i in 0..3) line(sx - u * (0.95f - i * 0.12f), sy - u * 0.2f, sx - u * (0.75f - i * 0.22f), sy - u * (1.55f + i * 0.09f), u * 0.05f, sh(st, 0.25f)); line(sx + u * 0.3f, sy - u * 1.12f, sx + u * 0.72f, sy - u * 1.1f, u * 0.07f, sh(st, 0.5f)); line(sx + u * 0.42f, sy - u * 0.32f, sx + u * 0.86f, sy - u * 0.34f, u * 0.05f, sh(st, 0.45f)); oval(sx - u * 1.7f, sy - u * 0.16f, u * 3.2f, u * 0.5f, li(sand, 0.06f))
    }

    /** High in the mountains: peaks above the clouds, a path between snow and drop. */
    fun pass() {
        val ice = Color(0xFFEFF5FC); val rock = Color(0xFF77829A); under(land.copy(near = Color(0xFFE6EEF7), far = Color(0xFFD5E1EF), path = Color(0xFFC9D4E2), leaf = Color(0xFF7D95A0), leafLight = Color(0xFFD9E5F0), tuft = Color(0xFFC4D2E0), flowers = false, pines = true), true, 0.6f)
        val rnd = Random(seed + 41); val haze = lerp(Color(0xFFCFDFEE), sky, 0.45f)
        for (range in 0..2) { val col = lerp(haze, rock, 0.3f + range * 0.28f); val n = 4 - range; for (i in 0..n) { val x = w * ((i + 0.2f + rnd.nextFloat() * 0.6f) / (n + 1)); val tall = u * (4.4f - range * 0.95f) * (0.72f + rnd.nextFloat() * 0.32f); val half = tall * 0.78f; val foot = fl + u * 0.2f; val py = foot - tall
            poly(col, x - half, foot, x, py, x + half, foot); poly(sh(col, 0.2f), x, py, x + half, foot, x + half * 0.18f, foot, x + half * 0.1f, foot - tall * 0.5f)
            val cap = 0.36f; d.drawPath(Path().apply { moveTo(x, py); lineTo(x - half * cap, py + tall * cap); lineTo(x - half * cap * 0.6f, py + tall * cap * 0.8f); lineTo(x - half * cap * 0.3f, py + tall * cap * 1.12f); lineTo(x, py + tall * cap * 0.82f); lineTo(x + half * cap * 0.36f, py + tall * cap * 1.15f); lineTo(x + half * cap * 0.62f, py + tall * cap * 0.82f); lineTo(x + half * cap, py + tall * cap); close() }, c(lerp(ice, haze, 0.35f - range * 0.15f))) }
            for (i in 0..3) { val cx = ((i * 0.29f + range * 0.13f + clock * 0.005f) % 1.3f - 0.15f) * w; val o = Offset(cx, fl - u * (0.5f - range * 0.2f)); d.drawOval(Brush.radialGradient(listOf(c(Color.White).copy(alpha = 0.55f), Color.Transparent), o, u * 2f), Offset(o.x - u * 2f, o.y - u * 0.5f), Size(u * 4f, u)) } }
        d.drawPath(Path().apply { moveTo(0f, fl + u * 0.3f); quadraticTo(w * 0.25f, fl - u * 0.15f, w * 0.5f, fl + u * 0.35f); quadraticTo(w * 0.8f, fl + u * 0.1f, w, fl + u * 0.4f); lineTo(w, h); lineTo(0f, h); close() }, Brush.verticalGradient(listOf(c(ice), c(Color(0xFFDCE7F3)), c(Color(0xFFBECDE0))), fl, h))
        d.drawPath(Path().apply { moveTo(w * 0.52f, fl + u * 0.36f); cubicTo(w * 0.66f, fl + u * 0.9f, w * 0.34f, fl + u * 1.3f, w * 0.36f, h); lineTo(w * 0.62f, h); cubicTo(w * 0.5f, fl + u * 1.5f, w * 0.7f, fl + u * 0.9f, w * 0.535f, fl + u * 0.36f); close() }, c(Color(0xFFAFBCCD)))
        val firs = Scene(d, t, clock, seed, land.copy(leaf = Color(0xFF9DB4BE)), true); firs.dim = 1f; for ((x, y, k) in listOf(Triple(0.08f, 0.9f, 1.0f), Triple(0.17f, 0.6f, 0.65f), Triple(0.9f, 1.0f, 1.15f), Triple(0.8f, 0.6f, 0.6f))) firs.tree(w * x, fl + u * y, u * k, pine = true)
        // A pile of stones with a lantern shows the way; prayer flags in the wind.
        val kx = w * 0.7f; val ky = fl + u * 1.75f; shadow(kx, ky, u * 0.7f); for ((i, r) in listOf(0.62f, 0.5f, 0.38f, 0.27f).withIndex()) { round(kx - r * u, ky - u * (0.34f + i * 0.31f), r * u * 2, u * 0.35f, u * 0.16f, if (i % 2 == 0) rock else li(rock, 0.12f)); d.drawLine(c(ice), Offset(kx - r * u * 0.7f, ky - u * (0.34f + i * 0.31f)), Offset(kx + r * u * 0.7f, ky - u * (0.34f + i * 0.31f)), u * 0.07f, StrokeCap.Round) }
        round(kx - u * 0.16f, ky - u * 1.72f, u * 0.32f, u * 0.44f, u * 0.08f, IRON); d.drawCircle(FLAME, u * 0.11f, Offset(kx, ky - u * 1.5f)); light(kx, ky - u * 1.5f, u * 2.4f)
        val a = Offset(w * 0.22f, fl - u * 1.5f); val b = Offset(kx, ky - u * 1.75f); line(a.x, fl + u * 1.0f, a.x, a.y, u * 0.1f, TIMBER); val mid = Offset((a.x + b.x) / 2, maxOf(a.y, b.y) + u * 0.5f); d.drawPath(Path().apply { moveTo(a.x, a.y); quadraticTo(mid.x, mid.y, b.x, b.y) }, c(TIMBER), style = Stroke(u * 0.03f))
        for (i in 1..9) { val q = i / 10f; val x = (1 - q) * (1 - q) * a.x + 2 * q * (1 - q) * mid.x + q * q * b.x; val y = (1 - q) * (1 - q) * a.y + 2 * q * (1 - q) * mid.y + q * q * b.y; val wind = sin(clock * 3f + i) * u * 0.09f; poly(DYES[i % DYES.size], x - u * 0.15f, y, x + u * 0.17f, y, x + u * 0.17f + wind, y + u * 0.36f, x - u * 0.15f + wind, y + u * 0.36f) }
    }

    /** Quay, crane and a ship at her ropes; the lighthouse turns out there. */
    fun harbour() {
        open(0.4f, hills = false); val quay = h - u * 2.4f; val rnd = Random(seed + 51)
        for (i in 0..5) farHouse(w * (0.03f + i * 0.085f), u * 0.95f, u * (0.8f + (i % 3) * 0.3f), listOf(BRICK, Color(0xFF5E7184), Color(0xFF9A6A4A))[i % 3])
        d.drawRect(Brush.verticalGradient(listOf(c(lerp(AQUA, sky, 0.5f)), c(lerp(AQUA, Color(0xFF1D4E70), 0.55f))), fl, quay), Offset(0f, fl - u * 0.1f), Size(w, quay - fl + u * 0.2f))
        for (i in 0..13) { val x = rnd.nextFloat() * w; val y = fl + (quay - fl) * rnd.nextFloat(); val s = sin(clock * 1.1f + i) * u * 0.15f; d.drawLine(Color.White.copy(alpha = 0.22f * (1f - t * 0.5f)), Offset(x + s, y), Offset(x + s + u * (0.5f + (y - fl) / u * 0.2f), y), u * 0.045f, StrokeCap.Round) }
        // The mole with its light.
        val mx = w * 0.9f; poly(sh(STONEWORK, 0.18f), w * 0.72f, fl + u * 0.24f, w * 0.75f, fl - u * 0.08f, w, fl - u * 0.12f, w, fl + u * 0.24f); val lt = fl - u * 2.5f
        for (i in 0..4) { val a = i / 5f; val b = (i + 1) / 5f; val half = { q: Float -> u * (0.26f + 0.16f * q) }; val y0 = lt + (fl - lt) * a; val y1 = lt + (fl - lt) * b; poly(if (i % 2 == 0) LINEN else DYES[0], mx - half(a), y0, mx + half(a), y0, mx + half(b), y1, mx - half(b), y1) }
        rect(mx - u * 0.36f, lt - u * 0.08f, u * 0.72f, u * 0.1f, IRON); d.drawRect(lerp(Color(0xFFDCEFF5), FLAME, t), Offset(mx - u * 0.2f, lt - u * 0.46f), Size(u * 0.4f, u * 0.4f)); poly(DYES[0], mx - u * 0.32f, lt - u * 0.46f, mx, lt - u * 0.82f, mx + u * 0.32f, lt - u * 0.46f)
        if (t > 0.4f) { val a = clock * 0.35f; val o = Offset(mx, lt - u * 0.26f); val far = cos(a) * w; if (abs(far) > w * 0.2f) d.drawPath(Path().apply { moveTo(o.x, o.y); lineTo(o.x + far, o.y - u * 0.9f); lineTo(o.x + far, o.y + u * 0.9f); close() }, Brush.horizontalGradient(listOf(FLAME.copy(alpha = 0.34f * t), Color.Transparent), o.x, o.x + far)); d.drawCircle(Brush.radialGradient(listOf(FLAME.copy(alpha = 0.6f * t), Color.Transparent), o, u * 1.1f), u * 1.1f, o) }
        // The ship: hull, masts, furled sails, a row of lit windows.
        val bob = sin(clock * 0.8f) * u * 0.05f; val sx = w * 0.56f; val wl = quay - u * 0.28f + bob; val hull = Color(0xFF6B4630); val dye = DYES[Math.floorMod(seed, DYES.size)]
        for (mast in listOf(-0.95f to 3.7f, 0.55f to 4.3f)) { val x = sx + mast.first * u; val top = wl - u * mast.second; line(x, wl - u * 0.9f, x, top, u * 0.13f, TIMBER); for (q in listOf(0.28f, 0.58f)) { val y = top + u * mast.second * q; val half = u * (0.75f + q * 0.35f); line(x - half, y, x + half, y, u * 0.08f, TIMBER); for (k in -2..2) oval(x + k * half * 0.38f - half * 0.22f, y - u * 0.02f, half * 0.44f, u * 0.25f, LINEN) }
            line(x, top, sx - u * 2.3f, wl - u * 1.0f, u * 0.02f, sh(STRAW, 0.45f)); line(x, top, sx + u * 2.3f, wl - u * 1.1f, u * 0.02f, sh(STRAW, 0.45f)); val fw = sin(clock * 2.4f + mast.first) * u * 0.08f; poly(dye, x, top, x + u * 0.55f, top + u * 0.12f + fw, x, top + u * 0.26f) }
        d.drawPath(Path().apply { moveTo(sx - u * 2.5f, wl - u * 1.15f); quadraticTo(sx, wl - u * 0.62f, sx + u * 2.2f, wl - u * 1.35f); lineTo(sx + u * 2.6f, wl - u * 1.4f); quadraticTo(sx + u * 2.3f, wl - u * 0.1f, sx + u * 1.6f, wl); lineTo(sx - u * 1.8f, wl); quadraticTo(sx - u * 2.3f, wl - u * 0.3f, sx - u * 2.5f, wl - u * 1.15f); close() }, down(hull, wl - u * 1.3f, wl))
        d.drawPath(Path().apply { moveTo(sx - u * 2.42f, wl - u * 0.92f); quadraticTo(sx, wl - u * 0.38f, sx + u * 2.46f, wl - u * 1.08f) }, c(GOLD), style = Stroke(u * 0.06f)); for (i in 0..4) { val x = sx - u * 1.5f + i * u * 0.75f; d.drawCircle(lerp(c(Color(0xFF2B2A33)), FLAME, (t - 0.2f).coerceIn(0f, 1f)), u * 0.09f, Offset(x, wl - u * (0.36f + abs(i - 2) * 0.05f))) }
        line(sx - u * 2.4f, wl - u * 0.9f, w * 0.3f, quay + u * 0.1f, u * 0.045f, sh(STRAW, 0.3f))
        // The quay.
        d.drawRect(down(FLAGSTONE, quay, h), Offset(0f, quay), Size(w, h - quay)); rect(0f, quay - u * 0.08f, w, u * 0.24f, li(STONEWORK, 0.1f)); var x = u * 0.2f; while (x < w) { line(x, quay - u * 0.06f, x, quay + u * 0.14f, u * 0.03f, sh(STONEWORK, 0.3f)); x += u * 1.1f }
        repeat(30) { val y = quay + u * 0.35f + rnd.nextFloat() * (h - quay - u * 0.3f); val k = 0.5f + (y - quay) / (h - quay) * 0.7f; oval(rnd.nextFloat() * w, y, u * 0.62f * k, u * 0.2f * k, if (it % 2 == 0) sh(FLAGSTONE, 0.1f) else li(FLAGSTONE, 0.07f)) }
        for (q in listOf(0.3f, 0.7f)) { round(w * q - u * 0.15f, quay - u * 0.36f, u * 0.3f, u * 0.55f, u * 0.08f, IRON); round(w * q - u * 0.22f, quay - u * 0.44f, u * 0.44f, u * 0.16f, u * 0.07f, li(IRON, 0.12f)) }
        // The crane with a bale on its hook.
        val kx = w * 0.12f; val foot = quay + u * 0.75f; shadow(kx, foot, u * 1.0f); val load = sin(clock * 0.6f) * u * 0.12f; val tip = Offset(kx + u * 2.0f, foot - u * 4.1f); line(kx, foot, kx, foot - u * 3.3f, u * 0.3f, TIMBER); line(kx - u * 0.7f, foot, kx, foot - u * 1.3f, u * 0.16f, TIMBER); line(kx + u * 0.7f, foot, kx, foot - u * 1.3f, u * 0.16f, TIMBER)
        line(kx - u * 0.8f, foot - u * 2.4f, tip.x, tip.y, u * 0.2f, OAK); line(kx, foot - u * 1.7f, kx + u * 1.05f, foot - u * 3.45f, u * 0.13f, OAK); line(tip.x, tip.y, tip.x + load, tip.y + u * 1.6f, u * 0.035f, sh(STRAW, 0.35f)); round(tip.x + load - u * 0.42f, tip.y + u * 1.6f, u * 0.84f, u * 0.6f, u * 0.16f, li(STRAW, 0.05f)); for (q in listOf(-0.16f, 0.16f)) line(tip.x + load + q * u, tip.y + u * 1.62f, tip.x + load + q * u, tip.y + u * 2.18f, u * 0.035f, TIMBER); round(kx - u * 1.15f, foot - u * 2.7f, u * 0.55f, u * 0.6f, u * 0.06f, STONEWORK)
        crate(w * 0.86f, quay + u * 1.05f, u * 0.5f); crate(w * 0.92f, quay + u * 1.35f, u * 0.44f); keg(w * 0.79f, quay + u * 1.4f, u * 0.42f); for (i in 0..2) oval(w * 0.44f - u * (0.55f - i * 0.12f), quay + u * (1.1f - i * 0.09f), u * (1.1f - i * 0.24f), u * 0.32f, sh(STRAW, 0.1f + (i % 2) * 0.16f)); lamppost(w * 0.96f, quay + u * 0.6f)
    }

    /** An old bridge over a river that comes towards you. */
    fun bridge() {
        open(0.44f); for (i in 0..5) if (i !in 2..3) tree(w * (0.04f + i * 0.185f), fl + u * 0.35f, u * 0.75f, land.pines && i % 2 == 1)
        val top = fl + u * 0.15f; val low = fl + u * 2.1f; val bank = h - u * 1.75f; val stone = lerp(STONEWORK, PLASTER, 0.2f); water(fl + u * 0.2f, bank + u * 0.3f); val rnd = Random(seed + 61)
        fun deck(x: Float) = top - u * 0.7f * sin((x / w).coerceIn(0f, 1f) * 3.1416f)
        val arches = listOf(0.17f to 0.11f, 0.5f to 0.155f, 0.83f to 0.11f); fun holes(p: Path) = arches.forEach { (q, r) -> val x = w * q; val a = w * r; val y = deck(x) + u * 0.62f; p.moveTo(x - a, low + u); p.lineTo(x - a, low - u * 0.4f); p.cubicTo(x - a, y, x + a, y, x + a, low - u * 0.4f); p.lineTo(x + a, low + u); p.close() }
        val body = Path().apply { fillType = PathFillType.EvenOdd; moveTo(0f, low); lineTo(0f, deck(0f)); for (i in 1..20) lineTo(w * i / 20f, deck(w * i / 20f)); lineTo(w, low); close(); holes(this) }
        d.clipPath(Path().apply { addRect(Rect(0f, 0f, w, low)) }) { d.drawPath(body, down(stone, top - u, low))
            d.clipPath(body) { repeat(46) { round(rnd.nextFloat() * w, top - u * 0.7f + rnd.nextFloat() * (low - top + u * 0.7f), u * 0.62f, u * 0.28f, u * 0.07f, if (it % 3 == 0) li(stone, 0.1f) else sh(stone, 0.1f)) } } }
        for ((q, r) in arches) { val x = w * q; val a = w * r; val y = deck(x) + u * 0.62f; d.drawPath(Path().apply { moveTo(x - a, low); lineTo(x - a, low - u * 0.4f); cubicTo(x - a, y, x + a, y, x + a, low - u * 0.4f); lineTo(x + a, low) }, c(sh(stone, 0.28f)), style = Stroke(u * 0.13f)); d.drawOval(Color.Black.copy(alpha = 0.16f), Offset(x - a, low - u * 0.12f), Size(a * 2, u * 0.5f)) }
        for (i in 0..2) { val x = listOf(0.31f, 0.69f)[i.coerceAtMost(1)] * w; poly(sh(stone, 0.12f), x - u * 0.34f, low + u * 0.12f, x - u * 0.24f, deck(x) + u * 0.7f, x + u * 0.24f, deck(x) + u * 0.7f, x + u * 0.34f, low + u * 0.12f) }
        d.drawPath(Path().apply { moveTo(0f, deck(0f) - u * 0.3f); for (i in 1..20) lineTo(w * i / 20f, deck(w * i / 20f) - u * 0.3f) }, c(li(stone, 0.16f)), style = Stroke(u * 0.18f)); d.drawPath(Path().apply { moveTo(0f, deck(0f)); for (i in 1..20) lineTo(w * i / 20f, deck(w * i / 20f)) }, c(sh(stone, 0.2f)), style = Stroke(u * 0.09f)); for (i in 0..24) { val x = w * (i + 0.5f) / 25f; line(x, deck(x), x, deck(x) - u * 0.28f, u * 0.12f, stone) }
        for (q in listOf(0.31f, 0.69f)) { val x = w * q; val y = deck(x) - u * 0.3f; line(x, y, x, y - u * 0.95f, u * 0.08f, IRON); round(x - u * 0.14f, y - u * 1.35f, u * 0.28f, u * 0.4f, u * 0.07f, IRON); d.drawCircle(if (t > 0.3f) FLAME else c(li(LINEN)), u * 0.09f, Offset(x, y - u * 1.15f)); if (t > 0.3f) light(x, y - u * 1.15f, u * 1.9f) }
        d.drawPath(Path().apply { moveTo(0f, bank - u * 0.5f); quadraticTo(w * 0.25f, bank - u * 0.1f, w * 0.48f, bank + u * 0.28f); quadraticTo(w * 0.75f, bank + u * 0.2f, w, bank - u * 0.35f); lineTo(w, h); lineTo(0f, h); close() }, down(land.near, bank - u * 0.5f, h)); reeds(w * 0.36f, bank + u * 0.25f); reeds(w * 0.62f, bank + u * 0.3f); log(w * 0.86f, h - u * 0.55f)
        for (i in 0..16) { val x = rnd.nextFloat() * w; val y = bank + u * (0.45f + rnd.nextFloat() * 1.1f); line(x, y, x + u * 0.05f, y - u * 0.24f, u * 0.04f, land.tuft) }; for ((x, y) in listOf(0.12f to 0.5f, 0.18f to 0.62f, 0.52f to 0.75f)) { oval(w * x, bank + u * y, u * 0.6f, u * 0.3f, STONEWORK) }
    }

    /** A lane between tall houses: washing overhead, lanterns, a strip of sky. */
    fun alley() {
        open(0.6f, hills = false); val vx = w * 0.5f; val rnd = Random(seed + 71); val neon = land.glow.size > 1; val gap = w * 0.09f; val eave = fl - u * 2.3f
        for (i in 0..2) farHouse(vx + (i - 1) * u * 1.3f, u * 1.2f, u * (1.1f + (i % 2) * 0.4f), listOf(BRICK, Color(0xFF5E7184), Color(0xFFC08A3E))[i])
        d.drawRect(down(land.path, fl, h), Offset(0f, fl), Size(w, h - fl)); for (r in 0..6) { val q0 = (r / 7f) * (r / 7f); val y = fl + (h - fl) * q0; val k = 0.3f + q0 * 1.3f; for (i in 0..13) oval(w * (i + (r % 2) * 0.5f) / 13f - u * 0.4f, y, u * 0.72f * k, u * 0.24f * k, if ((i + r) % 3 == 0) li(land.path, 0.1f) else sh(land.path, 0.09f)) }
        for (side in listOf(-1f, 1f)) { val edge = if (side < 0) 0f else w
            /** A point on the row of houses: [q] 0 = right here, 1 = at the far end; [r] 0 = foot, 1 = eaves. */
            fun at(q: Float, r: Float): Offset { val z = 1f - (1f - q) * (1f - q); val x = edge + (vx + side * gap - edge) * z; val foot = h - u * 0.7f + (fl - h + u * 0.7f) * z; val top = -u * 1.6f + (eave + u * 1.6f) * z; return Offset(x, foot + (top - foot) * r) }
            fun face(q0: Float, q1: Float, r0: Float, r1: Float, color: Color) { val a = at(q0, r0); val b = at(q1, r0); val e = at(q1, r1); val f = at(q0, r1); poly(color, a.x, a.y, b.x, b.y, e.x, e.y, f.x, f.y) }
            for (house in 0..2) { val q0 = house / 3f; val q1 = (house + 1) / 3f; val wall = listOf(PLASTER, Color(0xFFD9B98C), Color(0xFFC9A48E), Color(0xFFBFC2B4))[rnd.nextInt(4)].let { if (neon) lerp(it, Color(0xFF4A5068), 0.65f) else it }; val shade = if (side < 0) 0.26f else 0.1f
                face(q0, q1, 0f, 1f, sh(wall, shade + house * 0.03f)); face(q0, q1, 0f, 0.13f, sh(STONEWORK, shade + 0.08f)); for (r in listOf(0.42f, 0.72f, 0.985f)) face(q0, q1, r, r + 0.022f, TIMBER); for (q in listOf(q0, q1 - 0.012f)) face(q, q + 0.014f, 0f, 1f, sh(TIMBER, 0.1f))
                val m = (q0 + q1) / 2; if (rnd.nextBoolean()) face(m - 0.05f, m + 0.05f, 0.0f, 0.3f, DYES[rnd.nextInt(DYES.size)]) else face(m - 0.055f, m + 0.055f, 0.0f, 0.32f, sh(OAK, 0.12f)); face(m + 0.03f, m + 0.036f, 0.13f, 0.16f, GOLD)
                for (r in listOf(0.5f, 0.79f)) for (q in listOf(m - 0.09f, m + 0.05f)) { face(q - 0.008f, q + 0.058f, r - 0.012f, r + 0.142f, TIMBER); val lit = t > 0.35f && rnd.nextInt(3) != 0; val a = at(q, r); val b = at(q + 0.05f, r); val e = at(q + 0.05f, r + 0.13f); val f = at(q, r + 0.13f); d.drawPath(Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(e.x, e.y); lineTo(f.x, f.y); close() }, if (lit) land.glow[rnd.nextInt(land.glow.size)].copy(alpha = 0.55f + 0.45f * t) else c(Color(0xFF56707E))) }
                val sign = at(q0 + 0.05f, 0.4f); val sw = u * (0.95f - house * 0.28f); val col = if (neon) land.glow[(house + (if (side < 0) 0 else 2)) % land.glow.size] else DYES[(house + seed.mod(5) + (if (side < 0) 0 else 2)) % DYES.size]; line(sign.x, sign.y, sign.x - side * sw, sign.y, u * 0.06f, IRON); val left = if (side < 0) sign.x + sw * 0.2f else sign.x - sw
                if (neon) { d.drawRoundRect(col, Offset(left, sign.y + u * 0.06f), Size(sw * 0.8f, sw * 0.62f), CornerRadius(u * 0.08f), style = Stroke(u * 0.07f)); d.drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.3f + 0.25f * t), Color.Transparent), Offset(left + sw * 0.4f, sign.y + sw * 0.4f), sw * 1.7f), sw * 1.7f, Offset(left + sw * 0.4f, sign.y + sw * 0.4f)) } else { round(left, sign.y + u * 0.06f, sw * 0.8f, sw * 0.62f, u * 0.08f, col); dot(left + sw * 0.4f, sign.y + u * 0.06f + sw * 0.31f, sw * 0.17f, GOLD) } }
            val lamp = at(0.4f, 0.36f); line(lamp.x, lamp.y, lamp.x - side * u * 0.4f, lamp.y, u * 0.06f, IRON); d.drawCircle(FLAME, u * 0.14f, Offset(lamp.x - side * u * 0.45f, lamp.y + u * 0.1f)); light(lamp.x - side * u * 0.45f, lamp.y + u * 0.1f, u * 2.6f, 1.3f) }
        for ((y, k) in listOf(u * 1.5f to 1f, u * 2.9f to 0.55f)) { val a = Offset(vx - w * (0.13f + 0.13f * k), y); val b = Offset(vx + w * (0.13f + 0.13f * k), y + u * 0.15f); d.drawPath(Path().apply { moveTo(a.x, a.y); quadraticTo(vx, y + u * 0.7f * k, b.x, b.y) }, c(sh(LINEN, 0.35f)), style = Stroke(u * 0.03f))
            for (i in 1..5) { val q = i / 6f; val x = a.x + (b.x - a.x) * q; val yy = y + u * 0.7f * k * 2 * q * (1 - q) + u * 0.1f * q; val wind = sin(clock * 1.4f + i) * u * 0.08f; val cw = u * (if (i % 2 == 0) 0.62f else 0.42f) * k; val ch = u * (if (i % 2 == 0) 0.62f else 0.85f) * k; poly(if (i % 2 == 0) LINEN else DYES[(i + seed.mod(5)) % DYES.size], x - cw / 2, yy, x + cw / 2, yy, x + cw / 2 + wind, yy + ch, x - cw / 2 + wind, yy + ch) } }
        keg(w * 0.24f, h - u * 1.1f, u * 0.45f); crate(w * 0.31f, h - u * 1.3f, u * 0.38f); cat(w * 0.72f, h - u * 1.25f)
    }

    /** Old stones, bare trees, mist that will not lift. */
    fun graveyard() {
        open(0.55f); val rnd = Random(seed + 81); val dead = Color(0xFF4B3E3A)
        // A chapel nobody uses, on the rise.
        val cx = w * 0.72f; val wall = lerp(STONEWORK, sky, 0.22f); oval(cx - u * 3.4f, fl - u * 0.55f, u * 6.8f, u * 1.7f, lerp(land.near, sky, 0.12f)); rect(cx - u * 0.9f, fl - u * 2.1f, u * 1.9f, u * 1.8f, wall); poly(sh(DYES[1], 0.35f), cx - u * 1.1f, fl - u * 2.05f, cx - u * 0.7f, fl - u * 2.95f, cx + u * 0.85f, fl - u * 2.95f, cx + u * 1.2f, fl - u * 2.05f); rect(cx + u * 0.75f, fl - u * 3.3f, u * 0.8f, u * 3.0f, sh(wall, 0.1f)); poly(sh(DYES[1], 0.42f), cx + u * 0.62f, fl - u * 3.25f, cx + u * 1.15f, fl - u * 4.6f, cx + u * 1.68f, fl - u * 3.25f)
        for (x in listOf(cx - u * 0.45f, cx + u * 0.25f, cx + u * 1.15f)) d.drawPath(Path().apply { val y = fl - u * (if (x > cx + u) 2.6f else 1.2f); moveTo(x - u * 0.13f, y + u * 0.45f); lineTo(x - u * 0.13f, y); quadraticTo(x, y - u * 0.3f, x + u * 0.13f, y); lineTo(x + u * 0.13f, y + u * 0.45f); close() }, lerp(c(Color(0xFF39434F)), LAMP, if (t > 0.4f) 0.75f else 0f))
        fun bare(x: Float, by: Float, k: Float) { fun twig(p: Offset, a: Float, len: Float, lw: Float, deep: Int) { val e = Offset(p.x + cos(a) * len, p.y + sin(a) * len); line(p.x, p.y, e.x, e.y, lw, dead); if (deep > 0) { twig(e, a - 0.45f - rnd.nextFloat() * 0.3f, len * 0.7f, lw * 0.62f, deep - 1); twig(e, a + 0.35f + rnd.nextFloat() * 0.35f, len * 0.72f, lw * 0.62f, deep - 1) } }; shadow(x, by, k * 0.8f); twig(Offset(x, by), -1.62f, k * 1.05f, k * 0.24f, 4) }
        bare(w * 0.1f, fl + u * 1.1f, u * 1.25f); bare(w * 0.93f, fl + u * 0.9f, u * 1.0f)
        lane(w * 0.47f, u * 0.25f, u * 1.7f)
        // The fence, and a gate that stands open.
        for (i in 0..34) { val x = w * i / 34f; if (abs(x - w * 0.47f) < u * 0.75f) continue; line(x, fl + u * 0.5f, x, fl - u * 0.38f, u * 0.045f, IRON); poly(IRON, x - u * 0.06f, fl - u * 0.36f, x, fl - u * 0.54f, x + u * 0.06f, fl - u * 0.36f) }; for (y in listOf(-0.2f, 0.32f)) { line(0f, fl + u * y, w * 0.47f - u * 0.75f, fl + u * y, u * 0.05f, IRON); line(w * 0.47f + u * 0.75f, fl + u * y, w, fl + u * y, u * 0.05f, IRON) }; for (s in listOf(-1f, 1f)) { rect(w * 0.47f + s * u * 0.82f - u * 0.17f, fl - u * 0.9f, u * 0.34f, u * 1.5f, STONEWORK); dot(w * 0.47f + s * u * 0.82f, fl - u * 1.02f, u * 0.17f, li(STONEWORK, 0.1f)) }
        fun stone(x: Float, by: Float, k: Float, form: Int) { val col = lerp(STONEWORK, Color(0xFF7F8B86), rnd.nextFloat() * 0.6f); val lean = (rnd.nextFloat() - 0.5f) * 0.24f * k; shadow(x, by, k * 0.62f); oval(x - k * 0.55f, by - k * 0.08f, k * 1.1f, k * 0.26f, sh(land.near, 0.2f))
            if (form == 0) d.drawPath(Path().apply { moveTo(x - k * 0.36f, by); lineTo(x - k * 0.36f + lean, by - k * 0.75f); quadraticTo(x - k * 0.3f + lean, by - k * 1.15f, x + lean, by - k * 1.15f); quadraticTo(x + k * 0.36f + lean, by - k * 1.15f, x + k * 0.36f + lean, by - k * 0.75f); lineTo(x + k * 0.36f, by); close() }, across(col, x - k * 0.4f, x + k * 0.4f))
            else if (form == 1) { poly(col, x - k * 0.26f, by, x - k * 0.15f + lean, by - k * 1.3f, x + lean, by - k * 1.5f, x + k * 0.15f + lean, by - k * 1.3f, x + k * 0.26f, by); poly(sh(col, 0.22f), x + lean, by - k * 1.5f, x + k * 0.15f + lean, by - k * 1.3f, x + k * 0.26f, by, x + k * 0.05f, by) } else { rect(x - k * 0.5f, by - k * 0.42f, k, k * 0.42f, col); rect(x - k * 0.58f, by - k * 0.52f, k * 1.16f, k * 0.14f, li(col, 0.1f)) }
            if (form == 0) for (i in 0..2) line(x - k * 0.18f + lean, by - k * (0.82f - i * 0.16f), x + k * (0.18f - i * 0.05f) + lean, by - k * (0.82f - i * 0.16f), u * 0.035f, sh(col, 0.32f)); for (i in 0..2) line(x - k * 0.4f + i * k * 0.35f, by + k * 0.06f, x - k * 0.36f + i * k * 0.35f, by - k * 0.16f, u * 0.04f, land.tuft) }
        for ((i, s) in listOf(Triple(0.2f, 1.1f, 0.6f), Triple(0.32f, 1.0f, 0.55f), Triple(0.63f, 1.05f, 0.6f), Triple(0.78f, 1.15f, 0.62f), Triple(0.88f, 1.7f, 0.8f), Triple(0.1f, 2.1f, 0.95f), Triple(0.28f, 2.2f, 0.95f), Triple(0.71f, 2.2f, 1.0f)).withIndex()) stone(w * s.first, fl + u * s.second, u * s.third, (i * 2 + seed.mod(3)) % 3)
        for ((x, y) in listOf(0.3f to 2.45f, 0.325f to 2.5f, 0.74f to 2.5f)) { val o = Offset(w * x, fl + u * y); round(o.x - u * 0.07f, o.y - u * 0.24f, u * 0.14f, u * 0.26f, u * 0.04f, DYES[0]); d.drawCircle(FLAME, u * 0.07f, Offset(o.x, o.y - u * 0.3f)); light(o.x, o.y - u * 0.3f, u * 1.3f) }   // somebody remembers
        val rx = w * 0.71f; val ry = fl + u * 1.12f; oval(rx - u * 0.05f, ry - u * 0.3f, u * 0.5f, u * 0.24f, RAVEN); dot(rx, ry - u * 0.3f, u * 0.12f, RAVEN); poly(STRAW, rx - u * 0.1f, ry - u * 0.34f, rx - u * 0.27f, ry - u * 0.27f, rx - u * 0.09f, ry - u * 0.25f)
        for (i in 0..5) { val x = ((i * 0.21f + clock * 0.007f) % 1.3f - 0.15f) * w; val o = Offset(x, fl + u * (0.5f + (i % 3) * 0.7f)); d.drawOval(Brush.radialGradient(listOf(lerp(Color.White, Color(0xFF8FA3C8), t).copy(alpha = 0.3f), Color.Transparent), o, u * 2.6f), Offset(o.x - u * 2.6f, o.y - u * 0.4f), Size(u * 5.2f, u * 0.8f)) }
    }

    /** Below the castle: a cell, chains, a slit of daylight. */
    fun dungeon() {
        walls(Color(0xFF6E6A70), Color(0xFF5F5A5E), posts = false, stone = true); d.drawRect(Brush.verticalGradient(listOf(Color(0xFF0E0A14).copy(alpha = 0.5f), Color(0xFF0E0A14).copy(alpha = 0.18f))))
        val wx = w * 0.4f; val wy = u * 1.0f; panes += Rect(wx - u * 0.6f, wy, wx + u * 0.6f, wy + u * 0.9f); rect(wx - u * 0.78f, wy - u * 0.18f, u * 1.56f, u * 1.26f, sh(STONEWORK, 0.35f)); d.drawRect(lerp(Color(0xFFDDEBF0), Color(0xFF2A3A62), t), Offset(wx - u * 0.6f, wy), Size(u * 1.2f, u * 0.9f)); for (i in 0..3) line(wx - u * 0.45f + i * u * 0.3f, wy, wx - u * 0.45f + i * u * 0.3f, wy + u * 0.9f, u * 0.08f, IRON)
        // The cell.
        val l = w * 0.62f; val r = w * 0.97f; d.drawRect(Brush.verticalGradient(listOf(Color(0xFF120E16), Color(0xFF241E26))), Offset(l, u * 0.9f), Size(r - l, fl + u * 0.1f - u * 0.9f)); round(l + u * 0.5f, fl - u * 0.55f, u * 2.2f, u * 0.5f, u * 0.15f, sh(STRAW, 0.35f)); for (y in listOf(u * 0.85f, fl - u * 1.9f, fl)) line(l, y, r, y, u * 0.14f, li(IRON, 0.1f)); var x = l; while (x <= r + 1f) { line(x, u * 0.85f, x, fl + u * 0.02f, u * 0.1f, li(IRON, 0.14f)); x += u * 0.42f }; round(l + u * 1.52f, fl - u * 2.15f, u * 0.44f, u * 0.5f, u * 0.06f, li(IRON, 0.2f)); dot(l + u * 1.74f, fl - u * 1.92f, u * 0.07f, SOOT)
        // Chains on the wall; nobody hangs in them.
        for ((q, n) in listOf(0.2f to 6, 0.265f to 8)) { dot(w * q, u * 1.7f, u * 0.13f, IRON); for (i in 0 until n) d.drawOval(c(li(IRON, 0.12f)), Offset(w * q - u * (if (i % 2 == 0) 0.09f else 0.04f) + sin(clock * 0.7f + q * 9) * i * u * 0.012f, u * (1.75f + i * 0.24f)), Size(u * (if (i % 2 == 0) 0.18f else 0.08f), u * 0.3f), style = Stroke(u * 0.055f)); d.drawCircle(c(li(IRON, 0.16f)), u * 0.2f, Offset(w * q + sin(clock * 0.7f + q * 9) * n * u * 0.012f, u * (1.92f + n * 0.24f)), style = Stroke(u * 0.08f)) }
        torch(w * 0.09f, u * 2.2f); torch(w * 0.55f, u * 2.2f); for (i in 0..9) line(w * 0.12f + i * u * 0.26f, fl + u * 0.75f + (i % 3) * u * 0.12f, w * 0.12f + i * u * 0.26f + u * 0.5f, fl + u * 0.62f + (i % 4) * u * 0.12f, u * 0.05f, STRAW)
        poly(OAK, w * 0.42f - u * 0.36f, fl + u * 0.6f, w * 0.42f + u * 0.36f, fl + u * 0.6f, w * 0.42f + u * 0.28f, fl + u * 1.2f, w * 0.42f - u * 0.28f, fl + u * 1.2f); line(w * 0.42f - u * 0.34f, fl + u * 0.76f, w * 0.42f + u * 0.34f, fl + u * 0.76f, u * 0.05f, IRON); bench(w * 0.24f, u * 2.2f, fl + u * 0.5f)
        val rx = w * ((0.3f + clock * 0.02f) % 1.2f - 0.1f); oval(rx, h - u * 0.75f, u * 0.44f, u * 0.2f, Color(0xFF3A3436)); dot(rx + u * 0.42f, h - u * 0.66f, u * 0.09f, Color(0xFF3A3436)); line(rx, h - u * 0.64f, rx - u * 0.4f, h - u * 0.6f + sin(clock * 6f) * u * 0.04f, u * 0.03f, Color(0xFF6B5350))   // a rat with places to be
    }

    /** A way that leads off into the distance. */
    fun lane(x: Float, far: Float, near: Float) = poly(land.path, x - far, fl, x + far, fl, x + near, h, x - near, h)
    fun farHouse(x: Float, hw: Float, hh: Float, tiles: Color) {
        val roof = if (snow) lerp(tiles, Color(0xFFF4F8FD), 0.86f) else tiles
        val l = x - hw / 2; val top = fl - hh; val peak = top - hw * 0.52f; val back = hw * 0.34f
        d.drawPath(Path().apply { moveTo(l + hw, fl); lineTo(l + hw + back, fl); lineTo(l + hw + back, top - u * 0.1f); lineTo(l + hw, top); close() }, down(sh(PLASTER, 0.32f), top, fl))
        d.drawPath(Path().apply { moveTo(l, fl); lineTo(l + hw, fl); lineTo(l + hw, top); lineTo(x, peak); lineTo(l, top); close() }, down(sh(PLASTER, 0.06f), peak, fl))
        for (q in listOf(0.03f, 0.5f, 0.97f)) line(l + hw * q, fl, l + hw * q, if (q == 0.5f) peak + u * 0.1f else top, u * 0.06f, TIMBER); line(l, top, l + hw, top, u * 0.06f, TIMBER); line(l, fl - hh * 0.5f, l + hw, fl - hh * 0.5f, u * 0.06f, TIMBER)
        poly(roof, x, peak - u * 0.08f, x + back, peak - u * 0.18f, l + hw + back + u * 0.14f, top, l + hw + u * 0.12f, top + u * 0.12f)
        for (i in 1..3) line(x + (l + hw + u * 0.12f - x) * i / 4f, peak + (top - peak) * i / 4f, x + back + (l + hw + u * 0.14f - x) * i / 4f, peak - u * 0.1f + (top - peak) * i / 4f, u * 0.03f, sh(roof, 0.35f))
        line(l - u * 0.12f, top + u * 0.1f, x, peak - u * 0.06f, u * 0.11f, sh(roof, 0.25f)); line(x, peak - u * 0.06f, l + hw + u * 0.12f, top + u * 0.1f, u * 0.11f, sh(roof, 0.12f))
        for ((i, q) in listOf(0.14f, 0.6f).withIndex()) for (r in 0..1) { val g = Offset(l + hw * q, fl - hh * (0.88f - r * 0.5f)); rect(g.x - u * 0.04f, g.y - u * 0.04f, hw * 0.24f + u * 0.08f, hh * 0.24f + u * 0.08f, TIMBER); d.drawRect(if ((x + i + r).toInt() % 4 == 0) c(Color(0xFF5F7886)) else lerp(Color(0xFF7FA0B0), land.glow[(i + r) % land.glow.size], t), g, Size(hw * 0.24f, hh * 0.24f)) }
    }
    fun tree(x: Float, by: Float, r: Float, pine: Boolean = false) {
        shadow(x, by, r * 0.95f)
        if (pine) {
            rect(x - r * 0.1f, by - r * 0.6f, r * 0.2f, r * 0.6f, TIMBER); val leaf = lerp(land.leaf, Color(0xFF2F5F4F), 0.35f)
            for (i in 0..4) { val y = by - r * (0.4f + i * 0.5f); val half = r * (0.9f - i * 0.16f); d.drawPath(Path().apply { moveTo(x - half, y); quadraticTo(x - half * 0.25f, y - r * 0.3f, x, y - r * 0.95f); quadraticTo(x + half * 0.25f, y - r * 0.3f, x + half, y); quadraticTo(x, y + r * 0.2f, x - half, y); close() }, Brush.horizontalGradient(listOf(c(li(leaf, 0.2f)), c(leaf), c(sh(leaf, 0.35f))), x - half, x + half)) }
            return
        }
        d.drawPath(Path().apply { moveTo(x - r * 0.22f, by); quadraticTo(x - r * 0.08f, by - r * 0.5f, x - r * 0.1f, by - r * 1.1f); lineTo(x + r * 0.1f, by - r * 1.1f); quadraticTo(x + r * 0.08f, by - r * 0.5f, x + r * 0.24f, by); close() }, across(TIMBER, x - r * 0.2f, x + r * 0.2f))
        val rnd = Random((x * 3 + by).toInt()); val sway = sin(clock * 0.8f + x) * r * 0.015f
        for (layer in 0..2) repeat(11) { val a = rnd.nextFloat() * 6.283f; val q = 0.3f + rnd.nextFloat() * 0.62f; dot(x + cos(a) * q * r - layer * r * 0.09f + sway * (layer + 1), by - r * 1.55f + sin(a) * q * r * 0.85f - layer * r * 0.14f, r * (0.44f - layer * 0.11f), when (layer) { 0 -> sh(land.leaf, 0.3f); 1 -> land.leaf; else -> if (it % 3 == 0) li(land.leafLight, 0.12f) else land.leafLight }) }
    }
    fun stall(x: Float, by: Float, cloth: Color, wares: Int) {
        line(x - u * 1.1f, by, x - u * 1.1f, by - u * 2.4f, u * 0.1f, TIMBER); line(x + u * 1.1f, by, x + u * 1.1f, by - u * 2.4f, u * 0.1f, TIMBER)
        rect(x - u * 1.2f, by - u * 1.1f, u * 2.4f, u * 0.9f, OAK)
        for (i in 0..5) dot(x - u * 0.95f + i * u * 0.38f, by - u * 1.15f, u * 0.15f, DYES[(i + wares) % DYES.size])
        for (i in 0 until 6) {
            val stripe = if (i % 2 == 0) cloth else LINEN
            rect(x - u * 1.3f + i * u * 0.433f, by - u * 2.75f, u * 0.433f, u * 0.5f, stripe)
            d.drawArc(c(stripe), 0f, 180f, true, Offset(x - u * 1.3f + i * u * 0.433f, by - u * 2.43f), Size(u * 0.433f, u * 0.36f))
        }
    }
    fun water(top: Float, bottom: Float) {
        d.drawRect(Brush.verticalGradient(listOf(c(lerp(AQUA, sky, 0.4f)), c(AQUA)), startY = top, endY = bottom), Offset(0f, top), Size(w, bottom - top))
        for (i in 0..5) {
            val p = (clock * 0.1f + i / 6f) % 1f; val x = w * ((i * 0.19f + p * 0.1f) % 1f); val y = top + (bottom - top) * (0.15f + (i % 3) * 0.28f)
            d.drawLine(Color.White.copy(alpha = 0.35f * sin(p * 3.14f) * (1f - t * 0.6f)), Offset(x, y), Offset(x + u * 0.9f, y), u * 0.05f, StrokeCap.Round)
        }
    }
    fun jetty(x: Float, y: Float, jw: Float, len: Float) {
        for (i in 0..2) { line(x - jw / 2, y + len * i / 2f, x - jw / 2, y + len * i / 2f + u * 0.7f, u * 0.14f, TIMBER); line(x + jw / 2, y + len * i / 2f, x + jw / 2, y + len * i / 2f + u * 0.7f, u * 0.14f, TIMBER) }
        rect(x - jw / 2, y, jw, len, OAK)
        var py = y + u * 0.3f
        while (py < y + len) { line(x - jw / 2, py, x + jw / 2, py, u * 0.03f, sh(OAK, 0.3f)); py += u * 0.3f }
    }
    fun reeds(x: Float, by: Float) {
        for (i in 0..5) {
            val sway = sin(clock * 0.9f + i) * u * 0.06f; val top = by - u * (1.1f + (i % 3) * 0.3f)
            line(x + i * u * 0.16f, by, x + i * u * 0.16f + sway, top, u * 0.05f, land.leaf)
            if (i % 2 == 0) line(x + i * u * 0.16f + sway, top, x + i * u * 0.16f + sway, top + u * 0.3f, u * 0.12f, TIMBER)
        }
    }
    fun boat(x: Float, y: Float) {
        val bob = sin(clock * 1.2f) * u * 0.05f
        poly(OAK, x - u * 1.2f, y + bob, x + u * 1.2f, y + bob, x + u * 0.9f, y + u * 0.45f + bob, x - u * 0.9f, y + u * 0.45f + bob)
        line(x - u * 1.2f, y + bob, x + u * 1.2f, y + bob, u * 0.07f, TIMBER)
    }
    fun flowerbed(x: Float, by: Float, bw: Float) {
        round(x - bw / 2, by - u * 0.5f, bw, u * 0.5f, u * 0.2f, Color(0xFF8C6A48))
        var fx = x - bw / 2 + u * 0.25f; var i = 0
        while (fx < x + bw / 2 - u * 0.1f) { line(fx, by - u * 0.4f, fx, by - u * 0.85f, u * 0.04f, land.leaf); dot(fx, by - u * 0.9f, u * 0.13f, if (land.flowers) DYES[i % DYES.size] else land.leafLight); fx += u * 0.36f; i++ }
    }
    fun gardenBench(x: Float, by: Float) { bench(x, u * 2.0f, by); rect(x - u * 1.0f, by - u * 1.15f, u * 2.0f, u * 0.14f, OAK); rect(x - u * 1.0f, by - u * 0.9f, u * 2.0f, u * 0.14f, OAK) }
    fun torch(x: Float, y: Float) { line(x, y, x, y + u * 0.8f, u * 0.1f, TIMBER); fire(x, y, u * 0.5f); light(x, y - u * 0.2f, u * 2.6f, 1.2f) }
    /** The town wall across the picture, the road running through its arch. */
    fun gateArch() {
        val top = fl - u * 3.6f; val foot = fl + u * 0.3f; val aw = u * 3.2f; val cx = w / 2
        poly(land.path, cx - aw * 0.12f, fl - u * 0.2f, cx + aw * 0.12f, fl - u * 0.2f, cx + aw * 0.42f, foot, cx - aw * 0.42f, foot)   // the road beyond, seen through the arch
        poly(land.path, cx - aw * 0.42f, foot, cx + aw * 0.42f, foot, cx + aw * 1.2f, h, cx - aw * 1.2f, h)
        d.drawPath(Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, top, w, foot))
            moveTo(cx - aw / 2, foot); lineTo(cx - aw / 2, fl - u * 1.4f); arcTo(Rect(cx - aw / 2, fl - u * 3.0f, cx + aw / 2, fl - u * 3.0f + aw), 180f, 180f, false); lineTo(cx + aw / 2, foot); close()
        }, c(STONEWORK))
        val rnd = Random(seed + 4)
        repeat(26) { val x = rnd.nextFloat() * w; if (abs(x + u * 0.4f - cx) > aw * 0.62f) round(x, top + rnd.nextFloat() * (fl - top - u * 0.3f), u * 0.8f, u * 0.36f, u * 0.08f, sh(STONEWORK, 0.09f)) }
        var x = 0f
        while (x < w) { rect(x, top - u * 0.5f, u * 0.7f, u * 0.5f, STONEWORK); x += u * 1.15f }
        for (i in -2..2) line(cx + i * aw * 0.16f, fl - u * 3.0f + aw * 0.5f * (1f - cos(i * 0.5f)) * 0.3f, cx + i * aw * 0.16f, fl - u * 2.2f, u * 0.07f, IRON)   // the raised portcullis
        torch(cx - aw * 0.78f, fl - u * 2.0f); torch(cx + aw * 0.78f, fl - u * 2.0f)
        banner(cx, top + u * 0.05f, DYES[0])
    }
    fun fountain(x: Float, by: Float) {
        oval(x - u * 2.2f, by - u * 0.6f, u * 4.4f, u * 1.3f, sh(STONEWORK, 0.12f)); oval(x - u * 1.9f, by - u * 0.5f, u * 3.8f, u * 1.0f, AQUA)
        rect(x - u * 0.2f, by - u * 2.2f, u * 0.4f, u * 2.0f, STONEWORK); oval(x - u * 0.9f, by - u * 2.4f, u * 1.8f, u * 0.5f, STONEWORK); oval(x - u * 0.7f, by - u * 2.36f, u * 1.4f, u * 0.3f, AQUA)
        for (i in 0..5) {
            val p = (clock * 0.5f + i / 6f) % 1f; val side = if (i % 2 == 0) -1f else 1f
            d.drawCircle(Color.White.copy(alpha = 0.7f * (1f - p)), u * 0.07f, Offset(x + side * u * (0.7f + p * 0.5f), by - u * 2.2f + p * p * u * 1.9f))
        }
    }
    fun lamppost(x: Float, by: Float) { line(x, by, x, by - u * 2.6f, u * 0.1f, IRON); round(x - u * 0.2f, by - u * 3.1f, u * 0.4f, u * 0.5f, u * 0.08f, IRON); d.drawRect(FLAME, Offset(x - u * 0.12f, by - u * 3.0f), Size(u * 0.24f, u * 0.3f)); light(x, by - u * 2.85f, u * 2.8f) }
    fun tent(x: Float, by: Float, k: Float, color: Color) {
        poly(color, x - k, by, x, by - k * 1.3f, x + k, by); poly(sh(color, 0.2f), x, by - k * 1.3f, x + k, by, x + k * 0.1f, by)
        poly(TIMBER, x - k * 0.25f, by, x - k * 0.02f, by - k * 0.7f, x + k * 0.2f, by)
    }
    fun campfire(x: Float, by: Float) {
        for (i in 0..4) dot(x - u * 0.5f + i * u * 0.25f, by + u * 0.05f, u * 0.12f, STONEWORK)
        line(x - u * 0.4f, by, x + u * 0.4f, by - u * 0.12f, u * 0.14f, TIMBER); line(x + u * 0.4f, by, x - u * 0.4f, by - u * 0.12f, u * 0.14f, TIMBER)
        fire(x, by - u * 0.1f, u * 1.0f); light(x, by - u * 0.4f, u * 4.5f, 1.4f)
    }
    fun log(x: Float, by: Float) { round(x - u * 0.9f, by - u * 0.4f, u * 1.8f, u * 0.4f, u * 0.2f, TIMBER); oval(x + u * 0.62f, by - u * 0.4f, u * 0.3f, u * 0.4f, OAK) }
    fun brokenWall(x: Float, by: Float, k: Float) {
        poly(STONEWORK, x - k, by, x - k, by - k * 1.5f, x - k * 0.6f, by - k * 1.2f, x - k * 0.3f, by - k * 1.7f, x + k * 0.1f, by - k * 0.9f, x + k * 0.5f, by - k * 1.1f, x + k, by - k * 0.4f, x + k, by)
        d.drawRect(sky, Offset(x - k * 0.75f, by - k * 0.95f), Size(k * 0.3f, k * 0.42f))      // an empty window
        for (i in 0..3) dot(x - k * 0.8f + i * k * 0.5f, by + u * 0.08f, u * 0.14f, sh(STONEWORK, 0.2f))
    }

    // ------------------------------------------------------------------------------------------ the rooms

    /** A picture pressed flat has no unit to step by: the loops that lay planks and panes would never end. */
    val flat = u < 1f
    fun paint(room: Room) { if (flat) return;
        val dye = DYES[Math.floorMod(seed, DYES.size)]
        val other = DYES[Math.floorMod(seed / 7 + 2, DYES.size)]
        when (room) {
            Room.HALL -> {
                walls(PLASTER, PLANKS)
                // The fire burns off centre: whoever stands in the middle of the room should not wear it as a crown.
                tapestry(w * 0.09f, u * 1.0f, u * 1.7f, u * 2.9f, DYES[0]); window(w * 0.55f, u * 1.5f, u * 1.7f, u * 2.2f)
                hearth(w * 0.31f, 1.12f)
                shelves(w * 0.86f, u * 2.6f, u * 4.4f, 4); chandelier(w * 0.56f, u * 1.1f)
                rug(w * 0.5f, fl + u * 1.5f, w * 0.5f, DYES[0])
                table(w * 0.7f, u * 2.4f, fl + u * 1.1f); candle(w * 0.7f - u * 0.6f, fl - u * 0.15f); book(w * 0.7f + u * 0.4f, fl - u * 0.15f); cat(w * 0.34f, fl + u * 0.95f)
                chest(w * 0.9f, fl + u * 1.3f)
            }
            Room.CHAMBER -> {
                walls(lerp(PLASTER, dye, 0.16f), PLANKS)
                window(w * 0.5f, u * 1.5f, u * 1.8f, u * 2.1f)
                if (seed % 2 == 0) { bed(w * 0.2f, fl + u * 0.2f, dye); shelves(w * 0.84f, u * 2.2f, u * 3.6f, 3) } else { shelves(w * 0.16f, u * 2.2f, u * 3.6f, 3); bed(w * 0.8f, fl + u * 0.2f, dye) }
                lantern(w * 0.33f, u * 1.3f); picture(w * (if (seed % 2 == 0) 0.2f else 0.8f), u * 1.5f)
                rug(w * 0.5f, fl + u * 1.6f, w * 0.42f, other)
                when (Math.floorMod(seed / 3, 3)) { 0 -> plant(w * 0.66f, fl + u * 0.1f); 1 -> chest(w * 0.64f, fl + u * 0.3f); else -> { table(w * 0.64f, u * 1.6f, fl + u * 0.2f, u * 1.1f); candle(w * 0.64f, fl - u * 0.9f) } }
            }
            Room.TAVERN -> {
                walls(PLASTER, PLANKS)
                hearth(w * 0.15f)
                window(w * 0.4f, u * 1.6f, u * 1.5f, u * 1.9f)
                rect(w * 0.56f, fl - u * 3.3f, w * 0.36f, u * 0.16f, TIMBER); for (i in 0..2) keg(w * (0.62f + i * 0.12f), fl - u * 3.3f, u * 0.48f)   // kegs on the rack
                counter(w * 0.74f, w * 0.4f, fl); mug(w * 0.64f, fl - u * 1.62f); mug(w * 0.8f, fl - u * 1.62f); candle(w * 0.9f, fl - u * 1.62f)
                chandelier(w * 0.55f, u * 1.0f, u * 1.0f); hanging(w * 0.74f, 5); cat(w * 0.08f, fl + u * 0.8f)
                table(w * 0.3f, u * 2.6f, fl + u * 1.3f); mug(w * 0.3f - u * 0.7f, fl + u * 0.05f); mug(w * 0.3f + u * 0.5f, fl + u * 0.05f); candle(w * 0.3f, fl + u * 0.05f)
                stool(w * 0.3f - u * 1.9f, fl + u * 1.5f); stool(w * 0.3f + u * 1.9f, fl + u * 1.5f)
            }
            Room.LIBRARY -> {
                walls(PLASTER, PLANKS, posts = false)
                shelves(w * 0.13f, w * 0.2f, u * 5.2f, 5); shelves(w * 0.5f, w * 0.2f, u * 5.2f, 5); shelves(w * 0.87f, w * 0.2f, u * 5.2f, 5)
                window(w * 0.315f, u * 1.4f, u * 1.4f, u * 2.6f); window(w * 0.685f, u * 1.4f, u * 1.4f, u * 2.6f)
                line(w * 0.6f, fl, w * 0.56f, fl - u * 4.4f, u * 0.09f, OAK); line(w * 0.66f, fl, w * 0.62f, fl - u * 4.4f, u * 0.09f, OAK)             // the ladder
                for (i in 1..5) line(w * 0.6f - i * u * 0.11f * 0.36f, fl - i * u * 0.75f, w * 0.66f - i * u * 0.11f * 0.36f, fl - i * u * 0.75f, u * 0.07f, OAK)
                rug(w * 0.5f, fl + u * 1.6f, w * 0.5f, DYES[1])
                table(w * 0.32f, u * 3.0f, fl + u * 1.2f); book(w * 0.32f - u * 0.6f, fl - u * 0.05f); book(w * 0.32f + u * 0.5f, fl - u * 0.05f); candle(w * 0.32f, fl - u * 0.05f)
            }
            Room.WORKSHOP -> {
                walls(sh(PLASTER, 0.08f), FLAGSTONE)
                forge(w * 0.16f)
                tools(w * 0.5f, u * 1.3f)
                window(w * 0.84f, u * 1.5f, u * 1.6f, u * 2.0f)
                table(w * 0.52f, u * 3.4f, fl + u * 0.3f, u * 1.45f); rect(w * 0.52f - u * 1.4f, fl - u * 1.5f, u * 0.5f, u * 0.36f, IRON); rect(w * 0.52f + u * 0.3f, fl - u * 1.27f, u * 1.0f, u * 0.1f, LINEN)
                anvil(w * 0.3f, fl + u * 1.5f); crate(w * 0.86f, fl + u * 0.9f); crate(w * 0.92f, fl + u * 1.7f, u * 0.38f)
            }
            Room.TEMPLE -> {
                walls(STONEWORK, FLAGSTONE, posts = false, stone = true)
                rose(w * 0.5f, u * 1.9f, u * 1.25f)
                column(w * 0.16f); column(w * 0.84f)
                poly(DYES[4], w * 0.5f - u * 0.9f, fl, w * 0.5f + u * 0.9f, fl, w * 0.5f + u * 2.2f, h, w * 0.5f - u * 2.2f, h)       // the runner
                altar(w * 0.5f, fl + u * 0.2f)
                bench(w * 0.22f, u * 2.6f, fl + u * 1.4f); bench(w * 0.78f, u * 2.6f, fl + u * 1.4f)
                candle(w * 0.3f, fl); candle(w * 0.7f, fl)
            }
            Room.RAVENRY -> {
                walls(STONEWORK, PLANKS, posts = false, stone = true)
                pigeonholes(w * 0.28f, w * 0.34f, u * 3.9f)
                window(w * 0.66f, u * 1.3f, u * 1.9f, u * 2.4f)
                raven(w * 0.88f, fl - u * 2.3f)
                table(w * 0.62f, u * 2.8f, fl + u * 0.9f); rect(w * 0.62f - u * 0.9f, fl - u * 0.4f, u * 0.7f, u * 0.06f, LINEN); rect(w * 0.62f - u * 0.1f, fl - u * 0.42f, u * 0.6f, u * 0.06f, LINEN)
                line(w * 0.62f + u * 0.8f, fl - u * 0.36f, w * 0.62f + u * 1.05f, fl - u * 1.0f, u * 0.05f, LINEN); candle(w * 0.62f + u * 0.3f, fl - u * 0.36f)   // a quill
                crate(w * 0.12f, fl + u * 1.4f)
            }
            Room.THEATRE -> {
                walls(Color(0xFF4A3440), PLANKS, posts = false)
                for (i in 0..4) mask(w * (0.24f + i * 0.13f), u * (2.3f + (i % 2) * 0.7f), if (i % 2 == 0) LINEN else GOLD, i % 2 == 1)
                curtains(DYES[0])
                chest(w * 0.3f, fl + u * 0.4f); stool(w * 0.72f, fl + u * 0.5f)
                for (i in 0..7) { val x = w * (0.1f + i * 0.115f); dot(x, h - u * 0.35f, u * 0.16f, IRON); d.drawCircle(FLAME, u * 0.09f, Offset(x, h - u * 0.42f)); light(x, h - u * 0.5f, u * 1.5f) }   // the footlights
            }
            Room.SHOP -> {
                walls(PLASTER, PLANKS)
                shelves(w * 0.17f, w * 0.24f, u * 4.2f, 4, goods = true); shelves(w * 0.5f, w * 0.24f, u * 4.2f, 4, goods = true)
                window(w * 0.82f, u * 1.4f, u * 1.7f, u * 1.9f)
                counter(w * 0.78f, w * 0.34f, fl + u * 0.4f); candle(w * 0.86f, fl - u * 1.22f)
                lantern(w * 0.33f, u * 0.9f)
                crate(w * 0.12f, fl + u * 1.5f); crate(w * 0.25f, fl + u * 1.3f, u * 0.38f); keg(w * 0.42f, fl + u * 1.6f)
            }
            Room.BAKERY -> {
                walls(PLASTER, FLAGSTONE)
                oven(w * 0.19f)
                for (r in 0..2) { rect(w * 0.42f, fl - u * (1.6f + r * 1.1f), w * 0.26f, u * 0.14f, TIMBER); loaves(w * 0.43f, fl - u * (1.6f + r * 1.1f), 5 - r) }
                window(w * 0.84f, u * 1.4f, u * 1.6f, u * 1.9f)
                counter(w * 0.74f, w * 0.38f, fl + u * 0.5f); loaves(w * 0.6f, fl - u * 1.12f, 4); candle(w * 0.88f, fl - u * 1.12f)
                crate(w * 0.38f, fl + u * 1.5f); line(w * 0.3f, fl + u * 1.6f, w * 0.12f, fl - u * 0.6f, u * 0.08f, OAK); oval(w * 0.12f - u * 0.4f, fl - u * 0.9f, u * 0.8f, u * 0.4f, OAK)   // the peel
            }
            Room.BATH -> {
                walls(Color(0xFFD8D2C4), Color(0xFFBFC6C2), posts = false)
                column(w * 0.1f); column(w * 0.9f)
                window(w * 0.3f, u * 1.2f, u * 1.4f, u * 1.6f); window(w * 0.7f, u * 1.2f, u * 1.4f, u * 1.6f)
                for (i in 0..11) rect(w * (0.16f + i * 0.058f), fl - u * 1.5f, w * 0.05f, u * 0.5f, if (i % 2 == 0) AQUA else LINEN)   // a band of tiles
                pool(w * 0.5f, w * 0.56f, fl + u * 1.5f)
                bench(w * 0.5f, u * 2.4f, fl); round(w * 0.5f - u * 0.9f, fl - u * 0.82f, u * 0.8f, u * 0.24f, u * 0.08f, LINEN); round(w * 0.5f + u * 0.1f, fl - u * 0.82f, u * 0.8f, u * 0.24f, u * 0.08f, DYES[1])
                plant(w * 0.2f, fl + u * 0.2f); plant(w * 0.8f, fl + u * 0.2f)
            }
            Room.OBSERVATORY -> {
                walls(Color(0xFF3A3F55), PLANKS, posts = false)
                d.drawRect(sky, Offset(w * 0.5f - u * 1.2f, 0f), Size(u * 2.4f, fl - u * 2.2f)); stars(w * 0.5f - u * 1.2f, 0f, u * 2.4f, fl - u * 2.4f, 12)       // the slit in the dome
                rect(w * 0.5f - u * 1.35f, 0f, u * 0.15f, fl - u * 2.2f, IRON); rect(w * 0.5f + u * 1.2f, 0f, u * 0.15f, fl - u * 2.2f, IRON)
                dot(w * 0.17f, u * 2.4f, u * 1.2f, Color(0xFF232842)); d.drawCircle(c(GOLD), u * 1.2f, Offset(w * 0.17f, u * 2.4f), style = Stroke(u * 0.08f))         // a chart of the stars
                val rnd = Random(seed + 13); repeat(12) { val a = rnd.nextFloat() * 6.28f; val q = rnd.nextFloat() * u * 1.0f; d.drawCircle(LINEN, u * 0.05f, Offset(w * 0.17f + cos(a) * q, u * 2.4f + sin(a) * q)) }
                shelves(w * 0.86f, u * 2.4f, u * 4.0f, 4)
                telescope(w * 0.5f, fl + u * 0.9f)
                table(w * 0.2f, u * 2.4f, fl + u * 1.0f); candle(w * 0.2f - u * 0.5f, fl - u * 0.25f); book(w * 0.2f + u * 0.4f, fl - u * 0.25f)
            }
            Room.STABLE -> {
                walls(sh(OAK, 0.12f), Color(0xFFB79A6E))
                box(w * 0.24f, w * 0.26f, Color(0xFF8A5A3C)); box(w * 0.58f, w * 0.26f, Color(0xFFD9CDB8))
                lantern(w * 0.41f, u * 1.2f)
                hay(w * 0.86f, fl + u * 0.3f); hay(w * 0.8f, fl + u * 1.2f)
                line(w * 0.93f, fl + u * 0.2f, w * 0.96f, fl - u * 2.6f, u * 0.08f, OAK); for (i in -1..1) line(w * 0.96f, fl - u * 2.6f, w * 0.96f + i * u * 0.16f, fl - u * 3.1f, u * 0.05f, IRON)   // a hay fork
                poly(IRON, w * 0.4f - u * 0.4f, fl + u * 1.0f, w * 0.4f + u * 0.4f, fl + u * 1.0f, w * 0.4f + u * 0.3f, fl + u * 1.6f, w * 0.4f - u * 0.3f, fl + u * 1.6f)                                   // a bucket
            }
            Room.OFFICE -> {
                walls(Color(0xFFD9DCE0), Color(0xFF8D8F96), posts = false)
                skyline(w * 0.5f, u * 1.0f, w * 0.56f, u * 3.0f)
                desk(w * 0.24f, fl + u * 0.9f); desk(w * 0.76f, fl + u * 0.9f)
                plant(w * 0.08f, fl + u * 0.2f); plant(w * 0.92f, fl + u * 0.2f)
                rect(w * 0.5f - u * 0.5f, fl - u * 1.3f, u * 1.0f, u * 1.3f, Color(0xFF6E7B7A)); dot(w * 0.5f, fl - u * 1.5f, u * 0.3f, AQUA)   // the water cooler
            }
            Room.BUNKER -> {
                walls(Color(0xFF7F8684), Color(0xFF6B6F6E), posts = false)
                line(0f, u * 0.6f, w, u * 0.6f, u * 0.22f, IRON); line(0f, u * 1.1f, w, u * 1.1f, u * 0.12f, sh(BRICK, 0.2f))                 // pipes under the ceiling
                lockers(w * 0.06f, 3)
                dot(w * 0.5f, fl - u * 1.9f, u * 1.7f, sh(IRON, 0.1f)); dot(w * 0.5f, fl - u * 1.9f, u * 1.45f, Color(0xFF5E6665))              // the hatch
                d.drawCircle(c(IRON), u * 0.6f, Offset(w * 0.5f, fl - u * 1.9f), style = Stroke(u * 0.12f)); for (i in 0..2) line(w * 0.5f, fl - u * 1.9f, w * 0.5f + cos(i * 2.09f) * u * 0.6f, fl - u * 1.9f + sin(i * 2.09f) * u * 0.6f, u * 0.1f, IRON)
                rect(w * 0.74f, fl - u * 2.6f, w * 0.2f, u * 0.16f, IRON); rect(w * 0.74f, fl - u * 1.2f, w * 0.2f, u * 0.16f, IRON)             // a bunk
                round(w * 0.745f, fl - u * 2.95f, w * 0.19f, u * 0.36f, u * 0.1f, dye); round(w * 0.745f, fl - u * 1.55f, w * 0.19f, u * 0.36f, u * 0.1f, other)
                rect(w * 0.74f, fl - u * 2.9f, u * 0.12f, u * 2.9f, IRON); rect(w * 0.94f - u * 0.12f, fl - u * 2.9f, u * 0.12f, u * 2.9f, IRON)
                lantern(w * 0.3f, u * 1.6f); crate(w * 0.3f, fl + u * 1.3f); crate(w * 0.4f, fl + u * 1.6f, u * 0.36f)
            }
            Room.COURT -> {
                walls(PLASTER, OAK)
                window(w * 0.14f, u * 1.1f, u * 1.5f, u * 3f); window(w * 0.86f, u * 1.1f, u * 1.5f, u * 3f)
                // The scales over the judge's chair, and the high bench below them.
                val cx = w * 0.5f; rect(cx - u * 2f, u * 0.5f, u * 4f, u * 3.6f, DYES[0]); rect(cx - u * 2f, u * 0.5f, u * 4f, u * 0.14f, STRAW)
                line(cx, u * 1f, cx, u * 3.2f, u * 0.14f, STRAW); line(cx - u * 1.2f, u * 1.4f, cx + u * 1.2f, u * 1.4f, u * 0.12f, STRAW); line(cx - u * 0.6f, u * 3.2f, cx + u * 0.6f, u * 3.2f, u * 0.16f, STRAW); dot(cx, u * 1f, u * 0.16f, STRAW)
                for (s in listOf(-1f, 1f)) { val x = cx + s * u * 1.2f; line(x, u * 1.4f, x - u * 0.45f, u * 2.4f, u * 0.05f, STRAW); line(x, u * 1.4f, x + u * 0.45f, u * 2.4f, u * 0.05f, STRAW); line(x - u * 0.55f, u * 2.4f, x + u * 0.55f, u * 2.4f, u * 0.16f, STRAW) }
                rect(cx - u * 2.9f, fl - u * 1.9f, u * 5.8f, u * 2.2f, OAK); rect(cx - u * 3.1f, fl - u * 2.05f, u * 6.2f, u * 0.24f, PLANKS); for (i in 0..3) rect(cx - u * 2.6f + i * u * 1.35f, fl - u * 1.5f, u * 1.05f, u * 1.4f, sh(OAK, 0.2f))
                rect(cx + u * 1.5f, fl - u * 2.2f, u * 0.6f, u * 0.14f, sh(OAK, 0.3f)); line(cx + u * 1.8f, fl - u * 2.35f, cx + u * 2.3f, fl - u * 2.65f, u * 0.08f, OAK); book(cx - u * 1.9f, fl - u * 2.05f)
                for (s in listOf(-1f, 1f)) { val x = cx + s * w * 0.36f; rect(x - u * 1.5f, fl + u * 0.1f, u * 3f, u * 1.3f, PLANKS); rect(x - u * 1.6f, fl - u * 0.02f, u * 3.2f, u * 0.18f, PLANKS) }
                rug(w * 0.5f, fl + u * 1.9f, w * 0.3f, DYES[0])
            }
            Room.COUNCIL -> {
                walls(PLASTER, FLAGSTONE)
                window(w * 0.13f, u * 1.4f, u * 1.6f, u * 2.4f)
                shelves(w * 0.88f, u * 2.4f, u * 4.4f, 4)
                // The big map on the wall: a river, roads and a pin for every place one can travel to.
                val ml = w * 0.27f; val mw = w * 0.46f; val mt = u * 0.8f; val mh = u * 3.5f
                rect(ml - u * 0.14f, mt - u * 0.14f, mw + u * 0.28f, mh + u * 0.28f, OAK); rect(ml, mt, mw, mh, Color(0xFFE6D3A6))
                line(ml + mw * 0.1f, mt + mh * 0.05f, ml + mw * 0.3f, mt + mh * 0.5f, u * 0.14f, AQUA); line(ml + mw * 0.3f, mt + mh * 0.5f, ml + mw * 0.2f, mt + mh * 0.95f, u * 0.14f, AQUA)
                val pins = listOf(0.5f to 0.52f, 0.72f to 0.24f, 0.86f to 0.6f, 0.62f to 0.82f, 0.13f to 0.6f, 0.4f to 0.18f)
                pins.drop(1).forEach { (px, py) -> line(ml + mw * 0.5f, mt + mh * 0.52f, ml + mw * px, mt + mh * py, u * 0.05f, sh(STRAW, 0.35f)) }
                pins.forEachIndexed { i, (px, py) -> dot(ml + mw * px, mt + mh * py, u * (if (i == 0) 0.2f else 0.14f), DYES[i % DYES.size]) }
                rug(w * 0.5f, fl + u * 1.7f, w * 0.5f, DYES[1])
                table(w * 0.5f, u * 5.2f, fl + u * 0.6f, top = OAK); candle(w * 0.5f - u * 2.1f, fl - u * 0.65f); book(w * 0.5f + u * 1.6f, fl - u * 0.65f); rect(w * 0.5f - u * 0.7f, fl - u * 0.7f, u * 1.1f, u * 0.06f, LINEN)
                chest(w * 0.12f, fl + u * 1.0f)
            }
            Room.MARKET -> {
                open(0.5f, hills = false)
                for (i in 0..5) farHouse(w * (0.06f + i * 0.18f), u * 1.7f, u * (1.5f + (i % 3) * 0.4f), listOf(BRICK, Color(0xFF5E7184), Color(0xFF9A6A4A))[i % 3])
                paved()
                stall(w * 0.2f, fl + u * 1.6f, DYES[0], 0); stall(w * 0.52f, fl + u * 1.2f, DYES[1], 2); stall(w * 0.82f, fl + u * 1.7f, DYES[3], 1)
                crate(w * 0.36f, fl + u * 2.6f); keg(w * 0.66f, fl + u * 2.7f, u * 0.4f); crate(w * 0.42f, fl + u * 3.2f, u * 0.38f)
            }
            Room.WOODS -> {
                open(0.56f)
                for (i in 0..8) tree(w * (0.03f + i * 0.12f), fl + u * (0.1f + (i % 2) * 0.25f), u * (0.9f + (i % 3) * 0.2f), land.pines && i % 2 == 0)
                lane(w * 0.5f, u * 0.4f, u * 2.6f)
                tree(w * 0.1f, fl + u * 2.6f, u * 1.7f, land.pines); tree(w * 0.92f, fl + u * 2.9f, u * 1.9f)
                log(w * 0.3f, fl + u * 2.4f)
                for (i in 0..2) { dot(w * 0.72f + i * u * 0.4f, fl + u * 2.2f, u * 0.14f, DYES[0]); line(w * 0.72f + i * u * 0.4f, fl + u * 2.2f, w * 0.72f + i * u * 0.4f, fl + u * 2.45f, u * 0.07f, LINEN) }   // mushrooms
                if (t > 0.5f) for (i in 0..7) d.drawCircle(LAMP.copy(alpha = t * (0.3f + 0.6f * abs(sin(clock * 1.6f + i)))), u * 0.06f, Offset(w * (0.1f + i * 0.11f) + sin(clock * 0.5f + i) * u, fl + u * (0.4f + (i % 4) * 0.7f)))
            }
            Room.WATERSIDE -> {
                open(0.42f)
                for (i in 0..5) tree(w * (0.05f + i * 0.19f), fl + u * 0.1f, u * 0.6f, land.pines && i % 2 == 1)
                water(fl + u * 0.1f, h - u * 2.2f)
                boat(w * 0.76f, fl + u * 1.6f)
                rect(0f, h - u * 2.2f, w, u * 2.2f, land.near); line(0f, h - u * 2.2f, w, h - u * 2.2f, u * 0.12f, land.edge)
                jetty(w * 0.42f, fl + u * 2.2f, u * 1.6f, h - u * 2.0f - (fl + u * 2.2f))
                reeds(w * 0.08f, h - u * 2.0f); reeds(w * 0.6f, h - u * 2.05f)
                log(w * 0.84f, h - u * 0.8f)
            }
            Room.GARDEN -> {
                open(0.52f)
                round(-u, fl - u * 0.9f, w + u * 2, u * 1.5f, u * 0.7f, sh(land.leaf, 0.1f))                               // the hedge
                tree(w * 0.86f, fl + u * 1.2f, u * 1.6f); gardenBench(w * 0.8f, fl + u * 2.0f)
                lane(w * 0.42f, u * 0.5f, u * 2.4f)
                flowerbed(w * 0.16f, fl + u * 1.3f, w * 0.26f); flowerbed(w * 0.2f, fl + u * 2.6f, w * 0.3f); flowerbed(w * 0.62f, fl + u * 0.9f, w * 0.2f)
                if (t < 0.5f) for (i in 0..2) { val x = w * (0.2f + i * 0.25f) + sin(clock * 0.9f + i * 2f) * u * 1.2f; val y = fl + u * (0.4f + i * 0.5f) + cos(clock * 1.3f + i) * u * 0.4f; val f = abs(sin(clock * 9f + i)) * u * 0.12f
                    d.drawOval(DYES[(i + 3) % DYES.size], Offset(x - f, y), Size(f, u * 0.16f)); d.drawOval(DYES[(i + 3) % DYES.size], Offset(x, y), Size(f, u * 0.16f)) }   // butterflies
            }
            Room.GATEWAY -> { open(0.64f); gateArch() }
            Room.PLAZA -> {
                open(0.46f, hills = false)
                for (i in 0..5) farHouse(w * (0.07f + i * 0.175f), u * 1.8f, u * (1.6f + (i % 2) * 0.5f), listOf(BRICK, Color(0xFF5E7184), Color(0xFFC08A3E))[i % 3])
                paved()
                fountain(w * 0.5f, fl + u * 2.6f)
                lamppost(w * 0.12f, fl + u * 1.4f); lamppost(w * 0.88f, fl + u * 1.4f)
                gardenBench(w * 0.2f, fl + u * 3.4f); crate(w * 0.86f, fl + u * 3.2f)
            }
            Room.CAMP -> {
                open(0.56f)
                tent(w * 0.2f, fl + u * 1.3f, u * 1.9f, DYES[3]); tent(w * 0.82f, fl + u * 1.0f, u * 1.6f, DYES[1])
                campfire(w * 0.5f, fl + u * 2.2f)
                log(w * 0.34f, fl + u * 2.9f); log(w * 0.68f, fl + u * 2.9f); crate(w * 0.92f, fl + u * 2.4f)
            }
            Room.RUINS -> {
                open(0.56f)
                brokenWall(w * 0.2f, fl + u * 0.8f, u * 1.7f); brokenWall(w * 0.74f, fl + u * 0.5f, u * 1.4f)
                rect(w * 0.48f, fl - u * 2.6f, u * 0.4f, u * 3.2f, STONEWORK); rect(w * 0.48f - u * 0.12f, fl - u * 2.7f, u * 0.64f, u * 0.2f, sh(STONEWORK, 0.2f))   // one column still stands
                line(w * 0.9f, fl + u * 1.6f, w * 0.9f, fl - u * 1.4f, u * 0.14f, TIMBER); line(w * 0.9f, fl - u * 0.6f, w * 0.96f, fl - u * 1.5f, u * 0.08f, TIMBER); line(w * 0.9f, fl - u * 0.2f, w * 0.84f, fl - u * 1.1f, u * 0.08f, TIMBER)   // a dead tree
                for (i in 0..6) dot(w * (0.3f + i * 0.07f), fl + u * (2.2f + (i % 3) * 0.4f), u * (0.14f + (i % 2) * 0.08f), sh(STONEWORK, 0.15f))
            }
            Room.CAVE -> cave()
            Room.SHIP -> ship()
            Room.DESERT -> desert()
            Room.PASS -> pass()
            Room.HARBOUR -> harbour()
            Room.BRIDGE -> bridge()
            Room.ALLEY -> alley()
            Room.GRAVEYARD -> graveyard()
            Room.DUNGEON -> dungeon()
            Room.STARSHIP -> starship()
            Room.CORRIDOR -> corridor()
            Room.NEON -> neon()
            Room.CLASSROOM -> classroom()
            Room.WARD -> ward()
            Room.STORE -> store()
            Room.PLATFORM -> platform()
            Room.COMPARTMENT -> compartment()
            Room.STAGE -> {
                open(0.6f)
                rect(u * 0.6f, fl - u * 4.4f, w - u * 1.2f, u * 4.6f, Color(0xFF3B2F3A))                                   // the back cloth
                curtains(DYES[0], fl - u * 4.6f, fl + u * 0.2f)
                rect(0f, fl + u * 0.2f, w, u * 1.0f, OAK); rect(0f, fl + u * 0.2f, w, u * 0.14f, sh(OAK, 0.3f)); var x = u * 0.4f; while (x < w) { line(x, fl + u * 0.4f, x, fl + u * 1.2f, u * 0.04f, sh(OAK, 0.3f)); x += u * 0.9f }
                for (i in 0..8) { val lx = w * (0.08f + i * 0.105f); d.drawCircle(FLAME, u * 0.1f, Offset(lx, fl - u * 3.8f + sin(i * 0.8f) * u * 0.15f)); light(lx, fl - u * 3.8f, u * 1.2f) }
                bench(w * 0.3f, u * 3.0f, h - u * 0.5f); bench(w * 0.72f, u * 3.0f, h - u * 0.5f)
            }
            Room.LOOKOUT -> {
                open(0.62f)
                for (i in 0..6) farHouse(w * (0.05f + i * 0.15f), u * 0.9f, u * (0.5f + (i % 3) * 0.2f), listOf(BRICK, Color(0xFF5E7184), Color(0xFFC08A3E))[i % 3])
                for (i in 0..4) tree(w * (0.12f + i * 0.2f), fl + u * (0.5f + (i % 2) * 0.3f), u * 0.5f, land.pines)
                rect(0f, h - u * 1.6f, w, u * 1.6f, OAK); var x = 0f; while (x < w) { line(x, h - u * 1.6f, x, h, u * 0.04f, sh(OAK, 0.3f)); x += u * 1.1f }   // the platform you stand on
                x = u * 0.3f; while (x < w) { rect(x, h - u * 3.2f, u * 0.2f, u * 1.6f, TIMBER); x += u * 1.9f }
                rect(0f, h - u * 3.3f, w, u * 0.2f, TIMBER); rect(0f, h - u * 2.5f, w, u * 0.12f, TIMBER)
                telescope(w * 0.8f, h - u * 1.3f)
            }
        }
    }
}

/** Snow lies on everything that is outside. */
private fun grounded(land: Land, weather: Weather) = if (weather != Weather.SNOW) land else { val white = { c: Color, k: Float -> lerp(c, Color(0xFFF1F6FC), k) }; land.copy(near = white(land.near, 0.86f), far = white(land.far, 0.8f), tuft = white(land.tuft, 0.6f), path = white(land.path, 0.7f), leaf = white(land.leaf, 0.42f), leafLight = white(land.leafLight, 0.8f), flowers = false) }

/** The same picture without people and standing still: for covers. */
@Composable
fun ScenePainting(v: View, modifier: Modifier = Modifier) = Canvas(modifier.clipToBounds()) { paintView(v) }
internal fun DrawScope.paintView(v: View) = if (size.height < 9f || size.width < 1f) Unit else Scene(this, v.night, 1.3f, v.seed, grounded(landOf(v.world), v.weather), v.weather == Weather.SNOW).run { if (!elsewhere(v.room, v.world)) paint(v.room); fall(v.weather); finish() }

/**
 * The inside of a place with whoever is there. [seed] makes two rooms of the same kind differ
 * (a companion's own colours); [world] gives the land outside its colours.
 */
@Composable
fun RoomScene(
    room: Room, figures: List<Figure>, modifier: Modifier = Modifier, seed: Int = 0, world: String = "velthar",
    night: Float? = null, weather: Weather = Weather.CLEAR,   // a story's own hour and sky; null: the real clock
    names: Boolean = true,
    walk: Boolean = false,                                    // you walk about in here: tap the floor, or someone to go over to them
    onFigure: ((Figure) -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val t = night ?: rememberNight()
    val land = remember(world) { landOf(world) }
    val ground = remember(land, weather) { grounded(land, weather) }
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { while (true) { delay(50); clock.floatValue += 0.05f } }   // fires flicker, steam rises
    val shape = MaterialTheme.shapes.large
    BoxWithConstraints(modifier.clip(shape).border(1.dp, cs.outlineVariant, shape)) {
        val head = if (maxHeight < 190.dp) 30.dp else 42.dp
        val me = if (walk) figures.firstOrNull { it.kind == Figure.Kind.ME } else null
        val others = if (me == null) figures else figures.filter { it !== me }
        val shown = others.take(((maxWidth - (if (me == null) 24.dp else 100.dp)) / (head * 1.45f)).toInt().coerceIn(1, 6))
        val scope = rememberCoroutineScope()
        val density = LocalDensity.current
        val wide = constraints.maxWidth.toFloat(); val high = constraints.maxHeight.toFloat()
        // You come in at the left; x and y are where your feet are, as parts of the picture.
        val at = remember { Animatable(Offset(if (paintInline) 0.12f else -0.06f, 0.965f), Offset.VectorConverter) }
        val spots = remember { mutableMapOf<String, Float>() }
        fun go(to: Offset, then: () -> Unit = {}) { scope.launch { val far = (to - at.value).getDistance(); at.animateTo(to, tween((far * 1500).toInt().coerceIn(150, 1300), easing = LinearEasing)); then() } }
        if (me != null) LaunchedEffect(Unit) { at.animateTo(Offset(0.12f, 0.965f), tween(600)) }
        Canvas(Modifier.fillMaxSize().then(if (me == null) Modifier else Modifier.pointerInput(Unit) { detectTapGestures { p -> go(Offset((p.x / size.width).coerceIn(0.06f, 0.94f), (p.y / size.height).coerceIn(0.8f, 0.98f))) } })) {
            Scene(this, t, clock.floatValue, seed, ground, weather == Weather.SNOW).run { if (!elsewhere(room, world)) paint(room); fall(weather); finish() }
        }
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp, start = if (me == null) 0.dp else 50.dp).zIndex(1f), horizontalArrangement = Arrangement.spacedBy(head * 0.22f), verticalAlignment = Alignment.Bottom) {
            shown.forEach { f ->
                Column(Modifier.onGloballyPositioned { spots[f.id] = it.boundsInRoot().center.x }, horizontalAlignment = Alignment.CenterHorizontally) {
                    if (!f.says.isNullOrBlank()) Surface(Modifier.widthIn(max = 124.dp).padding(bottom = if (f.badge.isNullOrBlank()) 2.dp else head * 0.5f), shape = RoundedCornerShape(10.dp), color = cs.surface, shadowElevation = 2.dp) {
                        Text(f.says, Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Figurine(f, head, onClick = onFigure?.let { on -> { if (me == null) on(f) else go(Offset(((spots[f.id] ?: 0f) - (spots["#"] ?: 0f) - with(density) { head.toPx() } * 0.95f) / wide, 0.97f)) { on(f) } } })
                    if (names) Text(f.name, Modifier.widthIn(max = head * if (shown.size > 3) 1.5f else 1.5f * density.fontScale.coerceIn(1f, 1.5f)).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.42f)).padding(horizontal = 4.dp),
                        style = MaterialTheme.typography.labelSmall, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (others.size > shown.size) Text(tr("+${others.size - shown.size} weitere", "+${others.size - shown.size} more"), Modifier.align(Alignment.TopEnd).padding(8.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelMedium, color = OnImage)
        if (me != null) {
            Box(Modifier.fillMaxSize().onGloballyPositioned { spots["#"] = it.boundsInRoot().left })
            Figurine(me, head, Modifier.zIndex(if (at.value.y < 0.93f) 0.5f else 2f).offset { IntOffset((at.value.x * wide - (head * 0.6f).toPx()).toInt(), (at.value.y * high - (head * 1.62f).toPx()).toInt()) }.graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 1f); val k = 0.78f + (at.value.y - 0.8f) * 1.3f; scaleX = k; scaleY = k   // farther back, smaller
                if (at.isRunning) { val f = at.value.x * 60f + at.value.y * 40f; translationY = -abs(sin(f)) * 4.dp.toPx(); rotationZ = sin(f) * 5f } else translationY = sin(clock.floatValue * 1.4f) * 0.6.dp.toPx()
            })
        }
    }
}
