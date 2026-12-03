package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.VeinSegment
import com.example.ui.VeinVisionViewModel
import com.example.ui.components.AiSupervisorSheet
import com.example.ui.components.ControlDeckPanel
import com.example.ui.components.GoogleMapsStyleLayerSheet
import com.example.ui.components.SyringeControlCard
import com.example.ui.components.VeinOverlayCanvas
import com.example.ui.components.VirtualSyringeCanvasOverlay
import com.example.ui.theme.BiometricCyan
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.ClinicalAmber
import com.example.ui.theme.InfraredEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurgicalSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.vision.VeinVisionAnalyzer
import java.util.concurrent.Executors
import kotlin.math.roundToInt

@Composable
fun ArCameraScreen(
  viewModel: VeinVisionViewModel,
  onNavigateTo3D: () -> Unit,
  onNavigateToVr: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val tracking by viewModel.trackingState.collectAsStateWithLifecycle()
  val syringeState by viewModel.syringeState.collectAsStateWithLifecycle()
  val selectedVein by viewModel.selectedVein.collectAsStateWithLifecycle()
  val aiUiState by viewModel.aiUiState.collectAsStateWithLifecycle()
  val isAudioMuted by viewModel.isAudioMuted.collectAsStateWithLifecycle()
  val ttsStatusLabel by viewModel.ttsStatusLabel.collectAsStateWithLifecycle()
  val motion by viewModel.motionOrientation.collectAsStateWithLifecycle()

  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasCameraPermission = granted
    }

  var showControlsSheet by remember { mutableStateOf(false) }
  var showMapsLayerSheet by remember { mutableStateOf(false) }
  var showAiSheet by remember { mutableStateOf(false) }
  var torchEnabled by remember { mutableStateOf(false) }
  var boundCamera by remember { mutableStateOf<Camera?>(null) }
  var viewportW by remember { mutableFloatStateOf(1080f) }
  var viewportH by remember { mutableFloatStateOf(1920f) }

  Box(modifier = modifier.fillMaxSize().background(ObsidianBg)) {
    if (!hasCameraPermission) {
      CameraPermissionGate(
        onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
        onExplore3D = onNavigateTo3D,
      )
    } else {
      // Live Rear Camera Feed + Real-Time ML Kit + OpenCV-Style Vein Simulation
      CameraXLivePreview(
        onAnalyzerUpdated = { state -> viewModel.updateTracking(state) },
        onCameraReady = { cam -> boundCamera = cam },
        modifier = Modifier.fillMaxSize(),
      )

      VeinOverlayCanvas(
        tracking = tracking,
        settings = settings,
        selectedVeinId = selectedVein?.id,
        onProjectedVeinsUpdated = { veins, sites ->
          viewModel.updateProjectedAr(veins, sites, viewportW, viewportH)
        },
        onVeinTapped = { vein -> viewModel.selectVein(vein) },
        modifier =
          Modifier.fillMaxSize().onSizeChanged { sz ->
            viewportW = sz.width.toFloat()
            viewportH = sz.height.toFloat()
          },
      )

      VirtualSyringeCanvasOverlay(
        syringeState = syringeState,
        onMoveNormalized = { nx, ny -> viewModel.updateSyringePosition(nx, ny, is3DContext = false) },
      )

      // Top HUD: AI Detection Status + Action Icons
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .align(Alignment.TopCenter)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          // Tracking & Deep Learning Status Pill
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = SurgicalSurface.copy(alpha = 0.86f),
            border =
              androidx.compose.foundation.BorderStroke(
                1.dp,
                if (tracking.isDetected) InfraredEmerald.copy(alpha = 0.55f) else BorderSubtle,
              ),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier.size(9.dp)
                    .clip(CircleShape)
                    .background(if (tracking.isDetected) InfraredEmerald else ClinicalAmber)
              )
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text(
                  text =
                    if (tracking.isDetected) {
                      "دست شناسایی شد (${(tracking.confidence * 100).roundToInt()}%)"
                    } else {
                      "دوربین پشتی آماده رگ‌یابی"
                    },
                  style = MaterialTheme.typography.labelLarge,
                  color = TextPrimary,
                )
                Text(
                  text = tracking.detectionSource,
                  style = MaterialTheme.typography.labelSmall,
                  color = BiometricCyan,
                )
              }
            }
          }

          // Top Right Quick Hardware, Audio & VR Actions
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HudCircleButton(
              icon = if (isAudioMuted) Icons.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
              contentDescription = "صدا و راهنمای صوتی",
              active = !isAudioMuted,
              activeColor = InfraredEmerald,
              testTag = "ar_audio_btn",
              onClick = { viewModel.toggleAudioMute() },
            )
            HudCircleButton(
              icon = if (torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
              contentDescription = "نور فلش دوربین",
              active = torchEnabled,
              testTag = "ar_torch_btn",
              onClick = {
                val next = !torchEnabled
                torchEnabled = next
                boundCamera?.cameraControl?.enableTorch(next)
              },
            )
            HudCircleButton(
              painter = painterResource(com.example.R.drawable.ic_vr_headset),
              contentDescription = "حالت عینک واقعیت مجازی",
              active = false,
              testTag = "ar_vr_shortcut_btn",
              onClick = onNavigateToVr,
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Vertical Quick-Tool Column (AI Supervisor, Google Maps Layers Icon, Virtual Syringe, Settings)
        Column(
          modifier = Modifier.align(Alignment.End),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          HudCircleButton(
            icon = Icons.Rounded.AutoAwesome,
            contentDescription = "ناظر هوشمند جمنای و اشکال‌زدایی",
            active = showAiSheet,
            activeColor = BiometricCyan,
            testTag = "ar_ai_btn",
            onClick = {
              showAiSheet = !showAiSheet
              if (showAiSheet) {
                showControlsSheet = false
                showMapsLayerSheet = false
              }
            },
          )
          HudCircleButton(
            icon = Icons.Rounded.Layers,
            contentDescription = "لایه‌ها و بخش‌های آناتومی دست",
            active = showMapsLayerSheet || settings.showMuscleLayer,
            activeColor = Color(0xFFFF8A80),
            testTag = "ar_layers_icon_btn",
            onClick = {
              showMapsLayerSheet = !showMapsLayerSheet
              if (showMapsLayerSheet) {
                showControlsSheet = false
                showAiSheet = false
              }
            },
          )
          HudCircleButton(
            icon = Icons.Rounded.Vaccines,
            contentDescription = "شبیه‌ساز سرنگ مجازی",
            active = syringeState.isEnabled,
            activeColor = InfraredEmerald,
            testTag = "ar_syringe_btn",
            onClick = { viewModel.toggleSyringe() },
          )
          HudCircleButton(
            icon = Icons.Rounded.Tune,
            contentDescription = "تنظیمات رنگ، عرض، سایه و نور",
            active = showControlsSheet,
            testTag = "ar_controls_btn",
            onClick = {
              showControlsSheet = !showControlsSheet
              if (showControlsSheet) {
                showMapsLayerSheet = false
                showAiSheet = false
              }
            },
          )
        }
      }

      // Bottom Floating Info: Selected Vein Detail or Syringe Control Card
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .align(Alignment.BottomCenter)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (selectedVein != null) {
          VeinDetailBanner(
            vein = selectedVein!!,
            onDismiss = { viewModel.selectVein(null) },
          )
        }
        if (syringeState.isEnabled) {
          SyringeControlCard(
            syringeState = syringeState,
            onAngleChange = { viewModel.updateSyringeAngle(it, is3DContext = false) },
            onDepthChange = { viewModel.updateSyringeDepth(it, is3DContext = false) },
            onClose = { viewModel.toggleSyringe(false) },
          )
        }
      }

      // Expandable Customization Panel
      AnimatedVisibility(
        visible = showControlsSheet,
        enter = slideInVertically { it },
        exit = slideOutVertically { it },
        modifier = Modifier.align(Alignment.BottomCenter),
      ) {
        ControlDeckPanel(
          settings = settings,
          isArMode = true,
          onUpdateSettings = { viewModel.updateSettings(it) },
          onDismiss = { showControlsSheet = false },
          modifier = Modifier.heightIn(max = 460.dp),
        )
      }

      // Google Maps-style Sectional Anatomy Layer Picker
      AnimatedVisibility(
        visible = showMapsLayerSheet,
        enter = slideInVertically { it },
        exit = slideOutVertically { it },
        modifier = Modifier.align(Alignment.BottomCenter),
      ) {
        GoogleMapsStyleLayerSheet(
          settings = settings,
          onSelectBaseStyle = { viewModel.selectBaseAnatomyStyle(it) },
          onSelectSection = { viewModel.selectAnatomySection(it) },
          onUpdateSettings = { viewModel.updateSettings(it) },
          onDismiss = { showMapsLayerSheet = false },
          modifier = Modifier.heightIn(max = 480.dp),
        )
      }

      // Gemini AI Supervisor & Diagnostics Sheet
      AnimatedVisibility(
        visible = showAiSheet,
        enter = slideInVertically { it },
        exit = slideOutVertically { it },
        modifier = Modifier.align(Alignment.BottomCenter),
      ) {
        AiSupervisorSheet(
          aiState = aiUiState,
          isMuted = isAudioMuted,
          ttsStatusLabel = ttsStatusLabel,
          tracking = tracking,
          motion = motion,
          activeSectionFa = settings.activeSection.labelFa,
          onAskAi = { q -> viewModel.requestAiSupervision("دوربین واقعیت افزوده AR", q) },
          onSpeakText = { txt -> viewModel.speakText(txt) },
          onToggleMute = { viewModel.toggleAudioMute() },
          onDismiss = { showAiSheet = false },
          modifier = Modifier.heightIn(max = 500.dp),
        )
      }
    }
  }
}

