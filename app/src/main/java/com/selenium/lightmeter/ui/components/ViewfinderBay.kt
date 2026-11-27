package com.selenium.lightmeter.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.TotalCaptureResult
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.selenium.lightmeter.domain.FramelineOption
import com.selenium.lightmeter.domain.MeteringMode
import com.selenium.lightmeter.domain.ViewfinderMeteringPattern
import com.selenium.lightmeter.sensors.ReflectedCameraMeter
import com.selenium.lightmeter.ui.VintagePalette
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class FramelineRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height
}

object FramelineMath {
    fun computeFramelineRect(
        viewportWidth: Float,
        viewportHeight: Float,
        cameraFocal35mmEq: Float,
        targetFocalMm: Int
    ): FramelineRect {
        val ratio = (cameraFocal35mmEq / targetFocalMm.toFloat()).coerceIn(0.10f, 0.92f)
        val frameW = (viewportWidth * ratio).coerceAtMost(viewportWidth * 0.90f)
        val frameH = (frameW * 2f / 3f).coerceAtMost(viewportHeight * 0.78f)
        val adjW = frameH * 1.5f
        val left = (viewportWidth - adjW) / 2f
        val top = (viewportHeight - frameH) / 2f
        return FramelineRect(left = left, top = top, width = adjW, height = frameH)
    }
}

/**
 * Upper bay housing either the live Reflected camera optical viewfinder (with brightlines & spot metering)
 * or the Incident translucent Lumisphere lux readout panel.
 */
@Composable
fun ViewfinderBay(
    meteringMode: MeteringMode,
    meteringPattern: ViewfinderMeteringPattern,
    frameline: FramelineOption,
    cameraFocal35mmEq: Float,
    spotNormX: Float,
    spotNormY: Float,
    activeEv100: Double,
    incidentLux: Float?,
    isIncidentAvailable: Boolean,
    isHeld: Boolean,
    palette: VintagePalette,
    onReflectedEv: (Double) -> Unit,
    onCameraFocalDetected: (Float) -> Unit,
    onSpotTap: (Float, Float) -> Unit,
    onResetSpotCenter: () -> Unit,
    onToggleMeteringMode: (MeteringMode) -> Unit,
    onTogglePattern: (ViewfinderMeteringPattern) -> Unit,
    onCycleFrameline: () -> Unit,
    onRegisterSnapshotProvider: ((() -> Bitmap?)?) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0E0D0C))
            .border(2.dp, palette.dialRimDark, RoundedCornerShape(12.dp))
    ) {
        when (meteringMode) {
            MeteringMode.REFLECTED -> {
                ReflectedViewfinderContent(
                    meteringPattern = meteringPattern,
                    frameline = frameline,
                    cameraFocal35mmEq = cameraFocal35mmEq,
                    spotNormX = spotNormX,
                    spotNormY = spotNormY,
                    palette = palette,
                    onReflectedEv = onReflectedEv,
                    onCameraFocalDetected = onCameraFocalDetected,
                    onSpotTap = onSpotTap,
                    onResetSpotCenter = onResetSpotCenter,
                    onRegisterSnapshotProvider = onRegisterSnapshotProvider
                )
            }

            MeteringMode.INCIDENT -> {
                DisposableEffect(Unit) {
                    onRegisterSnapshotProvider(null)
                    onDispose { }
                }
                IncidentLumispherePanel(
                    ev100 = activeEv100,
                    lux = incidentLux,
                    isAvailable = isIncidentAvailable,
                    isHeld = isHeld,
                    palette = palette,
                    onSwitchToReflected = { onToggleMeteringMode(MeteringMode.REFLECTED) }
                )
            }
        }

        // Top HUD overlay strip inside the viewfinder bezel
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                    )
                )
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Live EV100 & Hold pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xB3121110))
                    .border(
                        1.dp,
                        if (isHeld) palette.accentOrange else palette.borderSubtle,
                        RoundedCornerShape(5.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (isHeld) palette.accentOrange else palette.accentGreen)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "EV ${"%.1f".format(activeEv100)}",
                    color = Color(0xFFF5F0E4),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            // Reflected / Incident vintage rocker switch
            VintageRockerSwitch(
                leftLabel = "REF",
                rightLabel = "INC",
                isRightSelected = meteringMode == MeteringMode.INCIDENT,
                onToggle = { isInc ->
                    onToggleMeteringMode(if (isInc) MeteringMode.INCIDENT else MeteringMode.REFLECTED)
                },
                palette = palette
            )
        }

        // Bottom HUD overlay controls (Reflected mode only: Center/Spot + Brightlines)
        if (meteringMode == MeteringMode.REFLECTED) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.68f))
                        )
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Metering pattern pill (CENTER / SPOT)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xB3161513))
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(5.dp))
                        .clickable {
                            val next = if (meteringPattern == ViewfinderMeteringPattern.CENTER_WEIGHTED) {
                                ViewfinderMeteringPattern.SPOT
                            } else {
                                ViewfinderMeteringPattern.CENTER_WEIGHTED
                            }
                            onTogglePattern(next)
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CenterFocusStrong,
                        contentDescription = "Metering Pattern",
                        tint = if (meteringPattern == ViewfinderMeteringPattern.SPOT) palette.accentOrange else Color(0xFFDDD8CC),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = meteringPattern.label,
                        color = if (meteringPattern == ViewfinderMeteringPattern.SPOT) palette.accentOrange else Color(0xFFEAE4D8),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                // Brightline frameline cycler (OFF / 35 / 45 / 50 / 135mm)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xB3161513))
                        .border(
                            1.dp,
                            if (frameline != FramelineOption.OFF) palette.accentBrass.copy(alpha = 0.7f) else palette.borderSubtle,
                            RoundedCornerShape(5.dp)
                        )
                        .clickable(onClick = onCycleFrameline)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "FRAME ${frameline.label}",
                        color = if (frameline != FramelineOption.OFF) palette.accentAmberLed else palette.secondaryText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalCamera2Interop::class)
