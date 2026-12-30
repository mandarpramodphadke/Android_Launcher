package com.ailauncher.domain.ai

import com.ailauncher.domain.model.ChatFormat
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Assert.assertThrows
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class GgufReaderTest {

    /** Writes a GGUF header the way llama.cpp's gguf writer does (little-endian). */
    private class Writer(version: Int = 3) {
        private val out = ByteArrayOutputStream()
        private var keys = 0
        private val body = ByteArrayOutputStream()
        private val tensors = ByteArrayOutputStream()
        private var tensorCount = 0
        private val versionValue = version

        private fun le(size: Int, put: ByteBuffer.() -> Unit): ByteArray = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN).apply(put).array()
        private fun u32(to: ByteArrayOutputStream, v: Int) = to.write(le(4) { putInt(v) })
        private fun u64(to: ByteArrayOutputStream, v: Long) = to.write(le(8) { putLong(v) })
        private fun str(to: ByteArrayOutputStream, s: String) {
            val bytes = s.toByteArray(Charsets.UTF_8)
            u64(to, bytes.size.toLong())
            to.write(bytes)
        }

        fun string(key: String, value: String) = apply {
            keys++
            str(body, key)
            u32(body, 8)
            str(body, value)
        }

        fun u32(key: String, value: Int) = apply {
            keys++
            str(body, key)
            u32(body, 4)
            u32(body, value)
        }

        fun u64(key: String, value: Long) = apply {
            keys++
            str(body, key)
            u32(body, 10)
            u64(body, value)
        }

        fun f32(key: String, value: Float) = apply {
            keys++
            str(body, key)
            u32(body, 6)
            body.write(le(4) { putFloat(value) })
        }

        fun bool(key: String, value: Boolean) = apply {
            keys++
            str(body, key)
            u32(body, 7)
            body.write(if (value) 1 else 0)
        }

        fun strings(key: String, values: List<String>) = apply {
            keys++
            str(body, key)
            u32(body, 9)
            u32(body, 8)
            u64(body, values.size.toLong())
            values.forEach { str(body, it) }
        }

        fun ints(key: String, values: List<Int>) = apply {
            keys++
            str(body, key)
            u32(body, 9)
            u32(body, 5)
            u64(body, values.size.toLong())
            values.forEach { u32(body, it) }
        }

        /** An array of [depth] nested arrays, the innermost holding two u8 values. */
        fun nested(key: String, depth: Int) = apply {
            keys++
            str(body, key)
            u32(body, 9)
            repeat(depth) {
                u32(body, 9)
                u64(body, 1)
            }
            u32(body, 0)
            u64(body, 2)
            body.write(byteArrayOf(1, 2))
        }

        fun tensor(name: String, vararg dims: Long) = apply {
            tensorCount++
            str(tensors, name)
            u32(tensors, dims.size)
            dims.forEach { u64(tensors, it) }
            u32(tensors, 12) // Q4_K
            u64(tensors, 0)
        }

        fun bytes(): ByteArray {
            out.write("GGUF".toByteArray())
            u32(out, versionValue)
            u64(out, tensorCount.toLong())
            u64(out, keys.toLong())
            out.write(body.toByteArray())
            out.write(tensors.toByteArray())
            out.write(ByteArray(64)) // Alignment and the start of the weights.
            return out.toByteArray()
        }
    }

    private fun read(bytes: ByteArray) = GgufReader.read(ByteArrayInputStream(bytes))

    @Test
    fun readsTheModelDetailsAndCountsTheWeights() {
        val details = read(
            Writer()
                .string("general.architecture", "llama")
                .string("general.type", "model")
                .string("general.name", "Llama 3.2 1B Instruct")
                .string("general.size_label", "1B")
                .u32("general.file_type", 15)
                .f32("llama.rope.freq_base", 500000f)
                .bool("llama.something", true)
                .u32("llama.context_length", 131072)
                .strings("tokenizer.ggml.tokens", listOf("<|begin_of_text|>", "a", "ü", "👋"))
                .ints("tokenizer.ggml.token_type", listOf(3, 1, 1, 1))
                .nested("custom.nested", depth = 3)
                .string("tokenizer.chat_template", "{{ '<|start_header_id|>' + role + '<|end_header_id|>' }}")
                .tensor("token_embd.weight", 2048, 128256)
                .tensor("blk.0.attn_norm.weight", 2048)
                .bytes(),
        )
        assertThat(details.architecture).isEqualTo("llama")
        assertThat(details.type).isEqualTo("model")
        assertThat(details.name).isEqualTo("Llama 3.2 1B Instruct")
        assertThat(details.sizeLabel).isEqualTo("1B")
        assertThat(details.fileType).isEqualTo(15)
        assertThat(details.contextLength).isEqualTo(131072)
        assertThat(details.parameters).isEqualTo(2048L * 128256 + 2048)
        assertThat(details.version).isEqualTo(3)
        assertThat(ChatFormats.detect(details)).isEqualTo(ChatFormat.LLAMA3)
    }

    @Test
    fun readsVersion2AndU64Context() {
        val details = read(Writer(version = 2).string("general.architecture", "gemma3").u64("gemma3.context_length", 32768).bytes())
        assertThat(details.version).isEqualTo(2)
        assertThat(details.contextLength).isEqualTo(32768)
        assertThat(details.name).isNull()
        assertThat(details.chatTemplate).isNull()
        assertThat(details.parameters).isEqualTo(0)
    }

    @Test
    fun theContextIsTheArchitecturesOwn() {
        val details = read(Writer().u32("bert.context_length", 512).string("general.architecture", "qwen3").u32("qwen3.context_length", 40960).bytes())
        assertThat(details.contextLength).isEqualTo(40960)
    }

    @Test
    fun rejectsFilesThatAreNotGguf() {
        val error = assertThrows(GgufException::class.java) { read("PK\u0003\u0004 not a model at all".toByteArray()) }
        assertThat(error.message).isEqualTo("The selected file is not a GGUF model.")
        assertThrows(GgufException::class.java) { read(ByteArray(0)) }
    }

    @Test
    fun rejectsOtherVersions() {
        val error = assertThrows(GgufException::class.java) { read(Writer(version = 1).bytes()) }
        assertThat(error.message).contains("version 1")
    }

    @Test
    fun truncatedHeadersAreIncomplete() {
        val whole = Writer().string("general.architecture", "llama").strings("tokenizer.ggml.tokens", List(50) { "token$it" }).tensor("a", 4, 4).bytes()
        for (cut in listOf(10, 30, 200, whole.size - 70)) {
            val error = assertThrows(GgufException::class.java) { read(whole.copyOf(cut)) }
            assertWithMessage("cut at $cut").that(error.message).isEqualTo("The model file is incomplete.")
        }
    }

    @Test
    fun damagedCountsAndNestingAreRejected() {
        val tooMany = Writer().bytes().also { ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).putLong(8, 1L shl 40) }
        assertThat(assertThrows(GgufException::class.java) { read(tooMany) }.message).isEqualTo("The model file's header is damaged.")
        assertThrows(GgufException::class.java) { read(Writer().nested("deep", depth = 50).bytes()) }
        assertThrows(GgufException::class.java) { read(Writer().tensor("big", Long.MAX_VALUE / 2, 4).bytes()) }
    }

    /**
     * Real files (or their first megabytes), opt-in:
     * `-Pailauncher.test.ggufDir=<folder>` with qwen3.gguf, llama32.gguf, gemma3.gguf, phi4mini.gguf,
     * qwen25.gguf, r1qwen.gguf and smollm2.gguf (Qwen3 0.6B, Llama 3.2 1B, Gemma 3 1B, Phi-4 mini,
     * Qwen2.5 1.5B, DeepSeek-R1-Distill-Qwen 1.5B, SmolLM2 1.7B instruct, all Q4_K_M).
     */
    @Test
    fun readsRealModels() {
        val dir = System.getProperty("ailauncher.test.ggufDir")?.let(::File)
        assumeTrue("set -Pailauncher.test.ggufDir to run", dir?.isDirectory == true)
        val expected = mapOf(
            "qwen3.gguf" to Triple("qwen3", ChatFormat.QWEN3, 40960L),
            "qwen25.gguf" to Triple("qwen2", ChatFormat.CHATML, 32768L),
            "llama32.gguf" to Triple("llama", ChatFormat.LLAMA3, 131072L),
            "gemma3.gguf" to Triple("gemma3", ChatFormat.GEMMA, 32768L),
            "phi4mini.gguf" to Triple("phi3", ChatFormat.PHI3, 131072L),
            "r1qwen.gguf" to Triple("qwen2", ChatFormat.DEEPSEEK, 131072L),
            "smollm2.gguf" to Triple("llama", ChatFormat.CHATML, 8192L),
        )
        val parameters = mapOf("qwen3.gguf" to 596_049_920L, "llama32.gguf" to 1_235_814_432L, "gemma3.gguf" to 999_885_952L, "phi4mini.gguf" to 3_836_021_856L)
        for ((name, want) in expected) {
            val file = File(dir, name)
            if (!file.isFile) continue
            val details = file.inputStream().use(GgufReader::read)
            assertWithMessage(name).that(details.architecture).isEqualTo(want.first)
            assertWithMessage(name).that(ChatFormats.detect(details)).isEqualTo(want.second)
            assertWithMessage(name).that(details.contextLength).isEqualTo(want.third)
            assertWithMessage(name).that(details.fileType).isEqualTo(15)
            assertWithMessage(name).that(details.type).isEqualTo("model")
            parameters[name]?.let { assertWithMessage(name).that(details.parameters).isEqualTo(it) }
        }
    }
}
