package app.velthar.ui.street

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.velthar.data.tr
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Dogs, wolves and foxes by Quaternius (CC0), all others by Polyfork (CC BY 4.0, changed); tools/figures/animals.py makes the file. No Android in here. */
internal object Animals {
    /** [fur] and [light] as they were painted, [tall] up to the ears in metres. */
    enum class Kind(val fur: Color, val light: Color, val tall: Float, words: String, val flies: Boolean = false) {
        DOG(Color(0xFFC08A4E), Color(0xFFE9D9C2), 0.78f, "hund\\b|dackel|welpe|pudel|terrier|\\bdogs?\\b|puppy|\\bhound"), HUSKY(Color(0xFF55565C), Color(0xFFD8D6D2), 0.92f, "husky|höllenhund|hellhound|schlittenhund|schäferhund"),
        WOLF(Color(0xFF7C7A74), Color(0xFFD3D0C8), 1f, "\\w*wolf|\\w*wölf|\\bwolv"), FOX(Color(0xFFD0703A), Color(0xFFECE0D2), 0.68f, "fuchs|füchs|\\bfox|marder|marten\\b|wiesel|weasel|frettchen|ferret"),
        CAT(Color(0xFF917861), Color(0xFFD5D1C6), 0.46f, "katze|kater\\b|kätzchen|\\bcats?\\b|kitten|luchs|lynx|panther"), RAVEN(Color(0xFF393C4E), Color(0xFF393C4E), 0.42f, "rabe\\b|raben|\\bravens?\\b|krähe|\\bcrows?\\b|dohle|jackdaw", true),
        OWL(Color(0xFF8A6B4C), Color(0xFFE8DDCB), 0.45f, "eule|kauz|\\buhu|\\bowl", true), PARROT(Color(0xFF3FA03A), Color(0xFFE8C83C), 0.46f, "papagei|parrot|sittich|parakeet|macaw", true),
        GOAT(Color(0xFFE5D5AE), Color(0xFF75573A), 0.95f, "ziege|\\bgoat|ziegenbock"), FROG(Color(0xFF6D8F3A), Color(0xFFCFC4A0), 0.26f, "frosch|frösch|kröte|\\bfrog|\\btoad|\\bunke"), RABBIT(Color(0xFF998C7D), Color(0xFFE5E1D8), 0.42f, "\\bhase\\b|häschen|kaninchen|rabbit|bunny|\\bhare\\b"),
        RAT(Color(0xFF2E3134), Color(0xFF2E3134), 0.24f, "ratte\\b|\\brats?\\b|\\w*maus\\b|\\bmouse\\b|meerschweinchen|guinea pig|hamster|eichhörnchen|squirrel"), BEAR(Color(0xFF26221F), Color(0xFF26221F), 1.25f, "\\bbär(in|chen)?\\b|braunbär|eisbär|\\bbear\\b"), DRAGON(Color(0xFF9F3D41), Color(0xFFC6773D), 1f, "drache|\\bdragon\\b|wyvern"),
        CHICKEN(Color(0xFFE5D3AA), Color(0xFFE5D3AA), 0.4f, "\\bhuhn\\b|hühner|hühnchen|henne|\\bhahn\\b|gockel|chicken|\\bhen\\b|rooster"), SHEEP(Color(0xFFD7CFB9), Color(0xFFD7CFB9), 0.85f, "\\bschaf|\\blamm\\b|sheep|\\blamb\\b|widder"), HORSE(Color(0xFFA48968), Color(0xFFA48968), 1.75f, "\\w*pferd\\b|\\bpony\\b|\\bhorse|\\bstute\\b|hengst|\\w*ross\\b"),
        BEETLE(Color(0xFF3A3436), Color(0xFF6E2A26), 0.2f, "\\w*käfer|beetle|\\bscarab|skarabäus"), GULL(Color(0xFFF1F1EE), Color(0xFF8E979E), 0.44f, "\\w*möwe|\\b(sea)?gull", true), HEDGEHOG(Color(0xFF6E5A46), Color(0xFFB79C7C), 0.3f, "\\bigel|hedgehog|stachelschwein|porcupine"), IMP(Color(0xFF8A7B70), Color(0xFF7A4028), 0.5f, "\\bimps?\\b"),
        SALAMANDER(Color(0xFFD8742A), Color(0xFFF2CF6A), 0.15f, "salamander|\\bmolch|eidechse|gecko|\\bnewt\\b|\\blizard\\b"), PEACOCK(Color(0xFF1F66A6), Color(0xFF1F66A6), 0.62f, "\\bpfau|peacock|peahen"), DUCK(Color(0xFFE9D7AA), Color(0xFFE9D7AA), 0.36f, "\\bente\\b|\\benten\\b|erpel|\\bgans\\b|gänse|\\bducks?\\b|\\bgoose\\b"),
        PIG(Color(0xFFE79C96), Color(0xFF6B4A3A), 0.8f, "\\w*schwein(chen)?\\b|ferkel|\\beber\\b|\\bpig(let)?\\b|\\bboar\\b"), COW(Color(0xFF7A3F22), Color(0xFFEFEAE0), 1.4f, "\\bkuh\\b|\\bkühe|\\bkalb\\b|\\bochse|\\bstier\\b|\\bcow\\b|\\bbull\\b"), DEER(Color(0xFFB98448), Color(0xFFE6D2AE), 1.6f, "hirsch|\\breh\\b|rehkitz|\\bdeer\\b|\\bstag\\b|\\bfawn\\b"), DONKEY(Color(0xFF988C85), Color(0xFF988C85), 1.3f, "\\besel|maultier|donkey|\\bmule\\b"),
        /** Pim's kind; our own drawing, tools/figures/wight.py. */
        WIGHT(Color(0xFF7E9E44), Color(0xFFB7C27A), 0.535f, "\\w*knabberwicht|nibble-?wight|\\bgremlin");
        val sign get() = when (this) { DOG, HUSKY -> "🐕"; WOLF -> "🐺"; FOX -> "🦊"; CAT -> "🐈"; RAVEN -> "🐦"; OWL -> "🦉"; PARROT -> "🦜"; GOAT -> "🐐"; FROG -> "🐸"; RABBIT -> "🐇"; RAT -> "🐀"; BEAR -> "🐻"; DRAGON -> "🐉"; CHICKEN -> "🐔"; SHEEP -> "🐑"; HORSE -> "🐎"; BEETLE -> "🪲"; GULL -> "🐦"; HEDGEHOG -> "🦔"; IMP -> "😈"; SALAMANDER -> "🦎"; PEACOCK -> "🦚"; DUCK -> "🦆"; PIG -> "🐖"; COW -> "🐄"; DEER -> "🦌"; DONKEY -> "🫏"; WIGHT -> "🐾" }
        /** With the article, as in the beginning of a sentence. */
        fun label() = when (this) { DOG -> tr("Der Hund", "The dog"); HUSKY -> tr("Der Hund", "The dog"); WOLF -> tr("Der Wolf", "The wolf"); FOX -> tr("Der Fuchs", "The fox"); CAT -> tr("Die Katze", "The cat"); RAVEN -> tr("Der Rabe", "The raven"); OWL -> tr("Die Eule", "The owl"); PARROT -> tr("Der Papagei", "The parrot"); GOAT -> tr("Die Ziege", "The goat"); FROG -> tr("Der Frosch", "The frog")
            RABBIT -> tr("Der Hase", "The rabbit"); RAT -> tr("Die Ratte", "The rat"); BEAR -> tr("Der Bär", "The bear"); DRAGON -> tr("Der Drache", "The dragon"); CHICKEN -> tr("Das Huhn", "The hen"); SHEEP -> tr("Das Schaf", "The sheep"); HORSE -> tr("Das Pferd", "The horse"); BEETLE -> tr("Der Käfer", "The beetle"); GULL -> tr("Die Möwe", "The gull"); HEDGEHOG -> tr("Der Igel", "The hedgehog"); IMP -> tr("Der Imp", "The imp")
            SALAMANDER -> tr("Der Salamander", "The salamander"); PEACOCK -> tr("Der Pfau", "The peacock"); DUCK -> tr("Die Ente", "The duck"); PIG -> tr("Das Schwein", "The pig"); COW -> tr("Die Kuh", "The cow"); DEER -> tr("Der Hirsch", "The deer"); DONKEY -> tr("Der Esel", "The donkey"); WIGHT -> tr("Der Knabberwicht", "The nibblewight") }
        internal val said = Regex(words, RegexOption.IGNORE_CASE)
        /** What is lighter under a coat of another colour. */
        fun under(coat: Color) = if (coat == fur) light else lerp(coat, Color.White, if (coat.red + coat.green + coat.blue < 0.7f) 0.3f else 0.6f) }
    private class Clip(val end: Float, val frames: Int, val bones: ShortArray)
    private class Beast(val count: Int, val pos: ShortArray, val nor: ByteArray, val col: ByteArray, val dye: ByteArray, val bones: ByteArray, val weights: ByteArray, val index: ShortArray, val used: Int, val clips: List<Clip>)
    private val all: Map<String, Beast> by lazy { val b = ByteBuffer.wrap(Animals::class.java.getResourceAsStream("/animals.bin")!!.use { it.readBytes() }).order(ByteOrder.LITTLE_ENDIAN)
        fun bytes(n: Int) = ByteArray(n).also { b.get(it) }
        fun text() = bytes(b.get().toInt()).decodeToString()
        fun shorts(n: Int) = ShortArray(n).also { b.asShortBuffer().get(it); b.position(b.position() + n * 2) }
        check(bytes(4).decodeToString() == "ANI1")
        List(b.get().toInt()) { val name = text(); val n = b.short.toInt() and 0xFFFF; val i = b.int; val pos = shorts(n * 3); val nor = bytes(n * 3); val col = bytes(n * 3); val dye = bytes(n); val at = bytes(n * 3); val w = bytes(n * 2); val index = shorts(i); val clips = b.get().toInt(); val used = b.get().toInt()
            name to Beast(n, pos, nor, col, dye, at, w, index, used, List(clips) { text(); val end = b.float; val f = b.short.toInt(); Clip(end, f, shorts(f * used * 12)) }) }.toMap() }
    private fun of(k: Kind) = all.getValue(k.name.lowercase())

