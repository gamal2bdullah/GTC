# Accessibility

## Contrast, computed

Every pair below is computed from `system/tokens/tokens.json` by `tools/tokens_gen.py`. The
matrix is exhaustive; the eighteen weakest are printed here because those are the ones that
matter.

| pair | ratio | use | verdict |
|---|---|---|---|
| `white on mint` | 1.67 | non-text | — |
| `s1@chalk` | 4.69 | text | — |
| `on-app-low/app-surface` | 4.97 | text | — |
| `s4@chalk` | 5.02 | text | — |
| `error@app-surface` | 5.21 | text | — |
| `on-light-mid/light-bg` | 5.22 | text | — |
| `copper on chalk` | 5.39 | text | — |
| `s3@chalk` | 5.62 | text | — |
| `copper-lit on petrol` | 5.86 | text | — |
| `copper on white` | 6.02 | text | — |
| `s2@chalk` | 6.04 | text | — |
| `s4@app` | 6.34 | text | — |
| `s5@chalk` | 6.57 | text | — |
| `s5@app` | 7.05 | text | — |
| `ok@app-surface` | 7.28 | text | — |
| `s3@app` | 7.84 | text | — |
| `s1@app` | 7.87 | text | — |
| `warn@app-surface` | 7.89 | text | — |

**The lowest text pair in the system is `s1@chalk` at
4.69 : 1** — above 4.5, which is AA for body text.

**The forbidden pair is white on mint at
1.67 : 1.** It appears nowhere: not in the plates, not in
the deck, not in the app surfaces, not in the Android icons. It is not "used sparingly" — it is
a build failure if it appears.

## The rules

1. **Mint is a surface, not a text colour.** On petrol it is a 9.9 : 1 accent; on chalk it is
   1.67 : 1 and is banned.
2. **Copper carries emphasis on light grounds** (`#A04A1A`, 5.39 : 1 on chalk) and `copper-lit`
   on dark ones (`#E4834B`, 6.4 : 1 on petrol).
3. **Type never goes below 11 px body / 9 px label** and the label style is tracked, not small.
4. **Arabic is never tracked.** Letter-spacing breaks the joins; the CSS sets
   `letter-spacing: normal` for `[lang=ar]` and the Swift/Kotlin helpers return 0.
5. **Hit targets are 48 dp** on touch and 24 px on pointer.
6. **Motion honours `prefers-reduced-motion`**: the pour (640 ms) becomes a cut, and the
   app-level transitions drop to 0 ms.

## Non-visual

- Every icon in `system/pictograms/` carries `<title>` and `role="img"`.
- The PUA icon font is never the only representation of an action — see
  `android/ACCESSIBILITY.md`.
- The deck and the handbook have a logical reading order; the handbook carries bookmarks
  (`docs/PRINT.md`).
