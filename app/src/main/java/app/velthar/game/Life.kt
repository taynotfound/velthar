package app.velthar.game

import app.velthar.data.callName
import app.velthar.data.Character
import app.velthar.data.Kind
import app.velthar.data.Templates
import app.velthar.data.kindOf
import app.velthar.data.tr
import java.util.TimeZone

/**
 * A spot on a map. x/y are 0..1 on the map canvas.
 * tags: home · social · night (evenings) · work (office hours) · outdoor (adventurous) · mind (thinkers) · pet (animals like it)
 */
data class Place(
    val id: String, private val de: String, private val en: String, val emoji: String,
    private val atDe: String, private val atEn: String, val x: Float, val y: Float,
    val tags: Set<String> = emptySet(),
    val keywords: List<String> = emptyList(),
    val acts: List<Pair<String, String>> = emptyList(),
) {
    val name get() = tr(de, en)
    /** "in der Bibliothek" / "in the library" */
    val at get() = tr(atDe, atEn)
    /** Always German: for the prompts. */
    val atPrompt get() = atDe
    val label get() = "$emoji $name"
    /** Whether a free-text scene ("Library, afternoon", "in der Bibliothek") is set here. */
    fun inText(text: String) = text.lowercase().let { t -> listOf(de, en).any { it.lowercase() in t } }
}

data class LifeMap(val id: String, private val de: String, private val en: String, val places: List<Place>, private val roadIds: List<Pair<String, String>>) {
    val name get() = tr(de, en)
    val home get() = places.first { "home" in it.tags }
    fun byId(id: String) = places.first { it.id == id }
    val roads by lazy { roadIds.map { (a, b) -> byId(a) to byId(b) } }
    /** The same map with more places on it, each joined by a path to the place nearest to it. */
    fun with(extra: List<Place>) = copy(places = places + extra,
        roadIds = roadIds + extra.map { e -> e.id to places.minBy { (it.x - e.x) * (it.x - e.x) + (it.y - e.y) * (it.y - e.y) }.id })
}

/** Where a companion is during one stretch of time, and what they're doing there. */
data class Whereabouts(val place: Place, val doing: String, val doingPrompt: String, val from: Long, val until: Long, val asleep: Boolean = false)

/** Two companions at the same place at the same time. */
data class Meeting(val other: Character, val place: Place, val time: Long)

/** What happened during a pause, for the prompt and for the life log. */
data class Pause(val note: String, val route: List<Whereabouts>, val meetings: List<Meeting>, val now: Whereabouts?)

/**
 * Eigenleben: companions live their own day on their world's map while you're away. No AI call and no saved
 * state – where someone is follows from who they are (job, hobbies, traits, early riser or not), the hour and
 * the weekday, the same on every look. So the past can be replayed: after three hours away the reply knows
 * the route in between ("Bibliothek → Markt → Taverne"), who they ran into, and answers from where they are now.
 */
object Life {
    private fun p(id: String, de: String, en: String, emoji: String, atDe: String, atEn: String, x: Float, y: Float,
                  tags: String, keywords: String, vararg acts: Pair<String, String>) =
        Place(id, de, en, emoji, atDe, atEn, x, y, tags.split(' ').filter { it.isNotBlank() }.toSet(),
            keywords.split(' ').filter { it.isNotBlank() }, acts.toList())

