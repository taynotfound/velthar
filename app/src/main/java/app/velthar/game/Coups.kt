package app.velthar.game

import app.velthar.ai.Prompts
import app.velthar.data.*

/**
 * The big job: a burglary with up to four of your people. First you sit round the plan and argue, then you do it, stage by
 * stage, as a text adventure with dice. How far you are and how loud it was follows from the dice that fell, never from the
 * narrator, so a move taken back is taken back here, too.
 */
object Coups {
    enum class Role(val emoji: String, private val de: String, private val en: String, val skill: String, private val doesDe: String, private val doesEn: String) {
        LOCK("🗝️", "Finger", "Fingers", "Geschick", "Schlösser, Tresore, Taschen", "Locks, safes, pockets"),
        CHARM("🎭", "Ablenkung", "Distraction", "Überreden", "Reden, bezaubern, Lärm machen", "Talk, charm, make a noise"),
        WATCH("👁️", "Wache", "Lookout", "Wahrnehmung", "Aufpassen, warnen, Wege finden", "Watch, warn, find ways"),
        BRAINS("🧠", "Kopf", "Brains", "Wissen", "Rätsel, Pläne, Notlösungen", "Riddles, plans, plan B");
        val title get() = tr(de, en); val does get() = tr(doesDe, doesEn) }
    const val ME = "me"; const val MOST = 4; const val NOTES = 4; const val LOUD = 5; const val LONGEST = 600
    /** The stage where the loot is. After it only the way out is left. */
    const val VAULT = 3
    const val TABLE = "coup"; const val BACK = "⏪ "

    fun target(c: Coup?) = c?.let { CoupTargets.of(it.target) }
    /** 1 to 3: how well somebody is made for it. */
    fun fit(c: Character, r: Role) = when { c.kindOf == Kind.PET -> if (r == Role.WATCH || r == Role.CHARM) 2 else 1; Helpers.able(c, r.skill) -> 3; else -> 1 + (Math.floorMod((c.id + r.name).hashCode(), 5) / 3) }
    /** Everybody gets what suits them best; what is left over is yours. */
    fun cast(crew: List<Character>): Map<String, String> { val left = Role.entries.toMutableList(); val out = mutableMapOf<String, String>(); val free = crew.toMutableList()
        while (left.isNotEmpty() && free.isNotEmpty()) { val (c, r) = free.flatMap { c -> left.map { c to it } }.maxBy { (c, r) -> fit(c, r) }; out[r.name] = c.id; free -= c; left -= r }
        left.forEach { out[it.name] = ME }; return out }
    fun give(c: Coup, r: Role, who: String): Coup { val had = c.roles[r.name] ?: ME; val other = c.roles.entries.firstOrNull { it.value == who && it.key != r.name }?.key
        return c.copy(roles = c.roles + (r.name to who) + (if (other != null && who != ME) mapOf(other to had) else emptyMap())) }

    /** Where the job stands. [left]: notes that have not been used for a look back yet. */
    data class Stand(val stage: Int = 0, val alarm: Int = 0, val tries: Int = 0, val blown: Boolean = false, val got: Boolean = false, val done: Boolean = false, val used: List<String> = emptyList())
    fun stand(messages: List<ChatMessage>, stages: Int = 5): Stand { var s = Stand(); val last = stages - 1
        fun on() { s = if (s.stage >= last) s.copy(done = true) else s.copy(stage = s.stage + 1, tries = 0, got = s.got || s.stage == VAULT) }
        messages.filter { it.role == "user" && !it.text.startsWith("(") }.forEach { m -> if (s.done) return@forEach
            val r = m.roll; when {
                m.text.startsWith(BACK) -> { s = s.copy(used = s.used + m.text.removePrefix(BACK).trim()); on() }
                r != null -> { val e = Checks.end(r); val louder = when (e) { Checks.End.TRIUMPH -> -1; Checks.End.SUCCESS -> 0; Checks.End.PRICE, Checks.End.FAIL -> 1; Checks.End.FUMBLE -> 2 }
                    s = s.copy(alarm = if (s.blown) LOUD else (s.alarm + louder).coerceIn(0, LOUD), tries = s.tries + 1); if (e.good || s.tries >= 2) on() }
                else -> { s = s.copy(tries = s.tries + 1); if (s.tries >= 2) on() } }
            // Too loud: whatever stage it was, now everybody runs.
            if (s.alarm >= LOUD && !s.blown) s = s.copy(blown = true, stage = maxOf(s.stage, last), tries = if (s.stage >= last) s.tries else 0) }
        return s }
    fun stand(s: Story) = stand(s.messages.dropLastWhile { it.role == "user" }, target(s.coup)?.stages?.size ?: 5)
    fun left(s: Story): List<String> = s.coup?.notes.orEmpty().let { n -> val used = stand(s.messages).used; n.filter { it !in used } }
    fun may(s: Story) = s.coup != null && stand(s).done
    fun act(s: Stand) = when { s.stage <= 1 -> 1; s.stage <= VAULT -> 2; else -> 3 }
    /** Who lends a hand at this stage, because it was agreed: always, and better than somebody who only happens to stand there. */
    fun duty(s: Story, crew: List<Character>): Pair<String, Helpers.Helper>? { if (s.coup == null) return null; val t = target(s.coup) ?: return null; val r = t.stages[stand(s).stage].role; val c = crew.firstOrNull { it.id == s.coup!!.roles[r.name] && !it.dead } ?: return null; return label(r.skill) to Helpers.Helper(c.name, 2 + fit(c, r)) }

