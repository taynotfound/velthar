package app.velthar.game

import app.velthar.data.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class KitchenTest {
    @After fun german() { Lang.en = false }
    private fun buy(day: Long, shop: String, vararg items: Pair<String, Long>) = BookEntry(kind = BookEntry.SPEND, day = day, what = shop, cents = items.sumOf { it.second }, category = "FOOD", items = items.map { LifeItem(it.first, it.second) }, receipt = true)
    private val book = LifeBook(kitchen = Kitchen(), entries = listOf(buy(100, "REWE", "BIO SPAGHETTI" to 129, "PASSIERTE TOMATEN" to 89, "ZWIEBELN 1KG" to 149, "KNOBLAUCH" to 79, "VOLLMILCH 3,5" to 119, "Pfand" to 25, "Pfandrückgabe" to -200, "KARTOFFELCHIPS" to 199), buy(60, "Lidl", "Vollmilch" to 95, "Hähnchenbrust" to 499)))

    @Test fun receiptsFillTheShelf() {
        assertEquals(setOf("pasta", "passata", "onion", "garlic", "milk"), Kitchens.pantry(book, 101).map { it.id }.toSet()); assertFalse(Kitchens.pantry(book, 120).any { it.id == "milk" })
        for ((said, id) in listOf("Kokosmilch" to "coconut", "Kidneybohnen" to "beans", "Rinderhackfleisch" to "mince", "Ei Freiland 10er" to "egg", "Haferdrink" to "plantmilk", "Apfelsaft" to null, "Schokoriegel Erdnuss" to null, "Batterien" to null, "Erdnussmus" to "peanutbutter", "Reis" to "rice", "Blumenkohl" to "cauliflower")) assertEquals(said, id, Food.named(said)?.id)
        val gone = book.copy(kitchen = Kitchen(gone = mapOf("milk" to 100L), got = mapOf("tofu" to 99L))); val home = Kitchens.pantry(gone, 101).map { it.id }; assertFalse("milk" in home); assertTrue("tofu" in home)
        assertEquals(listOf("Lidl", "REWE"), Kitchens.prices(book, "milk", 101).map { it.shop }); assertEquals("app:tomatopasta", Kitchens.ideas(book, 101).first().id); assertTrue(Kitchens.lacking(Kitchens.ideas(book, 101).first(), book, 101).isEmpty())
        assertNotEquals("app:tomatopasta", Kitchens.ideas(book.copy(kitchen = Kitchen(cooked = mapOf("app:tomatopasta" to 100L))), 101).first().id)
    }
    @Test fun whatMustNotBeEatenNeverComesUp() {
        for (en in listOf(false, true)) { Lang.en = en; val all = Kitchens.ideas(LifeBook(kitchen = Kitchen()), 1, 99); assertEquals(16, all.size); all.forEach { d -> assertTrue(d.name, d.steps.size in 2..5 && Kitchens.needs(d).size == d.need.size && Kitchens.needs(d).all { it.second.isNotBlank() }) }
            val rules = Allergen.entries.map { Kitchen(avoid = setOf(it.name)) } + Kitchen(diet = "VEGAN") + Kitchen(diet = "VEGGIE") + Kitchen(also = "Pilze, Schwein")
            for (k in rules) { val no = Food.ALL.filter { !Kitchens.allowed(it, k) }; assertTrue("$k", no.isNotEmpty())
                for (d in Kitchens.ideas(LifeBook(kitchen = k), 1, 99)) { assertTrue(Kitchens.needs(d).none { it.first in no }); val text = Kitchens.harmless(d.steps.joinToString(" "), k); assertEquals("${d.name} $k", emptyList<String>(), no.filter { it.words.containsMatchIn(text) }.map { it.id }) } } }
        // The app's own steps never mention food that is not on the list of ingredients.
        Lang.en = false; for (d in Kitchens.ideas(LifeBook(kitchen = Kitchen()), 1, 99)) { val need = Kitchens.needs(d).map { it.first }; val text = need.flatMap { it.both }.filter { it.length > 4 }.sortedByDescending { it.length }.fold(d.steps.joinToString(" ")) { t, w -> t.replace(w, " ", true) }; val said = Food.ALL.filter { !it.staple && it.words.containsMatchIn(text) }; assertTrue(d.name + (said - need.toSet()).map { it.id }, need.containsAll(said.filter { it.id != "tomato" || need.none { n -> n.id == "passata" } })) }
    }
    @Test fun ownWordsForAllergies() {
        fun no(s: String) = Food.ALL.filter { !Kitchens.allowed(it, Kitchen(also = s)) }.map { it.id }
        assertTrue(no("Milch").containsAll(listOf("milk", "butter", "cheese", "cream", "yogurt", "feta", "quark"))); assertTrue(no("Laktose").contains("cheese")); assertTrue(no("Nuss").containsAll(listOf("nuts", "tahini"))); assertTrue(no("Nüsse").contains("nuts")); assertTrue(no("Weizen").contains("pasta")); assertTrue(no("Schweinefleisch").contains("bacon")); assertEquals(listOf("mushroom"), no("Pilze"))
        assertEquals(listOf("Kiwi"), Kitchens.unknown(Kitchen(also = "Kiwi, Ei, Paprika"))); assertTrue(no("").isEmpty())
    }
    @Test fun theAiCannotSmuggleAnythingIn() {
        val milk = Kitchen(avoid = setOf("MILK")); fun raw(need: String, steps: String) = "Gern! {\"name\":\"Pfannenzauber\",\"min\":20,\"need\":$need,\"steps\":[\"Reis kochen und abgießen.\",\"$steps\"]}"
        assertNotNull(Kitchens.dish(raw("[[\"Reis\",\"200 g\"],[\"coconut\",\"1 Dose\"]]", "Kokosmilch dazu, 10 Minuten köcheln."), milk))
        assertNull(Kitchens.dish(raw("[[\"rice\",\"200 g\"],[\"cheese\",\"50 g\"]]", "Alles mischen."), milk)); assertNull(Kitchens.dish(raw("[[\"rice\",\"200 g\"],[\"carrot\",\"2\"]]", "Mit Parmesan bestreuen."), milk)); assertNull(Kitchens.dish(raw("[[\"rice\",\"200 g\"],[\"unicorn\",\"1\"]]", "Alles mischen."), Kitchen())); assertNull(Kitchens.dish("Nein.", Kitchen()))
        val d = Kitchens.dish(raw("[[\"rice\",\"200 g\"],[\"cheese\",\"50 g\"]]", "Käse darüber."), Kitchen())!!; assertEquals(20, d.minutes); assertFalse(Kitchens.fits(d, milk)); val asked = Kitchens.asked(LifeBook(kitchen = milk), 1); assertFalse("cheese" in asked)
    }
    @Test fun goalsBecomeSteps() {
        val p = Goals.read("{\"say\":\"*nickt* Na dann los.\",\"steps\":[\"1. Heute drei Seiten lesen\",\"Ein Buch neben das Bett legen\",\"\",\"Ein Buch neben das Bett legen\"]}")!!; assertEquals("Na dann los.", p.first); assertEquals(listOf("Heute drei Seiten lesen", "Ein Buch neben das Bett legen"), p.second)
        assertNull(Goals.read("{\"say\":\"Hm\",\"steps\":[]}")); assertNull(Goals.read("nö")); assertNull(Goals.answer("Führerschein machen")); assertNotNull(Goals.answer("10 kg abnehmen")); assertTrue(Goals.answer("ich will sterben")!!.contains("0800"))
        val g = Goal(what = "Lesen", steps = p.second.map { GoalStep(it) }); assertEquals("Heute drei Seiten lesen", Goals.next(g)!!.text); assertTrue(Goals.reached(g.copy(steps = g.steps.map { it.copy(done = 5) }))); assertTrue("Lesen" in Goals.note(listOf(g))); assertEquals("", Goals.note(emptyList()))
    }
}
