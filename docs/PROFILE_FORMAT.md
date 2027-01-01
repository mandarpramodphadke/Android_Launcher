# AI Launcher profile format (schema 1)

A *user profile* is a file holding AI Launcher's settings and, if you choose, your data, so you
can move them to another phone, keep a copy, or go back to an earlier state. It is written and
read entirely on the phone (1.14, full version, flag `USER_PROFILE`). This page describes the file
for anyone who wants to read, check or generate one. How to use it in the app is in
[EXPORT_IMPORT.md](EXPORT_IMPORT.md).

Code: `domain/profile/` (schema, codec, encryption, validation, preview, verification),
`data/profile/` (reading and writing the phone's data, snapshots), `presentation/profile/`.

## Formats

| Format | Extension | Imports | Notes |
| --- | --- | --- | --- |
| JSON | `.json` | yes | The canonical form. Everything below is described in JSON. |
| XML | `.xml` | yes | The same tree as the JSON, element by element; converts back exactly. |
| Markdown | `.md` | no | A readable summary with tables, for people. |
| Encrypted | `.aiprofile` | yes | JSON or XML inside an AES-256-GCM envelope (below). |

Files larger than 20 MB are refused. The importer recognises a file by its content, not its
name: a JSON object with `metadata.format = "ailauncher-profile"`, an XML document whose root is
`<ailauncher-profile>`, an envelope with `format = "ailauncher-profile-encrypted"`, or an
encrypted backup from 1.2-1.13 (`format = "ailauncher-backup"`), which is converted to a profile.

## Top level

```json
{
  "metadata": {
    "application": "AI Launcher",
    "profile_name": "My phone",
    "schema_version": 1,
    "export_version": "1.14.0",
    "exported_at": "2026-12-01T10:00:00Z",
    "format": "ailauncher-profile",
    "categories": ["launcher", "appearance", "gestures"]
  },
  "categories": {
    "launcher": { },
    "appearance": { }
  }
}
```

- `schema_version` is the version of this format. A file with a newer schema than the app knows is
  refused with a message asking to update AI Launcher; an older one is migrated step by step
  (`ProfileMigrations`). Unknown fields are ignored, so a later app can add fields without
  breaking older readers.
- `export_version` is the AI Launcher version that wrote the file (information only).
- `exported_at` is UTC, ISO 8601.
- `categories` lists what the file holds; a category that wasn't exported is absent (not empty).

## Categories

Each category can be exported and imported on its own. Settings are objects of *setting name →
value*, using AI Launcher's own setting names; every setting belongs to exactly one category or
is deliberately left out (`ProfileSettingsMap`, checked by a test).

| Key | Label in the app | Holds | Default |
| --- | --- | --- | --- |
| `launcher` | Home screen and drawer | settings (from 1.19 the drawer's look as `drawerLook`); `pages`; `home_items`; `folders`; `apps` | on |
| `appearance` | Appearance | settings (theme, clock, fonts, blur, minimal mode, text colour; from 1.18 the theme editor's look as `studio`) | on |
| `gestures` | Gestures | settings (swipe down, double tap, two-finger swipe) | on |
| `ai_configuration` | AI settings | `settings` (assistant name, style, instructions, spoken replies) and `model` (context, threads, GPU, reply profile, model id) | on |
| `ai_memories` | Memories | list of memories | **off** |
| `assistant_history` | Assistant chats | list of messages | **off** |
| `productivity` | To-dos, planner and reminders | settings; `todos`; `planner`; `reminders` | on |
| `automation` | Smart Routines | list of routines | on |
| `app_organization` | App organisation | `categories` (per app) and `aliases` (nicknames) | on |
| `search_preferences` | Search | `settings`; `history` only when chosen | on |
| `privacy_preferences` | Privacy preferences | settings (digest, badges, memory, battery history, logs) | on |

Never in a profile: the AI model file, wallpapers and the chat background picture, Android's own
widgets (bound to one install), calendar ids, contacts, the notification digest, files, logs,
passwords or keys, and whether onboarding was done.

### `launcher`

```json
{
  "settings": { "gridColumns": 5, "iconPackPackage": "com.example.icons", "dockStyle": "PILL" },
  "pages": 2,
  "home_items": [
    { "type": "app", "page": 0, "x": 1, "y": 2, "span_x": 1, "span_y": 1, "app": "com.example.mail/.Main" },
    { "type": "folder", "page": 1, "x": 0, "y": 0, "span_x": 1, "span_y": 1, "folder": "Work" },
    { "type": "launcher_widget", "page": 0, "x": 0, "y": 0, "span_x": 4, "span_y": 2, "widget": "{…}" }
  ],
  "folders": [
    { "name": "Work", "description": "Mail and docs", "accent": "GREEN", "order": 0,
      "packages": ["com.example.mail"], "dock_position": null, "smart_rule": null }
  ],
  "apps": [
    { "app": "com.example.mail/.Main", "package": "com.example.mail", "custom_label": "Post", "hidden": false, "dock_position": 1 }
  ]
}
```

`app` is the activity (`package/activity`). A folder item refers to a folder by name. `apps` lists
only apps with a change (renamed, hidden or in the dock).

`widget` is the launcher widget as the home screen stores it: its kind, then its look after `~`
(1.17 and 1.20), then its to-do list after `:`, for example
`up_next~b=GLASS,d=EXPANDED,e=ACCENT,a=14B8A6`. Only options that differ from the default are
written, and a version that doesn't know an option skips it. A version before 1.20 leaves out
the widgets it doesn't know (Clock, Battery, Ask AI, Up next); from 1.20, a version without the
widget kit (the Play version for now) keeps them and shows "… isn't in this version".

### `ai_memories`

```json
[{ "text": "My sister's birthday is 3 May", "category": "PERSONAL", "importance": "HIGH",
   "created_at": 1764583200000, "updated_at": 1764583200000, "expires_at": null }]
```

Times are milliseconds since 1970 (UTC). AI Launcher keeps the newest 50 memories.

### `assistant_history`

```json
[{ "conversation": "default", "role": "user", "text": "hello", "at": 1764583200000 }]
```

Only finished user and assistant messages; tool calls and reasoning are left out.

### `productivity`

```json
{
  "settings": { "saveRemindersToCalendar": true },
  "todos": [{ "title": "Buy milk", "notes": null, "list": "Home", "priority": "high",
              "due": null, "completed": false, "created_at": 1764583200000, "completed_at": null }],
  "planner": [{ "date": "2026-12-02", "start": "09:30", "duration_minutes": 45, "title": "Deep work", "completed": false }],
  "reminders": [{ "title": "Call mum", "at": 1764669600000 }]
}
```

Since 1.16 the section can also hold the daily routine (absent in older files, ignored by older
versions):

```json
"day_routine": [{ "name": "Weekdays", "days": ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY"],
                  "remind": false,
                  "steps": [{ "title": "Gym", "kind": "EXERCISE", "start": "07:00", "duration_minutes": 60 }] }],
"day_routine_history": [{ "date": "2026-12-03", "schedule": "Weekdays", "total": 7, "done": 5 }]
```

On import, *Replace* swaps the schedules and history for the file's; *Merge* adds schedules only
for days that have none on the phone, and history only for days the phone doesn't have.

Since 1.38 (full version, `ROUTINE_HOLIDAYS`) it can also hold the routine's holidays, each with
its first and last day (inclusive) and an optional name:

```json
"day_routine_holidays": [{ "name": "Diwali", "from": "2026-11-08", "to": "2026-11-09" },
                         { "name": "", "from": "2027-01-26", "to": "2027-01-26" }]
```

*Replace* swaps the holidays for the file's; *Merge* adds those not already covered by one on the
phone. Holidays with unreadable dates, a last day before the first or more than 90 days are
skipped (with a warning in the preview); at most 100 are kept.

`priority` is `low`, `medium` or `high`. Only upcoming reminders made in AI Launcher (not those
in a calendar) are exported; past ones are skipped on import.

### `automation`

```json
[{ "name": "Work time", "enabled": true, "ask_first": true,
   "trigger": { "type": "time", "hour": 9, "minute": 0, "days": ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY"] },
   "actions": [{ "type": "open_folder", "folderName": "Work" }] }]
```

Triggers and actions use the same JSON as the app's routine store (see
[AUTOMATION.md](AUTOMATION.md)). **Imported routines always start switched off**, whatever
`enabled` says.

### `app_organization`

```json
{
  "categories": [{ "package": "com.example.mail", "category": "PRODUCTIVITY", "source": "USER" }],
  "aliases": [{ "alias": "post", "app": "com.example.mail/.Main" }]
}
```

### `search_preferences`

```json
{ "settings": { "searchHistory": true, "searchChats": true }, "history": ["weather", "mail"] }
```

`history` (newest first) is present only when you chose to include it. AI Launcher keeps 20.

## XML

The XML is the JSON tree written as elements, so it converts back exactly:

- each object member becomes an element named after its key, or `<entry key="…">` when the key
  isn't a valid XML name;
- each array item becomes an `<item>` element;
- every element has `type="object|array|string|number|boolean|null"`;
- characters XML 1.0 can't hold are written as `\uXXXX`, and a backslash as `\\`.

```xml
<?xml version="1.0" encoding="UTF-8"?>
<ailauncher-profile type="object" schema_version="1">
  <metadata type="object">
    <profile_name type="string">My phone</profile_name>
    <schema_version type="number">1</schema_version>
  </metadata>
</ailauncher-profile>
```

The reader refuses a `DOCTYPE` and doesn't resolve external entities (no XXE).

## Encryption

```json
{
  "format": "ailauncher-profile-encrypted",
  "version": 1,
  "payload_format": "json",
  "header": { "profile_name": "My phone", "exported_at": "2026-12-01T10:00:00Z", "schema_version": 1, "categories": ["launcher"] },
  "kdf": "PBKDF2WithHmacSHA256",
  "iterations": 600000,
  "cipher": "AES/GCM/NoPadding",
  "salt": "base64 (16 bytes)",
  "iv": "base64 (12 bytes)",
  "ciphertext": "base64 (ciphertext and 128-bit tag)"
}
```

- The key is PBKDF2-HMAC-SHA256 of the passphrase (256 bits, the given iterations, a random salt);
  the profile is encrypted with AES-256-GCM and a random 12-byte nonce.
- The header (shown before the passphrase is asked) is authenticated as GCM associated data,
  together with the format, version and payload format: changing any of them makes decryption
  fail, as does changing one bit of the ciphertext.
- Envelopes with other algorithms, or fewer than 100,000 or more than 5,000,000 iterations, are
  refused before any work.
- The passphrase (8 characters at least) is never stored; without it the file can't be opened.

## Import modes

| Mode | What happens |
| --- | --- |
| Merge | Keeps what is on the phone and adds what is new; duplicates (same text, title or name, ignoring case and spacing) are skipped. Settings in the file replace those on the phone. |
| Replace | The chosen categories on the phone are replaced by the file's. |
| Restore | Every category in the file replaces the phone's (used for snapshots). |

## Checks, safety and verification

1. **Validation** before anything changes: sizes and counts (for example at most 500 home items,
   500 memories, 20,000 chat messages, 5,000 to-dos), page numbers, grid positions, package and
   activity names, dates and times, routine triggers and actions, memories that look like
   passwords. An error makes that category unavailable; a warning means some records are skipped,
   and the preview says which.
2. **Preview**: per category, what it holds, what is already here, which settings would change
   ("appTheme: NEON → AMOLED"), apps that aren't installed, and notes.
3. **Recovery snapshot** of the whole current state, saved before the import (and before a
   reset), encrypted with a key kept in the Android Keystore, in the app's no-backup folder. The
   newest three are kept.
4. **Apply**: settings are worked out first, value by value (a bad value is skipped, not fatal),
   then the database changes run in one transaction and the settings in one write. Onboarding is
   never undone, permissions are never granted, routines start switched off, missing apps and an
   icon pack that isn't installed are skipped, and the model in use isn't switched to one that
   isn't downloaded.
5. **Verification**: the phone is read back and compared with the file. The report says per
   category *Imported*, *Partly imported* (what was skipped and why), *Skipped* or *Failed*.
6. **Rollback**: if anything fails, the database transaction is undone and the snapshot is
   restored, so the phone is as it was.
