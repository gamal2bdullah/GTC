# Icons

## The UI set

`system/icons/` — 16 glyphs at 16, 20, 24 and 32 px, plus a 24 px master. Every one is drawn
from the mark's own vocabulary: the pen is the mark's pen, the caps are round, the joins are
round.

| size | pen | snap |
|---|---|---|
| 16 px | 2.5 | 0.5 |
| 20 px | 2.5 | 0.5 |
| 24 px | 2.5 | 0.5 |
| 32 px | 2.7 | 1.0 |

The pen is *not* a single number scaled: at 16 px the mark's exact 2.4 px proportion lands
between pixels, so the ladder is optical and each size is snapped to its own pixel grid. That
is a deliberate exception to "one pen", and it is listed here because v6 was criticised (V2-40)
for having exceptions nobody could find.

## The pictograms

`system/pictograms/` — 16 pictograms, 24 px grid, 2 px pen, `currentColor`. They carry
`<title>`, `role="img"` and no `aria-hidden`: they mean something.

## The icon font

`brand/app-icons/gtc-icons.ttf` — 16 glyphs, U+E000–U+E00F, a real TTF with a real `cmap`.
It is a convenience for platforms that want one file, **not** an accessibility path: a PUA
codepoint has no name, so it is either `aria-hidden` beside a visible label or replaced by the
SVG. See `android/ACCESSIBILITY.md`.

## Drawing rules

1. One geometry source: `mark3.py` for the mark, `canvas3.Page` for anything with type.
2. Stroke, never fill, for line art — fills at 16 px lose their counters.
3. Optical alignment inside the 24 px grid: a circle is 20 px, a square is 18 px.
4. No icon may contain a gradient below 32 px.
