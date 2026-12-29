package app.velthar.game

import app.velthar.data.*

/**
 * Going out, the two of you: you pick where, they decide whether they come. On the way something happens that nobody planned, and
 * at the end there is a goodbye. It all plays in the ordinary chat; how far it has got is read off the messages themselves.
 */
object Dates {
    /** [from]: the romance it takes (0 = also among friends, 2 and more only for grown-ups). [place]: where the chat plays then. */
    class Plan(val id: String, val emoji: String, val from: Int, private val de: String, private val en: String, private val placeDe: String, private val placeEn: String, private val askDe: String, private val askEn: String, val turn: String) {
        val title get() = tr(de, en); val place get() = tr(placeDe, placeEn); val ask get() = tr(askDe, askEn); internal fun isIt(t: String) = t == de || t == en }
    val ALL = listOf(
        Plan("market", "🏮", 0, "Über den Nachtmarkt", "Through the night market", "auf dem Markt", "at the market", "Nachtmarkt, du und ich? Jeder hat drei Münzen und kauft dem anderen das Unnützeste, was er findet.", "Night market, you and me? We each get three coins and buy the other the most useless thing we can find.",
            "Ein Händler schwört, euch beide schon einmal zusammen gesehen zu haben, vor langer Zeit, und er weiß ein Detail, das stimmt"),
        Plan("kitchen", "🥟", 0, "Zusammen kochen", "Cooking together", "in der Bäckerei", "in the bakery", "Die Backstube ist heute Abend leer, und ich habe den Schlüssel. Kochst du mit mir? Ich übernehme keine Verantwortung.", "The bakery is empty tonight and I have the key. Will you cook with me? I accept no responsibility.",
            "Etwas geht herrlich schief (Mehl, Feuer, eine verwechselte Zutat), und das Ergebnis schmeckt verdächtig gut"),
        Plan("boat", "🛶", 0, "Mit dem Boot hinaus", "Out in the boat", "am See", "by the lake", "Ich habe ein Boot geliehen. Es hat nur ein Ruder, aber das macht es gemütlicher. Kommst du?", "I have borrowed a boat. It has only one oar, but that makes it cosier. Are you coming?",
            "Mitten auf dem Wasser geht das Ruder verloren, und ihr müsst warten, bis die Strömung euch zurückbringt"),
        Plan("stars", "🔭", 1, "Sterne zählen", "Counting stars", "auf dem Dach", "on the roof", "Heute Nacht ist es klar. Decke, heißer Tee, und wir erfinden Namen für die Sterne, die noch keine haben?", "It's clear tonight. A blanket, hot tea, and we make up names for the stars that don't have any yet?",
            "Einer von euch gibt einem Stern einen Namen und meint damit etwas, das er nicht laut sagen wollte"),
        Plan("dance", "🎻", 1, "Tanzen gehen", "Going dancing", "in der Taverne", "in the tavern", "In der Taverne wird heute gespielt. Ich tanze schlecht und mit Überzeugung. Gehst du mit?", "There's music at the tavern tonight. I dance badly and with conviction. Will you come?",
            "Die Kapelle spielt plötzlich ein langsames Stück, alle anderen setzen sich, und ihr steht allein auf der Fläche"),
        Plan("theatre", "🎭", 1, "Loge im Theater", "A box at the theatre", "auf der Bühne", "on the stage", "Zwei Plätze, zu gut für uns. Das Stück soll furchtbar sein. Hinterher dürfen wir es besser spielen.", "Two seats, too good for us. The play is said to be dreadful. Afterwards we may act it better.",
            "Eine Schauspielerin fällt aus, und jemand zeigt auf euch: Die Liebesszene braucht zwei Leute, sofort"),
        Plan("garden", "🌙", 2, "Nachts im Garten", "In the garden at night", "im Garten", "in the garden", "Der alte Garten ist nachts verschlossen. Ich weiß, wo die Mauer niedrig ist. Traust du dich?", "The old garden is locked at night. I know where the wall is low. Do you dare?",
            "Schritte kommen näher, eine Laterne: Ihr müsst euch dicht beieinander verstecken und keinen Laut machen"),
        Plan("bath", "♨️", 2, "Ins Badehaus", "To the bathhouse", "im Badehaus", "at the bathhouse", "Das Badehaus gehört uns bis Mitternacht. Heißes Wasser, kalter Wein, und niemand, der etwas von uns will. Kommst du mit?", "The bathhouse is ours till midnight. Hot water, cold wine, and nobody who wants anything from us. Will you come?",
            "Im Dampf erzählt es sich leichter: Eine alte Narbe oder ein Mal kommt zur Sprache, und dahinter steckt etwas, das sonst keiner weiß"),
        Plan("dinner", "🕯️", 2, "Zu mir, ohne Ausrede", "My place, no excuses", "in meinem Zimmer", "in my room", "Diesmal keine Ausrede, kein Vorwand: Ich will dich heute Abend bei mir haben. Essen gibt es auch. Vermutlich.", "No excuse this time, no pretext: I want you at my place tonight. There will be food, too. Probably.",
            "Es klopft im falschen Moment, und ihr entscheidet zusammen, ob ihr aufmacht oder ganz still seid"),
        Plan("game", "🎲", 3, "Wer zuerst nachgibt", "Whoever gives in first", "im Schlafzimmer", "in the bedroom", "Ein Spiel für heute Nacht: Jeder darf dem anderen drei Bitten stellen. Nein sagen ist erlaubt, lügen nicht. Spielst du mit?", "A game for tonight: each of us may ask the other for three things. Saying no is allowed, lying isn't. Will you play?",
            "Bei der letzten Bitte wird aus dem Spiel Ernst: Die Figur bittet um etwas, das nichts mit dem Körper zu tun hat und sie viel Mut kostet"))

