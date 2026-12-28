package app.velthar.game

import app.velthar.ai.Prompts
import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class PetCareTest {
    private val ys = Templates.companion("ysolde")!!.toCharacter(); private val pet = ys.petOf!!.name; private val day = 1_790_000_000_000L
    @Test fun rememberedOnceAndCounted() { val one = PetCare.seen(ys, day); assertEquals(ys.affection + 1, one.affection); assertTrue(pet in one.memories.last()); assertTrue("in the sheet", one.memories.last() in Prompts.characterSheet(one))
        assertSame("once a day", one, PetCare.seen(one, day + 1000)); val two = PetCare.seen(one.copy(memories = one.memories + "Etwas anderes"), day + 86_400_000L); assertEquals(1, two.memories.count { pet in it && "2" in it }); assertEquals(one.memories.size + 1, two.memories.size) }
    @Test fun theySaySomethingThatFits() { assertNotEquals(PetCare.line(ys.copy(affection = -20), 0), PetCare.line(ys.copy(affection = 60), 0)); for (n in 0..9) for (a in listOf(-20, 10, 60)) assertTrue(pet in (PetCare.line(ys.copy(affection = a), n) ?: "") || a == 60)
        val alone = Character(id = "x", name = "Ohne Tier"); assertNull(PetCare.line(alone, 0)); assertSame(alone, PetCare.seen(alone, day)) }
}
