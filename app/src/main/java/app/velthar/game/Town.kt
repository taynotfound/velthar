package app.velthar.game

import app.velthar.data.Built
import app.velthar.data.tr
import kotlin.math.hypot

/**
 * Velthar, the town every player stands in (CONCEPT.md 4a). Each place does something; the townsfolk are always
 * there and say the same line to every player at the same moment, so the town is never empty.
 */
object Town {
    private fun p(id: String, de: String, en: String, emoji: String, atDe: String, atEn: String, x: Float, y: Float, tags: String = "") =
        Place(id, de, en, emoji, atDe, atEn, x, y, tags.split(' ').filter { it.isNotBlank() }.toSet())

    // Velthar grows with its players (CONCEPT.md 4c). Coordinates are on the map of the full city; a smaller city shows a part of it.
    val SQUARE = p("square", "Marktplatz", "Market square", "⛲", "auf dem Marktplatz", "on the market square", 0.50f, 0.56f, "social")
    val TAVERN = p("tavern", "Taverne", "Tavern", "🍺", "in der Taverne", "in the tavern", 0.69f, 0.45f, "social")
    val RAVEN = p("raven", "Rabenturm", "Raven tower", "🕊️", "am Rabenturm", "at the raven tower", 0.31f, 0.45f)
    val GARDEN = p("garden", "Gärten", "Gardens", "🌿", "in den Gärten", "in the gardens", 0.32f, 0.70f, "outdoor")
    val MASKS = p("masks", "Maskenhaus", "House of Masks", "🎭", "im Maskenhaus", "in the House of Masks", 0.68f, 0.70f)
    val STAGE = p("stage", "Bühne", "Stage", "🎻", "an der Bühne", "at the stage", 0.50f, 0.29f, "social")
    val LIBRARY = p("library", "Bibliothek", "Library", "📚", "in der Bibliothek", "in the library", 0.20f, 0.30f)
    val HARBOR = p("river", "Hafen", "Harbour", "⚓", "am Hafen", "at the harbour", 0.77f, 0.31f)
    // The gate sits in the south wall and the way home lies outside it, so both move when the wall does (see [city]).
    val GATE = p("gate", "Stadttor", "Town gate", "🏰", "am Stadttor", "at the town gate", 0.50f, 0.895f)
    val HOME = p("home", "Heimweg", "Way home", "🏠", "auf dem Heimweg", "on the way home", 0.30f, 0.935f, "home")

    /** The full map's size in dp at scale 1; the city uses the part its walls need. */
    const val W = 1150
    const val H = 1700

    private val ROADS = listOf("gate" to "square", "gate" to "home", "square" to "tavern", "square" to "raven", "square" to "garden", "square" to "masks",
        "garden" to "raven", "tavern" to "masks", "square" to "stage", "stage" to "library", "stage" to "river", "library" to "raven", "river" to "tavern")

    /**
     * One ring of the city: it opens when [from] players are in town and brings its [places] and walls at [left]..[bottom]
     * (on the full map). The first ring is the core every player knows; a busy town pushes its walls out.
     */
    class Ring(val from: Int, val places: List<Place>, val left: Float, val top: Float, val right: Float, val bottom: Float)
    val RINGS = listOf(
        Ring(0, listOf(SQUARE, TAVERN, RAVEN, GARDEN, MASKS), 0.25f, 0.38f, 0.75f, 0.80f),
        Ring(20, listOf(STAGE, LIBRARY, HARBOR), 0.10f, 0.20f, 0.93f, 0.84f),
    )
    fun ring(online: Int) = RINGS.indexOfLast { online >= it.from }

    /** Velthar at one size: its places on a map of that size ([w] × [h] dp), and its walls as parts of that map. */
    class City(val ring: Int, val plan: LifeMap, val w: Int, val h: Int, val left: Float, val top: Float, val right: Float, val bottom: Float)

