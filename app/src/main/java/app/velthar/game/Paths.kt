package app.velthar.game

import app.velthar.data.*
import kotlin.math.abs

/**
 * What if? From any page of an adventure another path can branch off: an adventure of its own that shares the pages up to
 * there, while the old one stays as it is. How things stood back then comes from [Mark]s, one for each turn, thinned out
 * with time; where there is none, only what the pages up to there speak of is kept, so that nobody knows the future.
 */
object Paths {
    private const val MOST = 24; private const val FRESH = 8; private const val DEJA_VU = 3

    /** Remembers how [s] stood before the turn that is just ending. */
    fun marked(s: Story): List<Mark> { val m = (s.marks.filter { it.at < s.messages.size } + Mark(s.messages.size, s.state.copy(inventory = emptyList()), s.options, s.summary, s.summarizedCount)).toMutableList()
        while (m.size > MOST) m.removeAt((1 until m.size - FRESH).minBy { m[it + 1].at - m[it - 1].at })
        return m }

    /** What was done on page [i], if something was. */
    fun chosen(s: Story, i: Int): ChatMessage? = s.messages.drop(i + 1).firstOrNull { it.role != "image" }?.takeIf { it.role == "user" }
    /** Lessons follow their course, and a visit is a place, not a tale. */
    fun may(s: Story, i: Int) = s.learn.isBlank() && s.tags.none { it.startsWith(Travel.tag("")) } && s.messages.getOrNull(i)?.role == "assistant" && chosen(s, i) != null

    fun root(s: Story) = s.from?.root ?: s.id
    /** All paths of the same tale, the first one first. */
    fun of(s: Story, all: List<Story>) = all.filter { root(it) == root(s) }.sortedBy { it.from?.time ?: 0L }
    /** Of every tale only the path played last: that is how it happened, for everybody who remembers it. */
    fun lived(all: List<Story>): List<Story> { if (all.none { it.from != null }) return all; val last = all.groupBy { root(it) }.mapValues { (_, p) -> p.maxBy { it.lastPlayed }.id }; return all.filter { last[root(it)] == it.id } }
    fun fork(s: Story, i: Int, all: List<Story>, now: Long = System.currentTimeMillis()): Story? { if (!may(s, i)) return null
        val at = i + 1; val then = chosen(s, i)!!; val pages = s.messages.take(at); val mark = s.marks.lastOrNull { it.at <= at }; val exact = mark?.takeIf { it.at == at }
        val told = pages.joinToString("\n") { it.text }; fun <T> Map<String, T>.known() = filterKeys { k -> k.split(' ').any { it.length > 2 && told.contains(it, true) } }
        val base = mark?.state ?: s.state.copy(quests = emptyList(), knowledge = emptyList(), obligations = emptyList(), threads = emptyList(), recentXp = emptyList(), beat = "", act = (pages.maxOfOrNull { it.opens?.act ?: 1 } ?: 1).coerceAtLeast(1), health = "unverletzt", npcs = s.state.npcs.known(), relations = s.state.relations.known(), factions = s.state.factions.known(), reputation = s.state.reputation.known())
        val here = pages.lastOrNull { it.place != null }?.place; val state = if (exact != null || here == null) base else base.copy(location = here.place, time = here.time, weather = here.weather)
        val past = mark?.takeIf { it.summary.isNotBlank() && it.summarized <= at }
        val left = exact?.options.orEmpty().filter { Checks.split(it).second.trim() != then.text.trim() }
        val name = all.firstOrNull { it.id == root(s) }?.title ?: s.title.replace(Regex(" · (Weg|path) \\d+$"), "")
        val n = of(s, all).maxOfOrNull { it.from?.n ?: 1 } ?: 1
        return Story(title = "$name · " + tr("Weg", "path") + " ${n + 1}", worldId = s.worldId, genre = s.genre, companionIds = s.companionIds, villageId = s.villageId, hook = s.hook, messages = pages, options = if (left.size >= 2) left else exact?.options.orEmpty(), state = state,
            summary = past?.summary.orEmpty(), summarizedCount = past?.summarized ?: 0, lastPlayed = now, userCreated = s.userCreated, templateId = s.templateId ?: Templates.storyOf(s)?.id, tags = s.tags - GROUP_TAG, sharedBag = s.sharedBag, asides = s.asides.filter { it.at <= at }, hunches = s.hunches.filter { it.at <= at }, marks = s.marks.filter { it.at < at },
            ended = true,      // the coins and the keepsake of an ending belong to the first path
            laid = listOfNotNull(then.roll?.let { Laid(then.text, it) }), from = Branch(root(s), s.id, at, n + 1, then.text.take(300), now)) }

    /** The narrator must not slip back into the old tale; a breath of having been here before is welcome. */
    fun note(s: Story): String { val f = s.from ?: return ""; val since = s.messages.drop(f.at).count { it.role == "user" }; if (since > DEJA_VU) return ""
        return " | ANDERER WEG: An dieser Stelle hat der Spieler in einer anderen Fassung dies getan: \"${f.was.replace("\n", " ")}\". Das ist hier NIE geschehen, niemand weiß davon. Erzähle ehrlich, was aus der neuen Wahl folgt, mit anderen Folgen als damals." + if (since == DEJA_VU - 1) " Ein einziger kurzer Hauch von Déjà-vu ist erlaubt." else "" }

    /** Where it could have gone otherwise: the pages with the weightiest decisions, in the order they came. */
    fun crossroads(s: Story, most: Int = 3): List<Int> = s.messages.indices.filter { may(s, it) && chosen(s, it)?.text?.startsWith("(") == false }.map { i -> val did = (i + 1 until s.messages.size).first { s.messages[it].role != "image" }; val after = s.messages.drop(did + 1).firstOrNull { it.role == "assistant" }
            val roll = s.messages[did].roll?.let { Checks.end(it) }
            i to ((if (roll == Checks.End.FUMBLE) 4 else if (roll != null) 1 + (if (!roll.good) 2 else 0) else 0) + (after?.bond?.values?.sumOf { abs(it) } ?: 0) + (after?.rep?.values?.sumOf { abs(it) } ?: 0) / 4 + (if (after?.milestone != null) 3 else 0) + (if (after?.meLost?.isNotEmpty() == true) 1 else 0)) }
        .filter { it.second > 0 }.sortedByDescending { it.second }.take(most).map { it.first }.sorted()
}
