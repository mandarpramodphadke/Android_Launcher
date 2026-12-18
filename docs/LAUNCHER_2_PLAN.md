# AI Launcher 2.0, second brief (December 2026): audit and plan

The owner's second "AI Launcher 2.0" brief asks for an action-first assistant, an AI Command
Center, new themes and textures, a motion engine, Clock, Battery and Lock Screen studios, a
Personalization Studio and a final quality pass. Much of it already exists from the first 2.0
brief (1.9 to 1.22, see [OVERHAUL_PROGRESS.md](OVERHAUL_PROGRESS.md)). This page records what is
there, what is missing, what Android doesn't allow, and the order of work. Everything new goes to
the full app first, behind a flag, as before.

## 1. Baseline (1.23.0)

| | |
|---|---|
| Stack | Kotlin, Jetpack Compose (Material 3), Hilt, Room (database version 10), DataStore, WorkManager, llama.cpp through JNI (Qwen3, CPU or Vulkan) |
| SDK | minSdk 29, targetSdk 36, compileSdk 37 |
| Layers | `domain/` pure Kotlin (no `android.*`), `data/` Android, `presentation/` Compose |
| Flavors | `full` (`com.ailauncher`) and `play` (`io.github.mandarpramodphadke.aura`); 36 feature flags, none graduated yet |
| Tests | 489 JVM tests per flavor, screenshot suite, lint clean apart from `OldTargetApi` |
| Privacy | no accounts, analytics, crash reporting or ads; no cloud AI; data out of Android's cloud backup; release builds fail on tracking libraries |

## 2. The brief against the code

**Keep** means it exists and is kept as it is; **extend** means it exists and the brief adds to it;
**new** means it doesn't exist yet.

| Brief | Status | What exists | What the brief adds |
|---|---|---|---|
| 2.1 Three layers | keep, extend | Deterministic `QuickCommandParser` before the model; typo-tolerant `FuzzyMatcher`; on-device Qwen3 only when needed; no cloud | Layer 2 as its own step: an app resolver that explains its ranking |
| 2.2 Pipeline | extend | `ChatAgent`: quick command or model, `ToolRouter` validation, confirmation cards, `ActionExecutor`, result verification and structured errors (1.12) | A `CommandPlanner` (several steps in one request) and an action registry with each action's rules |
| 2.3 Language and discovery | extend | Typos, aliases, Unicode names, "Did you mean" when unsure | Multi-step requests ("find Spotify, add it to favourites and put it in my Music folder"), "it" follow-ups, launcher actions by voice or text (favourites, folders, accent, theme, drawer, icons, names), ranking by match first, then favourites, recency and frequency, with the reasons shown |
| 2.4 Context and memory | keep | Memory with view, edit, delete, export, import and an off switch (1.12); context from time, routine, calendar and usage (1.13, 1.16, 1.21) with their own switches and permissions | Recent searches already optional (1.13). Nothing new |
| 2.5 Action registry | extend | Confirmation for changes, verification, timeouts, de-duplication (1.12); Settings panels for Wi-Fi, Bluetooth and others | One registry naming parameters, confirmation, success check and failure for every action, the new launcher actions included |
| 3 Command Center | new | Quick controls panel (1.15), command bar, dock, gestures | One panel by gesture: command bar, favourite and recent apps, clock, battery, Settings shortcuts and the launcher's editors, drag down to close |
| 4.1 Colours and themes | extend | 14 themes, theme editor with presets, accents, background, card, corner, type and density choices (1.18); wallpaper colours (Material You, Liquid Glass) | Seven presets (Midnight Neon, Aurora, Solar Pop, Cyber Violet, Frosted Glass, Creative Minimal, Fresh Mint), named accent swatches, gradient strength, contrast |
| 4.2 Textures | new | None | Eleven textures (grain, noise, frosted, mesh, grid, dots, paper, brushed metal, fabric, carbon, waves) with opacity, scale and tint, drawn from small cached tiles |
| 4.3 Home, drawer, studio | extend | Grid, rows, icon size and shape, labels, dock styles, home layouts and parts (1.8, 1.15, 1.19); six drawer styles (1.19, 1.22); profiles (1.14) | Favourites-first, recent and search-first drawer modes; page scroll effects; a Personalization Studio hub with undo and reset |
| 5 Motion | extend | Standard, Reduced and Minimal levels applied everywhere, Android's Remove animations followed (1.18, 1.22); clip-reveal app launch; finger-following drawer and panels; predictive back switched on | An Enhanced level; app launch styles (zoom, fade, slide up, from the icon, subtle, none); folders that open from their icon; effects paused in battery saver |
| 6.1 Clock Studio | extend | Classic, Stacked, Analog, Words and Slim faces, six fonts, battery under the clock (1.7); Clock widget (1.20) | Flip clock and more digital and analog faces; seconds, alignment, size, accent, background, shadow and a second time zone; live preview |
| 6.2 Battery Studio | extend | Battery widget and readings (1.10, 1.20) | Ring, bar, vertical, minimal and compact styles, thresholds, thickness, colours, a charging pulse |
| 6.3 Lock Screen Studio | new | "Choose wallpaper" opens Android's picker | Pick a picture, position it, add a tint or texture, preview with the clock and notification areas, apply to home, lock or both |
| 6.4 Widget library | keep | Clock, Battery, Ask AI, Up next, to-do, routine, system and AI widgets with an editor (1.16 to 1.20); Android widgets | Nothing new beyond the studios' styles |
| 7 Privacy, export | keep, extend | JSON, XML and Markdown profiles, encrypted backups, no network use beyond the three listed in CLAUDE.md | New settings added to profiles |
| 7 Performance | extend | Compose stability work, bounded caches, motion levels (1.22) | A low-power visual mode, textures and effects off in battery saver |

