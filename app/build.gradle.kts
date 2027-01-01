import com.android.build.api.artifact.SingleArtifact
import java.util.Properties
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// ---------------------------------------------------------------------------------------------
// Local, non-committed configuration (local.properties / -P flags / environment variables).
// ---------------------------------------------------------------------------------------------
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use(::load)
}

fun config(key: String, env: String = key.uppercase().replace('.', '_')): String? =
    (findProperty(key) as String?)?.takeIf { it.isNotBlank() }
        ?: localProperties.getProperty(key)?.takeIf { it.isNotBlank() }
        ?: System.getenv(env)?.takeIf { it.isNotBlank() }

// Optional path to a llama.cpp checkout. When unset, CMake uses the git submodule at
// app/src/main/cpp/llama.cpp and, failing that, downloads the pinned release tag.
val llamaCppDir = config("llama.cpp.dir")

// Optional GPU offload (arm64): the ggml Vulkan backend. On by default; `ggml.vulkan=false` builds a
// CPU-only library. Header checkouts can be supplied for offline builds, otherwise CMake fetches the
// pinned Vulkan-Headers / SPIRV-Headers tags.
val ggmlVulkan = config("ggml.vulkan")?.toBooleanStrictOrNull() ?: true

// Google Play build (see docs/PLAY_RELEASE.md). The Play app has its own, permanent application ID;
// the contact address appears in the privacy policy and receives AI-reply reports when no report
// form is configured; the report form is a Google Form "pre-filled link" (fully in-app reports).
val playApplicationId = config("play.application.id") ?: "io.github.mandarpramodphadke.aura"
val supportEmail = config("support.email") ?: "mandarphadke1434@gmail.com"
val reportFormUrl = config("report.form.url").orEmpty()

