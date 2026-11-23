package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Size as AndroidSize
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.face.ActiveLivenessTracker
import com.example.face.FaceBiometricEngine
import com.example.face.FaceScanQuality
import com.example.face.LivenessStep
import com.example.face.OwnerFaceProfile
import com.example.ui.theme.CoralFocus
import com.example.ui.theme.DeepIndigoSurface
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.GoldArrow
import com.example.ui.theme.PearlInk
import com.example.ui.theme.RoyalViolet
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

enum class FaceScanMode {
    ENROLL_OWNER,
    VERIFY_DIFFERENT_PERSON
}

private enum class EnrollPoseStage {
    CENTER,
    TURN_LEFT,
    TURN_RIGHT,
    DONE
}

/**
 * Remembered mutable biometric scan state container — guarantees frame counters and liveness
 * state NEVER reset during Jetpack Compose recompositions.
 */
private class FaceScanSessionState(val mode: FaceScanMode) {
    val isProcessing = AtomicBoolean(false)
    val isCompleted = AtomicBoolean(false)
    val isDisposed = AtomicBoolean(false)
    var lastFrameAnalyzedMs: Long = 0L
    var lastRejectNotifyMs: Long = 0L
    var differentPersonConsecutiveFrames: Int = 0
    var ownerBlockedStreak: Int = 0

    // Enrollment multi-pose collectors
    var enrollStage: EnrollPoseStage = EnrollPoseStage.CENTER
    val centerSamples = ArrayList<FloatArray>(5)
    val leftSamples = ArrayList<FloatArray>(4)
    val rightSamples = ArrayList<FloatArray>(4)

    // Anti-photo active liveness tracker for Emergency Unlock
    val livenessTracker = ActiveLivenessTracker()
}

/**
 * Lifecycle-safe, lag-free, Anti-Spoof Biometric Face Scanner with precision reticle UI:
 * - Strictly binds CameraX ONLY while visible and unbinds immediately on dispose / ON_STOP
 *   (fixes the auto-activating camera on app open bug!)
 * - 640x480 ResolutionSelector + 95ms frame pacing for silky smooth 60/120fps UI
 * - Multi-pose Owner Enrollment (Straight -> Left -> Right) for reliable Owner blocking
 * - Randomized Active Liveness (Blink + 3D Head-Turn Parallax locked to ML Kit trackingId)
 *   so static photos or phone screens cannot bypass Emergency Unlock
 */
