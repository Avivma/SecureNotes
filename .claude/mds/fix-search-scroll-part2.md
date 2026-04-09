# Editor Toolbar Rework, Search UX, Content Area Redesign

## Overview
Moved editor controls to toolbar, redesigned content area (removed lines, added scroll buffer), fixed cursor behavior, added Drive connection placeholder, and improved search screen UX.

## Note Editor — Toolbar Changes (`ModifyNoteScreen.kt`)
- **Removed TimeBarSection entirely** — modified timestamp, undo/redo, save all relocated
- **Toolbar layout**: `[Back] [Drive Title] [Spacer] [Undo?] [Redo?] [Save] [Menu]`
- **Undo/Redo conditionally visible** — wrapped in `AnimatedVisibility(fadeIn/fadeOut)`, shown only when `canUndo || canRedo` (hidden when no changes and no focused field)
- **Save button** in toolbar, enabled state from `viewData.isSaveEnabled`
- **Undo/Redo gesture** — same `pointerInput` + `detectTapGestures(onPress)` pattern for press-and-hold continuous undo/redo
- **Menu**: Search, Delete, About (unchanged)
- New imports: `AnimatedVisibility`, `fadeIn/fadeOut`, `detectTapGestures`, `pointerInput`, `painterResource`, `size`

## Note Editor — Drive Connection Title (`ModifyNoteScreen.kt`)
- Title shows "Not Connected" (clickable) or "Drive Connected" (static)
- `driveConnected`: instance `remember` state, starts `false`
- Tap "Not Connected" → `AlertDialog` with "Connecting to Drive..." text
- Dialog buttons: Cancel (dismiss), OK (sets `driveConnected = true`)
- Colors: `Nocturne.onSurfaceVariant` when disconnected, `Nocturne.primary` when connected
- **Placeholder only** — no actual Google Drive integration yet

## Note Editor — Content Area (`NoteEditorSection.kt`)
- **Removed LinedEditText** — replaced with plain `AppCompatEditText`, transparent background
- **Gentle background color** — `Color(0xFF16162B)` on content area via Compose `.background()` modifier
- **Scroll buffer (160dp)** — EditText is `WRAP_CONTENT` inside a `ScrollView` with `isFillViewport = true`. Bottom padding (160dp) extends scrollable space below last line, not shrinking viewport
- **ScrollView**: `isVerticalScrollBarEnabled = false`, transparent background
- **Cursor preservation** — `LaunchedEffect` blocks for both title and content now save `selectionStart` before `setText()` and restore it after, so undo/redo don't reset cursor
- **Scroll doesn't move cursor** — ScrollView intercepts drag gestures; EditText only receives taps

## Search Helper — ScrollView Support (`SearchHelper.kt`)
- `animateScroll` detects parent `ScrollView` via `editText.parent as? ScrollView`
- Reads `scrollView.scrollY` / `scrollView.height` as viewport (not EditText internal scroll)
- Match coordinates offset by `editText.top` to be relative to ScrollView
- Animates `scrollView.scrollY` for smooth 200ms scroll to center ASR in viewport
- UAVP (user active visible part) check: 20% buffer on each side of viewport
- Falls back to EditText internal scroll for title field (no ScrollView parent)

## Search Screen — Result Card Changes (`SearchScreen.kt`)
- **Removed clock icon** from modified row (text "Modified X" remains)
- **Favorite star moved** to modified/match-location row, far end via `Spacer(weight(1f))`
- **Favorite icon color** changed to `Nocturne.outline` (matches modified text), size 14dp
- Only shown for `note.isFavorite`

## Search Screen — Back Button Behavior (`SearchScreen.kt`)
- Added `BackHandler` in `SearchScreen` composable
- If `state is DisplayNotes` or `localQuery.isNotEmpty()`: first back clears query + results (`ClearSearch` intention)
- Second back (state is `Idle` and query empty): navigates to previous screen via `Navigation.Back`

## Files Modified
| File | Changes |
|------|---------|
| `modifynote/ui/screen/ModifyNoteScreen.kt` | Toolbar rework, Drive dialog, removed TimeBarSection |
| `modifynote/ui/components/NoteEditorSection.kt` | Removed LinedEditText, ScrollView wrapper, buffer, cursor fix, bg color |
| `shared/search/SearchHelper.kt` | ScrollView-aware animateScroll |
| `shared/search/ui/compose/SearchScreen.kt` | Removed clock icon, moved favorite, BackHandler |

## Key Constants
- Content background: `Color(0xFF16162B)`
- Scroll buffer: 160dp bottom padding
- UAVP buffer: 20% of viewport height on each side
- Scroll animation: 200ms ObjectAnimator
