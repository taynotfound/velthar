package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class OwnPetsTest {
    @Before fun german() { Lang.en = false }
    private val mara = Character(id = "o", name = "Mara Voss", homeWorld = "halvern", pet = Pet("Mimir", "Kater", "🐾", "Stiehlt Socken."))

    @Test fun aNewPetMovesIn() { val all = OwnPets.follow(null, mara, listOf(mara)); assertEquals(2, all.size); val m = OwnPets.of(mara, all)!!
        assertEquals("Mimir", m.name); assertEquals(Kind.PET, m.kindOf); assertEquals("🐈", m.emoji); assertEquals("halvern", m.homeWorld); assertEquals("Kater von Mara", m.tagline); assertTrue("Socken" in m.categories.getValue("Kernkonzept"))
        assertTrue(OwnPets.atHome(m, all)); assertFalse(OwnPets.atHome(m, listOf(m))); assertFalse(OwnPets.atHome(m, listOf(mara.copy(dead = true), m))); assertTrue(m.canDm)
        assertEquals(1, Profile(characters = all).createdCount) }

    @Test fun nobodyMovesInTwice() { val all = OwnPets.follow(null, mara, listOf(mara)); val again = mara.copy(tagline = "neu"); assertEquals(2, OwnPets.follow(mara, again, all.map { if (it.id == "o") again else it }).size)
        // Sent away: saving the owner does not bring it back, another pet does come.
        assertEquals(1, OwnPets.follow(mara, again, listOf(again)).size); val other = mara.copy(pet = Pet("Odin", "Rabe")); assertEquals("Odin", OwnPets.of(other, OwnPets.follow(mara, other, listOf(other)))!!.name) }

    @Test fun itChangesWithItsSheet() { val all = OwnPets.follow(null, mara, listOf(mara)); val now = mara.copy(pet = Pet("Mimi", "Katze", "🐾", "Schnarcht."))
        val m = OwnPets.of(now, OwnPets.follow(mara, now, all))!!; assertEquals("Mimi", m.name); assertTrue("Schnarcht" in m.categories.getValue("Kernkonzept")); assertEquals(OwnPets.of(mara, all)!!.id, m.id)
        // What the player wrote themselves stays.
        val mine = all.map { if (it.ownerId == "o") it.copy(tagline = "Mein Liebling") else it }; assertEquals("Mein Liebling", OwnPets.of(now, OwnPets.follow(mara, now, mine))!!.tagline) }

    @Test fun whenThePetOrTheOwnerGoes() { val all = OwnPets.follow(null, mara, listOf(mara)); val none = mara.copy(pet = null)
        assertEquals(1, OwnPets.follow(mara, none, all) { false }.size); assertEquals("", OwnPets.follow(mara, none, all) { true }.last().ownerId)
        assertTrue(OwnPets.left("o", all) { false }.isEmpty()); assertEquals("Mimir", OwnPets.left("o", all) { true }.single().name) }

    @Test fun itIsFoundInTheText() { fun of(k: String, t: String) = OwnPets.told(Character(name = "X", categories = mapOf(k to t)))
        assertEquals(Pet("Mimir", "Kater", "🐈"), of("Backstory", "Sie lebt mit einem alten Kater namens Mimir im Leuchtturm.")); assertEquals("Graf Zahn", of("Hobbys", "geht mit dem Wolfshund namens Graf Zahn spazieren")!!.name); assertEquals("Biscuit", of("Backstory", "He has a dog named Biscuit.")!!.name)
        assertNull(of("Backstory", "Sie hat einen Bruder namens Wolf und eine Stadt namens Rabenstein.")); assertNull(of("Backstory", "Sie mag Katzen."))
        assertNull(OwnPets.withTold(Character(name = "Bello", kind = Kind.PET, tagline = "ein Hund namens Bello")).pet) }

    @Test fun nobodyElseGetsOne() { assertNull(OwnPets.make(Character(name = "Ich", isPlayer = true, pet = Pet("A", "Hund")))); assertNull(OwnPets.make(Character(name = "Y"))); assertEquals("Rabe", OwnPets.make(Character(name = "Y", pet = Pet("", "Rabe")))!!.name)
        for (t in Templates.COMPANIONS) t.toCharacter().let { c -> assertEquals(c.petOf != null, OwnPets.make(c) != null) } }
}
