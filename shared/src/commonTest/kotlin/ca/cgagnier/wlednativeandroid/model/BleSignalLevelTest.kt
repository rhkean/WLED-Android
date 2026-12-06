package ca.cgagnier.wlednativeandroid.model

import kotlin.test.Test
import kotlin.test.assertEquals

class BleSignalLevelTest {

    @Test
    fun unknownRssiIsNoConnection() {
        assertEquals(BleSignalLevel.NO_CONNECTION, BleSignalLevel.fromRssi(null))
    }

    @Test
    fun rssiMapsToBars() {
        mapOf(
            -40 to BleSignalLevel.BARS_4,
            -60 to BleSignalLevel.BARS_4,
            -61 to BleSignalLevel.BARS_3,
            -70 to BleSignalLevel.BARS_3,
            -71 to BleSignalLevel.BARS_2,
            -80 to BleSignalLevel.BARS_2,
            -81 to BleSignalLevel.BARS_1,
            -90 to BleSignalLevel.BARS_1,
            -91 to BleSignalLevel.BARS_0,
            -110 to BleSignalLevel.BARS_0,
        ).forEach { (rssi, level) -> assertEquals(level, BleSignalLevel.fromRssi(rssi), "rssi $rssi") }
    }
}
