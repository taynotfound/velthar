package app.velthar.game

import app.velthar.data.*

/**
 * Whoever bleeds on a page is seen to bleed in 3D: not like in a hospital, but cute, absurd, eerie or plain strange. Only with
 * blood switched on; organs only for adults who switched them on, too.
 */
object Wounds {
    enum class Look(val de: String, val en: String) { CUTE("Niedlich", "Cute"), ABSURD("Absurd", "Absurd"), HORROR("Horror", "Horror"), ODD("Abstrus", "Bizarre"); val title get() = tr(de, en) }
    /** [level]: 1 a scratch, 2 it pours, 3 what should be inside is outside. */
    data class Wound(val look: Look, val level: Int)

    private val BLEEDS = Regex("(?<!\\p{L})(?:blut(?:e|en|et|est|ete|eten|end|ende[nrsm]?|ig|ige[nrsm]?|überströmt\\p{L}*|verschmiert\\p{L}*|verkrustet\\p{L}*|spur\\p{L}*|lache|strom)?|(?:\\p{L}+)?wunden?|aufgeschlitzt|aufgerissene\\p{L}*|bleed(?:s|ing)?|bled|blood(?:y|ied|stained)?|wound(?:s|ed)?|gash(?:es)?)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val HEAVY = Regex("ström|spritz|schwall|sprudel|quill|schießt|pulsier|klaff|aufgeschlitzt|aufgerissen|überströmt|lache|tiefe|schwer|durchbohrt|pour|gush|spurt|gaping|soaked|pool|deep|severe|pierced", RegexOption.IGNORE_CASE)
    private val INSIDE = Regex("eingeweide|gedärm|innereien|(?<!\\p{L})organe?(?!\\p{L})|(?<!\\p{L})darm|leber|rippen (?:ragen|liegen)|guts|entrails|intestin|innards", RegexOption.IGNORE_CASE)
    private val NOT = Regex("kein(?:en|e)? (?:blut|wunde|kratzer)|unverletzt|(?:wunde|blutung|blut)[^.!?]{0,40}(?:verheilt|geschlossen|gestillt|getrocknet)|(?:no|any) (?:blood|wound)|unharmed|stopped bleeding|healed|sauge|seelenwunde|fremdes blut|not (?:his|her|your|their) blood", RegexOption.IGNORE_CASE)
    private val ME = Regex("(?<!\\p{L})(?:du|dir|dich|dein\\p{L}{0,2}|you|your)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private fun level(s: String) = if (NOT.containsMatchIn(s)) 0 else if (INSIDE.containsMatchIn(s)) 3 else if (!BLEEDS.containsMatchIn(s)) 0 else if (HEAVY.containsMatchIn(s)) 2 else 1

    /** How badly [name] (or the player, when null) bleeds on [page]; [health]: what the sheet says of the player. */
    fun told(page: String, name: String?, health: String = ""): Int { val lines = page.replace(Regex("[„“»«\"][^„“»«\"]*[“”»«\"]"), " ").split(Regex("(?<=[.!?…;])\\s+|\\n+"))
        val here = lines.filter { l -> if (name == null) ME.containsMatchIn(l) else Met.named(l, name) }.maxOfOrNull(::level) ?: 0
        return if (name != null) here else maxOf(here, level(health)) }

    /** Which look: the chosen one, else by the tale and the wounded, always the same on one page. */
    fun of(page: String, name: String?, health: String, p: Profile): Wound? { val f = p.filters; if (!f.blood || f.fsk < 16 || f.violence < 1) return null
        val l = minOf(told(page, name, health), if (f.gore && f.fsk >= 18 && Grown.up(p)) 3 else 2); if (l == 0) return null
        val may = Look.entries.filter { it != Look.HORROR || f.violence >= 2 }
        return Wound(Look.entries.getOrNull(f.bloodLook - 1) ?: may[Math.floorMod(page.hashCode() * 31 + name.hashCode(), 997) % may.size], l) }
}
