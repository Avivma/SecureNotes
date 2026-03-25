# Design System Strategy: The Nocturnal Editor

## 1. Overview & Creative North Star
The Creative North Star for this design system is **"The Nocturnal Editor."** 

This is not a generic "dark mode" utility; it is a premium, immersive workspace designed for deep focus and intellectual clarity. We are moving away from the "flat box" aesthetic of standard productivity apps toward a high-end editorial experience. By leveraging the depth of deep indigo and the vibration of violet, we create a digital environment that feels like a private, moonlit library.

To break the "template" look, we utilize **Intentional Asymmetry** and **Tonal Depth**. Instead of rigid, centered grids, we use expansive white space (using the `20` and `24` spacing tokens) to let content breathe. Elements should feel like they are floating in a void of deep purple, categorized not by lines, but by light and shadow.

## 2. Colors & Atmospheric Depth
Our palette is rooted in the transition from deep space to neon clarity. The interplay between the `surface` and `primary` tones provides a sophisticated high-contrast environment.

### The "No-Line" Rule
**Explicit Instruction:** Designers are prohibited from using 1px solid borders to section off content. Traditional dividers are the enemy of premium design. 
- Boundaries must be defined solely through background shifts. For example, a note preview list using `surface-container-low` should sit directly against the `surface` background.
- Use the `outline-variant` only at 10-20% opacity if a structural hint is required for accessibility.

### Surface Hierarchy & Nesting
Treat the UI as a series of physical layers—like stacked sheets of obsidian glass.
- **Base Layer:** `surface` (#111125)
- **Secondary Workspace:** `surface-container-low` (#1a1a2e)
- **Active Focused Elements:** `surface-container-high` (#28283d)
- **Popovers/Modals:** `surface-container-highest` (#333348)

### The "Glass & Gradient" Rule
To elevate the system, use **Glassmorphism** for floating headers or navigation bars. Apply `surface-container-lowest` with a 70% opacity and a 20px backdrop blur. For main Call-to-Actions (CTAs), do not use flat fills; apply a subtle linear gradient from `primary` (#cdbdff) to `inverse-primary` (#6833ea) at a 135-degree angle to give the element "visual soul."

## 3. Typography: Editorial Authority
The typography system uses **Manrope** for its modern, geometric clarity and **Inter** for functional labeling.

*   **Display & Headlines:** Use `display-md` and `headline-lg` for note titles. These should be set with tight letter-spacing (-0.02em) to feel like a premium magazine header.
*   **Body Copy:** `body-lg` (Manrope, 1rem) is the workhorse. Ensure a line-height of 1.6 to maintain readability against the dark `on-surface` (#e2e0fc) text.
*   **Labels:** `label-md` (Inter) should be used for metadata (dates, tags). Inter’s neutral tone ensures that functional data doesn't distract from the creative content of the note.

## 4. Elevation & Depth
In this design system, depth is a product of light, not physics.

*   **The Layering Principle:** Avoid the "card on a grey background" trope. Instead, create a "well" effect. Place a `surface-container-lowest` (#0c0c1f) text editor area inside a `surface-container` (#1e1e32) page to create an inset, focused feel.
*   **Ambient Shadows:** When an element must float (like a FAB or a Context Menu), use a shadow with a blur radius of `32px` at 8% opacity. The shadow color must be `on-primary-fixed-variant` (#4f00d0) rather than black, creating a subtle purple "glow" that feels natural to the environment.
*   **The Ghost Border:** If a container requires definition against a similar tone, use the `outline` token (#928f9e) at 15% opacity. It should be felt, not seen.

## 5. Components

### Buttons
*   **Primary:** Gradient fill (`primary` to `primary-container`), `md` (0.375rem) rounded corners. Text is `on-primary-fixed`.
*   **Secondary:** Ghost style. No fill, `outline` at 20% opacity.
*   **Tertiary:** Pure text using `tertiary` (#00daf3) for high-contrast "pop" against the purple.

### The Focus-State Input
*   Text inputs should have no background in their default state—only a subtle `outline-variant` bottom-border. On focus, the background transitions to `surface-container-highest` with a `sm` (0.125rem) corner radius.

### Cards & Note Previews
*   **Strict Rule:** No dividers. Use `spacing-6` (1.5rem) of vertical white space between note previews. 
*   **Active State:** When a card is selected, change the background to `primary-container` and the text to `on-primary-container`.

### Signature Component: The "Zen Blade"
A vertical, 4px wide rounded bar using the `tertiary` color that appears to the left of the currently active paragraph in the note editor. This provides a high-contrast anchor point for the eye.

## 6. Do’s and Don’ts

### Do
*   **Do** use `tertiary` (#00daf3) sparingly for "Success" or "New" indicators; the cyan-on-purple vibration is powerful.
*   **Do** use the `xl` (0.75rem) corner radius for large containers (like the main editor) and `sm` for smaller utility items (like tags).
*   **Do** rely on the `on-surface-variant` for secondary text to maintain a clear visual hierarchy.

### Don’t
*   **Don’t** use pure black (#000000). It kills the "Nocturnal" depth; always use the `surface` indigo.
*   **Don’t** use standard "drop shadows." If it doesn't look like an ambient glow, it's too heavy.
*   **Don’t** use 100% opaque white for text. Use `on-surface` (#e2e0fc) to reduce eye strain in low-light environments.