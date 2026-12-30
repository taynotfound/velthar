package app.velthar.game

import app.velthar.data.*

/**
 * A quiet night on the road: the others are asleep, and one may sit down with somebody. What they talk about comes from them,
 * not from the plot. Between grown-ups who want it, one may also ask somebody to share the tent; they decide.
 */
object Camp {
    private val DARK = Regex("nacht|abend|dämmer|\\bnight|evening|dusk|midnight", RegexOption.IGNORE_CASE)
    private val CLOCK = Regex("(?<!\\d)(\\d{1,2})[:.]\\d\\d(?!\\d)")
    private val REST = Regex("(?<!\\p{L})(?:nacht)?lager(?:feuer|platz)?(?!\\p{L})|(?<!\\p{L})zelt|(?<!\\p{L})rast(?:en|et|platz|ete)?(?!\\p{L})|gasthaus|gasthof|herberge|schlafplatz|(?<!\\p{L})(?:jagd|schutz|wald|berg|block)?hütte|kajüte|scheune|schlafkammer|\\bcamp(?:fire|site)?\\b|\\btents?\\b|\\binn\\b|\\blodge\\b|\\bcabin\\b|bedroll|\\bbarn\\b", RegexOption.IGNORE_CASE)
    private val DANGER = Regex("(?<!\\p{L})(?:kampf|kämpf|angriff|greift an|verfolg|alarm|hinterhalt|flieh|flucht(?!\\p{L})|stürmen|gezogene|zieht (?:sein|ihr) (?:schwert|messer)|pfeil|explo|attack|ambush|chase|flee|fight|draws (?:his|her) (?:sword|knife)|arrow)", RegexOption.IGNORE_CASE)
    fun night(time: String): Boolean = CLOCK.find(time)?.groupValues?.get(1)?.toIntOrNull()?.let { it >= 20 || it < 4 } ?: DARK.containsMatchIn(time)

    class Line(val who: String, val tent: Boolean, val text: String)
    fun sit(n: String) = tr("Als alle anderen schlafen, setze ich mich noch zu $n. „Du bist auch noch wach?“", "When everybody else is asleep I sit down with $n. \"You're still awake, too?\"")
    fun share(n: String) = tr("„Mein Zelt ist trocken, und es reicht für zwei“, sage ich leise zu $n. „Nur, wenn du magst.“", "\"My tent is dry, and there is room for two,\" I say quietly to $n. \"Only if you like.\"")
    private val SAT = Regex("^(?:Als alle anderen schlafen, setze ich mich noch zu|When everybody else is asleep I sit down with) ")
    private val SHARED = Regex("^(?:„Mein Zelt ist trocken, und es reicht für zwei“|\"My tent is dry, and there is room for two,\")")
    private fun isIt(t: String) = SAT.containsMatchIn(t) || SHARED.containsMatchIn(t)
    private fun here(comps: List<Character>) = comps.filter { !it.isPlayer && !it.dead && it.kindOf != Kind.PET }

    /** Whom one can sit down with tonight; nothing while something is going on. [p] already through [Grown.cast]. */
    fun lines(s: Story, p: Profile, comps: List<Character>): List<Line> { val turns = s.messages.filter { it.role != "image" }; val page = turns.lastOrNull()?.takeIf { it.role == "assistant" }?.text ?: return emptyList()
        if (s.ending != null || s.learn.isNotBlank() || Dreams.isDream(s) || !night(s.state.time) || DANGER.containsMatchIn(page) || !REST.containsMatchIn(s.state.location + "\n" + page)) return emptyList()
        if (turns.filter { it.role == "user" }.takeLast(5).any { isIt(it.text) } || Embers.at(turns, p.filters.safeword) != Embers.At.NONE) return emptyList()
        val all = here(comps).take(5); return all.map { Line(it.id, false, sit(it.name.callName())) } + all.filter { may(p, it) }.map { Line(it.id, true, share(it.name.callName())) } }
    private fun may(p: Profile, c: Character) = Grown.sensual(p) && c.kindOf == Kind.HUMAN && c.affection >= 40

