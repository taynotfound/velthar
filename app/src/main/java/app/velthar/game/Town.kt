package app.velthar.game

import app.velthar.data.tr

/**
 * Velthar, the town every player stands in (CONCEPT.md 4a). Each place does something; the townsfolk are always
 * there and say the same line to every player at the same moment, so the town is never empty.
 */
object Town {
    private fun p(id: String, de: String, en: String, emoji: String, atDe: String, atEn: String, x: Float, y: Float, tags: String = "") =
        Place(id, de, en, emoji, atDe, atEn, x, y, tags.split(' ').filter { it.isNotBlank() }.toSet())

    val SQUARE = p("square", "Marktplatz", "Market square", "⛲", "auf dem Marktplatz", "on the market square", 0.50f, 0.47f, "social")
    val TAVERN = p("tavern", "Taverne", "Tavern", "🍺", "in der Taverne", "in the tavern", 0.81f, 0.62f, "social")
    val GATE = p("gate", "Stadttor", "Town gate", "🏰", "am Stadttor", "at the town gate", 0.50f, 0.17f)
    val RAVEN = p("raven", "Rabenturm", "Raven tower", "🕊️", "am Rabenturm", "at the raven tower", 0.17f, 0.27f)
    val MASKS = p("masks", "Maskenhaus", "House of Masks", "🎭", "im Maskenhaus", "in the House of Masks", 0.83f, 0.25f)
    val GARDEN = p("garden", "Gärten", "Gardens", "🌿", "in den Gärten", "in the gardens", 0.19f, 0.66f, "outdoor")
    val HOME = p("home", "Heimweg", "Way home", "🏠", "auf dem Heimweg", "on the way home", 0.50f, 0.84f, "home")

    val PLAN = LifeMap("town", "Velthar", "Velthar", listOf(HOME, SQUARE, TAVERN, GATE, RAVEN, MASKS, GARDEN),
        listOf("square" to "tavern", "square" to "gate", "square" to "raven", "square" to "masks", "square" to "garden", "square" to "home",
            "garden" to "home", "tavern" to "home"))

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
