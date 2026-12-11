# Unit System Contract — GamalTankCalc V4

**Contract version:** `1.0`  
**Module:** `:core:units` (`com.gamaltankcalc.core.units`)

## 1. Core Principles

1. **Canonical SI Internal Domain:** Every physical quantity crossing the domain boundary is normalized immediately to canonical SI units (`m`, `m²`, `m³`, `kg/m³`, `kg`, `K`, `rad`).
2. **No Unlabelled Doubles Across Domain Boundaries:** Domain APIs require strongly typed value classes (`Length`, `Area`, `Volume`, `Density`, `Mass`, `Temperature`, `Angle`) paired with `EnteredQuantity<U>` preserving `(rawEnteredValue: Double, enteredUnit: U)` for auditability and historical snapshot reproduction.
3. **Presentation-Only Conversion:** Switching display units (`Metric/SI` vs `Imperial/US Customary` or per-quantity overrides) converts strictly at the presentation/report boundary and **never** mutates the stored canonical SI snapshot.
4. **Explicit Disambiguation of Similar Units:**
   - **US Liquid Gallon (`US_GALLON`, `gal (US)`)** vs **Imperial (UK) Gallon (`IMPERIAL_GALLON`, `gal (Imp)`)** vs **Petroleum Barrel (`OIL_BARREL`, `bbl = 42 gal (US)`)** — bare `"gallons"` is prohibited in V4.
   - **Density** requires an explicit physical unit (`kg/m³`, `g/cm³`, `lb/ft³`, `lb/gal (US)`) — dimensionless specific gravity `(water = 1)` is never silently assumed.
5. **Formatting Rules:**
   - Human-facing UI formats numbers using active locale conventions and user display precision (`0..6` decimals) while retaining full IEEE-754 `Double` raw values in snapshots.
   - Machine-readable exports (`CSV` default, `.gtcproj`, `XLSX` raw cell values) use `Locale.ROOT` invariant decimal formatting (`1234.5678`).

## 2. Exact Conversion Constants (NIST SP 811 / BIPM SI)

### 2.1 Length (Canonical SI: `METER`, `m`)
| Enum ID | Symbol (EN / AR) | Exact Factor to `m` | Notes |
|---|---|---:|---|
| `MILLIMETER` | `mm` / `مم` | `0.001` | Exact SI |
| `CENTIMETER` | `cm` / `سم` | `0.01` | Exact SI |
| `METER` | `m` / `م` | `1.0` | Canonical SI base unit |
| `INCH` | `in` / `بوصة` | `0.0254` | Exact international inch |
| `FOOT` | `ft` / `قدم` | `0.3048` | Exact (`12 × 0.0254 m`) |

### 2.2 Area (Canonical SI: `SQUARE_METER`, `m²`)
| Enum ID | Symbol | Exact Factor to `m²` |
|---|---|---:|
| `SQUARE_MILLIMETER` | `mm²` | `1.0e-6` |
| `SQUARE_CENTIMETER` | `cm²` | `1.0e-4` |
| `SQUARE_METER` | `m²` | `1.0` |
| `SQUARE_INCH` | `in²` | `0.00064516` (`0.0254²`) |
| `SQUARE_FOOT` | `ft²` | `0.09290304` (`0.3048²`) |

### 2.3 Volume (Canonical SI: `CUBIC_METER`, `m³`)
| Enum ID | Symbol | Exact Factor to `m³` | Exact Definition |
|---|---|---:|---|
| `CUBIC_MILLIMETER` | `mm³` | `1.0e-9` | `(10⁻³ m)³` |
| `CUBIC_CENTIMETER` | `cm³` | `1.0e-6` | `(10⁻² m)³` |
| `LITER` | `L` | `0.001` | `1 dm³` exact |
| `CUBIC_METER` | `m³` | `1.0` | Canonical SI |
| `CUBIC_INCH` | `in³` | `1.6387064e-5` | `0.0254³ m³` exact |
| `CUBIC_FOOT` | `ft³` | `0.028316846592` | `0.3048³ m³` exact |
| `US_GALLON` | `gal (US)` | `0.003785411784` | Exact `231 in³` |
| `IMPERIAL_GALLON` | `gal (Imp)` | `0.00454609` | Exact UK Weights & Measures Act definition (`4.54609 L`) |
| `OIL_BARREL` | `bbl (42 US gal)` | `0.158987294928` | Exact `42 × 0.003785411784 m³` |

### 2.4 Density (Canonical SI: `KG_PER_CUBIC_METER`, `kg/m³`)
| Enum ID | Symbol | Factor to `kg/m³` |
|---|---|---:|
| `KG_PER_CUBIC_METER` | `kg/m³` | `1.0` |
| `GRAM_PER_CUBIC_CM` | `g/cm³` | `1000.0` |
| `KG_PER_LITER` | `kg/L` | `1000.0` |
| `POUND_PER_CUBIC_FOOT` | `lb/ft³` | `16.01846337396014` (`0.45359237 / 0.3048³`) |
| `POUND_PER_US_GALLON` | `lb/gal (US)` | `119.82642731689663` (`0.45359237 / 0.003785411784`) |

### 2.5 Mass (Canonical SI: `KILOGRAM`, `kg`)
| Enum ID | Symbol | Exact Factor to `kg` |
|---|---|---:|
| `GRAM` | `g` | `0.001` |
| `KILOGRAM` | `kg` | `1.0` |
| `METRIC_TONNE` | `t` | `1000.0` |
| `POUND` | `lb` | `0.45359237` (Exact international avoirdupois pound) |
| `SHORT_TON` | `ton (US)` | `907.18474` (`2000 lb`) |

### 2.6 Temperature (Canonical SI: `KELVIN`, `K`)
- `CELSIUS`: $T_K = T_{°C} + 273.15$
- `FAHRENHEIT`: $T_K = (T_{°F} - 32) \times \frac{5}{9} + 273.15$
- `KELVIN`: $T_K = T_K$
- Physical validity check rejects $T_K \le 0$.

### 2.7 Angle / Slope (Canonical SI: `RADIAN`, `rad`)
- `DEGREE`: $\theta_{\text{rad}} = \theta_{\text{deg}} \times \frac{\pi}{180}$
- `RADIAN`: $\theta_{\text{rad}} = \theta_{\text{rad}}$
- `PERCENT_SLOPE`: $\theta_{\text{rad}} = \arctan(\text{slope}_{\%} / 100)$
