package com.karbi.llbot.modules

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.LongBuffer
import java.text.Normalizer
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

class OnnxIndicEngine(private val modelDir: File) {

    private val lock = ReentrantLock()
    private var initialized = false
    private var env: OrtEnvironment? = null
    private var encSession: OrtSession? = null
    private var decSession: OrtSession? = null

    private var srcVocab: Map<String, Int> = emptyMap()
    private var tgtIdToToken: Array<String> = emptyArray()
    private var spPieces: Map<String, Float> = emptyMap()
    private var maxPieceLen: Int = 16

    private var decoderStartTokenId: Long = 2L
    private var eosTokenId: Long = 2L
    private var unkTokenId: Int = 3

    private fun ensureLoaded(): Boolean {
        if (initialized) return encSession != null && decSession != null
        synchronized(this) {
            if (initialized) return encSession != null && decSession != null
            initialized = true
            try {
                val encFile = File(modelDir, "encoder_int8.onnx")
                val decFile = File(modelDir, "decoder_int8.onnx")
                val srcDictFile = File(modelDir, "dict.SRC.json")
                val tgtDictFile = File(modelDir, "dict.TGT.json")
                val spModelFile = File(modelDir, "model.SRC")
                if (!encFile.exists() || !decFile.exists() || !srcDictFile.exists() || !tgtDictFile.exists() || !spModelFile.exists()) {
                    return false
                }

                // Read config.json / generation_config.json if present
                val cfgFile = File(modelDir, "config.json")
                if (cfgFile.exists()) {
                    val cfg = JSONObject(cfgFile.readText(Charsets.UTF_8))
                    decoderStartTokenId = cfg.optLong("decoder_start_token_id", 2L)
                    eosTokenId = cfg.optLong("eos_token_id", 2L)
                }

                // Load dict.SRC.json
                val srcObj = JSONObject(srcDictFile.readText(Charsets.UTF_8))
                val sMap = HashMap<String, Int>(srcObj.length())
                val sKeys = srcObj.keys()
                while (sKeys.hasNext()) {
                    val k = sKeys.next()
                    sMap[k] = srcObj.getInt(k)
                }
                srcVocab = sMap
                unkTokenId = sMap["<unk>"] ?: 3

                // Load dict.TGT.json -> inverse array
                val tgtObj = JSONObject(tgtDictFile.readText(Charsets.UTF_8))
                var maxId = 0
                val tKeys = tgtObj.keys()
                val tmpPairs = ArrayList<Pair<Int, String>>(tgtObj.length())
                while (tKeys.hasNext()) {
                    val k = tKeys.next()
                    val v = tgtObj.getInt(k)
                    if (v > maxId) maxId = v
                    tmpPairs.add(v to k)
                }
                val inv = Array(maxId + 1) { "" }
                for ((id, tok) in tmpPairs) {
                    if (id in inv.indices) inv[id] = tok
                }
                tgtIdToToken = inv

                // Parse SentencePiece ModelProto (model.SRC)
                val parsed = parseSentencePieceModel(spModelFile.readBytes())
                spPieces = parsed
                maxPieceLen = (parsed.keys.maxOfOrNull { it.length } ?: 16).coerceAtLeast(1)

                val ortEnv = OrtEnvironment.getEnvironment()
                val opts = OrtSession.SessionOptions().apply {
                    setIntraOpNumThreads(2)
                    setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                }
                env = ortEnv
                encSession = ortEnv.createSession(encFile.absolutePath, opts)
                decSession = ortEnv.createSession(decFile.absolutePath, opts)
                return true
            } catch (_: Exception) {
                encSession = null
                decSession = null
                return false
            }
        }
    }

    fun reset() {
        lock.withLock {
            runCatching { encSession?.close() }
            runCatching { decSession?.close() }
            encSession = null
            decSession = null
            initialized = false
        }
    }

