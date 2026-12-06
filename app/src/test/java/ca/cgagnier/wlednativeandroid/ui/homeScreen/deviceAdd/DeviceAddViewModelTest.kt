package ca.cgagnier.wlednativeandroid.ui.homeScreen.deviceAdd

import ca.cgagnier.wlednativeandroid.service.ble.BleScanRound
import ca.cgagnier.wlednativeandroid.service.ble.NearbyBleBoards
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test

class DeviceAddViewModelTest {

    private val scan: BleScanRound = mockk(relaxed = true) {
        every { isActive } returns true
    }
    private val nearbyBleBoards: NearbyBleBoards = mockk {
        every { startContinuousScan() } returns scan
    }
    private val viewModel = DeviceAddViewModel(mockk(), mockk(), nearbyBleBoards)

    @Test
    fun startBleScanStartsAContinuousScan() {
        viewModel.startBleScan()

        verify(exactly = 1) { nearbyBleBoards.startContinuousScan() }
    }

    @Test
    fun startBleScanWhileScanningDoesNotStartAnother() {
        viewModel.startBleScan()

        viewModel.startBleScan()

        verify(exactly = 1) { nearbyBleBoards.startContinuousScan() }
    }

    @Test
    fun stopBleScanStopsTheScan() {
        viewModel.startBleScan()

        viewModel.stopBleScan()

        verify(exactly = 1) { scan.stop() }
    }
}
