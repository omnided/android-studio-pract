package ua.edu.mobile.smartlife.ui.records

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import ua.edu.mobile.smartlife.data.model.RecordType
import ua.edu.mobile.smartlife.ui.AppViewModelProvider
import ua.edu.mobile.smartlife.ui.components.formatDate
import ua.edu.mobile.smartlife.ui.components.formattedValue
import ua.edu.mobile.smartlife.ui.components.icon
import ua.edu.mobile.smartlife.ui.components.shareText
import java.io.File

@Composable
fun RecordDetailsScreen(
    onBack: () -> Unit,
    viewModel: RecordDetailsViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val photoError by viewModel.photoError.collectAsStateWithLifecycle()

    // Практичне завдання 4.8: фото запису — та сама схема, що й для фото профілю.
    // Uri, куди камера запише знімок; rememberSaveable — щоб пережити поворот екрана
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = cameraUri
        if (success && uri != null) viewModel.attachPhoto(uri)
    }
    val cameraPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = viewModel.createCameraUri()
            cameraUri = uri
            takePicture.launch(uri)
        } else {
            viewModel.showPhotoError("Без дозволу на камеру зробити фото неможливо")
        }
    }
    // Photo Picker: дозвіл на читання галереї не потрібен
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.attachPhoto(uri)
    }

    RecordDetailsContent(
        uiState = uiState,
        onUpdate = viewModel::updateRecord,
        onDelete = { viewModel.deleteRecord(onDeleted = onBack) },
        onBack = onBack,
        photoError = photoError,
        onTakePhoto = { cameraPermission.launch(Manifest.permission.CAMERA) },
        onPickPhoto = {
            pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onRemovePhoto = viewModel::removePhoto
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordDetailsContent(
    uiState: RecordDetailsUiState,
    onUpdate: (RecordType, Double, String) -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
    photoError: String? = null,
    onTakePhoto: () -> Unit = {},
    onPickPhoto: () -> Unit = {},
    onRemovePhoto: () -> Unit = {}
) {
    val record = uiState.record
    var showPhotoSheet by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    // Snackbar показується через SnackbarHostState; showSnackbar — suspend, тому потрібна корутина
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showEditDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(record?.let { "Запис №${it.id}" } ?: "Запис") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    if (record != null) {
                        IconButton(onClick = { showEditDialog = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Редагувати")
                        }
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Видалити")
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()) // фото може не вміститися на екрані
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (uiState.isLoading) {
                CircularProgressIndicator()
                return@Column
            }
            if (record == null) {
                Text("Запис не знайдено", style = MaterialTheme.typography.titleMedium)
                return@Column
            }
            ElevatedCard {
                ListItem(
                    leadingContent = { Icon(record.type.icon, contentDescription = null) },
                    headlineContent = { Text(record.type.title) },
                    supportingContent = { Text(formatDate(record.timestamp)) },
                    trailingContent = {
                        Text(record.formattedValue(), style = MaterialTheme.typography.titleLarge)
                    }
                )
            }
            Text("Нотатка", style = MaterialTheme.typography.titleMedium)
            Text(record.note.ifBlank { "—" })
            Text("Місце", style = MaterialTheme.typography.titleMedium)
            Text(
                if (record.latitude != null && record.longitude != null) {
                    "%.5f, %.5f".format(record.latitude, record.longitude)
                } else {
                    "Не визначено"
                }
            )
            // Практичне завдання 4.8: мініатюра прикріпленого фото
            Text("Фото", style = MaterialTheme.typography.titleMedium)
            val photoPath = record.photoPath
            if (photoPath != null) {
                AsyncImage(
                    model = File(photoPath),
                    contentDescription = "Фото запису",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(160.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showPhotoSheet = true }
                )
            } else {
                OutlinedButton(onClick = { showPhotoSheet = true }) {
                    Icon(Icons.Filled.AddAPhoto, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Text("Прикріпити фото", modifier = Modifier.padding(start = ButtonDefaults.IconSpacing))
                }
            }
            photoError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            // Практичне завдання 2.6: «Поділитися» показує Snackbar з текстом запису
            FilledTonalButton(
                onClick = { scope.launch { snackbarHostState.showSnackbar(record.shareText()) } },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Text("Поділитися", modifier = Modifier.padding(start = ButtonDefaults.IconSpacing))
            }
        }
    }

    if (showPhotoSheet && record != null) {
        // Вибір джерела фото: камера або галерея (як для фото профілю)
        ModalBottomSheet(onDismissRequest = { showPhotoSheet = false }) {
            Column(modifier = Modifier.navigationBarsPadding()) {
                Text(
                    "Фото запису",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                ListItem(
                    headlineContent = { Text("Зробити фото") },
                    leadingContent = { Icon(Icons.Filled.CameraAlt, contentDescription = null) },
                    modifier = Modifier.clickable { showPhotoSheet = false; onTakePhoto() }
                )
                ListItem(
                    headlineContent = { Text("Обрати з галереї") },
                    leadingContent = { Icon(Icons.Filled.PhotoLibrary, contentDescription = null) },
                    modifier = Modifier.clickable { showPhotoSheet = false; onPickPhoto() }
                )
                if (record.photoPath != null) {
                    ListItem(
                        headlineContent = { Text("Видалити фото") },
                        leadingContent = { Icon(Icons.Filled.Delete, contentDescription = null) },
                        modifier = Modifier.clickable { showPhotoSheet = false; onRemovePhoto() }
                    )
                }
            }
        }
    }

    if (showEditDialog && record != null) {
        // Той самий діалог, що й для створення, але з початковими значеннями запису
        AddRecordDialog(
            title = "Редагування запису",
            initialType = record.type,
            initialValue = record.value.toString(),
            initialNote = record.note,
            onDismiss = { showEditDialog = false },
            onSave = { type, value, note ->
                onUpdate(type, value, note)
                showEditDialog = false
            }
        )
    }

    if (confirmDelete && record != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Видалити запис?") },
            text = { Text("${record.type.title}: ${record.formattedValue()}. Цю дію не можна скасувати.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text("Видалити") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Скасувати") }
            }
        )
    }
}