    fun translate(englishText: String, tgtLangCode: String, maxLen: Int = 64): String? {
        if (!ensureLoaded()) return null
        val ortEnv = env ?: return null
        val enc = encSession ?: return null
        val dec = decSession ?: return null

        return lock.withLock {
            runCatching {
                val inputIds = encodeSource(englishText, tgtLangCode)
                val seqLen = inputIds.size.toLong()
                val mask = LongArray(inputIds.size) { 1L }

                val idsTensor = OnnxTensor.createTensor(ortEnv, LongBuffer.wrap(inputIds), longArrayOf(1L, seqLen))
                val maskTensor = OnnxTensor.createTensor(ortEnv, LongBuffer.wrap(mask), longArrayOf(1L, seqLen))

                val encOutputs = idsTensor.use { idT ->
                    maskTensor.use { mT ->
                        enc.run(mapOf("input_ids" to idT, "attention_mask" to mT))
                    }
                }

                val generatedIds = ArrayList<Int>(maxLen)
                encOutputs.use { encRes ->
                    val encHidden = encRes[0] as OnnxTensor
                    val decMaskTensor = OnnxTensor.createTensor(ortEnv, LongBuffer.wrap(mask), longArrayOf(1L, seqLen))
                    decMaskTensor.use { dmT ->
                        val decIds = ArrayList<Long>(maxLen + 1).apply { add(decoderStartTokenId) }
                        for (step in 0 until maxLen) {
                            val decArr = decIds.toLongArray()
                            val decInTensor = OnnxTensor.createTensor(
                                ortEnv,
                                LongBuffer.wrap(decArr),
                                longArrayOf(1L, decArr.size.toLong())
                            )
                            var nextId = eosTokenId.toInt()
                            decInTensor.use { diT ->
                                val decRes = dec.run(
                                    mapOf(
                                        "decoder_input_ids" to diT,
                                        "encoder_hidden_states" to encHidden,
                                        "encoder_attention_mask" to dmT
                                    )
                                )
                                decRes.use { dr ->
                                    val logitsTensor = dr[0] as OnnxTensor
                                    val shape = logitsTensor.info.shape
                                    val vocabSize = shape[2].toInt()
                                    val lastOffset = (decArr.size - 1) * vocabSize
                                    val fb = logitsTensor.floatBuffer
                                    fb.position(lastOffset)
                                    var bestIdx = 0
                                    var bestVal = Float.NEGATIVE_INFINITY
                                    for (v in 0 until vocabSize) {
                                        val score = fb.get()
                                        if (score > bestVal) {
                                            bestVal = score
                                            bestIdx = v
                                        }
                                    }
                                    nextId = bestIdx
                                }
                            }
                            if (nextId.toLong() == eosTokenId) break
                            decIds.add(nextId.toLong())
                            generatedIds.add(nextId)
                        }
                    }
                }

                val rawDecoded = decodeTargetIds(generatedIds)
                postprocessIndic(rawDecoded, tgtLangCode).takeIf { it.isNotBlank() }
            }.getOrNull()
        }
    }

    private fun encodeSource(text: String, tgtLangCode: String): LongArray {
        val cleaned = Normalizer.normalize(text.trim(), Normalizer.Form.NFKC)
            .replace(Regex("\\s+"), " ")
        val ids = ArrayList<Long>(64)

        // IndicTrans2 prefixes: eng_Latn <tgt_lang> <sentencepiece_tokens> </s>
        ids.add((srcVocab["eng_Latn"] ?: unkTokenId).toLong())
        ids.add((srcVocab[tgtLangCode] ?: unkTokenId).toLong())

        val spTokens = tokenizeSentencePiece(cleaned)
        for (tok in spTokens) {
            ids.add((srcVocab[tok] ?: unkTokenId).toLong())
        }
        ids.add(eosTokenId)
        return ids.toLongArray()
    }

