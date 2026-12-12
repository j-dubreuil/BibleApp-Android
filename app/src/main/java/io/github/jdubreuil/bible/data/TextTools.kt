package io.github.jdubreuil.bible.data

import java.text.Normalizer

/**
 * Transforme la saisie de l'utilisateur en requête FTS5 sûre.
 *
 * - `amour dieu`    → versets contenant les deux mots (et leurs débuts : « amour* »)
 * - `"dieu a tant"` → expression exacte
 * Les accents, la casse, les ligatures (æ, œ) et les voyelles hébraïques et arabes sont ignorés.
 */
object SearchQuery {
    private val ligatures = mapOf('æ' to "ae", 'Æ' to "Ae", 'œ' to "oe", 'Œ' to "Oe")
    private val arabicLetters = mapOf(
        'أ' to "ا", 'إ' to "ا", 'آ' to "ا", 'ٱ' to "ا", 'ى' to "ي", 'ة' to "ه", 'ؤ' to "و", 'ئ' to "ي",
    )
    private val hebrewMarks = setOf(0x05BF, 0x05C1, 0x05C2, 0x05C4, 0x05C5, 0x05C7)
    private val separators = Regex("[^\\p{L}\\p{N}]+")

    /** Voyelles et accents de cantillation hébreux, voyelles (harakat) arabes. */
    private fun isVowelMark(cp: Int) =
        cp in 0x0591..0x05BD || cp in hebrewMarks ||
            cp in 0x0610..0x061A || cp in 0x064B..0x065F || cp == 0x0670 ||
            cp in 0x06D6..0x06ED || cp == 0x0640

    /** Même normalisation que normalize_for_search dans build_bible_db.py. */
    fun normalize(text: String): String {
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            i += Character.charCount(cp)
            if (isVowelMark(cp)) continue
            if (cp < 0x10000) {
                val replacement = ligatures[cp.toChar()] ?: arabicLetters[cp.toChar()]
                if (replacement != null) {
                    out.append(replacement)
                    continue
                }
            }
            out.appendCodePoint(cp)
        }
        return out.toString()
    }

    /** Mots significatifs de la saisie (sert aussi au surlignage des résultats). */
    fun terms(input: String): List<String> = normalize(input).split(separators).filter { it.isNotEmpty() }

    fun fts(input: String): String? {
        val trimmed = input.trim()
        val words = terms(trimmed)
        if (words.isEmpty()) return null
        val isPhrase = trimmed.length > 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")
        if (isPhrase) return "\"" + words.joinToString(" ") + "\""
        return words.joinToString(" ") { "\"$it\"*" }
    }

    /** Requête « l'un OU l'autre » : sert à chercher des noms propres. */
    fun anyOf(words: List<String>): String? {
        val allTerms = words.flatMap { terms(it) }
        if (allTerms.isEmpty()) return null
        return allTerms.joinToString(" OR ") { "\"$it\"*" }
    }

    /**
     * Version du texte sans accents ni majuscules, de MÊME longueur que l'original
     * (un caractère pour un caractère), pour retrouver la position des mots à surligner.
     */
    fun fold(text: String): String = buildString(text.length) {
        for (c in text) {
            val decomposed = Normalizer.normalize(c.toString(), Normalizer.Form.NFD)
            append(decomposed.firstOrNull()?.lowercaseChar() ?: c)
        }
    }
}

/**
 * Conversion de la numérotation « standard » (Louis Segond, WEB, parallels.json)
 * vers la numérotation hébraïque (texte massorétique, JPS 1917), pour la Torah.
 */
object Versification {
    private data class Rule(val book: String, val chapter: Int, val verses: IntRange, val newChapter: Int, val offset: Int)

    private val toHebrewRules = listOf(
        Rule("GEN", 31, 55..55, 32, -54),
        Rule("GEN", 32, 1..32, 32, 1),
        Rule("EXO", 8, 1..4, 7, 25),
        Rule("EXO", 8, 5..32, 8, -4),
        Rule("EXO", 22, 1..1, 21, 36),
        Rule("EXO", 22, 2..31, 22, -1),
        Rule("LEV", 6, 1..7, 5, 19),
        Rule("LEV", 6, 8..30, 6, -7),
        Rule("NUM", 16, 36..50, 17, -35),
        Rule("NUM", 17, 1..13, 17, 15),
        Rule("NUM", 29, 40..40, 30, -39),
        Rule("NUM", 30, 1..16, 30, 1),
        Rule("DEU", 12, 32..32, 13, -31),
        Rule("DEU", 13, 1..18, 13, 1),
        Rule("DEU", 22, 30..30, 23, -29),
        Rule("DEU", 23, 1..25, 23, 1),
        Rule("DEU", 29, 1..1, 28, 68),
        Rule("DEU", 29, 2..29, 29, -1),
    )

