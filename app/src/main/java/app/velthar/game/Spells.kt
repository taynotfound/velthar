package app.velthar.game

import app.velthar.data.*

/**
 * Small magic, learned by talking: a companion teaches you the words of a spell in the chat, you say them, and from then
 * on they work in every adventure. In a story a spell is a roll like any other; said aloud without a slip it is easier.
 */
object Spells {
    const val SKILL = "Zauberei"
    /** [needs]: how close you must be before somebody shows you. [de]/[en]: the words, plain enough for a phone to hear. */
    data class Spell(val id: String, val emoji: String, private val nameDe: String, private val nameEn: String, val de: String, val en: String, private val doesDe: String, private val doesEn: String, val hard: Checks.Hard, val told: String, val fits: Regex) {
        val name get() = tr(nameDe, nameEn); val words get() = tr(de, en); val does get() = tr(doesDe, doesEn)
        val needs get() = when (hard) { Checks.Hard.EASY -> 0; Checks.Hard.MEDIUM -> 20; Checks.Hard.HARD -> 45 }
    }
    private fun r(s: String) = Regex(s, RegexOption.IGNORE_CASE)
    private val E = Checks.Hard.EASY; private val M = Checks.Hard.MEDIUM; private val H = Checks.Hard.HARD

    val ALL = listOf(
        Spell("spark", "✨", "Funke", "Spark", "Funke, wach auf und tanz", "Little spark, wake up and dance", "Macht Licht oder zündet etwas Kleines an.", "Makes light or sets something small alight.", E,
            "ein handgroßes Licht oder eine kleine Flamme, die Trockenes anzündet, kein Feuerball", r("schmied|feuer|kerze|laterne|köch|koch|bäck|smith|fire|candle|lantern|cook|baker")),
        Spell("mend", "🧵", "Flicken", "Mend", "Was zerbrach, sei wieder ganz", "What was broken shall be whole", "Fügt einen zerbrochenen Gegenstand zusammen.", "Puts a broken thing back together.", E,
            "ein zerbrochener Gegenstand bis zur Größe eines Stuhls wird wieder ganz, nichts Lebendiges", r("handwerk|schneider|tischler|zimmer|mechanik|bastel|töpfer|craft|tailor|carpenter|mechanic|tinker|potter")),
        Spell("hush", "🤫", "Samtpfote", "Hush", "Still wie Schnee, weich wie Staub", "Quiet as snow and soft as dust", "Verschluckt deine Schritte für kurze Zeit.", "Swallows your footsteps for a while.", E,
            "Schritte und Bewegungen des Spielers sind für kurze Zeit lautlos, sichtbar bleibt er", r("dieb|schleich|jäger|jägerin|spion|schmuggl|katze|thief|sneak|hunter|spy|smuggl|cat")),
        Spell("door", "🗝️", "Schlossflüstern", "Lock-whisper", "Schloss, vergiss, wozu du bist", "Lock, forget what you are for", "Öffnet ein Schloss, eine Truhe, eine Tür.", "Opens a lock, a chest, a door.", M,
            "ein gewöhnliches Schloss oder ein Riegel springt auf; magisch Versiegeltes wehrt sich", r("dieb|schloss|schlüssel|einbr|gauner|schmuggl|thief|lock|key|burgl|crook|smuggl")),
        Spell("wind", "🌬️", "Windstoß", "Gust", "Wind, du schuldest mir noch was", "Wind, you owe me something still", "Eine Bö, die umwirft, löscht oder trägt.", "A gust that topples, snuffs out or carries.", M,
            "eine kräftige Bö in eine Richtung: wirft um, löscht Flammen, trägt Leichtes davon", r("kapitän|matros|segel|seefahr|schiff|pilot|flieg|sturm|captain|sailor|sail|ship|pilot|flying|storm")),
        Spell("ward", "🛡️", "Bannkreis", "Ward", "Bis hierher und kein Stück weiter", "This far and not one step further", "Ein Schild, der den nächsten Schlag fängt.", "A shield that catches the next blow.", M,
            "ein schimmernder Schild fängt einen einzigen Angriff ab, dann zerfällt er", r("wache|wächter|ritter|soldat|söldner|krieger|leibwä|guard|knight|soldier|mercenary|warrior|bouncer")),
        Spell("beast", "🦉", "Tierzunge", "Beast-tongue", "Fell und Feder, sprecht mit mir", "Fur and feather, speak to me", "Ein Tier versteht dich und antwortet.", "An animal understands you and answers.", M,
            "ein Tier in der Nähe versteht den Spieler und antwortet auf seine Art, gehorchen muss es nicht", r("tier|wolf|vogel|falk|rabe|pferd|förster|wald|animal|wolf|bird|falcon|raven|horse|ranger|forest")),
        Spell("root", "🌿", "Wurzelgriff", "Rootgrip", "Wurzel, halt, was laufen will", "Root, hold on to all that runs", "Ranken halten jemanden am Boden fest.", "Vines hold somebody to the ground.", M,
            "Ranken oder Wurzeln halten eine Person oder ein Tier für ein paar Atemzüge fest, verletzen aber nicht", r("kräut|pflanz|gärtn|garten|druid|bauer|bäuerin|wald|herb|plant|garden|druid|farm|forest")),
        Spell("heal", "🌙", "Wundschlaf", "Woundsleep", "Wunde, schlaf, der Morgen kommt", "Sleep now, wound, the morning comes", "Schließt eine Wunde, lindert Schmerz.", "Closes a wound, eases pain.", M,
            "eine frische Wunde schließt sich oder ein Schmerz lässt nach; Tote und schwere Krankheiten nicht", r("heil|arzt|ärzt|medizin|kräut|pfleg|hebamme|heal|doctor|medic|herb|nurse|midwife")),
        Spell("ghost", "👻", "Geisterklopfen", "Ghost-knock", "Wer noch hier ist, klopfe an", "Whoever lingers, knock for me", "Fragt die Toten eines Ortes. Einmal.", "Asks the dead of a place. Once.", M,
            "ein Geist dieses Orts gibt eine einzige kurze, wahre, aber rätselhafte Antwort", r("geist|tote|friedhof|totengr|medium|spuk|vampir|ghost|dead|grave|haunt|vampir")),
        Spell("truth", "👅", "Zungenlöser", "Tongue-loosener", "Zunge, lass die Lüge los", "Tongue, let go of every lie", "Jemand sagt einen Satz lang die Wahrheit.", "Somebody tells the truth for one sentence.", H,
            "eine Person sagt genau einen Satz lang die Wahrheit und merkt danach, dass sie verzaubert war", r("detektiv|ermittl|richter|anwalt|diplomat|spion|kurtisan|detective|investigat|judge|lawyer|diplomat|spy|courtesan")),
        Spell("twin", "🪞", "Trugbild", "Mirror-self", "Zweimal ich und einmal Luft", "Twice of me and one is air", "Ein Doppelgänger lenkt alle ab.", "A double distracts everybody.", H,
            "ein Ebenbild des Spielers läuft und winkt für kurze Zeit; wer es berührt, greift ins Leere", r("schauspiel|gaukl|künstler|maler|tänz|barde|spiegel|actor|actress|jugg|artist|painter|danc|bard|mirror")),
        Spell("step", "🌀", "Schrittlos", "Stepless", "Eben hier und eben dort", "Here just now and now right there", "Ein Sprung durch den Raum, bis in Sichtweite.", "A leap through space, as far as you can see.", H,
            "der Spieler verschwindet und steht im selben Augenblick an einer Stelle, die er sehen kann, höchstens einen Steinwurf weit", r("reisend|wander|bote|kurier|entdeck|zeit|travell|wander|messenger|courier|explor|time")),
        Spell("sky", "⛈️", "Himmelsvorhang", "Skycurtain", "Himmel, zieh den Vorhang zu", "Sky, now draw the curtain closed", "Ruft Nebel, Regen oder ein Gewitter.", "Calls fog, rain or a thunderstorm.", H,
            "das Wetter schlägt in der Umgebung um: Nebel, Regen oder Gewitter, für etwa eine Stunde; Blitze lenken kann der Spieler nicht", r("wetter|sturm|kapitän|seher|orakel|stern|mond|weather|storm|captain|seer|oracle|star|moon")),
    )
    fun of(id: String) = ALL.firstOrNull { it.id == id }
    private val MAGE = r("magier|magie|hexe|zauber|alchem|rune|druid|scham|dämon|seher|orakel|wizard|witch|mage|magic|sorcer|warlock|shaman|demon|seer|oracle")