    private fun tokenizeSentencePiece(text: String): List<String> {
        if (text.isEmpty()) return emptyList()
        val normalized = "\u2581" + text.replace(" ", "\u2581")
        val n = normalized.length
        val bestScore = FloatArray(n + 1) { Float.NEGATIVE_INFINITY }
        val bestPrev = IntArray(n + 1) { -1 }
        bestScore[0] = 0f

        for (i in 0 until n) {
            if (bestScore[i] == Float.NEGATIVE_INFINITY) continue
            val limit = minOf(n, i + maxPieceLen)
            var matched = false
            for (j in i + 1..limit) {
                val sub = normalized.substring(i, j)
                val sc = spPieces[sub]
                if (sc != null) {
                    val cand = bestScore[i] + sc
                    if (cand > bestScore[j]) {
                        bestScore[j] = cand
                        bestPrev[j] = i
                    }
                    matched = true
                }
            }
            if (!matched) {
                val cand = bestScore[i] - 100f
                if (cand > bestScore[i + 1]) {
                    bestScore[i + 1] = cand
                    bestPrev[i + 1] = i
                }
            }
        }

        val out = ArrayList<String>()
        var cur = n
        while (cur > 0) {
            val prev = bestPrev[cur].takeIf { it >= 0 } ?: (cur - 1)
            out.add(normalized.substring(prev, cur))
            cur = prev
        }
        out.reverse()
        return out
    }

    private fun decodeTargetIds(ids: List<Int>): String {
        val sb = StringBuilder()
        for (id in ids) {
            if (id < 0 || id >= tgtIdToToken.size) continue
            val tok = tgtIdToToken[id]
            if (tok.isEmpty() || tok == "<s>" || tok == "</s>" || tok == "<pad>" || tok == "<unk>") continue
            sb.append(tok)
        }
        return sb.toString()
            .replace('\u2581', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun postprocessIndic(text: String, tgtLangCode: String): String {
        val transliterated = when (tgtLangCode) {
            "asm_Beng" -> devanagariToBengali(text, isAssamese = true)
            "ben_Beng" -> devanagariToBengali(text, isAssamese = false)
            "tam_Taml" -> devanagariToTamil(text)
            else -> text // brx_Deva, hin_Deva, npi_Deva, san_Deva, mar_Deva, mni_Mtei
        }
        return transliterated
            .replace(Regex("\\s+([,?!.;:।])"), "$1")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun devanagariToBengali(input: String, isAssamese: Boolean): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val mapped = when (ch) {
                '\u0930' -> if (isAssamese) '\u09F0' else '\u09B0' // र -> ৰ (As) / র (Bn)
                '\u0935' -> if (isAssamese) '\u09F1' else '\u09AC' // व -> ৱ (As) / ব (Bn)
                in '\u0901'..'\u0963' -> (ch.code + 0x80).toChar()
                '\u0964' -> '\u0964' // danda ।
                '\u0965' -> '\u0965' // double danda ॥
                in '\u0966'..'\u096F' -> (ch.code + 0x80).toChar() // digits
                else -> ch
            }
            sb.append(mapped)
        }
        return sb.toString()
    }

    private fun devanagariToTamil(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val mapped: Any = when (ch) {
                // Vowels
                '\u0905' -> '\u0B85'; '\u0906' -> '\u0B86'; '\u0907' -> '\u0B87'; '\u0908' -> '\u0B88'
                '\u0909' -> '\u0B89'; '\u090A' -> '\u0B8A'; '\u090E' -> '\u0B8E'; '\u090F' -> '\u0B8F'
                '\u0910' -> '\u0B90'; '\u0912' -> '\u0B92'; '\u0913' -> '\u0B93'; '\u0914' -> '\u0B94'
                '\u0902' -> '\u0B82'; '\u0903' -> '\u0B83'
                // Consonants (velar, palatal, retroflex, dental, labial)
                '\u0915', '\u0916', '\u0917', '\u0918' -> '\u0B95'
                '\u0919' -> '\u0B99'
                '\u091A', '\u091B', '\u091C', '\u091D' -> '\u0B9A'
                '\u091E' -> '\u0B9E'
                '\u091F', '\u0920', '\u0921', '\u0922' -> '\u0B9F'
                '\u0923' -> '\u0BA3'
                '\u0924', '\u0925', '\u0926', '\u0927' -> '\u0BA4'
                '\u0928' -> '\u0BA8'
                '\u0929' -> '\u0BA9'
                '\u092A', '\u092B', '\u092C', '\u092D' -> '\u0BAA'
                '\u092E' -> '\u0BAE'
                '\u092F' -> '\u0BAF'; '\u0930' -> '\u0BB0'; '\u0931' -> '\u0BB1'
                '\u0932' -> '\u0BB2'; '\u0933' -> '\u0BB3'; '\u0934' -> '\u0BB4'; '\u0935' -> '\u0BB5'
                '\u0936' -> '\u0BB6'; '\u0937' -> '\u0BB7'; '\u0938' -> '\u0BB8'; '\u0939' -> '\u0BB9'
                // Matras & Virama
                '\u093E' -> '\u0BBE'; '\u093F' -> '\u0BBF'; '\u0940' -> '\u0BC0'
                '\u0941' -> '\u0BC1'; '\u0942' -> '\u0BC2'; '\u0946' -> '\u0BC6'
                '\u0947' -> '\u0BC7'; '\u0948' -> '\u0BC8'; '\u094A' -> '\u0BCA'
                '\u094B' -> '\u0BCB'; '\u094C' -> '\u0BCC'; '\u094D' -> '\u0BCD'
                '\u0964', '\u0965' -> '.'
                else -> ch
            }
            sb.append(mapped)
        }
        return sb.toString()
    }

