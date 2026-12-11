package com.gamaltankcalc.android.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamaltankcalc.android.AppUiState
import com.gamaltankcalc.android.GamalMainViewModel
import com.gamaltankcalc.android.GamalScreen
import com.gamaltankcalc.core.common.*
import com.gamaltankcalc.core.database.*
import com.gamaltankcalc.core.designsystem.*
import com.gamaltankcalc.core.engine.*
import com.gamaltankcalc.core.geometry.*
import com.gamaltankcalc.core.reporting.*
import com.gamaltankcalc.core.units.*
import com.gamaltankcalc.data.repositories.ExportedArtifactOutcome

// ============================================================================
// SCREEN 12: Flagship Dual-Instrument SCADA Calculation Cockpit
// ============================================================================
@Composable
fun CalculationWorkspaceScreen(
    vm: GamalMainViewModel,
    state: AppUiState,
    prefs: UserPreferences
) {
    val snap = state.latestSnapshot
    val lang = LocalAppLanguage.current
    val dec = prefs.decimalPrecision
    val sem = LocalGamalSemanticColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp).testTag("calc_lazy_column"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Bento SCADA Active Vessel Header + Live Dual-Wave Gauge + Sensitivity Rate (dV/dh = A_free)
        item {
            val heroFill = (snap?.fillFraction ?: 0.0).toFloat().coerceIn(0f, 1f)
            BentoHeroBanner {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularTankFillGauge(
                        fillFraction = heroFill,
                        sizeDp = 66.dp,
                        strokeWidthDp = 6.5.dp,
                        onHeroDarkBg = true
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "${state.workingTank.name} (${state.workingTank.tagNumber})",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        Text(
                            GeometryCatalogue.byFamily(state.workingTank.geometry.familyId).title.get(lang),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.80f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        snap?.freeSurfaceAreaM2?.let { aFreeM2 ->
                            // Exact Leibniz identity: dV/dh = A_free(h) [m³/m == L/mm]
                            val zoneLabel = when {
                                heroFill >= 0.90f -> tr("HIGH LEVEL ≥90%", "منسوب مرتفع ≥90%")
                                heroFill <= 0.08f && heroFill > 0f -> tr("LOW HEEL ZONE", "منطقة القاع المنخفض")
                                else -> tr("NOMINAL BAND", "نطاق التشغيل الآمن")
                            }
                            val zoneColor = when {
                                heroFill >= 0.90f -> Color(0xFFFBBF24)
                                heroFill <= 0.08f && heroFill > 0f -> Color(0xFF38BDF8)
                                else -> Color(0xFF34D399)
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = zoneColor.copy(alpha = 0.20f),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, zoneColor.copy(alpha = 0.55f))
                                ) {
                                    Text(
                                        zoneLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = zoneColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                LtrNumericText(
                                    text = "dV/dh = ${NumberFormatters.formatInvariant(aFreeM2, 2)} L/mm",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color(0xFF7DD3FC)
                                )
                            }
                        }
                    }
                    snap?.let { CalculationStatusChip(it.status) }
                }
            }
        }

        // 2. Segmented Solver Mode & Synchronized Precision Input Cockpit
        item {
            EngineeringSectionCard(
                title = tr("Solver Mode & Precision Gauging Input", "نمط الحل العددي ومدخل القياس الدقيق"),
                icon = GamalIcons.Calculate,
                badgeText = "G7–K15"
            ) {
                SegmentedOptionRow(
                    options = CalculationMode.entries,
                    selected = state.calcMode,
                    labelProvider = { m ->
                        when (m) {
                            CalculationMode.VOLUME_FROM_LEVEL -> tr("Volume(h)", "الحجم من المنسوب")
                            CalculationMode.LEVEL_FROM_VOLUME -> tr("Level(V)", "المنسوب من الحجم")
                            CalculationMode.FULL_CAPACITY_ONLY -> tr("100% Full", "امتلاء كامل")
                        }
                    },
                    onSelect = { vm.updateCalculationInputs(mode = it) },
                    iconProvider = { m ->
                        when (m) {
                            CalculationMode.VOLUME_FROM_LEVEL -> GamalIcons.FluidDrop
                            CalculationMode.LEVEL_FROM_VOLUME -> GamalIcons.RulerDimension
                            CalculationMode.FULL_CAPACITY_ONLY -> GamalIcons.StorageTank
                        }
                    }
                )

                if (state.calcMode == CalculationMode.VOLUME_FROM_LEVEL) {
                    val maxSpanMeters = snap?.maxVerticalSpanMeters ?: 1.0
                    val maxSpanDisp = snap?.maxVerticalSpanMeters?.let {
                        NumberFormatters.formatInvariant(Length(it).inUnit(state.enteredLevelUnit), dec)
                    } ?: "—"

                    val parsedLvl = NumberFormatters.parseFlexibleDouble(state.enteredLevelText)
                    val canonicalLvlHint = if (parsedLvl != null && state.enteredLevelUnit != LengthUnit.METER) {
                        "SI = ${NumberFormatters.formatInvariant(EnteredLength(parsedLvl, state.enteredLevelUnit).toCanonical().meters, 4)} m"
                    } else null

                    QuantityWithUnitField(
                        label = if (state.levelIsSensorReading && state.workingTank.sensor.enabled)
                            tr("Sensor Probe Reading (s)", "قراءة مسبار الحساس (s)")
                        else
                            tr("Liquid Level from Bottom Datum (h)", "منسوب السائل من القاع المرجعي (h)"),
                        rawText = state.enteredLevelText,
                        onRawTextChange = { vm.updateCalculationInputs(levelText = it) },
                        selectedUnit = state.enteredLevelUnit,
                        availableUnits = LengthUnit.entries,
                        unitSymbolProvider = { it.symbolEn },
                        onUnitSelected = { newU -> vm.updateCalculationInputs(levelUnit = newU) },
                        supportingHint = tr(
                            "Span: 0 .. $maxSpanDisp ${state.enteredLevelUnit.symbolEn}",
                            "النطاق: 0 .. $maxSpanDisp ${state.enteredLevelUnit.symbolAr}"
                        ),
                        canonicalHint = canonicalLvlHint,
                        onStepDirection = { dir ->
                            val curM = snap?.evaluatedGeometricLevelMeters ?: 0.0
                            val nextM = (curM + dir * 0.01).coerceIn(0.0, maxSpanMeters)
                            val inUnit = Length(nextM).inUnit(state.enteredLevelUnit)
                            vm.updateCalculationInputs(levelText = NumberFormatters.formatInvariant(inUnit, 4))
                        }
                    )

                    // Bidirectional Live Level Scrubber + Fine Millimeter Trim + Quick Fill Presets
                    if (snap?.status?.isUsableResult == true && maxSpanMeters > 1e-6) {
                        val curMeters = snap.evaluatedGeometricLevelMeters ?: 0.0
                        Slider(
                            value = (curMeters / maxSpanMeters).toFloat().coerceIn(0f, 1f),
                            onValueChange = { frac ->
                                val hInUnit = Length(maxSpanMeters * frac.toDouble()).inUnit(state.enteredLevelUnit)
                                vm.updateCalculationInputs(levelText = NumberFormatters.formatInvariant(hInUnit, 4))
                            }
                        )

                        // Precision Millimeter Fine-Trim Strip (-10mm, -1mm, +1mm, +10mm)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(-0.010 to "-10 mm", -0.001 to "-1 mm", +0.001 to "+1 mm", +0.010 to "+10 mm").forEach { (dm, lbl) ->
                                OutlinedButton(
                                    onClick = {
                                        val nextM = (curMeters + dm).coerceIn(0.0, maxSpanMeters)
                                        val inUnit = Length(nextM).inUnit(state.enteredLevelUnit)
                                        vm.updateCalculationInputs(levelText = NumberFormatters.formatInvariant(inUnit, 4))
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 36.dp)
                                ) {
                                    LtrNumericText(lbl, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(0, 10, 25, 50, 75, 90, 100).forEach { pct ->
                                AssistChip(
                                    onClick = {
                                        val hInUnit = Length(maxSpanMeters * (pct / 100.0)).inUnit(state.enteredLevelUnit)
                                        vm.updateCalculationInputs(levelText = NumberFormatters.formatInvariant(hInUnit, 4))
                                    },
                                    label = { Text("$pct% h") }
                                )
                            }
                        }
                    }

                    if (state.workingTank.sensor.enabled) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Checkbox(
                                checked = state.levelIsSensorReading,
                                onCheckedChange = { vm.updateCalculationInputs(isSensor = it) }
                            )
                            Text(tr("Interpret input as Sensor Axis Reading", "تفسير المدخل كقراءة على محور الحساس"), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                } else if (state.calcMode == CalculationMode.LEVEL_FROM_VOLUME) {
                    val maxCapM3 = snap?.totalCapacityM3 ?: 1.0
                    val maxCapDisp = snap?.totalCapacityM3?.let {
                        NumberFormatters.formatInvariant(Volume(it).inUnit(state.enteredTargetVolumeUnit), dec)
                    } ?: "—"

                    QuantityWithUnitField(
                        label = tr("Target Liquid Volume (V)", "حجم السائل المستهدف (V)"),
                        rawText = state.enteredTargetVolumeText,
                        onRawTextChange = { vm.updateCalculationInputs(targetVolText = it) },
                        selectedUnit = state.enteredTargetVolumeUnit,
                        availableUnits = VolumeUnit.entries,
                        unitSymbolProvider = { it.symbolEn },
                        onUnitSelected = { newU -> vm.updateCalculationInputs(targetVolUnit = newU) },
                        supportingHint = tr(
                            "Brent–Dekker inverse solver span: 0 .. $maxCapDisp ${state.enteredTargetVolumeUnit.symbolEn}",
                            "نطاق الحل العكسي للسعة: 0 .. $maxCapDisp ${state.enteredTargetVolumeUnit.symbolAr}"
                        )
                    )
                    if (snap?.totalCapacityM3 != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(10, 25, 50, 75, 90, 100).forEach { pct ->
                                AssistChip(
                                    onClick = {
                                        val vInUnit = Volume(maxCapM3 * (pct / 100.0)).inUnit(state.enteredTargetVolumeUnit)
                                        vm.updateCalculationInputs(targetVolText = NumberFormatters.formatInvariant(vInUnit, 2))
                                    },
                                    label = { Text("$pct% V") }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Output Volume Unit Pill Switcher
        item {
            SegmentedOptionRow(
                options = listOf(
                    VolumeUnit.LITER,
                    VolumeUnit.CUBIC_METER,
                    VolumeUnit.US_GALLON,
                    VolumeUnit.IMPERIAL_GALLON,
                    VolumeUnit.OIL_BARREL
                ),
                selected = state.displayVolumeUnit,
                labelProvider = { it.symbolEn },
                onSelect = { vm.setDisplayUnits(volumeUnit = it) }
            )
        }

        // 4. Interactive Borosilicate Sight-Glass + 4 Bento KPI Tiles + Partition Bar
        if (snap != null) {
            if (!snap.status.isUsableResult) {
                item {
                    Surface(
                        color = sem.dangerBg,
                        contentColor = sem.dangerFg,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, sem.dangerFg.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(GamalIcons.WarningTriangle, contentDescription = null)
                                Text(
                                    tr("Calculation Blocked: ${snap.status.labelEn}", "تم إيقاف الحساب: ${snap.status.labelAr}"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            snap.issues.forEach { issue ->
                                Text("• ${issue.message.get(lang)}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            } else {
                val uVol = state.displayVolumeUnit
                val uLen = state.displayLengthUnit
                val uMass = state.displayMassUnit
                fun fv(m3: Double?) = m3?.let { NumberFormatters.formatInvariant(Volume(it).inUnit(uVol), dec) } ?: "—"
                fun fl(m: Double?) = m?.let { NumberFormatters.formatInvariant(Length(it).inUnit(uLen), dec) } ?: "—"
                fun fm(kg: Double?) = kg?.let { NumberFormatters.formatInvariant(Mass(it).inUnit(uMass), dec) } ?: "—"

                val fillFrac = (snap.fillFraction ?: 0.0).toFloat().coerceIn(0f, 1f)
                val deadFrac = if ((snap.totalCapacityM3 ?: 0.0) > 1e-9) {
                    ((snap.deadVolumeM3 ?: 0.0) / snap.totalCapacityM3!!).toFloat().coerceIn(0f, 0.95f)
                } else 0f
                val maxSpanMeters = snap.maxVerticalSpanMeters ?: 1.0

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        ScadaVerticalSightGlass(
                            fillFraction = fillFrac,
                            deadFraction = deadFrac,
                            onInteractiveLevelFractionChanged = { frac ->
                                val hInUnit = Length(maxSpanMeters * frac.toDouble()).inUnit(state.enteredLevelUnit)
                                vm.updateCalculationInputs(
                                    mode = CalculationMode.VOLUME_FROM_LEVEL,
                                    levelText = NumberFormatters.formatInvariant(hInUnit, 4)
                                )
                            }
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                EngineeringMetricTile(
                                    label = tr("Liquid Volume", "حجم السائل الحالي"),
                                    valueText = fv(snap.partialGeometricVolumeM3),
                                    unitSymbol = uVol.symbolEn,
                                    subtitle = "h = ${fl(snap.evaluatedGeometricLevelMeters)} ${uLen.symbolEn}",
                                    icon = GamalIcons.FluidDrop,
                                    highlight = true,
                                    progressFraction = fillFrac,
                                    modifier = Modifier.weight(1f).testTag("metric_current_volume")
                                )
                                EngineeringMetricTile(
                                    label = tr("Total Capacity", "السعة الكلية"),
                                    valueText = fv(snap.totalCapacityM3),
                                    unitSymbol = uVol.symbolEn,
                                    subtitle = "H = ${fl(snap.maxVerticalSpanMeters)} ${uLen.symbolEn}",
                                    icon = GamalIcons.StorageTank,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                EngineeringMetricTile(
                                    label = tr("Usable Net", "القابل للسحب"),
                                    valueText = fv(snap.usablePartialVolumeM3),
                                    unitSymbol = uVol.symbolEn,
                                    subtitle = tr("Dead: ${fv(snap.deadVolumeM3)}", "الميت: ${fv(snap.deadVolumeM3)}"),
                                    modifier = Modifier.weight(1f)
                                )
                                EngineeringMetricTile(
                                    label = tr("Ullage Space", "الفراغ (Ullage)"),
                                    valueText = fv(snap.ullageVolumeM3),
                                    unitSymbol = uVol.symbolEn,
                                    subtitle = snap.currentLiquidMassKg?.let { "${fm(it)} ${uMass.symbolEn}" },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Illuminated 3-Zone Tank Volume Partition Bar
                item {
                    EngineeringSectionCard(
                        title = tr("Volumetric Partition Breakdown", "توزيع الحجم (الصافي • القاع الميت • الفراغ)"),
                        icon = GamalIcons.GaugeDial,
                        accentColor = sem.accentCyan,
                        collapsible = true
                    ) {
                        TankVolumePartitionBar(
                            grossFillFraction = fillFrac,
                            deadBottomFraction = deadFrac,
                            netVolumeText = "${fv(snap.usablePartialVolumeM3)} ${uVol.symbolEn}",
                            heelVolumeText = "${fv(snap.deadVolumeM3)} ${uVol.symbolEn}",
                            ullageVolumeText = "${fv(snap.ullageVolumeM3)} ${uVol.symbolEn}"
                        )
                    }
                }

                // Simultaneous 6-Unit Conversion Matrix
                snap.partialGeometricVolumeM3?.let { curM3 ->
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                listOf(
                                    VolumeUnit.CUBIC_METER,
                                    VolumeUnit.LITER,
                                    VolumeUnit.US_GALLON,
                                    VolumeUnit.IMPERIAL_GALLON,
                                    VolumeUnit.OIL_BARREL,
                                    VolumeUnit.CUBIC_FOOT
                                ).forEach { u ->
                                    Surface(
                                        onClick = { vm.setDisplayUnits(volumeUnit = u) },
                                        color = if (u == state.displayVolumeUnit) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(9.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                    ) {
                                        LtrNumericText(
                                            text = "${NumberFormatters.formatInvariant(Volume(curM3).inUnit(u), 2)} ${u.symbolEn}",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (u == state.displayVolumeUnit) MaterialTheme.colorScheme.onPrimaryContainer
                                            else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Primary Engineering Actions
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { vm.recalculateCurrentWorkingTank(saveImmutableRecord = true) },
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 50.dp)
                ) {
                    Icon(GamalIcons.CheckVerified, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Record Snapshot", "حفظ لقطة موثقة"), fontWeight = FontWeight.Bold)
                }
                FilledTonalButton(
                    onClick = { vm.navigateTo(GamalScreen.RESULTS_OVERVIEW) },
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 50.dp)
                ) {
                    Icon(GamalIcons.GaugeDial, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Full Diagnostics", "كامل التفاصيل"), fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { vm.navigateTo(GamalScreen.CAPACITY_TABLE_GRAPH) },
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(GamalIcons.TableChart, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Table & Curve", "الجدول والمنحنى"))
                }
                OutlinedButton(
                    onClick = { vm.navigateTo(GamalScreen.REPORT_BUILDER) },
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(GamalIcons.ReportDoc, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Export Report", "تصدير تقرير"))
                }
            }
        }
    }
}

// ============================================================================
// SCREEN 13: Categorized Engineering Diagnostics, Mass Budget & Solver Audit
// ============================================================================
@Composable
fun ResultsOverviewScreen(
    vm: GamalMainViewModel,
    state: AppUiState,
    prefs: UserPreferences,
    onCopyPlainText: (String, String) -> Unit
) {
    val snap = state.latestSnapshot ?: return
    val lang = LocalAppLanguage.current
    val sem = LocalGamalSemanticColors.current
    val dec = prefs.decimalPrecision
    val uVol = state.displayVolumeUnit
    val uLen = state.displayLengthUnit
    val uArea = state.displayAreaUnit
    val uMass = state.displayMassUnit

    fun fv(v: Double?) = v?.let { "${NumberFormatters.formatInvariant(Volume(it).inUnit(uVol), dec)} ${uVol.symbolEn}" } ?: "N/A"
    fun fl(v: Double?) = v?.let { "${NumberFormatters.formatInvariant(Length(it).inUnit(uLen), dec)} ${uLen.symbolEn}" } ?: "N/A"
    fun fa(v: Double?) = v?.let { "${NumberFormatters.formatInvariant(Area(it).inUnit(uArea), dec)} ${uArea.symbolEn}" } ?: "N/A"
    fun fm(v: Double?) = v?.let { "${NumberFormatters.formatInvariant(Mass(it).inUnit(uMass), dec)} ${uMass.symbolEn}" } ?: "N/A"

    val volumetricRows = listOf(
        tr("Total Geometric Capacity", "السعة الهندسية الكلية") to fv(snap.totalCapacityM3),
        tr("Current Liquid Volume", "حجم السائل الحالي") to fv(snap.partialGeometricVolumeM3),
        tr("Residual / Dead Volume", "الحجم الميت المتبقي") to fv(snap.deadVolumeM3),
        tr("Usable Net Volume", "الحجم الصافي القابل للسحب") to fv(snap.usablePartialVolumeM3),
        tr("Ullage (Empty) Space", "الحجم الفارغ (Ullage)") to fv(snap.ullageVolumeM3),
        tr("Fill Percentage", "نسبة الامتلاء") to "${NumberFormatters.formatInvariant((snap.fillFraction ?: 0.0) * 100.0, 3)} %"
    )
    val surfaceAndMassRows = listOf(
        tr("Wetted Surface Area", "المساحة المبللة بالسائل") to fa(snap.wettedSurfaceAreaM2),
        tr("Free-Surface Area", "مساحة السطح الحر") to fa(snap.freeSurfaceAreaM2),
        tr("Total Internal Area", "المساحة الداخلية الكلية") to fa(snap.totalInternalSurfaceAreaM2),
        tr("Outer-Minus-Inner Shell Volume", "حجم معدن الجدار الفعلي") to fv(snap.wallMaterialVolumeM3),
        tr("Estimated Empty Shell Mass", "كتلة الخزان الفارغ") to fm(snap.emptyTankMassKg),
        tr("Current Liquid Mass", "كتلة السائل الحالية") to fm(snap.currentLiquidMassKg),
        tr("Gross Full Mass (Shell + Fluid)", "الكتلة الإجمالية عند الامتلاء") to fm(snap.grossFullMassKg)
    )
    val datumAndSolverRows = listOf(
        tr("Max Vertical Span", "أقصى ارتفاع رأسي") to fl(snap.maxVerticalSpanMeters),
        tr("Evaluated Geometric Level", "منسوب السائل الهندسي") to fl(snap.evaluatedGeometricLevelMeters),
        tr("Evaluated Sensor Reading", "قراءة الحساس المقابلة") to fl(snap.evaluatedSensorReadingMeters),
        tr("Solver Method", "طريقة الحل العددي") to (if (lang == AppLanguage.ARABIC) snap.solverMethod.labelAr else snap.solverMethod.labelEn),
        tr("Relative Tolerance", "التفاوت النسبي") to snap.relativeToleranceUsed.toString(),
        tr("Estimated Numerical Error (m³)", "الخطأ العددي المقدر (m³)") to snap.estimatedVolumeErrorM3.toString(),
        tr("Independent Cross-Check Δ (m³)", "فرق التحقق المستقل (m³)") to (snap.independentCrossCheckDeltaM3?.toString() ?: "Exact Analytical"),
        tr("Engine Version", "إصدار المحرك") to "${snap.engineVersion} (${snap.engineBuildId})"
    )

    val allRows = volumetricRows + surfaceAndMassRows + datumAndSolverRows

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        val plain = allRows.joinToString("\n") { "${it.first}: ${it.second}" }
                        onCopyPlainText("Copied Engineering Summary", plain)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(GamalIcons.CopyClipboard, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Copy Summary", "نسخ الملخص"), fontWeight = FontWeight.Bold)
                }
                FilledTonalButton(
                    onClick = { vm.navigateTo(GamalScreen.REPORT_BUILDER) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(GamalIcons.ReportDoc, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Build PDF / XLSX", "إنشاء تقرير"), fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            val fillFrac = (snap.fillFraction ?: 0.0).toFloat().coerceIn(0f, 1f)
            val deadFrac = if ((snap.totalCapacityM3 ?: 0.0) > 1e-9) {
                ((snap.deadVolumeM3 ?: 0.0) / snap.totalCapacityM3!!).toFloat().coerceIn(0f, 0.95f)
            } else 0f

            EngineeringSectionCard(
                title = tr("1. Volumetric & Fill Balance", "١. الميزان الحجمي ونسب الامتلاء"),
                icon = GamalIcons.FluidDrop,
                accentColor = sem.accentCyan,
                trailingHeader = { CalculationStatusChip(snap.status) }
            ) {
                TankVolumePartitionBar(
                    grossFillFraction = fillFrac,
                    deadBottomFraction = deadFrac,
                    netVolumeText = fv(snap.usablePartialVolumeM3),
                    heelVolumeText = fv(snap.deadVolumeM3),
                    ullageVolumeText = fv(snap.ullageVolumeM3)
                )
                Spacer(Modifier.height(4.dp))
                DiagnosticKeyValueTable(volumetricRows)
            }
        }

        item {
            EngineeringSectionCard(
                title = tr("2. Surface Areas & Shell Metal Mass", "٢. المساحات السطحية وكتل الجدار والسائل"),
                icon = GamalIcons.StorageTank,
                accentColor = sem.accentEmerald
            ) {
                DiagnosticKeyValueTable(surfaceAndMassRows)
            }
        }

        item {
            EngineeringSectionCard(
                title = tr("3. Datum, Sensor & Quadrature Audit", "٣. المرجع والحساس وتدقيق المحرك العددي"),
                icon = GamalIcons.Calculate,
                accentColor = sem.accentViolet
            ) {
                DiagnosticKeyValueTable(datumAndSolverRows)
            }
        }

        if (snap.issues.isNotEmpty() || snap.assumptions.isNotEmpty()) {
            item {
                EngineeringSectionCard(
                    title = tr("4. Warnings & Rigid-Body Assumptions", "٤. التنبيهات والافتراضات الهندسية"),
                    icon = GamalIcons.WarningTriangle,
                    accentColor = MaterialTheme.colorScheme.tertiary
                ) {
                    snap.issues.forEach { issue ->
                        Text("• [${issue.severity.name}] ${issue.message.get(lang)}", style = MaterialTheme.typography.bodySmall)
                    }
                    snap.assumptions.forEach { asm ->
                        Text("• ${asm.get(lang)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticKeyValueTable(rows: List<Pair<String, String>>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEachIndexed { i, (k, v) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = k,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.52f)
                )
                LtrNumericText(
                    text = v,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(0.48f)
                )
            }
            if (i < rows.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            }
        }
    }
}

// ============================================================================
// SCREEN 14: Strapping Capacity Table (Zebra Rows + Gradient Bars) & Curve
// ============================================================================
@Composable
fun CapacityTableAndGraphScreen(
    vm: GamalMainViewModel,
    state: AppUiState,
    prefs: UserPreferences,
    onShareExportedArtifact: (ExportedArtifactOutcome) -> Unit
) {
    val snap = state.latestSnapshot ?: return
    val uLen = state.displayLengthUnit
    val uVol = state.displayVolumeUnit
    val dec = prefs.decimalPrecision
    var levelSearch by remember { mutableStateOf("") }

    val curvePoints = remember(snap.capacityTable, uLen, uVol) {
        snap.capacityTable.map {
            Length(it.geometricLevelMeters).inUnit(uLen) to Volume(it.geometricVolumeM3).inUnit(uVol)
        }
    }
    val filteredRows = remember(snap.capacityTable, levelSearch, uLen) {
        if (levelSearch.isBlank()) snap.capacityTable
        else snap.capacityTable.filter {
            NumberFormatters.formatInvariant(Length(it.geometricLevelMeters).inUnit(uLen), dec).contains(levelSearch.trim())
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            EngineeringSectionCard(
                title = tr("Interactive Capacity Curve", "منحنى السعة التفاعلي"),
                subtitle = tr("Tap or drag horizontally across the graph to inspect exact strapping points", "اضغط أو اسحب أفقياً على المنحنى لفحص القيم الدقيقة"),
                icon = GamalIcons.TableChart,
                badgeText = "${snap.capacityTable.size} pts"
            ) {
                EngineeringCapacityCurveCanvas(
                    pointsLevelAndVol = curvePoints,
                    currentLevel = snap.evaluatedGeometricLevelMeters?.let { Length(it).inUnit(uLen) },
                    currentVolume = snap.partialGeometricVolumeM3?.let { Volume(it).inUnit(uVol) },
                    levelUnitSymbol = uLen.symbolEn,
                    volumeUnitSymbol = uVol.symbolEn
                )
            }
        }

        item {
            EngineeringSectionCard(
                title = tr("Strapping Increment & Quick Export", "خطوة تدرج الجدول والتصدير الفوري"),
                icon = GamalIcons.RulerDimension
            ) {
                QuantityWithUnitField(
                    label = tr("Height Increment (Δh)", "خطوة التدرج الرأسي (Δh)"),
                    rawText = state.tableStepText,
                    onRawTextChange = { vm.updateCalculationInputs(stepText = it) },
                    selectedUnit = state.tableStepUnit,
                    availableUnits = LengthUnit.entries,
                    unitSymbolProvider = { it.symbolEn },
                    onUnitSelected = { vm.updateCalculationInputs(stepUnit = it) }
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("0.02", "0.05", "0.10", "0.25", "0.50").forEach { stepPreset ->
                        AssistChip(
                            onClick = { vm.updateCalculationInputs(stepText = stepPreset) },
                            label = { Text("Δh = $stepPreset ${state.tableStepUnit.symbolEn}") }
                        )
                    }
                }
                OutlinedTextField(
                    value = levelSearch,
                    onValueChange = { levelSearch = it },
                    leadingIcon = { Icon(GamalIcons.SearchLens, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (levelSearch.isNotEmpty()) {
                            IconButton(onClick = { levelSearch = "" }) {
                                Icon(GamalIcons.CloseCross, contentDescription = null, modifier = Modifier.size(15.dp))
                            }
                        }
                    },
                    label = { Text(tr("Filter rows by level (${uLen.symbolEn})", "تصفية الصفوف بالمنسوب (${uLen.symbolEn})")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            vm.updateReportBuilderState(format = ReportFormat.CSV)
                            vm.exportCurrentReport(onShareExportedArtifact)
                        },
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 46.dp)
                    ) { Text("CSV", fontWeight = FontWeight.Bold) }
                    FilledTonalButton(
                        onClick = {
                            vm.updateReportBuilderState(format = ReportFormat.XLSX)
                            vm.exportCurrentReport(onShareExportedArtifact)
                        },
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 46.dp)
                    ) { Text("XLSX", fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = {
                            vm.updateReportBuilderState(format = ReportFormat.PDF)
                            vm.exportCurrentReport(onShareExportedArtifact)
                        },
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 46.dp)
                    ) { Text("PDF", fontWeight = FontWeight.Bold) }
                }
            }
        }

        // Table Header
        item {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 11.dp).fillMaxWidth()) {
                    Text("#", Modifier.weight(0.10f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                    Text("h (${uLen.symbolEn})", Modifier.weight(0.22f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                    Text("Vol (${uVol.symbolEn})", Modifier.weight(0.28f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                    Text("Ullage", Modifier.weight(0.22f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                    Text("Fill", Modifier.weight(0.18f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        itemsIndexed(filteredRows, key = { _, row -> row.index }) { idx, row ->
            val isNearActive = snap.evaluatedGeometricLevelMeters?.let {
                kotlin.math.abs(it - row.geometricLevelMeters) < 1e-3
            } == true
            val zebraBg = when {
                isNearActive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                idx % 2 == 0 -> MaterialTheme.colorScheme.surface
                else -> MaterialTheme.colorScheme.surfaceContainerLow
            }
            Surface(
                onClick = {
                    val hInEntered = Length(row.geometricLevelMeters).inUnit(state.enteredLevelUnit)
                    vm.updateCalculationInputs(
                        mode = CalculationMode.VOLUME_FROM_LEVEL,
                        levelText = NumberFormatters.formatInvariant(hInEntered, 4)
                    )
                },
                color = zebraBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.5.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LtrNumericText(row.index.toString(), MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.10f))
                    LtrNumericText(NumberFormatters.formatInvariant(Length(row.geometricLevelMeters).inUnit(uLen), dec), MaterialTheme.typography.labelMedium, modifier = Modifier.weight(0.22f))
                    LtrNumericText(
                        NumberFormatters.formatInvariant(Volume(row.geometricVolumeM3).inUnit(uVol), dec),
                        MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(0.28f)
                    )
                    LtrNumericText(NumberFormatters.formatInvariant(Volume(row.ullageVolumeM3).inUnit(uVol), dec), MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.22f))
                    Column(Modifier.weight(0.18f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        LtrNumericText("${NumberFormatters.formatInvariant(row.fillPercent, 1)}%", MaterialTheme.typography.labelSmall)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((row.fillPercent / 100.0).toFloat().coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                                        )
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// SCREEN 15: Bounded Field Calibration Support (Visual Course Strapping Studio)
// ============================================================================
@Composable
fun CalibrationJobScreen(vm: GamalMainViewModel, state: AppUiState) {
    val draft = state.calibrationJobDraft
    val res = state.latestCalibrationResult
    val lang = LocalAppLanguage.current
    val sem = LocalGamalSemanticColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = sem.warningBg,
                contentColor = sem.warningFg,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, sem.warningFg.copy(alpha = 0.32f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(GamalIcons.WarningTriangle, contentDescription = null)
                    Text(
                        tr(
                            "BOUNDED ENGINEERING SURVEY WORKSHEET — NOT AN OFFICIAL CALIBRATION CERTIFICATE. Logs multi-course external circumference strapping and linear shell thermal expansion. Excludes hydrostatic head dilation and custody-transfer approval.",
                            "مسودة مسح هندسي ميداني محددة النطاق — ليست شهادة معايرة رسمية أو قانونية. توثق قياسات المحيط الخارجي للدورات ومعامل التمدد الحراري الخطي فقط."
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        item {
            EngineeringSectionCard(
                title = tr("Survey Method, Operator & Thermal Factor", "طريقة المسح وبيانات الراصد والحرارة"),
                icon = GamalIcons.CalibrationTape
            ) {
                CalibrationMethodId.entries.forEach { method ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = draft.methodId == method,
                            onClick = { vm.updateCalibrationDraft(draft.copy(methodId = method)) },
                            label = { Text(tr(method.titleEn, method.titleAr), maxLines = 1) },
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        MaturityBadgeChip(method.maturity)
                    }
                }

                OutlinedTextField(
                    value = draft.operatorName,
                    onValueChange = { vm.updateCalibrationDraft(draft.copy(operatorName = it)) },
                    label = { Text(tr("Field Operator Name", "اسم المهندس / الراصد الميداني")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.organizationName,
                    onValueChange = { vm.updateCalibrationDraft(draft.copy(organizationName = it)) },
                    label = { Text(tr("Facility / Organization", "الجهة / المنشأة")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = draft.enableShellThermalCorrection,
                        onCheckedChange = { vm.updateCalibrationDraft(draft.copy(enableShellThermalCorrection = it)) }
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        tr("Apply Linear Shell Thermal Expansion kT", "تطبيق معامل التمدد الحراري الخطي للجدار kT"),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                if (draft.enableShellThermalCorrection) {
                    var ambText by remember(draft.ambientTemperature) {
                        mutableStateOf(NumberFormatters.formatInvariant(draft.ambientTemperature.value, 1))
                    }
                    var refText by remember(draft.referenceShellTemperature) {
                        mutableStateOf(NumberFormatters.formatInvariant(draft.referenceShellTemperature.value, 1))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = ambText,
                            onValueChange = { raw ->
                                ambText = raw
                                NumberFormatters.parseFlexibleDouble(raw)?.let { t ->
                                    vm.updateCalibrationDraft(draft.copy(ambientTemperature = EnteredTemperature(t, TemperatureUnit.CELSIUS)))
                                }
                            },
                            label = { Text(tr("Measured T (°C)", "حرارة القياس (°C)")) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = refText,
                            onValueChange = { raw ->
                                refText = raw
                                NumberFormatters.parseFlexibleDouble(raw)?.let { t ->
                                    vm.updateCalibrationDraft(draft.copy(referenceShellTemperature = EnteredTemperature(t, TemperatureUnit.CELSIUS)))
                                }
                            },
                            label = { Text(tr("Reference T (°C)", "حرارة المرجع (°C)")) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Inline Editable Strapping Courses
        item {
            EngineeringSectionCard(
                title = tr("Strapping Shell Courses (${draft.courses.size})", "حلقات القياس المحيطي (${draft.courses.size})"),
                subtitle = tr("Edit height H (m), external circumference C_ext (m), and plate thickness t (mm)", "عدّل الارتفاع H والمحيط الخارجي C_ext وسماكة الصاج t لكل حلقة"),
                icon = GamalIcons.RulerDimension,
                trailingHeader = {
                    FilledTonalButton(
                        onClick = {
                            val nextNum = draft.courses.size + 1
                            val last = draft.courses.lastOrNull()
                            val nextCourse = StrappingCourseObservation(
                                courseNumber = nextNum,
                                courseHeight = last?.courseHeight ?: EnteredLength(1.8, LengthUnit.METER),
                                measuredExternalCircumference = last?.measuredExternalCircumference ?: EnteredLength(10.05, LengthUnit.METER),
                                plateThickness = last?.plateThickness ?: EnteredLength(8.0, LengthUnit.MILLIMETER)
                            )
                            vm.updateCalibrationDraft(draft.copy(courses = draft.courses + nextCourse))
                        }
                    ) {
                        Text(tr("+ Course", "+ حلقة"), fontWeight = FontWeight.Bold)
                    }
                }
            ) {
                // Visual Shell Course Strapping Tower Preview
                CalibrationShellCourseStackCanvas(
                    courseHeightsMeters = draft.courses.map { it.courseHeight.toCanonical().meters },
                    courseCircumferencesMeters = draft.courses.map { it.measuredExternalCircumference.toCanonical().meters }
                )

                draft.courses.forEachIndexed { idx, c ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        LtrNumericText(
                                            text = "C${c.courseNumber.toString().padStart(2, '0')}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        tr("Shell Course #${c.courseNumber}", "الحلقة الجدارية #${c.courseNumber}"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (draft.courses.size > 1) {
                                    IconButton(
                                        onClick = {
                                            val updated = draft.courses
                                                .filterIndexed { i, _ -> i != idx }
                                                .mapIndexed { newIdx, item -> item.copy(courseNumber = newIdx + 1) }
                                            vm.updateCalibrationDraft(draft.copy(courses = updated))
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(GamalIcons.TrashDelete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            var hTxt by remember(c.courseNumber, c.courseHeight.unit) { mutableStateOf(c.courseHeight.value.toString()) }
                            var cTxt by remember(c.courseNumber, c.measuredExternalCircumference.unit) { mutableStateOf(c.measuredExternalCircumference.value.toString()) }
                            var tTxt by remember(c.courseNumber, c.plateThickness.unit) { mutableStateOf(c.plateThickness.value.toString()) }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = hTxt,
                                    onValueChange = { raw ->
                                        hTxt = raw
                                        NumberFormatters.parseFlexibleDouble(raw)?.let { v ->
                                            val list = draft.courses.toMutableList()
                                            list[idx] = c.copy(courseHeight = EnteredLength(v, c.courseHeight.unit))
                                            vm.updateCalibrationDraft(draft.copy(courses = list))
                                        }
                                    },
                                    label = { Text("H (${c.courseHeight.unit.symbolEn})") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = cTxt,
                                    onValueChange = { raw ->
                                        cTxt = raw
                                        NumberFormatters.parseFlexibleDouble(raw)?.let { v ->
                                            val list = draft.courses.toMutableList()
                                            list[idx] = c.copy(measuredExternalCircumference = EnteredLength(v, c.measuredExternalCircumference.unit))
                                            vm.updateCalibrationDraft(draft.copy(courses = list))
                                        }
                                    },
                                    label = { Text("C_ext (${c.measuredExternalCircumference.unit.symbolEn})") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1.2f)
                                )
                                OutlinedTextField(
                                    value = tTxt,
                                    onValueChange = { raw ->
                                        tTxt = raw
                                        NumberFormatters.parseFlexibleDouble(raw)?.let { v ->
                                            val list = draft.courses.toMutableList()
                                            list[idx] = c.copy(plateThickness = EnteredLength(v, c.plateThickness.unit))
                                            vm.updateCalibrationDraft(draft.copy(courses = list))
                                        }
                                    },
                                    label = { Text("t (${c.plateThickness.unit.symbolEn})") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(0.95f)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Button(
                onClick = { vm.evaluateAndSaveCalibrationDraft() },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp)
            ) {
                Icon(GamalIcons.CheckVerified, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(tr("Evaluate & Save Draft Survey Worksheet", "حساب وحفظ مسودة المسح الميداني"), fontWeight = FontWeight.Bold)
            }
        }

        res?.let { r ->
            item {
                EngineeringSectionCard(
                    title = tr("Evaluated Course-by-Course Strapping Output", "نتائج المسح المحيطي المحسوبة لكل حلقة"),
                    icon = GamalIcons.TableChart,
                    trailingHeader = { CalculationStatusChip(r.status) }
                ) {
                    Text(r.mandatoryDisclaimer.get(lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    r.totalDraftStrappedCapacityM3?.let { capM3 ->
                        EngineeringMetricTile(
                            label = tr("Total Draft Strapped Capacity", "إجمالي السعة الأولية للدورات"),
                            valueText = NumberFormatters.formatInvariant(capM3 * 1000.0, 2),
                            unitSymbol = "L",
                            subtitle = "${NumberFormatters.formatInvariant(capM3, 4)} m³ • kT = ${NumberFormatters.formatInvariant(r.thermalAreaFactorApplied, 6)}",
                            highlight = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    r.courseResults.forEach { cr ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(tr("Course #${cr.courseNumber}", "الحلقة #${cr.courseNumber}"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                LtrNumericText(
                                    text = "R_in=${NumberFormatters.formatInvariant(cr.derivedInternalRadiusMeters, 4)}m • V=${NumberFormatters.formatInvariant(cr.thermallyCorrectedVolumeM3 * 1000.0, 1)} L",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace)
                                )
                            }
                        }
                    }
                    r.issues.forEach { issue ->
                        Text("• ${issue.message.get(lang)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

// ============================================================================
// SCREEN 16: Offline Report Studio (Visual Format Cards & Verified Vault)
// ============================================================================
@Composable
fun ReportBuilderScreen(
    vm: GamalMainViewModel,
    state: AppUiState,
    exportedReports: List<ExportedReportEntity>,
    onShareExportedArtifact: (ExportedArtifactOutcome) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            EngineeringSectionCard(
                title = tr("1. Select Offline Deliverable Format", "١. اختيار صيغة التقرير الهندسي"),
                subtitle = tr("Generated 100% offline with zero network dependency", "تُنشأ الملفات محلياً بالكامل دون اتصال بالإنترنت"),
                icon = GamalIcons.ReportDoc,
                badgeText = state.reportFormat.extension.uppercase()
            ) {
                // Visual Format Selection Cards
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ReportFormat.entries.forEach { fmt ->
                        val isSel = state.reportFormat == fmt
                        val shortName = when (fmt) {
                            ReportFormat.PDF -> "PDF A4"
                            ReportFormat.XLSX -> "XLSX (9)"
                            ReportFormat.CSV -> "CSV+JSON"
                        }
                        val desc = when (fmt) {
                            ReportFormat.PDF -> tr("Vector + CAD", "مخطط متجهي")
                            ReportFormat.XLSX -> tr("Excel Sheets", "أوراق ومعادلات")
                            ReportFormat.CSV -> tr("RFC-4180", "بيانات قياسية")
                        }
                        Surface(
                            onClick = { vm.updateReportBuilderState(format = fmt) },
                            shape = RoundedCornerShape(13.dp),
                            color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = if (isSel) 2.dp else 1.dp,
                                color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 68.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(8.dp)
                            ) {
                                Text(shortName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                Text(desc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = state.reportTitle,
                    onValueChange = { vm.updateReportBuilderState(title = it) },
                    label = { Text(tr("Report Document Title", "عنوان التقرير الهندسي")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state.reportPreparedBy,
                    onValueChange = { vm.updateReportBuilderState(preparedBy = it) },
                    label = { Text(tr("Prepared By (Unsigned Engineer Name)", "إعداد المهندس (بدون توقيع آلي)")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = state.reportFullTable,
                        onCheckedChange = { vm.updateReportBuilderState(fullTable = it) }
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Include Full Multi-Page Strapping Table", "تضمين جدول السعة الكامل متعدد الصفحات"), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        item {
            EngineeringSectionCard(
                title = tr("2. Included Report Sections", "٢. الأقسام المضمنة في التقرير"),
                icon = GamalIcons.TableChart,
                badgeText = "${state.reportSections.size}/${ReportSection.entries.size}",
                trailingHeader = {
                    TextButton(
                        onClick = {
                            val next = if (state.reportSections.size == ReportSection.entries.size)
                                setOf(
                                    ReportSection.PROJECT_AND_TANK_METADATA,
                                    ReportSection.DIMENSIONS_AND_BASIS,
                                    ReportSection.CALCULATION_SUMMARY
                                )
                            else ReportSection.entries.toSet()
                            vm.updateReportBuilderState(sections = next)
                        }
                    ) {
                        Text(
                            if (state.reportSections.size == ReportSection.entries.size) tr("Compact", "مختصر")
                            else tr("Select All", "تحديد الكل"),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            ) {
                // Live Miniature A4 Report Sheet Preview
                ReportPageMiniaturePreview(
                    reportTitle = state.reportTitle,
                    formatBadge = state.reportFormat.extension.uppercase(),
                    includedSectionCount = state.reportSections.size,
                    includeFullTable = state.reportFullTable,
                    fillFraction = (state.latestSnapshot?.fillFraction ?: 0.5).toFloat().coerceIn(0f, 1f)
                )

                ReportSection.entries.forEach { sec ->
                    val checked = sec in state.reportSections
                    Surface(
                        onClick = {
                            val next = if (!checked) state.reportSections + sec else state.reportSections - sec
                            vm.updateReportBuilderState(sections = next)
                        },
                        color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { on ->
                                    val next = if (on) state.reportSections + sec else state.reportSections - sec
                                    vm.updateReportBuilderState(sections = next)
                                }
                            )
                            Text(tr(sec.labelEn, sec.labelAr), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilledTonalButton(
                    onClick = { vm.exportCurrentReport(onReadyToShare = null) },
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 52.dp)
                ) {
                    Text(tr("Save Offline File", "حفظ محلياً"), fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { vm.exportCurrentReport(onReadyToShare = onShareExportedArtifact) },
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 52.dp)
                ) {
                    Icon(GamalIcons.ShareExport, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Export & Share", "تصدير ومشاركة"), fontWeight = FontWeight.Bold)
                }
            }
        }

        if (exportedReports.isNotEmpty()) {
            item {
                Text(
                    tr("Saved Export Ledger (${exportedReports.size})", "سجل التقارير المحفوظة (${exportedReports.size})"),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(exportedReports, key = { it.reportId }) { rep ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(rep.reportTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    "${rep.format} • ${rep.language.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        LtrNumericText("File: ${rep.relativeFilePath} (${rep.fileSizeBytes} B)", MaterialTheme.typography.bodySmall)
                        LtrNumericText("SHA-256: ${rep.sha256Hex}", MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// ============================================================================
// SCREEN 17: Immutable History, Visual Delta Diff Studio & Re-Run
// ============================================================================
@Composable
fun HistoryAndCompareScreen(
    vm: GamalMainViewModel,
    state: AppUiState,
    snapshots: List<Pair<CalculationSnapshotEntity, CalculationSnapshot>>,
    revisions: List<Pair<TankRevisionEntity, TankDefinition>>
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        state.rerunComparison?.let { (orig, fresh) ->
            item {
                EngineeringSectionCard(
                    title = tr("Historical Re-Run Verification", "نتيجة التحقق من إعادة تشغيل اللقطة"),
                    icon = GamalIcons.CheckVerified,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    badgeText = "VERIFIED"
                ) {
                    val delta = (fresh.partialGeometricVolumeM3 ?: 0.0) - (orig.partialGeometricVolumeM3 ?: 0.0)
                    LtrNumericText("Original (${orig.snapshotId.take(10)} • ${orig.engineVersion}): V = ${orig.partialGeometricVolumeM3} m³", MaterialTheme.typography.bodySmall)
                    LtrNumericText("Re-Run   (${fresh.snapshotId.take(10)} • ${fresh.engineVersion}): V = ${fresh.partialGeometricVolumeM3} m³", MaterialTheme.typography.bodySmall)
                    LtrNumericText("ΔV Drift = $delta m³", MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        if (revisions.size >= 2) {
            item {
                EngineeringSectionCard(
                    title = tr("Vessel Revision Diff (${revisions.size} revisions)", "مقارنة مراجعات الخزان (${revisions.size})"),
                    icon = GamalIcons.SwapSync,
                    trailingHeader = {
                        FilledTonalButton(onClick = {
                            vm.compareTankRevisions(revisions[1].second, revisions[0].second)
                        }) {
                            Text(tr("Compare Latest 2", "مقارنة آخر مراجعتين"), fontWeight = FontWeight.Bold)
                        }
                    }
                ) {
                    if (state.revisionDiffs.isEmpty()) {
                        Text(
                            tr("Tap Compare to inspect parameter changes between the latest two saved revisions.", "اضغط للمقارنة بين القيم الهندسية لآخر مراجعتين محفوظتين."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        state.revisionDiffs.forEach { d ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(tr(d.fieldLabelEn, d.fieldLabelAr), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            shape = RoundedCornerShape(7.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            LtrNumericText(
                                                d.oldValue,
                                                MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                            )
                                        }
                                        Text("→", fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(7.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            LtrNumericText(
                                                d.newValue,
                                                MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                tr("Immutable Calculation Snapshots (${snapshots.size})", "سجل لقطات الحساب غير القابلة للتعديل (${snapshots.size})"),
                style = MaterialTheme.typography.titleMedium
            )
        }

        items(snapshots, key = { it.first.snapshotId }) { (se, snap) ->
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${snap.request.tank.name} (${se.snapshotId.take(10)})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        CalculationStatusChip(snap.status)
                    }
                    LtrNumericText(
                        "Engine ${se.engineVersion} • Rev r${se.tankRevisionNumber} • Fill ${NumberFormatters.formatInvariant(se.fillPercent ?: 0.0, 2)}%",
                        MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { vm.rerunHistoricalSnapshot(se.snapshotId) }) {
                            Text(tr("Re-Run & Verify", "إعادة تشغيل وتحقق"), fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = { vm.loadTankIntoWorkspace(snap.request.tank, GamalScreen.CALCULATION_WORKSPACE) }) {
                            Text(tr("Load Vessel", "فتح الخزان"))
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// SCREEN 18: Studio Control Center, Searchable Glossary & GPLv2+ Attribution
// ============================================================================
@Composable
fun SettingsHelpLegalScreen(
    vm: GamalMainViewModel,
    prefs: UserPreferences
) {
    var glossarySearch by remember { mutableStateOf("") }
    val sem = LocalGamalSemanticColors.current

    val glossaryEntries = listOf(
        tr("2:1 Ellipsoidal Head", "النهاية الإهليلجية القياسية 2:1") to tr(
            "True semi-ellipsoid of revolution with axial depth h = D/4. Oblate & prolate surface integrals solved analytically.",
            "مجسم نصف إهليلجي دوراني عمقه المحوري يساوي ربع القطر (D/4)."
        ),
        tr("Torispherical Dished (ASME F&D / Klöpper / Korbbogen)", "النهاية المقعرة والمشفهة (Torispherical)") to tr(
            "Compound C¹ meridian curve formed by spherical crown radius Rc, toroidal knuckle radius rk, and straight flange Lsf.",
            "تتألف من نصف قطر التاج الكروي Rc ونصف قطر انحناء الحافة rk والشفة المستقيمة Lsf."
        ),
        tr("Spherical Segment (Cap)", "القبة الكروية (Spherical Dish)") to tr(
            "Parameterized unambiguously either by Cap Depth h (0 < h ≤ R) or Sphere Radius Rs (Rs ≥ R) — never overloaded.",
            "تُحدد صراحةً إما بعمق القبة h أو بنصف قطر تكور الكرة Rs دون أي التباس."
        ),
        tr("Ullage vs Dead Volume", "الحجم الفارغ (Ullage) مقابل الحجم الميت") to tr(
            "Ullage = V_full - V_liquid; Dead/Residual Volume is unpumpable bottom heel kept strictly separate from geometric zero.",
            "يُفصل الحجم الميت غير القابل للسحب بوضوح عن الصفر الهندسي للخزان."
        ),
        tr("Gauss–Kronrod G7–K15 Quadrature", "التكامل العددي التكيفي G7–K15") to tr(
            "15-point adaptive numerical integration with embedded 7-point error estimation for tilted and compound heads.",
            "خوارزمية تكامل عددي تكيفي من ١٥ نقطة مع تقدير خطأ مدمج للخزانات المائلة والنهايات المركبة."
        )
    )

    val visibleGlossary = glossaryEntries.filter { (t, b) ->
        glossarySearch.isBlank() || t.contains(glossarySearch, ignoreCase = true) || b.contains(glossarySearch, ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            EngineeringSectionCard(
                title = tr("Language & RTL Interface", "اللغة واتجاه الواجهة"),
                icon = GamalIcons.SwapSync,
                badgeText = if (prefs.language == AppLanguage.ARABIC) "RTL" else "LTR"
            ) {
                SegmentedOptionRow(
                    options = AppLanguage.entries,
                    selected = prefs.language,
                    labelProvider = { "${it.displayNameEn} • ${it.displayNameAr}" },
                    onSelect = { vm.setLanguage(it) }
                )
            }
        }

        item {
            EngineeringSectionCard(
                title = tr("Default Unit System & Decimal Precision", "نظام الوحدات والدقة العشرية"),
                icon = GamalIcons.RulerDimension,
                accentColor = sem.accentCyan
            ) {
                SegmentedOptionRow(
                    options = UnitSystem.entries,
                    selected = prefs.unitSystem,
                    labelProvider = { tr(it.labelEn.substringBefore(" ("), it.labelAr.substringBefore(" (")) },
                    onSelect = { vm.setUnitSystem(it) }
                )
                Text(tr("Displayed Decimal Places", "عدد المنازل العشرية المعروضة"), style = MaterialTheme.typography.labelLarge)
                SegmentedOptionRow(
                    options = listOf(1, 2, 3, 4, 5, 6),
                    selected = prefs.decimalPrecision.coerceIn(1, 6),
                    labelProvider = { ".$it" },
                    onSelect = { vm.setDecimalPrecision(it) }
                )
            }
        }

        item {
            EngineeringSectionCard(
                title = tr("Display Theme & CAD Viewport", "السمة البصرية والعارض الهندسي"),
                icon = GamalIcons.ThemeContrast,
                accentColor = sem.accentViolet
            ) {
                val swatches = listOf(
                    Triple(AppThemeMode.SYSTEM, Color(0xFF0B4F75), Color(0xFF38BDF8)),
                    Triple(AppThemeMode.LIGHT, Color(0xFFEDF2F8), Color(0xFF073B5E)),
                    Triple(AppThemeMode.DARK, Color(0xFF050B14), Color(0xFF38BDF8)),
                    Triple(AppThemeMode.FIELD_HIGH_CONTRAST, Color(0xFF020509), Color(0xFF00F0FF))
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    swatches.forEach { (mode, bgCol, dotCol) ->
                        val isSel = prefs.themeMode == mode
                        Surface(
                            onClick = { vm.setThemeMode(mode) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = if (isSel) 2.dp else 1.dp,
                                color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 64.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(8.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.size(22.dp).clip(CircleShape).background(bgCol)
                                ) {
                                    Box(Modifier.size(9.dp).clip(CircleShape).background(dotCol))
                                }
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    text = tr(mode.labelEn.substringBefore(" "), mode.labelAr),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = prefs.prefer2DViewerFallback,
                        onCheckedChange = { vm.setPrefer2DFallback(it) }
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Prefer 2D CAD Blueprint over OpenGL 3D", "تفضيل مخطط CAD ثنائي الأبعاد على OpenGL 3D"))
                }
            }
        }

        item {
            EngineeringSectionCard(
                title = tr("Searchable Engineering Glossary", "المسرد الهندسي التفاعلي"),
                icon = GamalIcons.BookGlossary,
                accentColor = sem.accentEmerald,
                collapsible = true
            ) {
                OutlinedTextField(
                    value = glossarySearch,
                    onValueChange = { glossarySearch = it },
                    leadingIcon = { Icon(GamalIcons.SearchLens, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    placeholder = { Text(tr("Search terms (Klöpper, Ullage, G7–K15…)", "ابحث في المصطلحات الهندسية…")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                visibleGlossary.forEach { (t, b) ->
                    GlossaryItem(title = t, body = b)
                }
            }
        }

        item {
            EngineeringSectionCard(
                title = tr("Open-Source License & Offline Security Posture", "الترخيص الحر والأمان دون اتصال"),
                icon = GamalIcons.ShieldLock,
                badgeText = "GPL-2.0+",
                collapsible = true
            ) {
                LtrNumericText(
                    "${VersionMetadata.PRODUCT_NAME} v${VersionMetadata.APP_VERSION} • Engine ${VersionMetadata.ENGINE_VERSION} • ${VersionMetadata.LICENSE_SPDX}",
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    tr(
                        "Conceptual lineage inspired by Paul Lutus's open-source TankCalc and TankCalcAndroid (https://arachnoid.com/, GNU GPL v2.0-or-later). GamalTankCalc V4 is an independent Kotlin/Compose Clean Architecture engineering suite distributed under GNU GPL v2.0 or (at your option) any later version (compatible with Apache-2.0 AndroidX & PDFBox-Android libraries under GPLv3). Zero telemetry, zero ads, zero network permissions.",
                        "مستلهم مفاهيمياً من مشروعي TankCalc وTankCalcAndroid للمؤلف Paul Lutus (رخصة GNU GPL v2.0-or-later). أُعيدت هندسة الإصدار الرابع بالكامل بلغة Kotlin ومعمارية نظيفة، ويُوزع بموجب رخصة GNU GPL v2.0 أو أي إصدار أحدث. خالٍ تماماً من الإعلانات أو التتبع أو أذونات الإنترنت."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun GlossaryItem(title: String, body: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
