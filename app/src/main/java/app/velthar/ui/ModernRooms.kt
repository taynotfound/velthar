package app.velthar.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/*
 * Places of today and tomorrow, where only adventures lead: the bridge of a starship, the corridor of a station, a street
 * of neon, a classroom, a ward, a supermarket, a railway platform. Painted with the same brushes as the town.
 */

private val STEEL = Color(0xFF5A6678)
private val HULL = Color(0xFF39435A)
private val CYAN = Color(0xFF62E6F2)
private val ROSE = Color(0xFFFF5FA8)
private val AMBER = Color(0xFFFFB347)
private val WARES = listOf(0xFFD9534A, 0xFFF0A63A, 0xFFF3D35B, 0xFF6DB36B, 0xFF4F8FC9, 0xFF9A6BB8, 0xFFE9E3D6).map { Color(it) }
private val NEONS = listOf(CYAN, ROSE, AMBER, Color(0xFF9C7BFF), Color(0xFF6CF2A0))

private fun Scene.glow(x: Float, y: Float, r: Float, color: Color, a: Float) = d.drawCircle(Brush.radialGradient(listOf(color.copy(alpha = a.coerceIn(0f, 1f)), Color.Transparent), Offset(x, y), r), r, Offset(x, y))
/** A line that shines by itself, whatever the hour. */
private fun Scene.tube(x1: Float, y1: Float, x2: Float, y2: Float, lw: Float, color: Color) { d.drawLine(color.copy(alpha = 0.22f), Offset(x1, y1), Offset(x2, y2), lw * 3.4f, androidx.compose.ui.graphics.StrokeCap.Round); d.drawLine(color, Offset(x1, y1), Offset(x2, y2), lw, androidx.compose.ui.graphics.StrokeCap.Round); d.drawLine(Color.White.copy(alpha = 0.75f), Offset(x1, y1), Offset(x2, y2), lw * 0.35f, androidx.compose.ui.graphics.StrokeCap.Round) }

/** A smooth wall with a painted band and a floor of tiles that run towards you. */
private fun Scene.plain(wall: Color, band: Color, floor: Color) {
    rect(0f, 0f, w, fl, wall); rect(0f, fl - u * 1.7f, w, u * 1.7f, band); line(0f, fl - u * 1.7f, w, fl - u * 1.7f, u * 0.06f, li(band, 0.4f)); rect(0f, fl - u * 0.16f, w, u * 0.18f, sh(band, 0.35f))
    d.drawRect(Brush.verticalGradient(listOf(c(sh(floor, 0.18f)), c(floor), c(li(floor, 0.1f))), fl, h), Offset(0f, fl), Size(w, h - fl))
    for (i in -4..16) { val x = w * i / 12f; line(x, fl, w / 2 + (x - w / 2) * 2.3f, h, u * 0.025f, sh(floor, 0.16f)) }; for (r in 1..4) { val y = fl + (h - fl) * r * r / 20f; line(0f, y, w, y, u * 0.025f, sh(floor, 0.16f)) }
    d.drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent), fl, fl + u), Offset(0f, fl), Size(w, u))
}
/** A long lamp under the ceiling and what it throws down. */
private fun Scene.striplight(x: Float, y: Float, long: Float, flicker: Boolean = false) { val a = if (flicker && (clock * 7f).toInt() % 11 == 0) 0.35f else 1f; rect(x - long / 2 - u * 0.08f, y - u * 0.12f, long + u * 0.16f, u * 0.16f, STEEL); d.drawRoundRect(Color(0xFFF6FBFF).copy(alpha = a), Offset(x - long / 2, y), Size(long, u * 0.14f), CornerRadius(u * 0.07f)); glow(x, y, u * 3.4f, Color(0xFFE6F4FF), (0.14f + 0.2f * t) * a) }

