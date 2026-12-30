package app.velthar.game

import app.velthar.data.*
import kotlin.random.Random

/** The answer to "Do you want to play in pen & paper mode?". */
enum class PlayMode(val de: String, val en: String, val deWhat: String, val enWhat: String) {
    YES("Ja", "Yes", "Mit Würfeln und Bogen: Funken, Anspannung, Zustände, Unheil, Schwüre und Schicksalskarten.", "With dice and a sheet: sparks, strain, conditions, doom, vows and fate cards."),
    LITTLE("Ein wenig", "A little", "Nur Würfel: Bei riskanten Entscheidungen fällt ein W20, mehr nicht.", "Just dice: risky choices roll a d20, nothing more."),
    NO("Nein", "No", "Ohne Regeln: Du erzählst, und die Geschichte antwortet.", "No rules: you tell, and the story answers.");
    val label get() = tr(de, en); val what get() = tr(deWhat, enWhat)
    fun set(s: AppSettings) = s.copy(dice = this != NO, rules = this == YES)
    companion object { fun of(s: AppSettings) = if (!s.dice) NO else if (s.rules) YES else LITTLE }
}

/**
 * Velthar's own rulebook, on top of the plain dice (Checks.kt, which is all that "a little" uses). Everything here is counted by the
 * app, never by the narrator: it only hears in words what has just happened. A page is played by [play], and the story keeps the new
 * [Sheet] once that page is really there; so telling it again or taking it back always starts from the same sheet.
 */
object PenPaper {
    const val SPARKS = 5; const val STRAIN = 6; const val DOOM = 8; const val WAY = 10; const val CARD_REST = 6; const val PUSH = 4; const val HINDER = 2

    /** What sticks to you until you do something about it. Each makes the throws harder that it gets in the way of. */
    enum class Mark(val emoji: String, val de: String, val en: String, val hits: Regex, val told: String) {
        HURT("🩸", "Verletzt", "Hurt", Regex("kling|kampf|kraft|geschick|kletter|schwert|bogen|lauf|spring|akrobat|reit|schwimm|strength|agil|fight|blade|climb|athlet", RegexOption.IGNORE_CASE), "eine Verletzung, die man bei jeder Bewegung merkt"),
        AFRAID("😨", "Verängstigt", "Afraid", Regex("mut|wille|heimlich|schleich|taschen|schloss|stealth|courage|nerve|sneak", RegexOption.IGNORE_CASE), "Angst, die in den Händen sitzt"),
        SPENT("🥱", "Erschöpft", "Spent", Regex("wahrnehm|fährten|spur|kräuter|wissen|handwerk|suchen|orientier|navig|percep|track|craft|lore|herb", RegexOption.IGNORE_CASE), "Erschöpfung, die den Blick trübt"),
        SHAMED("😳", "Blamiert", "Shamed", Regex("diplom|verführ|überred|charme|täusch|lüge|handel|auftritt|einschüch|sprach|charm|persua|decei|perform|seduc|barter", RegexOption.IGNORE_CASE), "eine Blamage, von der schon andere wissen"),
        HEXED("🧿", "Verhext", "Hexed", Regex("rune|magie|zauber|ritual|alchem|geister|magic|spell|occult", RegexOption.IGNORE_CASE), "etwas Fremdes, das an einem klebt und sich in Kleinigkeiten zeigt"),
        HUNGRY("🍂", "Ausgezehrt", "Hollow", Regex("ausdauer|überleb|kraft|endur|surviv", RegexOption.IGNORE_CASE), "Hunger und Kälte, die alles langsamer machen");
        val label get() = tr(de, en)
        companion object { fun of(skill: String) = entries.firstOrNull { it.hits.containsMatchIn(skill) } }
    }

    fun marks(s: Sheet) = s.marks.mapNotNull { n -> Mark.entries.firstOrNull { it.name == n } }
    /** Which of your conditions gets in the way here. */
    fun hinders(s: Sheet, skill: String) = marks(s).filter { it.hits.containsMatchIn(skill) }
    /** The check as it stands with this sheet: conditions make it harder, going all out adds to it, a spark throws twice. */
    fun on(c: Checks.Check, s: Sheet?) = if (s == null) c else c.copy(harder = hinders(s, c.skill).size.coerceAtMost(2) * HINDER, extra = if (s.push) PUSH else 0, twice = s.spark && s.sparks > 0)

