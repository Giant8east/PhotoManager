package com.giant8east.photomanager.data.album

import com.giant8east.photomanager.data.scan.WalkedDirectory
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class IncrementalSyncPlannerTest {

    @Test
    fun unchangedKnownAlbumIsSkippedWithoutEnqueuing() = runBlocking {
        val snapshots = mapOf("/root/albumA" to "2026-12-01T10:00:00Z")
        val action = IncrementalSyncPlanner.decide(
            walked = WalkedDirectory("/root/albumA", hasImageEntries = true),
            existingSnapshots = snapshots,
            readModifiedAt = { "2026-12-01T10:00:00Z" }
        )
        assertEquals(DirectorySyncAction.SKIP, action)
    }

    @Test
    fun modifiedKnownAlbumTriggersScan() = runBlocking {
        val snapshots = mapOf("/root/albumA" to "2026-12-01T10:00:00Z")
        val action = IncrementalSyncPlanner.decide(
            walked = WalkedDirectory("/root/albumA", hasImageEntries = true),
            existingSnapshots = snapshots,
            readModifiedAt = { "2026-12-19T12:00:00Z" }
        )
        assertEquals(DirectorySyncAction.ENQUEUE_SCAN, action)
    }

    @Test
    fun brandNewAlbumWithImagesTriggersScanWithoutReadingMtime() = runBlocking {
        val mtimeReads = AtomicInteger(0)
        val action = IncrementalSyncPlanner.decide(
            walked = WalkedDirectory("/root/newAlbum", hasImageEntries = true),
            existingSnapshots = emptyMap(),
            readModifiedAt = {
                mtimeReads.incrementAndGet()
                "2026-12-19T12:00:00Z"
            }
        )
        assertEquals(DirectorySyncAction.ENQUEUE_SCAN, action)
        assertEquals(0, mtimeReads.get())
    }

    @Test
    fun pureContainerDirectoryIsSkippedWithoutReadingMtime() = runBlocking {
        val mtimeReads = AtomicInteger(0)
        val action = IncrementalSyncPlanner.decide(
            walked = WalkedDirectory("/root/ShaftImages-AI", hasImageEntries = false),
            existingSnapshots = mapOf("/root/ShaftImages-AI/subAlbum" to "2026-12-01T10:00:00Z"),
            readModifiedAt = {
                mtimeReads.incrementAndGet()
                "2026-12-19T12:00:00Z"
            }
        )
        assertEquals(DirectorySyncAction.SKIP, action)
        assertEquals(0, mtimeReads.get())
    }

    @Test
    fun knownAlbumEmptiedOfImagesMustTriggerScanToRemoveRecord() = runBlocking {
        val snapshots = mapOf("/root/emptiedAlbum" to "2026-12-01T10:00:00Z")
        val action = IncrementalSyncPlanner.decide(
            walked = WalkedDirectory("/root/emptiedAlbum", hasImageEntries = false),
            existingSnapshots = snapshots,
            readModifiedAt = { error("Should enqueue immediately without reading mtime") }
        )
        assertEquals(DirectorySyncAction.ENQUEUE_SCAN, action)
    }

    @Test
    fun vanishedPathsKeepSkippedAlbumsAndProtectAgainstEmptyTraversal() {
        val existing = listOf("/root/kept", "/root/deleted")
        assertEquals(
            listOf("/root/deleted"),
            IncrementalSyncPlanner.findVanishedPaths(existing, setOf("/root", "/root/kept"))
        )
        // 空遍历快照绝不清理任何记录，防止根目录不可读时误删
        assertEquals(
            emptyList<String>(),
            IncrementalSyncPlanner.findVanishedPaths(existing, emptySet())
        )
    }
}
