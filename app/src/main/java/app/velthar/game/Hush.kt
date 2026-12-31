package app.velthar.game

import app.velthar.data.*

/**
 * Something secret at the fire: a hand under the blanket, a folded note, a kiss while everybody looks at the sky, and the others sit right there.
 * How much they have noticed is counted here, not by a model, so that one can see it and play with it. Everything is read from what was said;
 * nothing is stored. Only for grown-ups close to each other, and whoever is meant may always brake.
 */
object Hush {
    const val CAUGHT = 5
    private const val EVENING = 3 * 3_600_000L
    /** [mark]: what a line is known by, whoever is meant and however much was added to it. */
    enum class Move(val risk: Int, private val de: String, private val en: String, private val lineDe: String, private val lineEn: String, private val markDe: String, private val markEn: String, val what: String) {
        HAND(1, "Hand unter der Decke", "Hand under the blanket", "*Unter der Decke suche ich die Hand von {N}. Oben sehe ich nur ins Feuer.*", "*Under the blanket I feel for {N}'s hand. Above it I only look at the fire.*", "Unter der Decke suche ich", "Under the blanket I feel for", "unter der Decke die Hand von {N} gesucht"),
        NOTE(1, "Zettel zustecken", "Slip a note", "*Ich schiebe {N} einen gefalteten Zettel unter den Becher. Darauf steht: Nachher, wenn die anderen schlafen?*", "*I slide a folded note under {N}'s cup. It says: Later, when the others are asleep?*", "einen gefalteten Zettel unter den Becher", "I slide a folded note under", "{N} einen Zettel zugesteckt, auf dem steht: Nachher, wenn die anderen schlafen?"),
        LOOK(2, "Zu langer Blick", "A look too long", "*Ich sehe {N} über das Feuer hinweg an, viel länger, als man jemanden ansieht, mit dem man nur befreundet ist.*", "*I look at {N} across the fire, much longer than one looks at somebody who is only a friend.*", "über das Feuer hinweg an, viel länger", "across the fire, much longer", "{N} über das Feuer hinweg viel zu lange angesehen"),
        EAR(2, "Ins Ohr flüstern", "Whisper in their ear", "*Ich beuge mich zu {N}, als ginge es um den Topf, und flüstere:* Ich denke seit einer Stunde an deinen Mund.", "*I lean over to {N} as if it were about the pot, and whisper:* I have been thinking of your mouth for an hour.", "als ginge es um den Topf, und flüstere", "as if it were about the pot, and whisper", "{N} ins Ohr geflüstert, seit einer Stunde an diesen Mund zu denken"),
        KISS(3, "Schneller Kuss", "A quick kiss", "*Alle sehen zum Himmel hinauf. Ich küsse {N} schnell auf den Mund und sitze wieder da, als wäre nichts gewesen.*", "*Everybody looks up at the sky. I kiss {N} quickly on the mouth and sit there again as if nothing had happened.*", "Alle sehen zum Himmel hinauf. Ich küsse", "Everybody looks up at the sky. I kiss", "{N} schnell auf den Mund geküsst, während alle zum Himmel hinaufsahen");
        val title get() = tr(de, en)
        fun line(n: String) = tr(lineDe, lineEn).replace("{N}", n)
        fun isIn(t: String) = markDe in t || markEn in t
    }
    /** What comes back, unseen by the rest: each dare gets its own. */
    private val BACK = mapOf(Move.HAND to "die Finger verschränken sich unter der Decke mit deinen, der Daumen streicht einmal über deinen Handrücken", Move.NOTE to "der Zettel wird gelesen, ohne den Kopf zu senken, verschwindet in der Kleidung, und dann kommt ein winziges Nicken",
        Move.LOOK to "der Blick wird gehalten, einen Atemzug zu lang, und ein Mundwinkel hebt sich", Move.EAR to "der Atem stockt, und ein Knie drückt sich unter der Decke fest an deins", Move.KISS to "die Zungenspitze fährt über die Lippen, wo eben noch deine waren, und die Hand krallt sich kurz in deinen Ärmel")
    enum class Reply(private val de: String, private val en: String, private val lineDe: String, private val lineEn: String, val note: String) {
        LAUGH("Lachen und zugeben", "Laugh and admit it", "*Ich lache und hebe beide Hände.* Gut, erwischt.", "*I laugh and raise both hands.* All right, you got us.", "Der Spieler gibt es lachend zu. {N} lacht mit oder vergräbt das Gesicht, je nach Wesen. Die anderen haben längst eine Meinung dazu: Einer verrät, seit wann er es schon ahnt, und woran"),
        DENY("Alles abstreiten", "Deny everything", "Was? *Ich zeige auf den Topf.* Ich wollte nur an die Suppe.", "What? *I point at the pot.* I was only after the soup.", "Der Spieler streitet es ab, mit einer erbärmlich schlechten Ausrede. Niemand glaubt es. {W} spielt todernst mit und macht die Ausrede dadurch noch schlimmer, {N} hilft dem Spieler und verplappert sich dabei"),
        OPEN("Jetzt erst recht", "Now more than ever", "*Ich zucke mit den Schultern, ziehe {N} zu mir und gebe noch einen Kuss, diesmal vor allen.*", "*I shrug, pull {N} close and give one more kiss, in front of everybody this time.*", "Der Spieler küsst {N} vor allen. {N} antwortet zuerst, mit einer Geste an den Spieler und einem Satz an die Runde. Jemand johlt, jemand sieht weg, und dann geht das Gespräch weiter, wärmer als vorher");
        val title get() = tr(de, en)
        fun line(n: String) = tr(lineDe, lineEn).replace("{N}", n)
        fun isIn(t: String, n: String) = lineDe.replace("{N}", n) in t || lineEn.replace("{N}", n) in t
    }
    private const val CALM_DE = "*Ich rücke ein Stück ab, strecke mich und sehe in die Runde.* Wer holt eigentlich das nächste Holz?"
    private const val CALM_EN = "*I move away a little, stretch and look around.* So who is getting the next load of wood?"
    fun calm() = tr(CALM_DE, CALM_EN)
    private fun isCalm(t: String) = "Ich rücke ein Stück ab, strecke mich" in t || "I move away a little, stretch" in t