    /** A quiet hour: sleep, food, a fire, a comforting word. */
    private val REST = Regex("\\b(raste\\w*|rast|ruhe mich|ausruh\\w*|ruh\\w* (?:mich|uns)|schlaf\\w*|leg\\w* mich hin|verbinde|versorg\\w*|esse|iss|koche|tröst\\w*|rest|sleep|bandage|eat|cook|comfort)\\b", RegexOption.IGNORE_CASE)
    private val ROAD = Regex("\\b(reise\\w*|breche\\w* .{0,30}auf|wandere\\w*|marschier\\w*|reite\\w* (?:nach|zu|weiter)|segle\\w*|steige\\w* (?:ab|hinab|hinunter)|ziehe\\w* weiter|travel|set out|sail|march|descend)\\b", RegexOption.IGNORE_CASE)
    fun rests(action: String) = !action.startsWith("(") && REST.containsMatchIn(action)
    fun travels(action: String) = !action.startsWith("(") && ROAD.containsMatchIn(action)

    /** What came of a page: the sheet afterwards, what the narrator hears, and what the player is shown. */
    class Page(val sheet: Sheet, val note: String, val news: List<String>)

    /** Two people close to each other: no omen, no card, no toll on such a page, what is due waits outside. The first of them heals like a rest, and costs nothing. */
    fun close(s: Sheet): Page { if (s.held) return Page(s.copy(news = emptyList()), state(s.copy(vow = "")), emptyList())
        val m = Mark.entries.firstOrNull { it.name == s.marks.firstOrNull() }; if (m == null && s.strain == 0) return Page(s.copy(held = true, news = emptyList()), "", emptyList())
        val n = s.copy(held = true, marks = s.marks.drop(1), strain = (s.strain - 2).coerceAtLeast(0))
        val news = listOf((m?.let { "${it.emoji} " + tr("Nähe tut gut: ${it.label} überstanden", "Being close helps: ${it.label} is over") } ?: tr("😌 Nähe tut gut", "😌 Being close helps")) + if (s.strain > 0) tr(" · Anspannung −${s.strain - n.strain}", " · Strain −${s.strain - n.strain}") else "")
        return Page(n.copy(news = news), " | WAS NACHLÄSST: In dieser Nähe fällt von der Spielerfigur ab: ${m?.told ?: "die Anspannung der letzten Zeit"}. Ein Satz dazu genügt, als etwas, das der Körper merkt." + state(n.copy(vow = "")), news) }

