package io.github.jdubreuil.bible

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import io.github.jdubreuil.bible.data.BibleDatabase
import io.github.jdubreuil.bible.data.Book
import io.github.jdubreuil.bible.data.CompareRequest
import io.github.jdubreuil.bible.data.Corpus
import io.github.jdubreuil.bible.data.Parallel
import io.github.jdubreuil.bible.data.Passage
import io.github.jdubreuil.bible.data.Position
import io.github.jdubreuil.bible.data.PsalmNumbering
import io.github.jdubreuil.bible.data.ScrollRequest
import io.github.jdubreuil.bible.data.SearchQuery
import io.github.jdubreuil.bible.data.SearchResult
import io.github.jdubreuil.bible.data.TraditionsData
import io.github.jdubreuil.bible.data.Translation
import io.github.jdubreuil.bible.data.Verse
import io.github.jdubreuil.bible.data.Versification
import java.text.Normalizer

enum class AppTab(val label: String) {
    HOME("Accueil"), READ("Lire"), SEARCH("Rechercher"), SHARED("Récits"), TRADITIONS("Traditions")
}

/**
 * État de l'app : traduction choisie, position de lecture, chapitre affiché,
 * sélection de versets, données des récits communs et des traditions.
 * (Équivalent de BibleStore dans l'app iPhone.)
 */
class BibleViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("bible", Context.MODE_PRIVATE)

    var loadError by mutableStateOf<String?>(null)
        private set

    private val database: BibleDatabase? = try {
        BibleDatabase.open(application)
    } catch (e: Exception) {
        loadError = e.message ?: "Erreur inconnue à l'ouverture de la base."
        null
    }

    var translations by mutableStateOf<List<Translation>>(emptyList())
        private set
    var books by mutableStateOf<List<Book>>(emptyList())
        private set
    var verses by mutableStateOf<List<Verse>>(emptyList())
        private set
    var translationId by mutableStateOf("")
        private set
    var position by mutableStateOf(Position("GEN", 1))
        private set
    var parallels by mutableStateOf<List<Parallel>>(emptyList())
        private set

    var selectedTab by mutableStateOf(AppTab.HOME)

    /** Recherche lancée depuis l'accueil, reprise par l'onglet Rechercher. */
    var pendingSearch by mutableStateOf<String?>(null)
    var highlightedVerse by mutableStateOf<Int?>(null)
    var scrollRequest by mutableStateOf<ScrollRequest?>(null)

    /** Versets sélectionnés dans le chapitre affiché (numéros). */
    var selectedVerses by mutableStateOf<Set<Int>>(emptySet())

    var fontSize by mutableStateOf(prefs.getFloat("fontSize", 19f))
        private set

    /** L'explication des récits en commun s'affiche d'elle-même la première fois. */
    var introSeen by mutableStateOf(prefs.getBoolean("sharedStoriesIntroSeen", false))
        private set

    fun markIntroSeen() {
        introSeen = true
        prefs.edit().putBoolean("sharedStoriesIntroSeen", true).apply()
    }

    val traditions: TraditionsData? = TraditionsData.load(application)

    private var frenchBookNames: Map<String, String> = emptyMap()
    private var suraNames: Map<Int, String> = emptyMap()
    private var names: Map<String, Map<String, List<String>>> = emptyMap()

    init {
        val db = database
        if (db != null) {
            try {
                translations = db.translations()
                parallels = db.parallels()
                frenchBookNames = db.bookNames("fr")
                suraNames = db.suraNames()
                names = db.names()

                val bibles = bibleTranslations
                val saved = prefs.getString("translationId", null)
                translationId = bibles.firstOrNull { it.id == saved }?.id ?: bibles.firstOrNull()?.id.orEmpty()
                val savedBook = prefs.getString("bookCode", null)
                if (savedBook != null) position = Position(savedBook, prefs.getInt("chapter", 1))
                reloadBooks()
                loadChapter()
            } catch (e: Exception) {
                loadError = e.message ?: "Erreur de lecture de la base."
            }
        }
    }

    // MARK: Lecture

    val bibleTranslations: List<Translation> get() = translations.filter { it.corpus == Corpus.BIBLE }
    fun translationsOf(corpus: Corpus) = translations.filter { it.corpus == corpus }

    val currentTranslation: Translation? get() = translations.firstOrNull { it.id == translationId }
    val currentBook: Book? get() = book(position.bookCode)
    fun book(code: String): Book? = books.firstOrNull { it.code == code }

    val title: String get() = currentBook?.let { "${it.name} ${position.chapter}" }.orEmpty()

    fun selectTranslation(id: String) {
        if (id == translationId) return
        translationId = id
        prefs.edit().putString("translationId", id).apply()
        reloadBooks()
        loadChapter()
    }

    fun goTo(bookCode: String, chapter: Int, verse: Int? = null) {
        position = Position(bookCode, chapter)
        highlightedVerse = verse
        loadChapter()
        scrollRequest = ScrollRequest(verse ?: verses.firstOrNull()?.number ?: 1)
        prefs.edit().putString("bookCode", bookCode).putInt("chapter", chapter).apply()
    }

    val hasPreviousChapter: Boolean get() = previousPosition != null
    val hasNextChapter: Boolean get() = nextPosition != null
    fun goToPreviousChapter() = previousPosition?.let { goTo(it.bookCode, it.chapter) }
    fun goToNextChapter() = nextPosition?.let { goTo(it.bookCode, it.chapter) }

    fun changeFontSize(delta: Float) {
        fontSize = (fontSize + delta).coerceIn(13f, 34f)
        prefs.edit().putFloat("fontSize", fontSize).apply()
    }

    /** Note sur la numérotation des Psaumes (ex. Ps 22 latin = Ps 23 hébreu). */
    val psalmNumberingNote: String?
        get() {
            if (position.bookCode != "PSA") return null
            val translation = currentTranslation ?: return null
            return if (translation.usesGreekPsalms) {
                PsalmNumbering.hebrewFromGreek(position.chapter)?.let {
                    "Numérotation grecque et latine. " + it.sentence("dans les Bibles hébraïques et protestantes")
                }
            } else {
                PsalmNumbering.greekFromHebrew(position.chapter)?.sentence("dans la Vulgate et la liturgie orthodoxe")
            }
        }

    // MARK: Sélection

    fun toggleSelection(verse: Int) {
        selectedVerses = if (verse in selectedVerses) selectedVerses - verse else selectedVerses + verse
    }

    fun clearSelection() {
        selectedVerses = emptySet()
    }

    /** La sélection, étendue du premier au dernier verset choisi. */
    val selection: Passage?
        get() {
            val first = selectedVerses.minOrNull() ?: return null
            val last = selectedVerses.maxOrNull() ?: return null
            return Passage.of(position.bookCode, position.chapter, first..last)
        }

    val selectionText: String
        get() {
            val sel = selection ?: return ""
            return verses.filter { it.number in sel.v1..sel.v2 }.joinToString(" ") { it.text }
        }

    fun compareRequestForSelection(): CompareRequest? = selection?.let { CompareRequest(it, selectionText) }

    // MARK: Références et textes

    fun bookName(code: String): String = book(code)?.name ?: frenchBookNames[code] ?: code

    /** « Genèse 6:5-9:17 », « Coran 12:4-22 (Yusuf) » */
    fun reference(passage: Passage, corpus: Corpus): String {
        if (corpus == Corpus.QURAN) {
            val sura = suraNames[passage.c1]?.let { " ($it)" }.orEmpty()
            return "Coran ${passage.numbers}$sura"
        }
        return "${bookName(passage.bookCode)} ${passage.numbers}"
    }

    /** Versets d'un passage, convertis en numérotation hébraïque si la traduction l'utilise. */
    fun textOf(passage: Passage, translation: Translation): List<Verse> {
        val target = if (translation.usesHebrewVersification && currentTranslation?.usesHebrewVersification != true) {
            Versification.toHebrew(passage)
        } else {
            passage
        }
        return runCatching { database?.verses(translation.id, target) }.getOrNull().orEmpty()
    }

    fun verse(chapter: Int, verse: Int, book: String, translation: Translation): Verse? =
        textOf(Passage(book, chapter, verse, chapter, verse), translation.copy(usesHebrewVersification = false))
            .firstOrNull()

    // MARK: Récits communs

    fun parallelsMatching(passage: Passage) = parallels.filter { it.matches(passage) }

    val parallelsInCurrentChapter: List<Parallel>
        get() = parallels.filter { p ->
            p.bible.any { it.bookCode == position.bookCode && it.touches(position.chapter) }
        }

    // MARK: Noms propres

    private fun foldKeepCase(text: String): String =
        Normalizer.normalize(SearchQuery.normalize(text), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

    /** Clés des noms propres présents dans un texte, dans l'ordre d'apparition (majuscule initiale requise). */
    fun detectNames(text: String): List<String> {
        val lang = currentTranslation?.language ?: "fr"
        val words = foldKeepCase(text).split(Regex("[^\\p{L}]+")).filter { it.firstOrNull()?.isUpperCase() == true }
        val found = mutableListOf<String>()
        for (word in words) {
            for ((key, forms) in names) {
                if (key in found) continue
                val candidates = forms[lang].orEmpty().map { foldKeepCase(it) }
                if (candidates.any { word.startsWith(it) }) found += key
            }
        }
        return found
    }

    fun nameLabel(key: String): String = names[key]?.get("fr")?.firstOrNull() ?: key

    fun nameForms(key: String, translation: Translation): List<String> {
        val lang = if (translation.corpus == Corpus.QURAN) "q" + translation.language else translation.language
        return names[key]?.get(lang).orEmpty()
    }

    // MARK: Recherche

    fun search(input: String, limit: Int = 300): SearchResult {
        val fts = SearchQuery.fts(input) ?: return SearchResult.EMPTY
        return search(fts, translationId, limit)
    }

    fun search(fts: String, inTranslation: String, limit: Int): SearchResult {
        val db = database ?: return SearchResult.EMPTY
        return runCatching {
            SearchResult(db.search(inTranslation, fts, limit), db.searchCount(inTranslation, fts))
        }.getOrDefault(SearchResult.EMPTY)
    }

    // MARK: Interne

    val previousPosition: Position?
        get() {
            if (position.chapter > 1) return Position(position.bookCode, position.chapter - 1)
            val index = books.indexOfFirst { it.code == position.bookCode }
            if (index <= 0) return null
            val previous = books[index - 1]
            return Position(previous.code, previous.chapterCount)
        }

    val nextPosition: Position?
        get() {
            val index = books.indexOfFirst { it.code == position.bookCode }
            if (index < 0) return null
            if (position.chapter < books[index].chapterCount) return Position(position.bookCode, position.chapter + 1)
            if (index + 1 >= books.size) return null
            return Position(books[index + 1].code, 1)
        }

    private fun reloadBooks() {
        books = runCatching { database?.books(translationId) }.getOrNull().orEmpty()
        // Livre absent de cette traduction (ex. Tobie dans la Louis Segond) : retour au début.
        val book = currentBook
        if (book != null) {
            position = position.copy(chapter = position.chapter.coerceIn(1, maxOf(1, book.chapterCount)))
        } else {
            books.firstOrNull()?.let { position = Position(it.code, 1) }
        }
    }

    private fun loadChapter() {
        selectedVerses = emptySet()
        verses = runCatching { database?.verses(translationId, position.bookCode, position.chapter) }
            .getOrNull().orEmpty()
    }
}
