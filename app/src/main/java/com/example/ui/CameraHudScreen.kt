package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.model.ArduinoConnectionMode
import com.example.model.ArduinoConnectionState
import com.example.model.DetectedObstacle
import com.example.model.ObstacleCategory
import com.example.ui.theme.CautionAmber
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.PureBlack
import com.example.ui.theme.SafeTeal
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TableViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.VisionUiState
import com.example.viewmodel.VisionViewModel
import com.example.vision.ObstacleAnalyzer
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun CameraHudScreen(
    uiState: VisionUiState,
    viewModel: VisionViewModel,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(uiState.statusBannerMessage) {
        if (uiState.statusBannerMessage != null) {
            kotlinx.coroutines.delay(2500L)
            viewModel.clearBannerMessage()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
    ) {
        if (hasCameraPermission) {
            LiveCameraFeed(
                viewModel = viewModel,
                modifier = Modifier.fillMaxSize()
            )
            ObstacleOverlayCanvas(
                obstacles = uiState.detectedObstacles,
                frameWidth = uiState.frameWidth,
                frameHeight = uiState.frameHeight,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            CameraPermissionPrompt(
                permissionDeniedPreviously = permissionRequestedOnce,
                onRequestPermission = {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp)
            )
        }

        // Top gradient scrim for high-contrast HUD readability
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            SlateBackground.copy(alpha = 0.88f),
                            SlateBackground.copy(alpha = 0.40f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Bottom gradient scrim for assistive dock readability
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            SlateBackground.copy(alpha = 0.65f),
                            SlateBackground.copy(alpha = 0.94f)
                        )
                    )
                )
        )

        // Top HUD Header
        TopHudBar(
            uiState = uiState,
            onOpenSettings = onOpenSettings,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        )

        // Bottom Assistive Status & Quick Actions Dock
        BottomAssistiveDock(
            uiState = uiState,
            onToggleMute = { viewModel.toggleVoiceMuted() },
            onTestBuzzer = { viewModel.testBuzzer() },
            onOpenSettings = onOpenSettings,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp)
        )
    }
}

@Composable
private fun LiveCameraFeed(
    viewModel: VisionViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val obstacleAnalyzer = remember {
        ObstacleAnalyzer(
            settingsProvider = { viewModel.currentSettings() },
            onResult = { result -> viewModel.onFrameAnalyzed(result) }
        )
    }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            try {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { analysis ->
                        analysis.setAnalyzer(analysisExecutor, obstacleAnalyzer)
                    }

                val selector = if (cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                    CameraSelector.DEFAULT_BACK_CAMERA
                } else {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }

                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    imageAnalysis
                )
            } catch (e: Exception) {
                Log.e("CameraHudScreen", "CameraX bind failed", e)
            }
        }
        cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))

        onDispose {
            try {
                cameraProviderFuture.get().unbindAll()
            } catch (_: Exception) {
            }
            obstacleAnalyzer.close()
            analysisExecutor.shutdown()
        }
    }

    val cdCamera = stringResource(R.string.cd_camera_preview)
    AndroidView(
        factory = { previewView },
        modifier = modifier
            .testTag("camera_preview_view")
            .semantics { contentDescription = cdCamera }
    )
}