    fun city(ring: Int): City {
        val r = RINGS[ring.coerceIn(0, RINGS.lastIndex)]
        // Room around the walls: a little at the sides, more below for the crowd at the gate and the way home.
        val l = (r.left - 0.04f).coerceAtLeast(0f); val t = (r.top - 0.035f).coerceAtLeast(0f)
        val rt = (r.right + 0.04f).coerceAtMost(1f); val b = (r.bottom + 0.12f).coerceAtMost(1f)
        fun mx(x: Float) = (x - l) / (rt - l)
        fun my(y: Float) = (y - t) / (b - t)
        val open = RINGS.take(ring + 1).flatMap { it.places }
        val places = open.map { it.copy(x = mx(it.x), y = my(it.y)) } +
            GATE.copy(x = mx(0.5f), y = my(r.bottom + 0.002f)) + HOME.copy(x = mx(0.3f), y = my(r.bottom + 0.042f))
        val ids = places.map { it.id }.toSet()
        val plan = LifeMap("town", "Velthar", "Velthar", places, ROADS.filter { (a, z) -> a in ids && z in ids })
        return City(ring, plan, ((rt - l) * W).toInt(), ((b - t) * H).toInt(), mx(r.left), my(r.top), mx(r.right), my(r.bottom))
    }

    /** Every place there is; [city] says which are open. */
    val PLAN = city(RINGS.lastIndex).plan

    /** Where a player stands: what the server says, or the square when it names a place this app doesn't know. */
    fun place(id: String?): Place = PLAN.places.firstOrNull { it.id == id } ?: SQUARE

    /** What you can do at a place, in one line. */
    fun purpose(id: String): String = when (id) {
        "square" -> tr("Hier trifft sich die Stadt. Was du unten schreibst, hören alle.", "The town meets here. What you write below, everyone hears.")
        "tavern" -> tr("Tische für gemeinsame Abenteuer: setz dich dazu oder mach einen eigenen auf.", "Tables for shared adventures: join one or open your own.")
        "gate" -> tr("Von hier brichst du auf: mit anderen oder in deine eigene Story.", "You set out from here: with others, or into a story of your own.")
        "raven" -> tr("Briefe an einzelne Spieler, und deine Freunde.", "Letters to single players, and your friends.")
        "masks" -> tr("Figuren, die andere Spieler erschaffen haben. Nimm eine mit nach Hause.", "Characters other players made. Take one home.")
        "garden" -> tr("Ein ruhiger Ort. Manche stehen hier nur und hören zu.", "A quiet spot. Some just stand here and listen.")
        "library" -> tr("Hier redet man über Geschichten: was du liest, was du spielst, was du schreiben willst.", "Talk about stories here: what you read, what you play, what you want to write.")
        "stage" -> tr("Zeig her: deine Figuren, deine besten Szenen, deine Bilder.", "Show it off: your characters, your best scenes, your pictures.")
        "river" -> tr("Neu angekommen? Am Hafen fragt man, wie hier alles geht.", "Just arrived? At the harbour you ask how everything works.")
        else -> tr("Der Weg in deine eigene Stadt, wo deine Begleiter leben.", "The road to your own town, where your companions live.")
    }

    /** One of the townsfolk: always at their place, with a few lines that rotate. */
    class Folk(val id: String, val name: String, val emoji: String, val place: String, private val jobDe: String, private val jobEn: String, private val lines: List<Pair<String, String>>) {
        val job get() = tr(jobDe, jobEn)
        fun line(i: Long) = lines[Math.floorMod(i, lines.size.toLong()).toInt()].let { tr(it.first, it.second) }
    }

