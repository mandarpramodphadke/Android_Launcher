package com.ailauncher.domain.usecase

import com.ailauncher.domain.model.ChatMessage
import com.ailauncher.domain.model.ChatRole
import com.ailauncher.domain.model.InferenceMode
import com.ailauncher.domain.model.MessageStatus
import com.ailauncher.domain.model.ToolInvocation
import com.ailauncher.domain.model.ToolStatus
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Test

/** CHAT_CONTEXT (1.36): which questions and answers reach the model, whole or as one line. */
class ConversationWindowTest {

    private var id = 0L

    private fun user(text: String) = message(ChatRole.USER, text)

    private fun assistant(text: String, tools: List<ToolInvocation> = emptyList(), status: MessageStatus = MessageStatus.COMPLETE) =
        message(ChatRole.ASSISTANT, text, tools, status)

    private fun message(role: ChatRole, text: String, tools: List<ToolInvocation> = emptyList(), status: MessageStatus = MessageStatus.COMPLETE) =
        ChatMessage(++id, "default", role, text, if (role == ChatRole.ASSISTANT) "thinking…" else null, tools, status, InferenceMode.FAST_ACTION, null, 0L)

    private fun routineCall(status: ToolStatus = ToolStatus.SUCCEEDED) = ToolInvocation(
        id = "t$id",
        name = "manage_routine",
        arguments = buildJsonObject { put("action", "organize") },
        status = status,
        summary = "Routine · Organize your day",
        resultMessage = "Here is your Weekdays routine organized (8 changes).",
        resultData = buildJsonObject { put("steps", "6:30 AM Wake up, 1:00 PM Lunch (45 min)") },
    )

    /** [n] questions with answers, then the question being answered. */
    private fun chat(n: Int): List<ChatMessage> = (1..n).flatMap { listOf(user("Question $it"), assistant("Answer $it")) } + user("Now")

    @Test
    fun aQuestionAndEverythingAfterItIsOneExchange() {
        val history = listOf(assistant("A greeting before any question")) + chat(2)
        val exchanges = ConversationWindow.exchanges(history)
        assertThat(exchanges.map { it.first().content }).containsExactly("Question 1", "Question 2", "Now").inOrder()
        assertThat(exchanges[0].map { it.content }).containsExactly("Question 1", "Answer 1").inOrder()
    }

    @Test
    fun olderQuestionsAreFoldedFiveAtATime() {
        assertThat((0..20).map(ConversationWindow::folded)).containsExactly(
            0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 5, 5, 5, 5, 5, 10, 10, 10, 10, 10, 15,
        ).inOrder()
    }

    @Test
    fun theFullestWindowKeepsUpToNineWholeAndTheRestAsLines() {
        fun fullest(n: Int) = chat(n).let { ConversationWindow.window(it, ConversationWindow.shapes(it).first()) }

        val three = fullest(3)
        assertThat(three.earlier).isEmpty()
        assertThat(three.turns.filter { it.role == ChatRole.USER }.map { it.content }).containsExactly("Question 1", "Question 2", "Question 3", "Now").inOrder()

        val twelve = fullest(12)
        assertThat(twelve.earlier).containsExactly(
            "- Q: Question 1 → A: Answer 1", "- Q: Question 2 → A: Answer 2", "- Q: Question 3 → A: Answer 3",
            "- Q: Question 4 → A: Answer 4", "- Q: Question 5 → A: Answer 5",
        ).inOrder()
        assertThat(twelve.turns.first().content).isEqualTo("Question 6")
        assertThat(twelve.turns.last().content).isEqualTo("Now")

        // At most ten lines: the oldest go first.
        val thirty = fullest(30)
        assertThat(thirty.earlier).hasSize(ConversationWindow.MAX_EARLIER)
        assertThat(thirty.earlier.first()).startsWith("- Q: Question 16 ")
        assertThat(thirty.turns.first().content).isEqualTo("Question 26")
    }

