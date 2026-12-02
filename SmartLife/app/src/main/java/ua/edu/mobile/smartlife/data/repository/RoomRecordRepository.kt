package ua.edu.mobile.smartlife.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ua.edu.mobile.smartlife.data.local.RecordDao
import ua.edu.mobile.smartlife.data.local.RecordEntity
import ua.edu.mobile.smartlife.data.local.toEntity
import ua.edu.mobile.smartlife.data.local.toModel
import ua.edu.mobile.smartlife.data.model.HealthRecord
import ua.edu.mobile.smartlife.data.model.RecordType
import ua.edu.mobile.smartlife.data.security.NoteEncryption
import ua.edu.mobile.smartlife.data.security.TextCipher

/**
 * Реалізація репозиторію на базі Room: дані зберігаються між запусками.
 * Нотатки записів зберігаються в базі зашифрованими (практичне завдання 5.7):
 * шифруємо перед записом у DAO і розшифровуємо після читання — решта застосунку бачить звичайний текст.
 */
class RoomRecordRepository(
    private val dao: RecordDao,
    private val cipher: TextCipher
) : RecordRepository {

    override fun observeRecords(): Flow<List<HealthRecord>> =
        dao.observeAll().map { list -> list.map { it.toDecryptedModel() } }

    // Фільтр за типом виконує сама база (запит DAO observeByType)
    override fun observeRecordsByType(type: RecordType): Flow<List<HealthRecord>> =
        dao.observeByType(type.name).map { list -> list.map { it.toDecryptedModel() } }

    /**
     * Пошук за нотаткою. Після шифрування SQL-запит LIKE (searchByNote, завдання 3.6) більше не
     * працює — у базі лише шифротекст. Тому розшифровуємо нотатки й шукаємо в застосунку
     * (заодно без урахування регістру, зокрема для кирилиці).
     */
    override fun searchRecords(query: String): Flow<List<HealthRecord>> =
        observeRecords().map { list -> list.filter { it.note.contains(query, ignoreCase = true) } }

    override fun observeRecord(id: Long): Flow<HealthRecord?> =
        dao.observeById(id).map { it?.toDecryptedModel() }

    override suspend fun addRecord(record: HealthRecord): Long =
        dao.insert(record.copy(id = 0).toEncryptedEntity())

    override suspend fun updateRecord(record: HealthRecord) =
        dao.update(record.toEncryptedEntity())

    override suspend fun deleteRecord(id: Long) =
        dao.deleteById(id)

    /**
     * Одноразово шифрує нотатки, записані до появи шифрування, щоб у базі не лишилося
     * відкритого тексту. Викликається під час запуску застосунку; уже зашифровані пропускає.
     */
    suspend fun encryptPlainNotes() {
        dao.observeAll().first()
            .filter { it.note.isNotEmpty() && !NoteEncryption.isEncrypted(it.note) }
            .forEach { dao.update(it.copy(note = NoteEncryption.encrypt(it.note, cipher))) }
    }

    private fun RecordEntity.toDecryptedModel(): HealthRecord =
        toModel().let { it.copy(note = NoteEncryption.decrypt(it.note, cipher)) }

    private fun HealthRecord.toEncryptedEntity(): RecordEntity =
        toEntity().copy(note = NoteEncryption.encrypt(note, cipher))
}
