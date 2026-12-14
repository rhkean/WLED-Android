package ca.cgagnier.wlednativeandroid.repository

import ca.cgagnier.wlednativeandroid.model.Device
import kotlinx.serialization.Serializable

/** How devices paired over BLE are reached. Other devices always use Wi-Fi. */
@Serializable
enum class ConnectionPreference {
    /** BLE is used when Wi-Fi can't reach the device. */
    PreferWifi,

    /** Wi-Fi is never used: out of Bluetooth range, the device is offline. */
    BluetoothOnly,
    ;

    fun allowsWifi(device: Device): Boolean = this != BluetoothOnly || device.bleId.isNullOrEmpty()
}