    // ------------------------------------------------------------------ Velthar: a fantasy border town
    val HOME = p("home", "Zuhause", "Home", "🏠", "zu Hause", "at home", 0.18f, 0.72f, "home pet", "",
        "räumt auf" to "tidying up", "kocht etwas" to "cooking something", "liest im Sessel" to "reading in the armchair", "döst" to "dozing")
    val MARKET = p("market", "Markt", "Market", "🧺", "auf dem Markt", "at the market", 0.50f, 0.52f, "social work pet",
        "händler handel tausch verkauf markt sammler merchant trade sell collector",
        "feilscht an einem Stand" to "haggling at a stall", "sucht etwas Bestimmtes" to "looking for something specific", "hört den Händlern zu" to "listening to the traders")
    val TAVERN = p("tavern", "Taverne", "Tavern", "🍺", "in der Taverne", "in the tavern", 0.70f, 0.66f, "social night",
        "wein schnaps bier karten barde musik lied würfel wirt wine brandy ale card bard song dice",
        "trinkt etwas" to "having a drink", "spielt Karten" to "playing cards", "hört dem Gerede zu" to "listening to the gossip")
    val LIBRARY = p("library", "Bibliothek", "Library", "📚", "in der Bibliothek", "in the library", 0.32f, 0.30f, "mind work",
        "rune buch büch gelehrt schrift inschrift formel magie wissen archiv studi book scholar lore spell magic",
        "liest in alten Büchern" to "reading old books", "schreibt Notizen ab" to "copying notes", "sucht ein bestimmtes Buch" to "hunting for a certain book")
    val WORKSHOP = p("workshop", "Werkstatt", "Workshop", "🔨", "in der Werkstatt", "in the workshop", 0.36f, 0.86f, "work",
        "schmied handwerk werkstatt repar alchem tüft smith craft tinker forge",
        "bastelt an etwas" to "tinkering with something", "repariert etwas" to "repairing something", "sortiert Werkzeug" to "sorting tools")
    val FOREST = p("forest", "Wald", "Forest", "🌲", "im Wald", "in the forest", 0.84f, 0.18f, "outdoor pet",
        "jäger fährte jagd wald kräuter hunter tracker hunt forest wood herb",
        "streift durch den Wald" to "roaming the forest", "sammelt Kräuter" to "gathering herbs", "folgt einer Spur" to "following a trail")
    val RIVER = p("river", "Flussufer", "Riverbank", "🌊", "am Fluss", "by the river", 0.88f, 0.48f, "outdoor pet",
        "fisch boot fluss angel schwimm meer fish boat river swim sea",
        "sitzt am Wasser" to "sitting by the water", "lässt Steine springen" to "skipping stones", "beobachtet die Boote" to "watching the boats")
    val TEMPLE = p("temple", "Tempel", "Temple", "🕯️", "im Tempel", "at the temple", 0.56f, 0.20f, "mind",
        "priest gebet heil tempel glaube göttin gott pray heal temple faith",
        "sitzt still in einer Bank" to "sitting quietly in a pew", "zündet eine Kerze an" to "lighting a candle", "redet mit einer Priesterin" to "talking to a priestess")
    val GATE = p("gate", "Stadttor", "Town gate", "🏰", "am Stadttor", "at the town gate", 0.12f, 0.36f, "outdoor work",
        "wache soldat ritter krieg schwert söldner reise guard soldier knight sword mercenar travel",
        "plaudert mit den Wachen" to "chatting with the guards", "beobachtet Reisende" to "watching travellers", "wartet auf jemanden" to "waiting for someone")
    val GARDEN = p("garden", "Gärten", "Gardens", "🌿", "in den Gärten", "in the gardens", 0.62f, 0.88f, "outdoor pet",
        "garten blume pflanz gärtner garden flower plant",
        "spaziert zwischen den Beeten" to "strolling between the beds", "sitzt unter einem Baum" to "sitting under a tree", "pflückt etwas" to "picking something")

    val VELTHAR = LifeMap("velthar", "Velthar – Grenzstadt", "Velthar – border town",
        listOf(HOME, MARKET, TAVERN, LIBRARY, WORKSHOP, FOREST, RIVER, TEMPLE, GATE, GARDEN),
        listOf("home" to "market", "home" to "gate", "home" to "workshop", "market" to "tavern", "market" to "library",
            "market" to "temple", "market" to "garden", "tavern" to "river", "tavern" to "garden", "library" to "gate",
            "library" to "temple", "temple" to "forest", "forest" to "river", "workshop" to "garden"))

