package app.velthar.ai

import app.velthar.data.Character
import app.velthar.data.ChatMessage
import app.velthar.game.Life
import org.junit.Assert.*
import org.junit.Test

/** Traffic light, safeword, and a map that knows you're on a ship together. */
class SafetyTest {
    @Test fun trafficLightAndSafeword() {
        assertEquals(3, Prompts.signal("🔴"))
        assertEquals(3, Prompts.signal("Rot!"))
        assertEquals(2, Prompts.signal("gelb"))
        assertEquals(1, Prompts.signal("🟢"))
        assertEquals(0, Prompts.signal("Ich trage ein rotes Kleid"))      // only the bare word counts
        assertEquals(3, Prompts.signal("warte, Ananas, bitte", "Ananas"))  // the own word works mid-sentence
        assertEquals(0, Prompts.signal("Ananassaft", "Ananas"))
    }

    @Test fun theModelReadsTheOwnWordAsAStop() {
        val sent = listOf(ChatMessage("user", "Warte, ananas, bitte"), ChatMessage("assistant", "Ananas?"), ChatMessage("user", "Ananassaft"))
        assertEquals(listOf("Warte, 🔴 STOPP, bitte", "Ananas?", "Ananassaft"), Prompts.plainStops(sent, " Ananas ").map { it.text })
        assertEquals("a word with regex signs", "🔴 STOPP", Prompts.plainStops(listOf(ChatMessage("user", "stop(now)\$1")), "stop(now)\$1").first().text)
        assertSame(sent, Prompts.plainStops(sent, ""))
    }

    @Test fun redStopsEverything() {
        val n = Prompts.safetyNote("🔴")
        assertTrue(n.contains("SOFORT"))
        assertTrue(n.contains("Vorrang"))
        assertTrue(Prompts.safetyNote("gelb").contains("Stufe zurück"))
        assertEquals("", Prompts.safetyNote("hallo"))
    }

    @Test fun aSharedSceneHoldsTheDayPlan() {
        val now = System.currentTimeMillis()
        val ys = Character(name = "Erishti", scene = "auf dem Schiff", sceneAt = now - 2 * 3_600_000L)
        assertTrue(Life.inScene(ys, now))
        assertFalse(Life.inScene(ys.copy(sceneAt = now - 13 * 3_600_000L), now))
        val p = Life.pause(ys, now - 2 * 3_600_000L, now)
        assertTrue(p.note.contains("auf dem Schiff"))
        assertNull(p.now)
        assertTrue(Prompts.selfReminder(ys).contains("auf dem Schiff"))
        // An adventure shows on the map but doesn't follow you into the private chat.
        assertFalse(Life.pause(ys.copy(scene = "in »Jahrmarkt« · am Kai"), now - 2 * 3_600_000L, now).note.contains("Jahrmarkt"))
    }

    @Test fun replyCanMoveOrEndTheScene() {
        assertEquals("an Deck", OutputParser.parse("<thoughts>x</thoughts>*geht hoch* Komm. <where>an Deck</where>").where)
        assertFalse(OutputParser.parse("<thoughts>x</thoughts>Komm. <where>an Deck</where>").text.contains("where"))
    }

