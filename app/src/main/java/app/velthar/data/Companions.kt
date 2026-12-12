package app.velthar.data

import kotlinx.serialization.Serializable

/**
 * What kind of companion someone is. Humans (and other folk who talk: dwarves, demons in good shoes) can be
 * texted; pets answer a DM with paws and noises; magical creatures sit somewhere in between.
 */
object Kind {
    const val HUMAN = "mensch"
    const val PET = "tier"
    const val CREATURE = "wesen"
    val ALL = listOf(HUMAN, PET, CREATURE)

    fun emoji(kind: String) = when (kind) { PET -> "🐾"; CREATURE -> "✨"; else -> "🧑" }
    fun label(kind: String) = when (kind) {
        PET -> tr("Haustiere", "Pets"); CREATURE -> tr("Wesen", "Creatures"); else -> tr("Menschen", "Humans")
    }
    fun one(kind: String) = when (kind) {
        PET -> tr("Haustier", "Pet"); CREATURE -> tr("Fabelwesen", "Magical creature"); else -> tr("Mensch & Volk", "Human & folk")
    }
    fun hint(kind: String) = when (kind) {
        PET -> tr("Spricht nicht, versteht aber alles, was nach Futter klingt.", "Doesn't talk, but understands anything that sounds like food.")
        CREATURE -> tr("Redet – nach eigener Logik.", "Talks – by its own logic.")
        else -> tr("Kann dir schreiben, sobald ihr euch gut genug kennt.", "Can text you once you know each other well enough.")
    }
}

/** A companion's own pet: comic relief with a will of its own. Never speaks. */
@Serializable
data class Pet(val name: String = "", val species: String = "", val emoji: String = "🐾", val quirk: String = "") {
    val isBlank get() = name.isBlank() && species.isBlank()
    fun line() = "$emoji $name" + (if (species.isNotBlank()) " ($species)" else "")
}

/** Affection needed before a companion met in a story will text with you. */
const val DM_UNLOCK_AFFECTION = 10

/** Player turns in the right story before its hidden companion joins you. */
const val UNLOCK_TURNS = 3

val Character.template: CompanionTemplate? get() = Templates.companion(fromTemplate)
val Character.kindOf: String get() = kind.ifBlank { template?.kind ?: Kind.HUMAN }
val Character.petOf: Pet? get() = (pet ?: template?.pet)?.takeIf { !it.isBlank }
/** Locked companions can't be texted yet; pets and creatures are never locked. */
val Character.canDm: Boolean get() = !dmLocked || kindOf != Kind.HUMAN

/**
 * Who wants to come on which quest. Three things count: what the companion loves, what they fear,
 * and how well they know you – a deep bond drags even Sorrel into a haunted forest (complaining).
 */
object Willingness {
    enum class Level { GLAD, HESITANT, REFUSES }
    data class Verdict(val level: Level, val reason: String, val tag: String? = null)

    /** Story tags we recognise; everything else is neutral. */
    val TAGS = listOf("Horror", "Survival", "Krieg", "Strategie", "Intrige", "Romantik", "Flirt", "Abenteuer", "Erkundung", "Humor", "Gemütlich", "Mystery", "Mentoring", "Zuneigung", "Freundschaft")

    fun loves(c: Character): List<String> = c.template?.loves ?: derived(c).first
    fun fears(c: Character): List<String> = c.template?.fears ?: derived(c).second

    /** Own creations: read the sliders. A couch potato fears adventure, a pacifist fears war. */
    private fun derived(c: Character): Pair<List<String>, List<String>> {
        val v = { k: String -> c.traits[k] ?: 0 }
        val loves = mutableListOf<String>(); val fears = mutableListOf<String>()
        if (c.kindOf == Kind.PET) { loves += listOf("Abenteuer", "Erkundung", "Gemütlich"); fears += "Krieg" }
        if (v("abenteuer") >= 5) loves += listOf("Abenteuer", "Erkundung", "Survival") else if (v("abenteuer") <= -5) fears += listOf("Abenteuer", "Survival", "Erkundung", "Horror")
        if (v("aggression") >= 5) loves += "Krieg" else if (v("aggression") <= -6) fears += "Krieg"
        if (v("stratege") >= 7) loves += listOf("Strategie", "Intrige")
        if (v("extro") >= 12) loves += "Humor" else if (v("extro") <= -12) fears += "Intrige"
        if (v("liebevoll") >= 6) loves += listOf("Romantik", "Gemütlich", "Zuneigung")
        if (v("humor") >= 5) loves += "Humor" else if (v("humor") <= -6) fears += "Humor"
        if (v("impulsiv") >= 7) fears += "Gemütlich"
        return loves.distinct() to fears.distinct().filter { it !in loves }
    }