    fun mesh(k: Kind): FloatArray { val p = of(k); val s = Mesh.STRIDE; val out = FloatArray(p.count * s); var o = 0
        for (i in 0 until p.count) { val m = p.dye[i].toInt()
            for (a in 0..2) { out[o + a] = p.pos[i * 3 + a] / 8192f; out[o + 3 + a] = p.nor[i * 3 + a] / 127f; out[o + 6 + a] = if (m > 0) DYED[a] else (p.col[i * 3 + a].toInt() and 0xFF) / 255f }
            out[o + 9] = p.bones[i * 3] + 32f * p.bones[i * 3 + 1] + 1024f * p.bones[i * 3 + 2]; out[o + 10] = (p.weights[i * 2].toInt() and 0xFF) + 256f * (p.weights[i * 2 + 1].toInt() and 0xFF); out[o + 11] = if (m == 1) Mat.CLOTH else if (m == 2) Mat.SKIN else Mat.PAINTED; o += s }
        return out }
    fun index(k: Kind) = of(k).index
    private val DYED = floatArrayOf(0.922f, 0.867f, 0.753f)

    /** The bones for one moment: they breathe and look about, walk, and gallop when [stride] is long. */
    fun bones(k: Kind, time: Float, phase: Float, stride: Float): FloatArray { val p = of(k); val out = FloatArray(Figures.BONES * 12)
        fun mix(c: Clip, t: Float, by: Float) { if (by <= 0.001f) return; val f = ((t % 1f) + 1f) % 1f * (c.frames - 1); val i = f.toInt().coerceIn(0, c.frames - 2); val u = f - i; val n = p.used * 12; for (q in 0 until n) { val v = (c.bones[i * n + q] * (1 - u) + c.bones[(i + 1) * n + q] * u) / 4096f; out[q] += (v - out[q]) * by } }
        fun ease(a: Float, b: Float) = ((stride - a) / (b - a)).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        mix(p.clips[0], time / p.clips[0].end, 1f); mix(p.clips[1], phase * 0.32f, ease(0f, 0.2f)); mix(p.clips[2], if (k.flies) time / p.clips[2].end else phase * 0.17f, ease(0.55f, 0.9f)); return out }

