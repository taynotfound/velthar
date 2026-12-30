package app.velthar.game

import app.velthar.data.*

/**
 * The language somebody really speaks, not only an accent (that is [Dialects]). Writing is up to the AI and works in nearly every living language;
 * for speaking there are 31 languages in one voice package ([app.velthar.ai.VoicePacks.LIGHT]), loaded when the first of them is needed. The others
 * use the phone's own voice, or else [Tongue.voice], the one that reads the letters most alike; the player is told so.
 */
object Tongues {
    /** [voice]: the language the package reads it in, null if it knows none of the letters. [hello]: only invented ones, to hit the sound. */
    class Tongue(val code: String, private val de: String, private val en: String, val voice: String?, val hello: String = "") { val name get() = tr(de, en); val made get() = hello.isNotEmpty(); val own get() = voice == code; fun fits(q: String) = de.contains(q, true) || en.contains(q, true) || code.equals(q, true) }
    private const val REAL = "en|Englisch|English;de|Deutsch|German;fr|Französisch|French;es|Spanisch|Spanish;it|Italienisch|Italian;pt|Portugiesisch|Portuguese;ru|Russisch|Russian;ja|Japanisch|Japanese;ko|Koreanisch|Korean;ar|Arabisch|Arabic;bg|Bulgarisch|Bulgarian;cs|Tschechisch|Czech;da|Dänisch|Danish;el|Griechisch|Greek;et|Estnisch|Estonian;fi|Finnisch|Finnish;hi|Hindi|Hindi;hr|Kroatisch|Croatian;hu|Ungarisch|Hungarian;id|Indonesisch|Indonesian;lt|Litauisch|Lithuanian;lv|Lettisch|Latvian;nl|Niederländisch|Dutch;pl|Polnisch|Polish;ro|Rumänisch|Romanian;sk|Slowakisch|Slovak;sl|Slowenisch|Slovenian;sv|Schwedisch|Swedish;tr|Türkisch|Turkish;uk|Ukrainisch|Ukrainian;vi|Vietnamesisch|Vietnamese;zh|Chinesisch (Mandarin)|Chinese (Mandarin)|-;yue|Kantonesisch|Cantonese|-;th|Thailändisch|Thai|-;he|Hebräisch|Hebrew|-;yi|Jiddisch|Yiddish|-;fa|Persisch|Persian|-;ur|Urdu|Urdu|-;ps|Paschtu|Pashto|-;bn|Bengalisch|Bengali|-;pa|Panjabi|Punjabi|-;gu|Gujarati|Gujarati|-;mr|Marathi|Marathi|hi;ne|Nepalesisch|Nepali|hi;ta|Tamil|Tamil|-;te|Telugu|Telugu|-;kn|Kannada|Kannada|-;ml|Malayalam|Malayalam|-;si|Singhalesisch|Sinhala|-;my|Birmanisch|Burmese|-;km|Khmer|Khmer|-;lo|Laotisch|Lao|-;bo|Tibetisch|Tibetan|-;mn|Mongolisch|Mongolian|ru;ka|Georgisch|Georgian|-;hy|Armenisch|Armenian|-;am|Amharisch|Amharic|-;ti|Tigrinya|Tigrinya|-;no|Norwegisch|Norwegian|da;is|Isländisch|Icelandic|sv;fo|Färöisch|Faroese|da;ca|Katalanisch|Catalan|es;gl|Galicisch|Galician|pt;eu|Baskisch|Basque|es;oc|Okzitanisch|Occitan|fr;co|Korsisch|Corsican|it;sc|Sardisch|Sardinian|it;scn|Sizilianisch|Sicilian|it;nap|Neapolitanisch|Neapolitan|it;rm|Rätoromanisch|Romansh|it;lb|Luxemburgisch|Luxembourgish|de;nds|Plattdeutsch|Low German|de;fy|Friesisch|Frisian|nl;af|Afrikaans|Afrikaans|nl;ga|Irisch|Irish Gaelic|en;gd|Schottisch-Gälisch|Scottish Gaelic|en;cy|Walisisch|Welsh|en;br|Bretonisch|Breton|fr;kw|Kornisch|Cornish|en;gv|Manx|Manx|en;mt|Maltesisch|Maltese|it;sq|Albanisch|Albanian|it;bs|Bosnisch|Bosnian|hr;sr|Serbisch|Serbian|hr;mk|Mazedonisch|Macedonian|bg;be|Belarussisch|Belarusian|ru;hsb|Sorbisch|Sorbian|cs;csb|Kaschubisch|Kashubian|pl;rom|Romani|Romani|ro;se|Nordsamisch|Northern Sami|fi;kl|Grönländisch|Greenlandic|da;iu|Inuktitut|Inuktitut|-;az|Aserbaidschanisch|Azerbaijani|tr;kk|Kasachisch|Kazakh|ru;ky|Kirgisisch|Kyrgyz|ru;uz|Usbekisch|Uzbek|tr;tk|Turkmenisch|Turkmen|tr;tt|Tatarisch|Tatar|ru;tg|Tadschikisch|Tajik|ru;ku|Kurdisch (Kurmandschi)|Kurdish (Kurmanji)|tr;ce|Tschetschenisch|Chechen|ru;ab|Abchasisch|Abkhaz|ru;os|Ossetisch|Ossetian|ru;ug|Uigurisch|Uyghur|ar;sah|Jakutisch|Yakut|ru;ms|Malaiisch|Malay|id;jv|Javanisch|Javanese|id;su|Sundanesisch|Sundanese|id;tl|Filipino (Tagalog)|Filipino (Tagalog)|id;ceb|Cebuano|Cebuano|id;ilo|Ilokano|Ilocano|id;mg|Madagassisch|Malagasy|id;mi|Maori|Maori|es;haw|Hawaiisch|Hawaiian|es;sm|Samoanisch|Samoan|es;to|Tongaisch|Tongan|es;fj|Fidschi|Fijian|es;ty|Tahitianisch|Tahitian|es;tpi|Tok Pisin|Tok Pisin|en;hmn|Hmong|Hmong|vi;sw|Swahili|Swahili|id;ha|Hausa|Hausa|id;yo|Yoruba|Yoruba|it;ig|Igbo|Igbo|it;zu|Zulu|Zulu|it;xh|Xhosa|Xhosa|it;st|Sesotho|Sesotho|it;tn|Setswana|Tswana|it;sn|Shona|Shona|it;ny|Chichewa|Chichewa|it;rw|Kinyarwanda|Kinyarwanda|it;lg|Luganda|Luganda|it;ln|Lingála|Lingala|it;kg|Kikongo|Kikongo|it;wo|Wolof|Wolof|fr;ff|Fulfulde|Fula|it;bm|Bambara|Bambara|fr;ak|Twi|Twi|it;ee|Ewe|Ewe|it;so|Somali|Somali|it;om|Oromo|Oromo|it;ber|Berberisch (Tamazight)|Berber (Tamazight)|fr;pcm|Nigerianisches Pidgin|Nigerian Pidgin|en;ht|Haitianisches Kreol|Haitian Creole|fr;jam|Jamaikanisches Patois|Jamaican Patois|en;pap|Papiamento|Papiamento|es;srn|Sranantongo|Sranan Tongo|nl;qu|Quechua|Quechua|es;ay|Aymara|Aymara|es;gn|Guaraní|Guarani|es;nah|Nahuatl|Nahuatl|es;yua|Maya (Yukatekisch)|Maya (Yucatec)|es;arn|Mapudungun|Mapudungun|es;nv|Navajo|Navajo|es;chr|Cherokee|Cherokee|-;oj|Ojibwe|Ojibwe|en;lkt|Lakota|Lakota|es;sco|Schottisch (Scots)|Scots|en;ang|Altenglisch|Old English|de;gmh|Mittelhochdeutsch|Middle High German|de;non|Altnordisch|Old Norse|sv;got|Gotisch|Gothic|de;la|Latein|Latin|it;grc|Altgriechisch|Ancient Greek|el;sa|Sanskrit|Sanskrit|hi;egy|Altägyptisch|Ancient Egyptian|ar;akk|Akkadisch|Akkadian|ar;arc|Aramäisch|Aramaic|ar;sux|Sumerisch|Sumerian|tr;eo|Esperanto|Esperanto|it;ia|Interlingua|Interlingua|it"
    private const val MADE = "sjn|Elbisch (Sindarin)|Elvish (Sindarin)|fi|Mae govannen, mellon.;qya|Hochelbisch (Quenya)|High Elvish (Quenya)|fi|Elen síla lúmenn' omentielvo.;khz|Zwergisch (Khuzdul)|Dwarvish (Khuzdul)|ar|Baruk Khazâd!;hvl|Hochvalyrisch|High Valyrian|it|Valar morghulis.;dth|Dothraki|Dothraki|tr|M'athchomaroon!;tlh|Klingonisch|Klingon|de|nuqneH;dra|Drachensprache (Velthar)|Dragon tongue (Velthar)|hu|Vaar seth, orrakim.;gob|Koboldisch (Velthar)|Goblin (Velthar)|cs|Knipp-knapp, wizz tuk?"
    private fun read(s: String) = s.split(';').map { it.split('|') }.map { Tongue(it[0], it[1], it[2], (it.getOrNull(3) ?: it[0]).takeIf { v -> v != "-" }, it.getOrElse(4) { "" }) }
    val ALL: List<Tongue> by lazy { read(REAL) + read(MADE) }
    /** Everything but what the app speaks anyway; those with a voice of their own first. */
    fun offered(q: String = ""): List<Tongue> { val home = if (Lang.en) "en" else "de"; return ALL.filter { it.code != home && (q.isBlank() || it.fits(q.trim())) }.sortedWith(compareBy({ if (it.own) 0 else if (it.made) 1 else 2 }, { it.name })) }
    fun of(code: String): Tongue? = if (code.isEmpty()) null else ALL.firstOrNull { it.code == code && it.code != if (Lang.en) "en" else "de" }
    fun of(c: Character?) = c?.takeIf { it.kindOf != Kind.PET }?.let { of(it.tongue) }

