# UI Structure Refactor

## Coding Style Reference
Analyzed `D:\programing\android\job_projects\BankHapoalim` to mimic the user's coding style.

## Rules Applied

### Screen Files (`ui/screen/`)
- Every screen file has exactly **two composables**:
  - `XxxScreen(viewModel)` — VM container: collects state, handles events, no layout
  - `DisplayXxxScreen(state, actions, ...)` — private, pure layout, no VM reference
- `data class XxxActions(...)` bundles all lambdas — defined in the same screen file

### Components (`ui/components/`)
- Each composable is small and single-purpose with a meaningful name
- Extracted from screens: `NoteCard`, `DraggableNoteList`, `EmptyNotesView`, `MainMenuFab`
- ModifyNote sections stay as-is: `BottomBarSection`, `NoteEditorSection`, `SearchBarSection`, `TimeBarSection`

### Modals (replacing all `AlertDialog`)
- No `AlertDialog` anywhere — replaced with bottom-sheet modals
- `shared/ui/components/SimpleModalShape.kt` — base modal component (semi-transparent overlay + rounded surface)
- `shared/ui/components/DeleteNoteModalScreen.kt` — shared delete confirmation modal
- Each feature has `components/ModalsView.kt` — orchestrates modal visibility + `BackHandler`
- Modal visibility state lives in the container composable (`XxxScreen`)

### Package Structure
```
features/xxx/ui/
  screen/       ← XxxScreen.kt + XxxViewModel.kt
  components/   ← small named composables + ModalsView.kt
  state/        ← XxxState.kt, XxxIntention.kt, XxxEvent.kt
  model/        ← UI-layer data models

shared/ui/
  components/   ← CircularLoader, SimpleModalShape, DeleteNoteModalScreen, SimpleVerticalScreen
```

## Files Changed
- **Deleted**: `main/ui/compose/MainScreen.kt`, `modifynote/ui/compose/screens/*`
- **Created**: `main/ui/screen/MainScreen.kt`, `main/ui/components/{NoteCard, DraggableNoteList, EmptyNotesView, MainMenuFab, ModalsView}`
- **Created**: `modifynote/ui/screen/ModifyNoteScreen.kt`, `modifynote/ui/components/{BottomBarSection, NoteEditorSection, SearchBarSection, TimeBarSection, ModalsView}`
- **Created**: `shared/ui/components/{SimpleModalShape, DeleteNoteModalScreen}`
- **Updated**: `navigation/AppNavGraph.kt` — import paths
