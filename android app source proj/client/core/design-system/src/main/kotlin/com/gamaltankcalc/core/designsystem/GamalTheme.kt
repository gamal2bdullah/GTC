package com.gamaltankcalc.core.designsystem

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.gamaltankcalc.core.common.AppLanguage
import com.gamaltankcalc.core.common.AppThemeMode

/**
 * Window size classes aligned with Android Material 3 Adaptive breakpoints:
 * COMPACT (< 600dp), MEDIUM (600dp..839dp), EXPANDED (>= 840dp).
 */
enum class GamalWindowWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED;

    val isTabletOrWider: Boolean get() = this != COMPACT
}

@Immutable
data class GamalWindowLayoutInfo(
    val widthClass: GamalWindowWidthClass = GamalWindowWidthClass.COMPACT,
    val widthDp: Dp = 390.dp,
    val heightDp: Dp = 844.dp,
    val isLandscape: Boolean = false
) {
    val useNavigationRail: Boolean
        get() = widthClass != GamalWindowWidthClass.COMPACT || (isLandscape && widthDp >= 600.dp)
    val useSplitWorkspace: Boolean
        get() = widthClass == GamalWindowWidthClass.EXPANDED || (widthClass == GamalWindowWidthClass.MEDIUM && isLandscape) || (isLandscape && widthDp >= 720.dp)
}

fun computeWindowLayoutInfo(maxWidth: Dp, maxHeight: Dp): GamalWindowLayoutInfo {
    val widthClass = when {
        maxWidth >= 840.dp -> GamalWindowWidthClass.EXPANDED
        maxWidth >= 600.dp -> GamalWindowWidthClass.MEDIUM
        else -> GamalWindowWidthClass.COMPACT
    }
    return GamalWindowLayoutInfo(
        widthClass = widthClass,
        widthDp = maxWidth,
        heightDp = maxHeight,
        isLandscape = maxWidth > maxHeight
    )
}

/**
 * Functional, overshoot-free engineering motion system honoring Reduce Motion.
 * Avoids bouncy spring overshoot on numeric inputs, gauges, and tables.
 */
object GamalExpressiveMotion {
    fun <T> spatialSnappy(reduceMotion: Boolean = false): SpringSpec<T> =
        if (reduceMotion) spring(dampingRatio = 1.0f, stiffness = 4500f)
        else spring(dampingRatio = 0.94f, stiffness = 1100f)

    fun <T> spatialGentle(reduceMotion: Boolean = false): SpringSpec<T> =
        if (reduceMotion) spring(dampingRatio = 1.0f, stiffness = 4500f)
        else spring(dampingRatio = 0.96f, stiffness = 620f)

    fun <T> criticalDamped(reduceMotion: Boolean = false): SpringSpec<T> =
        if (reduceMotion) spring(dampingRatio = 1.0f, stiffness = 5000f)
        else spring(dampingRatio = 1.0f, stiffness = 980f)

    fun <T> effectsSmooth(reduceMotion: Boolean = false): SpringSpec<T> =
        if (reduceMotion) spring(dampingRatio = 1.0f, stiffness = 5000f)
        else spring(dampingRatio = 1.0f, stiffness = 1400f)
}

/**
 * GAMALTANKCALC — INDUSTRIAL PRECISION WORKSPACE Metrics & Radius Scale:
 * Restrained industrial geometry: 18dp hero/major cards, 14dp standard cards, 12dp controls, 8dp badges,
 * strict 48dp minimum interactive touch target, and responsive screen/card padding.
 */
object GamalStudioMetrics {
    val OuterCardRadius: Dp = 18.dp
    val MediumCardRadius: Dp = 14.dp
    val InnerControlRadius: Dp = 12.dp
    val MicroBadgeRadius: Dp = 8.dp

    val MinTouchTarget: Dp = 48.dp
    val ScreenPadding: Dp = 16.dp
    val BentoGutter: Dp = 12.dp
    val CardPadding: Dp = 16.dp
    val MicroGap: Dp = 8.dp

