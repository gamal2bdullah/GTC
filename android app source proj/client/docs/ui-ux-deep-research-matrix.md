# Deep UI/UX Architectural Research, 16-Option Component Matrix & Proportional Design Specification — GamalTankCalc V4 (`Neo-Glass Expressive Studio`)

**Document Class:** Tier-1 Principal Design System & Human-Machine Interface (HMI) Specification  
**Target Platform:** Android 8.0 – Android 16 (`minSdk = 26`, `targetSdk = 36`, Jetpack Compose Material 3 + M3 Expressive Physics)  
**Bilingual Mandate:** First-Class Native Arabic (`RTL`) & Technical English (`LTR`) Optical Parity  

---

## 1. Foundational Research Synthesis (2025–2026 Benchmarks)

Our architectural decisions synthesize five convergent 2025–2026 design paradigms:
1. **Material 3 Expressive (`M3E`):** Physics-driven `SpringSpec` motion (`spatialSnappy`, `spatialGentle`, `criticalDamped`, `effectsSmooth`), shape-morphing connected button groups (`ButtonGroup` / morphing pill segments), contextual floating toolbars, and split primary/preset action buttons.
2. **Shapr3D & Onshape Mobile Parametric CAD:** Direct canvas manipulation paired with precision inline parametric fields (`QuantityWithUnitField` + popup `CalcPad` expression evaluator + micro-steppers + canonical `SI` echo) so engineers never lose spatial context while typing numbers.
3. **Apple / Linear / Stripe Modular Bento Grid Mathematics:** Strict 3-ratio footprint cap (`1:1`, `2:1`, `2:2`), **Concentric Curvature Law** ($R_{\text{inner}} = \max(8\text{dp},\, R_{\text{outer}} - P_{\text{card}}) = 24\text{dp} - 12\text{dp} = 12\text{dp}$), and **Gutter-to-Radius Coupling** ($G = 0.5 \times R_{\text{outer}} = 12\text{dp}$).
4. **Lucide `24×24` Optical Stroke Grid × Phosphor True Duotone State Hierarchy:** Uniform `24×24` pixel coordinate space (`2px` safe zone, `Round` caps/joins, size-adaptive stroke `1.65px..2.35px`) fused with a **True Duotone Secondary Fill Layer (`18–22%` accent opacity)** for active/featured states, plus bespoke tank-engineering glyphs drafted on the identical grid.
5. **2026 Native Arabic Typography Science (GCC / UXBERT / Voxire Rules):** Zero artificial tracking (`letterSpacing = 0.sp`) across 100% of Arabic styles to preserve cursive ligatures, `+1.0sp` optical font-size compensation, `1.68×–1.75×` line-height for diacritics/descenders, and isolated `LTR` `tnum` runs (`LtrNumericText`) for numbers and SI units.

---

## 2. Spatial Layering, Page Proportions & Distribution Ratios

### 2.1 Z-Axis Spatial Elevation Model (5 Layers)
| Z-Layer | Role | Surface / Treatment | Proportion / Optical Rule |
|---|---|---|---|
| **Z0 — Studio Backdrop** | `GamalAmbientStudioBackground` | Deep architectural canvas + dual radial cyan/cobalt ambient studio light bloom (`6–11%` alpha) + subtle hairline coordinate grid | `100%` edge-to-edge viewport |
| **Z1 — Standard Bento Cells** | Secondary data & lists | `surface` with `1.dp` hairline border (`outlineVariant @ 65%`) | `R = 20.dp..24.dp`, inner padding `14.dp..16.dp` |
| **Z2 — Active Inspector Cards** | `EngineeringSectionCard` | Specular top rim gradient + `38.dp` squircle Duotone Icon Orb + optional progressive-disclosure collapse | `R_outer = 24.dp`, nested controls `R_inner = 12.dp` |
| **Z3 — Hero Twin / Cockpit** | `BentoHeroBanner` & Viewports | Deep Petroleum-to-Obsidian 3-stop gradient + dot-matrix CAD overlay + luminous cyan rim | `42%–48%` of initial above-the-fold visual weight |
| **Z4 — Floating Glass Chrome** | Top Vessel Bar + Floating Dock | `dockGlassBg` (`92–95%` frosted translucency) + `1.dp` `dockGlassBorder` + `8.dp..10.dp` shadow | Top HUD `~12%`, Content `~76%`, Floating Dock `~12%` |

