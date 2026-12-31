package app.velthar.data

import kotlinx.serialization.Serializable
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

/** Day number in the phone's own time zone (UTC days rolled over at 1–2 am in Germany). */
fun localDay(t: Long = System.currentTimeMillis()): Long = (t + java.util.TimeZone.getDefault().getOffset(t)) / 86_400_000L

/** A slider-based personality trait for character design (from the design notes). */
data class TraitDef(val key: String, val de: String, val en: String, val min: Int, val max: Int) {
    val label: String get() = tr(de, en)
}

val TRAITS = listOf(
    TraitDef("liebevoll", "Abweisend ↔ Liebevoll", "Cold ↔ Loving", -10, 10),
    TraitDef("fuersorge", "Ignorant ↔ Fürsorglich", "Careless ↔ Caring", -10, 10),
    TraitDef("dominant", "Dominant im Alltag", "Dominant in everyday life", 0, 10),
    TraitDef("unterwuerfig", "Unterwürfig im Alltag", "Submissive in everyday life", 0, 10),
    // Separate from everyday life: someone who runs the tavern with an iron fist can be devoted in bed, and the other way round.
    TraitDef("intim", "Bei Nähe/im Bett: Hingebungsvoll ↔ Dominant", "When intimate: Devoted ↔ Dominant", -10, 10),
    TraitDef("initiative", "Passiv ↔ Macht den ersten Schritt", "Passive ↔ Makes the first move", -20, 20),
    TraitDef("aggression", "Friedliebend ↔ Aggressiv", "Peaceful ↔ Aggressive", -10, 10),
    TraitDef("politik", "Politisch links ↔ rechts (nur Rollenfigur)", "Politically left ↔ right (character only)", -10, 10),
    TraitDef("abenteuer", "Sesselpupser ↔ Abenteuerlustig", "Couch potato ↔ Adventurous", -10, 10),
    TraitDef("extro", "Introvertiert ↔ Extrovertiert", "Introverted ↔ Extroverted", -25, 25),
    TraitDef("stratege", "Stratege", "Strategist", 0, 10),
    TraitDef("intuitiv", "Intuitiv", "Intuitive", 0, 10),
    TraitDef("impulsiv", "Impulsiv", "Impulsive", 0, 10),
    TraitDef("humor", "Todernst ↔ Albern", "Dead serious ↔ Silly", -10, 10),
)

/** What somebody likes when it gets close, how fast, and what is off limits. Only for grown-ups (game/Grown.kt). */
const val CLOSE_KEY = "Nähe & Grenzen"
/** Free-text categories that "breathe life" into a character. */
val CHARACTER_CATEGORIES = listOf(
    "Kernkonzept", "Wunde & innerer Wunsch", "Geheimnis", "Marotten & Gesten", VICES_KEY, "Humor & Running Gag", "Liebesstil & Bindung", "Beispieldialoge", "Interview",
    "Aussehen", "Sprechstil & Attitüde", "Vorbild-Charaktere (Buch/Film/Spiel)",
    "Freunde", "Andere Charaktere", "Job", "Hobbys", "Hasst", "Affären",
    "Persönliche Ziele", "Möchte gerne beibringen", "Wie steht ihr zueinander?", "Woher kennt ihr euch?",
    "Frühaufsteher?", "Lieblingsessen / Rezepte", "Lieblingsgetränk", "Hassessen",
    "Lieblingsbücher", "Backstory",
)

/** Small everyday sins: what makes someone human instead of a polished ideal. Stored comma-separated under [VICES_KEY]. */
const val VICES_KEY = "Laster & kleine Sünden"
val VICES: List<Pair<String, String>> get() = listOf(
    "🚬" to tr("nikotinabhängig", "nicotine addict"),
    "☕" to tr("ohne Kaffee/Tee kein Mensch", "useless before coffee/tea"),
    "🍫" to tr("Naschkatze", "sweet tooth"),
    "🍺" to tr("trinkt gern einen über den Durst", "drinks a bit too much"),
    "🤬" to tr("flucht wie ein Kesselflicker", "swears like a sailor"),
    "😴" to tr("Langschläfer", "oversleeps"),
    "⏰" to tr("chronisch zu spät", "always late"),
    "📅" to tr("schiebt alles auf", "procrastinates"),
    "🗣️" to tr("lästert gern", "loves gossip"),
    "🤥" to tr("Notlügen aus Bequemlichkeit", "white lies out of convenience"),
    "🪞" to tr("eitel", "vain"),
    "🎲" to tr("kann bei Wetten nicht Nein sagen", "can't turn down a bet"),
    "🛍️" to tr("Frustkäufe", "impulse buys"),
    "🧦" to tr("unordentlich", "messy"),
    "👀" to tr("neugierig bis zur Schnüffelei", "nosy"),
    "😒" to tr("ein bisschen eifersüchtig", "a little jealous"),
    "🛋️" to tr("faul, wenn keiner hinsieht", "lazy when no one's looking"),
    "🍟" to tr("isst von fremden Tellern", "eats off other people's plates"),
    "💅" to tr("kaut Fingernägel", "bites their nails"),
    "😘" to tr("flirtet mit allen", "flirts with everyone"),
    "☝️" to tr("rechthaberisch", "always has to be right"),
    "🫳" to tr("lässt Kleinigkeiten mitgehen", "pockets small things"),
)

@Serializable
data class Character(
    val id: String = newId(),
    val name: String = "",
    val tagline: String = "",
    val traits: Map<String, Int> = emptyMap(),
    val categories: Map<String, String> = emptyMap(),
    val isPlayer: Boolean = false,
    val isPartner: Boolean = false,
    val dead: Boolean = false,
    val affection: Int = 0,          // Beliebtheit beim Char (-100..100)
    val level: Int = 1,
    val outfit: String = "",
    val wardrobe: List<Outfit> = emptyList(),   // outfits the player described and keeps for this character (game/Lessons.kt, Wardrobe)
    val memories: List<String> = emptyList(),
    val moments: List<String> = emptyList(),   // lines the player pinned as favourite moments ("Spieler: …" / "Name: …")
    val emoji: String = "",
    val fromTemplate: String? = null,      // adopted from Templates.COMPANIONS (doesn't count as a creation)
    val portrait: String? = null,          // generated image file in filesDir/images
    val look: String = "",                 // cached English Stable Diffusion tags for the body (same look in every picture)
    val lookSource: String = "",           // the appearance text `look` was made from; regenerated when it changes
    val inventory: List<String>? = null,   // what the character carries; null = never set (template start items apply)
    val itemNotes: Map<String, String> = emptyMap(),   // item -> where it came from ("von dir · 5.11.")
    val milestones: List<String> = emptyList(),        // relationship milestones reached with the player
    val playerFacts: List<String> = emptyList(),       // what this character knows about the player
    val imageSeed: Int? = null,                        // fixed seed so pictures of this character stay alike
    val plans: List<Plan> = emptyList(),               // what the player has ahead, with its day (game/Plans.kt)
    val nextNudge: String = "",
    val voice: String? = null,                         // natural voice id (NaturalVoice.VOICES; null = automatic)
    val speech: String = "",                           // dialect or accent, by key or "own:…" (game/Dialects.kt)
    val tongue: String = "",                           // the language they really speak, by code; "" = the app's (game/Tongues.kt)
    val tongueHelp: Boolean = true,                    // with a translation behind every sentence
    val speechHow: Int = 1,                            // 0 a touch, 1 clear, 2 strong
    val mods: List<String> = emptyList(),              // names of [app.velthar.game.BodyMod]; "-NAME": what the description says and the player took off
    val gear: Map<String, String> = emptyMap(),        // [app.velthar.game.Gear.Slot] → what is worn there out of the bag; "" = nothing on purpose
    val ownTaste: Boolean = true,                      // dresses themselves (game/Closet.kt)
    val dressed: Dressed? = null,
    val shame: Int = 0,                                // how easily they blush: 0 as they are, 1 not at all … 5 very (game/Shame.kt)
    val portraitSource: String? = null,                // preset | generated | upload (own photos are never shared)
    val fromCommunity: String? = null,                 // community id it was downloaded from (doesn't count as own creation)
    val sharedAs: String? = null,                      // community id after sharing
    val kind: String = "",                             // Kind.HUMAN | PET | CREATURE; "" = from the template, else human
    val pet: Pet? = null,                              // their own pet (null = the template's, if any)
    val ownerId: String = "",                          // a pet that moved in with this companion (game/OwnPets.kt)
    val metIn: String? = null,                         // story in which you met them (story-unlocked companions)
    val dmLocked: Boolean = false,                     // met in a story, not close enough yet to text you
    val homeWorld: String = "",                        // map they live their day on (Life.MAPS id); "" = guessed from the character
    val house: String = "",                            // how their house in your town is built (COTTAGE | STONE | HUT); "" = as their world builds
    val lifeLog: List<LifeEntry> = emptyList(),        // what they lived through while you were away (newest last)
    val scene: String = "",                            // where they are with you right now ("auf dem Schiff", "in »Jahrmarkt« · am Riesenrad")
    val sceneAt: Long = 0,                             // when that scene was last played; their day plan waits while it's fresh
    val limits: List<String> = emptyList(),            // what the player asked them not to do, in the player's words (game/Limits.kt)
    val dislikes: List<String> = emptyList(),          // what they told the player they don't want, in their words (game/Limits.kt)
    val promises: List<Promise> = emptyList(),         // what the player gave them their word on (game/Promises.kt)
    val tryst: Plan? = null,                           // the evening the two of you agreed on (game/Tryst.kt)
    val spotKnown: Boolean = false,                    // the player found where a touch does most (game/Spot.kt)
    val holds: List<String> = emptyList(),             // whoever kisses first loses (game/Hold.kt): when it began, + the player won, - they won, w their weakness came out
    val candid: List<String> = emptyList(),            // truth or kiss (game/Candor.kt): when, which question, what the player said
    val ruled: List<String> = emptyList(),             // hours of orders (game/Reign.kt): "when TAB + or - TAB orders"
    val danced: List<String> = emptyList(),            // dances (game/Waltz.kt): "when TAB how close,trodden feet"
    val owed: List<String> = emptyList(),              // notes of hand (game/Owe.kt): "when TAB what", and TAB when it was called in
    val dice: List<String> = emptyList(),              // two dice (game/Tumble.kt): "when TAB >what,where", > the player did it, < they did
    val blind: List<String> = emptyList(),             // eyes shut (game/Blind.kt): "when TAB >which", > the player guessed it, < they did
    val traced: List<String> = emptyList(),            // words on a back (game/Trace.kt): > they wrote it, < the player did
    val wished: Map<String, Int> = emptyMap(),         // what the player keeps asking for up close: which direction, how often (game/Embers.kt)
    val mineKnown: String = "",                        // the same place of the player's, once they found it: its key
    val nights: List<Night> = emptyList(),             // when the two of you were close (game/Nights.kt)
    val love: LoveWay? = null,                         // how love scenes go with this one; null = as everywhere ([Filters])
    val shared: List<Shared> = emptyList(),            // questions you both answered (game/Both.kt)
    val vows: List<Promise> = emptyList(),             // … and what they gave the player theirs on
    val intents: List<Promise> = emptyList(),          // what they said they would do tomorrow (game/Intents.kt)
    val bonds: List<Bond> = emptyList(),               // friendships and rivalries with other companions (game/Bonds.kt)
)

