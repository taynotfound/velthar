package app.velthar.game

import app.velthar.data.*
import app.velthar.game.Embassies.Mark
import org.junit.Assert.*
import org.junit.Test

class EmbassiesTest {
    private val e = Embassies
    private fun game(seed: Long = 4, q: String = "bruecke", ta: Int = 0, tb: Int = 0) = Parley(q, seed, Envoy("wahrstadt", "Wahrstadt", "Anselm Grad", "🧓", "Bürgermeister", "Bürgermeister", ta, ta), Envoy("liedmark", "Liedmark", "Mina Moll", "👩", "Sängerin", "Sängerin", tb, tb))
    @Test fun everyQuarrelIsWhole() { for (en in listOf(false, true)) { Lang.en = en; try { for (q in Quarrels.ALL) { assertEquals(4, q.points.size); val g = game(q = q.id); assertTrue("{A}" in q.hook && "{B}" in q.hook)
        for (i in 0..3) { val c = (0..2).map { e.clause(g, i, it) }; assertEquals("${q.id} $i $c", 3, c.toSet().size); assertTrue(c.none { "{" in it || it.endsWith(".") }) }; for (id in listOf("a", "b")) assertTrue((1..3).all { "{" !in e.fact(g, id, it)!! }); assertFalse("{" in e.clause(g, 0, 3)); assertNotEquals(q.whyA, q.whyB) } } finally { Lang.en = false } }; assertEquals(Quarrels.ALL.size, Quarrels.ALL.map { it.id }.toSet().size) }
    private val deals = (0..80).map { n -> listOf(n / 27, n / 9 % 3, n / 3 % 3, n % 3) }
    @Test fun aTreatyIsThereToBeFound() { for (s in 1L..60L) { val stranger = game(s); assertFalse("strangers never sign halves", e.signs(stranger, "a") || e.signs(stranger, "b"))
        // Without any trust nothing goes; a little on both sides, and a clever trade does it; good friends sign even halves.
        assertTrue(deals.none { d -> e.signs(stranger.copy(deal = d), "a") && e.signs(stranger.copy(deal = d), "b") }); val some = game(s, ta = 1, tb = 1); val good = deals.filter { d -> some.copy(deal = d).let { e.signs(it, "a") && e.signs(it, "b") } }; assertTrue("${good.size}", good.size in 1..4)
        val friends = game(s, ta = 3, tb = 3); assertTrue(e.signs(friends, "a") && e.signs(friends, "b")); assertEquals(1, e.grade(friends)); assertEquals(2, e.grade(some.copy(deal = good.first())))
        assertTrue(e.mayThird(friends)); assertEquals(3, deals.filter { it[0] == 0 }.maxOf { d -> e.grade(friends.copy(deal = listOf(3) + d.drop(1))) }); assertFalse(e.mayThird(game(s, ta = 4, tb = 2))) } }
    @Test fun trustIsEarnedAndLost() { var g = game(); g = e.talked(g, Mark(2, false), "Warum?", listOf(ParleySaid("a", "a", "Nun."))); assertEquals(1 to 0, g.a.trust to g.b.trust); assertEquals(1, g.said.count { it.who == "note" }); g = e.talked(g, Mark(3, false), "…", emptyList()); assertEquals(3, g.a.open); assertEquals(3, g.said.count { it.who == "note" })
        g = e.talked(g.copy(room = "b"), Mark(2, true), "Unter uns gesagt …", emptyList()); assertEquals("told on them", 1, g.a.trust); assertEquals("what is known stays known", 3, g.a.open); assertEquals(1, g.b.trust); assertTrue(e.talked(g.copy(room = "all"), Mark(0, false), "Dumm.", emptyList()).let { it.a.trust == 0 && it.b.trust == 0 })
        assertEquals("nothing to leak yet", 0 to 1, e.moves(game().copy(room = "b"), Mark(2, true))); assertFalse(e.mayTalk(g.copy(talks = e.TALKS))) }
    @Test fun threeTimesNoAndTheyGoHome() { var g = game(); repeat(2) { g = e.offered(g); assertNull(g.grade) }; assertEquals(0, e.offered(g).grade); val ok = e.offered(game(ta = 4, tb = 4)); assertEquals(1, ok.grade); assertEquals("me", e.plain(ok).first().who); assertTrue(e.plain(ok).drop(1).all { "unterschreibt*" in it.text }) }
    @Test fun theMarkIsRead() { assertEquals(Mark(2, false), e.mark("<say>x</say><wertung kraft=\"2\" verraten=\"nein\"/>")); assertEquals(Mark(3, true), e.mark("<wertung kraft='7' verraten='ja'>")); assertEquals(Mark(1, false), e.mark("nichts")) }
    @Test fun lettersComeFromRealPlaces() { val places = Cities.ids(12).mapNotNull { Cities.of(it) }; val now = 1_700_000_000_000L; for (day in 1L..40L) { val l = e.letters(places, day, now); assertTrue(l.size in 2..3); assertEquals(l.size, l.map { it.quarrel }.toSet().size); for (x in l) { assertNotEquals(x.a.place, x.b.place); assertNotNull(Cities.of(x.a.place)); assertTrue(x.a.name.isNotBlank() && x.a.brief.isNotBlank()) }; assertEquals(l, e.letters(places, day, now)) }
        assertEquals("Diplomatin", e.envoy(Cities.of("wahrstadt")!!, 3, now)!!.job.let { if (it == "Bürgermeister") "Diplomatin" else it }); assertTrue(e.letters(places.take(1), 1, now).isEmpty()) }
    @Test fun itStaysInTheWorld() { val d = Cities.of("wahrstadt")!!; val t = e.done(game(ta = 4, tb = 4).copy(grade = 2), 1); assertEquals(1, e.notes(d, "townhall", listOf(t)).size); assertTrue(e.notes(d, "inn", listOf(t)).isEmpty()); assertTrue("Liedmark" in e.board("wahrstadt", listOf(t)) && "Wahrstadt" in e.board("liedmark", listOf(t))); assertTrue("Liedmark" in e.known("wahrstadt", listOf(t))); assertEquals("", e.known("neonia", listOf(t)))
        assertTrue("Frieden" in Gazette.week(emptyList(), emptyList(), now = 1000, treaties = listOf(t)).single().title); assertTrue("gescheitert" in e.headline(t.copy(grade = 0))!!.title) }
    @Test fun secretsStayWhereTheyBelong() { val g = game(ta = 3, tb = 1).copy(room = "b"); val s = e.system(g, "Tay", null, { it.name }, "REGELN"); assertTrue(e.secret(g, "a") in s && "kennt es NICHT" in s); assertFalse("the a side is not in the room", "Anselm Grad spricht" in s); assertFalse("{" in s); assertTrue(e.fact(g, "b", 2)!! in s)
        val fresh = e.system(game().copy(room = "b"), "Tay", null, { it.name }, ""); assertFalse(e.secret(g, "a") in fresh); val all = e.system(g.copy(room = "all"), "Tay", Character(name = "Pim"), { it.name }, ""); assertTrue("Anselm Grad spricht" in all && "Mina Moll spricht" in all && "zuflüstern" in all)
        val r = e.reading(e.offered(g.copy(a = g.a.copy(trust = 4), b = g.b.copy(trust = 4))), "Tay", null, { it.name }, ""); assertTrue("Beide unterschreiben" in r && "1. " in r) }
    @Test fun itSurvivesBeingSaved() { val g = e.talked(game(), Mark(2, false), "Warum?", emptyList()); val j = kotlinx.serialization.json.Json; assertEquals(g, j.decodeFromString(Parley.serializer(), j.encodeToString(Parley.serializer(), g))) }
}
