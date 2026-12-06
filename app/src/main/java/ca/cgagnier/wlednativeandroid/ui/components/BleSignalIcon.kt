package ca.cgagnier.wlednativeandroid.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import ca.cgagnier.wlednativeandroid.R
import ca.cgagnier.wlednativeandroid.model.BleSignalLevel

@DrawableRes
internal fun BleSignalLevel.toIconRes(): Int = when (this) {
    BleSignalLevel.NO_CONNECTION -> R.drawable.twotone_signal_ble_no_connection
    BleSignalLevel.BARS_0 -> R.drawable.twotone_signal_ble_0_bar
    BleSignalLevel.BARS_1 -> R.drawable.twotone_signal_ble_1_bar
    BleSignalLevel.BARS_2 -> R.drawable.twotone_signal_ble_2_bar
    BleSignalLevel.BARS_3 -> R.drawable.twotone_signal_ble_3_bar
    BleSignalLevel.BARS_4 -> R.drawable.twotone_signal_ble_4_bar
}

/** Bluetooth signal strength icon (used in place of the Wi-Fi icon for boards reached over BLE). */
@Composable
fun BleSignalIcon(rssi: Int?, modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(BleSignalLevel.fromRssi(rssi).toIconRes()),
        contentDescription = rssi?.let { stringResource(R.string.ble_signal_strength, it) },
        modifier = modifier,
    )
}
