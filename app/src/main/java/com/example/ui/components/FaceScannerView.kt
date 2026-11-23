package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.face.FaceBiometricEngine
import com.example.face.FaceScanQuality
import com.example.ui.theme.CoralFocus
import com.example.ui.theme.DeepIndigoSurface
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.PearlInk
import com.example.ui.theme.RoyalViolet
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

enum class FaceScanMode {
    ENROLL_OWNER,
    VERIFY_DIFFERENT_PERSON
}

/**
 * Live CameraX + ML Kit Face Scanner used for both:
 * 1) Owner face enrollment during strict onboarding
 * 2) Peer face verification during Emergency Unlock (strictly rejecting the enrolled Owner face)
 */
@Composable
fun FaceScannerView(
    mode: FaceScanMode,
    ownerSignature: FloatArray?,
    onOwnerEnrolled: (FloatArray) -> Unit = {},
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
                "Center your face to enroll Owner Lock"
            } else {
                "Ask another person to look at the camera"
            }
        )
    }
    var scanProgress by remember(mode) { mutableFloatStateOf(0f) }
    var isOwnerRejectedState by remember(mode) { mutableStateOf(false) }
    var isSuccessState by remember(mode) { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val animatedProgress by animateFloatAsState(targetValue = scanProgress, label = "face_progress")
    val ringColor by animateColorAsState(
        targetValue = when {
            isSuccessState -> EmeraldShield
            isOwnerRejectedState -> CoralFocus
            scanProgress > 0f -> RoyalViolet
            else -> Color.White.copy(alpha = 0.35f)
        },
        label = "ring_color"
    )

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val faceDetector = remember {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .setMinFaceSize(0.20f)
            .build()
        FaceDetection.getClient(options)
    }

    val isProcessing = remember { AtomicBoolean(false) }
    val isCompleted = remember(mode) { AtomicBoolean(false) }
    val collectedSamples = remember(mode) { mutableListOf<FloatArray>() }
    var lastRejectNotifyMs = remember(mode) { 0L }
    var differentPersonConsecutiveFrames = remember(mode) { 0 }

    DisposableEffect(Unit) {
        onDispose {
            try {
                faceDetector.close()
                analysisExecutor.shutdown()
            } catch (_: Exception) {
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .aspectRatio(0.82f)
                .clip(RoundedCornerShape(32.dp))
                .background(DeepIndigoSurface)
                .border(1.5.dp, ringColor.copy(alpha = 0.65f), RoundedCornerShape(32.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (cameraError != null) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.FaceRetouchingNatural,
                        contentDescription = null,
                        tint = CoralFocus,
                        modifier = Modifier.size(48.dp)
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
                                try {
                                    val cameraProvider = cameraProviderFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }

                                    val analysis = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()

                                    analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                        if (isCompleted.get() || !isProcessing.compareAndSet(false, true)) {
                                            imageProxy.close()
                                            return@setAnalyzer
                                        }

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
                                            isProcessing.set(false)
                                            return@setAnalyzer
                                        }

                                        imageProxy.close()
                                        val inputImage = InputImage.fromBitmap(rotatedBitmap, 0)

                                        faceDetector.process(inputImage)
                                            .addOnSuccessListener { faces ->
                                                val result = FaceBiometricEngine.analyzeFrame(faces, rotatedBitmap)
                                                rotatedBitmap.recycle()

                                                ContextCompat.getMainExecutor(ctx).execute {
                                                    if (isCompleted.get()) return@execute

                                                    if (result.quality != FaceScanQuality.GOOD || result.signature == null) {
                                                        isOwnerRejectedState = false
                                                        differentPersonConsecutiveFrames = 0
                                                        if (mode == FaceScanMode.ENROLL_OWNER && collectedSamples.isNotEmpty()) {
                                                            scanProgress = (collectedSamples.size / 5f).coerceIn(0f, 1f)
                                                        } else {
                                                            scanProgress = 0f
                                                        }
                                                        statusText = result.feedbackText
                                                        return@execute
                                                    }

                                                    when (mode) {
                                                        FaceScanMode.ENROLL_OWNER -> {
                                                            collectedSamples.add(result.signature)
                                                            val requiredSamples = 5
                                                            scanProgress = (collectedSamples.size.toFloat() / requiredSamples).coerceIn(0f, 1f)
                                                            statusText = "Capturing Owner Face (${collectedSamples.size}/$requiredSamples)..."
                                                            if (collectedSamples.size >= requiredSamples) {
                                                                isCompleted.set(true)
                                                                isSuccessState = true
                                                                statusText = "Owner Face Enrolled"
                                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                val avg = FaceBiometricEngine.averageSignatures(collectedSamples)
                                                                onOwnerEnrolled(avg)
                                                            }
                                                        }

                                                        FaceScanMode.VERIFY_DIFFERENT_PERSON -> {
                                                            val owner = ownerSignature
                                                            if (owner == null) {
                                                                statusText = "Owner face not enrolled"
                                                                return@execute
                                                            }
                                                            val comparison = FaceBiometricEngine.compareToOwner(owner, result.signature)
                                                            if (comparison.isOwnerFace) {
                                                                isOwnerRejectedState = true
                                                                differentPersonConsecutiveFrames = 0
                                                                scanProgress = 0f
                                                                statusText = "Owner face blocked! Ask someone else to scan."
                                                                val now = System.currentTimeMillis()
                                                                if (now - lastRejectNotifyMs > 1800L) {
                                                                    lastRejectNotifyMs = now
                                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                    onOwnerFaceRejected()
                                                                }
                                                            } else if (comparison.isVerifiedDifferentPerson) {
                                                                isOwnerRejectedState = false
                                                                differentPersonConsecutiveFrames++
                                                                val requiredFrames = 4
                                                                scanProgress = (differentPersonConsecutiveFrames.toFloat() / requiredFrames).coerceIn(0f, 1f)
                                                                statusText = "Verifying different person ($differentPersonConsecutiveFrames/$requiredFrames)..."
                                                                if (differentPersonConsecutiveFrames >= requiredFrames) {
                                                                    isCompleted.set(true)
                                                                    isSuccessState = true
                                                                    statusText = "Other person verified"
                                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                    onDifferentPersonVerified()
                                                                }
                                                            } else {
                                                                isOwnerRejectedState = true
                                                                differentPersonConsecutiveFrames = 0
                                                                scanProgress = 0f
                                                                statusText = "Too similar to Owner — need another person's face"
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            .addOnFailureListener {
                                                rotatedBitmap.recycle()
                                            }
                                            .addOnCompleteListener {
                                                isProcessing.set(false)
                                            }
                                    }

                                    val selector = if (cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                                        CameraSelector.DEFAULT_FRONT_CAMERA
                                    } else {
                                        CameraSelector.DEFAULT_BACK_CAMERA
                                    }

                                    cameraProvider.unbindAll()
                                    cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                                } catch (e: Exception) {
                                    cameraError = "Unable to start front camera: ${e.localizedMessage ?: "Permission or hardware unavailable"}"
                                }
                            },
                            ContextCompat.getMainExecutor(ctx)
                        )
                        previewView
                    }
                )

                // Biometric oval guide & scanning progress arc
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val ovalW = size.width * 0.68f
                    val ovalH = size.height * 0.66f
                    val left = (size.width - ovalW) / 2f
                    val top = (size.height - ovalH) / 2f

                    // Subtle corner frame oval
                    drawOval(
                        color = ringColor.copy(alpha = 0.35f),
                        topLeft = Offset(left, top),
                        size = Size(ovalW, ovalH),
                        style = Stroke(width = 3.dp.toPx())
                    )

                    // Live scan completion sweep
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

            // Bottom floating biometric status pill inside camera viewport
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(14.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xD90A0917))
                    .border(1.dp, ringColor.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = when {
                        isSuccessState -> Icons.Default.CheckCircle
                        isOwnerRejectedState -> Icons.Default.Block
                        else -> Icons.Default.FaceRetouchingNatural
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
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
