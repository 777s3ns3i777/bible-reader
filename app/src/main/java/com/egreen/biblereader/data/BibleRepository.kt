package com.egreen.biblereader.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Loads Bible text.
 *  - Free versions: the Free Use Bible API (bible.helloao.org) — public domain and openly licensed.
 *  - Optional: API.Bible (personal key) and the ESV API (personal key).
 * Every chapter that is opened is saved on the phone, so it works offline afterwards.
 */
class BibleRepository(context: Context) {

    private val dir = File(context.filesDir, "bible").apply { mkdirs() }
    private val gate = Semaphore(6)

    var apiBibleKey: String = ""
    var esvKey: String = ""

    private fun get(url: String, headers: Map<String, String> = emptyMap()): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15000
        conn.readTimeout = 25000
        conn.setRequestProperty("Accept", "application/json")
        conn.setRequestProperty("User-Agent", "BibleReader-EGreen/1.0 (Android)")
        headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun cached(name: String, maxAgeMs: Long, fetch: () -> String): String =
        withContext(Dispatchers.IO) {
            val f = File(dir, name.replace(Regex("[^A-Za-z0-9._-]"), "_"))
            if (f.exists() && System.currentTimeMillis() - f.lastModified() < maxAgeMs) {
                return@withContext f.readText()
            }
            try {
                val body = gate.withPermit { fetch() }
                f.writeText(body)
                body
            } catch (e: Exception) {
                if (f.exists()) f.readText() else throw e
            }
        }

    // ---------------------------------------------------------------- versions

    suspend fun translations(): List<Translation> {
        val list = mutableListOf<Translation>()
        val json = JSONObject(cached("translations.json", 7 * DAY) { get("$BASE/api/available_translations.json") })
        val arr = json.getJSONArray("translations")
        for (i in 0 until arr.length()) {
            val t = arr.getJSONObject(i)
            if (t.optString("language") != "eng") continue
            val id = t.getString("id")
            val short = t.optString("shortName").ifBlank { id }
            val name = t.optString("englishName").ifBlank { t.optString("name").ifBlank { short } }
            list += Translation(id, short, name, Source.FREE)
        }
        val freeAbbrs = list.map { it.abbr.uppercase() }.toMutableSet()

        if (apiBibleKey.isNotBlank()) {
            runCatching {
                val j = JSONObject(
                    cached("apibible_list_${apiBibleKey.hashCode()}.json", DAY) {
                        get("https://rest.api.bible/v1/bibles?language=eng", mapOf("api-key" to apiBibleKey))
                    }
                )
                val a = j.getJSONArray("data")
                for (i in 0 until a.length()) {
                    val b = a.getJSONObject(i)
                    val abbr = b.optString("abbreviationLocal").ifBlank { b.optString("abbreviation") }
                    if (abbr.uppercase() in freeAbbrs) continue
                    freeAbbrs += abbr.uppercase()
                    val name = b.optString("nameLocal").ifBlank { b.optString("name") }
                    list += Translation("ab_" + b.getString("id"), abbr, name, Source.API_BIBLE, b.getString("id"))
                }
            }
        }
        if (esvKey.isNotBlank()) {
            list += Translation("esv", "ESV", "English Standard Version", Source.ESV)
        }
        return list
    }

    // ------------------------------------------------------------------ books

    suspend fun books(t: Translation): List<Book> {
        val candidates = if (t.source == Source.FREE) listOf(t.id, "eng_kjv", "BSB") else listOf("eng_kjv", "BSB")
        var last: Exception? = null
        for (src in candidates) {
            try {
                val j = JSONObject(cached("books_$src.json", 30 * DAY) { get("$BASE/api/$src/books.json") })
                val arr = j.getJSONArray("books")
                val out = mutableListOf<Book>()
                for (i in 0 until arr.length()) {
                    val b = arr.getJSONObject(i)
                    out += Book(
                        id = b.getString("id"),
                        name = b.optString("commonName").ifBlank { b.optString("name") },
                        chapters = b.optInt("numberOfChapters", 1),
                        order = b.optInt("order", i + 1),
                    )
                }
                if (out.isNotEmpty()) return out.sortedBy { it.order }
            } catch (e: Exception) {
                last = e
            }
        }
        throw last ?: IOException("No books")
    }

    // ---------------------------------------------------------------- chapter