    /** What this companion can show you: the trade decides, wizards know more, and everybody has picked up one little charm. Animals teach nothing. */
    fun taughtBy(c: Character): List<Spell> { if (c.isPlayer || c.dead || c.kindOf == Kind.PET) return emptyList()
        val t = c.tagline + " " + listOf("Job", "Hobbys", "Kernkonzept").mapNotNull { (Templates.companion(c.fromTemplate)?.categories.orEmpty() + c.categories.filterValues { v -> v.isNotBlank() })[it] }.joinToString(" ")
        val seed = (c.fromTemplate ?: c.name).hashCode(); val mine = ALL.shuffled(kotlin.random.Random(seed)); val mage = MAGE.containsMatchIn(t)
        val easy = mine.first { it.hard == E }
        return (listOf(easy) + mine.filter { it.fits.containsMatchIn(t) }.take(if (mage) 3 else 2) + (if (mage) mine.filter { it.hard != E }.take(3) else emptyList())).distinct().sortedWith(compareBy({ it.needs }, { ALL.indexOf(it) })) }

    private fun plain(s: String) = s.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim().split(' ').filter { it.isNotEmpty() }
    private fun near(a: String, b: String) = a == b || (a.length > 4 && b.length > 4 && a.take(4) == b.take(4))
    /** How much of the words was said, in the right order, 0 to 1. Ears and thumbs both slip, so a word may be a little off. */
    fun heard(text: String, s: Spell): Float { val t = plain(text); return maxOf(part(t, plain(s.de)), part(t, plain(s.en))) }
    private fun part(t: List<String>, w: List<String>): Float { if (t.isEmpty()) return 0f; val row = IntArray(t.size + 1)
        // Only words close together count: the same words strewn over a long message are no spell.
        var best = 0; for (from in t.indices) { val win = t.subList(from, minOf(t.size, from + w.size + 2)); row.fill(0)
            for (x in w) { var diag = 0; for (j in win.indices) { val up = row[j + 1]; row[j + 1] = if (near(x, win[j])) diag + 1 else maxOf(up, row[j]); diag = up } }
            best = maxOf(best, row[win.size]) }
        return best.toFloat() / w.size }
    const val SAID = 0.8f; const val CLEAN = 0.99f
    fun says(text: String, s: Spell) = heard(text, s) >= SAID
    /** The spell in these words, if it is one you have learned. */
    fun castIn(text: String, p: Profile): Spell? = p.spells.mapNotNull { of(it.id) }.map { it to heard(text, it) }.filter { it.second >= SAID }.maxByOrNull { it.second }?.first

