# Pocket Code — Native Android App (Phase 1: Foundation)

This is the native Kotlin + Jetpack Compose rewrite of Pocket Code
(package `com.pocketcode.app`, version `1.4.0`, versionCode `18`).

The shipping app is a Capacitor 6 WebView shell built from `www/` and `src/`
at the repo root. That legacy bundle is kept as a behavioral reference only;
it is **not** part of the native APK and is not committed here.

## Phase 1 status — complete (gate: open folder, edit, autosave, rotate)

- Gradle/Compose setup: AGP 8.7.3, Gradle wrapper 8.9, Kotlin 2.1.21 +
  Compose compiler 2.1.21, Compose BOM 2025.06.01 (Material3 1.3.2),
  compileSdk/targetSdk 35, minSdk 24, JDK 17 toolchain.
- Legacy XML/native UI code removed; single Compose activity (`MainActivity`).
- Themes: Darcula (default) and IntelliJ Light; Inter UI font + JetBrains
  Mono editor font (SIL OFL 1.1).
- Adaptive shell: compact (<600 dp) drawer + bottom-bar sheets + floating Run
  FAB for HTML; ≥600 dp/landscape tool rail + docked sidebar. Bottom bar and
  FAB animate out while the IME is visible; content uses
  `navigationBarsPadding()` when IME is closed; key bar pinned above
  `imePadding()`.
- SAF open folder (`OpenDocumentTree`, persisted), app-private workspace
  mirror, syncer v1 (autosave debounce 400 ms / 1200 ms >200 KB, external
  change detection + conflict prompt).
- Sora Editor (`io.github.Rosemoe.sora-editor:editor:0.23.6`, LGPL-2.1)
  wrapper with 18-language highlighting, tabs, breadcrumbs, status bar, key
  bar + per-language customization, hardware shortcuts.
- Recents (8) / pinned (12) / welcome dashboard; inline suggestions +
  abbreviations; file tree create/rename/delete; find-in-file.
- DataStore settings; `KeyBarConfig`, `ProjectLists`, `ConflictResolver`,
  `SaveCoordinator`, `WorkspaceSyncer`.

## Build (command line)

```bash
cd native-app
JAVA_HOME=/home/kaz/tools/jdk17 ./gradlew assembleDebug testDebugUnitTest --console=plain
```

- `assembleDebug` → `native-app/app/build/outputs/apk/debug/app-debug.apk`
- `testDebugUnitTest` → JVM unit tests under `app/src/test/...`
- Requires: Android SDK at `/home/kaz/tools/sdk` (`local.properties` is
  untracked/ignored — create it yourself pointing `sdk.dir` there),
  JDK 17 at `/home/kaz/tools/jdk17`. No `sudo` needed.
- The Gradle wrapper (`gradlew`) is committed; no Android Studio required.

## Verified (Phase 1)

```
BUILD SUCCESSFUL
:app:compileDebugKotlin   (clean, no warnings/errors)
:app:assembleDebug        → app-debug.apk (~12.9 MB)
:app:testDebugUnitTest    66 tests, 0 failures
```

No device/emulator was available for a runtime smoke test (`adb devices`
returned an empty list), so the APK is build-verified but not
device-verified.

## Project structure

```
native-app/
├── app/
│   ├── src/main/
│   │   ├── AndroidManifest.xml
│   │   ├── java/com/pocketcode/app/
│   │   │   ├── MainActivity.kt            # entry: edge-to-edge, key events, shortcuts
│   │   │   ├── PocketApp.kt               # Application subclass
│   │   │   ├── AppContainer.kt            # DI-ish container (ViewModel factory)
│   │   │   ├── MainViewModel.kt           # single UI state + all actions
│   │   │   ├── MainUiState.kt             # immutable UI state
│   │   │   ├── data/
│   │   │   │   ├── projects/              # ProjectModels, ProjectRepository
│   │   │   │   ├── settings/              # AppSettings, KeyBarConfig, SettingsRepository
│   │   │   │   └── workspace/             # ConflictResolver, SaveCoordinator, WorkspaceSyncer
│   │   │   ├── editor/                    # LanguageRegistry, SyntaxTokenizer, InlineSuggestions,
│   │   │   │   │   Abbreviations, EditorTextOps, PocketLanguage, PocketColorScheme
│   │   │   ├── ui/
│   │   │   │   ├── editor/EditorPane.kt   # Sora Editor AndroidView wrapper
│   │   │   │   ├── shell/                 # PocketRoot, WideRail, Compact shell, BottomBar, Header, KeyBar
│   │   │   │   ├── dialogs/Dialogs.kt
│   │   │   │   ├── files/FileTreePanel.kt
│   │   │   │   ├── panels/Panels.kt
│   │   │   │   ├── search/SearchOverlays.kt
│   │   │   │   ├── settings/SettingsOverlays.kt
│   │   │   │   ├── shortcuts/ShortcutDispatcher.kt
│   │   │   │   ├── theme/                 # Theme.kt, Components.kt, PocketIcons.kt
│   │   │   │   └── welcome/WelcomeScreen.kt
│   │   │   └── CommonUi.kt
│   │   ├── res/
│   │   │   ├── drawable/                  # launcher/action icons (XML vector drawables)
│   │   │   ├── font/                      # Inter + JetBrains Mono TTFs (OFL 1.1)
│   │   │   ├── mipmap-*                   # launcher icons
│   │   │   ├── values/strings.xml, themes.xml
│   │   │   └── xml/file_paths.xml         # FileProvider paths
│   │   └── res/... (generated)
│   └── build.gradle.kts
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew / gradlew.bat
├── gradle/wrapper/
└── local.properties                       # untracked, ignored (you create it)
```

## Third-party notices

- Sora Editor 0.23.6 — LGPL v2.1
- Inter / JetBrains Mono fonts — SIL Open Font License 1.1

See `docs/THIRD_PARTY_NOTICES.md` for full license texts and attribution.

## Roadmap after Phase 1

Phase 2 adds project tools (import/export zip, multi-pick, templates, new
project flow, search everywhere, go to file/line, find in files, structure,
problems, lint, markdown preview, CSS tools). Phase 3 adds run engines
(QuickJS, Python, SQL, Lua, terminal), Phase 4 adds Live Preview, and later
phases add the Java engine, Tier-3 Linux env, and Judge0 fallback.

See `docs/NATIVE_MIGRATION.md` for the full 7-phase plan.

## License

MIT License (the app code). Third-party components keep their own licenses;
see Third-party notices above.