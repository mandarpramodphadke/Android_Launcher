package com.ailauncher.domain.usecase

import com.ailauncher.domain.ai.AppAspect
import com.ailauncher.domain.ai.HealthTopic
import com.ailauncher.domain.ai.InferencePhase
import com.ailauncher.domain.ai.InferenceSnapshot
import com.ailauncher.domain.ai.ModelPerformanceInputs
import com.ailauncher.domain.ai.ModelPerformanceReport
import com.ailauncher.domain.ai.QuickCommandParser
import com.ailauncher.domain.ai.RawToolCall
import com.ailauncher.domain.ai.ToolCommand
import com.ailauncher.domain.ai.ToolDefinitions
import com.ailauncher.domain.ai.ToolNames
import com.ailauncher.domain.ai.ToolRouter
import com.ailauncher.domain.ai.ToolRouting
import com.ailauncher.domain.lab.AppDetails
import com.ailauncher.domain.lab.AppPermission
import com.ailauncher.domain.lab.AppSizes
import com.ailauncher.domain.lab.AppToolReport
import com.ailauncher.domain.lab.PermissionKind
import com.ailauncher.domain.model.AssistantFeatures
import com.ailauncher.domain.model.ChatMessage
import com.ailauncher.domain.model.ChatRole
import com.ailauncher.domain.model.GenerationStats
import com.ailauncher.domain.model.InferenceMode
import com.ailauncher.domain.model.MessageStatus
import com.ailauncher.domain.model.StopReason
import com.ailauncher.domain.model.ToolInvocation
import com.ailauncher.domain.model.ToolStatus
import com.ailauncher.domain.system.BatterySample
import com.ailauncher.domain.system.HealthInputs
import com.ailauncher.domain.system.HealthReport
import com.ailauncher.presentation.SystemFixture
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime

/** AI_CORE: the troubleshooting tools reach the model only where they exist, and common questions reach them directly. */
class TroubleshootingToolsTest {

    private val parser = QuickCommandParser(betterAnswers = true, memory = true, troubleshooting = true)

    private fun names(tools: List<JsonObject>) = tools.map { (it["function"] as JsonObject)["name"]!!.jsonPrimitive.content }

    @Test
    fun theToolsAreInTheFullSetOnlyWithAiCore() {
        val on = names(ToolDefinitions.forContext(4096, deviceInfo = true, memory = true, troubleshooting = true))
        assertThat(on).containsAtLeast(ToolNames.GET_DEVICE_INFO, ToolNames.GET_SYSTEM_HEALTH, ToolNames.GET_APP_DETAILS, ToolNames.GET_MODEL_PERFORMANCE).inOrder()
        assertThat(on.indexOf(ToolNames.GET_SYSTEM_HEALTH)).isEqualTo(on.indexOf(ToolNames.GET_DEVICE_INFO) + 1)
        val off = names(ToolDefinitions.forContext(4096, deviceInfo = true, memory = true))
        assertThat(off).containsNoneOf(ToolNames.GET_SYSTEM_HEALTH, ToolNames.GET_APP_DETAILS, ToolNames.GET_MODEL_PERFORMANCE)
        // 2048-token phones keep the compact set; quick commands still reach the tools there.
        val small = names(ToolDefinitions.forContext(2048, deviceInfo = true, memory = true, troubleshooting = true))
        assertThat(small).containsNoneOf(ToolNames.GET_SYSTEM_HEALTH, ToolNames.GET_APP_DETAILS, ToolNames.GET_MODEL_PERFORMANCE)
        // The existing tools keep their names and order.
        assertThat(on - listOf(ToolNames.GET_SYSTEM_HEALTH, ToolNames.GET_APP_DETAILS, ToolNames.GET_MODEL_PERFORMANCE)).isEqualTo(off)
    }

