package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.VeinVisionViewModel
import com.example.ui.components.Anatomy3DViewport
import com.example.ui.components.VeinOverlayCanvas
import com.example.ui.theme.BiometricCyan
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.InfraredEmerald
import com.example.ui.theme.SurgicalSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.vision.VeinVisionAnalyzer
import java.util.concurrent.Executors
import kotlin.math.roundToInt

@Composable
fun VrHeadsetScreen(
  viewModel: VeinVisionViewModel,
  onExitVr: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val tracking by viewModel.trackingState.collectAsStateWithLifecycle()
  val motion by viewModel.motionOrientation.collectAsStateWithLifecycle()
  val yawDeg by viewModel.yawDeg.collectAsStateWithLifecycle()
  val pitchDeg by viewModel.pitchDeg.collectAsStateWithLifecycle()
  val zoom by viewModel.zoom.collectAsStateWithLifecycle()
  val selectedVein by viewModel.selectedVein.collectAsStateWithLifecycle()

  var showCalibration by remember { mutableStateOf(false) }

  val hasCameraPermission = remember {
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
      PackageManager.PERMISSION_GRANTED
  }

  if (settings.vrPassthroughCamera && hasCameraPermission) {
    val executor = remember { Executors.newSingleThreadExecutor() }
    val analyzer = remember { VeinVisionAnalyzer { state -> viewModel.updateTracking(state) } }
    DisposableEffect(lifecycleOwner) {
      val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
      cameraProviderFuture.addListener(
        {
          val provider = cameraProviderFuture.get()
          val analysis =
            ImageAnalysis.Builder()
              .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
              .build()
              .also { it.setAnalyzer(executor, analyzer) }
          val selector =
            if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
              CameraSelector.DEFAULT_BACK_CAMERA
            } else {
              CameraSelector.DEFAULT_FRONT_CAMERA
            }
          runCatching {
            provider.unbindAll()
            provider.bindToLifecycle(lifecycleOwner, selector, analysis)
          }
        },
        ContextCompat.getMainExecutor(context),
      )
      onDispose {
        analyzer.close()
        executor.shutdown()
      }
    }
  }

  val ipdMm = 56 + (settings.vrIpdNormalized * 18f).roundToInt()
  val stereoParallaxPx = 6f + settings.vrIpdNormalized * 16f
  val stereoAngleDeg = 1.8f + settings.vrIpdNormalized * 3.2f

  val headYaw = if (settings.vrUseGyroscope && motion.isAvailable) yawDeg + motion.yawDeg else yawDeg
  val headPitch =
    if (settings.vrUseGyroscope && motion.isAvailable) (pitchDeg + motion.pitchDeg).coerceIn(-75f, 75f)
    else pitchDeg

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color.Black)
        .clickable { showCalibration = !showCalibration }
  ) {
    // Force LTR strictly for physical Left/Right VR Headset optics
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      Row(modifier = Modifier.fillMaxSize()) {
        VrEyeViewport(
          isLeftEye = true,
          useArPassthrough = settings.vrPassthroughCamera && hasCameraPermission,
          stereoParallaxPx = -stereoParallaxPx,
          stereoAngleDeg = -stereoAngleDeg,
          lensDistortion = settings.vrLensDistortion,
          headYaw = headYaw,
          headPitch = headPitch,
          zoom = zoom,
          tracking = tracking,
          settings = settings,
          selectedVeinId = selectedVein?.id,
          modifier = Modifier.weight(1f).fillMaxHeight(),
        )

        Box(
          modifier = Modifier.width(2.dp).fillMaxHeight().background(Color(0xFF1A2A38)),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier =
              Modifier.width(2.dp)
                .height(28.dp)
                .background(BiometricCyan.copy(alpha = 0.65f))
          )
        }

        VrEyeViewport(
          isLeftEye = false,
          useArPassthrough = settings.vrPassthroughCamera && hasCameraPermission,
          stereoParallaxPx = stereoParallaxPx,
          stereoAngleDeg = stereoAngleDeg,
          lensDistortion = settings.vrLensDistortion,
          headYaw = headYaw,
          headPitch = headPitch,
          zoom = zoom,
          tracking = tracking,
          settings = settings,
          selectedVeinId = selectedVein?.id,
          modifier = Modifier.weight(1f).fillMaxHeight(),
        )
      }
    }

    // Minimalist Compact Top VR Bar so lenses get maximum screen immersion
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .align(Alignment.TopCenter)
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(horizontal = 8.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier.minimumInteractiveComponentSize().testTag("vr_exit_btn"),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          onClick = onExitVr,
          shape = CircleShape,
          color = SurgicalSurface.copy(alpha = 0.78f),
          border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "خروج از حالت VR",
              tint = TextPrimary,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = "خروج",
              style = MaterialTheme.typography.labelMedium,
              color = TextPrimary,
            )
          }
        }
      }

      Surface(
        shape = RoundedCornerShape(12.dp),
        color = SurgicalSurface.copy(alpha = 0.72f),
      ) {
        Text(
          text = "VR • IPD ${ipdMm}mm",
          style = MaterialTheme.typography.labelSmall,
          color = BiometricCyan,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        HudCircleButton(
          icon = Icons.Rounded.Layers,
          contentDescription = "لایه ماهیچه",
          active = settings.showMuscleLayer,
          activeColor = Color(0xFFFF8A80),
          testTag = "vr_layers_btn",
          onClick = { viewModel.toggleMuscleLayer() },
        )
        HudCircleButton(
          icon = Icons.Rounded.Settings,
          contentDescription = "تنظیمات لنز VR",
          active = showCalibration,
          testTag = "vr_settings_toggle_btn",
          onClick = { showCalibration = !showCalibration },
        )
      }
    }

    // Compact Bottom VR Calibration Bar (toggled by tap or Settings icon)
    AnimatedVisibility(
      visible = showCalibration,
      modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = SurgicalSurface.copy(alpha = 0.90f),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            FilterChip(
              selected = settings.vrPassthroughCamera && hasCameraPermission,
              onClick = { viewModel.updateSettings { it.copy(vrPassthroughCamera = true) } },
              leadingIcon = {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(13.dp))
              },
              label = { Text("دوربین AR", style = MaterialTheme.typography.labelMedium) },
              modifier = Modifier.height(28.dp),
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = BiometricCyan.copy(alpha = 0.22f),
                  selectedLabelColor = BiometricCyan,
                ),
            )
            FilterChip(
              selected = !settings.vrPassthroughCamera || !hasCameraPermission,
              onClick = { viewModel.updateSettings { it.copy(vrPassthroughCamera = false) } },
              leadingIcon = {
                Icon(Icons.Rounded.ViewInAr, contentDescription = null, modifier = Modifier.size(13.dp))
              },
              label = { Text("سه‌بعدی ۳۶۰°", style = MaterialTheme.typography.labelMedium) },
              modifier = Modifier.height(28.dp),
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = InfraredEmerald.copy(alpha = 0.22f),
                  selectedLabelColor = InfraredEmerald,
                ),
            )
            FilterChip(
              selected = settings.vrUseGyroscope,
              onClick = {
                viewModel.updateSettings { it.copy(vrUseGyroscope = !it.vrUseGyroscope) }
              },
              label = { Text("ژیروسکوپ", style = MaterialTheme.typography.labelMedium) },
              modifier = Modifier.height(28.dp),
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = BiometricCyan.copy(alpha = 0.22f),
                  selectedLabelColor = BiometricCyan,
                ),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "فاصله لنز: ${ipdMm}mm",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
              )
              Slider(
                value = settings.vrIpdNormalized,
                onValueChange = { v -> viewModel.updateSettings { it.copy(vrIpdNormalized = v) } },
                modifier = Modifier.height(24.dp).testTag("vr_ipd_slider"),
                colors = SliderDefaults.colors(thumbColor = BiometricCyan, activeTrackColor = BiometricCyan),
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "تطبیق لنز: ${(settings.vrLensDistortion * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
              )
              Slider(
                value = settings.vrLensDistortion,
                onValueChange = { v -> viewModel.updateSettings { it.copy(vrLensDistortion = v) } },
                modifier = Modifier.height(24.dp).testTag("vr_distortion_slider"),
                colors =
                  SliderDefaults.colors(
                    thumbColor = InfraredEmerald,
                    activeTrackColor = InfraredEmerald,
                  ),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun VrEyeViewport(
  isLeftEye: Boolean,
  useArPassthrough: Boolean,
  stereoParallaxPx: Float,
  stereoAngleDeg: Float,
  lensDistortion: Float,
  headYaw: Float,
  headPitch: Float,
  zoom: Float,
  tracking: com.example.vision.HandArmTrackingState,
  settings: com.example.model.SimulationSettings,
  selectedVeinId: String?,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier.clip(RoundedCornerShape(10.dp))) {
    if (useArPassthrough) {
      VeinOverlayCanvas(
        tracking = tracking,
        settings = settings.copy(showAnatomicalLabels = false),
        selectedVeinId = selectedVeinId,
        drawCameraBitmap = true,
        eyeParallaxOffsetPx = stereoParallaxPx,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Anatomy3DViewport(
        yawDeg = headYaw,
        pitchDeg = headPitch,
        zoom = zoom * 0.88f,
        settings = settings.copy(showAnatomicalLabels = false),
        selectedVeinId = selectedVeinId,
        eyeParallaxDeg = stereoAngleDeg,
        interactiveGestures = false,
        modifier = Modifier.fillMaxSize(),
      )
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
      val cx = size.width * 0.5f + (if (isLeftEye) 8f else -8f)
      val cy = size.height * 0.5f
      val lensRadius = minOf(size.width, size.height) * (0.48f - lensDistortion * 0.05f)

      drawRect(
        brush =
          Brush.radialGradient(
            0.0f to Color.Transparent,
            0.76f to Color.Transparent,
            0.94f to Color.Black.copy(alpha = (0.52f + lensDistortion * 0.42f).coerceIn(0.2f, 0.96f)),
            1.0f to Color.Black,
            center = Offset(cx, cy),
            radius = lensRadius * 1.25f,
          )
      )

      drawCircle(
        color = BiometricCyan.copy(alpha = 0.25f * lensDistortion),
        radius = lensRadius,
        center = Offset(cx, cy),
        style = Stroke(width = 1.8f),
      )

      drawCircle(
        color = Color.White.copy(alpha = 0.35f),
        radius = 2.5f,
        center = Offset(cx, cy),
      )
    }
  }
}
