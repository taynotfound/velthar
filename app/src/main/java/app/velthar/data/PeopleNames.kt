package app.velthar.data

import kotlinx.serialization.json.*

/** First names people really bear or bore, by where they come from: women first, then men. Checked against name research; no gods among them. */
object PeopleNames {
    val POOLS: List<Pair<List<String>, List<String>>> = listOf(
        "Asa Birna Gudny Gunnhild Gyda Halla Helga Ragna|Arni Bjarni Egil Einar Hauk Ketil Leif Snorri",                                       // Old Norse
        "Ingrid Liv Maren Kari Signe Solveig Sigrid Runa|Lars Magnus Eirik Sven Arne Folke Vegard Rasmus",                                     // Scandinavian
        "Affraic Eithne Gormlaith Lann Muirenn Muirgel Orlaith Sadb|Cathal Cormac Domnall Fergal Flann Niall Ruarc Tadg",                      // Old Irish
        "Drusticc Eithni Derile Domelch Beathag Muireall Oighrig Marsaili|Alpin Bridei Drest Gartnait Talorc Cailean Fearchar Somerled",       // Scottish, Pictish
        "Gwenllian Gwladus Dyddgu Nest Hunydd Morfudd Myfanwy Lleucu|Madog Einion Iorwerth Ithel Cadwgan Meilyr Hywel Rhys",                   // Old Brittonic, Welsh
        "Valentina Ximena Camila Sofia Catalina Elena Esperanza Consuelo|Mateo Santiago Matias Diego Emilio Gonzalo Bruno Joaquin",            // Latin American
        "Citlali Xochitl Yatzil Sacnicte Urpi Rayen Ayelen Arami|Nahuel Lautaro Quidel Newen Waman Tupaq Yuraq Balam",                         // Nahua, Maya, Quechua, Mapuche, Guaraní
        "Abha Lata Lavanya Mridula Mukta Nalini Namrata Nandita|Abhay Abhinav Ajay Akash Anand Chandan Deepak Harsh",                          // Indian
        "Farida Hina Jamila Lubna Maliha Naila Nargis Nazia|Aqil Asad Bakhtiar Farhan Javed Kamran Murad Nadir",                               // Pakistani
        "Haunani Iolana Kalea Leilani Malia Momi Nani Noelani|Akoni Ikaika Kaleo Kapono Kekoa Keola Keoni Makaio",                             // Hawaiian
        "Roseline Judeline Fabiola Phibba Mimba Yuisa Omara|Dieudonne Toussaint Cudjoe Cuffee Quaco Alejo",                                    // Caribbean
        "Dimtur Sasa Ninkalla Ninalla Ninkagina Ninbanda Kubatum Puabi|Lugalanda Enentarzi Entemena Urukagina Akurgal Urzage Aga",             // Sumerian
        "Lamassi Ahaha Akatiya Tarisha Beltani Naramtum Ahatum Iltani|Nadinu Zakir Kudurru Rimutu Bullutu Aplaya Tabiya Shumaya",              // Mesopotamian
        "Anyte Nossis Erinna Moero Aristodama Alkinoe Apama|Philon Bion Chares Alexis Antipater Nikias Lysander Kleon",                        // Hellenistic
        "Livia Claudia Cornelia Flavia Fausta Lucilla Marcella Aurelia|Lucius Gaius Decimus Fabius Faustus Felix Crispus Livius",              // Roman
        "Banona Vlatucia Aia Adiega Severa Potita Paulla|Acco Brennos Crixus Dumnorix Cativolcus Dannotalos Bellovesus",                       // Gaulish
        "Audovera Basina Nanthild Balthild Aregund Ingoberga Bertrada|Dagobert Childebert Charibert Chlodomer Theuderic Amalric Adalbert Arnulf", // Frankish
        "Blanche Colombe Mahaut Isabeau Cateline Blandine Clarisse Alix|Armand Bastien Amaury Bertrand Blaise Brice Garnier Josse",            // French
        "Safiye Nurbanu Hafsa Fatma Akile Gülfem Gevheri Mihri|Halil Yusuf Davud Sinan Rüstem Ferhad Nasuh Salih",                             // Ottoman
        "Hannah Lea Naomi Rachel Ruth Tamar Dinah Esther|Amos Boaz Ezra Gideon Jona Levi Nathan Eli",                                          // Hebrew
        "Agnes Barbara Apollonia Cecilia Odilia Monica Petronilla Hedwig|Florian Gereon Fridolin Meinrad Norbert Quentin Lambert Pirmin",      // Christian
    ).map { l -> l.split('|').let { (w, m) -> w.split(' ') to m.split(' ') } }
}

