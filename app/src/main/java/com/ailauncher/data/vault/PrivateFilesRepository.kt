package com.ailauncher.data.vault

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelFileDescriptor
import android.os.ProxyFileDescriptorCallback
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.system.ErrnoException
import android.system.OsConstants
import androidx.core.graphics.createBitmap
import com.ailauncher.di.ApplicationScope
import com.ailauncher.domain.lab.AppLog
import com.ailauncher.domain.lab.LogCategory
import com.ailauncher.domain.util.bestEffort
import com.ailauncher.domain.vault.FileRandomSource
import com.ailauncher.domain.vault.PrivateExportResult
import com.ailauncher.domain.vault.PrivateFile
import com.ailauncher.domain.vault.PrivateFileIndex
import com.ailauncher.domain.vault.PrivateFileKind
import com.ailauncher.domain.vault.PrivateFileRules
import com.ailauncher.domain.vault.PrivateFilesState
import com.ailauncher.domain.vault.PrivateImportProgress
import com.ailauncher.domain.vault.PrivateImportResult
import com.ailauncher.domain.vault.VaultCipher
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * PRIVATE_FILES (1.32): photos, videos and documents kept inside AI Launcher, encrypted.
 *
 * Everything lives in `no_backup/private_files` (left out of every Android backup and phone
 * transfer: the key can't leave this phone, so a copy elsewhere couldn't be opened anyway):
 * `key` (the vault key, sealed by the key store), `index` (the encrypted list of files),
 * `items/<id>` and `thumbs/<id>` (encrypted contents and thumbnails), `tmp/` (imports in progress).
 *
 * Files are only decrypted in memory, a segment at a time: viewers read through
 * [VaultCipher.Reader], and another app the user opens a file in reads it through
 * [PrivateFilesProvider], which decrypts on the fly and stops working once the space locks.
 */