    /** [seen] 0 to [CAUGHT]; [who] is in on it, [eyes] is the one who notices; [last] belongs to the newest line of the player. */
    data class State(val who: Character, val eyes: Character, val seen: Int = 0, val done: Set<Move> = emptySet(), val caught: Boolean = false, val answered: Boolean = false, val last: Any? = null, val without: Set<Move> = emptySet()) {
        /** The boldest of it went unseen: now the two of them may leave. */
        val won get() = Move.KISS in done && !caught
        /** Somebody suspects something: not once the boldest of it went well, whatever the bar says. */
        val wary get() = !caught && !won && seen >= 3
        val on get() = done.isNotEmpty()
    }
    private fun call(c: Character) = c.name.callName()
    private fun folk(who: List<Character>) = who.filter { it.kindOf != Kind.PET && !it.dead && !it.isPlayer }
    private fun near(p: Profile, all: List<Character>) = folk(all).filter { Grown.cast(p, all).filters.romance >= 2 && Tryst.may(p, it) && "fast ertappt werden" !in Embers.never(p.filters, it) }   // whoever never wants to be nearly caught isn't asked to risk it
    private fun begun(c: Character, eyes: Character, p: Profile) = State(c, eyes, without = if ("Flüstern" in Embers.never(p.filters, c)) setOf(Move.EAR) else emptySet())
    private fun eyes(c: Character, all: List<Character>, turns: List<ChatMessage>) = folk(all).filter { it.id != c.id }.let { l -> if (l.isEmpty()) null else l[Math.floorMod((turns.firstOrNull()?.time ?: 0L).hashCode(), l.size)] }
    /** Only what was said this evening counts. */
    private fun evening(turns: List<ChatMessage>): List<ChatMessage> { var i = turns.lastIndex; while (i > 0 && turns[i].time - turns[i - 1].time < EVENING) i--; return turns.drop(maxOf(i, 0)) }