    // ------------------------------------------------------------------ Halvern: a city today
    val CITY = LifeMap("halvern", "Halvern – Großstadt", "Halvern – the city", listOf(
        p("flat", "Wohnung", "Flat", "🏠", "in der Wohnung", "at the flat", 0.16f, 0.70f, "home pet", "",
            "scrollt auf dem Sofa" to "scrolling on the sofa", "kocht Nudeln" to "cooking pasta", "räumt halbherzig auf" to "half-heartedly tidying", "schaut eine Serie" to "watching a show"),
        p("cafe", "Café", "Café", "☕", "im Café", "at the café", 0.42f, 0.56f, "social",
            "café kaffee barista latte kuchen backen schreib autor coffee cake writer",
            "trinkt einen Kaffee am Fenster" to "having coffee by the window", "tippt etwas in den Laptop" to "typing on a laptop", "beobachtet die Leute" to "people-watching"),
        p("office", "Büro", "Office", "🏢", "im Büro", "at the office", 0.66f, 0.24f, "work",
            "büro office firma agentur programmier entwickler startup anwalt manager bank verkauf marketing design developer lawyer",
            "sitzt in einem Meeting" to "stuck in a meeting", "beantwortet Mails" to "answering emails", "holt sich den fünften Kaffee" to "getting the fifth coffee"),
        p("uni", "Uni & Bibliothek", "Uni & library", "🎓", "in der Uni", "at the uni", 0.36f, 0.24f, "mind work",
            "uni studi bibliothek buch forsch student lehr professor wissenschaft book research",
            "lernt in der Bibliothek" to "studying in the library", "sitzt in einer Vorlesung" to "sitting in a lecture", "diskutiert in der Mensa" to "arguing in the canteen"),
        p("park", "Stadtpark", "City park", "🌳", "im Park", "in the park", 0.62f, 0.62f, "outdoor pet",
            "park jogg lauf hund natur spazier picknick frisbee dog nature walk",
            "joggt eine Runde" to "jogging a lap", "liegt auf der Wiese" to "lying on the grass", "füttert die Enten" to "feeding the ducks"),
        p("gym", "Fitnessstudio", "Gym", "🏋️", "im Fitnessstudio", "at the gym", 0.86f, 0.40f, "outdoor",
            "gym fitness sport training boxen muskel kampf yoga coach trainer boxing",
            "trainiert" to "working out", "wartet aufs Gerät" to "waiting for a machine", "redet mit dem Trainer" to "talking to the trainer"),
        p("club", "Club am Hafen", "Club by the harbour", "🎧", "im Club", "at the club", 0.86f, 0.82f, "social night",
            "club party dj tanz musik feiern bar cocktail nacht dance music",
            "tanzt" to "dancing", "steht an der Bar" to "at the bar", "redet mit dem DJ" to "talking to the DJ"),
        p("spaeti", "Späti", "Corner shop", "🏪", "am Späti", "at the corner shop", 0.30f, 0.86f, "social night pet",
            "späti bier kiosk nachbar nachbarschaft kiosk neighbour",
            "trinkt ein Bier auf dem Bordstein" to "having a beer on the kerb", "quatscht mit dem Besitzer" to "chatting with the owner", "kauft Chips" to "buying crisps"),
        p("studio", "Atelier", "Studio", "🎨", "im Atelier", "at the studio", 0.12f, 0.38f, "work mind",
            "kunst mal zeichn foto design musik gitarre schrauber werkstatt tattoo art paint draw photo guitar",
            "arbeitet an einem Bild" to "working on a picture", "probiert etwas Neues aus" to "trying something new", "räumt Farben weg" to "putting paints away"),
    ), listOf("flat" to "cafe", "flat" to "spaeti", "flat" to "studio", "cafe" to "uni", "cafe" to "park", "cafe" to "spaeti",
        "uni" to "office", "uni" to "studio", "office" to "gym", "park" to "gym", "park" to "club", "spaeti" to "club"))

    // ------------------------------------------------------------------ Aschezeit: after the fall
    val ASH = LifeMap("aschezeit", "Aschezeit – Siedlung", "Ash Age – settlement", listOf(
        p("shelter", "Unterschlupf", "Shelter", "🛖", "im Unterschlupf", "at the shelter", 0.18f, 0.72f, "home pet", "",
            "flickt Kleidung" to "patching clothes", "zählt Vorräte" to "counting supplies", "schläft unruhig" to "sleeping fitfully"),
        p("pump", "Wasserpumpe", "Water pump", "🚰", "an der Pumpe", "at the pump", 0.46f, 0.54f, "social work pet",
            "wasser pumpe baron handel water trade",
            "steht in der Schlange" to "queueing", "verhandelt um Becher" to "bargaining for cups", "hört Gerüchte" to "hearing rumours"),
        p("scrap", "Schrottmarkt", "Scrap market", "⚙️", "auf dem Schrottmarkt", "at the scrap market", 0.70f, 0.70f, "social",
            "schrott händler tausch markt sammler merchant trade scrap collector",
            "feilscht um Patronen" to "haggling over bullets", "durchwühlt eine Kiste" to "digging through a crate", "verkauft etwas" to "selling something"),
        p("church", "Schrottkirche", "Scrap church", "🔧", "in der Schrottkirche", "at the scrap church", 0.34f, 0.86f, "work mind",
            "repar mechan bastel glaube beicht tüft maschin repair mechanic faith machine",
            "repariert ein Funkgerät" to "repairing a radio", "legt eine Beichte ab" to "confessing", "hilft beim Schweißen" to "helping with welding"),
        p("bunker", "Alter Bunker", "Old bunker", "🚪", "im alten Bunker", "in the old bunker", 0.30f, 0.28f, "mind",
            "bunker archiv buch wissen karte alte welt book knowledge map",
            "liest vergilbte Akten" to "reading yellowed files", "sortiert Karten der alten Welt" to "sorting old-world maps", "lauscht dem Funk" to "listening to the radio"),
        p("ruins", "Ruinenfeld", "Ruins", "🏚️", "in den Ruinen", "in the ruins", 0.84f, 0.38f, "outdoor pet",
            "plünder sammler such ruine späher scout jäger hunter loot",
            "durchsucht ein eingestürztes Haus" to "searching a collapsed house", "folgt Hundespuren" to "following dog tracks", "versteckt einen Fund" to "hiding a find"),
        p("glimmer", "Glimmerzone", "Glimmer zone", "☢️", "am Rand der Glimmerzone", "at the edge of the glimmer zone", 0.82f, 0.12f, "outdoor",
            "glimmer gefahr schatz strahl danger treasure",
            "späht mit Maske ins Grüne" to "peering into the green with a mask", "sammelt glimmernde Splitter" to "collecting glowing shards"),
        p("caravan", "Karawanenlager", "Caravan camp", "🐫", "im Karawanenlager", "at the caravan camp", 0.56f, 0.24f, "social night",
            "karawane lied reise fahrend musik caravan song travel music",
            "singt am Feuer mit" to "singing along by the fire", "hört Reisegeschichten" to "listening to travel tales", "spielt um Schulden" to "gambling for debts"),
        p("tower", "Wachturm", "Watchtower", "🗼", "auf dem Wachturm", "on the watchtower", 0.10f, 0.36f, "outdoor work",
            "wache schütze soldat kämpf waffe guard shooter soldier fight weapon",
            "hält Wache" to "keeping watch", "putzt ein Gewehr" to "cleaning a rifle", "zählt Staubwolken am Horizont" to "counting dust clouds on the horizon"),
    ), listOf("shelter" to "pump", "shelter" to "tower", "shelter" to "church", "pump" to "scrap", "pump" to "bunker", "pump" to "caravan",
        "scrap" to "church", "scrap" to "ruins", "bunker" to "tower", "bunker" to "caravan", "caravan" to "glimmer", "ruins" to "glimmer"))

