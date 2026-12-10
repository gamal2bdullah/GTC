# Accessibility — the Android package and the icon font

Measured against WCAG 2.2 AA where the platform allows it, and against Android's own
accessibility guidance where it does not.

## drawables

| file | `android:contentDescription` | source |
|---|---|---|
| `ic_launcher_foreground.xml` | n/a — a launcher asset is not focusable | — |
| `ic_notification.xml` | set on the `NotificationCompat.Builder`, never in the vector | `"Tank level"` |
| `system/pictograms/*` | each SVG carries `<title>` and `role="img"` | see below |

Every `<vector>` here is decorative by construction: it carries no text, no state and no
meaning that is not repeated in the adjacent label. Content descriptions live on the view,
not in the drawable, because a drawable does not know what it is describing.

## pictograms

`system/pictograms/*.svg` ship with:

- `role="img"` and `aria-label` on the root `<svg>`
- a `<title>` element as the first child (the accessible name in every engine)
- `fill="none" stroke="currentColor"` so the host controls contrast
- no `aria-hidden` — these carry meaning

## icon font

`brand/app-icons/gtc-icons.ttf` maps U+E000–E00F. A PUA codepoint has no accessible name,
so the font is **not** a substitute for an icon set in a screen reader context:

- render the glyph with `aria-hidden="true"` and an adjacent visible label, **or**
- use the SVG from `system/icons/`, which carries its own `<title>`.

Never ship the font as the only representation of an action.

## contrast

The lowest text pair in the system is `s1` on chalk at **4.69 : 1**; the forbidden pair is
white on mint at **1.67 : 1**, and it appears nowhere in the package. `docs/ACCESSIBILITY.md`
carries the full matrix, computed from `system/tokens/tokens.json`.
