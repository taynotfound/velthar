package app.velthar.game

import app.velthar.data.*

/**
 * Going out, the two of you: you pick where, they decide whether they come. On the way something happens that nobody planned, and
 * at the end there is a goodbye. It all plays in the ordinary chat; how far it has got is read off the messages themselves.
 */
object Dates {
    /** [from]: the romance it takes (0 = also among friends, 2 and more only for grown-ups). [place]: where the chat plays then. */
    class Plan(val id: String, val emoji: String, val from: Int, private val de: String, private val en: String, private val placeDe: String, private val placeEn: String, private val askDe: String, private val askEn: String, val turn: String, /** A role play: who the two of you pretend to be. */ val roles: String = "") {
        val title get() = tr(de, en); val place get() = tr(placeDe, placeEn); val ask get() = tr(askDe, askEn); internal fun isIt(t: String) = t == de || t == en }
    val ALL = listOf(
        Plan("market", "🏮", 0, "Über den Nachtmarkt", "Through the night market", "auf dem Markt", "at the market", "Nachtmarkt, du und ich? Jeder hat drei Münzen und kauft dem anderen das Unnützeste, was er findet.", "Night market, you and me? We each get three coins and buy the other the most useless thing we can find.",
            "Ein Händler schwört, euch beide schon einmal zusammen gesehen zu haben, vor langer Zeit, und er weiß ein Detail, das stimmt"),
        Plan("kitchen", "🥟", 0, "Zusammen kochen", "Cooking together", "in der Bäckerei", "in the bakery", "Die Backstube ist heute Abend leer, und ich habe den Schlüssel. Kochst du mit mir? Ich übernehme keine Verantwortung.", "The bakery is empty tonight and I have the key. Will you cook with me? I accept no responsibility.",
            "Etwas geht herrlich schief (Mehl, Feuer, eine verwechselte Zutat), und das Ergebnis schmeckt verdächtig gut"),
        Plan("boat", "🛶", 0, "Mit dem Boot hinaus", "Out in the boat", "am See", "by the lake", "Ich habe ein Boot geliehen. Es hat nur ein Ruder, aber das macht es gemütlicher. Kommst du?", "I have borrowed a boat. It has only one oar, but that makes it cosier. Are you coming?",
            "Mitten auf dem Wasser geht das Ruder verloren, und ihr müsst warten, bis die Strömung euch zurückbringt"),
        Plan("stars", "🔭", 1, "Sterne zählen", "Counting stars", "auf dem Dach", "on the roof", "Heute Nacht ist es klar. Decke, heißer Tee, und wir erfinden Namen für die Sterne, die noch keine haben?", "It's clear tonight. A blanket, hot tea, and we make up names for the stars that don't have any yet?",
            "Einer von euch gibt einem Stern einen Namen und meint damit etwas, das er nicht laut sagen wollte"),
        Plan("dance", "🎻", 1, "Tanzen gehen", "Going dancing", "in der Taverne", "in the tavern", "In der Taverne wird heute gespielt. Ich tanze schlecht und mit Überzeugung. Gehst du mit?", "There's music at the tavern tonight. I dance badly and with conviction. Will you come?",
            "Die Kapelle spielt plötzlich ein langsames Stück, alle anderen setzen sich, und ihr steht allein auf der Fläche"),
        Plan("theatre", "🎭", 1, "Loge im Theater", "A box at the theatre", "auf der Bühne", "on the stage", "Zwei Plätze, zu gut für uns. Das Stück soll furchtbar sein. Hinterher dürfen wir es besser spielen.", "Two seats, too good for us. The play is said to be dreadful. Afterwards we may act it better.",
            "Eine Schauspielerin fällt aus, und jemand zeigt auf euch: Die Liebesszene braucht zwei Leute, sofort"),
        Plan("garden", "🌙", 2, "Nachts im Garten", "In the garden at night", "im Garten", "in the garden", "Der alte Garten ist nachts verschlossen. Ich weiß, wo die Mauer niedrig ist. Traust du dich?", "The old garden is locked at night. I know where the wall is low. Do you dare?",
            "Schritte kommen näher, eine Laterne: Ihr müsst euch dicht beieinander verstecken und keinen Laut machen"),
        Plan("bath", "♨️", 2, "Ins Badehaus", "To the bathhouse", "im Badehaus", "at the bathhouse", "Das Badehaus gehört uns bis Mitternacht. Heißes Wasser, kalter Wein, und niemand, der etwas von uns will. Kommst du mit?", "The bathhouse is ours till midnight. Hot water, cold wine, and nobody who wants anything from us. Will you come?",
            "Im Dampf erzählt es sich leichter: Eine alte Narbe oder ein Mal kommt zur Sprache, und dahinter steckt etwas, das sonst keiner weiß"),
        Plan("dinner", "🕯️", 2, "Zu mir, ohne Ausrede", "My place, no excuses", "in meinem Zimmer", "in my room", "Diesmal keine Ausrede, kein Vorwand: Ich will dich heute Abend bei mir haben. Essen gibt es auch. Vermutlich.", "No excuse this time, no pretext: I want you at my place tonight. There will be food, too. Probably.",
            "Es klopft im falschen Moment, und ihr entscheidet zusammen, ob ihr aufmacht oder ganz still seid"),
        Plan("game", "🎲", 3, "Wer zuerst nachgibt", "Whoever gives in first", "im Schlafzimmer", "in the bedroom", "Ein Spiel für heute Nacht: Jeder darf dem anderen drei Bitten stellen. Nein sagen ist erlaubt, lügen nicht. Spielst du mit?", "A game for tonight: each of us may ask the other for three things. Saying no is allowed, lying isn't. Will you play?",
            "Bei der letzten Bitte wird aus dem Spiel Ernst: Die Figur bittet um etwas, das nichts mit dem Körper zu tun hat und sie viel Mut kostet"))

