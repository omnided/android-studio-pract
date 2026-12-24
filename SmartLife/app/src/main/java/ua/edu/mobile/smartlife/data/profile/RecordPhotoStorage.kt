package ua.edu.mobile.smartlife.data.profile

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Фото, прикріплені до записів журналу (практичне завдання 4.8).
 * Працює так само, як ProfilePhotoStorage: камера пише у тимчасовий файл через FileProvider,
 * а обране фото копіюється у внутрішню пам'ять (filesDir/records), бо content:// Uri з галереї
 * може стати недоступним після перезапуску застосунку.
 */
/** Операції з фото запису. Інтерфейс дозволяє підставити фейк у unit-тестах RecordDetailsViewModel. */
interface RecordPhotos {
    fun createCameraUri(): Uri
    suspend fun savePhoto(recordId: Long, source: Uri): String
    suspend fun deletePhoto(path: String?)
}

class RecordPhotoStorage(private val context: Context) : RecordPhotos {

    private val dir: File
        get() = File(context.filesDir, "records").apply { mkdirs() }

    /** Порожній файл у cache/images і content:// Uri для системної камери. */
    override fun createCameraUri(): Uri {
        val cacheDir = File(context.cacheDir, "images").apply { mkdirs() }
        val file = File(cacheDir, "record_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /** Копіює зображення у файл запису й повертає шлях до нього. */
    override suspend fun savePhoto(recordId: Long, source: Uri): String = withContext(Dispatchers.IO) {
        // Нове ім'я при кожній зміні — щоб Coil не показав старе фото з кешу
        val target = File(dir, "record_${recordId}_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(source)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Не вдалося прочитати зображення")
        target.absolutePath
    }

    /** Видаляє файл фото (коли фото замінили або видалили разом із записом). */
    override suspend fun deletePhoto(path: String?) {
        withContext(Dispatchers.IO) {
            if (path != null) File(path).takeIf { it.parentFile == dir }?.delete()
        }
    }
}
