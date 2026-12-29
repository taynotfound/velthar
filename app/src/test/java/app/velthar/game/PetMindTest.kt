package app.velthar.game

import app.velthar.data.*
import app.velthar.ui.street.Animals
import org.junit.Assert.*
import org.junit.Test

class PetMindTest {
    private val now = 1_800_000_000_000L; private val h = 3_600_000L
    private val ys = Templates.companion("ysolde")!!.toCharacter().copy(affection = 60); private val pet = OwnPets.make(ys)!!; private val p = Profile(characters = listOf(ys, pet))
    private fun u(t: String, ago: Long = 0) = ChatMessage("user", t, time = now - ago)
    @Test fun commandsAreCalledOut() { val t = PetMind.Trick.SIT; for (x in listOf("Sitz!", "Komma, sitz!", "Sitz, Komma!", "„Sitz!“")) assertTrue(x, t.isIn(x)); for (x in listOf("Da ist ein Sitzplatz.", "Ich sitze hier.", "Der Sitz ist kaputt.")) assertFalse(x, t.isIn(x))
        assertTrue(PetMind.Trick.FETCH.isIn("Hol das Stöckchen!")); assertFalse(PetMind.Trick.COME.isIn("Komma ist da.")); assertTrue(PetMind.Trick.COME.isIn("Komm her!")) }
    @Test fun learnedByPractice() { fun n(k: Int) = PetMind.note(pet, p, List(k) { u("Pfote!") }, now, 14)
        assertTrue("Noch nie richtig" in n(1)); assertTrue("Halb gelernt" in n(3)); assertTrue("Es sitzt" in n(5) && "Kann schon sicher: Pfote" in n(5)); assertFalse("KOMMANDO" in PetMind.note(pet, p, listOf(u("Pfote!"), u("Hallo.")), now, 14)) }
    @Test fun itHasNeeds() { fun m(l: List<ChatMessage>, hour: Int = 14, k: Animals.Kind? = Animals.Kind.DOG) = PetMind.mood(k, l, now, hour).joinToString()
        assertTrue("hungrig" in m(listOf(u("Hallo")))); assertTrue("satt" in m(listOf(u("Hier, ein Stück Käse.")))); assertTrue("pappsatt" in m(List(3) { u("Noch ein Leckerli.") })); assertTrue("ausgetobt" in m(List(4) { u("Ich werfe den Ball.") }))
        assertTrue("lange nicht" in m(listOf(u("Hallo", 60 * h), u("Da bin ich")))); assertTrue("hellwach" in m(listOf(u("Hallo")), 23, Animals.Kind.OWL)); assertTrue("müde" in m(listOf(u("Hallo")), 23)); assertTrue("bleibt einfach da" in m(listOf(u("Ich bin traurig")))) }
    @Test fun itKnowsItsPerson() { assertNotNull(PetMind.species(pet, p)); val n = PetMind.note(pet, p, listOf(u("Hallo")), now, 14); assertTrue(n, "SEIN MENSCH ist Erishti" in n && "Familie" in n); assertTrue("ist tot" in PetMind.note(pet, p.copy(characters = listOf(ys.copy(dead = true), pet)), listOf(u("Hallo")), now, 14)); assertTrue("bestechen" in PetMind.note(pet, p.copy(characters = listOf(ys.copy(affection = -20), pet)), listOf(u("Hallo")), now, 14)) }
    @Test fun itsPersonHearsOfIt() { assertEquals("", PetMind.note(ys, p, listOf(u("Hallo")), now, 14)); val c = PrivateChat(pet.id, messages = List(5) { u("Pfote!", h) } + u("Hier, Käse.", h)); val n = PetMind.note(ys, p.copy(chats = listOf(c)), listOf(u("Hallo")), now, 14); assertTrue(n, "Käse" in n && "beigebracht: Pfote" in n); assertEquals("long ago", "", PetMind.note(ys, p.copy(chats = listOf(c.copy(messages = listOf(u("Käse", 100 * h))))), listOf(u("Hallo")), now, 14)) }
    @Test fun oneAnimalNotTwo() { assertTrue("DASSELBE" in PetMind.once(listOf(ys, pet))); assertEquals("", PetMind.once(listOf(pet))); assertEquals(1, Paws.along(listOf(ys, pet)).size); val (c, a) = Paws.along(listOf(pet)).single(); assertEquals(pet.id, c.id); val t = Paws.talents(a.species).first(); assertEquals(Paws.talents(ys.petOf!!.species), Paws.talents(a.species))
        assertTrue("ist selbst Begleiter" in Paws.told(Paws.words(a, t), listOf(pet))) }
}
