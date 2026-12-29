package com.ailauncher.domain.usecase

import com.ailauncher.domain.action.ActionExecutor
import com.ailauncher.domain.action.ActionResult
import com.ailauncher.domain.ai.LookOption
import com.ailauncher.domain.ai.ToolCommand
import com.ailauncher.domain.ai.ToolNames
import com.ailauncher.domain.model.AppCategory
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.AppSyncResult
import com.ailauncher.domain.model.AssistantFeatures
import com.ailauncher.domain.model.CategorySource
import com.ailauncher.domain.model.DeclaredCategory
import com.ailauncher.domain.model.DetailedCategory
import com.ailauncher.domain.model.InferenceMode
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.ToolStatus
import com.ailauncher.domain.repository.AppRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Test

/** AI_ACTIONS (1.24) through the real agent: several steps in one reply, in order, without the model. */
class ActionPlanAgentTest {

    /** Runs every step; [failing] tool names fail. Finding an app answers with its name. */
    private class StepExecutor(private val failing: Set<String> = emptySet()) : ActionExecutor {
        val commands = mutableListOf<ToolCommand>()
        override suspend fun execute(command: ToolCommand): ActionResult {
            commands += command
            if (command.toolName in failing) return ActionResult.fail("No")
            return when (command) {
                is ToolCommand.FindApp -> ActionResult.ok("Found Spotify", buildJsonObject { put("app", "Spotify") })
                else -> ActionResult.ok("ok")
            }
        }
    }

    private class Apps(labels: List<String>) : AppRepository {
        override val apps: Flow<List<AppInfo>> = flowOf(
            labels.map {
                AppInfo(
                    componentKey = "pkg.$it/.Main", packageName = "pkg.$it", activityName = ".Main", systemLabel = it, customLabel = null,
                    category = AppCategory.MEDIA, categorySource = CategorySource.SYSTEM, isHidden = false, dockPosition = null,
                    launchCount = 0, lastLaunchedAt = 0, isSystemApp = false, installedAt = 0, updatedAt = 0,
                )
            },
        )
        override suspend fun sync() = AppSyncResult(emptyList(), emptyList(), emptyList())
        override suspend fun launch(app: AppInfo) = true
        override fun openAppInfo(packageName: String) = Unit
        override fun requestUninstall(packageName: String) = Unit
        override suspend fun setHidden(componentKey: String, hidden: Boolean) = Unit
        override suspend fun setCustomLabel(componentKey: String, label: String?) = Unit
        override suspend fun setCategory(packageName: String, category: AppCategory, source: CategorySource) = Unit
        override suspend fun setCategories(categories: Map<String, AppCategory>, source: CategorySource) = Unit
        override suspend fun resetAutomaticCategories() = Unit
        override suspend fun pinToDock(componentKey: String) = true
        override suspend fun unpinFromDock(componentKey: String) = Unit
        override suspend fun moveInDock(componentKey: String, offset: Int) = Unit
        override suspend fun addAlias(componentKey: String, alias: String) = Unit
        override suspend fun removeAlias(alias: String) = Unit
        override suspend fun ensureDefaultDock() = Unit
        override fun systemCategoryOf(packageName: String): AppCategory? = null
        override suspend fun setDetailedCategories(categories: Map<String, DetailedCategory>, source: CategorySource) = Unit
        override fun declaredCategoryOf(packageName: String): DeclaredCategory? = null
    }

    private val chat = InMemoryChat()

    private fun agent(
        executor: ActionExecutor,
        actions: Boolean = true,
        settings: LauncherSettings = LauncherSettings(),
        llm: ScriptedLlm = ScriptedLlm(),
    ) = ChatAgent(
        llm = llm,
        chatRepository = chat,
        actionExecutor = executor,
        settingsRepository = MutableSettings(settings),
        folderRepository = NoFolders(),
        scope = CoroutineScope(Dispatchers.Unconfined),
        features = AssistantFeatures(betterAnswers = true, aiCore = true, dailyAssistant = true, actions = actions),
        appRepository = Apps(listOf("Spotify", "Maps")),
    )

