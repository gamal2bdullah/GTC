# Components and the 8pt spine

The spacing scale is a 4-pt rhythm with an 8-pt spine:
`4, 6, 8, 12, 16, 24, 32, 48, 64` px. Component heights,
paddings and gaps are multiples of 4, and the primary rhythm is 8.

## Radius ladder

`0, 4, 8, 12, 20, 999, 22.0` px — the smallest radius is
the mark's terminal (`22.0 / 2 = 11.0` units), which
is why the system's radius seed is not zero.

## The component rules

| rule | value |
|---|---|
| control height | 32 / 40 / 48 px (sm / md / lg), 4-pt multiples |
| control padding | 12 px horizontal, 8 px vertical |
| gap between controls | 8 px; between groups, 24 px |
| focus ring | 2 px, `copper` on light, `copper-lit` on dark, 2 px offset |
| disabled | 40 % opacity, never a different hue |
| touch target | 48 dp minimum, even when the visual control is 32 |

## What v6 got wrong here, and the fix

V2-16: component values violated the 8-pt ladder and the published radii. The values above are
the *only* values; a component that needs another number needs a token, and a token needs a
reason.
