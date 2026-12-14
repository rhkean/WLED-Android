package ca.cgagnier.wlednativeandroid.service.ble

import com.juul.kable.GattStatusException
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BleAuthFailureTest {

    @Test
    fun authenticationStatusesAreAuthFailures() {
        listOf(5, 15, 0x89).forEach { status ->
            assertTrue(GattStatusException(status = status).isBleAuthFailure(), "status $status")
        }
    }

    @Test
    fun otherGattStatusesAreNotAuthFailures() {
        listOf(1, 133, 257).forEach { status ->
            assertFalse(GattStatusException(status = status).isBleAuthFailure(), "status $status")
        }
    }

    @Test
    fun authFailureWrappedByAFailedConnectIsFound() {
        // Kable wraps a failed subscription while connecting in an IOException
        val failure =
            IOException("Failed to observe characteristic during connection attempt", GattStatusException(status = 5))

        assertTrue(failure.isBleAuthFailure())
    }

    @Test
    fun exceptionWithoutGattStatusIsNotAnAuthFailure() {
        assertFalse(IOException("Bluetooth is off").isBleAuthFailure())
    }
}