@Composable
private fun ObstacleOverlayCanvas(
    obstacles: List<DetectedObstacle>,
    frameWidth: Int,
    frameHeight: Int,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier.testTag("obstacle_overlay_canvas")) {
        if (frameWidth <= 0 || frameHeight <= 0 || obstacles.isEmpty()) return@Canvas

        // Match PreviewView.ScaleType.FILL_CENTER scaling
        val scale = max(size.width / frameWidth.toFloat(), size.height / frameHeight.toFloat())
        val scaledW = frameWidth.toFloat() * scale
        val scaledH = frameHeight.toFloat() * scale
        val offsetX = (size.width - scaledW) / 2f
        val offsetY = (size.height - scaledH) / 2f

        for (obstacle in obstacles) {
            val left = offsetX + obstacle.normLeft * scaledW
            val top = offsetY + obstacle.normTop * scaledH
            val right = offsetX + obstacle.normRight * scaledW
            val bottom = offsetY + obstacle.normBottom * scaledH

            val boxW = (right - left).coerceAtLeast(16f)
            val boxH = (bottom - top).coerceAtLeast(16f)

            val boxColor = when {
                obstacle.isInDangerZone && obstacle.isFilterEnabled -> DangerCoral
                !obstacle.isFilterEnabled -> TextSecondary.copy(alpha = 0.55f)
                obstacle.category == ObstacleCategory.PERSON -> ElectricCyan
                obstacle.category == ObstacleCategory.CHAIR -> CautionAmber
                obstacle.category == ObstacleCategory.TABLE -> TableViolet
                else -> SafeTeal
            }

            // Subtle translucent fill
            drawRoundRect(
                color = boxColor.copy(alpha = if (obstacle.isInDangerZone) 0.16f else 0.08f),
                topLeft = Offset(left, top),
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(14f, 14f)
            )

            // Crisp outer frame
            val strokePx = if (obstacle.isInDangerZone) 3.5.dp.toPx() else 2.dp.toPx()
            drawRoundRect(
                color = boxColor,
                topLeft = Offset(left, top),
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(14f, 14f),
                style = Stroke(width = strokePx)
            )

            // Corner tactical brackets for high visibility
            val bracketLen = (minOf(boxW, boxH) * 0.22f).coerceIn(18f, 44f)
            val bracketStroke = (strokePx * 1.5f)
            // Top-left
            drawLine(boxColor, Offset(left, top), Offset(left + bracketLen, top), bracketStroke)
            drawLine(boxColor, Offset(left, top), Offset(left, top + bracketLen), bracketStroke)
            // Top-right
            drawLine(boxColor, Offset(right, top), Offset(right - bracketLen, top), bracketStroke)
            drawLine(boxColor, Offset(right, top), Offset(right, top + bracketLen), bracketStroke)
            // Bottom-left
            drawLine(boxColor, Offset(left, bottom), Offset(left + bracketLen, bottom), bracketStroke)
            drawLine(boxColor, Offset(left, bottom), Offset(left, bottom - bracketLen), bracketStroke)
            // Bottom-right
            drawLine(boxColor, Offset(right, bottom), Offset(right - bracketLen, bottom), bracketStroke)
            drawLine(boxColor, Offset(right, bottom), Offset(right, bottom - bracketLen), bracketStroke)

            // Confidence & category badge above bounding box
            val confPct = (obstacle.confidence * 100f).roundToInt().coerceIn(1, 99)
            val badgePrefix = if (obstacle.isInDangerZone && obstacle.isFilterEnabled) "⚠ " else ""
            val labelText = "$badgePrefix${obstacle.category.englishLabel.uppercase()} • $confPct%"

            val measured = textMeasurer.measure(
                text = labelText,
                style = TextStyle(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = PureBlack
                )
            )

            val padH = 10.dp.toPx()
            val padV = 4.dp.toPx()
            val pillW = measured.size.width + padH * 2
            val pillH = measured.size.height + padV * 2
            val pillX = left.coerceIn(8f, (size.width - pillW - 8f).coerceAtLeast(8f))
            val pillY = (top - pillH - 6f).let { candidate ->
                if (candidate < 80f) (top + 8f) else candidate
            }

            drawRoundRect(
                color = boxColor,
                topLeft = Offset(pillX, pillY),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(10f, 10f)
            )
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(pillX + padH, pillY + padV)
            )
        }
    }
}

