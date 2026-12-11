package com.gamaltankcalc.core.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gamaltankcalc.core.common.*

// ============================================================================
// 1. EngineeringStatusBanner — Explicit Live vs Stale vs Invalid vs Calculating Banner
// ============================================================================

@Composable
fun EngineeringStatusBanner(
    evalState: WorkspaceEvalState,
    messageOverride: String? = null,
    issueCount: Int = 0,
    onRecalculateClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val sem = LocalGamalSemanticColors.current

    val (bg, fg, icon) = when (evalState) {
        WorkspaceEvalState.READY -> Triple(sem.validatedBg, sem.validatedFg, GamalIcons.CheckVerified)
        WorkspaceEvalState.WARNING -> Triple(sem.warningBg, sem.warningFg, GamalIcons.WarningTriangle)
        WorkspaceEvalState.STALE -> Triple(sem.warningBg, sem.warningFg, GamalIcons.HistoryClock)
        WorkspaceEvalState.EDITING -> Triple(sem.neutralBg, sem.neutralFg, GamalIcons.SlidersTune)
        WorkspaceEvalState.CALCULATING -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            GamalIcons.Calculate
        )
        WorkspaceEvalState.INVALID, WorkspaceEvalState.FAILED -> Triple(sem.dangerBg, sem.dangerFg, GamalIcons.WarningTriangle)
        WorkspaceEvalState.IDLE -> Triple(sem.neutralBg, sem.neutralFg, GamalIcons.InfoCircle)
    }

    val title = messageOverride ?: if (lang == AppLanguage.ARABIC) evalState.labelAr else evalState.labelEn

    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(GamalStudioMetrics.MediumCardRadius),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.36f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("engineering_status_banner_${evalState.name.lowercase()}")
            .semantics {
                contentDescription = title
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (evalState == WorkspaceEvalState.CALCULATING) {
                CircularProgressIndicator(
                    color = fg,
                    strokeWidth = 2.2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = fg
                )
                if (evalState == WorkspaceEvalState.STALE) {
                    Text(
                        text = tr(
                            "Displayed outputs reflect the previous evaluation until recalculated.",
                            "النتائج المعروضة تعود لآخر تقييم سابق حتى تتم إعادة الحساب."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = fg.copy(alpha = 0.88f)
                    )
                } else if (issueCount > 0) {
                    Text(
                        text = tr(
                            "$issueCount diagnostic item(s) active.",
                            "عدد العناصر التشخيصية النشطة: $issueCount"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = fg.copy(alpha = 0.88f)
                    )
                }
            }
            if (evalState == WorkspaceEvalState.STALE && onRecalculateClick != null) {
                Button(
                    onClick = onRecalculateClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = fg,
                        contentColor = bg
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                ) {
                    Text(
                        text = tr("Recalculate", "إعادة الحساب"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// ============================================================================
// 2. QuantitySummaryRow & ValueSourceTagBadge — Value Provenance Clarity
// ============================================================================

@Composable
fun ValueSourceBadge(
    source: ValueSourceTag,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val sem = LocalGamalSemanticColors.current
    val (bg, fg) = when (source) {
        ValueSourceTag.USER_INPUT -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        ValueSourceTag.PRESET -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        ValueSourceTag.CALCULATED -> sem.validatedBg to sem.validatedFg
        ValueSourceTag.ESTIMATED -> sem.warningBg to sem.warningFg
    }
    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(GamalStudioMetrics.MicroBadgeRadius),
        border = BorderStroke(0.8.dp, fg.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Text(
            text = if (lang == AppLanguage.ARABIC) source.labelAr else source.labelEn,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun TankStatusBadge(
    status: TankWorkspaceStatus,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val sem = LocalGamalSemanticColors.current
    val (bg, fg) = when (status) {
        TankWorkspaceStatus.READY -> sem.validatedBg to sem.validatedFg
        TankWorkspaceStatus.DRAFT -> sem.neutralBg to sem.neutralFg
        TankWorkspaceStatus.NEEDS_REVIEW -> sem.warningBg to sem.warningFg
        TankWorkspaceStatus.ARCHIVED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(GamalStudioMetrics.MicroBadgeRadius),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.30f)),
        modifier = modifier
    ) {
        Text(
            text = if (lang == AppLanguage.ARABIC) status.labelAr else status.labelEn,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun QuantitySummaryRow(
    label: String,
    valueText: String,
    unitSymbol: String = "",
    sourceTag: ValueSourceTag? = null,
    highlight: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = if (highlight) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                color = if (highlight) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (sourceTag != null) {
                ValueSourceBadge(source = sourceTag)
            }
        }
        Spacer(Modifier.width(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LtrNumericText(
                text = valueText,
                style = if (highlight) TabularValueLargeStyle else TabularValueTextStyle,
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            if (unitSymbol.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    LtrNumericText(
                        text = unitSymbol,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

// ============================================================================
// 3. EngineeringInputGroup — Structured Form Section with Inline Diagnostics
// ============================================================================

@Composable
fun EngineeringInputGroup(
    title: String,
    description: String? = null,
    errorSummary: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val sem = LocalGamalSemanticColors.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(GamalStudioMetrics.MediumCardRadius),
        border = BorderStroke(
            width = 1.dp,
            color = if (!errorSummary.isNullOrBlank()) sem.dangerFg.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!description.isNullOrBlank()) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (!errorSummary.isNullOrBlank()) {
                Surface(
                    color = sem.dangerBg,
                    contentColor = sem.dangerFg,
                    shape = RoundedCornerShape(GamalStudioMetrics.MicroBadgeRadius)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(GamalIcons.WarningTriangle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(text = errorSummary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            content()
        }
    }
}

// ============================================================================
// 4. SearchableSelectionSheet — Bilingual Searchable Bottom Sheet Picker
// ============================================================================

data class SearchableSheetItem<T>(
    val value: T,
    val id: String,
    val title: String,
    val subtitle: String,
    val badgeText: String? = null,
    val searchTokens: String = "",
    val isFavorite: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> SearchableSelectionSheet(
    title: String,
    searchPlaceholder: String,
    items: List<SearchableSheetItem<T>>,
    selectedId: String?,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    emptyMessage: String = tr("No matching items found.", "لا توجد عناصر مطابقة للبحث.")
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(items, query) {
        items.filter { item ->
            ArabicSearchNormalizer.matchesQuery(
                query,
                item.title,
                item.subtitle,
                item.badgeText.orEmpty(),
                item.searchTokens
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                ) {
                    Text(tr("Close", "إغلاق"))
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                leadingIcon = { Icon(GamalIcons.SearchLens, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Text("✕", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                },
                placeholder = { Text(searchPlaceholder) },
                shape = RoundedCornerShape(GamalStudioMetrics.InnerControlRadius),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("searchable_sheet_query_input")
            )

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = emptyMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val isSelected = item.id == selectedId
                        Surface(
                            onClick = {
                                onSelect(item.value)
                                onDismiss()
                            },
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(GamalStudioMetrics.MediumCardRadius),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 58.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (item.isFavorite) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = tr("Common", "شائع"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!item.badgeText.isNullOrBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(GamalStudioMetrics.MicroBadgeRadius),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        LtrNumericText(
                                            text = item.badgeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = GamalIcons.CheckVerified,
                                        contentDescription = tr("Selected", "محدد"),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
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

// ============================================================================
// 5. WorkflowStepHeader — Compact Contextual Step Navigator (Replaces Cramped 01..09 Strip)
// ============================================================================

data class WorkflowStepDescriptor<S>(
    val id: S,
    val stepNumber: Int,
    val title: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
    val disabledReason: String? = null
)

@Composable
fun <S> WorkflowStepHeader(
    steps: List<WorkflowStepDescriptor<S>>,
    currentStepId: S,
    activeTankSummary: String?,
    onSelectStep: (S) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeIdx = steps.indexOfFirst { it.id == currentStepId }.takeIf { it >= 0 } ?: 0
    val current = steps.getOrNull(activeIdx) ?: return
    var showStepDirectory by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Previous step button
            val prevStep = steps.getOrNull(activeIdx - 1)
            OutlinedIconButton(
                onClick = { if (prevStep != null && prevStep.enabled) onSelectStep(prevStep.id) },
                enabled = prevStep != null && prevStep.enabled,
                modifier = Modifier.size(GamalStudioMetrics.MinTouchTarget)
            ) {
                Icon(
                    imageVector = GamalIcons.ArrowBack,
                    contentDescription = tr("Previous workflow step", "الخطوة السابقة"),
                    modifier = Modifier.size(18.dp)
                )
            }

            // Central step indicator button (opens full 9-step directory)
            Surface(
                onClick = { showStepDirectory = !showStepDirectory },
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(GamalStudioMetrics.InnerControlRadius),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                    .testTag("workflow_step_directory_toggle")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            LtrNumericText(
                                text = "${current.stepNumber}/${steps.size}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = current.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!activeTankSummary.isNullOrBlank()) {
                                Text(
                                    text = activeTankSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Icon(
                        imageVector = GamalIcons.ChevronDown,
                        contentDescription = tr("All workflow steps", "جميع خطوات سير العمل"),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { rotationZ = if (showStepDirectory) 180f else 0f }
                    )
                }
            }

            // Next step button
            val nextStep = steps.getOrNull(activeIdx + 1)
            OutlinedIconButton(
                onClick = { if (nextStep != null && nextStep.enabled) onSelectStep(nextStep.id) },
                enabled = nextStep != null && nextStep.enabled,
                modifier = Modifier.size(GamalStudioMetrics.MinTouchTarget)
            ) {
                Icon(
                    imageVector = GamalIcons.ArrowBack,
                    contentDescription = tr("Next workflow step", "الخطوة التالية"),
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { scaleX = -1f }
                )
            }
        }

        AnimatedVisibility(visible = showStepDirectory) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                steps.forEach { step ->
                    val isCurrent = step.id == currentStepId
                    Surface(
                        onClick = {
                            if (step.enabled) {
                                showStepDirectory = false
                                onSelectStep(step.id)
                            }
                        },
                        enabled = step.enabled,
                        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LtrNumericText(
                                text = "0${step.stepNumber}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = step.icon,
                                contentDescription = null,
                                tint = if (step.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = step.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (step.enabled) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                                if (!step.enabled && !step.disabledReason.isNullOrBlank()) {
                                    Text(
                                        text = step.disabledReason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            if (isCurrent) {
                                Icon(
                                    imageVector = GamalIcons.CheckVerified,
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
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    }
}

// ============================================================================
// 6. StickyCalculationActionBar — Pinned Bottom Action Bar (Keyboard & Insets Safe)
// ============================================================================

@Composable
fun StickyCalculationActionBar(
    primaryLabel: String,
    primaryIcon: ImageVector,
    onPrimaryClick: () -> Unit,
    primaryEnabled: Boolean = true,
    secondaryLabel: String? = null,
    secondaryIcon: ImageVector? = null,
    onSecondaryClick: (() -> Unit)? = null,
    secondaryEnabled: Boolean = true,
    statusSummary: String? = null,
    primaryTestTag: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!statusSummary.isNullOrBlank()) {
                Text(
                    text = statusSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!secondaryLabel.isNullOrBlank() && onSecondaryClick != null) {
                    OutlinedButton(
                        onClick = onSecondaryClick,
                        enabled = secondaryEnabled,
                        shape = RoundedCornerShape(GamalStudioMetrics.InnerControlRadius),
                        modifier = Modifier
                            .weight(0.44f)
                            .defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                    ) {
                        if (secondaryIcon != null) {
                            Icon(secondaryIcon, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = secondaryLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Button(
                    onClick = onPrimaryClick,
                    enabled = primaryEnabled,
                    shape = RoundedCornerShape(GamalStudioMetrics.InnerControlRadius),
                    modifier = Modifier
                        .weight(if (secondaryLabel != null) 0.56f else 1f)
                        .defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                        .then(if (primaryTestTag != null) Modifier.testTag(primaryTestTag) else Modifier)
                ) {
                    Icon(primaryIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = primaryLabel,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// ============================================================================
// 7. AdaptiveDataTable — Responsive Capacity / Strapping Table (Cards on Phone, Table on Tablet)
// ============================================================================

data class AdaptiveCapacityRow(
    val stepIndex: Int,
    val levelText: String,
    val volumeText: String,
    val ullageText: String,
    val fillPercentText: String,
    val sensitivityText: String? = null,
    val isHighlighted: Boolean = false
)

@Composable
fun AdaptiveCapacityDataTable(
    levelHeader: String,
    volumeHeader: String,
    ullageHeader: String,
    fillHeader: String,
    sensitivityHeader: String? = null,
    rows: List<AdaptiveCapacityRow>,
    modifier: Modifier = Modifier
) {
    val windowLayout = LocalGamalWindowLayout.current
    val useFullColumns = windowLayout.widthClass != GamalWindowWidthClass.COMPACT || windowLayout.widthDp >= 600.dp

    if (useFullColumns) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(GamalStudioMetrics.MediumCardRadius),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("#", modifier = Modifier.weight(0.45f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(levelHeader, modifier = Modifier.weight(1.1f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(volumeHeader, modifier = Modifier.weight(1.25f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(ullageHeader, modifier = Modifier.weight(1.15f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    if (sensitivityHeader != null) {
                        Text(sensitivityHeader, modifier = Modifier.weight(1.15f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    Text(fillHeader, modifier = Modifier.weight(0.8f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                rows.forEachIndexed { idx, row ->
                    val rowBg = when {
                        row.isHighlighted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        idx % 2 == 0 -> MaterialTheme.colorScheme.surface
                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(rowBg)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LtrNumericText("${row.stepIndex}", modifier = Modifier.weight(0.45f), style = MaterialTheme.typography.labelSmall)
                        LtrNumericText(row.levelText, modifier = Modifier.weight(1.1f), style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
                        LtrNumericText(row.volumeText, modifier = Modifier.weight(1.25f), style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold))
                        LtrNumericText(row.ullageText, modifier = Modifier.weight(1.15f), style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
                        if (sensitivityHeader != null) {
                            LtrNumericText(row.sensitivityText.orEmpty(), modifier = Modifier.weight(1.15f), style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
                        }
                        LtrNumericText(row.fillPercentText, modifier = Modifier.weight(0.8f), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    } else {
        // Compact Phone Layout: Scannable Bilingual Row Cards (zero horizontal column truncation)
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            rows.forEach { row ->
                Surface(
                    color = if (row.isHighlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(GamalStudioMetrics.InnerControlRadius),
                    border = BorderStroke(
                        width = if (row.isHighlighted) 1.5.dp else 1.dp,
                        color = if (row.isHighlighted) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    LtrNumericText(
                                        text = "#${row.stepIndex}",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = levelHeader,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LtrNumericText(
                                    text = row.levelText,
                                    style = TabularValueTextStyle.copy(fontSize = 14.5.sp)
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                LtrNumericText(
                                    text = row.fillPercentText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(volumeHeader, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                LtrNumericText(row.volumeText, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ullageHeader, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                LtrNumericText(row.ullageText, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace))
                            }
                            if (sensitivityHeader != null && !row.sensitivityText.isNullOrBlank()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sensitivityHeader, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    LtrNumericText(row.sensitivityText, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 8. AuditDetailAccordion — Progressive Disclosure for Secondary Solver & Audit Metadata
// ============================================================================

@Composable
fun AuditDetailAccordion(
    title: String,
    subtitle: String? = null,
    badgeCount: Int? = null,
    initiallyExpanded: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by rememberSaveable(title) { mutableStateOf(initiallyExpanded) }
    val reduceMotion = LocalReduceMotion.current
    val rot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = GamalExpressiveMotion.spatialSnappy(reduceMotion),
        label = "audit_chevron"
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(GamalStudioMetrics.MediumCardRadius),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = GamalIcons.HistoryClock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (badgeCount != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        LtrNumericText(
                            text = "$badgeCount",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Icon(
                    imageVector = GamalIcons.ChevronDown,
                    contentDescription = tr("Toggle audit details", "إظهار أو إخفاء تفاصيل التدقيق"),
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = rot }
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content
                )
            }
        }
    }
}

// ============================================================================
// 9. EmptyStatePanel — Clear Industrial Empty State with Primary Recovery CTA
// ============================================================================

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    description: String,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(GamalStudioMetrics.OuterCardRadius),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GamalDuotoneOrb(
                icon = icon,
                selected = true,
                orbSize = 52.dp,
                iconSize = 26.dp
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (primaryActionLabel != null && onPrimaryAction != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (secondaryActionLabel != null && onSecondaryAction != null) {
                        OutlinedButton(
                            onClick = onSecondaryAction,
                            modifier = Modifier.defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                        ) {
                            Text(secondaryActionLabel)
                        }
                    }
                    Button(
                        onClick = onPrimaryAction,
                        modifier = Modifier.defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                    ) {
                        Text(primaryActionLabel, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ============================================================================
// 10. OperationFeedback — Explicit Artifact Save / Share / Failure Feedback Card
// ============================================================================

@Composable
fun OperationFeedback(
    title: String,
    detailText: String,
    sha256Hex: String? = null,
    isError: Boolean = false,
    onShareClick: (() -> Unit)? = null,
    onDismissClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val sem = LocalGamalSemanticColors.current
    val bg = if (isError) sem.dangerBg else sem.validatedBg
    val fg = if (isError) sem.dangerFg else sem.validatedFg

    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(GamalStudioMetrics.MediumCardRadius),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.40f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (isError) GamalIcons.WarningTriangle else GamalIcons.CheckVerified,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = fg,
                    modifier = Modifier.weight(1f)
                )
                if (onDismissClick != null) {
                    TextButton(
                        onClick = onDismissClick,
                        modifier = Modifier.defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                    ) {
                        Text(tr("Dismiss", "إغلاق"), color = fg)
                    }
                }
            }
            Text(
                text = detailText,
                style = MaterialTheme.typography.bodySmall,
                color = fg.copy(alpha = 0.92f)
            )
            if (!sha256Hex.isNullOrBlank()) {
                LtrNumericText(
                    text = "SHA-256: ${sha256Hex.take(24)}…",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = fg
                )
            }
            if (!isError && onShareClick != null) {
                Button(
                    onClick = onShareClick,
                    colors = ButtonDefaults.buttonColors(containerColor = fg, contentColor = bg),
                    modifier = Modifier.defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                ) {
                    Icon(GamalIcons.ShareExport, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Share / Open Exported File", "مشاركة أو فتح الملف المصدّر"), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ============================================================================
// 11. FieldModeSelector — Explicit Theme + Field Daylight / Field Night Picker
// ============================================================================

@Composable
fun FieldModeSelector(
    selectedMode: AppThemeMode,
    onSelectMode: (AppThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppThemeMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            val subtitle = when (mode) {
                AppThemeMode.SYSTEM -> tr("Follows Android system day/night schedule.", "يتبع إعداد النظام التلقائي للوضع النهاري والليلي.")
                AppThemeMode.LIGHT -> tr("Balanced office & control-room light workspace.", "مساحة عمل فاتحة متوازنة للمكاتب وغرف التحكم.")
                AppThemeMode.DARK -> tr("Low-glare slate obsidian workspace for extended analysis.", "مساحة عمل داكنة هادئة للتدقيق الهندسي الطويل.")
                AppThemeMode.FIELD_DAY -> tr("Maximum daylight contrast (#050D17 on crisp white) with zero reflection.", "تباين نهاري أقصى للقراءة الميدانية تحت الإضاءة الساطعة دون انعكاس.")
                AppThemeMode.FIELD_HIGH_CONTRAST -> tr("High-visibility dark slate (#111820) for night inspections without OLED halation.", "تباين ليلي عالٍ للفحص الميداني الليلي دون توهج مزعج للعين.")
            }
            Surface(
                onClick = { onSelectMode(mode) },
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(GamalStudioMetrics.InnerControlRadius),
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RadioButton(selected = selected, onClick = null)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (lang == AppLanguage.ARABIC) mode.labelAr else mode.labelEn,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// 12. AccessibleChartSummary — Non-Visual Textual / Tabular Alternative for Canvas & 3D
// ============================================================================

@Composable
fun AccessibleChartSummary(
    summaryTitle: String,
    spokenSummary: String,
    keyValues: List<Pair<String, String>> = emptyList(),
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable(summaryTitle) { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(GamalStudioMetrics.InnerControlRadius),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "$summaryTitle: $spokenSummary"
            }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = GamalIcons.InfoCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = summaryTitle,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (expanded) tr("Hide Text", "إخفاء النص") else tr("Text Summary", "ملخص نصي"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = spokenSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    keyValues.forEach { (k, v) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(k, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LtrNumericText(v, style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace))
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 13. ModelFallbackPanel — Honest 3D-to-2D Fallback Explanation Panel
// ============================================================================

@Composable
fun ModelFallbackPanel(
    supportsGlEs2: Boolean,
    prefer2DPreferenceEnabled: Boolean,
    onSwitchTo3DClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val reasonText = when {
        !supportsGlEs2 -> tr(
            "OpenGL ES 2.0 hardware acceleration is unavailable in this runtime; rendering authoritative 2D CAD Blueprint instead.",
            "تسريع الرسوميات OpenGL ES 2.0 غير متاح في بيئة التشغيل الحالية؛ يتم عرض مخطط CAD ثنائي الأبعاد المعتمد بدلاً منه."
        )
        prefer2DPreferenceEnabled -> tr(
            "2D CAD Blueprint fallback is enabled in Settings for reduced GPU power usage.",
            "وضع مخطط CAD ثنائي الأبعاد مفعّل من الإعدادات لتقليل استهلاك المعالج الرسومي والطاقة."
        )
        else -> tr(
            "Viewing 2D CAD Blueprint mode. Calculations always use exact analytical/numerical models independent of 3D rendering.",
            "أنت تستعرض وضع مخطط CAD ثنائي الأبعاد. جميع الحسابات تعتمد على المحرك الرياضي الدقيق بمعزل عن العرض ثلاثي الأبعاد."
        )
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(GamalStudioMetrics.InnerControlRadius),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = GamalIcons.Cube3D,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = reasonText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (supportsGlEs2 && onSwitchTo3DClick != null) {
                OutlinedButton(
                    onClick = onSwitchTo3DClick,
                    modifier = Modifier.defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                ) {
                    Text(tr("Open 3D", "فتح 3D"), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
