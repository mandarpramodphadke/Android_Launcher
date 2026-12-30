package com.ailauncher.domain.ai

import com.ailauncher.domain.model.GgufDetails
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream

/** The file isn't a GGUF model, or its header is damaged. */
class GgufException(message: String) : IOException(message)

/**
 * CUSTOM_MODELS (1.37): reads what a GGUF file says about itself (architecture, name, file type,
 * trained context, chat template) and counts its weights, from the header alone: the metadata
 * and the tensor list come before the weights, so this reads a few megabytes of a file of
 * gigabytes and never loads the model.
 *
 * Format (GGUF v2 and v3, little-endian): "GGUF", u32 version, u64 tensor count, u64 key count;
 * each key is a string (u64 length + UTF-8), a u32 value type and the value; each tensor is a
 * name, a u32 dimension count, u64 dimensions, a u32 type and a u64 offset.
 */
object GgufReader {
    /** A header larger than this is treated as damaged (real ones are under 20 MB). */
    const val MAX_HEADER_BYTES = 128L * 1024 * 1024

    private const val MAX_STRING_BYTES = 16L * 1024 * 1024
    private const val MAX_COUNT = 10_000_000L
    private const val MAX_DIMENSIONS = 8L
    private const val MAX_NESTING = 8

    private const val TYPE_STRING = 8L
    private const val TYPE_ARRAY = 9L

    private const val KEY_ARCHITECTURE = "general.architecture"
    private const val KEY_NAME = "general.name"
    private const val KEY_SIZE_LABEL = "general.size_label"
    private const val KEY_TYPE = "general.type"
    private const val KEY_FILE_TYPE = "general.file_type"
    private const val KEY_TEMPLATE = "tokenizer.chat_template"
    private const val CONTEXT_SUFFIX = ".context_length"

    private val STRING_KEYS = setOf(KEY_ARCHITECTURE, KEY_NAME, KEY_SIZE_LABEL, KEY_TYPE, KEY_TEMPLATE)

    /** Bytes of each fixed-size value type: u8, i8, u16, i16, u32, i32, f32, bool, -, -, u64, i64, f64. */
    private val SIZES = mapOf(0L to 1L, 1L to 1L, 2L to 2L, 3L to 2L, 4L to 4L, 5L to 4L, 6L to 4L, 7L to 1L, 10L to 8L, 11L to 8L, 12L to 8L)

    /** Integer value types (read as numbers; floats are skipped). */
    private val INTEGERS = setOf(0L, 1L, 2L, 3L, 4L, 5L, 7L, 10L, 11L)

    /** @throws GgufException if [input] isn't a GGUF file or its header is cut short or damaged. */
    fun read(input: InputStream): GgufDetails {
        val reader = Reader(input)
        val magic = reader.bytes(4)
        if (!(magic[0] == 'G'.code.toByte() && magic[1] == 'G'.code.toByte() && magic[2] == 'U'.code.toByte() && magic[3] == 'F'.code.toByte())) {
            throw GgufException("The selected file is not a GGUF model.")
        }
        val version = reader.u32()
        if (version !in 2L..3L) throw GgufException("This GGUF file is version $version; only versions 2 and 3 can be read.")
        val tensorCount = reader.count()
        val keyCount = reader.count()

        val strings = HashMap<String, String>()
        val numbers = HashMap<String, Long>()
        repeat(keyCount.toInt()) {
            val key = reader.string()
            val type = reader.u32()
            when {
                type == TYPE_STRING && key in STRING_KEYS -> strings[key] = reader.string()
                type in INTEGERS && (key == KEY_FILE_TYPE || key.endsWith(CONTEXT_SUFFIX)) -> numbers[key] = reader.integer(type)
                else -> reader.skipValue(type)
            }
        }

        var parameters = 0L
        repeat(tensorCount.toInt()) {
            reader.skipString()
            val dimensions = reader.u32()
            if (dimensions > MAX_DIMENSIONS) throw damaged()
            var weights = 1L
            repeat(dimensions.toInt()) {
                weights = try {
                    Math.multiplyExact(weights, reader.u64())
                } catch (_: ArithmeticException) {
                    throw damaged()
                }
            }
            reader.u32() // tensor type
            reader.u64() // offset in the data section
            parameters = try {
                Math.addExact(parameters, weights)
            } catch (_: ArithmeticException) {
                throw damaged()
            }
        }

        val architecture = strings[KEY_ARCHITECTURE].orEmpty()
        return GgufDetails(
            architecture = architecture,
            name = strings[KEY_NAME]?.takeIf { it.isNotBlank() },
            sizeLabel = strings[KEY_SIZE_LABEL]?.takeIf { it.isNotBlank() },
            type = strings[KEY_TYPE]?.takeIf { it.isNotBlank() },
            parameters = parameters,
            fileType = numbers[KEY_FILE_TYPE]?.toInt(),
            contextLength = numbers["$architecture$CONTEXT_SUFFIX"],
            chatTemplate = strings[KEY_TEMPLATE]?.takeIf { it.isNotBlank() },
            version = version.toInt(),
        )
    }

