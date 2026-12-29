package app.velthar.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class UnguessedTest {
    private fun t(s: String, g: String = "") = Unguessed.thoughts(s, "Tay", g, listOf("Komma", "Brandt"))
    @Test fun theNameInsteadOfAGuess() { assertEquals("Tay verlangt mein Geheimnis. Das sage ich Tay nicht.", t("Er verlangt mein Geheimnis. Das sage ich ihm nicht.")); assertEquals("Mochi, und Tay vermisst sie.", t("Mochi, und er vermisst sie.")); assertEquals("Tay smiles. I like Tay.", t("He smiles. I like him.")) }
    @Test fun theGuessBesideTheName() { assertEquals("Tay lügt.", t("Der Mann – Tay – lügt.")); assertEquals("Ich traue Tay nicht.", t("Ich traue dem Kerl, Tay, nicht.")); assertEquals("Tay is lying.", t("The man – Tay – is lying.")); assertEquals("Der Mann – Brandt – lügt.", t("Der Mann – Brandt – lügt.")); assertEquals("Der Mann – Tay – lügt.", t("Der Mann – Tay – lügt.", "m")) }
    @Test fun othersStayThemselves() { assertEquals("Brandt lügt. Er weiß es.", t("Brandt lügt. Er weiß es.")); assertEquals("Tay ahnt nicht, dass der Rabe friert und er Hunger hat.", t("Er ahnt nicht, dass der Rabe friert und er Hunger hat.")); assertEquals("Der alte Wächter schläft. Er schnarcht.", t("Der alte Wächter schläft. Er schnarcht.").let { it!! }) }
    @Test fun aThingIsNotThePlayer() { assertEquals("Ein weicher Punkt, aber ich merk ihn mir.", t("Ein weicher Punkt, aber ich merk ihn mir.")); assertEquals("Neu in der Festung, und schon fragt Tay mich aus.", t("Neu in der Festung, und schon fragt er mich aus.")); assertEquals("Tay hat kein goldenes Schwert. Trotzdem schiebt Tay es mir hin.", t("Er hat kein goldenes Schwert. Trotzdem schiebt er es mir hin.")) }
    @Test fun whatIsToldIsToBeKept() { for (s in listOf("Meine Katze heißt Mochi.", "Ich hasse Rosinen.", "Morgen habe ich Prüfung.", "My sister is ill.", "I love rain.")) assertEquals(s, true, "<fact>" in Prompts.factHint(s)); for (s in listOf("Was schreibst du da?", "*Ich habe das Messer in der Hand.*", "Ich bin hier.", "Wie ist dein Name?")) assertEquals(s, "", Prompts.factHint(s)) }
    @Test fun theFellowIsThePlayer() { assertEquals("Mal sehen, ob Tay was Gutes dabeihat.", t("Mal sehen, ob der Kerl was Gutes dabeihat.")); assertEquals("Tay will was von mir.", t("Dieser Typ will was von mir."))
        for (x in listOf("Der Kerl am Tor lügt.", "Der Wirt trinkt. Der Kerl schuldet mir Geld.", "Der Kerl, der gestern hier war, ist weg.", "Mein Bruder, dieser Kerl.", "Ein Kerl wie ein Baum.")) assertEquals(x, t(x)) }
    @Test fun whoSaidItIsLeftAlone() { assertEquals("Er lacht.", t("Er lacht.", "m")); assertEquals("Er lacht.", Unguessed.thoughts("Er lacht.", null, "")); assertEquals(null, Unguessed.thoughts(null, "Tay", "")) }
    @Test fun nobodyIsCalledAMan() { fun f(t: String, vararg own: String) = Unguessed.spoken(t, "", own.toList())
        for ((a, b) in listOf("Gut studiert, mein Lieber. Aber jetzt sei ehrlich." to "Gut studiert. Aber jetzt sei ehrlich.", "„Mein Herr, was tun Sie da?“" to "„Was tun Sie da?“", "Ein Mann wie du verliert schnell den Verstand." to "Jemand wie du verliert schnell den Verstand.", "Ich mag einen klugen Kerl wie dich." to "Ich mag jemanden wie dich.",
            "Du siehst nicht aus wie ein Mann, der lügt." to "Du siehst nicht aus wie jemand, der lügt.", "Oder du bist der Kerl, der sie verkauft." to "Oder du bist jemand, der sie verkauft.", "You look like a man who lies." to "You look like someone who lies.", "Du bist der Einzige, der fragt." to "Du bist der einzige Mensch, der fragt.", "Sit down, my good man." to "Sit down.")) assertEquals(b, f(a))
        for (x in listOf("Am Tor steht ein Mann, der lügt.", "Der Kerl am Tisch trinkt.", "Mein Freund Brandt kommt auch.", "Er ist mein Bester.")) assertEquals(x, f(x))
        assertEquals("Komm her, mein Lieber.", Unguessed.spoken("Komm her, mein Lieber.", "m")); assertEquals("Setz dich, Bursche.", f("Setz dich, Bursche.", "Ich bin nur ein armer Bursche.")) }
    @Test fun factsDoNotGuessEither() { fun f(t: String, g: String = "") = Unguessed.fact(t, "Tay", g)
        assertEquals("Tay fährt am Samstag zu Tays Schwester Lena.", f("Tay fährt am Samstag zu seiner Schwester Lena.")); assertEquals("Tay mag Tays alten Hund.", f("Tay mag seinen alten Hund."))
        for (t in listOf("Tays Bruder liebt seinen Hund.", "Tay will mutig sein.", "Tay hat eine Katze, die seinen Schuh frisst.", "Tay ist mit einem seiner Freunde verreist.")) assertEquals(t, f(t))
        assertEquals("Tay fährt zu seiner Schwester.", f("Tay fährt zu seiner Schwester.", "m")) }
}
