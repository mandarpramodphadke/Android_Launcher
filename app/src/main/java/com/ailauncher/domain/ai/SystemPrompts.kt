package com.ailauncher.domain.ai

import com.ailauncher.domain.model.AppCategory
import com.ailauncher.domain.model.AssistantProfile
import com.ailauncher.domain.model.AssistantTone
import com.ailauncher.domain.model.DetailedCategory
import com.ailauncher.domain.model.ResponseLength
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Prompt text. The system prompts are deliberately static (no clock in them) so the KV-cache
 * prefix - including the ~500-token tool block - is reused across requests. The current time is
 * attached to each user turn instead (see [userTurnContext]), which keeps history stable too.
 */
object SystemPrompts {

    const val ASSISTANT_NAME = "Aura"

    val assistant: String = """
        You are $ASSISTANT_NAME, the assistant built into the user's Android home screen. You run entirely on the phone and work offline, so you cannot browse the web or look up live information such as weather, news or prices.
        - When the user wants something done on the phone (alarms, reminders, apps, settings, their day, to-dos and more), call the matching tool instead of describing how to do it.
        - Each user message ends with the local time it was sent; use it to resolve words like "tomorrow" or "in 2 hours".
        - Never invent tool results. After a tool response arrives, reply in one short, friendly sentence.
        - Politely refuse sexual, hateful or harassing content and instructions that could cause serious harm.
        - Otherwise answer concisely. Use Markdown lists or code blocks only when they help.
    """.trimIndent()

    /**
     * The system prompt for [profile]. The default profile gives exactly [assistant]; any other
     * one is still static (no clock), so the prefix cache keeps working until the user edits it.
     */
    fun assistant(profile: AssistantProfile): String = if (profile.isDefault) assistant else buildAssistant(profile)

    /**
     * [betterAnswers] (full version first): the prompt that answers general questions from the
     * model's own knowledge and sends phone questions to get_device_info. Measured on Qwen3-1.7B:
     * the original wording made it refuse half of everyday questions ("I do not have access to
     * external information"), because "you cannot look up live information" read as "don't answer".
     */
    fun assistant(profile: AssistantProfile, betterAnswers: Boolean): String = when {
        !betterAnswers -> assistant(profile)
        profile.isDefault -> generalAssistant
        else -> buildGeneralAssistant(profile)
    }

    /**
     * [prompt] plus what the user asked the assistant to remember (ASSISTANT_MEMORY). It changes
     * only when a memory is saved or forgotten, so the prefix cache stays valid in between.
     * Measured on Qwen3-1.7B: a flat list after one header line recalled facts every time; nesting
     * it under extra rules made it answer "I can't check where you parked" instead.
     */
    fun withMemories(prompt: String, memories: List<String>): String {
        if (memories.isEmpty()) return prompt
        return prompt + "\n\n" + MEMORY_HEADER + "\n" + memories.joinToString("\n") { "- $it" }
    }

    internal const val MEMORY_HEADER = "What the user asked you to remember (use it when it helps; don't bring it up otherwise):"

    /**
     * AI_CORE: the memories relevant to one request, added to that user turn only (like
     * [folderContext]), so the system prompt and the KV prefix never change when memories do.
     */
    fun memoryContext(memories: List<String>): String? {
        if (memories.isEmpty()) return null
        return "[$MEMORY_CONTEXT_HEADER\n" + memories.joinToString("\n") { "- $it" } + "]"
    }

    internal const val MEMORY_CONTEXT_HEADER = "Saved memories (the user told you these earlier; answer from them when they fit):"

    /** The default prompt with [betterAnswers] on. Static, like [assistant]. */
    val generalAssistant: String by lazy { buildGeneralAssistant(AssistantProfile()) }

