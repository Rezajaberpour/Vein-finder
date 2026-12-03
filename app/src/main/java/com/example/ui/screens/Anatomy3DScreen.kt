package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.VeinVisionViewModel
import com.example.ui.components.AiSupervisorSheet
import com.example.ui.components.Anatomy3DViewport
import com.example.ui.components.ControlDeckPanel
import com.example.ui.components.GoogleMapsStyleLayerSheet
import com.example.ui.components.SyringeControlCard
import com.example.ui.components.VirtualSyringeCanvasOverlay
import com.example.ui.theme.BiometricCyan
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.InfraredEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurgicalSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun Anatomy3DScreen(
  viewModel: VeinVisionViewModel,
  onNavigateToVr: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val yawDeg by viewModel.yawDeg.collectAsStateWithLifecycle()
  val pitchDeg by viewModel.pitchDeg.collectAsStateWithLifecycle()
  val zoom by viewModel.zoom.collectAsStateWithLifecycle()
  val autoRotate by viewModel.autoRotate3D.collectAsStateWithLifecycle()
  val selectedVein by viewModel.selectedVein.collectAsStateWithLifecycle()
  val syringeState by viewModel.syringeState.collectAsStateWithLifecycle()
  val motion by viewModel.motionOrientation.collectAsStateWithLifecycle()
  val tracking by viewModel.trackingState.collectAsStateWithLifecycle()
  val aiUiState by viewModel.aiUiState.collectAsStateWithLifecycle()
  val isAudioMuted by viewModel.isAudioMuted.collectAsStateWithLifecycle()
  val ttsStatusLabel by viewModel.ttsStatusLabel.collectAsStateWithLifecycle()

  var showControls by remember { mutableStateOf(false) }
  var showMapsLayerSheet by remember { mutableStateOf(false) }
  var showAiSheet by remember { mutableStateOf(false) }
  var useGyroAssist by remember { mutableStateOf(false) }
  var viewportW by remember { mutableFloatStateOf(1080f) }
  var viewportH by remember { mutableFloatStateOf(1920f) }

  LaunchedEffect(autoRotate) {
    while (autoRotate) {
      viewModel.stepAutoRotate(1.4f)
      delay(24L)
    }
  }

  val effectiveYaw = if (useGyroAssist && motion.isAvailable) yawDeg + motion.yawDeg * 0.7f else yawDeg
  val effectivePitch =
    if (useGyroAssist && motion.isAvailable) (pitchDeg + motion.pitchDeg * 0.5f).coerceIn(-75f, 75f)
    else pitchDeg

  Box(modifier = modifier.fillMaxSize().background(ObsidianBg)) {
    Anatomy3DViewport(
      yawDeg = effectiveYaw,
      pitchDeg = effectivePitch,
      zoom = zoom,
      settings = settings,
      selectedVeinId = selectedVein?.id,
      onTransformChange = { dy, dp, dz -> viewModel.set3DTransform(dy, dp, dz) },
      onProjectedUpdated = { veins, sites ->
        viewModel.updateProjected3D(veins, sites, viewportW, viewportH)
      },
      onVeinSelected = { vein -> viewModel.selectVein(vein) },
      modifier =
        Modifier.fillMaxSize().onSizeChanged { sz ->
          viewportW = sz.width.toFloat()
          viewportH = sz.height.toFloat()
        },
    )

    VirtualSyringeCanvasOverlay(
      syringeState = syringeState,
      onMoveNormalized = { nx, ny -> viewModel.updateSyringePosition(nx, ny, is3DContext = true) },
    )

    // Top Header + 360° Angle Preset Chips + Action Buttons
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
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = SurgicalSurface.copy(alpha = 0.88f),
          border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
        ) {
          Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
            Text(
              text = "آناتومی سه‌بعدی ۳۶۰ درجه",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = TextPrimary,
            )
            Text(
              text = "زاویه: ${effectiveYaw.roundToInt()}° | لمس برای چرخش، دو انگشت برای زوم",
              style = MaterialTheme.typography.labelSmall,
              color = BiometricCyan,
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          HudCircleButton(
            icon = if (isAudioMuted) Icons.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = "صدا و راهنمای صوتی",
            active = !isAudioMuted,
            activeColor = InfraredEmerald,
            testTag = "3d_audio_btn",
            onClick = { viewModel.toggleAudioMute() },
          )
          HudCircleButton(
            painter = painterResource(com.example.R.drawable.ic_vr_headset),
            contentDescription = "نمایش در عینک واقعیت مجازی",
            active = false,
            testTag = "3d_vr_btn",
            onClick = onNavigateToVr,
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Quick anatomical angle chips (Dorsal, Volar, Lateral, Auto 360)
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(
          selected = effectiveYaw in 140f..220f,
          onClick = { viewModel.set3DPreset(180f, 8f) },
          label = { Text("پشت دست و مچ", style = MaterialTheme.typography.labelMedium) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = BiometricCyan.copy(alpha = 0.22f),
              selectedLabelColor = BiometricCyan,
            ),
        )
        FilterChip(
          selected = effectiveYaw < 45f || effectiveYaw > 315f,
          onClick = { viewModel.set3DPreset(0f, 8f) },
          label = { Text("ساعد قدامی", style = MaterialTheme.typography.labelMedium) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = BiometricCyan.copy(alpha = 0.22f),
              selectedLabelColor = BiometricCyan,
            ),
        )
        FilterChip(
          selected = effectiveYaw in 65f..115f,
          onClick = { viewModel.set3DPreset(90f, 6f) },
          label = { Text("نمای جانبی رادیال", style = MaterialTheme.typography.labelMedium) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = BiometricCyan.copy(alpha = 0.22f),
              selectedLabelColor = BiometricCyan,
            ),
        )
        FilterChip(
          selected = autoRotate,
          onClick = { viewModel.toggleAutoRotate3D() },
          leadingIcon = {
            Icon(Icons.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
          },
          label = { Text("چرخش ۳۶۰°", style = MaterialTheme.typography.labelMedium) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = InfraredEmerald.copy(alpha = 0.22f),
              selectedLabelColor = InfraredEmerald,
            ),
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Right-hand Floating Tool Stack (AI Supervisor, Google Maps Sectional Layers Icon, Virtual Syringe)
      Column(
        modifier = Modifier.align(Alignment.End),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        HudCircleButton(
          icon = Icons.Rounded.AutoAwesome,
          contentDescription = "ناظر هوشمند جمنای و اشکال‌زدایی",
          active = showAiSheet,
          activeColor = BiometricCyan,
          testTag = "3d_ai_btn",
          onClick = {
            showAiSheet = !showAiSheet
            if (showAiSheet) {
              showControls = false
              showMapsLayerSheet = false
            }
          },
        )
        HudCircleButton(
          icon = Icons.Rounded.Layers,
          contentDescription = "لایه‌ها و بخش‌های آناتومی دست",
          active = showMapsLayerSheet || settings.showMuscleLayer,
          activeColor = Color(0xFFFF8A80),
          testTag = "3d_layers_icon_btn",
          onClick = {
            showMapsLayerSheet = !showMapsLayerSheet
            if (showMapsLayerSheet) {
              showControls = false
              showAiSheet = false
            }
          },
        )
        HudCircleButton(
          icon = Icons.Rounded.Vaccines,
          contentDescription = "قرارگیری سرنگ مجازی روی نقاط تزریق",
          active = syringeState.isEnabled,
          activeColor = InfraredEmerald,
          testTag = "3d_syringe_btn",
          onClick = { viewModel.toggleSyringe() },
        )
        if (motion.isAvailable) {
          HudCircleButton(
            icon = Icons.Rounded.ScreenRotation,
            contentDescription = "چرخش با سنسور حرکتی گوشی",
            active = useGyroAssist,
            testTag = "3d_gyro_btn",
            onClick = { useGyroAssist = !useGyroAssist },
          )
        }
        HudCircleButton(
          icon = Icons.Rounded.Tune,
          contentDescription = "شخصی‌سازی رنگ، عرض، سایه و شفافیت پوست",
          active = showControls,
          testTag = "3d_controls_btn",
          onClick = {
            showControls = !showControls
            if (showControls) {
              showMapsLayerSheet = false
              showAiSheet = false
            }
          },
        )
      }
    }

    // Bottom Cards
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .align(Alignment.BottomCenter)
          .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (settings.showMuscleLayer && selectedVein == null && !syringeState.isEnabled) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = SurgicalSurface.copy(alpha = 0.90f),
          border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x66FF8A80)),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.Layers,
              contentDescription = null,
              tint = Color(0xFFFF8A80),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "حالت لایه‌بندی ماهیچه‌ها و عروق عبوری فعال است",
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFFFFB3BA),
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "سیاهرگ‌های سفالیک، بازیلیک و مدین روی نیام ماهیچه‌های بازویی‌زنداعلایی و تاشونده مچ عبور می‌کنند.",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
              )
            }
          }
        }
      }

      if (selectedVein != null) {
        VeinDetailBanner(
          vein = selectedVein!!,
          onDismiss = { viewModel.selectVein(null) },
        )
      }

      if (syringeState.isEnabled) {
        SyringeControlCard(
          syringeState = syringeState,
          onAngleChange = { viewModel.updateSyringeAngle(it, is3DContext = true) },
          onDepthChange = { viewModel.updateSyringeDepth(it, is3DContext = true) },
          onClose = { viewModel.toggleSyringe(false) },
        )
      }
    }

    AnimatedVisibility(
      visible = showControls,
      enter = slideInVertically { it },
      exit = slideOutVertically { it },
      modifier = Modifier.align(Alignment.BottomCenter),
    ) {
      ControlDeckPanel(
        settings = settings,
        isArMode = false,
        onUpdateSettings = { viewModel.updateSettings(it) },
        onDismiss = { showControls = false },
        modifier = Modifier.heightIn(max = 460.dp),
      )
    }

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
        onAskAi = { q -> viewModel.requestAiSupervision("آناتومی سه‌بعدی ۳۶۰ درجه", q) },
        onSpeakText = { txt -> viewModel.speakText(txt) },
        onToggleMute = { viewModel.toggleAudioMute() },
        onDismiss = { showAiSheet = false },
        modifier = Modifier.heightIn(max = 500.dp),
      )
    }
  }
}