    @Test
    fun commonQuestionsGoStraightToTheTools() {
        fun health(text: String) = (parser.parse(text) as? ToolCommand.GetSystemHealth)?.topic
        assertThat(health("Why is my phone so hot?")).isEqualTo(HealthTopic.THERMAL)
        assertThat(health("my phone is overheating")).isEqualTo(HealthTopic.THERMAL)
        assertThat(health("what's the cpu temperature")).isEqualTo(HealthTopic.THERMAL)
        assertThat(health("What's draining my battery?")).isEqualTo(HealthTopic.BATTERY)
        assertThat(health("how can I improve battery life")).isEqualTo(HealthTopic.BATTERY)
        assertThat(health("my battery dies by lunchtime")).isEqualTo(HealthTopic.BATTERY)
        assertThat(health("how is my battery health")).isEqualTo(HealthTopic.BATTERY)
        assertThat(health("which apps use the most storage?")).isEqualTo(HealthTopic.STORAGE)
        assertThat(health("my storage is almost full")).isEqualTo(HealthTopic.STORAGE)
        assertThat(health("how much RAM is free")).isEqualTo(HealthTopic.MEMORY)
        assertThat(health("what's using my memory")).isEqualTo(HealthTopic.MEMORY)
        assertThat(health("how's my wifi signal")).isEqualTo(HealthTopic.NETWORK)
        assertThat(health("why is my internet so slow")).isEqualTo(HealthTopic.NETWORK)
        assertThat(health("cpu usage")).isEqualTo(HealthTopic.CPU)
        assertThat(health("is my phone good for gaming?")).isEqualTo(HealthTopic.CAPABILITIES)
        assertThat(health("can this phone run genshin")).isEqualTo(HealthTopic.CAPABILITIES)
        assertThat(health("run a health check")).isEqualTo(HealthTopic.OVERVIEW)
        assertThat(health("why is my phone so slow")).isEqualTo(HealthTopic.OVERVIEW)
        assertThat(health("what's wrong with my phone?")).isEqualTo(HealthTopic.OVERVIEW)
        assertThat(parser.parse("why is the AI so slow?")).isEqualTo(ToolCommand.GetModelPerformance)
        assertThat(parser.parse("why are your replies taking so long")).isEqualTo(ToolCommand.GetModelPerformance)
        assertThat(parser.parse("how fast is the model")).isEqualTo(ToolCommand.GetModelPerformance)
    }

    @Test
    fun appQuestionsReadTheApp() {
        fun app(text: String) = parser.parse(text) as? ToolCommand.GetAppDetails
        assertThat(app("Is Instagram allowed to use my camera?")).isEqualTo(ToolCommand.GetAppDetails("instagram", AppAspect.PERMISSIONS))
        assertThat(app("can whatsapp access my location")).isEqualTo(ToolCommand.GetAppDetails("whatsapp", AppAspect.PERMISSIONS))
        assertThat(app("does tiktok have access to my contacts?")).isEqualTo(ToolCommand.GetAppDetails("tiktok", AppAspect.PERMISSIONS))
        assertThat(app("what permissions does google maps have")).isEqualTo(ToolCommand.GetAppDetails("google maps", AppAspect.PERMISSIONS))
        assertThat(app("How much space does WhatsApp take up?")).isEqualTo(ToolCommand.GetAppDetails("whatsapp", AppAspect.DETAILS))
        assertThat(app("how big is the youtube app")).isEqualTo(ToolCommand.GetAppDetails("youtube", AppAspect.DETAILS))
        assertThat(app("what version of chrome do i have")).isEqualTo(ToolCommand.GetAppDetails("chrome", AppAspect.DETAILS))
        assertThat(app("when was spotify last updated?")).isEqualTo(ToolCommand.GetAppDetails("spotify", AppAspect.DETAILS))
        // Not about an app.
        assertThat(app("how big is the sun?")).isNull()
        assertThat(app("can you access my calendar")).isNull()
        assertThat(app("can I see my photos")).isNull()
        assertThat(app("what version of android do i have")).isNull()
        assertThat(app("is my phone allowed to use location")).isNull()
        // More ways to say the AI is slow, or that charging warms the phone.
        assertThat(parser.parse("Your answers take forever, what's up?")).isEqualTo(ToolCommand.GetModelPerformance)
        assertThat(parser.parse("you're so slow")).isEqualTo(ToolCommand.GetModelPerformance)
        assertThat((parser.parse("It gets really warm when I charge it, is that normal?") as? ToolCommand.GetSystemHealth)?.topic).isEqualTo(HealthTopic.THERMAL)
    }