    fun horizontalPadding(widthClass: GamalWindowWidthClass): Dp = when (widthClass) {
        GamalWindowWidthClass.COMPACT -> 16.dp
        GamalWindowWidthClass.MEDIUM -> 20.dp
        GamalWindowWidthClass.EXPANDED -> 24.dp
    }

    fun cardPadding(widthClass: GamalWindowWidthClass): Dp = when (widthClass) {
        GamalWindowWidthClass.COMPACT -> 16.dp
        GamalWindowWidthClass.MEDIUM, GamalWindowWidthClass.EXPANDED -> 20.dp
    }
}

@Immutable
data class GamalSemanticColors(
    val isDark: Boolean,
    val isFieldMode: Boolean,
    val validatedBg: Color,
    val validatedFg: Color,
    val warningBg: Color,
    val warningFg: Color,
    val dangerBg: Color,
    val dangerFg: Color,
    val neutralBg: Color,
    val neutralFg: Color,
    val blueprintBg: Color,
    val blueprintGridMajor: Color,
    val blueprintGridMinor: Color,
    val liquidTop: Color,
    val liquidBottom: Color,
    val liquidMeniscus: Color,
    val deadZoneTint: Color,
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color,
    val onHero: Color,
    val heroMeshLine: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val dockGlassBg: Color,
    val dockGlassBorder: Color,
    val cardSpecularTop: Color,
    val auroraPrimary: Color,
    val auroraSecondary: Color,
    val accentCyan: Color,
    val accentEmerald: Color,
    val accentAmber: Color,
    val accentViolet: Color,
    val ullageTrack: Color
)

private val LightSemanticColors = GamalSemanticColors(
    isDark = false,
    isFieldMode = false,
    validatedBg = Color(0xFFDCFCE7),
    validatedFg = Color(0xFF14532D),
    warningBg = Color(0xFFFEF3C7),
    warningFg = Color(0xFF78350F),
    dangerBg = Color(0xFFFEE2E2),
    dangerFg = Color(0xFF991B1B),
    neutralBg = Color(0xFFE5ECF3),
    neutralFg = Color(0xFF2B3B4E),
    blueprintBg = Color(0xFF071525),
    blueprintGridMajor = Color(0xFF1E3A5F).copy(alpha = 0.55f),
    blueprintGridMinor = Color(0xFF1E3A5F).copy(alpha = 0.22f),
    liquidTop = Color(0xFF0EA5E9).copy(alpha = 0.90f),
    liquidBottom = Color(0xFF0369A1).copy(alpha = 0.96f),
    liquidMeniscus = Color(0xFFE0F2FE),
    deadZoneTint = Color(0xFFD97706).copy(alpha = 0.42f),
    heroStart = Color(0xFF082038),
    heroMid = Color(0xFF0B3559),
    heroEnd = Color(0xFF0F4C7A),
    onHero = Color(0xFFF8FAFC),
    heroMeshLine = Color(0xFF38BDF8).copy(alpha = 0.08f),
    glassSurface = Color(0xFFFFFFFF),
    glassBorder = Color(0xFFCBD5E1),
    dockGlassBg = Color(0xFFFFFFFF),
    dockGlassBorder = Color(0xFFCBD5E1),
    cardSpecularTop = Color(0xFFE2E8F0),
    auroraPrimary = Color(0xFF0284C7).copy(alpha = 0.04f),
    auroraSecondary = Color(0xFF0D9488).copy(alpha = 0.03f),
    accentCyan = Color(0xFF0277BD),
    accentEmerald = Color(0xFF047857),
    accentAmber = Color(0xFFB45309),
    accentViolet = Color(0xFF5B21B6),
    ullageTrack = Color(0xFFCBD5E1)
)

