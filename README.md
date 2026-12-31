# PyRun Mobile

<img src="docs/logo.png" width="96" alt="PyRun logo">

An offline Python editor and runner for Android 8.0+. Write Python, tap ▶, see the output. No account, no network, no analytics.

## Features

**Run**
- Full CPython 3.11 standard library (via [Chaquopy](https://chaquo.com/chaquopy/))
- Interactive `input()`: a box appears under the output while the script waits (`EOF` ends input)
- Errors come with a plain-English hint and a button that jumps to the failing line
- Limits per run: **30 s** of running time (time spent waiting for your input is not counted; a single answer may take up
  to 5 minutes) and **150 MB** memory growth (best-effort)
- Stop button that really stops: Python runs in its own process, which is killed on stop/timeout
- Optional program arguments, read by scripts from `sys.argv` (see below)

**View and share**
- *Split view* (the default): code and output together; drag the console title to resize
- *Flip view*: one at a time; swipe sideways or use the **Code / Output** bar (Back returns to the code)
- *☰ → Share code…*: the current file as text or a PNG picture, with or without the latest output
- A *☰* menu for files, projects and the app; the *⋮* menu holds the editing tools
- *Stop* and *Restart* buttons while a script runs

**Edit**
- Syntax highlighting, current-line highlight, line numbers, word wrap, pinch zoom, four code fonts
- Python-aware auto-indent, bracket and quote pairing, snippets, autocomplete, two rows of symbol buttons (most used first)
- Undo/redo, find and replace (plain or regex), go to line, comment/indent selected lines
- A safe formatter: tabs to spaces, trailing and extra blank lines. It never changes string contents or block structure
- Hardware keyboard: Ctrl+Enter run, Ctrl+S save, Ctrl+F find, Ctrl+/ comment, Ctrl+Z / Ctrl+Y undo/redo

**Projects**
- Several `.py` files per project (`import helper` works), optional browser-like tabs with a **+** button
- Auto-save, plus recovery of a save that was interrupted
- Import/export `.py` files; export a project or back up everything as a ZIP, and import it again
- Built-in sample programs with short descriptions
- Day, Night, Bluish, Greenish and Reddish themes, or Monokai with four colour sets
- A tutorial on first start, replayable from *Settings → Support*
- Settings in folding sections, including *Clear temporary files* and *Delete all data*

No storage permission is needed (files move through the system file picker) and there is no `INTERNET` permission;
network calls from Python raise `OSError`.

## Your files and backups

Projects live in the app's private storage, so **uninstalling the app deletes them**. Use *Project → Back up all
projects…* first. When importing a ZIP, *Keep both* imports a clashing project under a new name; *Replace* overwrites
files with the same name and keeps the others. Limits: 2000 entries, 10 MB per file, 50 MB unpacked.

## Program arguments

Turn on *Settings → Editor → Program arguments*. A box appears under the toolbar, and its text is kept per project
(it is not part of ZIP backups). `sys.argv[0]` is the file name and the values follow it:

```
report.txt "Jane Doe" 'a b' -n 3     ->  ['main.py', 'report.txt', 'Jane Doe', 'a b', '-n', '3']
```

Spaces separate values. Single quotes keep everything inside. Inside double quotes `\"` and `\\` are escapes, and
outside quotes a backslash makes the next character ordinary. An unclosed quote is reported and nothing runs. No shell
is involved: `$`, `*`, `|` and `;` are ordinary characters. Limits: 4000 characters, 100 values.

## Sharing

Text shares carry the file name, the source and, if you tick it, the output under its own heading; very long text is
sent as a `.txt` file. A PNG has a bounded size: a long file is cut at the bottom (long output at the top), and the
picture says how many lines are missing. Private app folder names are removed from shared **output**; your source is
sent exactly as you wrote it. The only files other apps can read are the temporary ones made for a share.

## Deleting data

*Clear temporary files* removes shared pictures and working files. *Delete all data* erases every project, setting and
saved argument after a confirmation and typing `DELETE`; files you exported elsewhere are not touched.

## Build

Requirements: JDK 17, Android SDK (API 34), Python 3 on `PATH` (Chaquopy needs it at build time).

```bash
python3 -m unittest discover -s app/src/test/python   # runner.py tests
./gradlew testDebugUnitTest                          # JVM unit tests
./gradlew assembleDebug                              # app/build/outputs/apk/debug/app-debug.apk
```

CI (`.github/workflows/build-apk.yml`) runs these on every push and pull request to `main` and uploads the debug APK.
A signed release APK is built on `main` when the signing secrets below are all set.

The launcher icon is generated from `art/pyrun-logo.jpg` by `python3 art/make_icons.py` (needs Pillow).

The app is `arm64-v8a` only to keep the APK small. To run on an x86_64 emulator, change `abiFilters` in
`app/build.gradle.kts` to `listOf("arm64-v8a", "x86_64")`.

## Releasing

One-time setup: add these repository secrets (*Settings → Secrets and variables → Actions*). Keep the key file and its
passwords safe and never commit them: Android only accepts an update signed with the **same key**.

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | the keystore file, encoded with `base64 -w0 release.jks` |
| `KEYSTORE_PASSWORD` | password of the keystore |
| `KEY_ALIAS` | name of the key inside it |
| `KEY_PASSWORD` | password of that key |

To make a key: `keytool -genkeypair -v -keystore release.jks -alias pyrun -keyalg RSA -keysize 4096 -validity 10000`.

For each release:

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`, and give the changelog section the heading
   `## <versionName>`.
2. Merge to `main` and wait for the build to pass.
3. `git tag v1.3.0 && git push origin v1.3.0` (the tag must match `versionName`).

`.github/workflows/release.yaml` then runs the same build and tests, signs the APK, checks that no Android permission
slipped in and that it is not signed with the debug key, and publishes a GitHub release with the APK and its SHA-256
checksum. The release notes are that changelog section, or GitHub's generated notes if there is none. The release fails
if any signing secret is missing.

## Architecture

```
 UI process                                    :python process
 CodeEditorActivity -> RuntimeExecutor         ExecutionService
        -> PythonEngine --run, input lines-->    runner.py (exec user code)
           TimeoutGuard  <--output, asks---      OutputSink, InputChannel, watchdog
 on timeout/stop: kill the :python process, rebind on next run
```

`editor/` and `files/` keep their logic in plain Kotlin classes with JVM tests; `ui/` holds the screen's parts.

## Limitations

- No GUI libraries (`tkinter`), no third-party packages by default
  (add them in `chaquopy { defaultConfig { pip { install("...") } } }` in `app/build.gradle.kts`)
- Folders created by scripts are kept in ZIP backups but are not browsable in the editor
- Highlighting is turned off for files over 200,000 characters
- Undo history is kept in memory and is lost when the app is closed
- The memory limit is polled every 500 ms, so a very fast allocation can overshoot before it is stopped

## License

MIT, see [LICENSE](LICENSE). The bundled code fonts are under the SIL Open Font License 1.1; see
[licenses.txt](app/src/main/assets/licenses.txt).
