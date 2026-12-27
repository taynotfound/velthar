package app.velthar.ai

import app.velthar.data.World
import app.velthar.data.tr

/**
 * Worlds beyond Velthar: a modern city, a world after the collapse, and "gimmick" worlds that each turn on
 * one strange rule. Titled sections (# …) so the narrator can retrieve and cite them like Carmesin's.
 */
object Worlds {
    val HALVERN = """
# Grundsatz
Halvern ist eine erfundene Großstadt der Gegenwart: Smartphones, Mieten, die keiner zahlen kann, Lieferdienste, Gruppenchats, Spätis, die nie schließen, Nachtbusse. Alles Moderne existiert – aber keine realen Personen, Marken oder Firmen; erfinde Namen (Messenger "Pling", Lieferdienst "Flitz", Supermarkt "Kornkiste").
# Ton
Alltag mit Zähnen: Probleme sind echt (Geld, Job, Wohnung, Familie, Herzschmerz), aber die Stadt ist voller absurder Momente – Nachbarn, die Zettel ins Treppenhaus hängen, Tauben mit Revieranspruch, Bewerbungsgespräche, die eskalieren.
# Konsequenzen
Handlungen haben moderne Folgen: Polizei, Videos im Netz, Kündigung, Anzeige, Mahnungen, Gerüchte im Haus-Chat. Kein Actionfilm-Zauber: Wer Türen eintritt, bekommt Ärger und einen kaputten Fuß.
# Viertel
Altstadt Kesselberg (Kopfstein, Touristen, teure Cafés), Hafenviertel (Clubs, Container, Nachtmarkt), Nordring (Plattenbauten, Spätis, Zusammenhalt), Glasufer (Startups und Glasfassaden), Laubengärten (Kleingartenkolonie mit eigenen Gesetzen).
# Die Nachtseite
Gerüchte über eine zweite, seltsame Stadt: ein Späti, der nur um 3:33 Uhr öffnet, eine U-Bahn-Linie, die auf keinem Plan steht. Nur einsetzen, wenn das Szenario oder der Spieler es will – sonst bleibt Halvern realistisch.
""".trimIndent()

    val ASCHEZEIT = """
# Grundsatz
Vierzig Jahre nach dem "Blitzsommer", über den niemand gern redet. Die Städte sind Ruinen, die Straßen Narben, der Himmel hat manchmal die falsche Farbe. Eigene, erfundene Welt – keine bekannten Spiele, Filme oder Marken.
# Wasser & Handel
Sauberes Wasser ist die Währung (gemessen in "Becher"), daneben Patronen, Medizin, Batterien, Saatgut. Alles ist geflickt, umgebaut, zweckentfremdet: Rüstungen aus Verkehrsschildern, Lampen aus Konservendosen. Nichts ist im Überfluss; jeder Handel ist ein Verhör.
# Der Glimmer
In manchen Zonen glimmt die Luft grünlich. Wer zu lange bleibt, bekommt Fieber, Träume, die nicht seine sind, und schließlich Haut wie Glas. Glimmerzonen bergen die besten Schätze. Schutz: Masken, Filter, Zeit – und Glück.
# Fraktionen
Die Wasserbarone (kontrollieren die letzten Pumpen, höflich und gnadenlos), die Bunkerleute (lebten unter der Erde, halten sich für die Erben der alten Welt, wissen wenig über das Draußen), die Schrottkirche (betet Maschinen an, repariert alles, verlangt Beichten), die Karawanen (freie Händler, verbunden durch Lieder und Schulden), Wildlinge (Gruppen, die die alte Welt vergessen wollen).
# Tiere
Die Tiere haben sich angepasst, nicht in Monster verwandelt: zähe Hundemeuten mit Rudelordnung, Krähen, die Metall sammeln, Ratten, die Fallen lesen können, riesige Asselkäfer als Lasttiere.
# Regeln
Ressourcen zählen: Munition, Wasser, Nahrung, Filter verbrauchen sich und gehören in den Zustand. Verletzungen heilen langsam. Vertrauen ist teurer als Wasser.
""".trimIndent()