/** Velthar's people were given new names in 0.32. Whoever already knows them decides: the new names everywhere, or the old ones for good. */
object NewNames {
    /** Which character was called what. */
    val OLD = mapOf("ysolde" to ("Ysolde" to "Erishti"), "brann" to ("Brann" to "Brandt"), "mirelle" to ("Mirelle" to "Mirlande"), "kaelen" to ("Kaelen" to "Cassius"), "sorrel" to ("Sorrel" to "Urpi"),
        "aurel" to ("Aurel" to "Nedim"), "vex" to ("Vex" to "Berenike"), "juna" to ("Juna" to "Liadan"), "harrik" to ("Harrik" to "Merowech"), "ottilie" to ("Ottilie" to "Angharad"), "wanja" to ("Wanja" to "Keala"),
        "eldrin" to ("Eldrin" to "Kushim"), "saoirse" to ("Saoirse" to "Sorcha"), "gorum" to ("Gorum" to "Segomaros"), "tilda" to ("Tilda" to "Radegund"), "nathrel" to ("Nathrel" to "Gaspard"), "liv" to ("Liv" to "Eithne"),
        "ssarik" to ("Ssarik" to "Balasi"), "amalia" to ("Amalia" to "Soledad"), "corvin" to ("Corvin" to "Drustan"), "zenobia" to ("Zenobia" to "Arsinoe"), "viola" to ("Viola" to "Mihrimah"))
    private fun word(n: String) = Regex("(?<!\\p{L})${Regex.escape(n)}(s?)(?!\\p{L})")

    /** The old and the new name of everybody here who still bears the old one. */
    fun due(p: Profile): List<Pair<String, String>> = p.characters.mapNotNull { c -> OLD[c.fromTemplate]?.takeIf { word(it.first).containsMatchIn(c.name) } }.distinct()
        // Somebody else is called that, too, or the player is: then it stays, or they would lose their name with it.
        .filter { (was, _) -> !word(was).containsMatchIn(p.name) && p.characters.none { c -> OLD[c.fromTemplate]?.first != was && word(was).containsMatchIn(c.name) } }

    fun swap(text: String, names: List<Pair<String, String>>) = names.fold(text) { t, (was, now) -> word(was).replace(t) { now + (if (it.groupValues[1].isEmpty()) "" else if (now.last() in "sxz") "’" else "s") } }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    /** The new names everywhere: people, chats, stories, memories. Otherwise they would speak of somebody nobody knows. */
    fun take(p: Profile): Profile { val names = due(p); if (names.isEmpty()) return p
        fun text(s: String) = if (s.startsWith("/") || "://" in s.take(12) || s.startsWith("data:")) s else swap(s, names)
        fun go(e: JsonElement): JsonElement = when (e) { is JsonObject -> JsonObject(e.entries.associate { (k, v) -> text(k) to go(v) }); is JsonArray -> JsonArray(e.map(::go)); is JsonPrimitive -> if (e.isString) JsonPrimitive(text(e.content)) else e }
        return json.decodeFromJsonElement(Profile.serializer(), go(json.encodeToJsonElement(Profile.serializer(), p))) }
    /** Whoever kept the old names meets them in new stories, too. */
    fun local(text: String, p: Profile) = swap(text, due(p).map { (was, now) -> now to was })
}
