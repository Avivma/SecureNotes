# Nocturne UI Overhaul + Bug Fixes

## Overview
Complete UI redesign based on "Indigo Nocturne" design system from Stitch, plus multiple bug fixes and UX improvements across the app.

## Design System: `shared/ui/theme/NocturneColors.kt`
Color palette — deep indigo base, no pure black/white:
- `surface`: #111125, `surfaceContainerLow`: #1A1A2E, `surfaceContainer`: #1E1E32, `surfaceContainerHigh`: #28283D
- `primary`: #CDBDFF (lavender), `inversePrimary`: #6833EA, `tertiary`: #00DAF3 (cyan)
- `onSurface`: #E2E0FC, `onSurfaceVariant`: #C9C4D5, `outline`: #928F9E
- Rules: no 1px dividers (use tone shifts), no pure black, ambient purple glow shadows

## Home Screen (`features/home/`)
- Nocturne `surface` background throughout
- "Nocturnal Notes" title + search icon in top bar
- Pill/segmented tab control: gradient fill (`primary` -> `inversePrimary`) on selected, `surfaceContainerLow` bg
- Tabs centered horizontally, swipeable via `HorizontalPager`
- Gradient FAB (single `+` add note button, no menu dropdown)
- "All" tab first, "Recent" second

## All Notes Tab (`features/allnotes/`)
- Section headers: uppercase, wide letter-spacing. "FAVORITES" in `tertiary`, "OTHERS" in `outline`, subtle faded divider line
- Note rows: tall (20dp padding, 8dp vertical gap), no Card elevation. Favorites = `surfaceContainer` bg, regular = `surfaceContainerLow` bg
- Star at bottom-right of each row, aligned with date. Favorited = `tertiary` at 60%, non-favorited = `outline` at 30%
- No delete button on rows — long-press enters multi-select mode with animated top delete bar
- Drag handle on left, drag only from handle (not long-press on card)
- Drag glitch fix: stable `SnapshotStateList` with `LaunchedEffect` sync only when not dragging

## Note Editor (`features/modifynote/`)
- Background: Nocturne `surface` (#111125)
- Top bar: back arrow, "Nocturnal Notes" title, undo/redo (Box + pointerInput for press-hold continuous), more menu (delete, about)
- Undo/redo: replaced `IconButton` (gesture conflict) with raw `Box` + `detectTapGestures(onPress)` for press-and-hold support
- TimeBar row: "Last modified: Xh ago" + search icon + save icon (default `IconButton` size). Search icon hides when search bar visible
- Title: 28sp bold, `onSurface` color, transparent bg
- Content: `onSurface` at 90%, `LinedEditText` lines = `surfaceContainerHigh`
- No dividers between title/content (Nocturne no-line rule)
- New note: no "Last modified" shown (timestamp defaults to 0)
- About menu item: `AlertDialog` with Last modified + Created

## Search
### Main Search (`shared/search/`)
- Full-screen overlay: `surface` at 95% opacity
- Back arrow + filled rounded input (`surfaceContainerHigh` bg, no border, 12dp radius)
- Auto-focus on open, search icon inside field (decorative), clear X trailing
- Results as clean rows with search icon, no card wrappers

### Note Editor Search (`SearchBarSection`)
- Search field with leading magnifying glass (decorative), trailing X to clear text
- "Cancel" text button on the right (replaces old back arrow)
- Back button (device) closes search first, second back navigates away

## Human-Friendly Timestamps (`Extensions.kt`)
Logic: `formatHumanFriendly()` / `formatHumanFriendlyShort()`
- < 1h: "Updated X minutes ago"
- 1h-24h: "Updated X hours ago"
- 24h-48h: "Updated Yesterday"
- 48h-1w: "Updated X days ago"
- \> 1w same year: "MMM dd"
- Different year (checked first): "yyyy MMM dd"
- List items use full text ("Updated ..."). Editor uses short form without "Updated" prefix

## Bug Fixes
- **painterResource crash**: `<layer-list>` XML drawable incompatible with `painterResource()` — replaced with `drawBehind` + `ContextCompat.getDrawable()`, later replaced with solid Nocturne background
- **Black screen on back**: `ON_STOP` lifecycle event triggered double `popBackStack()` — `MinimizedPressed` now only saves, doesn't navigate
- **EditText width varies**: Missing `MATCH_PARENT` layout params + `fillMaxWidth()` on `AndroidView`
- **Content not top-aligned**: Added `gravity = Gravity.TOP or Gravity.START` to `LinedEditText`
- **Edge-to-edge insets**: Added `statusBarsPadding()` + `navigationBarsPadding()` to ModifyNoteScreen
- **Delete modal not overlaying**: Wrapped screen content + `ModalsView` in `Box(fillMaxSize())`
- **Keyboard not closing on back**: Using `InputMethodManager.hideSoftInputFromWindow()` directly (Compose `focusManager.clearFocus()` doesn't work with `AndroidView` EditTexts)

## Dependency Fixes
- `livedata`: 2.9.1 -> 2.8.7, `lifecycle-process`: 2.10.0 -> 2.8.7 (compileSdk 34 compat)
- Compose compiler: 1.5.1 -> 1.5.5 (Kotlin 1.9.20 compat)