private val DarkSemanticColors = GamalSemanticColors(
    isDark = true,
    isFieldMode = false,
    validatedBg = Color(0xFF064E3B),
    validatedFg = Color(0xFFA7F3D0),
    warningBg = Color(0xFF573305),
    warningFg = Color(0xFFFDE68A),
    dangerBg = Color(0xFF5C1515),
    dangerFg = Color(0xFFFECACA),
    neutralBg = Color(0xFF1B2738),
    neutralFg = Color(0xFFD2DCE8),
    blueprintBg = Color(0xFF060E18),
    blueprintGridMajor = Color(0xFF244366).copy(alpha = 0.62f),
    blueprintGridMinor = Color(0xFF244366).copy(alpha = 0.25f),
    liquidTop = Color(0xFF38BDF8).copy(alpha = 0.90f),
    liquidBottom = Color(0xFF0369A1).copy(alpha = 0.96f),
    liquidMeniscus = Color(0xFFE0F2FE),
    deadZoneTint = Color(0xFFFBBF24).copy(alpha = 0.38f),
    heroStart = Color(0xFF0B1624),
    heroMid = Color(0xFF10253D),
    heroEnd = Color(0xFF153759),
    onHero = Color(0xFFF1F5F9),
    heroMeshLine = Color(0xFF67C6F2).copy(alpha = 0.09f),
    glassSurface = Color(0xFF142030),
    glassBorder = Color(0xFF293B52),
    dockGlassBg = Color(0xFF0E1724),
    dockGlassBorder = Color(0xFF25374D),
    cardSpecularTop = Color(0xFF293B52),
    auroraPrimary = Color(0xFF67C6F2).copy(alpha = 0.05f),
    auroraSecondary = Color(0xFF2DD4BF).copy(alpha = 0.04f),
    accentCyan = Color(0xFF67C6F2),
    accentEmerald = Color(0xFF34D399),
    accentAmber = Color(0xFFFBBF24),
    accentViolet = Color(0xFFA78BFA),
    ullageTrack = Color(0xFF243449)
)

/**
 * Field Daylight Semantic Tokens: Ultra-crisp light mode for outdoor site work, zero specular
 * glare, thick legible borders, and >= 7:1 text contrast on neutral daylight surfaces.
 */
private val FieldDaySemanticColors = GamalSemanticColors(
    isDark = false,
    isFieldMode = true,
    validatedBg = Color(0xFFD1FAE5),
    validatedFg = Color(0xFF064E3B),
    warningBg = Color(0xFFFEF08A),
    warningFg = Color(0xFF713F12),
    dangerBg = Color(0xFFFECACA),
    dangerFg = Color(0xFF7F1D1D),
    neutralBg = Color(0xFFDCE5EF),
    neutralFg = Color(0xFF0F172A),
    blueprintBg = Color(0xFF08192B),
    blueprintGridMajor = Color(0xFF38BDF8).copy(alpha = 0.55f),
    blueprintGridMinor = Color(0xFF38BDF8).copy(alpha = 0.24f),
    liquidTop = Color(0xFF0284C7),
    liquidBottom = Color(0xFF075985),
    liquidMeniscus = Color(0xFFFFFFFF),
    deadZoneTint = Color(0xFFD97706).copy(alpha = 0.52f),
    heroStart = Color(0xFF06253F),
    heroMid = Color(0xFF073457),
    heroEnd = Color(0xFF094470),
    onHero = Color(0xFFFFFFFF),
    heroMeshLine = Color.Transparent,
    glassSurface = Color(0xFFFFFFFF),
    glassBorder = Color(0xFF475569),
    dockGlassBg = Color(0xFFFFFFFF),
    dockGlassBorder = Color(0xFF475569),
    cardSpecularTop = Color(0xFF64748B),
    auroraPrimary = Color.Transparent,
    auroraSecondary = Color.Transparent,
    accentCyan = Color(0xFF035388),
    accentEmerald = Color(0xFF065F46),
    accentAmber = Color(0xFF92400E),
    accentViolet = Color(0xFF4C1D95),
    ullageTrack = Color(0xFF94A3B8)
)

/**
 * Field Night Semantic Tokens: Restrained high-visibility dark slate (#111820) avoiding pure
 * #000000 halation while maintaining unambiguous luminous status cues for low-light tank farms.
 */
