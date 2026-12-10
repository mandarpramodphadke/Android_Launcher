package com.ailauncher.data.files

import android.content.ContentResolver
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.core.net.toUri
import com.ailauncher.domain.model.DuplicateScan
import com.ailauncher.domain.model.FileAccessLevel
import com.ailauncher.domain.model.StorageBreakdown
import com.ailauncher.domain.model.StorageCategory
import com.ailauncher.domain.model.StorageCategoryUsage
import com.ailauncher.domain.repository.StorageAnalyzer
import com.ailauncher.domain.system.DuplicateFinder
import com.ailauncher.domain.system.StorageCategories
import com.ailauncher.domain.util.bestEffort
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * SYSTEM_DASHBOARD: the storage analyser. Reads MediaStore (sizes, types, names) and, for the
 * duplicate scan the user starts, the contents of same-size files to hash them. It never changes
 * or deletes anything; the page asks Android to delete, which shows its own confirmation.
 */
@Singleton
class StorageAnalyzerImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val files: FileRepositoryImpl,
) : StorageAnalyzer {

    private val resolver: ContentResolver get() = context.contentResolver

    override suspend fun breakdown(): StorageBreakdown = withContext(Dispatchers.IO) {
        val access = files.accessLevel()
        if (access == FileAccessLevel.NONE || access == FileAccessLevel.FOLDERS) {
            return@withContext StorageBreakdown(emptyList(), 0, 0, access)
        }
        val bytes = LongArray(StorageCategory.entries.size)
        val counts = IntArray(StorageCategory.entries.size)
        var downloadsBytes = 0L
        var downloadsFiles = 0
        val projection = buildList {
            add(MediaStore.MediaColumns.MIME_TYPE)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.SIZE)
            add(MediaStore.Files.FileColumns.MEDIA_TYPE)
            add(MediaStore.MediaColumns.RELATIVE_PATH)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) add(MediaStore.MediaColumns.IS_DOWNLOAD)
        }.toTypedArray()
        val args = Bundle().apply { putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "${MediaStore.MediaColumns.SIZE} > 0") }
        bestEffort {
            resolver.query(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL), projection, args, null)?.use { cursor ->
                val mime = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val name = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val size = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val mediaType = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
                val path = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
                val isDownload = cursor.getColumnIndex(MediaStore.MediaColumns.IS_DOWNLOAD)
                while (cursor.moveToNext()) {
                    val length = cursor.getLong(size)
                    val category = StorageCategories.of(
                        mimeType = if (cursor.isNull(mime)) null else cursor.getString(mime),
                        name = if (cursor.isNull(name)) "" else cursor.getString(name),
                        mediaType = if (cursor.isNull(mediaType)) null else cursor.getInt(mediaType),
                    )
                    bytes[category.ordinal] += length
                    counts[category.ordinal]++
                    val relative = if (cursor.isNull(path)) null else cursor.getString(path)
                    val download = (isDownload >= 0 && !cursor.isNull(isDownload) && cursor.getInt(isDownload) == 1) || relative?.startsWith("Download") == true
                    if (download) {
                        downloadsBytes += length
                        downloadsFiles++
                    }
                }
            }
        }
        StorageBreakdown(
            categories = StorageCategory.entries.map { StorageCategoryUsage(it, bytes[it.ordinal], counts[it.ordinal]) }.filter { it.files > 0 },
            downloadsBytes = downloadsBytes,
            downloadsFiles = downloadsFiles,
            access = access,
        )
    }

    override fun findDuplicates(): Flow<DuplicateScan> = flow {
        val result = files.filesAtLeast(DuplicateFinder.MIN_BYTES, MAX_FILES)
        val groups = DuplicateFinder.candidates(result.files)
        val (tooLarge, toHash) = groups.flatten().partition { it.sizeBytes > DuplicateFinder.MAX_FILE_BYTES }
        val hashes = HashMap<String, String>()
        emit(DuplicateScan.Checking(0, toHash.size))
        toHash.forEachIndexed { index, file ->
            currentCoroutineContext().ensureActive()
            sha256(file.uri)?.let { hashes[file.uri] = it }
            emit(DuplicateScan.Checking(index + 1, toHash.size))
        }
        emit(DuplicateScan.Done(DuplicateFinder.groups(toHash, hashes), checked = hashes.size, skippedLarge = tooLarge.size, access = result.accessLevel))
    }.flowOn(Dispatchers.IO)

    private suspend fun sha256(uri: String): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        resolver.openInputStream(uri.toUri())?.use { input ->
            val buffer = ByteArray(BUFFER)
            var read = input.read(buffer)
            var chunks = 0
            while (read >= 0) {
                digest.update(buffer, 0, read)
                if (++chunks % 64 == 0) currentCoroutineContext().ensureActive()
                read = input.read(buffer)
            }
        } ?: return@runCatching null
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    private companion object {
        const val MAX_FILES = 20_000
        const val BUFFER = 256 * 1024
    }
}
