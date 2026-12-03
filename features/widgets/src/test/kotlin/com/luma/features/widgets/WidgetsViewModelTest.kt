package com.luma.features.widgets

import com.luma.core.common.coroutines.DispatcherProvider
import com.luma.core.database.widgets.WidgetConfiguration
import com.luma.core.database.widgets.WidgetConfigurationRepository
import com.luma.integrations.appwidget.HostedWidgetOptions
import com.luma.integrations.appwidget.HostedWidgetSizing
import com.luma.features.widgets.model.WidgetContent
import com.luma.features.widgets.model.WidgetGeometry
import com.luma.features.widgets.model.WidgetKind
import com.luma.integrations.android.BatterySummary
import com.luma.integrations.android.CalendarEvent
import com.luma.integrations.android.CalendarReader
import com.luma.integrations.media.MediaSessionController
import com.luma.integrations.media.NowPlaying
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class WidgetsViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = kotlinx.coroutines.Dispatchers.setMain(dispatcher)

    @After fun tearDown() = kotlinx.coroutines.Dispatchers.resetMain()

    @Test(timeout = 20_000)
    fun `nothing is read until shown and reads stop when hidden`() = runTest(dispatcher) {
        val batteryReads = AtomicInteger()
        val calendarReads = AtomicInteger()
        val viewModel = viewModel(
            repository = FakeWidgetRepository(listOf(WidgetConfiguration("b", WidgetKind.BATTERY.name, 0, 2, 1, updatedAt = 1L))),
            readBattery = { batteryReads.incrementAndGet(); BatterySummary(50, false, false) },
            calendar = FakeCalendar(calendarReads),
        )
        runCurrent()
        assertEquals("nothing is read while Home is not in front", 0, batteryReads.get())

        viewModel.show()
        runCurrent()
        assertEquals(1, batteryReads.get())
        assertTrue(viewModel.state.value.active)
        assertEquals(50, (viewModel.state.value.content["b"] as WidgetContent.Battery).summary.level)

        viewModel.hide()
        runCurrent()
        assertFalse(viewModel.state.value.active)
        val media = FakeMedia()
        val withMedia = viewModel(media = media)
        withMedia.show()
        runCurrent()
        assertEquals(1, media.listeners.get())
        withMedia.hide()
        assertEquals(0, media.listeners.get())
    }

    @Test(timeout = 20_000)
    fun `calendar widget says when access is missing instead of inventing events`() = runTest(dispatcher) {
        // Content is keyed by the configured widget's id, so the test places a calendar widget first.
        val calendarWidget = listOf(WidgetConfiguration("c", WidgetKind.CALENDAR.name, 0, 2, 1, updatedAt = 1L))
        val denied = viewModel(
            repository = FakeWidgetRepository(calendarWidget),
            calendarAccess = { false },
            calendar = FakeCalendar(AtomicInteger()) { listOf(event("Secret")) },
        )
        denied.show()
        runCurrent()
        val content = denied.state.value.content["c"] as WidgetContent.Calendar
        assertFalse(content.accessGranted)
        assertTrue(content.lines.isEmpty())

        val granted = viewModel(
            repository = FakeWidgetRepository(calendarWidget),
            calendarAccess = { true },
            calendar = FakeCalendar(AtomicInteger()) { listOf(event("Standup")) },
        )
        granted.show()
        runCurrent()
        val lines = (granted.state.value.content["c"] as WidgetContent.Calendar).lines
        assertEquals("Standup", lines.single().title)
        // Home goes away: the minute tickers stop, as they do in the app.
        denied.hide()
        granted.hide()
    }

    @Test(timeout = 20_000)
    fun `adding respects the page's cells and removing frees them`() = runTest(dispatcher) {
        val repository = FakeWidgetRepository()
        val viewModel = WidgetsViewModel(
            configurations = repository,
            readBattery = { null },
            calendar = FakeCalendar(AtomicInteger()),
            calendarAccess = { false },
            media = null,
            is24Hour = { true },
            dispatchers = TestDispatchers(dispatcher),
            zone = { ZoneId.of("UTC") },
            locale = { Locale.ENGLISH },
            newId = { "w${repository.saved.size + 1}" },
        )
        runCurrent()

        viewModel.add(WidgetKind.CLOCK, page = 0)
        runCurrent()
        viewModel.add(WidgetKind.BATTERY, page = 0)
        runCurrent()
        assertEquals(2, repository.saved.size)
        assertNull(viewModel.state.value.notice)

        viewModel.add(WidgetKind.CLOCK, page = 0) // 2 + 2 > 4 cells
        runCurrent()
        assertEquals(2, repository.saved.size)
        assertNotNull(viewModel.state.value.notice)

        viewModel.remove(repository.saved.first().id)
        runCurrent()
        assertEquals(1, repository.saved.size)
        assertTrue(repository.deleted.contains("w1"))
    }

    @Test(timeout = 20_000)
    fun `a hosted widget takes the whole row, is refused when the row is used, and reports it`() = runTest(dispatcher) {
        val repository = FakeWidgetRepository()
        val viewModel = WidgetsViewModel(
            configurations = repository,
            readBattery = { null },
            calendar = FakeCalendar(AtomicInteger()),
            calendarAccess = { false },
            media = null,
            is24Hour = { true },
            dispatchers = TestDispatchers(dispatcher),
            newId = { "id" },
        )
        runCurrent()

        viewModel.add(WidgetKind.CLOCK, page = 1)
        runCurrent()

        val hosted = WidgetConfiguration(
            id = "appwidget:7",
            kind = HostedWidgetOptions.KIND,
            page = 1,
            widthCells = HostedWidgetSizing.FULL_WIDTH_CELLS,
            heightCells = HostedWidgetSizing.HEIGHT_CELLS,
            options = HostedWidgetOptions.encode(7, "com.weather/.Today", "Today", "Weather"),
        )
        assertFalse(viewModel.place(hosted)) // 2 + 4 > 4 cells: the caller must release the Android id
        assertNotNull(viewModel.state.value.notice)
        assertEquals(1, repository.saved.size)

        viewModel.remove(repository.saved.first().id)
        runCurrent()
        assertTrue(viewModel.place(hosted))
        runCurrent()
        val stored = repository.saved.single()
        assertEquals("appwidget:7", stored.id)
        assertEquals(HostedWidgetOptions.KIND, stored.kind)
        assertEquals("com.weather/.Today", HostedWidgetOptions.decode(stored.kind, stored.options)!!.provider)
    }

    @Test(timeout = 20_000)
    fun `widening is refused when the page would overflow`() = runTest(dispatcher) {
        val repository = FakeWidgetRepository(
            listOf(
                WidgetConfiguration("a", WidgetKind.CLOCK.name, 0, 2, 1, updatedAt = 1L),
                WidgetConfiguration("b", WidgetKind.BATTERY.name, 0, 2, 1, updatedAt = 2L),
            ),
        )
        val viewModel = viewModel(repository = repository)
        runCurrent()

        viewModel.resize("a") // 2 + 4 > 4
        runCurrent()
        assertEquals(2, repository.saved.first { it.id == "a" }.widthCells)
        assertNotNull(viewModel.state.value.notice)

        viewModel.remove("b")
        runCurrent()
        viewModel.consumeNotice()
        viewModel.resize("a")
        runCurrent()
        assertEquals(4, repository.saved.first { it.id == "a" }.widthCells)
        assertNull(viewModel.state.value.notice)
    }

    @Test(timeout = 20_000)
    fun `the minute tick never spins and never waits more than a minute`() {
        assertEquals(1L, WidgetsViewModel.millisUntilNextMinute(59_999L))
        assertEquals(60_000L, WidgetsViewModel.millisUntilNextMinute(0L))
        assertTrue(WidgetsViewModel.millisUntilNextMinute(123_456L) in 1L..60_000L)
    }

    private fun event(title: String) = CalendarEvent(1, title, 1_700_000_000_000L, 1_700_000_000_000L, false, null)

    private fun viewModel(
        repository: WidgetConfigurationRepository = FakeWidgetRepository(),
        readBattery: () -> BatterySummary? = { BatterySummary(50, false, false) },
        calendar: CalendarReader = FakeCalendar(AtomicInteger()),
        calendarAccess: () -> Boolean = { true },
        media: MediaSessionController? = null,
    ) = WidgetsViewModel(
        configurations = repository,
        readBattery = readBattery,
        calendar = calendar,
        calendarAccess = calendarAccess,
        media = media,
        is24Hour = { true },
        dispatchers = TestDispatchers(dispatcher),
        zone = { ZoneId.of("UTC") },
        locale = { Locale.ENGLISH },
        newId = { "id" },
    )
}

