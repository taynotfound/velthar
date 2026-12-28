package app.velthar.game

import app.velthar.data.Character
import app.velthar.data.Pet
import app.velthar.data.petOf
import app.velthar.data.tr

/** You stroke somebody's animal in the town: the owner sees it, says something at once, and still knows it when you talk. */
object PetCare {
    private fun called(p: Pet) = p.name.ifBlank { p.species }.trim()
    private fun start(p: Pet) = tr("Streicheln gesehen: ", "Saw it: ") + called(p)
    /** What [c] keeps of it; there is only one such memory, always the newest. The first time on a day warms them a little. */
    fun seen(c: Character, now: Long = System.currentTimeMillis()): Character { val p = c.petOf ?: return c; if (called(p).isBlank()) return c
        val old = c.memories.lastOrNull { it.startsWith(start(p)) }; val times = (old?.let { Regex("\\((\\d+)").find(it)?.groupValues?.get(1)?.toIntOrNull() } ?: 0) + 1
        val day = java.text.SimpleDateFormat("d.M.", java.util.Locale.ROOT).format(java.util.Date(now)); if (old != null && " $day)" in old) return c
        val kept = start(p) + tr(" mochte es, vom Spieler gestreichelt zu werden (${times}. Mal, zuletzt am $day). Darf beiläufig vorkommen.", " liked being petted by the player ($times times so far, last on $day). May come up in passing.")
        return c.copy(memories = c.memories.filterNot { it.startsWith(start(p)) } + kept, affection = (c.affection + 1).coerceAtMost(100)) }
    /** Their words, spoken over the scene without asking the AI. Somebody cold stays cold. */
    fun line(c: Character, n: Int): String? { val p = c.petOf ?: return null; val who = called(p).ifBlank { return null }
        val all = when { c.affection < 0 -> listOf(tr("Finger weg. … Na gut. $who hat angefangen.", "Hands off. … Fine. $who started it."), tr("$who mag dich. Ich noch nicht.", "$who likes you. I don't yet."))
            c.affection < 35 -> listOf(tr("Oh. Das lässt $who sonst nicht jeden machen.", "Oh. $who doesn't let just anyone do that."), tr("$who hat dich gerade ausgesucht, glaube ich.", "I think $who just picked you."), tr("Vorsicht, $who will das jetzt jedes Mal.", "Careful, $who will want that every time now."))
            else -> listOf(tr("Und ich? Ich stehe auch hier.", "And me? I'm standing here too."), tr("$who hat dich vermisst. Nur $who, natürlich.", "$who missed you. Only $who, of course."), tr("Ihr zwei wieder. Lasst euch von mir nicht stören.", "You two again. Don't mind me."), tr("$who hört dich, bevor ich dich sehe.", "$who hears you before I see you.")) }
        return all[Math.floorMod(n, all.size)] }
}