private val FieldNightSemanticColors = GamalSemanticColors(
    isDark = true,
    isFieldMode = true,
    validatedBg = Color(0xFF064E3B),
    validatedFg = Color(0xFF6EE7B7),
    warningBg = Color(0xFF4A2B00),
    warningFg = Color(0xFFFFD54A),
    dangerBg = Color(0xFF541010),
    dangerFg = Color(0xFFFF8A8A),
    neutralBg = Color(0xFF1A2533),
    neutralFg = Color(0xFFF5F8FA),
    blueprintBg = Color(0xFF091018),
    blueprintGridMajor = Color(0xFF24D5D0).copy(alpha = 0.45f),
    blueprintGridMinor = Color(0xFF24D5D0).copy(alpha = 0.18f),
    liquidTop = Color(0xFF24D5D0).copy(alpha = 0.92f),
    liquidBottom = Color(0xFF0284C7).copy(alpha = 0.98f),
    liquidMeniscus = Color(0xFFFFFFFF),
    deadZoneTint = Color(0xFFFFD54A).copy(alpha = 0.50f),
    heroStart = Color(0xFF0D1724),
    heroMid = Color(0xFF122336),
    heroEnd = Color(0xFF17304A),
    onHero = Color(0xFFF5F8FA),
    heroMeshLine = Color.Transparent,
    glassSurface = Color(0xFF17222F),
    glassBorder = Color(0xFF567391),
    dockGlassBg = Color(0xFF111820),
    dockGlassBorder = Color(0xFF567391),
    cardSpecularTop = Color(0xFF567391),
    auroraPrimary = Color.Transparent,
    auroraSecondary = Color.Transparent,
    accentCyan = Color(0xFF24D5D0),
    accentEmerald = Color(0xFF4ADE80),
    accentAmber = Color(0xFFFFD54A),
    accentViolet = Color(0xFFC4B5FD),
    ullageTrack = Color(0xFF263547)
)

private val LightIndustrialColors = lightColorScheme(
    primary = Color(0xFF0B4F7C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6EAFB),
    onPrimaryContainer = Color(0xFF05243B),
    secondary = Color(0xFF0F766E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF042F2E),
    tertiary = Color(0xFFB45309),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF451A03),
    background = Color(0xFFF3F6F9),
    onBackground = Color(0xFF0E1724),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0E1724),
    surfaceVariant = Color(0xFFE4ECF4),
    onSurfaceVariant = Color(0xFF334155),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFEEF3F8),
    surfaceContainerHigh = Color(0xFFE3EBF3),
    surfaceContainerHighest = Color(0xFFD7E2EE),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFFCBD5E1),
    error = Color(0xFFC81E1E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkIndustrialColors = darkColorScheme(
    primary = Color(0xFF67C6F2),
    onPrimary = Color(0xFF042436),
    primaryContainer = Color(0xFF113852),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF113B42),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF3E2200),
    tertiaryContainer = Color(0xFF573305),
    onTertiaryContainer = Color(0xFFFEF0C7),
    background = Color(0xFF0A111B),
    onBackground = Color(0xFFE8EEF5),
    surface = Color(0xFF101A28),
    onSurface = Color(0xFFE8EEF5),
    surfaceVariant = Color(0xFF1A283B),
    onSurfaceVariant = Color(0xFFB8C7D9),
    surfaceContainerLowest = Color(0xFF070D15),
    surfaceContainerLow = Color(0xFF0E1622),
    surfaceContainer = Color(0xFF142030),
    surfaceContainerHigh = Color(0xFF1B2A3E),
    surfaceContainerHighest = Color(0xFF23354E),
    outline = Color(0xFF526680),
    outlineVariant = Color(0xFF26374D),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF5C1515),
    onErrorContainer = Color(0xFFFECACA)
)

private val FieldDayIndustrialColors = lightColorScheme(
    primary = Color(0xFF04385C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC7E4FA),
    onPrimaryContainer = Color(0xFF021B2E),
    secondary = Color(0xFF065F46),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF022C22),
    tertiary = Color(0xFF92400E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFEF08A),
    onTertiaryContainer = Color(0xFF3B1806),
    background = Color(0xFFF4F7FA),
    onBackground = Color(0xFF050D17),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF050D17),
    surfaceVariant = Color(0xFFDCE5EF),
    onSurfaceVariant = Color(0xFF1E293B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFE9EFF6),
    surfaceContainerHigh = Color(0xFFDCE5EF),
    surfaceContainerHighest = Color(0xFFCBD8E6),
    outline = Color(0xFF475569),
    outlineVariant = Color(0xFF94A3B8),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFECACA),
    onErrorContainer = Color(0xFF450A0A)
)

