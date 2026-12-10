# Android

The package lives in `android/res/`. It is derived from `mark3.py` (the same path data the SVG
brand uses) and `tokens3.py` (the same colours), and it is checked by 53 assertions in
`tools/checks/g6_android.py`.

## The 108 dp contract

| property | value | why |
|---|---|---|
| canvas | 108 × 108 dp | the platform's canvas; 18 dp of every edge is cropped by some masks |
| ink (the mark) | 66 dp | inside the 72 dp safe circle with margin |
| ink inset | 21 dp | (108 − 66) / 2 |
| ground | `@color/gtc_icon_ground` = `#04252B` | a resource, so a theme or OEM can override it |
| foreground vector | 108 dp intrinsic | a vector without a size is not an icon |

## The two adaptive trees

- `mipmap-anydpi-v26/` — `ic_launcher.xml`, `ic_launcher_round.xml`: background + foreground.
- `mipmap-anydpi-v33/` — the same, plus `<monochrome>`.

Both ship. A device reads the highest `-vNN` it satisfies, so a 26–32 device never sees a
child it does not understand, and a 33+ device gets the themed layer.

## The monochrome layer keeps the level

This was v6's most serious icon defect (V2-25). In a single-colour tint, a liquid drawn in a
*different* colour from its ring vanishes. v7 draws the liquid as a solid fill whose top edge
**is** the waterline, then the ring, bar and graduations over it in the same white. The level
survives as the silhouette's own horizon.

Measured: in the monochrome raster the centre column is opaque from y = 270 to y = 387 at
540 px — i.e. from exactly the diameter (270 = 54 dp) to the foot of the counter.

## Notification icon

24 dp, alpha only, no brand colour: Android tints notification icons itself. The vector carries
`#FFFFFFFF` and nothing else (`g6_android.py` asserts the set is a subset of `{FFFFFFFF}`).

## Splash

`android/SPLASH.md` — the three Android 12+ attributes, the night values, and the rules that
follow from the mark (no wordmark, no animated pour).

## What is deferred

Installation on a real device and the themed-icon appearance are **DEFERRED**: no SDK here.
`runbooks/CM-07-device-install.md` has the exact commands and the acceptance criterion.
