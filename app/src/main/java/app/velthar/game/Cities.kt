package app.velthar.game

import app.velthar.data.tr

/**
 * The cities of the other worlds as places to walk through (CONCEPT.md 4d). What stands there is taken from the
 * worlds' own lore (ai/Worlds.kt, ai/Prompts.kt), so a visit and a story set there agree with each other.
 */
object Cities {
    private class Who(val name: String, val face: String, val jobDe: String, val jobEn: String, val de: String, val en: String)
    /** One place. [kind] decides model and room, [de]/[en] is its name, [at] where you are when you are there. */
    private class Spot(val id: String, val kind: String, val emoji: String, val de: String, val en: String, val atDe: String, val atEn: String, val textDe: String, val textEn: String, vararg val who: Who)
    private class City(val id: String, val de: String, val en: String, val aboutDe: String, val aboutEn: String, val adult: Boolean, val spots: List<Spot>)

    // The first place is the centre; the gate always comes last, at the bottom.
    private val AT = listOf(0.50f to 0.52f, 0.23f to 0.33f, 0.77f to 0.31f, 0.22f to 0.70f, 0.78f to 0.68f, 0.50f to 0.16f)

    private val ALL = listOf(
        City("wahrstadt", "Wahrstadt", "Truthtown", "Niemand kann hier lügen. Auch du nicht.", "Nobody can lie here. Not even you.", false, listOf(
            Spot("cost", "market", "🧺", "Markt „Was es kostet“", "The “What It Costs” market", "auf dem Markt „Was es kostet“", "at the “What It Costs” market",
                "Die Preise sind ehrlich, die Verhandlungen kurz. Auf jedem Schild steht auch, was der Händler selbst bezahlt hat.", "Prices are honest and haggling is short. Every sign also says what the trader paid.",
                Who("Berta Klar", "👩‍🌾", "Marktfrau", "market woman", "Die Äpfel sind von gestern. Die Birnen von vorgestern. Guten Morgen!", "The apples are from yesterday. The pears from the day before. Good morning!")),
            Spot("townhall", "townhall", "🏛️", "Rathaus der Offenen Worte", "Hall of Open Words", "im Rathaus der Offenen Worte", "in the Hall of Open Words",
                "Sitzungen dauern hier selten länger als zehn Minuten. Danach redet eine Woche lang niemand miteinander.", "Meetings rarely last more than ten minutes. Afterwards nobody speaks to each other for a week.",
                Who("Anselm Grad", "🧓", "Bürgermeister", "mayor", "Ich wollte das Amt nie. Ich mag nur den Stuhl.", "I never wanted the office. I just like the chair.")),
            Spot("theatre", "masks", "🎭", "Theater", "Theatre", "im Theater", "in the theatre",
                "Schauspiel ist die einzige erlaubte Unwahrheit. Jede Vorstellung ist seit Jahren ausverkauft.", "Acting is the only untruth allowed. Every show has been sold out for years.",
                Who("Livia Schein", "👩‍🎤", "Schauspielerin", "actress", "Nur auf der Bühne darf ich sagen, dass es mir gut geht.", "Only on stage may I say that I'm fine.")),
            Spot("hush", "garden", "🤫", "Schweigegasse", "Hush Lane", "in der Schweigegasse", "in Hush Lane",
                "Wer hier steht, muss nicht antworten. Abends ist es die vollste Gasse der Stadt.", "Whoever stands here doesn't have to answer. In the evening it is the busiest lane in town.",
                Who("Oskar", "🧔", "schweigt", "keeps quiet", "…", "…")),
            Spot("inn", "tavern", "🍺", "Schänke Halbe Wahrheit", "The Half-Truth Inn", "in der Schänke Halbe Wahrheit", "at The Half-Truth Inn",
                "Treffpunkt der Diplomaten: Meister im Weglassen, Ablenken und Beantworten von Fragen mit Gegenfragen.", "Where the diplomats meet: masters of leaving out, distracting and answering a question with a question.",
                Who("Mira Fein", "🕵️‍♀️", "Diplomatin", "diplomat", "Ob ich dir etwas verschweige? Was glaubst du denn?", "Am I keeping something from you? What do you think?")))),
        City("schleife", "Sankt Immer", "Saint Always", "Hier ist immer derselbe Sonntag.", "It is always the same Sunday here.", false, listOf(
            Spot("well", "square", "⛲", "Brunnen", "Fountain", "am Brunnen", "at the fountain",
                "Um zwölf ist hier Hochzeit. Jeden Tag. Der Bräutigam zweifelt. Jeden Tag.", "At noon there is a wedding here. Every day. The groom has doubts. Every day.",
                Who("Jonas", "🤵", "Bräutigam", "groom", "Kennst du das, wenn man meint, man hätte schon einmal Ja gesagt?", "Do you know that feeling of having said “I do” before?")),
            Spot("market", "market", "🍎", "Sonntagsmarkt", "Sunday market", "auf dem Sonntagsmarkt", "at the Sunday market",
                "Um neun verliert eine Frau einen Korb Äpfel. Einer rollt immer bis zum Gully.", "At nine a woman drops a basket of apples. One always rolls as far as the drain.",
                Who("Frau Pohl", "👵", "Apfelfrau", "apple seller", "Hoppla! Komisch, ich wusste, dass das passiert.", "Oops! Funny, I knew that would happen.")),
            Spot("clock", "raven", "🕰️", "Uhrturm", "Clock tower", "am Uhrturm", "at the clock tower",
                "Um 23:58 Uhr geschieht hier etwas Schlimmes. Um Mitternacht hat es niemand gesehen.", "At 11:58 pm something terrible happens here. By midnight nobody has seen it.",
                Who("Herr Zeiger", "👴", "Türmer", "keeper", "Die Uhr geht richtig. Der Tag geht falsch.", "The clock is right. It's the day that's wrong.")),
            Spot("church", "temple", "🔔", "Kirche", "Church", "in der Kirche", "in the church",
                "Um sieben läuten die Glocken, dann bellt ein Hund dreimal. Vom Pfarrer heißt es, er predige seit Langem dasselbe.", "At seven the bells ring, then a dog barks three times. They say the priest has long been giving the same sermon.",
                Who("Pfarrer Lenz", "🧑‍🦳", "Pfarrer", "priest", "Heute predige ich über Versprechen. Glaube ich.", "Today I preach about promises. I think.")),
            Spot("fair", "stage", "🎡", "Festwiese", "Fairground", "auf der Festwiese", "at the fairground",
                "Um acht beginnt das Stadtfest. Wer den Tag kennt, weiß, welches Los gewinnt.", "The town fair starts at eight. Whoever knows the day knows the winning ticket.",
                Who("Kalle", "🤹", "Losverkäufer", "ticket seller", "Jedes Los gewinnt! Na ja. Eins.", "Every ticket wins! Well. One does.")))),
        City("neonia", "Neonia", "Neonia", "Eine Stadt ohne Sperrstunde. Tagsüber hat sie Kater.", "A city without closing time. By day it's hungover.", false, listOf(
            Spot("snack", "spaeti", "🌭", "Imbiss Zur Botschaft", "The Embassy snack bar", "im Imbiss Zur Botschaft", "at The Embassy snack bar",
                "Neutrales Gebiet. Unter den Neonröhren herrscht Waffenstillstand, auch zwischen Türstehern.", "Neutral ground. Under the neon tubes there is a truce, even among bouncers.",
                Who("Rosi", "👩‍🍳", "Imbisschefin", "snack bar boss", "Mit allem? Mit allem. Setz dich, erzähl.", "With everything? With everything. Sit down, talk.")),
            Spot("bunker9", "bunker", "🔊", "Bunker 9", "Bunker 9", "vor dem Bunker 9", "outside Bunker 9",
                "Techno-Tempel. Kein Licht, keine Fotos, Leute, die seit Freitag drin sind.", "A techno temple. No light, no photos, people who have been inside since Friday.",
                Who("Der Graf", "🕴️", "Türsteher", "bouncer", "Heute nicht. Warum? Falscher Mondstand.", "Not today. Why? Wrong phase of the moon.")),
            Spot("glitter", "club", "✨", "Glitzerkeller", "Glitter Cellar", "im Glitzerkeller", "in the Glitter Cellar",
                "Schlager, Konfetti und Polonaisen als Kampfformation.", "Cheesy hits, confetti, and conga lines as a battle formation.",
                Who("Manni Funkel", "🕺", "Polonaisenführer", "conga captain", "Hände auf die Schultern! Das ist keine Bitte!", "Hands on shoulders! That's not a request!")),
            Spot("karaoke", "stage", "🎤", "Karaoke-Kathedrale", "Karaoke Cathedral", "in der Karaoke-Kathedrale", "in the Karaoke Cathedral",
                "Hier wird um Ruhm, Ehre und den letzten Song des Abends gesungen.", "People sing here for fame, honour and the last song of the night.",
                Who("Schwester Hall", "👩‍🎤", "Hüterin des Mikrofons", "keeper of the microphone", "Wer schief singt, singt wenigstens ehrlich.", "Whoever sings off-key at least sings honestly.")),
            Spot("lastword", "tavern", "🎯", "Eckkneipe Zum Letzten Wort", "The Last Word pub", "in der Eckkneipe Zum Letzten Wort", "at The Last Word pub",
                "Philosophen, Dartpfeile und Stammgäste mit verbrieftem Recht auf ihren Barhocker.", "Philosophers, darts and regulars with a chartered right to their bar stool.",
                Who("Dr. Knut", "🧔", "Stammgast", "regular", "Frei ist der Hocker schon. Aber ist er auch für dich frei?", "The stool is free, yes. But is it free for you?")),
            Spot("cloud", "lookout", "🌃", "Wolke Sieben", "Cloud Seven", "auf der Wolke Sieben", "on Cloud Seven",
                "Die Dachterrasse für Leute, die gesehen werden wollen. Die Aussicht sieht niemand an.", "The rooftop for people who want to be seen. Nobody looks at the view.",
                Who("Selin", "👩", "Taxi-Orakel in der Pause", "taxi oracle on a break", "Du suchst wen. Steig später bei mir ein, dann weiß ich, wen.", "You're looking for someone. Get in my cab later and I'll know who.")))),
        City("liedmark", "Liedmark", "Songmark", "Wer hier zu viel fühlt, muss singen.", "Feel too much here and you have to sing.", false, listOf(
            Spot("market", "market", "🎶", "Chormarkt", "Chorus market", "auf dem Chormarkt", "at the chorus market",
                "Ein Streit um Rüben wird hier zur Ballade, und der halbe Markt singt den Refrain.", "A quarrel over turnips turns into a ballad here, and half the market joins the chorus.",
                Who("Trude", "👩‍🌾", "Rübenhändlerin", "turnip seller", "Drei Münzen, sag ich, drei Münzen, mein Schatz – ach nein, jetzt geht das wieder los!", "Three coins, I say, three coins, my dear – oh no, here we go again!")),
            Spot("court", "library", "⚖️", "Haus der Balladen", "House of Ballads", "im Haus der Balladen", "in the House of Ballads",
                "Verhöre werden hier gesungen. Wer sich im Reim verheddert, hat meistens gelogen.", "Interrogations are sung here. Whoever trips over a rhyme was usually lying.",
                Who("Richterin Moll", "👩‍⚖️", "Richterin", "judge", "Die Anklage bitte. In vier Zeilen.", "The charge, please. In four lines.")),
            Spot("duel", "stage", "🎼", "Duettplatz", "Duet square", "auf dem Duettplatz", "at duet square",
                "Kämpfe werden zu Duetten. Verloren hat, wer zuerst Luft holt.", "Fights turn into duets. The first to draw breath loses.",
                Who("Falk", "🤺", "Duettfechter", "duet fencer", "Du die Oberstimme, ich die Klinge.", "You take the high part, I take the blade.")),
            Spot("silent", "bunker", "🤐", "Haus der Stillen", "House of the Silent", "am Haus der Stillen", "at the House of the Silent",
                "Die Stillen haben gelernt, nichts zu fühlen. Man geht hier schneller und summt nicht.", "The Silent have learned to feel nothing. People walk faster here and don't hum.",
                Who("Nora ohne Ton", "🧕", "eine Stille", "one of the Silent", "Ich vermisse nichts. Das ist ja das Unheimliche.", "I miss nothing. That's the eerie part.")),
            Spot("inn", "tavern", "🍻", "Zum Ohrwurm", "The Earworm", "im Ohrwurm", "at The Earworm",
                "Brummige singen Bass, Verliebte flüchten vor die Tür. Zwecklos: Das Fenster ist offen.", "Grumps sing bass, lovers flee outside. Pointless: the window is open.",
                Who("Bruno Bass", "👨‍🍳", "Wirt", "innkeeper", "Ich bin nicht gerührt. Ich hab nur … laaa … Zwiebeln geschnitten.", "I'm not moved. I've just been … laaa … chopping onions.")))),
        City("carmesin", "Carmesin", "Carmesin", "Die Stadt der Masken. Ohne ein klares Ja geschieht hier nichts.", "The city of masks. Nothing happens here without a clear yes.", true, listOf(
            Spot("council", "townhall", "🏛️", "Maskenrat", "Council of Masks", "im Maskenrat", "in the Council of Masks",
                "Hier regiert der Regent, solange die sieben Salons ihn tragen. Heute tragen ihn vier.", "The Regent rules here as long as the seven salons support him. Today four do.",
                Who("Hauptmann Rook", "💂", "Maskenwache", "mask guard", "Maske auf heißt: Man darf dich fragen. Maske ab heißt: heute nicht. Mehr Gesetz brauchst du nicht.", "Mask on means people may ask. Mask off means not today. That's all the law you need.")),
            Spot("velvet", "tavern", "🍷", "Der Samtene Salon", "The Velvet Salon", "im Samtenen Salon", "in the Velvet Salon",
                "Genuss und Gastlichkeit. Neuankömmlinge lernen hier Gesprächskunst, Etikette und Tanz.", "Pleasure and hospitality. Newcomers learn conversation, etiquette and dance here.",
                Who("Mutter Ilse", "👩‍🦳", "Hausherrin", "lady of the house", "Iss erst etwas. Verführen lassen kannst du dich später, wenn du das willst.", "Eat something first. You can be charmed later, if you want to be.")),
            Spot("vael", "masks", "🎭", "Haus Vael", "House Vael", "im Haus Vael", "in House Vael",
                "Verführung als Kunst und als Spionage. Meistens ist es beides zugleich.", "Seduction as an art and as espionage. Usually it's both at once.",
                Who("Seraphine Vael", "👸", "Herrin des Hauses", "mistress of the house", "Ein Geheimnis gegen ein Glas Wein. Du fängst an.", "A secret for a glass of wine. You start.")),
            Spot("glass", "library", "🖼️", "Glasgalerie", "Glass Gallery", "in der Glasgalerie", "in the Glass Gallery",
                "Porträts, Schönheit, Eitelkeit. Die Spiegel schmeicheln, die Maler nicht.", "Portraits, beauty, vanity. The mirrors flatter, the painters don't.",
                Who("Celio", "🧑‍🎨", "Porträtist", "portrait painter", "Halt still. Nein, das Gesicht, das du machst, wenn keiner hinsieht.", "Hold still. No, the face you make when nobody's looking.")),
            Spot("fan", "club", "🎲", "Der Schwarze Fächer", "The Black Fan", "im Schwarzen Fächer", "at The Black Fan",
                "Glücksspiel und Wetten. Wer seine Schuld nicht zahlen kann, arbeitet sie ab. Reformer nennen das Sklaverei mit Seidenhandschuhen.", "Gambling and wagers. Whoever can't pay a debt works it off. Reformers call it slavery in silk gloves.",
                Who("Corvin Asch", "🕴️", "Herr des Fächers", "master of the Fan", "Ich drohe nie. Ich erinnere nur.", "I never threaten. I only remind.")),
            Spot("bell", "temple", "🔔", "Schwurglocke", "Bell of Vows", "an der Schwurglocke", "at the Bell of Vows",
                "Paare schwören hier Treue. Bricht jemand den Schwur, läutet die Glocke für alle.", "Couples swear fidelity here. If someone breaks the vow, the bell rings for all to hear.",
                Who("Schwester Amara", "👩", "Glöcknerin", "bell-ringer", "Drei Wochen Stille. Die Stadt wird nervös.", "Three weeks of silence. The city is getting nervous.")))),
    )