    @Test
    fun otherQuestionsAndTasksAreLeftAlone() {
        listOf(
            "is it hot outside today?",
            "what's the temperature in Paris",
            "turn on wifi",
            "remind me to charge my phone at 9pm",
            "what is RAM?",
            "recommend some good games",
            "how do batteries work",
            "what's taking up my storage", // the largest-files quick command, as before
        ).forEach { assertThat(parser.parse(it)).isNotInstanceOf(ToolCommand.GetSystemHealth::class.java) }
        assertThat(parser.parse("turn on wifi")).isInstanceOf(ToolCommand.ToggleSetting::class.java)
        assertThat(parser.parse("what's taking up my storage")).isInstanceOf(ToolCommand.FindLargestFiles::class.java)
        // Without AI_CORE (the Play version) the questions keep their 1.11 behaviour.
        val before = QuickCommandParser(betterAnswers = true, memory = true)
        assertThat(before.parse("Why is my phone so hot?")).isNull()
        assertThat(before.parse("how much RAM is free")).isEqualTo(ToolCommand.GetDeviceInfo)
        assertThat(before.parse("why is the AI so slow?")).isNull()
    }

    @Test
    fun theRouterTakesTheToolsAndTheirLikelyMadeUpNames() {
        val router = ToolRouter()
        fun route(name: String, args: String = "{}") = router.route(RawToolCall(name, Json.parseToJsonElement(args).jsonObject))
        assertThat((route("get_system_health", """{"topic": "thermal"}""") as ToolRouting.Valid).command).isEqualTo(ToolCommand.GetSystemHealth(HealthTopic.THERMAL))
        assertThat((route("get_system_health", """{"topic": "ram"}""") as ToolRouting.Valid).command).isEqualTo(ToolCommand.GetSystemHealth(HealthTopic.MEMORY))
        assertThat((route("get_system_health") as ToolRouting.Valid).command).isEqualTo(ToolCommand.GetSystemHealth(HealthTopic.OVERVIEW))
        assertThat((route("get_thermal_status") as ToolRouting.Valid).command).isEqualTo(ToolCommand.GetSystemHealth(HealthTopic.THERMAL))
        assertThat((route("get_cpu_metrics") as ToolRouting.Valid).command).isEqualTo(ToolCommand.GetSystemHealth(HealthTopic.CPU))
        assertThat((route("get_app_details", """{"appName": "WhatsApp", "aspect": "permissions"}""") as ToolRouting.Valid).command)
            .isEqualTo(ToolCommand.GetAppDetails("WhatsApp", AppAspect.PERMISSIONS))
        assertThat((route("get_app_permissions", """{"appName": "Instagram"}""") as ToolRouting.Valid).command)
            .isEqualTo(ToolCommand.GetAppDetails("Instagram", AppAspect.PERMISSIONS))
        assertThat(route("get_app_details", "{}")).isInstanceOf(ToolRouting.Invalid::class.java)
        assertThat((route("get_model_performance") as ToolRouting.Valid).command).isEqualTo(ToolCommand.GetModelPerformance)
        listOf(ToolCommand.GetSystemHealth(HealthTopic.BATTERY), ToolCommand.GetAppDetails("Maps", AppAspect.DETAILS), ToolCommand.GetModelPerformance)
            .forEach { assertThat(it.isReadOnly).isTrue() }
    }

