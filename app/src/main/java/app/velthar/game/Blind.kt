package app.velthar.game

import app.velthar.data.*

/**
 * Eyes shut: one closes their eyes and guesses what the other one is touching them with. The phone picks the thing and shows on the screen what it
 * feels like; the model is only told the feeling, never the thing, so that it cannot give it away. Then it is the other way round.
 */
object Blind {
    /** [with]: "mit einer Feder"; [feel]: for whoever has their eyes shut; [more]: the help after a wrong guess; [like]: what it is mistaken for.
     *  [strands], [wide], [shake], [drops]: how it is drawn. [beat]: milliseconds between two ticks of the phone. */
    class Thing(val icon: String, val de: String, val en: String, val withDe: String, val withEn: String, val feelDe: String, val feelEn: String, val moreDe: String, val moreEn: String, val like: Int, val strands: Int, val wide: Float, val shake: Float, val drops: Boolean, val beat: Int) {
        val name get() = tr(de, en); val with get() = tr(withDe, withEn); val feel get() = tr(feelDe, feelEn); val more get() = tr(moreDe, moreEn) }
    val THINGS = listOf(
        Thing("🕊️", "Feder", "feather", "mit einer Feder", "with a feather", "Kaum da, federleicht, und es kitzelt noch, wenn es längst vorbei ist", "Hardly there, and it still tickles when it is long gone", "Es wiegt gar nichts", "It weighs nothing at all", 2, 7, 1.2f, 0.5f, false, 190),
        Thing("💍", "Ring", "ring", "mit einem Ring", "with a ring", "Kühl, glatt und hart, eine schmale Linie, die langsam warm wird", "Cool, smooth and hard, a narrow line that slowly grows warm", "Es ist rund und aus Metall", "It is round and made of metal", 5, 1, 3f, 0f, false, 90),
        Thing("🖌️", "Pinsel", "paintbrush", "mit einem Pinsel", "with a paintbrush", "Viele weiche Spitzen auf einmal, die sich an der Haut auffächern", "Many soft tips at once, fanning out against the skin", "Man könnte damit malen", "One could paint with it", 0, 12, 1.4f, 0.15f, false, 60),
        Thing("🧣", "Seidentuch", "silk scarf", "mit einem Seidentuch", "with a silk scarf", "Breit, kühl und fließend, es rutscht von selbst weiter", "Wide, cool and flowing, it slides on by itself", "Es ist aus Stoff", "It is made of cloth", 6, 1, 30f, 0.1f, false, 260),
        Thing("🧊", "Eiswürfel", "ice cube", "mit einem Eiswürfel", "with an ice cube", "So kalt, dass es fast brennt, und dahinter bleibt eine nasse Spur", "So cold that it almost burns, and it leaves a wet trail", "Es wird die ganze Zeit kleiner", "It is getting smaller all the time", 5, 1, 13f, 0f, true, 45),
        Thing("🥄", "Löffel", "spoon", "mit einem Löffel", "with a spoon", "Kühl und gewölbt, ein glatter Fleck, der mal breiter und mal schmaler wird", "Cool and curved, a smooth patch, wider here and narrower there", "Es gehört eigentlich in die Küche", "It really belongs in the kitchen", 1, 1, 17f, 0.05f, false, 130),
        Thing("👄", "Lippen", "lips", "mit den Lippen", "with my lips", "Warm und weich, es bleibt immer wieder einen Atemzug lang liegen", "Warm and soft, it stops again and again for the length of a breath", "Es ist lebendig", "It is alive", 7, 1, 20f, 0f, true, 320),
        Thing("👃", "Nasenspitze", "tip of the nose", "mit der Nasenspitze", "with the tip of my nose", "Klein, rund und ein bisschen kühl, und daneben streift warme Luft die Haut", "Small, round and a little cool, and beside it warm air brushes the skin", "Es atmet", "It breathes", 6, 1, 9f, 0.2f, false, 150),
        Thing("🌿", "Rosmarinzweig", "sprig of rosemary", "mit einem Rosmarinzweig", "with a sprig of rosemary", "Lauter kleine Nadeln, die nicht stechen, sondern kratzen, und es duftet", "A lot of little needles that scratch instead of prick, and it smells good", "Es ist einmal gewachsen", "It once grew somewhere", 2, 9, 1.6f, 1f, false, 35),
        Thing("🍓", "Erdbeere", "strawberry", "mit einer Erdbeere", "with a strawberry", "Kühl und ein wenig rau, lauter winzige Pünktchen, und es riecht süß", "Cool and a little rough, full of tiny dots, and it smells sweet", "Man kann es danach essen", "One can eat it afterwards", 5, 3, 3.5f, 0.35f, true, 75),
        // Only ever added at the end: what was played is remembered by its number.
        Thing("🌹", "Rosenblüte", "rose petal", "mit einer Rosenblüte", "with a rose petal", "Weich wie ein Augenlid, kühl und kaum schwerer als Luft, und es duftet", "Soft as an eyelid, cool and barely heavier than air, and it smells sweet", "Es hat einmal Dornen gehabt", "It used to have thorns", 3, 2, 12f, 0.15f, false, 230),
        Thing("🧤", "Lederhandschuh", "leather glove", "mit einem Lederhandschuh", "with a leather glove", "Glatt und fest, mit einer Naht darin, und darunter bewegt sich etwas Warmes", "Smooth and firm, with a seam in it, and something warm moves underneath", "Es gehört zu einem Paar", "It is one of a pair", 6, 4, 7f, 0.05f, false, 280),
        Thing("🐚", "Muschel", "seashell", "mit einer Muschel", "with a seashell", "Hart und kühl, mit lauter feinen Rillen, die nacheinander über die Haut laufen", "Hard and cool, with fine ridges that run across the skin one after another", "Es hat einmal im Meer gelegen", "It once lay in the sea", 5, 5, 2.5f, 0.1f, false, 55),
        Thing("🧶", "Wollfaden", "strand of wool", "mit einem Wollfaden", "with a strand of wool", "Eine einzige dünne, flauschige Linie, die sich schlängelt und ein wenig juckt", "One thin, fluffy line that winds about and itches a little", "Man könnte damit stricken", "One could knit with it", 0, 1, 2.2f, 0.8f, false, 170))
    private const val SHUT_DE = "schließe die Augen und halte"; private const val SHUT_EN = "close my eyes and hold out my forearm"
    private const val FEEL_DE = "Ich halte die Augen geschlossen und spüre nach."; private const val FEEL_EN = "I keep my eyes shut and feel for it."
    private const val TOUCH_DE = "am Unterarm, und zwar"; private const val TOUCH_EN = "on the forearm, and I do it"
    fun start() = tr("*Ich $SHUT_DE dir meinen Unterarm hin.* Womit berührst du mich? Ich rate.", "*I $SHUT_EN to you.* What are you touching me with? I'll guess.")
    private fun a(t: Thing) = if (Lang.en) (when (t.icon) { "👄" -> "Your lips"; "👃" -> "The tip of your nose"; "🧊" -> "An ice cube"; else -> "A " + t.en }) else (when (t.icon) { "👄" -> "Deine Lippen"; "👃" -> "Deine Nasenspitze"; "🕊️", "🍓", "🌹", "🐚" -> "Eine " + t.de; else -> "Ein " + t.de })
    fun guess(t: Thing) = tr("*$FEEL_DE* ${a(t)}?", "*$FEEL_EN* ${a(t)}?")
    fun touch(t: Thing) = tr("*Ich lege dir eine Hand über die Augen und berühre dich $TOUCH_DE ${t.withDe}.* Womit war das?", "*I put a hand over your eyes and touch you $TOUCH_EN ${t.withEn}.* What was that?")
    private fun begins(t: String) = SHUT_DE in t && "Unterarm hin" in t || SHUT_EN in t
    private fun felt(t: String) = FEEL_DE in t || FEEL_EN in t
    private fun touched(t: String) = TOUCH_DE in t || TOUCH_EN in t
    /** Any line of this game: while it goes on, the two of them are close. */
    fun part(t: String) = begins(t) || felt(t) || touched(t) || wished(t)
    // Right at the first guess: one wish. [does]: what they do about it, so that it is granted and not talked about.
    class Wish(val de: String, val en: String, val askDe: String, val askEn: String, val doesDe: String, /** in the language of the game, because it gets taken over word for word */ val doesEn: String, /** how it is told later */ val wasDe: String, val wasEn: String) { val name get() = tr(de, en); val does get() = tr(doesDe, doesEn); val ask get() = tr("$WISH_DE $askDe", "$WISH_EN $askEn") }
    private const val WISH_DE = "Gleich beim ersten Mal, also habe ich einen Wunsch frei:"; private const val WISH_EN = "Right the first time, so I get a wish:"
    val WISHES = listOf(
        Wish("Dasselbe am Hals", "The same on my neck", "Noch einmal dasselbe, aber am Hals.", "The same thing again, but on my neck.", "{N} streicht {W} noch einmal über die Haut des Spielers, diesmal unendlich langsam vom Ohr den Hals hinunter, und beobachtet dabei genau, was es mit dem Spieler macht", "{N} draws it over your skin once more, endlessly slow this time, from your ear down your neck, and watches closely what it does to you", "dasselbe noch einmal am Hals", "the same thing again on your neck"),
        Wish("Wohin du willst", "Wherever you like", "Küss mich dort, wo du es am liebsten tust.", "Kiss me where you like it best.", "{N} überlegt einen Atemzug lang, küsst den Spieler dann {P} und sagt danach leise: „{R}“", "{N} thinks for a breath, then kisses you {P} and says quietly afterwards: “{R}”", "einen Kuss, wohin {N} wollte", "a kiss wherever {N} liked"),
        Wish("Was hast du gedacht?", "What did you think?", "Sag mir, was du gedacht hast, während ich nichts sehen konnte.", "Tell me what you were thinking while I couldn't see.", "{N} rückt näher, sucht kurz nach Worten und sagt leise: „{T}“ Dann sieht {N} weg", "{N} moves closer, searches for words for a moment and says quietly: “{T}” Then {N} looks away", "den Gedanken, den {N} dabei hatte", "what {N} was thinking"))
    /** Where they kiss when it is up to them, and why there. A place left open is a kiss that never comes. */
    private val PLACES = listOf(("auf die Innenseite des Handgelenks" to "on the inside of your wrist") to ("Weil ich hier merke, wie schnell dein Herz geht." to "Because here I can tell how fast your heart is going."),
        ("auf den Mundwinkel" to "on the corner of your mouth") to ("Weil du hier zuerst lächelst, noch bevor du es selbst weißt." to "Because this is where you smile first, before you know it yourself."),
        ("dicht hinter das Ohr" to "just behind your ear") to ("Weil ich dir von hier aus gleich noch etwas zuflüstern kann." to "Because from here I can whisper something to you right after."),
        ("auf die geschlossenen Augenlider" to "on your closed eyelids") to ("Weil du sie für mich zugemacht hast." to "Because you shut them for me."))
    /** True of anyone who has just sat there with their eyes shut; a whole sentence, because an instruction to think of one gets read aloud. */
    private val THOUGHTS = listOf("Ich hab gedacht, dass du nie so still hältst wie gerade eben." to "I was thinking that you never hold as still as you just did.",
        "Ich hab gedacht, dass ich dich endlich einmal ansehen kann, ohne dass du mich dabei erwischst." to "I was thinking that for once I get to look at you without you catching me at it.",
        "Ich hab gedacht, dass du mir einfach so deinen Arm gibst, und dass ich nicht weiß, womit ich das verdient habe." to "I was thinking that you just hand me your arm like that, and that I don't know what I did to deserve it.",
        "Ich hab gedacht, dass du mit geschlossenen Augen lächelst und es selbst nicht merkst." to "I was thinking that you smile with your eyes shut and don't even notice.",
        "Ich hab gedacht, dass du ruhig noch ein paar Mal danebenliegen könntest, dann müsste ich nicht aufhören." to "I was thinking that you could have guessed wrong a few more times, so I wouldn't have to stop.")
    private fun wished(t: String) = WISH_DE in t || WISH_EN in t
    fun wishes(s: State) = if (s.at == At.SOLVED && s.wrong.isEmpty() && s.fresh) WISHES else emptyList()
    private val NAMES = THINGS.map { x -> Regex("(?<!\\p{L})(?:" + (when (x.icon) { "👃" -> listOf("Nase\\p{L}*", "nose"); "👄" -> listOf("Lippen?", "Mund", "lips?", "mouth"); "🧊" -> listOf("Eis\\p{L}*", "ice\\p{L}*"); "🧣" -> listOf("Seide\\p{L}*", "Tuch", "silk", "scarf"); "🌿" -> listOf("Rosmarin\\p{L}*", "Zweig\\p{L}*", "rosemary", "sprig"); "🌹" -> listOf("Rosen?", "Rosenbl\\p{L}*", "Blüten\\p{L}*", "Blüte", "roses?", "petals?"); "🧤" -> listOf("Leder\\p{L}*", "Handschuh\\p{L}*", "gloves?", "leather"); "🐚" -> listOf("Muschel\\p{L}*", "(?:sea)?shells?"); "🧶" -> listOf("Woll\\p{L}*", "Faden", "wool\\p{L}*", "yarn", "thread"); "🖌️" -> listOf("Pinsel\\p{L}*", "\\p{L}*brush"); else -> listOf(x.de + "n?", x.en + "s?") }).joinToString("|") + ")(?!\\p{L})", RegexOption.IGNORE_CASE) }
    private fun named(t: String): Int = NAMES.indexOfFirst { it.containsMatchIn(t) }
    /** Typed instead of tapped: "Is it a feather?", or two words. "Wait, your lips are cold" is no guess. */
    private fun typed(t: String): Int { val l = t.replace(Regex("\\*[^*]*\\*"), " ").trim(); return if ('?' !in l && l.split(Regex("\\s+")).size > 3) -1 else named(l) }
    /** Mixed once more: for a small [l] the plain hash is little more than a sum of the digits. */
    private fun pick(l: Int, vararg k: Any) = Math.floorMod(((k.joinToString("·") + "·blind").hashCode() * -1640531527) ushr 9, l)

