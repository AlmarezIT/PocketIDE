<p align="center">
  <img src="docs/screenshots/icon.png" width="104" height="104" alt="Pocket Code app icon">
</p>

<h1 align="center">Pocket Code</h1>

<p align="center"><b>A real code editor for Android — with an IntelliJ IDEA–style interface.</b></p>

<p align="center">
  <img alt="Android 5.1+" src="https://img.shields.io/badge/Android-5.1%2B-3DDC84?style=flat-square&logo=android&logoColor=white">
  <img alt="Version 1.14.1" src="https://img.shields.io/badge/version-1.14.1-3574F0?style=flat-square">
  <img alt="APK 5.2 MB" src="https://img.shields.io/badge/APK-5.2%20MB-6AAB73?style=flat-square">
  <img alt="No account needed" src="https://img.shields.io/badge/account-not%20required-9DA0A8?style=flat-square">
</p>

<p align="center"><i>Open a folder. Write code. Run it. Everything stays on your phone.</i></p>

<p align="center">
  <img src="docs/screenshots/feature-graphic.png" alt="Pocket Code — code anywhere" width="100%">
</p>

---

## Screenshots

| Dark (default) | Light | Search Everywhere |
|:--:|:--:|:--:|
| <img src="docs/screenshots/01-editor-dark.png" width="220" alt="Editor with Darcula dark theme"> | <img src="docs/screenshots/02-editor-light.png" width="220" alt="Editor with IntelliJ Light theme"> | <img src="docs/screenshots/03-search-everywhere.png" width="220" alt="Search Everywhere command palette"> |
| **Darcula, with breadcrumbs and symbol key bar** | **IntelliJ Light** | **Every action, one search** |

| New project | Find in files | Tablet layout |
|:--:|:--:|:--:|
| <img src="docs/screenshots/04-new-project.png" width="220" alt="New project template picker"> | <img src="docs/screenshots/05-find-in-files.png" width="220" alt="Find in files results"> | <img src="docs/screenshots/06-tablet.png" width="220" alt="Tablet layout with tool window rail"> |
| **18 languages, ready-made projects** | **Search and replace across the folder** | **Tool window rail from 720 px** |

| Live Preview | Structure | Problems |
|:--:|:--:|:--:|
| <img src="docs/screenshots/01-editor-dark.png" width="220" alt="Live Preview with auto-reload"> | <img src="docs/screenshots/06-structure.png" width="220" alt="Structure panel with functions/classes"> | <img src="docs/screenshots/08-problems.png" width="220" alt="Problems panel with lint errors"> |
| **Live Preview (auto-reload, CSS hot-swap, console)** | **Structure (functions/classes, jump to line)** | **Problems (lint errors/warnings, tap to jump)** |

| Bottom Bar | Run Dropdown | Recent |
|:--:|:--:|:--:|
| <img src="docs/screenshots/03-files.png" width="220" alt="Bottom bar with 6 sheets"> | <img src="docs/screenshots/07-output.png" width="220" alt="Run dropdown with browser option"> | <img src="docs/screenshots/04-recent.png" width="220" alt="Recent files panel"> |
| **Bottom Bar (6 sheets)** | **Run Dropdown (app/file/browser)** | **Recent Files** |

---

## About this app

Pocket Code turns your phone or tablet into a small IDE. Open any folder from device storage and you get a project tree, tabs, breadcrumbs, syntax highlighting, project-wide search and replace, and starter templates for 18 languages — with no account, no cloud and no import step. Your files stay exactly where they are.

The interface follows IntelliJ IDEA's New UI: **Darcula** dark by default, **IntelliJ Light** when you want it, a full-width toolbar, flat accent tabs, breadcrumbs, and a segmented status bar. On tablets and landscape screens a tool window rail opens the project tree, search, run, settings and the theme switch. On phones the layout stays thumb-friendly, with a symbol key bar above the keyboard and full-screen dialogs.

