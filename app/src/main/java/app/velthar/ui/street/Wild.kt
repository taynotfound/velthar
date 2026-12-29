package app.velthar.ui.street

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import app.velthar.data.tr
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** An animal of the town that belongs to nobody: it roams round its [home], and [shy] ones run or fly from whoever comes close. */
internal class Critter(val body: Person, private var home: Offset, private val range: Float, val shy: Boolean, private val rnd: Random) {
    private var to = home; private var wait = rnd.nextFloat() * 6f; private var fright = 0f
    /** Seconds it goes on following whoever was kind to it. */
    var friend = 0f
    val tame get() = !shy && body.y < 0.1f

    fun step(dt: Float, town: Ground, you: Offset, running: Boolean) { val b = body; val kind = b.beast!!; val near = hypot(b.x - you.x, b.z - you.y)
        friend -= dt; fright -= dt; wait -= dt
        if (shy && fright <= 0f && near < (if (running) 4.2f else 2.4f)) { fright = if (kind.flies) 3.4f else 1.8f; val a = atan2(b.x - you.x, b.z - you.y) + rnd.nextFloat() * 1.2f - 0.6f; val far = if (kind.flies) 11f else 5f
            to = town.push(Offset(b.x + sin(a) * far, b.z + cos(a) * far), 0.3f); if (kind.flies) home = to; wait = 0f }
        if (friend > 0f && near > 1.7f) { val a = atan2(b.x - you.x, b.z - you.y); to = Offset(you.x + sin(a) * 1.3f, you.y + cos(a) * 1.3f); wait = 0f }
        else if (friend <= 0f && fright <= 0f && wait < -14f || to == home && wait < 0f && hypot(b.x - home.x, b.z - home.y) < 0.4f && range > 0f) { val a = rnd.nextFloat() * Mesh.TAU; val r = range * (0.35f + 0.65f * rnd.nextFloat()); to = town.push(Offset(home.x + sin(a) * r, home.y + cos(a) * r), 0.3f); wait = 0f }
        val dx = to.x - b.x; val dz = to.y - b.z; val d = hypot(dx, dz); val fast = if (fright > 0f) (if (kind.flies) 5.5f else 4.2f) else if (friend > 0f) (near * 1.7f).coerceIn(1.2f, 7f) else 0.45f + kind.tall * 0.5f
        val go = if (wait > 0f || d < 0.12f) 0f else minOf(fast * dt, d)
        if (go > 0f) { val was = Offset(b.x, b.z); val o = if (b.y > 0.5f) Offset(b.x + dx / d * go, b.z + dz / d * go) else town.push(Offset(b.x + dx / d * go, b.z + dz / d * go), 0.25f); b.x = o.x; b.z = o.y; b.phase += go * 2.5f; b.yaw = turned(b.yaw, atan2(dx, dz), 7f * dt)
            if (hypot(o.x - was.x, o.y - was.y) < go * 0.25f) { to = Offset(b.x, b.z); wait = 2f } }                        // something is in the way
        else if (wait < -0.5f && d < 0.12f) { wait = 2.5f + rnd.nextFloat() * 7f; if (friend <= 0f) to = home }
        val speed = go / dt.coerceAtLeast(1e-3f)
        if (kind.flies) { val up = fright > 0.5f && d > 1.2f; b.y += ((if (up) 3.2f else 0f) - b.y) * (dt * (if (up) 1.9f else 1.6f)).coerceAtMost(1f); b.stride = if (b.y > 0.06f) 1f else if (go > 0f) 0.3f else 0f }
        else b.stride += ((speed / Street.RUN * 1.25f / kind.tall.coerceIn(0.5f, 1f)).coerceIn(0f, 1.1f) - b.stride) * (dt * 8f).coerceAtMost(1f) }
    private fun turned(from: Float, want: Float, most: Float): Float { var d = (want - from) % Mesh.TAU; if (d > Math.PI) d -= Mesh.TAU; if (d < -Math.PI) d += Mesh.TAU; return from + d.coerceIn(-most, most) }

