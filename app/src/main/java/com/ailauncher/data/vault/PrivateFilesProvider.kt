package com.ailauncher.data.vault

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.io.FileNotFoundException

/**
 * PRIVATE_FILES: how another app opens a private file the user chose ("Open with", "Share").
 * Not exported: an app can only read a link AI Launcher handed it with a read grant. Each link
 * carries a random token made for that one file; the file is decrypted as the app reads it, and
 * no plain copy is written anywhere. Links stop working once Private Space locks.
 *
 * `content://<package>.privatefiles/<token>/<name>`
 */
class PrivateFilesProvider : ContentProvider() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Access {
        fun privateFiles(): PrivateFilesRepository
    }

    private val repository: PrivateFilesRepository by lazy {
        EntryPointAccessors.fromApplication(requireNotNull(context).applicationContext, Access::class.java).privateFiles()
    }

    override fun onCreate(): Boolean = true

    private fun file(uri: Uri) = uri.pathSegments.firstOrNull()?.let(repository::granted)

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val file = file(uri)
        val columns = projection?.filter { it == OpenableColumns.DISPLAY_NAME || it == OpenableColumns.SIZE }?.toTypedArray()
            ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        return MatrixCursor(columns, 1).apply {
            if (file != null) addRow(columns.map { if (it == OpenableColumns.SIZE) file.size else file.name })
        }
    }

    override fun getType(uri: Uri): String? = file(uri)?.mimeType

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException("Read only")
        val file = file(uri) ?: throw FileNotFoundException("This link has expired")
        return runCatching { repository.openDescriptor(file.id) }.getOrElse { throw FileNotFoundException("Can't open") }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        fun authority(context: Context) = "${context.packageName}.privatefiles"
    }
}
