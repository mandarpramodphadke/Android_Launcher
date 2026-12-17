package com.ailauncher.domain.ai

import com.ailauncher.domain.model.AccentPalette
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

/** AI_ACTIONS (1.24): launcher actions in words, and requests of several steps. */
class LauncherActionsTest {

    private val parser = LauncherActionParser()
    private val now = ZonedDateTime.of(2026, 12, 1, 9, 0, 0, 0, ZoneOffset.UTC)
    private val quick = QuickCommandParser(betterAnswers = true, memory = true, troubleshooting = true, dailyAssistant = true, now = { now })
    private val planner = CommandPlanner(quick, parser)
    private val installed = setOf("spotify", "maps", "youtube", "camera", "tom and jerry")
    private val context = CommandPlanner.Context(isAppName = { it.lowercase() in installed })

    private fun look(option: LookOption, value: String) = ToolCommand.ChangeLook(option, value)

    @Test
    fun favouritesAndFolders() {
        assertThat(parser.parse("Add Spotify to my favorites")).isEqualTo(ToolCommand.PinApp("Spotify", true))
        assertThat(parser.parse("put Maps on the dock")).isEqualTo(ToolCommand.PinApp("Maps", true))
        assertThat(parser.parse("pin YouTube")).isEqualTo(ToolCommand.PinApp("YouTube", true))
        assertThat(parser.parse("make Spotify a favourite")).isEqualTo(ToolCommand.PinApp("Spotify", true))
        assertThat(parser.parse("remove Maps from favourites")).isEqualTo(ToolCommand.PinApp("Maps", false))
        assertThat(parser.parse("unpin the YouTube app")).isEqualTo(ToolCommand.PinApp("YouTube", false))
        // "it" is filled in by the planner.
        assertThat(parser.parse("add it to favorites")).isEqualTo(ToolCommand.PinApp("it", true))
        // A home page is not the dock.
        assertThat(parser.parse("pin Spotify to the home screen")).isNull()

        assertThat(parser.parse("put Spotify in my Music folder")).isEqualTo(ToolCommand.AddAppToFolder("Spotify", "Music"))
        assertThat(parser.parse("move Maps into the travel folder")).isEqualTo(ToolCommand.AddAppToFolder("Maps", "Travel"))
        assertThat(parser.parse("add YouTube to a new folder called Watch later")).isEqualTo(ToolCommand.AddAppToFolder("YouTube", "Watch later"))
        // To-do lists stay to-do lists.
        assertThat(parser.parse("add milk to my shopping list")).isNull()
    }