@Singleton
class PrivateFilesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
    private val log: AppLog,
) {
    private val root = File(context.noBackupFilesDir, "private_files")
    private val itemsDir = File(root, "items")
    private val thumbsDir = File(root, "thumbs")
    private val tmpDir = File(root, "tmp")
    private val indexFile = File(root, "index")
    private val keyStore = PrivateFilesKey(File(root, "key"))
    private val resolver: ContentResolver get() = context.contentResolver
    private val random = SecureRandom()
    private val json = Json { ignoreUnknownKeys = true }

    private val mutex = Mutex()
    private val importMutex = Mutex()
    @Volatile private var vaultKey: ByteArray? = null
    private var index: PrivateFileIndex? = null
    private var cleaned = false
    private val thumbnails = object : android.util.LruCache<String, Bitmap>(THUMB_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }
    /** Share tokens → file ids, for [PrivateFilesProvider]. Cleared on [lock]. */
    private val grants = ConcurrentHashMap<String, String>()
    private val ioThread by lazy { HandlerThread("private-files").apply { start() } }

    private val _state = MutableStateFlow<PrivateFilesState>(PrivateFilesState.Loading)
    val state: StateFlow<PrivateFilesState> = _state.asStateFlow()

    private val _importing = MutableStateFlow<PrivateImportProgress?>(null)
    val importing: StateFlow<PrivateImportProgress?> = _importing.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    /** One-off results for the user (imports finish while the screen may be gone). */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    /** Loads the list (when the Files tab opens). */
    fun refresh() {
        scope.launch {
            runCatching { mutex.withLock { ensureLoaded() } }
                .onFailure { error -> _state.value = PrivateFilesState.Broken(brokenMessage(error)) }
        }
    }

    /**
     * Locks: forgets the key, the thumbnails and every link given to another app. The files
     * stay encrypted on the phone; an import that is running carries on.
     */
    fun lock() {
        grants.clear()
        thumbnails.evictAll()
        // Only the reference is dropped: an import that is running, or a reader that is being
        // opened, may still hold this array, and zeroing it would encrypt with a key of zeros.
        vaultKey = null
        index = null
        if (_state.value !is PrivateFilesState.Broken) _state.value = PrivateFilesState.Loading
    }

    // ---------------------------------------------------------------------------------- import

    /** Adds [uris] (from the document picker). With [removeOriginals], deletes each one once it is safely in. */
    fun import(uris: List<Uri>, removeOriginals: Boolean) {
        if (uris.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            importMutex.withLock {
                val started = System.currentTimeMillis()
                val result = runCatching { importAll(uris, removeOriginals) }.getOrElse { error ->
                    // The type only: an exception's message can name a file.
                    log.error(LogCategory.DIAGNOSTIC, "Private files: import failed (${error.javaClass.simpleName})")
                    _state.value = PrivateFilesState.Broken(brokenMessage(error))
                    PrivateImportResult(added = 0, failed = uris.size)
                }
                _importing.value = null
                log.info(
                    LogCategory.DIAGNOSTIC,
                    "Private files: import of ${uris.size} took ${System.currentTimeMillis() - started} ms · added ${result.added}, failed ${result.failed}, removed ${result.removed}, kept ${result.notRemoved}",
                )
                _messages.tryEmit(PrivateFileRules.importMessage(result))
            }
        }
    }

    private suspend fun importAll(uris: List<Uri>, removeOriginals: Boolean): PrivateImportResult {
        // The import's own copy: Private Space may lock while it runs.
        val key = mutex.withLock { ensureLoaded(); requireKey() }.copyOf()
        try {
            return importWith(key, uris, removeOriginals)
        } finally {
            key.fill(0)
        }
    }

    private suspend fun importWith(key: ByteArray, uris: List<Uri>, removeOriginals: Boolean): PrivateImportResult {
        val sources = uris.map { describe(it) }
        val totalBytes = sources.sumOf { it.size ?: 0L }
        var bytesDone = 0L
        var added = 0
        var failed = 0
        var removed = 0
        var notRemoved = 0
        var noSpace = false
        _importing.value = PrivateImportProgress(0, sources.size, 0, totalBytes)
        sources.forEachIndexed { i, source ->
            val expected = source.size
            if (expected != null && !PrivateFileRules.fits(expected, freeSpace())) {
                noSpace = true
                failed++
                return@forEachIndexed
            }
            val id = newId()
            val tmpItem = File(tmpDir, id)
            val tmpThumb = File(tmpDir, "$id.thumb")
            try {
                val before = bytesDone
                val plainSize = resolver.openInputStream(source.uri)?.use { input ->
                    FileOutputStream(tmpItem).use { out ->
                        val counted = CountingStream(input) { n ->
                            bytesDone = before + n
                            _importing.value = PrivateImportProgress(i, sources.size, bytesDone, totalBytes)
                        }
                        val size = VaultCipher.encrypt(key, counted, out.buffered(BUFFER), random)
                        out.fd.sync()
                        size
                    }
                } ?: throw IOException("No data")
                bytesDone = before + (expected ?: plainSize)
                val kind = PrivateFileRules.kindOf(source.mimeType, source.name)
                val thumb = runCatching { thumbnailFromSource(source.uri, kind, source.mimeType) }.getOrNull()
                val hasThumb = thumb != null && runCatching { writeEncrypted(key, tmpThumb) { thumb.compress(Bitmap.CompressFormat.JPEG, THUMB_QUALITY, it) } }.isSuccess
                thumb?.recycle()
                val duration = if (kind == PrivateFileKind.VIDEO || kind == PrivateFileKind.AUDIO) durationOf(source.uri) else null
                val file = PrivateFile(
                    id = id,
                    name = source.name,
                    mimeType = source.mimeType,
                    size = plainSize,
                    addedAt = System.currentTimeMillis(),
                    modifiedAt = source.modifiedAt,
                    durationMs = duration,
                    hasThumbnail = hasThumb,
                )
                mutex.withLock {
                    val current = ensureLoaded()
                    if (!tmpItem.renameTo(File(itemsDir, id))) throw IOException("Couldn't move the file in")
                    if (hasThumb) tmpThumb.renameTo(File(thumbsDir, id))
                    save(current.copy(files = current.files + file))
                }
                added++
                if (removeOriginals) {
                    if (deleteOriginal(source.uri)) removed++ else notRemoved++
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                failed++
                log.warn(LogCategory.DIAGNOSTIC, "Private files: one file failed (${e.javaClass.simpleName})")
                if (freeSpace() < PrivateFileRules.FREE_SPACE_MARGIN) noSpace = true
            } finally {
                tmpItem.delete()
                tmpThumb.delete()
            }
            _importing.value = PrivateImportProgress(i + 1, sources.size, bytesDone, totalBytes)
        }
        return PrivateImportResult(added, failed, removed, notRemoved, noSpace)
    }

    private class Source(val uri: Uri, val name: String, val mimeType: String, val size: Long?, val modifiedAt: Long?)

    private fun describe(uri: Uri): Source {
        var name: String? = null
        var size: Long? = null
        var modified: Long? = null
        bestEffort {
            resolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 && !c.isNull(it) }?.let { name = c.getString(it) }
                    c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !c.isNull(it) }?.let { size = c.getLong(it) }
                    c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED).takeIf { it >= 0 && !c.isNull(it) }?.let { modified = c.getLong(it) }
                }
            }
        }
        val clean = PrivateFileRules.cleanName(name, fallback = "File")
        val mime = PrivateFileRules.mimeTypeFor(runCatching { resolver.getType(uri) }.getOrNull(), clean)
        return Source(uri, clean, mime, size?.takeIf { it >= 0 }, modified?.takeIf { it > 0 })
    }

    private fun deleteOriginal(uri: Uri): Boolean = runCatching {
        if (DocumentsContract.isDocumentUri(context, uri)) DocumentsContract.deleteDocument(resolver, uri)
        else resolver.delete(uri, null, null) > 0
    }.getOrDefault(false)

    private fun thumbnailFromSource(uri: Uri, kind: PrivateFileKind, mime: String): Bitmap? {
        if (kind != PrivateFileKind.PHOTO && kind != PrivateFileKind.VIDEO && mime != "application/pdf") return null
        runCatching { resolver.loadThumbnail(uri, android.util.Size(THUMB_SIZE, THUMB_SIZE), null) }.getOrNull()?.let { return it }
        return when {
            kind == PrivateFileKind.PHOTO -> ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                fitInside(decoder, info.size.width, info.size.height, THUMB_SIZE)
            }
            kind == PrivateFileKind.VIDEO -> MediaMetadataRetriever().useRetriever { retriever ->
                retriever.setDataSource(context, uri)
                retriever.getScaledFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, THUMB_SIZE, THUMB_SIZE)
            }
            else -> resolver.openFileDescriptor(uri, "r")?.use { pdfFirstPage(it) }
        }
    }

    private fun durationOf(uri: Uri): Long? = runCatching {
        MediaMetadataRetriever().useRetriever { retriever ->
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        }
    }.getOrNull()

    // ---------------------------------------------------------------------------------- changes

    suspend fun delete(ids: Collection<String>) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = ensureLoaded()
            val gone = ids.toSet()
            save(current.copy(files = current.files.filterNot { it.id in gone }))
            gone.forEach { id ->
                File(itemsDir, id).delete()
                File(thumbsDir, id).delete()
                thumbnails.remove(id)
            }
            grants.entries.removeIf { it.value in gone }
        }
        log.info(LogCategory.DIAGNOSTIC, "Private files: deleted ${ids.size}")
    }

    /** Renames [id]; false when [typed] isn't a usable name. */
    suspend fun rename(id: String, typed: String): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = ensureLoaded()
            val file = current.files.firstOrNull { it.id == id } ?: return@withLock false
            val name = PrivateFileRules.renamed(file.name, typed) ?: return@withLock false
            save(current.copy(files = current.files.map { if (it.id == id) it.copy(name = name) else it }))
            true
        }
    }

    /** Saves [file] to [target] (from the "save as" picker). With [removeAfter], takes it out of the space. */
    suspend fun exportTo(file: PrivateFile, target: Uri, removeAfter: Boolean): Boolean = withContext(Dispatchers.IO) {
        val ok = runCatching {
            resolver.openOutputStream(target, "wt")?.use { out -> openReader(file.id).use { it.stream().copyTo(out, BUFFER) } } != null
        }.getOrDefault(false)
        if (ok && removeAfter) delete(listOf(file.id))
        ok
    }

    /** Saves [files] into the folder [tree] (from the folder picker). */
    suspend fun exportAll(files: List<PrivateFile>, tree: Uri, removeAfter: Boolean): PrivateExportResult = withContext(Dispatchers.IO) {
        var saved = 0
        var failed = 0
        val done = mutableListOf<String>()
        val parent = runCatching { DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree)) }.getOrNull()
        for (file in files) {
            val ok = parent != null && runCatching {
                val created = DocumentsContract.createDocument(resolver, parent, file.mimeType, file.name) ?: throw IOException("Not created")
                resolver.openOutputStream(created, "w")?.use { out -> openReader(file.id).use { it.stream().copyTo(out, BUFFER) } } ?: throw IOException("Not opened")
            }.isSuccess
            if (ok) {
                saved++
                done += file.id
            } else {
                failed++
            }
        }
        if (removeAfter && done.isNotEmpty()) delete(done)
        log.info(LogCategory.DIAGNOSTIC, "Private files: exported $saved, failed $failed")
        PrivateExportResult(saved, failed, if (removeAfter) done.size else 0)
    }

    // ---------------------------------------------------------------------------------- reading

    /** A reader of [id]'s plain bytes; close it when done. */
    fun openReader(id: String): VaultCipher.Reader {
        val key = vaultKey ?: throw IOException("Private Space is locked")
        return VaultCipher.Reader(key, FileRandomSource(File(itemsDir, checkedId(id))))
    }

    suspend fun thumbnail(file: PrivateFile): Bitmap? {
        if (!file.hasThumbnail) return null
        thumbnails.get(file.id)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val key = vaultKey ?: mutex.withLock { ensureLoaded(); requireKey() }
                VaultCipher.Reader(key, FileRandomSource(File(thumbsDir, checkedId(file.id)))).use { reader ->
                    BitmapFactory.decodeStream(reader.stream())
                }
            }.getOrNull()?.also { thumbnails.put(file.id, it) }
        }
    }

    /** [file] as a picture no bigger than [maxSide] on its longer side. */
    suspend fun image(file: PrivateFile, maxSide: Int): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            openReader(file.id).use { reader ->
                if (reader.size <= PrivateFileRules.MAX_WHOLE_IMAGE_BYTES) {
                    val bytes = ByteArray(reader.size.toInt())
                    readFully(reader, bytes)
                    try {
                        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
                            fitInside(decoder, info.size.width, info.size.height, maxSide)
                        }
                    } finally {
                        bytes.fill(0)
                    }
                } else {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeStream(reader.stream(), null, bounds)
                    var sample = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
                    BitmapFactory.decodeStream(reader.stream(), null, BitmapFactory.Options().apply { inSampleSize = sample })
                }
            }
        }.getOrNull()
    }

    /** The text of a small text file, or null. */
    suspend fun text(file: PrivateFile): String? = withContext(Dispatchers.IO) {
        if (file.size > PrivateFileRules.MAX_TEXT_BYTES) return@withContext null
        runCatching {
            openReader(file.id).use { reader ->
                val bytes = ByteArray(reader.size.toInt())
                readFully(reader, bytes)
                String(bytes, Charsets.UTF_8).also { bytes.fill(0) }
            }
        }.getOrNull()
    }

    /** A seekable descriptor that decrypts [id] as it is read (for PdfRenderer and other apps). */
    fun openDescriptor(id: String): ParcelFileDescriptor {
        val reader = openReader(id)
        val storage = context.getSystemService(StorageManager::class.java)
        return storage.openProxyFileDescriptor(
            ParcelFileDescriptor.MODE_READ_ONLY,
            object : ProxyFileDescriptorCallback() {
                override fun onGetSize(): Long = reader.size

                override fun onRead(offset: Long, size: Int, data: ByteArray): Int = try {
                    var done = 0
                    while (done < size) {
                        val n = reader.read(offset + done, data, done, size - done)
                        if (n <= 0) break
                        done += n
                    }
                    done
                } catch (e: IOException) {
                    throw ErrnoException("onRead", OsConstants.EIO)
                }

                override fun onRelease() = reader.close()
            },
            Handler(ioThread.looper),
        )
    }

    // ---------------------------------------------------------------------------------- sharing

    /** A link another app can read [file] through, until the space locks. */
    fun shareUri(file: PrivateFile): Uri {
        val token = newId()
        grants[token] = file.id
        return Uri.Builder().scheme(ContentResolver.SCHEME_CONTENT).authority(PrivateFilesProvider.authority(context))
            .appendPath(token).appendPath(file.name).build()
    }

    internal fun granted(token: String): PrivateFile? {
        val id = grants[token] ?: return null
        return index?.files?.firstOrNull { it.id == id }
    }

    // ---------------------------------------------------------------------------------- storage

    /** Loads the index (and the key) if needed. Call with [mutex] held. */
    private fun ensureLoaded(): PrivateFileIndex {
        index?.let { return it }
        root.mkdirs()
        itemsDir.mkdirs()
        thumbsDir.mkdirs()
        tmpDir.mkdirs()
        if (!cleaned) {
            tmpDir.listFiles()?.forEach { it.delete() }
        }
        val key = requireKey()
        val loaded = if (indexFile.exists()) {
            VaultCipher.Reader(key, FileRandomSource(indexFile)).use { reader ->
                json.decodeFromString(PrivateFileIndex.serializer(), String(reader.stream().readBytes(), Charsets.UTF_8))
            }
        } else {
            PrivateFileIndex()
        }
        if (!cleaned) {
            // Contents left behind by an import that stopped half-way, or a delete cut short.
            val known = loaded.files.mapTo(HashSet()) { it.id }
            itemsDir.listFiles()?.filter { it.name !in known }?.forEach { it.delete() }
            thumbsDir.listFiles()?.filter { it.name !in known }?.forEach { it.delete() }
            cleaned = true
        }
        index = loaded
        publish(loaded)
        return loaded
    }

    /** The vault key; made the first time, but never over files made with an older key. */
    private fun requireKey(): ByteArray {
        vaultKey?.let { return it }
        val hasFiles = indexFile.exists() || itemsDir.list()?.isNotEmpty() == true
        val key = if (hasFiles && !File(root, "key").exists()) throw PrivateFilesKeyLost() else keyStore.loadOrCreate()
        vaultKey = key
        return key
    }

    private fun save(updated: PrivateFileIndex) {
        val key = requireKey()
        val tmp = File(root, "index.tmp")
        writeEncrypted(key, tmp) { it.write(json.encodeToString(PrivateFileIndex.serializer(), updated).toByteArray(Charsets.UTF_8)) }
        if (!tmp.renameTo(indexFile)) throw IOException("Couldn't save the list")
        index = updated
        publish(updated)
    }

    private fun publish(index: PrivateFileIndex) {
        _state.value = PrivateFilesState.Ready(index.files, index.files.sumOf { it.size })
    }

    private fun writeEncrypted(key: ByteArray, target: File, body: (java.io.OutputStream) -> Unit) {
        FileOutputStream(target).use { out ->
            val writer = VaultCipher.Writer(key, out.buffered(BUFFER), random, closeTarget = false)
            body(writer)
            writer.close()
            out.fd.sync()
        }
    }

    private fun newId(): String = ByteArray(16).also(random::nextBytes).joinToString("") { "%02x".format(it) }

    /** Ids are hex made here; anything else (a path) is refused. */
    private fun checkedId(id: String): String {
        require(id.length == 32 && id.all { it in '0'..'9' || it in 'a'..'f' }) { "Bad id" }
        return id
    }

    /** Bytes free for private files, counting cached data Android would clear for them. */
    private fun freeSpace(): Long = runCatching {
        val storage = context.getSystemService(StorageManager::class.java)
        storage.getAllocatableBytes(storage.getUuidForPath(root))
    }.getOrElse { root.usableSpace }

    private fun brokenMessage(error: Throwable): String = when (error) {
        is PrivateFilesKeyLost -> "The key for your private files is gone from this phone's key store (this can happen after a reset of the phone's security settings). The files can't be opened."
        else -> "Private files couldn't be opened (${error.javaClass.simpleName}). Try again."
    }

    private class CountingStream(input: InputStream, private val onCount: (Long) -> Unit) : FilterInputStream(input) {
        private var count = 0L
        private var reported = 0L

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = super.read(b, off, len)
            if (n > 0) {
                count += n
                if (count - reported >= REPORT_EVERY) {
                    reported = count
                    onCount(count)
                }
            }
            return n
        }
    }

    companion object {
        private const val BUFFER = 64 * 1024
        private const val THUMB_SIZE = 320
        private const val THUMB_QUALITY = 82
        private const val THUMB_CACHE_BYTES = 24 * 1024 * 1024
        private const val REPORT_EVERY = 512L * 1024

        private fun readFully(reader: VaultCipher.Reader, into: ByteArray) {
            var done = 0
            while (done < into.size) {
                val n = reader.read(done.toLong(), into, done, into.size - done)
                if (n <= 0) throw IOException("Short read")
                done += n
            }
        }

        private fun fitInside(decoder: ImageDecoder, width: Int, height: Int, maxSide: Int) {
            val longest = maxOf(width, height)
            if (longest > maxSide && longest > 0) {
                val scale = maxSide.toFloat() / longest
                decoder.setTargetSize((width * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1))
            }
        }

        private inline fun <T> MediaMetadataRetriever.useRetriever(block: (MediaMetadataRetriever) -> T): T = try {
            block(this)
        } finally {
            bestEffort { release() }
        }

        /** The first page of a PDF as a picture, white behind it. */
        internal fun pdfFirstPage(descriptor: ParcelFileDescriptor): Bitmap? =
            android.graphics.pdf.PdfRenderer(descriptor).use { renderer ->
                if (renderer.pageCount == 0) return null
                renderer.openPage(0).use { page ->
                    val scale = THUMB_SIZE.toFloat() / maxOf(page.width, page.height)
                    val bitmap = createBitmap((page.width * scale).toInt().coerceAtLeast(1), (page.height * scale).toInt().coerceAtLeast(1))
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    page.render(bitmap, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }
    }
}
