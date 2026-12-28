package app.velthar.game

import app.velthar.ai.Prompts
import app.velthar.data.*

/**
 * The other way round: you tell the adventure, and one of your companions plays it. You say what happens, they say what they
 * do; when it gets risky the die decides, and what comes of it is yours again. One message a turn.
 */
object Telling {
    const val LONGEST = 900; const val LEAST = 3; private const val KEEP = 20; private const val BONUS = 3
    fun key(id: String) = "told:$id"
    /** A beginning for those who don't know how: title, and the first lines. */
    val BEGINNINGS: List<Pair<Pair<String, String>, Pair<String, String>>> = listOf(
        ("Die Tür im Keller" to "Du wachst in einer Höhle auf. Vor dir steht eine Tür ohne Klinke, und dahinter summt jemand dein Lieblingslied.") to ("The Door in the Cellar" to "You wake up in a cave. In front of you is a door without a handle, and behind it somebody is humming your favourite song."),
        ("Der falsche Koffer" to "In der Taverne greifst du nach deinem Koffer. Es ist nicht deiner. Er tickt, und drei Leute an der Theke sehen dich an.") to ("The Wrong Suitcase" to "In the tavern you reach for your suitcase. It isn't yours. It ticks, and three people at the bar are looking at you."),
        ("Der Wald zählt mit" to "Du gehst seit einer Stunde durch den Wald. Auf jedem Baum steht eine Zahl, und sie werden kleiner.") to ("The Forest Is Counting" to "You have been walking through the forest for an hour. There is a number on every tree, and they are getting smaller."),
        ("Ein Schiff ohne Namen" to "Nachts legt im Hafen ein Schiff an, das keinen Namen trägt. Die Laufplanke wird ausgefahren. Genau vor deine Füße.") to ("A Ship Without a Name" to "At night a ship without a name puts in at the harbour. The gangway comes down. Right at your feet."),
        ("Der höfliche Drache" to "Auf dem Marktplatz sitzt ein Drache und wartet geduldig, bis er an der Reihe ist. Alle sind weggelaufen, nur du nicht.") to ("The Polite Dragon" to "A dragon is sitting in the market square, patiently waiting its turn. Everybody has run away except you."))
    fun beginnings(day: Long, n: Int = 3) = (0 until n).map { i -> BEGINNINGS[Math.floorMod(day * 2 + i, BEGINNINGS.size.toLong()).toInt()].let { if (Lang.en) it.second else it.first } }

    fun turns(t: ToldTale) = t.lines.count { it.role == "assistant" }
    fun mayEnd(t: ToldTale) = t.closing.isBlank() && turns(t) >= LEAST && t.lines.lastOrNull()?.role == "assistant"
    fun running(p: Profile): ToldTale? = p.told.lastOrNull { it.closing.isBlank() }
    fun title(words: String, begun: List<Pair<String, String>> = BEGINNINGS.flatMap { listOf(it.first, it.second) }) = begun.firstOrNull { it.second == words.trim() }?.first
        ?: words.replace("*", "").trim().split(Regex("(?<=[.!?…])\\s|\\n")).first().let { if (it.length <= 34) it.trimEnd('.', '!', ',') else it.take(34).substringBeforeLast(' ') + " …" }
    /** Everything you told so far, the newest last: the picture shows the last place you spoke of. */
    fun places(t: ToldTale) = t.lines.filter { it.role == "user" }.map { it.text }.reversed()
    fun kept(have: List<ToldTale>, t: ToldTale) = (have.filter { it.id != t.id } + t).takeLast(KEEP)