    /** Using the same spell again within three moves wears it out: one step harder. Said aloud without a slip: one step easier. */
    fun tired(s: Spell, past: List<ChatMessage>) = past.filter { it.role == "user" }.takeLast(3).any { says(it.text, s) }
    fun check(s: Spell, past: List<ChatMessage>, aloud: Boolean = false): Checks.Check { val step = s.hard.ordinal + (if (tired(s, past)) 1 else 0) - (if (aloud) 1 else 0)
        return Checks.Check(SKILL, Checks.Hard.entries[step.coerceIn(0, 2)]) }

    /** What the narrator needs to know when one is cast, and that it can be done at all. */
    fun told(action: String, p: Profile, roll: Roll? = null): String { if (action.startsWith("(")) return ""; val s = castIn(action, p) ?: return ""
        if (roll != null && !Checks.end(roll).good) return " | ZAUBER MISSLINGT: Der Spieler spricht „${s.words}“, aber »${s.name}« wirkt diesmal NICHT wie gedacht. Was es sonst täte (${s.told}), geschieht nicht: Die Magie verpufft oder tut sichtbar etwas anderes, Falsches. Das Hindernis besteht weiter."
        return " | ZAUBER: Der Spieler spricht „${s.words}“ und wirkt damit »${s.name}«. Er kann das wirklich, in jeder Welt. Wirkung, wenn es gelingt: ${s.told}. Zeig die Magie mit einem eigenen Bild und lass Umstehende darauf reagieren; mehr als das kann der Zauber nicht." }
    /** The same for the narrator of an adventure with friends: whoever throws for magic there has learned it. */
    fun shared(text: String): String { val (said, roll) = Checks.lineOf(text); if (roll == null || roll.skill != SKILL && roll.skill != tr(SKILL, "Magic")) return ""; val s = ALL.map { it to heard(said, it) }.filter { it.second >= SAID }.maxByOrNull { it.second }?.first ?: return ""
        return if (Checks.end(roll).good) " (SPELL, really learned: ${s.told} Show it as real magic.)" else " (SPELL FAILS: this does NOT happen: ${s.told} The magic fizzles or does something else, the obstacle stays.)" }
    fun known(p: Profile) = p.spells.mapNotNull { of(it.id) }.takeIf { it.isNotEmpty() }?.joinToString("; ", " | GELERNTE ZAUBER des Spielers: ", ". Passt einer wirklich zur Lage, darf höchstens eine der Optionen ihn nutzen, mit seinem genauen Wortlaut in Anführungszeichen: \"OPTION: [$SKILL mittel] Ich flüstere: „…“\". Andere Zauber kann er nicht, also keine Option mit $SKILL ohne einen dieser Sprüche.") { "${it.name} „${it.words}“" }.orEmpty()