    /**
     * Minimal zero-dependency protobuf wire-format parser for SentencePiece ModelProto:
     * ModelProto.pieces (field 1, length-delimited) -> SentencePiece { piece = 1 (string), score = 2 (float) }
     */
    private fun parseSentencePieceModel(bytes: ByteArray): Map<String, Float> {
        val pieces = HashMap<String, Float>(32_000)
        var pos = 0
        fun readVarint(): Long {
            var res = 0L
            var shift = 0
            while (pos < bytes.size) {
                val b = bytes[pos++].toInt() and 0xFF
                res = res or ((b and 0x7F).toLong() shl shift)
                if ((b and 0x80) == 0) break
                shift += 7
            }
            return res
        }

        fun skipField(wireType: Int) {
            when (wireType) {
                0 -> readVarint()
                1 -> pos += 8
                2 -> pos += readVarint().toInt()
                5 -> pos += 4
            }
        }

        while (pos < bytes.size) {
            val tag = readVarint().toInt()
            val fieldNum = tag ushr 3
            val wireType = tag and 0x7
            if (fieldNum == 1 && wireType == 2) {
                val len = readVarint().toInt()
                val end = (pos + len).coerceAtMost(bytes.size)
                var pStr: String? = null
                var pScore = 0f
                while (pos < end) {
                    val subTag = readVarint().toInt()
                    val subField = subTag ushr 3
                    val subWire = subTag and 0x7
                    when {
                        subField == 1 && subWire == 2 -> {
                            val sLen = readVarint().toInt()
                            pStr = String(bytes, pos, sLen.coerceAtMost(end - pos), Charsets.UTF_8)
                            pos += sLen
                        }
                        subField == 2 && subWire == 5 -> {
                            if (pos + 4 <= end) {
                                pScore = ByteBuffer.wrap(bytes, pos, 4).order(ByteOrder.LITTLE_ENDIAN).float
                            }
                            pos += 4
                        }
                        else -> skipField(subWire)
                    }
                }
                pos = end
                if (!pStr.isNullOrEmpty()) pieces[pStr] = pScore
            } else {
                skipField(wireType)
            }
        }
        return pieces
    }
}
