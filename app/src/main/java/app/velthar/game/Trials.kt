package app.velthar.game

import app.velthar.ai.Prompts
import app.velthar.data.*
import kotlin.random.Random

/**
 * In court: a small, absurd charge, and you plead in your own words, for the accused or against them. Your people are the judge, the
 * other side and the jury. The model says how good a plea was and what kind it was; what that does to the jury is settled here,
 * from tastes nobody but the phone knows at first. So a trial can be won by talking, and only by talking.
 */
object Trials {
    const val ROUNDS = 5; const val JURY = 3; const val MOST = 4; const val LONGEST = 600; const val KEY = "trial"; const val ME = "me"; const val WITNESSES = 2; const val OWN_LONGEST = 140
    /** What a plea can live on. Each of the jury has one they fall for and one they can't stand. */
    enum class Way(val emoji: String, private val de: String, private val en: String, private val dela: String, private val enla: String, internal val told: String) {
        LOGIC("🧠", "Gründe", "reasons", "will Gründe hören", "wants reasons", "klare Gründe, Beweise, Schlussfolgerungen"), HEART("❤️", "Gefühl", "feeling", "hört auf das Herz", "listens to the heart", "Gefühl, Mitleid, Wärme"),
        WIT("😄", "Witz", "wit", "lacht gern", "likes to laugh", "Witz und Schlagfertigkeit"), DRAMA("🎭", "große Auftritte", "grand gestures", "liebt große Auftritte", "loves a grand entrance", "Pathos, große Gesten, Theater"),
        NERVE("😏", "Frechheit", "cheek", "mag Frechheit", "has a soft spot for cheek", "Frechheit, Dreistigkeit, Tricks"), HONEST("🤝", "ehrliche Worte", "plain honesty", "mag ehrliche Worte", "values plain honesty", "schlichte Ehrlichkeit, auch etwas zugeben");
        val name1 get() = tr(de, en); val likes get() = tr(dela, enla); val hates get() = tr("kann $de nicht leiden", "can't stand $en") }

    fun charge(g: TrialGame) = Charges.of(g.charge)
    fun name(g: TrialGame, id: String) = g.names[id] ?: "?"
    private fun fill(g: TrialGame, t: String) = t.replace("{A}", name(g, g.accused))
    fun title(g: TrialGame) = charge(g)?.title ?: tr("Eine eigene Anklage", "A charge of your own")
    fun hook(g: TrialGame) = charge(g)?.let { fill(g, it.hook) } ?: g.own
    fun exhibits(g: TrialGame) = charge(g)?.exhibits.orEmpty()
    /** Convicted is what comes of it when whoever wanted that won. */
    fun convicted(g: TrialGame) = g.won != g.defend
    fun sentence(g: TrialGame): String? = charge(g)?.let { fill(g, if (convicted(g)) it.guilty else it.free) }
    fun roundName(n: Int) = when { n <= 1 -> tr("Eröffnung", "Opening"); n >= ROUNDS -> tr("Schlusswort", "Closing words"); else -> tr("Beweisaufnahme", "Evidence") }

    /** What juror [i] falls for, and what they can't stand. All three differ in what they like. */
    fun taste(g: TrialGame, i: Int): Pair<Way, Way> { val l = Way.entries.shuffled(Random(g.seed * 13 + 5)); return l[i] to l[JURY + Math.floorMod(i + g.seed.toInt(), JURY)] }
    fun ready(g: TrialGame) = g.round > ROUNDS
    fun mayShow(g: TrialGame, i: Int) = i in exhibits(g).indices && i !in g.shown
    fun mayObject(g: TrialGame) = !g.objected && g.round in 2..ROUNDS
    /** Whom you could still call: your own people without a part here, animals too. */
    fun witnesses(g: TrialGame, folk: List<Character>) = if (g.heard.size >= WITNESSES) emptyList() else folk.filter { it.id !in g.names && it.id !in g.heard }

