package app.velthar.game

import app.velthar.data.*

/**
 * What is done stays done: who died, what burned down, which trouble is over. The narrator writes it down once, it never gets lost
 * in a summary, goes along into the sequel, and other adventures of the same world know of it, too.
 */
object Settled {
    private const val MOST = 40; private const val SHOWN = 24; private const val TALES = 4; private const val EACH = 6
    /** One clause of what is noted about somebody: "tot", "† im Turm", "wurde erschlagen"; not "ihr Mann ist tot". */
    private val DEAD = Regex("^(?:†|(?:(?:ist|jetzt|nun|inzwischen|wurde|war|is|now|was) (?:\\p{L}+ )?)*(?:tot|gestorben|verstorben|getötet|erschlagen|erstochen|ermordet|hingerichtet|gefallen|ertrunken|verbrannt|dead|died|killed|slain|murdered|executed|drowned)(?!\\p{L}))", RegexOption.IGNORE_CASE)
    private val FINAL = Regex("(?<!\\p{L})(tot|stirbt|starb|sterben|gestorben|getötet|tötest|erschlagen|erschlägst|ermordet|hingerichtet|leiche|leichnam|(?:ab|nieder|ver)gebrannt|verbrannt|brennt nieder|in flammen|eingestürzt|stürzt ein|zerstört|vernichtet|besiegt|gelöst|geschlossen|gebrochen|dead|dies|died|killed|corpse|burned down|burnt down|in flames|collapsed|destroyed|defeated|solved)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private fun words(t: String) = Regex("\\p{L}{3,}").findAll(t.lowercase()).map { it.value }.toSet()
    private fun clean(t: String) = t.replace(Regex("[<>*|\\s]+"), " ").trim().trim('-', '•', '"', '„', '“', ' ').take(160)

    /** [had] and what is new; the same thing told more fully takes the place of the shorter one. */
    fun merged(had: List<String>, new: List<String>): List<String> { val all = had.toMutableList()
        for (n in new.map(::clean).filter { it.length >= 8 }) { val w = words(n); if (all.any { words(it).containsAll(w) }) continue
            all.removeAll { w.containsAll(words(it)) }; all += n }
        return all.takeLast(MOST) }
    fun dead(about: String) = about.split(Regex("[·;,.(|–]")).any { DEAD.containsMatchIn(it.trim()) }
    fun gone(st: GameState): Set<String> = st.npcs.filterValues(::dead).keys

    /** Everything that is final in [s]. Tales from before this was written down: what their last page says of it. */
    fun of(s: Story): List<String> { val told = gone(s.state).filter { n -> s.state.settled.none { Met.named(it, n) } }.map { tr("$it ist tot", "$it is dead") }
        val old = if (s.state.settled.isNotEmpty()) emptyList() else s.ending?.text.orEmpty().split(Regex("(?<=[.!?…])\\s+")).filter { FINAL.containsMatchIn(it) }.take(3)
        return merged(s.state.settled, told + old) }

    /** How things stand when the sequel begins: the dead are no longer among those one can meet. */
    fun carried(s: Story): GameState = s.state.copy(npcs = s.state.npcs - gone(s.state), relations = s.state.relations.filterKeys { k -> gone(s.state).none { it.equals(k, true) } }, settled = of(s))

    /** What other adventures of this world have left behind; a second try at the same tale starts afresh. */
    fun elsewhere(s: Story, p: Profile): List<String> { if (Dreams.isDream(s) || s.learn.isNotBlank() || GROUP_TAG in s.tags) return emptyList(); val mine = of(s)
        return Paths.lived(p.stories).filter { it.id != s.id && it.worldId == s.worldId && Returns.tale(it) && Paths.root(it) != Paths.root(s) && (it.templateId == null || it.templateId != s.templateId) && it.messages.isNotEmpty() }
            .sortedByDescending { it.lastPlayed }.take(TALES).reversed().flatMap { t -> of(t).takeLast(EACH).filter { f -> mine.none { words(it).containsAll(words(f)) } }.map { "$it (»${t.title}«)" } } }

    /** In a shared adventure nobody keeps a list: every phone reads the same one out of the pages. The first word for who or what it was has to be a name or a thing, not "he". */
    fun together(pages: List<String>): List<String> = merged(emptyList(), pages.flatMap { it.replace(Regex("\\s+"), " ").split(Regex("(?<=[.!?…])\\s+")) }.filter { t -> t.length in 12..220 && !t.trimEnd().endsWith("?") && !SAID.containsMatchIn(t) && FINAL.containsMatchIn(t) && !PERHAPS.containsMatchIn(t) }).takeLast(12)
    private val SAID = Regex("[„“”\"»«]")
    private val PERHAPS = Regex("(?<!\\p{L})(fast|beinahe|wäre|würde|könnte|vielleicht|droht|drohen|nicht|noch nie|kein\\w*|wenn|falls|als ob|almost|nearly|would|could|might|perhaps|not|never|if|unless|as if)(?!\\p{L})", RegexOption.IGNORE_CASE)
    fun togetherNote(pages: List<String>) = together(pages).let { if (it.isEmpty()) "" else "\nSETTLED (it happened in this story and stays so; if two contradict each other, the later one counts): " + it.joinToString(" | ") + "\nThe dead do not turn up alive, what was destroyed stays a ruin, what was solved is no trouble any more." }

    /** Somebody at your side who came back is not dead, whatever was written once. */
    private fun outdated(f: String, comps: List<Character>) = comps.any { !it.dead && f.startsWith(it.name.callName(), true) && Regex("ist tot|gestorben|is dead|died", RegexOption.IGNORE_CASE).containsMatchIn(f) }

    /** For the narrator, on every page. */
    fun note(s: Story, p: Profile, comps: List<Character> = emptyList()): String { val here = of(s).filterNot { outdated(it, comps) }.takeLast(SHOWN); val there = elsewhere(s, p).filterNot { outdated(it, comps) }
        return (if (here.isEmpty()) "" else " | STEHT FEST (in dieser Geschichte endgültig geschehen; widerspricht sich etwas, gilt das Spätere): " + here.joinToString("; ") + ". Tote tauchen nicht lebend auf, Zerstörtes bleibt zerstört (Ruine, Brandgeruch, Baustelle), Gelöstes ist kein Problem mehr. Leute, die davon wissen, reden so darüber.") +
            (if (there.isEmpty()) "" else " | IN DIESER WELT SCHON GESCHEHEN (frühere Abenteuer des Spielers, gilt weiter): " + there.joinToString("; ") + ". Nicht nacherzählen und nie widersprechen; kommt ihr an so einen Ort oder zu solchen Leuten, merkt man es.") + missed(s) }
    /** The last page told of something final and nobody wrote it down: asked for once. */
    private fun missed(s: Story): String { val page = s.messages.lastOrNull { it.role == "assistant" }?.text ?: return ""; val before = s.marks.lastOrNull()?.state?.settled ?: return ""
        return if (before != s.state.settled || !FINAL.containsMatchIn(page)) "" else " | NACHTRAGEN: Ist auf der letzten Seite jemand gestorben, etwas zerstört oder ein Problem endgültig gelöst worden? Dann schreib es jetzt in <state> unter \"settled\"; sonst nicht." }

    const val RULE = "- Endgültiges: Stirbt jemand, brennt oder stürzt etwas ein, ist ein Problem gelöst oder eine Entscheidung gefallen, schreib es sofort in \"settled\" (nur das Neue, je ein kurzer Satz mit Namen und Ort: \"Müller Harn ist tot, erschlagen in der Mühle\", \"Der Brunnen von Graufurt ist wieder sauber\"). Wer stirbt, bekommt in \"npcs\" einen Eintrag, der mit \"tot\" beginnt. Was unter STEHT FEST oder SCHON GESCHEHEN steht, kommt nie zurück, auch nicht unter anderem Namen."

    /** A helper reads it off the whole tale, when the last page came without it or is older than this. */
    fun question() = "Du liest das Ende eines Text-Abenteuers und hältst fest, was danach in dieser Welt für immer gilt. Schreibe auf ${app.velthar.ai.Prompts.LANG}. Antworte NUR mit 2 bis 6 Zeilen, jede beginnend mit \"- \", je höchstens 14 Wörter, immer mit Namen und Ort: " +
        "wer gestorben ist (\"- NAME ist tot, …\"), welches Haus oder welcher Ort zerstört ist, welches Problem gelöst ist, wer gerettet wurde, wer jetzt das Sagen hat. Das Wichtigste zuerst; Tote nie weglassen. Nur, was wirklich geschah; nichts Offenes, keine Stimmung, keine Einleitung."
    fun answer(raw: String): List<String> = raw.lines().map { it.trim() }.filter { Regex("^[-•*–]\\s*\\S").containsMatchIn(it) }.map { clean(it.replace(Regex("^[-•*–]\\s*"), "").replace("*", "")) }.filter { it.length >= 8 }.take(6)
    /** Finished tales of this world that nobody has read for it yet; the sequel's own comes first. */
    fun unread(s: Story, p: Profile): List<Story> = Paths.lived(p.stories).filter { it.id != s.id && it.ending != null && it.state.settled.isEmpty() && it.worldId == s.worldId && Returns.tale(it) }.sortedByDescending { it.ending!!.time }.take(2)

    /** The summary keeps a line of its own for it, in case the narrator forgot. */
    const val HEAD = "ENDGÜLTIG"
    fun harvest(summary: String): List<String> { val lines = summary.lines().map { it.trim().replace(Regex("^[#*\\s]+|[*\\s]+$"), "") }; val at = lines.indexOfFirst { it.startsWith(HEAD, true) }; if (at < 0) return emptyList()
        val body = listOf(lines[at].substring(HEAD.length).replace(Regex("^[*\\s]*:[*\\s]*"), "")) + lines.drop(at + 1).takeWhile { !Regex("^\\p{Lu}{4,}[*\\s]*:.*").matches(it) }
        return body.flatMap { it.split(';') }.map(::clean).filter { it.length >= 8 && FINAL.containsMatchIn(it) } }
}
