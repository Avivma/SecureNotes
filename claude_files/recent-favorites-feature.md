# Feature 2: Recent (5) + Favorites + All Tabs

## What Was Built
Two-tab layout on the home screen:
- **Recent** tab — 5 most recently opened notes, MRU-ordered, non-reorderable
- **All** tab — notes split into "Favorites" section (top) and "All Notes" section (bottom); each section is independently drag-to-reorderable; notes cannot cross sections via drag

## Architecture (post-refactor)
Originally built as a single `features/main/` with one ViewModel handling everything. Refactored into 3 features so each tab owns its business logic independently.

### `features/home/` — Shell container (no ViewModel)
- `HomeScreen.kt` — Scaffold + TabRow + FAB; hosts RecentScreen and AllNotesScreen
- `HomeMenuFab.kt` — FAB with Search/Add dropdown
- Navigation handled directly via `LocalNavigationViewModel` (no ViewModel needed)

### `features/allnotes/` — All Notes tab (own ViewModel)
- `AllNotesViewModel` — observes all notes, splits into favorites/regular, handles reorder + toggle + delete
- `AllNotesScreen` — collects state/events, handles navigation + delete modal
- `DraggableNoteList` — two-section drag-to-reorder LazyColumn
- `SectionHeader` — section label
- Own repository (`AllNotesRepository`), DI module, use cases (`ObserveAllNotesUseCase`, `ReorderNotesUseCase`)

### `features/recent/` — Recent tab (own ViewModel)
- `RecentViewModel` — observes recent notes, handles toggle + delete
- `RecentScreen` — collects state/events, handles navigation + delete modal
- `RecentNotesList` — non-reorderable LazyColumn
- Own repository (`RecentNotesRepository`), DI module, use case (`ObserveRecentNotesUseCase`)

### Shared components (used by both tabs)
- `shared/ui/model/UiNote.kt`, `UiNoteConverter.kt` — UI model + converter from `NoteModel` (no per-feature domain models)
- `shared/ui/components/NoteCard.kt` — card with star toggle
- `shared/ui/components/EmptyNotesView.kt`, `ModalsView.kt`
- `shared/domain/usecase/ToggleFavoriteUseCase.kt` — uses `NoteRepository` directly
- `shared/domain/usecase/RecordNoteOpenedUseCase.kt` — called by `ModifyNoteViewModel`

## DB Changes (Room migration 2 -> 3)
- `NoteEntity` gained `isFavorite: Boolean = false` and `lastOpenedAt: Long = 0L`
- `NoteDao` — queries: `getRecentNotesStream()`, `updateLastOpenedAt()`, `updateIsFavoriteAndSortOrder()`, `getNotesByFavoriteStatus()`
- `NoteDatabase.MIGRATION_2_3` registered in `DatabaseModule`

## Drag-to-Reorder Design
- Two separate `SnapshotStateList`s: `favItems`, `regItems`
- `DragSection` enum tracks which section is being dragged
- `dragModifier()` function captures correct section list; `coerceIn` prevents cross-section drag
- On `onDragEnd`, calls `onReorderFavorites` or `onReorderRegular` with new ID order

## sortOrder Behavior
`ORDER BY isFavorite DESC, sortOrder ASC` — sortOrder values are independent per section (can overlap). Toggling favorite places note at `end of target section` (`newSortOrder = targetSectionSize`).

## Build Fix (dependency versions)
Pre-existing version mismatches were discovered during build verification:
- `livedata` pinned `2.9.1 -> 2.8.7`, `lifecycle-process` pinned `2.10.0 -> 2.8.7` (required compileSdk 35, project uses 34)
- Compose compiler bumped `1.5.1 -> 1.5.5` (1.5.1 incompatible with Kotlin 1.9.20)

## Conversation Summary
1. **Initial implementation** (prior conversation): Built the feature as a monolithic `features/main/` with a single `MainViewModel` using `combine()` on two flows
2. **Refactor discussion**: User proposed splitting into `home`, `allnotes`, `recent` — agreed on approach where home is a pure shell and each tab owns its logic
3. **Refactor execution**: Created 3 new features, promoted shared components (`UiNote`, `NoteCard`, `EmptyNotesView`, `ModalsView`, `ToggleFavoriteUseCase`) to `shared/`, deleted `features/main/` entirely, updated `AppNavGraph`
4. **Build fix**: Resolved pre-existing dependency version conflicts in `libs.versions.toml` and `build.gradle.kts`