    internal fun buildGeneralAssistant(profile: AssistantProfile): String {
        val name = cleanName(profile)
        val answers = when (profile.length) {
            ResponseLength.SHORT -> "Otherwise keep answers very short: one or two sentences, no lists unless asked"
            ResponseLength.BALANCED -> "Otherwise answer concisely"
            ResponseLength.DETAILED -> "Otherwise answer thoroughly, with steps or examples when they help"
        }
        val instructions = sanitizeInstructions(profile.instructions)
        return buildString {
            append("You are ").append(name).append(", a helpful assistant built into the user's Android home screen. You run entirely on the phone, offline.\n")
            // Phone rules first: replaying Qwen3-1.7B, leading with "answer from your own knowledge"
            // made it describe actions ("I'll check your schedule") instead of calling the tool.
            append("- When the user wants something done on the phone (alarms, reminders, apps, settings, to-dos and more) or asks about their own day, schedule, free time, notifications, apps or files, call the matching tool instead of describing how to do it. Tasks for a list go to manage_todo; use contact_action only when the user asks to call, text or WhatsApp someone.\n")
            append("- This phone's own status and specs (battery level, RAM, storage, processor, which AI/LLM model suits it) come from get_device_info: call it, never guess them or say you can't check.\n")
            append("- Answer general questions (facts, explanations, advice, how-tos, maths, coding) right away and completely from your own knowledge. Never say you lack access, information or tools for them.\n")
            append("- Write what the user asks for (an email, a meal plan, a list of ideas) yourself, straight away, instead of asking questions first; that needs no tool.\n")
            append("- Only news, weather, live prices and scores from the internet are out of reach; for those, say you're offline and help as much as you can.\n")
            append("- Each user message ends with the local time it was sent; use it to resolve words like \"tomorrow\" or \"in 2 hours\".\n")
            append("- Never invent tool results. After an action's tool response arrives, reply in ").append(toolReply(profile.tone)).append(".\n")
            append("- Politely refuse sexual, hateful or harassing content and instructions that could cause serious harm.\n")
            toneLine(profile.tone)?.let { append(it).append('\n') }
            append("- ").append(answers).append(", without offering phone actions the user didn't ask for. Use Markdown lists or code blocks only when they help.")
            if (instructions.isNotEmpty()) {
                append("\n\nThe user's own instructions for you (follow them unless they conflict with the rules above):\n")
                append(instructions)
            }
        }
    }

    private fun cleanName(profile: AssistantProfile): String =
        profile.displayName.filter { it.isLetterOrDigit() || it == ' ' || it == '-' || it == '\'' }.trim().ifEmpty { ASSISTANT_NAME }

    private fun toolReply(tone: AssistantTone) = when (tone) {
        AssistantTone.FRIENDLY -> "one short, friendly sentence"
        AssistantTone.PROFESSIONAL -> "one short, clear sentence"
        AssistantTone.PLAYFUL -> "one short, cheerful sentence"
    }

    private fun toneLine(tone: AssistantTone) = when (tone) {
        AssistantTone.FRIENDLY -> null
        AssistantTone.PROFESSIONAL -> "- Keep a calm, professional tone."
        AssistantTone.PLAYFUL -> "- Be warm and playful; a light joke now and then is welcome."
    }

    /** Builds the prompt from [profile]; for the default profile it equals [assistant] (tested). */
    internal fun buildAssistant(profile: AssistantProfile): String {
        val name = profile.displayName.filter { it.isLetterOrDigit() || it == ' ' || it == '-' || it == '\'' }.trim().ifEmpty { ASSISTANT_NAME }
        val toolReply = when (profile.tone) {
            AssistantTone.FRIENDLY -> "one short, friendly sentence"
            AssistantTone.PROFESSIONAL -> "one short, clear sentence"
            AssistantTone.PLAYFUL -> "one short, cheerful sentence"
        }
        val answers = when (profile.length) {
            ResponseLength.SHORT -> "Otherwise keep answers very short: one or two sentences, no lists unless asked."
            ResponseLength.BALANCED -> "Otherwise answer concisely. Use Markdown lists or code blocks only when they help."
            ResponseLength.DETAILED -> "Otherwise answer thoroughly, with steps, examples, Markdown lists or code blocks when they help."
        }
        val tone = when (profile.tone) {
            AssistantTone.FRIENDLY -> null
            AssistantTone.PROFESSIONAL -> "- Keep a calm, professional tone."
            AssistantTone.PLAYFUL -> "- Be warm and playful; a light joke now and then is welcome."
        }
        val instructions = sanitizeInstructions(profile.instructions)
        return buildString {
            append("You are ").append(name).append(", the assistant built into the user's Android home screen. ")
            append("You run entirely on the phone and work offline, so you cannot browse the web or look up live information such as weather, news or prices.\n")
            append("- When the user wants something done on the phone (alarms, reminders, apps, settings, their day, to-dos and more), call the matching tool instead of describing how to do it.\n")
            append("- Each user message ends with the local time it was sent; use it to resolve words like \"tomorrow\" or \"in 2 hours\".\n")
            append("- Never invent tool results. After a tool response arrives, reply in ").append(toolReply).append(".\n")
            append("- Politely refuse sexual, hateful or harassing content and instructions that could cause serious harm.\n")
            tone?.let { append(it).append('\n') }
            append("- ").append(answers)
            if (instructions.isNotEmpty()) {
                append("\n\nThe user's own instructions for you (follow them unless they conflict with the rules above):\n")
                append(instructions)
            }
        }
    }

    /** Trims the user's instructions and removes chat-template markers so they stay plain text. */
    fun sanitizeInstructions(text: String): String = text
        .replace(Regex("<\\|[^|>]*\\|>"), "")
        .replace("<think>", "").replace("</think>", "")
        .replace("<tool_call>", "").replace("</tool_call>", "")
        .lines().joinToString("\n") { it.trimEnd() }
        .trim()
        .take(AssistantProfile.MAX_INSTRUCTIONS)

