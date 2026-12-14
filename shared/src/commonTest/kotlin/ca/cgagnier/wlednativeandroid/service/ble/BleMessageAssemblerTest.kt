package ca.cgagnier.wlednativeandroid.service.ble

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class BleMessageAssemblerTest {

    private val assembler = BleMessageAssembler()

    private fun first(status: Int, length: Int, body: String, last: Boolean = false, meta: Boolean = false): ByteArray {
        val lastFlag = if (last) BleProtocol.FLAG_LAST else 0
        val metaFlag = if (meta) BleProtocol.FLAG_META else 0
        val flags = BleProtocol.FLAG_FIRST or lastFlag or metaFlag
        val header = byteArrayOf(
            flags.toByte(),
            status.toByte(),
            (status shr 8).toByte(),
            length.toByte(),
            (length shr 8).toByte(),
            (length shr 16).toByte(),
            (length shr 24).toByte(),
        )
        return header + body.encodeToByteArray()
    }

    private fun next(body: String, last: Boolean = false): ByteArray =
        byteArrayOf((if (last) BleProtocol.FLAG_LAST else 0).toByte()) + body.encodeToByteArray()

    private fun ChunkResult.message(): BleMessage = assertIs<ChunkResult.Complete>(this).message

    /** A whole message in one chunk, with the header lines flag. */
    private fun withHeaderLines(status: Int, body: String): ChunkResult =
        assembler.accept(first(status, body.encodeToByteArray().size, body, last = true, meta = true))

    private val page = "ETag: 1796845043-00-0000\nContent-Type: text/html\nContent-Encoding: gzip\n\n<html>"

    @Test
    fun `single chunk message completes with status and body`() {
        val message = assembler.accept(first(200, 11, """{"on":true}""", last = true)).message()

        assertEquals(200, message.status)
        assertEquals("""{"on":true}""", message.bodyText())
    }

    @Test
    fun `first chunk of a longer message is incomplete`() {
        assertEquals(ChunkResult.Incomplete, assembler.accept(first(200, 10, "01234")))
    }

    @Test
    fun `chunks are joined in order`() {
        assembler.accept(first(200, 10, "0123"))
        assembler.accept(next("456"))

        assertEquals("0123456789", assembler.accept(next("789", last = true)).message().bodyText())
    }

    @Test
    fun `status is read little-endian`() {
        assertEquals(503, assembler.accept(first(503, 0, "", last = true)).message().status)
    }

    @Test
    fun `error with empty body completes`() {
        assertEquals(0, assembler.accept(first(404, 0, "", last = true)).message().body.size)
    }

    @Test
    fun `continuation without a message in progress is ignored`() {
        assertEquals(ChunkResult.Ignored(IgnoreReason.OUTSIDE_MESSAGE), assembler.accept(next("lse}", last = true)))
    }

    @Test
    fun `new first chunk replaces an unfinished message`() {
        assembler.accept(first(200, 10, "stale"))
        assembler.accept(first(200, 4, "fr"))

        assertEquals("fres", assembler.accept(next("es", last = true)).message().bodyText())
    }

    @Test
    fun `last chunk short of the declared length is rejected`() {
        assembler.accept(first(200, 10, "0123"))

        assertEquals(ChunkResult.Ignored(IgnoreReason.LENGTH_MISMATCH), assembler.accept(next("45", last = true)))
    }

    @Test
    fun `chunk past the declared length is rejected`() {
        assembler.accept(first(200, 4, "01"))

        assertEquals(ChunkResult.Ignored(IgnoreReason.LENGTH_MISMATCH), assembler.accept(next("2345")))
    }

    @Test
    fun `rejected message leaves nothing in progress`() {
        assembler.accept(first(200, 4, "01"))
        assembler.accept(next("2345"))

        assertEquals(ChunkResult.Ignored(IgnoreReason.OUTSIDE_MESSAGE), assembler.accept(next("6", last = true)))
    }

    @Test
    fun `first chunk shorter than the header is rejected`() {
        val chunk = byteArrayOf(BleProtocol.FLAG_FIRST.toByte(), 200.toByte(), 0)

        assertEquals(ChunkResult.Ignored(IgnoreReason.SHORT_HEADER), assembler.accept(chunk))
    }

    @Test
    fun `declared length above the maximum is rejected`() {
        val result = assembler.accept(first(200, BleProtocol.MAX_MESSAGE_LENGTH + 1, "x"))

        assertEquals(ChunkResult.Ignored(IgnoreReason.TOO_LONG), result)
    }

    @Test
    fun `empty notification is ignored`() {
        assertEquals(ChunkResult.Ignored(IgnoreReason.EMPTY), assembler.accept(ByteArray(0)))
    }

    @Test
    fun `header lines become headers with lower-case names`() {
        assertEquals(
            mapOf("etag" to "1796845043-00-0000", "content-type" to "text/html", "content-encoding" to "gzip"),
            withHeaderLines(200, page).message().headers,
        )
    }

    @Test
    fun `header lines are not part of the body`() {
        assertEquals("<html>", withHeaderLines(200, page).message().bodyText())
    }

    @Test
    fun `not modified answer has headers and an empty body`() {
        assertEquals(0, withHeaderLines(304, "ETag: 1796845043-00-0000\n\n").message().body.size)
    }

    @Test
    fun `without the header lines flag the body is kept whole`() {
        assertEquals(page, assembler.accept(first(200, page.length, page, last = true)).message().bodyText())
    }

    @Test
    fun `header lines without the ending empty line are rejected`() {
        assertEquals(ChunkResult.Ignored(IgnoreReason.BAD_HEADER_LINES), withHeaderLines(200, "ETag: 1\n"))
    }

    @Test
    fun `header lines flag does not carry over to the next message`() {
        withHeaderLines(200, page)

        assertEquals(page, assembler.accept(first(200, page.length, page, last = true)).message().bodyText())
    }
}
