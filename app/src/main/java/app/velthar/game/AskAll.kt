package app.velthar.game

import app.velthar.data.*

/**
 * Asking around: one question, and everybody you ask answers it for themselves, side by side. One message for all of them.
 * With whoever said the most interesting thing you go on talking; what they said then stands in your chat.
 */
object AskAll {
    const val KEY = "askall"; const val MOST = 6; const val LONGEST = 240; private const val KEEP = 12; private const val FRESH = 36 * 3_600_000L
    /** Everybody one can write to, animals too: they have opinions. */
    fun folk(p: Profile) = p.characters.filter { !it.isPlayer && !it.dead && it.canDm }.sortedWith(compareBy({ it.ownerId.isNotBlank() }, { -it.affection }))
    /** Questions on which people differ. */
    val IDEAS: List<Pair<String, String>> = listOf("Du findest einen vollen Geldbeutel. Was tust du?" to "You find a full purse. What do you do?", "Wer von uns würde eine Nacht im Wald nicht überstehen?" to "Which of us wouldn't survive a night in the forest?",
        "Was ist völlig überschätzt?" to "What is completely overrated?", "Ich habe einen Tag frei. Wohin mit mir?" to "I have a day off. Where should I go?", "Wann ist Lügen in Ordnung?" to "When is it all right to lie?",
        "Welches Essen würdest du verbieten?" to "Which food would you ban?", "Was denkst du wirklich über mich?" to "What do you really think of me?", "Mutig oder klug, wenn nur eins geht?" to "Brave or clever, if you can have only one?",
        "Was nimmst du mit, wenn das Haus brennt?" to "What do you take along when the house is on fire?", "Was sollte ich heute unbedingt noch tun?" to "What should I definitely still do today?", "Wovor hast du mehr Respekt: Stille oder Lärm?" to "What do you respect more: silence or noise?",
        "Gibst du mir einen Rat, den ich nicht hören will?" to "Will you give me advice I don't want to hear?")
    fun ideas(day: Long, n: Int = 4): List<String> = (0 until n).map { i -> IDEAS[Math.floorMod(day * 5 + i, IDEAS.size.toLong()).toInt()].let { tr(it.first, it.second) } }

    fun system(all: List<Character>, player: String, sheet: (Character) -> String, rules: String, lang: String, style: String) = """
Der Spieler ($player) geht herum und stellt allen dieselbe Frage. Jede Figur wird einzeln gefragt, unter vier Augen, und hört die anderen Antworten nicht. Schreibe auf $lang, was jede antwortet.
$style
FIGUREN:
${all.joinToString("\n", transform = sheet)}
$rules
SO ANTWORTEN SIE:
- Jede Figur genau einmal, 10 bis 40 Wörter, wörtliche Rede in ihrer eigenen Stimme, höchstens eine kleine Geste in *Sternchen*. Tiere sprechen nicht: nur Laute und was sie tun.
- Eine echte Meinung mit einem Grund, den nur diese Figur haben kann: aus ihrer Arbeit, ihrer Vergangenheit, einer Schwäche. Kein „kommt darauf an“, keine Lebensweisheit.
- Die Antworten unterscheiden sich in Haltung, Länge und Satzbau. Mindestens zwei widersprechen sich, ohne es zu wissen. Eine darf ausweichen, zurückfragen oder die Frage falsch verstehen.
- Nichts über den Spieler erfinden, auch nicht, ob er Mann oder Frau ist. Was eine Figur unter vier Augen über ihn erfahren hat, spricht nur sie selbst an, und nur, wenn die Frage danach verlangt.
FORMAT: für jede Figur ein Block <say who="NAME">Text</say>, sonst nichts.
""".trim()

    fun kept(have: List<AskedAll>, a: AskedAll) = (have + a).takeLast(KEEP)
    /** The words with which the talk goes on in private: your question, and what they said to it. */
    fun carried(a: AskedAll, id: String, now: Long = System.currentTimeMillis()): List<ChatMessage>? { val l = a.answers.firstOrNull { it.who == id } ?: return null; if (id in a.taken) return null; return listOf(ChatMessage("user", a.ask, time = now), ChatMessage("assistant", l.text, time = now + 1)) }
    /** For the chat with [c]: what the others said is no secret, you may bring it up. */
    fun note(c: Character, p: Profile, now: Long = System.currentTimeMillis()): String { val a = p.askedAll.lastOrNull { x -> now - x.time in 0..FRESH && x.answers.any { it.who == c.id } } ?: return ""
        fun flat(t: String) = t.replace("\n", " ").take(150)
        val rest = a.answers.filter { it.who != c.id }.mapNotNull { l -> p.characters.firstOrNull { it.id == l.who }?.let { "${it.name.callName()}: „${flat(l.text)}“" } }
        return " | RUNDFRAGE: Der Spieler hat vor kurzem alle einzeln gefragt: „${flat(a.ask)}“ Du hast gesagt: „${flat(a.answers.first { it.who == c.id }.text)}“ Bleib dabei oder sag, warum nicht mehr." + (if (rest.isEmpty()) "" else " Was die anderen sagten, weißt du nur, wenn der Spieler es dir erzählt; dann stimmt es: ${rest.joinToString(" ")}") }
}