    /** Null: nothing of the kind here. Before the first move it says with whom it could begin. [p]: the player's own profile, not yet cast. */
    fun state(turns: List<ChatMessage>, p: Profile, all: List<Character>): State? {
        val near = near(p, all); if (near.isEmpty() || folk(all).size < 2) return null; val now = evening(turns); var s: State? = null
        for (m in now) { if (m.role != "user") continue; val t = m.text; if (app.velthar.ai.Prompts.signal(t, p.filters.safeword) > 0) { s = null; continue }; val k = Move.entries.firstOrNull { it.isIn(t) }; val c = if (k == null) null else near.firstOrNull { call(it) in t }; val o = s
            if (o?.caught == true) { if (!o.answered) s = o.copy(answered = true, last = Reply.entries.firstOrNull { it.isIn(t, call(o.who)) }) else s = o.copy(last = null); continue }
            if (k != null && c != null) { val b = if (o == null || o.who.id != c.id) begun(c, eyes(c, all, now) ?: return null, p) else o; val n = minOf(CAUGHT, b.seen + k.risk); s = b.copy(seen = n, done = b.done + k, caught = n >= CAUGHT, last = k) }
            else if (o != null) s = o.copy(seen = maxOf(0, o.seen - if (isCalm(t)) 2 else 1), last = if (isCalm(t)) CALM_DE else null) }
        s?.let { return it }; if (now.any { it.role == "user" && app.velthar.ai.Prompts.signal(it.text, p.filters.safeword) > 0 }) return null
        if (now.count { it.role == "user" } < 2) return null
        val c = now.lastOrNull { m -> m.role == "assistant" && near.any { it.name == m.speaker } }?.let { m -> near.first { it.name == m.speaker } } ?: near.maxByOrNull { it.affection }!!
        return begun(c, eyes(c, all, now) ?: return null, p)
    }
    /** What can still be tried; the kiss comes last, when there has been something before it. */
    fun moves(s: State): List<Move> = if (s.caught || s.won) emptyList() else Move.entries.filter { it !in s.done && it !in s.without && (it != Move.KISS || s.done.size >= 2) }
    fun says(s: State): String { val n = call(s.who); val w = call(s.eyes); return when { s.caught -> tr("😳 $w hat euch erwischt!", "😳 $w caught you two!"); s.won -> tr("🤫 Niemand hat etwas gemerkt. $n sieht zum Waldrand.", "🤫 Nobody noticed a thing. $n glances at the edge of the wood.")
        s.seen == 0 -> tr("🤫 Heimlich mit $n. Niemand merkt etwas.", "🤫 In secret with $n. Nobody notices."); s.seen <= 2 -> tr("🤫 Heimlich mit $n. $w sieht kurz her.", "🤫 In secret with $n. $w glances over."); else -> tr("👀 $w ahnt etwas. Tu lieber harmlos.", "👀 $w suspects something. Better look innocent.") } }

    /** A line that only one of them was meant to notice. */
    fun secret(t: String) = Move.entries.any { it.isIn(t) }
    fun knows(c: Character, turns: List<ChatMessage>, p: Profile, all: List<Character>) = state(turns, Grown.cast(p, all), all)?.let { it.on && (it.caught || c.id == it.who.id) } == true
    /** Later, under four eyes, what [c] knows of it: everything, a suspicion, or nothing. */
    fun later(c: Character, turns: List<ChatMessage>, p: Profile, all: List<Character>): String { val s = state(turns, Grown.cast(p, all), all)?.takeIf { it.on } ?: return ""; val n = call(s.who); val w = call(s.eyes); val me = call(c)
        return when { c.id == s.who.id -> " EUER GEHEIMNIS VON DORT: Der Spieler hat heimlich ${Move.entries.filter { it in s.done }.joinToString("; ") { it.what.replace("{N}", n) }}. " + (if (s.caught) "$w hat euch am Ende erwischt" else if (s.wary) "$w hat etwas geahnt, aber nichts gesehen" else "Das hat geklappt: $w ist völlig ahnungslos und dachte die ganze Zeit nur ans Essen. Fragt der Spieler, ob jemand etwas gemerkt hat, sagt $me sinngemäß: kein bisschen, und ist diebisch stolz darauf, wie gut ihr beide gelogen habt") + ". $me denkt gern daran. Kommt die Rede auf den Abend, verrät $me ein Detail, das am Feuer niemand sehen durfte: was sich dabei im Bauch getan hat oder wie knapp es war."
            s.caught && c.id == s.eyes.id -> " ERWISCHT: $me hat dort mit eigenen Augen gesehen: Der Spieler hat heimlich ${s.done.last().what.replace("{N}", n)}. $me zieht den Spieler freundlich damit auf und nennt dabei $n beim Namen und das, was wirklich zu sehen war; um Essen und Holz geht es dabei nicht."
            s.caught -> " Dort kam heraus, dass zwischen dem Spieler und $n etwas läuft; $me hat eine Meinung dazu."
            s.wary && c.id == s.eyes.id -> " $me ist dort aufgefallen, dass zwischen dem Spieler und $n etwas in der Luft lag, weiß aber nichts Genaues, und klopft vielleicht neugierig auf den Busch."
            else -> "" } }

