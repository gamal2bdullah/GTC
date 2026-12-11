package com.gamaltankcalc.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Unified Lucide-24 × Phosphor-Duotone Interactive Vector Icon System for GamalTankCalc V4.
 *
 * Design Specification (Strict Single-Hand Cohesion):
 *  - Grid: 24dp × 24dp coordinate space with >= 2px optical safe padding (live box 2..22).
 *  - Stroke: Uniform 2.0px centered paths, StrokeCap.Round, StrokeJoin.Round, >= 2px inner separation.
 *  - True Duotone Layering: Primary icons carry a subtle 18–22% alpha inner silhouette layer paired
 *    with 100% crisp 2px outlines. Because Jetpack Compose `Icon(tint = ...)` applies SrcIn alpha
 *    modulation, every icon automatically renders as a harmonious duotone glyph in any theme color!
 *  - Custom Domain Tank-Engineering Icons (Vessel Heads, Clinometer, Radar Probe, Sight-Glass,
 *    Strapping Tower, Leibniz dV/dh, CalcPad) are drafted on the exact same 24×24 Lucide grid.
 */
object GamalIcons {

    private fun lucideDuotone(
        name: String,
        autoMirror: Boolean = false,
        duotoneAlpha: Float = 0.17f,
        strokeWidth: Float = 2.0f,
        duotoneFillBlock: (PathBuilder.() -> Unit)? = null,
        strokeBlock: PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror
    ).apply {
        if (duotoneFillBlock != null) {
            path(
                fill = SolidColor(Color.White.copy(alpha = duotoneAlpha)),
                stroke = null,
                pathFillType = PathFillType.NonZero,
                pathBuilder = duotoneFillBlock
            )
        }
        path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = PathFillType.NonZero,
            pathBuilder = strokeBlock
        )
    }.build()

    private fun roundRectPath(
        pb: PathBuilder,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        r: Float
    ) {
        pb.moveTo(x + r, y)
        pb.lineTo(x + w - r, y)
        pb.quadTo(x + w, y, x + w, y + r)
        pb.lineTo(x + w, y + h - r)
        pb.quadTo(x + w, y + h, x + w - r, y + h)
        pb.lineTo(x + r, y + h)
        pb.quadTo(x, y + h, x, y + h - r)
        pb.lineTo(x, y + r)
        pb.quadTo(x, y, x + r, y)
        pb.close()
    }

    private fun PathBuilder.ovalArc(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        startDeg: Float,
        sweepDeg: Float,
        forceMoveTo: Boolean = false
    ) {
        val cx = (left + right) * 0.5f
        val cy = (top + bottom) * 0.5f
        val rx = (right - left) * 0.5f
        val ry = (bottom - top) * 0.5f
        val degToRad = (PI / 180.0).toFloat()
        if (forceMoveTo) {
            val sRad = startDeg * degToRad
            moveTo(cx + rx * cos(sRad), cy + ry * sin(sRad))
        }
        val steps = max(1, ceil(abs(sweepDeg) / 140f).toInt())
        val stepSweep = sweepDeg / steps
        val positive = sweepDeg >= 0f
        for (i in 1..steps) {
            val endRad = (startDeg + stepSweep * i) * degToRad
            arcTo(
                horizontalEllipseRadius = rx,
                verticalEllipseRadius = ry,
                theta = 0f,
                isMoreThanHalf = false,
                isPositiveArc = positive,
                x1 = cx + rx * cos(endRad),
                y1 = cy + ry * sin(endRad)
            )
        }
    }

    private fun circlePath(pb: PathBuilder, cx: Float, cy: Float, r: Float) {
        pb.moveTo(cx + r, cy)
        pb.ovalArc(cx - r, cy - r, cx + r, cy + r, 0f, 360f, false)
        pb.close()
    }

    // ========================================================================
    // 1. Core Global Navigation & App Chrome (Lucide `layout-grid`, `folder`, `settings`, etc.)
    // ========================================================================

    val Dashboard: ImageVector by lazy {
        lucideDuotone(
            name = "LucideLayoutDashboard",
            duotoneFillBlock = {
                roundRectPath(this, 3f, 3f, 8f, 9f, 2f)
                roundRectPath(this, 13f, 12f, 8f, 9f, 2f)
            }
        ) {
            roundRectPath(this, 3f, 3f, 8f, 9f, 2f)
            roundRectPath(this, 13f, 3f, 8f, 5f, 2f)
            roundRectPath(this, 13f, 12f, 8f, 9f, 2f)
            roundRectPath(this, 3f, 16f, 8f, 5f, 2f)
        }
    }

    val Folder: ImageVector by lazy {
        lucideDuotone(
            name = "LucideFolderKanban",
            duotoneFillBlock = {
                moveTo(3f, 9f); lineTo(21f, 9f); lineTo(21f, 18f)
                quadTo(21f, 20f, 19f, 20f); lineTo(5f, 20f)
                quadTo(3f, 20f, 3f, 18f); close()
            }
        ) {
            moveTo(4f, 20f); lineTo(20f, 20f)
            quadTo(21.5f, 20f, 21.5f, 18.5f); lineTo(21.5f, 8.5f)
            quadTo(21.5f, 7f, 20f, 7f); lineTo(12.2f, 7f)
            lineTo(9.8f, 4.5f); lineTo(4f, 4.5f)
            quadTo(2.5f, 4.5f, 2.5f, 6f); lineTo(2.5f, 18.5f)
            quadTo(2.5f, 20f, 4f, 20f)
            moveTo(8f, 11f); lineTo(8f, 16f)
            moveTo(12f, 11f); lineTo(12f, 14f)
            moveTo(16f, 11f); lineTo(16f, 17f)
        }
    }

    val StorageTank: ImageVector by lazy {
        lucideDuotone(
            name = "DomainStorageVessel",
            duotoneFillBlock = {
                moveTo(4.5f, 13.5f)
                quadTo(8f, 12.3f, 12f, 13.5f)
                quadTo(16f, 14.7f, 19.5f, 13.5f)
                lineTo(19.5f, 15.5f)
                quadTo(19.5f, 17.5f, 16.5f, 17.5f)
                lineTo(7.5f, 17.5f)
                quadTo(4.5f, 17.5f, 4.5f, 15.5f)
                close()
            }
        ) {
            // Horizontal dished pressure vessel on twin saddles
            moveTo(7.2f, 6.5f); lineTo(16.8f, 6.5f)
            ovalArc(13.8f, 6.5f, 20.5f, 17.5f, 270f, 180f, false)
            lineTo(7.2f, 17.5f)
            ovalArc(3.5f, 6.5f, 10.2f, 17.5f, 90f, 180f, false)
            // Manway nozzle
            moveTo(10.5f, 6.5f); lineTo(10.5f, 4.2f)
            moveTo(13.5f, 6.5f); lineTo(13.5f, 4.2f)
            moveTo(9.5f, 4.2f); lineTo(14.5f, 4.2f)
            // Liquid wave meniscus
            moveTo(4.4f, 13.2f)
            quadTo(8.2f, 11.9f, 12f, 13.2f)
            quadTo(15.8f, 14.5f, 19.6f, 13.2f)
            // Saddle piers
            moveTo(8f, 17.5f); lineTo(6.8f, 20.5f)
            moveTo(16f, 17.5f); lineTo(17.2f, 20.5f)
        }
    }

    val Calculate: ImageVector by lazy {
        lucideDuotone(
            name = "LucideCalculator",
            duotoneFillBlock = {
                roundRectPath(this, 6.5f, 5.5f, 11f, 4.2f, 1.2f)
            }
        ) {
            roundRectPath(this, 4f, 2.5f, 16f, 19f, 2.5f)
            roundRectPath(this, 7.2f, 5.8f, 9.6f, 3.6f, 1f)
            moveTo(8f, 13.2f); lineTo(8.05f, 13.2f)
            moveTo(12f, 13.2f); lineTo(12.05f, 13.2f)
            moveTo(16f, 13.2f); lineTo(16.05f, 13.2f)
            moveTo(8f, 17.2f); lineTo(8.05f, 17.2f)
            moveTo(12f, 17.2f); lineTo(16f, 17.2f)
        }
    }

    val ReportDoc: ImageVector by lazy {
        lucideDuotone(
            name = "LucideFileSpreadsheet",
            duotoneFillBlock = {
                roundRectPath(this, 5f, 3f, 14f, 18f, 2f)
            },
            duotoneAlpha = 0.13f
        ) {
            moveTo(14f, 2.5f); lineTo(6.5f, 2.5f)
            quadTo(4.5f, 2.5f, 4.5f, 4.5f); lineTo(4.5f, 19.5f)
            quadTo(4.5f, 21.5f, 6.5f, 21.5f); lineTo(17.5f, 21.5f)
            quadTo(19.5f, 21.5f, 19.5f, 19.5f); lineTo(19.5f, 8f); close()
            moveTo(14f, 2.5f); lineTo(14f, 8f); lineTo(19.5f, 8f)
            moveTo(8f, 13f); lineTo(16f, 13f)
            moveTo(8f, 17f); lineTo(13.5f, 17f)
        }
    }

    val SettingsCog: ImageVector by lazy {
        lucideDuotone(
            name = "LucideSettings",
            duotoneFillBlock = { circlePath(this, 12f, 12f, 5.2f) }
        ) {
            circlePath(this, 12f, 12f, 3.2f)
            // Precision 8-station Lucide gear crown
            moveTo(12f, 2.5f); lineTo(12f, 4.8f)
            moveTo(12f, 19.2f); lineTo(12f, 21.5f)
            moveTo(2.5f, 12f); lineTo(4.8f, 12f)
            moveTo(19.2f, 12f); lineTo(21.5f, 12f)
            moveTo(5.3f, 5.3f); lineTo(6.9f, 6.9f)
            moveTo(17.1f, 17.1f); lineTo(18.7f, 18.7f)
            moveTo(18.7f, 5.3f); lineTo(17.1f, 6.9f)
            moveTo(6.9f, 17.1f); lineTo(5.3f, 18.7f)
            circlePath(this, 12f, 12f, 7.2f)
        }
    }

    val ArrowBack: ImageVector by lazy {
        lucideDuotone(name = "LucideArrowLeft", autoMirror = true) {
            moveTo(19f, 12f); lineTo(5f, 12f)
            moveTo(12f, 19f); lineTo(5f, 12f); lineTo(12f, 5f)
        }
    }

    val Cube3D: ImageVector by lazy {
        lucideDuotone(
            name = "LucideBox3D",
            duotoneFillBlock = {
                moveTo(12f, 12f); lineTo(20.5f, 7.2f); lineTo(20.5f, 16.8f); lineTo(12f, 21.5f); close()
            }
        ) {
            moveTo(12f, 2.5f); lineTo(20.5f, 7.2f); lineTo(20.5f, 16.8f)
            lineTo(12f, 21.5f); lineTo(3.5f, 16.8f); lineTo(3.5f, 7.2f); close()
            moveTo(3.5f, 7.2f); lineTo(12f, 12f); lineTo(20.5f, 7.2f)
            moveTo(12f, 12f); lineTo(12f, 21.5f)
        }
    }

    val HistoryClock: ImageVector by lazy {
        lucideDuotone(
            name = "LucideHistory",
            duotoneFillBlock = { circlePath(this, 12f, 12f, 8.2f) },
            duotoneAlpha = 0.12f
        ) {
            moveTo(3.2f, 12f)
            ovalArc(3f, 3f, 21f, 21f, 180f, 300f, false)
            moveTo(3f, 4.5f); lineTo(3f, 9.5f); lineTo(8f, 9.5f)
            moveTo(12f, 7.5f); lineTo(12f, 12.2f); lineTo(15.5f, 14.2f)
        }
    }

    val StarOutline: ImageVector by lazy {
        lucideDuotone(name = "LucideStarOutline") {
            moveTo(12f, 2.8f)
            lineTo(14.85f, 8.6f); lineTo(21.2f, 9.5f)
            lineTo(16.6f, 14.0f); lineTo(17.7f, 20.4f)
            lineTo(12f, 17.4f); lineTo(6.3f, 20.4f)
            lineTo(7.4f, 14.0f); lineTo(2.8f, 9.5f)
            lineTo(9.15f, 8.6f); close()
        }
    }

    val StarFilled: ImageVector by lazy {
        lucideDuotone(
            name = "LucideStarDuotone",
            duotoneAlpha = 0.34f,
            duotoneFillBlock = {
                moveTo(12f, 2.8f)
                lineTo(14.85f, 8.6f); lineTo(21.2f, 9.5f)
                lineTo(16.6f, 14.0f); lineTo(17.7f, 20.4f)
                lineTo(12f, 17.4f); lineTo(6.3f, 20.4f)
                lineTo(7.4f, 14.0f); lineTo(2.8f, 9.5f)
                lineTo(9.15f, 8.6f); close()
            }
        ) {
            moveTo(12f, 2.8f)
            lineTo(14.85f, 8.6f); lineTo(21.2f, 9.5f)
            lineTo(16.6f, 14.0f); lineTo(17.7f, 20.4f)
            lineTo(12f, 17.4f); lineTo(6.3f, 20.4f)
            lineTo(7.4f, 14.0f); lineTo(2.8f, 9.5f)
            lineTo(9.15f, 8.6f); close()
        }
    }

    // ========================================================================
    // 2. Precision Engineering, Gauging & Parametric Controls
    // ========================================================================

    val RulerDimension: ImageVector by lazy {
        lucideDuotone(
            name = "LucideRuler",
            duotoneFillBlock = { roundRectPath(this, 2.5f, 7.5f, 19f, 9f, 2f) }
        ) {
            roundRectPath(this, 2.5f, 7.5f, 19f, 9f, 2f)
            moveTo(6.5f, 7.5f); lineTo(6.5f, 11.5f)
            moveTo(10.2f, 7.5f); lineTo(10.2f, 10.2f)
            moveTo(13.8f, 7.5f); lineTo(13.8f, 11.5f)
            moveTo(17.5f, 7.5f); lineTo(17.5f, 10.2f)
        }
    }

    val SensorRadar: ImageVector by lazy {
        lucideDuotone(
            name = "DomainRadarWaveProbe",
            duotoneFillBlock = {
                moveTo(12f, 6f); lineTo(17.5f, 17.5f); lineTo(6.5f, 17.5f); close()
            },
            duotoneAlpha = 0.14f
        ) {
            // Top radar transmitter flange
            roundRectPath(this, 8.5f, 2.5f, 7f, 3.2f, 1.2f)
            moveTo(12f, 5.7f); lineTo(12f, 8.2f)
            // Acoustic / radar wave arcs
            moveTo(8.5f, 11.2f); quadTo(12f, 13.6f, 15.5f, 11.2f)
            moveTo(6.2f, 14.8f); quadTo(12f, 18.2f, 17.8f, 14.8f)
            moveTo(4f, 19.5f); lineTo(20f, 19.5f)
        }
    }

    val FluidDrop: ImageVector by lazy {
        lucideDuotone(
            name = "LucideDroplet",
            duotoneFillBlock = {
                moveTo(12f, 3f)
                quadTo(19f, 10.8f, 19f, 15f)
                ovalArc(5f, 8f, 19f, 22f, 0f, 180f, false)
                quadTo(5f, 10.8f, 12f, 3f)
                close()
            }
        ) {
            moveTo(12f, 2.8f)
            quadTo(19f, 10.5f, 19f, 14.8f)
            ovalArc(5f, 7.8f, 19f, 21.5f, 0f, 180f, false)
            quadTo(5f, 10.5f, 12f, 2.8f)
            close()
            // Specular droplet highlight arc
            moveTo(9.2f, 15.2f)
            quadTo(9.2f, 17.5f, 11.5f, 18.0f)
        }
    }

    val CalibrationTape: ImageVector by lazy {
        lucideDuotone(
            name = "DomainStrappingTape",
            duotoneFillBlock = { circlePath(this, 10f, 12f, 6.8f) }
        ) {
            circlePath(this, 10f, 12f, 6.8f)
            circlePath(this, 10f, 12f, 2.3f)
            moveTo(14.8f, 16.8f); lineTo(21.2f, 16.8f); lineTo(21.2f, 19.5f)
            moveTo(18f, 16.8f); lineTo(18f, 18.5f)
        }
    }

    val TableChart: ImageVector by lazy {
        lucideDuotone(
            name = "LucideTableProperties",
            duotoneFillBlock = { roundRectPath(this, 3f, 3.5f, 18f, 5f, 2f) }
        ) {
            roundRectPath(this, 3f, 3.5f, 18f, 17f, 2.2f)
            moveTo(3f, 9f); lineTo(21f, 9f)
            moveTo(3f, 14.8f); lineTo(21f, 14.8f)
            moveTo(9.5f, 9f); lineTo(9.5f, 20.5f)
        }
    }

    val ShareExport: ImageVector by lazy {
        lucideDuotone(name = "LucideShare", autoMirror = false) {
            moveTo(12f, 3f); lineTo(12f, 15f)
            moveTo(7.5f, 7.5f); lineTo(12f, 3f); lineTo(16.5f, 7.5f)
            moveTo(4.5f, 13.5f); lineTo(4.5f, 19f)
            quadTo(4.5f, 20.8f, 6.3f, 20.8f); lineTo(17.7f, 20.8f)
            quadTo(19.5f, 20.8f, 19.5f, 19f); lineTo(19.5f, 13.5f)
        }
    }

    val UploadImport: ImageVector by lazy {
        lucideDuotone(name = "LucideDownloadArchive") {
            moveTo(12f, 3.2f); lineTo(12f, 15.2f)
            moveTo(7.5f, 11f); lineTo(12f, 15.5f); lineTo(16.5f, 11f)
            moveTo(4.5f, 14.5f); lineTo(4.5f, 19f)
            quadTo(4.5f, 20.8f, 6.3f, 20.8f); lineTo(17.7f, 20.8f)
            quadTo(19.5f, 20.8f, 19.5f, 19f); lineTo(19.5f, 14.5f)
        }
    }

    val CopyClipboard: ImageVector by lazy {
        lucideDuotone(
            name = "LucideCopy",
            duotoneFillBlock = { roundRectPath(this, 8.5f, 8.5f, 12f, 12f, 2.2f) }
        ) {
            roundRectPath(this, 8.5f, 8.5f, 12f, 12f, 2.2f)
            moveTo(5.2f, 15.2f); lineTo(4.5f, 15.2f)
            quadTo(3.2f, 15.2f, 3.2f, 13.8f); lineTo(3.2f, 4.8f)
            quadTo(3.2f, 3.2f, 4.8f, 3.2f); lineTo(13.8f, 3.2f)
            quadTo(15.2f, 3.2f, 15.2f, 4.5f); lineTo(15.2f, 5.2f)
        }
    }

    val CheckVerified: ImageVector by lazy {
        lucideDuotone(
            name = "LucideShieldCheck",
            duotoneFillBlock = { circlePath(this, 12f, 12f, 9f) }
        ) {
            circlePath(this, 12f, 12f, 9.2f)
            moveTo(8.2f, 12.3f); lineTo(10.8f, 14.9f); lineTo(16.0f, 9.5f)
        }
    }

    val WarningTriangle: ImageVector by lazy {
        lucideDuotone(
            name = "LucideAlertTriangle",
            duotoneFillBlock = {
                moveTo(12f, 3.5f); lineTo(21.2f, 19.8f); lineTo(2.8f, 19.8f); close()
            }
        ) {
            moveTo(10.6f, 4.2f)
            quadTo(12f, 2.2f, 13.4f, 4.2f)
            lineTo(21.0f, 18.0f)
            quadTo(22.1f, 20.2f, 19.6f, 20.2f)
            lineTo(4.4f, 20.2f)
            quadTo(1.9f, 20.2f, 3.0f, 18.0f)
            close()
            moveTo(12f, 9.5f); lineTo(12f, 13.8f)
            moveTo(12f, 17.0f); lineTo(12.04f, 17.0f)
        }
    }

    val SearchLens: ImageVector by lazy {
        lucideDuotone(
            name = "LucideSearch",
            duotoneFillBlock = { circlePath(this, 10.8f, 10.8f, 7.2f) },
            duotoneAlpha = 0.14f
        ) {
            circlePath(this, 10.8f, 10.8f, 7.2f)
            moveTo(16.2f, 16.2f); lineTo(21.0f, 21.0f)
        }
    }

    val ThemeContrast: ImageVector by lazy {
        lucideDuotone(
            name = "LucideSunMoon",
            duotoneFillBlock = {
                moveTo(12f, 3f)
                ovalArc(3f, 3f, 21f, 21f, 270f, 180f, false)
                close()
            },
            duotoneAlpha = 0.24f
        ) {
            circlePath(this, 12f, 12f, 8.8f)
            moveTo(12f, 3.2f); lineTo(12f, 20.8f)
            moveTo(12f, 7.5f); lineTo(16.5f, 7.5f)
            moveTo(12f, 12f); lineTo(18f, 12f)
            moveTo(12f, 16.5f); lineTo(16.5f, 16.5f)
        }
    }

    val SparkleWizard: ImageVector by lazy {
        lucideDuotone(
            name = "LucideSparkles",
            duotoneAlpha = 0.24f,
            duotoneFillBlock = {
                moveTo(11.5f, 3f)
                lineTo(13.5f, 8.5f); lineTo(19f, 10.5f)
                lineTo(13.5f, 12.5f); lineTo(11.5f, 18f)
                lineTo(9.5f, 12.5f); lineTo(4f, 10.5f)
                lineTo(9.5f, 8.5f); close()
            }
        ) {
            moveTo(11.5f, 3f)
            lineTo(13.5f, 8.5f); lineTo(19f, 10.5f)
            lineTo(13.5f, 12.5f); lineTo(11.5f, 18f)
            lineTo(9.5f, 12.5f); lineTo(4f, 10.5f)
            lineTo(9.5f, 8.5f); close()
            moveTo(18.5f, 16f); lineTo(18.5f, 20.5f)
            moveTo(16.25f, 18.25f); lineTo(20.75f, 18.25f)
        }
    }

    val SwapSync: ImageVector by lazy {
        lucideDuotone(name = "LucideArrowLeftRight") {
            moveTo(4f, 8f); lineTo(20f, 8f)
            moveTo(16f, 4f); lineTo(20f, 8f); lineTo(16f, 12f)
            moveTo(20f, 16f); lineTo(4f, 16f)
            moveTo(8f, 12f); lineTo(4f, 16f); lineTo(8f, 20f)
        }
    }

    val TrashDelete: ImageVector by lazy {
        lucideDuotone(
            name = "LucideTrash2",
            duotoneFillBlock = { roundRectPath(this, 6f, 6.5f, 12f, 14f, 2f) }
        ) {
            moveTo(3.5f, 6.5f); lineTo(20.5f, 6.5f)
            moveTo(8.8f, 6.5f); lineTo(8.8f, 4.2f)
            quadTo(8.8f, 3f, 10f, 3f); lineTo(14f, 3f)
            quadTo(15.2f, 3f, 15.2f, 4.2f); lineTo(15.2f, 6.5f)
            moveTo(6f, 6.5f); lineTo(6.8f, 19.2f)
            quadTo(6.9f, 20.8f, 8.5f, 20.8f); lineTo(15.5f, 20.8f)
            quadTo(17.1f, 20.8f, 17.2f, 19.2f); lineTo(18f, 6.5f)
            moveTo(10.2f, 10.8f); lineTo(10.2f, 16.5f)
            moveTo(13.8f, 10.8f); lineTo(13.8f, 16.5f)
        }
    }

    val CloseCross: ImageVector by lazy {
        lucideDuotone(name = "LucideX") {
            moveTo(6.5f, 6.5f); lineTo(17.5f, 17.5f)
            moveTo(17.5f, 6.5f); lineTo(6.5f, 17.5f)
        }
    }

    val CommandBolt: ImageVector by lazy {
        lucideDuotone(
            name = "LucideZap",
            duotoneAlpha = 0.24f,
            duotoneFillBlock = {
                moveTo(13.2f, 2.5f); lineTo(4.5f, 13.5f); lineTo(11.8f, 13.5f)
                lineTo(10.8f, 21.5f); lineTo(19.5f, 10.5f); lineTo(12.2f, 10.5f); close()
            }
        ) {
            moveTo(13.2f, 2.5f); lineTo(4.5f, 13.5f); lineTo(11.8f, 13.5f)
            lineTo(10.8f, 21.5f); lineTo(19.5f, 10.5f); lineTo(12.2f, 10.5f); close()
        }
    }

    val PlusFine: ImageVector by lazy {
        lucideDuotone(name = "LucidePlus") {
            moveTo(12f, 5f); lineTo(12f, 19f)
            moveTo(5f, 12f); lineTo(19f, 12f)
        }
    }

    val PlusCircle: ImageVector by lazy {
        lucideDuotone(
            name = "LucidePlusCircle",
            duotoneFillBlock = { circlePath(this, 12f, 12f, 9f) }
        ) {
            circlePath(this, 12f, 12f, 9.2f)
            moveTo(12f, 8f); lineTo(12f, 16f)
            moveTo(8f, 12f); lineTo(16f, 12f)
        }
    }

    val MinusFine: ImageVector by lazy {
        lucideDuotone(name = "LucideMinus") {
            moveTo(5f, 12f); lineTo(19f, 12f)
        }
    }

    val EditPen: ImageVector by lazy {
        lucideDuotone(
            name = "LucidePencil",
            duotoneFillBlock = {
                moveTo(14.5f, 5.5f); lineTo(18.5f, 9.5f); lineTo(8.5f, 19.5f); lineTo(4.5f, 19.5f); lineTo(4.5f, 15.5f); close()
            }
        ) {
            moveTo(17f, 3.2f)
            quadTo(18.8f, 2.2f, 20.2f, 3.8f)
            quadTo(21.8f, 5.2f, 20.8f, 7f)
            lineTo(8.2f, 19.6f); lineTo(3.5f, 20.5f); lineTo(4.4f, 15.8f); close()
            moveTo(14.5f, 5.8f); lineTo(18.2f, 9.5f)
        }
    }

    val SlidersTune: ImageVector by lazy {
        lucideDuotone(name = "LucideSlidersHorizontal") {
            moveTo(3.5f, 6.5f); lineTo(10f, 6.5f)
            moveTo(14f, 6.5f); lineTo(20.5f, 6.5f)
            circlePath(this, 12f, 6.5f, 2f)
            moveTo(3.5f, 12f); lineTo(14f, 12f)
            moveTo(18f, 12f); lineTo(20.5f, 12f)
            circlePath(this, 16f, 12f, 2f)
            moveTo(3.5f, 17.5f); lineTo(6f, 17.5f)
            moveTo(10f, 17.5f); lineTo(20.5f, 17.5f)
            circlePath(this, 8f, 17.5f, 2f)
        }
    }

    val GaugeDial: ImageVector by lazy {
        lucideDuotone(
            name = "LucideGauge",
            duotoneFillBlock = {
                moveTo(3.5f, 16.5f)
                ovalArc(3.5f, 5f, 20.5f, 22f, 180f, 180f, false)
                close()
            }
        ) {
            moveTo(3.5f, 16.5f)
            ovalArc(3.5f, 5f, 20.5f, 22f, 180f, 180f, false)
            circlePath(this, 12f, 16f, 1.8f)
            moveTo(13.2f, 14.8f); lineTo(16.8f, 10.2f)
        }
    }

    val ShieldLock: ImageVector by lazy {
        lucideDuotone(
            name = "LucideShield",
            duotoneFillBlock = {
                moveTo(12f, 2.8f); lineTo(19.5f, 5.8f); lineTo(19.5f, 11.8f)
                quadTo(19.5f, 17.8f, 12f, 21.2f)
                quadTo(4.5f, 17.8f, 4.5f, 11.8f); lineTo(4.5f, 5.8f); close()
            }
        ) {
            moveTo(12f, 2.8f); lineTo(19.5f, 5.8f); lineTo(19.5f, 11.8f)
            quadTo(19.5f, 17.8f, 12f, 21.2f)
            quadTo(4.5f, 17.8f, 4.5f, 11.8f); lineTo(4.5f, 5.8f); close()
            moveTo(9.5f, 12f); lineTo(11.3f, 13.8f); lineTo(15f, 10f)
        }
    }

    val CompassAngle: ImageVector by lazy {
        lucideDuotone(
            name = "DomainAngleProtractor",
            duotoneFillBlock = {
                moveTo(4f, 19f); lineTo(19.5f, 6.5f); lineTo(19.5f, 19f); close()
            }
        ) {
            moveTo(20f, 19f); lineTo(4f, 19f); lineTo(19.2f, 6.2f)
            moveTo(12.8f, 19f)
            ovalArc(6.5f, 12.5f, 13f, 25.5f, 0f, -42f, false)
        }
    }

    val LayersStack: ImageVector by lazy {
        lucideDuotone(
            name = "LucideLayers",
            duotoneFillBlock = {
                moveTo(12f, 3f); lineTo(21f, 7.8f); lineTo(12f, 12.5f); lineTo(3f, 7.8f); close()
            }
        ) {
            moveTo(12f, 3f); lineTo(21f, 7.8f); lineTo(12f, 12.5f); lineTo(3f, 7.8f); close()
            moveTo(3f, 12.4f); lineTo(12f, 17.1f); lineTo(21f, 12.4f)
            moveTo(3f, 16.8f); lineTo(12f, 21.4f); lineTo(21f, 16.8f)
        }
    }

    val ChevronForward: ImageVector by lazy {
        lucideDuotone(name = "LucideChevronRight", autoMirror = true) {
            moveTo(9f, 5.5f); lineTo(15.5f, 12f); lineTo(9f, 18.5f)
        }
    }

    val ChevronDown: ImageVector by lazy {
        lucideDuotone(name = "LucideChevronDown") {
            moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f)
        }
    }

    val KeypadCalc: ImageVector by lazy {
        lucideDuotone(
            name = "DomainCalcPadMatrix",
            duotoneFillBlock = { roundRectPath(this, 3.5f, 3.5f, 17f, 17f, 3f) }
        ) {
            roundRectPath(this, 3.5f, 3.5f, 17f, 17f, 3f)
            moveTo(9.2f, 7f); lineTo(9.2f, 17f)
            moveTo(14.8f, 7f); lineTo(14.8f, 17f)
            moveTo(7f, 9.5f); lineTo(17f, 9.5f)
            moveTo(7f, 14.5f); lineTo(17f, 14.5f)
        }
    }

    val WavePulse: ImageVector by lazy {
        lucideDuotone(name = "DomainLeibnizWave") {
            moveTo(2.5f, 12f)
            quadTo(5.8f, 5.5f, 9f, 12f)
            quadTo(12.2f, 18.5f, 15.5f, 12f)
            quadTo(18.5f, 6.5f, 21.5f, 12f)
            moveTo(2.5f, 17.5f); lineTo(21.5f, 17.5f)
        }
    }

    val DualProjection: ImageVector by lazy {
        lucideDuotone(
            name = "DomainDualCadProjection",
            duotoneFillBlock = {
                roundRectPath(this, 2.5f, 5f, 11f, 14f, 2f)
                circlePath(this, 18f, 12f, 3.5f)
            }
        ) {
            roundRectPath(this, 2.5f, 5f, 11f, 14f, 2f)
            moveTo(2.5f, 13.5f); lineTo(13.5f, 13.5f)
            circlePath(this, 18.2f, 12f, 3.5f)
            moveTo(15f, 13.5f); lineTo(21.4f, 13.5f)
        }
    }

    val SpiritLevel: ImageVector by lazy {
        lucideDuotone(
            name = "DomainClinometerBubble",
            duotoneFillBlock = { roundRectPath(this, 2.5f, 8f, 19f, 8f, 4f) }
        ) {
            roundRectPath(this, 2.5f, 8f, 19f, 8f, 4f)
            moveTo(9f, 8f); lineTo(9f, 16f)
            moveTo(15f, 8f); lineTo(15f, 16f)
            circlePath(this, 12f, 12f, 1.8f)
        }
    }

    val Orbit360: ImageVector by lazy {
        lucideDuotone(
            name = "DomainTurntableOrbit360",
            duotoneFillBlock = { circlePath(this, 12f, 11.5f, 3.5f) }
        ) {
            circlePath(this, 12f, 10.5f, 3.8f)
            moveTo(3f, 13.5f)
            quadTo(12f, 19.8f, 21f, 13.5f)
            moveTo(18.2f, 12.2f); lineTo(21f, 13.5f); lineTo(19.2f, 16.4f)
        }
    }

    val PumpTransfer: ImageVector by lazy {
        lucideDuotone(
            name = "DomainPumpTransfer",
            autoMirror = true,
            duotoneFillBlock = { circlePath(this, 11.5f, 12.5f, 5.2f) }
        ) {
            circlePath(this, 11.5f, 12.5f, 5.2f)
            moveTo(2.5f, 12.5f); lineTo(6.3f, 12.5f)
            moveTo(11.5f, 7.3f); lineTo(20.5f, 7.3f)
            moveTo(17.8f, 4.8f); lineTo(20.5f, 7.3f); lineTo(17.8f, 9.8f)
        }
    }

    val GridCards: ImageVector by lazy {
        lucideDuotone(
            name = "LucideLayoutGrid",
            duotoneFillBlock = {
                roundRectPath(this, 3.2f, 3.2f, 7.4f, 7.4f, 1.8f)
                roundRectPath(this, 13.4f, 13.4f, 7.4f, 7.4f, 1.8f)
            }
        ) {
            roundRectPath(this, 3.2f, 3.2f, 7.4f, 7.4f, 1.8f)
            roundRectPath(this, 13.4f, 3.2f, 7.4f, 7.4f, 1.8f)
            roundRectPath(this, 3.2f, 13.4f, 7.4f, 7.4f, 1.8f)
            roundRectPath(this, 13.4f, 13.4f, 7.4f, 7.4f, 1.8f)
        }
    }

    val ListRows: ImageVector by lazy {
        lucideDuotone(name = "LucideList") {
            moveTo(8.5f, 6.5f); lineTo(20.5f, 6.5f)
            moveTo(8.5f, 12f); lineTo(20.5f, 12f)
            moveTo(8.5f, 17.5f); lineTo(20.5f, 17.5f)
            circlePath(this, 4.5f, 6.5f, 1f)
            circlePath(this, 4.5f, 12f, 1f)
            circlePath(this, 4.5f, 17.5f, 1f)
        }
    }

    val SparklineTrend: ImageVector by lazy {
        lucideDuotone(name = "LucideTrendingUp", autoMirror = true) {
            moveTo(3f, 17.5f); lineTo(9f, 11.5f); lineTo(13.2f, 15.2f); lineTo(21f, 6.8f)
            moveTo(15.5f, 6.8f); lineTo(21f, 6.8f); lineTo(21f, 12.2f)
        }
    }

    val BookmarkPin: ImageVector by lazy {
        lucideDuotone(
            name = "LucideBookmark",
            duotoneFillBlock = {
                moveTo(6f, 3.5f); lineTo(18f, 3.5f); lineTo(18f, 20.5f)
                lineTo(12f, 16.5f); lineTo(6f, 20.5f); close()
            }
        ) {
            moveTo(6f, 4.8f)
            quadTo(6f, 3.2f, 7.6f, 3.2f); lineTo(16.4f, 3.2f)
            quadTo(18f, 3.2f, 18f, 4.8f); lineTo(18f, 20.5f)
            lineTo(12f, 16.5f); lineTo(6f, 20.5f); close()
        }
    }

    val DocumentPreview: ImageVector by lazy {
        lucideDuotone(
            name = "DomainA4BlueprintSheet",
            duotoneFillBlock = { roundRectPath(this, 4.5f, 2.5f, 15f, 19f, 2f) }
        ) {
            roundRectPath(this, 4.5f, 2.5f, 15f, 19f, 2.2f)
            roundRectPath(this, 7.8f, 6.2f, 8.4f, 5.2f, 1f)
            moveTo(7.8f, 14.5f); lineTo(16.2f, 14.5f)
            moveTo(7.8f, 17.8f); lineTo(13.2f, 17.8f)
        }
    }

    // ========================================================================
    // 3. Bespoke Missing Domain Icons: 6 Pressure-Vessel End-Cap Profiles
    //    Drafted strictly on the Lucide 24×24 / 2px / Round-Cap Optical Grid!
    // ========================================================================

    val HeadFlat: ImageVector by lazy {
        lucideDuotone(
            name = "DomainHeadFlat",
            duotoneFillBlock = { roundRectPath(this, 4f, 5.5f, 12f, 13f, 1f) }
        ) {
            moveTo(4f, 5.5f); lineTo(16.5f, 5.5f); lineTo(16.5f, 18.5f); lineTo(4f, 18.5f)
            // Weld seam ticks
            moveTo(16.5f, 3.8f); lineTo(16.5f, 20.2f)
            moveTo(13f, 9f); lineTo(13f, 15f)
        }
    }

    val HeadEllipsoidal: ImageVector by lazy {
        lucideDuotone(
            name = "DomainHeadEllipsoidal2To1",
            duotoneFillBlock = {
                moveTo(4f, 5.5f); lineTo(13.5f, 5.5f)
                quadTo(20.5f, 6.2f, 20.5f, 12f)
                quadTo(20.5f, 17.8f, 13.5f, 18.5f)
                lineTo(4f, 18.5f); close()
            }
        ) {
            moveTo(4f, 5.5f); lineTo(13.5f, 5.5f)
            quadTo(20.5f, 6.2f, 20.5f, 12f)
            quadTo(20.5f, 17.8f, 13.5f, 18.5f)
            lineTo(4f, 18.5f)
            // Tangent line indicator
            moveTo(13.5f, 5.5f); lineTo(13.5f, 18.5f)
        }
    }

    val HeadTorispherical: ImageVector by lazy {
        lucideDuotone(
            name = "DomainHeadTorisphericalKlopper",
            duotoneFillBlock = {
                moveTo(4f, 5.5f); lineTo(13f, 5.5f)
                quadTo(16.8f, 5.6f, 18.2f, 8.2f)
                quadTo(20.2f, 12f, 18.2f, 15.8f)
                quadTo(16.8f, 18.4f, 13f, 18.5f)
                lineTo(4f, 18.5f); close()
            }
        ) {
            moveTo(4f, 5.5f); lineTo(12.8f, 5.5f)
            quadTo(16.8f, 5.6f, 18.2f, 8.2f)
            quadTo(20.2f, 12f, 18.2f, 15.8f)
            quadTo(16.8f, 18.4f, 12.8f, 18.5f)
            lineTo(4f, 18.5f)
            // Straight flange + knuckle ticks
            moveTo(11.5f, 5.5f); lineTo(11.5f, 18.5f)
            circlePath(this, 16.5f, 8.2f, 0.7f)
            circlePath(this, 16.5f, 15.8f, 0.7f)
        }
    }

    val HeadHemispherical: ImageVector by lazy {
        lucideDuotone(
            name = "DomainHeadHemisphere",
            duotoneFillBlock = {
                moveTo(4f, 5.5f); lineTo(13f, 5.5f)
                ovalArc(6.5f, 5.5f, 19.5f, 18.5f, 270f, 180f, false)
                lineTo(4f, 18.5f); close()
            }
        ) {
            moveTo(4f, 5.5f); lineTo(13f, 5.5f)
            ovalArc(6.5f, 5.5f, 19.5f, 18.5f, 270f, 180f, false)
            lineTo(4f, 18.5f)
            moveTo(13f, 5.5f); lineTo(13f, 18.5f)
        }
    }

    val HeadSphericalCap: ImageVector by lazy {
        lucideDuotone(
            name = "DomainHeadSphericalDish",
            duotoneFillBlock = {
                moveTo(4f, 5.5f); lineTo(15f, 5.5f)
                quadTo(19.5f, 12f, 15f, 18.5f)
                lineTo(4f, 18.5f); close()
            }
        ) {
            moveTo(4f, 5.5f); lineTo(15f, 5.5f)
            quadTo(19.8f, 12f, 15f, 18.5f)
            lineTo(4f, 18.5f)
            moveTo(15f, 5.5f); lineTo(15f, 18.5f)
        }
    }

    val HeadConical: ImageVector by lazy {
        lucideDuotone(
            name = "DomainHeadConicalHopper",
            duotoneFillBlock = {
                moveTo(4f, 5.5f); lineTo(12.5f, 5.5f); lineTo(20f, 10.2f)
                lineTo(20f, 13.8f); lineTo(12.5f, 18.5f); lineTo(4f, 18.5f); close()
            }
        ) {
            moveTo(4f, 5.5f); lineTo(12.5f, 5.5f); lineTo(20f, 10.2f)
            lineTo(20f, 13.8f); lineTo(12.5f, 18.5f); lineTo(4f, 18.5f)
            moveTo(12.5f, 5.5f); lineTo(12.5f, 18.5f)
        }
    }

    val ThermometerRho: ImageVector by lazy {
        lucideDuotone(
            name = "DomainThermometerRho",
            duotoneFillBlock = { circlePath(this, 10f, 17.2f, 3.5f) }
        ) {
            moveTo(8f, 14.2f); lineTo(8f, 5.5f)
            ovalArc(8f, 3.5f, 12f, 7.5f, 180f, 180f, false)
            lineTo(12f, 14.2f)
            ovalArc(6.2f, 13.5f, 13.8f, 21.1f, 300f, 300f, false)
            moveTo(16f, 6.5f); lineTo(19.5f, 6.5f)
            moveTo(16f, 10.5f); lineTo(18.5f, 10.5f)
        }
    }

    val BookGlossary: ImageVector by lazy {
        lucideDuotone(
            name = "LucideBookOpen",
            duotoneFillBlock = {
                moveTo(12f, 5.5f); quadTo(16.5f, 4f, 21f, 5f)
                lineTo(21f, 18.5f); quadTo(16.5f, 17.5f, 12f, 19f); close()
            }
        ) {
            moveTo(12f, 5.8f); quadTo(7.5f, 4.2f, 3f, 5.2f)
            lineTo(3f, 18.8f); quadTo(7.5f, 17.8f, 12f, 19.4f)
            quadTo(16.5f, 17.8f, 21f, 18.8f); lineTo(21f, 5.2f)
            quadTo(16.5f, 4.2f, 12f, 5.8f)
            moveTo(12f, 5.8f); lineTo(12f, 19.4f)
        }
    }

    val PackageArchive: ImageVector by lazy {
        lucideDuotone(
            name = "LucidePackageGtc",
            duotoneFillBlock = {
                moveTo(12f, 2.8f); lineTo(20.5f, 7.4f); lineTo(12f, 12f); lineTo(3.5f, 7.4f); close()
            }
        ) {
            moveTo(12f, 2.8f); lineTo(20.5f, 7.4f); lineTo(20.5f, 16.6f)
            lineTo(12f, 21.2f); lineTo(3.5f, 16.6f); lineTo(3.5f, 7.4f); close()
            moveTo(3.5f, 7.4f); lineTo(12f, 12f); lineTo(20.5f, 7.4f)
            moveTo(12f, 12f); lineTo(12f, 21.2f)
            moveTo(7.8f, 5.1f); lineTo(16.2f, 9.7f)
        }
    }

    val MoreVertical: ImageVector by lazy {
        lucideDuotone(name = "LucideMoreVertical") {
            circlePath(this, 12f, 5f, 1.35f)
            circlePath(this, 12f, 12f, 1.35f)
            circlePath(this, 12f, 19f, 1.35f)
        }
    }

    val UndoAction: ImageVector by lazy {
        lucideDuotone(name = "LucideUndo2") {
            moveTo(9f, 14f); lineTo(4f, 9f); lineTo(9f, 4f)
            moveTo(4f, 9f); lineTo(14.5f, 9f)
            ovalArc(14.5f, 14f, 5f, 5f, -90f, 180f, false)
            lineTo(11f, 19f)
        }
    }

    val CompareDiff: ImageVector by lazy {
        lucideDuotone(
            name = "LucideGitCompare",
            duotoneFillBlock = {
                circlePath(this, 6f, 6f, 2.5f)
                circlePath(this, 18f, 18f, 2.5f)
            }
        ) {
            circlePath(this, 6f, 6f, 2.5f)
            circlePath(this, 18f, 18f, 2.5f)
            moveTo(8.5f, 6f); lineTo(15f, 6f); quadTo(18f, 6f, 18f, 9f); lineTo(18f, 15.5f)
            moveTo(15.5f, 18f); lineTo(9f, 18f); quadTo(6f, 18f, 6f, 15f); lineTo(6f, 8.5f)
        }
    }

    val InfoCircle: ImageVector by lazy {
        lucideDuotone(name = "LucideInfo") {
            circlePath(this, 12f, 12f, 9.5f)
            moveTo(12f, 9f); lineTo(12f, 11.5f)
            moveTo(12.04f, 13f); lineTo(12.04f, 13.5f)
        }
    }
}

