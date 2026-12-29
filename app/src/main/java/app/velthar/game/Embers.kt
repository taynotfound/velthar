package app.velthar.game

import app.velthar.data.*

/**
 * How a love scene is told, sent along only while two people are getting close: where they are (coming closer, in the middle of it,
 * afterwards), one thing to look at this time, and what makes such a scene belong to these two. What romance editors ask for: somebody
 * wants something, every touch gets an answer, something is different at the end, and nobody counts arms and legs.
 */
object Embers {
    private val NEAR = Regex("küss|kuss|\\bkiss|umarm|\\bhug|streichel|streich(?:e|t|st)? .{0,24}(?:haar|wange|hals|nacken|rücken|schulter|haut)|caress|in deinen armen|in (?:your|my) arms|eng an (?:dich|mich)|an mich|zieh\\w* (?:dich|mich|sie|ihn) (?:an sich|näher)|" +
        "pull\\w* (?:you|me|her|him) close|unter der decke|under the blanket|im bett|\\bin bed\\b|auszieh|ausgezogen|knöpf\\w* .{0,20}auf|undress|unbutton|nackt|naked|auf (?:deiner|meiner) haut|on (?:your|my) skin|lippen|\\blips\\b|" +
        "\\bsex\\b|schlaf(?:en)? mit (?:mir|dir)|mit (?:mir|dir) schlafen|sleep with (?:me|you)|mak(?:e|ing) love|stöhn|\\bmoan|orgasm|erregt|\\baroused|schenkel|\\bthigh|brüste|\\bbreasts?\\b|(?:deinem|meinem|deinen|meinen) schoß", RegexOption.IGNORE_CASE)
    private val AFTER = Regex("danach|hinterher|afterwards|schlaf(?:en|e)? (?:wir|ein)|einschlafen|fall asleep|am (?:nächsten )?morgen|next morning|außer atem|aufwachen|wake up", RegexOption.IGNORE_CASE)
    private val POWER = Regex("fessel|gefesselt|seidenband|augenbinde|blindfold|\\btie[ds]? (?:me|you|up)|befiehl|befehl|gehorch|\\bobey|unterwerf|submi(?:t|ssive)|dominan|\\bknie(?: dich)? (?:nieder|hin)|kneel", RegexOption.IGNORE_CASE)

    /** One thing to look at per turn, so no two answers are built alike. */
    private val EYES = listOf(
        "die Stimme: was sie sagt, was sie verschluckt, wie sie leiser wird. Mindestens ein Satz wörtliche Rede, der nur von ihr kommen kann",
        "die Hände: was sie tun, bevor der Kopf es erlaubt, und wo sie innehalten",
        "die Zeit: ein einziger Augenblick, langsam erzählt, kurz bevor etwas geschieht",
        "der Ort: etwas in diesem Raum mischt sich ein (Kälte am Boden, Regen, eine knarrende Diele, das Licht)",
        "das Ungeschickte: etwas klemmt, kitzelt oder geht schief, und das Lachen bringt beide näher",
        "das Eingeständnis: etwas, das sie noch nie jemandem gesagt oder gezeigt hat, klein und genau",
        "die Antwort des Körpers: Atem, Gänsehaut, Herzschlag, Wärme, ein Zittern, das sie nicht versteckt",
        "das Wollen: was sie sich gerade wünscht, und ob sie es sagt, zeigt oder dich raten lässt")

    /** What the player can say about themselves beforehand: stored in German like other prompt words, the second one is shown. */
    val WISHES get() = listOf("langsames Necken" to tr("Langsames Necken", "Slow teasing"), "umworben werden" to tr("Umworben werden", "Being courted"), "selbst führen" to tr("Selbst führen", "Taking the lead"), "geführt werden" to tr("Geführt werden", "Being led"),
        "Kosenamen" to tr("Kosenamen", "Pet names"), "Flüstern" to tr("Flüstern", "Whispering"), "Lob" to tr("Lob", "Praise"), "freches Mundwerk" to tr("Freches Mundwerk", "A cheeky mouth"), "Kräftemessen" to tr("Kräftemessen", "Tests of strength"), "gespielte Eifersucht" to tr("Gespielte Eifersucht", "Playful jealousy"),
        "verbundene Augen" to tr("Verbundene Augen", "Blindfolds"), "Fesselspiele" to tr("Fesselspiele", "Being tied up"), "Rollenspiel" to tr("Rollenspiel", "Role play"), "fast ertappt werden" to tr("Fast ertappt werden", "Nearly being caught"), "Grobheit" to tr("Grobheit", "Roughness"), "Kuscheln danach" to tr("Kuscheln danach", "Cuddling afterwards"))
    /** Tapped: nothing said → gladly → never → nothing said. */
    fun tapped(m: Map<String, Boolean>, key: String) = when (m[key]) { null -> m + (key to true); true -> m + (key to false); false -> m - key }
    /** Written by hand: a no always counts; a yes only where a scene may be open about it, and never with anything childlike in it. */
    fun added(m: Map<String, Boolean>, text: String, yes: Boolean) = m + text.split(',').map { it.trim().take(60) }.filter { it.isNotEmpty() && !(yes && Grown.youngWords(it)) }.associateWith { yes }
    fun wishes(f: Filters): String { val own = WISHES.map { it.first }.toSet(); val yes = f.likes.filter { (k, v) -> v && (k in own || f.romance >= Filters.EXPLICIT) && !Grown.youngWords(k) }.keys; val no = f.likes.filterValues { !it }.keys
        return (if (no.isEmpty()) "" else "NIEMALS, auch nicht angedeutet oder als Vorschlag: ${no.joinToString()}. ") + if (yes.isEmpty()) "" else "Der Spieler mag: ${yes.joinToString()}. Das ist keine Liste zum Abarbeiten: höchstens eines davon, wenn es sich ergibt und zur Figur passt. " }

