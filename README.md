# PyRun Mobile

<p align="center">
  <img src="docs/logo.png" alt="PyRun Mobile logo" width="128">
</p>

**PyRun Mobile** is an offline Python 3.11 editor and runner for Android 8.0 and newer.

Write Python code, tap **Run**, and see the output on your phone or tablet. No account, internet connection, analytics, or storage permission is required.

## Download and install

Download the latest APK from the [GitHub Releases page](https://github.com/asifur41/pyrun-mobile-android/releases/latest).

1. Open the downloaded APK.
2. Allow installation from your browser or file manager if Android asks.
3. Open **PyRun Mobile**.
4. Follow the short first-run tutorial, or replay it later from **Settings → Support**.

The app requires an **ARM64 Android device or emulator** and Android 8.0 (API 26) or newer.

## Getting started

1. Open **Projects**.
2. Create a project or open a built-in sample.
3. Edit the Python file.
4. Tap **Run**.
5. Read the output or enter an answer if the program uses `input()`.

To stop or restart a running program, use the **Stop** or **Restart** buttons.

## Features

### Running Python

- CPython 3.11, including the Python standard library
- Interactive `input()` prompts
- Plain-English error explanations
- A button that jumps from an error to the relevant line
- Optional command-line arguments
- **Stop** that ends the Python process
- Built-in sample programs
- Offline execution with no network access

Each run is limited to:

- 30 seconds of execution time
- Approximately 150 MB of memory growth
- One answer of up to 5 minutes while waiting for `input()`

Time spent waiting for user input does not count toward the 30-second execution limit.

### Editing code

- Python syntax highlighting and current-line highlighting
- Line numbers and word wrap
- Pinch zoom and four code fonts
- Python-aware indentation
- Automatic brackets and quote pairing
- Code snippets and autocomplete
- Undo and redo
- Find and replace, using plain text or regular expressions
- Go-to-line
- Comment or indent selected lines
- Safe formatting that converts tabs to spaces and removes trailing or extra blank lines

The formatter does not change string contents or block structure.

Hardware keyboard shortcuts:

| Action | Shortcut |
|---|---|
| Run | Ctrl+Enter |
| Save | Ctrl+S |
| Find | Ctrl+F |
| Comment | Ctrl+/ |
| Undo | Ctrl+Z |
| Redo | Ctrl+Y |

### Views

- **Split view** displays code and output together. Drag the console title to resize the areas.
- **Flip view** displays code or output one at a time. Swipe sideways or use the **Code / Output** bar.
- On Android, the Back button returns to the code in Flip view.

The app includes a menu for files and projects, plus an editing-tools menu for formatting and navigation.

### Projects

One project can contain several `.py` files. Python files in the same project can import each other, for example:

```python
import helper
```

Projects include:

- Automatic saving
- Recovery if a save is interrupted
- Optional browser-style tabs
- Individual `.py` file import and export
- Project export
- Full-project ZIP backup and restore

### Themes and customization

Choose between Day, Night, Bluish, Greenish, Reddish, or Monokai themes. Monokai includes four color sets.

## Program arguments

Open **Settings → Editor → Program arguments**. An argument box will appear below the toolbar.

Text typed in this box is kept separately for each project. It is not included in ZIP backups.

Values can be read through `sys.argv`:

```python
import sys

print(sys.argv)
```

For example:

```text
report.txt "Jane Doe" 'a b' -n 3
```

Produces:

```text
['main.py', 'report.txt', 'Jane Doe', 'a b', '-n', '3']
```

### Argument rules

- Spaces separate values.
- Single quotes keep everything inside as one value.
- Inside double quotes, `\"` escapes a quotation mark and `\\` escapes a backslash.
- Outside quotes, a backslash makes the next character ordinary.
- Dollar signs, asterisks, pipes, and semicolons are ordinary characters.
- Arguments are not interpreted by a shell.
- An unclosed quote is reported and the program is not run.

Limits:

- 4,000 characters
- 100 values

## Sharing

Open **Menu → Share code…** to share the current file.

A text share can include:

- The file name
- The Python source
- The latest output, if selected

Very long text shares are sent as `.txt` files.

A PNG share contains a bounded-size picture of the code or output. If a file or output is too long, the image marks the lines that are missing.

For privacy, private app-folder names are removed from shared output. Source code is sent exactly as written.

## Backups and files

Projects are stored in the app's private storage.

**Uninstalling PyRun Mobile deletes projects that have not been exported or backed up.**

Before uninstalling the app or changing phones:

1. Open **Project → Back up all projects…**.
2. Save the resulting ZIP outside the app.
3. Restore it later using the app's import feature.

When importing a ZIP:

- **Keep both** keeps the existing project and imports the ZIP project under a different name.
- **Replace** overwrites files with matching names while keeping other files.

ZIP import limits:

- 2,000 entries
- 10 MB per file
- 50 MB unpacked

Folders created by Python scripts are included in backups but are not browsable as project folders in the editor.

## Privacy

PyRun Mobile does not:

- Request an account
- Request storage permission
- Request internet permission
- Use analytics
- Upload project files
- Read files outside projects or files you choose with the file picker

The app works offline. Python network calls raise `OSError`.

No storage permission is needed because the app uses Android's file picker for imports and exports.

Only temporary files created for sharing can be read by another app.

## Deleting data

Open **Settings → Clear temporary files** to remove shared pictures and temporary working files.

Open **Settings → Delete all data** to erase:

- Every project
- Every setting
- Every saved program argument
- Temporary app data

The app asks for confirmation and requires you to type `DELETE`.

Uninstalling the app or deleting its data does not affect files that you exported or backed up elsewhere.

## Troubleshooting

### The app cannot find an imported file

Use **Projects** or the app's file picker to import the file. Files outside the app's private project storage are not discovered automatically.

### A Python program cannot access the internet

This is expected. PyRun Mobile is offline and does not grant Python network access.

### A Python module is missing

PyRun Mobile includes the CPython standard library, but it does not include third-party packages by default.

### A graphical window does not appear

The app does not provide GUI libraries such as `tkinter`. The app is intended for console-style Python programs.

### An APK update will not install

Install the update from the same PyRun Mobile project and ensure the APK is the correct Android architecture.

Back up all projects before making changes to the installation, because uninstalling or deleting app data removes private app projects.

### A large file is not highlighted

Syntax highlighting is disabled for files larger than 200,000 characters.

### Undo history disappeared

Undo history is kept in memory. It is lost when the app closes.

## Known limitations

- No GUI libraries such as `tkinter`
- No third-party packages included by default
- ARM64-only to keep the APK size small
- Folders created by scripts may be included in backups but are not shown in the editor's project browser
- Syntax highlighting is disabled for files over 200,000 characters
- Undo history is lost when the app closes
- The memory limit is checked every 500 ms, so a fast allocation may briefly exceed the limit before it is stopped

## Support

To report a problem:

1. Open **Settings → Support** to replay the tutorial.
2. Check whether the issue is covered above.
3. Create a report on the [GitHub Issues page](https://github.com/asifur41/pyrun-mobile-android/issues).

Include:

- Android version
- Device model
- PyRun Mobile version
- Steps that reproduce the problem
- Any error message or unexpected output

## License

PyRun Mobile is licensed under the [MIT License](LICENSE).

The bundled code fonts are licensed under the SIL Open Font License 1.1. See [licenses.txt](app/src/main/assets/licenses.txt).