    /** Pretending, for grown-ups: both know it is a game, both can drop the mask at any time. */
    val PLAYS = listOf(
        Plan(Dares.ID, "🍾", 3, "Wahrheit oder Pflicht", "Truth or dare", "in meinem Zimmer", "in my room", "Wahrheit oder Pflicht, nur wir zwei. Wer passt, verrät trotzdem etwas. Traust du dich?", "Truth or dare, just the two of us. Whoever passes still gives something away. Dare you?",
            "Jemand wählt Pflicht und meint etwas anderes", "Wahrheit oder Pflicht für zwei, reihum; jeder darf passen"),
        Plan(Jar.ID, "🏺", 3, "Der Wunschkrug", "The wishing jar", "in meinem Zimmer", "in my room", "*Ich stelle den Krug zwischen uns.* Wer zieht?", "*I put the jar between us.* Who draws?",
            "Auf der Rückseite des Zettels steht noch etwas, kleiner geschrieben, und die Figur hatte gehofft, dass es niemand findet", "niemand spielt jemand anderen; beide haben Wünsche auf Zettel geschrieben, und der gezogene steht in der Nachricht des Spielers. Er ist ein Vorschlag, kein Befehl: Wer ihn geschrieben hat, darf erst rot werden, der andere nimmt ihn an, verändert ihn oder legt ihn zurück. Es gilt nur der zuletzt gezogene Zettel: Was ein früherer verlangt hat (auch eine Rolle), ist damit vorbei, und beide kennen sich wieder"),
        Plan("strangers", "🍷", 3, "Zwei Fremde", "Two strangers", "in der Taverne", "in the tavern", "Heute Abend kennen wir uns nicht. Ich sitze am Tresen, und du sprichst mich an. Mal sehen, ob du mich noch einmal herumkriegst.", "Tonight we don't know each other. I'm sitting at the bar and you talk to me. Let's see if you can win me over a second time.",
            "Eine der erfundenen Geschichten kommt der Wahrheit zu nahe, und für einen Augenblick wackelt die Maske", "zwei erwachsene Fremde an einem Tresen, mit falschen Namen und frei erfundenen Berufen"),
        Plan("thief", "🗝️", 3, "Auf frischer Tat", "Caught in the act", "in der Bibliothek", "in the library", "Spiel mit mir: Du erwischst mich nachts in deiner Bibliothek, mit deinem kostbarsten Buch unter dem Mantel. Wie kommst du an die Wahrheit, und was verlangst du für dein Schweigen?", "Play with me: you catch me in your library at night, your most precious book under my coat. How do you get the truth out of me, and what do you ask for your silence?",
            "Der Dieb hat etwas zurückgebracht statt gestohlen, und jetzt schuldet die andere Seite eine Antwort", "der Spieler ist der Dieb, die Figur hat ihn ertappt; beide genießen das Verhandeln, der Preis ist immer etwas, das beide wollen"),
        Plan("painter", "🎨", 3, "Halt still", "Hold still", "in der Werkstatt", "in the workshop", "Ich male dich. Du darfst dich nicht bewegen, und ich darf nur schauen, bis das Bild fertig ist. Wer zuerst schummelt, verliert.", "I'm painting you. You may not move, and I may only look until the picture is done. Whoever cheats first loses.",
            "Das Bild zeigt etwas, das die Figur an sich selbst noch nie gesehen hat", "der Spieler malt, die Figur sitzt Modell; nur Blicke und Worte, bis einer schummelt"),
        Plan("captains", "🏴‍☠️", 3, "Feindliche Kapitäne", "Rival captains", "auf dem Schiff", "on the ship", "Du bist Kapitän des Schiffs, das meines gejagt hat. Jetzt sitzen wir bei Flaute in deiner Kajüte und verhandeln die Übergabe. Ich habe nicht vor, es dir leicht zu machen.", "You are captain of the ship that hunted mine. Now we're becalmed in your cabin, negotiating the surrender. I don't intend to make it easy.",
            "Draußen kommt Wind auf: Einer könnte jetzt fliehen, und keiner von beiden steht auf", "zwei verfeindete Kapitäne auf Augenhöhe; Spott, Stolz und ein Vertrag, dessen Klauseln immer persönlicher werden"),
        Plan("masks", "🎭", 3, "Mit Masken", "With masks", "auf der Bühne", "on the stage", "Heute tragen wir Masken. Wer eine Frage nicht beantworten will, legt etwas anderes ab, nur nicht die Maske. Wer fängt an?", "Tonight we wear masks. Whoever won't answer a question takes off something else, just not the mask. Who starts?",
            "Die Figur nimmt freiwillig die Maske ab, bevor sie muss, und das ist die mutigste Antwort des Abends", "zwei Maskierte auf einem Ball; Fragen und Pfänder reihum"),
        Plan("order", "👑", 3, "Heute befehle ich", "Tonight I'm in charge", "in meinem Zimmer", "in my room", "Eine Nacht lang sage ich, was geschieht. Vorher sagst du mir, was du dir wünschst und was tabu ist. Ein Wort von dir, und wir hören auf. Abgemacht?", "For one night I say what happens. First you tell me what you wish for and what is off limits. One word from you and we stop. Agreed?",
            "Die Rollen kippen: Mit einem einzigen Satz übernimmt die Figur die Führung, falls der Spieler mitgeht", "der Spieler führt, die Figur lässt sich führen, so weit es zu ihr passt; ZUERST wird abgesprochen, was gewünscht und was tabu ist"),
        Plan("guard", "🗡️", 3, "Mein Leibwächter", "My bodyguard", "in meinem Zimmer", "in my room", "Du bewachst heute Nacht mein Zimmer. Vorschrift: kein Wort mit mir, kein Blick zu viel. Ich habe vor, dich gegen jede einzelne Vorschrift verstoßen zu lassen.", "Tonight you're guarding my room. The rules: not a word to me, not one look too many. I intend to make you break every single rule.",
            "Draußen auf dem Gang sind Schritte. Einen Augenblick lang ist es ernst, und wie nah ihr euch dabei kommt, ist kein Spiel mehr", "der Spieler wird bewacht, die Figur wacht; die Vorschriften sind nur dazu da, eine nach der anderen zu fallen, und jede fällt freiwillig"),
        Plan("spouses", "💍", 3, "Frisch verheiratet", "Newly wed", "in der Taverne", "in the tavern", "Unsere Tarnung: frisch verheiratet, ein Zimmer, ein Bett, und die Wirtin glaubt uns kein Wort. Überzeug sie. Und wenn die Tür zu ist, überzeug mich.", "Our cover: newly wed, one room, one bed, and the landlady doesn't believe a word of it. Convince her. And once the door is shut, convince me.",
            "Die Wirtin fragt, wie ihr euch kennengelernt habt, und die Figur antwortet mit etwas, das nicht erfunden ist", "zwei erwachsene Spione, die ein Ehepaar spielen; erst fürs Publikum übertrieben, hinter der Tür dann leiser und echter"),
        Plan("question", "🕯️", 3, "Das Verhör", "The interrogation", "im Kerker", "in the dungeon", "Du verhörst mich. Ich kenne das Geheimnis, und ich sage es nur jemandem, der sehr überzeugend ist. Fesseln nur, wenn ich ja sage. Fang an.", "You're interrogating me. I know the secret and I'll only tell someone very persuasive. Tied hands only if I say yes. Begin.",
            "Die Rollen drehen sich: Plötzlich stellt der Spieler die Fragen, und die Figur merkt, dass sie gern antwortet", "die Figur verhört, der Spieler hält stand; Druck machen nur Blicke, Nähe und Geduld, nie Schmerz oder echte Angst, und vor jedem Schritt steht ein Ja"),
        Plan("tasting", "🍓", 3, "Mit verbundenen Augen", "Blindfolded", "in der Bäckerei", "in the bakery", "Augen zu, ich binde dir das Tuch um. Du rätst, was du schmeckst, riechst und spürst. Für jede richtige Antwort hast du etwas gut, für jede falsche ich.", "Eyes shut, I'll tie the scarf. You guess what you taste, smell and feel. For every right answer I owe you something, for every wrong one you owe me.",
            "Die Figur rät absichtlich falsch, und beide wissen es", "die Figur trägt das Tuch und rät, der Spieler wählt aus, womit; das Tuch kommt nach einem Ja um und jederzeit wieder ab"),
        Plan("court", "🌹", 3, "Um dich werben", "Courting you", "im Thronsaal", "in the throne room", "Du bist von hohem Rang und hast schon zwölf Bewerber fortgeschickt. Ich bin der dreizehnte, ohne Titel und ohne Geschenk. Du gibst mir drei Versuche.", "You are of high rank and have sent twelve suitors away. I'm the thirteenth, without a title and without a gift. You give me three tries.",
            "Die Figur schickt den Hofstaat hinaus, weil ihr der dritte Versuch schon jetzt gefährlich wird", "der Spieler wirbt, die Figur hält Hof, spottet, prüft und will längst überzeugt werden"),
        Plan("whisper", "🤫", 3, "Kein Laut", "Not a sound", "im Zelt", "in the tent", "Zeltwände aus Stoff, das ganze Lager schläft. Wer zuerst einen Laut macht, hat verloren. Nur Flüstern gilt nicht als Laut. Schaffst du das?", "Walls of cloth, the whole camp asleep. Whoever makes a sound first loses. Only whispering doesn't count. Can you do it?",
            "Draußen bleibt jemand stehen und lauscht, und die Figur muss sich das Lachen verbeißen", "zwei erwachsene Reisende in einem Zelt; geredet wird nur geflüstert, und niemand wird gestört oder hineingezogen"))
    fun plays(p: Profile) = if (Grown.sensual(p)) PLAYS + p.plays.map(::own) else emptyList()

