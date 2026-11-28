package ua.edu.mobile.smartlife.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Головний клас бази даних. Перелічуємо всі таблиці (entities) та версію схеми.
 * Екземпляр створюється в AppContainer через Room.databaseBuilder.
 */
@Database(entities = [RecordEntity::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun recordDao(): RecordDao

    companion object {
        /**
         * Версія 1 → 2: новий стовпець photo_path для фото запису (практичне завдання 4.8).
         * Міграція зберігає вже наявні записи користувача; без неї Room відмовився б відкрити стару базу.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE records ADD COLUMN photo_path TEXT")
            }
        }
    }
}