/** Something in the player's real life with a [day] (epoch day) to it, in their own words. */
@Serializable
data class Plan(val day: Long, val what: String = "", val at: Long = 0, val wished: Boolean = false, val asked: Boolean = false, val tries: Int = 0, val bring: List<String> = emptyList(), /** an evening for two: what they got ready in secret (game/Tryst.kt); blank once it is out */ val hers: String = "", /** the player had a hint about it */ val tip: Boolean = false, /** what came out that evening, "me:…" and "them:…" */ val out: List<String> = emptyList(), /** what they are to wear that evening (game/Wear.kt) */ val wear: String = "")   // tries: how often it was to come up and did not

/** The act that begins, and what the narrator calls this part. */
@Serializable
data class ActOpening(val act: Int, val beat: String = "", /** A chapter of an adventure with friends instead of an act. */ val chapter: Boolean = false,
                      /** In the world where it is always the same Sunday: which one begins here; [act] is 0 when no act begins with it. */ val sunday: Int = 0)

/** A word the player gave, in their words. [kept]: when it was kept, 0 = open. [asked]: when they last asked. [told]: they know it was kept. */
@Serializable
data class Promise(val what: String, val at: Long, val kept: Long = 0, val asked: Long = 0, val told: Boolean = false)

/** How love scenes go with one companion: the same four things as in [Filters]. */
@Serializable
data class LoveWay(val pace: Int = 0, val length: Int = 0, val mood: Int = 0, val words: Int = 0, val after: Int = 0, val evening: Int = 0, val voice: Int = 0)
/** A time the player and a companion were close: when, where, and one thing they said. */
@Serializable
data class Night(val at: Long, val place: String = "", val said: String = "", /** What it was: agreed on beforehand, a play; blank when it just happened. */ val why: String = "", /** "Next time …": what the player said afterwards, and what they said. */ val next: String = "", val hers: String = "", /** the player stopped it (red or the safeword): the next time begins with a question */ val stopped: Boolean = false, /** they stopped it themselves (the word the two agreed on) */ val quit: Boolean = false, /** which of their tastes came to light */ val found: List<String> = emptyList(), /** a favourite: never makes room for newer ones */ val dear: Boolean = false, /** how many older evenings made room (game/Nights.room) */ val older: Int = 0, /** the evening as they lived it, told once (game/Nights.eyes) */ val eyes: String = "", /** what the two of them had brought or got ready, as in [Plan.out] */ val things: List<String> = emptyList(), /** what the two call this evening, given by the player */ val title: String = "", /** the moment the player liked best, as it stands on the page, and whether it is for the explicit level only (game/Nights.loved) */ val best: String = "", val bestHot: Boolean = false, /** they had been hurt that evening, and the two made up (game/Amends) */ val made: Boolean = false)

/** A question for two: what the player said to it, and what the companion said. */
@Serializable
data class Shared(val card: String, val mine: String, val theirs: String, val at: Long)

/** How one companion stands with another – grows when their days cross on the map, both sides keep the same score. */
@Serializable
data class Bond(
    val id: String,
    val name: String,
    val score: Int = 0,                    // -100..100
    val met: Int = 0,
    val place: String = "",                // where they last met ("🍺 Taverne")
    val lastMet: Long = 0,
    val heard: List<String> = emptyList(), // what this friend told them about the player
    val friendsSince: Long = 0,            // when they became friends (for the weekly gazette)
    val rivalsSince: Long = 0,             // when they became rivals
)

/** A conversation two companions had without the player – written by the helper model, read on the home screen. */
@Serializable
data class Talk(
    val a: String,                         // character ids
    val b: String,
    val place: String,
    val time: Long,
    val topic: String = "",
    val lines: List<TalkLine> = emptyList(),
    val seen: Boolean = false,
)

@Serializable
data class TalkLine(val who: String, val text: String)

/**
 * A song a musician companion composed. Only the recipe is stored – the 8-bit audio is rendered from it on
 * demand (Chiptune), the same every time, so a save stays small however many songs there are.
 */
@Serializable
data class Song(
    val id: String = newId(),
    val title: String = "",
    val by: String = "",                  // character id
    val byName: String = "",
    val mood: String = "CALM",            // Mood name
    val tempo: Int = 120,                 // beats per minute
    val minor: Boolean = false,
    val root: Int = 0,                    // key: semitones above C
    val motif: List<Int?> = emptyList(),  // 8 eighth notes as scale steps over the chord (null = rest)
    val lyrics: String = "",
    val situation: String = "",           // what it is about (shown in the list)
    val seed: Int = 0,
    val created: Long = System.currentTimeMillis(),
)

/** An hour of orders in the player's own words: the ones they give, and the ones they would like to hear. [no]: which of the usual ones don't go with these two (game/Reign.kt); worked out each time. */
@Serializable
data class OwnOrders(val mine: List<String> = emptyList(), val theirs: List<String> = emptyList(), @kotlinx.serialization.Transient val no: Set<String> = emptySet())
/** Sides of the two dice in the player's own words: what, and where. */
@Serializable
data class OwnDice(val what: List<String> = emptyList(), val where: List<String> = emptyList())

/** Eigenleben: one thing a companion did while the player was away – told by [by], maybe together with others. */
@Serializable
data class OwnPlay(val title: String, val ask: String)

@Serializable
data class LifeEntry(
    val time: Long,
    val place: String,                     // "🍺 Taverne"
    val text: String,
    val by: String = "",                   // whose reply told it (shared entries are told by the one you talked to)
    val with: List<String> = emptyList(),  // other companions who were there
)

/** What the character carries: own list, else the template's starting items. */
val Character.items: List<String>
    get() = inventory ?: fromTemplate?.let { Templates.companion(it)?.inventory }.orEmpty()

/** The text a character's picture look is based on. */
val Character.appearanceSource: String
    get() = listOf(categories["Aussehen"].orEmpty(), outfit).joinToString(" | ").trim()

@Serializable
data class ChatMessage(
    val role: String,               // "user" | "assistant"
    val text: String,
    val thoughts: String? = null,   // inner thoughts of the character (shown collapsible)
    val speaker: String? = null,
    val time: Long = System.currentTimeMillis(),
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class) @kotlinx.serialization.EncodeDefault   // always written: a backup made while they are on must not lose it
    val adult: Boolean = app.velthar.game.Grown.on,   // written while explicit scenes were on: no other provider ever gets to read it
    val fond: Boolean = app.velthar.game.Grown.fond,   // written while love scenes were on: Claude never gets to read those among them
    val image: String? = null,             // generated scene image (role = "image")
    val gained: List<String> = emptyList(), // items the character got in this reply
    val lost: List<String> = emptyList(),   // items the character gave away / used up
    val meGained: List<String> = emptyList(), // items the player got in this reply
    val meLost: List<String> = emptyList(),   // items the player gave away
    val milestone: String? = null,             // relationship milestone reached with this reply
    val bond: Map<String, Int> = emptyMap(),   // story: companion name -> affection change in this turn
    val sources: List<String> = emptyList(),   // story: world-bible sections the narrator used (verified)
    val xpGained: Map<String, Int> = emptyMap(),   // story: skill XP actually granted this turn
    val xpStale: List<String> = emptyList(),   // story: skills practised again without learning anything new
    val rep: Map<String, Int> = emptyMap(),    // story: reputation changes this turn
    val affection: Int = 0,                    // companion chat: how this reply changed affection (shown as a little heart)
    val song: String? = null,                  // companion chat: id of a song played with this reply
    val fix: Fix? = null,                      // live lesson: how the player's last sentence is said properly
    val drill: Drill? = null,                  // language lesson or adventure: the sentence this reply is about
    val photo: String? = null,                 // a photo the player shows (file in filesDir/images)
    val roll: Roll? = null,                    // story: the dice behind this move (game/Checks.kt)
    val seen: String? = null,                  // … and what can be seen on it, in words; null = nobody has looked yet
    val mark: String? = null,                  // an emoji pinned to it by the other one (game/Reacts.kt)
    val markedAt: Long = 0,
    val quote: String? = null,                 // the words this message answers
    val place: Where? = null,                  // story: where and when this page plays
    val paper: Written? = null,                // story: something written that lies on this page (game/Finds.kt)
    val known: Acquaintance? = null,           // story: somebody from an earlier adventure turns up on this page (game/Returns.kt)
    val echo: Echo? = null,                    // story: an older move of yours that came back on this page (game/Echoes.kt)
    val opens: ActOpening? = null,                // story: a new act begins with this page
    val takes: List<ChatMessage> = emptyList(),   // companion chat, last answer only: all its versions (game/Takes.kt)
    val take: Int = 0,                            // … and which of them stands here
) {
    /** For the AI: a photo as the words it was described with, so every model can react to it and it stays in the memory. */
    fun told(): ChatMessage = if (role == "assistant" && '⟨' in text) copy(text = app.velthar.game.Tongues.home(text)).told() else if (paper != null) copy(paper = null, text = app.velthar.game.Finds.whole(text, paper)).told() else if (quote != null && role == "assistant") copy(quote = null).told() /* what they invited to (game/Dates.kt) */ else if (quote != null) copy(quote = null, text = "[Antwort auf „$quote“] $text").told() else if (photo == null) this else copy(text = (text + " [ZEIGT EIN FOTO. Darauf zu sehen: " +
        (seen ?: "nichts Klares, es ist verwackelt und viel zu dunkel. Erfinde nicht, was darauf sein könnte") + "]").trim())
}