### 2.2 Canonical Screen-Type Distribution Ratios
- **Cockpit Screens (Dashboard, Calculation Workspace, 3D Studio):**
  - **Hero Twin / Primary Gauge Anchor:** `46%` visual weight
  - **Interactive Parametric Controls & Scrubber:** `32%` visual weight
  - **Asymmetric Bento Telemetry (`28%` Vertical Sight-Glass : `72%` `2×2` KPI Grid):** `22%` visual weight
- **CAD & Parametric Editor Screens (Setup Wizard, Dimension Editor, Tilt & Sensor):**
  - **Pinned / Top Live Dual-Projection Blueprint (`62%` Side Profile : `38%` Cross-Section):** `38%` visual weight
  - **Grouped Parametric Fields & Head Silhouette Chips:** `50%` visual weight
  - **Sticky / Bottom Dual Action Bar (`Save Revision` `38%` : `Calculate` `62%`):** `12%` visual weight
- **Analytical & Export Screens (Results Audit, Strapping Curve & Table, Calibration, Report Studio):**
  - **Interactive Visual Preview (`V(h)+dV/dh` Curve / Course Tower / Live A4 Sheet):** `40%` visual weight
  - **Structured Filter / Configuration Controls:** `25%` visual weight
  - **Zebra Tabular Data / Audit Ledger (`10% #` : `22% h` : `28% V` : `22% Ullage` : `18% Fill Bar`):** `35%` visual weight

---

## 3. Comprehensive 16+ Option Evaluation Matrix Across All 14 UI/UX Domains

For every layer, component, field, icon system, and page archetype, **16 modern options** were researched and benchmarked against 5 criteria (Engineering Precision, Speed of Operation, Mobile Thumb Ergonomics, RTL/LTR Symmetry, Aesthetic Distinction):

### Domain 1 — Application Shell & Global Navigation (`16 Options`)
1. Classic full-width Material 2 BottomNavigation (`56dp` flat bar)
2. Standard Material 3 `NavigationBar` (`80dp` tall block)
3. Persistent Hamburger Modal `NavigationDrawer`
4. Top Scrollable `ScrollableTabRow` across all 18 screens
5. Backdrop Scaffold (concealed back-layer menu)
6. Bottom App Bar with cut-out center FAB
7. Dual Top + Bottom Tab Bars
8. Gesture-only edge-Pager without visible chrome
9. Expandable Corner Radial Pie Menu
10. VisionOS-style floating side ornament (phones + tablets)
11. Arc-Browser-style swipeable full-screen spaces
12. Collapsible rail on phones (`48dp` permanent strip)
13. Floating Pill Dock (`4` tabs + `More` bottom sheet)
14. Command-Palette-only minimal header shell
15. Split contextual bottom toolbar + top breadcrumb dropdown
16. **SELECTED WINNER — Adaptive Neo-Glass Expressive Shell:** Elevated **Frosted Floating Pill Dock (`GamalFloatingNavigationDock`)** on phones (`< 720dp`) with **Duotone Active Capsule + Spring Bounce**, switching automatically to a **`NavigationRail`** on tablets (`>= 720dp`), paired with a **Top Active-Vessel Fill-Ring Capsule**, **Connected `01..09` Sub-Workflow Pipeline**, and **1-Tap Universal Command Palette (`⚡`)**.  
   *Why Chosen:* Preserves 1-tap reachability to all 6 root studios AND all 9 tank sub-workflows with zero hidden menus while floating cleanly above content.

