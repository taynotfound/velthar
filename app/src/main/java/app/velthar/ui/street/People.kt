package app.velthar.ui.street

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.velthar.ui.Figure
import app.velthar.ui.street.Mesh.Companion.p3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** Who there is: every one of these has a body, clothes and hair of their own. [tall] is relative to 1.75 m; [grey]: grey hair. */
internal enum class Folk(val tall: Float, val female: Boolean?, val grey: Boolean = false) {
    MAN(1f, false), WOMAN(0.95f, true), ROVER(0.99f, null), RANGER(0.96f, true), KEEPER(1f, false), COOK(0.94f, true), FARMER(1.01f, false), SMITH(1.05f, false), GUARD(1.04f, null),
    ELDER(0.95f, false, true), GRANNY(0.89f, true, true), MAGE(1.01f, null), NOBLE(1.03f, false), CHILD(0.68f, null), CITY_MAN(1.02f, false), CITY_WOMAN(0.97f, true), LADY(1f, true)
}

/** What the words can add to a body. */
internal enum class Extra { HOOD, HAT, POINTED, HELMET, SHORT, LONG, BEARD, HORNS, EARS, FOX, WOLF, LIZARD, TUSKS, SMALL_HORNS, SMALL_EARS, SMALL_FOX;
    /** The same for the larger head of someone small. */
    val small get() = when (this) { HORNS -> SMALL_HORNS; EARS -> SMALL_EARS; FOX -> SMALL_FOX; else -> null } }

/** Beings no taller than a child. */
internal val SMALL = Regex("gremlin|goblin|kobold|wichtel|\\bimp\\b|\\bfee\\b|\\bfairy|heinzelm")
private val FEMALE = Regex("♀|👩|👵|👧|👸|\\bfrau|\\bwoman|\\bfemale|weiblich|mädchen|\\bgirl|\\blady|\\bdame\\b|\\bshe\\b|schwester|\\bsister|mutter|\\bmother|königin|queen|hexe|witch|\\w{3,}erin\\b|\\bher\\b|\\bsie\\b")
private val MALE = Regex("♂|👨|👴|👦|🤴|\\bmann\\b|\\bman\\b|\\bmale\\b|männlich|\\bjunge\\b|\\bboy\\b|\\bherr\\b|\\bhe\\b|\\ber\\b|\\bhis\\b|bruder|\\bbrother|\\bvater|\\bfather|könig\\b|\\bking\\b")

