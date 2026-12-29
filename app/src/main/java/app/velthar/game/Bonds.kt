package app.velthar.game

import app.velthar.data.callName
import app.velthar.data.Bond
import app.velthar.data.Character
import app.velthar.data.TRAITS
import app.velthar.data.tr
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Companions have a life with each other, not only with the player: every time their days cross on the map
 * (Life.meetings), their bond moves – closer for similar, warm people, cooler for opposites. Friends talk, so
 * what one knows about the player can reach the other ("Liadan hat mir erzählt, dass …"), and the prompt tells
 * each of them who their friends and rivals are.
 *
 * shortcut: no AI call per meeting – bonds and gossip are rule-based; generate real dialogue for a meeting
 * if players want to read what was said.
 */
object Bonds {
    const val MAX_HEARD = 4
    /** Is this milestone a secret they gave away? In both languages. */
    fun secret(milestone: String) = milestone.trimStart().let { it.startsWith("Geheimnis", true) || it.startsWith("Secret", true) }

    private fun warmth(c: Character) = ((c.traits["liebevoll"] ?: 0) + (c.traits["fuersorge"] ?: 0)) / 2.0

    /** How one meeting moves the bond: -2..+4. Same for both sides. */
    fun delta(a: Character, b: Character): Int {
        val shared = TRAITS.filter { it.key in a.traits && it.key in b.traits }
        val diff = if (shared.isEmpty()) 0.3 else shared.sumOf { t -> abs(a.traits.getValue(t.key) - b.traits.getValue(t.key)).toDouble() / (t.max - t.min) } / shared.size
        // A little chemistry nobody can explain, fixed per pair.
        val spark = Math.floorMod((minOf(a.id, b.id) + maxOf(a.id, b.id)).hashCode(), 3) - 1
        return (3 - 5 * diff + (warmth(a) + warmth(b)) / 10 + spark).roundToInt().coerceIn(-2, 4)
    }

    fun label(score: Int, en: Boolean = false) = when {
        score <= -30 -> if (en) "rivals" else "Rivalen"
        score < 0 -> if (en) "cool" else "kühl zueinander"
        score < 25 -> if (en) "acquaintances" else "Bekannte"
        score < 60 -> if (en) "friends" else "befreundet"
        else -> if (en) "best friends" else "beste Freunde"
    }

    fun emoji(score: Int) = when { score <= -30 -> "⚡"; score < 0 -> "🧊"; score < 25 -> "👋"; score < 60 -> "🤝"; else -> "💛" }

    /** [a] and [b] met at [place]: both bonds move; friends pass on one thing each knows about the player. */
    fun meet(a: Character, b: Character, place: String, time: Long): Pair<Character, Character> {
        val d = delta(a, b)
        val ab = a.bonds.firstOrNull { it.id == b.id } ?: Bond(b.id, b.name)
        val ba = b.bonds.firstOrNull { it.id == a.id } ?: Bond(a.id, a.name)
        val score = (ab.score + d).coerceIn(-100, 100)
        fun gossip(from: Character, to: Character, bond: Bond): List<String> {
            if (score < 25) return bond.heard
            val known = to.playerFacts + to.bonds.flatMap { it.heard }
            val news = app.velthar.ai.Facts.tellable(from.playerFacts).lastOrNull { f -> known.none { it.equals(f, true) } } ?: return bond.heard
            return (bond.heard + news).takeLast(MAX_HEARD)
        }
        fun since(old: Long, was: Boolean, now: Boolean) = if (!now) 0L else if (was) old else time
        fun mark(x: Bond) = x.copy(friendsSince = since(x.friendsSince, x.score >= 25, score >= 25), rivalsSince = since(x.rivalsSince, x.score <= -30, score <= -30))
        val newAb = mark(ab).copy(name = b.name, score = score, met = ab.met + 1, place = place, lastMet = time, heard = gossip(b, a, ab))
        val newBa = mark(ba).copy(name = a.name, score = score, met = ba.met + 1, place = place, lastMet = time, heard = gossip(a, b, ba))
        return a.copy(bonds = a.bonds.filter { it.id != b.id } + newAb) to b.copy(bonds = b.bonds.filter { it.id != a.id } + newBa)
    }

    /** Prompt lines: who they are close to or can't stand, and what friends told them about the player. */
    fun note(c: Character, alive: Set<String>? = null): String {
        val bs = c.bonds.filter { alive == null || it.id in alive }.sortedByDescending { abs(it.score) }.take(5)
        if (bs.isEmpty()) return ""
        return buildString {
            append("- Beziehungen zu anderen Begleitern (ihr lebt in derselben Welt und trefft euch auch ohne den Spieler; darauf darfst du dich beziehen): ")
            append(bs.joinToString("; ") { "${it.name.callName()}: ${label(it.score)} (${it.met}× getroffen${if (it.place.isNotBlank()) ", zuletzt ${it.place}" else ""})" })
            val heard = bs.flatMap { b -> app.velthar.ai.Facts.tellable(b.heard).map { "von ${b.name.callName()}: $it" } }
            if (heard.isNotEmpty()) append("\n- Über den Spieler gehört (nicht von ihm selbst – darfst du verraten, woher du es weißt): " + heard.joinToString(" | "))
        }
    }

    /**
     * Per-turn drama: jealous when the player spends a lot of time with someone this character can't stand, loyal when
     * a friend comes up, prickly when a rival does. [recentWith] = player messages per character id in the last 48 h.
     */
    fun drama(c: Character, userText: String, recentWith: Map<String, Int>): String {
        val words = app.velthar.ai.Recall.terms(userText).toSet()
        fun named(b: Bond) = app.velthar.ai.Recall.terms(b.name.callName()).any { it in words }
        val out = mutableListOf<String>()
        c.bonds.forEach { b ->
            val n = b.name.callName()
            when {
                b.score >= 25 && named(b) -> out += "$n und du seid ${label(b.score)}: redet der Spieler schlecht über $n, nimmst du $n in Schutz; redet er gut, freut es dich."
                b.score < 0 && named(b) -> out += "Du und $n seid ${label(b.score)} – das darf man merken, wenn $n erwähnt wird."
                b.score < 0 && (recentWith[b.id] ?: 0) >= 6 -> out += "Der Spieler hat zuletzt viel Zeit mit $n verbracht, mit dem/der du ${label(b.score)} bist. " +
                    "Lass es höchstens einmal spitz durchscheinen, wenn es passt – nie besitzergreifend, keine Szene erzwingen."
            }
        }
        return if (out.isEmpty()) "" else " | ANDERE BEGLEITER: " + out.take(2).joinToString(" ")
    }

    /** One line for the UI, e.g. "🤝 befreundet · 4× getroffen, zuletzt 🍺 Taverne". */
    fun line(b: Bond) = "${emoji(b.score)} ${tr(label(b.score), label(b.score, true))} · " +
        tr("${b.met}× getroffen", "met ${b.met}×") + if (b.place.isNotBlank()) tr(", zuletzt ${b.place}", ", last at ${b.place}") else ""
}
