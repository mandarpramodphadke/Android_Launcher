package com.ailauncher.domain.usecase

import com.ailauncher.domain.model.ChatMessage
import com.ailauncher.domain.model.ChatRole
import com.ailauncher.domain.model.MessageStatus
import com.ailauncher.domain.model.ToolInvocation
import com.ailauncher.domain.model.ToolStatus

/**
 * CHAT_CONTEXT (1.36): which part of the conversation the model sees, so a follow-up ("what about
 * weekends?") knows what it follows.
 *
 * - The question being answered, and what was done for it so far, goes in as it is.
 * - The [RECENT] questions before it always go in with their answers ("send 5 questions"), and up
 *   to four more until the next fold. The newest of them stays as it was, for "and when is lunch?"
 *   right after a routine card or "make it shorter" after a long answer. The others are compacted:
 *   no time line, the tool results cut to their message (the answer already says what mattered)
 *   and long answers to their start ([compact]).
 * - Older questions are folded, [FOLD] at a time, into one line each ("Q: … → A: …"), at most
 *   [MAX_EARLIER] of them, before the oldest whole question.
 *
 * Folding five at a time, and rendering a compacted question the same way every time, keeps each
 * prompt the start of the next one up to the newest earlier question, so the model's prompt cache
 * still holds it. [shapes] lists the windows from fullest to leanest (shorter answers and fewer
 * lines before fewer whole questions); the agent sends the first that leaves room for the reply.
 */
object ConversationWindow {
    const val RECENT = 5
    const val FOLD = 5
    const val MAX_EARLIER = 10

    /** Lines kept when all of them don't fit. */
    const val FEW_EARLIER = 3

    /** Older answers in the prompt: cut at about this many characters (a long one keeps its start). */
    const val ANSWER_CHARS = 600
    const val SHORT_ANSWER_CHARS = 200
    const val QUESTION_CHARS = 1_000
    const val SHORT_QUESTION_CHARS = 300
    const val RESULT_CHARS = 300
    const val LINE_QUESTION_CHARS = 80
    const val LINE_ANSWER_CHARS = 100

    /**
     * [recent] earlier questions in whole, their answers cut at [answerChars], at most [earlier]
     * older ones as lines, and whether the newest earlier one stays as it was ([keepLast]).
     */
    data class Shape(val recent: Int, val answerChars: Int, val earlier: Int, val keepLast: Boolean)

    /**
     * The prompt's conversation: [earlier] lines, then [turns] (whole questions, then the current
     * one). The questions in [compacted] (message ids) are written without their time line.
     */
    data class Window(val earlier: List<String>, val turns: List<ChatMessage>, val compacted: Set<Long> = emptySet())

    /** Each question with everything after it until the next one; anything before the first question is left out. */
    fun exchanges(history: List<ChatMessage>): List<List<ChatMessage>> {
        val exchanges = mutableListOf<MutableList<ChatMessage>>()
        for (message in history) {
            if (message.role == ChatRole.USER) exchanges += mutableListOf(message) else exchanges.lastOrNull()?.add(message)
        }
        return exchanges
    }

    /** Questions folded into lines after [previous] earlier ones: none up to 9, then 5 at a time (5–9 stay whole). */
    fun folded(previous: Int): Int = if (previous < RECENT + FOLD) 0 else (previous - RECENT) / FOLD * FOLD

    /** The windows to try for [history], fullest first; the last is the current question alone. */
    fun shapes(history: List<ChatMessage>): List<Shape> {
        val previous = (exchanges(history).size - 1).coerceAtLeast(0)
        val whole = previous - folded(previous)
        val keep = minOf(previous, RECENT)
        return buildList {
            // The block since the last fold, shortened before it gets smaller (a smaller one slides every turn).
            add(Shape(whole, ANSWER_CHARS, MAX_EARLIER, keepLast = true))
            add(Shape(whole, SHORT_ANSWER_CHARS, MAX_EARLIER, keepLast = true))
            add(Shape(whole, SHORT_ANSWER_CHARS, FEW_EARLIER, keepLast = true))
            for (recent in whole - 1 downTo keep) add(Shape(recent, SHORT_ANSWER_CHARS, FEW_EARLIER, keepLast = true))
            add(Shape(keep, SHORT_ANSWER_CHARS, FEW_EARLIER, keepLast = false))
            add(Shape(keep, SHORT_ANSWER_CHARS, 0, keepLast = false))
            // Fewer than five whole questions only when even that doesn't fit (small contexts).
            for (recent in keep - 1 downTo 0) {
                add(Shape(recent, SHORT_ANSWER_CHARS, 2, keepLast = false))
                add(Shape(recent, SHORT_ANSWER_CHARS, 1, keepLast = false))
            }
            add(Shape(0, SHORT_ANSWER_CHARS, 0, keepLast = false))
        }.distinct()
    }

