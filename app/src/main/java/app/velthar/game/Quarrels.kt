package app.velthar.game

import app.velthar.data.tr

/**
 * What two places can fall out over. Four points each. The first is dear to both, and each side has a reason for it that they keep
 * to themselves; whoever knows both reasons sees the third way. {A} and {B} stand for the two places.
 */
object Quarrels {
    /** [a] and [b]: how it looks when that side gets it all; [half]: when they split it. */
    class Point(private val n: Pair<String, String>, private val x: Pair<String, String>, private val h: Pair<String, String>, private val y: Pair<String, String>) {
        val name get() = tr(n.first, n.second); val a get() = tr(x.first, x.second); val half get() = tr(h.first, h.second); val b get() = tr(y.first, y.second) }
    class Quarrel(val id: String, val emoji: String, private val t: Pair<String, String>, private val h: Pair<String, String>, val points: List<Point>, private val a: Pair<String, String>, private val b: Pair<String, String>, private val w: Pair<String, String>) {
        val title get() = tr(t.first, t.second); val hook get() = tr(h.first, h.second)
        /** Why the first point is so dear to {A}, and to {B}. */
        val whyA get() = tr(a.first, a.second); val whyB get() = tr(b.first, b.second)
        val third get() = tr(w.first, w.second) }

    val ALL = listOf(
        Quarrel("bruecke", "🌉", "Die halbe Brücke" to "Half a Bridge",
            "{A} und {B} haben eine Brücke gebaut, jeder von seiner Seite. In der Mitte treffen sich die Hälften nicht. Es fehlt genau ein Meter, und zwar seitlich." to "{A} and {B} built a bridge, each from their own side. In the middle the halves don't meet. They miss by exactly one metre, sideways.",
            listOf(Point("Wer umbaut" to "Who rebuilds", "{B} reißt seine Hälfte ab" to "{B} tears down its half", "Beide bauen einen Knick ein" to "Both build in a kink", "{A} reißt seine Hälfte ab" to "{A} tears down its half"),
                Point("Der Brückenzoll" to "The bridge toll", "{A} kassiert" to "{A} collects it", "Jeder kassiert jeden zweiten Tag" to "Each collects every other day", "{B} kassiert" to "{B} collects it"),
                Point("Der Name der Brücke" to "The name of the bridge", "Sie heißt nach {A}" to "It is named after {A}", "Zwei Schilder, zwei Namen" to "Two signs, two names", "Sie heißt nach {B}" to "It is named after {B}"),
                Point("Wer sie im Winter fegt" to "Who sweeps it in winter", "{B} fegt" to "{B} sweeps", "Jeder fegt bis zur Mitte" to "Each sweeps up to the middle", "{A} fegt" to "{A} sweeps")),
            "Der eigene Baumeister hat den Fehler am ersten Tag bemerkt und nichts gesagt. Es wäre eine furchtbare Blamage." to "Their own master builder noticed the mistake on the first day and said nothing. It would be a terrible embarrassment.",
            "Unter ihrem letzten Pfeiler brütet seit dem Frühjahr ein Paar Eisvögel, und alle Kinder haben ihnen Namen gegeben." to "A pair of kingfishers has been nesting under their last pillar since spring, and all the children have given them names.",
            "In die Lücke kommt eine Plattform mit einem Wirtshaus. Kein Pfeiler fällt, und es war von Anfang an so geplant" to "A platform with an inn goes into the gap. No pillar falls, and it was planned that way all along"),
        Quarrel("glocke", "🔔", "Eine Glocke für zwei" to "One Bell for Two",
            "Vor hundert Jahren haben {A} und {B} zusammen eine Glocke gekauft. Seitdem hängt sie im Winter hier und im Sommer dort. Dieses Jahr will niemand sie herausgeben." to "A hundred years ago {A} and {B} bought a bell together. Ever since it has hung here in winter and there in summer. This year nobody will hand it over.",
            listOf(Point("Wo die Glocke hängt" to "Where the bell hangs", "Für immer in {A}" to "In {A} for good", "Weiter abwechselnd" to "Taking turns as before", "Für immer in {B}" to "In {B} for good"),
                Point("Wann sie läutet" to "When it rings", "Nach der Uhr von {A}" to "By the clock of {A}", "Nur mittags, da sind sich alle einig" to "Only at noon, which all agree on", "Nach der Uhr von {B}" to "By the clock of {B}"),
                Point("Das Seil" to "The rope", "{B} bezahlt ein neues" to "{B} pays for a new one", "Jeder bezahlt ein Ende" to "Each pays for one end", "{A} bezahlt ein neues" to "{A} pays for a new one"),
                Point("Die Delle im Rand" to "The dent in the rim", "{B} entschuldigt sich" to "{B} apologises", "Es war der Wind" to "It was the wind", "{A} entschuldigt sich" to "{A} apologises")),
            "Die alte Glöcknerin hört kaum noch etwas. Diese Glocke ist das letzte Geräusch, das sie erkennt, und alle tun so, als wüssten sie es nicht." to "The old bell-ringer can hardly hear any more. This bell is the last sound she knows, and everybody pretends not to notice.",
            "Als die Glocke weg war, haben sich im Nebel drei Fischer verirrt. Sie kamen zurück, aber niemand spricht darüber, wie knapp es war." to "While the bell was away, three fishermen lost their way in the fog. They came back, but nobody speaks of how close it was.",
            "Die Glocke kommt auf den Hügel dazwischen, die Glöcknerin zieht in das Haus darunter, und man hört sie in beiden Orten und draußen im Nebel" to "The bell goes up on the hill between, the bell-ringer moves into the house below, and it is heard in both places and out in the fog"),
        Quarrel("suppe", "🍲", "Der Suppenkrieg" to "The Soup War",
            "{A} und {B} behaupten beide, die berühmte Rote Suppe erfunden zu haben. Es gab böse Briefe, dann böse Lieder, und letzte Woche flog ein Löffel." to "{A} and {B} both claim to have invented the famous Red Soup. There were angry letters, then angry songs, and last week a spoon was thrown.",
            listOf(Point("Wer sie erfunden hat" to "Who invented it", "{A}, amtlich und mit Tafel" to "{A}, officially and with a plaque", "Beide am selben Abend" to "Both on the same evening", "{B}, amtlich und mit Tafel" to "{B}, officially and with a plaque"),
                Point("Mit oder ohne Kümmel" to "With caraway or without", "Mit, wie in {A}" to "With, as in {A}", "Kümmel steht daneben" to "Caraway on the side", "Ohne, wie in {B}" to "Without, as in {B}"),
                Point("Der Verkauf auf Märkten" to "Selling it at markets", "Nur {A}" to "Only {A}", "Jeder auf seinem Markt" to "Each at their own market", "Nur {B}" to "Only {B}"),
                Point("Der geworfene Löffel" to "The thrown spoon", "Er bleibt in {A} im Museum" to "It stays in the museum in {A}", "Er wird eingeschmolzen" to "It is melted down", "Er geht zurück nach {B}" to "It goes back to {B}")),
            "Das Rezept stand auf der Rückseite eines Abschiedsbriefs. Wer nachforscht, liest auch die Vorderseite." to "The recipe was on the back of a farewell letter. Whoever looks into it will read the front as well.",
            "Die Frau, die sie immer gekocht hat, erinnert sich an fast nichts mehr. Nur beim Kochen weiß sie noch, wer sie ist." to "The woman who always cooked it hardly remembers anything now. Only when cooking does she still know who she is.",
            "Auf der Tafel steht der Name der Köchin, die eines Abends von {A} nach {B} ging, und einmal im Jahr kocht sie für alle. Der Brief bleibt zu" to "The plaque bears the name of the cook who one evening went from {A} to {B}, and once a year she cooks for everybody. The letter stays closed"),
        Quarrel("riese", "🗻", "Der Riese auf der Grenze" to "The Giant on the Border",
            "Zwischen {A} und {B} liegt ein Riese und schläft. Er schnarcht nach {A}, seine Füße ragen nach {B}, und jetzt wird es Winter, und jemand muss ihn zudecken." to "Between {A} and {B} lies a giant, asleep. He snores towards {A}, his feet stick out into {B}, and now winter is coming and somebody has to tuck him in.",
            listOf(Point("Ob er geweckt wird" to "Whether to wake him", "Nein, niemals" to "No, never", "Man flüstert ihm etwas zu" to "Somebody whispers to him", "Ja, sofort" to "Yes, at once"),
                Point("Die Decke" to "The blanket", "{B} strickt sie allein" to "{B} knits it alone", "Jeder strickt bis zum Knie" to "Each knits up to the knee", "{A} strickt sie allein" to "{A} knits it alone"),
                Point("Die Schafe auf seinem Bauch" to "The sheep on his belly", "Sie gehören {A}" to "They belong to {A}", "Jeder bekommt jedes zweite" to "Each gets every other one", "Sie gehören {B}" to "They belong to {B}"),
                Point("Das Schnarchen" to "The snoring", "Man dreht ihn nach {B}" to "He is turned towards {B}", "Man dreht ihn auf den Rücken" to "He is turned on his back", "Es bleibt, wie es ist" to "It stays as it is")),
            "Er spricht im Schlaf, und er kennt jedes Geheimnis der Stadt. Wacht er auf, erzählt er womöglich weiter." to "He talks in his sleep, and he knows every secret in town. If he wakes, he might go on talking.",
            "Ein Kind aus dem Ort hat ihm versprochen, ihn zum ersten Schnee zu wecken. Er hat noch nie welchen gesehen." to "A child of the place promised to wake him for the first snow. He has never seen any.",
            "Das Kind weckt ihn für eine Stunde Schnee, singt ihn wieder in den Schlaf, und was er dabei sagt, gilt als Märchen" to "The child wakes him for one hour of snow, sings him back to sleep, and whatever he says counts as a fairy tale"),
        Quarrel("fest", "🎏", "Zwei Feste, eine Nacht" to "Two Feasts, One Night",
            "{A} und {B} feiern ihr größtes Fest in derselben Nacht und stehlen sich seit Jahren gegenseitig die Gäste, die Musikanten und zuletzt den Mond." to "{A} and {B} hold their greatest feast on the same night, and for years they have been stealing each other's guests, musicians and most recently the moon.",
            listOf(Point("Wem die Nacht gehört" to "Whose night it is", "{A} feiert, {B} verschiebt" to "{A} celebrates, {B} moves", "Bis Mitternacht hier, danach dort" to "Here until midnight, there after", "{B} feiert, {A} verschiebt" to "{B} celebrates, {A} moves"),
                Point("Das Feuerwerk" to "The fireworks", "Es steigt über {A}" to "They go up over {A}", "Es steigt über dem Fluss" to "They go up over the river", "Es steigt über {B}" to "They go up over {B}"),
                Point("Die Musikanten" to "The musicians", "Sie spielen in {A}" to "They play in {A}", "Sie spielen im Gehen" to "They play while walking", "Sie spielen in {B}" to "They play in {B}"),
                Point("Wer aufräumt" to "Who clears up", "{B}" to "{B}", "Wer zuletzt geht" to "Whoever leaves last", "{A}" to "{A}")),
            "Vor Jahren ging in dieser Nacht jemand fort und sagte: Zum Fest bin ich zurück. Seitdem bleibt ein Stuhl frei." to "Years ago somebody left on this night, saying: I'll be back for the feast. Since then one chair has been kept free.",
            "Sie sind so wenige geworden, dass ihr Fest nur noch voll aussieht, weil sie Strohpuppen auf die Bänke setzen." to "There are so few of them now that their feast only looks full because they put straw dolls on the benches.",
            "Es gibt eine lange Tafel von {A} bis {B}, ein Fest, keine Strohpuppen, und in der Mitte bleibt ein Stuhl frei" to "There is one long table from {A} to {B}, one feast, no straw dolls, and in the middle one chair is kept free"),
        Quarrel("brunnen", "💧", "Der Brunnen, der antwortet" to "The Well That Answers",
            "Genau auf der Grenze steht ein Brunnen, der Fragen beantwortet, aber nur eine am Tag. {A} und {B} stehen seit Wochen nebeneinander Schlange und reden kein Wort." to "Right on the border stands a well that answers questions, but only one a day. {A} and {B} have been queueing side by side for weeks without a word.",
            listOf(Point("Wem der Brunnen gehört" to "Who owns the well", "{A}" to "{A}", "Gerade Tage hier, ungerade dort" to "Even days here, odd days there", "{B}" to "{B}"),
                Point("Die nächste Frage" to "The next question", "{A} stellt sie" to "{A} asks it", "Das Los entscheidet" to "It is drawn by lot", "{B} stellt sie" to "{B} asks it"),
                Point("Der Eimer" to "The bucket", "{B} ersetzt ihn" to "{B} replaces it", "Man nimmt einen Hut" to "They use a hat", "{A} ersetzt ihn" to "{A} replaces it"),
                Point("Wer sich fürs Drängeln entschuldigt" to "Who apologises for jumping the queue", "{B}" to "{B}", "Beide gleichzeitig" to "Both at the same time", "{A}" to "{A}")),
            "Sie haben ihn gefragt, wann ihr Fluss versiegt. Er hat geantwortet. Es ist bald." to "They asked it when their river will run dry. It answered. It is soon.",
            "Der Brunnen hat angefangen, zurückzufragen: Ob jemand bei ihm bleibt. Sie schämen sich, dass keiner geantwortet hat." to "The well has started asking back: whether somebody will stay with it. They are ashamed that nobody answered.",
            "Neben den Brunnen kommt ein Haus, in dem immer jemand aus beiden Orten wohnt. Er bekommt Gesellschaft, und sein Wasser reicht für den Fluss" to "A house is built beside the well where somebody from both places always lives. It gets company, and its water is enough for the river"),
    )
    fun of(id: String) = ALL.firstOrNull { it.id == id }
}
