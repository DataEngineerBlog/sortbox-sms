package com.sortbox.sms.domain.classifier

import java.util.Locale

/**
 * 100% offline contextual quick-reply suggestions for personal SMS threads.
 */
object QuickReplyGenerator {

    fun suggest(lastIncomingBody: String?): List<String> {
        if (lastIncomingBody.isNullOrBlank()) return emptyList()
        val lower = lastIncomingBody.lowercase(Locale.US)
        return when {
            lower.contains("where are you") || lower.contains("reached") || lower.contains("on the way") ->
                listOf("On my way!", "Just reached", "In 10 mins", "Call me")
            lower.contains("call") ->
                listOf("Sure, calling now", "Busy, call later", "In a meeting", "Can we text?")
            lower.contains("thank") ->
                listOf("You're welcome!", "Anytime!", "No problem 😊")
            lower.contains("happy birthday") || lower.contains("congrat") ->
                listOf("Thank you so much!", "Thanks a lot! 😊", "Really appreciate it!")
            lower.contains("?") ->
                listOf("Yes", "No", "Sure, sounds good!", "Let me check")
            lower.contains("ok") || lower.contains("fine") || lower.contains("done") ->
                listOf("Thanks!", "Great!", "Got it 👍")
            else ->
                listOf("Got it!", "Thanks!", "OK", "On my way")
        }
    }
}
