# PyRun Mobile

An offline Python editor and runner for Android 8.0+. Write Python, tap ▶, see the output. No account, no network, no analytics.

## Features

**Run**
- Full CPython 3.11 standard library (via [Chaquopy](https://chaquo.com/chaquopy/))
- Interactive `input()`: a box appears under the output while the script waits (`EOF` ends input)
- Errors come with a plain-English hint and a button that jumps to the failing line
- Limits per run: **30 s** of running time (time spent waiting for your input is not counted; a single answer may take up
  to 5 minutes) and **150 MB** memory growth (best-effort)
- Stop button that really stops: Python runs in its own process, which is killed on stop/timeout

**Edit**
- Syntax highlighting, line numbers, word wrap, pinch zoom, text-size setting
- Python-aware auto-indent, bracket and quote pairing, snippets, autocomplete, symbol bar
- Undo/redo, find and replace (plain or regex), go to line, comment/indent selected lines
- A safe formatter: tabs to spaces, trailing and extra blank lines. It never changes string contents or block structure
- Hardware keyboard: Ctrl+Enter run, Ctrl+S save, Ctrl+F find, Ctrl+/ comment, Ctrl+Z / Ctrl+Y undo/redo

**Projects**
- Several `.py` files per project (`import helper` works), tabs for open files
- Auto-save, plus recovery of a save that was interrupted
- Import/export `.py` files; export a project or back up everything as a ZIP, and import it again
- Built-in sample programs, Dark / Light / Monokai themes

No storage permission is needed (files move through the system file picker) and there is no `INTERNET` permission;
network calls from Python raise `OSError`.

## Your files and backups

Projects live in the app's private storage, so **uninstalling the app deletes them**. Use *Project → Back up all
projects…* first. When importing a ZIP, *Keep both* imports a clashing project under a new name; *Replace* overwrites
files with the same name and keeps the others. Limits: 2000 entries, 10 MB per file, 50 MB unpacked.

## Build

Requirements: JDK 17, Android SDK (API 34), Python 3 on `PATH` (Chaquopy needs it at build time).

```bash
python3 -m unittest discover -s app/src/test/python   # runner.py tests
./gradlew testDebugUnitTest                          # JVM unit tests
./gradlew assembleDebug                              # app/build/outputs/apk/debug/app-debug.apk
```

CI (`.github/workflows/build-apk.yml`) runs these on every push and pull request to `main` and uploads the debug APK.
A signed release APK is built on `main` when the repo secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`,
`KEY_ALIAS` and `KEY_PASSWORD` are set.

The app is `arm64-v8a` only to keep the APK small. To run on an x86_64 emulator, change `abiFilters` in
`app/build.gradle.kts` to `listOf("arm64-v8a", "x86_64")`.

## Releasing

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts` and update `CHANGELOG.md`.
2. Merge to `main` and wait for the build to pass.
3. `git tag v1.1.0 && git push origin v1.1.0` (the tag must match `versionName`).

CI builds, signs, checks that no Android permission slipped in, and publishes a GitHub release. Android only accepts an
update that is signed with the **same key** and has a higher `versionCode`, so keep the key file and its passwords safe.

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

MIT, see [LICENSE](LICENSE).
