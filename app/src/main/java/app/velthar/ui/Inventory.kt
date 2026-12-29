package app.velthar.ui

import app.velthar.data.callName
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.data.Character
import app.velthar.data.items
import app.velthar.data.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Keyword → emoji, German and English. First match wins, so specific words come first. */
private val ITEM_ICONS = listOf(
    listOf("handschuh", "glove", "gauntlet", "mitten") to "🧤", listOf("helm", "helmet") to "🪖", listOf("kochtopf", "cooking pot", "kessel", "cauldron") to "🍲", listOf("riemen", "strap", "gürtel", "belt") to "🎗️", listOf("schuh", "shoe", "stiefel", "boots") to "🥾",
    listOf("tafel", "tablet") to "📝", listOf("gambeson", "rüstung", "armour", "armor") to "🦺", listOf("beil", "hatchet") to "🪓", listOf("seife", "soap") to "🧼", listOf("nadel", "needle", "garn", "thread") to "🧵",
    listOf("ring") to "💍", listOf("knopf", "knöpf", "button") to "🔘", listOf("löffel", "spoon") to "🥄",
    listOf("käfer", "beetle", "insekt") to "🐞", listOf("karte", "map") to "🗺️", listOf("kompass", "compass") to "🧭",
    listOf("bogen", "bow") to "🏹", listOf("pfeil", "arrow") to "🏹", listOf("schwert", "sword", "klinge", "blade") to "⚔️",
    listOf("dolch", "dagger", "degen", "rapier") to "🗡️", listOf("messer", "knife") to "🔪", listOf("axt", "axe", "äxte") to "🪓",
    listOf("schild", "shield") to "🛡️", listOf("hammer") to "🔨", listOf("meißel", "chisel", "werkzeug", "tool") to "🛠️",
    listOf("pfeife", "pipe", "tabak", "tobacco") to "🚬", listOf("brief", "letter") to "✉️", listOf("vertrag", "contract", "pass", "urkunde", "schriftrolle", "scroll") to "📜",
    listOf("liederbuch", "songbook", "buch", "book") to "📖", listOf("notiz", "notebook", "tagebuch", "journal") to "📓",
    listOf("feder", "quill", "tinte", "ink") to "🪶", listOf("kreide", "chalk") to "🖍️", listOf("rune") to "🔮", listOf("laute", "lute", "harfe") to "🪕",
    listOf("flöte", "flute") to "🪈", listOf("münz", "coin") to "🪙", listOf("würfel", "dice") to "🎲",
    listOf("wasser", "water", "schlauch", "skin", "waterskin") to "💧", listOf("rum", "flask", "fläschchen", "flasche", "bottle", "wein", "wine", "met", "mead", "bier", "beer") to "🍶", listOf("trank", "potion", "elixier") to "🧪",
    listOf("kräuter", "herb", "blume", "flower", "pflanze") to "🌿", listOf("salbe", "salve", "creme") to "🧴", listOf("verband", "bandage") to "🩹",
    listOf("kuchen", "cake", "gebäck", "pastry") to "🍰", listOf("fleisch", "meat", "wurst") to "🍖", listOf("brot", "bread") to "🥖",
    listOf("apfel", "apple", "beere", "berry", "obst", "fruit") to "🍎", listOf("käse", "cheese") to "🧀", listOf("feuerstein", "flint", "zunder") to "🔥",
    listOf("dietrich", "lockpick") to "🗝️", listOf("schlüssel", "key") to "🔑", listOf("glocke", "bell") to "🔔", listOf("chiffr", "cipher", "schloss", "lock") to "🔐",
    listOf("siegel", "seal") to "🏵️", listOf("kristall", "crystal", "edelstein", "gem", "juwel", "jewel") to "💎", listOf("seil", "rope") to "🪢",
    listOf("laterne", "lantern", "lampe") to "🏮", listOf("kerze", "candle") to "🕯️", listOf("decke", "blanket", "umhang", "cloak", "mantel") to "🧣",
    listOf("tasche", "pouch", "beutel", "sack", "bag") to "👝", listOf("knochen", "bone", "schädel", "skull") to "🦴", listOf("muschel", "shell") to "🐚",
    listOf("stein", "stone", "kiesel", "pebble") to "🪨", listOf("spiegel", "mirror") to "🪞", listOf("uhr", "clock", "zahnrad", "gear") to "⚙️",
    // Short words last: they hide in others.
    listOf("angelzeug", "angelrute", "fishing") to "🎣", listOf("haken", "hook") to "🪝", listOf("öl", "oil") to "🏺", listOf("tee", "tea") to "🍵", listOf("salz", "salt") to "🧂", listOf("amulett", "amulet") to "📿",
)