## 3. What Android doesn't allow

- **The lock screen itself.** An app can set the lock-screen *wallpaper* (WallpaperManager,
  `FLAG_LOCK`) but can't draw a clock, widgets or anything else on the system lock screen. The
  studio edits the wallpaper and previews where the phone's own clock and notifications will sit.
  The launcher never imitates a lock screen and never touches PIN, pattern, password,
  fingerprint or emergency calls.
- **The status bar** can't be changed, battery icon included.
- **Wi-Fi and Bluetooth** can't be switched by apps since Android 10; the launcher opens their
  Settings panels (as it does today).
- **App launch animations.** Android 12 and later animate a launch from the icon with their own
  launcher transition, which only system launchers can drive. The launcher asks for its chosen
  style through `ActivityOptions`; some phones use their own animation regardless.
- **Overlays.** The Command Center lives in the launcher's own window. No "display over other
  apps" permission and no accessibility service.
- **Battery health and charge cycles** are shown only where Android reports them (cycle count from
  Android 14); nothing is estimated.

## 4. Conflicts with earlier decisions

- **Glow.** "Midnight Neon: subtle glow" meets the owner's 1.23 request to remove glowing text,
  because it was unreadable. Glow is used only on outlines and surfaces, never on text.
- **Two columns in the app drawer.** The brief's example asks for two; the drawer allows 3 to 6.
  1.24 allows 2 for the grid styles.

## 5. Plan

One version per phase, each tested, with screenshots and a signed full APK, then committed.

| Phase | Version | Flag(s) | Content |
|---|---|---|---|
| 1 | (this page) | none | Audit and plan |
| 2 | 1.24 | `AI_ACTIONS` | Command planner, app resolver with reasons, action registry, launcher actions, follow-ups, two-column drawer |
| 3 | 1.25 | `THEME_PRESETS_2`, `TEXTURES` | Seven presets, accent swatches, gradient strength, contrast, textures |
| 4 | 1.26 | `COMMAND_CENTER`, `MOTION_ENGINE` | Command Center, app launch styles, folders from the icon, Enhanced motion, battery saver |
| 5 | 1.27 | `CLOCK_STUDIO`, `BATTERY_STUDIO`, `WIDGET_LIBRARY` | Clock and Battery studios, widget library |
| 6 | 1.28 | `WALLPAPER_STUDIO` | Wallpaper and lock-screen wallpaper editor (`SET_WALLPAPER` in the full manifest only) |
| 7 | 1.29 | `PERSONALIZATION_STUDIO` | The hub, undo and reset, saved looks with JSON and Markdown export, profiles carrying the new settings |
| 8 | 1.30 | `LOW_POWER_VISUALS` | Low-power visual mode, performance, accessibility, compatibility, release checks |

