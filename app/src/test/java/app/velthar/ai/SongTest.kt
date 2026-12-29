package app.velthar.ai

import app.velthar.data.Character
import app.velthar.data.Profile
import app.velthar.data.Song
import app.velthar.data.Story
import app.velthar.data.Templates
import org.junit.Assert.*
import org.junit.Test

class SongTest {
    private val reply = "*Liadan greift zur Laute und spielt leise.*\n" +
        "<song>{\"title\":\"Lied vom Hafen\",\"about\":\"unser Abschied am Hafen\",\"mood\":\"SAD\",\"tempo\":82,\"minor\":true," +
        "\"motif\":[0,2,4,null,4,2,1,0],\"lyrics\":\"Die Segel gehn\\nund du bleibst hier\"}</song>\n<ideas>Danke|Noch eins|*klatscht*</ideas>"

    @Test fun songTagIsParsedAndCutFromTheText() {
        val p = OutputParser.parse(reply)
        val s = p.song!!
        assertEquals("Lied vom Hafen", s.title)
        assertEquals("SAD", s.mood)
        assertEquals(82, s.tempo)
        assertEquals(listOf(0, 2, 4, null, 4, 2, 1, 0), s.motif)
        assertTrue(s.lyrics.contains("\n"))
        assertFalse(p.text, p.text.contains("song") || p.text.contains("{"))
        assertTrue(p.text.contains("Laute"))
    }

    @Test fun brokenSongJsonIsDroppedQuietly() {
        val p = OutputParser.parse("*spielt*\n<song>{title: oops</song>")
        assertNull(p.song)
        assertFalse(p.text.contains("oops"))
    }

    @Test fun normalizeFillsEverythingFromAMoodAlone() {
        val s = Chiptune.normalize(Song(title = "Für dich", mood = "TAVERN"))
        assertEquals(8, s.motif.size)
        assertTrue(s.tempo in 60..180)
        assertNotEquals(0, s.seed)
        assertEquals(s, Chiptune.normalize(s))   // stable: the same song sounds the same every time
    }

    @Test fun renderIsAFullSongAndAValidWav() {
        val s = Chiptune.normalize(Song(title = "Test", mood = "BATTLE"))
        val pcm = Chiptune.render(s)
        val sec = pcm.size.toDouble() / Chiptune.RATE
        assertTrue("$sec s", sec > 40 && sec < 200)   // intro, verses, choruses, bridge, outro
        assertTrue(pcm.any { it > 3000 })            // audible
        assertEquals(Chiptune.durationMs(s) / 1000.0, sec, 2.0)
        val wav = Chiptune.wav(pcm)
        assertEquals("RIFF", String(wav, 0, 4)); assertEquals("WAVE", String(wav, 8, 4))
        assertEquals(44 + pcm.size * 2, wav.size)
    }

    @Test fun onlyMusiciansCompose() {
        assertTrue(Chiptune.canCompose(Character(name = "Liadan", fromTemplate = "juna")))
        assertTrue(Chiptune.canCompose(Character(name = "Lio", tagline = "Straßenmusiker mit Gitarre")))
        assertTrue(Chiptune.canCompose(Character(name = "Tine", categories = mapOf("Job" to "Musiklehrerin"))))
        assertFalse(Chiptune.canCompose(Character(name = "Brandt", tagline = "Schmied")))
    }

    /** The prompt used to say a literal "$name" instead of the character: models then often wrote no song. */
    @Test fun songRuleNamesTheMusician() {
        val rule = Prompts.SONG_RULE("Liadan")
        assertTrue(rule, rule.contains("Liadan ist Musikerin"))
        assertFalse(rule, rule.contains("\$name"))
        assertTrue(rule, rule.contains("\"by\":\"Liadan\""))
    }

    @Test fun theNarratorLetsTheMusicianInThePartyPlay() {
        val juna = Templates.companion("juna")!!.toCharacter()
        val brann = Templates.companion("brann")!!.toCharacter()
        fun narr(comps: List<Character>) = Prompts.narratorSystem(Story(title = "Test", companionIds = comps.map { it.id }),
            Prompts.BUILTIN_WORLDS.first(), Profile(characters = comps), comps, null, null)
        assertTrue(narr(listOf(juna)).contains("${juna.name} ist Musikerin"))
        assertFalse(narr(listOf(brann)).contains("LIEDER:"))   // the smith doesn't break into song
    }

    @Test fun theSongSaysWhoPlaysIt() {
        val p = OutputParser.parse("*streicht über die Saiten*\n<song>{\"title\":\"Am Tor\",\"by\":\"Liadan\",\"mood\":\"SAD\"}</song>")
        assertEquals("Liadan", p.song!!.byName)
        assertFalse(p.text.contains("song"))
    }
}
