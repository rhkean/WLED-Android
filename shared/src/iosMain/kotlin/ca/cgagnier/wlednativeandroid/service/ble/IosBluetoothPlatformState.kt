package ca.cgagnier.wlednativeandroid.service.ble

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import platform.CoreBluetooth.CBCentralManager
import platform.CoreBluetooth.CBCentralManagerDelegateProtocol
import platform.CoreBluetooth.CBCentralManagerOptionShowPowerAlertKey
import platform.CoreBluetooth.CBManager
import platform.CoreBluetooth.CBManagerAuthorizationAllowedAlways
import platform.CoreBluetooth.CBManagerState
import platform.CoreBluetooth.CBManagerStatePoweredOff
import platform.CoreBluetooth.CBManagerStatePoweredOn
import platform.CoreBluetooth.CBManagerStateUnauthorized
import platform.CoreBluetooth.CBManagerStateUnsupported
import platform.darwin.NSObject

/**
 * Bluetooth access and radio state. A `CBCentralManager` is only created once access is allowed, because
 * creating one before that shows the system prompt (the Settings switch does that, see `BluetoothAuthorization`).
 * Access is read again for every collector.
 */
class IosBluetoothPlatformState : BluetoothPlatformState {

    override fun availability(): Flow<BleAvailability> = callbackFlow {
        if (CBManager.authorization != CBManagerAuthorizationAllowedAlways) {
            send(BleAvailability.NO_PERMISSION)
            awaitClose()
            return@callbackFlow
        }
        val delegate = StateDelegate { state -> state.toAvailability()?.let { trySend(it) } }
        // The delegate reports the first state shortly after creation (unknown until then)
        val manager = CBCentralManager(
            delegate = delegate,
            queue = null,
            options = mapOf<Any?, Any?>(CBCentralManagerOptionShowPowerAlertKey to false),
        )
        awaitClose { manager.delegate = null }
    }

    private class StateDelegate(private val onState: (CBManagerState) -> Unit) :
        NSObject(),
        CBCentralManagerDelegateProtocol {
        override fun centralManagerDidUpdateState(central: CBCentralManager) = onState(central.state)
    }
}

/** Null while the state is unknown or resetting. */
private fun CBManagerState.toAvailability(): BleAvailability? = when (this) {
    CBManagerStatePoweredOn -> BleAvailability.READY
    CBManagerStatePoweredOff -> BleAvailability.BLUETOOTH_OFF
    CBManagerStateUnauthorized -> BleAvailability.NO_PERMISSION
    CBManagerStateUnsupported -> BleAvailability.NOT_SUPPORTED
    else -> null
}
