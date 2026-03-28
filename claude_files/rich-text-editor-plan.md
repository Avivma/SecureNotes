# Rich Text Editor Integration Plan

## Context
Replace the plain-text content editor (`AppCompatEditText` in `AndroidView`) with `compose-richeditor` by MohamedRejeb. Title stays plain text. Storage format: **HTML**. Features: Bold, Underline, Bullets, Headings, Text Color + WhatsApp-style markdown shortcuts.

---

## Phase 1: Dependency + Basic Editor Swap

**Goal:** Get `RichTextEditor` rendering in place of the old `EditText` for content.

1. **`libs.versions.toml`** — add `richeditor = "1.0.0-rc04"` (or latest Kotlin 1.9.x compatible) + library entry
2. **`build.gradle.kts`** — add `implementation(libs.richeditor.ui)` — **build immediately to verify BOM compat**
3. **`NoteEditorSection.kt`** — replace content `ScrollView` + `AppCompatEditText` (lines 128-176) with `RichTextEditor(state = richTextState)`. Keep title `AndroidView` as-is. Remove `onContentEditTextReady`, `suppressContentUpdate`, content `LaunchedEffect`. New params: `richTextState: RichTextState`, `contentScrollState: ScrollState`
4. **`ModifyNoteScreen.kt`** — create `richTextState = remember { RichTextState() }` + `contentScrollState`. Wire state sync:
   - VM → editor: `LaunchedEffect(contentFromVm)` calls `richTextState.setHtml(html)` with suppression flag
   - Editor → VM: `snapshotFlow { richTextState.toHtml() }` calls `onContentChanged(html)` with suppression flag
   - Remove `contentEditTextRef`

**No changes to:** `UndoableField`, `ModifyNoteViewsManager`, `NoteEntity`, `ModifyNoteViewModel` (they already handle `String`)

---

## Phase 2: Formatting Toolbar

**Goal:** Row of toggle buttons for formatting, shown when content has focus.

1. **New file: `FormattingToolbarSection.kt`** — horizontally scrollable `Row`:
   - Bold, Underline, H1/H2 cycle, Bullet list, Color picker (small palette popup)
   - Each reads `richTextState.currentSpanStyle` for active state
   - Nocturne styled: `surfaceContainer` bg, `onSurfaceVariant` icons
2. **`ModifyNoteScreen.kt`** — insert toolbar with `AnimatedVisibility` (visible when content focused), positioned above keyboard inside `imePadding()` scope

---

## Phase 3: Undo/Redo with HTML Snapshots

**Decision: Keep `UndoableField<String>`** — it already works with HTML strings. Library's built-in undo doesn't integrate with focus-aware routing or continuous press-and-hold.

1. **`NoteEditorSection.kt`** — remove `cursorAfterChange` for content (keep for title). After undo/redo, `richTextState.setHtml(newHtml)` resets editor (cursor goes to end — acceptable trade-off since HTML diff is unreliable)
2. **`ModifyNoteScreen.kt`** — suppression flag on the `snapshotFlow` to prevent circular updates when VM pushes undo/redo HTML back to `richTextState`

---

## Phase 4: Search Rebuild

**Highest complexity.** Current `SearchHelper` depends on `EditText` + `Spannable` + `ObjectAnimator` — all break with Compose editor.

1. **`SearchHelper.kt`** — major rewrite:
   - **Title search:** stays as-is (still `EditText`)
   - **Content search:** extract plain text via `richTextState.annotatedString.text`, same regex matching
   - **Highlighting:** use `richTextState.addSpanStyle(SpanStyle(background = color), TextRange)` for match highlights
   - **Scroll-to-match:** get Y offset from `TextLayoutResult` (via `onTextLayout` callback on `RichTextEditor`), then `contentScrollState.animateScrollTo()`. UAVP buffer logic (20% zones) reimplemented with Compose scroll APIs
   - **Clear:** track added highlight spans, remove them on clear
2. **`ModifyNoteScreen.kt`** — store `TextLayoutResult` in `mutableStateOf`, pass to search helper. Update `SearchHelper` construction (needs `richTextState` + `contentScrollState` instead of content `EditText`)
3. **`NoteDao.searchNotes`** — no change for now. HTML tags may cause minor false positives with `LIKE` queries; accept for v1. Optional later: add `contentPlainText` column

---

## Phase 5: WhatsApp-Style Markdown Shortcuts

**Goal:** `- ` at line start → bullet, `*text*` → bold. Reversible on backspace.

1. **New file: `MarkdownShortcutHandler.kt`** — observes `richTextState` via `snapshotFlow`:
   - Detects `- ` at line start → remove chars, call `toggleUnorderedList()`
   - Detects closing `*` → remove both `*`, apply bold span
   - Backspace on empty bullet line → toggle list off
2. **`ModifyNoteScreen.kt`** or **`NoteEditorSection.kt`** — invoke handler as `LaunchedEffect`

---

## Implementation Order
1. Phase 1 (editor swap) — get it rendering
2. Phase 2 (toolbar) — core feature
3. Phase 3 (undo/redo) — UX parity
4. Phase 4 (search) — high complexity, do early to find issues
5. Phase 5 (shortcuts) — polish

## Key Files
| File | Impact |
|------|--------|
| `features/modifynote/ui/components/NoteEditorSection.kt` | Major rewrite (content portion) |
| `features/modifynote/ui/screen/ModifyNoteScreen.kt` | State wiring, toolbar placement, search update |
| `shared/search/SearchHelper.kt` | Major rewrite for Compose |
| `gradle/libs.versions.toml` + `app/build.gradle.kts` | Dependency add |
| **New:** `FormattingToolbarSection.kt` | Formatting toolbar |
| **New:** `MarkdownShortcutHandler.kt` | Shortcut detection |

## Risks
| Risk | Mitigation |
|------|-----------|
| Library requires newer Compose BOM | Pin to 1.0.0-rc04; build-test in Phase 1 first |
| Search highlight injection API limitations | Fallback: inject `<mark>` tags into HTML and re-render |
| Scroll-to-match if `onTextLayout` not exposed | Use `BringIntoViewRequester` as fallback |
| HTML undo snapshots size | Acceptable for notes; add debounce later if needed |

## Verification
- Build after Phase 1 — app should render existing plain-text notes correctly in rich editor
- Type formatted text, save, reopen — HTML persists and renders correctly
- Undo/redo cycles preserve formatting
- Search finds text, highlights matches, scrolls with UAVP buffer
- Markdown shortcuts convert and reverse on backspace
- Existing plain-text notes display unchanged