    /** FEEL: the player guesses; SOLVED: right; TOLD: wrong twice, the eyes are open again. READ: they guess the player's thing; MISREAD: something else. */
    enum class At { FEEL, SOLVED, TOLD, READ, MISREAD, /** the wish for a first right guess; State.said says which */ WISH }
    /** [wrong]: the player's guesses so far; [said]: the newest wrong one, or theirs. [fresh]: the newest line of the player is part of it. */
    class State(val at: At, val i: Int, val wrong: List<Int>, val said: Int, val fresh: Boolean, val key: Int, val since: Long) { val thing get() = THINGS[i] }
    fun state(all: List<ChatMessage>, c: Character, safeword: String = ""): State? { val turns = Embers.sitting(all).filter { it.role == "user" }; val since = turns.firstOrNull()?.time ?: return null; var s: State? = null; var idle = 0; var rounds = 0; var missed: Boolean? = null; val order = THINGS.indices.sortedBy { pick(1000, c.id, since, it) }
        for (m in turns) { val t = m.text; if (app.velthar.ai.Prompts.signal(t, safeword) > 1 || Hold.part(t) || Candor.part(t) || Tumble.part(t) || Waltz.part(t) || Trace.part(t)) { s = null; continue }; val o = s
            val g = if (o?.at != At.FEEL) -1 else if (felt(t)) named(t.substringAfter(if (FEEL_DE in t) FEEL_DE else FEEL_EN)) else typed(t)
            when { begins(t) -> { idle = 0; s = State(At.FEEL, order[rounds++ % order.size], emptyList(), -1, true, rounds, since) }
                touched(t) -> { idle = 0; val x = named(t.substringAfter(if (TOUCH_DE in t) TOUCH_DE else TOUCH_EN)); if (x >= 0) missed = missed?.not() ?: (pick(2, c.id, x, since) == 0); s = if (x < 0) null else if (missed == false) State(At.READ, x, emptyList(), x, true, rounds, since) else State(At.MISREAD, x, emptyList(), THINGS[x].like, true, rounds, since) }
                o != null && wished(t) -> { idle = 0; val w = WISHES.indexOfFirst { it.askDe in t || it.askEn in t }; s = if (w < 0 || wishes(o).isEmpty()) null else State(At.WISH, o.i, emptyList(), w, true, o.key, since) }
                o != null && g >= 0 -> { idle = 0; s = if (g == o.i) State(At.SOLVED, o.i, o.wrong, g, true, o.key, since) else State(if (o.wrong.isEmpty()) At.FEEL else At.TOLD, o.i, o.wrong + g, g, true, o.key, since) }
                o != null -> { idle++; s = if (idle > 2 || o.at != At.FEEL) null else State(o.at, o.i, o.wrong, -1, false, o.key, since) } } }
        return s }
    /** Four things to choose from, always the one it is easily mistaken for among them, without the ones already tried. */
    fun choices(s: State, c: Character): List<Thing> { val i = pick(THINGS.size, c.id, s.i); val rest = (THINGS.indices.drop(i) + THINGS.indices.take(i)).filter { it != s.i && it != s.thing.like }; return (rest.take(2) + s.thing.like + s.i).sorted().filter { it !in s.wrong }.map { THINGS[it] } }
    /** "when TAB >which": what was guessed right, by the player (>) or by them (<), and the wish that was granted (*). [turns] end with their answer. */
    fun kept(c: Character, p: Profile, turns: List<ChatMessage>): List<String> { if (!Spot.may(p, c)) return c.blind; val s = state(turns, c, p.filters.safeword)?.takeIf { it.fresh } ?: return c.blind
        val k = when (s.at) { At.SOLVED -> ">${s.i}"; At.READ -> "<${s.i}"; At.WISH -> return (c.blind.filterNot { it == "${s.since}\t*${s.said}" } + "${s.since}\t*${s.said}").takeLast(24); else -> return c.blind }; return (c.blind.filterNot { it.substringAfter('\t') == k } + "${s.since}\t$k").takeLast(24) }
    private fun known(c: Character, side: Char) = c.blind.map { it.substringAfter('\t') }.filter { it.startsWith(side) }.mapNotNull { it.drop(1).toIntOrNull()?.let(THINGS::getOrNull) }
    fun players(c: Character) = known(c, '>'); fun theirs(c: Character) = known(c, '<')
    fun granted(c: Character) = c.blind.map { it.substringAfter('\t') }.filter { it.startsWith("*") }.mapNotNull { it.drop(1).toIntOrNull()?.let(WISHES::getOrNull) }
    /** What belongs to them and can't be held behind a back. */
    private val SELF = setOf("👄", "👃"); fun held(t: Thing) = t.icon !in SELF
    private val PATH = listOf("von der Handfläche hinauf bis in die Ellenbeuge", "in Schlangenlinien über den ganzen Unterarm", "über die Innenseite des Handgelenks, hin und wieder zurück", "erst den Unterarm hinauf und dann, ganz ohne Vorwarnung, einmal seitlich am Hals")

