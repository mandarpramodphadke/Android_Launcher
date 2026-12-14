# Design system (1.15 to 1.21)

AI Launcher 1.15 (full version first, flag `TECH_UI`) adds technical themes, home layouts,
dashboard widgets, quick controls, the Feature Hub and a four-step onboarding, built on a small
shared design system. 1.18 (flag `THEME_STUDIO`) turns that into design tokens, adds the four
signature themes and a live theme editor: see [Design tokens, signature themes and the theme
editor](#design-tokens-signature-themes-and-the-theme-editor-118). This page describes what is
implemented and the rules it follows.

## Principles

- Material 3, with every colour role set by hand per theme (no baseline purple leaking in).
- **Colour means state.** Green is good, amber is a warning, red is a problem, grey is off. Accent
  colours are for actions and titles, not decoration; no theme glows (Neon's clock glow, from 1.0, was removed in 1.23 with `READABLE_TEXT`).
- **Readable everywhere.** `ColorSchemeContrastTest` checks every theme and variant: text at least
  4.5:1 on every surface it can sit on, icons and outlines at least 3:1, and the dock and command
  bar text over both a black and a white wallpaper.
- **Nothing invented.** A reading the phone doesn't give is shown as "—", never estimated.
- **Advanced information on demand.** Widgets show a summary; tapping opens System info or the
  Model Lab for the details.
- **Reduce motion.** Settings ▸ Home screen & gestures ▸ Reduce motion, or Android's "Remove animations",
  shows the home screen without its entrance animation.
- Dark and light where the theme has both; AMOLED-friendly options (AMOLED, AMOLED Pro).

## Themes

Twelve themes. The six technical ones are new in 1.15; in a version without `TECH_UI` they fall
back to Classic (`effectiveTheme`).

| Theme | Light | Dark | Character |
| --- | --- | --- | --- |
| Cyber Tech | – | yes | Deep navy, teal for actions, sky blue and amber for state |
| System Monitor | yes | yes | Graphite; green, amber and red mean good, warning and problem |
| AI Core | yes | yes | Deep violet with lavender and cyan accents |
| Terminal | – | yes | Terminal green on near-black, every text style monospace |
| Graphite | yes | yes | Neutral greys with one calm blue accent |
| AMOLED Pro | – | yes | True black everywhere, dimmed text, one muted accent |

Code: `presentation/theme/ColorSchemes.kt` (`cyberTech()`, `systemMonitor()`, `aiCore()`,
`terminal()`, `graphite()`, `amoledPro()`), `Theme.kt` (`typographyFor`, `effectiveTheme`).

## Components

`presentation/components/TechComponents.kt`:

| Component | Use |
| --- | --- |
| `StatusLevel` (domain) and `StatusColors` | The five states and their colours, tuned for dark and light surfaces |
| `SystemStatusIndicator` | A coloured dot and a short label ("Loaded", "Not in this version yet") |
| `TechnicalMetricCard` | A titled reading with its unit, an optional bar and a caption, read out as one item by TalkBack |
| `TerminalLogPanel` | Monospace lines on a dark panel |
| `EmptyState`, `LoadingState`, `ErrorState` | Nothing yet, working, failed (with "Try again") |
| `ConfirmationDialog` | A question before something that can't be undone; red button when destructive |

In 1.15 the Feature Hub, quick controls, dashboard widgets and Privacy & data use the status
colours, `SystemStatusIndicator`, `EmptyState` and `ConfirmationDialog`; the metric card,
terminal panel and loading and error states are ready for the next screens.

Earlier shared pieces stay in use: `DashCard`, `CardSwitch`, `CardSegments`, `Footnote`,
`Sparkline`, `TimeChart` (System info) and `PassphraseDialog`, `LauncherSecureTextField`.

## Home layouts

Settings ▸ Home screen & gestures ▸ Home layout:

| Layout | Under the clock |
| --- | --- |
| Standard | Reminders and suggestions; page dots; swipe-up hint (as before) |
| Dashboard | Adds a live status line: battery, memory, free space and the AI model |
| Minimal (was Focus) | A larger clock and nothing else above the apps |
| Productivity (1.19) | Today: the routine's step now or next, the next plan block, alarm or reminder, open to-dos |
| Technical (1.19) | System readout: processor, memory, battery and storage as small monospace bars |

Each part (reminders and suggestions, status line, page dots, swipe-up hint, and from 1.19 Today
and System readout) can then be switched on or off; picking a layout again resets them. Stored as `homeLayout` and `homeParts` in
DataStore, and in the profile's Home screen category.

## Dashboard widgets

Long-press the home screen ▸ Widgets ▸ AI Launcher:

| Widget | Default size | Shows | Tap opens |
| --- | --- | --- | --- |
| System status | 4 × 2 (4 × 1 compact) | CPU clock load, RAM, battery, free storage, with bars in state colours | System info |
| AI status | 4 × 1 | Model name, loaded or not, speed of the last reply, CPU or GPU | Model Lab |
| Device health | 4 × 2 | Temperature, storage, memory and battery, worst first, with a headline | System info |

They read the same values as System info (`SystemInfoRepository.live`) every 5 seconds, and only
while one of them (or the status line) is on the home screen and the home screen is visible.
Thresholds (`SystemGlanceRules`): memory warning at 85% and problem at 93%; storage at 85% and
95%; battery at 20% and 10% (fine while charging); temperature warm at 40 °C and hot at 45 °C or
Android's thermal status moderate or worse.

## Quick controls

From a gesture (Settings ▸ Gestures ▸ "Quick controls"), the home screen's menu, Settings or the
Feature Hub. Flashlight and Do Not Disturb switch directly (Do Not Disturb asks for access the
first time); Internet, volume, Bluetooth, display and battery saver open Android's own panels or
pages, because Android doesn't let apps switch them. AI Launcher's own switches: minimal home,
dark theme (themes with a light variant), and loading or freeing the AI model. No new permission.

## Feature Hub

Settings ▸ Feature Hub (or the home screen's menu ▸ All features, or search "features"): every
feature, by area, whether this version has it, what it needs from Android, and an Open button.
The catalogue is `domain/ui/FeatureCatalog.kt`; `FeatureCatalogTest` checks that every flag it
names is a real BuildConfig field.

## Onboarding

Four steps: welcome; pick a look (theme, light or dark, home layout); privacy (no account, the
assistant on the phone, nothing in cloud backup, notifications left alone; assistant memory and
the technical log switches); ready (the model download next, importing a profile later). The
version without `TECH_UI` keeps the single welcome page.

## Screenshots

`ThemeScreenshotTest` renders the home screen in every theme, plus the 1.15 screens: the
Dashboard layout (Cyber Tech), dashboard widgets on a light wallpaper (System Monitor), Focus
(Graphite), the Feature Hub (AI Core), quick controls (Terminal) and two onboarding steps.

## Widget styles (1.17)

`presentation/home/WidgetStyles.kt`. Each AI Launcher widget keeps its own `WidgetStyle` (corners:
rounded 24 dp, slightly rounded 10 dp, square; background: theme, glass, colour with opacity,
none), stored with the widget in `home_items.launcherWidget` as `kind~s=SQUARE,b=COLOR,c=1E3A5F,o=90:list`
(old values without `~` read as the default style). `StyledWidgetFrame` draws it and, for
anything but the theme's surface, gives the content a colour scheme whose text is white or near
black — whichever has more contrast on a chosen colour, or the wallpaper's text colour on glass,
see-through colours and none — and keeps the accent only where it reaches 3:1. `WidgetLookTest`
checks text (4.5:1) and accent (3:1) on every swatch in every theme.

## Design tokens, signature themes and the theme editor (1.18)

Full version first, flag `THEME_STUDIO`. Without it the app looks exactly as in 1.17.

### Tokens

`presentation/theme/DesignTokens.kt`, read through `LauncherTheme.tokens` (a CompositionLocal set
by `AiLauncherTheme`):

| Token | Values | Changed by |
| --- | --- | --- |
| Spacing | 2, 4, 8, 12, 16, 24, 32 dp (`xxs` to `xxl`) | Density: compact ×0.75, comfortable ×1, spacious ×1.25 |
| Radii | 4, 8, 12, 16, 24 dp (`xs` to `xl`); Material shapes 4, 8, 12, 16, 28 dp | Corners: sharp ×0.25, soft ×0.6, rounded ×1, rounder ×1.4 |
| Motion | short, medium, long: 120, 220, 360 ms (Standard); 90, 140, 200 ms without movement (Reduced); none (Minimal) | Animation setting, Reduce motion, Android's "Remove animations" (the calmest one wins) |
| Elevation | 0, 1, 3, 6 dp | |
| Hairline | 1 dp | |
| Cards | filled, outlined, elevated, glass | Card style |
| Type | standard, editorial (serif titles), technical (monospace labels), terminal (all monospace), condensed | Typography |

Shared pieces built on them (`presentation/components/DesignComponents.kt`): `LauncherCard` (the
card style at three emphasis levels), `SectionHeading` (follows the type style: uppercase
monospace for technical, a serif title for editorial), `Hairline` and `TokenGap`. System info,
the dashboard, the Feature Hub, the daily routine, the metric card and Settings' section titles
use them; 31 hard-coded corner sizes in 12 screens now use the radius tokens, so a theme's corner
style reaches the whole app. The motion tokens are in place, but in 1.18 only the home screen's
entrance animation follows the animation level (Reduced and Minimal skip it); the app's other
animations move onto the tokens in 1.22. Panels over the wallpaper (drawer, dock, search results, instant
results) take their opacity from the theme.

### Signature themes

| Theme | Light | Dark | Look |
| --- | --- | --- | --- |
| Cyber Minimal (was Cyber Tech) | yes (new) | yes, the default | Graphite, cyan for actions, electric blue and lime; outlined cards, soft corners, technical type |
| Liquid Glass (new) | yes | yes | See-through layers over the wallpaper with fine edges; wallpaper accents on Android 12 and later; rounder corners |
| Studio (new) | yes | yes | Warm paper or charcoal, clay accent, serif titles, spacious |
| System Terminal (was Terminal) | yes (new, green on paper) | yes, the default | Terminal green, outlined cards, sharp corners, all monospace, compact |

Cyber Minimal and System Terminal stay dark when Light or dark is set to System; pick Light to
see their light version.

Liquid Glass is honest glass: Android only lets a launcher show the wallpaper, not blur it, so
screens and panels are see-through with a veil just strong enough for text (`StudioColors.minVeil`
finds the lowest veil that keeps 4.5:1 over a black, a white and a grey wallpaper; the default
adds 6% to that). Menus, dialogs and sheets stay solid.

### Theme editor

Settings ▸ Appearance ▸ Theme editor, the Feature Hub, or search "theme editor". A live preview
(a home screen and an app screen over a sample wallpaper) sits above the controls and redraws
with every change; nothing is saved until **Apply**, and **Discard** or Back (which asks) leaves
the current look untouched.

- **Presets:** Cyber Minimal, Liquid Glass, Studio, System Terminal, Midnight (true black, deep
  background, outlined cards), Paper (Studio with a sepia accent, outlined, light) and Wallpaper
  (Material You). A preset sets the theme and look but keeps your animation choice.
- **Theme and Light or dark**, as in Settings.
- **Accent and second accent:** 12 swatches or any hex colour, or the theme's own.
- **Background:** the theme's, tinted with the accent, or deep (black in dark, white in light).
- **Panel opacity:** 40–100%, for the drawer, dock and search panels (never below what keeps text
  readable).
- **Cards, corners, typography and density:** each "Theme's (…)" by default, or a fixed choice.
  Typography chips are written in their own font.
- **Icons:** icon style, and shape and size where `ICON_CUSTOMIZATION` is on.
- **Animation:** Standard, Reduced or Minimal. Reduced or Minimal also turns on Reduce motion, and
  switching Reduce motion in Settings sets Reduced or Standard here.
- **Reset look** returns every look setting to the theme's own (the theme, light or dark, icons
  and animation stay).

**Contrast guarantees.** `StudioColors` nudges each custom accent lighter or darker until accent
text reaches 4.5:1 on the screen and on cards, and 3:1 on raised surfaces; the second accent
reaches 3:1 on the screen. Text on an accent is always pure black or white
(at least 4.58:1 on any colour). Tinted and deep backgrounds re-check every text colour.
`StudioColorsTest` checks all 12 swatches in every theme, extreme custom colours, every
background style, glass over any wallpaper and the panel opacity floor.

**Storage.** One DataStore key, `theme_studio`, holding JSON (`ThemeStudio`): empty fields mean
"the theme's own", and the key is removed when everything is the default. Unknown or broken values
fall back to the default (`SettingsPreferencesTest`). Exported profiles carry it as `studio` in
the Appearance category ([PROFILE_FORMAT.md](PROFILE_FORMAT.md)).

### Screenshots

`ThemeScreenshotTest` adds, for each signature theme in dark and light, System info over a
wallpaper and the routine history; a custom accent with a deep background and sharp corners; the
editor in Studio (with the Liquid Glass preset picked) and in Cyber Minimal; and the Liquid Glass
home screen on a light wallpaper.

## Home layouts and drawer styles (1.19)

Full version first (flag `DRAWER_STYLES`). Without the flag the Productivity and Technical layouts
and their parts are not offered, and a profile that names them shows Standard
(`LauncherSettings.homeLayoutIn` and `visibleHomeParts(extended)`).

### Home layouts

- The layout choice shows a sketch of the chosen layout (`HomeLayoutPreview`): clock size, the
  parts under the clock, two rows of icons, page dots, the hint and the dock. With more than three
  layouts the choice is a row of chips instead of segments; onboarding uses the same control.
- **Today** (`AgendaStrip`): a row of chips, most immediate first. The routine's step now ("until"
  its end) or next, or "All N steps done"; the next planner block; the next alarm or reminder
  ("tomorrow" or the weekday when it isn't today); open and urgent to-dos. With nothing planned it
  says so and opens the planner. The daily routine is only read when it is on and the part shows.
- **System readout** (`SystemReadout`): CPU, RAM, BAT (+ while charging) and DISK with 3 dp bars,
  "—" for what Android doesn't report. One description for TalkBack. It uses the dashboard
  widgets' readings (every 5 seconds, only while the home screen shows).
- Productivity and Technical use a 64 sp clock so the parts fit above the first row of icons.

### Drawer styles

| Style | Shows | Columns | Tabs |
| --- | --- | --- | --- |
| Classic grid | Icons with names, A to Z with letter headings | 4 (3–6) | yes |
| Compact grid | 44 dp icons and names | 5 (3–6) | yes |
| List | One row per app, with its category | — | yes |
| Category cards | Two columns of cards (Suggested, folders, categories), a 2 × 2 preview and "+N"; the title opens a card to full width | 4 inside an open card | no |
| Smart | Suggested, Recently used (3 days), New this week, folder chips, then all apps A to Z | 4 (3–6) | no |
| Minimal text | Names only, large and light, no icons | — | yes |

- `DrawerLook` (domain) holds the style, columns (null follows the style), names under icons, the
  order (A to Z, most used, recently used, newest), tabs and the letter index (only with A to Z).
  It is stored as JSON under `drawer_look`. When the look says no more than the older grid-or-list
  and four-or-five-column settings, nothing extra is stored. Those older settings are kept in step
  (`withDrawerLook`); when only they change (the Play version's grid/list button, a profile from
  before 1.19), they win.
- `DrawerArrangement` (domain, unit-tested) sorts and builds the Smart sections: stable sorts (ties
  stay A to Z), recently used within 3 days once per app, and newly installed within 7 days,
  leaving out the phone's own apps. More than 20 "new" apps means a restore, so the section stays
  hidden.
- The drawer's top bar has a style button (the style's icon) with the six styles and **More
  options**, which opens Settings ▸ App drawer ▸ Drawer style. That page shows the user's own drawer
  in the chosen look, scaled to 72%, as a live preview that can't be touched, above the
  options.
- All cards use `LauncherCard` and the theme's tokens, so the styles follow the four signature
  themes and the theme editor.

### Screenshots

`ThemeScreenshotTest` adds 13 for 1.19: each drawer style in a different theme, the Drawer style
page dark and light, Productivity on dark and light wallpapers, Technical in Cyber Minimal and
System Terminal, and the layout sketches.

## Widget kit and widget editor (1.20)

Full version first, flag `WIDGET_KIT`. Without it, launcher widgets look and behave as in 1.19
(and with `WIDGET_STYLES` alone, only corners and background apply), and a Clock, Battery, Ask AI
or Up next widget from a profile shows "… isn't in this version" instead of failing.

### Widgets and groups

`LauncherWidgetKind` has a `group` (Productivity, AI, System, Daily) for the widget picker's
headings and "apply to the group", and `kit` marks the four widgets that came with 1.20.

| Widget | Group | Default / smallest | What it shows | Data |
|---|---|---|---|---|
| To-do list, Today, Add a to-do, Daily routine | Productivity | as before | as before | as before |
| Up next | Productivity | 4 × 2 / 2 × 1 | routine step now, next plan block, alarm or reminder, open to-dos; Expanded adds the routine's next step and progress | `agendaItems` (the Today part's list) |
| AI status, Ask AI | AI | 4 × 1 / 3 × 1 | Ask AI: a bar to the assistant; Standard 2 and Expanded 3 suggested questions | the assistant's name only |
| System status, Device health, Battery | System | Battery 2 × 1 / 2 × 1 | charge, charging, saver; Standard adds temperature and health; Expanded the thermal state | `SystemGlance` (one shared reading) |
| Clock | Daily | 4 × 1 / 2 × 1 | time, date; the next alarm or reminder where there's room | the home screen's minute clock and `UpcomingEvent` |

