package app.velthar.game

import app.velthar.ai.Prompts
import app.velthar.data.BookEntry
import app.velthar.data.Character
import app.velthar.data.Dish
import app.velthar.data.Kitchen
import app.velthar.data.LifeBook
import app.velthar.data.tr
import kotlinx.serialization.json.*

/** What has to be named on food in the EU and occurs in [Food]. */
enum class Allergen(val key: Char, private val de: String, private val en: String, said: String) {
    GLUTEN('g', "Gluten", "Gluten", "gluten|weizen|wheat|zöliakie|coeliac|celiac"), MILK('m', "Milch", "Milk", "milch|laktose|lactose|milk|dairy|kasein|casein"), EGG('e', "Ei", "Egg", "\\bei\\b|\\beier|\\begg"), NUTS('n', "Nüsse", "Tree nuts", "n[uü]ss|\\bnuts?\\b|mandel|almond"), PEANUT('p', "Erdnuss", "Peanut", "erdn[uü]ss|peanut"), SOY('s', "Soja", "Soy", "soja|\\bsoy"),
    FISH('f', "Fisch", "Fish", "fisch|\\bfish"), CRUSTACEAN('c', "Krebstiere", "Crustaceans", "krebs|krusten|garnel|shrimp|prawn|shellfish|meeresfr"), SESAME('t', "Sesam", "Sesame", "sesam"), CELERY('y', "Sellerie", "Celery", "sellerie|celery"), MUSTARD('u', "Senf", "Mustard", "senf|mustard");
    val label get() = tr(de, en)
    /** How people write it down themselves. */
    val said = Regex(said, RegexOption.IGNORE_CASE)
}

/**
 * Something to cook with. [has]: the allergens in it, rather one too many than one too few; [kind]: P plant, V from animals, F fish, M meat;
 * [days]: how long it is likely still there after shopping; [words]: how receipts call it.
 */
