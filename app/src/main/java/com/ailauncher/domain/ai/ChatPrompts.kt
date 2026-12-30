package com.ailauncher.domain.ai

import com.ailauncher.domain.model.ChatFormat
import com.ailauncher.domain.model.GgufDetails
import kotlinx.serialization.json.JsonObject

/**
 * CUSTOM_MODELS (1.37): which [ChatFormat] a model's chat template (`tokenizer.chat_template`)
 * is, checked in the same order as llama.cpp's `llm_chat_detect_template`, so a model is written
 * to the way llama.cpp itself would write to it. Formats the launcher doesn't write (Mistral,
 * Llama 2, Command R, ChatGLM …) are [ChatFormat.UNKNOWN].
 */
object ChatFormats {
    private val QWEN3_ARCHITECTURES = setOf("qwen3", "qwen3moe")

    fun detect(details: GgufDetails): ChatFormat = detect(details.architecture, details.chatTemplate)

    fun detect(architecture: String?, template: String?): ChatFormat {
        val qwen3 = architecture in QWEN3_ARCHITECTURES
        val t = template.orEmpty()
        if (t.isBlank()) return if (qwen3) ChatFormat.QWEN3 else ChatFormat.UNKNOWN
        NAMES[t.trim()]?.let { return it }
        fun has(text: String) = text in t
        return when {
            has("<|im_start|>") -> when {
                has("<|im_sep|>") -> ChatFormat.PHI4
                has("<end_of_utterance>") -> ChatFormat.UNKNOWN // SmolVLM: <|im_start|> is its BOS, not ChatML
                // Hybrid Qwen3 (and its fine-tunes) has the thinking switch; Qwen3-2507 Instruct doesn't.
                qwen3 && has("enable_thinking") -> ChatFormat.QWEN3
                else -> ChatFormat.CHATML
            }
            t.startsWith("mistral") || has("[INST]") -> ChatFormat.UNKNOWN // Mistral and Llama 2
            has("<|assistant|>") && has("<|end|>") -> ChatFormat.PHI3
            has("[gMASK]<sop>") -> ChatFormat.UNKNOWN // ChatGLM 4
            has("<|assistant|>") && has("<|user|>") -> ChatFormat.UNKNOWN // Falcon 3, GLM-Edge, EXAONE
            has("<|{{ item['role'] }}|>") && has("<|begin_of_image|>") -> ChatFormat.UNKNOWN // GLM-Edge
            has("<|user|>") && has("<|endoftext|>") -> ChatFormat.UNKNOWN // Zephyr
            has("bos_token + message['role']") -> ChatFormat.UNKNOWN // Monarch
            has("<start_of_turn>") -> ChatFormat.GEMMA
            has("'\\n\\nAssistant: ' + eos_token") -> ChatFormat.UNKNOWN // Orion
            has("GPT4 Correct ") -> ChatFormat.UNKNOWN // OpenChat
            has("USER: ") && has("ASSISTANT: ") -> ChatFormat.UNKNOWN // Vicuna
            has("### Instruction:") && has("<|EOT|>") -> ChatFormat.UNKNOWN // DeepSeek Coder
            has("<|START_OF_TURN_TOKEN|>") && has("<|USER_TOKEN|>") -> ChatFormat.UNKNOWN // Command R
            has("<|start_header_id|>") && has("<|end_header_id|>") -> ChatFormat.LLAMA3
            has("<｜Assistant｜>") && has("<｜User｜>") && has("<｜end▁of▁sentence｜>") -> ChatFormat.DEEPSEEK
            else -> ChatFormat.UNKNOWN
        }
    }

    /** Templates that are just one of llama.cpp's template names. */
    private val NAMES = mapOf(
        "chatml" to ChatFormat.CHATML,
        "llama3" to ChatFormat.LLAMA3,
        "gemma" to ChatFormat.GEMMA,
        "phi3" to ChatFormat.PHI3,
        "phi4" to ChatFormat.PHI4,
        "deepseek3" to ChatFormat.DEEPSEEK,
    )
}

/**
 * Writes a conversation as a prompt for a [ChatFormat]. [ChatFormat.QWEN3] is
 * [Qwen3PromptBuilder] (the built-in models, byte for byte as before). The other formats
 * (CUSTOM_MODELS, 1.37) write turns exactly as llama.cpp's `llama_chat_apply_template` does for
 * that format, with the launcher's tools described the Qwen way in the system turn: the tool
 * instructions and `<tool_call>` answers in the system and assistant turns, and tool results as
 * `<tool_response>` blocks in a user turn. Thinking is Qwen3's switch only; the others ignore it.
 *
 * No beginning-of-text token is written: the engine's tokenizer adds it where the model wants one.
 */
object ChatPrompts {

    fun build(
        format: ChatFormat,
        messages: List<PromptMessage>,
        tools: List<JsonObject> = emptyList(),
        enableThinking: Boolean = true,
        addGenerationPrompt: Boolean = true,
    ): String {
        if (format == ChatFormat.QWEN3) return Qwen3PromptBuilder.build(messages, tools, enableThinking, addGenerationPrompt)
        return render(format, turns(messages, tools), addGenerationPrompt)
    }

