# Publishing AI Launcher on Google Play

The project builds two versions of the app from the same code:

| | `full` | `play` |
|---|---|---|
| Install | APK, directly (e.g. from GitHub) | Google Play |
| Application ID | `com.ailauncher` | `io.github.mandarpramodphadke.aura` |
| File tools | photos, videos, audio, optional all-files access | only folders the user picks (no storage permission) |
| Google sign-in, cloud backup, Google Play services | none (removed in 1.9) | none |
| Camera permission (old OEM torch quirk) | declared | removed |

Everything else (the launcher, the on-device AI, the other tools) is identical. The Play build
fails if a permission that Google Play restricts for this kind of app reaches its manifest
(`verifyPlayReleasePlayPolicy`), or if a release has nowhere to send reports of AI replies.

## How new features reach the Play version

New features are built and tried in the full version first. A feature is switched on in the Play
version only after it has been tested on a phone and checked against Google Play's policies;
until then a switch in `app/build.gradle.kts` keeps it off in the Play build. Features that
Google Play doesn't allow, such as all-files access, stay in the full version.

| Since | Feature | Switch | Status |
|---|---|---|---|
| 1.4 | To-do widgets (list, Today, Add a to-do) | `TODO_WIDGETS` | Full only: waiting for a phone test |
| 1.4 | Drag and drop on the home screen | `HOME_DRAG_AND_DROP` | Full only: waiting for a phone test |
| 1.4 | Smart folders | `SMART_FOLDERS` | Full only: waiting for a phone test |
| 1.5 | System info page (after the AI chat) | `SYSTEM_INFO` | Full only: waiting for a phone test |
| 1.6 | Chat and System info as sliding panels | `CHAT_PANELS` | Full only: waiting for a phone test |
| 1.6 | Compact think button, chat background, assistant behaviour | `CHAT_CUSTOMIZATION` | Full only: waiting for a phone test |
| 1.6 | Choose device calendars, calendar links, .ics import | `MORE_CALENDARS` | Full only: waiting for a phone test |
| 1.6.1 | Answers to general questions, "which model suits my phone" (`get_device_info`) | `BETTER_ANSWERS` | Full only: waiting for a phone test |
| 1.7 | Icon packs, icon shapes, icon size, hide home labels | `ICON_CUSTOMIZATION` | Full only: waiting for a phone test |
| 1.7 | Clock styles, clock font, battery by the date | `CLOCK_STYLES` | Full only: waiting for a phone test |
| 1.7 | Blur behind drawer and sheets, wallpaper motion | `BLUR_EFFECTS` | Full only: waiting for a phone test |
| 1.7 | Music controls on the home screen | `MEDIA_CONTROLS` | Full only: waiting for a phone test |
| 1.7 | Instant search: contacts, settings, to-dos, files, sums, conversions | `INSTANT_SEARCH` | Full only: waiting for a phone test |
| 1.8 | Assistant memory | `ASSISTANT_MEMORY` | Full only: waiting for a phone test |
| 1.8 | Replies read aloud, microphone in the chat | `SPOKEN_REPLIES` | Full only: waiting for a phone test |
| 1.8 | Custom gestures (swipe down, double-tap, two-finger swipe) | `CUSTOM_GESTURES` | Full only: waiting for a phone test |
| 1.8 | Dock looks, command bar in the dock, home rows, app name size and font | `DOCK_AND_GRID` | Full only: waiting for a phone test |
| 1.9 | Notification digest: keep for 6 h / 24 h / 3 days, pause, apps left out | `NOTIFICATION_CONTROLS` | Full only: waiting for a phone test |
| 1.10 | Device dashboard: module pages, battery and temperature history, storage analyser, sensor lab, diagnostic report | `SYSTEM_DASHBOARD` | Full only: waiting for a phone test (needs `SYSTEM_INFO` first) |
| 1.11 | Android Lab: System Explorer, App Inspector, Log Center, Android Environment | `DEVELOPER_MODE` | Full only: waiting for a phone test |
| 1.12 | AI core: contextual memory, troubleshooting tools, sturdier tool pipeline, Model Lab, Inference Monitor | `AI_CORE` | Full only: waiting for a phone test (Model Lab's Android Lab entry needs `DEVELOPER_MODE`) |
| 1.13 | Smart Routines: triggers, actions, ask first, history | `SMART_ROUTINES` | Full only: waiting for a phone test |
| 1.13 | Universal search, search history (off by default), contextual suggestions | `UNIVERSAL_SEARCH` | Full only: waiting for a phone test |
| 1.14 | User profile: export and import (JSON, XML, Markdown, encrypted), preview, merge or replace, recovery snapshots, reset; Privacy & data page | `USER_PROFILE` | Full only: waiting for a phone test |
| 1.15 | Technical themes, home layouts and parts, dashboard widgets, quick controls, Feature Hub, onboarding in steps, reduce motion | `TECH_UI` | Full only: waiting for a phone test |
| 1.16 | Daily routine: weekday and weekend schedules, check-off, contribution grid and streaks, home widget, optional step reminders | `DAILY_ROUTINE` | Full only: waiting for a phone test |
| 1.17 | Widget styles (corners; theme, glass, colour or no background) and the routine widget as a timeline | `WIDGET_STYLES` | Full only: waiting for a phone test |
| 1.18 | Design tokens; Liquid Glass and Studio themes, light versions of Cyber Minimal and System Terminal; theme editor with presets and live preview | `THEME_STUDIO` | Full only: waiting for a phone test (the Cyber Minimal and System Terminal looks need `TECH_UI` too) |
| 1.19 | Productivity and Technical home layouts (Today, System readout), layout sketches; six app drawer styles, Drawer style page with live preview, drawer order | `DRAWER_STYLES` | Full only: waiting for a phone test (the layouts need `TECH_UI`, Today's routine needs `DAILY_ROUTINE`) |
| 1.20 | Clock, Battery, Ask AI and Up next widgets; Minimal to Expanded densities that follow the widget's size; widget editor with previews, border, padding, text size, accent, show title/icons/graphs, apply to the group or all | `WIDGET_KIT` | Full only: waiting for a phone test (Battery also needs `TECH_UI`) |
| 1.21 | "What should I do next?" and "Prepare work mode" worked out on the phone; timeline, work-mode and device cards; Do Not Disturb offered as a confirm card; copy and regenerate; daily suggestions; memory provenance | `DAILY_ASSISTANT` | Full only: waiting for a phone test (the slow-phone phrases and device card need `AI_CORE`, the routine needs `DAILY_ROUTINE`) |
| 1.22 | Settings in 14 sections with search; motion levels applied to every transition, Android's Remove animations followed live; dashboard status labels, trends, collapsible details and the AI performance page; drawer suggestion count, name weight, opacity and opening | `SETTINGS_SECTIONS`, `MOTION_SYSTEM`, `DASHBOARD_INSIGHTS` (drawer options: `DRAWER_STYLES`) | Full only: waiting for a phone test (motion levels need `THEME_STUDIO` or `TECH_UI` to be chosen; the dashboard needs `SYSTEM_DASHBOARD`) |
| 1.23 | Crisp shadows instead of glows on wallpaper text (no neon clock glow); stricter automatic text colour; the empty-page tip on a card with a close button and a setting to bring it back | `READABLE_TEXT` | Full only: waiting for a phone test. (The fix that hides the home screen behind the assistant is a bug fix in both versions; Play has no swipe-in assistant yet.) |
| 1.24 | Requests of several steps; "it" for the app just named; find an app with reasons; favourites, folders, looks (accent, theme, light or dark, drawer and home columns, icons, names) with Undo; Android settings screens; transparent app ranking; one table of actions | `AI_ACTIONS` | Full only: waiting for a phone test (the looks follow `THEME_STUDIO`, `TECH_UI`, `DRAWER_STYLES` and `ICON_CUSTOMIZATION`) |
| 1.25 | Seven presets (Midnight Neon, Aurora, Solar Pop, Cyber Violet, Frosted Glass, Creative Minimal, Fresh Mint); 13 named accent swatches; gradient strength; high contrast (7 to 1); bold type; eleven textures with opacity, size, softness and colour, over the wallpaper and behind screens; chat requests for contrast and textures | `THEME_PRESETS_2`, `TEXTURES` | Full only: waiting for a phone test (both follow `THEME_STUDIO`) |
| 1.26 | The Command Center (command bar, favourite and recent apps, time, date and battery, shortcuts to Android's internet, Bluetooth, display, battery and sound pages, wallpaper, clock and theme), opened from the home menu or a gesture, closed by drag, tap outside or predictive Back; Enhanced motion; app launch styles; animation speed; folders that open out of their icon; the Depth drawer; a haptics switch; lighter effects in battery saver | `COMMAND_CENTER`, `MOTION_ENGINE` | Full only: waiting for a phone test (the motion level and Enhanced follow `THEME_STUDIO`; the Depth drawer follows `DRAWER_STYLES`) |
| 1.27 | Clock Studio (15 faces in four kinds: digital, analog, flip and creative; font, weight, size, position, colour, background with opacity and texture, shadow, 12/24-hour, seconds, date, day, battery line, a second time zone, an optional flip click) and Battery Studio (classic, ring, bar, percentage, vertical, compact and dashboard styles; colour by charge, thresholds, thickness, track, charging glow) on one screen with a live preview; Date, Apps, Quick actions and Search widgets | `CLOCK_STUDIO`, `BATTERY_STUDIO`, `WIDGET_LIBRARY` | Full only: waiting for a phone test |
| 1.28 | Wallpaper & Lock Screen Studio: a picture from the photo picker, framed by drag, pinch and zoom; brightness, colour, blur, darker corners, tint and textures; lock-screen text drawn into the lock picture; a home and lock preview labelled "Preview only" with guides for the phone's own clock, notifications and shortcuts; the picture's colours as the accent; a readability check; set on home, lock or both after a confirmation, with Restore | `WALLPAPER_STUDIO` | Full only: waiting for a phone test (`SET_WALLPAPER` is in the full manifest only) |
| 1.29 | Personalization Studio: Appearance, Layout and gestures, Motion, Clocks and battery, and AI behaviour in one hub, each with what is set, links to its editors and Reset; recent changes from any screen with Undo; saved looks (up to 12, chosen sections) with previews, Apply, Update, Rename and Delete, exported or imported as JSON or Markdown through Android's file picker | `PERSONALIZATION_STUDIO` | Full only: waiting for a phone test |
| 1.30 | Low-power look (off, with battery saver or always): Reduced motion, no haptics, blur, wallpaper motion, gradient, texture, pulsing indicators or ticking seconds while it is on. Both versions: the app's own Baseline Profile (faster start-up), the engine countdown only while visible, drawer rows reused by kind | `LOW_POWER_VISUALS` | Full only: waiting for a phone test (the start-up and scrolling changes are in both versions) |
| 1.31 | (Removed in 1.32.) A finder for the phone maker's own private space | `PHONE_SPACES` (removed) | Never reached Play: it couldn't open vivo's Private space on the owner's phone |
| 1.32 | Private Space screen with Apps, Clones and Files tabs; clones in a work profile AI Launcher owns ("clone space"), with pause, own lock and delete; private files (photos, videos, audio, documents) encrypted on the phone with viewers for photos, video and audio, PDF and text; FLAG_SECURE while open; a Private Space gesture | `PRIVATE_FILES`, `APP_CLONES` | Full only: waiting for a phone test. `APP_CLONES` can't go to Play as it is (see the policy check below); `PRIVATE_FILES` could, after the phone test |
| 1.33 | Personal and Work in the app drawer for a work profile (Company Portal or another employer app): work apps with their badge, search, open, App info, and the work apps on/off switch | `WORK_APPS` | **In both versions** since 1.33.0: worked on the owner's phone with a Company Portal work profile (29 December 2026), and the policy check below passed |
| 1.34 | The Daily routine in chat: show it, add, move, rename, resize or remove steps (several in one message), tick one off, Undo and Open Daily routine; routine requests no longer read the calendar; a `manage_routine` tool for the model | `ROUTINE_ASSISTANT` | Full only: waiting for a phone test (also needs `DAILY_ROUTINE`) |
| 1.35 | The owner's 91 app categories in the AI Smart tab (a table of well-known apps, keyword rules, then the on-device model; Android's own label only as a last guess; one re-sort after updating; a 91-category picker); "organize my routine": missing regular steps, overlaps and idle time fixed between wake-up and bedtime, asking for the day's times when the routine has none, shown before Apply, with Undo | `DETAILED_CATEGORIES`; organizing is part of `ROUTINE_ASSISTANT` | Full only: waiting for a phone test |
| 1.36 | Follow-up questions keep the conversation: the last five questions always reach the model with their answers, older ones compacted five at a time into one line each; the prompt size counted with the model's tokenizer instead of guessed; a quarter of the context left for thinking; routine follow-ups ("what about weekends", "and Saturday?") worked out on the phone | `CHAT_CONTEXT`; routine follow-ups are part of `ROUTINE_ASSISTANT` | Full only: waiting for a phone test |
| 1.37 | Import other GGUF models, checked first: the import button always shown; the file's header read before it is copied (name, architecture, parameters, quantization, chat format, context) with checks for RAM, storage, quantization and chat format, and adapters, vision projectors and embedding models refused; each imported model chats in its own format (Llama 3, Gemma, Phi-3, Phi-4, DeepSeek, ChatML), detected from its chat template as llama.cpp does | `CUSTOM_MODELS` | Full only: waiting for a phone test |
| 1.38 | Holidays in the Daily routine: one day or a date range with an optional name; on a holiday the routine is blank (nothing to tick off, no reminders, the streak kept); a Holidays tab, the holiday on Today, in the history grid and on the home widget; "tomorrow is a holiday", "show my holidays" and removing days in chat, with Undo; holidays in exported profiles | `ROUTINE_HOLIDAYS` | Full only: waiting for a phone test (also needs `DAILY_ROUTINE`; the chat part needs `ROUTINE_ASSISTANT`) |

Policy check for 1.17: no new permission and no new data. Widget styles are stored with each
widget on the phone (and in exported profiles, as part of the home screen).

Policy check for 1.38:

- **`ROUTINE_HOLIDAYS` can graduate after the phone test, with `DAILY_ROUTINE`.** It needs no
  permission and adds nothing to the manifest. Reminders already use the routine's exact alarm;
  holidays only skip days.
- **Data safety form:** unchanged. Holidays (dates and an optional name) are kept in the app's
  database on the phone, out of the cloud backup like the rest of the routine, and in profiles the
  user exports. No network use.
- **AI-generated content:** holiday requests are worked out on the phone (no model run) and the
  model can only propose them through `manage_routine`; each change needs the user's Confirm tap
  and has Undo.
- **Log Center:** nothing new is logged (no holiday names or dates).

Policy check for 1.37:

- **`CUSTOM_MODELS` can graduate after the phone test.** It needs no permission and adds nothing
  to the manifest. The file is picked with Android's file picker (`OpenDocument`), as the import
  already was; its header is read from there and the file is copied into the app's own storage.
- **Data safety form:** unchanged. Nothing is sent anywhere: the details are read from the file
  and kept beside the copy (`<file>.gguf.json`, inside the app; out of the cloud backup like the
  models). No network use.
- **AI-generated content:** a model the user brings is still the on-device assistant, with the
  same AI disclosure and report option on every reply; the system prompt and its rules are the
  same for every model. Play's AI-generated content policy holds the developer responsible for
  what the app generates: the store listing and the in-app note should say that imported models
  are the user's own and may answer differently. Decide this with the owner when it graduates.
- **Log Center:** nothing new is logged (no file names, model names or templates).

Policy check for 1.36:

- **`CHAT_CONTEXT` can graduate after the phone test.** It needs no permission and adds nothing
  to the manifest. It changes which earlier messages of the chat, already stored on the phone, go
  into the on-device model's prompt; nothing new is stored and nothing is sent anywhere.
- **Data safety form:** unchanged. Compacting older questions is plain text shortening on the
  phone (no extra model run), and the folded lines exist only in the prompt.
- **Routine follow-ups** are part of `ROUTINE_ASSISTANT` and go with it: they only repeat the last
  routine request for other days, and organizing still saves nothing until the user taps Apply.
- **AI-generated content:** unchanged; replies still carry the report option.
- **Log Center:** nothing new is logged (no prompts, questions, answers or token counts per message).

Policy check for 1.35:

- **`DETAILED_CATEGORIES` can graduate after the phone test.** It needs no permission and adds
  nothing to the manifest. It reads each app's name, package name and Android's declared category,
  as the 13-group sorting already did, and the categories stay in the app's own database (no
  migration: the same column holds the detailed name).
- **Data safety form:** unchanged. The app list is sorted on the phone, by the built-in table and
  rules or by the on-device model; nothing is sent anywhere.
- **Organizing the routine** is part of `ROUTINE_ASSISTANT` and goes with it. It is worked out on
  the phone (no model needed); nothing is saved until the user taps Apply, and Undo puts it back.
  The model can only show an organized routine (`organize`); saving and undoing are the card's
  buttons and are not offered to the model.
- **AI-generated content:** the model's category for an app is a label from a fixed list; the user
  can change it from the app's long-press menu.
- **Log Center:** counts and timings only, never app names, step names or times.

Policy check for 1.34:

- **`ROUTINE_ASSISTANT` can graduate after the phone test, together with `DAILY_ROUTINE`.** It
  needs no permission and adds nothing to the manifest. Asking about the routine now reads no
  calendar, so it asks for the calendar permission less often.
- **Data safety form:** unchanged. The routine is the same on-device data as before; requests are
  read on the phone or by the on-device model, and nothing is sent anywhere.
- **AI-generated content:** the model can only propose a change; adding, changing and removing
  steps wait for the user's Confirm, and every change has Undo. Ticking a step off runs at once
  (it is what the user said they did) and is unticked on the routine screen.
- **Log Center:** the tool name, outcome and time only, never step names.

Policy check for 1.33:

- **`WORK_APPS` graduated in 1.33.0, after the phone test.** It needs no permission and adds
  nothing to the manifest; the main manifest's `<queries>` for launcher activities already covers
  the work profile's apps. A home app may list, open and pause a work profile's apps with Android's
  `LauncherApps` and `UserManager` APIs (every launcher does). AI Launcher doesn't make or manage
  the work profile, so the Device Policy rules don't apply.
- **Data safety form:** unchanged. The list of work apps is read when the drawer needs it, kept in
  memory only, and never leaves the phone.
- **No network use** and nothing new in Log Center: launch failures record the error type only,
  never app names.

Policy check for 1.32:

- **`PRIVATE_FILES` can graduate after the phone test.** It needs no new permission: files come
  from Android's file picker, which grants access to the chosen files only. Files are encrypted
  in the app's no-backup storage and never leave the phone, except when the user opens one in
  another app they choose or saves it back to a place they pick. The Data safety form gains
  "Photos and videos" and "Files and docs": stored on the device only, not collected or shared.
  The provider that serves "Open with" is not exported and grants read access to one file until
  Private Space locks.
- **`APP_CLONES` stays full-only.** Two parts conflict with Play policy:
  - `REQUEST_INSTALL_PACKAGES` is allowed only for apps whose core purpose is installing or
    updating apps (stores, file managers, browsers). A launcher's clone feature doesn't qualify.
  - Making and owning a work profile (device-admin, profile owner) is reserved for enterprise
    device-management apps under the Device Policy rules.
  - **What would make it allowed:** drop the installer and only switch on system apps in the
    clone space (`enableSystemApp`), and send the user to the Play Store inside the profile for
    everything else. Even then, Play would have to accept a launcher as the profile owner, which
    isn't certain. Until then the feature stays in the full version, and the Play manifest has
    none of its parts (the clone components and permissions are in `src/full/AndroidManifest.xml`).
    `verifyPlayReleasePlayPolicy` now also fails if the Play manifest has any work-profile setup
    action (`PROFILE_PROVISIONING_COMPLETE`, `PROVISIONING_SUCCESSFUL`, `ADMIN_POLICY_COMPLIANCE`,
    `GET_PROVISIONING_MODE`), besides `REQUEST_INSTALL_PACKAGES`, which it already refused.
- **No network use** and nothing new in Log Center: it records counts, sizes and error types
  only, never file names or app names.

Policy check for 1.30: no new permission, no new data and no network use. The low-power look
reads Android's battery saver state (no permission needed) and changes only how the launcher draws
itself. The Baseline Profile is a list of the app's own methods for Android to compile ahead of
time; it holds no user data. The Data safety form is unchanged.

Policy check for 1.29: no new permission and no new data. The hub only reads and changes the
launcher's own settings. Recent changes are kept in the app's no-backup storage and saved looks
with the app's files; neither is in Android's cloud backup. Looks leave the phone only when the
user exports them to a file or folder they pick in Android's file picker, and import reads only
the file the user picks (at most 512 KB). A look with AI behaviour includes the user's own
instructions to the assistant, and the app says so before saving and above the export. Nothing
uses the network, so the Data safety form is unchanged.

Policy check for 1.28: one permission in the full version only, `SET_WALLPAPER`, a normal
(install-time) permission that Play allows for an app that sets wallpapers; it is declared in
`src/full/AndroidManifest.xml` and moves to the main manifest only when the studio graduates. The
picture comes from Android's photo picker (no storage or media permission, and only the photo the
user picks). The studio's copy of it, the edit and the kept wallpapers stay in the app's
no-backup storage on the phone; nothing uses the network and nothing leaves the phone, so the
Data safety form is unchanged (photos are processed on the device and never collected or
shared). The launcher never draws on, replaces or imitates the lock screen: it sets the
lock-screen picture through `WallpaperManager` after the user confirms, and the preview is
labelled "Preview only". It doesn't touch the keyguard, PIN, biometrics, emergency calls or the
status bar, and uses no overlay or accessibility service. Reading the current wallpaper for
Restore uses only access the user already gave (all-files access in the full version); without
it, Restore is not offered. Lock-screen text is the user's own words, with a reminder that anyone
holding the phone can read it; nothing is AI-generated.

