package app.velthar.game

import app.velthar.data.*

/**
 * Everybody has one place where a touch does more than anywhere else, and nobody says where. The player looks for it and hears cold, warm or hot;
 * how warm it is the phone knows, not a model, so that it stays the same place on every evening. All of them are places one can kiss with clothes on.
 */
object Spot {
    /** In the order of the body: neighbours in the list are neighbours on the skin. [words]: how a player writes of it by themselves. */
    class Place(val key: String, private val de: String, private val en: String, val at: String, private val whereEn: String, val words: Regex) { val name get() = tr(de, en); val where get() = tr(at, whereEn) }
    private fun w(s: String) = Regex("(?<!\\p{L})(?:$s)(?!\\p{L})", RegexOption.IGNORE_CASE)
    val ALL = listOf(Place("temple", "Schläfe", "Temple", "an der Schläfe", "on the temple", w("schläfen?|temples?")), Place("ear", "Ohr", "Ear", "hinter dem Ohr", "behind the ear", w("ohr(?:läppchen)?|ears?|earlobe")),
        Place("mouth", "Mundwinkel", "Corner of the mouth", "am Mundwinkel", "at the corner of the mouth", w("mundwinkel|corner of (?:your|the) mouth")), Place("throat", "Hals", "Throat", "seitlich am Hals", "on the side of the neck", w("hals|kehle|throat|side of (?:your|the) neck")),
        Place("nape", "Nacken", "Nape", "im Nacken", "on the nape of the neck", w("nacken|haaransatz|nape")), Place("collar", "Schlüsselbein", "Collarbone", "am Schlüsselbein", "on the collarbone", w("schlüsselbeine?|collarbones?")),
        Place("shoulder", "Schulter", "Shoulder", "an der Schulter", "on the shoulder", w("schultern?|shoulders?")), Place("blades", "Schulterblätter", "Shoulder blades", "zwischen den Schulterblättern", "between the shoulder blades", w("schulterbl(?:att|ätter|ättern)|shoulder ?blades?")),
        Place("waist", "Taille", "Waist", "an der Taille", "at the waist", w("taille|waist")), Place("elbow", "Ellenbeuge", "Crook of the arm", "in der Ellenbeuge", "in the crook of the arm", w("ellenbeuge|armbeuge|crook of (?:your|the) (?:arm|elbow)")),
        Place("wrist", "Handgelenk", "Wrist", "innen am Handgelenk", "on the inside of the wrist", w("handgelenke?|wrists?")), Place("palm", "Handfläche", "Palm", "in der Handfläche", "in the palm of the hand", w("handflächen?|handteller|palms?")))
    enum class Heat(private val de: String, private val en: String, val emoji: String) { COLD("kalt", "cold", "❄️"), WARM("warm", "warm", "🌤️"), HOT("heiß", "hot", "🔥"), THERE("genau da", "right there", "✨"); val word get() = tr(de, en) }
    const val MAY = 60
    fun of(c: Character) = ALL[Math.floorMod((c.id + "·spot").hashCode(), ALL.size)]
    fun heat(c: Character, p: Place): Heat = when (kotlin.math.abs(ALL.indexOf(p) - ALL.indexOf(of(c)))) { 0 -> Heat.THERE; 1 -> Heat.HOT; 2, 3 -> Heat.WARM; else -> Heat.COLD }

