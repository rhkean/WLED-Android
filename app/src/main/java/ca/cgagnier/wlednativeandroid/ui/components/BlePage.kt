package ca.cgagnier.wlednativeandroid.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import ca.cgagnier.wlednativeandroid.model.Device
import ca.cgagnier.wlednativeandroid.service.DeviceConnectionManager
import ca.cgagnier.wlednativeandroid.service.ble.BleMessage
import ca.cgagnier.wlednativeandroid.service.ble.BleProtocol
import ca.cgagnier.wlednativeandroid.service.websocket.DeviceTransport
import ca.cgagnier.wlednativeandroid.service.websocket.DeviceWithState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import java.util.zip.GZIPInputStream
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Host name ending of device pages loaded over BLE: `http://<mac>.wled-ble.invalid/`; only the app's web view answers
 * it ([CustomWebViewClient]). An `http` address, because the page's `fetch()` calls refuse other schemes before the
 * app is asked; `.invalid` never resolves (RFC 6761), so a request the app doesn't answer fails instead of leaving
 * the phone.
 */
const val BLE_PAGE_HOST_SUFFIX = ".wled-ble.invalid"

/** How long one file of the page may take over BLE: the 40 KB page needs ~2,000 notifications at the smallest MTU. */
val BLE_PAGE_TIMEOUT: Duration = 60.seconds

/** The page address of a device reached over BLE. */
fun blePageUrl(macAddress: String): String = "http://${macAddress.lowercase()}$BLE_PAGE_HOST_SUFFIX/"

/** Whether a request's host belongs to a page loaded over BLE ([blePageUrl]). */
fun isBlePageHost(host: String?): Boolean = host?.endsWith(BLE_PAGE_HOST_SUFFIX, ignoreCase = true) == true

/**
 * The address to load for [device]: [blePageUrl] while it is reached over BLE, otherwise its Wi-Fi address.
 * Changes when the device's connection switches between Wi-Fi and BLE.
 */
@Composable
fun rememberDevicePageUrl(device: Device, connectionManager: DeviceConnectionManager): String {
    val mac = device.macAddress
    val transportFlow = remember(connectionManager, mac) {
        connectionManager.allDevicesWithState
            .map { devices -> devices.transportOf(mac) }
            .distinctUntilChanged()
    }
    val transport by transportFlow.collectAsState(
        initial = connectionManager.allDevicesWithState.value.transportOf(mac),
    )
    return if (transport == DeviceTransport.BLE) blePageUrl(mac) else device.getDeviceUrl()
}

private fun List<DeviceWithState>.transportOf(mac: String) =
    firstOrNull { it.device.macAddress == mac }?.link?.transport

/** What the web view gets for one request of a page loaded over BLE. */
class BlePageResponse(val status: Int, val mimeType: String, val body: ByteArray) {
    val reasonPhrase: String
        get() = REASON_PHRASES[status] ?: "Error"

    /** For text: the board sends UTF-8. */
    val charset: String?
        get() = if (mimeType.startsWith("text/") || mimeType == JSON_TYPE) "utf-8" else null

    private companion object {
        val REASON_PHRASES = mapOf(
            BleProtocol.STATUS_OK to "OK",
            BleProtocol.STATUS_BAD_REQUEST to "Bad Request",
            BleProtocol.STATUS_NOT_FOUND to "Not Found",
            BleProtocol.STATUS_METHOD_NOT_ALLOWED to "Method Not Allowed",
            STATUS_BAD_GATEWAY to "Bad Gateway",
            BleProtocol.STATUS_BUSY to "Service Unavailable",
        )
    }
}

/**
 * Answers the device page's requests over BLE: sends `GET <path>` with [request] and turns the board's answer into
 * a [BlePageResponse]. Gzipped content is unzipped here (the web view doesn't unzip what the app supplies), and
 * `ws` is set to -1 in the info, so the page doesn't try a WebSocket: over BLE there is none.
 *
 * @param request Sends a request line over BLE; null when there is no answer (BLE dropped, timeout).
 */
class BlePageLoader(private val request: suspend (line: String) -> BleMessage?) {

    suspend fun load(method: String, path: String): BlePageResponse {
        // The page's POSTs (state changes without a WebSocket) need their body, which Android doesn't pass on
        if (!method.equals("GET", ignoreCase = true)) return error(BleProtocol.STATUS_METHOD_NOT_ALLOWED)
        val message = request("GET $path") ?: return error(BleProtocol.STATUS_BUSY)
        // The web view accepts no 1xx/3xx status here (304 only answers a request with an ETag, which isn't sent)
        if (message.status !in ACCEPTED_STATUS) return error(STATUS_BAD_GATEWAY)
        var body = message.body
        if (message.headers["content-encoding"] == "gzip") body = gunzip(body) ?: return error(STATUS_BAD_GATEWAY)
        if (message.isOk && path in INFO_PATHS) body = withoutWebSocket(body, path)
        val type = message.headers["content-type"]?.substringBefore(';')?.trim()
            ?: if (path.startsWith("/json")) JSON_TYPE else BINARY_TYPE
        return BlePageResponse(message.status, type, body)
    }

    private fun error(status: Int) = BlePageResponse(status, TEXT_TYPE, ByteArray(0))

    private fun gunzip(bytes: ByteArray): ByteArray? = try {
        GZIPInputStream(bytes.inputStream()).use { it.readBytes() }
    } catch (_: IOException) {
        null
    }

    private fun withoutWebSocket(body: ByteArray, path: String): ByteArray {
        val root = runCatching { Json.parseToJsonElement(body.decodeToString()) }.getOrNull() as? JsonObject
            ?: return body
        val patched = if (path == INFO_PATH) {
            root.withoutWebSocket()
        } else {
            val info = root["info"] as? JsonObject ?: return body
            JsonObject(root + ("info" to info.withoutWebSocket()))
        }
        return patched.toString().encodeToByteArray()
    }

    private fun JsonObject.withoutWebSocket() = JsonObject(this + ("ws" to JsonPrimitive(NO_WEBSOCKET)))

    private companion object {
        const val INFO_PATH = "/json/info"
        val INFO_PATHS = setOf(INFO_PATH, "/json/si")
        val ACCEPTED_STATUS = (200..299) + (400..599)

        /** What the board reports when it's built without WebSockets; the page then doesn't open one. */
        const val NO_WEBSOCKET = -1
    }
}

private const val JSON_TYPE = "application/json"
private const val TEXT_TYPE = "text/plain"
private const val BINARY_TYPE = "application/octet-stream"
private const val STATUS_BAD_GATEWAY = 502