    private val TOPICS = listOf("dreht etwas in den Händen, das jemand zurückgelassen hat, und erzählt, von wem es ist", "kann nicht schlafen, weil heute etwas gesagt wurde, das nachgeht, und nennt es beim Namen", "hat auf einen Zettel geschrieben, was nach dieser Reise kommen soll, und liest eine Zeile davon vor", "will wissen, warum der Spieler das alles eigentlich macht, und gibt die eigene Antwort zuerst",
        "hat Hunger und einen Rest von etwas Gutem versteckt, der jetzt geteilt wird", "gibt zu, heute einen Fehler gemacht zu haben, den bisher niemand bemerkt hat", "zeigt auf etwas am Himmel oder an der Decke und kennt dazu eine Geschichte, die vermutlich gelogen ist", "fragt nach einer Kleinigkeit am Spieler, die schon länger aufgefallen ist")
    private const val QUIET = "Diese Seite gehört nur den beiden: kein Überfall, kein Bote, keine Probe, kein Ortswechsel, und die Handlung wartet bis zum Morgen. "
    /** For the page that answers one of the lines, and a shorter word for the two after it. */
    fun note(turns: List<ChatMessage>, p: Profile, comps: List<Character>): String { val mine = turns.filter { it.role == "user" }.takeLast(3); val said = mine.lastOrNull()?.text ?: return ""
        val back = mine.asReversed().indexOfFirst { isIt(it.text) }; if (back < 0) return ""; val line = mine.asReversed()[back].text; val c = here(comps).filter { line.contains(it.name.callName()) }.maxByOrNull { it.name.callName().length } ?: return ""
        val n = c.name.callName(); if (app.velthar.ai.Prompts.signal(said, p.filters.safeword) >= 2) return ""
        if (back > 0) return if (GOES.containsMatchIn(said)) "" else " | NACHTLAGER: $n und der Spieler sind noch immer allein wach. $QUIET"
        val head = " | NACHTLAGER: Die anderen schlafen oder sind außer Hörweite. $QUIET"; val seed = turns.size + c.id.hashCode()
        if (!SHARED.containsMatchIn(line)) return head + "$n ${TOPICS[Math.floorMod(seed, TOPICS.size)]}. Mindestens die Hälfte der Seite ist, was $n sagt, leiser und offener als am Tag" + (if (c.affection < 20) ", aber noch vorsichtig: Einen Satz fängt $n an und beendet ihn nicht. " else if (c.affection < 60) ". " else ", so, wie man nur mit jemandem redet, dem man vertraut. ") + "Die drei OPTION-Zeilen: etwas von sich erzählen, nachfragen, zusammen schweigen. "
        if (!may(p, c) || Embers.sore(turns, c.name) || c.affection < 60) return head + "$n lehnt heute freundlich und ehrlich ab, sagt den wirklichen Grund dafür in einem Satz und bleibt trotzdem noch einen Augenblick sitzen. Es bleibt bei dem Nein, und niemand ist gekränkt. "
        return head + "$n sagt ja, auf die eigene Art, und meint es auch. " + (if (Shame.of(c) >= 60) "$n braucht einen Anlauf dafür und redet erst von der Kälte. " else "") + "Dann das Zelt: enger als gedacht, kalte Füße, zu wenig Decke, Regen oder Stille darüber, und einer von beiden muss flüsternd lachen, weil die anderen gleich daneben schlafen. Die Seite endet, wenn beide liegen und keiner müde ist. Was daraus wird, entscheiden beide zusammen. Die drei OPTION-Zeilen: eine zärtliche, eine freche, eine, die einfach nur schlafen heißt. " }

