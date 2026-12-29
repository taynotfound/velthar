package app.velthar.game

import app.velthar.data.*
import app.velthar.ui.street.Animals

/**
 * An animal that was made together with its owner is somebody of its own: it stands among the companions, has a chat, a heart
 * and can come along. It lives with its owner ([Character.ownerId]), needs no house and counts as no creation.
 */
object OwnPets {
    private const val CORE = "Kernkonzept"; private const val BOND = "Wie steht ihr zueinander?"
    private fun called(p: Pet) = p.name.ifBlank { p.species }.trim()
    private val NAMED = Regex("(\\p{L}[\\p{L}-]*)\\s*,?\\s+(?:namens|mit Namen|named|called|heißt|is named)\\s+[„\"»“]?(\\p{Lu}[\\p{L}'’-]+(?:\\s\\p{Lu}[\\p{L}'’-]+)?)")
    private val HEARD = listOf("Kernkonzept", "Backstory", "Hobbys", "Marotten & Gesten", "Aussehen", "Humor & Running Gag")

    /** Nobody filled in the pet, but the sheet speaks of one: "lebt mit einem Kater namens Mimir". */
    fun told(c: Character): Pet? = (listOf(c.tagline) + HEARD.map { c.categories[it].orEmpty() }).firstNotNullOfOrNull { t ->
        NAMED.findAll(t).firstNotNullOfOrNull { m -> val word = m.groupValues[1]; Animals.named(word)?.let { Pet(m.groupValues[2].trim(), word.replaceFirstChar(Char::uppercase), it.sign) } } }
    /** With the pet from the sheet, if there is one and none was filled in. */
    fun withTold(c: Character) = if (c.isPlayer || c.kindOf == Kind.PET || c.petOf != null) c else told(c)?.let { c.copy(pet = it) } ?: c

    /** The animal itself, as it moves in. */
    fun make(o: Character): Character? { val p = o.petOf ?: return null; if (o.isPlayer || o.kindOf == Kind.PET || called(p).isBlank()) return null
        val whose = o.name.callName(); val sort = p.species.ifBlank { tr("Haustier", "Pet") }
        return Character(name = called(p), kind = Kind.PET, ownerId = o.id, emoji = p.emoji.takeIf { it.isNotBlank() && it != "🐾" } ?: Animals.named(p.species)?.sign ?: "🐾", homeWorld = o.homeWorld,
            tagline = tr("$sort von $whose", "$sort, belongs to $whose"),
            categories = mapOf(CORE to tr("Das Haustier von $whose ($sort). ", "$whose's pet ($sort). ") + p.quirk, BOND to tr("Gehört zu $whose und prüft noch, ob du nach Futter riechst.", "Belongs to $whose and is still checking whether you smell of food."))) }

    fun of(o: Character, all: List<Character>) = all.firstOrNull { it.ownerId == o.id }
    /** Lives with an owner who is still there: shown at their side, not a second time on the map. */
    fun atHome(c: Character, all: List<Character>) = c.ownerId.isNotBlank() && all.any { it.id == c.ownerId && !it.dead }

    /**
     * Everybody after [now] was saved, [was] being how they were before (null: new). A new pet moves in; a changed one changes with its
     * sheet, except for what the player wrote themselves; one that was sent away and comes back only on a new name.
     */
    fun follow(was: Character?, now: Character, all: List<Character>, known: (Character) -> Boolean = { true }): List<Character> {
        val have = of(now, all); val new = make(now); val old = was?.let(::make)
        if (have == null) return if (new != null && (old == null || old.name != new.name)) all + new else all
        if (new == null) return if (old == null) all else if (known(have)) all.map { if (it.id == have.id) it.copy(ownerId = "") else it } else all - have
        if (old == null) return all
        fun <T> pick(mine: T, before: T, after: T) = if (mine == before) after else mine
        val next = have.copy(name = pick(have.name, old.name, new.name), tagline = pick(have.tagline, old.tagline, new.tagline), emoji = pick(have.emoji, old.emoji, new.emoji), homeWorld = pick(have.homeWorld, old.homeWorld, new.homeWorld),
            categories = have.categories + new.categories.mapValues { (k, v) -> pick(have.categories[k], old.categories[k], v) ?: v })
        return if (next == have) all else all.map { if (it.id == have.id) next else it } }

    /** The owner says goodbye for good: a pet you know stays with you, a stranger goes along. */
    fun left(o: String, all: List<Character>, known: (Character) -> Boolean) = all.filterNot { it.id == o || it.ownerId == o && !known(it) }.map { if (it.ownerId == o) it.copy(ownerId = "") else it }
}
