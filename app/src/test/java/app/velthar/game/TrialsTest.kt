package app.velthar.game

import app.velthar.data.*
import app.velthar.game.Trials.Mark
import app.velthar.game.Trials.Way
import org.junit.Assert.*
import org.junit.Test

class TrialsTest {
    private val names = mapOf("a" to "Pim", "j" to "Erishti", "o" to "Brandt", "x" to "Mirlande", "y" to "Cassius", "z" to "Dagny")
    private fun game(seed: Long = 5, defend: Boolean = true, charge: String = "torte") = TrialGame(charge, "", seed, defend, "a", "j", "o", listOf("x", "y", "z"), names)
    private val plea = TrialSaid("me", "Hohes Gericht!")
    @Test fun everyChargeIsWhole() { for (en in listOf(false, true)) { Lang.en = en; try { for (c in Charges.ALL) { assertEquals(c.id, 7 to 7, c.sizes); assertEquals(3, c.exhibits.distinct().size); assertTrue("{A}" in c.hook); val g = game(charge = c.id); assertFalse("{A}" in Trials.hook(g)); assertFalse("{A}" in Trials.sentence(g.copy(won = true))!!); assertFalse("{A}" in Trials.sentence(g.copy(won = false))!!) } } finally { Lang.en = false } }
        assertEquals(Charges.ALL.size, Charges.ALL.map { it.id }.toSet().size) }
    @Test fun nobodyLikesWhatTheyHate() { for (s in 1L..300L) { val t = (0..2).map { Trials.taste(game(s), it) }; assertEquals(3, t.map { it.first }.toSet().size); assertEquals(6, t.flatMap { listOf(it.first, it.second) }.toSet().size); assertEquals(2, Trials.pulled(game(s)).size) } }
    @Test fun theMarkIsRead() { assertEquals(Mark(Way.WIT, 2), Trials.mark("<say who=\"Pim\">Ha!</say>\n<wertung art=\"WIT\" kraft=\"2\"/>")); assertEquals(Mark(Way.HEART, 3), Trials.mark("<wertung art='heart' kraft=9>")); assertEquals(Mark(null, 1), Trials.mark("nichts")); assertEquals(Mark(null, 0), Trials.mark("<wertung art=\"TANZ\" kraft=\"0\"/>")) }
    @Test fun aGoodPleaMovesThem() { val g = game(); val i = (0..2).first { it !in Trials.pulled(g) }; val (likes, hates) = Trials.taste(g, i)
        assertEquals(2, Trials.moves(g, Mark(likes, 2), plea)[i]); assertEquals(0, Trials.moves(g, Mark(hates, 2), plea)[i]); assertEquals(1, Trials.moves(g.copy(last = likes.name), Mark(likes, 2), plea)[i]); assertTrue(Trials.moves(g, Mark(likes, 0), plea).all { it < 0 })
        // An exhibit makes a plea stronger; a good objection keeps the other side from pulling back, a poor one backfires.
        assertTrue(Trials.moves(g, Mark(null, 2), plea.copy(exhibit = 0)).sum() > Trials.moves(g, Mark(null, 2), plea).sum()); assertTrue(Trials.moves(g, Mark(null, 2), plea.copy(objection = true)).sum() > Trials.moves(g, Mark(null, 2), plea).sum()); assertTrue(Trials.moves(g, Mark(null, 1), plea.copy(objection = true)).sum() < Trials.moves(g, Mark(null, 1), plea).sum()) }
    private fun play(seed: Long, defend: Boolean, force: Int): TrialGame { var g = game(seed, defend); while (!Trials.ready(g)) g = Trials.pleaded(g, Mark(Way.entries[g.round % 6], force), plea, emptyList()); return g }
    @Test fun talkingWellWinsAndBabblingDoesNot() { for (s in 1L..200L) for (d in listOf(true, false)) { assertTrue("$s", Trials.wins(play(s, d, 3))); assertFalse("$s", Trials.wins(play(s, d, 1))); assertFalse(Trials.wins(play(s, d, 0))) }
        val fair = (1L..200L).count { Trials.wins(play(it, true, 2)) }; assertTrue("$fair", fair in 120..200) }
    @Test fun thingsWorkOnce() { var g = game(); assertFalse(Trials.mayObject(g)); g = Trials.pleaded(g, Mark(Way.WIT, 2), plea.copy(exhibit = 1, witness = "w"), listOf(TrialSaid("o", "Nein."))); assertFalse(Trials.mayShow(g, 1)); assertTrue(Trials.mayShow(g, 0)); assertTrue(Trials.mayObject(g)); g = Trials.pleaded(g, Mark(null, 1), plea.copy(objection = true), emptyList()); assertFalse(Trials.mayObject(g)); assertEquals(listOf("w"), g.heard); assertEquals(3, g.round)
        val folk = listOf(Character(id = "a", name = "Pim"), Character(id = "w", name = "Wim"), Character(id = "k", name = "Komma", kind = Kind.PET)); assertEquals(listOf("k"), Trials.witnesses(g, folk).map { it.id }); assertTrue(Trials.witnesses(g.copy(heard = listOf("w", "k")), folk).isEmpty()) }
    @Test fun theVerdictFitsTheSides() { assertFalse(Trials.convicted(game().copy(won = true))); assertTrue(Trials.convicted(game().copy(won = false))); assertTrue(Trials.convicted(game(defend = false).copy(won = true))); assertEquals(listOf(true, true, true), Trials.votes(game())); assertEquals(listOf(false, false, false), Trials.votes(game(defend = false)))
        for (d in listOf(true, false)) for (w in listOf(true, false)) { val g = game(defend = d).copy(won = w, moods = List(3) { if (w) 2 else -2 }); val p = Trials.plain(g); assertEquals("me", p.first().who); assertEquals("j", p.last().who); assertEquals(!Trials.convicted(g), "Nicht" in p[1].text); assertTrue(Gazette.week(emptyList(), emptyList(), trials = listOf(Trials.done(g))).single().title.startsWith(if (Trials.convicted(g)) "Schuldig" else "Freispruch")) }
        assertNotNull(Trials.headline(TrialDone("own", "Pim hat Socken versteckt.", "Pim", true, true, 1))) }
    @Test fun whatTheCourtIsTold() { val g = game(); val c = names.keys.associateWith { Character(id = it, name = names.getValue(it)) }; val cat = Character(id = "k", name = "Komma", kind = Kind.PET); val s = Trials.system(g, c, "Tay", plea.copy(exhibit = 0, objection = false, witness = "k"), cat, { it.name }, "REGELN")
        for (x in listOf("GEGENSEITE", "GESCHWORENEN", "ANGEKLAGT", "kein einziges Wort", Trials.exhibits(g)[0], "REGELN", "<wertung")) assertTrue(x, x in s); assertFalse("{A}" in s); val t = Trials.talk(Trials.pleaded(g, Mark(null, 1), plea, listOf(TrialSaid("o", "Nein."), TrialSaid("x", "Hm."))), plea.copy(exhibit = 0), null); assertEquals(listOf("user", "assistant", "user"), t.map { it.role }); assertTrue(Trials.exhibits(g)[0] in t.last().text)
        assertTrue("NICHT" !in Trials.verdict(g.copy(won = true), c, "Tay", { it.name }, "").substringAfter("DAS ERGEBNIS").take(60)); assertTrue("FREIGESPROCHEN" in Trials.verdict(g.copy(won = true), c, "Tay", { it.name }, "")) }
    @Test fun itSurvivesBeingSaved() { val g = Trials.pleaded(game(), Mark(Way.WIT, 2), plea, listOf(TrialSaid("o", "Nein."))); val j = kotlinx.serialization.json.Json; assertEquals(g, j.decodeFromString(TrialGame.serializer(), j.encodeToString(TrialGame.serializer(), g))) }
}