    val MAPS = listOf(VELTHAR, CITY, ASH)
    /** The map as it was drawn, without what the player built. */
    fun base(id: String) = MAPS.firstOrNull { it.id == id } ?: VELTHAR

    /**
     * What the player has built in their town (game/Town.kt, Build), by map id. These are places like any other:
     * companions go there, meet there and tell you about it. Set by the view model whenever the save changes.
     */
    @Volatile var built: Map<String, List<Place>> = emptyMap()
        set(v) { field = v; grown = emptyMap() }
    @Volatile private var grown: Map<String, LifeMap> = emptyMap()

    /** The map companions live on: the drawn one plus the player's buildings. */
    fun map(id: String): LifeMap {
        val b = base(id)
        val extra = built[b.id]
        if (extra.isNullOrEmpty()) return b
        return grown[b.id] ?: b.with(extra).also { grown = grown + (b.id to it) }
    }

    // Kept for older callers and tests: the Velthar map.
    val PLACES get() = VELTHAR.places
    val ROADS get() = VELTHAR.roads

    /** Within this time after the last message you're still together in the chat scene. */
    const val TOGETHER_MS = 30 * 60_000L
    /** A shared scene (a ship, a story) holds the day plan this long after it was last played. */
    const val SCENE_MS = 12 * 3_600_000L
    const val STORY_SCENE = "in »"

    private val HERE = Regex("(?:^|[.!?*,;:–]\\s*|\\bund )(?:(?:jetzt|nun|dann|später|now|then) )?(?:wir|we)\\s?(?:stehen|sitzen|liegen|sind|schlendern|spazieren|stand|sit|lie|are|'re)\\s(?:(?:jetzt|gerade|nun|zusammen|gemeinsam|beide|endlich|wieder|now|both|together|finally)\\s)*((?:an|am|auf|im|in|bei|beim|vor|unter|on|at|aboard|by)\\s[^.,!?*;:–\\n]{3,48})([^.!?*\\n]*[.!?*]?)", RegexOption.IGNORE_CASE)
    private val LEAVES = Regex("\\bich (?:muss|müsste|geh|gehe|fahre?)\\b[^.!?]{0,24}\\b(?:nach hause|heim)\\b|\\bich muss (?:jetzt |dann |leider |mal |langsam )*(?:los|weg)\\b|\\bbis (?:morgen|später|bald|dann)\\b\\s*(?:$|[.!,*])|\\bmach'?s gut\\b|\\bauf wiedersehen\\b|\\bi(?:'ve got| have|'ve| must| should| need)? ?(?:to )?(?:go home|head home|get going)\\b|\\bsee you (?:tomorrow|later|soon)\\b|\\bgoodbye\\b", RegexOption.IGNORE_CASE)
    /** "We are standing on the deck of the Gull": the player just says where the two are, and the model may forget to note it. A question or a "not" is no place. */
    fun placeSaid(text: String): String? = HERE.find(text)?.takeIf { !it.groupValues[2].endsWith("?") && !Regex("\\b(nicht|kein\\w*|not|no)\\b", RegexOption.IGNORE_CASE).containsMatchIn(it.value) }?.groupValues?.get(1)?.trim()?.substringBefore(" und ")?.substringBefore(" and ")
    /** The player says goodbye: whatever place the two shared, it's over. */
    fun leaves(text: String) = LEAVES.containsMatchIn(text)