    @Test
    fun withoutAiCoreTheAgentRefusesTheTools() = runBlocking {
        val executor = RecordingExecutor()
        val agent = ChatAgent(
            llm = ScriptedLlm("<tool_call>\n{\"name\": \"get_system_health\", \"arguments\": {\"topic\": \"thermal\"}}\n</tool_call>", "Sorry, I can't check that here."),
            chatRepository = InMemoryChat(),
            actionExecutor = executor,
            settingsRepository = MutableSettings(),
            folderRepository = NoFolders(),
            scope = CoroutineScope(Dispatchers.Unconfined),
            features = AssistantFeatures(betterAnswers = true, memory = true, aiCore = false),
            memoryRepository = ListMemories(),
        )
        agent.send("my phone feels warm and sluggish lately, any idea?", InferenceMode.FAST_ACTION).join()
        assertThat(executor.commands).isEmpty()
    }

    // ============================================================ replay prompts (real model)

    private val sentAt = ZonedDateTime.of(2026, 11, 23, 10, 15, 0, 0, ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun message(id: Long, role: ChatRole, content: String, tools: List<ToolInvocation> = emptyList()) =
        ChatMessage(id, "default", role, content, null, tools, MessageStatus.COMPLETE, InferenceMode.FAST_ACTION, null, sentAt)

    private fun aiCoreAgent() = ChatAgent(
        llm = ScriptedLlm(),
        chatRepository = InMemoryChat(),
        actionExecutor = RecordingExecutor(),
        settingsRepository = MutableSettings(),
        folderRepository = NoFolders(),
        scope = CoroutineScope(Dispatchers.Unconfined),
        features = AssistantFeatures(betterAnswers = true, memory = true, aiCore = true),
        memoryRepository = ListMemories(),
    )

    private fun export(name: String, prompt: String) {
        val dir = File("build/prompt-fixtures").apply { mkdirs() }
        File(dir, "$name.txt").writeText(prompt)
    }

    /** Questions the quick commands don't catch: does the model pick the right tool (or none)? */
    @Test
    fun exportsToolChoicePrompts() {
        val agent = aiCoreAgent()
        mapOf(
            "pick_app_perms" to "Is Instagram allowed to use my camera?",
            "pick_app_size" to "How much space does WhatsApp take up?",
            "pick_lag" to "Everything feels laggy lately, can you check what's going on?",
            "pick_slow_ai" to "Your answers take forever, what's up?",
            "pick_warm_charging" to "It gets really warm when I charge it, is that normal?",
            "pick_general_wifi" to "What's the difference between Wi-Fi 5 and Wi-Fi 6?",
            "pick_general_battery" to "Is it bad to leave a phone charging overnight?",
            "pick_alarm" to "wake me up at 6:30 tomorrow",
            "pick_launch" to "can you open spotify for me",
            "pick_todo" to "I need to pick up the dry cleaning tomorrow at 5pm, put it on my errands list as high priority",
        ).forEach { (name, text) -> export("trouble_$name", agent.buildPrompt(listOf(message(1, ChatRole.USER, text)), InferenceMode.FAST_ACTION)) }
    }

    /** The answer once the tool's reading is in: is it grounded in the reading? */
    @Test
    fun exportsGroundedAnswerPrompts() {
        val agent = aiCoreAgent()
        val router = ToolRouter()
        fun followUp(name: String, question: String, command: ToolCommand, data: JsonObject) {
            val call = ToolInvocation("t1", command.toolName, router.canonicalArguments(command), ToolStatus.SUCCEEDED, resultData = data)
            val prompt = agent.buildPrompt(listOf(message(1, ChatRole.USER, question), message(2, ChatRole.ASSISTANT, "", listOf(call))), InferenceMode.FAST_ACTION)
            assertThat(prompt).contains("<tool_response>\n{")
            export("answer_$name", prompt)
        }
        val base = HealthInputs(SystemFixture.dashboardDetails, SystemFixture.dashboardLive)
        val hot = base.copy(live = SystemFixture.hotLive)
        followUp("hot", "Why is my phone so hot?", ToolCommand.GetSystemHealth(HealthTopic.THERMAL), HealthReport.build(HealthTopic.THERMAL, hot).data)

        val now = System.currentTimeMillis()
        val unplugged = SystemFixture.dashboardLive.copy(battery = SystemFixture.live.battery?.copy(state = "Discharging", plugged = null, levelPercent = 38))
        val draining = base.copy(
            live = unplugged,
            batterySamples = (0..12).map { i -> BatterySample(now - (12 - i) * 10 * 60_000L, 62 - i * 2, false, null, 31f, 4000, null, 0) },
            batteryHistoryOn = true,
            screenTimeToday = listOf("YouTube" to 7_200_000L, "Instagram" to 3_000_000L, "Chrome" to 1_200_000L),
        )
        followUp("battery", "What's draining my battery?", ToolCommand.GetSystemHealth(HealthTopic.BATTERY), HealthReport.build(HealthTopic.BATTERY, draining).data)
        followUp("ram", "How much RAM is free?", ToolCommand.GetSystemHealth(HealthTopic.MEMORY), HealthReport.build(HealthTopic.MEMORY, base.copy(aiModelBytes = 1_300_000_000)).data)
        followUp("gaming", "Is my phone good for gaming?", ToolCommand.GetSystemHealth(HealthTopic.CAPABILITIES), HealthReport.build(HealthTopic.CAPABILITIES, base).data)
        followUp("storage", "Which apps use the most storage?", ToolCommand.GetSystemHealth(HealthTopic.STORAGE), HealthReport.build(HealthTopic.STORAGE, base.copy(largestApps = listOf("Genshin Impact" to 32_000_000_000L, "WhatsApp" to 4_100_000_000L, "Spotify" to 2_300_000_000L))).data)
        followUp("health", "Run a health check", ToolCommand.GetSystemHealth(HealthTopic.OVERVIEW), HealthReport.build(HealthTopic.OVERVIEW, base).data)
        followUp("wifi", "How's my wifi signal?", ToolCommand.GetSystemHealth(HealthTopic.NETWORK), HealthReport.build(HealthTopic.NETWORK, base).data)

        val stats = GenerationStats(StopReason.END_OF_TURN, 2200, 2100, 62, 2_000, 20_000)
        val perf = ModelPerformanceReport.build(
            ModelPerformanceInputs("Qwen3 1.7B · Q4_K_M", 1_100_000_000, "good", 4096, false, true, "CPU", InferenceSnapshot(InferencePhase.IDLE, last = stats, lastFirstTokenMillis = 2_300), emptyList(), 2, true),
        ).second
        followUp("slow_ai", "Why is the AI so slow?", ToolCommand.GetModelPerformance, perf)

        val whatsapp = AppDetails(
            "com.whatsapp", "WhatsApp", "2.26.21.7", 262107, 21, 35, 35, 1_700_000_000_000, 1_795_000_000_000, false, false, true, false, 4,
            "com.android.vending", "com.whatsapp.Main",
            listOf(
                AppPermission("android.permission.CAMERA", PermissionKind.RUNTIME, true),
                AppPermission("android.permission.RECORD_AUDIO", PermissionKind.RUNTIME, true),
                AppPermission("android.permission.READ_CONTACTS", PermissionKind.RUNTIME, true),
                AppPermission("android.permission.ACCESS_FINE_LOCATION", PermissionKind.RUNTIME, false),
                AppPermission("android.permission.POST_NOTIFICATIONS", PermissionKind.RUNTIME, true),
            ),
            null, AppSizes(180_000_000, 2_400_000_000, 300_000_000), true, emptyList(), 2,
        )
        val perms = ToolCommand.GetAppDetails("WhatsApp", AppAspect.PERMISSIONS)
        followUp("app_perms", "What permissions does WhatsApp have?", perms, AppToolReport.build(whatsapp, AppAspect.PERMISSIONS, null).data)
        val size = ToolCommand.GetAppDetails("WhatsApp", AppAspect.DETAILS)
        followUp("app_size", "How much space does WhatsApp take up?", size, AppToolReport.build(whatsapp, AppAspect.DETAILS, now - 3_600_000).data)
    }
}
