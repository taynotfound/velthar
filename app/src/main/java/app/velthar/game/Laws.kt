package app.velthar.game

import app.velthar.data.*

/**
 * The one law of a world, in play: where nobody can lie, where feelings turn into songs, where it is always the same
 * Sunday. The lore says it once, far up in the instructions; what counts for this very page is said here, close to the end.
 */
object Laws {
    /** What stands over the first page: nobody should find out by accident. */
    fun motto(world: String): String? = when (world) {
        "wahrstadt" -> tr("Niemand kann hier lügen. Auch du nicht.", "Nobody can lie here. Not even you.")
        "schleife" -> tr("Hier ist immer derselbe Sonntag. Nur du erinnerst dich.", "It is always the same Sunday here. Only you remember.")
        "liedmark" -> tr("Wer hier zu viel fühlt, muss singen.", "Feel too much here and you have to sing.")
        "winzig" -> tr("Du bist so groß wie ein Daumen.", "You are as tall as a thumb.")
        else -> null
    }

    /** For the narrator: how the law shows on the next page. */
    fun note(s: Story, action: String): String = if (s.learn.isNotBlank()) "" else when (s.worldId) {
        "wahrstadt" -> " | GESETZ DIESER WELT: Niemand kann lügen, auch der Spieler nicht." + (if (claims(action)) " Er sagt gerade etwas. Stimmt es nicht mit dem überein, was die Geschichte weiß oder was er wirklich vorhat, rutscht ihm mitten im Satz die Wahrheit heraus (wörtliche Rede, peinlich genau), und alle hören es. Stimmt es, sag nichts dazu." else "") +
            " Andere dürfen ausweichen, schweigen oder mit Gegenfragen antworten; lass das merken."
        "liedmark" -> " | GESETZ DIESER WELT: Wird ein Gefühl zu stark, muss die Figur singen." + if (sang(s)) " Eben wurde gesungen: diesmal nur, wenn wieder jemand die Fassung verliert, sonst wirkt das letzte Lied nach (Blicke, Ohrwurm, Gerede)."
            else " Braucht die Szene ein Lied, dann 2 bis 4 gereimte Zeilen, jede in einer eigenen Zeile und mit »♪ « am Anfang, im Ton der Figur; das Lied verrät etwas, das sie nicht sagen wollte."
        "schleife" -> loop(s)
        "winzig" -> " | GESETZ DIESER WELT: Alle sind daumengroß. Miss jeden Weg und jedes Ding daran (eine Stufe ist eine Klippe, ein Krümel eine Mahlzeit)."
        else -> ""
    }
    /** The same for a word whispered aside: whoever walks with you is under the law, too. */
    fun whisper(s: Story): String = if (s.learn.isNotBlank()) "" else when (s.worldId) {
        "wahrstadt" -> "\nGESETZ DIESER WELT: Du kannst hier nicht lügen, auch nicht aus Höflichkeit. Fragt der Spieler etwas, das du lieber für dich behieltest, weichst du aus, schweigst, oder die Wahrheit rutscht dir heraus."
        "liedmark" -> "\nGESETZ DIESER WELT: Wird ein Gefühl zu stark, musst du singen, sogar beim Flüstern (höchstens 2 gereimte Zeilen, jede mit »♪ « am Anfang; es ist dir peinlich). Nur, wenn es dich wirklich packt."
        "schleife" -> "\nGESETZ DIESER WELT: Es ist immer derselbe Sonntag, und nur der Spieler erinnert sich." + if (sunday(s) > 3) " Du hast starke Déjà-vus und ahnst, dass er recht hat." else " Für dich ist es der erste; höchstens kommt dir etwas bekannt vor."
        "winzig" -> "\nGESETZ DIESER WELT: Ihr seid beide daumengroß."
        else -> ""
    }
    private fun claims(action: String) = action.any { it in "„“\"»«" } || Regex("\\b(sag|erzähl|behaupt|antwort|versprech|versprich|lüg|erklär|say|tell|claim|answer|promise|lie|explain)", RegexOption.IGNORE_CASE).containsMatchIn(action)
    private fun sang(s: Story) = s.messages.lastOrNull { it.role == "assistant" }?.text?.contains('♪') == true

    // ---- the Sunday
    private val DAY = listOf(7 * 60 to "7:00 läuten die Glocken, ein Hund bellt dreimal", 9 * 60 to "9:00 verliert auf dem Markt eine Frau einen Korb Äpfel", 12 * 60 to "12:00 ist Hochzeit am Brunnen, der Bräutigam zweifelt",
        15 * 60 to "15:00 kommt das Gewitter", 20 * 60 to "20:00 beginnt das Stadtfest", 23 * 60 + 58 to "23:58 geschieht am Uhrturm das Schlimme")
    /** Minutes since midnight in "Sonntag, 21:40", or null when there is no clock in it. */
    fun minutes(time: String): Int? = Regex("(?<!\\d)([01]?\\d|2[0-3])[:.]([0-5]\\d)(?!\\d)").find(time)?.let { it.groupValues[1].toInt() * 60 + it.groupValues[2].toInt() }
    /** Which Sunday this is; the first one needs no heading. */
    fun sunday(s: Story): Int = s.messages.maxOfOrNull { it.opens?.sunday ?: 0 }?.coerceAtLeast(1) ?: 1
    /** The day begins anew when the clock jumps back into the morning. */
    fun again(s: Story, time: String): Int? { if (s.worldId != "schleife" || s.learn.isNotBlank()) return null; val was = minutes(s.state.time) ?: return null; val now = minutes(time) ?: return null
        return if (now <= 10 * 60 && was - now >= 60) sunday(s) + 1 else null }
    /** [opening] of an act, of a Sunday, or of both. */
    fun opening(s: Story, opening: ActOpening?, time: String): ActOpening? { val n = again(s, time) ?: return opening; return opening?.copy(sunday = n) ?: ActOpening(0, sunday = n) }
    private fun loop(s: Story): String { val n = sunday(s); val now = minutes(s.state.time); val next = now?.let { t -> DAY.firstOrNull { it.first > t } }
        return " | GESETZ DIESER WELT: Es ist Sonntag Nr. $n, immer derselbe. Schreibe \"time\" als »Sonntag, HH:MM«." +
            (if (now == null) " Der Tag beginnt: um ${DAY[0].second}." else if (next != null) " Als Nächstes im Tageslauf: um ${next.second}, wenn der Spieler es nicht ändert." else "") +
            (if (now != null && now >= 20 * 60) " Mit dem Ende dieses Tages (oder wenn der Spieler stirbt oder einschläft) springt alles zurück: Er wacht um 7:00 auf, dieselben Glocken, dieselben Sätze; setze \"time\" auf »Sonntag, 07:00«." else "") +
            (if (n > 1) " Nur der Spieler erinnert sich an die früheren Sonntage; die anderen begegnen ihm zum ersten Mal" + (if (n > 3) ", Begleiter haben starke Déjà-vus" else ", Begleiter haben höchstens ein Déjà-vu") + ". Was er schon weiß, darf er nutzen: Es öffnet neue Wege, statt Szenen zu wiederholen." else "") }
}