    suspend fun chapter(t: Translation, book: Book, ch: Int): ChapterText {
        val verses = when (t.source) {
            Source.FREE -> {
                val json = cached("ch_${t.id}_${book.id}_$ch.json", Long.MAX_VALUE) {
                    get("$BASE/api/${t.id}/${book.id}/$ch.json")
                }
                parseFree(json)
            }
            Source.API_BIBLE -> {
                val json = cached("ch_${t.id}_${book.id}_$ch.json", 30 * DAY) {
                    get(
                        "https://rest.api.bible/v1/bibles/${t.remoteId}/chapters/${book.id}.$ch" +
                            "?content-type=text&include-notes=false&include-titles=false" +
                            "&include-chapter-numbers=false&include-verse-numbers=true&include-verse-spans=false",
                        mapOf("api-key" to apiBibleKey),
                    )
                }
                parseBracketed(JSONObject(json).getJSONObject("data").optString("content"))
            }
            Source.ESV -> {
                val q = URLEncoder.encode("${esvBookName(book)} $ch", "UTF-8")
                val json = cached("ch_esv_${book.id}_$ch.json", 30 * DAY) {
                    get(
                        "https://api.esv.org/v3/passage/text/?q=$q&include-passage-references=false" +
                            "&include-verse-numbers=true&include-first-verse-numbers=true&include-footnotes=false" +
                            "&include-footnote-body=false&include-headings=false&include-short-copyright=false" +
                            "&include-copyright=false&indent-paragraphs=0&indent-poetry=false",
                        mapOf("Authorization" to "Token $esvKey"),
                    )
                }
                val passages = JSONObject(json).optJSONArray("passages")
                parseBracketed(passages?.optString(0) ?: "")
            }
        }
        if (verses.isEmpty()) throw IOException("This chapter isn't available in ${t.abbr}")
        return ChapterText(t.id, book.id, ch, verses)
    }

    private fun esvBookName(b: Book): String = when (b.id) {
        "SNG" -> "Song of Solomon"
        "PSA" -> "Psalm"
        else -> b.name
    }

    private fun parseFree(json: String): List<Verse> {
        val content = JSONObject(json).getJSONObject("chapter").getJSONArray("content")
        val verses = mutableListOf<Verse>()
        var heading: String? = null
        var para = false
        for (i in 0 until content.length()) {
            val item = content.optJSONObject(i) ?: continue
            when (item.optString("type")) {
                "heading", "hebrew_subtitle" -> heading = textOf(item.optJSONArray("content")).ifBlank { null }
                "line_break" -> para = true
                "verse" -> {
                    val txt = textOf(item.optJSONArray("content"))
                    verses += Verse(item.optInt("number"), txt, heading, para)
                    heading = null
                    para = false
                }
            }
        }
        return verses
    }

    private fun textOf(arr: JSONArray?): String {
        if (arr == null) return ""
        val sb = StringBuilder()
        for (i in 0 until arr.length()) {
            when (val x = arr.get(i)) {
                is String -> sb.append(x).append(' ')
                is JSONObject -> when {
                    x.has("text") -> sb.append(x.optString("text")).append(' ')
                    x.has("lineBreak") -> sb.append(' ')
                }
            }
        }
        return tidy(sb.toString())
    }

    private fun tidy(s: String): String = s
        .replace(Regex("\\s+"), " ")
        .replace(Regex(" ([,.;:!?’”)\\]])"), "$1")
        .replace(Regex("([“‘(\\[]) "), "$1")
        .trim()

    private fun parseBracketed(s: String): List<Verse> {
        val ms = Regex("\\[(\\d+)\\]").findAll(s).toList()
        return ms.mapIndexed { i, m ->
            val end = if (i + 1 < ms.size) ms[i + 1].range.first else s.length
            Verse(m.groupValues[1].toInt(), tidy(s.substring(m.range.last + 1, end)))
        }.filter { it.text.isNotBlank() }
    }

    // ------------------------------------------------------- study datasets

    suspend fun crossRefs(bookId: String, ch: Int): Map<Int, List<CrossRef>> {
        val json = cached("xref_${bookId}_$ch.json", Long.MAX_VALUE) {
            get("$BASE/api/d/open-cross-ref/$bookId/$ch.json")
        }
        val content = JSONObject(json).getJSONObject("chapter").getJSONArray("content")
        val out = mutableMapOf<Int, List<CrossRef>>()
        for (i in 0 until content.length()) {
            val v = content.getJSONObject(i)
            val refs = v.optJSONArray("references") ?: continue
            val list = mutableListOf<CrossRef>()
            for (k in 0 until minOf(refs.length(), 15)) {
                val r = refs.getJSONObject(k)
                list += CrossRef(
                    r.getString("book"), r.getInt("chapter"), r.getInt("verse"),
                    if (r.has("endVerse")) r.optInt("endVerse") else null,
                )
            }
            out[v.getInt("verse")] = list
        }
        return out
    }

