package com.egreen.biblereader.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import android.os.Handler
import android.os.Looper
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

// ======================================================================= catalog

enum class Engine { KOKORO, PIPER }

data class VoicePack(
    val id: String,
    val title: String,
    val detail: String,
    val url: String,
    val sizeMb: Int,
    val engine: Engine,
)

data class AiVoice(
    val id: String,
    val packId: String,
    val sid: Int,
    val name: String,
    val gender: String,
    val accent: String,
) {
    val british: Boolean get() = accent != "American"
}

private const val MODELS = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models"

val PACKS = listOf(
    VoicePack(
        "kokoro", "Main AI voices", "26 natural voices · American & British · male & female",
        "$MODELS/kokoro-int8-multi-lang-v1_0.tar.bz2", 132, Engine.KOKORO,
    ),
    VoicePack(
        "alba", "Scottish accent", "1 female voice (Alba)",
        "$MODELS/vits-piper-en_GB-alba-medium.tar.bz2", 67, Engine.PIPER,
    ),
    VoicePack(
        "northern", "Northern English accent", "1 male voice",
        "$MODELS/vits-piper-en_GB-northern_english_male-medium.tar.bz2", 67, Engine.PIPER,
    ),
    VoicePack(
        "southern", "Southern English accent", "1 female voice",
        "$MODELS/vits-piper-en_GB-southern_english_female-medium.tar.bz2", 80, Engine.PIPER,
    ),
)

private fun k(sid: Int, name: String, gender: String, accent: String) =
    AiVoice("kokoro_$sid", "kokoro", sid, name, gender, accent)

val VOICES = listOf(
    k(3, "Heart", "Female", "American"), k(2, "Bella", "Female", "American"), k(6, "Nicole", "Female", "American"),
    k(9, "Sarah", "Female", "American"), k(10, "Sky", "Female", "American"), k(7, "Nova", "Female", "American"),
    k(0, "Alloy", "Female", "American"), k(1, "Aoede", "Female", "American"), k(4, "Jessica", "Female", "American"),
    k(5, "Kore", "Female", "American"), k(8, "River", "Female", "American"),
    k(16, "Michael", "Male", "American"), k(11, "Adam", "Male", "American"), k(12, "Echo", "Male", "American"),
    k(13, "Eric", "Male", "American"), k(14, "Fenrir", "Male", "American"), k(15, "Liam", "Male", "American"),
    k(17, "Onyx", "Male", "American"), k(18, "Puck", "Male", "American"),
    k(21, "Emma", "Female", "British"), k(22, "Isabella", "Female", "British"), k(20, "Alice", "Female", "British"),
    k(23, "Lily", "Female", "British"),
    k(26, "George", "Male", "British"), k(27, "Lewis", "Male", "British"), k(24, "Daniel", "Male", "British"),
    k(25, "Fable", "Male", "British"),
    AiVoice("alba_0", "alba", 0, "Alba", "Female", "Scottish"),
    AiVoice("northern_0", "northern", 0, "Northern", "Male", "Northern English"),
    AiVoice("southern_0", "southern", 0, "Southern", "Female", "Southern English"),
)

fun voiceById(id: String) = VOICES.firstOrNull { it.id == id }
fun packById(id: String) = PACKS.firstOrNull { it.id == id }

// ================================================================== downloads

/** Downloads and unpacks voice packs into the app's private storage. */
class PackManager(private val context: Context) {
    private val root = File(context.filesDir, "voices").apply { mkdirs() }

    fun dir(pack: VoicePack) = File(root, pack.id)
    fun isInstalled(pack: VoicePack) = File(dir(pack), ".ok").exists()

    fun delete(pack: VoicePack) {
        dir(pack).deleteRecursively()
    }

    /** progress: 0..1 while downloading, -1 while unpacking. */
    suspend fun install(pack: VoicePack, progress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val tmp = File(context.cacheDir, "${pack.id}.tar.bz2")
        try {
            download(pack.url, tmp, progress)
            progress(-1f)
            val dest = dir(pack)
            dest.deleteRecursively()
            dest.mkdirs()
            val base = dest.canonicalPath + File.separator
            BZip2CompressorInputStream(BufferedInputStream(FileInputStream(tmp), 1 shl 16)).use { bz ->
                TarArchiveInputStream(bz).use { tar ->
                    var e = tar.nextEntry
                    while (e != null) {
                        ensureActive()
                        val out = File(dest, e.name).canonicalFile
                        if (!out.path.startsWith(base)) throw IOException("Bad file in voice pack")
                        if (e.isDirectory) {
                            out.mkdirs()
                        } else {
                            out.parentFile?.mkdirs()
                            out.outputStream().buffered().use { tar.copyTo(it) }
                        }
                        e = tar.nextEntry
                    }
                }
            }
            File(dest, ".ok").writeText("1")
        } catch (e: Exception) {
            dir(pack).deleteRecursively()
            throw e
        } finally {
            tmp.delete()
        }
    }

