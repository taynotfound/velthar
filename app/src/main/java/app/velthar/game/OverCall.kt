package app.velthar.game

import app.velthar.data.*

/**
 * Closeness on a video call. In one room there are hands; here there is a voice, a picture and what somebody says they would do.
 * Everything that protects in [Embers] holds here as well.
 */
object OverCall {
    /** What only means something over a distance: in one room nobody says "if you were here". */
    private val LONGING = Regex("(?:wär(?:e|st|est)?|wünsch\\w*)[^.!?\\n]{0,30}(?<!\\p{L})(?:(?:bei|neben) (?:dir|mir)|(?:du|ich)[^.!?\\n]{0,12}(?:hier|da)(?!\\p{L}))|(?:wenn|sobald) (?:ich|du) (?:jetzt |gerade |endlich )?(?:bei (?:dir|mir)|hier|da) (?:wär|bin|bist)|was hast du (?:gerade |heute |noch |jetzt )*an(?=\\s*[?!.…]|$)|(?:näher|dichter) (?:an|vor) die kamera|flüster\\w* (?:mir|es|weiter)|deine stimme|sehn\\w* mich nach dir|wish (?:you were|I were|I was) (?:here|there|with you)|if (?:you were|I were|I was) (?:here|there|with you)|what are you wearing|closer to the camera|whisper (?:to me|it)|your voice|long(?:ing)? for you|(?:want|love|like) to (?:kiss|hold|touch) you", RegexOption.IGNORE_CASE)
    /** The first words, before anything needs tone and nakedness of its own: somebody only hoarse, or a voice in the next room. */
    private val NOT_THAT = Regex("deine stimme (?:ist|klingt|bricht|hört|kratzt|knackt)[^.!?\\n]{0,20}(?:weg|heiser|leise|krank|müde|komisch|ab(?!\\p{L}))|your voice (?:is|sounds|keeps) [^.!?\\n]{0,20}(?:hoarse|quiet|sick|tired|odd|breaking|cutting)", RegexOption.IGNORE_CASE)
    fun means(t: String) = Embers.near(t) || LONGING.containsMatchIn(t) && !NOT_THAT.containsMatchIn(t)

    /** What was said since they picked up. A kiss before that was in one room and is another matter. */
    private fun since(turns: List<ChatMessage>, began: Long) = turns.filter { it.role != "image" && it.time >= began }
    fun at(turns: List<ChatMessage>, began: Long, safeword: String = ""): Embers.At { val t = since(turns, began).takeLast(8)
        if (t.any { it.role == "user" && app.velthar.ai.Prompts.signal(it.text, safeword) == 3 }) return Embers.At.NONE
        val n = t.count { means(it.text) }; if (n == 0 || t.takeLast(4).none { means(it.text) } || t.none { it.role == "user" && means(it.text) }) return Embers.At.NONE
        return if (n >= 3 && t.last { it.role == "user" }.text.let(Embers::over)) Embers.At.AFTER else if (n >= 3) Embers.At.THERE else Embers.At.NEARING }
    /** [p]: already through [Grown.cast]. */
    private fun allowed(p: Profile, who: Character) = Grown.sensual(p) && who.affection >= 40 && who.kindOf != Kind.PET && who.kindOf != Kind.CREATURE
    fun warm(turns: List<ChatMessage>, p: Profile, who: Character, began: Long) = allowed(p, who) && at(turns, began, p.filters.safeword) != Embers.At.NONE

