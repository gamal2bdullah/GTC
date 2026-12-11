# Contributing to GamalTankCalc V4

Thank you for contributing to **GamalTankCalc V4**. Because engineers and technicians rely on this tool for storage-tank geometry and capacity calculations, all contributions must satisfy strict engineering, licensing, and localization gates.

## Contribution Rules

1. **License Compatibility (`GPL-2.0-or-later`):** All contributed code must be compatible with GNU GPL v2.0-or-later and preserve upstream attribution to Paul Lutus (`NOTICE.md`). Never copy copyrighted text, tables, or figures from ISO/API/OIML/NIST standards.
2. **Engine Isolation:** Modules `:core:common`, `:core:units`, `:core:geometry-model`, `:core:validation`, and `:core:calculation-engine` must remain pure Kotlin JVM modules with zero Android UI, Room, or 3D dependencies.
3. **Mathematical Verification:** Any new geometry family or head profile cannot be marked `IMPLEMENTED_AND_VALIDATED` unless accompanied by:
   - Documented equations and assumptions in `docs/math-methods.md` and `docs/geometry-catalog.md`,
   - Closed-form or independent quadrature reference benchmarks in `TankCalculationBenchmarkAndInvariantTest`,
   - Monotonicity, bounds (`0 <= V(h) <= V_full`), and inverse solver round-trip (`height -> volume -> height`) property tests.
4. **Bilingual Parity (EN + AR RTL):** Every user-facing label, unit description, validation message, and report field must provide natural English and Arabic engineering terminology (`BilingualText` / `values` + `values-ar`).
5. **Truthful Metrology Wording:** Never introduce phrases claiming legal certification, custody-transfer approval, or unverified standard compliance.