private class TestDispatchers(dispatcher: CoroutineDispatcher) : DispatcherProvider {
    override val io = dispatcher
    override val default = dispatcher
    override val main = dispatcher
}

private class FakeWidgetRepository(initial: List<WidgetConfiguration> = emptyList()) : WidgetConfigurationRepository {
    private val flow = MutableStateFlow(initial)
    override val configurations: Flow<List<WidgetConfiguration>> = flow
    val saved = ArrayList<WidgetConfiguration>(initial)
    val deleted = ArrayList<String>()

    override suspend fun upsert(configuration: WidgetConfiguration) {
        saved.removeAll { it.id == configuration.id }
        saved += configuration
        flow.value = saved.toList()
    }

    override suspend fun delete(id: String): Int {
        deleted += id
        val before = saved.size
        saved.removeAll { it.id == id }
        flow.value = saved.toList()
        return before - saved.size
    }
}

private class FakeCalendar(
    private val reads: AtomicInteger,
    private val events: () -> List<CalendarEvent> = { emptyList() },
) : CalendarReader {
    override fun upcomingEvents(nowMillis: Long, horizonMillis: Long, max: Int): List<CalendarEvent> {
        reads.incrementAndGet()
        return events()
    }
}

private class FakeMedia : MediaSessionController {
    val listeners = AtomicInteger()
    override val available: Boolean = true
    override fun nowPlaying(): NowPlaying = NowPlaying("pkg", "Song", "Artist", null, true, null, null)
    override fun toggle(): Boolean = true
    override fun next(): Boolean = true
    override fun previous(): Boolean = true
    override fun addListener(listener: () -> Unit): () -> Unit {
        listeners.incrementAndGet()
        return { listeners.decrementAndGet() }
    }
}
