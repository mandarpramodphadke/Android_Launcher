package com.ailauncher.data.wallpaper

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import com.ailauncher.BuildConfig
import com.ailauncher.domain.lab.AppLog
import com.ailauncher.domain.lab.LogCategory
import com.ailauncher.domain.model.WallpaperBackup
import com.ailauncher.domain.model.WallpaperEdit
import com.ailauncher.domain.model.WallpaperFraming
import com.ailauncher.domain.model.WallpaperSupport
import com.ailauncher.domain.model.WallpaperTarget
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** What happened when the studio set or restored a wallpaper. */
sealed interface WallpaperOutcome {
    data class Done(val message: String) : WallpaperOutcome
    data class Failed(val message: String) : WallpaperOutcome
}

/**
 * WALLPAPER_STUDIO (1.28): the studio's files and Android's WallpaperManager.
 *
 * The picked picture is copied, shrunk to what the screen needs, into `no_backup` (never in
 * Android's cloud backup, never shared), with the studio's edit beside it, so the studio reopens
 * where the user left it. Before the first wallpaper the studio sets, the current wallpapers are
 * copied there too (where Android allows reading them), so Restore can put them back. Setting a
 * wallpaper goes through `WallpaperManager.setBitmap`; if it fails, Android keeps the current one.
 *
 * SET_WALLPAPER is declared in the full version's manifest only, and reading the current wallpaper
 * needs storage or all-files access, which the Play version doesn't ask for: the calls below are
 * reached only where WALLPAPER_STUDIO is on, so the `MissingPermission` warnings are for the Play
 * build, which never makes them.
 */
