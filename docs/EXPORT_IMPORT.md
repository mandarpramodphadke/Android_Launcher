# Export and import your profile

AI Launcher 1.14 (full version first) can save its settings and your data to a file, and bring
them back on this phone or another one. Nothing is uploaded and no account is involved: you
choose where the file goes (the phone, an SD card, a cloud folder you use), and AI Launcher only
reads and writes that one file. The file format is described in
[PROFILE_FORMAT.md](PROFILE_FORMAT.md).

Open it from **Settings ▸ Privacy & data ▸ User profile** (or search "profile", "backup" or
"export").

## Export

1. Give the profile a name (for example the phone's name).
2. Pick a format:
   - **JSON**, recommended: complete, and it imports back exactly.
   - **XML**: the same content as XML; it imports too.
   - **Markdown**: a readable summary for you to keep or print. It can't be imported.
3. Choose what to include. Memories and assistant chats are off by default because they are
   personal; turn them on if you want them in the file. Recent searches are included only if you
   tick them under Search.
4. **Encrypt with a passphrase** is on by default. The file is then unreadable without the
   passphrase (at least 8 characters, asked twice). AI Launcher never stores it: if you forget it,
   the file can't be opened by anyone. Without encryption, a warning lists the personal
   categories anyone with the file could read.
5. Tap **Export…** and choose where to save it.

Recent exports are listed below, with a button to delete the file again.

## Import

1. Tap **Choose a file…** and pick a profile (JSON, XML or encrypted) or a backup made by an
   earlier version (Settings ▸ Backup in 1.2-1.13).
2. For an encrypted file, type its passphrase. A wrong passphrase, or a file that was changed or
   damaged, is reported as such and nothing happens.
3. The **preview** shows, for each category in the file: what it holds, how much is already on
   this phone, which settings would change, apps that aren't installed here, and anything that
   will be skipped. Categories with a problem can't be ticked; untick anything you don't want.
4. Choose **how**:
   - **Merge** keeps what is here and adds what is new (no duplicates). Settings in the file
     replace the ones here.
   - **Replace** replaces the ticked categories with the file's.
   - **Restore** replaces everything the file holds.
5. Tap **Import…** and confirm. A recovery snapshot is saved first.

Afterwards a report says, per category, *Imported*, *Partly imported* (with what was skipped and
why), *Skipped* or *Failed*. AI Launcher reads the phone back after the import to check that what
the file asked for is really there.

### What an import never does

- It never grants a permission (notification access, usage access, contacts…). Turn those on
  yourself where the app asks.
- It never runs automation: imported routines start switched off.
- It never undoes onboarding or changes the model file; if the profile names a model that isn't
  downloaded here, the current one stays until you download that one.
- Apps that aren't installed are skipped on the home screen; an icon pack that isn't installed
  falls back to the apps' own icons. Android's own widgets aren't in profiles; add them again.

## Recovery snapshots

Before every import and every reset, AI Launcher saves the whole current state as a *recovery
snapshot*, encrypted with a key kept in the Android Keystore and stored in the app's private
no-backup folder. The newest three are kept, with the reason and time. **Restore** puts a
snapshot back; **Delete** removes it. If an import fails half-way, the snapshot is restored
automatically and the report says so.

Snapshots stay on the phone: they are not in Android's backup or a phone-to-phone transfer, and
they become unreadable after reinstalling the app (the key goes with it).

## Reset settings

**Reset settings** puts every setting back to its default and keeps your data (home screen,
folders, to-dos, memories, chats, routines) and the downloaded model. A snapshot is saved first,
so you can go back.

## Privacy & data

**Settings ▸ Privacy & data** shows what AI Launcher keeps on the phone, with a button to clear
each part: assistant chats, memories, the notification digest, search history, routine history
and the technical log. Assistant memory can be switched off there. **Delete all data…** (type
DELETE to confirm) is Android's own "Clear storage" for AI Launcher: every setting, chat, memory,
to-do, routine, downloaded model and snapshot is deleted, and AI Launcher closes and starts fresh.

## Moving to a new phone

1. On the old phone: export a JSON profile with everything you want, encrypted.
2. Copy the file to the new phone (or to a cloud folder you can reach from it).
3. On the new phone: install AI Launcher, finish onboarding, download the model, then import the
   profile with **Merge** or **Replace**.
4. Grant the permissions you use again, and switch on the routines you want.
