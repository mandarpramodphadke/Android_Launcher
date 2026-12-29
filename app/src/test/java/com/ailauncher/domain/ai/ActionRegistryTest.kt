package com.ailauncher.domain.ai

import com.ailauncher.domain.model.ContactActionType
import com.ailauncher.domain.model.FileTypeFilter
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test

/** AI_ACTIONS (1.24): one table of every action, and it agrees with what the model is told. */
class ActionRegistryTest {

    private val toolNames: List<String> = ToolNames::class.java.declaredFields
        .filter { it.type == String::class.java && java.lang.reflect.Modifier.isStatic(it.modifiers) }
        .map { it.get(null) as String }

    @Test
    fun everyToolHasExactlyOneSpec() {
        assertThat(toolNames).isNotEmpty()
        assertThat(ActionRegistry.ALL.map { it.name }).containsExactlyElementsIn(toolNames)
        assertThat(ActionRegistry.ALL.map { it.name }.toSet()).hasSize(ActionRegistry.ALL.size)
    }

    @Test
    fun theModelIsToldOnlyAboutModelTools() {
        val declared = ToolDefinitions.forContext(8192, deviceInfo = true, memory = true, troubleshooting = true, routine = true)
            .map { (it["function"] as JsonObject)["name"]!!.jsonPrimitive.content }
        assertThat(ActionRegistry.ALL.filter { it.modelTool }.map { it.name }).containsExactlyElementsIn(declared)
        // The launcher actions stay out of the prompt (and so out of the KV cache).
        assertThat(declared).containsNoneOf(ToolNames.FIND_APP, ToolNames.PIN_APP, ToolNames.ADD_APP_TO_FOLDER, ToolNames.CHANGE_LOOK, ToolNames.OPEN_SETTINGS_SCREEN)
    }

    @Test
    fun whatRunsAtOnceIsWhatRanAtOnceBefore() {
        // The rule before 1.24: reading tools, opening apps when allowed, saving memories.
        fun before(command: ToolCommand, allowed: Boolean) = command.isReadOnly ||
            (command is ToolCommand.LaunchApp && allowed) ||
            (command is ToolCommand.ManageMemory && command.action == MemoryAction.SAVE)
        val older = listOf(
            ToolCommand.SetAlarm(7, 0, null, emptyList()),
            ToolCommand.SetTimer(60, null),
            ToolCommand.CreateReminder("Call", 0),
            ToolCommand.LaunchApp("Maps"),
            ToolCommand.ToggleSetting(DeviceSetting.DND, ToggleState.ON),
            ToolCommand.SortApps,
            ToolCommand.GetTodayAgenda,
            ToolCommand.GetDeviceInfo,
            ToolCommand.ManageMemory(MemoryAction.SAVE, "x"),
            ToolCommand.ManageMemory(MemoryAction.FORGET, "x"),
            ToolCommand.ManageMemory(MemoryAction.LIST),
            ToolCommand.ListUnusedApps(null),
            ToolCommand.FindLargestFiles(5, FileTypeFilter.ALL),
            ToolCommand.ManageTodo(TodoAction.ADD, "x"),
            ToolCommand.ManageTodo(TodoAction.LIST),
            ToolCommand.ManagePlanner(PlannerAction.GET_DAY_PLAN),
            ToolCommand.ManagePlanner(PlannerAction.REMOVE_BLOCK, blockId = 1),
            ToolCommand.SummarizeNotifications(),
            ToolCommand.ContactAction(ContactActionType.CALL, "Mum", null),
            ToolCommand.PlanNextStep,
            ToolCommand.PrepareWorkMode,
        )
        for (command in older) {
            for (allowed in listOf(true, false)) {
                assertThat(ActionRegistry.autoRuns(command, allowed)).isEqualTo(before(command, allowed))
            }
        }
        // The launcher actions run at once: asked for in so many words, checked and undoable.
        listOf(
            ToolCommand.FindApp("Maps"),
            ToolCommand.PinApp("Maps"),
            ToolCommand.AddAppToFolder("Maps", "Travel"),
            ToolCommand.ChangeLook(LookOption.ACCENT, "#2F6BFF"),
            ToolCommand.OpenSettingsScreen(SettingsScreen.WIFI),
        ).forEach { assertThat(ActionRegistry.autoRuns(it, openAppsWithoutAsking = false)).isTrue() }
    }
}
