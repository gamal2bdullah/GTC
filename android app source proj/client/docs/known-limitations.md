# Known Limitations & Deferred 4.x Roadmap — GamalTankCalc V4 (`v4.0.0`)

In accordance with GamalTankCalc V4's truth-in-engineering policy, all scope boundaries and environment limitations are disclosed transparently.

## 1. Deferred P2 / P3 Geometry Families (`PLANNED_FOR_LATER_4X`)

The following four complex geometry families are listed in the Geometry Catalogue with status `PLANNED_FOR_LATER_4X` and return `CalculationStatus.UNSUPPORTED_CONFIGURATION` rather than unvalidated approximations:
1. **`STEPPED_DIAMETER_TANK` (P2):** Multi-course stepped internal-diameter vertical cylinders (course strapping circumferences are supported in `CalibrationJob`, while full inclined free-surface integration across stepped frusta is deferred to v4.1).
2. **`MULTI_COMPARTMENT_SHARED_SHELL` (P2):** Shared-bulkhead multi-compartment road/storage tankers with inter-bulkhead dish displacement.
3. **`CUSTOM_AXISYMMETRIC_PROFILE` (P2):** Arbitrary user-tabulated $(r_i, z_i)$ monotone spline revolution vessels.
4. **`IRREGULAR_SURVEY_GEOMETRY` (P3):** 3D laser-scanned point-cloud / mesh tanks and sumps.

## 2. Rigid-Body & Single-Phase Fluid Assumptions

- Tank shells are modeled as **rigid bodies** at the specified dimensions (hydrostatic liquid-head shell hoop expansion and floating-roof leg displacement are not modeled).
- Liquid free surfaces are modeled as **planar gravity surfaces** normal to the Earth gravity vector (zero sloshing/vortexing; single liquid phase without water-bottom interface gauging or API MPMS Ch. 11.1 petroleum thermal VCF/CTL tables).
- Internal deadwood (heating coils, ladders, internal stiffeners) is represented only via bounded dead-bottom heel height (`deadBottomHeightMeters`), not arbitrary 3D deadwood tables.

## 3. Build Sandbox Verification Boundary

- Because `/dev/kvm` hardware virtualization was unavailable in the CI build container, automated verification used pure JVM suites + Robolectric 4.14.1 (Android shadow runtime + Compose UI testing + real SQLite + real PDFBox rendering) rather than hardware-emulated `GLES20` frame capture. Running a 5-minute interactive smoke check on a physical Android phone/tablet (especially 3D orbit/cutaway gestures and Android Share sheet handoff) is recommended prior to public store release.
