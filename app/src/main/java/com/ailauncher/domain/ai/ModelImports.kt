package com.ailauncher.domain.ai

import com.ailauncher.domain.model.ChatFormat
import com.ailauncher.domain.model.GgufDetails
import com.ailauncher.domain.system.SystemFormat
import java.util.Locale

/**
 * CUSTOM_MODELS (1.37): what a picked GGUF file is and how well it will work on this phone,
 * shown before it is copied ("Import this model?").
 */
data class ModelImportCheck(
    val title: String,
    /** Label and value rows: architecture, size, quantization, file size, chat format, context. */
    val facts: List<Pair<String, String>>,
    val checks: List<CompatibilityCheck>,
    /** False when the file can't chat on its own (an adapter, a vision projector, an embedding model) or doesn't fit in storage. */
    val canImport: Boolean,
    val format: ChatFormat,
    val details: GgufDetails,
)

/** CUSTOM_MODELS: the import check and the one-line summaries of an imported model. Pure. */
object ModelImports {

    /** RAM the rest of the phone keeps using while the model runs (as [com.ailauncher.domain.system.ModelAdvice]). */
    private const val SYSTEM_RESERVE = 3L * 1024 * 1024 * 1024

    /** The rest of the phone and the engine's buffers, on top of the weights and their context (see [comfortableRam]). */
    private const val COMFORT_BASE = 2_300_000_000L

    private const val STORAGE_MARGIN = 64L * 1024 * 1024

    /** `general.architecture` of models that turn text into numbers for search and can't chat. */
    private val EMBEDDING_ARCHITECTURES = setOf("bert", "nomic-bert", "nomic-bert-moe", "jina-bert-v2", "modern-bert", "neo-bert", "eurobert", "t5encoder")

    /** llama.cpp's LLAMA_FTYPE names. */
    private val FILE_TYPES = mapOf(
        0 to "F32", 1 to "F16", 2 to "Q4_0", 3 to "Q4_1", 7 to "Q8_0", 8 to "Q5_0", 9 to "Q5_1", 10 to "Q2_K",
        11 to "Q3_K_S", 12 to "Q3_K_M", 13 to "Q3_K_L", 14 to "Q4_K_S", 15 to "Q4_K_M", 16 to "Q5_K_S", 17 to "Q5_K_M",
        18 to "Q6_K", 19 to "IQ2_XXS", 20 to "IQ2_XS", 21 to "Q2_K_S", 22 to "IQ3_XS", 23 to "IQ3_XXS", 24 to "IQ1_S",
        25 to "IQ4_NL", 26 to "IQ3_S", 27 to "IQ3_M", 28 to "IQ2_S", 29 to "IQ2_M", 30 to "IQ4_XS", 31 to "IQ1_M",
        32 to "BF16", 36 to "TQ1_0", 37 to "TQ2_0", 38 to "MXFP4", 39 to "NVFP4",
    )
    private val UNCOMPRESSED = setOf(0, 1, 32)
    private val LARGE = setOf(7, 18)
    private val TINY = setOf(10, 19, 20, 21, 24, 28, 29, 31, 36, 37)

    fun quantization(fileType: Int?): String? = fileType?.let { FILE_TYPES[it] }

    /** "1.2B", "600M" parameters. */
    fun parameters(count: Long): String? = when {
        count <= 0 -> null
        count >= 1_000_000_000 -> String.format(Locale.US, "%.1fB", count / 1e9).replace(".0B", "B")
        count >= 1_000_000 -> "${count / 1_000_000}M"
        else -> "${maxOf(1, count / 1000)}K"
    }

    /** The file's own name for the model, or the file name without `.gguf`. */
    fun title(details: GgufDetails, fileName: String?): String =
        details.name ?: fileName?.removeSuffix(".gguf")?.removeSuffix(".GGUF")?.takeIf { it.isNotBlank() } ?: "Imported model"

    /** "good", "tight" or "too big", like [com.ailauncher.domain.system.ModelAdvice]. */
    fun ramFit(fileBytes: Long, totalRamBytes: Long): String = when {
        totalRamBytes <= 0 -> "good"
        totalRamBytes >= comfortableRam(fileBytes) -> "good"
        totalRamBytes - SYSTEM_RESERVE - fileBytes > 0 -> "tight"
        else -> "too big"
    }

    /**
     * RAM to run a model file comfortably: its weights, about 0.8 of them again for the context and
     * work buffers, and the rest of the phone. Matches the built-in models' advice: 0.6B on 3 GB,
     * 1.7B on 4 GB, 4B on 7 GB.
     */
    fun comfortableRam(fileBytes: Long): Long = fileBytes + fileBytes * 4 / 5 + COMFORT_BASE

    /** One line for the model card: "Llama 3 format · 1.2B · Q4_K_M · phone actions limited". */
    fun summary(details: GgufDetails, format: ChatFormat): String = listOfNotNull(
        "${format.label} format",
        parameters(details.parameters),
        quantization(details.fileType),
        when {
            format == ChatFormat.QWEN3 -> "phone actions and thinking"
            format == ChatFormat.CHATML && details.architecture.startsWith("qwen") -> "phone actions usually work"
            else -> "phone actions limited"
        },
    ).joinToString(" · ")

