package app.velthar.game

import app.velthar.data.tr
import kotlin.random.Random

/** A beginning for an adventure of one's own: a place, something that went wrong there, and a turn. Made on the phone, costs nothing. */
data class Idea(val title: String, val hook: String)

object Ideas {
    private val OLD get() = listOf(
        tr("Ein Gasthaus am Waldrand, spät am Abend.", "An inn at the edge of the woods, late in the evening."),
        tr("Der Hafen im Nebel, kurz vor Sonnenaufgang.", "The harbour in the fog, just before sunrise."),
        tr("Eine Bibliothek, die eigentlich schon geschlossen hat.", "A library that should have closed by now."),
        tr("Der Markt am Mittag, laut und voll.", "The market at noon, loud and crowded."),
        tr("Ein alter Friedhof, frischer Schnee, eine einzige Spur.", "An old graveyard, fresh snow, a single trail."),
        tr("Eine Burg, in der nur noch ein Fenster leuchtet.", "A castle where only one window is still lit."),
        tr("Eine Brücke über einer Schlucht, mitten im Gewitter.", "A bridge across a gorge, in the middle of a thunderstorm."),
        tr("Ein Theater, eine Stunde vor der Premiere.", "A theatre, one hour before opening night."),
        tr("Eine Höhle, aus der warmes Licht kommt.", "A cave with warm light coming out of it."),
        tr("Ein Lager im Wald, das Feuer brennt noch.", "A camp in the forest, the fire still burning."))
    private val CITY get() = listOf(
        tr("Eine Wohnung im vierten Stock, 23 Uhr, es klingelt.", "A flat on the fourth floor, 11 p.m., the doorbell rings."),
        tr("Der letzte Bus hält an einer Haltestelle, die es nicht gibt.", "The last bus stops on a street that isn't on any map."),
        tr("Ein kleiner Laden, der nur nachts geöffnet hat.", "A small shop that only opens at night."),
        tr("Ein Dach über der Stadt, unten blinkt alles.", "A roof above the city, everything glittering below."),
        tr("Der Park nach dem Regen, niemand sonst ist da.", "The park after the rain, nobody else around."),
        tr("Ein altes Kino, der Film läuft ohne Publikum.", "An old cinema, the film running with no audience."))
    private val ASH get() = listOf(
        tr("Ein Bunker, dessen Tür seit Jahren offen steht.", "A bunker whose door has stood open for years."),
        tr("Die Ruine eines Supermarkts, irgendwo läuft Musik.", "The ruins of a supermarket, music playing somewhere."),
        tr("Ein Lager am Rand der Straße, die Asche fällt leise.", "A camp by the roadside, the ash falling quietly."),
        tr("Eine Brücke, auf der jemand Zoll verlangt.", "A bridge where somebody demands a toll."))
    private val SHIP get() = listOf(
        tr("Der Gartenring der Morgenröte, die künstliche Sonne flackert.", "The garden ring of the Morning Glow, the artificial sun flickering."),
        tr("Die Brücke, Nachtschicht, eine Lampe leuchtet, die noch nie geleuchtet hat.", "The bridge, night shift, a light is on that has never been on before."),
        tr("Ein Gang tief im Schiff, der auf keinem Plan steht.", "A corridor deep in the ship that isn't on any plan."))
    private val SMALL get() = listOf(
        tr("Das Küchenregal der Riesen, hinter der Teekanne.", "The giants' kitchen shelf, behind the teapot."),
        tr("Der Garten der Riesen, das Gras so hoch wie ein Wald.", "The giants' garden, the grass as tall as a forest."),
        tr("Der Dachboden, zwischen Knöpfen und alten Briefen.", "The attic, between buttons and old letters."))