/** An older move that returned: [at] its place in the story, [did] the move, [back] what came of it. */
/** Somebody of the finished adventure [story], called [title] back then. */
@Serializable
data class Acquaintance(val story: String = "", val name: String = "", val title: String = "")

@Serializable
data class Echo(val at: Int, val did: String, val back: String = "")

/** Something written, found in a story. [kind]: one of app.velthar.game.Finds.Kind. [by]: who wrote it, if it says so. */
@Serializable
data class Written(val kind: String, val title: String = "", val text: String, val by: String = "", val at: Int = 0)   // at: behind how many paragraphs of its page it lies; 0 = at the end

/** A place in a story, at an hour and under a sky, in the narrator's words. */
@Serializable
data class Where(val place: String, val time: String = "", val weather: String = "")

/** Something the player does for someone in a village or city (game/Errands.kt). */
@Serializable
data class Errand(val place: String = "", val placeName: String = "", val giver: String = "", val giverName: String = "", val kind: String = BRING,
    val target: String = "", val targetName: String = "", val item: String = "", val topic: Int = 0, val asked: Boolean = false, val reward: Int = 0) {
    companion object { const val BRING = "bring"; const val ASK = "ask"; const val FETCH = "fetch" }
}

/** The town paper as it was written on [day] (game/Gazette.kt). */
@Serializable
data class Paper(val day: Long = 0, val title: String = "", val text: String = "")

/**
 * The card under a reply in a language lesson (game/Course.kt). [key] = the sentence in Profile.memory, [options] = the
 * answers or word tiles to choose from, [right] = null while open. Words learned in a chat bring their own [front]/[back].
 */
@Serializable
data class Drill(val lang: String = "", val key: String = "", val kind: String = MEET, val options: List<String> = emptyList(), val right: Boolean? = null, val front: String = "", val back: String = "") {
    companion object { const val MEET = "meet"; const val PICK = "pick"; const val BUILD = "build"; const val SAY = "say"; const val WRITE = "write" }
}

/** A correction in a live lesson: what the player wrote, how it is said, and why (or a checked sentence that shows it); [lang] = course language code. */
@Serializable
data class Fix(val said: String = "", val right: String = "", val why: String = "", val lang: String = "")

@Serializable
data class PrivateChat(
    val characterId: String,
    val messages: List<ChatMessage> = emptyList(),
    val summary: String = "",
    val summarizedCount: Int = 0,
    val greetedAt: Long = 0,                 // last time the character greeted you on return
    val ideas: List<String> = emptyList(),   // quick replies the player can tap (suggested with the last reply)
    val calls: List<CallNote> = emptyList(), // video calls in which something was said
)
/** A video call: when it began and how many seconds it lasted. */
@Serializable data class CallNote(val at: Long, val secs: Int)

/** "Lagerfeuer": several companions in one chat who also talk to each other. */
@Serializable
data class GroupChat(
    val id: String = newId(),
    val title: String = "",
    val memberIds: List<String> = emptyList(),
    val messages: List<ChatMessage> = emptyList(),   // assistant messages carry the speaking companion in `speaker`
    val summary: String = "",
    val summarizedCount: Int = 0,
    val auto: Boolean = false,                       // popped up by itself (a companion was pulled into a chat); fades out when quiet
    val created: Long = System.currentTimeMillis(),
    val rounds: List<GroupRound> = emptyList(),      // the last round of answers in all its versions (game/Takes.kt)
    val round: Int = 0,                              // … and which of them stands here
)

/** What they answered to one message, and whom it brought closer by how much. */
@Serializable
data class GroupRound(val lines: List<ChatMessage> = emptyList(), val warmer: Map<String, Int> = emptyMap())

@Serializable
data class GameState(
    val location: String = "",
    val time: String = "",
    val weather: String = "",
    val health: String = "unverletzt",
    val gold: Int = 20,
    val inventory: List<String> = emptyList(),
    val relations: Map<String, String> = emptyMap(),
    val quests: List<String> = emptyList(),
    val knowledge: List<String> = emptyList(),
    val obligations: List<String> = emptyList(),
    val conflict: String = "",                         // central conflict of the story
    val threads: List<String> = emptyList(),           // open loops: unanswered questions, planted details waiting for a payoff
    val act: Int = 1,                                  // 1 setup · 2 confrontation · 3 resolution
    val beat: String = "",                             // where in the arc we are right now
    val npcs: Map<String, String> = emptyMap(),        // name -> first impression · want · tag
    val factions: Map<String, String> = emptyMap(),    // name -> agenda · clock (e.g. 2/6)
    val reputation: Map<String, Int> = emptyMap(),     // place/faction -> standing -100..100
    val settled: List<String> = emptyList(),           // what is final: deaths, ruins, solved troubles (game/Settled.kt)
    val recentXp: List<String> = emptyList(),          // skills that earned XP in the last turns (diminishing returns)
)

@Serializable
data class Story(
    val id: String = newId(),
    val title: String = "",
    val worldId: String = "velthar",
    val genre: String = "Dark Fantasy",
    val companionIds: List<String> = emptyList(),
    val villageId: String? = null,
    val hook: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val options: List<String> = emptyList(),
    val state: GameState = GameState(),
    val summary: String = "",
    val summarizedCount: Int = 0,
    val lastPlayed: Long = System.currentTimeMillis(),
    val userCreated: Boolean = true,
    val templateId: String? = null,                    // StoryTemplate id (older saves: matched by title)
    val tags: List<String> = emptyList(),              // genre tags; decide who likes coming along
    val sharedBag: Boolean = false,                    // the story's own old pack was merged into the player's one bag
    val learn: String = "",                            // language adventure: the language the people here speak (game/Lessons.kt)
    val ending: Ending? = null,                        // the last page, once the adventure is over (game/Endings.kt)
    val ended: Boolean = false,                        // it was closed once already: coins and keepsake only come the first time
    val turn: Turn? = null,                            // what the last turn changed, so it can be taken back (game/Retell.kt)
    val asides: List<Aside> = emptyList(),             // quiet words with a companion between two turns (game/Asides.kt)
    val laid: List<Laid> = emptyList(),                // throws of moves that were taken back: the same move gets the same throw
    val marks: List<Mark> = emptyList(),               // how things stood on earlier pages, so that another path can branch off there (game/Paths.kt)
    val hunches: List<Hunch> = emptyList(),            // what the player thinks is behind it (game/Hunches.kt)
    val coup: Coup? = null,                            // this adventure is a big job (game/Coups.kt)
    val from: Branch? = null,                          // this is another path of an adventure
    val shared: SharedTale? = null,                    // what of it lies in the story hub (game/Hub.kt)
    val sheet: Sheet = Sheet(),                        // pen & paper: what the rulebook keeps count of (game/PenPaper.kt)
    val tellings: List<PageTake> = emptyList(),         // the last page in all its versions (game/Retell.kt), until the tale goes on
    val telling: Int = 0,                              // … and which of them stands here
)

/** One version of the last turn: its pages (the move first), how things stood after it and what it changed. */
@Serializable
data class PageTake(val pages: List<ChatMessage> = emptyList(), val turn: Turn = Turn(), val state: GameState = GameState(), val sheet: Sheet = Sheet(), val options: List<String> = emptyList(), val summary: String = "", val summarized: Int = 0, val marks: List<Mark> = emptyList())

/** The character sheet of an adventure. [spark] and [push] are readied for the next throw; [way] leads to the [vow]; [card] waits for the next page, [news] is what the last one changed. */
@Serializable
data class Sheet(val sparks: Int = 3, val strain: Int = 0, val marks: List<String> = emptyList(), val doom: Int = 0, val struck: Int = 0, val vow: String = "", val way: Int = 0, val kept: Int = 0,
    val card: String = "", val drawn: Int = -99, val seen: List<String> = emptyList(), val spark: Boolean = false, val push: Boolean = false, val news: List<String> = emptyList(),
    /** The page belonged to two people alone; closeness has already done them good. */
    val held: Boolean = false)

