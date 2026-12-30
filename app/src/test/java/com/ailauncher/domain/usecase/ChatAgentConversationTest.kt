package com.ailauncher.domain.usecase

import com.ailauncher.domain.action.ActionExecutor
import com.ailauncher.domain.action.ActionResult
import com.ailauncher.domain.ai.LlmEngine
import com.ailauncher.domain.ai.RoutineAction
import com.ailauncher.domain.ai.TokenEstimate
import com.ailauncher.domain.ai.ToolCommand
import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.model.AssistantFeatures
import com.ailauncher.domain.model.ChatFormat
import com.ailauncher.domain.model.ChatMessage
import com.ailauncher.domain.model.ChatRole
import com.ailauncher.domain.model.CustomFolder
import com.ailauncher.domain.model.EngineState
import com.ailauncher.domain.model.FolderAccent
import com.ailauncher.domain.model.FolderRule
import com.ailauncher.domain.model.GenerationEvent
import com.ailauncher.domain.model.GenerationParams
import com.ailauncher.domain.model.GenerationStats
import com.ailauncher.domain.model.InferenceMode
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.LlmException
import com.ailauncher.domain.model.LlmPriority
import com.ailauncher.domain.model.ModelConfig
import com.ailauncher.domain.model.StopReason
import com.ailauncher.domain.model.ToolInvocation
import com.ailauncher.domain.repository.ChatRepository
import com.ailauncher.domain.repository.FolderRepository
import com.ailauncher.domain.repository.SettingsRepository
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Test

/**
 * CHAT_CONTEXT (1.36): the real agent with a scripted model, for the owner's report: "See my
 * routine and check if anything is missing", then "what about weekends" didn't consider the first.
 */
class ChatAgentConversationTest {

    /** What organizing returned on the owner's kind of routine: about 310 real tokens of steps. */
    private val organizedData = Json.parseToJsonElement(ORGANIZED_JSON) as JsonObject
    private val organizedMessage = "Here is your Weekdays routine organized (8 changes). Nothing is saved until you tap Apply."

    private val full = AssistantFeatures(
        betterAnswers = true, aiCore = true, dailyAssistant = true, actions = true, routine = true, detailedCategories = true, chatContext = true,
    )

    @Test
    fun theOwnersTwoMessagesAreWorkedOutOnThePhone() = runBlocking {
        val run = Run(contextSize = 4096)
        run.agent.send("See my routine and check if anything is missing", InferenceMode.FAST_ACTION).join()
        run.agent.send("what about weekends", InferenceMode.FAST_ACTION).join()

        assertThat(run.commands).containsExactly(
            ToolCommand.ManageRoutine(RoutineAction.ORGANIZE),
            ToolCommand.ManageRoutine(RoutineAction.ORGANIZE, DayRoutineRules.WEEKEND),
        ).inOrder()
        assertThat(run.llm.prompts).isEmpty()
        // A third message about something else is not a follow-up any more.
        run.agent.send("open spotify", InferenceMode.FAST_ACTION).join()
        run.agent.send("what about weekends", InferenceMode.FAST_ACTION).join()
        assertThat(run.commands.filterIsInstance<ToolCommand.ManageRoutine>()).hasSize(2)
    }

    @Test
    fun theModelsFollowUpSeesTheRoutineItJustShowed() = runBlocking {
        val run = Run(contextSize = 4096)
        run.agent.send("See my routine and check if anything is missing", InferenceMode.FAST_ACTION).join()
        run.agent.send("Is lunch long enough there?", InferenceMode.FAST_ACTION).join()

        val prompt = run.llm.prompts.single()
        assertThat(prompt).contains("See my routine and check if anything is missing")
        // The newest earlier question stays whole: the steps it showed are there.
        assertThat(prompt).contains("1:00 PM Lunch (45 min)")
        assertThat(run.fits(prompt)).isTrue()
    }

