package app.velthar.game

import app.velthar.data.*

/** What somebody had done to their body, or what was done to it. Chosen in the editor (Character.mods) or read out of the description; to be seen in 3D ([app.velthar.ui.street.Marks]). */
enum class BodyMod(val emoji: String, private val de: String, private val en: String, val told: String, words: String) {
    FACE_INK("🖋️", "Gesichtstattoo", "Face tattoo", "ein Tattoo aus geschwungenen Linien im Gesicht", "(gesicht|wange|stirn|schläfe)\\w*(tattoo|tätowierung)|(tattoo|tätowierung|tätowiert)\\w*[^.,;|]{0,24}(gesicht|wange|stirn|schläfe|auge)|(face|facial|cheek|forehead) tattoo|tattoo\\w*[^.,;|]{0,24}(face|cheek|forehead|temple|eye)|tattooed face"),
    ARM_INK("💪", "Tätowierte Arme", "Tattooed arms", "tätowierte Arme und Hände", "(arm|hand|unterarm|finger|ganzkörper)\\w*(tattoo|tätowierung)|(tattoo|tätowierung|tätowiert)\\w*[^.,;|]{0,24}(arm|hand|händ|finger)|(arm|hand|sleeve|finger) tattoo|tattoo\\w*[^.,;|]{0,24}(arm|hand|finger|sleeve)|tattooed arms"),
    RUNES("✨", "Leuchtende Runen", "Glowing runes", "Runen in der Haut, die schwach leuchten", "(leuchtend|glühend|glimmend)\\w* (rune|zeichen|linie|mal)|rune\\w*[^.,;|]{0,24}(haut|gesicht|stirn|arm)|(glowing|shining) (rune|sigil|mark|line)|rune\\w*[^.,;|]{0,20}(skin|face|forehead|arm)"),
    WARPAINT("🎨", "Kriegsbemalung", "War paint", "Kriegsbemalung unter den Augen", "kriegsbemal|war ?paint|bemaltes gesicht|painted face"),
    SCAR("🩹", "Narbe im Gesicht", "Scar on the face", "eine Narbe quer über Braue und Wange", "narb\\w*[^.,;|]{0,24}(gesicht|wange|auge|braue|stirn|lippe)|(gesicht|wange|auge|braue|stirn)\\w*narb|vernarbtes gesicht|scar\\w*[^.,;|]{0,24}(face|cheek|eye|brow|lip)|(face|facial|cheek|eye|brow) scar|scarred face"),
    STITCHES("🧵", "Genähtes Lächeln", "Stitched smile", "ein von Ohr zu Ohr genähtes Lächeln", "genähte\\w* (mund|lächeln|gesicht|wange)|zugenäht|vernäht|stitched (mouth|smile|face|cheek)"),
    BRAND("🔥", "Brandzeichen", "Brand", "ein Brandzeichen auf der Wange", "brandzeichen|brandmal|gebrandmarkt|\\bbranded\\b|brand mark|\\bbrand on"),
    EARRINGS("💍", "Ohrringe", "Earrings", "goldene Ohrringe", "ohrring|creole|ohrstecker|ohrpiercing|earring|hoop"),
    NOSE_RING("👃", "Nasenring", "Nose ring", "einen Ring durch die Nase", "nasen(ring|piercing)|septum|nose ring|nose piercing"),
    LIP_RING("👄", "Lippenpiercing", "Lip piercing", "einen Ring in der Lippe", "lippen(ring|piercing)|labret|lip (ring|piercing)"),
    BROW_RING("🤨", "Augenbrauenpiercing", "Eyebrow piercing", "einen Stab durch die Augenbraue", "(augen)?brauen?(ring|piercing)|(eye)?brow (ring|piercing)"),
    BUMPS("💠", "Hautimplantate", "Skin implants", "kleine Implantate unter der Stirnhaut", "(haut|stirn|subderm)\\w*implantat|implantat\\w*[^.,;|]{0,20}(haut|stirn)|subdermal|(skin|forehead) implant"),
    CIRCUIT("🔌", "Leuchtende Schaltkreise", "Glowing circuits", "leuchtende Schaltkreise an der Schläfe", "schaltkreis|kybernet|cyber(ware|netic)|\\bcyborg|neuro\\w*implantat|circuit|neural implant"),
    EYEPATCH("🏴‍☠️", "Augenklappe", "Eyepatch", "eine Augenklappe", "augenklappe|eye ?patch|einäugig|one-eyed"),
    METAL_ARM("🦾", "Metallarm", "Metal arm", "einen linken Unterarm aus Metall, der leise klickt", "(metall|eisen|stahl|messing|mechanisch|künstlich)\\w*[ -]?(arm|hand)\\b|(arm|hand)prothese|prothese\\w*[^.,;|]{0,16}(arm|hand)|(metal|iron|steel|brass|mechanical|prosthetic|artificial) (arm|hand)|(arm|hand) prosthe"),
    /** Not to be seen on the street, but they know it. */
    FORKED_TONGUE("👅", "Gespaltene Zunge", "Forked tongue", "eine gespaltene Zunge", "gespaltene\\w* zunge|zungenspalt|forked tongue|split tongue"),
    TONGUE_STUD("🔘", "Zungenpiercing", "Tongue piercing", "eine Kugel in der Zunge", "zungen(ring|piercing)|tongue (ring|stud|piercing)");
    val title get() = tr(de, en)
    /** To be found by hand rather than by eye, or worth a question up close. */
    val close get() = this != WARPAINT && this != EYEPATCH
    private val seen = Regex(words, RegexOption.IGNORE_CASE)
    companion object {
        private val NOT = Regex("(kein\\w*|ohne|no|without( any| a)?|nie(mals)?) (\\p{L}+ )?$", RegexOption.IGNORE_CASE)
        /** Out of a description, German or English; "no earrings" is none. */
        fun read(text: String): Set<BodyMod> = entries.filter { m -> m.seen.findAll(text).any { !NOT.containsMatchIn(text.take(it.range.first)) } }.toSet()
        /** All of [c]'s: the chosen ones, and those of the description that were not taken off ("-NAME"). */
        fun of(c: Character): Set<BodyMod> = (read(listOf(c.appearanceSource, c.look.ifBlank { c.template?.look.orEmpty() }).joinToString(" | ")).filter { "-" + it.name !in c.mods } + c.mods.mapNotNull { n -> entries.firstOrNull { it.name == n } }).toSet()
        /** Close up, a mark is more than a look: now and then one of them comes up, never one that was just talked about. [told]: the last answers. */
        fun near(c: Character, told: List<String>, turn: Int): String { if (turn % 3 != 1) return ""; val late = told.takeLast(6).joinToString(" "); val l = of(c).filter { it.close && !it.seen.containsMatchIn(late) && it.told.split(' ').none { w -> w.length > 6 && late.contains(w.take(7), true) } }.sortedBy { it.ordinal }; if (l.isEmpty()) return ""
            val m = l[Math.floorMod(turn / 3 + c.id.hashCode(), l.size)]; val n = c.name.callName()
            val f = FELT[m] ?: return ""; val feels = f.how[Math.floorMod(turn / 3 + c.affection + c.id.hashCode(), f.how.size)].replace("{N}", n)
            return "HAUT: Die Finger des Spielers finden bei $n »${whose(f, n)}«. Das wird in einem halben Satz miterzählt, so: $feels. " + (if (own(c)) "$n zeigt es gern her und sagt etwas dazu, das neugierig macht" else "$n lässt es zu oder schiebt die Hand sanft weiter und verrät höchstens, wer es zuletzt berühren durfte") + ". Mitleid braucht dafür niemand. " }
        private fun whose(f: Felt, n: String) = Spot.tale("*${tr(f.de, f.en)}*", n)
        /** The same said to them: "a rune in your skin". In the note it carries the name, or the rune ended up in the player's skin. */
        fun toThem(told: String, n: String): String = FELT.values.firstOrNull { whose(it, n) == told }?.let { tr(it.de, it.en) } ?: told
        private fun own(c: Character) = (c.traits["extro"] ?: 0) >= 3 || (c.traits["dominant"] ?: 0) >= 4
        private class Felt(val de: String, val en: String, vararg val how: String)
        /** What a finger or a mouth finds, said the way the player would say it: a bare fact ("suddenly one can feel: she has runes") was read aloud word for word. */
        private val FELT = mapOf(
            FACE_INK to Felt("das Tattoo in deinem Gesicht", "the tattoo on your face", "die Linien sind kaum zu ertasten, aber {N} merkt genau, wo der Finger ihnen folgt", "genau dort ist {N} kitzlig und zieht die Nase kraus"),
            ARM_INK to Felt("die tätowierten Linien auf deinen Unterarmen", "the inked lines on your forearms", "{N} bekommt Gänsehaut, immer die Linie entlang", "{N} dreht den Arm um, damit der Finger auch das letzte Stück findet"),
            RUNES to Felt("eine der Runen in deiner Haut", "one of the runes in your skin", "die Rune wird heller und verrät {N}, bevor {N} ein Wort sagen kann", "sie ist kühl, bis {N} lacht, und dann mit einem Mal warm"),
            SCAR to Felt("die Narbe quer über deiner Braue", "the scar across your brow", "die Haut ist dort glatt und ein wenig taub, und {N} spürt die Berührung erst daneben", "{N} schließt das Auge darunter, noch bevor der Finger ankommt"),
            STITCHES to Felt("die Naht an deinem Mundwinkel", "the stitches at the corner of your mouth", "die Fäden sind rau wie Zwirn und spannen sich, als {N} lächelt"),
            BRAND to Felt("das Brandzeichen auf deiner Wange", "the brand on your cheek", "der Rand ist glatt und erhaben, und {N} hält den Atem an, bis der Finger weiterwandert"),
            EARRINGS to Felt("deine Ohrringe", "your earrings", "sie klirren leise, und das Metall ist kälter als das Ohr", "einer verhakt sich kurz, und {N} muss stillhalten"),
            NOSE_RING to Felt("den Ring in deiner Nase", "the ring in your nose", "das Metall liegt beim Küssen kühl an der Oberlippe des Spielers"),
            LIP_RING to Felt("den Ring in deiner Lippe", "the ring in your lip", "er klickt gegen die Zähne des Spielers, und {N} lacht in den Kuss", "er schmeckt nach Metall und ist wärmer als erwartet"),
            BROW_RING to Felt("den Stab in deiner Augenbraue", "the bar in your eyebrow", "er bewegt sich mit, als {N} die Braue hochzieht"),
            BUMPS to Felt("die kleinen harten Punkte unter deiner Stirnhaut", "the small hard points under the skin of your forehead", "sie rollen unter dem Finger wie Perlen"),
            CIRCUIT to Felt("die feinen Leitungen an deiner Schläfe", "the fine circuits at your temple", "sie summen so leise, dass nur der Finger es hört"),
            METAL_ARM to Felt("die Stelle, an der deine Haut in Metall übergeht", "the place where your skin turns into metal", "der Arm klickt leise, als {N} die Finger schließt", "das Metall ist kalt, und {N} entschuldigt sich nicht dafür"),
            FORKED_TONGUE to Felt("die zwei Spitzen deiner Zunge", "the two tips of your tongue", "{N} weiß sehr genau, wie man damit überrascht"),
            TONGUE_STUD to Felt("die Kugel in deiner Zunge", "the stud in your tongue", "sie ist glatt und warm und klickt an den Zähnen"))
        fun flip(c: Character, m: BodyMod): Character { val on = m in of(c); val bare = c.mods - m.name - ("-" + m.name); val by = m in of(c.copy(mods = bare)); return c.copy(mods = if (on) (if (by) bare + ("-" + m.name) else bare) else if (by) bare else bare + m.name) }
        /** For the sheet: only what the description does not say itself. */
        fun line(c: Character): String { val told = read(c.appearanceSource); return of(c).filter { it !in told }.joinToString(", ") { it.told }.let { if (it.isEmpty()) "" else "Am Körper: $it" } }
    }
}