    /** Where the two of you can go. [p] already through [Grown.cast]. */
    fun open(p: Profile) = ALL.filter { it.from <= p.filters.romance && (it.from < 2 || Grown.up(p)) }
    fun of(m: ChatMessage?): Plan? = m?.takeIf { it.role == "user" }?.quote?.let { q -> ALL.firstOrNull { it.isIt(q) } }

    /** What the evening needs right now. [history] with the player's newest message last. */
    fun note(history: List<ChatMessage>, name: String, safeword: String = ""): String {
        val at = history.indexOfLast { of(it) != null }; if (at < 0) return ""; val plan = of(history[at])!!; val since = history.drop(at).filter { it.role == "user" }
        if (since.any { app.velthar.ai.Prompts.signal(it.text, safeword) == 3 } || history.last().time - history[at].time > 36 * 3_600_000L) return ""
        return when (val n = since.size) {
            1 -> " | EINLADUNG: Der Spieler lädt $name ein: „${plan.title}“ (${plan.place}). $name entscheidet selbst, nach Bindung und Laune: zusagen, zusagen mit einer Bedingung oder absagen und etwas anderes vorschlagen. Bei Zusage: ein Satz, wie $name sich darauf freut (oder es zu verbergen versucht), dann seid ihr gleich dort, mit einem ersten Bild vom Ort."
            4 -> " | VERABREDUNG „${plan.title}“, DIE WENDUNG (nur wenn ihr wirklich dort seid und es gerade passt): ${plan.turn}. Fang damit an und lass den Spieler entscheiden, wie es weitergeht."
            7 -> " | VERABREDUNG „${plan.title}“, DER STILLE MOMENT: Es wird ruhiger. $name sagt oder zeigt etwas, das nur heute Abend herauskommt, klein und ehrlich."
            10 -> " | VERABREDUNG „${plan.title}“, DER ABSCHIED: Der Abend neigt sich. $name findet einen Abschied, der zu euch passt, nimmt eine Kleinigkeit von heute mit und deutet an, ob es ein nächstes Mal gibt. Will der Spieler bleiben, bleibt ihr."
            in 2..11 -> " | VERABREDUNG: Ihr seid zusammen unterwegs: „${plan.title}“. Bleibt am Ort, kein Alltag, keine Aufträge; $name bringt selbst etwas ein (ein Spiel, eine Frage, eine Herausforderung)."
            else -> "" } }
}
