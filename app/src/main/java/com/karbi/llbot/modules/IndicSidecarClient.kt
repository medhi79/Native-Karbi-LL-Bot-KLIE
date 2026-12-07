package com.karbi.llbot.modules

import android.content.Context
import com.karbi.llbot.data.KarbiRepository
import com.karbi.llbot.model.SideLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class IndicSidecarClient(private val context: Context, private val repo: KarbiRepository) {

    private val offlineAssamese: Map<String, String> by lazy {
        val map = LinkedHashMap<String, String>()
        runCatching {
            val raw = context.assets.open("offline_assamese.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k, "").trim()
                if (k.isNotBlank() && v.isNotBlank()) map[k.lowercase()] = v
            }
        }
        for (s in repo.verifiedSentences) {
            val en = s.english.trim().lowercase().trimEnd('.', '!', '?').trim()
            val asm = s.assamese.trim()
            if (en.isNotEmpty() && asm.isNotEmpty() && !map.containsKey(en)) {
                map[en] = asm
            }
        }
        for (e in repo.tier1Lexicon) {
            val en = e.english.trim().lowercase()
            val asm = e.assamese.trim()
            if (en.isNotEmpty() && asm.isNotEmpty() && !map.containsKey(en)) {
                map[en] = asm
            }
        }
        map
    }

    suspend fun translate(englishText: String, lang: SideLanguage, apiUrl: String): String? {
        if (lang == SideLanguage.OFF) return null
        val norm = englishText.trim().lowercase().trimEnd('.', '!', '?').trim()

        if (lang == SideLanguage.ASSAMESE) {
            offlineAssamese[norm]?.let { return it }
        }

        val cleanUrl = apiUrl.trim()
        if (cleanUrl.isBlank()) {
            return "Set IndicTrans2 Colab URL in Side Language settings"
        }

        return withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
                val payload = JSONObject().apply {
                    put("text", englishText)
                    put("tgt_lang", lang.code)
                }.toString()
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    JSONObject(body).optString("translation", "").takeIf { it.isNotBlank() }
                } else {
                    "Colab server error (${conn.responseCode})"
                }
            }.getOrElse { "Colab server unreachable" }
        }
    }
}
