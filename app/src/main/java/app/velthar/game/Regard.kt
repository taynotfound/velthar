package app.velthar.game

import app.velthar.data.*

/**
 * How much you like the other players, into the minus too: -100 to 100. It is yours and stays on the phone, for your companions to
 * know of. In a shared adventure you may let your hero show it; only then the others and the narrator learn of it.
 */
object Regard {
    private const val MARK = " · ♥ "
    fun of(p: Profile, handle: String) = p.regard[handle.lowercase()] ?: 0
    fun set(p: Profile, handle: String, v: Int): Profile = p.copy(regard = if (v == 0) p.regard - handle.lowercase() else p.regard + (handle.lowercase() to v.coerceIn(-100, 100)))
    fun face(v: Int) = when { v <= -70 -> "🔥"; v <= -35 -> "😠"; v < -5 -> "😒"; v <= 5 -> "😐"; v < 35 -> "🙂"; v < 70 -> "😊"; else -> "🫶" }
    fun word(v: Int) = when { v <= -70 -> tr("Erzfeind", "Arch enemy"); v <= -35 -> tr("Kann ich nicht leiden", "Can't stand them"); v < -5 -> tr("Eher nicht", "Not really"); v <= 5 -> tr("Neutral", "Neutral"); v < 35 -> tr("Ganz nett", "Quite nice"); v < 70 -> tr("Mag ich gern", "Like them a lot"); else -> tr("Durch dick und dünn", "Through thick and thin") }

    /** What goes along behind the hero's line when it is shown: "… · ♥ tay+60 david-30". Only for those who play along. */
    fun tail(p: Profile, others: List<String>): String = others.mapNotNull { h -> of(p, h).takeIf { it != 0 }?.let { h.lowercase() + (if (it > 0) "+" else "") + it } }.joinToString(" ").let { if (it.isEmpty()) "" else MARK + it }
    fun without(line: String) = line.substringBefore(MARK).let { if (it.startsWith(MARK.trimStart())) "" else it }
    /** Other phones wrote this: only handles and numbers get through. */
    fun shown(line: String): Map<String, Int> = if ("♥ " !in line) emptyMap() else Regex("([a-z0-9_]{3,20})([+-]\\d{1,3})(?=\\s|$)").findAll(line.substringAfterLast("♥ ")).associate { it.groupValues[1] to it.groupValues[2].toInt().coerceIn(-100, 100) }

    private fun english(v: Int) = when { v <= -70 -> "a sworn enemy of"; v <= -35 -> "can't stand"; v < -5 -> "is cool towards"; v < 35 -> "rather likes"; v < 70 -> "is fond of, as a friend"; else -> "would go through fire for, as a friend," }
    /** For the narrator of a shared adventure. [heroes]: handle to line, [names]: handle to name. */
    fun told(heroes: Map<String, String>, names: Map<String, String>): String { val all = names.keys.flatMap { h -> shown(heroes[h].orEmpty()).filter { it.key != h && it.key in names && it.value !in -5..5 }.map { (o, v) -> "${names[h]} ${english(v).trimEnd(',')} ${names[o]}" } }
        return if (all.isEmpty()) "" else "How the heroes stand with each other (their players chose it; between the characters, not the people): " + all.joinToString("; ") + ". Let it colour looks, tone and who the world pairs up or plays off against each other: rivals get chances to outdo each other, friends to cover each other. Never decide a player's words or deeds because of it, never insult a player, and nothing romantic.\n" }
    /** For companions at home: whom the player met out there and what they think of them. */
    fun note(p: Profile, met: String): String { val names = p.regardNames.filterKeys { of(p, it) !in -5..5 }.filterValues { it.isNotBlank() && met.contains(it, true) }; if (names.isEmpty()) return ""
        return " Der Spieler über die anderen Reisenden: " + names.entries.take(4).joinToString("; ") { (h, n) -> "${n.filter { it.isLetterOrDigit() || it in " .-'" }.take(30)}: ${when (of(p, h)) { in -100..-70 -> "Erzfeindschaft"; in -69..-35 -> "kann man nicht leiden"; in -34..-6 -> "eher unsympathisch"; in 6..34 -> "ganz nett"; in 35..69 -> "sehr gemocht"; else -> "enge Freundschaft" }}" } + "." }
}