/** A self-made adventure on the server: [listed] = others may play it, [release] = the Velthar team may make something out of it. */
@Serializable
data class SharedTale(val id: String = "", val listed: Boolean = false, val release: Boolean = false, val pending: Boolean = false)

/** How a story stood when it was [at] messages long. */
@Serializable
data class Mark(val at: Int = 0, val state: GameState = GameState(), val options: List<String> = emptyList(), val summary: String = "", val summarized: Int = 0)
/** Path number [n] of the tale that began with story [root]; it left story [story] after [at] messages, where the player [was] doing something else. */
@Serializable
data class Branch(val root: String = "", val story: String = "", val at: Int = 0, val n: Int = 2, val was: String = "", val time: Long = 0)

/** Whispered with companion [who] when the story was [at] messages long: what you said, and what they said back. */
@Serializable
data class Aside(val who: String = "", val name: String = "", val asked: String = "", val told: String = "", val at: Int = 0, val time: Long = System.currentTimeMillis(),
    val lines: List<TalkLine> = emptyList(), val noticed: Boolean = false, val eyes: Boolean = false)   // eyes: a page seen by them (game/Eyes.kt). lines: not whispered to you but overheard (game/Eavesdrop.kt): who said what, and whether they saw you

/** A big job (game/Coups.kt): what is to be stolen, who comes along, who does what, what was said round the table and what was agreed. */
@Serializable
data class Coup(val target: String = "", val crew: List<String> = emptyList(), val roles: Map<String, String> = emptyMap(), val talk: List<TalkLine> = emptyList(), val notes: List<String> = emptyList())

/** An adventure the player told and a companion played (game/Telling.kt): "user" is what was told, "assistant" what they did, with the roll it took. */
@Serializable
data class ToldTale(val id: String = newId(), val who: String = "", val name: String = "", val title: String = "", val lines: List<ChatMessage> = emptyList(), val ideas: List<String> = emptyList(), val closing: String = "")

/** One question to several of them (game/AskAll.kt). [taken]: with whom the talk went on in private. */
@Serializable
data class AskedAll(val ask: String = "", val time: Long = System.currentTimeMillis(), val answers: List<TalkLine> = emptyList(), val taken: Set<String> = emptySet())

/** The last turn of a story and how things stood before it. */
@Serializable
data class Turn(val at: Int = 0, val action: String = "", val roll: Roll? = null, val state: GameState = GameState(), val options: List<String> = emptyList(), val summary: String = "", val summarized: Int = 0,
    val bag: List<String> = emptyList(), val bagNow: List<String> = emptyList(), val skills: List<SkillStep> = emptyList(), val people: List<PersonStep> = emptyList(), val sheet: Sheet = Sheet())
@Serializable
data class SkillStep(val was: SkillProgress, val now: SkillProgress)
@Serializable
data class PersonStep(val id: String, val warmer: Int = 0, val had: List<String>? = null, val hadNow: List<String>? = null, val milestones: List<String> = emptyList(), val opened: Boolean = false)
@Serializable
data class Laid(val action: String, val roll: Roll)

/** How an adventure ended: [epithet] = what people call the player since, [next] = the spark for a sequel. */
@Serializable
data class Ending(val title: String = "", val text: String = "", val epithet: String = "", val next: String = "", val time: Long = System.currentTimeMillis(), val verdicts: List<Verdict> = emptyList())
/** Written down when the story was [at] messages long. */
@Serializable
data class Hunch(val text: String = "", val at: Int = 0)
/** How a hunch turned out: 2 right, 1 half right, 0 wrong. */
@Serializable
data class Verdict(val text: String = "", val hit: Int = 0, val why: String = "")

@Serializable
data class World(
    val id: String = newId(),
    val name: String = "",
    val genre: String = "",
    val lore: String = "",          // world bible / sources pasted by the user
    val builtIn: Boolean = false,
)

/** A d20 thrown for a risky move: [die] + [bonus] against [need]; [helper] lent a hand, which is in the bonus. */
@Serializable
data class Roll(val skill: String = "", val die: Int = 10, val bonus: Int = 0, val need: Int = 12, val helper: String = "")

// ---- Werewolf (game/Werewolf.kt)
@Serializable enum class WolfRole { VILLAGER, WOLF, SEER, WITCH, HUNTER }
@Serializable enum class WolfPhase { GATHER, ROLE, NIGHT, DAY, VERDICT, OVER }
/** Somebody in the round. [id]: a companion, "me", or "guest:<template>" for a stranger who joins in. [yes], [line]: what they said when you asked. */
@Serializable data class WolfSeat(val id: String = "", val name: String = "", val role: WolfRole = WolfRole.VILLAGER, val alive: Boolean = true, val yes: Boolean = true, val line: String = "")
/** [who]: a seat, blank for the one who runs the game. */
@Serializable data class WolfSay(val who: String = "", val text: String = "", val day: Int = 1)
@Serializable data class WolfGame(
    val place: String = "CAMP", val seats: List<WolfSeat> = emptyList(), val phase: WolfPhase = WolfPhase.GATHER, val day: Int = 1, val step: Int = 0, val seed: Long = 0,
    val log: List<WolfSay> = emptyList(), val trust: Map<String, Float> = emptyMap(),
    val known: Map<String, Boolean> = emptyMap(),                    // what the seer has seen: true = wolf
    val heal: Boolean = true, val poison: Boolean = true, val victim: String? = null, val saw: String? = null,
    val claimed: String? = null, val accused: String? = null,       // the seer who has spoken up, and against whom
    val votes: Map<String, String> = emptyMap(), val past: List<Map<String, String>> = emptyList(), val fallen: List<String> = emptyList(),
    val talks: Int = 0, val spoken: Set<String> = emptySet(), val hunt: Boolean = false, val won: WolfRole? = null, val paid: Boolean = false,
)

// ---- games played together (game/Rounds.kt)
/** [by]: who won, "me" for the player, null for a draw. [detail] is what they remember of it. */
@Serializable data class PlayedRound(val game: String = "", val at: Long = 0, val who: List<String> = emptyList(), val by: String? = null, val detail: String = "")

// ---- strip poker (game/Strip.kt), told in words only, for adults
@Serializable enum class StripPhase { SWAP, SHOWN, OVER }
/** [on]: how many pieces they still wear. [shame]: how easily they blush, fixed when the game begins. */
@Serializable data class StripSeat(val id: String = "", val name: String = "", val shame: Int = 50, val on: Int = 6)
@Serializable data class StripGame(val seats: List<StripSeat> = emptyList(), val hands: Map<String, List<Int>> = emptyMap(), val deck: List<Int> = emptyList(), val seed: Long = 0, val round: Int = 1, val phase: StripPhase = StripPhase.SWAP, val loser: String? = null, val item: String = "", val line: String = "", val friendly: Boolean = false, val refused: List<String> = emptyList())

// ---- Don't blush (game/Blush.kt)
@Serializable data class BlushSaid(val line: Int = 0, val mine: Boolean = true, val red: Int = 0)
/** [mine], [theirs]: how red each is, 0..100. [coming]: what they just said and you have not yet taken. */
@Serializable data class BlushGame(val who: String = "", val name: String = "", val taste: List<Float> = emptyList(), val shame: Int = 50, val seed: Long = 0, val hand: List<Int> = emptyList(), val said: List<BlushSaid> = emptyList(), val mine: Int = 0, val theirs: Int = 0, val coming: Int = 0, val turn: Int = 0, val over: Boolean = false, val won: Boolean = false)

// ---- Mäxchen (game/Liars.kt)
/** Lückenbüßer (game/Gaps.kt). [human]: somebody at this phone. [taste]: what makes them laugh. */
@Serializable enum class GapPhase { LAY, JUDGE, SHOWN, OVER }
@Serializable data class GapSeat(val id: String = "", val name: String = "", val human: Boolean = false, val points: Int = 0, val taste: List<Float> = emptyList())
@Serializable data class GapGame(val seats: List<GapSeat> = emptyList(), val hands: Map<String, List<Int>> = emptyMap(), val level: Int = 1, val seed: Long = 0, val round: Int = 1, val judge: String = "", val gap: Int = 0, val gaps: List<Int> = emptyList(), val pile: List<Int> = emptyList(),
    val laid: Map<String, Int> = emptyMap(), val phase: GapPhase = GapPhase.LAY, val best: String? = null, val line: String = "", val passed: Boolean = false, val refused: List<String> = emptyList())
@Serializable enum class DicePhase { ROLL, SAY, JUDGE, SHOWN, OVER }
@Serializable data class DiceSeat(val id: String = "", val name: String = "", val lives: Int = 3)
/** [turn]: whose move it is. [dice]: what lies under the cup, [claim] what [by] said lies there, [before] what had to be beaten. */
@Serializable data class DiceGame(
    val seats: List<DiceSeat> = emptyList(), val turn: String = "", val phase: DicePhase = DicePhase.ROLL, val dice: Int = 0, val claim: Int? = null, val before: Int? = null, val by: String? = null,
    val line: String = "", val sign: Boolean = false, val loser: String? = null, val seen: Boolean = false, val winner: String? = null, val seed: Long = 0, val step: Int = 0, val round: Int = 1, val refused: List<String> = emptyList(),
)

// ---- Board games (game/Boards.kt)
@Serializable data class BoardMove(val taps: List<Int> = emptyList(), val gone: List<Int> = emptyList())
/** [mine]: the side you play, 0 at the bottom. [winner]: a side, 9 for a draw. [more]: further players, [by]: which side said [line]. */
@Serializable data class BoardGame(val kind: String = "chess", val who: String = "", val name: String = "", val level: Int = 1, val mine: Int = 0, val seed: Long = 0, val moves: List<BoardMove> = emptyList(), val line: String = "", val winner: Int? = null, val takenBack: Int = 0, val begins: Int = 0, val more: List<DiceSeat> = emptyList(), val by: Int = 1)