Policy check for 1.27: no new permission, no network use and no new data leaving the phone.
The clock and battery are drawn inside the launcher's own window; nothing changes the status bar
or its battery icon, and there is no overlay or accessibility service. The battery level, charging
state and the other readings come from the sticky `ACTION_BATTERY_CHANGED` broadcast and
`BatteryManager` (no permission), read only while a battery widget or the studio is on screen,
and the widget shows only what Android reports (no estimated health or cycle counts). The second
time zone is computed on the phone from Java's time-zone data. The flip click is Android's own
touch sound (`playSoundEffect`), off by default and silent when touch sounds are off. The Date
widget opens the calendar app with a public intent (`CalendarContract` time URI, else the calendar
app category); Quick actions open Android's own panels and settings pages and the wallpaper
pickers, as the 1.26 shortcuts do; the Apps widget lists apps the launcher already shows. The new
choices are stored with the other settings on the phone and in exported profiles. No
AI-generated content.

Policy check for 1.26: no new permission, no network use and no new data. The Command Center and
the folder cards are drawn inside the launcher's own window: no `SYSTEM_ALERT_WINDOW`, no
accessibility service, and the status bar is untouched. Its shortcuts open Android's own panels
and settings pages with public intents (Android decides what can change), and the wallpaper
pickers with `ACTION_SET_WALLPAPER` (the launcher never sets a wallpaper). The battery level comes
from the sticky battery broadcast (no permission), read only while the panel is open, and
battery saver from `PowerManager` (no permission). Launch styles are ActivityOptions the app
passes to its own launches. The motion choices are stored with the other settings on the phone
and in exported profiles. No AI-generated content: the panel's text is fixed; Send hands the
typed words to the on-device assistant as the home command bar does.