    /** Said to leave a play: the masks come off, and the two of them talk about it as themselves. */
    val OVER get() = tr("*Ich nehme die Maske ab.* Das Spiel ist vorbei, jetzt nur wir. Wie war es für dich?", "*I take the mask off.* The game is over, just us now. How was it for you?")
    private fun ends(t: String) = t.startsWith("*Ich nehme die Maske ab.*") || t.startsWith("*I take the mask off.*")
    /** The play that is on and has gone on long enough to talk about; null otherwise. */
    fun running(history: List<ChatMessage>, safeword: String = "", least: Int = 4): Plan? { val at = history.indexOfLast { of(it) != null }; if (at < 0 || !playing(history, safeword) && "WAHRHEIT ODER PFLICHT, läuft" !in note(history, "", safeword)) return null; return if (history.drop(at).count { it.role == "user" } >= least) of(history[at]) else null }
    /** The play the two of them have just stepped out of, as long as they are still talking about it. */
    fun justOver(history: List<ChatMessage>): Plan? { val at = history.indexOfLast { of(it) != null }; if (at < 0) return null; val i = history.drop(at).indexOfFirst { it.role == "user" && ends(it.text) }; return if (i < 0 || history.drop(at + i).count { it.role == "user" } > 2) null else of(history[at]) }
    /** What it was made of, to be kept as gladly or never. */
    fun made(plan: Plan): List<String> = MADE[plan.id].orEmpty().filter { it != "Rollenspiel" } + "Rollenspiel"
    /** What each play is made of, in the words of [Embers.WISHES]. */
    private val MADE = mapOf("strangers" to setOf("umworben werden", "Rollenspiel"), "thief" to setOf("fast ertappt werden", "Rollenspiel"), "painter" to setOf("langsames Necken"), "captains" to setOf("Kräftemessen", "freches Mundwerk", "Rollenspiel"), "masks" to setOf("langsames Necken", "Rollenspiel"),
        "order" to setOf("geführt werden", "selbst führen"), "guard" to setOf("langsames Necken", "Rollenspiel"), "spouses" to setOf("Kosenamen", "Rollenspiel"), "question" to setOf("Fesselspiele", "Rollenspiel"), "tasting" to setOf("verbundene Augen", "langsames Necken"), "court" to setOf("umworben werden", "freches Mundwerk", "Rollenspiel"), "whisper" to setOf("Flüstern", "fast ertappt werden"))
    /** How well a play suits the two of them: below zero when one of them never wants what it is made of. */
    fun suits(plan: Plan, f: Filters, c: Character): Int { val m = MADE[plan.id].orEmpty(); return if (m.any { it in Embers.never(f, c) }) -1 else m.count { it in Embers.shared(f, c) } }
    /** The ones that suit both first; what one of them never wants isn't offered. Their own plays stay: somebody wrote them on purpose. */
    fun suited(plans: List<Plan>, f: Filters, c: Character) = plans.filter { suits(it, f, c) >= 0 }.sortedByDescending { suits(it, f, c) }

