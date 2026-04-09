# Rich Text Editor Bug Fixes

**Branch:** `v3/3.4-rich_editor`
**Date:** 2026-03-28 → 2026-03-31

---

## Session 1: Initial Bug Fixes (2026-03-28)

### Problem: Circular Sync Loop (Root Cause of Multiple Bugs)
Every keystroke triggered: `richTextState → snapshotFlow → VM → LiveData → setHtml() → cursor reset`. This destroyed cursor position, broke list continuation, and corrupted undo/redo.

### Fix: One-Way Sync + Comparison Check
- **Removed** bidirectional sync (`LaunchedEffect(contentFromVm)` that called `setHtml()` on every VM update)
- **Editor → VM only**: `snapshotFlow { richTextState.toHtml() }.debounce(300)` sends to VM
- **VM → Editor only on**: initial load and undo/redo, via dedicated `SetContentHtml` event
- **Comparison-based skip**: `if (html != viewModel.data.content.value)` prevents circular updates — no fragile flags or delays

### Changes Made

#### 1. List Continuation Fixed (Bullets + Numbers)
`setHtml()` was resetting the editor after Enter key, removing newly created list items. With one-way sync, the library's built-in list continuation works.

#### 2. `*text*` → Bold Markdown Shortcut
New `LaunchedEffect` observes `richTextState.annotatedString.text`. Detects `*text*` pattern when closing `*` typed, replaces via HTML (`<b>text</b>`) using `richTextState.setHtml()`. Limited by rc04 API — no range-based `addSpanStyle()` or `removeTextRange()`.

#### 3. Cursor Responsiveness Fixed
Eliminated the circular `setHtml()` call that reset cursor on every keystroke.

#### 4. Undo/Redo Granularity Improved
- Debounce increased from 50ms → 300ms (word-level chunks instead of per-character)
- `SetContentHtml` event bypasses normal LiveData flow — no circular update on undo/redo

#### 5. Toolbar Tied to Keyboard
Used `WindowInsets.ime.getBottom(density) > 0` to detect keyboard state. Toolbar shown when `contentFocused && isKeyboardVisible`.

#### 6. Enhanced Toolbar + "More" Modal
**Inline toolbar:** Bold, Italic, Underline, Title (22sp heading), Bullets, Numbers, More
**"More" modal (`FormattingMoreModal.kt`):** Full formatting panel with sections:
- **Text Style:** Bold, Italic, Underline, Strikethrough, Title, Code (`toggleCodeSpan()`)
- **Lists:** Bullets, Numbers
- **Actions:** Clear formatting

**New drawables:** `ic_format_italic.xml`, `ic_format_title.xml`, `ic_more_horiz.xml`, `ic_format_strikethrough.xml`, `ic_format_code.xml`, `ic_format_clear.xml`, `ic_format_link.xml`

---

## Session 2: UX + Undo/Redo Fixes (2026-03-30)

### 1. Undo/Redo Restored
**Root cause:** `undoContinuously`/`redoContinuously` called `viewsManager.undo()` but never emitted `SetContentHtml` — VM updated but editor never reflected changes.
- `ContinuousButtonOperationManager.start()` changed to accept `suspend () -> Unit` (was `() -> Unit`)
- `undoContinuously`/`redoContinuously` now emit `SetContentHtml` after each undo/redo when content is the focused field
- Event buffer increased from 1 → 16 to handle rapid continuous undo

### 2. Toolbar Shows When Cursor Visible
Changed from `contentFocused && isKeyboardVisible` → just `contentFocused`. Toolbar stays visible when keyboard dismissed but cursor still active.

### 3. Three-Stage Back Handler
```
Back press:
  1. Search visible     → close search
  2. Keyboard visible   → dismiss keyboard (keep cursor/focus)
  3. Any field focused   → clear all focus (cursor gone, toolbar hidden)
  4. Nothing focused     → navigate back (save)
```
- Uses `WindowInsets.ime` for keyboard detection
- `focusManager.clearFocus()` for Compose (RichTextEditor)
- `titleEditTextRef?.clearFocus()` for AndroidView (title EditText)
- Added `onContentUnfocused` callback in `NoteEditorSection` — `contentFocused` now properly tracks both gain and loss of focus via `.onFocusChanged { if (isFocused) ... else ... }`

### 4. Enter Editor Shows Top
Added `scrollToTop: Boolean` flag to `SetContentHtml` event. On initial load (`fetchData`), sets `scrollToTop = true`. Handler sets `richTextState.selection = TextRange.Zero` to position cursor at start.

### 5. Comparison-Based Sync (Replaces Suppress Flag)
Removed fragile `suppressEditorSync` boolean + `delay(100)`. Replaced with: `if (html != viewModel.data.content.value) → sync`. No timing issues, no race conditions.

---

## Files Changed

| File | Changes |
|------|---------|
| `ModifyNoteScreen.kt` | One-way sync, comparison check, 3-stage back handler, focus tracking, markdown shortcut, toolbar visibility |
| `ModifyNoteViewModel.kt` | `SetContentHtml` emission on undo/redo/load, event buffer 16, `scrollToTop` for initial load |
| `ModifyNoteEvent.kt` | Added `SetContentHtml(html, scrollToTop)` |
| `ModifyNoteViewsManager.kt` | Added `isContentFocused()` method |
| `ContinuousButtonOperationManager.kt` | Changed operation lambda to `suspend () -> Unit` |
| `NoteEditorSection.kt` | Added `onContentUnfocused` param, `.onFocusChanged` reports both focus/unfocus |
| `FormattingToolbarSection.kt` | Rewritten: Bold, Italic, Underline, Title, Bullets, Numbers, More |
| `FormattingMoreModal.kt` | **New:** Full formatting modal with text styles, lists, actions |
| `res/drawable/ic_format_*.xml` | **New:** 7 format icons |

## Key Architecture Decisions
- **RichTextState is source of truth** during editing — VM only receives changes, never pushes back except on undo/redo/load
- **Comparison check** (`html != VM content`) replaces all timing-based suppression — clean, reliable, no race conditions
- **300ms debounce** for editor→VM sync — balances undo granularity vs. performance
- **`SetContentHtml` event** is the only path for VM→editor content updates (initial load + undo/redo)
