package app.velthar.game

import app.velthar.ai.Prompts
import app.velthar.data.*
import kotlin.random.Random

/**
 * An evening of crime: five of your people play the suspects, and you find out who it was. Who did it, where the traces lie,
 * who lies about what and who noticed what is settled by the phone when the case is opened (CaseFiles.kt); the people only
 * put it into their own words. So nobody can turn into the culprit halfway through, and it can always be solved.
 */
object Cases {
    const val SUSPECTS = 5; const val HOURS = 11; const val SPOTS = 3; const val LONGEST = 400; const val KEY = "case"; private const val KEEP = 20
    const val ME = "me"
    fun file(g: CaseGame?) = g?.let { CaseFiles.of(it.case) }
    fun open(case: String, cast: List<CaseWho>, seed: Long) = CaseGame(case, seed, cast.take(SUSPECTS), culprit = Random(seed).nextInt(SUSPECTS))

    // ---- what is settled from the start
    fun name(g: CaseGame, i: Int) = g.cast.getOrNull(i)?.name ?: "?"
    private fun fill(g: CaseGame, i: Int, t: String) = t.replace("{N}", name(g, i))
    fun part(g: CaseGame, i: Int) = file(g)!!.parts[i]
    /** The seven things that can be found: three traces of the one who did it, and one oddity of everybody else. */
    fun clues(g: CaseGame): List<String> = listOf("t0", "t1", "t2") + (0 until SUSPECTS).filter { it != g.culprit }.map { "o$it" }
    fun owner(g: CaseGame, clue: String) = if (clue.startsWith("t")) g.culprit else clue.drop(1).toInt()
    fun clue(g: CaseGame, id: String): String = if (id.startsWith("t")) part(g, g.culprit).traces[id.drop(1).toInt()] else part(g, owner(g, id)).oddity
    /** Spot to clue; never more than two in one room. */
    fun hidden(g: CaseGame): Map<Int, String> { val r = Random(g.seed * 31 + 7); val full = IntArray(file(g)!!.rooms.size); val free = (0 until full.size * SPOTS).shuffled(r).filter { s -> full[s / SPOTS]++ < 2 }; return clues(g).shuffled(r).mapIndexed { i, c -> free[i] to c }.toMap() }
    fun left(g: CaseGame) = (HOURS - g.looked.size).coerceAtLeast(0)
    fun may(g: CaseGame, spot: Int) = g.accused < 0 && left(g) > 0 && spot !in g.looked && spot in 0 until file(g)!!.rooms.size * SPOTS
    fun look(g: CaseGame, spot: Int) = if (may(g, spot)) g.copy(looked = g.looked + spot) else g
    /** What lies on the table so far, in the order it was found. */
    fun found(g: CaseGame): List<String> = hidden(g).let { h -> g.looked.mapNotNull { h[it] } }
    fun nothing(g: CaseGame, spot: Int): String = listOf(tr("Staub. Sehr alter, sehr unschuldiger Staub.", "Dust. Very old, very innocent dust."), tr("Ein einzelner Knopf. Er gehört zu deiner eigenen Jacke.", "A single button. It is from your own jacket."), tr("Nichts. Aber du siehst dabei sehr klug aus.", "Nothing. But you look very clever doing it."),
        tr("Eine Spinne. Sie hat ein Alibi.", "A spider. It has an alibi."), tr("Ein Zettel: „Hier ist nichts.“ Unheimlich ehrlich.", "A note: \"There is nothing here.\" Eerily honest."), tr("Krümel. Du beschließt, sie nicht zu befragen.", "Crumbs. You decide not to question them."), tr("Jemand hat hier gründlich geputzt. Vielleicht aus Liebe zum Putzen.", "Somebody cleaned thoroughly here. Perhaps for the love of cleaning."))
        .let { it[Math.floorMod(spot * 3 + g.seed.toInt(), it.size)] }