    /** Where the two of you can go. [p] already through [Grown.cast]. */
    fun open(p: Profile) = ALL.filter { it.from <= p.filters.romance && (it.from < 2 || Grown.up(p)) }
    fun of(m: ChatMessage?): Plan? = m?.takeIf { it.role == "user" }?.quote?.let { q -> (ALL + PLAYS).firstOrNull { it.isIt(q) } ?: if (q.startsWith(OWN)) own(OwnPlay(q.removePrefix(OWN), m.text)) else null }
    private const val OWN = "🎭 "
    /** A role play the player wrote: everything about it is in the invitation itself. */
    fun own(o: OwnPlay) = Plan("own:" + o.title, "✍️", 3, OWN + o.title, OWN + o.title, "in meinem Zimmer", "in my room", o.ask, o.ask,
        "Etwas, das in dieser Geschichte angelegt ist, kommt anders als gedacht und bringt euch näher", "was der Spieler sich ausgedacht hat und in der Einladung steht: ${o.ask.replace('\n', ' ').take(300)}")

    /** What was last said when the two of them had this evening or this play before; null if it is the first time. [at]: where the new one begins. */
    fun before(history: List<ChatMessage>, plan: Plan, at: Int = history.size): String? { val i = history.take(at).indexOfLast { of(it)?.id == plan.id }; if (i < 0) return null
        val run = history.subList(i, at).let { r -> val next = r.drop(1).indexOfFirst { of(it) != null }; if (next < 0) r else r.take(next + 1) }.filter { it.role == "assistant" }.take(16); return if (run.size < 3) null else run.last().text.replace(Regex("\\s+"), " ").take(220) }
    /** Now and then they ask first: somebody close, whose way it is, and never twice in the same week. */
    fun theirs(p: Profile, c: Character, day: Long): Plan? { val f = Grown.cast(p, listOf(c)); if (f.filters.romance < 1 || c.kindOf != Kind.HUMAN || c.dead || c.affection < 60) return null
        val seed = Math.floorMod(day * 31 + c.id.hashCode(), 7L * 31).toInt(); val every = if ((c.traits["initiative"] ?: 0) >= 6) 4 else 7; if (Math.floorMod(day + c.id.hashCode(), every.toLong()) != 0L) return null
        val pool = open(f).filter { it.from >= minOf(2, f.filters.romance) } + if (c.affection >= 75 && "Rollenspiel" !in Embers.never(f.filters, c)) suited(plays(f), f.filters, c).filter { it.id != "order" || "Fesselspiele" !in Embers.never(f.filters, c) } else emptyList()
        return pool.ifEmpty { null }?.let { it[seed % it.size] } }
    fun theirNote(plan: Plan) = " Heute machst DU den ersten Schritt: Du lädst ihn ein, in deinen Worten und auf deine Art. Idee: „${plan.title}“" + (if (plan.roles.isBlank()) " (${plan.place})" else ", ein Rollenspiel (${plan.roles.substringBefore(';')}); wer welche Rolle spielt, schlägst du vor") + ". Ein echter Vorschlag, der ein Nein verträgt, kein Vortrag."