    /** One small thing the picture can show, and never the same twice running. */
    private val SEEN = listOf("das Bild näher heranholt, bis nur noch Augen und Mund zu sehen sind", "die Lampe ein Stück wegschiebt, sodass das Gesicht halb im Dunkeln liegt", "das Kinn auf den Arm legt und eine Weile nur hinschaut", "kurz aus dem Bild sieht, dann zurück, und leiser weiterredet",
        "sich hinlegt und das Bild neben sich ans Kissen lehnt", "den obersten Knopf öffnet und so tut, als wäre es wegen der Wärme", "mit dem Finger über den Rand des Bildes fährt", "das Lachen hinter der Hand versteckt")
    /** Given one phrase as an example, every answer began with it (measured 2026-12-30). */
    private val OPENS = listOf("Der erste Satz nennt den Ort, an dem es anfinge: die Tür, die Treppe, der Stuhl. ", "Es beginnt mitten im Gedanken, bei den Händen. ", "Es beginnt mit dem, was der Spieler zuletzt gesagt hat, und dreht es um. ", "Es beginnt mit etwas, das vorher noch aus dem Weg müsste. ")
    fun note(turns: List<ChatMessage>, p: Profile, who: Character, began: Long, alone: Boolean): String { if (!allowed(p, who)) return ""
        val said = turns.lastOrNull { it.role == "user" }?.text.orEmpty(); if (app.velthar.ai.Prompts.signal(said, p.filters.safeword) >= 2 || Backbone.low(said)) return ""
        val at = at(turns, began, p.filters.safeword); if (at == Embers.At.NONE) return ""
        val n = who.name.callName(); val turn = since(turns, began).count { it.role == "assistant" }; val seen = SEEN[Math.floorMod(turn * 3 + who.id.hashCode(), SEEN.size)]
        return " | NÄHE ÜBER DIE LEITUNG (nur unter Erwachsenen, die beide wollen; die Inhaltsregeln gelten): Ihr könnt euch nicht berühren, und genau das macht es spannend. " + (if (at == Embers.At.AFTER) "" else "Was $n tun würde, wird ERZÄHLT, laut und im Konjunktiv, nie so, als geschähe es. " + OPENS[Math.floorMod(turn, OPENS.size)] + "In dem Erzählten bleibt der Spieler frei: Er kommt von selbst näher und kann jederzeit einen Schritt zurück. ") + (if (at == Embers.At.AFTER) "" else "Dafür dürfen es bis zu fünf Sätze sein. ") +
            (if (alone) "" else "$n ist nicht allein: redet leiser, sucht sich eine stille Ecke oder sagt etwas Harmloses, das nur der Spieler versteht. ") +
            when (at) { Embers.At.NEARING -> "Noch ist es ein Spiel: $n antwortet zuerst ehrlich auf das Gesagte und verrät dann EINE bestimmte Sache, die $n jetzt gern täte, mit Ort und Kleinigkeit. "
                Embers.At.THERE -> "$n erzählt genau dort weiter, wo ihr gerade seid, ein Stück und nicht das Ganze, und fragt dann mit eigenen Worten, was der Spieler täte, oder bittet ihn um etwas Kleines. " + Embers.ink(p, n)
                else -> "Es wird ruhig. $n bleibt noch einen Augenblick in der Leitung, sagt etwas Einfaches und Warmes und lässt den Spieler gehen, wenn er gehen will. " } +
            (if (at == Embers.At.AFTER) "" else "Die eine Geste dieser Antwort, in *Sternchen* und mit eigenen Worten: dass $n $seen. ") + Shame.scene(who, turn) + (if (at != Embers.At.AFTER && turn % 3 == 2) "$n darf vorschlagen, dass ihr euch heute noch seht, statt nur davon zu reden. " else "") + "Was der Spieler gerade tut, trägt oder fühlt, bestimmt nur der Spieler." }

    private val HUNG_UP = Regex("(?:lege? auf|aufgelegt|hang up|hung up)(?!\\p{L})[^\\n]{0,120}(?:tür|\\bdoor)", RegexOption.IGNORE_CASE)
    /** At the door a minute later nobody asks what brings you here: they were just talking about it. */
    fun arrived(said: String, p: Profile, who: Character): String { if (!allowed(p, who) || !HUNG_UP.containsMatchIn(said)) return ""; val n = who.name.callName()
        return " | AN DER TÜR: Eben habt ihr noch telefoniert, jetzt steht der Spieler wirklich da. $n hat gehofft, dass er kommt, macht sofort auf und holt ihn aus der Kälte herein, auf die eigene Art, ob stolz, frech oder verlegen. Man sieht, was $n in der Zwischenzeit noch schnell getan hat (aufgeräumt, Feuer nachgelegt, sich umgezogen). Dann löst $n etwas ein, das eben am Telefon gesagt wurde, ein kleines Stück davon. " }

    fun coming() = tr("*Ich lege auf, nehme meinen Mantel und klopfe kurz darauf an deine Tür.* Nur reden war mir zu wenig.", "*I hang up, grab my coat and knock on your door a little later.* Talking was not enough for me.")
}
