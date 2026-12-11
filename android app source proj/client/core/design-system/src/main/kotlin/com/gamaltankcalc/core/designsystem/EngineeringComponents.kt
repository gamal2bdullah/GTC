package com.gamaltankcalc.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamaltankcalc.core.common.*
import com.gamaltankcalc.core.geometry.Point2D
import com.gamaltankcalc.core.geometry.Tank2DDiagramModel
import com.gamaltankcalc.core.geometry.TankGeometryFamilyId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.ReplaceWith

// ============================================================================
// 0. Deterministic-Test-Safe Ambient Wave & Pulse Driver
// ============================================================================

@Composable
fun rememberAmbientWavePhase(): Float {
    val enabled = LocalEnableAmbientAnimations.current
    if (!enabled) return 0.85f
    val transition = rememberInfiniteTransition(label = "ambient_wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    return phase
}

@Composable
fun rememberAmbientPulseAlpha(): Float {
    val enabled = LocalEnableAmbientAnimations.current
    if (!enabled) return 0.75f
    val transition = rememberInfiniteTransition(label = "ambient_pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    return alpha
}

// ============================================================================
// 1. Precision Status & Maturity Telemetry Chips
// ============================================================================

@Composable
fun CalculationStatusChip(status: CalculationStatus, modifier: Modifier = Modifier) {
    val lang = LocalAppLanguage.current
    val sem = LocalGamalSemanticColors.current
    val pulse = rememberAmbientPulseAlpha()
    val (bg, fg) = when (status) {
        CalculationStatus.VALIDATED -> sem.validatedBg to sem.validatedFg
        CalculationStatus.VALID_WITH_WARNINGS -> sem.warningBg to sem.warningFg
        CalculationStatus.NON_CONVERGENT -> sem.dangerBg to sem.dangerFg
        CalculationStatus.INVALID_INPUT -> sem.dangerBg to sem.dangerFg
        CalculationStatus.UNSUPPORTED_CONFIGURATION -> sem.neutralBg to sem.neutralFg
    }
    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.38f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(fg.copy(alpha = 0.28f * pulse))
                )
                Box(
                    modifier = Modifier
                        .size(6.5.dp)
                        .clip(CircleShape)
                        .background(fg)
                )
            }
            Text(
                text = if (lang == AppLanguage.ARABIC) status.labelAr else status.labelEn,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun MaturityBadgeChip(maturity: FeatureMaturityStatus, modifier: Modifier = Modifier) {
    val lang = LocalAppLanguage.current
    val sem = LocalGamalSemanticColors.current
    val (bg, fg) = when (maturity) {
        FeatureMaturityStatus.IMPLEMENTED_AND_VALIDATED -> sem.validatedBg to sem.validatedFg
        FeatureMaturityStatus.IMPLEMENTED_NOT_FULLY_VALIDATED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        FeatureMaturityStatus.PARTIALLY_IMPLEMENTED -> sem.warningBg to sem.warningFg
        FeatureMaturityStatus.PLANNED_FOR_LATER_4X -> sem.neutralBg to sem.neutralFg
        FeatureMaturityStatus.UNSUPPORTED -> sem.dangerBg to sem.dangerFg
    }
    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.30f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.5.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            Text(
                text = if (lang == AppLanguage.ARABIC) maturity.badgeAr else maturity.badgeEn,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

// ============================================================================
// 2. Neo-Glass Aurora Bento Hero Banner & Glass Telemetry Pills
// ============================================================================

@Composable
fun BentoHeroBanner(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val sem = LocalGamalSemanticColors.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.38f)),
        shadowElevation = 5.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(sem.heroStart, sem.heroMid, sem.heroEnd),
                        start = Offset.Zero,
                        end = Offset(1000f, 700f)
                    )
                )
                .drawBehind {
                    // Precision CAD Grid + Dual Aurora Glow Orbs + Corner Reticles
                    val step = 26.dp.toPx()
                    var x = 0f
                    while (x <= size.width) {
                        drawLine(sem.heroMeshLine, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                        x += step
                    }
                    var y = 0f
                    while (y <= size.height) {
                        drawLine(sem.heroMeshLine, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        y += step
                    }
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.25f), Color.Transparent),
                            center = Offset(size.width * 0.86f, size.height * 0.18f),
                            radius = size.maxDimension * 0.58f
                        ),
                        radius = size.maxDimension * 0.58f,
                        center = Offset(size.width * 0.86f, size.height * 0.18f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF2DD4BF).copy(alpha = 0.14f), Color.Transparent),
                            center = Offset(size.width * 0.12f, size.height * 0.88f),
                            radius = size.maxDimension * 0.45f
                        ),
                        radius = size.maxDimension * 0.45f,
                        center = Offset(size.width * 0.12f, size.height * 0.88f)
                    )
                    // Top Specular Glass Rim
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.44f), Color.Transparent)
                        ),
                        start = Offset(0f, 1f),
                        end = Offset(size.width, 1f),
                        strokeWidth = 1.6f
                    )
                    // CAD Corner Reticles
                    val rLen = 10.dp.toPx()
                    val rPad = 8.dp.toPx()
                    val rCol = Color(0xFF7DD3FC).copy(alpha = 0.42f)
                    drawLine(rCol, Offset(rPad, rPad), Offset(rPad + rLen, rPad), 1.4f)
                    drawLine(rCol, Offset(rPad, rPad), Offset(rPad, rPad + rLen), 1.4f)
                    drawLine(rCol, Offset(size.width - rPad, rPad), Offset(size.width - rPad - rLen, rPad), 1.4f)
                    drawLine(rCol, Offset(size.width - rPad, rPad), Offset(size.width - rPad, rPad + rLen), 1.4f)
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content
            )
        }
    }
}

@Composable
fun GlassStatPill(
    label: String,
    valueText: String,
    accentDotColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val sem = LocalGamalSemanticColors.current
    Surface(
        color = sem.glassSurface,
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(1.dp, sem.glassBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (accentDotColor != null) {
                    Box(
                        modifier = Modifier
                            .size(6.5.dp)
                            .clip(CircleShape)
                            .background(accentDotColor)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = sem.onHero.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            LtrNumericText(
                text = valueText,
                style = TabularValueTextStyle.copy(fontSize = 14.4.sp),
                color = sem.onHero
            )
        }
    }
}

// ============================================================================
// 3. Architectural Section Cards, Action Tiles & Bento KPI Metric Tiles
// ============================================================================

@Composable
fun EngineeringSectionCard(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    badgeText: String? = null,
    collapsible: Boolean = false,
    initiallyExpanded: Boolean = true,
    trailingHeader: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by rememberSaveable(title) { mutableStateOf(initiallyExpanded) }
    val sem = LocalGamalSemanticColors.current
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = GamalExpressiveMotion.spatialSnappy(),
        label = "sec_chevron"
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(GamalStudioMetrics.OuterCardRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Precision Luminous Top Specular Rim
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                accentColor,
                                sem.cardSpecularTop.copy(alpha = 0.65f),
                                accentColor.copy(alpha = 0.08f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier.padding(GamalStudioMetrics.CardPadding),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (icon != null) {
                        GamalDuotoneOrb(
                            icon = icon,
                            accentColor = accentColor,
                            selected = true,
                            orbSize = 40.dp,
                            iconSize = 20.dp
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (!badgeText.isNullOrBlank()) {
                                Surface(
                                    color = accentColor.copy(alpha = 0.14f),
                                    contentColor = accentColor,
                                    shape = RoundedCornerShape(GamalStudioMetrics.MicroBadgeRadius),
                                    border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.28f))
                                ) {
                                    LtrNumericText(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = accentColor,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                                    )
                                }
                            }
                        }
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    trailingHeader?.invoke()
                    if (collapsible) {
                        IconButton(
                            onClick = { expanded = !expanded },
                            modifier = Modifier
                                .size(GamalStudioMetrics.MinTouchTarget)
                                .semantics {
                        contentDescription = "Expand / Collapse section"
                    }
                        ) {
                            Icon(
                                imageVector = GamalIcons.ChevronDown,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer { rotationZ = chevronRot }
                            )
                        }
                    }
                }
                androidx.compose.animation.AnimatedVisibility(visible = !collapsible || expanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(13.dp), content = content)
                }
            }
        }
    }
}

