package com.ailauncher.domain.ui

/*
 * TECH_UI (1.15): the Feature Hub's catalogue. Every feature of AI Launcher, where it lives and
 * which build flag turns it on (null = in every version). Which flags are on is the
 * presentation layer's business (BuildConfig); FeatureCatalogTest checks every flag named here
 * exists.
 */

enum class FeatureArea(val title: String) {
    HOME("Home screen and looks"),
    ASSISTANT("Assistant"),
    PRODUCTIVITY("Productivity"),
    AUTOMATION("Automation"),
    SYSTEM("System and developer"),
    PRIVACY("Privacy and data"),
}

/** Where a feature is opened or set up. */
enum class FeatureDestination {
    SETTINGS, CHAT, PLANNER, CALENDARS, SEARCH, ROUTINES, MODEL_LAB, SYSTEM_INFO, ANDROID_LAB, PROFILE, PRIVACY_DATA, QUICK_CONTROLS, HOME_LAYOUT, DAY_ROUTINE, THEME_STUDIO, DRAWER_STYLE, CLOCK_STUDIO, BATTERY_STUDIO, WALLPAPER_STUDIO, PERSONALIZATION_STUDIO,
}

data class Feature(
    val key: String,
    val area: FeatureArea,
    val title: String,
    val description: String,
    /** The BuildConfig flag that turns it on, or null when every version has it. */
    val flag: String?,
    val destination: FeatureDestination,
    /** What it needs from Android, in words ("Notification access"), or null. */
    val needs: String? = null,
)

