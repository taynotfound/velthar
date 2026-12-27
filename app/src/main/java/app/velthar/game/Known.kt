package app.velthar.game

import app.velthar.data.callName
import app.velthar.data.Story
import app.velthar.data.tr

/** What the text adventures leave behind in the streets: who knows you by now, what they last had to do with you, what is still open. */
object Known {
    private fun first(name: String) = name.callName()
    private fun names(name: String) = Regex("(?<![\\p{L}])" + Regex.escape(first(name)) + "s?(?![\\p{L}])")

    /** People of [d] who have turned up in what the narrator told of the visit. */
    fun people(s: Story?, all: List<Local>): Set<String> {
        val told = s?.messages?.filter { it.role == "assistant" }?.joinToString("\n") { it.text }.orEmpty()
        if (told.isEmpty()) return emptySet()
        val asked = s?.messages?.filter { it.role == "user" }?.joinToString("\n") { it.text }.orEmpty()   // walking up to someone names them in full
        // Two of the same first name: only the full name tells them apart.
        val twice = all.groupBy { first(it.name) }.filter { it.value.distinctBy { l -> l.id }.size > 1 }.keys
        return all.filter { if (first(it.name) in twice) it.name in told || it.name in asked else names(it.name).containsMatchIn(told) }.map { it.id }.toSet()
    }

    /** The last thing the story says about [who]: one or two whole sentences. */
    fun last(s: Story?, who: Local): String? {
        val rx = names(who.name)
        val text = s?.messages?.lastOrNull { it.role == "assistant" && rx.containsMatchIn(it.text) }?.text ?: return null
        val sentences = text.replace(Regex("[*_#]"), "").replace(Regex("\\s+"), " ").split(Regex("(?<=[.!?…][“\"«]?)\\s+(?=[\\p{Lu}„\"»])")).map { it.trim() }.filter { it.isNotEmpty() }
        val i = sentences.indexOfLast { rx.containsMatchIn(it) }.takeIf { it >= 0 } ?: return null
        val two = sentences[i] + (sentences.getOrNull(i + 1)?.let { " $it" } ?: "")
        val said = if (two.length <= 220) two else sentences[i]
        return if (said.length <= 220) said else said.take(219).substringBeforeLast(' ') + "…"
    }

    /** What is still to be done there, the newest first. */
    fun open(s: Story?): List<String> = s?.state?.quests.orEmpty().filter { it.isNotBlank() }.asReversed().take(3)

    /** How someone who knows you says hello; the same all day. */
    fun hello(who: Local, day: Long): String = listOf(
        tr("Ach, du schon wieder. Ich hatte gehofft, dass du kommst.", "Oh, you again. I was hoping you'd come."),
        tr("Da bist du ja. Setz dich, wir waren noch nicht fertig.", "There you are. Sit down, we weren't finished."),
        tr("Dich kenne ich doch. Und du siehst aus, als hättest du Neuigkeiten.", "I know you. And you look like you have news."),
        tr("Man redet über dich. Keine Sorge, nur das Übliche.", "People talk about you. Don't worry, only the usual."),
    ).let { it[Math.floorMod(who.id.hashCode() + day.toInt(), it.size)] }
}
