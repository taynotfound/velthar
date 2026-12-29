package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class PromisesTest {
    private val now = 1_800_000_000_000L; private val day = 86_400_000L
    @Test fun aWordIsHeard() {
        for (s in listOf("Ich verspreche dir, dass ich heute früher schlafe.", "Ich ruf meine Schwester an, versprochen!", "I promise I will call my sister.", "I swear I'll be there tomorrow evening.", "Ich habe es dir versprochen: Ich komme am Montag vorbei.", "Ehrenwort, ich bring dir den Knopf zurück.")) assertEquals(s, Promises.read(s))
        assertEquals("Ich räume morgen die Küche auf.", Promises.read("Ich räume morgen die Küche auf. Versprochen!"))
        for (s in listOf("Das kann ich dir nicht versprechen.", "Du hast mir versprochen, dass du kommst.", "Versprichst du mir das?", "Ich verspreche nichts, aber ich versuche es.", "Versprochen!", "Wie versprochen bin ich wieder da.", "Soll ich dir versprechen, dass ich komme?", "Ich habe mein Versprechen gehalten.", "I can't promise that I will come.", "Er hat mir versprochen, dass ich mitdarf.", "Ich gehe jetzt schlafen.", "Ich habe mich nur versprochen, tut mir leid.", "Davon verspreche ich mir wirklich viel.", "Ich habe meiner Mutter versprochen, dass ich komme.", "I swear that dog was as big as a horse, and I ran.", "I promised my sister that I would call."))
            assertNull(s, Promises.read(s)) }
    @Test fun itIsKeptAndToldOnce() {
        val one = Promises.heard(emptyList(), "Ich verspreche dir, dass ich heute früher schlafe.", now); assertEquals(1, one.size)
        assertEquals("the same again is not a second one", one, Promises.heard(one, "Ja, ich verspreche es, ich werde früher schlafen heute.", now + 5))
        assertTrue("Nicht von selbst" in Promises.note(one, "Pim", now + 1000)); val ripe = Promises.note(one, "Pim", now + 2 * day); assertTrue(ripe, "Hat es geklappt?" in ripe && "vor 2 Tagen" in ripe && "Tage von damals" in ripe)
        assertFalse("asked once, then there is rest", "Hat es geklappt?" in Promises.note(Promises.told(one, now + 2 * day), "Pim", now + 3 * day))
        assertEquals(one, Promises.heard(one, "Ich habe mein Versprechen nicht gehalten.", now)); val kept = Promises.heard(one, "Ich hab mein Versprechen gehalten!", now + day); assertTrue(kept.single().kept > 0)
        assertTrue("WORT GEHALTEN" in Promises.note(kept, "Pim", now + day)); assertEquals("", Promises.note(Promises.told(kept, now + day), "Pim", now + day)) }
    @Test fun theChatShowsItAndTheFireKnowsForWhom() {
        val said = "Ich verspreche dir, dass ich heute früher schlafe."; val w = Promise(said, now)
        assertEquals(mapOf(1 to w), Promises.lines(listOf(ChatMessage("user", "Hallo."), ChatMessage("user", said), ChatMessage("assistant", said)), listOf(w)))
        val a = Character(id = "a", name = "Erishti"); val b = Character(id = "b", name = "Kasimir"); val talk = listOf(ChatMessage("assistant", "Na?", speaker = "Erishti"))
        assertEquals("a", Promises.whom(said, listOf(a, b), talk)?.id); assertEquals("b", Promises.whom("Kasimir, $said", listOf(a, b), talk)?.id); assertNull(Promises.whom(said, listOf(a, b), emptyList())); assertNull(Promises.whom("Gute Nacht.", listOf(a, b), talk)) }
    @Test fun theyGiveTheirsToo() { val v = Promises.vowed(emptyList(), "*hebt zwei Finger* Ich verspreche dir, dass ich den Kater füttere. Und du?", now); assertEquals("Ich verspreche dir, dass ich den Kater füttere.", v.single().what)
        assertEquals(v, Promises.vowed(v, "Ja, ich verspreche es: Ich werde den Kater füttern.", now)); assertTrue("geworden ist" !in Promises.vowNote(v, "Pim", now) && "Kater" in Promises.vowNote(v, "Pim", now)); assertTrue("geworden ist" in Promises.vowNote(v, "Pim", now + 2 * day))
        assertEquals(emptyList<Promise>(), Promises.unsaid(v, "Ich verspreche dir, dass ich den Kater füttere.")); assertEquals(v, Promises.unsaid(v, "Nein.")); assertEquals(v, Promises.vowTold(v, now)); assertEquals("", Promises.vowNote(Promises.vowTold(v, now + 2 * day), "Pim", now + 2 * day)); assertEquals(emptyList<Promise>(), Promises.vowed(emptyList(), "Versprichst du mir das?", now)) }
    @Test fun theTaleKnowsWhatWasSaidLately() {
        val c = Character(id = "y", name = "Erishti", promises = listOf(Promise("Ich bring dir den Knopf zurück.", now)))
        val p = Profile(characters = listOf(c), chats = listOf(PrivateChat("y", listOf(ChatMessage("user", "Ich habe Angst vor dem Meer.", time = now - day), ChatMessage("user", "Das ist schon viel zu lange her hier.", time = now - 40 * day)))))
        val t = Promises.forTale(c, p, now); assertTrue(t, "Angst vor dem Meer" in t && "Knopf" in t && "lange her" !in t); assertEquals("", Promises.forTale(Character(id = "z", name = "Z"), p, now)) }

    @Test fun whatTheyMeantToDo() { val e = Intents
        for (s in listOf("*lehnt sich an* Morgen werde ich die Rekruten am Nordwall antreiben. Komm mit.", "Morgen früh muss ich zum alten Pfad, bevor der Schnee kommt.", "Übermorgen will ich die Schlucht bei Rabenfurt durchqueren.", "Tomorrow I'll ride to the north ridge and look for tracks.")) assertTrue(s, e.read(s) != null)
        for (s in listOf("Morgen ist ein anderes Leben, und wir haben noch Zeit.", "Guten Morgen, ich will erst einmal einen Tee trinken.", "Morgen werde ich das alles bereuen, das weißt du.", "Gehst du morgen mit mir zum Markt, was meinst du?", "Vielleicht gehe ich morgen zum Hafen, mal sehen.", "*Morgen werde ich ihm alles sagen, was ich weiß.* Ja.")) assertNull(s, e.read(s))
        val said = e.after(emptyList(), "Morgen werde ich am Nordgrat die Wache führen.", false, now); assertEquals(1, said.size); assertTrue("VOR" in e.note(said, "Dagny", now) && !e.due(said, now))
        val n = e.note(said, "Dagny", now + day); assertTrue(n, e.due(said, now + day) && "HEUTE" in n && "Gestern" in n); assertTrue("vorbei" in e.note(said, "Dagny", now + 2 * day)); assertEquals("", e.note(said, "Dagny", now + 9 * day))
        assertEquals("told once", emptyList<Promise>(), e.after(said, "Kalt war es.", true, now + day)); assertEquals(said, e.after(said, "Hm.", false, now + day)); assertEquals(emptyList<Promise>(), e.unsaid(said, "Morgen werde ich am Nordgrat die Wache führen.")) }

    @Test fun aTaleKeepsItsBeginningAndItsPlans() { val s = Story(title = "Herbst", hook = "Der Hund ist heute bei der Nachbarin."); val h = listOf(ChatMessage("user", "Hallo"))
        assertTrue("Nachbarin" in Premise.note(s, h)); assertEquals("", Premise.note(s, List(9) { h[0] })); assertEquals("", Premise.note(s.copy(hook = ""), h)); assertTrue("SPIELER" in Premise.deed("*Ich lese vor.*")); assertEquals("", Premise.deed("(Weiter)"))
        fun page(text: String, day: Int) = ChatMessage("assistant", text, place = Where("Hütte", "Tag $day, 08:00", ""))
        val plan = page("Brandt sieht auf. »Morgen werde ich die Fallen am Bach einholen.« Das Feuer knackt.", 1)
        val at = { m: List<ChatMessage> -> Intents.tale(s.copy(messages = m), "Und jetzt?") }
        assertEquals("", at(listOf(plan))); assertEquals("same day", "", at(listOf(plan, page("Es wird spät.", 1)))); val n = at(listOf(plan, page("Der Morgen ist grau.", 2))); assertTrue(n, "Fallen am Bach" in n && "heute" in n && "Tag 1" in n)
        assertEquals("only once", "", at(listOf(plan, page("Der Morgen ist grau.", 2), page("Mittag.", 2)))); assertEquals("not told by the narrator", "", at(listOf(page("Morgen werde ich die Fallen am Bach einholen.", 1), page("Grau.", 2)))) }
}