    private val WORDS = listOf("Wortwahl: so, wie {N} auch sonst redet; Schüchterne reden anders als Freche. ", "Wortwahl: zärtlich und warm, auch wenn es deutlich wird; nichts Derbes. ",
        "Wortwahl: geradeheraus, einfache klare Wörter, keine Umschreibungen. ", "Wortwahl: derb und dreckig, auch in dem, was {N} dabei sagt; frech, nie abwertend, solange es nicht ausdrücklich gewünscht ist. ")
    private val PACE = listOf("Mal schneller, mal ganz still: kurze Sätze, wenn es dringend wird, lange, wenn ihr Zeit habt. ", "Tempo: langsam. Auskosten, hinhalten, innehalten; pro Antwort nur ein kleines Stück weiter. ", "Tempo: ungeduldig. Kein langes Vorspiel, kurze Sätze, es geht voran, aber nie über ein Zögern hinweg. ")
    /** The choices as shown, in the order of [Filters.words] and [Filters.pace]. */
    val WORD_NAMES get() = listOf(tr("Wie die Figur", "Like them"), tr("Zärtlich", "Tender"), tr("Direkt", "Plain"), tr("Derb", "Dirty"))
    val PACE_NAMES get() = listOf(tr("Wie es kommt", "As it comes"), tr("Langsam", "Slow"), tr("Ungeduldig", "Eager"))

    /** A line pinned as a favourite, or one that got a heart, in a moment like this: that went down well. */
    fun pleased(turns: List<ChatMessage>, who: Character?, open: Boolean = false): String { if (who == null) return ""
        val hearts = turns.filter { it.role == "assistant" && it.mark in HEARTS && NEAR.containsMatchIn(it.text) && (open || !it.adult) }.map { it.text }; val pins = who.moments.map { it.substringAfter(": ") }.filter { NEAR.containsMatchIn(it) }
        val l = (pins + hearts).map { it.replace("*", "").replace(Regex("\\s+"), " ").trim().take(130) }.distinct().takeLast(3); return if (l.isEmpty()) "" else "Das ist beim Spieler gut angekommen (den Ton und die Art treffen, NIE den Wortlaut wiederholen): ${l.joinToString(" | ") { "»$it«" }}. " }
    private val HEARTS = setOf("❤️", "❤", "🔥", "😍", "🥰", "😘", "💛")

    private const val TALE = "Der Erzähler lässt den beiden diesen Augenblick: kein Überfall, kein Auftrag, kein Bote, keine Probe, kein Ortswechsel, solange der Spieler bleibt. Andere Begleiter sind gerade nicht dabei oder ziehen sich zurück. Die drei OPTION-Zeilen gehören in diesen Moment: eine zärtliche, eine freche, eine, die langsamer macht oder aufhört. Im <state> ändert sich dabei fast nichts."
    private const val LATER = "<later> darf ein frecher oder zärtlicher Zettel sein, der auf diesen Moment anspielt, ohne ihn auszusprechen: Er könnte jemandem über die Schulter gelesen werden."
    /** Between two people who are close, the note for later may tease now and then, also after quite ordinary talk. */
    fun later(p: Profile, who: Character, turn: Int): String = if (!Grown.sensual(p) || who.affection < 60 || turn % 3 != 0) "" else " | $LATER".replace("diesen Moment", "euch beide")
    /** In an adventure: while two of them are close, the tale leaves its surprises for another page. */
    fun undisturbed(turns: List<ChatMessage>, p: Profile) = Grown.sensual(p) && at(turns, p.filters.safeword).let { it == At.THERE || it == At.AFTER }

