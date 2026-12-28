package app.velthar.game

import app.velthar.data.*

/** Somebody you lost can be brought back: an adventure to the other side, and on its last page they breathe again, at a price. */
object Beyond {
    /** Written on the story, so that its last page knows whom it is about. */
    fun tag(charId: String) = "rückkehr:$charId"
    fun soughtIn(s: Story): String? = s.tags.firstOrNull { it.startsWith("rückkehr:") }?.substringAfter(':')
    fun running(p: Profile, charId: String): Story? = p.stories.lastOrNull { it.ending == null && tag(charId) in it.tags }

    private data class Way(val de: Pair<String, String>, val en: Pair<String, String>)
    private val WAYS = listOf(
        Way("Der Fährmann schuldet dir was" to "Seit %s fort ist, legt jede Nacht ein leeres Boot an, wo kein Wasser ist. Heute sitzt jemand darin und hält dir ein Ruder hin. „Einer rüber, zwei zurück. Das geht. Es ist nur noch nie jemand geblieben, um den Preis zu hören.“ Bis zum Morgengrauen liegt das Boot da.",
            "The Ferryman Owes You One" to "Since %s has been gone, an empty boat lands every night where there is no water. Tonight somebody sits in it and holds an oar out to you. \"One across, two back. It can be done. Only nobody ever stayed to hear the price.\" The boat waits until dawn."),
        Way("Post von drüben" to "Unter deiner Tür liegt ein Brief in der Handschrift von %s, die Tinte noch feucht. Drei Zeilen: Man hat sich vertan. Es war nicht an der Zeit. Komm, bevor sie es merken. Auf der Rückseite steht eine Adresse in einer Straße, die es gestern noch nicht gab.",
            "Mail from Over There" to "A letter lies under your door in the hand of %s, the ink still wet. Three lines: They made a mistake. It wasn't time. Come before they notice. On the back is an address in a street that wasn't there yesterday."),
        Way("Die Halle der Kerzen" to "Für jeden Menschen brennt irgendwo eine Kerze. Die von %s ist nicht heruntergebrannt, jemand hat sie ausgepustet. Das behauptet jedenfalls die Frau mit dem Ruß an den Fingern, und sie weiß, wo die Halle liegt. Der Docht glimmt noch. Eine Nacht lang, vielleicht.",
            "The Hall of Candles" to "Somewhere a candle burns for everyone. The one for %s did not burn down, somebody blew it out. So says the woman with soot on her fingers, and she knows where the hall is. The wick still glows. For one night, perhaps."),
        Way("Der Markt der Verlorenen" to "Einmal im Jahr handeln die Toten. Zwischen zwei Glockenschlägen öffnet ein Markt, auf dem man nicht mit Münzen zahlt, und an einem der Stände wurde heute %s gesehen: lebhaft im Streit mit dem Händler, über den eigenen Preis. Der erste Schlag ist gerade verklungen.",
            "The Market of the Lost" to "Once a year the dead go trading. Between two strokes of the bell a market opens where nobody pays in coin, and at one of its stalls %s was seen today: arguing with the dealer, loudly, about their own price. The first stroke has just died away."),
    )

    /** [guide]: who comes along. What the lost one was to you is told to the narrator, so that they can be found by it. */
    fun story(c: Character, guide: Character?, worldId: String, taken: Collection<String>): Story { val way = WAYS[Math.floorMod(c.id.hashCode(), WAYS.size)]; val (name, hook) = if (Lang.en) way.en else way.de; val who = c.name.callName()
        var t = name; while (t in taken) t = Endings.nextTitle(t)
        return Story(title = t, worldId = worldId, genre = tr("Reise ins Jenseits", "Journey beyond"), companionIds = listOfNotNull(guide?.id), tags = listOf(tag(c.id)),
            hook = hook.format(who) + "\nFÜR DEN ERZÄHLER: ${c.name} ist tot (${c.tagline.take(160)}). Der Spieler will ${c.name} zurückholen. In Akt I und II ist ${c.name} nur in Spuren da: eine Stimme, ein Ding, das ${c.name} gehörte, jemand, der ${c.name} drüben getroffen hat. In Akt III stehen sie sich gegenüber. Die Rückkehr selbst gelingt erst auf der letzten Seite; bis dahin fehlt immer noch etwas." +
                c.memories.takeLast(3).takeIf { it.isNotEmpty() }?.joinToString(" | ", " Was die beiden verbindet, kann Türen öffnen: ") { it.take(160) }.orEmpty()) }

    /** For the last page. */
    fun ending(c: Character) = "\nRÜCKKEHR: ${c.name} (${c.tagline.take(120)}) kehrt auf dieser letzten Seite ins Leben zurück, weil der Spieler es geschafft hat. Zeig den ersten Atemzug und das erste Wort. Es hat einen Preis, der aus dem Erlebten folgt: etwas Kleines, Spürbares fehlt jetzt oder ist anders, bei ${c.name} oder beim Spieler. Nimm ${c.name} auch in memories auf: was bleibt von drüben, was weiß ${c.name} noch vom Rückweg."
    fun back(c: Character, story: Story, end: Ending, kept: String): Character = c.copy(dead = false, scene = "",
        memories = c.memories + (tr("War tot. Der Spieler kam in »${story.title}« bis auf die andere Seite und hat mich zurückgeholt (${end.title}). ", "Was dead. In \"${story.title}\" the player came all the way to the other side and brought me back (${end.title}). ") + kept).trim(),
        milestones = c.milestones + tr("Von den Toten zurückgeholt", "Brought back from the dead"), affection = maxOf(c.affection, minOf(100, c.affection + 15)),
        nextNudge = tr("Ich wache immer noch auf und zähle nach, ob ich atme. Du hast mir nie gesagt, was dich das gekostet hat.", "I still wake up and count whether I'm breathing. You never told me what it cost you."))
}
