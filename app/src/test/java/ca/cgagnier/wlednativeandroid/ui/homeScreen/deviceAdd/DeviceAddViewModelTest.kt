package ca.cgagnier.wlednativeandroid.ui.homeScreen.deviceAdd

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import ca.cgagnier.wlednativeandroid.R
import ca.cgagnier.wlednativeandroid.model.Device
import ca.cgagnier.wlednativeandroid.service.ble.BlePairingResult
import ca.cgagnier.wlednativeandroid.service.ble.BleScanRound
import ca.cgagnier.wlednativeandroid.service.ble.NearbyBleBoard
import ca.cgagnier.wlednativeandroid.service.ble.NearbyBleBoards
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DeviceAddViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val scanEnded = CompletableDeferred<Unit>()
    private val scan: BleScanRound = mockk(relaxed = true) {
        every { isActive } answers { !scanEnded.isCompleted }
        coEvery { join() } coAnswers { scanEnded.await() }
    }
    private val board = NearbyBleBoard(bleId = "9C:13:9E:BA:75:02", name = "WLED-BLE", rssi = -65)
    private val nearbyBleBoards: NearbyBleBoards = mockk {
        every { sortedBoards } returns MutableStateFlow(listOf(board))
        every { startScanRound(NearbyBleBoards.ADD_DEVICE_SCAN_SECONDS) } returns scan
    }
    private lateinit var viewModel: DeviceAddViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModel = DeviceAddViewModel(mockk(), mockk(), nearbyBleBoards)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun startBleScanStartsAScanRound() {
        viewModel.startBleScan()

        verify(exactly = 1) { nearbyBleBoards.startScanRound(NearbyBleBoards.ADD_DEVICE_SCAN_SECONDS) }
    }

    @Test
    fun startBleScanWhileScanningDoesNotStartAnother() {
        viewModel.startBleScan()

        viewModel.startBleScan()

        verify(exactly = 1) { nearbyBleBoards.startScanRound(any<Int>()) }
    }

    @Test
    fun isBleScanningWhileTheRoundRuns() = runTest(testDispatcher) {
        viewModel.startBleScan()
        runCurrent()

        assertTrue(viewModel.isBleScanning)
    }

    @Test
    fun isBleScanningEndsWithTheRound() = runTest(testDispatcher) {
        viewModel.startBleScan()
        runCurrent()

        scanEnded.complete(Unit)
        runCurrent()

        assertFalse(viewModel.isBleScanning)
    }

    @Test
    fun stopBleScanStopsTheScan() {
        viewModel.startBleScan()

        viewModel.stopBleScan()

        verify(exactly = 1) { scan.stop() }
    }

    @Test
    fun selectingABoardClearsTheAddress() {
        viewModel.addressState.setTextAndPlaceCursorAtEnd("192.168.1.50")

        viewModel.selectBoard(board)

        assertEquals("", viewModel.addressState.text.toString())
    }

    @Test
    fun typingAnAddressClearsTheSelectedBoard() = runTest(testDispatcher) {
        runCurrent()
        viewModel.selectBoard(board)

        viewModel.addressState.setTextAndPlaceCursorAtEnd("192.168.1.50")
        Snapshot.sendApplyNotifications() // what the frame clock does in the app
        runCurrent()

        assertNull(viewModel.selectedBoard)
    }

    @Test
    fun addPairsTheSelectedBoard() = runTest(testDispatcher) {
        val device = Device(macAddress = "aabbccddeeff", address = "", bleId = board.bleId)
        coEvery { nearbyBleBoards.pair(board.bleId) } returns BlePairingResult.Paired(device)
        viewModel.selectBoard(board)

        viewModel.submitCreateDevice()
        runCurrent()

        assertEquals(DeviceAddStep.Success(device), viewModel.state.step)
    }

    @Test
    fun refusedPairingShowsWhyUnderTheDropDown() = runTest(testDispatcher) {
        coEvery { nearbyBleBoards.pair(board.bleId) } returns BlePairingResult.NotPaired
        viewModel.selectBoard(board)

        viewModel.submitCreateDevice()
        runCurrent()

        assertEquals(DeviceAddStep.Form(bleError = R.string.ble_pairing_refused), viewModel.state.step)
    }
}