    // ---- a plea and what it does
    data class Mark(val way: Way?, val force: Int)
    private val MARK = Regex("<(?:wertung|mark)\\b([^>]*)>", RegexOption.IGNORE_CASE)
    fun mark(raw: String): Mark { val a = MARK.findAll(raw).lastOrNull()?.groupValues?.get(1).orEmpty(); fun at(k: String) = Regex("$k\\s*=\\s*[\"'„“]?\\s*(\\w+)", RegexOption.IGNORE_CASE).find(a)?.groupValues?.get(1)
        return Mark(at("art")?.let { x -> Way.entries.firstOrNull { it.name.equals(x, true) } }, at("kraft")?.toIntOrNull()?.coerceIn(0, 3) ?: 1) }
    /** Whom the other side wins over in this round: two of the three, somebody else spared each time. */
    fun pulled(g: TrialGame): Set<Int> = (0 until JURY).toSet() - Math.floorMod(g.seed.toInt() / 7 + g.round, JURY)
    /** How each of the jury moves. A strong plea carries them, their own taste carries them further; the same tune twice does not. The other side pulls back. */
    fun moves(g: TrialGame, m: Mark, said: TrialSaid): List<Int> { val force = (m.force + if (said.exhibit != null && m.force > 0) 1 else 0).coerceAtMost(3); val stopped = said.objection && force >= 2; val back = if (stopped) emptySet() else pulled(g)
        return (0 until JURY).map { i -> val (likes, hates) = taste(g, i); val fresh = m.way != null && m.way.name != g.last
            val mine = (when (force) { 0 -> -1; 1 -> 0; 2 -> 1; else -> 2 }) + (if (m.way == likes && fresh && force > 0) 1 else 0) - (if (m.way == hates) 1 else 0) - (if (said.objection && !stopped) 1 else 0); (mine - if (i in back) 1 else 0).coerceIn(-2, 3) } }
    fun pleaded(g: TrialGame, m: Mark, said: TrialSaid, answer: List<TrialSaid>): TrialGame { val d = moves(g, m, said)
        val found = if (m.force == 0) emptyList() else (0 until JURY).filter { i -> taste(g, i).let { m.way == it.first || m.way == it.second } }
        return g.copy(round = g.round + 1, moods = g.moods.mapIndexed { i, x -> (x + d[i]).coerceIn(-MOST, MOST) }, moved = d, known = (g.known + found).distinct(), last = m.way?.name ?: g.last, shown = g.shown + listOfNotNull(said.exhibit), heard = g.heard + listOfNotNull(said.witness), objected = g.objected || said.objection, said = g.said + said + answer) }
    /** Two of three have to be on your side. Whoever cannot decide is for the accused. */
    fun votes(g: TrialGame): List<Boolean> = g.moods.map { it > 0 || it == 0 && g.defend }
    fun wins(g: TrialGame) = votes(g).count { it } * 2 > JURY