    /** The morning after: with the others about, one decides how much of it they get to see. */
    enum class Dawn { OPEN, OURS, TEA }
    fun open(n: String) = tr("Ich nehme $n an der Hand, und wir gehen zusammen zu den anderen hinaus.", "I take $n by the hand, and together we go out to the others.")
    fun ours(n: String) = tr("„Das gehört erst mal nur uns, ja?“, sage ich leise zu $n und gehe zuerst hinaus.", "\"Let's keep this to ourselves for now, all right?\" I say quietly to $n, and go out first.")
    fun tea(n: String) = tr("Ich stehle mich hinaus, hole zwei Becher und etwas zu essen und bringe es $n ans Zelt.", "I slip out, fetch two cups and something to eat, and bring it to $n at the tent.")
    private val DAWNS = listOf(Dawn.OPEN to Regex("^(?:Ich nehme .{1,40} an der Hand, und wir gehen zusammen zu den anderen|I take .{1,40} by the hand, and together we go out to the others)"),
        Dawn.OURS to Regex("^(?:„Das gehört erst mal nur uns, ja\\?“|\"Let's keep this to ourselves for now, all right\\?\")"), Dawn.TEA to Regex("^(?:Ich stehle mich hinaus, hole zwei Becher|I slip out, fetch two cups)"))
    private fun dawn(t: String) = DAWNS.firstOrNull { it.second.containsMatchIn(t) }?.first
    private val MORNING = Regex("morgen(?:s|grauen|licht|sonne|rot|nebel|dämmerung)?(?!\\p{L})|sonnenaufgang|\\bmorning\\b|\\bdawn\\b|sunrise", RegexOption.IGNORE_CASE)
    fun morning(time: String): Boolean = CLOCK.find(time)?.groupValues?.get(1)?.toIntOrNull()?.let { it in 4..10 } ?: MORNING.containsMatchIn(time)
    /** Who shared the tent last night: only a yes counts, and only as long as nothing else has begun. */
    private fun shared(turns: List<ChatMessage>, p: Profile, comps: List<Character>): Character? { val mine = turns.filter { it.role == "user" }.takeLast(12); val line = mine.lastOrNull { isIt(it.text) }?.text?.takeIf { SHARED.containsMatchIn(it) } ?: return null
        return here(comps).filter { line.contains(it.name.callName()) }.maxByOrNull { it.name.callName().length }?.takeIf { may(p, it) && it.affection >= 60 } }
    fun mornings(s: Story, p: Profile, comps: List<Character>): List<Pair<Dawn, String>> { val turns = s.messages.filter { it.role != "image" }; val page = turns.lastOrNull()?.takeIf { it.role == "assistant" }?.text ?: return emptyList()
        if (s.ending != null || !morning(s.state.time) || DANGER.containsMatchIn(page)) return emptyList(); val c = shared(turns, p, comps) ?: return emptyList(); val n = c.name.callName()
        if (Embers.sore(turns, c.name) || Embers.at(turns, p.filters.safeword) == Embers.At.THERE || turns.filter { it.role == "user" }.takeLast(12).any { dawn(it.text) != null }) return emptyList()
        val since = turns.takeLastWhile { !(it.role == "user" && isIt(it.text)) }.filter { it.role == "user" }
        if (since.isEmpty() || since.size > 8) return emptyList()
        return if (here(comps).size < 2) listOf(Dawn.TEA to tea(n)) else listOf(Dawn.OPEN to open(n), Dawn.OURS to ours(n), Dawn.TEA to tea(n)) }
    /** For the page after one of [mornings]; the others are who they are. */
    fun after(turns: List<ChatMessage>, p: Profile, comps: List<Character>): String { val said = turns.lastOrNull { it.role == "user" }?.text ?: return ""; val d = dawn(said) ?: return ""; if (app.velthar.ai.Prompts.signal(said, p.filters.safeword) >= 2) return ""
        val c = here(comps).filter { said.contains(it.name.callName()) }.maxByOrNull { it.name.callName().length }?.takeIf { may(p, it) } ?: return ""; val n = c.name.callName(); val rest = here(comps).filter { it.id != c.id }.sortedByDescending { it.affection }.take(2); val shy = Shame.of(c) >= 60
        return " | DER MORGEN DANACH: " + when (d) {
            Dawn.OPEN -> (if (shy) "$n wird rot bis zum Kragen, lässt die Hand aber nicht los. " else "$n hält die Hand fest und sieht den anderen gerade in die Augen. ") + rest.joinToString("") { Embers.noticed(it, n, turns.size) + ". " } + "Es wird gelacht, dann gibt es Frühstück. "
            Dawn.OURS -> "$n nickt, kommt einen Augenblick später hinaus und verstellt sich auf die eigene Art: " + (if (shy) "viel zu förmlich, mit einem vertauschten Stiefel oder Handschuh. " else "viel zu beiläufig, mit etwas vom Spieler am Leib, das keiner von beiden bemerkt hat. ") + (rest.firstOrNull()?.let { "${it.name.callName()} sieht es, sieht den Spieler an und sagt etwas völlig anderes. " } ?: "") + "Zwischen $n und dem Spieler geht ein Blick hin und her, den nur sie verstehen. "
            Dawn.TEA -> "$n ist noch halb im Schlaf, das Haar zerdrückt, die Stimme rau, und nimmt den Becher mit beiden Händen. Ein kurzer, ehrlicher Satz über die Nacht, ohne große Worte, und eine Kleinigkeit, die $n heute anders macht als gestern. " + (if (rest.isEmpty()) "" else "Draußen klappern die anderen schon mit dem Geschirr. ")
        } + "Kein Rückblick auf Einzelheiten, niemand macht ein schlechtes Gewissen. Danach darf der Tag beginnen; eine OPTION führt die Geschichte weiter. " }

