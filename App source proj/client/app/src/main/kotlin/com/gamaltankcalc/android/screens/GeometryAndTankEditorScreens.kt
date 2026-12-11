package com.gamaltankcalc.android.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gamaltankcalc.android.AppUiState
import com.gamaltankcalc.android.GamalMainViewModel
import com.gamaltankcalc.android.GamalScreen
import com.gamaltankcalc.core.common.*
import com.gamaltankcalc.core.database.ProjectEntity
import com.gamaltankcalc.core.database.UserPreferences
import com.gamaltankcalc.core.designsystem.*
import com.gamaltankcalc.core.engine.CalculationMode
import com.gamaltankcalc.core.geometry.*
import com.gamaltankcalc.core.units.*
import com.gamaltankcalc.core.validation.TankGeometryValidator

// ============================================================================
// SCREEN 6: Geometry Family Selection (Search + Filter Tabs + CAD Schematics)
// ============================================================================
private enum class GeometryCatalogueFilter(val labelEn: String, val labelAr: String) {
    ALL("All (14)", "الكل (١٤)"),
    VALIDATED("Validated (10)", "المعتمدة (١٠)"),
    ROADMAP("Roadmap 4.x (4)", "خارطة الطريق (٤)")
}

@Composable
fun GeometrySelectionScreen(vm: GamalMainViewModel, state: AppUiState) {
    val lang = LocalAppLanguage.current
    var filter by remember { mutableStateOf(GeometryCatalogueFilter.ALL) }
    var search by remember { mutableStateOf("") }

    val visibleEntries = remember(filter, search, lang) {
        GeometryCatalogue.entries.filter { entry ->
            val matchFilter = when (filter) {
                GeometryCatalogueFilter.ALL -> true
                GeometryCatalogueFilter.VALIDATED -> entry.familyId.maturity.isOperational
                GeometryCatalogueFilter.ROADMAP -> !entry.familyId.maturity.isOperational
            }
            val matchSearch = search.isBlank() ||
                entry.title.en.contains(search, ignoreCase = true) ||
                entry.title.ar.contains(search, ignoreCase = true) ||
                entry.summary.en.contains(search, ignoreCase = true) ||
                entry.familyId.name.contains(search, ignoreCase = true)
            matchFilter && matchSearch
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                leadingIcon = { Icon(GamalIcons.SearchLens, contentDescription = null, modifier = Modifier.size(19.dp)) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(GamalIcons.CloseCross, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                label = { Text(tr("Filter geometry families…", "ابحث في عائلات الأشكال الهندسية…")) },
                singleLine = true,
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            SegmentedOptionRow(
                options = GeometryCatalogueFilter.entries,
                selected = filter,
                labelProvider = { tr(it.labelEn, it.labelAr) },
                onSelect = { filter = it }
            )
            Spacer(Modifier.height(6.dp))
            Text(
                tr(
                    "Select a validated vessel geometry. Planned 4.x geometries are listed transparently and blocked from returning unverified numbers.",
                    "اختر عائلة الشكل الهندسي المعتمدة. تُعرض أشكال خارطة الطريق بشفافية وتُمنع من إرجاع نتائج غير موثقة."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        items(visibleEntries, key = { it.familyId.name }) { entry ->
            val isSelected = state.workingTank.geometry.familyId == entry.familyId
            val isOperational = entry.familyId.maturity.isOperational

            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                    else MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 3.dp else 1.5.dp),
                border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        GeometrySchematicThumbnail(familyId = entry.familyId)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        entry.familyId.priority.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                MaturityBadgeChip(entry.familyId.maturity)
                            }
                            Text(
                                entry.title.get(lang),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                entry.summary.get(lang),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${tr("Zero Datum", "الصفر المرجعي")}: ${entry.datumDescription.get(lang)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            if (isOperational) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        "G7–K15",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            tr("Target: v${entry.familyId.releaseTarget}", "الإصدار: v${entry.familyId.releaseTarget}"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            enabled = isOperational,
                            shape = RoundedCornerShape(11.dp),
                            onClick = {
                                vm.selectGeometryFamily(entry.familyId)
                                vm.navigateTo(GamalScreen.DIMENSION_EDITOR)
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                        ) {
                            Text(
                                if (isOperational) tr("Select & Configure", "اختيار وضبط الأبعاد")
                                else tr("Planned (${entry.familyId.releaseTarget})", "مجدول (${entry.familyId.releaseTarget})"),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// SCREEN 7: Guided Tank Setup Wizard (Connected Stepper + Live 2D CAD Preview)
// ============================================================================
@Composable
fun TankSetupWizardScreen(
    vm: GamalMainViewModel,
    state: AppUiState,
    projects: List<ProjectEntity>
) {
    val tank = state.workingTank
    val spec = tank.geometry
    val lang = LocalAppLanguage.current
    var activeWizardFocus by remember { mutableIntStateOf(0) }

    val previewDiagram = remember(tank) {
        runCatching {
            val asm = CanonicalGeometryBuilder.buildInternalAssembly(spec, 0.0)
            TankVisualizationModelGenerator.generate2DDiagram(asm, asm.totalVerticalSpan * 0.45)
        }.getOrNull()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            StepProgressHeader(
                steps = listOf(
                    tr("Identity", "الهوية"),
                    tr("Geometry", "الشكل"),
                    tr("Basis & Axis", "التركيب")
                ),
                currentStepZeroBased = activeWizardFocus,
                onStepClick = { activeWizardFocus = it }
            )
            state.latestSnapshot?.totalCapacityM3?.let { capM3 ->
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            tr("Live Configured Nominal Capacity", "السعة الاسمية المحسوبة فورياً"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        LtrNumericText(
                            text = "${NumberFormatters.formatInvariant(Volume(capM3).inUnit(state.displayVolumeUnit), 2)} ${state.displayVolumeUnit.symbolEn}",
                            style = TabularValueTextStyle,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            previewDiagram?.let { diag ->
                Spacer(Modifier.height(10.dp))
                Engineering2DDiagramCanvas(
                    diagram = diag,
                    modifier = Modifier.fillMaxWidth().height(198.dp)
                )
            }
        }

        item {
            EngineeringSectionCard(
                title = tr("Step 1 — Vessel Tag & Project Assignment", "الخطوة ١ — رمز الخزان والمشروع"),
                icon = GamalIcons.Folder,
                badgeText = "01"
            ) {
                OutlinedTextField(
                    value = tank.name,
                    onValueChange = {
                        activeWizardFocus = 0
                        vm.updateWorkingTank(tank.copy(name = it))
                    },
                    label = { Text(tr("Tank Descriptive Name", "الاسم الوصفي للخزان")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tank.tagNumber,
                    onValueChange = {
                        activeWizardFocus = 0
                        vm.updateWorkingTank(tank.copy(tagNumber = it))
                    },
                    label = { Text(tr("Equipment Tag (e.g., TK-101)", "الرمز الهندسي (مثل TK-101)")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (projects.isNotEmpty()) {
                    Text(tr("Target Project:", "المشروع التابع له:"), style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        projects.filter { !it.archived }.forEach { p ->
                            FilterChip(
                                selected = tank.projectId == p.id,
                                onClick = { vm.updateWorkingTank(tank.copy(projectId = p.id)) },
                                label = { Text(p.name) },
                                modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            EngineeringSectionCard(
                title = tr("Step 2 — Vessel Geometry Family", "الخطوة ٢ — عائلة الشكل الهندسي"),
                icon = GamalIcons.StorageTank,
                badgeText = "02"
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    GeometrySchematicThumbnail(familyId = spec.familyId)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(GeometryCatalogue.byFamily(spec.familyId).title.get(lang), style = MaterialTheme.typography.titleMedium)
                        MaturityBadgeChip(spec.familyId.maturity)
                    }
                }
                FilledTonalButton(
                    onClick = {
                        activeWizardFocus = 1
                        vm.navigateTo(GamalScreen.GEOMETRY_SELECT)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(tr("Browse All 14 Geometry Families", "استعراض كافة الأشكال الهندسية (١٤)"), fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            EngineeringSectionCard(
                title = tr("Step 3 — Dimension Basis & Installation Axis", "الخطوة ٣ — أساس الأبعاد ووضع التركيب"),
                icon = GamalIcons.RulerDimension,
                badgeText = "03"
            ) {
                Text(tr("Dimension Basis (ID vs OD)", "أساس قياس الأبعاد"), style = MaterialTheme.typography.labelLarge)
                SegmentedOptionRow(
                    options = DimensionBasis.entries,
                    selected = spec.dimensionBasis,
                    labelProvider = {
                        if (it == DimensionBasis.INTERNAL) tr("Internal (ID)", "داخلي صافي (ID)")
                        else tr("External (OD - 2t)", "خارجي كلي (OD)")
                    },
                    onSelect = {
                        activeWizardFocus = 2
                        vm.updateWorkingTank(tank.copy(geometry = spec.withBasisAndOrientation(basis = it)))
                    }
                )

                Text(tr("Installation Orientation", "وضع تركيب الخزان"), style = MaterialTheme.typography.labelLarge)
                SegmentedOptionRow(
                    options = TankOrientation.entries,
                    selected = spec.orientation,
                    labelProvider = { tr(it.labelEn.substringBefore(" ("), it.labelAr.substringBefore(" (")) },
                    onSelect = {
                        activeWizardFocus = 2
                        vm.updateWorkingTank(tank.copy(geometry = spec.withBasisAndOrientation(orientation = it)))
                    }
                )
            }
        }

        item {
            Button(
                onClick = { vm.navigateTo(GamalScreen.DIMENSION_EDITOR) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 54.dp)
            ) {
                Icon(GamalIcons.RulerDimension, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(tr("Continue to Dimensions & Head Profiles", "متابعة إلى محرر الأبعاد والنهايات"), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

private fun TankGeometrySpec.withBasisAndOrientation(
    basis: DimensionBasis = this.dimensionBasis,
    orientation: TankOrientation = this.orientation,
    inclination: EnteredAngle = this.inclination
): TankGeometrySpec = when (this) {
    is TankGeometrySpec.Cylindrical -> copy(dimensionBasis = basis, orientation = orientation, inclination = inclination)
    is TankGeometrySpec.Spherical -> copy(dimensionBasis = basis, orientation = orientation, inclination = inclination)
    is TankGeometrySpec.Rectangular -> copy(dimensionBasis = basis, orientation = orientation, inclination = inclination)
    is TankGeometrySpec.Oval -> copy(dimensionBasis = basis, orientation = orientation, inclination = inclination)
    is TankGeometrySpec.PlannedUnsupported -> copy(dimensionBasis = basis, orientation = orientation, inclination = inclination)
}

// ============================================================================
// SCREEN 8: Dimension Editor + Interactive 2D CAD Blueprint & SI Precision Steppers
// ============================================================================
@Composable
fun DimensionEditorScreen(vm: GamalMainViewModel, state: AppUiState) {
    val tank = state.workingTank
    val spec = tank.geometry
    val lang = LocalAppLanguage.current
    val snap = state.latestSnapshot
    val validation = remember(tank) { TankGeometryValidator.validateTankDefinition(tank) }

    val diagram2D = remember(tank, snap) {
        if (spec !is TankGeometrySpec.PlannedUnsupported && validation.isValid) {
            runCatching {
                val wallT = tank.wallMaterial.wallThickness?.toCanonical()?.meters ?: 0.0
                val asm = CanonicalGeometryBuilder.buildInternalAssembly(spec, wallT)
                val level = snap?.evaluatedGeometricLevelMeters ?: (asm.totalVerticalSpan * 0.5)
                TankVisualizationModelGenerator.generate2DDiagram(asm, level)
            }.getOrNull()
        } else null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Live Interactive 2D CAD Blueprint + 3-Tile Geometric Telemetry Strip
        diagram2D?.let { diag ->
            item {
                Engineering2DDiagramCanvas(
                    diagram = diag,
                    onInteractiveLevelFractionChanged = { frac ->
                        val spanM = snap?.maxVerticalSpanMeters ?: (diag.worldYMax - diag.worldYMin).toDouble()
                        val targetInUnit = Length(spanM * frac.coerceIn(0f, 1f)).inUnit(state.enteredLevelUnit)
                        vm.updateCalculationInputs(
                            mode = CalculationMode.VOLUME_FROM_LEVEL,
                            levelText = NumberFormatters.formatInvariant(targetInUnit, 4)
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(224.dp)
                )

                snap?.let { s ->
                    Spacer(Modifier.height(10.dp))
                    val dispCap = s.totalCapacityM3?.let {
                        NumberFormatters.formatInvariant(Volume(it).inUnit(state.displayVolumeUnit), 2)
                    } ?: "—"
                    val dispSpan = s.maxVerticalSpanMeters?.let {
                        NumberFormatters.formatInvariant(Length(it).inUnit(state.displayLengthUnit), 3)
                    } ?: "—"
                    val dispArea = s.totalInternalSurfaceAreaM2?.let {
                        NumberFormatters.formatInvariant(Area(it).inUnit(state.displayAreaUnit), 2)
                    } ?: "—"

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        EngineeringMetricTile(
                            label = tr("Full Capacity", "السعة الكلية"),
                            valueText = dispCap,
                            unitSymbol = state.displayVolumeUnit.symbolEn,
                            highlight = true,
                            modifier = Modifier.weight(1.15f)
                        )
                        EngineeringMetricTile(
                            label = tr("Max Span", "الارتفاع الأقصى"),
                            valueText = dispSpan,
                            unitSymbol = state.displayLengthUnit.symbolEn,
                            modifier = Modifier.weight(1f)
                        )
                        EngineeringMetricTile(
                            label = tr("Inner Area", "المساحة الداخلية"),
                            valueText = dispArea,
                            unitSymbol = state.displayAreaUnit.symbolEn,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (validation.issues.isNotEmpty()) {
            item {
                val sem = LocalGamalSemanticColors.current
                Surface(
                    color = if (validation.isValid) sem.warningBg else sem.dangerBg,
                    contentColor = if (validation.isValid) sem.warningFg else sem.dangerFg,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, (if (validation.isValid) sem.warningFg else sem.dangerFg).copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        validation.issues.forEach { issue ->
                            Text(
                                "• [${issue.severity.name}] ${issue.message.get(lang)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        item {
            EngineeringSectionCard(
                title = tr("Principal Shell Dimensions", "الأبعاد الرئيسية لجسم الخزان"),
                subtitle = tr(spec.dimensionBasis.labelEn, spec.dimensionBasis.labelAr),
                icon = GamalIcons.RulerDimension,
                badgeText = if (spec.dimensionBasis == DimensionBasis.INTERNAL) "ID" else "OD"
            ) {
                SegmentedOptionRow(
                    options = DimensionBasis.entries,
                    selected = spec.dimensionBasis,
                    labelProvider = {
                        if (it == DimensionBasis.INTERNAL) tr("Internal (ID)", "داخلي صافي (ID)")
                        else tr("External (OD - 2t)", "خارجي كلي (OD)")
                    },
                    onSelect = { vm.updateWorkingTank(tank.copy(geometry = spec.withBasisAndOrientation(basis = it))) }
                )

                when (spec) {
                    is TankGeometrySpec.Cylindrical -> {
                        // Quick Standard Industrial Vessel Envelope Presets
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(
                                Triple("10 m³", 1.90, 3.60),
                                Triple("25 m³", 2.40, 5.60),
                                Triple("50 m³", 2.90, 7.60),
                                Triple("100 m³", 3.40, 11.10)
                            ).forEach { (presetLabel, dMeters, lMeters) ->
                                AssistChip(
                                    onClick = {
                                        val dInUnit = Length(dMeters).inUnit(spec.diameter.unit)
                                        val lInUnit = Length(lMeters).inUnit(spec.shellLength.unit)
                                        vm.updateWorkingTank(
                                            tank.copy(
                                                geometry = spec.copy(
                                                    diameter = EnteredLength(dInUnit, spec.diameter.unit),
                                                    shellLength = EnteredLength(lInUnit, spec.shellLength.unit)
                                                )
                                            )
                                        )
                                    },
                                    label = {
                                        LtrNumericText(
                                            text = presetLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        EnteredLengthEditor(
                            label = tr("Cylinder Diameter (D)", "قطر الأسطوانة (D)"),
                            current = spec.diameter,
                            onUpdate = { vm.updateWorkingTank(tank.copy(geometry = spec.copy(diameter = it))) }
                        )
                        EnteredLengthEditor(
                            label = tr("Straight Shell Length / Height (L)", "طول / ارتفاع الجذع الأسطواني (L)"),
                            current = spec.shellLength,
                            onUpdate = { vm.updateWorkingTank(tank.copy(geometry = spec.copy(shellLength = it))) }
                        )
                    }

                    is TankGeometrySpec.Spherical -> {
                        EnteredLengthEditor(
                            label = tr("Sphere Diameter (D)", "قطر الكرة (D)"),
                            current = spec.diameter,
                            onUpdate = { vm.updateWorkingTank(tank.copy(geometry = spec.copy(diameter = it))) }
                        )
                    }

                    is TankGeometrySpec.Rectangular -> {
                        EnteredLengthEditor(
                            label = tr("Tank Length (L)", "طول الخزان (L)"),
                            current = spec.length,
                            onUpdate = { vm.updateWorkingTank(tank.copy(geometry = spec.copy(length = it))) }
                        )
                        EnteredLengthEditor(
                            label = tr("Tank Width (W)", "عرض الخزان (W)"),
                            current = spec.width,
                            onUpdate = { vm.updateWorkingTank(tank.copy(geometry = spec.copy(width = it))) }
                        )
                        EnteredLengthEditor(
                            label = tr("Tank Height (H)", "ارتفاع الخزان (H)"),
                            current = spec.height,
                            onUpdate = { vm.updateWorkingTank(tank.copy(geometry = spec.copy(height = it))) }
                        )
                    }

                    is TankGeometrySpec.Oval -> {
                        SegmentedOptionRow(
                            options = OvalCrossSectionShape.entries,
                            selected = spec.shape,
                            labelProvider = {
                                if (it == OvalCrossSectionShape.TRUE_ELLIPSE) tr("True Ellipse", "إهليلجي حقيقي")
                                else tr("Stadium / Obround", "مضماري / ملعب")
                            },
                            onSelect = { vm.updateWorkingTank(tank.copy(geometry = spec.copy(shape = it))) }
                        )
                        EnteredLengthEditor(
                            label = tr("Shell Length (L)", "طول الخزان (L)"),
                            current = spec.shellLength,
                            onUpdate = { vm.updateWorkingTank(tank.copy(geometry = spec.copy(shellLength = it))) }
                        )
                        EnteredLengthEditor(
                            label = tr("Horizontal Width (W)", "العرض الأفقي (W)"),
                            current = spec.horizontalWidth,
                            onUpdate = { vm.updateWorkingTank(tank.copy(geometry = spec.copy(horizontalWidth = it))) }
                        )
                        EnteredLengthEditor(
                            label = tr("Vertical Height (H)", "الارتفاع الرأسي (H)"),
                            current = spec.verticalHeight,
                            onUpdate = { vm.updateWorkingTank(tank.copy(geometry = spec.copy(verticalHeight = it))) }
                        )
                    }

                    is TankGeometrySpec.PlannedUnsupported -> {
                        Text(tr("This geometry family is scheduled for a future 4.x release.", "هذا الشكل الهندسي مجدول لإصدار 4.x قادم."))
                    }
                }
            }
        }

        // Independent End-Cap / Head Editors for Cylindrical Vessels
        if (spec is TankGeometrySpec.Cylindrical) {
            item {
                EngineeringSectionCard(
                    title = if (spec.orientation == TankOrientation.VERTICAL) tr("Bottom Head Profile", "تشكيل القاع السفلي")
                    else tr("Left End-Cap Profile", "تشكيل النهاية اليسرى"),
                    icon = GamalIcons.StorageTank,
                    trailingHeader = {
                        FilledTonalButton(
                            onClick = {
                                vm.updateWorkingTank(
                                    tank.copy(geometry = spec.copy(rightOrTopHead = spec.leftOrBottomHead))
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 34.dp)
                        ) {
                            Icon(GamalIcons.SwapSync, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (spec.orientation == TankOrientation.VERTICAL) tr("Copy → Top", "نسخ للسقف")
                                else tr("Mirror → Right", "نسخ لليمين"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                ) {
                    HeadProfileSelectorCard(
                        current = spec.leftOrBottomHead,
                        defaultUnit = spec.diameter.unit,
                        onUpdate = { vm.updateWorkingTank(tank.copy(geometry = spec.copy(leftOrBottomHead = it))) }
                    )
                }
            }

            item {
                EngineeringSectionCard(
                    title = if (spec.orientation == TankOrientation.VERTICAL) tr("Top Head Profile", "تشكيل السقف العلوي")
                    else tr("Right End-Cap Profile", "تشكيل النهاية اليمنى"),
                    icon = GamalIcons.StorageTank
                ) {
                    HeadProfileSelectorCard(
                        current = spec.rightOrTopHead,
                        defaultUnit = spec.diameter.unit,
                        onUpdate = { vm.updateWorkingTank(tank.copy(geometry = spec.copy(rightOrTopHead = it))) }
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilledTonalButton(
                    onClick = { vm.persistWorkingTankRevision("Updated dimensions") },
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 52.dp)
                ) {
                    Text(tr("Save Revision", "حفظ المراجعة"), fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        vm.persistWorkingTankRevision("Saved & opened calculation")
                        vm.navigateTo(GamalScreen.CALCULATION_WORKSPACE)
                    },
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 52.dp)
                ) {
                    Icon(GamalIcons.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Calculate Volume", "حساب الحجم"), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun EnteredLengthEditor(
    label: String,
    current: EnteredLength,
    onUpdate: (EnteredLength) -> Unit
) {
    var text by remember(current.unit, current.value) {
        mutableStateOf(NumberFormatters.formatInvariant(current.value, 4).trimEnd('0').trimEnd('.').ifEmpty { "0" })
    }
    val stepDelta = when (current.unit) {
        LengthUnit.MILLIMETER -> 10.0
        LengthUnit.CENTIMETER -> 1.0
        LengthUnit.METER -> 0.05
        LengthUnit.INCH -> 1.0
        LengthUnit.FOOT -> 0.1
    }
    val siCanonical = if (current.unit != LengthUnit.METER) {
        "SI = ${NumberFormatters.formatInvariant(current.toCanonical().meters, 4)} m"
    } else null

    QuantityWithUnitField(
        label = label,
        rawText = text,
        onRawTextChange = { raw ->
            text = raw
            NumberFormatters.parseFlexibleDouble(raw)?.let { v ->
                onUpdate(EnteredLength(v, current.unit))
            }
        },
        selectedUnit = current.unit,
        availableUnits = LengthUnit.entries,
        unitSymbolProvider = { it.symbolEn },
        onUnitSelected = { newU ->
            val converted = current.toCanonical().inUnit(newU)
            onUpdate(EnteredLength(converted, newU))
        },
        canonicalHint = siCanonical,
        onStepDirection = { dir ->
            val nextVal = (current.value + dir * stepDelta).coerceAtLeast(0.0)
            onUpdate(EnteredLength(nextVal, current.unit))
        }
    )
}

@Composable
private fun HeadProfileSelectorCard(
    current: HeadProfile,
    defaultUnit: LengthUnit,
    onUpdate: (HeadProfile) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            HeadProfileVisualTile(
                title = tr("Flat", "مسطح"),
                codeHint = "Lh = 0",
                icon = GamalIcons.HeadFlat,
                selected = current is HeadProfile.Flat,
                onClick = { onUpdate(HeadProfile.Flat) },
                modifier = Modifier.weight(1f)
            )
            HeadProfileVisualTile(
                title = tr("Ellipsoidal", "إهليلجي"),
                codeHint = "2:1 • D/4",
                icon = GamalIcons.HeadEllipsoidal,
                selected = current is HeadProfile.Ellipsoidal,
                onClick = { onUpdate(HeadProfile.Ellipsoidal(EllipsoidalPreset.TWO_TO_ONE)) },
                modifier = Modifier.weight(1f)
            )
            HeadProfileVisualTile(
                title = tr("Torispherical", "توريسفيري"),
                codeHint = "DIN / ASME",
                icon = GamalIcons.HeadTorispherical,
                selected = current is HeadProfile.Torispherical,
                onClick = { onUpdate(HeadProfile.Torispherical(TorisphericalPreset.DIN_28011_KLOEPPER)) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            HeadProfileVisualTile(
                title = tr("Hemisphere", "نصف كروي"),
                codeHint = "r = R",
                icon = GamalIcons.HeadHemispherical,
                selected = current is HeadProfile.Hemispherical,
                onClick = { onUpdate(HeadProfile.Hemispherical) },
                modifier = Modifier.weight(1f)
            )
            HeadProfileVisualTile(
                title = tr("Spherical Cap", "قبة كروية"),
                codeHint = "0 < h ≤ R",
                icon = GamalIcons.HeadSphericalCap,
                selected = current is HeadProfile.SphericalSegment,
                onClick = { onUpdate(HeadProfile.SphericalSegment(SphericalSegmentParamMode.BY_CAP_DEPTH, EnteredLength(0.4, defaultUnit))) },
                modifier = Modifier.weight(1f)
            )
            HeadProfileVisualTile(
                title = tr("Conical", "مخروطي"),
                codeHint = "Cone Hc",
                icon = GamalIcons.HeadConical,
                selected = current is HeadProfile.Conical,
                onClick = { onUpdate(HeadProfile.Conical(EnteredLength(0.8, defaultUnit), EnteredLength(0.0, defaultUnit))) },
                modifier = Modifier.weight(1f)
            )
        }

        when (current) {
            is HeadProfile.Ellipsoidal -> {
                SegmentedOptionRow(
                    options = EllipsoidalPreset.entries,
                    selected = current.preset,
                    labelProvider = {
                        if (it == EllipsoidalPreset.TWO_TO_ONE) tr("Standard 2:1 (h=D/4)", "قياسي 2:1")
                        else tr("Custom Depth (h)", "عمق مخصص (h)")
                    },
                    onSelect = { p ->
                        onUpdate(current.copy(preset = p, customSemiAxisDepth = current.customSemiAxisDepth ?: EnteredLength(0.5, defaultUnit)))
                    }
                )
                if (current.preset == EllipsoidalPreset.CUSTOM_SEMI_AXIS) {
                    EnteredLengthEditor(
                        label = tr("Ellipsoidal Head Depth (h)", "العمق المحوري للإهليلج (h)"),
                        current = current.customSemiAxisDepth ?: EnteredLength(0.5, defaultUnit),
                        onUpdate = { onUpdate(current.copy(customSemiAxisDepth = it)) }
                    )
                }
            }
            is HeadProfile.SphericalSegment -> {
                SegmentedOptionRow(
                    options = SphericalSegmentParamMode.entries,
                    selected = current.paramMode,
                    labelProvider = {
                        if (it == SphericalSegmentParamMode.BY_CAP_DEPTH) tr("By Cap Depth (h)", "بدلالة عمق القبة h")
                        else tr("By Sphere Radius (Rs)", "بدلالة نصف القطر Rs")
                    },
                    onSelect = { m -> onUpdate(current.copy(paramMode = m)) }
                )
                EnteredLengthEditor(
                    label = if (current.paramMode == SphericalSegmentParamMode.BY_CAP_DEPTH)
                        tr("Cap Depth h (0 < h ≤ R)", "عمق القبة h (0 < h ≤ R)")
                    else
                        tr("Crown Sphere Radius Rs (Rs ≥ R)", "نصف قطر التكور Rs (Rs ≥ R)"),
                    current = current.parameter,
                    onUpdate = { onUpdate(current.copy(parameter = it)) }
                )
            }
            is HeadProfile.Torispherical -> {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TorisphericalPreset.entries.forEach { p ->
                        FilterChip(
                            selected = current.preset == p,
                            onClick = { onUpdate(current.copy(preset = p)) },
                            label = { Text(tr(p.labelEn, p.labelAr)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (current.preset == TorisphericalPreset.CUSTOM) {
                        EnteredLengthEditor(
                            label = tr("Crown Radius Rc (Rc ≥ R)", "نصف قطر التاج الكروي Rc"),
                            current = current.customCrownRadius ?: EnteredLength(2.0, defaultUnit),
                            onUpdate = { onUpdate(current.copy(customCrownRadius = it)) }
                        )
                        EnteredLengthEditor(
                            label = tr("Knuckle Radius rk (0 < rk < R)", "نصف قطر انحناء الحافة rk"),
                            current = current.customKnuckleRadius ?: EnteredLength(0.2, defaultUnit),
                            onUpdate = { onUpdate(current.copy(customKnuckleRadius = it)) }
                        )
                    }
                    EnteredLengthEditor(
                        label = tr("Straight Flange (Lsf)", "الشفة المستقيمة (Lsf)"),
                        current = current.straightFlange,
                        onUpdate = { onUpdate(current.copy(straightFlange = it)) }
                    )
                }
            }
            is HeadProfile.Conical -> {
                EnteredLengthEditor(
                    label = tr("Cone Axial Height (Hc)", "الارتفاع المحوري للمخروط (Hc)"),
                    current = current.axialLength,
                    onUpdate = { onUpdate(current.copy(axialLength = it)) }
                )
                EnteredLengthEditor(
                    label = tr("Truncated Tip Radius (r_tip ≥ 0)", "نصف قطر فتحة القمة (r_tip)"),
                    current = current.truncationRadius,
                    onUpdate = { onUpdate(current.copy(truncationRadius = it)) }
                )
            }
            else -> Unit
        }
    }
}

// ============================================================================
// SCREEN 9: Sensor, Inclination Fine-Trim Cockpit & Live Tilted CAD Preview
// ============================================================================
@Composable
fun SensorAndDatumSetupScreen(vm: GamalMainViewModel, state: AppUiState) {
    val tank = state.workingTank
    val spec = tank.geometry
    val sensor = tank.sensor
    var tiltText by remember(spec.inclination) {
        mutableStateOf(NumberFormatters.formatInvariant(spec.inclination.value, 2))
    }

    val tiltedDiagram = remember(tank, state.latestSnapshot) {
        runCatching {
            val wallT = tank.wallMaterial.wallThickness?.toCanonical()?.meters ?: 0.0
            val asm = CanonicalGeometryBuilder.buildInternalAssembly(spec, wallT)
            val lvl = state.latestSnapshot?.evaluatedGeometricLevelMeters ?: (asm.totalVerticalSpan * 0.45)
            val sOrig = if (sensor.enabled) Point3D(
                sensor.positionX.toCanonical().meters,
                sensor.positionY.toCanonical().meters,
                sensor.positionZ.toCanonical().meters
            ) else null
            val sEnd = sOrig?.let { Point3D(it.x, it.y + asm.totalVerticalSpan, it.z) }
            TankVisualizationModelGenerator.generate2DDiagram(asm, lvl, sOrig, sEnd)
        }.getOrNull()
    }

    fun applyTiltDeg(deg: Double) {
        val clamped = deg.coerceIn(-89.5, 89.5)
        tiltText = NumberFormatters.formatInvariant(clamped, 2)
        vm.updateWorkingTank(
            tank.copy(
                geometry = spec.withBasisAndOrientation(
                    orientation = TankOrientation.INCLINED,
                    inclination = EnteredAngle(clamped, AngleUnit.DEGREE)
                )
            )
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        tiltedDiagram?.let { diag ->
            item {
                Engineering2DDiagramCanvas(
                    diagram = diag,
                    modifier = Modifier.fillMaxWidth().height(206.dp)
                )
            }
        }

        item {
            EngineeringSectionCard(
                title = tr("Vessel Orientation & Inclination Angle", "وضع التركيب وزاوية الميل"),
                subtitle = tr("World gravity plane remains horizontal across tilted axes", "يبقى سطح السائل أفقياً باتجاه الجاذبية عند إمالة الخزان"),
                icon = GamalIcons.CompassAngle
            ) {
                SegmentedOptionRow(
                    options = TankOrientation.entries,
                    selected = spec.orientation,
                    labelProvider = { tr(it.labelEn.substringBefore(" ("), it.labelAr.substringBefore(" (")) },
                    onSelect = { vm.updateWorkingTank(tank.copy(geometry = spec.withBasisAndOrientation(orientation = it))) }
                )

                // Digital Spirit-Level Clinometer Gauge
                SpiritLevelClinometerGauge(
                    tiltDegrees = if (spec.orientation == TankOrientation.INCLINED) spec.inclination.value else 0.0
                )

                if (spec.orientation == TankOrientation.INCLINED) {
                    val curDeg = spec.inclination.value.toFloat().coerceIn(-45f, 45f)
                    Slider(
                        value = curDeg,
                        valueRange = -45f..45f,
                        onValueChange = { deg ->
                            val rounded = (deg * 2f).toInt() / 2.0
                            applyTiltDeg(rounded)
                        }
                    )

                    // Precision Fine-Trim Nudge Strip (-1°, -0.1°, 0°, +0.1°, +1°)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(-1.0 to "-1°", -0.1 to "-0.1°", 0.0 to "0°", 0.1 to "+0.1°", 1.0 to "+1°").forEach { (delta, lbl) ->
                            OutlinedButton(
                                onClick = {
                                    if (delta == 0.0) applyTiltDeg(0.0)
                                    else applyTiltDeg(spec.inclination.value + delta)
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 38.dp)
                            ) {
                                LtrNumericText(lbl, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(-15.0, -5.0, -2.0, 2.0, 5.0, 15.0, 30.0).forEach { presetDeg ->
                            AssistChip(
                                onClick = { applyTiltDeg(presetDeg) },
                                label = { Text("${if (presetDeg > 0) "+" else ""}${presetDeg.toInt()}°") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = tiltText,
                        onValueChange = { raw ->
                            tiltText = raw
                            NumberFormatters.parseFlexibleDouble(raw)?.let { deg ->
                                vm.updateWorkingTank(
                                    tank.copy(
                                        geometry = spec.withBasisAndOrientation(
                                            orientation = TankOrientation.INCLINED,
                                            inclination = EnteredAngle(deg, AngleUnit.DEGREE)
                                        )
                                    )
                                )
                            }
                        },
                        label = { Text(tr("Exact Inclination θ (-89.5° .. +89.5°)", "زاوية الميل الدقيقة θ (-89.5° .. +89.5°)")) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            EngineeringSectionCard(
                title = tr("Custom Dip-Pipe / Radar Sensor Probe", "حساس القياس وأنبوب الغمر المخصص"),
                icon = GamalIcons.SensorRadar,
                trailingHeader = {
                    Switch(
                        checked = sensor.enabled,
                        onCheckedChange = { vm.updateWorkingTank(tank.copy(sensor = sensor.copy(enabled = it))) }
                    )
                }
            ) {
                if (sensor.enabled) {
                    SensorAxisMode.entries.forEach { mode ->
                        FilterChip(
                            selected = sensor.axisMode == mode,
                            onClick = { vm.updateWorkingTank(tank.copy(sensor = sensor.copy(axisMode = mode))) },
                            label = { Text(tr(mode.labelEn, mode.labelAr)) },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 46.dp)
                        )
                    }
                    EnteredLengthEditor(
                        label = tr("Local Sensor Origin X (xt)", "موقع الحساس المحوري X (xt)"),
                        current = sensor.positionX,
                        onUpdate = { vm.updateWorkingTank(tank.copy(sensor = sensor.copy(positionX = it))) }
                    )
                    EnteredLengthEditor(
                        label = tr("Local Sensor Origin Y (yt)", "موقع الحساس العرضي Y (yt)"),
                        current = sensor.positionY,
                        onUpdate = { vm.updateWorkingTank(tank.copy(sensor = sensor.copy(positionY = it))) }
                    )
                    EnteredLengthEditor(
                        label = tr("Sensor Zero Offset", "إزاحة صفر الحساس"),
                        current = sensor.zeroOffset,
                        onUpdate = { vm.updateWorkingTank(tank.copy(sensor = sensor.copy(zeroOffset = it))) }
                    )
                } else {
                    Text(
                        tr(
                            "Standard Datum Active: Liquid level h ≥ 0 is measured vertically upward in world coordinates from the lowest wetted internal point.",
                            "المرجع القياسي مفعل: يُقاس منسوب السائل h رأسياً للأعلى من أدنى نقطة داخلية مبللة في الخزان."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Button(
                onClick = {
                    vm.persistWorkingTankRevision("Updated orientation/sensor")
                    vm.navigateTo(GamalScreen.CALCULATION_WORKSPACE)
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp)
            ) {
                Text(tr("Apply & Return to Calculation", "تطبيق والعودة لمنصة الحساب"), fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ============================================================================
// SCREEN 10: Shell Material Library, Wall Displacement & Stored Fluid Studio
// ============================================================================
@Composable
fun MaterialAndFluidSetupScreen(vm: GamalMainViewModel, state: AppUiState) {
    val tank = state.workingTank
    val wall = tank.wallMaterial
    val fluid = tank.fluid
    val snap = state.latestSnapshot
    val sem = LocalGamalSemanticColors.current

    val materialPresets = listOf(
        "Carbon Steel (ASTM A36)" to 7850.0,
        "Stainless Steel 304" to 7930.0,
        "Stainless Steel 316L" to 7990.0,
        "Aluminum 5083" to 2660.0,
        "FRP / GRP Composite" to 1850.0
    )
    val fluidPresets = listOf(
        Triple("Water (20°C)", 998.2, 0.00021),
        Triple("Diesel / Gasoil", 840.0, 0.00083),
        Triple("Gasoline / Petrol", 740.0, 0.00120),
        Triple("Crude Oil (Med)", 870.0, 0.00078),
        Triple("Jet A-1 Fuel", 804.0, 0.00093),
        Triple("LPG Propane", 505.0, 0.00160),
        Triple("Edible Oil / Milk", 920.0, 0.00070),
        Triple("Sulfuric Acid 98%", 1830.0, 0.00055)
    )
    var showThermalRhoHelper by remember { mutableStateOf(false) }
    var sampleTempC by remember { mutableStateOf("35.0") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Live Mass Budget & Shell Displacement Telemetry Strip
        snap?.let { s ->
            item {
                val mSym = state.displayMassUnit.symbolEn
                val emptyM = s.emptyTankMassKg?.let { NumberFormatters.formatInvariant(Mass(it).inUnit(state.displayMassUnit), 1) } ?: "—"
                val liqM = s.currentLiquidMassKg?.let { NumberFormatters.formatInvariant(Mass(it).inUnit(state.displayMassUnit), 1) } ?: "—"
                val grossM = s.grossFullMassKg?.let { NumberFormatters.formatInvariant(Mass(it).inUnit(state.displayMassUnit), 1) } ?: "—"
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    EngineeringMetricTile(
                        label = tr("Empty Vessel", "وزن الخزان فارغاً"),
                        valueText = emptyM,
                        unitSymbol = mSym,
                        modifier = Modifier.weight(1f)
                    )
                    EngineeringMetricTile(
                        label = tr("Liquid Mass", "كتلة السائل"),
                        valueText = liqM,
                        unitSymbol = mSym,
                        modifier = Modifier.weight(1f)
                    )
                    EngineeringMetricTile(
                        label = tr("Gross Mass", "الوزن الإجمالي"),
                        valueText = grossM,
                        unitSymbol = mSym,
                        highlight = true,
                        modifier = Modifier.weight(1.1f)
                    )
                }
            }
        }

        item {
            EngineeringSectionCard(
                title = tr("Shell Alloy & Outer-Minus-Inner Wall Thickness", "سبيكة الجدار وسماكة المعدن الفعلية"),
                subtitle = tr("Wall metal volume = V_outer - V_inner (exact shell displacement)", "يُحسب حجم معدن الجدار من فرق المجسم الخارجي والداخلي بدقة"),
                icon = GamalIcons.StorageTank,
                accentColor = sem.accentCyan
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    materialPresets.forEach { (mName, rho) ->
                        FilterChip(
                            selected = wall.materialName == mName,
                            onClick = {
                                vm.updateWorkingTank(
                                    tank.copy(
                                        wallMaterial = wall.copy(
                                            materialName = mName,
                                            materialDensity = EnteredDensity(rho, DensityUnit.KG_PER_CUBIC_METER)
                                        )
                                    )
                                )
                            },
                            label = { Text("${mName.substringBefore(" (")} (${rho.toInt()} kg/m³)") }
                        )
                    }
                }
                EnteredLengthEditor(
                    label = tr("Nominal Wall Thickness (t)", "سماكة الجدار الاسمية (t)"),
                    current = wall.wallThickness ?: EnteredLength(8.0, LengthUnit.MILLIMETER),
                    onUpdate = { vm.updateWorkingTank(tank.copy(wallMaterial = wall.copy(wallThickness = it))) }
                )
                var matDensText by remember(wall.materialDensity) {
                    mutableStateOf(NumberFormatters.formatInvariant(wall.materialDensity?.value ?: 7850.0, 1))
                }
                QuantityWithUnitField(
                    label = tr("Shell Material Density", "كثافة معدن الجدار"),
                    rawText = matDensText,
                    onRawTextChange = { raw ->
                        matDensText = raw
                        NumberFormatters.parseFlexibleDouble(raw)?.let { d ->
                            vm.updateWorkingTank(
                                tank.copy(
                                    wallMaterial = wall.copy(
                                        materialDensity = EnteredDensity(d, wall.materialDensity?.unit ?: DensityUnit.KG_PER_CUBIC_METER)
                                    )
                                )
                            )
                        }
                    },
                    selectedUnit = wall.materialDensity?.unit ?: DensityUnit.KG_PER_CUBIC_METER,
                    availableUnits = DensityUnit.entries,
                    unitSymbolProvider = { it.symbolEn },
                    onUnitSelected = { u ->
                        val cur = (wall.materialDensity ?: EnteredDensity(7850.0, DensityUnit.KG_PER_CUBIC_METER)).toCanonical().inUnit(u)
                        vm.updateWorkingTank(tank.copy(wallMaterial = wall.copy(materialDensity = EnteredDensity(cur, u))))
                    }
                )
            }
        }

        item {
            EngineeringSectionCard(
                title = tr("Stored Liquid & Unpumpable Dead Volume", "السائل المخزن والحجم الميت غير القابل للسحب"),
                subtitle = tr("Dead heel is kept strictly distinct from geometric zero", "يُفصل الحجم المتبقي في القاع بوضوح عن الصفر الهندسي"),
                icon = GamalIcons.FluidDrop,
                accentColor = sem.accentEmerald
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    fluidPresets.forEach { (fName, rho, _) ->
                        FilterChip(
                            selected = fluid.fluidName == fName,
                            onClick = {
                                vm.updateWorkingTank(
                                    tank.copy(
                                        fluid = fluid.copy(
                                            fluidName = fName,
                                            fluidDensity = EnteredDensity(rho, DensityUnit.KG_PER_CUBIC_METER)
                                        )
                                    )
                                )
                            },
                            label = { Text("$fName ($rho kg/m³)") }
                        )
                    }
                }

                // Quick Ambient Temperature Density Compensation Helper
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                GamalInteractiveIcon(
                                    icon = GamalIcons.ThermometerRho,
                                    selected = showThermalRhoHelper,
                                    tint = MaterialTheme.colorScheme.primary,
                                    size = 19.dp
                                )
                                Text(
                                    tr("Thermal Density Estimate ρ(T)", "تقدير الكثافة عند حرارة التشغيل ρ(T)"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TextButton(onClick = { showThermalRhoHelper = !showThermalRhoHelper }) {
                                Text(if (showThermalRhoHelper) tr("Hide", "إخفاء") else tr("Expand", "فتح الحاسبة"))
                            }
                        }
                        if (showThermalRhoHelper) {
                            val matchedBeta = fluidPresets.find { it.first == fluid.fluidName }?.third ?: 0.00083
                            val baseRho = (fluid.fluidDensity ?: EnteredDensity(840.0, DensityUnit.KG_PER_CUBIC_METER))
                                .toCanonical().kgPerCubicMeter
                            val tObs = NumberFormatters.parseFlexibleDouble(sampleTempC) ?: 20.0
                            val estRho = (baseRho * (1.0 - matchedBeta * (tObs - 20.0))).coerceAtLeast(100.0)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = sampleTempC,
                                    onValueChange = { sampleTempC = it },
                                    label = { Text(tr("Liquid Temp (°C)", "حرارة السائل (°C)")) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                FilledTonalButton(
                                    onClick = {
                                        val inCurUnit = Density(estRho).inUnit(fluid.fluidDensity?.unit ?: DensityUnit.KG_PER_CUBIC_METER)
                                        vm.updateWorkingTank(
                                            tank.copy(
                                                fluid = fluid.copy(
                                                    fluidDensity = EnteredDensity(inCurUnit, fluid.fluidDensity?.unit ?: DensityUnit.KG_PER_CUBIC_METER)
                                                )
                                            )
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    LtrNumericText(
                                        text = "→ ${NumberFormatters.formatInvariant(estRho, 1)} kg/m³",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                    }
                }
                var fluidDensText by remember(fluid.fluidDensity) {
                    mutableStateOf(NumberFormatters.formatInvariant(fluid.fluidDensity?.value ?: 840.0, 2))
                }
                QuantityWithUnitField(
                    label = tr("Liquid Reference Density", "كثافة السائل المرجعية"),
                    rawText = fluidDensText,
                    onRawTextChange = { raw ->
                        fluidDensText = raw
                        NumberFormatters.parseFlexibleDouble(raw)?.let { d ->
                            vm.updateWorkingTank(
                                tank.copy(
                                    fluid = fluid.copy(
                                        fluidDensity = EnteredDensity(d, fluid.fluidDensity?.unit ?: DensityUnit.KG_PER_CUBIC_METER)
                                    )
                                )
                            )
                        }
                    },
                    selectedUnit = fluid.fluidDensity?.unit ?: DensityUnit.KG_PER_CUBIC_METER,
                    availableUnits = DensityUnit.entries,
                    unitSymbolProvider = { it.symbolEn },
                    onUnitSelected = { u ->
                        val cur = (fluid.fluidDensity ?: EnteredDensity(840.0, DensityUnit.KG_PER_CUBIC_METER)).toCanonical().inUnit(u)
                        vm.updateWorkingTank(tank.copy(fluid = fluid.copy(fluidDensity = EnteredDensity(cur, u))))
                    },
                    supportingHint = tr("Explicit physical density unit — never ambiguous relative density.", "وحدة كثافة فيزيائية صريحة لمنع التباس الوزن النوعي.")
                )

                var deadText by remember(tank.residual.deadVolume.unit) {
                    mutableStateOf(NumberFormatters.formatInvariant(tank.residual.deadVolume.value, 2))
                }
                QuantityWithUnitField(
                    label = tr("Unpumpable Residual / Dead Volume", "الحجم الميت غير القابل للسحب"),
                    rawText = deadText,
                    onRawTextChange = { raw ->
                        deadText = raw
                        NumberFormatters.parseFlexibleDouble(raw)?.let { v ->
                            vm.updateWorkingTank(tank.copy(residual = ResidualVolumeSpec(EnteredVolume(v, tank.residual.deadVolume.unit))))
                        }
                    },
                    selectedUnit = tank.residual.deadVolume.unit,
                    availableUnits = VolumeUnit.entries,
                    unitSymbolProvider = { it.symbolEn },
                    onUnitSelected = { u ->
                        val cur = tank.residual.deadVolume.toCanonical().inUnit(u)
                        vm.updateWorkingTank(tank.copy(residual = ResidualVolumeSpec(EnteredVolume(cur, u))))
                    }
                )
            }
        }

        item {
            Button(
                onClick = {
                    vm.persistWorkingTankRevision("Updated shell material & fluid")
                    vm.navigateTo(GamalScreen.CALCULATION_WORKSPACE)
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp)
            ) {
                Text(tr("Save Material & Fluid Settings", "حفظ إعدادات المادة والسائل"), fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ============================================================================
// SCREEN 11: Interactive 3D OpenGL ES 2.0 Studio + 2D Blueprint Cockpit
// ============================================================================
@Composable
fun Tank3DViewerScreen(
    vm: GamalMainViewModel,
    state: AppUiState,
    prefs: UserPreferences
) {
    val tank = state.workingTank
    val spec = tank.geometry
    val snap = state.latestSnapshot

    if (spec is TankGeometrySpec.PlannedUnsupported) {
        Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            Text(tr("3D visualization is disabled for unimplemented roadmap geometries.", "العرض ثلاثي الأبعاد غير متاح لأشكال خارطة الطريق غير المنفذة."))
        }
        return
    }

    val wallT = tank.wallMaterial.wallThickness?.toCanonical()?.meters ?: 0.0
    val assembly = remember(spec, wallT) { CanonicalGeometryBuilder.buildInternalAssembly(spec, wallT) }
    val span = assembly.totalVerticalSpan.coerceAtLeast(1e-4)
    val currentLevelMeters = (snap?.evaluatedGeometricLevelMeters ?: (span * 0.5)).coerceIn(0.0, span)

    val scene3D = remember(assembly, currentLevelMeters, tank.sensor) {
        val sOrig = if (tank.sensor.enabled) Point3D(
            tank.sensor.positionX.toCanonical().meters,
            tank.sensor.positionY.toCanonical().meters,
            tank.sensor.positionZ.toCanonical().meters
        ) else null
        val sEnd = sOrig?.let { Point3D(it.x, it.y + span, it.z) }
        TankVisualizationModelGenerator.generate3DScene(
            assembly = assembly,
            liquidHeightMeters = currentLevelMeters,
            sensorLocalOrigin = sOrig,
            sensorLocalEnd = sEnd
        )
    }
    val diag2D = remember(assembly, currentLevelMeters, tank.sensor) {
        val sOrig = if (tank.sensor.enabled) Point3D(
            tank.sensor.positionX.toCanonical().meters,
            tank.sensor.positionY.toCanonical().meters,
            tank.sensor.positionZ.toCanonical().meters
        ) else null
        val sEnd = sOrig?.let { Point3D(it.x, it.y + span, it.z) }
        TankVisualizationModelGenerator.generate2DDiagram(assembly, currentLevelMeters, sOrig, sEnd)
    }

    fun onScrubFraction(frac: Float) {
        val newMeters = span * frac.coerceIn(0f, 1f).toDouble()
        val inEnteredUnit = Length(newMeters).inUnit(state.enteredLevelUnit)
        vm.updateCalculationInputs(
            mode = CalculationMode.VOLUME_FROM_LEVEL,
            levelText = NumberFormatters.formatInvariant(inEnteredUnit, 4)
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Tank3DOrFallbackViewport(
                scene3D = scene3D,
                fallback2D = diag2D,
                force2DFallback = prefs.prefer2DViewerFallback,
                onInteractiveLevelFractionChanged = { onScrubFraction(it) }
            )
        }

        item {
            val lvlDisp = NumberFormatters.formatInvariant(Length(currentLevelMeters).inUnit(state.displayLengthUnit), prefs.decimalPrecision)
            val volDisp = snap?.partialGeometricVolumeM3?.let {
                NumberFormatters.formatInvariant(Volume(it).inUnit(state.displayVolumeUnit), prefs.decimalPrecision)
            } ?: "—"
            val ullDisp = snap?.ullageVolumeM3?.let {
                NumberFormatters.formatInvariant(Volume(it).inUnit(state.displayVolumeUnit), prefs.decimalPrecision)
            } ?: "—"
            val wetDisp = snap?.wettedSurfaceAreaM2?.let {
                NumberFormatters.formatInvariant(Area(it).inUnit(state.displayAreaUnit), prefs.decimalPrecision)
            } ?: "—"

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    EngineeringMetricTile(
                        label = tr("Liquid Level (h)", "منسوب السائل (h)"),
                        valueText = lvlDisp,
                        unitSymbol = state.displayLengthUnit.symbolEn,
                        icon = GamalIcons.RulerDimension,
                        modifier = Modifier.weight(1f)
                    )
                    EngineeringMetricTile(
                        label = tr("Liquid Volume (V)", "حجم السائل (V)"),
                        valueText = volDisp,
                        unitSymbol = state.displayVolumeUnit.symbolEn,
                        icon = GamalIcons.FluidDrop,
                        highlight = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    EngineeringMetricTile(
                        label = tr("Ullage Space", "الفراغ المتبقي"),
                        valueText = ullDisp,
                        unitSymbol = state.displayVolumeUnit.symbolEn,
                        modifier = Modifier.weight(1f)
                    )
                    EngineeringMetricTile(
                        label = tr("Wetted Area", "المساحة المبللة"),
                        valueText = wetDisp,
                        unitSymbol = state.displayAreaUnit.symbolEn,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