Nothing polls on its own. The Battery widget joins `readsSystem`, so the readings run only while
the home screen shows and one of System status, Device health or Battery is placed (the same
5-second readings as 1.15). The clock uses the home screen's minute tick. Missing readings are
left out ("Temperature not reported"), never estimated.

### Densities

`domain/home/WidgetSizing.kt` (pure, `WidgetSizingTest`). Each widget measures the space inside
its frame and resolves its density:

| Space inside the widget | Most it can show |
|---|---|
| under 56 dp high or 110 dp wide | Minimal: one line with an icon |
| under 140 dp high (one home row) | Compact: the essentials, no title |
| under 250 dp high (two rows) | Standard: title and the usual details |
| 250 dp high or more | Expanded: everything there is room for |

- **Auto** takes that, but Expanded only when the widget is also 260 dp wide (a tall 2 × 3 stays
  Standard).
- A **chosen** density steps down to what fits, never up: Expanded in one row draws as Compact,
  Minimal stays Minimal at any size.
- The resolved density reaches the widget's content through `LocalWidgetSpec`, together with
  "show title", "show icons" and "show graphs". Titles show only from Standard up.

### Look

`WidgetStyle` adds to 1.17's corners, background, colour and opacity:

| Option | Values | Stored as |
|---|---|---|
| Density | Auto, Minimal, Compact, Standard, Expanded | `d=` |
| Border | None, Hairline (the content's text colour at 25–35 %), Accent (1.5 dp) | `e=` |
| Padding | Tight (0 / 0 dp), Normal (4 / 0), Roomy (4 / 8): gap to the cell, then inside | `p=` |
| Text size | Small 0.9×, Normal, Large 1.15× (every text style) | `t=` |
| Accent | the theme's, or any RGB | `a=RRGGBB` |
| Show | title, icons, graphs and bars | `h=0`, `i=0`, `g=0` |

Only values that differ from the default are written, so a widget left alone keeps the 1.17
form, and unknown keys are skipped. The accent becomes the widget's `primary` after
`StudioColors.readable(…, 3.0)` against whatever is behind the text (the colour, the glass's
wallpaper ink, or the theme's surface); `WidgetKitTest` checks every swatch on light, dark and
mid-tone grounds.

### Editor

`presentation/home/WidgetEditor.kt`: a full-screen dialog (long-press ▸ the palette button, now
read "Edit widget").

- **Previews**: the widget at its smallest, usual and a large size (`WidgetSizing.previewSpans`),
  laid out at the home grid's real cell size and scaled down to fit, so each resolves the density
  it really would. The caption under each says which ("4 × 2 · Standard"). Previews are drawn
  over a wallpaper-like gradient so glass and none read correctly, ignore touches, and are one
  TalkBack line each.
- **Options**, in order: Layout, Corners, Background (with swatches, any hex colour and opacity
  for Colour), Border, Padding, Text size, Accent, Show.
- **Apply** (this widget), **Apply to…** (all widgets of its group, or all launcher widgets;
  `WidgetStyling.targets`, apps and Android widgets are never touched) and **Reset**.

### Screenshots

`ThemeScreenshotTest` adds 7 for 1.20: Ask AI and Up next (Material You), a full page with Clock,
Battery, Today, an accented System status and Device health (Classic light), Up next and System
status at Minimal, Compact and Expanded (Cyber Minimal, System Terminal), glass with accent
borders and large text (Liquid Glass), and the editor dark and light (with the colour options).

## Daily assistant cards (1.21)

Full version first, flag `DAILY_ASSISTANT`. Without it the chat, its quick commands and its cards
are as in 1.20.

### Where the answers come from

| Request | Quick command | Worked out by | Card (`display.kind`) |
|---|---|---|---|
| "What should I do next?" | `plan_next_step` | `DailyAssistant.nextStep` | `timeline` |
| "Prepare work mode" | `prepare_work_mode` | `DailyAssistant.workPlan` | `work_mode`, then a `toggle_setting` confirm card |
| "Why is my phone slow?" | `get_system_health` (overview) | `HealthReport` (1.12) | `device` |

- `domain/assistant/DailyAssistant.kt` is pure Kotlin: the day (`DayInputs`: routine, calendar
  events, planner blocks, reminders, next alarm, open to-dos) in, the answer out. Tests check every
  suggestion against its inputs (`DailyAssistantTest`).
- `domain/assistant/AssistantCards.kt` turns an answer into the card's payload (`display`, never
  sent to the model: to-do ids, app component keys, timeline items) and a compact summary for
  the model (`data`, read when the user asks a follow-up question).
- `data/actions/DailyAssistantToolExecutor.kt` reads the day on the phone; nothing leaves it.
- The two new tools are quick commands only. `ToolDefinitions` doesn't list them, so the system
  prompt and its KV prefix cache are unchanged. `ToolRouter` routes them, so a confirmed or
  replayed call runs the same way. `ToolCommand.answersItself` keeps the model asleep after them.

### Next step rules

1. An event on now, then a planner block on now: "You're in … until …" and what comes after.
2. A routine step on now that isn't for working (Wake up, Exercise, Meal, Break, Bed): that step.
3. Free time of at least 15 minutes (`MIN_FREE_FOR_TASK`) before the next item, or before 21:00
   with nothing next: a to-do, chosen overdue first, then due today, then high priority, then
   the one waiting longest (low priority last, and never one due on a later day).
4. The next item within 15 minutes (`SOON_MINUTES`): get ready for it.
5. Otherwise the next item and the free time until it, or "Nothing needs you right now".

The timeline shows what is on now and what is still ahead (at most 6), with now and next marked.
Done and missed items are left out; missed routine steps are counted under it.

### Work mode rules

- Apps: up to 3 of the most launched visible Productivity apps, then Communication apps, at most 4
  (a fourth Productivity app when there is no Communication app).
- To-dos: on a list whose name says work (Work, Office, Job, Project, Clients), high priority, or
  due today, overdue first; at most 5.
- Focus: the event or planner block on now, else the next one today.
- Do Not Disturb: when Android says it is off, the agent adds a `toggle_setting` card under the
  plan, waiting for **Confirm** like any action. When on, the card says so; when Android doesn't
  say, nothing is offered.

### Cards

- **Timeline**: the reason under the headline, the suggested to-do in a tonal row with why, free
  time and routine progress in one line, then "Rest of today": time, a dot on a line (filled in
  the accent colour for now and next), the title and its source with an icon (Calendar,
  Planner, Routine, Reminder, Alarm). Buttons: Focus 25 min (sends "Set a timer for 25 minutes",
  which comes back as a timer card to confirm), To-dos, Planner. Focus is an outlined button (a
  tonal fill matched the card in some themes), and compact padding keeps the three on one line
  on a phone. The dot column has a fixed width, so titles line up whether the dot is the larger
  "now" dot or not.
- **Work mode**: the routine's work step (on now) above the next meeting, four app buttons (icon
  and label, role Button, "Open Docs"), the work to-dos with High marked, and Focus 25 min and
  To-dos.
