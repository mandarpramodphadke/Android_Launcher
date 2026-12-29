package com.ailauncher.domain.ai

import com.ailauncher.domain.usecase.ChatAgentConversationTest
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/**
 * CHAT_CONTEXT (1.36): the estimate against counts from Qwen3's own tokenizer (tokenizer.json of
 * Qwen3-1.7B, measured once for these exact strings). It must never count fewer tokens than the
 * model, or a reply could run out of room; and not many more, or earlier questions are left out.
 */
class TokenEstimateTest {

    private val measured = mapOf(
        "Your weekday routine looks good. You have breakfast at 7:00 AM, work from 9:00 AM to 1:00 PM, lunch at 1:00 PM and work " +
            "again until 5:45 PM. I added study at 6:45 PM and dinner at 8:00 PM, so the evening is not empty." to 79,
        "Boiling water reaches 212 degrees Fahrenheit at sea level. At higher altitudes the boiling point drops, because the air " +
            "pressure is lower, so water boils at around 203 °F in a city like Denver. When you cook pasta in the mountains it takes a " +
            "little longer." to 60,
        "Remind me to call Aai at 7 pm — and add “Gym” at 6:30 AM to my weekday routine, धन्यवाद!" to 39,
        "मला उद्या सकाळी सात वाजता उठव आणि व्यायामाची आठवण करून दे." to 56,
        ChatAgentConversationTest.ORGANIZED_JSON to 312,
        "[Earlier in this chat, oldest first:\n- Q: Question 1: what is a good name for a pet goldfish number 1? → A: Answer 1: " +
            "Bubbles is a lovely name for a small, cheerful goldfish that likes to swim…]" to 56,
        """{"status": "success", "message": "Here is your Weekdays routine organized (8 changes). Nothing is saved until you tap Apply."}""" to 30,
    )

    @Test
    fun neverBelowTheModelsCountAndNotFarAbove() {
        measured.forEach { (text, real) ->
            val estimate = TokenEstimate.of(text)
            assertWithMessage(text.take(40)).that(estimate).isAtLeast(real)
            assertWithMessage(text.take(40)).that(estimate.toDouble()).isAtMost(real * 1.45)
        }
    }

    @Test
    fun theOldGuessUndercountedARoutinesSteps() {
        // length / 3, what 1.35 used: 248 for 312 real tokens.
        val json = ChatAgentConversationTest.ORGANIZED_JSON
        assertWithMessage("old").that(json.length / 3).isLessThan(312)
        assertWithMessage("new").that(TokenEstimate.of(json)).isAtLeast(312)
    }
}
