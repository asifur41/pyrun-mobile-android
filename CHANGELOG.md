# Changelog

## 1.5.1

### Fixed
- Changing the theme or the Monokai colours no longer jumps to the editor and back: *Settings* stays on screen

## 1.5.0

### Changed
- The download is about a third smaller
- *Settings* slides in and out
- *Run*, *Stop* and *Restart* are labelled buttons
- Fira Code and Roboto Mono are replaced by Space Mono and Share Tech Mono, which look clearly different
- In Flip view the output slides in as its own screen with a *Back* button, in place of the Code / Output bar, and shows *Running* at once
- The *☰* menu shows every entry without scrolling, and closes the keyboard first
- Python starts in the background when the app opens, so the first Run answers sooner

## 1.4.0

### Added
- A *☰* menu at the top left with files, projects, sample programs, settings, bug report and About
- *Save as*, to copy the current file under a new name
- A *Restart* button while a script runs; *Stop* is now red

### Changed
- The *⋮* menu lists the editing tools directly, without sub-menus
- Two rows of symbol buttons now stay when the keyboard is open (one row only on very low screens)
- Colours can be changed while a script is running: PyRun asks, stops it and applies them
- Opening *Output* while a script waits for input puts the keyboard in the input box

### Fixed
- After a theme change the editor could flash the old colours and show the file as not saved

## 1.3.0

### Added
- Five themes (Day, Night, Bluish, Greenish, Reddish) and a Monokai switch with four colour sets
- Four built-in code fonts: JetBrains Mono, Fira Code, Roboto Mono and Courier Prime
- Browser-like file tabs with a *+* button, switched on in Settings
- Two rows of symbol buttons, with an option to move the most used to the front
- A tutorial on first start, replayable from Settings
- Developer and Support sections, including an email bug report
- Code highlighting, auto-format on Run, auto-save interval and save status settings
- Current line highlight and a line/column status line

### Changed
- Settings is now a full screen
- Auto-save writes every few seconds while you type, instead of waiting for a pause
- Up to 50 files can be open in tabs (was 8); tabs are now off until you switch them on

## 1.2.0

### Added
- Flip view (code and output one at a time) alongside the existing Split view, which now keeps both panes usable
- Share the current file as text or a PNG picture, optionally with the latest output
- Optional program arguments passed to `sys.argv`
- Settings grouped into folding sections; descriptions for the sample programs
- *Clear temporary files* and *Delete all data*
- New launcher icon

### Changed
- Releases are published by their own workflow, `release.yaml`
- Sharing output from the console no longer includes private app folder names

## 1.1.0

### Added
- Interactive `input()` with an input box, `EOF` button and echo; time spent waiting does not count against the 30 s limit
- Undo/redo, find and replace (regex), go to line, comment/indent lines, format, snippets, bracket pairing
- Tabs, rename file, rename/delete project, project ZIP export, full backup and import
- Settings (theme, text size, line numbers, wrap, typing helpers, auto-save), pinch zoom, Light and Monokai themes
- Resizable console with copy and share, error hints and "go to line"
- Sample programs and a first-run tour
- Releases published by CI from version tags

### Fixed
- A very long string literal could overflow the highlighter's regular expression
