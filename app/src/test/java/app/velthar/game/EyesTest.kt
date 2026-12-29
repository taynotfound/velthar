package app.velthar.game

import app.velthar.ai.Prompts
import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class EyesTest {
    private val ys = Templates.companion("ysolde")!!.toCharacter(); private val br = Templates.companion("brann")!!.toCharacter()
    private val s = Story(id = "s", title = "Die Brücke", companionIds = listOf(ys.id, br.id), summary = "Später brannte die Brücke.", summarizedCount = 4, messages = listOf(ChatMessage("user", "Ich gehe."), ChatMessage("assistant", "Hedda stellt den Korb ab. Brandt nickt.", place = Where("Brücke", "Abend", "Regen")),
        ChatMessage("user", "Ich warte."), ChatMessage("assistant", "Nichts geschieht."), ChatMessage("user", "Ich zünde sie an."), ChatMessage("assistant", "Die Brücke brennt.")))
    private val p = Profile(characters = listOf(ys, br), stories = listOf(s))

    @Test fun pagesOnlyAndAlsoAfterTheEnd() { assertTrue(Eyes.may(s, p, 1)); assertFalse("your own move", Eyes.may(s, p, 0)); assertFalse(Eyes.may(s, p, 9)); assertFalse(Eyes.may(s, p, -1)); assertTrue(Eyes.may(s.copy(ending = Ending("Aus")), p, 1)); assertFalse(Eyes.may(s.copy(companionIds = emptyList()), p, 1)); assertFalse(Eyes.may(s.copy(learn = "en"), p, 1))
        assertEquals("the page speaks of Brandt", br.id, Eyes.order(s, p, 1).first().id); assertTrue("the dead saw it, too", Eyes.may(s.copy(companionIds = listOf(ys.id)), p.copy(characters = listOf(ys.copy(dead = true))), 1)) }
    @Test fun nobodyKnowsWhatComesLater() { val t = Eyes.scene(s, 1); assertTrue(t, "Hedda" in t && "ORT: Brücke" in t && "Regen" in t); assertFalse(t, "brannte" in t || "Nichts geschieht" in t || "Ich warte" in t); assertTrue("brannte" in Eyes.scene(s, 5)) }
    @Test fun itStaysBetweenThePageAndYou() { val t = Asides.added(s, Eyes.aside(ys, 5, "Es roch nach Pech.")); assertEquals("Es roch nach Pech.", Eyes.seen(t, 5, ys.id)!!.told); assertNull(Eyes.seen(t, 5, br.id)); assertNull(Eyes.seen(t, 1, ys.id))
        assertTrue(Asides.with(t, ys.id).isEmpty()); assertEquals("", Asides.note(t, listOf(ys, br))); assertTrue(Eavesdrop.may(t, p)); val w = StoryBook.parts(t).filterIsInstance<StoryBook.Whisper>().single(); assertTrue(w.eyes) }
    @Test fun namesAndAnimals() { val was = Lang.en; try { Lang.en = false; assertEquals("Mit Erishtis Augen", Eyes.title("Erishti")); assertEquals("Mit Jonas’ Augen", Eyes.title("Jonas")) } finally { Lang.en = was }
        val w = Prompts.BUILTIN_WORLDS.first(); assertFalse("Tierlogik" in Prompts.eyesSystem(ys, s, w, p, null)); assertTrue("Tierlogik" in Prompts.eyesSystem(br.copy(kind = Kind.PET), s, w, p, null)) }
    @Test fun theCameraKnowsWhomItMeans() { assertTrue(Eyes.ofYou("Deine Hand lag schon am Beutel.")); assertTrue(Eyes.ofYou("Ich habe dich angesehen.")); assertFalse(Eyes.ofYou("Das Dunkle roch nach Pech.")); assertFalse("said to Hedda", Eyes.ofYou("Brandt knurrte: „Du lügst.“"))
        assertEquals(listOf("Der Korb hat geklirrt.", "Nicht laut."), Eyes.sentences("Der Korb hat geklirrt.\n\nNicht laut.")) }
    @Test fun nobodyDropsInOnADream() { val old = Story(id = "o", title = "Alt"); assertNull(Returns.due(s.copy(tags = listOf(Dreams.tag(ys.id))), p.copy(stories = listOf(old, s)))) }
}