    /** Still out there with you (ship, adventure)? Then they are there – not wherever the day plan would put them. */
    fun inScene(c: Character, now: Long = System.currentTimeMillis()) = c.scene.isNotBlank() && now - c.sceneAt < SCENE_MS
    /** Where the two of you are after a reply. [where]: what the model noted. A scene from days ago is over, whatever is left of it in the save. */
    fun sceneAfter(c: Character, said: String, where: String?, nudge: Boolean = false, now: Long = System.currentTimeMillis()): String { val old = if (inScene(c, now)) c.scene else ""
        return when { where != null -> if (where.trim().lowercase() in PARTED) "" else where.trim(); nudge -> old; else -> placeSaid(said)?.takeIf { app.velthar.ui.roomFor(it) != null } ?: if (old.startsWith(STORY_SCENE) || !leaves(said)) old else "" } }
    private val PARTED = setOf("getrennt", "weg", "allein", "parted", "apart", "-", "none")
    /** The place a message is remembered by: only one you went to together, not an adventure and not a walk through your town. */
    fun placeOf(scene: String, now: Long = System.currentTimeMillis()): app.velthar.data.Where? = scene.takeIf { it.isNotBlank() && !it.startsWith(STORY_SCENE) && !Partner.walking(it) }?.let { app.velthar.data.Where(it, clock(now)) }
    private const val SLOT_MS = 90 * 60_000L
    private const val HOUR = 3_600_000L

    private fun cats(c: Character) = Templates.companion(c.fromTemplate)?.categories.orEmpty() + c.categories.filterValues { it.isNotBlank() }

    private fun text(c: Character): String {
        val cs = cats(c)
        return listOf("Job", "Hobbys", "Persönliche Ziele", "Kernkonzept", "Backstory").mapNotNull { cs[it] }.joinToString(" ").lowercase() + " " + c.tagline.lowercase()
    }

    private val MODERN = Regex("\\b(handy|smartphone|laptop|büro|office|café|uni\\b|studium|studiert|student|wg\\b|wohnung|auto\\b|instagram|tiktok|app\\b|online|e-mail|mail|club|startup|bus\\b|job im|barista|programmier|fitness|gym|netflix|serie)")
    private val MODERN_SURE = Regex("\\b(smartphone|laptop|programmier|instagram|tiktok|netflix|startup|barista|e-mail|influencer|software)")
    // Unmistakable words decide alone; weaker hints ("Ruine" fits a fantasy story too) need a second, different one.
    private val ASHEN_SURE = Regex("\\b(wasserbaron|glimmer|blitzsommer|ödland|apokalyp|wasteland)")
    private val ASHEN = Regex("\\b(bunker|ruine|schrott|karawane|plünder|scrap|ruins|geigerzähler|gasmaske)")

    private fun hints(r: Regex, t: String) = r.findAll(t).map { it.groupValues[1].take(4) }.toSet().size

    /** The map a character lives on: set by the player, else from the story world they were met in, else guessed. */
    fun mapOf(c: Character): LifeMap {
        if (c.homeWorld.isNotBlank()) return map(c.homeWorld)
        val t = text(c) + " " + cats(c)["Aussehen"].orEmpty().lowercase()
        return when {
            ASHEN_SURE.containsMatchIn(t) || hints(ASHEN, t) >= 2 -> map(ASH.id)
            MODERN_SURE.containsMatchIn(t) || hints(MODERN, t) >= 2 -> map(CITY.id)
            else -> map(VELTHAR.id)
        }
    }

    private fun cat(c: Character, key: String) = cats(c)[key].orEmpty().lowercase()

    /** Waking and bedtime hour: early risers are up at 6, night owls stay out late. */
    private fun day(c: Character): Pair<Int, Int> {
        val early = cat(c, "Frühaufsteher?")
        return when {
            early.isBlank() -> 8 to 23
            // closing \b: "noch vor sechs" is no "no"
            Regex("\\b(nein|no|never|nie|nachteule|night\\w*)\\b").containsMatchIn(early) -> 10 to 26
            Regex("\\b(ja|yes|früh|early|immer|always)").containsMatchIn(early) -> 6 to 22
            else -> 8 to 23
        }
    }

    /** The place their job is at (most job keywords), if the job says so. */
    fun jobPlace(c: Character): Place? {
        val job = cat(c, "Job").ifBlank { return null }
        return mapOf(c).places.map { it to it.keywords.count { k -> k in job } }.filter { it.second > 0 }.maxByOrNull { it.second }?.first
    }

    private fun weekend(time: Long, tz: TimeZone) = Math.floorMod(Math.floorDiv(localMs(time, tz), 24 * HOUR) + 3, 7L) >= 5   // epoch day 0 was a Thursday