// ---- Two truths and a lie (game/Truths.kt)
@Serializable enum class TruthPhase { THINK, GUESS, SHOWN, TELL, GUESSED, OVER }
/** Three things somebody says about themselves, [lie] is made up; [caught] and [fooled]: what they say when you find it, or not. */
@Serializable data class TruthSet(val lines: List<String> = emptyList(), val lie: Int = 0, val caught: String = "", val fooled: String = "")
/** [pick]: what was taken for the lie. [said], [lie]: your own three. [told]: the true ones among all you have said. */
@Serializable data class TruthGame(
    val who: String = "", val name: String = "", val phase: TruthPhase = TruthPhase.THINK, val round: Int = 1, val sets: List<TruthSet> = emptyList(), val pick: Int = -1,
    val said: List<String> = emptyList(), val lie: Int = 0, val line: String = "", val told: List<String> = emptyList(), val mine: Int = 0, val theirs: Int = 0, val seed: Long = 0,
)

// ---- A case (game/Cases.kt)
@Serializable data class CaseWho(val id: String = "", val name: String = "")
/** One thing said while questioning somebody; [clue] was put on the table along with it. */
@Serializable data class CaseSaid(val me: Boolean = true, val text: String = "", val clue: String? = null)
/** [cast], [culprit], [seed] settle everything. [looked]: spots searched. [known]: what has been said, "cover:2". [threads]: which find you tie to whom. */
@Serializable data class CaseGame(
    val case: String = "", val seed: Long = 0, val cast: List<CaseWho> = emptyList(), val culprit: Int = 0, val looked: List<Int> = emptyList(), val talk: Map<Int, List<CaseSaid>> = emptyMap(),
    val known: List<String> = emptyList(), val threads: Map<String, Int> = emptyMap(), val accused: Int = -1, val scene: List<TalkLine> = emptyList(),
)
/** Somebody who speaks for a place (game/Embassies.kt). [trust] 0 to 4; [open]: the most they ever trusted you with, for what is told stays told. */
@Serializable data class Envoy(val place: String = "", val town: String = "", val name: String = "", val face: String = "", val job: String = "", val brief: String = "", val trust: Int = 0, val open: Int = 0)
/** [room]: "a", "b" (alone with one of them) or "all"; [who]: "me", "a", "b", "mate", or "note" for what you found out. */
@Serializable data class ParleySaid(val room: String = "", val who: String = "", val text: String = "")
/** You between two places that have fallen out. [deal]: one entry a point, 0 their way for a, 1 split, 2 b's way, 3 the third way. */
@Serializable data class Parley(val quarrel: String = "", val seed: Long = 0, val a: Envoy = Envoy(), val b: Envoy = Envoy(), val mate: String = "", val talks: Int = 0, val offers: Int = 0, val room: String = "a", val deal: List<Int> = listOf(1, 1, 1, 1), val said: List<ParleySaid> = emptyList(), val grade: Int? = null, val scene: List<TalkLine> = emptyList())
/** What came of it, for the archives of both places. [grade]: 0 none, 1 a shaky peace, 2 a good one, 3 friendship. */
@Serializable data class Treaty(val quarrel: String = "", val a: String = "", val aName: String = "", val b: String = "", val bName: String = "", val grade: Int = 0, val clauses: List<String> = emptyList(), val time: Long = 0)
/** Something said in court; [who] "me" or an id. With a plea may come an exhibit, a witness, an objection. */
@Serializable data class TrialSaid(val who: String = "", val text: String = "", val exhibit: Int? = null, val witness: String? = null, val objection: Boolean = false)
/** A trial (game/Trials.kt). [moods]: how each of the jury leans, -4 against you to 4 for you. [known]: whose taste you have found out. [moved]: what your last plea did. */
@Serializable data class TrialGame(
    val charge: String = "", val own: String = "", val seed: Long = 0, val defend: Boolean = true, val accused: String = "", val judge: String = "", val other: String = "", val jury: List<String> = emptyList(), val names: Map<String, String> = emptyMap(),
    val round: Int = 1, val moods: List<Int> = listOf(0, 0, 0), val moved: List<Int> = emptyList(), val known: List<Int> = emptyList(), val last: String = "", val shown: List<Int> = emptyList(), val heard: List<String> = emptyList(), val objected: Boolean = false,
    val said: List<TrialSaid> = emptyList(), val won: Boolean? = null, val scene: List<TalkLine> = emptyList(),
)
@Serializable data class TrialDone(val charge: String = "", val own: String = "", val name: String = "", val defended: Boolean = true, val won: Boolean = false, val time: Long = 0)
@Serializable data class CaseDone(val case: String = "", val culprit: Int = 0, val name: String = "", val grade: String = "", val time: Long = 0)

// ---- Ten Faces (game/Guess.kt)
/** A question and what they answered; [a] is one of the words below, [says] how they put it. */
@Serializable data class GuessTurn(val q: String = "", val a: String = UNSURE, val says: String = "") { val counts get() = a != NONE
    companion object { const val YES = "ja"; const val NO = "nein"; const val PARTLY = "teils"; const val UNSURE = "weissnicht"; const val NONE = "keinefrage" } }
/** [board]: ids of companions or templates, [secret] one of them; [down]: turned over, [missed]: named and wrong. [mine]: you are the one who thinks of somebody and they ask; [ask]: their open question, [line]: what they said last. */
@Serializable data class GuessGame(val who: String = "", val name: String = "", val seed: Long = 0, val board: List<String> = emptyList(), val secret: String = "",
    val down: List<String> = emptyList(), val asked: List<GuessTurn> = emptyList(), val missed: List<String> = emptyList(), val over: Boolean = false, val won: Boolean = false, val mine: Boolean = false, val ask: String = "", val line: String = "")

/** A book lent to [who]: [length] characters, read in [days] from [since] on; [told] once they have said that they are through. */
@Serializable
data class Lent(val id: String = newId(), val who: String = "", val title: String = "", val author: String = "", val length: Int = 0, val since: Long = 0, val days: Int = 7, val told: Boolean = false)

/** A spell you can cast: [id] in game/Spells.kt, [by] = the name of whoever taught it. */
@Serializable
data class KnownSpell(val id: String = "", val by: String = "", val time: Long = 0)
@Serializable
data class Practice(val charId: String = "", val spell: String = "", val at: Long = 0)

@Serializable
data class SkillProgress(val skill: String, val world: String, val level: Int = 0, val xp: Int = 0)

@Serializable
data class Preferences(
    val experiences: Set<String> = emptySet(),
    val entrySoftness: Int = 5,              // 0 = sanft, 10 = ruckartig
    val hardLanguage: Boolean = false,
    val dialect: String = "",
    val favCharacters: String = "",
    val hotCharacters: String = "",
    val friendCharacters: String = "",
    val answers: Map<String, String> = emptyMap(),   // questionnaire answers
    val gender: String = "",                 // player character: "w", "m", "nb" or "" (not said)
    val attraction: String = "",             // who the player character is drawn to: "w", "m", "alle", "keine" or ""
    val trans: Boolean = false,              // player character is trans (combines with any gender above)
    // The player as a person, outside the fiction: only for tone, themes and closeness – never world knowledge.
    val lifeNow: String = "",               // what's going on right now (work, school, people, plans)
    val lifeLoves: String = "",             // what they're enjoying at the moment
    val lifeHeavy: String = "",             // what weighs on them
    val lifeNotes: List<String> = emptyList(), // what they told the daily questions (newest last, max 10)
)

/** Choices for the player's gender and attraction (stored as short codes, shown translated). */
object Identity {
    val GENDERS get() = listOf("w" to tr("Weiblich", "Female"), "m" to tr("Männlich", "Male"), "nb" to tr("Nicht-binär", "Non-binary"), "" to tr("Keine Angabe", "Not saying"))
    val ATTRACTION get() = listOf("w" to tr("Frauen", "Women"), "m" to tr("Männer", "Men"), "alle" to tr("Alle", "Everyone"), "keine" to tr("Niemand (asexuell/aromantisch)", "No one (ace/aro)"), "" to tr("Keine Angabe", "Not saying"))
}

@Serializable
data class Filters(
    val fsk: Int = 16,               // 6, 12, 16, 18
    val romance: Int = 1,            // 0 = keine, 1 = Flirt, 2 = Romantik (Fade-to-black), 3 = sinnlich (ab 18, ausgespielt, nicht explizit), 4 = explizit (nur mit Modellen, die es erlauben: game/Grown.kt)
    val violence: Int = 1,           // 0..3
    val blood: Boolean = false,
    val gore: Boolean = false,
    val bloodLook: Int = 0,          // how bleeding looks in 3D: 0 = every time another, else game/Wounds.Look + 1
    val insults: Boolean = false,
    val freeText: Boolean = true,
    val crossover: Boolean = false,
    val timeWindowYears: Int = 100,
    val triggers: List<String> = emptyList(),   // themes that must never appear (the player's personal triggers)
    val safeword: String = "",                  // own stop word; "rot"/🔴 and "gelb"/🟡 always work
    val dice: OwnDice = OwnDice(),    // sides the player wrote for the two dice (game/Dice.kt)
    val orders: OwnOrders = OwnOrders(),   // an hour of orders: what the player likes to order, and would like to be told (game/Reign.kt)
    val likes: Map<String, Boolean> = emptyMap(),  // up close, for adults: what the player enjoys (true) and what never happens (false); see game/Embers
    val ways: Map<String, LoveWay> = emptyMap(),   // evenings the player put together, by the name they gave them
    val evening: Int = 0,            // how long a love scene goes on: 0 = as it comes, 1 short, 2 long, 3 until the player ends it
    val voice: Int = 0,              // gestures in a love scene: 0 = as it comes, 1 "leans on you", 2 "I lean on you"
    val after: Int = 0,              // after a love scene: 0 = as they are, else what does the player good (game/Embers.kt)
    val words: Int = 0,              // explicit scenes: 0 = as the character talks, 1 tender, 2 plain, 3 dirty
    val length: Int = 0,             // love scenes: 0 = as usual, 1 short, 2 told at length
    val pace: Int = 0,               // love scenes: 0 = as it comes, 1 slow, 2 straight to the point
    val mood: Int = 0,               // love scenes: 0 = every evening another, else game/Embers.MOOD_NAMES
    val about: String = "",          // love scenes: how the player is made and what they call it, in their own words
) { companion object { const val SENSUAL = 3; const val EXPLICIT = 4 } }

