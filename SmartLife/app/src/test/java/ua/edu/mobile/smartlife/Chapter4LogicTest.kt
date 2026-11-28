package ua.edu.mobile.smartlife

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ua.edu.mobile.smartlife.ble.BleManager
import ua.edu.mobile.smartlife.data.local.toEntity
import ua.edu.mobile.smartlife.data.local.toModel
import ua.edu.mobile.smartlife.data.model.HealthRecord
import ua.edu.mobile.smartlife.data.model.RecordType
import ua.edu.mobile.smartlife.ui.components.formatDistance
import ua.edu.mobile.smartlife.ui.location.firstRecordWithLocation
import ua.edu.mobile.smartlife.ui.map.MapPoint
import ua.edu.mobile.smartlife.ui.map.buildRoute
import ua.edu.mobile.smartlife.ui.map.distanceMeters
import ua.edu.mobile.smartlife.ui.sensors.SensorsViewModel

/** Unit-тести чистої логіки практичних завдань розділу 4 (без Android-пристрою). */
class Chapter4LogicTest {

    // ----- Bluetooth LE: рівень заряду -----

    @Test
    fun parseBatteryLevel_readsUint8Percent() {
        assertEquals(85, BleManager.parseBatteryLevel(byteArrayOf(0x55)))
        assertEquals(100, BleManager.parseBatteryLevel(byteArrayOf(100)))
    }

    @Test
    fun parseBatteryLevel_rejectsEmptyAndOutOfRange() {
        assertNull(BleManager.parseBatteryLevel(byteArrayOf()))
        assertNull(BleManager.parseBatteryLevel(null))
        assertNull(BleManager.parseBatteryLevel(byteArrayOf(0xFF.toByte()))) // 255 % не буває
    }

    // ----- Геолокація: перша точка вимірювання -----

    @Test
    fun firstRecordWithLocation_isEarliestRecordWithCoordinates() {
        val records = listOf(
            HealthRecord(1, RecordType.WATER, 0.5, timestamp = 100),                                       // без координат
            HealthRecord(2, RecordType.PULSE, 70.0, timestamp = 300, latitude = 50.0, longitude = 30.0),
            HealthRecord(3, RecordType.SLEEP, 7.0, timestamp = 200, latitude = 49.8, longitude = 24.0)
        )
        assertEquals(3L, firstRecordWithLocation(records)?.id)
        assertNull(firstRecordWithLocation(records.take(1)))
    }

    @Test
    fun formatDistance_metersAndKilometers() {
        assertEquals("350 м", formatDistance(350.4))
        assertEquals("1.25 км", formatDistance(1_250.0))
        assertEquals("12.4 км", formatDistance(12_400.0))
    }

    // ----- Карта: маршрут і його довжина -----

    @Test
    fun distanceMeters_oneDegreeOfLatitudeIsAbout111Km() {
        val meters = distanceMeters(MapPoint(50.0, 30.0), MapPoint(51.0, 30.0))
        assertEquals(111_195.0, meters, 1.0)
    }

    @Test
    fun buildRoute_sortsChronologicallyAndSumsSegments() {
        val records = listOf(
            HealthRecord(1, RecordType.WATER, 0.5, timestamp = 300, latitude = 52.0, longitude = 30.0),
            HealthRecord(2, RecordType.PULSE, 70.0, timestamp = 100, latitude = 50.0, longitude = 30.0),
            HealthRecord(3, RecordType.MOOD, 4.0, timestamp = 200, latitude = 51.0, longitude = 30.0),
            HealthRecord(4, RecordType.SLEEP, 8.0, timestamp = 150) // без координат — не входить у маршрут
        )
        val route = buildRoute(records)

        assertEquals(listOf(50.0, 51.0, 52.0), route.points.map { it.latitude })
        assertEquals(2 * 111_195.0, route.lengthMeters, 2.0)
    }

    @Test
    fun buildRoute_singlePointHasZeroLength() {
        val route = buildRoute(listOf(HealthRecord(1, RecordType.WATER, 0.5, latitude = 50.0, longitude = 30.0)))
        assertEquals(0.0, route.lengthMeters, 0.0)
    }

    // ----- Камера: фото зберігається в базі -----

    @Test
    fun photoPath_survivesEntityMapping() {
        val record = HealthRecord(7, RecordType.WATER, 0.3, photoPath = "/data/records/record_7.jpg")
        assertEquals(record, record.toEntity().toModel())
    }

    // ----- Сенсори: крокомір -----

    @Test
    fun stepsSince_countsFromBaseline() {
        assertEquals(0, SensorsViewModel.stepsSince(5_000f, 5_000f))
        assertEquals(42, SensorsViewModel.stepsSince(5_000f, 5_042f))
    }

    @Test
    fun stepsSince_handlesCounterResetAfterReboot() {
        // після перезавантаження лічильник почав з нуля і вже нарахував 30 кроків
        assertEquals(30, SensorsViewModel.stepsSince(5_000f, 30f))
    }
}
