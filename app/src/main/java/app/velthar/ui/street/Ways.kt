package app.velthar.ui.street

import androidx.compose.ui.graphics.Color
import app.velthar.game.Folkways.Way
import app.velthar.ui.Look
import app.velthar.ui.street.Mesh.Companion.p3
import kotlin.math.cos
import kotlin.math.sin

/** The houses of other peoples (game/Folkways.kt). They stand on the same ground as the usual ones, so streets and doors stay where they are. */
private fun of(vararg c: Long) = c.map { Color(it) }
internal val WAYS: Map<Way, Tone> = mapOf(
    Way.TIMBER to Tone(way = Way.TIMBER),
    Way.HALL to Tone(of(0xFF8A6A48, 0xFF7A5A3E, 0xFF9A7650), of(0xFF6E8A46, 0xFF7C9450, 0xFF5E7C42), Color(0xFF4E3726), Color(0xFF8E9490), of(0xFFA33B30, 0xFF35607E, 0xFFD2A244, 0xFFE6DCC6), way = Way.HALL),
    Way.ROUND to Tone(of(0xFFD9C7A2, 0xFFCDB68C, 0xFFE3D6B8), of(0xFFC2A25E, 0xFFB08F4E, 0xFFCDB06E), Color(0xFF6A4E34), Color(0xFF93998C), of(0xFF4C7A4A, 0xFF8A3F6A, 0xFFC98A34, 0xFF3F6E8A), timber = false, way = Way.ROUND),
    Way.CLAY to Tone(of(0xFFD9B382, 0xFFCFA270, 0xFFE4C79A), of(0xFFC79A66, 0xFFB98A58), Color(0xFF7A5534), Color(0xFFD8BC8E), of(0xFF2E6FA3, 0xFFC9862E, 0xFFB04A34, 0xFFF0E0BC), timber = false, way = Way.CLAY),
    Way.COLUMN to Tone(of(0xFFF6F1E4, 0xFFF2E3CB, 0xFFEFE9DE), of(0xFFC4603C, 0xFFB65434, 0xFFCF7048), Color(0xFF8A5A3A), Color(0xFFF0EBE0), of(0xFF9A2F34, 0xFF2F5E8A, 0xFFD9A93C, 0xFFF3ECDD), timber = false, way = Way.COLUMN),
    Way.BAY to Tone(of(0xFFF3E9D6, 0xFFE8CFA6, 0xFFD9E2DC, 0xFFEBC4B0), of(0xFFB3593B, 0xFFA04E36), Color(0xFF5A3522), Color(0xFFCFC3AE), of(0xFF1F7F86, 0xFFB23A3A, 0xFFE0B04A, 0xFF35508A), way = Way.BAY),
    Way.JALI to Tone(of(0xFFE2A66E, 0xFFD98C5C, 0xFFEBC48E, 0xFFE7B3A0), of(0xFFF0DFC2, 0xFFE6CDA4), Color(0xFF7A3E2A), Color(0xFFE9C79A), of(0xFFD6336C, 0xFFF0A030, 0xFF1F8A7A, 0xFF6A3FA0), timber = false, way = Way.JALI),
    Way.FITTED to Tone(of(0xFF9C978C, 0xFFA8A092, 0xFF8E8C86), of(0xFFB8964E, 0xFFA88444), Color(0xFF6E4E34), Color(0xFFA39E92), of(0xFFC8352E, 0xFFF0B429, 0xFF2C7A6B, 0xFF7A3F98), timber = false, way = Way.FITTED),
    Way.PATIO to Tone(of(0xFFF2C14E, 0xFFE07A5F, 0xFF6FB7C9, 0xFFF4EBDD, 0xFFB9D08B), of(0xFFB9552F, 0xFFC86A3C), Color(0xFF6A4028), Color(0xFFEDE2CC), of(0xFFE0457B, 0xFF2A9D8F, 0xFFF4A629, 0xFF3D5A98), timber = false, way = Way.PATIO),
    Way.PALM to Tone(of(0xFFC9A86A, 0xFFB99658), of(0xFFB3924F, 0xFFA58444, 0xFFC2A25E), Color(0xFF6E4C2C), Color(0xFF55524E), of(0xFFE8503A, 0xFFF2B632, 0xFF2F9C8A, 0xFFF4EBDD), timber = false, way = Way.PALM),
    Way.SHUTTER to Tone(of(0xFF6FC3BE, 0xFFF5C95C, 0xFFF29A8E, 0xFF9CCB86, 0xFFB7A5DC), of(0xFFB8443A, 0xFF8E9AA0, 0xFFC9553F), Color(0xFFF6F1E6), Color(0xFFD9D2C2), of(0xFFF6F1E6, 0xFFE4574A, 0xFF2F8FA6, 0xFFF0B43C), timber = false, way = Way.SHUTTER))

/** Builds [look] the way of this village; false where everybody builds alike (wells, stalls, towers). */
internal fun Builder.folk(way: Way, look: Look, w: Float, d: Float, seed: Int, lit: Boolean): Boolean {
    val floors = when (look) { Look.COTTAGE, Look.HUT, Look.SHOP, Look.BARN -> 1; Look.STONE, Look.INN, Look.MANOR, Look.HALL -> 2; Look.TOWNHALL -> 3; else -> return false }
    val wall = tone.walls[Math.floorMod(seed / 2, tone.walls.size)]; val roof = tone.roofs[Math.floorMod(seed, tone.roofs.size)]; val c = tone.cloth[Math.floorMod(seed, 4)]; val grand = look == Look.TOWNHALL
    when (way) { Way.TIMBER -> return false
        Way.HALL -> hall(w, d, floors, wall, roof, c, lit, seed); Way.ROUND -> rounds(w, d, floors, wall, roof, c, lit, seed); Way.CLAY -> clay(w, d, floors, wall, c, lit, seed, grand); Way.COLUMN -> columns(w, d, floors, wall, roof, c, lit, seed)
        Way.BAY -> bay(w, d, floors, wall, roof, c, lit, seed); Way.JALI -> jali(w, d, floors, wall, c, lit, seed); Way.FITTED -> fitted(w, d, floors, wall, roof, c, lit, seed, grand); Way.PATIO -> patio(w, d, floors, wall, roof, c, lit, seed, grand)
        Way.PALM -> palm(w, d, floors, wall, roof, c, lit, seed); Way.SHUTTER -> shutter(w, d, floors, wall, roof, c, lit, seed, grand) }
    // What a house is for shows on every one of them.
    if (look == Look.SHOP) for (j in 0..5) { val a = -w / 2 + j * w / 6; val k = if (j % 2 == 0) c else pale(wall, 0.4f); val z = d / 2 + 0.25f; for (up in listOf(true, false)) { val p = listOf(p3(a, 2.3f, z + 1.5f), p3(a + w / 6, 2.3f, z + 1.5f), p3(a + w / 6, 2.85f, z), p3(a, 2.85f, z)); if (up) m.quad(p[0], p[1], p[2], p[3], k, Mat.CLOTH) else m.quad(p[3], p[2], p[1], p[0], dark(k), Mat.CLOTH) } }
    if (look == Look.INN) { barrel(w / 2 - 0.7f, d / 2 + 0.9f); barrel(w / 2 - 1.6f, d / 2 + 0.85f); bench(-w * 0.3f, d / 2 + 1f, 0f); val z = d / 2 + 1f; m.block(-1.9f, z, 0.1f, 0.1f, 0f, 3.1f, tone.beam); m.block(-1.9f, z + 0.35f, 0.1f, 0.8f, 2.95f, 3.05f, tone.beam, floor = true); m.block(-1.9f, z + 0.4f, 0.08f, 0.6f, 2.35f, 2.9f, c, floor = true) }
    if (grand) for (q in listOf(-1f, 1f)) m.at(q * (w / 2 + 0.4f), d / 2 + 0.9f) { round(0f, 0f, 0f, 0.09f, 6.4f, 0.06f, 8, tone.beam); quad(p3(0f, 4.4f, 0.03f), p3(q * 1.2f, 4.7f, 0.12f), p3(q * 1.2f, 6f, 0.12f), p3(0f, 6.2f, 0.03f), c, Mat.CLOTH); quad(p3(0f, 6.2f, 0.02f), p3(q * 1.2f, 6f, 0.11f), p3(q * 1.2f, 4.7f, 0.11f), p3(0f, 4.4f, 0.02f), c, Mat.CLOTH) }
    return true
}

