# 3D Technical Visualization & 2D Engineering Fallback — GamalTankCalc V4

## 1. Architectural Separation of Authority

Per Master Plan Section 8.6:
- **Zero Mesh Volume Authority:** Neither `ParametricTankMeshGenerator` nor `Tank3DViewport` ever calculates engineering volume, mass, or surface area.
- **Shared Canonical Geometry:** Both the 2D engineering schematic (`Tank2DEngineeringDiagram`) and the 3D scene (`Tank3DScene`) are generated deterministically from the validated canonical `TankAssembly` and `CalculationResult` (`liquidLevelMeters`, `inclinationDeg`).

## 2. OpenGL ES 2.0 Interactive Viewport (`Tank3DViewport.kt`)

Implemented in `:core:design-system` using Android's universal hardware-accelerated `GLSurfaceView` + `GLES20` shader pipeline (zero heavy native `.so` dependencies):
- **Camera Controls:** Single-finger orbit (azimuth/elevation), two-finger pinch zoom (`scale`), two-finger pan, and one-tap orthographic/isometric camera presets (`Iso`, `Front`, `Side`, `Top`, `Reset`).
- **Engineering Visual Layers:**
  - Translucent outer tank shell with directional diffuse + ambient shading,
  - Wireframe structural meridian/circumferential ribs,
  - Clipped internal liquid volume body (`z_world <= z_min + h`) + top free-surface meniscus plane,
  - Longitudinal cutaway half-shell toggle (`Cutaway`) to inspect internal liquid level and head contours,
  - XYZ datum triad (`Red = X`, `Green = Y`, `Blue = Z` vertical level axis) and sensor marker.

## 3. Deterministic 2D Engineering Fallback (`Tank2DEngineeringDiagram`)

- Available as a live preview inside the **Dimension Editor** and as a 1-tap fallback (`2D Technical Fallback` / automatic graceful fallback if `GLES20` context creation is unavailable on headless/low-end hardware).
- Draws scaled true-proportion longitudinal tank profiles (including flat, ellipsoidal, hemispherical, torispherical, conical, spherical, rectangular, and oval contours), liquid fill level line, inclination tilt rotation, and sensor coordinate crosshairs.