    private val NOTICED = Regex("gemerkt|bemerkt|mitbekommen|mitgekriegt|gesehen|geahnt|ahnen|notice|saw us|seen us|suspect|know about us", RegexOption.IGNORE_CASE)
    private val GRIN = Regex("grins|lachst|schaust du|guckst du|grin|smirk|laughing|looking at me", RegexOption.IGNORE_CASE)
    /** Under four eyes, in the one moment where it counts: just slipped away, asked whether anybody noticed, or face to face with the one who did. Buried in what they remember it was turned round ("they noticed everything", three of three, 2026-12-30). [turns] end with the player's line. */
    fun alone(turns: List<ChatMessage>, p: Profile, c: Character): String { val l = turns.lastOrNull()?.takeIf { it.role == "user" } ?: return ""
        val g = p.groups.filter { c.id in it.memberIds && it.messages.isNotEmpty() && l.time - it.messages.last().time in 0..36 * 3_600_000L }.maxByOrNull { it.messages.last().time } ?: return ""; val all = p.characters.filter { it.id in g.memberIds }; val s = state(g.messages, Grown.cast(p, all), all)?.takeIf { it.on } ?: return ""
        val me = call(c); val n = call(s.who); val w = call(s.eyes); val what = s.done.last().what.replace("{N}", n)
        if (c.id == s.who.id && !s.caught && !s.wary) return when { "vom Feuer weg, bis man die anderen" in l.text || "away from the fire until the others" in l.text -> " | UNBEMERKT DAVONGEKOMMEN: Der Streich ist gelungen, $w sitzt ahnungslos am Feuer und redet weiter. Die Antwort BEGINNT mit dem Triumph darüber: $me muss ein Lachen ersticken, horcht zurück, und niemand ruft nach euch. Dann erwidert $me den Kuss und gesteht, was am Feuer beim Stillsitzen am schwersten war. "
            NOTICED.containsMatchIn(l.text) -> " | KEINER HAT ETWAS GEMERKT, das steht fest: Die Antwort BEGINNT mit einem vergnügten, sicheren Nein. Als Beweis nennt $me etwas völlig Ahnungsloses, das $w genau in dem Moment gesagt oder getan hat, als es am knappsten war (der Spieler hatte $what). $me ist stolz auf euch beide. "
            else -> "" }
        if (c.id == s.eyes.id && s.caught) { val first = turns.count { it.role == "user" && it.time > g.messages.last().time } == 1
            if (first || GRIN.containsMatchIn(l.text) || NOTICED.containsMatchIn(l.text)) return " | $me HAT EUCH ERWISCHT und kommt jetzt darauf: Der Spieler hatte am Feuer heimlich $what. $me spricht genau das mit eigenen Worten aus, nennt $n beim Namen und neckt den Spieler damit, gutmütig und ohne Eifersucht. " }
        return "" }

    /** For the round's next answer; empty unless the player's newest line is part of it. */
    fun note(turns: List<ChatMessage>, p: Profile, all: List<Character>): String { val s = state(turns, p, all) ?: return ""; val l = s.last ?: return ""; val n = call(s.who); val w = call(s.eyes)
        val t = when (l) {
            is Move -> "HEIMLICH AM FEUER: Der Spieler hat gerade ${l.what}. " + (if (s.caught) "$w hat es genau gesehen und sagt es laut in die Runde, amüsiert und auf eigene Art; damit beginnt die Antwort. Dann $n: ertappt, so wie es zum Wesen passt, mit einer kleinen Geste an den Spieler. Die anderen dürfen johlen, stöhnen oder eine Wette einlösen. Niemand ist verletzt, alle mögen die beiden"
                else "Die Antwort BEGINNT mit $n, und zwar mit einer Geste in *Sternchen*: ${BACK.getValue(l)}. Das ist die heimliche Antwort an den Spieler, nur der Spieler bekommt sie mit, und $n verrät sie mit keinem Wort. Danach sagt $n laut etwas Harmloses über etwas ganz anderes, und die Stimme ist nicht ganz so ruhig wie sonst. " + (if (s.seen >= 3) "$w ahnt etwas, weiß aber nicht was, und stellt eine unschuldige Frage, bei der man ins Schwitzen kommt" else "Die anderen sind mit ihrem eigenen Thema beschäftigt und reden darüber weiter")) + ". Mag $n es gerade nicht, zeigt $n das ebenso leise, und es ist gut"
            is Reply -> "ERWISCHT: $w hat den Spieler und $n vorhin erwischt. ${l.note}. Kein Vorwurf, keine Moral, es ist ein guter Abend"
            else -> "HEIMLICH AM FEUER: Zwischen dem Spieler und $n läuft etwas, das die anderen nicht wissen; gerade lenkt der Spieler ab. Jemand geht auf die Frage ein. $n spielt mit, ein bisschen zu gut" }
        return " | " + t.replace("{N}", n).replace("{W}", w) + ". " }
}