fun buildConfigString(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

val vulkanHeadersDir = config("vulkan.headers.dir")
val spirvHeadersDir = config("spirv.headers.dir")

android {
    namespace = "com.ailauncher"
    // Compose 1.13 requires compiling against the Android 17 QPR (API 37.1). targetSdk stays at 36,
    // so runtime behaviour is unchanged.
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }
    ndkVersion = libs.versions.ndk.get()

    defaultConfig {
        applicationId = "com.ailauncher"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 41
        versionName = "1.38.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true

        buildConfigField("String", "SUPPORT_EMAIL", buildConfigString(supportEmail))
        buildConfigField("String", "REPORT_FORM_URL", buildConfigString(reportFormUrl))

        ndk {
            // arm64-v8a: real devices. x86_64: emulators (slow, but functional).
            abiFilters += listOf("arm64-v8a", "x86_64")
        }

        externalNativeBuild {
            cmake {
                // llama.cpp is unusably slow at -O0, so native code is always built optimised,
                // even for the debug variant. Kotlin/Java debugging is unaffected.
                arguments += "-DCMAKE_BUILD_TYPE=Release"
                arguments += "-DANDROID_STL=c++_shared"
                llamaCppDir?.let { arguments += "-DLLAMA_CPP_DIR=${file(it).absolutePath}" }
                arguments += "-DAILAUNCHER_VULKAN=${if (ggmlVulkan) "ON" else "OFF"}"
                vulkanHeadersDir?.let { arguments += "-DVULKAN_HEADERS_DIR=${file(it).absolutePath}" }
                spirvHeadersDir?.let { arguments += "-DSPIRV_HEADERS_DIR=${file(it).absolutePath}" }
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = libs.versions.cmake.get()
        }
    }

    // full: installed directly from an APK, every feature. play: Google Play policy-safe build with
    // its own application ID and no broad storage permissions (file tools search folders the user
    // picks). Neither has an account or cloud backup (removed in 1.9). Shared code checks the
    // BuildConfig flags below.
    //
    // New features are tried in the full app first (CLAUDE.md): each has a flag that is true in
    // full and false in play until it has been tested on a phone and checked against Play policy.
    // 1.4: TODO_WIDGETS (launcher-drawn to-do widgets), HOME_DRAG_AND_DROP (drag apps to move them
    // or make folders), SMART_FOLDERS (folders that fill themselves).
    // 1.5: SYSTEM_INFO (the System info page after the AI chat).
    // 1.6: CHAT_PANELS (chat and System info slide in as panels that follow the finger),
    // CHAT_CUSTOMIZATION (compact think button, chat background, assistant behaviour),
    // MORE_CALENDARS (choose device calendars, subscribe to calendar links, import .ics files).
    // 1.6.1: BETTER_ANSWERS (a system prompt that answers general questions, and get_device_info).
    // 1.7: ICON_CUSTOMIZATION (icon packs, shapes, size, home labels), CLOCK_STYLES (clock faces,
    // fonts, battery by the date), BLUR_EFFECTS (blur behind the drawer and sheets, wallpaper
    // parallax), MEDIA_CONTROLS (what's playing on the home screen) and INSTANT_SEARCH (contacts,
    // settings, to-dos, files, sums and unit conversions in the command bar).
    // 1.8: ASSISTANT_MEMORY (things the user asks the assistant to remember), SPOKEN_REPLIES (replies
    // read aloud with the phone's text-to-speech), CUSTOM_GESTURES (choose what swipe down, double-tap
    // and a two-finger swipe do), DOCK_AND_GRID (dock looks, command bar in the dock, home rows,
    // app name size and font).
    // 1.9: NOTIFICATION_CONTROLS (how long the notification digest keeps notifications, pausing it,
    // and apps it leaves out).
    // 1.10: SYSTEM_DASHBOARD (the System info page as a device dashboard: per-module pages, live
    // graphs, battery and temperature history, storage analyser, sensor lab, diagnostic reports).
    // 1.11: DEVELOPER_MODE (Android Lab: System Explorer, App Inspector, Log Center, Android
    // Environment).
    // 1.12: AI_CORE (contextual memory, device troubleshooting tools, sturdier tool execution,
    // Model Lab with benchmarks and profiles, Inference Monitor).
    // 1.13: SMART_ROUTINES (triggers and actions run on the phone, with history) and
    // UNIVERSAL_SEARCH (search across apps, contacts, to-dos, planner, reminders, files, chats,
    // memories, settings and the notification digest; contextual suggestions).
    // 1.14: USER_PROFILE (export and import a user profile as JSON, XML or Markdown, encrypted
    // or not, by category, with preview, merge or replace, recovery snapshots; Privacy & data).
    // 1.15: TECH_UI (technical themes, home layouts and parts, dashboard widgets, quick controls,
    // Feature Hub, onboarding in steps, reduce motion).
    // 1.16: DAILY_ROUTINE (weekday and weekend day schedules independent of any calendar, ticked
    // off each day, with a contribution grid, streaks, a home widget and optional step reminders).
    // 1.17: WIDGET_STYLES (launcher widgets: rounded, slightly rounded or square; theme, glass,
    // any colour or no background) and the daily routine widget drawn as a timeline.
    // 1.18: THEME_STUDIO (design tokens, signature themes, live theme editor).
    // 1.19: DRAWER_STYLES (app drawer styles: list, grid, categories, compact; home layouts).
    // 1.20: WIDGET_KIT (Clock, Battery, Ask AI and Up next widgets; Minimal to Expanded densities
    // that adapt to the widget's size; the full widget editor with previews at several sizes).
    // 1.21: DAILY_ASSISTANT ("what should I do next?" and "prepare work mode" from the user's own
    // day; timeline, work-mode and device cards in the chat; copy, regenerate and suggestions).
    // 1.22: SETTINGS_SECTIONS (settings in 14 sections with search), MOTION_SYSTEM (the motion
    // levels applied to screen, drawer, panel, folder and card transitions) and DASHBOARD_INSIGHTS
    // (status labels, trends and expandable details on the dashboard; the AI performance page).
    // 1.23: READABLE_TEXT (crisp shadows instead of glows on wallpaper text, no neon clock glow,
    // a stricter automatic text colour; the empty-page tip on a backing, with a close button).
    // 1.24: AI_ACTIONS (launcher actions in chat: find an app, favourites, folders, looks and
    // Android settings screens; several steps in one request; "it" for the app just mentioned).
    // 1.25: THEME_PRESETS_2 (seven new presets, named accent swatches, gradient strength, high
    // contrast, bold type) and TEXTURES (eleven textures over the wallpaper and behind screens).
    // 1.26: COMMAND_CENTER (one panel with the command bar, favourite and recent apps, clock,
    // battery and shortcuts) and MOTION_ENGINE (Enhanced motion, speed, app launch styles, folders
    // from the icon, the Depth drawer, lighter effects in battery saver).
    // 1.27: CLOCK_STUDIO (ten more clock faces, flip clock, seconds, second time zone, size,
    // alignment, accent, card, texture and shadow), BATTERY_STUDIO (ring, bar, percentage,
    // vertical, compact and dashboard battery styles, thresholds, charging pulse) and
    // WIDGET_LIBRARY (Date, Apps, Quick actions and Search widgets).
    // 1.28: WALLPAPER_STUDIO (pick a picture, position and adjust it, add lock-screen text, preview
    // the home and lock screens, set it on either or both with WallpaperManager, restore the earlier one).
    // 1.29: PERSONALIZATION_STUDIO (one hub for appearance, layout and gestures, motion, clocks and
    // battery, AI behaviour and backup, with a change history to undo, per-section reset and saved looks).
    // 1.30: LOW_POWER_VISUALS (off, with battery saver or always: Reduced motion and no haptics, blur,
    // wallpaper motion, gradients, textures, pulsing or ticking seconds).
    // 1.31's PHONE_SPACES (opening the phone maker's own private space) is removed in 1.32: it
    // couldn't open vivo's Private space on the owner's phone.
    // 1.32: PRIVATE_FILES (photos, videos and documents moved or copied into Private Space,
    // encrypted with a key from the phone's key store, viewed inside the launcher) and APP_CLONES
    // (second copies of apps in a work profile that AI Launcher makes and owns, the "clone space").
    // 1.33: WORK_APPS (a Personal / Work switch in the app drawer for a work profile, such as one
    // from Company Portal: work apps with their badge, search, and the work apps on/off switch).
    // The first feature to graduate: on in both versions after the owner's phone test (1.33.0).
    // 1.34: ROUTINE_ASSISTANT (the assistant reads and changes the Daily routine: "add gym at 7 am
    // to my weekday routine", "move lunch to 1:30", "mark gym done"; needs DAILY_ROUTINE).
    // 1.35: DETAILED_CATEGORIES (the owner's list of 91 app categories for the drawer, sorted by a
    // table of well-known apps, keyword rules and the model; Android's "productivity" is only a guess).
    // ROUTINE_ASSISTANT also gains "organize my routine".
    // 1.36: CHAT_CONTEXT (follow-up questions: the last five questions and answers always reach the
    // model, older ones folded into one line each; the system prompt counted by the model's own
    // tokenizer). ROUTINE_ASSISTANT also reads "what about weekends?" after a routine request.
    // 1.37: CUSTOM_MODELS (a picked .gguf is checked before it is copied: what it is, RAM fit,
    // chat format; imported Llama 3, Gemma, Phi, DeepSeek and ChatML models get their own format).
    // 1.38: ROUTINE_HOLIDAYS (holidays in the Daily routine: on those days no schedule applies, so
    // nothing to tick off, no reminders and no broken streak; "tomorrow is a holiday" in chat).
    flavorDimensions += "distribution"
    productFlavors {
        create("full") {
            dimension = "distribution"
            buildConfigField("boolean", "PLAY_BUILD", "false")
            buildConfigField("boolean", "BROAD_FILE_ACCESS", "true")
            buildConfigField("boolean", "TODO_WIDGETS", "true")
            buildConfigField("boolean", "HOME_DRAG_AND_DROP", "true")
            buildConfigField("boolean", "SMART_FOLDERS", "true")
            buildConfigField("boolean", "SYSTEM_INFO", "true")
            buildConfigField("boolean", "CHAT_PANELS", "true")
            buildConfigField("boolean", "CHAT_CUSTOMIZATION", "true")
            buildConfigField("boolean", "MORE_CALENDARS", "true")
            buildConfigField("boolean", "BETTER_ANSWERS", "true")
            buildConfigField("boolean", "ICON_CUSTOMIZATION", "true")
            buildConfigField("boolean", "CLOCK_STYLES", "true")
            buildConfigField("boolean", "BLUR_EFFECTS", "true")
            buildConfigField("boolean", "MEDIA_CONTROLS", "true")
            buildConfigField("boolean", "INSTANT_SEARCH", "true")
            buildConfigField("boolean", "ASSISTANT_MEMORY", "true")
            buildConfigField("boolean", "SPOKEN_REPLIES", "true")
            buildConfigField("boolean", "CUSTOM_GESTURES", "true")
            buildConfigField("boolean", "DOCK_AND_GRID", "true")
            buildConfigField("boolean", "NOTIFICATION_CONTROLS", "true")
            buildConfigField("boolean", "SYSTEM_DASHBOARD", "true")
            buildConfigField("boolean", "DEVELOPER_MODE", "true")
            buildConfigField("boolean", "AI_CORE", "true")
            buildConfigField("boolean", "SMART_ROUTINES", "true")
            buildConfigField("boolean", "UNIVERSAL_SEARCH", "true")
            buildConfigField("boolean", "USER_PROFILE", "true")
            buildConfigField("boolean", "TECH_UI", "true")
            buildConfigField("boolean", "DAILY_ROUTINE", "true")
            buildConfigField("boolean", "WIDGET_STYLES", "true")
            buildConfigField("boolean", "THEME_STUDIO", "true")
            buildConfigField("boolean", "DRAWER_STYLES", "true")
            buildConfigField("boolean", "WIDGET_KIT", "true")
            buildConfigField("boolean", "DAILY_ASSISTANT", "true")
            buildConfigField("boolean", "SETTINGS_SECTIONS", "true")
            buildConfigField("boolean", "MOTION_SYSTEM", "true")
            buildConfigField("boolean", "DASHBOARD_INSIGHTS", "true")
            buildConfigField("boolean", "READABLE_TEXT", "true")
            buildConfigField("boolean", "AI_ACTIONS", "true")
            buildConfigField("boolean", "THEME_PRESETS_2", "true")
            buildConfigField("boolean", "TEXTURES", "true")
            buildConfigField("boolean", "COMMAND_CENTER", "true")
            buildConfigField("boolean", "MOTION_ENGINE", "true")
            buildConfigField("boolean", "CLOCK_STUDIO", "true")
            buildConfigField("boolean", "BATTERY_STUDIO", "true")
            buildConfigField("boolean", "WIDGET_LIBRARY", "true")
            buildConfigField("boolean", "WALLPAPER_STUDIO", "true")
            buildConfigField("boolean", "PERSONALIZATION_STUDIO", "true")
            buildConfigField("boolean", "LOW_POWER_VISUALS", "true")
            buildConfigField("boolean", "PRIVATE_FILES", "true")
            buildConfigField("boolean", "APP_CLONES", "true")
            buildConfigField("boolean", "WORK_APPS", "true")
            buildConfigField("boolean", "ROUTINE_ASSISTANT", "true")
            buildConfigField("boolean", "DETAILED_CATEGORIES", "true")
            buildConfigField("boolean", "CHAT_CONTEXT", "true")
            buildConfigField("boolean", "CUSTOM_MODELS", "true")
            buildConfigField("boolean", "ROUTINE_HOLIDAYS", "true")
        }
        create("play") {
            dimension = "distribution"
            applicationId = playApplicationId
            buildConfigField("boolean", "PLAY_BUILD", "true")
            buildConfigField("boolean", "BROAD_FILE_ACCESS", "false")
            // Not yet released on Google Play (see the comment above).
            buildConfigField("boolean", "TODO_WIDGETS", "false")
            buildConfigField("boolean", "HOME_DRAG_AND_DROP", "false")
            buildConfigField("boolean", "SMART_FOLDERS", "false")
            buildConfigField("boolean", "SYSTEM_INFO", "false")
            buildConfigField("boolean", "CHAT_PANELS", "false")
            buildConfigField("boolean", "CHAT_CUSTOMIZATION", "false")
            buildConfigField("boolean", "MORE_CALENDARS", "false")
            buildConfigField("boolean", "BETTER_ANSWERS", "false")
            buildConfigField("boolean", "ICON_CUSTOMIZATION", "false")
            buildConfigField("boolean", "CLOCK_STYLES", "false")
            buildConfigField("boolean", "BLUR_EFFECTS", "false")
            buildConfigField("boolean", "MEDIA_CONTROLS", "false")
            buildConfigField("boolean", "INSTANT_SEARCH", "false")
            buildConfigField("boolean", "ASSISTANT_MEMORY", "false")
            buildConfigField("boolean", "SPOKEN_REPLIES", "false")
            buildConfigField("boolean", "CUSTOM_GESTURES", "false")
            buildConfigField("boolean", "DOCK_AND_GRID", "false")
            buildConfigField("boolean", "NOTIFICATION_CONTROLS", "false")
            buildConfigField("boolean", "SYSTEM_DASHBOARD", "false")
            buildConfigField("boolean", "DEVELOPER_MODE", "false")
            buildConfigField("boolean", "AI_CORE", "false")
            buildConfigField("boolean", "SMART_ROUTINES", "false")
            buildConfigField("boolean", "UNIVERSAL_SEARCH", "false")
            buildConfigField("boolean", "USER_PROFILE", "false")
            buildConfigField("boolean", "TECH_UI", "false")
            buildConfigField("boolean", "DAILY_ROUTINE", "false")
            buildConfigField("boolean", "WIDGET_STYLES", "false")
            buildConfigField("boolean", "THEME_STUDIO", "false")
            buildConfigField("boolean", "DRAWER_STYLES", "false")
            buildConfigField("boolean", "WIDGET_KIT", "false")
            buildConfigField("boolean", "DAILY_ASSISTANT", "false")
            buildConfigField("boolean", "SETTINGS_SECTIONS", "false")
            buildConfigField("boolean", "MOTION_SYSTEM", "false")
            buildConfigField("boolean", "DASHBOARD_INSIGHTS", "false")
            buildConfigField("boolean", "READABLE_TEXT", "false")
            buildConfigField("boolean", "AI_ACTIONS", "false")
            buildConfigField("boolean", "THEME_PRESETS_2", "false")
            buildConfigField("boolean", "TEXTURES", "false")
            buildConfigField("boolean", "COMMAND_CENTER", "false")
            buildConfigField("boolean", "MOTION_ENGINE", "false")
            buildConfigField("boolean", "CLOCK_STUDIO", "false")
            buildConfigField("boolean", "BATTERY_STUDIO", "false")
            buildConfigField("boolean", "WIDGET_LIBRARY", "false")
            buildConfigField("boolean", "WALLPAPER_STUDIO", "false")
            buildConfigField("boolean", "PERSONALIZATION_STUDIO", "false")
            buildConfigField("boolean", "LOW_POWER_VISUALS", "false")
            buildConfigField("boolean", "PRIVATE_FILES", "false")
            buildConfigField("boolean", "APP_CLONES", "false")
            // Graduated in 1.33.0: tested on the owner's phone, and Play's policy check passed.
            buildConfigField("boolean", "WORK_APPS", "true")
            buildConfigField("boolean", "ROUTINE_ASSISTANT", "false")
            buildConfigField("boolean", "DETAILED_CATEGORIES", "false")
            buildConfigField("boolean", "CHAT_CONTEXT", "false")
            buildConfigField("boolean", "CUSTOM_MODELS", "false")
            buildConfigField("boolean", "ROUTINE_HOLIDAYS", "false")
        }
    }

    signingConfigs {
        create("release") {
            val storePath = config("release.store.file")
            if (storePath != null) {
                storeFile = file(storePath)
                storePassword = config("release.store.password")
                keyAlias = config("release.key.alias")
                keyPassword = config("release.key.password")
            }
        }
    }

    buildTypes {
        debug {
            // No applicationIdSuffix: a debug build replaces the installed app and keeps its data.
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfigs.getByName("release").takeIf { it.storeFile != null }?.let {
                signingConfig = it
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            // ggml discovers its CPU backend variants (armv8.0 … armv9.2) at runtime by scanning
            // ApplicationInfo.nativeLibraryDir and dlopen()-ing the best match for the SoC, so the
            // shared libraries must be extracted to disk on install.
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        // Robolectric screenshot tests render Compose with the app's real resources.
        unitTests.isIncludeAndroidResources = true
    }
}

// Phase 7 (1.22): `-PcomposeReports=true` writes the Compose compiler's stability and skippability
// reports to build/compose-reports and build/compose-metrics. Off by default; see
// docs/OVERHAUL_PROGRESS.md for the last summary.
if (providers.gradleProperty("composeReports").orNull == "true") {
    composeCompiler {
        reportsDestination.set(layout.buildDirectory.dir("compose-reports"))
        metricsDestination.set(layout.buildDirectory.dir("compose-metrics"))
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.foundation.ExperimentalFoundationApi",
            "androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "kotlinx.coroutines.ExperimentalCoroutinesApi",
            "kotlinx.serialization.ExperimentalSerializationApi",
        )
    }
}

// Opt-in JNI integration test (LlamaNativeHostTest): pass a host build of the bridge and a GGUF.
// Opt-in GgufReaderTest on real files: a folder of GGUF files, or of their first megabytes.
tasks.withType<Test>().configureEach {
    providers.gradleProperty("ailauncher.test.model").orNull?.let { systemProperty("ailauncher.test.model", it) }
    providers.gradleProperty("ailauncher.test.nativeDir").orNull?.let { systemProperty("java.library.path", it) }
    providers.gradleProperty("ailauncher.test.ggufDir").orNull?.let { systemProperty("ailauncher.test.ggufDir", it) }
}

// ---------------------------------------------------------------------------------------------
// Privacy guard (1.9): fail every release build if a library that tracks users, shows ads or
// uploads crash reports reaches its runtime classpath, directly or through another library.
// Google Play services and Firebase were removed in 1.9 and must not come back.
// ---------------------------------------------------------------------------------------------
abstract class VerifyNoTrackingTask : DefaultTask() {
    /** group:name of every external module on the variant's runtime classpath. */
    @get:Input
    abstract val modules: ListProperty<String>

    @get:Input
    abstract val bannedPrefixes: ListProperty<String>

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val banned = bannedPrefixes.get()
        val found = modules.get().filter { module -> banned.any { module.startsWith(it) } }.sorted()
        check(found.isEmpty()) {
            "Tracking, advertising, crash-reporting or Google Play services libraries are not allowed in AI Launcher " +
                "(privacy, see CLAUDE.md):\n" + found.joinToString("\n")
        }
        report.get().asFile.writeText("No tracking libraries among ${modules.get().size} modules.\n")
    }
}

/** Every external module reachable from [root]. */
fun externalModules(root: ResolvedComponentResult): List<String> {
    val seen = HashSet<Any>()
    val modules = sortedSetOf<String>()
    val queue = ArrayDeque(listOf(root))
    while (queue.isNotEmpty()) {
        val component = queue.removeFirst()
        if (!seen.add(component.id)) continue
        (component.id as? ModuleComponentIdentifier)?.let { modules += "${it.group}:${it.module}" }
        component.dependencies.filterIsInstance<ResolvedDependencyResult>().forEach { queue += it.selected }
    }
    return modules.toList()
}

val trackingLibraries = listOf(
    "com.google.firebase:", "com.google.android.gms:", "com.google.android.ump:", "com.google.ads", "com.crashlytics",
    "io.fabric", "io.sentry", "com.bugsnag", "com.instabug", "io.embrace", "com.microsoft.appcenter", "com.newrelic",
    "com.datadoghq", "com.mixpanel", "com.amplitude", "com.segment", "com.posthog", "io.heap", "com.flurry", "com.appsflyer",
    "com.adjust", "io.branch", "com.facebook", "com.onesignal", "com.braze", "com.clevertap", "com.moengage", "com.yandex",
    "com.applovin", "com.unity3d.ads", "com.ironsource", "com.huawei.hms", "com.smartlook", "com.uxcam",
)

// ---------------------------------------------------------------------------------------------
// Google Play guard: fail the Play build if a permission Google Play restricts for this kind of
// app reaches its merged manifest (for example through a library update).
// ---------------------------------------------------------------------------------------------
abstract class VerifyPlayManifestTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:Input
    abstract val restrictedPermissions: ListProperty<String>

    /** Intent actions that would make the app a work-profile owner (Play's device-policy rules). */
    @get:Input
    abstract val restrictedActions: ListProperty<String>

    /** Where AI-reply reports go: "form" (in-app), "email" (email draft) or "none". */
    @get:Input
    abstract val reportChannel: Property<String>

    @get:Input
    abstract val releaseBuild: Property<Boolean>

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val manifest = mergedManifest.get().asFile.readText()
        val found = restrictedPermissions.get().filter { manifest.contains("\"$it\"") }
        check(found.isEmpty()) { "The Google Play build must not declare: ${found.joinToString()}" }
        val actions = restrictedActions.get().filter { manifest.contains("\"$it\"") }
        check(actions.isEmpty()) { "The Google Play build must not set up a work profile (APP_CLONES is full-only): ${actions.joinToString()}" }
        // Google Play's AI-generated content policy: users must be able to report AI replies in-app.
        if (releaseBuild.get()) {
            check(reportChannel.get() != "none") {
                "Set report.form.url (a Google Form pre-filled link, see docs/PLAY_RELEASE.md) or support.email " +
                    "in local.properties: Google Play requires in-app reporting of AI replies."
            }
            if (reportChannel.get() == "email") {
                logger.warn("Play build: AI-reply reports open an email draft. Set report.form.url to send them in-app (recommended).")
            }
        }
        report.get().asFile.writeText("No restricted permissions or work-profile setup. AI-reply reports: ${reportChannel.get()}.\n")
    }
}