object FeatureCatalog {
    val features: List<Feature> = listOf(
        // Home screen and looks
        Feature(
            "personalization_studio", FeatureArea.HOME, "Personalization Studio",
            "Appearance, layout and gestures, motion, clocks and battery, and AI behaviour in one place: see what is set, reset one part, undo any recent change, and save looks to switch between or export as JSON or Markdown.",
            "PERSONALIZATION_STUDIO", FeatureDestination.PERSONALIZATION_STUDIO,
        ),
        Feature("themes", FeatureArea.HOME, "Themes", "Twelve themes, from Material You to the technical Cyber Tech, System Monitor, AI Core, Terminal, Graphite and AMOLED Pro.", null, FeatureDestination.SETTINGS),
        Feature("home_layout", FeatureArea.HOME, "Home layout", "Standard, Dashboard and Minimal (and Productivity and Technical where this version has them), and which parts of the home screen are shown.", "TECH_UI", FeatureDestination.HOME_LAYOUT),
        Feature("quick_controls", FeatureArea.HOME, "Quick controls", "Flashlight, Do Not Disturb, internet, Bluetooth, volume, display and AI Launcher's own switches in one panel.", "TECH_UI", FeatureDestination.QUICK_CONTROLS),
        Feature("dashboard_widgets", FeatureArea.HOME, "Dashboard widgets", "System status, AI status and device health on the home screen (long-press the home screen ▸ Widgets).", "TECH_UI", FeatureDestination.HOME_LAYOUT),
        Feature("theme_studio", FeatureArea.HOME, "Theme editor", "Cyber Minimal, Liquid Glass, Studio and System Terminal; your own accents, background, cards, corners, type, motion and density, with a live preview.", "THEME_STUDIO", FeatureDestination.THEME_STUDIO),
        Feature("drawer_styles", FeatureArea.HOME, "Drawer styles", "Classic or compact grid, list, category cards, Smart or minimal text; columns, names, order, tabs and letter index, with a live preview of your own drawer.", "DRAWER_STYLES", FeatureDestination.DRAWER_STYLE),
        Feature("widget_kit", FeatureArea.HOME, "Widget kit", "Clock, battery, Ask AI and Up next widgets; every widget from one line to expanded as its size allows, with its own corners, background, border, accent, text size and what it shows (long-press a widget ▸ Edit).", "WIDGET_KIT", FeatureDestination.HOME_LAYOUT),
        Feature("todo_widgets", FeatureArea.HOME, "To-do widgets", "Your to-dos, today's plan and a quick-add bar on the home screen.", "TODO_WIDGETS", FeatureDestination.PLANNER),
        Feature("drag_and_drop", FeatureArea.HOME, "Drag and drop", "Move apps between pages and onto each other to make folders.", "HOME_DRAG_AND_DROP", FeatureDestination.SETTINGS),
        Feature("smart_folders", FeatureArea.HOME, "Smart folders", "Folders that fill themselves: new apps, most used, unused, a category.", "SMART_FOLDERS", FeatureDestination.SETTINGS),
        Feature("icons", FeatureArea.HOME, "Icon packs and shapes", "Icon packs, icon shapes and sizes, names under icons.", "ICON_CUSTOMIZATION", FeatureDestination.SETTINGS),
        Feature("clock", FeatureArea.HOME, "Clock styles", "Clock faces and fonts, battery next to the date.", "CLOCK_STYLES", FeatureDestination.SETTINGS),
        Feature(
            "clock_studio", FeatureArea.HOME, "Clock Studio",
            "Fifteen clock faces: digital, analog, a flip clock and creative ones; size, weight, position, colour, a card or glass behind it, seconds and a second time zone, previewed over your wallpaper. Long-press the clock to open it.",
            "CLOCK_STUDIO", FeatureDestination.CLOCK_STUDIO,
        ),
        Feature(
            "battery_studio", FeatureArea.HOME, "Battery Studio",
            "The Battery widget as a ring, bar, big percentage, upright battery, compact icon or dashboard, with your colours, low levels, thickness and a charging glow.",
            "BATTERY_STUDIO", FeatureDestination.BATTERY_STUDIO,
        ),
        Feature(
            "widget_library", FeatureArea.HOME, "Widget library",
            "Date, Apps (favourite, most used or recent), Quick actions and Search widgets, resizable and in your theme (long-press the home screen ▸ Widgets).",
            "WIDGET_LIBRARY", FeatureDestination.HOME_LAYOUT,
        ),
        Feature(
            "wallpaper_studio", FeatureArea.HOME, "Wallpaper Studio",
            "Pick a photo, move and zoom it, adjust brightness, colour, blur and texture, add words to the lock-screen picture, preview the home and lock screens, then set it on either or both. Restore puts your earlier wallpaper back.",
            "WALLPAPER_STUDIO", FeatureDestination.WALLPAPER_STUDIO,
        ),
        Feature("blur", FeatureArea.HOME, "Blur and parallax", "Blur behind the drawer and menus, wallpaper that moves with the pages.", "BLUR_EFFECTS", FeatureDestination.SETTINGS),
        Feature("dock", FeatureArea.HOME, "Dock and grid", "Dock looks, the command bar in the dock, rows, name size and font.", "DOCK_AND_GRID", FeatureDestination.SETTINGS),
        Feature("command_center", FeatureArea.HOME, "Command Center", "One floating panel: ask Aura or find an app, favourite and recent apps, the time and battery, and shortcuts to internet, Bluetooth, display, battery, sound, wallpaper, clock and theme. Open it from the home menu or a gesture.", "COMMAND_CENTER", FeatureDestination.SETTINGS),
        Feature("motion", FeatureArea.HOME, "Motion", "Enhanced motion, animation speed, how apps open (from the icon, zoom, fade, slide up, none), folders that open out of their icon, the Depth drawer, haptics, and lighter effects in battery saver.", "MOTION_ENGINE", FeatureDestination.SETTINGS),
        Feature("gestures", FeatureArea.HOME, "Gestures", "Choose what swipe down, double-tap and two-finger swipe do.", "CUSTOM_GESTURES", FeatureDestination.SETTINGS),
        Feature("media", FeatureArea.HOME, "Music controls", "What's playing, with play, pause and skip, on the home screen.", "MEDIA_CONTROLS", FeatureDestination.SETTINGS, needs = "Notification access"),
        // Assistant
        Feature("assistant", FeatureArea.ASSISTANT, "On-device assistant", "Qwen3 runs on this phone: alarms, reminders, apps, questions. Nothing you type leaves the phone.", null, FeatureDestination.CHAT),
        Feature("daily_assistant", FeatureArea.ASSISTANT, "Daily assistant", "Ask \"What should I do next?\" or \"Prepare work mode\": answers from your routine, calendar, planner and to-dos, worked out on the phone, with timeline, work-mode and phone health cards; copy or regenerate a reply.", "DAILY_ASSISTANT", FeatureDestination.CHAT, needs = "Calendar (optional)"),
        Feature("memory", FeatureArea.ASSISTANT, "Memory", "The assistant remembers what you ask it to, with categories, importance and expiry.", "ASSISTANT_MEMORY", FeatureDestination.SETTINGS),
        Feature("spoken", FeatureArea.ASSISTANT, "Spoken replies", "Replies read aloud, and a microphone in the chat.", "SPOKEN_REPLIES", FeatureDestination.SETTINGS),
        Feature("chat_look", FeatureArea.ASSISTANT, "Chat panels and backgrounds", "The chat and System info slide in with your finger; your own chat background.", "CHAT_CUSTOMIZATION", FeatureDestination.SETTINGS),
        Feature("model_lab", FeatureArea.ASSISTANT, "Model Lab", "Reply profiles, compatibility and file checks, CPU vs GPU benchmarks, the Inference Monitor.", "AI_CORE", FeatureDestination.MODEL_LAB),
        // Productivity
        Feature("planner", FeatureArea.PRODUCTIVITY, "To-dos and planner", "Lists, due dates and a day planner, with reminders.", null, FeatureDestination.PLANNER),
        Feature("day_routine", FeatureArea.PRODUCTIVITY, "Daily routine", "Your own day for weekdays and weekends — wake up, gym, work, study, bed — ticked off each day, with a contribution grid and streaks.", "DAILY_ROUTINE", FeatureDestination.DAY_ROUTINE),
        Feature("calendars", FeatureArea.PRODUCTIVITY, "Calendars", "Pick which calendars the assistant reads; subscribe by link or import an .ics file.", "MORE_CALENDARS", FeatureDestination.CALENDARS, needs = "Calendar access"),
        Feature("instant_search", FeatureArea.PRODUCTIVITY, "Instant answers", "Contacts, settings, to-dos, files, sums and conversions as you type.", "INSTANT_SEARCH", FeatureDestination.SETTINGS),
        Feature("universal_search", FeatureArea.PRODUCTIVITY, "Search everything", "One search over apps, contacts, to-dos, files, chats, memories and settings.", "UNIVERSAL_SEARCH", FeatureDestination.SEARCH),
        Feature("digest", FeatureArea.PRODUCTIVITY, "Notification digest", "Notifications kept on the phone for a while, for badges, smart pills and the assistant.", "NOTIFICATION_CONTROLS", FeatureDestination.SETTINGS, needs = "Notification access"),
        // Automation
        Feature("routines", FeatureArea.AUTOMATION, "Smart Routines", "When this happens, do that: time, battery, charger, headphones, car, calendar, apps.", "SMART_ROUTINES", FeatureDestination.ROUTINES),
        // System and developer
        Feature("system_info", FeatureArea.SYSTEM, "System info", "CPU, memory, storage, battery, temperature, sensors and the network, live.", "SYSTEM_INFO", FeatureDestination.SYSTEM_INFO),
        Feature("dashboard", FeatureArea.SYSTEM, "Device dashboard", "Battery and temperature history, storage analyser, sensor lab, diagnostic report.", "SYSTEM_DASHBOARD", FeatureDestination.SYSTEM_INFO),
        Feature("android_lab", FeatureArea.SYSTEM, "Android Lab", "System Explorer, App Inspector, Log Center and the Android environment.", "DEVELOPER_MODE", FeatureDestination.ANDROID_LAB),
        // Privacy and data
        Feature("profile", FeatureArea.PRIVACY, "User profile", "Export and import your settings and data, encrypted if you like; recovery snapshots.", "USER_PROFILE", FeatureDestination.PROFILE),
        Feature("privacy_data", FeatureArea.PRIVACY, "Privacy & data", "What is stored on the phone, clearing it, deleting everything.", "USER_PROFILE", FeatureDestination.PRIVACY_DATA),
    )

    /** Features matching [query] by title, description or area (all when blank). */
    fun search(query: String, all: List<Feature> = features): List<Feature> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return all
        return all.filter { f -> listOf(f.title, f.description, f.area.title).any { it.lowercase().contains(q) } }
    }
}
