package com.ailauncher.presentation

import com.ailauncher.data.profile.SnapshotInfo
import com.ailauncher.domain.profile.CategoryPreview
import com.ailauncher.domain.profile.ImportMode
import com.ailauncher.domain.profile.ProfileCategory
import com.ailauncher.domain.profile.ProfileFormat
import com.ailauncher.presentation.profile.ExportUi
import com.ailauncher.presentation.profile.ImportStage
import com.ailauncher.presentation.profile.ImportUi
import com.ailauncher.presentation.profile.RecentExport
import com.ailauncher.presentation.profile.StoredData

/** Made-up profile screens for the 1.14 screenshots. */
object ProfileFixture {
    private const val AT = 1_795_000_000_000L

    val export = ExportUi(name = "My phone", format = ProfileFormat.JSON, encrypt = true)

    val snapshots = listOf(
        SnapshotInfo("snapshot-${AT - 3_600_000}-before-import", "Before import", AT - 3_600_000, 48_213),
        SnapshotInfo("snapshot-${AT - 172_800_000}-before-reset", "Before reset", AT - 172_800_000, 41_870),
    )

    val recent = listOf(RecentExport("content://example/1", "My phone", AT - 86_400_000, ProfileFormat.JSON.name))

    val preview = ImportUi(
        stage = ImportStage.PREVIEW,
        sourceLabel = "Encrypted profile",
        profileName = "Old phone",
        exportedAt = "2026-11-28T18:40:00Z",
        previews = listOf(
            CategoryPreview(
                ProfileCategory.LAUNCHER,
                "2 page(s), 18 home item(s), 4 folder(s), 6 app setting(s)",
                changes = listOf("gridColumns: 4 → 5", "iconShape: SYSTEM → SQUIRCLE"),
                missingApps = 2,
                notes = listOf("2 app(s) aren't installed here; their places are kept for when they are, or skipped on the home screen."),
            ),
            CategoryPreview(ProfileCategory.APPEARANCE, "15 setting(s)", changes = listOf("appTheme: MATERIAL_YOU → AMOLED", "clockFace: CLASSIC → STACKED")),
            CategoryPreview(ProfileCategory.AI_MEMORIES, "12 memories (3 already here)"),
            CategoryPreview(ProfileCategory.PRODUCTIVITY, "9 to-do(s) (2 already here), 4 planner block(s) (0 already here), 1 reminder(s)"),
            CategoryPreview(
                ProfileCategory.AUTOMATION,
                "3 routine(s) (0 with a name already here)",
                notes = listOf("Imported routines start switched off; turn on the ones you want."),
            ),
        ),
        selected = setOf(ProfileCategory.LAUNCHER, ProfileCategory.APPEARANCE, ProfileCategory.PRODUCTIVITY, ProfileCategory.AUTOMATION),
        mode = ImportMode.MERGE,
    )

    val stored = StoredData(databaseBytes = 3_481_600, chats = 214, memories = 12, digest = 37, searches = 9, logs = 482, routineRuns = 26)
}
