package ca.cgagnier.wlednativeandroid.service.ble

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration

class GatedBleTest {

    private val availability = MutableStateFlow(BleAvailability.READY)

    private class FakeConnection : BleConnection {
        override val bleId = "9C:13:9E:BA:75:02"
        override val status = MutableStateFlow(BleStatus.DISCONNECTED)
        override val stateMessages: SharedFlow<BleMessage> = MutableSharedFlow()
        var connectCalls = 0
        var disconnectCalls = 0

        override suspend fun connect(): BleStatus {
            connectCalls++
            status.value = BleStatus.CONNECTED
            return BleStatus.CONNECTED
        }

        override suspend fun writeState(json: String) = true
        override suspend fun request(line: String, timeout: Duration): BleMessage? = null

        override suspend fun disconnect() {
            disconnectCalls++
            status.value = BleStatus.DISCONNECTED
        }
    }

    private val inner = FakeConnection()

    private fun gated(scope: CoroutineScope, availability: Flow<BleAvailability> = this.availability) =
        GatedBleConnection(inner, availability, scope)

    private val advertisement = BleAdvertisement("9C:13:9E:BA:75:02", "WLED-BLE", rssi = -60)
    private var scansStarted = 0
    private val scanner = BleScanner {
        MutableSharedFlow<BleAdvertisement>(replay = 1).apply { tryEmit(advertisement) }.onStart { scansStarted++ }
    }

    @Test
    fun scanEmitsAdvertisementsWhenReady() = runTest {
        val seen = mutableListOf<BleAdvertisement>()
        backgroundScope.launch { GatedBleScanner(scanner, availability).scan().toList(seen) }
        runCurrent()

        assertEquals(listOf(advertisement), seen)
    }

    @Test
    fun scanDoesNotStartWhenNotReady() = runTest {
        availability.value = BleAvailability.NO_PERMISSION
        backgroundScope.launch { GatedBleScanner(scanner, availability).scan().toList(mutableListOf()) }
        runCurrent()

        assertEquals(0, scansStarted)
    }

    @Test
    fun scanStartsOnceBleBecomesReady() = runTest {
        availability.value = BleAvailability.BLUETOOTH_OFF
        backgroundScope.launch { GatedBleScanner(scanner, availability).scan().toList(mutableListOf()) }
        runCurrent()

        availability.value = BleAvailability.READY
        runCurrent()

        assertEquals(1, scansStarted)
    }

    @Test
    fun scanFailureDoesNotPropagate() = runTest {
        val failing = BleScanner { flow { throw IllegalStateException("Bluetooth disabled") } }
        val job = backgroundScope.launch { GatedBleScanner(failing, availability).scan().toList(mutableListOf()) }
        runCurrent()

        assertTrue(job.isActive)
    }

    @Test
    fun connectWhenReadyConnects() = runTest {
        assertEquals(BleStatus.CONNECTED, gated(backgroundScope).connect())
    }

    @Test
    fun connectWhenNotReadyReturnsDisconnected() = runTest {
        availability.value = BleAvailability.DISABLED_IN_SETTINGS

        assertEquals(BleStatus.DISCONNECTED, gated(backgroundScope).connect())
    }

    @Test
    fun connectWhenNotReadyDoesNotTouchBluetooth() = runTest {
        availability.value = BleAvailability.NO_PERMISSION

        gated(backgroundScope).connect()

        assertEquals(0, inner.connectCalls)
    }

    @Test
    fun connectReturnsDisconnectedWhenAvailabilityIsUnknown() = runTest {
        assertEquals(BleStatus.DISCONNECTED, gated(backgroundScope, availability = MutableSharedFlow()).connect())
    }

    @Test
    fun connectionClosesWhenBleStopsBeingAvailable() = runTest {
        gated(backgroundScope).connect()
        runCurrent()

        availability.value = BleAvailability.DISABLED_IN_SETTINGS
        runCurrent()

        assertEquals(1, inner.disconnectCalls)
    }

    @Test
    fun disconnectStopsWatchingAvailability() = runTest {
        val connection = gated(backgroundScope)
        connection.connect()
        runCurrent()
        connection.disconnect()

        availability.value = BleAvailability.BLUETOOTH_OFF
        runCurrent()

        assertEquals(1, inner.disconnectCalls)
    }

    @Test
    fun gatedConnectionReportsTheInnerStatus() = runTest {
        val connection = gated(backgroundScope)

        connection.connect()

        assertEquals(BleStatus.CONNECTED, connection.status.value)
    }
}