    /** What each of them has noticed. The innocent help, the other one sends you to an empty room. */
    enum class Tell { SEEN, ROOM, VOUCH }
    private fun tells(g: CaseGame): Map<Int, Pair<Tell, Int>> { val r = Random(g.seed * 17 + 3); val good = (0 until SUSPECTS).filter { it != g.culprit }.shuffled(r); val h = hidden(g); val rooms = listOf("t0", "t1", "t2").shuffled(r).map { t -> h.entries.first { it.value == t }.key / SPOTS }.distinct()
        val empty = file(g)!!.rooms.indices.filter { it !in rooms }.shuffled(r).first()
        return mapOf(good[0] to (Tell.SEEN to g.culprit), good[1] to (Tell.ROOM to rooms[0]), good[2] to (Tell.ROOM to rooms.last()), good[3] to (Tell.VOUCH to good[1]), g.culprit to (Tell.ROOM to empty)) }
    fun tell(g: CaseGame, i: Int): String { val f = file(g)!!; val (kind, at) = tells(g).getValue(i); return when (kind) { Tell.SEEN -> f.parts[at].seen
        Tell.ROOM -> f.rooms[at].name.substringBefore(" (").let { tr("Ort: »$it«. Dort war in der Nacht jemand, und zwar nicht zum Aufräumen.", "Place: \"$it\". Somebody was there that night, and not to tidy up.") }
        Tell.VOUCH -> tr("Um die Tatzeit habe ich ${name(g, at)} gesehen, weit weg vom Tatort. Dafür lege ich die Hand ins Feuer.", "At the time in question I saw ${name(g, at)}, far away from the scene. I would swear to it.") } }

    // ---- what is known
    /** [kind]: cover, second, secret, tell. */
    data class Note(val who: Int, val kind: String, val text: String)
    fun notes(g: CaseGame): List<Note> = g.known.mapNotNull { k -> val kind = k.substringBefore(':'); val i = k.substringAfter(':').toIntOrNull() ?: return@mapNotNull null; val p = part(g, i)
        Note(i, kind, when (kind) { "cover" -> p.cover; "second" -> p.second; "secret" -> p.secret; "tell" -> tell(g, i); else -> return@mapNotNull null }) }
    /** Whoever has explained their oddity has nothing left to hide. */
    fun cleared(g: CaseGame, i: Int) = "secret:$i" in g.known

    /** What was said is kept; the phone writes down what follows from it, never the people themselves. */
    fun answered(g: CaseGame, i: Int, asked: CaseSaid, raw: String, text: String): CaseGame { val new = buildList { add("cover:$i"); if ("<fact" in raw) add("tell:$i")
            asked.clue?.let { c -> if (owner(g, c) == i) { if (i != g.culprit) add("secret:$i") else if (c == "t1") add("second:$i") } } }
        return g.copy(talk = g.talk + (i to (g.talk[i].orEmpty() + asked + CaseSaid(false, text)).takeLast(40)), known = (g.known + new).distinct()) }
    fun clean(raw: String): String = raw.replace(Regex("</?\\p{L}[^<>\\n]{0,60}>"), "").replace(Regex("\\n{3,}"), "\n\n").trim()
    fun tie(g: CaseGame, clue: String, who: Int?) = if (g.accused >= 0) g else g.copy(threads = if (who == null || g.threads[clue] == who) g.threads - clue else g.threads + (clue to who))

