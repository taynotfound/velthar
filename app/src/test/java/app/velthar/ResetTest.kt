package app.velthar

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ResetTest {
    private fun vm() = AppViewModel(ApplicationProvider.getApplicationContext<Application>()).also { v ->
        v.updateProfile { it.copy(onboarded = true, name = "Tay") }
    }

    @Test fun companionForgetsEverything() {
        val vm = vm()
        val y = vm.adoptTemplate(Templates.COMPANIONS[0])
        val b = vm.adoptTemplate(Templates.COMPANIONS[1])
        val start = y.affection
        val yFirst = y.name.substringBefore(' ')
        vm.updateProfile { p -> p.copy(
            chats = listOf(PrivateChat(y.id, listOf(ChatMessage("user", "Hi"), ChatMessage("assistant", "Hallo.", speaker = y.name)), summary = "alt")),
            inventory = p.bag + "Rabenfeder", itemNotes = mapOf("Rabenfeder" to "von $yFirst · 1.12."),
            characters = p.characters.map {
                when (it.id) {
                    y.id -> it.copy(affection = 55, memories = listOf("m"), milestones = listOf("Erster Kuss"), playerFacts = listOf("Tay mag Katzen"),
                        lifeLog = listOf(LifeEntry(1, "🍺 Taverne", "x", yFirst)), inventory = listOf("Nichts mehr"), nextNudge = "Na?")
                    b.id -> it.copy(lifeLog = listOf(LifeEntry(1, "🍺 Taverne", "von Erishti erzählt", yFirst), LifeEntry(2, "🌲 Wald", "eigenes", b.name.substringBefore(' '))))
                    else -> it
                }
            },
        ) }
        vm.resetCompanion(y.id, resetBag = true, dropGifts = true)
        val r = vm.character(y.id)!!
        assertTrue(vm.chatFor(y.id).messages.isEmpty()); assertEquals("", vm.chatFor(y.id).summary)
        assertEquals(start, r.affection)
        assertTrue(r.memories.isEmpty() && r.milestones.isEmpty() && r.playerFacts.isEmpty() && r.lifeLog.isEmpty() && r.nextNudge.isEmpty())
        assertEquals(Templates.COMPANIONS[0].inventory, r.items)              // starting items again
        assertFalse(vm.profile.bag.contains("Rabenfeder"))                   // her gift left your bag
        assertEquals(listOf("eigenes"), vm.character(b.id)!!.lifeLog.map { it.text })   // Brandt forgets what she told, keeps his own
        assertEquals(y.name, r.name)                                          // she herself stays
    }

    @Test fun storyStartsOverAndTakesBackWhatItDid() {
        val vm = vm()
        val y = vm.adoptTemplate(Templates.COMPANIONS[0])
        val s = Story(title = "Test", companionIds = listOf(y.id), messages = listOf(
            ChatMessage("user", "Ich helfe ihr."),
            ChatMessage("assistant", "Sie lächelt.", bond = mapOf(y.name.substringBefore(' ') to 3), milestone = "${y.name.substringBefore(' ')}: Gerettet"),
        ), state = GameState(location = "Turm", gold = 99, quests = listOf("Q")), summary = "alt", learn = "it")
        vm.createStory(s)
        vm.updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == y.id) it.copy(affection = it.affection + 3, milestones = listOf("Gerettet", "Anderes", "Erster Streit (Test)"), scene = "in »Test« · Turm") else it }) }
        vm.restartStory(s.id)
        val r = vm.story(s.id)!!
        assertTrue(r.messages.isEmpty() || r.messages.all { it.role != "assistant" })   // the first scene may already be on its way
        assertEquals(GameState(), r.state); assertEquals("", r.summary)
        assertEquals("Test", r.title); assertEquals(listOf(y.id), r.companionIds)
        assertEquals(y.affection, vm.character(y.id)!!.affection)
        assertEquals(listOf("Anderes"), vm.character(y.id)!!.milestones)
        assertEquals("the people there still speak their language", "it", r.learn); assertEquals("", vm.character(y.id)!!.scene)
        vm.updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == y.id) it.copy(scene = "in »Test« · Turm") else it }) }; vm.deleteStory(s.id); assertEquals("", vm.character(y.id)!!.scene)
    }

    @Test fun itStartsWhereItBegan() { val vm = vm(); val y = vm.adoptTemplate(Templates.COMPANIONS[0])
        vm.createStory(Story(id = "d", title = "Traum", companionIds = listOf(y.id), messages = listOf(ChatMessage("user", "(Starte.)"), ChatMessage("assistant", "Es schneit Buchstaben.", place = app.velthar.data.Where("Bibliothek ohne Dach", "Nacht, im Traum", "Nebel")), ChatMessage("user", "Weiter."), ChatMessage("assistant", "Weiter.", place = app.velthar.data.Where("Brücke"))), state = GameState(location = "Brücke", gold = 5)))
        vm.restartStory("d"); assertEquals(GameState(location = "Bibliothek ohne Dach", time = "Nacht, im Traum", weather = "Nebel"), vm.story("d")!!.state) }
}
