package app.velthar.game

import app.velthar.data.*

/**
 * Notes of hand: whoever loses to the player writes down what they owe, and the player keeps the note until an evening it suits them.
 * What is owed is a favour between two people who are close; a note never outranks a "no".
 */
object Owe {
    /** [does]: what they do the moment the note is called in. */
    class Favour(private val de: String, private val en: String, val does: String, val saysDe: String, val saysEn: String) { val name get() = tr(de, en); internal fun named(t: String) = t.endsWith(": $de.") || t.endsWith(": $en.") || t.endsWith(": $de.“") || t.endsWith(": $en.”") }
    /** Saved by number: only ever add at the end. */
    val FAVOURS = listOf(
        Favour("Ein Kuss, wann ich will", "A kiss whenever I like", "{N} lässt alles liegen, kommt her und küsst den Spieler so lange, bis der Zettel vergessen zu Boden fällt", "Damit sind wir quitt. Leider.", "That makes us even. Sadly."),
        Favour("Zehn Minuten Rücken kraulen", "Ten minutes of scratching my back", "{N} setzt sich hinter den Spieler, schiebt beide Hände unter den Stoff und fährt mit den Fingernägeln ganz langsam den Rücken hinauf und wieder hinunter", "Sag, wenn es zu viel wird. Ich höre nur ungern auf.", "Say if it gets too much. I don't like stopping."),
        Favour("Eine ehrliche Antwort", "One honest answer", "{N} setzt sich dem Spieler gegenüber, so nah, dass sich die Knie berühren, und hebt die rechte Hand wie zum Schwur", "Frag. Ich lüge nicht.", "Ask. I won't lie."),
        Favour("Eine Stunde bestimme ich", "For an hour, I decide", "{N} verbeugt sich übertrieben tief, kommt dabei dem Gesicht des Spielers sehr nah und bleibt genau dort", "Eine Stunde. Was soll ich als Erstes tun?", "One hour. What do I do first?"),
        Favour("Drei Komplimente, laut", "Three compliments, out loud", "{N} nennt drei Dinge, die {N} am Spieler schön findet, jedes in einem eigenen Satz, und beim dritten wird die Stimme leise", "Das dritte hätte ich dir auch so gesagt.", "I'd have told you the third one anyway."),
        Favour("Eine Geschichte, mein Kopf auf deinem Schoß", "A story, my head in your lap", "{N} zieht den Kopf des Spielers auf den eigenen Schoß, krault ihm das Haar und fängt an zu erzählen", "Es war einmal jemand, der einfach nicht verlieren konnte.", "Once upon a time there was somebody who simply could not lose."),
        Favour("Ein heißes Bad, von dir gemacht", "A hot bath, made by you", "{N} macht Wasser heiß, prüft es mit dem Ellenbogen, zieht dem Spieler die Schuhe aus und krempelt sich die Ärmel hoch", "Rein mit dir. Den Rücken übernehme ich.", "In you go. I'll do your back."),
        Favour("Du trägst mich ins Bett", "You carry me to bed", "{N} hebt den Spieler mit einem lauten Ächzen hoch, trägt ihn quer durch den Raum und beschwert sich bei jedem Schritt, ohne den Griff zu lockern", "Nächstes Mal gewinne ich. Allein schon wegen meines Rückens.", "Next time I win. If only for the sake of my back."))
    private const val GIVE_DE = "Dafür schreibst du mir einen Schuldschein"; private const val GIVE_EN = "For that you write me a note of hand"
    private const val CALL_DE = "Heute löse ich ihn ein"; private const val CALL_EN = "Tonight I'm calling it in"
    fun ask(i: Int) = tr("$GIVE_DE: ${FAVOURS[i].name}.", "$GIVE_EN: ${FAVOURS[i].name}.")
    fun call(i: Int) = tr("*Ich lege deinen Schuldschein vor dich hin.* $CALL_DE: ${FAVOURS[i].name}.", "*I put your note of hand down in front of you.* $CALL_EN: ${FAVOURS[i].name}.")
    private fun which(t: String) = FAVOURS.indexOfFirst { it.named(t.trim()) }
    private fun asked(t: String) = if (GIVE_DE in t || GIVE_EN in t) which(t) else -1
    private fun called(t: String) = if (CALL_DE in t || CALL_EN in t) which(t) else -1
    fun part(t: String) = asked(t) >= 0 || called(t) >= 0

