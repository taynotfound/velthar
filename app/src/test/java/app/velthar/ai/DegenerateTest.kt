package app.velthar.ai

import org.junit.Assert.*
import org.junit.Test

class DegenerateTest {
    // The real broken reply a tester got (shortened).
    private val broken = "*Erishti beobachtet Svelator mit demütigem Blick. Sie lehnt sich leicht vor, ihre Haltung offen, eine Mischung aus herausfordernder Geduld und Neugier. Sie zieht eine Braue hoch und blickt ihn mit einem fast spielerischen Schimmer an.*\n\n" +
        "\"Russisch,\" *schnar du suchst* eeinen Weg zur e e*Verflechtung*, *aber du*verstehst kaum, wie Russ isteeee ee eee eee e e ee e eee ee eee ee eee ee e ee e eee ee ee e ee eee ee eeeee eee e ee eeeeee eee ee eee e eee eeeee eee"

    private val fine = listOf(
        "*schiebt dir den Becher hin* Trink erst mal. Du siehst aus, als hättest du die ganze Nacht mit den Runen gerungen – und verloren. Was ist passiert?",
        "\"Es ist spät, Svelator. Die Schatten ziehen sich lang, und die Glockenfestung scheint in dieser Stille zu atmen. Ich habe gerade die Runen im Archiv durchgesehen; sie wirken heute besonders brüchig, fast wie gesprungenes Glas. Hast du etwas bemerkt?\"",
        "*schnurrt wie ein Würfelbecher und rollt sich auf deinem Schoß zusammen*",
        "Ja, ja, ich weiß. Du hast recht. Aber ich mag es, wenn du dich aufregst – dann wirst du so herrlich rot um die Nase.",
    )

    @Test fun catchesTheLoop() = assertTrue(Degenerate.isBroken(broken))

    @Test fun normalRepliesPass() = fine.forEach { assertFalse(it, Degenerate.isBroken(it)) }

    @Test fun salvagesTheCleanStart() {
        val s = Degenerate.salvage(broken)!!
        assertTrue(s, s.startsWith("*Erishti beobachtet"))
        assertFalse(s, s.contains("eee"))
        assertEquals(0, s.count { it == '*' } % 2)
    }

    @Test fun nothingWorthKeeping() = assertNull(Degenerate.salvage("Ja e ee eee e ee e eee ee eee ee e ee e eee ee e e ee eee e"))
}
