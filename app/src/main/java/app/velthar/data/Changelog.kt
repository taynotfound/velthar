package app.velthar.data

/**
 * What a version brought, in the player's words: shown once after an update ("what's new") and any time from
 * System → Updates. The newest entry comes first. A release without an entry simply shows no popup.
 */
object Changelog {
    class Section(val title: String, val points: List<String>)
    class Entry(val version: String, val title: String, val intro: String, val sections: List<Section>, val notes: List<String>)

    val ENTRIES: List<Entry> get() = listOf(
        Entry(
            "0.32.0", tr("Hört gut zu", "All ears"),
            tr("Velthar versteht dich jetzt selbst, und seine Leute haben richtige Namen.", "Velthar now understands you itself, and its people have real names."),
            listOf(Section(tr("🎙️ Neu", "🎙️ New"), listOf(
                tr("Eigenes Zuhören: Anrufe, freihändige Gespräche und das Mikrofon im Chat gehen ohne Googles Diktierfenster. Du redest einfach los, eine Pause beendet deinen Satz, und der Ton verlässt dein Handy nicht. Einmal laden unter Einstellungen → Klang oder beim ersten Gespräch.", "Listening of its own: calls, hands-free talks and the microphone in the chat work without Google's dictation window. You simply talk, a pause ends your turn, and the sound never leaves your phone. Download it once under Settings → Sound or at your first talk."),
                tr("Neue Namen: Velthars Figuren und Dorfbewohner heißen jetzt wie echte Menschen aus aller Welt, von den Wikingern bis Hawaii. Deine bisherigen Figuren fragst du selbst, ob sie mitmachen.", "New names: Velthar's characters and villagers are now called like real people from all over the world, from the Vikings to Hawaii. Whether the ones you already have join in is up to you."),
                tr("Pim ist endlich ein Knabberwicht: moosgrünes Fell, große Ohren und eine Tasche voller Knöpfe, im Dorf und im Videoanruf.", "Pim is a nibblewight at last: mossy fur, big ears and a pouch full of buttons, in the village and in video calls."),
                tr("Lückenbüßer: das Kartenspiel für schlechten Humor. Füll die Lücke mit der unmöglichsten Karte, mit deinen Leuten oder mit Freunden an einem Handy. Ab 18 gibt es auch derbe Karten.", "Gap Fillers: the card game for bad humour. Fill the gap with the most impossible card, with your people or with friends round one phone. Adults get rude cards, too."),
                tr("Seelenschutz: Wer in einem Abenteuer seine Seele schützen lässt, wird nach dem Tod neu geboren, du genauso wie die anderen. Es hält einmal, und es kostet etwas.", "Protected souls: whoever has their soul protected in an adventure is born again after death, you as well as the others. It holds once, and it costs something."),
                tr("Untaten gelingen auch mal, ohne dass sofort jemand um die Ecke kommt, und niemand hält dir danach eine Predigt.", "Misdeeds can succeed without somebody turning the corner at once, and nobody preaches at you afterwards."),
                tr("Velthar fragt jetzt, wie alt du bist, und richtet sich danach: Ton, Gefahr und Themen.", "Velthar now asks how old you are and follows that: tone, danger and themes."),
                tr("Jedes Dorf baut anders: Langhäuser, Lehmstädte mit Dachterrassen, Säulenhöfe, runde Steinhäuser und mehr, je nachdem, wer dort lebt.", "Every village builds in its own way: longhouses, clay towns with roof terraces, columned courts, round stone houses and more, depending on who lives there."),
                tr("Ab 18: Strip-Poker, erzählt statt gezeigt, und „Nicht rot werden“, ein Spiel um Blicke und Sprüche. Aufhören darf jeder jederzeit.", "18+: strip poker, told instead of shown, and “Don't blush”, a game of looks and lines. Anybody may stop at any time."),
                tr("Deine Leute merken sich, wer beim Spielen gewonnen hat, wollen Revanche und fragen von selbst, wenn ihnen nach einer Runde ist.", "Your people remember who won, want a rematch and ask you themselves when they feel like a round."),
                tr("Schamgefühl: Manche werden schnell rot, andere nie. Vertrautheit macht es leichter, und im Editor kannst du es einstellen.", "A sense of shame: some blush easily, others never. Getting close makes it easier, and you can set it in the editor."),
                tr("Ausrüstung zum Anlegen: Kopf, Körper, Hände, Füße, Waffe, Schild und Schmuck. Man sieht sie in 3D, der Erzähler kennt sie, und das passende Stück hilft beim Würfeln.", "Gear to put on: head, body, hands, feet, weapon, shield and jewellery. You see it in 3D, the narrator knows of it, and the right piece helps your dice."),
                tr("Körperschmuck: Tattoos, Piercings, Narben, Nähte, Kriegsbemalung, Augenklappe, Metallarm und mehr, für dich und deine Leute, im Dorf wie im Videoanruf.", "Body art: tattoos, piercings, scars, stitches, war paint, an eyepatch, a metal arm and more, for you and your people, in the village and in video calls."),
                tr("Deine Leute ziehen sich selbst um: nach Wetter, Fest und Geschmack. Was du ihnen aussuchst, tragen sie, und wer es nicht mag, sagt es. Im Kleiderschrank lässt es sich abschalten.", "Your people dress themselves: by weather, feast and taste. What you pick for them they wear, and whoever dislikes it says so. You can turn it off in the wardrobe."),
                tr("Bösewichte, die es ernst meinen: Jedes längere Abenteuer hat jemanden mit einem eigenen Plan, der weiterläuft, auch wenn du wegsiehst. Wer entkommt, erkennt dich wieder. Wie grausam es wird, bestimmt dein Alter und dein Regler für Gewalt.", "Villains who mean it: every longer adventure has somebody with a plan of their own that goes on even while you look away. Whoever escapes will know you again. How cruel it gets depends on your age and your violence setting."),
                tr("Mehrspieler: Stell ein, wie sehr du die anderen magst, von Erzfeind bis durch dick und dünn. Wenn du willst, spielt der Erzähler im gemeinsamen Abenteuer damit.", "Multiplayer: set how much you like the others, from arch enemy to through thick and thin. If you wish, the narrator plays with it in the shared adventure."),
                tr("Blut in 3D, aber anders: mit Herzchen, als Marmelade samt Gummibärchen, verkehrt herum aus dem Dunkeln oder als Würfel. Nur wenn du Blut eingeschaltet hast, Organe erst ab 18.", "Blood in 3D, but different: with little hearts, as jam with jelly bears, the wrong way up out of the dark, or as cubes. Only if you switched blood on, organs only for adults."),
                tr("Über 170 Sprachen: Deine Begleiter können wirklich Französisch, Koreanisch, Zulu oder Elbisch sprechen, mit Übersetzung dahinter. 31 davon haben eine eigene Stimme, die du bei Bedarf lädst (Begleiter bearbeiten → Stimme).", "More than 170 languages: your companions can really speak French, Korean, Zulu or Elvish, with a translation behind it. 31 of them have a voice of their own that you download when you need it (edit companion → Voice)."),
                tr("Pim sieht jetzt viel flauschiger aus und wühlt gern im Beutel.", "Pim is much fluffier now and likes to rummage in the pouch."),
                tr("Markthalle: Versteigere Fundstücke zehn Tage lang an andere Spieler, für ganz normale Münzen. Wirst du überboten, kommen deine Münzen von selbst zurück.", "Market hall: auction your finds to other players for ten days, for ordinary coins. If you are outbid, your coins come back by themselves."),
                tr("Bilder gehen jetzt sofort: Solange kein Bildmodell auf dem Handy liegt, malt der Server. Auf starken Handys lädt das Modell einmal von selbst im WLAN.", "Pictures work right away: as long as there is no picture model on the phone, the server paints. On strong phones the model loads once by itself over Wi-Fi."),
                tr("Kommt ihr euch nah, erzählt auch die Haut: Narben, Tattoos und Piercings haben ihre Geschichte. Und wer sich schämt, wird im Lauf des Abends mutiger, auch in Abenteuern.", "Close up, skin tells stories, too: scars, tattoos and piercings have theirs. And whoever is shy grows braver over the evening, in adventures as well."),
                tr("Ab 18: Frag jemanden, der dir nahesteht, nach einem Tagtraum, in dem du vorkommst. Schüchterne geraten ins Stocken, andere gar nicht. Was daraus wird, entscheidet ihr.", "18+: ask somebody close to you for a daydream with you in it. The shy ones stumble over it, others don't at all. What comes of it is up to the two of you."),
                tr("Ab 18: Der Morgen danach ist bei jeder Figur anders, und am Lagerfeuer wird der eine rot, während die andere laut sagt, was alle denken.", "18+: the morning after is different with everyone, and by the fire one of them blushes while another says out loud what they all think."),
                tr("Ab 18: Auch unterwegs in Abenteuern kannst du nach einem Tagtraum fragen. Und wer dich von sich aus einlädt, tut es jetzt auf eigene Art.", "18+: on the road in adventures, too, you can ask for a daydream. And whoever invites you on their own now does it in their own way."),
                tr("Willst du im Pen-&-Paper-Modus spielen? Ja, ein wenig oder nein: Mit „Ja“ bekommst du einen eigenen Bogen mit Funken, Anspannung, Zuständen, Unheil, Schwüren und Schicksalskarten. „Ein wenig“ ist das Würfeln von früher, „Nein“ kommt ganz ohne Regeln aus.", "Do you want to play in pen & paper mode? Yes, a little or no: “Yes” gives you a sheet of your own with sparks, strain, conditions, doom, vows and fate cards. “A little” is the dice as before, “No” does without any rules."),
                tr("Beim Einladen kannst du jetzt alle Abende und Rollenspiele auf einen Blick sehen, statt sie einzeln durchzublättern. ♥ passt zu euch beiden, ✓ kennt ihr schon.", "When inviting somebody you can now see all evenings and role plays at a glance instead of leafing through them. ♥ suits you both, ✓ you have done before."),
                tr("Ab 18: Seid ihr euch nah, versteht das Spiel jetzt auch „Hör auf“, „Ich will das nicht“ oder „Das geht mir zu weit“ als Stopp und „langsamer“ oder „nicht so fest“ als Bremse.", "From 18: while you are close, the game now also takes “stop it”, “I don't want this” or “this is too much” as a stop, and “slower” or “not so hard” as a brake."),
                tr("Ab 18: Ein Lächeln auf den Lippen, ein Pfeil im Schenkel oder ein umarmter Baum löst keine Liebesszene mehr aus.", "From 18: a smile on somebody's lips, an arrow in a thigh or a hugged tree no longer starts a love scene."),
                tr("Ab 18: In der Chronik siehst du jetzt, was du über die Vorlieben einer Figur herausgefunden hast. Der Rest zeigt sich an euren Abenden.", "From 18: the chronicle now shows what you found out about a companion's tastes. The rest shows on your evenings."),
                tr("Ab 18: Eine Liebesszene endet nicht mehr mittendrin, nur weil du „danach“ oder „außer Atem“ schreibst.", "From 18: a love scene no longer ends halfway just because you write “out of breath” or go straight on."),
                tr("Ab 18: In Abenteuern spielt der Ort jetzt mit, vom schwankenden Schiff bis zum Heuboden, und die Figur kommt darauf zurück, was ihr vorhin zusammen gewagt habt.", "From 18: in adventures the place now plays along, from the swaying ship to the hayloft, and your companion comes back to what the two of you dared before."),
                tr("Ab 18: Vier neue Vorlieben zum Ankreuzen: Blickkontakt, langsames Ausziehen, warten müssen, Bisse und Kratzer. Auch die Figuren haben dazu ihre eigene Meinung.", "From 18: four new tastes to tick: eye contact, undressing slowly, being made to wait, bites and scratches. The companions have their own opinion on them, too."),
                tr("Ab 18: „Das Menü für zwei“ bei den Rollenspielen. Du stellst drei Gänge zusammen, und der Abend geht wirklich von einem zum nächsten.", "From 18: “The menu for two” among the role plays. You put together three courses, and the evening really goes from one to the next."),
                tr("Ab 18: Acht neue Wünsche für zärtliche Szenen, von „Unter die Sterne“ über „Handschuhe“ bis „In meinen Armen“.", "From 18: eight new wishes for tender scenes, from “Under the stars” and “Gloves” to “In my arms”."),
                tr("Pen & Paper auch mit Freunden: Jeder wählt für sich, mit „Ja“ hast du auch im gemeinsamen Abenteuer einen Bogen. Das Unheil gehört dann euch allen.", "Pen & paper with friends, too: everybody chooses for themselves, and with “Yes” you have a sheet in a shared adventure as well. The doom belongs to all of you."),
                tr("Zärtliche Szenen im Abenteuer gehören euch: Kein Würfel, keine Karte und kein Unheil platzt hinein, und Nähe hilft sogar gegen Anspannung.", "Tender scenes in an adventure belong to the two of you: no dice, no card and no doom barges in, and being close even helps against strain."),
                tr("Drei neue Welten mit je einem Abenteuer: die Bruchkante, wo Schiffe fliegen, solange ihre Glocke klingt; der Schlund, in den jeder hinunterkommt und aus dem niemand umsonst heraufkommt; und der Himmelsgrund, wo beides aufeinandertrifft.", "Three new worlds with an adventure each: Breakedge, where ships fly as long as their bell rings; the Maw, which anyone can climb down into and nobody leaves for free; and Skyground, where the two meet."),
                tr("Velthar ist voller geworden: neue Völker, Bräuche und Merkwürdigkeiten laufen dir unterwegs über den Weg, von den Fuchsadvokaten bis zum Gott, der gekündigt hat.", "Velthar has filled up: new peoples, customs and oddities cross your path, from the fox attorneys to the god who handed in his notice."),
                tr("Ab 18: Kommst du im Abenteuer nach einer Stunde zu zweit zurück, merken es die anderen, jeder auf seine Art.", "18+: come back in an adventure after an hour for two, and the others notice, each in their own way."),
                tr("Bittest du in einem Brief um eine schriftliche Antwort, bekommst du auch eine.", "Ask for a written answer in a letter, and you will get one."),
                tr("Ab 18: drei neue Rollenspiele für zwei. Ein verbotenes Buch zum Vorlesen, eine Auktion, bei der nur Versprechen zählen, und ein Lastenkorb, der zwischen zwei Stockwerken hängen bleibt.", "18+: three new role plays for two. A forbidden book to read aloud, an auction where only promises count, and a hoist that gets stuck between two floors."),
                tr("„Nicht rot werden“ hat zwölf neue Sprüche, von lieb bis heiß.", "“Don't blush” has twelve new lines, from sweet to hot."),
                tr("Sechs neue Sticker-Motive: Knabberwicht, Geist, Fuchs, Schleim, Beißtruhe und Schädel, jeweils in zwölf Stimmungen.", "Six new sticker motifs: nibblewight, ghost, fox, slime, biting chest and skull, each in twelve moods."),
                tr("Eigene GIFs: Jedes gibt es genau einmal, von gewöhnlich bis legendär. Verschicke sie oder bring sie in die Markthalle.", "GIFs of your own: each exists exactly once, from common to legendary. Send them or take them to the market hall."),
                tr("Story-Hub: Teile deine selbst erfundenen Abenteuer mit anderen und spiel ihre. Im Menü der Geschichte unter „Teilen & freigeben“ entscheidest du auch, ob das Velthar-Team daraus Lieder, Filme, Comics oder Romane machen darf. Beides lässt sich jederzeit zurücknehmen.", "Story hub: share the adventures you made up and play those of others. Under \"Share & release\" in the story's menu you also decide whether the Velthar team may make songs, films, comics or novels from it. Both can be taken back at any time."),
                tr("Kulte: drei ausgewürfelte, frei erfundene Bünde mit Ritual, Gruß und Geheimnis. Manche deiner Leute sind heimlich dabei und werben um dich. Tritt ein, steig auf oder geh der Sache nach. Alles unter Welt → Kulte, dort auch abschaltbar.", "Cults: three fellowships, rolled by dice and entirely made up, with a rite, a greeting and a secret. Some of your people secretly belong and try to win you over. Join, rise or look into it. All under World → Cults, where you can turn it off, too."),
                tr("Jedes Spiel erklärt sich kurz, grausam, niedlich oder flirtend. Zwei Tonarten lassen sich mischen.", "Every game explains itself in brief: grim, cute or flirty. Two voices can be mixed."),
            )), Section(tr("🔧 Behoben", "🔧 Fixed"), listOf(
                tr("Zehn Gesichter und die anderen Tischspiele reden Englisch, wenn das Spiel auf Englisch steht.", "Ten Faces and the other table games speak English when the game is set to English."),
            ))),
            listOf(tr("Nach dem Laden wird deine Sprache auf dem Handy verstanden. Auf sehr alten Geräten hört weiter Android zu.", "Once downloaded, your speech is understood on the phone. On very old devices Android keeps listening.")),
        ),
        Entry(
            "0.31.0", tr("Vor Gericht", "In court"),
            tr("Diesmal zählt, was du sagst und wie du es sagst.", "This time it counts what you say and how you say it."),
            listOf(Section(tr("⚖️ Neu", "⚖️ New"), listOf(
                tr("Vor Gericht: Wer hat die Festtorte gegessen? Verteidige oder klag an, in deinen eigenen Worten, mit Beweisstücken, Zeugen und einem Einspruch. Drei Geschworene wollen überzeugt werden. Eigene Anklagen gehen auch.", "In court: who ate the festival cake? Defend or accuse, in your own words, with exhibits, witnesses and an objection. Three jurors want to be convinced. Charges of your own work, too."),
                tr("Gesandtschaft: Zwei Orte streiten, und du vermittelst. Unter vier Augen erfährst du, worum es wirklich geht, und deinen Vertrag findest du später im Rathaus und in der Zeitung wieder.", "The embassy: two places have fallen out, and you go between them. In private you learn what it is really about, and your treaty later hangs in the town hall and makes the paper."),
                tr("Ab 18: die neue Stufe „Sinnlich“ (System → Grenzen). Liebesszenen werden ausgespielt statt abgeblendet, mit Gefühl und ohne explizit zu werden, und jede Figur liebt auf ihre eigene Art. Tempo, Länge, Stimmung, Wortwahl, wie du bist, was du magst und was nie vorkommen soll, sagst du vorher, auf Wunsch für jede Figur anders. „Explizite Szenen“ gehen nur mit einem Modell, das sie erlaubt, oder über den Server nach persönlicher Freigabe. Dazu vierzehn Abenteuer ab 18, Rollenspiele zu zweit (auch selbst geschriebene, viele mit Rollentausch), Wahrheit oder Pflicht, zwei Würfel, der Wunschkrug, Liebesbriefe, die beantwortet werden, kleine Regie-Knöpfe für laufende Szenen, Verabredungen mit Vorfreude („Heute Abend bei dir?“), auf die du dich heimlich vorbereiten kannst, „Nähe & Grenzen“ im Steckbrief, „Weißt du noch?“ in der Chronik, Träume voller Sehnsucht, und nach einer besonderen Nacht merkt man es der Figur am nächsten Tag an, oder es liegt ein Zettel auf dem Kissen. Eure Briefe sammelt die Chronik. Beim ersten Start fragt die App einmal, ob du 18 oder älter bist.", "For adults: the new level “Sensual” (System → limits). Love scenes are played out instead of fading to black, with feeling and without getting explicit. “Explicit scenes” only work with a model that allows them, or on the server once approved in person. Pace, length, mood, words, how you are made, what you like and what must never happen are yours to say beforehand, for each companion differently if you like. Plus fourteen adventures for adults, role plays for two (your own, too, and many with swapped roles), truth or dare, two dice, the wishing jar, love letters that get an answer, small buttons to direct a scene, evenings to look forward to (“Tonight, your place?”) and to get ready for in secret, “Closeness & limits” in the profile, “Do you remember?” in the chronicle, dreams full of longing, and after a special night you can tell the next day, or there is a note on the pillow. The chronicle keeps your letters. On first start the app asks once whether you are 18 or older."),
                tr("Zusammen ausgehen: Nachtmarkt, Boot, Tanzen oder die Loge im Theater. Du suchst den Ort aus, und unterwegs passiert etwas, das keiner geplant hat.", "Go out together: night market, boat, dancing or a box at the theatre. You pick the place, and on the way something happens that nobody planned."),
                tr("Dialekte und Akzente: Lass eine Figur berlinern, bairisch grummeln oder mit französischem Akzent flirten, von einem Hauch bis kräftig. Beim Bearbeiten unter „Stimme“.", "Dialects and accents: let somebody talk Scottish, drawl like the South or flirt with a French accent, from a touch to strong. When editing them, under “Voice”."),
                tr("Brettspiele: Schach, Dame, Raus mit dir (bis zu viert), Backgammon, Mühle, Sternhalma und Vier in einer Reihe gegen deine Leute, von locker bis ehrgeizig. Kostet keine Nachrichten und geht ohne Netz.", "Board games: chess, draughts, ludo (up to four), backgammon, nine men’s morris, star halma and four in a row against your people, from easy-going to ambitious. Costs no messages and works without a net."),
                tr("Die Welt vergisst nichts mehr: Wer in einem Abenteuer stirbt, bleibt tot, was abbrennt, bleibt eine Ruine, und Gelöstes ist gelöst, auch in der Fortsetzung und in anderen Abenteuern derselben Welt. Im Tagebuch steht es unter „Was feststeht“; stimmt etwas nicht, streichst du es dort.", "The world no longer forgets: whoever dies in an adventure stays dead, what burns down stays a ruin, and what is solved stays solved, in the sequel and in other adventures of the same world, too. The journal lists it under “What is settled”; if something is wrong, strike it out there."),
                tr("Der Wecker ist neu: alle Wecker auf einen Blick, zum Ändern antippen, mit Anlass („Zahnarzt um neun“), eigener Schlummerzeit, nur Vibration und einer Probe. Wer dich zum dritten Mal wecken muss, wird deutlicher.", "The alarm is new: all alarms at a glance, tap one to change it, with a reason (“Dentist at nine”), your own snooze time, vibration only and a try-out. Whoever has to wake you a third time gets more insistent."),
                tr("Eigener Kopf: Deine Leute wollen dir nicht mehr gefallen. Ein Nein bleibt auch beim dritten Bitten ein Nein, sie sagen ihre Meinung zuerst und nehmen sie nicht zurück, und Schmeicheln bringt kaum noch Zuneigung. Auch wenn es knistert, haben sie eigene Wünsche und ein eigenes Tempo, und nach einem Streit hilft kein Kuss. Ein Abend zu zweit nimmt jedes Mal eine andere Wendung und klingt noch ein paar Tage nach. Auch leise Gesten wie ein Arm um die Schulter werden jetzt verstanden. Bevor etwas geschieht, darf es lange knistern, und was ihr euch „fürs nächste Mal“ sagt, wird behalten. Hast du einmal gestoppt, fragt die Figur beim nächsten Mal zuerst. Und danach ist jede anders: die eine wird still, die andere behauptet, gleich aufzustehen. In Abenteuern spielen der Ort und das Überstandene mit. Und wer sich wörtlich wiederholt, denkt still noch einmal nach. In der Regie kannst du Wünsche wie „Langsamer“ oder „Flüstern“ für die ganze Szene anpinnen. In der Gruppe bleibt ein zarter Moment einer, auch wenn die anderen dazwischenreden. Fragst du mittendrin etwas, bekommst du eine echte Antwort, die nur diese Figur geben kann. Sagt jemand „Morgen gehe ich zum Nordgrat“, erzählt er dir am nächsten Tag, wie es war. Dazu drei neue Abenteuer ab 18: ein steckender Hotelaufzug, der zehnte gemeinsame Herbst und ein Verhör mit vertauschten Stühlen. Und der Erzähler hält sich genauer an den Einstieg und schickt euch nicht mehr weiter, wenn ihr gerade zu zweit seid. Ein Safeword könnt ihr jetzt auch direkt im Gespräch ausmachen („Unser Safeword ist Mango“); es hält sofort an, und es gilt für beide. Hat die Figur es gesagt, weiß sie das beim nächsten Mal noch. Vier neue Rollenspiele: „Ich bin du“, „Versöhnung“, „Die Generalprobe“ und „Der falsche Tisch“. Und sieben neue Verabredungen, von „In den Zirkus“ bis „Eingeschneit“. Figuren wechseln in ihren Gesten nicht mehr zwischen „ich“ und „sie“. Hast du nicht angegeben, ob du Mann oder Frau bist, nennt dich niemand mehr „mein Lieber“ oder „ein Mann wie du“. Am Lagerfeuer hält immer jemand dagegen, und im Abenteuer macht nicht jeder alles mit.", "A mind of their own: your people no longer try to please you. A no is still a no the third time you beg, they say what they think first and don't take it back, and flattery hardly wins affection any more. Even when things get close they have wishes and a pace of their own, and a kiss does not mend a quarrel. An evening for two takes a different turn each time and lingers for a few days. Quiet gestures such as an arm around you are understood now, too. Before anything happens, the air may crackle for a long while, and what you two say about “next time” is remembered. If you stopped once, they ask first the next time. And afterwards everybody is different: one goes quiet, another claims to be getting up any moment. In adventures the place and what you have been through play along. And whoever repeats themselves word for word quietly thinks again. When directing you can pin wishes like “Slower” or “Whisper” for the whole scene. In a group a tender moment stays one even when the others chime in. Ask something in the middle of it and you get a real answer only they could give. If somebody says “Tomorrow I will ride to the north ridge”, they tell you the next day how it went. Plus three new adventures for adults: a stuck hotel lift, the tenth autumn together and an interrogation with the chairs swapped. And the narrator keeps closer to how a tale begins and no longer sends you on while the two of you are close. You can now agree on a safeword right in the talk (“our safeword is mango”); it stops at once, and it holds for both of you. If they said it, they still know the next time. Four new role plays: “I am you”, “Making up”, “The dress rehearsal” and “The wrong table”. And seven new evenings out, from “To the circus” to “Snowed in”. Companions no longer switch between “I” and “she” in their gestures. If you haven’t said whether you are a man or a woman, nobody calls you “my good man” or “a man like you” any more. Around the fire somebody always holds out, and on an adventure not everybody goes along with everything."),
                tr("Tiere werden klüger: Sie haben Hunger, sind müde oder ausgetobt, lernen Kommandos erst durchs Üben, merken, wenn es dir schlecht geht, und kennen ihren Menschen. Der erfährt auch, was ihr zwei getrieben habt.", "Animals got smarter: they are hungry, tired or worn out, learn commands only by practice, notice when you feel low, and know their person. Who also hears what the two of you have been up to."),
                tr("Kleine Szenen finden ihr Ende: Rollenspiele, Verabredungen und der letzte Akt laufen auf ein Schlussbild zu, statt ewig weiterzugehen. Willst du mehr, sag einfach „Mach weiter“.", "Small scenes find their ending: role plays, dates and the last act head for a closing picture instead of going on forever. If you want more, just say “Keep going”."),
                tr("Erzähl anderen von deinen Abenteuern: Schreib einfach los, wie du beim Kaffeeholen an den Bogen gekommen bist. Wer nicht dabei war, hört zu, fragt nach und merkt es sich; wer dabei war, widerspricht auch mal. Anfänge findest du im Chat beim Plus.", "Tell others of your adventures: just write how you went out for coffee and came back with a bow. Those who weren't there listen, ask and remember; those who were may disagree. You find beginnings in the chat at the plus."),
                tr("Gruppenchats findest du jetzt oben unter Begleiter, mit Gesichtern und dem letzten Satz. Aus jedem Chat holst du über das Plus andere dazu.", "Group chats now sit at the top of Companions, with faces and the last words. From any chat the plus brings in others."),
                tr("In 3D kommen sich alle näher: umarmen, ankuscheln, Hände halten. Schreib es einfach, oder tipp oben auf den Knopf; am Lagerfeuer umarmen sie sich auch gegenseitig, und im Fotomodus gibt es das als Pose.", "In 3D people come closer: hugging, cuddling up, holding hands. Just write it, or tap the button at the top; round the campfire they hug each other, too, and photo mode has it as a pose."),
                tr("Filme sind besser geworden: Die Figuren tun, was dasteht, die Kamera zeigt Nähe von Nahem, und du kannst anhalten, zurückspringen (links tippen) und noch einmal schauen. „Als Film ansehen“ geht jetzt bei jeder Antwort im Chat.", "Films got better: people do what the words say, the camera shows closeness from close by, and you can pause, go back (tap on the left) and watch again. “Watch as a film” now works for every answer in a chat."),
                tr("Das Urteil gibt es als Filmszene, und die Zeitung schreibt darüber.", "The verdict plays as a film, and the paper writes about it.")))),
            listOf(tr("Haustiere denken jetzt wirklich wie Tiere, und in Gedanken wird aus dir kein fremder Kerl mehr.", "Pets now really think like animals, and nobody's thoughts turn you into some stranger any more."),
                tr("Namensschilder verdecken keine Gesichter mehr.", "Name tags no longer cover faces.")),
        ),
        Entry(
            "0.30.0", tr("Film ab", "Lights, camera"),
            tr("Das größte Update bisher: Deine Abenteuer haben Filmszenen, die Leute haben Gesichter, und du kannst mit allen noch viel mehr anstellen.", "The biggest update so far: your adventures have cutscenes, people have faces, and there is a lot more to do with all of them."),
            listOf(
                Section(tr("🎭 Reden", "🎭 Talk"), listOf(
                    tr("Videoanruf: Deine Begleiter gehen ran, wo sie gerade sind, und ihr redet laut miteinander. Der Wecker ist jetzt auch ein Anruf.", "Video calls: your companions pick up wherever they are, and you talk aloud. The alarm is a call now, too."),
                    tr("Rundfrage: Du stellst eine Frage, und bis zu sechs antworten, jeder für sich. Mit wem du willst, redest du danach weiter.", "Ask around: you ask one question and up to six answer, each on their own. Then go on talking with whomever you like."),
                    tr("Sie merken sich mehr: was du vorhast, was am Lagerfeuer war, was ihr euch versprochen habt. Vertrauliches bleibt vertraulich.", "They remember more: what you have ahead, what was said round the fire, what you promised each other. What is told in confidence stays there."),
                    tr("Zaubersprüche lernst du im Gespräch, Briefe kannst du selbst schreiben, und wer spät nachts Gute Nacht sagt, darf vielleicht mit in einen Traum.", "You learn spells by talking, you can write letters yourself, and whoever says good night late may be let into a dream."),
                    tr("Haustiere ziehen mit ein: Hat eine Figur ein Tier, wird es gleich ein eigener Begleiter, mit dem du schreiben und losziehen kannst.", "Pets move in, too: if a character has an animal, it becomes a companion of its own right away, to text and to travel with."))),
                Section(tr("📖 Abenteuer", "📖 Adventures"), listOf(
                    tr("Filmszenen: Neue Akte, der Anfang und das Ende laufen als kurzer Film, und jede Seite kannst du dir ansehen.", "Cutscenes: new acts, the beginning and the end play as a short film, and you can watch any page."),
                    tr("Der Fall: Ein Krimiabend mit deinen Leuten. Verhör fünf Verdächtige, durchsuch das Haus, spann rote Fäden und klag an. Wer es war, wechselt.", "The case: an evening of crime with your people. Question five suspects, search the house, tie red threads and accuse. Who did it changes."),
                    tr("Der große Coup: Plant zu fünft einen Raubzug über dem Grundriss, streitet euch, und zieht ihn durch, bevor der Alarm losgeht.", "The big job: the five of you plan a burglary over the blueprint, argue, and pull it off before the alarm goes."),
                    tr("Du erzählst: Diesmal bist du der Erzähler, und dein Begleiter muss dein Abenteuer bestehen.", "You tell the tale: this time you are the narrator, and your companion has to survive your adventure."),
                    tr("Riskante Schritte werden gewürfelt. Abenteuer haben ein richtiges Ende, eine Fortsetzung und „Was wäre, wenn“ für jede Seite.", "Risky moves are rolled for. Adventures have a proper ending, a sequel and a \"what if\" for every page."),
                    tr("Lausche, was zwei Begleiter untereinander reden, oder lies eine Seite mit ihren Augen. Tote kannst du zurückholen, zu einem Preis.", "Listen in on what two companions say among themselves, or read a page through their eyes. The dead can be brought back, at a price."),
                    tr("Als gedrucktes Buch (PDF), als Hörspiel mit verteilten Stimmen und mit Freunden.", "As a printed book (PDF), as a radio play with parts, and with friends."))),
                Section(tr("🎲 Spielen", "🎲 Play"), listOf(
                    tr("Werwolf am Feuer: Frag herum, wer mitspielt. Einmal einladen kostet eine Nachricht, egal wie viele.", "Werewolf round the fire: ask who wants to play. Inviting costs one message, however many you ask."),
                    tr("Dazu Mäxchen, Zwei Wahrheiten und eine Lüge und Zehn Gesichter", "Plus Mäxchen, two truths and a lie, and ten faces"))),
                Section(tr("🏘️ Die 3D-Welt", "🏘️ The 3D world"), listOf(
                    tr("Richtige modellierte Figuren mit Gesichtern, die lächeln, schmollen und die Lippen bewegen. Und ein Ladebild statt Schwarz.", "Real modelled figures with faces that smile, sulk and move their lips. And a loading picture instead of black."),
                    tr("Tiere, die du streicheln kannst, Feste, Klänge der Stadt und eigene Häuser für jede Welt.", "Animals to stroke, feasts, the sounds of the town and buildings of its own for every world."),
                    tr("Steig in dein Abenteuer hinein: Die Szene der Seite steht um dich herum, und du redest dort mit allen.", "Step into your adventure: the scene of the page stands around you, and you talk to everybody there."))),
                Section(tr("📔 Dein Leben", "📔 Your life"), listOf(
                    tr("Das Lebensbuch: Ein Begleiter führt deinen Monat, mit Kassenbons, Küche, Zielen und Trainingstagebuch.", "The life book: a companion keeps your month, with receipts, kitchen, goals and a training diary."))),
            ),
            listOf(
                tr("Jeden Tag hast du mindestens 40 Nachrichten frei.", "You have at least 40 free messages every day."),
                tr("Vieles ist neu und auf echten Handys noch wenig erprobt. Hakt etwas, schreib es uns über das Feedback.", "A lot is new and has seen few real phones so far. If something is stuck, tell us through the feedback."),
                tr("Chats, Münzen und Spielstände bleiben.", "Chats, coins and saves stay as they are."),
            ),
        ),
        Entry(
            "0.29.0", tr("Hinein in die Stadt", "Into the town"),
            tr("Bisher hast du über Dörfer und Städte gelesen. Jetzt läufst du hinein: zu Fuß, in 3D, mit Begleitung, und alle Erwachsenen dort haben etwas zu sagen.", "So far you read about villages and cities. Now you walk in: on foot, in 3D, with company, and every grown-up there has something to say."),
            listOf(
                Section(tr("🏘️ Dörfer und Städte", "🏘️ Villages and cities"), listOf(
                    tr("Im Rathaus hängt die Karte. Tippe auf ein Dorf oder eine Stadt, geh in die Häuser und lern Leute kennen. Umsehen kostet nichts.", "The map hangs in the town hall. Tap a village or a city, step into the houses and meet people. Looking around is free."),
                    tr("Ein Knopf wechselt in die dritte Person: Daumen zum Laufen, Finger zum Umsehen. Mit Licht, Nebel, Spiegelungen und dem Wetter der Jahreszeit.", "One button switches to third person: a thumb to walk, a finger to look around. With light, mist, reflections and the weather of the season."),
                    tr("Händler verkaufen dir ihre Waren für Münzen. Und die 3D-Welt gibt es auch als Anime, Pixel-Art oder Spielzeug.", "Traders sell you their goods for coins. And the 3D world also comes as anime, pixel art or toys."))),
                Section(tr("💬 Reden und Abenteuer", "💬 Talk and adventure"), listOf(
                    tr("Wer Hilfe braucht, hat ein ganzes Textabenteuer für dich, oder einen kleinen Auftrag zu Fuß gegen Münzen.", "Whoever needs help has a whole text adventure for you, or a small errand on foot for coins."),
                    tr("Nimm jemanden mit: Die Figur läuft neben dir her, sagt ihre Meinung zum Ort und spielt in den Szenen mit.", "Take someone along: they walk beside you, say what they think of the place and take part in the scenes."),
                    tr("Die Leute vergessen dich nicht. Wer in deinem Abenteuer vorkam, begrüßt dich danach entsprechend.", "People don't forget you. Whoever appeared in your adventure greets you accordingly."),
                    tr("Geschichten schreibt jetzt meist ein stärkerer Erzähler. Gesprochenes ist farbig, und dein Gegenüber steht mit im Bild.", "Stories are now mostly written by a stronger narrator. Spoken words are coloured, and whoever you talk to stands in the picture."))),
                Section(tr("📷 Fotos, Sticker, Zeitung", "📷 Photos, stickers, paper"), listOf(
                    tr("Zeig deinen Begleitern im Chat ein Foto. Sie sehen es sich an und haben eine Meinung dazu.", "Show your companions a photo in the chat. They look at it and have an opinion."),
                    tr("Zufällige Sticker für Galerie, WhatsApp und Telegram. Was du erlebst, wird von selbst zum Sticker.", "Random stickers for your gallery, WhatsApp and Telegram. What you live through becomes a sticker by itself."),
                    tr("Der Velthar-Bote macht aus dem Klatsch deiner Stadt eine richtige Zeitung. Keine Teekanne ist sicher.", "The Velthar Courier turns your town's gossip into a proper paper. No teapot is safe."))),
            ),
            listOf(
                tr("Die 3D-Ansicht ist neu und braucht ein halbwegs aktuelles Handy. Ruckelt es, führt der Kartenknopf oben jederzeit zurück zur Karte.", "The 3D view is new and needs a reasonably recent phone. If it stutters, the map button at the top always takes you back to the map."),
                tr("Fotos aus dem Chat gehen verschlüsselt über den Velthar-Server zu Claude (Anthropic) und werden nur dort angesehen.", "Photos from the chat go encrypted through the Velthar server to Claude (Anthropic) and are only looked at there."),
                tr("Chats, Münzen und Spielstände bleiben.", "Chats, coins and saves stay as they are."),
            ),
        ),
        Entry(
            "0.28.2", tr("Eine Juna reicht", "One Juna is enough"),
            tr("Dieses Feedback war ein Fest zu lesen, danke dafür! Vor allem die Stelle, an der es plötzlich drei Junas gab und du eine davon warst. Wir haben nachgezählt und aufgeräumt.",
                "This feedback was a joy to read, thank you! Especially the part where there were suddenly three Junas and you were one of them. We did a headcount and tidied up."),
            listOf(
                Section(tr("👂 Belauschte Gespräche", "👂 Overheard talks"), listOf(
                    tr("Überzählige Junas ausgerottet. Zeigst du jemandem ein mitgehörtes Gespräch, weiß die Figur jetzt, welche Zeilen von ihr sind, und hält dich nicht mehr für sich selbst.",
                        "Eradicated the extra Junas. Show someone a talk you overheard, and they now know which lines were theirs and no longer mistake you for themselves."),
                    tr("Gedächtnislücken gestopft: Begleiter wissen noch, mit wem sie wann und wo was besprochen haben. „Das hab ich nie gesagt“ zieht nicht mehr.",
                        "Plugged the memory gaps: companions remember who they talked to, when, where and about what. “I never said that” no longer works."),
                    tr("Mitgehörtes hat jetzt Tag und Uhrzeit. Fürs Protokoll. Oder fürs Kreuzverhör.", "Overheard talks now show day and time. For the record. Or the cross-examination."))),
                Section(tr("🦉 Pip", "🦉 Pip"), listOf(
                    tr("Pip hat den Aussichtsturm gefunden. Er stand die ganze Zeit neben ihr. Sie kennt jetzt jedes Gebäude, das du bauen kannst, samt Preis und Zweck, und weiß, was bei dir schon steht.",
                        "Pip has found the lookout. It was standing next to her all along. She now knows every building you can build, its price and what it's for, and what you've already put up."))),
                Section(tr("🎒 Kleinkram", "🎒 Odds and ends"), listOf(
                    tr("Zwei Gegenstände aus der Geiselhaft am unteren Bildschirmrand befreit: Die Tasche im Chat lässt sich jetzt scrollen, auch mit dem Mausrad.",
                        "Freed two items held hostage below the edge of the screen: the bag in a chat now scrolls, with the mouse wheel too."),
                    tr("Deinem PC wird nicht mehr bei jeder Nachricht vorgeworfen, dass er ein Handy ohne Stimme ist. Fehlt beim automatischen Vorlesen die Sprachausgabe, sagt Velthar das einmal pro Start und schweigt dann würdevoll.",
                        "Your PC is no longer accused of being a voiceless phone with every message. If there is no voice for reading replies aloud, Velthar says so once per launch, then keeps a dignified silence."))),
            ),
            listOf(
                tr("Vorlesen auf dem PC: Lade unter System → Klang die natürlichen Stimmen, oder schalte dort das automatische Vorlesen aus.", "Reading aloud on a PC: download the natural voices under Settings → Sound, or turn automatic reading off there."),
                tr("Hat eine Figur sich schon in den Junas verheddert, lösch die wirren Nachrichten (lange drücken) und zeig ihr das Gespräch noch einmal.", "If a character is already tangled up in Junas, delete the muddled messages (long press) and show them the talk again."),
            ),
        ),
        Entry(
            "0.28.1", tr("Jedes neue Wort kommt an", "Every new word gets through"),
            tr("Ein kleines Update fürs Sprachenlernen: Neue Wörter verschwinden nicht mehr zwischen den Handlungen.",
                "A small update for learning languages: new words no longer disappear among the actions."),
            listOf(
                Section(tr("💬 Lernen im Chat", "💬 Learning in the chat"), listOf(
                    tr("Dein Begleiter schreibt neue Wörter jetzt in Anführungszeichen: „gracias“ heißt „danke“. Vorher standen sie oft grau und schräg da, als wären sie eine Handlung.",
                        "Your companion now puts new words in quotation marks: “gracias” means “thanks”. Before, they often appeared grey and slanted, as if they were an action."),
                    tr("Beim Vorlesen hörst du sie jetzt auch. Bisher wurden sie dann übersprungen.", "You now hear them when a reply is read aloud, too. Until now they were skipped."),
                    tr("Das gilt auch in Sprachabenteuern.", "The same goes for language adventures."))),
            ),
            listOf(
                tr("Ältere Nachrichten sehen aus wie vorher, werden aber richtig vorgelesen. Neue Antworten im selben Chat sind schon sauber.", "Older messages look the way they did, but are read aloud properly. New replies in the same chat come out right."),
            ),
        ),
        Entry(
            "0.28.0", tr("Sprachen, die sitzen", "Languages that stick"),
            tr("Sag einem Begleiter „Bring mir Italienisch bei“, und ihr lernt mitten im Gespräch: mit echten Sätzen, die wiederkommen, bevor du sie vergisst. Und beim Vorlesen klingt jetzt niemand mehr eintönig.",
                "Tell a companion \"Teach me Italian\" and you learn right in the conversation: with real sentences that return before you forget them. And nobody sounds monotonous any more when reading aloud."),
            listOf(
                Section(tr("💬 Lernen im Chat", "💬 Learning in the chat"), listOf(
                    tr("Eine Nachricht genügt: Englisch, Italienisch, Spanisch, Französisch, Russisch oder Japanisch. Beenden kannst du jederzeit über der Eingabe.", "One message is enough: Italian, Spanish, French, Russian, Japanese or German. End it any time above the input."),
                    tr("Dein Begleiter sagt einen neuen Satz in eurer Szene. Darunter steht, was jedes Wort wörtlich heißt, zum Lesen und Anhören.", "Your companion says a new sentence in your scene. Below it you see what every word literally means, to read and to hear."),
                    tr("Später sollst du ihn erkennen, zusammensetzen, sprechen und am Ende einfach selbst schreiben. Wer gerade nicht mag, redet weiter.", "Later you recognise it, put it together, say it and in the end simply write it yourself. Not in the mood? Just keep talking."),
                    tr("Jeder Satz von dir wird geprüft, bevor dein Begleiter antwortet. Steckt ein Fehler drin, steht unter der Antwort, wie man es sagt, oft mit einem geprüften Beispielsatz.", "Every sentence of yours is checked before your companion replies. If there is a mistake, the reply shows below how it's said, often with a checked example."))),
                Section(tr("🔊 Neue Stimmen", "🔊 New voices"), listOf(
                    tr("Die Stimmen haben jetzt eine echte Satzmelodie: Eine Frage klingt nach Frage, ein Punkt nach Punkt. Zehn Stimmen, offline auf dem Handy.", "The voices now have a real melody of speech: a question sounds like a question, a full stop like a full stop. Ten voices, offline on your phone."),
                    tr("Es gibt ein kleines Modell für die meisten Handys und ein großes für starke. Velthar misst, ob deins mitkommt.", "There is a small model for most phones and a big one for strong ones. Velthar measures whether yours keeps up."),
                    tr("Neu und freiwillig: Online-Stimmen von Google Gemini, Fish Audio, HeyGen oder, über deinen OpenRouter-Schlüssel, ElevenLabs. Gemini und Fish Audio flüstern sogar, wenn dein Begleiter flüstert. Ist nichts frei, spricht dein Handy.", "New and optional: online voices by Google Gemini, Fish Audio, HeyGen or, through your OpenRouter key, ElevenLabs. Gemini and Fish Audio even whisper when your companion whispers. When none is free, your phone speaks."),
                    tr("Auch Lernsprachen haben eigene Stimmen. Liest dein Begleiter vor, klingt der italienische Satz italienisch und der Rest deutsch.", "Languages you learn have voices of their own, too. When your companion reads aloud, the Italian sentence sounds Italian and the rest English."))),
                Section(tr("🧠 Damit es bleibt", "🧠 So it stays"), listOf(
                    tr("Jeder Satz kommt nach 1, 3, 7, 16 Tagen und so weiter wieder. Auch Wörter, die du früher im Chat gelernt hast.", "Every sentence returns after 1, 3, 7, 16 days and so on. Words you learned in chats earlier, too."),
                    tr("Benutzt du ihn vorher selbst, egal bei welchem Begleiter oder im Sprachabenteuer, zählt das. Münzen gibt es auch.", "Use it yourself, with any companion or in a language adventure, and it counts. Coins included."),
                    tr("Fast alle Sätze stammen von Muttersprachlern (Tatoeba), keiner von einer KI.", "Nearly all sentences come from native speakers (Tatoeba), none from an AI."))),
                Section(tr("🚦 Dein Safeword", "🚦 Your safeword"), listOf(
                    tr("Dein eigenes Safeword stoppt jetzt zuverlässig. Vorher konnte es passieren, dass ein Begleiter „Ananas“ für Obst hielt und weiterredete.", "Your own safeword now stops things reliably. Before, a companion could take \"pineapple\" for fruit and keep talking."))),
            ),
            listOf(
                tr("Die alten Stimmen laufen nicht mehr und werden vom Handy gelöscht. Lade die neuen einmal unter System → Klang; bis dahin liest die Stimme deines Handys vor.", "The old voices no longer work and are removed from your phone. Download the new ones once under Settings → Sound; until then your phone's own voice reads aloud."),
                tr("Online-Stimmen sind aus, bis du sie einschaltest: Dabei verlässt der vorgelesene Text dein Handy. Das Gratis-Kontingent teilen sich alle, mit eigenem Gemini-Schlüssel hast du deins.", "Online voices are off until you switch them on: the text read aloud leaves your phone for them. The free quota is shared by everyone, with your own Gemini key you have your own."),
                tr("Deine bisher gelernten Wörter bleiben und kommen jetzt zur Wiederholung.", "The words you have learned so far stay and now come up for review."),
            ),
        ),
        Entry(
            "0.27.1", tr("Keine Minute mehr warten", "No more waiting a minute"),
            tr("Ein kleines Update für das, was im Hintergrund läuft: Der Ersatz-Dienst hinter den Antworten war träge geworden. Jetzt ist er schnell – und fällt er doch einmal aus, merkst du es kaum.",
                "A small update for what runs in the background: the stand-in service behind the replies had become sluggish. Now it is fast – and should it fail after all, you will hardly notice."),
            listOf(
                Section(tr("⚡ Schneller", "⚡ Faster"), listOf(
                    tr("Zusammenfassungen, Quizfragen und Antwortvorschläge kommen in 1–2 Sekunden, auch wenn der erste Dienst gerade ausfällt. Vorher konnte das bis zu einer Minute dauern.",
                        "Summaries, quiz questions and reply suggestions arrive in 1–2 seconds, even when the first service is down. Before, that could take up to a minute."),
                    tr("Hängt ein Dienst, wartet die App höchstens 20 Sekunden auf ihn – und danach eine Weile gar nicht mehr.", "If a service hangs, the app waits 20 seconds for it at most – and then not at all for a while."))),
                Section(tr("🧵 Ganze Antworten", "🧵 Whole replies"), listOf(
                    tr("Antworten, die nach ein paar Buchstaben abbrechen („bä“), erreichen dich nicht mehr. Stattdessen antwortet der nächste Dienst.",
                        "Replies that break off after a few letters no longer reach you. The next service answers instead."))),
                Section(tr("🆕 Dieses Fenster", "🆕 This window"), listOf(
                    tr("Hast du eine Version übersprungen, zeigt „Neu in Velthar“ jetzt auch, was sie gebracht hat – weiter unten.", "If you skipped a version, \"New in Velthar\" now also shows what it brought – further down."))),
            ),
            listOf(
                tr("Die Beschleunigung läuft auf dem Server und wirkt schon – auch ohne dieses Update.", "The speed-up runs on the server and already works – even without this update."),
                tr("An deinen Chats, Münzen und Spielständen ändert sich nichts.", "Nothing changes about your chats, coins and saves."),
            ),
        ),
        Entry(
            "0.27.0", tr("Pip zieht ein", "Pip moves in"),
            tr("Die Dezember-Runde: schnellere Antworten, Pips Baumhaus, lebendiges Lernen und ein Kleiderschrank. Danke an alle, die getestet und geschrieben haben.",
                "The December round: faster replies, Pip's treehouse, learning that lives and a wardrobe. Thanks to everyone who tested and wrote in."),
            listOf(
                Section(tr("🦉 Pips Baumhaus", "🦉 Pip's treehouse"), listOf(
                    tr("Steht jetzt in jeder deiner Städte, gleich bei deinem Haus. Tippe darauf: Pip sagt dir, wo was ist und wie es geht.", "Now stands in each of your towns, right by your house. Tap it: Pip tells you where things are and how they work."),
                    tr("Sechs Fragen beantwortet sie sofort, auch ohne Netz. Alles andere schlägt sie nach.", "She answers six questions at once, even offline. Everything else she looks up."),
                    tr("Fragen an Pip kosten keine Freinachricht.", "Questions to Pip cost no free message."))),
                Section(tr("📚 Lebendig lernen", "📚 Learning that lives"), listOf(
                    tr("Lernen im Chat nach Vera F. Birkenbihl: Dein Begleiter bringt dir eine Sprache mitten im Gespräch bei, übersetzt Wort für Wort und ersetzt nach und nach deutsche Wörter durch die, die du schon kannst.",
                        "Learning in the chat after Vera F. Birkenbihl: your companion teaches you a language in the middle of the conversation, translates word for word and bit by bit swaps in the words you already know."),
                    tr("Du wählst den Ton: freundschaftlich, romantisch oder erotisch.", "You pick the mood: friendly, romantic or erotic."),
                    tr("Neue Themen: Konsens, BDSM-Grundlagen, Mathe, Chemie, Statik, Zeichnen, Technisches Zeichnen, Kochen.", "New topics: consent, BDSM basics, maths, chemistry, statics, drawing, technical drawing, cooking."),
                    tr("Sprachabenteuer: eine Story an einem Ort, an dem alle die Sprache sprechen.", "Language adventures: a story in a place where everyone speaks the language."),
                    tr("Belohnung: 3 Münzen pro neuem Wort, ein Tagesbonus und eine Lernserie. Zu finden in der Bibliothek unter „Lernen“.", "Reward: 3 coins per new word, a daily bonus and a learning streak. Find it in the library under \"Learn\"."))),
                Section(tr("👗 Kleiderschrank", "👗 Wardrobe"), listOf(
                    tr("In deinem Haus und im Haus jedes Begleiters: Outfits beschreiben, aufbewahren und anziehen.", "In your house and in every companion's house: describe outfits, keep them and put them on."),
                    tr("Ein Bild vom Outfit kostet Münzen – je mehr Worte und je freizügiger, desto mehr.", "A picture of the outfit costs coins – the more words and the more revealing, the more."))),
                Section(tr("⚡ Antworten", "⚡ Replies"), listOf(
                    tr("Antworten kommen in wenigen Sekunden statt nach einer Minute.", "Replies arrive in a few seconds instead of after a minute."),
                    tr("Die Gratis-Cloud antwortet wieder – kein „Alle Anbieter fehlgeschlagen“ mehr wegen eines alten Modellnamens.", "The free cloud answers again – no more \"All providers failed\" because of an old model name."),
                    tr("Abrechnungshinweise fremder Dienste landen nicht mehr als Nachricht im Chat.", "Billing notices of other services no longer land in the chat as a message."))),
                Section(tr("🎭 Im Gespräch", "🎭 In conversation"), listOf(
                    tr("Nur was in »Anführungszeichen« steht, hast du laut gesagt. Was du drumherum denkst, hört dein Gegenüber nicht mehr.", "Only what stands in \"quotation marks\" was said aloud. What you think around it is no longer heard."),
                    tr("Antwortvorschläge passen zur Szene: Wer schon im Wasser sitzt, steigt nicht noch einmal hinein.", "Reply suggestions fit the scene: whoever already sits in the water doesn't climb in again."),
                    tr("Was du neu baust, gilt eine Woche lang als neu – man redet darüber.", "What you build is new for a week – people talk about it."),
                    tr("Eine Absage bleibt eine Absage und wird nicht mehr als Versprechen erinnert.", "A refusal stays a refusal and is no longer remembered as a promise."))),
            ),
            listOf(
                tr("Romantisch und erotisch gibt es nur, wenn deine Filter es erlauben (System → Filter; erotisch ab FSK 18 mit Romantik).", "Romantic and erotic exist only if your filters allow them (System → Filters; erotic from age rating 18 with romance)."),
                tr("Bilder brauchen eine Bild-Engine (System → KI-Anbieter → Bilder). Münzen gehen erst ab, wenn das Bild da ist.", "Pictures need an image engine (System → AI providers → Images). Coins only leave when the picture is there."),
                tr("Gebäude, die schon vor diesem Update standen, gelten nicht als neu.", "Buildings that stood before this update don't count as new."),
                tr("Hat deine Stadt sieben oder mehr Bewohner, ist ein Haus dem Baumhaus zuliebe einen Platz weitergerückt.", "If your town has seven or more residents, one house has moved one lot on to make room for the treehouse."),
                tr("Etwas hakt? Der Feedback-Knopf ist auf jedem Bildschirm.", "Something stuck? The feedback button is on every screen."),
            ),
        ),
    )

    private fun plain(version: String) = version.trim().removePrefix("v").substringBefore('-').substringBefore(' ')
    private fun parts(version: String) = plain(version).split('.').map { it.toIntOrNull() ?: 0 }
    private fun newer(a: String, b: String): Boolean {
        val x = parts(a); val y = parts(b)
        for (i in 0 until maxOf(x.size, y.size)) { val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }; if (d != 0) return d > 0 }
        return false
    }
    /** Everything that came after the version whose notes the player has [seen], newest first; all of it if they never saw any. */
    fun since(seen: String): List<Entry> = if (seen.isBlank()) ENTRIES else ENTRIES.filter { newer(it.version, seen) }
    fun entry(version: String): Entry? = ENTRIES.firstOrNull { it.version == plain(version) }
}
