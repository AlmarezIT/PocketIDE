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
import com.pocketcode.app.editor.EditorTextOps
import com.pocketcode.app.editor.InlineSuggestions
import com.pocketcode.app.editor.Languages
import com.pocketcode.app.editor.PocketColorScheme
import com.pocketcode.app.editor.TextSearch
import com.pocketcode.app.ui.editor.EditorController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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

    // --- Navigation ---

    fun activeTab(): EditorTab? {
        val ap = _state.value.activePath
        return _state.value.tabs.firstOrNull { it.path == ap }
    }

    fun goToLine(line: Int) {
        val c = controller ?: return
        val tab = activeTab() ?: return
        val content = c.editor.text
        val target = line.coerceIn(1, maxOf(content.lineCount, 1)) - 1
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

    // --- Settings ---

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

    // --- UI action stubs (wired to PocketRoot/MainActivity in later phases) ---

    fun requestOpenFolderPicker() {
        // TODO: wire to SAF folder picker launcher in PocketRoot
    }

    fun openNewFileDialog(parentDir: String) {
        // TODO: wire to InputOverlay with InputAction.NewFile
    }

    fun openNewFolderDialog(parentDir: String) {
        // TODO: wire to InputOverlay with InputAction.NewFolder
    }

    fun openNewProjectDialog() {
        // TODO: wire to new project template dialog
    }

    fun openQuickOpen() {
        // TODO: wire to quick open overlay
    }

    fun closeProject() {
        // TODO: wire to close project / return to welcome
    }

    fun openFindInFile(replace: Boolean) {
        // TODO: wire to find-in-file overlay
    }

    fun openGoToLine() {
        // TODO: wire to go-to-line overlay
    }

    fun closeActiveTab() {
        // TODO: wire to close active tab
    }

    fun toggleComment() {
        // TODO: wire to toggle comment
    }

    fun openKeyBarSettings() {
        // TODO: wire to key bar settings overlay
    }

    fun openShortcuts() {
        // TODO: wire to shortcuts overlay
    }

    fun openSettings() {
        // TODO: wire to settings overlay
    }

    // --- Dialogs/stub methods called from UI layers ---

    fun confirmInput(action: InputAction, result: String) {
        // TODO: handle input dialog result
    }

    fun closeOverlay() {
        _state.update { it.copy(overlay = null) }
    }

    fun setNewProjectTemplateId(id: String) {
        _state.update { it.copy(newProjectTemplateId = id) }
    }

    fun confirmDelete(path: String) {
        // TODO: handle delete confirmation for path
    }

    fun resolveConflict(resolution: ConflictResolution) {
        _state.update { it.copy(conflict = null) }
    }

    fun retryFailedPushes() {
        // TODO: retry failed pushes
    }

    fun retryProvider() {
        // TODO: retry provider
    }

    fun reopenFolderPicker() {
        // TODO: reopen folder picker
    }

    // --- EditorController lifecycle ---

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
        // TODO: open project panel
    }

    // --- Find/Replace ---

    fun onFindQueryChanged(query: String) {
        // TODO: find in file
    }

    fun findNext() {
        // TODO: find next
    }

    fun closeFindInFile() {
        _state.update { it.copy(find = it.find.copy(visible = false)) }
    }

    fun onReplaceQueryChanged(query: String) {
        // TODO: replace query changed
    }

    fun replaceCurrentMatch() {
        // TODO: replace current match
    }

    fun replaceAllMatches() {
        // TODO: replace all matches
    }

    fun toggleFindCase() {
        // TODO: toggle find case sensitive
    }

    fun toggleFindRegex() {
        // TODO: toggle find regex
    }

    fun findPrevious() {
        // TODO: find previous
    }

    fun toggleFindReplace() {
        // TODO: toggle replace mode
    }

    // --- File tree ---

    fun refreshTree() {
        // TODO: refresh file tree
    }

    // --- Recent / pinned (called from Welcome / Panels) ---

    fun openRecent(uri: String) {
        // TODO: open recent project
    }

    fun removePinned(id: String) {
        // TODO: remove pinned item
    }

    fun removeRecent(uri: String) {
        // TODO: remove recent item
    }

    fun togglePinnedWelcome(uri: String) {
        // TODO: toggle pinned welcome item
    }

    // --- Find in files ---

    fun openFindInFiles(replace: Boolean) {
        // TODO: wire to find-in-files overlay
    }

    fun onFindInFilesQueryChanged(query: String) {
        // TODO: find in files query changed
    }

    fun openFindInFilesMatch(match: FileMatch) {
        // TODO: open file at line from find results
    }

    fun onFindInFilesReplaceChanged(query: String) {
        // TODO: find in files replace query changed
    }

    fun toggleFindInFilesCase() {
        // TODO: toggle find in files case sensitive
    }

    fun toggleFindInFilesRegex() {
        // TODO: toggle find in files regex
    }

    fun replaceAllInProject() {
        // TODO: replace all in project
    }

    // --- Problems / Structure ---

    fun openProblem(diagnostic: LintDiagnostic) {
        // TODO: open file at problem location
    }

    fun openSymbol(symbol: CodeSymbol) {
        // TODO: open file at symbol location
    }

    // --- Run / Terminal ---

    val availableEngines: List<RunEngine>
        get() = emptyList()

    fun setActiveTerminal(id: String) {
        // TODO: set active terminal
    }

    fun sendTerminalInput(id: String, text: String) {
        // TODO: send input to terminal
    }

    fun removeTerminalSession(id: String) {
        // TODO: remove terminal session
    }

    fun runRequested() {
        // TODO: request run
    }

    fun stopRun() {
        // TODO: stop run
    }

    fun clearRun() {
        // TODO: clear run output
    }

    fun stdinRun(text: String) {
        // TODO: send stdin to run
    }

    fun createTerminalSession(name: String, dir: String) {
        // TODO: create terminal session
    }

    // --- File tree ---

    fun toggleDir(path: String) {
        // TODO: toggle directory expansion
    }

    fun openFile(path: String) {
        // TODO: open file in editor
    }

    fun openRenameDialog(path: String) {
        // TODO: open rename dialog
    }

    fun openDeleteConfirm(path: String) {
        // TODO: open delete confirmation
    }

    // --- Shell / tab / keybar (called from PocketRoot, Bars, Header, KeyBar) ---

    fun selectTab(path: String) {
        // TODO: select tab
    }

    fun closeTab(path: String) {
        // TODO: close tab
    }

    fun revealDirectory(path: String) {
        // TODO: reveal directory in tree
    }

    fun openBottomPanel(panel: Panel) {
        // TODO: open bottom panel
    }

    fun togglePinnedCurrentProject() {
        // TODO: toggle pinned current project
    }

    fun onKeyBarClick(key: KeyDef) {
        // TODO: handle key bar click
    }

    fun setWideLayout(wide: Boolean) {
        _state.update { it.copy(isWide = wide) }
    }

    fun setDrawerOpen(open: Boolean) {
        _state.update { it.copy(drawerOpen = open) }
    }

    fun closeBottomPanel() {
        _state.update { it.copy(activePanel = null) }
    }

    fun setSidebarTool(tool: WideTool?) {
        _state.update { it.copy(sidebarTool = tool) }
    }

    fun openProject(uri: android.net.Uri) {
        // TODO: open project from URI
    }

    val folderPickerRequests = MutableSharedFlow<Unit>()

    // --- Editor snippets / keybar customization ---

    fun snippetsForActiveKind(): List<Pair<String, String>> {
        val kind = activeTab()?.kind ?: return emptyList()
        return Abbreviations.templatesByKind[kind].orEmpty().entries.map { it.key to it.value }
    }

    fun insertSnippet(snippet: String) {
        // TODO: insert snippet at cursor
    }

    fun keyBarCustomizationKind(): String {
        return ""
    }

    fun insertCssAtCursor(css: String) {
        // TODO: insert CSS at cursor
    }

    // --- Internal ---

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (isActive && appForeground) {
                delay(3000)
            }
        }
    }

    private fun scheduleLint(path: String, kind: String, text: String) {
        // TODO: debounced lint
    }

    private fun refreshStructure(path: String) {
        // TODO: structure extraction
    }

    private fun scheduleSuggestion() {
        // TODO: inline suggestion scheduling
    }

    override fun onCleared() {
        pollJob?.cancel()
        saveCoordinator.cancelAll()
        completionJob?.cancel()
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
