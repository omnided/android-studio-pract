package ua.edu.mobile.smartlife.ui.location

import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.edu.mobile.smartlife.data.model.HealthRecord
import ua.edu.mobile.smartlife.data.repository.RecordRepository
import ua.edu.mobile.smartlife.location.LocationClient
import ua.edu.mobile.smartlife.location.LocationData

data class LocationUiState(
    val isLoading: Boolean = false,
    val isTracking: Boolean = false,
    val location: LocationData? = null,
    val updatesCount: Int = 0,
    val error: String? = null
)

/** Практичне завдання 4.8: точка першого вимірювання і відстань від неї до поточної позиції. */
data class FirstPointDistance(
    val firstRecord: HealthRecord,
    val distanceMeters: Float?   // null, поки поточне місцезнаходження ще не визначено
)

/** Найраніший запис журналу, до якого прив'язано координати. */
fun firstRecordWithLocation(records: List<HealthRecord>): HealthRecord? =
    records.filter { it.latitude != null && it.longitude != null }.minByOrNull { it.timestamp }

class LocationViewModel(
    private val locationClient: LocationClient,
    recordRepository: RecordRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LocationUiState())
    val uiState: StateFlow<LocationUiState> = _uiState.asStateFlow()

    /** Відстань перераховується, коли змінюється поточна позиція або журнал. */
    val firstPointDistance: StateFlow<FirstPointDistance?> = combine(
        recordRepository.observeRecords().map(::firstRecordWithLocation),
        _uiState.map { it.location }
    ) { first, current ->
        first?.let { FirstPointDistance(it, current?.let { location -> distanceBetween(it, location) }) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Location.distanceBetween рахує відстань по поверхні Землі (еліпсоїд WGS84) і записує її в results[0]. */
    private fun distanceBetween(record: HealthRecord, current: LocationData): Float {
        val results = FloatArray(1)
        Location.distanceBetween(record.latitude!!, record.longitude!!, current.latitude, current.longitude, results)
        return results[0]
    }

    private var trackingJob: Job? = null

    /** Одноразове визначення поточного місцезнаходження. */
    fun requestCurrentLocation() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val location = locationClient.getCurrentLocation()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        location = location ?: it.location,
                        error = if (location == null) "Не вдалося визначити місцезнаходження. Чи увімкнено геолокацію?" else null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.message) }
            }
        }
    }

    /** Увімкнути/вимкнути безперервне відстеження. */
    fun toggleTracking() {
        if (trackingJob?.isActive == true) {
            trackingJob?.cancel()
            _uiState.update { it.copy(isTracking = false) }
            return
        }
        _uiState.update { it.copy(isTracking = true, updatesCount = 0, error = null) }
        trackingJob = viewModelScope.launch {
            locationClient.locationUpdates(intervalMs = 5_000)
                .catch { e -> _uiState.update { it.copy(isTracking = false, error = e.message) } }
                .collect { location ->
                    _uiState.update { it.copy(location = location, updatesCount = it.updatesCount + 1) }
                }
        }
    }
}
