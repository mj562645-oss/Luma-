package com.luma.features.gestures

import com.luma.core.actions.GestureKind
import com.luma.core.database.gestures.GestureBindingRecord
import com.luma.core.database.gestures.GestureBindingRepository
import com.luma.core.permissions.PermissionChecker
import com.luma.core.permissions.PermissionId
import com.luma.core.permissions.PermissionState
import com.luma.core.permissions.PermissionStatus
import com.luma.features.gestures.model.GestureCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GesturesViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `binding a target stores it and the row reflects the permission gate`() = runTest(dispatcher) {
        val repo = FakeRepository()
        val permissions = FakePermissions().apply { granted += PermissionId.CAMERA }
        val viewModel = GesturesViewModel(repo, permissions)
        advanceUntilIdle()

        viewModel.bind(GestureKind.DOUBLE_TAP, GestureCatalog.notifications.id)
        advanceUntilIdle()

        val row = viewModel.state.value.rows.first { it.gesture == GestureKind.DOUBLE_TAP }
        assertEquals(GestureCatalog.notifications, row.target)
        assertEquals(PermissionId.NOTIFICATION_LISTENER, row.missingPermission)
        assertEquals("OpenSettings", repo.saved.single().action)
        assertEquals("NOTIFICATIONS", repo.saved.single().actionArgument)

        permissions.granted += PermissionId.NOTIFICATION_LISTENER
        viewModel.refreshPermissions()
        assertNull(viewModel.state.value.rows.first { it.gesture == GestureKind.DOUBLE_TAP }.missingPermission)
    }

    @Test
    fun `choosing nothing removes the binding`() = runTest(dispatcher) {
        val repo = FakeRepository()
        val viewModel = GesturesViewModel(repo, FakePermissions())
        advanceUntilIdle()

        viewModel.bind(GestureKind.SWIPE_DOWN, GestureCatalog.ambient.id)
        advanceUntilIdle()
        viewModel.bind(GestureKind.SWIPE_DOWN, null)
        advanceUntilIdle()

        assertTrue(repo.removed.contains(GestureKind.SWIPE_DOWN.id))
        assertNull(viewModel.state.value.rows.first { it.gesture == GestureKind.SWIPE_DOWN }.target)
    }
}

private class FakeRepository : GestureBindingRepository {
    private val flow = MutableStateFlow<List<GestureBindingRecord>>(emptyList())
    var saved: List<GestureBindingRecord> = emptyList()
    var removed: List<String> = emptyList()
    override val bindings: Flow<List<GestureBindingRecord>> = flow
    override suspend fun save(record: GestureBindingRecord) {
        saved = saved + record
        flow.value = flow.value.filterNot { it.gesture == record.gesture } + record
    }
    override suspend fun remove(gesture: String) {
        removed = removed + gesture
        flow.value = flow.value.filterNot { it.gesture == gesture }
    }
}

private class FakePermissions : PermissionChecker {
    val granted = mutableSetOf<PermissionId>()
    override fun check(id: PermissionId): PermissionState =
        PermissionState(id = id, status = if (id in granted) PermissionStatus.GRANTED else PermissionStatus.DENIED)
}
