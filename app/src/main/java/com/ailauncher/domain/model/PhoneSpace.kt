package com.ailauncher.domain.model

import kotlinx.serialization.Serializable

/**
 * PHONE_SPACES (1.31): the screen of another app that opens the phone maker's own private or
 * second space, such as vivo's Private space. The space belongs to the phone's software: AI
 * Launcher only opens a screen the phone lets other apps open, and the phone asks for its own
 * password there.
 */
@Serializable
data class SpaceEntry(val packageName: String, val className: String, val label: String = "") {
    val key: String get() = "$packageName/$className"

    /** The class name without its package, for showing under the label. */
    val shortName: String get() = className.substringAfterLast('.')
}

/** An activity on the phone, as Android's package manager describes it. */
data class FoundScreen(
    val packageName: String,
    val className: String,
    val label: String,
    val exported: Boolean,
    val enabled: Boolean,
    /** It needs a permission that AI Launcher doesn't hold, so it can't be opened from here. */
    val locked: Boolean,
)

/** A phone maker whose private or second space AI Launcher knows where to look for. */
enum class SpaceMaker(val spaceName: String, val manufacturer: String, val packages: List<String>) {
    /** vivo and iQOO: the Origin privacy system and the launcher shown inside Private space. */
    VIVO("vivo Private space", "vivo", listOf("com.vivo.xspace", "com.vivo.privacylauncher")),
}

/** A screen worth trying, best first. */
data class SpaceCandidate(
    val entry: SpaceEntry,
    /** From the space's own app (rather than from Settings). */
    val fromSpaceApp: Boolean,
    /** Its name says it enters or switches to the space. */
    val likely: Boolean,
)

object SpaceRules {

    /** Every package of every maker the launcher looks into. */
    val SPACE_PACKAGES: List<String> = SpaceMaker.entries.flatMap { it.packages }

    /** Words in a Settings screen's name that point at a private or second space. */
    private val SPACE_WORDS = listOf("xspace", "privatespace", "privacyspace", "secondspace", "second_space", "privacy", "private")

    /** Settings screens that only sound right ("private DNS", dialogs). */
    private val NOT_SPACE = listOf("dns", "dialog", "volume", "location", "permission", "camera", "microphone")

    /** Words in a space app's screen that suggest it enters or switches to the space. */
    private val ENTRY_WORDS = listOf("enter", "switch", "entry", "launch", "main", "home", "unlock", "verify", "password", "guide")

    /** At most this many screens are offered. */
    const val MAX_CANDIDATES = 12

    fun makerFor(manufacturer: String): SpaceMaker? = SpaceMaker.entries.firstOrNull { it.manufacturer.equals(manufacturer.trim(), ignoreCase = true) }

    /** Whether a screen of Settings (or another app) is about a private or second space, by its class name. */
    fun mentionsSpace(className: String): Boolean {
        val name = className.substringAfterLast('.').lowercase()
        return SPACE_WORDS.any { it in name } && NOT_SPACE.none { it in name }
    }

    /**
     * The screens worth trying, from what the phone reports: only ones other apps may open
     * (exported, enabled, no permission AI Launcher lacks). Every such screen of a space app is
     * kept, and of other apps only those whose name mentions a space. Screens that look like the
     * way in come first, then the space apps' other screens, then Settings.
     */
    fun candidates(found: List<FoundScreen>): List<SpaceCandidate> = found
        .asSequence()
        .filter { it.exported && it.enabled && !it.locked }
        .filter { it.packageName in SPACE_PACKAGES || mentionsSpace(it.className) }
        .distinctBy { it.packageName to it.className }
        .map { screen ->
            val fromSpaceApp = screen.packageName in SPACE_PACKAGES
            val name = screen.className.substringAfterLast('.').lowercase()
            SpaceCandidate(
                entry = SpaceEntry(screen.packageName, screen.className, screen.label.ifBlank { readable(screen.className) }),
                fromSpaceApp = fromSpaceApp,
                likely = fromSpaceApp && ENTRY_WORDS.any { it in name },
            )
        }
        .sortedWith(compareByDescending<SpaceCandidate> { it.likely }.thenByDescending { it.fromSpaceApp }.thenBy { it.entry.shortName })
        .take(MAX_CANDIDATES)
        .toList()

    /** "com.vivo.xspace.ui.XSpaceEntryActivity" reads "Xspace entry". */
    fun readable(className: String): String {
        val words = className.substringAfterLast('.').removeSuffix("Activity")
            .replace(Regex("(?<=[a-z0-9])(?=[A-Z])|_+"), " ")
            .trim()
            .lowercase()
        return words.replaceFirstChar { it.uppercase() }.ifBlank { className.substringAfterLast('.') }
    }
}
