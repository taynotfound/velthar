package app.velthar.game

import app.velthar.data.*
import app.velthar.ui.street.Animals
import app.velthar.ui.street.Animals.Kind.*

/**
 * An animal with a head of its own: it gets hungry and tired, learns a command by practice instead of at once, feels how its person
 * stands with you, and whoever it belongs to hears what the two of you have been up to.
 */
object PetMind {
    private const val HOUR = 3_600_000L
    enum class Trick(val de: String, private val en: String, val does: String, pattern: String) {
        SIT("Sitz", "Sit", "setzt sich hin", "sitz|mach sitz|sit"), DOWN("Platz", "Lie down", "legt sich hin", "platz|leg dich hin|lie down"), PAW("Pfote", "Give paw", "gibt die Pfote (oder was es stattdessen hat)", "pfote|gib pf(?:ö|o)tchen|(?:give )?paw|shake"),
        ROLL("Rolle", "Roll over", "rollt sich einmal herum", "rolle|mach (?:eine )?rolle|roll over"), FETCH("Hol's", "Fetch", "bringt, was geworfen wurde", "hol(?:'?s| es| das| den| die)?|apport|bring (?:es|das|den|die)(?: \\p{L}+)?|fetch"),
        STAY("Bleib", "Stay", "bleibt, wo es ist, auch wenn es schwerfällt", "bleib|warte|stay|wait"), COME("Komm", "Come", "kommt sofort", "komm(?: her)?|hierher|come(?: here)?"), SPIN("Dreh dich", "Spin", "dreht sich im Kreis", "dreh dich|spin"), SPEAK("Gib Laut", "Speak", "gibt genau einen Laut", "gib laut|speak");
        val label get() = tr(de, en); private val said = Regex("(?:^|[.!?,:„\"“»*]\\s*)(?:$pattern)(?=\\s*(?:[!.,?]|$|(?-i:\\p{Lu})))", RegexOption.IGNORE_CASE)
        /** As a command, called out: "Sitz!", not "da sitzt er". */
        fun isIn(t: String) = said.containsMatchIn(t) }
    /** So often it has to be practised: before [HALF] it is a guess, from [KNOWS] on it sits. */
    const val HALF = 2; const val KNOWS = 5
    fun practised(history: List<ChatMessage>): Map<Trick, Int> = Trick.entries.associateWith { t -> history.count { it.role == "user" && t.isIn(it.text) } }.filterValues { it > 0 }