private val ENDINGS = listOf("", "e", "n", "en", "er", "s", "es", "chen", "lein")
/** These hide in too many words (Komet, Zentrum, shield): only as a word of their own. */
private val ALONE = setOf("met", "rum", "skin", "ink", "tea", "oil", "gem", "tool", "lock", "pass", "bow")
private val METALS = listOf("gold", "silber", "silver", "kupfer", "copper")
private val SHINY_WORDS = listOf("glänz", "shiny", "gold", "ring", "edelstein", "gem", "juwel", "jewel", "kristall", "crystal", "magisch", "magic", "silber", "silver", "rune")

private val NUMBER_WORDS = mapOf(
    "zwei" to 2, "drei" to 3, "vier" to 4, "fünf" to 5, "sechs" to 6, "sieben" to 7, "acht" to 8, "neun" to 9, "zehn" to 10, "zwölf" to 12,
    "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "twelve" to 12,
)

/** Emojis younger than some phones, and what stands in for them there (an empty box says nothing). */
private val YOUNG = mapOf("🪝" to "⚓", "🪖" to "⛑️", "🪙" to "💰", "🪓" to "🔨", "🪢" to "🧶", "🪈" to "🎶", "🪕" to "🎸", "🪶" to "🖋️", "🪨" to "⛰️", "🪞" to "🖼️")
private val shows = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
internal fun shown(e: String) = YOUNG[e]?.takeUnless { shows.getOrPut(e) { runCatching { android.graphics.Paint().hasGlyph(e) }.getOrDefault(true) } } ?: e

fun itemEmoji(name: String): String = shown(emojiFor(name))
internal fun emojiFor(name: String): String {
    val n = app.velthar.data.Enchant.base(name).lowercase()   // "(✦ Feuerbiss …)" mustn't turn a dagger into a flame
    // German puts the thing itself at the end of a word (Silber-schlüssel, Kletter-haken), so that end counts first; a key in the
    // middle of a word means nothing ("letter" in Kletterhaken). What something is made of only counts when nothing else fits.
    val words = Regex("[\\p{L}]+").findAll(n).map { it.value }.toList()
    fun find(fits: (String, String) -> Boolean) = words.firstNotNullOfOrNull { w -> ITEM_ICONS.firstOrNull { (keys, _) -> keys.any { fits(w, it) } }?.second }
    return find { w, k -> if (k in ALONE) w == k else ENDINGS.any { w.endsWith(k + it) } } ?: find { w, k -> k !in ALONE && k.length > 3 && w.startsWith(k) }
        ?: if (words.any { w -> METALS.any { it in w } }) "🪙" else "✨"
}

/** Short label for lists and pills: "Dolch ✦ Frostbiss" instead of the whole effect text. */
fun itemLabel(item: String) = app.velthar.data.Enchant.of(item)?.let { "${it.base} ✦ ${it.name}" } ?: item

private fun isShiny(name: String) = name.lowercase().let { n -> SHINY_WORDS.any { it in n } }

/** "Langbogen und 12 Pfeile" → 12, "Drei kandierte Käfer" → 3. */
private fun itemCount(name: String): Int? {
    Regex("\\b(\\d{1,3})\\b").find(name)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it > 1 }?.let { return it }
    return name.lowercase().split(' ', ',', '(').firstNotNullOfOrNull { NUMBER_WORDS[it] }
}

private val ITEM_SHAPES get() = listOf(
    MaterialShapes.Cookie9Sided, MaterialShapes.Clover4Leaf, MaterialShapes.Puffy, MaterialShapes.Gem,
    MaterialShapes.Flower, MaterialShapes.SoftBurst, MaterialShapes.Cookie6Sided, MaterialShapes.Sunny, MaterialShapes.Ghostish,
)

