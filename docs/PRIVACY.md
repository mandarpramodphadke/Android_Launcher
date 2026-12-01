# Privacy architecture

How AI Launcher keeps your data on your phone, and how that is checked. The user-facing policy is
[privacy-policy.md](privacy-policy.md); this page is for people reading or changing the code.

## Guarantees

1. **Inference is on the phone.** The Qwen3 model runs through llama.cpp in the app's process
   (CPU, or Vulkan on the GPU). Prompts, replies, memories and tool results never go over the
   network.
2. **No account, no tracking.** There is no sign-in, Firebase, Google Play services, analytics,
   crash reporting or advertising SDK in either version (removed in 1.9).
3. **Only three things use the network, all started by you:**
   - downloading an AI model from Hugging Face (`ModelDownloadWorker`);
   - sending a report about an AI reply that you chose to send (`ReportUploadWorker`, or an email
     draft until the report form is set up);
   - downloading a calendar from a link you added (`CalendarSourcesRepositoryImpl`).
4. **Nothing in the cloud backup.** Settings, databases and files are excluded from Android's
   backup to Google Drive. A phone-to-phone transfer that you start copies the app's data;
   recovery snapshots (in the no-backup folder) are never copied.
5. **Exports are yours.** A profile or backup is written only when you export it, only to the
   place you choose with the system file picker, encrypted by default.

## What is stored, and where

| Data | Where | Cleared by |
| --- | --- | --- |
| Settings, model configuration | DataStore (app storage) | Reset settings; Delete all data |
| Home layout, folders, app names and hiding, categories, nicknames | Room database | Profile Replace; Delete all data |
| Assistant chats | Room | Privacy & data ▸ Clear; chat menu |
| Memories | Room | Privacy & data ▸ Clear; Settings ▸ Memories |
| To-dos, planner, reminders made in AI Launcher | Room | The planner; Delete all data |
| Notification digest (opt-in; 6 h to 3 days) | Room | Expires by itself; Privacy & data ▸ Clear |
| Search history (opt-in, last 20) | Room | Turning it off; Privacy & data ▸ Clear |
| Routines and their history (last 200 runs) | Room | Smart Routines; Privacy & data ▸ Clear |
| Battery history (opt-in), benchmarks | Room | System info; Delete all data |
| Technical log (opt-in, bounded) | Room | Log Center; Privacy & data ▸ Clear |
| AI models | App files | Model setup; Delete all data |
| Recovery snapshots (newest 3) | `noBackupFilesDir`, AES-256-GCM with an Android Keystore key | User profile ▸ Delete; Delete all data |

**Delete all data** (Settings ▸ Privacy & data) calls `ActivityManager.clearApplicationUserData()`
for AI Launcher, which deletes every file, database and setting, and the Keystore key that
protects the snapshots.

## Exports and imports

- *User profile* (1.14, full version): JSON, XML, Markdown; encrypted with PBKDF2-HMAC-SHA256
  (600,000 iterations) and AES-256-GCM by default, the header authenticated as associated data.
  Memories and chats are left out unless ticked; an unencrypted export of personal categories
  shows a warning. See [PROFILE_FORMAT.md](PROFILE_FORMAT.md) and
  [EXPORT_IMPORT.md](EXPORT_IMPORT.md).
- An import never grants a permission, never enables a routine, never changes onboarding, and
  never downloads anything; a model named in a profile is used only if it is already here.
- XML is read with DTDs refused and external entities off.
- The 1.2-1.13 encrypted backup (Settings ▸ Backup & restore) still exists in the Play version
  and still imports into a profile.

## Logs

The Log Center (`AppLog`) records technical facts only: timings, counts, tool names, error types.
It never records prompts, replies, contacts, notification text, memories, calendar names or
links, file names, or profile contents. `LogText.safe` is a safety net, not permission. Profile
code logs nothing about the data it moves.

## Checks that keep it this way

- `verifyFullReleaseNoTracking` and `verifyPlayReleaseNoTracking` fail a release build if a
  tracking, analytics, crash-reporting, advertising or Firebase library appears among the
  release dependencies.
- `verifyPlayReleasePlayPolicy` fails the Play build if a permission or component Google Play
  doesn't allow for this app is in its manifest.
- `BackupRulesTest` checks that the backup rules exclude everything from cloud backup.
- `ProfileRepositoryTest` checks that snapshots aren't stored as plain text, that imported
  routines are off, that onboarding is kept, and that a failed import changes nothing.
- `ProfileCodecTest` checks that encrypted files don't contain the data in clear, that a wrong
  passphrase or a changed byte or header is refused, and that XML with a DOCTYPE is refused.