    @Test
    fun beforeThisTheFirstQuestionWasDroppedAtTheSameSize() = runBlocking {
        // The 1.35 behaviour, kept behind the switch: the model answered the first question with
        // the routine's steps and a summary, and the next prompt had no room left for any of it.
        val first = "Go over how my days look and tell me if anything is missing"
        val next = "Is the lunch break long enough?"
        val run = Run(contextSize = 4096, features = full.copy(chatContext = false), outputs = listOf(ROUTINE_CALL, LONG_ROUTINE_ANSWER, "Yes."))
        run.agent.send(first, InferenceMode.FAST_ACTION).join()
        run.agent.send(next, InferenceMode.FAST_ACTION).join()
        assertThat(run.llm.prompts).hasSize(3)
        assertThat(run.llm.prompts.last()).contains(next)
        assertThat(run.llm.prompts.last()).doesNotContain(first)

        val now = Run(contextSize = 4096, outputs = listOf(ROUTINE_CALL, LONG_ROUTINE_ANSWER, "Yes."))
        now.agent.send(first, InferenceMode.FAST_ACTION).join()
        now.agent.send(next, InferenceMode.FAST_ACTION).join()
        assertThat(now.llm.prompts).hasSize(3)
        val prompt = now.llm.prompts.last()
        assertThat(prompt).contains(first)
        assertThat(prompt).contains("\"name\": \"manage_routine\"")
        // The newest earlier question stays as it was: its tool result (the steps) too.
        assertThat(prompt).contains("1:00 PM Lunch (45 min)")
        assertThat(prompt).contains(LONG_ROUTINE_ANSWER.take(60))
        assertThat(now.fits(prompt)).isTrue()
    }

    @Test
    fun theLastFiveQuestionsAlwaysGoInAndOlderOnesAreFolded() = runBlocking {
        val run = Run(contextSize = 4096)
        repeat(13) { i -> run.agent.send(question(i + 1), InferenceMode.FAST_ACTION).join() }
        assertThat(run.llm.prompts).hasSize(13)

        run.llm.prompts.forEachIndexed { index, prompt ->
            val (lines, whole) = shape(prompt)
            val earlier = index // questions before this one
            // At least five earlier questions in whole (all of them while there are fewer), and the
            // folded lines run straight into them: nothing in between is lost.
            assertWithMessage("prompt ${index + 1}").that(whole.size - 1).isAtLeast(minOf(earlier, ConversationWindow.RECENT))
            if (lines.isNotEmpty()) assertWithMessage("prompt ${index + 1}").that(lines.last() + 1).isEqualTo(whole.first())
            assertWithMessage("prompt ${index + 1}").that(whole.last()).isEqualTo(index + 1)
            assertWithMessage("prompt ${index + 1}").that(run.fits(prompt)).isTrue()
        }
        // Up to the first fold every question is whole; then five become lines.
        assertThat(shape(run.llm.prompts[9])).isEqualTo(emptyList<Int>() to (1..10).toList())
        assertThat(shape(run.llm.prompts[10]).first).containsExactly(1, 2, 3, 4, 5).inOrder()
        // The newest earlier answer is there as it was; the older ones are compacted (no time line).
        val prompt = run.llm.prompts.last()
        assertThat(prompt).contains(answer(12))
        assertThat(Regex("""\[Local time""").findAll(prompt.substringAfterLast("</tools>")).count()).isEqualTo(2)
    }

    @Test
    fun betweenFoldsEachPromptStartsWithTheLastOne() = runBlocking {
        // So the model's prompt cache still holds the last prompt up to its newest earlier question
        // (which is compacted now): only that one, the last answer and the new question are new.
        val run = Run(contextSize = 4096, shortAnswers = true)
        repeat(14) { i -> run.agent.send(question(i + 1), InferenceMode.FAST_ACTION).join() }
        (11..13).forEach { n ->
            val last = run.llm.prompts[n - 1]
            val next = run.llm.prompts[n]
            val kept = last.substringBefore("<|im_start|>user\n${question(n - 1)}")
            assertWithMessage("prompt ${n + 1}").that(next).startsWith(kept)
            assertWithMessage("prompt ${n + 1}").that(kept).contains("Earlier in this chat")
        }
    }

    @Test
    fun reasoningModeNowKeepsEarlierQuestions() = runBlocking {
        val run = Run(contextSize = 4096)
        run.agent.send(question(1), InferenceMode.FAST_ACTION).join()
        run.agent.send("Why?", InferenceMode.REASONING).join()
        val prompt = run.llm.prompts.last()
        assertThat(prompt).contains(question(1))
        assertThat(prompt).contains(answer(1))
        // At least a quarter of the context is left for thinking and the answer.
        assertThat(run.llm.params.last().maxTokens).isAtLeast(1024)
    }

