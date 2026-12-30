package app.velthar.game

import app.velthar.data.*

/**
 * What has already happened this evening, told as a fact. "Remember what is off" is easily overlooked; "the boots are off" is not.
 * Only what stands there plainly counts: better one piece too few than one that was only wished for.
 */
object Sofar {
    private const val PIECE = "(\\p{L}*(?:mantel|umhang|jacke|weste|hemd|bluse|kleid|rock|hose|mieder|korsett|gürtel|stiefel|schuhe?|strümpfe|socken|handschuhe?|robe|tunika|gewand|rüstung|brustpanzer|schal|unterwäsche|hut)n?|cloak|coat|jacket|vest|shirt|blouse|dress|skirt|trousers|corset|belt|boots|shoes|stockings|gloves?|tunic|armou?r|scarf|underwear|hat)"
    private val IC = RegexOption.IGNORE_CASE
    private val GONE = Regex("(?<!\\p{L})$PIECE(?!\\p{L})", IC)
    private val OFF = Regex("(?:zieh|zog|streif|schäl|leg|nehm|nimm|nahm|zerr|schlüpf|warf|wirf)\\p{L}*(?![^.]*(?<!\\p{L})(?:an|um)$)[^.]{0,60}(?<!\\p{L})(?:aus|ab|über den kopf|von (?:den|deinen|meinen|ihren|seinen) schultern)(?!\\p{L})|ausgezogen|abgestreift|abgelegt|(?:land|fäll|fiel|gleit|glitt|flieg|flog|rutsch)\\p{L}*[^.]{0,30}(?:boden|dielen|teppich|stuhl|ecke|lehne)|(?:take|took|pull|slip|peel|shrug|kick)\\w*[^.]{0,40}(?<!\\w)off(?!\\w)|(?:fall|fell|drop|land|slide)\\w*[^.]{0,30}(?:floor|chair|corner)", IC)
    private val ON = Regex("(?:zieh|zog|streif)\\p{L}*[^.]{0,60}(?<!\\p{L})(?:an|über)(?!\\p{L})(?! den kopf)|schlüpf\\p{L}*[^.]{0,20}in |setz\\p{L}*[^.]{0,40}(?<!\\p{L})auf(?!\\p{L})|angezogen|(?:put|pull|slip)\\w*[^.]{0,40}(?<!\\w)(?:back )?on(?!\\w)", IC)
    /** Wished, asked, refused, long ago: nothing of that has happened. */
    private val ONLY = Regex("(?<!\\p{L})(?:nicht|nie|noch|will|willst|möchte\\p{L}*|würde\\p{L}*|soll\\p{L}*|könnte\\p{L}*|darf\\p{L}*|kein\\p{L}*|wenn|fast|beinahe|gestern|damals|früher|stell\\p{L}* (?:dir|mir) vor|not|never|don't|would|want\\p{L}*|should|could|may|if|almost|yesterday|imagine)(?!\\p{L})", IC)
    private val DARK = Regex("(?:lösch|bl[aä]s|blies|pust|mach)\\p{L}*[^.]{0,30}(?:licht|kerzen?|lampe)[^.]{0,12}|(?:kerzen?|lampe|licht) (?:geht|erlischt|erlosch|ging)[^.]{0,8}(?:aus)?|(?:blow|blew|put|turn|snuff)\\w*[^.]{0,24}(?:light|candles?|lamp)[^.]{0,10}out|(?:light|candle|lamp) (?:goes|went) out", IC)
    private val LIGHT = Regex("(?:zünd|mach)\\p{L}*[^.]{0,30}(?:licht|kerzen?|lampe)[^.]{0,10}(?<!\\p{L})an(?!\\p{L})|(?:light|lit|turn)\\w*[^.]{0,20}(?:candle|lamp|light on)", IC)
    private val MINE = Regex("(?<!\\p{L})(?:mein\\p{L}*|mir|mich|my|me)(?!\\p{L})", IC); private val YOURS = Regex("(?<!\\p{L})(?:dein\\p{L}*|dir|dich|du|your|you)(?!\\p{L})", IC); private val THEIRS = Regex("(?<!\\p{L})(?:ihr\\p{L}*|sein\\p{L}{0,2}|sich|her|his|their)(?!\\p{L})", IC)

    private val WHOSE = Regex("(?<!\\p{L})(?:mein\\p{L}*|mir|mich|my|me|dein\\p{L}*|dir|dich|du|your|you|ihr\\p{L}*|sein\\p{L}{0,2}|sich|her|his|their)(?!\\p{L})", IC)
    private val APART = Regex("(?:,|\\s+und|\\s+and)\\s+(?!(?:\\p{L}+ )?$PIECE(?!\\p{L}))", IC)

    class State(val hers: List<String>, val yours: List<String>, val dark: Boolean) { val nothing get() = hers.isEmpty() && yours.isEmpty() && !dark }

