package app.velthar.game

import app.velthar.data.*

/**
 * Somebody you know. Whoever mattered to you in an adventure that is over can cross your way once more in a later one of
 * the same world: with a life since, a memory of you and a reason to be there. Everybody returns only once.
 */
object Returns {
    private const val FIRST = 4; private const val LAST = 8      // moves of the player: settled in, but not yet at the climax
    /** [name] of the finished adventure [from]; [scene] is what they last had to do with you. */
    class Guest(val from: Story, val name: String, val about: String, val bond: String, val scene: String, val mates: List<String> = emptyList())

    private val GONE = Regex("(?<!\\p{L})(tot|tote[rsn]?|gestorben|stirbt|starb|verstorben|leiche|begraben|dead|died|dies|killed|corpse|buried)(?!\\p{L})|†", RegexOption.IGNORE_CASE)
    private val CALLED = Regex("^(der|die|das|ein|eine|einer|the|an?)\\s", RegexOption.IGNORE_CASE)
    internal fun tale(s: Story) = s.coup == null && s.learn.isBlank() && !Dreams.isDream(s) && s.tags.none { it.startsWith(Travel.tag("")) || it == GROUP_TAG }
    private fun sentences(t: String) = t.replace(Regex("[*_#]"), "").replace(Regex("\\s+"), " ").split(Regex("(?<=[.!?…][“\"«]?)\\s+"))
    private fun lives(s: Story, name: String) = listOf(s.state.npcs[name].orEmpty(), s.state.relations.entries.firstOrNull { it.key.equals(name, true) }?.value.orEmpty()).none(GONE::containsMatchIn) && s.state.settled.none { Met.named(it, name) && GONE.containsMatchIn(it) } &&
        (s.messages.takeLast(8).filter { it.role == "assistant" }.map { it.text } + s.ending?.text.orEmpty()).flatMap(::sentences).none { Met.named(it, name) && GONE.containsMatchIn(it) }

    /** Who turns up on the next page of [s]; null = nobody this time. */
    fun due(s: Story, p: Profile): Guest? {
        if (!tale(s) || s.ending != null || s.state.act >= 3 || s.messages.any { it.known != null }) return null
        if (s.messages.count { it.role == "user" && !it.text.startsWith("(") } !in FIRST..LAST || Echoes.due(s) != null) return null
        val back = p.stories.flatMap { t -> t.messages.mapNotNull { it.known } }.map { it.story to it.name }.toSet()
        val here = s.state.npcs.keys + s.companionIds.mapNotNull { id -> p.characters.firstOrNull { it.id == id }?.name }; val pages = s.messages.joinToString("\n") { it.text } + s.hook + s.summary
        // The adventure that ended last comes first; in it, whoever you had most to do with.
        return Paths.lived(p.stories).filter { it.id != s.id && it.ending != null && it.worldId == s.worldId && tale(it) && Paths.root(it) != Paths.root(s) }.sortedByDescending { it.ending!!.time }.firstNotNullOfOrNull { o ->
            val friends = Met.kept(o, p).keys
            Met.people(o, p).map { it.first }.filter { n -> !CALLED.containsMatchIn(n) && n !in friends && (o.id to n) !in back && here.none { h -> h.callName().equals(n.callName(), true) } && !Met.named(pages, n) && lives(o, n) }
                .map { n -> val bond = o.state.relations.entries.firstOrNull { it.key.equals(n, true) }?.value.orEmpty(); Triple(n, bond, (if (bond.isBlank()) 0 else 3) + o.messages.count { it.role == "assistant" && Met.named(it.text, n) }.coerceAtMost(6)) }
                .filter { it.third >= 2 }.maxByOrNull { it.third }?.let { (n, bond, _) -> Guest(o, n, Met.about(o, n), bond, Met.scenes(o, n, 2).takeLast(700), o.companionIds.filter { it in s.companionIds }.mapNotNull { id -> p.characters.firstOrNull { it.id == id }?.name?.callName() }) } }
    }

