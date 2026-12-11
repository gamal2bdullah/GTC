# Coordinate System & Inclined Tank Contract — GamalTankCalc V4

**Contract version:** `1.0`  
**Modules:** `:core:geometry-model`, `:core:calculation-engine`, `:core:design-system`, `:app` (3D Viewer)

Every solver, 2D dimension diagram, sensor transform, and 3D OpenGL ES scene strictly implements this single right-handed coordinate contract.

---

## 1. Tank-Local Basis $\mathcal{F}_{\text{tank}} = (O_t;\, \hat{x}_t, \hat{y}_t, \hat{z}_t)$

For axisymmetric / cylindrical / capsule / oval / rectangular assemblies in their nominal horizontal local frame:

- **Origin $O_t = (0, 0, 0)$:** Geometric midpoint of the primary shell longitudinal axis (for a cylinder of length $L$, cylinder spans $x_t \in [-L/2, +L/2]$; left/bottom head spans $x_t \in [-L/2 - h_L, -L/2]$; right/top head spans $x_t \in [+L/2, +L/2 + h_R]$).
  - For a pure sphere of radius $R$, $O_t$ is the sphere center and $x_t, y_t, z_t \in [-R, +R]$.
  - For a vertical-native tank (e.g. vertical cone-bottom cylinder or vertical flat-bottom cylinder), the assembly is defined along the axial coordinate $s \in [0, H_{\text{total}}]$ from lowest internal datum ($s = 0$) to roof/top internal boundary ($s = H_{\text{total}}$), mapped cleanly to $\mathcal{F}_{\text{tank}}$ with $\theta = +90^\circ$.
- **$+\hat{x}_t$ (Longitudinal Axis):** Points from the **Left (or Bottom)** end cap toward the **Right (or Top)** end cap.
- **$+\hat{y}_t$ (Transverse Vertical-In-Horizontal Axis):** Points **upward** perpendicular to $\hat{x}_t$ when inclination $\theta = 0^\circ$. At $\theta = 0^\circ$, the lowest internal shell generatrix is $y_t = -R$ (or $-H/2$).
- **$+\hat{z}_t$ (Lateral Right-Handed Axis):** $\hat{z}_t = \hat{x}_t \times \hat{y}_t$, pointing horizontally toward the viewer in a standard front elevation view.

## 2. World Basis $\mathcal{F}_{\text{world}} = (O_w;\, \hat{X}_w, \hat{Y}_w, \hat{Z}_w)$

- **$+\hat{Y}_w$ (World Vertical Up):** Opposite to gravity $\vec{g} = (0, -g, 0)$. Every static liquid free surface is a horizontal plane $Y_w = Y_{\text{level}}$ with unit upward normal $\hat{n}_{\text{level}} = (0, 1, 0)$ in $\mathcal{F}_{\text{world}}$.
- **Inclination Angle $\theta$ (Pitch about $\hat{Z}_w = \hat{z}_t$):**
  - Defined as the angle of the tank longitudinal axis $+\hat{x}_t$ relative to the horizontal plane $+\hat{X}_w$.
  - $\theta = 0^\circ$: **Horizontal installation** ($+\hat{x}_t = +\hat{X}_w$, $+\hat{y}_t = +\hat{Y}_w$).
  - $\theta = +90^\circ$: **Vertical installation** ($+\hat{x}_t = +\hat{Y}_w$, so Left head becomes the **Bottom head** and Right head becomes the **Top head**).
  - $\theta \in (-90^\circ, +90^\circ) \setminus \{0^\circ\}$: **Inclined installation**. Positive $\theta > 0$ raises the Right end ($+x_t$) higher than the Left end ($-x_t$).

### Exact Orthogonal Transform $\mathcal{F}_{\text{tank}} \to \mathcal{F}_{\text{world}}$

$$
\begin{bmatrix} X_w \\ Y_w \\ Z_w \end{bmatrix}
=
\begin{bmatrix}
\cos\theta & -\sin\theta & 0 \\
\sin\theta & \cos\theta & 0 \\
0 & 0 & 1
\end{bmatrix}
\begin{bmatrix} x_t \\ y_t \\ z_t \end{bmatrix}
$$

And the inverse transform $\mathcal{F}_{\text{world}} \to \mathcal{F}_{\text{tank}}$:

$$
x_t = X_w\cos\theta + Y_w\sin\theta, \qquad
y_t = -X_w\sin\theta + Y_w\cos\theta, \qquad
z_t = Z_w
$$

## 3. Level Plane Intersection & Extreme Physical Bounds