### Domain 2 — Visual Surface & Materiality Language (`16 Options`)
1. Flat Material 2 solid white/grey cards with drop shadows
2. Pure Material You dynamic wallpaper pastel tinting (`dynamicLightColorScheme`)
3. Heavy frosted blur glassmorphism (`30px` multi-pass blur everywhere)
4. Skeuomorphic brushed steel & riveted industrial plates
5. Neumorphism (soft extruded dual-shadow plastic)
6. Brutalist high-border monochrome wireframe
7. Cyberpunk neon glow on pitch black (`#000000` + `#FF00FF`)
8. Warm editorial paper/ivory Notion aesthetic (`#F8F7F4`)
9. Enterprise dense grey SAP/Oracle table grid
10. Flat Borderless iOS grouped inset lists
11. Gradient-mesh vibrant consumer fintech cards
12. Claymorphism (`32dp` inflated 3D pastel shapes)
13. Retro green-phosphor oscilloscope terminal
14. Pure wireframe CAD dark-only viewport
15. Frosted acrylic monochrome greyscale
16. **SELECTED WINNER — Tri-Mode Neo-Glass Precision Studio (`Light Titanium`, `Dark Obsidian SCADA`, `Sunlight Field High-Contrast`):** Subtle ambient studio light bloom (`Z0`) + crisp `1.dp` specular top-rim cards (`Z1/Z2`) + high-contrast ISA-101 semantic status accents (Electric Cyan liquid, Emerald verified, Amber heel/warning, Coral error).  
   *Why Chosen:* Combines Apple/Linear executive polish in indoor dark/light offices with uncompromising outdoor sunlight legibility in tank farms.

### Domain 3 — Iconography System & Custom Domain Glyphs (`16 Options`)
1. Legacy `androidx.compose.material:material-icons-core` (`Icons.Default.*` filled 2014 glyphs)
2. Full `material-icons-extended` (`35 MB` dependency, static filled shapes)
3. Material Symbols Outlined static XML drawables
4. FontAwesome 6 Solid icon font
5. Feather Icons (`287` frozen stroke icons, no domain shapes)
6. Heroicons v2 (`24px` `1.5px` stroke, limited industrial coverage)
7. RemixIcon mixed fill/line set
8. Ionicons consumer mobile icons
9. Bootstrap Icons `16×16` grid (soft when scaled to `24dp`)
10. Emoji / Unicode symbol placeholders (`⚙`, `📐`, `🛢`)
11. Custom thick `3px` cartoon vector badges
12. Isometric 3D raster PNG icons
13. Monochrome hairline `1px` architectural icons (illegible at `16dp`)
14. Uncoordinated mix of `Icons.Default` + custom `ImageVector`s
15. Lottie JSON animated icons (high CPU/APK overhead)
16. **SELECTED WINNER — Unified `Lucide-24 × Phosphor-Duotone` Interactive Vector Engine (`GamalIcons` + `GamalDuotoneIcon`):** Every single UI icon (general + **28 custom-engineered vessel, head-profile, radar-probe, clinometer, strapping, and solver icons**) is drafted on a strict `24×24` grid (`2px` safe zone, `Round` caps/joins, optical size-compensated stroke `1.65px..2.35px`) with a **True Duotone Secondary Layer (`18–22%` accent fill)**, `autoMirrorInRtl` directional intelligence, and spring selection animation — with **zero legacy `Icons.Default.*` imports**.  
   *Why Chosen:* Achieves 100% single-hand visual cohesion, true interactive state hierarchy (Regular Outline $\to$ Duotone Bold Active), zero external bloat, and exact domain fidelity for pressure-vessel heads.

### Domain 4 — Segmented Mode & Option Selectors (`16 Options`)
1. Classic radio button vertical list
2. Dropdown `ExposedDropdownMenuBox` hiding options behind 2 taps
3. Standard Material 3 `SingleChoiceSegmentedButtonRow` with checkmark clutter
4. Plain `Row` of `OutlinedButton`s
5. Scrollable `FilterChip` strip for binary/ternary modes
6. Underline `TabRow` inside cards
7. Toggle switch matrix
8. iOS flat grey sliding segmented control
9. Carousel swipe card picker
10. Bottom sheet option picker
11. Numeric cycle button (`Tap to switch mode: 1/3`)
12. Floating speed-dial mode selector
13. Split chip + modal explanation dialog
14. Dual-row grid of plain text buttons
15. Breadcrumb inline link switcher
16. **SELECTED WINNER — M3 Expressive Shape-Morphing Connected Button Group (`SegmentedOptionRow` v2):** Connected outer capsule (`20.dp`) with tight `7.dp` inner neighbor corners that **morphs the active segment into a full `20.dp` stadium pill**, expands its horizontal flex weight (`1.12f` via `spatialSnappy` spring), illuminates a specular border, and fires haptic handle-move feedback.  
   *Why Chosen:* Instant 1-tap visibility of all choices, unmistakable active state even in glaring sunlight, and tactile M3 Expressive motion.

