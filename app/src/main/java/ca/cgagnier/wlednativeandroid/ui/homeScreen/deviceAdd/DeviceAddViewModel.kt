package ca.cgagnier.wlednativeandroid.ui.homeScreen.deviceAdd

import android.util.Log
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ca.cgagnier.wlednativeandroid.R
import ca.cgagnier.wlednativeandroid.domain.AddressValidationError
import ca.cgagnier.wlednativeandroid.domain.AddressValidationResult
import ca.cgagnier.wlednativeandroid.domain.AddressValidator
import ca.cgagnier.wlednativeandroid.service.DeviceFirstContactService
import ca.cgagnier.wlednativeandroid.service.ble.BlePairingResult
import ca.cgagnier.wlednativeandroid.service.ble.BleScanRound
import ca.cgagnier.wlednativeandroid.service.ble.NearbyBleBoard
import ca.cgagnier.wlednativeandroid.service.ble.NearbyBleBoards
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "DeviceAddViewModel"

class DeviceAddViewModel(
    private val addressValidator: AddressValidator,
    private val deviceFirstContactService: DeviceFirstContactService,
    private val nearbyBleBoards: NearbyBleBoards,
) : ViewModel() {

    val addressState = TextFieldState()
    var state by mutableStateOf(DeviceAddState())
    private var findDeviceJob: Job? = null
    private var bleScan: BleScanRound? = null

    /** Boards found over Bluetooth that aren't paired yet, for the drop-down. */
    val nearbyBoards: StateFlow<List<NearbyBleBoard>> = nearbyBleBoards.sortedBoards

    /** A Bluetooth scan started by [startBleScan] is running. */
    var isBleScanning by mutableStateOf(false)
        private set

    /** The board picked in the drop-down: Add pairs it instead of contacting [addressState]. */
    var selectedBoard by mutableStateOf<NearbyBleBoard?>(null)
        private set

    init {
        // Typing an address replaces the picked board
        viewModelScope.launch {
            snapshotFlow { addressState.text.toString() }.collect { text ->
                if (text.isNotEmpty()) selectedBoard = null
            }
        }
    }

    /**
     * Scans for Bluetooth boards for [NearbyBleBoards.ADD_DEVICE_SCAN_SECONDS] (only while BLE is enabled and
     * available). Does nothing while a scan is running.
     */
    fun startBleScan() {
        if (bleScan?.isActive == true) return
        val scan = nearbyBleBoards.startScanRound(NearbyBleBoards.ADD_DEVICE_SCAN_SECONDS)
        bleScan = scan
        isBleScanning = true
        viewModelScope.launch {
            scan.join()
            if (bleScan === scan) isBleScanning = false
        }
    }

    /** Stops a running scan (the view model outlives the dialog, so the dialog calls this when it closes). */
    fun stopBleScan() {
        bleScan?.stop()
        bleScan = null
        isBleScanning = false
    }

    fun selectBoard(board: NearbyBleBoard) {
        addressState.clearText()
        selectedBoard = board
    }

    override fun onCleared() {
        stopBleScan()
        super.onCleared()
    }

    fun submitCreateDevice() {
        selectedBoard?.let { board ->
            findDeviceJob = viewModelScope.launch { pairBoard(board) }
            return
        }
        findDeviceJob = viewModelScope.launch(Dispatchers.IO) {
            when (val validationResult = addressValidator.validate(addressState.text.toString())) {
                is AddressValidationResult.Invalid -> {
                    val errorResId = when (validationResult.error) {
                        AddressValidationError.EMPTY -> R.string.please_enter_value
                        AddressValidationError.INVALID -> R.string.please_enter_valid_value
                    }
                    state = state.copy(
                        step = DeviceAddStep.Form(addressError = errorResId),
                    )
                }

                is AddressValidationResult.Valid -> {
                    findDevice(validationResult.sanitizedAddress)
                }
            }
        }
    }

    private suspend fun pairBoard(board: NearbyBleBoard) {
        state = state.copy(step = DeviceAddStep.Adding)
        val result = nearbyBleBoards.pair(board.bleId)
        // The board leaves the found list whatever the result
        selectedBoard = null
        if (!currentCoroutineContext().isActive) return
        state = state.copy(
            step = when (result) {
                is BlePairingResult.Paired -> DeviceAddStep.Success(device = result.device)
                BlePairingResult.NotPaired -> DeviceAddStep.Form(bleError = R.string.ble_pairing_refused)
                BlePairingResult.ConnectionFailed -> DeviceAddStep.Form(bleError = R.string.ble_connection_failed)
                BlePairingResult.NoDeviceInfo -> DeviceAddStep.Form(bleError = R.string.ble_no_device_info)
            },
        )
    }

    /**
     * Starts searching for the device and adds it, if one is found
     */
    private suspend fun findDevice(sanitizedAddress: String) {
        state = state.copy(step = DeviceAddStep.Adding)
        try {
            val newDevice = deviceFirstContactService.fetchAndUpsertDevice(sanitizedAddress)
            // If the dialog was closed before we got here, don't update the state
            if (!currentCoroutineContext().isActive) {
                return
            }
            state = state.copy(
                step = DeviceAddStep.Success(
                    device = newDevice,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Error during first contact", e)
            // If the dialog was closed before we got here, don't update the state
            if (!currentCoroutineContext().isActive) {
                return
            }
            state = state.copy(
                step = DeviceAddStep.Form(
                    addressError = R.string.add_device_error,
                ),
            )
        }
    }

    /**
     * Clears the current state and cancels the find device job
     */
    fun clear() {
        // This needs to be canceled to avoid showing a "success" screen if the user
        // reopens the "add device" screen quickly after dismissing it in the "Adding" step.
        findDeviceJob?.cancel()
        addressState.clearText()
        selectedBoard = null
        state = DeviceAddState()
    }
}
