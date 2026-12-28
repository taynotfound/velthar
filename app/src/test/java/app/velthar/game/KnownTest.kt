package app.velthar.game

import app.velthar.data.ChatMessage
import app.velthar.data.GameState
import app.velthar.data.Story
import org.junit.Assert.*
import org.junit.Test

class KnownTest {
    private fun who(id: String, name: String) = Local(id, name, "", "", "")
    private fun story(vararg told: String) = Story(title = "x", messages = told.map { ChatMessage("assistant", it) }, state = GameState(quests = listOf("alt", "neu")))

    @Test fun onlyWhoAppearedKnowsYou() {
        val all = listOf(who("a", "Lomo Schwarzhand"), who("b", "Siga Nebelfuß"), who("c", "Mal Birkenfuß"), who("d", "Siga Haselbiss"))
        assertEquals(setOf("a", "b"), Known.people(story("Lomos Stand ist leer. Siga Nebelfuß lauscht. Er malt."), all))   // "malt" is not Mal, the other Siga was not there
        assertEquals(emptySet<String>(), Known.people(null, all)); assertEquals(listOf("neu", "alt"), Known.open(story("x"))); assertNull(Known.last(story("Nichts."), all[0]))
    }
    @Test fun theLastSentencesAboutThem() {
        assertEquals("Lomo nickt. „Bis morgen.“", Known.last(story("Früher war Lomo hier.", "Es regnet. *Lomo* nickt. „Bis morgen.“ Die Glocke läutet."), who("a", "Lomo Schwarzhand")))
        assertTrue(Known.last(story("Lomo " + "geht weiter und ".repeat(40) + "Ende."), who("a", "Lomo Schwarzhand"))!!.length <= 220)
    }

    private val now = 1_800_000_000_000L; private val lomo = who("a", "Lomo Schwarzhand"); private val siga = who("b", "Siga Nebelfuß")
    private fun visit() = Story(messages = listOf(ChatMessage("user", "*Ich bin in Schwanenbühl, am Markt, und spreche Lomo Schwarzhand an.*", time = 0), ChatMessage("assistant", "Lomo sieht auf. „Was darf es sein?“", time = now - 3 * 86_400_000L), ChatMessage("user", "Ich lehne mich vor. „Dein Käse ist gestohlen, oder?“"), ChatMessage("assistant", "Er wird blass. „Komm am Abend wieder.“", time = now - 3 * 86_400_000L), ChatMessage("user", "*Ich bin in Schwanenbühl, am Brunnen, und sehe mich um.*"), ChatMessage("assistant", "Es plätschert.", time = now)))
    @Test fun theyTakeUpWhatYouSaid() { val n = Known.again(visit(), lomo, now); assertTrue(n, "vor 3 Tagen" in n && "Dein Käse ist gestohlen" in n && "Komm am Abend wieder" in n && "plätschert" !in n) }
    @Test fun othersHaveHeard() { val n = Known.again(visit(), siga, now); assertTrue(n, "MAN REDET: Lomo Schwarzhand" in n && "zum ersten Mal" in n); assertEquals("", Known.again(null, siga, now)); assertEquals("", Known.again(visit().let { it.copy(messages = it.messages.take(2)) }, siga, now)) }
    @Test fun aWordGivenInTheStreetIsAskedAbout() { val v = visit().let { it.copy(messages = it.messages + listOf(ChatMessage("user", "*Ich bin in Schwanenbühl, am Markt, und spreche Lomo Schwarzhand an.*", time = now), ChatMessage("user", "Ich gebe ihm die Hand. „Ich verspreche dir, dass ich den Käse finde.“", time = now), ChatMessage("assistant", "Lomo nickt.", time = now))) }
        assertEquals("Ich verspreche dir, dass ich den Käse finde.", Known.word(v, lomo)); assertNull(Known.word(v, siga)); assertTrue("den Käse finde" in Known.greeting(v, lomo, 1)); assertTrue("sein Wort" in Known.again(v, lomo, now)) }
    @Test fun wordGetsRound() { val v = visit(); val days = (1L..10L).mapNotNull { Known.rumour(v, siga, it, now) }; assertEquals("two days in five", 4, days.size); assertTrue(days.all { "Lomo" in it }); assertNull((1L..10L).firstNotNullOfOrNull { Known.rumour(v, lomo, it, now) }); assertNull((1L..10L).firstNotNullOfOrNull { Known.rumour(v, siga, it, now + 40 * 86_400_000L) }) }
    @Test fun theyQuoteOnlyWhatWasSaidAloud() { assertTrue("Dein Käse ist gestohlen, oder?" in Known.greeting(visit(), lomo, 1)); assertEquals(Known.hello(siga, 1), Known.greeting(visit(), siga, 1)); assertNull(Known.quotable("Ich stehle ihm den Beutel.")); assertEquals("Wo ist der Bürgermeister?", Known.quotable("Wo ist der Bürgermeister?")); assertEquals("„Er sagte: ‚Nein.‘ Ja.“", Known.inQuotes("Er sagte: „Nein.“ Ja.")) }
}
