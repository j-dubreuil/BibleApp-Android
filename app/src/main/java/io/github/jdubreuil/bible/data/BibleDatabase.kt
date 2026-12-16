package io.github.jdubreuil.bible.data

import android.content.Context
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.driver.bundled.SQLITE_OPEN_READONLY
import java.io.File
import java.io.IOException

class BibleDatabaseException(message: String) : Exception(message)

/**
 * Accès en lecture seule à bible.sqlite, la même base que l'app iPhone
 * (construite par data-tools/build_bible_db.py dans le dépôt BibleApp).
 *
 * Utilise le SQLite intégré à l'app (androidx.sqlite:sqlite-bundled), qui contient FTS5.
 */
class BibleDatabase private constructor(private val connection: SQLiteConnection) {

    private val lock = Any()

    companion object {
        const val SCHEMA_VERSION = 4

        fun open(context: Context): BibleDatabase {
            val file = DatabaseInstaller.install(context)
            val connection = BundledSQLiteDriver().open(file.path, SQLITE_OPEN_READONLY)
            val database = BibleDatabase(connection)
            val version = database.query("PRAGMA user_version") { it.getLong(0).toInt() }.firstOrNull() ?: 0
            if (version < SCHEMA_VERSION) {
                connection.close()
                throw BibleDatabaseException(
                    "bible.sqlite date d'une version précédente : reconstruisez-la avec build_bible_db.py.",
                )
            }
            return database
        }
    }

    // MARK: Traductions et livres

    fun translations(): List<Translation> = query(
        """
        SELECT id, corpus, name, language, direction, versification, psalms, tradition, license
        FROM translations ORDER BY sort
        """,
    ) { s ->
        Translation(
            id = s.getText(0),
            corpus = Corpus.from(s.getText(1)),
            name = s.getText(2),
            language = s.getText(3),
            isRightToLeft = s.getText(4) == "rtl",
            usesHebrewVersification = s.getText(5) == "hebrew",
            usesGreekPsalms = s.getText(6) == "greek",
            tradition = s.getText(7),
            license = s.getText(8),
        )
    }

    fun books(translationId: String): List<Book> = query(
        """
        SELECT b.code, COALESCE(n.name, f.name, b.code), b.testament, tb.chapter_count
        FROM translation_books tb
        JOIN books b ON b.code = tb.book_code
        JOIN translations t ON t.id = tb.translation_id
        LEFT JOIN book_names n ON n.code = b.code AND n.lang = t.language
        LEFT JOIN book_names f ON f.code = b.code AND f.lang = 'fr'
        WHERE tb.translation_id = ?
        ORDER BY b.ord
        """,
        translationId,
    ) { s -> Book(s.getText(0), s.getText(1), Testament.from(s.getText(2)), s.getLong(3).toInt()) }

    fun bookNames(lang: String): Map<String, String> =
        query("SELECT code, name FROM book_names WHERE lang = ?", lang) { s -> s.getText(0) to s.getText(1) }.toMap()

    fun suraNames(): Map<Int, String> =
        query("SELECT number, name FROM sura_names") { s -> s.getLong(0).toInt() to s.getText(1) }.toMap()

    // MARK: Versets

    fun verses(translationId: String, bookCode: String, chapter: Int): List<Verse> =
        verses(translationId, Passage(bookCode, chapter, 0, chapter, 999))

    fun verses(translationId: String, passage: Passage): List<Verse> = query(
        """
        SELECT id, chapter, verse, text FROM verses
        WHERE translation_id = ? AND book_code = ?
          AND chapter * 1000 + verse BETWEEN ? AND ?
        ORDER BY chapter, verse
        """,
        translationId, passage.bookCode, passage.startKey, passage.endKey,
    ) { s -> Verse(s.getLong(0), s.getLong(1).toInt(), s.getLong(2).toInt(), s.getText(3)) }

    // MARK: Recherche

    /** [ftsQuery] doit venir de [SearchQuery]. */
    fun search(translationId: String, ftsQuery: String, limit: Int): List<SearchHit> = query(
        """
        SELECT v.id, v.book_code, COALESCE(n.name, f.name, v.book_code), v.chapter, v.verse, v.text
        FROM verses_fts
        CROSS JOIN verses v ON v.id = verses_fts.rowid
        JOIN translations t ON t.id = v.translation_id
        LEFT JOIN book_names n ON n.code = v.book_code AND n.lang = t.language
        LEFT JOIN book_names f ON f.code = v.book_code AND f.lang = 'fr'
        WHERE verses_fts MATCH ? AND v.translation_id = ?
        ORDER BY verses_fts.rowid
        LIMIT ?
        """,
        ftsQuery, translationId, limit,
    ) { s ->
        SearchHit(
            s.getLong(0), s.getText(1), s.getText(2),
            s.getLong(3).toInt(), s.getLong(4).toInt(), s.getText(5),
        )
    }

