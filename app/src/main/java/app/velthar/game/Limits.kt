package app.velthar.game

import app.velthar.data.*

/**
 * "Nenn mich nicht Schätzchen", "ich mag es nicht, wenn du mich kitzelst": what the player asks one companion to leave alone holds from then on,
 * in the chat, around the fire, on the road and up close. The phone recognises it, so it works with every model; the player can take it back.
 */
object Limits {
    const val MOST = 10; private const val LONG = 140
    private const val I = "(?<!\\p{L})"; private const val E = "(?!\\p{L})"
    private const val DO = "(?:nenn|ruf|fass|berühr|box|schlag|kneif|kitzel|kitzl|schubs|erschreck|duz|siez|beiß|kratz|unterbrich|bevormund|verspott|küss|heb|pack|halt|schrei)e?"
    private val ASKS = Regex("$I(?:$DO mich (?:\\p{L}+[ ,]+){0,4}?(?:nicht|nie|niemals)$E|ich (?:mag|will|möchte|hasse) (?:es |das |doch |einfach |wirklich |gar |überhaupt )*(?:nicht|nie)?,? ?(?:dass|wenn) du |(?:sprich|red|rede|frag|frage) mich (?:\\p{L}+ )?(?:nie|nicht) (?:wieder |mehr )?(?:auf|nach) |" +
        "(?:don['’]?t|do not|never)(?: ever)? (?:call|touch|punch|hit|pinch|tickle|push|scare|bite|scratch|interrupt|mock|kiss|grab|shout at) me$E|i (?:don['’]?t|do not) (?:like|want) (?:it when you|you to) |i hate it when you )", RegexOption.IGNORE_CASE)
    /** Holds for this evening only, or is not meant for good. */
    private val NOW = Regex("$I(?:heute|jetzt|gerade|im moment|erst ?mal|noch nicht|so lange|solange|today|tonight|right now|for now|not yet|gehst|aufhörst|stirbst|verlässt|go(?:ing)?|leave|stop|die)$E", RegexOption.IGNORE_CASE)
    private val WANTS = Regex("$I(?:ich (?:will|möchte)),? (?:dass|wenn)", RegexOption.IGNORE_CASE)
    fun asks(said: String) = said.replace(Regex("\\*[^*]*\\*"), " ").split(Regex("(?<=[.!?…])\\s+|\\n")).map { it.trim() }.firstOrNull { !it.endsWith("?") && it.length <= LONG && ASKS.containsMatchIn(it) && !NOW.containsMatchIn(it) && !WANTS.containsMatchIn(it) }
    private fun core(t: String) = Regex("\\p{L}{3,}").findAll(t.lowercase()).map { it.value.take(6) }.filter { it !in setOf("bitte", "nicht", "mich", "dass", "wenn", "nie", "please", "don", "never") }.toSet()
    fun heard(have: List<String>, said: String): List<String> { val new = asks(said) ?: return have; return if (have.any { core(it) == core(new) }) have else (have + new).takeLast(MOST) }
    fun note(c: Character): String { if (c.limits.isEmpty() || c.kindOf == Kind.PET) return ""; val n = c.name.callName()
        return " | DARUM HAT DER SPIELER $n GEBETEN, und es gilt immer, auch im Spaß und auch, wenn ihr euch nah seid: ${c.limits.joinToString(" ") { "»$it«" }} $n hält sich daran und macht etwas anderes, das genauso zu $n passt. Darüber geredet wird nur, wenn der Spieler davon anfängt; nimmt er es selbst zurück, gilt es nicht mehr. " }
    fun note(all: List<Character>) = all.filter { !it.isPlayer && !it.dead }.joinToString("") { note(it) }
}
