package ua.edu.mobile.smartlife.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ua.edu.mobile.smartlife.SmartLifeApplication

/**
 * Практичне завдання 5.7: повторне нагадування після «Нагадати пізніше».
 * Запускається один раз через 10 хвилин після натискання кнопки (setInitialDelay).
 */
class SnoozedReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as SmartLifeApplication).container
        container.notificationHelper.showWaterReminder("Ви просили нагадати: час випити склянку води 💧")
        return Result.success()
    }
}
