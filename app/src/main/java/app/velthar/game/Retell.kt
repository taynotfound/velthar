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

    /** So that the new telling is a new one. */
    fun another(s: Story) = s.turn?.let { t -> s.messages.drop(t.at + 1).firstOrNull { it.role == "assistant" } }?.let { " | ANDERE FASSUNG: Der Spieler will diese Szene anders erzählt haben. Gleiche Handlung und gleicher Ausgang einer Probe, aber ein anderer Einstieg, andere Einzelheiten und eine andere Wendung als in: \"" + it.text.replace("\n", " ").take(420) + "\"" }.orEmpty()

    fun undone(p: Profile, storyId: String): Profile? { val s = p.stories.firstOrNull { it.id == storyId } ?: return null; if (!mayRetell(s)) return null; val t = s.turn!!
        val bag = if (p.bag == t.bagNow) t.bag else { val got = Items.added(t.bag, t.bagNow); val gone = Items.removed(t.bag, t.bagNow); val left = p.bag.filterNot { b -> got.any { Items.same(it, b) } }; left + gone.filter { g -> left.none { Items.same(it, g) } } }
        val back = s.copy(messages = s.messages.take(t.at), asides = s.asides.filter { it.at <= t.at }, marks = s.marks.filter { it.at < t.at }, state = t.state, sheet = t.sheet, options = t.options, summary = t.summary, summarizedCount = t.summarized, turn = null, laid = (s.laid + listOfNotNull(t.roll?.let { Laid(t.action, it) })).distinctBy { it.action }.takeLast(8))
        return p.copy(inventory = bag, itemNotes = Items.carryNotes(p.itemNotes, bag), stories = p.stories.map { if (it.id == storyId) back else it },
            skills = p.skills.mapNotNull { k -> val st = t.skills.firstOrNull { it.now == k }; when { st == null -> k; st.was.level == 0 && st.was.xp == 0 -> null; else -> st.was } },
            characters = p.characters.map { ch -> val x = t.people.firstOrNull { it.id == ch.id } ?: return@map ch
                ch.copy(affection = (ch.affection - x.warmer).coerceIn(-100, 100), inventory = if (ch.inventory == x.hadNow) x.had else ch.inventory, milestones = ch.milestones - x.milestones.toSet(), dmLocked = ch.dmLocked || (x.opened && p.chats.none { c -> c.characterId == ch.id && c.messages.isNotEmpty() })) }) }
}