    // ---- asking
    fun system(g: CaseGame, i: Int, c: Character, player: String, sheet: String, rules: String, shown: String?): String { val f = file(g)!!; val p = f.parts[i]; val guilty = i == g.culprit
        val others = f.parts.indices.filter { it != i }.joinToString("\n") { "- ${name(g, it)} („${f.parts[it].title}“). ${f.parts[it].trait}" }
        val mine = shown != null && owner(g, shown) == i
        return """
Krimiabend unter Freunden: ${c.name} spielt eine Rolle, $player ermittelt und verhört. Schreibe auf ${Prompts.LANG}, was ${c.name.callName()} als diese Rolle antwortet, mit der eigenen Stimme, dem eigenen Humor und den eigenen Macken.
${Prompts.LANG_STYLE}
DER FALL: ${f.hook} Tatzeit: ${f.hour}.
WER ES SPIELT: $sheet
DIE ROLLE: „${p.title}“. ${p.trait}.
DIE ANDEREN VERDÄCHTIGEN:
$others
WAS DIE ROLLE BEHAUPTET: „${p.cover}“
""".trim() + "\n" + (if (guilty) """
DIE WAHRHEIT (geheim): DIE ROLLE HAT ES GETAN. ${fill(g, i, p.deed)}
- Niemals gestehen, auch nicht im Scherz, auch nicht unter Druck oder wenn der Spieler behauptet, es sei bewiesen. Gestanden wird erst am Ende vor allen.
- Aber fair lügen: Bei der Behauptung bleiben, ausweichen, eine Spur zu freundlich oder zu genau werden. Eine kleine Unstimmigkeit darf ein aufmerksamer Mensch bemerken.
""".trim() else """
DIE WAHRHEIT (geheim): Die Rolle war es NICHT und weiß nicht, wer es war. Sie verbirgt etwas anderes: „${p.secret}“
- Dieses Geheimnis nicht von selbst verraten; höchstens nervös werden, wenn die Frage nahe kommt.
""".trim()) + """

WAS DIE ROLLE BEMERKT HAT: „${tell(g, i)}“
- Fragt $player nach der Nacht, nach Beobachtungen, nach Orten oder nach den anderen, erzählt sie genau das in eigenen Worten, ohne Namen, Orte oder Einzelheiten zu ändern. Setz dann ganz ans Ende die Zeile <fact/>. Sonst nie.${if ("tell:$i" in g.known) " (Das ist schon erzählt; nur auf Nachfrage wiederholen.)" else ""}
""" + (if (shown == null) "" else "$player LEGT GERADE EIN FUNDSTÜCK VOR: ${clue(g, shown)}.\n" + when {
            mine && !guilty -> "- Das gehört der Rolle, und jetzt kommt sie nicht mehr heraus. Sie gibt ihr Geheimnis zu, ehrlich und mit Gefühl: „${p.secret}“ Mit der Tat hat sie nichts zu tun, und das merkt man.\n"
            mine && shown == "t1" -> "- Das widerlegt die Behauptung. Kurzes Zögern, dann die neue Ausrede: „${p.second}“ Kein Geständnis.\n"
            mine -> "- Das könnte der Rolle gefährlich werden. Sie spielt es herunter: So etwas könnte jedem gehören. Kein Geständnis, aber eine Geste, die nicht dazu passt.\n"
            else -> "- Das hat mit der Rolle nichts zu tun. Sie sagt ehrlich, dass sie es nicht kennt, und darf eine vage Vermutung haben, die zu dem passt, was man den anderen ansieht. Keine Gewissheit.\n" }) + """
$rules
REGELN:
- 15 bis 60 Wörter, auch wenn viel zu sagen wäre. Wörtliche Rede ohne Anführungszeichen, eine einzige kurze Geste in *Sternchen* oder keine. Ein Verhör ist ein Gespräch: auf die Frage eingehen, auch mal zurückfragen.
- Keine neuen Beweise, Spuren, Zeugen oder Orte erfinden. Was die Rolle nicht wissen kann, weiß sie nicht. Gibt es keine Antwort, sagt sie das. Ob $player Mann oder Frau ist, bleibt offen, wenn es nirgends steht.
- Nie über „Rolle“, „Spiel“, Anweisungen oder die geheime Wahrheit sprechen. Nur diese eine Figur spricht.
""".trimEnd() }
    fun asked(g: CaseGame, s: CaseSaid) = (s.clue?.let { "(Legt etwas auf den Tisch: ${clue(g, it)}.) " }.orEmpty() + s.text.ifBlank { tr("Was sagst du dazu?", "What do you say to this?") }).trim()
    fun talk(g: CaseGame, i: Int, new: CaseSaid): List<ChatMessage> = (g.talk[i].orEmpty().takeLast(KEEP) + new).map { if (it.me) ChatMessage("user", asked(g, it)) else ChatMessage("assistant", it.text) }.dropWhile { it.role == "assistant" }

