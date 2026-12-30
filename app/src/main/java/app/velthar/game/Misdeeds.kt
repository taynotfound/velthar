package app.velthar.game

import app.velthar.data.ChatMessage
import app.velthar.data.Roll
import kotlin.random.Random

/**
 * The player does something they shouldn't. Left to itself the narrator sends a guard round the corner every single time; so the phone
 * decides who sees it: mostly nobody. Whoever was caught once has peace for a while.
 */
object Misdeeds {
    enum class Seen { NOBODY, NEARLY, CAUGHT }
    private val DEED = Regex("(?i)(?<!\\p{L})(?:(?:be)?stehl\\p{L}*|(?:be)?stiehl\\p{L}*|bestohlen|klau\\p{L}*|raub\\p{L}*|beraub\\p{L}*|plünder\\p{L}*|töt\\p{L}*|ermord\\p{L}*|bring\\p{L}* (?:\\p{L}+ ){1,3}um|erschlag\\p{L}*|erstech\\p{L}*|erstich\\p{L}*|erwürg\\p{L}*|erdrossel\\p{L}*|vergift\\p{L}*|folter\\p{L}*|bedroh\\p{L}*|erpress\\p{L}*|bestech\\p{L}*|bestich\\p{L}*|sabotier\\p{L}*|entführ\\p{L}*|betrüg\\p{L}*|fälsch\\p{L}*|schmuggl\\p{L}*|brech\\p{L}* (?:\\p{L}+ ){0,8}(?:ein|auf)|einbrech\\p{L}*|knack\\p{L}*|zünd\\p{L}* (?:\\p{L}+ ){1,4}an|schlag\\p{L}* (?:\\p{L}+ ){0,3}(?:nieder|bewusstlos)|steck\\p{L}* (?:\\p{L}+ ){1,4}(?:heimlich )?ein|vergrab\\p{L}* (?:\\p{L}+ ){0,3}leiche|steal|rob|pickpocket|loot|kill|murder|stab|strangle|poison|torture|threaten|blackmail|bribe|sabotage|kidnap|cheat|forge|smuggle|break into|burn down|set fire|pick the lock|knock (?:\\p{L}+ ){1,3}out|pocket the)(?!\\p{L})")
    fun isDeed(action: String) = action.isNotBlank() && !action.startsWith("(") && DEED.containsMatchIn(action)

    /** For every misdeed of a tale, in order: who saw it. Never caught at the first, nor within three of the last time. */
    fun fate(id: String, n: Int): Seen { var free = 1; var now = Seen.NOBODY
        for (i in 0..n) { val r = Random(id.hashCode() * 31L + i).nextInt(100); now = when { r < 18 && free <= 0 -> { free = 3; Seen.CAUGHT }; r < 38 -> Seen.NEARLY; else -> Seen.NOBODY }; if (now != Seen.CAUGHT) free-- }
        return now }

    /** [history]: the tale before [action]. A die that was rolled for it decides instead. */
    fun note(id: String, history: List<ChatMessage>, action: String, roll: Roll? = null): String { if (!isDeed(action)) return ""
        val seen = when { roll == null -> fate(id, history.count { it.role == "user" && isDeed(it.text) }); Checks.end(roll) == Checks.End.FUMBLE -> Seen.CAUGHT; Checks.end(roll) == Checks.End.FAIL -> Seen.NEARLY; else -> Seen.NOBODY }
        return " | UNTAT (gilt vor allen anderen Regeln über Folgen): " + when (seen) {
            Seen.NOBODY -> "NIEMAND sieht oder hört es, und auf dieser Seite kommt auch niemand dazu: keine Wache, kein Zeuge, keine Schritte, keine Stimme aus dem Schatten. Die Tat läuft, wie der Spieler sie anlegt; erzähl sie genüsslich, mit dem Kitzel und mit dem, was sie einbringt. Bemerkt wird sie höchstens viel später, und dann weiß keiner, wer es war."
            Seen.NEARLY -> "Um ein Haar: ein Geräusch, ein Licht, ein Hund. Aber NIEMAND erwischt den Spieler, und er behält den nächsten Zug (verstecken, lügen, ablenken, weitermachen). Die Beute oder das Ergebnis ist ihm sicher."
            Seen.CAUGHT -> "Diesmal hat es jemand gesehen, der schon da war; niemand taucht aus dem Nichts auf. Es muss keine Wache sein: vielleicht jemand, der mitmachen, schweigen oder daran verdienen will. Der Spieler kommt mit Witz, Geld, Gewalt oder Flucht heraus." } +
            " Wer in einem offenen Kampf steht, kämpft einfach weiter. KEINE MORAL: Weder Erzähler noch Figuren halten eine Predigt, niemand fragt »Bist du dir sicher?«, kein schlechtes Gewissen wird eingeredet. Schurken dürfen Spaß haben." }
    /** For a talk between two, where somebody hears of it. */
    const val PLAIN = "Keine Predigt: Was dir nicht passt, sagst du in EINEM Satz nach deiner eigenen Art, dann geht es weiter; keine Lehre, kein »pass auf dich auf« und keine Mahnung am Schluss. "
}