    enum class Haul(val emoji: String, private val de: String, private val en: String, val coins: Int) { CLEAN("💎", "Lautlos", "Without a sound", 60), LOUD("💰", "Laut, aber mit Beute", "Loud, but with the loot", 40), EMPTY("🏃", "Mit leeren Händen", "Empty-handed", 10); val title get() = tr(de, en) }
    fun haul(s: Story): Haul = stand(s).let { if (!it.got) Haul.EMPTY else if (it.alarm <= 1 && !it.blown) Haul.CLEAN else Haul.LOUD }

    // ---- round the table
    private fun plan(t: CoupTargets.Target) = t.stages.mapIndexed { i, s -> "${i + 1}. ${s.place}: ${s.snag}" + if (i == VAULT) " (hier ist die BEUTE)" else "" }.joinToString("\n")
    private fun who(c: Coup, r: Role, crew: List<Character>, player: String) = crew.firstOrNull { it.id == c.roles[r.name] }?.name?.callName() ?: player
    private fun jobs(c: Coup, crew: List<Character>, player: String) = Role.entries.joinToString(", ") { "${it.title}: ${who(c, it, crew, player)}" }

    fun system(c: Coup, crew: List<Character>, player: String, sheet: (Character) -> String, rules: String): String { val t = target(c)!!; return """
Am Tisch im Hinterzimmer: $player plant mit ${crew.joinToString { it.name.callName() }} einen Coup in einem Text-Abenteuer. Vor ihnen liegt der Grundriss. Schreibe auf ${Prompts.LANG}, was die Figuren sagen.
${Prompts.LANG_STYLE}
DAS ZIEL: ${t.title}. Beute: ${t.loot}. ${t.hook}
DER GRUNDRISS:
${plan(t)}
WER WAS MACHT: ${jobs(c, crew, player)}
AUF DEM ZETTEL STEHT: ${c.notes.joinToString(" | ").ifBlank { "noch nichts" }}
FIGUREN:
${crew.joinToString("\n", transform = sheet)}
$rules
SO REDEN SIE:
- Ein bis drei Figuren antworten, jede 8 bis 35 Wörter, in eigener Stimme, mit dem, was sie können und fürchten. Sie fallen sich ins Wort, zweifeln, haben alberne Ideen. Mindestens ein Einwand oder Gegenvorschlag, der sich auf eine bestimmte Stelle im Grundriss bezieht. Tiere sprechen nicht, sie tun etwas (auch mit dem Plan).
- Sie beantworten, was $player gesagt hat, und bringen es voran. Wer mit seiner Aufgabe unglücklich ist, sagt es einmal.
- Alles ist Abenteuer: Tricks, Verkleidung, Timing. Keine echten Anleitungen, wie man Schlösser, Alarmanlagen oder Konten überwindet.
- Der Coup beginnt noch nicht. Niemand spricht für $player.
- Sobald jemand etwas zusagt, besorgt oder vorbereitet (eine Wurst für den Hund, eine Verkleidung, ein Zeichen), kommt genau das auf den Zettel: <plan>…</plan>, höchstens 12 Wörter, konkret, mit Namen. Das gelingt in fast jeder Runde; weglassen nur, wenn wirklich niemand etwas zugesagt hat oder es schon dasteht.
- Ob $player Mann oder Frau ist, bleibt offen, wenn es nirgends steht.
FORMAT: für jede Figur <say who="NAME">Text</say>, dann höchstens ein <plan>…</plan>. Sonst nichts.
""".trim() }
    fun opening(c: Coup) = tr("*Ich rolle den Grundriss aus.* Also. Wie machen wir es?", "*I roll out the plan.* So. How do we do this?")
    fun talk(c: Coup, crew: List<Character>): List<ChatMessage> { val out = mutableListOf<ChatMessage>()
        c.talk.takeLast(24).forEach { l -> if (l.who == ME) out += ChatMessage("user", l.text) else { val say = "<say who=\"${crew.firstOrNull { it.id == l.who }?.name ?: "?"}\">${l.text}</say>"; if (out.lastOrNull()?.role == "assistant") out[out.lastIndex] = out.last().copy(text = out.last().text + "\n" + say) else out += ChatMessage("assistant", say) } }
        return out.dropWhile { it.role == "assistant" } }
    fun note(raw: String, have: List<String>): String? = Regex("<plan>(.*?)(?:</plan>|$)", RegexOption.DOT_MATCHES_ALL).find(raw)?.groupValues?.get(1)?.replace(Regex("<[^>]*>|\\s+"), " ")?.trim()?.trim('"', '„', '“', '.', '-', ' ')?.take(110)?.takeIf { n -> n.length >= 6 && n != "…" && have.none { it.equals(n, true) } }

