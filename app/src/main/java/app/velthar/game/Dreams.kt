package app.velthar.game

import app.velthar.data.*

/** Late at night you can follow somebody into their dream: a short, strange adventure made of what the two of you share. Nothing in it is real, except what they remember. */
object Dreams {
    fun tag(charId: String) = "traum:$charId"
    fun dreamer(s: Story): String? = s.tags.firstOrNull { it.startsWith("traum:") }?.substringAfter(':')
    fun isDream(s: Story) = dreamer(s) != null
    /** Moves before one can wake up, and affection from which on somebody lets you in. */
    const val LEAST = 4; const val CLOSE = 20; private const val ONCE = 14 * 3_600_000L
    /** For pictures and tests: the hour it is. */
    internal var hourAtOnce: Int? = null
    fun hour() = hourAtOnce ?: java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    private val SLEEPY = Regex("gute nacht|gut nacht|schlaf|müde|träum|traum|ins bett|gähn|good ?night|sleep|tired|dream|to bed|yawn", RegexOption.IGNORE_CASE)
    fun running(p: Profile, charId: String): Story? = p.stories.lastOrNull { it.ending == null && tag(charId) in it.tags }
    fun may(c: Character, p: Profile, now: Long = System.currentTimeMillis(), hour: Int = hour()) = !c.dead && !c.isPlayer && c.affection >= CLOSE && (hour >= 20 || hour < 5) &&
        p.stories.none { tag(c.id) in it.tags && (it.ending == null || now - (it.messages.firstOrNull()?.time ?: it.lastPlayed) < ONCE) }
    /** The chat offers it when somebody says good night, and in the small hours by itself. */
    fun calls(m: List<ChatMessage>, hour: Int = hour()): Boolean { val said = m.filter { it.role != "image" && it.text.isNotBlank() }; return said.lastOrNull()?.role == "assistant" && (hour >= 23 || hour < 5 || said.takeLast(4).any { SLEEPY.containsMatchIn(it.text) }) }

    private class Way(val de: List<String>, val en: List<String>)   // title, place, hook
    private val WAYS = listOf(
        Way(listOf("Die Bibliothek ohne Dach", "Bibliothek ohne Dach", "Es schneit Buchstaben. Die Regale reichen bis in die Wolken, und in jedem Buch steht nur ein einziger Satz. %s sucht hier seit Stunden etwas und weiß nicht mehr, was. Alle Bücher sind leihweise. Man zahlt mit Erinnerungen, und das Licht geht aus."),
            listOf("The Library Without a Roof", "Library without a roof", "It is snowing letters. The shelves reach into the clouds, and every book holds a single sentence. %s has been looking for something here for hours and no longer knows what. All the books are on loan. You pay in memories, and the light is going out.")),
        Way(listOf("Der Markt unter Wasser", "Marktplatz unter Wasser", "Niemand hier hält die Luft an, und niemand findet das seltsam. Fische tragen Einkaufskörbe. An einem Stand verkauft jemand mit dem Gesicht von %s Dinge, die %s einmal verloren hat, und das Wasser sinkt. Wenn es weg ist, wird es hier Morgen."),
            listOf("The Market Under Water", "Market square under water", "Nobody here holds their breath, and nobody finds that odd. Fish carry shopping baskets. At one stall somebody with the face of %s sells things that %s once lost, and the water is sinking. When it is gone, it will be morning here.")),
        Way(listOf("Die Tür im Garten", "Garten der verlorenen Dinge", "Aus den Beeten wachsen Schlüssel, Handschuhe und halbe Sätze. Mitten im Garten steht eine Tür ohne Haus. Dahinter klopft jemand, höflich und immer lauter. %s behauptet, die Tür noch nie gesehen zu haben, und hält die Klinke fest."),
            listOf("The Door in the Garden", "Garden of lost things", "Keys, gloves and half sentences grow in the beds. In the middle of the garden stands a door without a house. Behind it somebody knocks, politely and louder every time. %s claims never to have seen the door, and is holding on to the handle.")),
        Way(listOf("Eine Taverne zu viel", "Taverne, in der alle flüstern", "Jeder Gast in dieser Taverne ist %s, in jedem Alter. Eine davon ist nicht echt, und sie zahlt die Runde. Der Wirt hat kein Gesicht, aber gute Manieren. Er sagt, die Rechnung kommt, sobald jemand aufwacht."),
            listOf("One Tavern Too Many", "Tavern where everyone whispers", "Every guest in this tavern is %s, at every age. One of them is not real, and that one is buying the round. The landlord has no face, but good manners. He says the bill comes as soon as somebody wakes up.")),
        Way(listOf("Die Brücke, die mitgeht", "Brücke ohne anderes Ufer", "Mit jedem Schritt wächst die Brücke um einen Schritt. Unten fließt der Himmel. %s ist schon lange unterwegs, zählt laut mit und hat Angst vor der letzten Zahl. Hinter euch räumt jemand das Geländer ab."),
            listOf("The Bridge That Walks Along", "Bridge without another shore", "With every step the bridge grows by one step. Below, the sky flows by. %s has been walking for a long time, counts out loud and is afraid of the last number. Behind you somebody is taking the railing down.")),
    )

