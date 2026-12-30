package com.ailauncher.domain.usecase

import com.ailauncher.domain.ai.ChatPrompts
import com.ailauncher.domain.ai.LlmEngine
import com.ailauncher.domain.ai.PromptMessage
import com.ailauncher.domain.ai.SystemPrompts
import com.ailauncher.domain.model.AppCategory
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.AssistantFeatures
import com.ailauncher.domain.model.CategorySource
import com.ailauncher.domain.model.DetailedCategory
import com.ailauncher.domain.model.GenerationEvent
import com.ailauncher.domain.model.GenerationParams
import com.ailauncher.domain.model.LlmPriority
import com.ailauncher.domain.repository.AppRepository
import com.ailauncher.domain.repository.ModelRepository
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import javax.inject.Inject

/**
 * The `sort_apps` pipeline. Categories are persisted per package, so each app is sorted once per
 * install and the drawer loads instantly afterwards.
 *
 *  1. `android:appCategory` declared by the app (exact, free)           -> SYSTEM
 *  2. Package/keyword heuristics for an instant first pass              -> HEURISTIC
 *  3. Qwen3 in Fast Action Mode, in batches, with a GBNF grammar that
 *     only admits `{"<packageName>": "<Category>", ...}`               -> AI
 *
 * User overrides ([CategorySource.USER]) are never touched.
 */
