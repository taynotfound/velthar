package app.velthar.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** App language. Compose state, so every screen that calls [tr] recomposes when it flips. */
object Lang {
    var en by mutableStateOf(false)
}

/** Picks the German or English text for the current app language. */
fun tr(de: String, en: String): String = if (Lang.en) en else de

/** [t] in the quotation marks of the current app language. */
fun quoted(t: String): String = tr("„$t“", "“$t”")

/** Display label for words stored as German keys in saved data (categories, experiences, tags). */
fun label(key: String): String = if (Lang.en) KEY_EN[key] ?: key else key

private val KEY_EN = mapOf(
    "Zauberei" to "Magic", "Tiergespür" to "Animal sense", "Geschick" to "Agility", "Kraft" to "Strength", "Heimlichkeit" to "Stealth", "Wahrnehmung" to "Perception", "Mut" to "Courage", "Wissen" to "Knowledge",
    // character categories
    "Kernkonzept" to "Core concept", "Wunde & innerer Wunsch" to "Wound & inner need", "Geheimnis" to "Secret",
    "Marotten & Gesten" to "Quirks & gestures", "Laster & kleine Sünden" to "Vices & little sins", "Liebesstil & Bindung" to "Love style & attachment",
    "Nähe & Grenzen" to "Closeness & limits", "Beispieldialoge" to "Sample dialogue", "Interview" to "Interview",
    "Aussehen" to "Appearance", "Sprechstil & Attitüde" to "Speech & attitude",
    "Vorbild-Charaktere (Buch/Film/Spiel)" to "Role-model characters (book/film/game)",
    "Freunde" to "Friends", "Andere Charaktere" to "Other characters", "Job" to "Job", "Hobbys" to "Hobbies",
    "Hasst" to "Hates", "Affären" to "Affairs", "Persönliche Ziele" to "Personal goals",
    "Möchte gerne beibringen" to "Likes to teach", "Wie steht ihr zueinander?" to "How do you two relate?",
    "Frühaufsteher?" to "Early riser?", "Lieblingsessen / Rezepte" to "Favourite food / recipes",
    "Lieblingsgetränk" to "Favourite drink", "Hassessen" to "Hated food", "Lieblingsbücher" to "Favourite books",
    "Backstory" to "Backstory", "Humor & Running Gag" to "Humour & running gag", "Woher kennt ihr euch?" to "Where do you know each other from?",
    // experiences + template tags
    "Romantik" to "Romance", "Machtspiel (Dom/Sub)" to "Power play (dom/sub)", "Freundschaft" to "Friendship",
    "Abenteuer" to "Adventure", "Mentoring" to "Mentoring", "Flirt" to "Flirting", "Zuneigung" to "Affection",
    "Zuhören" to "Listening", "Reden" to "Talking", "Horror" to "Horror", "Intrige" to "Intrigue",
    "Mystery" to "Mystery", "Erkundung" to "Exploration", "Strategie" to "Strategy", "Krieg" to "War",
    // skills, milestones, teachers
    "Runenkunde" to "Rune lore", "Runen lesen" to "Read runes", "Schutzrune ritzen" to "Carve ward rune", "Bindungsrune" to "Binding rune",
    "Namen erspüren" to "Sense names", "Eid fixieren" to "Seal an oath", "Runenmeister" to "Rune master",
    "Fährtenlesen" to "Tracking", "Spuren erkennen" to "Spot tracks", "Alter einer Spur" to "Age of a track", "Tierart bestimmen" to "Identify species",
    "Hinterhalt wittern" to "Sense ambush", "Revier lesen" to "Read territory", "Waldläufer" to "Ranger",
    "Klingenkampf" to "Blade fighting", "Grundhaltung" to "Stance", "Parade" to "Parry", "Entwaffnen" to "Disarm", "Kampf in Enge" to "Close-quarters fighting",
    "Zwei Gegner" to "Two opponents", "Klingenmeister" to "Blade master",
    "Kräuterkunde" to "Herb lore", "Heilkraut" to "Healing herb", "Gift erkennen" to "Spot poison", "Salbe" to "Salve", "Gegengift" to "Antidote",
    "Rauschmittel" to "Intoxicants", "Kräuterweib" to "Herb witch",
    "Diplomatie" to "Diplomacy", "Richtige Anrede" to "Proper address", "Gastrecht" to "Guest right", "Geschenke deuten" to "Read gifts",
    "Eid formulieren" to "Word an oath", "Fraktionen lesen" to "Read factions", "Gesandter" to "Envoy",
    "Verführung" to "Seduction", "Blickkontakt" to "Eye contact", "Doppeldeutigkeit" to "Double meaning", "Hofflirt" to "Court flirting",
    "Geheimnisse entlocken" to "Draw out secrets", "Herzen binden" to "Bind hearts", "Legende" to "Legend",
    "Sprachkenntnisse" to "Languages", "Grundwortschatz" to "Basic vocabulary", "Smalltalk" to "Small talk", "Alltag" to "Everyday",
    "Diskussion" to "Discussion", "Literatur" to "Literature", "Fließend" to "Fluent",
    "Allgemeinwissen" to "General knowledge", "Neugierig" to "Curious", "Belesen" to "Well-read", "Gelehrt" to "Learned", "Weise" to "Wise",
    "Universalgelehrt" to "Polymath", "Orakel" to "Oracle",
    "Runenmeisterin, Schriftrollen" to "Rune mistress, scrolls", "Jäger" to "Hunters", "Wachen, Söldner" to "Guards, mercenaries",
    "Händlerin, Alchemisten" to "Merchant, alchemists", "Adlige, Diplomaten" to "Nobles, diplomats", "Kurtisanen, Höflinge" to "Courtesans, courtiers",
    "Lerneinheiten" to "Lessons",
    "Survival" to "Survival", "Piraten" to "Pirates", "Intrige & Hof" to "Intrigue & court", "Gemütlich" to "Cosy", "Humor" to "Humour", "Gemütlich" to "Cosy",
    // village roles, places, people (keys stay German in saved villages)
    "Händler" to "Merchant", "Wache" to "Guard", "Offizier" to "Officer", "Obdachlos" to "Homeless", "Wirt" to "Innkeeper",
    "Zauberhändler" to "Magic dealer", "Verzauberer" to "Enchanter", "Leichte Dame" to "Courtesan", "Zunft" to "Guild member", "Adlig" to "Noble",
    "Taschendieb" to "Pickpocket", "Hehler" to "Fence", "Schmuggler" to "Smuggler", "Einbrecher" to "Burglar", "Wilderer" to "Poacher",
    "Dunkler Alchemist" to "Dark alchemist", "Dunkler Magier" to "Dark mage", "Wegelagerer" to "Highwayman", "Schwarzkäufer" to "Black-market buyer",
    "Gaukler" to "Performer", "Unfreie" to "Unfree", "Private Wache" to "Private guard", "Bewohner" to "Resident",
    "Kneipe" to "Tavern", "Gilde" to "Guild", "Kolosseum" to "Colosseum", "Öffentliche Folterkammer" to "Public torture chamber",
    "Wanderzirkus der Totenbeschwörer" to "Necromancers' travelling circus", "Casino" to "Casino", "Burlesque-Zelt" to "Burlesque tent", "Theater" to "Theatre",
    "Zirkus" to "Circus", "Öffentliche Heilige Messe" to "Public holy mass", "Öffentliche Kurse" to "Public classes", "Burlesque-Show" to "Burlesque show", "Sklavenmarkt" to "Slave market",
    "weiblich" to "female", "männlich" to "male", "divers" to "non-binary", "hetero" to "straight", "homosexuell" to "gay", "bisexuell" to "bisexual", "asexuell" to "asexual",
    "Freund" to "friend", "Rivale" to "rival", "Kollege" to "colleague", "Schuldner" to "debtor", "Gläubiger" to "creditor", "Geschwister" to "sibling",
    "Schwarm" to "crush", "Ex" to "ex", "Nachbar" to "neighbour", "Vertrauter" to "confidant",
)