    @Test
    fun aSmallContextKeepsWhatFitsAndStillLeavesRoomForTheReply() = runBlocking {
        val run = Run(contextSize = 2048)
        run.agent.send("See my routine and check if anything is missing", InferenceMode.FAST_ACTION).join()
        repeat(3) { i -> run.agent.send(question(i + 1), InferenceMode.FAST_ACTION).join() }
        run.llm.prompts.forEach { prompt -> assertThat(run.fits(prompt)).isTrue() }
        // The question just before is there, as a line when nothing more fits.
        assertThat(run.llm.prompts.last()).contains("- Q: ${question(2)} → A: Answer 2:")
        // The first reply before the model counted the prompt's fixed part: the estimate (as in 1.35).
        assertThat(run.llm.params.first().maxTokens).isAtLeast(300)
        run.llm.params.drop(1).forEach { assertThat(it.maxTokens).isEqualTo(512) }
    }

    @Test
    fun theCountedPrefixIsHowEveryPromptStarts() = runBlocking {
        val run = Run(contextSize = 4096)
        run.agent.send(question(1), InferenceMode.FAST_ACTION).join()
        assertThat(run.llm.prompts.single()).startsWith(run.agent.staticPrefix())
        assertThat(run.llm.counted).contains(run.agent.staticPrefix())
    }

    @Test
    fun whenTheModelStillRunsOutOfRoomTheFoldedLinesGoLast() = runBlocking {
        // The model says the prompt is too long whenever folded lines are in it (it never is in
        // practice: the estimate is above the real count). The question is still answered.
        val run = Run(contextSize = 4096, overflowIf = { "Earlier in this chat" in it })
        repeat(11) { i -> run.agent.send(question(i + 1), InferenceMode.FAST_ACTION).join() }
        val prompt = run.llm.prompts.last()
        assertThat(prompt).doesNotContain("Earlier in this chat")
        assertThat(prompt).contains("<|im_start|>user\n${question(11)}")
        assertThat(run.answers().last()).isEqualTo(answer(11))
    }

    @Test
    fun anImportedLlamaModelIsWrittenToInItsOwnFormat() = runBlocking {
        // CUSTOM_MODELS (1.37): the same conversation, with a tool call, for a Llama 3 model.
        val first = "Go over how my days look and tell me if anything is missing"
        val next = "Is the lunch break long enough?"
        val run = Run(contextSize = 4096, outputs = listOf(ROUTINE_CALL, LONG_ROUTINE_ANSWER, "Yes."), format = ChatFormat.LLAMA3)
        run.agent.send(first, InferenceMode.FAST_ACTION).join()
        run.agent.send(next, InferenceMode.FAST_ACTION).join()

        assertThat(run.commands.filterIsInstance<ToolCommand.ManageRoutine>()).hasSize(1)
        assertThat(run.llm.prompts).hasSize(3)
        val prefix = run.agent.staticPrefix()
        assertThat(prefix).startsWith("<|start_header_id|>system<|end_header_id|>\n\n")
        assertThat(prefix).endsWith("</tool_call><|eot_id|>")
        run.llm.prompts.forEach { prompt ->
            assertThat(prompt).startsWith(prefix)
            assertThat(prompt).doesNotContain("<|im_start|>")
            assertThat(prompt).doesNotContain("/no_think")
            assertThat(prompt).endsWith("<|start_header_id|>assistant<|end_header_id|>\n\n")
        }
        assertThat(run.llm.prompts[0]).contains("<|start_header_id|>user<|end_header_id|>\n\n$first")
        assertThat(run.llm.prompts[1]).contains("<|start_header_id|>user<|end_header_id|>\n\n<tool_response>\n")
        val last = run.llm.prompts.last()
        assertThat(last).contains(first)
        assertThat(last).contains("\"name\": \"manage_routine\"")
        assertThat(last).contains("<|start_header_id|>user<|end_header_id|>\n\n$next")
        assertThat(run.answers().last()).isEqualTo("Yes.")
    }

    private fun question(n: Int) = "Question $n: what is a good name for a pet goldfish number $n?"