    @Test
    fun looks() {
        assertThat(parser.parse("Change accent color to blue")).isEqualTo(look(LookOption.ACCENT, "#2F6BFF"))
        assertThat(parser.parse("set the accent colour to Sunset Orange")).isEqualTo(look(LookOption.ACCENT, "#FF6D2E"))
        assertThat(parser.parse("use emerald as the accent colour")).isEqualTo(look(LookOption.ACCENT, "#10B981"))
        assertThat(parser.parse("make the accent #ff0000")).isEqualTo(look(LookOption.ACCENT, "#FF0000"))
        assertThat(parser.parse("reset the accent colour")).isEqualTo(look(LookOption.ACCENT, LookValues.THEME_ACCENT))
        // An unknown colour is kept, so the card can say what was wrong.
        assertThat(parser.parse("change the accent colour to sparkly")).isEqualTo(look(LookOption.ACCENT, "sparkly"))

        assertThat(parser.parse("switch to dark mode")).isEqualTo(look(LookOption.THEME_MODE, "dark"))
        assertThat(parser.parse("use light theme")).isEqualTo(look(LookOption.THEME_MODE, "light"))
        assertThat(parser.parse("turn off dark mode")).isEqualTo(look(LookOption.THEME_MODE, "light"))
        assertThat(parser.parse("dark mode on")).isEqualTo(look(LookOption.THEME_MODE, "dark"))
        assertThat(parser.parse("follow the system light or dark mode")).isEqualTo(look(LookOption.THEME_MODE, "system"))
        assertThat(parser.parse("change the theme to dark")).isEqualTo(look(LookOption.THEME_MODE, "dark"))

        assertThat(parser.parse("switch to the Liquid Glass theme")).isEqualTo(look(LookOption.THEME, "LIQUID_GLASS"))
        assertThat(parser.parse("change theme to studio")).isEqualTo(look(LookOption.THEME, "STUDIO"))
        assertThat(parser.parse("apply the midnight preset")).isEqualTo(look(LookOption.THEME, "preset:midnight"))

        assertThat(parser.parse("switch drawer to 2 columns")).isEqualTo(look(LookOption.DRAWER_COLUMNS, "2"))
        assertThat(parser.parse("set the app drawer to five columns")).isEqualTo(look(LookOption.DRAWER_COLUMNS, "5"))
        assertThat(parser.parse("3 columns in the drawer")).isEqualTo(look(LookOption.DRAWER_COLUMNS, "3"))
        assertThat(parser.parse("switch the drawer style to list")).isEqualTo(look(LookOption.DRAWER_STYLE, "LIST"))
        assertThat(parser.parse("change the drawer to category cards")).isEqualTo(look(LookOption.DRAWER_STYLE, "CATEGORY_CARDS"))
        assertThat(parser.parse("set the home screen to 5 columns")).isEqualTo(look(LookOption.HOME_COLUMNS, "5"))

        assertThat(parser.parse("make the icons bigger")).isEqualTo(look(LookOption.ICON_SIZE, LookValues.BIGGER))
        assertThat(parser.parse("smaller icons")).isEqualTo(look(LookOption.ICON_SIZE, LookValues.SMALLER))
        assertThat(parser.parse("set the icon size to 110%")).isEqualTo(look(LookOption.ICON_SIZE, "110"))
        assertThat(parser.parse("hide app names")).isEqualTo(look(LookOption.APP_NAMES, "off"))
        assertThat(parser.parse("turn on labels")).isEqualTo(look(LookOption.APP_NAMES, "on"))
    }

    @Test
    fun presetsContrastAndTextures() {
        // THEME_PRESETS_2 / TEXTURES (1.25).
        assertThat(parser.parse("apply the Aurora preset")).isEqualTo(look(LookOption.THEME, "preset:aurora"))
        assertThat(parser.parse("switch to the Midnight Neon theme")).isEqualTo(look(LookOption.THEME, "preset:midnight_neon"))
        assertThat(parser.parse("use the frosted glass look")).isEqualTo(look(LookOption.THEME, "preset:frosted_glass"))
        assertThat(parser.parse("change theme to fresh mint")).isEqualTo(look(LookOption.THEME, "preset:fresh_mint"))
        // The older Midnight preset and the themes keep their names.
        assertThat(parser.parse("apply the midnight preset")).isEqualTo(look(LookOption.THEME, "preset:midnight"))
        assertThat(parser.parse("switch to the neon theme")).isEqualTo(look(LookOption.THEME, "NEON"))

        assertThat(parser.parse("use high contrast")).isEqualTo(look(LookOption.CONTRAST, "HIGH"))
        assertThat(parser.parse("turn on high contrast mode")).isEqualTo(look(LookOption.CONTRAST, "HIGH"))
        assertThat(parser.parse("set the contrast to standard")).isEqualTo(look(LookOption.CONTRAST, "STANDARD"))
        assertThat(parser.parse("turn off high contrast")).isEqualTo(look(LookOption.CONTRAST, "STANDARD"))
        assertThat(parser.parse("high contrast on")).isEqualTo(look(LookOption.CONTRAST, "HIGH"))
        assertThat(parser.parse("increase the contrast")).isEqualTo(look(LookOption.CONTRAST, "HIGH"))
        assertThat(parser.parse("reduce contrast")).isEqualTo(look(LookOption.CONTRAST, "STANDARD"))

        assertThat(parser.parse("add a grain texture")).isEqualTo(look(LookOption.TEXTURE, "GRAIN"))
        assertThat(parser.parse("add a paper texture to the home screen")).isEqualTo(look(LookOption.TEXTURE, "PAPER"))
        assertThat(parser.parse("use the brushed metal texture")).isEqualTo(look(LookOption.TEXTURE, "BRUSHED_METAL"))
        assertThat(parser.parse("try a carbon fibre texture")).isEqualTo(look(LookOption.TEXTURE, "CARBON"))
        assertThat(parser.parse("set the texture to waves")).isEqualTo(look(LookOption.TEXTURE, "WAVES"))
        assertThat(parser.parse("remove the texture")).isEqualTo(look(LookOption.TEXTURE, "NONE"))
        assertThat(parser.parse("no texture")).isEqualTo(look(LookOption.TEXTURE, "NONE"))
        // An unknown texture is kept, so the card can say what was wrong.
        assertThat(parser.parse("add a marble texture")).isEqualTo(look(LookOption.TEXTURE, "marble"))
    }

