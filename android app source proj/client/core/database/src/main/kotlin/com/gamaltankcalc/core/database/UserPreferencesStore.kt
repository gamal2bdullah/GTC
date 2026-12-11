package com.gamaltankcalc.core.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.gamaltankcalc.core.common.AppLanguage
import com.gamaltankcalc.core.common.AppThemeMode
import com.gamaltankcalc.core.common.UnitSystem
import com.gamaltankcalc.core.units.LengthUnit
import com.gamaltankcalc.core.units.VolumeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.gamalDataStore: DataStore<Preferences> by preferencesDataStore(name = "gamaltankcalc_prefs_v4")

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val unitSystem: UnitSystem = UnitSystem.METRIC_SI,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val decimalPrecision: Int = 3,
    val defaultLengthUnit: LengthUnit = LengthUnit.METER,
    val defaultVolumeUnit: VolumeUnit = VolumeUnit.LITER,
    val prefer2DViewerFallback: Boolean = false,
    val reduceMotion: Boolean = false,
    val tankLibraryGridMode: Boolean = false,
    val autoOrbit3DDefault: Boolean = false,
    val showAmbientGrid: Boolean = false,
    val defaultOperatorName: String = "",
    val defaultOrganizationName: String = ""
)

class UserPreferencesStore(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.applicationContext.gamalDataStore)

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val LANGUAGE = stringPreferencesKey("app_language")
        val UNIT_SYSTEM = stringPreferencesKey("unit_system")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DECIMAL_PRECISION = intPreferencesKey("decimal_precision")
        val DEFAULT_LENGTH_UNIT = stringPreferencesKey("default_length_unit")
        val DEFAULT_VOLUME_UNIT = stringPreferencesKey("default_volume_unit")
        val PREFER_2D_FALLBACK = booleanPreferencesKey("prefer_2d_fallback")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val TANK_LIBRARY_GRID_MODE = booleanPreferencesKey("tank_library_grid_mode")
        val AUTO_ORBIT_3D_DEFAULT = booleanPreferencesKey("auto_orbit_3d_default")
        val SHOW_AMBIENT_GRID = booleanPreferencesKey("show_ambient_grid")
        val DEFAULT_OPERATOR = stringPreferencesKey("default_operator")
        val DEFAULT_ORG = stringPreferencesKey("default_org")
    }

    val preferencesFlow: Flow<UserPreferences> = dataStore.data.map { prefs ->
        val sys = prefs[Keys.UNIT_SYSTEM]?.let { runCatching { UnitSystem.valueOf(it) }.getOrNull() } ?: UnitSystem.METRIC_SI
        UserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            language = prefs[Keys.LANGUAGE]?.let { AppLanguage.fromTag(it) } ?: AppLanguage.ENGLISH,
            unitSystem = sys,
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() } ?: AppThemeMode.SYSTEM,
            decimalPrecision = (prefs[Keys.DECIMAL_PRECISION] ?: 3).coerceIn(1, 6),
            defaultLengthUnit = prefs[Keys.DEFAULT_LENGTH_UNIT]?.let { runCatching { LengthUnit.valueOf(it) }.getOrNull() }
                ?: if (sys == UnitSystem.METRIC_SI) LengthUnit.METER else LengthUnit.INCH,
            defaultVolumeUnit = prefs[Keys.DEFAULT_VOLUME_UNIT]?.let { runCatching { VolumeUnit.valueOf(it) }.getOrNull() }
                ?: if (sys == UnitSystem.METRIC_SI) VolumeUnit.LITER else VolumeUnit.US_GALLON,
            prefer2DViewerFallback = prefs[Keys.PREFER_2D_FALLBACK] ?: false,
            reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
            tankLibraryGridMode = prefs[Keys.TANK_LIBRARY_GRID_MODE] ?: false,
            autoOrbit3DDefault = prefs[Keys.AUTO_ORBIT_3D_DEFAULT] ?: false,
            showAmbientGrid = prefs[Keys.SHOW_AMBIENT_GRID] ?: false,
            defaultOperatorName = prefs[Keys.DEFAULT_OPERATOR] ?: "",
            defaultOrganizationName = prefs[Keys.DEFAULT_ORG] ?: ""
        )
    }

    suspend fun completeOnboarding(
        language: AppLanguage,
        unitSystem: UnitSystem,
        themeMode: AppThemeMode
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = true
            prefs[Keys.LANGUAGE] = language.tag
            prefs[Keys.UNIT_SYSTEM] = unitSystem.name
            prefs[Keys.THEME_MODE] = themeMode.name
            prefs[Keys.DEFAULT_LENGTH_UNIT] = (if (unitSystem == UnitSystem.METRIC_SI) LengthUnit.METER else LengthUnit.INCH).name
            prefs[Keys.DEFAULT_VOLUME_UNIT] = (if (unitSystem == UnitSystem.METRIC_SI) VolumeUnit.LITER else VolumeUnit.US_GALLON).name
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { it[Keys.LANGUAGE] = language.tag }
    }

    suspend fun setUnitSystem(unitSystem: UnitSystem) {
        dataStore.edit {
            it[Keys.UNIT_SYSTEM] = unitSystem.name
            it[Keys.DEFAULT_LENGTH_UNIT] = (if (unitSystem == UnitSystem.METRIC_SI) LengthUnit.METER else LengthUnit.INCH).name
            it[Keys.DEFAULT_VOLUME_UNIT] = (if (unitSystem == UnitSystem.METRIC_SI) VolumeUnit.LITER else VolumeUnit.US_GALLON).name
        }
    }

    suspend fun setThemeMode(themeMode: AppThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = themeMode.name }
    }

    suspend fun setDecimalPrecision(precision: Int) {
        dataStore.edit { it[Keys.DECIMAL_PRECISION] = precision.coerceIn(1, 6) }
    }

    suspend fun setDefaultDisplayUnits(lengthUnit: LengthUnit, volumeUnit: VolumeUnit) {
        dataStore.edit {
            it[Keys.DEFAULT_LENGTH_UNIT] = lengthUnit.name
            it[Keys.DEFAULT_VOLUME_UNIT] = volumeUnit.name
        }
    }

    suspend fun setPrefer2DFallback(prefer2D: Boolean) {
        dataStore.edit { it[Keys.PREFER_2D_FALLBACK] = prefer2D }
    }

    suspend fun setReduceMotion(reduceMotion: Boolean) {
        dataStore.edit { it[Keys.REDUCE_MOTION] = reduceMotion }
    }

    suspend fun setTankLibraryGridMode(gridMode: Boolean) {
        dataStore.edit { it[Keys.TANK_LIBRARY_GRID_MODE] = gridMode }
    }

    suspend fun setAutoOrbit3DDefault(autoOrbit: Boolean) {
        dataStore.edit { it[Keys.AUTO_ORBIT_3D_DEFAULT] = autoOrbit }
    }

    suspend fun setShowAmbientGrid(showGrid: Boolean) {
        dataStore.edit { it[Keys.SHOW_AMBIENT_GRID] = showGrid }
    }

    suspend fun setDefaultIdentity(operatorName: String, organizationName: String) {
        dataStore.edit {
            it[Keys.DEFAULT_OPERATOR] = operatorName
            it[Keys.DEFAULT_ORG] = organizationName
        }
    }
}