    /** The first animal the words name; null when there is no model of it. A hell hound is a hound, too: the longer name wins. */
    /** Somebody of a story who is an animal: called one ("Der graue Wolf"), or introduced as one ("Kralle: alter Bär · …"). Wolf the smith and the woman with the raven stay people. */
    fun inStory(name: String, about: String): Kind? {
        val first = about.substringBefore('·').substringBefore(';').split(ASIDE)[0]; fun words(t: String) = t.split(Regex("[^\\p{L}]+")).filter { it.isNotBlank() }
        if ((words(name) + words(first)).any { app.velthar.ai.RadioPlay.isPerson(it) && !it.startsWith("alte") }) return null
        fun whole(w: String) = named(w)?.takeIf { k -> k != Kind.IMP && k != Kind.WIGHT && k.said.find(w)?.value?.length == w.length }
        val said = words(name); val last = said.lastOrNull() ?: return null; val called = whole(last).takeIf { said.size > 1 && said[0].lowercase() in ARTICLES || about.isNotBlank() && said.size == 1 || said.size > 1 && said[0].last() in "er" && said[0].lowercase().dropLast(2) in COATS }
        return words(first).firstNotNullOfOrNull { w -> whole(w) } ?: called }
    private val ASIDE = Regex(",|:|\\s(mit|auf|aus|im|in|vom|von|und|der|die|das|with|on|of|and|who|from)\\s", RegexOption.IGNORE_CASE); private val ARTICLES = setOf("der", "die", "das", "ein", "eine", "the", "a", "an")
    private val COATS = setOf("grau", "schwarz", "weiß", "brau", "braun", "rot", "alt", "jung", "groß", "klein", "wild")
    fun named(words: String): Kind? = Kind.entries.mapNotNull { k -> k.said.find(words)?.let { k to it.range } }.minWithOrNull(compareBy({ it.second.first }, { -it.second.last }))?.first
}
