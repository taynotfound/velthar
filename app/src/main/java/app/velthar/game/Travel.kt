package app.velthar.game

import app.velthar.data.callName
import app.velthar.data.label
import app.velthar.data.tr
import java.util.Calendar

/*
 * Travelling (CONCEPT.md 4d): from the town hall of your own town to the generated villages and to the cities of
 * the other worlds. Both become the same thing here, a Destination: a map with places, and people who are
 * somewhere on it at this hour. No AI call and no saved state; it all follows from the village and the clock.
 */

/** Someone you can meet away from home. [talk]: a scene with them can begin (adults only). */
class Local(
    val id: String, val name: String, val face: String, val job: String, val line: String,
    val about: List<Pair<String, String>> = emptyList(),   // what you learn when you stop at them: title to text
    val wares: List<String> = emptyList(),
    val brief: String = "",                                // for the narrator, always German; the player can read it in the story's state
    val talk: Boolean = true,
    val needs: Boolean = false,                            // would like a hand (game/Errands.kt)
    val trouble: String = "",                              // what it is really about: enough for a whole text adventure
)

/** Where someone is right now, and what they are doing there. */
class Stay(val who: Local, val site: String, val doing: String, val asleep: Boolean = false)

/** A house people live in. */
class Home(val id: String, val x: Float, val y: Float, val name: String)

/** What there is to find out at a place. */
class Note(val title: String, val text: String)

class Destination(
    val id: String, val name: String, val about: String, val worldId: String, val villageId: String?,
    val plan: LifeMap, val homes: List<Home>,
    /** Which kind of place each one is ("tavern2" is a "tavern"): decides its model and its room. */
    private val kinds: Map<String, String>,
    private val notes: (String) -> List<Note>,
    private val stays: (Long) -> List<Stay>,
) {
    /** The world as it is drawn: a village brings its own way of building. */
    val look: String get() = villageId?.let(Folkways::world) ?: id
    fun kind(site: String) = kinds[site] ?: site
    fun notesAt(site: String) = notes(site)
    /** Where the feasts are held; null where there is no square or market under the open sky. */
    val square: String? = plan.places.firstOrNull { kind(it.id) == "square" }?.id ?: plan.places.firstOrNull { kind(it.id) == "market" }?.id
    /** The feast of this day, also before it begins and after it is over. */
    fun feastOn(day: java.time.LocalDate) = if (square == null) null else Feast.on(id, worldId, day)
    /** The feast that is going on right now. */
    fun feast(now: Long) = if (square == null) null else Feast.forced ?: feastOn(Feast.day(now))?.takeIf { Feast.hour(now) in Feast.HOURS }
    fun staysAt(now: Long): List<Stay> { val all = stays(now); val f = feast(now) ?: return all; val hour = Feast.hour(now); val keep = all.groupBy { it.site }.mapNotNull { (site, l) -> l.first().who.id.takeIf { !site.startsWith("home:") && (l.size > 1 || kind(site) == "gate") } }.toSet()
        // One stays behind in every shop and at the gate; whoever is ill-tempered or busy comes later.
        return all.map { s -> if (s.asleep) s else if (s.site == square || s.who.id !in keep && Feast.comes(s.who.id, hour)) Stay(s.who, square!!, Feast.act(if (s.who.talk) f.acts else Feast.PLAY, s.who.id, hour)) else s } }
    fun nameOf(site: String) = plan.places.firstOrNull { it.id == site }?.name ?: homes.firstOrNull { it.id == site }?.name
}

object Travel {
    /** Marks the running visit to a place among the player's stories. */
    fun tag(destination: String) = "besuch:$destination"

    fun find(id: String, villages: List<Village>): Destination? = Cities.of(id) ?: villages.firstOrNull { it.id == id }?.let { VillageTown.of(it) }
}

/** A generated village as a place to walk through: its people get houses, work and an evening. */
object VillageTown {
    private val HIDDEN = setOf("Taschendieb", "Hehler", "Schmuggler", "Einbrecher", "Dunkler Alchemist", "Dunkler Magier", "Schwarzkäufer", "Wilderer", "Wegelagerer")
    private val WILD = setOf("Wilderer", "Wegelagerer")
    private val GUARDS = setOf("Wache", "Offizier")
    // Told in the register and by the narrator, not something to look at on a stroll.
    private val UNSEEN = setOf("Unfreie", "Private Wache")

