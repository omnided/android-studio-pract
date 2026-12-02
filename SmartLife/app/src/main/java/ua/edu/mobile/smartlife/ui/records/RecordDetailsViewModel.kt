package ua.edu.mobile.smartlife.ui.records

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ua.edu.mobile.smartlife.data.model.HealthRecord
import ua.edu.mobile.smartlife.data.model.RecordType
import ua.edu.mobile.smartlife.data.profile.RecordPhotoStorage
import ua.edu.mobile.smartlife.data.repository.RecordRepository

data class RecordDetailsUiState(
    val isLoading: Boolean = true,
    val record: HealthRecord? = null
)

class RecordDetailsViewModel(
    savedStateHandle: SavedStateHandle,
    private val recordRepository: RecordRepository,
    private val photoStorage: RecordPhotoStorage
) : ViewModel() {

    // Аргумент навігації RecordDetailsRoute(recordId) автоматично потрапляє в SavedStateHandle
    private val recordId: Long = checkNotNull(savedStateHandle["recordId"])

    val uiState: StateFlow<RecordDetailsUiState> = recordRepository.observeRecord(recordId)
        .map { RecordDetailsUiState(isLoading = false, record = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecordDetailsUiState())

    fun updateRecord(type: RecordType, value: Double, note: String) {
        val current = uiState.value.record ?: return
        viewModelScope.launch {
            recordRepository.updateRecord(current.copy(type = type, value = value, note = note))
        }
    }

    fun deleteRecord(onDeleted: () -> Unit) {
        val photoPath = uiState.value.record?.photoPath
        viewModelScope.launch {
            recordRepository.deleteRecord(recordId)
            photoStorage.deletePhoto(photoPath) // разом із записом прибираємо і його фото
            onDeleted()
        }
    }

    // ----- Практичне завдання 4.8: фото запису -----

    private val _photoError = MutableStateFlow<String?>(null)
    val photoError: StateFlow<String?> = _photoError.asStateFlow()

    /** content:// Uri тимчасового файлу, куди системна камера запише знімок. */
    fun createCameraUri(): Uri = photoStorage.createCameraUri()

    /** Копіює фото (з камери чи галереї) у пам'ять застосунку і прив'язує його до запису. */
    fun attachPhoto(uri: Uri) {
        val current = uiState.value.record ?: return
        viewModelScope.launch {
            try {
                val path = photoStorage.savePhoto(current.id, uri)
                recordRepository.updateRecord(current.copy(photoPath = path))
                photoStorage.deletePhoto(current.photoPath) // старе фото більше не потрібне
                _photoError.value = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _photoError.value = e.message ?: "Не вдалося зберегти фото"
            }
        }
    }

    fun showPhotoError(message: String) {
        _photoError.value = message
    }

    fun removePhoto() {
        val current = uiState.value.record ?: return
        viewModelScope.launch {
            recordRepository.updateRecord(current.copy(photoPath = null))
            photoStorage.deletePhoto(current.photoPath)
        }
    }
}