    fun window(history: List<ChatMessage>, shape: Shape): Window {
        val all = exchanges(history)
        if (all.isEmpty()) return Window(emptyList(), history)
        val previous = all.dropLast(1)
        val whole = previous.takeLast(shape.recent)
        val older = previous.dropLast(whole.size)
        val compacted = mutableSetOf<Long>()
        val turns = whole.flatMapIndexed { index, exchange ->
            if (shape.keepLast && index == whole.lastIndex) {
                exchange
            } else {
                compacted += exchange.first().id
                compact(exchange, shape.answerChars)
            }
        } + all.last()
        return Window(older.takeLast(shape.earlier).map(::line), turns, compacted)
    }

    /** An earlier question and its answer, shortened; thinking is left out (the prompt drops it anyway). */
    fun compact(exchange: List<ChatMessage>, answerChars: Int): List<ChatMessage> {
        val questionChars = if (answerChars >= ANSWER_CHARS) QUESTION_CHARS else SHORT_QUESTION_CHARS
        return exchange.map { m ->
            when (m.role) {
                ChatRole.USER -> m.copy(content = shorten(m.content, questionChars))
                ChatRole.ASSISTANT -> m.copy(
                    content = shorten(m.content, answerChars),
                    thinking = null,
                    toolCalls = m.toolCalls.map(::brief),
                )
                ChatRole.TOOL -> m
            }
        }
    }

    /** A tool call without its data: the prompt then says its status and message only. */
    private fun brief(call: ToolInvocation) = call.copy(resultData = null, resultMessage = call.resultMessage?.let { shorten(it, RESULT_CHARS) })

    /** One line for a folded question: "Q: What's my routine? → A: Routine · Weekdays: 9 steps". */
    fun line(exchange: List<ChatMessage>): String {
        val question = oneLine(exchange.first().content, LINE_QUESTION_CHARS)
        val replies = exchange.drop(1).filter { it.role == ChatRole.ASSISTANT && it.status != MessageStatus.ERROR }
        val answer = replies.lastOrNull { it.content.isNotBlank() }?.content
            ?: replies.flatMap { it.toolCalls }.joinToString("; ", transform = ::outcome).takeIf { it.isNotBlank() }
            ?: "(no answer)"
        return "- Q: $question → A: ${oneLine(answer, LINE_ANSWER_CHARS)}"
    }

    private fun outcome(call: ToolInvocation): String {
        val what = call.summary.ifBlank { call.name }
        return when (call.status) {
            ToolStatus.SUCCEEDED -> call.resultMessage?.takeIf { it.isNotBlank() }?.let { "$what: $it" } ?: "$what: done"
            ToolStatus.FAILED -> "$what: failed${call.resultMessage?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()}"
            ToolStatus.CANCELLED -> "$what: cancelled"
            ToolStatus.AWAITING_CONFIRMATION -> "$what: not confirmed"
            ToolStatus.RUNNING -> what
        }
    }

    /** [text] on one line without chat-template markers, cut at about [max] characters. */
    private fun oneLine(text: String, max: Int): String = shorten(MARKERS.replace(text, " ").replace(SPACES, " ").trim(), max)

    /** [text] cut at a word near [max] characters, with "…"; unchanged when it is shorter. */
    fun shorten(text: String, max: Int): String {
        if (text.length <= max) return text
        val cut = text.lastIndexOf(' ', max).takeIf { it > max * 2 / 3 } ?: max
        return text.take(cut).trimEnd(' ', ',', ';', ':', '.', '-') + "…"
    }

    private val MARKERS = Regex("""<\|[^|>]*\|>|</?think>|</?tool_call>|</?tool_response>""")
    private val SPACES = Regex("""\s+""")
}
