# Pocket Code

Mobile code editor with an IntelliJ IDEA look: Darcula dark theme, tool window rail, toolbar and breadcrumbs. Android app built with Capacitor and CodeMirror 6.

## Get the APK (no Android Studio needed)
1. Push this folder to a new GitHub repo.
2. Actions tab > "Build APK" (also runs on every push).
3. Download the `pocket-code-apk` artifact, unzip, install `app-debug.apk`.

## Build in Android Studio
1. `npm install`
2. `npm run sync`
3. `npx cap open android`, then Run.

## Where things live
- `src/app.js`: editor and app logic (CodeMirror 6). After editing run `npm run sync`.
- `www/index.html`: layout and theme.
- The app starts with no files and no built-in samples. Open a folder to start; files are saved as real files in that folder. Use "Import files" to bring files in and "Share current file" to send one out.

## Opening a folder
On first launch there is no workspace: tap "Open folder…" in the middle of the screen (or in the Project drawer) and pick any folder in phone storage (Downloads, Documents, SD card) with the Android folder picker. Access is kept across launches, so the last folder and its tabs reopen.

- Files are read and written in place, with autosave and a dot on tabs that have unsaved changes.
- Nested folders: create, rename, move and delete from the ⋯ menu on each row.
- Zip import and export for moving whole projects.
- Files changed outside the app are detected when you return to it and offered for reload.
- "Close folder" leaves the workspace empty; open a folder again whenever you want.

This needs the native plugin in `android/app/src/main/java/com/pocketcode/app/FolderPlugin.java` (Storage Access Framework), so it works in the Android app but not in a plain browser. Upgrading from an older build removes the old private sandbox and its demo files once, so existing installs also start clean.

## Starting a project
With a folder open, tap "+ New project…" in the drawer, enter a name and pick a template. Pocket Code creates the project folder, its starter files and the dependency/build files for that ecosystem, then opens the entry file. Templates cover every language the editor highlights:

- **Web:** HTML website with linked CSS and JavaScript.
- **Scripts:** Node.js, TypeScript, Python and PHP, with `package.json`, `tsconfig.json`, `requirements.txt` or `composer.json`.
- **JVM:** Java with Maven (`pom.xml`, `src/main/java`, JUnit test) and Kotlin with Gradle.
- **Compiled:** C, C++, C#, Rust and Go, with Makefiles, `Cargo.toml`, `go.mod` or a `.csproj`.
- **Data:** SQL schema and queries, Markdown notes, JSON, YAML, XML and plain text.

Every project also gets a README with its build/run commands. Dependencies are declared in the project files, but the phone editor does not download packages or run builds — install dependencies and build on a computer when you are ready.

## Editor essentials
- Find & replace from the magnifier: match case, next/previous, replace one, replace all.
- Code folding and line numbers, toggleable.
- "Editor settings…" in the drawer: font size 12–24, tab size 2/4/8, word wrap, line numbers & folding, and **Large text** for bigger controls and labels. Saved across launches.
- "Go to line…" in the drawer, or Ctrl+G with a hardware keyboard.
- Key bar `//` toggles a line comment; Ctrl+/ also works with a hardware keyboard.
- Ctrl+F opens find, Alt+Up/Down moves a line, Shift+Alt+Down duplicates it.

## Hardware keyboards and commands
- Ctrl+S saves now, Ctrl+P opens Go to file, Ctrl+Shift+P opens the command palette, Ctrl+B toggles the sidebar, Ctrl+W closes the tab. Ctrl+Shift+F and Ctrl+Shift+H open find and replace in files.
- The command palette (also in the drawer) lists every action that applies right now — create files and projects, search, import/export, settings, theme — with keyboard hints. Type to filter, use ↑/↓ and Enter, Escape to close.
- Escape also closes the topmost panel, sheet or prompt.

## Interface
The chrome follows IntelliJ IDEA's New UI:

- **Themes:** Darcula is the default; the moon/sun button at the bottom of the rail (or "Switch theme" in the command palette) switches to IntelliJ Light. The choice is remembered.
- **Toolbar:** folder name, Find in file, Run and the actions menu. Tabs use flat IntelliJ styling with an accent stripe on the active tab.
- **Breadcrumbs:** the path of the current file under the tabs; tap a folder segment to reveal it in the project tree.
- **Status bar:** workspace name, save state, cursor position, line endings, indentation, encoding and language.
- **Tool window rail:** on tablets and landscape screens (720 px and wider) a left rail opens Project, Find in files, Run, Editor settings and the theme switch. The tool window header has New file and the full actions menu.

## Layout, key bar and accessibility
- On tablets and landscape screens (720 px and wider) the project tool window sits beside the editor; the menu button hides or shows it. On phones it stays a slide-out drawer, and dialogs go full-screen instead of centred.
- "Editor settings… > Key bar > Customize…" lets you choose which symbol keys appear for each language. Choices are saved per language and apply when a file of that type is active.
- The interface has screen-reader labels for the tree, tabs, key bar, dialogs and status messages, stronger contrast in both themes, visible keyboard focus, and the Large text option.
- Large files stay responsive: typing does not rebuild the whole document string on every keypress, and autosave waits longer for documents over 200 KB. Workspace searches cache the file index briefly, so repeated searches and Go to file do not re-walk the whole folder each time.

## Finding your way around
- "Go to file…" (Ctrl+P) lists every file in the workspace, filtered by name or path, with nested paths shown.
- "Find in files…" (Ctrl+Shift+F) searches text across all files. Results are grouped by file; tap one to open it at the matching line. Match case is available.
- "Replace all" in the find-in-files panel replaces every match after a confirmation showing how many matches and files will change. Unsaved edits are included, and files are saved immediately.
- Tooling folders (`.git`, `node_modules`, `.gradle`, `.idea`, virtualenvs, `__pycache__`) are skipped, and the walk stops at 4000 files. Files over 600 KB are not searched.

## Inline suggestions
Half-typed code (e.g. `for (`, `def add(a, b`, `fn main(`, `<div>`, `SELECT *`) shows a faded suggestion. Tap it or press Tab (also the Tab key on the key bar) to accept. Rules live in `src/sug.mjs`, one list per language, easy to extend.

## Shortcuts (abbreviations)
Type an abbreviation (`sout`, `psvm`, `fori`, `clg`, `ifmain`, `cw`, `iferr`, `div.card`...) and the full code shows as a faded suggestion. Tap it or press Tab to accept. Eclipse and IntelliJ names both work (`sysout` and `sout`). Open the full list for the current file type from the drawer ("Shortcuts…") or the ⚡ key above the keyboard, and tap any entry to insert it. All shortcuts live in `src/snip.mjs`.