Each phase ends with a short report in the README's "What's new" and "Verification performed".

### Progress

- Phase 1 (audit and plan): done, this page.
- Phase 2 (1.24, `AI_ACTIONS`): done. `CommandPlanner` (clauses, "it", at most five steps, free
  text only last), `LauncherActionParser`, `AppResolver` (words first, use breaks ties, reasons,
  "which one?"), `ActionRegistry` (one spec per tool; decides what runs at once), `LookChanges`
  (checked, with an Undo request), `LauncherActionExecutor` (dock, folders, looks, Android settings
  screens). The drawer allows 2 columns. Not done from the brief's phase 2: a separate "local
  intelligence" layer that learns from use (the ranking uses the existing launch counts) and
  memory controls beyond 1.12's (they already cover view, edit, expiry and export).
- Phase 3 (1.25, `THEME_PRESETS_2`, `TEXTURES`): done. Seven presets mapped onto the existing
  themes (`ThemePreset.SECOND`), 13 named swatches (`AccentPalette.NAMED`), gradient strength,
  `ContrastLevel` (High: 7 to 1 for text on every surface, `StudioColors.withContrast`), bold type,
  eleven seamless procedural textures (`TextureTiles`, cached bitmaps in `TextureBrush`), and
  `Backdrops`, which caps each layer so no text drops below the contrast level. Drawn over the
  wallpaper on the home screen and behind every screen of the NavHost (`ScreenBackdrop`), except
  the chat, which keeps its own backgrounds. Chat requests for contrast and textures with Undo.
  Not done: top app bars stay opaque over the backdrop; turning effects down in battery saver is
  phase 8's low-power mode.
