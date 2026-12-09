package com.karbi.llbot.ui

import java.net.URLEncoder

/** Only the user's explicit suggestion is included; no chat history or device data. */
object FeedbackEmail {
    const val RECIPIENT = "klie.app.feedback@zohomail.com"
    const val SUBJECT = "klie ll-bot"

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    fun mailto(message: String): String {
        require(message.isNotBlank()) { "Feedback cannot be empty." }
        return "mailto:$RECIPIENT?subject=${encode(SUBJECT)}&body=${encode(message.trim())}"
    }
}