    /** "Sage ich Rotwein, hören wir auf": a word agreed on in the talk or at the start of a tale holds like the one from the settings. */
    @Test fun aWordAgreedOnStops() { val g = app.velthar.game.Agreed; 
        fun u(t: String) = ChatMessage("user", t)
        fun a(t: String) = ChatMessage("assistant", t)
        for (tale in app.velthar.data.Templates.STORIES.filter { it.id == "verhoer" }) assertEquals("rotwein", g.word(emptyList(), tale.hook)?.lowercase()); assertEquals("claret", g.word(emptyList(), "“Three rules. If I say claret, we stop."))
        for ((t, w) in listOf("Unser Safeword ist Mango." to "Mango", "Safeword: Ananas" to "Ananas", "Wenn du »Mango« sagst, höre ich sofort auf." to "Mango", "Our safeword is by the way pineapple" to "pineapple", "Say Mango and I stop." to "Mango")) { assertEquals(t, w, g.word(listOf(u(t)))); assertEquals(t, w, g.word(listOf(a(t), u("Gut."))))
        }
        for (t in listOf("Ein Safeword ist wichtig.", "Was ist dein Safeword?", "Sag mir, was du willst, dann hören wir weiter.", "Das Codewort ist Mitternacht.", "Ich sage dir etwas.")) assertEquals(t, null, g.word(listOf(u(t))))
        val m = listOf(u("Unser Safeword ist Mango."), a("Gemerkt."))
        for (t in listOf("Mango", "mango!", "*Ich zucke zusammen.* Mango.", "Warte, Mango, Liadan")) assertTrue(t, g.called(t, m)); for (t in listOf("Magst du Mango?", "Mango, okay?", "Ich habe heute eine Mango gegessen und sie war süß.", "Unser Safeword ist Mango.", "Mango gemerkt", "Hallo")) assertEquals(t, false, g.called(t, m))
        assertEquals(false, g.called("Stopp, das kitzelt", emptyList())); assertTrue(g.called("Stopp, bitte.", emptyList(), close = true)); assertEquals(false, g.called("Bitte nicht aufhören. Stopp nicht.", emptyList(), close = true))
        val said = g.marked("Mango!"); assertEquals(3, Prompts.signal(said)); assertEquals(false, g.called(said, m)); assertEquals("🔴 STOPP", Prompts.plainStops(listOf(u(said)), "").single().text); assertEquals("🔴", Prompts.plainStops(listOf(u("🔴")), "").single().text) }
    /** Nobody thinks of a stop word when it matters. */
    @Test fun plainWordsStopToo() { val g = app.velthar.game.Agreed; fun light(t: String) = g.heard(t, emptyList(), close = true)?.let { Prompts.signal(it) } ?: 0
        for (t in listOf("Hör auf.", "Hör bitte auf!", "Nein, hör auf damit", "Hör auf mich zu küssen.", "Ich will das nicht.", "Ich möchte das nicht mehr.", "Ich will nicht mehr", "Das geht mir zu weit.", "Mir ist das gerade zu viel.", "Das ist mir zu viel", "Lass uns bitte aufhören.", "Können wir aufhören?", "Lass das!", "Bitte nicht.", "Nein, bitte nicht!", "Nicht weiter.", "Fass mich nicht an.", "Ich fühle mich damit nicht wohl.", "Nein, stopp.", "Stopp, bitte", "*Ich schiebe dich weg.* Hör auf.", "Please stop it.", "Stop, please", "I don't want this.", "This is too much.", "Don't touch me.", "I'm uncomfortable.")) assertEquals(t, 3, light(t))
        for (t in listOf("Langsamer.", "Langsamer, bitte.", "Bitte etwas langsamer", "Nicht so schnell.", "Nicht so fest!", "Sei vorsichtig.", "Das geht mir zu schnell.", "Aua, das tut weh.", "Warte.", "Warte kurz!", "Moment mal", "Ich brauche kurz eine Pause.", "Ich mag das nicht.", "Slow down.", "Not so hard.", "That hurts.", "Wait.", "I need a moment.")) assertEquals(t, 2, light(t))
        for (t in listOf("Hör nicht auf.", "Bitte hör nicht auf!", "Ich will nicht, dass du aufhörst.", "Bitte nicht aufhören.", "Ich will nicht mehr warten.", "Hör auf dein Herz.", "Hör auf mich.", "Don't stop.", "Don't stop kissing me.", "I don't want to stop.", "Ich küsse dich langsamer.", "*Ich werde langsamer.*", "Mein Herz schlägt zu schnell.", "Nicht langsamer!", "Warte nicht länger.", "Ich warte auf dich.", "Willst du aufhören?", "Ich will dich.", "Das ist schön.", "Lass das Licht an.", "Lass es langsam angehen.", "Es ist nicht zu viel.")) assertEquals(t, 0, light(t))
        assertEquals("only while two are close", null, g.heard("Hör auf!", emptyList())); assertEquals("once is enough", null, g.heard(g.marked("Hör auf!"), emptyList(), close = true)); assertEquals(null, g.heard(g.slowed("Langsamer."), emptyList(), close = true)); assertTrue("GELB" in Prompts.safetyNote(g.slowed("Langsamer."))) }
    /** They may say it, too; and after a night there is a way into the morning. */
    @Test fun theirStopCountsAndTheMorningComes() { val g = app.velthar.game.Agreed; val word = ChatMessage("user", "Unser Safeword ist Mango."); val hold = ChatMessage("user", "*Ich halte dich fest.*")
        val n = g.hers(listOf(word, ChatMessage("assistant", "*Liadan hält inne.* Mango."), ChatMessage("user", "Oh.")), "", "Liadan"); assertTrue(n, "STOPPWORT" in n && "Liadan" in n)
        app.velthar.game.Embers.let { e -> val f = app.velthar.data.Filters(romance = 3); assertEquals(n, e.steered(e.staying(e.withTaste(n, f, app.velthar.data.Templates.companion("juna")!!.toCharacter().copy(affection = 80)), "whisper", null, "Liadan"), "closer", "Liadan")) }
        assertEquals("", g.hers(listOf(word, ChatMessage("assistant", "Mango, gemerkt."), hold), "", "Liadan")); assertEquals("", g.hers(listOf(word, ChatMessage("assistant", "Schön warm."), hold), "", "Liadan"))
        assertTrue(g.hers(listOf(ChatMessage("assistant", "Er hebt die Hand. »Rotwein.«"), hold), "Sage ich Rotwein, hören wir auf.", "Cassius").isNotEmpty()); assertTrue("»Mango«" in g.both(listOf(word), "", "Liadan")); assertEquals("", g.both(listOf(hold), "", "Liadan"))
        val j = app.velthar.game.Journey; val after = app.velthar.game.Embers.At.AFTER; val three = listOf("Ich bleibe still.", "Ich nehme ihre Hand.", "Ich blinzle.")
        val c = j.choices(three, after, "Gute Nacht, Berenike."); assertEquals(3, c.size); assertTrue("Morgen" in c.last()); assertEquals(three, j.choices(three, app.velthar.game.Embers.At.THERE, "Hm.")); assertEquals(three, j.choices(three, after, c.last())); assertEquals(emptyList<String>(), j.choices(emptyList(), after, "Gute Nacht"))
        assertTrue("Nacht ist um" in j.pace(app.velthar.data.Story(title = "x"), after, c.last())) }
    /** Their own stop is kept with the evening; an evening from an adventure knows its title. */
    @Test fun theirStopIsRemembered() { val e = app.velthar.game.Nights; val now = System.currentTimeMillis(); val day = 86_400_000L; val p = app.velthar.data.Profile(name = "Aren", grownUp = 1, filters = app.velthar.data.Filters(fsk = 18, romance = 3)); val juna = app.velthar.data.Templates.companion("juna")!!.toCharacter().copy(affection = 80)
        val tonight = listOf(app.velthar.data.Night(now - 60_000)); val turns = listOf(ChatMessage("user", "Unser Safeword ist Mango."), ChatMessage("assistant", "Gut."), ChatMessage("user", "*Ich küsse dich.*"), ChatMessage("assistant", "*hält inne* Mango."))
        assertTrue(app.velthar.game.Grown.sensual(p)); assertTrue(e.quit(tonight, turns, p).single().quit); assertEquals(tonight, e.quit(tonight, turns.dropLast(1) + ChatMessage("assistant", "Komm."), p)); assertEquals(tonight, e.quit(tonight, turns + ChatMessage("user", "Oh."), p))
        val then = juna.copy(nights = listOf(app.velthar.data.Night(now - 2 * day, quit = true))); assertTrue("SELBST GESTOPPT" in e.note(then, emptyList(), now))
        val said = listOf(ChatMessage("user", "Hallo"), ChatMessage("assistant", "Na?"), ChatMessage("user", "Wie war dein Tag?")); assertEquals("", e.echo(then, said, p, now))
        assertTrue("Der siebte Salon" in e.echo(juna.copy(nights = listOf(app.velthar.data.Night(now - day, "Salon", why = "»Der siebte Salon«"))), said, p, now)) }
}