    /** The cities a player may enter; Carmesin only opens to adults. */
    fun ids(fsk: Int) = ALL.filter { !it.adult || fsk >= 18 }.map { it.id }

    fun of(id: String): Destination? {
        val c = ALL.firstOrNull { it.id == id } ?: return null
        val places = c.spots.mapIndexed { i, s -> Place(s.id, s.de, s.en, s.emoji, s.atDe, s.atEn, AT[i].first, AT[i].second) } +
            Place("gate", "Stadttor", "City gate", "🏰", "am Stadttor", "at the city gate", 0.50f, 0.89f)
        val centre = c.spots.first().id
        val ring = c.spots.drop(1).map { it.id }
        val plan = LifeMap(c.id, c.de, c.en, places, (ring + "gate").map { centre to it } + listOfNotNull(if (ring.size > 2) ring[0] to ring[2] else null, if (ring.size > 3) ring[1] to ring[3] else null))
        val people = c.spots.flatMap { s -> s.who.map { w ->
            Stay(Local("${c.id}-${s.id}-${w.name}", w.name, w.face, tr(w.jobDe, w.jobEn), tr(w.de, w.en), brief = "${w.jobDe}, erwachsen; typischer Satz: »${w.de}«", needs = Math.floorMod(w.name.hashCode(), 3) == 0), s.id, tr(w.jobDe, w.jobEn))
        } }
        return Destination(c.id, tr(c.de, c.en), tr(c.aboutDe, c.aboutEn), c.id, null, plan, emptyList(), c.spots.associate { it.id to it.kind },
            { site -> c.spots.firstOrNull { it.id == site }?.let { listOf(Note("${it.emoji} " + tr(it.de, it.en), tr(it.textDe, it.textEn))) }.orEmpty() }, { people })
    }
}