/** Walls that lean inwards. */
private fun Builder.leaning(w: Float, d: Float, y0: Float, y1: Float, inset: Float, c: Color, mat: Float, top: Color = pale(c)) { val a = w / 2; val b = d / 2; val e = a - inset; val f = b - inset
    m.quad(p3(-a, y0, b), p3(a, y0, b), p3(e, y1, f), p3(-e, y1, f), c, mat); m.quad(p3(a, y0, b), p3(a, y0, -b), p3(e, y1, -f), p3(e, y1, f), c, mat); m.quad(p3(a, y0, -b), p3(-a, y0, -b), p3(-e, y1, -f), p3(e, y1, -f), c, mat); m.quad(p3(-a, y0, -b), p3(-a, y0, b), p3(-e, y1, f), p3(-e, y1, -f), c, mat)
    m.quad(p3(-e, y1, f), p3(e, y1, f), p3(e, y1, -f), p3(-e, y1, -f), top, mat) }
/** A roof that slopes to all four sides, its ridge along the longer one. */
private fun Builder.hip(w: Float, d: Float, y: Float, h: Float, over: Float, c: Color, mat: Float) { val a = w / 2 + over; val b = d / 2 + over; val r = (kotlin.math.abs(a - b)).coerceAtLeast(0.05f); val rx = if (a > b) r else 0.02f; val rz = if (a > b) 0.02f else r; val t = y + h
    m.block(0f, 0f, a * 2, b * 2, y - 0.16f, y, dark(tone.beam, 0.1f), Mat.PLANKS, floor = true)
    m.quad(p3(-a, y, b), p3(a, y, b), p3(rx, t, rz), p3(-rx, t, rz), c, mat); m.quad(p3(a, y, b), p3(a, y, -b), p3(rx, t, -rz), p3(rx, t, rz), c, mat); m.quad(p3(a, y, -b), p3(-a, y, -b), p3(-rx, t, -rz), p3(rx, t, -rz), c, mat); m.quad(p3(-a, y, -b), p3(-a, y, b), p3(-rx, t, rz), p3(-rx, t, -rz), c, mat)
    m.box(-rx - 0.12f, t - 0.08f, -rz - 0.12f, rx + 0.12f, t + 0.1f, rz + 0.12f, dark(c, 0.2f), mat) }
/** A flat roof with a wall round it to lean on. */
private fun Builder.parapet(w: Float, d: Float, y: Float, h: Float, c: Color, mat: Float) { m.block(0f, 0f, w, d, y - 0.12f, y, pale(c, 0.12f), mat); val t = 0.28f; for (q in listOf(-1f, 1f)) { m.block(0f, q * (d / 2 - t / 2), w, t, y, y + h, c, mat); m.block(q * (w / 2 - t / 2), 0f, t, d - 2 * t, y, y + h, c, mat) } }
/** An opening with a round or pointed head, on the front ([z] is where the wall stands). */
private fun Builder.arch(x: Float, y: Float, z: Float, w: Float, h: Float, c: Color, mat: Float, rim: Color, pointed: Boolean = false) { val n = 10
    fun shape(k: Float, o: Float, col: Color, mt: Float) { val r = w / 2 * k; val top = h - w / 2; m.quad(p3(x - r, y, z + o), p3(x + r, y, z + o), p3(x + r, y + top, z + o), p3(x - r, y + top, z + o), col, mt, 1f, 1f)
        fun at(i: Int): FloatArray { val a = Math.PI.toFloat() * i / n; val up = sin(a) * r * (if (pointed) 0.72f + 0.6f * (1f - kotlin.math.abs(cos(a))) else 1f); return p3(x + cos(a) * r, y + top + up, z + o) }
        for (i in 0 until n) m.tri(p3(x, y + top, z + o), at(i), at(i + 1), col, mt, floatArrayOf(0.5f, 0.5f), floatArrayOf(0.6f, 0.5f), floatArrayOf(0.5f, 0.6f)) }
    shape(1.22f, 0.04f, rim, Mat.PLASTER); shape(1f, 0.07f, c, mat) }
private fun Builder.pot(x: Float, z: Float, s: Float, seed: Int) { m.round(x, z, 0f, 0.16f * s, 0.3f * s, 0.3f * s, 10, Color(0xFFB4623E), Mat.PLASTER, cap = false); m.round(x, z, 0.3f * s, 0.3f * s, 0.55f * s, 0.2f * s, 10, Color(0xFFB4623E), Mat.PLASTER); m.twigs(x, 0.6f * s, z, 0.4f * s, if (seed % 2 == 0) leaf else leafLight, seed, 16, 0.14f) }