    private fun answer(n: Int) = "Answer $n: " + "Bubbles is a lovely name for a small, cheerful goldfish that likes to swim around its bowl. ".repeat(3).trim()

    /** The folded lines' and the whole questions' numbers in [prompt] (the last whole one is the current question). */
    private fun shape(prompt: String): Pair<List<Int>, List<Int>> {
        val tail = prompt.substringAfterLast("</tools>")
        val lines = Regex("""- Q: Question (\d+)""").findAll(tail).map { it.groupValues[1].toInt() }.toList()
        val whole = Regex("""<\|im_start\|>user\n(?:\[Earlier[^\]]*\]\n\n)?Question (\d+)""").findAll(tail).map { it.groupValues[1].toInt() }.toList()
        return lines to whole
    }

    /** One agent with a scripted model that counts tokens like the real tokenizer (about 0.84 of [TokenEstimate]). */
    private inner class Run(
        contextSize: Int,
        features: AssistantFeatures = full,
        outputs: List<String> = emptyList(),
        /** "Answer 3: Bubbles." instead of three sentences. */
        private val shortAnswers: Boolean = false,
        overflowIf: (String) -> Boolean = { false },
        format: ChatFormat = ChatFormat.QWEN3,
    ) {
        val commands = mutableListOf<ToolCommand>()
        val llm = ScriptedLlm(contextSize, outputs, ::answerFor, overflowIf, format)
        private val chat = InMemoryChat()
        val agent = ChatAgent(
            llm = llm,
            chatRepository = chat,
            actionExecutor = object : ActionExecutor {
                override suspend fun execute(command: ToolCommand): ActionResult {
                    commands += command
                    return if (command is ToolCommand.ManageRoutine) ActionResult.ok(organizedMessage, organizedData) else ActionResult.ok("Done")
                }
            },
            settingsRepository = FakeSettings(),
            folderRepository = FakeFolders(),
            scope = CoroutineScope(Dispatchers.Unconfined),
            features = features,
        )

        fun answers() = chat.messages.filter { it.role == ChatRole.ASSISTANT }.map { it.content }

        /** The prompt, as the model counts it, leaves room for the reply. */
        fun fits(prompt: String) = llm.tokens(prompt) + 512 <= llm.contextSize

        private fun answerFor(prompt: String): String {
            val n = Regex("""Question (\d+):""").findAll(prompt.substringAfterLast("<|im_start|>user")).lastOrNull()?.groupValues?.get(1)?.toInt()
            return when {
                n == null -> "Sure."
                shortAnswers -> "Answer $n: Bubbles."
                else -> answer(n)
            }
        }
    }

    private class ScriptedLlm(
        override val contextSize: Int,
        outputs: List<String>,
        private val fallback: (String) -> String,
        private val overflowIf: (String) -> Boolean,
        override val chatFormat: ChatFormat,
    ) : LlmEngine {
        private val queue = ArrayDeque(outputs)
        val prompts = mutableListOf<String>()
        val params = mutableListOf<GenerationParams>()
        val counted = mutableListOf<String>()
        override val state: StateFlow<EngineState> = MutableStateFlow(EngineState.Unloaded)
        override fun generate(prompt: String, params: GenerationParams, priority: LlmPriority): Flow<GenerationEvent> = flow {
            if (priority == LlmPriority.FOREGROUND) {
                if (overflowIf(prompt)) throw LlmException.ContextOverflow()
                prompts += prompt
                this@ScriptedLlm.params += params
                emit(GenerationEvent.Token(queue.removeFirstOrNull() ?: fallback(prompt)))
            }
            emit(GenerationEvent.Completed(GenerationStats(StopReason.END_OF_TURN, tokens(prompt), 0, 0, 0, 0)))
        }
        fun tokens(text: String) = (TokenEstimate.of(text) * 0.84).toInt()
        override suspend fun countTokens(text: String): Int {
            counted += text
            return tokens(text)
        }
        override fun stop() = Unit
        override suspend fun preload() = Result.success(Unit)
        override suspend fun unload() = Unit
        override fun onTrimMemory(level: Int) = Unit
    }