    private val home get() = tr("Deutsch", "English")
    /**
     * The role is played in the language of the app; what was said is translated afterwards ([ask], [join]). Asked to do both at once the models
     * mixed the two up in every second answer (tried with French, Sindarin and Zulu).
     */
    fun sheet(c: Character): String { val t = of(c) ?: return ""; return "Muttersprache: ${t.name}. Die App übersetzt, was ${c.name} sagt; schreib alles ganz normal auf $home, ohne fremde Wörter einzustreuen." }

    private val ACT = Regex("\\*[^*]*\\*")
    /** What is said aloud in [text], in pieces of one or two sentences. */
    fun said(text: String): List<IntRange> { val out = mutableListOf<IntRange>(); val acts = ACT.findAll(text).map { it.range }.toList()
        fun add(a: Int, b: Int) { var s = a; while (s < b) { val nl = text.indexOf('\n', s).let { if (it < 0 || it > b) b else it }; var x = s
                for (e in Regex("[.!?…]+[\"“”»«]?(?=\\s|$)").findAll(text.substring(s, nl)).map { s + it.range.last + 1 }) if (e - x >= 45) { out += x until e; x = e }
                out += x until nl; s = nl + 1 } }
        var at = 0; for (r in acts) { add(at, r.first); at = r.last + 1 }; add(at, text.length)
        return out.mapNotNull { r -> var a = r.first; var b = r.last; while (a <= b && text[a].isWhitespace()) a++; while (b >= a && text[b].isWhitespace()) b--; (a..b).takeIf { b >= a && text.substring(a, b + 1).any(Char::isLetter) } } }
    /** Many languages change their endings with who speaks to whom ("ma chérie" to a man was the first slip). */
    private fun who(c: Character, p: Profile?): String {
        val she = if (c.fromTemplate != null || c.voice != null) app.velthar.ai.NaturalVoice.voiceFor(c).female else app.velthar.ai.RadioPlay.female(c.name, "${c.appearanceSource} ${c.tagline}"); val says = "Es spricht ${c.name}" + (when (she) { true -> " (weiblich)"; false -> " (männlich)"; null -> "" })
        val to = when (p?.prefs?.gender) { "w" -> "einer Frau"; "m" -> "einem Mann"; "nb" -> "einer nichtbinären Person (möglichst ohne Geschlecht anreden)"; else -> "jemandem, dessen Geschlecht unbekannt ist (möglichst ohne Geschlecht anreden)" }
        return "$says zu $to; Endungen und Kosenamen passen dazu. "
    }
    /** System and question for the translation of [text]; null if nothing was said. */
    fun ask(c: Character, text: String, player: Profile? = null): Pair<String, String>? { val t = of(c) ?: return null; val l = said(text); if (l.isEmpty()) return null
        return ("Du übersetzt, was eine Figur sagt, ins Sprachen-Ziel »${t.name}«: natürlich gesprochen, richtig, eher einfach, in der üblichen Schrift dieser Sprache. Namen bleiben. " + who(c, player) + (if (t.made) "Es ist eine erfundene Sprache (klingt so: »${t.hello}«): nimm bekannte Wörter und Regeln, wo es sie gibt, und bilde fehlende Wörter in genau diesem Klang; nie $home stehen lassen. " else "") +
            "Jede Zeile beginnt mit ihrer Nummer und einem |. Antworte mit genau denselben Nummern, eine Zeile pro Nummer, nur mit der Übersetzung, ohne Erklärung, ohne Klammern um Wörter und ohne das Original.") to l.mapIndexed { i, r -> "${i + 1}| ${text.substring(r)}" }.joinToString("\n") }
    /** Puts the translated pieces in their places, with the meaning behind each; [text] itself if too much is missing. */
    fun join(text: String, got: String?): String { val l = said(text); val lines = Regex("(?m)^\\s*(\\d+)\\s*\\|\\s*(.+?)\\s*$").findAll(got.orEmpty()).associate { it.groupValues[1].toInt() to it.groupValues[2].replace(MARKS, "") }
        fun of(i: Int) = lines[i + 1]?.takeIf { x -> x.any(Char::isLetter) && x.length <= 40 + 5 * (l[i].last - l[i].first + 1) }
        if (l.isEmpty() || l.indices.count { of(it) != null } * 3 < l.size * 2) return text
        val b = StringBuilder(); var at = 0; for ((i, r) in l.withIndex()) { b.append(text, at, r.first); val was = text.substring(r); val x = of(i); b.append(if (x == null || x.equals(was, true)) was else "$x ⟨$was⟩"); at = r.last + 1 }; return b.append(text, at, text.length).toString() }
    /** Some models put every invented word in little brackets. */
    private val MARKS = Regex("[*⟨⟩‹›\\[\\]]")
    private val PAIR = Regex("[^*\\n⟩]*⟨([^⟩]*)⟩")
    /** Back again, for the AI and for whoever searches old chats: everything in the language of the app. */
    fun home(text: String) = if ('⟨' !in text) text else PAIR.replace(text) { val g = it.value; (if (g.first().isWhitespace()) " " else "") + it.groupValues[1] }.trim()
    private val TOLD = Regex("\\s*⟨[^⟩]*(⟩|$)")
    /** What is read aloud, and shown when no translation is wanted. */
    fun aloud(text: String) = TOLD.replace(text, "").trim()
}
