# AI Launcher 2.0 overhaul: progress

Tracks the visual, UX and intelligence overhaul against [OVERHAUL_AUDIT.md](OVERHAUL_AUDIT.md).
Everything here is in the full app only until the owner has tried it on their phone.

Status: **done** (built, tested, in a signed APK), **partial** (some of it done, the rest listed),
**pending** (not started).

| Phase | Version | Status | Notes |
|---|---|---|---|
| 1. Repository audit | 1.18 | done | [OVERHAUL_AUDIT.md](OVERHAUL_AUDIT.md) |
| 2. Design system and theme editor | 1.18 | done | Tokens, Cyber Minimal, Liquid Glass, Studio, System Terminal (dark and light), theme editor with presets and live preview, motion levels; [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md#design-tokens-signature-themes-and-the-theme-editor-118) |
| 3. Home layouts and app drawer | 1.19 | partial | Done: Productivity and Technical layouts (Today, System readout), layout sketches; Classic grid, Compact grid, List, Category cards, Smart and Minimal text drawer styles; Drawer style page with live preview, columns, names, order, tabs and letter index ([DESIGN_SYSTEM.md](DESIGN_SYSTEM.md#home-layouts-and-drawer-styles-119)). The drawer follows the shared icon size, label size and font (Home screen settings), panel opacity, corners and type (theme editor). Not yet: a drawer-only background and opacity, the number of suggestions, category order, label weight and a choice of drawer animation (backlog for 1.22). |
| 4. Widget ecosystem | 1.20 | partial | Done: Clock, Battery, Ask AI (assistant shortcut and suggested questions) and Up next (routine, plan, alarm, to-dos) widgets next to the to-do, Today, quick add, routine, system status, device health and AI status widgets; groups (Productivity, AI, System, Daily); Auto, Minimal, Compact, Standard and Expanded densities with size rules and step-down; widget editor with previews at three sizes, corners, background (theme, glass, colour, none), colour and opacity, border, padding, text size, accent, show title/icons/graphs; apply to one widget, its group or all; missing readings left out; no polling of its own ([DESIGN_SYSTEM.md](DESIGN_SYSTEM.md#widget-kit-and-widget-editor-120)). The widget picker lists them under their group. Not yet: music and calendar widgets (both exist as home parts), network, inference-performance, recent activity, suggestions, voice and reminder widgets. Weather is left out: there's no on-device source. |
| 5. Daily AI assistant | 1.21 | pending | |
| 6. Technical dashboard | 1.22 | pending | |
| 7. Performance and quality | 1.22 | pending | |