class Food(val id: String, private val de: String, private val en: String, val has: String, val kind: Char, val days: Int, val words: Regex, val staple: Boolean) {
    val name get() = tr(de, en); val both get() = listOf(de, en)
    companion object {
        private fun f(line: String, staple: Boolean = false) = line.split("|", limit = 7).let { p -> Food(p[0], p[1], p[2], p[3], p[4][0], p[5].toInt(), Regex(p[6], RegexOption.IGNORE_CASE), staple) }
        /** Everybody has these at home; they never go on the list by themselves. */
        private val STAPLES = listOf("salt|Salz|salt||P|900|\\bsalz\\b|\\bsalt\\b", "pepper|Pfeffer|pepper||P|900|\\bpfeffer\\b|black pepper", "oil|Öl|oil||P|200|rapsöl|olivenöl|sonnenblumenöl|\\böl\\b|\\boil\\b", "water|Wasser|water||P|900|\\bwasser\\b|\\bwater\\b", "sugar|Zucker|sugar||P|400|\\bzucker\\b|\\bsugar\\b").map { f(it, true) }
        val ALL = STAPLES + listOf(
            "pasta|Nudeln|pasta|ge|P|200|nudel|spaghett|penne|fusilli|pasta|makkaroni|tagliatelle|farfalle|noodle", "rice|Reis|rice||P|300|\\breis|basmati|risotto|\\brice\\b", "potato|Kartoffeln|potatoes||P|21|kartoff|\\bkart\\.|drillinge|potato",
            "bread|Brot|bread|gsemt|P|5|\\bbrot|toast|brötchen|baguette|ciabatta|\\bbread", "flour|Mehl|flour|g|P|200|mehl|\\bflour", "oats|Haferflocken|oats|g|P|150|hafer|\\boats", "couscous|Couscous|couscous|g|P|300|couscous|bulgur", "wrap|Wraps|wraps|g|P|14|\\bwrap|tortilla|fladenbrot",
            "milk|Milch|milk|m|V|7|milch|\\bmilk", "butter|Butter|butter|m|V|30|butter", "cream|Sahne|cream|m|V|10|sahne|schmand|crème|creme fra|\\bcream", "yogurt|Joghurt|yoghurt|m|V|12|joghurt|jogurt|skyr|yogh?urt", "quark|Quark|quark|m|V|10|quark", "cheese|Käse|cheese|m|V|18|käse|gouda|emmental|parmesan|cheddar|mozzarella|cheese", "feta|Feta|feta|m|V|18|\\bfeta|hirtenkäse|schafskäse",
            "egg|Eier|eggs|e|V|21|\\beier|\\bei\\b|freiland|\\beggs?\\b", "tofu|Tofu|tofu|s|P|14|tofu", "plantmilk|Haferdrink|oat drink|g|P|14|haferdrink|oat drink",
            "tomato|Tomaten|tomatoes||P|7|tomate|\\btom\\.|\\btomato", "passata|Tomaten aus der Dose|tinned tomatoes||P|300|passierte|dosentomat|gehackte tomat|stückige tomat|tomatenmark|passata|tinned tomat|chopped tomat", "onion|Zwiebeln|onions||P|30|zwiebel|\\bonion", "garlic|Knoblauch|garlic||P|45|knobl|\\bgarlic", "carrot|Möhren|carrots||P|18|möhre|karotte|\\bcarrot", "pepperveg|Paprika|bell peppers||P|8|paprika|bell pepper",
            "zucchini|Zucchini|courgette||P|7|zucchini|zuchini|courgette", "cucumber|Gurke|cucumber||P|7|gurke|cucumber", "broccoli|Brokkoli|broccoli||P|5|bro[ck]+oli", "cauliflower|Blumenkohl|cauliflower||P|7|blumenkohl|cauliflower", "spinach|Spinat|spinach||P|30|spinat|spinach", "mushroom|Champignons|mushrooms||P|5|champig|\\bpilze|mushroom", "leek|Lauch|leek||P|10|\\blauch|porree|\\bleek", "cabbage|Weißkohl|cabbage||P|21|weißkohl|weisskohl|spitzkohl|\\bcabbage", "celery|Sellerie|celery|y|P|14|sellerie|celery",
            "salad|Salat|lettuce||P|4|\\bsalat|kopfsal|rucola|feldsal|eisberg|lettuce", "peas|Erbsen|peas||P|200|erbsen|\\bpeas\\b", "corn|Mais|sweetcorn||P|300|\\bmais\\b|sweetcorn", "lentil|Linsen|lentils||P|300|linsen|lentil", "chickpea|Kichererbsen|chickpeas||P|300|kichererb|chickpea", "beans|Kidneybohnen|kidney beans||P|300|kidney|bohnen|\\bbeans", "avocado|Avocado|avocado||P|4|avocado", "pumpkin|Kürbis|pumpkin||P|21|kürbis|hokkaido|pumpkin",
            "apple|Äpfel|apples||P|18|\\bäpfel|\\bapfel|\\bapples?\\b", "banana|Bananen|bananas||P|5|banane|\\bbanana", "lemon|Zitrone|lemon||P|18|zitrone|\\blemon", "berries|Beeren|berries||P|30|beere|\\bberries", 
            "chicken|Hähnchen|chicken||M|3|hähn|haehn|\\bpute|geflügel|\\bchicken", "mince|Hackfleisch|minced meat||M|2|hackfl|\\bhack\\b|rinderhack|minced", "bacon|Schinken oder Speck|ham or bacon|m|M|12|schinken|\\bspeck|\\bham\\b|bacon", "sausage|Würstchen|sausages|gmuyse|M|10|würst|wurst|salami|sausage", 
            "salmon|Lachs|salmon|f|F|3|lachs|salmon", "tuna|Thunfisch|tuna|f|F|400|thunf|\\btuna", "shrimp|Garnelen|prawns|c|F|3|garnele|shrimp|prawn",
            "broth|Gemüsebrühe|vegetable stock|ygs|P|300|brühe|bouillon|\\bstock\\b", "soysauce|Sojasoße|soy sauce|sg|P|300|sojaso|sojasau|soy sauce", "mustard|Senf|mustard|u|P|200|\\bsenf|mustard", "coconut|Kokosmilch|coconut milk||P|300|kokosmilch|coconut milk", "curry|Currypulver|curry powder|uy|P|400|curry", "peanutbutter|Erdnussmus|peanut butter|pn|P|120|erdnuss|peanut", "nuts|Nüsse|nuts|np|P|90|walnuss|haselnu|mandel|cashew|\\bnüsse|almond|walnut|hazelnut|\\bnuts\\b", "tahini|Tahini|tahini|tnp|P|120|tahin|sesam|sesame", "herbs|Kräuter|herbs||P|6|basilikum|petersil|schnittl|kräuter|\\bherbs", "honey|Honig|honey||V|300|honig|\\bhoney", "vinegar|Essig|vinegar||P|400|essig|vinegar",
        ).map { f(it) }
        /** Made of food, but nothing to cook with. */
        private val TREAT = Regex("chips|keks|schoko|riegel|saft|limo|bonbon|gummi|kuchen|\\beis\\b|sirup|likör|shampoo|seife|tiernahr|katzen|hunde|cookie|chocolate|juice|cake", RegexOption.IGNORE_CASE)
        private val byId = ALL.associateBy { it.id }
        fun of(id: String) = byId[id]
        /** What a line on a receipt is; the longest matching word wins, so that "Kokosmilch" is no milk. */
        fun named(text: String): Food? = if (TREAT.containsMatchIn(text)) null else ALL.mapNotNull { f -> f.words.find(text)?.let { f to it.value.length } }.maxByOrNull { it.second }?.first
    }
}

