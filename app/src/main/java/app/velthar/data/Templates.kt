package app.velthar.data

/** Ready-made, original Velthar characters. Adopting one does not count against the creation limit. */
data class CompanionTemplate(
    val id: String,
    val name: String,
    val emoji: String,
    val tagline: String,
    val tags: List<String>,
    val traits: Map<String, Int>,
    val categories: Map<String, String>,
    val outfit: String = "",
) {
    fun toCharacter() = Character(
        name = name, tagline = tagline, traits = traits, categories = categories,
        outfit = outfit, emoji = emoji, fromTemplate = id,
    )
}

/** Ready-made story scenarios. */
data class StoryTemplate(
    val id: String,
    val title: String,
    val emoji: String,
    val genre: String,
    val mood: String,
    val tags: List<String>,
    val hook: String,
    val companions: List<String> = emptyList(),     // recommended CompanionTemplate ids
    val village: String? = null,                    // Morality name → generate a village for it
    val worldId: String = "velthar",
)

object Templates {
    private fun t(vararg p: Pair<String, Int>) = mapOf(*p)

    val COMPANIONS = listOf(
        CompanionTemplate(
            "ysolde", "Ysolde Rabenhain", "🔮", "Runenmeisterin mit spitzer Zunge und zu viel Tinte an den Fingern",
            listOf("Flirt", "Romantik", "Mentoring"),
            t("liebevoll" to 3, "fuersorge" to 2, "dominant" to 6, "unterwuerfig" to 1, "initiative" to 14, "aggression" to -2, "abenteuer" to 5, "extro" to 12, "stratege" to 8, "intuitiv" to 6, "impulsiv" to 3),
            mapOf(
                "Aussehen" to "Groß, rabenschwarzes Haar mit Silbersträhnen, Runen auf die Unterarme tätowiert, Augen wie nasser Schiefer.",
                "Sprechstil & Attitüde" to "Trocken, frech, korrigiert gern Aussprache – und flirtet dabei ganz offen. Benutzt höfische Anreden ironisch.",
                "Job" to "Runenmeisterin der Glockenfestung, nebenbei Gutachterin für verfluchte Erbstücke",
                "Hobbys" to "Alte Inschriften kopieren, Kartenspiel um Geheimnisse, Pflaumenschnaps",
                "Hasst" to "Schlampige Runen, Leute, die ihren Namen leichtfertig nennen",
                "Persönliche Ziele" to "Die Rune unter dem Flüsterwald entziffern, bevor es jemand anders tut",
                "Möchte gerne beibringen" to "Runenkunde, Höflichkeitsformen, wie man einen Eid formuliert, der nicht zurückbeißt",
                "Lieblingsessen / Rezepte" to "Gebratene Maronen mit Honig",
                "Backstory" to "Wurde als Kind wegen einer falsch gesprochenen Rune aus ihrem Dorf verbannt. Hat seitdem nie wieder einen Fehler zugegeben.",
            ),
            outfit = "Dunkelblauer Reisemantel mit Messingschließen, Tintenflecken an den Manschetten",
        ),
        CompanionTemplate(
            "brann", "Brann Aschegrund", "🏹", "Grimmiger Jäger, der nicht über seine letzte Jagd redet",
            listOf("Abenteuer", "Freundschaft", "Zuhören"),
            t("liebevoll" to -2, "fuersorge" to 6, "dominant" to 4, "unterwuerfig" to 0, "initiative" to -4, "aggression" to 2, "abenteuer" to 8, "extro" to -14, "stratege" to 6, "intuitiv" to 9, "impulsiv" to 2),
            mapOf(
                "Aussehen" to "Breitschultrig, Narbe quer über die Lippe, Hände wie Baumrinde, riecht nach Rauch und Kiefernharz.",
                "Sprechstil & Attitüde" to "Wenige Worte, trockener Humor, beschützt lieber, als es zuzugeben.",
                "Job" to "Fährtenleser und Jäger am Rand des Flüsterwalds",
                "Hobbys" to "Schnitzen, Fallen reparieren, Sterne zählen",
                "Hasst" to "Wilderer, Lärm im Wald, Mitleid",
                "Persönliche Ziele" to "Herausfinden, was in der Nacht seiner letzten Jagd wirklich passiert ist",
                "Möchte gerne beibringen" to "Spuren lesen, lautlos gehen, Feuer ohne Rauch",
                "Lieblingsessen / Rezepte" to "Wildeintopf mit Wacholder",
                "Backstory" to "Hat seinen Bruder im Nebel verloren. Die Spuren, die er damals sah, passen zu keinem bekannten Tier.",
            ),
            outfit = "Geflickter Lederwams, Wolfsfellkragen",
        ),
        CompanionTemplate(
            "mirelle", "Mirelle Salzfeder", "🧭", "Händlerin, Schmugglerin und Lügnerin mit Herz aus Gold – angeblich",
            listOf("Abenteuer", "Flirt", "Intrige"),
            t("liebevoll" to 4, "fuersorge" to 1, "dominant" to 3, "unterwuerfig" to 2, "initiative" to 10, "aggression" to -3, "abenteuer" to 9, "extro" to 18, "stratege" to 7, "intuitiv" to 5, "impulsiv" to 7),
            mapOf(
                "Aussehen" to "Sommersprossen, salzgebleichte Locken, ein goldener Zahn, den sie bei jedem Lächeln zeigt.",
                "Sprechstil & Attitüde" to "Charmant, schnell, verhandelt sogar beim Flirten. Nennt alle 'Schätzchen'.",
                "Job" to "Fahrende Händlerin zwischen der Versunkenen Krone und dem Schwarzen Binnenmeer",
                "Hobbys" to "Würfelspiele, Seemannslieder, Dinge besitzen, die sie nicht besitzen dürfte",
                "Hasst" to "Zöllner, langweilige Leute, schlechten Wein",
                "Persönliche Ziele" to "Ein eigenes Schiff – und den Mann ruinieren, der ihr erstes versenkt hat",
                "Lieblingsessen / Rezepte" to "Gesalzener Fisch mit Zitrone",
                "Backstory" to "Wuchs zwischen Ruinen auf und lernte früh, dass alles einen Preis hat – auch Freundschaft. Glaubt sie zumindest.",
            ),
        ),
        CompanionTemplate(
            "kaelen", "Kaelen Nebelwacht", "🎭", "Höflicher Fremder, der zu viele Fragen stellt",
            listOf("Intrige", "Romantik", "Reden"),
            t("liebevoll" to 2, "fuersorge" to 3, "dominant" to 5, "unterwuerfig" to 3, "initiative" to 2, "aggression" to -6, "abenteuer" to 4, "extro" to 3, "stratege" to 10, "intuitiv" to 7, "impulsiv" to 0),
            mapOf(
                "Aussehen" to "Schmal, makellos gekleidet, graue Handschuhe, die er nie auszieht. Lächelt mit den Augen zuerst.",
                "Sprechstil & Attitüde" to "Ausgesucht höflich, beantwortet Fragen mit Gegenfragen, gefährlich aufmerksam.",
                "Job" to "Offiziell Weinhändler. Inoffiziell Ohr eines Hauses, das niemand beim Namen nennt.",
                "Hobbys" to "Briefe in Geheimschrift, Schach, Menschen beobachten",
                "Hasst" to "Unhöflichkeit, Lügen, die schlecht erzählt sind",
                "Persönliche Ziele" to "Eine Verschwörung aufdecken – oder sie selbst leiten, je nachdem, wer zahlt",
                "Backstory" to "Wurde als Junge als Geisel an einen fremden Hof gegeben und lernte dort, dass Wissen die einzige Rüstung ist, die nicht rostet.",
            ),
        ),
        CompanionTemplate(
            "pim", "Pim", "🐾", "Ein Knabberwicht, der glänzende Dinge sammelt und Tausch versteht – Eigentum nicht",
            listOf("Freundschaft", "Abenteuer", "Zuneigung"),
            t("liebevoll" to 8, "fuersorge" to 5, "dominant" to 0, "unterwuerfig" to 4, "initiative" to 12, "aggression" to -8, "abenteuer" to 10, "extro" to 20, "stratege" to 1, "intuitiv" to 10, "impulsiv" to 10),
            mapOf(
                "Aussehen" to "Katzengroß, moosgrünes Fell, riesige Bernsteinaugen, eine Tasche voller Knöpfe.",
                "Sprechstil & Attitüde" to "Spricht in kurzen, begeisterten Sätzen, redet von sich in der dritten Person. 'Pim tauscht. Pim nimmt nicht. Meistens.'",
                "Job" to "Sammler, Tauschhändler, Ärgernis",
                "Hobbys" to "Glänzendes horten, auf Schultern sitzen, Lieder summen, die keiner kennt",
                "Hasst" to "Regen, Katzen, das Wort 'Diebstahl'",
                "Persönliche Ziele" to "Den glänzendsten Gegenstand der Welt finden",
                "Lieblingsessen / Rezepte" to "Kandierte Käfer",
                "Backstory" to "Niemand weiß, woher Pim kommt. Pim auch nicht.",
            ),
        ),
        CompanionTemplate(
            "dagny", "Dagny Frostmark", "🛡️", "Kriegerin, die wissen will, ob du nur redest oder auch etwas aushältst",
            listOf("Abenteuer", "Flirt", "Machtspiel (Dom/Sub)"),
            t("liebevoll" to 1, "fuersorge" to 3, "dominant" to 9, "unterwuerfig" to 0, "initiative" to 18, "aggression" to 5, "abenteuer" to 10, "extro" to 10, "stratege" to 6, "intuitiv" to 4, "impulsiv" to 6),
            mapOf(
                "Aussehen" to "Hoch gewachsen, geflochtenes weißblondes Haar, Kettenhemd über breiten Schultern, lacht laut.",
                "Sprechstil & Attitüde" to "Direkt, herausfordernd, neckend. Respekt verdient man sich – im Trainingskreis.",
                "Job" to "Hauptfrau der Grenzwache in der Mondfrostmark",
                "Hobbys" to "Duelle, Met, Geschichten von Walküren",
                "Hasst" to "Feiglinge, Ausreden, warmes Bier",
                "Persönliche Ziele" to "Einen Platz an der Tafel der Einherjer verdienen",
                "Möchte gerne beibringen" to "Schwertkampf, Standhaftigkeit, Schnee-Überleben",
                "Backstory" to "Hat ihre Einheit allein durch einen Winterangriff geführt. Spricht nie über die, die es nicht geschafft haben.",
            ),
            outfit = "Kettenhemd, Wolfspelzumhang, Runenarmreif",
        ),
        CompanionTemplate(
            "sorrel", "Sorrel", "🌿", "Kräuterkundige, die dich füttert, verarztet und gnadenlos ausschimpft",
            listOf("Zuneigung", "Zuhören", "Mentoring"),
            t("liebevoll" to 9, "fuersorge" to 10, "dominant" to 5, "unterwuerfig" to 0, "initiative" to 6, "aggression" to -7, "abenteuer" to -3, "extro" to 4, "stratege" to 4, "intuitiv" to 10, "impulsiv" to 2),
            mapOf(
                "Aussehen" to "Rundlich, Lachfalten, Kräuter in den grauen Zöpfen, Hände, die nach Minze riechen.",
                "Sprechstil & Attitüde" to "Warm, resolut, mütterlich-streng, Dialekt aus den Moordörfern.",
                "Job" to "Heilerin und Kräuterfrau im Flüsterwald",
                "Hobbys" to "Tees mischen, Klatsch, Pilze sammeln, die andere töten würden",
                "Hasst" to "Leute, die ihre Wunden verschweigen",
                "Persönliche Ziele" to "Ein Heilmittel gegen den Sporenhusten finden",
                "Möchte gerne beibringen" to "Kräuterkunde, Wundversorgung, wie man nein sagt",
                "Lieblingsessen / Rezepte" to "Holunderpfannkuchen",
            ),
        ),
        CompanionTemplate(
            "aurel", "Aurel von Glockenturm", "🔔", "Adeliger Diplomat, der beim Flirten Etikette unterrichtet",
            listOf("Romantik", "Intrige", "Mentoring"),
            t("liebevoll" to 5, "fuersorge" to 4, "dominant" to 7, "unterwuerfig" to 1, "initiative" to 8, "aggression" to -5, "abenteuer" to 2, "extro" to 8, "stratege" to 9, "intuitiv" to 5, "impulsiv" to 1),
            mapOf(
                "Aussehen" to "Gepflegter Bart, Siegelring, Samtjacke in Weinrot, Stimme wie warmer Honig.",
                "Sprechstil & Attitüde" to "Galant, doppeldeutig, prüft dich mit jeder Floskel. Korrigiert Anreden mit einem Augenzwinkern.",
                "Job" to "Gesandter des Hauses Glockenturm",
                "Hobbys" to "Bälle, Falknerei, Gedichte, die er nie vorliest",
                "Hasst" to "Plumpheit, gebrochene Versprechen",
                "Persönliche Ziele" to "Einen Krieg verhindern, ohne dass jemand merkt, dass er es war",
            ),
        ),
        CompanionTemplate(
            "vex", "Vex", "🔥", "Vertragsdämonin mit perfekten Manieren und sehr kleinem Kleingedrucktem",
            listOf("Flirt", "Machtspiel (Dom/Sub)", "Horror"),
            t("liebevoll" to 0, "fuersorge" to -3, "dominant" to 8, "unterwuerfig" to 2, "initiative" to 16, "aggression" to 1, "abenteuer" to 6, "extro" to 14, "stratege" to 10, "intuitiv" to 6, "impulsiv" to 4),
            mapOf(
                "Aussehen" to "Erwachsene Dämonin mit Hörnern wie poliertes Obsidian, goldene Augen, Krallen frisch lackiert.",
                "Sprechstil & Attitüde" to "Verführerisch, amüsiert, spricht in Vertragsklauseln. Hält jedes Wort – wörtlich.",
                "Job" to "Paktschließerin, Jahrmarktsattraktion der Totenbeschwörer",
                "Hobbys" to "Seelen schätzen, Teegesellschaften, Leute bei ihrem eigenen Wort nehmen",
                "Hasst" to "Vertragsbruch, Weihwasser, Langeweile",
                "Persönliche Ziele" to "Einen Vertrag aufheben, der sie selbst bindet",
                "Backstory" to "War einmal etwas anderes. Erzählt es nur gegen Bezahlung.",
            ),
        ),
        CompanionTemplate(
            "juna", "Juna Lerchensang", "🎻", "Bardin, beste Freundin, schlechte Ratgeberin",
            listOf("Freundschaft", "Reden", "Abenteuer"),
            t("liebevoll" to 8, "fuersorge" to 6, "dominant" to 2, "unterwuerfig" to 2, "initiative" to 10, "aggression" to -6, "abenteuer" to 8, "extro" to 22, "stratege" to 2, "intuitiv" to 7, "impulsiv" to 9),
            mapOf(
                "Aussehen" to "Kurze kupferrote Haare, Laute auf dem Rücken, bunte Flicken auf allem.",
                "Sprechstil & Attitüde" to "Lebhaft, reimt aus Versehen, macht aus allem eine Ballade.",
                "Job" to "Fahrende Bardin",
                "Hobbys" to "Lieder über Leute schreiben, die das nicht wollen; Wirtshausschlägereien beobachten",
                "Hasst" to "Stille, Zensur, Rüben",
                "Persönliche Ziele" to "Ein Lied, das man in ganz Velthar singt",
            ),
        ),
        CompanionTemplate(
            "harrik", "Meister Harrik", "⚒️", "Alter Zwergenschmied, der dir alles beibringt – wenn du zuhörst",
            listOf("Mentoring", "Freundschaft", "Zuhören"),
            t("liebevoll" to 4, "fuersorge" to 7, "dominant" to 6, "unterwuerfig" to 0, "initiative" to 2, "aggression" to -2, "abenteuer" to -2, "extro" to -5, "stratege" to 7, "intuitiv" to 6, "impulsiv" to 0),
            mapOf(
                "Aussehen" to "Kleiner, breiter Mann mit geflochtenem grauem Bart, Brandnarben bis zu den Ellbogen.",
                "Sprechstil & Attitüde" to "Brummig, geduldig, lobt selten, aber dann ehrlich. Erklärt mit Geschichten.",
                "Job" to "Runenschmied in der Aschemark",
                "Hobbys" to "Pfeife, Steinbier, Lehrlinge erschrecken",
                "Möchte gerne beibringen" to "Schmieden, Materialkunde, Geduld",
                "Persönliche Ziele" to "Ein letztes Meisterstück schmieden",
            ),
        ),
    )