@Composable
fun FaceScannerView(
    mode: FaceScanMode,
    ownerProfile: OwnerFaceProfile?,
    onOwnerEnrolled: (OwnerFaceProfile) -> Unit = {},
    onDifferentPersonVerified: () -> Unit = {},
    onOwnerFaceRejected: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current

    var statusText by remember(mode) {
        mutableStateOf(
            if (mode == FaceScanMode.ENROLL_OWNER) {
                "Step 1/3: Look straight into the reticle"
            } else {
                "Ask another person to look inside the reticle"
            }
        )
    }
    var stepBadgeText by remember(mode) {
        mutableStateOf(
            if (mode == FaceScanMode.ENROLL_OWNER) "MULTI-ANGLE ENROLLMENT" else "ANTI-SPOOF LIVENESS"
        )
    }
    var scanProgress by remember(mode) { mutableFloatStateOf(0f) }
    var isOwnerRejectedState by remember(mode) { mutableStateOf(false) }
    var isLivenessPromptState by remember(mode) { mutableStateOf(false) }
    var isSuccessState by remember(mode) { mutableStateOf(false) }
    var cameraError by remember(mode) { mutableStateOf<String?>(null) }
    var activeStepIndex by remember(mode) { mutableIntStateOf(0) }

    val session = remember(mode) { FaceScanSessionState(mode) }
    val cameraProviderRef = remember(mode) { AtomicReference<ProcessCameraProvider?>(null) }
    val analysisExecutor = remember(mode) { Executors.newSingleThreadExecutor() }

    val faceDetector = remember(mode) {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .enableTracking()
            .setMinFaceSize(0.20f)
            .build()
        FaceDetection.getClient(options)
    }

    // CRITICAL CAMERA LIFECYCLE FIX: Always unbind CameraX immediately when leaving screen or backgrounding
    DisposableEffect(lifecycleOwner, mode) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP || event == Lifecycle.Event.ON_DESTROY) {
                try {
                    cameraProviderRef.get()?.unbindAll()
                } catch (_: Exception) {
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            session.isDisposed.set(true)
            lifecycleOwner.lifecycle.removeObserver(observer)
            try {
                cameraProviderRef.getAndSet(null)?.unbindAll()
            } catch (_: Exception) {
            }
            try {
                faceDetector.close()
            } catch (_: Exception) {
            }
            try {
                analysisExecutor.shutdownNow()
            } catch (_: Exception) {
            }
        }
    }

    val animatedProgress by animateFloatAsState(targetValue = scanProgress, label = "face_progress")
    val ringColor by animateColorAsState(
        targetValue = when {
            isSuccessState -> EmeraldShield
            isOwnerRejectedState -> CoralFocus
            isLivenessPromptState -> GoldArrow
            scanProgress > 0.05f -> RoyalViolet
            else -> Color.White.copy(alpha = 0.45f)
        },
        label = "ring_color"
    )

    val scanBeamTransition = rememberInfiniteTransition(label = "reticle_scan_beam")
    val beamFraction by scanBeamTransition.animateFloat(
        initialValue = 0.16f,
        targetValue = 0.84f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "beam_y"
    )

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val viewportWidth = (maxWidth * 0.90f).coerceIn(220.dp, 360.dp)

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Live Biometric Step Indicator Dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val totalDots = 3
                repeat(totalDots) { idx ->
                    val completed = isSuccessState || idx < activeStepIndex
                    val active = !isSuccessState && idx == activeStepIndex
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (active) 26.dp else 10.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                when {
                                    completed -> EmeraldShield
                                    active && isOwnerRejectedState -> CoralFocus
                                    active && isLivenessPromptState -> GoldArrow
                                    active -> RoyalViolet
                                    else -> Color.White.copy(alpha = 0.16f)
                                }
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .widthIn(max = viewportWidth)
                    .fillMaxWidth()
                    .heightIn(min = 240.dp, max = 380.dp)
                    .aspectRatio(0.84f)
                    .clip(RoundedCornerShape(30.dp))
                    .background(DeepIndigoSurface)
                    .border(1.5.dp, ringColor.copy(alpha = 0.70f), RoundedCornerShape(30.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (cameraError != null) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FaceRetouchingNatural,
                            contentDescription = null,
                            tint = CoralFocus,
                            modifier = Modifier.size(46.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = cameraError ?: "Camera unavailable",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PearlInk,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val previewView = PreviewView(ctx).apply {
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            }
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                            cameraProviderFuture.addListener(
                                {
                                    if (session.isDisposed.get()) return@addListener
                                    try {
                                        val cameraProvider = cameraProviderFuture.get()
                                        if (session.isDisposed.get()) return@addListener
                                        cameraProviderRef.set(cameraProvider)

                                        val preview = Preview.Builder().build().also {
                                            it.surfaceProvider = previewView.surfaceProvider
                                        }

                                        val resolutionSelector = ResolutionSelector.Builder()
                                            .setResolutionStrategy(
                                                ResolutionStrategy(
                                                    AndroidSize(640, 480),
                                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                                )
                                            )
                                            .build()

                                        val analysis = ImageAnalysis.Builder()
                                            .setResolutionSelector(resolutionSelector)
                                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                            .build()

                                        analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                            val nowMs = System.currentTimeMillis()
                                            if (session.isDisposed.get() ||
                                                session.isCompleted.get() ||
                                                nowMs - session.lastFrameAnalyzedMs < 95L ||
                                                !session.isProcessing.compareAndSet(false, true)
                                            ) {
                                                imageProxy.close()
                                                return@setAnalyzer
                                            }
                                            session.lastFrameAnalyzedMs = nowMs

                                            val rotatedBitmap = try {
                                                val rawBmp = imageProxy.toBitmap()
                                                val rotation = imageProxy.imageInfo.rotationDegrees
                                                if (rotation != 0) {
                                                    val matrix = Matrix().apply {
                                                        postRotate(rotation.toFloat())
                                                    }
                                                    val rotated = Bitmap.createBitmap(
                                                        rawBmp, 0, 0, rawBmp.width, rawBmp.height, matrix, true
                                                    )
                                                    if (rotated != rawBmp) rawBmp.recycle()
                                                    rotated
                                                } else {
                                                    rawBmp
                                                }
                                            } catch (_: Exception) {
                                                imageProxy.close()
                                                session.isProcessing.set(false)
                                                return@setAnalyzer
                                            }

                                            imageProxy.close()
                                            val inputImage = InputImage.fromBitmap(rotatedBitmap, 0)

                                            val allowHeadTurn = when (mode) {
                                                FaceScanMode.ENROLL_OWNER ->
                                                    session.enrollStage == EnrollPoseStage.TURN_LEFT ||
                                                        session.enrollStage == EnrollPoseStage.TURN_RIGHT
                                                FaceScanMode.VERIFY_DIFFERENT_PERSON ->
                                                    session.livenessTracker.step == LivenessStep.TURN_HEAD ||
                                                        session.livenessTracker.step == LivenessStep.RETURN_CENTER
                                            }
                                            val allowEyesClosed = mode == FaceScanMode.VERIFY_DIFFERENT_PERSON &&
                                                session.livenessTracker.step == LivenessStep.BLINK_EYES
                                            val needSignature = mode == FaceScanMode.ENROLL_OWNER ||
                                                session.livenessTracker.step == LivenessStep.VERIFYING_IDENTITY

                                            faceDetector.process(inputImage)
                                                .addOnSuccessListener(analysisExecutor) { faces ->
                                                    if (session.isDisposed.get() || session.isCompleted.get()) {
                                                        rotatedBitmap.recycle()
                                                        return@addOnSuccessListener
                                                    }

                                                    val metrics = FaceBiometricEngine.analyzeFrame(
                                                        faces = faces,
                                                        frameBitmap = rotatedBitmap,
                                                        allowHeadTurn = allowHeadTurn,
                                                        allowEyesClosed = allowEyesClosed,
                                                        extractBiometricSignature = needSignature
                                                    )
                                                    rotatedBitmap.recycle()

                                                    ContextCompat.getMainExecutor(ctx).execute {
                                                        if (session.isDisposed.get() || session.isCompleted.get()) return@execute

                                                        if (mode == FaceScanMode.ENROLL_OWNER) {
                                                            handleEnrollmentFrame(
                                                                session = session,
                                                                metrics = metrics,
                                                                onUpdateUi = { badge, text, prog, stepIdx, liveness, success ->
                                                                    stepBadgeText = badge
                                                                    statusText = text
                                                                    scanProgress = prog
                                                                    activeStepIndex = stepIdx
                                                                    isLivenessPromptState = liveness
                                                                    isOwnerRejectedState = false
                                                                    isSuccessState = success
                                                                },
                                                                onHaptic = { haptics.performHapticFeedback(it) },
                                                                onCompleted = { profile ->
                                                                    cameraProviderRef.getAndSet(null)?.unbindAll()
                                                                    onOwnerEnrolled(profile)
                                                                }
                                                            )
                                                        } else {
                                                            handlePeerUnlockFrame(
                                                                session = session,
                                                                ownerProfile = ownerProfile,
                                                                metrics = metrics,
                                                                onUpdateUi = { badge, text, prog, stepIdx, liveness, rejected, success ->
                                                                    stepBadgeText = badge
                                                                    statusText = text
                                                                    scanProgress = prog
                                                                    activeStepIndex = stepIdx
                                                                    isLivenessPromptState = liveness
                                                                    isOwnerRejectedState = rejected
                                                                    isSuccessState = success
                                                                },
                                                                onHaptic = { haptics.performHapticFeedback(it) },
                                                                onOwnerRejected = onOwnerFaceRejected,
                                                                onVerified = {
                                                                    cameraProviderRef.getAndSet(null)?.unbindAll()
                                                                    onDifferentPersonVerified()
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                                .addOnFailureListener {
                                                    if (!rotatedBitmap.isRecycled) rotatedBitmap.recycle()
                                                }
                                                .addOnCompleteListener {
                                                    session.isProcessing.set(false)
                                                }
                                        }

                                        val selector = if (cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                                            CameraSelector.DEFAULT_FRONT_CAMERA
                                        } else {
                                            CameraSelector.DEFAULT_BACK_CAMERA
                                        }

                                        cameraProvider.unbindAll()
                                        if (!session.isDisposed.get() &&
                                            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                                        ) {
                                            cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                                        }
                                    } catch (e: Exception) {
                                        cameraError = "Unable to start front camera: ${e.localizedMessage ?: "Permission or hardware unavailable"}"
                                    }
                                },
                                ContextCompat.getMainExecutor(ctx)
                            )
                            previewView
                        }
                    )

                    // Precision Biometric Reticle, Corner Brackets, Sweep Beam & Progress Arc
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val ovalW = size.width * 0.66f
                        val ovalH = size.height * 0.62f
                        val left = (size.width - ovalW) / 2f
                        val top = (size.height - ovalH) / 2f - size.height * 0.02f
                        val right = left + ovalW
                        val bottom = top + ovalH

                        // Subtle vignette outside reticle area
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.0f to Color(0x8A070712),
                                0.20f to Color.Transparent,
                                0.78f to Color.Transparent,
                                1.0f to Color(0xBD070712)
                            )
                        )

                        // Sweeping biometric scan laser beam inside reticle
                        if (!isSuccessState) {
                            val beamY = top + ovalH * beamFraction
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    listOf(
                                        Color.Transparent,
                                        ringColor.copy(alpha = 0.70f),
                                        Color.Transparent
                                    ),
                                    startX = left + 12.dp.toPx(),
                                    endX = right - 12.dp.toPx()
                                ),
                                start = Offset(left + 12.dp.toPx(), beamY),
                                end = Offset(right - 12.dp.toPx(), beamY),
                                strokeWidth = 2.dp.toPx()
                            )
                        }

                        // Corner targeting brackets
                        val bracketLen = 22.dp.toPx()
                        val bracketStroke = 3.dp.toPx()
                        val pad = 10.dp.toPx()
                        val bL = (left - pad).coerceAtLeast(10f)
                        val bR = (right + pad).coerceAtMost(size.width - 10f)
                        val bT = (top - pad).coerceAtLeast(10f)
                        val bB = (bottom + pad).coerceAtMost(size.height - 10f)

                        // Top-left
                        drawLine(ringColor, Offset(bL, bT), Offset(bL + bracketLen, bT), bracketStroke, StrokeCap.Round)
                        drawLine(ringColor, Offset(bL, bT), Offset(bL, bT + bracketLen), bracketStroke, StrokeCap.Round)
                        // Top-right
                        drawLine(ringColor, Offset(bR, bT), Offset(bR - bracketLen, bT), bracketStroke, StrokeCap.Round)
                        drawLine(ringColor, Offset(bR, bT), Offset(bR, bT + bracketLen), bracketStroke, StrokeCap.Round)
                        // Bottom-left
                        drawLine(ringColor, Offset(bL, bB), Offset(bL + bracketLen, bB), bracketStroke, StrokeCap.Round)
                        drawLine(ringColor, Offset(bL, bB), Offset(bL, bB - bracketLen), bracketStroke, StrokeCap.Round)
                        // Bottom-right
                        drawLine(ringColor, Offset(bR, bB), Offset(bR - bracketLen, bB), bracketStroke, StrokeCap.Round)
                        drawLine(ringColor, Offset(bR, bB), Offset(bR, bB - bracketLen), bracketStroke, StrokeCap.Round)

                        // Oval track
                        drawOval(
                            color = ringColor.copy(alpha = 0.30f),
                            topLeft = Offset(left, top),
                            size = Size(ovalW, ovalH),
                            style = Stroke(width = 2.5.dp.toPx())
                        )

                        // Smooth progress sweep
                        if (animatedProgress > 0.01f) {
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = animatedProgress * 360f,
                                useCenter = false,
                                topLeft = Offset(left, top),
                                size = Size(ovalW, ovalH),
                                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
                }

                // Top floating security mode pill
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp, start = 14.dp, end = 14.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xC4070712))
                        .border(1.dp, ringColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isLivenessPromptState) {
                            Icons.Rounded.RemoveRedEye
                        } else {
                            Icons.Rounded.VerifiedUser
                        },
                        contentDescription = null,
                        tint = ringColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stepBadgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = PearlInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Bottom floating live instruction chip
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xE0080716))
                        .border(1.dp, ringColor.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = when {
                            isSuccessState -> Icons.Rounded.CheckCircle
                            isOwnerRejectedState -> Icons.Rounded.Block
                            isLivenessPromptState -> Icons.Rounded.RemoveRedEye
                            else -> Icons.Rounded.CenterFocusStrong
                        },
                        contentDescription = null,
                        tint = ringColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = PearlInk,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun handleEnrollmentFrame(
    session: FaceScanSessionState,
    metrics: com.example.face.FaceFrameMetrics,
    onUpdateUi: (badge: String, text: String, progress: Float, stepIdx: Int, liveness: Boolean, success: Boolean) -> Unit,
    onHaptic: (HapticFeedbackType) -> Unit,
    onCompleted: (OwnerFaceProfile) -> Unit
) {
    if (metrics.quality != FaceScanQuality.GOOD || metrics.signature == null) {
        val stepIdx = when (session.enrollStage) {
            EnrollPoseStage.CENTER -> 0
            EnrollPoseStage.TURN_LEFT -> 1
            EnrollPoseStage.TURN_RIGHT -> 2
            EnrollPoseStage.DONE -> 2
        }
        val baseProgress = (session.centerSamples.size + session.leftSamples.size + session.rightSamples.size) / 10f
        onUpdateUi(
            "MULTI-ANGLE ENROLLMENT",
            metrics.feedbackText,
            baseProgress.coerceIn(0f, 0.95f),
            stepIdx,
            false,
            false
        )
        return
    }

    when (session.enrollStage) {
        EnrollPoseStage.CENTER -> {
            if (abs(metrics.yawAngle) <= 13f) {
                session.centerSamples.add(metrics.signature)
                val prog = (session.centerSamples.size / 10f).coerceIn(0f, 0.4f)
                if (session.centerSamples.size >= 4) {
                    session.enrollStage = EnrollPoseStage.TURN_LEFT
                    onHaptic(HapticFeedbackType.TextHandleMove)
                    onUpdateUi(
                        "ANGLE 2 OF 3 • LEFT",
                        "Now turn your head slightly LEFT",
                        0.42f,
                        1,
                        true,
                        false
                    )
                } else {
                    onUpdateUi(
                        "ANGLE 1 OF 3 • FRONT",
                        "Hold straight (${session.centerSamples.size}/4)...",
                        prog,
                        0,
                        false,
                        false
                    )
                }
            } else {
                onUpdateUi("ANGLE 1 OF 3 • FRONT", "Look straight at the camera", 0.1f, 0, false, false)
            }
        }

        EnrollPoseStage.TURN_LEFT -> {
            // Accept gentle turn on either yaw sign for mirrored/unmirrored OEM cameras (8..32 deg)
            if (metrics.yawAngle >= 8f || (session.leftSamples.isEmpty() && metrics.yawAngle <= -10f && abs(metrics.yawAngle) <= 32f)) {
                session.leftSamples.add(metrics.signature)
                val prog = 0.40f + (session.leftSamples.size / 3f) * 0.30f
                if (session.leftSamples.size >= 3) {
                    session.enrollStage = EnrollPoseStage.TURN_RIGHT
                    onHaptic(HapticFeedbackType.TextHandleMove)
                    onUpdateUi(
                        "ANGLE 3 OF 3 • RIGHT",
                        "Now turn your head slightly RIGHT",
                        0.72f,
                        2,
                        true,
                        false
                    )
                } else {
                    onUpdateUi(
                        "ANGLE 2 OF 3 • LEFT",
                        "Capturing left angle (${session.leftSamples.size}/3)...",
                        prog,
                        1,
                        true,
                        false
                    )
                }
            } else {
                onUpdateUi(
                    "ANGLE 2 OF 3 • LEFT",
                    "Turn your head gently to the LEFT",
                    0.42f,
                    1,
                    true,
                    false
                )
            }
        }

        EnrollPoseStage.TURN_RIGHT -> {
            if (metrics.yawAngle <= -8f || abs(metrics.yawAngle) in 10f..32f && session.leftSamples.isNotEmpty()) {
                session.rightSamples.add(metrics.signature)
                val prog = 0.70f + (session.rightSamples.size / 3f) * 0.30f
                if (session.rightSamples.size >= 3) {
                    session.enrollStage = EnrollPoseStage.DONE
                    session.isCompleted.set(true)
                    onHaptic(HapticFeedbackType.LongPress)
                    onUpdateUi(
                        "OWNER LOCK READY",
                        "Multi-angle Owner Face enrolled",
                        1f,
                        2,
                        false,
                        true
                    )
                    val profile = FaceBiometricEngine.buildOwnerProfile(
                        centerSamples = session.centerSamples,
                        leftSamples = session.leftSamples,
                        rightSamples = session.rightSamples
                    )
                    onCompleted(profile)
                } else {
                    onUpdateUi(
                        "ANGLE 3 OF 3 • RIGHT",
                        "Capturing right angle (${session.rightSamples.size}/3)...",
                        prog,
                        2,
                        true,
                        false
                    )
                }
            } else {
                onUpdateUi(
                    "ANGLE 3 OF 3 • RIGHT",
                    "Turn your head gently to the RIGHT",
                    0.72f,
                    2,
                    true,
                    false
                )
            }
        }

        EnrollPoseStage.DONE -> Unit
    }
}

private fun handlePeerUnlockFrame(
    session: FaceScanSessionState,
    ownerProfile: OwnerFaceProfile?,
    metrics: com.example.face.FaceFrameMetrics,
    onUpdateUi: (badge: String, text: String, progress: Float, stepIdx: Int, liveness: Boolean, rejected: Boolean, success: Boolean) -> Unit,
    onHaptic: (HapticFeedbackType) -> Unit,
    onOwnerRejected: () -> Unit,
    onVerified: () -> Unit
) {
    if (ownerProfile == null || ownerProfile.templates.isEmpty()) {
        onUpdateUi(
            "LOCK ERROR",
            "Owner biometric profile missing",
            0f,
            0,
            false,
            true,
            false
        )
        return
    }

    val livenessUpdate = session.livenessTracker.processFrame(metrics)
    if (livenessUpdate.wasResetDueToSwap) {
        session.differentPersonConsecutiveFrames = 0
        onHaptic(HapticFeedbackType.LongPress)
        onUpdateUi(
            "ANTI-SPOOF RESET",
            livenessUpdate.instruction,
            0f,
            0,
            false,
            true,
            false
        )
        return
    }

    if (livenessUpdate.stepJustAdvanced) {
        onHaptic(HapticFeedbackType.TextHandleMove)
    }

    if (livenessUpdate.step != LivenessStep.VERIFYING_IDENTITY) {
        session.differentPersonConsecutiveFrames = 0
        val stepIdx = when (livenessUpdate.step) {
            LivenessStep.ALIGN_FACE -> 0
            LivenessStep.BLINK_EYES -> 0
            LivenessStep.TURN_HEAD, LivenessStep.RETURN_CENTER -> 1
            else -> 2
        }
        val badge = when (livenessUpdate.step) {
            LivenessStep.BLINK_EYES -> "ANTI-PHOTO • BLINK"
            LivenessStep.TURN_HEAD -> "ANTI-PHOTO • 3D TURN"
            LivenessStep.RETURN_CENTER -> "3D LIVE CONFIRMED"
            else -> "ANTI-SPOOF LIVENESS"
        }
        onUpdateUi(
            badge,
            livenessUpdate.instruction,
            livenessUpdate.progress,
            stepIdx,
            livenessUpdate.step == LivenessStep.BLINK_EYES || livenessUpdate.step == LivenessStep.TURN_HEAD,
            false,
            false
        )
        return
    }

    // Liveness passed with continuous trackingId -> now strictly compare identity against multi-pose Owner Profile
    if (metrics.quality != FaceScanQuality.GOOD || metrics.signature == null) {
        session.differentPersonConsecutiveFrames = 0
        onUpdateUi(
            "IDENTITY VERIFICATION",
            metrics.feedbackText,
            0.74f,
            2,
            false,
            false,
            false
        )
        return
    }

    val comparison = FaceBiometricEngine.compareToOwnerProfile(ownerProfile, metrics.signature)
    if (comparison.isOwnerFace) {
        session.differentPersonConsecutiveFrames = 0
        session.ownerBlockedStreak++
        val now = System.currentTimeMillis()
        if (now - session.lastRejectNotifyMs > 1600L) {
            session.lastRejectNotifyMs = now
            onHaptic(HapticFeedbackType.LongPress)
            onOwnerRejected()
        }
        onUpdateUi(
            "OWNER FACE BLOCKED",
            "Owner face detected! Ask another person to scan.",
            0.74f,
            2,
            false,
            true,
            false
        )
    } else if (comparison.isVerifiedDifferentPerson) {
        session.ownerBlockedStreak = 0
        session.differentPersonConsecutiveFrames++
        val requiredFrames = 4
        val prog = 0.75f + (session.differentPersonConsecutiveFrames.toFloat() / requiredFrames) * 0.25f
        if (session.differentPersonConsecutiveFrames >= requiredFrames) {
            session.isCompleted.set(true)
            onHaptic(HapticFeedbackType.LongPress)
            onUpdateUi(
                "LIVE PEER VERIFIED",
                "Another live person verified",
                1f,
                2,
                false,
                false,
                true
            )
            onVerified()
        } else {
            onUpdateUi(
                "VERIFYING PEER",
                "Confirming live identity (${session.differentPersonConsecutiveFrames}/$requiredFrames)...",
                prog,
                2,
                false,
                false,
                false
            )
        }
    } else {
        // Ambiguous middle zone — fail closed! Never accidentally unlock for Owner.
        session.differentPersonConsecutiveFrames = 0
        onUpdateUi(
            "UNCLEAR MATCH",
            "Too close to Owner — improve lighting or ask someone else",
            0.74f,
            2,
            false,
            true,
            false
        )
    }
}
