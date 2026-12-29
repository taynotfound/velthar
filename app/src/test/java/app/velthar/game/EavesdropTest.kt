package app.velthar.game

import app.velthar.ai.Overheard
import app.velthar.ai.Prompts
import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class EavesdropTest {
    private val ys = Templates.companion("ysolde")!!.toCharacter(); private val br = Templates.companion("brann")!!.toCharacter(); private val va = Templates.companion("kaelen")!!.toCharacter()
    private val s = Story(id = "s", title = "Die Brücke", companionIds = listOf(ys.id, br.id), messages = listOf(ChatMessage("user", "Ich gehe."), ChatMessage("assistant", "Hedda stellt den Korb ab.")))
    private val p = Profile(characters = listOf(ys, br, va), stories = listOf(s))
    private val said = listOf(TalkLine(ys.id, "Das war leichtsinnig."), TalkLine(br.id, "Mutig war es."), TalkLine(ys.id, "Beides."))
    private fun heard(x: Story, a: Character = ys, b: Character = br, seen: Boolean = false) = Asides.added(x, Eavesdrop.aside(x, a, b, said.map { if (it.who == ys.id) it.copy(who = a.id) else it.copy(who = b.id) }, seen))

    @Test fun oncePerPageAndOnlyIfTwoCanTalk() { assertTrue(Eavesdrop.may(s, p)); assertFalse(Eavesdrop.may(heard(s), p)); assertFalse(Eavesdrop.may(s.copy(companionIds = listOf(ys.id)), p)); assertFalse(Eavesdrop.may(s.copy(messages = s.messages + ChatMessage("user", "Ich warte.")), p))
        assertFalse("animals listen, they don't chat", Eavesdrop.may(s, p.copy(characters = listOf(ys, br.copy(kind = Kind.PET)))))
        val on = heard(s).let { it.copy(messages = it.messages + ChatMessage("user", "Weiter.") + ChatMessage("assistant", "Ihr geht weiter.")) }; assertTrue(Eavesdrop.may(on, p)) }
    @Test fun thePairsTakeTurns() { val three = s.copy(companionIds = listOf(ys.id, br.id, va.id)); val first = Eavesdrop.pair(three, p)!!; assertEquals(ys.id to br.id, first.first.id to first.second.id)
        val next = Eavesdrop.pair(heard(three), p)!!; assertNotEquals(setOf(ys.id, br.id), setOf(next.first.id, next.second.id)); val last = Eavesdrop.pair(heard(heard(three), ys, va), p)!!; assertEquals(setOf(br.id, va.id), setOf(last.first.id, last.second.id)) }
    @Test fun itIsNoWhisperToYou() { val t = heard(s); assertTrue(Asides.with(t, ys.id).isEmpty()); assertEquals(1, Asides.talk(t, ys, "Na?").size)
        val n = Asides.note(t, listOf(ys, br)); assertTrue(n, "gelauscht" in n && "ahnen nichts" in n && "Mutig war es" in n); assertTrue("gemerkt" in Asides.note(heard(s, seen = true), listOf(ys, br)))
        assertTrue("weiß nicht, dass" in Eavesdrop.recall(t, br)); assertTrue("Ihr habt gemerkt" in Eavesdrop.recall(heard(s, seen = true), br)); assertEquals("", Eavesdrop.recall(t, va)) }
    @Test fun whatTheySayIsReadAndTheirSecretsStayTheirs() { val raw = "{\"topic\":\"Der Korb\",\"lines\":[{\"who\":\"${ys.name}\",\"text\":\"Leise.\"},{\"who\":\"Brandt\",\"text\":\"Ich bin leise.\"},{\"who\":\"Erishti\",\"text\":\"Bist du nie.\"}]}"
        assertEquals(listOf(ys.id, br.id, ys.id), Overheard.parse(raw, ys, br)!!.second.map { it.who })
        val w = Prompts.BUILTIN_WORLDS.first(); val sys = Prompts.eavesdropSystem(ys, br, s, w, p, null, false); assertTrue("verrät sie der anderen nicht" in sys && "bemerken" in sys && "JSON" in sys); assertTrue("direkt zu" in Prompts.eavesdropSystem(ys, br, s, w, p, null, true)) }
    @Test fun youCanOwnUpToIt() { assertTrue(Asides.openers(heard(s), ys).first().startsWith("Ich habe euch")); assertFalse(Asides.openers(heard(s), va).any { it.startsWith("Ich habe euch") }); assertFalse(Asides.openers(s, ys).any { it.startsWith("Ich habe euch") }) }
    @Test fun caughtTheyLookRound() { val role = { n: String -> app.velthar.ai.RadioPlay.Role(n, null) }; val shots = Film.of(listOf("A" to "Leise jetzt.", "B" to "Warum denn?", "A" to "Weil da jemand steht.").map { (n, t) -> app.velthar.ai.RadioPlay.Line(t, role(n)) }, listOf("A", "B"))
        assertTrue(shots.none { it.you }); val c = Film.caught(shots); assertEquals(listOf("Weil da jemand steht.", ""), c.filter { it.you }.map { it.text }) }
}