    fun system(c: Character, sheet: String, player: String, rules: String): String { val n = c.name.callName(); val pet = c.kindOf == Kind.PET; return """
Verkehrte Rollen: $player erzählt ein Abenteuer und ist Erzähler und Spielleiter. DU bist ${c.name} und SPIELST darin mit, als du selbst. Schreibe auf ${Prompts.LANG}.
${Prompts.LANG_STYLE}
$sheet
$rules
SO SPIELST DU:
- Du sagst nur, was $n tut, sagt und dabei denkt: 15 bis 55 Wörter, Ich-Form, Gegenwart, wörtliche Rede in Anführungszeichen. ${if (pet) "$n ist ein Tier und spricht nicht: Handlungen, Laute und ein Gedanke in Tierlogik." else "In der Stimme von $n, mit seinen Schwächen."}
- Was in der Welt geschieht, wer auftritt, was sich hinter Türen befindet und wie etwas ausgeht, erzählt NUR $player. Du erfindest keine Orte, Funde, Gegner oder Antworten anderer Figuren und beschreibst nie, ob dein Vorhaben gelingt.
- Nimm auf, was gerade erzählt wurde, und mach etwas Bestimmtes daraus: Du entscheidest dich, statt zu fragen, was du tun sollst. $n will in diesem Abenteuer etwas, ist eigensinnig, macht Fehler, hat manchmal einen albernen Plan.
- Höchstens in jeder dritten Antwort eine Frage an den Erzähler, und dann eine genaue („Wie riecht es?“). Kein Lob für die Geschichte, kein Aussteigen aus dem Spiel.
- Ist dein Vorhaben wirklich riskant, häng eine Probe an: <probe>Fähigkeit leicht|mittel|schwer</probe>, etwa <probe>Heimlichkeit mittel</probe>. Höchstens in jeder zweiten Antwort. Der Würfel fällt danach; hier steht nie, wie es ausgeht.
FORMAT, genau so:
<move>was $n tut</move>
<probe>…</probe> (nur wenn riskant)
<ideas>…|…|…</ideas> drei kurze Sätze, die $player als ERZÄHLER als Nächstes schreiben könnte, jeder höchstens 18 Wörter, aus Erzählersicht mit „du“ an $n: eine Wendung, eine Begegnung, etwas Komisches. Steht eine Probe da, müssen sie für jeden Ausgang passen.
""".trim() }

    /** The tale as a talk: what was rolled stands with the move it belongs to. */
    fun talk(t: ToldTale): List<ChatMessage> { val shown = t.lines.takeLast(18); val left = t.lines.size - shown.size
        return shown.mapIndexed { i, m -> if (m.role == "assistant") m.copy(text = "<move>${m.text}</move>", roll = null) else { val before = t.lines.getOrNull(left + i - 1)?.roll
            m.copy(text = (if (i == 0 && left > 0) "(BISHER: " + t.lines.take(left).filter { it.role == "user" }.joinToString(" ") { it.text.replace("\n", " ").take(140) }.takeLast(1400) + ")\n" else "") +
                (if (before != null) "(Der Würfel zu ${before.skill}: ${Checks.end(before).told.substringBefore(':')})\n" else "") + m.text) } }.dropWhile { it.role == "assistant" } }

    data class Move(val text: String, val roll: Roll?, val ideas: List<String>)
    private fun tag(raw: String, n: String) = Regex("<$n>(.*?)(?:</$n>|$)", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)).find(raw)?.groupValues?.get(1)?.trim()
    fun read(raw: String, c: Character, random: kotlin.random.Random = kotlin.random.Random.Default): Move? {
        val said = tag(raw, "move")?.let { Regex("<\\w+>").split(it).first() } ?: Regex("<(probe|ideas)>.*", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)).replace(raw, "")
        val text = Asides.clean(said, c); if (text.length < 3) return null
        val check = tag(raw, "probe")?.let { Checks.split("[$it] x").first }
        val ideas = tag(raw, "ideas").orEmpty().split('|', '\n').map { it.trim().trim('-', '•', '"', '„', '“', ' ') }.filter { it.length in 6..180 }.distinct().take(3)
        return Move(text, check?.let { Roll(it.skill, random.nextInt(1, 21), BONUS, it.hard.need) }, ideas) }

    fun endSystem(c: Character, sheet: String, player: String, rules: String): String { val n = c.name.callName(); return """
$player hat ein Abenteuer erzählt, und ${c.name} hat darin gespielt. Jetzt ist es vorbei. Schreibe auf ${Prompts.LANG}.
${Prompts.LANG_STYLE}
$sheet
$rules
Schreib zwei Dinge:
<move>Was $n am Ende tut und dann zu $player sagt, 40 bis 90 Wörter, Ich-Form, in der Stimme von $n. Ein letztes Bild aus der Geschichte, dann ein ehrliches Wort dazu: die eine Stelle, die $n nicht loslässt, und etwas, das $n dem Erzähler übel nimmt. Kein allgemeines Lob.</move>
<memory>Ein Satz, höchstens 28 Wörter, Ich-Form: woran $n sich erinnert. Es war eine Geschichte, die $player erzählt hat, kein echtes Ereignis.</memory>
""".trim() }
    fun memory(raw: String, t: ToldTale): String = tr("Du hast mir »${t.title}« erzählt, und ich habe gespielt. ", "You told me \"${t.title}\" and I played it. ") + tag(raw, "memory").orEmpty().replace(Regex("<[^>]+>|\\s+"), " ").trim().take(240)
}
