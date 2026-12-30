package com.ailauncher.domain.ai

import com.ailauncher.domain.model.ChatFormat
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Test

/**
 * Golden tests: `chat_format_fixtures.json` was rendered by llama.cpp's own chat template code
 * (`llama_chat_apply_template`, tools/chat-format-fixtures), so each format is written to the model
 * exactly as llama.cpp would.
 */
class ChatPromptsTest {

    private val fixtures: JsonArray = run {
        val text = javaClass.classLoader!!.getResourceAsStream("chat_format_fixtures.json")!!.bufferedReader().use { it.readText() }
        Json.parseToJsonElement(text).jsonArray
    }

    @Test
    fun matchesLlamaCppForEveryFormat() {
        assertThat(fixtures.size).isAtLeast(40)
        for (fixture in fixtures.map { it.jsonObject }) {
            val name = fixture["name"]!!.jsonPrimitive.content
            val format = ChatFormat.valueOf(fixture["format"]!!.jsonPrimitive.content)
            val turns = fixture["turns"]!!.jsonArray.map { it.jsonObject }.map { ChatPrompts.Turn(it["role"]!!.jsonPrimitive.content, it["content"]!!.jsonPrimitive.content) }
            val generation = fixture["generation"]!!.jsonPrimitive.boolean
            val actual = ChatPrompts.render(format, turns, generation)
            if (name == "gemma_warm_up_prefix") {
                // llama.cpp writes nothing for a lone system turn; the launcher writes the start of the first user turn (see below).
                assertThat(fixture["expected"]!!.jsonPrimitive.content).isEmpty()
                continue
            }
            assertWithMessage("fixture '$name'").that(actual).isEqualTo(fixture["expected"]!!.jsonPrimitive.content)
        }
    }

    @Test
    fun theWarmUpPrefixStartsEveryLaterPrompt() {
        val system = PromptMessage(PromptMessage.Role.SYSTEM, "You are Aura.")
        val tools = listOf(tool("set_alarm"))
        for (format in ChatFormat.entries) {
            val prefix = ChatPrompts.build(format, listOf(system), tools, addGenerationPrompt = false)
            val prompt = ChatPrompts.build(format, listOf(system, PromptMessage(PromptMessage.Role.USER, "Hi")), tools)
            assertWithMessage(format.name).that(prefix).isNotEmpty()
            assertWithMessage(format.name).that(prompt).startsWith(prefix)
        }
        assertThat(ChatPrompts.build(ChatFormat.GEMMA, listOf(system), addGenerationPrompt = false)).isEqualTo("<start_of_turn>user\nYou are Aura.\n\n")
    }

    @Test
    fun qwen3IsTheBuiltInBuilderUnchanged() {
        val messages = listOf(
            PromptMessage(PromptMessage.Role.SYSTEM, "You are Aura."),
            PromptMessage(PromptMessage.Role.USER, "Wake me at 6"),
            PromptMessage(PromptMessage.Role.ASSISTANT, "", reasoning = "alarm", toolCalls = listOf(PromptToolCall("set_alarm", buildJsonObject { put("hour", 6) }))),
            PromptMessage(PromptMessage.Role.TOOL, """{"ok":true}"""),
        )
        val tools = listOf(tool("set_alarm"))
        for (thinking in listOf(true, false)) {
            assertThat(ChatPrompts.build(ChatFormat.QWEN3, messages, tools, enableThinking = thinking))
                .isEqualTo(Qwen3PromptBuilder.build(messages, tools, enableThinking = thinking))
        }
        assertThat(ChatPrompts.noThink(ChatFormat.QWEN3)).isEqualTo(" /no_think")
        ChatFormat.entries.filter { it != ChatFormat.QWEN3 }.forEach { assertThat(ChatPrompts.noThink(it)).isEmpty() }
    }