@Composable
private fun ReflectedViewfinderContent(
    meteringPattern: ViewfinderMeteringPattern,
    frameline: FramelineOption,
    cameraFocal35mmEq: Float,
    spotNormX: Float,
    spotNormY: Float,
    palette: VintagePalette,
    onReflectedEv: (Double) -> Unit,
    onCameraFocalDetected: (Float) -> Unit,
    onSpotTap: (Float, Float) -> Unit,
    onResetSpotCenter: () -> Unit,
    onRegisterSnapshotProvider: ((() -> Bitmap?)?) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    if (!hasCameraPermission) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.CameraAlt,
                contentDescription = null,
                tint = palette.accentBrass,
                modifier = Modifier.size(30.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "REFLECTED METER REQUIRES CAMERA ACCESS",
                color = palette.primaryText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentOrange),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = "ENABLE VIEWFINDER",
                    color = Color(0xFF141210),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        return
    }

    val currentPattern by rememberUpdatedState(meteringPattern)
    val currentSpotX by rememberUpdatedState(spotNormX)
    val currentSpotY by rememberUpdatedState(spotNormY)
    val currentOnEv by rememberUpdatedState(onReflectedEv)
    val currentOnFocal by rememberUpdatedState(onCameraFocalDetected)

    val latestFrameEv = remember { AtomicReference<Double?>(null) }
    val latestRoiDeltaEv = remember { AtomicReference(0.0) }
    val boundCameraRef = remember { AtomicReference<Camera?>(null) }
    val cameraProviderRef = remember { AtomicReference<ProcessCameraProvider?>(null) }
    val previewViewRef = remember { AtomicReference<PreviewView?>(null) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onRegisterSnapshotProvider { previewViewRef.get()?.bitmap }
        onDispose {
            onRegisterSnapshotProvider(null)
            runCatching { cameraProviderRef.get()?.unbindAll() }
            cameraProviderRef.set(null)
            boundCameraRef.set(null)
            analysisExecutor.shutdown()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
                previewViewRef.set(previewView)

                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    val cameraProvider = runCatching { cameraProviderFuture.get() }.getOrNull()
                        ?: return@addListener
                    cameraProviderRef.set(cameraProvider)

                    val previewBuilder = Preview.Builder()
                    Camera2Interop.Extender(previewBuilder).setSessionCaptureCallback(
                        object : CameraCaptureSession.CaptureCallback() {
                            override fun onCaptureCompleted(
                                session: CameraCaptureSession,
                                request: CaptureRequest,
                                result: TotalCaptureResult
                            ) {
                                val meta = ReflectedCameraMeter.extractMetadata(result) ?: return
                                latestFrameEv.set(meta.frameEv100)
                                val combinedEv = meta.frameEv100 + latestRoiDeltaEv.get()
                                currentOnEv(combinedEv)
                            }
                        }
                    )
                    val preview = previewBuilder.build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    val resolutionSelector = ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                Size(320, 240),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                            )
                        )
                        .build()

                    val imageAnalysis = ImageAnalysis.Builder()
                        .setResolutionSelector(resolutionSelector)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    imageAnalysis.setAnalyzer(analysisExecutor) { proxy ->
                        try {
                            val delta = ReflectedCameraMeter.analyzeYPlaneDeltaEv(
                                image = proxy,
                                pattern = currentPattern,
                                spotNormX = currentSpotX,
                                spotNormY = currentSpotY
                            )
                            latestRoiDeltaEv.set(delta)
                            latestFrameEv.get()?.let { baseEv ->
                                currentOnEv(baseEv + delta)
                            }
                        } finally {
                            proxy.close()
                        }
                    }

                    runCatching {
                        cameraProvider.unbindAll()
                        val camera = cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            imageAnalysis
                        )
                        boundCameraRef.set(camera)

                        // Compute 35mm-equivalent focal length for accurate brightline framing
                        val cam2Info = Camera2CameraInfo.from(camera.cameraInfo)
                        val physical = cam2Info.getCameraCharacteristic(
                            CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE
                        )
                        val focals = cam2Info.getCameraCharacteristic(
                            CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS
                        )
                        if (physical != null && focals != null && focals.isNotEmpty()) {
                            val eq = com.selenium.lightmeter.domain.ExposureMath.equivalent35mmFocalLength(
                                physicalFocalLengthMm = focals[0],
                                sensorWidthMm = physical.width,
                                sensorHeightMm = physical.height
                            )
                            currentOnFocal(eq)
                        }
                    }
                }, ContextCompat.getMainExecutor(ctx))

                previewView
            }
        )

        // Interactive overlay: Brightline Framelines + Spot / Center-Weighted Reticle
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            onResetSpotCenter()
                            val pv = previewViewRef.get()
                            val cam = boundCameraRef.get()
                            if (pv != null && cam != null) {
                                val point = pv.meteringPointFactory.createPoint(
                                    pv.width * 0.5f,
                                    pv.height * 0.5f
                                )
                                val action = FocusMeteringAction.Builder(
                                    point,
                                    FocusMeteringAction.FLAG_AE
                                ).setAutoCancelDuration(3, TimeUnit.SECONDS).build()
                                cam.cameraControl.startFocusAndMetering(action)
                            }
                        },
                        onTap = { tapOffset ->
                            val nx = (tapOffset.x / size.width.coerceAtLeast(1)).coerceIn(0.08f, 0.92f)
                            val ny = (tapOffset.y / size.height.coerceAtLeast(1)).coerceIn(0.08f, 0.92f)
                            onSpotTap(nx, ny)
                            val pv = previewViewRef.get()
                            val cam = boundCameraRef.get()
                            if (pv != null && cam != null) {
                                val point = pv.meteringPointFactory.createPoint(tapOffset.x, tapOffset.y)
                                val action = FocusMeteringAction.Builder(
                                    point,
                                    FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AF
                                ).setAutoCancelDuration(4, TimeUnit.SECONDS).build()
                                cam.cameraControl.startFocusAndMetering(action)
                            }
                        }
                    )
                }
        ) {
            val w = size.width
            val h = size.height

            // 1. Classic Leica/Rangefinder Brightline Framelines (3:2 aspect)
            val targetMm = frameline.focalLengthMm
            if (targetMm != null) {
                val rect = FramelineMath.computeFramelineRect(
                    viewportWidth = w,
                    viewportHeight = h,
                    cameraFocal35mmEq = cameraFocal35mmEq,
                    targetFocalMm = targetMm
                )
                val left = rect.left
                val top = rect.top
                val right = rect.right
                val bottom = rect.bottom
                val adjW = rect.width
                val frameH = rect.height
                val cornerLen = (minOf(adjW, frameH) * 0.20f)
                    .coerceAtLeast(6.dp.toPx())
                    .coerceAtMost(minOf(adjW, frameH) * 0.36f)

                // Subtle periphery dim outside frameline
                val dimColor = Color.Black.copy(alpha = 0.28f)
                drawRect(dimColor, Offset(0f, 0f), androidx.compose.ui.geometry.Size(w, top))
                drawRect(dimColor, Offset(0f, bottom), androidx.compose.ui.geometry.Size(w, h - bottom))
                drawRect(dimColor, Offset(0f, top), androidx.compose.ui.geometry.Size(left, frameH))
                drawRect(dimColor, Offset(right, top), androidx.compose.ui.geometry.Size(w - right, frameH))

                // Brightline luminous corner brackets
                val bright = Color(0xFFF9F3DE).copy(alpha = 0.88f)
                val stroke = 2.4f
                // Top-left
                drawLine(bright, Offset(left, top), Offset(left + cornerLen, top), stroke, StrokeCap.Round)
                drawLine(bright, Offset(left, top), Offset(left, top + cornerLen), stroke, StrokeCap.Round)
                // Top-right
                drawLine(bright, Offset(right, top), Offset(right - cornerLen, top), stroke, StrokeCap.Round)
                drawLine(bright, Offset(right, top), Offset(right, top + cornerLen), stroke, StrokeCap.Round)
                // Bottom-left
                drawLine(bright, Offset(left, bottom), Offset(left + cornerLen, bottom), stroke, StrokeCap.Round)
                drawLine(bright, Offset(left, bottom), Offset(left, bottom - cornerLen), stroke, StrokeCap.Round)
                // Bottom-right
                drawLine(bright, Offset(right, bottom), Offset(right - cornerLen, bottom), stroke, StrokeCap.Round)
                drawLine(bright, Offset(right, bottom), Offset(right, bottom - cornerLen), stroke, StrokeCap.Round)
            }

            // 2. Metering Reticle (Center-Weighted 12mm-style ring vs. Spot precision circle)
            when (meteringPattern) {
                ViewfinderMeteringPattern.CENTER_WEIGHTED -> {
                    val center = Offset(w / 2f, h / 2f)
                    val outerR = minOf(w, h) * 0.22f
                    val innerR = minOf(w, h) * 0.045f
                    drawCircle(
                        color = Color.White.copy(alpha = 0.55f),
                        radius = outerR,
                        center = center,
                        style = Stroke(width = 1.6f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.78f),
                        radius = innerR,
                        center = center,
                        style = Stroke(width = 1.4f)
                    )
                    // Micro split-prism horizontal bar
                    drawLine(
                        color = Color.White.copy(alpha = 0.65f),
                        start = Offset(center.x - innerR, center.y),
                        end = Offset(center.x + innerR, center.y),
                        strokeWidth = 1.2f
                    )
                }

                ViewfinderMeteringPattern.SPOT -> {
                    val spotCenter = Offset(w * spotNormX, h * spotNormY)
                    val spotR = minOf(w, h) * 0.075f
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.5f),
                        radius = spotR + 1.5f,
                        center = spotCenter,
                        style = Stroke(width = 2.6f)
                    )
                    drawCircle(
                        color = palette.accentOrange,
                        radius = spotR,
                        center = spotCenter,
                        style = Stroke(width = 2.2f)
                    )
                    drawCircle(
                        color = palette.accentOrange,
                        radius = 3f,
                        center = spotCenter
                    )
                }
            }
        }
    }
}