    /** The line that takes it back, for the text field: written so that [read] understands it. */
    fun again(piece: String, mine: Boolean): String { val p = piece.lowercase(); val a = if (Regex("(?:mantel|umhang|rock|gürtel|schal|hut|panzer)$").containsMatchIn(p)) "en" else if (Regex("(?:hemd|kleid|mieder|korsett|gewand)$").containsMatchIn(p)) "" else "e"; val verb = if (p.endsWith("hut")) "setze" to "auf" else "ziehe" to "an"
        return if (mine) tr("*Ich ${verb.first} mein$a $piece wieder ${verb.second}.*", "*I put my $p back on.*") else tr("*Ich ${verb.first} dir dein$a $piece wieder ${verb.second}.*", "*I put your $p back on you.*") }
    fun lit() = tr("*Ich zünde eine Kerze an.*", "*I light a candle.*")

    /** [turns]: this evening only. */
    fun read(turns: List<ChatMessage>): State { val hers = LinkedHashMap<String, String>(); val yours = LinkedHashMap<String, String>(); var dark = false
        for (m in turns.filter { it.role != "image" }.takeLast(24)) for (s in m.text.split(Regex("(?<=[.!?…*;\\n])"))) { if (s.trimEnd().endsWith("?") || ONLY.containsMatchIn(s)) continue
            if (LIGHT.containsMatchIn(s)) dark = false else if (DARK.containsMatchIn(s) && !Regex("(?:mach|turn)\\p{L}*", IC).containsMatchIn(s)) dark = true else if (Regex("mach\\p{L}*[^.]{0,30}(?:licht|kerzen?|lampe)[^.]{0,6} aus|turn\\w* (?:out the (?:light|lamp)|the (?:light|lamp) out)", IC).containsMatchIn(s)) dark = true
            // One thing at a time: "streift den Mantel ab und lehnt die Stirn an deine" is two, "Stiefel und Strümpfe aus" is one.
            for (part in s.split(APART)) { val off = OFF.containsMatchIn(part); if (!off && !ON.containsMatchIn(part)) continue
                for (g in GONE.findAll(part)) { val own = m.role == "user"
                    // Whose it is says the nearest word before it; with nothing there it is their own, unless "du" does it.
                    val near = WHOSE.findAll(part.substring(0, g.range.first)).lastOrNull()?.value ?: WHOSE.find(part.substring(g.range.last + 1))?.value.orEmpty()
                    val players = when { MINE.matches(near) -> own; YOURS.matches(near) -> !own; THEIRS.matches(near) -> false; else -> own }
                    val pile = if (players) yours else hers; val w = g.value.lowercase(); if (off) pile[w] = g.value.replaceFirstChar { it.uppercase() } else pile.remove(w) } } }
        return State(hers.values.toList().takeLast(6), yours.values.toList().takeLast(6), dark) }

    fun note(turns: List<ChatMessage>, name: String): String { val s = read(turns); val l = listOfNotNull(if (s.hers.isEmpty()) null else "$name trägt nicht mehr: ${s.hers.joinToString()}", if (s.yours.isEmpty()) null else "der Spieler trägt nicht mehr: ${s.yours.joinToString()}", if (s.dark) "das Licht ist aus, man sieht nur Umrisse" else null)
        return if (l.isEmpty()) "" else "SCHON GESCHEHEN: ${l.joinToString("; ")}. Das bleibt so, bis es jemand ändert, und wird nicht noch einmal erzählt. " }

    private val MORE = Regex("(?:hör\\w*|höre) (?:bitte |jetzt |bloß )?nicht auf|(?:küss|streichl?|mach)\\w* (?:dich |mich |ihn |sie |bitte |einfach )*(?:weiter|noch ?mal)|will (?:noch )?(?:viel )?mehr|noch nicht (?:einschlafen|schlafen|fertig|genug|vorbei|zu ende)|nicht genug|(?:^|[\\s*\"„])(?:mehr|weiter|noch ?mal)(?=\\s*[.!…*\"“]|$)|don't stop|do not stop|keep going|kiss\\w* (?:you |her |him )?again|want more|not (?:done|enough|over) yet|(?:^|[\\s*\"])(?:more|again)(?=\\s*[.!…*\"]|$)", IC)
    /** Said "more": how many answers ago, or null. It counts for a while and not for one answer. */
    fun more(turns: List<ChatMessage>): Int? { val i = turns.indexOfLast { it.role == "user" && MORE.containsMatchIn(it.text) && !Regex("(?:nicht|nichts|kein\\p{L}*|nie|not|no) (?:mehr|weiter|more)", IC).containsMatchIn(it.text) }; return if (i < 0) null else turns.drop(i).count { it.role == "assistant" } }
}
