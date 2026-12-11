# Units, Physical Quantities & Engineering Conventions — GamalTankCalc V4

**Module:** `:core:units` (`PhysicalUnits.kt`)

---

## 1. Canonical SI Boundary Architecture

All domain calculations operate exclusively on strongly typed SI value classes:
- `Length` (`meters: Double`, `m`)
- `Area` (`squareMeters: Double`, `m²`)
- `Volume` (`cubicMeters: Double`, `m³`)
- `Mass` (`kilograms: Double`, `kg`)
- `Density` (`kgPerM3: Double`, `kg/m³`)
- `Angle` (`radians: Double`, `rad`)
- `Temperature` (`kelvin: Double`, `K`)

Changing unit presets (`METRIC_SI` vs `IMPERIAL_US`) converts values strictly at the UI/export boundary without altering canonical SI snapshots.

---

## 2. Exact Conversion Factors (NIST SP 811)

### Length -> `m`
- `mm`: `0.001` | `cm`: `0.01` | `m`: `1.0` | `in`: `0.0254` (exact) | `ft`: `0.3048` (exact)

### Volume -> `m³` (Explicit Disambiguation)
- `m³` (`CUBIC_METER`): `1.0`
- `L` (`LITER`): `0.001`
- `cm³ / mL`: `1.0e-6`
- `US gal` (`US_GALLON`): `0.003785411784` (exact `231 in³`)
- `Imp gal` (`IMPERIAL_GALLON`): `0.00454609` (exact UK Imperial gallon — **never** conflated with US gal)
- `bbl (oil)` (`OIL_BARREL`): `0.158987294928` (exact `42 US gal`)
- `ft³` (`CUBIC_FOOT`): `0.028316846592` (`0.3048³`)
- `in³` (`CUBIC_INCH`): `1.6387064e-5` (`0.0254³`)

### Mass -> `kg` & Density -> `kg/m³`
- `g`: `0.001` | `kg`: `1.0` | `metric t`: `1000.0` | `lb`: `0.45359237` (exact) | `short ton (US)`: `907.18474`
- `kg/m³`: `1.0` | `g/cm³` & `SG (ref 1000 kg/m³)`: `1000.0` | `lb/ft³`: `16.01846337396` | `lb/US gal`: `119.8264273169`

### Temperature -> `K`
- `°C`: $K = T_C + 273.15$ | `°F`: $K = (T_F - 32)\times \frac{5}{9} + 273.15$ | `K`: $1.0$

---

## 3. Dimension Basis & Dead-Bottom Convention

- **Internal vs External Dimension Basis (`DimensionBasis`):** Users explicitly declare whether entered shell diameter/length/width/height are `INTERNAL` (default engineering basis) or `EXTERNAL` (automatically deducting $2t$ using entered wall thickness $t$).
- **Gross vs Extractable Liquid Volume:** `liquidVolume` is always the true geometric volume above the lowest internal datum ($h = 0$). When `deadBottomHeight > 0` (suction nozzle elevation / sludge heel), `deadBottomVolume` and `netExtractableVolume = max(0, liquidVolume - deadBottomVolume)` are reported alongside `liquidVolume` rather than silently altering total capacity.