/** The bridge: a wide pane, and behind it everything. Out there it is always night. */
internal fun Scene.starship() {
    fl = h * 0.72f; rect(0f, 0f, w, h, HULL); val l = w * 0.05f; val r = w * 0.95f; val top = u * 0.55f; val foot = fl - u * 1.15f
    val pane = Path().apply { moveTo(l + u * 0.9f, top); lineTo(r - u * 0.9f, top); lineTo(r, foot - u * 0.5f); lineTo(r - u * 0.5f, foot); lineTo(l + u * 0.5f, foot); lineTo(l, foot - u * 0.5f); close() }
    d.clipPath(pane) {
        d.drawRect(Brush.verticalGradient(listOf(Color(0xFF060A1C), Color(0xFF111A3C), Color(0xFF2A1F4C)), top, foot))
        val rnd = Random(seed + 11); val hue = listOf(Color(0xFF7A4BD0), Color(0xFF2F8FB8), Color(0xFFC0507E))[Math.floorMod(seed, 3)]
        for ((x, y, k) in listOf(Triple(0.24f, 0.4f, 3.4f), Triple(0.38f, 0.6f, 2.6f), Triple(0.12f, 0.7f, 2.4f))) glow(w * x, top + (foot - top) * y, u * k, lerp(hue, Color.White, k * 0.03f), 0.34f)
        repeat(150) { val x = (rnd.nextFloat() * w + clock * u * 0.03f * (1 + it % 3)) % w; val y = top + rnd.nextFloat() * (foot - top); d.drawCircle(Color.White.copy(alpha = (0.35f + rnd.nextFloat() * 0.5f) * (0.7f + 0.3f * sin(clock * 1.7f + it))), u * (0.02f + rnd.nextFloat() * 0.03f), Offset(x, y)) }
        // A world with a ring, half in its own shadow.
        val o = Offset(w * 0.72f, top + (foot - top) * 0.62f); val k = u * 1.75f; val sea = listOf(Color(0xFF4F9CC4), Color(0xFFD08A55), Color(0xFF6FB08A))[Math.floorMod(seed / 3, 3)]
        glow(o.x, o.y, k * 1.5f, sea, 0.3f); val ring = { back: Boolean -> d.rotate(-16f, o) { d.drawArc(lerp(sea, Color(0xFFFFE8C0), 0.6f).copy(alpha = 0.75f), if (back) 180f else 0f, 180f, false, Offset(o.x - k * 1.85f, o.y - k * 0.42f), Size(k * 3.7f, k * 0.84f), style = Stroke(u * 0.2f)); d.drawArc(Color.White.copy(alpha = 0.35f), if (back) 180f else 0f, 180f, false, Offset(o.x - k * 1.6f, o.y - k * 0.34f), Size(k * 3.2f, k * 0.68f), style = Stroke(u * 0.06f)) } }
        ring(true); d.drawCircle(Brush.radialGradient(listOf(lerp(sea, Color.White, 0.45f), sea, lerp(sea, Color(0xFF05070F), 0.82f)), o + Offset(-k * 0.45f, -k * 0.5f), k * 1.8f), k, o)
        d.clipPath(Path().apply { addOval(Rect(o, k)) }) { for (i in 0..5) d.drawOval(Color.White.copy(alpha = 0.09f + 0.05f * (i % 2)), Offset(o.x - k * 1.1f + u * 0.4f * ((i * 0.6f + clock * 0.05f) % 1.2f), o.y - k * 0.8f + i * k * 0.29f), Size(k * 1.9f, k * 0.13f)) }; ring(false)
        val q = (clock * 0.05f + 0.3f) % 1.3f; val sx = w * (1.05f - q); val sy = top + (foot - top) * (0.2f + 0.12f * q); for (i in 0..5) d.drawCircle(CYAN.copy(alpha = 0.5f - i * 0.08f), u * (0.06f - i * 0.007f), Offset(sx + i * u * 0.14f, sy + i * u * 0.012f)); d.drawCircle(Color.White, u * 0.06f, Offset(sx, sy))   // somebody else is under way
    }
    d.drawPath(pane, lerp(STEEL, Color.White, 0.2f), style = Stroke(u * 0.16f)); d.drawPath(pane, c(sh(HULL, 0.4f)), style = Stroke(u * 0.05f))
    for (q in listOf(0.335f, 0.665f)) { val x = w * q; val out = (x - w / 2) * 0.09f; poly(STEEL, x - u * 0.1f, top, x + u * 0.1f, top, x + out + u * 0.14f, foot, x + out - u * 0.14f, foot); line(x - u * 0.05f, top, x + out - u * 0.07f, foot, u * 0.03f, li(STEEL, 0.35f)) }
    for (i in 0..6) { val x = w * (0.14f + i * 0.12f); tube(x - u * 0.45f, u * 0.27f, x + u * 0.45f, u * 0.27f, u * 0.07f, Color(0xFFBFE9FF)) }
    // The floor, with lights that lead forward.
    d.drawRect(Brush.verticalGradient(listOf(c(Color(0xFF1E2538)), c(Color(0xFF333D55))), fl, h), Offset(0f, fl), Size(w, h - fl)); for (i in -6..6) line(w / 2 + i * w * 0.09f, fl, w / 2 + i * w * 0.2f, h, u * 0.03f, Color(0xFF1A2031))
    for (s in listOf(-1f, 1f)) tube(w / 2 + s * w * 0.09f, fl + u * 0.12f, w / 2 + s * w * 0.21f, h, u * 0.05f, CYAN)
    // The consoles run round the pane.
    val desk = fl - u * 1.25f; d.drawPath(Path().apply { moveTo(0f, desk + u * 0.2f); lineTo(w * 0.12f, desk); lineTo(w * 0.88f, desk); lineTo(w, desk + u * 0.2f); lineTo(w, fl + u * 0.25f); lineTo(0f, fl + u * 0.25f); close() }, Brush.verticalGradient(listOf(c(li(STEEL, 0.18f)), c(HULL), c(sh(HULL, 0.4f))), desk, fl))
    line(0f, desk + u * 0.2f, w * 0.12f, desk, u * 0.05f, li(STEEL, 0.5f)); line(w * 0.12f, desk, w * 0.88f, desk, u * 0.05f, li(STEEL, 0.5f)); line(w * 0.88f, desk, w, desk + u * 0.2f, u * 0.05f, li(STEEL, 0.5f))
    val rnd = Random(seed + 13); var x = u * 0.4f; var i = 0; while (x < w - u) { val sw = u * (0.9f + rnd.nextFloat() * 0.5f); val col = NEONS[(i + seed.mod(5)) % NEONS.size]
        if (i % 3 != 2) { d.drawRoundRect(Color(0xFF0C1424), Offset(x, desk + u * 0.3f), Size(sw, u * 0.62f), CornerRadius(u * 0.08f)); glow(x + sw / 2, desk + u * 0.6f, u * 0.9f, col, 0.18f)
            if (i % 2 == 0) d.drawPath(Path().apply { moveTo(x + u * 0.1f, desk + u * 0.65f); for (k in 1..8) lineTo(x + u * 0.1f + (sw - u * 0.2f) * k / 8f, desk + u * 0.62f + sin(clock * 2f + k * 1.3f + i) * u * 0.17f) }, col, style = Stroke(u * 0.045f)) else for (k in 0..3) d.drawRect(col.copy(alpha = 0.85f), Offset(x + sw * (0.14f + k * 0.2f), desk + u * 0.82f - u * 0.42f * abs(sin(clock * 0.9f + k + i))), Size(sw * 0.11f, u * 0.42f * abs(sin(clock * 0.9f + k + i)) + u * 0.03f)) }
        else for (k in 0..5) d.drawCircle((if ((k + (clock * 1.4f).toInt() + i) % 4 == 0) AMBER else col).copy(alpha = 0.9f), u * 0.065f, Offset(x + u * (0.18f + (k % 3) * 0.3f), desk + u * (0.45f + (k / 3) * 0.3f))); x += sw + u * 0.24f; i++ }
    for (q in listOf(0.36f, 0.64f)) { val sx = w * q; val by = h - u * 0.35f; shadow(sx, by, u * 1.0f); rect(sx - u * 0.12f, by - u * 0.7f, u * 0.24f, u * 0.7f, STEEL); oval(sx - u * 0.6f, by - u * 0.16f, u * 1.2f, u * 0.28f, sh(STEEL, 0.2f)); round(sx - u * 0.72f, by - u * 2.1f, u * 1.44f, u * 1.5f, u * 0.3f, Color(0xFF6B3A3A)); round(sx - u * 0.42f, by - u * 2.55f, u * 0.84f, u * 0.62f, u * 0.2f, Color(0xFF7D4646)); round(sx - u * 0.5f, by - u * 1.9f, u * 1.0f, u * 1.1f, u * 0.2f, Color(0xFF5A2F30)); for (s in listOf(-1f, 1f)) round(sx + s * u * 0.82f - u * 0.13f, by - u * 1.35f, u * 0.26f, u * 0.6f, u * 0.1f, STEEL) }
}

/** A corridor of steel ribs; at its end a door, and one lamp that has been failing for weeks. */
internal fun Scene.corridor() {
    fl = h * 0.7f; val vx = w * 0.5f; val vy = h * 0.44f; val fw = w * 0.1f; val ft = h * 0.26f; val fb = h * 0.6f
    d.drawRect(c(Color(0xFF232B3C)), size = Size(w, h)); val at = { x: Float, y: Float, q: Float -> Offset(x + ((if (x < vx) vx - fw else vx + fw) - x) * q, y + ((if (y < vy) ft else fb) - y) * q) }
    val side = { x: Float, q0: Float, q1: Float, y0: Float, y1: Float, col: Color -> val a = at(x, 0f, q0); val b = at(x, 0f, q1); val e = at(x, h, q1); val f = at(x, h, q0); val m = { p: Offset, s: Offset, k: Float -> p.y + (s.y - p.y) * k }; poly(col, a.x, m(a, f, y0), b.x, m(b, e, y0), b.x, m(b, e, y1), a.x, m(a, f, y1)) }
    poly(Color(0xFF2B3347), 0f, h, vx - fw, fb, vx + fw, fb, w, h); poly(Color(0xFF2A3145), 0f, 0f, vx - fw, ft, vx + fw, ft, w, 0f)
    for (x in listOf(0f, w)) { side(x, 0f, 1f, 0f, 1f, if (x == 0f) Color(0xFF4A566C) else Color(0xFF55627A)); side(x, 0f, 1f, 0.6f, 0.66f, Color(0xFFB98A3A)); side(x, 0f, 1f, 0.18f, 0.22f, Color(0xFF7C8AA0)); side(x, 0f, 1f, 0.25f, 0.27f, Color(0xFFA4583F)) }
    val steps = listOf(0f, 0.28f, 0.5f, 0.67f, 0.8f, 0.9f, 0.97f)
    for (i in 0 until steps.lastIndex) { val m = (steps[i] + steps[i + 1]) / 2; val e = steps[i + 1] - steps[i]
        for (x in listOf(0f, w)) { side(x, steps[i] + e * 0.18f, steps[i + 1] - e * 0.18f, 0.32f, 0.56f, Color(0xFF3B465B)); side(x, steps[i] + e * 0.18f, steps[i + 1] - e * 0.18f, 0.7f, 0.9f, Color(0xFF414C62)); if ((i + (if (x == 0f) 0 else 1) + seed) % 2 == 0) { side(x, m - e * 0.2f, m + e * 0.2f, 0.36f, 0.5f, Color(0xFF0C1424)); val p = at(x, h * 0.43f, m); glow(p.x, p.y, u * 1.3f * (1f - m * 0.7f), CYAN, 0.3f); side(x, m - e * 0.15f, m + e * 0.12f, 0.4f, 0.41f, CYAN); side(x, m - e * 0.15f, m + e * 0.02f, 0.44f, 0.45f, CYAN) } }
        val a = at(0f, 0f, m); val b = at(w, 0f, m); val off = i == 2 && (clock * 6f).toInt() % 9 < 2; val col = if (off) Color(0xFF56627A) else Color(0xFFDDF3FF); tube(vx + (a.x - vx) * 0.28f, a.y + u * 0.06f, vx + (b.x - vx) * 0.28f, b.y + u * 0.06f, u * 0.13f * (1f - m * 0.8f), col); if (!off) glow(vx, a.y, (b.x - a.x) * 0.4f, Color(0xFFCDEBFF), 0.2f)
        for (k in 1..3) { val y = at(0f, h, steps[i] + e * k / 4f); val z = at(w, h, steps[i] + e * k / 4f); line(y.x, y.y, z.x, z.y, u * 0.02f, Color(0xFF1D2434)) } }
    for (q in steps) { val a = at(0f, 0f, q); val b = at(w, 0f, q); val e = at(w, h, q); val f = at(0f, h, q); val lw = u * 0.5f * (1f - q * 0.86f); d.drawPath(Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(e.x, e.y); lineTo(f.x, f.y); close() }, c(Color(0xFF6E7C93)), style = Stroke(lw)); d.drawPath(Path().apply { moveTo(a.x + lw * 0.3f, a.y + lw * 0.3f); lineTo(b.x - lw * 0.3f, b.y + lw * 0.3f); lineTo(e.x - lw * 0.3f, e.y); lineTo(f.x + lw * 0.3f, f.y); close() }, c(Color(0xFF9AA8BE)), style = Stroke(lw * 0.14f)) }
    for (s in listOf(0f, w)) { val a = at(s, h, 0f); val b = at(s, h, 1f); val inn = if (s == 0f) u * 1.1f else -u * 1.1f; tube(a.x + inn, a.y, b.x + inn * 0.12f, b.y, u * 0.045f, AMBER) }
    // The door at the end.
    val dw = fw * 0.72f; val dt = ft + (fb - ft) * 0.14f; round(vx - dw, dt, dw * 2, fb - dt, u * 0.12f, Color(0xFF8492A8)); line(vx, dt, vx, fb, u * 0.05f, Color(0xFF2B3347)); d.drawRoundRect(Color(0xFFBFF4FF).copy(alpha = 0.85f), Offset(vx - dw * 0.62f, dt + u * 0.3f), Size(dw * 0.44f, u * 0.5f), CornerRadius(u * 0.06f)); d.drawRoundRect(Color(0xFFBFF4FF).copy(alpha = 0.85f), Offset(vx + dw * 0.18f, dt + u * 0.3f), Size(dw * 0.44f, u * 0.5f), CornerRadius(u * 0.06f)); glow(vx, dt + u * 0.5f, u * 1.6f, CYAN, 0.3f)
    val beat = 0.4f + 0.6f * abs(sin(clock * 1.6f)); d.drawCircle(Color(0xFFFF4B4B).copy(alpha = beat), u * 0.1f, Offset(vx, ft + u * 0.12f)); glow(vx, ft + u * 0.12f, u * 1.4f, Color(0xFFFF4B4B), 0.35f * beat)
    fl = h * 0.7f
}

