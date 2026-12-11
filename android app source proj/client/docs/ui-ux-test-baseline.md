# Baseline Build & Test Execution Evidence — `v4.0.0-ui-baseline`

**Base Commit:** `d4d73b8` (`tag: v4.0.0-ui-baseline`)  
**Execution Environment:** Debian Linux container, OpenJDK `21.0.13.1`, Gradle `8.11.1`, Android SDK `36` (`build-tools;36.0.0`), Robolectric `4.14.1` (SDK 34 shadow runtime).

## 1. Exact Baseline Test Command & Outcome

```bash
./gradlew :core:units:test :core:validation:test :core:calculation-engine:test \
  :core:reporting-model:test :data:repositories:testDebugUnitTest \
  :app:testDebugUnitTest \
  -Dorg.gradle.jvmargs="-Xmx1450m -XX:MaxMetaspaceSize=512m -Djava.io.tmpdir=/opt/gradle-cache/tmp" \
  --max-workers=1 --no-daemon
```

- **Outcome:** `BUILD SUCCESSFUL in 5m 5s` (`113 actionable tasks: 96 executed, 17 from cache`)
- **Total Tests Executed:** **`29` passed, `0` failed, `0` errors, `0` skipped**

| Suite | Module | Tests | Passed | Failed |
|---|---|---:|---:|---:|
| `PhysicalUnitsTest` | `:core:units` | 4 | 4 | 0 |
| `TankGeometryValidatorTest` | `:core:validation` | 2 | 2 | 0 |
| `TankCalculationBenchmarkAndInvariantTest` | `:core:calculation-engine` | 8 | 8 | 0 |
| `ReportingExportTest` | `:core:reporting-model` | 3 | 3 | 0 |
| `RepositoryPersistencePackageAndPdfTest` | `:data:repositories` | 4 | 4 | 0 |
| `GamalAppComposeWorkflowTest` | `:app` | 8 | 8 | 0 |

## 2. Missing Coverage Identified for V4.1 Addition

1. Concurrent / rapid input edits verifying monotonic `requestGenerationId` and `STALE` vs `READY` state separation without mutating saved snapshots.
2. Step-isolated 3-stage `TankSetupWizard` progression, validation blocking, backward draft retention, and `Expert Setup` routing.
3. Normalized Arabic geometry search matching `summary.ar` and Arabic technical synonyms/aliases.
4. Inclination domain range consistency (`[-89.5°, +89.5°]` cylindrical vs `±85°` rectangular) and 0° reset.
5. 5-destination compact navigation + overflow `Settings` access + full-library searchable Tank Picker (`> 8` tanks).
6. Arbitrary two-snapshot selection & comparison in `HistoryAndCompareScreen` without mutating historical records.
7. `Reduce Motion` disabling ambient animations and `Field Day` / `Field Night` theme switching.
8. Adaptive window classes (`Compact`, `Medium`, `Expanded`), `1.5f` / `2.0f` font scale resilience, and localized Capacity Table headers in Arabic RTL.
