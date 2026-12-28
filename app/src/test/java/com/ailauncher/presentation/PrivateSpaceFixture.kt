package com.ailauncher.presentation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import com.ailauncher.domain.model.AppCategory
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.CloneBlock
import com.ailauncher.domain.model.CloneSpaceInfo
import com.ailauncher.domain.model.OtherProfile
import com.ailauncher.domain.model.ProfileApp
import com.ailauncher.domain.model.ProfileKind
import com.ailauncher.domain.model.WorkAppRules
import com.ailauncher.domain.vault.PrivateFile
import com.ailauncher.domain.vault.PrivateFilesState
import com.ailauncher.domain.vault.PrivateImportProgress
import com.ailauncher.presentation.privatespace.PrivateSpaceActions
import com.ailauncher.presentation.privatespace.PrivateSpaceState

/** Sample Private Space content (1.32) for the screenshots and the accessibility audit. */
object PrivateSpaceFixture {
    private const val DAY = 86_400_000L
    private const val NOW = 1_795_000_000_000L

    private fun app(label: String, category: AppCategory) = AppInfo(
        componentKey = "com.example.${label.lowercase().replace(" ", "")}/.Main",
        packageName = "com.example.${label.lowercase().replace(" ", "")}",
        activityName = ".Main",
        systemLabel = label,
        customLabel = null,
        category = category,
        categorySource = null,
        isHidden = true,
        dockPosition = null,
        launchCount = 0,
        lastLaunchedAt = 0,
        isSystemApp = false,
        installedAt = 0,
        updatedAt = 0,
    )

    val hiddenApps = listOf(
        app("Bank", AppCategory.FINANCE),
        app("Dating", AppCategory.SOCIAL),
        app("Health diary", AppCategory.HEALTH),
        app("Wallet", AppCategory.FINANCE),
        app("Journal", AppCategory.PRODUCTIVITY),
    )

    private fun clone(label: String, profile: Long = 11) =
        ProfileApp("com.example.${label.lowercase()}", "com.example.${label.lowercase()}.Main", label, profile)

    val cloneSpace = CloneSpaceInfo(
        space = OtherProfile(11, ProfileKind.CLONE_SPACE, paused = false, apps = listOf(clone("WhatsApp"), clone("Instagram"), clone("Telegram"))),
        canCreate = false,
        checked = true,
    )

    val noCloneSpace = CloneSpaceInfo(canCreate = true, checked = true)

    /** A phone whose work profile (from an employer) leaves no room for a clone space. */
    val workProfileOnly = CloneSpaceInfo(
        canCreate = false,
        block = CloneBlock.PROFILE_EXISTS,
        others = listOf(OtherProfile(12, ProfileKind.WORK, paused = true, apps = listOf(clone("Outlook", 12), clone("Teams", 12)))),
        checked = true,
    )

    private fun file(n: Int, name: String, mime: String, size: Long, daysAgo: Int, thumb: Boolean = false, duration: Long? = null) = PrivateFile(
        id = "%032x".format(n),
        name = name,
        mimeType = mime,
        size = size,
        addedAt = NOW - daysAgo * DAY,
        durationMs = duration,
        hasThumbnail = thumb,
    )

    val files = listOf(
        file(1, "IMG_2041.jpg", "image/jpeg", 3_400_000, 0, thumb = true),
        file(2, "VID_2039.mp4", "video/mp4", 48_000_000, 1, thumb = true, duration = 83_000),
        file(3, "IMG_2033.jpg", "image/jpeg", 2_900_000, 2, thumb = true),
        file(4, "Passport scan.pdf", "application/pdf", 820_000, 3),
        file(5, "Voice note.m4a", "audio/mp4", 1_200_000, 4, duration = 42_000),
        file(6, "IMG_1990.heic", "image/heic", 2_100_000, 5, thumb = true),
        file(7, "Tax return 2026.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", 64_000, 6),
        file(8, "Passwords.txt", "text/plain", 2_000, 7),
        file(9, "IMG_1981.jpg", "image/jpeg", 3_100_000, 8, thumb = true),
    )

    val filesReady = PrivateFilesState.Ready(files, files.sumOf { it.size })

    fun state(
        clones: CloneSpaceInfo = cloneSpace,
        files: PrivateFilesState = filesReady,
        importing: PrivateImportProgress? = null,
        hidden: List<AppInfo> = hiddenApps,
    ) = PrivateSpaceState(hiddenApps = hidden, clones = clones, files = files, importing = importing)

    private val colours = listOf(
        0xFF2E6CDF.toInt() to 0xFF7FD1FF.toInt(),
        0xFFE0703A.toInt() to 0xFFF8D07A.toInt(),
        0xFF2F8F5B.toInt() to 0xFFB5E68C.toInt(),
        0xFF7A3FD1.toInt() to 0xFFF08CC8.toInt(),
        0xFF1F4F6F.toInt() to 0xFF9AD8C9.toInt(),
    )

    /** A stand-in photo: a soft two-colour gradient with a "sun". */
    fun picture(seed: Int): Bitmap {
        val (top, bottom) = colours[seed % colours.size]
        val bitmap = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, 0f, 240f, top, bottom, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, 240f, 240f, paint)
        paint.shader = null
        paint.color = 0x99FFFFFF.toInt()
        canvas.drawCircle(60f + (seed * 37) % 120, 70f, 28f, paint)
        paint.color = 0x55000000
        canvas.drawRect(0f, 180f, 240f, 240f, paint)
        return bitmap
    }

    val actions = PrivateSpaceActions(thumbnail = { file -> picture(file.id.takeLast(2).toInt(16)) })

    // ------------------------------------------------------------- WORK_APPS (1.33): the drawer's Work side

    private val workColours = mapOf(
        "Outlook" to 0xFF0F6CBD.toInt(),
        "Teams" to 0xFF5B5FC7.toInt(),
        "Word" to 0xFF185ABD.toInt(),
        "Excel" to 0xFF107C41.toInt(),
        "PowerPoint" to 0xFFC43E1C.toInt(),
        "OneDrive" to 0xFF0364B8.toInt(),
        "Company Portal" to 0xFF2B88D8.toInt(),
        "Authenticator" to 0xFF3A3A3A.toInt(),
        "Edge" to 0xFF0C8484.toInt(),
    )

    /** A phone with a work profile from Company Portal, its apps A to Z as [WorkAppRules] sorts them. */
    fun work(paused: Boolean = false, apps: List<String> = workColours.keys.toList()) = WorkAppRules.of(
        CloneSpaceInfo(others = listOf(OtherProfile(10, ProfileKind.WORK, paused, apps.map { clone(it, 10) })), checked = true),
        "com.ailauncher",
    )!!

    /** A stand-in work icon: a coloured rounded square with the app's letter and a briefcase badge. */
    fun workIcon(app: ProfileApp, size: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val s = size.toFloat()
        paint.color = workColours[app.label] ?: 0xFF555555.toInt()
        canvas.drawRoundRect(0f, 0f, s * 0.92f, s * 0.92f, s * 0.24f, s * 0.24f, paint)
        paint.color = 0xFFFFFFFF.toInt()
        paint.textSize = s * 0.42f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(app.label.take(1), s * 0.46f, s * 0.6f, paint)
        // The work badge, bottom right, as Android draws it.
        paint.color = 0xFFF2994A.toInt()
        canvas.drawCircle(s * 0.8f, s * 0.8f, s * 0.2f, paint)
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawRoundRect(s * 0.7f, s * 0.75f, s * 0.9f, s * 0.89f, s * 0.03f, s * 0.03f, paint)
        return bitmap
    }
}