@Composable
private fun IncidentLumispherePanel(
    ev100: Double,
    lux: Float?,
    isAvailable: Boolean,
    isHeld: Boolean,
    palette: VintagePalette,
    onSwitchToReflected: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF282622), Color(0xFF12110F))
                )
            )
            .padding(top = 34.dp, bottom = 12.dp, start = 16.dp, end = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        if (!isAvailable) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "NO AMBIENT LIGHT SENSOR DETECTED",
                    color = palette.accentRedLed,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onSwitchToReflected,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentOrange),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "SWITCH TO REFLECTED",
                        color = Color(0xFF141210),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            return
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            // Translucent Sekonic-style white Lumisphere dome
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(96.dp)) {
                Canvas(modifier = Modifier.size(96.dp)) {
                    val r = size.minDimension / 2f
                    val c = Offset(r, r)

                    // Outer dark collar
                    drawCircle(color = Color(0xFF3A3732), radius = r * 0.96f, center = c)
                    // Translucent ivory dome
                    val glowAlpha = ((ev100 + 2.0) / 18.0).coerceIn(0.15, 1.0).toFloat()
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFFFDF7),
                                Color(0xFFDDD4C2).copy(alpha = 0.7f + glowAlpha * 0.3f),
                                Color(0xFF8C8577)
                            ),
                            center = Offset(c.x - r * 0.22f, c.y - r * 0.24f),
                            radius = r * 1.05f
                        ),
                        radius = r * 0.78f,
                        center = c
                    )
                    // Logarithmic arc around dome
                    val sweepFrac = ((ev100 + 2.0) / 19.0).coerceIn(0.0, 1.0).toFloat()
                    for (i in 0..16) {
                        val frac = i / 16f
                        val ang = (135f + frac * 270f) * PI / 180.0
                        val ca = cos(ang).toFloat()
                        val sa = sin(ang).toFloat()
                        drawLine(
                            color = if (frac <= sweepFrac) palette.accentOrange else Color(0xFF4F4A42),
                            start = Offset(c.x + ca * r * 0.84f, c.y + sa * r * 0.84f),
                            end = Offset(c.x + ca * r * 0.94f, c.y + sa * r * 0.94f),
                            strokeWidth = 2.4f,
                            cap = StrokeCap.Round
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.WbSunny,
                    contentDescription = null,
                    tint = Color(0xFF474239).copy(alpha = 0.55f),
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = "INCIDENT LUMISPHERE (C=250)",
                    color = palette.accentBrass,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
                val luxDisplay = when {
                    lux == null -> "--- lx"
                    lux >= 1000f -> "${"%.0f".format(lux)} lx"
                    else -> "${"%.1f".format(lux)} lx"
                }
                Text(
                    text = luxDisplay,
                    color = Color(0xFFF6F0E4),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = if (isHeld) "READING LOCKED" else "POINT FRONT SENSOR AT LIGHT",
                    color = if (isHeld) palette.accentOrange else palette.secondaryText,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}