    /** How much each place pulls this character at [hour] (job and hobbies count most; work by day, going out at night). */
    fun weights(c: Character, hour: Int = 14, weekend: Boolean = false): Map<Place, Int> {
        val t = text(c)
        val trait = c.traits
        val pet = c.kindOf == Kind.PET
        val job = jobPlace(c)
        val extro = trait["extro"] ?: 0
        val adv = trait["abenteuer"] ?: 0
        val mind = (trait["stratege"] ?: 0) + (trait["intuitiv"] ?: 0)
        return mapOf(c).places.associateWith { p ->
            var w = 2 + p.keywords.count { it in t } * 4
            if ("social" in p.tags) w += (extro / 6).coerceAtLeast(-1)
            if ("outdoor" in p.tags) w += adv / 3
            if ("mind" in p.tags) w += mind / 5
            if ("home" in p.tags) w += (-extro / 6).coerceAtLeast(0) + 1
            if ("night" in p.tags) w += if (hour >= 19 || hour < 3) 4 else -2
            if ("work" in p.tags && hour in 9..16 && !weekend) w += 1
            if (p == job && hour in 9..16 && !weekend) w += 10
            if (pet) w = if ("pet" in p.tags) w + 3 else 0
            w.coerceAtLeast(0)
        }
    }

    private fun mix(a: Long, b: Long): Long {
        var x = a * -0x61c8864680b583ebL + b
        x = (x xor (x ushr 33)) * -0xae502812aa7333L
        x = (x xor (x ushr 33)) * -0x3b314601e57a13adL
        return x xor (x ushr 33)
    }

    private fun localMs(time: Long, tz: TimeZone) = time + tz.getOffset(time)
    private fun hourOf(time: Long, tz: TimeZone) = Math.floorMod(localMs(time, tz) / HOUR, 24L).toInt()

    private fun asleep(c: Character, time: Long, tz: TimeZone): Boolean {
        val (wake, bed) = day(c)
        val h = hourOf(time, tz)
        val hh = if (h < wake) h + 24 else h
        return hh >= bed
    }

    /** The place for one slot; often someone simply stays where they were. */
    private fun placeFor(c: Character, slot: Long, tz: TimeZone, depth: Int = 0): Place {
        val start = slotStart(slot, tz)
        if (asleep(c, start, tz)) return mapOf(c).home
        if (celebrates(c, start, tz) != null) return square(mapOf(c))
        val seed = mix(c.id.hashCode().toLong(), slot)
        if (depth < 6 && (seed ushr 7) % 2 == 0L && !asleep(c, start - SLOT_MS, tz)) return placeFor(c, slot - 1, tz, depth + 1)
        val w = weights(c, hourOf(start, tz), weekend(start, tz)).filterValues { it > 0 }
        val total = w.values.sum().coerceAtLeast(1)
        var r = ((seed ushr 17) % total).toInt()
        for ((p, n) in w) { if (r < n) return p; r -= n }
        return mapOf(c).home
    }

    /** Where your own towns celebrate. */
    fun square(map: LifeMap): Place = map.byId(when (map.id) { CITY.id -> "park"; ASH.id -> "pump"; else -> "market" })
    /** What your town celebrates at [time]; the same kind of feasts as everywhere else, once a week. */
    fun feast(map: LifeMap, time: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): Feast? =
        Feast.forced ?: if (hourOf(time, tz) !in Feast.HOURS) null else Feast.on("home:" + map.id, map.id, java.time.LocalDate.ofEpochDay(Math.floorDiv(localMs(time, tz), 24 * HOUR)))
    /** Whoever is awake, off work and in the mood goes there. */
    private fun celebrates(c: Character, start: Long, tz: TimeZone): Feast? { val h = hourOf(start, tz)
        if (h in 9..16 && !weekend(start, tz) && jobPlace(c) != null || !Feast.comes(c.id, h)) return null
        return feast(mapOf(c), start, tz) }

    private fun slotOf(time: Long, tz: TimeZone) = Math.floorDiv(localMs(time, tz), SLOT_MS)
    private fun slotStart(slot: Long, tz: TimeZone) = slot * SLOT_MS - tz.getOffset(slot * SLOT_MS)