    fun searchCount(translationId: String, ftsQuery: String): Int = query(
        """
        SELECT count(*) FROM verses_fts
        CROSS JOIN verses v ON v.id = verses_fts.rowid
        WHERE verses_fts MATCH ? AND v.translation_id = ?
        """,
        ftsQuery, translationId,
    ) { s -> s.getLong(0).toInt() }.firstOrNull() ?: 0

    // MARK: Récits communs et noms propres

    fun parallels(): List<Parallel> {
        data class Row(val id: String, val kind: ParallelKind, val theme: String, val note: String, val period: String)

        val rows = query("SELECT id, kind, theme_fr, note_fr, period_fr FROM parallels ORDER BY ord") { s ->
            Row(s.getText(0), ParallelKind.from(s.getText(1)), s.getText(2), s.getText(3), s.getText(4))
        }
        val refs = query(
            "SELECT parallel_id, corpus, book_code, c1, v1, c2, v2 FROM parallel_refs ORDER BY parallel_id, corpus, ord",
        ) { s ->
            Triple(
                s.getText(0),
                s.getText(1),
                Passage(
                    s.getText(2), s.getLong(3).toInt(), s.getLong(4).toInt(),
                    s.getLong(5).toInt(), s.getLong(6).toInt(),
                ),
            )
        }.groupBy { it.first }

        return rows.map { row ->
            val own = refs[row.id].orEmpty()
            Parallel(
                id = row.id, kind = row.kind, theme = row.theme, note = row.note, period = row.period,
                bible = own.filter { it.second == "bible" }.map { it.third },
                torah = own.filter { it.second == "torah" }.map { it.third },
                quran = own.filter { it.second == "quran" }.map { it.third },
            )
        }
    }

    /** clé → (langue → formes), ex. "moses" → {"fr": ["Moïse"], "qen": ["Moses"], …} */
    fun names(): Map<String, Map<String, List<String>>> {
        val rows = query("SELECT key, lang, form FROM names") { s -> Triple(s.getText(0), s.getText(1), s.getText(2)) }
        return rows.groupBy { it.first }.mapValues { (_, list) ->
            list.groupBy({ it.second }, { it.third })
        }
    }

    // MARK: Utilitaire

    private fun <T> query(sql: String, vararg args: Any, row: (SQLiteStatement) -> T): List<T> =
        synchronized(lock) {
            val statement = connection.prepare(sql)
            try {
                args.forEachIndexed { index, value ->
                    when (value) {
                        is String -> statement.bindText(index + 1, value)
                        is Int -> statement.bindLong(index + 1, value.toLong())
                        is Long -> statement.bindLong(index + 1, value)
                        else -> throw IllegalArgumentException("Type non géré : ${value::class}")
                    }
                }
                val results = mutableListOf<T>()
                while (statement.step()) {
                    results += row(statement)
                }
                results
            } finally {
                statement.close()
            }
        }
}

/**
 * Copie bible.sqlite des ressources de l'app (assets) vers son stockage interne,
 * au premier lancement et après chaque mise à jour de l'app.
 */
object DatabaseInstaller {
    private const val ASSET = "bible.sqlite"

    fun install(context: Context): File {
        val target = File(context.filesDir, ASSET)
        val prefs = context.getSharedPreferences("bible", Context.MODE_PRIVATE)
        @Suppress("DEPRECATION")
        val stamp = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime

        if (!target.exists() || prefs.getLong("dbStamp", -1L) != stamp) {
            val temporary = File(context.filesDir, "$ASSET.tmp")
            try {
                context.assets.open(ASSET).use { input ->
                    temporary.outputStream().use { output -> input.copyTo(output) }
                }
            } catch (e: IOException) {
                throw BibleDatabaseException(
                    "Le fichier bible.sqlite est absent de l'app (dossier app/src/main/assets).",
                )
            }
            if (target.exists()) target.delete()
            if (!temporary.renameTo(target)) {
                throw BibleDatabaseException("Impossible d'installer bible.sqlite.")
            }
            prefs.edit().putLong("dbStamp", stamp).apply()
        }
        return target
    }
}