    /** Plays one move. The same move on the same page with the same throw always gives the same: [seed] is the story, [at] the page. */
    fun play(s: Sheet, action: String, roll: Roll?, seed: String, at: Int): Page {
        val rnd = Random((seed + at + action).hashCode()); var n = s.copy(spark = false, push = false, held = false, news = emptyList()); val told = mutableListOf<String>(); val news = mutableListOf<String>()
        fun strain(by: Int) { n = n.copy(strain = (n.strain + by).coerceIn(0, STRAIN)) }
        fun mark(m: Mark) { if (m.name in n.marks) { strain(1); told += "Das alte Leiden meldet sich schlimmer: ${m.told}"; news += tr("${m.emoji} ${m.label} wird schlimmer: Anspannung +1", "${m.emoji} ${m.label} gets worse: strain +1") }
            else { n = n.copy(marks = n.marks + m.name); told += "Die Spielerfigur trägt davon: ${m.told}. Zeig, wie es dazu kommt"; news += "${m.emoji} " + tr("Neu: ${m.label}", "New: ${m.label}") } }
        val doomed = n.doom
        fun doom(by: Int) { n = n.copy(doom = (n.doom + by).coerceIn(0, DOOM)) }
        if (roll != null) { val end = Checks.end(roll)
            if (s.spark && s.sparks > 0) { n = n.copy(sparks = n.sparks - 1); told += "Die Figur hatte einen Funken Glück" }
            if (s.push) { strain(if (end.good) 1 else 2); told += "Die Figur hat ALLES gegeben, und man sieht ihr das danach an"; news += tr("Alles gegeben: Anspannung +${if (end.good) 1 else 2}", "All out: strain +${if (end.good) 1 else 2}") }
            when (end) {
                Checks.End.TRIUMPH -> { n = n.copy(sparks = (n.sparks + 1).coerceAtMost(SPARKS)); doom(-1); news += tr("✨ Funke gewonnen, Unheil −1", "✨ Spark won, doom −1") }
                Checks.End.SUCCESS -> {}
                Checks.End.PRICE -> { doom(1); news += tr("☄️ Unheil +1", "☄️ Doom +1") }
                Checks.End.FAIL -> { doom(1); mark(Mark.of(roll.skill) ?: LOOSE[rnd.nextInt(LOOSE.size)]) }
                Checks.End.FUMBLE -> { doom(2); n = n.copy(sparks = (n.sparks + 1).coerceAtMost(SPARKS)); mark(Mark.of(roll.skill) ?: LOOSE[rnd.nextInt(LOOSE.size)]); told += "So geht der Patzer schief: ${SLIPS[rnd.nextInt(SLIPS.size)]}"; news += tr("✨ Ein Funke zum Trost", "✨ A spark as consolation") }
            }
            if (n.vow.isNotBlank() && end.good) { n = n.copy(way = (n.way + if (end == Checks.End.TRIUMPH) 2 else 1).coerceAtMost(WAY))
                if (n.way >= WAY) { told += "DER SCHWUR »${n.vow}« ist zum Greifen nah: Führ auf dieser oder der nächsten Seite die Szene herbei, in der er sich erfüllt, mit allem, was er gekostet hat"; news += tr("🕯️ Dein Schwur erfüllt sich: Funken und Ruhe zurück", "🕯️ Your vow comes true: sparks and calm return"); n = n.copy(vow = "", way = 0, kept = n.kept + 1, sparks = SPARKS, strain = 0) } }
        } else if (rests(action) && (n.marks.isNotEmpty() || n.strain > 0)) { val off = n.marks.firstOrNull(); n = n.copy(marks = n.marks.drop(1)); strain(-2); doom(1)
            val m = Mark.entries.firstOrNull { it.name == off }; told += "RAST: Erzähl eine ruhige, warme Szene mit einer kleinen, konkreten Zuwendung oder einem Bissen, der schmeckt" + (m?.let { "; danach ist überstanden: ${it.told}" } ?: "") + ". Nur anderswo vergeht derweil Zeit"
            news += (m?.let { "${it.emoji} " + tr("${it.label} überstanden · ", "${it.label} is over · ") } ?: "") + tr("Anspannung −2, Unheil +1", "Strain −2, doom +1")
        } else if (travels(action)) { val w = WAYS[rnd.nextInt(WAYS.size)]; told += "UNTERWEGS: ${w.first}"; w.second?.let { if (it.name !in n.marks) { n = n.copy(marks = n.marks + it.name); news += "${it.emoji} " + tr("Der Weg zehrt: ${it.label}", "The road takes its toll: ${it.label}") } } }
        if (n.card.isNotBlank()) { told += "SCHICKSALSKARTE, sie gilt JETZT und wirklich: ${CARDS.firstOrNull { it.id == n.card }?.told.orEmpty()}"; n = n.copy(card = "") }
        if (n.strain >= STRAIN) { n = n.copy(strain = 2); if (Mark.AFRAID.name !in n.marks) n = n.copy(marks = n.marks + Mark.AFRAID.name); told += "DIE NERVEN REISSEN: ${BREAKS[rnd.nextInt(BREAKS.size)]}. Beschreib nur, was es mit der Figur macht, und überlass dem Spieler, was sie danach tut"; news += tr("💥 Die Nerven reißen: Anspannung zurück auf 2", "💥 Nerves snap: strain back to 2") }
        if (n.marks.size >= Mark.entries.size) { n = n.copy(marks = n.marks.take(3)); told += "AM ENDE DER KRÄFTE: Die Figur bricht zusammen und wacht woanders auf, bei jemandem, der etwas dafür will. Kein Tod"; news += tr("🛏️ Zusammengebrochen: Du wachst woanders auf", "🛏️ Collapsed: you wake up elsewhere") }
        if (n.doom >= DOOM) { n = n.copy(doom = 0, struck = n.struck + 1); told += "DAS UNHEIL SCHLÄGT ZU (zum ${n.struck}. Mal): Was die Gegenseite plante, geschieht JETZT, sichtbar und unumkehrbar. Etwas, das es vorher gab, gibt es danach nicht mehr. ${OMENS[rnd.nextInt(OMENS.size)]}"; news += tr("☄️ Das Unheil schlägt zu", "☄️ Doom strikes") }
        else if (doomed < DOOM / 2 && n.doom >= DOOM / 2) { told += "VORZEICHEN, unübersehbar: ${OMENS[rnd.nextInt(OMENS.size)]}"; news += tr("☄️ Ein Vorzeichen: Das Unheil steht auf halb", "☄️ An omen: doom is halfway") }
        val now = state(n); return Page(n.copy(news = news.take(4)), (if (told.isEmpty()) "" else " | REGELBOGEN, das ist gerade geschehen und gehört in DIESE Szene, ohne Zahlen und ohne die Wörter Funke, Anspannung, Unheil oder Zustand: " + told.joinToString(". ") + ".") + now, news.take(4)) }

