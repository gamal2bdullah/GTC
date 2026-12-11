package com.gamaltankcalc.android

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.gamaltankcalc.core.common.*
import com.gamaltankcalc.core.database.*
import com.gamaltankcalc.core.engine.*
import com.gamaltankcalc.core.geometry.*
import com.gamaltankcalc.core.reporting.*
import com.gamaltankcalc.core.units.*
import com.gamaltankcalc.data.repositories.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

// ============================================================================
// P0-01 / P0-02 / P0-03 — New Domain Types for V4.1 Calculation Workspace
// ============================================================================

/**
 * Editable calculation inputs maintained as a strict working draft, separate from
 * [livePreviewSnapshot] (debounced preview) and [persistedSnapshot] (immutable record).
 */
data class CalculationInputs(
    val calcMode: CalculationMode = CalculationMode.VOLUME_FROM_LEVEL,
    val enteredLevelText: String = "1.20",
    val enteredLevelUnit: LengthUnit = LengthUnit.METER,
    val levelIsSensorReading: Boolean = false,
    val enteredTargetVolumeText: String = "15000",
    val enteredTargetVolumeUnit: VolumeUnit = VolumeUnit.LITER,
    val tableStepText: String = "0.10",
    val tableStepUnit: LengthUnit = LengthUnit.METER,
    val displayVolumeUnit: VolumeUnit = VolumeUnit.LITER,
    val displayLengthUnit: LengthUnit = LengthUnit.METER,
    val displayAreaUnit: AreaUnit = AreaUnit.SQUARE_METER,
    val displayMassUnit: MassUnit = MassUnit.KILOGRAM
)

/**
 * True isolated 3-step wizard draft state (P0-02).
 * step = 1..3 with per-step validation, saveDraft, unsaved exit confirmation,
 * and Expert Setup bypass.
 */
data class WizardDraftState(
    val step: Int = 1,
    val step1Valid: Boolean = false,
    val step2Valid: Boolean = false,
    val step3Valid: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val expertSetupBypassed: Boolean = false
) {
    val isComplete: Boolean get() = step1Valid && step2Valid && step3Valid
    val canAdvance: Boolean get() = when (step) {
        1 -> step1Valid
        2 -> step2Valid
        3 -> true
        else -> false
    }
}

/**
 * Archive undo record (P0-03). Captures enough to restore an archived entity.
 */
data class ArchivalUndoRecord(
    val entityType: String, // "PROJECT" | "TANK" | "SNAPSHOT"
    val entityId: String,
    val entityName: String,
    val projectId: String?,
    val archivedAtEpochMs: Long
)

// ============================================================================
// Screen enum + AppUiState (expanded for P0-01/P0-02/P0-03)
// ============================================================================

enum class GamalScreen {
    ONBOARDING,
    DASHBOARD,
    PROJECTS,
    PROJECT_DETAIL,
    TANKS,
    GEOMETRY_SELECT,
    TANK_WIZARD,
    DIMENSION_EDITOR,
    SENSOR_DATUM_SETUP,
    MATERIAL_FLUID_SETUP,
    VIEWER_3D,
    CALCULATION_WORKSPACE,
    RESULTS_OVERVIEW,
    CAPACITY_TABLE_GRAPH,
    CALIBRATION_JOB,
    REPORT_BUILDER,
    HISTORY_COMPARE,
    SETTINGS_HELP
}

data class AppUiState(
    val currentScreen: GamalScreen = GamalScreen.DASHBOARD,
    val backStack: List<GamalScreen> = emptyList(),
    val selectedProjectId: String? = null,
    val workingTank: TankDefinition = createDefaultWorkingTank("proj-demo-aden", UnitSystem.METRIC_SI),
    // P0-01: Strict separation of draft / live preview / immutable persisted snapshot
    val workingDraft: CalculationInputs = CalculationInputs(),
    val livePreviewSnapshot: CalculationSnapshot? = null,
    val persistedSnapshot: CalculationSnapshot? = null,
    val evalState: WorkspaceEvalState = WorkspaceEvalState.IDLE,
    // P0-03: Arbitrary 2-snapshot history comparison
    val compareLeftSnapshotId: String? = null,
    val compareRightSnapshotId: String? = null,
    // P0-02: 3-step wizard draft state
    val wizardDraftState: WizardDraftState = WizardDraftState(),
    // Existing fields retained
    val calcMode: CalculationMode = CalculationMode.VOLUME_FROM_LEVEL,
    val enteredLevelText: String = "1.20",
    val enteredLevelUnit: LengthUnit = LengthUnit.METER,
    val levelIsSensorReading: Boolean = false,
    val enteredTargetVolumeText: String = "15000",
    val enteredTargetVolumeUnit: VolumeUnit = VolumeUnit.LITER,
    val tableStepText: String = "0.10",
    val tableStepUnit: LengthUnit = LengthUnit.METER,
    val latestSnapshot: CalculationSnapshot? = null,
    val isCalculating: Boolean = false,
    // Calibration job draft
    val calibrationJobDraft: CalibrationJobSpec = defaultCalibrationDraft("proj-demo-aden", "tank-demo-tk101"),
    val latestCalibrationResult: CalibrationEvaluationResult? = null,
    // Report builder state
    val reportFormat: ReportFormat = ReportFormat.PDF,
    val reportTitle: String = "Tank Engineering Capacity Report",
    val reportPreparedBy: String = "",
    val reportSections: Set<ReportSection> = ReportSection.entries.toSet(),
    val reportFullTable: Boolean = true,
    val latestExportedOutcome: ExportedArtifactOutcome? = null,
    // Package import/export & history comparison
    val pendingExportProjectId: String? = null,
    val pendingImportPreview: PackageImportPreview? = null,
    val rerunComparison: Pair<CalculationSnapshot, CalculationSnapshot>? = null,
    val revisionDiffs: List<RevisionDiffLine> = emptyList(),
    val statusBannerMessage: BilingualText? = null,
    // P0-03: Archive undo support
    val lastArchivedItem: ArchivalUndoRecord? = null
) {
    // Transient convenience: latest usable result = persisted > livePreview > latest
    val latestUsableSnapshot: CalculationSnapshot?
        get() = persistedSnapshot ?: livePreviewSnapshot ?: latestSnapshot

    // Display-unit projections of the working draft (single source of truth = workingDraft)
    val displayVolumeUnit: VolumeUnit get() = workingDraft.displayVolumeUnit
    val displayLengthUnit: LengthUnit get() = workingDraft.displayLengthUnit
    val displayAreaUnit: AreaUnit get() = workingDraft.displayAreaUnit
    val displayMassUnit: MassUnit get() = workingDraft.displayMassUnit
}