    /** What an entertainment venue is built like; the ones missing here get no building. */
    private val SHOWS = mapOf("Theater" to "masks", "Zirkus" to "caravan", "Wanderzirkus der Totenbeschwörer" to "caravan", "Casino" to "tavern", "Kolosseum" to "stage",
        "Öffentliche Heilige Messe" to "temple", "Öffentliche Kurse" to "library")

    /** The landmarks in the generator's order: short name and the model that comes closest. */
    private class Mark(val de: String, val en: String, val atDe: String, val atEn: String, val emoji: String, val kind: String)
    private val MARKS = listOf(
        Mark("Schiefer Glockenturm", "Crooked bell tower", "am schiefen Glockenturm", "at the crooked bell tower", "🔔", "temple"),
        Mark("Alte Wurzel", "Ancient root", "an der alten Wurzel", "at the ancient root", "🌳", "forest"),
        Mark("Flüsterbrunnen", "Whispering well", "am Flüsterbrunnen", "at the whispering well", "🧹", "well"),
        Mark("Alte Sternwarte", "Old observatory", "an der alten Sternwarte", "at the old observatory", "🌠", "observatory"),
        Mark("Gestrandetes Schiff", "Stranded ship", "am gestrandeten Schiff", "at the stranded ship", "⛵", "ruins"),
        Mark("Rastlose Mühle", "Restless mill", "an der rastlosen Mühle", "at the restless mill", "🌾", "lookout"),
        Mark("Kranzgalgen", "Wreath gallows", "am Kranzgalgen", "at the wreath gallows", "💐", "garden"),
        Mark("Die Zahnreihe", "The Teeth", "an der Zahnreihe", "at the Teeth", "🗿", "ruins"),
        Mark("Rückwärtsbrücke", "Backwards bridge", "an der Rückwärtsbrücke", "at the backwards bridge", "🌉", "riverbank"),
        Mark("Steinerner Marder", "Stone marten", "am steinernen Marder", "at the stone marten", "🗿", "square"),
        Mark("Baumgasthaus", "Tree inn", "am Baumgasthaus", "at the tree inn", "🌳", "tavern"),
    )

    private val INNS = listOf("Zum krummen Krug" to "The Crooked Jug", "Zur nassen Ziege" to "The Wet Goat", "Zum letzten Taler" to "The Last Coin", "Zur stillen Glocke" to "The Quiet Bell",
        "Zum müden Marder" to "The Tired Marten", "Zur halben Laterne" to "The Half Lantern")