/** Coins laid aside per lot you lead, what of yours stands in the hall, the numbers of your GIFs, and the letters already taken. */
@Serializable
data class MarketBook(val held: Map<String, Int> = emptyMap(), val out: Map<String, String> = emptyMap(), val gifs: List<Long> = emptyList(), val taken: List<String> = emptyList())

/** The invented cult ([id]) you belong to: your step 0..2, how many rites you did, and on which day the last one was. */
@Serializable
data class Membership(val id: Int = 0, val rank: Int = 0, val done: Int = 0, val day: Long = 0, val since: Long = 0)

@Serializable
data class Profile(
    val id: String = newId(),
    val name: String = "Spieler",
    val veiled: List<String> = emptyList(),   // summaries, facts and moments written down while explicit scenes were on: like ChatMessage.adult
    val jar: List<String> = emptyList(),      // wishes on slips of paper (game/Jar.kt)
    val staging: List<String> = emptyList(),  // directions of the player's own for love scenes, kept to use again (game/Embers.kt)
    val plays: List<OwnPlay> = emptyList(),   // role plays of the player's own (game/Dates.kt)
    val market: MarketBook = MarketBook(),     // what lies aside in the market hall (game/Market.kt)
    val cults: Boolean = true,                 // some people have an odd fellowship for a hobby (game/Cults.kt)
    val cult: Membership? = null,              // the one you joined
    val regard: Map<String, Int> = emptyMap(),           // other players by handle: how much the player likes them, -100..100 (game/Regard.kt)
    val regardNames: Map<String, String> = emptyMap(),   // what they are called
    val grownUp: Long = 0,           // game/Grown.kt: 0 = never asked, 1 = 18 or older, else minus the day they said how old they are (or no)
    val age: Int = 0,                // game/Grown.kt: as told that day; 0 = asked before 0.32, when it was only "18 or older?". Never leaves the phone
    val coins: Int = 100,
    val recommendedPaid: Map<String, Int> = emptyMap(),   // account → how many recommendations have been paid out
    val xp: Int = 0,
    val freeMessagesLeft: Int = DAILY_FREE_MESSAGES,
    val freeMessagesDay: Int = DAILY_FREE_MESSAGES,   // how many there are today; the server says so (see hearFree)
    val freeMessagesHeard: Long = 0,                  // the day it last said so
    val lastLoginDay: Long = 0,
    val bondsAt: Long = 0,
    val paper: Paper? = null,
    val partner: String = "",                          // the companion who travels with you (game/Partner.kt)
    val errand: Errand? = null, val errandsDone: Set<String> = emptySet(), val errandDay: Long = 0, val errandCount: Int = 0,
    val talks: List<Talk> = emptyList(),   // overheard conversations among companions (newest last)                 // meetings between companions are counted up to here
    val dailyAnswered: Long = 0,
    val prefs: Preferences = Preferences(),
    val filters: Filters = Filters(),
    val characters: List<Character> = emptyList(),
    val chats: List<PrivateChat> = emptyList(),
    val stories: List<Story> = emptyList(),
    val worlds: List<World> = emptyList(),
    val villages: List<app.velthar.game.Village> = emptyList(),
    val skills: List<SkillProgress> = emptyList(),
    val unlocks: Set<String> = emptySet(),
    val skin: String = "REAL",               // how the towns look in third person (ui/street, Skin)
    val onboarded: Boolean = false,
    val inventory: List<String>? = null,     // the player's own bag in private chats; null = starter items
    val itemNotes: Map<String, String> = emptyMap(),  // item -> where it came from
    val lifeBook: LifeBook? = null,          // the player's real life, only if they asked for it (game/LifeBook.kt)
    val streak: Int = 0,                     // days in a row in Velthar (one forgiven gap per week)
    val graceWeek: Long = -1,                // week in which the forgiven gap was used
    val lastGift: String = "",               // today's companion gift, shown once on the home screen
    val songs: List<Song> = emptyList(),     // songs musician companions composed for you
    val groups: List<GroupChat> = emptyList(),
    val itemImages: Map<String, String> = emptyMap(),  // item base name (lowercase) -> painted picture file
    val awayNews: String = "",               // "while you were away" card on the home screen (offline adventures)
    val built: List<Built> = emptyList(),    // what the player has built in their own town, oldest first (game/Town.kt, Build)
    val spells: List<KnownSpell> = emptyList(),   // small magic learned from companions (game/Spells.kt)
    val lent: List<Lent> = emptyList(),      // real books a companion is reading (game/Reading.kt); the text lies in filesDir/books
    val coup: Coup? = null,                      // the job being planned right now (game/Coups.kt)
    val told: List<ToldTale> = emptyList(),      // adventures the player told (game/Telling.kt)
    val askedAll: List<AskedAll> = emptyList(),   // questions put to everybody, newest last (game/AskAll.kt)
    val case: CaseGame? = null, val casesDone: List<CaseDone> = emptyList(), val caseDay: Long = 0,   // the case you are on, and those behind you (game/Cases.kt)
    val parley: Parley? = null, val treaties: List<Treaty> = emptyList(), val parleyDay: Long = 0,   // the talks you lead between two places (game/Embassies.kt)
    val trial: TrialGame? = null, val trialsDone: List<TrialDone> = emptyList(), val trialDay: Long = 0,   // the one you are pleading, and those behind you (game/Trials.kt)
    val wolf: WolfGame? = null,              // the round of Werewolf that is on (game/Werewolf.kt)
    val board: BoardGame? = null, val boardsWon: Int = 0, val boardDay: Long = 0,   // the board game that is on (game/Boards.kt)
    val dice: DiceGame? = null, val diceWon: Int = 0, val diceDay: Long = 0,   // the game of Mäxchen that is on (game/Liars.kt)
    val truths: TruthGame? = null, val truthsWon: Int = 0, val truthsDay: Long = 0,   // two truths and a lie (game/Truths.kt)
    val gaps: GapGame? = null, val gapsWon: Int = 0, val gapsDay: Long = 0,   // Lückenbüßer (game/Gaps.kt)
    val strip: StripGame? = null, val stripWon: Int = 0, val stripDay: Long = 0,   // game/Strip.kt
    val blush: BlushGame? = null, val blushWon: Int = 0, val blushDay: Long = 0,   // game/Blush.kt
    val rounds: List<PlayedRound> = emptyList(),                                  // what was played with whom (game/Rounds.kt)
    val wishOff: Map<String, Long> = emptyMap(),                                  // who was told "not today", and on which day
    val howto: List<String> = emptyList(), val hinted: Map<String, Int> = emptyMap(),   // the voices that explain games (game/Howto.kt); quiet hints shown so far
    val guess: GuessGame? = null, val guessWon: Int = 0, val guessDay: Long = 0,   // who is it? (game/Guess.kt)
    val wolfPlayed: Int = 0, val wolfWon: Int = 0, val wolfDay: Long = 0,   // rounds, victories, and the day coins were last given for one
    val practice: Practice? = null,          // the spell somebody is teaching you right now
    val lesson: Lesson? = null,              // the live lesson running in a companion's chat (game/Lessons.kt)
    val vocab: List<Vocab> = emptyList(),    // words and terms learned in live lessons and language adventures, oldest first
    val learnDay: Long = 0,                  // the last day something was learned
    val learnStreak: Int = 0,                // days in a row with something learned
    val learnWords: Int = 0,                 // words learned on learnDay (coins for the first ten)
    val memory: Map<String, Memo> = emptyMap(),   // spaced repetition: card key -> how well it sits and when it is due
) {
    val bag: List<String> get() = inventory ?: listOf(
        tr("Wasserschlauch", "Waterskin"), tr("Brot und Käse", "Bread and cheese"), tr("Ein Messingknopf", "A brass button"), tr("Kleines Taschenmesser", "Small pocket knife"),
    )
    val level: Int get() = 1 + xp / 100
    val createdCount: Int get() = characters.count { !it.isPlayer && it.fromTemplate == null && it.fromCommunity == null && it.metIn == null && it.ownerId.isBlank() }
}

/** One line of a receipt. */
@Serializable
data class LifeItem(val name: String = "", val cents: Long = 0)

