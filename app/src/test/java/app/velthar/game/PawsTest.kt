package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class PawsTest {
    private fun c(id: String, a: Int = 30) = Templates.companion(id)!!.toCharacter().copy(affection = a)
    @Test fun everyAnimalCanDoSomething() { for (t in Templates.COMPANIONS) t.toCharacter().petOf?.let { p -> assertEquals(p.name, 2, Paws.talents(p.species).size); assertTrue(Paws.emoji(p).isNotBlank()) }
        for (k in app.velthar.ui.street.Animals.Kind.entries) assertEquals("$k", 2, Paws.talents(k.label()).distinct().size); assertEquals(2, Paws.talents("Quallenwesen").size) }
    @Test fun wordsAreFoundAgain() { val all = listOf(c("pim"), c("aurel"), c("vex")); for ((who, p) in Paws.along(all)) for (t in Paws.talents(p.species)) { val (a, b, d) = Paws.sent(Paws.words(p, t, "die *Kiste*"), all)!!; assertEquals(who.id, a.id); assertEquals(p, b); assertEquals(t, d) }
        val pim = c("pim"); val p = pim.petOf!!; val t = Paws.talents(p.species)[0]; val go = Paws.words(p, t)
        assertNull("not here", Paws.sent(go, listOf(c("aurel")))); assertNull("Pim is angry", Paws.sent(go, listOf(pim.copy(affection = -5)))); assertNull("dead", Paws.sent(go, listOf(pim.copy(dead = true)))); assertNull("just talk", Paws.sent("Ich mag ${p.name}!", listOf(pim))); assertNull(Paws.sent("($go)", listOf(pim))) }
    @Test fun aTiredAnimalFindsItHarder() { val p = c("pim").petOf!!; val t = Paws.talents(p.species)[0]; val go = ChatMessage("user", Paws.words(p, t)); val other = ChatMessage("user", "Ich warte.")
        assertEquals(t.hard, Paws.check(p, t, listOf(other)).hard); assertTrue(Paws.check(p, t, listOf(go, other, other)).hard > t.hard); assertEquals(t.hard, Paws.check(p, t, listOf(go, other, other, other)).hard) }
    @Test fun theNarratorKnowsHowItEnds() { val all = listOf(c("pim")); val p = all[0].petOf!!; val t = Paws.talents(p.species)[0]; val go = Paws.words(p, t); val good = Paws.told(go, all, Roll(Paws.SKILL, 19, 0, 12)); val bad = Paws.told(go, all, Roll(Paws.SKILL, 2, 0, 12))
        assertTrue(t.told in good && "MISSLINGT" !in good); assertTrue("MISSLINGT" in bad && "heil zurück" in bad); assertEquals("", Paws.told("Ich gehe.", all)); assertTrue(p.name in Paws.known(all)); assertEquals("", Paws.known(emptyList()))
        // A choice the narrator writes this way is a roll and is understood.
        val (check, words) = Checks.split("[${Paws.SKILL} ${t.hard.de}] „Los, ${p.name}!“ *${t.act}.*"); assertEquals(Paws.SKILL, check!!.skill); assertEquals(t, Paws.sent(words, all)!!.third) }
    @Test fun choicesKeepTheirMarks() { fun o(t: String) = app.velthar.ai.OutputParser.parse("Text.\nOPTION: $t\nOPTION: Ich warte ab.\nOPTION: Ich gehe fort.").options.first()
        assertEquals("„Los, Komma!“ *Flieg voraus und sieh nach.*", o("„Los, Komma!“ *Flieg voraus und sieh nach.*")); assertEquals("[Tiergespür leicht] „Los, Komma!“ *Flieg voraus.*", o("[Tiergespür leicht] „Los, Komma!“ *Flieg voraus.*")); assertEquals("a lost mark is put back", "Ich rufe *laut*", o("Ich rufe *laut"))
        assertEquals("Ich gehe hinein.", o("**Ich gehe hinein.**")); assertEquals("Ich gehe hinein.", o("„Ich gehe hinein.“")); assertEquals("Ich gehe hinein.", o("*Ich gehe hinein.*")); assertEquals("Ich gehe hinein.", o("„Ich gehe hinein.")) }
}