    private val built = object : LinkedHashMap<String, Pair<Village, Destination>>(8, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Pair<Village, Destination>>) = size > 6
    }
    private var builtEn = false

    @Synchronized fun of(v: Village): Destination {
        if (builtEn != app.velthar.data.Lang.en) { built.clear(); builtEn = app.velthar.data.Lang.en }   // names are kept in the language they were made in
        built[v.id]?.let { (from, d) -> if (from === v) return d }
        return make(v).also { built[v.id] = v to it }
    }

    private fun mix(vararg parts: Any): Int { var h = 17; parts.forEach { h = h * 31 + it.hashCode() }; h = h xor (h ushr 15); h *= -0x7a143589; return (h xor (h ushr 13)) and 0x7fffffff }
    private fun <T> pick(list: List<T>, vararg by: Any) = list[mix(*by) % list.size]
    private fun surname(n: Npc) = n.name.split(' ').getOrElse(1) { n.name }

    private fun make(v: Village): Destination {
        val seed = mix(v.id)
        val flip = seed % 2 == 1                     // no two neighbouring villages look the same from above
        val roles = v.npcs.map { it.role }.toSet()
        val byId = v.npcs.associateBy { it.id }
        val leader = v.leaderId?.let { byId[it] }
        val taverns = v.venues.count { it == "Kneipe" }
        val show = v.venues.firstOrNull { it in SHOWS }
        val mark = MARKS.getOrNull(VillageGenerator.landmarkIndex(v.landmark))

        val places = mutableListOf<Place>(); val kinds = mutableMapOf<String, String>()
        fun add(id: String, kind: String, de: String, en: String, emoji: String, atDe: String, atEn: String, x: Float, y: Float, vararg acts: Pair<String, String>) {
            val (px, py) = Folkways.place(v.id, id, x, y); places += Place(id, de, en, emoji, atDe, atEn, if (flip) 1f - px else px, py, acts = acts.toList()); kinds[id] = kind
        }
        val inn = INNS[seed / 7 % INNS.size]; val inn2 = INNS[(seed / 7 + 1) % INNS.size]
        add("square", "square", "Dorfplatz", "Village square", "⛲", "auf dem Dorfplatz", "on the village square", 0.50f, 0.53f,
            "tratscht am Brunnen" to "gossiping by the fountain", "beäugt die Fremden" to "eyeing the strangers", "schleppt einen Korb Wäsche" to "lugging a basket of laundry", "wartet auf jemanden" to "waiting for someone")
        add("gate", "gate", "Dorftor", "Village gate", "🏰", "am Dorftor", "at the village gate", 0.50f, 0.90f,
            "hält Wache" to "standing guard", "prüft einen Karren" to "checking a cart", "gähnt verstohlen" to "stifling a yawn")
        add("market", "market", "Markt", "Market", "🧺", "auf dem Markt", "at the market", 0.23f, 0.47f,
            "preist lautstark Ware an" to "loudly praising the goods", "feilscht" to "haggling", "zählt Knöpfe und Münzen" to "counting buttons and coins", "ordnet den Stand" to "tidying the stall")
        add("tavern", "tavern", inn.first, inn.second, "🍺", "in der Kneipe „${inn.first}“", "in the tavern “${inn.second}”", 0.77f, 0.47f,
            "trinkt etwas" to "having a drink", "würfelt um die Zeche" to "dicing for the bill", "erzählt eine alte Geschichte" to "telling an old story", "starrt in den Becher" to "staring into a mug")
        add("townhall", "townhall", "Rathaus", "Town hall", "🏛️", "im Rathaus", "in the town hall", 0.50f, 0.31f,
            "brütet über Listen" to "poring over lists", "hört sich eine Beschwerde an" to "listening to a complaint")
        if (roles.any { it == "Zauberhändler" || it == "Verzauberer" }) add("magic", "magic", "Zauberladen", "Magic shop", "🔮", "im Zauberladen", "in the magic shop", 0.20f, 0.24f,
            "poliert einen Runenstein" to "polishing a rune stone", "flüstert mit einer Klinge" to "whispering to a blade", "mischt etwas, das zischt" to "mixing something that hisses")
        if ("Zunft" in roles) add("guild", "guild", "Zunfthaus", "Guild house", "🔨", "im Zunfthaus", "in the guild house", 0.80f, 0.26f,
            "arbeitet an der Werkbank" to "working at the bench", "schimpft über Pfuscher" to "grumbling about bunglers", "prüft ein Gesellenstück" to "checking a journeyman's piece")
        if ("Adlig" in roles) add("manor", "manor", "Herrenhaus", "Manor", "🏡", "im Herrenhaus", "at the manor", 0.50f, 0.13f,
            "diktiert einen Brief" to "dictating a letter", "langweilt sich standesgemäß" to "being bored as befits their rank", "empfängt Besuch" to "receiving a visitor")
        if (taverns >= 5) add("tavern2", "tavern", inn2.first, inn2.second, "🍷", "in der Kneipe „${inn2.first}“", "in the tavern “${inn2.second}”", 0.80f, 0.72f,
            "stimmt ein Lied an" to "striking up a song", "spielt Karten" to "playing cards", "hört dem Gerede zu" to "listening to the talk")
        if (show != null) add("show", SHOWS.getValue(show), show, label(show), "🎪", "bei: $show", "at: ${label(show)}", 0.21f, 0.73f,
            "probt für heute Abend" to "rehearsing for tonight", "zählt die Zuschauer" to "counting the audience", "sucht ein Kostümteil" to "looking for part of a costume")
        if (roles.any { it in HIDDEN && it !in WILD }) add("den", "den", "Blindes Auge", "The Blind Eye", "🕯️", "im „Blinden Auge“", "at The Blind Eye", 0.88f, 0.60f,
            "verstummt, als du näher kommst" to "falling silent as you come closer", "schiebt etwas unter den Tisch" to "sliding something under the table", "behält die Tür im Blick" to "keeping an eye on the door")
        add("forest", "forest", "Waldrand", "Edge of the woods", "🌲", "am Waldrand", "at the edge of the woods", 0.12f, 0.88f,
            "sammelt Holz" to "gathering wood", "sucht Kräuter" to "looking for herbs", "horcht in den Wald" to "listening to the woods")
        if (mark != null) add("landmark", mark.kind, mark.de, mark.en, mark.emoji, mark.atDe, mark.atEn, 0.84f, 0.11f,
            "zeigt es den Kindern" to "showing it to the children", "bleibt kurz stehen" to "stopping for a moment", "klopft dreimal dagegen" to "knocking on it three times")

        val ids = places.map { it.id }.toSet()
        val roads = listOf("gate" to "square", "square" to "market", "square" to "tavern", "square" to "townhall", "townhall" to "magic", "townhall" to "guild", "townhall" to "manor",
            "market" to "show", "market" to "magic", "tavern" to "guild", "tavern" to "tavern2", "tavern" to "den", "townhall" to "landmark", "gate" to "forest").filter { (a, b) -> a in ids && b in ids }.let { Folkways.roads(v.id, it, ids) }
        val plan = LifeMap(v.id, v.name, v.name, places, roads)

        // Families get the houses, the village head first, then those with the most children.
        val families = v.npcs.filter { n -> n.partnerId?.let { it > n.id && it in byId } == true && n.role !in UNSEEN }
            .sortedWith(compareByDescending<Npc> { v.leaderId != null && (it.id == v.leaderId || it.partnerId == v.leaderId) }.thenByDescending { it.childrenIds.size })
        val centre = plan.byId("square")
        val lots = Build.freeSpots(plan).sortedBy { (x, y) -> (x - centre.x) * (x - centre.x) + (y - centre.y) * (y - centre.y) }.take(9)
        val livesIn = mutableMapOf<String, String>()
        val homes = lots.zip(families).map { (at, n) ->
            val id = "home:" + n.id
            (listOf(n.id, n.partnerId!!) + n.childrenIds).forEach { livesIn[it] = id }
            Home(id, at.first, at.second, tr("Haus ${surname(n)}", "${surname(n)} house"))
        }

        val locals = v.npcs.associate { it.id to local(v, it, byId) }

        fun work(n: Npc): String = when {
            n.id == v.leaderId -> "townhall"
            n.role in GUARDS -> if (mix(n.id) % 4 == 0) "square" else "gate"
            n.role == "Händler" -> "market"
            n.role == "Wirt" -> if (mix(n.id) % 2 == 1 && "tavern2" in ids) "tavern2" else "tavern"
            n.role == "Zauberhändler" || n.role == "Verzauberer" -> "magic"
            n.role == "Zunft" -> "guild"
            n.role == "Adlig" -> "manor"
            n.role == "Gaukler" -> "show"
            n.role == "Leichte Dame" -> "tavern"
            n.role == "Taschendieb" -> "market"
            n.role in WILD -> "forest"
            n.role in HIDDEN -> "den"
            else -> pick(listOf("square", "market", "forest", "landmark", "square"), n.id, "work")
        }.let { if (it in ids) it else "square" }

        /** Where [n] is at [hour]; null = somewhere out of sight, asleep or in a house at the edge of the village. */
        fun where(n: Npc, day: Int, hour: Int): String? {
            val home = livesIn[n.id]
            val roll = mix(n.id, day, hour / 2) % 10
            val night = hour >= 23 || hour < 6
            return when {
                n.role in UNSEEN -> null
                n.age < 18 -> if (hour in 8..18) (if (roll < 5) "square" else home) else home
                n.role in GUARDS -> if (night) (if (roll < 3) "gate" else home) else if (roll < 7) work(n) else "tavern".takeIf { hour >= 18 } ?: "square"
                n.role == "Wirt" -> if (hour in 2..8) home else work(n)
                n.role in HIDDEN && n.role !in WILD && night -> if (roll < 6) "den".takeIf { it in ids } else home
                night -> home
                hour >= 18 -> when (roll) { 0, 1, 2 -> "tavern"; 3 -> if ("tavern2" in ids) "tavern2" else "tavern"; 4 -> if ("show" in ids) "show" else "square"; 5 -> "square"; else -> home }
                roll < 7 -> work(n)
                roll == 7 -> "square"
                roll == 8 -> "market"
                else -> home
            }
        }

        // The head of the village stands in front, then one of every trade before the second of any: a tavern is not five innkeepers.
        val nth = v.npcs.groupBy { if (it.age < 18) "child" else if (it.role in HIDDEN) "hidden" else it.role }.values.flatMap { same -> same.sortedByDescending { it.needsHelp }.mapIndexed { i, n -> n.id to if (n.role == "Wirt") i / 4 else i } }.toMap()
        val order = v.npcs.sortedWith(compareBy({ if (it.id == v.leaderId) -1 else nth.getValue(it.id) }, { when { it.role == "Wirt" -> 0; it.needsHelp -> 1; it.forSale.isNotEmpty() -> 2; else -> 3 } }))
        val homeActs = listOf("kocht etwas" to "cooking something", "flickt ein Hemd" to "mending a shirt", "sitzt am Fenster" to "sitting by the window", "streitet leise" to "arguing quietly")
        val sleepActs = listOf("schläft" to "asleep", "kann nicht schlafen" to "unable to sleep")
        val playActs = listOf("spielt Fangen" to "playing tag", "zeichnet ein Gesicht in den Staub" to "drawing a face in the dust", "jagt ein Huhn" to "chasing a chicken")
        val stays = { now: Long ->
            val c = Calendar.getInstance().apply { timeInMillis = now }
            val day = c.get(Calendar.DAY_OF_YEAR); val hour = c.get(Calendar.HOUR_OF_DAY)
            order.mapNotNull { n ->
                where(n, day, hour)?.let { site ->
                    val acts = when {
                        site.startsWith("home:") -> if (hour >= 23 || hour < 6) sleepActs else homeActs
                        n.age < 18 -> playActs
                        else -> plan.byId(site).acts
                    }
                    val act = pick(acts, n.id, day, hour)
                    Stay(locals.getValue(n.id), site, tr(act.first, act.second), act == sleepActs[0])
                }
            }
        }

        val notes = { site: String ->
            fun rumor(i: Int) = v.rumors.getOrNull(i)?.let { Note(tr("🗣️ Aufgeschnappt", "🗣️ Overheard"), tr("„${it.text}.“", "“${it.text}.”")) }
            when (site) {
                "square" -> listOfNotNull(v.custom.ifBlank { null }?.let { Note(tr("🎎 Brauch", "🎎 Custom"), it) }, rumor(0))
                "tavern" -> listOfNotNull(v.specialty.ifBlank { null }?.let { Note(tr("🍲 Auf der Tafel", "🍲 On the board"), it) }, rumor(1))
                "tavern2" -> listOfNotNull(rumor(3))
                "market" -> listOfNotNull(rumor(2))
                "townhall" -> listOfNotNull(v.trouble.ifBlank { null }?.let { Note(tr("⚠️ Was das Dorf umtreibt", "⚠️ What troubles the village"), it) },
                    leader?.let { Note(tr("👑 Dorfvorsteher", "👑 Village head"), it.name) }) +
                    v.quests.filter { q -> !q.secret && q.giverId != v.leaderId && byId[q.giverId]?.role.let { it !in HIDDEN && it !in UNSEEN } }.take(4).map { Note("📌 " + it.title, it.description) }
                "landmark" -> listOfNotNull(v.landmark.ifBlank { null }?.let { Note(tr("🏛️ Wahrzeichen", "🏛️ Landmark"), it) }, v.legend.ifBlank { null }?.let { Note(tr("📖 Legende", "📖 Legend"), it) })
                else -> emptyList()
            }
        }
        val about = tr("${v.population} Einwohner · ${Morality.valueOf(v.morality).label}", "${v.population} residents · ${Morality.valueOf(v.morality).label}") + " · " + Folkways.of(v.id).label
        return Destination(v.id, v.name, about, "velthar", v.id, plan, homes, kinds, notes, stays)
    }

    /** Who a stranger sees: honest trades by name, the others won't say what they live on. Secrets stay secret. */
    private fun local(v: Village, n: Npc, byId: Map<String, Npc>): Local {
        val child = n.age < 18
        val head = n.id == v.leaderId
        val job = when {
            child -> tr("Kind", "Child")
            head -> tr("Dorfvorsteher · ${label(n.role)}", "Village head · ${label(n.role)}")
            n.role in HIDDEN -> tr("sagt nicht, womit das Geld kommt", "won't say where the money comes from")
            n.role == "Leichte Dame" -> tr("Stammgast", "Regular")
            else -> label(n.role)
        }
        val f = n.gender == "weiblich"; val m = n.gender == "männlich"
        fun g(w: String, x: String, o: String) = if (f) w else if (m) x else o
        val face = when {
            child -> g("👧", "👦", "🧒")
            n.role in GUARDS -> "💂"
            n.role == "Wirt" -> g("👩‍🍳", "👨‍🍳", "🧑‍🍳")
            n.role == "Zauberhändler" || n.role == "Verzauberer" -> "🧙"
            n.role == "Adlig" -> g("👸", "🤴", "🎩")
            n.role == "Gaukler" -> "🤹"
            n.role == "Zunft" -> g("👩‍🔧", "👨‍🔧", "🧑‍🔧")
            n.role == "Händler" -> g("👩‍🌾", "👨‍🌾", "🧑‍🌾")
            n.age >= 62 -> g("👵", "👴", "🧓")
            else -> g("👩", "👨", "🧑")
        }
        val line = when {
            child -> pick(listOf(tr("Bist du von weit weg?", "Are you from far away?"), tr("Ich kann schneller rennen als die Ziege!", "I can run faster than the goat!"), tr("Mama sagt, ich darf nicht mit Fremden reden.", "Mum says I mustn't talk to strangers.")), n.id)
            n.needsHelp -> tr("Du siehst aus, als könntest du mit anpacken. Hast du kurz Zeit?", "You look like you could lend a hand. Got a moment?")
            n.role in GUARDS -> tr("Benimm dich, dann benehme ich mich auch.", "Behave, and so will I.")
            n.forSale.isNotEmpty() && n.role !in HIDDEN -> tr("Anschauen kostet nichts. Anfassen schon.", "Looking is free. Touching isn't.")
            n.role in HIDDEN -> tr("Du hast mich nicht gesehen. Und ich dich auch nicht.", "You didn't see me. And I didn't see you.")
            v.rumors.isNotEmpty() && mix(n.id) % 3 == 0 -> tr("Schon gehört? ", "Heard the latest? ") + pick(v.rumors, n.id, "rumor").text + "."
            else -> pick(listOf(tr("Fremde bringen Ärger. Oder Geld. Welches von beiden bist du?", "Strangers bring trouble. Or money. Which one are you?"),
                tr("Setz dich hin, wo du willst, nur nicht auf meinen Platz.", "Sit wherever you like, just not in my seat."), tr("Gut, mal ein neues Gesicht zu sehen.", "Good to see a new face for once.")), n.id)
        }
        val partner = n.partnerId?.let { byId[it]?.name }; val kids = n.childrenIds.mapNotNull { byId[it]?.name?.callName() }
        val about = if (child) emptyList() else buildList {
            add(tr("Man erzählt", "People say") to "${n.name.callName()} ${n.background}.")
            if (n.needsHelp) add(tr("Braucht Hilfe", "Needs help") to "${n.name.callName()} ${n.goal}.")
            if (partner != null) add(tr("Familie", "Family") to partner + if (kids.isEmpty()) "" else tr(" · Kinder: ", " · children: ") + kids.joinToString())
            n.pet?.let { add(tr("Haustier", "Pet") to it) }
        }
        val brief = "${n.age} J., ${n.gender}, ${if (n.role in HIDDEN) "verschweigt den Beruf" else if (head) "Dorfvorsteher, ${n.role}" else n.role}; ${n.background}; ${n.goal}" +
            if (n.forSale.isEmpty()) "" else "; verkauft NUR: ${n.forSale.joinToString()}"
        return Local(n.id, n.name, face, job + if (child) "" else ", ${n.age}", line, about, if (child) emptyList() else n.forSale, brief, talk = !child, needs = n.needsHelp && !child,
            trouble = if (n.needsHelp && !child) "${n.name.callName()} ${n.goal}" else "")
    }
}