    // ---- On some evenings they propose it themselves. ----
    private const val OFFER_DE = "Augen zu. Vertraust du mir"; private const val OFFER_EN = "Eyes shut. Do you trust me"
    fun offers(turns: List<ChatMessage>, p: Profile, c: Character, today: Long, n: String = "") = Hold.day(c, today) == 5 && Candor.free(turns, p, c, n)
    fun offered(t: String) = t.contains(OFFER_DE, true) || t.contains(OFFER_EN, true)
    fun offerNote(c: Character, book: Boolean = false) = c.name.callName().let { n -> " | $n SCHLÄGT EIN SPIEL VOR: Die Antwort BEGINNT damit, dass $n den Kuss unterbricht, die freie Hand hinter dem Rücken versteckt, ohne zu sagen, was darin ist, und dem Spieler sanft mit zwei Fingern über die Augenlider streicht. Dann kommt, leise und mit einem Lächeln, das man hört: „${tr(OFFER_DE, OFFER_EN)}?“ Mit diesen Worten von $n endet die Antwort. " + (if (book) "Erzählt wird das wie jede andere Seite des Abenteuers; der Satz steht in Anführungszeichen. Eine der drei Möglichkeiten für den Spieler nimmt den Vorschlag an. " else "") }
    fun offer(text: String, n: String = "") = if (text.isBlank() || offered(text)) text else text.trimEnd() + "\n\n" + (if (n.isEmpty()) tr("$OFFER_DE?", "$OFFER_EN?") else tr("„$OFFER_DE?“, fragt $n.", "“$OFFER_EN?” asks $n."))
    fun replies() = listOf(tr("Ja. Augen zu", "Yes. Eyes shut") to start(), tr("Lieber ansehen", "I'd rather look") to tr("*Ich schüttle den Kopf und küsse dich.* Heute will ich dich ansehen.", "*I shake my head and kiss you.* Tonight I want to look at you."))

