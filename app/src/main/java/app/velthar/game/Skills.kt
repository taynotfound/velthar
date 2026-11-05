package app.velthar.game

import app.velthar.data.SkillProgress

/**
 * Per-world skill trees. Max level 30; every 5 levels a new ability unlocks.
 * Crossover between worlds requires skills from both trees.
 */
data class SkillDef(val name: String, val world: String, val milestones: List<String>, val teachers: String)

object Skills {
    const val MAX_LEVEL = 30
    const val XP_PER_LEVEL = 10

    val trees: Map<String, List<SkillDef>> = mapOf(
        "velthar" to listOf(
            SkillDef("Runenkunde", "velthar", listOf("Runen lesen", "Schutzrune ritzen", "Bindungsrune", "Namen erspüren", "Eid fixieren", "Runenmeister"), "Runenmeisterin, Schriftrollen"),
            SkillDef("Fährtenlesen", "velthar", listOf("Spuren erkennen", "Alter einer Spur", "Tierart bestimmen", "Hinterhalt wittern", "Revier lesen", "Waldläufer"), "Jäger"),
            SkillDef("Klingenkampf", "velthar", listOf("Grundhaltung", "Parade", "Entwaffnen", "Kampf in Enge", "Zwei Gegner", "Klingenmeister"), "Wachen, Söldner"),
            SkillDef("Kräuterkunde", "velthar", listOf("Heilkraut", "Gift erkennen", "Salbe", "Gegengift", "Rauschmittel", "Kräuterweib"), "Händlerin, Alchemisten"),
            SkillDef("Diplomatie", "velthar", listOf("Richtige Anrede", "Gastrecht", "Geschenke deuten", "Eid formulieren", "Fraktionen lesen", "Gesandter"), "Adlige, Diplomaten"),
            SkillDef("Verführung", "velthar", listOf("Blickkontakt", "Doppeldeutigkeit", "Hofflirt", "Geheimnisse entlocken", "Herzen binden", "Legende"), "Kurtisanen, Höflinge"),
        ),
        "lernen" to listOf(
            SkillDef("Sprachkenntnisse", "lernen", listOf("Grundwortschatz", "Smalltalk", "Alltag", "Diskussion", "Literatur", "Fließend"), "Lerneinheiten"),
            SkillDef("Allgemeinwissen", "lernen", listOf("Neugierig", "Belesen", "Gelehrt", "Weise", "Universalgelehrt", "Orakel"), "Lerneinheiten"),
        ),
    )

    fun def(name: String): SkillDef? = trees.values.flatten().firstOrNull { it.name.equals(name, true) }

    fun addXp(list: List<SkillProgress>, skill: String, world: String, xp: Int): List<SkillProgress> {
        val cur = list.firstOrNull { it.skill.equals(skill, true) } ?: SkillProgress(skill, world)
        var total = cur.level * XP_PER_LEVEL + cur.xp + xp
        total = total.coerceIn(0, MAX_LEVEL * XP_PER_LEVEL)
        val updated = cur.copy(level = total / XP_PER_LEVEL, xp = total % XP_PER_LEVEL)
        return list.filterNot { it.skill.equals(skill, true) } + updated
    }

    fun unlocked(p: SkillProgress): List<String> {
        val d = def(p.skill) ?: return emptyList()
        return d.milestones.take(p.level / 5)
    }

    fun summary(list: List<SkillProgress>): String =
        if (list.isEmpty()) "keine nennenswerten Fähigkeiten"
        else list.joinToString { "${it.skill} Lv${it.level}" + unlocked(it).lastOrNull()?.let { m -> " ($m)" }.orEmpty() }
}