    /**
     * [tags] are the story's genre and tags. [cast] = the scenario was written with this companion in it:
     * they come at least hesitantly, whatever they fear.
     */
    fun of(c: Character, tags: List<String>, cast: Boolean = false): Verdict {
        val t = tags.flatMap { it.split('·', '&', ',', '/') }.map { it.trim() }.filter { it.isNotEmpty() }
        fun hit(list: List<String>) = list.firstOrNull { l -> t.any { it.equals(l, true) || it.contains(l, true) } }
        val love = hit(loves(c)); val fear = hit(fears(c))
        val stage = app.velthar.ai.Prompts.stageOf(c.affection)
        var score = 1 + listOf(-2, 0, 1, 2, 3)[stage] + (if (love != null) 2 else 0) - (if (fear != null) 3 else 0)
        if (cast) score = maxOf(score, 0)
        val name = c.name.substringBefore(' ')
        return when {
            score >= 2 -> Verdict(Level.GLAD, when {
                love != null -> tr("$name liebt ${label(love)} und packt schon", "$name loves ${label(love).lowercase()} and is already packing")
                stage >= 3 -> tr("$name geht mit dir überallhin", "$name goes anywhere with you")
                else -> tr("$name ist dabei", "$name is in")
            }, love)
            score >= 0 -> Verdict(Level.HESITANT, when {
                fear != null && stage >= 3 -> tr("$name hasst ${label(fear)} – kommt aber mit. Für dich. Zitternd.", "$name hates ${label(fear).lowercase()} – but comes along. For you. Shaking.")
                fear != null -> tr("$name murrt über ${label(fear)}, kommt aber mit", "$name grumbles about ${label(fear).lowercase()}, but comes along")
                stage <= 1 -> tr("$name kennt dich kaum – kommt mit, wenn es sich lohnt", "$name barely knows you – comes if it's worth it")
                else -> tr("$name zögert, kommt aber mit", "$name hesitates, but comes along")
            }, fear)
            else -> Verdict(Level.REFUSES, excuse(c, fear, stage), fear)
        }
    }

    /** Refusals are jokes, not guilt trips. */
    fun excuse(c: Character, fear: String?, stage: Int): String {
        val name = c.name.substringBefore(' ')
        c.template?.excuse?.takeIf { fear != null && it.isNotBlank() }?.let { return "$name: $it" }
        if (fear == null && stage == 0) return tr("$name: »Mit dir? Ich zähl doch jetzt noch meine Löffel nach.«", "$name: \"With you? I'm still counting my spoons.\"")
        if (c.kindOf == Kind.PET) return tr("$name legt sich demonstrativ auf deine Stiefel. Nein heißt nein.", "$name lies down on your boots, pointedly. No means no.")
        return name + ": " + when (fear) {
            "Horror" -> tr("»Ich hab mir gerade die Haare gewaschen. Für die nächsten drei Wochen.«", "\"I just washed my hair. For the next three weeks.\"")
            "Krieg", "Strategie" -> tr("»Mein Schwertarm ist … verstaucht. Seit Geburt.«", "\"My sword arm is … sprained. Since birth.\"")
            "Intrige" -> tr("»Bälle? Da muss man tanzen und lügen. Gleichzeitig.«", "\"Balls? You have to dance and lie there. At the same time.\"")
            "Romantik", "Flirt", "Zuneigung" -> tr("»Zu viele Gefühle. Ich krieg Ausschlag.«", "\"Too many feelings. I break out in hives.\"")
            "Gemütlich" -> tr("»Ein ruhiger Abend? Ich schlaf ein und tret im Traum Leute.«", "\"A quiet evening? I'll fall asleep and kick people in my dreams.\"")
            "Abenteuer", "Erkundung", "Survival" -> tr("»Draußen? Da ist Wetter.«", "\"Outside? There's weather out there.\"")
            "Humor" -> tr("»Ich lache nicht. Ich habe es einmal versucht. Es war schrecklich.«", "\"I don't laugh. I tried it once. It was awful.\"")
            else -> tr("»Wir kennen uns kaum. Ich sterbe doch nicht für Fremde.«", "\"We barely know each other. I'm not dying for strangers.\"")
        }
    }

    /** One line for the narrator: how someone feels about being here. */
    fun forNarrator(v: Verdict): String = when (v.level) {
        Level.GLAD -> "kam gern mit" + (v.tag?.let { " (liebt $it)" } ?: "")
        Level.HESITANT -> "kam widerwillig mit" + (v.tag?.let { " ($it ist nicht ihr/sein Ding)" } ?: "") + " – murrt, macht nervöse Witze, schlägt öfter Umkehren vor; wächst vielleicht über sich hinaus"
        Level.REFUSES -> "wollte eigentlich nicht mit"
    }
}