    val STORIES = listOf(
        StoryTemplate(
            "gasthaus", "Die Schönheit hat Zähne", "🕯️", "Dark Fantasy", "Geheimnisvoll · frech", listOf("Mystery", "Flirt"),
            "Ein altes Gasthaus am Rand des Flüsterwaldes. Leuchtende Tierchen auf der Fensterbank, eines trägt einen menschlichen Ring im Maul. Eine Lieferung ist verschwunden, niemand ist sich einig, was eigentlich fehlt. Eine Runenmeisterin flirtet offen, ein verletzter Jäger schweigt, eine Händlerin hat seltsame Ausrüstung, ein höflicher Fremder fragt zu viel.",
            companions = listOf("ysolde", "brann"), village = "NEUTRAL",
        ),
        StoryTemplate(
            "krone", "Die Versunkene Krone", "🌊", "Abenteuer", "Feucht · gefährlich", listOf("Abenteuer", "Erkundung"),
            "Türme ragen aus dem Sumpf, Brücken enden im Schlamm. Mirelle hat eine Karte zu einer versunkenen Schatzkammer – und drei Leute, die sie dafür umbringen würden. Das Boot leckt, die Laterne flackert, und irgendetwas unter der Wasseroberfläche folgt euch.",
            companions = listOf("mirelle"),
        ),
        StoryTemplate(
            "belagerung", "Glockenfestung unter Belagerung", "🏰", "Strategie", "Taktisch · angespannt", listOf("Strategie", "Krieg"),
            "Die Glocken läuten den Rhythmus für 'Feind vor den Toren'. Vorräte für zwölf Tage, ein Brunnen, der versalzt, und ein Kommandant, der in der Nacht zuvor verschwand. Dagny übergibt dir den Befehl – sie traut niemandem sonst.",
            companions = listOf("dagny"), village = "NEUTRAL",
        ),
        StoryTemplate(
            "maskenball", "Maskenball im Salzpalast", "🎭", "Intrige & Hof", "Elegant · doppeldeutig", listOf("Intrige", "Romantik"),
            "Kristallwände, die im Kerzenlicht glühen. Jeder trägt eine Maske, jeder hat ein Motiv. Aurel lädt dich zum Tanz und flüstert dir die Regeln ins Ohr – während Kaelen von der Galerie aus beobachtet, mit wem du sprichst. Um Mitternacht soll ein Vertrag unterschrieben werden. Jemand will das verhindern.",
            companions = listOf("aurel", "kaelen"),
        ),
        StoryTemplate(
            "frost", "Die Spur im Schnee", "❄️", "Horror", "Kalt · beklemmend", listOf("Horror", "Survival"),
            "Die Mondfrostmark, drei Tage von der nächsten Hütte entfernt. Die Spuren, denen ihr folgt, werden größer, je länger ihr ihnen folgt. Brann sagt, ihr solltet umkehren. Dann sagt er nichts mehr, weil irgendwo im Wald ein Schneeklößchen kichert.",
            companions = listOf("brann"),
        ),
        StoryTemplate(
            "jahrmarkt", "Der Jahrmarkt der Totenbeschwörer", "🎪", "Schwarzer Humor", "Grotesk · bunt", listOf("Humor", "Horror", "Flirt"),
            "Skelette jonglieren Köpfe, ein halb verwester Seiltänzer verliert bei jedem Schritt etwas Würde. Vex bietet dir einen Vertrag an: Sie sagt dir deine Zukunft voraus – für einen 'kleinen Gefallen'. Pim hat inzwischen etwas Glänzendes vom Wahrsagezelt geklaut.",
            companions = listOf("vex", "pim"), village = "SKRUPELLOS",
        ),
        StoryTemplate(
            "lehrjahre", "Lehrjahre in der Aschemark", "⚒️", "Slice of Life", "Warm · lehrreich", listOf("Mentoring", "Gemütlich"),
            "Meister Harrik nimmt dich als Lehrling. Die Schmiede ist heiß, das Steinbier kalt, die Lektionen hart. Und irgendwo in seinem Lager liegt ein halbfertiges Meisterstück, über das er nicht reden will.",
            companions = listOf("harrik"), village = "SKRUPEL",
        ),
        StoryTemplate(
            "hafen", "Piratenhafen Schwarzwasser", "🏴‍☠️", "Abenteuer", "Laut · verwegen", listOf("Abenteuer", "Humor"),
            "Ein Hafen, in dem jeder jemandem Geld schuldet – meistens Mirelle. Juna hat ein Lied über den falschen Kapitän gesungen, und jetzt hängt ein Kopfgeld über euch beiden. Ein Schiff legt bei Sonnenaufgang ab.",
            companions = listOf("juna", "mirelle"), village = "SKRUPELLOS",
        ),
        StoryTemplate(
            "abend", "Ein ruhiger Abend", "🍵", "Gemütlich", "Ruhig · nah", listOf("Gemütlich", "Zuneigung"),
            "Regen auf dem Dach, Feuer im Ofen, Sorrel hat Tee aufgesetzt und weigert sich, dich gehen zu lassen, bevor du gegessen hast. Kein Abenteuer heute. Nur Gespräche – und vielleicht ein Geheimnis, das beim zweiten Becher herauskommt.",
            companions = listOf("sorrel"),
        ),
        StoryTemplate(
            "pim", "Pims großer Tausch", "✨", "Abenteuer", "Niedlich · chaotisch", listOf("Humor", "Freundschaft"),
            "Pim hat etwas getauscht. Pim weiß nicht genau, was. Es ist warm, es summt, und seit gestern folgt euch eine Prozession sehr wütender Feen durch den Flüsterwald.",
            companions = listOf("pim", "juna"),
        ),
    )

    fun companion(id: String) = COMPANIONS.firstOrNull { it.id == id }
}
