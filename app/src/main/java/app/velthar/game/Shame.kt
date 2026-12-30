package app.velthar.game

import app.velthar.data.*

/**
 * How easily somebody blushes. It comes out of who they are, and closeness wears it down: a shy one stays shy with strangers for ever
 * and laughs with you after a while. It never turns a no into a yes.
 */
object Shame {
    /** What a player may set by hand (Character.shame): 0 as they are, 1 none at all … 5 very much. */
    val WAYS = 1..5
    private val SHY = Regex("schüchtern|scheu|verschämt|schamhaft|verlegen|errötet|wird (?:schnell |leicht )?rot|zurückhaltend|unsicher|fromm|keusch|prüde|brav\\b|sittsam|nonne|novizin|\\bshy|bashful|timid|blush|prud|chaste|modest|reserved|demure", RegexOption.IGNORE_CASE)
    private val BOLD = Regex("schamlos|frech|verführer|kokett|freizügig|lasziv|dreist|unverschämt|draufgänger|flirt|sukkubus|succubus|inkubus|kurtisane|tänzerin|pirat|shameless|cheeky|seduct|flirt|brazen|bawdy|incubus|courtesan|pirate|promiscu", RegexOption.IGNORE_CASE)

    /** By nature, before anybody comes close: 0 shameless … 100 sinks into the ground. */
    fun nature(c: Character): Int { if (c.shame in WAYS) return (c.shame - 1) * 25
        fun t(k: String) = c.traits[k] ?: 0
        val words = c.tagline + " " + c.categories.values.joinToString(" ")
        val raw = 50 - t("extro") * 2 - t("dominant") * 1.5f - t("impulsiv") * 1.2f - t("abenteuer") + t("unterwuerfig") * 1.6f + (SHY.findAll(words).take(3).count() - BOLD.findAll(words).take(3).count()) * 14 + Math.floorMod((c.fromTemplate ?: c.id).hashCode(), 13) - 6
        return raw.toInt().coerceIn(0, 100) }
    /** With you, now. Nobody set by hand to blush for ever loses more than a little of it. */
    fun of(c: Character): Int { val close = c.affection.coerceIn(0, 100) * 0.35f + c.nights.size.coerceAtMost(8) * 3f; val cold = if (c.affection < 0) -c.affection * 0.15f else 0f
        return (nature(c) - close * (if (c.shame == 5) 0.4f else 1f) + cold).toInt().coerceIn(0, 100) }
    fun word(v: Int) = when { v < 15 -> tr("schamlos", "shameless"); v < 35 -> tr("unbekümmert", "easy-going"); v < 60 -> tr("wird manchmal rot", "blushes now and then"); v < 80 -> tr("schüchtern", "shy"); else -> tr("sehr schamhaft", "very bashful") }

    /** Shame isn't the same all evening: it goes, comes back for a moment, and is there again in the morning. [deep]: how many answers they have been close. */
    fun scene(c: Character, deep: Int): String { val v = of(c); val n = c.name.callName(); return when {
        v >= 60 && deep < 2 -> "$n schämt sich noch: weniger Licht, die Decke, ein halber Satz, ein Lachen an der falschen Stelle. Geduld hilft, Drängen nicht. "
        v >= 60 && deep < 6 -> "$n vergisst die Scham für Augenblicke, sagt oder tut etwas Mutiges und erschrickt dann ein wenig über sich selbst. "
        v >= 60 -> "$n hat die Scham vergessen und merkt es noch nicht; hinterher fällt sie $n wieder ein. "
        v < 15 -> "Nacktheit macht $n nicht verlegen, ein ehrlicher, zärtlicher Satz schon: Da fehlen auf einmal die Worte. "
        else -> "" } }

    /** For the prompt of a chat or a scene. Without romance it is only about being embarrassed. */
    fun note(c: Character, p: Profile): String { if (c.kindOf == Kind.PET) return ""; val v = of(c); val love = Grown.up(p) && p.filters.romance >= 2
        val how = when {
            v < 15 -> "kennt kaum Scham: sagt Peinliches geradeheraus, wird nicht rot, neckt eher die anderen damit."
            v < 35 -> "ist unbekümmert: lacht über Peinliches, wird höchstens bei ehrlichen Gefühlen verlegen."
            v < 60 -> "hat ein normales Schamgefühl: wird bei Komplimenten oder Anzüglichem manchmal rot, fängt sich und kontert."
            v < 80 -> "ist schamhaft: wird schnell rot, verhaspelt sich, sieht weg, wechselt das Thema, freut sich aber heimlich."
            else -> "schämt sich sehr leicht: heiße Ohren, halbe Sätze, versteckt das Gesicht, wehrt Anzügliches ab." }
        return "\nSCHAM (${v}/100): ${c.name} $how Zeig es in einer kleinen, eigenen Geste, nicht jedes Mal und nie zweimal dieselbe." +
            (if (love) (if (v >= 60) " Nacktheit und Nähe kosten Überwindung: langsam, mit Zögern, mal mit einem Nein, das gilt; Vertrauen macht es leichter." else if (v < 35) " Nacktheit ist nichts Peinliches; ein Nein der anderen gilt trotzdem sofort." else " Vor dem ersten Mal wird gezögert und gekichert, danach legt es sich.") else "") }
}