    /** Where the character is at [time] on their own (ignoring the chat) – the stretch merged with equal neighbours. */
    fun at(c: Character, time: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): Whereabouts {
        val slot = slotOf(time, tz)
        val p = placeFor(c, slot, tz)
        val sleeping = asleep(c, slotStart(slot, tz), tz)
        var a = slot; while (slot - a < 16 && placeFor(c, a - 1, tz) == p && asleep(c, slotStart(a - 1, tz), tz) == sleeping) a--
        var b = slot; while (b - slot < 16 && placeFor(c, b + 1, tz) == p && asleep(c, slotStart(b + 1, tz), tz) == sleeping) b++
        val pick = mix(c.id.hashCode().toLong(), a) ushr 3
        val working = !sleeping && p == jobPlace(c) && hourOf(slotStart(slot, tz), tz) in 9..16 && !weekend(time, tz)
        val party = if (sleeping || working) null else celebrates(c, slotStart(slot, tz), tz)
        val (de, en) = when {
            party != null && c.kindOf != Kind.PET -> Feast.deed(party.acts, c.id, hourOf(slotStart(slot, tz), tz))
            sleeping -> "schläft" to "asleep"
            working -> "arbeitet" to "at work"
            c.kindOf == Kind.PET -> PET_ACTIVITIES[pick.mod(PET_ACTIVITIES.size)]
            p.acts.isNotEmpty() -> p.acts[pick.mod(p.acts.size)]
            else -> "ist dort" to "is there"
        }
        return Whereabouts(p, tr(de, en), if (party != null) "$de (heute wird dort gefeiert: ${party.title})" else de, slotStart(a, tz), slotStart(b + 1, tz), sleeping)
    }
    private val PET_ACTIVITIES = listOf("schnüffelt herum" to "sniffing around", "döst in der Sonne" to "dozing in the sun", "jagt etwas Unsichtbares" to "chasing something invisible", "beobachtet alles" to "watching everything")

    /** The stretches between [from] and [to], oldest first, at most [max] (the newest kept). */
    fun route(c: Character, from: Long, to: Long, tz: TimeZone = TimeZone.getDefault(), max: Int = 6): List<Whereabouts> {
        if (to <= from) return emptyList()
        val out = mutableListOf<Whereabouts>()
        var t = maxOf(from, to - 24 * HOUR)   // after days away, the last day is what counts
        var guard = 0
        while (t < to && guard++ < 200) {
            val w = at(c, t, tz)
            if (out.lastOrNull()?.let { it.place == w.place && it.doing == w.doing } != true) out += w
            t = w.until.coerceAtLeast(t + 60_000L)
        }
        return out.takeLast(max)
    }

    /** The day plan from now on (for the map), up to [hours] ahead. */
    fun plan(c: Character, from: Long = System.currentTimeMillis(), hours: Int = 12, tz: TimeZone = TimeZone.getDefault()) =
        route(c, from, from + hours * HOUR, tz, max = 8)

    /**
     * Who [c] ran into on the way: other companions on the same map, awake, at the same (non-home) place in the
     * same stretch. At most [max], the newest kept.
     */
    fun meetings(c: Character, others: List<Character>, route: List<Whereabouts>, tz: TimeZone = TimeZone.getDefault(), max: Int = 2): List<Meeting> {
        val map = mapOf(c)
        val mates = others.filter { it.id != c.id && !it.isPlayer && !it.dead && mapOf(it).id == map.id }
        val out = mutableListOf<Meeting>()
        for (w in route) {
            if (w.asleep || "home" in w.place.tags) continue
            val mid = w.from + (w.until - w.from) / 2
            mates.forEach { o -> at(o, mid, tz).takeIf { it.place == w.place && !it.asleep }?.let { if (out.none { m -> m.other.id == o.id }) out += Meeting(o, w.place, mid) } }
        }
        return out.takeLast(max)
    }

    /** Others at the same place right now (for the map's "🤝"). */
    fun company(c: Character, others: List<Character>, now: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): List<Character> {
        val w = at(c, now, tz)
        if (w.asleep || "home" in w.place.tags) return emptyList()
        return meetings(c, others, listOf(w.copy(from = now, until = now)), tz, max = 5).map { it.other }
    }

    /** Still in the chat scene with you (the last message is recent)? */
    fun together(lastMessage: Long?, now: Long = System.currentTimeMillis()) = lastMessage != null && now - lastMessage < TOGETHER_MS

    fun duration(ms: Long): String {
        val min = ms / 60_000L
        return when {
            min < 60 -> "$min Minuten"
            min < 120 -> "eine Stunde"
            min < 48 * 60 -> "${min / 60} Stunden"
            else -> "${min / (24 * 60)} Tage"
        }
    }

    fun clock(time: Long, tz: TimeZone = TimeZone.getDefault()) = Math.floorMod(localMs(time, tz) / 60_000L, 24L * 60).let { "%02d:%02d".format(it / 60, it % 60) }

    fun daypart(time: Long, tz: TimeZone = TimeZone.getDefault()) = when (hourOf(time, tz)) {
        in 5..10 -> "Morgen"; in 11..13 -> "Mittag"; in 14..17 -> "Nachmittag"; in 18..22 -> "Abend"; else -> "späte Nacht"
    }

