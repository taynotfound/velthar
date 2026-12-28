package app.velthar.game

import app.velthar.data.Story
import app.velthar.data.tr

/** How somebody plays: with words, by force, on quiet soles … Read from their own moves, no AI needed. */
object Manner {
    enum class Way(private val de: String, private val en: String, val emoji: String, words: String, skills: String) {
        WORDS("Mit Worten", "With words", "💬", "sag|frag|red|erzähl|überred|überzeug|verhand|sprech|sprich|erklär|ruf|flüster|antwort|bitt|lüg|schmeichl|behaupt|say|ask|tell|talk|persuad|negotiat|explain|whisper|answer|convinc|lie|lying", "diplom|handel|überred|rhetor|verhand|charm|persua|speech|trade"),
        FORCE("Mit Kraft", "By force", "⚔️", "schlag|kämpf|greif.{0,40} an|stoß|zieh.{0,20} blank|stech|stich|tret|trete|ramm|brech|werf|wehr|parier|stemm|attack|fight|hit|strike|push|break|smash|throw|block|draw my", "kampf|kraft|klinge|schwert|athlet|stärke|combat|strength|sword|fight"),
        QUIET("Auf leisen Sohlen", "On quiet soles", "🐾", "schleich|versteck|stehl|klau|schlüpf|duck|knack|verfolg|husch|sneak|hide|steal|slip|pick the|shadow", "heimlich|schleich|schloss|geschick|akrobat|stealth|agility|lock"),
        EYES("Mit offenen Augen", "With open eyes", "🔎", "untersuch|such|schau|seh|lausch|horch|beobacht|les|lies|prüf|betracht|folg.{0,20} spur|examin|search|look|listen|watch|read|inspect|check", "wahrnehm|spur|wissen|alchem|runen|kräuter|percept|track|lore|knowledge"),
        HEART("Mit Herz", "With heart", "❤️", "helf|hilf|tröst|rett|heil|versprech|schenk|teil|umarm|dank|verschon|befrei|beschütz|help|comfort|save|heal|promise|give|share|hug|thank|spare|free|protect", "heil|mitgefühl|empath|heal|compass"),
        DARE("Mit Wagemut", "With daring", "🔥", "spring|renn|klett|wag|stürm|lauf|balancier|jump|run|climb|dare|dash|leap", "mut|reit|courage|riding");
        val label get() = tr(de, en); val said = Regex("(?<!\\p{L})(?:$words)", RegexOption.IGNORE_CASE); val rolled = Regex(skills, RegexOption.IGNORE_CASE) }
    /** From this many moves on it says something about you. */
    const val ENOUGH = 5
    /** The way of one move: what was rolled for tells it best, otherwise the first thing it says you do. */
    fun of(text: String, skill: String? = null): Way? = skill?.let { k -> Way.entries.firstOrNull { it.rolled.containsMatchIn(k) } }
        ?: Regex("[„“\"»«][^„“\"»«]*[„“\"»«]").replace(text, " sag ").let { t -> Way.entries.mapNotNull { w -> w.said.find(t)?.let { w to it.range.first } }.minByOrNull { it.second }?.first }
    /** Your ways in this tale, the most used first; empty while there is too little to go by. */
    fun of(s: Story): List<Pair<Way, Int>> = s.messages.filter { it.role == "user" }.mapNotNull { m -> StoryBook.move(m)?.let { of(it, m.roll?.skill) } }.takeIf { it.size >= ENOUGH }.orEmpty().groupingBy { it }.eachCount().toList().sortedByDescending { it.second }
    /** For the last page: "Mit Worten, manchmal mit Herz". */
    fun line(s: Story): String { val w = of(s); val first = w.firstOrNull() ?: return ""; val second = w.getOrNull(1)?.takeIf { it.second * 3 >= first.second }?.first
        return first.first.label + (second?.let { ", " + tr("oft auch ", "often ") + it.label.replaceFirstChar(Char::lowercase) } ?: "") }
}
