package com.ailauncher.domain.model

import kotlinx.serialization.Serializable

/**
 * How a model wants its conversation written (its chat template). The built-in models are
 * [QWEN3]; CUSTOM_MODELS (1.37) picks one of the others for an imported model from the template
 * in its file ([com.ailauncher.domain.ai.ChatFormats.detect]).
 */
enum class ChatFormat(val label: String) {
    /** Qwen3: ChatML with tool calls and a thinking switch. */
    QWEN3("Qwen3"),

    /** ChatML without the thinking switch (Qwen2.5, SmolLM and others). */
    CHATML("ChatML"),
    LLAMA3("Llama 3"),
    GEMMA("Gemma"),

    /** Phi-3, Phi-3.5 and Phi-4-mini. */
    PHI3("Phi-3"),

    /** Phi-4: ChatML with `<|im_sep|>`. */
    PHI4("Phi-4"),

    /** DeepSeek R1 and V3, including the R1 distills of Qwen and Llama. */
    DEEPSEEK("DeepSeek"),

    /** A template the launcher doesn't know: written as ChatML, as llama.cpp does. */
    UNKNOWN("Unknown"),
}

/**
 * CUSTOM_MODELS: what an imported GGUF file says about itself (its metadata), read once when it
 * is imported and kept next to it as `<file>.json`.
 */
@Serializable
data class GgufDetails(
    /** `general.architecture`, e.g. "qwen3", "llama", "gemma3". */
    val architecture: String,
    /** `general.name`, e.g. "Llama-3.2-1B-Instruct". */
    val name: String? = null,
    /** `general.size_label`, e.g. "1B" (sometimes "mini"). */
    val sizeLabel: String? = null,
    /** `general.type`: "model", or "adapter" / "mmproj" for files that can't chat on their own. */
    val type: String? = null,
    /** Weights in all tensors. */
    val parameters: Long = 0,
    /** `general.file_type` (llama.cpp's LLAMA_FTYPE): 15 is Q4_K_M. */
    val fileType: Int? = null,
    /** `<architecture>.context_length`: the longest context it was trained for. */
    val contextLength: Long? = null,
    /** `tokenizer.chat_template` (Jinja), if the file has one. */
    val chatTemplate: String? = null,
    /** GGUF format version. */
    val version: Int = 3,
)

/** Description of a downloadable (or user-imported) GGUF build. */
data class ModelSpec(
    val id: String,
    val displayName: String,
    /** Path relative to the app's models directory. */
    val fileName: String,
    /** Empty for imported models. */
    val downloadUrl: String,
    val sizeBytes: Long,
    /** Hex SHA-256 of the file, verified after download. Null skips verification. */
    val sha256: String?,
    val license: String,
    /** One line for the model picker ("Fastest, basic answers"). */
    val summary: String = "",
    /** Phones with less total RAM than this are warned before choosing the model. */
    val recommendedRamBytes: Long = 0L,
    /** How prompts are written for it. CUSTOM_MODELS: from an imported file's template. */
    val chatFormat: ChatFormat = ChatFormat.QWEN3,
    /** CUSTOM_MODELS: an imported file's metadata. */
    val details: GgufDetails? = null,
) {
    val imported: Boolean get() = id.startsWith(IMPORTED_PREFIX)

    companion object {
        const val IMPORTED_PREFIX = "imported:"
    }
}

/** One entry of the model switcher: a catalog or imported model, its file state, and whether it is active. */
data class ModelOption(val spec: ModelSpec, val state: ModelFileState, val active: Boolean)

/** State of the model file on disk and of its download. */
sealed interface ModelFileState {
    data object Missing : ModelFileState

    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long,
        val bytesPerSecond: Long,
    ) : ModelFileState {
        val fraction: Float get() = if (totalBytes <= 0) 0f else (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
        val etaSeconds: Long? get() = if (bytesPerSecond <= 0) null else (totalBytes - downloadedBytes) / bytesPerSecond
    }

    /** Download stopped by the user; the partial file is kept and resumed with an HTTP Range. */
    data class Paused(val downloadedBytes: Long, val totalBytes: Long) : ModelFileState

    data class Verifying(val totalBytes: Long) : ModelFileState

    data class Importing(val copiedBytes: Long, val totalBytes: Long) : ModelFileState

    data class Failed(val message: String, val downloadedBytes: Long, val totalBytes: Long) : ModelFileState

    data class Ready(val sizeBytes: Long, val path: String) : ModelFileState
}
