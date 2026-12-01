package com.ailauncher.domain.automation

import com.ailauncher.domain.model.AppCategory
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale

/*
 * SMART_ROUTINES (1.13, full version first): "when this happens, do that", run on the phone.
 * A routine has one trigger and one or more actions. Android limits what an app may do in the
 * background, so actions that open something are delivered as a notification to tap unless the
 * home screen is showing, and "Ask first" (on by default) always asks before acting.
 */

@Serializable
data class Routine(
    val id: Long = 0,
    val name: String,
    val enabled: Boolean = true,
    val trigger: RoutineTrigger,
    val actions: List<RoutineAction>,
    /** Ask (notification or in-app prompt) before running. */
    val askFirst: Boolean = true,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val lastRunAt: Long? = null,
) {
    companion object {
        const val MAX_NAME = 60
        const val MAX_ACTIONS = 5
        const val MAX_ROUTINES = 30
    }
}

/** What starts a routine. Only events Android lets a home app see without new permissions. */
@Serializable
sealed interface RoutineTrigger {
    /** At [hour]:[minute] on [days] (empty = every day). */
    @Serializable
    @SerialName("time")
    data class AtTime(val hour: Int, val minute: Int, val days: Set<DayOfWeek> = emptySet()) : RoutineTrigger

    /** When the battery drops below [percent] while not charging. */
    @Serializable
    @SerialName("battery_below")
    data class BatteryBelow(val percent: Int) : RoutineTrigger

    @Serializable
    @SerialName("charger")
    data class Charger(val connected: Boolean) : RoutineTrigger

    /** Headphones, Bluetooth audio or a car connected; [nameContains] narrows it to one device. */
    @Serializable
    @SerialName("audio_device")
    data class AudioDevice(val kind: AudioDeviceKind, val nameContains: String? = null) : RoutineTrigger

    /** [minutes] before the next calendar event starts (needs calendar access). */
    @Serializable
    @SerialName("before_event")
    data class BeforeEvent(val minutes: Int) : RoutineTrigger

    /** When the user opens [packageName] from AI Launcher (Android doesn't tell about other launches). */
    @Serializable
    @SerialName("app_opened")
    data class AppOpened(val packageName: String, val label: String) : RoutineTrigger

    /** Only when the user runs it. */
    @Serializable
    @SerialName("manual")
    data object Manual : RoutineTrigger
}

@Serializable
enum class AudioDeviceKind(val label: String) {
    ANY("Any headphones or speaker"),
    HEADPHONES("Wired or USB headphones"),
    BLUETOOTH("Bluetooth audio"),
    CAR("Car (Bluetooth or car mode)"),
}

/** What a routine does. Nothing here changes a setting Android keeps for the user alone. */
@Serializable
sealed interface RoutineAction {
    @Serializable
    @SerialName("open_folder")
    data class OpenFolder(val folderName: String) : RoutineAction

    @Serializable
    @SerialName("open_app")
    data class OpenApp(val packageName: String, val label: String) : RoutineAction

    /** Shows the apps of [category] to pick from (e.g. navigation in the car). */
    @Serializable
    @SerialName("suggest_apps")
    data class SuggestApps(val category: AppCategory) : RoutineAction

    @Serializable
    @SerialName("minimal_home")
    data class MinimalHome(val on: Boolean) : RoutineAction

    /** Needs "Do Not Disturb access" granted by the user. */
    @Serializable
    @SerialName("do_not_disturb")
    data class DoNotDisturb(val on: Boolean) : RoutineAction

    @Serializable
    @SerialName("notify")
    data class Notify(val text: String) : RoutineAction

    /** Today's agenda (calendar, reminders, planner). */
    @Serializable
    @SerialName("show_agenda")
    data object ShowAgenda : RoutineAction

    /** Android doesn't let apps switch battery saver on; this opens its settings. */
    @Serializable
    @SerialName("battery_saver_settings")
    data object BatterySaverSettings : RoutineAction
}