@Singleton
class WallpaperRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appLog: AppLog,
) {
    private val manager: WallpaperManager by lazy { WallpaperManager.getInstance(context) }
    private val dir: File get() = File(context.noBackupFilesDir, DIR).apply { mkdirs() }
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    /** The screen in portrait, in pixels (the whole display, under the system bars too). */
    fun screenSize(): Pair<Int, Int> {
        val (w, h) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)?.getRealMetrics(metrics)
            metrics.widthPixels to metrics.heightPixels
        }
        val safeW = w.takeIf { it > 0 } ?: FALLBACK_WIDTH
        val safeH = h.takeIf { it > 0 } ?: FALLBACK_HEIGHT
        return min(safeW, safeH) to max(safeW, safeH)
    }

    /** What this phone allows. Reads only the wallpaper's id and whether a copy may be read; nothing is kept. */
    @SuppressLint("MissingPermission")
    suspend fun support(): WallpaperSupport = withContext(Dispatchers.IO) {
        val supported = runCatching { manager.isWallpaperSupported }.getOrDefault(false)
        WallpaperSupport(
            supported = supported,
            allowed = supported && runCatching { manager.isSetWallpaperAllowed }.getOrDefault(false),
            liveHome = runCatching { manager.wallpaperInfo != null }.getOrDefault(false),
            canKeepCopy = supported && runCatching { manager.getWallpaperFile(WallpaperManager.FLAG_SYSTEM)?.close(); true }.getOrDefault(false),
        )
    }

    /** Opens a picture the user picked, shrunk to what the screen needs, and keeps a private copy. Null if it can't be read. */
    suspend fun importPicture(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        val (sw, sh) = screenSize()
        val started = SystemClock.elapsedRealtime()
        val bitmap = runCatching {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val scale = WallpaperFraming.openScale(info.size.width, info.size.height, sw, sh)
                decoder.setTargetSize((info.size.width * scale).roundToInt().coerceAtLeast(1), (info.size.height * scale).roundToInt().coerceAtLeast(1))
                // Software pixels, in sRGB, so the studio can read and draw them.
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            }
        }.onFailure { appLog.error(LogCategory.ERROR, "Wallpaper studio: picture not readable", it) }.getOrNull() ?: return@withContext null
        val tmp = File(dir, "$SOURCE.tmp")
        runCatching {
            tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            check(tmp.renameTo(File(dir, SOURCE)))
            File(dir, EDIT).delete()
        }.onFailure { tmp.delete(); appLog.error(LogCategory.ERROR, "Wallpaper studio: copy not saved", it) }
        appLog.info(LogCategory.DIAGNOSTIC, "Wallpaper studio: picture opened (${bitmap.width}x${bitmap.height}) in ${SystemClock.elapsedRealtime() - started} ms")
        bitmap
    }

    /** The private copy from last time, or null. */
    suspend fun loadPicture(): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(dir, SOURCE).takeIf { it.isFile } ?: return@withContext null
        runCatching {
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 })
        }.getOrNull()
    }

    suspend fun loadEdit(): WallpaperEdit? = withContext(Dispatchers.IO) {
        File(dir, EDIT).takeIf { it.isFile }?.let { f ->
            runCatching { json.decodeFromString(WallpaperEdit.serializer(), f.readText()).cleaned() }.getOrNull()
        }
    }

    suspend fun saveEdit(edit: WallpaperEdit) = withContext(Dispatchers.IO) {
        runCatching { File(dir, EDIT).writeText(json.encodeToString(WallpaperEdit.serializer(), edit)) }
            .onFailure { appLog.error(LogCategory.ERROR, "Wallpaper studio: edit not saved", it) }
        Unit
    }

    /** Deletes the picture's copy and its edit (not the kept wallpapers, which Restore needs). */
    suspend fun forgetPicture() = withContext(Dispatchers.IO) {
        File(dir, SOURCE).delete()
        File(dir, EDIT).delete()
        Unit
    }

    /** The wallpapers kept for Restore, or null. */
    suspend fun backup(): WallpaperBackup? = withContext(Dispatchers.IO) { readBackup() }

    private fun readBackup(): WallpaperBackup? = File(dir, BACKUP).takeIf { it.isFile }?.let { f ->
        runCatching { json.decodeFromString(WallpaperBackup.serializer(), f.readText()) }.getOrNull()
    }

    /**
     * Sets [home] and [lock] (the same bitmap when nothing differs) on [target]'s screens. The
     * wallpapers there before the studio's first change are kept first, where Android allows.
     */
    suspend fun apply(home: Bitmap, lock: Bitmap, target: WallpaperTarget): WallpaperOutcome = withContext(Dispatchers.IO) {
        if (!BuildConfig.WALLPAPER_STUDIO) return@withContext WallpaperOutcome.Failed("This version can't set wallpapers.")
        val support = support()
        support.blockedReason?.let { return@withContext WallpaperOutcome.Failed(it) }
        val started = SystemClock.elapsedRealtime()
        keepCurrent(target)
        var homeDone = false
        val result = runCatching {
            if (target == WallpaperTarget.BOTH && home === lock) {
                set(home, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
                homeDone = true
            } else {
                if (target.home) set(home, WallpaperManager.FLAG_SYSTEM).also { homeDone = true }
                if (target.lock) set(lock, WallpaperManager.FLAG_LOCK)
            }
        }
        val ms = SystemClock.elapsedRealtime() - started
        result.fold(
            onSuccess = {
                appLog.info(LogCategory.DIAGNOSTIC, "Wallpaper studio: set ${target.name} in $ms ms")
                WallpaperOutcome.Done(
                    when (target) {
                        WallpaperTarget.HOME -> "Wallpaper set on the home screen"
                        WallpaperTarget.LOCK -> "Wallpaper set on the lock screen"
                        WallpaperTarget.BOTH -> "Wallpaper set on the home and lock screens"
                    },
                )
            },
            onFailure = { e ->
                appLog.error(LogCategory.ERROR, "Wallpaper studio: set ${target.name} failed", e)
                val why = if (e is SecurityException) "Android didn't allow it" else "Android couldn't set it"
                WallpaperOutcome.Failed(
                    if (homeDone && target.lock) {
                        "The home screen changed, but the lock screen didn't: $why. Your lock-screen wallpaper is unchanged."
                    } else {
                        "The wallpaper wasn't changed: $why. Your current wallpaper is unchanged."
                    },
                )
            },
        )
    }

    @SuppressLint("MissingPermission")
    private fun set(bitmap: Bitmap, which: Int) {
        val id = manager.setBitmap(bitmap, null, false, which)
        check(id != 0) { "WallpaperManager returned no id" }
    }

    /**
     * Copies the wallpapers [target] is about to replace, unless a copy from an earlier change is
     * already kept for that screen (Restore puts back what was there before the studio).
     */
    private fun keepCurrent(target: WallpaperTarget) {
        val old = readBackup()
        var homeKept = old?.target?.home == true && old.homeKept
        var homeWasDefault = old?.target?.home == true && old.homeWasDefault
        var lockKept = old?.target?.lock == true && old.lockKept
        var lockWasShared = old?.target?.lock == true && old.lockWasShared
        val coversHome = old?.target?.home == true
        val coversLock = old?.target?.lock == true
        if (target.home && !coversHome) {
            when (copy(WallpaperManager.FLAG_SYSTEM, HOME_COPY)) {
                Copy.KEPT -> homeKept = true
                // No file and no live wallpaper: the phone's built-in one, put back by clearing.
                Copy.NONE -> homeWasDefault = runCatching { manager.wallpaperInfo == null }.getOrDefault(false)
                Copy.DENIED -> Unit
            }
        }
        if (target.lock && !coversLock) {
            // No lock-screen wallpaper of its own: the lock screen shows the home one.
            lockWasShared = runCatching { manager.getWallpaperId(WallpaperManager.FLAG_LOCK) < 0 }.getOrDefault(false)
            if (!lockWasShared) lockKept = copy(WallpaperManager.FLAG_LOCK, LOCK_COPY) == Copy.KEPT
        }
        val union = when {
            (target.home || coversHome) && (target.lock || coversLock) -> WallpaperTarget.BOTH
            target.home || coversHome -> WallpaperTarget.HOME
            else -> WallpaperTarget.LOCK
        }
        val backup = WallpaperBackup(union, old?.takenAtMillis ?: System.currentTimeMillis(), homeKept, homeWasDefault, lockKept, lockWasShared)
        runCatching { File(dir, BACKUP).writeText(json.encodeToString(WallpaperBackup.serializer(), backup)) }
            .onFailure { appLog.error(LogCategory.ERROR, "Wallpaper studio: backup note not saved", it) }
    }

    private enum class Copy { KEPT, NONE, DENIED }

    @SuppressLint("MissingPermission")
    private fun copy(which: Int, name: String): Copy = try {
        val pfd = manager.getWallpaperFile(which)
        if (pfd == null) {
            Copy.NONE
        } else {
            pfd.use { FileInputStream(it.fileDescriptor).use { input -> File(dir, name).outputStream().use { out -> input.copyTo(out) } } }
            Copy.KEPT
        }
    } catch (_: SecurityException) {
        Copy.DENIED
    } catch (e: Exception) {
        appLog.error(LogCategory.ERROR, "Wallpaper studio: current wallpaper not copied", e)
        File(dir, name).delete()
        Copy.DENIED
    }

    /** Puts back the wallpapers kept before the studio's first change, then forgets them. */
    @SuppressLint("MissingPermission")
    suspend fun restore(): WallpaperOutcome = withContext(Dispatchers.IO) {
        if (!BuildConfig.WALLPAPER_STUDIO) return@withContext WallpaperOutcome.Failed("This version can't set wallpapers.")
        val backup = readBackup() ?: return@withContext WallpaperOutcome.Failed("There's no earlier wallpaper to put back.")
        val result = runCatching {
            if (backup.target.home) {
                when {
                    backup.homeKept -> FileInputStream(File(dir, HOME_COPY)).use { manager.setStream(it, null, false, WallpaperManager.FLAG_SYSTEM) }
                    backup.homeWasDefault -> manager.clear(WallpaperManager.FLAG_SYSTEM)
                }
            }
            if (backup.target.lock) {
                when {
                    backup.lockWasShared -> manager.clear(WallpaperManager.FLAG_LOCK)
                    backup.lockKept -> FileInputStream(File(dir, LOCK_COPY)).use { manager.setStream(it, null, false, WallpaperManager.FLAG_LOCK) }
                }
            }
        }
        result.fold(
            onSuccess = {
                forgetBackup()
                appLog.info(LogCategory.DIAGNOSTIC, "Wallpaper studio: restored ${backup.target.name}")
                WallpaperOutcome.Done(if (backup.restorable) "Your earlier wallpaper is back" else "Put back what could be restored")
            },
            onFailure = { e ->
                appLog.error(LogCategory.ERROR, "Wallpaper studio: restore failed", e)
                WallpaperOutcome.Failed("Android couldn't put the earlier wallpaper back. Your current wallpaper is unchanged.")
            },
        )
    }

    /** Deletes the kept wallpapers. */
    suspend fun forgetBackup() = withContext(Dispatchers.IO) {
        listOf(BACKUP, HOME_COPY, LOCK_COPY).forEach { File(dir, it).delete() }
        Unit
    }

    private companion object {
        const val DIR = "wallpaper_studio"
        const val SOURCE = "picture.jpg"
        const val EDIT = "edit.json"
        const val BACKUP = "kept.json"
        const val HOME_COPY = "kept-home"
        const val LOCK_COPY = "kept-lock"
        const val JPEG_QUALITY = 92
        const val FALLBACK_WIDTH = 1080
        const val FALLBACK_HEIGHT = 2400
    }
}