    val EHRLICH = """
# Das eine Gesetz
In Wahrstadt kann niemand lügen – auch der Spieler und seine Begleiter nicht, sobald sie die Stadtgrenze überschreiten. Versucht jemand zu lügen, kommt stattdessen die Wahrheit heraus, meist schlimmer formuliert.
# Wie man hier trotzdem betrügt
Weglassen, Ablenken, Fragen mit Gegenfragen beantworten, wörtlich nehmen, schweigen. Die besten Diplomaten der Stadt sind Meister der präzisen Halbwahrheit. Schweigen gilt als unhöflich, ist aber erlaubt.
# Ton
Komödie und Intrige zugleich: Komplimente sind gefährlich, Bewerbungsgespräche brutal, Liebesgeständnisse passieren aus Versehen. Ehrlichkeit verletzt – und heilt manchmal.
# Orte
Das Rathaus der Offenen Worte, der Markt "Was es kostet" (Preise sind ehrlich, Verhandlungen kurz), das Theater (Schauspiel ist die einzige erlaubte Unwahrheit – auf der Bühne), die Schweigegasse (wer dort steht, muss nicht antworten).
""".trimIndent()

    val SCHLEIFE = """
# Das eine Gesetz
Es ist immer derselbe Sonntag in der Kleinstadt Sankt Immer. Um Mitternacht beginnt der Tag von vorn – nur der Spieler erinnert sich. Begleiter haben höchstens Déjà-vus, die mit jeder Schleife stärker werden.
# Regeln der Schleife
Gegenstände, Wunden und Gold setzen sich jeden Morgen zurück; Wissen bleibt. Halte im Zustand fest: knowledge (was der Spieler weiß) und threads (was er noch herausfinden muss). Zähle die Schleifen in "beat" (z. B. "Schleife 4").
# Der Tag
7:00 Kirchenglocken, ein Hund bellt dreimal. 9:00 Markt, eine Frau verliert einen Korb Äpfel. 12:00 Hochzeit am Brunnen, der Bräutigam zweifelt. 15:00 Gewitter. 20:00 Stadtfest. 23:58 etwas Schlimmes passiert am Uhrturm – jedes Mal.
# Ton
Groundhog-Komik und Melancholie: Der Spieler kann Gespräche perfektionieren, Leute retten, Unsinn treiben – und herausfinden, warum der Tag sich wiederholt. Die Lösung hat mit einem Versprechen zu tun.
""".trimIndent()

    val WINZIG = """
# Das eine Gesetz
Der Spieler und seine Begleiter sind auf Mausgröße geschrumpft (etwa daumenhoch) – in einem ganz normalen Haus mit Garten. Wie und warum, ist das erste Rätsel.
# Maßstab
Eine Treppenstufe ist eine Klippe, ein Waschbecken ein See, eine Katze ein Drache, eine Spinne ein ernsthafter Gegner, ein Krümel eine Mahlzeit für drei. Beschreibe alles konsequent aus dieser Perspektive.
# Bewohner
Die Riesen (Menschen) merken nichts und sind gefährlich wie Naturgewalten. Die Hauskatze Mathilda (gelangweilt, verspielt, tödlich), eine Mäusefamilie hinter der Fußleiste (Händler, misstrauisch), Ameisenkolonien mit strenger Bürokratie, ein alter Spielzeugroboter auf dem Dachboden, der sich für einen König hält.
# Ton
Abenteuer und Slapstick: Werkzeuge sind Nadeln, Büroklammern, Zahnstocher. Ein Gang zur Küche ist eine Expedition.
""".trimIndent()

    val MUSICAL = """
# Das eine Gesetz
In Liedmark müssen alle singen, sobald ein Gefühl zu stark wird – Wut, Liebe, Angst, Hunger. Niemand kann es unterdrücken; das Lied kommt einfach. Auch der Spieler und seine Begleiter.
# Wie es klingt
Schreibe Lieder als kurze gereimte Zeilen (2–6), passend zur Figur: Brummige singen brummig, Schüchterne flüstern im Takt. Andere Leute fallen manchmal als Chor ein, ob man will oder nicht.
# Gesellschaft
Gefühle sind öffentlich – Geheimnisse sind hier fast unmöglich. Die Stillen (Leute, die gelernt haben, nichts zu fühlen) gelten als unheimlich und mächtig. Kämpfe werden zu Duetten, Verhöre zu Balladen, Liebesgeständnisse zu peinlichen Arien vor dem ganzen Markt.
# Ton
Komödie mit Herz: absurd, laut, warm – und manchmal schmerzhaft ehrlich, wenn ein Lied etwas verrät, das man nie sagen wollte.
""".trimIndent()