Policy check for 1.25: no new permission, no network use and no new data. Presets, gradients
and textures are drawn on the phone from pattern tiles the app computes (no images are
downloaded, no wallpaper is read or changed). The new choices are stored with the theme on the
phone and in exported profiles. High contrast only changes the launcher's own colours. No
AI-generated content: the chat cards for contrast and textures are fixed text.

Policy check for 1.24: no new permission, no network use and no new data. The actions change the
launcher's own settings, dock and folders, which the user can already change by hand, and open
Android's settings screens with public intents (no permission; Android decides what can change).
Nothing leaves the phone; the app last named is kept in memory only until the chat is cleared or
the app closes. No AI-generated content: the cards are fixed text.

Policy check for 1.23: no new permission, no network use and no new data. The tip's setting is
a switch stored with the other home screen settings on the phone (and in exported profiles). The
text colour reads the same wallpaper colours as before, on the phone.

Policy check for 1.22: no new permission, no network use and no new data. Settings search runs
over a fixed list in the app. The motion level reads Android's animator duration scale, a global
setting any app may read, and only to change the launcher's own animations. The AI performance
page shows measurements the engine already kept in memory for the Inference Monitor (speeds and
times, never prompts or replies); nothing is stored or sent. The drawer options are stored with
the drawer's other settings on the phone and in exported profiles. Overheating warnings still ask
for the notification permission only when the user turns them on (Android 13+).

