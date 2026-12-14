package ca.cgagnier.wlednativeandroid.ui.homeScreen.deviceAdd

import android.content.res.Configuration
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ca.cgagnier.wlednativeandroid.R
import ca.cgagnier.wlednativeandroid.service.ble.NearbyBleBoard
import ca.cgagnier.wlednativeandroid.ui.theme.WLEDNativeTheme
import com.android.tools.screenshot.PreviewTest

class NearbyBoardPickerScreenshotTest {

    @PreviewTest
    @Preview(showBackground = true, widthDp = 360)
    @Composable
    fun NearbyBoardPickerSelectedLightPreview() {
        PickerPreview(darkTheme = false, state = pickerState(selectedBoard = porch))
    }

    @PreviewTest
    @Preview(showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
    @Composable
    fun NearbyBoardPickerSelectedDarkPreview() {
        PickerPreview(darkTheme = true, state = pickerState(selectedBoard = porch))
    }

    /** Pairing the picked board failed: the reason shows under the drop-down. */
    @PreviewTest
    @Preview(showBackground = true, widthDp = 360)
    @Composable
    fun NearbyBoardPickerPairingRefusedLightPreview() {
        PickerPreview(darkTheme = false, state = pickerState(error = R.string.ble_pairing_refused))
    }

    @Composable
    private fun PickerPreview(darkTheme: Boolean, state: NearbyBoardPickerState) {
        WLEDNativeTheme(darkTheme = darkTheme, dynamicColor = false) {
            Surface {
                NearbyBoardPicker(
                    state = state,
                    onScan = {},
                    onSelect = {},
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }

    private val porch = NearbyBleBoard(bleId = "9C:13:9E:BA:75:02", name = "WLED-Porch", rssi = -58)

    private fun pickerState(selectedBoard: NearbyBleBoard? = null, error: Int? = null) = NearbyBoardPickerState(
        boards = listOf(porch, NearbyBleBoard(bleId = "9C:13:9E:BA:75:07", name = null, rssi = -84)),
        selectedBoard = selectedBoard,
        isScanning = false,
        error = error,
    )
}