    private fun download(url: String, to: File, progress: (Float) -> Unit) {
        var conn = URL(url).openConnection() as HttpURLConnection
        var hops = 0
        while (true) {
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 20000
            conn.readTimeout = 30000
            conn.setRequestProperty("User-Agent", "BibleReader-EGreen/1.1 (Android)")
            val code = conn.responseCode
            if (code in 300..399 && hops < 6) {
                val next = conn.getHeaderField("Location") ?: throw IOException("Download failed")
                conn.disconnect()
                conn = URL(URL(url), next).openConnection() as HttpURLConnection
                hops++
                continue
            }
            if (code !in 200..299) throw IOException("Download failed (HTTP $code)")
            break
        }
        val total = conn.contentLengthLong
        conn.inputStream.use { input ->
            to.outputStream().buffered().use { out ->
                val buf = ByteArray(1 shl 16)
                var done = 0L
                var last = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    done += n
                    if (total > 0 && done - last > 512 * 1024) {
                        last = done
                        progress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        }
        conn.disconnect()
    }
}

// =================================================================== speaking

/**
 * Reads text aloud with on-device neural voices (Kokoro and Piper via sherpa-onnx).
 * The next verse is generated while the current one plays.
 */
class AiSpeaker(context: Context, private val packs: PackManager) {

    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val engineLock = Any()
    private var engine: OfflineTts? = null
    private var engineKey = ""
    private var job: Job? = null
    @Volatile private var track: AudioTrack? = null

    var voiceId: String = ""
    var speed: Float = 1f
    var pitch: Float = 1f

    var onStart: (String) -> Unit = {}
    var onDone: (String) -> Unit = {}
    var onError: (String) -> Unit = {}
    var onPreparing: (Boolean) -> Unit = {}

    private fun post(f: () -> Unit) { main.post(f) }

    private fun engineFor(v: AiVoice): OfflineTts {
        val pack = packById(v.packId) ?: throw IOException("Unknown voice")
        if (!packs.isInstalled(pack)) throw IOException("Download the ${pack.title} pack first")
        val dir = packs.dir(pack)
        val lexName = if (v.british) "lexicon-gb-en.txt" else "lexicon-us-en.txt"
        val key = "${pack.id}|${if (pack.engine == Engine.KOKORO) lexName else ""}"
        engine?.let { if (key == engineKey) return it }
        engine?.release()
        engine = null

        fun find(pred: (File) -> Boolean): File? = dir.walkTopDown().firstOrNull(pred)
        val model = find { it.isFile && it.name.endsWith(".onnx") } ?: throw IOException("Voice pack is incomplete")
        val tokens = find { it.isFile && it.name == "tokens.txt" } ?: throw IOException("Voice pack is incomplete")
        val dataDir = find { it.isDirectory && it.name == "espeak-ng-data" }?.absolutePath ?: ""
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)

        val modelConfig = when (pack.engine) {
            Engine.KOKORO -> {
                val voices = find { it.isFile && it.name == "voices.bin" } ?: throw IOException("Voice pack is incomplete")
                val lexicon = find { it.isFile && it.name == lexName }?.absolutePath ?: ""
                OfflineTtsModelConfig(
                    kokoro = OfflineTtsKokoroModelConfig(
                        model = model.absolutePath,
                        voices = voices.absolutePath,
                        tokens = tokens.absolutePath,
                        dataDir = dataDir,
                        lexicon = lexicon,
                    ),
                    numThreads = threads,
                    debug = false,
                    provider = "cpu",
                )
            }
            Engine.PIPER -> OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(
                    model = model.absolutePath,
                    tokens = tokens.absolutePath,
                    dataDir = dataDir,
                ),
                numThreads = threads,
                debug = false,
                provider = "cpu",
            )
        }
        val tts = OfflineTts(assetManager = null, config = OfflineTtsConfig(model = modelConfig, maxNumSentences = 1))
        engine = tts
        engineKey = key
        return tts
    }