Policy check for 1.21: no new permission, no network use and no new data. The two new requests
read what the assistant's tools already read on the phone (calendar events with the calendar
permission the agenda already asks for, planner blocks, reminders, the next alarm, to-dos, the
routine, the app list and whether Do Not Disturb is on), and nothing is sent anywhere. Turning
on Do Not Disturb uses the existing `toggle_setting` action and its confirmation, with the
existing Do Not Disturb access. Copy puts a reply on the clipboard only when the user taps it.
Regenerate asks the on-device model again. The suggested to-dos and plans are worked out by fixed
rules, not generated text, so the AI-generated content rules apply as before (replies can still
be reported).

Policy check for 1.20: no new permission, no network use and no new data. The Battery widget
uses the readings the System status widget already takes (battery level, charging, temperature,
health, thermal state, battery saver), only while the home screen shows. Up next and Clock use the
routine, planner, to-dos and next alarm the home screen already shows. Ask AI opens the on-device
assistant. Widget looks are stored with each widget on the phone and in exported profiles.

Policy check for 1.19: no new permission, no network use and no new data. Most used, recently
used and new apps come from the launch counts and install dates the launcher already keeps on the
phone (no usage-access permission). The drawer look is stored on the phone in DataStore and in
exported profiles under Home screen and drawer. The System readout uses the same readings as the
dashboard widgets.

