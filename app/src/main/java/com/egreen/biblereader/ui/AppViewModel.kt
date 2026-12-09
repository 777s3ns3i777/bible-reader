package com.egreen.biblereader.ui

import android.app.Application
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.egreen.biblereader.data.BibleRepository
import com.egreen.biblereader.data.Book
import com.egreen.biblereader.data.ChapterText
import com.egreen.biblereader.data.CrossRef
import com.egreen.biblereader.data.DictEntry
import com.egreen.biblereader.data.Glossary
import com.egreen.biblereader.data.LexSense
import com.egreen.biblereader.data.OriginalWord
import com.egreen.biblereader.data.Prefs
import com.egreen.biblereader.data.SavedItem
import com.egreen.biblereader.data.Source
import com.egreen.biblereader.data.Translation
import com.egreen.biblereader.data.VerseRef
import com.egreen.biblereader.voice.AiSpeaker
import com.egreen.biblereader.voice.AiVoice
import com.egreen.biblereader.voice.PACKS
import com.egreen.biblereader.voice.PackManager
import com.egreen.biblereader.voice.VOICES
import com.egreen.biblereader.voice.VoicePack
import com.egreen.biblereader.voice.voiceById
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Calendar

enum class Tab { READ, DAILY, SAVED, SETTINGS }
enum class Sub { NONE, VOICE, VERSIONS, BOOKS }
enum class PanelTab(val label: String) { WORD("Word"), COMPARE("Compare"), XREF("Cross-refs"), WORDS("Original words"), NOTE("My note") }

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = Prefs(app)
    private val repo = BibleRepository(app)
    private val packManager = PackManager(app)
    private val speaker = AiSpeaker(app, packManager)

    // ------------------------------------------------------------ settings
    var themeId by mutableStateOf(prefs.str("theme", "manuscript"))
        private set
    var crossId by mutableStateOf(prefs.str("cross", "latin"))
        private set
    var dropCaps by mutableStateOf(prefs.bool("dropCaps", true))
        private set
    var pageBorder by mutableStateOf(prefs.bool("pageBorder", true))
        private set
    var symbolDividers by mutableStateOf(prefs.bool("symbolDividers", true))
        private set
    var fontScale by mutableStateOf(prefs.float("fontScale", 1f))
        private set
    var secondScreenAuto by mutableStateOf(prefs.bool("secondScreenAuto", true))
        private set
    var voiceName by mutableStateOf(prefs.str("aiVoice", "kokoro_3"))
        private set
    var rate by mutableStateOf(prefs.float("rate", 1f))
        private set
    var pitch by mutableStateOf(prefs.float("pitch", 1f))
        private set
    var followAlong by mutableStateOf(prefs.bool("followAlong", true))
        private set
    var autoContinue by mutableStateOf(prefs.bool("autoContinue", true))
        private set
    var apiBibleKey by mutableStateOf(prefs.str("apiBibleKey", ""))
        private set
    var esvKey by mutableStateOf(prefs.str("esvKey", ""))
        private set

    fun setTheme(v: String) { themeId = v; prefs.putStr("theme", v) }

    // Custom theme ("theme engine")
    var customBase by mutableStateOf(prefs.str("customBase", "oled"))
        private set
    var customAccent by mutableStateOf(prefs.int("customAccent", 0xFFD2A64F.toInt()))
        private set
    var customGold by mutableStateOf(prefs.int("customGold", 0xFFB8323F.toInt()))
        private set
    fun updateCustomBase(v: String) { customBase = v; prefs.putStr("customBase", v); setTheme("custom") }
    fun updateCustomAccent(v: Int) { customAccent = v; prefs.putInt("customAccent", v); setTheme("custom") }
    fun updateCustomGold(v: Int) { customGold = v; prefs.putInt("customGold", v); setTheme("custom") }

    /** The colours in use now, including a custom theme. */
    val pal: Pal
        get() = if (themeId == "custom") customPalette(customBase, customAccent, customGold) else palette(themeId)
    fun setCross(v: String) { crossId = v; prefs.putStr("cross", v) }
    fun updateDropCaps(v: Boolean) { dropCaps = v; prefs.putBool("dropCaps", v) }
    fun updatePageBorder(v: Boolean) { pageBorder = v; prefs.putBool("pageBorder", v) }
    fun updateSymbolDividers(v: Boolean) { symbolDividers = v; prefs.putBool("symbolDividers", v) }
    fun updateFontScale(v: Float) { fontScale = v; prefs.putFloat("fontScale", v) }
    fun updateSecondScreenAuto(v: Boolean) { secondScreenAuto = v; prefs.putBool("secondScreenAuto", v) }
    fun updateFollowAlong(v: Boolean) { followAlong = v; prefs.putBool("followAlong", v) }
    fun updateAutoContinue(v: Boolean) { autoContinue = v; prefs.putBool("autoContinue", v) }
    fun updateRate(v: Float) { rate = v; prefs.putFloat("rate", v); speaker.speed = v }
    fun updatePitch(v: Float) { pitch = v; prefs.putFloat("pitch", v); speaker.pitch = v }
    fun chooseVoice(name: String) { voiceName = name; prefs.putStr("aiVoice", name); speaker.voiceId = name; speaker.warmUp() }

    fun saveKeys(api: String, esv: String) {
        apiBibleKey = api.trim(); esvKey = esv.trim()
        prefs.putStr("apiBibleKey", apiBibleKey); prefs.putStr("esvKey", esvKey)
        repo.apiBibleKey = apiBibleKey; repo.esvKey = esvKey
        loadVersions()
    }

    // ---------------------------------------------------------- navigation
    var tab by mutableStateOf(Tab.READ)
    var sub by mutableStateOf(Sub.NONE)
    var panelOpen by mutableStateOf(false)
    var panelTab by mutableStateOf(PanelTab.COMPARE)
    var secondScreenActive by mutableStateOf(false)
    val useSecondScreen: Boolean get() = secondScreenActive && secondScreenAuto

    // ---------------------------------------------------------------- text
    var translations by mutableStateOf<List<Translation>>(emptyList())
        private set
    var versionId by mutableStateOf(prefs.str("version", "eng_kjv"))
        private set
    var compareIds by mutableStateOf(prefs.str("compare", "").split(",").filter { it.isNotBlank() })
        private set
    var books by mutableStateOf<List<Book>>(emptyList())
        private set
    var bookId by mutableStateOf(prefs.str("book", "JHN"))
        private set
    var chapterNum by mutableStateOf(prefs.int("chapter", 3))
        private set
    var chapter by mutableStateOf<ChapterText?>(null)
        private set
    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var selected by mutableStateOf<Int?>(null)
        private set
    var scrollTarget by mutableStateOf<Int?>(null)

    val compareTexts = mutableStateMapOf<String, String>()
    var xrefs by mutableStateOf<Map<Int, List<CrossRef>>>(emptyMap())
        private set
    var words by mutableStateOf<Map<Int, List<OriginalWord>>>(emptyMap())
        private set
    var studyLoading by mutableStateOf(false)
        private set
    var studyError by mutableStateOf<String?>(null)
        private set
    private var studyKey = ""

    val current: Translation? get() = translations.firstOrNull { it.id == versionId }
    val book: Book? get() = books.firstOrNull { it.id == bookId }
    fun translation(id: String) = translations.firstOrNull { it.id == id }
    fun bookName(id: String) = books.firstOrNull { it.id == id }?.name ?: id

    // ----------------------------------------------------------- saved
    var bookmarks by mutableStateOf(loadSaved("bookmarks"))
        private set
    var highlights by mutableStateOf(loadSaved("highlights"))
        private set
    var notes by mutableStateOf(loadSaved("notes"))
        private set

    // ----------------------------------------------------------- audio
    var playing by mutableStateOf(false)
        private set
    var readingVerse by mutableStateOf<Int?>(null)
        private set
    /** Install state of each voice pack: null = not installed, 0..1 = downloading, -1 = unpacking, 2 = installed. */
    val packState = mutableStateMapOf<String, Float>()
    val packError = mutableStateMapOf<String, String>()
    var preparing by mutableStateOf(false)
        private set
    var audioMessage by mutableStateOf<String?>(null)
    var sleepMinutes by mutableStateOf(0)
        private set
    private var sleepJob: Job? = null
    private var queueLastId = ""
    private var queueMode = "chapter"

    // ----------------------------------------------------------- daily
    var dailyText by mutableStateOf<String?>(null)
        private set
    val dailyRef: VerseRef
        get() {
            val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
            return DAILY[day % DAILY.size]
        }

    private var chapterJob: Job? = null

    init {
        repo.apiBibleKey = apiBibleKey
        repo.esvKey = esvKey
        speaker.voiceId = voiceName
        speaker.speed = rate
        speaker.pitch = pitch
        speaker.onStart = { id -> onUtteranceStart(id) }
        speaker.onDone = { id -> onUtteranceDone(id) }
        speaker.onPreparing = { b -> preparing = b }
        speaker.onError = { msg -> playing = false; audioMessage = msg }
        PACKS.forEach { if (packManager.isInstalled(it)) packState[it.id] = 2f }
        currentVoice?.let { v ->
            speaker.voiceId = v.id
            speaker.warmUp()
        }
        loadVersions()
    }

    // ============================================================ loading

    fun loadVersions() {
        loading = true
        error = null
        viewModelScope.launch {
            try {
                val list = repo.translations()
                if (list.isEmpty()) throw IllegalStateException("No versions found")
                translations = list
                if (list.none { it.id == versionId }) {
                    versionId = (list.firstOrNull { it.id == "eng_kjv" } ?: list.firstOrNull { it.id == "BSB" } ?: list.first()).id
                }
                compareIds = if (compareIds.isEmpty()) defaultCompare(list) else compareIds.filter { id -> list.any { it.id == id } }
                if (compareIds.isEmpty()) compareIds = defaultCompare(list)
                prefs.putStr("compare", compareIds.joinToString(","))
                loadBooks()
            } catch (e: Exception) {
                loading = false
                error = "Couldn't load the Bible versions. Check your internet connection, then tap Try again."
            }
        }
    }

    private fun defaultCompare(list: List<Translation>): List<String> {
        val wanted = listOf("KJV", "BSB", "WEB", "ASV", "YLT", "BBE", "LSV", "DRA", "NET", "DBY")
        val out = mutableListOf<String>()
        for (abbr in wanted) {
            list.firstOrNull { it.abbr.equals(abbr, true) && it.id !in out }?.let { out += it.id }
        }
        for (t in list) {
            if (out.size >= 6) break
            if (t.id !in out) out += t.id
        }
        return out.take(8)
    }

    private suspend fun loadBooks() {
        val t = current ?: return
        try {
            books = repo.books(t)
            if (books.none { it.id == bookId }) {
                bookId = books.firstOrNull { it.id == "JHN" }?.id ?: books.first().id
                chapterNum = 1
            }
            val b = book
            if (b != null && chapterNum > b.chapters) chapterNum = 1
            loadChapter(selected)
        } catch (e: Exception) {
            loading = false
            error = "Couldn't load the list of books. Check your internet connection."
        }
    }

    fun retry() {
        if (translations.isEmpty() || books.isEmpty()) loadVersions() else loadChapter(selected)
    }

    fun loadChapter(select: Int? = null, thenPlay: Boolean = false) {
        val t = current ?: return
        val b = book ?: return
        val num = chapterNum
        chapterJob?.cancel()
        loading = true
        error = null
        chapterJob = viewModelScope.launch {
            try {
                val c = repo.chapter(t, b, num)
                chapter = c
                selected = select
                scrollTarget = select ?: c.verses.firstOrNull()?.number
                prefs.putStr("book", b.id)
                prefs.putInt("chapter", num)
                prefs.putStr("version", t.id)
                loading = false
                if (select != null) refreshPanel()
                if (thenPlay) playFrom(c.verses.firstOrNull()?.number ?: 1)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                chapter = null
                loading = false
                error = e.message?.takeIf { it.startsWith("This chapter") }
                    ?: "Couldn't load ${b.name} $num in ${t.abbr}. Check your internet connection."
            }
        }
    }

    fun openChapter(newBook: String, ch: Int, verse: Int? = null) {
        if (playing) stopAudio()
        readingVerse = null
        bookId = newBook
        chapterNum = ch
        loadChapter(verse)
    }

    fun nextChapter(thenPlay: Boolean = false) {
        val b = book ?: return
        if (!thenPlay && playing) stopAudio()
        readingVerse = null
        if (chapterNum < b.chapters) {
            chapterNum += 1
        } else {
            val i = books.indexOf(b)
            if (i < 0 || i + 1 >= books.size) return
            bookId = books[i + 1].id
            chapterNum = 1
        }
        loadChapter(null, thenPlay)
    }

    fun prevChapter() {
        val b = book ?: return
        if (playing) stopAudio()
        readingVerse = null
        if (chapterNum > 1) {
            chapterNum -= 1
        } else {
            val i = books.indexOf(b)
            if (i <= 0) return
            bookId = books[i - 1].id
            chapterNum = books[i - 1].chapters
        }
        loadChapter(null)
    }

    fun setVersion(id: String) {
        if (id == versionId) return
        versionId = id
        prefs.putStr("version", id)
        if (playing) stopAudio()
        viewModelScope.launch {
            loading = true
            loadBooks()
        }
    }

    fun toggleCompare(id: String) {
        compareIds = if (id in compareIds) compareIds - id else compareIds + id
        prefs.putStr("compare", compareIds.joinToString(","))
        if (selected != null) refreshPanel()
    }

    fun moveCompare(id: String, up: Boolean) {
        val i = compareIds.indexOf(id)
        val j = if (up) i - 1 else i + 1
        if (i < 0 || j < 0 || j >= compareIds.size) return
        val m = compareIds.toMutableList()
        m[i] = m[j].also { m[j] = m[i] }
        compareIds = m
        prefs.putStr("compare", compareIds.joinToString(","))
    }

    // ========================================================= selection

    fun tapVerse(n: Int) {
        selected = if (selected == n) null else n
        if (selected != null) {
            refreshPanel()
            if (!playing && hasAnyVoice) speaker.prefetch(verseText(n))
        }
    }

    fun clearSelection() { selected = null; panelOpen = false }

    fun moveSelection(delta: Int) {
        val c = chapter ?: return
        val nums = c.verses.map { it.number }.distinct()
        if (nums.isEmpty()) return
        val cur = selected ?: readingVerse
        val idx = if (cur == null) (if (delta > 0) 0 else nums.size - 1) else (nums.indexOf(cur) + delta)
        when {
            idx < 0 -> { prevChapter(); return }
            idx >= nums.size -> { nextChapter(); return }
        }
        selected = nums[idx]
        scrollTarget = nums[idx]
        refreshPanel()
    }

    fun openPanel(t: PanelTab = PanelTab.COMPARE) {
        panelTab = t
        if (!useSecondScreen) panelOpen = true
        refreshPanel()
    }

    fun verseText(n: Int): String = chapter?.verses?.filter { it.number == n }?.joinToString(" ") { it.text } ?: ""

    fun refLabel(n: Int, withVersion: Boolean = true): String =
        "${bookName(bookId)} $chapterNum:$n" + if (withVersion) " (${current?.abbr ?: ""})" else ""

    private fun refreshPanel() {
        val sel = selected ?: return
        val b = book ?: return
        val num = chapterNum
        val token = "$bookId.$num.$sel"
        compareTexts.clear()
        for (id in compareIds) {
            val t = translation(id) ?: continue
            viewModelScope.launch {
                val text = try {
                    val c = if (id == versionId && chapter?.bookId == b.id && chapter?.chapter == num) chapter!! else repo.chapter(t, b, num)
                    c.verses.filter { it.number == sel }.joinToString(" ") { it.text }.ifBlank { "This verse isn't in ${t.abbr}." }
                } catch (e: Exception) {
                    "Couldn't load ${t.abbr} right now."
                }
                if ("$bookId.$chapterNum.${selected}" == token) compareTexts[id] = text
            }
        }
        val sk = "$bookId.$num"
        if (sk != studyKey) {
            studyKey = sk
            xrefs = emptyMap()
            words = emptyMap()
            studyError = null
            studyLoading = true
            viewModelScope.launch {
                try {
                    val x = repo.crossRefs(b.id, num)
                    if (studyKey == sk) xrefs = x
                } catch (e: Exception) {
                    if (studyKey == sk) studyError = "Couldn't load study notes. Check your internet connection."
                }
                try {
                    val w = repo.originalWords(b.id, num)
                    if (studyKey == sk) words = w
                } catch (e: Exception) {
                    if (studyKey == sk) studyError = "Couldn't load study notes. Check your internet connection."
                }
                if (studyKey == sk) studyLoading = false
            }
        }
    }

    // ======================================================= word lookup

    var wordOpen by mutableStateOf(false)
    var lookupWord by mutableStateOf<String?>(null)
        private set
    var lookupVerse by mutableStateOf(0)
        private set
    var lookupDict by mutableStateOf<DictEntry?>(null)
        private set
    var lookupDictLoading by mutableStateOf(false)
        private set
    var lookupDictFailed by mutableStateOf(false)
        private set
    var lookupMatches by mutableStateOf<List<OriginalWord>?>(null)
        private set
    var lookupAll by mutableStateOf<List<OriginalWord>>(emptyList())
        private set
    val lexicon = mutableStateMapOf<String, List<LexSense>>()
    private var lookupJob: Job? = null

    val lookupGlossary: String? get() = lookupWord?.let { Glossary.lookup(it) }

    /** Opens the word card for a word pressed in the reader. */
    private var wordRange: IntRange? = null
    private var wordRangeKey = ""

    /** Where the pressed word sits in a verse's text, while its card is showing. */
    fun wordRangeFor(verse: Int): IntRange? {
        val showing = wordOpen || (useSecondScreen && panelTab == PanelTab.WORD)
        return if (showing && wordRangeKey == "$bookId.$chapterNum.$verse") wordRange else null
    }

    var wordHighlightColor by mutableStateOf(prefs.int("wordHl", 0xFFFFD54F.toInt()))
        private set
    fun updateWordHighlightColor(v: Int) { wordHighlightColor = v; prefs.putInt("wordHl", v) }
    val wordHighlight: androidx.compose.ui.graphics.Color
        get() = androidx.compose.ui.graphics.Color(wordHighlightColor).copy(alpha = 0.6f)

    fun openWord(raw: String, verse: Int, range: IntRange? = null) {
        wordRange = range
        wordRangeKey = "$bookId.$chapterNum.$verse"
        val word = raw.trim { !it.isLetter() }.replace("’", "'").removeSuffix("'s")
        if (word.isBlank()) return
        val b = book ?: return
        val num = chapterNum
        lookupJob?.cancel()
        lookupWord = word
        lookupVerse = verse
        lookupDict = null
        lookupDictFailed = false
        lookupDictLoading = true
        lookupMatches = null
        lookupAll = emptyList()
        if (useSecondScreen) panelTab = PanelTab.WORD else wordOpen = true
        lookupJob = viewModelScope.launch {
            launch {
                try {
                    lookupDict = repo.define(word)
                } catch (e: Exception) {
                    lookupDictFailed = true
                }
                lookupDictLoading = false
            }
            val all = try {
                repo.originalWords(b.id, num)[verse] ?: emptyList()
            } catch (e: Exception) {
                emptyList()
            }
            lookupAll = all
            val key = word.lowercase()
            // 1) The King James text is linked word-by-word to the original.
            val strongs = try {
                repo.kjvWordLinks(b.id, num)[verse].orEmpty()
                    .filter { it.first.trim { c -> !c.isLetter() }.lowercase() == key }
                    .flatMap { it.second }
                    .mapNotNull { BibleRepository.normalizeStrongs(it) }
                    .toSet()
            } catch (e: Exception) {
                emptySet()
            }
            var matches = all.filter { w -> w.strongs?.let { BibleRepository.normalizeStrongs(it) }?.let { it in strongs } == true }
            // 2) Otherwise match the English meaning given in the interlinear.
            if (matches.isEmpty()) {
                val stems = stemsOf(key)
                matches = all.filter { w ->
                    val g = w.gloss?.lowercase()?.split(Regex("[^a-z']+")).orEmpty()
                    g.any { gw -> gw in stems || stemsOf(gw).any { it in stems } }
                }
            }
            lookupMatches = matches.distinctBy { it.strongs ?: it.text }
            for (w in lookupMatches.orEmpty()) loadLexicon(w)
        }
    }

    fun loadLexicon(w: OriginalWord) {
        val st = w.strongs?.let { BibleRepository.normalizeStrongs(it) } ?: return
        if (lexicon.containsKey(st)) return
        lexicon[st] = emptyList()
        viewModelScope.launch {
            lexicon[st] = try { repo.lexicon(st) } catch (e: Exception) { emptyList() }
        }
    }

    fun lexFor(w: OriginalWord): LexSense? =
        w.strongs?.let { BibleRepository.normalizeStrongs(it) }?.let { lexicon[it] }?.firstOrNull()

    private fun stemsOf(w: String): Set<String> {
        val out = mutableSetOf(w)
        for (suf in listOf("eth", "est", "ed", "ing", "es", "s", "th")) {
            if (w.length > suf.length + 2 && w.endsWith(suf)) out += w.dropLast(suf.length)
        }
        return out
    }

    /** Says an English word with the AI voice. */
    fun speakWord(text: String) {
        if (playing) stopAudio()
        if (!ensureVoice()) return
        queueMode = "single"
        queueLastId = "word"
        speaker.speakQueue(listOf("word" to text))
    }

    /** Says an original-language word using its transliteration (an approximation). */
    fun speakOriginal(w: OriginalWord) {
        val translit = lexFor(w)?.transliteration ?: w.translit ?: return
        speakWord(sayable(translit))
    }

    private fun sayable(t: String): String {
        val plain = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        return plain
            .replace(Regex("[ʼʾʿʽ'’`]"), "")
            .replace(Regex("[·.]"), "")
            .replace("ə", "e")
            .replace(Regex("[^A-Za-z -]"), "")
            .trim()
    }

    fun goTo(ref: VerseRef) {
        tab = Tab.READ
        sub = Sub.NONE
        panelOpen = false
        openChapter(ref.bookId, ref.chapter, ref.verse)
    }

    // ============================================================= saved

    private fun loadSaved(key: String): Map<String, SavedItem> {
        val o = prefs.json(key)
        val out = linkedMapOf<String, SavedItem>()
        o.keys().forEach { k ->
            val ref = VerseRef.parse(k) ?: return@forEach
            val v = o.optJSONObject(k) ?: return@forEach
            out[k] = SavedItem(ref, v.optString("l"), v.optString("t"), v.optString("x"))
        }
        return out
    }

    private fun storeSaved(key: String, map: Map<String, SavedItem>) {
        val o = JSONObject()
        map.forEach { (k, v) -> o.put(k, JSONObject().put("l", v.label).put("t", v.text).put("x", v.extra)) }
        prefs.putJson(key, o)
    }

    private fun selectedItem(extra: String = ""): SavedItem? {
        val n = selected ?: return null
        return SavedItem(VerseRef(bookId, chapterNum, n), refLabel(n), verseText(n), extra)
    }

    fun toggleBookmark() {
        val item = selectedItem() ?: return
        val k = item.ref.key
        bookmarks = if (k in bookmarks) bookmarks - k else bookmarks + (k to item)
        storeSaved("bookmarks", bookmarks)
    }

    fun setHighlight(color: Int?) {
        val item = selectedItem(color?.toString() ?: "") ?: return
        val k = item.ref.key
        highlights = if (color == null) highlights - k else highlights + (k to item)
        storeSaved("highlights", highlights)
    }

    fun noteFor(ref: VerseRef): String = notes[ref.key]?.extra ?: ""

    fun setNote(text: String) {
        val item = selectedItem(text) ?: return
        val k = item.ref.key
        notes = if (text.isBlank()) notes - k else notes + (k to item)
        storeSaved("notes", notes)
    }

    fun highlightOf(n: Int): Int? = highlights["$bookId.$chapterNum.$n"]?.extra?.toIntOrNull()
    fun isBookmarked(n: Int) = "$bookId.$chapterNum.$n" in bookmarks
    fun hasNote(n: Int) = "$bookId.$chapterNum.$n" in notes

    fun removeSaved(kind: String, key: String) {
        when (kind) {
            "bookmarks" -> { bookmarks = bookmarks - key; storeSaved(kind, bookmarks) }
            "highlights" -> { highlights = highlights - key; storeSaved(kind, highlights) }
            "notes" -> { notes = notes - key; storeSaved(kind, notes) }
        }
    }

    // ============================================================= audio

    /** AI voices from the packs that are downloaded. */
    val voices: List<AiVoice> get() = VOICES.filter { packState[it.packId] == 2f }
    val hasAnyVoice: Boolean get() = voices.isNotEmpty()
    val currentVoice: AiVoice? get() = voices.firstOrNull { it.id == voiceName } ?: voices.firstOrNull()

    fun installPack(p: VoicePack) {
        if (packState[p.id] != null && packState[p.id] != 2f) return
        packError.remove(p.id)
        packState[p.id] = 0f
        viewModelScope.launch {
            try {
                packManager.install(p) { f -> viewModelScope.launch { if (packState[p.id] != 2f) packState[p.id] = f } }
                packState[p.id] = 2f
                speaker.warmUp()
                if (voiceById(voiceName)?.packId != p.id && voices.none { it.id == voiceName }) {
                    VOICES.firstOrNull { it.packId == p.id }?.let { chooseVoice(it.id) }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                packState.remove(p.id)
                packError[p.id] = "Download didn't finish. Check your connection and try again."
            }
        }
    }

    fun deletePack(p: VoicePack) {
        stopAudio()
        packManager.delete(p)
        packState.remove(p.id)
    }

    private fun ensureVoice(): Boolean {
        val v = currentVoice
        if (v == null) {
            audioMessage = "Download the AI voices first — it's a one-time download."
            sub = Sub.VOICE
            return false
        }
        if (v.id != voiceName) chooseVoice(v.id)
        speaker.voiceId = v.id
        return true
    }

    fun playFrom(verse: Int) {
        val c = chapter ?: return
        val items = c.verses.filter { it.number >= verse }.map { "v:${c.bookId}:${c.chapter}:${it.number}" to it.text }
        if (items.isEmpty()) return
        if (!ensureVoice()) return
        queueMode = "chapter"
        queueLastId = items.last().first
        playing = true
        audioMessage = null
        speaker.speakQueue(items)
    }

    fun togglePlay() {
        if (playing) stopAudio() else playFrom(readingVerse ?: selected ?: chapter?.verses?.firstOrNull()?.number ?: 1)
    }

    fun stopAudio() {
        speaker.stop()
        playing = false
    }

    fun listenToSelected() {
        val n = selected ?: return
        playFrom(n)
    }

    fun readCompareAloud() {
        val n = selected ?: return
        val items = compareIds.mapNotNull { id ->
            val t = translation(id) ?: return@mapNotNull null
            val text = compareTexts[id] ?: return@mapNotNull null
            "c:$id" to "${spoken(t)}. $text"
        }
        if (items.isEmpty() || !ensureVoice()) return
        queueMode = "compare"
        queueLastId = items.last().first
        playing = true
        readingVerse = n
        speaker.speakQueue(items)
    }

    private fun spoken(t: Translation): String = t.name.ifBlank { t.abbr }

    private var samplePlayer: MediaPlayer? = null

    /** Plays a pre-recorded sample of a voice instantly (falls back to generating one). */
    fun previewVoice(id: String) {
        if (playing) stopAudio()
        speaker.stop()
        samplePlayer?.release()
        samplePlayer = null
        val afd = runCatching { getApplication<Application>().assets.openFd("samples/$id.m4a") }.getOrNull()
        if (afd == null) {
            speaker.preview(id, "The Lord is my shepherd; I shall not want.")
            return
        }
        try {
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            mp.setOnCompletionListener { done ->
                done.release()
                if (samplePlayer === done) samplePlayer = null
            }
            mp.prepare()
            mp.start()
            samplePlayer = mp
        } catch (e: Exception) {
            runCatching { afd.close() }
            speaker.preview(id, "The Lord is my shepherd; I shall not want.")
        }
    }

    private fun onUtteranceStart(id: String) {
        if (id.startsWith("v:")) {
            val p = id.split(":")
            if (p.size == 4 && p[1] == bookId && p[2].toIntOrNull() == chapterNum) {
                readingVerse = p[3].toIntOrNull()
                if (followAlong) scrollTarget = readingVerse
            }
        }
    }

    private fun onUtteranceDone(id: String) {
        if (id != queueLastId || !playing) return
        playing = false
        if (queueMode == "chapter" && autoContinue) {
            nextChapter(thenPlay = true)
        } else {
            readingVerse = null
        }
    }

    fun cycleSleep() {
        val next = when (sleepMinutes) { 0 -> 15; 15 -> 30; 30 -> 60; else -> 0 }
        sleepMinutes = next
        sleepJob?.cancel()
        if (next > 0) {
            sleepJob = viewModelScope.launch {
                delay(next * 60_000L)
                stopAudio()
                sleepMinutes = 0
            }
        }
    }

    fun cycleRate() {
        val steps = listOf(0.75f, 1f, 1.25f, 1.5f)
        val i = steps.indexOfFirst { it >= rate - 0.01f }
        updateRate(steps[(if (i < 0) 0 else i + 1) % steps.size])
        if (playing) playFrom(readingVerse ?: 1)
    }

    // ============================================================= daily

    fun loadDaily() {
        val t = current ?: return
        val ref = dailyRef
        val b = books.firstOrNull { it.id == ref.bookId } ?: return
        viewModelScope.launch {
            dailyText = try {
                repo.chapter(t, b, ref.chapter).verses.filter { it.number == ref.verse }.joinToString(" ") { it.text }
            } catch (e: Exception) {
                null
            }
        }
    }

    fun speakText(text: String) {
        if (!ensureVoice()) return
        queueMode = "single"
        queueLastId = "single"
        playing = true
        speaker.speakQueue(listOf("single" to text))
    }

    val sourceNote: String
        get() = when (current?.source) {
            Source.API_BIBLE -> "Text from API.Bible"
            Source.ESV -> "Scripture quotations are from the ESV® Bible, © Crossway"
            else -> "Text from the Free Use Bible API"
        }

    override fun onCleared() {
        samplePlayer?.release()
        samplePlayer = null
        speaker.shutdown()
        super.onCleared()
    }

    companion object {
        val DAILY = listOf(
            VerseRef("JHN", 3, 16), VerseRef("PSA", 23, 1), VerseRef("PHP", 4, 13), VerseRef("JER", 29, 11),
            VerseRef("PRO", 3, 5), VerseRef("ROM", 8, 28), VerseRef("ISA", 40, 31), VerseRef("JOS", 1, 9),
            VerseRef("MAT", 11, 28), VerseRef("PSA", 46, 1), VerseRef("ROM", 12, 2), VerseRef("GAL", 5, 22),
            VerseRef("HEB", 11, 1), VerseRef("2CO", 5, 17), VerseRef("PSA", 119, 105), VerseRef("MAT", 6, 33),
            VerseRef("1CO", 13, 4), VerseRef("EPH", 2, 8), VerseRef("ISA", 41, 10), VerseRef("PHP", 4, 6),
            VerseRef("JHN", 14, 6), VerseRef("ROM", 5, 8), VerseRef("PSA", 27, 1), VerseRef("LAM", 3, 22),
            VerseRef("MIC", 6, 8), VerseRef("1JN", 4, 19), VerseRef("JAS", 1, 5), VerseRef("PSA", 37, 4),
            VerseRef("MAT", 5, 16), VerseRef("COL", 3, 23), VerseRef("2TI", 1, 7), VerseRef("JHN", 16, 33),
            VerseRef("PSA", 91, 1), VerseRef("ISA", 26, 3), VerseRef("ROM", 15, 13), VerseRef("NUM", 6, 24),
        )
    }
}