    val FOLK = listOf(
        Folk("marla", "Marla", "👩‍🍳", "tavern", "Wirtin", "innkeeper", listOf(
            "Der Eintopf ist heiß, die Gerüchte sind heißer." to "The stew is hot, the rumours are hotter.",
            "Am Ecktisch fehlt noch jemand für ein Abenteuer." to "The corner table is one adventurer short.",
            "Wer zahlt, erzählt. So läuft das hier." to "Who pays, tells the tale. That's how it works here.",
            "Setz dich. Allein trinken macht nur die Katze." to "Sit down. Only the cat drinks alone.")),
        Folk("finn", "Finn", "📯", "square", "Herold", "herald", listOf(
            "Hört, hört! Neue Gesichter in Velthar!" to "Hear ye! New faces in Velthar!",
            "Am Tor sammelt sich eine Gruppe. Noch ist Platz." to "A party is gathering at the gate. There's still room.",
            "Seid freundlich zueinander. Die Stadtwache hört mit." to "Be kind to each other. The town watch is listening.",
            "Ein Rabe für jeden, der Freunde sucht!" to "A raven for everyone looking for friends!")),
        Folk("bram", "Bram", "💂", "gate", "Torwache", "gate guard", listOf(
            "Niemand geht allein in den Nebel. Na gut, manche schon." to "Nobody walks into the fog alone. Well. Some do.",
            "Wer aufbricht, sagt mir vorher, wohin." to "Whoever sets out tells me where to first.",
            "Die Straße ist frei. Die Geschichten nicht." to "The road is clear. The stories aren't.")),
        Folk("odette", "Odette", "🧺", "square", "Krämerin", "market woman", listOf(
            "Frische Geschichten, noch warm!" to "Fresh stories, still warm!",
            "Alles hat seinen Preis. Bei mir sogar einen fairen." to "Everything has a price. Mine is even fair.",
            "Du siehst aus, als suchst du jemanden." to "You look like you're looking for someone.")),
        Folk("krah", "Krah", "🐦", "raven", "Postrabe", "post raven", listOf(
            "Krah. Brief. Für dich? Vielleicht." to "Caw. Letter. For you? Maybe.",
            "Krah. Freunde schreiben. Schreib zurück." to "Caw. Friends write. Write back.")),
        Folk("ilse", "Ilse", "🌷", "garden", "Gärtnerin", "gardener", listOf(
            "Pflück nichts, was dich ansieht." to "Don't pick anything that looks back at you.",
            "Hier darf man auch einfach nur stehen." to "You're allowed to just stand here.")),
        Folk("wenda", "Wenda", "📚", "library", "Bibliothekarin", "librarian", listOf(
            "Psst. Oder erzähl leise, was du gerade spielst." to "Shh. Or tell me quietly what you're playing.",
            "Jede gute Geschichte hat jemanden, der sie zuerst hören wollte." to "Every good story had someone who wanted to hear it first.")),
        Folk("lio", "Lio", "🎻", "stage", "Spielmann", "minstrel", listOf(
            "Wer traut sich als Nächstes auf die Bühne?" to "Who dares the stage next?",
            "Ein Lied für jede Figur, die hier vorgestellt wird!" to "A song for every character shown here!")),
        Folk("hark", "Hark", "⚓", "river", "Hafenmeister", "harbourmaster", listOf(
            "Neu hier? Frag ruhig, hier beißt keiner." to "New here? Ask away, nobody bites.",
            "Taverne für Abenteuer, Rabenturm für Briefe. So einfach." to "Tavern for adventures, raven tower for letters. Simple.")),
        Folk("mask", "Die Maske", "🎭", "masks", "Hüterin der Figuren", "keeper of characters", listOf(
            "Jede Figur hier hat jemand geliebt. Nimm eine mit." to "Someone loved every character in here. Take one along.",
            "Eine Maske heißt: frag mich." to "A mask means: ask me.")),
    )

    fun folkAt(place: String) = FOLK.filter { it.place == place }

    private const val SLOT_MS = 8_000L
    private const val TALK_MS = 5_500L

    /** Who of the townsfolk is speaking at this moment, and what: the same on every phone. */
    fun speaking(now: Long): Pair<Folk, String>? {
        val slot = now / SLOT_MS
        if (now % SLOT_MS >= TALK_MS) return null
        val f = FOLK[(slot % FOLK.size).toInt()]
        return f to f.line(slot / FOLK.size)
    }

    /** How dark it is, 0 (day) to 1 (night), for an hour of the day like 18.5. Windows glow as it rises. */
    fun night(hour: Float): Float = when {
        hour < 5f -> 1f
        hour < 8f -> 1f - (hour - 5f) / 3f
        hour < 17f -> 0f
        hour < 21f -> (hour - 17f) / 4f
        else -> 1f
    }
}

/** A building the player can put up in their own town. Never decoration only: it is a new place in the companions' day. */
class Blueprint(val id: String, private val de: String, private val en: String, val emoji: String, private val atDe: String, private val atEn: String,
                val cost: Int, private val tags: String, private val whyDe: String, private val whyEn: String, private val acts: List<Pair<String, String>>) {
    val name get() = tr(de, en)
    /** What it changes in town, in one line. */
    val why get() = tr(whyDe, whyEn)
    /** What companions do there, in the app's language. */
    val doing get() = acts.map { tr(it.first, it.second) }
    fun place(x: Float, y: Float) = Place(id, de, en, emoji, atDe, atEn, x, y, tags.split(' ').toSet(), emptyList(), acts)
}