    private fun damaged() = GgufException("The model file's header is damaged.")

    private class Reader(input: InputStream) {
        private val input = input as? BufferedInputStream ?: BufferedInputStream(input, 1 shl 16)
        private var position = 0L
        private val scratch = ByteArray(8)

        fun bytes(n: Int): ByteArray = ByteArray(n).also { fill(it, n) }

        private fun fill(buffer: ByteArray, n: Int) {
            advance(n.toLong())
            var offset = 0
            while (offset < n) {
                val read = input.read(buffer, offset, n - offset)
                if (read < 0) throw GgufException("The model file is incomplete.")
                offset += read
            }
        }

        private fun advance(n: Long) {
            position += n
            if (position > MAX_HEADER_BYTES) throw GgufException("The model file's header is too large to read.")
        }

        fun u32(): Long {
            fill(scratch, 4)
            return (scratch[0].toLong() and 0xFF) or ((scratch[1].toLong() and 0xFF) shl 8) or
                ((scratch[2].toLong() and 0xFF) shl 16) or ((scratch[3].toLong() and 0xFF) shl 24)
        }

        /** A u64 below 2^63 (anything larger is damage, not a real size). */
        fun u64(): Long {
            fill(scratch, 8)
            var value = 0L
            for (i in 7 downTo 0) value = (value shl 8) or (scratch[i].toLong() and 0xFF)
            if (value < 0) throw damaged()
            return value
        }

        fun count(): Long = u64().also { if (it > MAX_COUNT) throw damaged() }

        fun integer(type: Long): Long = when (type) {
            0L, 7L -> bytes(1)[0].toLong() and 0xFF
            1L -> bytes(1)[0].toLong()
            2L -> bytes(2).let { (it[0].toLong() and 0xFF) or ((it[1].toLong() and 0xFF) shl 8) }
            3L -> bytes(2).let { ((it[0].toInt() and 0xFF) or (it[1].toInt() shl 8)).toShort().toLong() }
            4L -> u32()
            5L -> u32().toInt().toLong()
            10L -> u64()
            11L -> {
                fill(scratch, 8)
                var value = 0L
                for (i in 7 downTo 0) value = (value shl 8) or (scratch[i].toLong() and 0xFF)
                value
            }
            else -> throw damaged()
        }

        fun string(): String {
            val length = u64()
            if (length > MAX_STRING_BYTES) throw damaged()
            return String(bytes(length.toInt()), Charsets.UTF_8)
        }

        fun skipString() {
            val length = u64()
            if (length > MAX_STRING_BYTES) throw damaged()
            skip(length)
        }

        /** Skips a value; arrays may hold arrays, at most [MAX_NESTING] deep. */
        fun skipValue(type: Long, depth: Int = 0) {
            when (type) {
                TYPE_STRING -> skipString()
                TYPE_ARRAY -> {
                    if (depth >= MAX_NESTING) throw damaged()
                    val elementType = u32()
                    val count = count()
                    when (elementType) {
                        TYPE_STRING -> repeat(count.toInt()) { skipString() }
                        TYPE_ARRAY -> repeat(count.toInt()) { skipValue(TYPE_ARRAY, depth + 1) }
                        else -> skip(count * (SIZES[elementType] ?: throw damaged()))
                    }
                }
                else -> skip(SIZES[type] ?: throw damaged())
            }
        }

        fun skip(n: Long) {
            advance(n)
            var left = n
            while (left > 0) {
                val skipped = input.skip(left)
                if (skipped > 0) {
                    left -= skipped
                } else {
                    if (input.read() < 0) throw GgufException("The model file is incomplete.")
                    left--
                }
            }
        }
    }
}
