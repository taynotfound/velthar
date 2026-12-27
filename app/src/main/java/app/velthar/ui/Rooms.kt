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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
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
    HALL, CHAMBER, TAVERN, LIBRARY, WORKSHOP, TEMPLE, RAVENRY, THEATRE, SHOP, BAKERY, BATH, OBSERVATORY, STABLE, OFFICE, BUNKER, COUNCIL,
    MARKET, WOODS, WATERSIDE, GARDEN, GATEWAY, PLAZA, CAMP, RUINS, STAGE, LOOKOUT,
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
    }
}

private val PLASTER = Color(0xFFE8D9BC)
private val STONEWORK = Color(0xFFB7AE9F)
private val BRICK = Color(0xFFA9654A)
private val TIMBER = Color(0xFF5E4130)
private val OAK = Color(0xFF9A6E48)
private val PLANKS = Color(0xFFB08458)
private val FLAGSTONE = Color(0xFF9C968A)
private val LINEN = Color(0xFFF1E9D8)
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
private val DYES = listOf(0xFFB5483C, 0xFF3E6F9E, 0xFF5B8C5A, 0xFFC89B3C, 0xFF7A5490).map { Color(it) }

/**
 * Paints one room. [t]: how dark it is outside, 0 day … 1 night · [clock]: seconds, for what flickers ·
 * [seed]: whose room it is, so no two look alike.
 */
private class Scene(val d: DrawScope, val t: Float, val clock: Float, val seed: Int, val land: Land) {
    val w = d.size.width
    val h = d.size.height
    val u = h / 8.5f                // one unit of furniture: a little more than a tenth of the picture's height
    var fl = h * 0.7f               // where the wall meets the floor; outdoors the horizon
    var dim = 0.5f                  // indoors the night only dims, lamps are lit; outdoors it falls fully

