# List Reorder, Undo Cursor Fix & Preview Fixes

**Branch:** `v3/3.2-fix_and_style_search`
**Date:** 2026-03-28

---

## Changes

### 1. Unfavorited Notes — Top of "Others" List
When a note is unfavorited, it now appears at the **top** of the "Others" section instead of the bottom.

**Files:**
- `NoteDao.kt` — Added `incrementSortOrders(isFavorite)` query to shift existing sort orders up by 1
- `NoteRepositoryImp.kt` — `updateIsFavorite()`: when unfavoriting, increment all regular notes' sort orders then insert at `sortOrder = 0`

### 2. Drag Reorder Animation — Remove Jump
The dragged item had `animateItemPlacement()` which conflicted with manual `translationY` during drag, causing a visual snap when items swapped positions.

**File:** `DraggableNoteList.kt`
- Changed both `items()` blocks: dragged item skips `animateItemPlacement()`, only non-dragged items animate
- `.then(if (!isDragging) Modifier.animateItemPlacement() else Modifier)`

### 3. Undo/Redo Cursor Position
Previously, undo/redo preserved the cursor at its stale position. Now the cursor moves to the point of change.

**File:** `NoteEditorSection.kt`
- Added `cursorAfterChange(oldText, newText)` — scans for first divergence point between old and new text
  - Text shorter (undo deletion): cursor at deletion point
  - Text longer (redo/undo insertion): cursor after inserted characters
- Both `LaunchedEffect` blocks (title + content) use diff-based cursor placement instead of `selectionStart`

### 4. Compose Preview Rendering
Previews failed because `ui-tooling` (the rendering engine) was missing — only `ui-tooling-preview` (the annotation) was included.

**Files:**
- `libs.versions.toml` — Added `compose-ui-tooling` library entry
- `build.gradle.kts` — Added `debugImplementation(libs.compose.ui.tooling)`

### 5. Debug-Only Secure Flag
`MainActivity.setAppAsSecured()` now skips `FLAG_SECURE` in debug builds.

**Files:**
- `build.gradle.kts` — Added `buildConfig = true` to `buildFeatures`
- `MainActivity.kt` — Added `if (BuildConfig.DEBUG) return` guard