    // ---- what the model is asked
    private fun people(g: TrialGame, cast: Map<String, Character>, sheet: (Character) -> String) = (listOf(g.judge to "führt als RICHTENDE PERSON durch die Verhandlung", g.other to "vertritt die GEGENSEITE: ${if (g.defend) "die Anklage" else "die Verteidigung"}") + g.jury.map { it to "sitzt unter den GESCHWORENEN" } + (g.accused to "ist ANGEKLAGT").let { if (it.first == ME) emptyList() else listOf(it) })
        .mapNotNull { (id, part) -> cast[id]?.let { sheet(it).trim() + "\n  ROLLE HIER: $part" } }.joinToString("\n")
    fun system(g: TrialGame, cast: Map<String, Character>, player: String, said: TrialSaid, witness: Character?, sheet: (Character) -> String, rules: String): String { val e = exhibits(g)
        return """
Eine kleine Gerichtsverhandlung in Velthar, halb Ernst, halb Volksfest. $player ${if (g.defend) (if (g.accused == ME) "ist selbst angeklagt und verteidigt sich" else "verteidigt ${name(g, g.accused)}") else "klagt ${name(g, g.accused)} an"} und spricht frei. Schreibe auf ${Prompts.LANG}, wie der Saal auf das letzte Plädoyer antwortet.
${Prompts.LANG_STYLE}
DIE ANKLAGE: ${hook(g)}
BEWEISSTÜCKE: ${e.joinToString("; ").ifBlank { "keine" }}
WER DA IST:
${people(g, cast, sheet)}${witness?.let { "\n" + sheet(it).trim() + "\n  ROLLE HIER: wird gerade als ZEUGE aufgerufen" }.orEmpty()}
WAS DIE GESCHWORENEN MÖGEN (geheim, nie aussprechen):
${g.jury.mapIndexed { i, id -> taste(g, i).let { (a, b) -> "- ${name(g, id)}: mag ${a.told}; mag nicht ${b.told}. Neigt gerade ${lean(g.moods[i])}." } }.joinToString("\n")}
RUNDE ${g.round} VON $ROUNDS: ${roundName(g.round)}.
""".trim() + "\n" + (said.exhibit?.let { "$player LEGT EIN BEWEISSTÜCK VOR: ${e.getOrNull(it)}. Es lässt sich so und so deuten; darauf muss die Gegenseite eingehen.\n" }.orEmpty()) + (if (said.objection) "$player HAT EINSPRUCH ERHOBEN gegen das, was die Gegenseite zuletzt gesagt hat. ${name(g, g.judge)} entscheidet zuerst: stattgegeben, wenn er gut begründet ist, sonst abgelehnt.\n" else "") +
            (witness?.let { w -> "${w.name} KOMMT ALS ZEUGE NACH VORN und antwortet zuerst, " + (if (w.kindOf == Kind.PET) "als Tier: nur Laute und Handlungen in *Sternchen*, kein einziges Wort. Alle deuten es, jeder anders." else "mit etwas Eigenem und Komischem, das zur Anklage passt. Das kann $player helfen oder schaden.") + "\n" }.orEmpty()) + """
$rules
REGELN:
- Drei bis vier Redebeiträge, je 8 bis 40 Wörter, mit eigenen Stimmen: ${if (witness != null) "der Zeuge, " else ""}die Gegenseite (${name(g, g.other)}) immer und mit einem echten Gegenargument, das auf die Worte von $player eingeht, dazu ein kurzer Zwischenruf aus der Jury, der verrät, was dort ankam und was nicht. ${name(g, g.judge)} nur, wenn es Ordnung braucht. ${if (g.accused == ME) "" else "${name(g, g.accused)} darf dazwischenreden, wenn es komisch ist."}
- Höchstens eine kurze Geste in *Sternchen* pro Beitrag. Kein Urteil fällen, keine Abstimmung, nicht für $player sprechen. Keine neuen Beweisstücke erfinden.
- Die Frage, ob es stimmt, bleibt offen. Ob $player Mann oder Frau ist, bleibt offen, wenn es nirgends steht.
FORMAT: für jeden Beitrag <say who="NAME">Text</say>. Danach als letzte Zeile <wertung art="ART" kraft="0-3"/>, ehrlich und streng, nur für das letzte Plädoyer von $player:
- art: ${Way.entries.joinToString(", ") { "${it.name} (${it.told})" }}. Das, wovon es am meisten lebt.
- kraft: 0 = leer, unverständlich oder beleidigend; 1 = dünn, nur behauptet; 2 = ein guter Gedanke, der zur Sache gehört; 3 = selten: überraschend, treffend und auf den Punkt.
""".trimEnd() }
    private fun lean(m: Int) = when { m >= 3 -> "fest zum Spieler"; m > 0 -> "zum Spieler"; m == 0 -> "zu niemandem"; m > -3 -> "zur Gegenseite"; else -> "fest zur Gegenseite" }
    fun put(g: TrialGame, s: TrialSaid, witness: String? = null) = listOfNotNull(if (s.objection) tr("(Einspruch!)", "(Objection!)") else null, s.exhibit?.let { tr("(Legt vor: ${exhibits(g).getOrNull(it)}.)", "(Presents: ${exhibits(g).getOrNull(it)}.)") }, (witness ?: s.witness?.let { g.names[it] })?.let { tr("(Ruft $it als Zeugen auf.)", "(Calls $it as a witness.)") }, s.text.ifBlank { null }).joinToString(" ")
    fun talk(g: TrialGame, new: TrialSaid, witness: String?): List<ChatMessage> { val out = mutableListOf<ChatMessage>(); for (s in g.said.takeLast(16)) if (s.who == ME) out += ChatMessage("user", put(g, s)) else { val line = "<say who=\"${name(g, s.who)}\">${s.text}</say>"; if (out.lastOrNull()?.role == "assistant") out[out.lastIndex] = out.last().copy(text = out.last().text + "\n" + line) else out += ChatMessage("assistant", line) }
        return out.dropWhile { it.role == "assistant" } + ChatMessage("user", put(g, new, witness)) }