- **Device**: each reading as a label and value row, the problems with a warning icon, a check
  line when all is well, and up to 3 tips.
- Every timeline row and reading is read by TalkBack as one line ("Next, 11:00 AM to 12:00 PM,
  Design review, Calendar"). Spacing uses the spacing tokens.

### Chat

- **Copy** (under each model reply) and **Write this answer again** (under the last one) sit
  next to Report. Regenerate removes the last answer and asks again from the same history
  (`ChatAgent.regenerate`). It is offered only when the reply came from the model, isn't
  streaming, and nothing in it changed the phone (`ChatAgent.canRegenerate`).
- The suggestion chips above the message box become the daily ones.
- Saved memories show "Saved Tue 1 Dec · edited … · Used when it's relevant" (what, why, and
  what it does to answers) under the category and expiry.

`ThemeScreenshotTest` adds 3 for 1.21: the next-step timeline (Material You dark), work mode with
the Do Not Disturb confirm card (Classic light), and the phone health card with copy and
regenerate under the follow-up answer (Cyber Minimal).

## Settings sections, motion and dashboard insights (1.22)

Full version first: flags `SETTINGS_SECTIONS`, `MOTION_SYSTEM` and `DASHBOARD_INSIGHTS`. The drawer
options at the end are part of `DRAWER_STYLES`. Without a flag, that part is as in 1.21.

### Settings sections and search (`SETTINGS_SECTIONS`)

- `domain/ui/SettingsCatalog.kt` (pure Kotlin) lists every setting once: an id, its section, its
  title, search keywords and an optional group heading inside the section. `SettingsCatalogTest`
  checks there are 14 sections and that ids are unique.
- `SettingsScreen` registers each setting's composable under its id (`SettingBlocks`), with the same
  conditions as before, so a setting for a feature that is off is never registered, and a section
  with nothing registered is not listed. With the flag off, the blocks are drawn in the 1.21 order
  with the 1.21 headings.
- The first page is a search field, the default-launcher prompt when needed, then the sections:
  icon in a tonal circle, title, and a summary that leads with the current choice where there is
  one (Appearance, Home screen, App drawer, On-device AI).
- Search rules: every word typed must match the start of a word in the title (10 points), a
  keyword (5) or the section's title (2). A trailing "s" is ignored ("widgets" finds "widget").
  The whole phrase at the start of a title scores 40, inside it 20, at the start of a keyword 10.
  Ties keep page order. Results are grouped under their section, with working controls.
- Back closes a section first, then clears the search, then leaves Settings.

### Motion levels (`MOTION_SYSTEM`)

`LauncherTheme.motion` returns the level's `MotionTokens` (null without the flag, and each place
then keeps its 1.21 animation). The level is the calmest of: the theme editor's choice, the Reduce
motion switch and Android's "Remove animations", which is now observed (`ContentObserver`), so
changing it applies while the launcher runs.