    fun note(g: Guest?): String = if (g == null) "" else " | ALTE BEKANNTSCHAFT: Im früheren, abgeschlossenen Abenteuer »${g.from.title}« hatte der Spieler mit ${g.name} zu tun (${g.about.ifBlank { "Nebenfigur" }}${if (g.bond.isBlank()) "" else "; Verhältnis: ${g.bond}"}). Zuletzt: »${g.scene.replace('\n', ' ')}«" +
        (g.from.ending?.text?.takeIf { it.isNotBlank() }?.let { " So ging es damals aus: »${it.replace('\n', ' ').take(400)}«" } ?: "") +
        " Lass ${g.name} in DIESER Szene auftauchen, als Teil der Antwort auf seinen Zug: mit einem eigenen Grund, hier zu sein, und mit etwas, das sich seither verändert hat. ${g.name} erkennt den Spieler und lässt EIN bestimmtes Detail von damals fallen, ohne die alte Geschichte nachzuerzählen, und kann ihm jetzt helfen, schaden oder etwas verraten. " +
        (if (g.mates.isEmpty()) "" else "${g.mates.joinToString(" und ")} ${if (g.mates.size == 1) "war" else "waren"} damals dabei und ${if (g.mates.size == 1) "erkennt" else "erkennen"} ${g.name} auch. ") +
        "Der laufende Konflikt bleibt der Konflikt; niemand muss mitkommen. Trag ${g.name} in \"npcs\" ein. Ist die Person an diesem Ort ganz unmöglich, kommt stattdessen eine Nachricht oder ein Gegenstand von ihr, mit Namen."

    /** What the page keeps, if they really came. */
    fun of(g: Guest?, page: String): Acquaintance? = g?.takeIf { Met.named(page, it.name) }?.let { Acquaintance(it.from.id, it.name, it.from.title) }

    /** One tale as those who were there remember it: where, what, whom they met again, and how it ended or where it stands. */
    private fun recalled(s: Story): String { fun tail(t: String, n: Int) = t.replace(Regex("\\s+"), " ").trim().let { if (it.length <= n) it else "…" + it.takeLast(n) }
        val end = s.ending
        return s.title + (s.state.location.takeIf { it.isNotBlank() }?.let { " – zuletzt in $it" } ?: "") + (s.summary.takeIf { it.isNotBlank() }?.let { ": " + it.take(300) } ?: "") +
            (s.messages.mapNotNull { it.known }.lastOrNull()?.let { " – Unterwegs traft ihr ${it.name} aus »${it.title}« wieder" } ?: "") +
            (if (end != null) " – VORBEI, so ging es aus (${end.title}): ${tail(end.text, 260)}" else s.messages.lastOrNull { it.role == "assistant" }?.let { " – Zuletzt: ${tail(it.text, 220)}" } ?: "") }
    /** The same for a talk of several: the two tales played last that anybody at the table was in, and who that was. */
    fun atTheTable(members: List<Character>, p: Profile): String = Paths.lived(p.stories).filter { s -> s.messages.isNotEmpty() && members.any { it.id in s.companionIds } }.sortedBy { it.lastPlayed }.takeLast(2).takeIf { it.isNotEmpty() }
        ?.joinToString("\n", "GEMEINSAME ABENTEUER MIT DEM SPIELER (das letzte ist das neueste; nur daraus erinnern, nichts dazuerfinden):\n") { s -> "- DABEI: ${members.filter { it.id in s.companionIds }.joinToString { it.name }}. ${recalled(s)}" }
        ?.plus("\nWer dabei war, erzählt davon und neckt die anderen damit; wer nicht dabei war, fragt nach, spottet oder ist neidisch.").orEmpty()
    /** For the chat: what [c] went through with the player, the tales played last; how it ended, or where you are now, and who turned up again. */
    fun shared(c: Character, p: Profile): String =
        Paths.lived(p.stories).filter { c.id in it.companionIds && it.messages.isNotEmpty() }.sortedBy { it.lastPlayed }.takeLast(3).takeIf { it.isNotEmpty() }?.joinToString(" | ", "GEMEINSAME ABENTEUER (${c.name} war dabei und erinnert sich; darauf natürlich Bezug nehmen, nichts dazuerfinden; das letzte ist das neueste): ") { recalled(it) }.orEmpty()
}
