package com.ailauncher.domain.profile

import com.ailauncher.domain.automation.Routine
import com.ailauncher.domain.automation.RoutineRules
import com.ailauncher.domain.dayroutine.DayRoutineRules
import com.ailauncher.domain.dayroutine.DaySchedule
import com.ailauncher.domain.dayroutine.RoutineHoliday
import com.ailauncher.domain.dayroutine.RoutineStep
import com.ailauncher.domain.dayroutine.StepKind
import com.ailauncher.domain.model.CategoryNames
import com.ailauncher.domain.model.Memory
import com.ailauncher.domain.model.MemoryCategory
import com.ailauncher.domain.model.MemoryImportance
import com.ailauncher.domain.search.FuzzyMatcher
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** How an import treats what is already on the phone. */
enum class ImportMode(val label: String, val description: String) {
    MERGE("Merge", "Keep what is here and add what is new. Settings in the file replace the ones here."),
    REPLACE("Replace selected", "For each category you pick, what is here is replaced by the file's."),
    RESTORE("Restore everything", "Replace every category the file holds, as if restoring a backup."),
}

enum class Severity { WARNING, ERROR }

data class ProfileIssue(val category: ProfileCategory?, val severity: Severity, val message: String)

/**
 * Checks a parsed profile before anything is changed: sizes, counts, dates, names, references.
 * An error makes its category unavailable for import; a warning means some records will be
 * skipped (and the preview and the report say which).
 */
object ProfileValidator {
    const val MAX_TEXT = 2_000
    const val MAX_CHAT_TEXT = 20_000
    const val MAX_HOME_ITEMS = 500
    const val MAX_FOLDERS = 200
    const val MAX_APPS = 3_000
    const val MAX_MEMORIES = 500
    const val MAX_CHATS = 20_000
    const val MAX_TODOS = 5_000
    const val MAX_PLANNER = 5_000
    const val MAX_REMINDERS = 1_000
    const val MAX_CATEGORIES = 5_000
    const val MAX_ALIASES = 2_000
    const val MAX_HISTORY = 100
    /** Recent searches AI Launcher keeps (UniversalSearchRepository). */
    const val KEPT_HISTORY = 20
    const val MAX_PAGES = 10
    const val MAX_ROUTINE_HISTORY = 4_000

    private val PACKAGE = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")
    private val COMPONENT = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+/[A-Za-z0-9_.$]+$")
    val PRIORITIES = setOf("low", "medium", "high")

    fun validPackage(name: String) = PACKAGE.matches(name)
    fun validComponent(name: String) = COMPONENT.matches(name)