fun createDefaultWorkingTank(projectId: String, unitSystem: UnitSystem): TankDefinition {
    val lenUnit = if (unitSystem == UnitSystem.METRIC_SI) LengthUnit.METER else LengthUnit.INCH
    val spec = GeometryCatalogue.byFamily(TankGeometryFamilyId.CYLINDER_WITH_END_CAPS).defaultSpecFactory(lenUnit)
    return TankDefinition(
        id = "tank-" + UUID.randomUUID().toString().take(8),
        projectId = projectId,
        name = "Horizontal Process Tank",
        tagNumber = "TK-NEW",
        geometry = spec
    )
}

fun defaultCalibrationDraft(projectId: String, tankId: String): CalibrationJobSpec = CalibrationJobSpec(
    jobId = "cal-" + UUID.randomUUID().toString().take(8),
    projectId = projectId,
    tankId = tankId,
    methodId = CalibrationMethodId.VERTICAL_MANUAL_STRAPPING_DRAFT,
    operatorName = "",
    organizationName = "",
    jobDateIso = LocalDate.now().toString(),
    instruments = listOf(
        InstrumentRecord("TAPE-01", "Calibrated Steel Strapping Tape", "SN-2026-01")
    ),
    courses = listOf(
        StrappingCourseObservation(
            courseNumber = 1,
            courseHeight = EnteredLength(1.8, LengthUnit.METER),
            measuredExternalCircumference = EnteredLength(10.08, LengthUnit.METER),
            plateThickness = EnteredLength(10.0, LengthUnit.MILLIMETER)
        ),
        StrappingCourseObservation(
            courseNumber = 2,
            courseHeight = EnteredLength(1.8, LengthUnit.METER),
            measuredExternalCircumference = EnteredLength(10.07, LengthUnit.METER),
            plateThickness = EnteredLength(8.0, LengthUnit.MILLIMETER)
        )
    )
)

