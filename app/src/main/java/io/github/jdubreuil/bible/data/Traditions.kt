package io.github.jdubreuil.bible.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Contenu de assets/traditions.json : fiches sur les courants chrétiens et frise chronologique. */
data class TraditionsData(
    val categories: List<TraditionCategory>,
    val traditions: List<Tradition>,
    val timeline: List<TimelineEvent>,
) {
    fun traditionsIn(category: TraditionCategory) = traditions.filter { it.category == category.id }
    fun tradition(id: String) = traditions.firstOrNull { it.id == id }

    companion object {
        /** null si le fichier manque ou est invalide. */
        fun load(context: Context): TraditionsData? = try {
            val json = context.assets.open("traditions.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            parse(JSONObject(json))
        } catch (e: Exception) {
            null
        }

        private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }
        private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

        private fun parse(root: JSONObject): TraditionsData {
            val categories = root.getJSONArray("categories").objects().map {
                TraditionCategory(it.getString("id"), it.getString("title"), it.getString("intro"))
            }
            val traditions = root.getJSONArray("traditions").objects().map { t ->
                val bible = t.getJSONObject("bible")
                val presence = t.getJSONObject("presence")
                val debate = t.optJSONObject("debate")
                Tradition(
                    id = t.getString("id"),
                    category = t.getString("category"),
                    name = t.getString("name"),
                    short = t.getString("short"),
                    origin = t.getString("origin"),
                    organization = t.getString("organization"),
                    bible = TraditionBible(
                        bible.getString("books"),
                        bible.getString("canon"),
                        bible.getJSONArray("translations").strings(),
                    ),
                    practices = t.getJSONArray("practices").strings(),
                    distinctives = t.getJSONArray("distinctives").strings(),
                    debate = debate?.let { TraditionDebate(it.getString("self"), it.getString("others")) },
                    inApp = t.optString("in_app", ""),
                    translationIds = t.optJSONArray("translation_ids")?.strings().orEmpty(),
                    presence = TraditionPresence(
                        presence.getString("figure"),
                        presence.getString("source"),
                        presence.getString("year"),
                    ),
                )
            }
            val timeline = root.getJSONArray("timeline").objects().map { e ->
                TimelineEvent(
                    year = e.getInt("year"),
                    label = e.getString("label"),
                    title = e.getString("title"),
                    detail = e.getString("detail"),
                    kind = e.getString("kind"),
                    traditions = e.getJSONArray("traditions").strings(),
                    corpus = e.optString("corpus").ifEmpty { null },
                )
            }
            return TraditionsData(categories, traditions, timeline)
        }
    }
}

data class TraditionCategory(val id: String, val title: String, val intro: String) {
    val isDebated: Boolean get() = id == "debattus"
}

data class Tradition(
    val id: String,
    val category: String,
    val name: String,
    val short: String,
    val origin: String,
    val organization: String,
    val bible: TraditionBible,
    val practices: List<String>,
    val distinctives: List<String>,
    val debate: TraditionDebate?,
    val inApp: String,
    val translationIds: List<String>,
    val presence: TraditionPresence,
)

data class TraditionBible(val books: String, val canon: String, val translations: List<String>)

/** Pour les groupes dont l'appartenance au christianisme est débattue : les deux points de vue. */
data class TraditionDebate(val selfDescription: String, val others: String)

data class TraditionPresence(val figure: String, val source: String, val year: String)

data class TimelineEvent(
    val year: Int,
    val label: String,
    val title: String,
    val detail: String,
    val kind: String,
    val traditions: List<String>,
    /** « torah » (judaïsme) ou « coran » (islam) ; null pour les événements du christianisme. */
    val corpus: String? = null,
)

/** Filtre de la frise chronologique. */
enum class TimelineFilter(val label: String) {
    ALL("Tout"), CHRISTIANITY("Christianisme"), TORAH("Judaïsme"), QURAN("Islam"),
}

val TimelineEvent.filter: TimelineFilter
    get() = when (corpus) {
        "torah" -> TimelineFilter.TORAH
        "coran" -> TimelineFilter.QURAN
        else -> TimelineFilter.CHRISTIANITY
    }