### Domain 5 — Precision Engineering Numeric & Unit Input Field (`16 Options`)
1. Plain `OutlinedTextField` with separate unit `DropdownMenu` beside it
2. Plain `TextField` assuming fixed SI meters only
3. Wheel `NumberPicker` drum roller (slow for 5-digit precision)
4. Slider-only input (impossible to hit `2.4375 m` exactly)
5. Modal dialog prompt for every dimension edit
6. Scientific mantissa + exponent split boxes
7. Stepper-only (`-` / `+`) counter box
8. Inline unit text parser (`"2400 mm"` freeform string without unit pill)
9. Dual side-by-side inputs (Metric on left, Imperial on right)
10. Full-screen calculator screen navigation
11. Bottom-sheet custom keyboard replacing system IME globally
12. Read-only table cell with popup edit form
13. Rotary dial knob for numeric entry
14. Split integer + fraction (`ft` / `in` / `1/16"`) triple boxes
15. Voice-dictation numeric input
16. **SELECTED WINNER — Shapr3D-Inspired Parametric `QuantityWithUnitField` + Inline `⌗ CalcPad` Expression Studio:** Combines fast keyboard entry (`tnum` tabular monospace, Western + Arabic-Indic digits) + tactile `− / +` micro-steppers + integrated **`⌗` Popup Engineering CalcPad** (`2.4 + 0.35`, `(1200/2)`, `%`, live result preview) + 1-tap Unit Selector Pill + live **Canonical SI Echo Badge (`SI = ... m`)** + inline validation highlight.  
   *Why Chosen:* Supports both rapid field nudging (`±1 mm`) and exact blueprint arithmetic (`OD - 2*t`) without ever leaving the editor.

### Domain 6 — Primary Liquid-Level & Volumetric Gauges (`16 Options`)
1. Plain `LinearProgressIndicator` bar
2. Standard circular spinner `CircularProgressIndicator`
3. Static SVG tank silhouette with flat rectangle clip
4. Speedometer automotive needle dial (`270°` pointer)
5. Numeric-only big digital readout card
6. 10-segment discrete LED battery bar
7. Pie / Donut chart (`Liquid` vs `Empty`)
8. Stacked vertical bar chart
9. Thermometer bulb graphic
10. Full-bleed screen background wave (obscures text contrast)
11. Isometric static 2.5D illustration
12. Dual concentric rings without meniscus wave
13. Oscilloscope time-series sparkline
14. Bubble-cluster foam visualization
15. Textual fraction badge (`50% FULL`)
16. **SELECTED WINNER — Synchronized Dual-Instrument SCADA Twin:** (a) **30-Tick Radial `CircularTankFillGauge`** with dual-harmonic sinusoidal wave clip & specular rim for compact hero headers, paired with (b) **Interactive Borosilicate `ScadaVerticalSightGlass`** (`0..100%` laser graduations, glowing meniscus, diagonal `Dead Heel` hatching, cylindrical glass reflection, and direct vertical touch/drag level scrubbing) + (c) **3-Zone `TankVolumePartitionBar`** (`Heel` • `Usable Net` • `Ullage`).  
   *Why Chosen:* Separates geometric fill, dead bottom heel, and ullage visually at a glance while doubling as a direct-manipulation touch controller.

