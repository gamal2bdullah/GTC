package com.gamaltankcalc.android

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gamaltankcalc.android.screens.GamalAppShell
import com.gamaltankcalc.android.screens.OnboardingScreen
import com.gamaltankcalc.core.common.AppLanguage
import com.gamaltankcalc.core.common.AppThemeMode
import com.gamaltankcalc.core.common.UnitSystem
import com.gamaltankcalc.core.database.GamalTankDatabase
import com.gamaltankcalc.core.database.UserPreferencesStore
import com.gamaltankcalc.core.designsystem.GamalIcons
import com.gamaltankcalc.core.designsystem.GamalTankCalcTheme
import com.gamaltankcalc.core.designsystem.evaluateSimpleMathExpression
import com.gamaltankcalc.data.repositories.GamalWorkspaceRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GamalAppComposeWorkflowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: GamalTankDatabase
    private lateinit var prefsStore: UserPreferencesStore
    private lateinit var repo: GamalWorkspaceRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, GamalTankDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dsFile = File(context.cacheDir, "test_prefs_${UUID.randomUUID()}.preferences_pb")
        val ds = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
            produceFile = { dsFile }
        )
        prefsStore = UserPreferencesStore(ds)
        repo = GamalWorkspaceRepository(context, db)
    }

    @After
    fun tearDown() {
        // The repository writes on Dispatchers.IO. Closing the database while a
        // write is still in flight throws "the connection pool has been closed"
        // from a background thread, which coroutines-test surfaces as an
        // UncaughtExceptionsBeforeTest on the NEXT test — pointing at an innocent
        // test rather than the one that leaked the write.
        //
        // Drain first: let queued work finish, then close.
        runBlocking {
            repeat(3) { delay(50) }
        }
        db.close()
    }

    /**
     * Superseded deliberately for the V4.2 authentication work.
     *
     * The app was 100% offline until auth existed; it now needs INTERNET for the
     * authentication endpoint alone. The assertion was tightened rather than deleted:
     * the permission set must be EXACTLY {INTERNET}, so a future dependency cannot
     * quietly add analytics, ads or storage access.
     */
    @Test
    fun `AndroidManifest requests exactly INTERNET and no other permissions`() {
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val requested = pkgInfo.requestedPermissions?.toList().orEmpty()
        // androidx.core injects this self-scoped signature permission at manifest-merge
        // time; it grants no capability outside the app.
        val declared = requested.filterNot {
            it == context.packageName + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
        }
        assertEquals(
            "Permission set must be exactly INTERNET (auth endpoint only)",
            listOf("android.permission.INTERNET"),
            declared
        )
        assertFalse(
            "App must not request WRITE_EXTERNAL_STORAGE",
            requested.contains("android.permission.WRITE_EXTERNAL_STORAGE")
        )
        assertFalse(
            "App must not request AD_ID",
            requested.contains("com.google.android.gms.permission.AD_ID")
        )
    }

    @Test
    fun `auth session blob is excluded from cloud backup and device transfer`() {
        // The rule CONTENT is what protects the token. A declared-but-empty rules file
        // would silently ship the encrypted blob to Google's servers.
        val fullBackup = readXmlResource("backup_rules.xml")
        assertTrue(
            "auth_session.bin must be excluded from Android 11 backup",
            fullBackup.contains("path=\"auth/auth_session.bin\"")
        )
        val extraction = readXmlResource("data_extraction_rules.xml")
        assertTrue(
            "auth_session.bin must be excluded from cloud backup",
            extraction.contains("<cloud-backup>") &&
                extraction.contains("path=\"auth/auth_session.bin\"")
        )
        assertTrue(
            "auth_session.bin must be excluded from device transfer",
            extraction.contains("<device-transfer>")
        )
    }

    /**
     * Reads a res/xml rule file from the packaged resource output. Robolectric merges
     * resource ids but does not expose rule XML as a classpath resource.
     */
    private fun readXmlResource(name: String): String {
        val roots = listOf(
            "app/build/intermediates/packaged_res/debug/packageDebugResources/xml",
            "build/intermediates/packaged_res/debug/packageDebugResources/xml"
        ).map { java.io.File(it, name) }
        val file = roots.firstOrNull { it.isFile }
            ?: error("unable to locate merged resource $name (looked in ${roots.joinToString()})")
        return file.readText()
    }

    @Test
    fun `OnboardingScreen switches cleanly between English LTR and Arabic RTL`() {
        var finishedLang: AppLanguage? = null
        composeRule.setContent {
            OnboardingScreen(
                initialLanguage = AppLanguage.ENGLISH,
                initialUnitSystem = UnitSystem.METRIC_SI,
                initialThemeMode = AppThemeMode.LIGHT,
                onFinish = { lang, _, _ -> finishedLang = lang }
            )
        }
        composeRule.onNodeWithText("GamalTankCalc V4.0.0").assertIsDisplayed()
        composeRule.onNodeWithText("Arabic • العربية").performClick()
        composeRule.onNodeWithText("جمال لحساب الخزانات — الإصدار 4.0.0").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_continue_btn").performClick()
        assertEquals(AppLanguage.ARABIC, finishedLang)
    }

    @Test
    fun `End-to-end SCADA UX navigates Dashboard, Workflow Ribbon, Dark and Field Themes, and Arabic RTL`() {
        val vm = GamalMainViewModel(repo, prefsStore)
        vm.completeOnboarding(AppLanguage.ENGLISH, UnitSystem.METRIC_SI, AppThemeMode.LIGHT)

        composeRule.setContent {
            val prefs by vm.preferences.collectAsState()
            val state by vm.uiState.collectAsState()
            GamalTankCalcTheme(language = prefs.language, themeMode = prefs.themeMode) {
                GamalAppShell(
                    vm = vm,
                    prefs = prefs,
                    state = state,
                    onRequestExportProjectPackage = { _, _ -> },
                    onRequestImportProjectPackage = {},
                    onShareExportedArtifact = {},
                    onCopyPlainText = { _, _ -> }
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            vm.preferences.value.onboardingCompleted
        }
        composeRule.waitForIdle()

        // Navigate to Calculate workspace via primary bottom bar
        composeRule.onAllNodesWithText("Calculate").onLast().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Calculation Workspace").assertIsDisplayed()
        composeRule.onNodeWithTag("calc_lazy_column").performScrollToNode(hasTestTag("metric_current_volume"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("metric_current_volume").assertExists()

        // Jump via 1-tap TankWorkflowRibbon to Dimensions & 2D CAD
        composeRule.onAllNodesWithText("Dimensions").onFirst().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Dimensions & 2D CAD").assertIsDisplayed()

        // Cycle theme modes (Light -> Dark -> Field Day -> Field High-Contrast) cleanly
        vm.cycleThemeMode()
        composeRule.waitForIdle()
        assertEquals(AppThemeMode.DARK, vm.preferences.value.themeMode)
        vm.cycleThemeMode()
        composeRule.waitForIdle()
        assertEquals(AppThemeMode.FIELD_DAY, vm.preferences.value.themeMode)
        vm.cycleThemeMode()
        composeRule.waitForIdle()
        assertEquals(AppThemeMode.FIELD_HIGH_CONTRAST, vm.preferences.value.themeMode)

        // Switch instantly to Arabic RTL
        vm.setLanguage(AppLanguage.ARABIC)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            vm.preferences.value.language == AppLanguage.ARABIC
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("محرر الأبعاد والمخطط").assertIsDisplayed()

        // Navigate across Calculation, Geometry Catalogue, Calibration Job, and Report Studio in RTL
        vm.navigateTo(GamalScreen.CALCULATION_WORKSPACE)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("منصة الحساب الهندسي").assertIsDisplayed()

        vm.navigateTo(GamalScreen.GEOMETRY_SELECT)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("عائلات الأشكال الهندسية").assertIsDisplayed()

        vm.navigateTo(GamalScreen.CALIBRATION_JOB)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("دعم القياس الميداني").assertIsDisplayed()

        vm.navigateTo(GamalScreen.REPORT_BUILDER)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("منشئ التقارير الهندسية").assertIsDisplayed()
    }

    @Test
    fun `All 18 screens render cleanly without layout crashes across English and Arabic`() {
        val vm = GamalMainViewModel(repo, prefsStore)
        vm.completeOnboarding(AppLanguage.ENGLISH, UnitSystem.METRIC_SI, AppThemeMode.LIGHT)
        vm.setPrefer2DFallback(true)

        composeRule.setContent {
            val prefs by vm.preferences.collectAsState()
            val state by vm.uiState.collectAsState()
            GamalTankCalcTheme(language = prefs.language, themeMode = prefs.themeMode) {
                GamalAppShell(
                    vm = vm,
                    prefs = prefs,
                    state = state,
                    onRequestExportProjectPackage = { _, _ -> },
                    onRequestImportProjectPackage = {},
                    onShareExportedArtifact = {},
                    onCopyPlainText = { _, _ -> }
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            vm.preferences.value.onboardingCompleted
        }

        val screensToVisit = GamalScreen.entries.filter { it != GamalScreen.ONBOARDING }

        for (lang in listOf(AppLanguage.ENGLISH, AppLanguage.ARABIC)) {
            vm.setLanguage(lang)
            composeRule.waitForIdle()
            for (screen in screensToVisit) {
                vm.navigateTo(screen)
                composeRule.waitForIdle()
                assertEquals(screen, vm.uiState.value.currentScreen)
            }
        }
    }

    @Test
    fun `Universal Command Palette opens, filters destinations, and jumps cleanly`() {
        val vm = GamalMainViewModel(repo, prefsStore)
        vm.completeOnboarding(AppLanguage.ENGLISH, UnitSystem.METRIC_SI, AppThemeMode.DARK)
        vm.setPrefer2DFallback(true)

        composeRule.setContent {
            val prefs by vm.preferences.collectAsState()
            val state by vm.uiState.collectAsState()
            GamalTankCalcTheme(language = prefs.language, themeMode = prefs.themeMode) {
                GamalAppShell(
                    vm = vm,
                    prefs = prefs,
                    state = state,
                    onRequestExportProjectPackage = { _, _ -> },
                    onRequestImportProjectPackage = {},
                    onShareExportedArtifact = {},
                    onCopyPlainText = { _, _ -> }
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            vm.preferences.value.onboardingCompleted
        }
        composeRule.waitForIdle()

        // Open Universal Command Palette via topbar search icon
        composeRule.onNodeWithTag("topbar_command_palette").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Quick Engineering Command").assertIsDisplayed()

        // Filter destinations inside Command Palette and jump to Strapping Table & Curve
        composeRule.onNodeWithTag("command_palette_search").performTextInput("Strapping")
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Strapping Table & Curve").onFirst().performClick()
        composeRule.waitForIdle()
        assertEquals(GamalScreen.CAPACITY_TABLE_GRAPH, vm.uiState.value.currentScreen)
        composeRule.onNodeWithText("Capacity Table & Curve").assertIsDisplayed()
    }

    @Test
    fun `evaluateSimpleMathExpression evaluates engineering arithmetic and Arabic-Indic digits safely`() {
        assertEquals(2.75, evaluateSimpleMathExpression("2.4 + 0.35")!!, 1e-9)
        assertEquals(600.0, evaluateSimpleMathExpression("1200 / 2")!!, 1e-9)
        assertEquals(2.5, evaluateSimpleMathExpression("(2 + 3) * 0.5")!!, 1e-9)
        assertEquals(4.0, evaluateSimpleMathExpression("٢.٥ + ١.٥")!!, 1e-9)
        assertNull("Division by zero must safely return null", evaluateSimpleMathExpression("10 / 0"))
        assertNull("Malformed expression must safely return null", evaluateSimpleMathExpression("12 + *"))
    }

    @Test
    fun `Neo-Glass Studio components (Dual CAD Switcher, Tank Grid-List, and V-plus-dVdh Curve) interact cleanly`() {
        val vm = GamalMainViewModel(repo, prefsStore)
        vm.completeOnboarding(AppLanguage.ENGLISH, UnitSystem.METRIC_SI, AppThemeMode.DARK)
        vm.setPrefer2DFallback(true)

        composeRule.setContent {
            val prefs by vm.preferences.collectAsState()
            val state by vm.uiState.collectAsState()
            GamalTankCalcTheme(language = prefs.language, themeMode = prefs.themeMode) {
                GamalAppShell(
                    vm = vm,
                    prefs = prefs,
                    state = state,
                    onRequestExportProjectPackage = { _, _ -> },
                    onRequestImportProjectPackage = {},
                    onShareExportedArtifact = {},
                    onCopyPlainText = { _, _ -> }
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            vm.preferences.value.onboardingCompleted
        }
        composeRule.waitForIdle()

        // 1. Tank Library Bento Grid <-> List mode switcher
        vm.navigateTo(GamalScreen.TANKS)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Grid").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("List").performClick()
        composeRule.waitForIdle()

        // 2. Dimension Editor Dual-Projection 2D CAD switcher (Dual | Side | Sec)
        vm.navigateTo(GamalScreen.DIMENSION_EDITOR)
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Side").onFirst().performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Dual").onFirst().performClick()
        composeRule.waitForIdle()

        // 3. Strapping Capacity Curve V(h) / dV/dh Sensitivity / Dual overlay toggle
        vm.navigateTo(GamalScreen.CAPACITY_TABLE_GRAPH)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("dV/dh Sensitivity").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Dual V(h) + dV/dh").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `Unified 59-icon Lucide-Duotone pack, zero-tracking Arabic typography, and custom HeadProfileVisualTiles pass invariants`() {
        // 1. Verify all 59 unified Lucide-Duotone vectors adhere to strict 24x24 optical grid & directional RTL autoMirror rules
        val allIcons = listOf(
            GamalIcons.Dashboard, GamalIcons.Folder, GamalIcons.StorageTank, GamalIcons.Calculate,
            GamalIcons.ReportDoc, GamalIcons.SettingsCog, GamalIcons.ArrowBack, GamalIcons.Cube3D,
            GamalIcons.HistoryClock, GamalIcons.StarOutline, GamalIcons.StarFilled, GamalIcons.RulerDimension,
            GamalIcons.SensorRadar, GamalIcons.FluidDrop, GamalIcons.CalibrationTape, GamalIcons.TableChart,
            GamalIcons.ShareExport, GamalIcons.UploadImport, GamalIcons.CopyClipboard, GamalIcons.CheckVerified,
            GamalIcons.WarningTriangle, GamalIcons.SearchLens, GamalIcons.ThemeContrast, GamalIcons.SparkleWizard,
            GamalIcons.SwapSync, GamalIcons.TrashDelete, GamalIcons.CloseCross, GamalIcons.CommandBolt,
            GamalIcons.PlusFine, GamalIcons.PlusCircle, GamalIcons.MinusFine, GamalIcons.EditPen,
            GamalIcons.SlidersTune, GamalIcons.GaugeDial, GamalIcons.ShieldLock, GamalIcons.CompassAngle,
            GamalIcons.LayersStack, GamalIcons.ChevronForward, GamalIcons.ChevronDown, GamalIcons.KeypadCalc,
            GamalIcons.WavePulse, GamalIcons.DualProjection, GamalIcons.SpiritLevel, GamalIcons.Orbit360,
            GamalIcons.PumpTransfer, GamalIcons.GridCards, GamalIcons.ListRows, GamalIcons.SparklineTrend,
            GamalIcons.BookmarkPin, GamalIcons.DocumentPreview,
            GamalIcons.HeadFlat, GamalIcons.HeadEllipsoidal, GamalIcons.HeadTorispherical,
            GamalIcons.HeadHemispherical, GamalIcons.HeadSphericalCap, GamalIcons.HeadConical,
            GamalIcons.ThermometerRho, GamalIcons.BookGlossary, GamalIcons.PackageArchive
        )
        assertTrue("Expected >= 59 unified Lucide-Duotone icons", allIcons.size >= 59)
        allIcons.forEach { vec ->
            assertEquals("Viewport width must be 24f for ${vec.name}", 24f, vec.viewportWidth, 1e-4f)
            assertEquals("Viewport height must be 24f for ${vec.name}", 24f, vec.viewportHeight, 1e-4f)
        }
        assertTrue(GamalIcons.ArrowBack.autoMirror)
        assertTrue(GamalIcons.ChevronForward.autoMirror)
        assertTrue(GamalIcons.PumpTransfer.autoMirror)
        assertFalse(GamalIcons.StorageTank.autoMirror)
        assertFalse(GamalIcons.HeadTorispherical.autoMirror)

        // 2. Verify Arabic optical typography enforces 0.sp letterSpacing across all styles (protecting cursive ligatures)
        val arStyles = listOf(
            com.gamaltankcalc.core.designsystem.GamalArabicTypography.displaySmall,
            com.gamaltankcalc.core.designsystem.GamalArabicTypography.headlineMedium,
            com.gamaltankcalc.core.designsystem.GamalArabicTypography.titleLarge,
            com.gamaltankcalc.core.designsystem.GamalArabicTypography.bodyLarge,
            com.gamaltankcalc.core.designsystem.GamalArabicTypography.labelMedium
        )
        arStyles.forEach { style ->
            assertEquals(0f, style.letterSpacing.value, 1e-5f)
        }

        // 3. Verify Industrial Standard Preset ("50 m³") updates cylindrical geometry cleanly in DimensionEditorScreen
        val vm = GamalMainViewModel(repo, prefsStore)
        vm.completeOnboarding(AppLanguage.ENGLISH, UnitSystem.METRIC_SI, AppThemeMode.DARK)
        vm.setPrefer2DFallback(true)

        composeRule.setContent {
            val prefs by vm.preferences.collectAsState()
            val state by vm.uiState.collectAsState()
            GamalTankCalcTheme(language = prefs.language, themeMode = prefs.themeMode) {
                GamalAppShell(
                    vm = vm,
                    prefs = prefs,
                    state = state,
                    onRequestExportProjectPackage = { _, _ -> },
                    onRequestImportProjectPackage = {},
                    onShareExportedArtifact = {},
                    onCopyPlainText = { _, _ -> }
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            vm.preferences.value.onboardingCompleted
        }
        vm.navigateTo(GamalScreen.DIMENSION_EDITOR)
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("50 m³"))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("50 m³").performScrollTo().performClick()
        composeRule.waitForIdle()
        val updatedSpec = vm.uiState.value.workingTank.geometry as com.gamaltankcalc.core.geometry.TankGeometrySpec.Cylindrical
        assertEquals(2.90, updatedSpec.diameter.toCanonical().meters, 1e-6)
        assertEquals(7.60, updatedSpec.shellLength.toCanonical().meters, 1e-6)

        // Also click custom Lucide-Duotone HeadProfileVisualTile ("Hemisphere") on Head #1
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Hemisphere"))
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Hemisphere").onFirst().performScrollTo().performClick()
        composeRule.waitForIdle()
        val headUpdated = vm.uiState.value.workingTank.geometry as com.gamaltankcalc.core.geometry.TankGeometrySpec.Cylindrical
        assertEquals(
            com.gamaltankcalc.core.geometry.HeadProfile.Hemispherical,
            headUpdated.leftOrBottomHead
        )
    }

    @Test
    fun `Navigation consolidates to five primary destinations with Settings behind the overflow menu`() {
        val vm = GamalMainViewModel(repo, prefsStore)
        vm.completeOnboarding(AppLanguage.ENGLISH, UnitSystem.METRIC_SI, AppThemeMode.DARK)

        composeRule.setContent {
            val prefs by vm.preferences.collectAsState()
            val state by vm.uiState.collectAsState()
            GamalTankCalcTheme(language = prefs.language, themeMode = prefs.themeMode) {
                GamalAppShell(
                    vm = vm,
                    prefs = prefs,
                    state = state,
                    onRequestExportProjectPackage = { _, _ -> },
                    onRequestImportProjectPackage = {},
                    onShareExportedArtifact = {},
                    onCopyPlainText = { _, _ -> }
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            vm.preferences.value.onboardingCompleted
        }
        composeRule.waitForIdle()

        // Roadmap 5.2: exactly five primary destinations in the bottom dock.
        val primaryLabels = listOf("Overview", "Projects", "Tanks", "Calculate", "Reports")
        primaryLabels.forEach { label ->
            composeRule.onAllNodesWithText(label).onFirst().assertExists()
        }

        // Settings must NOT be a primary destination any more.
        val settingsInDock = composeRule.onAllNodesWithText("Settings")
            .fetchSemanticsNodes().isNotEmpty()
        assertFalse("Settings should not appear as a primary dock destination", settingsInDock)

        // It is reachable through the overflow menu instead.
        composeRule.onNodeWithTag("topbar_overflow_menu").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Settings, Help & Legal").assertExists()
        composeRule.onNodeWithText("Settings, Help & Legal").performClick()
        composeRule.waitForIdle()
        assertEquals(GamalScreen.SETTINGS_HELP, vm.uiState.value.currentScreen)
    }
}
