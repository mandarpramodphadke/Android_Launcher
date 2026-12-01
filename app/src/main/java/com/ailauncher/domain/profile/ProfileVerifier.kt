package com.ailauncher.domain.profile

import com.ailauncher.domain.automation.Routine
import com.ailauncher.domain.model.Memory
import kotlinx.serialization.json.JsonObject

/**
 * After an import, reads the phone back and checks that what the file asked for is really there
 * (restoration is verified, not just parsing). Settings must hold the imported values (except
 * those the import reported as skipped); records must all be present, apart from those AI
 * Launcher's own limits leave out (the newest [Memory.MAX_COUNT] memories, [Routine.MAX_ROUTINES]
 * routines, [ProfileValidator.KEPT_HISTORY] recent searches), which make the result "partly".
 */
object ProfileVerifier {

    fun verify(
        category: ProfileCategory,
        imported: ProfileCategories,
        after: ProfileCategories,
        skippedSettings: Set<String>,
        expectedRecords: Int,
        now: Long = System.currentTimeMillis(),
    ): CategoryResult {
        val limits = ArrayList<String>()
        fun settingsMismatch(wanted: JsonObject?, current: JsonObject?): List<String> =
            wanted.orEmpty().filter { (k, v) -> k !in skippedSettings && current?.get(k) != v }.keys.toList()
        val problems: List<String> = when (category) {
            ProfileCategory.APPEARANCE -> settingsMismatch(imported.appearance, after.appearance)
            ProfileCategory.GESTURES -> settingsMismatch(imported.gestures, after.gestures)
            ProfileCategory.PRIVACY_PREFERENCES -> settingsMismatch(imported.privacyPreferences, after.privacyPreferences)
            ProfileCategory.AI_CONFIGURATION -> settingsMismatch(imported.aiConfiguration?.settings, after.aiConfiguration?.settings) +
                settingsMismatch(imported.aiConfiguration?.model, after.aiConfiguration?.model)
            ProfileCategory.SEARCH_PREFERENCES -> {
                val history = imported.searchPreferences?.history.orEmpty().map { it.trim() }.filter { it.isNotEmpty() && it.length <= 100 }.distinctBy { it.lowercase() }
                if (history.size > ProfileValidator.KEPT_HISTORY) limits += "AI Launcher keeps the ${ProfileValidator.KEPT_HISTORY} most recent searches"
                settingsMismatch(imported.searchPreferences?.settings, after.searchPreferences?.settings) +
                    missing(history.take(ProfileValidator.KEPT_HISTORY), after.searchPreferences?.history.orEmpty()) { it.lowercase() }
            }
            ProfileCategory.LAUNCHER -> settingsMismatch(imported.launcher?.settings, after.launcher?.settings) +
                missing(imported.launcher?.folders.orEmpty().filter { it.name.isNotBlank() && it.name.length <= 60 && it.packages.all(ProfileValidator::validPackage) }, after.launcher?.folders.orEmpty(), ProfileKeys::folder)
            ProfileCategory.AI_MEMORIES -> {
                val wanted = imported.aiMemories.orEmpty().filter { ProfileValidator.memoryOk(it) && (it.expiresAt == null || it.expiresAt > now) }
                val kept = after.aiMemories.orEmpty()
                // Only the newest memories are kept: older imported ones may have made way.
                val floor = if (kept.size >= Memory.MAX_COUNT) kept.minOf { it.createdAt } else Long.MIN_VALUE
                val lost = missing(wanted.filter { it.createdAt <= floor }, kept) { ProfileKeys.memory(it.text) }
                if (lost.isNotEmpty()) limits += "AI Launcher keeps the newest ${Memory.MAX_COUNT} memories; ${lost.size} older one(s) weren't added"
                missing(wanted.filter { it.createdAt > floor }, kept) { ProfileKeys.memory(it.text) }
            }
            ProfileCategory.ASSISTANT_HISTORY -> missing(
                imported.assistantHistory.orEmpty().filter { it.role in setOf("user", "assistant") && it.text.length <= ProfileValidator.MAX_CHAT_TEXT && it.at > 0 },
                after.assistantHistory.orEmpty(),
                ProfileKeys::chat,
            )
            ProfileCategory.PRODUCTIVITY -> settingsMismatch(imported.productivity?.settings, after.productivity?.settings) +
                missing(imported.productivity?.todos.orEmpty().filter(ProfileValidator::todoOk), after.productivity?.todos.orEmpty(), ProfileKeys::todo) +
                missing(imported.productivity?.planner.orEmpty().filter(ProfileValidator::plannerOk), after.productivity?.planner.orEmpty(), ProfileKeys::planner)
            ProfileCategory.AUTOMATION -> {
                val lost = missing(imported.automation.orEmpty().filter { ProfileValidator.routineOf(it) != null }, after.automation.orEmpty(), ProfileKeys::routine)
                if (lost.isNotEmpty() && after.automation.orEmpty().size >= Routine.MAX_ROUTINES) {
                    limits += "AI Launcher keeps at most ${Routine.MAX_ROUTINES} routines; ${lost.size} weren't added"
                    emptyList()
                } else {
                    lost
                }
            }
            ProfileCategory.APP_ORGANIZATION -> missing(
                imported.appOrganization?.aliases.orEmpty().filter { it.alias.isNotBlank() && it.alias.length <= 60 && ProfileValidator.validComponent(it.app) },
                after.appOrganization?.aliases.orEmpty(),
                ProfileKeys::alias,
            )
        }
        val notes = buildList {
            if (skippedSettings.isNotEmpty()) add("Skipped: ${skippedSettings.sorted().joinToString()}")
            addAll(limits)
        }
        return when {
            problems.isNotEmpty() -> CategoryResult(category, CategoryOutcome.FAILED, "Not found after import: ${problems.take(5).joinToString()}${if (problems.size > 5) "…" else ""}")
            notes.isEmpty() -> CategoryResult(category, CategoryOutcome.IMPORTED, "$expectedRecords item(s) checked on the phone")
            else -> CategoryResult(category, CategoryOutcome.PARTLY, notes.joinToString(". "))
        }
    }

    private fun <T> missing(wanted: List<T>, current: List<T>, key: (T) -> String): List<String> {
        val have = current.mapTo(HashSet(), key)
        return wanted.map(key).filter { it !in have }
    }
}