Let $Y_{\min}$ and $Y_{\max}$ denote the exact minimum and maximum world vertical coordinates $Y_w$ over all points $(x_t, y_t, z_t)$ on the internal tank boundary:
- At any axial station $x_t$ where the axisymmetric cross-section has radius $r(x_t) \ge 0$, the world vertical span of that cross-sectional circle is:
  $$Y_w(x_t) \in \big[\, x_t\sin\theta - r(x_t)\cos\theta,\;\; x_t\sin\theta + r(x_t)\cos\theta \,\big]$$
  (since $|\cos\theta| \ge 0$ for $\theta \in [-90^\circ, +90^\circ]$).
- Therefore:
  $$Y_{\min} = \min_{x_t \in [x_{\min}, x_{\max}]} \big(x_t\sin\theta - r(x_t)\cos\theta\big), \qquad Y_{\max} = \max_{x_t \in [x_{\min}, x_{\max}]} \big(x_t\sin\theta + r(x_t)\cos\theta\big)$$
- Total vertical liquid span: $H_{\text{span}} = Y_{\max} - Y_{\min} > 0$.
- **Canonical Geometric Liquid Level $h_{\text{geom}} \in [0, H_{\text{span}}]$:** Measured vertically upward along $+\hat{Y}_w$ from $Y_{\min}$:
  $$Y_{\text{level}} = Y_{\min} + h_{\text{geom}}$$
- For $\cos\theta > 0$ ($|\theta| < 90^\circ$), the horizontal plane $Y_w = Y_{\text{level}}$ intersects the cross-section at axial station $x_t$ along a horizontal chord in $(y_t, z_t)$ at local height:
  $$y_{\text{cut}}(x_t) = \frac{Y_{\text{level}} - x_t\sin\theta}{\cos\theta}$$
  Hence the submerged cross-sectional area perpendicular to $\hat{x}_t$ is **exact** circular/elliptical/rectangular segment area $A_{\text{seg}}(x_t, y_{\text{cut}}(x_t))$, and by Cavalieri's principle / Jacobian of orthogonal coordinates:
  $$V(Y_{\text{level}}) = \int_{x_{\min}}^{x_{\max}} A_{\text{seg}}\!\left(x_t,\; \frac{Y_{\text{level}} - x_t\sin\theta}{\cos\theta}\right) dx_t$$
  Notice the crucial exact mathematical truth: because $\mathcal{F}_{\text{tank}} \to \mathcal{F}_{\text{world}}$ is a rigid rotation ($\det R = 1$), integrating $A_{\text{seg}}(x_t, y_{\text{cut}}(x_t))\,dx_t$ along the tank axis $x_t$ gives the **exact 3D Euclidean volume** below $Y_w = Y_{\text{level}}$ with zero approximation in the coordinate Jacobian!

## 4. Sensor Frame & Datum Contract (`SensorConfiguration`)

A field gauging sensor / dip tube has:
1. **Reference Datum Point $P_s = (x_{s,t}, y_{s,t}, z_{s,t})$ in $\mathcal{F}_{\text{tank}}$** (default: lowest internal point $Y_w = Y_{\min}$).
2. **Zero Offset $\Delta h_0$** (distance along sensor axis from $P_s$ to reading zero; default `0.0 m`).
3. **Mounting Axis Mode (`SensorAxisMode`):**
   - `WORLD_VERTICAL` (plumb-bob / vertical radar / hydrostatic level referenced to $+\hat{Y}_w$): reading $s$ corresponds to $Y_{\text{level}} = Y_{w}(P_s) + \Delta h_0 + s$.
   - `TANK_TRANSVERSE_Y` (dipstick mounted perpendicular to cylinder shell along $+\hat{y}_t$, valid when $\cos\theta > 0.05$, i.e. $|\theta| \le 87^\circ$): a reading $s$ along $+\hat{y}_t$ reaches world height $Y_{\text{level}} = Y_w(P_s) + (\Delta h_0 + s)\cos\theta$. If $|\theta| > 87^\circ$, `TANK_TRANSVERSE_Y` becomes nearly horizontal and is explicitly rejected with `UNSUPPORTED_CONFIGURATION`!
   - `TANK_LONGITUDINAL_X` (axial gauge along $+\hat{x}_t$, valid when $|\sin\theta| > 0.05$, i.e. $|\theta| \ge 3^\circ$): a reading $s$ along $+\hat{x}_t$ reaches world height $Y_{\text{level}} = Y_w(P_s) + (\Delta h_0 + s)\sin\theta$. Rejected when $|\theta| < 3^\circ$!
4. **Residual / Dead Volume ($V_{\text{dead}} \ge 0$):**
   - Stored and reported **separately** from total geometric volume $V_{\text{geom}}$.
   - `geometricLiquidVolume`: true physical liquid volume enclosed below $Y_{\text{level}}$.
   - `usableLiquidVolume = max(0.0, geometricLiquidVolume - deadVolume)`: pumpable/dispatchable volume above dead stock.
   - Geometric zero ($h_{\text{geom}} = 0 \implies V_{\text{geom}} = 0$) is **never** corrupted by `deadVolume`.
