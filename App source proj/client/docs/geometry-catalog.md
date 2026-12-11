# Geometry Catalogue & Support Matrix — GamalTankCalc V4 (`v4.0.0`)

Every geometry family in GamalTankCalc V4 carries an explicit `FeatureMaturityStatus` (`IMPLEMENTED_AND_VALIDATED` vs `PLANNED_FOR_LATER_4X`). No unvalidated geometry can produce numbers.

---

## 1. Shipped & Validated Geometry Families (10 Families)

| Enum ID (`GeometryFamily`) | Priority | English Name | Arabic Name | Supported Orientations & Head Options | V4.0.0 Status |
|---|---|---|---|---|---|
| `HORIZONTAL_CYLINDER_FLAT` | P0 | Horizontal Flat-End Cylinder | أسطوانة أفقية بنهايتين مسطحتين | Horizontal (`0°`) & Inclined (`0°..90°`) | `IMPLEMENTED_AND_VALIDATED` |
| `HORIZONTAL_CYLINDER_SHAPED_CAPS` | P0 | Horizontal Cylinder with Shaped Caps | أسطوانة أفقية برؤوس مشكلة | Independent Left & Right heads (`FLAT`, `ELLIPSOIDAL_2_TO_1`, `ELLIPSOIDAL_GENERAL`, `HEMISPHERICAL`, `SPHERICAL_DISH`, `CONICAL`), Horizontal & Inclined | `IMPLEMENTED_AND_VALIDATED` |
| `HORIZONTAL_CYLINDER_TORISPHERICAL` | P1 | Horizontal Torispherical / Dished-Head Tank | خزان أفقي برؤوس مقعرة توريسفيرية | Independent `ASME_FD`, `DIN_28011_KLOEPPER`, `DIN_28013_KORBBOGEN`, or custom $(R_c, r_k, L_{sf})$, Horizontal & Inclined | `IMPLEMENTED_AND_VALIDATED` |
| `CAPSULE_TANK` | P1 | Horizontal Capsule Tank | خزان كبسولي أفقي | Cylinder + symmetric hemispherical ends, Horizontal & Inclined | `IMPLEMENTED_AND_VALIDATED` |
| `VERTICAL_CYLINDER_FLAT` | P0 | Vertical Flat-Bottom Cylinder | أسطوانة رأسية بقاع مسطح | Vertical (`0°`) & Tilted (`0°..90°`) | `IMPLEMENTED_AND_VALIDATED` |
| `VERTICAL_CYLINDER_SHAPED_HEADS` | P0 | Vertical Cylinder with Shaped Bottom/Top Heads | أسطوانة رأسية برؤوس علوية وسفلية مشكلة | Independent Bottom & Top heads (all 6 head profiles + torispherical), Vertical & Tilted | `IMPLEMENTED_AND_VALIDATED` |
| `VERTICAL_CONE_BOTTOM_CYLINDER` | P1 | Vertical Cone-Bottom Hopper Tank | خزان رأسي بقاع مخروطي | Cylinder + conical hopper bottom (full cone or truncated frustum outlet $d_0$) + optional top head | `IMPLEMENTED_AND_VALIDATED` |
| `SPHERICAL_TANK` | P1 | Spherical Storage Tank (Horton Sphere) | خزان كروي | Full 3D symmetry | `IMPLEMENTED_AND_VALIDATED` |
| `RECTANGULAR_PRISM_TANK` | P1 | Rectangular / Square Prism Tank | خزان متوازي مستطيلات | Horizontal & Inclined (`L × W × H`) | `IMPLEMENTED_AND_VALIDATED` |
| `OVAL_TANK` | P1 | Horizontal Oval (Elliptical / Stadium) Tank | خزان بيضاوي / مضماري أفقي | True `ELLIPTICAL` and `STADIUM` (obround) cross-sections, Horizontal & Inclined | `IMPLEMENTED_AND_VALIDATED` |

---

## 2. Planned 4.x Geometry Families (Safely Blocked in V4.0.0)

| Enum ID (`GeometryFamily`) | Priority | English Name | Reason Deferred & Runtime Behavior | V4.0.0 Status |
|---|---|---|---|---|
| `STEPPED_DIAMETER_TANK` | P2 | Multi-Course Stepped-Diameter Cylinder | Course strapping is supported in `CalibrationJob`; general inclined stepped-frustum integration is scheduled for v4.1. Returns `UNSUPPORTED_CONFIGURATION`. | `PLANNED_FOR_LATER_4X` |
| `MULTI_COMPARTMENT_SHARED_SHELL` | P2 | Multi-Compartment Shared-Bulkhead Tank | Inter-compartment dished bulkhead displacement modeling scheduled for v4.1. Returns `UNSUPPORTED_CONFIGURATION`. | `PLANNED_FOR_LATER_4X` |
| `CUSTOM_AXISYMMETRIC_PROFILE` | P2 | Custom Tabulated Axisymmetric Vessel | Monotone spline profile editor scheduled for v4.2. Returns `UNSUPPORTED_CONFIGURATION`. | `PLANNED_FOR_LATER_4X` |
| `IRREGULAR_SURVEY_GEOMETRY` | P3 | Irregular 3D Survey / Sump Geometry | Point-cloud / survey table import scheduled for v4.3. Returns `UNSUPPORTED_CONFIGURATION`. | `PLANNED_FOR_LATER_4X` |
