import com.karbi.llbot.ui.FeedbackEmail
import java.net.URI
import java.net.URLDecoder

fun main() {
    val draft = "  Karbi correction: Ne & nang + 100%? #1\nঅসমীয়া apostrophe '  "
    val uri = URI(FeedbackEmail.mailto(draft))
    check(uri.scheme == "mailto")
    check(uri.rawSchemeSpecificPart.substringBefore("?") == "klie.app.feedback@zohomail.com")
    val params = uri.rawSchemeSpecificPart.substringAfter("?").split("&").associate {
        val (key, value) = it.split("=", limit = 2)
        key to URLDecoder.decode(value, "UTF-8")
    }
    check(params == mapOf("subject" to "klie ll-bot", "body" to draft.trim()))
    check(uri.rawFragment == null)
    check(runCatching { FeedbackEmail.mailto(" \n ") }.isFailure)
    val injection = FeedbackEmail.mailto("hello&bcc=someone@example.com")
    check(injection.count { it == '&' } == 1)
    println("PASS: recipient, exact subject, multilingual multiline body, blank rejection, query escaping")
}