    // ---- the job itself
    fun story(c: Coup, crew: List<Character>, player: String, taken: Collection<String>): Story { val t = target(c)!!; var title = t.title; while (title in taken) title = Endings.nextTitle(title)
        return Story(title = title, worldId = t.world, genre = tr("Der große Coup", "The Big Job"), companionIds = crew.map { it.id }, coup = c.copy(talk = c.talk.takeLast(12)), state = GameState(location = t.stages[0].place, time = tr("Tag 1, 22:40", "Day 1, 22:40"), conflict = tr("${t.loot.replaceFirstChar { it.uppercase() }} holen und ungesehen verschwinden", "Get ${t.loot} and vanish unseen")),
            hook = t.hook + "\nFÜR DEN ERZÄHLER: Ein Gaunerstück, spannend und komisch, niemand stirbt. Die Beute: ${t.loot}. Aufgaben: ${jobs(c, crew, player)}. Der Plan ist geschmiedet; die erste Szene beginnt am ersten Ort des Grundrisses, mitten in der Bewegung." +
                c.talk.takeLast(4).takeIf { it.isNotEmpty() }?.joinToString(" | ", "\nZuletzt am Tisch: ") { l -> (crew.firstOrNull { it.id == l.who }?.name?.callName() ?: player) + ": " + l.text.replace("\n", " ").take(180) }.orEmpty()) }

