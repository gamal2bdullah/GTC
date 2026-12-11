# Mathematical Methods, Quadrature & Coordinate Contract — GamalTankCalc V4

**Engine Version:** `gamaltankcalc-engine-4.0.0`  
**Modules:** `:core:geometry-model`, `:core:calculation-engine`

---

## 1. Canonical Right-Handed 3D Coordinate Contract

In `CanonicalTankAssembly`:
- **Local Tank Frame $(x, y, z)$:**
  - $x$: Longitudinal vessel axis (Left head -> Cylindrical shell $[0, L]$ -> Right head for horizontal tanks; origin at center for spheres/prisms).
  - $y$: Lateral horizontal transverse axis ($y \in [-W/2, +W/2]$).
  - $z$: Nominal vertical transverse axis ($z = 0$ at nominal internal bottom before inclination; $z \in [-R, +R]$ centered on cylinder axis).
- **Inclination Transform ($\theta = \text{inclinationDeg}$ about lateral $y$-axis):**
  $$X_w = x \cos\theta - z \sin\theta, \qquad Y_w = y, \qquad Z_w = x \sin\theta + z \cos\theta$$
  Every static liquid free surface is a horizontal plane $Z_w = Z_{\min} + h$, where $Z_{\min}$ is the exact lowest internal point of the rotated assembly and $h \in [0, Z_{\max} - Z_{\min}]$ is vertical liquid depth above lowest internal point.

---

## 2. Closed-Form Analytical Solvers (Exact Zero-Quadrature Paths)

1. **Horizontal Circular Slice (`circularSegmentArea(R, d)`):**
   For liquid depth $d \in [0, 2R]$ in a circular cross-section of radius $R$:
   $$A(R, d) = R^2 \arccos\!\left(\frac{R - d}{R}\right) - (R - d)\sqrt{2Rd - d^2}, \qquad w(R, d) = 2\sqrt{2Rd - d^2}, \qquad s(R, d) = 2R\arccos\!\left(\frac{R - d}{R}\right)$$
2. **Spherical Tank ($R = D/2$):**
   $$V(h) = \frac{\pi h^2}{3}(3R - h), \qquad A_{\text{wet}}(h) = 2\pi R h, \qquad A_{\text{free}}(h) = \pi(2Rh - h^2)$$
3. **Rectangular Prism ($L \times W \times H$, $\theta = 0^\circ$):**
   $$V(h) = L W h, \qquad A_{\text{wet}}(h) = L W + 2(L + W)h$$
4. **Horizontal Oval Tanks ($\theta = 0^\circ$):**
   - **Elliptical Cross-Section** (semi-axes $a = W/2, b = H/2$): Exact affine scaling of unit circle: $V(h) = L \cdot \frac{a}{b} A_{\text{circle}}(b, h)$.
   - **Stadium / Obround Cross-Section** ($W \ge H$, semicircular ends $r = H/2$ + central rectangle $(W - H) \times H$): $V(h) = L \left[(W - H)h + A_{\text{circle}}(r, h)\right]$.
5. **Vertical Axisymmetric Tanks ($\theta = 0^\circ$):** Exact closed-form frustum/cone, spherical cap, ellipsoidal cap, and cylindrical shell integrals along $z$.
6. **Oblate & Prolate Ellipsoidal Full Head Surface Areas:**
   - Oblate ($a < R$, $e = \sqrt{1 - a^2/R^2}$): $S = \pi R^2 + \frac{\pi a^2}{2e}\ln\!\left(\frac{1+e}{1-e}\right)$.
   - Prolate ($a > R$, $e = \sqrt{1 - R^2/a^2}$): $S = \pi R^2 + \frac{\pi R a}{e}\arcsin(e)$.

---

## 3. Adaptive 15-Point Gauss–Kronrod (`G7–K15`) Quadrature

For partial horizontal shaped/torispherical heads and inclined vessels ($\theta \ne 0^\circ$):
- Integrates exact cross-sectional slice area $A(x; Z_{\text{surf}})$, wetted arc $s(x; Z_{\text{surf}})\sqrt{1 + (dr/dx)^2}$, and free-surface chord width along longitudinal station $x \in [x_{\min}, x_{\max}]$, breaking integration intervals cleanly at weld-line/knuckle transitions ($x_{\text{leftWeld}}, x_{\text{leftKnuckle}}, x_{\text{rightWeld}}, \dots$) so $C^1$/$C^0$ discontinuities never degrade polynomial order.
- Embedded 7-point Gauss / 15-point Kronrod rule estimates local error $|I_{K15} - I_{G7}|$ on each subinterval and bisects recursively (`relTol = 1e-10`, `absTol = 1e-12`, `maxDepth = 18`), returning an explicit `IntegrationResult(value, estimatedAbsError, converged)`.

---

## 4. Safeguarded Brent–Dekker Inverse Solver (`solveFromVolume`)

Given target volume $V^* \in (0, V_{\text{full}})$, solves $f(h) = V(h) - V^* = 0$ on bracket $[0, H_{\text{span}}]$:
- Combines inverse quadratic interpolation and secant steps when strictly inside the shrinking bracket and converging faster than bisection, falling back automatically to exact midpoint bisection whenever derivatives flatten near shallow bottom/top cusps (`tol = 1e-9 * H_span`).

---

## 5. Outer-Minus-Inner Wall Volume & Empty Mass

For wall thickness $t > 0$, GamalTankCalc V4 constructs an explicit **outer shell assembly** ($R_{\text{out}} = R_{\text{in}} + t$, head depths/radii offset outward by $+t$) and computes:
$$V_{\text{wall}} = V_{\text{outer,full}} - V_{\text{inner,full}}, \qquad m_{\text{empty}} = \rho_{\text{wall}} V_{\text{wall}}$$
eliminating the curvature underestimation error of $A_{\text{inner}} \cdot t$ on thick-walled pressure vessels.
