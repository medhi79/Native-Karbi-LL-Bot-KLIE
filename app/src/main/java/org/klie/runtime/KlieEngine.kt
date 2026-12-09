package org.klie.runtime

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.Normalizer
import java.util.Locale
import java.util.UUID
import java.util.zip.GZIPInputStream

enum class Direction(val key: String) {
    ENGLISH_TO_KARBI("en-karbi"), KARBI_TO_ENGLISH("karbi-en")
}

data class TranslationResult(
    val requestId: String,
    val input: String,
    val direction: Direction,
    val pipeline: String,
    val status: String,
    val translation: String? = null,
    val message: String = "",
    val canUseLastOption: Boolean = false,
    val disclaimer: String? = null,
    val explanation: String? = null,
    val reviewRequired: Boolean = false
) {
    val displayText get() = translation ?: message
}

/** Offline, finite snapshot of the V7 Python engine. This does not train or promote drafts. */
class KlieEngine private constructor(
    private val data: JSONObject,
    private val pendingFile: File?
) {
    companion object {
        fun fromAssets(context: Context, keepPendingReviews: Boolean = false): KlieEngine {
            val json = context.assets.open("klie_runtime.json.gz").use { input ->
                GZIPInputStream(input).bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
            val file = if (keepPendingReviews) File(context.filesDir, "klie_pending_fallback.jsonl") else null
            return fromJson(json, file)
        }
        /** Allows a JVM/Android test to supply the same asset. */
        fun fromJson(json: String, pendingFile: File? = null): KlieEngine {
            val data = JSONObject(json)
            require(data.getInt("schema") == 1) { "Unsupported KLIE asset schema" }
            return KlieEngine(data, pendingFile)
        }
        private val whitespace = Regex("[\\p{Z}\\s\\u0085\\u001c-\\u001f]+")
        private val question = Regex("^(where|what|when|who|why|how|which|am|is|are|do|does|did|have|has|will|can|could|would|should) ")
        private val wordEnd = Regex("[\\p{L}\\p{N}_)]$")
        private fun norm(value: String): String {
            // NFC and whitespace behavior for the exported Karbi/English keys.
            val lower = Normalizer.normalize(value, Normalizer.Form.NFC).lowercase(Locale.ROOT)
            return whitespace.replace(lower.replace("ß","ss").replace("ς","σ"), " ").trim()
        }
        private fun reviewKey(value: String) = norm(value).trimEnd('.').trim()
    }

    private val review = data.getJSONObject("review")
    private val lexical = data.getJSONObject("lexical")
    private val fallback = data.getJSONObject("fallback")
    private val failure = data.getString("failure")
    private val warning = data.getString("disclaimer")
    // Retain only the immediately preceding unanswered request, avoiding unbounded memory.
    private var pending: TranslationResult? = null

    private fun lookup(text: String, direction: Direction): JSONObject? =
        review.getJSONObject(direction.key).optJSONObject(reviewKey(text))
            ?: lexical.getJSONObject(direction.key).optJSONObject(norm(text))

    private fun defaultEntry(text: String, direction: Direction): JSONObject? {
        var entry = lookup(text, direction)
        val normalized = norm(text)
        if (entry == null && direction == Direction.ENGLISH_TO_KARBI &&
            question.containsMatchIn(normalized) && wordEnd.containsMatchIn(normalized)) {
            entry = lookup(text.trim() + "?", direction)
        }
        return entry
    }

    /** Auto direction uses only default lookups, never the experimental pipeline. */
    @Synchronized
    fun translateAuto(text: String, preferred: Direction): TranslationResult {
        val first = defaultEntry(text, preferred)
        val other = if (preferred == Direction.ENGLISH_TO_KARBI) Direction.KARBI_TO_ENGLISH
            else Direction.ENGLISH_TO_KARBI
        val direction = if (first == null && defaultEntry(text, other)?.has("text") == true) other else preferred
        return translate(text, direction)
    }

    @Synchronized
    fun translate(text: String, direction: Direction = Direction.ENGLISH_TO_KARBI): TranslationResult {
        require(text.isNotBlank()) { "Enter nonempty text" }
        val entry = defaultEntry(text, direction)
        val id = UUID.randomUUID().toString()
        val result = if (entry != null && entry.has("text")) {
            TranslationResult(id, text, direction, "DEFAULT", entry.getString("status"),
                translation = entry.getString("text"))
        } else {
            TranslationResult(id, text, direction, "DEFAULT", "insufficient_data",
                message = failure, canUseLastOption = true)
        }
        pending = if (result.canUseLastOption) result else null
        return result
    }

    /** Only call on an explicit user tap. A request can be retried once. */
    @Synchronized
    fun useLastOption(requestId: String): TranslationResult {
        val original = pending
        require(original != null && original.requestId == requestId) { "No eligible default failure for this request" }
        pending = null
        val draft = if (original.direction == Direction.ENGLISH_TO_KARBI)
            fallback.optJSONObject(norm(original.input)) else null
        val trace = draft?.optJSONArray("trace")
        val text = draft?.optString("text")?.trim()
        val result = if (!text.isNullOrEmpty() && trace != null && trace.length() > 0 &&
            (0 until trace.length()).all { trace.optJSONObject(it)?.length()?.let { n -> n > 0 } == true }) {
            original.copy(pipeline = "LAST_OPTION", status = "experimental_unverified",
                translation = text, message = "", canUseLastOption = false,
                disclaimer = warning, explanation = trace.toString(2), reviewRequired = true)
        } else original.copy(pipeline = "LAST_OPTION", status = "insufficient_data",
            canUseLastOption = false)

        if (result.reviewRequired && pendingFile != null) {
            try {
                val record = JSONObject().put("request_id",result.requestId).put("input",result.input)
                    .put("direction",result.direction.key).put("pipeline",result.pipeline)
                    .put("status",result.status).put("translation",result.translation)
                    .put("disclaimer",result.disclaimer).put("explanation",JSONArray(result.explanation!!))
                    .put("review_status","pending").put("training_approved",false)
                pendingFile.appendText(record.toString() + "\n", Charsets.UTF_8)
            } catch (_: java.io.IOException) {
                // The translation remains a draft even if the optional local review log fails.
                return result.copy(message = "Could not save pending review locally.")
            }
        }
        return result
    }
}