/**
 * Building in the own town (CONCEPT.md 4b). Every companion has a house; the player adds buildings for coins.
 * Where things stand follows from the map alone, so nothing has to be saved but what was built, in order.
 */
object Build {
    /** The own town is painted this large (dp); the screen is a window you move over it. */
    const val W = 760f
    const val H = 900f

    val CATALOGUE = listOf(
        Blueprint("well", "Brunnenplatz", "Well square", "⛲", "am Brunnen", "at the well", 40, "social outdoor pet",
            "Ein Treffpunkt: wer vorbeikommt, bleibt stehen und redet.", "A meeting spot: whoever passes stops for a chat.",
            listOf("sitzt am Brunnenrand" to "sitting on the edge of the well", "holt Wasser und tratscht" to "fetching water and gossiping", "wirft eine Münze hinein" to "tossing in a coin")),
        Blueprint("bakery", "Bäckerei", "Bakery", "🥖", "in der Bäckerei", "at the bakery", 60, "social work",
            "Morgens duftet es durch die Gassen; man holt Brot und Neuigkeiten.", "The lanes smell of bread in the morning; people come for loaves and news.",
            listOf("holt frisches Brot" to "getting fresh bread", "plaudert in der Schlange" to "chatting in the queue", "probiert ein süßes Teilchen" to "trying a sweet pastry")),
        Blueprint("stable", "Stall", "Stable", "🐴", "im Stall", "at the stable", 80, "outdoor pet work",
            "Tiere fühlen sich hier wohl, Abenteurer auch.", "Animals feel at home here, and so do adventurers.",
            listOf("striegelt ein Pferd" to "grooming a horse", "füttert die Tiere" to "feeding the animals", "liegt im Heu" to "lying in the hay")),
        Blueprint("lookout", "Aussichtsturm", "Lookout", "🔭", "auf dem Aussichtsturm", "up on the lookout", 90, "outdoor mind",
            "Ein Ort für alle, die weit sehen und in Ruhe denken wollen.", "A place for those who want to see far and think in peace.",
            listOf("schaut in die Ferne" to "gazing into the distance", "zählt die Dächer" to "counting the rooftops", "lässt die Beine baumeln" to "dangling their legs")),
        Blueprint("bath", "Badehaus", "Bathhouse", "♨️", "im Badehaus", "at the bathhouse", 100, "social night",
            "Abends trifft man sich im warmen Wasser; dort wird am ehrlichsten geredet.", "In the evening people meet in the warm water; talk is most honest there.",
            listOf("entspannt im warmen Wasser" to "relaxing in the warm water", "schwitzt im Dampf" to "sweating in the steam", "döst am Beckenrand" to "dozing by the pool")),
        Blueprint("stage", "Bühne", "Stage", "🎪", "an der Bühne", "at the stage", 120, "social night mind",
            "Proben, Lieder, Lampenfieber: abends ist hier etwas los.", "Rehearsals, songs, stage fright: something is on here in the evening.",
            listOf("probt ein Stück" to "rehearsing a play", "sieht einer Probe zu" to "watching a rehearsal", "singt etwas vor" to "singing a tune")),
        Blueprint("observatory", "Sternwarte", "Observatory", "🌠", "in der Sternwarte", "at the observatory", 150, "mind night",
            "Für Nachteulen und Denker: wer hier war, hat nachts etwas zu erzählen.", "For night owls and thinkers: whoever was here has something to tell at night.",
            listOf("sucht einen Stern" to "looking for a star", "zeichnet eine Sternkarte" to "drawing a star chart", "putzt das Fernrohr" to "polishing the telescope")),
    )
    fun blueprint(id: String) = CATALOGUE.firstOrNull { it.id == id }

    /** [houses]: every free spot, nearest to home first · [buildings]: the spots new buildings take, most central first. */
    /** [pip]: where Pip's treehouse stands, [hall]: the town hall; no house and no building ever takes these spots. */
    class Layout(val houses: List<Pair<Float, Float>>, val buildings: List<Pair<Float, Float>>, val pip: Pair<Float, Float>? = null, val hall: Pair<Float, Float>? = null)

    private val layouts = java.util.concurrent.ConcurrentHashMap<String, Layout>()

    private fun dp(ax: Float, ay: Float, bx: Float, by: Float) = hypot((ax - bx) * W, (ay - by) * H)

