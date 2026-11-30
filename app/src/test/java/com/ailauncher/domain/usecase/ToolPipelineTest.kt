package com.ailauncher.domain.usecase

import com.ailauncher.domain.action.ActionExecutor
import com.ailauncher.domain.action.ActionResult
import com.ailauncher.domain.action.ToolChecks
import com.ailauncher.domain.action.ToolError
import com.ailauncher.domain.ai.AppAspect
import com.ailauncher.domain.ai.HealthTopic
import com.ailauncher.domain.ai.ToolCommand
import com.ailauncher.domain.model.AssistantFeatures
import com.ailauncher.domain.model.InferenceMode
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import java.io.IOException
import java.time.ZoneOffset
import java.time.ZonedDateTime

/** AI_CORE: time limits, a retry for reading tools only, failures the model can read, verified alarms, no doubled calls. */
class ToolPipelineTest {

    @Test
    fun readingToolsGetLongerAndMayRetry() {
        val health = ToolCommand.GetSystemHealth(HealthTopic.STORAGE)
        val alarm = ToolCommand.SetAlarm(7, 0, null, emptyList())
        assertThat(ToolChecks.timeoutMillis(health)).isEqualTo(ToolChecks.READ_TIMEOUT_MILLIS)
        assertThat(ToolChecks.timeoutMillis(alarm)).isEqualTo(ToolChecks.ACTION_TIMEOUT_MILLIS)
        assertThat(ToolChecks.mayRetry(health, IOException("busy"))).isTrue()
        // An action could run twice; a missing permission won't appear by trying again.
        assertThat(ToolChecks.mayRetry(alarm, IOException("busy"))).isFalse()
        assertThat(ToolChecks.mayRetry(health, SecurityException("no"))).isFalse()
        assertThat(ToolChecks.mayRetry(ToolCommand.GetAppDetails("Maps", AppAspect.DETAILS), IllegalArgumentException())).isFalse()
    }

    @Test
    fun failuresCarryACodeAndAFix() {
        assertThat(ToolError.of(SecurityException())).isEqualTo(ToolError.PERMISSION)
        assertThat(ToolError.of(UnsupportedOperationException())).isEqualTo(ToolError.UNAVAILABLE)
        assertThat(ToolError.of(IllegalStateException())).isEqualTo(ToolError.FAILED)
        val result = ActionResult.fail("Android didn't allow that.", ToolError.PERMISSION, "Allow it in Settings.")
        assertThat(result.success).isFalse()
        assertThat(result.data!!["error"]!!.jsonPrimitive.content).isEqualTo("permission_needed")
        assertThat(result.data["fix"]!!.jsonPrimitive.content).isEqualTo("Allow it in Settings.")
        // The 1.11 form stays as it was.
        assertThat(ActionResult.fail("No").data).isNull()
    }

    @Test
    fun anAlarmCountsAsSetOnlyWhenAndroidShowsIt() {
        val now = ZonedDateTime.of(2026, 11, 30, 22, 0, 0, 0, ZoneOffset.UTC)
        val tomorrow645 = now.plusDays(1).withHour(6).withMinute(45).toInstant().toEpochMilli()
        val nowMillis = now.toInstant().toEpochMilli()
        assertThat(ToolChecks.alarmMatches(tomorrow645, 6, 45, nowMillis, ZoneOffset.UTC)).isTrue()
        // Another alarm comes first, none is set, or it is long past: not confirmed.
        assertThat(ToolChecks.alarmMatches(tomorrow645, 7, 0, nowMillis, ZoneOffset.UTC)).isFalse()
        assertThat(ToolChecks.alarmMatches(null, 6, 45, nowMillis, ZoneOffset.UTC)).isFalse()
        assertThat(ToolChecks.alarmMatches(nowMillis - 60_000, 21, 59, nowMillis, ZoneOffset.UTC)).isFalse()
    }

    @Test
    fun aRepeatedCallRunsOnce() = runBlocking {
        val executor = RecordingExecutor()
        val call = "<tool_call>\n{\"name\": \"toggle_setting\", \"arguments\": {\"setting\": \"flashlight\", \"state\": \"on\"}}\n</tool_call>"
        val agent = agent(ScriptedLlm("$call\n$call\n<tool_call>\n{\"name\": \"set_timer\", \"arguments\": {\"seconds\": 300}}\n</tool_call>"), executor, aiCore = true)
        agent.send("it's dark in here and I need 5 minutes", InferenceMode.FAST_ACTION).join()
        assertThat(ToolChecks.repeats(listOf("a", "b", "a", "a", "c"))).containsExactly(2, 3)
        // Actions wait for confirmation; what matters is that only two cards were made.
        val cards = toolCards()
        assertThat(cards.map { it.name }).containsExactly("toggle_setting", "set_timer").inOrder()
    }

    @Test
    fun theModelReadsTheFailureCode() = runBlocking {
        val failing = object : ActionExecutor {
            override suspend fun execute(command: ToolCommand) =
                ActionResult.fail("I couldn't find \"Fotos\".", ToolError.NOT_FOUND)
        }
        val llm = ScriptedLlm(
            "<tool_call>\n{\"name\": \"get_app_details\", \"arguments\": {\"appName\": \"Fotos\"}}\n</tool_call>",
            "I couldn't find an app called Fotos on your phone.",
        )
        val agent = agent(llm, failing, aiCore = true)
        agent.send("how big is the fotos app and what can it access?", InferenceMode.FAST_ACTION).join()
        assertThat(llm.prompts).hasSize(2)
        assertThat(llm.prompts[1]).contains("<tool_response>\n{\"status\": \"error\", \"error\": \"not_found\", \"message\": \"I couldn't find \\\"Fotos\\\".\"}\n</tool_response>")
    }

    private val chat = InMemoryChat()

    private fun agent(llm: ScriptedLlm, executor: ActionExecutor, aiCore: Boolean) = ChatAgent(
        llm = llm,
        chatRepository = chat,
        actionExecutor = executor,
        settingsRepository = MutableSettings(),
        folderRepository = NoFolders(),
        scope = CoroutineScope(Dispatchers.Unconfined),
        features = AssistantFeatures(betterAnswers = true, memory = true, aiCore = aiCore),
        memoryRepository = ListMemories(),
    )

    private suspend fun toolCards() = chat.messages("default", 50).flatMap { it.toolCalls }
}