private fun Builder.hall(w: Float, d: Float, floors: Int, wall: Color, turf: Color, c: Color, lit: Boolean, seed: Int) { val y = 1.7f + floors * 0.75f; val h = w / 2 * 1.12f; val wood = tone.beam
    m.block(0f, 0f, w + 0.5f, d + 0.5f, 0f, 0.55f, stone, Mat.STONE); m.block(0f, 0f, w, d, 0.55f, y, wall, Mat.PLANKS); gable(w, d, y, h, turf, Mat.GRASS, wall, Mat.PLANKS, 0.7f, 0.42f)
    for (i in 0..13) { val z = (Mesh.hash(i * 2.3f + seed) - 0.5f) * d; val q = if (i % 2 == 0) 1f else -1f; val t = 0.15f + Mesh.hash(i * 5.1f + seed) * 0.7f; m.twigs(q * w / 2 * (1 - t), y + h * t + 0.45f, z, 0.3f, if (i % 3 == 0) leafLight else leaf, seed + i, 9, 0.12f) }
    // The boards of the gable cross above the ridge and end in heads.
    for (z in listOf(d / 2 + 0.76f, -d / 2 - 0.76f)) for (q in listOf(-1f, 1f)) { for (k in 0..5) { val t = k / 5f; m.block(q * (0.05f + t * 0.75f), z, 0.24f, 0.14f, y + h + 0.3f + t * 0.95f, y + h + 0.62f + t * 0.95f, pale(wood, 0.1f), floor = true) }; m.ball(q * 0.98f, y + h + 1.62f, z, 0.26f, 0.17f, 0.12f, pale(wood, 0.16f), n = 8) }
    for (q in listOf(-1f, 1f)) { var z = -d / 2 + 0.5f; while (z < d / 2) { m.block(q * (w / 2 + 0.08f), z, 0.26f, 0.26f, 0f, y, wood); z += 1.55f } }
    door(0, w, d, 0f, 1.35f, 1.95f, dark(c, 0.2f), false); for (q in listOf(-1f, 1f)) { m.block(q * 0.95f, d / 2 + 0.2f, 0.3f, 0.3f, 0f, 2.5f, wood); m.ball(q * 0.95f, 2.62f, d / 2 + 0.2f, 0.22f, 0.22f, 0.22f, pale(wood, 0.2f), n = 8) }
    for (q in listOf(-1f, 1f)) window(0, w, d, q * w * 0.33f, 1.05f, lit, seed, ww = 0.6f, wh = 0.6f); window(0, w, d, 0f, y + h * 0.28f, lit, seed + 1, ww = 0.7f, wh = 0.7f)
    for (i in 0..2) { val u = (i - 1) * 1.15f; if (floors > 1 || i == 1) { m.round(u, 0f, 0f, 0f, 0.01f, 0f, 3, c); m.at(u, d / 2 + 0.13f, y = y + 0.35f) { ball(0f, 0f, 0f, 0.42f, 0.42f, 0.09f, if (i == 1) c else tone.cloth[(seed + i) and 3], Mat.PAINTED, 14); ball(0f, 0f, 0.07f, 0.12f, 0.12f, 0.08f, Color(0xFFB9BCC0), Mat.IRON, 8) } } }
    if (lit) sprite(1f, 0f, y + h + 0.7f, 0f, 0.8f, Color(0xFFD9D6D0)) }

private fun Builder.rounds(w: Float, d: Float, floors: Int, wall: Color, straw: Color, c: Color, lit: Boolean, seed: Int) {
    fun hut(x: Float, z: Float, r: Float, y: Float, k: Int) = m.at(x, z) { round(0f, 0f, 0f, r + 0.12f, 0.45f, r + 0.05f, 26, stone, Mat.STONE, cap = false); round(0f, 0f, 0.45f, r, y, r, 26, wall, Mat.PLASTER, cap = false)
        // Wattle shows below the daub, posts carry the eaves, and the straw lies in rings.
        for (i in 0 until 14) { val a = Mesh.TAU * i / 14; if (kotlin.math.abs(sin(a / 2)) < 0.2f) continue; block(sin(a) * (r + 0.05f), cos(a) * (r + 0.05f), 0.17f, 0.17f, 0f, y + 0.1f, tone.beam) }; for (q in listOf(0.9f, 1.25f)) round(0f, 0f, q, r + 0.06f, q + 0.1f, r + 0.06f, 26, pale(tone.beam, 0.2f), Mat.PLANKS)
        val top = y + r * 1.25f; for (i in 0..4) { val a = i / 5f; val b = (i + 1) / 5f; round(0f, 0f, y - 0.4f + (top - y + 0.4f) * a, (r + 0.85f) * (1 - a) + 0.1f, y - 0.4f + (top - y + 0.4f) * b + 0.06f, (r + 0.85f) * (1 - b) + 0.03f, 26, if ((i + k) % 2 == 0) straw else dark(straw, 0.09f), Mat.THATCH, cap = false) }
        round(0f, 0f, top - 0.35f, 0.42f, top + 0.35f, 0.12f, 12, dark(straw, 0.25f), Mat.THATCH) }
    val r = minOf(w, d) / 2 - 0.15f; val y = 1.9f + (floors - 1) * 0.7f; val off = if (w > 9f) w / 2 - r else 0f
    if (off > 0f) { hut(off, -0.6f, r * 0.8f, y * 0.85f, seed + 1); hut(-off, -0.6f, r * 0.8f, y * 0.85f, seed + 2) }; hut(0f, 0f, r, y, seed)
    m.at(0f, 0f) { }; door(0, 1f, r * 2, 0f, 1.3f, 1.9f, dark(c, 0.15f), false); for (q in listOf(-1f, 1f)) { m.block(q * 1.02f, r + 0.4f, 0.24f, 0.24f, 0f, 2.35f, tone.beam) }; m.block(0f, r + 0.4f, 2.5f, 0.3f, 2.3f, 2.55f, tone.beam, floor = true)
    // Three spirals in one, painted over the door.
    for (k in 0..2) { val a = k * 2.0944f; for (i in 0..13) { val t = i / 13f; val s = 0.24f * t; val p = a + t * 7f; m.ball(sin(a) * 0.23f + sin(p) * s, 3f + cos(a) * 0.23f + cos(p) * s, r + 0.22f, 0.035f, 0.035f, 0.03f, c, Mat.PAINTED, 5) } }; m.at(0f, r + 0.15f) { ball(0f, 3f, 0f, 0.62f, 0.62f, 0.06f, pale(wall, 0.4f), Mat.PAINTED, 16) }
    if (lit) { sprite(1f, 0f, y + r * 1.25f + 0.4f, 0f, 0.9f, Color(0xFFD9D6D0)); for (q in listOf(-1f, 1f)) m.at(sin(q * 0.62f) * r, cos(0.62f) * r, q * 0.62f) { window(0, 0.5f, 0.02f, 0f, 1.0f, true, seed, ww = 0.5f, wh = 0.55f) } } }

