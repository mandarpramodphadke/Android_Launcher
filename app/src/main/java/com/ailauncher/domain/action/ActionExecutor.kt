package com.ailauncher.domain.action

import com.ailauncher.domain.ai.ToolCommand
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Outcome of running a [ToolCommand] against the Android system. */
data class ActionResult(
    val success: Boolean,
    /** Short, user-facing message shown on the tool card. */
    val message: String,
    /** Structured result returned to the model inside `<tool_response>` (kept compact). */
    val data: JsonObject? = null,
    /** Richer payload for the chat card only (URIs, package names, …); never sent to the model. */
    val display: JsonObject? = null,
) {
    companion object {
        fun ok(message: String, data: JsonObject? = null, display: JsonObject? = null) = ActionResult(true, message, data, display)
        fun fail(message: String) = ActionResult(false, message)

        /**
         * AI_CORE: a failure the model can reason about. Its tool response carries [error]'s code
         * and, when the user can fix it, what to do ([fix]), instead of a bare message.
         */
        fun fail(message: String, error: ToolError, fix: String? = null) = ActionResult(
            success = false,
            message = message,
            data = buildJsonObject {
                put("status", "error")
                put("error", error.code)
                put("message", message)
                fix?.let { put("fix", it) }
            },
        )
    }
}

/** AI_CORE: why a tool didn't do what was asked, as a code the model and the logs understand. */
enum class ToolError(val code: String) {
    /** The app, contact, file or memory named doesn't exist. */
    NOT_FOUND("not_found"),

    /** Android needs the user's permission first. */
    PERMISSION("permission_needed"),

    /** This phone can't do it (no flash, no clock app, no Vulkan…). */
    UNAVAILABLE("not_available"),

    /** It took too long and was stopped. */
    TIMEOUT("timeout"),

    /** The request didn't make sense (a time that doesn't exist…). */
    INVALID("invalid_request"),

    FAILED("failed"),
    ;

    companion object {
        /** The code for an exception a tool threw. */
        fun of(e: Throwable): ToolError = when (e) {
            is SecurityException -> PERMISSION
            is IllegalArgumentException -> INVALID
            is UnsupportedOperationException -> UNAVAILABLE
            else -> FAILED
        }
    }
}

/**
 * Executes validated tool commands (alarms, timers, reminders, app launches, device settings).
 * Implemented in the data layer with Android system APIs.
 */
interface ActionExecutor {
    suspend fun execute(command: ToolCommand): ActionResult
}