/** Cooking with what the receipts say is there; only what the player may eat ever gets on the table. */
object Kitchens {
    const val ASKS_PER_DAY = 6
    enum class Diet(private val de: String, private val en: String, val no: String) { ALL("Alles", "Everything", ""), VEGGIE("Vegetarisch", "Vegetarian", "MF"), VEGAN("Vegan", "Vegan", "MFV"); val label get() = tr(de, en); companion object { fun of(s: String) = entries.firstOrNull { it.name == s } ?: ALL } }
    /** Where and for how much something was bought last. */
    class Price(val shop: String, val name: String, val cents: Long, val day: Long)

    private fun also(k: Kitchen) = k.also.split(',', ';', '\n').map { it.trim() }.filter { it.length >= 2 }
    /** Words of the player's own list that no food here answers to: the app can't watch out for those. */
    fun unknown(k: Kitchen): List<String> = also(k).filter { w -> !MEAT.containsMatchIn(w) && Allergen.entries.none { it.said.containsMatchIn(w) } && Food.ALL.none { hit(it, w) } }
    private val MEAT = Regex("fleisch|schwein|\\brind|\\bmeat|\\bpork|\\bbeef", RegexOption.IGNORE_CASE)
    private fun hit(f: Food, w: String) = Allergen.entries.any { it.key in f.has && it.said.containsMatchIn(w) } || f.kind == 'M' && MEAT.containsMatchIn(w) || f.words.containsMatchIn(w) || f.both.any { it.contains(w, true) || it.length >= 4 && w.contains(it, true) }
    fun allowed(f: Food, k: Kitchen): Boolean = f.kind !in Diet.of(k.diet).no && Allergen.entries.none { it.name in k.avoid && it.key in f.has } && also(k).none { hit(f, it) }