/** Towers up to the clouds, signs in every colour, and rain that never quite dries. The lamps burn at noon too. */
internal fun Scene.neon() {
    fl = h * 0.62f; dim = 1f; val rnd = Random(seed + 91); val far = Color(0xFF46406E)
    d.drawRect(Brush.verticalGradient(listOf(lerp(Color(0xFF6F86A8), Color(0xFF0D0B24), t), lerp(Color(0xFFA88FB4), Color(0xFF3A1B55), t), lerp(Color(0xFFE0A7A0), Color(0xFF8E2F72), t)), endY = fl), size = Size(w, fl)); stars(0f, 0f, w, fl * 0.3f, 14)
    glow(w * 0.5f, fl, w * 0.42f, ROSE, 0.25f + 0.2f * t)
    for (row in 0..2) { var x = -u * rnd.nextFloat(); val base = lerp(lerp(far, Color(0xFFB79CC0), 0.5f * (1f - t)), Color(0xFF191532), row * 0.3f + 0.15f * t); while (x < w) { val bw = u * (0.8f + rnd.nextFloat() * (0.6f + row * 0.4f)); val bh = fl * ((0.95f - row * 0.2f) * (0.55f + rnd.nextFloat() * 0.45f)); val y = fl - bh
            d.drawRect(Brush.verticalGradient(listOf(base, lerp(base, ROSE, 0.16f)), y, fl), Offset(x, y), Size(bw, bh)); if (rnd.nextInt(3) == 0) { line(x + bw / 2, y, x + bw / 2, y - u * 0.7f, u * 0.04f, base); d.drawCircle(Color(0xFFFF4B4B).copy(alpha = 0.3f + 0.7f * abs(sin(clock + x))), u * 0.05f, Offset(x + bw / 2, y - u * 0.7f)) }
            val cols = 2 + row; for (a in 0 until cols) for (b in 0..(bh / (u * 0.34f)).toInt()) if (rnd.nextInt(5) < 2) d.drawRect((if (rnd.nextInt(5) == 0) NEONS[rnd.nextInt(5)] else Color(0xFFFFE2A0)).copy(alpha = 0.3f + 0.45f * t), Offset(x + bw * (a + 0.28f) / cols, y + u * (0.2f + b * 0.34f)), Size(bw * 0.44f / cols, u * 0.13f)); x += bw + u * 0.05f } }
    // What flies by.
    for (i in 0..4) { val q = (clock * (0.035f + i * 0.008f) + i * 0.23f) % 1.2f - 0.1f; val x = w * (if (i % 2 == 0) q else 1f - q); val y = fl * (0.16f + i * 0.13f); val s = if (i % 2 == 0) 1f else -1f; round(x - u * 0.22f, y - u * 0.07f, u * 0.44f, u * 0.14f, u * 0.07f, Color(0xFF2A2C44)); tube(x - s * u * 0.25f, y, x - s * u * 0.8f, y, u * 0.03f, ROSE); d.drawCircle(Color.White, u * 0.045f, Offset(x + s * u * 0.22f, y)) }
    val holo = Offset(w * 0.5f, fl - u * 2.7f); val hue = NEONS[Math.floorMod(seed, 5)]; d.drawRoundRect(hue.copy(alpha = 0.16f), Offset(holo.x - u * 1.1f, holo.y - u * 0.9f), Size(u * 2.2f, u * 1.6f), CornerRadius(u * 0.1f)); d.drawRoundRect(hue, Offset(holo.x - u * 1.1f, holo.y - u * 0.9f), Size(u * 2.2f, u * 1.6f), CornerRadius(u * 0.1f), style = Stroke(u * 0.05f)); glow(holo.x, holo.y, u * 2.4f, hue, 0.26f)
    for (i in 0..2) d.drawCircle(hue.copy(alpha = 0.9f), u * (0.18f + 0.17f * i + 0.05f * sin(clock * 1.5f + i)), Offset(holo.x, holo.y - u * 0.1f), style = Stroke(u * 0.05f))
    // The street, wet: every light once more, upside down.
    d.drawRect(Brush.verticalGradient(listOf(lerp(Color(0xFF6A5F80), Color(0xFF241A3C), t), lerp(Color(0xFF4A4560), Color(0xFF141126), t)), fl, h), Offset(0f, fl), Size(w, h - fl))
    for (i in 0..15) { val x = w * (i + 0.5f) / 16f + (rnd.nextFloat() - 0.5f) * u; val col = NEONS[rnd.nextInt(5)]; val long = (h - fl) * (0.35f + rnd.nextFloat() * 0.6f); val ww = u * (0.12f + rnd.nextFloat() * 0.3f); d.drawRect(Brush.verticalGradient(listOf(col.copy(alpha = 0.42f), Color.Transparent), fl, fl + long), Offset(x + sin(clock * 1.3f + i) * u * 0.04f, fl), Size(ww, long)) }
    for (i in 0..4) d.drawOval(Color.White.copy(alpha = 0.07f + 0.03f * sin(clock + i)), Offset(w * (0.08f + i * 0.2f), fl + (h - fl) * (0.4f + (i % 3) * 0.2f)), Size(u * (1.6f + i % 2), u * 0.16f)); for (s in listOf(-1f, 1f)) line(w / 2 + s * w * 0.12f, fl, w / 2 + s * w * 0.4f, h, u * 0.04f, Color(0xFF8D86A8))
    // The two houses one stands between, and their signs.
    for (s in listOf(-1f, 1f)) { val edge = if (s < 0) 0f else w; val inn = edge - s * w * 0.17f; val wall = lerp(Color(0xFF5E5878), Color(0xFF1D1932), t * 0.9f); d.drawPath(Path().apply { moveTo(edge, 0f); lineTo(inn, 0f); lineTo(inn, fl + u * 0.35f); lineTo(edge, h - u * 0.5f); close() }, Brush.horizontalGradient(listOf(lerp(wall, Color.Black, 0.3f), wall), minOf(edge, inn), maxOf(edge, inn)))
        for (k in 0..3) line(edge, u * (0.9f + k * 1.5f), inn, u * (0.8f + k * 1.3f), u * 0.05f, Color(0xFF14112A)); val a = NEONS[(Math.floorMod(seed, 5) + (if (s < 0) 1 else 3)) % 5]; val b = NEONS[(Math.floorMod(seed, 5) + (if (s < 0) 2 else 4)) % 5]
        val sx = inn - s * u * 0.42f; round(sx - u * 0.36f, u * 0.9f, u * 0.72f, u * 2.5f, u * 0.1f, Color(0xFF17132B)); d.drawRoundRect(a, Offset(sx - u * 0.36f, u * 0.9f), Size(u * 0.72f, u * 2.5f), CornerRadius(u * 0.1f), style = Stroke(u * 0.06f)); glow(sx, u * 2.1f, u * 2.0f, a, 0.32f)
        for (k in 0..3) { val y = u * (1.25f + k * 0.56f); when ((k + seed.mod(4)) % 4) { 0 -> { tube(sx - u * 0.17f, y, sx + u * 0.17f, y, u * 0.05f, a); tube(sx, y, sx, y + u * 0.26f, u * 0.05f, a) }; 1 -> d.drawCircle(a, u * 0.15f, Offset(sx, y + u * 0.12f), style = Stroke(u * 0.06f)); 2 -> { tube(sx - u * 0.17f, y + u * 0.26f, sx, y, u * 0.05f, a); tube(sx, y, sx + u * 0.17f, y + u * 0.26f, u * 0.05f, a) }; else -> { tube(sx - u * 0.17f, y, sx + u * 0.17f, y, u * 0.05f, a); tube(sx - u * 0.17f, y + u * 0.24f, sx + u * 0.17f, y + u * 0.24f, u * 0.05f, a) } } }
        val m = edge - s * w * 0.085f; d.drawRoundRect(Color(0xFFFFE2A0).copy(alpha = 0.75f), Offset(m - w * 0.045f, fl - u * 1.0f), Size(w * 0.09f, u * 1.4f), CornerRadius(u * 0.08f)); glow(m, fl, u * 1.8f, AMBER, 0.3f); tube(m - w * 0.055f, fl - u * 1.25f, m + w * 0.055f, fl - u * 1.25f, u * 0.08f, b) }
    // A stall that is always open.
    val kx = w * 0.3f; val by = h - u * 0.9f; shadow(kx, by, u * 1.3f); rect(kx - u * 1.1f, by - u * 1.0f, u * 2.2f, u * 1.0f, Color(0xFF3B2F55)); rect(kx - u * 1.2f, by - u * 1.12f, u * 2.4f, u * 0.16f, Color(0xFF8A7BB0)); for (s in listOf(-1f, 1f)) rect(kx + s * u * 1.05f - u * 0.04f, by - u * 2.5f, u * 0.08f, u * 1.4f, STEEL)
    for (i in 0..5) poly(if (i % 2 == 0) Color(0xFFD7486B) else Color(0xFFF1E9D8), kx - u * 1.3f + i * u * 0.433f, by - u * 2.6f, kx - u * 1.3f + (i + 1) * u * 0.433f, by - u * 2.6f, kx - u * 1.42f + (i + 1) * u * 0.473f, by - u * 2.15f, kx - u * 1.42f + i * u * 0.473f, by - u * 2.15f)
    for (i in 0..2) { val lx = kx + (i - 1) * u * 0.7f; d.drawOval(Color(0xFFFF7A4A), Offset(lx - u * 0.15f, by - u * 2.05f), Size(u * 0.3f, u * 0.36f)); glow(lx, by - u * 1.9f, u * 0.9f, Color(0xFFFF9A5A), 0.4f) }; for (i in 0..3) { val q = (clock * 0.35f + i / 4f) % 1f; d.drawCircle(Color.White.copy(alpha = 0.16f * (1f - q)), u * (0.12f + q * 0.35f), Offset(kx + u * 0.4f + sin(clock + i) * u * 0.12f, by - u * (1.2f + q * 1.4f))) }
}