@Composable
private fun CameraXLivePreview(
  onAnalyzerUpdated: (com.example.vision.HandArmTrackingState) -> Unit,
  onCameraReady: (Camera) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val executor = remember { Executors.newSingleThreadExecutor() }
  val analyzer = remember { VeinVisionAnalyzer(onAnalyzerUpdated) }

  DisposableEffect(Unit) {
    onDispose {
      analyzer.close()
      executor.shutdown()
    }
  }

  AndroidView(
    modifier = modifier,
    factory = { ctx ->
      val previewView =
        PreviewView(ctx).apply {
          scaleType = PreviewView.ScaleType.FILL_CENTER
          implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }

      val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
      cameraProviderFuture.addListener(
        {
          val cameraProvider = cameraProviderFuture.get()
          val preview =
            Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
          val analysis =
            ImageAnalysis.Builder()
              .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
              .build()
              .also { it.setAnalyzer(executor, analyzer) }

          val selector =
            if (cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
              CameraSelector.DEFAULT_BACK_CAMERA
            } else {
              CameraSelector.DEFAULT_FRONT_CAMERA
            }

          runCatching {
            cameraProvider.unbindAll()
            val cam = cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
            onCameraReady(cam)
          }
        },
        ContextCompat.getMainExecutor(ctx),
      )

      previewView
    },
  )
}