/** Something that happened on the phone, matched against routines' triggers. */
sealed interface RoutineEvent {
    /** A scheduled alarm for [routineId] went off (time and calendar triggers). */
    data class Scheduled(val routineId: Long) : RoutineEvent
    data class Battery(val percent: Int, val charging: Boolean) : RoutineEvent
    data class ChargerChanged(val connected: Boolean) : RoutineEvent
    data class AudioConnected(val kind: AudioDeviceKind, val name: String?) : RoutineEvent
    data class AppOpened(val packageName: String) : RoutineEvent
    data class Manual(val routineId: Long) : RoutineEvent

    /** The user confirmed a routine that asked first (from its notification or prompt). */
    data class Confirmed(val routineId: Long) : RoutineEvent
}

enum class RunOutcome(val label: String) {
    DONE("Done"),
    ASKED("Asked first"),
    SENT_AS_NOTIFICATION("Sent as a notification"),
    PARTLY("Partly done"),
    FAILED("Didn't run"),
    SKIPPED("Skipped"),
}

/** One run of a routine, kept on the phone for the history. */
data class RoutineRun(
    val id: Long = 0,
    val routineId: Long,
    val routineName: String,
    val atMillis: Long,
    /** "9:00 on weekdays", "Headphones connected", "Run by you". */
    val trigger: String,
    val outcome: RunOutcome,
    /** What happened, technically ("Work folder opened", "Do Not Disturb access missing"). */
    val detail: String? = null,
)

