package com.ailauncher.domain.usecase

import com.ailauncher.di.ApplicationScope
import com.ailauncher.domain.action.ActionExecutor
import com.ailauncher.domain.action.ActionResult
import com.ailauncher.domain.action.ToolChecks
import com.ailauncher.domain.ai.ActionRegistry
import com.ailauncher.domain.ai.ChatPrompts
import com.ailauncher.domain.ai.CommandPlanner
import com.ailauncher.domain.ai.DeviceSetting
import com.ailauncher.domain.ai.LlmEngine
import com.ailauncher.domain.ai.ModelOutputParser
import com.ailauncher.domain.ai.ModelProfiles
import com.ailauncher.domain.ai.ParsedOutput
import com.ailauncher.domain.ai.PromptJson
import com.ailauncher.domain.ai.PromptMessage
import com.ailauncher.domain.ai.PromptToolCall
import com.ailauncher.domain.ai.QuickCommandParser
import com.ailauncher.domain.ai.RawToolCall
import com.ailauncher.domain.ai.SystemPrompts
import com.ailauncher.domain.ai.ToggleState
import com.ailauncher.domain.ai.TokenEstimate
import com.ailauncher.domain.ai.ToolCommand
import com.ailauncher.domain.ai.ToolDefinitions
import com.ailauncher.domain.ai.ToolNames
import com.ailauncher.domain.ai.ToolRouter
import com.ailauncher.domain.ai.ToolRouting
import com.ailauncher.domain.dayroutine.RoutineCards
import com.ailauncher.domain.memory.MemoryRules
import com.ailauncher.domain.memory.MemoryText
import com.ailauncher.domain.model.AssistantFeatures
import com.ailauncher.domain.model.AssistantProfile
import com.ailauncher.domain.model.ChatMessage
import com.ailauncher.domain.model.ChatRole
import com.ailauncher.domain.model.EngineState
import com.ailauncher.domain.model.GenerationEvent
import com.ailauncher.domain.model.GenerationParams
import com.ailauncher.domain.model.GenerationStats
import com.ailauncher.domain.model.InferenceMode
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.LlmException
import com.ailauncher.domain.model.LlmPriority
import com.ailauncher.domain.model.Memory
import com.ailauncher.domain.model.MessageStatus
import com.ailauncher.domain.model.ModelConfig
import com.ailauncher.domain.model.SpokenReplies
import com.ailauncher.domain.model.StopReason
import com.ailauncher.domain.model.ToolInvocation
import com.ailauncher.domain.model.ToolStatus
import com.ailauncher.domain.repository.AppRepository
import com.ailauncher.domain.repository.ChatRepository
import com.ailauncher.domain.repository.FolderRepository
import com.ailauncher.domain.repository.MemoryRepository
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.domain.search.AppResolver
import com.ailauncher.domain.search.FuzzyMatcher
import com.ailauncher.domain.speech.SpeechOutput
import com.ailauncher.domain.speech.SpeechText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The assistant's agent loop.
 *
 * ```
 * user text ──► QuickCommandParser ──match──► tool card (no LLM)
 *     │          (AI_ACTIONS: CommandPlanner ──steps──► one card per step, run in order)
 *     │
 *     └─► Qwen3 (ChatML + tools) ──stream──► ModelOutputParser ──► answer / thinking / <tool_call>
 *                                                                    │
 *            ToolRouter validates ◄──────────────────────────────────┘
 *              ├─ read-only (get_today_agenda): run now, feed <tool_response> back, generate again
 *              └─ side effects (alarm, reminder, launch …): inline confirmation card
 * ```
 *
 * Work runs in the application scope, so a reply keeps streaming if the chat screen is closed.
 */