/** Green slate, chalk dust, and a clock that has never gone this slowly. */
internal fun Scene.classroom() {
    plain(Color(0xFFEFE3C4), Color(0xFF9CB59A), Color(0xFFC79E6C)); window(w * 0.13f, u * 1.1f, u * 1.7f, u * 2.4f); window(w * 0.87f, u * 1.1f, u * 1.7f, u * 2.4f)
    val bx = w * 0.5f; val bw = minOf(w * 0.44f, u * 7f); rect(bx - bw / 2 - u * 0.14f, u * 0.9f, bw + u * 0.28f, u * 2.9f, Color(0xFF8A5F3C)); d.drawRect(Brush.linearGradient(listOf(c(Color(0xFF3F6B57)), c(Color(0xFF2C5143))), Offset(bx - bw / 2, u), Offset(bx + bw / 2, u * 3.6f)), Offset(bx - bw / 2, u * 1.04f), Size(bw, u * 2.62f))
    val chalk = Color(0xFFF2F4EC).copy(alpha = 0.85f); val pen = Stroke(u * 0.05f); val lx = bx - bw / 2 + u * 0.4f
    when (Math.floorMod(seed, 3)) {
        0 -> { d.drawPath(Path().apply { moveTo(lx, u * 3.1f); lineTo(lx + u * 1.7f, u * 3.1f); lineTo(lx + u * 1.7f, u * 1.7f); close() }, chalk, style = pen); for (k in 0..2) { d.drawRect(chalk, Offset(bx + u * (0.1f + k * 0.8f), u * 1.75f), Size(u * 0.32f, u * 0.32f), style = pen); line(bx + u * (0.55f + k * 0.8f), u * 1.92f, bx + u * (0.76f + k * 0.8f), u * 1.92f, u * 0.045f, chalk) } }
        1 -> { d.drawCircle(chalk, u * 0.32f, Offset(lx + u * 1.3f, u * 2.35f), style = pen); for (k in 1..3) d.drawOval(chalk.copy(alpha = 0.6f), Offset(lx + u * (1.3f - 0.42f * k), u * (2.35f - 0.27f * k)), Size(u * 0.84f * k, u * 0.54f * k), style = Stroke(u * 0.035f)); d.drawCircle(chalk, u * 0.09f, Offset(lx + u * 2.1f, u * 2.5f)); d.drawCircle(chalk, u * 0.07f, Offset(lx + u * 0.6f, u * 2.0f)) }
        else -> d.drawPath(Path().apply { moveTo(lx + u * 0.9f, u * 3.2f); lineTo(lx + u * 0.9f, u * 2.4f); lineTo(lx + u * 0.4f, u * 1.9f); moveTo(lx + u * 0.9f, u * 2.4f); lineTo(lx + u * 1.5f, u * 1.8f); moveTo(lx + u * 0.9f, u * 2.7f); lineTo(lx + u * 1.6f, u * 2.4f) }, chalk, style = pen) }
    for (k in 0..3) { val y = u * (2.35f + k * 0.3f); var x = bx + u * 0.1f; val rnd = Random(seed + k); val end = bx + bw / 2 - u * (0.5f + rnd.nextFloat() * 0.9f); while (x < end) { val word = u * (0.2f + rnd.nextFloat() * 0.35f); d.drawPath(Path().apply { moveTo(x, y); quadraticTo(x + word * 0.3f, y - u * 0.09f, x + word * 0.5f, y); quadraticTo(x + word * 0.75f, y + u * 0.07f, x + word, y - u * 0.02f) }, chalk.copy(alpha = 0.7f), style = Stroke(u * 0.04f)); x += word + u * 0.12f } }
    rect(bx - bw / 2, u * 3.68f, bw, u * 0.12f, Color(0xFFA97A50)); for ((k, col) in listOf(Color.White, Color(0xFFF3C7A0), Color(0xFF9CC8E8)).withIndex()) rect(bx - u * 0.9f + k * u * 0.4f, u * 3.6f, u * 0.26f, u * 0.08f, col); rect(bx + u * 1.1f, u * 3.52f, u * 0.5f, u * 0.17f, Color(0xFFD8B24A))
    val cx = w * 0.725f; val cy = u * 1.15f; dot(cx, cy, u * 0.42f, Color(0xFF3E3A44)); dot(cx, cy, u * 0.35f, Color(0xFFF7F3E8)); line(cx, cy, cx + u * 0.02f, cy - u * 0.26f, u * 0.045f, Color(0xFF2B2830)); line(cx, cy, cx + u * 0.17f, cy + u * 0.07f, u * 0.05f, Color(0xFF2B2830))
    val mx = w * 0.275f; rect(mx - u * 0.55f, u * 0.9f, u * 1.1f, u * 0.75f, Color(0xFFBFDDE8)); oval(mx - u * 0.4f, u * 1.0f, u * 0.38f, u * 0.4f, Color(0xFF86B27C)); oval(mx + u * 0.02f, u * 1.08f, u * 0.42f, u * 0.38f, Color(0xFFD5B56C)); line(mx - u * 0.62f, u * 0.9f, mx + u * 0.62f, u * 0.9f, u * 0.08f, Color(0xFF7A5236))
    // The teacher's desk with globe and apple, then the rows.
    table(w * 0.3f, u * 2.6f, fl + u * 0.35f, u * 1.35f); val gx = w * 0.3f - u * 0.7f; val gy = fl - u * 1.45f; line(gx, gy + u * 0.3f, gx, gy + u * 0.46f, u * 0.08f, Color(0xFF8A5F3C)); dot(gx, gy, u * 0.34f, Color(0xFF5B9CC4)); oval(gx - u * 0.2f, gy - u * 0.2f, u * 0.26f, u * 0.3f, Color(0xFF86B27C)); dot(w * 0.3f + u * 0.6f, fl - u * 1.12f, u * 0.13f, Color(0xFFC7443B)); book(w * 0.3f, fl - u * 1.0f)
    for ((row, k) in listOf(0.55f to 0.95f, 1.75f to 1.25f)) for (i in 0..3) { val x = w / 2 + (i - 1.5f) * w * 0.24f * (0.8f + k * 0.25f); if (row < 1f && i < 2) continue; val by = fl + u * row + u * 0.35f; shadow(x, by + u * 0.05f, u * 0.85f * k); for (s in listOf(-1f, 1f)) line(x + s * u * 0.62f * k, by - u * 0.72f * k, x + s * u * 0.68f * k, by, u * 0.07f * k, STEEL); round(x - u * 0.8f * k, by - u * 0.86f * k, u * 1.6f * k, u * 0.18f * k, u * 0.05f, Color(0xFFD2A877)); if ((i + seed) % 2 == 0) { rect(x - u * 0.35f * k, by - u * 0.95f * k, u * 0.5f * k, u * 0.1f * k, WARES[(i + row.toInt() * 3) % 6]); line(x + u * 0.3f * k, by - u * 0.9f * k, x + u * 0.55f * k, by - u * 0.93f * k, u * 0.04f, AMBER) }
        round(x - u * 0.36f * k, by - u * 0.62f * k + u * 0.35f, u * 0.72f * k, u * 0.34f * k, u * 0.08f, Color(0xFFB9764A)) }
}

