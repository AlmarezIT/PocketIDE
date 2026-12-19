package com.pocketcode.app.data.workspace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Covers the full §3.6 conflict matrix and the option lists shown in the dialog. */
class ConflictResolverTest {

    private fun resolutions(decision: ConflictDecision.Conflict): List<ConflictResolution> =
        decision.options.map { it.resolution }

    private fun assertConflict(
        local: LocalState,
        remote: RemoteState,
        expectedResolutions: List<ConflictResolution>,
    ) {
        val decision = ConflictResolver.decide(local, remote)
        assertTrue("expected Conflict for $local/$remote but was $decision", decision is ConflictDecision.Conflict)
        val conflict = decision as ConflictDecision.Conflict
        assertEquals("resolutions for $local/$remote", expectedResolutions, resolutions(conflict))
        assertTrue(conflict.options.all { it.label.isNotBlank() })
    }

    @Test
    fun cleanLocalMatrix() {
        assertEquals(ConflictDecision.Nothing, ConflictResolver.decide(LocalState.CLEAN, RemoteState.UNCHANGED))
        assertEquals(ConflictDecision.PullRemote, ConflictResolver.decide(LocalState.CLEAN, RemoteState.MODIFIED))
        assertEquals(ConflictDecision.DeleteLocal, ConflictResolver.decide(LocalState.CLEAN, RemoteState.DELETED))
        assertEquals(ConflictDecision.ProviderError, ConflictResolver.decide(LocalState.CLEAN, RemoteState.UNREACHABLE))
    }

    @Test
    fun dirtyLocalMatrix() {
        assertEquals(ConflictDecision.Nothing, ConflictResolver.decide(LocalState.DIRTY, RemoteState.UNCHANGED))
        assertConflict(
            LocalState.DIRTY,
            RemoteState.MODIFIED,
            listOf(
                ConflictResolution.KEEP_MINE,
                ConflictResolution.USE_EXTERNAL,
                ConflictResolution.SAVE_BOTH,
                ConflictResolution.CANCEL,
            ),
        )
        assertConflict(
            LocalState.DIRTY,
            RemoteState.DELETED,
            listOf(
                ConflictResolution.KEEP_MINE,
                ConflictResolution.USE_EXTERNAL,
                ConflictResolution.SAVE_BOTH,
                ConflictResolution.CANCEL,
            ),
        )
        assertEquals(ConflictDecision.ProviderError, ConflictResolver.decide(LocalState.DIRTY, RemoteState.UNREACHABLE))
    }

    @Test
    fun pendingPushBehavesLikeDirty() {
        assertEquals(ConflictDecision.Nothing, ConflictResolver.decide(LocalState.PENDING_PUSH, RemoteState.UNCHANGED))
        assertConflict(
            LocalState.PENDING_PUSH,
            RemoteState.MODIFIED,
            listOf(
                ConflictResolution.KEEP_MINE,
                ConflictResolution.USE_EXTERNAL,
                ConflictResolution.SAVE_BOTH,
                ConflictResolution.CANCEL,
            ),
        )
        assertConflict(
            LocalState.PENDING_PUSH,
            RemoteState.DELETED,
            listOf(
                ConflictResolution.KEEP_MINE,
                ConflictResolution.USE_EXTERNAL,
                ConflictResolution.SAVE_BOTH,
                ConflictResolution.CANCEL,
            ),
        )
        assertEquals(ConflictDecision.ProviderError, ConflictResolver.decide(LocalState.PENDING_PUSH, RemoteState.UNREACHABLE))
    }

    @Test
    fun pendingDeleteMatrix() {
        assertEquals(ConflictDecision.Nothing, ConflictResolver.decide(LocalState.PENDING_DELETE, RemoteState.UNCHANGED))
        assertEquals(ConflictDecision.Nothing, ConflictResolver.decide(LocalState.PENDING_DELETE, RemoteState.DELETED))
        assertConflict(
            LocalState.PENDING_DELETE,
            RemoteState.MODIFIED,
            listOf(
                ConflictResolution.DELETE_ANYWAY,
                ConflictResolution.USE_EXTERNAL,
                ConflictResolution.SAVE_BOTH,
                ConflictResolution.CANCEL,
            ),
        )
        assertEquals(ConflictDecision.ProviderError, ConflictResolver.decide(LocalState.PENDING_DELETE, RemoteState.UNREACHABLE))
    }

    @Test
    fun movedMatrix() {
        assertEquals(ConflictDecision.Nothing, ConflictResolver.decide(LocalState.MOVED, RemoteState.UNCHANGED))
        assertConflict(
            LocalState.MOVED,
            RemoteState.MODIFIED,
            listOf(ConflictResolution.APPLY_MOVE, ConflictResolution.CANCEL_MOVE),
        )
        assertConflict(
            LocalState.MOVED,
            RemoteState.DELETED,
            listOf(ConflictResolution.APPLY_MOVE, ConflictResolution.CANCEL_MOVE),
        )
        assertEquals(ConflictDecision.ProviderError, ConflictResolver.decide(LocalState.MOVED, RemoteState.UNREACHABLE))
    }

    @Test
    fun remoteUnreachableAlwaysWins() {
        for (local in LocalState.entries) {
            assertEquals(
                "local=$local",
                ConflictDecision.ProviderError,
                ConflictResolver.decide(local, RemoteState.UNREACHABLE),
            )
        }
    }

    @Test
    fun conflictOptionLabelsAreSpecific() {
        val modified = ConflictResolver.decide(LocalState.DIRTY, RemoteState.MODIFIED) as ConflictDecision.Conflict
        assertEquals(
            listOf("Keep mine", "Use external", "Save both", "Cancel"),
            modified.options.map { it.label },
        )
        val deleted = ConflictResolver.decide(LocalState.PENDING_PUSH, RemoteState.DELETED) as ConflictDecision.Conflict
        assertEquals(
            listOf("Keep mine (recreate remote)", "Accept deletion", "Save copy as new file", "Cancel"),
            deleted.options.map { it.label },
        )
        val pendingDelete = ConflictResolver.decide(LocalState.PENDING_DELETE, RemoteState.MODIFIED) as ConflictDecision.Conflict
        assertEquals("Delete anyway", pendingDelete.options.first().label)
        val moved = ConflictResolver.decide(LocalState.MOVED, RemoteState.MODIFIED) as ConflictDecision.Conflict
        assertEquals(listOf("Apply move (keep both)", "Keep remote and cancel move"), moved.options.map { it.label })
    }

    @Test
    fun conflictCopyPathMatchesWebConvention() {
        assertEquals("a (conflict).txt", ConflictResolver.conflictCopyPath("a.txt"))
        assertEquals("dir/a (conflict).txt", ConflictResolver.conflictCopyPath("dir/a.txt"))
        assertEquals("a/b (conflict)", ConflictResolver.conflictCopyPath("a/b"))
        assertEquals("dir.v1/a.b (conflict).c", ConflictResolver.conflictCopyPath("dir.v1/a.b.c"))
        assertEquals(".gitignore (conflict)", ConflictResolver.conflictCopyPath(".gitignore"))
        assertNotEquals("dir/a.txt", ConflictResolver.conflictCopyPath("dir/a.txt"))
    }
}