    /** In the middle of a role play: then the props are what counts, and nobody's real things change hands. */
    fun playing(history: List<ChatMessage>, safeword: String = "") = "ROLLENSPIEL" in note(history, "", safeword)
    const val PROPS = " | REQUISITEN: Im Rollenspiel gelten eure echten Taschen nicht. Was einer von euch im Spiel erwähnt, ist da und zu sehen."
    /** What the evening needs right now. [history] with the player's newest message last. */
    fun note(history: List<ChatMessage>, name: String, safeword: String = "", f: Filters? = null, who: Character? = null): String {
        val at = history.indexOfLast { of(it) != null }; if (at < 0) return ""; val plan = of(history[at])!!; val since = history.drop(at).filter { it.role == "user" }
        if (since.any { app.velthar.ai.Prompts.signal(it.text, safeword) == 3 } || history.last().time - history[at].time > 36 * 3_600_000L) return ""
        if (plan.roles.isNotBlank() && since.any { Grown.youngWords(it.text) }) return " | ABLEHNEN: Darin kommt jemand vor, der nicht erwachsen ist. $name spielt das nicht, sagt klar Nein, legt jede Rolle ab und flirtet nicht weiter."
        if (plan.roles.isNotBlank()) since.indexOfFirst { ends(it.text) }.let { i -> if (i >= 0) return if (i < since.size - 1) "" else " | NACH DEM SPIEL: „${plan.title}“ ist vorbei, alle Rollen sind abgelegt; $name spricht wieder als $name. Erst ankommen (Decke, Wasser, ein Lachen über etwas, das schiefging), dann ehrlich: EINE Sache, die gefallen hat, und eine, die beim nächsten Mal anders sein darf. Danach fragt $name dasselbe zurück, ohne Druck. Kurz und warm, keine neue Szene." }
        if (plan.id == Dares.ID) return Dares.note(name, since.map { it.text }, history[at].time, f?.pace ?: 0, if (f != null && who != null) Embers.never(f, who) else f?.likes.orEmpty().filterValues { !it }.keys)
        val again = before(history, plan, at)?.takeIf { plan.id != Jar.ID }?.let { if (since.size != 1) "" else " FORTSETZUNG: Das habt ihr schon einmal ${if (plan.roles.isBlank()) "gemacht" else "gespielt"}; es endete so: »$it« Knüpft daran an, statt von vorn zu beginnen, und macht eine Sache deutlich anders als damals." }.orEmpty()
        if (plan.roles.isNotBlank()) return when (since.size) {
            1 -> " | ROLLENSPIEL-EINLADUNG: Der Spieler schlägt $name ein Spiel für Erwachsene vor: „${plan.title}“ (${plan.roles}). $name entscheidet selbst, ob das passt; wenn ja, mit einem kurzen Zwinkern außerhalb der Rolle (eine Bedingung, ein eigenes Tabu oder eine Idee dazu), dann sofort hinein: in der gespielten Rolle; was der Spieler dafür erfindet, gibt es im Spiel wirklich; mit einem ersten Bild vom Ort.$again"
            5 -> " | ROLLENSPIEL „${plan.title}“, DIE WENDUNG: ${plan.turn}. Fang damit an und lass den Spieler entscheiden."
            in 2..16 -> " | ROLLENSPIEL „${plan.title}“: ${plan.roles}. Was zum Spiel gehört (Schiff, Hut, Beute, Namen), ist im Spiel wahr und zu sehen. Sagt der Spieler „mein Hut“, sitzt der Hut auf seinem Kopf, und $name sieht ihn. Was er sonst bei sich trägt und besitzt, gilt im Spiel nicht: nie danach fragen, wo etwas ist, nie bestreiten, dass er es hat, lieber etwas dazuerfinden. $name bleibt in der gespielten Rolle, aber man spürt $name darunter: die eigene Art, ein Lachen, das fast durchrutscht. Steigt der Spieler aus oder zögert er, legt $name die Rolle sofort ab und ist wieder ganz $name. Beide sind erwachsen, auch in den Rollen; nie jemand Jüngeres spielen."
            else -> "" }
        return when (since.size) {
            1 -> " | EINLADUNG: Der Spieler lädt $name ein: „${plan.title}“ (${plan.place}). $name entscheidet selbst, nach Bindung und Laune: zusagen, zusagen mit einer Bedingung oder absagen und etwas anderes vorschlagen. Bei Zusage: ein Satz, wie $name sich darauf freut (oder es zu verbergen versucht), dann seid ihr gleich dort, mit einem ersten Bild vom Ort.$again"
            4 -> " | VERABREDUNG „${plan.title}“, DIE WENDUNG (nur wenn ihr wirklich dort seid und es gerade passt): ${plan.turn}. Fang damit an und lass den Spieler entscheiden, wie es weitergeht."
            7 -> " | VERABREDUNG „${plan.title}“, DER STILLE MOMENT: Es wird ruhiger. $name sagt oder zeigt etwas, das nur heute Abend herauskommt, klein und ehrlich."
            10 -> " | VERABREDUNG „${plan.title}“, DER ABSCHIED: Der Abend neigt sich. $name findet einen Abschied, der zu euch passt, nimmt eine Kleinigkeit von heute mit und deutet an, ob es ein nächstes Mal gibt. Will der Spieler bleiben, bleibt ihr."
            in 2..11 -> " | VERABREDUNG: Ihr seid zusammen unterwegs: „${plan.title}“. Bleibt am Ort, kein Alltag, keine Aufträge; $name bringt selbst etwas ein (ein Spiel, eine Frage, eine Herausforderung)."
            else -> "" } }
}