// The privacy policy has one source, docs/privacy-policy.md: GitHub Pages publishes it for the
// Play listing and every build shows the same text in Settings ▸ Privacy policy.
abstract class CopyLegalDocsTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val privacyPolicy: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val legal = outputDir.get().asFile.resolve("legal").apply { mkdirs() }
        privacyPolicy.get().asFile.copyTo(legal.resolve("privacy-policy.md"), overwrite = true)
    }
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        val suffix = variant.name.replaceFirstChar { it.uppercase() }
        val verify = tasks.register<VerifyNoTrackingTask>("verify${suffix}NoTracking") {
            modules.set(variant.runtimeConfiguration.incoming.resolutionResult.rootComponent.map(::externalModules))
            bannedPrefixes.set(trackingLibraries)
            report.set(layout.buildDirectory.file("outputs/privacy/${variant.name}-no-tracking.txt"))
        }
        tasks.matching { it.name == "assemble$suffix" || it.name == "bundle$suffix" }.configureEach { dependsOn(verify) }
    }
    onVariants { variant ->
        val suffix = variant.name.replaceFirstChar { it.uppercase() }
        val copyLegal = tasks.register<CopyLegalDocsTask>("copy${suffix}LegalDocs") {
            privacyPolicy.set(rootProject.layout.projectDirectory.file("docs/privacy-policy.md"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(copyLegal, CopyLegalDocsTask::outputDir)
    }
    onVariants(selector().withFlavor("distribution" to "play")) { variant ->
        val suffix = variant.name.replaceFirstChar { it.uppercase() }
        val verify = tasks.register<VerifyPlayManifestTask>("verify${suffix}PlayPolicy") {
            mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
            restrictedPermissions.set(
                listOf(
                    "android.permission.MANAGE_EXTERNAL_STORAGE",
                    "android.permission.READ_MEDIA_IMAGES",
                    "android.permission.READ_MEDIA_VIDEO",
                    "android.permission.READ_MEDIA_VISUAL_USER_SELECTED",
                    "android.permission.READ_EXTERNAL_STORAGE",
                    "android.permission.WRITE_EXTERNAL_STORAGE",
                    "android.permission.QUERY_ALL_PACKAGES",
                    "android.permission.REQUEST_INSTALL_PACKAGES",
                    "android.permission.READ_SMS",
                    "android.permission.SEND_SMS",
                    "android.permission.READ_CALL_LOG",
                    "android.permission.ACCESS_BACKGROUND_LOCATION",
                    "android.permission.USE_EXACT_ALARM",
                ),
            )
            restrictedActions.set(
                listOf(
                    "android.app.action.PROFILE_PROVISIONING_COMPLETE",
                    "android.app.action.PROVISIONING_SUCCESSFUL",
                    "android.app.action.ADMIN_POLICY_COMPLIANCE",
                    "android.app.action.GET_PROVISIONING_MODE",
                ),
            )
            reportChannel.set(
                when {
                    reportFormUrl.startsWith("https://docs.google.com/forms/") -> "form"
                    supportEmail.isNotBlank() -> "email"
                    else -> "none"
                },
            )
            releaseBuild.set(variant.buildType == "release")
            report.set(layout.buildDirectory.file("outputs/play-policy/${variant.name}.txt"))
        }
        tasks.matching { it.name == "assemble$suffix" || it.name == "bundle$suffix" }.configureEach { dependsOn(verify) }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

dependencies {
    // Core / lifecycle / navigation
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.navigation.compose)

    // Compose + Material 3
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.material.components)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Persistence & background work
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)

    // Dependency injection
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    ksp(libs.kotlin.metadata.jvm)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    // Google Sign-In (Credential Manager) + optional Firebase cloud backup

    // Kotlin, networking, images
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)

    // Tests
    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.junit)
    testImplementation(libs.androidx.room.testing)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