private fun Builder.clay(w: Float, d: Float, floors: Int, wall: Color, c: Color, lit: Boolean, seed: Int, grand: Boolean) { val mat = Mat.PLASTER; val y1 = 3.1f; val blue = Color(0xFF2E6FA3)
    if (grand) { // steps to the sky, a stair up the middle and a blue house on the top
        val e = d + 2f; for (i in 0..2) leaning(w - i * 3.4f, e - 1f - i * 2.2f, i * 2.9f, (i + 1) * 2.9f, 0.35f, if (i % 2 == 0) wall else dark(wall, 0.08f), mat, pale(wall, 0.15f)); for (i in 0..13) m.block(0f, d / 2 + 1.1f - i * 0.29f, 2.4f, 0.32f, 0f, (i + 1) * 0.42f, pale(wall, 0.2f), mat)
        for (q in listOf(-1f, 1f)) { m.at(q * w * 0.28f, 0f) { }; arch(q * w * 0.3f, 0f, d / 2 + 0.36f, 1.1f, 2.1f, glow(seed), if (lit) Mat.LIT else Mat.GLASS, blue) }
        m.block(0f, -0.3f, 4.6f, 3f, 8.7f, 11.2f, blue, mat); m.block(0f, -0.3f, 4.9f, 3.3f, 11.2f, 11.5f, GILT, floor = true); arch(0f, 8.7f, 1.2f, 1.3f, 2f, glow(seed), Mat.LIT, GILT); door(0, w, d + 0.9f, -w * 0.12f - 1.4f, 1.1f, 2.1f, dark(c, 0.2f)); return }
    leaning(w, d, 0f, y1, 0.16f, wall, mat); parapet(w - 0.3f, d - 0.3f, y1, 0.62f, wall, mat)
    if (floors > 1) m.at(w * 0.12f, -d * 0.1f, y = y1) { with(this@clay) { leaning(w * 0.62f, d * 0.72f, 0f, 2.7f, 0.12f, dark(wall, 0.05f), mat); m.at(0f, 0f, y = 2.7f) { parapet(w * 0.6f, d * 0.7f, 0f, 0.5f, dark(wall, 0.05f), mat) }; window(0, w * 0.62f, d * 0.72f, 0f, 0.9f, lit, seed, ww = 0.7f, wh = 0.9f, frame = blue) } }
    // Ends of palm trunks, a stair outside, cloth on the roof to sleep under, jars by the door.
    var u = -w / 2 + 0.5f; while (u < w / 2) { m.block(u, d / 2 + 0.02f, 0.17f, 0.5f, y1 - 0.42f, y1 - 0.25f, tone.beam, floor = true); u += 0.8f }
    for (i in 0..8) m.box(w / 2 - 0.1f, 0f, d / 2 - 0.4f - (i + 1) * 0.55f, w / 2 + 0.7f, (i + 1) * 0.34f, d / 2 - 0.4f - i * 0.55f, pale(wall, 0.1f), mat)
    if (floors == 1) { for (a in listOf(-1f, 1f)) for (b in listOf(-1f, 1f)) m.block(-w * 0.12f + a * 1.4f, b * 1.3f, 0.1f, 0.1f, y1, y1 + 2f, tone.beam); m.block(-w * 0.12f, 0f, 3.1f, 2.9f, y1 + 2f, y1 + 2.06f, c, Mat.CLOTH, floor = true) }
    arch(-w * 0.2f, 0f, d / 2 - 0.02f, 1.3f, 2.25f, dark(tone.beam, 0.1f), Mat.PLANKS, blue); for (q in listOf(0.12f, 0.34f)) window(0, w, d, q * w, 1.5f, lit, seed, ww = 0.5f, wh = 0.75f, frame = blue); for (s in 2..3) window(s, w, d, 0f, 1.6f, lit, seed + s, ww = 0.5f, wh = 0.6f, frame = blue)
    pot(-w / 2 + 0.6f, d / 2 + 0.6f, 1.1f, seed); pot(0.1f, d / 2 + 0.55f, 0.8f, seed + 1) }

private fun Builder.columns(w: Float, d: Float, floors: Int, wall: Color, roof: Color, c: Color, lit: Boolean, seed: Int) { val y = 3.4f + (floors - 1) * 1.5f; val deep = 1.6f; val white = pale(stone, 0.3f)
    for (i in 0..1) m.block(0f, 0.2f, w + 0.9f - i * 0.4f, d + 1.2f - i * 0.4f, i * 0.2f, (i + 1) * 0.2f, white, Mat.PLASTER); m.block(0f, -deep / 2, w, d - deep, 0.4f, y, wall, Mat.PLASTER); m.block(0f, -deep / 2, w + 0.06f, d - deep + 0.06f, 0.4f, 1.15f, dark(c, 0.1f), Mat.PLASTER)
    val n = if (w > 9f) 6 else 4; for (i in 0 until n) column((i - (n - 1) / 2f) * (w - 0.7f) / (n - 1), d / 2 - 0.25f, y - 0.4f, 0.24f, 0.4f); m.block(0f, 0f, w + 0.3f, d + 0.3f, y, y + 0.45f, white, Mat.PLASTER, floor = true)
    m.block(0f, d / 2 + 0.17f, w + 0.1f, 0.06f, y + 0.12f, y + 0.32f, c); var u = -w / 2 + 0.3f; while (u < w / 2) { m.block(u, d / 2 + 0.2f, 0.2f, 0.06f, y + 0.15f, y + 0.3f, GILT); u += 0.55f }
    gable(w, d, y + 0.45f, w / 2 * 0.42f, roof, Mat.TILES, pale(wall, 0.1f), Mat.PLASTER, 0.35f, 0.2f); m.ball(0f, y + 0.5f + w * 0.075f, d / 2 + 0.05f, 0.42f, 0.42f, 0.08f, GILT, Mat.GOLD, 16)
    door(0, w, d - deep * 2, 0f, 1.3f, 2.5f, dark(c, 0.25f)); for (q in listOf(-0.32f, 0.32f)) window(0, w, d - deep * 2, q * w, 1.4f, lit, seed, ww = 0.8f, wh = 1.3f, frame = white); for (s in 1..3) for (q in listOf(-0.22f, 0.22f)) window(s, w, d, q * d, 1.6f, lit, seed + s, ww = 0.7f, wh = 1.1f, frame = white)
    pot(-w / 2 - 0.1f, d / 2 + 1.1f, 1.2f, seed); pot(w / 2 + 0.1f, d / 2 + 1.1f, 1.2f, seed + 1) }

