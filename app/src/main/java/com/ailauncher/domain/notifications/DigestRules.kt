package com.ailauncher.domain.notifications

import com.ailauncher.domain.model.LauncherSettings

/** What the notification digest records and for how long. Pure (tested). */
data class DigestRules(
    val retentionMillis: Long = DEFAULT_RETENTION_MILLIS,
    val paused: Boolean = false,
    val blockedApps: Set<String> = emptySet(),
) {
    /** Whether a notification from [packageName] is recorded now. */
    fun records(packageName: String): Boolean = !paused && packageName !in blockedApps

    companion object {
        const val DEFAULT_RETENTION_MILLIS = LauncherSettings.DEFAULT_DIGEST_HOURS * 3_600_000L
    }
}

/**
 * The rules from Settings. Without the controls (NOTIFICATION_CONTROLS off: the Play version for
 * now) the digest records everything for 24 hours, as before, whatever a restored backup says.
 */
fun LauncherSettings.digestRules(controls: Boolean): DigestRules {
    if (!controls) return DigestRules()
    val hours = digestRetentionHours.takeIf { it in LauncherSettings.DIGEST_HOUR_CHOICES } ?: LauncherSettings.DEFAULT_DIGEST_HOURS
    return DigestRules(retentionMillis = hours * 3_600_000L, paused = digestPaused, blockedApps = digestBlockedApps)
}