| | Standard | Reduced | Minimal |
|---|---|---|---|
| Durations (short, medium, long) | 120, 220, 360 ms | 90, 140, 200 ms | 0 |
| Movement (`spatial`) | spring, damping 1 (no bounce), stiffness medium-low | 140 ms tween | snap |
| Screens (`screenEnter`/`screenExit`) | slide from the end edge and fade | fade | none |
| Home behind a screen (`homeExit`/`homeEnter`) | fade and scale to 96% | fade | none |
| Appearing in place (`enterFade`) | short fade | short fade | none |
| Unfolding (`unfold`/`fold`) | fade and grow | fade | none |
| Pulsing indicators (`pulses`) | yes | yes | no |

Where it applies: the nav host (every screen, the chat and the home screen), the app drawer
(settle after a drag, open, close, Home press), the assistant and System info panels (Standard
keeps their tuned spring, also without bounce), the command bar's shared-bounds morph into the
chat box, the unlock entrance, icon and folder lift, the blur behind sheets, home search results
and clipboard chip, the drawer's letter bubble, chat suggestions and thinking panel, the system
prompt preview, expanding dashboard cards and chat bubbles (`animateContentSize(motionResize())`),
and the engine status dot. `theme/Motion.kt` has the helpers that fall back to Compose's defaults
without the flag. `MotionTokensTest` checks that no level bounces, that Reduced never moves, and
that Minimal snaps and has no transitions.

