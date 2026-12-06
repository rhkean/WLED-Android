package ca.cgagnier.wlednativeandroid.service

import ca.cgagnier.wlednativeandroid.model.Device
import ca.cgagnier.wlednativeandroid.model.wledapi.DeviceStateInfo
import ca.cgagnier.wlednativeandroid.service.websocket.DeviceWithState
import ca.cgagnier.wlednativeandroid.service.websocket.WebsocketStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** [DeviceConnectionManager.updateDeviceState], the hook tests and previews use to show a device's state. */
@OptIn(ExperimentalCoroutinesApi::class)
class DeviceConnectionManagerUpdateStateTest {

    private val store = FakeDeviceStore()
    private val factory = FakeDeviceConnectionFactory()
    private val device = Device(macAddress = "AABBCCDDEEFF", address = "192.168.1.50")

    @Test
    fun theConnectionDoesNotOverwriteASetState() = runTest {
        val manager = createTestManager(store, factory)
        store.allDevicesFlow.value = listOf(device)
        advanceUntilIdle()
        val set = DeviceWithState(
            device = device,
            stateInfo = DeviceStateInfo.createMock(version = "0.15.0"),
            websocketStatus = WebsocketStatus.CONNECTED,
        )

        manager.updateDeviceState(set)
        factory.createdConnections.getValue(device.address).pause() // reports "disconnected"
        advanceUntilIdle()

        assertEquals(set, manager.allDevicesWithState.value.single())
    }

    @Test
    fun theDeviceListArrivingAgainDoesNotOverwriteASetState() = runTest {
        val manager = createTestManager(store, factory)
        store.allDevicesFlow.value = listOf(device)
        advanceUntilIdle()
        factory.createdConnections.getValue(device.address).pause() // reports "disconnected"
        advanceUntilIdle()
        manager.updateDeviceState(
            DeviceWithState(device = device, stateInfo = null, websocketStatus = WebsocketStatus.CONNECTED),
        )

        store.allDevicesFlow.value = listOf(device.copy(lastSeen = 1))
        advanceUntilIdle()

        assertEquals(WebsocketStatus.CONNECTED, manager.allDevicesWithState.value.single().websocketStatus)
    }
}