/** Which body suits [words]: a job, a face, a description, German or English. [h] decides where they leave it open. */
internal fun folkOf(words: String, h: Int, world: String, more: String = ""): Folk {
    val s = words.lowercase(); fun has(r: String) = Regex(r).containsMatchIn(s)
    val said = s.takeIf { FEMALE.containsMatchIn(it) || MALE.containsMatchIn(it) } ?: more.lowercase()
    val her = FEMALE.find(said)?.range?.first; val him = MALE.find(said)?.range?.first
    val f = if (her != null && (him == null || her < him)) true else if (him != null) false else h % 2 == 0; val city = world == "neonia"
    return when {
        SMALL.containsMatchIn(s) -> Folk.CHILD
        has("👧|👦|🧒|\\b(ein|kleines) kind\\b|\\bchild\\b|kleines mädchen|kleiner junge|little (girl|boy)") -> Folk.CHILD
        has("👵|👴|🧓|\\balte[rs]?\\b (mann|frau)|greis|\\bold (man|woman)|\\belderly|großmutter|großvater|grandm|grandf") -> if (f) Folk.GRANNY else Folk.ELDER
        has("💂|👮|wache|wächter|\\bguard|ritter|knight|paladin|soldat|soldier|söldner|mercenary|krieger|warrior|kettenhemd|chainmail|schildmaid|shieldmaiden") -> Folk.GUARD
        has("🧙|magier|zauber|hexe|witch|wizard|\\bmage\\b|sorcer|runen|\\brune|alchemi|orakel|oracle|priester|priest") -> Folk.MAGE
        city -> if (f) Folk.CITY_WOMAN else Folk.CITY_MAN
        has("🍳|\\bwirt|innkeep|\\bkoch|\\bcook|bäcker|baker") -> if (f) Folk.COOK else Folk.KEEPER
        has("🔧|🏭|schmied|smith|handwerk|zunft|guild") -> if (f) Folk.RANGER else Folk.SMITH
        has("🌾|bauer|bäuer|farmer|händler|merchant|gärtner|garden") -> if (f) Folk.WOMAN else Folk.FARMER
        has("waldläufer|ranger|jäger|hunter|dieb|thief|rogue|abenteu|adventur|barde|bard\\b|kämpfer|fighter|reise|travel|kapitän|captain") -> if (f) Folk.RANGER else Folk.ROVER
        has("🤴|adel|adlig|aristo|elegant|noble|\\blord|\\bprinz|prince\\b|graf\\b|baron|händlerfürst|richter|judge") && !f -> Folk.NOBLE
        has("elegant|adel|adlig|aristo|noble|\\blady|gräfin|countess|prinzessin|princess|königin|queen|dämon|demon|vampir") && f -> Folk.LADY
        f -> listOf(Folk.WOMAN, Folk.RANGER, Folk.WOMAN, Folk.COOK)[h / 2 % 4]
        else -> listOf(Folk.MAN, Folk.FARMER, Folk.ROVER, Folk.MAN, Folk.NOBLE)[h / 2 % 5]
    }
}
internal fun folkOf(f: Figure?, h: Int, world: String): Folk {
    val c = f?.character
    if (f == null) return if (world == "neonia") listOf(Folk.CITY_MAN, Folk.CITY_WOMAN)[h % 2] else listOf(Folk.WOMAN, Folk.MAN, Folk.FARMER, Folk.COOK, Folk.CHILD, Folk.ELDER, Folk.RANGER, Folk.SMITH, Folk.GRANNY, Folk.NOBLE)[h % 10]
    val folk = folkOf(if (c != null) dressWords(c) else f.face + " " + f.about.substringBefore(", "), h, world, c?.let(::aboutWords).orEmpty())
    return if (c == null) folk else wearing(folk, wornOf(c), folk.female ?: herOf(dressWords(c), aboutWords(c)) ?: (h % 2 == 0))
}
/** The same for somebody on the street. */
internal fun herOf(f: Figure?): Boolean? = f?.character?.let { herOf(dressWords(it), aboutWords(it)) } ?: f?.let { herOf(it.face + " " + it.about.substringBefore(", "), "") }
/** A woman (true), a man, or not said. */
private fun herOf(words: String, more: String): Boolean? { val s = words.lowercase(); val said = s.takeIf { FEMALE.containsMatchIn(it) || MALE.containsMatchIn(it) } ?: more.lowercase(); val her = FEMALE.find(said)?.range?.first; val him = MALE.find(said)?.range?.first
    return if (her != null && (him == null || her < him)) true else if (him != null) false else null }
/** The body in the clothes of [outfit]: a knight in a dress wears no plates. Who is small or old keeps their own. */
internal fun wearing(folk: Folk, outfit: String, her: Boolean): Folk { if (outfit.isBlank() || folk == Folk.CHILD || folk.grey) return folk; val s = outfit.lowercase(); fun has(r: String) = Regex(r).containsMatchIn(s)
    return when {
        has("rüstung|harnisch|kettenhemd|kettenpanzer|brustpanzer|plattenpanzer|armou?r\\b|chainmail|breastplate") -> Folk.GUARD
        has("hoodie|kapuzenpull|jeans|t-shirt|sneaker|turnschuh|bomberjacke|jogging|tracksuit") -> if (her) Folk.CITY_WOMAN else Folk.CITY_MAN
        has("\\brobe|zauberrobe|talar|kutte|priestergewand|zaubergewand") -> Folk.MAGE
        has("\\bgown|abendkleid|ballkleid") -> if (her) Folk.LADY else Folk.NOBLE
        has("schürze|apron") -> if (her) Folk.COOK else Folk.KEEPER
        has("anzug|gehrock|brokat|frack|wams|brocade|tailcoat|frock coat|\\bsuit\\b|doublet") && !has("leder|leather") -> if (her) Folk.RANGER else Folk.NOBLE
        has("kleid(er)?\\b|\\brock\\b|bluse|dress\\b|skirt|blouse") && her -> Folk.LADY
        has("mantel|umhang|jacke|weste|leder|wams|\\bcoat|cloak|jacket|vest\\b|leather|jerkin") -> if (her) Folk.RANGER else Folk.ROVER
        has("hemd|tunika|kleid(er)?\\b|shirt|tunic|dress\\b|bluse|blouse") -> if (her) Folk.WOMAN else Folk.MAN
        else -> folk } }