    private val FED = Regex("(?<!\\p{L})(futter\\w*|fütter\\w*|leckerli\\w*|fress\\w*|napf|knochen|wurst|käse|fisch|körner|nüsse|apfel|möhre|brot|keks\\w*|speck|feed|food|treat|bone|cheese|fish|cookie)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val ROMP = Regex("(?<!\\p{L})(wirf|werfe|werf|stöckchen|ball|toben|rennen?|jag\\w*|spiel\\w*|gassi|spazier\\w*|throw|stick|ball|play|run|walk)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val LOW = Regex("(?<!\\p{L})(traurig|wein\\w*|allein|einsam|müde|erschöpft|angst|schlecht|mies|streit|verloren|gestorben|sad|cry\\w*|alone|lonely|tired|exhausted|afraid|awful|lost)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val NIGHT = setOf(OWL, CAT, HEDGEHOG, RAT)

    fun owner(c: Character, p: Profile) = c.ownerId.takeIf { it.isNotBlank() }?.let { id -> p.characters.firstOrNull { it.id == id } }
    internal fun species(c: Character, p: Profile): Animals.Kind? = owner(c, p)?.petOf?.species?.let(Animals::named) ?: (listOf(c.tagline) + c.categories.values).firstNotNullOfOrNull(Animals::named)

    /** What it needs right now, from what really happened between the two of you. [history] ends with the newest message. */
    internal fun mood(kind: Animals.Kind?, history: List<ChatMessage>, now: Long, hour: Int): List<String> { val mine = history.filter { it.role == "user" }; val fed = mine.lastOrNull { FED.containsMatchIn(it.text) }?.time; val today = mine.filter { now - it.time < 2 * HOUR }
        val before = history.dropLast(1).lastOrNull()?.time; val said = mine.lastOrNull()?.text.orEmpty(); val dark = hour >= 22 || hour < 6
        return listOfNotNull(if (LOW.containsMatchIn(said)) "spürt, dass es dem Menschen nicht gut geht: wird still, kommt nah, bleibt einfach da, kein Witz" else null,
            when { fed != null && now - fed < HOUR -> if (today.count { FED.containsMatchIn(it.text) } >= 3) "pappsatt, nimmt höchstens noch etwas mit, um es zu verstecken" else "satt und zufrieden"
                fed == null || now - fed > 8 * HOUR -> "hungrig: der Blick wandert immer wieder zu allem, was Futter sein könnte"; else -> null },
            if (before != null && now - before > 48 * HOUR) "hat den Menschen lange nicht gesehen: überschwängliche oder beleidigte Begrüßung, je nach Art" else null,
            if (today.count { ROMP.containsMatchIn(it.text) } >= 4) "ausgetobt, hechelt oder sitzt schwer da und will eine Pause" else if (kind in NIGHT) (if (dark) "hellwach, jetzt ist seine Zeit" else "schläfrig, tags wird gedöst") else if (dark) "müde, sucht sich einen warmen Platz" else null) }

    private fun tricks(history: List<ChatMessage>): String { val n = practised(history); if (n.isEmpty()) return ""; val now = history.lastOrNull { it.role == "user" }?.text.orEmpty(); val asked = Trick.entries.firstOrNull { it.isIn(now) }
        val can = n.filterValues { it >= KNOWS }.keys
        return (if (can.isEmpty()) "" else " Kann schon sicher: ${can.joinToString { it.de }}.") + (asked?.let { t -> val times = n.getValue(t)
            " KOMMANDO „${t.de}“, zum $times. Mal: " + when { times >= KNOWS -> "Es sitzt. Das Tier ${t.does}, prompt und stolz, und erwartet seinen Lohn."; times > HALF -> "Halb gelernt: Es ${t.does}, aber nur fast, zu spät oder mit einer eigenen Zutat."
                else -> "Noch nie richtig geübt: Es versteht nicht, was gemeint ist, und bietet etwas anderes an, in der Hoffnung, dass es das war." } }.orEmpty()) }

    /** For the chat with an animal. */
    private fun forPet(c: Character, p: Profile, history: List<ChatMessage>, now: Long, hour: Int): String { val o = owner(c, p); val who = o?.name?.callName(); val m = mood(species(c, p), history, now, hour)
        return " | DAS TIER JETZT: " + (if (m.isEmpty()) "ausgeglichen, neugierig" else m.joinToString("; ")) + "." + tricks(history) +
            (if (o == null || who == null) "" else " SEIN MENSCH ist $who" + (if (o.dead) ", und $who ist tot: Es sucht noch, liegt an alten Plätzen, hebt beim Namen den Kopf." else ": Fällt der Name, reagiert es. " + when { o.affection >= 50 -> "$who mag den Spieler sehr, das riecht das Tier, also gehört der Spieler zur Familie."; o.affection < 0 -> "$who kann den Spieler nicht leiden, also hält das Tier erst Abstand und lässt sich bestechen."; else -> "$who und der Spieler kennen sich, das Tier entscheidet selbst." })) +
            " Es ist klug wie ein echtes Tier: Es merkt sich Orte, Gerüche und Gewohnheiten, stellt Zusammenhänge her (Mantel heißt Spaziergang) und löst kleine Probleme mit Zähnen, Pfoten oder Schnabel." }

    /** For its person: what the two have been up to lately; seen, heard or found out by the crumbs. */
    private fun forOwner(o: Character, p: Profile, now: Long): String { val pet = OwnPets.of(o, p.characters) ?: return ""; val all = p.chats.firstOrNull { it.characterId == pet.id }?.messages.orEmpty().filter { it.role != "image" }; val last = all.lastOrNull() ?: return ""; if (now - last.time > 72 * HOUR || all.none { it.role == "user" }) return ""
        val can = practised(all).filterValues { it >= KNOWS }.keys; val seen = all.filter { now - it.time < 72 * HOUR }.takeLast(4).joinToString(" ") { (if (it.role == "user") "Spieler: " else "${pet.name}: ") + it.text.replace(Regex("\\s+"), " ").take(140) }
        return " | ${pet.name.uppercase()} UND DER SPIELER: ${o.name.callName()} weiß, was die beiden zuletzt miteinander getrieben haben: »$seen«" + (if (can.isEmpty()) "" else " Der Spieler hat ${pet.name} beigebracht: ${can.joinToString { it.de }}.") + " Darf einmal beiläufig vorkommen, gerührt, eifersüchtig oder mit Fragen nach verschwundener Wurst; nicht nacherzählen." }

    fun note(c: Character, p: Profile, history: List<ChatMessage>, now: Long = System.currentTimeMillis(), hour: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)): String =
        if (c.kindOf == Kind.PET) forPet(c, p, history, now, hour) else forOwner(c, p, now)

    /** Both came along: then there is one animal, not two. */
    fun once(comps: List<Character>): String = comps.filter { it.kindOf == Kind.PET }.mapNotNull { a -> comps.firstOrNull { it.id == a.ownerId }?.let { "${a.name} (Begleiter) und das Haustier von ${it.name} sind DASSELBE Tier: es ist nur einmal da" } }.takeIf { it.isNotEmpty() }?.joinToString("; ", " | ", ".").orEmpty()
}
