package io.github.jdubreuil.bible.data

enum class Corpus(val title: String) {
    BIBLE("Bible"), TORAH("Torah"), QURAN("Coran");

    companion object {
        fun from(raw: String) = when (raw) {
            "torah" -> TORAH
            "quran" -> QURAN
            else -> BIBLE
        }
    }
}

data class Translation(
    val id: String,
    val corpus: Corpus,
    val name: String,
    val language: String,
    val isRightToLeft: Boolean,
    val usesHebrewVersification: Boolean,
    /** Psaumes numérotés selon la Bible grecque (Vulgate, Septante). */
    val usesGreekPsalms: Boolean,
    /** D'où vient cette traduction (ex. « Bible latine de l'Église catholique »). */
    val tradition: String,
    val license: String,
)

enum class Testament(val title: String) {
    OLD("Ancien Testament"), NEW("Nouveau Testament"), APPENDIX("Appendice");

    companion object {
        fun from(raw: String) = when (raw) {
            "OT" -> OLD
            "NT" -> NEW
            else -> APPENDIX
        }
    }
}

data class Book(val code: String, val name: String, val testament: Testament, val chapterCount: Int) {
    val isDeuterocanonical: Boolean get() = code in DEUTEROCANON

    companion object {
        val TORAH_BOOKS = setOf("GEN", "EXO", "LEV", "NUM", "DEU")

        /** Livres reconnus par les catholiques et les orthodoxes, absents des Bibles protestantes. */
        val DEUTEROCANON = setOf(
            "TOB", "JDT", "ESG", "WIS", "SIR", "BAR", "LJE", "DAG", "1MA", "2MA", "PS2", "MAN", "1ES", "2ES",
        )
    }
}

data class Verse(val id: Long, val chapter: Int, val number: Int, val text: String)

data class Position(val bookCode: String, val chapter: Int)

/** Un passage : un livre, du verset (c1:v1) au verset (c2:v2) inclus. */
data class Passage(val bookCode: String, val c1: Int, val v1: Int, val c2: Int, val v2: Int) {
    val startKey: Int get() = c1 * 1000 + v1
    val endKey: Int get() = c2 * 1000 + v2

    fun overlaps(other: Passage) =
        bookCode == other.bookCode && startKey <= other.endKey && other.startKey <= endKey

    fun touches(chapter: Int) = chapter in c1..c2

    val isInTorah: Boolean get() = bookCode in Book.TORAH_BOOKS

    /** "3:16", "3:16-18", "6:5-9:17" */
    val numbers: String
        get() = if (c1 == c2) {
            if (v1 == v2) "$c1:$v1" else "$c1:$v1-$v2"
        } else {
            "$c1:$v1-$c2:$v2"
        }

    companion object {
        fun of(bookCode: String, chapter: Int, verses: IntRange) =
            Passage(bookCode, chapter, verses.first, chapter, verses.last)
    }
}

enum class ParallelKind(val label: String) {
    PARALLEL("Récit commun"), QUOTE("Citation"), DIVERGENCE("Divergence");

    companion object {
        fun from(raw: String) = when (raw) {
            "quote" -> QUOTE
            "divergence" -> DIVERGENCE
            else -> PARALLEL
        }
    }
}

/** Un thème de récits en commun (voir parallels.json dans le dépôt BibleApp). */
data class Parallel(
    val id: String,
    val kind: ParallelKind,
    val theme: String,
    val note: String,
    /** Époque racontée par les passages. */
    val period: String,
    val bible: List<Passage>,
    val torah: List<Passage>,
    val quran: List<Passage>,
) {
    fun matches(selection: Passage) = bible.any { it.overlaps(selection) }

    /** Passages de la Torah : ceux indiqués, plus les passages bibliques de Genèse à Deutéronome. */
    val torahPassages: List<Passage> get() = (torah + bible.filter { it.isInTorah }).distinct()
}

data class SearchHit(
    val id: Long,
    val bookCode: String,
    val bookName: String,
    val chapter: Int,
    val verse: Int,
    val text: String,
) {
    val reference: String get() = "$bookName $chapter:$verse"
}

data class SearchResult(val hits: List<SearchHit>, val total: Int) {
    companion object {
        val EMPTY = SearchResult(emptyList(), 0)
    }
}

/** Demande de défilement vers un verset (l'identifiant change à chaque demande). */
data class ScrollRequest(val verse: Int, val id: Long = System.nanoTime())

/** Ce que l'écran « Récits en commun » doit afficher : la sélection de l'utilisateur. */
data class CompareRequest(val passage: Passage, val text: String)