Policy check for 1.18: no new permission, no network use and no new data beyond the look itself
(colours, card, corner, type, density and animation choices), stored on the phone in DataStore and
in exported profiles under Appearance. Liquid Glass shows the wallpaper the launcher already shows;
it does not read the wallpaper's pixels.

Policy check for 1.16: no new permission, and nothing leaves the phone.
- Schedules, ticks and the history stay in the app's database (out of cloud backup) and in user
  profiles the user exports. Data safety: unchanged.
- Step reminders are off unless the user turns them on per schedule; they use
  `POST_NOTIFICATIONS` and `SCHEDULE_EXACT_ALARM`, both already declared for reminders (exact
  only when Android allows it, inexact otherwise; one alarm at a time). Reminders for a routine
  the user set up are a core feature, which fits the exact-alarm policy; if Play asks otherwise,
  the inexact path already works. The two receivers are in `src/full/AndroidManifest.xml` and not
  exported; move them to `src/main` when the feature graduates.

Policy check for 1.15: no new permission, and nothing leaves the phone.
- The dashboard widgets and the status line read what System info already reads, on the phone,
  every 5 seconds and only while they are on screen. Data safety: unchanged.
- Quick controls use the flashlight (`CameraManager.setTorchMode`, no permission), Do Not Disturb
  (`ACCESS_NOTIFICATION_POLICY`, already declared, and the user grants access in Android's
  settings), and open Android's own panels and settings pages for the rest. Nothing is switched
  without a tap.
