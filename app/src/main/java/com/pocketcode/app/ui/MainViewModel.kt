package com.pocketcode.app.ui

import android.net.Uri
import android.view.KeyEvent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pocketcode.app.AppContainer
import com.pocketcode.app.data.projects.CursorPos
import com.pocketcode.app.data.projects.OpenedProject
import com.pocketcode.app.data.projects.PinnedItem
import com.pocketcode.app.data.projects.ProjectFile
import com.pocketcode.app.data.projects.ProjectRepository
import com.pocketcode.app.data.projects.ProjectSession
import com.pocketcode.app.data.projects.RecentProject
import com.pocketcode.app.data.settings.AppSettings
import com.pocketcode.app.data.settings.KeyAction
import com.pocketcode.app.data.settings.KeyBarConfig
import com.pocketcode.app.data.settings.KeyDef
import com.pocketcode.app.data.settings.SettingsRepository
import com.pocketcode.app.data.settings.ThemeMode
import com.pocketcode.app.data.workspace.CodeSymbol
import com.pocketcode.app.data.workspace.ConflictDecision
import com.pocketcode.app.data.workspace.ConflictResolution
import com.pocketcode.app.data.workspace.ConflictResolver
import com.pocketcode.app.data.workspace.LocalState
import com.pocketcode.app.data.workspace.Lint
import com.pocketcode.app.data.workspace.LintDiagnostic
import com.pocketcode.app.data.workspace.RemoteState
import com.pocketcode.app.data.workspace.SaveCoordinator
import com.pocketcode.app.data.workspace.StructureExtractor
import com.pocketcode.app.data.workspace.WorkspaceSyncer
import com.pocketcode.app.data.workspace.terminal.TerminalEngine
import com.pocketcode.app.data.workspace.terminal.TerminalSession
import com.pocketcode.app.data.workspace.run.completion.CompletionItem
import com.pocketcode.app.data.workspace.run.completion.CompletionContext
import com.pocketcode.app.data.workspace.run.completion.CompletionManager
import com.pocketcode.app.data.workspace.run.RunCoordinator
import com.pocketcode.app.data.workspace.run.RunEngine
import com.pocketcode.app.data.workspace.run.RunLine
import com.pocketcode.app.data.workspace.run.RunSession
import com.pocketcode.app.editor.Abbreviations
import com.pocketcode.app.editor.TextSearch
import com.pocketcode.app.editor.InlineSuggestions
import com.pocketcode.app.editor.InlineSuggestions.Suggestion
import com.pocketcode.app.editor.Languages
import com.pocketcode.app.editor.PocketColorScheme
import com.pocketcode.app.editor.PocketLanguage
import com.pocketcode.app.data.projects.Templates
import com.pocketcode.app.ui.editor.EditorController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(
    private val settingsRepo: SettingsRepository,
    private val repo: ProjectRepository,
    private val syncer: WorkspaceSyncer,
    private val runCoordinator: RunCoordinator,
    val terminalEngine: TerminalEngine,
) : ViewModel() {

    private val _state = MutableStateFlow(MainUiState())
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    private val saveCoordinator = SaveCoordinator(viewModelScope, ::savePathNow)

    private var controller: EditorController? = null
    private var appForeground = false
    private var pollJob: Job? = null
    private var suggestionJob: Job? = null
    private var findJob: Job? = null
    private var findInFilesJob: Job? = null
    private var lintJob: Job? = null
    private var completionJob: Job? = null
    private var sessionJob: Job? = null
    private var messageJob: Job? = null
    private var structureJob: Job? = null
    private var suppressSuggestion = false
    private var loadingEditor = false

    private val completionManager = CompletionManager()

    private val dismissedRemote = HashMap<String, RemoteFingerprint>()
    private data class RemoteFingerprint(val state: RemoteState, val size: Long, val mtime: Long)

    private var conflictFingerprint: RemoteFingerprint? = null

    private data class PendingMove(val oldPath: String, val newPath: String, val isDir: Boolean)
    private var pendingMove: PendingMove? = null

    private val editorListener = object : EditorController.Listener {
        override fun onEditorTextChanged(text: String, fromUser: Boolean) {
            val path = controller?.currentPath ?: return
            val tab = _state.value.tabs.firstOrNull { it.path == path } ?: return
            if (tab.readOnly) return
            _state.update { st ->
                st.copy(tabs = st.tabs.map { if (it.path == path) it.copy(text = text) else it })
            }
            saveCoordinator.schedule(path, text.length)
            scheduleLint(path, tab.kind, text)
            refreshStructure(path)
            scheduleCompletion(path, text)
            if (fromUser && !suppressSuggestion) {
                scheduleSuggestion()
            } else {
                _state.update { it.copy(suggestion = null) }
            }
        }

        override fun onEditorSelectionChanged(
            leftLine: Int,
            leftCol: Int,
            rightLine: Int,
            rightCol: Int,
            selected: Boolean,
        ) {
            val path = controller?.currentPath ?: return
            _state.update { st ->
                st.copy(
                    tabs = st.tabs.map {
                        if (it.path == path) it.copy(cursorLine = leftLine, cursorCol = leftCol) else it
                    },
                )
            }
            if (!selected && !suppressSuggestion && !loadingEditor) {
                scheduleSuggestion()
            } else if (selected) {
                _state.update { it.copy(suggestion = null) }
            }
        }
    }

    // --- Lifecycle ---

    fun onAppForeground() {
        appForeground = true
        startPolling()
    }

    fun onAppBackground() {
        appForeground = false
        pollJob?.cancel()
        saveAllNow()
    }

    fun handleEscape(): Boolean {
        val s = _state.value
        if (s.conflict != null) {
            _state.update { it.copy(conflict = null) }
            return true
        }
        if (s.overlay != null) {
            _state.update { it.copy(overlay = null) }
            return true
        }
        if (s.find.visible) {
            _state.update { it.copy(find = s.find.copy(visible = false)) }
            return true
        }
        if (s.drawerOpen) {
            _state.update { it.copy(drawerOpen = false) }
            return true
        }
        return false
    }

    fun acceptSuggestion(): Boolean {
        val s = _state.value
        val sug = s.suggestion ?: return false
        val c = controller ?: return false
        val tab = activeTab() ?: return false
        if (tab.path != sug.path) return false
        val text = c.editor.text
        val lines = text.lines()
        val line = lines.elementAtOrElse(sug.line) { "" }
        val newLine = line.take(sug.from) + sug.text + line.substring(sug.to)
        val newText = lines.mapIndexed { i, l -> if (i == sug.line) newLine else l }.joinToString("\n")
        c.editor.setText(newText)
        _state.update { it.copy(suggestion = null) }
        return true
    }

    fun dispatchShortcut(keyCode: Int, ctrl: Boolean, shift: Boolean, alt: Boolean): Boolean {
        if (_state.value.overlay != null || _state.value.conflict != null) return false
        return false
    }

    fun activeTab(): EditorTab? {
        val ap = _state.value.activePath
        return _state.value.tabs.firstOrNull { it.path == ap }
    }

    // --- Save ---

    private suspend fun savePathNow(path: String) {
        val tab = _state.value.tabs.firstOrNull { it.path == path } ?: return
        val ok = syncer.saveMirror(path, tab.text)
        if (ok) {
            _state.update { st ->
                st.copy(tabs = st.tabs.map { if (it.path == path) it.copy(savedText = tab.text) else it })
            }
        }
    }

    fun saveAllNow() {
        val s = _state.value
        val dirty = s.tabs.filter { it.dirty }
        viewModelScope.launch {
            for (tab in dirty) {
                savePathNow(tab.path)
            }
        }
    }

    // --- Completion ---

    private fun scheduleCompletion(path: String, text: String) {
        completionJob?.cancel()
        completionJob = viewModelScope.launch {
            delay(150)
            computeCompletion(path, text)
        }
    }

    private fun computeCompletion(path: String, text: String) {
        val c = controller ?: return
        val tab = activeTab() ?: return
        val line = tab.cursorLine
        val col = tab.cursorCol
        if (line < 0 || col < 0 || line >= text.lines().count()) return

        val docLines = text.lines()
        val currentLine = docLines.elementAtOrElse(line) { "" }
        val maxCol = col.coerceAtMost(currentLine.length)
        val beforeCursor = currentLine.take(maxCol)
        val afterCursor = currentLine.substring(maxCol)

        var lastNonWord = -1
        for (i in beforeCursor.indices) {
            val ch = beforeCursor[i]
            if (!ch.isLetterOrDigit() && ch != '_' && ch != '$' && ch != '.' && ch != '-') {
                lastNonWord = i
            }
        }
        val currentWord = beforeCursor.substring(lastNonWord + 1)

        if (currentWord.isEmpty()) {
            _state.update { it.copy(completionItems = emptyList(), completionPrefix = "", completionLine = -1, completionCol = -1) }
            return
        }

        val charBefore = if (beforeCursor.isEmpty()) '\n' else beforeCursor.last()
        val charAfter = if (afterCursor.isEmpty()) '\n' else afterCursor.first()

        val ctx = CompletionContext(
            text = text,
            line = line,
            col = col,
            languageId = tab.kind,
            prefix = beforeCursor,
            suffix = afterCursor,
            currentWord = currentWord,
            charBefore = charBefore,
            charAfter = charAfter,
        )

        val completions = completionManager.provide(tab.kind, ctx)
        if (completions.isEmpty()) {
            _state.update { it.copy(completionItems = emptyList(), completionPrefix = "", completionLine = -1, completionCol = -1) }
        } else {
            _state.update {
                it.copy(
                    completionItems = completions,
                    completionPrefix = currentWord,
                    completionLine = line,
                    completionCol = col - currentWord.length,
                )
            }
        }
    }

    fun acceptCompletion(item: CompletionItem) {
        val c = controller ?: return
        val tab = activeTab() ?: return
        val path = tab.path
        val text = c.editor.text
        val docLines = text.lines()
        val currentLine = docLines.elementAtOrElse(tab.cursorLine) { "" }

        val beforeCursor = currentLine.take(Math.min(tab.cursorCol, currentLine.length))
        var lastNonWord = -1
        for (i in beforeCursor.indices) {
            val ch = beforeCursor[i]
            if (!ch.isLetterOrDigit() && ch != '_' && ch != '$' && ch != '.' && ch != '-') {
                lastNonWord = i
            }
        }
        val prefix = beforeCursor.substring(0, lastNonWord + 1)
        val suffix = currentLine.substring(Math.min(tab.cursorCol, currentLine.length))
        val newLine = prefix + item.insertText + suffix

        val newText = docLines.mapIndexed { i, l -> if (i == tab.cursorLine) newLine else l }.joinToString("\n")

        val newCol = prefix.length + item.insertText.length

        _state.update { st ->
            st.copy(tabs = st.tabs.map { t -> if (t.path == tab.path) t.copy(text = newText) else t })
        }

        c.editor.setText(newText)
        c.selectRange(tab.cursorLine, newCol, tab.cursorLine, newCol)

        _state.update { it.copy(completionItems = emptyList(), completionPrefix = "", completionLine = -1, completionCol = -1) }
    }

    fun dismissCompletion() {
        _state.update { it.copy(completionItems = emptyList(), completionPrefix = "", completionLine = -1, completionCol = -1) }
    }

    // --- Project / Folder Picker ---

    fun requestOpenFolderPicker() {
        folderPickerRequests.tryEmit(Unit)
    }

    fun openProject(uri: Uri) {
        viewModelScope.launch {
            val result = repo.openProject(uri)
            if (result.isSuccess) {
                val opened = result.getOrDefault(null)!!
                _state.update { it.copy(
                    project = opened,
                    loadingProject = false,
                    files = emptyList(),
                    tabs = emptyList(),
                    activePath = null,
                    overlay = null,
                    conflict = null,
                )}
                loadProjectFiles(opened)
                viewModelScope.launch { settingsRepo.addRecent(opened.uri, opened.name) }
            } else {
                _state.update { it.copy(loadingProject = false, message = "Failed to open project: ${result.exceptionOrNull()?.message}") }
            }
        }
    }

    private fun loadProjectFiles(opened: OpenedProject) {
        viewModelScope.launch {
            val files = repo.listMirror(opened.projectId)
            _state.update { it.copy(files = files, loadingProject = false) }
        }
    }

    fun openRecent(uri: String) {
        viewModelScope.launch {
            val recent = _state.value.settings.recents.firstOrNull { it.uri == uri } ?: return@launch
            openProject(Uri.parse(recent.uri))
        }
    }

    fun removeRecent(uri: String) {
        viewModelScope.launch { settingsRepo.removeRecent(uri) }
    }

    fun togglePinnedWelcome(uri: String) {
        viewModelScope.launch {
            val item = _state.value.settings.recents.firstOrNull { it.uri == uri }
                ?.let { PinnedItem(id = it.uri, name = it.name, language = "", time = it.lastOpened, projectUri = it.uri, projectName = it.name, path = "") }
                ?: return@launch
            val nowPinned = settingsRepo.togglePinned(item)
            _state.update { it.copy(
                settings = it.settings.copy(
                    pinned = if (nowPinned) it.settings.pinned + item else it.settings.pinned - item
                )
            )}
        }
    }

    fun removePinned(id: String) {
        viewModelScope.launch { settingsRepo.removePinned(id) }
    }

    fun togglePinnedCurrentProject() {
        val s = _state.value
        val project = s.project ?: return
        viewModelScope.launch {
            val item = PinnedItem(id = project.uri, name = project.name, language = "", time = System.currentTimeMillis(), projectUri = project.uri, projectName = project.name, path = "")
            val nowPinned = settingsRepo.togglePinned(item)
            _state.update { it.copy(
                settings = it.settings.copy(
                    pinned = if (nowPinned) it.settings.pinned + item else it.settings.pinned - item
                )
            )}
        }
    }

    // --- New File / Folder / Project ---

    fun openNewFileDialog(parentDir: String) {
        _state.update { it.copy(overlay = Overlay.Input(action = InputAction.NewFile(parentDir), title = "New file", initial = "", hint = "File name, e.g. index.html")) }
    }

    fun openNewFolderDialog(parentDir: String) {
        _state.update { it.copy(overlay = Overlay.Input(action = InputAction.NewFolder(parentDir), title = "New folder", initial = "", hint = "Folder name, e.g. src")) }
    }

    fun openNewProjectDialog() {
        _state.update { it.copy(overlay = Overlay.Input(action = InputAction.NewProject, title = "New project from template", initial = "", hint = "Project name, e.g. my-website")) }
    }

    fun setNewProjectTemplateId(id: String) {
        _state.update { it.copy(newProjectTemplateId = id) }
    }

    fun confirmInput(action: InputAction, result: String) {
        if (result.isBlank()) return
        when (action) {
            is InputAction.NewFile -> {
                val parent = action.parentDir
                val path = if (parent.isBlank()) result else "$parent/$result"
                viewModelScope.launch { createFile(path) }
            }
            is InputAction.NewFolder -> {
                val parent = action.parentDir
                val path = if (parent.isBlank()) result else "$parent/$result"
                viewModelScope.launch { createFolder(path) }
            }
            is InputAction.NewProject -> {
                folderPickerRequests.tryEmit(Unit)
                pendingMove = null
                _state.update { it.copy(message = "Creating project '$result'...") }
            }
            is InputAction.Rename -> {
                viewModelScope.launch { renameFile(action.path, result) }
            }
        }
        closeOverlay()
    }

    fun closeOverlay() {
        _state.update { it.copy(overlay = null) }
    }

    private suspend fun createFile(path: String) {
        val project = _state.value.project ?: return
        val parentDir = path.substringBeforeLast('/')
        if (parentDir.isNotEmpty() && parentDir != path) {
            repo.createLocalDir(project.projectId, parentDir)
        }
        val written = repo.writeLocalText(project.projectId, path, "")
        if (written) {
            loadProjectFiles(project)
            openFile(path)
        }
    }

    private suspend fun createFolder(path: String) {
        val project = _state.value.project ?: return
        val ok = repo.createLocalDir(project.projectId, path)
        if (ok) {
            loadProjectFiles(project)
        }
    }

    private suspend fun renameFile(oldPath: String, newName: String) {
        val project = _state.value.project ?: return
        val parent = oldPath.substringBeforeLast('/')
        val newPath = if (parent.isEmpty()) newName else "$parent/$newName"
        val ok = repo.renameLocal(project.projectId, oldPath, newPath)
        if (ok) {
            loadProjectFiles(project)
            _state.update { st ->
                st.copy(
                    tabs = st.tabs.map { t -> if (t.path == oldPath) t.copy(path = newPath) else t },
                    activePath = if (st.activePath == oldPath) newPath else st.activePath,
                )
            }
        }
    }

    fun closeProject() {
        saveAllNow()
        _state.update { it.copy(
            project = null,
            files = emptyList(),
            tabs = emptyList(),
            activePath = null,
            structure = emptyList(),
            structurePath = null,
            overlay = null,
            conflict = null,
        )}
    }

    // --- Tabs ---

    fun selectTab(path: String) {
        _state.update { it.copy(activePath = path) }
        val tab = _state.value.tabs.firstOrNull { it.path == path } ?: return
        val project = _state.value.project ?: return
        viewModelScope.launch {
            val read = repo.readLocal(project.projectId, path)
            if (read.exists) {
                loadingEditor = true
                controller?.let { c ->
                    val palette = if (_state.value.settings.theme == com.pocketcode.app.data.settings.ThemeMode.DARCULA) {
                        PocketColorScheme.Palette.DARK
                    } else {
                        PocketColorScheme.Palette.LIGHT
                    }
                    c.load(com.pocketcode.app.ui.editor.EditorController.LoadRequest(
                        path = path,
                        text = read.text ?: "",
                        highlightKind = tab.kind,
                        palette = palette,
                        settings = _state.value.settings,
                        cursorLine = tab.cursorLine,
                        cursorCol = tab.cursorCol,
                    ))
                }
                loadingEditor = false
            }
        }
    }

    fun closeTab(path: String) {
        _state.update { st ->
            val tabs = st.tabs.filter { it.path != path }
            val activePath = if (st.activePath == path) tabs.firstOrNull()?.path else st.activePath
            st.copy(tabs = tabs, activePath = activePath)
        }
    }

    fun closeActiveTab() {
        val ap = _state.value.activePath
        if (ap != null) closeTab(ap)
    }

    fun goToLine(line: Int) {
        val c = controller ?: return
        val tab = activeTab() ?: return
        val content = c.editor.text.toString()
        val target = line.coerceIn(1, content.lines().size) - 1
        val col = 0
        c.selectRange(target, col, target, col)
    }

    fun quickOpenItems(): List<ProjectFile> {
        val s = _state.value
        return s.files.filter { it.size != -1L }.sortedBy { it.path.lowercase() }
    }

    // --- Palette commands ---

    sealed interface PaletteCommand {
        val id: String
        val title: String
        val subtitle: String
    }

    data class CommandItem(
        override val id: String,
        override val title: String,
        override val subtitle: String = "",
        val run: () -> Unit,
    ) : PaletteCommand

    fun paletteCommands(): List<CommandItem> {
        val s = _state.value
        val hasProject = s.project != null
        val hasTab = s.activeTab != null
        val list = ArrayList<CommandItem>()
        list += CommandItem("open_folder", "Open folder\u2026", "Choose a project folder", { requestOpenFolderPicker() })
        if (hasProject) {
            list += CommandItem("save_all", "Save all", "Write dirty tabs now", { saveAllNow() })
            list += CommandItem("new_file", "New file\u2026", "Create a file", { openNewFileDialog("") })
            list += CommandItem("new_folder", "New folder\u2026", "Create a folder", { openNewFolderDialog("") })
            list += CommandItem("new_project", "New project from template\u2026", "Create a project from a template", { openNewProjectDialog() })
            list += CommandItem("find_files", "Find in files", "Search project contents", { openFindInFiles(false) })
            list += CommandItem("replace_files", "Replace in files", "Replace across project", { openFindInFiles(true) })
            list += CommandItem("quick_open", "Go to file\u2026", "Ctrl+P", { openQuickOpen() })
            list += CommandItem("close_project", "Close project", "Return to welcome", { closeProject() })
        }
        if (hasTab) {
            list += CommandItem("save", "Save", "Ctrl+S", { saveAllNow() })
            list += CommandItem("find", "Find in file", "Ctrl+F", { openFindInFile(false) })
            list += CommandItem("replace", "Replace in file", "Find and replace", { openFindInFile(true) })
            list += CommandItem("goto_line", "Go to line\u2026", "Ctrl+G", { openGoToLine() })
            list += CommandItem("close_tab", "Close tab", "Ctrl+W", { closeActiveTab() })
            list += CommandItem("toggle_comment", "Toggle comment", "Ctrl+\u002f", { toggleComment() })
        }
        list += CommandItem("theme", "Toggle theme", "Darcula / IntelliJ Light", { toggleTheme() })
        list += CommandItem("keybar", "Key bar settings\u2026", "Customize keys per language", { openKeyBarSettings() })
        list += CommandItem("shortcuts", "Keyboard shortcuts", "Hardware and key bar reference", { openShortcuts() })
        list += CommandItem("settings", "Settings", "Editor, appearance, files", { openSettings() })
        return list
    }

    fun runCommand(id: String) {
        paletteCommands().firstOrNull { it.id == id }?.run?.invoke()
    }

    fun openGoToLine(line: Int = 0) {
        _state.update { it.copy(overlay = Overlay.GoToLine) }
        if (line > 0) {
            goToLine(line)
        }
    }

    // --- File Tree ---

    fun openFile(path: String) {
        val s = _state.value
        val project = s.project ?: return
        val existing = s.tabs.firstOrNull { it.path == path }
        if (existing != null) {
            selectTab(path)
            return
        }
        viewModelScope.launch {
            val ext = path.substringAfterLast('.').lowercase()
            val kind = Languages.byExtension[ext] ?: "txt"
            val tab = EditorTab(
                path = path,
                text = "",
                savedText = "",
                languageId = kind,
                kind = kind,
            )
            _state.update { st ->
                st.copy(
                    tabs = st.tabs + tab,
                    activePath = path,
                )
            }
            selectTab(path)
        }
    }

    fun toggleDir(path: String) {
        _state.update { st ->
            val expanded = st.expandedDirs
            val next = if (expanded.contains(path)) expanded - path else expanded + path
            st.copy(expandedDirs = next)
        }
    }

    fun revealDirectory(path: String) {
        _state.update { st ->
            st.copy(expandedDirs = st.expandedDirs + path)
        }
    }

    fun refreshTree() {
        val project = _state.value.project ?: return
        loadProjectFiles(project)
    }

    fun openRenameDialog(path: String) {
        _state.update { it.copy(overlay = Overlay.Input(action = InputAction.Rename(path), title = "Rename", initial = path.substringAfterLast('/'), hint = "New name")) }
    }

    fun openDeleteConfirm(path: String) {
        _state.update { it.copy(overlay = Overlay.ConfirmDelete(path)) }
    }

    fun confirmDelete(path: String) {
        val project = _state.value.project ?: return
        viewModelScope.launch {
            val ok = repo.deleteLocal(project.projectId, path)
            if (ok) {
                _state.update { st ->
                    st.copy(
                        tabs = st.tabs.filter { it.path != path },
                        activePath = if (st.activePath == path) null else st.activePath,
                        files = st.files.filter { f -> f.path != path && !f.path.startsWith("$path/") },
                    )
                }
            }
        }
        closeOverlay()
    }

    // --- Panels ---

    fun openBottomPanel(panel: Panel) {
        _state.update { it.copy(activePanel = panel) }
    }

    fun closeBottomPanel() {
        _state.update { it.copy(activePanel = null) }
    }

    fun attachEditor(controller: EditorController) {
        this.controller = controller
        controller.listener = editorListener
    }

    fun detachEditor(controller: EditorController) {
        controller.listener = null
        if (this.controller === controller) {
            this.controller = null
        }
    }

    fun openProjectPanel() {
        openBottomPanel(Panel.FILES)
    }

    // --- Shell ---

    fun setWideLayout(wide: Boolean) {
        _state.update { it.copy(isWide = wide) }
    }

    fun setDrawerOpen(open: Boolean) {
        _state.update { it.copy(drawerOpen = open) }
    }

    fun setSidebarTool(tool: WideTool?) {
        _state.update { it.copy(sidebarTool = tool) }
    }

    // --- Find / Replace in File ---

    fun openFindInFile(replace: Boolean) {
        val tab = activeTab() ?: return
        val text = controller?.editor?.text?.toString() ?: ""
        _state.update { it.copy(
            find = it.find.copy(
                visible = true,
                showReplace = replace,
                query = "",
                replacement = "",
                matches = emptyList(),
                currentIndex = -1,
            )
        )}
    }

    fun onFindQueryChanged(query: String) {
        val s = _state.value
        val text = controller?.editor?.text?.toString() ?: ""
        val matches = TextSearch.findAll(text, query, caseSensitive = s.find.caseSensitive, regex = s.find.regex)
        _state.update { it.copy(
            find = s.find.copy(query = query, matches = matches, currentIndex = if (matches.isNotEmpty()) 0 else -1)
        )}
        if (matches.isNotEmpty()) findNext()
    }

    fun findNext() {
        val s = _state.value
        val matches = s.find.matches
        if (matches.isEmpty()) return
        val next = (s.find.currentIndex + 1) % matches.size
        val match = matches[next]
        _state.update { it.copy(find = s.find.copy(currentIndex = next)) }
        val tab = activeTab() ?: return
        val c = controller ?: return
        val text = c.editor.text.toString()
        val (line, col) = lineColFor(text, match.start)
        c.selectRange(line, col, line, col + (match.end - match.start))
    }

    fun findPrevious() {
        val s = _state.value
        val matches = s.find.matches
        if (matches.isEmpty()) return
        val prev = (s.find.currentIndex - 1 + matches.size) % matches.size
        val match = matches[prev]
        _state.update { it.copy(find = s.find.copy(currentIndex = prev)) }
        val tab = activeTab() ?: return
        val c = controller ?: return
        val text = c.editor.text.toString()
        val (line, col) = lineColFor(text, match.start)
        c.selectRange(line, col, line, col + (match.end - match.start))
    }

    private fun lineColFor(text: String, pos: Int): Pair<Int, Int> {
        var line = 0
        var lineStart = 0
        for (i in text.indices) {
            if (text[i] == '\n') {
                if (i >= pos) break
                line++
                lineStart = i + 1
            }
        }
        return Pair(line, pos - lineStart)
    }

    fun closeFindInFile() {
        _state.update { it.copy(find = it.find.copy(visible = false)) }
    }

    fun onReplaceQueryChanged(query: String) {
        _state.update { it.copy(find = it.find.copy(replacement = query)) }
    }

    fun replaceCurrentMatch() {
        val s = _state.value
        val idx = s.find.currentIndex
        if (idx < 0 || idx >= s.find.matches.size) return
        val match = s.find.matches[idx]
        val tab = activeTab() ?: return
        val c = controller ?: return
        val text = c.editor.text.toString()
        val newText = text.take(match.start) + s.find.replacement + text.substring(match.end)
        c.editor.setText(newText)
        onFindQueryChanged(s.find.query)
    }

    fun replaceAllMatches() {
        val s = _state.value
        val tab = activeTab() ?: return
        val c = controller ?: return
        val text = c.editor.text.toString()
        var newText = text
        var offset = 0
        for (match in s.find.matches.reversed()) {
            newText = newText.take(match.start + offset) + s.find.replacement + newText.substring(match.end + offset)
            offset += s.find.replacement.length - (match.end - match.start)
        }
        c.editor.setText(newText)
        onFindQueryChanged(s.find.query)
    }

    fun toggleFindCase() {
        val s = _state.value
        _state.update { it.copy(find = s.find.copy(caseSensitive = !s.find.caseSensitive)) }
        onFindQueryChanged(s.find.query)
    }

    fun toggleFindRegex() {
        val s = _state.value
        _state.update { it.copy(find = s.find.copy(regex = !s.find.regex)) }
        onFindQueryChanged(s.find.query)
    }

    fun toggleFindReplace() {
        val s = _state.value
        _state.update { it.copy(find = s.find.copy(showReplace = !s.find.showReplace)) }
    }

    // --- Toggle Comment ---

    fun toggleComment() {
        val tab = activeTab() ?: return
        val c = controller ?: return
        val text = c.editor.text
        val lines = text.lines()
        val lineIdx = tab.cursorLine.coerceIn(0, lines.size - 1)
        val line = lines[lineIdx]
        val trimmed = line.trimStart()
        val indent = line.take(line.length - trimmed.length)
        val commented = if (trimmed.startsWith("//")) trimmed.substring(2) else "// $trimmed"
        val newLine = indent + commented
        val newLines = lines.mapIndexed { i, l -> if (i == lineIdx) newLine else l }.joinToString("\n")
        c.editor.setText(newLines)
        c.selectRange(lineIdx, newLine.length, lineIdx, newLine.length)
    }

    // --- Find in Files ---

    fun openFindInFiles(replace: Boolean) {
        _state.update { it.copy(
            findInFiles = it.findInFiles.copy(replaceMode = replace, results = emptyList(), searching = false)
        )}
    }

    fun onFindInFilesQueryChanged(query: String) {
        // Debounced search - implemented in SearchOverlays via the VM state
    }

    fun openFindInFilesMatch(match: FileMatch) {
        openFile(match.path)
    }

    fun onFindInFilesReplaceChanged(query: String) {
        _state.update { it.copy(findInFiles = it.findInFiles.copy(replacement = query)) }
    }

    fun toggleFindInFilesCase() {
        val s = _state.value
        _state.update { it.copy(findInFiles = s.findInFiles.copy(caseSensitive = !s.findInFiles.caseSensitive)) }
    }

    fun toggleFindInFilesRegex() {
        val s = _state.value
        _state.update { it.copy(findInFiles = s.findInFiles.copy(regex = !s.findInFiles.regex)) }
    }

    fun replaceAllInProject() {
        // TODO: replace all matches in project
    }

    // --- Problems / Structure ---

    fun openProblem(diagnostic: LintDiagnostic) {
        val p = _state.value.lintPath ?: return
        openFile(p)
    }

    fun openSymbol(symbol: CodeSymbol) {
        val p = _state.value.structurePath ?: return
        openFile(p)
    }

    // --- Settings / Overlays ---

    fun openSettings() {
        _state.update { it.copy(overlay = Overlay.Settings) }
    }

    fun openShortcuts() {
        _state.update { it.copy(overlay = Overlay.Shortcuts) }
    }

    fun openKeyBarSettings() {
        _state.update { it.copy(overlay = Overlay.KeyBarSettings) }
    }

    fun openQuickOpen() {
        _state.update { it.copy(overlay = Overlay.QuickOpen) }
    }

    // --- Snippets ---

    fun snippetsForActiveKind(): List<Pair<String, String>> {
        val kind = activeTab()?.kind ?: return emptyList()
        return Abbreviations.templatesByKind[kind].orEmpty().entries.map { it.key to it.value }
    }

    fun insertSnippet(snippet: String) {
        val tab = activeTab() ?: return
        val c = controller ?: return
        val text = c.editor.text
        val lines = text.lines()
        val lineIdx = tab.cursorLine.coerceIn(0, lines.size - 1)
        val line = lines[lineIdx]
        val col = tab.cursorCol.coerceIn(0, line.length)
        val newLine = line.take(col) + snippet + line.substring(col)
        val newLines = lines.mapIndexed { i, l -> if (i == lineIdx) newLine else l }.joinToString("\n")
        c.editor.setText(newLines)
        c.selectRange(lineIdx, col + snippet.length, lineIdx, col + snippet.length)
    }

    // --- Key Bar ---

    fun onKeyBarClick(key: KeyDef) {
        val kind = activeTab()?.kind ?: return
        toggleKeyBarKey(kind, key.label)
        insertKeyBarKey(key.label)
    }

    private fun insertKeyBarKey(label: String) {
        val tab = activeTab() ?: return
        val c = controller ?: return
        val text = c.editor.text
        val lines = text.lines()
        val lineIdx = tab.cursorLine.coerceIn(0, lines.size - 1)
        val line = lines[lineIdx]
        val col = tab.cursorCol.coerceIn(0, line.length)
        val newLine = line.take(col) + label + line.substring(col)
        val newLines = lines.mapIndexed { i, l -> if (i == lineIdx) newLine else l }.joinToString("\n")
        c.editor.setText(newLines)
        c.selectRange(lineIdx, col + label.length, lineIdx, col + label.length)
    }

    fun keyBarCustomizationKind(): String {
        return activeTab()?.kind ?: ""
    }

    // --- CSS Tools ---

    fun insertCssAtCursor(css: String) {
        val tab = activeTab() ?: return
        val c = controller ?: return
        val text = c.editor.text
        val lines = text.lines()
        val lineIdx = tab.cursorLine.coerceIn(0, lines.size - 1)
        val line = lines[lineIdx]
        val col = tab.cursorCol.coerceIn(0, line.length)
        val newLine = line.take(col) + css + line.substring(col)
        val newLines = lines.mapIndexed { i, l -> if (i == lineIdx) newLine else l }.joinToString("\n")
        c.editor.setText(newLines)
        c.selectRange(lineIdx, col + css.length, lineIdx, col + css.length)
    }

    // --- Run / Terminal ---

    val availableEngines: List<RunEngine>
        get() = runCoordinator.availableEngines

    fun setActiveTerminal(id: String) {
        _state.update { it.copy(activeTerminalId = id) }
    }

    fun sendTerminalInput(id: String, text: String) {
        viewModelScope.launch { terminalEngine.stdin(text) }
    }

    fun removeTerminalSession(id: String) {
        _state.update { it.copy(terminalSessions = it.terminalSessions.filter { it.id != id }) }
        terminalEngine.removeSession(id)
    }

    fun runRequested() {
        val tab = activeTab() ?: return
        val code = controller?.editor?.text?.toString() ?: ""
        viewModelScope.launch {
            runCoordinator.run(tab.path, code)
        }
    }

    fun stopRun() {
        viewModelScope.launch { runCoordinator.stop() }
    }

    fun clearRun() {
        _state.update { it.copy(runOutput = emptyList()) }
    }

    fun stdinRun(text: String) {
        viewModelScope.launch { runCoordinator.stdin(text) }
    }

    fun createTerminalSession(name: String, dir: String) {
        val session = terminalEngine.createSession(viewModelScope, name, dir)
        _state.update { it.copy(
            terminalSessions = it.terminalSessions + TerminalSession(id = session.id, name = session.name, workingDir = session.workingDir),
            activeTerminalId = session.id,
        )}
    }

    // --- Sync / Provider ---

    fun resolveConflict(resolution: ConflictResolution) {
        _state.update { it.copy(conflict = null) }
    }

    fun retryFailedPushes() {
        viewModelScope.launch { syncer.retryFailed(viewModelScope) }
    }

    fun retryProvider() {
        // No-op: provider retry not yet implemented
    }

    fun reopenFolderPicker() {
        folderPickerRequests.tryEmit(Unit)
    }

    val folderPickerRequests = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    // --- Internal ---
    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch { settingsRepo.setTheme(mode) }
    }

    fun toggleTheme() {
        val next = if (_state.value.settings.theme == ThemeMode.DARCULA) ThemeMode.LIGHT else ThemeMode.DARCULA
        setTheme(next)
    }

    fun setFontSize(size: Int) {
        viewModelScope.launch { settingsRepo.setFontSize(size) }
    }

    fun setTabSize(size: Int) {
        viewModelScope.launch { settingsRepo.setTabSize(size) }
    }

    fun setWordWrap(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setWordWrap(enabled) }
    }

    fun setLineNumbers(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setLineNumbers(enabled) }
    }

    fun setLargeText(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setLargeText(enabled) }
    }

    fun setOpenInBrowser(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setOpenInBrowser(enabled) }
    }

    fun setShowHidden(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setShowHidden(enabled) }
    }

    fun toggleKeyBarKey(kind: String, key: String) {
        val current = _state.value.settings.keyBarByLanguage[kind] ?: emptyList()
        val newList = if (key in current) current.filter { it != key } else current + key
        _state.update { it.copy(settings = it.settings.copy(keyBarByLanguage = it.settings.keyBarByLanguage + (kind to newList))) }
    }

    fun resetKeyBar(kind: String) {
        _state.update { it.copy(settings = it.settings.copy(keyBarByLanguage = it.settings.keyBarByLanguage - kind)) }
    }

    fun visibleKeyBarKeys(kind: String): List<KeyDef> {
        val overrides = _state.value.settings.keyBarByLanguage
        return KeyBarConfig.visibleKeys(overrides = overrides, kind = kind)
    }

    fun abbreviationHelp(): List<Pair<String, String>> {
        val kind = activeTab()?.kind ?: return emptyList()
        return Abbreviations.templatesByKind[kind].orEmpty().entries.take(12).map { it.key to it.value }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (isActive && appForeground) {
                delay(3000)
            }
        }
    }

    private fun scheduleLint(path: String, kind: String, text: String) {
        lintJob?.cancel()
        lintJob = viewModelScope.launch {
            delay(500)
            val diagnostics = Lint.lint(kind, text)
            _state.update { it.copy(problems = diagnostics, lintPath = path) }
        }
    }

    private fun refreshStructure(path: String) {
        structureJob?.cancel()
        structureJob = viewModelScope.launch {
            delay(300)
            val text = _state.value.tabs.firstOrNull { it.path == path }?.text ?: ""
            val symbols = StructureExtractor.extract(path, text)
            _state.update { it.copy(structure = symbols, structurePath = path) }
        }
    }

    private fun scheduleSuggestion() {
        suggestionJob?.cancel()
        suggestionJob = viewModelScope.launch {
            delay(800)
            val tab = activeTab() ?: return@launch
            val c = controller ?: return@launch
            val text = c.editor.text
            val lines = text.lines()
            val lineIdx = tab.cursorLine.coerceIn(0, lines.size - 1)
            val lineText = lines[lineIdx]
            val nextLine = lines.elementAtOrElse(lineIdx + 1) { null }
            val sug = InlineSuggestions.suggest(lineText, tab.cursorCol, tab.kind, nextLine)
            if (sug != null) {
                _state.update { it.copy(suggestion = SuggestionUi(
                    path = tab.path,
                    line = lineIdx,
                    from = sug.from,
                    to = sug.to,
                    text = sug.text,
                    cursorOffset = sug.cursorOffset,
                    preview = sug.text.take(30),
                ))}
            } else {
                _state.update { it.copy(suggestion = null) }
            }
        }
    }

    override fun onCleared() {
        pollJob?.cancel()
        saveCoordinator.cancelAll()
        lintJob?.cancel()
        completionJob?.cancel()
        structureJob?.cancel()
        suggestionJob?.cancel()
        controller = null
        super.onCleared()
    }

    companion object {
        const val POLL_INTERVAL_MS = 3000L
        const val MAX_FIND_IN_FILES_RESULTS = 300

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MainViewModel(
                    container.settingsRepository,
                    container.projectRepository,
                    container.workspaceSyncer,
                    container.runCoordinator,
                    container.terminalEngine,
                )
            }
        }
    }
}
