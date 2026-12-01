# Smart Routines and universal search

Version 1.13, full version first (flags `SMART_ROUTINES` and `UNIVERSAL_SEARCH`, `true` in `full`,
`false` in `play`). Everything described here runs on the phone; nothing is sent anywhere.

## Smart Routines

A routine has **one trigger** and **one to five actions**. Open it from Settings ▸ Automation ▸
Smart Routines (or search for "routines").

### Triggers

| Trigger | How it is detected | Limits |
|---|---|---|
| Time, on chosen days | `AlarmManager`: exact when Android allows it (the app may already, for reminders), otherwise inexact | Doze can delay an inexact alarm by a few minutes |
| Battery below a level | `ACTION_BATTERY_CHANGED`, registered only while such a routine is on | Fires once when the level is crossed while not charging, not when the app starts with the battery already low |
| Charger plugged in or out | `ACTION_POWER_CONNECTED` / `DISCONNECTED`, registered only while needed | Once a minute at most |
| Headphones, Bluetooth audio, car | `AudioManager.registerAudioDeviceCallback` (no permission); a car is car mode or a Bluetooth name such as "Car" or a car maker's name | Bluetooth devices that aren't audio (watches, keyboards) aren't seen; this needs no Bluetooth permission |
| Minutes before a calendar event | The next event that isn't all-day in the phone's calendars (with calendar access), re-checked every 6 hours | Events added later are seen at the next check, when the app starts, or when a routine changes |
| An app opened from AI Launcher | The launcher's own app launches | Android doesn't tell apps when another app opens otherwise |
| Only when I run it | Run now | |

Battery, charger and audio triggers use receivers registered at run time. A home app's process
normally stays running; if Android stops it, those triggers wait until AI Launcher starts again.
Time and calendar alarms survive that (they are system alarms) and are re-armed at every start.

### Actions

| Action | Background? | Notes |
|---|---|---|
| Open a folder, open an app, show today's agenda, open battery saver settings | Needs AI Launcher on screen | Android blocks starting activities from the background, so the routine arrives as a notification to tap |
| Suggest apps of a category | Yes | Shown as chips on the home screen for 30 minutes, and first in the drawer's suggestions |
| Minimal home screen on or off | Yes | An AI Launcher setting |
| Do Not Disturb on or off | Yes, with Do Not Disturb access | The state is read back afterwards; the routine says if Android didn't change it |
| A reminder notification | Yes | Needs notifications allowed |

Android doesn't let apps switch Wi-Fi, mobile data, battery saver or airplane mode, so routines
don't offer those.

### Asking first

*Ask first* is on by default (and in every template). The routine then posts a notification with
**Run** and **Skip** instead of acting; **Run** opens AI Launcher and runs it there. Without
notification permission it can't ask, and the history says so. **Run now** in the list always
runs straight away. Routines never run something imported or suggested without the user saving
it first.

### History

Each run is recorded with the time, what triggered it, the outcome (Done, Partly done, Asked
first, Sent as a notification, Skipped, Didn't run) and a short technical detail. The newest 200
are kept in the database; *Clear history* deletes them. The Log Center gets the routine's id, the
outcome and the trigger type, never its name or text.

### Storage

Database version 9 (`Migration8To9`, new tables only): `routines` (name, on/off, trigger and
actions as versioned JSON, ask first, dates) and `routine_runs`. Triggers and actions are stored as
`{"type": "time", "hour": 9, …}`; a row with a type this version doesn't know is skipped, not
deleted.

### Templates

Work time (09:00 on weekdays → open the Work folder), In the car (→ suggest travel apps),
Headphones in (→ suggest media apps), Low battery (below 20% → battery saver settings), Bedtime
(22:30 → minimal home and Do Not Disturb), Before meetings (10 minutes before → agenda).

## Universal search

Type in the home command bar and tap **Search everything for "…"**, or search for anything on the
search page.

### Sources

| Source | When | How |
|---|---|---|
| Sums and unit conversions | Always | `QuickAnswers` |
| Apps | Always | The app list (names, custom names, aliases) |
| Contacts | With contacts permission | The contacts provider |
| To-dos, planner blocks, reminders | Always | Room |
| Files, documents, downloads | With file access, 3+ letters | MediaStore |
| Assistant chats | Unless turned off, 3+ letters | Room (`LIKE`, with the user's wildcards escaped) |
| Memories | Unless turned off | Room |
| AI Launcher settings | Always | A fixed index of pages and the words people use for them |
| Phone settings pages | Always | `SettingsShortcuts` |
| Notification digest | When the digest is on and this isn't turned off | The last 7 days it kept |

Sources are read live when the user searches (after a 180 ms pause in typing), in parallel, with
2.5 seconds each at most; nothing is copied into a separate index.

### Ranking

`QueryClassifier` tells sums, phone numbers, questions ("how do I…", "…?") and commands ("set an
alarm…") from plain searches. `SearchScoring` scores each result from 0 to 1 with the launcher's
fuzzy matcher (exact, prefix, word start, inside, initials, letters in order, one typo for long
words; whole words for long texts like chat messages), adds up to 0.1 for things from the last
week, weighs kinds (answers, apps and contacts first) and keeps the best four of each kind in
*All*, so ten files can't hide the one app. Phone numbers put contacts first; questions and
commands offer **Ask the assistant**.

### History and suggestions

*Remember searches* is off by default. When on, the last 20 searches are kept in the `search_history`
table; each can be removed, and turning the option off deletes them all.

Contextual suggestions are worked out when the drawer or the search page opens (never polled):
a routine's suggestion, the car, headphones, a calendar event within 30 minutes, or the battery at
15% or less while not charging. The drawer's row then reads "Suggested · In the car" with the
matching apps first.