private fun Builder.bay(w: Float, d: Float, floors: Int, wall: Color, roof: Color, c: Color, lit: Boolean, seed: Int) { val y0 = 2.9f; val up = if (floors > 1) 2 else 1; val y = y0 + up * 2.7f - (if (floors == 1) 0.2f else 0f); val out = 0.9f
    m.block(0f, 0f, w, d, 0f, y0, pale(stone, 0.1f), Mat.STONE); m.block(0f, out / 2, w + 0.2f, d + out, y0, y, wall, Mat.PLASTER, floor = true)
    // Slanting struts carry what juts out over the street.
    val n = if (w > 9f) 6 else 4; for (i in 0 until n) { val x = (i - (n - 1) / 2f) * (w - 0.5f) / (n - 1); for (k in 0..4) { val t = k / 5f; m.block(x, d / 2 + 0.1f + t * out, 0.18f, 0.28f, y0 - 0.95f + t * 0.95f, y0 - 0.68f + t * 0.95f, tone.beam, floor = true) } }
    for (f in 0 until up) { val b = y0 + f * 2.7f; for (s in 0..3) { val l = if (s < 2) w + 0.2f else d + out; m.at(0f, out / 2) { }; val z = d + out; fun strip(u0: Float, h0: Float, u1: Float, h1: Float) { m.at(0f, out / 2) { this@bay.slab(s, w + 0.2f, z, u0, h0, u1, h1, 0.07f, tone.beam) } }
            strip(-l / 2, b, l / 2, b + 0.18f); strip(-l / 2, minOf(b + 2.52f, y - 0.18f), l / 2, minOf(b + 2.7f, y)); for (q in listOf(-1f, 1f)) strip(q * (l / 2 - 0.1f) - 0.1f, b, q * (l / 2 - 0.1f) + 0.1f, minOf(b + 2.7f, y))
            val k = if (s == 0) (if (w > 9f) 6 else 4) else 3; for (i in 0 until k) m.at(0f, out / 2) { this@bay.window(s, w + 0.2f, z, (i - (k - 1) / 2f) * (l - 1f) / (k - 0.2f), b + 0.6f, lit && (seed + i + f) % 3 != 0, seed + i, ww = 0.72f, wh = 1.45f) } } }
    m.at(0f, out / 2) { this@bay.hip(w + 0.2f, d + out, y + 0.16f, minOf(w, d) * 0.2f, 0.95f, roof, Mat.TILES) }; arch(-w * 0.2f, 0f, d / 2, 1.5f, 2.35f, dark(c, 0.25f), Mat.PLANKS, pale(stone, 0.35f)); for (q in listOf(0.12f, 0.36f)) window(0, w, d, q * w, 1.3f, lit, seed, ww = 0.6f, wh = 0.8f)
    chimney(w * 0.3f, -d * 0.25f, y + 0.4f, y + minOf(w, d) * 0.2f + 1.1f, lit, seed); pot(w / 2 - 0.3f, d / 2 + 0.5f, 1f, seed) }

private fun Builder.jali(w: Float, d: Float, floors: Int, wall: Color, c: Color, lit: Boolean, seed: Int) { val y = 0.3f + maxOf(floors, 1) * 3f; val light = pale(wall, 0.38f)
    m.block(0f, 0f, w + 0.4f, d + 0.4f, 0f, 0.3f, stone, Mat.STONE); m.block(0f, 0f, w, d, 0.3f, y, wall, Mat.PLASTER); for (f in 1..maxOf(floors, 1)) m.block(0f, 0f, w + 0.36f, d + 0.36f, 0.3f + f * 3f - 0.2f, 0.3f + f * 3f, light, floor = true); parapet(w, d, y, 0.7f, wall, Mat.PLASTER)
    var u = -w / 2 + 0.35f; while (u < w / 2) { m.round(u, d / 2 - 0.1f, y + 0.7f, 0.2f, y + 1f, 0f, 8, light, Mat.PLASTER); u += 0.62f }
    fun chhatri(x: Float, z: Float, b: Float, s: Float) = m.at(x, z, y = b, scale = s) { block(0f, 0f, 1.7f, 1.7f, 0f, 0.14f, light, floor = true); for (i in listOf(-1f, 1f)) for (k in listOf(-1f, 1f)) round(i * 0.7f, k * 0.7f, 0.14f, 0.1f, 1.45f, 0.08f, 8, light, Mat.PLASTER); block(0f, 0f, 2.1f, 2.1f, 1.45f, 1.6f, light, floor = true); ball(0f, 1.6f, 0f, 0.85f, 0.95f, 0.85f, pale(c, 0.15f), Mat.PAINTED, 16, 0.5f, 1f); round(0f, 0f, 2.5f, 0.09f, 2.95f, 0f, 6, GILT, Mat.GOLD) }
    for (q in listOf(-1f, 1f)) chhatri(q * (w / 2 - 0.9f), d / 2 - 0.9f, y + 0.1f, if (w > 9f) 1.25f else 0.9f); if (floors > 2) { m.block(0f, 0f, 5f, 4f, y, y + 2.4f, wall, Mat.PLASTER); m.ball(0f, y + 2.4f, 0f, 2.2f, 2.8f, 2.2f, pale(c, 0.2f), Mat.PAINTED, 24, 0.5f, 1f); m.round(0f, 0f, y + 5.1f, 0.2f, y + 6.3f, 0f, 8, GILT, Mat.GOLD); arch(0f, y + 0.1f, 2f, 1.5f, 2f, glow(seed), Mat.LIT, light, true) }
    // Balconies with a screen of stone, each under a roof of its own.
    for (f in 0 until maxOf(floors, 1)) { val b = 0.3f + f * 3f; val k = if (w > 9f) 4 else 2; for (i in 0 until k) { val x = (i - (k - 1) / 2f) * w / k; if (f == 0) { if (k == 4 || i == 1) arch(x, b + 0.7f, d / 2, 0.95f, 1.6f, glow(seed + i), if (lit) Mat.LIT else Mat.GLASS, light, true) }
            else m.at(x, d / 2 + 0.35f, y = b) { block(0f, 0f, 1.5f, 0.75f, 0.35f, 1.0f, light, Mat.PLASTER, floor = true); round(0f, -0.1f, -0.1f, 0.1f, 0.35f, 0.62f, 8, dark(light, 0.1f), Mat.PLASTER, cap = false); block(0f, -0.1f, 1.2f, 0.5f, 1.0f, 2.0f, glow(seed + i), if (lit) Mat.LIT else Mat.GLASS); for (q in listOf(-0.66f, 0f, 0.66f)) block(q, 0.24f, 0.1f, 0.1f, 1f, 2f, light); block(0f, 0f, 1.8f, 1f, 2f, 2.12f, light, floor = true); ball(0f, 2.12f, -0.05f, 0.75f, 0.42f, 0.42f, pale(c, 0.1f), Mat.PAINTED, 14, 0.5f, 1f) } } }
    arch(if (w > 9f) 0f else -w * 0.24f, 0.05f, d / 2 + 0.03f, 1.5f, 2.5f, dark(c, 0.3f), Mat.PLANKS, light, true); for (s in 2..3) for (q in listOf(-0.25f, 0.25f)) window(s, w, d, q * d, 1.4f, lit, seed + s, ww = 0.6f, wh = 1f, frame = light); garlands(w, d, 2.75f, seed) }