    /** Speaks (utteranceId, text) pairs in order. */
    fun speakQueue(items: List<Pair<String, String>>, voiceOverride: String? = null) {
        stop()
        val v = voiceById(voiceOverride ?: voiceId)
        if (v == null) {
            post { onError("Choose an AI voice first") }
            return
        }
        val rate = speed
        val p = pitch
        post { onPreparing(true) }
        job = scope.launch {
            var t: AudioTrack? = null
            try {
                val tts = synchronized(engineLock) { engineFor(v) }
                val sr = tts.sampleRate()
                // Each verse is split into short phrases so the first words play within a second or two,
                // and the following phrases are generated while earlier ones are playing.
                val ch = Channel<Chunk>(capacity = 8)
                val producer = launch(Dispatchers.Default) {
                    for ((id, text) in items) {
                        val parts = phrases(cleanText(text))
                        if (parts.isEmpty()) {
                            ch.send(Chunk(id, FloatArray(0), true))
                            continue
                        }
                        parts.forEachIndexed { i, part ->
                            val samples = generateCached(v, part, rate)
                            ch.send(Chunk(if (i == 0) id else null, samples, i == parts.lastIndex))
                        }
                    }
                    ch.close()
                }

                val minBuf = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
                val at = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(maxOf(minBuf, sr * 4 / 4))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                t = at
                track = at
                if (p != 1f) runCatching { at.playbackParams = PlaybackParams().setPitch(p).setSpeed(1f) }
                at.play()

                // Fire each verse's start when playback actually reaches it.
                val markers = ArrayDeque<Pair<Long, String>>()
                var written = 0L
                val gap = FloatArray(sr / 4) // short pause between verses
                val watcher = launch {
                    while (isActive) {
                        val head = (at.playbackHeadPosition.toLong() and 0xFFFFFFFFL)
                        while (true) {
                            val m = synchronized(markers) { markers.firstOrNull() } ?: break
                            if (head + 1 >= m.first) {
                                synchronized(markers) { markers.removeFirst() }
                                post { onPreparing(false); onStart(m.second) }
                            } else break
                        }
                        delay(80)
                    }
                }
                var lastId = ""
                for (chunk in ch) {
                    ensureActive()
                    val samples = chunk.samples
                    chunk.id?.let { id ->
                        synchronized(markers) { markers.addLast(written to id) }
                        lastId = id
                    }
                    var off = 0
                    while (off < samples.size) {
                        ensureActive()
                        val n = minOf(4096, samples.size - off)
                        val w = at.write(samples, off, n, AudioTrack.WRITE_BLOCKING)
                        if (w <= 0) break
                        off += w
                        written += w
                    }
                    if (chunk.endOfVerse) {
                        at.write(gap, 0, gap.size, AudioTrack.WRITE_BLOCKING)
                        written += gap.size
                    }
                }
                producer.join()
                // Wait for the buffer to finish playing.
                while (isActive && (at.playbackHeadPosition.toLong() and 0xFFFFFFFFL) < written - sr / 8) delay(60)
                watcher.cancel()
                val doneId = lastId
                post { onPreparing(false); onDone(doneId) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                val msg = e.message ?: "The AI voice couldn't start"
                post { onPreparing(false); onError(msg) }
            } finally {
                t?.let { runCatching { it.pause(); it.flush(); it.release() } }
                if (track === t) track = null
            }
        }
    }

    private class Chunk(val id: String?, val samples: FloatArray, val endOfVerse: Boolean)

    // Recently generated phrases, so replaying or a prepared verse starts instantly.
    private val cache = object : LinkedHashMap<String, FloatArray>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, FloatArray>?) = size > 40
    }

    private fun generateCached(v: AiVoice, text: String, rate: Float): FloatArray {
        val key = "${v.id}|$rate|$text"
        synchronized(cache) { cache[key] }?.let { return it }
        val samples = synchronized(engineLock) { engineFor(v).generate(text, v.sid, rate).samples }
        synchronized(cache) { cache[key] = samples }
        return samples
    }

    /** Loads the voice in the background so the first play doesn't wait for it. */
    fun warmUp() {
        val v = voiceById(voiceId) ?: return
        scope.launch {
            runCatching { generateCached(v, "Amen.", speed) }
        }
    }

    /** Prepares the opening words of a verse while the person decides to press Listen. */
    fun prefetch(text: String) {
        val v = voiceById(voiceId) ?: return
        if (job?.isActive == true) return
        val first = phrases(cleanText(text)).firstOrNull() ?: return
        val rate = speed
        scope.launch { runCatching { generateCached(v, first, rate) } }
    }

    fun preview(voice: String, sample: String) = speakQueue(listOf("preview" to sample), voice)

    fun stop() {
        job?.cancel()
        job = null
        track?.let { runCatching { it.pause(); it.flush() } }
        post { onPreparing(false) }
    }

    fun shutdown() {
        stop()
        scope.launch {
            synchronized(engineLock) {
                engine?.release()
                engine = null
                engineKey = ""
            }
        }
    }

    companion object {
        /** Splits text into short phrases at punctuation; the first phrase is kept extra short. */
        fun phrases(text: String): List<String> {
            if (text.isBlank()) return emptyList()
            val raw = Regex("(?<=[,;:.!?])\\s+").split(text).map { it.trim() }.filter { it.isNotEmpty() }
            val merged = mutableListOf<String>()
            for (p in raw) {
                val last = merged.lastOrNull()
                if (last != null && (last.wordCount() < 3 || p.wordCount() < 3) && last.wordCount() + p.wordCount() <= 14) {
                    merged[merged.lastIndex] = "$last $p"
                } else {
                    merged += p
                }
            }
            val out = mutableListOf<String>()
            merged.forEachIndexed { i, p ->
                val limit = if (i == 0 && out.isEmpty()) 8 else 18
                var words = p.split(" ")
                while (words.size > limit + 4) {
                    out += words.take(limit).joinToString(" ")
                    words = words.drop(limit)
                }
                out += words.joinToString(" ")
            }
            return out
        }

        private fun String.wordCount() = split(" ").count { it.isNotBlank() }

        /** Tidies Bible text so the voice reads it naturally. */
        fun cleanText(s: String): String = s
            .replace(Regex("\\b([A-Z])([A-Z]{2,})\\b")) { m -> m.groupValues[1] + m.groupValues[2].lowercase() }
            .replace(Regex("[\\[\\]¶*†‡]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
