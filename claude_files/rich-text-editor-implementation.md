# Rich Text Editor Implementation

**Branch:** `v3/3.4-rich_editor`
**Date:** 2026-03-28

---

## Changes

### 1. Dependency
- `compose-richeditor` v1.0.0-rc04 added to `libs.versions.toml` + `build.gradle.kts`

### 2. DB: plainContent Column (Migration 3→4)
- `NoteEntity` — new `plainContent: String` column
- `NoteDao.updateNote` — includes `plainContent` param
- `NoteDao.searchNotes` — queries `plainContent` instead of `content` (avoids HTML tag false positives)
- `NoteDatabase.MIGRATION_3_4` — adds column, backfills existing plain text into `plainContent`
- `DatabaseModule` — registers `MIGRATION_3_4`

### 3. plainContent Threaded Through All Layers
**Files:** `NoteModel`, `NoteModelConverter`, `ModifyNoteModel`, `ModifyNoteConverter`, `NoteRepositoryImp`, `ModifyNoteViewsManager.ViewData`, `ModifyNoteIntention.ContentChanged`
- `ContentChanged(text, plainText)` — carries both HTML and plain text
- `ViewData.plainContent: MutableLiveData<String>` — exposed for save
- VM `getModelWithCurrentData()` includes `plainContent`

### 4. Content EditText → RichTextEditor

**File:** `NoteEditorSection.kt`
- Removed: content `AppCompatEditText` + `ScrollView` + `AndroidView` + content suppression/cursor logic
- Added: `RichTextEditor` composable with `RichTextState` param
- Title stays as `AndroidView` `AppCompatEditText` (unchanged)
- `@OptIn(ExperimentalMaterial3Api::class)` required
- Nocturne colors: `onSurface` 90% text, transparent container/indicators, `primary` cursor

### 5. Screen Wiring

**File:** `ModifyNoteScreen.kt`
- `richTextState = rememberRichTextState()` at screen level
- VM→editor: `LaunchedEffect(contentFromVm)` → `richTextState.setHtml(html)` with `suppressContentSync` flag
- Editor→VM: `snapshotFlow { richTextState.toHtml() }.drop(1).debounce(50)` → `ContentChanged(html, plainText)`
- `contentFocused` state controls toolbar visibility
- Removed: `contentEditTextRef`, `onContentEditTextReady` from actions
- `ModifyNoteActions.onContentChanged` signature: `(String, String) -> Unit` (html, plain)
- `SearchHelper` constructed with `titleEditText` + `richTextState` (no content EditText)

### 6. Formatting Toolbar

**New file:** `FormattingToolbarSection.kt`
- Horizontally scrollable `Row`: Bold, Underline, Bullet list, Numbered list
- Reads `richTextState.currentSpanStyle` / `isUnorderedList` / `isOrderedList` for toggle state
- `AnimatedVisibility(contentFocused)` — shown when content editor has focus
- Positioned inside `imePadding()` column, directly above keyboard
- Nocturne styled: `surfaceContainer` bg, `onSurfaceVariant` icons, `primary` when active

**New drawables:** `ic_format_bold.xml`, `ic_format_underline.xml`, `ic_format_list_bulleted.xml`, `ic_format_list_numbered.xml`

### 7. SearchHelper Updated

**File:** `SearchHelper.kt`
- Constructor: `(Context, EditText, RichTextState, callback)` — replaces content `EditText` with `RichTextState`
- Content plain text via `richTextState.annotatedString.text`
- Title highlighting (BackgroundColorSpan) preserved
- Removed: content span highlighting, scroll-to-match (EditText-specific scroll logic removed)

## Preview ViewData Updates
`BottomBarSection`, `TimeBarSection`, `ModifyNoteScreen` preview helpers — added `plainContent = MutableLiveData("")` param