/** What can be done with an item right here: the word on its button and what happens. */
class ItemUse(val word: String, val on: (String) -> Unit)
val LocalItemUse = compositionLocalOf<ItemUse?> { null }

/** One item: a Material shape with the item's emoji, a count badge, and a slow golden halo if it is precious. */
@Composable
private fun ItemTile(name: String, index: Int, modifier: Modifier = Modifier, note: String? = null) {
    var showNote by remember { mutableStateOf(false) }
    val seed = visualSeed(name)
    val (container, onContainer) = accentPair(seed)
    val ench = app.velthar.data.Enchant.of(name)
    val title = ench?.base ?: name
    val shiny = ench != null || isShiny(name)
    val count = itemCount(name)
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val art = LocalItemArt.current; val use = LocalItemUse.current
    val painted = rememberStoredImage(art.imageFor(name), 256)

    // Staggered pop-in.
    val pop = remember(name) { Animatable(0f) }
    val spring = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(name) { delay(70L * index); pop.animateTo(1f, spring) }
    // Wiggle on tap.
    val wiggle = remember { Animatable(0f) }

    val t = rememberInfiniteTransition(label = "item")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(14_000 + (seed % 7) * 1_000, easing = LinearEasing)), label = "spin")
    val glow by t.animateFloat(0.35f, 0.9f, infiniteRepeatable(tween(1_600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "glow")
    val bob by t.animateFloat(-1.5f, 1.5f, infiniteRepeatable(tween(2_000 + (seed % 5) * 200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")

    Surface(
        modifier = modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = pop.value.coerceIn(0f, 1f) },
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            Modifier
                .clickable(remember { MutableInteractionSource() }, null) {
                    haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                    if (note != null || ench != null || art.onPaint != null || use != null) showNote = !showNote
                    scope.launch {
                        wiggle.snapTo(0f)
                        wiggle.animateTo(0f, keyframes { durationMillis = 420; 14f at 70; -11f at 160; 7f at 250; -3f at 340 })
                    }
                }
                .padding(top = 14.dp, bottom = 10.dp, start = 6.dp, end = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(70.dp), contentAlignment = Alignment.Center) {
                if (shiny) {
                    val gold = if (ench != null) Color(0xFFB98CFF) else Color(0xFFFFD36E)   // enchanted: violet glow
                    Box(
                        Modifier.matchParentSize().graphicsLayer { rotationZ = -spin * 1.6f; alpha = glow }
                            .clip(MaterialShapes.SoftBurst.toShape())
                            .background(Brush.radialGradient(listOf(gold.copy(alpha = 0.85f), gold.copy(alpha = 0f)))),
                    )
                }
                Box(
                    Modifier.size(58.dp).graphicsLayer { rotationZ = spin }
                        .clip(ITEM_SHAPES[seed % ITEM_SHAPES.size].toShape())
                        .background(Brush.linearGradient(listOf(container, container.copy(alpha = 0.7f)))),
                )
                val motion = Modifier.graphicsLayer { rotationZ = wiggle.value; translationY = bob * density }
                when {
                    // A painted picture beats everything; items no emoji fits get a generated sprite.
                    painted != null -> androidx.compose.foundation.Image(painted, title, motion.size(54.dp).clip(RoundedCornerShape(16.dp)),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                    itemEmoji(name) == "✨" -> ItemSpriteView(name, 38.dp, motion)
                    else -> Text(itemEmoji(name), fontSize = 28.sp, modifier = motion)
                }
                if (ench != null) {
                    Surface(
                        Modifier.align(Alignment.TopStart).offset(x = (-2).dp, y = (-2).dp),
                        shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary,
                    ) { Text("✦", Modifier.padding(horizontal = 6.dp, vertical = 1.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
                }
                if (count != null) {
                    Surface(
                        Modifier.align(Alignment.BottomEnd).offset(x = 2.dp, y = 2.dp),
                        shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) { Text("×$count", Modifier.padding(horizontal = 6.dp, vertical = 1.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                title, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                maxLines = 2, overflow = TextOverflow.Ellipsis, minLines = 2,
                color = if (shiny) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
            )
            if (ench != null) {
                Text("✦ " + ench.name, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                    color = Color(0xFFB98CFF), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (ench.effect.isNotBlank()) androidx.compose.animation.AnimatedVisibility(showNote) {
                    Text(ench.effect, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
            use?.let { u ->
                androidx.compose.animation.AnimatedVisibility(showNote) {
                    FilledTonalButton({ u.on(title) }, Modifier.padding(top = 4.dp).heightIn(min = 44.dp), contentPadding = PaddingValues(horizontal = 12.dp)) { Text(u.word, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
                }
            }
            art.onPaint?.let { paint ->
                androidx.compose.animation.AnimatedVisibility(showNote) {
                    TextButton({ paint(name) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                        Text(if (painted == null) tr("🎨 Bild malen", "🎨 Paint it") else tr("🎨 Neu malen", "🎨 Repaint"), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            if (note != null) {
                androidx.compose.animation.AnimatedVisibility(showNote) {
                    Text("📜 $note", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary, textAlign = TextAlign.Center)
                }
                if (!showNote) Box(Modifier.padding(top = 4.dp).size(4.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.secondary))
            }
        }
    }
    @Suppress("UNUSED_VARIABLE") val unused = onContainer
}

/** A bag: header with owner and count, then a grid of item tiles (or a friendly empty state). */
@Composable
fun InventoryGrid(
    title: String, items: List<String>, modifier: Modifier = Modifier, columns: Int = 3, notes: Map<String, String> = emptyMap(),
    icon: @Composable () -> Unit = { Icon(Icons.Default.Backpack, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onTertiaryContainer) },
) {
    val cs = MaterialTheme.colorScheme
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(cs.tertiaryContainer), contentAlignment = Alignment.Center) { icon() }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    when (items.size) { 0 -> tr("leer", "empty"); 1 -> tr("1 Gegenstand", "1 item"); else -> tr("${items.size} Gegenstände", "${items.size} items") },
                    style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (items.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(76.dp).clip(MaterialShapes.Puffy.toShape()).background(cs.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                    Text("🕸️", fontSize = 32.sp)
                }
                Spacer(Modifier.height(8.dp))
                Text(tr("Leere Taschen. Nur Staub und Hoffnung.", "Empty pockets. Just dust and hope."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        } else {
            items.chunked(columns).forEachIndexed { row, chunk ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    chunk.forEachIndexed { col, item -> ItemTile(item, row * columns + col, Modifier.weight(1f), notes[item]) }
                    repeat(columns - chunk.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Short owner label: "Pim", "Erishti" … */
fun shortName(c: Character) = c.name.callName()

fun bagTitle(name: String) = tr("${name}s Tasche", "$name's bag")

@Composable
fun InventoryGrid(c: Character, modifier: Modifier = Modifier) =
    InventoryGrid(bagTitle(shortName(c)), c.items, modifier, notes = c.itemNotes, icon = { CharacterAvatar(c, 40.dp) })

/** One bag in a sheet: who it belongs to and what is in it. */
data class BagPage(val tab: String, val title: String, val items: List<String>, val character: Character? = null, val notes: Map<String, String> = emptyMap(), val use: ItemUse? = null, /** Above the things: what of them is worn. */ val top: (@Composable () -> Unit)? = null)

/** Into the bag while you write; what you take out lands in the line. */
@Composable
internal fun BagButton(open: () -> Unit) = IconButton(open) { Icon(Icons.Default.Backpack, tr("Etwas aus der Tasche nehmen", "Take something from the bag"), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary) }

/** Bottom sheet with one or more bags; a segmented switch flips between them (e.g. Pim ⇄ you). */
@Composable
fun InventorySheet(pages: List<BagPage>, onDismiss: () -> Unit) {
    var index by remember { mutableIntStateOf(0) }
    // Opens in full: half open, the list has nothing to scroll and a mouse wheel does nothing (the rest just hangs below the screen).
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
            if (pages.size > 1) {
                ChoiceGroup(pages.indices.map { it to pages[it].tab }, index, { index = it }, Modifier.fillMaxWidth().padding(bottom = 16.dp))
            }
            val p = pages[index.coerceIn(0, pages.lastIndex)]
            // Only the items scroll; the switch between the bags stays in reach.
            androidx.compose.animation.AnimatedContent(p, Modifier.weight(1f, fill = false), label = "bag") { page ->
                val scrolling = Modifier.verticalScroll(rememberScrollState())
                CompositionLocalProvider(LocalItemUse provides page.use) { Column(scrolling, verticalArrangement = Arrangement.spacedBy(16.dp)) { page.top?.invoke(); if (page.character != null) InventoryGrid(page.title, page.items, notes = page.notes, icon = { CharacterAvatar(page.character, 40.dp) })
                else InventoryGrid(page.title, page.items, notes = page.notes) } }
            }
        }
    }
}

@Composable
fun InventorySheet(c: Character, onDismiss: () -> Unit) =
    InventorySheet(listOf(BagPage(shortName(c), bagTitle(shortName(c)), c.items, c, c.itemNotes)), onDismiss)

/** Small pills under a chat bubble when the character (or you) gained or lost something. */
@Composable
fun ItemChanges(m: app.velthar.data.ChatMessage, them: String?) {
    if (m.gained.isEmpty() && m.lost.isEmpty() && m.meGained.isEmpty() && m.meLost.isEmpty()) return
    val cs = MaterialTheme.colorScheme
    val pop = remember { Animatable(0.6f) }
    val spring = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    LaunchedEffect(Unit) { pop.animateTo(1f, spring) }
    val me = tr("Du", "You")
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(
        Modifier.padding(top = 6.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f) },
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        m.meGained.forEach { ChangePill(me, "+", it, cs.primaryContainer, cs.onPrimaryContainer) }
        m.meLost.forEach { ChangePill(me, "−", it, cs.surfaceContainerHighest, cs.onSurfaceVariant) }
        m.gained.forEach { ChangePill(them, "+", it, cs.tertiaryContainer, cs.onTertiaryContainer) }
        m.lost.forEach { ChangePill(them, "−", it, cs.surfaceContainerHighest, cs.onSurfaceVariant) }
    }
}

/** What the narrator turn did: sources it used, XP earned (or not), reputation changes. */
@Composable
fun TurnChips(m: app.velthar.data.ChatMessage) {
    if (m.sources.isEmpty() && m.xpGained.isEmpty() && m.xpStale.isEmpty() && m.rep.isEmpty()) return
    val cs = MaterialTheme.colorScheme
    @Composable fun chip(text: String, bg: Color, fg: Color) = Surface(shape = RoundedCornerShape(50), color = bg, contentColor = fg) {
        Text(text, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
    }
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (m.sources.isNotEmpty()) chip("📚 " + m.sources.joinToString(" · "), cs.surfaceContainerHighest, cs.onSurfaceVariant)
        m.xpGained.forEach { (k, v) -> chip("⭐ $k +$v", cs.secondaryContainer, cs.onSecondaryContainer) }
        m.xpStale.forEach { k -> chip(tr("$k: nichts Neues gelernt", "$k: nothing new learned"), cs.surfaceContainerHighest, cs.onSurfaceVariant) }
        m.rep.forEach { (k, v) -> chip((if (v > 0) "👍 " else "👎 ") + "$k ${if (v > 0) "+$v" else "$v"}", if (v > 0) cs.tertiaryContainer else cs.errorContainer, if (v > 0) cs.onTertiaryContainer else cs.onErrorContainer) }
    }
}

/** "💗 Pim +2" under a narrator turn when a companion's bond changed. */
@Composable
fun BondChanges(bond: Map<String, Int>) {
    if (bond.isEmpty()) return
    val cs = MaterialTheme.colorScheme
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        bond.forEach { (n, d) ->
            Surface(shape = RoundedCornerShape(50), color = if (d > 0) cs.primaryContainer else cs.surfaceContainerHighest,
                contentColor = if (d > 0) cs.onPrimaryContainer else cs.onSurfaceVariant) {
                Text("${if (d > 0) "💗" else "💔"} $n ${if (d > 0) "+$d" else "$d"}", Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun ChangePill(owner: String?, sign: String, item: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(50), color = bg, contentColor = fg,
        modifier = Modifier.border(1.dp, fg.copy(alpha = 0.18f), RoundedCornerShape(50))) {
        Row(Modifier.padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(22.dp).clip(MaterialShapes.Cookie6Sided.toShape()).background(fg.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Text(itemEmoji(item), fontSize = 12.sp)
            }
            Spacer(Modifier.width(6.dp))
            if (owner != null) Text("$owner ", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text("$sign ${itemLabel(item)}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