    /** What was to stay between the two of them doesn't stay quiet for long: first it nearly slips out, then somebody asks. */
    class Secret(val c: Character, val asks: Character, val since: Int)
    enum class Reply { TELL, DENY, THEIRS }
    fun tell(n: String) = tr("„Ja. $n und ich“, sage ich und sehe $n dabei an.", "\"Yes. $n and I,\" I say, and look at $n as I say it.")
    fun deny() = tr("„Keine Ahnung, was du meinst“, sage ich, eine Spur zu schnell.", "\"No idea what you mean,\" I say, a touch too quickly.")
    fun theirs(n: String) = tr("Ich sehe zu $n hinüber. „Willst du es sagen?“", "I look across at $n. \"Do you want to tell them?\"")
    private val REPLIES = listOf(Reply.TELL to Regex("^(?:„Ja\\. .{1,40} und ich“, sage ich und sehe|\"Yes\\. .{1,40} and I,\" I say, and look)"), Reply.DENY to Regex("^(?:„Keine Ahnung, was du meinst“, sage ich, eine Spur|\"No idea what you mean,\" I say, a touch)"), Reply.THEIRS to Regex("^(?:Ich sehe zu .{1,40} hinüber\\. „Willst du es sagen|I look across at .{1,40}\\. \"Do you want to tell them)"))
    private fun reply(t: String) = REPLIES.firstOrNull { it.second.containsMatchIn(t) }?.first
    private val OUT = Regex("(?<!\\p{L})(?:wir sind (?:jetzt |nun )?(?:zusammen|ein paar)|we(?:'re| are) (?:together|a couple))(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val ASKED = Regex("(?<!\\p{L})(?:ihr (?:beiden?|zwei)|euch (?:beiden?|zwei(?:en)?)|zwischen euch|you two|(?:the )?(?:two|both) of you|between you)(?!\\p{L})", RegexOption.IGNORE_CASE)
    /** Out loud: "Ihr beiden schaut euch an, als hättet ihr ein Geheimnis." asks without a question mark, too. */
    private val QUOTE = Regex("„[^“”]*[“”]|»[^«]*«|“[^”]*”|\"[^\"]*\"")
    private const val SLIP = 4; private const val ASK = 8; private const val LAST = 12
    /** The secret as it stands after the last word of the player, or null once it is out, denied or forgotten. */
    fun secret(turns: List<ChatMessage>, p: Profile, comps: List<Character>): Secret? { val mine = turns.filter { it.role == "user" }; val i = mine.indexOfLast { dawn(it.text) == Dawn.OURS }; if (i < 0 || mine.size - 1 - i > LAST) return null
        if (mine.drop(i + 1).any { reply(it.text) != null || dawn(it.text) == Dawn.OPEN || OUT.containsMatchIn(it.text) }) return null
        val c = here(comps).filter { mine[i].text.contains(it.name.callName()) }.maxByOrNull { it.name.callName().length }?.takeIf { may(p, it) } ?: return null; if (Embers.sore(turns, c.name)) return null
        val asks = here(comps).filter { it.id != c.id && it.kindOf == Kind.HUMAN }.minByOrNull { Shame.of(it) } ?: return null; return Secret(c, asks, mine.size - 1 - i) }
    private fun asked(page: String, s: Secret) = page.contains(s.asks.name.callName()) && QUOTE.findAll(page).any { ASKED.containsMatchIn(it.value) }
    /** What one may answer, once the question is really on the page. */
    fun replies(s: Story, p: Profile, comps: List<Character>): List<Pair<Reply, String>> { val turns = s.messages.filter { it.role != "image" }; val page = turns.lastOrNull()?.takeIf { it.role == "assistant" }?.text ?: return emptyList(); if (s.ending != null) return emptyList()
        val x = secret(turns, p, comps)?.takeIf { it.since >= ASK && asked(page, it) } ?: return emptyList(); val n = x.c.name.callName(); return listOf(Reply.TELL to tell(n), Reply.DENY to deny(), Reply.THEIRS to theirs(n)) }
    /** Everything about the day after, for the narrator. */
    fun day(turns: List<ChatMessage>, p: Profile, comps: List<Character>): String = after(turns, p, comps).ifEmpty { hidden(turns.filter { it.role != "image" }, p, comps) }
    private fun hidden(turns: List<ChatMessage>, p: Profile, comps: List<Character>): String { val said = turns.lastOrNull { it.role == "user" }?.text ?: return ""; if (app.velthar.ai.Prompts.signal(said, p.filters.safeword) >= 2 || Embers.at(turns, p.filters.safeword) != Embers.At.NONE) return ""
        val page = turns.lastOrNull { it.role == "assistant" }?.text.orEmpty(); val answer = reply(said); val x = secret(if (answer == null) turns else turns.dropLastWhile { it.role != "user" }.dropLast(1), p, comps) ?: return ""; val n = x.c.name.callName(); val a = x.asks.name.callName(); val shy = Shame.of(x.c) >= 60
        if (answer != null) return " | DAS GEHEIMNIS: " + when (answer) {
            Reply.TELL -> (if (shy) "$n verschluckt sich beinahe und strahlt dann doch. " else "$n hat darauf gewartet und rückt vor aller Augen näher. ") + Embers.noticed(x.asks, n, turns.size) + ". Ab jetzt weiß es jeder, und keiner muss sich mehr verstellen. "
            Reply.DENY -> "$a glaubt kein Wort und lässt es mit einem einzigen Satz gut sein. $n spielt mit, nicht besonders überzeugend, und streift im Vorbeigehen wie zufällig die Hand des Spielers. Es bleibt ihr Geheimnis, und $n findet das aufregend, nicht kränkend. "
            Reply.THEIRS -> (if (shy) "$n holt Luft, sagt es in drei viel zu schnellen Wörtern und sieht dabei nur den Spieler an. " else "$n sagt es, laut, stolz und mit einem frechen Zusatz. ") + "$a hat die Antwort längst gewusst und wollte sie nur einmal hören. Ab jetzt weiß es jeder. " } + "Zwei, drei Sätze davon, dann geht die Geschichte weiter. "
        if (DANGER.containsMatchIn(page) || DANGER.containsMatchIn(said)) return ""
        return when { x.since == SLIP -> " | DAS GEHEIMNIS: Dass der Spieler und $n sich nahe sind, weiß noch niemand. In einem Nebensatz dieser Seite verrät $n es beinahe: ein Kosename, der herausrutscht, oder eine Hand, die zu lange liegen bleibt, und gleich darauf ein Ablenkungsmanöver, das alles schlimmer macht. $a hebt den Kopf und sagt noch nichts. "
            x.since >= ASK && !asked(page, x) -> " | DAS GEHEIMNIS: Der Spieler und $n halten geheim, dass sie sich nahe sind. Am Ende dieser Seite, in einer ruhigen Minute, fragt $a die beiden geradeheraus danach, neugierig und ohne Vorwurf, auf die eigene Art und mit einer Kleinigkeit, an der $a es gemerkt hat. Im Satz kommt „ihr beiden“ vor. Die Antwort gehört dem Spieler, $n sagt noch nichts; nach der Frage kommen nur noch die drei OPTION-Zeilen. "
            else -> "" } }
    private val GOES = Regex("schlaf(?:e|en)? (?:ein|jetzt|gehen)|lege? mich (?:hin|schlafen)|am (?:nächsten )?morgen|gute nacht|wecke? |breche? auf|good ?night|go to sleep|next morning|wake |set off", RegexOption.IGNORE_CASE)
}