/** White beds, a curtain half drawn, and a green line that goes on beating. */
internal fun Scene.ward() {
    plain(Color(0xFFE9F0EC), Color(0xFFA9CBC4), Color(0xFFCFD8D6)); striplight(w * 0.28f, u * 0.3f, u * 2.2f); striplight(w * 0.72f, u * 0.3f, u * 2.2f, flicker = true); window(w * 0.5f, u * 1.0f, u * 2.3f, u * 2.2f)
    line(0f, u * 0.75f, w, u * 0.75f, u * 0.05f, STEEL); for ((x0, n) in listOf(w * 0.34f to 4, w * 0.61f to 3)) for (i in 0 until n) { val x = x0 + i * u * 0.3f; d.drawRect(Brush.horizontalGradient(listOf(c(Color(0xFF6FAFAB)), c(Color(0xFFA5D6D0)), c(Color(0xFF6FAFAB))), x, x + u * 0.3f), Offset(x, u * 0.8f), Size(u * 0.31f, fl - u * 1.1f + sin(i * 1.2f) * u * 0.05f)) }
    for (s in listOf(-1f, 1f)) { val x = w * (0.5f + s * 0.29f); val by = fl + u * 1.05f; val head = x + s * u * 1.75f; val k = -s
        shadow(x, by + u * 0.1f, u * 2.2f); for (q in listOf(-1.5f, 1.5f)) { line(x + q * u, by - u * 0.6f, x + q * u, by, u * 0.09f, STEEL); dot(x + q * u, by, u * 0.12f, Color(0xFF3B4250)) }; rect(x - u * 1.8f, by - u * 0.75f, u * 3.6f, u * 0.2f, STEEL)
        round(x - u * 1.75f, by - u * 1.12f, u * 3.5f, u * 0.44f, u * 0.14f, Color(0xFFF6F8F6)); round(if (s > 0) x - u * 1.75f else x - u * 0.7f, by - u * 1.2f, u * 2.45f, u * 0.62f, u * 0.16f, if (s < 0) Color(0xFF8FB6D6) else Color(0xFFB9CFA6)); round(head - (if (s > 0) u * 1.0f else -u * 0.05f), by - u * 1.36f, u * 0.95f, u * 0.4f, u * 0.17f, Color.White)
        for (y in listOf(0f, 0.32f, 0.64f)) line(head + s * u * 0.08f, by - u * (1.95f - y), head + s * u * 0.08f, by - u * (1.7f - y), u * 0.09f, STEEL); round(head + (if (s > 0) 0f else -u * 0.16f), by - u * 1.95f, u * 0.16f, u * 1.35f, u * 0.08f, li(STEEL, 0.3f))
        val ix = x + k * u * 2.15f; if (s < 0) { line(ix, by, ix, by - u * 3.3f, u * 0.06f, li(STEEL, 0.2f)); line(ix - u * 0.25f, by - u * 3.3f, ix + u * 0.25f, by - u * 3.3f, u * 0.06f, li(STEEL, 0.2f)); d.drawRoundRect(Color(0xFFDDF1FF).copy(alpha = 0.85f), Offset(ix + u * 0.08f, by - u * 3.25f), Size(u * 0.34f, u * 0.66f), CornerRadius(u * 0.1f)); d.drawPath(Path().apply { moveTo(ix + u * 0.25f, by - u * 2.6f); quadraticTo(ix + u * 0.2f, by - u * 1.2f, x + u * 0.8f, by - u * 1.1f) }, Color(0xFFB9D9E8), style = Stroke(u * 0.03f)) }
        else { val my = by - u * 2.75f; rect(ix - u * 0.05f, my + u * 0.8f, u * 0.1f, u * 1.9f, STEEL); round(ix - u * 0.66f, my, u * 1.32f, u * 0.92f, u * 0.1f, Color(0xFF3B4250)); d.drawRect(Color(0xFF0B1A1C), Offset(ix - u * 0.56f, my + u * 0.1f), Size(u * 1.12f, u * 0.7f)); glow(ix, my + u * 0.45f, u * 1.2f, Color(0xFF6CF2A0), 0.22f)
            d.drawPath(Path().apply { val y = my + u * 0.48f; moveTo(ix - u * 0.52f, y); lineTo(ix - u * 0.24f, y); lineTo(ix - u * 0.16f, y - u * 0.26f); lineTo(ix - u * 0.06f, y + u * 0.2f); lineTo(ix + u * 0.02f, y); lineTo(ix + u * 0.52f, y) }, Color(0xFF6CF2A0), style = Stroke(u * 0.045f)); d.drawCircle(Color.White, u * 0.05f, Offset(ix - u * 0.52f + u * 1.04f * ((clock * 0.5f) % 1f), my + u * 0.48f)) } }
    val px = w * 0.07f; round(px - u * 0.4f, u * 1.2f, u * 0.8f, u * 0.8f, u * 0.1f, Color(0xFF4FA08A)); d.drawRect(Color.White, Offset(px - u * 0.09f, u * 1.32f), Size(u * 0.18f, u * 0.56f)); d.drawRect(Color.White, Offset(px - u * 0.28f, u * 1.51f), Size(u * 0.56f, u * 0.18f)); plant(w * 0.5f, fl + u * 0.15f)
}

