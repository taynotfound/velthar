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
    ELDER(0.95f, false, true), GRANNY(0.89f, true, true), MAGE(1.01f, null), NOBLE(1.03f, false), CHILD(0.68f, null), CITY_MAN(1.02f, false), CITY_WOMAN(0.97f, true)
}

/** What the words can add to a body. */
internal enum class Extra { HOOD, HAT, POINTED, HELMET, SHORT, LONG, BEARD, HORNS, EARS, FOX, WOLF, LIZARD, TUSKS, SMALL_HORNS, SMALL_EARS, SMALL_FOX;
    /** The same for the larger head of someone small. */
    val small get() = when (this) { HORNS -> SMALL_HORNS; EARS -> SMALL_EARS; FOX -> SMALL_FOX; else -> null } }

/** Beings no taller than a child. */
internal val SMALL = Regex("gremlin|goblin|kobold|wichtel|\\bimp\\b|\\bfee\\b|\\bfairy|heinzelm")
private val FEMALE = Regex("👩|👵|👧|👸|\\bfrau|\\bwoman|\\bfemale|weiblich|mädchen|\\bgirl|\\blady|\\bdame\\b|\\bshe\\b|schwester|\\bsister|mutter|\\bmother|königin|queen|hexe|witch|\\w{3,}erin\\b|\\bher\\b|\\bsie\\b")
private val MALE = Regex("👨|👴|👦|🤴|\\bmann\\b|\\bman\\b|\\bmale\\b|männlich|\\bjunge\\b|\\bboy\\b|\\bherr\\b|\\bhe\\b|\\ber\\b|\\bhis\\b|bruder|\\bbrother|\\bvater|\\bfather|könig\\b|\\bking\\b")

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
        has("elegant|adel|adlig|aristo|noble|\\blady|gräfin|countess|prinzessin|princess|königin|queen|dämon|demon|vampir") && f -> Folk.MAGE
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
        has("\\brobe|zauberrobe|talar|kutte|priestergewand|zaubergewand|\\bgown|abendkleid|ballkleid") -> Folk.MAGE
        has("schürze|apron") -> if (her) Folk.COOK else Folk.KEEPER
        has("anzug|gehrock|brokat|frack|wams|brocade|tailcoat|frock coat|\\bsuit\\b|doublet") && !has("leder|leather") -> if (her) Folk.RANGER else Folk.NOBLE
        has("kleid(er)?\\b|\\brock\\b|bluse|dress\\b|skirt|blouse") && her -> Folk.WOMAN
        has("mantel|umhang|jacke|weste|leder|wams|\\bcoat|cloak|jacket|vest\\b|leather|jerkin") -> if (her) Folk.RANGER else Folk.ROVER
        has("hemd|tunika|kleid(er)?\\b|shirt|tunic|dress\\b|bluse|blouse") -> if (her) Folk.WOMAN else Folk.MAN
        else -> folk } }

/**
 * Bodies made of smooth surfaces, 1.75 m tall. The texture coordinate u says which limb a corner belongs to, for the shader:
 * 1, 2 legs · 3, 4 arms · 5 head and what is worn on it · 6 eyes (v: how high) · 7, 8 legs under a long skirt · 9 a cloak · 15 the modelled face, 16 the head for a drawn one · 17 drawn locks of their own hair · 20 their own hair, which goes when they wear another.
 * [far]: a lighter one for people further off.
 */
internal class PersonMesh(private val who: Folk, private val far: Boolean = false) {
    private val m = Mesh(); private var headScale = if (who == Folk.CHILD) 1.62f else 1.24f
    private val linen = Color(0xFFEADFC8); private val leather = Color(0xFF6B4A2C); private val boot = Color(0xFF45301F); private val trousers = Color(0xFF4E4A48); private val steel = Color(0xFFA9B0B6)