    /** For the companion who teaches: the words come out in the talk, not as a school lesson. */
    fun teachNote(c: Character, s: Spell, said: String): String = if (says(said, s)) " | ZAUBER GELERNT: Der Spieler hat „${s.words}“ gerade zum ersten Mal richtig gesprochen, und es wirkt: ${s.told}. Beschreib in einem Satz, was hier bei euch passiert, und reagier so, wie du bist: stolz, neidisch, erschrocken, gerührt. Er kann es ab jetzt allein."
        else " | DU BRINGST DEM SPIELER EINEN ZAUBER BEI: »${s.name}«, ${s.told}. Der Spruch lautet Wort für Wort „${s.words}“. Sag ihn in deiner Antwort genau so in Anführungszeichen, verrat eine Eigenheit dabei (Atem, Haltung, woran man denken muss), wie DU ihn gelernt hast oder wozu du ihn einmal gebraucht hast, und lass ihn den Spruch selbst sagen. " +
            "Kein Unterricht, ihr redet; antworte zuerst auf das, was er sagt. Lebst du in einer Welt ohne Magie, hast du ihn von jemandem aufgeschnappt und wunderst dich selbst, dass er wirkt. Ohne den Spruch gelingt ihm noch nichts."
    /** Magic in an ordinary talk. */
    fun chatNote(said: String, p: Profile): String = castIn(said, p)?.let { " | ZAUBER: Der Spieler hat „${it.words}“ gesprochen, und es wirkt wirklich: ${it.told}. Lass es geschehen und reagier darauf, wie es zu dir passt." }.orEmpty()

    fun learned(p: Profile, s: Spell, c: Character, now: Long = System.currentTimeMillis()): Profile = if (p.spells.any { it.id == s.id }) p.copy(practice = null)
        else p.copy(practice = null, spells = p.spells + KnownSpell(s.id, c.name, now), skills = Skills.addXp(p.skills, SKILL, "velthar", Skills.XP_PER_LEVEL))
}