    /**
     * For the prompt: how much time passed since the last message, and – after a longer pause – what the
     * character did meanwhile, who they met, and where they are now. Empty note when the scene simply goes on.
     */
    fun pause(c: Character, lastMessage: Long?, now: Long = System.currentTimeMillis(), others: List<Character> = emptyList(), tz: TimeZone = TimeZone.getDefault()): Pause {
        val none = Pause("", emptyList(), emptyList(), null)
        if (lastMessage == null) return none
        val gap = now - lastMessage
        val name = c.name.callName()
        if (gap < 3 * 60_000L) return none
        // A chat scene holds; an adventure doesn't follow you into the private chat.
        if (gap >= TOGETHER_MS && inScene(c, now) && !c.scene.startsWith(STORY_SCENE)) return none.copy(note = " | ZEIT: Seit der letzten Nachricht sind ${duration(gap)} vergangen, jetzt ist ${daypart(now, tz)} (${clock(now, tz)}). " +
            "Ihr seid aber noch zusammen ${c.scene} – $name ist nicht weggegangen und lebt nicht den normalen Tag. Zeig in einem Halbsatz, was dort inzwischen passiert ist, dann reagiere.")
        if (gap < TOGETHER_MS) return none.copy(note = " | ZEIT: Seit der letzten Nachricht sind ${duration(gap)} vergangen. Die Szene ist nicht eingefroren: $name hat inzwischen kurz etwas getan " +
            "oder die Stimmung hat sich verschoben – zeig das in einem Halbsatz, dann reagiere.")
        val r = route(c, lastMessage + TOGETHER_MS / 2, now, tz)
        val cur = at(c, now, tz)
        val met = meetings(c, others, r, tz)
        val here = company(c, others, now, tz)
        val path = r.joinToString(" → ") { "${it.place.atPrompt} (${it.doingPrompt}, ab ${clock(maxOf(it.from, lastMessage), tz)})" }
        val meetNote = met.takeIf { it.isNotEmpty() }?.joinToString("; ", " Unterwegs getroffen: ") { "${it.other.name} ${it.place.atPrompt} (gegen ${clock(it.time, tz)})" }.orEmpty() +
            (if (met.isNotEmpty()) " – erzähl, wenn es passt, kurz und stimmig davon (wie ${name} zu der Person steht, ergibt sich aus euren Profilen)." else "")
        val hereNote = here.takeIf { it.isNotEmpty() }?.joinToString(", ", " Gerade auch dort: ", ".") { it.name }.orEmpty()
        val note = " | ZEIT: Seit der letzten Nachricht sind ${duration(gap)} vergangen, jetzt ist ${daypart(now, tz)} (${clock(now, tz)}). " +
            "Die alte Szene ist vorbei – $name hat das eigene Leben weitergeführt: $path.$meetNote Gerade ist $name ${cur.place.atPrompt} und ${cur.doingPrompt}.$hereNote " +
            "Antworte von dort aus und lass die Zeit spürbar sein: erwähne beiläufig etwas Konkretes, das inzwischen passiert ist. " +
            "Knüpft der Spieler direkt an die alte Szene an, reagiere glaubwürdig darauf (z. B. ist $name längst woanders, hat gewartet und ist ungeduldig geworden, oder holt den Spieler dort ab) – " +
            "tu nicht so, als sei keine Zeit vergangen. " +
            "Hänge außerdem <lived>EIN Satz in der dritten Person: was $name in der Zwischenzeit wirklich erlebt hat (Ort, Ereignis, ggf. mit wem; gern mit einer kleinen alltäglichen Sünde: genascht, geflunkert, gelästert, verschlafen)</lived> an – genau das, was du andeutest, damit es sich gemerkt wird."
        return Pause(note, r, met, cur)
    }

    fun gapNote(c: Character, lastMessage: Long?, now: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault(), others: List<Character> = emptyList()) =
        pause(c, lastMessage, now, others, tz).note

    /** Recent life for the prompt, so later replies stay consistent with what was told before. */
    fun recent(c: Character, now: Long = System.currentTimeMillis()): String {
        val log = c.lifeLog.filter { now - it.time < 7 * 24 * HOUR }.takeLast(4)
        if (log.isEmpty()) return ""
        val name = c.name.callName()
        return " | ZULETZT ERLEBT (bleib dabei, greif es auf, wenn es passt; nichts widersprechen): " + log.joinToString(" / ") { e ->
            val ago = duration(now - e.time).let { if (now - e.time < HOUR) "eben" else "vor $it" }
            val told = if (e.by.isNotBlank() && !e.by.equals(name, true)) " (laut ${e.by})" else ""
            "$ago, ${e.place}: ${e.text.take(180)}$told"
        }
    }
}