    fun validate(file: ProfileFile, now: Long = System.currentTimeMillis()): List<ProfileIssue> = buildList {
        val m = file.metadata
        if (m.profileName.isBlank() || m.profileName.length > 100) add(ProfileIssue(null, Severity.WARNING, "The profile's name is missing or too long."))
        val c = file.categories
        fun error(cat: ProfileCategory, text: String) = add(ProfileIssue(cat, Severity.ERROR, text))
        fun warn(cat: ProfileCategory, text: String) = add(ProfileIssue(cat, Severity.WARNING, text))
        fun tooMany(cat: ProfileCategory, what: String, n: Int, max: Int) = if (n > max) error(cat, "Too many $what ($n; at most $max).") else Unit

        c.launcher?.let { l ->
            val cat = ProfileCategory.LAUNCHER
            if (l.pages !in 1..MAX_PAGES) error(cat, "The number of home pages (${l.pages}) isn't possible.")
            tooMany(cat, "home screen items", l.homeItems.size, MAX_HOME_ITEMS)
            tooMany(cat, "folders", l.folders.size, MAX_FOLDERS)
            tooMany(cat, "app settings", l.apps.size, MAX_APPS)
            val badItems = l.homeItems.count { !homeItemOk(it, l.pages) }
            if (badItems > 0) warn(cat, "$badItems home screen item(s) are incomplete and will be skipped.")
            val badFolders = l.folders.count { it.name.isBlank() || it.name.length > 60 || it.packages.any { p -> !validPackage(p) } }
            if (badFolders > 0) warn(cat, "$badFolders folder(s) have a bad name or app and will be skipped.")
            val badApps = l.apps.count { !validComponent(it.app) || !validPackage(it.packageName) || (it.customLabel?.length ?: 0) > 100 }
            if (badApps > 0) warn(cat, "$badApps app setting(s) look wrong and will be skipped.")
        }
        c.aiMemories?.let { list ->
            val cat = ProfileCategory.AI_MEMORIES
            tooMany(cat, "memories", list.size, MAX_MEMORIES)
            val bad = list.count { !memoryOk(it) }
            if (bad > 0) warn(cat, "$bad memor${if (bad == 1) "y is" else "ies are"} empty, too long or look like a password, and will be skipped.")
            if (list.size > Memory.MAX_COUNT) warn(cat, "AI Launcher keeps ${Memory.MAX_COUNT} memories; the newest are kept.")
        }
        c.assistantHistory?.let { list ->
            val cat = ProfileCategory.ASSISTANT_HISTORY
            tooMany(cat, "chat messages", list.size, MAX_CHATS)
            val bad = list.count { it.role !in setOf("user", "assistant") || it.text.length > MAX_CHAT_TEXT || it.at <= 0 }
            if (bad > 0) warn(cat, "$bad chat message(s) look wrong and will be skipped.")
        }
        c.productivity?.let { p ->
            val cat = ProfileCategory.PRODUCTIVITY
            tooMany(cat, "to-dos", p.todos.size, MAX_TODOS)
            tooMany(cat, "planner blocks", p.planner.size, MAX_PLANNER)
            tooMany(cat, "reminders", p.reminders.size, MAX_REMINDERS)
            val badTodos = p.todos.count { !todoOk(it) }
            if (badTodos > 0) warn(cat, "$badTodos to-do(s) look wrong and will be skipped.")
            val badBlocks = p.planner.count { !plannerOk(it) }
            if (badBlocks > 0) warn(cat, "$badBlocks planner block(s) have a bad date or time and will be skipped.")
            val past = p.reminders.count { it.at <= now }
            if (past > 0) warn(cat, "$past reminder(s) are in the past and will be skipped.")
            p.dayRoutine?.let { list ->
                tooMany(cat, "daily routine schedules", list.size, DayRoutineRules.MAX_SCHEDULES * 2)
                val good = daySchedules(list)
                val badSteps = list.sumOf { it.steps.size } - good.sumOf { it.steps.size }
                if (good.size < list.size) warn(cat, "${list.size - good.size} daily routine schedule(s) have no name or days and will be skipped.")
                if (badSteps > 0) warn(cat, "$badSteps daily routine step(s) have a bad time or name and will be skipped.")
            }
            p.dayRoutineHistory?.let { tooMany(cat, "days of routine history", it.size, MAX_ROUTINE_HISTORY) }
            p.dayRoutineHolidays?.let { list ->
                tooMany(cat, "routine holidays", list.size, DayRoutineRules.MAX_HOLIDAYS * 2)
                val bad = list.size - dayHolidays(list).size
                if (bad > 0) warn(cat, "$bad routine holiday(s) have bad dates and will be skipped.")
            }
        }
        c.automation?.let { list ->
            val cat = ProfileCategory.AUTOMATION
            tooMany(cat, "routines", list.size, Routine.MAX_ROUTINES)
            val bad = list.count { routineOf(it) == null }
            if (bad > 0) warn(cat, "$bad routine(s) use something this version doesn't know and will be skipped.")
            if (list.isNotEmpty()) warn(cat, "Imported routines start switched off; turn on the ones you want.")
        }
        c.appOrganization?.let { o ->
            val cat = ProfileCategory.APP_ORGANIZATION
            tooMany(cat, "app categories", o.categories.size, MAX_CATEGORIES)
            tooMany(cat, "nicknames", o.aliases.size, MAX_ALIASES)
            val bad = o.categories.count { !validPackage(it.packageName) || CategoryNames.stored(it.category) == null } +
                o.aliases.count { it.alias.isBlank() || it.alias.length > 60 || !validComponent(it.app) }
            if (bad > 0) warn(cat, "$bad categor${if (bad == 1) "y or nickname looks" else "ies or nicknames look"} wrong and will be skipped.")
        }
        c.searchPreferences?.history?.let { h ->
            if (h.size > MAX_HISTORY) error(ProfileCategory.SEARCH_PREFERENCES, "Too many recent searches (${h.size}).")
        }
        // Settings sections are checked value by value when applied (ProfileSettingsMap.apply).
        listOfNotNull(
            c.appearance?.let { ProfileCategory.APPEARANCE to it },
            c.gestures?.let { ProfileCategory.GESTURES to it },
            c.privacyPreferences?.let { ProfileCategory.PRIVACY_PREFERENCES to it },
        ).forEach { (cat, values) -> if (values.toString().length > 100_000) error(cat, "The settings are too large.") }
    }