/** Something from the player's real life: money spent or earned, time with people, time for oneself. [day] counts from 1970. */
@Serializable
data class BookEntry(
    val id: String = newId(), val kind: String = SPEND, val day: Long = 0, val what: String = "",
    val cents: Long = 0, val category: String = "",                 // money (game/LifeBook.kt, Spent)
    val people: List<String> = emptyList(), val minutes: Int = 0,
    val energy: Int = 0,                                            // 1 did good, -1 cost energy, 0 not said
    val productive: Boolean? = null,                                // got something done, or just company
    val items: List<LifeItem> = emptyList(), val receipt: Boolean = false, val at: Long = System.currentTimeMillis(),
) {
    companion object { const val SPEND = "spend"; const val INCOME = "income"; const val MEET = "meet"; const val DO = "do" }
}

/** A training plan: what for ([aim], game/Trainings.kt), on which weekdays (1 = Monday), and what the diary has taught it. */
@Serializable
data class Training(
    val aim: String = "FIT", val days: Set<Int> = setOf(1, 3, 5), val minutes: Int = 20, val level: Int = 0, val gym: Boolean = false,
    val careful: List<String> = emptyList(), val steps: Map<String, Int> = emptyMap(), val log: List<Workout> = emptyList(), val since: Long = 0,
)
/** One page of the training diary. [effort]: -1 easy, 0 just right, 1 hard. */
@Serializable
data class Workout(val day: Long = 0, val done: Boolean = true, val effort: Int = 0, val hurts: String = "", val reason: String = "", val note: String = "", val minutes: Int = 0, val reply: String = "")

/** A dish: [need] as "pasta=250 g" (game/Kitchen.kt, Food). */
@Serializable
data class Dish(val id: String = newId(), val name: String = "", val minutes: Int = 30, val need: List<String> = emptyList(), val steps: List<String> = emptyList())
@Serializable
data class Want(val what: String = "", val food: String = "", val done: Boolean = false)
/** The kitchen in the life book: what may not be eaten ([avoid] game/Kitchen.kt Allergen, [also] in the player's words), what came in and went by hand, and the shopping list. */
@Serializable
data class Kitchen(
    val avoid: Set<String> = emptySet(), val also: String = "", val diet: String = "ALL", val got: Map<String, Long> = emptyMap(), val gone: Map<String, Long> = emptyMap(),
    val list: List<Want> = emptyList(), val own: List<Dish> = emptyList(), val cooked: Map<String, Long> = emptyMap(), val askDay: Long = 0, val asks: Int = 0,
)
@Serializable
data class GoalStep(val text: String = "", val done: Long = 0)
/** Something the player wants to reach, and the way there in small steps. */
@Serializable
data class Goal(val id: String = newId(), val what: String = "", val say: String = "", val steps: List<GoalStep> = emptyList(), val since: Long = 0)

/** The player's life book. Stays in this save on the phone; [drafts] wait until the player has checked them. */
@Serializable
data class LifeBook(
    val keeper: String = "",                                        // the companion who keeps it
    val listening: Boolean = false,                                 // messages to the keeper are read for entries
    val entries: List<BookEntry> = emptyList(), val drafts: List<BookEntry> = emptyList(),
    val chapters: Map<String, String> = emptyMap(),                 // "2026-12" -> the month as a chapter
    val training: Training? = null,                                 // the training plan that is a diary (game/Trainings.kt)
    val kitchen: Kitchen? = null, val goals: List<Goal> = emptyList(),
    val noteDay: Long = 0, val notes: Int = 0,                      // how many notes the AI has read today
)

/** One outfit in a character's wardrobe: the description and, once painted, its picture. */
@Serializable
data class Outfit(val id: String = newId(), val text: String = "", val image: String? = null, /** From the player. */ val gift: Boolean = false)

/** What somebody last put on by themselves, or was put into ([yours]), and since which day; [usual]: what they always wear, [why]: a [app.velthar.game.Closet.Why]. */
@Serializable
data class Dressed(val day: Long = 0, val text: String = "", val usual: String = "", val why: String = "", val yours: Boolean = false)

/** A live lesson: [charId] teaches [topic] in their chat, in the mood [tone]. */
@Serializable
data class Lesson(val charId: String = "", val topic: String = "", val tone: String = "freundschaftlich")

/** How well a card sits: [step] right answers in a row, [due] = the day it comes back, [slips] = how often it was wrong. */
@Serializable
data class Memo(val step: Int = 0, val due: Long = 0, val slips: Int = 0)

/** Something learned: a foreign [word] (or a term) of [topic] and what it means. */
@Serializable
data class Vocab(val topic: String = "", val word: String = "", val meaning: String = "", val at: Long = 0)

/** A building the player put up in their own town on [map]; [kind] is a Blueprint id. */
@Serializable
data class Built(val map: String, val kind: String, val at: Long = 0)   // at: when it was built (0 = before this was recorded)

/** A character wakes the player at [hour]:[minute]. [days] = Calendar.DAY_OF_WEEK values; empty = once, at [onceAt]. */
@Serializable
data class WakeAlarm(
    val id: String = newId(),
    val characterId: String,
    val hour: Int,
    val minute: Int,
    val days: Set<Int> = emptySet(),
    val onceAt: Long = 0,
    val enabled: Boolean = true,
    /** What the player gets up for ("Zahnarzt um neun"); whoever wakes them knows it. */
    val reason: String = "",
    val snooze: Int = 9,
    /** Only shakes, for whoever does not sleep alone. */
    val silent: Boolean = false,
    val lines: List<String> = emptyList(),   // wake-up lines written ahead in the character's voice (no internet needed at dawn)
)

/** Messages per day until the server has said how many there are today. */
const val DAILY_FREE_MESSAGES = 40
/** Free messages a photo costs, the reply to it included. */
const val PHOTO_MESSAGES = 2
/** For every new player who names you as the one who recommended the game. */
const val RECOMMEND_COINS = 50
const val MAX_CHARACTER_CREATIONS = 4

@Serializable
data class AppSettings(
    val apiKey: String = "",
    val model: String = "claude-haiku-5-5",
    val pipeline: Boolean = false,
    val effort: String = "low",
    val dataSaver: Boolean = true,
    val costVersion: Int = 0,
    val providers: Map<String, app.velthar.ai.ProviderConfig> = emptyMap(),
    val providerOrder: List<String> = app.velthar.ai.ProviderDefs.DEFAULT_ORDER,
    val fallback: Boolean = true,
    val localModel: String? = null,
    val localGpu: Boolean = false,
    val downloads: Map<String, Long> = emptyMap(),     // model file -> DownloadManager id
    val allowMobileData: Boolean = false,
    val deviceSetupDone: Boolean = false,
    val painterFetched: Boolean = false,               // the picture model was fetched by itself once; never a second time
    val localMain: Boolean = false,
    val language: String = "de",                       // de | en (UI and AI replies)
    val imageSteps: Int = 20,                          // 10 fast · 20 good · 30 best
    val autoRead: Boolean = false,
    val autoPlaySongs: Boolean = true,
    val useLibrary: Boolean = true,          // companions and the narrator may draw on books in the Velthar library       // a new song starts playing when it arrives in the open chat
    val voiceEngine: String = "auto",                  // auto (natural if installed, else phone) | online | natural | phone
    val voiceCast: Boolean = true,                     // a page is read with parts: everybody in their own voice
    val voiceOnline: String = "auto",                  // OnlineVoice.CHOICES; only used with voiceEngine "online"
    val namesAsked: Boolean = false,                   // the new names of 0.32 were offered (data/PeopleNames.kt)
    val earAsked: Boolean = false,                     // Velthar's own ear was offered once (ai/Ear.kt)
    val voiceSize: String = "auto",                    // auto (big model if the phone keeps up) | small | big
    val music: Boolean = true,                         // generative background music that follows the scene (menus too)
    val sfx: Boolean = true,                           // little sounds for sending, replies, hearts, coins, milestones
    val sceneSound: Boolean = true,                    // stories and campfires: the sea, the fire, rain on the roof
    val haptics: Boolean = true,                       // a light tap with those moments
    val musicVolume: Float = 0.6f,                     // companions read their replies aloud (phone TTS)
    val imageEngine: String = "local",                 // local (SD 1.5 on the phone) | free (Pollinations, no key) | cloud (OpenRouter image model)
    val cloudImageModel: String = "",                  // empty = CloudImage.DEFAULT_MODEL
    val autoPictures: String = "free",                 // pictures of key moments by themselves: off | free (only where they cost nothing) | always
    val keepMemories: Boolean = true,                  // stickers of what you experience go into an album by themselves
    val stickerTarget: String = "off",                // where new stickers go by themselves: off | gallery | whatsapp | telegram
    val streetView: Boolean = false,                   // towns in third person instead of from above
    val dice: Boolean = true,                          // risky choices in a story are rolled for (game/Checks.kt)
    val rules: Boolean = false,                        // … and the whole rulebook with its sheet applies (game/PenPaper.kt)
    val films: Boolean = true,                         // a new act, the first page and the end play as a short film
    val sceneBanner: Boolean = true,                   // the painted scene over a story
    val dynamicColor: Boolean = false,                 // Material You colours from the wallpaper (off: Velthar's own colours)
    val themeMode: String = "system",                  // system | dark | light
    val notifyDaily: Boolean = true,
    val notifyCompanions: Boolean = true,
    val notifyReplies: Boolean = true,
    val notifyModel: Boolean = true,
    val notifyHour: Int = 19,
    val downloadConsentAsked: Boolean = false,      // popup shown at least once (older versions queued silently)                    // also let the phone write main replies
    val pinHash: String? = null,
    val deviceId: String = "",                         // random install id for the Velthar server (fair limits, likes); never personal
    val mpHandle: String = "",                         // multiplayer account (Together): handle and secret token from the server
    val mpName: String = "",
    val mpToken: String = "",
    val mpSeen: Map<String, Int> = emptyMap(),
    val mpLastAdventure: String = "",     // "title|other players": the companions hear about it
    val mpLastAt: Long = 0,         // room id → last message seq read, for unread dots
    val serverVersion: Int = 0,                        // 1 = moved to the Velthar server as first provider
    val textScale: Float = 1f,                         // 0.9 small · 1 normal · 1.15 large · 1.3 huge
    val adultOk: Boolean = false,                      // the owner has seen an ID: explicit scenes may run over the Velthar server (needs the start code too)
    val adultCode: String = "",                        // what to tell them when showing it
    val showMature: Boolean = false,                   // community: also show characters marked 18+
    val communityName: String = "",                    // name shown when sharing characters
    val designVersion: Int = 0,
    val lastUpdateCheck: Long = 0,                     // last automatic look for a new app version
    val alarms: List<WakeAlarm> = emptyList(),         // characters who wake you up
    val tabBar: Boolean = false,                       // the classic tab bar; off: the town is the whole app, its gate leads on
    val seenVersion: String = "",                      // the app version whose "what's new" the player has seen
    val autoUpdateCheck: Boolean = true,               // look for updates by itself (at most twice a day)                        // 1 = music fixed & on, Velthar colours instead of wallpaper colours
)