@Composable
fun ActionTileCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    badgePill: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
        modifier = modifier.defaultMinSize(minHeight = 82.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accentColor.copy(alpha = 0.13f), Color.Transparent),
                            center = Offset(0f, 0f),
                            radius = size.maxDimension * 0.80f
                        ),
                        radius = size.maxDimension * 0.80f,
                        center = Offset(0f, 0f)
                    )
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 13.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Surface(
                    color = accentColor.copy(alpha = 0.14f),
                    contentColor = accentColor,
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.30f)),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (!badgePill.isNullOrBlank()) {
                            Surface(
                                color = accentColor.copy(alpha = 0.14f),
                                contentColor = accentColor,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                LtrNumericText(
                                    text = badgePill,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = accentColor,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun EngineeringMetricTile(
    label: String,
    valueText: String,
    unitSymbol: String,
    subtitle: String? = null,
    highlight: Boolean = false,
    icon: ImageVector? = null,
    progressFraction: Float? = null,
    modifier: Modifier = Modifier
) {
    val accent = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    val containerBg = if (highlight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    val borderCol = if (highlight) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.78f)

    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerBg),
        elevation = CardDefaults.cardElevation(defaultElevation = if (highlight) 3.5.dp else 1.5.dp),
        border = BorderStroke(1.dp, borderCol)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = if (highlight) 0.18f else 0.08f), Color.Transparent),
                            center = Offset(size.width, 0f),
                            radius = size.maxDimension * 0.70f
                        ),
                        radius = size.maxDimension * 0.70f,
                        center = Offset(size.width, 0f)
                    )
                }
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f)
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (icon != null) {
                        Surface(
                            color = accent.copy(alpha = 0.15f),
                            contentColor = accent,
                            shape = RoundedCornerShape(7.dp),
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(7.dp))
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = valueText,
                            style = if (highlight) TabularValueLargeStyle else TabularValueTextStyle,
                            color = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (unitSymbol.isNotBlank()) {
                            Surface(
                                color = accent.copy(alpha = 0.16f),
                                contentColor = accent,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = unitSymbol,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
                if (progressFraction != null) {
                    val animProg by animateFloatAsState(
                        targetValue = progressFraction.coerceIn(0f, 1f),
                        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                        label = "metric_prog"
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animProg)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(accent.copy(alpha = 0.72f), accent)
                                    )
                                )
                        )
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// ============================================================================
// 4. Segmented Pill Switcher, Stepper Header, Volume Partition Bar & CalcPad Input
// ============================================================================

@Composable
fun <T> SegmentedOptionRow(
    options: List<T>,
    selected: T,
    labelProvider: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    iconProvider: ((T) -> ImageVector?)? = null
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { idx, item ->
                val isSel = item == selected
                val isFirst = idx == 0
                val isLast = idx == options.lastIndex

                // M3 Expressive Connected ButtonGroup Physics:
                // Active cell morphs into full stadium pill & expands horizontal weight subtly.
                val weightAnim by animateFloatAsState(
                    targetValue = if (isSel) 1.14f else 1.0f,
                    animationSpec = GamalExpressiveMotion.spatialSnappy(),
                    label = "seg_weight"
                )
                val innerStart by animateDpAsState(
                    targetValue = if (isSel || isFirst) 14.dp else 6.dp,
                    animationSpec = GamalExpressiveMotion.spatialSnappy(),
                    label = "seg_start_r"
                )
                val innerEnd by animateDpAsState(
                    targetValue = if (isSel || isLast) 14.dp else 6.dp,
                    animationSpec = GamalExpressiveMotion.spatialSnappy(),
                    label = "seg_end_r"
                )
                val bg by animateColorAsState(
                    targetValue = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.52f),
                    animationSpec = GamalExpressiveMotion.effectsSmooth(),
                    label = "seg_bg"
                )
                val fg by animateColorAsState(
                    targetValue = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = GamalExpressiveMotion.effectsSmooth(),
                    label = "seg_fg"
                )
                val itemShape = RoundedCornerShape(
                    topStart = innerStart,
                    bottomStart = innerStart,
                    topEnd = innerEnd,
                    bottomEnd = innerEnd
                )

                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(item)
                    },
                    color = bg,
                    contentColor = fg,
                    shape = itemShape,
                    shadowElevation = if (isSel) 3.dp else 0.dp,
                    border = if (isSel) BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)) else null,
                    modifier = Modifier
                        .weight(weightAnim)
                        .defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        val ic = iconProvider?.invoke(item)
                        if (ic != null) {
                            GamalInteractiveIcon(
                                icon = ic,
                                selected = isSel,
                                tint = fg,
                                size = 16.dp
                            )
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            text = labelProvider(item),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Material 3 Expressive Split Action Button (74% Primary Action : 26% Connected Quick Action/Menu).
 */
@Composable
fun ExpressiveSplitActionButton(
    primaryLabel: String,
    primaryIcon: ImageVector,
    onPrimaryClick: () -> Unit,
    secondaryIcon: ImageVector,
    secondaryContentDescription: String,
    onSecondaryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onPrimaryClick()
            },
            shape = RoundedCornerShape(
                topStart = 20.dp,
                bottomStart = 20.dp,
                topEnd = 6.dp,
                bottomEnd = 6.dp
            ),
            modifier = Modifier
                .weight(0.78f)
                .defaultMinSize(minHeight = 52.dp)
        ) {
            Icon(primaryIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(primaryLabel, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        FilledTonalButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSecondaryClick()
            },
            shape = RoundedCornerShape(
                topStart = 6.dp,
                bottomStart = 6.dp,
                topEnd = 20.dp,
                bottomEnd = 20.dp
            ),
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier
                .weight(0.22f)
                .defaultMinSize(minHeight = 52.dp)
        ) {
            Icon(secondaryIcon, contentDescription = secondaryContentDescription, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * Bespoke Pressure-Vessel Head Silhouette Selector Tile (Concentric 14dp Bento Tile with Duotone Head Icon).
 */
@Composable
fun HeadProfileVisualTile(
    title: String,
    codeHint: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.02f else 1.0f,
        animationSpec = GamalExpressiveMotion.spatialSnappy(),
        label = "head_tile_scale"
    )
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
    val borderCol = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        color = bg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (selected) 1.8.dp else 1.dp, borderCol),
        shadowElevation = if (selected) 2.5.dp else 0.dp,
        modifier = modifier
            .defaultMinSize(minHeight = 68.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
        ) {
            GamalInteractiveIcon(
                icon = icon,
                selected = selected,
                tint = tint,
                size = 24.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                LtrNumericText(
                    text = codeHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
fun StepProgressHeader(
    steps: List<String>,
    currentStepZeroBased: Int,
    onStepClick: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            steps.forEachIndexed { idx, label ->
                val isCompleted = idx < currentStepZeroBased
                val isActive = idx == currentStepZeroBased
                val nodeBg = when {
                    isActive -> MaterialTheme.colorScheme.primary
                    isCompleted -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                }
                val nodeFg = when {
                    isActive -> MaterialTheme.colorScheme.onPrimary
                    isCompleted -> MaterialTheme.colorScheme.onSecondary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    onClick = { onStepClick?.invoke(idx) },
                    enabled = onStepClick != null,
                    color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        Surface(
                            color = nodeBg,
                            contentColor = nodeFg,
                            shape = CircleShape,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isCompleted) {
                                    Icon(GamalIcons.CheckVerified, contentDescription = null, modifier = Modifier.size(14.dp))
                                } else {
                                    LtrNumericText(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = nodeFg
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            color = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TankVolumePartitionBar(
    grossFillFraction: Float,
    deadBottomFraction: Float,
    netVolumeText: String,
    heelVolumeText: String,
    ullageVolumeText: String,
    modifier: Modifier = Modifier
) {
    val sem = LocalGamalSemanticColors.current
    val fillClamped = grossFillFraction.coerceIn(0f, 1f)
    val deadClamped = deadBottomFraction.coerceIn(0f, 0.95f)
    val heelOccupied = min(fillClamped, deadClamped)
    val netLiquidFrac = (fillClamped - heelOccupied).coerceAtLeast(0f)

    val animHeel by animateFloatAsState(heelOccupied, tween(380), label = "part_heel")
    val animNet by animateFloatAsState(netLiquidFrac, tween(380), label = "part_net")

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(15.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(sem.ullageTrack)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val heelW = w * animHeel
                val netW = w * animNet

                if (heelW > 0.5f) {
                    drawRect(
                        color = Color(0xFFF59E0B),
                        topLeft = Offset.Zero,
                        size = Size(heelW, h)
                    )
                }
                if (netW > 0.5f) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFF0284C7), Color(0xFF22D3EE)),
                            startX = heelW,
                            endX = heelW + netW
                        ),
                        topLeft = Offset(heelW, 0f),
                        size = Size(netW, h)
                    )
                }
                if (deadClamped > 0.005f) {
                    val dx = w * deadClamped
                    drawLine(
                        color = Color(0xFFFBBF24),
                        start = Offset(dx, 0f),
                        end = Offset(dx, h),
                        strokeWidth = 2.2f
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PartitionLegendChip(
                label = tr("Net Usable", "الصافي القابل للسحب"),
                value = netVolumeText,
                dotColor = Color(0xFF22D3EE),
                modifier = Modifier.weight(1f)
            )
            if (deadClamped > 0.001f) {
                PartitionLegendChip(
                    label = tr("Dead Heel", "القاع الميت"),
                    value = heelVolumeText,
                    dotColor = Color(0xFFF59E0B),
                    modifier = Modifier.weight(1f)
                )
            }
            PartitionLegendChip(
                label = tr("Ullage", "الفراغ المتبقي"),
                value = ullageVolumeText,
                dotColor = MaterialTheme.colorScheme.outline,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PartitionLegendChip(
    label: String,
    value: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.58f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(2.dp))
            LtrNumericText(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Safe recursive-descent arithmetic expression evaluator for Engineering CalcPad (`+`, `-`, `*`, `/`, parentheses).
 */
fun evaluateSimpleMathExpression(raw: String): Double? {
    val normalized = raw
        .replace('٠', '0').replace('١', '1').replace('٢', '2').replace('٣', '3').replace('٤', '4')
        .replace('٥', '5').replace('٦', '6').replace('٧', '7').replace('٨', '8').replace('٩', '9')
        .replace('٫', '.')
        .replace('×', '*')
        .replace('÷', '/')
        .replace(" ", "")
    if (normalized.isBlank()) return null

    var pos = -1
    var ch = 0
    fun nextChar() {
        pos++
        ch = if (pos < normalized.length) normalized[pos].code else -1
    }
    fun eat(c: Int): Boolean {
        if (ch == c) {
            nextChar()
            return true
        }
        return false
    }

    lateinit var parseExpression: () -> Double?
    lateinit var parseTerm: () -> Double?
    lateinit var parseFactor: () -> Double?

    parseFactor = {
        when {
            eat('+'.code) -> parseFactor()
            eat('-'.code) -> parseFactor()?.let { -it }
            else -> {
                val startPos = pos
                val result: Double? = if (eat('('.code)) {
                    val v = parseExpression()
                    if (eat(')'.code)) v else null
                } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                    while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                    normalized.substring(startPos, pos).toDoubleOrNull()
                } else null
                result
            }
        }
    }

    parseTerm = {
        var x = parseFactor()
        while (x != null) {
            if (eat('*'.code)) {
                val r = parseFactor()
                x = if (r != null) x * r else null
            } else if (eat('/'.code)) {
                val r = parseFactor()
                x = if (r != null && abs(r) > 1e-15) x / r else null
            } else break
        }
        x
    }

    parseExpression = {
        var x = parseTerm()
        while (x != null) {
            if (eat('+'.code)) {
                val r = parseTerm()
                x = if (r != null) x + r else null
            } else if (eat('-'.code)) {
                val r = parseTerm()
                x = if (r != null) x - r else null
            } else break
        }
        x
    }

    nextChar()
    val v = parseExpression()
    return if (pos < normalized.length || v == null || !v.isFinite()) null else v
}

@Composable
fun EngineeringKeypadDialog(
    fieldLabel: String,
    unitSymbol: String,
    initialText: String,
    onApplyValue: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var expr by remember(initialText) { mutableStateOf(initialText) }
    val evaluated = remember(expr) { evaluateSimpleMathExpression(expr) }
    val haptic = LocalHapticFeedback.current

    fun tapKey(token: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        expr += token
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(GamalIcons.KeypadCalc, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = fieldLabel,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = tr("Precision Engineering CalcPad ($unitSymbol)", "لوحة الإدخال والحساب الهندسي الدقيق ($unitSymbol)"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Digital Display Readout
                Surface(
                    color = Color(0xFF06111F),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        LtrNumericText(
                            text = expr.ifBlank { "0" },
                            style = TabularValueLargeStyle,
                            color = Color(0xFFE0F2FE)
                        )
                        Spacer(Modifier.height(3.dp))
                        LtrNumericText(
                            text = if (evaluated != null) "= ${NumberFormatters.formatInvariant(evaluated, 6).trimEnd('0').trimEnd('.')} $unitSymbol"
                            else tr("Invalid expression", "صيغة غير مكتملة"),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                            color = if (evaluated != null) Color(0xFF34D399) else Color(0xFFFBBF24)
                        )
                    }
                }

                // Engineering Quick Shortcuts: D->R (/2), R->D (*2), ±, CLR, ⌫
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        "÷2" to { evaluated?.let { expr = NumberFormatters.formatInvariant(it / 2.0, 6).trimEnd('0').trimEnd('.') } ?: tapKey("/2") },
                        "×2" to { evaluated?.let { expr = NumberFormatters.formatInvariant(it * 2.0, 6).trimEnd('0').trimEnd('.') } ?: tapKey("*2") },
                        "±" to {
                            expr = if (expr.startsWith("-")) expr.removePrefix("-") else "-$expr"
                        },
                        "CLR" to { expr = "" },
                        "⌫" to { if (expr.isNotEmpty()) expr = expr.dropLast(1) }
                    ).forEach { (lbl, act) ->
                        FilledTonalButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                act()
                            },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 38.dp)
                        ) {
                            LtrNumericText(lbl, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold))
                        }
                    }
                }

                // 4x4 Tactile Grid
                val rows = listOf(
                    listOf("7", "8", "9", "÷"),
                    listOf("4", "5", "6", "×"),
                    listOf("1", "2", "3", "-"),
                    listOf("0", ".", "00", "+")
                )
                rows.forEach { rowKeys ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        rowKeys.forEach { k ->
                            val isOp = k in listOf("÷", "×", "-", "+")
                            Surface(
                                onClick = { tapKey(k) },
                                color = if (isOp) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = if (isOp) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                                shape = RoundedCornerShape(11.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                                modifier = Modifier.weight(1f).height(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    LtrNumericText(
                                        text = k,
                                        style = TabularValueTextStyle.copy(fontSize = 17.sp),
                                        color = if (isOp) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = evaluated != null,
                onClick = {
                    evaluated?.let { v ->
                        val formatted = NumberFormatters.formatInvariant(v, 6).trimEnd('0').trimEnd('.')
                        onApplyValue(formatted.ifEmpty { "0" })
                    }
                    onDismiss()
                },
                shape = RoundedCornerShape(11.dp)
            ) {
                Text(tr("Apply Value", "اعتماد القيمة"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Cancel", "إلغاء"))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <U> QuantityWithUnitField(
    label: String,
    rawText: String,
    onRawTextChange: (String) -> Unit,
    selectedUnit: U,
    availableUnits: List<U>,
    unitSymbolProvider: (U) -> String,
    onUnitSelected: (U) -> Unit,
    errorMessage: String? = null,
    supportingHint: String? = null,
    canonicalHint: String? = null,
    onStepDirection: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var showCalcPad by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    if (showCalcPad) {
        EngineeringKeypadDialog(
            fieldLabel = label,
            unitSymbol = unitSymbolProvider(selectedUnit),
            initialText = rawText,
            onApplyValue = onRawTextChange,
            onDismiss = { showCalcPad = false }
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = rawText,
                onValueChange = onRawTextChange,
                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showCalcPad = true
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            GamalIcons.KeypadCalc,
                            contentDescription = tr("Open Engineering CalcPad", "فتح الحاسبة الهندسية"),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                isError = errorMessage != null,
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 56.dp)
            )

            if (onStepDirection != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onStepDirection(+1)
                        },
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(7.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.size(width = 34.dp, height = 26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(GamalIcons.PlusFine, contentDescription = tr("Increment", "زيادة"), modifier = Modifier.size(14.dp))
                        }
                    }
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onStepDirection(-1)
                        },
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(7.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.size(width = 34.dp, height = 26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(GamalIcons.MinusFine, contentDescription = tr("Decrement", "إنقاص"), modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }

            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded },
                modifier = Modifier.width(114.dp)
            ) {
                OutlinedTextField(
                    value = unitSymbolProvider(selectedUnit),
                    onValueChange = {},
                    readOnly = true,
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontWeight = FontWeight.Bold),
                    label = { Text(tr("Unit", "الوحدة")) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .defaultMinSize(minHeight = 56.dp)
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    availableUnits.forEach { u ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = unitSymbolProvider(u),
                                    fontWeight = if (u == selectedUnit) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                onUnitSelected(u)
                                expanded = false
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 46.dp)
                        )
                    }
                }
            }
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        } else if (!supportingHint.isNullOrBlank() || !canonicalHint.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, start = 4.dp, end = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!supportingHint.isNullOrBlank()) {
                    Text(
                        text = supportingHint,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (!canonicalHint.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.68f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        LtrNumericText(
                            text = canonicalHint,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// 5. High-Precision SCADA Gauges (Dual-Harmonic Wave Sphere + Borosilicate Sight-Glass)
// ============================================================================

@Composable
fun CircularTankFillGauge(
    fillFraction: Float,
    sizeDp: Dp = 118.dp,
    strokeWidthDp: Dp = 9.5.dp,
    onHeroDarkBg: Boolean = false,
    modifier: Modifier = Modifier
) {
    val clamped = fillFraction.coerceIn(0f, 1f)
    val animatedFill by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "radial_fill"
    )
    val wavePhase = rememberAmbientWavePhase()

    val trackColor = if (onHeroDarkBg) Color.White.copy(alpha = 0.15f)
    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val tickBaseColor = if (onHeroDarkBg) Color.White.copy(alpha = 0.35f)
    else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)

    val arcStart = when {
        clamped >= 0.92f -> Color(0xFFF59E0B)
        onHeroDarkBg -> Color(0xFF0284C7)
        else -> MaterialTheme.colorScheme.primary
    }
    val arcEnd = when {
        clamped >= 0.92f -> Color(0xFFFDE047)
        onHeroDarkBg -> Color(0xFF67E8F9)
        else -> MaterialTheme.colorScheme.secondary
    }
    val textColor = if (onHeroDarkBg) Color.White else MaterialTheme.colorScheme.onSurface

        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.size(sizeDp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics {
                        contentDescription = "Circular tank fill gauge showing ${(clamped * 100f).toInt()}% fill level"
                    }
            ) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val outerR = min(cx, cy) - 2.dp.toPx()
            val sw = strokeWidthDp.toPx()
            val arcR = outerR - 7.5.dp.toPx() - sw * 0.5f
            val sphereR = (arcR - sw * 0.85f).coerceAtLeast(16f)

            // 1. Inner Frosted Vessel Sphere with Dual-Harmonic Liquid Wave
            val spherePath = Path().apply {
                addOval(Rect(cx - sphereR, cy - sphereR, cx + sphereR, cy + sphereR))
            }
            drawCircle(
                color = if (onHeroDarkBg) Color(0xFF030D1B).copy(alpha = 0.72f)
                else Color(0xFF08182B).copy(alpha = 0.10f),
                radius = sphereR,
                center = Offset(cx, cy)
            )
            if (animatedFill > 0.005f) {
                clipPath(spherePath) {
                    val topY = (cy + sphereR) - (2f * sphereR * animatedFill)
                    val amp = sphereR * 0.065f * (1f - abs(animatedFill - 0.5f) * 1.4f).coerceIn(0.25f, 1f)

                    // Back harmonic wave
                    val backWave = Path().apply {
                        moveTo(cx - sphereR, cy + sphereR)
                        var x = cx - sphereR
                        val step = max(3f, sphereR / 10f)
                        while (x <= cx + sphereR + step) {
                            val nx = (x - (cx - sphereR)) / (2f * sphereR)
                            val y = topY + sin(nx * 2f * PI.toFloat() - wavePhase * 1.2f) * amp
                            lineTo(x, y)
                            x += step
                        }
                        lineTo(cx + sphereR, cy + sphereR)
                        close()
                    }
                    drawPath(
                        backWave,
                        color = Color(0xFF0284C7).copy(alpha = if (onHeroDarkBg) 0.42f else 0.22f)
                    )

                    // Front harmonic wave
                    val frontWave = Path().apply {
                        moveTo(cx - sphereR, cy + sphereR)
                        var x = cx - sphereR
                        val step = max(3f, sphereR / 10f)
                        while (x <= cx + sphereR + step) {
                            val nx = (x - (cx - sphereR)) / (2f * sphereR)
                            val y = topY + sin(nx * 2.2f * PI.toFloat() + wavePhase) * amp
                            lineTo(x, y)
                            x += step
                        }
                        lineTo(cx + sphereR, cy + sphereR)
                        close()
                    }
                    drawPath(
                        frontWave,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF38BDF8).copy(alpha = if (onHeroDarkBg) 0.58f else 0.30f),
                                Color(0xFF0369A1).copy(alpha = if (onHeroDarkBg) 0.72f else 0.38f)
                            ),
                            startY = topY - amp,
                            endY = cy + sphereR
                        )
                    )
                }
            }
            // Glass Dome Rim
            drawCircle(
                color = Color(0xFF7DD3FC).copy(alpha = if (onHeroDarkBg) 0.25f else 0.20f),
                radius = sphereR,
                center = Offset(cx, cy),
                style = Stroke(width = 1.1f)
            )

            // 2. 37 Precision Radial Scale Ticks (135° to 405°)
            val totalTicks = 36
            for (i in 0..totalTicks) {
                val frac = i / totalTicks.toFloat()
                val deg = 135f + 270f * frac
                val rad = (deg * PI / 180.0).toFloat()
                val isMajor = i % 9 == 0
                val tickInner = outerR - if (isMajor) 6.dp.toPx() else 3.2.dp.toPx()
                val tickCol = when {
                    frac >= 0.90f -> Color(0xFFFBBF24)
                    frac <= animatedFill -> arcEnd
                    else -> tickBaseColor
                }
                drawLine(
                    color = tickCol,
                    start = Offset(cx + cos(rad) * tickInner, cy + sin(rad) * tickInner),
                    end = Offset(cx + cos(rad) * outerR, cy + sin(rad) * outerR),
                    strokeWidth = if (isMajor) 2.1f else 1.1f,
                    cap = StrokeCap.Round
                )
            }

            // 3. Recessed Track Arc + Luminous Gradient Sweep
            val arcTopLeft = Offset(cx - arcR, cy - arcR)
            val arcSize = Size(arcR * 2f, arcR * 2f)
            drawArc(
                color = trackColor,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = sw, cap = StrokeCap.Round)
            )

            if (animatedFill > 0.003f) {
                val sweep = 270f * animatedFill
                drawArc(
                    color = arcEnd.copy(alpha = 0.26f),
                    startAngle = 135f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = sw * 1.7f, cap = StrokeCap.Round)
                )
                drawArc(
                    brush = Brush.linearGradient(
                        colors = listOf(arcStart, arcEnd),
                        start = Offset(arcTopLeft.x, arcTopLeft.y + arcSize.height),
                        end = Offset(arcTopLeft.x + arcSize.width, arcTopLeft.y)
                    ),
                    startAngle = 135f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = sw, cap = StrokeCap.Round)
                )

                val tipRad = ((135f + sweep) * PI / 180.0).toFloat()
                val tipPt = Offset(cx + cos(tipRad) * arcR, cy + sin(tipRad) * arcR)
                drawCircle(arcEnd.copy(alpha = 0.48f), radius = sw * 0.80f, center = tipPt)
                drawCircle(Color.White, radius = sw * 0.35f, center = tipPt)
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LtrNumericText(
                text = "${NumberFormatters.formatInvariant((clamped * 100f).toDouble(), 1)}%",
                style = TabularValueTextStyle.copy(fontSize = 15.8.sp, fontWeight = FontWeight.ExtraBold),
                color = textColor
            )
            Text(
                text = tr("FILL", "امتلاء"),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp, fontWeight = FontWeight.Bold),
                color = textColor.copy(alpha = 0.82f)
            )
        }
    }
}

@Composable
fun ScadaVerticalSightGlass(
    fillFraction: Float,
    deadFraction: Float = 0f,
    onInteractiveLevelFractionChanged: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val sem = LocalGamalSemanticColors.current
    val haptic = LocalHapticFeedback.current
    val wavePhase = rememberAmbientWavePhase()
    val animFill by animateFloatAsState(
        targetValue = fillFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "sight_glass_fill"
    )
    val deadClamped = deadFraction.coerceIn(0f, 0.95f)
    var lastHapticBucket by remember { mutableIntStateOf(-1) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = sem.blueprintBg,
        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.38f)),
        shadowElevation = 3.dp,
        modifier = modifier
            .width(84.dp)
            .height(232.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 8.dp, horizontal = 8.dp)
        ) {
            // Top Metallic Flange Cap
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF334155), Color(0xFF94A3B8), Color(0xFF334155))
                        )
                    )
            )
            Spacer(Modifier.height(4.dp))

            // Borosilicate Glass Column
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xFF030A14))
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(9.dp))
                    .then(
                        if (onInteractiveLevelFractionChanged != null) {
                            Modifier
                                .pointerInput(Unit) {
                                    detectTapGestures { pt ->
                                        val frac = (1f - (pt.y / size.height.coerceAtLeast(1))).coerceIn(0f, 1f)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onInteractiveLevelFractionChanged(frac)
                                    }
                                }
                                .pointerInput(Unit) {
                                    detectDragGestures { ch, _ ->
                                        ch.consume()
                                        val frac = (1f - (ch.position.y / size.height.coerceAtLeast(1))).coerceIn(0f, 1f)
                                        val bucket = (frac * 20f).toInt()
                                        if (bucket != lastHapticBucket) {
                                            lastHapticBucket = bucket
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onInteractiveLevelFractionChanged(frac)
                                    }
                                }
                        } else Modifier
                    )
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics {
                            contentDescription = "Vertical sight glass showing ${(animFill * 100f).toInt()}% liquid level"
                        }
                ) {
                    val h = size.height
                    val w = size.width

                    // 1. Dead-Bottom Heel Hatched Zone
                    if (deadClamped > 0.002f) {
                        val dh = h * deadClamped
                        val topY = h - dh
                        drawRect(color = sem.deadZoneTint, topLeft = Offset(0f, topY), size = Size(w, dh))
                        var hx = -dh
                        while (hx < w + dh) {
                            drawLine(
                                color = Color(0xFFFBBF24).copy(alpha = 0.48f),
                                start = Offset(hx, h),
                                end = Offset(hx + dh, topY),
                                strokeWidth = 1.2f
                            )
                            hx += 8.dp.toPx()
                        }
                    }

                    // 2. Multi-Stop Liquid Column + Sinusoidal Wave Meniscus
                    val lh = h * animFill
                    if (lh > 1f) {
                        val surfY = h - lh
                        val amp = 2.4f
                        val wavePath = Path().apply {
                            moveTo(0f, h)
                            var wx = 0f
                            while (wx <= w + 3f) {
                                val wy = surfY + sin((wx / w) * 2f * PI.toFloat() + wavePhase) * amp
                                lineTo(wx, wy)
                                wx += 4f
                            }
                            lineTo(w, h)
                            close()
                        }
                        drawPath(
                            path = wavePath,
                            brush = Brush.verticalGradient(
                                colors = listOf(sem.liquidTop, sem.liquidBottom),
                                startY = surfY - amp,
                                endY = h
                            )
                        )
                        // Glowing wave crest
                        val crestPath = Path().apply {
                            var wx = 0f
                            var first = true
                            while (wx <= w + 3f) {
                                val wy = surfY + sin((wx / w) * 2f * PI.toFloat() + wavePhase) * amp
                                if (first) {
                                    moveTo(wx, wy)
                                    first = false
                                } else lineTo(wx, wy)
                                wx += 4f
                            }
                        }
                        drawPath(crestPath, sem.liquidMeniscus.copy(alpha = 0.35f), style = Stroke(width = 5.5f))
                        drawPath(crestPath, sem.liquidMeniscus, style = Stroke(width = 2.4f))
                    }

                    // 3. Cylindrical Borosilicate Glass Specular Streak
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.16f), Color.Transparent),
                            startX = w * 0.10f,
                            endX = w * 0.34f
                        ),
                        topLeft = Offset(w * 0.10f, 0f),
                        size = Size(w * 0.24f, h)
                    )

                    // 4. Dual-Side Laser Graduations
                    for (step in 1..9) {
                        val ty = h * (1f - step * 0.10f)
                        val isMajor = step == 5 || step == 2 || step == 8
                        val len = if (step == 5) w * 0.38f else if (isMajor) w * 0.28f else w * 0.18f
                        val alpha = if (step == 5) 0.78f else 0.40f
                        drawLine(
                            color = Color.White.copy(alpha = alpha),
                            start = Offset(0f, ty),
                            end = Offset(len, ty),
                            strokeWidth = if (step == 5) 1.8f else 1.1f
                        )
                        drawLine(
                            color = Color.White.copy(alpha = alpha * 0.7f),
                            start = Offset(w - len * 0.7f, ty),
                            end = Offset(w, ty),
                            strokeWidth = 1.0f
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            LtrNumericText(
                text = "${NumberFormatters.formatInvariant((fillFraction.coerceIn(0f, 1f) * 100f).toDouble(), 1)}%",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = Color(0xFF67E8F9)
            )
        }
    }
}