    fun note(turns: List<ChatMessage>, p: Profile, c: Character, book: Boolean = false): String { if (!Spot.may(p, c) || turns.lastOrNull()?.role != "user") return ""; val n = c.name.callName(); val s = state(turns, c, p.filters.safeword)?.takeIf { it.fresh } ?: return ""; val t = s.thing
        fun x(i: Int) = THINGS[i].name // said aloud, so in the language of the game
        val hush = " ${if (t.icon in SELF) "$n beugt sich dafür tief über den Arm des Spielers und hält die Hände auf dem Rücken; in den Händen ist nichts, und von einem Gegenstand ist nirgends die Rede." else "$n hat es hinter dem Rücken hervorgeholt und hält es so, dass nur $n es sehen kann."} In der ganzen Antwort heißt es nur »es« oder »etwas«, auch beim Erzählen; ein Name dafür fällt erst, wenn der Spieler geraten hat. $n sagt nur, dass der Spieler die Augen zulassen und raten soll. Erzählt wird immer nur »es«. "
        return " | AUGEN ZU, WOMIT IST DAS?: " + when (s.at) {
            At.FEEL -> if (s.said < 0) "Der SPIELER hat die Augen geschlossen und hält $n den Unterarm hin. Die Antwort BEGINNT damit, dass $n etwas über die Haut des Spielers zieht, ${PATH[pick(PATH.size, c.id, s.i, s.key)]}. Für den Spieler fühlt es sich so an: ${t.feelDe}. Das wird beschrieben, in eigenen Worten.$hush"
                else "Der Spieler rät »${x(s.said)}«, und das ist FALSCH. Die Antwort BEGINNT mit einem leisen, sehr zufriedenen Nein von $n. Dann zieht $n es noch einmal über die Haut des Spielers, viel langsamer als vorher: ${t.feelDe}. Ein einziger Hinweis: ${t.moreDe}. Mehr verrät $n nicht. In der ganzen Antwort heißt es weiter nur »es« oder »etwas«, auch beim Erzählen. "
            At.SOLVED -> "Der Spieler rät »${t.name}«, und das ist RICHTIG. Die Antwort BEGINNT damit, dass $n ${if (s.wrong.isEmpty()) "kurz beleidigt ist, weil es so schnell ging" else "widerwillig zugibt, dass der Spieler jetzt doch darauf gekommen ist"}. Dann sagt $n: „${tr("Augen auf.", "Open your eyes.")}“ ${if (held(t)) "Der Spieler sieht jetzt, womit $n ihn berührt hat: ${t.withDe}." else "Berührt hat ihn $n wirklich nur ${t.withDe}; einen Gegenstand gab es nie."} Danach bekommt der Spieler von $n einen Kuss auf genau die Stelle an Arm oder Hals, über die $n zuletzt gestrichen hat. " + (if (s.wrong.isEmpty()) "Danach gibt $n zu, dass der Spieler sich damit einen Wunsch verdient hat, und wartet gespannt, welchen. " else "")
            At.WISH -> "Der Spieler hat es auf Anhieb erraten (es war: ${t.name}) und löst jetzt seinen Wunsch ein. $n erfüllt ihn sofort und gern. Die Antwort BEGINNT mit genau dieser Handlung: ${WISHES[s.said].does.replace("{N}", n).replace("{W}", t.withDe).let { d -> val (at, why) = PLACES[pick(PLACES.size, c.id, s.i, s.since)]; d.replace("{P}", tr(at.first, at.second)).replace("{R}", tr(why.first, why.second)) }.replace("{T}", THOUGHTS[pick(THOUGHTS.size, c.id, s.i, s.since)].let { (de, en) -> tr(de, en) })}. " + (if (s.said == 2) "Nach einer Pause sagt $n noch: „${tr("Das wollte ich dir eigentlich gar nicht erzählen.", "I didn't actually mean to tell you that.")}“ " else "")
            At.TOLD -> "Der Spieler rät »${x(s.said)}«, wieder daneben. Die Antwort BEGINNT damit, dass $n lacht und dem Spieler sagt, er soll die Augen aufmachen. Jetzt sieht er es: Berührt hat ihn $n ${t.withDe}. $n sagt, woran man es hätte merken können, und fordert zum Trost einen Kuss. "
            At.READ -> "Der SPIELER hält $n die Augen zu und berührt $n ${t.withDe} am Unterarm. Die Antwort BEGINNT damit, was das mit $n macht: Gänsehaut, ein Zucken, ein angehaltener Atem. $n braucht einen Moment und sagt dann das Richtige: »${t.name}«. $n sagt auch, was daran verraten hat, was es ist. "
            At.MISREAD -> "Der SPIELER hält $n die Augen zu und berührt $n am Unterarm. $n sieht nichts, denn die Hand des Spielers liegt noch auf den Augen. $n rät FALSCH und ist sich vollkommen sicher: »${x(s.said)}«. Die Antwort BEGINNT damit, was die Berührung mit $n macht. Dann sagt $n laut, es sei »${x(s.said)}«, und begründet das ernsthaft. Auf das Richtige kommt $n nicht; $n verlangt, die Augen aufmachen zu dürfen. " } +
            (if (book) "Erzählt wird das wie jede andere Seite des Abenteuers; was $n sagt, steht in Anführungszeichen. Niemand platzt herein. " else "") }
}
