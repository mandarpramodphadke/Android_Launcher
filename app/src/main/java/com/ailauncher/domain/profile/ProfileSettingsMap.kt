package com.ailauncher.domain.profile

import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.ModelConfig
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * Which profile category each AI Launcher setting belongs to. Every setting is in exactly one
 * category or deliberately left out (ProfileSettingsMapTest checks both), so a new setting can't
 * silently go missing from profiles.
 */
object ProfileSettingsMap {

    /** Settings that only make sense on this phone or in this install; never exported. */
    val EXCLUDED = setOf(
        "onboardingCompleted",
        "modelSetupSeen",
        // A picture in this install's private storage (the profile never carries pictures).
        "chatBackground",
        // Calendar ids are this phone's.
        "hiddenCalendarIds",
        "reminderCalendarId",
        // PHONE_SPACES: a screen of this phone's own software.
        "phoneSpace",
    )

    val SETTINGS: Map<ProfileCategory, Set<String>> = mapOf(
        ProfileCategory.LAUNCHER to setOf(
            "drawerLayout", "drawerTab", "gridColumns", "homeGridColumns", "iconPackPackage", "iconShape", "iconSizePercent",
            "showHomeLabels", "dockStyle", "commandBarInDock", "homeRows", "labelSize", "labelFont", "showSuggestedApps", "showAiCommandBar",
            "homeLayout", "homeParts", "drawerLook", "emptyPageTip",
        ),
        ProfileCategory.APPEARANCE to setOf(
            "themeMode", "appTheme", "minimalMode", "homeTextColor", "homeTextShade", "iconStyle", "use24HourClock", "clockFace", "clockFont",
            "clockShowsBattery", "blurEffects", "wallpaperParallax", "hapticFeedback", "chatBackgroundDim", "mediaControls", "reduceMotion",
            "studio", "motion", "clockDesign", "batteryDesign",
        ),
        ProfileCategory.GESTURES to setOf(
            "doubleTapToLock", "swipeDownForNotifications", "swipeDownAction", "doubleTapAction", "twoFingerSwipeAction", "swipeDownApp", "doubleTapApp", "twoFingerApp",
        ),
        ProfileCategory.AI_CONFIGURATION to setOf("assistant", "spokenReplies", "autoConfirmAppLaunch"),
        ProfileCategory.PRODUCTIVITY to setOf("unusedAppThresholdDays", "staleFileThresholdDays", "saveRemindersToCalendar"),
        ProfileCategory.SEARCH_PREFERENCES to setOf("instantSearch", "searchHistory", "searchChats", "searchMemories", "searchNotifications"),
        ProfileCategory.PRIVACY_PREFERENCES to setOf(
            "notificationDigestEnabled", "notificationBadges", "assistantMemory", "digestRetentionHours", "digestPaused", "digestBlockedApps",
            "dashboardRefreshMillis", "batteryHistory", "overheatWarnings", "technicalLogs",
        ),
    )

    /** ModelConfig fields that describe this install's state rather than a preference. */
    val MODEL_EXCLUDED = emptySet<String>()

    val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        explicitNulls = true
    }

    fun toJson(settings: LauncherSettings): JsonObject = json.encodeToJsonElement(LauncherSettings.serializer(), settings).jsonObject
    fun toJson(config: ModelConfig): JsonObject = json.encodeToJsonElement(ModelConfig.serializer(), config).jsonObject

    /** The settings of [category], by name. */
    fun slice(settings: LauncherSettings, category: ProfileCategory): JsonObject {
        val keys = SETTINGS[category] ?: return JsonObject(emptyMap())
        return JsonObject(toJson(settings).filterKeys { it in keys })
    }

    /**
     * [current] with [values] for [category] applied. Unknown names (from a newer version) and
     * names of other categories are ignored; a value of the wrong type keeps the current value.
     */
    fun apply(current: LauncherSettings, category: ProfileCategory, values: JsonObject): Pair<LauncherSettings, List<String>> {
        val allowed = SETTINGS[category].orEmpty()
        val skipped = ArrayList<String>()
        var result = toJson(current)
        for ((name, value) in values) {
            if (name !in allowed) {
                skipped += name
                continue
            }
            val candidate = JsonObject(result + (name to value))
            // Decode one value at a time, so one bad value doesn't spoil the rest.
            if (runCatching { json.decodeFromJsonElement(LauncherSettings.serializer(), candidate) }.isSuccess) {
                result = candidate
            } else {
                skipped += name
            }
        }
        return json.decodeFromJsonElement(LauncherSettings.serializer(), result) to skipped
    }

    fun applyModel(current: ModelConfig, values: JsonObject): Pair<ModelConfig, List<String>> {
        val known = toJson(current).keys
        val skipped = ArrayList<String>()
        var result = toJson(current)
        for ((name, value) in values) {
            if (name !in known || name in MODEL_EXCLUDED) {
                skipped += name
                continue
            }
            val candidate = JsonObject(result + (name to value))
            if (runCatching { json.decodeFromJsonElement(ModelConfig.serializer(), candidate) }.isSuccess) result = candidate else skipped += name
        }
        return json.decodeFromJsonElement(ModelConfig.serializer(), result) to skipped
    }

    /** The value of one setting, for previews ("Theme: NEON → AMOLED"). */
    fun value(settings: JsonObject, name: String): JsonElement? = settings[name]
}
