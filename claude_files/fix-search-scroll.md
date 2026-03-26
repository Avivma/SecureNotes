# Search Active Result Scroll — UAVP Buffer

## Problem
Active search result (ASR) near viewport edges is barely visible when navigating between matches.

## Solution: User Active Visible Part (UAVP)
Shrink the viewport by 20% on each side to create a comfort zone. ASR must be inside this inner 60% to count as "noticeable". If outside → scroll to center.

```
uTop = visibleTop + 20% of viewHeight
uBottom = visibleBottom - 20% of viewHeight
uavp = uTop → uBottom
```

## Edge Case: ASR Near End of Content
Can't scroll enough to center → `ObjectAnimator.setScrollY` doesn't clamp, so `maxScroll` includes a virtual 20% buffer beyond `layout.height`. Allows scrolling past content to center bottom matches.

```kotlin
val maxScroll = (layout.height + (viewHeight * 0.2f).toInt() - viewHeight).coerceAtLeast(0)
```

## Edge Case: First Search Hit Hidden
`performSearch` passes `forceScroll = true` to bypass the uavp skip-check, ensuring the first ASR is always scrolled into view. `goToNextMatch`/`goToPreviousMatch` use normal uavp optimization.

## Files Changed
- `shared/search/SearchHelper.kt` — `animateScroll(forceScroll)`, uavp check, virtual maxScroll buffer
- `shared/widgets/LinedEditText.kt` — no changes needed (scroll handled entirely in SearchHelper)

## Failed Approaches
- `setPadding(bottom)` on EditText — shrinks viewport instead of extending scrollable content
- `getExtendedPaddingBottom()` override — same issue, shrinks text drawing area
