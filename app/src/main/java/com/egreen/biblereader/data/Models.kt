package com.egreen.biblereader.data

enum class Source { FREE, API_BIBLE, ESV }

data class Translation(
    val id: String,
    val abbr: String,
    val name: String,
    val source: Source,
    val remoteId: String = id,
)

data class Book(val id: String, val name: String, val chapters: Int, val order: Int)

data class Verse(
    val number: Int,
    val text: String,
    val heading: String? = null,
    val paragraph: Boolean = false,
)

data class ChapterText(
    val versionId: String,
    val bookId: String,
    val chapter: Int,
    val verses: List<Verse>,
)

data class CrossRef(val book: String, val chapter: Int, val verse: Int, val endVerse: Int?)

data class OriginalWord(
    val text: String,
    val translit: String?,
    val gloss: String?,
    val strongs: String?,
    val language: String,
)

data class VerseRef(val bookId: String, val chapter: Int, val verse: Int) {
    val key: String get() = "$bookId.$chapter.$verse"

    companion object {
        fun parse(k: String): VerseRef? {
            val p = k.split(".")
            if (p.size != 3) return null
            val c = p[1].toIntOrNull() ?: return null
            val v = p[2].toIntOrNull() ?: return null
            return VerseRef(p[0], c, v)
        }
    }
}

/** A saved item (bookmark, highlight or note) with the verse text captured when it was saved. */
data class SavedItem(
    val ref: VerseRef,
    val label: String,
    val text: String,
    val extra: String = "",
)

/** A meaning of an English word from the dictionary. */
data class Definition(val partOfSpeech: String, val text: String)

data class DictEntry(val phonetic: String?, val definitions: List<Definition>)

/** One sense of a Hebrew, Aramaic or Greek word from the STEPBible lexicon. */
data class LexSense(
    val id: String,
    val language: String,
    val lemma: String,
    val transliteration: String?,
    val gloss: String?,
    val definition: String,
)
