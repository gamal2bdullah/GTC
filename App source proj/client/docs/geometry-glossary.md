# Geometry Glossary & Parameter Definitions — GamalTankCalc V4

**Document version:** `1.0`  
**Module:** `:core:geometry-model`

Overloaded legacy terms (such as calling spherical segments, 2:1 ellipsoidal heads, and ASME dished heads "elliptical/dished" interchangeably) are strictly prohibited in GamalTankCalc V4. Every geometry and head profile has an explicit mathematical definition.

---

## 1. End-Cap / Head Profiles (Axisymmetric Shell Radius $R = D/2$)

| Head Type (`HeadProfile`) | Parameters | Meridional Radius $r(u)$ for $u \in [0, h_{\text{total}}]$ from Head Tip/Apex to Shell Tangent | Exact Full Internal Head Volume | Notes & Restrictions |
|---|---|---|---|---|
| **`FlatHead`** | None ($h = 0$) | $r = R$ disk | $0$ | Flat circular bulkhead / bottom plate |
| **`HemisphericalHead`** | Implicit $h = R$ | $r(u) = \sqrt{2 R u - u^2}$ | $\frac{2}{3}\pi R^3$ | Exact hemisphere tangent to cylinder |
| **`EllipsoidalHead`** | `semiAxisDepth` $h > 0$ (with preset `TWO_TO_ONE` setting $h = D/4 = R/2$) | $r(u) = R \sqrt{1 - \left(\frac{h - u}{h}\right)^2}$ | $\frac{2}{3}\pi R^2 h$ | Supports both oblate ($h < R$, including standard 2:1 ellipsoidal $h = R/2$) and prolate ($h > R$) heads with distinct exact surface-area equations |
| **`SphericalSegmentHead`** | Explicit mode: either `BY_CAP_DEPTH` ($0 < h \le R$) or `BY_CROWN_RADIUS` ($R_s \ge R$), never overloaded | $R_s = \frac{R^2 + h^2}{2h}$, $h = R_s - \sqrt{R_s^2 - R^2}$; $r(u) = \sqrt{R_s^2 - (R_s - u)^2}$ | $\frac{\pi h}{6}(3R^2 + h^2)$ | Shallow dished cap without torus knuckle; joins shell at slope discontinuity unless $h = R$ |
| **`TorisphericalDishedHead`** | `crownRadius` $R_c$, `knuckleRadius` $r_k$, `straightFlange` $L_{sf} \ge 0$ | Three exact $C^1$-tangent zones: spherical crown cap + toroidal knuckle arc + cylindrical straight flange | Exact analytical sum $V_{\text{crown}} + V_{\text{knuckle}} + \pi R^2 L_{sf}$ cross-checked by G7-K15 quadrature | Constraints: $0 < r_k < R \le R_c$ (e.g. ASME F&D $R_c = 2R, r_k = 0.12R$; DIN 28011 Klöpper $R_c = 2R, r_k = 0.20R$; DIN 28013 Korbbogen $R_c = 1.6R, r_k = 0.308R$) |
| **`ConicalHead`** | `axialLength` $h > 0$, optional `truncationRadius` $r_0 \in [0, R)$ | $r(u) = r_0 + (R - r_0)\frac{u}{h}$ | $\frac{\pi h}{3}(R^2 + R r_0 + r_0^2)$ | Full cone when $r_0 = 0$; truncated frustum head when $0 < r_0 < R$ |

### Torispherical Head Exact Meridional Equations
Given internal shell radius $R$, crown radius $R_c \ge R$, knuckle radius $0 < r_k < R$, and straight flange $L_{sf} \ge 0$:
- Radial center of knuckle torus: $c_r = R - r_k \ge 0$.
- Sine/cosine of crown-to-knuckle tangency angle $\alpha$:
  $$\sin\alpha = \frac{R - r_k}{R_c - r_k}, \qquad \cos\alpha = \sqrt{1 - \sin^2\alpha}$$
- Crown dish axial depth: $h_c = R_c(1 - \cos\alpha)$.
- Knuckle axial depth: $h_k = r_k\cos\alpha$.
- Inside dish depth (excluding straight flange): $h_{\text{dish}} = h_c + h_k = R_c - \sqrt{(R_c - r_k)^2 - (R - r_k)^2}$.
- Total internal head depth from crown apex ($u = 0$) to weld line ($u = h_{\text{total}}$): $h_{\text{total}} = h_{\text{dish}} + L_{sf}$.
- Piecewise radius $r(u)$:
  1. **Crown zone** $u \in [0, h_c]$: $r(u) = \sqrt{R_c^2 - (R_c - u)^2}$.
  2. **Knuckle zone** $u \in (h_c, h_{\text{dish}}]$: $r(u) = (R - r_k) + \sqrt{r_k^2 - (h_{\text{dish}} - u)^2}$.
  3. **Straight flange** $u \in (h_{\text{dish}}, h_{\text{total}}]$: $r(u) = R$.

---

## 2. Tank Geometry Families & Release Classification

