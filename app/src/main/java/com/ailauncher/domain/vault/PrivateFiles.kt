package com.ailauncher.domain.vault

import kotlinx.serialization.Serializable
import java.util.Locale

/** What a private file is, for the filter chips, its tile and how it opens. */
enum class PrivateFileKind(val label: String) {
    PHOTO("Photos"),
    VIDEO("Videos"),
    AUDIO("Audio"),
    DOCUMENT("Documents"),
    OTHER("Other"),
}

/** How the Files tab is sorted. */
enum class PrivateFileSort(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    NAME("Name"),
    LARGEST("Largest"),
}

/** How a private file opens inside AI Launcher (anything else opens in another app). */
enum class PrivateViewer { IMAGE, MEDIA, PDF, TEXT, NONE }

/**
 * One file in Private Space. The list itself is stored encrypted ([PrivateFileIndex]), so the
 * names never sit on the phone in the clear.
 */
@Serializable
data class PrivateFile(
    val id: String,
    val name: String,
    val mimeType: String,
    val size: Long,
    val addedAt: Long,
    /** When the original was last changed, if its app said. */
    val modifiedAt: Long? = null,
    val durationMs: Long? = null,
    val hasThumbnail: Boolean = false,
) {
    val kind: PrivateFileKind get() = PrivateFileRules.kindOf(mimeType, name)
    val viewer: PrivateViewer get() = PrivateFileRules.viewerFor(mimeType, name)
}

/** The encrypted list of files ("index"). */
@Serializable
data class PrivateFileIndex(val version: Int = 1, val files: List<PrivateFile> = emptyList())

/** The Files tab's list. */
sealed interface PrivateFilesState {
    data object Loading : PrivateFilesState
    data class Ready(val files: List<PrivateFile>, val usedBytes: Long) : PrivateFilesState
    /** The files can't be read: [message] says why, for the user. */
    data class Broken(val message: String) : PrivateFilesState
}

/** What a finished export did. */
data class PrivateExportResult(val saved: Int, val failed: Int, val removed: Int)

/** What a finished import did. */
data class PrivateImportResult(
    val added: Int,
    val failed: Int,
    /** Originals the user asked to remove that are now gone from the phone. */
    val removed: Int = 0,
    /** Originals the user asked to remove that their app wouldn't delete. */
    val notRemoved: Int = 0,
    val noSpace: Boolean = false,
)

/** An import in progress. */
data class PrivateImportProgress(val done: Int, val total: Int, val bytesDone: Long, val bytesTotal: Long) {
    val fraction: Float get() = when {
        bytesTotal > 0 -> (bytesDone.toFloat() / bytesTotal).coerceIn(0f, 1f)
        total > 0 -> done.toFloat() / total
        else -> 0f
    }
}

object PrivateFileRules {
    /** Room kept free on the phone beyond the file being added, so the phone never fills up. */
    const val FREE_SPACE_MARGIN = 200L * 1024 * 1024
    /** Text files open in the app up to this size; bigger ones open in another app. */
    const val MAX_TEXT_BYTES = 1024 * 1024
    /** Pictures up to this size decode in one go (orientation and HEIF handled by Android). */
    const val MAX_WHOLE_IMAGE_BYTES = 48L * 1024 * 1024
    const val MAX_NAME_LENGTH = 120