/** Shelves up to the lamps, far too many kinds of everything, and a trolley that pulls to the left. */
internal fun Scene.store() {
    fl = h * 0.56f; val vx = w * 0.5f; rect(0f, 0f, w, h, Color(0xFFE6EAE8)); poly(Color(0xFFD3DAD8), 0f, 0f, w, 0f, vx + w * 0.13f, u * 1.7f, vx - w * 0.13f, u * 1.7f)
    d.drawRect(Brush.verticalGradient(listOf(c(Color(0xFFB9C2C0)), c(Color(0xFFDDE3E0))), fl, h), Offset(0f, fl), Size(w, h - fl)); for (i in -7..7) line(vx + i * w * 0.045f, fl, vx + i * w * 0.2f, h, u * 0.025f, Color(0xFFA7B1AE)); for (r in 1..4) { val y = fl + (h - fl) * r * r / 18f; line(0f, y, w, y, u * 0.025f, Color(0xFFA7B1AE)) }
    // The cooler at the end, humming.
    val cw = w * 0.13f; val ct = u * 1.75f; rect(vx - cw, ct, cw * 2, fl - ct, Color(0xFF3E5A6C)); for (i in 0..3) { val x = vx - cw + cw * 2 * (i + 0.08f) / 4f; d.drawRect(Color(0xFFDDF4FF), Offset(x, ct + u * 0.5f), Size(cw * 0.42f, fl - ct - u * 0.65f)); for (k in 0..3) for (j in 0..2) d.drawRect(WARES[(i * 3 + k + j) % 7].copy(alpha = 0.9f), Offset(x + cw * (0.03f + j * 0.13f), ct + u * 0.62f + k * (fl - ct - u * 0.8f) / 4f), Size(cw * 0.1f, (fl - ct - u * 0.8f) / 6f)) }; glow(vx, (ct + fl) / 2, u * 2.4f, Color(0xFFCFEFFF), 0.3f); round(vx - cw * 0.7f, ct + u * 0.08f, cw * 1.4f, u * 0.32f, u * 0.08f, Color(0xFF4F8FC9))
    for (s in listOf(-1f, 1f)) { val edge = if (s < 0) 0f else w; val inn = vx + s * w * 0.14f; val rnd = Random(seed + (if (s < 0) 3 else 4)); val at = { q: Float, r: Float -> val z = 1f - (1f - q) * (1f - q); val x = edge + (inn - edge) * z; val foot = h - u * 0.15f + (fl + u * 0.1f - h + u * 0.15f) * z; val top = -u * 0.5f + (u * 1.9f + u * 0.5f) * z; Offset(x, foot + (top - foot) * r) }
        val face = { q0: Float, q1: Float, r0: Float, r1: Float, col: Color -> val a = at(q0, r0); val b = at(q1, r0); val e = at(q1, r1); val f = at(q0, r1); poly(col, a.x, a.y, b.x, b.y, e.x, e.y, f.x, f.y) }
        face(0f, 1f, 0f, 1f, Color(0xFF8E9A9C)); for (row in 0..4) { val r = 0.05f + row * 0.185f; face(0f, 1f, r, r + 0.17f, Color(0xFF59656A)); var q = 0.005f; var col = rnd.nextInt(7); while (q < 0.98f) { val n = 2 + rnd.nextInt(4); val tall = 0.09f + rnd.nextFloat() * 0.06f; val wide = 0.016f + rnd.nextFloat() * 0.018f; col = (col + 1 + rnd.nextInt(5)) % 7; for (k in 0 until n) if (q < 0.98f) { face(q, minOf(0.99f, q + wide * 0.88f), r + 0.012f, r + tall, WARES[col]); face(q + wide * 0.15f, minOf(0.99f, q + wide * 0.73f), r + tall * 0.42f, r + tall * 0.7f, li(WARES[col], 0.55f)); q += wide }; q += 0.004f }
            face(0f, 1f, r - 0.012f, r + 0.012f, Color(0xFFF2F4F2)); for (k in 0..9) face(k / 10f + 0.03f, k / 10f + 0.055f, r - 0.012f, r + 0.012f, Color(0xFFF3D35B)) } }
    for ((y, k) in listOf(u * 0.35f to 1f, u * 0.95f to 0.6f, u * 1.35f to 0.38f)) for (s in listOf(-1f, 1f)) striplight(vx + s * w * 0.1f * k, y, u * 1.7f * k, flicker = s > 0 && k < 0.5f)
    // The trolley.
    val x = w * 0.6f; val by = h - u * 0.45f; val wire = Color(0xFF77848C); shadow(x, by + u * 0.05f, u * 1.3f); poly(Color(0xFFB9C4CA), x - u * 1.0f, by - u * 1.75f, x + u * 1.05f, by - u * 1.6f, x + u * 0.85f, by - u * 0.75f, x - u * 0.72f, by - u * 0.75f); for (i in 0..2) round(x - u * (0.55f - i * 0.5f), by - u * (2.05f - (i % 2) * 0.15f), u * 0.42f, u * 0.9f, u * 0.06f, WARES[(i * 2 + seed.mod(3)) % 7])
    for (i in 0..7) line(x - u * (1.0f - i * 0.29f), by - u * (1.75f - i * 0.02f), x - u * (0.72f - i * 0.224f), by - u * 0.75f, u * 0.035f, wire); for (r in 0..3) line(x - u * (1.0f - r * 0.09f), by - u * (1.75f - r * 0.33f), x + u * (1.05f - r * 0.066f), by - u * (1.6f - r * 0.28f), u * 0.035f, wire)
    line(x - u * 1.0f, by - u * 1.75f, x - u * 1.35f, by - u * 2.0f, u * 0.08f, wire); line(x - u * 1.45f, by - u * 2.02f, x - u * 1.2f, by - u * 1.95f, u * 0.13f, Color(0xFFD9534A)); line(x - u * 0.72f, by - u * 0.75f, x - u * 0.8f, by - u * 0.3f, u * 0.06f, wire); line(x - u * 0.8f, by - u * 0.3f, x + u * 0.95f, by - u * 0.3f, u * 0.06f, wire); for (q in listOf(-0.7f, 0.85f)) dot(x + u * q, by - u * 0.1f, u * 0.14f, Color(0xFF2E343A))
    fl = h * 0.7f
}

