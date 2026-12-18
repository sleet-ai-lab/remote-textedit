package ai.lab.remotetextedit.data.ssh

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

/**
 * The editor must not change the bytes of a file it does not touch.
 */
class TextCodecTest {

    @Test
    fun `plain text comes back as it went in`() {
        val text = "hello\nthere\n"
        val bytes = text.toByteArray(StandardCharsets.UTF_8)

        val decoded = TextCodec.decode(bytes)

        assertEquals(text, decoded.text)
        assertEquals(StandardCharsets.UTF_8, decoded.charset)
        assertEquals(text, String(TextCodec.encode(decoded.text, decoded.charset, false), StandardCharsets.UTF_8))
    }

    @Test
    fun `text that is not utf-8 is read as latin-1 and stays whole`() {
        val bytes = byteArrayOf(0x63, 0x61, 0x66, 0xE9.toByte())

        val decoded = TextCodec.decode(bytes)

        assertEquals(StandardCharsets.ISO_8859_1, decoded.charset)
        assertEquals("café", decoded.text)
        assertTrue(
            "the bytes should come back the same",
            TextCodec.encode(decoded.text, decoded.charset, false).contentEquals(bytes),
        )
    }

    @Test
    fun `a byte order mark is noticed and kept`() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "hi".toByteArray()

        val decoded = TextCodec.decode(bytes)

        assertEquals("hi", decoded.text)
        assertTrue("the mark should be noticed", decoded.hadByteOrderMark)
        assertTrue(
            "the mark should be put back",
            TextCodec.encode(decoded.text, decoded.charset, decoded.hadByteOrderMark).contentEquals(bytes),
        )
    }

    @Test
    fun `an empty file is an empty file`() {
        val decoded = TextCodec.decode(ByteArray(0))

        assertEquals("", decoded.text)
        assertEquals(StandardCharsets.UTF_8, decoded.charset)
    }

    @Test
    fun `lines that end with a newline are kept as they are`() {
        val text = "one\r\ntwo\r\n"

        val decoded = TextCodec.decode(text.toByteArray(StandardCharsets.UTF_8))

        assertEquals(text, decoded.text)
    }
}
