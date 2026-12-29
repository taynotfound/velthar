package app.velthar.game

import app.velthar.data.Lang

/** What people in Velthar are taken to court for (game/Trials.kt). {A} is whoever stands accused; every exhibit can be turned either way. */
object Charges {
    class Charge(val id: String, val emoji: String, private val de: List<String>, private val en: List<String>) { private val t get() = if (Lang.en) en else de
        val title get() = t[0]; val hook get() = t[1]; val exhibits get() = t.subList(2, 5); /** What comes of it: found guilty, and let go. */ val guilty get() = t[5]; val free get() = t[6]; internal val sizes get() = de.size to en.size }

    val ALL = listOf(
        Charge("torte", "🎂", listOf("Die Festtorte", "{A} soll die Torte für das Lichterfest gegessen haben. Allein, in einer Nacht, alle drei Stockwerke.",
            "eine Gabel mit Sahne, gefunden in einem Blumentopf", "ein Abdruck im Zuckerguss, eindeutig von einer Nase", "ein Zettel am leeren Teller: „Es tut mir nicht leid.“",
            "{A} backt eine neue Torte, mit vier Stockwerken, und darf beim Essen nur zusehen.", "Die Torte gilt als freiwillig gegangen. {A} bekommt die letzte Kirsche."),
            listOf("The Festival Cake", "{A} is said to have eaten the cake for the festival of lights. Alone, in one night, all three tiers.",
            "a fork with cream on it, found in a flowerpot", "a print in the icing, clearly made by a nose", "a note by the empty plate: \"I am not sorry.\"",
            "{A} bakes a new cake, with four tiers, and may only watch it being eaten.", "The cake is held to have left of its own free will. {A} gets the last cherry.")),
        Charge("gans", "🦆", listOf("Die Gans, die flucht", "{A} soll der Gans aus dem Rathaus das Fluchen beigebracht haben. Sie kann inzwischen elf Sprachen, aber nur diese Wörter.",
            "die Aussage der Gans, neun Seiten, keine davon zum Vorlesen geeignet", "ein Vokabelheft mit Federn zwischen den Seiten", "ein Dankesbrief der Hafenleute, die jetzt endlich verstanden werden",
            "{A} bringt der Gans bis zum Frühling das Wort „Verzeihung“ bei.", "Die Gans ist erwachsen und wusste, was sie sagt. {A} darf sie behalten, falls die Gans einverstanden ist."),
            listOf("The Goose That Swears", "{A} is said to have taught the town hall goose to swear. By now it speaks eleven languages, but only those words.",
            "the goose's statement, nine pages, none of them fit to be read aloud", "a vocabulary book with feathers between the pages", "a thank-you letter from the dockers, who feel understood at last",
            "{A} teaches the goose the word \"sorry\" by spring.", "The goose is of age and knew what it was saying. {A} may keep it, provided the goose agrees.")),
        Charge("mond", "🌙", listOf("Der verkaufte Mond", "{A} soll den Mond verkauft haben. Dreimal, an drei verschiedene Leute, und jedes Mal mit Rabatt.",
            "drei Kaufverträge, alle mit dem Vermerk „Abholung selbst“", "ein sehr langes Seil mit einem Haken am Ende", "eine Beschwerde: „Er war bei Lieferung nur halb voll.“",
            "{A} putzt den Mond, bis man sich darin spiegeln kann. Wie, ist {A} überlassen.", "Die Verträge gelten. Das Gericht behält sich nur die Rückseite vor."),
            listOf("The Moon, Sold", "{A} is said to have sold the moon. Three times, to three different people, and every time at a discount.",
            "three contracts, all marked \"to be collected by the buyer\"", "a very long rope with a hook at the end", "a complaint: \"It was only half full on delivery.\"",
            "{A} polishes the moon until one can see one's face in it. How is up to {A}.", "The contracts stand. The court only keeps the far side for itself.")),
        Charge("schnarchen", "😴", listOf("Das große Schnarchen", "{A} soll so laut schnarchen, dass die Turmuhr aus dem Takt gekommen ist. Seit Dienstag ist es überall ein bisschen zu spät.",
            "ein Zahnrad der Turmuhr, völlig übermüdet", "ein Dachziegel, dreihundert Schritt vom Dach entfernt gefunden", "ein Brief der Bären: „Endlich schläft es sich wieder richtig.“",
            "{A} schläft bis Neumond mit einer Wäscheklammer auf der Nase. Einer hübschen.", "Das Schnarchen wird als Musik eingetragen und steht ab heute unter Schutz."),
            listOf("The Great Snore", "{A} is said to snore so loudly that the tower clock has lost its beat. Since Tuesday it has been a little too late everywhere.",
            "a cogwheel from the tower clock, completely overtired", "a roof tile, found three hundred paces from the roof", "a letter from the bears: \"At last one can sleep properly again.\"",
            "{A} sleeps with a clothes peg on the nose until the new moon. A pretty one.", "The snoring is registered as music and is protected from today.")),
        Charge("geist", "👻", listOf("Der beleidigte Geist", "{A} soll den Geist im alten Haus so gekränkt haben, dass er ausgezogen ist. Jetzt spukt es dort nicht mehr, und niemand kann dabei schlafen.",
            "das Gästebuch: „Zwei von fünf Sternen. Spukt lustlos.“", "ein Kissen, nass von sehr kalten Tränen", "eine Umzugsrechnung über vierzig Schritt Kette",
            "{A} spukt eine Woche lang als Vertretung, mit eigenem Laken.", "Der Geist muss lernen, Kritik anzunehmen. Er ist schließlich erst vierhundert."),
            listOf("The Ghost That Took Offence", "{A} is said to have hurt the ghost in the old house so badly that it moved out. Now the place is no longer haunted, and nobody can sleep.",
            "the guest book: \"Two stars out of five. Haunts without passion.\"", "a pillow, wet with very cold tears", "a removal bill for forty paces of chain",
            "{A} haunts the house for a week as a stand-in and brings the sheet.", "The ghost has to learn to take criticism. It is only four hundred, after all.")),
        Charge("drache", "🐉", listOf("Falsch geparkter Drache", "{A} soll einen Drachen mitten auf dem Markt abgestellt haben, zwei Tage lang, ohne Parkschein.",
            "ein Strafzettel, zur Hälfte verbrannt", "eine Schuppe, groß wie ein Tablett, mit der Aufschrift „Bin gleich zurück“", "ein Sack Kastanien, geröstet, ohne dass jemand ein Feuer gemacht hätte",
            "{A} fegt den Markt, solange es nach Drache riecht. Das kann dauern.", "Der Drache stand nicht, er lag. Liegen ist erlaubt."),
            listOf("The Badly Parked Dragon", "{A} is said to have left a dragon in the middle of the market, for two days, without a ticket.",
            "a parking fine, half of it burnt", "a scale the size of a tray, with the words \"back in a minute\" on it", "a sack of chestnuts, roasted, though nobody had lit a fire",
            "{A} sweeps the market for as long as it smells of dragon. That may take a while.", "The dragon was not parked, it was lying down. Lying down is allowed.")),
        Charge("hochzeit", "💐", listOf("Die Wahrheit auf der Hochzeit", "{A} soll auf einer Hochzeit die Wahrheit gesagt haben. Allen, der Reihe nach, noch vor der Suppe.",
            "die Sitzordnung danach: lauter Einzeltische", "der Brautstrauß, geborgen aus dem Dorfteich", "ein Dankesschreiben der Großtante, mit Schleife",
            "{A} sagt einen Monat lang jedem etwas Nettes. Es muss überzeugend sein.", "Die Wahrheit ist erlaubt. Auf Hochzeiten ab jetzt nur noch mit Anmeldung."),
            listOf("The Truth at the Wedding", "{A} is said to have told the truth at a wedding. To everybody, one after the other, before the soup.",
            "the seating plan afterwards: nothing but tables for one", "the bridal bouquet, recovered from the village pond", "a thank-you letter from the great-aunt, with a ribbon",
            "{A} says something nice to everybody for a month. It has to be convincing.", "The truth is allowed. At weddings, from now on, only with prior notice.")),
        Charge("sonne", "🌦️", listOf("Elf Tage Sonne", "{A} soll beim Wetter elf Tage Sonne bestellt und nie bezahlt haben. Seitdem regnet es auf alle.",
            "eine Rechnung, durchnässt, vom Nebel persönlich zugestellt", "ein Sonnenbrand in Form eines Fragezeichens", "eine kleine Wolke, die seit Tagen vor dem Haus wartet",
            "{A} gießt elf Tage lang die Gärten der Nachbarn. Bei Regen.", "Sonne ist ein Geschenk. Die kleine Wolke wird gebeten, nach Hause zu gehen."),
            listOf("Eleven Days of Sun", "{A} is said to have ordered eleven days of sun from the weather and never paid. It has been raining on everybody since.",
            "a bill, soaking wet, delivered by the fog in person", "a sunburn in the shape of a question mark", "a little cloud that has been waiting outside the house for days",
            "{A} waters the neighbours' gardens for eleven days. In the rain.", "Sun is a gift. The little cloud is asked to go home.")),
    )
    /** One you made up yourself: no exhibits, and the judge thinks of the sentence. */
    const val OWN = "own"
    fun of(id: String) = ALL.firstOrNull { it.id == id }
}