- The Feature Hub and onboarding are local screens. Themes and layouts are settings.

Policy check for 1.14: no new permission, and nothing leaves the phone.
- Export writes one file where the user chooses with the system file picker (Storage Access
  Framework); import reads one file the user picks. No upload, no account. Memories and chats are
  left out unless ticked; encryption with a passphrase is on by default (PBKDF2-HMAC-SHA256 and
  AES-256-GCM), and an unencrypted export of personal categories shows a warning.
- Recovery snapshots stay in `noBackupFilesDir`, encrypted with an Android Keystore key, newest
  three kept, deletable; they are excluded from cloud backup and device transfer by being in the
  no-backup folder.
- An import never grants permissions and never enables routines; onboarding and the model file
  are untouched. "Delete all data" calls `ActivityManager.clearApplicationUserData()` on the app
  itself (no permission needed).
- Data safety: unchanged (no collection; files the user exports go only where they choose).
  The Data safety form's "users can request that data be deleted" answer can now point to
  Settings ▸ Privacy & data ▸ Delete all data.

Policy check for 1.13: no new permission, and nothing new leaves the phone.
- Smart Routines use `SCHEDULE_EXACT_ALARM` (already declared for reminders) only when Android
  allows it, and inexact alarms otherwise; the alarm-permission policy is unchanged. Audio devices
  come from `AudioDeviceCallback` (no Bluetooth permission); battery and charger from runtime
  broadcasts. The two receivers are in `src/full/AndroidManifest.xml` and not exported; move them
  to `src/main` when the feature graduates.
- No routine changes anything without the user creating it; *Ask first* is on by default, and
  actions that start an activity wait for the user's tap (Android's background activity rules).
  No automation runs from imported data.
- Universal search reads data the app already has access to (same permissions). Search history
  is off by default, stays in the app's database (out of cloud backup) and is deleted when
  turned off. Data safety: unchanged (no collection, nothing leaves the device).

Policy check for 1.12: no new permission, and nothing new leaves the phone.
- The troubleshooting tools read what System info and Android Lab already read (and today's
  screen time through usage access, which the full version already asks for). The answer is
  written on the phone; no data leaves the device, so the Data safety answers don't change.
  `get_app_details` uses package visibility as it is (no `QUERY_ALL_PACKAGES`).
- Memories stay in the app's database (out of cloud backup). Exporting writes a JSON file only
  where the user chooses with the system file picker. Secrets (passwords, PINs, card numbers)
  are refused.
- Model Lab's SHA-256 check reads the model file on the phone; "Download again" uses the existing
  model download (already in the privacy policy). Benchmarks stay in the database.
- AI-generated content: unchanged. Replies still carry the AI disclosure and the report button;
  the tools only give the model facts measured on the phone, which lowers made-up answers.
- When graduating: the battery-drain finding needs the battery history and the storage topic's
  file categories need MediaStore access (the Play version searches only picked folders); both
  already say what they can't read instead of guessing.

Policy check for 1.11: no new permission, and nothing new leaves the phone.
- *App Inspector* uses package visibility as it is: the launcher's existing `<queries>` for
  launchable apps. Don't add `QUERY_ALL_PACKAGES` for it; Play allows that only for apps whose
  core purpose needs it, and a launcher already sees what it can open. It reads manifest data,
  versions, permission grants and signing certificates, which Android gives any app for visible
  packages; sizes need usage access, which the full version already asks for. When graduating,
  list "installed apps" under App info and performance in the Data safety form only if any of
  it leaves the device (it doesn't: shown on screen; shared only when the user taps Share).
- *Log Center* stores technical events in the app's database (excluded from cloud backup) with
  a sanitiser that strips emails, links, paths and long numbers; no user content is logged. It
  is not collection (it never leaves the phone unless the user exports it).
- *Android Environment* reads this app's own permission and access state. The full manifest adds
  a `<queries>` entry for `android.speech.RecognitionService` (in `src/full/AndroidManifest.xml`)
  to tell whether speech recognition exists; move it to `src/main` when the feature graduates.
- *System Explorer* shows the build fingerprint (the same on every phone with that build) and no
  device identifier.

Policy check for 1.10: no new permission, and nothing new leaves the phone.
- Readings use public APIs and world-readable files, need no permission, and include no device
  identifier. Wi-Fi details come from the connected network's capabilities without location
  access, so the network's name (SSID/BSSID) is never read; don't add a location permission for it.
- The battery history and the sensor readings stay on the phone (the history in the database,
  out of cloud backup); sensors are read only while the Sensor lab shows them. On-device
  processing, so the Data safety answers don't change.
- The overheating warning uses `POST_NOTIFICATIONS`, already declared for reminders, and asks
  for it on Android 13+ when the user turns warnings on.
- The diagnostic report is written only to a file the user creates with the system file picker;
  it is not uploaded. Name it in the privacy policy (done).
- Before graduating: the storage analyser reads MediaStore, which the Play version can't (it has
  no storage permission). For Play, base it on the folders the user picked and delete with
  `DocumentsContract.deleteDocument` after an in-app confirmation. `MediaStore.createDeleteRequest`
  (used now) shows Android's own dialog and needs Android 11+.

