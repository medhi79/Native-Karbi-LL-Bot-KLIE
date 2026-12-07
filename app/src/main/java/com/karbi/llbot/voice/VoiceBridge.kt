package com.karbi.llbot.voice

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import org.json.JSONObject
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * Offline Voice Layer for Native Karbi LL-Bot (KLIE).
 * Primary: Paradee-8M v1.3 (int8 ONNX, 24 kHz) using a deterministic Karbi -> IPA
 * phonemizer with the Hindi voice (hf_alpha) for natural Hills Karbi phonetics.
 * Fallback: Built-in Android TextToSpeech if ONNX assets are unavailable.
 */
class VoiceBridge(context: Context) {
    private val appContext = context.applicationContext
    private val executor = Executors.newSingleThreadExecutor()

    private var ortEnv: OrtEnvironment? = null
    private var ortSession: OrtSession? = null
    private var vocab: Map<String, Long> = emptyMap()
    private var sampleRate: Int = 24000
    private var karbiVoiceIndex: Long = 4L // hf_alpha (Hindi Female in Paradee v1.3)
    @Volatile private var paradeeReady = false

    private var activeTrack: AudioTrack? = null
    private var fallbackTts: TextToSpeech? = null
    @Volatile private var fallbackReady = false

    init {
        fallbackTts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val res = fallbackTts?.setLanguage(Locale("en", "IN"))
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    fallbackTts?.language = Locale.US
                }
                fallbackReady = true
            }
        }
        executor.execute { initParadee() }
    }

    private fun initParadee() {
        runCatching {
            val configText = appContext.assets.open("paradee/config.json")
                .bufferedReader()
                .use { it.readText() }
            val cfg = JSONObject(configText)

            sampleRate = cfg.optInt("sample_rate", 24000)

            val vocabObj = cfg.optJSONObject("vocab")
                ?: cfg.optJSONObject("model")?.optJSONObject("vocab")
            if (vocabObj != null) {
                val map = HashMap<String, Long>()
                val keys = vocabObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    map[k] = vocabObj.getLong(k)
                }
                vocab = map
            }

            val voicesArr = cfg.optJSONArray("voices")
            if (voicesArr != null) {
                for (i in 0 until voicesArr.length()) {
                    if (voicesArr.optString(i) == "hf_alpha") {
                        karbiVoiceIndex = i.toLong()
                        break
                    }
                }
            }

            val modelFile = File(appContext.filesDir, "paradee_int8.onnx")
            if (!modelFile.exists() || modelFile.length() < 100_000L) {
                appContext.assets.open("paradee/paradee_int8.onnx").use { input ->
                    modelFile.outputStream().use { output -> input.copyTo(output) }
                }
            }

            val env = OrtEnvironment.getEnvironment()
            val opts = OrtSession.SessionOptions()
            opts.setIntraOpNumThreads(2)
            try {
                ortEnv = env
                ortSession = env.createSession(modelFile.absolutePath, opts)
                paradeeReady = vocab.isNotEmpty()
            } finally {
                opts.close()
            }
        }
    }

    fun speakEnglish(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        executor.execute {
            if (paradeeReady && speakWithParadee(clean)) return@execute
            if (fallbackReady) {
                fallbackTts?.setLanguage(Locale("en", "IN"))
                fallbackTts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "karbi_llbot_tts")
            }
        }
    }

    fun speakIndic(text: String, langLabel: String?) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        executor.execute {
            if (!fallbackReady) return@execute
            val tts = fallbackTts ?: return@execute
            val label = langLabel ?: ""
            val candidates = when {
                "asm_Beng" in label -> listOf(Locale("as", "IN"), Locale("bn", "IN"))
                "brx_Deva" in label -> listOf(Locale("brx", "IN"), Locale("hi", "IN"))
                "hin_Deva" in label -> listOf(Locale("hi", "IN"))
                "ben_Beng" in label -> listOf(Locale("bn", "IN"))
                "mni_Mtei" in label -> listOf(Locale("mni", "IN"), Locale("bn", "IN"))
                "npi_Deva" in label -> listOf(Locale("ne", "NP"), Locale("hi", "IN"))
                "san_Deva" in label -> listOf(Locale("sa", "IN"), Locale("hi", "IN"))
                "mar_Deva" in label -> listOf(Locale("mr", "IN"), Locale("hi", "IN"))
                "tam_Taml" in label -> listOf(Locale("ta", "IN"))
                else -> listOf(Locale("hi", "IN"))
            }
            for (loc in candidates) {
                val res = tts.setLanguage(loc)
                if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                    break
                }
            }
            tts.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "indic_sidecar_tts")
        }
    }

    private fun speakWithParadee(text: String): Boolean {
        val env = ortEnv ?: return false
        val session = ortSession ?: return false
        val tokenIds = karbiTextToPhonemeIds(text)
        if (tokenIds.size <= 2) return false

        var idsTensor: OnnxTensor? = null
        var speedTensor: OnnxTensor? = null
        var voiceTensor: OnnxTensor? = null
        var result: OrtSession.Result? = null
        return try {
            idsTensor = OnnxTensor.createTensor(
                env,
                LongBuffer.wrap(tokenIds),
                longArrayOf(1L, tokenIds.size.toLong())
            )
            speedTensor = OnnxTensor.createTensor(
                env,
                FloatBuffer.wrap(floatArrayOf(0.95f)),
                longArrayOf(1L)
            )
            voiceTensor = OnnxTensor.createTensor(
                env,
                LongBuffer.wrap(longArrayOf(karbiVoiceIndex)),
                longArrayOf(1L)
            )
            val inputs = mapOf(
                "input_ids" to idsTensor,
                "speed" to speedTensor,
                "voice" to voiceTensor
            )
            result = session.run(inputs)
            val raw = result.get(0).value
            val samples: FloatArray = when (raw) {
                is FloatArray -> raw
                is Array<*> -> (raw.firstOrNull() as? FloatArray) ?: FloatArray(0)
                else -> FloatArray(0)
            }
            if (samples.isEmpty()) {
                false
            } else {
                playPcm(samples)
                true
            }
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { result?.close() }
            runCatching { idsTensor?.close() }
            runCatching { speedTensor?.close() }
            runCatching { voiceTensor?.close() }
        }
    }

    /**
     * Deterministic Hills Karbi -> Kokoro IPA phoneme converter.
     * Maps aspirated stops (ph/th/kh), velar nasal (ng), affricate (ch),
     * glottal apostrophe, and pure Karbi vowels into Kokoro's vocab IDs.
     */
    private fun karbiTextToPhonemeIds(text: String): LongArray {
        val stripped = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("""\p{InCombiningDiacriticalMarks}+"""), "")
            .replace("\u2019", "'")
            .replace("\u2018", "'")

        val ipa = StringBuilder()
        var i = 0
        while (i < stripped.length) {
            val ch = stripped[i]
            val next = if (i + 1 < stripped.length) stripped[i + 1] else ' '
            when {
                ch == 'n' && next == 'g' -> { ipa.append("ŋ"); i += 2 }
                ch == 'c' && next == 'h' -> { ipa.append("tʃ"); i += 2 }
                ch == 's' && next == 'h' -> { ipa.append("ʃ"); i += 2 }
                ch == 'p' && next == 'h' -> { ipa.append("pʰ"); i += 2 }
                ch == 't' && next == 'h' -> { ipa.append("tʰ"); i += 2 }
                ch == 'k' && next == 'h' -> { ipa.append("kʰ"); i += 2 }
                ch == 'b' && next == 'h' -> { ipa.append("bʰ"); i += 2 }
                ch == 'd' && next == 'h' -> { ipa.append("dʰ"); i += 2 }
                ch == 'g' && next == 'h' -> { ipa.append("ɡʰ"); i += 2 }
                ch == 'g' -> { ipa.append("ɡ"); i++ }
                ch == 'r' -> { ipa.append("ɾ"); i++ }
                ch == 'y' -> { ipa.append("j"); i++ }
                ch == 'j' -> { ipa.append("dʒ"); i++ }
                ch == 'a' -> { ipa.append("a"); i++ }
                ch == 'e' -> { ipa.append("e"); i++ }
                ch == 'i' -> { ipa.append("i"); i++ }
                ch == 'o' -> { ipa.append("o"); i++ }
                ch == 'u' -> { ipa.append("u"); i++ }
                ch == 39.toChar() || ch == '-' -> { ipa.append(" "); i++ }
                ch == '.' || ch == ',' || ch == '?' || ch == '!' || ch == ' ' -> { ipa.append(ch); i++ }
                ch in 'a'..'z' -> { ipa.append(ch); i++ }
                else -> { i++ }
            }
        }

        val ids = ArrayList<Long>(ipa.length + 2)
        ids.add(0L)
        for (c in ipa.toString()) {
            val s = c.toString()
            val id = vocab[s]
                ?: when (s) {
                    "a" -> vocab["ɑ"] ?: vocab["ə"]
                    "ɾ" -> vocab["r"]
                    "ɡ" -> vocab["g"]
                    "ʰ" -> vocab["h"]
                    else -> null
                }
            if (id != null && ids.size < 510) {
                ids.add(id)
            }
        }
        ids.add(0L)
        return ids.toLongArray()
    }

    private fun playPcm(samples: FloatArray) {
        stopActiveTrack()
        val pcm = ShortArray(samples.size) { idx ->
            val clamped = samples[idx].coerceIn(-1f, 1f)
            (clamped * 32767f).roundToInt().toShort()
        }
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val byteLen = maxOf(minBuf, pcm.size * 2)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(byteLen)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(pcm, 0, pcm.size)
        activeTrack = track
        track.play()
    }

    private fun stopActiveTrack() {
        runCatching {
            activeTrack?.stop()
            activeTrack?.release()
        }
        activeTrack = null
    }

    fun shutdown() {
        stopActiveTrack()
        runCatching { ortSession?.close() }
        runCatching { ortEnv?.close() }
        fallbackTts?.stop()
        fallbackTts?.shutdown()
        executor.shutdownNow()
    }
}
