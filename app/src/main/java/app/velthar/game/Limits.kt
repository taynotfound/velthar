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
    private val ASKS = Regex("$I(?:(?:fessel|würg|kitzel|kitzl|beiß|kratz|schlag|kneif)e? mich (?:\\p{L}+ ){0,2}?(?:nicht|nie)$E|(?:bitte )?(?:nicht|nie|kein\\p{L}*) (?:beißen|bisse|kratzen|kratzer|kitzeln|fesseln|schlagen|würgen|kneifen|augenbinde\\p{L}*|kosenamen)$E|verbind\\p{L}* mir (?:\\p{L}+ )?(?:nicht|nie)[^.!]{0,12} augen|sei (?:bitte )?(?:nie|nicht) (?:so |wieder )?grob|(?:no|please don['’]?t) (?:biting|bites|bite|tying|tickling|scratching|choking|blindfolds?|pet names)$E|(?:don['’]?t|never) (?:tie me|choke me|blindfold me|be rough)|$DO mich (?:\\p{L}+[ ,]+){0,4}?(?:nicht|nie|niemals)$E|ich (?:mag|will|möchte|hasse) (?:es |das |doch |einfach |wirklich |gar |überhaupt )*(?:nicht|nie)?,? ?(?:dass|wenn) du |(?:sprich|red|rede|frag|frage) mich (?:\\p{L}+ )?(?:nie|nicht) (?:wieder |mehr )?(?:auf|nach) |" +
        "(?:don['’]?t|do not|never)(?: ever)? (?:call|touch|punch|hit|pinch|tickle|push|scare|bite|scratch|interrupt|mock|kiss|grab|shout at) me$E|i (?:don['’]?t|do not) (?:like|want) (?:it when you|you to) |i hate it when you )", RegexOption.IGNORE_CASE)
    /** Holds for this evening only, or is not meant for good. */
    private val NOW = Regex("$I(?:heute|jetzt|gerade|im moment|erst ?mal|noch nicht|so lange|solange|today|tonight|right now|for now|not yet|gehst|aufhörst|stirbst|verlässt|go(?:ing)?|leave|stop|to die)$E", RegexOption.IGNORE_CASE)
    private val WANTS = Regex("$I(?:ich (?:will|möchte)),? (?:dass|wenn)", RegexOption.IGNORE_CASE)
    /** What is said aloud: in quotes if there are any (on the road one writes around them), otherwise all but the gestures. */
    private fun aloud(said: String) = Regex("[„“”\"»«]([^„“”\"»«]{4,})[„“”\"»«]").findAll(said).map { it.groupValues[1].trim().trimEnd(',') }.toList().ifEmpty { listOf(said.replace(Regex("\\*[^*]*\\*"), " ")) }.joinToString("\n")
    fun asks(said: String) = aloud(said).split(Regex("(?<=[.!?…])\\s+|\\n")).map { it.trim() }.firstOrNull { !it.endsWith("?") && it.length <= LONG && ASKS.containsMatchIn(it) && !NOW.containsMatchIn(it) && !WANTS.containsMatchIn(it) }
    private fun core(t: String) = Regex("\\p{L}{3,}").findAll(t.lowercase()).map { it.value.take(6) }.filter { it !in setOf("bitte", "nicht", "mich", "dass", "wenn", "nie", "please", "don", "never") }.toSet()
    private val FREES = Regex("$I(?:du darfst (?:mich |mir |das |gern\\p{L}* )*(?:wieder|doch|ruhig)|(?:doch|ruhig|gern\\p{L}*) wieder|wieder (?:ruhig|gern\\p{L}*)|ich mag es (?:jetzt |inzwischen |doch )+,? ?wenn du|you (?:can|may) [^.!?]{0,60}(?:again|after all)|(?:it['’]s|it is) (?:okay|fine|ok) (?:now )?(?:if|when) you)", RegexOption.IGNORE_CASE)
    private val DENIES = Regex("$I(?:nicht|nie|not|never|kein\\p{L}*|\\p{L}+n['’]t)$E", RegexOption.IGNORE_CASE)
    private val SMALL = setOf("ich", "mag", "will", "möchte", "hasse", "mich", "mir", "mein", "dass", "wenn", "nicht", "nie", "niemals", "bitte", "mehr", "wieder", "einfach", "immer", "vor", "anderen", "the", "you", "when", "don", "not", "never", "like", "hate", "please", "want", "ever", "again", "doch", "ruhig", "das", "die", "den", "auf", "nach", "und", "darfst", "can", "may")
    private fun gist(t: String) = Regex("\\p{L}{3,}").findAll(t.lowercase()).map { it.value }.filter { it !in SMALL }.map { it.take(4) }.toSet()
    /** What the player takes back again: "du darfst mich wieder Schätzchen nennen". */
    fun freed(have: List<String>, said: String): List<String> = if (have.isEmpty()) have else aloud(said).split(Regex("(?<=[.!?…])\\s+|\\n")).filter { FREES.containsMatchIn(it) && !DENIES.containsMatchIn(it) && !it.trim().endsWith("?") }.map(::gist).let { free -> have.filter { l -> val g = gist(l); g.isNotEmpty() && free.any { (it intersect g).size == g.size } } }

    /** What in a love scene falls under it (the keys of [Embers.WISHES]): then nobody offers, hints at or does it. */
    private val TASTES = mapOf("Bisse und Kratzer" to "beiß|biss|kratz|\\bbit(?:e|ing)|scratch", "Fesselspiele" to "fessel|festbind|\\btie\\b|\\btying", "verbundene Augen" to "augen(?: \\p{L}+)? ?(?:zu)?bind|augen verb|verbind\\p{L}*[^.]*augen|augenbinde|blindfold", "Grobheit" to "\\bgrob|schlag|schläg|würg|\\brough|\\bhit\\b|chok", "Flüstern" to "flüster|whisper", "Kosenamen" to "kosename|pet name", "warten müssen" to "warten l", "gespielte Eifersucht" to "eifersüchtig|jealous").mapValues { Regex(it.value, RegexOption.IGNORE_CASE) }
    fun tastes(c: Character): Set<String> = if (c.limits.isEmpty()) emptySet() else TASTES.filterValues { r -> c.limits.any { r.containsMatchIn(it) } }.keys
    private val SO = Regex("($I(?:nenn|ruf)e? mich (?:\\p{L}+ )*?(?:nicht|nie|niemals) (?:\\p{L}+ )*?|call me )(?:so|that|this)$E", RegexOption.IGNORE_CASE)
    private val PETS = Regex("$I(?:schätzchen|schatz|liebling|liebste[rs]?|süße[rs]?|kleine[rs]?|kleines|hübsche[rs]?|püppchen|mäuschen|maus|häschen|hase|bärchen|täubchen|engel|baby|babe|honey|darling|sweetheart|sweetie|dear|love|little one|kid|dummkopf|nichtsnutz|feigling|angsthase|prinzessin|princess|prinz)$E", RegexOption.IGNORE_CASE)
    /** "Nenn mich nicht so" means nothing tomorrow: what [before] they were called takes the place of the "so"; null if nobody can tell. */
    private fun whole(ask: String, before: String): String? = SO.find(ask)?.let { m -> PETS.findAll(before).lastOrNull()?.let { p -> ask.replaceRange(m.range, m.groupValues[1] + p.value.replaceFirstChar { it.uppercase() }) } } ?: ask.takeIf { SO.find(it) == null }

    /** What a companion says about themselves and stands by. Narrower: "Fass mich nicht an!" in a quarrel is no rule for life. */
    private val THEIRS = Regex("$I(?:(?:nenn|ruf)e? mich (?:\\p{L}+[ ,]+){0,4}?(?:nicht|nie|niemals)$E|ich (?:mag|hasse) (?:es |das |einfach |wirklich |gar |überhaupt )*(?:nicht|nie)?,? ?wenn du |(?:don['’]?t|never) (?:ever )?call me$E|i (?:don['’]?t like|hate) it when you )", RegexOption.IGNORE_CASE)
    private const val TOLD = 4
    fun says(reply: String, before: String): String? = asks(reply)?.takeIf { THEIRS.containsMatchIn(it) }?.let { whole(it, before) }
    fun told(have: List<String>, reply: String, before: String): List<String> { val new = says(reply, before) ?: return have; return if (have.any { gist(it) == gist(new) }) have else (have + new).takeLast(TOLD) }
    /** The message is gone, and with it what was asked in it. */
    fun unasked(have: List<String>, said: String, before: String = ""): List<String> { val a = asks(said) ?: return have; return have - listOfNotNull(a, whole(a, before)).toSet() }
    fun heard(was: List<String>, said: String, before: String = ""): List<String> { val have = was - freed(was, said).toSet(); val new = asks(said)?.let { whole(it, before) } ?: return have; return if (have.any { core(it) == core(new) }) have else (have + new).takeLast(MOST) }
    private fun own(c: Character): String { val n = c.name.callName(); return if (c.dislikes.isEmpty()) "" else " | DAS HAT $n DEM SPIELER SCHON GESAGT und steht dazu: ${c.dislikes.joinToString(" ") { "»$it«" }} Hält der Spieler sich daran, fällt darüber kein Wort. Tut er es gerade doch, merkt man es $n an, und $n sagt es ihm in einem kurzen Satz. " }
    fun note(c: Character): String = if (c.kindOf == Kind.PET) "" else asked(c) + own(c)
    private fun asked(c: Character): String { if (c.limits.isEmpty()) return ""; val n = c.name.callName()
        return " | DARUM HAT DER SPIELER $n GEBETEN, und es gilt immer, auch im Spaß und auch, wenn ihr euch nah seid: ${c.limits.joinToString(" ") { "»$it«" }} $n hält sich daran und macht etwas anderes, das genauso zu $n passt. Darüber geredet wird nur, wenn der Spieler davon anfängt; nimmt er es selbst zurück, gilt es nicht mehr. " }
    fun note(all: List<Character>) = all.filter { !it.isPlayer && !it.dead }.joinToString("") { note(it) }
}
