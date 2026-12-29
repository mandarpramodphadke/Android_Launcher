package com.ailauncher.domain.ai

import kotlin.math.ceil

/**
 * CHAT_CONTEXT (1.36): how many Qwen3 tokens a piece of prompt is, without the tokenizer.
 *
 * Measured with Qwen3's own tokenizer on this app's prompts (system prompt, tool schemas, tool
 * results, answers, Hindi and Marathi text): plain ASCII text and JSON run 3.2 to 3.9 characters a
 * token, but every digit is a token of its own (times and dates are dense) and a character outside
 * ASCII (“quotes”, ·, Devanagari) is about one and a half. This count was never below the real one
 * on any of them (1.02 to 1.42 times it). The old `length / 3` came to 0.80 times the real count
 * for a routine's steps, so a reply could run out of room.
 */
object TokenEstimate {

    private const val CHARS_PER_TOKEN = 3.2
    private const val TOKENS_PER_OTHER_CHAR = 1.5

    fun of(text: String): Int {
        var plain = 0
        var digits = 0
        var other = 0
        for (c in text) {
            when {
                c in '0'..'9' -> digits++
                c.code < 128 -> plain++
                else -> other++
            }
        }
        return ceil(plain / CHARS_PER_TOKEN + digits + other * TOKENS_PER_OTHER_CHAR).toInt()
    }
}
