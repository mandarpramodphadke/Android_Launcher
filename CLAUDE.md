# AI Launcher: working notes for Claude

Android home-screen launcher with an on-device Qwen3 assistant (Kotlin, Jetpack Compose, Hilt,
Room, llama.cpp through JNI). One code base, two product flavors:

- `full`: installed directly from an APK, application ID `com.ailauncher`. The owner's main app.
- `play`: the Google Play version, application ID `io.github.mandarpramodphadke.aura` (permanent).

README.md describes the app; docs/PLAY_RELEASE.md describes the Play version and its policy work.

## Workflow agreed with the owner: the full app first

- Build every new feature or change in the `full` app first, and give the owner a signed full
  release APK to try on their phone.
- A feature reaches the `play` app only after both:
  1. the owner confirms it works on their phone, and
  2. it has been checked against Google Play policy: permissions, the Data safety form, user data
     leaving the device, AI-generated content rules.
- If Google Play doesn't allow a feature, it stays full-only. Tell the owner why, and what change
  would make it allowed.
- Gate a new feature with a BuildConfig flag declared in both flavors in `app/build.gradle.kts`:
  `true` in `full`, `false` in `play`, like `BROAD_FILE_ACCESS` and `NOTIFICATION_CONTROLS`. When it
  graduates, set it to `true` for `play` (or remove the flag).
- A new permission goes in `src/main/AndroidManifest.xml` only if Play allows it for this app.
  Otherwise, also remove it in `src/play/AndroidManifest.xml`. Manifest additions for a full-only
  feature (such as the icon pack `<queries>`) go in `src/full/AndroidManifest.xml`.
- `verifyPlayReleasePlayPolicy` must keep passing. Never weaken it to get a build through.
- Build the Play bundle (`bundlePlayRelease`) only when the owner asks, or when a feature graduates.

## Signing

- Release builds are signed with the owner's key, `ai-launcher-upload-key-2026.jks` (alias
  `ai-launcher`), with its password note `README-signing-key.txt`. It was made on 24 December 2026
  for 1.32.0, after the first key (`ai-launcher-upload-key.jks`, used up to 1.31) was lost, so
  1.32.0 had to be installed fresh. It is also the Play upload key. It is not in the repository and
  must never be committed.
- Ask the owner to upload the key and its password note before building a release APK. An APK
  signed with any other key will not install over their app. Check the signer before sending an
  APK: its certificate SHA-256 must be
  `e43571bf87264ea400bf12e0a816cd06f9aa4ecc32f8b4f39228b1b425312c10`.
- Pass the key through git-ignored `local.properties`: `release.store.file`,
  `release.store.password`, `release.key.alias` and `release.key.password`.

## Rules to keep

- `domain/` has no `android.*` imports. Android APIs live in `data/`, Compose in `presentation/`.
- Inference is 100% on-device. User data never goes over the network; the only exceptions are the
  model download, an AI-reply report that the user chooses to send, and downloading calendars from
  links the user added.
- No accounts, Firebase, Google Play services, analytics, crash-reporting or ad SDKs, in either
  flavor (removed in 1.9). `verifyFullReleaseNoTracking` and `verifyPlayReleaseNoTracking` fail a
  release build if one appears; never weaken them. App data stays out of Android's cloud backup
  (`data_extraction_rules.xml`, `backup_rules.xml`; `BackupRulesTest`).
- Log Center (`AppLog`): log technical facts only (timings, counts, tool names, error types). Never
  log prompts, replies, contacts, notification text, memories, calendar names or links, or file
  names; `LogText.safe` is a safety net, not permission.
- Keep `SystemPrompts` free of timestamps (the prefix KV cache depends on it) and keep existing tool
  names and arguments.
- Keep lint clean apart from `OldTargetApi`, and keep zero Kotlin compiler warnings.

## Build and check

```bash
./gradlew :app:testFullDebugUnitTest :app:testPlayDebugUnitTest
```

