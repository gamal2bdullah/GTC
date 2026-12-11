# Calibration-Support Boundaries & Metrology Scope — GamalTankCalc V4

## 1. Truth-in-Engineering Policy

GamalTankCalc V4 distinguishes strictly between **rigid-body geometric engineering calculations**, **bounded field strapping observation records**, and **regulated legal-metrology / custody-transfer calibration standards**.

### Prohibited Wording Gate
Across source code, localized string tables (`values/strings.xml`, `values-ar/strings.xml`), calculation outputs, and exported PDF/XLSX/CSV reports, GamalTankCalc V4 **never** claims that an output is:
- *"certified"*, *"approved"*, *"officially calibrated"*, *"custody-transfer accurate"*, *"API compliant"*, or *"ISO compliant"*.
- Automated tests (`TankCalculationBenchmarkAndInvariantTest` and `ReportingExportTest`) assert the absence of these phrases in generated outputs.

## 2. What `CalibrationJob` Implements in V4.0.0

Screen 15 (`CalibrationJobScreen`) and `CalibrationSupportEvaluator` (`:core:calculation-engine`) provide a **Bounded Field Strapping & Survey Observation Record**:
1. **Course-by-Course External Circumference Strapping:**
   - Accepts measured external circumference $C_{\text{ext},i}$, course height $H_i$, and shell plate thickness $t_i$ per shell course.
   - Deducts plate thickness geometrically: $D_{\text{int},i} = \frac{C_{\text{ext},i}}{\pi} - 2 t_i$.
2. **Documented Linear Thermal Shell Correction:**
   - Applies documented isotropic sheet expansion factor between measurement shell temperature $T_{\text{meas}}$ and reference temperature $T_{\text{ref}}$:
     $$k_T = 1 + 2 \alpha_{\text{shell}} (T_{\text{ref}} - T_{\text{meas}})$$
     where default $\alpha_{\text{shell}} = 1.2 \times 10^{-5}\text{ °C}^{-1}$ (carbon steel, user-editable for stainless steel or aluminum).
3. **Traceable Field Observation Metadata:**
   - Records operator name, organization, strapping tape / laser distometer IDs, calibration due dates, ambient/shell temperatures, field notes, and **blank/unsigned** Prepared-By / Reviewed-By sign-off lines for human signature after printing.

## 3. What Remains Explicitly Out of Scope in V4.0.0

The following specialized custody-transfer adjustments are **not** computed in V4.0.0 and are disclosed as out-of-scope:
- Hydrostatic liquid-head shell ring expansion (`API MPMS Ch. 2.2A` / `ISO 7507-1` shell stress hoop dilation).
- Floating-roof displacement / critical zone leg tables.
- Optical reference line (`ISO 7507-2` / `API MPMS Ch. 2.2B`), optical triangulation (`Ch. 2.2C`), and electro-optical distance-ranging (`Ch. 2.2D`) raw station reductions.
- Deadwood strapping tables for complex internal heating coils, ladders, and sumps.
- Petroleum VCF/CTL thermal liquid volume correction tables (`API MPMS Ch. 11.1` / `ASTM D1250`).