    fun check(
        details: GgufDetails,
        format: ChatFormat,
        fileName: String?,
        fileBytes: Long,
        totalRamBytes: Long,
        freeStorageBytes: Long?,
    ): ModelImportCheck {
        val kind = kindProblem(details)
        val storage = freeStorageBytes != null && fileBytes > 0 && freeStorageBytes < fileBytes + STORAGE_MARGIN
        val facts = buildList {
            add("Architecture" to details.architecture.ifEmpty { "not given" })
            parameters(details.parameters)?.let { add("Size" to "$it parameters") }
            quantization(details.fileType)?.let { add("Quantization" to it) }
            if (fileBytes > 0) add("File" to SystemFormat.bytes(fileBytes))
            add("Chat format" to if (details.chatTemplate == null) "${format.label} (the file has no template)" else "${format.label} (from the file's template)")
            details.contextLength?.let { add("Trained context" to String.format(Locale.US, "%,d tokens", it)) }
        }
        // A file that can't chat gets only that answer: its RAM or quantization don't matter.
        val checks = if (kind != null) listOf(kind) else buildList {
            add(formatCheck(details, format))
            add(ramCheck(fileBytes, totalRamBytes))
            if (storage) {
                add(CompatibilityCheck("Storage", CheckResult.PROBLEM, "Not enough free storage to copy it: it needs ${SystemFormat.bytes(fileBytes + STORAGE_MARGIN)}"))
            }
            quantizationCheck(details.fileType)?.let { add(it) }
            details.contextLength?.takeIf { it in 1 until 4096 }?.let {
                add(CompatibilityCheck("Context", CheckResult.WARNING, String.format(Locale.US, "Trained for %,d tokens only: long chats lose earlier questions sooner", it)))
            }
        }
        return ModelImportCheck(title(details, fileName), facts, checks, canImport = kind == null && !storage, format = format, details = details)
    }

    private fun kindProblem(details: GgufDetails): CompatibilityCheck? = when {
        details.type == "adapter" ->
            CompatibilityCheck("Not a model", CheckResult.PROBLEM, "This is an adapter (LoRA) for another model: it can't chat on its own")
        details.type == "mmproj" || details.architecture == "clip" ->
            CompatibilityCheck("Not a model", CheckResult.PROBLEM, "This is the picture part of a vision model (mmproj): it can't chat on its own")
        details.architecture in EMBEDDING_ARCHITECTURES ->
            CompatibilityCheck("Not a chat model", CheckResult.PROBLEM, "This is an embedding model: it turns text into numbers for search and can't chat")
        details.architecture.isEmpty() ->
            CompatibilityCheck("Unknown model", CheckResult.PROBLEM, "The file doesn't say what model it is")
        else -> null
    }

    private fun formatCheck(details: GgufDetails, format: ChatFormat): CompatibilityCheck {
        val actions = "Alarms, timers, reminders, opening apps and other common requests still work, because the phone handles those itself."
        return when (format) {
            ChatFormat.QWEN3 -> CompatibilityCheck("Qwen3 chat", CheckResult.OK, "Phone actions and thinking mode work as with the built-in models")
            ChatFormat.CHATML -> if (details.architecture.startsWith("qwen")) {
                CompatibilityCheck("Qwen-style chat", CheckResult.OK, "Phone actions usually work; there is no thinking mode")
            } else {
                CompatibilityCheck("ChatML chat", CheckResult.WARNING, "Chat works. The model may not use the launcher's tools reliably. $actions")
            }
            ChatFormat.DEEPSEEK -> CompatibilityCheck(
                "${format.label} chat",
                CheckResult.WARNING,
                "Chat works in the model's own format, and it always thinks before answering, so replies take longer. Using the launcher's tools is hit and miss. $actions",
            )
            ChatFormat.LLAMA3, ChatFormat.GEMMA, ChatFormat.PHI3, ChatFormat.PHI4 -> CompatibilityCheck(
                "${format.label} chat",
                CheckResult.WARNING,
                "Chat works in the model's own format. Using the launcher's tools is hit and miss: the model wasn't trained on them. $actions",
            )
            ChatFormat.UNKNOWN -> if (details.chatTemplate == null) {
                CompatibilityCheck("No chat template", CheckResult.WARNING, "It may be a base model rather than a chat model; it is written to as ChatML and may ramble")
            } else {
                CompatibilityCheck("Unknown chat format", CheckResult.PROBLEM, "The launcher doesn't know this model's chat format; it is written to as ChatML and may answer poorly")
            }
        }
    }

    private fun ramCheck(fileBytes: Long, totalRamBytes: Long): CompatibilityCheck {
        val ram = SystemFormat.memory(totalRamBytes)
        return when (ramFit(fileBytes, totalRamBytes)) {
            "good" -> CompatibilityCheck("Memory (RAM)", CheckResult.OK, if (totalRamBytes > 0) "Enough RAM for this model ($ram)" else "This phone's RAM is unknown")
            "tight" -> CompatibilityCheck("Memory (RAM)", CheckResult.WARNING, "Tight on $ram: it runs, but other apps may close and replies are slower")
            else -> CompatibilityCheck(
                "Memory (RAM)",
                CheckResult.PROBLEM,
                "Too big for $ram of RAM (needs about ${SystemFormat.memory(comfortableRam(fileBytes))}): it may not load; pick a smaller model or quantization",
            )
        }
    }

    private fun quantizationCheck(fileType: Int?): CompatibilityCheck? {
        val name = quantization(fileType) ?: return null
        return when (fileType) {
            in UNCOMPRESSED -> CompatibilityCheck("Quantization", CheckResult.WARNING, "$name is not compressed: about 3× larger and slower than a Q4_K_M file of the same model")
            in LARGE -> CompatibilityCheck("Quantization", CheckResult.WARNING, "$name: good quality, but larger and slower than Q4_K_M on a phone")
            in TINY -> CompatibilityCheck("Quantization", CheckResult.WARNING, "$name is compressed very strongly: answers are noticeably worse than Q4_K_M")
            else -> CompatibilityCheck("Quantization", CheckResult.OK, "$name: a good balance of size and quality")
        }
    }
}