@Serializable
data class AppData(
    val settings: AppSettings = AppSettings(),
    val profiles: List<Profile> = listOf(Profile()),
    val activeProfileId: String? = null,
)

/**
 * Compares inventories the way a person would: models rephrase item names between turns
 * ("Ein Ring, der niemandem gehört (sagt Pim)" → "Ein Ring, der niemandem gehört"), which is not a trade.
 */
/**
 * Enchantments live in the item name: "Dolch (✦ Frostbiss: Wunden gefrieren)". Plain text, so every bag,
 * trade and save keeps working, and the narrator only has to copy the name. The ✦ part is ignored when
 * matching items (Items.same), so "Dolch" and the enchanted dagger are still the same thing.
 */
object Enchant {
    data class Info(val base: String, val name: String, val effect: String)
    private val RX = Regex("\\(\\s*✦(.*)\\)\\s*$")
    fun of(item: String): Info? {
        val m = RX.find(item) ?: return null
        val inner = m.groupValues[1].trim()
        return Info(item.substring(0, m.range.first).trim(), inner.substringBefore(':').trim(), inner.substringAfter(':', "").trim())
    }
    fun base(item: String) = of(item)?.base ?: item
    fun make(base: String, name: String, effect: String) = "$base (✦ $name: $effect)"
}

object Items {
    private fun norm(s: String) = s.lowercase().replace(Regex("\\(.*?\\)"), " ").replace(Regex("[^\\p{L}\\p{N} ]"), " ")
        .split(' ').filter { it.length > 2 && it !in STOP }.toSet()
    private val STOP = setOf("ein", "eine", "einen", "der", "die", "das", "den", "dem", "und", "mit", "von", "the", "and", "with", "from")

    /** Same thing if one name's words are (almost) all in the other's. */
    fun same(a: String, b: String): Boolean {
        if (a.equals(b, true)) return true
        val x = norm(a); val y = norm(b)
        if (x.isEmpty() || y.isEmpty()) return false
        val shared = x.intersect(y).size
        return shared >= minOf(x.size, y.size) * 0.8
    }
    fun added(before: List<String>, after: List<String>) = after.filter { a -> before.none { same(it, a) } }
    fun removed(before: List<String>, after: List<String>) = before.filter { b -> after.none { same(it, b) } }
    /** The bag as if it had never got [got] or given away [gone]. What has left it since stays gone. */
    fun undone(bag: List<String>, got: List<String>, gone: List<String>) = got.fold(bag) { b, g -> b.indexOfFirst { it.equals(g, true) }.let { i -> if (i < 0) b else b.filterIndexed { k, _ -> k != i } } }.let { b -> b + gone.filter { g -> b.none { it.equals(g, true) } } }

    /** "Messer" for "Taschenmesser": a word of the text ends a (compound) word of the item. */
    fun compound(text: String, item: String): Boolean {
        val words = norm(text).filter { it.length >= 4 }
        return norm(item).any { w -> words.any { w.endsWith(it) } }
    }
    /** Does [text] talk about [item]? (a significant word of the item name appears in it) */
    fun mentioned(text: String, item: String): Boolean {
        val words = norm(text)
        return norm(item).any { w -> w.length > 3 && words.any { it.startsWith(w.take(5)) } }
    }

    /**
     * Models keep books badly. After a chat turn, before anything is saved:
     * - a phantom gift (the player "hands over" something they never had) does not reach the companion,
     * - whatever changes hands leaves the giver, even when the model forgot to take it off their list.
     * Returns the corrected (companion, player) lists; null = unchanged.
     */
    fun reconcile(theirBefore: List<String>, theirAfter: List<String>?, myBefore: List<String>, myAfter: List<String>?, userText: String, replyText: String = ""): Pair<List<String>?, List<String>?> {
        fun fromNowhere(a: String) = theirBefore.none { same(it, a) } && myBefore.none { same(it, a) }
        // Nothing changes hands unless someone talks about it: a reply to "." once moved the player's whole
        // bag to the companion because the model copied both lists together. Unmentioned items stay put.
        fun grounded(a: String) = mentioned(userText, a) || mentioned(replyText, a) || compound(userText, a) || compound(replyText, a)
        val theirAfter = theirAfter?.filterNot { a -> theirBefore.none { same(it, a) } && myBefore.any { same(it, a) } && !grounded(a) }
            ?.let { t -> t + removed(theirBefore, t).filterNot(::grounded) }
        val myAfter = myAfter?.filterNot { a -> myBefore.none { same(it, a) } && theirBefore.any { same(it, a) } && !grounded(a) }
            ?.let { m -> m + removed(myBefore, m).filterNot(::grounded) }
        // "Here, my golden sword" without a sword: the companion doesn't get one.
        var theirs = theirAfter?.filterNot { a -> fromNowhere(a) && mentioned(userText, a) }
        // "I pull a rocket launcher out of my bag": only the player claimed it, the scene never produced it.
        var mine = myAfter?.filterNot { a -> fromNowhere(a) && mentioned(userText, a) && !mentioned(replyText, a) }
        val toMe = mine?.let { m -> added(myBefore, m).filter { g -> theirBefore.any { same(it, g) } } }.orEmpty()
        val toThem = theirs?.let { t -> added(theirBefore, t).filter { g -> myBefore.any { same(it, g) } } }.orEmpty()
        if (toMe.isNotEmpty()) theirs = (theirs ?: theirBefore).filterNot { t -> toMe.any { same(it, t) } }
        if (toThem.isNotEmpty()) mine = (mine ?: myBefore).filterNot { m -> toThem.any { same(it, m) } }
        return theirs to mine
    }

    /** Words small models copy from the format example ("Gegenstand", "…") instead of a real item. */
    private val PLACEHOLDERS = setOf("gegenstand", "gegenstände", "item", "items", "…", "...", "nichts", "nothing", "leer", "empty", "none", "keine")

    /**
     * An item list as the model wrote it → clean names. Splits on commas only outside brackets, so
     * "Runenkreide (✦ Wahrschrift: kann nicht lügen, drei Striche übrig)" stays one item.
     */
    fun cleanList(raw: List<String>): List<String> = raw
        .map { it.trim().trimStart('…', '|', '.', ',', '-', ' ').trim('"', '„', '“', ' ') }
        .filter { it.isNotEmpty() && it.lowercase() !in PLACEHOLDERS && it.any(Char::isLetter) }
        .filter { it.count { c -> c == '(' } >= it.count { c -> c == ')' } }   // a lone tail like "drei Striche übrig)"

    fun splitOutsideBrackets(body: String): List<String> {
        val out = mutableListOf<String>(); val cur = StringBuilder(); var depth = 0
        for (ch in body) {
            when {
                ch == '(' || ch == '[' && depth > 0 -> { depth++; cur.append(ch) }
                ch == ')' || ch == ']' && depth > 0 -> { depth = (depth - 1).coerceAtLeast(0); cur.append(ch) }
                (ch == ',' || ch == '\n' || ch == '|') && depth == 0 -> { out += cur.toString(); cur.clear() }
                else -> cur.append(ch)
            }
        }
        out += cur.toString()
        return out
    }

    /**
     * Story turn: the player buys or takes something ("ich kaufe alle Kräuter") and the narrator books it into a
     * companion's bag instead of the player's. Items that appear in a companion's list, are named in the
     * player's own action and weren't given to that companion move to the player.
     */
    private val ACQUIRE = Regex("\\b(kauf|nehm|nimm|pack|steck|sammel|pflück|heb|ergatter|erwerb|buy|take|grab|pick|collect|pocket)\\p{L}*", RegexOption.IGNORE_CASE)
    fun boughtByPlayer(action: String, compBefore: List<String>, compAfter: List<String>, compName: String): List<String> {
        if (!ACQUIRE.containsMatchIn(action)) return emptyList()
        val short = compName.callName()
        if (Regex("\\b(für|to|for)\\s+$short\\b|\\b$short\\b.{0,20}\\b(geb|schenk|give)", RegexOption.IGNORE_CASE).containsMatchIn(action)) return emptyList()
        return added(compBefore, compAfter).filter { mentioned(action, it) }
    }

    /** Keeps an item's origin note when the model renamed it. */
    fun carryNotes(notes: Map<String, String>, after: List<String>): Map<String, String> =
        after.mapNotNull { a -> (notes[a] ?: notes.entries.firstOrNull { same(it.key, a) }?.value)?.let { a to it } }.toMap()
}
