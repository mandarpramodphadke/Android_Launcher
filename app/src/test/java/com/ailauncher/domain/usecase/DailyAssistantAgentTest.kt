package com.ailauncher.domain.usecase

import com.ailauncher.domain.action.ActionExecutor
import com.ailauncher.domain.action.ActionResult
import com.ailauncher.domain.ai.DeviceSetting
import com.ailauncher.domain.ai.ToggleState
import com.ailauncher.domain.ai.ToolCommand
import com.ailauncher.domain.ai.ToolNames
import com.ailauncher.domain.model.AssistantFeatures
import com.ailauncher.domain.model.ChatMessage
import com.ailauncher.domain.model.ChatRole
import com.ailauncher.domain.model.InferenceMode
import com.ailauncher.domain.model.MessageStatus
import com.ailauncher.domain.model.ToolInvocation
import com.ailauncher.domain.model.ToolStatus
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Test

/** DAILY_ASSISTANT through the real agent: answered on the phone, Do Not Disturb asks first, regenerate. */
class DailyAssistantAgentTest {

    /** Answers the daily tools like the phone would; Do Not Disturb is [dnd] ("on", "off"). */
    private class DailyExecutor(private val dnd: String) : ActionExecutor {
        val commands = mutableListOf<ToolCommand>()
        override suspend fun execute(command: ToolCommand): ActionResult {
            commands += command
            return when (command) {
                ToolCommand.PrepareWorkMode -> ActionResult.ok(
                    "Work mode: 2 apps and 1 task",
                    buildJsonObject { put("summary", "Work mode: 2 apps and 1 task") },
                    buildJsonObject {
                        put("kind", "work_mode")
                        put("dnd", dnd)
                    },
                )
                ToolCommand.PlanNextStep -> ActionResult.ok("Do “Report” now", buildJsonObject { put("suggestion", "Do “Report” now") }, buildJsonObject { put("kind", "timeline") })
                else -> ActionResult.ok("ok")
            }
        }
    }

    private val chat = InMemoryChat()

    private fun agent(llm: ScriptedLlm, executor: ActionExecutor = RecordingExecutor(), daily: Boolean = true) = ChatAgent(
        llm = llm,
        chatRepository = chat,
        actionExecutor = executor,
        settingsRepository = MutableSettings(),
        folderRepository = NoFolders(),
        scope = CoroutineScope(Dispatchers.Unconfined),
        features = AssistantFeatures(betterAnswers = true, aiCore = true, dailyAssistant = daily),
    )

    @Test
    fun whatToDoNextIsAnsweredOnThePhoneWithoutTheModel() = runBlocking<Unit> {
        val llm = ScriptedLlm()
        val executor = DailyExecutor(dnd = "on")
        agent(llm, executor).send("What should I do next?", InferenceMode.FAST_ACTION).join()
        assertThat(executor.commands).containsExactly(ToolCommand.PlanNextStep)
        assertThat(llm.prompts).isEmpty()
        val reply = chat.messages.last()
        assertThat(reply.toolCalls.map { it.name to it.status }).containsExactly(ToolNames.PLAN_NEXT_STEP to ToolStatus.SUCCEEDED)
        assertThat(reply.toolCalls.single().resultMessage).isEqualTo("Do “Report” now")
    }

    @Test
    fun workModeOffersDoNotDisturbAsACardThatAsksFirst() = runBlocking<Unit> {
        val executor = DailyExecutor(dnd = "off")
        val agent = agent(ScriptedLlm(), executor)
        agent.send("prepare work mode", InferenceMode.FAST_ACTION).join()
        val reply = chat.messages.last()
        assertThat(reply.toolCalls.map { it.name to it.status }).containsExactly(
            ToolNames.PREPARE_WORK_MODE to ToolStatus.SUCCEEDED,
            ToolNames.TOGGLE_SETTING to ToolStatus.AWAITING_CONFIRMATION,
        ).inOrder()
        assertThat(reply.toolCalls[1].summary).isEqualTo("Turn on Do Not Disturb")
        // Nothing changed until the user confirms.
        assertThat(executor.commands).containsExactly(ToolCommand.PrepareWorkMode)
        agent.confirmTool(reply.id, reply.toolCalls[1].id)
        assertThat(executor.commands.last()).isEqualTo(ToolCommand.ToggleSetting(DeviceSetting.DND, ToggleState.ON))
    }

    @Test
    fun withDoNotDisturbAlreadyOnNothingIsOffered() = runBlocking<Unit> {
        agent(ScriptedLlm(), DailyExecutor(dnd = "on")).send("work mode", InferenceMode.FAST_ACTION).join()
        assertThat(chat.messages.last().toolCalls.map { it.name }).containsExactly(ToolNames.PREPARE_WORK_MODE)
    }

    @Test
    fun regenerateReplacesTheLastAnswerWithANewOne() = runBlocking<Unit> {
        val llm = ScriptedLlm("Penguins can't fly.", "Penguins swim instead of flying.")
        val agent = agent(llm)
        agent.send("Tell me a fact about penguins", InferenceMode.FAST_ACTION).join()
        assertThat(chat.messages.map { it.role to it.content }).containsExactly(
            ChatRole.USER to "Tell me a fact about penguins",
            ChatRole.ASSISTANT to "Penguins can't fly.",
        ).inOrder()
        assertThat(agent.canRegenerate(chat.messages)).isTrue()

        agent.regenerate(InferenceMode.FAST_ACTION).join()
        assertThat(chat.messages.map { it.role to it.content }).containsExactly(
            ChatRole.USER to "Tell me a fact about penguins",
            ChatRole.ASSISTANT to "Penguins swim instead of flying.",
        ).inOrder()
        // The model saw the same conversation both times.
        assertThat(llm.prompts).hasSize(2)
        assertThat(llm.prompts[1]).isEqualTo(llm.prompts[0])
    }

    @Test
    fun answersThatChangedThePhoneOrCameFromAQuickCommandAreNotRegenerated() {
        val agent = agent(ScriptedLlm())
        fun history(userText: String, vararg calls: ToolInvocation) = listOf(
            message(1, ChatRole.USER, userText),
            message(2, ChatRole.ASSISTANT, "Done.", calls.toList()),
        )
        fun call(name: String, args: JsonObject, status: ToolStatus = ToolStatus.SUCCEEDED) = ToolInvocation("c", name, args, status)

        val alarm = call(ToolNames.SET_ALARM, buildJsonObject { put("hour", 7); put("minute", 0) })
        assertThat(agent.canRegenerate(history("wake me at seven", alarm))).isFalse()
        // An action that was cancelled changed nothing.
        assertThat(agent.canRegenerate(history("wake me at seven", alarm.copy(status = ToolStatus.CANCELLED)))).isTrue()
        // A reading tool is fine to run again.
        assertThat(agent.canRegenerate(history("how's my day", call(ToolNames.GET_TODAY_AGENDA, JsonObject(emptyMap()))))).isTrue()
        // A quick command is answered on the phone: nothing for the model to write again.
        assertThat(agent.canRegenerate(history("timer 5 min"))).isFalse()
        // The last message must be the model's answer.
        assertThat(agent.canRegenerate(listOf(message(1, ChatRole.USER, "hello")))).isFalse()
        // Off in this build.
        assertThat(agent(ScriptedLlm(), daily = false).canRegenerate(history("hello"))).isFalse()
    }

    private fun message(id: Long, role: ChatRole, content: String, calls: List<ToolInvocation> = emptyList()) =
        ChatMessage(id, "default", role, content, null, calls, MessageStatus.COMPLETE, InferenceMode.FAST_ACTION, null, id)
}
