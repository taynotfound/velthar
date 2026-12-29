package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class CasesTest {
    private val cast = listOf("a", "b", "c", "d", "e").map { CaseWho(it, "Name$it") }; private fun game(seed: Long, case: String = "uhr") = Cases.open(case, cast, seed)
    @Test fun everyCaseIsWhole() { val was = Lang.en; try { for (en in listOf(false, true)) { Lang.en = en; CaseFiles.ALL.forEach { f -> assertEquals(5, f.parts.size); assertEquals(5, f.rooms.size); assertTrue(f.hour.isNotBlank()); assertNotNull(app.velthar.data.CaseGame()); f.parts.forEach { p -> assertEquals("${f.id} ${p.title}", 11, p.size); assertTrue("{N}" in p.deed && "{N}" !in p.seen + p.cover + p.secret + p.second) }
        f.rooms.forEach { r -> assertEquals(3, r.spots.size); assertNotNull("${f.id} ${r.name}", app.velthar.ui.roomFor(r.name, f.world)) }; f.rooms.map { it.name to app.velthar.ui.roomFor(it.name, f.world) }.let { l -> assertEquals("$l", 5, l.map { it.second }.distinct().size) } } } } finally { Lang.en = was } }
    @Test fun itCanAlwaysBeSolved() { for (f in CaseFiles.ALL) for (seed in 1L..300L) { val g = game(seed, f.id); val h = Cases.hidden(g); assertEquals(7, h.size); assertEquals(Cases.clues(g).toSet(), h.values.toSet()); assertTrue(h.keys.groupBy { it / 3 }.all { it.value.size <= 2 }); assertEquals(h, Cases.hidden(g))
        // The two who know a place point to a real trace, the one who did it to an empty room.
        val rooms = h.entries.groupBy({ f.rooms[it.key / 3].name.substringBefore(" (") }) { it.value }; (0..4).forEach { i -> val t = Cases.tell(g, i); assertTrue(t.isNotBlank() && "{N}" !in t); Regex("»(.+?)«").find(t)?.let { m -> val real = rooms[m.groupValues[1]].orEmpty().any { it.startsWith("t") }; assertEquals("$seed ${f.id} $i", i != g.culprit, real) } }
        assertTrue((0..4).any { Cases.tell(g, it) == f.parts[g.culprit].seen }) } 
        assertEquals(setOf(0, 1, 2, 3, 4), (1L..60L).map { game(it).culprit }.toSet()) }
    @Test fun theCandleBurnsDown() { var g = game(4); repeat(15) { g = Cases.look(g, it) }; assertEquals(Cases.HOURS, g.looked.size); assertEquals(0, Cases.left(g)); assertFalse(Cases.may(g, 14)); assertEquals(g, Cases.look(g, 0)); assertTrue(Cases.found(g).isNotEmpty()) }
    @Test fun whatIsSaidIsWrittenDownByThePhone() { val g = game(9); val i = (g.culprit + 1) % 5; var n = Cases.answered(g, i, CaseSaid(text = "Wo warst du?"), "Hier.\n<fact/>", "Hier."); assertEquals(listOf("cover", "tell"), Cases.notes(n).map { it.kind }); assertEquals(2, n.talk[i]!!.size); assertFalse(Cases.cleared(n, i))
        n = Cases.answered(n, i, CaseSaid(clue = "o$i"), "Ja.", "Ja."); assertTrue(Cases.cleared(n, i)); n = Cases.answered(n, g.culprit, CaseSaid(clue = "t1"), "Nun ja.", "Nun ja."); assertTrue(Cases.notes(n).any { it.kind == "second" && it.who == g.culprit }); assertEquals("Hier.", Cases.clean("Hier.\n<fact/>")) }
    @Test fun onlyTheOneWhoDidItKnows() { val c = Templates.companion("ysolde")!!.toCharacter(); val g = game(9); for (i in 0..4) for (shown in listOf(null) + Cases.clues(g)) { val s = Cases.system(g, i, c, "Tay", "BLATT", "REGELN", shown); assertEquals(i == g.culprit, "HAT ES GETAN" in s); assertEquals(i != g.culprit, "war es NICHT" in s); assertEquals(shown != null, "FUNDSTÜCK" in s); assertFalse("{N}" in s)
        if (i != g.culprit) assertFalse(Cases.deed(g) in s) } }
    @Test fun threadsAreTheProof() { val g = game(9); fun with(vararg t: String, who: Int = g.culprit) = Cases.grade(t.fold(g) { a, c -> Cases.tie(a, c, g.culprit) }.copy(accused = who))
        assertEquals(Cases.Grade.PROVEN, with("t0", "t2")); assertEquals(Cases.Grade.GUESSED, with("t1")); val o = Cases.clues(g).filter { it.startsWith("o") }
        assertEquals(Cases.Grade.GUESSED, with("t0", "t1", o[0], o[1])); assertEquals(Cases.Grade.WRONG, with("t0", "t1", "t2", who = (g.culprit + 1) % 5)); assertTrue(Cases.tie(Cases.tie(g, "t0", 2), "t0", 2).threads.isEmpty()) }
    @Test fun itEndsInThePaper() { val g = game(9).copy(accused = 0); assertTrue(Cases.plain(g).size >= 2 && Cases.plain(g).first().who == Cases.ME); val d = Cases.done(g.copy(accused = g.culprit)); assertTrue(Gazette.week(emptyList(), emptyList(), cases = listOf(d)).single().title.startsWith("Gelöst")); assertEquals(setOf(g.culprit), Cases.solved(Profile(casesDone = listOf(d)), "uhr")); assertTrue(Cases.solved(Profile(casesDone = listOf(Cases.done(g.copy(accused = (g.culprit + 1) % 5)))), "uhr").isEmpty())
        val f = Cases.finale(g, listOf("ysolde", "brann", "mirelle", "kaelen", "dagny").map { Templates.companion(it)!!.toCharacter() }, "Tay", { it.name }, ""); assertTrue(Cases.deed(g) in f) }
    @Test fun theTruthComesOut() { val g = game(9); val w = g.copy(accused = (g.culprit + 1) % 5); val said = listOf(TalkLine(w.cast[w.accused].id, "Ich nicht.")); assertEquals(g.cast[g.culprit].id, Cases.closed(w, said).last().who); assertEquals(1, Cases.closed(w, listOf(TalkLine(g.cast[g.culprit].id, "Ich war es."))).size)
        assertEquals("Nein. *lacht*", Cases.clean("Nein. *lacht*\n\n<reasoning_effort>")) }
    @Test fun itSurvivesBeingSaved() { val g = Cases.answered(game(3), 2, CaseSaid(text = "Na?"), "Na.", "Na."); val j = kotlinx.serialization.json.Json; assertEquals(g, j.decodeFromString(CaseGame.serializer(), j.encodeToString(CaseGame.serializer(), g))) }
}
