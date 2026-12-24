package com.ailauncher.data.vault

import android.media.MediaDataSource
import com.ailauncher.domain.vault.VaultCipher

/** Feeds a private video or song to MediaPlayer, decrypting only the parts it reads (seeking works). */
class PrivateMediaSource(private val reader: VaultCipher.Reader) : MediaDataSource() {
    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (size == 0) return 0
        return reader.read(position, buffer, offset, size)
    }

    override fun getSize(): Long = reader.size

    override fun close() = reader.close()
}
