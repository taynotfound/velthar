package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class TellingTest {
    private val ys = Templates.companion("ysolde")!!.toCharacter(); private fun u(t: String) = ChatMessage("user", t); private fun a(t: String, r: Roll? = null) = ChatMessage("assistant", t, roll = r)
    @Test fun aMoveIsRead() { val m = Telling.read("<move>Ich lege das Ohr an die Tür. „Falsche Tonart“, sage ich.</move>\n<probe>Heimlichkeit mittel</probe>\n<ideas>Das Summen hört auf.|Die Tür ist warm.|Hinter dir hustet jemand.</ideas>", ys, kotlin.random.Random(1))!!
        assertEquals("Ich lege das Ohr an die Tür. „Falsche Tonart“, sage ich.", m.text); assertEquals("Heimlichkeit", m.roll!!.skill); assertEquals(12, m.roll!!.need); assertTrue(m.roll!!.die in 1..20); assertEquals(3, m.ideas.size) }
    @Test fun sloppyAnswersStillCount() { val m = Telling.read("Ich gehe hinein.\n<ideas>Es ist dunkel.|Es ist hell.</ideas>", ys)!!; assertEquals("Ich gehe hinein.", m.text); assertNull(m.roll); assertEquals(2, m.ideas.size); assertNull(Telling.read("<ideas>a|b</ideas>", ys)); assertEquals("Ich renne.", Telling.read("<move>Ich renne.\n<probe>Mut</probe>", ys)!!.text) }
    @Test fun theTellerLearnsTheRoll() { val t = ToldTale(lines = listOf(u("Eine Tür."), a("Ich trete dagegen.", Roll("Kraft", 1, 3, 12)), u("Sie tritt zurück."))); val talk = Telling.talk(t); assertTrue(talk.last().text, "Kraft: PATZER" in talk.last().text); assertTrue(talk[1].text.startsWith("<move>"))
        val long = t.copy(lines = (1..15).flatMap { listOf(u("Teil $it"), a("Zug $it")) } + u("Jetzt.")); val l = Telling.talk(long); assertEquals("user", l.first().role); assertTrue(l.size <= 18) }
    @Test fun whenItMayEnd() { val t = ToldTale(lines = listOf(u("1"), a("1"), u("2"), a("2"), u("3"), a("3"))); assertTrue(Telling.mayEnd(t)); assertFalse(Telling.mayEnd(t.copy(lines = t.lines.take(4)))); assertFalse(Telling.mayEnd(t.copy(lines = t.lines + u("4")))); assertFalse(Telling.mayEnd(t.copy(closing = "Aus."))); assertNull(Telling.running(Profile(told = listOf(t.copy(closing = "Aus."))))) }
    @Test fun titlesAndPlaces() { val was = Lang.en; try { Lang.en = false; Telling.BEGINNINGS.forEach { (de, en) -> assertEquals(de.first, Telling.title(de.second)); listOf(de, en).forEach { assertNotNull(it.second, app.velthar.ui.roomFor(it.second)) } } } finally { Lang.en = was }
        assertEquals("Es regnet", Telling.title("Es regnet. Du bist nass.")); assertTrue(Telling.title("Du gehst sehr lange über einen sehr langen Weg und nichts passiert").length <= 36); assertEquals(3, Telling.beginnings(1).toSet().size) }
    @Test fun itIsRememberedAsATale() { assertTrue(Telling.memory("<move>x</move><memory>Die Tür war netter als ich.</memory>", ToldTale(title = "Die Tür")).let { "Die Tür" in it && "netter" in it }) }
}