/** Pure rules of the routine engine (no Android), unit tested. */
object RoutineRules {

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    }

    fun encodeTrigger(trigger: RoutineTrigger): String = json.encodeToString(RoutineTrigger.serializer(), trigger)
    fun decodeTrigger(text: String): RoutineTrigger? = runCatching { json.decodeFromString(RoutineTrigger.serializer(), text) }.getOrNull()
    fun encodeActions(actions: List<RoutineAction>): String = json.encodeToString(kotlinx.serialization.builtins.ListSerializer(RoutineAction.serializer()), actions)
    fun decodeActions(text: String): List<RoutineAction>? =
        runCatching { json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(RoutineAction.serializer()), text) }.getOrNull()

    /** Why a routine can't be saved, or null when it is valid. */
    fun problem(routine: Routine): String? = when {
        routine.name.isBlank() -> "Give the routine a name."
        routine.name.length > Routine.MAX_NAME -> "Use a shorter name (${Routine.MAX_NAME} characters at most)."
        routine.actions.isEmpty() -> "Add at least one action."
        routine.actions.size > Routine.MAX_ACTIONS -> "A routine can have ${Routine.MAX_ACTIONS} actions at most."
        else -> when (val t = routine.trigger) {
            is RoutineTrigger.AtTime -> if (t.hour !in 0..23 || t.minute !in 0..59) "Pick a valid time." else null
            is RoutineTrigger.BatteryBelow -> if (t.percent !in 5..90) "Pick a battery level between 5% and 90%." else null
            is RoutineTrigger.BeforeEvent -> if (t.minutes !in 1..120) "Pick 1 to 120 minutes before the event." else null
            is RoutineTrigger.AppOpened -> if (t.packageName.isBlank()) "Pick an app." else null
            else -> null
        } ?: routine.actions.firstNotNullOfOrNull { action ->
            when (action) {
                is RoutineAction.Notify -> if (action.text.isBlank() || action.text.length > 200) "Write a short notification text." else null
                is RoutineAction.OpenFolder -> if (action.folderName.isBlank()) "Pick a folder." else null
                is RoutineAction.OpenApp -> if (action.packageName.isBlank()) "Pick an app." else null
                else -> null
            }
        }
    }

    /** The next time a time trigger fires after [now] (strictly later), or null for other triggers. */
    fun nextTime(trigger: RoutineTrigger, now: ZonedDateTime): ZonedDateTime? {
        if (trigger !is RoutineTrigger.AtTime) return null
        var candidate = now.withHour(trigger.hour).withMinute(trigger.minute).withSecond(0).withNano(0)
        if (!candidate.isAfter(now)) candidate = candidate.plusDays(1)
        repeat(8) {
            if (trigger.days.isEmpty() || candidate.dayOfWeek in trigger.days) return candidate
            candidate = candidate.plusDays(1)
        }
        return null
    }

    /**
     * Whether [event] starts [routine]. Battery and audio events need their previous state
     * ([previous]) so a routine fires once when the level is crossed or the device connects, not
     * on every reading.
     */
    fun matches(routine: Routine, event: RoutineEvent, previous: RoutineEvent? = null): Boolean {
        if (!routine.enabled && event !is RoutineEvent.Manual && event !is RoutineEvent.Confirmed) return false
        return when (event) {
            is RoutineEvent.Scheduled -> event.routineId == routine.id &&
                (routine.trigger is RoutineTrigger.AtTime || routine.trigger is RoutineTrigger.BeforeEvent)
            is RoutineEvent.Manual -> event.routineId == routine.id
            is RoutineEvent.Confirmed -> event.routineId == routine.id
            is RoutineEvent.Battery -> {
                val t = routine.trigger as? RoutineTrigger.BatteryBelow ?: return false
                // Only on crossing the level: not when the app starts with the battery already low.
                val before = (previous as? RoutineEvent.Battery)?.percent ?: return false
                !event.charging && event.percent < t.percent && before >= t.percent
            }
            is RoutineEvent.ChargerChanged -> (routine.trigger as? RoutineTrigger.Charger)?.connected == event.connected
            is RoutineEvent.AudioConnected -> {
                val t = routine.trigger as? RoutineTrigger.AudioDevice ?: return false
                val kindOk = t.kind == AudioDeviceKind.ANY || t.kind == event.kind ||
                    // A car is also Bluetooth audio.
                    (t.kind == AudioDeviceKind.BLUETOOTH && event.kind == AudioDeviceKind.CAR)
                val nameOk = t.nameContains.isNullOrBlank() || event.name?.contains(t.nameContains.trim(), ignoreCase = true) == true
                kindOk && nameOk
            }
            is RoutineEvent.AppOpened -> (routine.trigger as? RoutineTrigger.AppOpened)?.packageName == event.packageName
        }
    }

    /** Actions that need the app on screen (Android blocks opening things from the background). */
    fun needsForeground(action: RoutineAction): Boolean = when (action) {
        is RoutineAction.OpenFolder, is RoutineAction.OpenApp, RoutineAction.ShowAgenda, RoutineAction.BatterySaverSettings -> true
        // Suggestions wait on the home screen; the rest changes settings or posts a notification.
        is RoutineAction.SuggestApps, is RoutineAction.MinimalHome, is RoutineAction.DoNotDisturb, is RoutineAction.Notify -> false
    }

    /** Actions that change how the phone behaves; they never run without "Ask first" or the user's tap. */
    fun changesDevice(action: RoutineAction): Boolean = action is RoutineAction.DoNotDisturb

    /** A car's Bluetooth name usually says so; car mode counts too. */
    fun audioKind(bluetooth: Boolean, wired: Boolean, name: String?, carMode: Boolean): AudioDeviceKind? = when {
        carMode -> AudioDeviceKind.CAR
        bluetooth && name != null && CAR_NAME.containsMatchIn(name) -> AudioDeviceKind.CAR
        bluetooth -> AudioDeviceKind.BLUETOOTH
        wired -> AudioDeviceKind.HEADPHONES
        else -> null
    }

    private val CAR_NAME = Regex(
        """\b(?:car|auto|android auto|carplay|sync|uconnect|mbux|idrive|my\s?car|vw|volkswagen|toyota|honda|hyundai|kia|ford|bmw|audi|mercedes|skoda|tata|mahindra|maruti|suzuki|nissan|renault|tesla|mg)\b""",
        RegexOption.IGNORE_CASE,
    )

    // ------------------------------------------------------------------------- descriptions

    fun describe(trigger: RoutineTrigger): String = when (trigger) {
        is RoutineTrigger.AtTime -> "At ${twoDigits(trigger.hour)}:${twoDigits(trigger.minute)}" + days(trigger.days)
        is RoutineTrigger.BatteryBelow -> "When the battery drops below ${trigger.percent}%"
        is RoutineTrigger.Charger -> if (trigger.connected) "When the charger is plugged in" else "When the charger is unplugged"
        is RoutineTrigger.AudioDevice -> when (trigger.kind) {
            AudioDeviceKind.ANY -> "When headphones or a speaker connect"
            AudioDeviceKind.HEADPHONES -> "When wired headphones connect"
            AudioDeviceKind.BLUETOOTH -> "When Bluetooth audio connects"
            AudioDeviceKind.CAR -> "When the phone connects to the car"
        } + (trigger.nameContains?.takeIf { it.isNotBlank() }?.let { " (named \"$it\")" } ?: "")
        is RoutineTrigger.BeforeEvent -> "${trigger.minutes} min before a calendar event"
        is RoutineTrigger.AppOpened -> "When you open ${trigger.label} from AI Launcher"
        RoutineTrigger.Manual -> "When you run it"
    }

    fun describe(action: RoutineAction): String = when (action) {
        is RoutineAction.OpenFolder -> "Open the ${action.folderName} folder"
        is RoutineAction.OpenApp -> "Open ${action.label}"
        is RoutineAction.SuggestApps -> "Suggest ${action.category.displayName.lowercase()} apps"
        is RoutineAction.MinimalHome -> if (action.on) "Switch to the minimal home screen" else "Switch back to the full home screen"
        is RoutineAction.DoNotDisturb -> if (action.on) "Turn Do Not Disturb on" else "Turn Do Not Disturb off"
        is RoutineAction.Notify -> "Remind me: \"${action.text}\""
        RoutineAction.ShowAgenda -> "Show today's agenda"
        RoutineAction.BatterySaverSettings -> "Open battery saver settings"
    }

    /** "At 09:00 on weekdays → Open the Work folder. Asks first." */
    fun preview(routine: Routine): String = buildString {
        append(describe(routine.trigger))
        append(" → ")
        append(routine.actions.joinToString(", then ") { describe(it).replaceFirstChar { c -> c.lowercase() } })
        append(if (routine.askFirst) ". Asks first." else ".")
    }

    private fun days(days: Set<DayOfWeek>): String = when {
        days.isEmpty() || days.size == 7 -> " every day"
        days == WEEKDAYS -> " on weekdays"
        days == WEEKEND -> " at the weekend"
        else -> " on " + days.sorted().joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) }
    }

    private fun twoDigits(n: Int) = n.toString().padStart(2, '0')

    val WEEKDAYS = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
    val WEEKEND = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

    /** Ready-made routines from the 2.0 brief; all ask first and start switched off until saved. */
    fun templates(): List<Routine> = listOf(
        Routine(name = "Work time", trigger = RoutineTrigger.AtTime(9, 0, WEEKDAYS), actions = listOf(RoutineAction.OpenFolder("Work"))),
        Routine(name = "In the car", trigger = RoutineTrigger.AudioDevice(AudioDeviceKind.CAR), actions = listOf(RoutineAction.SuggestApps(AppCategory.TRAVEL))),
        Routine(name = "Headphones in", trigger = RoutineTrigger.AudioDevice(AudioDeviceKind.ANY), actions = listOf(RoutineAction.SuggestApps(AppCategory.MEDIA))),
        Routine(name = "Low battery", trigger = RoutineTrigger.BatteryBelow(20), actions = listOf(RoutineAction.BatterySaverSettings)),
        Routine(
            name = "Bedtime",
            trigger = RoutineTrigger.AtTime(22, 30),
            actions = listOf(RoutineAction.MinimalHome(true), RoutineAction.DoNotDisturb(true)),
        ),
        Routine(name = "Before meetings", trigger = RoutineTrigger.BeforeEvent(10), actions = listOf(RoutineAction.ShowAgenda)),
    )
}