@Singleton
class ChatAgent @Inject constructor(
    private val llm: LlmEngine,
    private val chatRepository: ChatRepository,
    private val actionExecutor: ActionExecutor,
    private val settingsRepository: SettingsRepository,
    private val folderRepository: FolderRepository,
    @ApplicationScope private val scope: CoroutineScope,
    private val features: AssistantFeatures = AssistantFeatures(),
    /** ASSISTANT_MEMORY; null in tests that don't need it. */
    private val memoryRepository: MemoryRepository? = null,
    /** SPOKEN_REPLIES; null in tests that don't need it. */
    private val speech: SpeechOutput? = null,
    /** AI_ACTIONS: the installed apps, for "find Spotify"; null in tests that don't need it. */
    private val appRepository: AppRepository? = null,
) {
    /** In-memory view of the reply being streamed; persisted to Room once complete. */
    data class StreamingReply(val messageId: Long, val output: ParsedOutput)

    private val toolRouter = ToolRouter()
    private val quickCommands = QuickCommandParser(
        betterAnswers = features.betterAnswers,
        memory = features.memory,
        troubleshooting = features.aiCore,
        dailyAssistant = features.dailyAssistant,
        routine = features.routine,
        holidays = features.routineHolidays,
    )

    /** AI_ACTIONS: requests the phone plans into steps itself. */
    private val planner = CommandPlanner(quickCommands)

    /** AI_ACTIONS: the app the conversation last named, for "open it" in the next message. */
    @Volatile
    private var lastApp: String? = null

    /**
     * ROUTINE_ASSISTANT (1.35): "organize my routine" whose answer asked for the day's times (true)
     * or showed the organized routine (false), so the next message can be just "6 am to 11 pm" or
     * "apply it". Only for the next message.
     */
    @Volatile
    private var routineQuestion: Pair<ToolCommand.ManageRoutine, Boolean>? = null

    /**
     * ROUTINE_ASSISTANT (1.36): the routine request of the last message (typed, tapped or the
     * model's), so the next one can be just "what about weekends?". Cleared by any other message.
     */
    @Volatile
    private var lastRoutine: ToolCommand.ManageRoutine? = null

    /** CHAT_CONTEXT: the static system prompt and tools, and their length in the model's own tokens. */
    @Volatile
    private var countedPrefix: Pair<String, Int>? = null

    /** Memory switched on in this build and in Settings; then [memories] is what the model sees. */
    @Volatile
    private var memoryOn = false

    @Volatile
    private var memories: List<String> = emptyList()

    /** AI_CORE: every saved memory; [MemoryRules.select] picks the ones each request sees. */
    @Volatile
    private var savedMemories: List<Memory> = emptyList()

    init {
        val repository = memoryRepository
        if (features.memory && repository != null) {
            scope.launch {
                combine(repository.memories, settingsRepository.launcherSettings.map { it.assistantMemory }.distinctUntilChanged()) { saved, on ->
                    Triple(on, if (on) MemoryText.forPrompt(saved) else emptyList(), if (on) saved else emptyList())
                }.collect { (on, texts, all) ->
                    memoryOn = on
                    memories = texts
                    savedMemories = all
                }
            }
        }
    }

    /**
     * The system prompt the model gets for [profile] (also shown in the chat's customize sheet).
     * With AI_CORE the memories are not in it: the relevant ones go with each request instead.
     */
    fun systemPrompt(profile: AssistantProfile): String {
        val prompt = SystemPrompts.assistant(profile, features.betterAnswers)
        return if (features.aiCore) prompt else SystemPrompts.withMemories(prompt, memories)
    }

    /** AI_CORE: the memories relevant to [request], as a context line for that user turn. */
    internal fun memoryContext(request: String?, now: Long = System.currentTimeMillis()): String? {
        if (!features.aiCore || !memoryOn || request.isNullOrBlank()) return null
        return SystemPrompts.memoryContext(MemoryRules.select(savedMemories, request, now).map { it.text })
    }

    /** The tool set: fixed per n_ctx, build and memory switch, so the KV-cached prefix stays valid. */
    private fun tools() = ToolDefinitions.forContext(
        llm.contextSize,
        features.betterAnswers,
        memory = memoryOn,
        troubleshooting = features.aiCore,
        routine = features.routine,
        holidays = features.routineHolidays,
    )
    private val mutex = Mutex()

    @Volatile
    private var activeJob: Job? = null

    private val _streaming = MutableStateFlow<StreamingReply?>(null)
    val streaming: StateFlow<StreamingReply?> = _streaming.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    /** The assistant's name, tone and instructions, read from settings before each reply. */
    @Volatile
    private var profile = AssistantProfile()

    /** @param spoken the user said [text] into the microphone (its reply may be read aloud). */
    fun send(
        text: String,
        mode: InferenceMode,
        conversationId: String = ChatRepository.DEFAULT_CONVERSATION,
        spoken: Boolean = false,
    ): Job {
        val trimmed = text.trim()
        // A new question interrupts the previous answer being read aloud.
        speech?.stop()
        val job = scope.launch {
            mutex.withLock {
                _busy.value = true
                try {
                    chatRepository.insert(newMessage(conversationId, ChatRole.USER, trimmed, mode))
                    val followed = lastRoutine
                    lastRoutine = null
                    // With memory switched off in Settings, "remember …" goes to the model like any other text.
                    val steps = quickSteps(trimmed, followed)?.takeUnless { list -> list.any { it is ToolCommand.ManageMemory && !memoryOn } }
                    when {
                        steps == null -> runAgentLoop(conversationId, mode)
                        steps.size == 1 -> handleQuickCommand(conversationId, steps.single(), mode)
                        else -> handlePlan(conversationId, steps, mode)
                    }
                    if (features.spokenReplies) readAloud(conversationId, spoken)
                } finally {
                    _streaming.value = null
                    _busy.value = false
                }
            }
        }
        activeJob = job
        return job
    }

    /** Stops the current reply; the partial answer is kept and marked as stopped. */
    fun stop() {
        speech?.stop()
        llm.stop()
        activeJob?.cancel()
    }

    fun confirmTool(messageId: Long, invocationId: String) {
        scope.launch {
            mutex.withLock {
                val invocation = chatRepository.message(messageId)?.toolCalls?.firstOrNull { it.id == invocationId }
                    ?: return@withLock
                if (invocation.status == ToolStatus.AWAITING_CONFIRMATION) runInvocation(messageId, invocation)
            }
        }
    }

    fun cancelTool(messageId: Long, invocationId: String) {
        scope.launch {
            mutex.withLock {
                val invocation = chatRepository.message(messageId)?.toolCalls?.firstOrNull { it.id == invocationId }
                    ?: return@withLock
                if (invocation.status == ToolStatus.AWAITING_CONFIRMATION) {
                    chatRepository.updateToolInvocation(
                        messageId,
                        invocation.copy(status = ToolStatus.CANCELLED, resultMessage = "Cancelled"),
                    )
                }
            }
        }
    }

    /**
     * Pre-fills the KV cache with the static system prompt + tool schemas (~1k tokens) at
     * background priority, so the first real request only evaluates the user's turn. A foreground
     * request pre-empts it and still reuses every batch that finished.
     */
    fun warmUp() {
        if (_busy.value) return
        scope.launch {
            profile = settingsRepository.launcherSettings.first().assistant
            val prefix = staticPrefix()
            try {
                llm.generate(prefix, GenerationParams.fastAction(maxTokens = 0), LlmPriority.BACKGROUND).collect { }
                // CHAT_CONTEXT: the model is loaded now, so the prompt's fixed part can be counted.
                if (features.chatContext) countPrefixOnce()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Pre-empted, no model yet, low memory, too hot: warm-up is best effort.
            }
        }
    }

    fun clearConversation(conversationId: String = ChatRepository.DEFAULT_CONVERSATION) {
        stop()
        lastApp = null
        routineQuestion = null
        lastRoutine = null
        scope.launch { mutex.withLock { chatRepository.clear(conversationId) } }
    }

    // ------------------------------------------------------------------------------------------ //

    /** The steps the phone runs itself for [text] (after the routine request [followed]), or null for the model. */
    private suspend fun quickSteps(text: String, followed: ToolCommand.ManageRoutine? = null): List<ToolCommand>? {
        routineQuestion?.let { (pending, askedForTimes) ->
            routineQuestion = null
            quickCommands.routineReply(text, pending, askedForTimes)?.let { return listOf(it) }
        }
        // "What about weekends?" right after a routine request: the same request for those days.
        followed?.let { last -> quickCommands.routineFollowUp(text, last)?.let { return listOf(it) } }
        if (!features.actions) return quickCommands.routineSteps(text) ?: quickCommands.parse(text)?.let(::listOf)
        val apps = appRepository?.apps?.first().orEmpty()
        val now = System.currentTimeMillis()
        val context = CommandPlanner.Context(lastApp) { words ->
            AppResolver.rank(words, apps, now, limit = 1).firstOrNull()?.let { it.textScore >= FuzzyMatcher.CONFIDENT_MATCH } == true
        }
        return planner.plan(text, context)
    }

    /**
     * AI_ACTIONS: several steps in one reply, one card each, run in order. A step that fails stops
     * the rest (they are marked skipped). When any step asks first, every step that changes
     * something asks, so nothing runs ahead of a step that is still waiting.
     */
    private suspend fun handlePlan(conversationId: String, steps: List<ToolCommand>, mode: InferenceMode) {
        val settings = settingsRepository.launcherSettings.first()
        val drafted = steps.map { invocationFor(it, toolRouter.canonicalArguments(it), toolRouter.summarize(it), settings) }
        val asks = drafted.any { it.status == ToolStatus.AWAITING_CONFIRMATION }
        val invocations = drafted.mapIndexed { index, invocation ->
            if (asks && !steps[index].isReadOnly) invocation.copy(status = ToolStatus.AWAITING_CONFIRMATION) else invocation
        }
        val id = chatRepository.insert(newMessage(conversationId, ChatRole.ASSISTANT, "", mode).copy(toolCalls = invocations))
        var failedStep: Int? = null
        var done = 0
        for ((index, invocation) in invocations.withIndex()) {
            if (invocation.status != ToolStatus.RUNNING) continue
            if (failedStep != null) {
                chatRepository.updateToolInvocation(
                    id,
                    invocation.copy(status = ToolStatus.CANCELLED, resultMessage = "Skipped, because step ${failedStep + 1} didn't work"),
                )
                continue
            }
            if (runInvocation(id, invocation).status == ToolStatus.SUCCEEDED) done++ else failedStep = index
        }
        val summary = when {
            failedStep != null -> "Step ${failedStep + 1} of ${steps.size} didn't work, so I stopped there."
            asks -> "Tap Confirm on each waiting step to go ahead."
            steps.size == 2 -> "Done: both steps."
            else -> "Done: all ${steps.size} steps."
        }
        chatRepository.message(id)?.let { chatRepository.update(it.copy(content = summary)) }
    }

    /** AI_ACTIONS: remembers the app a step named, so "open it" works in the next message. */
    private fun rememberApp(done: ToolInvocation) {
        if (!features.actions || done.status != ToolStatus.SUCCEEDED) return
        val shown = (done.resultData?.get("app") as? JsonPrimitive)?.contentOrNull
        val command = (toolRouter.route(RawToolCall(done.name, done.resolved ?: done.arguments)) as? ToolRouting.Valid)?.command ?: return
        (shown ?: CommandPlanner.appOf(command))?.let { lastApp = it }
    }

    private suspend fun handleQuickCommand(conversationId: String, command: ToolCommand, mode: InferenceMode) {
        val settings = settingsRepository.launcherSettings.first()
        val invocation = invocationFor(command, toolRouter.canonicalArguments(command), toolRouter.summarize(command), settings)
        val id = chatRepository.insert(
            newMessage(conversationId, ChatRole.ASSISTANT, "", mode).copy(toolCalls = listOf(invocation)),
        )
        if (invocation.status != ToolStatus.RUNNING) return
        val done = runInvocation(id, invocation)
        if (command == ToolCommand.PrepareWorkMode && done.status == ToolStatus.SUCCEEDED) offerDoNotDisturb(id, done, settings)
        if (command.isReadOnly && !command.answersItself && done.status == ToolStatus.SUCCEEDED && modelUsable()) {
            runAgentLoop(conversationId, mode)
        }
    }

    /**
     * DAILY_ASSISTANT: work mode offers Do Not Disturb as a card of its own under the plan, which
     * asks before anything changes (only when Android says it is off).
     */
    private suspend fun offerDoNotDisturb(messageId: Long, done: ToolInvocation, settings: LauncherSettings) {
        if ((done.displayData?.get("dnd") as? JsonPrimitive)?.contentOrNull != "off") return
        val dnd = ToolCommand.ToggleSetting(DeviceSetting.DND, ToggleState.ON)
        val offer = invocationFor(dnd, toolRouter.canonicalArguments(dnd), toolRouter.summarize(dnd), settings)
        if (offer.status != ToolStatus.AWAITING_CONFIRMATION) return
        val message = chatRepository.message(messageId) ?: return
        chatRepository.update(message.copy(toolCalls = message.toolCalls + offer))
    }

    /**
     * DAILY_ASSISTANT: whether the model's last answer can be written again — the conversation
     * ends with its reply, and nothing in that reply changed the phone (a regenerated answer
     * could otherwise repeat an action).
     */
    fun canRegenerate(history: List<ChatMessage>): Boolean {
        if (!features.dailyAssistant) return false
        val lastUser = history.indexOfLast { it.role == ChatRole.USER }
        if (lastUser < 0) return false
        val replies = history.drop(lastUser + 1).filter { it.role == ChatRole.ASSISTANT }
        if (replies.isEmpty() || replies.last().content.isBlank()) return false
        if (replies.any { it.status == MessageStatus.STREAMING }) return false
        // Quick commands are answered on the phone, not by the model: nothing to write again.
        val request = history[lastUser].content
        if (if (features.actions) planner.understands(request) else quickCommands.parse(request) != null) return false
        return replies.flatMap { it.toolCalls }.none { call ->
            val command = (toolRouter.route(RawToolCall(call.name, call.resolved ?: call.arguments)) as? ToolRouting.Valid)?.command
            call.status == ToolStatus.SUCCEEDED && command?.isReadOnly != true
        }
    }

    /**
     * DAILY_ASSISTANT: asks the model again for the last request. Its previous answer (and the
     * read-only tool results in it) is removed first, so the model starts from the same history.
     */
    fun regenerate(mode: InferenceMode, conversationId: String = ChatRepository.DEFAULT_CONVERSATION): Job {
        speech?.stop()
        val job = scope.launch {
            mutex.withLock {
                val history = chatRepository.messages(conversationId, HISTORY_LIMIT)
                if (!canRegenerate(history) || !modelUsable()) return@withLock
                val lastUser = history.last { it.role == ChatRole.USER }
                _busy.value = true
                try {
                    chatRepository.deleteAfter(conversationId, lastUser.id)
                    runAgentLoop(conversationId, mode)
                } finally {
                    _streaming.value = null
                    _busy.value = false
                }
            }
        }
        activeJob = job
        return job
    }

    private suspend fun runAgentLoop(conversationId: String, mode: InferenceMode) {
        repeat(MAX_TOOL_ROUNDS) {
            val reply = generateReply(conversationId, mode) ?: return
            val autoRun = reply.toolCalls.filter { it.status == ToolStatus.RUNNING }
            if (autoRun.isEmpty()) return
            var feedBack = false
            for (invocation in autoRun) {
                val done = runInvocation(reply.id, invocation)
                val command = (toolRouter.route(RawToolCall(done.name, done.resolved ?: done.arguments)) as? ToolRouting.Valid)?.command
                if (command?.isReadOnly == true) feedBack = true
            }
            if (!feedBack) return
        }
    }

    /** Generates one assistant turn. Returns null if it failed or was cancelled. */
    private suspend fun generateReply(conversationId: String, mode: InferenceMode): ChatMessage? {
        val settings = settingsRepository.launcherSettings.first()
        profile = settings.assistant
        val modelConfig = if (features.aiCore) settingsRepository.modelConfig.first() else null
        val history = chatRepository.messages(conversationId, if (features.chatContext) CONTEXT_HISTORY_LIMIT else HISTORY_LIMIT)
        val placeholder = newMessage(conversationId, ChatRole.ASSISTANT, "", mode).copy(status = MessageStatus.STREAMING)
        val message = placeholder.copy(id = chatRepository.insert(placeholder))

        val raw = StringBuilder()
        var stats: GenerationStats? = null
        val folders = folderContext(history.lastOrNull { it.role == ChatRole.USER }?.content)
        // CHAT_CONTEXT: older questions folded into lines, and the compacted ones (no time line).
        var earlier: List<String> = emptyList()
        var compacted: Set<Long> = emptySet()

        /** Streams one completion for [turns] into [raw]; returns the turns that fitted the context. */
        suspend fun stream(turns: List<ChatMessage>): List<ChatMessage> {
            var window = turns
            while (true) {
                val prompt = buildPrompt(window, mode, folders, earlier = earlier, compacted = compacted)
                val params = paramsFor(mode, prompt, modelConfig)
                try {
                    llm.generate(prompt, params).collect { event ->
                        when (event) {
                            is GenerationEvent.Token -> {
                                raw.append(event.text)
                                _streaming.value = StreamingReply(message.id, ModelOutputParser.parse(raw.toString(), lenient = features.betterAnswers))
                            }
                            is GenerationEvent.Completed -> stats = event.stats
                        }
                    }
                    return window
                } catch (e: LlmException.ContextOverflow) {
                    if (raw.isNotEmpty()) throw e
                    val shorter = dropOldestTurn(window)
                    when {
                        shorter.size < window.size -> window = shorter
                        // CHAT_CONTEXT: only the question is left; the folded lines go last.
                        earlier.isNotEmpty() -> earlier = emptyList()
                        else -> throw e
                    }
                }
            }
        }

        try {
            val start = if (features.chatContext) {
                countPrefixIfIdle()
                fitConversation(history, mode, folders).also {
                    earlier = it.earlier
                    compacted = it.compacted
                }.turns
            } else {
                trimToContext(history, mode)
            }
            val window = stream(start)
            if (features.chatContext) countPrefixOnce()
            // Asked to write an email, the 1.7B model sometimes calls a tool that doesn't exist
            // ("write_email"). Tell it so, the way a tool would, and keep only its second answer.
            val madeUp = if (features.betterAnswers && stats?.stopReason != StopReason.CANCELLED) {
                madeUpToolCalls(ModelOutputParser.parse(raw.toString(), lenient = features.betterAnswers))
            } else {
                null
            }
            if (madeUp != null) {
                raw.setLength(0)
                stats = null
                stream(window + message.copy(toolCalls = madeUp, status = MessageStatus.COMPLETE))
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                val parsed = ModelOutputParser.parse(raw.toString(), lenient = features.betterAnswers)
                chatRepository.update(
                    message.copy(
                        content = parsed.answer,
                        thinking = parsed.thinking,
                        status = MessageStatus.CANCELLED,
                    ),
                )
            }
            throw e
        } catch (e: LlmException) {
            chatRepository.update(message.copy(content = friendlyError(e), status = MessageStatus.ERROR))
            return null
        } catch (e: Exception) {
            chatRepository.update(
                message.copy(content = "Something went wrong: ${e.message ?: e.javaClass.simpleName}", status = MessageStatus.ERROR),
            )
            return null
        }

        val parsed = ModelOutputParser.parse(raw.toString(), lenient = features.betterAnswers)
        val userText = history.lastOrNull { it.role == ChatRole.USER }?.content
        // AI_CORE: the small model sometimes repeats a call in one reply; run it once.
        val calls = if (features.aiCore) {
            val repeats = ToolChecks.repeats(parsed.toolCalls.map { it.name to it.arguments })
            parsed.toolCalls.filterIndexed { index, _ -> index !in repeats }
        } else {
            parsed.toolCalls
        }
        val invocations = calls.map { call ->
            when (val routing = toolRouter.route(call, userText).let(::withoutMemoryWhenOff)) {
                is ToolRouting.Valid ->
                    invocationFor(routing.command, call.arguments, routing.summary, settings, resolved = toolRouter.canonicalArguments(routing.command))
                is ToolRouting.Invalid -> ToolInvocation(
                    id = newId(),
                    name = call.name,
                    arguments = call.arguments,
                    status = ToolStatus.FAILED,
                    summary = call.name,
                    resultMessage = routing.reason,
                )
            }
        }
        val cancelled = stats?.stopReason == StopReason.CANCELLED
        val content = when {
            parsed.answer.isNotEmpty() -> parsed.answer
            invocations.isEmpty() && !cancelled -> "I'm not sure how to help with that."
            else -> ""
        }
        val final = message.copy(
            content = content,
            thinking = parsed.thinking,
            toolCalls = invocations,
            status = if (cancelled) MessageStatus.CANCELLED else MessageStatus.COMPLETE,
            tokensPerSecond = stats?.tokensPerSecond,
        )
        chatRepository.update(final)
        _streaming.value = null
        return final
    }

    /**
     * The calls of a reply that only calls tools that don't exist, as failed calls whose result
     * tells the model to answer itself; null when the reply has text or a real tool call.
     */
    private fun madeUpToolCalls(parsed: ParsedOutput): List<ToolInvocation>? {
        if (parsed.answer.isNotBlank() || parsed.toolCalls.isEmpty()) return null
        if (!parsed.toolCalls.all { (toolRouter.route(it).let(::withoutMemoryWhenOff) as? ToolRouting.Invalid)?.unknownTool == true }) return null
        return parsed.toolCalls.map { call ->
            ToolInvocation(
                id = newId(),
                name = call.name,
                arguments = call.arguments,
                status = ToolStatus.FAILED,
                summary = call.name,
                resultMessage = "There is no ${call.name} tool. Reply to the user directly, writing out what they asked for.",
            )
        }
    }

    /**
     * SPOKEN_REPLIES: reads the turn's answer aloud: after the user spoke, or always, as set in
     * Settings. A card without text is read as its outcome ("Alarm set for 6:45 AM").
     */
    private suspend fun readAloud(conversationId: String, spoken: Boolean) {
        val output = speech ?: return
        when (settingsRepository.launcherSettings.first().spokenReplies) {
            SpokenReplies.OFF -> return
            SpokenReplies.AFTER_VOICE -> if (!spoken) return
            SpokenReplies.ALWAYS -> Unit
        }
        val reply = chatRepository.messages(conversationId, READ_ALOUD_LOOKBACK).lastOrNull() ?: return
        if (reply.role != ChatRole.ASSISTANT || reply.status != MessageStatus.COMPLETE) return
        val text = reply.content.ifBlank { reply.toolCalls.lastOrNull()?.let(::spokenOutcome).orEmpty() }
        SpeechText.from(text).takeIf { it.isNotBlank() }?.let(output::speak)
    }

    private fun spokenOutcome(call: ToolInvocation): String? = when (call.status) {
        ToolStatus.SUCCEEDED, ToolStatus.FAILED -> call.resultMessage?.takeIf { it.isNotBlank() } ?: call.summary
        ToolStatus.AWAITING_CONFIRMATION -> "${call.summary}. Tap Confirm to go ahead."
        else -> null
    }

    /** The model may still name manage_memory after memory was switched off in Settings. */
    private fun withoutMemoryWhenOff(routing: ToolRouting): ToolRouting = when {
        routing is ToolRouting.Valid && routing.command is ToolCommand.ManageMemory && !memoryOn ->
            ToolRouting.Invalid(ToolNames.MANAGE_MEMORY, "Memory is switched off in Settings", unknownTool = true)
        // The troubleshooting tools exist only where AI_CORE is on, even if the model names one.
        routing is ToolRouting.Valid && routing.command.isTroubleshooting && !features.aiCore ->
            ToolRouting.Invalid(routing.command.toolName, "This version doesn't have that tool", unknownTool = true)
        // Likewise the launcher actions, which exist only where AI_ACTIONS is on.
        routing is ToolRouting.Valid && routing.command.isLauncherAction && !features.actions ->
            ToolRouting.Invalid(routing.command.toolName, "This version doesn't have that tool", unknownTool = true)
        else -> routing
    }

    private suspend fun runInvocation(messageId: Long, invocation: ToolInvocation): ToolInvocation {
        val running = invocation.copy(status = ToolStatus.RUNNING)
        chatRepository.updateToolInvocation(messageId, running)
        val result = try {
            when (val routing = toolRouter.route(RawToolCall(invocation.name, invocation.resolved ?: invocation.arguments))) {
                is ToolRouting.Valid -> actionExecutor.execute(routing.command)
                is ToolRouting.Invalid -> ActionResult.fail(routing.reason)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ActionResult.fail(e.message ?: "Something went wrong")
        }
        val done = running.copy(
            status = if (result.success) ToolStatus.SUCCEEDED else ToolStatus.FAILED,
            resultMessage = result.message,
            resultData = result.data,
            displayData = result.display,
        )
        chatRepository.updateToolInvocation(messageId, done)
        rememberApp(done)
        rememberRoutineQuestion(done)
        return done
    }

    /** ROUTINE_ASSISTANT: an organized routine that asked for the day's times, or waits for Apply. */
    private fun rememberRoutineQuestion(done: ToolInvocation) {
        if (!features.routine || done.name != ToolNames.MANAGE_ROUTINE || done.status != ToolStatus.SUCCEEDED) return
        val status = (done.resultData?.get("status") as? JsonPrimitive)?.contentOrNull
        if (status != RoutineCards.STATUS_ASK && status != RoutineCards.STATUS_PREVIEW) return
        val command = (toolRouter.route(RawToolCall(done.name, done.resolved ?: done.arguments)) as? ToolRouting.Valid)?.command
        if (command is ToolCommand.ManageRoutine) routineQuestion = command to (status == RoutineCards.STATUS_ASK)
    }

    private fun invocationFor(
        command: ToolCommand,
        arguments: JsonObject,
        summary: String,
        settings: LauncherSettings,
        resolved: JsonObject = toolRouter.canonicalArguments(command),
    ): ToolInvocation {
        // Reading tools, saving a memory, opening an app when allowed and the launcher actions run at once.
        val autoRun = ActionRegistry.autoRuns(command, settings.autoConfirmAppLaunch)
        if (features.routine && command is ToolCommand.ManageRoutine) lastRoutine = command
        return ToolInvocation(
            id = newId(),
            name = command.toolName,
            arguments = arguments,
            status = if (autoRun) ToolStatus.RUNNING else ToolStatus.AWAITING_CONFIRMATION,
            summary = summary,
            resolved = resolved,
        )
    }

    // ------------------------------------------------------------------------------------------ //
    //  Prompt assembly
    // ------------------------------------------------------------------------------------------ //

    /**
     * @param folderContext appended to the latest user turn only (see [folderContext]), so earlier
     * turns render identically on every request and the KV prefix cache keeps matching.
     */
    internal fun buildPrompt(
        history: List<ChatMessage>,
        mode: InferenceMode,
        folderContext: String? = null,
        profile: AssistantProfile = this.profile,
        /** CHAT_CONTEXT: older questions as lines ([ConversationWindow]), before the first turn. */
        earlier: List<String> = emptyList(),
        /** CHAT_CONTEXT: earlier questions written without their time line (message ids). */
        compacted: Set<Long> = emptySet(),
    ): String {
        val messages = mutableListOf(PromptMessage(PromptMessage.Role.SYSTEM, systemPrompt(profile)))
        val lastUser = history.indexOfLast { it.role == ChatRole.USER }
        val firstUser = history.indexOfFirst { it.role == ChatRole.USER }
        // Folders and relevant memories go with the latest request only, like the local time.
        val latestContext = listOfNotNull(folderContext, memoryContext(history.getOrNull(lastUser)?.content)).joinToString(" ").ifEmpty { null }
        for ((index, m) in history.withIndex()) {
            when (m.role) {
                ChatRole.USER -> messages += PromptMessage(
                    PromptMessage.Role.USER,
                    renderUserTurn(m, latestContext.takeIf { index == lastUser }, earlier.takeIf { index == firstUser }.orEmpty(), m.id in compacted),
                )
                ChatRole.ASSISTANT -> {
                    if (m.status == MessageStatus.ERROR || m.status == MessageStatus.STREAMING) continue
                    if (m.content.isBlank() && m.toolCalls.isEmpty()) continue
                    messages += PromptMessage(
                        role = PromptMessage.Role.ASSISTANT,
                        content = m.content,
                        reasoning = m.thinking,
                        toolCalls = m.toolCalls.map { PromptToolCall(it.name, it.arguments) },
                    )
                    m.toolCalls.forEach { messages += PromptMessage(PromptMessage.Role.TOOL, toolResponse(it)) }
                }
                ChatRole.TOOL -> Unit
            }
        }
        // The tool set depends only on n_ctx, so it is identical across turns (prefix cache friendly).
        // CUSTOM_MODELS: written in the active model's own chat format (Qwen3 for the built-in ones).
        return ChatPrompts.build(llm.chatFormat, messages, tools(), enableThinking = mode == InferenceMode.REASONING)
    }

    private fun renderUserTurn(m: ChatMessage, folderContext: String? = null, earlier: List<String> = emptyList(), compacted: Boolean = false): String {
        val sentAt = Instant.ofEpochMilli(m.createdAt).atZone(ZoneId.systemDefault())
        val context = SystemPrompts.userTurnContext(sentAt) + folderContext?.let { " $it" }.orEmpty()
        val before = if (earlier.isEmpty()) "" else SystemPrompts.earlierChat(earlier) + "\n\n"
        val base = if (compacted) before + m.content else before + m.content + "\n\n" + context
        return if (m.mode == InferenceMode.FAST_ACTION) base + ChatPrompts.noThink(llm.chatFormat) else base
    }

    /**
     * The user's custom folders, only when the request mentions one ("open my Work folder"):
     * they are not in the static system prompt, so editing a folder never invalidates the
     * prefix cache, and ordinary requests pay no extra tokens.
     */
    private suspend fun folderContext(userText: String?): String? {
        val text = userText?.lowercase() ?: return null
        val folders = runCatching { folderRepository.folders.first() }.getOrDefault(emptyList())
        if (folders.isEmpty()) return null
        val mentioned = "folder" in text || folders.any { it.name.lowercase() in text }
        if (!mentioned) return null
        return SystemPrompts.folderContext(folders.map { it.name to it.description })
    }

    private fun toolResponse(invocation: ToolInvocation): String {
        val data = when (invocation.status) {
            ToolStatus.SUCCEEDED -> invocation.resultData ?: buildJsonObject {
                put("status", "success")
                put("message", invocation.resultMessage.orEmpty())
            }
            // AI_CORE: a failure's code and fix (ActionResult.fail with a ToolError), when it has them.
            ToolStatus.FAILED -> invocation.resultData?.takeIf { features.aiCore } ?: buildJsonObject {
                put("status", "error")
                put("message", invocation.resultMessage.orEmpty())
            }
            ToolStatus.CANCELLED -> buildJsonObject {
                put("status", "cancelled")
                put("message", "The user cancelled this action.")
            }
            ToolStatus.AWAITING_CONFIRMATION -> buildJsonObject {
                put("status", "pending")
                put("message", "Waiting for the user to confirm.")
            }
            ToolStatus.RUNNING -> buildJsonObject { put("status", "running") }
        }
        return PromptJson.encode(data)
    }

    /**
     * CHAT_CONTEXT: the fullest [ConversationWindow] that leaves room for the reply: five earlier
     * questions whenever they fit, then fewer, down to the question alone.
     */
    private fun fitConversation(history: List<ChatMessage>, mode: InferenceMode, folders: String?): ConversationWindow.Window {
        val reserve = replyReserve(mode)
        var window = ConversationWindow.Window(emptyList(), history)
        for (shape in ConversationWindow.shapes(history)) {
            window = ConversationWindow.window(history, shape)
            val prompt = buildPrompt(window.turns, mode, folders, earlier = window.earlier, compacted = window.compacted)
            if (promptTokens(prompt) + reserve <= llm.contextSize) return window
        }
        return window
    }

    /**
     * Tokens kept free for the reply. CHAT_CONTEXT: a quarter of the context in Reasoning mode
     * (1,024 of 4,096) instead of half, or there was no room for any earlier question at all.
     */
    private fun replyReserve(mode: InferenceMode): Int {
        val share = if (features.chatContext && mode == InferenceMode.REASONING) llm.contextSize / 4 else llm.contextSize / 2
        return minOf(GenerationParams.forMode(mode).maxTokens, share)
    }

    /**
     * The prompt's length in tokens. CHAT_CONTEXT: the static system prompt and tools as the model
     * counted them ([countPrefixOnce]) plus [TokenEstimate] for the rest; before that, the estimate
     * alone. Otherwise ≈3 characters a token, as before.
     */
    private fun promptTokens(prompt: String): Int {
        if (!features.chatContext) return estimateTokens(prompt)
        val (prefix, tokens) = countedPrefix ?: return TokenEstimate.of(prompt)
        return if (prompt.startsWith(prefix)) tokens + TokenEstimate.of(prompt.substring(prefix.length)) else TokenEstimate.of(prompt)
    }

    /** CHAT_CONTEXT: counts the system prompt and tools with the model's tokenizer, once for each prefix, off the reply's path. */
    private fun countPrefixOnce() {
        val prefix = staticPrefix()
        if (countedPrefix?.first == prefix) return
        scope.launch { count(prefix) }
    }

    /** CHAT_CONTEXT: [countPrefixOnce] right away when the model is loaded and idle (a count takes milliseconds then). */
    private suspend fun countPrefixIfIdle() {
        if (llm.state.value !is EngineState.Ready) return
        val prefix = staticPrefix()
        if (countedPrefix?.first == prefix) return
        count(prefix)
    }

    private suspend fun count(prefix: String) {
        val tokens = try {
            llm.countTokens(prefix)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null // no model loaded, or it is being swapped: the estimate stays
        }
        if (tokens != null && tokens > 0) countedPrefix = prefix to tokens
    }

    /** The system prompt and tools as every prompt starts (the part the warm-up caches). */
    internal fun staticPrefix(): String = ChatPrompts.build(
        format = llm.chatFormat,
        messages = listOf(PromptMessage(PromptMessage.Role.SYSTEM, systemPrompt(profile))),
        tools = tools(),
        addGenerationPrompt = false,
    )

    /** Drops the oldest turns until the prompt (≈3 chars/token) leaves room for the reply. */
    private fun trimToContext(history: List<ChatMessage>, mode: InferenceMode): List<ChatMessage> {
        val reserve = minOf(GenerationParams.forMode(mode).maxTokens, llm.contextSize / 2)
        var window = history
        while (window.size > 1 && estimateTokens(buildPrompt(window, mode)) + reserve > llm.contextSize) {
            val shorter = dropOldestTurn(window)
            if (shorter.size == window.size) break
            window = shorter
        }
        return window
    }

    private fun dropOldestTurn(window: List<ChatMessage>): List<ChatMessage> {
        if (window.size <= 1) return window
        val rest = window.drop(1)
        val nextUser = rest.indexOfFirst { it.role == ChatRole.USER }
        return if (nextUser <= 0) rest else rest.drop(nextUser)
    }

    private fun paramsFor(mode: InferenceMode, prompt: String, config: ModelConfig? = null): GenerationParams {
        // AI_CORE: the Model Lab profile (sampling and length only; the prompt is unchanged).
        val base = if (features.aiCore && config != null) ModelProfiles.params(mode, config.profile, config.custom) else GenerationParams.forMode(mode)
        val room = (llm.contextSize - promptTokens(prompt) - 16).coerceAtLeast(64)
        return base.copy(maxTokens = minOf(base.maxTokens, room))
    }

    private fun estimateTokens(text: String) = text.length / 3

    private fun modelUsable(): Boolean = when (llm.state.value) {
        EngineState.NoModel, is EngineState.Unsupported -> false
        else -> true
    }

    private fun friendlyError(e: LlmException): String = when (e) {
        is LlmException.ModelNotAvailable ->
            "The on-device AI model isn't downloaded yet. Open Settings ▸ AI model to get it (≈1.1 GB, one time). " +
                "Quick commands like \"open Spotify\" or \"timer 5 min\" already work."
        else -> e.message ?: "The AI model failed to respond."
    }

    private fun newMessage(conversationId: String, role: ChatRole, content: String, mode: InferenceMode) = ChatMessage(
        id = 0,
        conversationId = conversationId,
        role = role,
        content = content,
        thinking = null,
        toolCalls = emptyList(),
        status = MessageStatus.COMPLETE,
        mode = mode,
        tokensPerSecond = null,
        createdAt = System.currentTimeMillis(),
    )

    private fun newId() = UUID.randomUUID().toString().take(12)

    private companion object {
        const val MAX_TOOL_ROUNDS = 3
        const val HISTORY_LIMIT = 40

        /** CHAT_CONTEXT: enough messages for 15 questions (5 whole, 10 as lines) with tool rounds. */
        const val CONTEXT_HISTORY_LIMIT = 80

        /** The turn's answer is the newest message. */
        const val READ_ALOUD_LOOKBACK = 1
    }
}
