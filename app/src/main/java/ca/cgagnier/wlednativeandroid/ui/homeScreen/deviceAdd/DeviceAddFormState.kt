package ca.cgagnier.wlednativeandroid.ui.homeScreen.deviceAdd

import androidx.annotation.StringRes
import ca.cgagnier.wlednativeandroid.model.Device

data class DeviceAddState(val step: DeviceAddStep = DeviceAddStep.Form(addressError = null))

sealed class DeviceAddStep {
    /** @property bleError Why pairing the board picked in the Bluetooth drop-down failed. */
    data class Form(@param:StringRes val addressError: Int? = null, @param:StringRes val bleError: Int? = null) :
        DeviceAddStep()
    data object Adding : DeviceAddStep()
    data class Success(val device: Device) : DeviceAddStep()
}