    private const val DE = "*Ich suche weiter und küsse dich"; private const val EN = "*I go on looking and kiss you"
    private const val ASK_DE = "Irgendwo gibt es eine Stelle, die du mir verschweigst. Ich finde sie."; private const val ASK_EN = "Somewhere there is a spot you are keeping from me. I'll find it."
    fun line(p: Place, first: Boolean) = if (first) tr("$ASK_DE *Ich fange an und küsse dich ${p.where}.*", "$ASK_EN *I begin and kiss you ${p.where}.*") else tr("$DE ${p.where}.*", "$EN ${p.where}.*")
    /** Once it is known: straight there. */
    fun again(c: Character) = of(c).let { tr("*Ich küsse dich ${it.where}. Ich weiß ja jetzt, was das mit dir macht.*", "*I kiss you ${it.where}. I know by now what that does to you.*") }
    private val LOOKING = listOf("Ich suche weiter und küsse ", "I go on looking and kiss ")
    private fun ours(t: String) = ASK_DE in t || ASK_EN in t || LOOKING.any { t.trimStart('*').startsWith(it) }
    internal val ITS = Regex("(?<!\\p{L})(?:dein(?:e[mnrs]?)?|your)(?!\\p{L})", RegexOption.IGNORE_CASE)
    internal val YOU = Regex("(?<!\\p{L})(?:dich|dir|you)(?!\\p{L})", RegexOption.IGNORE_CASE)
    /** The same line for the page of an adventure: gestures told plainly, with [n]'s name instead of "you", and what is said in quotes. */
    fun tale(line: String, n: String): String = Regex("\\*([^*]+)\\*|([^*]+)").findAll(line).map { m -> m.groupValues[1].let { g -> if (g.isNotEmpty()) g.replace(ITS) { m2 -> n + if (m2.value.startsWith("y", true)) "’s" else if (n.last() in "sxzß") "’" else "s" }.replace(YOU, n) else m.value.trim().let { if (it.isEmpty()) "" else tr("„$it“", "“$it”") } } }.filter { it.isNotBlank() }.joinToString(" ")
    /** The place a line of the player goes to: a tap names it exactly; in their own words it has to be the other's skin. */
    private val YOURS = Regex("(?<!\\p{L})(?:dir|dich|dein(?:e[mnrs]?)?|you|your)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val TOUCH = Regex("küss|kuss|streich|berühr|\\bkiss|\\btouch|\\bstroke", RegexOption.IGNORE_CASE)
    /** [n]: in an adventure, whom the page is about; there nobody writes stars. */
    fun touched(t: String, n: String = ""): Place? = if (Trace.part(t) || Candor.part(t) || Blind.part(t) || Tumble.part(t) || Waltz.part(t) || Reign.part(t)) null else (Regex("\\*([^*]+)\\*").findAll(t).map { it.groupValues[1] }.filter { YOURS.containsMatchIn(it) }.toList() + (if (n.isEmpty()) emptyList() else t.split(Regex("(?<=[.!?])\\s+|[„“”\"]")).filter { it.contains(n, true) && TOUCH.containsMatchIn(it) }))
        .let { g -> ALL.lastOrNull { p -> g.any { p.words.containsMatchIn(it) } } }

    /** What was tried in this sitting, in order; empty as long as nobody has begun to look. */
    fun tried(all: List<ChatMessage>, n: String = ""): List<Place> { val turns = Embers.sitting(all); val at = turns.indexOfFirst { it.role == "user" && ours(it.text) }; return if (at < 0) emptyList() else turns.drop(at).filter { it.role == "user" }.mapNotNull { touched(it.text, n) }.distinct() }
    fun may(p: Profile, c: Character) = Grown.sensual(p) && c.affection >= MAY && c.kindOf != Kind.PET && !c.dead
    /** After an answer: is it known now? [turns] end with the player's line. */
    fun learned(c: Character, p: Profile, turns: List<ChatMessage>, book: Boolean = false) = c.spotKnown || may(p, c) && of(c) in tried(turns, if (book) c.name.callName() else "")
    fun left(turns: List<ChatMessage>, n: String = "") = tried(turns, n).let { t -> ALL.filter { it !in t } }

    /** Coming back to a spot that is known: every time something else, or the second time sounds like the first (measured 2026-12-30). */
    private val AGAIN = listOf("{N} wollte gerade etwas erzählen, verliert mitten im Satz den Faden und findet ihn nicht wieder. Danach verlangt {N} lachend, dass der Spieler die Schuld daran übernimmt.",
        "{N} lacht laut auf, windet sich ein wenig und hält den Kopf des Spielers trotzdem genau dort fest. Danach sagt {N}, was sich dabei im Bauch tut.",
        "{N} sagt nur den Namen des Spielers, ganz leise, und dann eine Weile gar nichts. Danach streicht {N} dem Spieler langsam übers Haar.",
        "{N} nimmt sich vor, diesmal ganz gelassen zu bleiben, und kündigt das auch an. Das hält genau einen Atemzug lang, dann verrät {N} die eigene Hand, die nach dem Spieler greift.",
        "{N} zählt laut mit, wie lange es sich aushalten lässt, und kommt nur bis vier. Danach fordert {N} eine zweite Runde.",
        "{N} zieht den Spieler zu sich hoch und küsst ihm das selbstzufriedene Lächeln vom Mund. Danach gibt {N} zu, den ganzen Abend darauf gewartet zu haben.",
        "{N} legt die eigene Hand auf die des Spielers und macht alles langsamer, viel langsamer. Danach sagt {N}, warum es so schöner ist.",
        "{N} bekommt Gänsehaut bis zu den Handgelenken und hält dem Spieler zum Beweis den Arm hin. Danach will {N} wissen, woran der Spieler gerade denkt.")
    /** What they do with the player's spot once they know it: never the same twice running. {S}: "am Handgelenk". */
    private val USES = listOf("{N} redet ganz harmlos über etwas anderes und küsst den Spieler dabei wie nebenbei {S}. Danach fragt {N} unschuldig, ob etwas ist.", "{N} streicht dem Spieler mit einer einzigen Fingerspitze {S} entlang, so langsam es geht, und zählt dabei leise mit.", "{N} hält kurz vor der Stelle {S} inne, sodass der Spieler nur den Atem spürt, und wartet. Erst dann kommt der Kuss.",
        "{N} küsst den Spieler {S}, hebt sofort den Kopf und sieht nach, was es angerichtet hat. Dann kommt gleich noch einer.", "{N} kündigt mit einem Lächeln an, jetzt unfair zu werden, und reibt die Nase {S} des Spielers, bis er sich rührt.", "{N} legt die warme Hand {S} des Spielers und lässt sie einfach dort, während {N} weiterredet, als wäre nichts.")
    /** For the next answer; empty unless the player's newest line is about it. [turns] end with that line. */
    fun note(turns: List<ChatMessage>, p: Profile, c: Character, book: Boolean = false): String { if (!may(p, c)) return ""; val said = turns.lastOrNull()?.takeIf { it.role == "user" }?.text ?: return ""; val n = c.name.callName(); val who = if (book) n else ""; val at = touched(said, who) ?: return ""
        // Told anew, the moment of finding it is still that moment.
        val now = at == of(c) && at in tried(turns, who) && Embers.sitting(turns).count { it.role == "user" && touched(it.text, who) == at } == 1
        if (c.spotKnown && !now) return if (at != of(c)) "" else " | DIE STELLE: Der Spieler kennt die empfindlichste Stelle von $n: ${at.at}. Genau dort ist er gerade. Die Antwort BEGINNT damit, was es heute auslöst: ${AGAIN[Math.floorMod((c.id + "·again").hashCode() + turns.count { it.role == "user" && touched(it.text, who) == at }, AGAIN.size)].replace("{N}", n)} Dass es die empfindlichste Stelle ist, wissen beide längst; darüber redet $n nicht mehr. "
        if (at !in tried(turns, who)) return ""; val first = tried(turns, who).size == 1
        return " | HEISS UND KALT: Der Spieler sucht die Stelle, an der $n am empfindlichsten ist, und küsst $n gerade ${at.at}. " + when (heat(c, at)) {
            Heat.COLD -> "Dort geschieht nichts Besonderes: Puls und Atem von $n bleiben ruhig. Die Antwort BEGINNT mit einer kleinen, gelassenen Geste. $n neckt den Spieler gut gelaunt und sagt dabei wörtlich „kalt“."
            Heat.WARM -> "Das ist nah dran. Die Antwort BEGINNT mit einem kleinen Zeichen, das $n lieber versteckt hätte: Gänsehaut, ein kürzerer Atem. $n sagt dabei wörtlich „warm“ und versucht, unbeteiligt zu klingen."
            Heat.HOT -> "Das ist fast die Stelle. Die Antwort BEGINNT damit, dass $n mitten im Wort stockt und sich am Spieler festhält (geschrieben: „an dir“, „an deinem Arm“). $n sagt wörtlich „heiß“, leiser als gewollt. Gefunden ist sie noch nicht: Es fehlt nur ein kleines Stück, und $n hofft, dass der Spieler weitersucht."
            Heat.THERE -> "DAS IST SIE. Die Antwort BEGINNT damit, wie $n die Fassung verliert: die Knie, die Stimme, die Hände, auf die eigene Art. Dann gibt $n es zu, strahlend, verlegen oder widerwillig, ganz nach dem Wesen, und nennt die eigene Stelle dabei beim Namen, als „meine Stelle“: ${at.at}. Es ist die Stelle von $n, nicht die des Spielers. Ab jetzt weiß der Spieler es, und $n will wissen, was der Spieler damit vorhat." } +
            (if (heat(c, at) == Heat.THERE) " " else " $n verrät nicht, wo die Stelle ist, und zeigt auch nicht hin." + (if (first) " Gefällt $n die Suche nicht, sagt $n es, und es ist gut." else "") + " ") }
    // ---- The other way round: they look for the player's. Where they try next the phone works out from the answers, so that they really do get closer. ----
    private const val SEEK_DE = "Jetzt du. Ich habe auch so eine Stelle. Such sie."; private const val SEEK_EN = "Your turn. I have a spot like that, too. Find it."
    fun seek() = tr("*Ich lehne mich zurück.* $SEEK_DE", "*I lean back.* $SEEK_EN")
    fun answer(h: Heat) = when (h) { Heat.COLD -> tr("*Ich schüttle den Kopf.* Kalt.", "*I shake my head.* Cold."); Heat.WARM -> tr("*Ich atme ein bisschen tiefer.* Warm.", "*I breathe a little deeper.* Warm."); Heat.HOT -> tr("*Ich halte mich an dir fest.* Heiß.", "*I hold on to you.* Hot."); Heat.THERE -> tr("*Ich vergesse, was ich sagen wollte.* Genau da.", "*I forget what I was going to say.* Right there.") }
    private val HEARD = listOf(Heat.THERE to w("genau (?:da|dort|hier)|right there"), Heat.HOT to w("heiß|heißer|hot|hotter"), Heat.WARM to w("warm|wärmer|warmer|lauwarm"), Heat.COLD to w("kalt|kälter|eiskalt|cold|colder"))
    private val SAID = Regex("[„“\"]([^„“”\"]+)[“”\"]")
    private fun heard(t: String): Heat? = (SAID.findAll(t).joinToString(" ") { it.groupValues[1] }.ifEmpty { t.replace(Regex("\\*[^*]*\\*"), " ") }).let { s -> HEARD.firstOrNull { it.second.containsMatchIn(s) }?.first }
    private fun fits(p: Place, tried: Place, h: Heat) = when (kotlin.math.abs(ALL.indexOf(p) - ALL.indexOf(tried))) { 0 -> Heat.THERE; 1 -> Heat.HOT; 2, 3 -> Heat.WARM; else -> Heat.COLD } == h
    /** [tries]: where they were and what they heard, the last one still open; [mock]: the answers do not go together. */
    class Hunt(val tries: List<Pair<Place, Heat?>>, val mock: Boolean) { val at get() = tries.last().first; val over get() = tries.last().second == Heat.THERE; /** the answer given just now */ val last get() = if (over) Heat.THERE else tries.getOrNull(tries.size - 2)?.second }
    private fun next(c: Character, tries: List<Pair<Place, Heat?>>): Pair<Place, Boolean>? { val left = ALL.filter { p -> tries.none { it.first == p } }; if (left.isEmpty()) return null
        val can = left.filter { p -> tries.all { (t, h) -> h == null || fits(p, t, h) } }; val pool = can.ifEmpty { left }
        // The middle of what is still possible tells most; where they begin is their own habit.
        return (if (tries.isEmpty()) pool[Math.floorMod((c.id + "·try").hashCode(), pool.size)] else pool[pool.size / 2]) to can.isEmpty() }
    /** Null while they are not looking. [all] may end with either side. */
    fun hunt(all: List<ChatMessage>, c: Character, safeword: String = ""): Hunt? { val turns = Embers.sitting(all); val at = turns.indexOfLast { it.role == "user" && (SEEK_DE in it.text || SEEK_EN in it.text) }; if (at < 0) return null
        var tries = listOf<Pair<Place, Heat?>>(next(c, emptyList())!!.first to null); var mock = false
        for (m in turns.drop(at + 1)) { if (m.role != "user") continue; if (app.velthar.ai.Prompts.signal(m.text, safeword) > 1) return null; if (tries.last().second == Heat.THERE) return null; val h = heard(m.text); mock = false; if (h == null) continue
            tries = tries.dropLast(1) + (tries.last().first to h); if (h != Heat.THERE) { val n = next(c, tries) ?: return null; mock = n.second; tries = tries + (n.first to null) } }
        return Hunt(tries, mock) }
    fun mine(c: Character) = ALL.firstOrNull { it.key == c.mineKnown }
    /** After an answer: what they know of the player's now. */
    fun learnedMine(c: Character, p: Profile, turns: List<ChatMessage>): String = if (!may(p, c)) c.mineKnown else hunt(turns, c, p.filters.safeword)?.takeIf { it.over }?.at?.key ?: c.mineKnown
    fun huntNote(turns: List<ChatMessage>, p: Profile, c: Character): String { if (!may(p, c) || turns.lastOrNull()?.role != "user") return ""; val n = c.name.callName(); val h = hunt(turns, c, p.filters.safeword)
        if (h == null) { val m = mine(c) ?: return ""; val s = Embers.sitting(turns); if (Embers.tender(s, p).let { it != Embers.At.NEARING && it != Embers.At.THERE } || touched(turns.last().text) != null || s.count { it.role == "assistant" } % 4 != 2) return ""
            return " | WAS $n WEISS: Der Spieler ist ${m.at} am empfindlichsten. $n nutzt das jetzt aus: ${USES[Math.floorMod((c.id + "·use").hashCode() + s.count { it.role == "assistant" } / 4 + s.first().time.let { it / 86_400_000L }.toInt(), USES.size)].replace("{N}", n).replace("{S}", m.at)} " }
        if (h.over) return " | GEFUNDEN: $n hat gerade die empfindlichste Stelle des Spielers gefunden: ${h.at.at}. Die Antwort BEGINNT damit, dass $n genau dort bleibt und es noch einmal tut, langsamer. Dann triumphiert $n auf die eigene Art, nennt die Stelle beim Namen und malt neckend aus, bei welcher Gelegenheit das wieder nützlich wird. Im letzten Satz fragt $n, ob der Spieler gleich noch mehr davon will. "
        val why = when { h.mock -> "Die Antworten des Spielers passen nicht zusammen, und $n wirft dem Spieler lachend Schummeln vor, droht mit einer lächerlichen Strafe und spielt erst recht weiter. "; h.last == null -> "JETZT IST ES UMGEKEHRT: Ab hier küsst $n, und der Spieler hält still und sagt danach „kalt“, „warm“ oder „heiß“. Gesucht wird die empfindlichste Stelle am SPIELER. $n nimmt die Herausforderung sofort an, und das ist der allererste Versuch. "; h.last == Heat.COLD -> "Der Spieler sagt „kalt“; $n nimmt es sportlich. "; h.last == Heat.WARM -> "Der Spieler sagt „warm“; $n wird aufmerksam. "; else -> "Der Spieler sagt „heiß“; $n weiß, dass es fast geschafft ist, und lässt sich Zeit. " }
        return " | $n SUCHT DIE STELLE DES SPIELERS: $why" + "Die Antwort BEGINNT mit dem nächsten Versuch: $n küsst den Spieler ${h.at.at}, nur dort. $n beobachtet dabei das Gesicht des Spielers und schließt mit einer kurzen Frage, ob es kalt, warm oder heiß war. " }

    private val KISS = Regex("küss|kuss|lippen|mund(?!winkel)|streif|\\bkiss|\\blips|\\bmouth(?! corner)|brush", RegexOption.IGNORE_CASE)
    /** Where they tried has to be on the page, or there is nothing to answer: four of fifteen answers left it out (measured 2026-12-30). [turns] end with the player's line. */
    fun shown(text: String, turns: List<ChatMessage>, p: Profile, c: Character): String { if (!may(p, c) || turns.lastOrNull()?.role != "user") return text; val h = hunt(turns, c, p.filters.safeword)?.takeIf { !it.over } ?: return text
        // Named is not enough: "at mine I begin with the crook of the arm" held out an arm instead of kissing one.
        return if (text.isBlank() || h.at.words.containsMatchIn(text) && KISS.containsMatchIn(text)) text else tr("*Ein Kuss, ${h.at.where}.*", "*A kiss, ${h.at.where}.*") + "\n\n" + text }

    /** Everything that counts in this one moment of an adventure, for the narrator; [turns] end with the player's line, [p] already through [Grown.cast]. */
    fun page(turns: List<ChatMessage>, p: Profile, c: Character): String = Agreed.noNote(turns, p, c, true).ifEmpty { Reign.note(turns, p, c, true) }.ifEmpty { Owe.note(turns, p, c, true) }.ifEmpty { Waltz.note(turns, p, c, true) }.ifEmpty { Tumble.note(turns, p, c, true) }.ifEmpty { Blind.note(turns, p, c, true) }.ifEmpty { Trace.note(turns, p, c, true) }.ifEmpty { Candor.note(turns, p, c, true) }.ifEmpty { Hold.note(turns, p, c, true) }.ifEmpty { pageOf(turns, p, c) }
    private fun pageOf(turns: List<ChatMessage>, p: Profile, c: Character): String = note(turns, p, c, true).ifEmpty { huntNote(turns, p, c) }.ifEmpty { Knows.note(turns, p, c.copy(tryst = null)) }.let { if (it.isEmpty()) "" else "$it Erzählt wird das wie jede andere Seite des Abenteuers, mit dem Ort und dem Wetter; was ${c.name.callName()} sagt, steht in Anführungszeichen. Niemand platzt herein. " }
    fun says(c: Character, turns: List<ChatMessage>, n: String = ""): String = tried(turns, n).takeLast(4).joinToString(" · ") { p -> heat(c, p).let { "${it.emoji} ${p.name}: ${it.word}" } }
}