    private val PHOTO_EXT = setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "avif", "dng")
    private val VIDEO_EXT = setOf("mp4", "m4v", "mkv", "webm", "3gp", "mov", "avi", "ts")
    private val AUDIO_EXT = setOf("mp3", "m4a", "aac", "wav", "ogg", "opus", "flac", "amr", "mid")
    private val DOCUMENT_EXT = setOf(
        "pdf", "txt", "md", "csv", "rtf", "doc", "docx", "odt", "xls", "xlsx", "ods", "ppt", "pptx", "odp",
        "epub", "json", "xml", "html", "htm", "log",
    )
    private val TEXT_EXT = setOf("txt", "md", "csv", "json", "xml", "log")
    private val DOCUMENT_MIME_PREFIXES = listOf(
        "application/pdf", "text/", "application/msword", "application/vnd.openxmlformats-officedocument",
        "application/vnd.ms-", "application/vnd.oasis.opendocument", "application/rtf", "application/epub",
        "application/json", "application/xml",
    )

    fun extensionOf(name: String): String =
        name.substringAfterLast('.', "").lowercase(Locale.ROOT).takeIf { it.length in 1..6 } ?: ""

    fun kindOf(mimeType: String, name: String): PrivateFileKind {
        val mime = mimeType.lowercase(Locale.ROOT)
        val ext = extensionOf(name)
        return when {
            mime.startsWith("image/") -> PrivateFileKind.PHOTO
            mime.startsWith("video/") -> PrivateFileKind.VIDEO
            mime.startsWith("audio/") -> PrivateFileKind.AUDIO
            DOCUMENT_MIME_PREFIXES.any { mime.startsWith(it) } -> PrivateFileKind.DOCUMENT
            ext in PHOTO_EXT -> PrivateFileKind.PHOTO
            ext in VIDEO_EXT -> PrivateFileKind.VIDEO
            ext in AUDIO_EXT -> PrivateFileKind.AUDIO
            ext in DOCUMENT_EXT -> PrivateFileKind.DOCUMENT
            else -> PrivateFileKind.OTHER
        }
    }

    fun viewerFor(mimeType: String, name: String): PrivateViewer {
        val mime = mimeType.lowercase(Locale.ROOT)
        val ext = extensionOf(name)
        return when (kindOf(mimeType, name)) {
            PrivateFileKind.PHOTO -> PrivateViewer.IMAGE
            PrivateFileKind.VIDEO, PrivateFileKind.AUDIO -> PrivateViewer.MEDIA
            PrivateFileKind.DOCUMENT -> when {
                mime == "application/pdf" || ext == "pdf" -> PrivateViewer.PDF
                mime == "text/plain" || mime == "text/csv" || mime == "text/markdown" || ext in TEXT_EXT -> PrivateViewer.TEXT
                else -> PrivateViewer.NONE
            }
            PrivateFileKind.OTHER -> PrivateViewer.NONE
        }
    }

    /** The MIME type to store: the one the source gave, else one guessed from the name. */
    fun mimeTypeFor(given: String?, name: String): String {
        val clean = given?.trim()?.lowercase(Locale.ROOT)
        if (!clean.isNullOrEmpty() && clean != "application/octet-stream" && '/' in clean) return clean
        return when (extensionOf(name)) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "heic" -> "image/heic"
            "heif" -> "image/heif"
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "3gp" -> "video/3gpp"
            "mov" -> "video/quicktime"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "wav" -> "audio/wav"
            "ogg", "opus" -> "audio/ogg"
            "flac" -> "audio/flac"
            "pdf" -> "application/pdf"
            "txt", "log" -> "text/plain"
            "md" -> "text/markdown"
            "csv" -> "text/csv"
            "json" -> "application/json"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "doc" -> "application/msword"
            "xls" -> "application/vnd.ms-excel"
            "ppt" -> "application/vnd.ms-powerpoint"
            "zip" -> "application/zip"
            "apk" -> "application/vnd.android.package-archive"
            else -> "application/octet-stream"
        }
    }

    /** A file name safe to show and to save under: no folders, no control characters, not too long. */
    fun cleanName(raw: String?, fallback: String = "File"): String {
        val base = raw.orEmpty().substringAfterLast('/').substringAfterLast('\\')
            .filter { !it.isISOControl() && it != ':' && it != '*' && it != '?' && it != '"' && it != '<' && it != '>' && it != '|' }
            .trim().trim('.')
        val name = base.ifEmpty { fallback }
        if (name.length <= MAX_NAME_LENGTH) return name
        val ext = extensionOf(name)
        val keep = MAX_NAME_LENGTH - (if (ext.isEmpty()) 0 else ext.length + 1)
        return name.take(keep).trimEnd() + if (ext.isEmpty()) "" else ".$ext"
    }

    /** A new name typed by the user, keeping the old extension when the new name drops it. */
    fun renamed(old: String, typed: String): String? {
        val clean = cleanName(typed, fallback = "")
        if (clean.isEmpty()) return null
        val oldExt = extensionOf(old)
        return if (oldExt.isNotEmpty() && extensionOf(clean).isEmpty()) cleanName("$clean.$oldExt") else clean
    }

    /** [files] of [kind] (all when null) whose name contains [query], in [sort] order. */
    fun visible(files: List<PrivateFile>, kind: PrivateFileKind?, query: String, sort: PrivateFileSort): List<PrivateFile> {
        val q = query.trim().lowercase(Locale.ROOT)
        val shown = files.filter { (kind == null || it.kind == kind) && (q.isEmpty() || it.name.lowercase(Locale.ROOT).contains(q)) }
        return when (sort) {
            PrivateFileSort.NEWEST -> shown.sortedWith(compareByDescending<PrivateFile> { it.addedAt }.thenBy { it.name.lowercase(Locale.ROOT) })
            PrivateFileSort.OLDEST -> shown.sortedWith(compareBy<PrivateFile> { it.addedAt }.thenBy { it.name.lowercase(Locale.ROOT) })
            PrivateFileSort.NAME -> shown.sortedWith(compareBy<PrivateFile> { it.name.lowercase(Locale.ROOT) }.thenBy { it.id })
            PrivateFileSort.LARGEST -> shown.sortedWith(compareByDescending<PrivateFile> { it.size }.thenBy { it.name.lowercase(Locale.ROOT) })
        }
    }

    /** How many files there are of each kind (kinds with none are left out). */
    fun counts(files: List<PrivateFile>): Map<PrivateFileKind, Int> =
        PrivateFileKind.entries.associateWith { kind -> files.count { it.kind == kind } }.filterValues { it > 0 }

    /** Whether [size] more bytes fit, keeping [FREE_SPACE_MARGIN] free. */
    fun fits(size: Long, freeBytes: Long): Boolean = size >= 0 && freeBytes - size >= FREE_SPACE_MARGIN

    /** "812 B", "4.2 MB" (decimal units, as the phone's storage settings show them). */
    fun size(bytes: Long): String {
        if (bytes < 1000) return "${bytes.coerceAtLeast(0)} B"
        val units = listOf("kB", "MB", "GB", "TB")
        var value = bytes / 1000.0
        var unit = 0
        while (value >= 999.95 && unit < units.lastIndex) {
            value /= 1000.0
            unit++
        }
        return if (value >= 100) "%.0f %s".format(Locale.ROOT, value, units[unit]) else "%.1f %s".format(Locale.ROOT, value, units[unit])
    }

    /** "1:05" or "1:02:03". */
    fun duration(ms: Long): String {
        val total = (ms / 1000).coerceAtLeast(0)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(Locale.ROOT, h, m, s) else "%d:%02d".format(Locale.ROOT, m, s)
    }

    /** A short summary for the import message. */
    fun importMessage(result: PrivateImportResult): String {
        val parts = mutableListOf<String>()
        parts += when (result.added) {
            0 -> "Nothing was added"
            1 -> "1 file added to Private Space"
            else -> "${result.added} files added to Private Space"
        }
        if (result.failed > 0) parts += "${result.failed} couldn't be read"
        if (result.noSpace) parts += "the phone is almost full"
        if (result.removed > 0) parts += "${result.removed} removed from the phone"
        if (result.notRemoved > 0) parts += "${result.notRemoved} still on the phone (delete ${if (result.notRemoved == 1) "it" else "them"} in your files app)"
        return parts.joinToString(" · ")
    }
}
