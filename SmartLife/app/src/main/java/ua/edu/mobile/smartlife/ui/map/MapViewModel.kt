package ua.edu.mobile.smartlife.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ua.edu.mobile.smartlife.data.model.HealthRecord
import ua.edu.mobile.smartlife.data.repository.RecordRepository
import ua.edu.mobile.smartlife.location.LocationClient
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Точка на карті (незалежно від бібліотеки карт). */
data class MapPoint(val latitude: Double, val longitude: Double)

/** Практичне завдання 4.8: маршрут із записів у хронологічному порядку та його довжина. */
data class RecordRoute(val points: List<MapPoint> = emptyList(), val lengthMeters: Double = 0.0)

/** Записи з координатами → точки маршруту від найстарішого запису до найновішого. */
fun buildRoute(records: List<HealthRecord>): RecordRoute {
    val points = records
        .filter { it.latitude != null && it.longitude != null }
        .sortedBy { it.timestamp }
        .map { MapPoint(it.latitude!!, it.longitude!!) }
    return RecordRoute(points, routeLengthMeters(points))
}

/** Сума відстаней між сусідніми точками. */
fun routeLengthMeters(points: List<MapPoint>): Double =
    points.zipWithNext { a, b -> distanceMeters(a, b) }.sum()

/**
 * Відстань між двома точками по поверхні Землі (формула гаверсинусів, Земля — куля радіусом 6371 км).
 * Похибка порівняно з Location.distanceBetween — частки відсотка, для маршруту цього досить.
 */
fun distanceMeters(a: MapPoint, b: MapPoint): Double {
    val dLat = Math.toRadians(b.latitude - a.latitude)
    val dLon = Math.toRadians(b.longitude - a.longitude)
    val h = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) * sin(dLon / 2).pow(2)
    return 2 * EARTH_RADIUS_METERS * asin(sqrt(h))
}

private const val EARTH_RADIUS_METERS = 6_371_000.0

class MapViewModel(
    recordRepository: RecordRepository,
    private val locationClient: LocationClient
) : ViewModel() {

    /** Лише ті записи, для яких відомі координати. */
    val recordsWithLocation: StateFlow<List<HealthRecord>> = recordRepository.observeRecords()
        .map { list -> list.filter { it.latitude != null && it.longitude != null } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Маршрут для Polyline: перебудовується разом зі списком записів. */
    val route: StateFlow<RecordRoute> = recordsWithLocation
        .map(::buildRoute)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecordRoute())

    private val _myLocation = MutableStateFlow<MapPoint?>(null)
    val myLocation: StateFlow<MapPoint?> = _myLocation.asStateFlow()

    /** Точка, яку користувач обрав дотиком до карти. */
    private val _selectedPoint = MutableStateFlow<MapPoint?>(null)
    val selectedPoint: StateFlow<MapPoint?> = _selectedPoint.asStateFlow()

    fun hasLocationPermission() = locationClient.hasPermission()

    fun refreshMyLocation() {
        viewModelScope.launch {
            val location = runCatching {
                locationClient.getCurrentLocation() ?: locationClient.getLastLocation()
            }.getOrNull()
            if (location != null) _myLocation.value = MapPoint(location.latitude, location.longitude)
        }
    }

    fun selectPoint(point: MapPoint?) {
        _selectedPoint.value = point
    }
}
