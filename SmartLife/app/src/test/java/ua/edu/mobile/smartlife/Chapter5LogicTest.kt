package ua.edu.mobile.smartlife

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.edu.mobile.smartlife.data.model.DailySummary
import ua.edu.mobile.smartlife.data.security.NoteEncryption
import ua.edu.mobile.smartlife.data.security.TextCipher
import ua.edu.mobile.smartlife.work.DailySummaryWorker
import ua.edu.mobile.smartlife.work.ReminderScheduler
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

/** Unit-тести чистої логіки практичних завдань розділу 5 (без Android-пристрою). */
class Chapter5LogicTest {

    // ----- Фонові задачі: початкова затримка до 21:00 -----

    private val nine = LocalTime.of(21, 0)

    @Test
    fun delayUntil_laterToday() {
        val now = LocalDateTime.of(2026, 12, 3, 18, 30)
        assertEquals(Duration.ofMinutes(150), ReminderScheduler.delayUntil(now, nine))
    }

    @Test
    fun delayUntil_exactlyAtTime_waitsFullDay() {
        val now = LocalDateTime.of(2026, 12, 3, 21, 0)
        assertEquals(Duration.ofHours(24), ReminderScheduler.delayUntil(now, nine))
    }

    @Test
    fun delayUntil_afterTime_movesToTomorrow() {
        val now = LocalDateTime.of(2026, 12, 3, 22, 15)
        assertEquals(Duration.ofHours(22).plusMinutes(45), ReminderScheduler.delayUntil(now, nine))
    }

    @Test
    fun delayUntil_secondsBefore() {
        val now = LocalDateTime.of(2026, 12, 31, 20, 59, 30)
        assertEquals(Duration.ofSeconds(30), ReminderScheduler.delayUntil(now, nine))
    }

    // ----- Фонові задачі: текст підсумку дня -----

    @Test
    fun dailySummaryText_showsWaterPulseAndSleep() {
        val text = DailySummaryWorker.dailySummaryText(
            DailySummary(waterLiters = 1.25, lastPulse = 72.0, lastSleep = 7.5), waterGoalLiters = 2.0
        )
        assertEquals("Вода: 1.25 з 2.0 л\nПульс: 72 уд/хв\nСон: 7.5 год", text)
    }

    @Test
    fun dailySummaryText_withoutRecords() {
        val text = DailySummaryWorker.dailySummaryText(DailySummary(), waterGoalLiters = 2.0)
        assertEquals("Вода: 0.00 з 2.0 л\nПульс: немає записів\nСон: немає записів", text)
    }

    // ----- Безпека: шифрування нотаток -----

    /** Заглушка замість Android Keystore: «шифрує» перевертанням рядка. */
    private val fakeCipher = object : TextCipher {
        override fun encrypt(plainText: String) = "#" + plainText.reversed()
        override fun decrypt(encoded: String) =
            if (encoded.startsWith("#")) encoded.drop(1).reversed() else null
    }

    @Test
    fun encryptedNote_isNotReadableAndDecryptsBack() {
        val stored = NoteEncryption.encrypt("Після пробіжки", fakeCipher)

        assertTrue(stored.startsWith(NoteEncryption.PREFIX))
        assertFalse(stored.contains("Після пробіжки"))
        assertEquals("Після пробіжки", NoteEncryption.decrypt(stored, fakeCipher))
    }

    @Test
    fun emptyNote_staysEmpty() {
        assertEquals("", NoteEncryption.encrypt("", fakeCipher))
        assertEquals("", NoteEncryption.decrypt("", fakeCipher))
    }

    @Test
    fun legacyPlainNote_isReturnedAsIs() {
        // Нотатка, збережена до появи шифрування
        assertFalse(NoteEncryption.isEncrypted("Ранкове зважування"))
        assertEquals("Ранкове зважування", NoteEncryption.decrypt("Ранкове зважування", fakeCipher))
    }

    @Test
    fun corruptedNote_showsExplanation() {
        val corrupted = NoteEncryption.PREFIX + "пошкоджені дані"
        assertEquals(NoteEncryption.UNREADABLE, NoteEncryption.decrypt(corrupted, fakeCipher))
    }
}