Pocket Code is made for editing real projects on Android. It does not bundle a compiler or download packages: it creates and edits the dependency and build files, and you build on your computer when you are ready.

## Features

- **Your folders, your files** — Open any folder through Android's Storage Access Framework. Files are edited in place with autosave and external-change detection. Create, rename, move and delete files or folders; import files and export whole projects as zip.
- **18 languages** — HTML, CSS, JavaScript (and TypeScript/JSX), Python, PHP, Java, Kotlin, C, C++, C#, Rust, Go, SQL, Markdown, JSON, YAML, XML and plain text, each with syntax highlighting and a language-specific symbol key bar.
- **IntelliJ IDEA interface** — Darcula and Light themes, toolbar, accent tabs, breadcrumbs, status bar, and a tool window rail on tablets. The theme and key-bar layout are remembered across launches.
- **Project templates** — Create a project from the drawer: HTML website, Node.js, TypeScript, Python, PHP, Java with Maven (`pom.xml`, `src/main/java`, JUnit test), Java Swing GUI with form designer, Kotlin with Gradle, C, C++, C#, Rust with Cargo, Go, SQL, Markdown, JSON, YAML, XML and plain text. Every project also gets a README with its build/run commands.
- **Swing GUI designer** — WindowBuilder-style drag-and-drop designer for Java Swing. Add labels, buttons, text fields, lists, sliders, panels and more, drag or resize with alignment guides, edit properties, wire declarative button/field/list/slider actions, then try the form in an interactive in-app Preview. The form model (`<Name>.form.json`) is the source of truth and generates a standard, dependency-free `<Name>.java` with a `main` method.
- **Find your way fast** — Go to file, Go to line, Search Everywhere command palette, Find in file, and Find & Replace across the whole project with match case and Replace all.
- **Live Preview (VS Code Live Server style)** — Auto-reload on save (800 ms), CSS hot-swap without full reload, JavaScript console capture (log/error/warn) in preview panel. Floating Run button with dropdown: Run app, Run current file, Open in browser.
- **Real-time linting (20+ languages)** — Error/warning/info squiggles while typing for JavaScript/TypeScript, Python, Java, C/C++, C#, Rust, Go, PHP, Kotlin, HTML, CSS, JSON, SQL, Markdown, YAML, XML. Tap a problem in the Problems panel to jump to the line.
- **Structure panel** — Functions, classes, methods extracted from the syntax tree (CodeMirror's syntax tree). Tap to jump to definition.
- **Problems panel** — All lint diagnostics aggregated: errors, warnings, info. Tap to jump to the offending line.
- **Recent files panel** — Quick access to recently edited files from the welcome screen or bottom bar.
- **Run and preview** — Run JavaScript files in a built-in Run panel, preview HTML pages directly in the app (or open in external browser), and play Swing forms in the interactive form Preview.
- **Coding helpers** — Code folding, bracket matching, auto-close brackets, inline suggestions for half-typed code, and IntelliJ/Eclipse-style abbreviations (`sout`, `psvm`, `fori`, `clg`, `ifmain`, …). The ⚡ key opens shortcuts for the active language.
- **Phones and tablets** — Bottom bar with 6 sheets (Files, Recent, Search, Structure, Output, Problems) on phones; fixed tool window rail and side panel from 720 px; large-text mode, visible focus and screen-reader labels throughout.
- **Hardware keyboards** — Ctrl+S, Ctrl+P, Ctrl+Shift+P, Ctrl+F, Ctrl+Shift+F/H, Ctrl+B, Ctrl+W, Ctrl+G, Ctrl+/, Alt+Up/Down to move a line, Shift+Alt+Down to duplicate it.
- **No accounts, no telemetry** — No sign-up, no analytics, no ads. Files are never uploaded anywhere; anything leaving the app is only what you explicitly share or export.

## Download

Pocket Code is not on Google Play yet. [**Download the latest APK**](https://github.com/AlmarezIT/PocketIDE/releases/latest) from GitHub Releases and install it on an Android 5.1+ device (you may need to allow installs from unknown sources).

Every push to `main` automatically bumps the version, builds `pocket-code-v<version>.apk`, commits the updated version files and README, and publishes a GitHub Release with the APK and generated release notes. Older builds and per-commit artifacts are available under the [Build & Release APK workflow](https://github.com/AlmarezIT/PocketIDE/actions/workflows/build-apk.yml).

Current version: **1.14.1** (versionCode 19) · APK ~5.2 MB · Android 5.1–14+.

## Permissions and privacy

- **Files:** Pocket Code asks Android for access to the folder you pick with the system folder picker. It can only read and edit inside folders you have chosen. Files are not copied into a private app sandbox.
- **Internet:** declared for the embedded WebView and for HTML/JavaScript previews that load remote resources. The UI loads the Inter and JetBrains Mono fonts from Google Fonts when online (system fonts are used offline). Pocket Code itself collects and sends no data.
- **No ads, analytics or crash-reporting SDKs.**
- A Play Store listing kit (copy, asset list and release checklist) lives in [`docs/STORE_LISTING.md`](docs/STORE_LISTING.md).
- Screenshots use a sample project (`weather-app`) to show the editor.

---

<details>
<summary><b>User guide</b></summary>

### Opening a folder
On first launch there is no workspace: tap "Open folder…" in the middle of the screen (or in the Project drawer) and pick any folder in phone storage (Downloads, Documents, SD card) with the Android folder picker. Access is kept across launches, so the last folder and its tabs reopen.

- Files are read and written in place, with autosave and a dot on tabs that have unsaved changes.
- Nested folders: create, rename, move and delete from the ⋯ menu on each row.
- Zip import and export for moving whole projects.
- Files changed outside the app are detected when you return to it and offered for reload.
- "Close folder" leaves the workspace empty; open a folder again whenever you want.

This needs the native plugin in `android/app/src/main/java/com/pocketcode/app/FolderPlugin.java` (Storage Access Framework), so it works in the Android app but not in a plain browser.

### Starting a project
With a folder open, tap "+ New project…" in the drawer, enter a name and pick a template. Pocket Code creates the project folder, its starter files and the dependency/build files for that ecosystem, then opens the entry file:

- **Web:** HTML website with linked CSS and JavaScript.
- **Scripts:** Node.js, TypeScript, Python and PHP, with `package.json`, `tsconfig.json`, `requirements.txt` or `composer.json`.
- **JVM:** Java with Maven (`pom.xml`, `src/main/java`, JUnit test), Java Swing GUI (`Main.form.json` + `Main.java`) and Kotlin with Gradle.
- **Compiled:** C, C++, C#, Rust and Go, with Makefiles, `Cargo.toml`, `go.mod` or a `.csproj`.
- **Data:** SQL schema and queries, Markdown notes, JSON, YAML, XML and plain text.

Dependencies are declared in the project files, but the phone editor does not download packages or run builds — install dependencies and build on a computer when you are ready.

### Swing GUI designer
Open a `.form.json` form file, tap **Design UI** on a `.java` file, or create a **Java Swing GUI** project to build a window visually:

- **Design tab:** tap a component in the palette to add it, or drag its grip onto the form. Drag components on the canvas to move them; use the eight handles to resize, with alignment guides snapping to edges, centers and the form bounds. The Properties panel edits the variable name, text, position and size, font, colors, enabled/visible state, tooltip, and type-specific options (items, range, selected, editable, line wrap). Delete, Duplicate, Forward and Back are one tap away; a hardware keyboard can also use arrows, Delete, Ctrl+D and Escape.
- **Actions:** buttons, check boxes, radio buttons, text fields (Enter), combo boxes, lists and sliders can run declarative actions in order: show a message dialog, set another component's text, append a line to a text area, show/hide, enable/disable, or exit the window. Actions map directly to Swing listeners in the generated Java.
- **Preview tab:** play the form interactively with real input, toggles, selection, slider movement, message dialogs and exit/restart. Preview and generated code are driven by the same form model.
- **Generated code:** `<Name>.form.json` is the source of truth and `<Name>.java` is regenerated with every edit. The Java is plain Swing with no external dependencies and runs on a computer with `javac <Name>.java` then `java <Name>`. Form width/height describe the content area; the generated `JFrame` adds space for the title bar and borders.
- **Limits:** the in-app preview covers the declarative actions above, not hand-written Java code. Pocket Code does not run Java on the phone; edit custom logic in the `.java` file and run it on a PC. If the form JSON is invalid, use **Edit as text** to repair it.

### Editor essentials
- Find & replace from the magnifier: match case, next/previous, replace one, replace all.
- Code folding and line numbers, toggleable.
- "Editor settings…" in the drawer: font size 12–24, tab size 2/4/8, word wrap, line numbers & folding, and **Large text** for bigger controls and labels. Saved across launches.
- "Go to line…" in the drawer, or Ctrl+G with a hardware keyboard.
- Key bar `//` toggles a line comment; Ctrl+/ also works with a hardware keyboard.
- Ctrl+F opens find, Alt+Up/Down moves a line, Shift+Alt+Down duplicates it.

### Hardware keyboards and commands
- Ctrl+S saves now, Ctrl+P opens Go to file, Ctrl+Shift+P opens the command palette, Ctrl+B toggles the sidebar, Ctrl+W closes the tab. Ctrl+Shift+F and Ctrl+Shift+H open find and replace in files.
- The command palette (also in the drawer) lists every action that applies right now — create files and projects, search, import/export, settings, theme — with keyboard hints. Type to filter, use ↑/↓ and Enter, Escape to close.
- Escape also closes the topmost panel, sheet or prompt.

### Layout, key bar and accessibility
- On tablets and landscape screens (720 px and wider) the project tool window sits beside the editor; the menu button hides or shows it. On phones it stays a slide-out drawer, and dialogs go full-screen instead of centred.
- "Editor settings… > Key bar > Customize…" lets you choose which symbol keys appear for each language. Choices are saved per language and apply when a file of that type is active.
- The interface has screen-reader labels for the tree, tabs, key bar, dialogs and status messages, stronger contrast in both themes, visible keyboard focus, and the Large text option.
- Large files stay responsive: typing does not rebuild the whole document string on every keypress, and autosave waits longer for documents over 200 KB. Workspace searches cache the file index briefly, so repeated searches and Go to file do not re-walk the whole folder each time.

### Finding your way around
- "Go to file…" (Ctrl+P) lists every file in the workspace, filtered by name or path, with nested paths shown.
- "Find in files…" (Ctrl+Shift+F) searches text across all files. Results are grouped by file; tap one to open it at the matching line. Match case is available.
- "Replace all" in the find-in-files panel replaces every match after a confirmation showing how many matches and files will change. Unsaved edits are included, and files are saved immediately.
- Tooling folders (`.git`, `node_modules`, `.gradle`, `.idea`, virtualenvs, `__pycache__`) are skipped, and the walk stops at 4000 files. Files over 600 KB are not searched.

### Inline suggestions
Half-typed code (e.g. `for (`, `def add(a, b`, `fn main(`, `<div>`, `SELECT *`) shows a faded suggestion. Tap it or press Tab (also the Tab key on the key bar) to accept. Rules live in `src/sug.mjs`, one list per language, easy to extend.

### Shortcuts (abbreviations)
Type an abbreviation (`sout`, `psvm`, `fori`, `clg`, `ifmain`, `cw`, `iferr`, `div.card`...) and the full code shows as a faded suggestion. Tap it or press Tab to accept. Eclipse and IntelliJ names both work (`sysout` and `sout`). Open the full list for the current file type from the drawer ("Shortcuts…") or the ⚡ key above the keyboard, and tap any entry to insert it. All shortcuts live in `src/snip.mjs`.

### New Mobile UI (v1.14+)

Pocket Code 1.14 introduces a completely redesigned mobile interface:

**Header** — Project badge, name with switcher arrow, "Saved · language" status, problems count, overflow menu (⋯).

**Tabs** — Rounded (14px), file-type color badge, accent underline on active tab, close button.

**Bottom Bar (phones)** — 6 sheets: Files, Recent, Search, Structure, Output, Problems. Tap to open, swipe down/back/tap-outside to close.

**Floating Run Button** — Gradient background, dropdown menu: Run app, Run current file, Open in browser.

**Live Preview** — Auto-reload on save (800 ms), CSS hot-swap without full reload, console capture (log/error/warn) in preview panel.

**Sheets** — All panels (Files, Recent, Search, Structure, Output, Problems) open as bottom sheets with drag handle, 28px top radius, swipe down/back/tap-outside to close.

**Run Button Dropdown** — For HTML files: Run app, Run current file, Open in browser. Tap the run button arrow to choose.

**Keyboard Handling** — Bottom bar and Run button auto-hide when keyboard opens; symbol key bar appears above keyboard.

**Project Switcher** — Tap project name in header to see recent folders, create new project.

**Settings** — "Open HTML in browser" toggle in Editor Settings.

</details>

<details>
<summary><b>Build from source and project internals</b></summary>

### Get the APK (no Android Studio needed)
1. Push this folder to a new GitHub repo and enable Actions (workflow write permissions are needed so the release job can commit the version bump).
2. Actions tab > "Build & Release APK" (also runs on every push to `main`).
3. Download the APK from the latest GitHub Release, or grab `pocket-code-apk` from the workflow run artifacts.

### Automated releases and versioning
The release workflow bumps the patch version by default on every push to `main`. Start a commit subject with `feat:` (or `minor:`) for a minor bump, `major:` or include `BREAKING CHANGE` for a major bump, or run the workflow manually and choose the bump type.

The script (`scripts/release.mjs`) updates `package.json`, `package-lock.json`, `android/app/build.gradle` (`versionName` and `versionCode`), and the version/APK-size badges in `README.md`. It then commits the bump with `[skip ci]`, tags `v<version>`, and creates the GitHub Release with the APK attached and release notes generated from the commits since the previous tag.

### Build in Android Studio
1. `npm install`
2. `npm run sync`
3. `npx cap open android`, then Run.

### Where things live
- `src/app.js`: editor and app logic (CodeMirror 6), header/tabs/bottom bar/sheets/run logic. After editing run `npm run sync`.
- `src/lint.mjs`: linters for 20+ languages (JS/TS, Python, Java, C/C++, C#, Rust, Go, PHP, Kotlin, HTML, CSS, JSON, SQL, MD, YAML, XML).
- `src/templates.js`: the project templates and their READMEs.
- `src/swing.js`, `src/swing-render.js`, `src/designer.js`: Swing form model, Java code generator, component renderer and the designer/preview UI.
- `src/converter.mjs`: Java Swing importer (.java → .form.json).
- `src/folder.js`: Capacitor bridge to the native Storage Access Framework plugin.
- `src/snip.mjs`, `src/sug.mjs`: abbreviations and inline suggestions.
- `www/index.html`: layout, themes, inline icon sprite, HTML structure for header/tabs/bottom bar/sheets.
- `docs/`: store-style screenshots and listing copy (`docs/STORE_LISTING.md`).
- The app starts with no files and no built-in samples. Open a folder to start; files are saved as real files in that folder. Use "Import files" to bring files in and "Share current file" to send one out.

</details>
