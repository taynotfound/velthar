package app.velthar.game

import app.velthar.data.*

/**
 * Who may see what is meant for adults. The app asks once, when it starts, whether somebody is 18 or older. It is their word, not
 * a proof; that is why nothing here opens more than a novel would.
 */
object Grown {
    const val YES = 1L; private const val YEAR = 365
    fun up(p: Profile) = p.grownUp == YES
    /** Never asked, or a no that is a year old: until then a no stays a no. */
    fun ask(p: Profile, today: Long = localDay()) = p.grownUp == 0L || p.grownUp < 0 && today + p.grownUp >= YEAR
    fun told(p: Profile, yes: Boolean, today: Long = localDay()): Profile = if (!ask(p, today)) p else p.copy(grownUp = if (yes) YES else -today)
    /** Whatever is stored, chosen or restored from a backup: without the question answered it goes no further than this. */
    fun kept(p: Profile): Profile = if (up(p) || p.filters.fsk < 18 && p.filters.romance < 2) p else p.copy(filters = p.filters.copy(fsk = p.filters.fsk.coerceAtMost(16), romance = p.filters.romance.coerceAtMost(1)))

    /** Whether this save asks for love scenes: those stay away from providers who don't allow them. */
    fun sensual(p: Profile) = up(p) && p.filters.romance >= Filters.SENSUAL

    // ---- the characters
    private val YOUNG = Regex("minderjährig|\\bteenager|\\bteenie|\\bunderage|\\bpreteen|\\bschoolgirl|\\bschoolboy|\\bschüler(?:in)?\\b|\\bkleine[rs]? (?:mädchen|junge)\\b|\\blittle (?:girl|boy)\\b|" +
        "\\bnoch ein kind\\b|\\bstill a child\\b|\\b(?:ist|is) (?:ein|a) (?:kind|child)\\b|kindliche[rsnm]? (?:körper|figur)|\\bchildlike body|" +
        "(?<![\\d.,])(?:[1-9]|1[0-7])(?: jahre alt|[- ]?jährige?[rnsm]?\\b| years? old|[- ]year[- ]old|\\s?yo\\b)", RegexOption.IGNORE_CASE)
    /** Reads as if they were not grown up. Better once too often: all it costs is the romance. */
    fun young(c: Character) = (listOf(c.name, c.tagline, c.look) + c.categories.values).any { YOUNG.containsMatchIn(it) }
    /** For a prompt with these people in it: as soon as one of them is not grown up, nobody flirts. */
    fun cast(p: Profile, who: List<Character>): Profile = if (p.filters.romance > 0 && who.any { it.kindOf != Kind.PET && young(it) }) p.copy(filters = p.filters.copy(romance = 0)) else p
}
