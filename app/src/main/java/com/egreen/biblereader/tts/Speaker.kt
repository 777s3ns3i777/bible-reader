package com.egreen.biblereader.tts

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale

data class VoiceInfo(
    val name: String,
    val accent: String,
    val gender: String,
    val label: String,
    val online: Boolean,
)

/** Wraps Android's free built-in text-to-speech: lists English voices by accent and gender. */
class Speaker(context: Context, private val onReady: () -> Unit) {

    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var voiceMap: Map<String, Voice> = emptyMap()

    var ready = false
        private set
    var voices: List<VoiceInfo> = emptyList()
        private set

    var onUtteranceStart: (String) -> Unit = {}
    var onUtteranceDone: (String) -> Unit = {}

    var voiceName: String = ""
    var rate: Float = 1.0f
    var pitch: Float = 1.0f

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = true
                loadVoices()
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        utteranceId?.let { id -> main.post { onUtteranceStart(id) } }
                    }

                    override fun onDone(utteranceId: String?) {
                        utteranceId?.let { id -> main.post { onUtteranceDone(id) } }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        utteranceId?.let { id -> main.post { onUtteranceDone(id) } }
                    }
                })
                main.post { onReady() }
            }
        }
    }

    fun loadVoices() {
        val engine = tts ?: return
        val all = runCatching { engine.voices?.toList() ?: emptyList() }.getOrDefault(emptyList())
        val english = all.filter {
            it.locale.language == "en" &&
                !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
        }
        voiceMap = english.associateBy { it.name }
        val counters = mutableMapOf<String, Int>()
        voices = english
            .map { v -> Triple(v, accentOf(v.locale), guessGender(v.name)) }
            .sortedWith(compareBy<Triple<Voice, String, String>>({ accentOrder(it.second) }, { it.second }, { it.third }, { it.first.isNetworkConnectionRequired }, { it.first.name }))
            .map { (v, accent, gender) ->
                val key = "$accent/$gender"
                val n = (counters[key] ?: 0) + 1
                counters[key] = n
                val online = v.isNetworkConnectionRequired
                VoiceInfo(
                    name = v.name,
                    accent = accent,
                    gender = gender,
                    label = "$gender voice $n" + if (online) " · online" else "",
                    online = online,
                )
            }
    }

    private fun applyVoice(name: String) {
        val engine = tts ?: return
        val v = voiceMap[name]
        if (v != null) engine.voice = v else engine.language = Locale.US
        engine.setSpeechRate(rate)
        engine.setPitch(pitch)
    }

    /** Speaks a list of (utteranceId, text) in order. */
    fun speakQueue(items: List<Pair<String, String>>) {
        val engine = tts ?: return
        engine.stop()
        applyVoice(voiceName)
        items.forEachIndexed { i, (id, text) ->
            engine.speak(text, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, id)
        }
    }

    fun preview(name: String, sample: String) {
        val engine = tts ?: return
        engine.stop()
        applyVoice(name)
        engine.speak(sample, TextToSpeech.QUEUE_FLUSH, null, "preview")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.shutdown()
        tts = null
    }

    companion object {
        fun accentOf(l: Locale): String = when (l.country.uppercase()) {
            "US" -> "American"
            "GB" -> "British"
            "AU" -> "Australian"
            "IN" -> "Indian"
            "NG" -> "Nigerian"
            "IE" -> "Irish"
            "ZA" -> "South African"
            "CA" -> "Canadian"
            "NZ" -> "New Zealand"
            "SG" -> "Singaporean"
            "PH" -> "Filipino"
            "KE" -> "Kenyan"
            "GH" -> "Ghanaian"
            "TZ" -> "Tanzanian"
            "JM" -> "Jamaican"
            "" -> "English"
            else -> l.getDisplayCountry(Locale.ENGLISH).ifBlank { "English" }
        }

        private fun accentOrder(a: String) = when (a) {
            "American" -> 0
            "British" -> 1
            "Australian" -> 2
            "Irish" -> 3
            "Indian" -> 4
            "Nigerian" -> 5
            else -> 9
        }

        private val FEMALE = setOf("iob", "iog", "sfg", "tpc", "tpf", "gba", "gbc", "gbg", "aua", "auc", "afh", "ena", "enc", "ahp")
        private val MALE = setOf("iol", "iom", "tpd", "gbb", "gbd", "rjs", "aub", "aud", "end", "ene")

        /** Android doesn't report a voice's gender, so this reads it from known voice names. */
        fun guessGender(name: String): String {
            val s = name.lowercase()
            Regex("smt([fm])\\d").find(s)?.let { return if (it.groupValues[1] == "f") "Female" else "Male" }
            val code = Regex("-x-([a-z]{3})").find(s)?.groupValues?.get(1)
            return when {
                code != null && code in FEMALE -> "Female"
                code != null && code in MALE -> "Male"
                s.contains("female") -> "Female"
                s.contains("male") -> "Male"
                else -> "Other"
            }
        }
    }
}
