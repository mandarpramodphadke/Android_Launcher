# AI Launcher 2.0 overhaul: repository audit

Phase 1 of the visual, UX and intelligence overhaul (December 2026), written before any change. It
describes the code as it is at 1.17.0, not as the README describes it. Progress against this audit
is kept in [OVERHAUL_PROGRESS.md](OVERHAUL_PROGRESS.md).

## 1. Current architecture

- One Gradle module (`:app`), two flavors: `full` (com.ailauncher) and `play`
  (io.github.mandarpramodphadke.aura). New features are gated by BuildConfig flags, `true` in full and
  `false` in play until the owner has tried them (28 feature flags so far).
- Clean layering, enforced by review: `domain/` (pure Kotlin, 60+ files, no `android.*`), `data/`
  (Room, DataStore, PackageManager, UsageStats, MediaStore, CalendarContract, llama.cpp through JNI)
  and `presentation/` (Jetpack Compose, Material 3, Hilt ViewModels, type-safe Navigation).
- Room database version 10 with nine tested migrations (`DatabaseMigrationTest`). Settings live in
  DataStore as one serialized `LauncherSettings` plus `ModelConfig`.
- AI: Qwen3 GGUF models run in llama.cpp (CPU, optional Vulkan). `ChatAgent` builds the prompt
  (`Qwen3PromptBuilder`, prefix KV cache kept stable by `SystemPrompts`), parses tool calls
  (`ModelOutputParser`), routes them (`ToolRouter`, `ArgumentGrounding`), checks them (`ToolChecks`:
  timeouts, retry, de-duplication, confirmation, structured errors) and runs them through
  `ActionExecutor` implementations in `data/actions`. Deterministic quick commands
  (`QuickCommandParser`) bypass the model for simple requests.
- Memory (`domain/memory`): categories, importance, expiry, duplicate and conflict detection, and
  relevance-based selection (only matching memories go into a prompt).
- Home: a `HorizontalPager` of pages holding apps, folders, Android widgets and launcher widgets
  (Compose, drawn by the launcher itself), with drag and drop, a dock and an AI command bar.
- Profile export/import (JSON, XML, Markdown; optional encryption; validation and preview).

## 2. Functionality that must be preserved

Everything listed in the README's feature sections works on the owner's phone or is waiting for
their confirmation: themes and looks, gestures (swipe up/down, double tap, two-finger swipe), dock
and grid options, icon packs and shapes, folders and smart folders, private space, notification
digest, to-do and planner, calendars and calendar links, daily routine with its contribution grid,
Smart Routines, universal search, System info dashboard, Android Lab, Log Center, Model Lab, Feature
Hub, profile export/import, and all AI tools with their existing names and arguments.

## 3. UI and UX weaknesses

| Area | Finding |
|---|---|
| Themes | 12 colour themes, but only colours change. Corners, card treatment, type and spacing are the same in every theme, so "Terminal" and "Studio-like" looks cannot be expressed. |
| Theme choice | Look settings are spread over Appearance, Home and Drawer. There is no editor that shows the result before it is applied, and no accent colour of your own. |
| App drawer | Two layouts (grid, list) and three tabs. Columns are 4 or 5 only; icon size, labels and background come from the home settings; no sorting by use, install date or recency; no compact or text-only style; category view is a flat list. |
| Home layouts | Standard, Dashboard and Focus differ only in what appears under the clock. There is no productivity or technical arrangement. |
| Widgets | Eight launcher widgets with one style model (1.17). Each widget adapts only by height thresholds; there is no choice of density, no border or padding option, and styles apply to one or all, not to a group. No clock, battery or AI prompt widget. |
| Assistant | The assistant cannot see the daily routine, so "what should I do next?" ignores it. No copy or regenerate on replies. No "work mode". |
| Settings | One long scrolling page with 11 sections. No search inside settings (universal search finds a few settings pages). |
| Motion | Reduce motion is on/off only. |

## 4. Visual inconsistencies (measured)

- 13 different corner radii in `presentation/` (2, 3, 6, 8, 10, 12, 14, 16, 18, 20, 22, 24, 28 dp).
- Paddings include odd one-off values (3, 5, 6, 10, 14 dp) next to the 4/8/12/16/24 rhythm.
- 7 different animation durations (160 to 600 ms) and 7 separate springs, defined where used.
- Colours are mostly central (`ColorSchemes.kt` holds 248 of 633 literals); the rest are widget and
  folder palettes, which is acceptable, but `FolderTile` and `TechComponents` carry their own.
- Cards: `Surface`, `Card`, `ElevatedCard` and hand-drawn boxes are all used for the same role.

## 5. Performance

- Good already: lazy grids and lists with stable keys, `WhileSubscribed` flows, the clock ticks once a
  minute, dashboard widgets read live values only while visible, the model unloads after idle
  minutes, KV cache reuse across turns.
- To watch: `LauncherHomeScreen.kt` (1 179 lines) and `HomeContent.kt` (886) recompose large trees
  when settings change; `LauncherStyle` is one object, so any look change recomposes everything
  that reads it (acceptable: look changes are rare). Blur (`Modifier.blur`, Android 12+) is applied
  to overlays only. No continuous polling outside visible dashboard widgets.
- No benchmark module exists; performance checks are unit tests of the pure rules plus screenshot
  tests. Adding a Macrobenchmark module would need a device, which this build environment lacks.

## 6. Missing capabilities (against the overhaul brief)

1. Design tokens for spacing, radius, elevation and motion; theme-dependent shapes and type.
2. Liquid Glass and Studio themes; light variants of the cyber and terminal themes.
3. A live theme editor with presets, accents, corners, card style, type, density and motion.
4. Productivity and Technical home layouts.
5. Drawer styles: compact grid, categorized cards, smart drawer, text-only; drawer sorting and
   customization with a preview.
6. Widget density variants, more editor options, group styling, clock/battery/AI prompt widgets.
7. Routine-aware "what next", a work mode, copy and regenerate in chat.
8. Searchable, regrouped settings; three motion levels.

## 7. Implementation phases

| Version | Phase | Content |
|---|---|---|
| 1.18 | 1 and 2 | This audit; design tokens; Cyber Minimal, Liquid Glass, Studio, System Terminal; live theme editor (`THEME_STUDIO`) |
| 1.19 | 3 | Productivity and Technical home layouts; six drawer styles and drawer customization (`DRAWER_STYLES`) |
| 1.20 | 4 | Widget densities and adaptive layouts, extended widget editor, new widgets (`WIDGET_KIT`) |
| 1.21 | 5 | Assistant: what next, work mode, routine awareness, copy and regenerate (`DAILY_ASSISTANT`) |
| 1.22 | 6 and 7 | Dashboard trends, motion levels, searchable settings, performance and privacy checks |

Each phase ends with unit tests on both flavors, lint, screenshot review, a signed full APK and the
privacy checks (`verifyFullReleaseNoTracking`, `verifyPlayReleaseNoTracking`, `verifyPlayReleasePlayPolicy`).