    /** What is probably at home: bought within its time or added by hand, and not used up since. */
    fun pantry(b: LifeBook, today: Long): List<Food> { val k = b.kitchen ?: Kitchen(); val bought = HashMap<String, Long>(k.got)
        b.entries.filter { it.kind == BookEntry.SPEND && it.day <= today }.forEach { e -> e.items.filter { it.cents > 0 }.forEach { i -> Food.named(i.name)?.let { f -> bought.merge(f.id, e.day) { x, y -> maxOf(x, y) } } } }
        return Food.ALL.filter { f -> !f.staple && bought[f.id]?.let { d -> today - d <= f.days && (k.gone[f.id] ?: Long.MIN_VALUE) < d } == true } }
    /** The latest price of [food] in every shop, cheapest first, no older than half a year. */
    fun prices(b: LifeBook, food: String, today: Long): List<Price> = b.entries.filter { it.kind == BookEntry.SPEND && today - it.day in 0..182 }.flatMap { e -> e.items.filter { it.cents > 0 && Food.named(it.name)?.id == food }.map { Price(e.what, it.name, it.cents, e.day) } }
        .groupBy { it.shop.lowercase() }.map { (_, l) -> l.maxBy { it.day } }.sortedBy { it.cents }

    // ------------------------------------------------------------------ dishes
    /** "pasta=250 g" */
    fun needs(d: Dish): List<Pair<Food, String>> = d.need.mapNotNull { n -> Food.of(n.substringBefore('='))?.let { it to n.substringAfter('=', "") } }
    fun fits(d: Dish, k: Kitchen) = needs(d).let { n -> n.size == d.need.size && n.all { allowed(it.first, k) } }
    private fun dish(id: String, de: String, en: String, min: Int, need: String, stepsDe: String, stepsEn: String) = { Dish("app:$id", tr(de, en), min, need.split("; "), tr(stepsDe, stepsEn).split(" / ")) }
    private val OWN = listOf(
        dish("tomatopasta", "Nudeln mit Tomatensoße", "Pasta with tomato sauce", 25, "pasta=250 g; passata=1; onion=1; garlic=1", "Zwiebel und Knoblauch klein schneiden und in Öl glasig braten. / Tomaten dazu, salzen, pfeffern, eine Prise Zucker, 15 Minuten leise köcheln. / Inzwischen Nudeln nach Packung kochen, abgießen und unter die Soße heben.", "Chop onion and garlic and soften them in oil. / Add the tomatoes, salt, pepper and a pinch of sugar and simmer for 15 minutes. / Meanwhile cook the pasta as the packet says, drain and stir it in."),
        dish("friedrice", "Gebratener Reis mit Gemüse", "Fried rice with vegetables", 25, "rice=200 g; carrot=2; peas=1; onion=1", "Reis nach Packung kochen und ausdampfen lassen. / Zwiebel und Möhren klein würfeln und 6 Minuten in Öl braten, Erbsen kurz mitbraten. / Reis dazu und bei starker Hitze braten, bis er leicht knusprig ist. Salzen, pfeffern.", "Cook the rice as the packet says and let it steam off. / Dice onion and carrots, fry for 6 minutes in oil, add the peas briefly. / Add the rice and fry on high heat until slightly crisp. Salt and pepper."),
        dish("traybake", "Ofengemüse", "Roast vegetables", 45, "potato=600 g; carrot=3; onion=1; garlic=1", "Ofen auf 200 °C vorheizen. / Alles in Stücke schneiden, mit Öl, Salz und Pfeffer mischen und auf ein Blech geben. / 35 Minuten rösten, einmal wenden.", "Heat the oven to 200 °C. / Cut everything into pieces, toss with oil, salt and pepper and spread on a tray. / Roast for 35 minutes, turning once."),
        dish("lentilsoup", "Linsensuppe", "Lentil soup", 40, "lentil=200 g; carrot=2; potato=2; onion=1", "Gemüse klein würfeln und 5 Minuten in Öl anbraten. / Linsen und 1 Liter Wasser dazu, 30 Minuten köcheln, bis alles weich ist. / Mit Salz und Pfeffer abschmecken.", "Dice the vegetables and fry for 5 minutes in oil. / Add lentils and 1 litre of water, simmer for 30 minutes until soft. / Season with salt and pepper."),
        dish("chickcurry", "Kichererbsen in Kokosmilch", "Chickpeas in coconut milk", 25, "chickpea=1; coconut=1; onion=1; garlic=1; rice=150 g", "Reis nach Packung kochen. / Zwiebel und Knoblauch in Öl weich braten. / Abgetropfte Kichererbsen und Kokosmilch dazu, 12 Minuten köcheln, kräftig salzen und pfeffern.", "Cook the rice as the packet says. / Soften onion and garlic in oil. / Add drained chickpeas and coconut milk, simmer for 12 minutes, season well."),
        dish("chili", "Chili ohne Fleisch", "Chilli without meat", 30, "beans=1; corn=1; passata=1; onion=1; pepperveg=1", "Zwiebel und Paprika würfeln und 5 Minuten in Öl braten. / Tomaten, abgetropfte Bohnen und Mais dazu. / 20 Minuten köcheln, salzen, pfeffern.", "Dice onion and pepper and fry for 5 minutes in oil. / Add tomatoes, drained beans and corn. / Simmer for 20 minutes, season."),
        dish("omelette", "Omelett mit Gemüse", "Vegetable omelette", 15, "egg=4; pepperveg=1; onion=1", "Zwiebel und Paprika fein schneiden und 5 Minuten in Öl braten. / Eier mit Salz und Pfeffer verquirlen und darübergießen. / Bei kleiner Hitze stocken lassen, bis nichts mehr flüssig ist.", "Slice onion and pepper finely and fry for 5 minutes in oil. / Whisk the eggs with salt and pepper and pour over. / Let it set on low heat until nothing is runny."),
        dish("quarkpotato", "Pellkartoffeln mit Kräuterquark", "Potatoes with herb quark", 30, "potato=600 g; quark=250 g; herbs=1; onion=1", "Kartoffeln mit Schale 25 Minuten in Salzwasser kochen. / Zwiebel und Kräuter fein schneiden, mit Quark, Salz und Pfeffer verrühren. / Zusammen servieren.", "Boil the potatoes in their skins for 25 minutes in salted water. / Chop onion and herbs finely, mix with quark, salt and pepper. / Serve together."),
        dish("mushroompasta", "Pilznudeln", "Mushroom pasta", 25, "pasta=250 g; mushroom=250 g; onion=1; cream=150 g", "Nudeln nach Packung kochen. / Pilze und Zwiebel in Scheiben schneiden und kräftig in Öl braten, bis sie bräunen. / Sahne dazu, kurz einkochen, salzen, pfeffern und mit den Nudeln mischen.", "Cook the pasta as the packet says. / Slice mushrooms and onion and fry in oil until brown. / Add the cream, reduce briefly, season and mix with the pasta."),
        dish("fetawrap", "Wraps mit Feta und Salat", "Feta and salad wraps", 10, "wrap=2; feta=1; salad=1; tomato=2; cucumber=1", "Gemüse waschen und in Streifen schneiden. / Wraps kurz in der trockenen Pfanne erwärmen. / Mit Salat, Gemüse und zerbröseltem Feta füllen und einrollen.", "Wash the vegetables and cut them into strips. / Warm the wraps briefly in a dry pan. / Fill with salad, vegetables and crumbled feta and roll up."),
        dish("chickenrice", "Hähnchenpfanne mit Reis", "Chicken and rice pan", 30, "chicken=300 g; rice=200 g; pepperveg=1; broccoli=1", "Reis nach Packung kochen. / Hähnchen in Streifen 8 Minuten in Öl braten, bis es innen nirgends mehr rosa ist, und herausnehmen. / Brokkoli und Paprika mit einem Schluck Wasser 6 Minuten garen, Fleisch zurück, salzen, pfeffern.", "Cook the rice as the packet says. / Fry the chicken in strips for 8 minutes in oil until no longer pink anywhere inside, then take it out. / Cook broccoli and pepper with a splash of water for 6 minutes, return the meat, season."),
        dish("bolognese", "Nudeln mit Hackfleischsoße", "Pasta with meat sauce", 40, "pasta=250 g; mince=250 g; passata=1; onion=1; carrot=1", "Zwiebel und Möhre fein würfeln und in Öl anbraten. / Hackfleisch dazu und krümelig braten, bis es ganz durch ist. / Tomaten dazu, 25 Minuten köcheln, salzen, pfeffern. Nudeln kochen und mischen.", "Dice onion and carrot finely and fry in oil. / Add the mince and fry until crumbly and cooked through. / Add the tomatoes, simmer for 25 minutes, season. Cook the pasta and mix."),
        dish("salmon", "Lachs mit Kartoffeln", "Salmon with potatoes", 35, "salmon=2; potato=500 g; lemon=1; spinach=200 g", "Kartoffeln 20 Minuten in Salzwasser kochen. / Lachs salzen und in Öl von jeder Seite etwa 4 Minuten braten, bis er innen nicht mehr glasig ist. / Spinat in der Pfanne zusammenfallen lassen, alles mit Zitrone beträufeln.", "Boil the potatoes for 20 minutes in salted water. / Salt the salmon and fry for about 4 minutes on each side in oil until opaque inside. / Wilt the spinach in the pan and squeeze lemon over everything."),
        dish("porridge", "Haferbrei mit Banane", "Porridge with banana", 10, "oats=100 g; banana=2", "Haferflocken mit 400 ml Wasser und einer Prise Salz aufkochen. / 5 Minuten unter Rühren quellen lassen. / Bananen in Scheiben darübergeben.", "Bring the oats to the boil with 400 ml of water and a pinch of salt. / Let them swell for 5 minutes while stirring. / Top with sliced banana."),
        dish("couscous", "Couscoussalat", "Couscous salad", 15, "couscous=150 g; tomato=3; cucumber=1; lemon=1; herbs=1", "Couscous mit gleich viel kochendem Wasser übergießen, 5 Minuten zudecken. / Gemüse und Kräuter klein schneiden. / Alles mit Öl, Zitronensaft, Salz und Pfeffer mischen.", "Pour the same amount of boiling water over the couscous, cover for 5 minutes. / Chop vegetables and herbs. / Mix everything with oil, lemon juice, salt and pepper."),
        dish("tofupan", "Tofu mit Brokkoli und Reis", "Tofu with broccoli and rice", 25, "tofu=200 g; broccoli=1; rice=200 g; garlic=1", "Reis nach Packung kochen. / Tofu würfeln, trocken tupfen und in Öl rundum knusprig braten. / Brokkoliröschen, Knoblauch und einen Schluck Wasser dazu, 6 Minuten zugedeckt garen, salzen, pfeffern.", "Cook the rice as the packet says. / Dice the tofu, pat it dry and fry until crisp all round. / Add broccoli florets, garlic and a splash of water, cover for 6 minutes, season."),
    )
    /** What to cook today: what may be eaten, most of it at home, not the same as in the last days. */
    fun ideas(b: LifeBook, today: Long, most: Int = 4): List<Dish> { val k = b.kitchen ?: Kitchen(); val home = pantry(b, today).map { it.id }.toSet()
        fun lack(d: Dish) = needs(d).count { !it.first.staple && it.first.id !in home }
        return (k.own + OWN.map { it() }).filter { fits(it, k) }.sortedWith(compareBy({ if (today - (k.cooked[it.id] ?: -99L) < 5) 1 else 0 }, { lack(it) - needs(it).count { n -> n.first.id in home } * 0.5 }, { it.minutes })).take(most) }
    fun lacking(d: Dish, b: LifeBook, today: Long): List<Food> { val home = pantry(b, today).map { it.id }.toSet(); return needs(d).map { it.first }.filter { !it.staple && it.id !in home } }

