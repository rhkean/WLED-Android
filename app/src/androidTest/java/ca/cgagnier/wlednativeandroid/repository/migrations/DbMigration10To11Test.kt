package ca.cgagnier.wlednativeandroid.repository.migrations

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import ca.cgagnier.wlednativeandroid.repository.DevicesDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DbMigration10To11Test {

    private val testDb = "migration-test-10-11"
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dbFile = context.getDatabasePath(testDb)

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        instrumentation = InstrumentationRegistry.getInstrumentation(),
        file = dbFile,
        driver = BundledSQLiteDriver(),
        databaseClass = DevicesDatabase::class,
    )

    @Before
    fun setUp() {
        context.deleteDatabase(testDb)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(testDb)
    }

    @Test
    fun migrate10To11_keepsDevicesAndLeavesBleIdUnset() {
        helper.createDatabase(10).use { db ->
            db.execSQL(
                """
                INSERT INTO Device2 (macAddress, address, isHidden, originalName, customName, skipUpdateTag, branch, lastSeen, repositoryId)
                VALUES ('11:22:33:44:55:66', '192.168.1.100', 0, 'Original Name', 'Custom Name', '', 'STABLE', 1000, 1)
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(11).use { migratedDb ->
            migratedDb.prepare("SELECT * FROM Device2 WHERE macAddress = '11:22:33:44:55:66'").use { stmt ->
                assertTrue(stmt.step())
                val colNames = stmt.getColumnNames()
                assertEquals("192.168.1.100", stmt.getText(colNames.indexOf("address")))
                assertEquals("Custom Name", stmt.getText(colNames.indexOf("customName")))
                assertTrue(stmt.isNull(colNames.indexOf("bleId")))
            }
        }
    }
}