    fun last(g: TrialGame) = if (g.defend) tr("Mehr habe ich nicht zu sagen. Urteilt.", "I have nothing more to say. Judge.") else tr("Ihr habt alles gehört. Urteilt.", "You have heard it all. Judge.")
    fun result(g: TrialGame) = if (convicted(g)) tr("schuldig", "guilty") else tr("freigesprochen", "not guilty")
    fun verdict(g: TrialGame, cast: Map<String, Character>, player: String, sheet: (Character) -> String, rules: String): String { val v = votes(g); val s = sentence(g)
        return """
Eine kleine Gerichtsverhandlung in Velthar geht zu Ende. Schreibe auf ${Prompts.LANG} die Urteilsverkündung.
${Prompts.LANG_STYLE}
DIE ANKLAGE: ${hook(g)}
$player war ${if (g.defend) "für die Verteidigung" else "für die Anklage"} da und hat ${if (g.won == true) "GEWONNEN" else "VERLOREN"}.
WER DA IST:
${people(g, cast, sheet)}
WIE DIE GESCHWORENEN STIMMEN: ${g.jury.mapIndexed { i, id -> "${name(g, id)}: ${if (v[i] == g.defend) "nicht schuldig" else "schuldig"}" }.joinToString("; ")}
DAS ERGEBNIS: ${name(g, g.accused)} wird ${if (convicted(g)) "SCHULDIG GESPROCHEN" else "FREIGESPROCHEN"}.
WAS DARAUS FOLGT: ${s ?: "Denk dir ${if (convicted(g)) "eine milde, komische Strafe aus, die zur Anklage passt" else "eine komische Begründung für den Freispruch aus"}; harmlos, niemand wird verletzt oder gedemütigt."}
$rules
REGELN:
- Zuerst sagt jeder der Geschworenen in einem Satz, wie er stimmt und welches Argument aus der Verhandlung ihn gekriegt hat. Dann verkündet ${name(g, g.judge)} Ergebnis und Folge, in eigenen Worten, ohne den Inhalt zu ändern. ${if (g.accused == ME) "${name(g, g.other)} hat das letzte Wort." else "${name(g, g.accused)} hat das letzte Wort."}
- Je 8 bis 35 Wörter, eigene Stimmen, höchstens eine Geste in *Sternchen* pro Beitrag. $player spricht nicht.
FORMAT: für jeden Beitrag <say who="NAME">Text</say>, sonst nichts.
""".trim() }
    /** When nobody can write it, there is a verdict all the same. */
    fun plain(g: TrialGame): List<TalkLine> { val v = votes(g); return listOf(TalkLine(ME, last(g))) + g.jury.mapIndexed { i, id -> TalkLine(id, if (v[i] == g.defend) tr("Nicht schuldig.", "Not guilty.") else tr("Schuldig.", "Guilty.")) } +
        TalkLine(g.judge, tr("*hebt den Hammer* ${name(g, g.accused)} wird ${if (convicted(g)) "schuldig gesprochen" else "freigesprochen"}. ", "*raises the gavel* ${name(g, g.accused)} is ${if (convicted(g)) "found guilty" else "found not guilty"}. ") + (sentence(g) ?: if (convicted(g)) tr("Die Strafe: eine Runde Kuchen für den ganzen Saal.", "The sentence: a round of cake for the whole court.") else tr("Das Gericht entschuldigt sich mit einer Runde Kuchen.", "The court apologises with a round of cake."))) }

    fun done(g: TrialGame, now: Long = System.currentTimeMillis()) = TrialDone(g.charge, g.own, name(g, g.accused), g.defend, g.won == true, now)
    fun headline(d: TrialDone): Gazette.Item? { val c = Charges.of(d.charge); val out = d.won != d.defended; val t = c?.title ?: tr("Der Fall ${d.name}", "The matter of ${d.name}")
        val more = c?.let { (if (out) it.guilty else it.free).replace("{A}", d.name) } ?: tr("Verhandelt wurde lange, gelacht noch länger.", "The hearing was long, the laughter longer.")
        return Gazette.Item("⚖️", if (out) tr("Schuldig: $t", "Guilty: $t") else tr("Freispruch: $t", "Not guilty: $t"), more) }
}
