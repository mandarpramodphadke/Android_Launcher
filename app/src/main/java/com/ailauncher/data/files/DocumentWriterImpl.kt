package com.ailauncher.data.files

import android.content.Context
import androidx.core.net.toUri
import com.ailauncher.domain.repository.DocumentWriter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Writes to a file the user created with Android's file picker ("wt": replaces what was there). */
@Singleton
class DocumentWriterImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : DocumentWriter {
    override suspend fun writeText(uri: String, text: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri.toUri(), "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null
        }.getOrDefault(false)
    }
}