/** Rails, a train that is about to leave, and somebody's suitcase. */
internal fun Scene.platform() {
    open(0.56f); val rail = h * 0.66f; val edge = h * 0.71f; val livery = listOf(Color(0xFF8C3B3A), Color(0xFF2F5D7C), Color(0xFF3F6B57))[Math.floorMod(seed, 3)]
    rect(0f, fl, w, edge - fl, Color(0xFF6E6862)); val rnd = Random(seed + 7); repeat(90) { dot(rnd.nextFloat() * w, fl + rnd.nextFloat() * (edge - fl), u * 0.06f, if (it % 2 == 0) Color(0xFF857E76) else Color(0xFF57524D)) }; line(0f, rail, w, rail, u * 0.07f, Color(0xFFB9BCC2))
    // The train. Its last window is beyond the picture.
    val l = w * 0.2f; val top = fl - u * 2.35f; val foot = rail - u * 0.22f; d.drawPath(Path().apply { moveTo(l + u * 0.9f, top); lineTo(w + u, top); lineTo(w + u, foot); lineTo(l, foot); lineTo(l, top + u * 1.35f); quadraticTo(l + u * 0.1f, top + u * 0.1f, l + u * 0.9f, top); close() }, down(livery, top, foot)); rect(l + u * 0.5f, top - u * 0.16f, w, u * 0.2f, sh(livery, 0.45f)); rect(l + u * 0.02f, foot - u * 0.72f, w, u * 0.12f, Color(0xFFE9DDBE))
    val glass = lerp(Color(0xFFA9CBD9), Color(0xFFFFDE9A), (t * 1.6f).coerceAtMost(1f)); d.drawPath(Path().apply { moveTo(l + u * 0.12f, top + u * 1.25f); quadraticTo(l + u * 0.25f, top + u * 0.4f, l + u * 0.8f, top + u * 0.35f); lineTo(l + u * 1.0f, top + u * 0.35f); lineTo(l + u * 1.0f, top + u * 1.25f); close() }, glass); d.drawCircle(Color(0xFFFFF3C4), u * 0.14f, Offset(l + u * 0.2f, foot - u * 0.35f)); glow(l, foot - u * 0.35f, u * 1.7f, Color(0xFFFFE9A8), 0.25f + 0.35f * t)
    var x = l + u * 1.5f; var i = 0; while (x < w) { if (i % 4 == 3) { rect(x, top + u * 0.3f, u * 0.95f, foot - top - u * 0.35f, sh(livery, 0.25f)); d.drawRoundRect(glass, Offset(x + u * 0.2f, top + u * 0.42f), Size(u * 0.55f, u * 0.85f), CornerRadius(u * 0.06f)); line(x + u * 0.82f, top + u * 1.5f, x + u * 0.82f, top + u * 1.8f, u * 0.05f, Color(0xFFD9B45A)); x += u * 1.2f }
        else { d.drawRoundRect(c(sh(livery, 0.4f)), Offset(x - u * 0.05f, top + u * 0.35f), Size(u * 1.2f, u * 1.0f), CornerRadius(u * 0.1f)); d.drawRoundRect(glass, Offset(x, top + u * 0.4f), Size(u * 1.1f, u * 0.9f), CornerRadius(u * 0.08f)); if (rnd.nextInt(3) != 0) { val px = x + u * (0.35f + rnd.nextFloat() * 0.4f); val dark = lerp(glass, Color(0xFF2B2430), 0.65f); d.drawCircle(dark, u * 0.17f, Offset(px, top + u * 0.85f)); d.drawRect(dark, Offset(px - u * 0.24f, top + u * 1.02f), Size(u * 0.48f, u * 0.28f)) }; x += u * 1.35f }; i++ }
    x = l + u * 1.0f; while (x < w) { dot(x, rail - u * 0.17f, u * 0.22f, Color(0xFF2E2B2E)); dot(x, rail - u * 0.17f, u * 0.09f, Color(0xFF8A8A90)); x += if (((x - l) / u).toInt() % 3 == 0) u * 0.62f else u * 2.4f }
    for (k in 0..4) { val q = (clock * 0.16f + k / 5f) % 1f; d.drawCircle(Color.White.copy(alpha = 0.22f * (1f - q)), u * (0.2f + q * 0.7f), Offset(l + u * (0.3f - q * 1.6f), foot + u * 0.1f - q * u * 0.6f)) }
    // The platform with its line, then the roof on iron pillars.
    rect(0f, edge, w, h - edge, Color(0xFFA9A296)); rect(0f, edge, w, u * 0.16f, Color(0xFFD8D2C4)); rect(0f, edge + u * 0.34f, w, u * 0.12f, Color(0xFFE0B23C)); for (k in -3..13) line(w * k / 10f, edge + u * 0.5f, w / 2 + (w * k / 10f - w / 2) * 1.5f, h, u * 0.025f, Color(0xFF8E877B)); line(0f, edge + u * 1.25f, w, edge + u * 1.25f, u * 0.025f, Color(0xFF8E877B))
    rect(0f, 0f, w, u * 0.62f, Color(0xFF4A4A50)); rect(0f, u * 0.62f, w, u * 0.1f, Color(0xFF6A6A72)); x = 0f; while (x < w) { poly(Color(0xFF5A5A62), x, u * 0.72f, x + u * 0.5f, u * 0.72f, x + u * 0.25f, u * 0.98f); x += u * 0.5f }
    for (q in listOf(0.1f, 0.5f, 0.9f)) { val px = w * q; d.drawRect(across(Color(0xFF4F6A5E), px - u * 0.13f, px + u * 0.13f), Offset(px - u * 0.13f, u * 0.6f), Size(u * 0.26f, edge + u * 0.8f - u * 0.6f)); round(px - u * 0.26f, edge + u * 0.55f, u * 0.52f, u * 0.32f, u * 0.06f, Color(0xFF3F574C)); for (s in listOf(-1f, 1f)) d.drawPath(Path().apply { moveTo(px + s * u * 0.12f, u * 1.7f); quadraticTo(px + s * u * 0.2f, u * 0.85f, px + s * u * 1.0f, u * 0.72f) }, c(Color(0xFF4F6A5E)), style = Stroke(u * 0.1f)) }
    val kx = w * 0.32f; line(kx, u * 0.7f, kx, u * 1.0f, u * 0.06f, Color(0xFF3E3A44)); dot(kx, u * 1.45f, u * 0.5f, Color(0xFF3E3A44)); d.drawCircle(lerp(Color(0xFFF7F3E8), Color(0xFFFFE9B0), t), u * 0.42f, Offset(kx, u * 1.45f)); d.drawLine(Color(0xFF2B2830), Offset(kx, u * 1.45f), Offset(kx - u * 0.02f, u * 1.14f), u * 0.05f); d.drawLine(Color(0xFF2B2830), Offset(kx, u * 1.45f), Offset(kx - u * 0.19f, u * 1.38f), u * 0.06f); glow(kx, u * 1.45f, u * 1.3f, Color(0xFFFFE9B0), 0.3f * t)
    for (q in listOf(0.2f, 0.7f)) { val lx = w * q; line(lx, u * 0.7f, lx, u * 0.95f, u * 0.05f, Color(0xFF3E3A44)); poly(Color(0xFF3E3A44), lx - u * 0.3f, u * 1.15f, lx + u * 0.3f, u * 1.15f, lx, u * 0.9f); d.drawCircle(Color(0xFFFFE2A0), u * 0.12f, Offset(lx, u * 1.18f)); light(lx, u * 1.2f, u * 2.8f, 1.2f) }
    val bx = w * 0.74f; val by = h - u * 0.4f; shadow(bx, by, u * 1.4f); bench(bx, u * 2.4f, by); rect(bx - u * 1.2f, by - u * 1.25f, u * 2.4f, u * 0.15f, Color(0xFF9A6E48)); rect(bx - u * 1.2f, by - u * 0.98f, u * 2.4f, u * 0.13f, Color(0xFF9A6E48)); val sx = w * 0.2f; shadow(sx, by, u * 0.7f); round(sx - u * 0.6f, by - u * 0.9f, u * 1.2f, u * 0.88f, u * 0.1f, Color(0xFFA0653C)); for (q in listOf(-0.36f, 0.3f)) rect(sx + u * q, by - u * 0.9f, u * 0.09f, u * 0.88f, Color(0xFF6E4226)); d.drawRoundRect(c(Color(0xFF6E4226)), Offset(sx - u * 0.2f, by - u * 1.08f), Size(u * 0.4f, u * 0.26f), CornerRadius(u * 0.08f), style = Stroke(u * 0.07f))
}

