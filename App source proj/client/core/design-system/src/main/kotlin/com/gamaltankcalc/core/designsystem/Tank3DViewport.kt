package com.gamaltankcalc.core.designsystem

import android.app.ActivityManager
import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.gamaltankcalc.core.common.NumberFormatters
import com.gamaltankcalc.core.geometry.Tank2DDiagramModel
import com.gamaltankcalc.core.geometry.TankScene3DModel
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

enum class CameraPreset3D(val yawDeg: Float, val pitchDeg: Float, val labelEn: String, val labelAr: String) {
    ISOMETRIC(38f, 24f, "Isometric", "منظور ثلاثي"),
    FRONT(0f, 0f, "Front", "أمامي"),
    SIDE(90f, 0f, "Side", "جانبي"),
    TOP(0f, 88f, "Top", "علوي")
}

/**
 * Interactive OpenGL ES 2.0 3D Studio & 2D CAD Blueprint Tank Visualization Cockpit.
 *
 * Strictly visual consumer of [TankScene3DModel] — never used as a calculation source.
 */
@Composable
fun Tank3DOrFallbackViewport(
    scene3D: TankScene3DModel,
    fallback2D: Tank2DDiagramModel,
    force2DFallback: Boolean,
    defaultAutoOrbit: Boolean = false,
    onInteractiveLevelFractionChanged: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val inPreview = LocalInspectionMode.current
    val reduceMotion = LocalReduceMotion.current
    val supportsGlEs2 = remember(context) {
        if (inPreview) false else runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            (am?.deviceConfigurationInfo?.reqGlEsVersion ?: 0) >= 0x20000
        }.getOrDefault(false)
    }

    var use2DFallback by remember(force2DFallback, supportsGlEs2) {
        mutableStateOf(force2DFallback || !supportsGlEs2)
    }
    var activePreset by remember { mutableStateOf(CameraPreset3D.ISOMETRIC) }
    var yawDeg by remember { mutableFloatStateOf(CameraPreset3D.ISOMETRIC.yawDeg) }
    var pitchDeg by remember { mutableFloatStateOf(CameraPreset3D.ISOMETRIC.pitchDeg) }
    var zoomFactor by remember { mutableFloatStateOf(1.0f) }
    var translucentShell by remember { mutableStateOf(true) }
    var showWireframe by remember { mutableStateOf(true) }
    var showAxesAndSensor by remember { mutableStateOf(true) }
    var autoOrbit by remember(defaultAutoOrbit) { mutableStateOf(defaultAutoOrbit) }
    val ambientEnabled = LocalEnableAmbientAnimations.current && !reduceMotion

    LaunchedEffect(autoOrbit, ambientEnabled, use2DFallback, reduceMotion) {
        if (autoOrbit && ambientEnabled && !use2DFallback && !reduceMotion) {
            var lastNs = withFrameNanos { it }
            while (true) {
                val nowNs = withFrameNanos { it }
                val dtSec = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.1f)
                lastNs = nowNs
                yawDeg = (yawDeg + dtSec * 20f) % 360f
            }
        }
    }

    val spanY = max(1e-4f, fallback2D.worldYMax - fallback2D.worldYMin)
    val currentFillFrac = ((fallback2D.liquidLevelWorldY - fallback2D.worldYMin) / spanY).coerceIn(0f, 1f)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 3D Studio vs 2D CAD Blueprint Segmented Switcher
        SegmentedOptionRow(
            options = listOf(false, true),
            selected = use2DFallback,
            labelProvider = { is2D ->
                if (is2D) tr("2D CAD Blueprint", "مخطط CAD ثنائي الأبعاد")
                else tr("3D OpenGL Studio", "استوديو OpenGL ثلاثي الأبعاد")
            },
            onSelect = { want2D -> use2DFallback = want2D || !supportsGlEs2 }
        )

        if (!use2DFallback && supportsGlEs2) {
            // Camera Angle Presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CameraPreset3D.entries.forEach { preset ->
                    FilterChip(
                        selected = activePreset == preset,
                        onClick = {
                            activePreset = preset
                            yawDeg = preset.yawDeg
                            pitchDeg = preset.pitchDeg
                            zoomFactor = 1.0f
                        },
                        label = { Text(tr(preset.labelEn, preset.labelAr), style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                    )
                }
            }

            // Layer Visibility & Auto-Orbit Turntable Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = translucentShell,
                    onClick = { translucentShell = !translucentShell },
                    label = { Text(tr("X-Ray", "شفافية")) },
                    modifier = Modifier.weight(0.9f).defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                )
                FilterChip(
                    selected = showWireframe,
                    onClick = { showWireframe = !showWireframe },
                    label = { Text(tr("Ribs", "حلقات")) },
                    modifier = Modifier.weight(0.85f).defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                )
                FilterChip(
                    selected = showAxesAndSensor,
                    onClick = { showAxesAndSensor = !showAxesAndSensor },
                    label = { Text(tr("XYZ", "محاور")) },
                    modifier = Modifier.weight(0.8f).defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                )
                FilterChip(
                    selected = autoOrbit,
                    onClick = { autoOrbit = !autoOrbit },
                    leadingIcon = { Icon(GamalIcons.Orbit360, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text(tr("Orbit", "دوران")) },
                    modifier = Modifier.weight(1.05f).defaultMinSize(minHeight = GamalStudioMetrics.MinTouchTarget)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(332.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.38f), RoundedCornerShape(18.dp))
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            if (abs(pan.x) > 0.5f || abs(pan.y) > 0.5f) autoOrbit = false
                            yawDeg = (yawDeg + pan.x * 0.35f) % 360f
                            pitchDeg = (pitchDeg + pan.y * 0.25f).coerceIn(-85f, 85f)
                            zoomFactor = (zoomFactor * zoom).coerceIn(0.45f, 3.2f)
                        }
                    }
            ) {
                val renderer = remember { TankGlEs2Renderer() }
                SideEffect {
                    renderer.updateScene(
                        scene = scene3D,
                        yawDeg = yawDeg,
                        pitchDeg = pitchDeg,
                        zoom = zoomFactor,
                        translucent = translucentShell,
                        wireframe = showWireframe,
                        axes = showAxesAndSensor
                    )
                }
                AndroidView(
                    factory = { ctx ->
                        GLSurfaceView(ctx).apply {
                            setEGLContextClientVersion(2)
                            setEGLConfigChooser(8, 8, 8, 8, 16, 0)
                            setRenderer(renderer)
                            renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
                        }
                    },
                    update = { view ->
                        view.renderMode = if (autoOrbit) GLSurfaceView.RENDERMODE_CONTINUOUSLY else GLSurfaceView.RENDERMODE_WHEN_DIRTY
                        view.requestRender()
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Top-Start Glass Camera Telemetry HUD
                Surface(
                    color = Color(0xFF091322).copy(alpha = 0.85f),
                    contentColor = Color(0xFF93C5FD),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, Color(0xFF1E3A5F)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    LtrNumericText(
                        text = "GLES20 • Az ${yawDeg.toInt()}° • El ${pitchDeg.toInt()}° • ${NumberFormatters.formatInvariant(zoomFactor.toDouble(), 2)}x",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = Color(0xFF93C5FD),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }

                // Top-End Live Fill Readout Pill
                Surface(
                    color = Color(0xFF091322).copy(alpha = 0.85f),
                    contentColor = Color(0xFF67E8F9),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.65f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    LtrNumericText(
                        text = "${NumberFormatters.formatInvariant((currentFillFrac * 100f).toDouble(), 1)}% FILL",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = Color(0xFF67E8F9),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }

                // Bottom-End Tactile Quick-Zoom Cluster
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Surface(
                        onClick = { zoomFactor = (zoomFactor / 1.2f).coerceIn(0.45f, 3.2f) },
                        color = Color(0xFF0F1E33).copy(alpha = 0.88f),
                        contentColor = Color.White,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFF334155)),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(GamalIcons.MinusFine, contentDescription = tr("Zoom Out", "تصغير"), modifier = Modifier.size(15.dp))
                        }
                    }
                    Surface(
                        onClick = {
                            yawDeg = activePreset.yawDeg
                            pitchDeg = activePreset.pitchDeg
                            zoomFactor = 1.0f
                        },
                        color = Color(0xFF0F1E33).copy(alpha = 0.88f),
                        contentColor = Color(0xFF7DD3FC),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFF334155)),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 9.dp)) {
                            Text("1.0x", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(
                        onClick = { zoomFactor = (zoomFactor * 1.2f).coerceIn(0.45f, 3.2f) },
                        color = Color(0xFF0F1E33).copy(alpha = 0.88f),
                        contentColor = Color.White,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFF334155)),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(GamalIcons.PlusFine, contentDescription = tr("Zoom In", "تكبير"), modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        } else {
            Engineering2DDiagramCanvas(
                diagram = fallback2D,
                onInteractiveLevelFractionChanged = onInteractiveLevelFractionChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(296.dp)
            )
        }

        // Interactive Live Liquid Scrubber Studio Bar (synchronizes 3D & 2D liquid level in real time!)
        if (onInteractiveLevelFractionChanged != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                GamalIcons.FluidDrop,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = tr("Interactive Studio Liquid Level", "شريط تحريك منسوب السائل التفاعلي"),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LtrNumericText(
                            text = "${NumberFormatters.formatInvariant((currentFillFrac * 100f).toDouble(), 1)}%",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = currentFillFrac,
                        onValueChange = { onInteractiveLevelFractionChanged(it.coerceIn(0f, 1f)) },
                        valueRange = 0f..1f
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0f, 0.25f, 0.50f, 0.75f, 1.0f).forEach { p ->
                            val isClose = abs(currentFillFrac - p) < 0.015f
                            Surface(
                                onClick = { onInteractiveLevelFractionChanged(p) },
                                color = if (isClose) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = if (isClose) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    LtrNumericText(
                                        text = "${(p * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isClose) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    GamalIcons.ShieldLock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = tr(
                        "Canonical Scale Studio: 3D/2D viewports render true physical proportions; volumes are computed strictly by the Gauss–Kronrod numerical engine.",
                        "استوديو بمقياس هندسي مطابق: تُعرض المجسمات بأبعاد حقيقية، بينما تُحسب السعات حصرياً عبر المحرك العددي Gauss–Kronrod."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Honest 3D-to-2D fallback explanation when GL ES 2.0 is unavailable or 2D preferred
        ModelFallbackPanel(
            supportsGlEs2 = supportsGlEs2,
            prefer2DPreferenceEnabled = force2DFallback,
            onSwitchTo3DClick = { if (supportsGlEs2) use2DFallback = false }
        )

        // Non-visual textual / tabular alternative for screen readers and low-vision users
        AccessibleChartSummary(
            summaryTitle = tr("3D Tank Studio Summary", "ملخص استوديو الخزان ثلاثي الأبعاد"),
            spokenSummary = tr(
                "Interactive OpenGL ES 2.0 tank visualization showing current fill level of ${NumberFormatters.formatInvariant((currentFillFrac * 100f).toDouble(), 1)} percent. Camera at yaw ${yawDeg.toInt()} degrees, pitch ${pitchDeg.toInt()} degrees, zoom ${NumberFormatters.formatInvariant(zoomFactor.toDouble(), 2)}x. ${if (use2DFallback) "Currently rendering 2D CAD Blueprint fallback." else "Currently rendering 3D studio view."}",
                "تصور تفاعلي للخزان باستخدام OpenGL ES 2.0 يظهر مستوى الملء الحالي بنسبة ${NumberFormatters.formatInvariant((currentFillFrac * 100f).toDouble(), 1)} بالمئة. الكاميرا عند اتجاه ${yawDeg.toInt()} درجة، انحدار ${pitchDeg.toInt()} درجة، تكبير ${NumberFormatters.formatInvariant(zoomFactor.toDouble(), 2)}x. ${if (use2DFallback) "يتم حالياً عرض مخطط CAD ثنائي الأبعاد الاحتياطي." else "يتم حالياً عرض استوديو ثلاثي الأبعاد."}"
            ),
            keyValues = listOf(
                tr("Fill Level", "مستوى الملء") to "${NumberFormatters.formatInvariant((currentFillFrac * 100f).toDouble(), 1)}%",
                tr("Camera Yaw", "اتجاه الكاميرا") to "${yawDeg.toInt()}°",
                tr("Camera Pitch", "انحدار الكاميرا") to "${pitchDeg.toInt()}°",
                tr("Zoom", "تكبير") to NumberFormatters.formatInvariant(zoomFactor.toDouble(), 2) + "x",
                tr("Render Mode", "وضع العرض") to if (use2DFallback) tr("2D CAD Blueprint", "مخطط CAD ثنائي الأبعاد") else tr("3D OpenGL Studio", "استوديو OpenGL ثلاثي الأبعاد")
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private class TankGlEs2Renderer : GLSurfaceView.Renderer {

    @Volatile private var currentScene: TankScene3DModel? = null
    @Volatile private var yawDeg: Float = 38f
    @Volatile private var pitchDeg: Float = 24f
    @Volatile private var zoom: Float = 1f
    @Volatile private var translucent: Boolean = true
    @Volatile private var showWireframe: Boolean = true
    @Volatile private var showAxes: Boolean = true

    private var programId = 0
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    fun updateScene(
        scene: TankScene3DModel,
        yawDeg: Float,
        pitchDeg: Float,
        zoom: Float,
        translucent: Boolean,
        wireframe: Boolean,
        axes: Boolean
    ) {
        this.currentScene = scene
        this.yawDeg = yawDeg
        this.pitchDeg = pitchDeg
        this.zoom = zoom
        this.translucent = translucent
        this.showWireframe = wireframe
        this.showAxes = axes
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.03f, 0.06f, 0.11f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        val vs = compileShader(
            GLES20.GL_VERTEX_SHADER,
            """
            uniform mat4 uMVP;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            varying vec3 vNormal;
            varying float vWorldY;
            void main() {
                vNormal = aNormal;
                vWorldY = aPos.y;
                gl_Position = uMVP * vec4(aPos, 1.0);
            }
            """.trimIndent()
        )
        val fs = compileShader(
            GLES20.GL_FRAGMENT_SHADER,
            """
            precision mediump float;
            uniform vec4 uBaseColor;
            uniform vec4 uWetColor;
            uniform float uLiquidY;
            uniform float uSpanY;
            uniform float uUseLighting;
            varying vec3 vNormal;
            varying float vWorldY;
            void main() {
                vec4 col = (vWorldY <= uLiquidY) ? uWetColor : uBaseColor;
                if (uUseLighting > 0.5) {
                    vec3 n = normalize(vNormal);
                    vec3 lightDir = normalize(vec3(0.45, 0.80, 0.55));
                    vec3 viewDir = normalize(vec3(0.25, 0.45, 0.85));
                    vec3 halfDir = normalize(lightDir + viewDir);
                    float diff = abs(dot(n, lightDir)) * 0.62 + 0.36;
                    float spec = pow(max(abs(dot(n, halfDir)), 0.0), 26.0) * 0.28;
                    float meniscusDist = abs(vWorldY - uLiquidY);
                    float meniscusGlow = smoothstep(uSpanY * 0.022, 0.0, meniscusDist) * 0.42;
                    vec3 lit = col.rgb * diff + vec3(spec) + vec3(0.40, 0.92, 1.0) * meniscusGlow;
                    gl_FragColor = vec4(lit, col.a);
                } else {
                    gl_FragColor = col;
                }
            }
            """.trimIndent()
        )
        programId = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vs)
            GLES20.glAttachShader(it, fs)
            GLES20.glLinkProgram(it)
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, max(1, height))
        val aspect = width.toFloat() / max(1, height).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 42f, aspect, 0.05f, 500f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val scene = currentScene ?: return
        if (programId == 0) return

        val radius = max(0.5f, scene.boundingRadius.toFloat())
        val dist = (radius * 2.85f) / zoom.coerceIn(0.4f, 3.5f)
        val centerY = ((scene.worldYMin + scene.worldYMax) * 0.5).toFloat()
        val spanY = max(0.05f, (scene.worldYMax - scene.worldYMin).toFloat())
        val yawRad = Math.toRadians(yawDeg.toDouble())
        val pitchRad = Math.toRadians(pitchDeg.toDouble())

        val eyeX = (dist * cos(pitchRad) * sin(yawRad)).toFloat()
        val eyeY = centerY + (dist * sin(pitchRad)).toFloat()
        val eyeZ = (dist * cos(pitchRad) * cos(yawRad)).toFloat()

        Matrix.setLookAtM(viewMatrix, 0, eyeX, eyeY, eyeZ, 0f, centerY, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUseProgram(programId)
        val uMvp = GLES20.glGetUniformLocation(programId, "uMVP")
        val uBase = GLES20.glGetUniformLocation(programId, "uBaseColor")
        val uWet = GLES20.glGetUniformLocation(programId, "uWetColor")
        val uLiqY = GLES20.glGetUniformLocation(programId, "uLiquidY")
        val uSpanY = GLES20.glGetUniformLocation(programId, "uSpanY")
        val uLight = GLES20.glGetUniformLocation(programId, "uUseLighting")
        val aPos = GLES20.glGetAttribLocation(programId, "aPos")
        val aNorm = GLES20.glGetAttribLocation(programId, "aNormal")

        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform1f(uLiqY, scene.liquidPlaneYWorld.toFloat())
        GLES20.glUniform1f(uSpanY, spanY)

        // 0. Studio Floor Grid at worldYMin when showAxes is enabled
        if (showAxes) {
            val floorY = scene.worldYMin.toFloat()
            val gExtent = radius * 1.35f
            val steps = 8
            val gridVerts = FloatArray((steps + 1) * 2 * 6)
            val dummyN = FloatArray(gridVerts.size)
            var gi = 0
            for (k in 0..steps) {
                val t = -gExtent + (2f * gExtent * k / steps)
                // Z-parallel line
                gridVerts[gi++] = t; gridVerts[gi++] = floorY; gridVerts[gi++] = -gExtent
                gridVerts[gi++] = t; gridVerts[gi++] = floorY; gridVerts[gi++] = gExtent
                // X-parallel line
                gridVerts[gi++] = -gExtent; gridVerts[gi++] = floorY; gridVerts[gi++] = t
                gridVerts[gi++] = gExtent; gridVerts[gi++] = floorY; gridVerts[gi++] = t
            }
            GLES20.glLineWidth(1.0f)
            GLES20.glUniform4f(uBase, 0.14f, 0.30f, 0.48f, 0.42f)
            GLES20.glUniform4f(uWet, 0.14f, 0.30f, 0.48f, 0.42f)
            GLES20.glUniform1f(uLight, 0f)
            drawVertexArrays(GLES20.GL_LINES, gridVerts, dummyN, aPos, aNorm)
        }

        // 1. Horizontal Liquid Surface Quad at liquidPlaneYWorld
        if (scene.liquidPlaneYWorld > scene.worldYMin + 1e-4 && scene.liquidPlaneYWorld < scene.worldYMax - 1e-4) {
            val r = radius * 0.85f
            val ly = scene.liquidPlaneYWorld.toFloat()
            val quadVerts = floatArrayOf(
                -r, ly, -r,  r, ly, -r,  r, ly, r,
                -r, ly, -r,  r, ly, r,  -r, ly, r
            )
            val quadNorms = FloatArray(18) { if (it % 3 == 1) 1f else 0f }
            GLES20.glUniform4f(uBase, 0.12f, 0.74f, 0.92f, 0.56f)
            GLES20.glUniform4f(uWet, 0.12f, 0.74f, 0.92f, 0.56f)
            GLES20.glUniform1f(uLight, 0f)
            drawVertexArrays(GLES20.GL_TRIANGLES, quadVerts, quadNorms, aPos, aNorm)
        }

        // 2. Metallic Blinn-Phong Tank Shell + Meniscus Glow
        if (scene.shellTriangles.isNotEmpty()) {
            val triCount = scene.shellTriangles.size
            val posArr = FloatArray(triCount * 9)
            val normArr = FloatArray(triCount * 9)
            var p = 0
            for (t in scene.shellTriangles) {
                posArr[p] = t.p0.x.toFloat(); posArr[p + 1] = t.p0.y.toFloat(); posArr[p + 2] = t.p0.z.toFloat()
                posArr[p + 3] = t.p1.x.toFloat(); posArr[p + 4] = t.p1.y.toFloat(); posArr[p + 5] = t.p1.z.toFloat()
                posArr[p + 6] = t.p2.x.toFloat(); posArr[p + 7] = t.p2.y.toFloat(); posArr[p + 8] = t.p2.z.toFloat()
                for (k in 0..2) {
                    normArr[p + k * 3] = t.normal.x.toFloat()
                    normArr[p + k * 3 + 1] = t.normal.y.toFloat()
                    normArr[p + k * 3 + 2] = t.normal.z.toFloat()
                }
                p += 9
            }
            val alpha = if (translucent) 0.56f else 1.0f
            GLES20.glDepthMask(!translucent)
            GLES20.glUniform4f(uBase, 0.58f, 0.72f, 0.86f, alpha)
            GLES20.glUniform4f(uWet, 0.08f, 0.68f, 0.88f, if (translucent) 0.85f else 1.0f)
            GLES20.glUniform1f(uLight, 1f)
            drawVertexArrays(GLES20.GL_TRIANGLES, posArr, normArr, aPos, aNorm)
            GLES20.glDepthMask(true)
        }

        // 3. Structural Wireframe Ribs
        if (showWireframe && scene.wireframeRings.isNotEmpty()) {
            val lineArr = FloatArray(scene.wireframeRings.size * 6)
            val dummyNorm = FloatArray(lineArr.size)
            var idx = 0
            for (seg in scene.wireframeRings) {
                lineArr[idx++] = seg.start.x.toFloat(); lineArr[idx++] = seg.start.y.toFloat(); lineArr[idx++] = seg.start.z.toFloat()
                lineArr[idx++] = seg.end.x.toFloat(); lineArr[idx++] = seg.end.y.toFloat(); lineArr[idx++] = seg.end.z.toFloat()
            }
            GLES20.glLineWidth(1.5f)
            GLES20.glUniform4f(uBase, 0.82f, 0.90f, 0.98f, 0.42f)
            GLES20.glUniform4f(uWet, 0.55f, 0.94f, 1.0f, 0.72f)
            GLES20.glUniform1f(uLight, 0f)
            drawVertexArrays(GLES20.GL_LINES, lineArr, dummyNorm, aPos, aNorm)
        }

        // 4. Coordinate Axes & Sensor Ray
        if (showAxes) {
            val segs = buildList {
                addAll(scene.localAxesSegments)
                scene.sensorSegment?.let { add(it) }
            }
            if (segs.isNotEmpty()) {
                val arr = FloatArray(segs.size * 6)
                val dummyNorm = FloatArray(arr.size)
                var idx = 0
                for (s in segs) {
                    arr[idx++] = s.start.x.toFloat(); arr[idx++] = s.start.y.toFloat(); arr[idx++] = s.start.z.toFloat()
                    arr[idx++] = s.end.x.toFloat(); arr[idx++] = s.end.y.toFloat(); arr[idx++] = s.end.z.toFloat()
                }
                GLES20.glLineWidth(3.0f)
                GLES20.glUniform4f(uBase, 0.98f, 0.72f, 0.12f, 0.96f)
                GLES20.glUniform4f(uWet, 0.98f, 0.72f, 0.12f, 0.96f)
                GLES20.glUniform1f(uLight, 0f)
                drawVertexArrays(GLES20.GL_LINES, arr, dummyNorm, aPos, aNorm)
            }
        }
    }

    private fun drawVertexArrays(mode: Int, positions: FloatArray, normals: FloatArray, aPos: Int, aNorm: Int) {
        val posBuf = toFloatBuffer(positions)
        val normBuf = toFloatBuffer(normals)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 0, posBuf)
        if (aNorm >= 0) {
            GLES20.glEnableVertexAttribArray(aNorm)
            GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, 0, normBuf)
        }
        GLES20.glDrawArrays(mode, 0, positions.size / 3)
        GLES20.glDisableVertexAttribArray(aPos)
        if (aNorm >= 0) GLES20.glDisableVertexAttribArray(aNorm)
    }

    private fun toFloatBuffer(arr: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(arr.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply { put(arr); position(0) }

    private fun compileShader(type: Int, src: String): Int =
        GLES20.glCreateShader(type).also {
            GLES20.glShaderSource(it, src)
            GLES20.glCompileShader(it)
        }
}