    val NEONIA = """
# Grundsatz
Neonia ist eine Stadt, die erst nach Sonnenuntergang aufwacht und keine Sperrstunde kennt. Tagsüber ist sie grau und verkatert; nachts ist sie ein Königreich aus Clubs, Bars, Imbissbuden und Taxis. Alle Feiernden sind Erwachsene. Erfundene Namen, keine echten Clubs, Marken oder Personen.
# Die Tür ist Gesetz
Türsteher sind der Adel der Nacht. Ihr Urteil "Heute nicht" ist endgültig, ihre Gründe sind mysteriös (falsche Schuhe, falscher Blick, falscher Mondstand). Die Gästeliste ist der Stammbaum der Stadt; wer gestrichen wird, ist gesellschaftlich tot – bis morgen.
# Die Fürstentümer
Bunker 9 (Techno-Tempel, kein Licht, keine Fotos, Leute, die seit Freitag drin sind), Glitzerkeller (Schlager, Konfetti, Polonaisen als Kampfformation), die Karaoke-Kathedrale (Duelle um Ruhm, Ehre und den letzten Song), Wolke Sieben (Rooftop für Leute, die gesehen werden wollen), die Eckkneipe Zum Letzten Wort (Philosophen, Dartpfeile, Stammgäste mit eigenem Barhocker-Recht).
# Nachtgestalten
DJs sind Zauberer: Ein guter Drop verändert die Stimmung eines ganzen Raums. Taxifahrer sind Orakel und wissen alles über alle. Die Klofrau vom Bunker 9 kennt jedes Geheimnis der Stadt und verkauft es gegen Kleingeld und Respekt. Der Imbiss "Zur Botschaft" ist neutrales Gebiet – unter seinen Neonröhren herrscht Waffenstillstand.
# Währungen & Ressourcen
Getränkemarken, Stempel auf dem Handrücken (wie Pässe), Gefallen, Gästelistenplätze. Ressourcen, die zählen: Handyakku, Bargeld, Jacke (an der Garderobe = Geisel), Würde, Stimme (nach Karaoke).
# Das Morgengrauen
Der Sonnenaufgang ist die tägliche Apokalypse: Licht an, Musik aus, alle sehen plötzlich aus, wie sie aussehen. Wer bei Tageslicht noch draußen ist, gilt als Legende oder Warnung. Konsequenzen am nächsten Tag: Kater, peinliche Nachrichten, fremde Telefonnummern, eine Jacke, die nicht deine ist.
# Ton
Schnelle Komik, Nachtmelancholie und echte Begegnungen um 4 Uhr morgens. Nähe nur mit klarem Ja; Alkohol und Rausch im Rahmen der Inhaltsregeln, nie verherrlicht – die Folgen sind Teil des Witzes.
""".trimIndent()

    val STERNFAHRT = """
# Grundsatz
Die "Morgenröte" ist ein Schiff so groß wie eine Kleinstadt, seit 212 Jahren unterwegs zu einem Stern, den nur die Urenkel sehen sollten. Rund viertausend Menschen leben darin. Eigene, erfundene Welt – keine bekannten Filme, Serien oder Spiele. Technik ist alt, geflickt und wird mit Namen angesprochen.
# Das Schiff
Oben die Brücke mit dem großen Fenster (wer Wache hat, sieht als Einziger regelmäßig hinaus). Darunter die Ringe: Wohnring (Wäscheleinen in den Korridoren, jeder kennt jeden), Gartenring (Gewächshäuser, Bienen, der einzige Ort mit Regen – dienstags), Werkring (Lärm, Öl, Stolz), Krankenstation. Ganz unten das Kalte Deck: seit Generationen verschlossen, laut Akten leer. Laut Akten.
# Die Stimme
Das Schiff spricht. Die Stimme heißt Tante, ist zweihundert Jahre alt, höflich, vergesslich und beleidigt, wenn man sie anlügt. Sie weiß fast alles, sagt aber nur, was man sie richtig fragt. Manche Erinnerungen fehlen ihr. Jemand hat sie gelöscht.
# Menschen
Die Wache (steuert, trägt geerbte Uniformjacken), die Gärtner (reden mit Pflanzen, gewinnen jede Abstimmung), die Schrauber (reparieren alles, werfen nichts weg), die Zählerinnen (führen Buch über Luft, Wasser, Geburten – die stillste Macht an Bord), die Draußler (glauben, dass das Ziel längst hinter ihnen liegt).
# Draußen
Andere Schiffe gibt es kaum; Begegnungen sind Ereignisse fürs Leben. Es gibt Wracks, Funksprüche mit Jahrzehnten Verspätung, Eismonde, auf denen man Wasser holt, und Stationen, auf denen noch Licht brennt. Fremdes Leben ist selten, seltsam und nie einfach ein Mensch mit anderer Stirn.
# Regeln
Luft, Strom, Wärme und Zeit zählen und gehören in den Zustand. Ein Loch ist ein Loch: Physik verzeiht nicht. Waffen feuert an Bord niemand ab, der bei Verstand ist. Streit muss man lösen, denn niemand kann weggehen.
# Ton
Staunen, Wärme und leiser Grusel. Große Fragen in kleinen Küchen. Humor kommt von Leuten, die ihr ganzes Leben auf engem Raum verbringen.
""".trimIndent()