    fun toHebrew(book: String, chapter: Int, verse: Int): Pair<Int, Int> {
        val rule = toHebrewRules.firstOrNull { it.book == book && it.chapter == chapter && verse in it.verses }
            ?: return chapter to verse
        return rule.newChapter to verse + rule.offset
    }

    fun toHebrew(passage: Passage): Passage {
        val (c1, v1) = toHebrew(passage.bookCode, passage.c1, passage.v1)
        val (c2, v2) = toHebrew(passage.bookCode, passage.c2, passage.v2)
        return Passage(passage.bookCode, c1, v1, c2, v2)
    }
}

/**
 * Correspondance entre la numérotation grecque des Psaumes (Septante, Vulgate,
 * liturgie orthodoxe) et la numérotation hébraïque (Bibles protestantes…).
 */
object PsalmNumbering {
    data class Match(val numbers: List<Int>, val isPart: Boolean) {
        fun sentence(place: String): String = when {
            isPart -> "Ce psaume fait partie du Psaume ${numbers.first()} $place."
            numbers.size == 2 -> "Ce psaume correspond aux Psaumes ${numbers[0]} et ${numbers[1]} $place."
            else -> "Ce psaume porte le numéro ${numbers[0]} $place."
        }
    }

    /** Numéro grec ou latin → numéro hébreu ; null quand les deux sont identiques. */
    fun hebrewFromGreek(n: Int): Match? = when (n) {
        9 -> Match(listOf(9, 10), false)
        in 10..112 -> Match(listOf(n + 1), false)
        113 -> Match(listOf(114, 115), false)
        114, 115 -> Match(listOf(116), true)
        in 116..145 -> Match(listOf(n + 1), false)
        146, 147 -> Match(listOf(147), true)
        else -> null
    }

    /** Numéro hébreu → numéro grec ou latin ; null quand les deux sont identiques. */
    fun greekFromHebrew(n: Int): Match? = when (n) {
        9, 10 -> Match(listOf(9), true)
        in 11..113 -> Match(listOf(n - 1), false)
        114, 115 -> Match(listOf(113), true)
        116 -> Match(listOf(114, 115), false)
        in 117..146 -> Match(listOf(n - 1), false)
        147 -> Match(listOf(146, 147), false)
        else -> null
    }
}

/** Quand chaque texte a été mis par écrit (estimations d'historiens ; tradition indiquée quand elle diffère). */
object TextContext {
    const val TORAH = "Torah : attribuée à Moïse par la tradition ; selon les historiens, mise par écrit progressivement, sous sa forme finale vers les VIe-Ve s. av. J.-C."
    const val HEBREW_BIBLE = "Bible hébraïque : livres mis par écrit entre le VIIIe et le IIe s. av. J.-C. environ, selon les historiens."
    const val DEUTEROCANON = "Livres deutérocanoniques : écrits entre le IIIe et le Ier s. av. J.-C. environ."
    const val GOSPELS = "Évangiles : rédigés entre 65 et 100 apr. J.-C. environ, selon les historiens."
    const val NEW_TESTAMENT = "Nouveau Testament : écrit entre 50 et 100 apr. J.-C. environ."
    const val QURAN = "Coran : révélé à Mahomet entre 610 et 632 apr. J.-C. selon la tradition musulmane ; rassemblé en un recueil vers 650."

    private val gospelBooks = setOf("MAT", "MRK", "LUK", "JHN")
    private val newTestamentBooks = setOf(
        "MAT", "MRK", "LUK", "JHN", "ACT", "ROM", "1CO", "2CO", "GAL", "EPH", "PHP", "COL",
        "1TH", "2TH", "1TI", "2TI", "TIT", "PHM", "HEB", "JAS", "1PE", "2PE", "1JN", "2JN", "3JN", "JUD", "REV",
    )

    fun writing(corpus: Corpus, bookCode: String): String = when (corpus) {
        Corpus.QURAN -> QURAN
        Corpus.TORAH -> TORAH
        Corpus.BIBLE -> when (bookCode) {
            in Book.TORAH_BOOKS -> TORAH
            in gospelBooks -> GOSPELS
            in newTestamentBooks -> NEW_TESTAMENT
            in Book.DEUTEROCANON -> DEUTEROCANON
            else -> HEBREW_BIBLE
        }
    }

    fun writings(parallel: Parallel, showTorah: Boolean, showQuran: Boolean): List<String> {
        val notes = mutableListOf<String>()
        parallel.bible.forEach { notes += writing(Corpus.BIBLE, it.bookCode) }
        if (showTorah) parallel.torahPassages.forEach { notes += writing(Corpus.TORAH, it.bookCode) }
        if (showQuran) parallel.quran.forEach { notes += writing(Corpus.QURAN, it.bookCode) }
        return notes.distinct()
    }
}
