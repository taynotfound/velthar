package app.velthar.game

import app.velthar.data.*

/**
 * One page of an adventure, seen by somebody who was there with you: what they noticed, thought and did not say. Once for
 * each page and person, also long after the end. The narrator is never told; it is between the two of them and the page.
 */
object Eyes {
    const val LONGEST = 1600
    fun key(storyId: String) = "eyes:$storyId"
    /** Everyone who travelled along, also those who are dead by now. */
    fun witnesses(s: Story, p: Profile): List<Character> = s.companionIds.mapNotNull { id -> p.characters.firstOrNull { it.id == id } }.filter { !it.isPlayer }
    fun page(s: Story, i: Int): ChatMessage? = s.messages.getOrNull(i)?.takeIf { it.role == "assistant" && it.text.isNotBlank() }
    fun may(s: Story, p: Profile, i: Int) = s.learn.isBlank() && page(s, i) != null && witnesses(s, p).isNotEmpty()
    fun seen(s: Story, i: Int, who: String): Aside? = s.asides.lastOrNull { it.eyes && it.at == i + 1 && it.who == who }
    /** Whoever the page speaks of comes first. */
    fun order(s: Story, p: Profile, i: Int): List<Character> { val t = page(s, i)?.text.orEmpty(); return witnesses(s, p).sortedByDescending { Met.named(t, it.name.callName()) } }
    fun aside(c: Character, i: Int, told: String) = Aside(c.id, c.name.callName(), "", told, i + 1, eyes = true)

    /** What they know: the pages up to this one, and nothing that came later. */
    fun scene(s: Story, i: Int): String { val m = s.messages[i]; val w = s.messages.take(i + 1).lastOrNull { it.place != null }?.place
        val past = s.marks.lastOrNull { it.at <= i + 1 }?.summary?.ifBlank { null } ?: s.summary.takeIf { s.summarizedCount <= i + 1 }.orEmpty()
        val before = s.messages.take(i).filter { it.role != "image" && !it.text.startsWith("(") }.takeLast(4)
        return listOf("ORT" to w?.place.orEmpty(), "ZEIT" to w?.time.orEmpty(), "WETTER" to w?.weather.orEmpty(), "BISHER" to past.take(1200)).filter { it.second.isNotBlank() }.joinToString("\n") { "${it.first}: ${it.second}" } +
            (if (before.isEmpty()) "" else "\nKURZ DAVOR:\n" + before.joinToString("\n") { (if (it.role == "user") "Spieler: " else "Erzähler: ") + it.text.replace("\n", " ").take(900) }) + "\nDIESE SEITE:\n" + m.text.take(2600) }
    fun sentences(t: String) = t.replace("*", "").replace(Regex("\\s+"), " ").trim().split(Regex("(?<=[.!?…][“”\"»«]?)\\s+")).filter { it.any(Char::isLetterOrDigit) }
    private val YOU = Regex("(?<!\\p{L})(du|dich|dir|dein\\p{L}*|you|your\\p{L}*)(?!\\p{L})", RegexOption.IGNORE_CASE)
    /** A sentence about the player: the camera looks at them. What is quoted was said to somebody. */
    fun ofYou(t: String) = YOU.containsMatchIn(t.replace(Regex("[„“»\"][^“”«\"]*[“”«\"]"), ""))
    /** "Erishtis", "Jonas’". */
    fun whose(name: String) = if (Lang.en) "$name's" else if (name.lastOrNull()?.lowercaseChar() in listOf('s', 'x', 'z', 'ß')) "$name’" else "${name}s"
    fun title(name: String) = tr("Mit ${whose(name)} Augen", "Through ${whose(name)} eyes")
}
