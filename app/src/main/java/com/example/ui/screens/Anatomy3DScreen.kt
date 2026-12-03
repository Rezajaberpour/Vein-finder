package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.rounded.Favorite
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
import com.example.ui.theme.ArterialCrimson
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
  val patientProfile by viewModel.patientProfile.collectAsStateWithLifecycle()
  val isAudioMuted by viewModel.isAudioMuted.collectAsStateWithLifecycle()
  val hasPersianVoice by viewModel.hasPersianVoice.collectAsStateWithLifecycle()
  val ttsStatusLabel by viewModel.ttsStatusLabel.collectAsStateWithLifecycle()

  var showControls by remember { mutableStateOf(false) }
  var showMapsLayerSheet by remember { mutableStateOf(false) }
  var showAiSheet by remember { mutableStateOf(false) }
  var useGyroAssist by remember { mutableStateOf(false) }
  var viewportW by remember { mutableFloatStateOf(1080f) }
  var viewportH by remember { mutableFloatStateOf(1920f) }

  val anySheetOpen = showControls || showMapsLayerSheet || showAiSheet
  fun dismissAllSheets() {
    showControls = false
    showMapsLayerSheet = false
    showAiSheet = false
  }

  BackHandler(enabled = anySheetOpen) {
    dismissAllSheets()
  }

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

    // Compact Top Header + Angle Preset Chips + Side Action Buttons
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
          color = SurgicalSurface.copy(alpha = 0.86f),
          border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
        ) {
          Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)) {
            Text(
              text = "آناتومی سه‌بعدی ۳۶۰ درجه",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = TextPrimary,
            )
            Text(
              text = "زاویه ${effectiveYaw.roundToInt()}° | لمس: چرخش | دو انگشت: زوم",
              style = MaterialTheme.typography.labelSmall,
              color = BiometricCyan,
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          HudCircleButton(
            icon = if (isAudioMuted) Icons.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = "سخنگوی فارسی",
            active = !isAudioMuted,
            activeColor = InfraredEmerald,
            testTag = "3d_audio_btn",
            onClick = { viewModel.toggleAudioMute() },
          )
          HudCircleButton(
            painter = painterResource(com.example.R.drawable.ic_vr_headset),
            contentDescription = "عینک VR",
            active = false,
            testTag = "3d_vr_btn",
            onClick = onNavigateToVr,
          )
        }
      }

      Spacer(modifier = Modifier.height(4.dp))

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        FilterChip(
          selected = effectiveYaw in 140f..220f,
          onClick = { viewModel.set3DPreset(180f, 8f) },
          label = { Text("پشت دست", style = MaterialTheme.typography.labelMedium) },
          modifier = Modifier.height(28.dp),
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
          modifier = Modifier.height(28.dp),
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = BiometricCyan.copy(alpha = 0.22f),
              selectedLabelColor = BiometricCyan,
            ),
        )
        FilterChip(
          selected = settings.showDeepVessels,
          onClick = { viewModel.updateSettings { it.copy(showDeepVessels = !it.showDeepVessels) } },
          leadingIcon = {
            Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(13.dp))
          },
          label = { Text("شریان حیاتی", style = MaterialTheme.typography.labelMedium) },
          modifier = Modifier.height(28.dp),
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = ArterialCrimson.copy(alpha = 0.24f),
              selectedLabelColor = Color(0xFFFF8A9B),
            ),
        )
        FilterChip(
          selected = autoRotate,
          onClick = { viewModel.toggleAutoRotate3D() },
          leadingIcon = {
            Icon(Icons.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(14.dp))
          },
          label = { Text("چرخش ۳۶۰°", style = MaterialTheme.typography.labelMedium) },
          modifier = Modifier.height(28.dp),
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = InfraredEmerald.copy(alpha = 0.22f),
              selectedLabelColor = InfraredEmerald,
            ),
        )
      }

      Spacer(modifier = Modifier.height(4.dp))

      // Compact Side Tool Stack
      Column(
        modifier = Modifier.align(Alignment.End),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        HudCircleButton(
          icon = Icons.Rounded.AutoAwesome,
          contentDescription = "دستیار جمنای و سخنگو",
          active = showAiSheet,
          activeColor = BiometricCyan,
          testTag = "3d_ai_btn",
          onClick = {
            val next = !showAiSheet
            dismissAllSheets()
            showAiSheet = next
          },
        )
        HudCircleButton(
          icon = Icons.Rounded.Layers,
          contentDescription = "لایه‌ها و بخش‌های آناتومی",
          active = showMapsLayerSheet || settings.showMuscleLayer,
          activeColor = Color(0xFFFF8A80),
          testTag = "3d_layers_icon_btn",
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
          testTag = "3d_syringe_btn",
          onClick = { viewModel.toggleSyringe() },
        )
        if (motion.isAvailable) {
          HudCircleButton(
            icon = Icons.Rounded.ScreenRotation,
            contentDescription = "ژیروسکوپ",
            active = useGyroAssist,
            testTag = "3d_gyro_btn",
            onClick = { useGyroAssist = !useGyroAssist },
          )
        }
        HudCircleButton(
          icon = Icons.Rounded.Tune,
          contentDescription = "تنظیمات وضوح و رگ‌ها",
          active = showControls,
          testTag = "3d_controls_btn",
          onClick = {
            val next = !showControls
            dismissAllSheets()
            showControls = next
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
        if (settings.showMuscleLayer && selectedVein == null && !syringeState.isEnabled) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = SurgicalSurface.copy(alpha = 0.88f),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x66FF8A80)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.Layers,
                contentDescription = null,
                tint = Color(0xFFFF8A80),
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "لایه ماهیچه‌ها و عروق عبوری فعال است (سفالیک، بازیلیک و شریان‌های عمقی)",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
              )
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
    }

    // Tap-outside Scrim Backdrop so open sheets exit smoothly on tap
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
        modifier = Modifier.heightIn(max = 390.dp),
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
        modifier = Modifier.heightIn(max = 390.dp),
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
        patientProfile = patientProfile,
        isMuted = isAudioMuted,
        hasPersianVoice = hasPersianVoice,
        ttsStatusLabel = ttsStatusLabel,
        tracking = tracking,
        motion = motion,
        activeSectionFa = settings.activeSection.labelFa,
        onSelectPatientProfile = { viewModel.selectPatientProfile(it) },
        onRunHealthcareAssessment = {
          viewModel.requestHealthcareProtocolAssessment("آناتومی سه‌بعدی ۳۶۰ درجه")
        },
        onAskAi = { q -> viewModel.requestAiSupervision("آناتومی سه‌بعدی ۳۶۰ درجه", q) },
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
