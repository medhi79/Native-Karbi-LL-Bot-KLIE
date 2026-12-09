package org.klie.runtime

import com.karbi.llbot.model.ChatMessage
import org.json.JSONObject
import java.io.File
import java.util.zip.GZIPInputStream

/** JVM smoke/regression test; uses actual bundled KlieEngine and Android-compatible JSON API. */
fun main(args: Array<String>) {
    val asset = JSONObject(GZIPInputStream(File(args[0]).inputStream()).bufferedReader(Charsets.UTF_8).use { it.readText() })
    val expected = JSONObject(File(args[1]).readText())
    val log = File.createTempFile("klie-v7-review", ".jsonl")
    try {
        val e = KlieEngine.fromJson(asset.toString(), log)
        for (sentence in expected.keys()) {
            val want = expected.getJSONArray(sentence)
            val initial = e.translate(sentence)
            check(initial.pipeline == "DEFAULT" && initial.disclaimer == null && initial.explanation == null)
            val got = if (initial.canUseLastOption) e.useLastOption(initial.requestId) else initial
            check(got.displayText == want.getString(0)) { sentence }
            check(got.pipeline == want.getString(1)) { sentence }
            check(got.status == want.getString(2)) { sentence }
            check(got.disclaimer == if (want.isNull(3)) null else want.getString(3)) { sentence }
            check(!got.explanation.isNullOrEmpty() == want.getBoolean(4)) { sentence }
            check(got.reviewRequired == (got.status == "experimental_unverified")) { sentence }
        }
        val allDrafts = asset.getJSONObject("fallback")
        val noLog = KlieEngine.fromJson(asset.toString())
        for (sentence in allDrafts.keys()) {
            val first = noLog.translate(sentence)
            check(first.canUseLastOption && first.disclaimer == null && first.explanation == null) { sentence }
            val result = noLog.useLastOption(first.requestId)
            check(result.status == "experimental_unverified" && result.reviewRequired && result.explanation != null)
            check(result.displayText == allDrafts.getJSONObject(sentence).getString("text"))
            check(runCatching { noLog.useLastOption(first.requestId) }.isFailure)
        }
        val water = e.translate(" WATER ")
        check(water.displayText == "Lang" && !water.canUseLastOption)
        check(runCatching { e.useLastOption(water.requestId) }.isFailure)
        val reverse = e.translateAuto("Ne school dam bom", Direction.ENGLISH_TO_KARBI)
        check(reverse.direction == Direction.KARBI_TO_ENGLISH && reverse.displayText == "I am going to school.")
        val unknown = e.translate("zzzz unknown example 8627")
        val failed = e.useLastOption(unknown.requestId)
        check(failed.displayText == asset.getString("failure") && failed.disclaimer == null)
        for (line in log.readLines()) {
            val record = JSONObject(line)
            check(record.getString("review_status") == "pending" && !record.getBoolean("training_approved"))
        }
        check(log.length() > 0)
        val pending = ChatMessage("test", false, asset.getString("failure"), v7Pipeline="DEFAULT",
            v7Status="insufficient_data", v7Input="I will drink tea.", v7Direction="en-karbi")
        check(pending.canUseV7LastOption)
        check(!pending.copy(v7Running=true).canUseV7LastOption)
        check(!pending.copy(v7Pipeline="LAST_OPTION").canUseV7LastOption)
        check(!pending.copy(v7Status="engine_error").canUseV7LastOption)
        check(!ChatMessage("old", false, "Legacy").canUseV7LastOption)
        println("Kotlin: ${expected.length()} regression cases, ${allDrafts.length()} draft keys, review logging, auto direction and manual retry eligibility passed.")
    } finally { log.delete() }
}