@Composable
fun HudCircleButton(
  icon: ImageVector,
  contentDescription: String,
  active: Boolean,
  testTag: String,
  onClick: () -> Unit,
  activeColor: Color = BiometricCyan,
) {
  Surface(
    onClick = onClick,
    modifier = Modifier.size(48.dp).testTag(testTag),
    shape = CircleShape,
    color = if (active) activeColor.copy(alpha = 0.24f) else SurgicalSurface.copy(alpha = 0.85f),
    border =
      androidx.compose.foundation.BorderStroke(
        1.dp,
        if (active) activeColor else BorderSubtle,
      ),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = if (active) activeColor else TextPrimary,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}

@Composable
fun HudCircleButton(
  painter: Painter,
  contentDescription: String,
  active: Boolean,
  testTag: String,
  onClick: () -> Unit,
  activeColor: Color = BiometricCyan,
) {
  Surface(
    onClick = onClick,
    modifier = Modifier.size(48.dp).testTag(testTag),
    shape = CircleShape,
    color = if (active) activeColor.copy(alpha = 0.24f) else SurgicalSurface.copy(alpha = 0.85f),
    border =
      androidx.compose.foundation.BorderStroke(
        1.dp,
        if (active) activeColor else BorderSubtle,
      ),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        painter = painter,
        contentDescription = contentDescription,
        tint = if (active) activeColor else TextPrimary,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}

@Composable
fun VeinDetailBanner(
  vein: VeinSegment,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .border(1.dp, BiometricCyan.copy(alpha = 0.45f), RoundedCornerShape(18.dp)),
    shape = RoundedCornerShape(18.dp),
    color = SurgicalSurface.copy(alpha = 0.94f),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = vein.nameFa,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = BiometricCyan,
          )
          Text(
            text = "${vein.nameLatin} • قطر ${vein.diameterMm} mm • عمق ${vein.depthMm} mm",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
          )
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
          Icon(Icons.Rounded.Close, contentDescription = "بستن", tint = TextSecondary)
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = vein.clinicalNoteFa,
        style = MaterialTheme.typography.bodyMedium,
        color = TextPrimary,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "${vein.suitability.labelFa} | سایز پیشنهادی: ${vein.recommendedGauge}",
        style = MaterialTheme.typography.labelMedium,
        color = InfraredEmerald,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
private fun CameraPermissionGate(
  onRequestPermission: () -> Unit,
  onExplore3D: () -> Unit,
) {
  Box(
    modifier = Modifier.fillMaxSize().padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = SurgicalSurface,
      border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Box(
          modifier =
            Modifier.size(72.dp)
              .clip(CircleShape)
              .background(BiometricCyan.copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.CameraAlt,
            contentDescription = null,
            tint = BiometricCyan,
            modifier = Modifier.size(36.dp),
          )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
          text = "فعال‌سازی دوربین پشتی برای رگ‌یابی زنده",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
          color = TextPrimary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text =
            "برای تشخیص آناتومی دست و ساعد و نمایش پویا و زنده رگ‌ها روی پوست، دسترسی دوربین مورد نیاز است.",
          style = MaterialTheme.typography.bodyMedium,
          textAlign = TextAlign.Center,
          color = TextSecondary,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
          onClick = onRequestPermission,
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("grant_camera_btn"),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = BiometricCyan,
              contentColor = ObsidianBg,
            ),
        ) {
          Text("اجازه دسترسی به دوربین", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
          onClick = onExplore3D,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("fallback_3d_btn"),
        ) {
          Icon(Icons.Rounded.ViewInAr, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("ورود به مدل سه‌بعدی ۳۶۰ درجه")
        }
      }
    }
  }
}
