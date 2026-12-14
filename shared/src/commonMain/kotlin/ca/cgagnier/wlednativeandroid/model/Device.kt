package ca.cgagnier.wlednativeandroid.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import ca.cgagnier.wlednativeandroid.shared.currentTimeMillis

const val AP_MODE_MAC_ADDRESS = "AP-MODE"
const val DEFAULT_WLED_AP_IP = "4.3.2.1"

/**
 * Represents a stateless WLED device.
 *
 * [address] is the IP address or host name used over Wi-Fi; it is empty for a device known only over
 * Bluetooth (see [hasIpAddress]).
 */
@Entity(tableName = "Device2")
data class Device(
    @PrimaryKey
    val macAddress: String,

    val address: String,

    val isHidden: Boolean = false,

    @ColumnInfo(defaultValue = "")
    val originalName: String = "",

    @ColumnInfo(defaultValue = "")
    val customName: String = "",

    @ColumnInfo(defaultValue = "")
    val skipUpdateTag: String = "",

    @ColumnInfo(defaultValue = "UNKNOWN")
    val branch: Branch = Branch.UNKNOWN,

    @ColumnInfo(defaultValue = "0")
    val lastSeen: Long = currentTimeMillis(),

    @ColumnInfo(defaultValue = "1")
    val repositoryId: Long = Repository.DEFAULT_ID,

    /**
     * Identifies the board over Bluetooth (BLE) once paired with this phone; null if never paired.
     * Android: the board's Bluetooth address. iOS: the peripheral UUID Core Bluetooth assigns (differs per phone).
     */
    val bleId: String? = null,
) {

    /** False for a device known only over Bluetooth: it can't be reached over Wi-Fi until discovery finds it. */
    val hasIpAddress: Boolean
        get() = address.isNotEmpty()

    fun getDeviceUrl(): String = "http://$address"
}