    /** A surface over t (0..1) and the angle a (0 in front, going to +x); normals come from the neighbours. */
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
    /** A smooth body through [rings] of y, x, z, rx, rz; [fold]: how deep the cloth falls in folds at the first ring. */
    private fun loft(part: Float, mat: Float, c: Color, vararg rings: FloatArray, n: Int = 14, from: Float = 0f, to: Float = Mesh.TAU, fold: Float = 0f, folds: Int = 9, fine: Int = if (rings.size < 3) 1 else 2, v: Float = 0f) =
        surf(n, (rings.size - 1) * fine, part, mat, from, to, v, tint = { t, a -> if (fold == 0f) c else dark(c, 0.16f * (0.5f - 0.5f * sin(a * folds)) * (1f - t)) }) { t, a -> val r = along(rings, t); val k = 1f + fold * sin(a * folds) * (1f - t); p3(r[1] + sin(a) * r[3] * k, r[0], r[2] + cos(a) * r[4] * k) }
    private fun along(q: Array<out FloatArray>, t: Float): FloatArray { val f = (t * (q.size - 1)).coerceIn(0f, q.size - 1f); val i = f.toInt().coerceAtMost(q.size - 2); val u = f - i; val a = q[max(i - 1, 0)]; val b = q[i]; val c = q[i + 1]; val d = q[(i + 2).coerceAtMost(q.size - 1)]
        return FloatArray(5) { k -> val lo = minOf(b[k], c[k]); val hi = maxOf(b[k], c[k]); val v = 0.5f * (2 * b[k] + (c[k] - a[k]) * u + (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * u * u + (3 * b[k] - a[k] - 3 * c[k] + d[k]) * u * u * u); if (k > 2) v.coerceIn(lo * 0.96f, hi * 1.04f) else v } }
    private fun r(y: Float, x: Float, z: Float, rx: Float, rz: Float = rx) = floatArrayOf(y, x, z, rx, rz)
    private fun blob(x: Float, y: Float, z: Float, rx: Float, ry: Float, rz: Float, c: Color, mat: Float = 0f, part: Float = 0f, n: Int = 8, v: Float = 0f) = if (far && maxOf(rx, ry, rz) < 0.0115f) Unit else
        surf(n, (n * 0.7f).toInt().coerceAtLeast(4), part, mat, v = v, tint = { _, _ -> c }) { t, a -> val q = (0.02f + 0.96f * t) * PI.toFloat(); p3(x + sin(q) * sin(a) * rx, y - cos(q) * ry, z + sin(q) * cos(a) * rz) }

    private val BROW = 1.69f; private val CROWN = 1.778f     // where the hair begins to close over the head, and how high it goes
    // ---- the head, drawn at its natural size and then made a little larger
    private val skull = arrayOf(r(1.488f, 0f, 0.036f, 0.024f, 0.024f), r(1.502f, 0f, 0.032f, 0.047f, 0.05f), r(1.535f, 0f, 0.018f, 0.071f, 0.079f), r(1.585f, 0f, 0.006f, 0.085f, 0.097f), r(1.64f, 0f, -0.003f, 0.091f, 0.105f), r(1.69f, 0f, -0.008f, 0.084f, 0.097f), r(1.726f, 0f, -0.012f, 0.058f, 0.068f), r(1.744f, 0f, -0.012f, 0.012f, 0.014f))
    private fun ring(y: Float): FloatArray { val i = (0 until skull.size - 2).lastOrNull { skull[it][0] <= y } ?: 0; val a = skull[i]; val b = skull[i + 1]; val u = ((y - a[0]) / (b[0] - a[0])).coerceIn(0f, 1f); return FloatArray(5) { a[it] + (b[it] - a[it]) * u } }
    private fun face(x: Float, y: Float): Float { val q = ring(y); return q[2] + q[4] * sqrt((1f - (x / q[3]) * (x / q[3])).coerceAtLeast(0f)) }
    private fun head(block: () -> Unit) = m.at(0f, if (who == Folk.ELDER || who == Folk.GRANNY) 0.035f else 0f, 0f, NECK * (1f - headScale), headScale) { block() }
    private fun headAndFace(female: Boolean, old: Boolean) = head {
        loft(15f, Mat.SKIN, LIME, *skull, n = 28)
        // For the drawn worlds: a smooth head with a small chin; the shader paints the face. v says how large it is, and who.
        val q = headScale + (if (female) 10f else 0f) + (if (old) 20f else 0f); val jaw = if (female) 0.9f else 1.06f
        loft(16f, Mat.SKIN, LIME, r(1.49f, 0f, 0.05f, 0.016f * jaw, 0.022f), r(1.499f, 0f, 0.044f, 0.031f * jaw, 0.043f), r(1.52f, 0f, 0.03f, 0.052f * jaw, 0.063f), r(1.552f, 0f, 0.013f, 0.069f * jaw, 0.083f), r(1.59f, 0f, 0.004f, 0.081f, 0.096f), r(1.64f, 0f, -0.003f, 0.089f, 0.105f), r(1.69f, 0f, -0.008f, 0.084f, 0.097f), r(1.726f, 0f, -0.012f, 0.058f, 0.068f), r(1.744f, 0f, -0.012f, 0.012f, 0.014f), n = 24, v = q)
        loft(16f, Mat.SKIN, LIME, r(1.5695f, 0f, 0.094f, 0.004f, 0.006f), r(1.575f, 0f, 0.098f, 0.0085f, 0.0145f), r(1.59f, 0f, 0.096f, 0.0062f, 0.011f), r(1.618f, 0f, 0.092f, 0.004f, 0.009f), n = 10, v = q)
        val lash = Color(0xFF2B1E18); val eye = 1.612f; val v = NECK + (eye - NECK) * headScale
        for (q in listOf(-1f, 1f)) {
            val x = q * 0.037f; val z = face(x, eye)
            blob(x, eye, z - 0.007f, 0.0205f, if (female) 0.0185f else 0.017f, 0.0115f, Color(0xFFFBF8F2), 0f, 6f, if (far) 8 else 14, v); blob(x - q * 0.001f, eye - 0.0005f, z + 0.0005f, 0.0132f, 0.0146f, 0.0062f, listOf(Color(0xFF5B3A22), Color(0xFF3E6A8A), Color(0xFF4F7146))[who.ordinal % 3], 0f, 6f, if (far) 8 else 16, v); blob(x - q * 0.001f, eye - 0.0005f, z + 0.0045f, 0.0068f, 0.0078f, 0.0035f, Color(0xFF17110E), 0f, 6f, if (far) 6 else 12, v); blob(x + 0.0044f, eye + 0.0046f, z + 0.0068f, 0.0032f, 0.0034f, 0.0022f, Color.White, 0f, 6f, 6, v)
            // The lid lies over the top of the eye, the lashes along its edge.
            val lid = if (female) 0.0185f else 0.0165f; if (!far) blob(x, eye + lid, z - 0.0078f, 0.0228f, 0.0118f, 0.0148f, pale(LIME, 0.02f), Mat.SKIN, 15f, 14)
            val thick = if (female) 0.0021f else 0.0013f; surf(6, 10, 15f, 0f, tint = { _, _ -> lash }) { t, a -> val u = t * 2f - 1f; val k = sqrt(1f - u * u * 0.96f); val w = thick * (0.35f + 0.65f * k) * (if (u * q > 0.3f && female) 1.35f else 1f)
                p3(x + u * 0.0224f, eye + (if (far) 0.013f else if (female) 0.0152f else 0.0134f) * k + (if (u * q > 0f) 0.0016f * u * q else 0f) + sin(a) * w, z - 0.0066f + 0.0136f * k + cos(a) * w) }
            stroke(15f, Mat.HAIR, dark(LIME, 0.22f), 0.0035f, 0.0008f, floatArrayOf(q * 0.0155f, 1.6405f, if (female) 0.0022f else 0.0042f), floatArrayOf(q * 0.038f, 1.6525f, if (female) 0.0034f else 0.0062f), floatArrayOf(q * 0.0605f, 1.636f, 0.0004f), v = 31f)
            blob(q * 0.089f, 1.603f, -0.004f, 0.012f, 0.025f, 0.016f, LIME, Mat.SKIN, 15f, 8)
            if (old) blob(q * 0.037f, 1.59f, face(q * 0.037f, 1.59f) - 0.002f, 0.016f, 0.0022f, 0.003f, dark(LIME, 0.2f), Mat.SKIN, 15f, 6)
        }
        loft(15f, Mat.SKIN, pale(LIME, 0.04f), r(1.571f, 0f, 0.1f, 0.0125f, 0.012f), r(1.579f, 0f, 0.108f, 0.0145f, 0.0165f), r(1.592f, 0f, 0.1025f, 0.0095f, 0.0135f), r(1.622f, 0f, 0.0945f, 0.006f, 0.009f), n = 16, fine = 3)
        if (!far) for (q in listOf(-1f, 1f)) { blob(q * 0.0118f, 1.5755f, 0.1015f, 0.0062f, 0.0062f, 0.0095f, pale(LIME, 0.02f), Mat.SKIN, 15f, 10); blob(q * 0.0062f, 1.5698f, 0.1105f, 0.0034f, 0.0014f, 0.0042f, dark(LIME, 0.62f), 0f, 15f, 8) }
        val lip = if (female) Color(0xFFB4564E) else Color(0xFF9C5A4A)
        // Between the lips: a dark line that opens when they speak (31 brows, 32 and 33 the lips, 34 what is between them; the shader moves them).
        stroke(15f, 0f, Color(0xFF3A1512), 0.0024f, 0.0004f, floatArrayOf(-0.0225f, 1.5488f, 0.0003f), floatArrayOf(0f, 1.5428f, 0.0012f), floatArrayOf(0.0225f, 1.5488f, 0.0003f), v = 34f)
        stroke(15f, 0f, dark(lip, 0.12f), 0.003f, 0.0006f, floatArrayOf(-0.0275f, 1.5505f, 0.0004f), floatArrayOf(0f, 1.5475f, 0.0066f), floatArrayOf(0.0275f, 1.5505f, 0.0004f), v = 32f)
        stroke(15f, 0f, pale(lip, 0.08f), 0.0045f, 0.0004f, floatArrayOf(-0.024f, 1.5485f, 0.0004f), floatArrayOf(0f, 1.5405f, if (female) 0.0062f else 0.0052f), floatArrayOf(0.024f, 1.5485f, 0.0004f), v = 33f)
    }

    /** A flat stroke on the face through three points of x, y, half height: brows, lips, a moustache. */
    private fun stroke(part: Float, mat: Float, c: Color, thick: Float, up: Float, vararg q: FloatArray, v: Float = 0f) = surf(8, 12, part, mat, v = v, tint = { _, _ -> c }) { t, a -> fun at(k: Int) = q[0][k] * (1 - t) * (1 - t) + 2 * t * (1 - t) * q[1][k] + t * t * q[2][k]
        val x = at(0); val h = at(2).coerceAtLeast(0.0003f); val y = at(1) + sin(a) * h; p3(x, y, face(x, y) + up + cos(a) * thick * (h / 0.004f).coerceAtMost(1f)) }
    /** Hair that hangs from the crown down to [edge] (a height for every angle), over the shoulders if it is long enough. */
    private fun dome(y: Float, puff: Float, top: Float = CROWN): FloatArray { val s = ring(y.coerceIn(1.6f, BROW)); val u = ((y - BROW) / (top - BROW)).coerceIn(0f, 1f); val k = sqrt(1f - u * u); return floatArrayOf((s[3] + puff) * k, s[2], (s[4] + puff) * k) }
    private fun mane(part: Float, puff: Float, top: Float = CROWN, waves: Int = 11, deep: Float = 0.035f, open: Float = 0f, edge: (Float) -> Float) = head {
        surf(64, 9, part, Mat.HAIR, open, Mesh.TAU - open, tint = { t, a -> dark(LIME, 0.3f * (0.5f + 0.5f * cos(a * waves + t * 2.2f)) * (0.35f + 0.65f * t)) }) { t, a ->
            val b = edge(a); val y = top - (top - b) * t * (0.35f + 0.65f * t); val w = 1f + deep * cos(a * waves + t * 2.2f) * t; val under = ((1.6f - y) / 0.22f).coerceIn(0f, 1f); val open1 = top < BROW
            val d = if (open1) { val q = ring(y.coerceIn(1.6f, 1.744f)); val o = sin((t * 6f).coerceAtMost(1f) * 1.5708f); floatArrayOf(q[3] + puff * o, q[2], q[4] + puff * o) } else dome(y, puff, top)
            p3(sin(a) * (d[0] + under * 0.018f) * w, y, d[1] + cos(a) * d[2] * w - under * 0.018f * max(0f, -cos(a))) }
    }
    /** 0 in front, 1 at the back. */
    private fun round(a: Float): Float { val b = abs(((a + PI.toFloat()) % Mesh.TAU + Mesh.TAU) % Mesh.TAU - PI.toFloat()); return b / PI.toFloat() }
    private fun step(a: Float, b: Float, x: Float): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f); return t * t * (3f - 2f * t) }
    /** Hair as it is drawn: locks that end in a point, over the forehead, before the ears and at the back. Only the drawn worlds show them. */
    private fun locks(own: Boolean, back: Float, wild: Float = 0f) = head {
        val part = if (own) 17f else 16f
        fun lock(a: Float, y0: Float, y1: Float, wide: Float, swing: Float, out: Float, shade: Float) = surf(6, 5, part, Mat.HAIR, tint = { t, _ -> dark(LIME, shade + 0.1f * t) }) { t, q ->
            val y = y0 + (y1 - y0) * t; val s = dome(y.coerceAtLeast(1.585f), 0.011f).let { floatArrayOf(0f, 0f, it[1], it[0], it[2]) }; val b = a + swing * t; val k = 1.02f + out * t * t; val w = wide * (1f - t * t).coerceAtLeast(0.02f) * (0.55f + 0.9f * t * (1f - t) + 0.3f); val d = 0.011f * (1f - t * 0.9f)
            val tx = cos(b); val tz = -sin(b); val rx = sin(b); val rz = cos(b); val u = (sin(q) * tx + cos(q) * tz) * w; val v = (sin(q) * rx + cos(q) * rz) * d
            p3(s[1] + rx * s[3] * k + tx * u + rx * v, y + 0.004f, s[2] + rz * s[4] * k + tz * u + rz * v) }
        val tips = floatArrayOf(1.628f, 1.612f, 1.634f, 1.618f, 1.645f, 1.622f, 1.636f, 1.606f)
        for (k in 0..7) { val a = -0.98f + k * 0.28f; lock(a, 1.742f, tips[k], 0.024f, if (k < 5) 0.16f else -0.2f, 0.05f + wild * 0.5f, if (k % 2 == 0) 0f else 0.12f) }
        for (q in listOf(-1f, 1f)) { lock(q * 1.3f, 1.72f, 1.535f, 0.02f, -q * 0.1f, 0.06f, 0.06f); lock(q * 1.75f, 1.72f, if (back < 1.5f) back + 0.04f else 1.55f, 0.026f, q * 0.1f, 0.08f + wild, 0.1f) }
        for (k in 0..5) lock(2.25f + k * 0.36f, 1.71f, back + (if (k % 2 == 0) 0.02f else 0f), 0.034f, if (k < 3) 0.12f else -0.12f, 0.1f + wild, if (k % 2 == 0) 0.05f else 0.16f)
        if (wild > 0f) for (k in 0..6) lock(k * 0.9f + 0.4f, 1.744f, 1.70f, 0.026f, 0.5f, 0.35f, k % 2 * 0.12f)
    }
    private fun short(part: Float) { locks(part > 19f, 1.525f, if (who.female == true) 0.05f else 0.16f); mane(part, 0.013f) { a -> val q = round(a); 1.692f - 0.07f * step(0.22f, 0.36f, q) - 0.085f * step(0.5f, 0.72f, q) + 0.006f * sin(a * 7f) }
        for (k in 0..6) tuft(part, -0.95f + k * 0.2f, 1.772f - abs(k - 3) * 0.004f, 1.7f - (k % 3) * 0.006f, 0.034f, 0.55f, if (k % 2 == 0) 0f else 0.1f) }
    /** A combed strand that lies on the crown: from [a] at the top round by [swing] to its tip. */
    private fun tuft(part: Float, a: Float, y0: Float, y1: Float, wide: Float, swing: Float, shade: Float, lift: Float = 0f) = head { surf(6, 5, part, Mat.HAIR, tint = { t, q -> dark(LIME, (shade + 0.12f * t + 0.05f * cos(q)).coerceAtLeast(0f)) }) { t, q ->
        val y = y0 + (y1 - y0) * t; val s = dome(y, 0.014f + lift * sin(t * 3.14f)); val b = a + swing * t; val w = wide * (0.35f + 1.3f * t * (1f - t) + 0.3f * (1f - t)); val d = 0.012f * (1f - t * 0.85f); val rx = sin(b); val rz = cos(b); val tx = cos(b); val tz = -sin(b); val u = (sin(q) * tx + cos(q) * tz) * w; val v = (sin(q) * rx + cos(q) * rz) * d
        p3(rx * s[0] + tx * u + rx * v, y + v * 0.5f, s[1] + rz * s[2] + tz * u + rz * v) } }
    private fun long(part: Float, to: Float = 1.3f) { locks(part > 19f, to + 0.02f); mane(part, 0.016f, waves = 13) { a -> val q = round(a); 1.69f - 0.21f * step(0.2f, 0.33f, q) - (1.487f - to) * step(0.3f, 0.62f, q) + 0.012f * sin(a * 6f) }; parted(part, down = 1.656f) }
    /** Combed to both sides from a parting: strands that lie along the hairline. */
    private fun parted(part: Float, side: Float = 0.12f, down: Float = 1.672f) { for (q in listOf(-1f, 1f)) for (k in 0..4) tuft(part, side + q * (0.02f + k * 0.05f), 1.775f - k * 0.002f, down - k * 0.011f + 0.012f, 0.026f, q * (0.62f + k * 0.1f), if (k % 2 == 0) 0.02f else 0.12f) }
    private fun bald(part: Float) = mane(part, 0.012f, 1.665f, 15, open = 1.3f) { a -> 1.662f - 0.135f * step(0.41f, 0.62f, round(a)) }
    private fun bun(part: Float) { locks(part > 19f, 1.56f); parted(part, 0f, 1.68f); mane(part, 0.014f, waves = 9) { a -> val q = round(a); 1.697f - 0.075f * step(0.2f, 0.36f, q) - 0.07f * step(0.5f, 0.75f, q) }; head { blob(0f, 1.728f, -0.1f, 0.05f, 0.046f, 0.045f, LIME, Mat.HAIR, part, 12); for (k in 0..5) blob(sin(k * 1.047f) * 0.036f, 1.728f + cos(k * 1.047f) * 0.033f, -0.115f, 0.02f, 0.02f, 0.034f, dark(LIME, 0.12f + k % 2 * 0.1f), Mat.HAIR, part, 7) } }
    private fun braid(part: Float) { locks(part > 19f, 1.55f); parted(part, -0.14f); mane(part, 0.014f, waves = 9) { a -> val q = round(a); 1.7f - 0.1f * step(0.2f, 0.34f, q) - 0.08f * step(0.5f, 0.75f, q) }; head { for (k in 0..8) blob((if (k % 2 == 0) 0.009f else -0.009f), 1.55f - k * 0.034f, -0.107f - 0.02f * sin(k * 0.35f), 0.03f - k * 0.0013f, 0.026f, 0.025f, dark(LIME, if (k % 2 == 0) 0.04f else 0.2f), Mat.HAIR, part, 8); blob(0f, 1.245f, -0.112f, 0.018f, 0.035f, 0.018f, LIME, Mat.HAIR, part, 7); blob(0f, 1.274f, -0.112f, 0.021f, 0.009f, 0.021f, DYE[0], 0f, part, 7) } }
    private fun messy(part: Float) { short(part); for (k in 0..11) { val a = k * 2.4f; tuft(part, a, 1.776f - (k % 3) * 0.008f, 1.728f - (k % 4) * 0.012f, 0.03f, 0.5f - (k % 2) * 0.9f, k % 3 * 0.08f, 0.012f) } }
    private fun beard(part: Float, down: Float) = head {
        surf(22, 8, part, Mat.HAIR, -1.75f, 1.75f, tint = { t, a -> dark(LIME, 0.12f + 0.16f * (0.5f + 0.5f * cos(a * 13f)) * t) }) { t, a -> val y0 = 1.532f + 0.07f * step(0.5f, 1.5f, abs(a)); val y1 = 1.478f - down * (0.5f + 0.5f * cos(a * 1.6f)).coerceIn(0f, 1f); val y = y0 + (y1 - y0) * t; val s = ring(y.coerceAtLeast(1.54f)); val thin = if (y < 1.5f) ((1.5f - y) / (down + 0.022f)).coerceIn(0f, 1f) else 0f
            val k = 1f - 0.75f * thin * thin; p3(sin(a) * (s[3] + 0.008f) * k, y, s[2] * (1f - thin * 0.3f) + cos(a) * (s[4] + 0.009f) * k + thin * 0.02f) }
        moustache(part) }
    private fun moustache(part: Float) { for (q in listOf(-1f, 1f)) stroke(part, Mat.HAIR, dark(LIME, 0.12f), 0.0065f, 0.001f, floatArrayOf(q * 0.0005f, 1.5625f, 0.0055f), floatArrayOf(q * 0.02f, 1.5625f, 0.0105f), floatArrayOf(q * 0.04f, 1.5445f, 0.0004f)) }
    private fun hood(part: Float) = head {
        surf(30, 9, part, Mat.CLOTH_DARK, tint = { t, a -> dark(LIME, 0.12f * (0.5f + 0.5f * cos(a * 5f)) * t) }) { t, a -> val q = round(a); val b = 1.7f - 0.24f * step(0.16f, 0.4f, q); val y = 1.782f - (1.782f - b) * t; val s = ring(y.coerceIn(1.6f, 1.744f)); val o = sin((t * 4f).coerceAtMost(1f) * 1.5708f); val k = if (y > 1.744f) o else 1f; p3(sin(a) * (s[3] + 0.032f * o) * k, y, s[2] - 0.006f + cos(a) * (s[4] + 0.034f * o) * k - 0.03f * step(0.6f, 1f, q) * o) } }
    private fun hat(part: Float) {
        loft(part, 0f, leather, r(1.705f, 0f, -0.005f, 0.215f, 0.215f), r(1.697f, 0f, -0.005f, 0.16f, 0.165f), r(1.7f, 0f, -0.005f, 0.112f, 0.125f), n = 26); loft(part, 0f, leather, r(1.7f, 0f, -0.005f, 0.108f, 0.122f), r(1.76f, 0f, -0.007f, 0.098f, 0.11f), r(1.8f, 0f, -0.01f, 0.075f, 0.087f), r(1.803f, 0f, -0.01f, 0.01f, 0.01f), n = 20); loft(part, 0f, DYE[0], r(1.702f, 0f, -0.005f, 0.111f, 0.125f), r(1.724f, 0f, -0.005f, 0.109f, 0.122f), n = 20) }
    /** A wizard's hat in the colour of what they wear: a wide, tired brim, a gilt band, a tip that has given up standing. */
    private fun pointed(part: Float) { val c = Mat.CLOTH
        surf(40, 4, part, c, tint = { t, a -> dark(LIME, 0.2f + 0.12f * cos(a * 3f) * t) }) { t, a -> val o = 0.115f + 0.125f * t; p3(sin(a) * o, 1.681f + 0.006f * t - 0.03f * t * t * (0.6f + 0.4f * cos(a * 2f)) + 0.009f * t * sin(a * 3f + 0.6f), -0.005f + cos(a) * (o + 0.012f)) }
        surf(40, 4, part, c, tint = { t, _ -> dark(LIME, 0.42f - 0.08f * t) }) { t, a -> val o = 0.24f - 0.128f * t; val u = 1f - t; p3(sin(a) * o, 1.67f + 0.012f * u - 0.03f * u * u * (0.6f + 0.4f * cos(a * 2f)) + 0.009f * u * sin(a * 3f + 0.6f), -0.005f + cos(a) * (o + 0.012f)) }
        surf(28, 16, part, c, tint = { t, a -> dark(LIME, (0.1f + 0.16f * (0.5f + 0.5f * cos(t * 23f + a)) * step(0.25f, 0.6f, t)).coerceAtLeast(0f)) }) { t, a -> val w = 0.113f * (1f - t).coerceAtLeast(0.02f) * (1f + 0.09f * sin(t * 21f) * step(0.2f, 0.5f, t)) + 0.004f; val bend = step(0.45f, 1f, t)
            p3(sin(a) * w + 0.05f * bend + 0.012f * sin(t * 9f) * t, 1.682f + 0.31f * t - 0.075f * bend * bend, -0.005f + cos(a) * w * 1.1f - 0.03f * t - 0.09f * bend) }
        loft(part, 0f, GILT, r(1.69f, 0f, -0.006f, 0.114f, 0.127f), r(1.716f, 0f, -0.008f, 0.106f, 0.118f), n = 28); blob(0f, 1.704f, 0.116f, 0.013f, 0.015f, 0.006f, Color(0xFF7FE3D0), Mat.GOLD, part, 10) }
    private fun helmet(part: Float) { loft(part, Mat.GOLD, steel, r(1.665f, 0f, -0.006f, 0.114f, 0.13f), r(1.71f, 0f, -0.007f, 0.112f, 0.128f), r(1.745f, 0f, -0.008f, 0.1f, 0.115f), r(1.776f, 0f, -0.009f, 0.074f, 0.086f), r(1.798f, 0f, -0.01f, 0.036f, 0.042f), r(1.806f, 0f, -0.01f, 0.012f, 0.014f), n = 20); loft(part, Mat.GOLD, dark(steel, 0.18f), r(1.66f, 0f, -0.006f, 0.122f, 0.138f), r(1.68f, 0f, -0.006f, 0.119f, 0.135f), n = 20); blob(0f, 1.812f, -0.01f, 0.014f, 0.02f, 0.014f, GILT, Mat.GOLD, part, 8); blob(0f, 1.645f, 0.113f, 0.0075f, 0.035f, 0.006f, dark(steel, 0.12f), Mat.GOLD, part, 8)
        for (q in listOf(-1f, 1f)) blob(q * 0.108f, 1.622f, 0.002f, 0.009f, 0.056f, 0.03f, dark(steel, 0.1f), Mat.GOLD, part, 12) }     // over the hair, not in it

    // ---- body and clothes
    private var wide = 1f; private var belly = 0f; private var bust = 0f; private var hips = 1f
    private var hem: (Float) -> Float = { 0f }       // how far out a skirt reaches in front, at a height
    private fun body(mat: Float, c: Color, neck: Boolean = true) {
        loft(0f, mat, c, r(0.84f, 0f, -0.005f, 0.15f * hips, 0.11f + belly * 0.5f), r(0.93f, 0f, -0.003f + belly * 0.35f, 0.152f * hips + belly * 0.45f, 0.11f + belly * 0.9f), r(1.06f, 0f, belly * 0.55f, (if (bust > 0f) 0.112f else 0.13f) + belly * 0.7f, 0.091f + belly), r(1.17f, 0f, belly * 0.3f, 0.142f * wide + belly * 0.35f, 0.105f + belly * 0.6f), r(1.25f, 0f, bust * 0.42f, 0.163f * wide, 0.111f + belly * 0.2f + bust * 0.42f), r(1.345f, 0f, -0.006f, 0.172f * wide, 0.095f), r(1.398f, 0f, -0.012f, 0.135f * wide, 0.078f), r(1.445f, 0f, -0.012f, 0.056f, 0.058f), n = 20)
        loft(0f, Mat.SKIN, LIME, r(1.4f, 0f, -0.012f, 0.056f, 0.056f), r(1.45f, 0f, -0.006f, 0.047f, 0.049f), r(1.53f, 0f, 0.004f, 0.049f, 0.052f), n = 12)
    }
    private fun legs(c: Color, mat: Float = 0f, high: Float = 0.3f, shoe: Color = boot, skirt: Boolean = false, plate: Float = 0f) { for ((q, p0) in listOf(1f to 1f, -1f to 2f)) { val p = if (skirt) p0 + 6f else p0; val x = q * 0.084f
        loft(p, mat, c, r(0.1f, x, -0.012f, 0.044f), r(0.3f, x, -0.018f, 0.058f), r(0.47f, x, 0f, 0.058f, 0.06f), r(0.52f, x, 0.002f, 0.062f, 0.064f), r(0.72f, x, 0f, 0.079f, 0.084f), r(0.92f, x * 0.94f, -0.004f, 0.086f, 0.098f), n = 12)
        loft(p, plate, shoe, r(0.04f, x, -0.014f, 0.045f, 0.05f), r(0.12f, x, -0.014f, 0.05f, 0.054f), r(high, x, -0.016f, 0.068f, 0.07f), n = 12); loft(p, plate, dark(shoe, 0.18f), r(high - 0.035f, x, -0.016f, 0.071f, 0.073f), r(high + 0.004f, x, -0.016f, 0.073f, 0.075f), n = 12)
        blob(x + q * 0.004f, 0.045f, 0.045f, 0.05f, 0.047f, 0.115f, shoe, plate, p, 12) } }
    /** [sleeve]: how far down the cloth goes, 1 to the wrist; [flare]: wide cuffs. */
    private fun arms(mat: Float, c: Color, sleeve: Float = 1f, thick: Float = 1f, flare: Float = 0f, cuff: Color? = null, plate: Float = 0f) { for ((q, p) in listOf(1f to 3f, -1f to 4f)) { val s = 0.164f * wide; fun x(y: Float) = q * (s + (1.385f - y) * 0.09f)
        val a = arrayOf(r(0.875f, x(0.875f), 0.004f, 0.026f * thick, 0.03f * thick), r(1.0f, x(1f), 0f, 0.036f * thick), r(1.11f, x(1.11f), -0.002f, 0.038f * thick), r(1.24f, x(1.24f), -0.004f, 0.045f * thick), r(1.33f, x(1.33f), -0.006f, 0.03f * thick))
        for (q1 in a) if (q1[0] > 1.44f - 0.5f * sleeve) { q1[3] *= 0.72f; q1[4] *= 0.72f }      // thinner under cloth, so that a bent elbow stays inside
        loft(p, Mat.SKIN, LIME, *a, n = 12)
        val y0 = 1.39f - 0.5f * sleeve; val cloth = (listOf(y0) + listOf(1f, 1.11f, 1.24f, 1.35f).filter { it > y0 + 0.03f }).map { y -> val k = 0.013f + flare * ((1.12f - y) / 0.24f).coerceIn(0f, 1f); val w = (if (y < 1.05f) 0.034f else if (y < 1.2f) 0.04f else 0.05f) * thick; r(y, x(y), -0.003f - flare * 0.25f * ((1.12f - y) / 0.24f).coerceIn(0f, 1f), w + k, w + k * 1.15f) } + r(1.385f, x(1.385f) - q * 0.022f, -0.009f, 0.05f * thick, 0.056f * thick) + r(1.408f, x(1.4f) - q * 0.05f, -0.011f, 0.034f, 0.042f) + r(1.418f, x(1.4f) - q * 0.07f, -0.012f, 0.012f, 0.016f)
        loft(p, mat, c, *cloth.toTypedArray(), n = 14); if (cuff != null) { val w = cloth[0]; loft(p, plate, cuff, r(y0 - 0.004f, w[1], w[2], w[3] + 0.004f, w[4] + 0.004f), r(y0 + 0.035f, w[1] - q * 0.003f, w[2], w[3] + 0.003f, w[4] + 0.003f), n = 14) }
        // A hand: palm, four fingers a little bent, a thumb.
        val hx = x(0.84f); blob(hx, 0.838f, 0.008f, 0.021f * thick, 0.044f, 0.034f * thick, LIME, Mat.SKIN, p, 10); for (k in 0..3) blob(hx - q * 0.004f, 0.79f + abs(k - 1.4f) * 0.004f, -0.014f + k * 0.0155f, 0.0098f * thick, 0.03f, 0.0095f, LIME, Mat.SKIN, p, 6); blob(hx - q * 0.012f, 0.832f, 0.043f, 0.0105f, 0.026f, 0.012f, LIME, Mat.SKIN, p, 6) } }
    private fun belt(y: Float = 1.03f, c: Color = leather, o: Float = 0.02f) { val w = (if (bust > 0f) 0.118f else 0.133f) + belly * 0.65f; val d = 0.094f + belly * 0.98f; loft(0f, 0f, c, r(y - 0.024f, 0f, belly * 0.5f, w + o + 0.013f, d + o + 0.013f), r(y + 0.022f, 0f, belly * 0.5f, w + o, d + o), n = 20); m.box(-0.024f, y - 0.026f, belly * 0.5f + d + o - 0.004f, 0.024f, y + 0.024f, belly * 0.5f + d + o + 0.019f, GILT); }
    private fun skirt(to: Float, w: Float, mat: Float, c: Color, fold: Float = 0.05f, from: Float = 1.05f, trim: Color? = null) { val x = (if (bust > 0f) 0.12f else 0.136f) + belly * 0.65f; val d = 0.098f + belly
        val a = arrayOf(r(to, 0f, 0f, w, w * 0.88f), r(to + (from - to) * 0.5f, 0f, belly * 0.2f, (w + x) / 2 + 0.022f * hips, (w * 0.88f + d) / 2 + 0.016f), r(from - 0.1f, 0f, belly * 0.4f, x + 0.042f * hips, d + 0.028f), r(from, 0f, belly * 0.5f, x, d)); val out = FloatArray(41) { val q = along(a, it / 40f); q[4] * (1f + fold) + q[2] }; val high = FloatArray(41) { along(a, it / 40f)[0] }; hem = { y -> val i = (0..39).firstOrNull { high[it + 1] >= y }; if (i == null) 0f else out[i] + (out[i + 1] - out[i]) * ((y - high[i]) / (high[i + 1] - high[i]).coerceAtLeast(1e-4f)).coerceIn(0f, 1f) }; loft(0f, mat, c, *a, n = 36, fold = fold)
        if (trim != null) surf(36, 1, 0f, 0f, tint = { _, _ -> trim }) { t, q -> val k = 1.012f + fold * sin(q * 9) * (1f - t * 0.05f); p3(sin(q) * (w - t * 0.004f) * k, to - 0.002f + t * 0.035f, cos(q) * (w - t * 0.004f) * 0.88f * k) } }
    private fun apron(c: Color, to: Float, top: Float) { val w = 0.136f + belly * 0.65f
        surf(16, 12, 0f, 0f, -0.95f, 0.95f, tint = { t, a -> dark(c, 0.07f * (0.5f + 0.5f * sin(a * 9)) * (1f - t)) }) { t, a -> val y = to + (1.04f - to) * t; val out = 0.055f * (1f - t); val z = max(belly * 0.5f + 0.12f + belly + out + 0.02f * sin(t * 3.14f), hem(y) + 0.03f); p3(sin(a) * max(w + 0.026f + out, (hem(y) + 0.035f) * 1.14f), y, z * (0.2f + 0.8f * cos(a))) }
        if (top > 1.05f) surf(10, 6, 0f, 0f, -0.72f, 0.72f, tint = { _, _ -> c }) { t, a -> val y = 1.02f + (top - 1.02f) * t; val b = belly * (1f - t); p3(sin(a) * (0.155f * wide + b * 0.6f) * (1f - t * 0.18f), y, b * 0.5f + cos(a) * (0.132f + b + bust * 0.95f * sin(t * 3.14f * 0.8f + 0.4f))) }
        belt(1.03f, dark(c, 0.12f), 0.026f) }
    /** Open in front, over the shoulders, moving with the wind and the walk. */
    private fun cloak(to: Float = 0.3f) { surf(26, 10, 9f, Mat.CLOTH_DARK, 1.15f, 5.13f, tint = { t, a -> dark(LIME, 0.22f * (0.5f + 0.5f * cos(a * 8)) * (1f - t * 0.7f)) }) { t, a -> val y = to + (1.4f - to) * t; val s = 1f - t; val k = 1f + 0.05f * cos(a * 8) * s; val o = sin((1f - t).coerceIn(0f, 0.12f) / 0.12f * 1.5708f); p3(sin(a) * (0.085f + (0.125f * wide) * o + s * 0.09f) * k, y + 0.03f * (1f - o), -0.02f + cos(a) * (0.072f + 0.065f * o + s * 0.11f) * k) }
        loft(9f, Mat.CLOTH_DARK, dark(LIME, 0.08f), r(1.375f, 0f, -0.012f, 0.15f * wide, 0.112f), r(1.42f, 0f, -0.014f, 0.108f, 0.092f), r(1.462f, 0f, -0.02f, 0.076f, 0.078f), n = 22, fold = 0.04f, folds = 6); blob(0f, 1.388f, 0.107f, 0.019f, 0.019f, 0.009f, GILT, 0f, 0f, 10) }
    private fun collar(c: Color, h: Float = 0.03f) = loft(0f, 0f, c, r(1.418f, 0f, -0.012f, 0.078f, 0.071f), r(1.436f + h, 0f, -0.014f, 0.066f, 0.069f), n = 16)
    private fun buttons(from: Float, to: Float, c: Color, z: Float = 0.112f) { for (i in 0..4) { val y = from + (to - from) * i / 4; blob(0f, y, z + belly * (1f - abs(y - 1.05f) * 3f).coerceAtLeast(0f), 0.0085f, 0.0085f, 0.006f, c, 0f, 0f, 6) } }

    fun build(): FloatArray {
        when (who) {
            Folk.MAN -> { body(Mat.CLOTH, LIME); legs(trousers); arms(Mat.CLOTH, LIME, cuff = linen); skirt(0.74f, 0.195f, Mat.CLOTH, LIME, trim = dark(LIME, 0.35f)); belt(); collar(linen); short(20f) }
            Folk.WOMAN -> { bust = 0.05f; hips = 1.08f; wide = 0.88f; body(Mat.CLOTH, LIME); legs(linen, skirt = true); arms(0f, linen, 0.8f, 0.86f, 0.012f); skirt(0.1f, 0.3f, Mat.CLOTH_DARK, LIME, 0.055f, trim = GILT); belt(1.035f); collar(linen, 0f); for (k in 0..3) for (q in listOf(-1f, 1f)) blob(q * 0.014f, 1.09f + k * 0.028f, 0.1f + k * 0.007f, 0.016f, 0.0035f, 0.006f, linen, 0f, 0f, 6); long(20f) }
            Folk.ROVER -> { body(Mat.CLOTH, LIME); legs(Color(0xFF5B4B3A), high = 0.42f, shoe = leather); arms(Mat.CLOTH, LIME, cuff = leather); skirt(0.72f, 0.2f, Mat.CLOTH, LIME); belt(); pouch(); cloak(); messy(20f) }
            Folk.RANGER -> { bust = 0.045f; hips = 1.05f; wide = 0.88f; body(Mat.CLOTH, LIME); legs(Color(0xFF54483C), high = 0.46f, shoe = leather); arms(0f, linen, 1f, 0.85f, cuff = leather); skirt(0.7f, 0.205f, Mat.CLOTH, LIME, 0.06f); belt(); pouch(); strap(); cloak(0.42f); braid(20f) }
            Folk.KEEPER -> { belly = 0.075f; wide = 1.06f; body(0f, linen); legs(trousers, high = 0.14f); arms(0f, linen, 0.52f, 1.18f, cuff = dark(linen, 0.12f)); surf(18, 8, 0f, Mat.CLOTH, 0.5f, 5.78f, tint = { _, _ -> LIME }) { t, a -> val y = 0.88f + 0.5f * t; val b = belly * (1f - abs(y - 1.03f) * 2.1f).coerceAtLeast(0f); p3(sin(a) * (0.182f * wide + b * 0.62f) * (if (t > 0.85f) 1f - (t - 0.85f) * 2f else 1f), y, b * 0.5f - 0.004f + cos(a) * (0.128f + b * 1.05f) * (if (t > 0.85f) 1f - (t - 0.85f) * 1.6f else 1f)) }; apron(linen, 0.5f, 0f); collar(linen); bald(20f); head { moustache(5f) } }
            Folk.COOK -> { bust = 0.056f; hips = 1.14f; wide = 0.94f; belly = 0.02f; body(Mat.CLOTH, LIME); legs(linen, skirt = true); arms(Mat.CLOTH, LIME, 0.55f, 1f, cuff = linen); skirt(0.12f, 0.3f, Mat.CLOTH, LIME); apron(Color(0xFFF3ECDC), 0.3f, 1.26f); collar(linen); bun(20f); head { loft(20f, 0f, DYE[0], r(1.688f, 0f, -0.006f, 0.106f, 0.121f), r(1.712f, 0f, -0.01f, 0.1f, 0.115f), n = 20) } }
            Folk.FARMER -> { wide = 1.05f; body(0f, linen); legs(Color(0xFF6A5A44), high = 0.36f); arms(0f, linen, 0.62f, 1.08f, cuff = dark(linen, 0.1f)); surf(18, 8, 0f, Mat.CLOTH, 0.42f, 5.86f, tint = { _, _ -> LIME }) { t, a -> val y = 0.82f + 0.57f * t; val k = if (t > 0.86f) 1f - (t - 0.86f) * 2f else 1f; p3(sin(a) * (0.178f + (1f - t) * 0.012f) * wide * k, y, -0.004f + cos(a) * (0.124f + (1f - t) * 0.012f) * k) }; belt(0.99f, o = 0.004f); scarf(DYE[0]); short(20f); beard(5f, 0.012f); head { straw() } }
            Folk.SMITH -> { wide = 1.2f; body(Mat.CLOTH, LIME); legs(trousers, high = 0.36f); arms(Mat.CLOTH, LIME, 0.3f, 1.36f); skirt(0.8f, 0.2f, Mat.CLOTH, LIME, 0.02f); apron(leather, 0.46f, 1.3f); for (q in listOf(-1f, 1f)) loft(if (q > 0) 3f else 4f, 0f, dark(leather, 0.15f), r(0.885f, q * (0.182f * wide + 0.045f), 0.004f, 0.045f, 0.048f), r(0.985f, q * (0.182f * wide + 0.036f), 0f, 0.056f, 0.056f), n = 12); short(20f); beard(5f, 0.045f) }
            Folk.GUARD -> { wide = 1.1f; body(0f, dark(steel, 0.25f)); legs(Color(0xFF5A6068), high = 0.44f, shoe = dark(steel, 0.12f), plate = Mat.GOLD); arms(0f, dark(steel, 0.25f), 1f, 1.12f, cuff = steel, plate = Mat.GOLD); skirt(0.7f, 0.215f, 0f, dark(steel, 0.25f), 0.03f); surf(10, 10, 0f, Mat.CLOTH, -0.62f, 0.62f, tint = { _, _ -> LIME }) { t, a -> val y = 0.56f + 0.83f * t; p3(sin(a) * 0.2f, y, cos(a) * max(0.142f + (if (y < 1f) (1f - y) * 0.2f else 0f), hem(y) * 1.06f + 0.012f) - (if (t > 0.88f) (t - 0.88f) * 0.25f else 0f)) }; surf(10, 10, 0f, Mat.CLOTH, 2.52f, 3.76f, tint = { _, _ -> LIME }) { t, a -> val y = 0.56f + 0.83f * t; p3(sin(a) * 0.2f, y, cos(a) * max(0.142f + (if (y < 1f) (1f - y) * 0.2f else 0f), hem(y) * 1.06f + 0.012f) + (if (t > 0.88f) (t - 0.88f) * 0.25f else 0f)) }
                blob(0f, 1.22f, 0.14f, 0.05f, 0.05f, 0.008f, GILT, Mat.GOLD, 0f, 14); belt(o = 0.034f); for (q in listOf(-1f, 1f)) blob(q * 0.2f, 1.395f, -0.006f, 0.08f, 0.05f, 0.078f, steel, Mat.GOLD, 0f, 12); m.at(-0.215f, -0.02f, 0f) { box(-0.012f, 0.4f, -0.03f, 0.012f, 0.98f, 0.03f, boot); box(-0.016f, 0.98f, -0.07f, 0.016f, 1f, 0.07f, GILT); box(-0.012f, 1f, -0.014f, 0.012f, 1.1f, 0.014f, leather) }; short(20f); head { helmet(5f) } }
            Folk.ELDER -> { wide = 0.94f; belly = 0.02f; body(Mat.CLOTH, LIME); legs(trousers, skirt = true); arms(Mat.CLOTH, LIME, 1f, 0.95f, 0.03f); skirt(0.12f, 0.24f, Mat.CLOTH, LIME, 0.06f); belt(1.03f, GILT); scarf(LIME, Mat.CLOTH_DARK); bald(20f); beard(5f, 0.2f); cane() }
            Folk.GRANNY -> { bust = 0.05f; hips = 1.14f; belly = 0.035f; wide = 0.92f; body(Mat.CLOTH_DARK, LIME); legs(linen, skirt = true); arms(Mat.CLOTH_DARK, LIME, 1f, 0.95f, cuff = linen); skirt(0.08f, 0.29f, Mat.CLOTH_DARK, LIME); apron(linen, 0.3f, 0f)
                surf(30, 7, 0f, Mat.CLOTH, tint = { t, a -> dark(LIME, 0.16f * (0.5f + 0.5f * cos(a * 10)) * (1f - t)) }) { t, a -> val y = 1.1f + 0.33f * t - 0.07f * (if (cos(a) < 0f) -cos(a) else 0f) * (1f - t); val o = sin((1f - t).coerceIn(0f, 0.4f) / 0.4f * 1.5708f); p3(sin(a) * (0.07f + 0.17f * o), y, -0.01f + cos(a) * (0.068f + 0.095f * o) + 0.03f * o * max(0f, cos(a))) }; blob(0f, 1.32f, 0.178f, 0.017f, 0.017f, 0.008f, GILT, 0f, 0f, 9); bun(20f); head { for (q in listOf(-1f, 1f)) { for (k in 0..15) { val a = k * 0.3927f; blob(q * 0.037f + sin(a) * 0.024f, 1.608f + cos(a) * 0.021f, 0.112f, 0.0058f, 0.0058f, 0.0025f, GILT, 0f, 5f, 5) } }; blob(0f, 1.61f, 0.113f, 0.013f, 0.0025f, 0.0025f, GILT, 0f, 5f, 5) }; cane() }
            Folk.MAGE -> { wide = 0.98f; body(Mat.CLOTH, LIME); legs(trousers, skirt = true); arms(Mat.CLOTH, LIME, 1f, 0.95f, 0.055f, cuff = GILT); skirt(0.08f, 0.27f, Mat.CLOTH, LIME, 0.06f, trim = GILT); belt(1.03f, GILT); m.at(0f, 0f) { surf(6, 8, 0f, 0f, -0.16f, 0.16f, tint = { _, _ -> GILT }) { t, a -> val y = 0.12f + 0.9f * t; p3(sin(a) * 0.3f, y, max(0.118f + (1f - t) * 0.142f, hem(y) + 0.008f)) } }; cloak(0.16f); long(20f, 1.36f); for (k in 0..2) blob((k - 1) * 0.03f, 0.96f - abs(k - 1) * -0.012f, 0.14f, 0.012f, 0.02f, 0.01f, listOf(DYE[1], Color(0xFF7FE3D0), DYE[3])[k], 0f, 0f, 7) }
            Folk.NOBLE -> { wide = 1.02f; body(0f, linen); legs(Color(0xFFD9CFBC), high = 0.46f, shoe = Color(0xFF2B2422)); arms(Mat.CLOTH, LIME, 0.96f, 1f, 0.01f, cuff = GILT); surf(24, 12, 0f, Mat.CLOTH, 0.3f, 5.98f, tint = { t, a -> if (abs(a - 0.3f) < 0.24f || abs(a - 5.98f) < 0.24f) dark(LIME, 0.3f) else dark(LIME, 0.1f * (0.5f + 0.5f * cos(a * 7)) * (1f - t)) }) { t, a -> val y = 0.46f + 0.94f * t; val low = ((1.05f - y) / 0.6f).coerceIn(0f, 1f); val waist = 0.024f * (1f - abs(y - 1.05f) * 5f).coerceAtLeast(0f); val k = if (t > 0.92f) 1f - (t - 0.92f) * 3f else 1f; p3(sin(a) * (0.186f * wide - waist + low * 0.07f) * k, y, -0.006f + cos(a) * (0.13f - waist * 0.6f + low * 0.09f) * k) }; buttons(1.32f, 1.06f, GILT, 0.116f); collar(linen, 0.012f); surf(16, 9, 0f, 0f, tint = { t, a -> dark(Color(0xFFF8F3E6), 0.16f * (0.5f + 0.5f * cos(a * 7)) * (1f - t)) }) { t, a -> val y = 1.27f + 0.155f * t; val w = 0.036f * (1f - t * 0.55f) * (1f + 0.16f * cos(a * 7) * (1f - t)); p3(sin(a) * w, y + 0.012f * sin(a) * sin(a) * (1f - t), 0.106f - 0.034f * t * t + cos(a) * 0.016f) }; belt(0.985f, dark(leather, 0.3f), 0.01f); short(20f); head { moustache(5f) } }
            Folk.CHILD -> { wide = 0.86f; body(Mat.CLOTH, LIME); legs(Color(0xFF6A5A44), high = 0.24f); arms(Mat.CLOTH, LIME, 0.62f, 0.95f, cuff = linen); skirt(0.72f, 0.19f, Mat.CLOTH, LIME, 0.05f, trim = linen); belt(); messy(20f) }
            Folk.CITY_MAN -> { wide = 1.04f; body(0f, Color(0xFFE6E6EA)); legs(Color(0xFF34405A), high = 0.1f, shoe = Color(0xFFE9E9EC)); arms(Mat.CLOTH, LIME, 1f, 1.1f); jacket(); short(20f) }
            Folk.CITY_WOMAN -> { bust = 0.048f; hips = 1.05f; wide = 0.88f; body(0f, Color(0xFF26232E)); legs(Color(0xFF2B2A38), high = 0.34f, shoe = Color(0xFF17161C)); arms(Mat.CLOTH, LIME, 1f, 0.98f); jacket(); long(20f, 1.44f) }
        }
        headAndFace(who.female == true, who == Folk.ELDER || who == Folk.GRANNY)
        return m.trimmed()
    }
    /** Something to put on anyone's head, by what the description says. */
    fun extra(e: Extra): FloatArray { when (e) { Extra.HOOD -> { hood(5f); for (q in listOf(-1f, 1f)) for (k in 0..2) tuft(5f, 0.1f + q * (0.03f + k * 0.12f), 1.712f, 1.669f - k * 0.013f, 0.026f, q * 0.24f, if (k % 2 == 0) 0.02f else 0.12f) }; Extra.HAT -> head { hat(5f) }; Extra.POINTED -> head { pointed(5f) }; Extra.HELMET -> head { helmet(5f) }; Extra.SHORT -> short(5f); Extra.LONG -> long(5f); Extra.BEARD -> beard(5f, 0.03f); Extra.HORNS, Extra.SMALL_HORNS -> horns(); Extra.EARS -> ears(1f); Extra.SMALL_EARS -> ears(1.35f); Extra.FOX, Extra.SMALL_FOX -> foxEars(); Extra.WOLF -> wolf(); Extra.LIZARD -> lizard(); Extra.TUSKS -> tusks() }; return m.trimmed() }
    /** A tube along a curve that ends in a point; [flat]: how much thinner it is from front to back. */
    private fun spike(mat: Float, wide: Float, flat: Float, tint: (Float, Float) -> Color, vararg q: FloatArray) = surf(10, 12, 5f, mat, tint = tint) { t, a -> val p = along(q, t); val w = wide * (1f - t * t).coerceAtLeast(0f); val n = along(q, (t + 0.04f).coerceAtMost(1f)); val o = along(q, (t - 0.04f).coerceAtLeast(0f)); val dx = n[0] - o[0]; val dy = n[1] - o[1]; val l = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-4f)
        p3(p[0] - dy / l * sin(a) * w, p[1] + dx / l * sin(a) * w, p[2] + cos(a) * w * flat) }
    private fun pt(x: Float, y: Float, z: Float) = floatArrayOf(x, y, z, 0f, 0f)
    private fun horns() = head { for (q in listOf(-1f, 1f)) spike(0f, 0.021f, 1f, { t, _ -> dark(Color(0xFF4A3E44), 0.35f * (0.5f + 0.5f * cos(t * 44f)) * (1f - t)) }, pt(q * 0.05f, 1.71f, 0.045f), pt(q * 0.082f, 1.775f, 0.05f), pt(q * 0.112f, 1.835f, 0.012f), pt(q * 0.1f, 1.9f, -0.03f), pt(q * 0.07f, 1.945f, -0.035f)) }
    private fun ears(k: Float) = head { for (q in listOf(-1f, 1f)) spike(Mat.SKIN, 0.024f * k, 0.4f, { t, a -> if (cos(a) > 0.2f) dark(LIME, 0.16f * (1f - t)) else LIME }, pt(q * 0.082f, 1.603f, 0f), pt(q * (0.082f + 0.026f * k), 1.603f + 0.019f * k, -0.012f), pt(q * (0.082f + 0.06f * k), 1.603f + 0.049f * k, -0.03f), pt(q * (0.082f + 0.094f * k), 1.603f + 0.087f * k, -0.045f)) }
    private fun foxEars() = head { for (q in listOf(-1f, 1f)) { spike(Mat.HAIR, 0.037f, 0.45f, { t, _ -> dark(LIME, 0.35f * t) }, pt(q * 0.056f, 1.715f, 0.012f), pt(q * 0.064f, 1.775f, 0.012f), pt(q * 0.076f, 1.855f, 0.006f)); spike(0f, 0.022f, 0.4f, { _, _ -> Color(0xFFE8C9B8) }, pt(q * 0.057f, 1.725f, 0.022f), pt(q * 0.064f, 1.775f, 0.022f), pt(q * 0.074f, 1.83f, 0.014f)) } }
    /** The face of a wolf over the one below: a snout whose jaw drops when they speak (35, see the shader), ears, a ruff that hides the neck. */
    private fun wolf() { val dark = Color(0xFF17120F)
        mane(5f, 0.02f, waves = 9, deep = 0.07f) { a -> val q = round(a); 1.676f - 0.135f * step(0.18f, 0.4f, q) - 0.05f * step(0.45f, 0.7f, q) + 0.016f * sin(a * 9f) }
        for (k in 0..10) { val a = k * 2.4f; tuft(5f, a, 1.776f - (k % 3) * 0.008f, 1.7f - (k % 4) * 0.014f, 0.03f, 0.35f - (k % 2) * 0.7f, k % 3 * 0.07f, 0.016f) }
        for (q in listOf(-1f, 1f)) for (k in 0..3) tuft(5f, q * (0.95f + k * 0.2f), 1.66f - k * 0.012f, 1.545f - k * 0.02f, 0.03f, q * 0.28f, k % 2 * 0.1f, 0.03f)
        head {
            amber(dark)
            blob(0f, 1.594f, 0.092f, 0.031f, 0.034f, 0.062f, LIME, Mat.HAIR, 5f, 18); blob(0f, 1.571f, 0.124f, 0.041f, 0.029f, 0.078f, LIME, Mat.HAIR, 5f, 20)
            for (q in listOf(-1f, 1f)) { blob(q * 0.018f, 1.563f, 0.168f, 0.02f, 0.02f, 0.03f, pale(LIME, 0.12f), Mat.HAIR, 5f, 14); blob(q * 0.056f, 1.565f, 0.052f, 0.043f, 0.05f, 0.05f, pale(LIME, 0.06f), Mat.HAIR, 5f, 16)
                spike(0f, 0.0042f, 1f, { _, _ -> Color(0xFFF1E8D4) }, pt(q * 0.02f, 1.556f, 0.182f), pt(q * 0.02f, 1.543f, 0.184f), pt(q * 0.0195f, 1.531f, 0.183f))
                spike(Mat.HAIR, 0.036f, 0.5f, { t, _ -> dark(LIME, 0.3f * t) }, pt(q * 0.06f, 1.712f, 0.004f), pt(q * 0.071f, 1.775f, 0.004f), pt(q * 0.082f, 1.842f, 0f)); spike(0f, 0.021f, 0.42f, { _, _ -> Color(0xFF6E5650) }, pt(q * 0.061f, 1.725f, 0.016f), pt(q * 0.071f, 1.772f, 0.016f), pt(q * 0.08f, 1.818f, 0.01f)) }
            blob(0f, 1.587f, 0.195f, 0.0155f, 0.0115f, 0.012f, dark, 0f, 5f, 14)
            blob(0f, 1.538f, 0.108f, 0.031f, 0.017f, 0.07f, dark(LIME, 0.12f), Mat.HAIR, 5f, 16, 35f); blob(0f, 1.547f, 0.112f, 0.023f, 0.009f, 0.062f, Color(0xFF5A2A2C), 0f, 5f, 12, 35f)
        }
        for (k in 0..17) { val a = k * 0.349f; ruff(a, 1.52f - 0.012f * (k % 2), 1.4f - 0.022f * (k % 3), if (k % 2 == 0) 0.05f else 0.16f) } }
    /** Yellow eyes over their own. */
    private fun amber(pupil: Color) { val v = NECK + (1.612f - NECK) * headScale; val z = face(0.036f, 1.612f); for (q in listOf(-1f, 1f)) { blob(q * 0.036f, 1.612f, z + 0.0018f, 0.0138f, 0.0152f, 0.006f, Color(0xFFD9962E), 0f, 6f, 16, v); blob(q * 0.036f, 1.612f, z + 0.0062f, 0.0046f, 0.0084f, 0.003f, pupil, 0f, 6f, 12, v) } }
    /** One lock of the fur that stands round the neck. */
    private fun ruff(a: Float, y0: Float, y1: Float, shade: Float) = surf(6, 5, 5f, Mat.HAIR, tint = { t, _ -> dark(LIME, shade + 0.14f * t) }) { t, q -> val y = y0 + (y1 - y0) * t; val o = 0.075f + 0.055f * sin((0.25f + t * 0.75f) * 1.5708f); val w = 0.034f * (0.4f + 1.7f * t * (1f - t)) * (1f - t * t * t).coerceAtLeast(0.03f); val d = 0.014f * (1f - 0.8f * t)
        val u = (sin(q) * cos(a) - cos(q) * sin(a)) * w; val v = (sin(q) * sin(a) + cos(q) * cos(a)) * d; p3(sin(a) * o + cos(a) * u + sin(a) * v, y, -0.012f + cos(a) * o - sin(a) * u + cos(a) * v) }
    /** A flat snout full of small teeth, and a crest of spines down to the neck. */
    private fun lizard() = head { val tooth = Color(0xFFF1E8D4); amber(Color(0xFF17120F))
        blob(0f, 1.588f, 0.088f, 0.041f, 0.03f, 0.062f, LIME, Mat.SKIN, 5f, 20, 36f); blob(0f, 1.571f, 0.135f, 0.045f, 0.024f, 0.104f, LIME, Mat.SKIN, 5f, 22, 36f); blob(0f, 1.655f, -0.004f, 0.096f, 0.098f, 0.098f, LIME, Mat.SKIN, 5f, 26, 36f); blob(0f, 1.56f, -0.012f, 0.089f, 0.1f, 0.092f, LIME, Mat.SKIN, 5f, 24, 36f)
        for (q in listOf(-1f, 1f)) { blob(q * 0.014f, 1.588f, 0.207f, 0.009f, 0.008f, 0.012f, LIME, Mat.SKIN, 5f, 10); blob(q * 0.016f, 1.59f, 0.216f, 0.0035f, 0.003f, 0.004f, Color(0xFF14180F), 0f, 5f, 6); blob(q * 0.041f, 1.642f, 0.072f, 0.029f, 0.011f, 0.03f, dark(LIME, 0.14f), Mat.SKIN, 5f, 14, 36f)
            for (k in 0..6) { val z = 0.105f + k * 0.0165f; val x = 0.0445f * sqrt((1f - ((z - 0.13f) / 0.098f).let { it * it }).coerceAtLeast(0.05f)); spike(0f, 0.0036f, 1f, { _, _ -> tooth }, pt(q * x, 1.565f, z), pt(q * x, 1.557f, z), pt(q * x * 0.98f, 1.547f - k % 2 * 0.004f, z)) } }
        blob(0f, 1.54f, 0.116f, 0.038f, 0.015f, 0.09f, pale(LIME, 0.14f), Mat.SKIN, 5f, 20, 35f); blob(0f, 1.549f, 0.118f, 0.031f, 0.008f, 0.083f, Color(0xFF6A3034), 0f, 5f, 14, 35f)
        for (k in 0..8) { val a = -0.5f + k * 0.29f; val y = 1.655f + 0.096f * cos(a); val z = 0.014f - 0.1f * sin(a); val h = 0.034f + 0.022f * sin(k * 0.39f); surf(8, 6, 5f, 0f, tint = { t, _ -> lerp(dark(LIME, 0.2f), Color(0xFFB9543A), t * 0.8f) }) { t, q -> val w = 1f - t * t; p3(sin(q) * 0.007f * w, y + cos(a) * h * t + cos(q) * 0.017f * w * sin(a), z - sin(a) * h * t - 0.012f * t + cos(q) * 0.017f * w * cos(a)) } } }
    private fun tusks() = head { for (q in listOf(-1f, 1f)) spike(0f, 0.0062f, 1f, { t, _ -> dark(Color(0xFFF3EAD3), 0.2f * (1f - t)) }, pt(q * 0.0225f, 1.536f, 0.094f), pt(q * 0.0255f, 1.553f, 0.108f), pt(q * 0.0265f, 1.575f, 0.112f)) }
    /** Open in front, close round the shoulders: it follows the body under it all the way up to the collar. */
    private fun jacket() { val zip = Color(0xFFC9CCD6)
        val cut = arrayOf(r(0.8f, 0f, -0.006f, 0.186f * wide + 0.012f * hips, 0.132f), r(1f, 0f, -0.006f, 0.186f * wide + 0.008f * hips, 0.132f), r(1.17f, 0f, -0.006f, 0.186f * wide + 0.003f * hips, 0.132f), r(1.29f, 0f, -0.006f, 0.187f * wide, 0.129f), r(1.35f, 0f, -0.008f, 0.182f * wide, 0.114f), r(1.4f, 0f, -0.012f, 0.148f * wide, 0.096f), r(1.428f, 0f, -0.016f, 0.1f, 0.089f))
        fun at(t: Float, a: Float): FloatArray { val q = along(cut, t); return floatArrayOf(sin(a) * q[3], q[0], q[2] + cos(a) * q[4] + bust * 0.95f * (1f - abs(q[0] - 1.245f) * 8f).coerceAtLeast(0f) * max(0f, cos(a))) }
        surf(24, 18, 0f, Mat.CLOTH, 0.34f, 5.94f, tint = { t, _ -> if (t < 0.06f) dark(LIME, 0.25f) else LIME }) { t, a -> val p = at(t, a); p3(p[0], p[1], p[2]) }
        loft(0f, Mat.CLOTH, dark(LIME, 0.15f), r(1.408f, 0f, -0.013f, 0.106f, 0.094f), r(1.44f, 0f, -0.02f, 0.091f, 0.088f), r(1.468f, 0f, -0.026f, 0.095f, 0.092f), n = 24, from = 0.42f, to = 5.86f)
        // The edges with their zip, in one piece from the hem to the collar.
        for (q in listOf(-1f, 1f)) surf(6, 18, 0f, 0f, tint = { _, _ -> zip }) { t, a -> val p = at(0.01f + 0.97f * t, 0.34f); p3(q * p[0] + sin(a) * 0.0055f, p[1], p[2] + 0.001f + cos(a) * 0.0045f) } }
    private fun pouch() { blob(0.145f, 0.955f, 0.045f, 0.042f, 0.052f, 0.05f, dark(leather, 0.1f), 0f, 0f, 10); blob(0.162f, 0.975f, 0.06f, 0.03f, 0.028f, 0.044f, leather, 0f, 0f, 9); blob(0.183f, 0.962f, 0.075f, 0.008f, 0.008f, 0.008f, GILT, 0f, 0f, 6) }
    private fun strap() { for (k in 0..13) { val t = k / 13f; val x = -0.12f + 0.25f * t; val y = 1.39f - 0.36f * t; blob(x * wide, y, 0.084f + 0.034f * sin(t * 3f) + bust * 0.72f * sin((t * 3.1f).coerceIn(0f, 3.14f)), 0.019f, 0.025f, 0.009f, leather, 0f, 0f, 8) } }
    private fun scarf(c: Color, mat: Float = 0f) { loft(0f, mat, c, r(1.395f, 0f, -0.008f, 0.098f, 0.09f), r(1.42f, 0f, -0.01f, 0.09f, 0.086f), r(1.455f, 0f, -0.014f, 0.062f, 0.062f), n = 18, fold = 0.05f, folds = 5); blob(0.012f, 1.372f, 0.095f, 0.026f, 0.045f, 0.013f, dark(c, 0.1f), mat, 0f, 8) }
    private fun straw() { val c = Color(0xFFD9B75E); loft(5f, 0f, c, r(1.69f, 0f, -0.005f, 0.225f, 0.225f), r(1.697f, 0f, -0.005f, 0.17f, 0.17f), r(1.7f, 0f, -0.005f, 0.11f, 0.122f), n = 26, fold = 0.02f, folds = 5); loft(5f, 0f, c, r(1.698f, 0f, -0.005f, 0.108f, 0.122f), r(1.755f, 0f, -0.008f, 0.1f, 0.112f), r(1.79f, 0f, -0.01f, 0.07f, 0.08f), r(1.796f, 0f, -0.01f, 0.01f, 0.01f), n = 20); loft(5f, 0f, DYE[0], r(1.7f, 0f, -0.005f, 0.111f, 0.125f), r(1.722f, 0f, -0.005f, 0.109f, 0.122f), n = 20) }
    private fun cane() { val x = -0.182f * wide - 0.05f; loft(4f, 0f, OAK, r(0.02f, x - 0.012f, 0.09f, 0.011f), r(0.45f, x - 0.004f, 0.06f, 0.013f), r(0.85f, x, 0.03f, 0.015f), n = 8); blob(x, 0.87f, 0.028f, 0.026f, 0.022f, 0.036f, dark(OAK, 0.1f), 0f, 4f, 8) }

    companion object { const val NECK = 1.47f; private val made = arrayOfNulls<FloatArray>(COUNT)
        val FOLK = Folk.entries.size; val COUNT get() = Folk.entries.size * 2 + Extra.entries.size
        /** Made once and kept, the same for every town: first everybody, then everybody from afar, then the [Extra]s. */
        fun of(i: Int): FloatArray = synchronized(made) { made[i] } ?: (if (i < FOLK) PersonMesh(Folk.entries[i]).build() else if (i < 2 * FOLK) PersonMesh(Folk.entries[i - FOLK], far = true).build() else Extra.entries[i - 2 * FOLK].let { PersonMesh(if (it >= Extra.SMALL_HORNS) Folk.CHILD else Folk.MAN).extra(it) }).also { synchronized(made) { made[i] = it } } }
}