    @Test
    fun androidSettingsScreens() {
        assertThat(parser.parse("open Bluetooth settings")).isEqualTo(ToolCommand.OpenSettingsScreen(SettingsScreen.BLUETOOTH))
        assertThat(parser.parse("go to wifi settings")).isEqualTo(ToolCommand.OpenSettingsScreen(SettingsScreen.WIFI))
        assertThat(parser.parse("open the battery settings")).isEqualTo(ToolCommand.OpenSettingsScreen(SettingsScreen.BATTERY))
        assertThat(parser.parse("take me to date and time settings")).isEqualTo(ToolCommand.OpenSettingsScreen(SettingsScreen.DATE_TIME))
        assertThat(parser.parse("change my wallpaper")).isEqualTo(ToolCommand.OpenSettingsScreen(SettingsScreen.WALLPAPER))
        // "open settings" is the Settings app, and an app's own settings are that app.
        assertThat(parser.parse("open settings")).isNull()
        assertThat(parser.parse("open Spotify settings")).isNull()
    }

    @Test
    fun theBriefsExamplesBecomeSteps() {
        assertThat(planner.plan("Find Spotify, add it to favorites, and put it in my Music folder", context)).containsExactly(
            ToolCommand.FindApp("Spotify"),
            ToolCommand.PinApp("Spotify", true),
            ToolCommand.AddAppToFolder("Spotify", "Music"),
        ).inOrder()
        assertThat(planner.plan("Change accent color to blue and switch drawer to 2 columns", context)).containsExactly(
            look(LookOption.ACCENT, "#2F6BFF"),
            look(LookOption.DRAWER_COLUMNS, "2"),
        ).inOrder()
        // Steps mix with the older quick commands.
        assertThat(planner.plan("set a timer for 5 minutes then open Spotify", context)).containsExactly(
            ToolCommand.SetTimer(300, null),
            ToolCommand.LaunchApp("spotify"),
        ).inOrder()
    }

    @Test
    fun clausesThatAreNotAllUnderstoodStayOneRequest() {
        // A name with "and" in it.
        assertThat(planner.plan("open Tom and Jerry", context)).containsExactly(ToolCommand.LaunchApp("tom and jerry"))
        // The words after a message belong to it.
        val text = planner.plan("text Mum saying I'm running late and call you soon", context)!!.single()
        assertThat(text).isInstanceOf(ToolCommand.ContactAction::class.java)
        // Not understood at all: the model answers.
        assertThat(planner.plan("why is the sky blue and the grass green", context)).isNull()
        // At most five steps.
        assertThat(planner.plan("open Maps, open Spotify, open YouTube, open Camera, open Maps, open Spotify", context)?.size ?: 0).isLessThan(2)
    }