private val FieldNightIndustrialColors = darkColorScheme(
    primary = Color(0xFF24D5D0),
    onPrimary = Color(0xFF022423),
    primaryContainer = Color(0xFF0A4346),
    onPrimaryContainer = Color(0xFFF5F8FA),
    secondary = Color(0xFF4ADE80),
    onSecondary = Color(0xFF032410),
    secondaryContainer = Color(0xFF084220),
    onSecondaryContainer = Color(0xFFF5F8FA),
    tertiary = Color(0xFFFFD54A),
    onTertiary = Color(0xFF241A00),
    tertiaryContainer = Color(0xFF4A3600),
    onTertiaryContainer = Color(0xFFF5F8FA),
    background = Color(0xFF111820),
    onBackground = Color(0xFFF5F8FA),
    surface = Color(0xFF16202B),
    onSurface = Color(0xFFF5F8FA),
    surfaceVariant = Color(0xFF1F2D3D),
    onSurfaceVariant = Color(0xFFDCE5EF),
    surfaceContainerLowest = Color(0xFF0C1218),
    surfaceContainerLow = Color(0xFF131C26),
    surfaceContainer = Color(0xFF192431),
    surfaceContainerHigh = Color(0xFF212F40),
    surfaceContainerHighest = Color(0xFF2A3B50),
    outline = Color(0xFF7D97B3),
    outlineVariant = Color(0xFF3E546D),
    error = Color(0xFFFF7A7A),
    onError = Color(0xFF2B0404),
    errorContainer = Color(0xFF591212),
    onErrorContainer = Color(0xFFFFFFFF)
)

val GamalShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

val GamalTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.1).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        lineHeight = 22.5.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 20.5.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        fontFeatureSettings = "tnum"
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.5.sp,
        fontFeatureSettings = "tnum"
    )
)

/**
 * Native Arabic Typography Scale:
 * Strictly 0.sp letterSpacing so cursive Arabic joins never fracture, +0.8..1.0sp optical size
 * boost, and generous line-height so ascenders/descenders and harakat never clip.
 */
val GamalArabicTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 27.sp,
        lineHeight = 39.sp,
        letterSpacing = 0.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.8.sp,
        lineHeight = 33.5.sp,
        letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.8.sp,
        lineHeight = 28.5.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 25.5.sp,
        letterSpacing = 0.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.2.sp,
        lineHeight = 22.5.sp,
        letterSpacing = 0.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.8.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.2.sp,
        lineHeight = 23.5.sp,
        letterSpacing = 0.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.8.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.6.sp,
        lineHeight = 20.5.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.4.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.4.sp,
        lineHeight = 17.5.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    )
)

val TabularHeroXLStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Bold,
    fontSize = 27.sp,
    lineHeight = 32.sp,
    letterSpacing = (-0.4).sp,
    fontFeatureSettings = "tnum"
)

val TabularHeroDisplayStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Bold,
    fontSize = 24.sp,
    lineHeight = 29.sp,
    letterSpacing = (-0.3).sp,
    fontFeatureSettings = "tnum"
)

val TabularValueLargeStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Bold,
    fontSize = 19.5.sp,
    lineHeight = 24.sp,
    letterSpacing = (-0.2).sp,
    fontFeatureSettings = "tnum"
)

val TabularValueTextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.SemiBold,
    fontSize = 15.5.sp,
    lineHeight = 21.sp,
    fontFeatureSettings = "tnum"
)

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ENGLISH }
val LocalGamalSemanticColors = staticCompositionLocalOf { LightSemanticColors }
val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalShowAmbientGrid = staticCompositionLocalOf { false }
val LocalGamalWindowLayout = staticCompositionLocalOf { GamalWindowLayoutInfo() }

/**
 * Enables non-essential ambient motion only when not in preview, not under Robolectric,
 * and not disabled by user Reduce Motion preference.
 */