class CategorizeAppsUseCase @Inject constructor(
    private val appRepository: AppRepository,
    private val modelRepository: ModelRepository,
    private val llm: LlmEngine,
    private val features: AssistantFeatures,
) {
    data class Progress(val done: Int, val total: Int)

    /** @return the number of apps that received a category. */
    suspend operator fun invoke(force: Boolean, onProgress: suspend (Progress) -> Unit = {}): Int {
        if (features.detailedCategories) return detailed(force, onProgress)
        val candidates = appRepository.apps.first()
            .distinctBy { it.packageName }
            .filter { needsCategorization(it, force) }
        if (candidates.isEmpty()) return 0
        val total = candidates.size
        var done = 0

        val system = mutableMapOf<String, AppCategory>()
        val remaining = mutableListOf<AppInfo>()
        for (app in candidates) {
            val declared = appRepository.systemCategoryOf(app.packageName)
            if (declared != null) system[app.packageName] = declared else remaining += app
        }
        if (system.isNotEmpty()) appRepository.setCategories(system, CategorySource.SYSTEM)
        done += system.size

        val heuristic = remaining
            .filter { it.category == null }
            .mapNotNull { app -> HeuristicCategorizer.categorize(app.packageName, app.label)?.let { app.packageName to it } }
            .toMap()
        if (heuristic.isNotEmpty()) appRepository.setCategories(heuristic, CategorySource.HEURISTIC)

        if (modelRepository.readyModelFile() == null || remaining.isEmpty()) {
            onProgress(Progress(total, total))
            return system.size + heuristic.size
        }

        onProgress(Progress(done, total))
        var assigned = system.size
        for (batch in remaining.chunked(BATCH_SIZE)) {
            val result = categorizeBatch(batch)
            if (result.isNotEmpty()) appRepository.setCategories(result, CategorySource.AI)
            assigned += result.size
            done += batch.size
            onProgress(Progress(done, total))
        }
        return assigned
    }

    /**
     * DETAILED_CATEGORIES (1.35):
     *  1. a category the user chose before 1.35 (one of the 13) becomes the detailed one in the same
     *     group that the rules find, or the group's usual one; it stays the user's;
     *  2. well-known apps and declared games: certain                                  -> SYSTEM
     *  3. keyword rules, then what the app declares, shown at once                     -> HEURISTIC
     *  4. the model, in batches, with a grammar of the detailed names                  -> AI
     * Apps sorted before 1.35 are sorted again, once, by this pass.
     */
    private suspend fun detailed(force: Boolean, onProgress: suspend (Progress) -> Unit): Int {
        val apps = appRepository.apps.first().distinctBy { it.packageName }
        val candidates = apps.filter { needsDetailed(it, force) }
        if (candidates.isEmpty()) return 0
        val total = candidates.size

        val (users, automatic) = candidates.partition { it.categorySource == CategorySource.USER }
        val upgraded = users.mapNotNull { app ->
            val group = app.category ?: return@mapNotNull null
            val found = DetailedCategorizer.known(app.packageName) ?: DetailedCategorizer.guess(app.packageName, app.label)
            app.packageName to (found?.takeIf { it.group == group } ?: DetailedCategory.forGroup(group))
        }.toMap()
        if (upgraded.isNotEmpty()) appRepository.setDetailedCategories(upgraded, CategorySource.USER)

        val declared = automatic.associate { it.packageName to appRepository.declaredCategoryOf(it.packageName) }
        val certain = automatic.mapNotNull { app ->
            DetailedCategorizer.certain(app.packageName, declared[app.packageName])?.let { app.packageName to it }
        }.toMap()
        if (certain.isNotEmpty()) appRepository.setDetailedCategories(certain, CategorySource.SYSTEM)

        val remaining = automatic.filter { it.packageName !in certain }
        // A guess never replaces what the model chose (on a forced pass the model goes again below).
        val guesses = remaining
            .filter { it.detailed == null || it.categorySource == null || it.categorySource == CategorySource.HEURISTIC }
            .mapNotNull { app -> DetailedCategorizer.guess(app.packageName, app.label, declared[app.packageName])?.let { app.packageName to it } }
            .toMap()
        if (guesses.isNotEmpty()) appRepository.setDetailedCategories(guesses, CategorySource.HEURISTIC)

        var done = upgraded.size + certain.size
        if (modelRepository.readyModelFile() == null || remaining.isEmpty()) {
            onProgress(Progress(total, total))
            return upgraded.size + certain.size + guesses.size
        }
        onProgress(Progress(done, total))
        var assigned = upgraded.size + certain.size
        for (batch in remaining.chunked(DETAILED_BATCH_SIZE)) {
            val result = categorizeDetailedBatch(batch)
            if (result.isNotEmpty()) appRepository.setDetailedCategories(result, CategorySource.AI)
            assigned += result.size
            done += batch.size
            onProgress(Progress(done, total))
        }
        return assigned
    }

    private fun needsDetailed(app: AppInfo, force: Boolean): Boolean = when {
        // The user's own choice: only a pre-1.35 one is turned into its detailed category.
        app.categorySource == CategorySource.USER -> app.detailed == null && app.category != null
        app.detailed == null -> true
        app.categorySource == null || app.categorySource == CategorySource.HEURISTIC -> true
        else -> force
    }

    private suspend fun categorizeDetailedBatch(batch: List<AppInfo>): Map<String, DetailedCategory> {
        val packages = batch.map { it.packageName }
        val prompt = ChatPrompts.build(
            format = llm.chatFormat,
            messages = listOf(
                PromptMessage(PromptMessage.Role.SYSTEM, SystemPrompts.detailedCategorizer),
                PromptMessage(
                    PromptMessage.Role.USER,
                    SystemPrompts.categorizerRequest(batch.map { it.packageName to it.label }) + ChatPrompts.noThink(llm.chatFormat),
                ),
            ),
            enableThinking = false,
        )
        val params = GenerationParams.fastAction(
            maxTokens = batch.size * DETAILED_TOKENS_PER_APP + 16,
            grammar = SystemPrompts.detailedCategorizerGrammar(packages),
        )
        val output = StringBuilder()
        llm.generate(prompt, params, LlmPriority.BACKGROUND).collect { event ->
            if (event is GenerationEvent.Token) output.append(event.text)
        }
        return parseDetailed(output.toString(), packages.toSet())
    }

    private fun needsCategorization(app: AppInfo, force: Boolean): Boolean = when (app.categorySource) {
        null, CategorySource.HEURISTIC -> true
        CategorySource.AI -> force
        CategorySource.SYSTEM, CategorySource.USER -> false
    }

    private suspend fun categorizeBatch(batch: List<AppInfo>): Map<String, AppCategory> {
        val packages = batch.map { it.packageName }
        val prompt = ChatPrompts.build(
            format = llm.chatFormat,
            messages = listOf(
                PromptMessage(PromptMessage.Role.SYSTEM, SystemPrompts.categorizer),
                PromptMessage(
                    PromptMessage.Role.USER,
                    SystemPrompts.categorizerRequest(batch.map { it.packageName to it.label }) +
                        ChatPrompts.noThink(llm.chatFormat),
                ),
            ),
            enableThinking = false,
        )
        val params = GenerationParams.fastAction(
            maxTokens = batch.size * TOKENS_PER_APP + 16,
            grammar = SystemPrompts.categorizerGrammar(packages),
        )
        val output = StringBuilder()
        llm.generate(prompt, params, LlmPriority.BACKGROUND).collect { event ->
            if (event is GenerationEvent.Token) output.append(event.text)
        }
        return parse(output.toString(), packages.toSet())
    }

    companion object {
        const val BATCH_SIZE = 16
        private const val TOKENS_PER_APP = 24

        /** Smaller batches with the detailed list: its prompt is longer, and the names are too. */
        const val DETAILED_BATCH_SIZE = 8
        private const val DETAILED_TOKENS_PER_APP = 32
        private val json = Json { isLenient = true }

        /** DETAILED_CATEGORIES: [parse] for the detailed list. */
        fun parseDetailed(output: String, allowedPackages: Set<String>): Map<String, DetailedCategory> {
            val start = output.indexOf('{')
            val end = output.lastIndexOf('}')
            if (start < 0 || end <= start) return emptyMap()
            val obj = runCatching { json.parseToJsonElement(output.substring(start, end + 1)).jsonObject }
                .getOrNull() ?: return emptyMap()
            return buildMap {
                for ((pkg, value) in obj) {
                    if (pkg !in allowedPackages) continue
                    DetailedCategory.fromName((value as? JsonPrimitive)?.contentOrNull)?.let { put(pkg, it) }
                }
            }
        }

        /** Parses the model's JSON map, keeping only known package names and categories. */
        fun parse(output: String, allowedPackages: Set<String>): Map<String, AppCategory> {
            val start = output.indexOf('{')
            val end = output.lastIndexOf('}')
            if (start < 0 || end <= start) return emptyMap()
            val obj = runCatching { json.parseToJsonElement(output.substring(start, end + 1)).jsonObject }
                .getOrNull() ?: return emptyMap()
            return buildMap {
                for ((pkg, value) in obj) {
                    if (pkg !in allowedPackages) continue
                    AppCategory.fromName((value as? JsonPrimitive)?.contentOrNull)?.let { put(pkg, it) }
                }
            }
        }
    }
}
