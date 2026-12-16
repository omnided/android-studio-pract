package ua.edu.mobile.smartlife.ui.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Практичне завдання 6.5: unit-тести перевірки форми реєстрації RegisterViewModel.validate().
 * validate() — чиста функція без Android, тож тести виконуються на JVM за мілісекунди.
 */
class RegisterValidationTest {

    /** Правильно заповнена форма: у кожному тесті змінюємо лише одне поле. */
    private val valid = RegisterForm(
        firstName = "Olena",
        lastName = "Koval",
        username = "olenak",
        email = "olena@example.com",
        password = "secret2026"
    )

    @Test
    fun `empty form - error for every required field`() {
        val errors = RegisterViewModel.validate(RegisterForm())

        assertEquals(setOf("firstName", "username", "email", "password"), errors.keys)
        assertEquals("Введіть ім'я", errors["firstName"])
        assertEquals("Щонайменше 3 символи", errors["username"])
        assertEquals("Некоректна електронна пошта", errors["email"])
        assertEquals("Щонайменше 8 символів", errors["password"])
    }

    @Test
    fun `fields of spaces only count as empty`() {
        val errors = RegisterViewModel.validate(valid.copy(firstName = "   ", username = "  ol  "))

        assertEquals(setOf("firstName", "username"), errors.keys)
    }

    @Test
    fun `last name is optional`() {
        assertTrue(RegisterViewModel.validate(valid.copy(lastName = "")).isEmpty())
    }

    @Test
    fun `incorrect emails are rejected`() {
        val incorrect = listOf(
            "olena",                // немає @
            "olena@",               // немає домену
            "@example.com",         // немає імені до @
            "olena@example",        // немає доменної зони
            "olena@@example.com",   // два символи @
            "olena@mail..com",      // дві крапки поспіль
            "olena koval@mail.com"  // пробіл усередині адреси
        )
        incorrect.forEach { email ->
            val errors = RegisterViewModel.validate(valid.copy(email = email))
            assertEquals("email «$email»", setOf("email"), errors.keys)
            assertEquals("Некоректна електронна пошта", errors["email"])
        }
    }

    @Test
    fun `correct emails pass, spaces around are trimmed`() {
        listOf("olena@example.com", "olena.koval+test@mail.example.com.ua", "  olena@example.com  ")
            .forEach { email ->
                assertFalse("email «$email»", "email" in RegisterViewModel.validate(valid.copy(email = email)))
            }
    }

    @Test
    fun `short password is rejected, 8 characters is enough`() {
        val sevenChars = RegisterViewModel.validate(valid.copy(password = "abcd123"))
        assertEquals("Щонайменше 8 символів", sevenChars["password"])

        val eightChars = RegisterViewModel.validate(valid.copy(password = "abcd1234"))
        assertFalse("password" in eightChars)
    }

    @Test
    fun `password must contain letters and digits`() {
        listOf("onlyletters", "1234567890").forEach { password ->
            val errors = RegisterViewModel.validate(valid.copy(password = password))
            assertEquals("Пароль має містити літери й цифри", errors["password"])
        }
        // Кирилиця — теж літери
        assertTrue(RegisterViewModel.validate(valid.copy(password = "пароль2026")).isEmpty())
    }

    @Test
    fun `correct form has no errors`() {
        assertTrue(RegisterViewModel.validate(valid).isEmpty())
    }
}
