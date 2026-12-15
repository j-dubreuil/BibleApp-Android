package io.github.jdubreuil.bible

import io.github.jdubreuil.bible.data.Parallel
import io.github.jdubreuil.bible.data.Position
import io.github.jdubreuil.bible.data.Translation
import java.util.TimeZone

/** Contenu de la page d'accueil (identique à l'app iPhone et à la version web). */
data class DailyVerse(val bookCode: String, val chapter: Int, val verse: Int, val text: String, val reference: String)

/** Passages connus, d'un seul verset, numérotés de la même façon dans les trois traductions
 *  (Psaumes en numérotation hébraïque, convertie pour la Vulgate). */
private val VERSES_OF_THE_DAY = listOf(
    Triple("GEN", 1, 1), Triple("JHN", 1, 1), Triple("PSA", 23, 1), Triple("MAT", 5, 9), Triple("ISA", 41, 10),
    Triple("1CO", 13, 4), Triple("MIC", 6, 8), Triple("JHN", 13, 34), Triple("PRO", 3, 5), Triple("ROM", 12, 21),
    Triple("GEN", 1, 27), Triple("MAT", 11, 28), Triple("PSA", 119, 105), Triple("1JN", 4, 8), Triple("DEU", 6, 4),
    Triple("LUK", 6, 31), Triple("ECC", 3, 1), Triple("JHN", 8, 32), Triple("JOS", 1, 9), Triple("PHP", 4, 13),
    Triple("LEV", 19, 18), Triple("MAT", 7, 7), Triple("PSA", 121, 1), Triple("GAL", 5, 22), Triple("1SA", 16, 7),
    Triple("JHN", 14, 6), Triple("ISA", 40, 31), Triple("EPH", 4, 32), Triple("EXO", 3, 14), Triple("LUK", 6, 36),
    Triple("PSA", 27, 1), Triple("ROM", 8, 28), Triple("JER", 29, 11), Triple("MAT", 6, 34), Triple("PRO", 17, 17),
    Triple("1CO", 13, 13), Triple("LAM", 3, 22), Triple("JHN", 15, 13), Triple("HEB", 11, 1), Triple("GEN", 12, 2),
    Triple("MAT", 5, 14), Triple("COL", 3, 14), Triple("PSA", 136, 1), Triple("ACT", 20, 35), Triple("JAS", 1, 19),
    Triple("EXO", 20, 12), Triple("1PE", 5, 7), Triple("1JN", 4, 18), Triple("DEU", 31, 6), Triple("MAT", 22, 39),
    Triple("1TH", 5, 16), Triple("JHN", 3, 16), Triple("REV", 21, 4),
)

/** Jour local : le verset change à minuit et c'est le même pour tous ce jour-là. */
fun dayNumber(millis: Long = System.currentTimeMillis()): Int =
    Math.floorDiv(millis + TimeZone.getDefault().getOffset(millis), 86_400_000L).toInt()

private fun greekPsalm(n: Int): Int = if (n in 11..113 || n in 117..146) n - 1 else n

fun BibleViewModel.verseOfDay(): DailyVerse? {
    val translation = currentTranslation ?: return null
    val start = Math.floorMod(dayNumber(), VERSES_OF_THE_DAY.size)
    for (k in VERSES_OF_THE_DAY.indices) {
        val (book, c, v) = VERSES_OF_THE_DAY[(start + k) % VERSES_OF_THE_DAY.size]
        val chapter = if (book == "PSA" && translation.usesGreekPsalms) greekPsalm(c) else c
        val found = verse(chapter, v, book, translation) ?: continue
        return DailyVerse(book, chapter, v, found.text, "${bookName(book)} $chapter:$v")
    }
    return null
}

fun BibleViewModel.parallelOfDay(): Parallel? =
    parallels.takeIf { it.isNotEmpty() }?.let { it[Math.floorMod(dayNumber() * 7 + 3, it.size)] }

fun BibleViewModel.positionTitle(position: Position): String = "${bookName(position.bookCode)} ${position.chapter}"

/** Abréviation de la langue d'une traduction (FR, ENG, LAT), affichée dans le sélecteur.
 *  Si deux traductions bibliques ont la même langue, on ajoute leur sigle pour les distinguer. */
fun BibleViewModel.languageBadge(translation: Translation): String {
    val badges = mapOf("fr" to "FR", "en" to "ENG", "la" to "LAT", "he" to "HÉB", "ar" to "AR")
    val code = badges[translation.language] ?: translation.language.uppercase()
    val same = bibleTranslations.count { it.language == translation.language } > 1
    return if (same) "$code ${translation.id}" else code
}
