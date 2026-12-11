# Pocket Code

Mobile code editor: VS Code features, JetBrains look. Android app built with Capacitor and CodeMirror 6.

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
- Files are saved as real files in the app workspace folder. Use "Import files" to bring files in and "Share current file" to send them out.

## Inline suggestions
Half-typed code (e.g. `for (`, `def add(a, b`, `fn main(`, `<div>`, `SELECT *`) shows a faded suggestion. Tap it or press Tab (also the Tab key on the key bar) to accept. Rules live in `src/sug.mjs`, one list per language, easy to extend.

## Shortcuts (abbreviations)
Type an abbreviation (`sout`, `psvm`, `fori`, `clg`, `ifmain`, `cw`, `iferr`, `div.card`...) and the full code shows as a faded suggestion. Tap it or press Tab to accept. Eclipse and IntelliJ names both work (`sysout` and `sout`). Open the full list for the current file type from the drawer ("Shortcuts…") or the ⚡ key above the keyboard, and tap any entry to insert it. All shortcuts live in `src/snip.mjs`.
