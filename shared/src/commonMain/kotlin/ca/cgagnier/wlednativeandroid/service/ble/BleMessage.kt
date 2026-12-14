package ca.cgagnier.wlednativeandroid.service.ble

/**
 * One complete message from the board: an HTTP-style [status] and the reassembled [body]
 * (JSON text, or a web page's bytes; empty for errors).
 *
 * @property headers The header lines sent with a web page ([BleProtocol.FLAG_META]), names in lower case
 *   (`etag`, `content-type`, `content-encoding`); empty for other messages.
 */
class BleMessage(val status: Int, val body: ByteArray, val headers: Map<String, String> = emptyMap()) {
    val isOk: Boolean
        get() = status == BleProtocol.STATUS_OK

    fun bodyText(): String = body.decodeToString()
}