    fun c(color: Color, k: Float = dim) = lerp(color, Color(color.red * 0.34f, color.green * 0.38f, color.blue * 0.54f, color.alpha), (t * k).coerceAtMost(1f))
    fun sh(color: Color, k: Float = 0.15f) = lerp(color, Color.Black, k)
    fun rect(x: Float, y: Float, rw: Float, rh: Float, color: Color) = d.drawRect(c(color), Offset(x, y), Size(rw, rh))
    fun round(x: Float, y: Float, rw: Float, rh: Float, r: Float, color: Color) = d.drawRoundRect(c(color), Offset(x, y), Size(rw, rh), CornerRadius(r))
    fun oval(x: Float, y: Float, rw: Float, rh: Float, color: Color) = d.drawOval(c(color), Offset(x, y), Size(rw, rh))
    fun dot(x: Float, y: Float, r: Float, color: Color) = d.drawCircle(c(color), r, Offset(x, y))
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, lw: Float, color: Color) = d.drawLine(c(color), Offset(x1, y1), Offset(x2, y2), lw, StrokeCap.Round)
    fun poly(color: Color, vararg p: Float) = d.drawPath(Path().apply { moveTo(p[0], p[1]); var i = 2; while (i < p.size) { lineTo(p[i], p[i + 1]); i += 2 }; close() }, c(color))
    fun shadow(x: Float, y: Float, rx: Float) = d.drawOval(Color.Black.copy(alpha = 0.16f), Offset(x - rx, y - rx * 0.14f), Size(rx * 2, rx * 0.28f))
    /** Warm light around a flame: faint by day, strong at night. */
    fun light(x: Float, y: Float, r: Float, strength: Float = 1f) {
        val o = Offset(x, y)
        d.drawCircle(Brush.radialGradient(listOf(LAMP.copy(alpha = ((0.12f + 0.3f * t) * strength).coerceAtMost(0.6f)), Color.Transparent), o, r), r, o)
    }
    val sky get() = lerp(Color(0xFF9CCBE8), Color(0xFF131B34), t)
    fun stars(x: Float, y: Float, sw: Float, sh: Float, n: Int) {
        if (t <= 0.45f) return
        val rnd = Random(seed + n)
        repeat(n) { i -> d.drawCircle(Color.White.copy(alpha = (t - 0.45f) * 1.6f * (0.45f + 0.55f * abs(sin(clock * 1.3f + i)))), u * 0.035f, Offset(x + rnd.nextFloat() * sw, y + rnd.nextFloat() * sh)) }
    }

    // ------------------------------------------------------------------------------------------ indoors

    fun walls(wall: Color, floor: Color, posts: Boolean = true, stone: Boolean = false) {
        rect(0f, 0f, w, fl, wall)
        if (stone) { val rnd = Random(seed); repeat(28) { round(rnd.nextFloat() * w, rnd.nextFloat() * fl, u * 0.9f, u * 0.4f, u * 0.1f, sh(wall, 0.07f)) } }
        rect(0f, fl - u * 1.5f, w, u * 1.5f, sh(wall, 0.1f))                       // the lower wall, darker
        rect(0f, fl - u * 1.56f, w, u * 0.1f, TIMBER)
        if (posts) { rect(0f, 0f, w, u * 0.45f, TIMBER); for (i in 0..3) rect(w * i / 3f - u * 0.14f, 0f, u * 0.28f, fl, TIMBER) }
        rect(0f, fl, w, h - fl, floor)
        for (i in 1..3) { val y = fl + (h - fl) * (i * i) / 12f; line(0f, y, w, y, u * 0.04f, sh(floor, 0.22f)) }   // boards, wider towards you
        val rnd = Random(seed + 7)
        repeat(10) {
            val x = rnd.nextFloat() * w; val row = rnd.nextInt(3)
            line(x, fl + (h - fl) * (row * row) / 12f, x, (fl + (h - fl) * ((row + 1) * (row + 1)) / 12f).coerceAtMost(h), u * 0.03f, sh(floor, 0.22f))
        }
        rect(0f, fl - u * 0.08f, w, u * 0.16f, sh(TIMBER, 0.1f))                    // skirting board
    }

    /** A window onto the sky of the real hour: a cloud by day, stars at night. */
    fun window(x: Float, y: Float, ww: Float, wh: Float) {
        val l = x - ww / 2
        rect(l - u * 0.14f, y - u * 0.14f, ww + u * 0.28f, wh + u * 0.28f, TIMBER)
        d.drawRect(sky, Offset(l, y), Size(ww, wh))
        if (t < 0.5f) d.drawOval(Color.White.copy(alpha = 0.55f * (1f - t * 2f)), Offset(l + ww * 0.2f + sin(clock * 0.05f) * ww * 0.12f, y + wh * 0.25f), Size(ww * 0.5f, wh * 0.2f))
        stars(l, y, ww, wh * 0.8f, 5)
        line(x, y, x, y + wh, u * 0.07f, TIMBER); line(l, y + wh / 2, l + ww, y + wh / 2, u * 0.07f, TIMBER)
        rect(l - u * 0.22f, y + wh + u * 0.1f, ww + u * 0.44f, u * 0.14f, sh(TIMBER, 0.1f))
    }

    fun fire(x: Float, y: Float, k: Float) {
        for (i in -1..1) {
            val f = 0.72f + 0.28f * sin(clock * (8f + i * 1.7f) + i * 2f)
            val tip = y - k * f * (if (i == 0) 1f else 0.68f)
            d.drawPath(Path().apply { moveTo(x + i * k * 0.3f - k * 0.2f, y); lineTo(x + i * k * 0.3f + sin(clock * 5f + i) * k * 0.06f, tip); lineTo(x + i * k * 0.3f + k * 0.2f, y); close() }, FIRE)
        }
        d.drawPath(Path().apply { moveTo(x - k * 0.14f, y); lineTo(x, y - k * 0.5f * (0.8f + 0.2f * sin(clock * 11f))); lineTo(x + k * 0.14f, y); close() }, FLAME)
    }

    fun hearth(x: Float, wide: Float = 1f) {
        val bw = u * 2.9f * wide; val bh = u * 3.1f
        rect(x - bw * 0.3f, 0f, bw * 0.6f, fl - bh, sh(STONEWORK, 0.06f))                         // the chimney breast
        rect(x - bw / 2, fl - bh, bw, bh, STONEWORK)
        val rnd = Random(seed + 3)
        repeat(8) { round(x - bw / 2 + rnd.nextFloat() * (bw - u * 0.7f), fl - bh + rnd.nextFloat() * (bh - u * 0.4f), u * 0.6f, u * 0.3f, u * 0.08f, sh(STONEWORK, 0.1f)) }
        rect(x - bw / 2 - u * 0.16f, fl - bh - u * 0.24f, bw + u * 0.32f, u * 0.28f, TIMBER)       // the mantel
        val ow = bw * 0.58f; val oh = bh * 0.6f
        d.drawCircle(SOOT, ow / 2, Offset(x, fl - oh + ow / 2)); d.drawRect(SOOT, Offset(x - ow / 2, fl - oh + ow / 2), Size(ow, oh - ow / 2))
        line(x - ow * 0.3f, fl - u * 0.1f, x + ow * 0.3f, fl - u * 0.16f, u * 0.18f, TIMBER); line(x - ow * 0.25f, fl - u * 0.2f, x + ow * 0.28f, fl - u * 0.08f, u * 0.16f, sh(TIMBER, 0.2f))
        fire(x, fl - u * 0.16f, oh * 0.62f)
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
        oval(x - rw / 2, y - rw * 0.13f, rw, rw * 0.26f, color)
        d.drawOval(c(LINEN).copy(alpha = 0.5f), Offset(x - rw * 0.4f, y - rw * 0.1f), Size(rw * 0.8f, rw * 0.2f), style = Stroke(u * 0.05f))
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
        fl = h * horizon; dim = 1.15f
        d.drawRect(Brush.verticalGradient(listOf(sky, lerp(sky, Color(0xFFF3E3C2), 0.45f * (1f - t))), endY = fl), size = Size(w, fl))
        stars(0f, 0f, w, fl * 0.7f, 22)
        if (t < 0.5f) d.drawCircle(Color(0xFFFFF1B8).copy(alpha = 1f - t), u * 0.55f, Offset(w * 0.84f, u * 1.5f))
        else { d.drawCircle(Color(0xFFF2EFDF), u * 0.5f, Offset(w * 0.84f, u * 1.5f)); d.drawCircle(sky, u * 0.42f, Offset(w * 0.84f + u * 0.22f, u * 1.38f)) }
        if (hills) { oval(-w * 0.2f, fl - u * 1.3f, w * 0.8f, u * 2.6f, lerp(land.far, Color(0xFF9CCBE8), 0.35f)); oval(w * 0.4f, fl - u * 0.9f, w * 0.9f, u * 1.8f, lerp(land.far, Color(0xFF9CCBE8), 0.2f)) }
        d.drawRect(Brush.verticalGradient(listOf(c(land.far), c(land.near)), startY = fl, endY = h), Offset(0f, fl), Size(w, h - fl))
        val rnd = Random(seed + 2)
        repeat(40) { val x = rnd.nextFloat() * w; val y = fl + rnd.nextFloat() * (h - fl); line(x, y, x + u * 0.05f, y - u * 0.16f, u * 0.04f, land.tuft) }
    }
    /** Cobbles instead of grass. */
    fun paved() {
        rect(0f, fl, w, h - fl, land.path)
        val rnd = Random(seed + 9)
        repeat(46) { val y = fl + rnd.nextFloat() * (h - fl); val k = 0.5f + (y - fl) / (h - fl); oval(rnd.nextFloat() * w, y, u * 0.5f * k, u * 0.2f * k, sh(land.path, 0.1f)) }
    }
    /** A way that leads off into the distance. */
    fun lane(x: Float, far: Float, near: Float) = poly(land.path, x - far, fl, x + far, fl, x + near, h, x - near, h)
    fun farHouse(x: Float, hw: Float, hh: Float, roof: Color) {
        rect(x - hw / 2, fl - hh, hw, hh, sh(PLASTER, 0.08f)); poly(roof, x - hw * 0.62f, fl - hh, x, fl - hh - hw * 0.5f, x + hw * 0.62f, fl - hh)
        d.drawRect(lerp(Color(0xFF7FA0B0), LAMP, t), Offset(x - hw * 0.14f, fl - hh * 0.7f), Size(hw * 0.28f, hh * 0.3f))
    }
    fun tree(x: Float, by: Float, r: Float, pine: Boolean = false) {
        shadow(x, by, r * 0.9f)
        rect(x - r * 0.12f, by - r * 0.9f, r * 0.24f, r * 0.9f, TIMBER)
        if (pine) { poly(land.leaf, x - r * 0.8f, by - r * 0.6f, x, by - r * 2.0f, x + r * 0.8f, by - r * 0.6f); poly(land.leafLight, x - r * 0.6f, by - r * 1.4f, x, by - r * 2.7f, x + r * 0.6f, by - r * 1.4f) }
        else { dot(x, by - r * 1.5f, r, land.leaf); dot(x + r * 0.35f, by - r * 1.25f, r * 0.7f, sh(land.leaf, 0.12f)); dot(x - r * 0.3f, by - r * 1.8f, r * 0.6f, land.leafLight) }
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

    fun paint(room: Room) {
        val dye = DYES[Math.floorMod(seed, DYES.size)]
        val other = DYES[Math.floorMod(seed / 7 + 2, DYES.size)]
        when (room) {
            Room.HALL -> {
                walls(PLASTER, PLANKS)
                // The fire burns off centre: whoever stands in the middle of the room should not wear it as a crown.
                banner(w * 0.09f, u * 0.9f, DYES[0]); window(w * 0.55f, u * 1.5f, u * 1.7f, u * 2.2f)
                hearth(w * 0.31f, 1.12f)
                shelves(w * 0.86f, u * 2.6f, u * 4.4f, 4)
                rug(w * 0.5f, fl + u * 1.5f, w * 0.5f, DYES[0])
                table(w * 0.7f, u * 2.4f, fl + u * 1.1f); candle(w * 0.7f - u * 0.6f, fl - u * 0.15f); book(w * 0.7f + u * 0.4f, fl - u * 0.15f)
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
                lantern(w * 0.52f, u * 1.0f)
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

/**
 * The inside of a place with whoever is there. [seed] makes two rooms of the same kind differ
 * (a companion's own colours); [world] gives the land outside its colours.
 */
@Composable
fun RoomScene(room: Room, figures: List<Figure>, modifier: Modifier = Modifier, seed: Int = 0, world: String = "velthar", onFigure: ((Figure) -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    val t = rememberNight()
    val land = remember(world) { landOf(world) }
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { while (true) { delay(50); clock.floatValue += 0.05f } }   // fires flicker, steam rises
    val shape = MaterialTheme.shapes.large
    BoxWithConstraints(modifier.clip(shape).border(1.dp, cs.outlineVariant, shape)) {
        Canvas(Modifier.fillMaxSize()) { Scene(this, t, clock.floatValue, seed, land).paint(room) }
        val head = if (maxHeight < 190.dp) 30.dp else 42.dp
        val shown = figures.take(((maxWidth - 40.dp) / (head * 1.45f)).toInt().coerceIn(1, 6))
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(head * 0.22f), verticalAlignment = Alignment.Bottom) {
            shown.forEach { f ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (!f.says.isNullOrBlank()) Surface(Modifier.widthIn(max = 124.dp).padding(bottom = 2.dp), shape = RoundedCornerShape(10.dp), color = cs.surface, shadowElevation = 2.dp) {
                        Text(f.says, Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Figurine(f, head, onClick = onFigure?.let { on -> { on(f) } })
                    Text(f.name, Modifier.widthIn(max = head * 1.5f).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.42f)).padding(horizontal = 4.dp),
                        style = MaterialTheme.typography.labelSmall, color = OnImage, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (figures.size > shown.size) Text("+${figures.size - shown.size}", Modifier.clip(RoundedCornerShape(8.dp)).background(cs.surface).padding(horizontal = 6.dp), style = MaterialTheme.typography.labelMedium)
        }
    }
}
