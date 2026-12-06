package ca.cgagnier.wlednativeandroid.service.ble

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.time.Duration

/** [BleConnection] with scripted results; records what was asked of it. */
internal class FakeBleConnection(
    override val bleId: String = "9C:13:9E:BA:75:02",
    var connectResult: BleStatus = BleStatus.CONNECTED,
    var answers: Map<String, BleMessage> = emptyMap(),
) : BleConnection {
    override val status = MutableStateFlow(BleStatus.DISCONNECTED)
    var connectCalls = 0

    /** When set, [connect] waits for it, e.g. to observe what happens while connecting. */
    var connectGate: CompletableDeferred<Unit>? = null
    var disconnectCalls = 0

    override suspend fun connect(): BleStatus {
        connectCalls++
        connectGate?.await()
        status.value = connectResult
        return connectResult
    }

    override val stateMessages = MutableSharedFlow<BleMessage>()
    var rssi: Int? = -62
    val writtenStates = mutableListOf<String>()

    override suspend fun writeState(json: String): Boolean {
        if (status.value != BleStatus.CONNECTED) return false
        writtenStates += json
        return true
    }

    override suspend fun rssi(): Int? = rssi.takeIf { status.value == BleStatus.CONNECTED }

    override suspend fun request(line: String, timeout: Duration): BleMessage? =
        answers[line].takeIf { status.value == BleStatus.CONNECTED }

    override suspend fun disconnect() {
        disconnectCalls++
        status.value = BleStatus.DISCONNECTED
    }
}
