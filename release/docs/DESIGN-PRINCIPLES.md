# Design principles

1. **The instrument is the brand.** The mark is a gauge because the product is a gauge. Nothing
   in the system is decoration that could not be derived from the measurement it represents.
2. **Volume, not height.** Every scale in this system is solved by area. The graduations are
   chords of a circular segment; the liquid's surface is the diameter at 50.000 %.
3. **One pen.** 44.0 units in the mark, 2 px in the UI,
   6 units in the graduations. The exceptions are optical and documented in `docs/ICONS.md`.
4. **Dark ground, luminous liquid.** The category's palette is measured in
   `validation/data/palette_stats.json`; the mark's differentiation is structural, and the
   report says so rather than claiming a colour advantage it does not have.
5. **Type is a document, not a texture.** Arabic is shaped, never tracked. Latin tracking is
   negative at display sizes and zero at text sizes.
6. **Everything is generated.** A number that is not produced by code is a number nobody can
   defend six months later.
7. **Say what is deferred.** A runbook is worth more than a claim.

The plate list is not a sentence in this document: it is `FACTS.json > plates`.
