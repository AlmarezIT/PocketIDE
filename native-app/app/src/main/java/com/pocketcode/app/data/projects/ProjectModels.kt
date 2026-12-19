package com.pocketcode.app.data.projects

import kotlinx.serialization.Serializable

@Serializable
data class RecentProject(
    val uri: String,
    val name: String,
    val lastOpened: Long = 0L,
)

@Serializable
data class PinnedItem(
    val id: String,
    val name: String,
    val language: String,
    val time: Long = 0L,
    val projectUri: String = "",
    val projectName: String = "",
    val path: String = "",
)

@Serializable
data class CursorPos(val line: Int = 0, val column: Int = 0, val scrollY: Int = 0)

@Serializable
data class ProjectSession(
    val openTabs: List<String> = emptyList(),
    val activeFile: String? = null,
    val cursorByPath: Map<String, CursorPos> = emptyMap(),
    val expandedDirs: List<String> = emptyList(),
)

/** A text file entry in the opened project's mirror. */
data class ProjectFile(
    val path: String,
    val name: String,
    val size: Long = 0L,
    val mtime: Long = 0L,
)

/** Result of a project listing (remote SAF or local mirror). */
data class FileMeta(
    val path: String,
    val size: Long,
    val mtime: Long,
)

/** A finished project scan / mirror operation. */
data class OpenedProject(
    val projectId: String,
    val uri: String,
    val name: String,
    val mirrorDir: String,
    val files: List<ProjectFile>,
)