### Domain 7 — 2D Technical CAD Blueprint Canvas (`16 Options`)
1. Static pre-rendered PNG schematics per tank family
2. Single-view unscaled wireframe box
3. External WebView SVG renderer
4. Text-only dimension summary table
5. Side-elevation only without cross-section chord
6. Cross-section circle only without axial head geometry
7. Cluttered 4-quadrant desktop orthographic sheet (illegible on phone width)
8. Pinch-zoom infinite canvas without auto-fit framing
9. White-background print preview inside dark mode
10. Unlabeled decorative silhouette
11. Split vertical stack of two tall canvases (pushes inputs off-screen)
12. Isometric wireframe without liquidgravity plane
13. Polar radar plot
14. Schematic symbol (P&ID ISA symbol only)
15. Photo-overlay AR camera stub
16. **SELECTED WINNER — 3-Mode Auto-Framed Dual-Projection Blueprint (`Engineering2DDiagramCanvas`: `Dual 62:38` | `Side` | `Cross-Section`):** Renders two-tier millimeter CAD grid, inner/outer shell walls, true tilted rigid-body world-gravity liquid plane (`-89.5°..+89.5°`), wetted transverse chord meniscus, ultrasonic/dip-pipe sensor ray, dimension leader callouts, and direct vertical touch scrubbing.  
   *Why Chosen:* Gives mechanical engineers simultaneous axial head inspection and transverse chord geometry inside a compact `210–228dp` studio frame.

### Domain 8 — 3D Interactive Vessel Studio (`16 Options`)
1. Heavy Unity / Unreal embedded engine (`+80 MB` APK bloat)
2. Filament PBR engine with external `.glb` asset files
3. Sceneform deprecated AR view
4. WebGL Three.js inside WebView
5. Software Canvas 3D wireframe projection (no depth buffer)
6. Static pre-rendered turntable sprite sequence
7. Unlit flat-color OpenGL triangles
8. Point-cloud scatter renderer
9. Voxel slice stack
10. Forced landscape-only 3D activity
11. Hidden gesture-only camera without preset buttons
12. Split-screen 4-camera viewport
13. Pure opaque shell (hides internal liquid level!)
14. Pure wireframe shell (loses volumetric curvature perception)
15. Non-synchronized decorative 3D preview
16. **SELECTED WINNER — Zero-Dependency Blinn-Phong OpenGL ES 2.0 Translucent Vessel + Glowing Meniscus Studio (`Tank3DViewport`) with `Orbit 360°` Turntable:** Hardware-accelerated translucent outer shell + specular Blinn-Phong shaded internal liquid body + luminous meniscus ring + perspective studio floor grid + `Iso / Front / Side / Top / Orbit 360° / - 1x +` HUD + synchronized live level scrubber + automatic 2D CAD fallback (`prefer2DViewerFallback`).  
   *Why Chosen:* Zero native binary bloat, instant 60 fps startup, crystal-clear internal liquid visibility, and deterministic Robolectric test safety.

### Domain 9 — Strapping Capacity Curve & Sensitivity Visualization (`16 Options`)
1. Third-party chart library (`MPAndroidChart` legacy View wrapper)
2. Static non-interactive polyline
3. Bar histogram by `10%` bins
4. Cumulative `V(h)` curve only without derivative sensitivity
5. Separate screens for `V(h)` and `dV/dh`
6. Dual-axis cluttered tick labels on both left/right edges on narrow phones
7. Logarithmic scale plot
8. Scatter dots without area fill
9. Step-staircase plot
10. Polar fill chart
11. Table-only without graphical curve
12. Sparkline micro-chart (`40dp` tall, no inspection)
13. Pinch-pan unbounded chart (easy to lose curve off-screen)
14. Tap-only discrete tooltip bubbles that clip at screen edges
15. Horizontal `Volume-on-X` inverted axes only
16. **SELECTED WINNER — 3-Mode Interactive Laser-Crosshair Curve Studio (`EngineeringCapacityCurveCanvas`: `Dual V(h) + dV/dh` | `V(h) Capacity` | `dV/dh Sensitivity`):** Smooth gradient-filled cumulative curve `V(h)` overlaid with differential free-surface sensitivity `dV/dh` (`L/mm`), horizontal drag/tap laser crosshair, pinned non-clipping top telemetry bar (`h`, `V`, `dV/dh`, `Fill %`), and gold live operating-point beacon.  
   *Why Chosen:* Immediately reveals head curvature inflections, cylindrical linear zones (`dV/dh = const`), and spherical peak sensitivity at `h = R`.