// ============================================================================
// 6. High-Detail Vector CAD Schematic Thumbnail (All 14 Families)
// ============================================================================

@Composable
fun GeometrySchematicThumbnail(
    familyId: TankGeometryFamilyId,
    modifier: Modifier = Modifier
) {
    val sem = LocalGamalSemanticColors.current
    val isRoadmap = !familyId.maturity.isOperational
    val strokeCol = if (isRoadmap) Color(0xFF94A3B8) else Color(0xFF7DD3FC)
    val liqTop = if (isRoadmap) Color(0xFF475569).copy(alpha = 0.25f) else sem.liquidTop.copy(alpha = 0.65f)
    val liqBot = if (isRoadmap) Color(0xFF334155).copy(alpha = 0.35f) else sem.liquidBottom.copy(alpha = 0.80f)

    Box(
        modifier = modifier
            .size(width = 80.dp, height = 60.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(sem.blueprintBg)
            .border(1.dp, strokeCol.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics {
                        contentDescription = "Schematic thumbnail for ${familyId.name} tank geometry family"
                    }
        ) {
            val gStep = 14.dp.toPx()
            var gx = gStep
            while (gx < size.width) {
                drawLine(sem.blueprintGridMinor, Offset(gx, 0f), Offset(gx, size.height), 0.8f)
                gx += gStep
            }
            var gy = gStep
            while (gy < size.height) {
                drawLine(sem.blueprintGridMinor, Offset(0f, gy), Offset(size.width, gy), 0.8f)
                gy += gStep
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(7.dp)
                .semantics {
                        contentDescription = "Schematic tank cross-section for ${familyId.name}"
                    }
        ) {
            val w = size.width
            val h = size.height
            val sw = Stroke(width = 2.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val waterY = h * 0.56f
            val liqBrush = Brush.verticalGradient(listOf(liqTop, liqBot), startY = waterY, endY = h)
            val centerAxisDash = PathEffect.dashPathEffect(floatArrayOf(5f, 3f, 1.5f, 3f))

            when (familyId) {
                TankGeometryFamilyId.HORIZONTAL_CYLINDER_FLAT -> {
                    val r = Rect(w * 0.08f, h * 0.20f, w * 0.92f, h * 0.80f)
                    drawRect(liqBrush, Offset(r.left, waterY), Size(r.width, r.bottom - waterY))
                    drawLine(Color(0xFFA5F3FC), Offset(r.left, waterY), Offset(r.right, waterY), 1.4f)
                    drawLine(strokeCol.copy(alpha = 0.35f), Offset(0f, h * 0.5f), Offset(w, h * 0.5f), 1f, pathEffect = centerAxisDash)
                    drawRect(strokeCol, r.topLeft, r.size, style = sw)
                }
                TankGeometryFamilyId.CYLINDER_WITH_END_CAPS,
                TankGeometryFamilyId.TORISPHERICAL_CYLINDER,
                TankGeometryFamilyId.CAPSULE_TANK -> {
                    val capW = if (familyId == TankGeometryFamilyId.CAPSULE_TANK) h * 0.30f else w * 0.17f
                    val path = Path().apply {
                        moveTo(capW, h * 0.19f)
                        lineTo(w - capW, h * 0.19f)
                        cubicTo(w, h * 0.19f, w, h * 0.81f, w - capW, h * 0.81f)
                        lineTo(capW, h * 0.81f)
                        cubicTo(0f, h * 0.81f, 0f, h * 0.19f, capW, h * 0.19f)
                        close()
                    }
                    clipPath(path) {
                        drawRect(liqBrush, Offset(0f, waterY), Size(w, h - waterY))
                        drawLine(Color(0xFFA5F3FC), Offset(0f, waterY), Offset(w, waterY), 1.5f)
                    }
                    drawPath(path, strokeCol, style = sw)
                    if (familyId != TankGeometryFamilyId.CAPSULE_TANK) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(3.5f, 2.5f))
                        drawLine(strokeCol.copy(alpha = 0.55f), Offset(capW, h * 0.19f), Offset(capW, h * 0.81f), 1.2f, pathEffect = dash)
                        drawLine(strokeCol.copy(alpha = 0.55f), Offset(w - capW, h * 0.19f), Offset(w - capW, h * 0.81f), 1.2f, pathEffect = dash)
                    }
                }
                TankGeometryFamilyId.VERTICAL_CYLINDER -> {
                    val r = Rect(w * 0.25f, h * 0.08f, w * 0.75f, h * 0.92f)
                    drawRect(liqBrush, Offset(r.left, waterY), Size(r.width, r.bottom - waterY))
                    drawLine(Color(0xFFA5F3FC), Offset(r.left, waterY), Offset(r.right, waterY), 1.4f)
                    drawLine(strokeCol.copy(alpha = 0.35f), Offset(w * 0.5f, 0f), Offset(w * 0.5f, h), 1f, pathEffect = centerAxisDash)
                    drawRect(strokeCol, r.topLeft, r.size, style = sw)
                }
                TankGeometryFamilyId.VERTICAL_CONE_BOTTOM_TANK -> {
                    val p = Path().apply {
                        moveTo(w * 0.24f, h * 0.10f)
                        lineTo(w * 0.76f, h * 0.10f)
                        lineTo(w * 0.76f, h * 0.62f)
                        lineTo(w * 0.50f, h * 0.94f)
                        lineTo(w * 0.24f, h * 0.62f)
                        close()
                    }
                    clipPath(p) {
                        drawRect(liqBrush, Offset(0f, waterY), Size(w, h - waterY))
                        drawLine(Color(0xFFA5F3FC), Offset(0f, waterY), Offset(w, waterY), 1.4f)
                    }
                    drawPath(p, strokeCol, style = sw)
                }
                TankGeometryFamilyId.SPHERICAL_TANK -> {
                    val rad = min(w, h) * 0.42f
                    val c = Offset(w * 0.5f, h * 0.48f)
                    val sp = Path().apply { addOval(Rect(c.x - rad, c.y - rad, c.x + rad, c.y + rad)) }
                    clipPath(sp) {
                        drawRect(liqBrush, Offset(0f, waterY), Size(w, h - waterY))
                        drawLine(Color(0xFFA5F3FC), Offset(0f, waterY), Offset(w, waterY), 1.4f)
                    }
                    drawCircle(strokeCol, radius = rad, center = c, style = sw)
                    drawLine(strokeCol.copy(alpha = 0.6f), Offset(c.x - rad * 0.7f, c.y + rad * 0.6f), Offset(c.x - rad * 0.85f, h * 0.96f), 1.6f)
                    drawLine(strokeCol.copy(alpha = 0.6f), Offset(c.x + rad * 0.7f, c.y + rad * 0.6f), Offset(c.x + rad * 0.85f, h * 0.96f), 1.6f)
                }
                TankGeometryFamilyId.RECTANGULAR_TANK -> {
                    val r = Rect(w * 0.13f, h * 0.22f, w * 0.81f, h * 0.85f)
                    drawRect(liqBrush, Offset(r.left, waterY), Size(r.width, r.bottom - waterY))
                    drawLine(Color(0xFFA5F3FC), Offset(r.left, waterY), Offset(r.right, waterY), 1.4f)
                    drawRect(strokeCol, r.topLeft, r.size, style = sw)
                    drawLine(strokeCol.copy(alpha = 0.6f), Offset(r.left, r.top), Offset(r.left + 8f, r.top - 6f), 1.4f)
                    drawLine(strokeCol.copy(alpha = 0.6f), Offset(r.right, r.top), Offset(r.right + 8f, r.top - 6f), 1.4f)
                    drawLine(strokeCol.copy(alpha = 0.6f), Offset(r.left + 8f, r.top - 6f), Offset(r.right + 8f, r.top - 6f), 1.4f)
                }
                TankGeometryFamilyId.OVAL_ELLIPTICAL_TANK,
                TankGeometryFamilyId.OVAL_STADIUM_TANK -> {
                    val rr = CornerRadius(h * 0.32f, h * 0.32f)
                    val p = Path().apply {
                        addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(w * 0.10f, h * 0.20f, w * 0.90f, h * 0.82f), rr))
                    }
                    clipPath(p) {
                        drawRect(liqBrush, Offset(0f, waterY), Size(w, h - waterY))
                        drawLine(Color(0xFFA5F3FC), Offset(0f, waterY), Offset(w, waterY), 1.4f)
                    }
                    drawRoundRect(strokeCol, Offset(w * 0.10f, h * 0.20f), Size(w * 0.80f, h * 0.62f), rr, style = sw)
                }
                TankGeometryFamilyId.STEPPED_DIAMETER_TANK -> {
                    val p = Path().apply {
                        moveTo(w * 0.30f, h * 0.12f); lineTo(w * 0.70f, h * 0.12f)
                        lineTo(w * 0.70f, h * 0.50f); lineTo(w * 0.80f, h * 0.50f)
                        lineTo(w * 0.80f, h * 0.90f); lineTo(w * 0.20f, h * 0.90f)
                        lineTo(w * 0.20f, h * 0.50f); lineTo(w * 0.30f, h * 0.50f); close()
                    }
                    drawPath(p, strokeCol, style = sw)
                }
                TankGeometryFamilyId.MULTI_COMPARTMENT_TANK -> {
                    val r = Rect(w * 0.08f, h * 0.22f, w * 0.92f, h * 0.78f)
                    drawRoundRect(strokeCol, r.topLeft, r.size, CornerRadius(8f, 8f), style = sw)
                    drawLine(strokeCol, Offset(w * 0.38f, r.top), Offset(w * 0.38f, r.bottom), 1.8f)
                    drawLine(strokeCol, Offset(w * 0.66f, r.top), Offset(w * 0.66f, r.bottom), 1.8f)
                }
                else -> {
                    val p = Path().apply {
                        moveTo(w * 0.20f, h * 0.20f)
                        cubicTo(w * 0.45f, h * 0.08f, w * 0.65f, h * 0.32f, w * 0.84f, h * 0.22f)
                        lineTo(w * 0.76f, h * 0.85f)
                        lineTo(w * 0.24f, h * 0.85f)
                        close()
                    }
                    drawPath(p, strokeCol, style = sw)
                }
            }
        }
    }
}

