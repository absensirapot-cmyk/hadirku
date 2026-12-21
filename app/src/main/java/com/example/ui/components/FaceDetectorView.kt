package com.example.ui.components

import android.util.Log
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.FaceTelemetry
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.Executors
import kotlin.math.abs

@OptIn(ExperimentalGetImage::class)
@Composable
fun FaceDetectorView(
    telemetry: FaceTelemetry,
    onTelemetryChanged: (FaceTelemetry) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentCallback by rememberUpdatedState(onTelemetryChanged)
    var cameraError by remember { mutableStateOf<String?>(null) }

    val executor = remember { Executors.newSingleThreadExecutor() }
    val detector = remember {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .setMinFaceSize(0.2f)
            .build()
        FaceDetection.getClient(options)
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                detector.close()
            } catch (_: Exception) {
            }
            executor.shutdown()
        }
    }

    val ovalColor by animateColorAsState(
        targetValue = when {
            telemetry.readyToVerify -> Color(0xFF4ADE80)
            telemetry.faceDetected -> MaterialTheme.colorScheme.secondaryContainer
            else -> Color.White.copy(alpha = 0.78f)
        },
        label = "faceOvalColor"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    val future = ProcessCameraProvider.getInstance(ctx)
                    future.addListener({
                        try {
                            val provider = future.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = surfaceProvider
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also { imageAnalysis ->
                                    imageAnalysis.setAnalyzer(executor) { imageProxy ->
                                        val mediaImage = imageProxy.image
                                        if (mediaImage != null) {
                                            val input = InputImage.fromMediaImage(
                                                mediaImage,
                                                imageProxy.imageInfo.rotationDegrees
                                            )
                                            detector.process(input)
                                                .addOnSuccessListener { faces ->
                                                    val face = faces.firstOrNull()
                                                    if (face == null) {
                                                        currentCallback(FaceTelemetry())
                                                    } else {
                                                        val leftEye = face.leftEyeOpenProbability ?: 1f
                                                        val rightEye = face.rightEyeOpenProbability ?: 1f
                                                        val smile = face.smilingProbability ?: 0f
                                                        val eyesOpen = leftEye > 0.45f && rightEye > 0.45f
                                                        val straight = abs(face.headEulerAngleY) < 18f &&
                                                            abs(face.headEulerAngleZ) < 15f
                                                        val smiling = smile > 0.55f
                                                        val ready = faces.size == 1 && eyesOpen && straight
                                                        currentCallback(
                                                            FaceTelemetry(
                                                                faceDetected = true,
                                                                faceCount = faces.size,
                                                                eyesOpen = eyesOpen,
                                                                smiling = smiling,
                                                                headStraight = straight,
                                                                smileProbability = smile,
                                                                readyToVerify = ready
                                                            )
                                                        )
                                                    }
                                                }
                                                .addOnFailureListener { e ->
                                                    Log.w("FaceDetector", "Face detection failed: ${e.message}")
                                                }
                                                .addOnCompleteListener {
                                                    imageProxy.close()
                                                }
                                        } else {
                                            imageProxy.close()
                                        }
                                    }
                                }

                            val selector = if (provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                                CameraSelector.DEFAULT_FRONT_CAMERA
                            } else {
                                CameraSelector.DEFAULT_BACK_CAMERA
                            }
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                            cameraError = null
                        } catch (e: Exception) {
                            Log.w("FaceDetector", "Camera bind failed: ${e.message}")
                            cameraError = "Kamera depan tidak tersedia."
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Face oval guide frame
        Canvas(modifier = Modifier.fillMaxSize()) {
            val ovalW = size.width * 0.56f
            val ovalH = size.height * 0.62f
            val left = (size.width - ovalW) / 2f
            val top = (size.height - ovalH) / 2f - 10.dp.toPx()

            drawOval(
                color = ovalColor,
                topLeft = Offset(left, top),
                size = Size(ovalW, ovalH),
                style = Stroke(
                    width = 3.5.dp.toPx(),
                    pathEffect = if (telemetry.readyToVerify) null else PathEffect.dashPathEffect(floatArrayOf(18f, 12f))
                )
            )
        }

        // Top live instruction pill
        Surface(
            color = Color.Black.copy(alpha = 0.6f),
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
        ) {
            Text(
                text = when {
                    cameraError != null -> cameraError!!
                    telemetry.faceCount > 1 -> "Pastikan hanya 1 wajah di frame"
                    telemetry.readyToVerify -> "Wajah siap diverifikasi"
                    telemetry.faceDetected -> "Hadap lurus & buka mata"
                    else -> "Posisikan wajah di dalam oval"
                },
                color = if (telemetry.readyToVerify) Color(0xFF86EFAC) else Color.White,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }

        // Bottom live telemetry chips
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth()
            ) {
                FaceChip("Wajah", Icons.Rounded.Face, telemetry.faceDetected)
                FaceChip("Mata", Icons.Rounded.Visibility, telemetry.eyesOpen)
                FaceChip("Senyum", Icons.Rounded.SentimentSatisfied, telemetry.smiling)
            }
        }
    }
}

@Composable
private fun FaceChip(label: String, icon: ImageVector, ok: Boolean) {
    Surface(
        color = if (ok) Color(0xCC15803D) else Color(0x99000000),
        shape = RoundedCornerShape(50)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        ) {
            Icon(
                imageVector = if (ok) Icons.Rounded.CheckCircle else icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
