package app.velthar.game

import org.junit.Assert.*
import org.junit.Test

class MeetingTest {
    @Test fun thePlayerSaysWhereYouBothAre() {
        assertEquals("an Deck der Seeschwalbe", Life.placeSaid("*Wir stehen an Deck der Seeschwalbe, der Wind zerrt an uns.* Wie lange noch?"))
        assertEquals("am Hafen", Life.placeSaid("Schau mal. Wir sind jetzt am Hafen!")); assertEquals("in der Taverne", Life.placeSaid("*Wir sitzen zusammen in der Taverne und trinken.*"))
        assertEquals("on the deck", Life.placeSaid("We are standing around. We are now on the deck.")); assertEquals("in the old cave", Life.placeSaid("*We're in the old cave.*"))
        for (t in listOf("Sind wir bald am Hafen?", "Wir sind nicht im Wald.", "Wie war dein Tag?", "Wir sind am Hafen?", "Wenn wir am Hafen sind, sage ich es dir.", "Ich war gestern in der Taverne.")) assertNull(t, Life.placeSaid(t))
    }
    @Test fun goodbyeEndsIt() {
        for (t in listOf("Ich muss jetzt nach Hause. Bis morgen!", "Ich geh dann mal heim.", "Bis später!", "Ich muss langsam los.", "Mach's gut.", "I have to go home now", "See you tomorrow!")) assertTrue(t, Life.leaves(t))
        for (t in listOf("Gehen wir zusammen nach Hause?", "Bis morgen früh müssen wir den Pass erreichen.", "Ich will hier weg!", "Gute Nacht, ich lege mich ans Feuer.", "Wie war dein Tag?")) assertFalse(t, Life.leaves(t))
    }
}