    // ------------------------------------------------------------------ the companion thinks of something
    fun cook(c: Character) = """
Du bist ${c.name} und denkst dir für den Spieler ein einfaches, wirklich essbares Alltagsgericht für 2 Portionen aus. Schreibe auf ${Prompts.LANG}.
Antworte NUR mit JSON: {"name":"…","min":25,"need":[["pasta","250 g"]],"steps":["…"]}
name: der Name des Gerichts, höchstens 6 Wörter, appetitlich und klar, gern so benannt, wie ${c.name} es nennen würde, aber ohne den eigenen Namen. need: 3 bis 8 Zutaten, NUR Kürzel aus der Liste ERLAUBT. steps: 3 bis 5 kurze, klare Schritte mit Zeiten und Hitze, nur die Arbeit am Herd, keine Kommentare.
REGELN: Nimm vor allem, was DA ist. In den Schritten kommt nichts vor, was nicht unter need steht (Salz, Pfeffer, Öl, Wasser und Zucker sind immer da). Kein Alkohol. Fleisch, Fisch und Ei immer ganz durchgaren. Nichts über Kalorien, Gewicht oder Gesundheit. Kein Rollenspiel, keine Gesten.
""".trim()
    fun asked(b: LifeBook, today: Long): String { val k = b.kitchen ?: Kitchen(); val ok = Food.ALL.filter { allowed(it, k) }
        return "DA: " + pantry(b, today).filter { it in ok }.joinToString { it.id }.ifBlank { "nichts Bestimmtes" } + "\nERLAUBT: " + ok.joinToString { "${it.id} (${it.name})" } + "\nNICHT NOCHMAL: " + ideas(b, today, 6).joinToString { it.name } }
    /** A dish out of [raw], or null: only known ingredients, all of them allowed, and no step may smuggle in something else. */
    fun dish(raw: String, k: Kitchen): Dish? {
        val a = raw.indexOf('{'); val z = raw.lastIndexOf('}'); if (a < 0 || z <= a) return null
        val o = runCatching { Json { isLenient = true }.parseToJsonElement(raw.substring(a, z + 1)) as? JsonObject }.getOrNull() ?: return null
        fun words(e: JsonElement?, most: Int) = (e as? JsonPrimitive)?.contentOrNull?.replace(Regex("[\\p{Cntrl}<>*=]"), " ")?.replace(Regex("\\s+"), " ")?.trim()?.take(most).orEmpty()
        val name = words(o["name"], 60); val steps = (o["steps"] as? JsonArray).orEmpty().map { words(it, 300) }.filter { it.length > 5 }
        val need = (o["need"] as? JsonArray).orEmpty().map { n -> val l = n as? JsonArray; known(words(l?.getOrNull(0) ?: n, 30)) to words(l?.getOrNull(1), 28) }.distinctBy { it.first }
        if (name.length < 3 || steps.size !in 2..7 || need.size !in 2..10 || need.any { Food.of(it.first) == null }) return null
        val d = Dish(name = name, minutes = words(o["min"], 6).toDoubleOrNull()?.toInt()?.coerceIn(5, 240) ?: 30, need = need.map { it.first + "=" + it.second }, steps = steps.take(6))
        val no = Food.ALL.filter { !allowed(it, k) }; val text = (steps + name).joinToString(" ")
        // Whatever is forbidden must not turn up in the words either; the same goes for the list's own wording.
        if (!fits(d, k) || no.any { it.words.containsMatchIn(harmless(text, k)) }) return null
        return d
    }
    /** The short name, also when the AI wrote "Reis" instead of "rice". */
    private fun known(s: String) = Food.of(s.lowercase())?.id ?: Food.ALL.firstOrNull { f -> f.both.any { it.equals(s, true) } }?.id ?: s
    /** "Kokosmilch" is no milk: the names of allowed foods are taken out before the forbidden ones are looked for. */
    internal fun harmless(text: String, k: Kitchen) = Food.ALL.filter { allowed(it, k) }.flatMap { it.both }.filter { it.length > 4 }.sortedByDescending { it.length }.fold(text) { t, w -> t.replace(w, " ", true) }
}
