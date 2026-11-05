package app.velthar.ai

import org.junit.Assert.*
import org.junit.Test

/** The on-device model may answer with anything; the picture prompt must still be clean. */
class ImagePromptTest {
    @Test fun garbageFromSmallModelIsCleaned() {
        val raw = "Sure! Here is your prompt:\n**Pim** sitzt mit dem Löffel im Wald, brown fur, holding a spoon, nude, sitting on a mossy log, \"warm light\""
        val tags = ImagePrompt.sanitize(raw, scene = true)
        assertTrue(tags.toString(), "holding a spoon" in tags)
        assertTrue("sitting on a mossy log" in tags)
        assertTrue("warm light" in tags)
        assertFalse("scene must not repaint the character", tags.any { "fur" in it })
        assertFalse(tags.any { "nude" in it || "sure" in it || "sitzt" in it })
    }

    @Test fun proseAndRefusalsYieldNothingUsable() {
        assertTrue(ImagePrompt.sanitize("Ich kann leider keine Bilder beschreiben, da ich nur ein Sprachmodell bin und das nicht darf.").isEmpty())
        assertTrue(ImagePrompt.sanitize("").isEmpty())
    }

    @Test fun cuesComeFromGermanText() {
        val c = ImagePrompt.cues("*Pim kichert und hält den Löffel hoch.* Draußen regnet es, Nacht im Flüsterwald.")
        assertTrue(c.toString(), "misty enchanted forest" in c)
        assertTrue("smiling" in c || "rain" in c)
    }

    @Test fun lookAlwaysLeadsAndPromptStaysShort() {
        val look = "tiny round moss green fluffball creature, chubby, moss green fur, huge round amber eyes, long floppy ears, little paws, tiny leather pouch of buttons, whimsical storybook creature, no humans".split(", ")
        val scene = List(20) { "extra scene tag $it" }
        val p = ImagePrompt.compose(look, listOf("forest", "night"), scene)
        assertTrue(p.startsWith("tiny round moss green fluffball creature, chubby, moss green fur"))
        assertTrue(p.contains("forest"))
        assertTrue("prompt too long: $p", p.split(Regex("[ ,]+")).size <= 62)
    }

    @Test fun dictionaryLookWorksWithoutAnyModel() {
        val l = ImagePrompt.fallbackLook("Pim", "Katzengroß, moosgrünes Fell, riesige Bernsteinaugen, eine Tasche voller Knöpfe.")
        assertTrue(l.toString(), "moss green fur" in l)
        assertTrue("no humans" in l)
        assertTrue("amber" in l)
        val h = ImagePrompt.fallbackLook("Juna", "Kurze kupferrote Haare, Laute auf dem Rücken")
        assertTrue(h.toString(), h.first() == "adult fantasy character" && h.any { "hair" in it })
    }
}
