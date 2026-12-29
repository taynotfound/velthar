package app.velthar.game

import org.junit.Assert.*
import org.junit.Test

class MeetingTest {
    @Test fun whereYouAreAfterAReply() { val now = 1_790_000_000_000L; val h = 3_600_000L; fun c(s: String, ago: Long = 1) = app.velthar.data.Character(name = "Erishti", scene = s, sceneAt = now - ago * h)
        fun after(c: app.velthar.data.Character, said: String, where: String? = null, nudge: Boolean = false) = Life.sceneAfter(c, said, where, nudge, now)
        assertEquals("am Hafen", after(c("am Hafen"), "Schön hier.")); assertEquals("an old scene is over", "", after(c("am Hafen", 50), "Na, wie geht's?")); assertEquals("auf dem Schiff", after(c("am Hafen"), "Komm mit.", "auf dem Schiff"))
        assertEquals("", after(c("am Hafen"), "Tschüss.", "Getrennt")); assertEquals("", after(c("am Hafen"), "Ich muss jetzt nach Hause. Bis morgen!")); assertEquals("am Hafen", after(c("am Hafen"), "", nudge = true)); assertEquals("in der Taverne", after(c(""), "*Wir sitzen zusammen in der Taverne.*"))
        assertEquals("the adventure goes on", "in »X« · Wald", after(c("in »X« · Wald"), "Bis morgen!")); assertNull(Life.placeOf("in »X« · Wald", now)); assertNull(Life.placeOf("", now)); assertEquals("am Hafen", Life.placeOf("am Hafen", now)?.place) }
    @Test fun thePlacesYouShared() { fun a(p: String?, t: Long) = app.velthar.data.ChatMessage("assistant", "…", time = t, place = p?.let { app.velthar.data.Where(it) })
        val c = app.velthar.data.Character(id = "y", name = "Erishti")
        val chat = listOf(a(null, 1), a("am Hafen", 2), a("am Hafen", 3), a(null, 4), a("am Hafen", 5), a("im Wald", 6)); val met = Journey.meetings(chat); assertEquals(listOf(2L, 5L, 6L), chat.filter { it in met.keys }.filter { met[it] != null }.map { it.time })
        val s = app.velthar.data.Story(id = "s", title = "Die Brücke", companionIds = listOf("y"), messages = listOf(a("Höhle", 7), a("Wald", 8))); val all = Journey.together(c, chat, listOf(s, s.copy(id = "o", companionIds = emptyList())))
        assertEquals(listOf("Wald" to "s", "Höhle" to "s", "am Hafen" to "y"), all.map { it.where.place to it.id }); assertEquals(4, all.last().at) }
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