// ============================================================================
// 7. Third-Angle Dual-Projection CAD Blueprint Studio (Side + End Section)
// ============================================================================

enum class CadBlueprintProjectionMode { SIDE_ELEVATION, END_SECTION, DUAL_PROJECTION }

@Composable
fun Engineering2DDiagramCanvas(
    diagram: Tank2DDiagramModel,
    contentDesc: String = "2D Engineering Tank Blueprint",
    onInteractiveLevelFractionChanged: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val sem = LocalGamalSemanticColors.current
    val haptic = LocalHapticFeedback.current
    var projectionMode by remember { mutableStateOf(CadBlueprintProjectionMode.DUAL_PROJECTION) }

    val shellStrokeOuter = Color(0xFF64748B).copy(alpha = 0.55f)
    val shellStrokeInner = Color(0xFFF1F5F9)
    val seamColor = Color(0xFF94A3B8).copy(alpha = 0.78f)
    val sensorColor = Color(0xFFFBBF24)
    val datumColor = Color(0xFF34D399)
    val calloutColor = Color(0xFF7DD3FC)

    val spanX = max(1e-4f, diagram.worldXMax - diagram.worldXMin)
    val spanY = max(1e-4f, diagram.worldYMax - diagram.worldYMin)
    val fillFrac = ((diagram.liquidLevelWorldY - diagram.worldYMin) / spanY).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(sem.blueprintBg)
            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.36f), RoundedCornerShape(18.dp))
            .then(
                if (onInteractiveLevelFractionChanged != null) {
                    Modifier
                        .pointerInput(diagram.worldYMin, diagram.worldYMax) {
                            detectTapGestures { pt ->
                                val padPx = 30.dp.toPx()
                                val usableH = (size.height - 2f * padPx).coerceAtLeast(1f)
                                val frac = (1f - ((pt.y - padPx) / usableH)).coerceIn(0f, 1f)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onInteractiveLevelFractionChanged(frac)
                            }
                        }
                        .pointerInput(diagram.worldYMin, diagram.worldYMax) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                val padPx = 30.dp.toPx()
                                val usableH = (size.height - 2f * padPx).coerceAtLeast(1f)
                                val frac = (1f - ((change.position.y - padPx) / usableH)).coerceIn(0f, 1f)
                                onInteractiveLevelFractionChanged(frac)
                            }
                        }
                } else Modifier
            )
            .semantics { contentDescription = contentDesc }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // 1. Studio Spotlight + Two-Tier Millimeter Blueprint Grid
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF0EA5E9).copy(alpha = 0.15f), Color.Transparent),
                    center = Offset(size.width * 0.45f, size.height * 0.50f),
                    radius = size.maxDimension * 0.58f
                ),
                radius = size.maxDimension * 0.58f,
                center = Offset(size.width * 0.45f, size.height * 0.50f)
            )

            val minorStep = 22.dp.toPx()
            var gx = 0f
            var colIdx = 0
            while (gx <= size.width) {
                drawLine(
                    color = if (colIdx % 4 == 0) sem.blueprintGridMajor else sem.blueprintGridMinor,
                    start = Offset(gx, 0f),
                    end = Offset(gx, size.height),
                    strokeWidth = 1f
                )
                drawLine(
                    color = Color(0xFF64748B).copy(alpha = 0.55f),
                    start = Offset(gx, size.height - if (colIdx % 4 == 0) 6f else 3f),
                    end = Offset(gx, size.height),
                    strokeWidth = 1f
                )
                gx += minorStep
                colIdx++
            }
            var gy = 0f
            var rowIdx = 0
            while (gy <= size.height) {
                drawLine(
                    color = if (rowIdx % 4 == 0) sem.blueprintGridMajor else sem.blueprintGridMinor,
                    start = Offset(0f, gy),
                    end = Offset(size.width, gy),
                    strokeWidth = 1f
                )
                drawLine(
                    color = Color(0xFF64748B).copy(alpha = 0.55f),
                    start = Offset(0f, gy),
                    end = Offset(if (rowIdx % 4 == 0) 6f else 3f, gy),
                    strokeWidth = 1f
                )
                gy += minorStep
                rowIdx++
            }

            val outline = diagram.outlinePolygonWorldXY
            if (outline.size < 3) return@Canvas

            val pad = 32.dp.toPx()
            val availH = (size.height - pad * 2.4f).coerceAtLeast(20f)

            when (projectionMode) {
                CadBlueprintProjectionMode.SIDE_ELEVATION -> {
                    val availW = (size.width - pad * 2f).coerceAtLeast(20f)
                    drawSideElevationInRegion(
                        diagram = diagram,
                        regionLeft = pad,
                        regionWidth = availW,
                        availH = availH,
                        sem = sem,
                        shellStrokeOuter = shellStrokeOuter,
                        shellStrokeInner = shellStrokeInner,
                        seamColor = seamColor,
                        sensorColor = sensorColor,
                        datumColor = datumColor,
                        calloutColor = calloutColor
                    )
                }
                CadBlueprintProjectionMode.END_SECTION -> {
                    drawEndCrossSectionInRegion(
                        fillFrac = fillFrac,
                        regionLeft = pad,
                        regionWidth = (size.width - pad * 2f).coerceAtLeast(20f),
                        centerY = size.height * 0.50f,
                        radiusPx = min(size.width, availH) * 0.36f,
                        sem = sem,
                        shellStrokeOuter = shellStrokeOuter,
                        shellStrokeInner = shellStrokeInner
                    )
                }
                CadBlueprintProjectionMode.DUAL_PROJECTION -> {
                    val sideW = (size.width * 0.64f - pad * 1.2f).coerceAtLeast(30f)
                    val geomMetrics = drawSideElevationInRegion(
                        diagram = diagram,
                        regionLeft = pad * 0.75f,
                        regionWidth = sideW,
                        availH = availH,
                        sem = sem,
                        shellStrokeOuter = shellStrokeOuter,
                        shellStrokeInner = shellStrokeInner,
                        seamColor = seamColor,
                        sensorColor = sensorColor,
                        datumColor = datumColor,
                        calloutColor = calloutColor
                    )

                    val secLeft = size.width * 0.66f
                    val secWidth = (size.width - secLeft - pad * 0.65f).coerceAtLeast(24f)
                    val secRadius = min(secWidth * 0.44f, (geomMetrics.datumY - geomMetrics.topY) * 0.50f).coerceAtLeast(16f)
                    val secCenterY = (geomMetrics.topY + geomMetrics.datumY) * 0.5f
                    val secCenterX = secLeft + secWidth * 0.5f

                    // Third-angle CAD dashed projection leader lines connecting Side View to End Cross-Section
                    val leaderDash = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
                    val leaderCol = Color(0xFF38BDF8).copy(alpha = 0.32f)
                    drawLine(leaderCol, Offset(geomMetrics.rightX, secCenterY - secRadius), Offset(secCenterX, secCenterY - secRadius), 1f, pathEffect = leaderDash)
                    drawLine(leaderCol, Offset(geomMetrics.rightX, secCenterY + secRadius), Offset(secCenterX, secCenterY + secRadius), 1f, pathEffect = leaderDash)

                    val secWaterY = (secCenterY + secRadius) - 2f * secRadius * fillFrac
                    if (fillFrac in 0.01f..0.99f) {
                        drawLine(
                            Color(0xFF67E8F9).copy(alpha = 0.52f),
                            Offset(geomMetrics.rightX, geomMetrics.surfY),
                            Offset(secCenterX, secWaterY),
                            1.2f,
                            pathEffect = leaderDash
                        )
                    }

                    drawEndCrossSectionInRegion(
                        fillFrac = fillFrac,
                        regionLeft = secLeft,
                        regionWidth = secWidth,
                        centerY = secCenterY,
                        radiusPx = secRadius,
                        sem = sem,
                        shellStrokeOuter = shellStrokeOuter,
                        shellStrokeInner = shellStrokeInner
                    )
                }
            }
        }

        // Top HUD Strip: CAD Dimensions + Projection Switcher Pills
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color(0xFF091426).copy(alpha = 0.88f),
                contentColor = Color(0xFF93C5FD),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, Color(0xFF1E3A5F))
            ) {
                LtrNumericText(
                    text = "CAD • ${NumberFormatters.formatInvariant(spanX.toDouble(), 2)}m × ${NumberFormatters.formatInvariant(spanY.toDouble(), 2)}m",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF93C5FD),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            // 3-Mode CAD Projection Capsule (Dual | Side | Sec)
            Surface(
                color = Color(0xFF091426).copy(alpha = 0.90f),
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, Color(0xFF1E3A5F))
            ) {
                Row(modifier = Modifier.padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    listOf(
                        CadBlueprintProjectionMode.DUAL_PROJECTION to tr("Dual", "مزدوج"),
                        CadBlueprintProjectionMode.SIDE_ELEVATION to tr("Side", "جانبي"),
                        CadBlueprintProjectionMode.END_SECTION to tr("Sec", "مقطع")
                    ).forEach { (mode, lbl) ->
                        val active = projectionMode == mode
                        Surface(
                            onClick = { projectionMode = mode },
                            color = if (active) Color(0xFF0284C7) else Color.Transparent,
                            contentColor = if (active) Color.White else Color(0xFF94A3B8),
                            shape = RoundedCornerShape(7.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                                .semantics {
                        contentDescription = "CAD projection $lbl"
                    }
                        ) {
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }

        // Bottom Engineering Title-Block HUD Strip
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color(0xFF091426).copy(alpha = 0.88f),
                contentColor = Color(0xFF34D399),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, Color(0xFF065F46))
            ) {
                Text(
                    text = if (onInteractiveLevelFractionChanged != null) {
                        tr(
                            "↕ Scrub • Y=0 • ${NumberFormatters.formatInvariant(diagram.inclinationDegrees, 1)}°",
                            "↕ اسحب المنسوب • الميل ${NumberFormatters.formatInvariant(diagram.inclinationDegrees, 1)}°"
                        )
                    } else {
                        tr(
                            "Datum Y=0 • Tilt ${NumberFormatters.formatInvariant(diagram.inclinationDegrees, 1)}°",
                            "مرجع القاع Y=0 • الميل ${NumberFormatters.formatInvariant(diagram.inclinationDegrees, 1)}°"
                        )
                    },
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            Surface(
                color = Color(0xFF091426).copy(alpha = 0.90f),
                contentColor = Color(0xFF67E8F9),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.65f))
            ) {
                LtrNumericText(
                    text = "${NumberFormatters.formatInvariant((fillFrac * 100f).toDouble(), 1)}% FILL",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = Color(0xFF67E8F9),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}

private data class SideElevationBounds(val rightX: Float, val topY: Float, val datumY: Float, val surfY: Float)

private fun DrawScope.drawSideElevationInRegion(
    diagram: Tank2DDiagramModel,
    regionLeft: Float,
    regionWidth: Float,
    availH: Float,
    sem: GamalSemanticColors,
    shellStrokeOuter: Color,
    shellStrokeInner: Color,
    seamColor: Color,
    sensorColor: Color,
    datumColor: Color,
    calloutColor: Color
): SideElevationBounds {
    val outline = diagram.outlinePolygonWorldXY
    val spanX = max(1e-4f, diagram.worldXMax - diagram.worldXMin)
    val spanY = max(1e-4f, diagram.worldYMax - diagram.worldYMin)
    val scale = min(regionWidth / spanX, availH / spanY) * 0.88f
    val offX = regionLeft + (regionWidth - spanX * scale) * 0.5f
    val offY = (size.height - spanY * scale) * 0.50f

    fun toScreen(pt: Point2D): Offset = Offset(
        x = offX + (pt.x - diagram.worldXMin) * scale,
        y = size.height - (offY + (pt.y - diagram.worldYMin) * scale)
    )

    val datumYScreen = size.height - offY
    val topShellY = datumYScreen - spanY * scale
    val rightX = offX + spanX * scale
    var surfYScreen = datumYScreen

    drawLine(
        color = datumColor.copy(alpha = 0.78f),
        start = Offset(offX - 8f, datumYScreen),
        end = Offset(rightX + 8f, datumYScreen),
        strokeWidth = 1.7f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 5f))
    )

    if (diagram.liquidLevelWorldY > diagram.worldYMin + 1e-5f) {
        val clipped = clipPolyBelowY(outline, diagram.liquidLevelWorldY)
        surfYScreen = toScreen(
            Point2D(diagram.worldXMin, diagram.liquidLevelWorldY.coerceIn(diagram.worldYMin, diagram.worldYMax))
        ).y
        if (clipped.size >= 3) {
            val liqPath = Path().apply {
                val p0 = toScreen(clipped[0])
                moveTo(p0.x, p0.y)
                for (i in 1 until clipped.size) {
                    val pi = toScreen(clipped[i])
                    lineTo(pi.x, pi.y)
                }
                close()
            }
            drawPath(
                path = liqPath,
                brush = Brush.verticalGradient(
                    colors = listOf(sem.liquidTop, sem.liquidBottom),
                    startY = surfYScreen,
                    endY = datumYScreen
                )
            )
            clipPath(liqPath) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.13f), Color.Transparent),
                        startX = offX + spanX * scale * 0.15f,
                        endX = offX + spanX * scale * 0.42f
                    ),
                    topLeft = Offset(offX, surfYScreen),
                    size = Size(spanX * scale, datumYScreen - surfYScreen)
                )
            }
        }
        drawLine(sem.liquidMeniscus.copy(alpha = 0.35f), Offset(offX, surfYScreen), Offset(rightX, surfYScreen), strokeWidth = 6f)
        drawLine(sem.liquidMeniscus, Offset(offX, surfYScreen), Offset(rightX, surfYScreen), strokeWidth = 2.4f)
    }

    for ((a, b) in diagram.weldSeamSegmentsWorldXY) {
        drawLine(
            color = seamColor,
            start = toScreen(a),
            end = toScreen(b),
            strokeWidth = 1.4f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
        )
    }

    val shellPath = Path().apply {
        val p0 = toScreen(outline[0])
        moveTo(p0.x, p0.y)
        for (i in 1 until outline.size) {
            val pi = toScreen(outline[i])
            lineTo(pi.x, pi.y)
        }
        close()
    }
    drawPath(shellPath, shellStrokeOuter, style = Stroke(width = 5.8f, join = StrokeJoin.Round))
    drawPath(shellPath, shellStrokeInner, style = Stroke(width = 2.5f, join = StrokeJoin.Round))

    val calloutY = (topShellY - 9.dp.toPx()).coerceAtLeast(36f)
    drawLine(calloutColor.copy(alpha = 0.72f), Offset(offX, calloutY), Offset(rightX, calloutY), strokeWidth = 1.3f)
    val ah = 5f
    drawPath(
        Path().apply {
            moveTo(offX, calloutY); lineTo(offX + ah, calloutY - 3f); lineTo(offX + ah, calloutY + 3f); close()
            moveTo(rightX, calloutY); lineTo(rightX - ah, calloutY - 3f); lineTo(rightX - ah, calloutY + 3f); close()
        },
        color = calloutColor
    )

    diagram.sensorLineWorldXY?.let { (s0, s1) ->
        val p0 = toScreen(s0)
        val p1 = toScreen(s1)
        val spread = 10.dp.toPx()
        val conePath = Path().apply {
            moveTo(p0.x, p0.y)
            lineTo(p1.x - spread, p1.y)
            lineTo(p1.x + spread, p1.y)
            close()
        }
        drawPath(
            conePath,
            brush = Brush.verticalGradient(
                listOf(sensorColor.copy(alpha = 0.24f), sensorColor.copy(alpha = 0.03f)),
                startY = min(p0.y, p1.y),
                endY = max(p0.y, p1.y)
            )
        )
        drawLine(sensorColor, p0, p1, strokeWidth = 2.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)))
        drawCircle(sensorColor.copy(alpha = 0.35f), radius = 8.5f, center = p0)
        drawCircle(sensorColor, radius = 4.8f, center = p0)
        drawCircle(Color.White, radius = 1.9f, center = p0)
    }

    return SideElevationBounds(rightX = rightX, topY = topShellY, datumY = datumYScreen, surfY = surfYScreen)
}