### Dashboard insights (`DASHBOARD_INSIGHTS`)

Rules in `domain/system/DashboardInsights.kt` (pure; `DashboardInsightsTest`). A missing reading
gives null, and null is shown as "Not measured yet" or "Not available on this phone", never 0.

| Metric | Good | Notice | Warning | Critical |
|---|---|---|---|---|
| Memory (`MemoryPressure`) | Normal | Moderate | High pressure | Critical |
| Processor (clock load) | Light load (< 60%) | Busy (60–84%) | Working hard (85%+) | – |
| Temperature (Android level, battery °C; the worse counts) | Cool | Warm (level 1+, 40 °C+) | Hot (level 3+, 45 °C+) | Too hot (level 4+, 50 °C+) |
| Battery (unplugged) | Good (> 30%), Charging or Full when plugged | Getting low (≤ 30%) | Low (≤ 15%) | Almost empty (≤ 5%) |
| Storage (free) | Plenty of space (20%+) | Filling up (< 20%) | Low on space (< 10%) | Almost full (< 5%) |
| AI writing speed | Fast (8+ tokens/s) | Usable (4–8) | Slow (< 4) | – |

- Colours: Good on secondary container, Notice on tertiary container, Warning on error container,
  Critical on error. The label is always written out, so the colour is never the only signal.
  Under the overview rings the status is a word with a small dot in the same colour.
