package com.ailauncher.domain.usecase

import com.ailauncher.domain.ai.SystemPrompts
import com.ailauncher.domain.model.AssistantFeatures
import com.ailauncher.domain.model.ChatMessage
import com.ailauncher.domain.model.ChatRole
import com.ailauncher.domain.model.InferenceMode
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.MessageStatus
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime

/** AI_CORE: only the memories that matter to a request reach the prompt, next to that request. */
class ContextualMemoryTest {

    private val memories = ListMemories()
    private val settings = MutableSettings()

    private fun agent() = ChatAgent(
        llm = ScriptedLlm(),
        chatRepository = InMemoryChat(),
        actionExecutor = RecordingExecutor(),
        settingsRepository = settings,
        folderRepository = NoFolders(),
        scope = CoroutineScope(Dispatchers.Unconfined),
        features = AssistantFeatures(betterAnswers = true, memory = true, aiCore = true),
        memoryRepository = memories,
    )

    private val sentAt = ZonedDateTime.of(2026, 11, 23, 10, 15, 0, 0, ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun ask(text: String) = listOf(ChatMessage(1, "default", ChatRole.USER, text, null, emptyList(), MessageStatus.COMPLETE, InferenceMode.FAST_ACTION, null, sentAt))

    private suspend fun saveUsual() = listOf(
        "I'm vegetarian",
        "My wife's birthday is 4 March",
        "My car is parked on level 3 of the mall",
        "My daughter Anya is 8",
        "My gym locker is number 112",
        "I work night shifts on Fridays",
    ).forEach { memories.remember(it) }

    @Test
    fun onlyRelevantMemoriesGoWithTheRequest() = runBlocking {
        val agent = agent()
        saveUsual()
        val prompt = agent.buildPrompt(ask("When is my wife's birthday?"), InferenceMode.FAST_ACTION)
        assertThat(prompt).contains("[Saved memories (the user told you these earlier; answer from them when they fit):\n- My wife's birthday is 4 March]")
        listOf("vegetarian", "level 3", "locker", "night shifts").forEach { assertThat(prompt).doesNotContain(it) }
        // The system prompt carries none of them, so the cached prefix survives every new memory.
        assertThat(agent.systemPrompt(LauncherSettings().assistant)).doesNotContain("remember")

        val alarm = agent.buildPrompt(ask("set an alarm for 6:45 tomorrow morning"), InferenceMode.FAST_ACTION)
        assertThat(alarm).doesNotContain("asked you to remember")
        // "3-day" isn't about "level 3".
        val meal = agent.buildPrompt(ask("Give me a simple 3-day meal plan"), InferenceMode.FAST_ACTION)
        assertThat(meal).contains("- I'm vegetarian")
        assertThat(meal).doesNotContain("level 3")
        assertThat(agent.buildPrompt(ask("Where did I park?"), InferenceMode.FAST_ACTION)).contains("- My car is parked on level 3 of the mall")
    }

    @Test
    fun theMemoryContextIsOnTheLatestTurnOnly() = runBlocking {
        val agent = agent()
        saveUsual()
        val history = ask("Where did I park?") + listOf(
            ChatMessage(2, "default", ChatRole.ASSISTANT, "On level 3 of the mall.", null, emptyList(), MessageStatus.COMPLETE, InferenceMode.FAST_ACTION, null, sentAt),
            ChatMessage(3, "default", ChatRole.USER, "Thanks! What's on my calendar?", null, emptyList(), MessageStatus.COMPLETE, InferenceMode.FAST_ACTION, null, sentAt),
        )
        val prompt = agent.buildPrompt(history, InferenceMode.FAST_ACTION)
        assertThat(prompt).doesNotContain(SystemPrompts.memoryContext(listOf("My car is parked on level 3 of the mall"))!!)
    }

    /** Prompts for replay against the real model (tools/llm-host-harness). */
    @Test
    fun exportsContextualMemoryPrompts() = runBlocking {
        val agent = agent()
        saveUsual()
        val dir = File("build/prompt-fixtures").apply { mkdirs() }
        mapOf(
            "birthday" to "When is my wife's birthday?",
            "parking" to "Where did I park?",
            "meal" to "Give me a simple 3-day meal plan",
            "gift" to "What should I get my daughter for her birthday?",
            "locker" to "What's my gym locker number?",
            "friday" to "Can I go to a party on Friday night?",
            "dinner" to "Suggest something easy for dinner tonight",
            "ram" to "What's the difference between RAM and storage on a phone?",
            "alarm" to "set an alarm for 6:45 tomorrow morning",
        ).forEach { (name, text) -> File(dir, "ctxmem_$name.txt").writeText(agent.buildPrompt(ask(text), InferenceMode.FAST_ACTION)) }
    }
}
