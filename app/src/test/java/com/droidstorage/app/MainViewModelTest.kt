package com.droidstorage.app

import com.droidstorage.app.domain.model.DeletionResult
import com.droidstorage.app.domain.model.DuplicateGroup
import com.droidstorage.app.domain.model.DuplicateScanSummary
import com.droidstorage.app.domain.model.RiskLevel
import com.droidstorage.app.domain.model.ScanSnapshot
import com.droidstorage.app.domain.model.SmartSelectStrategy
import com.droidstorage.app.permissions.StoragePermissionState
import com.droidstorage.app.presentation.MainViewModel
import com.droidstorage.app.presentation.UiEvent
import com.droidstorage.app.scanner.StorageScanCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun buildSnapshotWithDuplicates(): ScanSnapshot {
        val f1 = TestFixtures.sampleFile(id = "f1", uri = "uri://f1", name = "movie.mp4", sizeBytes = 80_000_000L, lastModifiedMillis = 1000L)
        val f2 = TestFixtures.sampleFile(id = "f2", uri = "uri://f2", name = "movie_copy1.mp4", sizeBytes = 80_000_000L, lastModifiedMillis = 2000L)
        val f3 = TestFixtures.sampleFile(id = "f3", uri = "uri://f3", name = "movie_copy2.mp4", sizeBytes = 80_000_000L, lastModifiedMillis = 3000L)
        val files = listOf(f1, f2, f3)
        return ScanSnapshot(
            overview = TestFixtures.sampleOverview(indexedBytes = 240_000_000L, indexedCount = 3),
            categories = StorageScanCoordinator.buildCategoryBreakdowns(files),
            files = files,
            duplicates = DuplicateScanSummary(
                groups = listOf(DuplicateGroup("aabbccdd", 80_000_000L, files)),
                candidatesEvaluated = 3,
                filesHashedPartial = 3,
                filesHashedFull = 3,
                unreadableFilesSkipped = 0
            ),
            recommendations = emptyList(),
            scannedAtMillis = 5000L,
            durationMillis = 120L
        )
    }

    @Test
    fun `never deletes files until user explicitly confirms pending dialog`() = runTest {
        val snapshot = buildSnapshotWithDuplicates()
        val repo = FakeStorageRepository(initialSnapshot = snapshot)
        val vm = MainViewModel(repo, initialSdkInt = 35)
        advanceUntilIdle()

        val target = snapshot.files.first()
        vm.requestDeleteSingleFile(target)

        // Pending confirmation staged — repository MUST NOT have been called
        assertNotNull(vm.pendingDeletion.value)
        assertEquals(1, vm.pendingDeletion.value!!.count)
        assertTrue(repo.deleteInvocations.isEmpty())

        // Dismiss cancels deletion cleanly
        vm.dismissPendingDeletion()
        assertNull(vm.pendingDeletion.value)
        assertTrue(repo.deleteInvocations.isEmpty())

        // Re-request and explicitly confirm
        vm.requestDeleteSingleFile(target)
        vm.confirmPendingDeletion()
        advanceUntilIdle()

        assertNull(vm.pendingDeletion.value)
        assertEquals(1, repo.deleteInvocations.size)
        assertEquals(listOf("uri://f1"), repo.deleteInvocations.single().map { it.uri })
        assertEquals(2, repo.latestSnapshot.value!!.files.size)
    }

    @Test
    fun `smartSelectDuplicates always preserves at least one copy for every strategy`() = runTest {
        val repo = FakeStorageRepository(initialSnapshot = buildSnapshotWithDuplicates())
        val vm = MainViewModel(repo, initialSdkInt = 35)
        advanceUntilIdle()

        vm.smartSelectDuplicates(SmartSelectStrategy.KEEP_OLDEST)
        assertEquals(setOf("uri://f2", "uri://f3"), vm.duplicatesState.value.selectedUris)

        vm.smartSelectDuplicates(SmartSelectStrategy.KEEP_NEWEST)
        assertEquals(setOf("uri://f1", "uri://f2"), vm.duplicatesState.value.selectedUris)

        vm.smartSelectDuplicates(SmartSelectStrategy.KEEP_FIRST)
        assertEquals(setOf("uri://f2", "uri://f3"), vm.duplicatesState.value.selectedUris)
    }

    @Test
    fun `escalates risk to HIGH when user manually selects every copy of a duplicate group`() = runTest {
        val repo = FakeStorageRepository(initialSnapshot = buildSnapshotWithDuplicates())
        val vm = MainViewModel(repo, initialSdkInt = 35)
        advanceUntilIdle()

        vm.toggleDuplicateFileSelection("uri://f1")
        vm.toggleDuplicateFileSelection("uri://f2")
        vm.toggleDuplicateFileSelection("uri://f3")
        vm.requestDeleteSelectedDuplicates()

        val pending = vm.pendingDeletion.value
        assertNotNull(pending)
        assertEquals(RiskLevel.HIGH, pending!!.riskLevel)
        assertTrue(pending.riskNotice.contains("EVERY copy"))
    }

    @Test
    fun `emits LaunchSystemDelete event for MediaStore files requiring Android consent`() = runTest {
        val snapshot = buildSnapshotWithDuplicates()
        val repo = FakeStorageRepository(initialSnapshot = snapshot).apply {
            deleteResultFactory = { files ->
                DeletionResult(
                    deletedUris = emptyList(),
                    failedUris = emptyMap(),
                    freedBytes = 0L,
                    requiresSystemConfirmationUris = files.map { it.uri }
                )
            }
        }
        val vm = MainViewModel(repo, initialSdkInt = 35)
        val events = mutableListOf<UiEvent>()
        val collector = launch { vm.events.collect { events.add(it) } }
        advanceUntilIdle()

        vm.requestDeleteSingleFile(snapshot.files[1])
        vm.confirmPendingDeletion()
        advanceUntilIdle()

        val systemEvent = events.filterIsInstance<UiEvent.LaunchSystemDelete>().single()
        assertEquals(listOf("uri://f2"), systemEvent.uris)
        assertEquals(80_000_000L, systemEvent.totalBytes)
        // Before user approves system prompt, file is still present
        assertEquals(3, repo.latestSnapshot.value!!.files.size)

        // Simulate user approving Android MediaStore delete prompt
        vm.onSystemDeleteResult(approved = true, uris = systemEvent.uris, totalBytes = systemEvent.totalBytes)
        advanceUntilIdle()
        assertEquals(2, repo.latestSnapshot.value!!.files.size)

        collector.cancel()
    }

    @Test
    fun `respects denied media permissions during scan`() = runTest {
        val repo = FakeStorageRepository()
        val vm = MainViewModel(repo, initialSdkInt = 36)
        vm.updatePermissionState(StoragePermissionState(sdkInt = 36, userDeniedPreviously = true))
        vm.startScan()
        advanceUntilIdle()

        assertEquals(1, repo.scanCallCount)
        assertEquals(false, repo.lastIncludeMediaStore)
    }

    @Test
    fun `cancels running scan cleanly`() = runTest {
        val repo = FakeStorageRepository()
        val vm = MainViewModel(repo, initialSdkInt = 36)
        vm.cancelScan()
        assertEquals(1, repo.cancelCallCount)
    }
}