    @Test
    fun theBriefsExampleRunsEveryStepInOrder() = runBlocking<Unit> {
        val llm = ScriptedLlm()
        val executor = StepExecutor()
        agent(executor, llm = llm).send("Find Spotify, add it to favorites, and put it in my Music folder", InferenceMode.FAST_ACTION).join()
        assertThat(executor.commands).containsExactly(
            ToolCommand.FindApp("Spotify"),
            ToolCommand.PinApp("Spotify", true),
            ToolCommand.AddAppToFolder("Spotify", "Music"),
        ).inOrder()
        val reply = chat.messages.last()
        assertThat(reply.toolCalls.map { it.name to it.status }).containsExactly(
            ToolNames.FIND_APP to ToolStatus.SUCCEEDED,
            ToolNames.PIN_APP to ToolStatus.SUCCEEDED,
            ToolNames.ADD_APP_TO_FOLDER to ToolStatus.SUCCEEDED,
        ).inOrder()
        assertThat(reply.content).isEqualTo("Done: all 3 steps.")
        // The phone did it all: the model was never woken.
        assertThat(llm.prompts).isEmpty()
    }

    @Test
    fun aStepThatFailsStopsTheRest() = runBlocking<Unit> {
        val executor = StepExecutor(failing = setOf(ToolNames.CHANGE_LOOK))
        agent(executor).send("change the accent colour to blue, then switch the drawer to 2 columns", InferenceMode.FAST_ACTION).join()
        // Only the first step ran.
        assertThat(executor.commands).containsExactly(ToolCommand.ChangeLook(LookOption.ACCENT, "#2F6BFF"))
        val reply = chat.messages.last()
        assertThat(reply.toolCalls.map { it.status }).containsExactly(ToolStatus.FAILED, ToolStatus.CANCELLED).inOrder()
        assertThat(reply.toolCalls[1].resultMessage).isEqualTo("Skipped, because step 1 didn't work")
        assertThat(reply.content).isEqualTo("Step 1 of 2 didn't work, so I stopped there.")
    }

    @Test
    fun whenAStepAsksFirstEveryChangeWaitsForTheUser() = runBlocking<Unit> {
        val executor = StepExecutor()
        val agent = agent(executor)
        agent.send("find Maps and set a timer for 5 minutes", InferenceMode.FAST_ACTION).join()
        // Reading runs; the timer asks, as it always has.
        assertThat(executor.commands).containsExactly(ToolCommand.FindApp("Maps"))
        val reply = chat.messages.last()
        assertThat(reply.toolCalls.map { it.status }).containsExactly(ToolStatus.SUCCEEDED, ToolStatus.AWAITING_CONFIRMATION).inOrder()
        agent.confirmTool(reply.id, reply.toolCalls[1].id)
        assertThat(executor.commands.last()).isEqualTo(ToolCommand.SetTimer(300, null))
    }

    @Test
    fun itInTheNextMessageIsTheAppJustNamed() = runBlocking<Unit> {
        val executor = StepExecutor()
        val agent = agent(executor, settings = LauncherSettings(autoConfirmAppLaunch = true))
        agent.send("find spotify", InferenceMode.FAST_ACTION).join()
        agent.send("open it", InferenceMode.FAST_ACTION).join()
        // "Spotify" as the find step reported it, not as typed.
        assertThat(executor.commands.last()).isEqualTo(ToolCommand.LaunchApp("Spotify"))
        // A new conversation forgets it: "pin it" goes to the model, nothing is pinned.
        agent.clearConversation()
        agent.send("pin it", InferenceMode.FAST_ACTION).join()
        assertThat(executor.commands.filterIsInstance<ToolCommand.PinApp>()).isEmpty()
    }

    @Test
    fun withoutTheFlagNothingChanges() = runBlocking<Unit> {
        val executor = StepExecutor()
        val llm = ScriptedLlm("I can't do that here.")
        agent(executor, actions = false, llm = llm).send("add Spotify to my favourites", InferenceMode.FAST_ACTION).join()
        assertThat(executor.commands).isEmpty()
        assertThat(llm.prompts).hasSize(1)
        assertThat(llm.prompts.single()).doesNotContain(ToolNames.PIN_APP)
    }
}
