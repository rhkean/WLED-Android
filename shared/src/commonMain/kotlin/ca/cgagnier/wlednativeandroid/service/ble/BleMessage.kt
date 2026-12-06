package ca.cgagnier.wlednativeandroid.service.ble

/**
 * One complete message from the board: an HTTP-style [status] and the reassembled [body]
 * (JSON text for every route so far; empty for errors).
 */
class BleMessage(val status: Int, val body: ByteArray) {
    val isOk: Boolean
        get() = status == BleProtocol.STATUS_OK

    fun bodyText(): String = body.decodeToString()
}
