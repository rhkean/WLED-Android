package ca.cgagnier.wlednativeandroid.service.ble

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class BluetoothAvailabilityTest {

    private var platformCollections = 0
    private val platformState = MutableStateFlow(BleAvailability.READY)
    private val platform = BluetoothPlatformState { platformState.onStart { platformCollections++ } }

    @Test
    fun settingOffIsDisabledInSettings() = runTest {
        val availability = BluetoothAvailability(flowOf(false), platform)

        assertEquals(BleAvailability.DISABLED_IN_SETTINGS, availability.availability.first())
    }

    @Test
    fun settingOffNeverChecksThePhone() = runTest {
        BluetoothAvailability(flowOf(false), platform).availability.first()

        assertEquals(0, platformCollections)
    }

    @Test
    fun settingOnReportsThePhoneState() = runTest {
        platformState.value = BleAvailability.BLUETOOTH_OFF

        val availability = BluetoothAvailability(flowOf(true), platform)

        assertEquals(BleAvailability.BLUETOOTH_OFF, availability.availability.first())
    }

    @Test
    fun turningTheSettingOffMakesBleUnavailable() = runTest {
        val setting = MutableStateFlow(true)
        val seen = mutableListOf<BleAvailability>()
        backgroundScope.launch { BluetoothAvailability(setting, platform).availability.toList(seen) }
        runCurrent()

        setting.value = false
        runCurrent()

        assertEquals(listOf(BleAvailability.READY, BleAvailability.DISABLED_IN_SETTINGS), seen)
    }

    @Test
    fun requirementsAreReportedInOrder() {
        fun availabilityWith(supported: Boolean = true, permission: Boolean = true, on: Boolean = true) =
            bleAvailabilityOf(supported, { permission }, { on }, isLocationOn = { false })

        assertEquals(BleAvailability.NOT_SUPPORTED, availabilityWith(supported = false, permission = false))
        assertEquals(BleAvailability.NO_PERMISSION, availabilityWith(permission = false, on = false))
        assertEquals(BleAvailability.BLUETOOTH_OFF, availabilityWith(on = false))
        assertEquals(BleAvailability.LOCATION_OFF, availabilityWith())
    }

    @Test
    fun allRequirementsMetIsReady() {
        assertEquals(BleAvailability.READY, bleAvailabilityOf(true, { true }, { true }, { true }))
    }

    @Test
    fun radioIsNotCheckedWithoutPermission() {
        var radioChecked = false

        bleAvailabilityOf(true, hasPermission = { false }, isBluetoothOn = {
            radioChecked = true
            true
        }, { true })

        assertEquals(false, radioChecked)
    }
}