Policy check for 1.9: no new permission, and less leaves the phone.
- Both versions lost Google sign-in, Firebase (Auth, Firestore) and Google Play services, and with
  them the library-added `READ_GSERVICES` permission and the exported Firebase activities. Android's
  cloud backup now excludes all app data. Nothing changes in the Data safety answers (the Play
  version never had these), but answer "no" wherever the Play Console asks about sign-in or
  account creation. `verifyPlayReleaseNoTracking` fails the build if Firebase, Play services or an
  analytics, crash-reporting or ads SDK comes back through a dependency.
- *Notification controls* only narrow what the digest keeps, on the phone. When this graduates,
  update the notification-digest disclosure in the Play listing's description if it names
  24 hours; the in-app disclosure already describes the choices.

Policy check for 1.8: no new permission and nothing new leaves the phone.
- *Memory* stores what the user asked to be remembered in the app's database on the phone, shown
  only to the on-device model, excluded from Android's cloud backup, and deletable in Settings.
  It is user-provided content kept on the device, so the Data safety answers don't change; the
  privacy policy now names it.
- *Spoken replies* use the phone's text-to-speech engine with an offline voice only (a network
  voice would send the reply's text out, so none is used). The engine is found with a `<queries>`
  entry for `android.intent.action.TTS_SERVICE` in `src/full/AndroidManifest.xml`; move it to
  `src/main` when the feature graduates. The microphone uses the system speech recognizer, as the
  home command bar already does (no `RECORD_AUDIO`).
- *Custom gestures*: "Quick Settings" uses the accessibility service's
  `GLOBAL_ACTION_QUICK_SETTINGS`. Before this graduates, add it to the Play Console accessibility
  declaration and to the in-app disclosure (they name lock and notifications today); the privacy
  policy already lists it.
- *Dock and grid* only changes how the home screen is drawn.

Policy check for 1.7: no new permission and nothing new leaves the phone.
- *Icon packs* are found with `<queries>` for the intents icon packs declare (package visibility by
  intent, not `QUERY_ALL_PACKAGES`), and their icons are read from the pack's resources on the
  phone. The queries live in `src/full/AndroidManifest.xml`; when the feature graduates, move them
  to `src/main/AndroidManifest.xml`.
- *Music controls* read the active media sessions, which Android lists only to an enabled
  notification listener: the notification access the app already asks for. The title, artist and
  art are shown on the home screen and not stored or sent, so the Data safety answers don't
  change.
- *Instant search* uses the existing contacts permission (only if the user granted it), the
  existing file access (picked folders in the Play version), the to-do database and a built-in
  list of system settings pages. Sums and conversions are computed on the phone.
- Clock styles, the battery line (the system's battery broadcast, no permission) and the blur
  effects need nothing.

Policy check for 1.6.1: no new permission and no new data leaving the phone. `get_device_info`
reads the same public, permission-free details as the System info page (no device identifiers)
and hands them only to the on-device model, so the Data safety answers don't change. The new
prompt lets the assistant answer general questions, so it produces a wider range of text; the
safety rule stays in the prompt, and the AI disclosure and in-app reporting of replies (required
by the AI-Generated Content policy) already cover every reply.

Policy check for 1.6: no new permission. The chat background uses Android's photo picker (no
storage permission). Assistant instructions stay on the phone and the built-in safety rule always
stays in the prompt. Calendar links make the app download a calendar from an address the user
entered; that is a user-initiated download, not collection, so the Data safety answers don't
change, and the privacy policy already describes it. Choosing device calendars uses the existing
calendar permission.

Policy check for System info (1.5): it reads device details through public APIs that need no
permission, reads no device identifiers (serial number, IMEI, Android ID, MAC address), and keeps
everything on the phone, so it needs no Data safety change. The only network-related call reads
the connection type with `ACCESS_NETWORK_STATE`, which the app already declares.

Policy check for the 1.4 features: they add no permission and send nothing off the phone. Smart
folders that read app usage use the Usage access the app already has (on-device only), so the
Data safety answers below don't change. Once tested, set each switch to `true` in the `play`
flavor and build a new bundle.

## 1. One-time setup

1. **Developer account.** Create one at play.google.com/console (one-time US$25 fee and identity
   verification). New *personal* accounts must run a closed test with at least 12 testers for 14
   days before they can publish to everyone (see step 5).
2. **Privacy policy URL.** The policy is `docs/privacy-policy.md`, and the app shows the same text
   in Settings ▸ Privacy policy. Publish it for free with GitHub Pages: repository *Settings ▸
   Pages ▸ Build and deployment ▸ Deploy from a branch*, choose the branch that has this file and
   the `/docs` folder. The URL is then
   `https://mandarpramodphadke.github.io/Android_Launcher/privacy-policy.html`.
3. **Report form (recommended).** Google Play's policy for AI apps requires a way to report
   offensive AI replies *without leaving the app*. Set up the free Google Form described in
   [report-form.md](report-form.md) and put its pre-filled link in `report.form.url`. Without it,
   reports open an email draft to `support.email`, which works but leaves the app.
