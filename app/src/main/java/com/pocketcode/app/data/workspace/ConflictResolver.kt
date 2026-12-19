package com.pocketcode.app.data.workspace

/** Local file state for one path relative to the last synced base snapshot. */
enum class LocalState {
    /** No unsaved editor buffer and no pending SAF operation. */
    CLEAN,

    /** Editor buffer has unsaved changes (autosave still pending or buffer dirty). */
    DIRTY,

    /** Mirror write done, SAF push queued / in flight / failed. */
    PENDING_PUSH,

    /** Mirror file deleted locally and SAF delete still pending. */
    PENDING_DELETE,

    /** File was renamed/moved locally and the SAF move is pending. */
    MOVED,
}

/** Remote (SAF provider) state compared to the base snapshot. */
enum class RemoteState {
    UNCHANGED,
    MODIFIED,
    DELETED,
    UNREACHABLE,
}

/** Choices offered in the conflict dialog (docs/NATIVE_MIGRATION.md §3.6). */
enum class ConflictResolution {
    KEEP_MINE,
    USE_EXTERNAL,
    SAVE_BOTH,
    CANCEL,
    DELETE_ANYWAY,
    APPLY_MOVE,
    CANCEL_MOVE,
}

data class ConflictOption(val resolution: ConflictResolution, val label: String)

sealed interface ConflictDecision {
    /** Local state is authoritative for now; nothing to pull or ask. */
    data object Nothing : ConflictDecision

    /** Pull remote content into mirror and reload open clean buffers. */
    data object PullRemote : ConflictDecision

    /** Remote deletion wins: delete mirror file, close tab with a notice. */
    data object DeleteLocal : ConflictDecision

    /** Show the conflict prompt with the given options. */
    data class Conflict(val options: List<ConflictOption>) : ConflictDecision

    /** Provider unreachable or permission revoked: show Reopen / Retry banner. */
    data object ProviderError : ConflictDecision
}

/**
 * Pure conflict-matrix resolver. The matrix is the table in
 * docs/NATIVE_MIGRATION.md §3.6 plus explicit handling for local-dirty vs
 * remote-deleted and moved-file conflicts.
 */
object ConflictResolver {
    fun decide(local: LocalState, remote: RemoteState): ConflictDecision {
        if (remote == RemoteState.UNREACHABLE) return ConflictDecision.ProviderError
        return when (local) {
            LocalState.CLEAN -> when (remote) {
                RemoteState.UNCHANGED -> ConflictDecision.Nothing
                RemoteState.MODIFIED -> ConflictDecision.PullRemote
                RemoteState.DELETED -> ConflictDecision.DeleteLocal
                RemoteState.UNREACHABLE -> ConflictDecision.ProviderError
            }
            LocalState.DIRTY, LocalState.PENDING_PUSH -> when (remote) {
                RemoteState.UNCHANGED -> ConflictDecision.Nothing
                RemoteState.MODIFIED -> ConflictDecision.Conflict(
                    listOf(
                        ConflictOption(ConflictResolution.KEEP_MINE, "Keep mine"),
                        ConflictOption(ConflictResolution.USE_EXTERNAL, "Use external"),
                        ConflictOption(ConflictResolution.SAVE_BOTH, "Save both"),
                        ConflictOption(ConflictResolution.CANCEL, "Cancel"),
                    ),
                )
                RemoteState.DELETED -> ConflictDecision.Conflict(
                    listOf(
                        ConflictOption(ConflictResolution.KEEP_MINE, "Keep mine (recreate remote)"),
                        ConflictOption(ConflictResolution.USE_EXTERNAL, "Accept deletion"),
                        ConflictOption(ConflictResolution.SAVE_BOTH, "Save copy as new file"),
                        ConflictOption(ConflictResolution.CANCEL, "Cancel"),
                    ),
                )
                RemoteState.UNREACHABLE -> ConflictDecision.ProviderError
            }
            LocalState.PENDING_DELETE -> when (remote) {
                RemoteState.UNCHANGED -> ConflictDecision.Nothing
                RemoteState.DELETED -> ConflictDecision.Nothing
                RemoteState.MODIFIED -> ConflictDecision.Conflict(
                    listOf(
                        ConflictOption(ConflictResolution.DELETE_ANYWAY, "Delete anyway"),
                        ConflictOption(ConflictResolution.USE_EXTERNAL, "Keep external"),
                        ConflictOption(ConflictResolution.SAVE_BOTH, "Save both"),
                        ConflictOption(ConflictResolution.CANCEL, "Cancel"),
                    ),
                )
                RemoteState.UNREACHABLE -> ConflictDecision.ProviderError
            }
            LocalState.MOVED -> when (remote) {
                RemoteState.UNCHANGED -> ConflictDecision.Nothing
                RemoteState.MODIFIED, RemoteState.DELETED -> ConflictDecision.Conflict(
                    listOf(
                        ConflictOption(ConflictResolution.APPLY_MOVE, "Apply move (keep both)"),
                        ConflictOption(ConflictResolution.CANCEL_MOVE, "Keep remote and cancel move"),
                    ),
                )
                RemoteState.UNREACHABLE -> ConflictDecision.ProviderError
            }
        }
    }

    /** Name used for "Save both": `name (conflict).ext` (web convention). */
    fun conflictCopyPath(path: String): String {
        val slash = path.lastIndexOf('/')
        val dir = if (slash >= 0) path.substring(0, slash + 1) else ""
        val base = path.substring(slash + 1)
        val dot = base.lastIndexOf('.')
        return if (dot > 0) {
            dir + base.substring(0, dot) + " (conflict)" + base.substring(dot)
        } else {
            dir + base + " (conflict)"
        }
    }
}
