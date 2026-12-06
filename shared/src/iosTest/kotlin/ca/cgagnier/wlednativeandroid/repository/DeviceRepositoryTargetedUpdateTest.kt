package ca.cgagnier.wlednativeandroid.repository

import ca.cgagnier.wlednativeandroid.model.Branch
import ca.cgagnier.wlednativeandroid.model.Device
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class DeviceRepositoryTargetedUpdateTest {
    private val database = DevicesDatabase.createInMemoryDatabase()
    private val repository = database.createDeviceRepository()

    private val device = Device(
        macAddress = "aabbccddeeff",
        address = "192.168.1.10",
        isHidden = false,
        originalName = "Original",
        customName = "Custom",
        skipUpdateTag = "v0.14.0",
        branch = Branch.STABLE,
        lastSeen = 1_000L,
    )

    @AfterTest
    fun tearDown() {
        database.close()
    }

    private suspend fun savedDevice(): Device? = repository.findDeviceByMacAddress(device.macAddress)

    @Test
    fun updateCustomNameOnlyChangesCustomName() = runTest {
        repository.insert(device)

        repository.updateCustomName(device.macAddress, "Renamed")

        assertEquals(device.copy(customName = "Renamed"), savedDevice())
    }

    @Test
    fun updateAddressOnlyChangesAddress() = runTest {
        repository.insert(device)

        repository.updateAddress(device.macAddress, "192.168.1.20")

        assertEquals(device.copy(address = "192.168.1.20"), savedDevice())
    }

    @Test
    fun updateLastSeenOnlyChangesLastSeen() = runTest {
        repository.insert(device)

        repository.updateLastSeen(device.macAddress, 2_000L)

        assertEquals(device.copy(lastSeen = 2_000L), savedDevice())
    }

    @Test
    fun updateBranchClearsSkipUpdateTag() = runTest {
        repository.insert(device)

        repository.updateBranch(device.macAddress, Branch.BETA)

        assertEquals(device.copy(branch = Branch.BETA, skipUpdateTag = ""), savedDevice())
    }

    @Test
    fun updateBleIdOnlyChangesBleId() = runTest {
        repository.insert(device)

        repository.updateBleId(device.macAddress, "9C:13:9E:BA:75:02")

        assertEquals(device.copy(bleId = "9C:13:9E:BA:75:02"), savedDevice())
    }

    @Test
    fun findDeviceByBleIdReturnsThePairedDevice() = runTest {
        repository.insert(device.copy(bleId = "9C:13:9E:BA:75:02"))

        assertEquals(device.macAddress, repository.findDeviceByBleId("9C:13:9E:BA:75:02")?.macAddress)
    }

    @Test
    fun deviceWithoutAddressIsNotFoundByEmptyAddress() = runTest {
        repository.insert(device.copy(address = ""))

        assertNull(repository.findDeviceByAddress(""))
    }

    @Test
    fun deviceWithoutAddressIsNotContainedByEmptyAddress() = runTest {
        repository.insert(device.copy(macAddress = "112233445566", address = ""))

        assertFalse(repository.contains(device.copy(address = "")))
    }
}
