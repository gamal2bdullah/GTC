# Engineering & Mathematical Validation Report — GamalTankCalc V4

**Engine Version:** `gamaltankcalc-engine-4.0.0`  
**Verification Suite:** `:core:calculation-engine:test` (`TankCalculationBenchmarkAndInvariantTest.kt`) + `:core:units:test` + `:core:validation:test`  
**Execution Status:** **PASSED (`0 failures, 0 errors`)**

---

## 1. Independent Analytical & Literature Reference Corpus

| Benchmark Case | Geometry & Parameters | Exact / Independent Reference Value | GamalTankCalc V4 Computed Value | Relative Error | Status |
|---|---|---|---|---|---|
| **Paul Lutus Propane Tank Benchmark** | Horizontal cylinder $L=96\text{ in}$, $D=72\text{ in}$ ($R=36\text{ in}$), left & right 2:1 elliptical heads ($a=18\text{ in}$) | $\frac{155,520\pi}{231} = 2,115.06705380\text{ US gal}$ (50% fill $= 1,057.53352690\text{ US gal}$) | `2,115.06705380 US gal` (50% fill `1,057.53352690 US gal`) | `< 1.0e-10` | **PASS** |
| **ASME Flanged & Dished (`ASME_FD`) Head** | Torispherical head $R_c = D$, $r_k = 0.06D$, $L_{sf} = 0$ ($D = 2.0\text{ m}$) | Dimensionless $V_{\text{dish}} / D^3 = 0.080999004291$ (independent high-order analytical meridian integral) | $V_{\text{dish}} / D^3 = 0.080999004291$ | `< 1.0e-11` | **PASS** |
| **DIN 28011 Klöpper Head** | Torispherical head $R_c = D$, $r_k = 0.10D$, $L_{sf} = 0$ ($D = 2.0\text{ m}$) | Dimensionless $V_{\text{dish}} / D^3 = 0.098965995118$ | $V_{\text{dish}} / D^3 = 0.098965995118$ | `< 1.0e-11` | **PASS** |
| **DIN 28013 Korbbogen Head** | Torispherical head $R_c = 0.8D$, $r_k = 0.154D$, $L_{sf} = 0$ ($D = 2.0\text{ m}$) | Dimensionless $V_{\text{dish}} / D^3 = 0.130771733522$ | $V_{\text{dish}} / D^3 = 0.130771733522$ | `< 1.0e-11` | **PASS** |
| **Spherical Tank Partial Cap Formula** | Sphere $D = 4.0\text{ m}$ ($R = 2.0\text{ m}$) across $h \in [0, 4\text{ m}]$ | Exact $V(h) = \frac{\pi h^2}{3}(3R - h)$, $A_{\text{wet}}(h) = 2\pi R h$ | Matches exact closed form at all 21 test levels | `< 1.0e-12` | **PASS** |
| **Vertical Cone-Bottom Hopper Cylinder** | Cylinder $D = 3.0\text{ m}$, $H_{\text{cyl}} = 4.0\text{ m}$, bottom cone $H_{\text{cone}} = 1.5\text{ m}$ ($d_0 = 0$) | $V_{\text{cone}} = \frac{1}{3}\pi R^2 H_{\text{cone}} = 3.534291735\text{ m}^3$; $V_{\text{full}} = 31.808625618\text{ m}^3$ | `3.534291735 m³` at cone transition; `31.808625618 m³` full | `< 1.0e-11` | **PASS** |
| **Horizontal Oval Stadium (Obround) Tank** | Width $W = 2.6\text{ m}$, Height $H = 1.6\text{ m}$, Length $L = 5.0\text{ m}$ | Exact $\left((W-H)H + \frac{\pi H^2}{4}\right)L = (1.6 + 0.64\pi)\times 5 = 18.053096491\text{ m}^3$ | `18.053096491 m³` | `< 1.0e-10` | **PASS** |
| **Thick-Wall Outer-Minus-Inner Shell Volume** | Flat-end cylinder $D_{\text{in}} = 2.0\text{ m}$, $L_{\text{in}} = 4.0\text{ m}$, $t = 0.05\text{ m}$ | Exact $V_{\text{outer}} - V_{\text{inner}} = \pi(1.05)^2(4.10) - \pi(1.0)^2(4.0) = 1.6344136\text{ m}^3$ (naive $A_{\text{in}} t = 1.570796\text{ m}^3$ underestimates by `3.9%`) | `1.6344136 m³` | `< 1.0e-10` | **PASS** |

---

## 2. Mathematical Invariants & Property Verification Across All 10 Shipped Families

Every one of the 10 `IMPLEMENTED_AND_VALIDATED` geometry families was verified under automated property loops (`verifyGeometryInvariants` in `TankCalculationBenchmarkAndInvariantTest.kt`):

1. **Boundary Exactness:** $V(0) = 0$ and $V(H_{\text{span}}) = V_{\text{full}}$ within `1e-9 m³`.
2. **Non-Negativity & Upper Bound:** $0 \le V(h) \le V_{\text{full}}$ for 41 sampled levels $h_k = \frac{k}{40} H_{\text{span}}$.
3. **Strict Monotonicity:** $h_2 > h_1 \implies V(h_2) > V(h_1)$ across the entire open span $(0, H_{\text{span}})$.
4. **Inverse Solver Round-Trip (`solveFromVolume` via Brent–Dekker):** For interior fill fractions $f \in \{0.02, 0.10, 0.25, 0.50, 0.75, 0.90, 0.98\}$, solving $V(h^*) = V(h)$ recovers $h^*$ with $|h^* - h| / H_{\text{span}} < 10^{-7}$.
5. **Symmetric Tank Mid-Span Invariant:** Every vertically symmetric horizontal tank (`Flat`, `Symmetric Shaped Caps`, `Torispherical`, `Capsule`, `Spherical`, `Rectangular`, `Oval Elliptical`, `Oval Stadium`) yields $V(0.5 H_{\text{span}}) / V_{\text{full}} = 0.5000000 \pm 10^{-8}$.
6. **Rigid-Body Inclination Conservation (`0°..90°`):** Full capacity $V_{\text{full}}$ of an asymmetric shaped-head cylinder inclined at `0°`, `7.5°`, `22°`, `45°`, and `90°` remains invariant within `< 10^{-7}` relative tolerance.
7. **Dead-Bottom Separation:** Setting `deadBottomHeightMeters > 0` leaves gross geometric `liquidVolumeM3` unaltered while reporting `deadBottomVolumeM3` and `netExtractableVolumeM3 = max(0, liquidVolumeM3 - deadBottomVolumeM3)` separately.