    private val TROUBLES get() = listOf(
        tr("Der Brief ohne Absender", "The Letter Without a Sender") to tr("Ein Brief mit deinem Namen liegt da, und er beschreibt genau, was gerade passiert.", "A letter with your name on it is waiting, and it describes exactly what is happening right now."),
        tr("Wer fehlt am Tisch?", "Who Is Missing at the Table?") to tr("Jemand ist verschwunden, aber alle behaupten, die Person habe es nie gegeben.", "Somebody has vanished, but everyone insists that person never existed."),
        tr("Der zweite Schlüssel", "The Second Key") to tr("Ein Fremder drückt dir einen Schlüssel in die Hand und läuft davon.", "A stranger presses a key into your hand and runs."),
        tr("Bis die Glocke schlägt", "Until the Bell Strikes") to tr("Bis zum nächsten Glockenschlag muss etwas gefunden werden, und niemand sagt laut, was es ist.", "Something has to be found before the bell strikes next, and nobody will say out loud what it is."),
        tr("Ein sehr höflicher Dieb", "A Very Polite Thief") to tr("Etwas Wertvolles wurde gestohlen, und der Dieb hat sich schriftlich entschuldigt.", "Something precious was stolen, and the thief left a written apology."),
        tr("Das Tier mit dem Ring", "The Creature With the Ring") to tr("Ein kleines Tier sitzt mitten im Weg und trägt einen Ring im Maul, den jemand hier sofort wiedererkennt.", "A small creature sits in the middle of the way with a ring in its mouth, and somebody here recognises it at once."),
        tr("Die Wette", "The Wager") to tr("Du hast gestern eine Wette abgeschlossen. Heute weiß jeder davon, nur du nicht mehr, worum es ging.", "You made a wager yesterday. Today everyone knows about it, except you can't remember what it was about."),
        tr("Falscher Name, richtiges Gesicht", "Wrong Name, Right Face") to tr("Alle halten dich für jemand anderen, und dieser Jemand wird dringend erwartet.", "Everyone takes you for somebody else, and that somebody is urgently expected."),
        tr("Was unter dem Boden singt", "What Sings Beneath the Floor") to tr("Unter dem Boden singt etwas. Jede Nacht ein wenig näher.", "Something is singing beneath the floor. A little closer every night."),
        tr("Das letzte Fest", "The Last Feast") to tr("Heute wird gefeiert, doch einer der Gäste will nicht, dass der Abend endet.", "There is a celebration tonight, but one of the guests does not want the evening to end."),
        tr("Die Karte, die sich ändert", "The Map That Changes") to tr("Eine Karte zeigt einen Ort, der gestern noch nicht darauf war.", "A map shows a place that wasn't on it yesterday."),
        tr("Zwei Wahrheiten", "Two Truths") to tr("Zwei Menschen erzählen dir dieselbe Nacht, und beide lügen an einer anderen Stelle.", "Two people tell you about the same night, and each of them lies about a different part."))
    private val TURNS get() = listOf(
        tr("Jemand, dem du vertraust, weiß mehr, als er sagt.", "Someone you trust knows more than they say."),
        tr("Und draußen zählt jemand leise mit.", "And outside, somebody is quietly counting along."),
        tr("Eine alte Bekannte sitzt schon da und hat auf dich gewartet.", "An old acquaintance is already sitting there, waiting for you."),
        tr("Es gibt eine Belohnung, die viel zu hoch ist.", "There is a reward, and it is far too high."),
        tr("Nur ein Kind scheint keine Angst zu haben.", "Only a child doesn't seem to be afraid."),
        tr("Der einzige Zeuge hat Fell und schlechte Laune.", "The only witness has fur and a bad temper."),
        tr("Du merkst: Das hier passiert nicht zum ersten Mal.", "You realise this isn't the first time this has happened."),
        tr("Wer dir hilft, will danach einen Gefallen.", "Whoever helps you will want a favour afterwards."))

    private fun places(world: String) = when (world) { "halvern", "neonia" -> CITY; "aschezeit" -> ASH; "sternfahrt" -> SHIP; "winzig" -> SMALL; else -> OLD }

    /** A new one for [world], never with the same title twice in a row. */
    fun roll(world: String, r: Random = Random, not: String = ""): Idea {
        val (title, trouble) = TROUBLES.filter { it.first != not }.random(r)
        return Idea(title, listOf(places(world).random(r), trouble, TURNS.random(r)).joinToString(" ")) }

    /** Whether the phone wrote this, not the player: what the player wrote is never thrown away by the dice. */
    fun ours(hook: String): Boolean { if (hook.isBlank()) return true
        val a = listOf(OLD, CITY, ASH, SHIP, SMALL).flatten().firstOrNull { hook.startsWith(it) } ?: return false
        return TROUBLES.any { (_, t) -> TURNS.any { hook == "$a $t $it" } } }

    /** A name for a story nobody named: its first words. */
    fun titleFor(hook: String): String { val s = hook.trim().split(Regex("[.!?\n]")).first().trim(); if (s.isEmpty()) return tr("Ohne Titel", "Untitled")
        return if (s.length <= 36) s else s.take(36).substringBeforeLast(' ').trimEnd(',', ';', ':') + " …" }
}
