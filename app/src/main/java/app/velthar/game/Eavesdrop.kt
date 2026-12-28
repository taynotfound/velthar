package app.velthar.game

import app.velthar.data.*

/**
 * Two of those who travel with you talk among themselves when they think you are out of earshot. You listen; once per page.
 * It is kept with the quiet words of the adventure ([Asides]), so the narrator and the two of them know what was said.
 */
object Eavesdrop {
    fun key(storyId: String) = "heard:$storyId"
    /** Whoever can talk: an animal at the fire listens, too, but that is all. */
    fun talkers(s: Story, p: Profile) = Asides.mates(s, p).filter { it.kindOf != Kind.PET }
    /** What was listened to on the page that is open. */
    fun here(s: Story): Aside? = s.asides.lastOrNull { it.lines.isNotEmpty() && it.at == s.messages.size }
    fun may(s: Story, p: Profile) = Asides.between(s) && s.learn.isBlank() && talkers(s, p).size >= 2 && here(s) == null
    /** The two who are at it: whoever has not been heard for the longest time. */
    fun pair(s: Story, p: Profile): Pair<Character, Character>? { val all = talkers(s, p); val heard = s.asides.filter { it.lines.isNotEmpty() }.map { a -> a.lines.map { it.who }.toSet() }
        return all.flatMapIndexed { i, a -> all.drop(i + 1).map { a to it } }.minByOrNull { (a, b) -> heard.indexOfLast { it == setOf(a.id, b.id) } } }
    /** Every fourth time they turn round. */
    fun noticed(die: Int) = die % 4 == 0
    fun aside(s: Story, a: Character, b: Character, lines: List<TalkLine>, noticed: Boolean): Aside { val names = listOf(a, b).associate { it.id to it.name.callName() }
        return Aside(a.id, "${a.name.callName()} ${tr("und", "and")} ${b.name.callName()}", "", lines.joinToString("\n") { "${names[it.who]}: ${it.text}" }, s.messages.size, lines = lines, noticed = noticed) }
    /** For a word with [c] afterwards: what they said to the other one, and whether they know that you heard it. */
    fun recall(s: Story, c: Character): String = s.asides.lastOrNull { a -> a.at >= s.messages.size - 6 && a.lines.any { it.who == c.id } }?.let { a ->
        "\nVORHIN UNTER EUCH, ohne den Spieler (${a.name}):\n${a.told.take(900)}\n" + (if (a.noticed) "Ihr habt gemerkt, dass der Spieler gelauscht hat." else "${c.name.callName()} weiß nicht, dass der Spieler gelauscht hat. Zeigt er, dass er etwas davon weiß, ist ${c.name.callName()} überrascht: ertappt, verärgert oder erleichtert, je nach Art.") }.orEmpty()
}