    @Test
    fun itMeansTheAppMentionedBefore() {
        assertThat(planner.plan("open it", CommandPlanner.Context(lastApp = "Spotify"))).containsExactly(ToolCommand.LaunchApp("Spotify"))
        assertThat(planner.plan("add it to my favourites", CommandPlanner.Context(lastApp = "Maps"))).containsExactly(ToolCommand.PinApp("Maps", true))
        // Without an app to refer to, the model gets the request.
        assertThat(planner.plan("add it to my favourites", CommandPlanner.Context())).isNull()
        // In a plan, the step before wins over the conversation.
        assertThat(planner.plan("open YouTube and pin it", CommandPlanner.Context(lastApp = "Maps"))).containsExactly(
            ToolCommand.LaunchApp("youtube"),
            ToolCommand.PinApp("youtube", true),
        ).inOrder()
    }

    @Test
    fun findIsOnlyForApps() {
        assertThat(planner.plan("find Spotify", context)).containsExactly(ToolCommand.FindApp("Spotify"))
        assertThat(planner.plan("where is my banking app", context)).containsExactly(ToolCommand.FindApp("banking"))
        // Not an app: the model answers.
        assertThat(planner.plan("find a good pizza place", context)).isNull()
        // Files are still files.
        assertThat(planner.plan("find my largest files", context)!!.single()).isInstanceOf(ToolCommand.FindLargestFiles::class.java)
    }

    @Test
    fun understandsIsWhatThePhoneAnswersItself() {
        assertThat(planner.understands("Find Spotify and add it to favourites")).isTrue()
        assertThat(planner.understands("open it")).isTrue()
        assertThat(planner.understands("Tell me a fact about penguins")).isFalse()
    }

    @Test
    fun routedCallsComeBackTheSame() {
        val router = ToolRouter { now }
        listOf(
            ToolCommand.FindApp("Spotify"),
            ToolCommand.PinApp("Maps", false),
            ToolCommand.AddAppToFolder("Spotify", "Music"),
            look(LookOption.ACCENT, "#2F6BFF"),
            look(LookOption.THEME, "preset:paper"),
            look(LookOption.DRAWER_COLUMNS, "2"),
            look(LookOption.ICON_SIZE, LookValues.BIGGER),
            ToolCommand.OpenSettingsScreen(SettingsScreen.DISPLAY),
        ).forEach { command ->
            val routed = router.route(RawToolCall(command.toolName, router.canonicalArguments(command)))
            assertThat((routed as ToolRouting.Valid).command).isEqualTo(command)
        }
        // An unknown colour fails with what to say instead.
        val bad = router.route(RawToolCall(ToolNames.CHANGE_LOOK, router.canonicalArguments(look(LookOption.ACCENT, "sparkly"))))
        assertThat((bad as ToolRouting.Invalid).reason).contains("Electric Blue")
        assertThat(router.summarize(look(LookOption.ACCENT, "#2F6BFF"))).isEqualTo("Accent colour: Electric Blue")
        assertThat(router.summarize(ToolCommand.PinApp("Spotify"))).isEqualTo("Add Spotify to favourites")
    }

    @Test
    fun theTenAccentsHaveNamesAndCodes() {
        assertThat(AccentPalette.SWATCHES.map { it.name }).containsExactly(
            "Electric Blue", "Neon Cyan", "Violet", "Magenta", "Coral", "Sunset Orange", "Amber", "Lime", "Emerald", "Rose",
        ).inOrder()
        assertThat(AccentPalette.find("purple")?.name).isEqualTo("Violet")
        assertThat(AccentPalette.find("#2f6bff")?.name).isEqualTo("Electric Blue")
        assertThat(AccentPalette.find("#123456")?.name).isEqualTo("#123456")
        assertThat(AccentPalette.find("sparkly")).isNull()
        assertThat(AccentPalette.NAMED.map { it.rgb }.toSet()).hasSize(AccentPalette.NAMED.size)
    }
}
