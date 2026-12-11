package ca.cgagnier.wlednativeandroid.ui.components

import ca.cgagnier.wlednativeandroid.service.ble.BleMessage
import ca.cgagnier.wlednativeandroid.service.ble.BleProtocol
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class BlePageLoaderTest {

    private val sent = mutableListOf<String>()

    private fun loader(answer: BleMessage?) = BlePageLoader { line ->
        sent += line
        answer
    }

    private fun json(text: String) = BleMessage(BleProtocol.STATUS_OK, text.encodeToByteArray())

    private fun gzip(text: String): ByteArray = ByteArrayOutputStream().also { out ->
        GZIPOutputStream(out).use { it.write(text.encodeToByteArray()) }
    }.toByteArray()

    private val page = BleMessage(
        BleProtocol.STATUS_OK,
        gzip("<html></html>"),
        mapOf("etag" to "1796845043-00-0000", "content-type" to "text/html", "content-encoding" to "gzip"),
    )

    @Test
    fun `a GET is sent as a request line`() = runTest {
        loader(page).load("GET", "/")

        assertEquals(listOf("GET /"), sent)
    }

    @Test
    fun `a gzipped page is unzipped`() = runTest {
        assertEquals("<html></html>", loader(page).load("GET", "/").body.decodeToString())
    }

    @Test
    fun `the page gets the content type from its header line`() = runTest {
        assertEquals("text/html", loader(page).load("GET", "/").mimeType)
    }

    @Test
    fun `JSON without header lines is served as JSON`() = runTest {
        assertEquals("application/json", loader(json("{}")).load("GET", "/json/eff").mimeType)
    }

    @Test
    fun `info gets ws -1`() = runTest {
        val body = loader(json("""{"ver":"0.15.0","ws":1}""")).load("GET", "/json/info").body.decodeToString()

        assertEquals("""{"ver":"0.15.0","ws":-1}""", body)
    }

    @Test
    fun `state and info get ws -1 in the info`() = runTest {
        val body = loader(json("""{"state":{"on":true},"info":{"ws":1}}""")).load("GET", "/json/si").body

        assertEquals("""{"state":{"on":true},"info":{"ws":-1}}""", body.decodeToString())
    }

    @Test
    fun `other JSON is passed on unchanged`() = runTest {
        assertEquals("""{"ws":1}""", loader(json("""{"ws":1}""")).load("GET", "/json/state").body.decodeToString())
    }

    @Test
    fun `a POST is refused without asking the board`() = runTest {
        val response = loader(json("{}")).load("POST", "/json/si")

        assertEquals(BleProtocol.STATUS_METHOD_NOT_ALLOWED to emptyList<String>(), response.status to sent)
    }

    @Test
    fun `no answer over BLE is service unavailable`() = runTest {
        assertEquals(BleProtocol.STATUS_BUSY, loader(null).load("GET", "/").status)
    }

    @Test
    fun `the board's not found is passed on`() = runTest {
        val notFound = BleMessage(BleProtocol.STATUS_NOT_FOUND, ByteArray(0))

        assertEquals(BleProtocol.STATUS_NOT_FOUND, loader(notFound).load("GET", "/nope").status)
    }

    @Test
    fun `a status the web view can't take becomes bad gateway`() = runTest {
        val notModified = BleMessage(BleProtocol.STATUS_NOT_MODIFIED, ByteArray(0))

        assertEquals(502, loader(notModified).load("GET", "/").status)
    }

    @Test
    fun `the page address uses the MAC address in lower case`() {
        assertEquals("http://aabbccddeeff.wled-ble.invalid/", blePageUrl("AABBCCDDEEFF"))
    }

    @Test
    fun `a BLE page host is recognized`() {
        assertTrue(isBlePageHost("aabbccddeeff.wled-ble.invalid"))
    }

    @Test
    fun `a device's Wi-Fi address is not a BLE page host`() {
        assertFalse(isBlePageHost("192.168.1.177"))
    }
}
