package app.velthar.game

import app.velthar.ai.Prompts
import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class DreamsTest {
    private val ys = Templates.companion("ysolde")!!.toCharacter().copy(affection = 40, memories = listOf("Der Spieler hat mir auf der Brücke den Schal zurückgegeben."))
    private val p = Profile(characters = listOf(ys)); private val now = 1_790_000_000_000L
    private fun a(t: String) = ChatMessage("assistant", t, time = now); private fun u(t: String) = ChatMessage("user", t, time = now)
    @Test fun onlyAtNightAndOnlyForFriends() { assertTrue(Dreams.may(ys, p, now, 22)); assertTrue(Dreams.may(ys, p, now, 3)); assertFalse(Dreams.may(ys, p, now, 14)); assertFalse(Dreams.may(ys.copy(affection = 5), p, now, 22)); assertFalse(Dreams.may(ys.copy(dead = true), p, now, 22)) }
    @Test fun oneDreamANight() { val s = Dreams.story(ys, "velthar", emptyList(), now).let { it.copy(messages = listOf(u("(Starte.)")), ending = Ending("Wach")) }; val had = p.copy(stories = listOf(s)); assertFalse(Dreams.may(ys, had, now + 3_600_000, 23)); assertTrue(Dreams.may(ys, had, now + 24 * 3_600_000L, 23))
        assertFalse("the last one is still open", Dreams.may(ys, p.copy(stories = listOf(s.copy(ending = null))), now + 48 * 3_600_000L, 23)) }
    @Test fun sayGoodNight() { assertTrue(Dreams.calls(listOf(u("Gute Nacht."), a("Gute Nacht. Mach das Licht aus.")), 21)); assertFalse(Dreams.calls(listOf(u("Was kostet das Brot?"), a("Zu viel.")), 21)); assertTrue(Dreams.calls(listOf(u("Was kostet das Brot?"), a("Zu viel.")), 0)); assertFalse("they answer first", Dreams.calls(listOf(a("Na?"), u("Gute Nacht.")), 21)) }
    @Test fun everyNightAnother() { val five = (0..4).map { Dreams.story(ys, "velthar", emptyList(), now + it * 86_400_000L) }; assertEquals(5, five.map { it.title }.toSet().size); five.forEach { s -> assertEquals(ys.id, Dreams.dreamer(s)); assertFalse(s.hook, "%s" in s.hook); assertTrue("Schal" in s.hook); assertNotNull(s.state.location, app.velthar.ui.roomFor(s.state.location)) }
        assertNotEquals(five[0].title, Dreams.story(ys, "velthar", listOf(five[0].title), now).title) }
    @Test fun aDreamIsShort() { var s = Dreams.story(ys, "velthar", emptyList(), now); val acts = mutableListOf<Int>(); for (i in 1..4) { s = s.copy(messages = s.messages + u("Zug $i")); s = s.copy(state = s.state.copy(act = Journey.act(s, 1)), messages = s.messages + a("Seite")); acts += s.state.act; assertEquals(i == 4, Endings.ripe(s)) }; assertEquals(listOf(1, 2, 2, 3), acts)
        assertTrue("Morgen drückt" in Dreams.note(s)); assertEquals("", Dreams.note(s.copy(tags = emptyList()))); assertEquals("", Journey.pace(s)); assertTrue("AUFWACHEN" in Endings.prompt(s, Prompts.BUILTIN_WORLDS.first(), listOf(ys), dreamer = ys)); assertFalse("AUFWACHEN" in Endings.prompt(s, Prompts.BUILTIN_WORLDS.first(), listOf(ys))) }
    @Test fun dreamingOnStaysADream() { val s = Dreams.story(ys, "velthar", emptyList(), now).copy(ending = Ending("Wach", next = "Das Buch steht wieder da.")); val n = Endings.sequel(s); assertTrue(Dreams.isDream(n)); assertEquals(s.state.time, n.state.time); assertEquals(s.state.weather, n.state.weather) }
    @Test fun dreamsOfLonging() { val open = Profile(grownUp = 1, filters = Filters(fsk = 18, romance = 3)); val near = ys.copy(affection = 80); val d = 86_400_000L; val nights = (0..7).filter { Dreams.warm(near, open, now + it * d) }; assertEquals(4, nights.size)
        val told = nights.map { Dreams.story(near, "velthar", emptyList(), now + it * d, warm = true) }; assertEquals(4, told.map { it.title }.toSet().size); told.forEach { s -> assertFalse("%s" in s.hook); assertTrue("Sehnsucht" in s.hook && "Ein Nein gilt" in s.hook); assertNotNull(s.state.location, app.velthar.ui.roomFor(s.state.location)); assertFalse(Grown.claimed(listOf(ChatMessage("system", s.hook)))) }
        for (n in 0..1) { val t = now + n * d; assertFalse(Dreams.warm(ys, open, t)); assertFalse(Dreams.warm(near, open.copy(grownUp = 0), t)); assertFalse(Dreams.warm(near, open.copy(filters = open.filters.copy(romance = 2)), t)); assertFalse(Dreams.warm(near, Grown.cast(open, listOf(near), listOf(u("Ich bin 15."))), t)) } }
    @Test fun theMorningAfter() { val d = 86_400_000L; val open = Profile(grownUp = 1, filters = Filters(fsk = 18, romance = 3)); val near = ys.copy(affection = 80); val all = (0..7).map { Dreams.story(near, "velthar", emptyList(), now + it * 2 * d, warm = true, wish = "Flüstern") }
        assertEquals(8, all.map { it.title }.toSet().size); all.forEach { assertNotNull(it.state.location, app.velthar.ui.roomFor(it.state.location)); assertFalse("%s" in it.hook); assertTrue("Flüstern" in it.hook) }
        val s = all[0].copy(ending = Ending("Wach", "Der Handschuh lag noch da.", time = now)); val p = open.copy(stories = listOf(s)); assertEquals(s, Dreams.lately(p, near, now + 1000)); assertNull(Dreams.lately(p, near, now + 3 * d)); assertNull(Dreams.lately(p.copy(grownUp = 0), near, now + 1000)); assertNull(Dreams.lately(p.copy(filters = p.filters.copy(romance = 2)), near, now + 1000)); assertNull(Dreams.lately(open.copy(stories = listOf(Dreams.story(near, "velthar", emptyList(), now).copy(ending = s.ending))), near, now + 1000))
        fun t(vararg l: String) = l.mapIndexed { i, x -> u(x).copy(time = now + i + 1) }
        assertEquals(Dreams.Morning.SHY, Dreams.morning(s, t("Guten Morgen."))); assertNull(Dreams.morning(s, t("Hallo.", "Kaffee?", "Und sonst?"))); assertEquals(Dreams.Morning.ASKED, Dreams.morning(s, t("Morgen.", Dreams.ask()))); assertEquals(Dreams.Morning.WAKING, Dreams.morning(s, t(Dreams.ask(), "Weiter.", Dreams.awake()))); assertNull(Dreams.morning(s, t(Dreams.ask(), Dreams.awake(), "Schön.")))
        assertTrue("Handschuh" in Dreams.after(s, near, Dreams.Morning.ASKED)); assertNotEquals(Dreams.nudge(), Dreams.nudge(s)) }
}
