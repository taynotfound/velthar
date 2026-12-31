package app.velthar.game

import app.velthar.data.*

/**
 * One step back in an adventure. Every turn remembers what it changed; taking it back undoes exactly that, and leaves
 * alone whatever has changed again since (a gift from a chat, a skill practised elsewhere). The dice stay on the table:
 * whoever makes the same move again gets the same throw.
 */
object Retell {
    /** What the turn that just ended did: [was] and [now] are the profile before and after it, [s] is the story before it. */
    fun turn(was: Profile, now: Profile, s: Story, action: String, roll: Roll?) = Turn(at = s.messages.size, action = action, roll = roll, sheet = s.sheet, state = s.state, options = s.options, summary = s.summary, summarized = s.summarizedCount,
        bag = was.bag, bagNow = now.bag, skills = now.skills.mapNotNull { n -> val b = was.skills.firstOrNull { it.skill == n.skill && it.world == n.world }; if (b == n) null else SkillStep(b ?: n.copy(level = 0, xp = 0), n) },
        people = s.companionIds.mapNotNull { id -> val a = was.characters.firstOrNull { it.id == id }; val b = now.characters.firstOrNull { it.id == id }
            if (a == null || b == null || (a.affection == b.affection && a.inventory == b.inventory && a.milestones == b.milestones && a.dmLocked == b.dmLocked)) null
            else PersonStep(id, b.affection - a.affection, a.inventory, b.inventory, b.milestones - a.milestones.toSet(), a.dmLocked && !b.dmLocked) })

    /** The very first scene can be told anew, but there is nothing before it to go back to. */
    fun mayRetell(s: Story): Boolean { val t = s.turn ?: return false; val m = s.messages.getOrNull(t.at) ?: return false
        return s.ending == null && s.learn.isBlank() && m.role == "user" && m.text == t.action && s.messages.drop(t.at + 1).let { r -> r.any { it.role == "assistant" } && r.none { it.role == "user" } } }
    fun mayTakeBack(s: Story) = mayRetell(s) && s.turn?.action?.startsWith("(") == false

    /** So that the new telling is a new one. The old page is not quoted: small models write it again, and it may not be for everybody's eyes. */
    private val WAYS = listOf(
        "Die Seite beginnt mitten in einer Bewegung oder in einem gesprochenen Satz, nicht mit dem Ort.",
        "Die Seite beginnt mit etwas, das man hört oder riecht, und jemand, der sonst eher schweigt, ergreift das Wort.",
        "Etwas kommt dazwischen, womit niemand rechnet und das zu diesem Ort passt; es verschiebt, worum es gerade geht.",
        "Die Seite ist kürzer und ruhiger und bleibt bei einer einzigen Sache, an der man merkt, was sich verändert hat.")
    /** [near]: two of them are close right now; then the page changes its side, not its step. */
    fun another(s: Story, near: Boolean = false, steered: Boolean = false): String = if (!mayRetell(s)) "" else HEAD + "Handlung und Ausgang einer Probe stehen fest. " +
        if (steered) "" else (if (near) Takes.NEAR.map { it.replace("Diese Antwort", "Diese Seite").replace("{N}", "die Figur") } else WAYS).let { it[(all(s).size - 1).mod(it.size)] } + worn(s)
    private const val HEAD = " | SO WIRD DIESE SEITE ERZÄHLT: "
    /** Only the first few words, and none from a page that is not for everybody. */
    private fun worn(s: Story) = all(s).mapNotNull { v -> v.pages.firstOrNull { it.role == "assistant" && !it.adult }?.text?.trim()?.split(Regex("\\s+"))?.take(4)?.joinToString(" ")?.ifBlank { null } }.distinct().let { l -> if (l.isEmpty()) "" else " Schon verbraucht sind die Anfänge " + l.joinToString(", ") { "„$it …“" } + "; wer dort als Erstes etwas tat oder sagte, tut und sagt diesmal etwas anderes." }
    /** Right behind the move it counts for more than among the notes. */
    fun staged(window: List<ChatMessage>, another: String): List<ChatMessage> { val i = window.indexOfLast { it.role == "user" }; return if (i < 0 || !another.startsWith(HEAD)) window else window.mapIndexed { k, m -> if (k == i) m.copy(text = m.text + "\n\n(" + another.removePrefix(" | ") + ")") else m } }