| Catalogue ID | Priority | Geometry Family | Dimensions (Internal Basis) | Supported Orientations | V4.0.0 Status |
|---|---|---|---|---|---|
| `HORIZONTAL_CYLINDER_FLAT` | P0 | Horizontal Circular Cylinder (Flat Ends) | $D$ (or $R$), shell length $L$ | Horizontal, Vertical, Inclined | `IMPLEMENTED_AND_VALIDATED` |
| `CYLINDER_WITH_END_CAPS` | P0 | Cylindrical Tank with Independent Left/Right End Caps (`Flat`, `Ellipsoidal`, `Hemispherical`, `SphericalSegment`, `Conical`) | $D$, $L$, Left Head params, Right Head params | Horizontal, Vertical, Inclined | `IMPLEMENTED_AND_VALIDATED` |
| `VERTICAL_CYLINDER` | P0 | Vertical Circular Storage Tank (Flat or Shaped Bottom/Roof) | $D$, shell height $H$, Bottom/Top Head params | Vertical, Inclined (small tilt) | `IMPLEMENTED_AND_VALIDATED` |
| `TORISPHERICAL_CYLINDER` | P1 | Cylindrical Vessel with Torispherical / Dished Heads (`ASME F&D`, `Klöpper`, `Korbbogen`, `Custom`) | $D$, $L$, Left/Right $(R_c, r_k, L_{sf})$ | Horizontal, Vertical, Inclined | `IMPLEMENTED_AND_VALIDATED` |
| `SPHERICAL_TANK` | P1 | Spherical Storage Tank (Horton Sphere) | Internal diameter $D = 2R$ | All (isotropic) | `IMPLEMENTED_AND_VALIDATED` |
| `RECTANGULAR_TANK` | P1 | Rectangular / Square Prism Tank | Length $L$, Width $W$, Height $H$ | Horizontal/Upright, Longitudinal Tilt | `IMPLEMENTED_AND_VALIDATED` |
| `CAPSULE_TANK` | P1 | Capsule Tank (Cylinder + Hemispherical Ends) | Diameter $D = 2R$, straight shell length $L$ | Horizontal, Vertical, Inclined | `IMPLEMENTED_AND_VALIDATED` |
| `OVAL_ELLIPTICAL_TANK` | P1 | Elliptical Cross-Section Tank | Horizontal width $W = 2a$, vertical height $H = 2b$, length $L$ | Horizontal, Vertical, Inclined | `IMPLEMENTED_AND_VALIDATED` |
| `OVAL_STADIUM_TANK` | P1 | Obround / Stadium Cross-Section Tank (Flat Sides + Semicircles) | Width $W$, Height $H$, length $L$ | Horizontal, Vertical, Inclined | `IMPLEMENTED_AND_VALIDATED` |
| `VERTICAL_CONE_BOTTOM_TANK` | P2 (Shipped) | Vertical Cylinder with Conical / Frustum Hopper Bottom | Cylinder $D$, cylinder height $H_c$, cone height $H_{\text{cone}}$, outlet diameter $D_0$ | Vertical, Inclined | `IMPLEMENTED_AND_VALIDATED` |
| `STEPPED_DIAMETER_TANK` | P2 | Stepped-Diameter Multi-Section Tank | Axial segments & transition frustums | — | `PLANNED_FOR_LATER_4X` (v4.1) |
| `MULTI_COMPARTMENT_TANK` | P2 | Multi-Compartment Shared-Shell Tank | Bulkhead stations & dished partitions | — | `PLANNED_FOR_LATER_4X` (v4.1) |
| `CUSTOM_AXISYMMETRIC_TANK` | P2 | Custom Axisymmetric Profile (`(x_i, r_i)` table) | Monotonic station table | — | `PLANNED_FOR_LATER_4X` (v4.2) |
| `IRREGULAR_SURVEY_TANK` | P3 | Custom Non-Axisymmetric / Irregular Survey Geometry | 3D point-cloud / strapping table | — | `UNSUPPORTED` (v4.3+ research) |

## 3. Internal vs External Dimensions & Wall Volume Model

- **Dimension Basis (`DimensionBasis`):**
  - `INTERNAL` (default): User enters internal dimensions directly. Outer shell boundary for wall-volume calculation is constructed by offsetting normal outward by wall thickness $t > 0$ (e.g. $R_{\text{out}} = R + t$; for flat ends $L_{\text{out}} = L + 2t$; for curved heads outer head thickness offset $t$).
  - `EXTERNAL`: User enters external overall dimensions and mandatory wall thickness $t > 0$; internal dimensions are derived explicitly ($R_{\text{in}} = R_{\text{ext}} - t$, etc.) after verifying $t$ is strictly smaller than all local radii and clearances, and a prominent `DIMENSION_BASIS_CONVERTED` warning records both entered external and derived internal values.
- **Wall Volume Method:** Always computed as **$V_{\text{wall}} = V_{\text{outer\_envelope}} - V_{\text{inner\_cavity}}$**, never as $A_{\text{inner}} \times t$. Every mass output discloses that nozzles, manways, saddles, legs, stiffeners, internal coils, welds, and roof structural members are excluded.
