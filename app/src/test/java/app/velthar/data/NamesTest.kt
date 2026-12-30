package app.velthar.data

import org.junit.Assert.assertEquals
import org.junit.Test

class NamesTest {
    @Test fun aTitleIsNotAName() {
        for ((full, call) in listOf("Meister Merowech" to "Merowech", "Erishti vom Turm" to "Erishti", "Pim" to "Pim", "Frau Dr. Holm" to "Holm", "Tante" to "Tante", "Tante Else Brandt" to "Else", "Captain Reyes" to "Reyes", "Die Alte am Tor" to "Die Alte am Tor", " Hedda " to "Hedda", "" to "", "Herr Doktor" to "Doktor", "Grafit Müller" to "Grafit"))
            assertEquals(full, call, full.callName())
    }
    @Test fun newNamesAreTakenEverywhereOrNowhere() {
        fun old(id: String) = Character(id = id, name = Templates.companion(id)!!.name.let { NewNames.OLD[id]!!.let { (was, now) -> it.replace(now, was) } }, fromTemplate = id)
        val p = Profile(name = "Tay", characters = listOf(old("ysolde"), old("harrik"), old("kaelen"), Character(id = "own", name = "Juna Berg"), old("juna")),
            chats = listOf(PrivateChat("ysolde", listOf(ChatMessage("assistant", "*lacht*\nYsoldes Kreide, Kaelens Hut, Juna und Ysoldenburg", speaker = "Ysolde Rabenhain", time = 5)))))
        assertEquals("Juna is somebody else's name, too", listOf("Ysolde", "Harrik", "Kaelen"), NewNames.due(p).map { it.first }); val q = NewNames.take(p)
        assertEquals(listOf("Erishti Rabenhain", "Meister Merowech", "Cassius Nebelwacht", "Juna Berg", "Juna Lerchensang"), q.characters.map { it.name }); assertEquals(listOf("ysolde", "harrik", "kaelen", "own", "juna"), q.characters.map { it.id })
        val m = q.chats.single().messages.single(); assertEquals("*lacht*\nErishtis Kreide, Cassius’ Hut, Juna und Ysoldenburg", m.text); assertEquals("Erishti Rabenhain", m.speaker); assertEquals(p.id, q.id); assertEquals(emptyList<Any>(), NewNames.due(q)); assertEquals(q, NewNames.take(q))
        assertEquals("Ysolde wartet.", NewNames.local("Erishti wartet.", p)); assertEquals("Erishti wartet.", NewNames.local("Erishti wartet.", q))
        for ((id, n) in NewNames.OLD) assertEquals(id, true, Templates.companion(id)!!.name.contains(n.second))
        for (t in Templates.COMPANIONS) { val c = t.toCharacter(); val all = (c.categories.values + c.tagline + c.outfit + c.items).joinToString("\n"); for ((was, _) in NewNames.OLD.values) assertEquals("${t.id} still says $was", false, Regex("(?<!\\p{L})$was(?!\\p{L})").containsMatchIn(all)) } }
    @Test fun nobodyIsNamedAfterAGod() { val all = PeopleNames.POOLS.flatMap { it.first + it.second }; assertEquals(true, all.size > 300 && all.none { it in setOf("Thor", "Tyr", "Freya", "Diana", "Lakshmi", "Brigid", "Ares", "Luna") }); assertEquals(all.size, all.filter { it.isNotBlank() }.size) }
    @Test fun everyCompanionHasARealCallName() { for (c in Templates.COMPANIONS) assertEquals(c.name, false, c.name.callName().lowercase() in setOf("meister", "meisterin", "der", "die", "dr.", "lady", "kapitän")) }
}
