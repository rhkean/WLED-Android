package ca.cgagnier.wlednativeandroid.ui.settingsScreen

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import ca.cgagnier.wlednativeandroid.service.ble.bluetoothRuntimePermissions
import ca.cgagnier.wlednativeandroid.service.ble.hasBluetoothPermissions

/**
 * @property isGranted All Bluetooth runtime permissions are currently granted.
 * @property isDenied The user denied them on the last request (cleared once they are granted).
 * @property request Asks for the permissions; after a permanent denial, opens the app's system settings instead.
 */
internal data class BluetoothPermissionController(
    val isGranted: Boolean,
    val isDenied: Boolean,
    val request: () -> Unit,
)

/**
 * Tracks and requests the Bluetooth runtime permissions for the "Enable Bluetooth (BLE)" setting.
 *
 * [onGranted] runs when a request this controller made ends with the permissions granted, including when
 * the user grants them in the system settings and comes back.
 */
@Composable
internal fun rememberBluetoothPermissionController(onGranted: () -> Unit): BluetoothPermissionController {
    val context = LocalContext.current
    val currentOnGranted by rememberUpdatedState(onGranted)
    var isGranted by remember { mutableStateOf(context.hasBluetoothPermissions()) }
    var isDenied by rememberSaveable { mutableStateOf(false) }
    var isWaitingForGrant by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        isGranted = context.hasBluetoothPermissions()
        isDenied = !isGranted
        if (isGranted) {
            isWaitingForGrant = false
            currentOnGranted()
        }
    }

    LifecycleResumeEffect(Unit) {
        // The user may have changed the permissions in the system settings
        isGranted = context.hasBluetoothPermissions()
        if (isGranted) {
            isDenied = false
            if (isWaitingForGrant) {
                isWaitingForGrant = false
                currentOnGranted()
            }
        }
        onPauseOrDispose {}
    }

    return BluetoothPermissionController(
        isGranted = isGranted,
        isDenied = isDenied,
        request = {
            isWaitingForGrant = true
            if (isDenied && !context.shouldShowBluetoothRationale()) {
                // Permanently denied: the system won't show the dialog again
                openAppDetailsSettings(context)
            } else {
                permissionLauncher.launch(bluetoothRuntimePermissions())
            }
        },
    )
}

private fun Context.shouldShowBluetoothRationale(): Boolean {
    val activity = findActivity() ?: return false
    return bluetoothRuntimePermissions().any { ActivityCompat.shouldShowRequestPermissionRationale(activity, it) }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun openAppDetailsSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}
