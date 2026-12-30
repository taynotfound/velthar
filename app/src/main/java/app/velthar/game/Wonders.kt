package app.velthar.game

import app.velthar.data.Story

/**
 * What makes Velthar wide: peoples, customs and oddities that turn up in anyone's adventure, with or without the rulebook.
 * Now and then the narrator is offered one of them; each tale meets them in an order of its own and no tale sees the same one twice.
 */
object Wonders {
    /** Every so many pages, and not on the first ones, which belong to the premise. */
    const val EVERY = 5
    private val HOME = setOf("velthar", "carmesin", "liedmark")

    val PEOPLES = listOf(
        "die Mottlinge: handgroße Bibliothekare mit Staubflügeln, die Bücher durch Fressen lesen und jedes Wort auswendig können",
        "die Steinschläfer: Leute, die sich zum Schlafen in Findlinge verwandeln; wer sich auf den falschen Felsen setzt, muss sich entschuldigen",
        "die Dreistimmigen: ein Volk, in dem immer drei Körper eine Person sind und untereinander streiten",
        "die Salzbärte: Zwerge der Salzpaläste, deren Bart mit jeder gebrochenen Zusage ein Stück abbröckelt",
        "die Hagelhirten: Riesinnen der Mondfrostmark, die Wolken an Seilen auf die Weide führen",
        "die Zinnkinder: erwachsene, sehr kleine Automaten, die nach dem Tod ihrer Uhrmacher eine Gewerkschaft gegründet haben",
        "die Lachsmenschen: Flussleute, die einmal im Leben stromauf wandern und dabei allen begegnen, denen sie etwas schulden",
        "die Moorgelehrten: höfliche Tote aus dem Sumpf, die nur nachts Sprechstunde haben und Honorar in Wärme nehmen",
        "die Fuchsadvokaten: Füchse mit Zulassung, die jeden Vertrag anfechten, auch ihren eigenen",
        "die Glasläufer: durchsichtige Nomaden der Glasheiden, bei denen man sieht, was sie gegessen haben und wen sie lieben",
        "die Pilzchöre: ein einziges Wesen unter dem ganzen Wald, das sich für jedes Gespräch einen neuen Mund wachsen lässt",
        "die Krähenmütter: Vogelfrauen, die verlorene Dinge großziehen, als wären es Küken",
        "die Schwellenleute: sie können nur in Türen leben und vermieten Durchgänge",
        "die Aschetänzer: Feuergeister in Lehmkörpern, die bei Regen unleidlich und bei Kerzen eifersüchtig werden",
        "die Mäusegarde: daumengroße Ritter mit Nadeln, eigener Heraldik und sehr ernstem Ehrbegriff",
        "die Erbmasken: Masken, die ihre Träger wechseln und die Familiengeschichte besser kennen als die Familie",
        "die Wurzelbarone: uralte Baumwesen, die Grundsteuer auf Schatten erheben",
        "die Halbgestrigen: Leute, die immer einen Tag hinterherleben und auf Fragen von gestern antworten",
        "die Nebelfischer: blinde Seeleute, die Geräusche aus dem Nebel angeln und verkaufen",
        "die Borstenritter: aufrecht gehende Wildschweine mit Turnierordnung und zarten Manieren",
        "die Tintenfischnonnen: ein Orden im Schwarzen Binnenmeer, der acht Dinge zugleich vergibt",
        "die Leihgesichter: Gestaltwandler mit Pfandsystem, bei denen man das eigene Gesicht für eine Woche versetzen kann")
    val CUSTOMS = listOf(
        "Hier wird jedes Geschäft mit einer gemeinsamen Suppe besiegelt; wer nicht aufisst, hat nicht zugestimmt", "Die Zeit wird in Glockenschlägen vermietet, und Reiche haben längere Nachmittage",
        "Der Ort zählt seine Untergänge: Über dem Tor steht, der wievielte es war, und daneben ist noch Platz", "Tote behalten ein Jahr lang ihr Stimmrecht, ein Verwandter hebt für sie die Hand",
        "Eine Karawane reist hier nie zum Ziel, sondern immer nur weiter, und heiratet unterwegs", "An den Straßen stehen kleine Schreine für vergessene Wegegeister; wer etwas hinlegt, wird am Abend erwartet",
        "Drei Behörden sind für dasselbe zuständig, und jede hält die anderen für ein Gerücht", "Lügen ist erlaubt, wenn die Geschichte gut ist; das Publikum entscheidet mit Klopfen",
        "Rang erkennt man an der Zahl der Knoten im Gürtel, und Knoten kann man verlieren", "Zwei Reiche führen seit Generationen Krieg um ein Lied und halten für den Refrain Waffenruhe",
        "Magie wird hier wie Wasser verlegt: mit Leitungen, Rechnungen und undichten Stellen", "Wer am selben Feuer sitzt, darf einander bis zum Morgen nichts nachtragen",
        "Jede Zunft hat einen Heiligen, der noch lebt und dem das peinlich ist", "Schulden werden vererbt, aber auch Gefallen, und beides wird gehandelt")
    val ODDITIES = listOf(
        "ein Reiseteppich aus lebendem Moos, der nur bergab gute Laune hat", "ein Turm, der jede Nacht ein Stockwerk mehr hat und morgens so tut, als sei nichts", "ein Duell, das mit Beleidigungen beginnt und mit Kuchen endet",
        "ein Fluss, der in der Mitte aufhört und drei Meilen weiter fragt, wo man geblieben ist", "ein sehr kleiner Drache, der sich für einen sehr großen Hund hält", "eine Verschwörung von Leuten, die alle glauben, die einzigen Spitzel darin zu sein",
        "ein Bär im Mantel, den aus Höflichkeit niemand darauf anspricht", "ein Schwert, das erst über den Sinn der Sache reden möchte", "ein Raubzug, dessen Beute am Ende freiwillig mitkommt", "eine Glocke unter der Erde, die von unten geläutet wird",
        "ein Gott, der seine Stelle gekündigt hat und jetzt Töpfe verkauft", "ein Hut, in dem jemand wohnt", "Regen, der nach oben fällt, weil er etwas vergessen hat", "eine Landkarte, die rot wird, wenn man in die falsche Richtung geht", "eine Brücke, die sich morgens entscheidet, wohin sie führt", "ein Goblinhaufen mit einem großartigen Plan, dem das zweite Blatt fehlt")

    /** What this page is offered, if anything. */
    fun note(s: Story): String { if (s.worldId !in HOME || s.learn.isNotBlank() || s.coup != null || Dreams.isDream(s)) return ""
        val page = s.messages.count { it.role == "assistant" }; if (page < 3 || page % EVERY != 3) return ""
        val n = page / EVERY; val seed = Math.floorMod((Paths.root(s) + "wonder").hashCode(), 9973); fun <T> List<T>.at(i: Int) = this[Math.floorMod(seed + i * 5, size)]
        val (kind, what) = when (n % 3) { 0 -> "Volk" to PEOPLES.at(n / 3); 1 -> "Brauch" to CUSTOMS.at(n / 3); else -> "Seltsames" to ODDITIES.at(n / 3) }
        return " | WELTFUND ($kind, ein Angebot): $what. Nimm es nur, wenn die Szene es hergibt, dann als selbstverständlichen Teil der Welt mit einer Folge für die Handlung; ist die Szene gerade zärtlich, todernst oder zu Ende, lass es weg." }
}