private fun DrawScope.drawEndCrossSectionInRegion(
    fillFrac: Float,
    regionLeft: Float,
    regionWidth: Float,
    centerY: Float,
    radiusPx: Float,
    sem: GamalSemanticColors,
    shellStrokeOuter: Color,
    shellStrokeInner: Color
) {
    val cx = regionLeft + regionWidth * 0.5f
    val c = Offset(cx, centerY)
    val secClip = Path().apply {
        addOval(Rect(cx - radiusPx, centerY - radiusPx, cx + radiusPx, centerY + radiusPx))
    }

    // Crosshair centerlines
    val centerDash = PathEffect.dashPathEffect(floatArrayOf(5f, 3f, 1.5f, 3f))
    drawLine(Color(0xFF64748B).copy(alpha = 0.55f), Offset(cx - radiusPx * 1.18f, centerY), Offset(cx + radiusPx * 1.18f, centerY), 1f, pathEffect = centerDash)
    drawLine(Color(0xFF64748B).copy(alpha = 0.55f), Offset(cx, centerY - radiusPx * 1.18f), Offset(cx, centerY + radiusPx * 1.18f), 1f, pathEffect = centerDash)

    if (fillFrac > 0.005f) {
        val waterY = (centerY + radiusPx) - 2f * radiusPx * fillFrac.coerceIn(0f, 1f)
        clipPath(secClip) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(sem.liquidTop, sem.liquidBottom),
                    startY = waterY,
                    endY = centerY + radiusPx
                ),
                topLeft = Offset(cx - radiusPx, waterY),
                size = Size(radiusPx * 2f, (centerY + radiusPx) - waterY)
            )
            // Free-surface chord line
            drawLine(sem.liquidMeniscus, Offset(cx - radiusPx, waterY), Offset(cx + radiusPx, waterY), strokeWidth = 2.4f)
        }
        // Highlighted chord endpoints on liquid surface
        val dy = (waterY - centerY) / radiusPx
        if (abs(dy) < 0.995f) {
            val halfChord = radiusPx * sqrt((1f - dy * dy).coerceAtLeast(0f))
            drawCircle(Color(0xFF67E8F9), radius = 3.2f, center = Offset(cx - halfChord, waterY))
            drawCircle(Color(0xFF67E8F9), radius = 3.2f, center = Offset(cx + halfChord, waterY))
        }
    }

    drawCircle(shellStrokeOuter, radius = radiusPx + 2.2f, center = c, style = Stroke(width = 4.8f))
    drawCircle(shellStrokeInner, radius = radiusPx, center = c, style = Stroke(width = 2.3f))
}