    /** [now]: another night, another dream. */
    fun story(c: Character, worldId: String, taken: Collection<String>, now: Long = System.currentTimeMillis()): Story { val w = WAYS[Math.floorMod(c.id.hashCode() + (now / 86_400_000L).toInt(), WAYS.size)]; val (title, place, hook) = if (Lang.en) w.en else w.de; val who = c.name.callName()
        var t = title; while (t in taken) t = Endings.nextTitle(t)
        return Story(title = t, worldId = worldId, genre = tr("Traum", "Dream"), companionIds = listOf(c.id), tags = listOf(tag(c.id)), state = GameState(location = place, time = tr("Nacht, im Traum", "Night, in a dream"), weather = tr("Nebel", "Fog")),
            hook = hook.replace("%s", who) + "\nFÜR DEN ERZÄHLER: Das ist ein Traum von ${c.name}. Der Spieler ist hineingeraten und weiß, dass es ein Traum ist; ${c.name} merkt es erst nach und nach." +
                (c.moments.takeLast(2).map { it.replace("\n", " ").take(160) } + c.memories.takeLast(3).map { it.replace("\n", " ").take(160) }).takeIf { it.isNotEmpty() }?.joinToString(" | ", " Woraus der Traum gemacht ist (verzerrt, vertauscht, an falscher Stelle, nie nacherzählt): ").orEmpty()) }

    /** For the narrator, every turn. [turns]: how many moves were made before this one. */
    fun note(s: Story, pet: Boolean = false): String { if (!isDream(s) || s.ending != null) return ""; val n = Endings.turns(s)
        return " | TRAUM: Hier gilt Traumlogik. Orte gehen ineinander über, Dinge sind zugleich etwas anderes, Unmögliches wird beiläufig erzählt; aber jede Szene hat EIN klares Bild und etwas, das man tun kann. Statt Gefahr für Leib und Leben: etwas entgleitet, verwandelt sich, geht verloren. Niemand stirbt." +
            " Was die träumende Figur beschwert, zeigt sich nur als Bild oder Gegenstand, nie als Erklärung." + (if (pet) " Das Tier spricht sonst nie; in seinem Traum ausnahmsweise doch, knapp und in Tierlogik, und niemand wundert sich." else "") +
            " Nichts von hier ist nach dem Aufwachen noch da: Gib und nimm keine echten Gegenstände und kein Gold. " + when { n <= 1 -> "Der Traum beginnt: ein Bild, das nicht stimmt, und ein Wunsch."
                n <= 3 -> "Der Traum kippt: Etwas Vertrautes ist falsch, und die träumende Figur ahnt, dass sie träumt."
                else -> "Der Morgen drückt herein (Licht, ein Geräusch von draußen, eine Stimme). Führe zum Kern: die eine Sache, die im Traum gesagt oder getan werden muss, bevor er endet. Keine neuen Orte und Rätsel mehr." } }
    /** A dream is short: its acts turn after two moves each. */
    fun act(turns: Int, was: Int, said: Int) = maxOf(was, minOf(3, maxOf(said.coerceAtMost(was + 1), 1 + turns / 2)))
    /** For the last page. */
    fun ending(c: Character) = "\nAUFWACHEN: Das war ein Traum von ${c.name}. Löse auf dieser letzten Seite sein Bild ein und lass ihn enden: Beide wachen auf, jeder im eigenen Bett und weit voneinander; auf dieser Seite sehen und sprechen sie sich nach dem Aufwachen nicht mehr. Etwas sehr Kleines ist übrig geblieben, das man auch anders erklären könnte. Schreib in memories, woran sich ${c.name} am Morgen noch erinnert: ein Bild und ein Gefühl, unscharf, und die Frage, ob der Spieler wirklich dort war."
    fun nudge() = tr("Ich habe heute Nacht geträumt. Du warst da. Sag jetzt nicht, dass du das weißt.", "I had a dream last night. You were there. Don't tell me you know.")
}
