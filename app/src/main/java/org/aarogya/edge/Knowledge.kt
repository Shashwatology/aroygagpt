package org.aarogya.edge

import android.content.Context
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.Normalizer
import java.util.Locale

enum class Lang(val tag: String, val label: String) {
    EN("en", "English"), HI("hi", "हिन्दी"), MR("mr", "मराठी");
    fun t(en: String, hi: String, mr: String) = when (this) { EN -> en; HI -> hi; MR -> mr }
}

data class Topic(
    val id: String,
    val url: String,
    val aliases: List<String>,
    val copies: Map<Lang, Pair<String, String>>,
    val terminology: String = "",
    val careSeeking: String = "",
    val relatedIds: List<String> = emptyList(),
    val reviewStatus: String = "unreviewed_curated_reference",
    val license: String = "MedlinePlus public reference (adapted offline summary)",
) {
    fun title(lang: Lang) = copies.getValue(lang).first
    fun body(lang: Lang) = copies.getValue(lang).second
}

fun words(text: String) = Regex("[\\p{L}\\p{M}\\p{N}]+").findAll(
    Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFC)
).map { it.value }.take(120).toList()

class TopicRanker(private val weights: JSONObject) {
    fun scores(query: String): Map<String, Double> {
        val grams = words(query).flatMap { ("^" + it + "$").windowed(3) }.toSortedSet()
        val scores = mutableMapOf<String, Double>()
        for (term in grams) {
            val row = weights.optJSONObject(term) ?: continue
            for (topic in row.keys()) scores[topic] = scores.getOrDefault(topic, 0.0) + row.getDouble(topic)
        }
        return scores
    }
}

object TopicParser {
    fun parseTopics(jsonText: String): List<Topic> {
        val rows = JSONArray(jsonText)
        return List(rows.length()) { i ->
            val item = rows.getJSONObject(i)
            val aliases = item.getJSONArray("aliases")
            val relArr = item.optJSONArray("related")
            val related = if (relArr == null) emptyList() else List(relArr.length(), relArr::getString)
            Topic(
                id = item.getString("id"),
                url = item.getString("url"),
                aliases = List(aliases.length(), aliases::getString),
                copies = Lang.entries.associateWith { lang ->
                    val copy = item.getJSONArray(lang.tag)
                    copy.getString(0) to copy.getString(1)
                },
                terminology = item.optString("terminology", ""),
                careSeeking = item.optString("care_seeking", ""),
                relatedIds = related,
                reviewStatus = item.optString("review_status", "unreviewed_curated_reference"),
                license = item.optString("license", "MedlinePlus public reference (adapted offline summary)"),
            )
        }
    }

    fun deduplicate(items: List<Topic>): List<Topic> {
        val seenIds = mutableSetOf<String>()
        val seenUrls = mutableSetOf<String>()
        return items.filter { topic ->
            seenIds.add(topic.id) && seenUrls.add(topic.url.trimEnd('/'))
        }
    }
}

class Knowledge(private val context: Context) : AutoCloseable {
    private fun asset(name: String) = context.assets.open(name).bufferedReader().use { it.readText() }
    val topics: List<Topic> = run {
        val bundled = TopicParser.parseTopics(asset("topics.json"))
        val externalPack = File(context.noBackupFilesDir, "knowledge-pack.json")
        val extra = if (externalPack.isFile) runCatching { TopicParser.parseTopics(externalPack.readText()) }.getOrDefault(emptyList()) else emptyList()
        TopicParser.deduplicate(bundled + extra)
    }
    private val ranker = TopicRanker(JSONObject(asset("ranker.json")))
    private val db = BundledSQLiteDriver().open(":memory:")

    init {
        db.prepare("CREATE VIRTUAL TABLE search USING fts5(id UNINDEXED, terms, tokenize=\"unicode61 remove_diacritics 0 categories 'L* M* N*'\")").use { it.step() }
        for (topic in topics) {
            db.prepare("INSERT INTO search VALUES (?,?)").use {
                it.bindText(1, topic.id)
                it.bindText(2, topic.aliases.joinToString(" "))
                it.step()
            }
        }
    }

    fun retrieve(query: String): List<Topic> {
        val tokens = words(query).distinct().filter { it.length > 1 }.take(40)
        if (tokens.isEmpty()) return emptyList()
        val exact = (" " + words(query).joinToString(" ") + " ")
        val bm25Rank = mutableMapOf<Topic, Int>()
        var idx = 0
        db.prepare("SELECT id FROM search WHERE search MATCH ? ORDER BY bm25(search)").use { statement ->
            statement.bindText(1, tokens.joinToString(" OR ") { "\"$it\"" })
            while (statement.step()) {
                val id = statement.getText(0)
                val topic = topics.first { it.id == id }
                if (topic.aliases.any { exact.contains(" " + words(it).joinToString(" ") + " ") }) {
                    bm25Rank.putIfAbsent(topic, idx++)
                }
            }
        }
        val scores = ranker.scores(query)
        // Reciprocal Rank Fusion between SQLite FTS5 BM25 order and softmax-normalized ranker probability
        val rawLogits = scores.values
        val maxLogit = rawLogits.maxOrNull() ?: 0.0
        val expSum = rawLogits.sumOf { kotlin.math.exp(it - maxLogit) }.coerceAtLeast(1e-9)
        return bm25Rank.keys
            .distinctBy { it.url.trimEnd('/') }
            .sortedByDescending { t ->
                val rrf = 1.0 / ((bm25Rank[t] ?: 50) + 1.0)
                val rankProb = scores[t.id]?.let { kotlin.math.exp(it - maxLogit) / expSum } ?: 0.0
                rrf + rankProb
            }
            .take(3)
    }

    override fun close() = db.close()
}