/** What the models have no part for, made of smooth surfaces and measured for a head 1.75 m up; [Cast] fits it to the large ones. */
internal class Worn private constructor() {
    private val m = Mesh(); private val far = false
    private val leather = Color(0xFF6B4A2C)
    private fun head(block: () -> Unit) = m.at(0f, 0f, 0f, NECK * (1f - SCALE), SCALE) { block() }
    private fun surf(sides: Int, steps: Int, part: Float, mat: Float, from: Float = 0f, to: Float = Mesh.TAU, v: Float = 0f, tint: (Float, Float) -> Color, at: (Float, Float) -> FloatArray) {
        val n = if (far) (sides * 0.5f).toInt().coerceAtLeast(5) else sides; val rows = if (far) (steps * 0.5f).toInt().coerceAtLeast(if (steps < 3) 1 else 3) else steps
        val e = 1e-3f; class P(val p: FloatArray, val n: FloatArray, val c: Color)
        val g = Array(rows + 1) { r -> Array(n + 1) { i -> val t = r / rows.toFloat(); val a = from + (to - from) * i / n; val p = at(t, a); val t0 = (t - e).coerceAtLeast(0f); val t1 = (t + e).coerceAtMost(1f)
            val x = at(t, a - e); val y = at(t, a + e); val u = at(t0, a); val w = at(t1, a); val ax = y[0] - x[0]; val ay = y[1] - x[1]; val az = y[2] - x[2]; val bx = w[0] - u[0]; val by = w[1] - u[1]; val bz = w[2] - u[2]
            var nx = ay * bz - az * by; var ny = az * bx - ax * bz; var nz = ax * by - ay * bx; val l = sqrt(nx * nx + ny * ny + nz * nz); if (l < 1e-12f) { nx = 0f; ny = if (t > 0.5f) 1f else -1f; nz = 0f } else { nx /= l; ny /= l; nz /= l }
            if (nx * sin(a) + nz * cos(a) < 0f) { nx = -nx; ny = -ny; nz = -nz }; P(p, floatArrayOf(nx, ny, nz), tint(t, a)) } }
        fun put(q: P) = m.raw(q.p[0], q.p[1], q.p[2], q.n[0], q.n[1], q.n[2], q.c, part, v, mat)
        for (r in 0 until rows) for (i in 0 until n) { val a = g[r][i]; val b = g[r][i + 1]; val c = g[r + 1][i + 1]; val d = g[r + 1][i]; put(a); put(b); put(c); put(a); put(c); put(d) }
    }
    private fun loft(part: Float, mat: Float, c: Color, vararg rings: FloatArray, n: Int = 14, from: Float = 0f, to: Float = Mesh.TAU, fold: Float = 0f, folds: Int = 9, fine: Int = if (rings.size < 3) 1 else 2, v: Float = 0f) =
        surf(n, (rings.size - 1) * fine, part, mat, from, to, v, tint = { t, a -> if (fold == 0f) c else dark(c, 0.16f * (0.5f - 0.5f * sin(a * folds)) * (1f - t)) }) { t, a -> val r = along(rings, t); val k = 1f + fold * sin(a * folds) * (1f - t); p3(r[1] + sin(a) * r[3] * k, r[0], r[2] + cos(a) * r[4] * k) }
    private fun along(q: Array<out FloatArray>, t: Float): FloatArray { val f = (t * (q.size - 1)).coerceIn(0f, q.size - 1f); val i = f.toInt().coerceAtMost(q.size - 2); val u = f - i; val a = q[max(i - 1, 0)]; val b = q[i]; val c = q[i + 1]; val d = q[(i + 2).coerceAtMost(q.size - 1)]
        return FloatArray(5) { k -> val lo = minOf(b[k], c[k]); val hi = maxOf(b[k], c[k]); val v = 0.5f * (2 * b[k] + (c[k] - a[k]) * u + (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * u * u + (3 * b[k] - a[k] - 3 * c[k] + d[k]) * u * u * u); if (k > 2) v.coerceIn(lo * 0.96f, hi * 1.04f) else v } }
    private fun r(y: Float, x: Float, z: Float, rx: Float, rz: Float = rx) = floatArrayOf(y, x, z, rx, rz)
    private fun blob(x: Float, y: Float, z: Float, rx: Float, ry: Float, rz: Float, c: Color, mat: Float = 0f, part: Float = 0f, n: Int = 8, v: Float = 0f) = if (far && maxOf(rx, ry, rz) < 0.0115f) Unit else
        surf(n, (n * 0.7f).toInt().coerceAtLeast(4), part, mat, v = v, tint = { _, _ -> c }) { t, a -> val q = (0.02f + 0.96f * t) * PI.toFloat(); p3(x + sin(q) * sin(a) * rx, y - cos(q) * ry, z + sin(q) * cos(a) * rz) }
    private fun hat(part: Float) {
        loft(part, 0f, leather, r(1.705f, 0f, -0.005f, 0.215f, 0.215f), r(1.697f, 0f, -0.005f, 0.16f, 0.165f), r(1.7f, 0f, -0.005f, 0.112f, 0.125f), n = 26); loft(part, 0f, leather, r(1.7f, 0f, -0.005f, 0.108f, 0.122f), r(1.76f, 0f, -0.007f, 0.098f, 0.11f), r(1.8f, 0f, -0.01f, 0.075f, 0.087f), r(1.803f, 0f, -0.01f, 0.01f, 0.01f), n = 20); loft(part, 0f, DYE[0], r(1.702f, 0f, -0.005f, 0.111f, 0.125f), r(1.724f, 0f, -0.005f, 0.109f, 0.122f), n = 20) }
    private fun spike(mat: Float, wide: Float, flat: Float, tint: (Float, Float) -> Color, vararg q: FloatArray) = surf(10, 12, 5f, mat, tint = tint) { t, a -> val p = along(q, t); val w = wide * (1f - t * t).coerceAtLeast(0f); val n = along(q, (t + 0.04f).coerceAtMost(1f)); val o = along(q, (t - 0.04f).coerceAtLeast(0f)); val dx = n[0] - o[0]; val dy = n[1] - o[1]; val l = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-4f)
        p3(p[0] - dy / l * sin(a) * w, p[1] + dx / l * sin(a) * w, p[2] + cos(a) * w * flat) }
    private fun pt(x: Float, y: Float, z: Float) = floatArrayOf(x, y, z, 0f, 0f)
    private fun horns() = head { for (q in listOf(-1f, 1f)) spike(0f, 0.021f, 1f, { t, _ -> dark(Color(0xFF4A3E44), 0.35f * (0.5f + 0.5f * cos(t * 44f)) * (1f - t)) }, pt(q * 0.05f, 1.71f, 0.045f), pt(q * 0.082f, 1.775f, 0.05f), pt(q * 0.112f, 1.835f, 0.012f), pt(q * 0.1f, 1.9f, -0.03f), pt(q * 0.07f, 1.945f, -0.035f)) }
    private fun ears(k: Float) = head { for (q in listOf(-1f, 1f)) spike(Mat.SKIN, 0.024f * k, 0.4f, { t, a -> if (cos(a) > 0.2f) dark(LIME, 0.16f * (1f - t)) else LIME }, pt(q * 0.082f, 1.603f, 0f), pt(q * (0.082f + 0.026f * k), 1.603f + 0.019f * k, -0.012f), pt(q * (0.082f + 0.06f * k), 1.603f + 0.049f * k, -0.03f), pt(q * (0.082f + 0.094f * k), 1.603f + 0.087f * k, -0.045f)) }
    private fun foxEars() = head { for (q in listOf(-1f, 1f)) { spike(Mat.HAIR, 0.037f, 0.45f, { t, _ -> dark(LIME, 0.35f * t) }, pt(q * 0.056f, 1.715f, 0.012f), pt(q * 0.064f, 1.775f, 0.012f), pt(q * 0.076f, 1.855f, 0.006f)); spike(0f, 0.022f, 0.4f, { _, _ -> Color(0xFFE8C9B8) }, pt(q * 0.057f, 1.725f, 0.022f), pt(q * 0.064f, 1.775f, 0.022f), pt(q * 0.074f, 1.83f, 0.014f)) } }
    private fun tusks() = head { for (q in listOf(-1f, 1f)) spike(0f, 0.0062f, 1f, { t, _ -> dark(Color(0xFFF3EAD3), 0.2f * (1f - t)) }, pt(q * 0.0225f, 1.536f, 0.094f), pt(q * 0.0255f, 1.553f, 0.108f), pt(q * 0.0265f, 1.575f, 0.112f)) }
    companion object { private const val NECK = 1.47f; private const val SCALE = 1.24f
        fun of(e: Extra): FloatArray { val w = Worn(); when (e) { Extra.HAT -> w.head { w.hat(5f) }; Extra.HORNS -> w.horns(); Extra.EARS -> w.ears(1f); Extra.FOX -> w.foxEars(); else -> w.tusks() }; return w.m.trimmed() } }
}
