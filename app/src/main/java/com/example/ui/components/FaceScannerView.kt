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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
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
import com.example.face.LivenessChallengeType
import com.example.face.LivenessStep
import com.example.face.OwnerFaceProfile
import com.example.ui.theme.LocalFocusPalette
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

enum class FaceVisualCue {
    LOOK_STRAIGHT,
    BLINK_EYES,
    TURN_LEFT,
    TURN_RIGHT,
    REMOVE_OBSTRUCTION,
    OWNER_BLOCKED,
    VERIFIED
}

private enum class EnrollPoseStage {
    CENTER,
    TURN_LEFT,
    TURN_RIGHT,
    DONE
}

private class FaceScanSessionState(val mode: FaceScanMode) {
    val isProcessing = AtomicBoolean(false)
    val isCompleted = AtomicBoolean(false)
    val isDisposed = AtomicBoolean(false)
    var lastFrameAnalyzedMs: Long = 0L
    var lastRejectNotifyMs: Long = 0L
    var differentPersonConsecutiveFrames: Int = 0
    var ownerBlockedStreak: Int = 0
    var lastPeerSignature: FloatArray? = null

    // Session-Wide Anti-Bypass State:
    // If ANY frame in the current tracking session matches the Owner (e.g., before the Owner places a finger
    // on their face mid-scan), the entire tracking session is permanently tainted as the Owner until
    // the Owner leaves the camera frame and a clean different person starts from scratch.
    var activeTrackingId: Int? = null
    var ownerTaintedInCurrentSession: Boolean = false
    var maxOwnerSimilarityInSession: Float = -1f
    var cleanNonOwnerPreTurnFrames: Int = 0
    var nonOwnerRecoveryStreak: Int = 0
    var midScanOcclusionCount: Int = 0
    var consecutiveOcclusionFrames: Int = 0
    var preTurnPeerSignature: FloatArray? = null
    val peerSessionSignatures = ArrayList<FloatArray>(10)

    var enrollStage: EnrollPoseStage = EnrollPoseStage.CENTER
    val centerSamples = ArrayList<FloatArray>(3)
    val leftSamples = ArrayList<FloatArray>(2)
    val rightSamples = ArrayList<FloatArray>(2)

    val livenessTracker = ActiveLivenessTracker()

    fun clearPeerSessionTaint() {
        activeTrackingId = null
        ownerTaintedInCurrentSession = false
        maxOwnerSimilarityInSession = -1f
        cleanNonOwnerPreTurnFrames = 0
        nonOwnerRecoveryStreak = 0
        midScanOcclusionCount = 0
        consecutiveOcclusionFrames = 0
        differentPersonConsecutiveFrames = 0
        ownerBlockedStreak = 0
        lastPeerSignature = null
        preTurnPeerSignature = null
        peerSessionSignatures.clear()
    }
}