```bash
./gradlew :app:lintFullDebug :app:lintPlayDebug
```

```bash
./gradlew :app:assembleFullRelease
```

```bash
./gradlew :app:bundlePlayRelease
```

- The native build (llama.cpp and the arm64 Vulkan backend) needs the NDK. It fetches the pinned
  Vulkan-Headers and SPIRV-Headers at configure time, unless `vulkan.headers.dir` and
  `spirv.headers.dir` point to local checkouts.
- After UI changes, re-run `ThemeScreenshotTest` and look at `app/build/outputs/screenshots/`.

## Open items

- Full-only until the owner has tried them on their phone: `TODO_WIDGETS`, `HOME_DRAG_AND_DROP`,
  `SMART_FOLDERS` (1.4), `SYSTEM_INFO` (1.5), `CHAT_PANELS`, `CHAT_CUSTOMIZATION` and
  `MORE_CALENDARS` (1.6), `BETTER_ANSWERS` (1.6.1), `ICON_CUSTOMIZATION`, `CLOCK_STYLES`,
  `BLUR_EFFECTS`, `MEDIA_CONTROLS` and `INSTANT_SEARCH` (1.7), `ASSISTANT_MEMORY`, `SPOKEN_REPLIES`,
  `CUSTOM_GESTURES` and `DOCK_AND_GRID` (1.8), `NOTIFICATION_CONTROLS` (1.9), `SYSTEM_DASHBOARD`
  (1.10), `DEVELOPER_MODE` (1.11), `AI_CORE` (1.12), `SMART_ROUTINES` and `UNIVERSAL_SEARCH`
  (1.13), `USER_PROFILE` (1.14), `TECH_UI` (1.15), `DAILY_ROUTINE` (1.16), `WIDGET_STYLES` (1.17),
  `THEME_STUDIO` (1.18), `DRAWER_STYLES` (1.19), `WIDGET_KIT` (1.20), `DAILY_ASSISTANT` (1.21),
  `SETTINGS_SECTIONS`, `MOTION_SYSTEM` and `DASHBOARD_INSIGHTS` (1.22), `READABLE_TEXT` (1.23),
  `AI_ACTIONS` (1.24), `THEME_PRESETS_2` and `TEXTURES` (1.25), `COMMAND_CENTER` and
  `MOTION_ENGINE` (1.26), `CLOCK_STUDIO`, `BATTERY_STUDIO` and `WIDGET_LIBRARY` (1.27), `WALLPAPER_STUDIO` (1.28),
  `PERSONALIZATION_STUDIO` (1.29),
  `LOW_POWER_VISUALS` (1.30), `PRIVATE_FILES` and `APP_CLONES` (1.32; 1.31's `PHONE_SPACES` was
  removed), `ROUTINE_ASSISTANT` (1.34; 1.35 adds "organize my routine", 1.36 follow-ups such as "what about
  weekends"), `DETAILED_CATEGORIES` (1.35), `CHAT_CONTEXT` (1.36), `CUSTOM_MODELS` (1.37), `ROUTINE_HOLIDAYS` (1.38);
  table in docs/PLAY_RELEASE.md. Their policy check passed: no device identifiers, and no new
  permission except `SET_WALLPAPER` (1.28, normal, in `src/full/AndroidManifest.xml` until it graduates).
  `APP_CLONES` adds `REQUEST_INSTALL_PACKAGES`, a signature permission and a profile-owner admin
  in `src/full/AndroidManifest.xml`; Play restricts both, so it stays full-only (see
  docs/PLAY_RELEASE.md for what would change that). The only new network use is downloading a calendar from a link the user added
  (described in the privacy policy).
- Graduated to `play` (flag `true` in both flavors): `WORK_APPS` (1.33.0, after the owner's phone
  test with a Company Portal work profile).
- Before the first Play submission, set `report.form.url` (Google Form, see docs/report-form.md).
  Until then, AI-reply reports open an email draft, which leaves the app.