// ============================================================================
// 8. Interactive Dual-Curve Capacity & Sensitivity Studio (V(h) + dV/dh)
// ============================================================================

enum class CapacityCurvePlotMode { CUMULATIVE_VOLUME, DIFFERENTIAL_SENSITIVITY, DUAL_OVERLAY }

@Composable
fun EngineeringCapacityCurveCanvas(
    pointsLevelAndVol: List<Pair<Double, Double>>,
    currentLevel: Double?,
    currentVolume: Double?,
    levelUnitSymbol: String,
    volumeUnitSymbol: String,
    modifier: Modifier = Modifier
) {
    var inspectedIndex by remember(pointsLevelAndVol) { mutableStateOf<Int?>(null) }
    var plotMode by remember { mutableStateOf(CapacityCurvePlotMode.DUAL_OVERLAY) }
    val sem = LocalGamalSemanticColors.current
    val curveColor = Color(0xFF38BDF8)
    val derivColor = Color(0xFF34D399)
    val gridColor = sem.blueprintGridMajor
    val markerColor = Color(0xFFFBBF24)

    // Compute finite-difference dV/dh sensitivity series (VolumeUnit per LengthUnit)
    val sensitivitySeries = remember(pointsLevelAndVol) {
        if (pointsLevelAndVol.size < 2) emptyList()
        else pointsLevelAndVol.indices.map { i ->
            val pPrev = pointsLevelAndVol[(i - 1).coerceAtLeast(0)]
            val pNext = pointsLevelAndVol[(i + 1).coerceAtMost(pointsLevelAndVol.lastIndex)]
            val dh = pNext.first - pPrev.first
            val dv = pNext.second - pPrev.second
            pointsLevelAndVol[i].first to (if (abs(dh) > 1e-12) (dv / dh).coerceAtLeast(0.0) else 0.0)
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Curve Mode Pill Switcher: V(h) + dV/dh | V(h) Only | dV/dh Sensitivity
        SegmentedOptionRow(
            options = CapacityCurvePlotMode.entries,
            selected = plotMode,
            labelProvider = { m ->
                when (m) {
                    CapacityCurvePlotMode.CUMULATIVE_VOLUME -> tr("V(h) Capacity", "منحنى السعة V(h)")
                    CapacityCurvePlotMode.DIFFERENTIAL_SENSITIVITY -> tr("dV/dh Sensitivity", "الحساسية dV/dh")
                    CapacityCurvePlotMode.DUAL_OVERLAY -> tr("Dual V(h) + dV/dh", "مزدوج V + dV/dh")
                }
            },
            onSelect = { plotMode = it }
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(242.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(sem.blueprintBg)
                .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                .pointerInput(pointsLevelAndVol) {
                    detectTapGestures { tap ->
                        if (pointsLevelAndVol.size >= 2) {
                            val frac = (tap.x / size.width.toFloat()).coerceIn(0f, 1f)
                            inspectedIndex = (frac * (pointsLevelAndVol.size - 1)).toInt().coerceIn(pointsLevelAndVol.indices)
                        }
                    }
                }
                .pointerInput(pointsLevelAndVol) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        if (pointsLevelAndVol.size >= 2) {
                            val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            inspectedIndex = (frac * (pointsLevelAndVol.size - 1)).toInt().coerceIn(pointsLevelAndVol.indices)
                        }
                    }
                }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 22.dp, vertical = 26.dp)
                    .semantics {
                        contentDescription = "Capacity curve chart plotting volume versus level with sensitivity series"
                    }
            ) {
                if (pointsLevelAndVol.size < 2) return@Canvas
                val maxL = max(1e-9, pointsLevelAndVol.maxOf { it.first })
                val maxV = max(1e-9, pointsLevelAndVol.maxOf { it.second })
                val maxDvDh = max(1e-9, sensitivitySeries.maxOfOrNull { it.second } ?: 1.0)

                for (g in 0..4) {
                    val y = size.height * (g / 4f)
                    val x = size.width * (g / 4f)
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                }

                // 1. Differential Sensitivity Curve dV/dh
                if (plotMode != CapacityCurvePlotMode.CUMULATIVE_VOLUME && sensitivitySeries.size >= 2) {
                    val dPath = Path()
                    val dFill = Path()
                    sensitivitySeries.forEachIndexed { idx, (lv, dvdh) ->
                        val px = ((lv / maxL).toFloat().coerceIn(0f, 1f)) * size.width
                        val py = size.height - ((dvdh / maxDvDh).toFloat().coerceIn(0f, 1f)) * size.height * 0.90f
                        if (idx == 0) {
                            dPath.moveTo(px, py)
                            dFill.moveTo(px, size.height)
                            dFill.lineTo(px, py)
                        } else {
                            dPath.lineTo(px, py)
                            dFill.lineTo(px, py)
                        }
                        if (idx == sensitivitySeries.lastIndex) {
                            dFill.lineTo(px, size.height)
                            dFill.close()
                        }
                    }
                    if (plotMode == CapacityCurvePlotMode.DIFFERENTIAL_SENSITIVITY) {
                        drawPath(
                            dFill,
                            brush = Brush.verticalGradient(
                                listOf(derivColor.copy(alpha = 0.36f), Color.Transparent)
                            )
                        )
                    }
                    drawPath(
                        dPath,
                        color = derivColor.copy(alpha = if (plotMode == CapacityCurvePlotMode.DUAL_OVERLAY) 0.78f else 1f),
                        style = Stroke(
                            width = if (plotMode == CapacityCurvePlotMode.DUAL_OVERLAY) 2.2f else 3.2f,
                            cap = StrokeCap.Round,
                            pathEffect = if (plotMode == CapacityCurvePlotMode.DUAL_OVERLAY) PathEffect.dashPathEffect(floatArrayOf(8f, 4f)) else null
                        )
                    )
                }

                // 2. Cumulative Capacity Curve V(h)
                if (plotMode != CapacityCurvePlotMode.DIFFERENTIAL_SENSITIVITY) {
                    val strokePath = Path()
                    val fillPath = Path()
                    pointsLevelAndVol.forEachIndexed { idx, (lv, vv) ->
                        val px = ((lv / maxL).toFloat().coerceIn(0f, 1f)) * size.width
                        val py = size.height - ((vv / maxV).toFloat().coerceIn(0f, 1f)) * size.height
                        if (idx == 0) {
                            strokePath.moveTo(px, py)
                            fillPath.moveTo(px, size.height)
                            fillPath.lineTo(px, py)
                        } else {
                            strokePath.lineTo(px, py)
                            fillPath.lineTo(px, py)
                        }
                        if (idx == pointsLevelAndVol.lastIndex) {
                            fillPath.lineTo(px, size.height)
                            fillPath.close()
                        }
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(curveColor.copy(alpha = 0.40f), Color(0xFF0284C7).copy(alpha = 0.12f), Color.Transparent)
                        )
                    )
                    drawPath(strokePath, color = curveColor.copy(alpha = 0.28f), style = Stroke(width = 7.5f, cap = StrokeCap.Round))
                    drawPath(strokePath, color = curveColor, style = Stroke(width = 3.2f, cap = StrokeCap.Round))
                }

                // 3. Current Operating Beacon
                if (currentLevel != null && currentVolume != null && plotMode != CapacityCurvePlotMode.DIFFERENTIAL_SENSITIVITY) {
                    val ox = ((currentLevel / maxL).toFloat().coerceIn(0f, 1f)) * size.width
                    val oy = size.height - ((currentVolume / maxV).toFloat().coerceIn(0f, 1f)) * size.height
                    drawCircle(markerColor.copy(alpha = 0.28f), radius = 14f, center = Offset(ox, oy))
                    drawCircle(markerColor, radius = 6.5f, center = Offset(ox, oy))
                    drawCircle(Color.White, radius = 2.6f, center = Offset(ox, oy))
                }

                // 4. Scrubbed Laser Crosshair
                inspectedIndex?.let { i ->
                    val (il, iv) = pointsLevelAndVol[i]
                    val ix = ((il / maxL).toFloat().coerceIn(0f, 1f)) * size.width
                    val iy = if (plotMode == CapacityCurvePlotMode.DIFFERENTIAL_SENSITIVITY) {
                        val dv = sensitivitySeries.getOrNull(i)?.second ?: 0.0
                        size.height - ((dv / maxDvDh).toFloat().coerceIn(0f, 1f)) * size.height * 0.90f
                    } else {
                        size.height - ((iv / maxV).toFloat().coerceIn(0f, 1f)) * size.height
                    }
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                    drawLine(Color(0xFF67E8F9).copy(alpha = 0.78f), Offset(ix, 0f), Offset(ix, size.height), strokeWidth = 1.5f, pathEffect = dash)
                    drawLine(Color(0xFF67E8F9).copy(alpha = 0.52f), Offset(0f, iy), Offset(size.width, iy), strokeWidth = 1.2f, pathEffect = dash)
                    drawCircle(Color(0xFF67E8F9).copy(alpha = 0.35f), radius = 12f, center = Offset(ix, iy))
                    drawCircle(Color.White, radius = 6.5f, center = Offset(ix, iy))
                    drawCircle(if (plotMode == CapacityCurvePlotMode.DIFFERENTIAL_SENSITIVITY) derivColor else curveColor, radius = 3.8f, center = Offset(ix, iy))
                }
            }

            // Corner Telemetry Legend Badges
            if (pointsLevelAndVol.size >= 2) {
                val maxV = pointsLevelAndVol.maxOf { it.second }
                val maxDvDh = sensitivitySeries.maxOfOrNull { it.second } ?: 0.0
                Row(
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (plotMode != CapacityCurvePlotMode.DIFFERENTIAL_SENSITIVITY) {
                        Surface(color = Color(0xFF091426).copy(alpha = 0.86f), shape = RoundedCornerShape(7.dp)) {
                            LtrNumericText(
                                text = "V_max = ${NumberFormatters.formatInvariant(maxV, 1)} $volumeUnitSymbol",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF7DD3FC),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (plotMode != CapacityCurvePlotMode.CUMULATIVE_VOLUME) {
                        Surface(color = Color(0xFF091426).copy(alpha = 0.86f), shape = RoundedCornerShape(7.dp)) {
                            LtrNumericText(
                                text = "(dV/dh)_max = ${NumberFormatters.formatInvariant(maxDvDh, 1)} $volumeUnitSymbol/$levelUnitSymbol",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF6EE7B7),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }

        val activeIdx = inspectedIndex ?: pointsLevelAndVol.indexOfFirst {
            currentLevel != null && abs(it.first - currentLevel) <= (pointsLevelAndVol.last().first * 0.025)
        }.takeIf { it >= 0 }

        val activePair = activeIdx?.let { pointsLevelAndVol.getOrNull(it) }
            ?: if (currentLevel != null && currentVolume != null) (currentLevel to currentVolume) else null
        val activeDvDh = activeIdx?.let { sensitivitySeries.getOrNull(it)?.second }

        if (activePair != null) {
            val maxV = max(1e-9, pointsLevelAndVol.maxOfOrNull { it.second } ?: 1.0)
            val pct = ((activePair.second / maxV) * 100.0).coerceIn(0.0, 100.0)
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.38f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                if (inspectedIndex != null) GamalIcons.SlidersTune else GamalIcons.GaugeDial,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (inspectedIndex != null) tr("Laser Crosshair", "مؤشر الفحص الليزري")
                                else tr("Operating Point", "نقطة التشغيل الحالية"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        LtrNumericText(
                            text = "${NumberFormatters.formatInvariant(pct, 1)}% FILL",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LtrNumericText(
                        text = buildString {
                            append("h=${NumberFormatters.formatInvariant(activePair.first, 3)} $levelUnitSymbol • V=${NumberFormatters.formatInvariant(activePair.second, 2)} $volumeUnitSymbol")
                            if (activeDvDh != null) {
                                append(" • dV/dh=${NumberFormatters.formatInvariant(activeDvDh, 2)} $volumeUnitSymbol/$levelUnitSymbol")
                            }
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}

// ============================================================================
// 9. Digital Spirit-Level Clinometer Gauge (For Tilt & Datum Cockpit)
// ============================================================================

@Composable
fun SpiritLevelClinometerGauge(
    tiltDegrees: Double,
    modifier: Modifier = Modifier
) {
    val sem = LocalGamalSemanticColors.current
    val clamped = tiltDegrees.coerceIn(-45.0, 45.0).toFloat()
    val animDeg by animateFloatAsState(clamped, tween(340, easing = FastOutSlowInEasing), label = "clinometer_deg")

    Surface(
        color = sem.blueprintBg,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth().height(94.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Circular Clinometer Dial
            Canvas(
                modifier = Modifier
                    .size(72.dp)
                    .semantics {
                        contentDescription = "Spirit level clinometer showing ${NumberFormatters.formatInvariant(tiltDegrees, 1)}° tilt"
                    }
            ) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val r = min(cx, cy) - 3f
                drawCircle(Color(0xFF0E2038), radius = r, center = Offset(cx, cy))
                drawCircle(Color(0xFF38BDF8).copy(alpha = 0.45f), radius = r, center = Offset(cx, cy), style = Stroke(1.6f))
                // Zero horizon dashed reference
                drawLine(
                    Color(0xFF34D399).copy(alpha = 0.55f),
                    Offset(cx - r + 4f, cy),
                    Offset(cx + r - 4f, cy),
                    1.2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3f))
                )
                // Tilted vessel axis vector
                val rad = (-animDeg * PI / 180.0).toFloat()
                val dx = cos(rad) * (r * 0.76f)
                val dy = sin(rad) * (r * 0.76f)
                val lineCol = if (abs(animDeg) < 0.05f) Color(0xFF34D399) else Color(0xFF67E8F9)
                drawLine(lineCol, Offset(cx - dx, cy - dy), Offset(cx + dx, cy + dy), strokeWidth = 3.2f, cap = StrokeCap.Round)
                drawCircle(Color.White, radius = 3.2f, center = Offset(cx, cy))
            }

            // Spirit Bubble Vial + Readout
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr("Digital Spirit Clinometer", "ميزان الميل الرقمي"),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF93C5FD)
                    )
                    LtrNumericText(
                        text = "${if (tiltDegrees > 0) "+" else ""}${NumberFormatters.formatInvariant(tiltDegrees, 2)}°",
                        style = TabularValueTextStyle,
                        color = if (abs(tiltDegrees) < 0.05) Color(0xFF34D399) else Color(0xFFFBBF24)
                    )
                }

                // Illuminated Vial Tube
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color(0xFF071526))
                        .border(1.dp, Color(0xFF1E3A5F), RoundedCornerShape(11.dp))
                        .semantics {
                        contentDescription = "Spirit level bubble vial showing bubble position relative to center"
                    }
                ) {
                    val midX = size.width * 0.5f
                    // Center gate lines
                    drawLine(Color(0xFF34D399).copy(alpha = 0.75f), Offset(midX - 10.dp.toPx(), 0f), Offset(midX - 10.dp.toPx(), size.height), 1.4f)
                    drawLine(Color(0xFF34D399).copy(alpha = 0.75f), Offset(midX + 10.dp.toPx(), 0f), Offset(midX + 10.dp.toPx(), size.height), 1.4f)
                    // Spirit bubble position proportional to tilt (-45..+45)
                    val bubbleX = (midX + (animDeg / 45f) * (size.width * 0.40f)).coerceIn(14f, size.width - 14f)
                    val bubbleCol = if (abs(animDeg) < 0.05f) Color(0xFF34D399) else Color(0xFF38BDF8)
                    drawRoundRect(
                        color = bubbleCol.copy(alpha = 0.85f),
                        topLeft = Offset(bubbleX - 9.dp.toPx(), 3.dp.toPx()),
                        size = Size(18.dp.toPx(), size.height - 6.dp.toPx()),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                    drawCircle(Color.White.copy(alpha = 0.75f), radius = 2.4f, center = Offset(bubbleX - 2.dp.toPx(), size.height * 0.36f))
                }
            }
        }
    }
}

// ============================================================================
// 10. Visual Shell-Course Tower Diagram & A4 Report Miniature Preview
// ============================================================================

@Composable
fun CalibrationShellCourseStackCanvas(
    courseHeightsMeters: List<Double>,
    courseCircumferencesMeters: List<Double>,
    modifier: Modifier = Modifier
) {
    val sem = LocalGamalSemanticColors.current
    if (courseHeightsMeters.isEmpty()) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(176.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(sem.blueprintBg)
            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 18.dp)
                .semantics {
                        contentDescription = "Calibration shell course stack strapping tower diagram with ${courseHeightsMeters.size} courses"
                    }
        ) {
            val totalH = courseHeightsMeters.sum().coerceAtLeast(0.1)
            val minC = courseCircumferencesMeters.minOrNull()?.coerceAtLeast(0.1) ?: 1.0
            val maxC = courseCircumferencesMeters.maxOrNull()?.coerceAtLeast(minC + 0.001) ?: (minC + 0.001)
            val cx = size.width * 0.5f

            // Datum foundation line
            drawLine(
                Color(0xFF34D399),
                Offset(cx - size.width * 0.38f, size.height),
                Offset(cx + size.width * 0.38f, size.height),
                strokeWidth = 2.2f
            )

            var curBottomY = size.height
            courseHeightsMeters.indices.forEach { idx ->
                val ch = courseHeightsMeters[idx].coerceAtLeast(0.05)
                val cc = courseCircumferencesMeters.getOrElse(idx) { minC }
                val hPx = ((ch / totalH) * (size.height - 6f)).toFloat().coerceAtLeast(10f)
                // Exaggerate radial variation slightly so strapping step differences are clearly visible
                val normR = if (maxC - minC > 1e-6) ((cc - minC) / (maxC - minC)).toFloat() else 0.5f
                val halfW = size.width * (0.24f + 0.08f * normR)
                val topY = (curBottomY - hPx).coerceAtLeast(0f)

                val tint = if (idx % 2 == 0) Color(0xFF0EA5E9).copy(alpha = 0.28f)
                else Color(0xFF38BDF8).copy(alpha = 0.18f)

                drawRect(
                    color = tint,
                    topLeft = Offset(cx - halfW, topY),
                    size = Size(halfW * 2f, curBottomY - topY)
                )
                drawRect(
                    color = Color(0xFFE2E8F0),
                    topLeft = Offset(cx - halfW, topY),
                    size = Size(halfW * 2f, curBottomY - topY),
                    style = Stroke(width = 2.0f)
                )
                curBottomY = topY
            }
        }

        Surface(
            color = Color(0xFF091426).copy(alpha = 0.88f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
        ) {
            LtrNumericText(
                text = "STRAPPING TOWER • ${courseHeightsMeters.size} COURSES • ΣH=${NumberFormatters.formatInvariant(courseHeightsMeters.sum(), 2)}m",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF93C5FD),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun ReportLayoutPreview(
    reportTitle: String,
    formatBadge: String,
    includedSectionCount: Int,
    includeFullTable: Boolean,
    fillFraction: Float,
    modifier: Modifier = Modifier
) {
    val isRtl = LocalAppLanguage.current.isRtl
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                        contentDescription = "Schematic Layout Preview: $reportTitle, $includedSectionCount sections, $formatBadge"
                    }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Scaled A4 White Sheet Miniature
            Surface(
                color = Color(0xFFF8FAFC),
                shape = RoundedCornerShape(8.dp),
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                modifier = Modifier.size(width = 88.dp, height = 122.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(7.dp)) {
                    val w = size.width
                    val h = size.height
                    // Deep Petroleum Header Band
                    drawRoundRect(
                        color = Color(0xFF073B5E),
                        topLeft = Offset.Zero,
                        size = Size(w, 16f),
                        cornerRadius = CornerRadius(3f, 3f)
                    )
                    // Metadata lines
                    for (r in 0..2) {
                        val y = 23f + r * 6f
                        val startX = if (isRtl) w * 0.25f else 0f
                        drawLine(Color(0xFF94A3B8), Offset(startX, y), Offset(startX + w * 0.75f, y), 2f)
                    }
                    // Miniature CAD Diagram Box + Curve Box
                    val boxY = 44f
                    val boxH = 28f
                    drawRoundRect(Color(0xFF08182B), Offset(0f, boxY), Size(w * 0.47f, boxH), CornerRadius(3f, 3f))
                    val liqH = boxH * 0.7f * fillFraction.coerceIn(0.1f, 1f)
                    drawRect(Color(0xFF22D3EE), Offset(3f, boxY + boxH - liqH - 2f), Size(w * 0.47f - 6f, liqH))

                    drawRoundRect(Color(0xFF08182B), Offset(w * 0.53f, boxY), Size(w * 0.47f, boxH), CornerRadius(3f, 3f))
                    val p = Path().apply {
                        moveTo(w * 0.56f, boxY + boxH - 4f)
                        quadraticTo(w * 0.75f, boxY + boxH * 0.5f, w * 0.97f, boxY + 4f)
                    }
                    drawPath(p, Color(0xFF38BDF8), style = Stroke(1.8f))

                    // Miniature Strapping Table Rows
                    val rows = if (includeFullTable) 5 else 3
                    for (trIdx in 0 until rows) {
                        val ry = 79f + trIdx * 5.5f
                        drawLine(
                            if (trIdx == 0) Color(0xFF073B5E) else Color(0xFFCBD5E1),
                            Offset(0f, ry),
                            Offset(w, ry),
                            if (trIdx == 0) 2.5f else 1.6f
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(6.dp)) {
                        LtrNumericText(
                            text = formatBadge,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = tr("Schematic Layout Preview", "معاينة التخطيط الهندسي المبدئي"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = reportTitle.ifBlank { tr("Engineering Tank Report", "تقرير هندسي للخزان") },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tr(
                        "$includedSectionCount active sections • ${if (includeFullTable) "Full multi-page strapping table" else "Executive summary layout"} • ${if (isRtl) "Arabic RTL shaped typography" else "English LTR vector layout"}",
                        "$includedSectionCount أقسام مفعلة • ${if (includeFullTable) "جدول سعة كامل متعدد الصفحات" else "ملخص تنفيذي مركز"} • ${if (isRtl) "تنسيق عربي متجهي RTL" else "تنسيق إنجليزي LTR"}"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Deprecated alias for [ReportLayoutPreview]. Kept for backward compatibility with existing
 * call sites. All new code should use [ReportLayoutPreview] with "Schematic Layout Preview" framing.
 */
@Deprecated(
    message = "Use ReportLayoutPreview instead. Provides 'Schematic Layout Preview' framing.",
    replaceWith = ReplaceWith("ReportLayoutPreview(reportTitle, formatBadge, includedSectionCount, includeFullTable, fillFraction, modifier)")
)
@Composable
fun ReportPageMiniaturePreview(
    reportTitle: String,
    formatBadge: String,
    includedSectionCount: Int,
    includeFullTable: Boolean,
    fillFraction: Float,
    modifier: Modifier = Modifier
) {
    ReportLayoutPreview(
        reportTitle = reportTitle,
        formatBadge = formatBadge,
        includedSectionCount = includedSectionCount,
        includeFullTable = includeFullTable,
        fillFraction = fillFraction,
        modifier = modifier
    )
}

private fun clipPolyBelowY(poly: List<Point2D>, clipY: Float): List<Point2D> {
    if (poly.isEmpty()) return emptyList()
    val out = ArrayList<Point2D>(poly.size + 4)
    var prev = poly.last()
    var prevIn = prev.y <= clipY
    for (curr in poly) {
        val currIn = curr.y <= clipY
        if (currIn) {
            if (!prevIn) {
                val dy = curr.y - prev.y
                val t = if (abs(dy) > 1e-8f) (clipY - prev.y) / dy else 0f
                out += Point2D(prev.x + t * (curr.x - prev.x), clipY)
            }
            out += curr
        } else if (prevIn) {
            val dy = curr.y - prev.y
            val t = if (abs(dy) > 1e-8f) (clipY - prev.y) / dy else 0f
            out += Point2D(prev.x + t * (curr.x - prev.x), clipY)
        }
        prev = curr
        prevIn = currIn
    }
    return out
}
