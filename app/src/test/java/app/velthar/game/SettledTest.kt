package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class SettledTest {
    @Test fun nobodyIsListedTwice() { val was = mapOf("Schmiedin Hella" to "ängstlich", "Junge Tam" to "summt"); val k = app.velthar.game.Known
        assertEquals(mapOf("Schmiedin Hella" to "fasst Mut", "Junge Tam" to "summt"), k.merged(was, mapOf("Die Schmiedin" to "fasst Mut", "Der Junge" to "")))
        assertEquals("two smiths: nobody knows which", setOf("Schmied Olm", "Schmied Bert", "Der Schmied"), k.merged(mapOf("Schmied Olm" to "a", "Schmied Bert" to "b"), mapOf("Der Schmied" to "c")).keys)
        assertEquals(setOf("Der Wirt"), k.merged(emptyMap(), mapOf("Der Wirt" to "x")).keys); assertEquals("x", k.merged(emptyMap(), mapOf("Der Wirt" to "y", "Wirt Olm" to "x"))["Wirt Olm"]) }

    @Test fun sharedTalesRememberToo() { val pages = listOf("Der alte Müller Harn ist tot. Regen setzt ein.", "Die Mühle ist abgebrannt! „Der Vogt ist tot“, lügt jemand.", "Beinahe wäre die Brücke eingestürzt. Ist Mera tot?")
        assertEquals(listOf("Der alte Müller Harn ist tot.", "Die Mühle ist abgebrannt!"), Settled.together(pages)); assertTrue("Harn" in Settled.togetherNote(pages)); assertEquals("", Settled.togetherNote(listOf("Ihr geht weiter."))) }
    private fun u(t: String) = ChatMessage("user", t); private fun a(t: String) = ChatMessage("assistant", t)
    private val mill = Story(id = "mill", title = "Die Mühle", messages = listOf(u("Ich schlage zu."), a("Harn fällt.")), state = GameState(npcs = mapOf("Harn" to "tot · der Müller, erschlagen", "Lene" to "Witwe, ihr Mann ist tot · will weg · hustet", "Osk" to "wurde gestern getötet"),
        relations = mapOf("Harn" to "Feind", "Lene" to "dankbar"), settled = listOf("Die Mühle am Bach ist abgebrannt")), ending = Ending("Asche", "Es ist vorbei.", next = "Rauch steigt auf."))
    @Test fun whoIsDead() { assertEquals(setOf("Harn", "Osk"), Settled.gone(mill.state)); assertTrue(Settled.dead("Müller; † in der Mühle")); assertFalse(Settled.dead("trägt tote Krähen am Gürtel")); assertFalse(Settled.dead("totenblass, will schlafen")) }
    @Test fun aProtectedSoulIsBornAgain() { val s = mill.copy(state = mill.state.copy(settled = listOf("Die Seele von Harn ist geschützt: durch den Pakt am Bach", "Müller Harn ist tot, erschlagen", "Harn ist tot, erschlagen in der Mühle", "Osk ist tot")))
        assertEquals(setOf("Osk"), Settled.gone(s.state)); assertEquals(listOf("Harn"), Settled.reborn(s.state)); val n = Settled.carried(s); assertTrue("${n.npcs}", n.npcs.getValue("Harn").startsWith("wiedergeboren")); assertFalse(Settled.dead(n.npcs.getValue("Harn"))); assertFalse("Osk" in n.npcs)
        assertTrue("${n.settled}", n.settled.any { "Harn starb mit geschützter Seele" in it } && n.settled.none { "Die Seele von Harn" in it } && "Osk ist tot" in n.settled); assertEquals("it holds once", emptyList<String>(), Settled.reborn(n))
        val later = Settled.carried(s.copy(state = n.copy(npcs = n.npcs + ("Harn" to "tot")))); assertFalse("and then death is death", "Harn" in later.npcs)
        val alive = mill.state.copy(npcs = mapOf("Lene" to "Witwe"), settled = listOf("Die Seele von Lene ist geschützt: Talisman")); assertEquals(emptyList<String>(), Settled.reborn(alive)); assertEquals(alive.settled, Settled.carried(mill.copy(state = alive)).settled) }
    @Test fun nothingTwice() { assertEquals(listOf("Müller Harn ist tot, erschlagen"), Settled.merged(listOf("Harn ist tot"), listOf("Müller Harn ist tot, erschlagen", "Harn ist tot"))); assertEquals(40, Settled.merged(emptyList(), List(60) { "Haus ${"abcdefghij"[it / 10]}${"klmnopqrst"[it % 10]}x ist zerstört" }).size) }
    @Test fun theDeadStayOutOfTheSequel() { val n = Endings.sequel(mill); assertEquals(setOf("Lene"), n.state.npcs.keys); assertEquals(setOf("Lene"), n.state.relations.keys); assertTrue("Die Mühle am Bach ist abgebrannt" in n.state.settled && n.state.settled.any { "Harn" in it } && n.state.settled.any { "Osk" in it })
        val t = Settled.note(n, Profile(stories = listOf(mill, n))); assertTrue(t, "STEHT FEST" in t && "abgebrannt" in t); assertFalse("said once is enough", "SCHON GESCHEHEN" in t) }
    @Test fun otherTalesKnowIt() { val other = Story(id = "o", title = "Der Markt", messages = listOf(u("Hallo")), templateId = "markt"); val p = Profile(stories = listOf(mill, other)); val t = Settled.note(other, p); assertTrue(t, "SCHON GESCHEHEN" in t && "abgebrannt (»Die Mühle«)" in t)
        assertEquals("", Settled.note(other.copy(worldId = "elsewhere"), p)); assertEquals("", Settled.note(other, Profile(stories = listOf(other)))); assertEquals("a second try", "", Settled.note(other.copy(id = "x"), Profile(stories = listOf(other.copy(state = mill.state)))))
        assertTrue("a visit sees it, too", "abgebrannt" in Settled.note(other.copy(tags = listOf(Travel.tag("x"))), p)) }
    @Test fun oldTalesSpeakThroughTheirLastPage() { val old = mill.copy(state = GameState(), ending = Ending("Asche", "Der Morgen ist still. Der Turm ist eingestürzt. Du gehst.")); assertEquals(listOf("Der Turm ist eingestürzt."), Settled.of(old)) }
    @Test fun whoCameBackIsNotDead() { val s = Story(id = "b", title = "B", state = GameState(settled = listOf("Runa ist tot", "Der Fürst ist tot, erschlagen von Runa"))); val t = Settled.note(s, Profile(), listOf(Character(name = "Runa Falk"))); assertFalse("Runa ist tot;" in t); assertTrue("Fürst" in t) }
    @Test fun theSummaryHelpsOut() { val t = "FAKTEN: Harn, Lene.\nENDGÜLTIG: Harn ist tot (Mühle); die Mühle ist abgebrannt\n- Der Pakt mit Osk ist gebrochen\nOFFEN: Wer hat das Feuer gelegt?"; assertEquals(3, Settled.harvest(t).size); assertTrue(Settled.harvest("**ENDGÜLTIG:** nichts\nOFFEN: tot").isEmpty()); assertTrue(Settled.harvest("FAKTEN: x").isEmpty()) }
    @Test fun askedForOnce() { val s = Story(id = "c", title = "C", messages = listOf(u("x"), a("Der Wirt stirbt in deinen Armen.")), marks = listOf(Mark(0))); assertTrue("NACHTRAGEN" in Settled.note(s, Profile())); assertFalse("NACHTRAGEN" in Settled.note(s.copy(state = GameState(settled = listOf("Der Wirt ist tot"))), Profile())); assertEquals("", Settled.note(s.copy(messages = listOf(u("x"), a("Der Wirt lacht."))), Profile())) }
    @Test fun theNarratorWritesItDown() { val r = app.velthar.ai.OutputParser.parse("Er fällt.\nOPTION: Gehen\n<state>{\"settled\":[\"Der Wirt ist tot\"]}</state>", GameState(settled = listOf("Die Mühle ist abgebrannt"))); assertEquals(listOf("Die Mühle ist abgebrannt", "Der Wirt ist tot"), r.state!!.settled) }
    @Test fun theLastPageWritesItDown() { val t = Endings.read("{\"title\":\"Asche\",\"epilogue\":\"${"Der Rauch zieht ab. ".repeat(10)}\",\"settled\":[\"Der Wirt ist tot\",\"x\"],\"next\":\"Weiter.\"}")!!; assertEquals(listOf("Der Wirt ist tot"), t.settled) }

    @Test fun smallScenesEnd() { val plan = Dates.PLAYS.first { it.id == "captains" }; fun h(n: Int, last: String = "Ha.") = listOf(ChatMessage("user", plan.ask, quote = plan.title)) + (2..n).flatMap { listOf(a("Gut."), u(if (it == n) last else "Ha.")) }
        assertTrue("AUFS ENDE ZU" in Dates.note(h(12), "Runa")); assertTrue("SCHLUSSBILD" in Dates.note(h(14), "Runa")); val over = Dates.note(h(15), "Runa"); assertTrue("NACH DEM SPIEL" in over); assertFalse(Dates.playing(h(15))); assertEquals("", Dates.note(h(16), "Runa"))
        assertFalse("whoever wants more gets more", "SCHLUSSBILD" in Dates.note(h(14, "Hör nicht auf!"), "Runa")); val d = Dates.ALL.first()
        fun e(n: Int) = listOf(ChatMessage("user", d.ask, quote = d.title)) + (2..n).flatMap { listOf(a("Gut."), u("Ha.")) }
        assertTrue("GEHT ZU ENDE" in Dates.note(e(11), "Runa")); assertTrue("NACH DER VERABREDUNG" in Dates.note(e(12), "Runa")); assertEquals("", Dates.note(e(13), "Runa"))
        fun told(l: List<ChatMessage>) = Dates.staged(l, Dates.note(l, "Runa"), "Runa")
        assertTrue("Spiel entschieden" in told(h(14)).last().text); assertTrue("Abend ist vorbei" in told(e(11)).last().text); for (l in listOf(h(13), h(14, "Hör nicht auf!"))) assertEquals(l, told(l))
        val stay = e(11).dropLast(1) + e(11).last().copy(text = "Bleib noch."); assertEquals(stay, told(stay)) }
    @Test fun theLastActEnds() { fun s(n: Int) = Story(title = "x", state = GameState(act = 3, conflict = "Wer hat den Ring?"), messages = listOf(ChatMessage("assistant", "Los.", opens = ActOpening(3))) + List(n) { u("Ich gehe.") })
        assertFalse("SCHLUSS" in Journey.pace(s(4))); assertTrue("SCHLUSS NAHT" in Journey.pace(s(5))); assertTrue("LETZTE SZENE" in Journey.pace(s(8)) && "KEIN Haken" in Journey.pace(s(8))) }
    @Test fun readOffAfterwards() { assertEquals(listOf("Harn ist tot, erschlagen in der Mühle", "Die Mühle ist abgebrannt"), Settled.answer("Gern:\n- **Harn ist tot**, erschlagen in der Mühle\n- Die Mühle ist abgebrannt\n- x")); val fresh = Story(id = "n", title = "Neu"); val old = mill.copy(state = GameState())
        assertEquals(listOf("mill"), Settled.unread(fresh, Profile(stories = listOf(old, fresh))).map { it.id }); assertTrue(Settled.unread(fresh, Profile(stories = listOf(mill, fresh))).isEmpty()) }
}