/**
 * Interactive Studio Icon Orb with restrained selection scale, duotone squircle tint,
 * and crisp border rim — honors Reduce Motion.
 */
@Composable
fun GamalDuotoneOrb(
    icon: ImageVector,
    contentDescription: String? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    selected: Boolean = false,
    orbSize: Dp = 38.dp,
    iconSize: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    val scale by animateFloatAsState(
        targetValue = if (selected && !reduceMotion) 1.04f else 1.0f,
        animationSpec = GamalExpressiveMotion.spatialSnappy(reduceMotion),
        label = "orb_scale"
    )
    val shape = RoundedCornerShape(GamalStudioMetrics.InnerControlRadius)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(orbSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(accentColor.copy(alpha = if (selected) 0.20f else 0.11f))
            .border(
                width = 1.dp,
                color = accentColor.copy(alpha = if (selected) 0.50f else 0.22f),
                shape = shape
            )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = accentColor,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Restrained interactive icon honoring Reduce Motion.
 */
@Composable
fun GamalInteractiveIcon(
    icon: ImageVector,
    contentDescription: String? = null,
    selected: Boolean = false,
    tint: Color = LocalContentColor.current,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    val scale by animateFloatAsState(
        targetValue = if (selected && !reduceMotion) 1.06f else 1.0f,
        animationSpec = GamalExpressiveMotion.spatialSnappy(reduceMotion),
        label = "interactive_icon_scale"
    )
    Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    )
}
