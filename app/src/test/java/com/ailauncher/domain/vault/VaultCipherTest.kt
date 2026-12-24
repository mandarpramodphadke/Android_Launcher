package com.ailauncher.domain.vault

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.SecureRandom
import kotlin.random.Random

class VaultCipherTest {

    private val seg = VaultCipher.SEGMENT_SIZE
    private val key = ByteArray(VaultCipher.KEY_SIZE) { (it * 7 + 3).toByte() }
    private val otherKey = ByteArray(VaultCipher.KEY_SIZE) { (it * 11 + 5).toByte() }

    /** An encrypted file kept in memory. */
    private class Bytes(private val data: ByteArray) : RandomSource {
        override val length: Long get() = data.size.toLong()
        override fun readFully(position: Long, buffer: ByteArray, offset: Int, length: Int) {
            if (position < 0 || position + length > data.size) throw IOException("Out of range")
            System.arraycopy(data, position.toInt(), buffer, offset, length)
        }
        override fun close() = Unit
    }

    private fun plain(size: Int) = Random(size).nextBytes(size)

    private fun encrypt(data: ByteArray, vaultKey: ByteArray = key): ByteArray {
        val out = ByteArrayOutputStream()
        val written = VaultCipher.encrypt(vaultKey, ByteArrayInputStream(data), out, SecureRandom())
        assertThat(written).isEqualTo(data.size.toLong())
        return out.toByteArray()
    }

    private fun decrypt(sealed: ByteArray, vaultKey: ByteArray = key): ByteArray {
        val out = ByteArrayOutputStream()
        VaultCipher.decrypt(vaultKey, Bytes(sealed), out)
        return out.toByteArray()
    }

    @Test
    fun roundTripsEverySizeAroundSegmentEdges() {
        for (size in listOf(0, 1, 100, seg - 1, seg, seg + 1, 2 * seg, 3 * seg + 5)) {
            val data = plain(size)
            val sealed = encrypt(data)
            assertThat(sealed.size.toLong()).isEqualTo(VaultCipher.cipherSize(size.toLong()))
            assertThat(VaultCipher.plainSize(sealed.size.toLong())).isEqualTo(size.toLong())
            assertThat(decrypt(sealed)).isEqualTo(data)
        }
    }

    @Test
    fun sizeFormulasAgree() {
        for (size in listOf(0L, 1L, seg - 1L, seg.toLong(), seg + 1L, 10L * seg, 10L * seg + 17, 5_000_000_000L)) {
            assertThat(VaultCipher.plainSize(VaultCipher.cipherSize(size))).isEqualTo(size)
        }
        assertThat(VaultCipher.cipherSize(0)).isEqualTo((VaultCipher.HEADER_SIZE + VaultCipher.TAG_SIZE).toLong())
        assertThrows(VaultFormatException::class.java) { VaultCipher.plainSize(VaultCipher.HEADER_SIZE.toLong()) }
    }

    @Test
    fun theSameFileEncryptsDifferentlyEachTime() {
        val data = plain(5000)
        assertThat(encrypt(data)).isNotEqualTo(encrypt(data))
    }

    @Test
    fun theWrittenFileDoesNotContainThePlainBytes() {
        val data = "a very private line of text, repeated ".repeat(50).toByteArray()
        val sealed = String(encrypt(data), Charsets.ISO_8859_1)
        assertThat(sealed).doesNotContain("private line")
    }

    @Test
    fun readsAnyRangeWithoutDecryptingEverything() {
        val data = plain(3 * seg + 123)
        val reader = VaultCipher.Reader(key, Bytes(encrypt(data)))
        assertThat(reader.size).isEqualTo(data.size.toLong())
        val random = Random(42)
        repeat(200) {
            val position = random.nextInt(data.size)
            val length = random.nextInt(1, 2 * seg)
            val buffer = ByteArray(length)
            val n = reader.read(position.toLong(), buffer, 0, length)
            val expected = minOf(length, data.size - position)
            assertThat(n).isEqualTo(expected)
            assertThat(buffer.copyOf(n)).isEqualTo(data.copyOfRange(position, position + n))
        }
        assertThat(reader.read(data.size.toLong(), ByteArray(10), 0, 10)).isEqualTo(-1)
        assertThrows(IOException::class.java) { reader.read(-1, ByteArray(1), 0, 1) }
    }

    @Test
    fun streamSkipsAndResets() {
        val data = plain(2 * seg + 9)
        val stream = VaultCipher.Reader(key, Bytes(encrypt(data))).stream(from = 10)
        assertThat(stream.read()).isEqualTo(data[10].toInt() and 0xFF)
        stream.mark(Int.MAX_VALUE)
        assertThat(stream.skip(seg.toLong())).isEqualTo(seg.toLong())
        assertThat(stream.read()).isEqualTo(data[11 + seg].toInt() and 0xFF)
        stream.reset()
        assertThat(stream.readBytes()).isEqualTo(data.copyOfRange(11, data.size))
    }