    private class InMemoryChat : ChatRepository {
        val messages = mutableListOf<ChatMessage>()
        override fun observeMessages(conversationId: String): Flow<List<ChatMessage>> = emptyFlow()
        override suspend fun messages(conversationId: String, limit: Int) = messages.takeLast(limit)
        override suspend fun insert(message: ChatMessage): Long {
            val id = messages.size + 1L
            messages += message.copy(id = id)
            return id
        }
        override suspend fun update(message: ChatMessage) {
            messages.replaceAll { if (it.id == message.id) message else it }
        }
        override suspend fun updateToolInvocation(messageId: Long, invocation: ToolInvocation) {
            messages.replaceAll { m -> if (m.id == messageId) m.copy(toolCalls = m.toolCalls.map { if (it.id == invocation.id) invocation else it }) else m }
        }
        override suspend fun message(id: Long): ChatMessage? = messages.firstOrNull { it.id == id }
        override suspend fun clear(conversationId: String) = messages.clear()
        override suspend fun deleteAfter(conversationId: String, messageId: Long) {
            messages.removeAll { it.id > messageId }
        }
        override suspend fun recoverInterruptedMessages() = Unit
    }

    private class FakeSettings : SettingsRepository {
        override val launcherSettings: Flow<LauncherSettings> = flowOf(LauncherSettings())
        override val modelConfig: Flow<ModelConfig> = flowOf(ModelConfig())
        override suspend fun updateLauncherSettings(transform: (LauncherSettings) -> LauncherSettings) = Unit
        override suspend fun updateModelConfig(transform: (ModelConfig) -> ModelConfig) = Unit
    }

    private class FakeFolders : FolderRepository {
        override val folders: Flow<List<CustomFolder>> = flowOf(emptyList())
        override suspend fun get(id: Long): CustomFolder? = null
        override suspend fun create(name: String, description: String?, accent: FolderAccent, packageNames: List<String>, rule: FolderRule?) = 1L
        override suspend fun update(id: Long, name: String, description: String?, accent: FolderAccent) = Unit
        override suspend fun setApps(id: Long, packageNames: List<String>) = Unit
        override suspend fun setRule(id: Long, rule: FolderRule?, packageNames: List<String>) = Unit
        override suspend fun delete(id: Long) = Unit
        override fun refreshSmartFolders() = Unit
        override suspend fun findByName(query: String): CustomFolder? = null
    }

    companion object {
        const val ROUTINE_CALL = "<tool_call>\n{\"name\": \"manage_routine\", \"arguments\": {\"action\": \"organize\"}}\n</tool_call>"

        val LONG_ROUTINE_ANSWER = "Your weekday routine now runs from 6:30 AM to 10:30 PM. I added breakfast at 8:00 AM, split work " +
            "for a 45 minute lunch at 1:00 PM, added study at 6:00 PM and dinner at 7:30 PM, and marked the gaps as free time. " +
            "Your weekend only has a wake-up time and bedtime so far. Tap Apply to save it, or tell me what to change. " +
            "Would you like me to plan the weekend too, with meals and some free time?"

        /** RoutineCards.data for the owner's kind of weekday after organizing, as in the 1.35 card. */
        const val ORGANIZED_JSON = """{"status":"preview","changes":["Added “Wake up” at 6:30 AM","Added “Breakfast” at 8:00 AM for 30 min","Split “Work” for “Lunch” at 1:00 PM for 45 min","Marked 5:00 PM to 6:00 PM as free time","Added “Study” at 6:00 PM for 1 h","Added “Dinner” at 7:30 PM for 45 min","Marked 8:15 PM to 10:30 PM as free time","Added “Sleep” at 10:30 PM"],"schedules":[{"name":"Weekdays","days":"Mon–Fri","steps":["6:30 AM Wake up","7:00 AM Gym (1 h)","8:00 AM Breakfast (30 min)","9:00 AM Work (4 h)","1:00 PM Lunch (45 min)","1:45 PM Work (3 h 15 min)","5:00 PM Free time (1 h)","6:00 PM Study (1 h)","7:30 PM Dinner (45 min)","8:15 PM Free time (2 h 15 min)","10:30 PM Sleep"]},{"name":"Weekends","days":"Sat, Sun","steps":["8:00 AM Wake up","11:00 PM Sleep"]}]}"""
    }
}
