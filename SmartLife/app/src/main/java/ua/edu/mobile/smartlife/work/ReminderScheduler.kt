package ua.edu.mobile.smartlife.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/** Стан періодичної задачі для відображення в UI. */
data class ReminderStatus(
    val state: WorkInfo.State?,        // ENQUEUED, RUNNING, CANCELLED, ...
    val nextRunAt: Long?               // коли WorkManager планує наступний запуск
)

/** Планування та скасування фонових нагадувань через WorkManager. */
class ReminderScheduler(context: Context) {

    private val workManager = WorkManager.getInstance(context)

    /**
     * Періодична задача. Мінімальний інтервал, дозволений Android, — 15 хвилин.
     * enqueueUniquePeriodicWork гарантує, що задача з таким ім'ям існує лише в одному екземплярі.
     */
    fun schedule(intervalMinutes: Long) {
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true) // не турбуємо, коли батарея майже розряджена
            .build()
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(intervalMinutes, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .addTag(ReminderWorker.TAG)
            .build()
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE, // якщо вже є — оновити параметри
            request
        )
    }

    fun cancel() {
        workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
    }

    /** Одноразовий запуск тієї ж задачі — зручно для перевірки, не чекаючи 15 хвилин. */
    fun runOnceNow() {
        workManager.enqueue(OneTimeWorkRequestBuilder<ReminderWorker>().build())
    }

    /** Стан задачі як Flow: UI оновлюється сам, коли WorkManager змінює стан. */
    fun observeStatus(): Flow<ReminderStatus> =
        workManager.getWorkInfosForUniqueWorkFlow(UNIQUE_WORK_NAME).map { infos ->
            val info = infos.firstOrNull()
            ReminderStatus(
                state = info?.state,
                nextRunAt = info?.nextScheduleTimeMillis?.takeIf { it != Long.MAX_VALUE }
            )
        }

    // ----- Практичне завдання 5.7 -----

    /**
     * «Нагадати пізніше»: одноразова задача з затримкою. REPLACE — якщо користувач натиснув
     * кнопку ще раз, відлік 10 хвилин почнеться заново, а не з'явиться друге нагадування.
     */
    fun snooze(minutes: Long = SNOOZE_MINUTES) {
        val request = OneTimeWorkRequestBuilder<SnoozedReminderWorker>()
            .setInitialDelay(minutes, TimeUnit.MINUTES)
            .build()
        workManager.enqueueUniqueWork(SNOOZE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    /**
     * Щоденний підсумок о 21:00. Періодична задача з інтервалом 24 год стартує після
     * початкової затримки до найближчих 21:00. KEEP — під час кожного запуску застосунку
     * не перезапускаємо вже заплановану задачу (інакше вона зсувалася б щодня).
     */
    fun scheduleDailySummary(now: LocalDateTime = LocalDateTime.now()) {
        val request = PeriodicWorkRequestBuilder<DailySummaryWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayUntil(now, SUMMARY_TIME).toMillis(), TimeUnit.MILLISECONDS)
            .addTag(DailySummaryWorker.TAG)
            .build()
        workManager.enqueueUniquePeriodicWork(SUMMARY_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** Одноразовий підсумок зараз — для перевірки, не чекаючи 21:00. */
    fun runDailySummaryNow() {
        workManager.enqueue(OneTimeWorkRequestBuilder<DailySummaryWorker>().build())
    }

    fun observeDailySummaryStatus(): Flow<ReminderStatus> =
        workManager.getWorkInfosForUniqueWorkFlow(SUMMARY_WORK_NAME).map { infos ->
            val info = infos.firstOrNull()
            ReminderStatus(info?.state, info?.nextScheduleTimeMillis?.takeIf { it != Long.MAX_VALUE })
        }

    companion object {
        const val UNIQUE_WORK_NAME = "water_reminder"
        const val SNOOZE_WORK_NAME = "water_reminder_snooze"
        const val SUMMARY_WORK_NAME = "daily_summary"
        const val SNOOZE_MINUTES = 10L
        val SUMMARY_TIME: LocalTime = LocalTime.of(21, 0)

        /**
         * Скільки чекати до найближчого моменту [time]: сьогодні, якщо цей час ще не настав,
         * інакше — завтра. Приклади: о 18:30 → 2 год 30 хв; о 21:00 або 22:15 → до 21:00 завтра.
         */
        fun delayUntil(now: LocalDateTime, time: LocalTime): Duration {
            var next = now.toLocalDate().atTime(time)
            if (!next.isAfter(now)) next = next.plusDays(1)
            return Duration.between(now, next)
        }
    }
}