    /** What lasts, in words. */
    private fun state(s: Sheet): String { val on = marks(s).map { it.told } + listOfNotNull(if (s.strain >= 4) "Nerven, die bald reißen" else null)
        return (if (on.isEmpty()) "" else " | DER FIGUR HÄNGT NACH (nur nebenbei an Haltung, Stimme oder Blicken zu merken, nie aufzählen oder ankündigen): ${on.joinToString()}.") + (if (s.vow.isBlank()) "" else " | SCHWUR der Spielerfigur: »${s.vow}«. Eine der Optionen dient ihm.") }

    fun ready(s: Sheet, at: Int) = s.card.isBlank() && at - s.drawn >= CARD_REST
    /** Turns a card over: trouble or wonder comes into the next scene, and whoever dares gets a spark for it. */
    fun draw(s: Sheet, seed: String, at: Int): Sheet { if (!ready(s, at)) return s; val left = CARDS.filter { it.id !in s.seen }.ifEmpty { CARDS }; val c = left[Math.floorMod((seed + at).hashCode(), left.size)]
        return s.copy(card = c.id, drawn = at, seen = (s.seen + c.id).takeLast(CARDS.size - 1), sparks = (s.sparks + 1).coerceAtMost(SPARKS)) }
    fun card(id: String) = CARDS.firstOrNull { it.id == id }
    fun vow(s: Sheet, to: String) = s.copy(vow = to.trim().take(140), way = if (to == s.vow) s.way else 0)

    fun rules() = "- PEN & PAPER: Der Spieler hat das volle Regelwerk gewählt. 2 der 3 Optionen sind riskant und tragen ihre Klammer, mit verschiedenen Fähigkeiten; eine bleibt sicher. Was unter REGELBOGEN steht, hat die App schon ausgewürfelt: Es ist wahr, geschieht in dieser Szene und wird nie als Regel erklärt. Folgen bleiben. Gefahren haben Zähne, aber die Figur stirbt nicht an einem einzelnen Wurf.\n"

    private val LOOSE = listOf(Mark.SPENT, Mark.HUNGRY, Mark.AFRAID)
    private val SLIPS = listOf("Etwas reißt, und zwar im peinlichsten Augenblick", "Das falsche Ding fliegt durch die Luft und landet bei der falschen Person", "Ein Tier hält es für eine Einladung", "Es gelingt perfekt, nur am falschen Ort", "Jemand klatscht Beifall, und das ist schlimmer als Schweigen", "Die eigene Ausrüstung wechselt die Seite",
        "Ein höflicher Fremder hilft und macht alles viel schlimmer", "Es fängt an zu brennen, was nicht brennen kann", "Zwei Dinge, die nie zusammenkommen sollten, sind jetzt eins", "Alle haben es gesehen, und einer schreibt schon ein Lied darüber", "Der Boden war nur gemalt", "Es klappt bei jemand anderem, der gar nicht wollte")
    private val BREAKS = listOf("Lachen, das nicht aufhört, obwohl nichts komisch ist", "Für einen Atemzug tragen alle dasselbe Gesicht", "Die Hände tun etwas, das keiner ihnen befohlen hat", "Stille: Die Figur hört eine Weile gar nichts mehr", "Eine alte Erinnerung steht im Raum, als wäre sie eben erst geschehen", "Eine plötzliche, eiskalte Ruhe, die den anderen Angst macht", "Die Beine rennen schon, bevor der Kopf es weiß")
    private val OMENS = listOf("Die Vögel fliegen rückwärts über den Ort", "Eine Glocke schlägt eine Stunde, die es nicht gibt", "Alle Schatten zeigen in dieselbe Richtung, nur nicht vom Licht weg", "Jemand, der es nicht wissen kann, nennt den Namen der Gegenseite", "Das Wasser schmeckt nach Eisen", "Eine Tür, die immer zu war, steht offen", "Ein Kind hat den Ort gemalt, wie er morgen aussieht", "Im Brot sitzt ein Zahn", "Ein Bote ist schon da, bevor die Nachricht geschrieben ist", "Der Wind kommt von unten")
    private val WAYS = listOf<Pair<String, Mark?>>("Der Weg ist leicht, und jemand Freundliches teilt sein Essen und eine Warnung" to null, "Ein Umweg führt an etwas vorbei, das auf keiner Karte steht" to null, "Das Wetter schlägt um, und der Unterschlupf ist schon bewohnt" to Mark.SPENT, "Der Proviant ist verdorben oder gestohlen, und die Spur des Diebs ist frisch" to Mark.HUNGRY, "Etwas folgt in gleichbleibendem Abstand und bleibt stehen, wenn man stehen bleibt" to Mark.AFRAID, "Der Weg ist kürzer als gestern. Das ist kein gutes Zeichen" to null)

