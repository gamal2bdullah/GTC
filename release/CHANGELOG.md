# Changelog

## v7.0.0.0 — GTC7-fbd9c9cac193

The release that closes the audit.

**Closed · 113 of 116.** Every closure has a proof path in `validation/data/defect_register.csv`
and a row in `DEFECT_CLOSURE.md`.

**Deferred · 3.** CM-05 (trademark survey in Yemen/the Gulf), CM-06 (human recognition test),
CM-07 (device install / `assetutil`). Each has a runbook with commands and an acceptance
criterion; none is claimed as done.

### The three fixes that mattered most

1. **The tools exist and they run.** v6 said "everything is generated" and shipped no
   generator (V2-08). v7 ships 54 Python tools, and gate G3 rebuilds the mark from a
   clean root and compares the SHA-256.
2. **The monochrome icon keeps the level.** v6's themed icon lost the liquid (V2-25). The
   monochrome layer now draws the liquid as a fill so the waterline survives tinting, and the
   check measures the alpha column at 540 px.
3. **The token files compile.** v6's Swift and Kotlin token files could not be compiled as
   written (V2-09/10/11). One camelisation rule now feeds seven emitters, `Color(hex:)` ships
   beside the tokens, and gate G2 validates every identifier.

### Everything else

- print master rewritten as PDF/X-4, DeviceCMYK, TrimBox/BleedBox, outlined type (CM-08, V1-26/27)
- DOCX templates moved from US Letter to A4 (CM-09)
- fonts shipped with their OFL texts and a NOTICE (V2-38, V1-13/14)
- competitive + legal validation shipped with sources and a runbook for the gap (V2-43, CM-05)
- 57-icon corpus re-indexed with hashes; measurements re-run (V1-34)
- schema: twelve release gates, 326 checks, a scorer with a published formula
