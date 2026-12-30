package com.ailauncher.domain.ai

import com.ailauncher.domain.model.ChatFormat
import com.ailauncher.domain.model.GgufDetails
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ModelImportsTest {

    private val gib = 1024L * 1024 * 1024
    private val llama = GgufDetails(
        architecture = "llama",
        name = "Llama 3.2 1B Instruct",
        type = "model",
        parameters = 1_235_814_432,
        fileType = 15,
        contextLength = 131072,
        chatTemplate = "<|start_header_id|>{{ role }}<|end_header_id|>",
    )

    private fun check(
        details: GgufDetails = llama,
        format: ChatFormat = ChatFormats.detect(details),
        bytes: Long = 807_694_464,
        ram: Long = 8 * gib,
        free: Long? = 20 * gib,
    ) = ModelImports.check(details, format, "Llama-3.2-1B-Instruct-Q4_K_M.gguf", bytes, ram, free)

    private fun ModelImportCheck.result(name: String) = checks.single { it.name == name }.result

    @Test
    fun describesAModel() {
        val check = check()
        assertThat(check.title).isEqualTo("Llama 3.2 1B Instruct")
        assertThat(check.canImport).isTrue()
        assertThat(check.format).isEqualTo(ChatFormat.LLAMA3)
        assertThat(check.facts).containsAtLeast(
            "Architecture" to "llama",
            "Size" to "1.2B parameters",
            "Quantization" to "Q4_K_M",
            "File" to "808 MB",
            "Chat format" to "Llama 3 (from the file's template)",
            "Trained context" to "131,072 tokens",
        ).inOrder()
        assertThat(check.result("Llama 3 chat")).isEqualTo(CheckResult.WARNING)
        assertThat(check.result("Memory (RAM)")).isEqualTo(CheckResult.OK)
        assertThat(check.result("Quantization")).isEqualTo(CheckResult.OK)
        assertThat(check.checks.none { it.name == "Storage" || it.name == "Context" }).isTrue()
    }

    @Test
    fun titleFallsBackToTheFileName() {
        assertThat(ModelImports.title(llama.copy(name = null), "my-model.gguf")).isEqualTo("my-model")
        assertThat(ModelImports.title(llama.copy(name = null), null)).isEqualTo("Imported model")
    }

    @Test
    fun qwenModelsAreRecommended() {
        val qwen3 = GgufDetails(architecture = "qwen3", parameters = 596_049_920, fileType = 15, chatTemplate = "<|im_start|> enable_thinking")
        assertThat(check(qwen3).result("Qwen3 chat")).isEqualTo(CheckResult.OK)
        val qwen25 = GgufDetails(architecture = "qwen2", parameters = 1_777_088_000, fileType = 15, chatTemplate = "<|im_start|>")
        assertThat(check(qwen25).result("Qwen-style chat")).isEqualTo(CheckResult.OK)
        val smol = GgufDetails(architecture = "llama", parameters = 1_711_376_384, fileType = 15, chatTemplate = "<|im_start|>")
        assertThat(check(smol).result("ChatML chat")).isEqualTo(CheckResult.WARNING)
        val r1 = GgufDetails(architecture = "qwen2", fileType = 15, chatTemplate = "<｜User｜><｜Assistant｜><｜end▁of▁sentence｜>")
        assertThat(check(r1).checks.first { it.name == "DeepSeek chat" }.detail).contains("always thinks")
        assertThat(check(llama.copy(chatTemplate = "mystery"), ChatFormat.UNKNOWN).result("Unknown chat format")).isEqualTo(CheckResult.PROBLEM)
        assertThat(check(llama.copy(chatTemplate = null, architecture = "gpt2"), ChatFormat.UNKNOWN).result("No chat template")).isEqualTo(CheckResult.WARNING)
    }

    @Test
    fun filesThatCannotChatAreBlocked() {
        val cases = listOf(
            llama.copy(type = "adapter"),
            llama.copy(type = "mmproj", architecture = "clip"),
            GgufDetails(architecture = "clip"),
            GgufDetails(architecture = "nomic-bert"),
            GgufDetails(architecture = "bert"),
            GgufDetails(architecture = ""),
        )
        for (details in cases) {
            val check = check(details)
            assertThat(check.canImport).isFalse()
            assertThat(check.checks.first().result).isEqualTo(CheckResult.PROBLEM)
        }
    }

    @Test
    fun ramFitFollowsTheBuiltInModelsAdvice() {
        // The built-in models' advice: 0.6B (397 MB) for 3 GB phones, 1.7B (1.1 GB) for 4 GB, 4B (2.5 GB) for 7 GB.
        assertThat(ModelImports.ramFit(396_705_472, 3 * gib)).isEqualTo("good")
        assertThat(ModelImports.ramFit(1_107_409_472, 4 * gib)).isEqualTo("good")
        assertThat(ModelImports.ramFit(1_107_409_472, 3 * gib)).isEqualTo("too big")
        assertThat(ModelImports.ramFit(2_497_281_120, 7 * gib)).isEqualTo("good")
        assertThat(ModelImports.ramFit(2_497_281_120, 6 * gib)).isEqualTo("tight")
        assertThat(ModelImports.ramFit(5L * 1_000_000_000, 8 * gib)).isEqualTo("tight")
        assertThat(ModelImports.ramFit(5L * 1_000_000_000, 6 * gib)).isEqualTo("too big")
        assertThat(ModelImports.ramFit(5L * 1_000_000_000, 0)).isEqualTo("good") // Unknown RAM: no warning.

        assertThat(check(bytes = 5_000_000_000, ram = 6 * gib).result("Memory (RAM)")).isEqualTo(CheckResult.PROBLEM)
        assertThat(check(bytes = 5_000_000_000, ram = 6 * gib).canImport).isTrue() // It may still load; the person decides.
    }

    @Test
    fun storageBlocksTheImport() {
        val check = check(free = 500_000_000)
        assertThat(check.result("Storage")).isEqualTo(CheckResult.PROBLEM)
        assertThat(check.canImport).isFalse()
        assertThat(check(free = null).canImport).isTrue()
    }

    @Test
    fun quantizationAndContextWarnings() {
        assertThat(check(llama.copy(fileType = 1)).result("Quantization")).isEqualTo(CheckResult.WARNING)
        assertThat(check(llama.copy(fileType = 7)).result("Quantization")).isEqualTo(CheckResult.WARNING)
        assertThat(check(llama.copy(fileType = 10)).result("Quantization")).isEqualTo(CheckResult.WARNING)
        assertThat(check(llama.copy(fileType = 30)).result("Quantization")).isEqualTo(CheckResult.OK)
        assertThat(check(llama.copy(fileType = 99)).checks.none { it.name == "Quantization" }).isTrue()
        assertThat(check(llama.copy(contextLength = 2048)).result("Context")).isEqualTo(CheckResult.WARNING)
    }

    @Test
    fun formatsNumbers() {
        assertThat(ModelImports.parameters(596_049_920)).isEqualTo("596M")
        assertThat(ModelImports.parameters(3_836_021_856)).isEqualTo("3.8B")
        assertThat(ModelImports.parameters(7_000_000_000)).isEqualTo("7B")
        assertThat(ModelImports.parameters(64_000)).isEqualTo("64K")
        assertThat(ModelImports.parameters(0)).isNull()
        assertThat(ModelImports.quantization(15)).isEqualTo("Q4_K_M")
        assertThat(ModelImports.quantization(null)).isNull()
    }

    @Test
    fun cardSummary() {
        assertThat(ModelImports.summary(llama, ChatFormat.LLAMA3)).isEqualTo("Llama 3 format · 1.2B · Q4_K_M · phone actions limited")
        assertThat(ModelImports.summary(GgufDetails(architecture = "qwen3", fileType = 15), ChatFormat.QWEN3))
            .isEqualTo("Qwen3 format · Q4_K_M · phone actions and thinking")
    }
}