    fun homeItemOk(item: HomeItemRecord, pages: Int): Boolean {
        if (item.page !in 0 until pages || item.x !in 0..9 || item.y !in 0..19 || item.spanX !in 1..10 || item.spanY !in 1..20) return false
        return when (item.type) {
            "app" -> item.app?.let(::validComponent) == true
            "folder" -> !item.folder.isNullOrBlank()
            "launcher_widget" -> !item.widget.isNullOrBlank() && item.widget.length <= 200
            else -> false
        }
    }

    fun memoryOk(m: MemoryRecord): Boolean = m.text.isNotBlank() && m.text.length <= Memory.MAX_LENGTH && m.createdAt > 0 &&
        !com.ailauncher.domain.memory.MemoryRules.isSecret(m.text)

    fun todoOk(t: TodoRecord): Boolean = t.title.isNotBlank() && t.title.length <= 500 && (t.notes?.length ?: 0) <= MAX_TEXT &&
        t.list.isNotBlank() && t.list.length <= 60 && t.priority.lowercase() in PRIORITIES && t.createdAt > 0

    fun plannerOk(b: PlannerRecord): Boolean = b.title.isNotBlank() && b.title.length <= 500 && b.durationMinutes in 5..1440 &&
        runCatching { LocalDate.parse(b.date) }.isSuccess && runCatching { LocalTime.parse(b.start) }.isSuccess

    /**
     * DAILY_ROUTINE: the day schedules a profile describes, as the app's own model: valid steps
     * only, days not repeated across schedules (the first schedule keeps a day), at most
     * [DayRoutineRules.MAX_SCHEDULES].
     */
    fun daySchedules(list: List<DayScheduleRecord>): List<DaySchedule> {
        val used = HashSet<DayOfWeek>()
        return list.mapNotNull { r ->
            val days = r.days.mapNotNull { name -> DayOfWeek.entries.firstOrNull { it.name.equals(name, true) } }.toSet() - used
            val steps = r.steps.mapNotNull { s ->
                val start = runCatching { LocalTime.parse(s.start) }.getOrNull() ?: return@mapNotNull null
                RoutineStep(title = s.title.trim(), kind = StepKind.fromName(s.kind.uppercase()), startMinutes = start.hour * 60 + start.minute, durationMinutes = s.durationMinutes)
                    .takeIf { DayRoutineRules.stepProblem(it) == null }
            }.take(DayRoutineRules.MAX_STEPS)
            val schedule = DaySchedule(name = r.name.trim().take(DayRoutineRules.MAX_NAME), days = days, steps = DayRoutineRules.sorted(steps), remind = r.remind)
            schedule.takeIf { it.name.isNotBlank() && it.days.isNotEmpty() }?.also { used += it.days }
        }.take(DayRoutineRules.MAX_SCHEDULES)
    }

    /** ROUTINE_HOLIDAYS: the holidays in [list] that can be kept (readable dates, not too long), at most [DayRoutineRules.MAX_HOLIDAYS]. */
    fun dayHolidays(list: List<DayHolidayRecord>): List<RoutineHoliday> = list.mapNotNull { r ->
        val from = runCatching { LocalDate.parse(r.from.trim()) }.getOrNull() ?: return@mapNotNull null
        val to = runCatching { LocalDate.parse(r.to.trim()) }.getOrNull() ?: return@mapNotNull null
        RoutineHoliday(name = r.name.trim().take(DayRoutineRules.MAX_NAME), start = from, end = to)
            .takeIf { !to.isBefore(from) && it.days <= DayRoutineRules.MAX_HOLIDAY_DAYS }
    }.take(DayRoutineRules.MAX_HOLIDAYS)

    /** The routine a record describes (switched off), or null when it can't be read or isn't valid. */
    fun routineOf(r: RoutineRecord): Routine? {
        val trigger = RoutineRules.decodeTrigger(r.trigger.toString()) ?: return null
        val actions = RoutineRules.decodeActions(r.actions.toString()) ?: return null
        val routine = Routine(name = r.name.trim(), enabled = false, trigger = trigger, actions = actions, askFirst = r.askFirst)
        return routine.takeIf { RoutineRules.problem(it) == null }
    }

    fun memoryCategory(name: String) = MemoryCategory.entries.firstOrNull { it.name.equals(name, true) } ?: MemoryCategory.NOTE
    fun memoryImportance(name: String) = MemoryImportance.entries.firstOrNull { it.name.equals(name, true) } ?: MemoryImportance.NORMAL
}