    /** Distance in dp from a point to the road between two places. */
    private fun toRoad(x: Float, y: Float, a: Place, b: Place): Float {
        val vx = (b.x - a.x) * W; val vy = (b.y - a.y) * H
        val k = ((((x - a.x) * W) * vx + ((y - a.y) * H) * vy) / (vx * vx + vy * vy).coerceAtLeast(1e-3f)).coerceIn(0f, 1f)
        return dp(x, y, a.x + k * (b.x - a.x), a.y + k * (b.y - a.y))
    }

    /** Free spots on [base]: off the roads, clear of the places, in loose rows. */
    fun freeSpots(base: LifeMap): List<Pair<Float, Float>> {
        val spots = mutableListOf<Pair<Float, Float>>()
        var row = 0
        var y = 0.135f
        while (y <= 0.93f) {
            var x = 0.075f + if (row % 2 == 1) 0.055f else 0f
            while (x <= 0.935f) {
                val h = (x * 1000).toInt() * 31 + (y * 1000).toInt() * 17 + base.id.hashCode()
                val jx = x + (Math.floorMod(h, 7) - 3) / 3f * 0.012f
                val jy = y + (Math.floorMod(h / 7, 7) - 3) / 3f * 0.010f
                if (base.places.none { dp(jx, jy, it.x, it.y) < 96f } && base.roads.none { (a, b) -> toRoad(jx, jy, a, b) < 42f }) spots += jx to jy
                x += 0.11f
            }
            y += 0.105f; row++
        }
        return spots
    }

    /**
     * What goes where on [map] (the drawn map, without buildings).
     * The first spots around home are kept for houses; buildings take the most central of the rest.
     */
    fun layout(map: LifeMap): Layout = layouts.getOrPut(map.id) {
        val base = Life.base(map.id)
        val spots = freeSpots(base)
        val home = base.home
        val byHome = spots.sortedBy { dp(it.first, it.second, home.x, home.y) }
        val cx = base.places.map { it.x }.average().toFloat(); val cy = base.places.map { it.y }.average().toFloat()
        val kept = (byHome.size - CATALOGUE.size).coerceIn(0, 8)
        val buildings = byHome.drop(kept).sortedBy { dp(it.first, it.second, cx, cy) }.take(CATALOGUE.size)
        // Close to home, where you see them when the town opens: the last of the spots kept for houses. Only a town with six or more residents moves a house for them.
        val pip = byHome.getOrNull(kept - 1) ?: byHome.lastOrNull { it !in buildings }
        Layout(byHome, buildings, pip, byHome.getOrNull(kept - 2) ?: byHome.lastOrNull { it !in buildings && it != pip })
    }

    /** What stands where on a map: the buildings as places, in the order they were built. */
    fun places(built: List<Built>): Map<String, List<Place>> = built.groupBy { it.map }.mapValues { (map, list) ->
        val spots = layout(Life.base(map)).buildings
        list.mapIndexedNotNull { i, b -> val s = spots.getOrNull(i); val bp = blueprint(b.kind); if (s == null || bp == null) null else bp.place(s.first, s.second) }
    }

    /**
     * For a week a building is news: the companions on that map speak of the NEW well, so the player sees
     * that what they paid for arrived in the world.
     */
    fun freshNote(built: List<Built>, map: String, now: Long = System.currentTimeMillis()): String {
        val fresh = built.filter { it.map == map && now - it.at in 0 until 7 * 86_400_000L }.mapNotNull { b ->
            blueprint(b.kind)?.let { "${it.name} (${((now - b.at) / 86_400_000L).let { d -> if (d == 0L) "heute" else if (d == 1L) "gestern" else "vor $d Tagen" }})" }
        }
        return if (fresh.isEmpty()) "" else " | NEU IM ORT (der Spieler hat es gerade erst bauen lassen): ${fresh.joinToString()}. " +
            "Kommt es vor, dann als NEU – noch ungewohnt, man redet darüber, gern ein Wort der Anerkennung. Nie so, als stünde es schon immer da; nicht in jeder Antwort erwähnen."
    }

    /** Where [n] houses stand on a map that already has [built] buildings, plus the next free lot (if there is room). */
    fun houses(map: LifeMap, built: Int, n: Int): List<Pair<Float, Float>> {
        val l = layout(map)
        val taken = l.buildings.take(built).toSet()
        return l.houses.filter { it !in taken && it != l.pip && it != l.hall }.take(n + 1)
    }
}
