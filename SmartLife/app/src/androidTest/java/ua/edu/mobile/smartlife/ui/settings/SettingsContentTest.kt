package ua.edu.mobile.smartlife.ui.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ua.edu.mobile.smartlife.data.settings.ThemeMode
import ua.edu.mobile.smartlife.data.settings.UserSettings
import ua.edu.mobile.smartlife.ui.theme.SmartLifeTheme

/**
 * Практичне завдання 6.5: UI-тест екрана налаштувань.
 * Тестуємо stateless-частину SettingsContent: дані й обробники передаємо напряму,
 * тому не потрібні ні DataStore, ні WorkManager, ні ViewModel.
 */
@RunWith(AndroidJUnit4::class)
class SettingsContentTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val settings = UserSettings(userName = "Олена", themeMode = ThemeMode.LIGHT, waterGoalLiters = 2.5)

    /** Показує екран налаштувань; обробники за замовчуванням нічого не роблять. */
    private fun setSettingsContent(
        settings: UserSettings? = this.settings,
        onBack: () -> Unit = {},
        onSaveName: (String) -> Unit = {},
        onThemeChange: (ThemeMode) -> Unit = {}
    ) {
        composeTestRule.setContent {
            SmartLifeTheme {
                SettingsContent(
                    settings = settings,
                    reminderStatus = null,
                    onRemindersChange = { _, _ -> },
                    onRunReminderNow = {},
                    onBack = onBack,
                    onSaveName = onSaveName,
                    onThemeChange = onThemeChange,
                    onWaterGoalChange = {},
                    onTestNotification = {}
                )
            }
        }
    }

    @Test
    fun whileSettingsLoad_formIsHidden() {
        setSettingsContent(settings = null) // DataStore ще читає файл

        composeTestRule.onNodeWithText("Налаштування").assertIsDisplayed()
        composeTestRule.onNodeWithTag("userName").assertDoesNotExist()
        composeTestRule.onNodeWithText("Тема оформлення").assertDoesNotExist()
    }

    @Test
    fun currentSettingsAreDisplayed() {
        setSettingsContent()

        composeTestRule.onNodeWithText("Олена").assertIsDisplayed()
        composeTestRule.onNodeWithText("Світла").performScrollTo().assertIsSelected()
        composeTestRule.onNodeWithText("Темна").assertIsNotSelected()
        // Той самий формат, що й на екрані: десятковий роздільник залежить від мови пристрою
        composeTestRule.onNodeWithText("Денна ціль води: ${"%.2f".format(2.5)} л")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun saveNameButton_enabledOnlyForNewName() {
        var savedName: String? = null
        setSettingsContent(onSaveName = { savedName = it })

        // Ім'я не змінилося — зберігати нічого
        composeTestRule.onNodeWithText("Зберегти ім'я").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("userName").performTextClearance()
        composeTestRule.onNodeWithText("Зберегти ім'я").assertIsNotEnabled() // порожнє ім'я

        composeTestRule.onNodeWithTag("userName").performTextInput("Emily")
        composeTestRule.onNodeWithText("Зберегти ім'я").assertIsEnabled().performClick()

        assertEquals("Emily", savedName)
    }

    @Test
    fun choosingThemeCallsCallback() {
        var chosen: ThemeMode? = null
        setSettingsContent(onThemeChange = { chosen = it })

        composeTestRule.onNodeWithText("Темна").performScrollTo().performClick()

        assertEquals(ThemeMode.DARK, chosen)
    }

    @Test
    fun backButtonCallsCallback() {
        var backClicked = false
        setSettingsContent(onBack = { backClicked = true })

        composeTestRule.onNodeWithContentDescription("Назад").performClick()

        assertTrue(backClicked)
    }
}
