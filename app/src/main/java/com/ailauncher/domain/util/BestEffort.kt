package com.ailauncher.domain.util

/**
 * Runs [block] and drops its result and any failure. Only for best-effort calls where an error
 * changes nothing for the user: unregistering a receiver, cancelling optional work, opening an
 * optional system screen. Anything whose failure matters must handle the [Result] instead.
 */
inline fun <T> bestEffort(block: () -> T) {
    val _ = runCatching(block)
}
