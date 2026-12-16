package ua.edu.mobile.smartlife

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.edu.mobile.smartlife.data.model.RecordType
import ua.edu.mobile.smartlife.data.repository.InMemoryRecordRepository
import ua.edu.mobile.smartlife.location.LocationData
import ua.edu.mobile.smartlife.location.LocationSource
import ua.edu.mobile.smartlife.notifications.HealthAlerts
import ua.edu.mobile.smartlife.ui.records.RecordsViewModel

/** Без GPS: записи зберігаються без координат. */
private object NoLocation : LocationSource {
    override suspend fun getLastLocation(): LocationData? = null
}

/** Без сповіщень: попередження про пульс у цих тестах не перевіряються. */
private object NoAlerts : HealthAlerts {
    override fun showHighPulseAlert(bpm: Int) = Unit
}

/** Фільтр за типом (завдання 2.6) і пошук за нотаткою (завдання 3.6) у RecordsViewModel. */
@OptIn(ExperimentalCoroutinesApi::class)
class RecordsFilterTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun selectType_filtersRecords_andNullShowsAll() = runTest(dispatcher) {
        val viewModel = RecordsViewModel(InMemoryRecordRepository(TestData.records), NoLocation, NoAlerts)
        backgroundScope.launch { viewModel.records.collect {} } // підписка для WhileSubscribed

        viewModel.selectType(RecordType.WATER)
        assertEquals(RecordType.WATER, viewModel.selectedType.value)
        assertEquals(TestData.records.count { it.type == RecordType.WATER }, viewModel.records.value.size)
        assertTrue(viewModel.records.value.all { it.type == RecordType.WATER })

        viewModel.selectType(null)
        assertEquals(TestData.records.size, viewModel.records.value.size)
    }

    @Test
    fun query_searchesByNote_andCombinesWithType() = runTest(dispatcher) {
        val viewModel = RecordsViewModel(InMemoryRecordRepository(TestData.records), NoLocation, NoAlerts)
        backgroundScope.launch { viewModel.records.collect {} }

        // «день» є лише в нотатці запису настрою «Гарний день»
        viewModel.onQueryChange("день")
        assertEquals(listOf(RecordType.MOOD), viewModel.records.value.map { it.type })

        // той самий пошук разом з фільтром «Вода» — нічого
        viewModel.selectType(RecordType.WATER)
        assertTrue(viewModel.records.value.isEmpty())

        // очистили пошук — лишився тільки фільтр за типом
        viewModel.onQueryChange("")
        assertTrue(viewModel.records.value.all { it.type == RecordType.WATER })
        assertEquals(TestData.records.count { it.type == RecordType.WATER }, viewModel.records.value.size)
    }
}