- Trend (`Trends.of`): the average of the newest third of the graph against the oldest third;
  at least 6 readings; a margin of 5 points (2 for memory, which moves slowly). Shown as "↑
  Rising", "→ Steady" or "↓ Falling" beside the status, with "Trend: Rising" for TalkBack.
- Details: a details card with more than six rows shows five and "Show all N", unfolding at the
  motion level.
- AI performance page: from the engine's own `InferenceSnapshot` and `EngineState`, combined in
  `SystemInfoViewModel` only while System info is on screen. Writing speed is the live speed while
  writing, else the last reply's; a reply that wrote nothing has no speed (its stats would say 0).
  Prompt speed counts only the tokens not reused from the cache. Tips come from the existing
  `InferenceAdvice`.
- Per-core graphs: a core whose current speed the phone doesn't report adds no point (it added 0
  before). An offline core still adds 0, which is true.

### App drawer options (`DRAWER_STYLES`, 1.22)

New `DrawerLook` fields, stored in the same JSON as the 1.19 look, so settings and profiles from
before 1.22 read with the defaults (`SettingsPreferencesTest.roundTripsTheDrawerOptionsOf122`):

| Field | Choices | Default | Where |
|---|---|---|---|
| `suggestions` | 3 to 6 | 5 | The view model asks the ranker for that many; the row keeps that many slots |
| `labelWeight` | Theme's, Regular, Medium, Bold | Theme's | `LocalLabelWeight` around the drawer; grid labels and list names read it |
| `opacity` | Theme's, 100, 85, 70, 55% | Theme's | The drawer's surface and the strip below it; the theme's readability floor still applies |
| `opening` | Slide up, Fade in | Slide up | Fade keeps the drawer in place and fades it with the finger; it sits off screen when closed, so it never takes a touch |