    class Card(val id: String, val emoji: String, private val de: String, private val en: String, val told: String) { val name get() = tr(de, en) }
    val CARDS = listOf(
        Card("gast", "🫖", "Der ungeladene Gast", "The Uninvited Guest", "Jemand setzt sich dazu, als wäre er verabredet, kennt alle beim Namen und hat recht mit der Hälfte"),
        Card("mond", "🌙", "Der zweite Mond", "The Second Moon", "Am Himmel steht etwas, das gestern nicht dort war, und die Leute tun, als sei es nie anders gewesen"),
        Card("rechnung", "🧾", "Die offene Rechnung", "The Unpaid Bill", "Eine alte Schuld wird eingefordert, und sie ist nicht in Geld zu zahlen"),
        Card("tausch", "🪞", "Der Tausch", "The Swap", "Zwei Anwesende haben für diese Szene die Rollen getauscht: Wer sonst befiehlt, gehorcht"),
        Card("tier", "🐁", "Das kleine Tier", "The Small Animal", "Ein winziges Tier hat den entscheidenden Gegenstand und eine sehr genaue Vorstellung davon, was er wert ist"),
        Card("tuer", "🚪", "Die Tür zu viel", "One Door Too Many", "Hier gibt es eine Tür mehr als vorher, und dahinter ist es eine andere Tageszeit"),
        Card("wahrheit", "🗝️", "Das falsche Geständnis", "The Wrong Confession", "Jemand gesteht etwas, das niemand wissen wollte, und lenkt damit von etwas Schlimmerem ab"),
        Card("fest", "🎏", "Das Fest", "The Feast", "Mitten in der Gefahr wird gefeiert, und wer nicht mitmacht, beleidigt den halben Ort"),
        Card("doppel", "👥", "Noch einmal du", "You Again", "Jemand trägt Gesicht oder Namen der Spielerfigur und führt ihr Leben etwas besser"),
        Card("regel", "📜", "Die neue Regel", "The New Rule", "Seit heute gilt hier ein absurdes Gesetz, und alle halten sich ernsthaft daran"),
        Card("stimme", "🐚", "Die Stimme darunter", "The Voice Beneath", "Unter dem Boden spricht etwas, höflich, müde und in ganzen Sätzen"),
        Card("geschenk", "🎁", "Das Geschenk", "The Gift", "Ein Geschenk kommt an, genau das Richtige, mit einem Zettel: Danke für morgen"),
        Card("rueckwaerts", "⏳", "Das Ende zuerst", "The End First", "Die Folge ist schon da, die Ursache fehlt noch: Etwas ist zerbrochen, und gleich wird jemand es zerbrechen"),
        Card("freund", "🤝", "Der bessere Feind", "The Better Enemy", "Die Gegenseite macht ein ehrliches Angebot, und es ist gut"),
        Card("wetter", "☔", "Seltsames Wetter", "Strange Weather", "Es regnet etwas, das kein Wasser ist, und die Leute holen Schüsseln heraus"),
        Card("riese", "🗿", "Etwas sehr Großes", "Something Very Large", "Der Boden, auf dem alle stehen, dreht sich im Schlaf um"))
}