/** Flowers on a string over the door. */
private fun Builder.garlands(w: Float, d: Float, y: Float, seed: Int) { for (i in 0..16) { val t = i / 16f; val sag = kotlin.math.abs(sin(t * 9.42f)) * 0.22f; m.ball(-w / 2 + 0.3f + t * (w - 0.6f), y + 0.12f - sag, d / 2 + 0.24f, 0.09f, 0.09f, 0.09f, if ((i + seed) % 2 == 0) Color(0xFFF59A23) else Color(0xFFF3D13A), Mat.PAINTED, 6) } }

private fun Builder.fitted(w: Float, d: Float, floors: Int, wall: Color, straw: Color, c: Color, lit: Boolean, seed: Int, grand: Boolean) { val y = 2.8f + (floors - 1) * 1.1f
    if (grand) { for (i in 0..3) leaning(w + 1f - i * 2f, d + 1.4f - i * 1.4f, i * 1.5f, (i + 1) * 1.5f, 0.18f, if (i % 2 == 0) wall else pale(wall, 0.08f), Mat.STONE); for (i in 0..11) m.block(0f, d / 2 + 1.5f - i * 0.32f, 2.6f, 0.34f, 0f, (i + 1) * 0.5f, pale(wall, 0.2f), Mat.STONE); m.at(0f, -0.4f, y = 6f) { this@fitted.fitted(6.4f, 3.2f, 1, wall, straw, c, lit, seed, false) }; door(0, w, d + 1f, -w * 0.3f, 1.2f, 1.2f, dark(c, 0.2f), false); return }
    leaning(w, d, 0f, y, 0.3f, wall, Mat.STONE)
    // Big stones, no two alike, each cut to its neighbours.
    for (s in 0..3) { val l = if (s < 2) w else d; var row = 0; var v = 0.05f; while (v < y - 0.5f) { val h = 0.62f - row * 0.05f; var u = -l / 2 + 0.12f; var i = 0; while (u < l / 2 - 0.6f) { val b = 0.6f + Mesh.hash(i * 3.1f + row * 7.7f + s + seed) * 0.6f; val e = minOf(u + b, l / 2 - 0.12f - v * 0.1f); val lean = 0.3f * v / y; if (u > -l / 2 + v * 0.1f && !(s == 0 && u < 0.9f && e > -0.9f && v < 2.3f)) slab(s, w - 2 * lean, d - 2 * lean, u, v, e - 0.05f, v + h - 0.05f, 0.05f, if ((i + row) % 3 == 0) pale(wall, 0.12f) else if ((i + row) % 3 == 1) wall else dark(wall, 0.07f), Mat.ROCK); u += b; i++ }; v += h; row++ } }
    // Doors and windows are wider below than above.
    fun hole(x: Float, b: Float, lo: Float, hi: Float, h: Float, col: Color, mat: Float) { for ((k, o, cc, mt) in listOf(listOf(0.2f, 0.09f, pale(wall, 0.3f), Mat.PLASTER), listOf(0f, 0.12f, col, mat))) { val g = k as Float; val z = d / 2 + (o as Float); m.quad(p3(x - lo / 2 - g, b, z), p3(x + lo / 2 + g, b, z), p3(x + hi / 2 + g, b + h + g, z - 0.02f), p3(x - hi / 2 - g, b + h + g, z - 0.02f), cc as Color, mt as Float, 1f, 1f) } }
    hole(0f, 0f, 1.35f, 1.0f, 2.05f, dark(c, 0.3f), Mat.PLANKS); for (q in listOf(-0.32f, 0.32f)) hole(q * w, 1.2f, 0.7f, 0.5f, 0.9f, glow(seed), if (lit) Mat.LIT else Mat.GLASS)
    m.at(0f, 0f) { this@fitted.gable(w - 0.6f, d - 0.6f, y, (w / 2) * 1.15f, straw, Mat.THATCH, wall, Mat.STONE, 0.75f, 0.45f) }; for (q in listOf(-1f, 1f)) for (t in listOf(0.3f, 0.65f)) m.round(q * (w / 2 - 0.3f) * (1 - t) * 0.72f, d / 2 - 0.05f, y + w / 2 * 1.15f * t * 0.72f, 0.09f, y + w / 2 * 1.15f * t * 0.72f + 0.2f, 0.09f, 8, pale(wall, 0.2f), Mat.STONE)
    for (i in 0..7) m.quad(p3(-w / 2 + 0.35f + i * (w - 0.7f) / 8, y - 0.42f, d / 2 - 0.1f), p3(-w / 2 + 0.35f + (i + 1) * (w - 0.7f) / 8, y - 0.42f, d / 2 - 0.1f), p3(-w / 2 + 0.35f + (i + 1) * (w - 0.7f) / 8, y - 0.12f, d / 2 - 0.12f), p3(-w / 2 + 0.35f + i * (w - 0.7f) / 8, y - 0.12f, d / 2 - 0.12f), tone.cloth[(i + seed) and 3], Mat.CLOTH); pot(-w / 2 - 0.1f, d / 2 + 0.6f, 1f, seed) }

