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
    private val ONLY = Regex("(?<!\\p{L})(?:nicht|nie|will|willst|möchte\\p{L}*|würde\\p{L}*|soll\\p{L}*|könnte\\p{L}*|darf\\p{L}*|kein\\p{L}*|wenn|fast|beinahe|gestern|damals|früher|stell\\p{L}* (?:dir|mir) vor|not|never|don't|would|want\\p{L}*|should|could|may|if|almost|yesterday|imagine)(?!\\p{L})", IC)
    private val DARK = Regex("(?:lösch|bl[aä]s|blies|pust|mach)\\p{L}*[^.]{0,30}(?:licht|kerzen?|lampe)[^.]{0,12}|(?:kerzen?|lampe|licht) (?:geht|erlischt|erlosch|ging)[^.]{0,8}(?:aus)?|(?:blow|blew|put|turn|snuff)\\w*[^.]{0,24}(?:light|candles?|lamp)[^.]{0,10}out|(?:light|candle|lamp) (?:goes|went) out", IC)
    private val LIGHT = Regex("(?:zünd|mach)\\p{L}*[^.]{0,30}(?:licht|kerzen?|lampe)[^.]{0,10}(?<!\\p{L})an(?!\\p{L})|(?:light|lit|turn)\\w*[^.]{0,20}(?:candle|lamp|light on)", IC)
    private val MINE = Regex("(?<!\\p{L})(?:mein\\p{L}*|mir|mich|my|me)(?!\\p{L})", IC); private val YOURS = Regex("(?<!\\p{L})(?:dein\\p{L}*|dir|dich|du|your|you)(?!\\p{L})", IC); private val THEIRS = Regex("(?<!\\p{L})(?:ihr\\p{L}*|sein\\p{L}{0,2}|sich|her|his|their)(?!\\p{L})", IC)

    private val WHOSE = Regex("(?<!\\p{L})(?:mein\\p{L}*|mir|mich|my|me|dein\\p{L}*|dir|dich|du|your|you|ihr\\p{L}*|sein\\p{L}{0,2}|sich|her|his|their)(?!\\p{L})", IC)
    private val APART = Regex("(?:,|\\s+und|\\s+and)\\s+(?!(?:\\p{L}+ )?$PIECE(?!\\p{L}))", IC)

    class State(val hers: List<String>, val yours: List<String>, val dark: Boolean) { val nothing get() = hers.isEmpty() && yours.isEmpty() && !dark }

    /** The line that takes it back, for the text field: written so that [read] understands it. */
    fun again(piece: String, mine: Boolean): String { val p = piece.lowercase(); val a = if (Regex("(?:mantel|umhang|rock|gürtel|schal|hut|panzer)$").containsMatchIn(p)) "en" else if (Regex("(?:hemd|kleid|mieder|korsett|gewand)$").containsMatchIn(p)) "" else "e"; val verb = if (p.endsWith("hut")) "setze" to "auf" else "ziehe" to "an"
        return if (mine) tr("*Ich ${verb.first} mein$a $piece wieder ${verb.second}.*", "*I put my $p back on.*") else tr("*Ich ${verb.first} dir dein$a $piece wieder ${verb.second}.*", "*I put your $p back on you.*") }
    /** The same in an adventure, where one tells instead of acting between asterisks. */
    fun again(piece: String, mine: Boolean, name: String): String = if (mine) again(piece, true).trim('*') else if (Lang.en) "I put $name's ${piece.lowercase()} back on." else again(piece, false).trim('*').replace("dir dein", name + " " + "ihr").replace(Regex("(?<= )ihr(en|e|)(?= )")) { when (it.groupValues[1]) { "en" -> "den"; "e" -> "die"; else -> "das" } }
    fun lit() = tr("*Ich zünde eine Kerze an.*", "*I light a candle.*")

    /** Asked of somebody is not done: "Zieh die Stiefel aus." Between asterisks the same words are what one does. */
    private val ASKED = Regex("^[\\s\\W]*(?:(?:bitte|komm|dann|na|und|please|come on|now)[\\s,]+)*(?:zieh|leg|nimm|streif|mach|lösch|puste?|blas|zünde?|setz|wirf|take|pull|put|turn|blow|kick|slip|drop|light|undress)(?!\\p{L})", IC)
    private val SPOKEN = Regex("„[^“”\"]*[“”\"]|“[^”]*”|»[^«]*«|\"[^\"\\n]*\"")
    /** In an adventure the evening is only as long as the two are close: boots that came off in the swamp are on again. */
    fun since(turns: List<ChatMessage>): List<ChatMessage> { val t = turns.filter { it.role != "image" }; var from = t.size; var miss = 0; for (i in t.indices.reversed()) { if (Embers.near(t[i].text)) { from = i; miss = 0 } else if (++miss > 3) break }
        return if (from == t.size) emptyList() else t.drop((from - 2).coerceAtLeast(0)) }

    /** The last while, and all of a scene that has gone on for longer: a coat that came off an hour ago is still on the floor. */
    fun whole(turns: List<ChatMessage>): List<ChatMessage> { val t = turns.filter { it.role != "image" }; return if (t.size <= 24) t else t.takeLast(since(t).size.coerceIn(24, 160)) }

    /** [turns]: this evening only. [who]: in an adventure the one it is about; there a narrator speaks, and others are around whose coats are none of our business. */
    fun read(turns: List<ChatMessage>, who: String = ""): State { val name = if (who.isEmpty()) null else Regex("(?<!\\p{L})${Regex.escape(who)}s?(?!\\p{L})", IC); var before = ""
        val hers = LinkedHashMap<String, String>(); val yours = LinkedHashMap<String, String>(); var dark = false
        for (m in whole(turns)) { var acting = false; val starred = '*' in m.text; for (s in SPOKEN.replace(m.text, " ").split(Regex("(?<=[.!?…*;\\n])"))) { val act = acting; if (s.endsWith("*")) acting = !acting; val last = before; before = s
            if (s.trimEnd().endsWith("?") || ONLY.containsMatchIn(s) || !act && ASKED.containsMatchIn(s) && (starred || m.role == "user")) continue
            if (LIGHT.containsMatchIn(s)) dark = false else if (DARK.containsMatchIn(s) && !Regex("(?:mach|turn)\\p{L}*", IC).containsMatchIn(s)) dark = true else if (Regex("mach\\p{L}*[^.]{0,30}(?:licht|kerzen?|lampe)[^.]{0,6} aus|turn\\w* (?:out the (?:light|lamp)|the (?:light|lamp) out)", IC).containsMatchIn(s)) dark = true
            // One thing at a time: "streift den Mantel ab und lehnt die Stirn an deine" is two, "Stiefel und Strümpfe aus" is one.
            for (part in s.split(APART)) { val off = OFF.containsMatchIn(part); if (!off && !ON.containsMatchIn(part)) continue
                for (g in GONE.findAll(part)) { val own = m.role == "user"
                    // Whose it is says the nearest word before it; with nothing there it is their own, unless "du" does it.
                    val front = part.substring(0, g.range.first); val word = WHOSE.findAll(front).lastOrNull(); val called = name?.findAll(front)?.lastOrNull()
                    val near = if (called != null && called.range.first > (word?.range?.first ?: -1)) "ihr" else word?.value ?: WHOSE.find(part.substring(g.range.last + 1))?.value.orEmpty()
                    if (name != null && !own && !YOURS.matches(near) && !name.containsMatchIn(s) && !(name.containsMatchIn(last) && THEIRS.matches(near) && !OTHER.containsMatchIn(s))) continue
                    val players = when { MINE.matches(near) -> own; YOURS.matches(near) -> !own; THEIRS.matches(near) -> false; else -> own }
                    val pile = if (players) yours else hers; val w = g.value.lowercase(); if (off) pile[w] = g.value.replaceFirstChar { it.uppercase() } else pile.remove(w) } } } }
        return State(hers.values.toList().takeLast(6), yours.values.toList().takeLast(6), dark) }

    private val OTHER = Regex("^\\W*(?:(?i:der|die|das|ein|eine|the|a|an) \\p{L}+|(?!(?:Sie|Er|She|He|Dann|Then|Langsam|Slowly|Ihr|Sein|Her|His)(?!\\p{L}))\\p{Lu}\\p{L}+ (?:zieht|streift|legt|nimmt|wirft|takes|pulls|slips))")
    fun note(turns: List<ChatMessage>, name: String, tale: Boolean = false): String { val s = read(turns, if (tale) name else ""); val l = listOfNotNull(if (s.hers.isEmpty()) null else "$name trägt nicht mehr: ${s.hers.joinToString()}", if (s.yours.isEmpty()) null else "der Spieler trägt nicht mehr: ${s.yours.joinToString()}", if (s.dark) "das Licht ist aus, man sieht nur Umrisse" else null)
        return if (l.isEmpty()) "" else "SCHON GESCHEHEN: ${l.joinToString("; ")}. Das bleibt so, bis es jemand ändert, und wird nicht noch einmal erzählt. " }

    private val MORE = Regex("(?:hör\\w*|höre) (?:bitte |jetzt |bloß )?nicht auf|(?:küss|streichl?|mach)\\w* (?:dich |mich |ihn |sie |bitte |einfach )*(?:weiter|noch ?mal)|will (?:noch )?(?:viel )?mehr|noch nicht (?:einschlafen|schlafen|fertig|genug|vorbei|zu ende)|nicht genug|(?:^|[\\s*\"„])(?:mehr|weiter|noch ?mal)(?=\\s*[.!…*\"“]|$)|don't stop|do not stop|keep going|kiss\\w* (?:you |her |him )?again|want more|not (?:done|enough|over) yet|(?:^|[\\s*\"])(?:more|again)(?=\\s*[.!…*\"]|$)", IC)
    /** The line for "not yet", written so that [more] understands it. */
    fun notYet(name: String? = null) = if (name == null) tr("*Ich halte dich fest.* Noch nicht genug.", "*I hold on to you.* Not enough yet.") else tr("Ich halte $name fest. Noch nicht genug.", "I hold on to $name. Not enough yet.")
    /** Said "more": how many answers ago, or null. It counts for a while and not for one answer. */
    fun more(turns: List<ChatMessage>): Int? { val i = turns.indexOfLast { it.role == "user" && MORE.containsMatchIn(it.text) && !Regex("(?:nicht|nichts|kein\\p{L}*|nie|not|no) (?:mehr|weiter|more)", IC).containsMatchIn(it.text) }; return if (i < 0) null else turns.drop(i).count { it.role == "assistant" } }
}
