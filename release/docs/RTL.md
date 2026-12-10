# RTL

## The rule

Arabic is **shaped**, never **tracked**. Letter-spacing applied to a connected script breaks
the joins and turns a word into a row of disconnected letters. This is a hard rule with a
mechanical enforcement:

- `system/tokens/css/tokens.css` sets `letter-spacing: normal` for `[lang="ar"], [dir="rtl"]`.
- `GTCTokens.swift` and `Tokens.kt` expose `tracking(language:value:)`, which returns 0 for
  `ar`.
- `tools/shape_test.py` shapes `حاسبة خزانات السوائل` with HarfBuzz and asserts the run
  contains presentation forms (U+FE70–U+FEFF), i.e. the text was joined, not copied.

## Layout

| concern | rule |
|---|---|
| direction | `dir="rtl"` on the document, never per-element flipping |
| properties | logical: `margin-inline-start`, `padding-inline-end`, `inset-inline` |
| icons | only arrows and playback mirror; the mark never mirrors |
| numbers | always `direction: ltr` and Western digits, even inside Arabic text |
| mixed runs | `Page.mixed()` with an explicit script per run; never a single run with `rtl=True` |
| line breaks | Arabic breaks at spaces, never inside a joined cluster |

## Why the mark does not mirror

The aperture is at the lower right, between −78° and −30°. Mirroring it would move the outlet
to the lower left and change the reading of the bar — the bar reaches *toward the outlet*. A
mirrored mark is a different mark, and the geometry hash would change.

## Bilingual lockups

`brand/lockups/*-ar.svg` set the Arabic descriptor in IBM Plex Sans Arabic at the same optical
size as the Latin descriptor, not at the same point size: the Arabic face has a larger x-height
at equal point size, so the sizes differ by 1 pt and the *cap heights* match.