    companion object {
        private val COATS = mapOf(Animals.Kind.CAT to listOf(0xFF917861, 0xFF3A3436, 0xFFC98A4B, 0xFF8A8580), Animals.Kind.DOG to listOf(0xFFC08A4E, 0xFF6B4A32, 0xFF4A4644, 0xFFD9C29A), Animals.Kind.HORSE to listOf(0xFFA48968, 0xFF6A4228, 0xFF6B4A36, 0xFFD8CDBB), Animals.Kind.CHICKEN to listOf(0xFFE5D3AA, 0xFFB9683A, 0xFFF1ECE0), Animals.Kind.GOAT to listOf(0xFFE5D5AE, 0xFF9A7A58))
        /** Who lives in a town of [world], each with how far it roams. */
        fun of(world: String, town: Int = 0): List<Pair<Animals.Kind, Float>> = when (world) {
            "neonia" -> listOf(Animals.Kind.RAT to 4f, Animals.Kind.RAT to 4f, Animals.Kind.RAVEN to 3f, Animals.Kind.RAVEN to 3f, Animals.Kind.CAT to 5f, Animals.Kind.DOG to 7f)
            "aschezeit" -> listOf(Animals.Kind.RAVEN to 3f, Animals.Kind.RAVEN to 3f, Animals.Kind.RAVEN to 3f, Animals.Kind.RAT to 4f, Animals.Kind.DOG to 7f)
            "carmesin" -> listOf(Animals.Kind.RAVEN to 3f, Animals.Kind.RAVEN to 3f, Animals.Kind.RAVEN to 3f, Animals.Kind.CAT to 5f, Animals.Kind.CAT to 5f, Animals.Kind.OWL to 2f, Animals.Kind.HORSE to 1.6f)
            else -> List(3) { (if (town % 3 == 1) Animals.Kind.DUCK else Animals.Kind.CHICKEN) to 2.4f } + FARM[Math.floorMod(town, FARM.size)].map { it to 3f } + listOf( Animals.Kind.HORSE to 1.6f, Animals.Kind.CAT to 5f, Animals.Kind.DOG to 7f, Animals.Kind.RAVEN to 3f, Animals.Kind.RAVEN to 3f) }
        private val FARM = listOf(listOf(Animals.Kind.SHEEP, Animals.Kind.GOAT), listOf(Animals.Kind.COW, Animals.Kind.PIG), listOf(Animals.Kind.DONKEY, Animals.Kind.SHEEP), listOf(Animals.Kind.PIG, Animals.Kind.GOAT), listOf(Animals.Kind.DONKEY, Animals.Kind.COW))
        private val LARGE = setOf(Animals.Kind.HORSE, Animals.Kind.SHEEP, Animals.Kind.COW, Animals.Kind.DONKEY)
        /** Beside the streets of [town]; the same ones in the same places every time. */
        fun all(town: Ground): List<Critter> { if (town is TinyTown) return town.beasts; if (town is RingTown) return town.beasts; if (town is PlaceTown) return about(town); if (town.ways.isEmpty()) return emptyList(); val rnd = Random(town.world.hashCode() * 7 + town.ways.size); var flock = Offset.Zero; var last: Animals.Kind? = null
            return of(town.world, town.ways.size).mapIndexed { i, (kind, range) ->
                val own = if (kind == last) Offset(flock.x + rnd.nextFloat() * 3f - 1.5f, flock.y + rnd.nextFloat() * 3f - 1.5f) else { val (a, b) = town.ways[(i * 7 + 2) % town.ways.size]; val l = StreetTown.dist(a, b).coerceAtLeast(1f); val u = (b - a) / l; val side = if (rnd.nextBoolean()) 1f else -1f; a + (b - a) * (0.25f + 0.5f * rnd.nextFloat()) + Offset(-u.y, u.x) * (side * (if (kind in LARGE) 5f else 3.4f)) }
                val at = town.push(own, 0.5f); flock = at; last = kind; val coat = COATS[kind]?.random(rnd)?.let { Color(it) } ?: kind.fur
                Critter(Person("wild$i", at.x, at.y, rnd.nextFloat() * Mesh.TAU, null, coat, coat, kind.under(coat), 0f, true, 0.92f + rnd.nextFloat() * 0.16f, beast = kind), at, range, kind in SHY, Random(i * 31 + 5)) } }
        private fun of(room: app.velthar.ui.Room): List<Animals.Kind> { return when (room) {
            app.velthar.ui.Room.WOODS -> listOf(Animals.Kind.DEER, Animals.Kind.RABBIT, Animals.Kind.HEDGEHOG); app.velthar.ui.Room.GARDEN -> listOf(Animals.Kind.PEACOCK, Animals.Kind.HEDGEHOG); app.velthar.ui.Room.CAMP -> listOf(Animals.Kind.DONKEY, Animals.Kind.OWL)
            app.velthar.ui.Room.WATERSIDE -> listOf(Animals.Kind.DUCK, Animals.Kind.DUCK, Animals.Kind.FROG); app.velthar.ui.Room.HARBOUR -> listOf(Animals.Kind.GULL, Animals.Kind.GULL, Animals.Kind.CAT); app.velthar.ui.Room.GRAVEYARD, app.velthar.ui.Room.RUINS -> listOf(Animals.Kind.RAVEN, Animals.Kind.RAVEN)
            app.velthar.ui.Room.PASS -> listOf(Animals.Kind.GOAT); app.velthar.ui.Room.DESERT -> listOf(Animals.Kind.SALAMANDER); app.velthar.ui.Room.ALLEY -> listOf(Animals.Kind.CAT, Animals.Kind.RAT); app.velthar.ui.Room.CAVE, app.velthar.ui.Room.DUNGEON -> listOf(Animals.Kind.RAT); app.velthar.ui.Room.STABLE -> listOf(Animals.Kind.CHICKEN); app.velthar.ui.Room.RAVENRY -> List(3) { Animals.Kind.RAVEN }; else -> emptyList() } }
        /** Round about the scene of an adventure or an evening out. In other times and worlds of steel there are none. */
        private fun about(town: PlaceTown): List<Critter> { if (town.world == "neonia") return emptyList(); val rnd = Random(town.seed * 31 + town.room.ordinal)
            return of(town.room).mapIndexedNotNull { i, kind -> val spot = (0..11).map { val a = rnd.nextFloat() * Mesh.TAU; val r = (if (town.indoors) 2f else 5f) + rnd.nextFloat() * 2.5f; town.push(Offset(sin(a) * r, cos(a) * r), 0.5f) }.firstOrNull { p -> town.free(p, 0.4f) && hypot(p.x - town.start.x, p.y - town.start.y) > 2.5f } ?: return@mapIndexedNotNull null
                val coat = COATS[kind]?.random(rnd)?.let { Color(it) } ?: kind.fur; Critter(Person("wild$i", spot.x, spot.y, rnd.nextFloat() * Mesh.TAU, null, coat, coat, kind.under(coat), 0f, true, 0.95f + rnd.nextFloat() * 0.1f, beast = kind), spot, 2.2f, kind in SHY && town.room != app.velthar.ui.Room.RAVENRY, Random(town.seed + i * 31)) } }
        private val SHY = setOf(Animals.Kind.RAVEN, Animals.Kind.OWL, Animals.Kind.RAT, Animals.Kind.CHICKEN, Animals.Kind.RABBIT, Animals.Kind.DUCK, Animals.Kind.GULL, Animals.Kind.DEER)
    }
}