    const val MOST = 4
    private fun now(s: Story) = PageTake(s.messages.drop(s.turn!!.at), s.turn, s.state, s.sheet, s.options, s.summary, s.summarizedCount, s.marks)
    /** All versions of the last turn as they stand, the oldest first. Only for a story that [mayRetell]. */
    fun all(s: Story): List<PageTake> = if (s.tellings.size < 2) listOf(now(s)) else s.tellings.mapIndexed { i, t -> if (i == s.telling) now(s) else t }
    /** The turn that has just been told again takes its place behind the others. */
    fun joined(s: Story, before: List<PageTake>): Story = if (before.isEmpty() || !mayRetell(s)) s else (before + now(s)).takeLast(MOST).let { s.copy(tellings = it, telling = it.lastIndex) }
    /** Version [i] stands there, with everything it changed; what the one before had changed is undone. */
    fun switched(p: Profile, storyId: String, i: Int): Profile? { val s = p.stories.firstOrNull { it.id == storyId } ?: return null; if (!mayRetell(s)) return null; val l = all(s); if (i !in l.indices || i == s.telling) return null
        return redone(undone(p, storyId) ?: return null, storyId, l, i) }
    /** The player takes back what they said, not only how it went on: whatever they asked for in it is gone, too (another version of the page keeps it). */
    fun takenBack(p: Profile, storyId: String): Profile? { val s = p.stories.firstOrNull { it.id == storyId } ?: return null; val t = s.turn ?: return null; val before = s.messages.getOrNull(t.at - 1)?.text.orEmpty()
        return undone(p, storyId)?.let { u -> u.copy(characters = u.characters.map { if (it.id in s.companionIds) it.copy(limits = Limits.unasked(it.limits, t.action, before)) else it }) } }
    /** From before the turn to after it: version [i] of [l]. The opposite of [undone], and just as careful about what has changed since. */
    fun redone(p: Profile, storyId: String, l: List<PageTake>, i: Int): Profile { val x = l[i]; val t = x.turn
        val bag = if (p.bag == t.bag) t.bagNow else { val got = Items.added(t.bag, t.bagNow); val gone = Items.removed(t.bag, t.bagNow); val left = p.bag.filterNot { b -> gone.any { Items.same(it, b) } }; left + got.filter { g -> left.none { Items.same(it, g) } } }
        val fresh = t.skills.filter { st -> st.was.level == 0 && st.was.xp == 0 && p.skills.none { it.skill == st.now.skill && it.world == st.now.world } }.map { it.now }
        return p.copy(inventory = bag, itemNotes = Items.carryNotes(p.itemNotes, bag), skills = p.skills.map { k -> t.skills.firstOrNull { it.was == k }?.now ?: k } + fresh,
            stories = p.stories.map { s -> if (s.id != storyId) s else s.copy(messages = s.messages.take(t.at) + x.pages, state = x.state, sheet = x.sheet, options = x.options, summary = x.summary, summarizedCount = x.summarized, marks = x.marks, turn = t, tellings = if (l.size > 1) l else emptyList(), telling = if (l.size > 1) i else 0) },
            characters = p.characters.map { ch -> val y = t.people.firstOrNull { it.id == ch.id } ?: return@map ch
                ch.copy(affection = (ch.affection + y.warmer).coerceIn(-100, 100), inventory = if (ch.inventory == y.had) y.hadNow else ch.inventory, milestones = (ch.milestones + y.milestones).distinct(), dmLocked = ch.dmLocked && !y.opened) }) }

    fun undone(p: Profile, storyId: String): Profile? { val s = p.stories.firstOrNull { it.id == storyId } ?: return null; if (!mayRetell(s)) return null; val t = s.turn!!
        val bag = if (p.bag == t.bagNow) t.bag else { val got = Items.added(t.bag, t.bagNow); val gone = Items.removed(t.bag, t.bagNow); val left = p.bag.filterNot { b -> got.any { Items.same(it, b) } }; left + gone.filter { g -> left.none { Items.same(it, g) } } }
        val back = s.copy(messages = s.messages.take(t.at), asides = s.asides.filter { it.at <= t.at }, marks = s.marks.filter { it.at < t.at }, state = t.state, sheet = t.sheet, options = t.options, summary = t.summary, summarizedCount = t.summarized, turn = null, tellings = emptyList(), telling = 0, laid = (s.laid + listOfNotNull(t.roll?.let { Laid(t.action, it) })).distinctBy { it.action }.takeLast(8))
        return p.copy(inventory = bag, itemNotes = Items.carryNotes(p.itemNotes, bag), stories = p.stories.map { if (it.id == storyId) back else it },
            skills = p.skills.mapNotNull { k -> val st = t.skills.firstOrNull { it.now == k }; when { st == null -> k; st.was.level == 0 && st.was.xp == 0 -> null; else -> st.was } },
            characters = p.characters.map { ch -> val x = t.people.firstOrNull { it.id == ch.id } ?: return@map ch
                ch.copy(affection = (ch.affection - x.warmer).coerceIn(-100, 100), inventory = if (ch.inventory == x.hadNow) x.had else ch.inventory, milestones = ch.milestones - x.milestones.toSet(), dmLocked = ch.dmLocked || (x.opened && p.chats.none { c -> c.characterId == ch.id && c.messages.isNotEmpty() })) }) }
}