### Domain 10 — Dashboard & Operational Home Layout (`16 Options`)
1. Plain vertical list of 18 navigation buttons
2. Empty welcome screen requiring tank selection first
3. Giant marketing carousel header + links
4. Dense spreadsheet of all saved tanks
5. 3×4 uniform icon launcher grid (old Android home screen style)
6. Activity feed timeline only
7. Folder tree explorer
8. Full-screen 3D background with floating tiny icons
9. Tabbed dashboard (`Overview | Recent | Analytics`) hiding tools
10. Pie-chart storage farm summary without active vessel controls
11. Card deck Tinder-style tank switcher
12. Minimal search-bar-only home screen
13. Split 50/50 projects vs settings list
14. Masonry Pinterest staggered cards of uneven random heights
15. Accordion FAQ-style collapsible home sections
16. **SELECTED WINNER — Asymmetric 4-Tier Executive Engineering Bento Cockpit (`DashboardScreen`):**
   - **Tier 1 (`2×2` Hero Anchor):** Active Vessel Live Gauge + Tag/Geometry + Instant `Quick Level Scrubber` + Primary `Open Cockpit` / `3D Studio` CTAs.
   - **Tier 2 (`4-Cell` Telemetry Strip):** Projects, Vessels, Snapshots, Verified Reports counters with Duotone badges.
   - **Tier 3 (`2×3` Bento Launchpad):** Weighted action tiles (`Calculate`, `New Tank Wizard`, `14 Geometries`, `Strapping Table`, `Field Calibration`, `Offline Reports`).
   - **Tier 4:** Recent Vessels quick-load cards with 1-tap workspace launch.

### Domain 11 — Geometry & Head-Profile Selection UX (`16 Options`)
1. Plain text `DropdownMenu` of 14 enum names
2. Radio button list without schematics
3. Carousel of 14 full-screen pages (tedious swiping)
4. Unfiltered flat grid mixing supported and unsupported shapes without badges
5. Hiding planned 4.x geometries completely (violates roadmap transparency)
6. Allowing unimplemented geometries to return `0.0 m³` (dangerous!)
7. Tree hierarchy (`Orientation -> CrossSection -> HeadType`) requiring 4 screens
8. Tiny `24dp` icons only without datum explanation
9. Text-heavy academic cards without CAD thumbnails
10. Modal picker inside Dimension Editor only
11. Tag cloud of standards (`ASME`, `DIN`, `API`)
12. Matrix table selector
13. Wizard-only locked flow (cannot switch geometry later)
14. Split tabs by priority (`P0 | P1 | P2`) without search
15. Image gallery of real-world tank photos (ambiguous internal datum!)
16. **SELECTED WINNER — Searchable Blueprint Catalogue + Custom Vector Head-Profile Chips:** Instant search + `All (14) | Validated (10) | Roadmap 4.x (4)` expressive filter + `72dp` CAD `GeometrySchematicThumbnail` + explicit **Zero-Datum** & **`G7–K15` / Analytical** badges + **6 Custom Lucide-Matched Head Silhouette Chips** (`Flat`, `2:1 Ellipsoidal`, `Torispherical Klöpper/ASME`, `Hemispherical`, `Spherical Cap`, `Conical`) with 1-tap `Copy Bottom → Top` / `Mirror Left → Right` symmetry action.

### Domain 12 — Multi-Step Setup vs Expert Direct Editing (`16 Options`)
1. Forced 7-page linear wizard (blocks experienced engineers)
2. Giant single-page 40-field scrolling form (overwhelming for new tanks)
3. Accordion-only wizard
4. Chat-bot conversational tank setup
5. Modal dialog wizard
6. Separate disconnected forms without live preview
7. Bottom-sheet step-by-step prompts
8. Spreadsheet parameter grid
9. JSON/text DSL template editor
10. Tab-only editor without step numbers
11. Floating next/prev arrows without overview
12. Split master-detail on narrow phone screens
13. Mandatory project creation modal before any quick calculation
14. Read-only summary requiring edit-mode toggle on every card
15. Unordered settings cards
16. **SELECTED WINNER — Dual-Path Progressive Architecture:** (a) **Guided 3-Step Setup Wizard (`Identity → Geometry → Basis & Axis`)** with live nominal capacity pill & 2D CAD preview for structured creation, seamlessly connected to (b) **Direct `01..09` Pipeline Ribbon** (`Dimensions`, `Tilt & Sensor`, `Fluid & Wall`, `Calculate`, `Diagnostics`, `Table`, `3D`, `Strapping`, `Export`) for instant non-linear expert jumping!

