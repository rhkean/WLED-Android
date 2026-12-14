package ca.cgagnier.wlednativeandroid.service.ble

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/**
 * Runtime permissions needed to scan for and connect to WLED boards over BLE.
 *
 * Android 12+ uses the "Nearby devices" permissions (scan is declared `neverForLocation`).
 * Android 11 and earlier need location access to scan; `BLUETOOTH` and `BLUETOOTH_ADMIN`
 * are granted at install time there.
 */
fun bluetoothRuntimePermissions(): Array<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
} else {
    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
}

fun Context.hasBluetoothPermissions(): Boolean = bluetoothRuntimePermissions().all {
    checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
}