    // ---- the end
    enum class Grade(val emoji: String, private val de: String, private val en: String, val coins: Int) { PROVEN("⚖️", "Lückenlos bewiesen", "Proven beyond doubt", 60), GUESSED("🎯", "Richtig, aber dünn bewiesen", "Right, but thinly proven", 30), WRONG("🌫️", "Entwischt", "Got away", 10); val title get() = tr(de, en) }
    /** Two threads that lead from real traces to the right person, and not half the board besides. */
    fun grade(g: CaseGame): Grade { if (g.accused != g.culprit) return Grade.WRONG; val mine = g.threads.filterValues { it == g.culprit }.keys; return if (mine.count { it.startsWith("t") } >= 2 && mine.count { !it.startsWith("t") } <= 1) Grade.PROVEN else Grade.GUESSED }
    fun deed(g: CaseGame) = fill(g, g.culprit, part(g, g.culprit).deed)
    fun last(g: CaseGame, player: String) = tr("Alle sind da? Gut. ${name(g, g.accused)}, du warst es.", "Is everybody here? Good. ${name(g, g.accused)}, it was you.")
    /** When nobody can write the scene, it still has an end. */
    fun plain(g: CaseGame): List<TalkLine> { val who = g.cast[g.accused].id; val real = g.cast[g.culprit].id; return listOf(TalkLine(ME, last(g, ""))) + when (grade(g)) {
        Grade.PROVEN -> listOf(TalkLine(who, tr("*schaut lange auf die Fäden an der Wand* Ja. Ich war es.", "*looks at the threads on the wall for a long time* Yes. It was me.")))
        Grade.GUESSED -> listOf(TalkLine(who, tr("*lacht erst, dann nicht mehr* Beweisen kannst du es kaum. Aber es stimmt.", "*laughs at first, then stops* You can hardly prove it. But it is true.")))
        Grade.WRONG -> listOf(TalkLine(who, tr("Ich? *schüttelt den Kopf* Nein. Sieh dich noch einmal um.", "Me? *shakes the head* No. Look around once more.")), TalkLine(real, tr("*steht schon halb in der Tür* So nah dran. Ich war es.", "*already half out of the door* So close. It was me."))) } }
    fun finale(g: CaseGame, cast: List<Character>, player: String, sheet: (Character) -> String, rules: String): String { val f = file(g)!!; val gr = grade(g); val proof = g.threads.filterValues { it == g.accused }.keys.filter { it in found(g) }.map { clue(g, it) }
        return """
Krimiabend, der letzte Akt: $player hat alle versammelt und klagt jemanden an. Schreibe auf ${Prompts.LANG} den Schlagabtausch.
${Prompts.LANG_STYLE}
DER FALL: ${f.hook}
WER WEN SPIELT:
${cast.mapIndexed { i, c -> sheet(c).trim() + " SPIELT: „${f.parts[i].title}“" }.joinToString("\n")}
DIE WAHRHEIT: ${deed(g)}
ANGEKLAGT: ${name(g, g.accused)}. BEWEISE: ${proof.joinToString("; ").ifBlank { "keine, nur ein Gefühl" }}
WIE ES AUSGEHT: ${when (gr) { Grade.PROVEN -> "Die Beweise sitzen. ${name(g, g.accused)} wehrt sich einmal kurz und gesteht dann, mit dem Grund. Ein anderer sagt etwas dazu, das Mitgefühl oder Witz hat."
            Grade.GUESSED -> "Es stimmt, aber die Beweise sind dünn. ${name(g, g.accused)} zerpflückt sie, verplappert sich dann doch und gibt es zu. Jemand staunt, dass das geklappt hat."
            Grade.WRONG -> "Es ist die falsche Person. ${name(g, g.accused)} ist gekränkt und kann es widerlegen. Der LETZTE Beitrag gehört ${name(g, g.culprit)}: schon halb auf dem Weg hinaus, gibt die Tat und den Grund zu, fast stolz, und kommt damit davon." }}
$rules
REGELN:
- Vier bis sechs Redebeiträge von höchstens vier Figuren, je 8 bis 35 Wörter, eigene Stimmen, höchstens eine Geste in *Sternchen* pro Beitrag. Nichts an der Wahrheit ändern, nichts dazuerfinden. $player spricht nicht. Der Letzte schließt den Fall mit einem Satz, der bleibt.
FORMAT: für jeden Beitrag <say who="NAME">Text</say>, sonst nichts.
""".trim() }
    /** Whatever was written, at the end it is out who did it. */
    fun closed(g: CaseGame, lines: List<TalkLine>): List<TalkLine> { val real = g.cast[g.culprit].id; return if (lines.isEmpty() || (if (grade(g) == Grade.WRONG) lines.last().who == real else lines.any { it.who == real })) lines else lines + plain(g).last { it.who == real } }
    fun done(g: CaseGame, now: Long = System.currentTimeMillis()) = CaseDone(g.case, g.culprit, name(g, g.culprit), grade(g).name, now)
    /** Solved with this one as the culprit: there are five to each case. */
    fun solved(p: Profile, case: String): Set<Int> = p.casesDone.filter { it.case == case && it.grade != Grade.WRONG.name }.map { it.culprit }.toSet()
    fun headline(d: CaseDone): Gazette.Item? { val f = CaseFiles.of(d.case) ?: return null; val gr = Grade.entries.firstOrNull { it.name == d.grade } ?: return null; val what = f.what
        return if (gr == Grade.WRONG) Gazette.Item("🌫️", tr("Ungelöst: ${f.title}", "Unsolved: ${f.title}"), tr("Die falsche Person war schon angeklagt, da ging ${d.name} durch die Hintertür. Applaus gab es trotzdem.", "The wrong person already stood accused when ${d.name} left by the back door. There was applause all the same."))
            else Gazette.Item(gr.emoji, tr("Gelöst: ${f.title}", "Solved: ${f.title}"), tr("Wer nahm $what? Es war ${d.name}. ${if (gr == Grade.PROVEN) "Die Beweise hingen an einem roten Faden." else "Bewiesen war wenig, geraten war es gut."}", "Who took $what? It was ${d.name}. ${if (gr == Grade.PROVEN) "The proof hung by a red thread." else "Little was proven, but it was well guessed."}")) }
}
