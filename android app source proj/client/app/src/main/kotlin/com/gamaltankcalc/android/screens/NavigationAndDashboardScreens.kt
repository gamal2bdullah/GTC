package com.gamaltankcalc.android.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamaltankcalc.android.*
import com.gamaltankcalc.core.common.*
import com.gamaltankcalc.core.database.*
import com.gamaltankcalc.core.designsystem.*
import com.gamaltankcalc.core.geometry.*
import com.gamaltankcalc.core.units.*
import com.gamaltankcalc.data.repositories.ExportedArtifactOutcome
import com.gamaltankcalc.data.repositories.ImportConflictResolution

private data class TopNavItem(
    val screen: GamalScreen,
    val labelEn: String,
    val labelAr: String,
    val icon: ImageVector
)

private data class TankSubStepItem(
    val stepCode: String,
    val screen: GamalScreen,
    val labelEn: String,
    val labelAr: String,
    val icon: ImageVector
)

private val TankFocusedScreens = setOf(
    GamalScreen.DIMENSION_EDITOR,
    GamalScreen.SENSOR_DATUM_SETUP,
    GamalScreen.MATERIAL_FLUID_SETUP,
    GamalScreen.CALCULATION_WORKSPACE,
    GamalScreen.RESULTS_OVERVIEW,
    GamalScreen.CAPACITY_TABLE_GRAPH,
    GamalScreen.VIEWER_3D,
    GamalScreen.CALIBRATION_JOB,
    GamalScreen.REPORT_BUILDER
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GamalAppShell(
    vm: GamalMainViewModel,
    prefs: UserPreferences,
    state: AppUiState,
    onRequestExportProjectPackage: (String, String) -> Unit,
    onRequestImportProjectPackage: () -> Unit,
    onShareExportedArtifact: (ExportedArtifactOutcome) -> Unit,
    onCopyPlainText: (String, String) -> Unit,
    /** Sign-out is delegated to the auth layer; the shell never clears session state. */
    onRequestSignOut: () -> Unit = {},
    /**
     * True only when the signed-in account is an administrator. Gates the user
     * management entry point. Purely cosmetic: the server re-checks the role on
     * every admin request, so a tampered client gains nothing.
     */
    isAdmin: Boolean = false,
    /** Opens user management. Ignored unless [isAdmin]. */
    onOpenUserAdmin: () -> Unit = {}
) {
    val projects by vm.projects.collectAsState()
    val tanks by vm.allActiveTanks.collectAsState()
    val snapshots by vm.allSnapshots.collectAsState()
    val reports by vm.exportedReports.collectAsState()
    val revisions by vm.activeTankRevisions.collectAsState()
    var showQuickTankSwitcher by remember { mutableStateOf(false) }
    var showCommandPalette by remember { mutableStateOf(false) }
    val sem = LocalGamalSemanticColors.current
    val haptic = LocalHapticFeedback.current

    BackHandler(enabled = state.backStack.isNotEmpty() && state.currentScreen != GamalScreen.ONBOARDING) {
        vm.navigateBack()
    }

    if (showCommandPalette) {
        CommandPaletteDialog(
            vm = vm,
            prefs = prefs,
            tanks = tanks,
            onDismiss = { showCommandPalette = false }
        )
    }

    if (showQuickTankSwitcher) {
        AlertDialog(
            onDismissRequest = { showQuickTankSwitcher = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(GamalIcons.StorageTank, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(tr("Switch Active Working Tank", "تبديل الخزان النشط"))
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (tanks.isEmpty()) {
                        Text(tr("No saved tanks yet. Configure a new tank.", "لا توجد خزانات محفوظة بعد."))
                    } else {
                        tanks.take(8).forEach { (_, def) ->
                            val isCurrent = def.id == state.workingTank.id
                            Surface(
                                onClick = {
                                    vm.loadTankIntoWorkspace(def, state.currentScreen)
                                    showQuickTankSwitcher = false
                                },
                                shape = RoundedCornerShape(13.dp),
                                color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    width = if (isCurrent) 1.5.dp else 1.dp,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    GeometrySchematicThumbnail(
                                        familyId = def.geometry.familyId,
                                        modifier = Modifier.size(width = 58.dp, height = 42.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${def.tagNumber.ifBlank { "TK" }} • ${def.name}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = GeometryCatalogue.byFamily(def.geometry.familyId).title.get(prefs.language),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isCurrent) {
                                        Icon(
                                            GamalIcons.CheckVerified,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                FilledTonalButton(onClick = {
                    showQuickTankSwitcher = false
                    vm.startNewTankWizard()
                }) {
                    Icon(GamalIcons.PlusCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(tr("New Tank", "خزان جديد"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showQuickTankSwitcher = false }) {
                    Text(tr("Close", "إغلاق"))
                }
            }
        )
    }

    state.pendingImportPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = { vm.dismissImportPreview() },
            title = { Text(tr("Import .gtcproj Package Preview", "معاينة استيراد حزمة المشروع (.gtcproj)")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        tr(
                            "Project: ${preview.manifest.projectName} (${preview.manifest.tankCount} tanks, ${preview.manifest.snapshotCount} snapshots)",
                            "المشروع: ${preview.manifest.projectName} (${preview.manifest.tankCount} خزان، ${preview.manifest.snapshotCount} لقطة حساب)"
                        ),
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(GamalIcons.ShieldLock, contentDescription = null, modifier = Modifier.size(15.dp))
                            Text(
                                text = "SHA-256 Verified • Schema v${preview.manifest.schemaVersion}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                    if (preview.collidesWithExistingProjectId || preview.collidingTankIds.isNotEmpty()) {
                        Text(
                            tr(
                                "ID collision detected with existing local records (${preview.collidingTankIds.size} tank IDs). Choose safe copy import or overwrite.",
                                "تم رصد تطابق مع سجلات محلية حالية (${preview.collidingTankIds.size} خزان). اختر الاستيراد كنسخة مستقلة آمنة أو الاستبدال."
                            ),
                            color = MaterialTheme.colorScheme.tertiary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { vm.confirmPackageImport(ImportConflictResolution.IMPORT_AS_NEW_COPY) }) {
                    Text(tr("Import Safe Copy", "استيراد كنسخة آمنة"))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (preview.collidesWithExistingProjectId) {
                        OutlinedButton(onClick = { vm.confirmPackageImport(ImportConflictResolution.REPLACE_EXISTING) }) {
                            Text(tr("Replace Existing", "استبدال الحالي"))
                        }
                    }
                    TextButton(onClick = { vm.dismissImportPreview() }) {
                        Text(tr("Cancel", "إلغاء"))
                    }
                }
            }
        )
    }

    if (state.currentScreen == GamalScreen.ONBOARDING) {
        OnboardingScreen(
            initialLanguage = prefs.language,
            initialUnitSystem = prefs.unitSystem,
            initialThemeMode = prefs.themeMode,
            onFinish = { lang, sys, theme -> vm.completeOnboarding(lang, sys, theme) }
        )
        return
    }

    // Roadmap §5.2 — five primary destinations only. Settings/Help/Legal are reached
    // from the overflow menu in the top app bar, not from the primary dock.
    val navItems = listOf(
        TopNavItem(GamalScreen.DASHBOARD, "Overview", "الرئيسية", GamalIcons.Dashboard),
        TopNavItem(GamalScreen.PROJECTS, "Projects", "المشاريع", GamalIcons.Folder),
        TopNavItem(GamalScreen.TANKS, "Tanks", "الخزانات", GamalIcons.StorageTank),
        TopNavItem(GamalScreen.CALCULATION_WORKSPACE, "Calculate", "الحساب", GamalIcons.Calculate),
        TopNavItem(GamalScreen.REPORT_BUILDER, "Reports", "التقارير", GamalIcons.ReportDoc)
    )

    val subWorkflowItems = listOf(
        TankSubStepItem("01", GamalScreen.DIMENSION_EDITOR, "Dimensions", "الأبعاد", GamalIcons.RulerDimension),
        TankSubStepItem("02", GamalScreen.SENSOR_DATUM_SETUP, "Tilt & Sensor", "الميل والحساس", GamalIcons.SensorRadar),
        TankSubStepItem("03", GamalScreen.MATERIAL_FLUID_SETUP, "Fluid & Wall", "السائل والجدار", GamalIcons.FluidDrop),
        TankSubStepItem("04", GamalScreen.CALCULATION_WORKSPACE, "Calculate", "الحساب", GamalIcons.Calculate),
        TankSubStepItem("05", GamalScreen.RESULTS_OVERVIEW, "Diagnostics", "التشخيص", GamalIcons.GaugeDial),
        TankSubStepItem("06", GamalScreen.CAPACITY_TABLE_GRAPH, "Table & Curve", "الجدول والمنحنى", GamalIcons.TableChart),
        TankSubStepItem("07", GamalScreen.VIEWER_3D, "3D / CAD", "العارض 3D", GamalIcons.Cube3D),
        TankSubStepItem("08", GamalScreen.CALIBRATION_JOB, "Strapping", "المعايرة", GamalIcons.CalibrationTape),
        TankSubStepItem("09", GamalScreen.REPORT_BUILDER, "Export", "التقارير", GamalIcons.ShareExport)
    )

    val workflowScrollState = rememberScrollState()
    val density = androidx.compose.ui.platform.LocalDensity.current
    LaunchedEffect(state.currentScreen) {
        val idx = subWorkflowItems.indexOfFirst { it.screen == state.currentScreen }
        val targetPx = if (idx >= 4) with(density) { ((idx - 2) * 112).dp.roundToPx() } else 0
        workflowScrollState.animateScrollTo(targetPx)
    }

    val liveFillFrac = (state.latestSnapshot?.fillFraction ?: 0.0).toFloat().coerceIn(0f, 1f)

    // Roadmap §5.2 — Settings / Help / Legal live behind the overflow menu.
    var showOverflowMenu by remember { mutableStateOf(false) }

    GamalAmbientStudioBackground(modifier = Modifier.fillMaxSize()) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // Adaptive navigation uses the shared window layout contract instead of a
        // lone 720.dp breakpoint (roadmap §5.3).
        val windowLayout = computeWindowLayoutInfo(maxWidth, maxHeight)
        val isTabletWide = windowLayout.useNavigationRail

        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Surface(
                    shadowElevation = 4.dp,
                    color = sem.dockGlassBg
                ) {
                    Column {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent
                            ),
                            title = {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = screenTitle(state.currentScreen),
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    // Active Vessel Glass Capsule with Live Mini Fill Ring
                                    Surface(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            showQuickTankSwitcher = true
                                        },
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
                                        shape = RoundedCornerShape(20.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f))
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        ) {
                                            Canvas(modifier = Modifier.size(13.dp)) {
                                                drawCircle(
                                                    color = Color(0xFF64748B).copy(alpha = 0.35f),
                                                    style = Stroke(width = 2.2f)
                                                )
                                                drawArc(
                                                    color = Color(0xFF0EA5E9),
                                                    startAngle = -90f,
                                                    sweepAngle = 360f * liveFillFrac,
                                                    useCenter = false,
                                                    style = Stroke(width = 2.4f, cap = StrokeCap.Round)
                                                )
                                            }
                                            Text(
                                                text = "${state.workingTank.tagNumber.ifBlank { state.workingTank.name }} • ${state.displayVolumeUnit.symbolEn}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Icon(
                                                GamalIcons.ChevronDown,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                            },
                            navigationIcon = {
                                if (state.backStack.isNotEmpty()) {
                                    IconButton(
                                        onClick = { vm.navigateBack() },
                                        modifier = Modifier.defaultMinSize(46.dp, 46.dp)
                                    ) {
                                        Icon(GamalIcons.ArrowBack, contentDescription = tr("Back", "رجوع"), modifier = Modifier.size(20.dp))
                                    }
                                }
                            },
                            actions = {
                                // Unified Neo-Glass Studio Action Capsule
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                                    modifier = Modifier.padding(end = 6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                showCommandPalette = true
                                            },
                                            modifier = Modifier
                                                .size(38.dp)
                                                .testTag("topbar_command_palette")
                                        ) {
                                            Icon(
                                                GamalIcons.CommandBolt,
                                                contentDescription = tr("Quick Command Palette", "لوحة الأوامر السريعة"),
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        Surface(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                val next = if (prefs.language == AppLanguage.ENGLISH) AppLanguage.ARABIC else AppLanguage.ENGLISH
                                                vm.setLanguage(next)
                                            },
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minWidth = 44.dp, minHeight = 30.dp)
                                                .testTag("topbar_lang_toggle")
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                                Text(
                                                    text = if (prefs.language == AppLanguage.ENGLISH) "العربية" else "EN",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                vm.cycleThemeMode()
                                            },
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Icon(GamalIcons.ThemeContrast, contentDescription = tr("Switch Theme", "تبديل السمة"), modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { vm.navigateTo(GamalScreen.VIEWER_3D) },
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Icon(GamalIcons.Cube3D, contentDescription = tr("3D Tank View", "عرض ثلاثي الأبعاد"), modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { vm.navigateTo(GamalScreen.HISTORY_COMPARE) },
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Icon(GamalIcons.HistoryClock, contentDescription = tr("History & Revisions", "السجل والمراجعات"), modifier = Modifier.size(18.dp))
                                        }
                                        Box {
                                            IconButton(
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    showOverflowMenu = true
                                                },
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .testTag("topbar_overflow_menu")
                                            ) {
                                                Icon(
                                                    GamalIcons.MoreVertical,
                                                    contentDescription = tr("More — Settings, Help, Legal", "المزيد — الإعدادات والمساعدة"),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = showOverflowMenu,
                                                onDismissRequest = { showOverflowMenu = false }
                                            ) {
                                                if (isAdmin) {
                                                    DropdownMenuItem(
                                                        text = { Text(tr("Manage users", "إدارة المستخدمين")) },
                                                        leadingIcon = {
                                                            Icon(
                                                                GamalIcons.ShieldLock,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(19.dp)
                                                            )
                                                        },
                                                        onClick = {
                                                            showOverflowMenu = false
                                                            onOpenUserAdmin()
                                                        },
                                                        modifier = Modifier
                                                            .defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                                                            .testTag("admin_manage_users")
                                                    )
                                                }
                                                DropdownMenuItem(
                                                    text = { Text(tr("Settings, Help & Legal", "الإعدادات والمساعدة والقانونية")) },
                                                    leadingIcon = {
                                                        Icon(GamalIcons.SettingsCog, contentDescription = null, modifier = Modifier.size(19.dp))
                                                    },
                                                    onClick = {
                                                        showOverflowMenu = false
                                                        vm.navigateTo(GamalScreen.SETTINGS_HELP)
                                                    },
                                                    modifier = Modifier.defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(tr("Sign out", "تسجيل الخروج")) },
                                                    leadingIcon = {
                                                        Icon(GamalIcons.ShieldLock, contentDescription = null, modifier = Modifier.size(19.dp))
                                                    },
                                                    onClick = {
                                                        showOverflowMenu = false
                                                        onRequestSignOut()
                                                    },
                                                    modifier = Modifier
                                                        .defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                                                        .testTag("auth_sign_out")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        )

                        // Auto-Centering Connected Engineering Pipeline Ribbon
                        if (state.currentScreen in TankFocusedScreens) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.9f))
                                    .horizontalScroll(workflowScrollState)
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                subWorkflowItems.forEachIndexed { idx, step ->
                                    val active = state.currentScreen == step.screen
                                    Surface(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            vm.navigateTo(step.screen)
                                        },
                                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                        contentColor = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        shape = RoundedCornerShape(22.dp),
                                        shadowElevation = if (active) 3.dp else 0.dp,
                                        border = BorderStroke(
                                            1.dp,
                                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
                                        )
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.5.dp)
                                        ) {
                                            LtrNumericText(
                                                text = step.stepCode,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.ExtraBold
                                                ),
                                                color = if (active) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                                                else MaterialTheme.colorScheme.secondary
                                            )
                                            Icon(step.icon, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = tr(step.labelEn, step.labelAr),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                    }
                                    if (idx < subWorkflowItems.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .padding(horizontal = 2.dp)
                                                .width(8.dp)
                                                .height(1.5.dp)
                                                .background(MaterialTheme.colorScheme.outlineVariant)
                                        )
                                    }
                                }
                            }
                        } else {
                            HorizontalDivider(color = sem.dockGlassBorder.copy(alpha = 0.45f))
                        }
                    }
                }
            },
            bottomBar = {
                if (!isTabletWide) {
                    GamalFloatingNavigationDock(
                        navItems = navItems,
                        activeRoot = mapToPrimaryTab(state.currentScreen),
                        onSelect = { screen ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            vm.navigateTo(screen, clearBackStack = screen == GamalScreen.DASHBOARD)
                        }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTabletWide) {
                    val activeRoot = mapToPrimaryTab(state.currentScreen)
                    NavigationRail(
                        containerColor = sem.dockGlassBg
                    ) {
                        Spacer(Modifier.height(10.dp))
                        navItems.forEach { item ->
                            NavigationRailItem(
                                selected = activeRoot == item.screen,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    vm.navigateTo(item.screen, clearBackStack = item.screen == GamalScreen.DASHBOARD)
                                },
                                icon = { Icon(item.icon, contentDescription = tr(item.labelEn, item.labelAr)) },
                                label = { Text(tr(item.labelEn, item.labelAr)) }
                            )
                        }
                    }
                    VerticalDivider(color = sem.dockGlassBorder)
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    AnimatedVisibility(visible = state.statusBannerMessage != null) {
                        state.statusBannerMessage?.let { banner ->
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                                shadowElevation = 2.dp
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                ) {
                                    Icon(
                                        GamalIcons.CheckVerified,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = banner.get(prefs.language),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { vm.dismissStatusBanner() },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(GamalIcons.CloseCross, contentDescription = tr("Dismiss", "إخفاء"), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = state.currentScreen,
                        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(110)) },
                        label = "screen_transition",
                        modifier = Modifier.fillMaxSize()
                    ) { targetScreen ->
                        when (targetScreen) {
                            GamalScreen.ONBOARDING -> Unit
                            GamalScreen.DASHBOARD -> DashboardScreen(
                                vm = vm,
                                state = state,
                                projects = projects,
                                tanks = tanks,
                                snapshots = snapshots,
                                reports = reports,
                                onImportPackage = onRequestImportProjectPackage
                            )
                            GamalScreen.PROJECTS -> ProjectLibraryScreen(
                                vm = vm,
                                projects = projects,
                                tanks = tanks,
                                onExportPackage = onRequestExportProjectPackage,
                                onImportPackage = onRequestImportProjectPackage
                            )
                            GamalScreen.PROJECT_DETAIL -> ProjectDetailScreen(
                                vm = vm,
                                state = state,
                                projects = projects,
                                tanks = tanks,
                                onExportPackage = onRequestExportProjectPackage
                            )
                            GamalScreen.TANKS -> TankLibraryScreen(
                                vm = vm,
                                tanks = tanks
                            )
                            GamalScreen.GEOMETRY_SELECT -> GeometrySelectionScreen(vm = vm, state = state)
                            GamalScreen.TANK_WIZARD -> TankSetupWizardScreen(vm = vm, state = state, projects = projects)
                            GamalScreen.DIMENSION_EDITOR -> DimensionEditorScreen(vm = vm, state = state)
                            GamalScreen.SENSOR_DATUM_SETUP -> SensorAndDatumSetupScreen(vm = vm, state = state)
                            GamalScreen.MATERIAL_FLUID_SETUP -> MaterialAndFluidSetupScreen(vm = vm, state = state)
                            GamalScreen.VIEWER_3D -> Tank3DViewerScreen(vm = vm, state = state, prefs = prefs)
                            GamalScreen.CALCULATION_WORKSPACE -> CalculationWorkspaceScreen(vm = vm, state = state, prefs = prefs)
                            GamalScreen.RESULTS_OVERVIEW -> ResultsOverviewScreen(
                                vm = vm,
                                state = state,
                                prefs = prefs,
                                onCopyPlainText = onCopyPlainText
                            )
                            GamalScreen.CAPACITY_TABLE_GRAPH -> CapacityTableAndGraphScreen(
                                vm = vm,
                                state = state,
                                prefs = prefs,
                                onShareExportedArtifact = onShareExportedArtifact
                            )
                            GamalScreen.CALIBRATION_JOB -> CalibrationJobScreen(vm = vm, state = state)
                            GamalScreen.REPORT_BUILDER -> ReportBuilderScreen(
                                vm = vm,
                                state = state,
                                exportedReports = reports,
                                onShareExportedArtifact = onShareExportedArtifact
                            )
                            GamalScreen.HISTORY_COMPARE -> HistoryAndCompareScreen(
                                vm = vm,
                                state = state,
                                snapshots = snapshots,
                                revisions = revisions
                            )
                            GamalScreen.SETTINGS_HELP -> SettingsHelpLegalScreen(vm = vm, prefs = prefs)
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun GamalFloatingNavigationDock(
    navItems: List<TopNavItem>,
    activeRoot: GamalScreen,
    onSelect: (GamalScreen) -> Unit
) {
    val sem = LocalGamalSemanticColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Surface(
            color = sem.dockGlassBg,
            shape = RoundedCornerShape(26.dp),
            shadowElevation = 9.dp,
            border = BorderStroke(1.dp, sem.dockGlassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                navItems.forEach { item ->
                    val selected = activeRoot == item.screen
                    val weightAnim by animateFloatAsState(
                        targetValue = if (selected) 1.18f else 1.0f,
                        animationSpec = GamalExpressiveMotion.spatialSnappy(),
                        label = "dock_weight"
                    )
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        animationSpec = GamalExpressiveMotion.effectsSmooth(),
                        label = "dock_bg"
                    )
                    val fg = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant

                    Surface(
                        onClick = { onSelect(item.screen) },
                        color = pillBg,
                        shape = RoundedCornerShape(20.dp),
                        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)) else null,
                        modifier = Modifier
                            .weight(weightAnim)
                            .defaultMinSize(minHeight = 52.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp)
                        ) {
                            GamalInteractiveIcon(
                                icon = item.icon,
                                selected = selected,
                                tint = fg,
                                contentDescription = tr(item.labelEn, item.labelAr),
                                size = 20.dp
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = tr(item.labelEn, item.labelAr),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandPaletteDialog(
    vm: GamalMainViewModel,
    prefs: UserPreferences,
    tanks: List<Pair<TankEntity, TankDefinition>>,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val allDestinations = listOf(
        Triple(GamalScreen.DASHBOARD, "Command Dashboard", "لوحة القيادة الهندسية"),
        Triple(GamalScreen.CALCULATION_WORKSPACE, "Calculation Workspace", "منصة الحساب الهندسي"),
        Triple(GamalScreen.DIMENSION_EDITOR, "Dimensions & 2D CAD", "محرر الأبعاد والمخطط"),
        Triple(GamalScreen.VIEWER_3D, "3D OpenGL & CAD Studio", "استوديو العرض ثلاثي الأبعاد"),
        Triple(GamalScreen.CAPACITY_TABLE_GRAPH, "Strapping Table & Curve", "جدول ومنحنى السعة"),
        Triple(GamalScreen.SENSOR_DATUM_SETUP, "Tilt Angle & Sensor Probe", "زاوية الميل والحساس"),
        Triple(GamalScreen.MATERIAL_FLUID_SETUP, "Shell Alloy & Fluid Density", "سبيكة الجدار وكثافة السائل"),
        Triple(GamalScreen.CALIBRATION_JOB, "Field Strapping Survey", "دعم القياس الميداني"),
        Triple(GamalScreen.REPORT_BUILDER, "PDF / Excel / CSV Export", "تصدير تقارير PDF و Excel"),
        Triple(GamalScreen.GEOMETRY_SELECT, "14 Geometry Families", "عائلات الأشكال الهندسية"),
        Triple(GamalScreen.RESULTS_OVERVIEW, "Diagnostics & Mass Budget", "التشخيص وميزانية الكتل"),
        Triple(GamalScreen.HISTORY_COMPARE, "Immutable Snapshots & Diff", "سجل اللقطات ومقارنة المراجعات"),
        Triple(GamalScreen.PROJECTS, "Project Library", "مكتبة المشاريع"),
        Triple(GamalScreen.TANKS, "Vessel Catalogue", "دليل الخزانات"),
        Triple(GamalScreen.SETTINGS_HELP, "Settings, Glossary & GPLv2+", "الإعدادات والدليل والترخيص")
    )

    val matchingScreens = allDestinations.filter {
        query.isBlank() || it.second.contains(query, ignoreCase = true) || it.third.contains(query, ignoreCase = true)
    }
    val matchingTanks = tanks.filter { (_, def) ->
        query.isNotBlank() && (def.name.contains(query, ignoreCase = true) || def.tagNumber.contains(query, ignoreCase = true))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(GamalIcons.CommandBolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(tr("Quick Engineering Command", "لوحة الانتقال والأوامر السريعة"))
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(GamalIcons.SearchLens, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    placeholder = { Text(tr("Jump to screen, tank, or tool…", "ابحث عن شاشة أو خزان أو أداة…")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("command_palette_search")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    AssistChip(
                        onClick = {
                            vm.startNewTankWizard()
                            onDismiss()
                        },
                        label = { Text(tr("+ New Tank", "+ خزان جديد")) }
                    )
                    AssistChip(
                        onClick = {
                            val nextSys = if (prefs.unitSystem == UnitSystem.METRIC_SI) UnitSystem.IMPERIAL_US else UnitSystem.METRIC_SI
                            vm.setUnitSystem(nextSys)
                            onDismiss()
                        },
                        label = { Text(if (prefs.unitSystem == UnitSystem.METRIC_SI) "SI → US" else "US → SI") }
                    )
                    AssistChip(
                        onClick = {
                            vm.cycleThemeMode()
                            onDismiss()
                        },
                        label = { Text(tr("Theme", "السمة")) }
                    )
                }

                LazyColumn(
                    modifier = Modifier.heightIn(max = 270.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (matchingTanks.isNotEmpty()) {
                        items(matchingTanks, key = { "tk_${it.first.id}" }) { (_, def) ->
                            Surface(
                                onClick = {
                                    vm.loadTankIntoWorkspace(def, GamalScreen.CALCULATION_WORKSPACE)
                                    onDismiss()
                                },
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(GamalIcons.StorageTank, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text(
                                        "${def.tagNumber} • ${def.name}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    items(matchingScreens, key = { it.first.name }) { (scr, en, ar) ->
                        Surface(
                            onClick = {
                                vm.navigateTo(scr)
                                onDismiss()
                            },
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(tr(en, ar), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Icon(
                                    GamalIcons.ChevronForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Close", "إغلاق"))
            }
        }
    )
}

private fun mapToPrimaryTab(screen: GamalScreen): GamalScreen = when (screen) {
    GamalScreen.DASHBOARD -> GamalScreen.DASHBOARD
    GamalScreen.PROJECTS, GamalScreen.PROJECT_DETAIL -> GamalScreen.PROJECTS
    GamalScreen.TANKS, GamalScreen.GEOMETRY_SELECT, GamalScreen.TANK_WIZARD,
    GamalScreen.DIMENSION_EDITOR, GamalScreen.SENSOR_DATUM_SETUP, GamalScreen.MATERIAL_FLUID_SETUP -> GamalScreen.TANKS
    GamalScreen.CALCULATION_WORKSPACE, GamalScreen.RESULTS_OVERVIEW,
    GamalScreen.CAPACITY_TABLE_GRAPH, GamalScreen.CALIBRATION_JOB,
    GamalScreen.VIEWER_3D, GamalScreen.HISTORY_COMPARE -> GamalScreen.CALCULATION_WORKSPACE
    GamalScreen.REPORT_BUILDER -> GamalScreen.REPORT_BUILDER
    GamalScreen.SETTINGS_HELP -> GamalScreen.SETTINGS_HELP
    GamalScreen.ONBOARDING -> GamalScreen.DASHBOARD
}

@Composable
private fun screenTitle(screen: GamalScreen): String = when (screen) {
    GamalScreen.ONBOARDING -> tr("Welcome & Setup", "الإعداد الأولي")
    GamalScreen.DASHBOARD -> tr("GamalTankCalc V4", "جمال لحساب الخزانات V4")
    GamalScreen.PROJECTS -> tr("Project Library", "مكتبة المشاريع")
    GamalScreen.PROJECT_DETAIL -> tr("Project Workspace", "مساحة عمل المشروع")
    GamalScreen.TANKS -> tr("Tank Catalogue", "دليل الخزانات")
    GamalScreen.GEOMETRY_SELECT -> tr("Geometry Families", "عائلات الأشكال الهندسية")
    GamalScreen.TANK_WIZARD -> tr("Tank Setup Wizard", "معالج إعداد الخزان")
    GamalScreen.DIMENSION_EDITOR -> tr("Dimensions & 2D CAD", "محرر الأبعاد والمخطط")
    GamalScreen.SENSOR_DATUM_SETUP -> tr("Sensor, Tilt & Datum", "الحساس والميل والمرجع")
    GamalScreen.MATERIAL_FLUID_SETUP -> tr("Shell Material & Fluid", "مادة الجدار والسائل")
    GamalScreen.VIEWER_3D -> tr("3D / 2D Tank Viewer", "العارض الهندسي 3D / 2D")
    GamalScreen.CALCULATION_WORKSPACE -> tr("Calculation Workspace", "منصة الحساب الهندسي")
    GamalScreen.RESULTS_OVERVIEW -> tr("Results & Diagnostics", "ملخص النتائج والتشخيص")
    GamalScreen.CAPACITY_TABLE_GRAPH -> tr("Capacity Table & Curve", "جدول ومنحنى السعة")
    GamalScreen.CALIBRATION_JOB -> tr("Field Strapping Support", "دعم القياس الميداني")
    GamalScreen.REPORT_BUILDER -> tr("Offline Report Builder", "منشئ التقارير الهندسية")
    GamalScreen.HISTORY_COMPARE -> tr("Immutable History & Diff", "السجل ومقارنة المراجعات")
    GamalScreen.SETTINGS_HELP -> tr("Settings, Glossary & Legal", "الإعدادات والدليل والترخيص")
}

// ============================================================================
// SCREEN 1: Interactive First-Run Studio Onboarding (Live Liquid Wave Demo)
// ============================================================================
@Composable
fun OnboardingScreen(
    initialLanguage: AppLanguage,
    initialUnitSystem: UnitSystem,
    initialThemeMode: AppThemeMode,
    onFinish: (AppLanguage, UnitSystem, AppThemeMode) -> Unit
) {
    var selectedLang by remember { mutableStateOf(initialLanguage) }
    var selectedUnits by remember { mutableStateOf(initialUnitSystem) }
    var selectedTheme by remember { mutableStateOf(initialThemeMode) }
    var demoFill by remember { mutableFloatStateOf(0.68f) }

    GamalTankCalcTheme(language = selectedLang, themeMode = selectedTheme) {
        val sem = LocalGamalSemanticColors.current
        val demoLiters = 50_000.0 * demoFill
        val demoVolText = if (selectedUnits == UnitSystem.METRIC_SI) {
            "${NumberFormatters.formatInvariant(demoLiters, 0)} L"
        } else {
            "${NumberFormatters.formatInvariant(Volume(demoLiters / 1000.0).inUnit(VolumeUnit.US_GALLON), 0)} US gal"
        }

        Scaffold(
            bottomBar = {
                Surface(
                    shadowElevation = 10.dp,
                    color = sem.dockGlassBg
                ) {
                    Column(Modifier.navigationBarsPadding()) {
                        HorizontalDivider(color = sem.dockGlassBorder)
                        Box(Modifier.fillMaxWidth().padding(16.dp)) {
                            Button(
                                onClick = { onFinish(selectedLang, selectedUnits, selectedTheme) },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 56.dp)
                                    .testTag("onboarding_continue_btn")
                            ) {
                                Icon(GamalIcons.CheckVerified, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    tr("Enter Engineering Workspace", "الدخول إلى منصة العمل الهندسية"),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }
                }
            }
        ) { pad ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Interactive Neo-Glass Hero Showcase
                item {
                    BentoHeroBanner {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularTankFillGauge(
                                fillFraction = demoFill,
                                sizeDp = 104.dp,
                                strokeWidthDp = 8.5.dp,
                                onHeroDarkBg = true
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Surface(
                                    color = Color(0xFF0E7490).copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, Color(0xFF67E8F9).copy(alpha = 0.42f))
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Icon(GamalIcons.ShieldLock, contentDescription = null, tint = Color(0xFF67E8F9), modifier = Modifier.size(13.dp))
                                        Text(
                                            tr("100% OFFLINE • ZERO PERMISSIONS", "دون اتصال ١٠٠٪ • صفر أذونات"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    text = tr("GamalTankCalc V4.0.0", "جمال لحساب الخزانات — الإصدار 4.0.0"),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = sem.onHero
                                )
                                Spacer(Modifier.height(2.dp))
                                LtrNumericText(
                                    text = "LIVE PREVIEW • $demoVolText",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold),
                                    color = Color(0xFF67E8F9)
                                )
                            }
                        }

                        // Interactive Live Scrubber inside Onboarding Hero
                        Slider(
                            value = demoFill,
                            onValueChange = { demoFill = it },
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFF67E8F9),
                                activeTrackColor = Color(0xFF38BDF8),
                                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                            )
                        )
                    }
                }

                // 1. Language Selection Cards
                item {
                    EngineeringSectionCard(
                        title = tr("1. Interface Language / لغة الواجهة", "١. لغة الواجهة / Interface Language"),
                        subtitle = tr("Instant BiDi RTL/LTR switching across all screens & vector PDF/XLSX reports", "تبديل فوري بين العربية (RTL) والإنجليزية (LTR) في الواجهات والتقارير"),
                        icon = GamalIcons.SwapSync,
                        badgeText = "EN / AR"
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            AppLanguage.entries.forEach { lang ->
                                val isSel = selectedLang == lang
                                Surface(
                                    onClick = { selectedLang = lang },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        width = if (isSel) 2.dp else 1.dp,
                                        color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 58.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "${lang.displayNameEn} • ${lang.displayNameAr}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Unit System Selection Cards
                item {
                    EngineeringSectionCard(
                        title = tr("2. Default Engineering Units", "٢. نظام الوحدات الهندسي الافتراضي"),
                        subtitle = tr("Canonical SI internal solver; US Gallon vs Imperial Gallon explicitly separated", "محرك داخلي بنظام SI مع فصل صريح بين الجالون الأمريكي والإمبراطوري"),
                        icon = GamalIcons.RulerDimension,
                        accentColor = sem.accentCyan
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            UnitSystem.entries.forEach { sys ->
                                val isSel = selectedUnits == sys
                                val unitPreview = when (sys) {
                                    UnitSystem.METRIC_SI -> "m • mm • L • m³ • kg"
                                    UnitSystem.IMPERIAL_US -> "ft • in • US gal • bbl • lb"
                                }
                                Surface(
                                    onClick = { selectedUnits = sys },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        width = if (isSel) 2.dp else 1.dp,
                                        color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 58.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = tr(sys.labelEn, sys.labelAr),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                            )
                                            LtrNumericText(
                                                text = unitPreview,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (isSel) {
                                            Icon(GamalIcons.CheckVerified, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Visual Theme Swatch Selector Cards
                item {
                    EngineeringSectionCard(
                        title = tr("3. Studio & Field Display Theme", "٣. السمة البصرية للاستوديو والحقل"),
                        subtitle = tr("Includes Obsidian SCADA Dark & Sunlight Tactical HUD", "يتضمن الوضع الداكن لغرف المراقبة ونمط التباين العالي الميداني"),
                        icon = GamalIcons.ThemeContrast,
                        accentColor = sem.accentViolet
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            val swatches = listOf(
                                Triple(AppThemeMode.SYSTEM, Color(0xFF0B4F75), Color(0xFF38BDF8)),
                                Triple(AppThemeMode.LIGHT, Color(0xFFEDF2F8), Color(0xFF073B5E)),
                                Triple(AppThemeMode.DARK, Color(0xFF050B14), Color(0xFF38BDF8)),
                                Triple(AppThemeMode.FIELD_HIGH_CONTRAST, Color(0xFF020509), Color(0xFF00F0FF))
                            )
                            swatches.forEach { (mode, bgCol, dotCol) ->
                                val isSel = selectedTheme == mode
                                Surface(
                                    onClick = { selectedTheme = mode },
                                    shape = RoundedCornerShape(12.dp),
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
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(bgCol)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(dotCol)
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = tr(mode.labelEn.substringBefore(" "), mode.labelAr),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Metrology & GPL Notice
                item {
                    Surface(
                        color = sem.warningBg,
                        contentColor = sem.warningFg,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, sem.warningFg.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(GamalIcons.WarningTriangle, contentDescription = null, modifier = Modifier.size(22.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    tr("Metrology Scope & GPLv2+ Attribution", "حدود الاستخدام القياسي والترخيص الحر"),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    tr(
                                        "Outputs are rigid-body engineering calculations — NOT legal custody-transfer certificates. Licensed under GNU GPL v2.0-or-later with attribution to Paul Lutus (TankCalc).",
                                        "المخرجات حسابات هندسية للأجسام الصلبة وليست شهادات معايرة قانونية لنقل الملكية. مرخص بموجب GNU GPL v2.0-or-later مع حفظ النسبة لـ Paul Lutus."
                                    ),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// SCREEN 2: Flagship Neo-Glass SCADA Engineering Command Dashboard
// ============================================================================
@Composable
fun DashboardScreen(
    vm: GamalMainViewModel,
    state: AppUiState,
    projects: List<ProjectEntity>,
    tanks: List<Pair<TankEntity, TankDefinition>>,
    snapshots: List<Pair<CalculationSnapshotEntity, com.gamaltankcalc.core.engine.CalculationSnapshot>>,
    reports: List<ExportedReportEntity>,
    onImportPackage: () -> Unit
) {
    val sem = LocalGamalSemanticColors.current
    val lang = LocalAppLanguage.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Flagship Neo-Glass SCADA Command Cockpit Hero + Direct Quick-Level Scrubber
        state.latestSnapshot?.let { snap ->
            item {
                val fillFrac = (snap.fillFraction ?: 0.0).toFloat().coerceIn(0f, 1f)
                val maxSpanM = snap.maxVerticalSpanMeters ?: 1.0
                val vSym = state.displayVolumeUnit.symbolEn
                val mSym = state.displayMassUnit.symbolEn
                val capDisp = snap.totalCapacityM3?.let {
                    NumberFormatters.formatInvariant(Volume(it).inUnit(state.displayVolumeUnit), 1)
                } ?: "—"
                val curDisp = snap.partialGeometricVolumeM3?.let {
                    NumberFormatters.formatInvariant(Volume(it).inUnit(state.displayVolumeUnit), 1)
                } ?: "—"
                val netDisp = snap.usablePartialVolumeM3?.let {
                    NumberFormatters.formatInvariant(Volume(it).inUnit(state.displayVolumeUnit), 1)
                } ?: curDisp
                val ullDisp = snap.ullageVolumeM3?.let {
                    NumberFormatters.formatInvariant(Volume(it).inUnit(state.displayVolumeUnit), 1)
                } ?: "—"
                val massDisp = snap.currentLiquidMassKg?.let {
                    NumberFormatters.formatInvariant(Mass(it).inUnit(state.displayMassUnit), 1)
                } ?: "—"

                BentoHeroBanner {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF34D399))
                                )
                                Text(
                                    text = tr("ACTIVE SCADA VESSEL • SI ENGINE", "الخزان النشط • محرك SI المباشر"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF67E8F9)
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${state.workingTank.name} (${state.workingTank.tagNumber})",
                                style = MaterialTheme.typography.titleLarge,
                                color = sem.onHero
                            )
                            Text(
                                text = GeometryCatalogue.byFamily(state.workingTank.geometry.familyId).title.get(lang),
                                style = MaterialTheme.typography.bodySmall,
                                color = sem.onHero.copy(alpha = 0.80f)
                            )
                        }
                        CalculationStatusChip(snap.status)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CircularTankFillGauge(
                            fillFraction = fillFrac,
                            sizeDp = 118.dp,
                            strokeWidthDp = 9.5.dp,
                            onHeroDarkBg = true
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column {
                                Text(
                                    text = tr("CURRENT LIQUID VOLUME", "حجم السائل الحالي"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF93C5FD)
                                )
                                LtrNumericText(
                                    text = "$curDisp $vSym",
                                    style = TabularHeroXLStyle,
                                    color = Color.White
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                GlassStatPill(
                                    label = tr("Capacity", "السعة الكلية"),
                                    valueText = "$capDisp $vSym",
                                    accentDotColor = Color(0xFF38BDF8),
                                    modifier = Modifier.weight(1f)
                                )
                                GlassStatPill(
                                    label = tr("Ullage", "الفراغ"),
                                    valueText = "$ullDisp $vSym",
                                    accentDotColor = Color(0xFF34D399),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GlassStatPill(
                            label = tr("Net Usable", "الصافي القابل للسحب"),
                            valueText = "$netDisp $vSym",
                            accentDotColor = Color(0xFF22D3EE),
                            modifier = Modifier.weight(1f)
                        )
                        GlassStatPill(
                            label = tr("Liquid Mass", "كتلة السائل"),
                            valueText = "$massDisp $mSym",
                            accentDotColor = Color(0xFFFBBF24),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Instant Quick-Gauging Scrubber directly inside Dashboard Hero!
                    if (snap.status.isUsableResult && maxSpanM > 1e-6) {
                        Surface(
                            color = sem.glassSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, sem.glassBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = tr("Quick Level Scrubber", "شريط القياس السريع للمنسوب"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFBAE6FD),
                                        fontWeight = FontWeight.Bold
                                    )
                                    LtrNumericText(
                                        text = "h = ${NumberFormatters.formatInvariant(Length(snap.evaluatedGeometricLevelMeters ?: 0.0).inUnit(state.enteredLevelUnit), 3)} ${state.enteredLevelUnit.symbolEn}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = Color.White
                                    )
                                }
                                Slider(
                                    value = fillFrac,
                                    onValueChange = { frac ->
                                        val hInUnit = Length(maxSpanM * frac.toDouble()).inUnit(state.enteredLevelUnit)
                                        vm.updateCalculationInputs(
                                            mode = com.gamaltankcalc.core.engine.CalculationMode.VOLUME_FROM_LEVEL,
                                            levelText = NumberFormatters.formatInvariant(hInUnit, 4)
                                        )
                                    },
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color(0xFF67E8F9),
                                        activeTrackColor = Color(0xFF38BDF8),
                                        inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                                    )
                                )
                            }
                        }
                    }

                    // Hero Action Cockpit Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { vm.navigateTo(GamalScreen.CALCULATION_WORKSPACE) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF38BDF8),
                                contentColor = Color(0xFF032336)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.1f).defaultMinSize(minHeight = 46.dp)
                        ) {
                            Icon(GamalIcons.Calculate, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Cockpit", "منصة الحساب"), fontWeight = FontWeight.ExtraBold)
                        }
                        OutlinedButton(
                            onClick = { vm.navigateTo(GamalScreen.DIMENSION_EDITOR) },
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.42f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 46.dp)
                        ) {
                            Icon(GamalIcons.DualProjection, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(tr("Dual CAD", "الأبعاد"))
                        }
                        OutlinedButton(
                            onClick = { vm.navigateTo(GamalScreen.VIEWER_3D) },
                            border = BorderStroke(1.dp, Color(0xFF67E8F9).copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF67E8F9)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(0.9f).defaultMinSize(minHeight = 46.dp)
                        ) {
                            Icon(GamalIcons.Cube3D, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("3D")
                        }
                    }
                }
            }
        }

        // 2. 4-Tile Bento Workspace Telemetry Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EngineeringMetricTile(
                        label = tr("Active Projects", "المشاريع النشطة"),
                        valueText = projects.count { !it.archived }.toString(),
                        unitSymbol = tr("sites", "موقع"),
                        icon = GamalIcons.Folder,
                        highlight = true,
                        modifier = Modifier.weight(1f).clickable { vm.navigateTo(GamalScreen.PROJECTS) }
                    )
                    EngineeringMetricTile(
                        label = tr("Configured Fleet", "أسطول الخزانات"),
                        valueText = tanks.size.toString(),
                        unitSymbol = tr("vessels", "خزان"),
                        icon = GamalIcons.StorageTank,
                        modifier = Modifier.weight(1f).clickable { vm.navigateTo(GamalScreen.TANKS) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EngineeringMetricTile(
                        label = tr("Audit Snapshots", "لقطات المراجعة"),
                        valueText = snapshots.size.toString(),
                        unitSymbol = tr("records", "سجل"),
                        icon = GamalIcons.HistoryClock,
                        modifier = Modifier.weight(1f).clickable { vm.navigateTo(GamalScreen.HISTORY_COMPARE) }
                    )
                    EngineeringMetricTile(
                        label = tr("Offline Reports", "التقارير المصدرة"),
                        valueText = reports.size.toString(),
                        unitSymbol = tr("files", "ملف"),
                        icon = GamalIcons.ReportDoc,
                        modifier = Modifier.weight(1f).clickable { vm.navigateTo(GamalScreen.REPORT_BUILDER) }
                    )
                }
            }
        }

        // 3. Color-Coded 2x3 Industrial Studio Launchpad with Badges
        item {
            Text(
                text = tr("Engineering Studios & Tools", "استوديوهات وأدوات الهندسة الدقيقة"),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 2.dp)
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ActionTileCard(
                        title = tr("New Tank Wizard", "معالج خزان جديد"),
                        subtitle = tr("Guided 3-step setup", "إعداد موجه بـ ٣ خطوات"),
                        icon = GamalIcons.SparkleWizard,
                        accentColor = sem.accentCyan,
                        badgePill = "01..03",
                        onClick = { vm.startNewTankWizard() },
                        modifier = Modifier.weight(1f)
                    )
                    ActionTileCard(
                        title = tr("14 Geometries", "١٤ شكلاً هندسياً"),
                        subtitle = tr("Validated CAD library", "مكتبة الأشكال المعتمدة"),
                        icon = GamalIcons.StorageTank,
                        accentColor = sem.accentEmerald,
                        badgePill = "G7–K15",
                        onClick = { vm.navigateTo(GamalScreen.GEOMETRY_SELECT) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ActionTileCard(
                        title = tr("Table & dV/dh", "الجدول والحساسية"),
                        subtitle = tr("Dual V(h) + dV/dh curve", "منحنى السعة والحساسية"),
                        icon = GamalIcons.WavePulse,
                        accentColor = sem.accentViolet,
                        badgePill = "dV/dh",
                        onClick = { vm.navigateTo(GamalScreen.CAPACITY_TABLE_GRAPH) },
                        modifier = Modifier.weight(1f)
                    )
                    ActionTileCard(
                        title = tr("Strapping Survey", "مسح ميداني"),
                        subtitle = tr("Course tower & thermal", "برج الحلقات والتمدد"),
                        icon = GamalIcons.CalibrationTape,
                        accentColor = sem.accentAmber,
                        onClick = { vm.navigateTo(GamalScreen.CALIBRATION_JOB) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ActionTileCard(
                        title = tr("3D / CAD Studio", "استوديو 3D / CAD"),
                        subtitle = tr("Turntable orbit & X-Ray", "دوران تلقائي وشفافية"),
                        icon = GamalIcons.Orbit360,
                        accentColor = MaterialTheme.colorScheme.primary,
                        badgePill = "GLES20",
                        onClick = { vm.navigateTo(GamalScreen.VIEWER_3D) },
                        modifier = Modifier.weight(1f)
                    )
                    ActionTileCard(
                        title = tr("Import .gtcproj", "استيراد حزمة"),
                        subtitle = tr("SHA-256 verified ZIP", "حزمة مشروع موثقة"),
                        icon = GamalIcons.UploadImport,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        badgePill = "SHA256",
                        onClick = onImportPackage,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Configured Fleet Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tr("Configured Vessels (${tanks.size})", "أسطول الخزانات المُعرفة (${tanks.size})"),
                    style = MaterialTheme.typography.titleMedium
                )
                TextButton(onClick = { vm.navigateTo(GamalScreen.TANKS) }) {
                    Text(tr("View All", "عرض الكل"))
                }
            }
        }

        items(tanks.take(5), key = { it.first.id }) { (entity, def) ->
            val isCurrent = def.id == state.workingTank.id
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    width = if (isCurrent) 1.5.dp else 1.dp,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { vm.loadTankIntoWorkspace(def, GamalScreen.CALCULATION_WORKSPACE) }
            ) {
                Row(
                    modifier = Modifier.padding(13.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GeometrySchematicThumbnail(familyId = def.geometry.familyId)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = def.tagNumber.ifBlank { "TK" },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = def.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = GeometryCatalogue.byFamily(def.geometry.familyId).title.get(lang),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = def.fluid.fluidName.ifBlank { tr("Liquid", "سائل") },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text("•", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                            Text(
                                text = tr(def.geometry.orientation.labelEn, def.geometry.orientation.labelAr),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = { vm.toggleFavoriteTank(entity.id, !entity.favorite) }) {
                        GamalInteractiveIcon(
                            icon = if (entity.favorite) GamalIcons.StarFilled else GamalIcons.StarOutline,
                            selected = entity.favorite,
                            contentDescription = tr("Favorite", "مفضل"),
                            tint = if (entity.favorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
                            size = 20.dp
                        )
                    }
                }
            }
        }

        if (reports.isNotEmpty()) {
            item {
                Text(
                    tr("Recent Offline Exports (${reports.size})", "التقارير المصدرة مؤخراً (${reports.size})"),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(reports.take(3), key = { it.reportId }) { rep ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(GamalIcons.ReportDoc, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text("${rep.reportTitle} [${rep.format}]", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            LtrNumericText(
                                text = "SHA-256: ${rep.sha256Hex.take(18)}… • ${rep.fileSizeBytes / 1024} KB",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// SCREEN 3: Project Library
// ============================================================================
@Composable
fun ProjectLibraryScreen(
    vm: GamalMainViewModel,
    projects: List<ProjectEntity>,
    tanks: List<Pair<TankEntity, TankDefinition>> = emptyList(),
    onExportPackage: (String, String) -> Unit,
    onImportPackage: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var deleteConfirmProjectId by remember { mutableStateOf<String?>(null) }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var client by remember { mutableStateOf("") }
        var site by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(tr("New Engineering Project", "مشروع هندسي جديد")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(tr("Project Name", "اسم المشروع")) }, singleLine = true)
                    OutlinedTextField(value = site, onValueChange = { site = it }, label = { Text(tr("Site / Facility", "الموقع / المنشأة")) }, singleLine = true)
                    OutlinedTextField(value = client, onValueChange = { client = it }, label = { Text(tr("Owner / Client", "المالك / الجهة")) }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(tr("Engineering Notes", "ملاحظات هندسية")) })
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        vm.createOrUpdateProject(null, name.trim(), client.trim(), site.trim(), UnitSystem.METRIC_SI, notes.trim())
                        showCreateDialog = false
                    }
                ) { Text(tr("Create", "إنشاء")) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text(tr("Cancel", "إلغاء")) }
            }
        )
    }

    deleteConfirmProjectId?.let { pid ->
        AlertDialog(
            onDismissRequest = { deleteConfirmProjectId = null },
            title = { Text(tr("Delete Project Permanently?", "حذف المشروع نهائياً؟")) },
            text = { Text(tr("This removes the project and its local tanks and snapshots. Export a .gtcproj backup first if needed.", "سيؤدي هذا إلى حذف المشروع وخزاناته المحلية. يُنصح بتصدير نسخة .gtcproj أولاً.")) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        vm.deleteProject(pid)
                        deleteConfirmProjectId = null
                    }
                ) { Text(tr("Delete", "حذف")) }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmProjectId = null }) { Text(tr("Cancel", "إلغاء")) }
            }
        )
    }

    val filtered = projects.filter { p ->
        (showArchived || !p.archived) &&
            (searchQuery.isBlank() ||
                p.name.contains(searchQuery, ignoreCase = true) ||
                p.siteOrLocation.contains(searchQuery, ignoreCase = true) ||
                p.clientOrOwner.contains(searchQuery, ignoreCase = true))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 50.dp)
                ) {
                    Icon(GamalIcons.PlusCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("New Project", "مشروع جديد"), fontWeight = FontWeight.Bold)
                }
                FilledTonalButton(
                    onClick = onImportPackage,
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 50.dp)
                ) {
                    Icon(GamalIcons.PackageArchive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Import .gtcproj", "استيراد .gtcproj"), fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(GamalIcons.SearchLens, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(GamalIcons.CloseCross, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    label = { Text(tr("Search projects or sites", "بحث في المشاريع والمواقع")) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = showArchived,
                    onClick = { showArchived = !showArchived },
                    label = { Text(tr("Archived", "المؤرشفة")) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                EngineeringSectionCard(
                    title = tr("No Matching Projects", "لا توجد مشاريع مطابقة"),
                    subtitle = tr("Create a new facility project or import a .gtcproj archive.", "أنشئ مشروعاً جديداً أو استورد حزمة .gtcproj."),
                    icon = GamalIcons.Folder
                ) {}
            }
        }

        items(filtered, key = { it.id }) { p ->
            val vesselCount = tanks.count { it.first.projectId == p.id }
            EngineeringSectionCard(
                title = p.name,
                subtitle = "${p.siteOrLocation.ifBlank { tr("Unspecified Site", "موقع غير محدد") }} • ${p.clientOrOwner.ifBlank { tr("Internal", "داخلي") }}",
                icon = GamalIcons.Folder,
                badgeText = tr("$vesselCount tanks", "$vesselCount خزان"),
                modifier = Modifier.clickable { vm.selectProject(p.id, openDetail = true) }
            ) {
                if (p.notes.isNotBlank()) {
                    Text(p.notes, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(onClick = { vm.selectProject(p.id, openDetail = true) }) {
                        Text(tr("Open Workspace", "فتح المساحة"), fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = { onExportPackage(p.id, p.name.replace(" ", "_")) }) {
                        Icon(GamalIcons.ShareExport, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr("Export .gtcproj", "تصدير حزمة"))
                    }
                    OutlinedButton(onClick = { vm.duplicateProject(p.id) }) {
                        Text(tr("Duplicate", "نسخ"))
                    }
                    TextButton(onClick = { vm.archiveProject(p.id, !p.archived) }) {
                        Text(if (p.archived) tr("Restore", "استعادة") else tr("Archive", "أرشفة"))
                    }
                    TextButton(onClick = { deleteConfirmProjectId = p.id }) {
                        Text(tr("Delete", "حذف"), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

// ============================================================================
// SCREEN 4: Project Detail & Legacy Pipe String Importer
// ============================================================================
@Composable
fun ProjectDetailScreen(
    vm: GamalMainViewModel,
    state: AppUiState,
    projects: List<ProjectEntity>,
    tanks: List<Pair<TankEntity, TankDefinition>>,
    onExportPackage: (String, String) -> Unit
) {
    val proj = projects.find { it.id == state.selectedProjectId } ?: projects.firstOrNull()
    var showLegacyDialog by remember { mutableStateOf(false) }

    if (proj == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Button(onClick = { vm.navigateTo(GamalScreen.PROJECTS) }) {
                Text(tr("Select or Create a Project", "اختر أو أنشئ مشروعاً"))
            }
        }
        return
    }

    if (showLegacyDialog) {
        var rawPipe by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showLegacyDialog = false },
            title = { Text(tr("Import Legacy TankCalc 32-Field Record", "استيراد سجل TankCalc القديم (32 حقلاً)")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        tr(
                            "Paste a 32-field pipe-delimited string from Paul Lutus TankCalc / TankCalcAndroid:",
                            "الصق النص المفصول بعلامة (|) المكون من 32 حقلاً من برنامج TankCalc القديم:"
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = rawPipe,
                        onValueChange = { rawPipe = it },
                        label = { Text("TankName|1|false|0|96.0|36.0|...") },
                        minLines = 3
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = rawPipe.isNotBlank(),
                    onClick = {
                        vm.importLegacyPipeDescription(rawPipe)
                        showLegacyDialog = false
                    }
                ) { Text(tr("Import", "استيراد")) }
            },
            dismissButton = {
                TextButton(onClick = { showLegacyDialog = false }) { Text(tr("Cancel", "إلغاء")) }
            }
        )
    }

    val projTanks = tanks.filter { it.first.projectId == proj.id }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            BentoHeroBanner {
                Text(
                    text = tr("FACILITY PROJECT WORKSPACE", "مساحة عمل المنشأة والمشروع"),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF67E8F9),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = proj.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    GlassStatPill(
                        label = tr("Site / Location", "الموقع"),
                        valueText = proj.siteOrLocation.ifBlank { "—" },
                        accentDotColor = Color(0xFF38BDF8),
                        modifier = Modifier.weight(1f)
                    )
                    GlassStatPill(
                        label = tr("Vessels", "الخزانات"),
                        valueText = "${projTanks.size}",
                        accentDotColor = Color(0xFF34D399),
                        modifier = Modifier.weight(0.6f)
                    )
                }
                if (proj.notes.isNotBlank()) {
                    Text(proj.notes, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.82f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { vm.startNewTankWizard(proj.id) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8), contentColor = Color(0xFF032336))
                    ) {
                        Icon(GamalIcons.PlusCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(tr("Add Tank", "إضافة خزان"), fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onExportPackage(proj.id, proj.name.replace(" ", "_")) },
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Icon(GamalIcons.PackageArchive, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr("Export .gtcproj", "تصدير .gtcproj"))
                    }
                    OutlinedButton(
                        onClick = { showLegacyDialog = true },
                        border = BorderStroke(1.dp, Color(0xFF67E8F9).copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF67E8F9))
                    ) {
                        Text(tr("Legacy Import", "استيراد قديم"))
                    }
                }
            }
        }

        item {
            Text(
                tr("Project Vessels (${projTanks.size})", "خزانات المشروع (${projTanks.size})"),
                style = MaterialTheme.typography.titleMedium
            )
        }

        items(projTanks, key = { it.first.id }) { (te, def) ->
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GeometrySchematicThumbnail(familyId = def.geometry.familyId)
                        Column(Modifier.weight(1f)) {
                            Text("${def.name} (${def.tagNumber})", style = MaterialTheme.typography.titleMedium)
                            Text(
                                GeometryCatalogue.byFamily(def.geometry.familyId).title.get(LocalAppLanguage.current),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            LtrNumericText(
                                text = "rev.${te.revisionNumber}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(onClick = { vm.loadTankIntoWorkspace(def, GamalScreen.CALCULATION_WORKSPACE) }) {
                            Text(tr("Calculate", "حساب"))
                        }
                        FilledTonalButton(onClick = { vm.loadTankIntoWorkspace(def, GamalScreen.DIMENSION_EDITOR) }) {
                            Text(tr("Edit CAD", "تعديل"))
                        }
                        OutlinedButton(onClick = { vm.loadTankIntoWorkspace(def, GamalScreen.VIEWER_3D) }) {
                            Text("3D")
                        }
                        OutlinedButton(onClick = { vm.duplicateTank(te.id) }) {
                            Text(tr("Clone", "استنساخ"))
                        }
                        TextButton(onClick = { vm.deleteTank(te.id) }) {
                            Text(tr("Delete", "حذف"), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// SCREEN 5: Tank Catalogue (Bento Grid / Detailed List Switcher + Filter)
// ============================================================================
private enum class TankCategoryFilter(val labelEn: String, val labelAr: String) {
    ALL("All", "الكل"),
    FAVORITES("Favorites", "المفضلة"),
    HORIZONTAL("Horizontal", "أفقية"),
    VERTICAL("Vertical", "رأسية")
}

@Composable
fun TankLibraryScreen(
    vm: GamalMainViewModel,
    tanks: List<Pair<TankEntity, TankDefinition>>
) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(TankCategoryFilter.ALL) }
    var compactGridMode by remember { mutableStateOf(false) }

    val filtered = tanks.filter { (te, def) ->
        val matchesCat = when (category) {
            TankCategoryFilter.ALL -> true
            TankCategoryFilter.FAVORITES -> te.favorite
            TankCategoryFilter.HORIZONTAL -> def.geometry.orientation == TankOrientation.HORIZONTAL
            TankCategoryFilter.VERTICAL -> def.geometry.orientation == TankOrientation.VERTICAL
        }
        matchesCat && (query.isBlank() ||
            def.name.contains(query, ignoreCase = true) ||
            def.tagNumber.contains(query, ignoreCase = true) ||
            def.geometry.familyId.name.contains(query, ignoreCase = true))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(GamalIcons.SearchLens, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(GamalIcons.CloseCross, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    label = { Text(tr("Search name, tag, or geometry", "بحث بالاسم أو الرمز أو الشكل")) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = { compactGridMode = !compactGridMode },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 52.dp)
                ) {
                    Icon(
                        if (compactGridMode) GamalIcons.ListRows else GamalIcons.GridCards,
                        contentDescription = tr("Toggle Grid / List", "تبديل الشبكة والقائمة"),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (compactGridMode) tr("List", "قائمة") else tr("Grid", "شبكة"),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            SegmentedOptionRow(
                options = TankCategoryFilter.entries,
                selected = category,
                labelProvider = { tr(it.labelEn, it.labelAr) },
                onSelect = { category = it }
            )
        }
        item {
            Button(
                onClick = { vm.startNewTankWizard() },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp)
            ) {
                Icon(GamalIcons.PlusCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(tr("Configure New Tank", "إعداد خزان جديد"), fontWeight = FontWeight.Bold)
            }
        }

        if (compactGridMode) {
            val pairs = filtered.chunked(2)
            items(pairs.size, key = { "grid_$it" }) { rowIdx ->
                val rowItems = pairs[rowIdx]
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    rowItems.forEach { (_, def) ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { vm.loadTankIntoWorkspace(def, GamalScreen.CALCULATION_WORKSPACE) }
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                GeometrySchematicThumbnail(familyId = def.geometry.familyId, modifier = Modifier.fillMaxWidth().height(64.dp))
                                Text(def.tagNumber.ifBlank { "TK" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                                Text(def.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (rowItems.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            items(filtered, key = { it.first.id }) { (te, def) ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GeometrySchematicThumbnail(familyId = def.geometry.familyId)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            def.tagNumber.ifBlank { "TK" },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(def.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(
                                    GeometryCatalogue.byFamily(def.geometry.familyId).title.get(LocalAppLanguage.current),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        tr(def.geometry.orientation.labelEn, def.geometry.orientation.labelAr),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    Text(
                                        "• ${def.fluid.fluidName.ifBlank { tr("Liquid", "سائل") }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = { vm.toggleFavoriteTank(te.id, !te.favorite) }) {
                                GamalInteractiveIcon(
                                    icon = if (te.favorite) GamalIcons.StarFilled else GamalIcons.StarOutline,
                                    selected = te.favorite,
                                    contentDescription = tr("Favorite", "مفضل"),
                                    tint = if (te.favorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
                                    size = 20.dp
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { vm.loadTankIntoWorkspace(def, GamalScreen.CALCULATION_WORKSPACE) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(tr("Calculate", "حساب"), fontWeight = FontWeight.Bold)
                            }
                            FilledTonalButton(
                                onClick = { vm.loadTankIntoWorkspace(def, GamalScreen.VIEWER_3D) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(tr("3D / CAD", "عرض 3D"))
                            }
                            OutlinedButton(
                                onClick = { vm.loadTankIntoWorkspace(def, GamalScreen.CALIBRATION_JOB) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(tr("Strap", "معايرة"))
                            }
                        }
                    }
                }
            }
        }
    }
}