    enum class At { NONE, NEARING, THERE, AFTER }
    /** [turns]: the talk with the player's newest message last. */
    fun at(turns: List<ChatMessage>, safeword: String = ""): At { val t = turns.filter { it.role != "image" }.takeLast(8)
        if (t.any { it.role == "user" && app.velthar.ai.Prompts.signal(it.text, safeword) == 3 }) return At.NONE
        val n = t.count { NEAR.containsMatchIn(it.text) }; if (n == 0 || t.takeLast(3).none { NEAR.containsMatchIn(it.text) || AFTER.containsMatchIn(it.text) }) return At.NONE
        return if (n >= 2 && t.lastOrNull { it.role == "user" }?.let { AFTER.containsMatchIn(it.text) } == true) At.AFTER else if (n >= 3) At.THERE else At.NEARING }

    /** [p]: already through [Grown.cast] for everybody in the scene. [who]: the one the player talks with; null in an adventure. */
    fun note(turns: List<ChatMessage>, p: Profile, who: Character? = null): String {
        if (!Grown.sensual(p) || who != null && who.affection < 40 || turns.lastOrNull { it.role == "user" }?.let { app.velthar.ai.Prompts.signal(it.text, p.filters.safeword) >= 2 } == true) return ""
        val at = at(turns, p.filters.safeword); if (at == At.NONE) return ""
        val open = p.filters.romance >= Filters.EXPLICIT; val name = who?.name?.callName() ?: "die Figur"; val turn = turns.count { it.role == "assistant" }
        val intim = who?.traits?.get("intim") ?: 0; val power = kotlin.math.abs(intim) >= 5 || turns.filter { it.role == "user" }.takeLast(3).any { POWER.containsMatchIn(it.text) }
        val worn = Rhythm.worn(turns.filter { it.role == "assistant" }.map { it.text }, turns.lastOrNull { it.role == "user" }?.text.orEmpty(), 2)
        return " | LIEBESSZENE (nur unter Erwachsenen, die beide wollen; die Inhaltsregeln gelten): " + when (at) {
            At.NEARING -> "Ihr kommt euch näher. Lass die Spannung wachsen, statt sie aufzulösen: Blick, Stimme, Abstand, zufällige Berührung, dann erst die gewollte. " + (if (p.filters.pace == 2) "Der Spieler mag es ohne Umwege: Ist das Wollen auf beiden Seiten klar, darf es schnell gehen. " else "Keine Stufe überspringen; geh höchstens eine weiter als der Spieler. ") + "Was $name noch zurückhält (Stolz, Angst, ein Versprechen), ist Teil des Reizes. "
            At.THERE -> "Ihr seid mittendrin. Bleib im Augenblick, kein Zeitsprung, keine Zusammenfassung. Erst antwortet $name auf das, was der Spieler gerade getan hat (spüren, dann reagieren, dann erst sprechen), danach kommt GENAU EIN eigener Schritt. " + (if (open) "Sag, was geschieht, klar und beim Namen, ohne abzublenden oder auszuweichen; dasselbe Wort nicht dauernd, nichts aus dem Lehrbuch, nichts Verschämtes. " + WORDS[p.filters.words.coerceIn(0, 3)].replace("{N}", name) else "Es darf knistern, ohne dass du es ausbuchstabierst: Andeutung, Pause, Atem tragen mehr als jede Beschreibung. ") + PACE[p.filters.pace.coerceIn(0, 2)]
            else -> "Es ist danach. Nicht wegschneiden: Wärme, wer zuerst etwas sagt, was für ein Unsinn dabei herauskommt, ein Glas Wasser, eine Decke. Kümmert euch umeinander. Etwas ist jetzt anders zwischen euch, und $name weiß noch nicht, wohin damit. "
        } + "Diesmal im Blick: ${EYES[Math.floorMod(turn * 3 + (who?.id ?: "").hashCode(), EYES.size)]}. " +
            wishes(p.filters) + pleased(turns, who, open) +
            "Es muss eine Szene sein, die nur mit $name so passiert: Beruf, Eigenheiten, das, was ihr zusammen erlebt habt. " +
            (if (power) "Führen und Sich-führen-Lassen ist ein Spiel, das beide abgemacht haben: vorher fragen, was gefällt und was tabu ist, zwischendurch ein leises „Gut so?“, das in die Rolle passt; ein Nein gewinnt immer, und danach fängt man sich gegenseitig auf. " else "") +
            "Nie bestimmen, was der Spieler tut, fühlt oder sagt; lass ihm den nächsten Schritt. Keine Aufzählung von Körperteilen und Handgriffen, keine Floskeln (Schauer über den Rücken, Zeit bleibt stehen, Feuerwerk, samtig, elektrisierend), nichts wiederholen, was in den letzten Antworten schon stand. " + (if (worn.isEmpty()) "" else "Verbraucht, lass es diesmal weg: ${worn.joinToString()}. ") + (if (who == null) TALE else "Zwei bis vier kurze Absätze. Auch <ideas> gehören in diesen Moment: eine zärtliche, eine freche, eine, die langsamer macht. $LATER")
    }
}