- Phase 4 (1.26, `COMMAND_CENTER`, `MOTION_ENGINE`; the plan's `LAUNCH_STYLES` became
  `MOTION_ENGINE`, which covers more than launches): done. `MotionRules` turns the level, the
  user's `MotionSettings`, the haptics switch and battery saver into one `MotionPlan`, which
  `MotionTokens` carries (speed scales durations and spring stiffness; Enhanced springs settle
  with one small overshoot and a deeper home recede). `LaunchStyle` picks the ActivityOptions
  (`launchOptions`: clip reveal, scale-up, three custom animations, none, or Android's own).
  `OriginPopup` is the floating card for folders and the Command Center: it opens out of the
  tapped icon's bounds (`FolderOrigin`), follows predictive Back (`PredictiveBackHandler`), closes
  on a tap outside, and the Command Center's follows a downward drag through nested scrolling.
  `CommandCenter` (domain) picks favourites, recents, matches and the shortcuts; the panel's view
  model reads the battery only while it is open. Back closes the Command Center, then a folder,
  then the drawer. Battery saver (`PowerManager`, watched live) plays Enhanced as Standard and
  stops haptics, blur and pulsing (a first part of phase 8's low-power mode). Not done from the
  brief's phase 4: "pinch to edit" and "gesture-based folders" (home editing stays on long-press,
  folders on drag and drop); page-slide styles for the home pager; the drawer's own Back is still
  a plain BackHandler (the drawer already follows the finger).
- Phase 5 (1.27, `CLOCK_STUDIO`, `BATTERY_STUDIO`, `WIDGET_LIBRARY`; the widget library was
  added to this phase from the brief's section 6.4): done. `ClockDesign` and `BatteryDesign`
  (domain, stored as one value each and left out while default) hold the studios' choices;
  `ClockRules`, `ClockZones` and `BatteryRules` decide what is shown (seconds and the charging glow
  only when `MotionTokens.pulses`, battery states from the user's thresholds, words only from what
  Android reports). `StudioClock` draws the ten new faces (digital Bold and Split, four analog
  dials, Flip, Gradient, Circular, Floating) on the home screen and in the Clock widget, and
  `BatteryStyles` the six new battery styles in every Battery widget. `ClockStudioScreen` is one
  screen with Clock and Battery tabs over the real wallpaper, editing a `ClockStudioDraft` with
  Apply, Discard and per-tab Reset. `WidgetLibrary` adds the Date (day, week strip, month), Apps
  (favourites, most used, recent), Quick actions and Search widgets. Not done from the brief's
  phase 5: a time-zone search over every zone (a list of 28 cities instead); a mechanical sound of
  the app's own (the flip uses Android's click); the clock and battery styles are global, not per
  widget; Android's standard app widgets are unchanged.
- Phase 6 (1.28, `WALLPAPER_STUDIO`): done. `WallpaperEdit` (domain, stored as JSON in the
  app's no-backup files) holds the framing, adjustments and lock-screen text; `WallpaperFraming`
  crops and pans, `WallpaperFilters` does brightness, colour, tint, blur, darker corners and the
  1.25 textures on plain pixel arrays, `WallpaperPalette` finds the main colours and an accent,
  `WallpaperAreas` and `WallpaperLegibility` name where the phone draws its clock, notifications
  and shortcuts and check readability there, and `WallpaperSupport` says what this phone allows.
  `WallpaperRenderer` draws the preview and the final wallpaper with the same steps;
  `WallpaperRepository` imports from the photo picker, keeps the current wallpaper for Restore
  when Android allows reading it, and sets home, lock or both with `WallpaperManager`.
  `WallpaperStudioScreen` has Picture, Adjust, Lock text and Colours pages over a home and lock
  preview with guides, labelled "Preview only". `SET_WALLPAPER` is in the full manifest only.
  Not done from the brief's section 6.3: moving or restyling the phone's own lock-screen clock or
  notifications (Android doesn't let apps); live or video wallpapers; a separate crop for the lock
  screen (both screens use one framing); parallax (the picture is set at the screen's size).
- Phase 7 (1.29, `PERSONALIZATION_STUDIO`): done. `PersonalSections` (domain) splits the look and
  behaviour settings into five sections (Appearance, Layout and gestures, Motion, Clocks and
  battery, AI behaviour) by settings path, and keeps privacy, data and phone-state settings
  outside them (a test checks every setting is in exactly one place). It captures, applies,
  resets and compares sections over the settings' JSON, one value at a time, so a damaged value
  keeps the current one. `PersonalHistory` records each change with only the values it changed,
  so Undo puts back that change alone (the last 20 are kept). `PersonalLooks` and `LooksCodec`
  save named looks of chosen sections and export or import them as JSON or Markdown (readable
  tables plus the JSON for import). `PersonalizationRepository` records changes from every screen
  (after a 1.5 s pause, so a slider drag is one entry), stores looks with the app's files and the
  history in no-backup storage, and does undo, reset and apply. `PersonalizationStudioScreen` is
  the hub: the current look with a mini preview, recent changes with Undo, the five sections with
  what is set, links to their editors and Reset, saved looks with previews, and a link to the
  1.14 profile backup. Profiles already carry every new setting (studio, motion, clock and
  battery designs). Not done from the brief's phase 7: the Wallpaper Studio's picture and edit
  are not part of looks or profiles (they stay with the studio); an undo history across app
  data such as the home screen, widgets or memories (they have their own undo or recovery
  snapshots).
- Phase 8 (1.30, `LOW_POWER_VISUALS`): done. `LowPowerRules` (domain) turns the 1.26
  battery-saver switch into a choice of Off, With battery saver (the default) and Always, and
  `MotionRules.plan` marks the plan as low-power. While it is on: Reduced motion (never more motion
  than chosen), fade launches, no haptics (the launcher's haptic feedback is silenced), no blur or
  wallpaper parallax, no theme gradient or texture, and no continuous effects (pulses, ticking
  seconds). Performance: the app's own Baseline Profile (`src/main/baseline-prof.txt`) covers
  start-up, home, theme, drawer, folders, Command Center and settings storage (about 2,400 methods
  in the release APK, checked with `profgen`); the engine countdown ticks only while visible
  (`repeatOnLifecycle`); drawer, Private space and folder lists give Compose content types.
  Checked again and already in place: debounced search, `WhileSubscribed(5000)` flows, the frame
  clock pausing when not visible, and start-up work off the main thread. Accessibility:
  `AccessibilityAuditTest` checks names and 48 dp touch areas on the four newest screens at 100%
  and 200% text. Compatibility: minSdk 29 to targetSdk 36 (compiled against 37.1) with lint's API
  checks clean. Not done: start-up timing on a device (Macrobenchmark needs a phone), so the plan
  claims no figures.