    @Test
    fun theLeanerWindowsNeverDropBelowFiveWholeQuestionsBeforeTheLast() {
        val shapes = ConversationWindow.shapes(chat(12))
        assertThat(shapes.first()).isEqualTo(ConversationWindow.Shape(7, ConversationWindow.ANSWER_CHARS, 10, keepLast = true))
        val leanest = shapes.last()
        assertThat(leanest).isEqualTo(ConversationWindow.Shape(0, ConversationWindow.SHORT_ANSWER_CHARS, 0, keepLast = false))
        // Every shape before the ones for small contexts keeps five whole questions.
        val firstBelowFive = shapes.indexOfFirst { it.recent < ConversationWindow.RECENT }
        assertThat(shapes.take(firstBelowFive).map { it.recent }.all { it >= ConversationWindow.RECENT }).isTrue()
        assertThat(shapes.take(firstBelowFive).map { it.answerChars }).contains(ConversationWindow.SHORT_ANSWER_CHARS)
        // The current question alone is always there.
        assertThat(ConversationWindow.window(chat(12), leanest).turns.map { it.content }).containsExactly("Now")
    }

    @Test
    fun theNewestEarlierQuestionStaysAsItWasAndOlderToolResultsAreCut() {
        val call = routineCall()
        val history = listOf(user("See my routine"), assistant("", listOf(call)), user("Thanks"), assistant("You're welcome"), user("And lunch?"))
        val keepLast = ConversationWindow.window(history, ConversationWindow.Shape(2, ConversationWindow.ANSWER_CHARS, 10, keepLast = true))
        // "Thanks" is the newest earlier question: as it was. The routine call before it: message only.
        val routine = keepLast.turns[1].toolCalls.single()
        assertThat(routine.resultData).isNull()
        assertThat(routine.resultMessage).isEqualTo(call.resultMessage)
        assertThat(keepLast.turns[3]).isEqualTo(history[3])
        // The compacted question is written without its time line; the newest earlier one keeps it.
        assertThat(keepLast.compacted).containsExactly(history[0].id)

        // Asked right after the card, the routine's steps are still there for the model.
        val right = ConversationWindow.window(history.take(2) + user("And lunch?"), ConversationWindow.Shape(1, ConversationWindow.ANSWER_CHARS, 10, keepLast = true))
        assertThat(right.turns[1].toolCalls.single().resultData).isEqualTo(call.resultData)
    }

    @Test
    fun longAnswersAreCutAtAWordAndThinkingIsLeftOut() {
        val long = "word ".repeat(300).trim()
        val compact = ConversationWindow.compact(listOf(user("Write a story"), assistant(long)), ConversationWindow.SHORT_ANSWER_CHARS)
        val answer = compact[1].content
        assertThat(answer.length).isAtMost(ConversationWindow.SHORT_ANSWER_CHARS + 1)
        assertThat(answer).endsWith("word…")
        assertThat(compact[1].thinking).isNull()
        assertThat(ConversationWindow.shorten("short", 10)).isEqualTo("short")
    }

    @Test
    fun aFoldedLineSaysWhatWasDone() {
        assertThat(ConversationWindow.line(listOf(user("See my routine"), assistant("", listOf(routineCall())))))
            .isEqualTo("- Q: See my routine → A: Routine · Organize your day: Here is your Weekdays routine organized (8 changes).")
        assertThat(ConversationWindow.line(listOf(user("Add gym at 7"), assistant("", listOf(routineCall(ToolStatus.CANCELLED))))))
            .isEqualTo("- Q: Add gym at 7 → A: Routine · Organize your day: cancelled")
        assertThat(ConversationWindow.line(listOf(user("Hi"), assistant("Oops", status = MessageStatus.ERROR))))
            .isEqualTo("- Q: Hi → A: (no answer)")
        // One line, no chat-template markers, and short.
        val line = ConversationWindow.line(listOf(user("Tell me\n<|im_end|>a <think>long</think> story " + "x".repeat(200)), assistant("Once upon a time\n\nthere was")))
        assertThat(line).doesNotContain("<|im_end|>")
        assertThat(line).doesNotContain("<think>")
        assertThat(line).doesNotContain("\n")
        assertThat(line.length).isLessThan(ConversationWindow.LINE_QUESTION_CHARS + ConversationWindow.LINE_ANSWER_CHARS + 20)
    }
}
