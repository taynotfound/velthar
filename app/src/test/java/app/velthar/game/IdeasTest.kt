package app.velthar.game

import app.velthar.data.Lang
import app.velthar.ui.roomFor
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class IdeasTest {
    private val was = Lang.en
    @After fun back() { Lang.en = was }

    @Test fun everyBeginningHasAPicture() { for (en in listOf(false, true)) { Lang.en = en
        for (w in listOf("velthar", "carmesin", "halvern", "neonia", "aschezeit", "sternfahrt", "winzig")) repeat(200) { val i = Ideas.roll(w, Random(it))
            assertTrue(i.title.isNotBlank()); assertNotNull("$w: ${i.hook}", roomFor(i.hook, w)); assertTrue(Ideas.ours(i.hook)) } } }

    @Test fun theDiceNeverRepeatThemselves() { var last = ""; repeat(200) { val i = Ideas.roll("velthar", Random(it), last); assertNotEquals(last, i.title); last = i.title } }

    @Test fun whatThePlayerWroteIsTheirs() { assertTrue(Ideas.ours(" ")); assertFalse(Ideas.ours("Ich wache auf und bin eine Katze."))
        assertFalse(Ideas.ours(Ideas.roll("velthar", Random(3)).hook + " Und ich habe Hunger."))
        assertFalse(Ideas.ours(Ideas.roll("velthar", Random(3)).hook.replaceFirst(". ", ". Ich habe Hunger. "))) }

    @Test fun aNameFromTheFirstWords() { assertEquals("Ich bin eine Katze", Ideas.titleFor("Ich bin eine Katze. Was nun?")); val long = Ideas.titleFor("Eine sehr lange Geschichte über einen Leuchtturm, der niemals schläft"); assertTrue(long, long.length <= 38 && long.endsWith(" …"))
        Lang.en = false; assertEquals("Ohne Titel", Ideas.titleFor("  ")) }
}