    /** [at]: when it was written; [done]: when it was called in, 0 while it is still good. */
    class Note(val at: Long, val i: Int, val done: Long) { val what get() = FAVOURS[i] }
    fun all(c: Character) = c.owed.mapNotNull { x -> val l = x.split('\t'); val i = l.getOrNull(1)?.toIntOrNull()?.takeIf { it in FAVOURS.indices }; val at = l[0].toLongOrNull(); if (i == null || at == null) null else Note(at, i, l.getOrNull(2)?.toLongOrNull() ?: 0) }
    fun open(c: Character) = all(c).filter { it.done == 0L }
    /** What to ask for now: nothing that is already owed. */
    fun offers(c: Character, n: Int = 3): List<Int> { val has = open(c).map { it.i }; return FAVOURS.indices.filter { it !in has }.shuffled(kotlin.random.Random((c.id + "·owe").hashCode() * 31L + c.holds.size + c.owed.size)).take(n) }
    fun chips(c: Character, n: Int = 3) = offers(c, n).map { "📜 " + FAVOURS[it].name to ask(it) }

    /** After an answer: written or called in, once each, however often the answer is fetched anew. */
    fun kept(c: Character, p: Profile, turns: List<ChatMessage>): List<String> { if (!Spot.may(p, c)) return c.owed; val m = turns.lastOrNull { it.role == "user" } ?: return c.owed; val l = all(c); fun w(n: Note) = "${n.at}\t${n.i}" + if (n.done == 0L) "" else "\t${n.done}"
        asked(m.text).let { i -> if (i >= 0) return (l.filterNot { it.at == m.time } + Note(m.time, i, 0)).map(::w).takeLast(40) }
        val i = called(m.text); if (i < 0 || l.any { it.i == i && it.done == m.time }) return c.owed; val n = l.firstOrNull { it.i == i && it.done == 0L } ?: return c.owed
        return l.map { w(if (it === n) Note(n.at, n.i, m.time) else it) } }

    private val SIGNS_DE = listOf("Lies es dir gut durch. Ich habe schön geschrieben.", "Verlier ihn nicht. Oder doch, verlier ihn.", "Und wehe, du zeigst das jemandem."); private val SIGNS_EN = listOf("Read it carefully. I used my good handwriting.", "Don't lose it. Or do, please lose it.", "And don't you dare show that to anyone.")
    fun note(turns: List<ChatMessage>, p: Profile, c: Character, book: Boolean = false): String { val m = turns.lastOrNull()?.takeIf { it.role == "user" } ?: return ""; if (!Spot.may(p, c)) return ""; val n = c.name.callName(); val gives = asked(m.text); val calls = called(m.text); if (gives < 0 && calls < 0) return ""
        return " | EIN SCHULDSCHEIN: " + (if (gives >= 0) "Der Spieler hat gewonnen und will von $n einen Zettel, auf dem steht, was $n ihm schuldet. Die Antwort BEGINNT damit, dass $n seufzt, ein Stück Papier und etwas zum Schreiben zusammensucht und beim Schreiben laut mitspricht: „${tr("Gut für", "Good for")}: ${FAVOURS[gives].name}. ${tr("Gilt, wann du willst.", "Valid whenever you like.")}“ Dann unterschreibt $n, faltet den Zettel, schiebt ihn dem Spieler langsam unter den Kragen und sagt: „${tr(SIGNS_DE[pick(c, m)], SIGNS_EN[pick(c, m)])}“ Eingelöst wird er erst an einem anderen Tag. "
            else "Der Spieler legt $n einen Schuldschein hin, den $n früher selbst geschrieben hat, und löst ihn JETZT ein: »${FAVOURS[calls].name}« (»ich« und »mein« meint dabei den Spieler). Die Antwort BEGINNT damit, dass $n die eigene Unterschrift erkennt, lacht und den Zettel mitten durchreißt. Dann hält $n Wort: ${FAVOURS[calls].does.replace("{N}", n)}. Dazu sagt $n: „${tr(FAVOURS[calls].saysDe, FAVOURS[calls].saysEn)}“ ") +
            (if (book) "Erzählt wird das wie jede andere Seite des Abenteuers; was $n sagt, steht in Anführungszeichen. Niemand platzt herein. " else "") }
    private fun pick(c: Character, m: ChatMessage) = Math.floorMod((c.id + "·sign").hashCode() + (m.time / 1000).toInt() * 7, SIGNS_DE.size)
}
