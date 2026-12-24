# Changelog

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