private fun Builder.patio(w: Float, d: Float, floors: Int, wall: Color, roof: Color, c: Color, lit: Boolean, seed: Int, grand: Boolean) { val n = maxOf(1, minOf(floors, 2)); val y = 0.2f + n * 3f; val white = Color(0xFFFBF6EA); val deep = if (w > 9f) 1.7f else 0f
    m.block(0f, 0f, w + 0.3f, d + 0.3f, 0f, 0.2f, stone, Mat.STONE); m.block(0f, -deep / 2, w, d - deep, 0.2f, y, wall, Mat.PLASTER); m.block(0f, -deep / 2, w + 0.05f, d - deep + 0.05f, 0.2f, 0.95f, dark(wall, 0.28f), Mat.PLASTER)
    if (deep > 0f) { val k = 5; for (f in 0 until n) { val b = 0.2f + f * 3f; for (i in 0..k) m.round((i - k / 2f) * (w - 0.6f) / k, d / 2 - 0.3f, b, 0.2f, b + 2f, 0.17f, 12, white, Mat.PLASTER)
            // Arches from column to column.
            for (i in 0 until k) { val x = (i + 0.5f - k / 2f) * (w - 0.6f) / k; val r = (w - 0.6f) / k / 2; val z = d / 2 - 0.12f; for (j in 0 until 10) { val a = Math.PI.toFloat() * j / 10; val a2 = Math.PI.toFloat() * (j + 1) / 10; val s = 0.86f; val p = p3(x + cos(a) * r * s, b + 2f + sin(a) * r * s * 0.8f, z); val q = p3(x + cos(a2) * r * s, b + 2f + sin(a2) * r * s * 0.8f, z); val top = b + 2.95f; m.quad(q, p, p3(p[0], top, z), p3(q[0], top, z), white, Mat.PLASTER); m.quad(p3(q[0], top, z - 0.3f), p3(p[0], top, z - 0.3f), p3(p[0], p[1], z - 0.3f), p3(q[0], q[1], z - 0.3f), white, Mat.PLASTER) }; m.block(x - r, z - 0.15f, r * 0.28f, 0.3f, b + 2f, b + 2.95f, white, Mat.PLASTER) }
            m.block(0f, d / 2 - deep / 2, w, deep, b + 2.85f, b + 3f, white, floor = true); if (f > 0) for (i in 0..24) m.block((i / 24f - 0.5f) * (w - 0.7f), d / 2 - 0.12f, 0.05f, 0.05f, b, b + 0.95f, Color(0xFF3A3A40)); if (f > 0) m.block(0f, d / 2 - 0.12f, w - 0.5f, 0.09f, b + 0.95f, b + 1.03f, Color(0xFF3A3A40), floor = true) } }
    for (f in 0 until n) { val b = 0.2f + f * 3f; for (q in if (w > 9f) listOf(-0.36f, -0.18f, 0.18f, 0.36f) else listOf(0.05f, 0.33f)) window(0, w, d - deep * 2, q * w, b + 0.9f, lit && (seed + f) % 3 != 0, seed, dark(c, 0.1f), 0.8f, 1.35f, flowers = f > 0 || w < 9f, frame = white); for (s in 1..3) for (q in listOf(-0.25f, 0.25f)) window(s, w, d, q * d, b + 0.95f, lit, seed + s, null, 0.8f, 1.2f, frame = white) }
    hip(w, d, y + 0.16f, minOf(w, d) * 0.24f, 0.55f, roof, Mat.TILES); arch(if (w > 9f) 0f else -w * 0.24f, 0.1f, d / 2 - deep, 1.4f, 2.4f, dark(c, 0.3f), Mat.PLANKS, white)
    if (grand) m.at(0f, d / 2 - deep - 1.2f) { block(0f, 0f, 3.2f, 3f, y, y + 4f, white, Mat.PLASTER); this@patio.arch(0f, y + 1.4f, 1.5f, 1.3f, 2f, Color(0xFF3A3440), 0f, wall); ball(0f, y + 2.35f, 1.62f, 0.4f, 0.42f, 0.2f, GILT, Mat.GOLD, 12); block(0f, 0f, 3.6f, 3.4f, y + 4f, y + 4.25f, wall, floor = true); ball(0f, y + 4.25f, 0f, 1.5f, 1.7f, 1.5f, roof, Mat.TILES, 18, 0.5f, 1f); round(0f, 0f, y + 5.9f, 0.1f, y + 6.8f, 0f, 6, GILT, Mat.GOLD) }
    pot(w / 2 - 0.4f, d / 2 + 0.6f, 1.1f, seed); pot(-w / 2 + 0.3f, d / 2 + 0.6f, 1.2f, seed + 1) }

private fun Builder.palm(w: Float, d: Float, floors: Int, wall: Color, straw: Color, c: Color, lit: Boolean, seed: Int) { val b = 0.55f + (floors - 1) * 0.35f; val y = b + 1.1f; val h = 3.2f + floors * 0.9f; val bw = w - 0.8f; val bd = d - 0.8f
    // A platform of black stones, laid without mortar.
    leaning(w + 0.5f, d + 0.7f, 0f, b, 0.2f, stone, Mat.ROCK, pale(stone, 0.18f)); for (i in 0..15) { val a = Mesh.TAU * i / 16; m.lump(sin(a) * (w / 2 + 0.25f), 0.14f, cos(a) * (d / 2 + 0.35f), 0.26f + Mesh.hash(i + seed * 1f) * 0.16f, stone, Mat.ROCK, seed + i, 0.7f) }
    m.at(0f, 0f, y = 0f) { block(0f, 0f, bw - 0.7f, bd - 0.7f, b, y + 0.3f, wall, Mat.THATCH) }; val turn = w > d
    m.at(0f, 0f, if (turn) (Math.PI / 2).toFloat() else 0f) { val gw = if (turn) bd else bw; val gd = if (turn) bw else bd; this@palm.gable(gw - 0.6f, gd - 0.6f, y, h, straw, Mat.THATCH, dark(wall, 0.06f), Mat.THATCH, 0.5f, 0.4f); for (i in 1..4) for (q in listOf(-1f, 1f)) { val t = i / 5f; m.box(minOf(q * (gw / 2) * (1 - t) * 1.05f, q * (gw / 2) * (1 - t) * 1.05f + q * 0.1f), y + h * t + 0.38f, -gd / 2 - 0.2f, maxOf(q * (gw / 2) * (1 - t) * 1.05f, q * (gw / 2) * (1 - t) * 1.05f + q * 0.1f), y + h * t + 0.48f, gd / 2 + 0.2f, dark(straw, 0.25f), Mat.THATCH) } }
    // An open porch of trunks in front, flowers, a board to ride the waves.
    for (q in listOf(-1f, 1f)) m.round(q * (w * 0.28f), d / 2 + 0.05f, b, 0.12f, b + 2.4f, 0.1f, 8, tone.beam); m.block(0f, d / 2 + 0.05f, w * 0.66f, 0.2f, b + 2.35f, b + 2.5f, tone.beam, floor = true); for (up in listOf(1, -1)) { val p = listOf(p3(-w * 0.34f, b + 2.3f, d / 2 + 0.5f), p3(w * 0.34f, b + 2.3f, d / 2 + 0.5f), p3(w * 0.34f, b + 3.4f, d / 2 - 1.1f), p3(-w * 0.34f, b + 3.4f, d / 2 - 1.1f)); if (up > 0) m.quad(p[0], p[1], p[2], p[3], straw, Mat.THATCH) else m.quad(p[3], p[2], p[1], p[0], dark(straw, 0.3f), Mat.THATCH) }
    val zf = bd / 2 - 0.3f; m.quad(p3(-0.65f, b, zf), p3(0.65f, b, zf), p3(0.65f, b + 1.9f, zf), p3(-0.65f, b + 1.9f, zf), if (lit) glow(seed) else dark(tone.beam, 0.4f), if (lit) Mat.LIT else 0f, 1f, 1f); for (i in 0..1) m.block(0f, d / 2 + 0.55f + (1 - i) * 0.3f, 1.8f, 0.34f, 0f, b * (i + 1) / 2, pale(stone, 0.15f), Mat.STONE)
    for (i in 0..10) m.ball(-w * 0.3f + i * w * 0.06f, b + 2.3f - kotlin.math.abs(sin(i * 0.94f)) * 0.12f, d / 2 + 0.2f, 0.1f, 0.08f, 0.1f, tone.cloth[(i + seed) and 3], Mat.PAINTED, 6); m.at(w / 2 - 0.3f, d / 2 - 0.2f, 0.4f) { ball(0f, 1.5f, 0f, 0.3f, 1.5f, 0.07f, c, Mat.PAINTED, 14); ball(0f, 1.5f, 0.01f, 0.07f, 1.42f, 0.07f, pale(c, 0.6f), Mat.PAINTED, 10) } }