/** Two benches knee to knee, a lamp on the little table, and the country running past. */
internal fun Scene.compartment() {
    fl = h * 0.8f; val wood = Color(0xFF7A4A30); val plush = listOf(Color(0xFF8E3B46), Color(0xFF35607A), Color(0xFF5B7A4A))[Math.floorMod(seed, 3)]; rect(0f, 0f, w, h, wood); rect(0f, 0f, w, u * 0.42f, sh(wood, 0.35f))
    for (i in 0..14) line(w * i / 14f, u * 0.42f, w * i / 14f, fl, u * 0.03f, sh(wood, 0.22f)); d.drawRect(Brush.verticalGradient(listOf(c(Color(0xFF6B3540)), c(Color(0xFF8A4A52))), fl, h), Offset(0f, fl), Size(w, h - fl)); for (i in -5..5) line(w / 2 + i * w * 0.1f, fl, w / 2 + i * w * 0.17f, h, u * 0.03f, Color(0xFF5C2C36))
    // Outside: far hills slowly, near trees fast, the wires going up and down.
    val l = w * 0.29f; val r = w * 0.71f; val top = u * 0.95f; val foot = u * 4.7f; val pane = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(l, top, r, foot, CornerRadius(u * 0.3f))) }
    d.clipPath(pane) { d.drawRect(Brush.verticalGradient(listOf(lerp(Color(0xFF7FB6DE), Color(0xFF0C1230), t), lerp(Color(0xFFDDEBEA), Color(0xFF2A3158), t)), top, foot), Offset(l, top), Size(r - l, foot - top)); stars(l, top, r - l, u * 1.8f, 26)
        val land = { y: Float, lift: Float, long: Float, speed: Float, col: Color -> val p = Path().apply { moveTo(l, foot); for (k in 0..40) { val x = l + (r - l) * k / 40f; lineTo(x, y - lift * (0.5f + 0.5f * sin((x + clock * speed * u) / (long * u) + seed)) - lift * 0.35f * sin((x + clock * speed * u) / (long * 0.37f * u))) }; lineTo(r, foot); close() }; d.drawPath(p, lerp(col, Color(0xFF0B1024), t * 0.8f)) }
        land(u * 3.5f, u * 0.9f, 2.6f, 0.15f, Color(0xFF9DB7C4)); land(u * 3.9f, u * 0.55f, 1.7f, 0.5f, Color(0xFF7FA583)); land(u * 4.3f, u * 0.3f, 1.2f, 1.4f, Color(0xFF5E8A5C))
        for (i in 0..5) { val span = r - l + u * 2f; val x = l - u + Math.floorMod(((i * span / 6f + u * (i * i % 5) * 0.2f - clock * u * 2.2f) * 10f).toInt(), (span * 10f).toInt()) / 10f; val k = 0.7f + (i * 7 % 5) * 0.1f; val dark = lerp(Color(0xFF3F6B4A), Color(0xFF070B18), t * 0.85f); d.drawRect(dark, Offset(x - u * 0.05f, foot - u * 0.9f * k), Size(u * 0.1f, u * k)); d.drawPath(Path().apply { moveTo(x, foot - u * 2.2f * k); lineTo(x + u * 0.42f * k, foot - u * 0.5f * k); lineTo(x - u * 0.42f * k, foot - u * 0.5f * k); close() }, dark) }
        if (t > 0.3f) for (i in 0..3) { val span = r - l; val x = l + Math.floorMod(((i * span / 4f - clock * u * 0.4f) * 10f).toInt(), (span * 10f).toInt()) / 10f; d.drawCircle(Color(0xFFFFD98A).copy(alpha = t * 0.8f), u * 0.05f, Offset(x, u * (3.75f + (i % 2) * 0.2f))) }
        for (k in 0..1) d.drawPath(Path().apply { val y = top + u * (0.5f + k * 0.2f); moveTo(l, y); for (q in 0..20) { val x = l + (r - l) * q / 20f; lineTo(x, y + u * 0.22f * abs(sin((x + clock * u * 1.6f) / (u * 1.5f)))) } }, Color.Black.copy(alpha = 0.35f), style = Stroke(u * 0.025f))
        d.drawPath(Path().apply { moveTo(l + u * 0.5f, top); lineTo(l + u * 1.3f, top); lineTo(l + u * 0.2f, foot); lineTo(l - u * 0.6f, foot); close() }, Color.White.copy(alpha = 0.1f)) }
    d.drawPath(pane, c(Color(0xFFC9A25C)), style = Stroke(u * 0.16f)); d.drawPath(pane, c(sh(wood, 0.4f)), style = Stroke(u * 0.05f)); line(l, u * 2.0f, r, u * 2.0f, u * 0.07f, Color(0xFFC9A25C))
    for (s in listOf(-1f, 1f)) { val x = if (s < 0) l else r; for (i in 0..2) { val q = x + s * u * (0.05f + i * 0.2f); d.drawRect(across(lerp(plush, Color.White, 0.15f), q - u * 0.12f, q + u * 0.12f), Offset(q - u * 0.12f, top - u * 0.1f), Size(u * 0.24f, u * 3.0f + sin(i * 1.7f + clock * 0.8f) * u * 0.05f)) }; line(x - s * u * 0.1f, u * 2.9f, x + s * u * 0.6f, u * 2.8f, u * 0.1f, Color(0xFFC9A25C))
        // The bench, seen from the side: a high back, a seat, and the rack above it with somebody's things.
        val edge = if (s < 0) 0f else w; val at = { a: Float -> edge - s * u * a }; val box = { a: Float, b: Float, y0: Float, y1: Float, rr: Float, col: Color -> round(minOf(at(a), at(b)), y0, abs(b - a) * u, y1 - y0, rr * u, col) }; val deep = (w * 0.27f / u).coerceAtMost(3.2f)
        rect(minOf(edge, at(deep * 0.86f)), u * 1.5f, u * deep * 0.86f, u * 0.09f, Color(0xFFC9A25C)); line(at(deep * 0.8f), u * 1.55f, edge, u * 2.0f, u * 0.06f, Color(0xFFC9A25C)); val case = if ((s < 0) == (seed % 2 == 0)) Color(0xFFA0653C) else Color(0xFF4F6E8C); box(0.25f, deep * 0.6f, u * 0.75f, u * 1.5f, 0.1f, case); rect(minOf(at(deep * 0.42f), at(deep * 0.42f + 0.1f)), u * 0.75f, u * 0.1f, u * 0.75f, sh(case, 0.35f)); box(deep * 0.63f, deep * 0.82f, u * 1.08f, u * 1.5f, 0.2f, Color(0xFFD9C08C))
        shadow(at(deep * 0.5f), fl + u * 0.5f, u * deep * 0.55f); box(-0.3f, deep * 0.42f, u * 2.5f, fl + u * 0.1f, 0.3f, plush); box(-0.3f, deep * 0.34f, u * 2.65f, fl - u * 1.2f, 0.25f, li(plush, 0.12f)); for (a in 0..1) for (b in 0..2) dot(at(deep * (0.09f + a * 0.15f)), u * (3.2f + b * 0.55f), u * 0.05f, sh(plush, 0.35f)); box(0f, deep * 0.4f, u * 2.42f, u * 2.85f, 0.14f, Color(0xFFF1E9D8))
        box(-0.3f, deep, fl - u * 1.15f, fl - u * 0.55f, 0.22f, li(plush, 0.08f)); box(-0.3f, deep * 0.96f, fl - u * 0.6f, fl + u * 0.2f, 0.08f, sh(wood, 0.25f)); box(deep * 0.3f, deep * 0.98f, fl - u * 1.62f, fl - u * 1.42f, 0.1f, sh(wood, 0.1f)); box(deep * 0.86f, deep * 0.96f, fl - u * 1.5f, fl - u * 0.9f, 0.04f, sh(wood, 0.2f)) }
    // The table under the window.
    val tx = w * 0.5f; rect(tx - u * 0.07f, fl - u * 1.2f, u * 0.14f, u * 1.3f, sh(wood, 0.35f)); round(tx - u * 1.05f, fl - u * 1.42f, u * 2.1f, u * 0.2f, u * 0.08f, li(wood, 0.22f)); val ty = fl - u * 1.42f; line(tx - u * 0.45f, ty, tx - u * 0.45f, ty - u * 0.45f, u * 0.07f, Color(0xFFC9A25C)); poly(Color(0xFFE9C98A), tx - u * 0.78f, ty - u * 0.42f, tx - u * 0.12f, ty - u * 0.42f, tx - u * 0.27f, ty - u * 0.85f, tx - u * 0.63f, ty - u * 0.85f); light(tx - u * 0.45f, ty - u * 0.5f, u * 3.2f, 1.2f)
    round(tx + u * 0.25f, ty - u * 0.26f, u * 0.3f, u * 0.26f, u * 0.06f, Color(0xFFF7F3E8)); book(tx + u * 0.78f, ty)
}
