# Design system and technical UI (1.15)

AI Launcher 1.15 (full version first, flag `TECH_UI`) adds technical themes, home layouts,
dashboard widgets, quick controls, the Feature Hub and a four-step onboarding, built on a small
shared design system. This page describes what is implemented and the rules it follows.

## Principles

- Material 3, with every colour role set by hand per theme (no baseline purple leaking in).
- **Colour means state.** Green is good, amber is a warning, red is a problem, grey is off. Accent
  colours are for actions and titles, not decoration; no theme glows except Neon (1.0).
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
| Focus | A larger clock and nothing else above the apps |

Each part (reminders and suggestions, status line, page dots, swipe-up hint) can then be switched
on or off; picking a layout again resets them. Stored as `homeLayout` and `homeParts` in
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