/** What an animal does when it is stroked; [name] when it has one. */
internal fun strokeLine(kind: Animals.Kind, name: String?, n: Int): String { val who = name ?: kind.label(); fun of(vararg all: String) = all[Math.floorMod(n, all.size)]
    return when (kind) {
        Animals.Kind.DOG, Animals.Kind.HUSKY -> of(tr("$who wedelt so heftig, dass der ganze Hund wackelt.", "$who wags so hard the whole dog wobbles."), tr("$who lehnt sich gegen dein Bein. Du gehst jetzt nirgendwohin.", "$who leans against your leg. You're not going anywhere now."), tr("$who rollt sich auf den Rücken. Bauch, bitte.", "$who rolls over. Belly, please."))
        Animals.Kind.WOLF -> of(tr("$who schließt halb die Augen und brummt.", "$who half closes its eyes and rumbles."), tr("$who schnuppert an deiner Hand und legt den Kopf hinein.", "$who sniffs your hand and rests its head in it."))
        Animals.Kind.CAT -> of(tr("$who schnurrt. Leise, aber deutlich.", "$who purrs. Quietly, but clearly."), tr("$who erlaubt genau vier Streichler. Das war der vierte.", "$who allows exactly four strokes. That was the fourth."), tr("$who streicht dir um die Beine.", "$who winds around your legs."))
        Animals.Kind.FOX -> of(tr("$who kneift die Augen zu und lächelt. Füchse können das.", "$who squints and smiles. Foxes can do that."), tr("$who prüft nebenbei deine Taschen.", "$who checks your pockets while at it."))
        Animals.Kind.RAVEN, Animals.Kind.OWL, Animals.Kind.PARROT -> of(tr("$who plustert sich auf und lässt sich den Nacken kraulen.", "$who fluffs up and lets you scratch its neck."), tr("$who zupft an deinem Ärmel. Das ist Zuneigung. Vermutlich.", "$who tugs at your sleeve. That's affection. Probably."))
        Animals.Kind.GOAT -> of(tr("$who kaut nachdenklich an deinem Ärmel.", "$who thoughtfully chews your sleeve."), tr("$who stupst dich an. Freundlich. Diesmal.", "$who nudges you. Kindly. This time."))
        Animals.Kind.HORSE -> of(tr("$who schnaubt dir warm in die Hand.", "$who snorts warmly into your hand."), tr("$who legt dir den schweren Kopf auf die Schulter.", "$who rests its heavy head on your shoulder."))
        Animals.Kind.SHEEP -> of(tr("Deine Hand verschwindet in der Wolle. $who mäht zufrieden.", "Your hand vanishes in the wool. $who bleats contentedly."), tr("$who ist weicher als jedes Kissen im Gasthaus.", "$who is softer than any pillow at the inn."))
        Animals.Kind.BEAR -> tr("$who brummt so tief, dass du es in den Stiefeln spürst.", "$who hums so deep you feel it in your boots."); Animals.Kind.DRAGON -> tr("$who ist warm wie ein Ofen und pustet ein Rauchkringelchen.", "$who is warm as a stove and puffs a little smoke ring.")
        Animals.Kind.FROG -> tr("$who quakt. Es klingt höflich.", "$who croaks. It sounds polite.")
        Animals.Kind.BEETLE -> of(tr("$who klappert mit den Zangen. Das Geschäft gilt.", "$who clicks its jaws. The deal is on."), tr("$who läuft dir über die Hand und tut, als wäre sie eine Brücke.", "$who walks across your hand as if it were a bridge."))
        Animals.Kind.HEDGEHOG -> of(tr("$who stellt die Stacheln auf. Dann überlegt es sich der Bauch anders.", "$who raises its spines. Then the belly changes its mind."), tr("$who schnauft empört und bleibt trotzdem sitzen.", "$who huffs indignantly and stays anyway."))
        Animals.Kind.PEACOCK -> of(tr("$who wartet, bis du ausreichend gestaunt hast.", "$who waits until you have marvelled enough."), tr("$who lässt genau eine Feder berühren. Eine.", "$who lets you touch exactly one feather. One."))
        Animals.Kind.WIGHT -> of(tr("$who hält ganz still. Danach fehlt dir ein Knopf.", "$who keeps very still. Afterwards you are one button short."), tr("$who schließt die Bernsteinaugen und summt.", "$who closes those amber eyes and hums."))
        Animals.Kind.IMP -> of(tr("$who kichert und hat plötzlich einen deiner Knöpfe in der Hand.", "$who giggles and is suddenly holding one of your buttons."), tr("$who ist wärmer, als er sein sollte.", "$who is warmer than it should be."))
        Animals.Kind.SALAMANDER -> tr("$who ist glatt und warm und blinzelt mit einem Auge nach dem anderen.", "$who is smooth and warm and blinks one eye after the other."); Animals.Kind.GULL -> tr("$who lässt sich streicheln und beobachtet dabei dein Brot.", "$who lets you stroke it while watching your bread."); Animals.Kind.DUCK -> tr("$who schnattert dir etwas sehr Wichtiges.", "$who quacks something very important at you.")
        Animals.Kind.PIG -> tr("$who grunzt und schubbert sich an deinem Knie.", "$who grunts and scratches itself on your knee."); Animals.Kind.COW -> tr("$who schaut dich lange an und leckt dir dann den Ärmel nass.", "$who looks at you for a long time, then licks your sleeve wet."); Animals.Kind.DEER -> tr("$who hält den Atem an. Du auch.", "$who holds its breath. So do you."); Animals.Kind.DONKEY -> tr("$who legt die Ohren nach vorn. Mehr Lob gibt es von einem Esel nicht.", "$who turns its ears forward. A donkey gives no higher praise.")
        else -> tr("$who hält ganz still und genießt es.", "$who keeps very still and enjoys it.") } }
