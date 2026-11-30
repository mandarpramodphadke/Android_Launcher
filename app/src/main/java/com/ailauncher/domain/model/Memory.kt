package com.ailauncher.domain.model

/**
 * Something the user asked the assistant to remember ("my car is on level 3"). Stored on the
 * phone only (ASSISTANT_MEMORY). With AI_CORE only the memories that matter to a request are shown
 * to the model, next to that request (see MemoryRules.select).
 */
data class Memory(
    val id: Long,
    val text: String,
    val createdAt: Long,
    /** AI_CORE: what the memory is about (guessed when saved; the user can change it). */
    val category: MemoryCategory = MemoryCategory.NOTE,
    val importance: MemoryImportance = MemoryImportance.NORMAL,
    /** Temporary information ("I parked on level 3") is deleted after this time. */
    val expiresAt: Long? = null,
    val updatedAt: Long = createdAt,
) {
    fun expired(now: Long): Boolean = expiresAt != null && expiresAt <= now

    companion object {
        /** Longest single memory, in characters. */
        const val MAX_LENGTH = 200

        /** Most memories kept; saving one more drops the oldest. */
        const val MAX_COUNT = 50
    }
}

enum class MemoryCategory(val label: String) {
    PERSONAL("Personal"),
    WORK("Work"),
    DEVICE("This phone"),
    APPS("Apps"),
    PRODUCTIVITY("Productivity"),
    NOTE("Note"),
    TEMPORARY("Temporary"),
}

enum class MemoryImportance(val label: String, val description: String) {
    /** Only used when a request is clearly about it. */
    LOW("Only when asked", "Used only when you ask about it"),
    NORMAL("Normal", "Used when it's relevant"),
    /** Always given to the assistant (a few at most). */
    HIGH("Always", "Always given to the assistant"),
}

/** What saving a memory did (AI_CORE). */
sealed interface MemorySave {
    data class Saved(val memory: Memory, val replaced: Memory? = null) : MemorySave
    /** The same thing was already remembered; it was refreshed instead. */
    data class Duplicate(val memory: Memory) : MemorySave
    /** Passwords, PINs and card numbers are not stored. */
    data object RefusedSecret : MemorySave
    data object Empty : MemorySave
}