/**
 * Visual-First Animated Biometric Face Scanner:
 * - Features a real-time animated 3D Face Avatar Guide (`AnimatedFaceActionCueCard` + in-reticle holographic guide)
 *   that visually demonstrates what to do (Look Straight, Blink Eyes, Turn Left, Turn Right, or Uncover Face)
 *   without cluttered text walls.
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
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current

    var statusText by remember(mode) {
        mutableStateOf("Look Straight")
    }
    var visualCue by remember(mode) {
        mutableStateOf(FaceVisualCue.LOOK_STRAIGHT)
    }
    var scanProgress by remember(mode) { mutableFloatStateOf(0f) }
    var isOwnerRejectedState by remember(mode) { mutableStateOf(false) }
    var isLivenessPromptState by remember(mode) { mutableStateOf(false) }
    var isSuccessState by remember(mode) { mutableStateOf(false) }
    var cameraError by remember(mode) { mutableStateOf<String?>(null) }
    var activeStepIndex by remember(mode) { mutableIntStateOf(0) }
    var cameraRetryNonce by remember(mode) { mutableIntStateOf(0) }

    val session = remember(mode) { FaceScanSessionState(mode) }
    val cameraProviderRef = remember(mode) { AtomicReference<ProcessCameraProvider?>(null) }
    val previewViewRef = remember(mode) { AtomicReference<PreviewView?>(null) }
    val rebindCameraRef = remember(mode) { AtomicReference<(() -> Unit)?>(null) }
    val analysisExecutor = remember(mode) { Executors.newSingleThreadExecutor() }

    val faceDetector = remember(mode) {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_NONE)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .enableTracking()
            .setMinFaceSize(0.18f)
            .build()
        FaceDetection.getClient(options)
    }

    DisposableEffect(lifecycleOwner, mode) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    if (!session.isDisposed.get() && !session.isCompleted.get()) {
                        rebindCameraRef.get()?.invoke()
                    }
                }
                Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> {
                    try {
                        cameraProviderRef.get()?.unbindAll()
                    } catch (_: Exception) {
                    }
                }
                else -> Unit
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

    val animatedProgress by animateFloatAsState(
        targetValue = scanProgress,
        animationSpec = tween(180),
        label = "face_progress"
    )
    val ringColor by animateColorAsState(
        targetValue = when {
            isSuccessState -> palette.emerald
            isOwnerRejectedState || visualCue == FaceVisualCue.REMOVE_OBSTRUCTION -> palette.coral
            isLivenessPromptState -> palette.gold
            scanProgress > 0.05f -> palette.accent
            else -> Color.White.copy(alpha = 0.60f)
        },
        label = "ring_color"
    )

    val guideTransition = rememberInfiniteTransition(label = "face_guide_anim")
    val beamFraction by guideTransition.animateFloat(
        initialValue = 0.16f,
        targetValue = 0.84f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "beam_y"
    )

    // Smooth wave (-1f .. +1f) used by the animated face avatar to turn left/right or pulse
    val headMotionPhase by guideTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "head_motion_phase"
    )

    // Periodic blink wave (0f .. 1f) used by the animated face avatar to close & open eyes
    val blinkCycle by guideTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(680, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "blink_cycle"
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
            // Top Animated Face Guide Pill + Step Dots (Visual-first, minimal text)
            AnimatedFaceActionCueBar(
                cue = visualCue,
                shortLabel = statusText,
                ringColor = ringColor,
                activeStepIndex = activeStepIndex,
                isSuccess = isSuccessState,
                headMotionPhase = headMotionPhase,
                blinkCycle = blinkCycle
            )

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .widthIn(max = viewportWidth)
                    .fillMaxWidth()
                    .heightIn(min = 240.dp, max = 370.dp)
                    .aspectRatio(0.85f)
                    .clip(RoundedCornerShape(30.dp))
                    .background(palette.surface)
                    .border(1.5.dp, ringColor.copy(alpha = 0.80f), RoundedCornerShape(30.dp))
                    .testTag("face_scanner_viewport"),
                contentAlignment = Alignment.Center
            ) {
                if (cameraError != null) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FaceRetouchingNatural,
                            contentDescription = null,
                            tint = palette.coral,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = cameraError ?: "Camera unavailable",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.inkPrimary,
                            textAlign = TextAlign.Center
                        )
                        FocusGradientButton(
                            text = "Retry Camera",
                            onClick = {
                                cameraError = null
                                cameraRetryNonce++
                            },
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .testTag("retry_camera_button")
                        )
                    }
                } else {
                    androidx.compose.runtime.key(cameraRetryNonce) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val previewView = PreviewView(ctx).apply {
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            }
                            previewViewRef.set(previewView)
                            val bindCamera: () -> Unit = {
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
                                                    AndroidSize(480, 360),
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
                                                nowMs - session.lastFrameAnalyzedMs < 45L ||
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
                                                        rawBmp, 0, 0, rawBmp.width, rawBmp.height, matrix, false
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
                                            // Always extract the 116-dim biometric signature (<0.4ms) on every frame so
                                            // continuous Owner anti-bypass checks run at 100% of steps (ALIGN, BLINK, TURN, RETURN, VERIFY)
                                            val needSignature = true
                                            val enforceSpoof = mode == FaceScanMode.VERIFY_DIFFERENT_PERSON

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
                                                        extractBiometricSignature = needSignature,
                                                        enforceAntiSpoofTexture = enforceSpoof
                                                    )
                                                    rotatedBitmap.recycle()

                                                    ContextCompat.getMainExecutor(ctx).execute {
                                                        if (session.isDisposed.get() || session.isCompleted.get()) return@execute

                                                        if (mode == FaceScanMode.ENROLL_OWNER) {
                                                            handleEnrollmentFrame(
                                                                session = session,
                                                                metrics = metrics,
                                                                onUpdateUi = { cue, text, prog, stepIdx, liveness, success ->
                                                                    visualCue = cue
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
                                                                onUpdateUi = { cue, text, prog, stepIdx, liveness, rejected, success ->
                                                                    visualCue = cue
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

                                            val selector = when {
                                                runCatching { cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false) ->
                                                    CameraSelector.DEFAULT_FRONT_CAMERA
                                                runCatching { cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(false) ->
                                                    CameraSelector.DEFAULT_BACK_CAMERA
                                                else -> CameraSelector.Builder().build()
                                            }

                                            cameraProvider.unbindAll()
                                            if (!session.isDisposed.get() &&
                                                lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                                            ) {
                                                cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                                                cameraError = null
                                            }
                                        } catch (_: Exception) {
                                            cameraError = "Camera unavailable"
                                        }
                                    },
                                    ContextCompat.getMainExecutor(ctx)
                                )
                            }
                            rebindCameraRef.set(bindCamera)
                            bindCamera()
                            previewView
                        }
                    )
                    }

                    // Precision Biometric Reticle + Subtle Holographic Animated Face Mesh Overlay
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val ovalW = size.width * 0.66f
                        val ovalH = size.height * 0.64f
                        val left = (size.width - ovalW) / 2f
                        val top = (size.height - ovalH) / 2f
                        val right = left + ovalW
                        val bottom = top + ovalH
                        val centerX = size.width / 2f
                        val centerY = size.height / 2f

                        drawRect(
                            brush = Brush.verticalGradient(
                                0.0f to Color(0x7A070712),
                                0.22f to Color.Transparent,
                                0.78f to Color.Transparent,
                                1.0f to Color(0x9E070712)
                            )
                        )

                        if (!isSuccessState) {
                            val beamY = top + ovalH * beamFraction
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    listOf(
                                        Color.Transparent,
                                        ringColor.copy(alpha = 0.72f),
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

                        // Subtle animated 3D face mesh guide inside the reticle showing turn/blink direction
                        val turnShiftX = when (visualCue) {
                            FaceVisualCue.TURN_LEFT -> -ovalW * 0.08f * ((headMotionPhase + 1f) * 0.5f)
                            FaceVisualCue.TURN_RIGHT -> ovalW * 0.08f * ((headMotionPhase + 1f) * 0.5f)
                            else -> 0f
                        }
                        val guideColor = ringColor.copy(alpha = 0.34f)
                        val eyeY = centerY - ovalH * 0.08f
                        val eyeOffsetX = ovalW * 0.17f
                        val eyeRadiusX = ovalW * 0.065f
                        val eyeOpenRatio = if (visualCue == FaceVisualCue.BLINK_EYES) {
                            (1f - blinkCycle).coerceIn(0.10f, 1f)
                        } else {
                            1f
                        }
                        val eyeRadiusY = (ovalH * 0.032f * eyeOpenRatio).coerceAtLeast(1.5.dp.toPx())

                        // Left & Right animated guide eyes
                        drawOval(
                            color = guideColor,
                            topLeft = Offset(centerX - eyeOffsetX + turnShiftX - eyeRadiusX, eyeY - eyeRadiusY),
                            size = Size(eyeRadiusX * 2f, eyeRadiusY * 2f),
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                        drawOval(
                            color = guideColor,
                            topLeft = Offset(centerX + eyeOffsetX + turnShiftX - eyeRadiusX, eyeY - eyeRadiusY),
                            size = Size(eyeRadiusX * 2f, eyeRadiusY * 2f),
                            style = Stroke(width = 1.8.dp.toPx())
                        )

                        // Animated 3D nose bridge line
                        val noseTopY = eyeY + ovalH * 0.02f
                        val noseBottomY = centerY + ovalH * 0.09f
                        val noseTipX = centerX + turnShiftX * 1.35f
                        drawLine(
                            color = guideColor,
                            start = Offset(centerX + turnShiftX * 0.7f, noseTopY),
                            end = Offset(noseTipX, noseBottomY),
                            strokeWidth = 1.8.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = guideColor,
                            start = Offset(noseTipX - ovalW * 0.04f, noseBottomY),
                            end = Offset(noseTipX + ovalW * 0.04f, noseBottomY),
                            strokeWidth = 1.8.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        // Directional animated chevrons inside reticle when turning head left/right
                        if (visualCue == FaceVisualCue.TURN_LEFT || visualCue == FaceVisualCue.TURN_RIGHT) {
                            val isLeft = visualCue == FaceVisualCue.TURN_LEFT
                            val arrowDir = if (isLeft) -1f else 1f
                            val chevronBaseX = if (isLeft) left - 18.dp.toPx() else right + 18.dp.toPx()
                            val chevronSize = 11.dp.toPx()
                            val pulseAlpha = (0.45f + 0.50f * ((headMotionPhase + 1f) * 0.5f)).coerceIn(0.3f, 0.95f)
                            val arrowPath = Path().apply {
                                moveTo(chevronBaseX - arrowDir * chevronSize * 0.5f, centerY - chevronSize)
                                lineTo(chevronBaseX + arrowDir * chevronSize * 0.5f, centerY)
                                lineTo(chevronBaseX - arrowDir * chevronSize * 0.5f, centerY + chevronSize)
                            }
                            drawPath(
                                path = arrowPath,
                                color = ringColor.copy(alpha = pulseAlpha),
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }

                        val bracketLen = 22.dp.toPx()
                        val bracketStroke = 3.dp.toPx()
                        val pad = 10.dp.toPx()
                        val bL = (left - pad).coerceAtLeast(10f)
                        val bR = (right + pad).coerceAtMost(size.width - 10f)
                        val bT = (top - pad).coerceAtLeast(10f)
                        val bB = (bottom + pad).coerceAtMost(size.height - 10f)

                        drawLine(ringColor, Offset(bL, bT), Offset(bL + bracketLen, bT), bracketStroke, StrokeCap.Round)
                        drawLine(ringColor, Offset(bL, bT), Offset(bL, bT + bracketLen), bracketStroke, StrokeCap.Round)
                        drawLine(ringColor, Offset(bR, bT), Offset(bR - bracketLen, bT), bracketStroke, StrokeCap.Round)
                        drawLine(ringColor, Offset(bR, bT), Offset(bR, bT + bracketLen), bracketStroke, StrokeCap.Round)
                        drawLine(ringColor, Offset(bL, bB), Offset(bL + bracketLen, bB), bracketStroke, StrokeCap.Round)
                        drawLine(ringColor, Offset(bL, bB), Offset(bL, bB - bracketLen), bracketStroke, StrokeCap.Round)
                        drawLine(ringColor, Offset(bR, bB), Offset(bR - bracketLen, bB), bracketStroke, StrokeCap.Round)
                        drawLine(ringColor, Offset(bR, bB), Offset(bR, bB - bracketLen), bracketStroke, StrokeCap.Round)

                        drawOval(
                            color = ringColor.copy(alpha = 0.32f),
                            topLeft = Offset(left, top),
                            size = Size(ovalW, ovalH),
                            style = Stroke(width = 2.5.dp.toPx())
                        )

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
            }

            if (isOwnerRejectedState && mode == FaceScanMode.VERIFY_DIFFERENT_PERSON) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.elevated)
                        .border(1.dp, palette.coral.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .iosSpringClick {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            session.clearPeerSessionTaint()
                            session.livenessTracker.reset()
                            isOwnerRejectedState = false
                            isLivenessPromptState = false
                            visualCue = FaceVisualCue.LOOK_STRAIGHT
                            statusText = "Look Straight"
                            scanProgress = 0f
                            activeStepIndex = 0
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("reset_peer_face_scan_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Hand Phone to Friend • Tap to Reset Scan",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                }
            }
        }
    }
}

/**
 * Compact Animated Face Avatar Bar above the camera viewport:
 * Renders an animated mini 3D face avatar that blinks, turns left, turns right, or pulses
 * alongside a short 1-2 word visual cue and 3 step progress dots.
 */
