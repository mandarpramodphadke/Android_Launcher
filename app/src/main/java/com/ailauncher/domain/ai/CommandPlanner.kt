package com.ailauncher.domain.ai

/**
 * AI_ACTIONS (1.24): turns a request into the steps the phone runs itself, or null for the model.
 *
 * ```
 * "Find Spotify, add it to favourites, and put it in my Music folder"
 *   ├─ split into clauses ─► "Find Spotify" │ "add it to favourites" │ "put it in my Music folder"
 *   ├─ each clause ─► LauncherActionParser ─► QuickCommandParser ─► find (only for an app)
 *   └─ "it" ─► the app of the step before (or the app the conversation last named)
 * = [FindApp(Spotify), PinApp(Spotify), AddAppToFolder(Spotify, Music)]
 * ```
 *
 * A request becomes several steps only when every clause is understood, so "open Tom and Jerry"
 * stays one app and "text Mum I'm late and call you" stays one message. A step that takes free
 * text (a message, a reminder, a to-do, a memory) must be the last one, because the words after
 * it could belong to it. At most [MAX_STEPS] steps.
 */
class CommandPlanner(
    private val quick: QuickCommandParser,
    private val actions: LauncherActionParser = LauncherActionParser(),
) {
    /**
     * @param lastApp the app the conversation last named, for "open it" in a new message.
     * @param isAppName whether words name an installed app confidently (for "find Spotify").
     */
    data class Context(val lastApp: String? = null, val isAppName: (String) -> Boolean = { false })

    fun plan(text: String, context: Context = Context()): List<ToolCommand>? {
        // ROUTINE_ASSISTANT: a message about the Daily routine is read whole, never split into
        // steps or taken for an app or a folder ("add gym to my routine").
        if (quick.isRoutine(text)) return quick.routineSteps(text)
        val clauses = split(text)
        if (clauses.size in 2..MAX_STEPS) steps(clauses, context)?.let { return it }
        return clause(text, context.lastApp, context, inPlan = false)?.let(::listOf)
    }

    /** Whether the phone answers [text] itself (so the model has nothing to write again). */
    fun understands(text: String): Boolean = plan(text, Context(lastApp = "app", isAppName = { true })) != null

    private fun steps(clauses: List<String>, context: Context): List<ToolCommand>? {
        val steps = mutableListOf<ToolCommand>()
        var app = context.lastApp
        for ((index, words) in clauses.withIndex()) {
            val command = clause(words, app, context, inPlan = index < clauses.lastIndex) ?: return null
            if (index < clauses.lastIndex && takesFreeText(command)) return null
            steps += command
            appOf(command)?.let { app = it }
        }
        return steps
    }

    private fun clause(words: String, app: String?, context: Context, inPlan: Boolean): ToolCommand? {
        val parsed = actions.parse(words) ?: quick.parse(words) ?: find(words, context, inPlan) ?: return null
        val named = appOf(parsed) ?: return parsed
        if (!LauncherActionParser.isPronoun(named)) return parsed
        return withApp(parsed, app ?: return null)
    }

    /** "find Spotify": only when it names an app, says "app", or later steps of a plan use it. */
    private fun find(words: String, context: Context, inPlan: Boolean): ToolCommand? {
        val request = actions.findQuery(words) ?: return null
        return if (request.saysApp || inPlan || context.isAppName(request.query)) ToolCommand.FindApp(request.query) else null
    }

    companion object {
        const val MAX_STEPS = 5

        private val SEPARATORS = Regex(
            "\\s*(?:,\\s*(?:and\\s+)?then\\s+|;\\s*|,\\s*and\\s+|\\s+and\\s+then\\s+|\\s+then\\s+|,\\s+|\\s+and\\s+|\\s+also\\s+)\\s*",
            RegexOption.IGNORE_CASE,
        )

        /** The clauses of [text], without empty ones. */
        fun split(text: String): List<String> = text.trim().removeSuffix(".").split(SEPARATORS).map { it.trim() }.filter { it.isNotEmpty() }

        /** The app a step names, if it names one. */
        fun appOf(command: ToolCommand): String? = when (command) {
            is ToolCommand.FindApp -> command.query
            is ToolCommand.LaunchApp -> command.appName
            is ToolCommand.PinApp -> command.appName
            is ToolCommand.AddAppToFolder -> command.appName
            is ToolCommand.GetAppDetails -> command.appName
            else -> null
        }

        private fun withApp(command: ToolCommand, app: String): ToolCommand = when (command) {
            is ToolCommand.FindApp -> command.copy(query = app)
            is ToolCommand.LaunchApp -> command.copy(appName = app)
            is ToolCommand.PinApp -> command.copy(appName = app)
            is ToolCommand.AddAppToFolder -> command.copy(appName = app)
            is ToolCommand.GetAppDetails -> command.copy(appName = app)
            else -> command
        }

        /** Steps whose last argument is free text that the next words could belong to. */
        fun takesFreeText(command: ToolCommand): Boolean = when (command) {
            is ToolCommand.CreateReminder -> true
            is ToolCommand.ContactAction -> command.message != null
            is ToolCommand.ManageMemory -> command.action == MemoryAction.SAVE
            is ToolCommand.ManageTodo -> command.action == TodoAction.ADD
            is ToolCommand.SetAlarm -> command.label != null
            is ToolCommand.SetTimer -> command.label != null
            else -> false
        }
    }
}