    @Test
    fun aChangedByteIsCaught() {
        val data = plain(2 * seg + 50)
        val sealed = encrypt(data)
        for (at in listOf(VaultCipher.HEADER_SIZE + 3, VaultCipher.HEADER_SIZE + seg + 20, sealed.size - 1, 6)) {
            val changed = sealed.copyOf().also { it[at] = (it[at].toInt() xor 0x40).toByte() }
            assertThrows(IOException::class.java) { decrypt(changed) }
        }
    }

    @Test
    fun aFileCutShortIsCaught() {
        val data = plain(3 * seg)
        val sealed = encrypt(data)
        // Cut at the end of a whole segment: what is left looks complete but isn't marked last.
        val wholeSegments = sealed.copyOf(VaultCipher.HEADER_SIZE + 2 * (seg + VaultCipher.TAG_SIZE))
        assertThrows(IOException::class.java) { decrypt(wholeSegments) }
        // Cut in the middle of a segment.
        assertThrows(IOException::class.java) { decrypt(sealed.copyOf(sealed.size - 100)) }
        // Too short to hold anything.
        assertThrows(IOException::class.java) { decrypt(sealed.copyOf(VaultCipher.HEADER_SIZE + 4)) }
    }

    @Test
    fun segmentsCannotBeSwapped() {
        val data = plain(3 * seg + 1)
        val sealed = encrypt(data)
        val start = VaultCipher.HEADER_SIZE
        val len = seg + VaultCipher.TAG_SIZE
        val swapped = sealed.copyOf()
        System.arraycopy(sealed, start, swapped, start + len, len)
        System.arraycopy(sealed, start + len, swapped, start, len)
        assertThrows(IOException::class.java) { decrypt(swapped) }
    }

    @Test
    fun theWrongKeyCannotRead() {
        val sealed = encrypt(plain(1000))
        assertThrows(IOException::class.java) { decrypt(sealed, otherKey) }
    }

    @Test
    fun otherFilesAreRefused() {
        val notOurs = ByteArray(200) { 1 }
        assertThrows(VaultFormatException::class.java) { VaultCipher.Reader(key, Bytes(notOurs)) }
        val newerVersion = encrypt(plain(10)).also { it[4] = 9 }
        assertThrows(VaultFormatException::class.java) { VaultCipher.Reader(key, Bytes(newerVersion)) }
    }

    @Test
    fun aWriterThatIsNotClosedLeavesNoReadableFile() {
        val out = ByteArrayOutputStream()
        val writer = VaultCipher.Writer(key, out, SecureRandom(), closeTarget = false)
        writer.write(plain(seg + 10))
        writer.flush()
        // A crash before close: only the full first segment was sealed, not marked last.
        assertThrows(IOException::class.java) { decrypt(out.toByteArray()) }
    }

    @Test
    fun writesInSmallPiecesMatchOneBigWrite() {
        val data = plain(2 * seg + 333)
        val out = ByteArrayOutputStream()
        VaultCipher.Writer(key, out, SecureRandom()).use { writer ->
            var at = 0
            val random = Random(7)
            while (at < data.size) {
                val n = minOf(random.nextInt(1, 5000), data.size - at)
                if (n == 1) writer.write(data[at].toInt()) else writer.write(data, at, n)
                at += n
            }
            assertThat(writer.plainBytes).isEqualTo(data.size.toLong())
        }
        assertThat(decrypt(out.toByteArray())).isEqualTo(data)
    }

    @Test
    fun theFileKeyFollowsHkdf() {
        // RFC 5869 is HMAC based; the same input gives the same key, another salt another key.
        val salt = ByteArray(16) { it.toByte() }
        val a = VaultCipher.fileKey(key, salt)
        assertThat(a).hasLength(32)
        assertThat(VaultCipher.fileKey(key, salt)).isEqualTo(a)
        assertThat(VaultCipher.fileKey(key, ByteArray(16))).isNotEqualTo(a)
        assertThat(VaultCipher.fileKey(otherKey, salt)).isNotEqualTo(a)
        assertThrows(IllegalArgumentException::class.java) { VaultCipher.fileKey(ByteArray(16), salt) }
    }

    @Test
    fun readsFromARealFile() {
        val data = plain(seg + 77)
        val file = File.createTempFile("vault", ".bin")
        try {
            file.writeBytes(encrypt(data))
            FileRandomSource(file).use { source ->
                val reader = VaultCipher.Reader(key, source)
                assertThat(reader.stream().readBytes()).isEqualTo(data)
            }
        } finally {
            file.delete()
        }
    }
}