/** Relationships don't have to be solemn: a joke per stage, different for people and for pets. */
object BondHumor {
    fun line(c: Character): String {
        val stage = app.velthar.ai.Prompts.stageOf(c.affection)
        return if (c.kindOf == Kind.PET) when (stage) {
            0 -> tr("Faucht. Hat dich als Feind ins Tagebuch eingetragen.", "Hisses. Has entered you in its diary as an enemy.")
            1 -> tr("Schnuppert an dir. Urteil: ausbaufähig.", "Sniffs you. Verdict: room for improvement.")
            2 -> tr("Bringt dir tote Dinge. Als Geschenk. Bitte freu dich.", "Brings you dead things. As a gift. Please look pleased.")
            3 -> tr("Schläft auf deinem Gesicht. Das ist Liebe.", "Sleeps on your face. That's love.")
            else -> tr("Würde für dich beißen. Beißt manchmal trotzdem dich.", "Would bite for you. Still bites you sometimes.")
        } else when (stage) {
            0 -> tr("Zählt nach jedem Treffen die Löffel.", "Counts the spoons after every visit.")
            1 -> tr("Kennt deinen Namen. Spricht ihn noch falsch aus.", "Knows your name. Still says it wrong.")
            2 -> tr("Hat dir einen Spitznamen gegeben. Verrät dir nicht, welchen.", "Has given you a nickname. Won't tell you which.")
            3 -> tr("Isst von deinem Teller, ohne zu fragen.", "Eats off your plate without asking.")
            else -> tr("Würde für dich eine Leiche verstecken. Fragt nur, wie groß.", "Would hide a body for you. Only asks how big.")
        }
    }
}

/**
 * You decide how you know a companion: what you are to each other and where it started. Both go into the
 * character sheet (as real shared past) and set where the bond begins – old friends don't start at zero.
 */
object Origins {
    const val RELATION = "Wie steht ihr zueinander?"
    const val ORIGIN = "Woher kennt ihr euch?"

    data class Choice(val de: String, val en: String, val affection: Int) { val label get() = tr(de, en) }

    val RELATIONS get() = listOf(
        Choice("Fremde*r", "Stranger", 0), Choice("Freund*in", "Friend", 15), Choice("Verbündete*r", "Ally", 10),
        Choice("Mentor*in", "Mentor", 10), Choice("Schützling", "Protégé", 10), Choice("Rivale/Rivalin", "Rival", -15),
        Choice("Partner*in", "Partner", 35), Choice("Ex", "Ex", 0),
    )
    val ORIGINS get() = listOf(
        Choice("Gerade erst kennengelernt", "Just met", 0),
        Choice("Kindheitsfreunde aus demselben Dorf", "Childhood friends from the same village", 25),
        Choice("Haben zusammen in einem Feldzug gekämpft", "Fought together in a campaign", 20),
        Choice("Sie/er hat dir einmal das Leben gerettet", "They once saved your life", 15),
        Choice("Du hast ihr/ihm einmal das Leben gerettet", "You once saved their life", 20),
        Choice("Nachbarn, die sich über den Gartenzaun streiten", "Neighbours who argue over the fence", 5),
        Choice("Geschäftspartner – nicht immer ehrliche", "Business partners – not always honest ones", 5),
        Choice("Einer schuldet dem anderen Geld", "One owes the other money", -10),
        Choice("Habt euch in einer Wirtshausschlägerei kennengelernt", "Met in a tavern brawl", 5),
        Choice("Waren mal ein Paar – lange her", "Were a couple once – long ago", 5),
    )

    /** Starting affection for a relation + origin (free-text origins count as neutral). */
    fun startAffection(relation: String, origin: String): Int {
        fun find(list: List<Choice>, v: String) = list.firstOrNull { it.de == v || it.en == v }?.affection ?: 0
        return (find(RELATIONS, relation) + find(ORIGINS, origin)).coerceIn(-30, 60)
    }

    /** A template companion with your chosen history. */
    fun apply(c: Character, relation: String, origin: String) = c.copy(
        categories = c.categories + listOfNotNull(relation.takeIf { it.isNotBlank() }?.let { RELATION to it }, origin.takeIf { it.isNotBlank() }?.let { ORIGIN to it }),
        affection = startAffection(relation, origin),
        isPartner = c.isPartner || RELATIONS.firstOrNull { it.de == "Partner*in" }?.let { relation == it.de || relation == it.en } == true,
    )
}

/** Tag of a group chat that popped up on the map (companions met somewhere; you joined). */
const val GROUP_TAG = "gruppe"