    @Test
    fun toolsAndToolResultsBecomePlainTurns() {
        val call = PromptToolCall("set_alarm", buildJsonObject { put("hour", 6) })
        val turns = ChatPrompts.turns(
            listOf(
                PromptMessage(PromptMessage.Role.SYSTEM, "You are Aura."),
                PromptMessage(PromptMessage.Role.USER, "Wake me at 6"),
                PromptMessage(PromptMessage.Role.ASSISTANT, "<think>\nalarm\n</think>\n\nSure.", toolCalls = listOf(call)),
                PromptMessage(PromptMessage.Role.TOOL, "first"),
                PromptMessage(PromptMessage.Role.TOOL, "second"),
                PromptMessage(PromptMessage.Role.USER, "Thanks"),
            ),
            listOf(tool("set_alarm")),
        )
        assertThat(turns.map { it.role }).containsExactly("system", "user", "assistant", "user", "user").inOrder()
        assertThat(turns[0].content).startsWith("You are Aura.\n\n# Tools\n")
        assertThat(turns[0].content).isEqualTo("You are Aura.\n\n" + Qwen3PromptBuilder.toolsText(listOf(tool("set_alarm"))))
        assertThat(turns[2].content).doesNotContain("<think>")
        assertThat(turns[2].content).startsWith("Sure.")
        assertThat(turns[2].content).contains("<tool_call>\n{\"name\": \"set_alarm\", \"arguments\": {\"hour\": 6}}\n</tool_call>")
        assertThat(turns[3].content).isEqualTo("<tool_response>\nfirst\n</tool_response>\n<tool_response>\nsecond\n</tool_response>")
        assertThat(turns[4]).isEqualTo(ChatPrompts.Turn("user", "Thanks"))

        // No system prompt: the tools still get a system turn; none at all without tools.
        assertThat(ChatPrompts.turns(listOf(PromptMessage(PromptMessage.Role.USER, "Hi")), listOf(tool("a"))).first().role).isEqualTo("system")
        assertThat(ChatPrompts.turns(listOf(PromptMessage(PromptMessage.Role.USER, "Hi")), emptyList())).containsExactly(ChatPrompts.Turn("user", "Hi"))
    }

    @Test
    fun detectsFormatsLikeLlamaCpp() {
        fun detect(arch: String?, template: String?) = ChatFormats.detect(arch, template)
        assertThat(detect("qwen3", null)).isEqualTo(ChatFormat.QWEN3)
        assertThat(detect("llama", null)).isEqualTo(ChatFormat.UNKNOWN)
        assertThat(detect("qwen3", "{% if enable_thinking %}<|im_start|>{% endif %}")).isEqualTo(ChatFormat.QWEN3)
        assertThat(detect("qwen3", "<|im_start|>{{ role }}")).isEqualTo(ChatFormat.CHATML) // Qwen3-2507 Instruct: no thinking switch
        assertThat(detect("qwen2", "<|im_start|>{% if enable_thinking %}")).isEqualTo(ChatFormat.CHATML)
        assertThat(detect("phi3", "<|im_start|>{{ role }}<|im_sep|>")).isEqualTo(ChatFormat.PHI4)
        assertThat(detect("llama", "<|im_start|>User:<end_of_utterance>")).isEqualTo(ChatFormat.UNKNOWN)
        assertThat(detect("llama", "[INST] {{ content }} [/INST]")).isEqualTo(ChatFormat.UNKNOWN)
        assertThat(detect("phi3", "<|user|>{{ c }}<|end|><|assistant|>")).isEqualTo(ChatFormat.PHI3)
        assertThat(detect("gemma3", "<start_of_turn>user")).isEqualTo(ChatFormat.GEMMA)
        assertThat(detect("llama", "<|start_header_id|>{{ role }}<|end_header_id|>")).isEqualTo(ChatFormat.LLAMA3)
        assertThat(detect("qwen2", "<｜User｜>{{ c }}<｜Assistant｜>{{ a }}<｜end▁of▁sentence｜>")).isEqualTo(ChatFormat.DEEPSEEK)
        assertThat(detect("llama", "llama3")).isEqualTo(ChatFormat.LLAMA3)
        assertThat(detect("llama", "something new")).isEqualTo(ChatFormat.UNKNOWN)
        assertThat(detect("cohere", "<|START_OF_TURN_TOKEN|><|USER_TOKEN|>")).isEqualTo(ChatFormat.UNKNOWN)
    }

    private fun tool(name: String): JsonObject = buildJsonObject {
        put("type", "function")
        put(
            "function",
            buildJsonObject {
                put("name", name)
                put("description", "Does $name")
                put("parameters", buildJsonObject { put("type", "object") })
            },
        )
    }
}