val LocalEnableAmbientAnimations = staticCompositionLocalOf { false }

@Composable
fun tr(en: String, ar: String): String =
    if (LocalAppLanguage.current == AppLanguage.ARABIC) ar else en

private tailrec fun Context.findActivityWindow(): android.view.Window? = when (this) {
    is Activity -> window
    is ContextWrapper -> baseContext.findActivityWindow()
    else -> null
}

/**
 * Z0 Base Workspace Surface: calm, distraction-free solid surface with optional subtle
 * architectural reference dots only when explicitly enabled by user preference.
 */
@Composable
fun GamalAmbientStudioBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val sem = LocalGamalSemanticColors.current
    val showGrid = LocalShowAmbientGrid.current && !LocalReduceMotion.current && !sem.isFieldMode
    val bgColor = MaterialTheme.colorScheme.background
    val dotTint = MaterialTheme.colorScheme.onBackground.copy(alpha = if (sem.isDark) 0.038f else 0.032f)

    Box(modifier = modifier.fillMaxSize().background(bgColor)) {
        if (showGrid) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val step = 32.dp.toPx()
                if (w > 0f && h > 0f && step >= 12f) {
                    var x = step * 0.5f
                    while (x < w) {
                        var y = step * 0.5f
                        while (y < h) {
                            drawCircle(color = dotTint, radius = 1.0f, center = Offset(x, y))
                            y += step
                        }
                        x += step
                    }
                }
            }
        }
        content()
    }
}

/**
 * Renders numeric values, coordinates, and engineering unit expressions strictly in LTR order
 * even when the surrounding Arabic UI is in RTL layout direction, preventing sign/decimal inversion.
 */
@Composable
fun LtrNumericText(
    text: String,
    style: TextStyle = TabularValueTextStyle,
    color: Color = Color.Unspecified,
    maxLines: Int = 1,
    modifier: Modifier = Modifier
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            text = text,
            style = style,
            color = color,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
    }
}

@Composable
fun GamalTankCalcTheme(
    language: AppLanguage = AppLanguage.ENGLISH,
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    reduceMotion: Boolean = false,
    showAmbientGrid: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val (colors, semantic) = when (themeMode) {
        AppThemeMode.LIGHT -> LightIndustrialColors to LightSemanticColors
        AppThemeMode.DARK -> DarkIndustrialColors to DarkSemanticColors
        AppThemeMode.FIELD_DAY -> FieldDayIndustrialColors to FieldDaySemanticColors
        AppThemeMode.FIELD_HIGH_CONTRAST -> FieldNightIndustrialColors to FieldNightSemanticColors
        AppThemeMode.SYSTEM -> if (systemDark) {
            DarkIndustrialColors to DarkSemanticColors
        } else {
            LightIndustrialColors to LightSemanticColors
        }
    }
    val direction = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val activeTypography = if (language == AppLanguage.ARABIC) GamalArabicTypography else GamalTypography
    val inPreview = LocalInspectionMode.current
    val isRobolectric = Build.FINGERPRINT.orEmpty().contains("robolectric", ignoreCase = true)
    val ambientEnabled = !inPreview && !isRobolectric && !reduceMotion

    val view = LocalView.current
    if (!inPreview) {
        SideEffect {
            val window = view.context.findActivityWindow()
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !semantic.isDark
                controller.isAppearanceLightNavigationBars = !semantic.isDark
            }
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides direction,
        LocalAppLanguage provides language,
        LocalGamalSemanticColors provides semantic,
        LocalReduceMotion provides reduceMotion,
        LocalShowAmbientGrid provides showAmbientGrid,
        LocalEnableAmbientAnimations provides ambientEnabled
    ) {
        MaterialTheme(
            colorScheme = colors,
            shapes = GamalShapes,
            typography = activeTypography
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val layoutInfo = computeWindowLayoutInfo(maxWidth = maxWidth, maxHeight = maxHeight)
                CompositionLocalProvider(LocalGamalWindowLayout provides layoutInfo) {
                    content()
                }
            }
        }
    }
}
