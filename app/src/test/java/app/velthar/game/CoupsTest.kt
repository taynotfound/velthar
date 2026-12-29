package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class CoupsTest {
    private val ys = Templates.companion("ysolde")!!.toCharacter(); private val br = Templates.companion("brann")!!.toCharacter()
    private fun move(die: Int?) = ChatMessage("user", "Ich tue etwas.", roll = die?.let { Roll("Geschick", it, 0, 12) }); private val page = ChatMessage("assistant", "Es geschieht.")
    private fun played(vararg d: Int?) = d.flatMap { listOf(move(it), page) }
    @Test fun everyTargetIsWhole() { val was = Lang.en; try { for (en in listOf(false, true)) { Lang.en = en; CoupTargets.ALL.forEach { t -> assertEquals(5, t.stages.size); assertTrue(t.hard in 1..3 && t.hook.length > 80); t.stages.forEach { s -> assertNotNull("${t.id} ${s.place}", app.velthar.ui.roomFor(s.place, t.world)); assertTrue(s.x + s.w <= 98 && s.y + s.h <= 98) }
            t.stages.forEachIndexed { i, a -> t.stages.drop(i + 1).forEach { b -> assertFalse("${t.id}: ${a.place} / ${b.place}", a.x < b.x + b.w && b.x < a.x + a.w && a.y < b.y + b.h && b.y < a.y + a.h) } } } } } finally { Lang.en = was } }
    @Test fun goodRollsLeadOn() { val s = Coups.stand(played(14, 14, 14, 14)); assertEquals(4, s.stage); assertTrue(s.got && !s.done); assertEquals(0, s.alarm); assertTrue(Coups.stand(played(14, 14, 14, 14, 14)).done) }
    @Test fun badOnesMakeNoise() { val s = Coups.stand(played(3)); assertEquals(0, s.stage); assertEquals(1, s.alarm); assertEquals(1, Coups.stand(played(3, 3)).stage); assertEquals(0, Coups.stand(played(3, 20)).alarm); assertEquals(1, Coups.stand(played(null, null)).stage) }
    @Test fun tooLoudAndEverybodyRuns() { val s = Coups.stand(played(1, 1, 1)); assertTrue(s.blown && !s.got); assertEquals(4, s.stage); assertEquals(5, s.alarm); assertTrue(Coups.stand(played(1, 1, 1, 14)).done); assertEquals(Coups.Haul.EMPTY, Coups.haul(Story(coup = Coup("zoll"), messages = played(1, 1, 1, 14)))) }
    @Test fun aLookBackSolvesIt() { val m = listOf(ChatMessage("user", Coups.BACK + "Der Hund kennt Brandt"), page); val s = Story(coup = Coup("zoll", notes = listOf("Der Hund kennt Brandt", "Zwei Pfiffe")), messages = m); assertEquals(1, Coups.stand(s).stage); assertEquals(listOf("Zwei Pfiffe"), Coups.left(s)); assertTrue("RÜCKBLENDE" in Coups.told(s, m.dropLast(1), listOf(br), "Tay")) }
    @Test fun waitingChangesNothing() { val s = Story(coup = Coup("zoll"), messages = played(14) + move(14)); assertEquals(1, Coups.stand(s).stage); assertEquals(2, Coups.stand(s.messages).stage); assertFalse(Endings.may(s)); assertTrue(Endings.ripe(s.copy(messages = played(14, 14, 14, 14, 14)))) }
    @Test fun everybodyGetsAJob() { val r = Coups.cast(listOf(ys, br)); assertEquals(4, r.size); assertEquals(2, r.values.count { it == Coups.ME }); val c = Coup("zoll", listOf(ys.id, br.id), r); val mine = Coups.Role.entries.first { r[it.name] == Coups.ME }; val n = Coups.give(c, mine, ys.id); assertEquals(ys.id, n.roles[mine.name]); assertEquals(1, n.roles.values.count { it == ys.id }); assertEquals(4, n.roles.size) }
    @Test fun notesAreRead() { assertEquals("Brandt bringt dem Hund Wurst mit", Coups.note("<say who=\"Brandt\">Ja.</say><plan>Brandt bringt dem Hund Wurst mit.</plan>", emptyList())); assertNull(Coups.note("<plan>Zwei Pfiffe</plan>", listOf("zwei pfiffe"))); assertNull(Coups.note("nichts", emptyList())) }
    @Test fun theNarratorKnowsWhereTheyAre() { val c = Coup("glocke", listOf(br.id), mapOf("LOCK" to br.id)); val s = Coups.story(c, listOf(br), "Tay", emptyList()); assertEquals("Klostergarten", s.state.location); assertTrue("Die erste Szene" in Coups.told(s, listOf(ChatMessage("user", "(Start.)")), listOf(br), "Tay"))
        assertTrue("ist geschafft" in Coups.told(s, played(14).dropLast(1), listOf(br), "Tay")); assertTrue("ALARM!" in Coups.told(s, played(1, 1, 1).dropLast(1), listOf(br), "Tay")); assertNotEquals(s.title, Coups.story(c, listOf(br), "Tay", listOf(s.title)).title) }
    @Test fun thePaperWritesAboutIt() { val s = Story(coup = Coup("kaese"), messages = played(14, 14, 14, 14, 14), ending = Ending("Satt", "…")); assertEquals("💎", Coups.headline(s)!!.emoji); assertTrue(Gazette.week(emptyList(), emptyList(), stories = listOf(s)).any { "Käse" in it.title }) }
}
