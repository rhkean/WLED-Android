package ca.cgagnier.wlednativeandroid.model

/**
 * Bluetooth signal strength of a board, in the steps of the BLE signal icons
 * (`twotone_signal_ble_*`: no connection, then 0 to 4 bars).
 */
enum class BleSignalLevel {
    NO_CONNECTION,
    BARS_0,
    BARS_1,
    BARS_2,
    BARS_3,
    BARS_4,
    ;

    companion object {
        private const val BARS_4_RSSI = -60
        private const val BARS_3_RSSI = -70
        private const val BARS_2_RSSI = -80
        private const val BARS_1_RSSI = -90

        /** @param rssi Received signal strength in dBm (negative), or null when the board isn't reachable. */
        fun fromRssi(rssi: Int?): BleSignalLevel = when {
            rssi == null -> NO_CONNECTION
            rssi >= BARS_4_RSSI -> BARS_4
            rssi >= BARS_3_RSSI -> BARS_3
            rssi >= BARS_2_RSSI -> BARS_2
            rssi >= BARS_1_RSSI -> BARS_1
            else -> BARS_0
        }
    }
}
