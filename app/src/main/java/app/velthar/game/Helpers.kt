package app.velthar.game

import app.velthar.data.Character
import app.velthar.data.ChatMessage
import app.velthar.data.Kind
import app.velthar.data.Roll
import app.velthar.data.Templates
import app.velthar.data.kindOf

/** Who is with you in an adventure can lend a hand with a risky move: whoever knows the trade a lot, a friend a little. Then they need a breather. */
object Helpers {
    data class Helper(val name: String, val plus: Int)
    const val ABLE = 4; const val FRIEND = 2; const val REST = 3; private const val CLOSE = 40
    private fun r(s: String) = Regex(s, RegexOption.IGNORE_CASE)
    /** What a skill is about, and which words in a character's sheet say that they can do it. */
    private val TRADES = listOf(
        r("kampf|kämpf|klinge|schwert|kraft|stärke|bogen|schieß|mut\\b|einschüchter|fight|sword|combat|blade|strength|courage|bow\\b") to r("krieger|ritter|söldner|wache|wächter|kämpf|schwert|soldat|schildmaid|schmied|holzfäll|muskul|leibwäch|werwolf|\\bork|warrior|knight|mercenary|guard|soldier|smith|fighter"),
        r("heimlich|schleich|geschick|schloss|taschendieb|akrobat|klettern|täusch|stealth|agility|lock|sneak|climb|decei") to r("dieb|schurk|schmuggl|pirat|spion|gaukl|assassin|artist|schleich|dietrich|kobold|hacker|thief|rogue|smuggl|spy|acrobat"),
        r("rune|magie|magisch|zauber|arkan|wissen|geschichte|rätsel|gelehr|magic|arcane|lore|knowledge|spell") to r("magier|magie|hexe|zauber|rune|gelehrt|bibliothek|orakel|alchem|druid|archiv|priester|wizard|witch|mage|scholar|librar|alchem"),
        r("diplomat|überred|verführ|verhandl|handel|reden|charme|charisma|auftreten|musik|persua|seduc|trade|charm|perform|bargain") to r("barde|händler|adlig|diplomat|höfling|prinz|gräfin|wirtin|\\bwirt|sänger|kurtisan|anwält|bard|merchant|noble|diplomat|innkeep|singer"),
        r("fährte|spur|wahrnehm|natur|überleben|jagd|reiten|tier|suche|track|percept|surviv|hunt|nature|animal|search") to r("jäger|waldläuf|späh|fährt|förster|kundschaft|detektiv|wolf|tierarzt|kapitän|hunter|ranger|scout|tracker|detective"),
        r("kräuter|heil|gift|medizin|alchem|kochen|herb|heal|medic|poison|cook") to r("kräuter|heiler|ärzt|\\barzt|alchem|hebamme|\\bkoch|köchin|sanitäter|herbal|healer|doctor|medic|cook"),
        r("technik|mechan|handwerk|reparier|elektr|hack|tech|repair|craft") to r("mechanik|schmied|ingenieur|techniker|tüftl|erfind|handwerk|hacker|smith|engineer|inventor|mechanic"))
    private fun sheet(c: Character) = c.tagline + " " + (Templates.companion(c.fromTemplate)?.categories.orEmpty() + c.categories.filterValues { it.isNotBlank() }).filterKeys { it in setOf("Job", "Hobbys", "Kernkonzept") }.values.joinToString(" ")
    fun able(c: Character, skill: String) = TRADES.any { (what, who) -> what.containsMatchIn(skill) && who.containsMatchIn(sheet(c)) }

    /** The one who can help most with this, if anybody can; [messages] tell who has helped just now. */
    fun of(check: Checks.Check, with: List<Character>, messages: List<ChatMessage>): Helper? { val tired = messages.filter { it.role == "user" }.takeLast(REST).mapNotNull { it.roll?.helper?.ifBlank { null } }
        return with.filter { !it.dead && !it.isPlayer && it.name !in tired }.mapNotNull { c -> val plus = if (c.kindOf != Kind.PET && able(c, check.skill)) ABLE else if (c.affection >= CLOSE) FRIEND else return@mapNotNull null; c to plus }
            .maxWithOrNull(compareBy({ it.second }, { it.first.affection }))?.let { Helper(it.first.name, it.second) } }
    fun Checks.Check.with(h: Helper?) = if (h == null) this else copy(helper = h.name, help = h.plus)

    /** What the narrator is told of it. */
    fun told(r: Roll) = if (r.helper.isBlank()) "" else " ${r.helper} packt dabei sichtbar mit an, auf die eigene Art und mit eigenen Worten" + (if (Checks.end(r).good) "; der Erfolg gehört beiden." else "; das Missgeschick trifft beide, und es bleibt ihr gemeinsames.")
}
