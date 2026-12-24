package com.ailauncher.domain.vault

import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.min

/** A Private Space file that isn't in the expected format, was changed, or was cut short. */
class VaultFormatException(message: String, cause: Throwable? = null) : IOException(message, cause)

/** Bytes that can be read at any position: the encrypted file on disk. */
interface RandomSource : Closeable {
    val length: Long
    fun readFully(position: Long, buffer: ByteArray, offset: Int, length: Int)
}

/** [RandomSource] over a file. Thread-safe: readers on other threads (media playback) share it. */
class FileRandomSource(file: File) : RandomSource {
    private val raf = RandomAccessFile(file, "r")
    override val length: Long = raf.length()

    @Synchronized
    override fun readFully(position: Long, buffer: ByteArray, offset: Int, length: Int) {
        raf.seek(position)
        raf.readFully(buffer, offset, length)
    }

    override fun close() = raf.close()
}

/**
 * The encrypted format of Private Space files ("ALPF", version 1).
 *
 * The plain bytes are split into 64 KiB segments and each one is sealed with AES-256-GCM, so a
 * file can be read from any position (seeking in a video, a page of a PDF) without decrypting it
 * all. Every file has its own key, derived with HKDF-SHA256 from the vault key and a random salt
 * in the header, so nonces can't repeat across files. A segment's nonce is the header's prefix,
 * the segment's number and a last-segment flag, and the header is authenticated with every
 * segment: segments can't be changed, swapped, dropped or cut off without the check failing.
 *
 * ```
 * header    = "ALPF" | version (1 byte) | salt (16) | nonce prefix (7)        28 bytes
 * segment i = AES-GCM(file key, prefix | i (4, big-endian) | last (1), header as AAD)
 * ```
 * Every segment holds [SEGMENT_SIZE] plain bytes except the last, which holds 0 to
 * [SEGMENT_SIZE]; an empty file is one empty last segment.
 */
object VaultCipher {
    const val SEGMENT_SIZE = 64 * 1024
    const val TAG_SIZE = 16
    const val HEADER_SIZE = 28
    const val KEY_SIZE = 32
    private const val SALT_SIZE = 16
    private const val PREFIX_SIZE = 7
    private const val VERSION: Byte = 1
    private val MAGIC = byteArrayOf('A'.code.toByte(), 'L'.code.toByte(), 'P'.code.toByte(), 'F'.code.toByte())
    private val INFO = "AI Launcher private file v1".toByteArray()
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    /** Encrypts [input] into [output] (both are left open). Returns the number of plain bytes. */
    fun encrypt(vaultKey: ByteArray, input: InputStream, output: OutputStream, random: SecureRandom = SecureRandom()): Long {
        val writer = Writer(vaultKey, output, random, closeTarget = false)
        input.copyTo(writer, SEGMENT_SIZE)
        writer.close()
        return writer.plainBytes
    }

    /** Decrypts everything in [source] into [output]. */
    fun decrypt(vaultKey: ByteArray, source: RandomSource, output: OutputStream) {
        Reader(vaultKey, source).stream().copyTo(output, SEGMENT_SIZE)
    }

    /** The plain size of an encrypted file of [cipherSize] bytes. */
    fun plainSize(cipherSize: Long): Long {
        val body = cipherSize - HEADER_SIZE
        if (body < TAG_SIZE) throw VaultFormatException("Too short")
        val full = (SEGMENT_SIZE + TAG_SIZE).toLong()
        val count = (body + full - 1) / full
        val last = body - (count - 1) * full
        if (last < TAG_SIZE) throw VaultFormatException("Cut short")
        return (count - 1) * SEGMENT_SIZE + (last - TAG_SIZE)
    }

    /** The encrypted size of [plainSize] plain bytes. */
    fun cipherSize(plainSize: Long): Long {
        val count = maxOf(1L, (plainSize + SEGMENT_SIZE - 1) / SEGMENT_SIZE)
        return HEADER_SIZE + plainSize + count * TAG_SIZE
    }

    private fun segmentCount(cipherSize: Long): Long {
        val full = (SEGMENT_SIZE + TAG_SIZE).toLong()
        return (cipherSize - HEADER_SIZE + full - 1) / full
    }

    /** HKDF-SHA256 (RFC 5869) with one block of output: the file key. */
    internal fun fileKey(vaultKey: ByteArray, salt: ByteArray): ByteArray {
        require(vaultKey.size == KEY_SIZE) { "The vault key must be $KEY_SIZE bytes" }
        val extract = Mac.getInstance("HmacSHA256")
        extract.init(SecretKeySpec(salt, "HmacSHA256"))
        val prk = extract.doFinal(vaultKey)
        val expand = Mac.getInstance("HmacSHA256")
        expand.init(SecretKeySpec(prk, "HmacSHA256"))
        expand.update(INFO)
        expand.update(1)
        return expand.doFinal()
    }

    private fun nonce(header: ByteArray, index: Long, last: Boolean): ByteArray {
        if (index >= 0xFFFF_FFFFL) throw IOException("File too large")
        val nonce = ByteArray(12)
        System.arraycopy(header, MAGIC.size + 1 + SALT_SIZE, nonce, 0, PREFIX_SIZE)
        nonce[7] = (index ushr 24).toByte()
        nonce[8] = (index ushr 16).toByte()
        nonce[9] = (index ushr 8).toByte()
        nonce[10] = index.toByte()
        nonce[11] = if (last) 1 else 0
        return nonce
    }