/** Keys that say two records are the same thing, for merging without duplicates. */
object ProfileKeys {
    fun memory(text: String) = FuzzyMatcher.normalize(text)
    fun todo(t: TodoRecord) = "${FuzzyMatcher.normalize(t.title)}|${FuzzyMatcher.normalize(t.list)}|${t.due}"
    fun planner(b: PlannerRecord) = "${b.date}|${b.start}|${FuzzyMatcher.normalize(b.title)}"
    fun reminder(r: ReminderRecord) = "${FuzzyMatcher.normalize(r.title)}|${r.at / 60_000}"
    fun chat(c: ChatRecord) = "${c.conversation}|${c.role}|${c.at}|${c.text.hashCode()}"
    fun routine(r: RoutineRecord) = FuzzyMatcher.normalize(r.name)
    fun folder(f: FolderRecord) = FuzzyMatcher.normalize(f.name)
    fun alias(a: AliasRecord) = FuzzyMatcher.normalize(a.alias)

    /** [imported] without those already in [existing] (and without repeats inside the file). */
    fun <T> newOnes(existing: List<T>, imported: List<T>, key: (T) -> String): List<T> {
        val seen = existing.mapTo(HashSet(), key)
        return imported.filter { seen.add(key(it)) }
    }
}

/** What importing one category would do, for the preview. */
data class CategoryPreview(
    val category: ProfileCategory,
    /** "12 to-dos (3 already here), 4 planner blocks". */
    val summary: String,
    /** Settings that would change: "appTheme: NEON → AMOLED". */
    val changes: List<String> = emptyList(),
    /** Apps the profile mentions that aren't installed here. */
    val missingApps: Int = 0,
    val notes: List<String> = emptyList(),
    /** False when the validator found an error in it. */
    val importable: Boolean = true,
)

