package ua.edu.mobile.smartlife.work

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import ua.edu.mobile.smartlife.SmartLifeApplication
import ua.edu.mobile.smartlife.data.model.DailySummary
import ua.edu.mobile.smartlife.data.model.toDailySummary
import java.util.Locale

/**
 * Практичне завдання 5.7: щодня о 21:00 показує підсумок дня — вода, пульс, сон.
 * Час першого запуску задає setInitialDelay у ReminderScheduler.scheduleDailySummary().
 */
class DailySummaryWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as SmartLifeApplication).container
        return try {
            val records = container.recordRepository.observeRecords().first()
            val goal = container.settingsRepository.settings.first().waterGoalLiters
            val text = dailySummaryText(records.toDailySummary(), goal)
            Log.d(TAG, text)
            container.notificationHelper.showDailySummary(text)
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Помилка підсумку дня", e)
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val TAG = "DailySummaryWorker"

        /** Текст підсумку; окрема функція без Android — її перевіряють unit-тести. */
        fun dailySummaryText(summary: DailySummary, waterGoalLiters: Double): String {
            fun format(value: Double, digits: Int) = String.format(Locale.US, "%.${digits}f", value)
            val water = "Вода: ${format(summary.waterLiters, 2)} з ${format(waterGoalLiters, 1)} л"
            val pulse = "Пульс: " + (summary.lastPulse?.let { "${it.toInt()} уд/хв" } ?: "немає записів")
            val sleep = "Сон: " + (summary.lastSleep?.let { "${format(it, 1)} год" } ?: "немає записів")
            return listOf(water, pulse, sleep).joinToString("\n")
        }
    }
}