    /**
     * For the King James Version: which English words in each verse go with which
     * Strong's numbers (verse -> list of (word, strongs numbers)).
     */
    suspend fun kjvWordLinks(bookId: String, ch: Int): Map<Int, List<Pair<String, List<String>>>> {
        val chapterJson = cached("ch_eng_kjv_${bookId}_$ch.json", Long.MAX_VALUE) { get("$BASE/api/eng_kjv/$bookId/$ch.json") }
        val wordsJson = cached("kjvwords_${bookId}_$ch.json", Long.MAX_VALUE) { get("$BASE/api/eng_kjv/$bookId/$ch.words.json") }
        val content = JSONObject(chapterJson).getJSONObject("chapter").getJSONArray("content")
        val verseItems = mutableMapOf<Int, JSONArray>()
        for (i in 0 until content.length()) {
            val item = content.optJSONObject(i) ?: continue
            if (item.optString("type") == "verse") verseItems[item.optInt("number")] = item.optJSONArray("content") ?: JSONArray()
        }
        val verses = JSONObject(wordsJson).optJSONObject("verses") ?: return emptyMap()
        val out = mutableMapOf<Int, List<Pair<String, List<String>>>>()
        verses.keys().forEach { key ->
            val n = key.toIntOrNull() ?: return@forEach
            val items = verseItems[n] ?: return@forEach
            val arr = verses.optJSONArray(key) ?: return@forEach
            val list = mutableListOf<Pair<String, List<String>>>()
            for (i in 0 until arr.length()) {
                val w = arr.getJSONObject(i)
                val st = w.optJSONArray("strongs") ?: continue
                val ci = w.optInt("contentIndex", -1)
                val text = when (val c = items.opt(ci)) {
                    is String -> c
                    is JSONObject -> c.optString("text")
                    else -> null
                } ?: continue
                val start = w.optInt("start")
                val end = w.optInt("end")
                if (start < 0 || end > text.length || start >= end) continue
                list += text.substring(start, end) to (0 until st.length()).map { st.getString(it) }
            }
            out[n] = list
        }
        return out
    }

    suspend fun lexicon(strongs: String): List<LexSense> {
        val id = normalizeStrongs(strongs) ?: return emptyList()
        val json = cached("lex_$id.json", Long.MAX_VALUE) { get("$BASE/api/d/stepbible-lexicon/lexicon/$id.json") }
        val senses = JSONObject(json).getJSONObject("entry").optJSONArray("senses") ?: return emptyList()
        return (0 until senses.length()).map { i ->
            val s = senses.getJSONObject(i)
            LexSense(
                id = s.optString("id"),
                language = s.optString("language"),
                lemma = s.optString("lemma"),
                transliteration = s.optString("transliteration").takeIf { it.isNotBlank() && it != "null" },
                gloss = s.optString("gloss").takeIf { it.isNotBlank() && it != "null" },
                definition = s.optString("definition"),
            )
        }
    }

    /** English dictionary (Wiktionary data via dictionaryapi.dev). Returns null if there's no entry. */
    suspend fun define(word: String): DictEntry? {
        val w = word.lowercase()
        val json = try {
            cached("dict_$w.json", 90 * DAY) { get("https://api.dictionaryapi.dev/api/v2/entries/en/" + URLEncoder.encode(w, "UTF-8")) }
        } catch (e: IOException) {
            if (e.message?.contains("404") == true) return null else throw e
        }
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return null
        var phonetic: String? = null
        val defs = mutableListOf<Definition>()
        for (i in 0 until arr.length()) {
            val e = arr.getJSONObject(i)
            if (phonetic == null) phonetic = e.optString("phonetic").takeIf { it.isNotBlank() }
            val meanings = e.optJSONArray("meanings") ?: continue
            for (m in 0 until meanings.length()) {
                val mo = meanings.getJSONObject(m)
                val pos = mo.optString("partOfSpeech")
                val ds = mo.optJSONArray("definitions") ?: continue
                for (d in 0 until minOf(ds.length(), 3)) {
                    defs += Definition(pos, ds.getJSONObject(d).optString("definition"))
                }
            }
        }
        return DictEntry(phonetic, defs.take(6))
    }

    suspend fun originalWords(bookId: String, ch: Int): Map<Int, List<OriginalWord>> {
        val json = cached("words_${bookId}_$ch.json", Long.MAX_VALUE) {
            get("$BASE/api/d/bsb-interlinear/$bookId/$ch.json")
        }
        val content = JSONObject(json).getJSONObject("chapter").getJSONArray("content")
        val out = mutableMapOf<Int, List<OriginalWord>>()
        for (i in 0 until content.length()) {
            val v = content.getJSONObject(i)
            val words = v.optJSONArray("words") ?: continue
            val list = mutableListOf<OriginalWord>()
            for (k in 0 until words.length()) {
                val w = words.getJSONObject(k)
                list += OriginalWord(
                    text = w.optString("text"),
                    translit = w.optString("transliteration").takeIf { it.isNotBlank() && it != "null" },
                    gloss = w.optString("gloss").takeIf { it.isNotBlank() && it != "null" },
                    strongs = w.optString("strongs").takeIf { it.isNotBlank() && it != "null" },
                    language = w.optString("language"),
                )
            }
            out[v.getInt("verse")] = list
        }
        return out
    }

    companion object {
        /** "H157" or "H1961a" -> "H0157" / "H1961". */
        fun normalizeStrongs(s: String): String? {
            val m = Regex("^([HG])0*(\\d+)").find(s.trim().uppercase()) ?: return null
            return m.groupValues[1] + m.groupValues[2].padStart(4, '0')
        }

        const val BASE = "https://bible.helloao.org"
        const val DAY = 24L * 60 * 60 * 1000
    }
}
