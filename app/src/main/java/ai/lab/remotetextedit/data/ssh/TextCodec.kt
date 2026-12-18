package ai.lab.remotetextedit.data.ssh

import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/**
 * Reads and writes the bytes of a text file without quietly changing them.
 *
 * The encoding of a file that is opened is worked out from its content, and
 * the same encoding is used when the file is written back, so a file that is
 * not utf-8 does not turn into mojibake after a save.
 */
object TextCodec {

    /** A file that has been read, and how it was read. */
    data class Decoded(
        val text: String,
        val charset: Charset,
        val hadByteOrderMark: Boolean,
    )

    private val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
    private val utf16LeBom = byteArrayOf(0xFF.toByte(), 0xFE.toByte())
    private val utf16BeBom = byteArrayOf(0xFE.toByte(), 0xFF.toByte())

    /** Works out the encoding of [bytes] and turns them into text. */
    fun decode(bytes: ByteArray): Decoded {
        if (bytes.size >= 3 && bytes.copyOfRange(0, 3).contentEquals(utf8Bom)) {
            return Decoded(
                text = String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8),
                charset = StandardCharsets.UTF_8,
                hadByteOrderMark = true,
            )
        }
        if (bytes.size >= 2 && bytes.copyOfRange(0, 2).contentEquals(utf16LeBom)) {
            return Decoded(
                text = String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE),
                charset = StandardCharsets.UTF_16LE,
                hadByteOrderMark = true,
            )
        }
        if (bytes.size >= 2 && bytes.copyOfRange(0, 2).contentEquals(utf16BeBom)) {
            return Decoded(
                text = String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE),
                charset = StandardCharsets.UTF_16BE,
                hadByteOrderMark = true,
            )
        }

        val utf8 = decodeStrict(bytes, StandardCharsets.UTF_8)
        if (utf8 != null) return Decoded(utf8, StandardCharsets.UTF_8, hadByteOrderMark = false)

        // not utf-8, so the file is read as latin-1, which never fails and
        // never loses a byte.
        return Decoded(
            text = String(bytes, StandardCharsets.ISO_8859_1),
            charset = StandardCharsets.ISO_8859_1,
            hadByteOrderMark = false,
        )
    }

    /** Turns text back into bytes in the encoding it was read in. */
    fun encode(text: String, charset: Charset, byteOrderMark: Boolean): ByteArray {
        val body = text.toByteArray(charset)
        if (!byteOrderMark) return body
        val mark = when (charset) {
            StandardCharsets.UTF_16LE -> utf16LeBom
            StandardCharsets.UTF_16BE -> utf16BeBom
            else -> utf8Bom
        }
        return mark + body
    }

    /** The name of an encoding, for the status line of the editor. */
    fun charsetName(charset: Charset): String = charset.name()

    private fun decodeStrict(bytes: ByteArray, charset: Charset): String? = try {
        val decoder = charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        decoder.decode(java.nio.ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        null
    }
}

/**
 * The bytes of a file that has been read, held in memory.
 */
class ByteStream : Closeable {
    private val buffer = ByteArrayOutputStream()

    fun write(chunk: ByteArray, length: Int) = buffer.write(chunk, 0, length)

    fun toByteArray(): ByteArray = buffer.toByteArray()

    override fun close() = buffer.close()
}