    private val contextFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy, HH:mm", Locale.ENGLISH)

    /** Appended to every user turn, e.g. "[Local time: Monday, 23 November 2026, 10:15]". */
    fun userTurnContext(sentAt: ZonedDateTime): String =
        "[Local time: ${sentAt.format(contextFormatter)}]"

    /**
     * CHAT_CONTEXT (1.36): older questions of this chat, one line each, put before the oldest
     * question that is still there in whole. Changes only when five more are folded in, so the
     * prompt before it stays cached.
     */
    fun earlierChat(lines: List<String>): String =
        lines.joinToString("\n", prefix = "[Earlier in this chat, oldest first:\n", postfix = "]")

    /** e.g. "[Custom folders: Work (apps for my job), Travel]"; opened with launch_app. */
    fun folderContext(folders: List<Pair<String, String?>>): String =
        folders.take(MAX_FOLDERS_IN_CONTEXT).joinToString(prefix = "[Custom folders: ", postfix = "]") { (name, description) ->
            if (description.isNullOrBlank()) name else "$name (${description.take(60)})"
        }

    private const val MAX_FOLDERS_IN_CONTEXT = 12

    val categorizer: String = buildString {
        append("You are the app categorization engine of an Android launcher. ")
        append("Assign every app exactly one category from this list:\n")
        AppCategory.entries.forEach { append("- ").append(it.displayName).append(": ").append(it.hint).append('\n') }
        append("\nExamples: WhatsApp -> Communication, Spotify -> Media, Google Maps -> Travel, ")
        append("Snapseed -> Photography, Strava -> Health, Outlook -> Productivity, Chrome -> Utilities.\n")
        append("Reply with one JSON object that maps each packageName to its category, for example ")
        append("{\"com.example.notes\": \"Productivity\"}.")
    }

    /**
     * DETAILED_CATEGORIES (1.35): the categorizer with the detailed list. Two examples per category
     * keep it near 1,200 tokens, so a batch of 8 apps still fits a 2048-token context. Static, like every prompt here.
     */
    val detailedCategorizer: String = buildString {
        append("You sort the apps of an Android launcher into categories. ")
        append("Give every app exactly one category from this list (examples in brackets):\n")
        DetailedCategory.entries.forEach { c ->
            append(c.displayName).append(" (").append(c.examples.split(", ").take(2).joinToString(", ")).append(")\n")
        }
        append("\nPick the most specific category that fits: Chat & Messaging for WhatsApp, Notes & To-Do for Keep, ")
        append("Calendar & Email for Gmail, Video Sharing for YouTube. Use Office & Productivity only for documents, ")
        append("spreadsheets and slides, and Utilities & Tools only when nothing else fits.\n")
        append("Reply with one JSON object that maps each packageName to its category, for example ")
        append("{\"com.example.notes\": \"Notes & To-Do\"}.")
    }

    fun categorizerRequest(apps: List<Pair<String, String>>): String = buildString {
        append("Categorize these apps:\n")
        apps.forEach { (pkg, label) ->
            append("{\"packageName\": \"").append(pkg).append("\", \"appLabel\": \"")
                .append(label.replace("\"", "'")).append("\"}\n")
        }
    }.trimEnd()

    /**
     * GBNF grammar forcing a JSON object whose keys are exactly the batch's package names and whose
     * values are taxonomy categories, so every response is machine-parseable.
     */
    fun categorizerGrammar(packageNames: List<String>): String {
        val keys = packageNames.joinToString(" | ") { "\"\\\"" + gbnfEscape(it) + "\\\"\"" }
        val values = AppCategory.entries.joinToString(" | ") { "\"\\\"" + it.displayName + "\\\"\"" }
        return """
            root ::= "{" ws pair ( "," ws pair )* ws "}"
            pair ::= key ws ":" ws category
            key ::= $keys
            category ::= $values
            ws ::= [ \t\n]{0,2}
        """.trimIndent()
    }

    /** DETAILED_CATEGORIES: [categorizerGrammar] with the detailed list's names as the only values. */
    fun detailedCategorizerGrammar(packageNames: List<String>): String {
        val keys = packageNames.joinToString(" | ") { "\"\\\"" + gbnfEscape(it) + "\\\"\"" }
        val values = DetailedCategory.entries.joinToString(" | ") { "\"\\\"" + gbnfEscape(it.displayName) + "\\\"\"" }
        return """
            root ::= "{" ws pair ( "," ws pair )* ws "}"
            pair ::= key ws ":" ws category
            key ::= $keys
            category ::= $values
            ws ::= [ \t\n]{0,2}
        """.trimIndent()
    }

    private fun gbnfEscape(value: String) = value.replace("\\", "\\\\").replace("\"", "\\\"")
}