class GamalMainViewModel(
    val repository: GamalWorkspaceRepository,
    val preferencesStore: UserPreferencesStore
) : ViewModel() {

    // ------------------------------------------------------------------------
    // P0-01: Monotonic calculation request ID + cancellable job + debounce
    // ------------------------------------------------------------------------
    private val _calcRequestId = AtomicLong(0L)
    val calcRequestId: Long get() = _calcRequestId.get()
    private var calcJob: Job? = null
    private var calcDebounceJob: Job? = null

    private val DEBOUNCE_MS: Long = 260L

    /**
     * P0-01: The very first evaluation must be synchronous-feeling (no 260 ms debounce),
     * otherwise screens mount against a null snapshot. After that, every keystroke is debounced.
     */
    private var hasProducedFirstSnapshot = false

    private val _optimisticPrefs = MutableStateFlow<UserPreferences?>(null)
    val preferences: StateFlow<UserPreferences> = combine(
        preferencesStore.preferencesFlow,
        _optimisticPrefs
    ) { disk, optimistic ->
        optimistic ?: disk
    }.stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences(onboardingCompleted = true))

    val projects: StateFlow<List<ProjectEntity>> = repository.observeProjects(includeArchived = true)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allActiveTanks: StateFlow<List<Pair<TankEntity, TankDefinition>>> = repository.observeAllActiveTanks()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allSnapshots: StateFlow<List<Pair<CalculationSnapshotEntity, CalculationSnapshot>>> = repository.observeAllSnapshots()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val exportedReports: StateFlow<List<ExportedReportEntity>> = repository.observeExportedReports()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _uiState = MutableStateFlow(AppUiState())
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    val activeTankRevisions: StateFlow<List<Pair<TankRevisionEntity, TankDefinition>>> = _uiState
        .map { it.workingTank.id }
        .distinctUntilChanged()
        .flatMapLatest { repository.observeTankRevisions(it) }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    init {
        viewModelScope.launch {
            repository.ensureDemoWorkspaceIfEmpty()
            val prefs = _optimisticPrefs.value ?: preferencesStore.preferencesFlow.first()
            if (!prefs.onboardingCompleted && _optimisticPrefs.value?.onboardingCompleted != true) {
                _uiState.update { it.copy(currentScreen = GamalScreen.ONBOARDING) }
            }
            val tanks = repository.observeAllActiveTanks().first()
            if (tanks.isNotEmpty()) {
                val firstTank = tanks.first().second
                _uiState.update {
                    it.copy(
                        selectedProjectId = firstTank.projectId,
                        workingTank = firstTank,
                        workingDraft = CalculationInputs(
                            enteredLevelUnit = prefs.defaultLengthUnit,
                            tableStepUnit = prefs.defaultLengthUnit,
                            displayLengthUnit = prefs.defaultLengthUnit,
                            displayVolumeUnit = prefs.defaultVolumeUnit
                        )
                    )
                }
            }
            recalculateCurrentWorkingTank(saveImmutableRecord = false, immediate = false)
        }
    }

    // ------------------------------------------------------------------------
    // Navigation
    // ------------------------------------------------------------------------
    fun navigateTo(screen: GamalScreen, clearBackStack: Boolean = false) {
        // P0-02: unsaved exit confirmation hook — screens can check wizardDraftState.hasUnsavedChanges
        _uiState.update { cur ->
            if (cur.currentScreen == screen) cur
            else cur.copy(
                currentScreen = screen,
                backStack = if (clearBackStack) emptyList() else (cur.backStack + cur.currentScreen).takeLast(16),
                statusBannerMessage = null
            )
        }
    }

    fun navigateBack(): Boolean {
        val stack = _uiState.value.backStack
        if (stack.isEmpty()) return false
        _uiState.update {
            it.copy(
                currentScreen = stack.last(),
                backStack = stack.dropLast(1),
                statusBannerMessage = null
            )
        }
        return true
    }

    // ------------------------------------------------------------------------
    // Preferences
    // ------------------------------------------------------------------------
    fun setLanguage(language: AppLanguage) {
        _optimisticPrefs.update { (it ?: preferences.value).copy(language = language) }
        viewModelScope.launch {
            preferencesStore.setLanguage(language)
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        _optimisticPrefs.update { (it ?: preferences.value).copy(themeMode = mode) }
        viewModelScope.launch {
            preferencesStore.setThemeMode(mode)
        }
    }

    fun cycleThemeMode() {
        val cur = (_optimisticPrefs.value ?: preferences.value).themeMode
        val next = when (cur) {
            AppThemeMode.SYSTEM -> AppThemeMode.LIGHT
            AppThemeMode.LIGHT -> AppThemeMode.DARK
            AppThemeMode.DARK -> AppThemeMode.FIELD_DAY
            AppThemeMode.FIELD_DAY -> AppThemeMode.FIELD_HIGH_CONTRAST
            AppThemeMode.FIELD_HIGH_CONTRAST -> AppThemeMode.LIGHT
        }
        setThemeMode(next)
    }

    fun setUnitSystem(sys: UnitSystem) {
        _optimisticPrefs.update { (it ?: preferences.value).copy(unitSystem = sys) }
        val du = ReportDisplayUnits.fromSystem(sys)
        setDisplayUnits(du.volumeUnit, du.lengthUnit, du.areaUnit, du.massUnit)
        viewModelScope.launch {
            preferencesStore.setUnitSystem(sys)
        }
    }

    fun setDecimalPrecision(decimals: Int) {
        val d = decimals.coerceIn(1, 6)
        _optimisticPrefs.update { (it ?: preferences.value).copy(decimalPrecision = d) }
        viewModelScope.launch {
            preferencesStore.setDecimalPrecision(d)
        }
    }

    fun setPrefer2DFallback(prefer2D: Boolean) {
        _optimisticPrefs.update { (it ?: preferences.value).copy(prefer2DViewerFallback = prefer2D) }
        viewModelScope.launch {
            preferencesStore.setPrefer2DFallback(prefer2D)
        }
    }

    fun dismissStatusBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun completeOnboarding(language: AppLanguage, unitSystem: UnitSystem, themeMode: AppThemeMode) {
        _optimisticPrefs.update {
            (it ?: preferences.value).copy(
                onboardingCompleted = true,
                language = language,
                unitSystem = unitSystem,
                themeMode = themeMode
            )
        }
        val defUnits = ReportDisplayUnits.fromSystem(unitSystem)
        _uiState.update {
            it.copy(
                currentScreen = GamalScreen.DASHBOARD,
                backStack = emptyList(),
                workingDraft = it.workingDraft.copy(
                    displayLengthUnit = defUnits.lengthUnit,
                    displayVolumeUnit = defUnits.volumeUnit,
                    displayAreaUnit = defUnits.areaUnit,
                    displayMassUnit = defUnits.massUnit
                )
            )
        }
        viewModelScope.launch {
            preferencesStore.completeOnboarding(language, unitSystem, themeMode)
            recalculateCurrentWorkingTank(false)
        }
    }

    // ------------------------------------------------------------------------
    // Project Actions
    // ------------------------------------------------------------------------
    fun selectProject(projectId: String, openDetail: Boolean = true) {
        _uiState.update { it.copy(selectedProjectId = projectId) }
        if (openDetail) navigateTo(GamalScreen.PROJECT_DETAIL)
    }

    fun createOrUpdateProject(
        id: String?,
        name: String,
        client: String,
        site: String,
        unitSystem: UnitSystem,
        notes: String
    ) {
        viewModelScope.launch {
            val saved = if (id != null) {
                repository.saveProject(id, name, client, site, unitSystem, notes)
            } else {
                repository.saveProject(name = name, clientOrOwner = client, siteOrLocation = site, preferredUnitSystem = unitSystem, notes = notes)
            }
            _uiState.update {
                it.copy(
                    selectedProjectId = saved.id,
                    statusBannerMessage = BilingualText("Project '${saved.name}' saved locally.", "تم حفظ المشروع '${saved.name}' محلياً.")
                )
            }
        }
    }

    fun duplicateProject(projectId: String) {
        viewModelScope.launch {
            repository.duplicateProject(projectId)
        }
    }

    fun archiveProject(projectId: String, archived: Boolean) {
        viewModelScope.launch {
            val proj = repository.getProject(projectId)
            val name = proj?.name ?: projectId
            repository.archiveProject(projectId, archived)
            if (archived) {
                // P0-03: capture undo record
                _uiState.update {
                    it.copy(
                        lastArchivedItem = ArchivalUndoRecord(
                            entityType = "PROJECT",
                            entityId = projectId,
                            entityName = name,
                            projectId = projectId,
                            archivedAtEpochMs = System.currentTimeMillis()
                        )
                    )
                }
            }
            if (_uiState.value.selectedProjectId == projectId) {
                _uiState.update { it.copy(selectedProjectId = projects.value.firstOrNull()?.id) }
            }
        }
    }

    /** P0-03: Undo the most recent archive operation. */
    fun undoLastArchive() {
        val record = _uiState.value.lastArchivedItem ?: return
        viewModelScope.launch {
            when (record.entityType) {
                "PROJECT" -> repository.archiveProject(record.entityId, false)
                "TANK" -> {
                    // Tanks don't have an archive column in this schema; mark via revision note
                    // kept as a no-op placeholder for future tank archival support
                }
                "SNAPSHOT" -> {
                    // Snapshots are immutable; undo not applicable
                }
            }
            _uiState.update { it.copy(lastArchivedItem = null) }
            _uiState.update {
                it.copy(statusBannerMessage = BilingualText(
                    "Archive undone for '${record.entityName}'.",
                    "تم التراجع عن الأرشفة لـ '${record.entityName}'."
                ))
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            // P0-03: cascade delete counts before deletion
            val tankCount = repository.observeAllActiveTanks().first()
                .count { it.first.projectId == projectId }
            val snapshotCount = repository.observeAllSnapshots().first()
                .count { it.first.projectId == projectId }
            repository.deleteProject(projectId)
            _uiState.update {
                it.copy(
                    statusBannerMessage = BilingualText(
                        "Project deleted (cascaded: $tankCount tanks, $snapshotCount snapshots).",
                        "تم حذف المشروع (ت اعتماد: $tankCount خزان، $snapshotCount لقطات)."
                    )
                )
            }
            if (_uiState.value.selectedProjectId == projectId) {
                _uiState.update { it.copy(selectedProjectId = projects.value.firstOrNull()?.id) }
            }
        }
    }

    // ------------------------------------------------------------------------
    // Tank Selection, Wizard, Editing & Persistence
    // ------------------------------------------------------------------------
    fun loadTankIntoWorkspace(tank: TankDefinition, destination: GamalScreen = GamalScreen.CALCULATION_WORKSPACE) {
        _uiState.update {
            it.copy(
                selectedProjectId = tank.projectId,
                workingTank = tank,
                workingDraft = CalculationInputs(
                    calcMode = it.calcMode,
                    enteredLevelText = it.enteredLevelText,
                    enteredLevelUnit = it.enteredLevelUnit,
                    levelIsSensorReading = it.levelIsSensorReading,
                    enteredTargetVolumeText = it.enteredTargetVolumeText,
                    enteredTargetVolumeUnit = it.enteredTargetVolumeUnit,
                    tableStepText = it.tableStepText,
                    tableStepUnit = it.tableStepUnit,
                    displayVolumeUnit = it.displayVolumeUnit,
                    displayLengthUnit = it.displayLengthUnit,
                    displayAreaUnit = it.displayAreaUnit,
                    displayMassUnit = it.displayMassUnit
                ),
                calibrationJobDraft = it.calibrationJobDraft.copy(projectId = tank.projectId, tankId = tank.id),
                reportTitle = "${tank.tagNumber.ifBlank { tank.name }} Capacity Report"
            )
        }
        recalculateCurrentWorkingTank(false)
        navigateTo(destination)
    }

    fun startNewTankWizard(forProjectId: String? = null) {
        val targetProj = forProjectId
            ?: _uiState.value.selectedProjectId
            ?: projects.value.firstOrNull()?.id
            ?: "proj-demo-aden"
        val draft = createDefaultWorkingTank(targetProj, preferences.value.unitSystem)
        _uiState.update { it.copy(
            selectedProjectId = targetProj,
            workingTank = draft,
            wizardDraftState = WizardDraftState(step = 1, hasUnsavedChanges = false)
        )}
        recalculateCurrentWorkingTank(false)
        navigateTo(GamalScreen.TANK_WIZARD)
    }

    /** P0-02: Save wizard draft state at current step. */
    fun saveWizardDraft() {
        val cur = _uiState.value
        _uiState.update {
            it.copy(
                wizardDraftState = cur.wizardDraftState.copy(hasUnsavedChanges = false)
            )
        }
        _uiState.update {
            it.copy(statusBannerMessage = BilingualText(
                "Wizard draft saved at step ${cur.wizardDraftState.step}.",
                "تم حفظ مسودة معالج الخزان في الخطوة ${cur.wizardDraftState.step}."
            ))
        }
    }

    /** P0-02: Validate current wizard step and advance if valid. */
    fun validateAndAdvanceWizardStep() {
        val cur = _uiState.value
        val wiz = cur.wizardDraftState
        val nextValid = when (wiz.step) {
            1 -> true // Step 1: tank selection always valid if tank loaded
            2 -> wiz.step1Valid && cur.workingTank.geometry.familyId.maturity != FeatureMaturityStatus.UNSUPPORTED
            3 -> wiz.step2Valid
            else -> false
        }
        if (nextValid && wiz.step < 3) {
            _uiState.update {
                it.copy(wizardDraftState = wiz.copy(step = wiz.step + 1, hasUnsavedChanges = true))
            }
        }
    }

    /** P0-02: Mark current wizard step valid/invalid. */
    fun setWizardStepValid(step: Int, valid: Boolean) {
        val cur = _uiState.value
        val wiz = cur.wizardDraftState
        val updated = when (step) {
            1 -> wiz.copy(step1Valid = valid, hasUnsavedChanges = true)
            2 -> wiz.copy(step2Valid = valid, hasUnsavedChanges = true)
            3 -> wiz.copy(step3Valid = valid, hasUnsavedChanges = true)
            else -> wiz
        }
        _uiState.update { it.copy(wizardDraftState = updated) }
    }

    /** P0-02: Bypass wizard via Expert Setup (go straight to calculation workspace). */
    fun bypassWizardToExpertSetup() {
        val cur = _uiState.value
        val wiz = cur.wizardDraftState
        _uiState.update {
            it.copy(
                wizardDraftState = wiz.copy(expertSetupBypassed = true, step = 3, hasUnsavedChanges = false)
            )
        }
        navigateTo(GamalScreen.CALCULATION_WORKSPACE)
    }

    fun selectGeometryFamily(familyId: TankGeometryFamilyId) {
        val lenUnit = preferences.value.defaultLengthUnit
        val newSpec = GeometryCatalogue.byFamily(familyId).defaultSpecFactory(lenUnit)
        updateWorkingTank(_uiState.value.workingTank.copy(geometry = newSpec))
    }

    fun updateWorkingTank(updated: TankDefinition) {
        _uiState.update { it.copy(workingTank = updated) }
        recalculateCurrentWorkingTank(false)
    }

    fun persistWorkingTankRevision(changeNote: String = "Saved engineering parameters") {
        viewModelScope.launch {
            val tank = _uiState.value.workingTank
            val projExists = repository.getProject(tank.projectId) != null
            val effectiveProjId = if (projExists) {
                tank.projectId
            } else {
                repository.saveProject(
                    name = "Default Engineering Project",
                    clientOrOwner = "",
                    siteOrLocation = "",
                    preferredUnitSystem = preferences.value.unitSystem,
                    notes = ""
                ).id
            }
            val savedEntity = repository.saveTankWithRevision(tank.copy(projectId = effectiveProjId), changeNote)
            val reloaded = repository.getTank(savedEntity.id)?.second ?: tank
            _uiState.update {
                it.copy(
                    workingTank = reloaded,
                    statusBannerMessage = BilingualText(
                        "Saved '${reloaded.name}' (Revision r${savedEntity.revisionNumber}).",
                        "تم حفظ '${reloaded.name}' (المراجعة r${savedEntity.revisionNumber})."
                    )
                )
            }
            recalculateCurrentWorkingTank(false)
        }
    }

    fun toggleFavoriteTank(tankId: String, favorite: Boolean) {
        viewModelScope.launch { repository.toggleTankFavorite(tankId, favorite) }
    }

    fun duplicateTank(tankId: String) {
        viewModelScope.launch { repository.duplicateTank(tankId) }
    }

    fun deleteTank(tankId: String) {
        viewModelScope.launch {
            // P0-03: cascade delete counts
            val snapshotCount = repository.observeAllSnapshots().first()
                .count { it.first.tankId == tankId }
            repository.deleteTank(tankId)
            _uiState.update {
                it.copy(
                    statusBannerMessage = BilingualText(
                        "Tank deleted (cascaded: $snapshotCount snapshots).",
                        "تم حذف الخزان (ت اعتماد: $snapshotCount لقطات)."
                    )
                )
            }
        }
    }

    fun importLegacyPipeDescription(rawLine: String) {
        val targetProj = _uiState.value.selectedProjectId ?: projects.value.firstOrNull()?.id ?: "proj-demo-aden"
        LegacyTankCalcImporter.parsePipeDelimited(rawLine, targetProj)
            .onSuccess { res ->
                viewModelScope.launch {
                    repository.saveTankWithRevision(res.tankDefinition, "Imported legacy 32-field TankCalc record")
                    loadTankIntoWorkspace(res.tankDefinition, GamalScreen.CALCULATION_WORKSPACE)
                    _uiState.update {
                        it.copy(
                            statusBannerMessage = BilingualText(
                                "Imported legacy tank '${res.tankDefinition.name}' (${res.migrationNotes.size} migration notes).",
                                "تم استيراد الخزان القديم '${res.tankDefinition.name}' بنجاح."
                            )
                        )
                    }
                }
            }
            .onFailure { err ->
                _uiState.update {
                    it.copy(
                        statusBannerMessage = BilingualText(
                            "Legacy import failed: ${err.message}",
                            "تعذر استيراد النص القديم: ${err.message}"
                        )
                    )
                }
            }
    }

    // ========================================================================
    // P0-01: Calculation Workspace & Immutable Snapshot Recording
    // ========================================================================

    /**
     * Update only the display units for presented results. These live on [CalculationInputs]
     * (single source of truth) and do not require a recalculation — units are presentation only.
     */
    fun setDisplayUnits(
        volumeUnit: VolumeUnit = _uiState.value.displayVolumeUnit,
        lengthUnit: LengthUnit = _uiState.value.displayLengthUnit,
        areaUnit: AreaUnit = _uiState.value.displayAreaUnit,
        massUnit: MassUnit = _uiState.value.displayMassUnit
    ) {
        _uiState.update {
            it.copy(
                workingDraft = it.workingDraft.copy(
                    displayVolumeUnit = volumeUnit,
                    displayLengthUnit = lengthUnit,
                    displayAreaUnit = areaUnit,
                    displayMassUnit = massUnit
                )
            )
        }
    }

    /**
     * P0-01: Update editable calculation inputs (working draft).
     * Triggers debounced recalculation (260ms) for typing — does NOT execute immediately.
     * Sets evalState to EDITING.
     */
    fun updateCalculationInputs(
        mode: CalculationMode = _uiState.value.calcMode,
        levelText: String = _uiState.value.enteredLevelText,
        levelUnit: LengthUnit = _uiState.value.enteredLevelUnit,
        isSensor: Boolean = _uiState.value.levelIsSensorReading,
        targetVolText: String = _uiState.value.enteredTargetVolumeText,
        targetVolUnit: VolumeUnit = _uiState.value.enteredTargetVolumeUnit,
        stepText: String = _uiState.value.tableStepText,
        stepUnit: LengthUnit = _uiState.value.tableStepUnit
    ) {
        _uiState.update {
            it.copy(
                calcMode = mode,
                enteredLevelText = levelText,
                enteredLevelUnit = levelUnit,
                levelIsSensorReading = isSensor,
                enteredTargetVolumeText = targetVolText,
                enteredTargetVolumeUnit = targetVolUnit,
                tableStepText = stepText,
                tableStepUnit = stepUnit,
                workingDraft = CalculationInputs(
                    calcMode = mode,
                    enteredLevelText = levelText,
                    enteredLevelUnit = levelUnit,
                    levelIsSensorReading = isSensor,
                    enteredTargetVolumeText = targetVolText,
                    enteredTargetVolumeUnit = targetVolUnit,
                    tableStepText = stepText,
                    tableStepUnit = stepUnit,
                    displayVolumeUnit = it.displayVolumeUnit,
                    displayLengthUnit = it.displayLengthUnit,
                    displayAreaUnit = it.displayAreaUnit,
                    displayMassUnit = it.displayMassUnit
                ),
                evalState = WorkspaceEvalState.EDITING
            )
        }
        scheduleDebouncedCalculation()
    }

    /**
     * P0-01: Explicit Calculate / preset / slider release — cancels debounce and
     * executes immediately. Sets evalState to CALCULATING then READY/WARNING/INVALID/FAILED.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun calculateNow() {
        calcDebounceJob?.cancel()
        calcDebounceJob = null
        executeCalculation(immediate = true)
    }

    private fun scheduleDebouncedCalculation() {
        calcDebounceJob?.cancel()
        // First-ever evaluation skips the debounce so the workspace opens with a result.
        if (!hasProducedFirstSnapshot) {
            calcDebounceJob = null
            executeCalculation(immediate = false)
            return
        }
        calcDebounceJob = viewModelScope.launch {
            delay(DEBOUNCE_MS)
            calcDebounceJob = null
            executeCalculation(immediate = false)
        }
    }

    /**
     * P0-01: Internal calculation executor with monotonic request ID and cancellation.
     * Only the latest request's results are committed to UI state.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun executeCalculation(immediate: Boolean) {
        calcJob?.cancel()
        val requestId = _calcRequestId.incrementAndGet()

        calcJob = viewModelScope.launch {
            val s = _uiState.value
            _uiState.update { it.copy(isCalculating = true, evalState = WorkspaceEvalState.CALCULATING) }

            try {
                val parsedLevel = NumberFormatters.parseFlexibleDouble(s.enteredLevelText) ?: -1.0
                val parsedVol = NumberFormatters.parseFlexibleDouble(s.enteredTargetVolumeText) ?: -1.0
                val parsedStep = (NumberFormatters.parseFlexibleDouble(s.tableStepText) ?: 0.1).coerceAtLeast(1e-4)

                val request = CalculationRequest(
                    tank = s.workingTank,
                    mode = s.calcMode,
                    enteredLiquidLevel = EnteredLength(parsedLevel, s.enteredLevelUnit),
                    levelIsSensorReading = s.levelIsSensorReading && s.workingTank.sensor.enabled,
                    enteredTargetVolume = EnteredVolume(parsedVol, s.enteredTargetVolumeUnit),
                    generateCapacityTable = true,
                    tableIncrementLength = EnteredLength(parsedStep, s.tableStepUnit)
                )

                val snapshot = withContext(Dispatchers.Default) {
                    // Check cancellation — if a newer request came in, stop work
                    if (Thread.interrupted()) throw CancellationException()
                    TankCalculationEngine.calculate(request)
                }

                // Only commit if this is still the latest request
                if (requestId == _calcRequestId.get()) {
                    if (immediate) {
                        // Explicit calculate → write to persistedSnapshot (immutable record path)
                        ensureTankPersisted(s.workingTank)
                        val savedEntity = repository.recordImmutableCalculationSnapshot(snapshot)
                        val decoded = repository.decodeSnapshot(savedEntity.snapshotJson)
                        hasProducedFirstSnapshot = true
                        _uiState.update {
                            it.copy(
                                persistedSnapshot = decoded,
                                livePreviewSnapshot = null, // clear preview on explicit persist
                                latestSnapshot = decoded, // keep backward-compat field in sync
                                isCalculating = false,
                                evalState = when {
                                    decoded.status == CalculationStatus.VALIDATED -> WorkspaceEvalState.READY
                                    decoded.status == CalculationStatus.VALID_WITH_WARNINGS -> WorkspaceEvalState.WARNING
                                    decoded.status == CalculationStatus.INVALID_INPUT ||
                                        decoded.status == CalculationStatus.NON_CONVERGENT -> WorkspaceEvalState.INVALID
                                    decoded.status == CalculationStatus.UNSUPPORTED_CONFIGURATION -> WorkspaceEvalState.FAILED
                                    else -> WorkspaceEvalState.STALE
                                },
                                statusBannerMessage = BilingualText(
                                    "Immutable calculation snapshot ${savedEntity.snapshotId} recorded.",
                                    "تم توثيق لقطة الحساب غير القابلة للتعديل (${savedEntity.snapshotId})."
                                )
                            )
                        }
                    } else {
                        // Debounced typing → write to livePreviewSnapshot only
                        hasProducedFirstSnapshot = true
                        _uiState.update {
                            it.copy(
                                livePreviewSnapshot = snapshot,
                                // Unified read surface for presentation: preview is what the
                                // user sees while typing. persistedSnapshot stays untouched.
                                latestSnapshot = snapshot,
                                isCalculating = false,
                                evalState = when {
                                    snapshot.status == CalculationStatus.VALIDATED -> WorkspaceEvalState.READY
                                    snapshot.status == CalculationStatus.VALID_WITH_WARNINGS -> WorkspaceEvalState.WARNING
                                    snapshot.status == CalculationStatus.INVALID_INPUT ||
                                        snapshot.status == CalculationStatus.NON_CONVERGENT -> WorkspaceEvalState.INVALID
                                    snapshot.status == CalculationStatus.UNSUPPORTED_CONFIGURATION -> WorkspaceEvalState.FAILED
                                    else -> WorkspaceEvalState.STALE
                                }
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                // Superseded by a newer request — silently drop
                if (requestId == _calcRequestId.get()) {
                    _uiState.update { it.copy(isCalculating = false, evalState = WorkspaceEvalState.IDLE) }
                }
            } catch (e: Exception) {
                if (requestId == _calcRequestId.get()) {
                    _uiState.update {
                        it.copy(
                            isCalculating = false,
                            evalState = WorkspaceEvalState.FAILED,
                            statusBannerMessage = BilingualText(
                                "Calculation failed: ${e.message}",
                                "فشل الحساب: ${e.message}"
                            )
                        )
                    }
                }
            } finally {
                if (requestId == _calcRequestId.get()) {
                    calcJob = null
                }
            }
        }
    }

    /**
     * Ensures the working tank exists in the DB before recording FK-constrained snapshots.
     */
    private suspend fun ensureTankPersisted(tank: TankDefinition) {
        if (repository.getTank(tank.id) == null) {
            persistWorkingTankRevision("Auto-saved prior to calculation snapshot")
        }
    }

    /** P0-01: Backward-compatible wrapper — recalculates without saving immutable record. */
    fun recalculateCurrentWorkingTank(saveImmutableRecord: Boolean, immediate: Boolean = false) {
        if (saveImmutableRecord) {
            calculateNow()
            return
        }
        if (immediate) {
            calculateNow()
        } else {
            scheduleDebouncedCalculation()
        }
    }

    // ------------------------------------------------------------------------
    // P0-03: History Comparison — Arbitrary 2-Snapshot Selection
    // ------------------------------------------------------------------------

    /** Select the left snapshot for history comparison. */
    fun selectCompareLeftSnapshot(snapshotId: String) {
        _uiState.update { it.copy(compareLeftSnapshotId = snapshotId) }
    }

    /** Select the right snapshot for history comparison. */
    fun selectCompareRightSnapshot(snapshotId: String) {
        _uiState.update { it.copy(compareRightSnapshotId = snapshotId) }
    }

    /** Clear both comparison selections. */
    fun clearComparisonSelection() {
        _uiState.update { it.copy(compareLeftSnapshotId = null, compareRightSnapshotId = null) }
    }

    /**
     * Suspend resolution of the currently selected comparison pair. Kept suspend (never
     * blocking) so it is safe from the main dispatcher and directly testable.
     */
    suspend fun getComparisonSnapshots(): Pair<CalculationSnapshot, CalculationSnapshot>? {
        val state = _uiState.value
        val leftId = state.compareLeftSnapshotId
        val rightId = state.compareRightSnapshotId
        if (leftId == null || rightId == null || leftId == rightId) return null
        val left = repository.getSnapshot(leftId) ?: return null
        val right = repository.getSnapshot(rightId) ?: return null
        return left to right
    }

    /** Publish the selected comparison pair into UI state (non-blocking, main-safe). */
    fun loadComparisonSnapshots() {
        viewModelScope.launch {
            val pair = getComparisonSnapshots()
            _uiState.update { it.copy(rerunComparison = pair) }
        }
    }

    fun rerunHistoricalSnapshot(snapshotId: String) {
        viewModelScope.launch {
            val pair = repository.rerunHistoricalSnapshot(snapshotId)
            if (pair != null) {
                _uiState.update {
                    it.copy(
                        rerunComparison = pair,
                        latestSnapshot = pair.second,
                        statusBannerMessage = BilingualText(
                            "Re-evaluated historical snapshot under engine ${pair.second.engineVersion}.",
                            "تمت إعادة تشغيل اللقطة التاريخية بمحرك ${pair.second.engineVersion}."
                        )
                    )
                }
            }
        }
    }

    fun compareTankRevisions(older: TankDefinition, newer: TankDefinition) {
        _uiState.update { it.copy(revisionDiffs = repository.diffRevisions(older, newer)) }
    }

    // ------------------------------------------------------------------------
    // Bounded Calibration Support Job
    // ------------------------------------------------------------------------
    fun updateCalibrationDraft(spec: CalibrationJobSpec) {
        _uiState.update { it.copy(calibrationJobDraft = spec) }
    }

    fun evaluateAndSaveCalibrationDraft() {
        viewModelScope.launch {
            val s = _uiState.value
            if (repository.getTank(s.workingTank.id) == null) {
                persistWorkingTankRevision("Saved tank for calibration worksheet")
            }
            val spec = s.calibrationJobDraft.copy(
                projectId = s.workingTank.projectId,
                tankId = s.workingTank.id
            )
            val result = repository.evaluateAndSaveCalibrationJob(spec)
            _uiState.update {
                it.copy(
                    latestCalibrationResult = result,
                    statusBannerMessage = BilingualText(
                        "Calibration support worksheet evaluated (${result.status.name}).",
                        "تم تقييم وحفظ مسودة المسح الميداني (${result.status.labelAr})."
                    )
                )
            }
        }
    }

    // ------------------------------------------------------------------------
    // Report Builder & Exports
    // ------------------------------------------------------------------------
    fun updateReportBuilderState(
        format: ReportFormat = _uiState.value.reportFormat,
        title: String = _uiState.value.reportTitle,
        preparedBy: String = _uiState.value.reportPreparedBy,
        sections: Set<ReportSection> = _uiState.value.reportSections,
        fullTable: Boolean = _uiState.value.reportFullTable
    ) {
        _uiState.update {
            it.copy(
                reportFormat = format,
                reportTitle = title,
                reportPreparedBy = preparedBy,
                reportSections = sections,
                reportFullTable = fullTable
            )
        }
    }

    fun exportCurrentReport(onReadyToShare: ((ExportedArtifactOutcome) -> Unit)? = null) {
        viewModelScope.launch {
            val s = _uiState.value
            val snap = s.latestUsableSnapshot ?: return@launch
            if (!snap.status.isUsableResult) {
                _uiState.update {
                    it.copy(
                        statusBannerMessage = BilingualText(
                            "Cannot export report while calculation status is ${snap.status.labelEn}.",
                            "لا يمكن تصدير التقرير عندما تكون حالة الحساب: ${snap.status.labelAr}."
                        )
                    )
                }
                return@launch
            }
            val proj = repository.getProject(snap.request.tank.projectId)
            val cfg = ReportExportConfig(
                reportId = "RPT-" + UUID.randomUUID().toString().take(6).uppercase(),
                reportTitle = s.reportTitle.ifBlank { "${snap.request.tank.name} Engineering Report" },
                projectName = proj?.name ?: "Local Engineering Workspace",
                siteName = proj?.siteOrLocation ?: "",
                clientOrOwner = proj?.clientOrOwner ?: "",
                preparedBy = s.reportPreparedBy.ifBlank { preferences.value.defaultOperatorName },
                generatedIsoTimestamp = Instant.now().toString(),
                format = s.reportFormat,
                language = preferences.value.language,
                units = ReportDisplayUnits(
                    lengthUnit = s.displayLengthUnit,
                    areaUnit = s.displayAreaUnit,
                    volumeUnit = s.displayVolumeUnit,
                    massUnit = s.displayMassUnit
                ),
                decimalPrecision = preferences.value.decimalPrecision,
                sections = s.reportSections,
                fullCapacityTable = s.reportFullTable
            )
            runCatching {
                repository.generateAndSaveReport(snap, cfg)
            }.onSuccess { outcome ->
                _uiState.update {
                    it.copy(
                        latestExportedOutcome = outcome,
                        statusBannerMessage = BilingualText(
                            "Exported ${outcome.primaryFile.name} (SHA-256: ${outcome.entity.sha256Hex.take(12)}…).",
                            "تم تصدير الملف ${outcome.primaryFile.name} بنجاح."
                        )
                    )
                }
                onReadyToShare?.invoke(outcome)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        statusBannerMessage = BilingualText(
                            "Report export error: ${err.message}",
                            "خطأ أثناء تصدير التقرير: ${err.message}"
                        )
                    )
                }
            }
        }
    }

    // ------------------------------------------------------------------------
    // .gtcproj SAF Import & Export
    // ------------------------------------------------------------------------
    fun prepareProjectPackageExport(projectId: String) {
        _uiState.update { it.copy(pendingExportProjectId = projectId) }
    }

    fun exportProjectToUri(context: Context, projectId: String, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        repository.exportProjectPackage(projectId, out)
                    } ?: error("Unable to open output stream for URI")
                }
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        pendingExportProjectId = null,
                        statusBannerMessage = BilingualText(
                            "Exported .gtcproj project package with SHA-256 manifest.",
                            "تم تصدير حزمة المشروع (.gtcproj) مع بيان التحقق SHA-256."
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        pendingExportProjectId = null,
                        statusBannerMessage = BilingualText(
                            "Package export failed: ${err.message}",
                            "فشل تصدير الحزمة: ${err.message}"
                        )
                    )
                }
            }
        }
    }

    fun inspectPackageFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { inp ->
                    repository.inspectPackageForImport(inp)
                } ?: Result.failure(IllegalStateException("Unable to read selected file"))
            }
            result.onSuccess { preview ->
                _uiState.update { it.copy(pendingImportPreview = preview) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        statusBannerMessage = BilingualText(
                            "Package rejected: ${err.message}",
                            "تم رفض ملف الحزمة: ${err.message}"
                        )
                    )
                }
            }
        }
    }

    fun confirmPackageImport(resolution: ImportConflictResolution) {
        val preview = _uiState.value.pendingImportPreview ?: return
        viewModelScope.launch {
            val imported = repository.commitPackageImport(preview, resolution)
            _uiState.update {
                it.copy(
                    pendingImportPreview = null,
                    selectedProjectId = imported.id,
                    statusBannerMessage = BilingualText(
                        "Imported project '${imported.name}' successfully.",
                        "تم استيراد المشروع '${imported.name}' بنجاح."
                    )
                )
            }
            navigateTo(GamalScreen.PROJECT_DETAIL)
        }
    }

    fun dismissImportPreview() {
        _uiState.update { it.copy(pendingImportPreview = null) }
    }

    class Factory(
        private val repository: GamalWorkspaceRepository,
        private val preferencesStore: UserPreferencesStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GamalMainViewModel(repository, preferencesStore) as T
        }
    }
}
