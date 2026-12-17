package com.ailauncher.data.actions

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.ailauncher.BuildConfig
import com.ailauncher.domain.action.ActionResult
import com.ailauncher.domain.action.ToolError
import com.ailauncher.domain.ai.LookChanges
import com.ailauncher.domain.ai.LookFeatures
import com.ailauncher.domain.ai.LookOutcome
import com.ailauncher.domain.ai.SettingsScreen
import com.ailauncher.domain.ai.ToolCommand
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.FolderAccent
import com.ailauncher.domain.repository.AppRepository
import com.ailauncher.domain.repository.DockRepository
import com.ailauncher.domain.repository.FolderRepository
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.domain.search.AppMatch
import com.ailauncher.domain.search.AppPick
import com.ailauncher.domain.search.AppResolver
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AI_ACTIONS (1.24): the launcher actions the assistant plans itself. Each one reads its result
 * back before the card says it worked, and says plainly what it couldn't do.
 */
@Singleton
class LauncherActionExecutor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appRepository: AppRepository,
    private val dockRepository: DockRepository,
    private val folderRepository: FolderRepository,
    private val settings: SettingsRepository,
) {
    private val features = LookFeatures(
        themeStudio = BuildConfig.THEME_STUDIO,
        techUi = BuildConfig.TECH_UI,
        drawerStyles = BuildConfig.DRAWER_STYLES,
        iconCustomization = BuildConfig.ICON_CUSTOMIZATION,
        presets2 = BuildConfig.THEME_PRESETS_2,
        textures = BuildConfig.TEXTURES,
    )

    private suspend fun apps(): List<AppInfo> = appRepository.apps.first()

    suspend fun findApp(c: ToolCommand.FindApp): ActionResult {
        val matches = AppResolver.rank(c.query, apps(), System.currentTimeMillis())
        val best = matches.firstOrNull() ?: return ActionResult.fail("No app matches \"${c.query}\".")
        val message = when {
            best.exact -> "Found ${best.app.label}"
            matches.size == 1 -> "Closest match: ${best.app.label}"
            else -> "Best match: ${best.app.label}, and ${matches.size - 1} more"
        }
        val data = buildJsonObject {
            put("status", "success")
            put("message", message)
            put("app", best.app.label)
            putJsonArray("matches") { matches.forEach { add("${it.app.label} (${it.reasons.joinToString()})") } }
        }
        return ActionResult.ok(message, data, matchesDisplay(matches))
    }

    suspend fun pinApp(c: ToolCommand.PinApp): ActionResult {
        val app = when (val pick = pick(c.appName)) {
            is Picked.App -> pick.app
            is Picked.Problem -> return pick.result
        }
        if (!c.pin) {
            if (!app.isInDock) return done("${app.label} isn't in your favourites.", app)
            dockRepository.unpinApp(app.componentKey)
            val gone = apps().firstOrNull { it.componentKey == app.componentKey }?.isInDock != true
            return if (gone) {
                done("Removed ${app.label} from your favourites.", app, undo("add ${app.label} to favourites"))
            } else {
                ActionResult.fail("${app.label} is still in your favourites; try long-pressing it in the dock.", ToolError.FAILED)
            }
        }
        if (app.isInDock) return done("${app.label} is already in your favourites.", app)
        if (!dockRepository.pinApp(app.componentKey)) {
            return ActionResult.fail(
                "Your favourites row (the dock) is full: it holds ${DockRepository.MAX_SIZE}. Remove one first, for example \"remove ${dockApps().firstOrNull() ?: "an app"} from favourites\".",
                ToolError.FAILED,
            )
        }
        val pinned = apps().firstOrNull { it.componentKey == app.componentKey }?.isInDock == true
        return if (pinned) {
            done("Added ${app.label} to your favourites (the dock).", app, undo("remove ${app.label} from favourites"))
        } else {
            ActionResult.fail("The dock didn't take ${app.label}.", ToolError.FAILED)
        }
    }

    suspend fun addToFolder(c: ToolCommand.AddAppToFolder): ActionResult {
        val app = when (val pick = pick(c.appName)) {
            is Picked.App -> pick.app
            is Picked.Problem -> return pick.result
        }
        val existing = folderRepository.findByName(c.folderName)
        if (existing == null) {
            val accent = FolderAccent.entries[Math.floorMod(c.folderName.lowercase().hashCode(), FolderAccent.entries.size)]
            val id = folderRepository.create(c.folderName, null, accent, listOf(app.packageName))
            val made = folderRepository.get(id)
            return if (made != null && app.packageName in made.packageNames) {
                done("Made a ${made.name} folder with ${app.label} in it. It's in the drawer's Folders tab.", app)
            } else {
                ActionResult.fail("The ${c.folderName} folder couldn't be made.", ToolError.FAILED)
            }
        }
        if (existing.isSmart) {
            return ActionResult.fail("${existing.name} is a smart folder: it fills itself by its rule, so apps can't be added by hand. Pick another folder.", ToolError.INVALID)
        }
        if (app.packageName in existing.packageNames) return done("${app.label} is already in ${existing.name}.", app)
        folderRepository.setApps(existing.id, existing.packageNames + app.packageName)
        val saved = folderRepository.get(existing.id)?.packageNames.orEmpty()
        return if (app.packageName in saved) {
            done("Put ${app.label} in your ${existing.name} folder.", app)
        } else {
            ActionResult.fail("${existing.name} didn't take ${app.label}.", ToolError.FAILED)
        }
    }

    suspend fun changeLook(c: ToolCommand.ChangeLook): ActionResult =
        when (val outcome = LookChanges.plan(settings.launcherSettings.first(), c, features)) {
            is LookOutcome.Rejected -> ActionResult.fail(outcome.reason, ToolError.INVALID)
            is LookOutcome.Unchanged -> ActionResult.ok(outcome.message)
            is LookOutcome.Change -> {
                settings.updateLauncherSettings(outcome.apply)
                if (outcome.holds(settings.launcherSettings.first())) {
                    ActionResult.ok(outcome.done, null, outcome.undo?.let(::undo))
                } else {
                    ActionResult.fail("The setting didn't change. Try Settings ▸ Theme.", ToolError.FAILED)
                }
            }
        }

    suspend fun openSettings(c: ToolCommand.OpenSettingsScreen): ActionResult {
        val opened = intentsFor(c.screen).any { start(it) }
        return if (opened) {
            ActionResult.ok("Opened ${c.screen.label} settings.")
        } else {
            ActionResult.fail("This phone has no ${c.screen.label} settings screen to open.", ToolError.UNAVAILABLE)
        }
    }

    // ------------------------------------------------------------------------------------------ //

    private sealed interface Picked {
        data class App(val app: AppInfo) : Picked
        data class Problem(val result: ActionResult) : Picked
    }

    private suspend fun pick(name: String): Picked = when (val pick = AppResolver.pick(name, apps(), System.currentTimeMillis())) {
        is AppPick.One -> Picked.App(pick.match.app)
        is AppPick.Ambiguous -> Picked.Problem(
            ActionResult(
                success = false,
                message = "Which one: ${pick.matches.joinToString(" or ") { it.app.label }}? Say the full name.",
                data = null,
                display = matchesDisplay(pick.matches),
            ),
        )
        is AppPick.NotFound -> Picked.Problem(
            ActionResult(
                success = false,
                message = if (pick.near.isEmpty()) "I couldn't find an app called \"$name\"." else "I couldn't find \"$name\". Did you mean ${pick.near.joinToString { it.app.label }}?",
                data = null,
                display = pick.near.takeIf { it.isNotEmpty() }?.let(::matchesDisplay),
            ),
        )
    }

    private suspend fun dockApps(): List<String> = apps().filter { it.isInDock }.sortedBy { it.dockPosition }.map { it.label }

    /** Success, with the app's name for "it" in the next request (and the message, for the model). */
    private fun done(message: String, app: AppInfo, display: JsonObject? = null): ActionResult = ActionResult.ok(
        message,
        buildJsonObject {
            put("status", "success")
            put("message", message)
            put("app", app.label)
        },
        display,
    )

    private fun undo(request: String): JsonObject = buildJsonObject {
        put("kind", UNDO_KIND)
        put("undo", request)
    }

    private fun matchesDisplay(matches: List<AppMatch>): JsonObject = buildJsonObject {
        put("kind", MATCHES_KIND)
        putJsonArray("apps") {
            matches.forEach { m ->
                addJsonObject {
                    put("componentKey", m.app.componentKey)
                    put("packageName", m.app.packageName)
                    put("label", m.app.label)
                    put("reasons", m.reasons.joinToString(" · "))
                }
            }
        }
    }

    private fun intentsFor(screen: SettingsScreen): List<Intent> = when (screen) {
        SettingsScreen.WIFI -> listOf(Intent(Settings.ACTION_WIFI_SETTINGS), Intent(Settings.ACTION_WIRELESS_SETTINGS))
        SettingsScreen.BLUETOOTH -> listOf(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        SettingsScreen.DISPLAY -> listOf(Intent(Settings.ACTION_DISPLAY_SETTINGS))
        SettingsScreen.BATTERY -> listOf(Intent(Intent.ACTION_POWER_USAGE_SUMMARY), Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
        SettingsScreen.SOUND -> listOf(Intent(Settings.ACTION_SOUND_SETTINGS))
        SettingsScreen.WALLPAPER -> listOf(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Choose wallpaper from"))
        SettingsScreen.APPS -> listOf(Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS), Intent(Settings.ACTION_APPLICATION_SETTINGS))
        SettingsScreen.STORAGE -> listOf(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
        SettingsScreen.LOCATION -> listOf(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        SettingsScreen.ACCESSIBILITY -> listOf(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        SettingsScreen.DATE_TIME -> listOf(Intent(Settings.ACTION_DATE_SETTINGS))
        SettingsScreen.LANGUAGE -> listOf(Intent(Settings.ACTION_LOCALE_SETTINGS))
        SettingsScreen.SECURITY -> listOf(Intent(Settings.ACTION_SECURITY_SETTINGS))
        SettingsScreen.PRIVACY -> listOf(Intent(Settings.ACTION_PRIVACY_SETTINGS))
        SettingsScreen.AIRPLANE -> listOf(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
        SettingsScreen.NFC -> listOf(Intent(Settings.ACTION_NFC_SETTINGS))
        SettingsScreen.DEFAULT_APPS -> listOf(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS), Intent(Settings.ACTION_HOME_SETTINGS))
        SettingsScreen.ABOUT -> listOf(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))
        SettingsScreen.DEVELOPER -> listOf(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
    }

    /** Starts [intent]; false when no screen answers it (Android may still hide some on some phones). */
    private suspend fun start(intent: Intent): Boolean = withContext(Dispatchers.Main) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    companion object {
        const val MATCHES_KIND = "app_matches"
        const val UNDO_KIND = "undo"
    }
}
