package com.ailauncher.domain.model

import java.util.Locale

/** Another Android profile on the phone, as the launcher sees it. */
enum class ProfileKind(val title: String) {
    /** The work profile AI Launcher made for clones. */
    CLONE_SPACE("Clone space"),
    WORK("Work profile"),
    /** Android's own app-clone profile (some phones make one for their "dual apps"). */
    CLONE("Phone's app clones"),
    /** Android 15's private space (its apps stay out of the Work section). */
    PRIVATE("Private space"),
    OTHER("Other profile"),
}

/** An app in another profile. [profile] is the profile's serial number on this phone. */
data class ProfileApp(
    val packageName: String,
    val activityName: String,
    val label: String,
    val profile: Long,
) {
    val key: String get() = "$profile:$packageName/$activityName"
}

/** Another profile: its apps and whether it is paused (Android's "work apps off"). */
data class OtherProfile(
    val serial: Long,
    val kind: ProfileKind,
    val paused: Boolean,
    val apps: List<ProfileApp>,
)

/** Why a clone space can't be made on this phone. */
enum class CloneBlock(val message: String) {
    NOT_SUPPORTED("This phone doesn't support work profiles, which clones need."),
    PROFILE_EXISTS("This phone already has a work profile. Android allows one, so there's no room for a clone space. Its apps are shown below."),
    NOT_ALLOWED("Android won't let AI Launcher make a work profile right now (a phone policy or another profile blocks it)."),
}

/** What AI Launcher knows about clones on this phone. */
data class CloneSpaceInfo(
    /** The clone space, once made. */
    val space: OtherProfile? = null,
    val canCreate: Boolean = false,
    val block: CloneBlock? = null,
    /** Other profiles (a work profile, the phone's own clones), shown so their apps can be opened. */
    val others: List<OtherProfile> = emptyList(),
    val checked: Boolean = false,
)

/** How a request to the clone space ended. */
enum class CloneOutcome(val code: String) {
    DONE("done"),
    ALREADY("already"),
    CANCELLED("cancelled"),
    FAILED("failed"),
    /** The clone space didn't answer as AI Launcher's own (it was made by another app). */
    NOT_OWNER("not_owner"),
    /** The app's files couldn't be read to copy it. */
    CANT_READ("cant_read"),
    ;

    companion object {
        fun of(code: String?): CloneOutcome = entries.firstOrNull { it.code == code } ?: FAILED
    }
}

/** Requests the main profile sends to AI Launcher's helper inside the clone space. */
enum class CloneCommand(val code: String) {
    STATUS("status"),
    CLONE("clone"),
    REMOVE("remove"),
    SET_LOCK("set_lock"),
    DELETE_SPACE("delete_space"),
    ;

    companion object {
        fun of(code: String?): CloneCommand? = entries.firstOrNull { it.code == code }
    }
}

object CloneRules {
    /** The apps of the main profile that can be cloned: not AI Launcher, not cloned already. */
    fun candidates(apps: List<AppInfo>, space: OtherProfile?, ownPackage: String): List<AppInfo> {
        val cloned = space?.apps?.mapTo(HashSet()) { it.packageName }.orEmpty()
        return apps.asSequence()
            .filter { it.packageName != ownPackage && it.packageName !in cloned }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.ROOT) }
            .toList()
    }

    /** Apps of a profile in the order shown, AI Launcher's own helper left out. */
    fun shown(profile: OtherProfile, ownPackage: String): List<ProfileApp> =
        profile.apps.filter { it.packageName != ownPackage }.sortedBy { it.label.lowercase(Locale.ROOT) }

    fun cloneMessage(outcome: CloneOutcome, label: String): String = when (outcome) {
        CloneOutcome.DONE -> "$label is in the clone space. Open it and sign in with your second account."
        CloneOutcome.ALREADY -> "$label is already in the clone space."
        CloneOutcome.CANCELLED -> "$label wasn't cloned."
        CloneOutcome.NOT_OWNER -> "This work profile wasn't made by AI Launcher, so it can't add apps to it."
        CloneOutcome.CANT_READ -> "$label couldn't be copied. Try again, or install it from its app store inside the clone space."
        CloneOutcome.FAILED -> "$label couldn't be cloned. Some apps don't allow it."
    }

    fun removeMessage(outcome: CloneOutcome, label: String): String = when (outcome) {
        CloneOutcome.DONE, CloneOutcome.ALREADY -> "The clone of $label is removed. The original stays."
        CloneOutcome.CANCELLED -> "The clone of $label stays."
        CloneOutcome.NOT_OWNER -> "This work profile wasn't made by AI Launcher, so it can't remove apps from it."
        else -> "The clone of $label couldn't be removed. Remove it in Settings ▸ Apps (work)."
    }
}
