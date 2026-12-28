package com.ailauncher.domain.model

import com.ailauncher.domain.search.FuzzyMatcher
import java.util.Locale

/**
 * WORK_APPS (1.33): what the app drawer's Work section shows, for a work profile (one that
 * Company Portal or another employer app set up). Android keeps work apps in that profile, so
 * they aren't in the personal app list.
 */
data class WorkApps(
    /** Every work app, A to Z. */
    val apps: List<ProfileApp>,
    /** Work apps are off (Android's "Pause work apps"): they can't run or send notifications. */
    val paused: Boolean,
    /** The work profile that the on/off switch acts on. */
    val serial: Long,
)

object WorkAppRules {
    /**
     * Profiles shown as work: Android's work profiles, and profiles it doesn't name (before
     * Android 15 a launcher can't tell a work profile from other kinds, and almost every such
     * profile is a work profile). AI Launcher's clone space stays in Private Space, and the
     * phone's own app clones aren't work apps.
     */
    fun isWork(profile: OtherProfile): Boolean = profile.kind == ProfileKind.WORK || profile.kind == ProfileKind.OTHER

    /** The Work section, or null when the phone has no work profile. */
    fun of(info: CloneSpaceInfo, ownPackage: String): WorkApps? {
        val profiles = info.others.filter(::isWork)
        if (profiles.isEmpty()) return null
        val apps = profiles.asSequence()
            .flatMap { it.apps }
            .filter { it.packageName != ownPackage }
            .distinctBy { it.key }
            .sortedWith(compareBy<ProfileApp>({ it.label.lowercase(Locale.ROOT) }, { it.key }))
            .toList()
        return WorkApps(apps = apps, paused = profiles.all { it.paused }, serial = profiles.first().serial)
    }

    /** Work apps that match [query], best first (the same matching as personal apps). */
    fun search(query: String, work: WorkApps?): List<ProfileApp> {
        if (work == null || query.isBlank()) return emptyList()
        return FuzzyMatcher.rank(query, work.apps) { app -> listOf(app.label, app.packageName.substringAfterLast('.')) }.map { it.first }
    }

    /** "12 work apps", "Work apps are off". */
    fun summary(work: WorkApps): String = when {
        work.paused -> "Work apps are off"
        work.apps.size == 1 -> "1 work app"
        else -> "${work.apps.size} work apps"
    }
}