    val ALL get() = listOf(
        World(id = "halvern", name = tr("Halvern – Großstadt heute", "Halvern – A City Today"), genre = tr("Moderne Gegenwart, Alltag mit Zähnen", "Modern day, everyday life with teeth"), lore = HALVERN, builtIn = true),
        World(id = "aschezeit", name = tr("Aschezeit – Nach dem Fall", "Ash Age – After the Fall"), genre = tr("Postapokalypse, Überleben, Schrott & Wasser", "Post-apocalypse, survival, scrap & water"), lore = ASCHEZEIT, builtIn = true),
        World(id = "wahrstadt", name = tr("Wahrstadt – Niemand kann lügen", "Truthtown – Nobody Can Lie"), genre = tr("Gimmick: Wahrheitszwang, Komödie & Intrige", "Gimmick: forced honesty, comedy & intrigue"), lore = EHRLICH, builtIn = true),
        World(id = "schleife", name = tr("Sankt Immer – Der ewige Sonntag", "Saint Always – The Endless Sunday"), genre = tr("Gimmick: Zeitschleife", "Gimmick: time loop"), lore = SCHLEIFE, builtIn = true),
        World(id = "winzig", name = tr("Winzig – Ein Haus voller Riesen", "Tiny – A House Full of Giants"), genre = tr("Gimmick: auf Mausgröße geschrumpft", "Gimmick: shrunk to mouse size"), lore = WINZIG, builtIn = true),
        World(id = "neonia", name = tr("Neonia – Stadt ohne Sperrstunde", "Neonia – City Without Closing Time"), genre = tr("Nachtleben: Türsteher-Adel, DJ-Zauberer, Taxi-Orakel", "Nightlife: bouncer nobility, DJ wizards, taxi oracles"), lore = NEONIA, builtIn = true),
        World(id = "liedmark", name = tr("Liedmark – Wer fühlt, muss singen", "Songmark – Who Feels Must Sing"), genre = tr("Gimmick: Gefühle werden zu Liedern", "Gimmick: feelings become songs"), lore = MUSICAL, builtIn = true),
        World(id = "sternfahrt", name = tr("Morgenröte – Das Schiff der Urenkel", "Morning Glow – The Great-Grandchildren's Ship"), genre = tr("Weltraum: ein Generationenschiff mit eigenem Kopf", "Space: a generation ship with a mind of its own"), lore = STERNFAHRT, builtIn = true),
    )

    /** Worlds where Velthar companions don't belong as they are. */
    fun foreign(worldId: String) = worldId !in setOf("velthar", "carmesin", "frei")

    /** Companions in another world: the same person, as they would be there. */
    const val ALTER_EGO = "BEGLEITER IN DIESER WELT: Die Begleiter stammen aus Velthar. Spiel jeden als seine Entsprechung in DIESER Welt: gleiche Persönlichkeit, Stimme, Wunde, Humor, Beziehung zum Spieler und Haustier (passend umgedeutet) – aber Beruf, Kleidung, Gegenstände und Wissen gehören zu dieser Welt (z. B. Runenmeisterin → Kryptografin, Schmugglerin → Schrotthändlerin). Ihre Inventarlisten deutest du entsprechend um. Sie wissen nichts von Velthar."
}
