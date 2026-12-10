package com.ailauncher.domain.ai

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.JsonObject
import org.junit.Test

/** DAILY_ASSISTANT: the quick commands and their routing; nothing changes with the feature off. */
class DailyAssistantCommandsTest {

    private val on = QuickCommandParser(betterAnswers = true, memory = true, troubleshooting = true, dailyAssistant = true)
    private val off = QuickCommandParser(betterAnswers = true, memory = true, troubleshooting = true, dailyAssistant = false)

    @Test
    fun whatToDoNextInItsUsualForms() {
        listOf(
            "What should I do next?",
            "what do i do next",
            "So what should I work on now?",
            "What should I focus on today?",
            "what's my next task",
            "Plan my next step",
            "What's next for me?",
            "what's next on my list",
            "What should I do first today?",
            "what to do next",
        ).forEach { assertThat(on.parse(it)).isEqualTo(ToolCommand.PlanNextStep) }
    }

    @Test
    fun barePhrasesThatFollowTheConversationStayWithTheModel() {
        listOf("What should I do?", "what now?", "What's next?", "what should i do about it").forEach {
            assertThat(on.parse(it)).isNull()
        }
    }

    @Test
    fun workModeInItsUsualForms() {
        listOf(
            "Prepare work mode",
            "start work mode",
            "Work mode",
            "turn on work mode",
            "switch to work mode",
            "get ready for work",
            "Let's start working",
            "start my workday",
            "I'm starting work",
        ).forEach { assertThat(on.parse(it)).isEqualTo(ToolCommand.PrepareWorkMode) }
        // Do Not Disturb and opening apps are unchanged.
        assertThat(on.parse("turn on do not disturb")).isEqualTo(ToolCommand.ToggleSetting(DeviceSetting.DND, ToggleState.ON))
        assertThat(on.parse("open slack")).isEqualTo(ToolCommand.LaunchApp("slack"))
        assertThat(on.parse("summarize my day")).isEqualTo(ToolCommand.GetTodayAgenda)
    }

    @Test
    fun aSlowPhoneGetsTheHealthCheck() {
        listOf("my phone is so slow", "My phone keeps freezing", "why does my phone lag?", "make my phone faster", "Why is my phone slow?").forEach {
            assertThat(on.parse(it)).isEqualTo(ToolCommand.GetSystemHealth(HealthTopic.OVERVIEW))
        }
        // Without the feature only the 1.12 question is understood.
        assertThat(off.parse("Why is my phone slow?")).isEqualTo(ToolCommand.GetSystemHealth(HealthTopic.OVERVIEW))
        assertThat(off.parse("my phone is so slow")).isNull()
    }

    @Test
    fun withTheFeatureOffNothingNewIsRecognised() {
        assertThat(off.parse("What should I do next?")).isNull()
        assertThat(off.parse("prepare work mode")).isNotEqualTo(ToolCommand.PrepareWorkMode)
        assertThat(off.parse("start work mode")).isNotEqualTo(ToolCommand.PrepareWorkMode)
    }

    @Test
    fun theRouterRunsTheSameCommandsAgain() {
        val router = ToolRouter()
        listOf(ToolCommand.PlanNextStep, ToolCommand.PrepareWorkMode).forEach { command ->
            assertThat(command.isReadOnly).isTrue()
            assertThat(command.answersItself).isTrue()
            val args = router.canonicalArguments(command)
            assertThat(args).isEqualTo(JsonObject(emptyMap()))
            val routed = router.route(RawToolCall(command.toolName, args))
            assertThat((routed as ToolRouting.Valid).command).isEqualTo(command)
        }
        assertThat(router.summarize(ToolCommand.PlanNextStep)).isEqualTo("Work out what to do next")
        assertThat(router.summarize(ToolCommand.PrepareWorkMode)).isEqualTo("Prepare work mode")
        assertThat(ToolCommand.GetTodayAgenda.answersItself).isFalse()
    }

    @Test
    fun theModelIsNotToldAboutTheQuickOnlyTools() {
        val tools = ToolDefinitions.forContext(8192, deviceInfo = true, memory = true, troubleshooting = true).toString()
        assertThat(tools).doesNotContain(ToolNames.PLAN_NEXT_STEP)
        assertThat(tools).doesNotContain(ToolNames.PREPARE_WORK_MODE)
    }
}