@Composable
private fun AnimatedFaceActionCueBar(
    cue: FaceVisualCue,
    shortLabel: String,
    ringColor: Color,
    activeStepIndex: Int,
    isSuccess: Boolean,
    headMotionPhase: Float,
    blinkCycle: Float
) {
    val palette = LocalFocusPalette.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(palette.surface.copy(alpha = 0.92f))
            .border(1.dp, ringColor.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("animated_face_guide_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            // Live Animated Mini 3D Face Avatar
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(ringColor.copy(alpha = 0.15f))
                    .border(1.5.dp, ringColor.copy(alpha = 0.75f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(32.dp)) {
                    val w = size.width
                    val h = size.height
                    val cx = w / 2f
                    val cy = h / 2f

                    val yawShift = when (cue) {
                        FaceVisualCue.TURN_LEFT -> -w * 0.14f * ((headMotionPhase + 1f) * 0.5f)
                        FaceVisualCue.TURN_RIGHT -> w * 0.14f * ((headMotionPhase + 1f) * 0.5f)
                        else -> 0f
                    }

                    // Head contour
                    drawOval(
                        color = ringColor,
                        topLeft = Offset(w * 0.16f, h * 0.10f),
                        size = Size(w * 0.68f, h * 0.80f),
                        style = Stroke(width = 2.dp.toPx())
                    )

                    // Animated eyes (blink when cue == BLINK_EYES)
                    val eyeOpen = if (cue == FaceVisualCue.BLINK_EYES) {
                        (1f - blinkCycle).coerceIn(0.08f, 1f)
                    } else {
                        1f
                    }
                    val eyeY = cy - h * 0.08f
                    val eyeSpacing = w * 0.15f
                    val eyeW = w * 0.11f
                    val eyeH = (h * 0.09f * eyeOpen).coerceAtLeast(1.5.dp.toPx())

                    drawRoundRect(
                        color = ringColor,
                        topLeft = Offset(cx - eyeSpacing + yawShift - eyeW / 2f, eyeY - eyeH / 2f),
                        size = Size(eyeW, eyeH),
                        cornerRadius = CornerRadius(eyeW / 2f, eyeW / 2f)
                    )
                    drawRoundRect(
                        color = ringColor,
                        topLeft = Offset(cx + eyeSpacing + yawShift - eyeW / 2f, eyeY - eyeH / 2f),
                        size = Size(eyeW, eyeH),
                        cornerRadius = CornerRadius(eyeW / 2f, eyeW / 2f)
                    )

                    // Animated nose bridge shifting with 3D head turn
                    val noseX = cx + yawShift * 1.35f
                    drawLine(
                        color = ringColor,
                        start = Offset(cx + yawShift * 0.6f, eyeY + h * 0.04f),
                        end = Offset(noseX, cy + h * 0.11f),
                        strokeWidth = 1.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    // Mouth arc / warning line
                    if (cue == FaceVisualCue.REMOVE_OBSTRUCTION || cue == FaceVisualCue.OWNER_BLOCKED) {
                        drawLine(
                            color = ringColor,
                            start = Offset(cx - w * 0.12f, cy + h * 0.22f),
                            end = Offset(cx + w * 0.12f, cy + h * 0.22f),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    } else {
                        drawArc(
                            color = ringColor,
                            startAngle = 20f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = Offset(cx - w * 0.13f + yawShift * 0.8f, cy + h * 0.11f),
                            size = Size(w * 0.26f, h * 0.14f),
                            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = shortLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        // 3 Step Progress Pills
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(3) { idx ->
                val completed = isSuccess || idx < activeStepIndex
                val active = !isSuccess && idx == activeStepIndex
                Box(
                    modifier = Modifier
                        .height(7.dp)
                        .width(if (active) 22.dp else 8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            when {
                                completed -> palette.emerald
                                active -> ringColor
                                else -> palette.border
                            }
                        )
                )
            }
        }
    }
}

private fun handleEnrollmentFrame(
    session: FaceScanSessionState,
    metrics: com.example.face.FaceFrameMetrics,
    onUpdateUi: (cue: FaceVisualCue, text: String, progress: Float, stepIdx: Int, liveness: Boolean, success: Boolean) -> Unit,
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
        val cue = when {
            metrics.quality == FaceScanQuality.FACE_OCCLUDED -> FaceVisualCue.REMOVE_OBSTRUCTION
            session.enrollStage == EnrollPoseStage.TURN_LEFT -> FaceVisualCue.TURN_LEFT
            session.enrollStage == EnrollPoseStage.TURN_RIGHT -> FaceVisualCue.TURN_RIGHT
            else -> FaceVisualCue.LOOK_STRAIGHT
        }
        val baseProgress = (session.centerSamples.size + session.leftSamples.size + session.rightSamples.size) / 7f
        onUpdateUi(
            cue,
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
            if (abs(metrics.yawAngle) <= 13.5f && abs(metrics.pitchAngle) <= 14.5f) {
                session.centerSamples.add(metrics.signature)
                val prog = (session.centerSamples.size / 7f).coerceIn(0f, 0.44f)
                if (session.centerSamples.size >= 3) {
                    session.enrollStage = EnrollPoseStage.TURN_LEFT
                    onHaptic(HapticFeedbackType.TextHandleMove)
                    onUpdateUi(
                        FaceVisualCue.TURN_LEFT,
                        "Turn Left (${(prog * 100).toInt()}%)",
                        0.45f,
                        1,
                        true,
                        false
                    )
                } else {
                    onUpdateUi(
                        FaceVisualCue.LOOK_STRAIGHT,
                        "Deep Scan Center (${session.centerSamples.size}/3)",
                        prog,
                        0,
                        false,
                        false
                    )
                }
            } else {
                onUpdateUi(FaceVisualCue.LOOK_STRAIGHT, "Look Straight", 0.12f, 0, false, false)
            }
        }

        EnrollPoseStage.TURN_LEFT -> {
            if (metrics.yawAngle >= 7.0f || (metrics.yawAngle <= -7.5f && abs(metrics.yawAngle) <= 35f)) {
                session.leftSamples.add(metrics.signature)
                val prog = ((session.centerSamples.size + session.leftSamples.size) / 7f).coerceIn(0.45f, 0.72f)
                if (session.leftSamples.size >= 2) {
                    session.enrollStage = EnrollPoseStage.TURN_RIGHT
                    onHaptic(HapticFeedbackType.TextHandleMove)
                    onUpdateUi(
                        FaceVisualCue.TURN_RIGHT,
                        "Turn Right (${(prog * 100).toInt()}%)",
                        0.74f,
                        2,
                        true,
                        false
                    )
                } else {
                    onUpdateUi(
                        FaceVisualCue.TURN_LEFT,
                        "Hold Left (${session.leftSamples.size}/2)",
                        prog,
                        1,
                        true,
                        false
                    )
                }
            } else {
                onUpdateUi(
                    FaceVisualCue.TURN_LEFT,
                    "Turn Left",
                    0.46f,
                    1,
                    true,
                    false
                )
            }
        }

        EnrollPoseStage.TURN_RIGHT -> {
            if (metrics.yawAngle <= -7.0f || (abs(metrics.yawAngle) in 7.5f..35f && session.leftSamples.isNotEmpty())) {
                session.rightSamples.add(metrics.signature)
                val prog = ((session.centerSamples.size + session.leftSamples.size + session.rightSamples.size) / 7f)
                    .coerceIn(0.75f, 0.98f)
                if (session.rightSamples.size >= 2) {
                    session.enrollStage = EnrollPoseStage.DONE
                    session.isCompleted.set(true)
                    onHaptic(HapticFeedbackType.LongPress)
                    onUpdateUi(
                        FaceVisualCue.VERIFIED,
                        "Deep Biometric Scan Complete",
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
                        FaceVisualCue.TURN_RIGHT,
                        "Hold Right (${session.rightSamples.size}/2)",
                        prog,
                        2,
                        true,
                        false
                    )
                }
            } else {
                onUpdateUi(
                    FaceVisualCue.TURN_RIGHT,
                    "Turn Right",
                    0.75f,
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
    onUpdateUi: (cue: FaceVisualCue, text: String, progress: Float, stepIdx: Int, liveness: Boolean, rejected: Boolean, success: Boolean) -> Unit,
    onHaptic: (HapticFeedbackType) -> Unit,
    onOwnerRejected: () -> Unit,
    onVerified: () -> Unit
) {
    if (ownerProfile == null || ownerProfile.templates.isEmpty()) {
        onUpdateUi(FaceVisualCue.OWNER_BLOCKED, "Profile Missing", 0f, 0, false, true, false)
        return
    }

    // 1. If face leaves the frame completely, reset tracking session taint
    if (metrics.quality == FaceScanQuality.NO_FACE || metrics.quality == FaceScanQuality.MULTIPLE_FACES) {
        session.clearPeerSessionTaint()
        session.livenessTracker.reset()
        onUpdateUi(
            FaceVisualCue.LOOK_STRAIGHT,
            metrics.feedbackText,
            0f,
            0,
            false,
            false,
            false
        )
        return
    }

    // 2. Track face ID switches: any switch resets liveness completely
    val tid = metrics.trackingId
    if (tid != null) {
        if (session.activeTrackingId == null) {
            session.activeTrackingId = tid
        } else if (session.activeTrackingId != tid) {
            session.clearPeerSessionTaint()
            session.activeTrackingId = tid
            session.livenessTracker.reset()
        }
    }

    // 3. FRONTAL MULTI-FRAME OWNER CHECK:
    // Only compare against the Owner profile on clean, frontal, open-eye frames (not while the head is
    // turned at a steep yaw angle in TURN_HEAD or eyes are closed in BLINK_EYES, where 3D perspective
    // foreshortening distorts landmark proportions).
    val isCleanFrontalPose = metrics.quality == FaceScanQuality.GOOD &&
        metrics.signature != null &&
        abs(metrics.yawAngle) <= 13.5f &&
        abs(metrics.pitchAngle) <= 15f &&
        session.livenessTracker.step != LivenessStep.TURN_HEAD &&
        session.livenessTracker.step != LivenessStep.BLINK_EYES

    if (isCleanFrontalPose && metrics.signature != null) {
        val frameCheck = FaceBiometricEngine.compareToOwnerProfile(ownerProfile, metrics.signature)
        if (frameCheck.isOwnerFace) {
            session.ownerBlockedStreak++
            session.nonOwnerRecoveryStreak = 0
            if (frameCheck.maxCombinedSimilarity > session.maxOwnerSimilarityInSession) {
                session.maxOwnerSimilarityInSession = frameCheck.maxCombinedSimilarity
            }
            if (session.ownerBlockedStreak >= 2) {
                session.ownerTaintedInCurrentSession = true
            }
        } else {
            session.ownerBlockedStreak = (session.ownerBlockedStreak - 1).coerceAtLeast(0)
            session.nonOwnerRecoveryStreak++
            // If the Owner briefly held the phone before handing it to a friend, automatically recover
            // once 3 consecutive clean frontal frames of a different person are seen!
            if (session.ownerTaintedInCurrentSession && session.nonOwnerRecoveryStreak >= 3) {
                session.clearPeerSessionTaint()
                session.activeTrackingId = tid
                session.livenessTracker.reset()
            }
            if (!session.ownerTaintedInCurrentSession) {
                if (session.peerSessionSignatures.size < 10) {
                    session.peerSessionSignatures.add(metrics.signature)
                }
                if (session.livenessTracker.step == LivenessStep.ALIGN_FACE ||
                    session.livenessTracker.step == LivenessStep.RETURN_CENTER
                ) {
                    session.cleanNonOwnerPreTurnFrames++
                    if (session.preTurnPeerSignature == null) {
                        session.preTurnPeerSignature = metrics.signature
                    }
                }
            }
        }
    }

    // 4. Track consecutive occlusion frames:
    // - A single frame of motion blur during a rapid head turn pauses progress without wiping the turn,
    // - 2+ consecutive occluded frames (e.g. placing a finger or hand on the face mid-scan) immediately resets liveness!
    if (metrics.quality == FaceScanQuality.FACE_OCCLUDED) {
        session.consecutiveOcclusionFrames++
        session.differentPersonConsecutiveFrames = 0
        session.lastPeerSignature = null
        if (session.consecutiveOcclusionFrames >= 2 &&
            session.livenessTracker.step != LivenessStep.ALIGN_FACE
        ) {
            session.midScanOcclusionCount++
            session.livenessTracker.reset()
            val now = System.currentTimeMillis()
            if (now - session.lastRejectNotifyMs > 1200L) {
                session.lastRejectNotifyMs = now
                onHaptic(HapticFeedbackType.LongPress)
            }
            onUpdateUi(
                FaceVisualCue.REMOVE_OBSTRUCTION,
                "Keep full face clear",
                0.10f,
                0,
                false,
                true,
                false
            )
            return
        }
    } else if (metrics.quality == FaceScanQuality.GOOD) {
        session.consecutiveOcclusionFrames = 0
    }

    // 5. If this tracking session has been confirmed as the Owner across consecutive frontal frames, block!
    if (session.ownerTaintedInCurrentSession) {
        session.differentPersonConsecutiveFrames = 0
        session.lastPeerSignature = null
        session.livenessTracker.reset()
        val now = System.currentTimeMillis()
        if (now - session.lastRejectNotifyMs > 1500L) {
            session.lastRejectNotifyMs = now
            onHaptic(HapticFeedbackType.LongPress)
            onOwnerRejected()
        }
        onUpdateUi(
            FaceVisualCue.OWNER_BLOCKED,
            "Owner Face Blocked",
            0.15f,
            0,
            false,
            true,
            false
        )
        return
    }

    val livenessUpdate = session.livenessTracker.processFrame(metrics)
    if (livenessUpdate.wasResetDueToSwap || livenessUpdate.spoofWarning) {
        session.differentPersonConsecutiveFrames = 0
        session.lastPeerSignature = null
        val now = System.currentTimeMillis()
        if (now - session.lastRejectNotifyMs > 1200L) {
            session.lastRejectNotifyMs = now
            onHaptic(HapticFeedbackType.LongPress)
        }
        val cue = if (metrics.quality == FaceScanQuality.FACE_OCCLUDED) {
            FaceVisualCue.REMOVE_OBSTRUCTION
        } else {
            FaceVisualCue.LOOK_STRAIGHT
        }
        onUpdateUi(
            cue,
            livenessUpdate.instruction,
            livenessUpdate.progress,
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
            LivenessStep.ALIGN_FACE, LivenessStep.BLINK_EYES -> 0
            LivenessStep.TURN_HEAD, LivenessStep.RETURN_CENTER -> 1
            else -> 2
        }
        val cue = when (livenessUpdate.step) {
            LivenessStep.BLINK_EYES -> FaceVisualCue.BLINK_EYES
            LivenessStep.TURN_HEAD ->
                if (session.livenessTracker.challenge == LivenessChallengeType.TURN_LEFT) {
                    FaceVisualCue.TURN_LEFT
                } else {
                    FaceVisualCue.TURN_RIGHT
                }
            else -> FaceVisualCue.LOOK_STRAIGHT
        }
        onUpdateUi(
            cue,
            livenessUpdate.instruction,
            livenessUpdate.progress,
            stepIdx,
            livenessUpdate.step == LivenessStep.BLINK_EYES || livenessUpdate.step == LivenessStep.TURN_HEAD,
            false,
            false
        )
        return
    }

    if (metrics.quality != FaceScanQuality.GOOD || metrics.signature == null) {
        session.differentPersonConsecutiveFrames = 0
        session.lastPeerSignature = null
        val cue = if (metrics.quality == FaceScanQuality.FACE_OCCLUDED) {
            FaceVisualCue.REMOVE_OBSTRUCTION
        } else {
            FaceVisualCue.LOOK_STRAIGHT
        }
        onUpdateUi(
            cue,
            metrics.feedbackText,
            0.84f,
            2,
            false,
            metrics.quality == FaceScanQuality.FACE_OCCLUDED,
            false
        )
        return
    }

    val comparison = FaceBiometricEngine.compareToOwnerProfile(ownerProfile, metrics.signature)
    // Deep Multi-Frame Check: Aggregate all collected frontal frames using outlier-rejected centroid fusion
    val averagedCheckIsOwner = if (session.peerSessionSignatures.isNotEmpty()) {
        FaceBiometricEngine.compareFramesToOwnerProfile(
            ownerProfile,
            session.peerSessionSignatures + listOf(metrics.signature)
        ).isOwnerFace
    } else {
        false
    }

    val isOwnerConfirmed = (comparison.isOwnerFace && averagedCheckIsOwner) ||
        (comparison.isOwnerFace && session.ownerBlockedStreak >= 2) ||
        (averagedCheckIsOwner && comparison.maxCombinedSimilarity >= 0.65f) ||
        session.ownerTaintedInCurrentSession

    if (isOwnerConfirmed) {
        session.ownerTaintedInCurrentSession = true
        session.differentPersonConsecutiveFrames = 0
        session.lastPeerSignature = null
        session.livenessTracker.reset()
        val now = System.currentTimeMillis()
        if (now - session.lastRejectNotifyMs > 1500L) {
            session.lastRejectNotifyMs = now
            onHaptic(HapticFeedbackType.LongPress)
            onOwnerRejected()
        }
        onUpdateUi(
            FaceVisualCue.OWNER_BLOCKED,
            "Owner Face Blocked",
            0.15f,
            0,
            false,
            true,
            false
        )
    } else {
        session.ownerBlockedStreak = 0
        val prevSig = session.lastPeerSignature
        val isStableWithPrev = if (prevSig != null && prevSig.size == metrics.signature.size) {
            var dot = 0f
            for (i in metrics.signature.indices) {
                dot += prevSig[i] * metrics.signature[i]
            }
            dot >= 0.42f
        } else {
            true
        }

        val preTurnSig = session.preTurnPeerSignature
        val isConsistentWithPreTurn = if (preTurnSig != null && preTurnSig.size == metrics.signature.size) {
            var dot = 0f
            for (i in metrics.signature.indices) {
                dot += preTurnSig[i] * metrics.signature[i]
            }
            dot >= 0.32f
        } else {
            true
        }

        session.lastPeerSignature = metrics.signature

        if (comparison.isVerifiedDifferentPerson &&
            isStableWithPrev &&
            isConsistentWithPreTurn &&
            session.cleanNonOwnerPreTurnFrames >= 1
        ) {
            session.differentPersonConsecutiveFrames++
            val progress = 0.86f + (session.differentPersonConsecutiveFrames / 2f).coerceIn(0f, 1f) * 0.14f
            if (session.differentPersonConsecutiveFrames >= 2) {
                session.isCompleted.set(true)
                onHaptic(HapticFeedbackType.LongPress)
                onUpdateUi(
                    FaceVisualCue.VERIFIED,
                    "Different Person Verified",
                    1f,
                    2,
                    false,
                    false,
                    true
                )
                onVerified()
            } else {
                onUpdateUi(
                    FaceVisualCue.LOOK_STRAIGHT,
                    "Hold Still",
                    progress,
                    2,
                    false,
                    false,
                    false
                )
            }
        } else {
            session.differentPersonConsecutiveFrames = 0
            onUpdateUi(
                FaceVisualCue.LOOK_STRAIGHT,
                "Look Straight",
                0.84f,
                2,
                false,
                false,
                false
            )
        }
    }
}
