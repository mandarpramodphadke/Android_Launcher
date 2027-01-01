# AI Launcher

An offline-first Android home-screen launcher with a private on-device assistant. **Qwen3**
(0.6B, 1.7B or 4B, GGUF Q4_K_M) runs locally through **llama.cpp** via JNI, on the CPU or
optionally the GPU (Vulkan). It sorts your apps into smart categories, sets alarms, timers and
reminders, opens apps and folders, manages your to-dos and day plan, finds large or forgotten
files, spots unused apps, summarizes notifications, calls and messages contacts, and answers
questions. Inference never uses the network, and no user data is ever sent anywhere.

Built with Kotlin, Jetpack Compose (Material 3), MVVM + Clean Architecture, Hilt, Room, DataStore,
WorkManager, Navigation Compose and Coil. No account, no Google Play services, no analytics.

---

## Contents

1. [What's new in 1.38: holidays in the Daily routine](#whats-new-in-138-holidays-in-the-daily-routine)
1. [What's new in 1.37: import other GGUF models, checked first](#whats-new-in-137-import-other-gguf-models-checked-first)
1. [What's new in 1.36: follow-up questions keep the conversation](#whats-new-in-136-follow-up-questions-keep-the-conversation)
1. [What's new in 1.35: 91 app categories, and "organize my routine"](#whats-new-in-135-91-app-categories-and-organize-my-routine)
1. [What's new in 1.34: change your Daily routine by asking Aura](#whats-new-in-134-change-your-daily-routine-by-asking-aura)
1. [What's new in 1.33: work apps in the app drawer](#whats-new-in-133-work-apps-in-the-app-drawer)
1. [What's new in 1.32: Private Space with clones and private files](#whats-new-in-132-private-space-with-clones-and-private-files)
1. [What's new in 1.30: the low-power look, faster start-up and an accessibility check](#whats-new-in-130-the-low-power-look-faster-start-up-and-an-accessibility-check)
1. [What's new in 1.29: the Personalization Studio](#whats-new-in-129-the-personalization-studio)
1. [What's new in 1.28: the Wallpaper & Lock Screen Studio](#whats-new-in-128-the-wallpaper--lock-screen-studio)
1. [What's new in 1.27: Clock Studio, Battery Studio and the widget library](#whats-new-in-127-clock-studio-battery-studio-and-the-widget-library)
1. [What's new in 1.26: the Command Center, app launch styles and motion](#whats-new-in-126-the-command-center-app-launch-styles-and-motion)
1. [What's new in 1.25: theme presets, gradients, textures and high contrast](#whats-new-in-125-theme-presets-gradients-textures-and-high-contrast)
1. [What's new in 1.24: requests of several steps, and launcher actions in chat](#whats-new-in-124-requests-of-several-steps-and-launcher-actions-in-chat)
1. [What's new in 1.23: readable home text, the empty-page tip and a clear glass chat](#whats-new-in-123-readable-home-text-the-empty-page-tip-and-a-clear-glass-chat)
1. [What's new in 1.22: dashboard insights, motion levels and settings search](#whats-new-in-122-dashboard-insights-motion-levels-and-settings-search)
1. [What's new in 1.21: the daily assistant](#whats-new-in-121-the-daily-assistant)
1. [What's new in 1.20: the widget kit and the widget editor](#whats-new-in-120-the-widget-kit-and-the-widget-editor)
1. [What's new in 1.19: home layouts and app drawer styles](#whats-new-in-119-home-layouts-and-app-drawer-styles)
1. [What's new in 1.18: design system, signature themes and the theme editor](#whats-new-in-118-design-system-signature-themes-and-the-theme-editor)
1. [What's new in 1.17: widget styles and the routine timeline](#whats-new-in-117-widget-styles-and-the-routine-timeline)
1. [What's new in 1.16: daily routine](#whats-new-in-116-daily-routine)
1. [What's new in 1.15: technical themes, dashboard widgets, quick controls, Feature Hub](#whats-new-in-115-technical-themes-dashboard-widgets-quick-controls-feature-hub)
1. [What's new in 1.14: your profile, and Privacy & data](#whats-new-in-114-your-profile-and-privacy--data)
1. [What's new in 1.13: Smart Routines and universal search](#whats-new-in-113-smart-routines-and-universal-search)
1. [What's new in 1.12: AI core (memory, troubleshooting, Model Lab)](#whats-new-in-112-ai-core-memory-troubleshooting-model-lab)
1. [What's new in 1.11: Android Lab (Developer Mode)](#whats-new-in-111-android-lab-developer-mode)
1. [What's new in 1.10: the device dashboard](#whats-new-in-110-the-device-dashboard)
1. [What's new in 1.9: privacy first, no account](#whats-new-in-19-privacy-first-no-account)
1. [What's new in 1.8: memory, spoken replies, gestures, dock and grid](#whats-new-in-18-memory-spoken-replies-gestures-dock-and-grid)
1. [What's new in 1.7: icon packs, clock styles, blur, music and instant search](#whats-new-in-17-icon-packs-clock-styles-blur-music-and-instant-search)
1. [What's new in 1.6.1: better answers to general questions](#whats-new-in-161-better-answers-to-general-questions)
1. [What's new in 1.6: sliding panels, chat customization, more calendars](#whats-new-in-16-sliding-panels-chat-customization-more-calendars)
1. [What's new in 1.5: System info](#whats-new-in-15-system-info)
1. [What's new in 1.4: to-do widgets and smart folders](#whats-new-in-14-to-do-widgets-and-smart-folders)
1. [What's new in 1.3: Google Play version](#whats-new-in-13-google-play-version)
1. [What's new in 1.2](#whats-new-in-12)
1. [Features](#features)
2. [Architecture](#architecture)
3. [Getting started](#getting-started)
4. [The on-device AI engine](#the-on-device-ai-engine)
5. [Tools & prompting](#tools--prompting)
6. [Permissions](#permissions)
7. [Testing](#testing)
8. [Verification performed](#verification-performed)
9. [Known limitations](#known-limitations)
10. [Deliverables map](#deliverables-map)

---

## What's new in 1.38: holidays in the Daily routine

Full version first (flag `ROUTINE_HOLIDAYS`). A day off used to count as a day with the whole
routine missed, and the reminders still rang.

- **On a holiday the routine is blank:** no steps to tick off, no reminders, and the day doesn't
  break your streak (it counts like a day with no routine). What you ticked before a day became a
  holiday is kept, and comes back if you remove the holiday.
- **Daily routine ▸ Holidays:** add one day or several (a date range from the calendar, or Today
  and Tomorrow in one tap), with an optional name such as Diwali. Upcoming holidays are listed
  with how far off they are; past ones fold away. Tap one to change or delete it. Up to 100
  holidays, each up to 90 days long.
- **Today tab:** on a holiday it says so ("Holiday today: Diwali") with **It's not a holiday**;
  on other days a holiday in the coming week is mentioned, and **Mark today as a holiday** is at
  the bottom of the list.
- **History:** holiday squares have their own colour in the grid (with a legend), and a tapped
  holiday day says "Holiday: Diwali".
- **Home widget:** the routine widget says "Holiday today: Diwali. Nothing in your routine."
- **Ask Aura:** "tomorrow is a holiday", "mark Friday as a holiday", "add a holiday on 26 January
  for Republic Day", "I'm on leave from 24 to 28 December", "holidays next week", "take Monday
  off", "remove the holiday on Friday", "tomorrow isn't a holiday", "show my holidays". These are
  worked out on the phone; adding or removing one shows a card to confirm, then the result with
  Undo. Removing days from the middle of a longer holiday splits it in two. "What's my routine on
  Friday?" answers that Friday is a holiday. Questions such as "is 26 January a holiday?" still go
  to the model as before, and holiday requests no longer ask to read the calendar.
- **Profiles:** exported and imported with the Daily routine (`day_routine_holidays`).
- **Nothing leaves the phone. Permissions:** none. The database moves to version 11 (a new
  holidays table; nothing else changes).
- **Installing 1.38.0 (full version):** it updates over 1.37.0 (same key).

---

## What's new in 1.37: import other GGUF models, checked first

Full version first (flag `CUSTOM_MODELS`). An imported model used to be written to as Qwen3
whatever it was, and the import button showed only when the chosen model wasn't downloaded.

- **Import is always there:** Settings ▸ On-device AI ▸ Model has **Import a .gguf file** under
  the model list.
- **The file is checked before it is copied.** Its header (the first few megabytes) is read and
  shown: name, architecture, size in parameters, quantization, file size, chat format and trained
  context, with checks for the chat format, this phone's RAM, free storage, the quantization and
  a short context. Warnings leave the choice to you (**Import anyway**). LoRA adapters, the picture
  part of vision models (`mmproj`), embedding models and files with no architecture can't be
  imported, nor a file that doesn't fit in storage.
- **Each model chats in its own format.** The format comes from the chat template inside the file,
  detected the way llama.cpp detects it: **Qwen3**, **ChatML** (Qwen2.5, SmolLM2 …),
  **Llama 3**, **Gemma**, **Phi-3**, **Phi-4** and **DeepSeek** (R1 distills). Prompts are written
  byte for byte as llama.cpp writes them for that format, checked against llama.cpp's own code.
  Other formats (Mistral, Llama 2 …) are written as ChatML and get a warning.
- **Phone actions work best with Qwen.** Other models get the same tools, described the Qwen way;
  they use them less reliably, but alarms, timers, reminders, opening apps and the other common
  requests still work, because the phone handles those itself. Thinking mode is Qwen3's only;
  DeepSeek models always think.
- **The model card shows what it is:** "Llama 3.2 1B Instruct · Q4_K_M", with "Llama 3 format ·
  1.2B · Q4_K_M · phone actions limited". The details are kept beside the file
  (`<file>.gguf.json`); files imported before 1.37 are read once, in the background.
- **Safetensors** (Hugging Face's training format) can't run on the phone. Convert them on a
  computer with llama.cpp (`convert_hf_to_gguf.py`, then `llama-quantize … Q4_K_M`), or download a
  GGUF version from Hugging Face. A 1–4B model at Q4_K_M suits most phones.
- **Nothing leaves the phone:** the file is read from where you picked it and copied into the
  launcher. **Permissions:** none.
- **Installing 1.37.0 (full version):** it updates over 1.36.0 (same key).

---

## What's new in 1.36: follow-up questions keep the conversation

Full version first (flag `CHAT_CONTEXT`; routine follow-ups are part of `ROUTINE_ASSISTANT`).
After "See my routine and check if anything is missing", a follow-up such as "what about
weekends" used to be answered as if it were the first question. The earlier question and its
routine had been left out of the prompt to make room for the reply: the space was worked out by
a rough guess (characters ÷ 3) that took the fixed part of the prompt for about 3,100 tokens when
it is 2,500, and counted a routine's times for fewer tokens than they are.

- **Routine follow-ups are worked out on the phone:** right after a routine card, "what about
  weekends", "and Saturday?", "same for the weekend", "weekends too" or "and tomorrow?" do the
  same thing (show, organize, add, move or remove) for those days. Anything else goes to the model
  as before. "See my routine and check if anything is missing" is now read as "organize".
- **The last five questions always go to the model** with their answers, and up to four more
  until the next fold. The newest one stays as it was (with a routine's steps, or a long answer),
  so "is lunch long enough there?" or "make it shorter" work. Older ones are compacted: answers
  cut to their start, a tool's result to its message, and no time line.
- **After that, older questions are compacted, five at a time,** into one line each ("Q: … → A:
  …", up to ten lines), before the oldest whole question. Folding five at a time keeps each prompt
  the start of the next one, so the model's prompt cache still holds it and answers start as fast.
- **The size is counted, not guessed:** the model counts the fixed part of the prompt (system
  prompt and tools) once, and the rest is estimated from its letters, digits and other characters
  so that it never comes out below the real count. If it doesn't all fit, answers are shortened
  first, then fewer lines are kept, and only on a 2,048-token context fewer than five questions.
- **Thinking mode** now keeps earlier questions too: a quarter of the context is left for thinking
  and the answer instead of half.
- **Nothing extra runs:** compacting needs no model run (no extra battery), and nothing leaves the
  phone. **Permissions:** none.
- **Installing 1.36.0 (full version):** it updates over 1.35.0 (same key).

---

## What's new in 1.35: 91 app categories, and "organize my routine"

Full version first (flags `DETAILED_CATEGORIES` and `ROUTINE_ASSISTANT`).

**App categories.** Most apps used to land in Productivity: Android's own "productivity" label was
taken as final, and there were only 13 groups. The AI Smart tab now uses the owner's list of 91
categories (AI & Assistants, Office & Productivity, Games, Chat & Messaging, Social Media … Exam
Prep & Flashcards, Document Printing), in that order, showing only the ones that have apps.

- **How apps are sorted:** a table of more than 700 well-known apps (global and Indian: WhatsApp, Gmail,
  Drive, PhonePe, Swiggy, Zerodha, Company Portal …) is certain; then keyword rules on the app's
  name ("PDF Scanner", "Metro Rail", "Expense Tracker"); then the on-device model, eight apps at a
  time, for the rest. Android's own label is only a last guess (a declared game stays a game).
- **First start after updating:** the drawer sorts every app again once, in the background. Apps
  you moved yourself stay where you put them (a 13-group choice becomes the closest detailed one).
- **Move an app:** long-press → Category now lists all 91, with a search box.
- **Everything else keeps working:** suggestions, smart folders, routines and search still see the
  13 broad groups; each detailed category belongs to one of them. Backups and profile exports
  carry the detailed names; older ones still import.

**Organize my routine.** "Update my routine if anything is missing", "organize my routine", "fix
the overlaps in my routine", "organize my weekday routine from 6:30 am to 10:30 pm".

- **The day runs from wake-up to bedtime:** the routine's Wake up and Bed steps, or the times you
  give. If there are none, Aura asks "What time does your day start and end?" with three answers to
  tap; typing "6 am to 11 pm" works too.
- **Regular steps that are missing are added near their usual time:** wake up, breakfast, work
  (on a weekday schedule, split for lunch), lunch, study, dinner and sleep. A long work block with
  no break gets lunch in the middle.
- **Overlaps and idle time:** overlapping steps move apart (a step that runs into work ends before
  work instead), steps before waking up or after bedtime move into the day, and an idle hour or
  more becomes free time (free time next to it grows instead). Nothing is deleted, and your own
  steps keep their ticks for today.
- **Shown first:** the card lists the new day with the changed steps highlighted and "What
  changes", and nothing is saved until **Apply**. After saving, **Undo** puts it back as it was
  (unless the routine was changed again in between).
- **Permissions:** none. Nothing leaves the phone.
- **Installing 1.35.0 (full version):** it updates over 1.34.0 (same key).

---

## What's new in 1.34: change your Daily routine by asking Aura

Full version first (flag `ROUTINE_ASSISTANT`, with the Daily routine). Asking Aura about "my
routine" used to reach the calendar and the day planner. Now it reads and changes the Daily
routine you keep in AI Launcher (weekday, weekend or any days), and the calendar isn't touched.

- **Show it:** "What's my routine?", "show my weekend routine", "my routine tomorrow". The card
  lists the steps with their times and lengths, ticks off what's done today and marks what's on
  now and next.
- **Add steps:** "add gym at 7 am to my weekday routine", "add a 30 minute walk at 6 pm to my
  routine", "add wake up at 6, gym at 7 and breakfast at 8 to my routine" (one card per step).
  Without am or pm, an hour is read the way a day goes: lunch at 1 is 1 PM, wake up at 6 is 6 AM,
  dinner at 8 is 8 PM. A day without a schedule gets one (for example "Weekends").
- **Change steps:** "move lunch to 1:30 in my routine", "make gym 90 minutes", "rename gym to
  workout", "remove study from my weekend routine". Steps are found by name, also by part of it
  ("lunch" finds "Lunch break"). "Every day" changes each schedule.
- **Tick off:** "mark gym done in my routine" ticks it off for today straight away.
- **Asks first:** adding, changing and removing show what will happen, with Confirm. After a change
  the card has **Undo** and **Open Daily routine**. Reminders and the routine widget follow the
  change, as with an edit made on the routine screen.
- **Worked out on the phone:** these requests are read without the AI model, so they work before a
  model is downloaded. Other ways of saying it go to the model, which now has a `manage_routine`
  tool ("use it, not the calendar, whenever the user says routine").
- **Not Smart Routines:** "routines" and requests like "when I get home…" are still the
  automations of Smart Routines.
- **Permissions:** none. Nothing leaves the phone.
- **Installing 1.34.0 (full version):** it updates over 1.33.0 (same key).

---

## What's new in 1.33: work apps in the app drawer

Both versions (flag `WORK_APPS`, tried in the full version first). A work profile set up by Company Portal (Microsoft Intune) or
another employer app keeps its apps (Outlook, Teams, Word…) apart from your own, so they didn't
show in AI Launcher's drawer. Now they do.

- **Personal and Work:** while the phone has a work profile, the top of the app drawer shows
  Personal and Work. Personal is the drawer as before. Work lists the work apps A to Z, with
  Android's briefcase badge, in the drawer's look (grid, list or text only).
- **Opening:** tap a work app to open it. Long-press for App info.
- **Searching:** the search field finds work apps too. On Personal they show under "Work apps"
  after your own apps.
- **Work apps on/off:** the switch at the top of Work turns work apps off (Android's "Pause work
  apps": they can't run or send notifications) and on again. While they are off, the icons are
  dimmed and "Turn on work apps" turns them back on. Android may ask for the work profile's lock
  first. Turning them on or off needs AI Launcher to be your home app.
- **New work apps:** apps that Company Portal installs later appear by themselves. Until it has
  installed any, Work says so.
- **Not shown under Work:** AI Launcher's own clone space (it stays in Private Space ▸ Clones),
  the phone's own app clones, and Android 15's private space.
- **Permissions:** none. Android lets the home app list and open work apps.
- **Google Play version:** the same. It is the first feature to reach the Play version, after it
  worked on a real phone with a Company Portal work profile; see
  [docs/PLAY_RELEASE.md](docs/PLAY_RELEASE.md).
- **Installing 1.33.0 (full version):** it updates over 1.32.0 (same key).

---

## What's new in 1.32: Private Space with clones and private files

Full version first (flags `PRIVATE_FILES` and `APP_CLONES`). 1.31's "phone's own private space"
finder is removed: it couldn't open vivo's Private space on a real phone, so AI Launcher now has
its own. Private Space opens from the lock in the app drawer, the "AI Launcher" tools folder,
Settings ▸ App drawer ▸ Private Space, or a gesture (new choice: Private Space). It asks for the
fingerprint, face or screen lock every time, and it has three tabs.

- **Apps:** the hidden apps, as before. Long-press one to move it out.
- **Clones:** second copies of apps, each with its own data, so you can sign in with a second
  account.
  - **Setting up:** "Set up clone space" makes a separate profile that AI Launcher owns. Android
    calls it a work profile and shows its own setup screens; nothing leaves the phone.
  - **Adding a clone:** pick an app. AI Launcher copies the installed app into the clone space and
    Android asks you to confirm the install (the first time, Android may also ask you to allow
    AI Launcher to install apps there). Apps that came with the phone are switched on there
    without a copy.
  - **Using clones:** tap to open (they carry Android's briefcase badge, and so do their
    notifications). Long-press for App info or Remove clone. The switch pauses every clone, so
    they can't run or notify you.
  - **More:** "Give it its own lock" sets a separate lock for the clone space. "Delete clone
    space" removes it with every clone and its data; your original apps stay as they are.
  - **Limits:** Android allows one work profile. If the phone already has one (from an employer,
    or the phone's own "dual apps"), its apps are listed here to open, but no clone space can be
    made. An app from the Play Store may ask to be installed from the Play Store inside the clone
    space, and some apps refuse to run twice.
- **Files:** photos, videos, audio and documents kept out of the gallery and other apps.
  - **Adding files:** "Add files" opens Android's file picker. Choose Move (the original is
    deleted from the phone after it is encrypted) or Copy (it stays where it is). If the picker's
    app doesn't allow deleting, the message says how many are still on the phone.
  - **Encryption:** each file is encrypted on the phone with AES-256-GCM in 64 KB pieces, using a
    key sealed by the phone's key store. The list of names is encrypted too. Private files are in
    the app's no-backup storage: never in a Google backup or a phone-to-phone transfer.
  - **Viewing:** photos open with pinch and double-tap zoom, videos and songs play with seeking,
    PDFs show every page, and text files show their text, all without writing a decrypted copy.
    Swipe between files.
  - **Other files:** they open in an app you choose through a link that stops working when
    Private Space locks.
  - **Managing:** filter by kind, search, sort (newest, oldest, name, largest), rename, delete,
    "Save a copy to the phone" or "Move out to the phone". Long-press to select several.
- **Locking:** Private Space locks when you leave it, press Home, open an app from it or turn the
  screen off. While it is open, screenshots, screen recording and the recents preview are
  blocked.
- **Before you reset the phone or uninstall AI Launcher:** move your private files out first.
  They exist only on this phone, encrypted with a key that can't be moved.
- **Permissions (full version only):** `REQUEST_INSTALL_PACKAGES`, so the helper in the clone
  space can install a copy after you confirm, and AI Launcher's own signature permission that
  keeps other apps away from that helper. Owning the clone space uses Android's device-admin
  framework inside that profile only.
- **Google Play version:** unchanged (hidden apps only). Play restricts installing apps and
  managing work profiles to particular kinds of apps; see
  [docs/PLAY_RELEASE.md](docs/PLAY_RELEASE.md).
- **Installing 1.32.0 (full version):** it is signed with a new key, so it can't update the app
  over 1.31 or earlier. First save your setup with Settings ▸ Privacy & data ▸ User profile ▸
  Export, then uninstall AI Launcher, install 1.32.0 and import the profile. The AI model has to
  be downloaded again. Later versions update over 1.32.0 as usual.

---

## What's new in 1.30: the low-power look, faster start-up and an accessibility check

Full version first (flag `LOW_POWER_VISUALS`). Phase 8 of the AI Launcher 2.0 brief, the last one
([docs/LAUNCHER_2_PLAN.md](docs/LAUNCHER_2_PLAN.md)). No new permission and nothing uses the
network. The start-up and scrolling improvements change no behaviour and are in both versions;
the low-power look is in the full version only.

- **Low-power look:** Settings ▸ Appearance ▸ Motion and app launch (or search "low power"), in
  place of 1.26's "Lighter in battery saver" switch. Three choices:
  - **Off:** battery saver doesn't change how the launcher looks and moves.
  - **With battery saver** (the default): lighter while Android's battery saver is on.
  - **Always:** always lighter.
- **While it is on:**
  - Animations play as Reduced (short fades; Minimal stays Minimal) and apps open with a fade.
  - The launcher doesn't vibrate, and there's no blur.
  - The wallpaper doesn't move between home pages, and the theme's gradient and texture aren't
    drawn.
  - The charging pulse, the AI engine's pulse and the clock's ticking seconds stop.

  The setting reads "Low-power look · on now". Your own choices aren't changed, so everything
  comes back when it ends.
- **Your other settings:** if you had turned the 1.26 switch off, the choice is Off. The
  Personalization Studio's Motion section shows the choice, and looks and profiles carry it. It
  never adds motion: Android's "Remove animations" and your Reduced or Minimal choice still win.
- **Faster start-up (both versions):** the app now carries a Baseline Profile for its own code,
  about 2,400 methods; before, it carried only the libraries' profiles. It covers start-up, the
  home screen, themes, the app drawer, folders, the Command Center and settings. Android compiles
  these ahead of time, so less is compiled while you wait after a launch or a restart.
  - **When it applies:** installed from an APK, the profile takes effect after Android's next
    background optimisation, usually while the phone is idle and charging.
  - **To apply it at once:** run
    `adb shell cmd package compile -f -m speed-profile com.ailauncher`.
- **Less work while hidden (both versions):** the AI engine's "frees RAM in …" countdown now
  ticks only while it is on screen. The app drawer, Private space and folders tell Compose which
  rows are apps, shortcuts or folders, so scrolling reuses rows of the same kind.
- **Already in place (checked again):**
  - Searches wait for a pause in typing.
  - Screens stop reading data 5 seconds after they close.
  - Animations stop while the launcher isn't visible.
  - Start-up work runs off the main thread.
- **Accessibility check:** a new test checks every tappable element on four screens: the
  Personalization Studio, Clock Studio, the Wallpaper Studio and the Command Center. It checks each
  screen at normal text size and at Android's largest (200%). Every element needs a name for
  TalkBack and a touch area of at least 48 dp.
- **Android versions:** Android 10 (API 29) and later, built against Android 17 and targeting
  Android 16 (API 36). Lint's API check finds nothing: features from newer Android versions check
  the version first (for example, blur needs Android 12).
- **Not done:** start-up time isn't measured on a phone (that needs a device), so no figures are
  claimed.

---

## What's new in 1.29: the Personalization Studio

Full version first (flag `PERSONALIZATION_STUDIO`). Phase 7 of the AI Launcher 2.0 brief
([docs/LAUNCHER_2_PLAN.md](docs/LAUNCHER_2_PLAN.md)). No new permission, nothing uses the network,
and the Play version is unchanged.

- **Where:** Settings ▸ Appearance ▸ Personalization Studio (the first item), **Personalize** in
  the home menu (long-press the home screen), the Feature Hub, and settings search
  ("personalization", "undo", "reset", "looks").
- **Your look:** a small preview of the home screen in your current theme (accent, cards,
  gradient and texture), how many sections you've changed, **Save as a look**, and **Undo** for
  the last change. The undo arrow at the top does the same.
- **Five sections**, each with what is set now in a few lines, buttons to the editors that change
  it, a **Changed** badge when it differs from how AI Launcher comes, and **Reset**:
  - **Appearance:** theme, light or dark, accent, gradient and texture, icons, blur and the home
    screen's text (Theme Studio, Wallpaper Studio, icons and more).
  - **Layout and gestures:** home layout and grid, dock, app names, the app drawer and gestures.
  - **Motion:** motion level, how apps open, animation speed, fewer animations and haptics.
  - **Clocks and battery:** the clock face and its Clock Studio design, 12 or 24-hour, the
    battery under the clock and the Battery widget's style.
  - **AI behaviour:** the assistant's name, tone, reply length, your instructions, spoken replies
    and whether apps the assistant opens need your OK first.
- **Reset** asks first and puts back only that section. Your apps, home screen, widgets, folders,
  memories, calendars and privacy choices (search history, notification digest, logs and so on)
  are never part of a section, so Reset and looks leave them alone. A reset can be undone.
- **Recent changes:** every change to these settings is listed, whether you made it here, in a
  studio or on a settings page. A change is recorded once you stop for a moment (1.5 s), so a
  slider drag is one entry. **Undo** puts back only the values that change made, and keeps later
  changes, even in the same section. Undoing is itself listed, so it can be undone too. The last
  20 changes are kept, in storage that is never backed up; **Clear** forgets them.
- **Saved looks:** up to 12. Saving asks for a name and which sections to keep; AI behaviour is
  left out unless you tick it, because it includes your instructions to the assistant. Each look
  has a preview in its own colours, the sections it holds and the date, and "In use now" when it
  matches. **Apply** shows your phone now and with the look side by side, lets you untick
  sections, and says what will change; it can be undone. **Update with current settings**,
  **Rename** and **Delete** (with Undo) are in the look's menu.
- **Export and import:** **Export** writes all looks as **JSON** (to import again) or
  **Markdown** (a readable table of every value for each section, with the JSON for import at the
  end), to a place you pick in Android's file picker. **Import** reads either kind of file (up to
  512 KB). Values this version doesn't know, or that don't fit, are skipped and the current ones
  kept; looks you already have are skipped; names that are taken get a number; a file from a newer
  AI Launcher is refused with a message.
- **Backup and profiles:** a link to the profile export of 1.14 (JSON, XML or Markdown,
  optionally encrypted), which carries every setting, including the studios' new ones, plus the
  home screen, widgets and, if you choose, memories. Saved looks and recent changes are never in
  Google Drive backups; a phone-to-phone transfer brings your looks along.
- **Not part of looks:** the Wallpaper Studio's picture and its edit (they stay with the studio),
  and anything outside the five sections listed above.

---

## What's new in 1.28: the Wallpaper & Lock Screen Studio

Full version first (flag `WALLPAPER_STUDIO`). Phase 6 of the AI Launcher 2.0 brief
([docs/LAUNCHER_2_PLAN.md](docs/LAUNCHER_2_PLAN.md)). One permission was added to the full
version, `SET_WALLPAPER`: a normal permission that Android grants at install, with no prompt. The
Play version is unchanged. Nothing uses the network, and the launcher never draws on the lock
screen, replaces it or imitates it: it only sets the lock screen's picture, through Android's own
`WallpaperManager`, after you confirm.

- **Where:** Settings ▸ Appearance ▸ Wallpaper Studio. The home menu's Wallpaper item (long-press
  the home screen), the Command Center's Wallpaper shortcut and the Quick actions widget's
  Wallpaper button open it too. **Phone's picker** (top right) still opens Android's own
  wallpaper pickers, for live wallpapers and the phone's own collections.
- **Three things kept apart, and labelled:**
  - the **system lock screen**: Android draws its clock, notifications, shortcuts and fingerprint
    area itself, and apps can't move or restyle them;
  - the **lock-screen wallpaper**: the picture behind them, which the studio can set;
  - the **in-app preview**: a mock of both screens over your picture, marked "Preview only · your
    phone draws its own lock screen". **Guides** (dashed, labelled bands) show where the phone
    draws its clock, notifications and shortcuts, and where the launcher puts its clock, apps and
    dock, so you can keep faces and details clear of them.
- **Picture:** chosen with Android's photo picker, so the launcher sees only the photo you pick and
  needs no storage permission. The studio keeps a smaller copy (enough to fill the screen, at most
  about 2.5 screens of pixels) in the app's private storage, left out of every backup, so you can
  come back to it; **Delete the studio's copy** removes it. Drag the preview to move the picture,
  pinch or use **Zoom** (100–400%) to crop, and **Centre it** to start again.
- **Adjust:** brightness (−60 to +40%), colour (0–160%), blur, darker corners, a tint in any
  swatch with its strength, and any of the 1.25 textures drawn into the picture with its opacity.
  **Undo all adjustments** keeps the framing.
- **Lock text:** up to 48 characters drawn into the lock-screen picture only (never the home
  screen's), with five fonts, three sizes and three positions: under the clock (the default) and
  above the shortcuts stay clear of the phone's own items; notifications can cover the middle.
  The colour follows the picture (light on dark parts, dark on light ones) with a soft shadow. The
  studio reminds you that anyone who picks up the phone can read it.
- **Colours:** the picture's five main colours and a suggested accent; tap one to make it the
  launcher's accent, with **Undo** in the message. A **readability** check says when the parts of
  the picture under the clock, apps or notifications are too busy or too bright for text.
- **Set wallpaper** asks first: **Home screen**, **Lock screen** or **Both**, with notes for your
  phone. The wallpaper is drawn at the screen's full size with the same steps as the preview, so
  what you see is what is set. Nothing changes until you confirm, and if Android refuses, your
  current wallpaper stays as it was (if only the home screen could be set, the studio says so).
- **Restore:** before it first changes a screen, the studio keeps your current wallpaper, so
  **Restore** puts it back (or returns to the phone's default, or lets the lock screen follow the
  home screen again, as it was). Android lets apps read the current wallpaper only with storage or
  all-files access; without it the studio says Restore won't be offered. A live (animated)
  wallpaper can't be read or put back by any app: choose it again in Android's picker.
- **Compatibility:** Android 10 and later (the app's minimum) can set the home and lock-screen
  pictures separately. Some phones replace the lock-screen picture with their own features, such
  as rotating lock-screen pictures or a lock-screen theme; turn those off if it doesn't change.
  Administrator or work-profile policy can block wallpaper changes, and the studio then says so
  instead of offering Set. A few builds (some TVs and very small builds) have no wallpaper at all.
- The Feature Hub lists it; settings search finds "wallpaper", "lock screen", "crop", "blur",
  "vignette" and more.

---

## What's new in 1.27: Clock Studio, Battery Studio and the widget library

Full version first (flags `CLOCK_STUDIO`, `BATTERY_STUDIO` and `WIDGET_LIBRARY`). Phase 5 of the
AI Launcher 2.0 brief ([docs/LAUNCHER_2_PLAN.md](docs/LAUNCHER_2_PLAN.md)). No permission was
added and nothing uses the network. The battery comes from Android's own battery broadcast, read
only while a battery widget or the studio is on screen, and nothing changes the status bar or its
battery icon.

- **Clock Studio** (Settings ▸ Appearance ▸ Clock Studio, long-press the home clock, or the
  Command Center's Clock style shortcut). One screen with a live preview over your own wallpaper,
  and Apply, Discard and Reset; leaving with unapplied changes asks first.
  - **15 faces in four kinds:** Digital (Clean, Bold, Minimal, Split, Vertical), Analog (Classic
    dial, Minimal dial, Geometric, Thin line, Colour accent), Flip (cards that turn when the minute
    changes) and Creative (Typography, Gradient, Circular, Floating). The five 1.7 faces keep
    their names and look.
  - **Font and weight** (Thin to Bold), **size** (70–140%; a big clock shrinks to fit above your
    apps, never over them), **position** (left, centre, right), **colour** (automatic, the theme's
    accent or any swatch), a **background** (none, card, glass or accent) with its opacity and
    any of the 1.25 textures, and a **shadow** (automatic, none, strong).
  - **Time format** (the phone's, 12-hour or 24-hour), **seconds**, the **date**, the **day of the
    week**, the **battery by the date**, and a **second time zone** from a list of 28 cities
    ("Tokyo 6:41 PM", with "tomorrow" or "yesterday" when the day there differs).
  - Seconds tick only while the clock is on screen and continuous effects may run (not at
    Minimal motion, nor in battery saver with "Lighter in battery saver" on); otherwise the clock
    updates once a minute. The flip cards turn only where motion is allowed. **Flip sound** is off by default; on, it plays
    Android's own click, and only when the phone's touch sounds are on.
- **Battery Studio** (Settings ▸ Appearance ▸ Battery Studio, or the studio's Battery tab). It
  styles every Battery widget:
  - **Seven styles:** Classic (the 1.20 widget, still the default), Ring, Bar, Percentage,
    Vertical, Compact and Dashboard (a ring with what Android reports: state, power source,
    temperature, health, voltage, charge cycles where Android 14 reports them, and Android's own
    time to full).
  - **Colour by charge** (green, amber below your low level, red below very low) or one colour;
    the **low** and **very low** levels; **thickness** and **track** opacity for rings and bars;
    a subtle **charging glow** that pulses only while charging, under the same rule as seconds.
  - A **preview-only** level slider and charging switch show the widget at other levels without
    changing anything. The widget says only what Android reports: nothing is estimated or made up,
    and it can't change the status-bar battery icon.
- **The widget library:** four new widgets in the widget picker, resizable and in your theme's
  colours and widget style:
  - **Date:** the day and date, a week strip when wide, or the whole month when big. Tap opens
    your calendar app.
  - **Apps:** your favourites (the dock), most used or recent apps. Edit mode ▸ Choose which apps.
  - **Quick actions:** Internet, Bluetooth, Sound, Display, Battery and Wallpaper, which open
    Android's own panels and pages, as the Command Center's shortcuts do.
  - **Search:** a search bar that opens the drawer's search.
  - With the Clock, Battery, AI shortcut, system and to-do widgets, the launcher's own widgets
    now cover the brief's list. Android's standard app widgets work as before.
- The Feature Hub lists all three; settings search finds "flip clock", "time zone", "seconds",
  "battery widget" and more.

---

## What's new in 1.26: the Command Center, app launch styles and motion

Full version first (flags `COMMAND_CENTER` and `MOTION_ENGINE`). Phase 4 of the AI Launcher 2.0
brief ([docs/LAUNCHER_2_PLAN.md](docs/LAUNCHER_2_PLAN.md)). No permission was added and nothing
uses the network. The Command Center and the folder cards are drawn inside the launcher's own
window: no overlay permission, no accessibility service, and nothing changes the status bar.

- **The Command Center:** one floating panel that rises from the bottom of the home screen. Open
  it from the home menu (long-press the home screen ▸ Command Center) or give it a gesture
  (Settings ▸ Gestures, for example two-finger swipe down ▸ Command Center). It has:
  - A **command bar**: typing lists matching apps (by name, your own names for them, and with
    typos); Send asks Aura, as the home command bar does.
  - **Favourites** (your dock's apps) and **Recent** (apps you opened from the launcher, latest
    first).
  - The **time, date and battery** percentage, with "Charging" while it charges. The battery is
    read only while the panel is open.
  - **Shortcuts:** Internet and Sound open Android's own panels; Bluetooth, Display and Battery
    open their settings pages; Wallpaper opens Android's wallpaper pickers; Clock style opens
    Settings ▸ Appearance; Theme opens the theme editor. Apps can't switch Wi-Fi or Bluetooth
    themselves, so these are Android's own controls.
  - Close it by dragging it down (past a quarter of its height, or a quick flick), by tapping
    outside it, or with Back. Predictive Back shrinks it as you swipe and puts it back if you
    change your mind.
- **Motion** (Settings ▸ Appearance ▸ Motion):
  - **Enhanced**, a new level above Standard: springs settle with one small overshoot, the home
    screen steps back further behind screens and panels, and panels open with a light haptic tick.
    It is also in the theme editor's Animation row.
  - **How apps open:** From the icon (the default, as before), Zoom, Subtle scale, Fade, Slide up,
    Phone's own, or None. At Reduced motion apps fade in, and at Minimal they appear at once,
    unless you chose None or Phone's own.
  - **Animation speed:** Relaxed, Normal or Brisk, for the launcher's own animations (springs slow
    down or speed up to match).
  - **Folders open from the icon:** a folder grows out of the icon you tapped, over the dimmed
    home screen (blurred too when blur is on), and closes back into it. Tap outside it or press
    Back; Back follows the predictive gesture. Off: the sheet from the bottom, as before.
  - **Haptics:** the light tick when the Command Center and folders open. Off silences AI
    Launcher's own vibrations, long-press included.
  - **Lighter in battery saver** (on by default): while battery saver is on, Enhanced plays as
    Standard, and haptics, blur and pulsing indicators stop.
  - Android's "Remove animations" still means Minimal, and the theme editor, the older Reduce
    motion switch and this page all set the same level.
- **The Depth drawer:** Settings ▸ App drawer ▸ Drawer style ▸ Opening ▸ Depth. The drawer rises
  from slightly behind and below while the home screen steps back further.
- **Back closes the top thing first:** the Command Center, then an open folder, then the drawer.
- The Feature Hub lists both, and settings search finds "app launch", "haptics", "animation
  speed", "battery saver" and "command center".

---

## What's new in 1.25: theme presets, gradients, textures and high contrast

Full version first (flags `THEME_PRESETS_2` and `TEXTURES`). Phase 3 of the AI Launcher 2.0 brief
([docs/LAUNCHER_2_PLAN.md](docs/LAUNCHER_2_PLAN.md)). Everything is drawn on the phone from small
pattern tiles; nothing is downloaded and no permission was added. All of it is in **Settings ▸
Theme**, where the live preview shows it before you apply it.

- **Seven new presets**, first in the preset row, each a starting point you can keep editing:
  - *Midnight Neon:* deep charcoal, electric blue and cyan, a soft glow of colour behind.
  - *Aurora:* deep navy, teal and violet in soft gradients, with a soft mesh.
  - *Solar Pop:* warm cream with coral, amber and orange, and fine dots (light).
  - *Cyber Violet:* dark purple, neon violet and magenta on a fine grid.
  - *Frosted Glass:* see-through panels with a frosted finish and soft depth.
  - *Creative Minimal:* black and white, bold type, one orange accent and a paper grain.
  - *Fresh Mint:* soft neutrals with mint green and emerald (light).
  A preset never changes your animation level or your contrast: those are comfort settings and
  stay as you set them (Reset look keeps them too).
- **Named accent colours.** The accent and second accent pickers show 13 named swatches
  (Electric Blue, Neon Cyan, Violet, Magenta, Coral, Sunset Orange, Amber, Lime, Emerald, Rose,
  Crimson, Teal, Graphite); screen readers read the names, and the row says which one is chosen.
- **Gradient strength** from Off to 100: a diagonal wash of the accent and the second accent,
  over the wallpaper and behind the launcher's own screens.
- **Textures:** fine grain, soft noise, frosted, soft mesh, grid, dots, paper, brushed metal,
  fabric, carbon and waves. Each has an opacity (5 to 40%), a size (50 to 200%), a softness
  (sharp, soft, softer, blurred) and a colour (neutral, the accent or the second accent). The
  tiles are 256 px, made once and kept (at most six, about 1.5 MB); they repeat without a seam.
- **Where it shows:** "Home screen" or "Home and screens". The chat keeps its own background
  (Settings ▸ Assistant).
- **High contrast:** text reaches 7 to 1 on every surface of every theme, in light and dark and
  with any accent, outlines are stronger, and gradients and textures are quieter. Standard
  contrast keeps the 4.5 to 1 every theme already had.
- **Bold type:** heavy headings and figures over plain text (Creative Minimal uses it).
- **Text stays readable.** Behind screens, each layer is drawn only as strongly as every text
  colour on that background allows: a gradient or texture never takes text below the contrast
  level, or below what it had without them. Over the wallpaper, where the launcher can't know the
  colours, the home screen gets a fixed gentler share (at most a 40% wash and 60% of the texture's
  opacity; less at High contrast) and keeps its text shadows.
- **In chat:** "apply the Aurora preset", "switch to the Midnight Neon theme", "use high
  contrast", "turn off high contrast", "add a grain texture", "use the brushed metal texture",
  "remove the texture". Contrast and texture cards have an Undo button; a preset's card points to
  Settings ▸ Theme, as before.
- **Settings search** finds "gradient", "texture", "high contrast" and the preset names.

---

## What's new in 1.24: requests of several steps, and launcher actions in chat

Full version first (flag `AI_ACTIONS`). Phase 2 of the AI Launcher 2.0 brief
([docs/LAUNCHER_2_PLAN.md](docs/LAUNCHER_2_PLAN.md)). Everything here is worked out on the phone,
without the AI model and without the network; the model's prompt and tools are unchanged.

- **Several steps in one request.** "Find Spotify, add it to favorites, and put it in my Music
  folder" or "Change accent color to blue and switch drawer to 2 columns" run as one reply with a
  card per step, in order. A request is split only when every part is understood, so "open Tom and
  Jerry" stays one app and a message ("text Mum saying I'm late and call you soon") stays one
  message. Up to five steps. If a step fails, the rest are skipped and the reply says which step stopped.
  If a step needs your Confirm (an alarm, a timer, a call), every step that changes something waits
  for its own Confirm, so nothing runs ahead of it.
- **"It" means the app just mentioned.** After "find Spotify", "open it" or "add it to my
  favourites" acts on Spotify, in the same request or the next one. Clearing the chat forgets it.
- **New launcher actions:**
  - *Find an app:* "find Spotify", "where is my banking app". A card lists the best matches with
    why each matched (exact name, starts with it, your name for it, a media app, in your dock,
    opened 42 times, used today) and an Open button.
  - *Favourites (the dock):* "add Maps to my favourites", "pin YouTube", "remove Maps from
    favourites". A full dock says so and names one to remove.
  - *Folders:* "put Spotify in my Music folder" makes the folder if there is none (it appears in
    the drawer's Folders tab). Smart folders fill themselves, so they say so.
  - *Looks:* the accent colour (Electric Blue, Neon Cyan, Violet, Magenta, Coral, Sunset Orange,
    Amber, Lime, Emerald, Rose, everyday colour words or a code like #2F6BFF), the theme or a
    preset ("switch to the Liquid Glass theme", "apply the Midnight preset"), dark, light or
    system mode, drawer columns (now 2 to 6) and style, home screen columns, icon size ("make the
    icons bigger") and app names on the home screen. Each card says what changed and has an
    **Undo** button that sends the request that puts it back. A preset changes more than one
    request can undo, so its card points to Settings ▸ Theme instead.
  - *Android settings screens:* "open Bluetooth settings", "go to display settings", "change my
    wallpaper" open Android's own screens (Wi-Fi, Bluetooth, display, battery, sound, wallpaper,
    apps, storage, location, accessibility, date and time, language, security, privacy, airplane
    mode, NFC, default apps, about phone, developer options). The launcher never changes what
    only Android may change.
- **Transparent app ranking.** "Open …", "find …" and the new actions rank apps the same way:
  the words first (an exact name or one of your names for the app always wins, however much
  another app is used), then use breaks ties: a small boost for being in the dock, for how often
  the app is opened and for being used today, never more than a typo's worth. Two equally good
  names that use doesn't tell apart ("Notes Pro" and "Notes Lite" for "notes") ask which one
  instead of guessing.
- **Checked results.** Each action reads its result back before the card says it worked (the
  dock, the folder, the setting) and says plainly what it couldn't do: an unknown colour lists
  the colours it knows, light mode on an always-dark theme says so, a value out of range gives the
  range.
- **One table of actions.** Every action the assistant can take, with its parameters, whether it
  asks first, the permission it needs, how its result is checked and what it says when it fails,
  is listed in one place (`ActionRegistry`); the chat uses it to decide what runs at once.

---

## What's new in 1.23: readable home text, the empty-page tip and a clear glass chat

Fixes from the owner's phone test. Full version first (flag `READABLE_TEXT`); the glass chat fix
is a bug fix in both versions (the Play version has no swipe-in assistant yet).

- **The assistant hides the home screen behind it.** With Liquid Glass (or a chat background
  you can see through) the home screen's widgets, dock and command bar showed through the
  assistant and System info. Now only the wallpaper is behind them; the home screen fades out as
  the assistant slides in. The cause: the panel's position was read once, before the screen's
  width was known, and kept that first answer (0) from then on.
- **No more glow on wallpaper text.** The clock, date, app names, chips, widgets without a
  background and every other text on the wallpaper had a wide blurred halo (a white glow around
  dark text) that read as neon and smeared on busy or dark wallpapers. They now have a crisp,
  tight shadow: a dark one under light text, a thin light edge under dark text. The Neon theme's
  clock loses its cyan glow too; the theme keeps its colours and outlines.
- **A safer automatic text colour.** Some phones report "suits dark text" for a mostly dark
  wallpaper with big light letters, which put dark text on dark areas. In Auto, dark text now
  needs that report *and* light colours across the wallpaper; otherwise text is light with a
  shadow. Settings ▸ Home screen ▸ Home screen text still lets you choose Light or Dark.
- **The empty-page tip is readable and can go.** On an empty home page, "Long-press an app or the
  wallpaper to add apps, folders or widgets here" now sits on a card in the theme's colours, so it
  reads on any wallpaper. Its **×** hides it on every page, leaving the page empty; Settings ▸
  Home screen ▸ **Empty page tip** brings it back (also found by searching "tip").

---

## What's new in 1.22: dashboard insights, motion levels and settings search

Full version first (flags `SETTINGS_SECTIONS`, `MOTION_SYSTEM` and `DASHBOARD_INSIGHTS`; the
drawer options are part of `DRAWER_STYLES`). Phases 6 and 7 of the 2.0 overhaul, which this
release completes. Details:
[docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md#settings-sections-motion-and-dashboard-insights-122).

- **Settings in 14 sections, with search.** Settings opens on a search field and a list of
  sections (Home screen, App drawer, Widgets, Appearance, Gestures, AI assistant, On-device AI,
  Daily routine, Smart automation, Device dashboard, Developer mode, Privacy & data, User profile,
  About), each with a summary that starts with what is set now (the theme and light or dark, the home
  layout, the drawer style, the AI model).
  Type a few words ("battery", "dark mode", "unload") and the matching settings show at once,
  grouped by section, with their switches and choices ready to use. Back closes a section, then
  clears the search. Nothing was removed: every setting of 1.21 is in one of the sections, and
  sections for features that are off stay hidden.
- **New in settings:** how to add, resize, move and style widgets; the Daily routine; the
  dashboard's refresh rate, battery history and overheating warnings; the technical log switch.
  Turning off the battery history or the technical log deletes what they kept.
- **Motion levels everywhere.** The theme editor's Standard, Reduced and Minimal now apply to the
  whole launcher: screens opening and closing, the app drawer, the assistant and System info
  panels, the command bar turning into the chat box, the home screen coming back after unlock,
  icons lifting under the finger, search results, expanding cards and panels.
  - Standard: smooth, and nothing bounces any more (the drawer, the screen slides, the launch
    morph and the unlock entrance used a slight bounce up to 1.21).
  - Reduced: short fades instead of slides and zooms.
  - Minimal: changes happen at once, and the assistant's status dot stops pulsing.
  - Android's **Remove animations** picks Minimal, and is now followed while the launcher runs
    (before, it was read once at start).
- **Dashboard insights** (System info and its pages):
  - A **status label** on each metric card and under each ring: memory Normal, Moderate, High
    pressure or Critical; processor Light load, Busy or Working hard; temperature Cool, Warm, Hot
    or Too hot; battery Good, Getting low, Low, Almost empty or Charging; storage Plenty of
    space, Filling up, Low on space or Almost full. The label says it in words; the colour
    repeats it.
  - A **trend arrow** (rising, steady, falling) for the processor and memory, from their graphs.
  - Long lists of details show five rows and **Show all**.
  - An **AI performance page** (from the new On-device AI card, or the memory page): writing
    speed (live while it writes, else the last reply), how fast the prompt was read, time to the
    first word, the whole reply, how much of the prompt came from the cache, the model, its file
    size, CPU or GPU, context and threads, the loading progress, AI Launcher's memory, memory
    pressure, the thermal state, battery saver, and why it may be slow.
  - A reading nothing has measured yet says "Not measured yet" or "Not available on this
    phone", never 0. A core whose speed the phone doesn't report no longer adds a 0 to its graph.
- **App drawer options** (Settings ▸ App drawer ▸ Drawer style, from the 1.19 backlog): the number
  of suggested apps (3 to 6), how heavy app names are (Theme's, Regular, Medium, Bold), the
  drawer's own background (Theme's, 100, 85, 70 or 55%) and how it opens (slide up with your
  finger, or fade in place). Settings and profiles from before 1.22 keep their drawer as it was.
- Not in 1.22: a custom category order in the drawer (it needs a reorder screen); an inference
  speed widget. See [docs/OVERHAUL_PROGRESS.md](docs/OVERHAUL_PROGRESS.md).

---

## What's new in 1.21: the daily assistant

Full version first (flag `DAILY_ASSISTANT`). Phase 5 of the 2.0 overhaul. Details:
[docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md#daily-assistant-cards-121).

- **"What should I do next?"** (also "what's my next task", "what should I work on now", "plan my
  next step"): the phone looks at your routine, calendar, planner, reminders, next alarm and
  to-dos, and answers at once, without waking the model:
  - In a meeting or a planner block: what it is, until when, and what comes after.
  - With free time: the to-do to do now (overdue first, then due today, then high priority,
    then the one waiting longest), why, and how long you have before the next thing. A to-do
    is suggested only when there are at least 15 minutes, and not during a routine step such as
    the gym (it is during Work or Study).
  - Something starting within 15 minutes: get ready for it.
  - A **timeline card** of the rest of today (calendar, planner, routine, reminders, alarm), with
    what's on now and what's next marked, your routine's progress, and buttons: **Focus 25 min**
    (a timer you confirm), **To-dos** and **Planner**.
- **"Prepare work mode"** (also "start work mode", "get ready for work", "start my workday"): a
  card with your most used productivity and communication apps (tap to open), your work to-dos
  (on a Work, Office, Project or Clients list, high priority or due today), the next meeting or
  planner block, and your routine's work step. If Do Not Disturb is off, a second card offers
  to turn it on and **asks first**; nothing changes until you confirm.
- **"Why is my phone slow?"** (also "my phone is so slow", "why does my phone lag?", "make my
  phone faster"): the 1.12 health check, now with a **device card** of the real readings
  (battery, temperature, memory, storage, network, time since restart), the problems found and
  tips. A reading the phone doesn't give is said so, never guessed.
- **Copy and regenerate**: under the model's replies, **Copy**; under the last one, **Write this
  answer again**, which asks the model again from the same conversation. Regenerate is not
  offered when the answer changed something on the phone (an alarm set, an app opened) or came
  from a quick command, so nothing runs twice.
- **Suggestions** above the message box: "What should I do next?", "Prepare work mode", "Why is
  my phone slow?", "Summarize my day", "What did I miss?", "Timer 10 min".
- **Memories** (Settings ▸ Assistant ▸ Saved memories) now say when each was saved or edited and
  what it does to answers ("Used when it's relevant", "Always given to the assistant").
- These requests are worked out on the phone. They are not added to the model's tools, so its
  prompt, its prefix cache and the existing tool names are unchanged. A follow-up question ("why
  that one?") goes to the model, which sees the card's summary.
- Not in 1.21: the model choosing these two tools on its own for other wordings (it would need
  them in its prompt; on the 1.7B model more tools mean more wrong calls), and editing a to-do
  from the cards (they open the to-do list instead). See
  [docs/OVERHAUL_PROGRESS.md](docs/OVERHAUL_PROGRESS.md).

---

## What's new in 1.20: the widget kit and the widget editor

Full version first (flag `WIDGET_KIT`). Phase 4 of the 2.0 overhaul. Details:
[docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md#widget-kit-and-widget-editor-120).

- **Four new widgets** (long-press the home screen ▸ Widgets ▸ AI Launcher, where the launcher's
  widgets are now listed under Productivity, AI, System and Daily):
  - **Clock** (Daily): the time and date. With room, your next alarm or reminder too, beside the
    time in one row or under it from two rows. Tap it for the clock app.
  - **Battery** (System): charge with a bar, charging or battery saver. With more room, the
    temperature, battery health and thermal state. It uses the same readings as the System
    status widget: taken only while the home screen shows, and only when a widget that needs
    them is placed. A reading the phone doesn't report is left out, never guessed.
  - **Ask AI** (AI): a bar that opens the assistant. From two rows up, suggested questions
    ("Summarize my day", "What did I miss?", "Why is my phone slow?") that you ask with one tap.
  - **Up next** (Productivity): your routine's step now, the next planner block, the next alarm
    or reminder and your open to-dos. From three rows, the routine's next step and its progress
    too. Tap a line to open the routine, the planner, the clock or the to-dos.
- **Densities for every launcher widget**: Auto, Minimal (one line), Compact, Standard and
  Expanded. Auto follows the widget's size. A chosen density steps down when the widget is too
  small for it, so nothing is cut off. (Add a to-do stays a bar.)
- **Widget editor** (long-press a widget ▸ the palette button): the widget live at its smallest,
  its usual and a large size, each labelled with what it shows there. Options: layout (density),
  corners, background (theme, glass, any colour with opacity, none), border (none, hairline,
  accent), padding, text size, accent colour (the theme's or 12 swatches, made darker or lighter
  until it's readable), and whether to show the title, icons, and graphs and bars. **Apply** saves
  it for this widget. **Apply to…** saves it for every widget of its group (for example all
  System widgets) or for every launcher widget. **Reset** goes back to the default look.
- Widgets keep their labels for TalkBack. The previews in the editor are read as one line each
  ("Preview at 4 by 2 cells: Standard"). The editor's options are buttons, switches and radio
  swatches.
- A widget's look is stored with it, as in 1.17, and travels with exported profiles. Older looks
  read as before, and a look from a later version reads what it knows and ignores the rest.
- Not in 1.20: weather (the phone has no weather source of its own, and an online one would
  mean sending your location off the phone), music and calendar widgets (music controls and Today are parts of the home
  screen already), network and inference-speed widgets, and a voice widget. See
  [docs/OVERHAUL_PROGRESS.md](docs/OVERHAUL_PROGRESS.md).

---

## What's new in 1.19: home layouts and app drawer styles

Full version first (flag `DRAWER_STYLES`). Phase 3 of the 2.0 overhaul. Details:
[docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md#home-layouts-and-drawer-styles-119).

- **Two new home layouts** (Settings ▸ Home screen & gestures ▸ Home layout), with a sketch of
  the chosen layout above the choice:
  - **Productivity**: *Today* under the clock: your daily routine's step now (or the next one,
    or "all done"), the next planner block, the next alarm or reminder and your open to-dos. Tap
    an item to open the routine, the planner, the clock or the to-do list.
  - **Technical**: a monospace readout with bars for processor, memory, battery and storage. Like
    the status line, it reads every 5 seconds and only while the home screen shows. Tap it for
    System info.
  - Focus is now called **Minimal**; Standard and Dashboard are unchanged. Today and System
    readout can also be switched on in any layout.
- **Six drawer styles**: pick one from the style button at the top of the drawer, or in
  Settings ▸ App drawer ▸ Drawer style.
  - **Classic grid**: icons with names, A to Z with letter headings (as before).
  - **Compact grid**: five columns, smaller icons and names.
  - **List**: one app per row, with its category.
  - **Category cards**: a card for each folder and category, with a 2 × 2 preview and "+N". Tap
    a card's title to open it to full width.
  - **Smart**: Suggested, then Recently used (last 3 days), New this week, your folders, and all
    apps A to Z.
  - **Minimal text**: names only, large, no icons.
- **Drawer style page**: a live preview of your own drawer, then columns (3 to 6), names under
  icons, order (A to Z, most used, recently used, newest), tabs, the letter index and suggested
  apps. **Reset** goes back to the classic grid.
- Most used, Recently used and New this week come from what AI Launcher already keeps on the
  phone (launch counts and install dates). There's no new permission, and nothing leaves the
  phone. After a phone restore (more than 20 new apps in a week), New this week stays hidden.
- Updating keeps your drawer as it was: a grid stays a Classic grid with your 4 or 5 columns, and
  a list stays a List. The look is saved with exported profiles (Home screen and drawer).

---

## What's new in 1.18: design system, signature themes and the theme editor

Full version first (flag `THEME_STUDIO`). The first step of the 2.0 overhaul: an audit
([docs/OVERHAUL_AUDIT.md](docs/OVERHAUL_AUDIT.md)), then one design system for the whole app.
Details: [docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md#design-tokens-signature-themes-and-the-theme-editor-118).

- **Four signature themes**, each with a dark and a light version:
  - **Cyber Minimal** (was Cyber Tech): graphite, cyan, electric blue and lime, thin lines,
    technical type.
  - **Liquid Glass** (new): see-through layers over your wallpaper with fine edges and wallpaper
    accents (Android 12 and later). Android doesn't let a launcher blur the wallpaper, so the
    glass is a veil just strong enough to keep text readable on any wallpaper.
  - **Studio** (new): warm paper or charcoal, a clay accent, serif titles, roomy spacing.
  - **System Terminal** (was Terminal): terminal green, monospace, sharp corners, compact; now
    also green on paper.
- **Theme editor** (Settings ▸ Appearance ▸ Theme editor): a live preview of a home screen and an
  app screen, presets (the four themes plus Midnight, Paper and Wallpaper), accent and second
  accent (12 swatches or any hex colour), background (the theme's, tinted or deep), panel
  opacity, card style (filled, outlined, raised, glass), corners (sharp to rounder), typography
  (standard, editorial, technical, terminal, condensed), icons, density and animation level. Nothing changes until **Apply**; **Reset look** goes back to the theme's own.
  Custom colours are nudged until text stays readable. The look is saved with exported profiles.
- **Design tokens** for spacing, corners, motion, elevation, cards and type. Cards, section
  titles and corners across System info, the dashboard, the daily routine, the Feature Hub,
  Settings, the chat and the planner follow the theme's look.
- **Animation level** (Standard, Reduced, Minimal), joined with Reduce motion and Android's
  "Remove animations". In 1.18 it controls the home screen's entrance animation (Reduced and
  Minimal skip it); the other animations move onto the new motion tokens in 1.22.
- Under the hood: Gradle 9.9.3, Kotlin 2.5.0, Compose BOM 2026.12.00 and Hilt 2.61.

---

## What's new in 1.17: widget styles and the routine timeline

Full version first (flag `WIDGET_STYLES`; the timeline is part of `DAILY_ROUTINE`).

- **Widget styles** for every AI Launcher widget (to-dos, Today, quick add, dashboard and daily
  routine): long-press the widget ▸ the palette button.
  - Corners: **Rounded**, **Slightly rounded** or **Square**.
  - Background: **Theme** (as before), **Glass** (a frosted veil with a fine edge), **Colour** (18
    swatches or any hex colour, at 10–100% opacity) or **None** (just the text on the wallpaper).
  - A preview on a dark-to-light strip, **Apply** for this widget or **Apply to all**.
  - Text and accents switch to whichever reads better on the chosen background (checked for
    every swatch in every theme); on glass and none they follow the wallpaper, like the clock.
  - Android's own widgets draw their own backgrounds and aren't changed.
- **Daily routine widget as a timeline**, a simpler take on the timeline planners: a coloured
  badge per step joined by a line, the time span ("7:00 – 8:00 (1 h) · now") and the name, and a
  round tick in the step's colour. Steps keep their colours (by kind) in the routine's own screens
  too.

---

## What's new in 1.16: daily routine

Full version first (flag `DAILY_ROUTINE`). Details: [docs/DAY_ROUTINE.md](docs/DAY_ROUTINE.md).

- **Your own day, independent of any calendar:** a schedule for weekdays, another for weekends
  (or any days you choose), each a list of steps with a time, a length and a kind — wake up, gym,
  work, break, study, bed. Start from the weekday and weekend examples or make your own.
- **Today:** the steps in order, what's on now and next, and a tick for each.
- **History, GitHub-style:** a contribution grid of the last 26 weeks, darker on days you did
  more; streaks of complete days; the share of steps done in the last 30 days; tap a day to see
  what you did.
- **Home widget** (Widgets ▸ AI Launcher ▸ Daily routine): today's progress and the next steps,
  ticked off right there.
- **Optional reminders** per schedule: a notification when each step starts, with a Done button
  (one alarm at a time, none unless you turn them on).
- Schedules and history travel in your user profile (To-dos, planner and reminders) and can be
  cleared in Privacy & data. Database version 10 (new tables only).

---

## What's new in 1.15: technical themes, dashboard widgets, quick controls, Feature Hub

Phase 7 of the 2.0 plan, full version first (flag `TECH_UI`). Details and the design rules:
[docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md). (Translations were left out of this phase, as
agreed.)

- **Six technical themes:** Cyber Tech, System Monitor, AI Core, Terminal (monospace), Graphite
  and AMOLED Pro. Colour stands for state (green good, amber warning, red problem), and every
  theme passes the contrast checks in light and dark.
- **Home layouts** (Settings ▸ Home screen & gestures): Standard, **Dashboard** (a live status
  line under the clock: battery, memory, free space, AI) and **Focus** (a larger clock, nothing
  else). Reminders and suggestions, the status line, page dots and the swipe-up hint can each be
  switched on or off. **Reduce motion** (or Android's "Remove animations") turns off the home
  screen's entrance animation.
- **Dashboard widgets** (long-press the home screen ▸ Widgets): System status (CPU, RAM, battery,
  storage), AI status (model, loaded or not, last speed, CPU or GPU) and Device health
  (temperature, storage, memory, battery, worst first). Read every 5 seconds, only while they
  are on screen.
- **Quick controls**: flashlight, Do Not Disturb, internet, Bluetooth, volume, display, battery
  saver, minimal home, dark theme and loading or freeing the AI model, from a gesture, the home
  screen's menu or Settings.
- **Feature Hub** (Settings, the home screen's menu ▸ All features, or search "features"): every
  feature by area, whether this version has it, what it needs, and a way to open it.
- **Onboarding in four steps:** welcome, pick a look (theme, light or dark, home layout), your
  privacy (memory and technical log switches), ready.
- A small design system for the technical screens: status colours and indicators, metric cards,
  a terminal panel, empty, loading and error states and confirmation dialogs. The new screens use
  the status colours, indicators, empty state and confirmation dialog; the rest are ready for
  the next ones.

---

## What's new in 1.14: your profile, and Privacy & data

Phase 6 of the 2.0 plan, full version first (flag `USER_PROFILE`). How to use it:
[docs/EXPORT_IMPORT.md](docs/EXPORT_IMPORT.md); the file format:
[docs/PROFILE_FORMAT.md](docs/PROFILE_FORMAT.md); how data stays on the phone:
[docs/PRIVACY.md](docs/PRIVACY.md).

- **User profile** (Settings ▸ Privacy & data ▸ User profile). Save AI Launcher's settings and
  your data to a file you choose and bring them back, here or on another phone. Nothing is
  uploaded; no account.
  - Formats: **JSON** (recommended, complete), **XML** (the same content), **Markdown** (a
    readable summary, not importable). Encryption with a passphrase is on by default
    (PBKDF2-HMAC-SHA256, 600,000 iterations, AES-256-GCM; the profile's name, date and
    categories are authenticated too).
  - Eleven categories, each optional: home screen and drawer (pages, positions, folders, renamed
    and hidden apps, dock, grid, icons), appearance, gestures, AI settings, memories and assistant
    chats (both off by default), to-dos, planner and reminders, Smart Routines, app organisation,
    search (recent searches only if chosen) and privacy preferences.
  - Import shows a **preview** first: what each category holds, how much is already here, which
    settings change ("appTheme: NEON → AMOLED"), apps that aren't installed, what will be
    skipped. **Merge** (no duplicates), **Replace** or **Restore**.
  - Safe by design: everything is validated first; a **recovery snapshot** (encrypted with an
    Android Keystore key, newest three kept) is saved before every import and reset; the
    database changes run in one transaction; the phone is read back afterwards and compared with
    the file; any failure rolls everything back. Imports never grant permissions, never switch
    routines on, never undo onboarding and never switch to a model that isn't downloaded.
  - Backups made by 1.2-1.13 still import (they are converted to a profile).
  - **Reset settings** to their defaults, keeping your data (a snapshot first).
- **Privacy & data** (Settings ▸ Privacy & data): what AI Launcher keeps on the phone (database
  size, chats, memories, notification digest, searches, routine history, technical log) with a
  button to clear each, the assistant memory switch, and **Delete all data** (Android's "Clear
  storage" for AI Launcher, after typing DELETE).
- The old Settings ▸ Backup & restore is replaced by the above in the full version (the Play
  version keeps it until the feature graduates).

---

## What's new in 1.13: Smart Routines and universal search

Phase 5 of the 2.0 plan, full version first (flags `SMART_ROUTINES` and `UNIVERSAL_SEARCH`).
Details in [docs/AUTOMATION.md](docs/AUTOMATION.md).

- **Smart Routines** (Settings ▸ Automation). "When this happens, do that", on the phone.
  - Triggers: a time on chosen days; the battery dropping below a level; the charger; headphones,
    Bluetooth audio or the car; minutes before a calendar event; an app opened from AI Launcher;
    or only when you run it.
  - Actions: open a folder or an app; suggest apps of a kind on the home screen; the minimal home
    screen on or off; Do Not Disturb; a reminder notification; today's agenda; battery saver
    settings. Up to five per routine.
  - *Ask first* (on by default) posts a notification with Run and Skip. Android doesn't let apps
    open things from the background, so a routine that opens something arrives as a notification
    to tap unless AI Launcher is on screen.
  - Each routine shows a plain preview ("At 09:00 on weekdays → open the Work folder. Asks
    first."), its next and last run, and can be run now, edited, switched off or deleted. Six
    templates to start from. The history keeps the newest 200 runs with what happened.
  - Battery, charger and audio are listened to only while a routine needs them; there is no
    polling.
- **Universal search.** "Search everything" from the home command bar opens one search over
  apps, contacts, to-dos, the planner, reminders, files, assistant chats, memories, AI Launcher's
  and the phone's settings, and the notification digest.
  - Sums and conversions are answered at once; phone numbers put contacts first; questions and
    commands offer to ask the assistant.
  - Results are ranked by match quality and recency, grouped by kind, with filter chips; one
    source can't crowd out the others.
  - Search history is off by default; when on it keeps the last 20 searches on the phone, each
    removable, and turning it off deletes them. Chats, memories and notifications can each be
    left out.
- **Contextual suggestions.** The drawer's suggestions put what fits the moment first: a
  routine's suggestion, the car, headphones, a meeting within 30 minutes, low battery ("Suggested
  · In the car").
- Database version 9: routines, their history and the search history (new tables only).

---

## What's new in 1.12: AI core (memory, troubleshooting, Model Lab)

Phase 4 of the 2.0 plan, full version first (flag `AI_CORE`). Everything still runs on the phone.

- **Contextual memory.** Each memory gets a category (personal, work, this phone, apps,
  productivity, note, temporary), an importance (*Only when asked*, *Normal*, *Always*) and, for
  temporary things ("I parked on level 3 today", "for now"), an expiry after which it deletes
  itself. Saying the same thing again refreshes the memory instead of adding a copy; a fact that
  contradicts an older one ("level 5" after "level 3") replaces it; passwords, PINs and card
  numbers are refused. Only the memories that matter to a request (at most five, about 600
  characters) are sent to the model, next to that request, so the cached system prompt never
  changes when memories do. Settings ▸ Saved memories shows each memory's details, edits it on a
  tap, and exports or imports them as a JSON file; the encrypted backup keeps the details too
  (database version 8).
- **Troubleshooting tools.** Three read-only tools (grouped so the 1.7B model's prompt stays
  short): `get_system_health` (overview, cpu, memory, battery, thermal, storage, network,
  capabilities), `get_app_details` (details or permissions) and `get_model_performance`. Their
  answers come from the phone's readings through fixed rules: why it is hot and what to do, the
  battery drain rate (with the battery history on) and today's screen time per app (with usage
  access; Android doesn't let apps read other apps' battery use, and the answer says so), memory
  pressure, the biggest apps, Wi-Fi signal, whether the phone suits gaming, what slows the AI. A
  reading Android doesn't give is named as such instead of guessed. Common questions ("why is my
  phone so hot?", "what's draining my battery?", "is Instagram allowed to use my camera?", "how
  much space does WhatsApp take up?", "why is the AI so slow?") go straight to the right tool.
- **A sturdier tool pipeline.** Every tool has a time limit (15 s for actions, 30 s for reading);
  a reading tool that fails is tried once more; failures reach the model as codes
  (`not_found`, `permission_needed`, `not_available`, `timeout`) with what the user can do. An
  alarm is called *set* only when Android's next alarm shows it ("Asked the Clock app to set an
  alarm…" otherwise), Do Not Disturb is read back after a change, and a call the model repeats in
  one reply runs once.
- **Model Lab** (Settings ▸ On-device AI, or Android Lab). Compatibility checks with their reasons
  (64-bit Arm, RAM, storage, dot-product and i8mm instructions, Vulkan); a SHA-256 check of the
  model file against its published checksum; reply profiles *Fast*, *Balanced* (Qwen3's
  recommended settings), *Quality* and *Custom* (temperature, top-p, top-k, longest reply), which
  change sampling and length only, never the context or the tools; and benchmarks that load the
  model fresh on the CPU or the GPU and write 64 tokens for a fixed prompt, with load time,
  prompt and writing speed, first word, peak memory and temperature, kept on the phone and
  compared ("The GPU writes 1.3× faster here").
- **Inference Monitor.** What the engine is doing now (loading, reading the prompt, writing), its
  live speed with a one-minute graph, tokens written, time to the first word, the last reply's
  numbers (prompt tokens reused from the cache, reading and writing speed, total time), where
  the model runs, and AI Launcher's memory and thermal state. A Stop button ends a reply. Prompts
  and replies are never shown or stored there.

---

## What's new in 1.11: Android Lab (Developer Mode)

Phase 3 of the 2.0 plan, full version first (flag `DEVELOPER_MODE`). Open it from Settings ▸
Developer Mode, the AI Launcher tools folder, the app drawer's search ("lab", "developer", "logs")
or "Inspect app (Android Lab)" in any app's long-press menu.

- **System Explorer.** Android version and API level, security patch, build number, incremental,
  build date, type and tags, the build fingerprint, manufacturer, model, code name, board,
  hardware, SoC, kernel, runtime, ABIs, bootloader, radio, up time and every feature the phone
  declares. No IMEI, serial number, Android ID or MAC address is read anywhere in the app.
- **App Inspector.** Every app the launcher can see, with search. For each: version name and
  code, target, minimum and build SDK, install and update time, where it was installed from,
  category, the activity it opens with, permissions grouped by how they are granted (runtime
  ones with whether they are allowed), exported components, app, data and cache size (with usage
  access), battery optimisation and the signing certificate's SHA-256. Open it, open its
  settings, share or copy the details, copy the package name, or uninstall through Android's
  dialog. Only what Android tells every app is used; other apps' files and data are never read.
- **Log Center.** AI Launcher's own technical log (Android doesn't let ordinary apps read the
  system's Logcat): model loading with time, size, GPU or CPU, threads and context; each reply's
  speed and prompt-cache use; downloads; which tool ran and how long it took; calendar refreshes;
  GPU fallbacks; crashes; each start. Search, filter by category and level, export as text,
  Markdown or JSON, clear. It keeps the newest 3,000 entries for 14 days (database version 7).
  Nothing personal is logged: no chats, prompts, replies, contacts, notification text, memories,
  calendar names or links, or file names; and every message passes a filter that removes email
  addresses, links, file paths and long numbers. *Record technical logs* turns it off and
  deletes it.
- **Android Environment.** AI Launcher's runtime permissions and special access (usage, all
  files, notifications, accessibility, device admin, exact alarms, Do Not Disturb, battery
  restrictions, standby bucket), whether it is the default home app, widget support, and the
  system APIs it can use: Vulkan, OpenGL ES, biometric class, text-to-speech engines, speech
  recognition (on-device too), the photo picker and the rear camera's Camera2 level.

---

## What's new in 1.10: the device dashboard

Phase 2 of the 2.0 plan, full version first (flag `SYSTEM_DASHBOARD`). System info (swipe left from
the assistant) is now a device dashboard. Each card opens a page:

- **Processor.** How fast each core runs, with its own graph and role (prime, performance,
  efficiency), the load average where the phone shares it, and how often the page reads (½, 1, 2
  or 5 seconds). Android hasn't let apps read CPU *usage* since Android 8, and the page says so
  rather than guessing: it shows clock speed against each core's top speed.
- **Graphics.** The OpenGL ES extension list. GPU load and clock show "Not available on this
  phone" where the driver keeps them private, never 0 %.
- **Memory.** A live graph, memory pressure with advice, how much AI Launcher itself uses
  (including the AI model while it is loaded) and which models suit the phone's RAM.
- **Battery lab.** An opt-in history (level, charging, temperature, kept 7 days on the phone and
  deleted when you turn it off) with 24-hour and 7-day charts, charging sessions (from, to, how
  long, charger, %/h, hottest) and the discharge rate with an estimate of the time left.
  Capacity stays labelled as an estimate.
- **Temperature.** Android's thermal state and headroom, whether the phone is slowing down,
  every temperature sensor the phone lets apps read, the temperature history, advice when it runs
  hot, and an opt-in notification when the battery passes 45 °C or Android reports severe heat.
- **Storage analyser.** Your files by category (images, videos, audio, documents, archives,
  APKs, other), the largest files, files not changed for a year, and a duplicate finder you start
  yourself (same-size files are hashed on the phone). Deleting always goes through Android's own
  confirmation dialog.
- **Sensor lab.** Live readings of any sensor, with units and a graph, only while you watch it.
- **Network and display rows.** Wi-Fi signal, band, standard and link speed (never the network's
  name: that needs location access, which the app doesn't ask for), VPN, private DNS, IPv6;
  every refresh rate, HDR formats, colour space, brightness, dark theme and font size.
- **Diagnostic report.** The whole page as plain text, Markdown or JSON, saved only where you
  choose with Android's file picker. It contains no identifiers or personal content.

Database version 6 adds one table (the battery history); the 5 → 6 migration keeps everything.

---

## What's new in 1.9: privacy first, no account

The first step of the 2.0 plan, in both versions. The notification controls are full version first
(flag `NOTIFICATION_CONTROLS`).

- **No account and no Google services.** Google sign-in, Firebase and the cloud backup are gone
  from both versions, and with them Credential Manager, Google Play services and the Firebase
  activities, provider and `READ_GSERVICES` permission they added to the manifest. Onboarding is
  one *Get started* button. On the first start, what an earlier version's sign-in left on the
  phone is deleted: the saved profile (name, email, photo link), Firebase's saved sign-in, its
  installation ID and Firestore's cache. The encrypted backup file in Settings ▸ Backup & restore
  stays.
- **Nothing in Google Drive backups.** Android's cloud backup leaves out everything the app stores:
  settings, chats, memories, the database and files. A phone-to-phone transfer that you start still
  copies everything (on Android 10 and 11, everything but the AI models). `BackupRulesTest` reads
  both rule files and the manifest to keep it that way.
- **Private notifications stay private.** A notification its app marks as secret (hidden even on
  the lock screen) is never recorded in the digest.
- **Notification controls.** Settings ▸ Notifications, while the digest is on:
  - keep notifications for 6 hours, 24 hours (as before) or 3 days;
  - pause the digest: nothing new is recorded, and what is there expires as usual;
  - leave apps out: their notifications are never recorded, and what was kept from them is
    deleted at once.

  "What did I miss?" follows the shorter time. The Play version keeps 24 hours for everything.
- **Fewer logs.** Release builds strip debug and info log calls, and a failed shortcut query no
  longer logs the app's package name. Debug builds turn on StrictMode.
- **A tracking-library check.** `verifyFullReleaseNoTracking` and `verifyPlayReleaseNoTracking`
  walk every library in the release build and fail if Firebase, Google Play services, or an
  analytics, crash-reporting or advertising SDK ever appears. Every release APK and bundle runs
  them; the report is in `app/build/outputs/privacy/`.

The network is used only to download AI models, to download calendar links you added (full
version), and to send an AI-reply report when you choose to.

---

## What's new in 1.8: memory, spoken replies, gestures, dock and grid

Full version first (flags `ASSISTANT_MEMORY`, `SPOKEN_REPLIES`, `CUSTOM_GESTURES`, `DOCK_AND_GRID`).

**1.8.1:** swiping past the last home page opens the assistant again. In 1.8.0 the two-finger
gesture's detector switched itself off as the panel started to slide in, which changed the home
screen's touch handling mid-swipe and stopped the pager from handing the drag to the panel. It now
stays attached; `HomeSwipeToChatTest` swipes the real home content to keep it that way.

- **The assistant remembers.** "Remember that my car is on level 3", "my wife's birthday is
  4 March, keep that in mind", "FYI I'm vegetarian, make a note of it". Saved at once and shown on
  a card; "what do you remember?" lists them, "forget my car" asks first, then deletes. The model
  can also save with the new `manage_memory` tool when you ask in other words. Memories go into
  the assistant's system prompt (only when they change, so the prompt cache keeps working) and
  are stored on the phone (database version 5), in the encrypted backup file and never in cloud
  backups. Settings ▸ AI assistant ▸ *Memory* switches it off; *Saved memories* lists them to
  delete one or all.
- **Replies read aloud.** *Read replies aloud*: after you use your voice (the default), always,
  or never. The chat now has a microphone too, so you can talk back and forth, and a button to
  stop reading. Your phone's text-to-speech reads with an offline voice only; Markdown is turned
  into plain sentences, and code is not read out.
- **Your gestures.** Settings ▸ Home screen & gestures: choose what *swipe down*, *double-tap* and
  a new *two-finger swipe down* do: notifications, Quick Settings, lock the screen, the
  assistant, search apps, the app drawer, an app you pick, the flashlight, System info, the
  planner or nothing. Until you choose, they keep doing what they did. Swipe up stays the drawer.
- **Dock and grid.** Settings ▸ Appearance: a pill (as before), glass or no dock; the command bar
  inside the dock; 4 to 7 home rows or automatic (rows with apps in them are kept, so fewer rows
  never hide anything); small, medium or large app names in any of the clock fonts.

---

## What's new in 1.7: icon packs, clock styles, blur, music and instant search

Full version first (flags `ICON_CUSTOMIZATION`, `CLOCK_STYLES`, `BLUR_EFFECTS`, `MEDIA_CONTROLS`,
`INSTANT_SEARCH`). Everything is in Settings: *Appearance* for the looks, *Home screen & gestures*
for music controls and instant search.

- **Icon packs.** Any icon pack in the usual format (ADW / Nova / Lawnchair `appfilter.xml`) from
  the Play Store. Apps the pack doesn't cover are drawn on the pack's own backs when it has them,
  so the grid still looks like one set. The pack is read on the phone.
- **Icon shape and size.** Phone default, circle, squircle, rounded square or teardrop for adaptive
  icons; 80–120 % size; and the option to hide app names on the home pages.
- **Clock styles.** Classic, stacked (hours above minutes), analog (a dial beside the date), words
  ("Four thirty-seven") and slim (one thin line), in the default, condensed, serif, monospace or
  bold font, with the battery level (and "charging") beside the date.
- **Blur.** On Android 12+, the home screen blurs as the app drawer opens and while a folder, app
  menu or the home menu is open. The wallpaper also moves a little as you swipe between pages
  (wallpapers wider than the screen).
- **Music controls.** What's playing (Spotify, YouTube Music, podcasts, …) shows as a chip under the
  clock: album art, title, artist, previous / play-pause / next; tap it to open the player. In
  minimal mode it is one line of text. It reads the phone's media sessions, which Android only
  shows to an app with notification access (the digest itself can stay off).
- **Instant search.** While you type in the command bar, a card above the app results answers
  without the model:
  - sums: `15% of 2400`, `(3+4)*2`, `200 + 10%`, `2^10`, `sqrt 81` (tap to copy)
  - conversions: `5 km in miles`, `72f to c`, `2 kg to lb`, `1.5 l in cups`, `500 mb to gb`,
    `100 mph in km/h`, `90 minutes in hours`
  - contacts (call or message), phone settings pages ("wifi", "bluetooth", "dark mode", "battery"),
    open to-dos and files by name

  Enter still asks the assistant. Everything is looked up on the phone.

---

## What's new in 1.6.1: better answers to general questions

Full version first (flag `BETTER_ANSWERS`).

- **General questions get real answers.** The old system prompt was written around phone actions,
  and the 1.7B model read it as "only help with the phone": asked to compare RAM and storage, or
  how credit scores work in India, it replied that it had no access to that information. With the
  flag on, the assistant gets a new prompt that tells it to answer facts, explanations, advice,
  maths and code from its own knowledge, to write what it is asked for (an email, a meal plan)
  straight away, and to say it is offline only for live information such as news or weather.
  Phone actions (alarms, reminders, to-dos, the planner, messages, apps) work as before; schedule
  questions are handled by the app (below). Seven wordings were measured on the real Qwen3-1.7B
  (see *Verification performed*).
- **"Which model can my phone run?"** A new read-only tool, `get_device_info`, gives the model
  this phone's specs (model, Android version, processor, GPU, RAM, storage, battery) and a verdict
  for each downloadable model: *best*, *good*, *tight* or *too big* for this phone's memory, and
  whether there is room to download it. Questions that name this phone and one of its parts
  ("which LLM can my phone run?", "is my battery running low?", "does my phone have enough RAM
  for games?") read these details first, and the model answers with them: left to decide, the
  1.7B model often skipped the lookup or made up a battery level. "Battery level", "phone specs"
  and "how much storage do I have" show the details instantly.
- **Questions about your own time.** "When am I free tomorrow?", "Do I have any meetings on
  Friday?" and "What's on my calendar?" open that day's plan (with its free slots) or today's
  agenda directly, and the model answers from it. With the new prompt the model itself tended to
  reply "I'll check your schedule" without checking. Requests that add, move or cancel something
  still go to the model.
- **Sturdier tool calls.** When the model writes a tool call that isn't valid JSON (seen:
  `{"name": "get_device_info", "arguments": {""}}`), the tool name is still recovered. When it
  calls a tool that doesn't exist (asked to write an email, it tried `write_email`), it is told so
  the way a tool would answer and writes the reply itself; only that reply reaches the chat.
- With the flag off (the Play version), the prompt, the tool list, the quick commands and the
  tool-call parsing stay as in 1.6.0.

---

## What's new in 1.6: sliding panels, chat customization, more calendars

Full version first (flags `CHAT_PANELS`, `CHAT_CUSTOMIZATION`, `MORE_CALENDARS`).

- **Sliding panels.** The assistant and System info are panels beside the home pages, like the
  Discover feed on a Pixel. Past the last page, the assistant follows your finger as you drag and
  settles with your swipe's speed; a short pull snaps back. Drag on to System info and back, one
  panel at a time. Back and Home slide them away. Everything that opens the assistant (the command
  bar, voice, clipboard actions, shares, the planner) now slides the panel in.
- **Compact message bar.** Thinking mode is a small round button, so the message box gets almost
  the whole row.
- **Chat background.** The tune button in the chat's top bar: plain, your wallpaper, or a photo
  (Android's photo picker, no storage permission), with a veil you set so messages stay readable.
- **Assistant behaviour.** In the same sheet: the assistant's name, short / balanced / detailed
  answers, a friendly / professional / playful tone, your own instructions (up to 600 characters,
  added to the system prompt after its rules), and "Think before answering". *Show the full system
  prompt* shows exactly what the model gets. The default settings keep the original prompt byte
  for byte, so the prompt cache is unaffected.
- **More calendars.** Settings ▸ Calendars lists every calendar on the phone (Google, Outlook,
  Exchange, Samsung, local, CalDAV) with a switch for each and a choice of calendar for new
  reminders. Outlook's calendars appear once *Sync calendars* is on in the Outlook app. Any
  calendar with a link (.ics or webcal: Outlook.com published calendars, iCloud, Proton,
  Fastmail, school timetables, sports fixtures) can be subscribed to and refreshes every six
  hours, and .ics files can be imported. Recurring events, exceptions, moved occurrences, time
  zones (including Outlook's Windows zone names) and all-day events are handled. Their events
  appear in "Summarize my day", the planner and the Today widget. The database moves to version 4
  (two new tables).

---

## What's new in 1.5: System info

A page after the AI chat, in the **full** version first (flag `SYSTEM_INFO`). From the home screen,
swipe left past the last page to the assistant, then swipe left again; swipe right (or Back) to
return. The assistant's top bar and the *AI Launcher* tools folder also open it.

- **At a glance**: the phone's name, Android version and chip, with rings for battery, RAM and
  storage.
- **Battery**: level, charging state and source, time to full, health, temperature, voltage,
  current draw, estimated capacity, charge cycles (Android 14+) and technology.
- **Processor**: chip name, cores grouped by type (e.g. 1 × Cortex-X3, 3 × Cortex-A715, 4 ×
  Cortex-A510) with top speeds, each core's live speed, a one-minute "clock load" graph,
  architecture, governor and instruction sets.
- **Graphics**: GPU name and vendor (from OpenGL ES), OpenGL ES and Vulkan versions; live load
  and clock on phones that expose them (Adreno).
- **Memory and storage**: RAM installed, usable, used (with a one-minute graph) and available,
  swap (zRAM); storage capacity, used and free, including SD cards.
- **Display, device, software, network, temperature & power, cameras, features and sensors**:
  resolution, density, size, refresh rate, HDR; brand, model, code name, SoC, board; Android
  version and API level, security patch, build, kernel, bootloader, ABIs, up time; connection
  type and speed estimate; thermal state and battery saver; each camera's megapixels and focal
  length; NFC, eSIM, UWB, fingerprint and other features; every sensor.

Live values refresh every second while the page is open and stop when you leave it. *Copy all*
puts the whole report on the clipboard. Everything is read on the phone through public Android
APIs that need no permission; nothing that identifies the phone (serial number, IMEI, Android ID,
MAC address) is read, and nothing is saved or sent anywhere.

---

## What's new in 1.4: to-do widgets and smart folders

In the **full** version first; the Google Play version gets them after they have been tried on a
phone (see "How new features reach the Play version" in [docs/PLAY_RELEASE.md](docs/PLAY_RELEASE.md)).
Each is behind a flag in `app/build.gradle.kts`: `TODO_WIDGETS`, `HOME_DRAG_AND_DROP` and
`SMART_FOLDERS`.

- **To-do widgets**, drawn by the launcher itself in your theme's colours. Long-press the wallpaper
  ▸ *Widgets* ▸ *AI Launcher*:
  - **To-do list**: overdue first, then due today, then by priority. Tick items off (they stay
    struck through for ten minutes, so a mis-tap is easy to undo), tap one to edit it, or tap +.
    The tune button (long-press the widget) limits it to one list, e.g. *Shopping*.
  - **Today**: the block of your day plan that is on now (or next), and what is due today.
  - **Add a to-do**: a bar that opens the to-do editor in one tap.

  They resize and move like any widget, and update the moment a to-do changes (in the planner, by
  the assistant, or on another widget).
- **Drag and drop on the home screen**: long-press an app or folder and move your finger.
  - Drop it on an empty cell to move it, or at the screen edge to go to the next page (past the
    last page, a new page is added).
  - Drop an app on another app to make a folder: it's named after their shared category
    ("Social") and opens so you can rename it. Drop an app on a folder to put it inside.
  - Drop it on the dock to pin it there.
  - Lift your finger without moving to get the usual menu.
- **Smart folders** that fill themselves. In the folder editor, choose *Fills itself*:
  - **New apps**: installed in the last 7, 14 or 30 days
  - **Not used lately**: not opened for 30, 60 or 90 days (long-press an app to uninstall it)
  - **Most used**: your 8, 12 or 16 most opened apps of the last four weeks
  - **By category**: every app in one of the drawer's categories (Games, Social, …)
  - **AI Launcher tools**: assistant, *My day*, planner, to-dos, *Catch up*, Private Space,
    widgets and settings, as one folder

  The usage rules use Android's Usage access when you allow it (it stays on the phone), and
  otherwise the launches made from AI Launcher. Smart folders show a small sparkle badge, never
  include Private Space apps, and can be turned back into a regular folder (*Pick apps myself*).

The database moves to version 3 (`Migration2To3` adds two nullable columns), so nothing you have
set up changes.

---

## What's new in 1.3: Google Play version

The app now builds in two versions from the same code (Gradle product flavors):

- **`full`** (application ID `com.ailauncher`): installed directly from an APK. Every feature,
  unchanged.
- **`play`**: ready for Google Play. It has its own application ID, declares no storage permission
  (the file tools search only folders the user picks with Android's folder picker), drops the
  unused camera permission, and has no Google sign-in or cloud backup. A Gradle check
  (`verifyPlayReleasePlayPolicy`) fails the build if a permission Play restricts ever reaches its
  manifest, or if a release has nowhere to send reports of AI replies.

New in both versions:

- **Report** under every assistant reply (Google Play's AI-generated content policy): pick a reason,
  add details, and choose whether to include your question. The reply is hidden on the phone at
  once; the report goes to the developer's Google Form in the background, or opens an email draft
  if no form is configured.
- **Privacy policy** and **open-source licences** screens in Settings. The policy's single source is
  `docs/privacy-policy.md`, which GitHub Pages can publish for the Play listing.
- A prominent disclosure before the app opens Accessibility settings, a "can make mistakes"
  notice in the assistant, and a short safety rule in its system prompt.

The full publishing guide, with suggested answers for every Play Console form, is
[docs/PLAY_RELEASE.md](docs/PLAY_RELEASE.md).

---

## What's new in 1.2

An incremental update of the 1.1 code base: every existing feature, tool contract and test is kept.

- **One text field everywhere.** `LauncherTextField` / `LauncherCommandBar` (`BasicTextField` +
  `TextFieldState`) replace every input: home command bar, drawer search, chat, folder name and
  description, to-do and planner editors, rename and backup passphrase dialogs. The placeholder
  shows only while the field is empty *and* unfocused, never wraps, and there is a one-tap clear.
  **Cursor fix:** the cursor used to trail behind the letter just typed because each keystroke made
  a round trip through a ViewModel `StateFlow`; the text state now lives in the ViewModel as a
  `TextFieldState` that the field edits synchronously, and search reads it through `snapshotFlow`.
- **Multi-page home** (`HorizontalPager`) with a page indicator above the dock, add / remove /
  reorder pages, and Home snapping back to page 1. Apps, folders and **widgets** are placed on a
  4- or 5-column grid (`HomeItemEntity`); widgets come from a searchable, grouped picker, go through
  the system bind and configure flows, and can be resized or removed after a long-press.
- **Custom folders** with a name, a purpose ("apps for my job") and an accent colour: a drawer tab,
  folders on home pages or in the dock, and "open my Work folder" from the assistant.
- **Motion:** apps open with a clip-reveal from the tapped icon; the drawer follows your finger and
  settles on a low-bounce spring behind a scrim; the command bar morphs into the chat input
  (`SharedTransitionLayout`); a 160 ms dim/scale-out precedes double-tap lock, and the clock,
  pages, dock and command bar spring back in one after another on unlock.
- **Seven new offline tools:** `list_unused_apps`, `find_largest_files`,
  `query_files_by_activity`, `manage_todo`, `manage_planner`, `summarize_notifications`,
  `contact_action`, plus a **To-dos & Daily Planner** screen and planner blocks / urgent to-dos in
  `get_today_agenda`.
- **On-device context:** an opt-in notification digest (badges, one-tap OTP / meeting / parcel
  pills, deleted after 24 h), "Share → AI Launcher" for text and PDFs, clipboard suggestions when
  you focus the command bar, five predicted apps in the drawer, app shortcuts in the long-press
  menu, and a biometric **Private Space** for hidden apps.
- **Model switcher** (Qwen3 0.6B / 1.7B / 4B, or any imported `.gguf`) and optional **GPU offload
  (Vulkan)** with an automatic CPU fallback.

---

## Features

### Launcher
- **Real HOME app**: `MAIN`/`HOME`/`DEFAULT` filter, `singleTask` + `stateNotNeeded`, and a transparent
  `Theme.Material3.DayNight.NoActionBar` window with `windowShowWallpaper`, so the live/static
  wallpaper renders natively behind Compose. Settings has a `RoleManager.ROLE_HOME` request button.
- **Home screen**: swipeable pages (page 1 has the clock and date, a next-alarm/reminder pill,
  notification pills and a to-do/planner glance chip), a page indicator, a 5-slot dock shared by
  apps and folders, and the **AI Command Bar**. The bar doubles as instant fuzzy app search,
  offers voice input when an offline recognizer exists, and suggests actions for what is on the
  clipboard (open link, call, summarize, extract tasks, …) when you focus it.
- **Pages, grid and widgets**:
  - 4 or 5 columns; 48–52 dp icons with optional Android 13 themed (monochrome) icons; one-line
    12 sp labels with a wallpaper shadow
  - long-press the wallpaper ▸ *Home pages* to add, remove or reorder pages; Home returns to page 1
  - long-press the wallpaper ▸ *Widgets* for every installed widget grouped by app, with previews
    and search. `LauncherAppWidgetHost` handles `ACTION_APPWIDGET_BIND`, configuration activities
    and `startListening`/`stopListening`; long-press a widget for resize handles, page moves and
    removal
- **Custom folders**: create from the drawer's *Folders* tab, the home menu, an app's long-press
  menu or (full version) by dropping one app onto another (name, description, accent colour,
  searchable multi-select app list). Open a folder to see its purpose and apps, add/remove apps,
  edit, pin to the dock, add to a home page or delete it. Smart folders fill themselves (new apps,
  not used lately, most used, a category, or the launcher's own tools).
- **To-do widgets** (full version): a to-do list, *Today* and an *Add a to-do* bar, drawn by the
  launcher and listed first in the widget picker.
- **Readable on any wallpaper**: text colour follows `WallpaperColors` (or a Light/Dark override)
  and is never relied on alone:
  - every word on the wallpaper carries a thin light edge (dark text) or a crisp drop shadow (light
    text); before 1.23 these were wide halos
  - chips get a backing of the opposite polarity
  - optional top and bottom gradients shade the regions that hold text
  
  So a wallpaper that is light overall but dark behind the clock no longer hides it. Status-bar
  icon colour is applied when a screen *resumes*, never "restored" when one is disposed, which
  removes the race that left dark icons over dark screens after navigation.
- **Gestures**: swipe up drags the drawer open, swipe down opens notifications, swipe left past the
  last page opens the AI chat, double-tap locks the screen (after a 160 ms dim/scale-out), and
  long-press opens the home menu.
  - Double-tap lock prefers `AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN`, which keeps biometric
    unlock working. It falls back to `DevicePolicyManager.lockNow()`.
- **App drawer** (an overlay of the home screen that tracks your finger, with a spring settle and
  a backdrop scrim):
  - an **A–Z** grid or list with a draggable letter fast-scroller
  - an **AI Smart Categories** view with a live "AI is organizing…" banner
  - a **Folders** tab, a **Suggested** row of five predicted apps (launch habits with a 7-day
    half-life, time of day, weekday/weekend, and headphones / Bluetooth / car audio), and unread
    badges
  - typo-tolerant fuzzy search (prefix, acronym, subsequence, edit distance, Unicode-aware)
  - pull down at the top to close
- **Long-press menu**: the app's own shortcuts (`LauncherApps.getShortcuts`), Pin to / Remove from
  dock (with reordering), Add to home screen, Add to folder, Change category (a manual override
  the AI never replaces), Rename, Move to Private Space, App info and Uninstall.
- **Private Space**: hidden apps live behind a `BiometricPrompt` (fingerprint, face or the device
  PIN), in the drawer and in Settings.
- **App launch animation**: `LauncherApps.startMainActivity` with the icon's bounds and
  `ActivityOptions.makeClipRevealAnimation` (scale-up fallback).
- **Live package sync**: a runtime `BroadcastReceiver` (`PACKAGE_ADDED/REMOVED/CHANGED/REPLACED`)
  plus `LauncherApps.Callback`, debounced into one incremental Room sync. New installs trigger
  incremental AI categorization.

### To-dos & Daily Planner
A screen reachable from the home glance chip, the drawer (search "todo" or the Folders tab) and the
assistant's result cards. *To-dos*: quick add, lists (Inbox, Errands, …), priorities, due dates,
overdue / today / upcoming / no-date sections. *Day plan*: a timeline of your time blocks, calendar
events (read-only, with permission) and free slots between 08:00 and 21:00; tap a free slot to plan
it. The assistant reads and edits the same data through `manage_todo` and `manage_planner`.

### Notifications, sharing and contacts
- **Notification digest** (opt-in, with a disclosure first): a `NotificationListenerService` keeps
  the title and text of recent notifications in Room for 24 hours, on-device only. It powers unread
  badges, home pills for one-time codes (copy), meeting links (join) and parcel tracking numbers
  (track), and `summarize_notifications` ("what did I miss?"). Turning it off deletes the data.
- **Share → AI Launcher**: `text/plain` and `application/pdf` open in the assistant with
  *Summarize*, *Extract tasks* and *Ask about it*. PDF text is extracted on-device with
  `PdfRenderer` (Android 15+).
- **Contacts**: "call mum", "text Sam I'm running late", "WhatsApp Alex" find the contact after a
  `READ_CONTACTS` check and always show a confirmation card first.

### Themes & minimal mode
Settings → Appearance has a live-preview theme picker:

| Theme | Look |
|---|---|
| **Material You** | Colours from your wallpaper (Android 12+; Classic colours on 10/11). |
| **Classic** | Indigo and violet accents, light or dark. |
| **AMOLED** | True-black surfaces (dark-only); keeps wallpaper accents on Android 12+. |
| **Colourful** | Vibrant multi-hue palette, gradient clock, colour-coded drawer categories. |
| **Neon** | Deep-night surfaces, gradient outlines, neon category colours (dark-only). Its clock glowed cyan until 1.23. |
| **Mono** | Black, white and greys, with a hairline clock. |

Other appearance options:
- **Light or dark**: System, Light or Dark (disabled for the dark-only themes).
- **App icons**: Original, Themed or Greyscale. Themed tints Android 13 monochrome icons with the
  theme; apps without one are shown in greyscale.
- **Home screen text**: Auto, Light or Dark.
- **Text shade**: the readability gradients.

**Minimal mode** turns the home screen into words: a thin clock, favourites as large text (typing
filters them into search results), and an underlined command bar. The drawer becomes text-only
lists.

Every scheme sets all Material roles explicitly. `ColorSchemeContrastTest` enforces WCAG AA in
each theme: 4.5:1 for every text/background pair, 3:1 for icons and outlines. It also covers the
category colours, and the home chips over black, grey and white wallpaper.

### On-device AI
- **Model switcher**: Qwen3 **0.6B** (fastest), **1.7B** (recommended) or **4B** (best quality,
  8 GB+ RAM), all Q4_K_M, or any `.gguf` you import. Each keeps its own download state; switching
  frees the loaded model and the next request loads the new one. With `CUSTOM_MODELS` (1.37) an
  import is checked first and chats in its own format (Llama 3, Gemma, Phi, DeepSeek, ChatML).
- **Processor**: *CPU Only (Safe Default)* or *GPU Offload (Vulkan)*. The Vulkan backend is loaded
  only when you choose it; if there is no usable GPU, loading fails, or the driver crashes the
  launcher, the engine falls back to the CPU on its own and Settings says why.
- **Model onboarding**:
  - a WorkManager foreground (`dataSync`) download from Hugging Face, pinned to a commit
  - progress, speed and ETA, with pause/resume (HTTP `Range`) and SHA-256 verification
  - optional import of a local `.gguf` file, validated by its magic bytes (1.37: its header is
    read and checked against the phone before it is copied)
  - a "Skip — use the launcher without AI" path that keeps the launcher usable
- **Dual-mode Qwen3**:
  - *Fast Action* (`enable_thinking=false` + `/no_think`; T 0.7, top-p 0.8, top-k 20)
  - *Reasoning* (`enable_thinking=true`; T 0.6, top-p 0.95, top-k 20), with `<think>` content shown
    in a collapsible **Thought process** accordion
- **AI chat**:
  - streaming Markdown replies and persistent history in Room
  - quick-action chips ("Set alarm for 7 AM", "Organize my apps", "Summarize my day", …)
  - inline **confirmation cards** for every tool with side effects
  - a live RAM/status chip with an auto-unload countdown
- **Smart categorization**:
  1. the app's own `android:appCategory`
  2. package/keyword heuristics, for an instant first pass
  3. Qwen3 in batches with a **GBNF grammar** that only admits
     `{"<packageName>": "<Category>"}` for the batch's exact package names

  Categories are persisted per package and computed once per install.
- **Resource protection**:
  - lazy loading and memory-mapped weights
  - a q8_0 KV cache (half the RAM of f16)
  - an **auto-unload watchdog** (3 min by default, configurable) and `onTrimMemory` unloading
  - a free-RAM check before loading
  - thermal and battery-saver thread throttling
  - foreground requests pre-empt background categorization

### Backup
- **No account.** Nothing needs the network or a sign-in (removed in 1.9, with Firebase).
- **User profile** (1.14, full version): export and import of settings and chosen data as JSON,
  XML or Markdown, encrypted or not, with preview, merge or replace, recovery snapshots and
  verification ([docs/EXPORT_IMPORT.md](docs/EXPORT_IMPORT.md)).
- **Encrypted backup file** of settings, dock, hidden apps, aliases, AI categories and memories:
  - Encryption: PBKDF2-HMAC-SHA256 (600k iterations) feeding AES-256-GCM, keyed by your passphrase.
  - Destination: a file you pick (Storage Access Framework). Nothing is uploaded.
- **Android backup:** nothing goes to the Google Drive backup; a phone-to-phone transfer copies
  everything (`data_extraction_rules.xml`, `backup_rules.xml`).

---

## Architecture

```
presentation/          Jetpack Compose + ViewModels (MVVM)
  home/ drawer/ folders/ planner/ chat/ model/ onboarding/ settings/ components/ navigation/ theme/
        │  observes StateFlow / calls use cases & repositories
        ▼
domain/                Pure Kotlin: no Android framework types
  model/               AppInfo, ChatMessage, ToolInvocation, EngineState, LlmException, …
  repository/          AppRepository, ChatRepository, ModelRepository, HomeLayout/Folder/Dock,
                       Todo/Planner, AppUsage, File, NotificationDigest, Contact, Shortcut (interfaces)
  ai/                  LlmEngine (interface), Qwen3PromptBuilder, ModelOutputParser,
                       ToolDefinitions, ToolRouter, QuickCommandParser, SystemPrompts,
                       DateRangeParser, ArgumentGrounding
  usecase/             ChatAgent (agent loop), CategorizeAppsUseCase, HeuristicCategorizer,
                       AgendaBuilder, FreeSlots
  home/ notifications/ clipboard/ suggestions/   HomeGridPlanner, NotificationSmartExtractor,
                       ClipboardAnalyzer, AppSuggestionRanker (all pure, unit-tested)
  action/              ActionExecutor, LauncherNavigator (interfaces)
        ▲  implemented by
        │
data/                  Android implementations
  llm/                 LocalLlmEngine, LlamaNative (JNI), DeviceResources, GpuOffloadGuard
  local/               Room: entities, DAOs, AppDatabase (v2 + Migration1To2)
  preferences/         DataStore settings & model config
  packages/            PackageRepository, PackageChangeReceiver, Coil icon fetchers, shortcuts
  home/ widgets/       home layout, folders, dock, LauncherWidgetHost
  usage/ files/ notifications/ contacts/ productivity/ share/
  backup/ chat/ reminders/ download/ categorize/ actions/ system/
        │
        ▼ JNI
app/src/main/cpp/      llama_jni.cpp (JNI bridge) → llm_engine.cpp (C++ engine) → llama.cpp b12651
                       (+ libggml-vulkan.so on arm64, loaded only for GPU offload)
```

**Agent loop (`ChatAgent`)**:

```
user text ─► QuickCommandParser ──match──► tool card (no LLM; works without the model)
    │
    └─► Qwen3PromptBuilder (ChatML + <tools>) ─► LocalLlmEngine.generate() ── stream ──►
        ModelOutputParser ─► answer │ <think> │ <tool_call> ─► ToolRouter (validate & normalise)
            ├─ read-only tool (agenda, files, unused apps, lists, digest): run, feed
            │  <tool_response>, generate again; the card shows the full result with buttons
            └─ side-effect tool: confirmation card ─► ActionExecutor ─► Android APIs
```

---

## Getting started

### Requirements
- Android Studio (latest stable) or the command line with **JDK 17+**.
- Android SDK packages: `platforms;android-37.1`, `ndk;29.0.14206865` (NDK r29), `cmake;3.31.6`.
  Android Studio and AGP install them automatically when their licences are accepted.
- An arm64 phone with **6 GB+ RAM** recommended. Qwen3-1.7B needs about 1.4 GB of free RAM while
  loaded (0.6B about 0.7 GB, 4B about 3.2 GB).
- For the optional Vulkan backend (on by default for arm64): a host C/C++ compiler (gcc or clang,
  used to build ggml's shader generator) and network access for the first configure, which fetches
  the pinned Vulkan-Headers and SPIRV-Headers tags. The NDK's `glslc` compiles the shaders. Set
  `ggml.vulkan=false` for a CPU-only build.

### Clone & build

```bash
git clone --recurse-submodules <this-repo-url>
```

If you already cloned without `--recurse-submodules`, fetch the pinned llama.cpp:

```bash
git submodule update --init --depth 1
```

```bash
./gradlew :app:assembleFullDebug
```

```bash
adb install -r app/build/outputs/apk/full/debug/app-full-debug.apk
```

For the Google Play version, build an app bundle (see [docs/PLAY_RELEASE.md](docs/PLAY_RELEASE.md)):

```bash
./gradlew :app:bundlePlayRelease
```

Then press Home and pick **AI Launcher**, or use *Settings ▸ Make AI Launcher your home app*.

The first native build compiles llama.cpp, seven arm64 CPU variants, the arm64 Vulkan backend
(about 1,200 compute shaders) and the x86_64 emulator build, which takes a while. Later builds are incremental. Native code is always compiled
optimised, even for debug builds, because llama.cpp is unusably slow at `-O0`.

#### Where llama.cpp comes from (in order)
1. `llama.cpp.dir=/path/to/llama.cpp` in `local.properties` (handy for llama.cpp development)
2. the git submodule at `app/src/main/cpp/llama.cpp` (pinned to tag **b12651**)
3. if neither exists (e.g. a "Download ZIP" checkout), CMake downloads the `b12651` tarball

#### `local.properties` keys (all optional, never committed)

```properties
sdk.dir=/path/to/Android/sdk
llama.cpp.dir=/path/to/llama.cpp
ggml.vulkan=true                                  # false = CPU-only native build
vulkan.headers.dir=/path/to/Vulkan-Headers        # offline builds; default: fetch tag v1.4.369
spirv.headers.dir=/path/to/SPIRV-Headers          # default: fetch tag vulkan-sdk-1.4.363.0
play.application.id=io.github.example.ailauncher # Google Play version (permanent once uploaded)
support.email=you@example.com                      # privacy policy contact; email fallback for reports
report.form.url=https://docs.google.com/forms/…   # in-app AI-reply reports, see docs/report-form.md
release.store.file=/path/to/release.jks
release.store.password=…
release.key.alias=…
release.key.password=…
```

The same keys can be passed as `-P` Gradle properties or environment variables
(`RELEASE_STORE_FILE`, …).

---

## The on-device AI engine

| | |
|---|---|
| Models | Qwen3-0.6B Q4_K_M (396,705,472 bytes, SHA-256 `ac2d9771…524a`, commit `50968a44`) · **Qwen3-1.7B Q4_K_M (default)** (1,107,409,472 bytes, `b139949c…1897`, commit `d7f544ee`) · Qwen3-4B Q4_K_M (2,497,281,312 bytes, `f6f85177…813a`, commit `22c9fc8a`) |
| Source | `huggingface.co/unsloth/Qwen3-*-GGUF`, each pinned to a commit. The official Qwen repos publish no Q4_K_M for these sizes. |
| Location | `filesDir/models/<id>.gguf`, imports in `filesDir/models/imported/`. Never in the cloud backup; copied by a phone-to-phone transfer on Android 12+. |
| Runtime | llama.cpp **b12651** using the `llama_batch_ext` / `llama_process` API; CPU by default, Vulkan when GPU offload is on |

**Runtime CPU dispatch.** arm64 builds use `GGML_BACKEND_DL` + `GGML_CPU_ALL_VARIANTS`: ggml ships
seven CPU kernels, from armv8.0 through armv8.2 (dotprod/fp16) and armv8.6 (i8mm) to armv9
(SVE2/SME). It picks the fastest one the SoC supports at runtime, so newer phones get the fast
kernels and older ones never hit an illegal instruction inside the launcher process.

AGP only packages `SHARED` libraries, so `CMakeLists.txt` builds ggml's `MODULE` backends as
`SHARED`. `jniLibs.useLegacyPackaging = true` extracts them to `nativeLibraryDir`, where the engine
scans for them. Without both, the variants are compiled but never shipped.

**Selective backend loading.** `LlmEngine::InitBackends` scores the `libggml-cpu-*.so` variants and
loads only the best one; it never touches `libggml-vulkan.so`. `EnableGpuBackend()` loads Vulkan the
first time a model is loaded with GPU offload on.

**GPU offload (Vulkan, arm64).** With the toggle on, all layers are offloaded (`n_gpu_layers`) to
the first Vulkan device; on the CPU path an explicit empty device list keeps llama.cpp away from
the GPU. Fallbacks, all automatic:
1. no Vulkan device: load on the CPU;
2. GPU load throws: retry on the CPU;
3. the driver crashes the process: `GpuOffloadGuard` writes a marker before the GPU load and the
   first GPU generation; finding it at the next start switches the setting back to CPU only.

The reason is shown under *Settings ▸ On-device AI ▸ Processor*, and the status sheet shows where the
model runs. The NDK r29 `glslc` lacks cooperative-matrix and integer-dot extensions, so those
shader variants are skipped at build time (ggml detects this).

**`llm_engine.cpp` features**:
- **Prefix KV caching.** The longest common token prefix with the previous request is reused.
  System prompts are kept free of the clock so the ~1k-token tools block is evaluated once, and
  `ChatAgent.warmUp()` pre-fills it when the chat opens. With `CHAT_CONTEXT` (1.36),
  `ConversationWindow` picks the earlier questions (the last five whole, older ones folded five at
  a time into lines) so that each prompt starts with the one before it, and the fixed prefix is
  counted once with the model's tokenizer (`LlmEngine.countTokens`); the rest uses
  `TokenEstimate`, which is never below Qwen3's own count on the measured samples.
- **Grammar-constrained sampling** with rejection sampling: the expensive full-vocabulary grammar
  check runs only when needed.
- **UTF-8-safe streaming.** Multi-byte characters are never split across callbacks.
- **Cancellation** through the llama abort callback, so even a long prompt evaluation stops
  promptly, plus KV bookkeeping that survives an aborted batch.

**`LocalLlmEngine` (Kotlin)**:
- All native calls run on one 16 MB-stack inference thread; coroutine cancellation maps to
  `stopGeneration()`.
- An idle watchdog unloads the model after N minutes, shown as a countdown in the chat status sheet.
- `onTrimMemory` triggers an unload.
- Loading is refused when free RAM is insufficient.
- Threads (default 4 performance cores) are throttled at `THERMAL_STATUS_MODERATE` and in battery
  saver.
- Background work is refused when the device is hot.

---

## Tools & prompting

`Qwen3PromptBuilder` is a byte-exact Kotlin port of the Jinja chat template embedded in the GGUF.
This includes Python-style `tojson` separators, `reasoning_content` handling across multi-step tool
use, and grouped `<tool_response>` turns. It is verified against fixtures rendered with jinja2.

`ChatPrompts` (1.37, `CUSTOM_MODELS`) writes the same conversation for an imported model in its own
format, detected from `tokenizer.chat_template` by `ChatFormats` in llama.cpp's order: the tool
instructions join the system turn, tool calls stay `<tool_call>` blocks in the assistant's turn,
and tool results become a user turn of `<tool_response>` blocks. Each format's output is checked
against fixtures rendered by llama.cpp's `llama_chat_apply_template`
(`tools/chat-format-fixtures`). Qwen3 models still go through `Qwen3PromptBuilder` unchanged.

| Tool | Arguments | Android API |
|---|---|---|
| `set_alarm` | `hour`, `minute`, `label?`, `days?` | `AlarmClock.ACTION_SET_ALARM` + `EXTRA_SKIP_UI` |
| `set_timer` | `seconds`, `label?` | `AlarmClock.ACTION_SET_TIMER` |
| `create_reminder` | `title`, `datetime` (ISO) or `in_minutes` → `timestampMillis` | `CalendarContract.Events` + `Reminders` when a writable calendar exists; otherwise Room + exact `AlarmManager` + notification, re-armed after reboot |
| `launch_app` | `appName` | fuzzy match → `getLaunchIntentForPackage()` |
| `toggle_setting` | `wifi` / `bluetooth` / `flashlight` / `dnd`, `state?` | `CameraManager.setTorchMode`, `Settings.Panel`, notification policy |
| `sort_apps` | none | background categorization (WorkManager) |
| `get_today_agenda` | none (read-only) | calendar instances + reminders + next alarm + planner blocks + urgent to-dos, fed back to the model |
| `list_unused_apps` | `inactiveDays?` (default from Settings, 30) | `UsageStatsManager` (with Usage access) merged with the launcher's own launch log; card with Open / Hide / Uninstall |
| `find_largest_files` | `limit` (15), `fileType` (all, video, image, audio, document, archive) | MediaStore sorted by `SIZE`; card with Open / Share |
| `query_files_by_activity` | `filterMode` (`unused_since`, `downloaded`, `opened_or_clicked`, `modified_range`), `unusedDays?`, `startDateIso?`, `endDateIso?`, `fileType` | MediaStore (`IS_DOWNLOAD` on 30+) and the launcher's `RecentFileAccessEntity` log |
| `manage_todo` | `action` (add, complete, delete, list), `title?`, `listName?`, `priority?`, `dueIso?`, `todoId?` | Room `TodoItemEntity` |
| `manage_planner` | `action` (schedule_block, reschedule, remove_block, get_day_plan), `dateIso?`, `startTime?`, `durationMinutes?`, `title?`, `blockId?` | Room `PlannerBlockEntity` + calendar events + free slots |
| `summarize_notifications` | `appName?` (read-only) | the opt-in on-device digest (last 24 h) |
| `contact_action` | `action` (call, sms, whatsapp), `contactName`, `message?` | Contacts provider → `ACTION_CALL` (or `ACTION_DIAL` without `CALL_PHONE`), `smsto:`, WhatsApp |
| `get_device_info` | none (read-only; `BETTER_ANSWERS` builds only) | the System info page's reader (`Build`, `/proc`, memory, storage, battery, GPU) plus a verdict per model from `ModelAdvice`, fed back to the model |
| `manage_memory` | `action` (save, list, forget), `text?` (`ASSISTANT_MEMORY` builds, 4096-token context) | Room `MemoryEntity`; list is read-only and fed back, save runs at once, forget asks first |
| `get_system_health` | `topic` (overview, cpu, memory, battery, thermal, storage, network, capabilities) (read-only; `AI_CORE` builds, 4096-token context) | System info's readers, battery history, storage analyser, usage stats → `HealthReport` findings, fed back to the model |
| `get_app_details` | `appName`, `aspect?` (details, permissions) (read-only; `AI_CORE`) | fuzzy match → the App Inspector's reader → `AppToolReport` |
| `get_model_performance` | none (read-only; `AI_CORE`) | the engine's live state, last reply's stats and Model Lab benchmarks → `ModelPerformanceReport` |

**Token budget.** The full tool block is ~1,730 tokens, so it is used when the context is ≥ 3072
tokens. *Auto* context (the new default) is 4096 on phones with 6 GB+ RAM and 2048 otherwise; at
2048 a compact profile with the original seven tools plus `manage_todo` (~1,060 tokens) keeps
room for the conversation. The system prompt still contains no clock, so the prefix KV cache keeps
follow-up turns fast. With `AI_CORE` the three troubleshooting tools add about 250 tokens (a
typical request's prompt goes from ~2,170 to ~2,420 tokens), and memories ride on the latest user
turn instead of the system prompt, so saving one doesn't invalidate the cache.

**Argument grounding.** Replaying the real model showed slot errors a 1.7B model makes: "tomorrow"
scheduled for today, "two months" as 2 days, a hallucinated list name. `ArgumentGrounding` lets
unambiguous dates, times, durations, ranges and list names from the user's own words override the
model's values. Day-plan questions for another day ("when am I free tomorrow?") are rerouted from
`get_today_agenda` to `manage_planner(get_day_plan)`.

`ToolRouter` accepts what a 1.7B model actually emits (numbers as strings, `"7:30 pm"`, weekday
names, relative or absolute times) and validates it strictly. Two fixes came from replaying the
real model:
- invented repeat `days` for one-off alarms are dropped unless the user asked for repetition;
- an absolute `datetime` beats a stray `"in_minutes": 0`.

`QuickCommandParser` handles common commands ("open camera", "timer 5 min", "alarm at 7am",
"flashlight on", "open my Work folder", "add milk to my errands list", "largest videos",
"what did I miss", "call mum") instantly, even before the model is downloaded.

---

## Permissions

| Permission | Why |
|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | Model downloads, calendar links you add, AI-reply reports you send. Inference is offline. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, `WAKE_LOCK` | Resumable model download worker |
| `SET_ALARM` | `set_alarm` / `set_timer` through the clock app |
| `SCHEDULE_EXACT_ALARM`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED` | Local reminders (inexact fallback if exact alarms are denied) |
| `READ_CALENDAR`, `WRITE_CALENDAR` | Reminders in the user's calendar and "Summarize my day". Requested only when used. |
| `CAMERA` | Declared for OEM builds that gate the torch; `setTorchMode` itself needs no runtime grant |
| `ACCESS_NOTIFICATION_POLICY` | Do Not Disturb toggle |
| `EXPAND_STATUS_BAR` | Swipe-down notification shade fallback |
| `REQUEST_DELETE_PACKAGES` | Long-press ▸ Uninstall |
| `PACKAGE_USAGE_STATS` (special access) | `list_unused_apps` and suggested apps. Optional; the launcher's own launch log is used without it. |
| `READ_MEDIA_IMAGES` / `_VIDEO` / `_AUDIO` (`READ_EXTERNAL_STORAGE` ≤ 32) | File tools. Requested from the tool card or Settings. |
| `MANAGE_EXTERNAL_STORAGE` (optional special access) | Include documents and archives in file searches |
| `READ_CONTACTS`, `CALL_PHONE` | `contact_action`, requested on confirmation. Without `CALL_PHONE` the dialer opens instead. |
| `BIND_NOTIFICATION_LISTENER_SERVICE` (user-granted) | Opt-in notification digest, after a disclosure. Data stays on-device and is purged after 24 h. |
| `USE_BIOMETRIC` | Private Space unlock |
| `REQUEST_INSTALL_PACKAGES` (full version only) | Clones: the helper in the clone space installs a copy of an app after you confirm on Android's install screen |
| `<package>.permission.CLONE_SPACE` (signature, full version only) | Only AI Launcher itself can send requests to its helper in the clone space |
| `<queries>` `MAIN`+`LAUNCHER`, clock intents, widget providers, `VIEW */*`, WhatsApp, … | Package visibility on Android 11+ without `QUERY_ALL_PACKAGES` |

The optional accessibility service is used **only** for the lock-screen and notification-shade
global actions. It cannot read window content. A prominent disclosure dialog is shown before
sending the user to Accessibility settings.

---

## Testing

```bash
./gradlew :app:testFullDebugUnitTest :app:testPlayDebugUnitTest
```

```bash
./gradlew :app:lintFullDebug :app:lintPlayDebug
```

The JVM unit tests cover:
- the Jinja-parity prompt builder
- output and tool-call parsing, the tool router, and quick commands
- fuzzy search, backup crypto, and categorization parsing/grammar
- the Markdown parser
- theme contrast (WCAG AA for every theme), the wallpaper text-colour logic, and settings
  persistence and migration
- the exact prompts `ChatAgent` sends; these are exported to `app/build/prompt-fixtures/` for
  replay (one fixture per new tool, plus the full and compact tool prefixes)
- v2: the Room 1 → 2 migration (Robolectric, from the exported v1 schema), the new tools' routing
  and argument grounding (including verbatim real-model outputs), quick commands, date-range and
  day parsing, the notification extractor, clipboard analysis, app suggestions, the home grid
  planner, the agenda builder, free slots and the model catalog
- 1.5: System info: /proc/cpuinfo, /proc/meminfo and CPU range parsing, core names and clusters,
  clock load, size and speed formatting, the page's sections and "Copy all" text, and the swipe
  from the assistant (which ignores swipes on text fields and sideways-scrolling rows)
- 1.4: the Room 2 → 3 migration (from the exported v2 schema, with folders, apps and widgets on
  the pages), smart-folder rules and their storage, the drop planner, to-do widget ordering and
  the *Today* overview, and `HomeDragAndDropTest`, which drives real touch input through the home
  screen: long-press and drag onto an app (new folder), a folder, a smart folder and an empty
  cell; long-press and release for the menu; tap to open; and the to-do widget's buttons

**Screenshot test.** `ThemeScreenshotTest` uses Robolectric native graphics to render the home
screen, drawer and theme picker in every theme. The variants are minimal mode, light/dark/banded
wallpapers, themed/greyscale icons, a second home page, a 5-column grid with a folder and widget
placeholders, and the drawer's Folders tab. It fails on crashes or blank frames and writes PNGs to
`app/build/outputs/screenshots/` for review.

**JNI integration test.** `LlamaNativeHostTest` builds the same `llama_jni.cpp` / `llm_engine.cpp`
for the desktop and drives it through the real Kotlin `LlamaNative` declarations with a real GGUF.
It is skipped unless configured. Build the host bridge first:

```bash
cmake -S tools/llm-host-harness -B build/host -G Ninja -DLLAMA_CPP_DIR=$PWD/app/src/main/cpp/llama.cpp
```

```bash
cmake --build build/host
```

Then run the test:

```bash
./gradlew :app:testFullDebugUnitTest --tests '*LlamaNativeHostTest*' -Pailauncher.test.nativeDir=$PWD/build/host -Pailauncher.test.model=/path/to/qwen3-1.7b-q4_k_m.gguf
```

**Host harness.** Replay prompts (e.g. the exported fixtures) against the model:

```bash
build/host/llm_host_harness --model /path/to/model.gguf app/build/prompt-fixtures/fast_alarm.txt app/build/prompt-fixtures/fast_launch.txt
```

---

## Verification performed

1.30.0 (full version: the low-power look; both versions: start-up profile and lighter background work):

- `assembleFullRelease` builds a **23.3 MB APK**, version 1.30.0 (33), signed with the same key,
  16 KB aligned, with **the same 27 permissions as 1.29.0**; the Play APK has its 19. Both
  versions pass `verify…NoTracking` (225 libraries); the Play version passes
  `verifyPlayReleasePlayPolicy`. **616 JVM unit tests pass on both versions** (1 JNI host test
  skipped unless configured; the 4 accessibility tests run in the full version only). Zero Kotlin
  compiler warnings. Lint has `OldTargetApi` and the same notices that newer releases exist; no
  code notices, and no `NewApi` findings for Android 10. The database is unchanged (version 10);
  no network code was added, and `domain/` still has no Android imports.
- Start-up profile: `assets/dexopt/baseline.prof` in the release APK grew from 12,714 to 14,894
  bytes. `profgen dumpProfile` with the release mapping lists **2,393 of AI Launcher's own
  methods**, among them `MainActivity.onCreate`; 1.29 had 192, picked up only from libraries.
- New tests:
  - `LowPowerRulesTest` (6): by default the look follows battery saver, with no haptics while it
    is on; Always and Off do what they say; it never adds motion (Reduced and Minimal stay as
    chosen); the 1.26 switch turned off means Off; without the feature, battery saver works as in 1.26; it
    drops only the gradient and texture layers and keeps the theme's colours.
  - `AccessibilityAuditTest` (4, each screen at 100% and 200% text): the Personalization Studio,
    Clock Studio, the Wallpaper Studio and the Command Center. Across the 8 views it checked 110
    tappable elements, and each has a name and a touch area of at least 48 dp. The test fails if
    a screen shows fewer than 4 tappable elements, so a screen that didn't draw can't pass.
- Screenshots: the low-power setting showing "on now" (Material You dark); the Aurora preset's
  home in the low-power look, without its gradient and texture (compare `home-preset-aurora`);
  and the motion settings at 200% text (Classic light) (`ThemeScreenshotTest`).
- Found and fixed while testing: the AI engine's countdown kept ticking every second while the
  launcher was in the background (it now stops when not visible). The low-power look silenced
  only the folder pop-up's vibration, not long-press vibrations (the launcher's haptic feedback
  is now off while it is on).

1.29.0 (full version: the Personalization Studio):

- `assembleFullRelease` builds a **23.3 MB APK**, version 1.29.0 (32), signed with the same key,
  16 KB aligned, with **the same 27 permissions as 1.28.0**; the Play APK has its 19. Both
  versions pass `verify…NoTracking` (225 libraries); the Play version passes
  `verifyPlayReleasePlayPolicy`. **606 JVM unit tests pass on both versions** (1 JNI host test
  skipped unless configured). Zero Kotlin compiler warnings. Lint has `OldTargetApi` and the same
  notices that newer releases exist; no code notices. The database is unchanged (version 10);
  looks are a JSON file with the app's files and the change history a JSON file in no-backup
  storage; no network code was added, and `domain/` still has no Android imports.
- New tests (7, `PersonalizationTest`): every setting is in exactly one section or kept outside
  them (privacy, data and phone state); sections are captured and found separately; Reset puts
  back only its own section (resetting Appearance keeps the motion level inside the theme
  settings); a change records only the values it changed, so undoing it keeps later changes in
  other sections and in the same object, and the history keeps the last 20; times read "Just
  now", "5 min ago", "Yesterday" and so on; looks apply only the sections chosen and get unique
  names; a damaged value keeps the current one and unknown paths are dropped; the looks file
  round-trips as JSON and as Markdown (with readable rows such as the accent in hex) and refuses
  other files, damaged files and files from a newer version with a clear message.
- Screenshots: the hub with your look, recent changes and Undo (Material You dark), the sections
  with what is set, their editors and Reset (Cyber Tech), saved looks with previews in their own
  colours, export and the backup link (Liquid Glass), and an untouched launcher with nothing to
  reset (Material You light) (`ThemeScreenshotTest`).
- Found and fixed while testing: undoing an older change also undid later changes in the same
  section (a change now keeps only the values it changed, with a test); the looks' small
  previews wrapped the time onto two lines and were too dark to tell apart (the preview now
  scales as a whole and shows each look's accent); the Backup card said looks stay on this phone,
  but a phone-to-phone transfer brings them along (now said); a bounded read that needed Android
  13 was replaced by one that works on Android 10.

1.28.0 (full version: the Wallpaper & Lock Screen Studio):

- `assembleFullRelease` builds a **23.2 MB APK**, version 1.28.0 (31), signed with the same key,
  16 KB aligned, with **27 permissions: the 26 of 1.27.0 plus `SET_WALLPAPER`** (normal, granted at
  install). The Play APK doesn't declare it. Both versions pass `verify…NoTracking` (225
  libraries); the Play version passes `verifyPlayReleasePlayPolicy`. **599 JVM unit tests pass on
  both versions** (1 JNI host test skipped unless configured). Zero Kotlin compiler warnings. Lint
  has `OldTargetApi` and the same notices that newer releases exist; no code notices. The
  database is unchanged (version 10); the studio's picture, edit and kept wallpapers are files in
  the app's no-backup storage; no network code was added, and `domain/` still has no Android
  imports.
- New tests (14):
  - Studio rules: zoom, adjustments, tint, texture and text stay in range and the text keeps what
    you typed (trimmed only when drawn); framing fills the screen and panning stops at the
    picture's edges; a big photo opens at a size that fills the screen within the memory budget;
    brightness, colour, tint, blur, darker corners and textures change the pixels as they should;
    the palette finds the main colours and an accent; the readability check names busy or bright
    areas; the two clear text positions stay out of the phone's clock, notifications and
    shortcuts at the largest size, and are the default; support notes and Restore follow what
    the phone allows (`WallpaperStudioTest`).
  - The renderer (Robolectric with real graphics): the preview and the wallpaper come out at the
    asked size; framing shows the chosen part; adjustments reach the bitmap; lock text is drawn on
    a copy, only near its position, and never on the home picture; the preview finds the
    picture's colours (`WallpaperRendererTest`).
- Screenshots, drawn by the real renderer from a sample photo: the Picture page with the home
  preview and guides (Material You dark), lock text in the lock preview labelled "Preview only"
  (Classic light), Adjust with blur, darker corners, tint and grain (Liquid Glass), the palette
  and readability (Cyber Tech), and the empty studio (Studio light) (`ThemeScreenshotTest`).
- Found and fixed while testing: in the screenshots the guide labels and the "Preview only" chip
  covered the preview's clock (labels now sit on the bands' edges and the caption below the
  phone), the empty prompt overlapped the mock icons (the mock appears once there is a picture,
  and the empty phone is one tap target), and the lock text's default position sat inside the
  shortcuts area (now under the clock, with a test); typing a space in the lock text was undone
  at once (the text is now kept as typed); Lint asked for the KTX `createBitmap`; failures that
  were silently ignored (saving the edit or backup note, opening the phone's picker, drawing the
  preview) are now logged or shown.

1.27.0 (full version: Clock Studio, Battery Studio and the widget library):

- `assembleFullRelease` builds a **23.1 MB APK**, version 1.27.0 (30), signed with the same key,
  16 KB aligned, with **the same 26 permissions as 1.26.0**. Both versions pass `verify…NoTracking`
  (225 libraries); the Play version passes `verifyPlayReleasePlayPolicy`. **585 JVM unit tests
  pass on both versions** (1 JNI host test skipped unless configured). Zero Kotlin compiler
  warnings. Lint has `OldTargetApi` and the same notices that newer releases exist; no code
  notices. The database is unchanged (version 10), the clock and battery choices live in one
  stored value each that is left out while it is the default, no new network code was added, and
  `domain/` still has no Android imports.
- New tests (21):
  - Clock rules: every kind has faces and the studio offers all 15; the five 1.7 faces keep their
    stored names, and a build without the studio draws Classic; sizes, opacity and colours stay
    in range; seconds tick only when shown and while effects may run; the date line follows the
    date and day switches; the second zone says the city, the time and "tomorrow" or "yesterday"
    (`ClockDesignTest`).
  - Battery rules: every style is named and Classic stays the default; thresholds stay in range
    with very low under low; states follow the thresholds; the glow pulses only while charging and
    when effects may run; the words say only what Android reports, with no level when none is
    reported (`BatteryDesignTest`).
  - The widget library: the new widgets belong to the library and fit their minimum sizes; each
    Apps source picks its apps in its order without hidden ones, and an empty dock falls back to
    the most used; the source is read from the widget's option; quick actions are Android's panels
    and the wallpaper picker; the month starts on the chosen day and covers every day
    (`WidgetLibraryTest`).
  - The studio's draft: it starts as the saved settings and writes back only its own fields;
    applying brings values into range; each tab's Reset keeps the other tab (`ClockStudioDraftTest`).
  - Stored settings: the clock and battery designs round-trip, and the defaults are not stored
    (`SettingsPreferencesTest`).
- Screenshots: the 15 faces in two galleries; Flip on Material You, Geometric on glass with Tokyo
  (Classic light), Split with seconds and London (Cyber Tech), Circular on a textured card (Liquid
  Glass); the Clock Studio (Flip, Material You dark) and Battery Studio (Ring, Classic light); every
  battery style in dark and light; the Date, Apps, Quick actions and Search widgets, with the
  month and labelled apps in Classic light (`ThemeScreenshotTest`).
- Found and fixed while testing: Lint flagged the home clock's `modifier` parameter after the
  optional ones (`ModifierParameter`), so it now comes first; the seconds and the charging glow
  were guarded so previews and screenshots never animate forever.

1.26.0 (full version: the Command Center, app launch styles and motion):

- `assembleFullRelease` builds a **22.9 MB APK**, version 1.26.0 (29), signed with the same key,
  16 KB aligned, with **the same 26 permissions as 1.25.0**. Both versions pass `verify…NoTracking`
  (225 libraries); the Play version passes `verifyPlayReleasePlayPolicy`. **564 JVM unit tests
  pass on both versions** (1 JNI host test skipped unless configured). Zero Kotlin compiler
  warnings. Lint has `OldTargetApi` and the same notices that newer releases exist (Gradle,
  core-ktx 1.20.0, Coil 3.7.0); no code notices. The database is unchanged (version 10), the new
  choices live in one stored value that is left out while it is the default, no new network
  code was added, and `domain/` still has no Android imports.
- New tests (21):
  - Motion rules: the defaults keep Standard motion and folders from the icon; a build without
    the engine moves exactly as 1.25 did; Enhanced only where the engine is; speed and haptics
    follow the choices; battery saver lightens only when allowed (Enhanced plays as Standard,
    haptics and continuous effects stop); calmer levels pick calmer launches (Minimal opens apps
    with no animation, Reduced with a fade) (`MotionRulesTest`).
  - Motion tokens: Enhanced settles with one small bounce and more depth; speed stretches
    durations and slows springs; battery saver stops pulsing (`MotionTokensTest`).
  - The Command Center: favourites are the dock without hidden or repeated apps; recents are
    latest first and leave out favourites; typing finds apps by name, your own names and typos;
    the shortcuts open Android's panels and the launcher's editors; the battery line says when it
    charges (`CommandCenterTest`).
  - Cards from the icon: a card opens out of the icon and ends in place; without an icon it rises;
    without movement it only fades; an Enhanced overshoot never turns it inside out; a pulled-down
    card closes past a quarter of its height or on a fling; each launch style picks Android's
    animation, falling back when the icon isn't known (`OriginPopupTest`).
  - Stored settings: the motion choices round-trip; the defaults are not stored, so older
    versions read nothing new; unknown or unreadable values fall back to the defaults
    (`SettingsPreferencesTest`).
- Screenshots: the Command Center in Material You dark, Classic light (typing) and Liquid Glass;
  a folder opened from its icon in Cyber Tech and Classic light; Settings ▸ Motion found by
  searching "app launch" (`ThemeScreenshotTest`).
- Found and fixed while testing: the Liquid Glass Command Center let the home screen show through
  its shortcuts, so floating cards are now at least 95% opaque; Lint (Play) flagged the clock line
  reading the phone's language once instead of following changes (`NonObservableLocale`), so it
  now reads the screen's configuration.

1.25.0 (full version: theme presets, gradients, textures and high contrast):

- `assembleFullRelease` builds a **22.9 MB APK**, version 1.25.0 (28), signed with the same key,
  16 KB aligned, with **the same 26 permissions as 1.24.0**. Both versions pass `verify…NoTracking`
  (225 libraries); the Play version passes `verifyPlayReleasePlayPolicy`. **543 JVM unit tests
  pass on both versions** (1 JNI host test skipped unless configured). Zero Kotlin compiler
  warnings. Lint has `OldTargetApi` and the same notices that newer releases exist (Gradle,
  core-ktx 1.20.0, Coil 3.7.0); no code notices. The database is unchanged (version 10), the new
  choices live in the theme's existing stored value, no new network code was added, and
  `domain/` still has no Android imports.
- New tests (25):
  - The presets: the brief's seven, in order, with unique ids, in range, light only where the
    theme has a light version, accents from the named swatches; presets and Reset keep the user's
    animation and contrast; out-of-range values come back into range; a build without the flags
    draws none of it (`ThemePresets2Test`).
  - Textures: every texture shows without covering everything, the same tile every time, tiles
    join without a seam (columns and rows, sharp and soft), softer is smoother (`TextureTilesTest`).
  - Contrast: High reaches 7 to 1 for text and 4.5 for outlines on every surface of every theme,
    light and dark, with its own accent and each of the 13 swatches; Standard leaves a theme as it
    was; Liquid Glass at High is readable over black, white and grey wallpapers; the new presets
    are readable (`ContrastAndBackdropTest`).
  - Backdrops: no gradient or texture takes screen text below the level, or below what it had,
    at full strength in every theme, mode, colour and texture tested; a backdrop is still drawn
    where there is room; the home screen gets a gentler share, quieter at High contrast
    (`ContrastAndBackdropTest`).
  - Chat: presets by name ("apply the Aurora preset"), contrast and textures in words; every
    contrast and texture change has an Undo that puts it back; a kept value reads the same again;
    a build without the flags says so (`LauncherActionsTest`, `LookChangesTest`).
  - Stored settings: the new fields round-trip; a 1.24 theme reads with no gradient, standard
    contrast and no texture; unknown or out-of-range values fall back (`SettingsPreferencesTest`).
- Screenshots: the editor with the new presets and the gradient, contrast and texture controls;
  five presets on the home screen over dark and light wallpapers; settings and System info with a
  backdrop; High contrast in Classic light and Liquid Glass dark; a gallery of all eleven textures
  (`ThemeScreenshotTest`).
- Found and fixed while testing: the look planner reads a kept value again, and "LIQUID_GLASS"
  then matched the Liquid Glass preset's id, so "switch to the Liquid Glass theme" lost its Undo;
  a theme's own name now wins (`aKeptValueReadsTheSameAgain`).

1.24.0 (full version: requests of several steps and launcher actions in chat):

- `assembleFullRelease` builds a **22.8 MB APK**, version 1.24.0 (27), signed with the same key,
  16 KB aligned, with **the same 26 permissions as 1.23.0**. Both versions pass `verify…NoTracking`
  (225 libraries); the Play version passes `verifyPlayReleasePlayPolicy`. **518 JVM unit tests
  pass on both versions** (1 JNI host test skipped unless configured). Zero Kotlin compiler
  warnings. Lint has `OldTargetApi` and three notices that newer releases exist (Gradle 9.9.4,
  core-ktx 1.20.0, Coil 3.7.0); no code notices. The database is unchanged (version 10), no new
  network code was added, and `domain/` still has no Android imports.
- New tests (29):
  - Words to actions: favourites, folders (a to-do list stays a to-do list), every look, Android
    settings screens ("open settings" stays the Settings app), find only for apps
    (`LauncherActionsTest`).
  - Plans: the brief's two examples become their steps in order; steps mix with the older quick
    commands; "open Tom and Jerry" and a message with "and" in it stay one request; at most five
    steps; "it" is the app of the step before, or of the conversation; without one, the model
    answers (`LauncherActionsTest`).
  - Looks: every change's Undo, parsed again, puts the setting back; two columns turn a list
    drawer into a grid; what can't be done says why; "already so" is said, not redone; presets
    point to Settings ▸ Theme (`LookChangesTest`).
  - Ranking: an exact name beats an app used far more; use breaks a tie; two equally good names
    with no history ask which one; your names for apps, typos and kinds of app; nothing close
    gives the nearest names (`AppResolverTest`).
  - The action table: every tool has exactly one entry; the model is told only about its own
    tools (its prompt is unchanged); what ran at once before 1.24 still does (`ActionRegistryTest`).
  - In the chat: the brief's example runs every step in order without the model; a failed step
    skips the rest; when one step asks first, every change waits; "it" in the next message; with
    the flag off nothing changes (`ActionPlanAgentTest`).
- Screenshots: a two-request plan with its cards (matches with reasons, Undo buttons) and the
  drawer style screen with 2 to 6 columns on one row (`ThemeScreenshotTest`).

1.23.0 (full version: readable home text and the empty-page tip; the glass chat fix in both):

- `assembleFullRelease` builds a **22.8 MB APK**, version 1.23.0 (26), signed with the same key,
  16 KB aligned, with **the same permissions as 1.22.0**. Both versions pass `verify…NoTracking`
  (225 libraries); the Play version passes `verifyPlayReleasePlayPolicy`. **489 JVM unit tests
  pass on both versions** (1 JNI host test skipped unless configured). Zero Kotlin compiler
  warnings. Lint has `OldTargetApi` and, new since 1.22, two notices that newer releases exist
  (Gradle 9.9.4, Coil 3.7.0); no code notices. The database is unchanged (version 10), and no new
  network code was added.
- The cause of the home screen showing through the assistant was proven with a test that fails
  on 1.22's code: the panel's progress, first read before the screen's width was known, stayed 0
  ("expected 1.0, but was 0.0"), so the home layer never faded. `HomePanelsTest` now reads it that
  way and checks it follows the assistant and System info.
- New tests:
  - Text colour: in Auto, dark text needs the phone's hint and light colours; a mostly dark
    wallpaper with the hint gets light text; the user's Light or Dark always wins
    (`WallpaperPolarityTest`). Wallpaper text has no shadow wider than 4 px in the full version
    (`ColorSchemeContrastTest`).
  - Empty-page tip: on a card with a close button that calls back; off, an empty page shows
    nothing; without the feature, the old text without a card; not on the first page
    (`EmptyPageTipTest`). The setting round-trips and is on by default (`SettingsPreferencesTest`).
- Screenshots: the reported tip before (dark text with a white glow on a dark, lettered
  wallpaper) and after (light text, the tip on a card with ×); the tip on Liquid Glass with a
  light wallpaper; the Neon theme without the clock glow (`ThemeScreenshotTest`).

1.22.0 (full version: settings sections, motion levels and dashboard insights):

- `assembleFullRelease` builds a **22.8 MB APK**, version 1.22.0 (25), signed with the same key,
  16 KB aligned, with **the same permissions as 1.21.0**. Both versions pass `verify…NoTracking`
  (225 libraries); the Play version passes `verifyPlayReleasePlayPolicy`. **481 JVM unit tests
  pass on both versions** (1 JNI host test skipped unless configured). Zero Kotlin compiler
  warnings, and lint has no notices besides `OldTargetApi`. The database is unchanged (version
  10), and no new network code was added.
- New tests:
  - Settings: fourteen sections, each with settings; unique ids and a title on every entry; a
    section with nothing this build can show is left out; the words people use find the right
    setting, every word must match, titles rank first, and words split on punctuation
    (`SettingsCatalogTest`).
  - Motion: Standard moves without bouncing, Reduced fades instead of moving, Minimal changes
    things at once, and a calmer level is never slower (`MotionTokensTest`).
  - Dashboard: a trend compares the newest third of the history with the oldest third and needs
    enough readings; a status needs a reading; the status levels; AI readings are never shown as
    zero before they are measured; readings from the engine; the engine's state in words
    (`DashboardInsightsTest`).
  - The new drawer options (number of suggestions, label weight, background opacity, opening)
    round-trip and are clamped (`SettingsPreferencesTest`).
  - Five new screenshots (dashboard overview with insights, AI performance measured and not yet
    measured, a hot phone, drawer options), looked at one by one: they caught a status pill
    centred instead of right-aligned, and "Charging" shown twice on the battery ring.
- The Compose compiler report (`-PcomposeReports=true`) shows every named restartable composable
  skippable.

1.21.0 (full version: the daily assistant):

- `assembleFullRelease` builds a **22.7 MB APK**, version 1.21.0 (24), signed with the same key,
  16 KB aligned, with **the same permissions as 1.20.0**. Both versions pass `verify…NoTracking`
  (225 libraries); the Play version passes `verifyPlayReleasePlayPolicy`. **464 JVM unit tests
  pass on both versions** (1 JNI host test skipped unless configured). Zero Kotlin compiler
  warnings, and lint has no notices besides `OldTargetApi`.
- New tests:
  - The day planner: the event or planner block on now first, a routine step that isn't for
    working, a to-do only with 15 free minutes (overdue, then due today, then high priority,
    then the oldest; never one due later), getting ready for what starts within 15 minutes,
    done and missed items left out of the timeline, and the work apps, to-dos and focus for work
    mode (`DailyAssistantTest`). The card payloads and the device card's rows (`AssistantCardsTest`).
  - Wording: the "next step", "work mode" and "slow phone" phrasings reach the right command,
    short follow-ups ("what now?", "What's next?", "what should I do about it") still go to the model, nothing
    changes with the flag off, and the model's tool list doesn't grow (`DailyAssistantCommandsTest`).
  - The agent: the quick commands answer without the model, Do Not Disturb is offered with a
    confirm card only when it is off, regenerate replaces only the last answer and isn't offered
    after an action (`DailyAssistantAgentTest`).
  - Three new screenshots, looked at one by one: they caught titles out of line next to the
    larger "now" dot, the work step listed under the meeting after it, a third button wrapping to
    its own line, a tonal button the same colour as the card, and "Check this phone's phone
    health".

1.20.0 (full version: the widget kit and the widget editor):

- `assembleFullRelease` builds a **22.7 MB APK**, version 1.20.0 (23), signed with the same key,
  16 KB aligned, with **the same permissions as 1.19.0**. Both versions pass `verify…NoTracking`
  (225 libraries); the Play version passes `verifyPlayReleasePlayPolicy`. **439 JVM unit tests
  pass on both versions** (1 JNI host test skipped unless configured). Zero Kotlin compiler
  warnings, and lint has no notices besides `OldTargetApi`.
- New tests:
  - Sizing: the most each size can show, Auto expanding only when wide, a chosen density stepping
    down but never up (checked over a grid of sizes), the editor's preview sizes, and a style
    going to one widget, its group or every launcher widget, never to apps or Android's widgets
    (`WidgetSizingTest`).
  - Stored looks: every new option round-trips, only what differs is written, broken values and
    keys from a later version fall back or are skipped; the new widgets' groups, sizes and which
    ones take live readings (`WidgetStyleTest`). "clock" now reads as the Clock widget
    (`SmartFolderEngineTest`).
  - Widget kit: the Battery widget's lines and the missing readings it leaves out, the one-line
    summaries, every accent readable (3:1) on light, dark and mid-tone grounds, text sizes, and
    titles only from Standard up (`WidgetKitTest`). Expanded Up next adds the routine's next step
    and progress (`HomePartsTest`).
  - Seven new screenshots, looked at one by one: they caught a cut-off battery label at 2 × 1, the
    clock's empty right side in one row, a cut-off details line in System Terminal and empty space
    in Expanded Up next, all fixed before the release.

1.19.0 (full version: home layouts and app drawer styles):

- `assembleFullRelease` builds a **22.6 MB APK**, version 1.19.0 (22), signed with the same key,
  16 KB aligned, with **the same permissions as 1.18.0**. Both versions pass `verify…NoTracking`
  (225 libraries); the Play version passes `verifyPlayReleasePlayPolicy`. **425 JVM unit tests
  pass on both versions** (1 JNI host test skipped unless configured). Zero Kotlin compiler
  warnings, and lint has no notices besides `OldTargetApi`.
- New tests:
  - Drawer looks: a drawer from before 1.19 keeps its look, columns follow the style and stay in
    range, and tabs and the letter index show only where they make sense. Choosing a look keeps
    the older grid-or-list and column settings in step (`DrawerLookTest`).
  - Arrangement: stable sorts that keep name order for ties, recently used within 3 days once
    per app, and new apps limited to the user's own from this week. A restored phone shows no
    new apps; also the "+N" preview (`DrawerArrangementTest`).
  - Stored settings: the look stored and round-tripped, nothing extra stored when the older
    settings say it, the older settings winning when only they changed, and broken or newer
    values falling back to them (`SettingsPreferencesTest`).
  - Home parts: the order of Today's items, Next and "all done", times for 12 and 24 hours, a
    step ending at midnight, reminders tomorrow and later in the week, past alarms left out, an
    empty day, the readout's four bars and unknown values. Without the flag, the new layouts and
    parts stay out (`HomePartsTest`).
  - Thirteen new screenshots: the six drawer styles in six themes, the Drawer style page, the
    layout sketches, and Productivity and Technical on dark and light wallpapers.

1.18.0 (full version: design system, signature themes and the theme editor):

- `assembleFullRelease` builds a **22.6 MB APK**, version 1.18.0 (21), signed with the same key,
  16 KB aligned, with **the same permissions as 1.17.0**. Both versions pass `verify…NoTracking`
  (225 libraries); the Play version passes `verifyPlayReleasePlayPolicy`. **405 JVM unit tests
  pass on both versions** (1 JNI host test skipped unless configured). Zero Kotlin compiler
  warnings, and lint has no notices besides `OldTargetApi`: the toolchain moved to Gradle 9.9.3,
  Kotlin 2.5.0, Compose BOM 2026.12.00 and Hilt 2.61. Kotlin 2.5's check for ignored results is
  met with a `bestEffort` helper for the deliberately ignored clean-up calls; Hilt's annotation
  processor gets Kotlin's 2.5 metadata reader (build time only).
- New tests: the look of every theme, nullable look fields following the theme, hex parsing,
  clean-up of out-of-range values, drafts, presets and reset keeping the animation level
  (`ThemeStudioTest`); all 12 accent swatches readable in every theme, extreme custom accents
  nudged to readable, every background style, glass over black, white and grey wallpapers, the
  panel opacity floor, the calmest animation request winning, and dark-by-default themes
  (`StudioColorsTest`); the theme editor's look stored and removed when default, and broken
  stored values falling back safely (`SettingsPreferencesTest`). Twenty new screenshots: the four
  signature themes in dark and light (System info over a wallpaper and the routine history), a
  custom accent with a deep background and sharp corners, the editor in Studio and in Cyber
  Minimal, and the Liquid Glass home screen.

1.17.0 (full version: widget styles and the routine timeline):

- `assembleFullRelease` builds a **22.5 MB APK**, version 1.17.0 (20), signed with the same key,
  16 KB aligned, with **the same permissions as 1.16.0**. Both versions pass `verify…NoTracking`
  (225 libraries); the Play version passes `verifyPlayReleasePlayPolicy`. Zero Kotlin compiler
  warnings; lint has no errors (besides `OldTargetApi`, the same notices of newer Gradle, Kotlin,
  Hilt and Compose releases as 1.16). **390 JVM unit tests pass on both versions** (1 JNI host
  test skipped unless configured).
- New tests: old widget values read as before and default styles are written the old way; styles
  round-trip with any list name (colons, tildes, commas); unknown or broken style parts fall back
  to the default; square means no corners; which text colour each background gets (theme, solid
  colours, see-through colour, glass and none on light and dark wallpapers); text at least 4.5:1
  and accents at least 3:1 on all 18 swatches in all twelve themes. Four screenshots: square glass
  (Material You), slightly rounded sand colour (Classic, light), no background (Cyber Tech) and
  square navy (Graphite), each with the timeline widget.

1.16.0 (full version: daily routine):

- `assembleFullRelease` builds a **22.5 MB APK**, version 1.16.0 (19), signed with the same key,
  16 KB aligned, with **the same permissions as 1.15.0** (the two new receivers are not
  exported). Both versions pass `verify…NoTracking` (225 libraries); the Play version passes
  `verifyPlayReleasePlayPolicy`. Zero Kotlin compiler warnings. **384 JVM unit tests pass on both
  versions** (1 JNI host test skipped unless configured). Lint has no errors; besides
  `OldTargetApi` it now lists newer releases of Gradle (9.9.3), Kotlin (2.5.0), Hilt (2.61) and
  the Compose BOM (2026.12.00), which came out after 1.15 and are left for a separate upgrade.
- New tests: each day finds its schedule; names, days and shared days are checked (with the
  schedule being edited not clashing with itself); steps know whether they are done, now, next,
  later or missed (a step without a length lasts until the next one, the last until midnight);
  grid levels; a 26-week grid starting on Monday and ending today; streaks (days without a
  routine don't break them, today doesn't until it's over) and the 30-day completion; missed days
  filled in from the last record or the first schedule, at most 200; time, length and day texts;
  the examples are valid and cover the week; reminders ring the next step only, skip schedules
  without reminders and never ring a step that has started. Through Room: the 9 → 10 migration
  (old data kept, the new tables work), editing a schedule keeps what was ticked off and updates
  today's total, unticking, clearing the history, filling in missed days once, deleting a
  schedule keeps the past; profiles carry the schedules and history (replace and merge) and bad
  routine records are skipped. Five screenshots: Today, History (light and Cyber Tech),
  Schedules and the home widget.

1.15.0 (full version: technical themes, dashboard widgets, quick controls, Feature Hub):

- `assembleFullRelease` builds a **22.3 MB APK**, version 1.15.0 (18), signed with the same key,
  16 KB aligned, with **the same permissions as 1.14.0**. Both versions pass `verify…NoTracking`
  (225 libraries); the Play version passes `verifyPlayReleasePlayPolicy`. Zero Kotlin compiler
  warnings; lint is clean on both versions except for `OldTargetApi`. **366 JVM unit tests pass on
  both versions** (1 JNI host test skipped unless configured).
- New tests: the six technical themes in the contrast checks (text 4.5:1 on every surface, icons
  and outlines 3:1, dock and command bar over black and white wallpapers), their fallback to
  Classic without `TECH_UI` and Terminal's monospace type; the glance read from live readings
  (CPU clock load, the phone's own storage not the SD card, missing readings kept missing), the
  memory, storage, battery and temperature thresholds, and health findings worst first; the
  Feature Hub catalogue (every flag is a real BuildConfig field, unique keys, search); home
  layouts and their parts; the new settings saved and read back (and the parts reset to the
  layout's); profile settings coverage including the new settings. Seven screenshots: the
  Dashboard layout (Cyber Tech), dashboard widgets on a light wallpaper (System Monitor), Focus
  (Graphite), the Feature Hub (AI Core), quick controls (Terminal) and two onboarding steps, plus
  the home screen in each new theme.

1.14.0 (full version: user profile, and Privacy & data):

- `assembleFullRelease` builds a **22.2 MB APK**, version 1.14.0 (17), signed with the same key,
  16 KB aligned, with **the same permissions as 1.13.0**. Both versions pass `verify…NoTracking`
  (225 libraries); the Play version passes `verifyPlayReleasePlayPolicy`. Zero Kotlin compiler
  warnings; lint is clean on both versions except for `OldTargetApi`. **354 JVM unit tests pass on
  both versions** (1 JNI host test skipped unless configured).
- New tests: every setting is in exactly one profile category or deliberately left out; settings
  round-trip through every category, and bad values are skipped one by one; JSON and XML round
  trips (including keys that aren't XML names, control characters and backslashes), an empty
  profile, damaged JSON and XML, a newer schema refused and unknown fields ignored, oversized
  files, an XML DOCTYPE refused; the Markdown export detected but not importable; encryption
  round trips for JSON and XML, a wrong passphrase, a changed byte, a changed header or payload
  type, suspicious iteration counts and algorithms, and fresh salts and nonces; validation
  (errors block only their category, warnings name what is skipped), imported routines switched
  off, duplicates ignoring case and spacing, the preview (changes, what is already here, missing
  apps, icon pack and model notes) and the verifier. Through Room and the real repository:
  export then replace restores the phone exactly (Android's own widgets kept), merge adds only
  what is new and joins same-named folders, only chosen categories are imported, missing apps,
  icon packs and models are skipped, a failure rolls everything back, blocked categories are
  skipped, snapshots are encrypted, kept to three and restorable, reset keeps data and
  onboarding, search history and nicknames round-trip, and a 1.8 backup imports. Three
  screenshots (User profile, an import preview, Privacy & data).

1.13.0 (full version: Smart Routines and universal search):

- `assembleFullRelease` builds a **22.0 MB APK**, version 1.13.0 (16), signed with the same key,
  16 KB aligned, with **the same permissions as 1.12.0** (the two routine receivers are not
  exported). Both versions pass `verify…NoTracking` (225 libraries); the Play version passes
  `verifyPlayReleasePlayPolicy`. Zero Kotlin compiler warnings; lint is clean on both versions
  except for `OldTargetApi`. **313 JVM unit tests pass on both versions** (1 JNI host test
  skipped unless configured).
- New tests: time triggers finding the next matching day (weekdays, weekends, past times),
  battery firing once when the level is crossed (not on the first reading, not again above it),
  audio devices matched by kind and car names, the other triggers and schedules, validation and
  serialisation of every trigger and action, "ask first" asking and the confirmed run, opening
  things waiting for a tap unless AI Launcher is on screen, the reason given when notifications
  are off (manual runs always work), the one-minute cooldown, query classification, scoring
  (close matches and recent things first), ranking that keeps every source visible, settings
  found by what people call them, context suggestions for the moment, the 8 → 9 migration through
  Room (routines, routine history and search history tables), and three screenshots (Smart
  Routines, the routine editor, search results).

1.12.0 (full version: AI core):

- `assembleFullRelease` builds a **21.8 MB APK**, version 1.12.0 (15), signed with the same key,
  16 KB aligned, with **the same permissions as 1.11.0**. Both versions pass `verify…NoTracking`
  (225 libraries); the Play version passes `verifyPlayReleasePlayPolicy`. Zero Kotlin compiler
  warnings; lint is clean on both versions except for `OldTargetApi`. **299 JVM unit tests pass on
  both versions** (1 JNI host test skipped unless configured).
- New tests: memory rules (secrets incl. "my PIN" but not "pin the recipe", categories, expiry
  words, duplicates, conflicts, relevance, the per-request selection), the prompt carrying only
  relevant memories on the latest turn with an unchanged system prompt, export/import, the 7 → 8
  migration through Room (old memories become non-expiring notes; benchmarks table), the health
  report for every topic (findings only from readings, missing readings named, each answer under
  ~300 tokens), app details and permissions, model performance, the tool set with and without
  `AI_CORE` (existing tools keep their names and order), quick-command routes and what they leave
  alone ("is it hot outside?", "how big is the sun?"), router aliases, the tools refused without
  `AI_CORE`, time limits, retries only for reading tools, failure codes in the tool response,
  alarm confirmation, repeated calls run once, profiles, compatibility checks, benchmark
  comparison, and three screenshots (Model Lab, its benchmarks, the Inference Monitor).
- **Real model** (Qwen3 1.7B Q4_K_M through `llm_host_harness`, seeds 7, 11 and 23):
  - Contextual memory, 9 prompts: the birthday, parking spot, vegetarian dinner and meal plan,
    and Friday night shift were used in every seed; the RAM question (no memory relevant) was
    answered normally; the alarm was set as before. The first wording of the memory block made
    the model answer "I don't have access to your personal information" to "What's my gym locker
    number?" in 3 of 3 seeds; the wording now used ("Saved memories (the user told you these
    earlier; answer from them when they fit)") answers "112" in every seed, with no change to the
    others.
  - Answers after a troubleshooting tool, 10 prompts: all 30 replies use the readings (46 °C and
    the cooling tips; 12% an hour of drain; 4.3 GB free of 12 GB; the three biggest apps;
    -58 dBm on 5 GHz; WhatsApp's granted and refused permissions; 2.9 GB split into app, data
    and cache; warm phone, battery saver and GPU off as the reasons the AI is slow). Two
    misreadings found this way were fixed and replayed: swap mixed with the model's memory (now
    3 of 3 right), and the CPU clock or the AI instruction sets taken for gaming features (now
    4 of 4 right).
  - Choosing tools, 10 prompts: "everything feels laggy" calls `get_system_health(cpu)` in every
    seed; general questions (Wi-Fi 5 vs 6, charging overnight) call no tool; the alarm, Spotify
    and errand to-do prompts call the same tools as before with the three new tools in the
    prompt (about 250 more tokens). The model didn't call `get_app_details` for "Is Instagram
    allowed to use my camera?" (0 of 3, answering from general knowledge) or
    `get_model_performance` for "Your answers take forever" (0 of 3), and only once for "it gets
    warm when I charge it": these are now quick commands.
- Not checked here: the tools, the alarm check and benchmarks on a real phone (readings and
  clock apps differ by maker; GPU speed depends on the driver), and the memory export through
  the system file picker.

1.11.0 (full version: Android Lab):

- `assembleFullRelease` builds a **20.7 MB APK**, version 1.11.0 (14), signed with the same key,
  16 KB aligned, with **the same permissions as 1.10.0**. The speech-recognition `<queries>` entry
  is in the full manifest only. Both versions pass `verify…NoTracking` (225 libraries); the Play
  version passes `verifyPlayReleasePlayPolicy`. Zero Kotlin compiler warnings; lint is clean on
  both versions except for `OldTargetApi`. **262 JVM unit tests pass on both versions** (1 JNI
  host test skipped unless configured).
- New tests: the log sanitiser (emails, links, content URIs, storage paths, phone and card numbers
  removed; model sizes, timings, API levels and versions kept), one-line and bounded messages,
  error descriptions, the log filters, export in three formats, permission names and kinds,
  installer and Android version names, the App Inspector's sections ("Needs usage access" rather
  than 0), System Explorer and Environment sections (no identifiers), the 6 → 7 migration with the
  log store's bounds through Room, and four screenshots.
- Not checked here: the App Inspector and Environment on a real phone (what Android shows varies
  by version and maker), the crash handler, and uninstalling through Android's dialog.

1.10.0 (full version: the device dashboard):

- `assembleFullRelease` builds a **20.5 MB APK**, version 1.10.0 (13), signed with the same key,
  16 KB aligned, with **the same permissions as 1.9.0**. Both versions pass `verify…NoTracking`
  (225 libraries); the Play version passes `verifyPlayReleasePlayPolicy`. Zero Kotlin compiler
  warnings; lint is clean on both versions except for `OldTargetApi`. **250 JVM unit tests pass on
  both versions** (1 JNI host test skipped unless configured).
- New tests: the dashboard rules (core roles, load average, memory pressure, Wi-Fi bands and
  standards, HDR names, thermal sensors and advice), the battery history (what is recorded,
  charging sessions, a gap ending a session, discharge rate), storage categories, duplicates (only
  same-size files hashed, only equal hashes grouped, the oldest copy kept), sensor units, the
  report in three formats (Markdown escaping, repeated JSON labels kept), the dashboard rows
  ("Not available" instead of hidden or zero, no network name, no identifiers in the report), the
  5 → 6 migration with the history repository through Room, and seven screenshots.
- Not checked here: readings on a real phone (sysfs access, Wi-Fi details and sensors differ by
  maker), the overheating notification, and Android's delete dialog.

1.9.0 (both versions; the notification controls in the full version):

- `assembleFullRelease` builds a **20.4 MB APK** (1.8.1: 24.1 MB), version 1.9.0 (12), signed with
  the same key, 16 KB aligned. Its manifest has no Firebase, Google Play services or Credential
  Manager entry left. Two permissions are gone, both added by removed libraries:
  `READ_GSERVICES` and `USE_FINGERPRINT` (Private Space uses the platform `BiometricPrompt`, which
  needs only `USE_BIOMETRIC`). The Play build passes `verifyPlayReleasePlayPolicy`, and both pass
  `verify…NoTracking` (225 libraries, none on the list). Zero Kotlin compiler warnings; lint is
  clean on both versions except for `OldTargetApi`. **230 JVM unit tests pass on both versions**
  (1 JNI host test skipped unless configured).
- New tests: the backup rules and the manifest (`BackupRulesTest`), what the first start deletes
  of the old sign-in (`LegacyCloudDataTest`), the digest rules with and without the controls
  (`DigestRulesTest`), the new settings round trip, and two screenshots of the controls.
- Not checked here: an upgrade from 1.8.1 on a phone that was signed in (the cleanup is covered
  by unit tests on file names only), and a phone-to-phone transfer.

1.8.0 (full version):

- `assembleFullRelease` builds a **24.1 MB APK**, version 1.8.0 (10), signed with the same key,
  16 KB aligned, with the same permissions as 1.7.0. Zero Kotlin compiler warnings; lint is clean
  on both versions except for `OldTargetApi`; the Play policy check passes. **217 JVM unit tests
  pass on both versions** (1 JNI host test skipped unless configured).
- **Memory replayed on the real Qwen3-1.7B** (three seeds, the exact prompts the app sends, four
  saved facts): "when is my wife's birthday?" and "where did I park?" answered from memory 6 of 6;
  an alarm, a to-do and "I had a long day" were unaffected; "please don't forget it" made the model
  save 2 of 2. Two findings were fixed in code rather than in the prompt: the model often replied
  "I'll make a note" without saving, so those phrasings are now quick commands; and nesting the
  memories under extra rules made recall worse ("I can't check where you parked"), so they stay a
  flat list. Not fixed: it rarely *applies* a saved preference (a vegetarian diet to a meal plan);
  two other wordings did no better.
- Unit tests for the memory rules, quick commands, router and tool list, the 4 → 5 migration with
  the repository through Room, the agent with a scripted model (saving runs at once, forgetting
  asks, nothing is saved or offered when memory is off), what is read aloud and when, the
  two-finger swipe with real multi-touch input, the gesture defaults, home rows, and two dock
  screenshots.

1.6.1 (full version):

- `assembleFullRelease` builds a **23.9 MB APK**, version 1.6.1 (8), signed with the same key,
  16 KB aligned, with the same permissions as 1.6.0. Zero Kotlin compiler warnings; lint is clean
  on both versions except for `OldTargetApi`.
- **178 JVM unit tests pass on both versions** (1 JNI host test skipped unless configured). New:
  the prompt switch, the phone and schedule questions that skip the model, broken tool calls, the
  model advice, and the real agent with a scripted model calling a made-up tool.
- **Replayed on the real Qwen3-1.7B (Q4_K_M, temperature 0.7, seeds 7, 11 and 23)** with the exact
  prompts the app sends (exported by `ChatAgentPromptTest`, run with the host harness). Seven
  prompt wordings were compared; the shipped one against the 1.6.0 prompt:

  | Request | 1.6.0 prompt | 1.6.1 |
  |---|---|---|
  | RAM vs storage, credit scores in India, Python vs Java | refused 9 of 9 ("I do not have access to external information") | answered 9 of 9 |
  | Which LLM suits my phone (the owner's question) | refused 3 of 3 | phone details read, 4B recommended for an 8 GB phone 3 of 3 |
  | Why the sky is blue, charging overnight | answered 6 of 6 | answered 6 of 6 |
  | A 3-day meal plan | refused 3 of 3 | written 3 of 3 |
  | Plan a birthday party | booked a planner block 3 of 3 | written 3 of 3 |
  | Is my battery low, enough RAM for games | "I cannot check" 6 of 6 | phone details read, real figures in the answer 6 of 6 |
  | To-dos, planner, reminder, WhatsApp, open app, unused apps, notifications, today's schedule | right tool in all 16 runs measured | right tool 24 of 24 |
  | When am I free tomorrow / on Friday | agenda 6 of 6 | the day's plan, without the model |
  | An email to the landlord | an SMS card 3 of 3 | an SMS card 3 of 3 (needs confirming); after a made-up `write_email` call, the email written 3 of 3 |

  The other wordings either still sent the meal or party plan to a tool, or made up a battery
  level or RAM size (4 of 6 replies for one of them); the shipped wording made up none.
- Not verified here: the answers on a physical phone, and phone details other than the sample.

1.6.0 (full version):

- `assembleFullRelease` builds a **23.9 MB APK**, version 1.6.0 (7), signed with the same key,
  16 KB aligned, with the same permissions as 1.5.0. Zero Kotlin compiler warnings; lint is clean
  on both versions except for `OldTargetApi`.
- **165 JVM unit tests pass on both versions** (1 JNI host test skipped unless configured). New:
  the panels driven by real touch input (the assistant follows the finger mid-drag, a short pull
  snaps back, one panel at a time), the .ics parser (Outlook-style time zones, folding, escapes,
  weekly / monthly / yearly rules, exceptions, moved occurrences, cancelled and all-day events),
  importing a calendar file through the real repository and Room, the Room 3 → 4 migration, the
  assistant's prompt (the default stays byte for byte; instructions can't break the chat
  template), the new settings, and 3 screenshots (46 in all).
- Not verified here: the gestures and calendar links on a physical phone.

1.5.0 (full version):

- `assembleFullRelease` builds a **23.8 MB APK**, version 1.5.0 (6), signed with the same key,
  16 KB aligned, with the same permissions as 1.4.0. Zero Kotlin compiler warnings; lint is clean
  on both versions except for `OldTargetApi`.
- **151 JVM unit tests pass on both versions** (1 JNI host test skipped unless configured). New: the
  /proc and /sys parsers, the System info sections, the swipe that opens the page, a Robolectric
  run of the real reader (every value must load or fall back without crashing), and 4 System info
  screenshots (43 in all).
- Not verified here: the values a real phone reports (no device on this machine).

1.4.0 (full version):

- `assembleFullRelease` builds a **23.7 MB APK**, version 1.4.0 (5), signed with the same key as
  every earlier APK (so it installs over 1.3), 16 KB aligned, with exactly the same permissions as
  1.3.0. Zero Kotlin compiler warnings; `lintFullDebug` and `lintPlayDebug` are clean except for
  `OldTargetApi`.
- **143 JVM unit tests pass on both versions** (1 JNI host test skipped unless configured),
  including the Room 2 → 3 migration, the drag-and-drop touch tests and 39 screenshots (8 new:
  the to-do widgets in four themes, smart folders in the drawer, and the folder editor).
- Not verified here: dragging and the widgets on a physical phone (no device on this machine).

All of the following was run while building 1.3.0:

- `bundlePlayRelease` (**41 MB app bundle**; Google Play delivers an APK of about 20 MB to arm64
  phones) and `assembleFullRelease` (R8 + resource shrinking, **23.6 MB APK**) succeed with **zero
  Kotlin compiler warnings**. `lintFullDebug` and `lintPlayDebug` are clean except for the
  intentional `OldTargetApi` (targetSdk 36).
- **bundletool** validates the Play bundle and builds a universal APK from it: package
  `io.github.mandarpramodphadke.aura`, version 1.3.0 (4), no storage or camera permission, native
  libraries, licences and privacy policy included. `verifyPlayReleasePlayPolicy` passes.
- **122 JVM unit tests pass on both versions** (1 JNI host test skipped unless configured),
  including the Room 1 → 2 migration test, the regression test built from verbatim real-model
  outputs, folder-mode file selection, the report-form parser, and a test that renders 31
  theme, layout and assistant screenshots (the source of the store graphics).
- **Native**: llama.cpp b12651 builds for arm64 with seven CPU variants plus `libggml-vulkan.so`
  (about 1,200 SPIR-V shaders compiled by the NDK's `glslc`), and CPU-only for x86_64. Every `.so`
  is 16 KB page-aligned.
- **The app's own prompts, replayed through the native engine and the real Qwen3-1.7B** (desktop
  build of the same `llm_engine.cpp`): correct tool choice for alarms, launches, reminders, the
  flashlight, folders, unused apps, files, to-dos, notifications and contacts. Slot errors the model
  made ("unused for a month" → 2 days, "tomorrow" → today, an invented list name) are what
  `ArgumentGrounding` fixes, and those verbatim outputs are a unit test. Prefix caching reuses the
  1,733-token system and tools block: follow-up prompt evaluation drops from ~19 s to ~1 s on a
  4-thread x86 host running at about 12 tok/s.

**Not verified here**: running on a physical device or emulator (this build machine has no
KVM/device, and no GPU). Before shipping, test on real arm64 hardware: home role, gestures,
widgets (bind and configure flows), the drawer drag, download foreground service, reminders after
reboot, the notification listener, share sheet, BiometricPrompt, on-device tok/s on CPU, GPU offload on a few Adreno / Mali / Xclipse devices, and in the
Play version the folder picker, folder search and Report (email draft). Google Play's internal
testing track is the easiest way to do this.

---

## Known limitations

- **Memory and the 1.7B model.** Facts are recalled when asked about, but a saved preference (a
  diet, a name) is often not applied unprompted, for example to a meal plan. Saying it again in
  the message works. Untested with the larger models.
- **Wi-Fi and Bluetooth** cannot be switched programmatically on Android 10+. The tool opens the
  system panel or settings page instead. The flashlight and DND (after policy access) toggle
  directly.
- **Accessibility service & Google Play**: publishing requires the accessibility declaration in
  Play Console. The device-admin fallback may require the PIN instead of biometrics on the next
  unlock.
- **Model accuracy**: a 1.7B model makes mistakes (e.g. a category or a time). Mitigations include
  the grammar, `appCategory` and heuristics, router sanity checks, argument grounding, manual
  overrides, and confirmation before every action. The 0.6B model is noticeably weaker at tools.
- **Imported models** (1.37): only GGUF files run; other formats (Mistral, Llama 2, Command R …)
  are written as ChatML and may answer poorly. Models other than Qwen use the launcher's tools
  less reliably, and the RAM check is an estimate from the file size.
- **GPU offload** depends on the phone's Vulkan driver. It is off by default; some drivers are slower
  than the CPU for small models, and crashes are handled by switching back to the CPU.
- **PDF sharing** needs Android 15+ (or SDK extension 13) for on-device text extraction; scanned PDFs
  have no text to extract.
- **Widgets** can only be bound after the system's one-time "allow AI Launcher to create widgets"
  dialog; some OEM widgets refuse third-party launchers.
- **UI copy is English** and inline in Compose. Moving it to `strings.xml` for localization is a
  follow-up; system-facing strings are already resources.
- **x86_64** is built for emulators (AVX2) and is slow; arm64 is the target.
- **Gradients and textures (1.25)** show over the wallpaper and behind the launcher's screens,
  but not behind the chat (it has its own backgrounds) or the top bars, which stay solid. They
  aren't turned down in battery saver yet (phase 8's low-power mode); each is one rectangle
  painted from a cached tile, so their cost is small.
- **App launch styles (1.26)** are requests: on Android 12 and later some phones play their own
  opening animation for a launcher that isn't the phone's built-in one, whichever style is chosen.
  Subtle scale, Fade and Slide up have fixed lengths; the speed setting changes the launcher's own
  animations, not Android's.
- **Folders from the icon (1.26)** open out of the icon on home pages, in the dock and in the
  drawer's Folders tab. Opened another way (minimal mode's word list, the drawer's folder chips,
  or by the assistant) the card rises into place instead.
- **targetSdk is 36**, which meets the current Google Play requirement. compileSdk is 37.1, which
  Compose 1.13 requires. Raise targetSdk after testing Android 17 behaviour changes.

---

## Deliverables map

| Step | Files |
|---|---|
| 1. Gradle & manifest | `gradle/libs.versions.toml`, `build.gradle.kts`, `app/build.gradle.kts`, `settings.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/proguard-rules.pro` |
| 2. Native JNI bridge | `app/src/main/cpp/CMakeLists.txt`, `llama_jni.cpp` (`loadModel`, `generateStream`, `stopGeneration`, `unloadModel`, …), `llm_engine.{h,cpp}` |
| 3. Data layer | `data/local` (`AppEntity`, `ChatMessageEntity`, `ReminderEntity`, DAOs, `AppDatabase`), `data/preferences`, `data/packages/PackageRepository.kt` |
| 4. Domain & AI engine | `data/llm/LocalLlmEngine.kt`, `domain/ai/Qwen3PromptBuilder.kt`, `domain/ai/ModelOutputParser.kt`, `domain/ai/ToolRouter.kt`, `domain/action/ActionExecutor.kt` + `data/actions/AndroidActionExecutor.kt`, `domain/usecase/ChatAgent.kt` |
| 5. Presentation | `presentation/home/LauncherHomeScreen.kt`, `drawer/AppDrawerScreen.kt`, `chat/AiChatScreen.kt`, `model/ModelDownloadScreen.kt`, `settings/SettingsScreen.kt`, `onboarding/OnboardingScreen.kt` |
| v2 UI | `components/LauncherTextField.kt`, `LaunchAnimations.kt`, `home/HomeContent.kt`, `HomeGrid.kt`, `HomeSheets.kt`, `HomeEffects.kt`, `folders/`, `planner/`, `drawer/PrivateSpace.kt`, `chat/ToolResultCards.kt`, `navigation/LauncherNavHost.kt` |
| v2 data & tools | `data/local/AppDatabase.kt` (`Migration1To2`), `data/home/`, `data/widgets/LauncherWidgetHost.kt`, `data/usage/`, `data/files/`, `data/notifications/`, `data/contacts/`, `data/productivity/`, `data/share/`, `data/actions/LauncherToolExecutor.kt`, `domain/ai/ToolDefinitions.kt`, `ToolRouter.kt`, `ArgumentGrounding.kt` |
| v2 models & GPU | `data/download/ModelCatalog.kt`, `ModelRepositoryImpl.kt`, `data/llm/GpuOffloadGuard.kt`, `cpp/CMakeLists.txt` (Vulkan), `llm_engine.cpp` (`EnableGpuBackend`, `n_gpu_layers`) |

## License notes

The app code is yours to license. llama.cpp is MIT; Qwen3 weights are Apache-2.0.