    /** [turns] as llama.cpp writes them for [format] (QWEN3 and UNKNOWN as ChatML). */
    internal fun render(format: ChatFormat, turns: List<Turn>, generation: Boolean): String = when (format) {
        ChatFormat.QWEN3, ChatFormat.CHATML, ChatFormat.UNKNOWN -> chatml(turns, generation)
        ChatFormat.LLAMA3 -> llama3(turns, generation)
        ChatFormat.GEMMA -> gemma(turns, generation)
        ChatFormat.PHI3 -> phi3(turns, generation)
        ChatFormat.PHI4 -> phi4(turns, generation)
        ChatFormat.DEEPSEEK -> deepseek(turns, generation)
    }

    /** Qwen3's "don't think" switch at the end of a user turn (" /no_think"), or nothing for other formats. */
    fun noThink(format: ChatFormat): String = if (format == ChatFormat.QWEN3) " " + Qwen3PromptBuilder.NO_THINK else ""

    /** One turn as llama.cpp's template code sees it: a role ("system", "user", "assistant") and text. */
    internal data class Turn(val role: String, val content: String)

    /**
     * The conversation as plain turns: the tool instructions joined to the system turn (as
     * Qwen's template does), assistant turns without their thinking, and each run of tool
     * results as one user turn of `<tool_response>` blocks.
     */
    internal fun turns(messages: List<PromptMessage>, tools: List<JsonObject>): List<Turn> = buildList {
        val first = messages.firstOrNull()
        val toolsText = if (tools.isEmpty()) null else Qwen3PromptBuilder.toolsText(tools)
        when {
            first?.role == PromptMessage.Role.SYSTEM && toolsText != null -> add(Turn("system", first.content + "\n\n" + toolsText))
            first?.role == PromptMessage.Role.SYSTEM -> add(Turn("system", first.content))
            toolsText != null -> add(Turn("system", toolsText))
        }
        val responses = mutableListOf<String>()
        fun flush() {
            if (responses.isNotEmpty()) add(Turn("user", responses.joinToString("\n")))
            responses.clear()
        }
        messages.forEachIndexed { index, message ->
            if (message.role != PromptMessage.Role.TOOL) flush()
            when (message.role) {
                PromptMessage.Role.SYSTEM -> if (index != 0) add(Turn("system", message.content))
                PromptMessage.Role.USER -> add(Turn("user", message.content))
                PromptMessage.Role.ASSISTANT -> add(Turn("assistant", Qwen3PromptBuilder.answerText(message)))
                PromptMessage.Role.TOOL -> responses += Qwen3PromptBuilder.toolResponseText(message.content)
            }
        }
        flush()
    }

    private fun chatml(turns: List<Turn>, generation: Boolean) = buildString {
        turns.forEach { append("<|im_start|>").append(it.role).append('\n').append(it.content).append("<|im_end|>\n") }
        if (generation) append("<|im_start|>assistant\n")
    }

    private fun llama3(turns: List<Turn>, generation: Boolean) = buildString {
        turns.forEach { append("<|start_header_id|>").append(it.role).append("<|end_header_id|>\n\n").append(cTrim(it.content)).append("<|eot_id|>") }
        if (generation) append("<|start_header_id|>assistant<|end_header_id|>\n\n")
    }

    /**
     * Gemma has no system turn: its text goes at the start of the next user turn. A prompt of
     * the system turn alone (the warm-up, which fills the prompt cache) is that start, so every
     * later prompt begins with it; llama.cpp would write nothing for it.
     */
    private fun gemma(turns: List<Turn>, generation: Boolean) = buildString {
        var system = ""
        turns.forEach { turn ->
            if (turn.role == "system") {
                system += cTrim(turn.content)
                return@forEach
            }
            val role = if (turn.role == "assistant") "model" else turn.role
            append("<start_of_turn>").append(role).append('\n')
            if (system.isNotEmpty() && role != "model") {
                append(system).append("\n\n")
                system = ""
            }
            append(cTrim(turn.content)).append("<end_of_turn>\n")
        }
        if (system.isNotEmpty() && !generation && turns.all { it.role == "system" }) append("<start_of_turn>user\n").append(system).append("\n\n")
        if (generation) append("<start_of_turn>model\n")
    }

    private fun phi3(turns: List<Turn>, generation: Boolean) = buildString {
        turns.forEach { append("<|").append(it.role).append("|>\n").append(it.content).append("<|end|>\n") }
        if (generation) append("<|assistant|>\n")
    }

    private fun phi4(turns: List<Turn>, generation: Boolean) = buildString {
        turns.forEach { append("<|im_start|>").append(it.role).append("<|im_sep|>").append(it.content).append("<|im_end|>") }
        if (generation) append("<|im_start|>assistant<|im_sep|>")
    }

    private fun deepseek(turns: List<Turn>, generation: Boolean) = buildString {
        turns.forEach { turn ->
            when (turn.role) {
                "system" -> append(turn.content).append("\n\n")
                "user" -> append("<｜User｜>").append(turn.content)
                "assistant" -> append("<｜Assistant｜>").append(turn.content).append("<｜end▁of▁sentence｜>")
            }
        }
        if (generation) append("<｜Assistant｜>")
    }

    /** C's `isspace` trim, as llama.cpp does: ASCII spaces only (not U+202F in a time). */
    private fun cTrim(text: String): String = text.trim { it == ' ' || it == '\t' || it == '\n' || it == '\u000B' || it == '\u000C' || it == '\r' }
}
