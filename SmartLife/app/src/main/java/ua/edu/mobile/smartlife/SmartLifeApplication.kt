package ua.edu.mobile.smartlife

import android.app.Application
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ua.edu.mobile.smartlife.di.AppContainer

/**
 * Клас Application створюється ОДИН раз при старті процесу — раніше за будь-яку Activity.
 * Тому саме тут зручно тримати контейнер залежностей.
 */
class SmartLifeApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Канали сповіщень треба створити до показу першого сповіщення
        container.notificationHelper.createChannels()
        // Практичне завдання 5.7: щоденний підсумок о 21:00 (KEEP — без дублікатів при кожному запуску)
        container.reminderScheduler.scheduleDailySummary()
        // Практичне завдання 5.7: старі відкриті нотатки в базі один раз шифруємо у фоні
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { container.encryptPlainNotes() }
                .onFailure { Log.e("SmartLifeApplication", "Не вдалося зашифрувати нотатки", it) }
        }
    }
}
