package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
  val patientProfile by viewModel.patientProfile.collectAsStateWithLifecycle()
  val isAudioMuted by viewModel.isAudioMuted.collectAsStateWithLifecycle()
  val hasPersianVoice by viewModel.hasPersianVoice.collectAsStateWithLifecycle()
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

  val anySheetOpen = showControlsSheet || showMapsLayerSheet || showAiSheet
  fun dismissAllSheets() {
    showControlsSheet = false
    showMapsLayerSheet = false
    showAiSheet = false
  }

  BackHandler(enabled = anySheetOpen) {
    dismissAllSheets()
  }

  Box(modifier = modifier.fillMaxSize().background(ObsidianBg)) {
    if (!hasCameraPermission) {
      CameraPermissionGate(
        onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
        onExplore3D = onNavigateTo3D,
      )
    } else {
      // Live Rear Camera Feed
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

      // Compact Top HUD so live camera occupies maximum screen area
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .align(Alignment.TopCenter)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 8.dp, vertical = 4.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = SurgicalSurface.copy(alpha = 0.84f),
            border =
              androidx.compose.foundation.BorderStroke(
                1.dp,
                if (tracking.isDetected) InfraredEmerald.copy(alpha = 0.55f) else BorderSubtle,
              ),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier.size(7.dp)
                    .clip(CircleShape)
                    .background(if (tracking.isDetected) InfraredEmerald else ClinicalAmber)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Column {
                Text(
                  text =
                    if (tracking.isDetected) {
                      "دست شناسایی شد (${(tracking.confidence * 100).roundToInt()}%)"
                    } else {
                      "اسکنر زنده رگ‌بین"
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

          Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            HudCircleButton(
              icon = if (isAudioMuted) Icons.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
              contentDescription = "سخنگوی فارسی",
              active = !isAudioMuted,
              activeColor = InfraredEmerald,
              testTag = "ar_audio_btn",
              onClick = { viewModel.toggleAudioMute() },
            )
            HudCircleButton(
              icon = if (torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
              contentDescription = "نور فلش",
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
              contentDescription = "عینک VR",
              active = false,
              testTag = "ar_vr_shortcut_btn",
              onClick = onNavigateToVr,
            )
          }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Compact Side Action Stack
        Column(
          modifier = Modifier.align(Alignment.End),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          HudCircleButton(
            icon = Icons.Rounded.AutoAwesome,
            contentDescription = "دستیار جمنای و سخنگو",
            active = showAiSheet,
            activeColor = BiometricCyan,
            testTag = "ar_ai_btn",
            onClick = {
              val next = !showAiSheet
              dismissAllSheets()
              showAiSheet = next
            },
          )
          HudCircleButton(
            icon = Icons.Rounded.Layers,
            contentDescription = "لایه‌ها و بخش‌های دست",
            active = showMapsLayerSheet || settings.showMuscleLayer,
            activeColor = Color(0xFFFF8A80),
            testTag = "ar_layers_icon_btn",
            onClick = {
              val next = !showMapsLayerSheet
              dismissAllSheets()
              showMapsLayerSheet = next
            },
          )
          HudCircleButton(
            icon = Icons.Rounded.Vaccines,
            contentDescription = "سرنگ مجازی",
            active = syringeState.isEnabled,
            activeColor = InfraredEmerald,
            testTag = "ar_syringe_btn",
            onClick = { viewModel.toggleSyringe() },
          )
          HudCircleButton(
            icon = Icons.Rounded.Tune,
            contentDescription = "تنظیمات وضوح و رگ‌ها",
            active = showControlsSheet,
            testTag = "ar_controls_btn",
            onClick = {
              val next = !showControlsSheet
              dismissAllSheets()
              showControlsSheet = next
            },
          )
        }
      }

      // Compact Bottom Info Cards
      if (!anySheetOpen) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .align(Alignment.BottomCenter)
              .padding(horizontal = 10.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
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
      }

      // Tap-outside Scrim Backdrop so any sheet exits cleanly when tapping outside
      AnimatedVisibility(
        visible = anySheetOpen,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
      ) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(Color.Black.copy(alpha = 0.38f))
              .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = ::dismissAllSheets,
              )
        )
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
          modifier = Modifier.heightIn(max = 390.dp),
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
          modifier = Modifier.heightIn(max = 390.dp),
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
          patientProfile = patientProfile,
          isMuted = isAudioMuted,
          hasPersianVoice = hasPersianVoice,
          ttsStatusLabel = ttsStatusLabel,
          tracking = tracking,
          motion = motion,
          activeSectionFa = settings.activeSection.labelFa,
          onSelectPatientProfile = { viewModel.selectPatientProfile(it) },
          onRunHealthcareAssessment = {
            viewModel.requestHealthcareProtocolAssessment("دوربین واقعیت افزوده AR")
          },
          onAskAi = { q -> viewModel.requestAiSupervision("دوربین واقعیت افزوده AR", q) },
          onSpeakText = { txt -> viewModel.speakText(txt) },
          onTestSpeaker = { viewModel.testPersianSpeaker() },
          onInstallPersianVoice = { viewModel.installPersianVoicePack() },
          onToggleMute = { viewModel.toggleAudioMute() },
          onDismiss = { showAiSheet = false },
          modifier = Modifier.heightIn(max = 430.dp),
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
  Box(
    modifier = Modifier.minimumInteractiveComponentSize().testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      onClick = onClick,
      modifier = Modifier.size(36.dp),
      shape = CircleShape,
      color = if (active) activeColor.copy(alpha = 0.26f) else SurgicalSurface.copy(alpha = 0.84f),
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
          modifier = Modifier.size(18.dp),
        )
      }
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
  Box(
    modifier = Modifier.minimumInteractiveComponentSize().testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      onClick = onClick,
      modifier = Modifier.size(36.dp),
      shape = CircleShape,
      color = if (active) activeColor.copy(alpha = 0.26f) else SurgicalSurface.copy(alpha = 0.84f),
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
          modifier = Modifier.size(18.dp),
        )
      }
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
        .border(1.dp, BiometricCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
    shape = RoundedCornerShape(14.dp),
    color = SurgicalSurface.copy(alpha = 0.94f),
  ) {
    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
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
        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
          Icon(Icons.Rounded.Close, contentDescription = "بستن", tint = TextSecondary, modifier = Modifier.size(16.dp))
        }
      }
      Spacer(modifier = Modifier.height(3.dp))
      Text(
        text = vein.clinicalNoteFa,
        style = MaterialTheme.typography.bodyMedium,
        color = TextPrimary,
      )
      Spacer(modifier = Modifier.height(3.dp))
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
    modifier = Modifier.fillMaxSize().padding(18.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = SurgicalSurface,
      border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Box(
          modifier =
            Modifier.size(56.dp)
              .clip(CircleShape)
              .background(BiometricCyan.copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.CameraAlt,
            contentDescription = null,
            tint = BiometricCyan,
            modifier = Modifier.size(28.dp),
          )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = "فعال‌سازی دوربین پشتی برای رگ‌یابی زنده",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
          color = TextPrimary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text =
            "برای تشخیص واقعی دست و ساعد و نمایش پویای عروق روی پوست، دسترسی دوربین مورد نیاز است.",
          style = MaterialTheme.typography.bodyMedium,
          textAlign = TextAlign.Center,
          color = TextSecondary,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Button(
          onClick = onRequestPermission,
          modifier = Modifier.fillMaxWidth().height(42.dp).testTag("grant_camera_btn"),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = BiometricCyan,
              contentColor = ObsidianBg,
            ),
        ) {
          Text("اجازه دسترسی به دوربین", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
          onClick = onExplore3D,
          modifier = Modifier.fillMaxWidth().height(40.dp).testTag("fallback_3d_btn"),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        ) {
          Icon(Icons.Rounded.ViewInAr, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("ورود به مدل سه‌بعدی ۳۶۰ درجه", style = MaterialTheme.typography.labelLarge)
        }
      }
    }
  }
}