    /** For the narrator, every turn. [messages]: with the move that is being told. */
    fun told(s: Story, messages: List<ChatMessage>, crew: List<Character>, player: String): String { val c = s.coup ?: return ""; val t = target(c) ?: return ""; if (s.ending != null) return ""
        val now = stand(messages); val before = stand(messages.dropLast(1)); val at = t.stages[now.stage]; val back = messages.lastOrNull { it.role == "user" }?.text?.takeIf { it.startsWith(BACK) }?.removePrefix(BACK)
        val way = when { now.done -> "Die Flucht gelingt in dieser Szene${if (now.got) " mit der Beute (${t.loot})" else ", aber ohne die Beute"}. Bring alle in Sicherheit, gib ihnen einen Atemzug und einen Satz. Kein neues Hindernis."
            now.blown && !before.blown -> "ALARM! Jetzt weiß es das ganze Haus. ${if (now.got) "Die Beute habt ihr." else "Die Beute ist unerreichbar geworden, der Weg dorthin ist zu."} Alles rennt; die Szene wechselt sofort hierher: »${at.place}«."
            now.stage > before.stage -> "Die Etappe »${t.stages[before.stage].place}« ist geschafft${if (before.stage == VAULT) ", die Beute (${t.loot}) ist in euren Händen" else ""}. Die Szene endet am nächsten Ort: »${at.place}«."
            messages.none { it.role == "assistant" } -> "Die erste Szene: Ihr kommt hier an, »${at.place}«, und seht zum ersten Mal, was der Grundriss verschwiegen hat."
            else -> "Ihr seid noch hier: »${at.place}«. Die Lage hat sich verändert." }
        return " | COUP »${t.title}«: $way ETAPPE ${now.stage + 1} von ${t.stages.size}. Schreib in <state> location genau »${at.place}«. HINDERNIS HIER: ${at.snag}. Zuständig (${at.role.title}): ${who(c, at.role, crew, player)}." +
            " ALARM ${now.alarm} von $LOUD: " + (when (now.alarm) { 0 -> "niemand ahnt etwas"; 1 -> "jemand hat kurz aufgesehen"; 2 -> "jemand sucht nach dem Geräusch"; 3 -> "Wachen gehen zu zweit, Lichter gehen an"; 4 -> "ein Fehler noch, dann bricht es los"; else -> "alle sind hinter euch her" }) + "." +
            (if (now.alarm > before.alarm) " Zeig, wodurch es gerade lauter wurde." else "") +
            (if (back != null) " RÜCKBLENDE: Erzähl zuerst in zwei bis vier Sätzen, abgesetzt mit einer eigenen Zeile »Zwei Abende vorher« (auf ${Prompts.LANG}), wie genau das am Tisch vorbereitet wurde: „$back“. Dann zurück in die Gegenwart: Es zahlt sich aus und löst das Hindernis von eben elegant, ohne Lärm." else "") +
            (if (now.done) " Die Optionen: was man nach einem Coup tut, ohne Klammern." else " Alle drei OPTIONEN packen das Hindernis dieser Etappe an, auf drei verschiedene Arten, jede mit Klammer; eine davon über ${who(c, at.role, crew, player)}: \"OPTION: [${at.role.skill} mittel] …\".") }

    /** For the last page. */
    fun ending(s: Story): String { val c = s.coup ?: return ""; val t = target(c) ?: return ""; return "\nDER COUP: ${when (haul(s)) { Haul.CLEAN -> "Die Beute (${t.loot}) ist geholt, und bis heute weiß niemand, wie."; Haul.LOUD -> "Die Beute (${t.loot}) ist geholt, aber die halbe Stadt hat es gehört."; Haul.EMPTY -> "Die Beute (${t.loot}) ist nicht geholt; alle sind entkommen, mit leeren Händen und einer guten Geschichte." }} Zeig auf dieser Seite, was mit der Beute geschieht oder was an ihrer Stelle bleibt, was der Bestohlene am Morgen vorfindet, und einen letzten Augenblick der Bande zusammen." }

    /** What the paper makes of it, a week long. */
    fun headline(s: Story): Gazette.Item? { val t = target(s.coup) ?: return null; if (s.ending == null) return null
        return when (haul(s)) { Haul.CLEAN -> Gazette.Item("💎", tr("Spurlos: ${t.title}", "Without a trace: ${t.title}"), tr("Verschwunden ist: ${t.loot}. Die Wache tappt im Dunkeln und bittet um Kerzen.", "Gone: ${t.loot}. The watch is in the dark and asks for candles."))
            Haul.LOUD -> Gazette.Item("🚨", tr("Einbruch mit Getöse: ${t.title}", "Burglary with a bang: ${t.title}"), tr("Verschwunden ist: ${t.loot}. Zeugen gibt es viele, und jeder beschreibt jemand anderen.", "Gone: ${t.loot}. There are many witnesses, and each describes somebody else."))
            Haul.EMPTY -> Gazette.Item("🏃", tr("Einbrecher gehen leer aus: ${t.title}", "Burglars leave with nothing: ${t.title}"), tr("Noch an Ort und Stelle: ${t.loot}. Gefunden wurde nur ein einzelner Schuh.", "Still where it was: ${t.loot}. All that was found was a single shoe.")) } }
}