### Domain 13 — Tilt/Sensor, Field Strapping & Offline Report Studios (`16 Options`)
1. Numeric-only inclination text box (`θ = 2.5`) without visual horizon
2. Rotary dial without fine-trim `±0.1°` buttons
3. Plain text list of strapping courses without visual shell stack
4. Unlabeled calibration output risking confusion with legal custody certificates
5. Checkboxes-only report builder without page preview
6. Cloud-rendered PDF microservice (violates 100% offline zero-permission rule!)
7. Screenshot bitmap PDF export (blurry when zoomed!)
8. Single-sheet flat CSV export only
9. Hardcoded English-only PDF reports
10. Unverified file exports without SHA-256 audit ledger
11. Hidden thermal expansion assumptions
12. Fixed-count 3-course strapping form
13. Separate standalone app for field strapping
14. Auto-signed fake "Official Certificate" header (unsafe/non-compliant!)
15. Raw SQLite database dump share
16. **SELECTED WINNER — Visual Instrument Studios with Strict Engineering Integrity:**
    - **Screen 9:** Illuminated **`SpiritLevelClinometerGauge`** + `-45°..+45°` slider + `-1° / -0.1° / 0° / +0.1° / +1°` fine-trim strip + live tilted 2D gravity plane.
    - **Screen 15:** Prominent **Bounded Survey Worksheet Gate** + live **`CalibrationShellCourseStackCanvas`** (`C01..Cn` tower) + inline course `H / C_ext / t` editor + shell thermal factor `kT`.
    - **Screen 16:** Live **`ReportPageMiniaturePreview` (A4 Blueprint Miniature)** + visual format cards (`Vector PDF A4`, `9-Sheet XLSX`, `RFC-4180 CSV+JSON`) + immutable **SHA-256 Export Ledger**.

### Domain 14 — Micro-Interactions, Feedback, History Diff & Localization (`16 Options`)
1. Abrupt zero-animation screen swaps
2. Slow `600ms` dramatic transitions (adds latency to engineering work)
3. Infinite un-gated animations that hang Robolectric UI tests
4. Toast-only ephemeral error messages
5. Blocking `AlertDialog` popups on every validation warning
6. Activity restart on language switch (`recreate()` flash)
7. Mirrored numbers/minus-signs in RTL (`m³ 12.5-` bug)
8. Identical tight `1.2` line-height and `+0.5sp` letter-spacing forced onto Arabic script
9. Raw JSON text diff in Revision History
10. Overwriting previous calculation records on recalculate
11. Silent unit conversion without showing canonical SI value
12. Color-only status indication (inaccessible to color-blind operators)
13. Vibration spam on every slider pixel
14. Auto-hiding validation errors while typing
15. Hardcoded Western-only digit parser rejecting `١٢٫٥`
16. **SELECTED WINNER — Deterministic Expressive Physics & Native BiDi Engineering UX:**
    - **M3E Calibrated Springs** (`spatialSnappy` / `spatialGentle` / `criticalDamped`) + **`LocalEnableAmbientAnimations`** test-safe gate.
    - **Language-Adaptive Typography** (`0.sp` tracking + `1.70×` line-height + `+1sp` optical size in Arabic; crisp technical tracking in English) + instant zero-restart RTL mirroring + `LtrNumericText` (`tnum`).
    - **Visual Side-by-Side Revision Diff Studio** (`Old Value → New Value` + percentage delta bar in History Re-Run) + semantic icon-paired status chips (`OK`, `WARN`, `BLOCKED`).
