package app.velthar.data

private val TITLES = setOf("meister", "meisterin", "herr", "frau", "fräulein", "dr.", "dr", "doktor", "doktorin", "prof.", "professor", "professorin", "lady", "lord", "sir", "dame", "könig", "königin", "prinz", "prinzessin", "fürst", "fürstin", "graf", "gräfin", "baron", "baronin", "ritter",
    "richter", "richterin", "bürgermeister", "bürgermeisterin", "judge", "mayor", "kapitän", "kapitänin", "hauptmann", "kommandant", "kommandantin", "kommissar", "kommissarin", "inspektor", "schwester", "bruder", "pater", "mutter", "vater", "tante", "onkel", "oma", "opa", "großmutter", "großvater",
    "master", "mistress", "mr", "mr.", "mrs", "mrs.", "ms", "ms.", "miss", "madame", "king", "queen", "prince", "princess", "duke", "duchess", "count", "countess", "captain", "commander", "inspector", "doctor", "sister", "brother", "father", "mother", "aunt", "uncle", "grandma", "grandpa", "st.")
private val NO_NAMES = setOf("der", "die", "das", "ein", "eine", "the", "a", "an", "alte", "alter", "altes", "junge", "junger", "junges", "kleine", "kleiner", "kleines", "große", "großer", "großes", "old", "young", "little", "big")

/** What people call each other: »Merowech« for »Meister Merowech«, »Erishti« for »Erishti vom Turm«; »Die Alte am Tor« has no other name and stays whole. */
fun String.callName(): String { val words = trim().split(' ').filter { it.isNotBlank() }; if (words.size < 2) return trim()
    if (words[0].lowercase() in NO_NAMES) return trim()
    return words.dropWhile { it.lowercase() in TITLES }.firstOrNull() ?: words.last() }