@Composable
private fun TopHudBar(
    uiState: VisionUiState,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "hud_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            // VISION-AI Brand & Live Scan Pill
            Surface(
                color = SlateSurface.copy(alpha = 0.90f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(ElectricCyan.copy(alpha = pulseAlpha))
                    )
                    Text(
                        text = "VISION-AI",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = TextPrimary
                    )
                    Surface(
                        color = ElectricCyan.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = uiState.settings.language.nativeName,
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Arduino Connection Status Pill (tappable -> opens Settings)
            val (arduinoLabel, arduinoColor, arduinoIcon) = when (val st = uiState.arduinoState) {
                is ArduinoConnectionState.Connected -> {
                    val icon = if (st.mode == ArduinoConnectionMode.USB_OTG) {
                        Icons.Filled.Usb
                    } else {
                        Icons.Filled.BluetoothConnected
                    }
                    Triple("Arduino: ${st.deviceName}", SafeTeal, icon)
                }
                is ArduinoConnectionState.Connecting ->
                    Triple("Connecting ${st.deviceName}…", CautionAmber, Icons.Filled.BluetoothConnected)
                is ArduinoConnectionState.Error ->
                    Triple("Arduino Error • Tap to fix", DangerCoral, Icons.Filled.BluetoothDisabled)
                is ArduinoConnectionState.Disconnected ->
                    Triple("Arduino Offline • Tap to pair", TextSecondary, Icons.Filled.BluetoothDisabled)
            }

            Surface(
                color = SlateSurface.copy(alpha = 0.86f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, arduinoColor.copy(alpha = 0.5f)),
                modifier = Modifier
                    .testTag("arduino_status_pill")
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenSettings)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = arduinoIcon,
                        contentDescription = null,
                        tint = arduinoColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = arduinoLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = arduinoColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Large Top-Right Settings Gear Icon (Accessible >= 56.dp target)
        val settingsCd = stringResource(R.string.cd_settings_button)
        IconButton(
            onClick = onOpenSettings,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = SlateSurface.copy(alpha = 0.92f),
                contentColor = ElectricCyan
            ),
            modifier = Modifier
                .size(58.dp)
                .border(1.5.dp, ElectricCyan.copy(alpha = 0.7f), CircleShape)
                .testTag("settings_button")
                .semantics { contentDescription = settingsCd }
        ) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = settingsCd,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
private fun BottomAssistiveDock(
    uiState: VisionUiState,
    onToggleMute: () -> Unit,
    onTestBuzzer: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val danger = uiState.primaryDangerObstacle
    val isBuzzerActive = uiState.lastSignalSent == '1' || uiState.isBuzzerTesting

    val statusBorderColor by animateColorAsState(
        targetValue = when {
            danger != null -> DangerCoral
            uiState.isBuzzerTesting -> CautionAmber
            else -> SafeTeal.copy(alpha = 0.7f)
        },
        label = "status_border"
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Optional transient banner message (e.g., Buzzer test status)
        uiState.statusBannerMessage?.let { banner ->
            Surface(
                color = SlateSurface.copy(alpha = 0.96f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ElectricCyan)
            ) {
                Text(
                    text = banner,
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricCyan,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    textAlign = TextAlign.Center
                )
            }
        }

        // Main Obstacle Status Card
        Surface(
            color = SlateSurface.copy(alpha = 0.93f),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(2.dp, statusBorderColor),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (danger != null) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = if (danger != null) DangerCoral else SafeTeal,
                            modifier = Modifier.size(32.dp)
                        )
                        Column {
                            Text(
                                text = if (danger != null) {
                                    danger.category.alertPhrase(uiState.settings.language)
                                } else {
                                    uiState.settings.language.pathClearText
                                },
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (danger != null) DangerCoral else SafeTeal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (danger != null) {
                                    val conf = (danger.confidence * 100).roundToInt()
                                    val cov = (danger.frameCoverage * 100).roundToInt()
                                    "${danger.category.englishLabel} ($conf%) • Frame $cov%"
                                } else {
                                    val count = uiState.detectedObstacles.size
                                    if (count > 0) {
                                        "$count object(s) beyond ${uiState.settings.thresholdPercent}% alert range"
                                    } else {
                                        "On-device vision active • Threshold ≥${uiState.settings.thresholdPercent}%"
                                    }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Arduino Pin 8 Signal Telemetry Badge
                    Surface(
                        color = if (isBuzzerActive) DangerCoral.copy(alpha = 0.22f) else SlateBackground,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isBuzzerActive) DangerCoral else SlateOutline
                        )
                    ) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "TX '${uiState.lastSignalSent}'",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isBuzzerActive) DangerCoral else SafeTeal
                            )
                            Text(
                                text = "${uiState.inferenceTimeMs}ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Quick Accessible Action Buttons (Voice Mute & Test Buzzer)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val isMuted = uiState.settings.voiceMuted
            OutlinedButton(
                onClick = onToggleMute,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.5.dp,
                    if (isMuted) CautionAmber else ElectricCyan
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SlateSurface.copy(alpha = 0.92f),
                    contentColor = if (isMuted) CautionAmber else ElectricCyan
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp)
                    .testTag("voice_mute_button")
            ) {
                Icon(
                    imageVector = if (isMuted) {
                        Icons.AutoMirrored.Filled.VolumeOff
                    } else {
                        Icons.AutoMirrored.Filled.VolumeUp
                    },
                    contentDescription = stringResource(R.string.cd_voice_toggle),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isMuted) {
                        stringResource(R.string.status_voice_muted)
                    } else {
                        stringResource(R.string.status_voice_active)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }

            Button(
                onClick = onTestBuzzer,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.isBuzzerTesting) CautionAmber else ElectricCyan,
                    contentColor = PureBlack
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp)
                    .testTag("test_buzzer_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = stringResource(R.string.cd_test_buzzer),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (uiState.isBuzzerTesting) "Pin 8 HIGH" else stringResource(R.string.action_test_buzzer),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CameraPermissionPrompt(
    permissionDeniedPreviously: Boolean,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            color = ElectricCyan.copy(alpha = 0.14f),
            shape = CircleShape,
            border = BorderStroke(2.dp, ElectricCyan),
            modifier = Modifier.size(96.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.CameraAlt,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(48.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.camera_permission_title),
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = if (permissionDeniedPreviously) {
                stringResource(R.string.camera_permission_denied_hint)
            } else {
                stringResource(R.string.camera_permission_body)
            },
            style = MaterialTheme.typography.bodyLarge,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 420.dp)
        )
        Spacer(modifier = Modifier.height(28.dp))
        Button(
            onClick = onRequestPermission,
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ElectricCyan,
                contentColor = PureBlack
            ),
            modifier = Modifier
                .widthIn(min = 240.dp, max = 360.dp)
                .height(60.dp)
                .testTag("enable_camera_button")
        ) {
            Text(
                text = stringResource(R.string.camera_permission_button),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}