    /**
     * Encrypts what is written to it into [target]. [close] seals the last segment; a writer
     * that isn't closed leaves a file that can't be read, never a shorter one.
     */
    class Writer(
        vaultKey: ByteArray,
        private val target: OutputStream,
        random: SecureRandom = SecureRandom(),
        private val closeTarget: Boolean = true,
    ) : OutputStream() {
        private val header = ByteArray(HEADER_SIZE)
        private val key: SecretKeySpec
        private val cipher = Cipher.getInstance(TRANSFORMATION)
        private val buffer = ByteArray(SEGMENT_SIZE)
        private var filled = 0
        private var index = 0L
        private var closed = false

        /** Plain bytes written so far. */
        var plainBytes = 0L
            private set

        init {
            MAGIC.copyInto(header)
            header[MAGIC.size] = VERSION
            val salt = ByteArray(SALT_SIZE).also(random::nextBytes)
            salt.copyInto(header, MAGIC.size + 1)
            val prefix = ByteArray(PREFIX_SIZE).also(random::nextBytes)
            prefix.copyInto(header, MAGIC.size + 1 + SALT_SIZE)
            key = SecretKeySpec(fileKey(vaultKey, salt), "AES")
            target.write(header)
        }

        override fun write(b: Int) {
            write(byteArrayOf(b.toByte()), 0, 1)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            check(!closed) { "Closed" }
            var offset = off
            var remaining = len
            while (remaining > 0) {
                // A full segment is sealed only once more bytes follow: the last one is flagged.
                if (filled == SEGMENT_SIZE) seal(last = false)
                val n = min(remaining, SEGMENT_SIZE - filled)
                System.arraycopy(b, offset, buffer, filled, n)
                filled += n
                offset += n
                remaining -= n
                plainBytes += n
            }
        }

        private fun seal(last: Boolean) {
            try {
                cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_SIZE * 8, nonce(header, index, last)))
                cipher.updateAAD(header)
                target.write(cipher.doFinal(buffer, 0, filled))
            } catch (e: GeneralSecurityException) {
                throw IOException("Encryption failed", e)
            }
            index++
            filled = 0
        }

        override fun flush() = target.flush()

        override fun close() {
            if (closed) return
            seal(last = true)
            closed = true
            buffer.fill(0)
            if (closeTarget) target.close() else target.flush()
        }
    }

    /** Random-access reader. Thread-safe; keeps the last segment it decrypted. */
    class Reader(vaultKey: ByteArray, private val source: RandomSource) : Closeable {
        private val header = ByteArray(HEADER_SIZE)
        private val key: SecretKeySpec
        private val cipher = Cipher.getInstance(TRANSFORMATION)
        private val segments: Long
        private val sealed = ByteArray(SEGMENT_SIZE + TAG_SIZE)
        private var cachedIndex = -1L
        private var cached = ByteArray(0)

        /** The plain size. */
        val size: Long

        init {
            if (source.length < HEADER_SIZE + TAG_SIZE) throw VaultFormatException("Too short")
            source.readFully(0, header, 0, HEADER_SIZE)
            for (i in MAGIC.indices) if (header[i] != MAGIC[i]) throw VaultFormatException("Not a private file")
            if (header[MAGIC.size] != VERSION) throw VaultFormatException("Unknown version ${header[MAGIC.size]}")
            size = plainSize(source.length)
            segments = segmentCount(source.length)
            key = SecretKeySpec(fileKey(vaultKey, header.copyOfRange(MAGIC.size + 1, MAGIC.size + 1 + SALT_SIZE)), "AES")
        }

        /** Reads up to [length] plain bytes at [position]; -1 at the end. */
        @Synchronized
        fun read(position: Long, buffer: ByteArray, offset: Int, length: Int): Int {
            if (position < 0) throw IOException("Negative position")
            if (position >= size) return -1
            var done = 0
            var at = position
            while (done < length && at < size) {
                val segment = segment(at / SEGMENT_SIZE)
                val within = (at % SEGMENT_SIZE).toInt()
                val n = min(length - done, segment.size - within)
                if (n <= 0) break
                System.arraycopy(segment, within, buffer, offset + done, n)
                done += n
                at += n
            }
            return done
        }

        private fun segment(index: Long): ByteArray {
            if (index == cachedIndex) return cached
            val last = index == segments - 1
            val start = HEADER_SIZE + index * (SEGMENT_SIZE + TAG_SIZE)
            val sealedLength = if (last) (source.length - start).toInt() else SEGMENT_SIZE + TAG_SIZE
            source.readFully(start, sealed, 0, sealedLength)
            cached = try {
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_SIZE * 8, nonce(header, index, last)))
                cipher.updateAAD(header)
                cipher.doFinal(sealed, 0, sealedLength)
            } catch (e: GeneralSecurityException) {
                cachedIndex = -1
                throw VaultFormatException("This file is damaged or was changed", e)
            }
            cachedIndex = index
            return cached
        }

        /** The plain bytes from [from] as a stream (each stream keeps its own position). */
        fun stream(from: Long = 0): InputStream = object : InputStream() {
            private var position = from
            private var mark = from

            override fun read(): Int {
                val one = ByteArray(1)
                return if (read(one, 0, 1) == 1) one[0].toInt() and 0xFF else -1
            }

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (len == 0) return 0
                val n = this@Reader.read(position, b, off, len)
                if (n > 0) position += n
                return n
            }

            override fun skip(n: Long): Long {
                val skipped = n.coerceIn(0, size - position)
                position += skipped
                return skipped
            }

            override fun available(): Int = (size - position).coerceIn(0, Int.MAX_VALUE.toLong()).toInt()

            override fun markSupported() = true

            override fun mark(readlimit: Int) {
                mark = position
            }

            override fun reset() {
                position = mark
            }
        }

        override fun close() {
            synchronized(this) {
                cached.fill(0)
                cachedIndex = -1
            }
            source.close()
        }
    }
}