4. **Upload key.** Play needs your app bundle signed with an *upload key* that you keep. Google
   re-signs the app for users with its own key (Play App Signing). Keep the keystore file and its
   passwords safe and private: you need them for every update (a lost upload key can be reset
   through Play Console support, but it takes time). Never commit them.

## 2. `local.properties`

```properties
# Signing (upload key)
release.store.file=/path/to/upload-keystore.jks
release.store.password=…
release.key.alias=…
release.key.password=…

# Google Play build (optional overrides; the defaults live in app/build.gradle.kts)
report.form.url=https://docs.google.com/forms/d/e/…/viewform?usp=pp_url&entry.…=REASON&entry.…=REPLY…
```

`app/build.gradle.kts` sets the Play application ID (`io.github.mandarpramodphadke.aura`) and the
contact address (`mandarphadke1434@gmail.com`); `play.application.id` and `support.email` override
them. The application ID can never change after the first upload.

## 3. Build

```bash
./gradlew :app:bundlePlayRelease
```

The bundle is `app/build/outputs/bundle/playRelease/app-play-release.aab`. The full version's APK
for direct installs comes from:

```bash
./gradlew :app:assembleFullRelease
```

## 4. Create the app in Play Console

*Create app*: name **AI Launcher** (or your own name), default language, **App**, **Free**. Then work
through *Dashboard ▸ Set up your app*. Suggested answers:

### App content

- **Privacy policy:** the GitHub Pages URL from step 1.2.
- **App access:** "All functionality is available without special access". There is no login.
  Add a note for reviewers: "No account needed. The optional on-device AI model downloads from
  Settings ▸ On-device AI (0.4 to 2.5 GB). Simple commands such as 'open camera' or 'timer 5 min'
  work without it."
- **Ads:** No.
- **Content rating:** answer the questionnaire honestly. The assistant generates free text
  on-device, so say yes if asked about AI-generated content; users cannot talk to each other.
- **Target audience:** 18 and over (simplest for an AI chat app; avoids the Families programme).
- **News app, COVID-19, government, financial features, health:** No.
- **Data safety:** see below.
- **Foreground service (`FOREGROUND_SERVICE_DATA_SYNC`):** task type *Network transfer*.
  Description: "Downloads the on-device AI model (0.4 to 2.5 GB) that the user chose in the app.
  The user starts the download; it shows a progress notification with a Pause button and has to
  continue while the user leaves the app. It stops when the download finishes." Attach a short
  screen recording of starting a download and the notification.
- **Accessibility API declaration** (for "AI Launcher gestures"): not an accessibility tool.
  Description: "AI Launcher is a home-screen app. Its optional accessibility service performs only
  two global actions at the user's request: lock the screen when the user double-taps empty space
  on the home screen (GLOBAL_ACTION_LOCK_SCREEN), and open the notification shade when the user
  swipes down on the home screen. It cannot read window content
  (canRetrieveWindowContent=false), does not observe input, and collects or shares no data. Users
  see an in-app disclosure and agree before the app opens Accessibility settings; the feature can
  be turned off, and a device-admin fallback exists." Attach a video: the disclosure dialog, turning
  the service on, then double-tap to lock.

### Data safety (Google Play build)

The assistant, contacts, calendar, notifications, app usage and files are processed **on the
device only**, which Play does not count as collection. The only data that leaves the device is a
report the user chooses to send:

- *Does your app collect or share any of the required user data types?* **Yes.**
- *Is all of the user data collected by your app encrypted in transit?* **Yes.**
- *Do you provide a way for users to request that their data is deleted?* **Yes** (via the
  support email).
- Data type: **App activity ▸ Other user-generated content** (the reported AI reply, the user's
  question if included, the reason and details they typed, and the app/model version).
  - Collected: **Yes**. Shared: **No** (the Google Form is your own service).
  - Processed ephemerally: **No**. Required or optional: **Optional** (only when the user taps
    Send report).
  - Purpose: **App functionality** (reviewing reports to make the assistant safer).

The build contains no analytics, crash-reporting or advertising SDK, no Firebase and no Google
Play services (checked by `verifyPlayReleaseNoTracking` on every release build), and no app data
is sent to Android's cloud backup.

Not declared, because the user starts them and expects the destination: the AI model download from
Hugging Face, opening links, sharing files, calls and messages through other apps, and voice
input through the phone's speech recognizer.

## 5. Test, then publish

1. **Internal testing:** upload the `.aab` to an internal testing track and install it on your
   phone from the Play link. Check the home screen, a widget, the drawer, a model download, Report
   on a reply, Settings ▸ Folders to search, and Settings ▸ Privacy policy.
2. **Closed testing:** with a new personal account, run a closed test with at least 12 testers who
   stay opted in for 14 days.
3. **Production:** apply for production access, then roll out. Reviews usually take a few days;
   the first review of an app with an accessibility declaration can take longer.

## 6. Store listing

Text: [play-listing.md](play-listing.md). Graphics, made from the app's own screens, are in
`docs/store/`:

- `icon-512.png`: app icon (512 × 512)
- `feature-graphic.png`: feature graphic (1024 × 500)
- `phone-*.png`: phone screenshots (1080 × 1920)

They are rendered from the screenshot test's images. To regenerate them after UI changes:

```bash
./gradlew :app:testPlayDebugUnitTest --tests '*ThemeScreenshotTest*'
```

```bash
node tools/store-graphics/render.js app/build/outputs/screenshots docs/store
```

Screenshots from your own phone are a good addition, especially the planner.

## Updating later

Raise `versionCode` and `versionName` in `app/build.gradle.kts`, build with the same upload key, and
upload the new bundle. Keep the full and Play versions on the same version numbers.