private fun Builder.shutter(w: Float, d: Float, floors: Int, wall: Color, roof: Color, c: Color, lit: Boolean, seed: Int, grand: Boolean) { val n = minOf(floors, 2); val b = 0.55f; val y = b + n * 2.75f; val white = Color(0xFFFAF6EC); val porch = 1.5f; val bd = d - porch
    for (x in listOf(-1f, 0f, 1f)) for (z in listOf(-1f, 0f, 1f)) m.block(x * (w / 2 - 0.35f), z * (d / 2 - 0.35f), 0.55f, 0.55f, 0f, b, stone, Mat.STONE); m.block(0f, 0f, w + 0.1f, d + 0.1f, b - 0.14f, b, pale(tone.beam, 0.05f), Mat.PLANKS, floor = true); m.block(0f, -porch / 2, w, bd, b, y, wall, Mat.PLANKS)
    // Boards one over the other, white at the corners.
    for (s in 0..3) { var v = b + 0.3f; while (v < y - 0.1f) { m.at(0f, -porch / 2) { this@shutter.slab(s, w, bd, -(if (s < 2) w else bd) / 2, v, (if (s < 2) w else bd) / 2, v + 0.05f, 0.03f, dark(wall, 0.12f)) }; v += 0.32f } }; for (q in listOf(-1f, 1f)) for (z in listOf(-porch / 2 - bd / 2, -porch / 2 + bd / 2)) m.block(q * w / 2, z, 0.22f, 0.22f, b, y, white)
    for (f in 0 until n) { val g = b + f * 2.75f; val k = if (w > 9f) 6 else 4; for (i in 0 until k) { val x = (i - (k - 1) / 2f) * (w - 0.3f) / (k - 1); m.block(x, d / 2 - 0.12f, 0.15f, 0.15f, g, g + 2.6f, white)
            // Lace of wood under the eaves.
            if (i < k - 1) for (j in 0..5) { val t = (j + 0.5f) / 6f; m.ball(x + t * (w - 0.3f) / (k - 1), g + 2.55f - (kotlin.math.abs(t - 0.5f) * 0.5f) * 1f, d / 2 - 0.12f, 0.12f, 0.12f, 0.03f, white, n = 7) } }
        for (i in 0..26) { val x = (i / 26f - 0.5f) * (w - 0.3f); if (f == 0 && kotlin.math.abs(x) < 0.85f) continue; m.block(x, d / 2 - 0.12f, 0.05f, 0.05f, g, g + 0.8f, white) }; for (q in listOf(-1f, 1f)) m.block(q * (w / 4 + 0.35f), d / 2 - 0.12f, w / 2 - 0.85f, 0.08f, g + 0.8f, g + 0.88f, white, floor = true); m.block(0f, d / 2 - porch / 2, w + 0.2f, porch, g + 2.62f, g + 2.75f, white, floor = true)
        m.at(0f, -porch / 2) { for (q in if (w > 9f) listOf(-0.36f, -0.2f, 0.2f, 0.36f) else listOf(-0.32f, 0.32f)) this@shutter.window(0, w, bd, q * w, g + 0.75f, lit && (seed + f) % 3 != 0, seed, c, 0.75f, 1.35f, frame = white); for (s in 1..3) for (q in listOf(-0.24f, 0.24f)) this@shutter.window(s, w, bd, q * bd, g + 0.8f, lit, seed + s, c, 0.7f, 1.2f, frame = white) } }
    m.at(0f, 0f, y = 0f) { this@shutter.gable(w, d, y, w / 2 * (if (w > 9f) 0.62f else 0.95f), roof, Mat.PLANKS, wall, Mat.PLANKS, 0.4f, 0.12f) }; m.at(0f, d / 2, y = y + w * 0.13f) { ball(0f, 0.2f, 0.02f, 0.45f, 0.45f, 0.08f, white, n = 14); ball(0f, 0.2f, 0.06f, 0.33f, 0.33f, 0.08f, c, Mat.PAINTED, 14) }
    if (grand) m.at(0f, 0f, y = y + w / 2 * 0.62f) { block(0f, 0f, 2.4f, 2.4f, -1.2f, 2.2f, white, Mat.PLANKS); this@shutter.hip(2.4f, 2.4f, 2.36f, 1.7f, 0.4f, roof, Mat.PLANKS); ball(0f, 1.1f, 1.2f, 0.7f, 0.7f, 0.08f, Color(0xFFFFE7B0), Mat.PAINTED, 18); block(0f, 1.3f, 0.06f, 0.06f, 1.1f, 1.65f, Color(0xFF2A2A30)); block(0.18f, 1.3f, 0.36f, 0.06f, 1.08f, 1.14f, Color(0xFF2A2A30)) }
    m.at(0f, -porch / 2) { this@shutter.door(0, w, bd, 0f, 1.1f, b + 2.1f, dark(c, 0.15f), false) }; for (i in 0..1) m.block(0f, d / 2 + 0.45f - i * 0.25f, 1.5f, 0.3f, 0f, b * (i + 1) / 2 - 0.05f, pale(stone), Mat.STONE); pot(w / 2 + 0.2f, d / 2 + 0.4f, 1.1f, seed) }