object ProfilePreview {
    /**
     * [current] is this phone's state in profile form (all categories), [installed] the packages
     * installed here, [iconPacks] the installed icon packs and [models] the model ids available.
     */
    fun build(
        file: ProfileFile,
        current: ProfileCategories,
        installed: Set<String>,
        iconPacks: Set<String>,
        models: Set<String>,
        issues: List<ProfileIssue>,
    ): List<CategoryPreview> = file.categories.present.map { cat ->
        val errors = issues.filter { it.category == cat && it.severity == Severity.ERROR }.map { it.message }
        val warnings = issues.filter { it.category == cat && it.severity == Severity.WARNING }.map { it.message }
        val c = file.categories
        val preview = when (cat) {
            ProfileCategory.LAUNCHER -> {
                val l = c.launcher!!
                val apps = (l.homeItems.mapNotNull { it.app?.substringBefore('/') } + l.apps.map { it.packageName } + l.folders.flatMap { it.packages }).toSet()
                val missing = apps.count { it !in installed }
                val pack = l.settings["iconPackPackage"]?.toString()?.trim('"')?.takeIf { it.isNotEmpty() && it != "null" }
                CategoryPreview(
                    cat,
                    "${l.pages} page(s), ${l.homeItems.size} home item(s), ${l.folders.size} folder(s), ${l.apps.size} app setting(s)",
                    changes(current.launcher?.settings, l.settings),
                    missingApps = missing,
                    notes = listOfNotNull(
                        if (missing > 0) "$missing app(s) aren't installed here; their places are kept for when they are, or skipped on the home screen." else null,
                        if (pack != null && pack !in iconPacks) "The icon pack ($pack) isn't installed here, so the default icons are used." else null,
                        if (l.homeItems.isNotEmpty()) "Android's own widgets aren't in profiles; add them again on the home screen." else null,
                    ),
                )
            }
            ProfileCategory.APPEARANCE -> CategoryPreview(cat, "${c.appearance!!.size} setting(s)", changes(current.appearance, c.appearance))
            ProfileCategory.GESTURES -> CategoryPreview(cat, "${c.gestures!!.size} setting(s)", changes(current.gestures, c.gestures))
            ProfileCategory.PRIVACY_PREFERENCES -> CategoryPreview(
                cat,
                "${c.privacyPreferences!!.size} setting(s)",
                changes(current.privacyPreferences, c.privacyPreferences),
                notes = listOf("Permissions (notification access, usage access…) aren't granted by an import; turn them on yourself."),
            )
            ProfileCategory.AI_CONFIGURATION -> {
                val a = c.aiConfiguration!!
                val model = a.model["activeModelId"]?.toString()?.trim('"')
                CategoryPreview(
                    cat,
                    "${a.settings.size + a.model.size} setting(s)",
                    changes(current.aiConfiguration?.settings, a.settings) + changes(current.aiConfiguration?.model, a.model),
                    notes = listOfNotNull(
                        if (model != null && model !in models) "The model \"$model\" isn't on this phone: the current model stays until you download that one." else null,
                        "Model files are never in profiles.",
                    ),
                )
            }
            ProfileCategory.AI_MEMORIES -> {
                val list = c.aiMemories!!
                val here = current.aiMemories.orEmpty().map { ProfileKeys.memory(it.text) }.toSet()
                CategoryPreview(cat, "${list.size} memor${if (list.size == 1) "y" else "ies"} (${list.count { ProfileKeys.memory(it.text) in here }} already here)")
            }
            ProfileCategory.ASSISTANT_HISTORY -> {
                val list = c.assistantHistory!!
                val here = current.assistantHistory.orEmpty().map(ProfileKeys::chat).toSet()
                CategoryPreview(cat, "${list.size} message(s) (${list.count { ProfileKeys.chat(it) in here }} already here)")
            }
            ProfileCategory.PRODUCTIVITY -> {
                val p = c.productivity!!
                val todosHere = current.productivity?.todos.orEmpty().map(ProfileKeys::todo).toSet()
                val blocksHere = current.productivity?.planner.orEmpty().map(ProfileKeys::planner).toSet()
                CategoryPreview(
                    cat,
                    "${p.todos.size} to-do(s) (${p.todos.count { ProfileKeys.todo(it) in todosHere }} already here), " +
                        "${p.planner.size} planner block(s) (${p.planner.count { ProfileKeys.planner(it) in blocksHere }} already here), ${p.reminders.size} reminder(s)" +
                        (p.dayRoutine?.let { ", ${it.size} daily routine schedule(s)" } ?: "") +
                        (p.dayRoutineHistory?.let { ", ${it.size} day(s) of routine history" } ?: "") +
                        (p.dayRoutineHolidays?.let { ", ${it.size} routine holiday(s)" } ?: ""),
                    changes(current.productivity?.settings, p.settings),
                )
            }
            ProfileCategory.AUTOMATION -> {
                val list = c.automation!!
                val here = current.automation.orEmpty().map(ProfileKeys::routine).toSet()
                CategoryPreview(cat, "${list.size} routine(s) (${list.count { ProfileKeys.routine(it) in here }} with a name already here)")
            }
            ProfileCategory.APP_ORGANIZATION -> {
                val o = c.appOrganization!!
                val missing = o.categories.count { it.packageName !in installed }
                CategoryPreview(cat, "${o.categories.size} app categor${if (o.categories.size == 1) "y" else "ies"}, ${o.aliases.size} nickname(s)", missingApps = missing)
            }
            ProfileCategory.SEARCH_PREFERENCES -> {
                val s = c.searchPreferences!!
                CategoryPreview(cat, "${s.settings.size} setting(s)" + (s.history?.let { ", ${it.size} recent search(es)" } ?: ""), changes(current.searchPreferences?.settings, s.settings))
            }
        }
        preview.copy(notes = errors + warnings + preview.notes, importable = errors.isEmpty())
    }

    /** "appTheme: NEON → AMOLED" for each setting whose value differs. */
    fun changes(current: JsonObject?, incoming: JsonObject): List<String> = incoming.mapNotNull { (k, v) ->
        val now: JsonElement? = current?.get(k)
        if (now == v) null else "$k: ${short(now)} → ${short(v)}"
    }

    private fun short(v: JsonElement?): String = (v?.toString()?.trim('"') ?: "—").let { if (it.length > 40) it.take(37) + "…" else it }
}

enum class CategoryOutcome(val label: String) { IMPORTED("Imported"), PARTLY("Partly imported"), SKIPPED("Skipped"), FAILED("Failed") }

data class CategoryResult(val category: ProfileCategory, val outcome: CategoryOutcome, val detail: String)

/** What an import did, shown to the user afterwards. */
data class ImportReport(
    val results: List<CategoryResult>,
    /** True when it was rolled back and nothing changed. */
    val rolledBack: Boolean = false,
    val snapshotName: String? = null,
) {
    val ok: Boolean get() = !rolledBack && results.none { it.outcome == CategoryOutcome.FAILED }
}
