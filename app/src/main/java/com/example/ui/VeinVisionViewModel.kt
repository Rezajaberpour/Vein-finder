package com.example.ui

import android.app.Application
import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiSupervisorUiState
import com.example.ai.ClinicalAiSupervisor
import com.example.ai.PatientClinicalProfile
import com.example.ai.ProcedureSnapshot
import com.example.audio.ClinicalAudioEngine
import com.example.audio.ClinicalSoundEffect
import com.example.data.PreferencesRepository
import com.example.model.AnatomyCatalog
import com.example.model.AnatomySection
import com.example.model.ArViewMode
import com.example.model.BaseAnatomyStyle
import com.example.model.IvSuitability
import com.example.model.IvTargetSite
import com.example.model.SimulationSettings
import com.example.model.SyringeFeedbackStatus
import com.example.model.SyringeState
import com.example.model.VeinSegment
import com.example.model.VesselCategory
import com.example.ui.components.Projected3DSite
import com.example.ui.components.Projected3DVein
import com.example.ui.components.ProjectedArSite
import com.example.ui.components.ProjectedArVein
import com.example.vision.HandArmTrackingState
import com.example.vision.MotionOrientation
import com.example.vision.MotionTracker
import kotlin.math.hypot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "VeinVisionViewModel"

class VeinVisionViewModel(application: Application) : AndroidViewModel(application) {
  private val prefsRepo = PreferencesRepository(application)
  private val motionTracker = MotionTracker(application)
  private val audioEngine = ClinicalAudioEngine(application)
  private val aiSupervisor = ClinicalAiSupervisor()

  private val _settings = MutableStateFlow(SimulationSettings())
  val settings: StateFlow<SimulationSettings> = _settings.asStateFlow()

  private val _trackingState = MutableStateFlow(HandArmTrackingState())
  val trackingState: StateFlow<HandArmTrackingState> = _trackingState.asStateFlow()

  private val _syringeState = MutableStateFlow(SyringeState())
  val syringeState: StateFlow<SyringeState> = _syringeState.asStateFlow()

  private val _selectedVein = MutableStateFlow<VeinSegment?>(null)
  val selectedVein: StateFlow<VeinSegment?> = _selectedVein.asStateFlow()

  private val _aiUiState = MutableStateFlow<AiSupervisorUiState>(AiSupervisorUiState.Idle)
  val aiUiState: StateFlow<AiSupervisorUiState> = _aiUiState.asStateFlow()

  private val _patientProfile = MutableStateFlow(PatientClinicalProfile.STANDARD_ADULT)
  val patientProfile: StateFlow<PatientClinicalProfile> = _patientProfile.asStateFlow()

  val isAudioMuted: StateFlow<Boolean> = audioEngine.isMuted
  val hasPersianVoice: StateFlow<Boolean> = audioEngine.hasPersianVoice
  val ttsStatusLabel: StateFlow<String> = audioEngine.ttsLocaleLabel

  // 3D Orbit state
  private val _yawDeg = MutableStateFlow(180f)
  val yawDeg: StateFlow<Float> = _yawDeg.asStateFlow()

  private val _pitchDeg = MutableStateFlow(10f)
  val pitchDeg: StateFlow<Float> = _pitchDeg.asStateFlow()

  private val _zoom = MutableStateFlow(1.05f)
  val zoom: StateFlow<Float> = _zoom.asStateFlow()

  private val _autoRotate3D = MutableStateFlow(false)
  val autoRotate3D: StateFlow<Boolean> = _autoRotate3D.asStateFlow()

  val motionOrientation: StateFlow<MotionOrientation> =
    motionTracker
      .orientationFlow()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MotionOrientation())

  val bestTrainingScore: StateFlow<Int> =
    prefsRepo.bestTrainingScoreFlow.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      0,
    )

  private var latestArVeins: List<ProjectedArVein> = emptyList()
  private var latestArSites: List<ProjectedArSite> = emptyList()
  private var latest3DVeins: List<Projected3DVein> = emptyList()
  private var latest3DSites: List<Projected3DSite> = emptyList()
  private var lastViewportW = 1080f
  private var lastViewportH = 1920f

  // Debounce audio & DataStore score writes
  private var lastSyringeAudioStatus: SyringeFeedbackStatus? = null
  private var lastRecordedScoreTimestamp: Long = 0L

  init {
    viewModelScope.launch {
      prefsRepo.settingsFlow.collect { saved -> _settings.value = saved }
    }
  }

  override fun onCleared() {
    super.onCleared()
    audioEngine.release()
  }

  fun toggleAudioMute() {
    audioEngine.toggleMute()
  }

  fun testPersianSpeaker() {
    audioEngine.speakTest()
  }

  fun installPersianVoicePack() {
    audioEngine.requestInstallPersianVoice(getApplication())
  }

  fun speakText(text: String) {
    audioEngine.speak(text, force = true)
  }

  fun updateSettings(transform: (SimulationSettings) -> SimulationSettings) {
    val updated = transform(_settings.value)
    _settings.value = updated
    viewModelScope.launch { prefsRepo.saveSettings(updated) }
  }

  fun selectBaseAnatomyStyle(style: BaseAnatomyStyle) {
    audioEngine.playEffect(ClinicalSoundEffect.LAYER_SWITCH)
    updateSettings { current ->
      when (style) {
        BaseAnatomyStyle.NATURAL_SKIN ->
          current.copy(
            baseAnatomyStyle = style,
            showSkinLayer = true,
            skinTransparency = 0.45f,
            showMuscleLayer = false,
            showDeepVessels = false,
          )
        BaseAnatomyStyle.MUSCULAR_ATLAS ->
          current.copy(
            baseAnatomyStyle = style,
            showSkinLayer = true,
            skinTransparency = 0.78f,
            showMuscleLayer = true,
            showSuperficialVeins = true,
          )
        BaseAnatomyStyle.ANGIOGRAPHY ->
          current.copy(
            baseAnatomyStyle = style,
            showSkinLayer = false,
            skinTransparency = 0.92f,
            showMuscleLayer = false,
            showSuperficialVeins = true,
            showDeepVessels = true,
            emphasizeTargetVeins = true,
          )
      }
    }
    audioEngine.speak(style.labelFa)
  }

  fun selectAnatomySection(section: AnatomySection) {
    audioEngine.playEffect(ClinicalSoundEffect.LAYER_SWITCH)
    _autoRotate3D.value = false
    _yawDeg.value = section.focusYawDeg
    _pitchDeg.value = section.focusPitchDeg
    _zoom.value = section.focusZoom

    val arMode =
      when (section) {
        AnatomySection.DORSAL_HAND, AnatomySection.WRIST_REGION -> ArViewMode.DORSAL_HAND_WRIST
        AnatomySection.FOREARM_VOLAR, AnatomySection.CUBITAL_FOSSA -> ArViewMode.VOLAR_FOREARM
        AnatomySection.FULL_ARM -> ArViewMode.AUTO_TRACK
      }
    updateSettings { it.copy(activeSection = section, arViewMode = arMode) }
    audioEngine.speak("${section.labelFa}. ${section.descriptionFa}")
  }

  fun toggleMuscleLayer() {
    audioEngine.playEffect(ClinicalSoundEffect.LAYER_SWITCH)
    updateSettings { it.copy(showMuscleLayer = !it.showMuscleLayer) }
  }

  fun updateTracking(state: HandArmTrackingState) {
    _trackingState.value = state
  }

  fun selectVein(vein: VeinSegment?) {
    _selectedVein.value = vein
    if (vein != null) {
      audioEngine.playEffect(ClinicalSoundEffect.SYRINGE_TICK)
      audioEngine.speak("${vein.nameFa}. ${vein.suitability.labelFa}")
    }
  }

  fun set3DTransform(yawDelta: Float, pitchDelta: Float, zoomFactor: Float) {
    _autoRotate3D.value = false
    _yawDeg.value = ((_yawDeg.value + yawDelta) % 360f + 360f) % 360f
    _pitchDeg.value = (_pitchDeg.value + pitchDelta).coerceIn(-75f, 75f)
    _zoom.value = (_zoom.value * zoomFactor).coerceIn(0.65f, 2.2f)
  }

  fun set3DPreset(yaw: Float, pitch: Float, zoomLevel: Float = 1.08f) {
    _autoRotate3D.value = false
    _yawDeg.value = yaw
    _pitchDeg.value = pitch
    _zoom.value = zoomLevel
  }

  fun toggleAutoRotate3D() {
    _autoRotate3D.value = !_autoRotate3D.value
  }

  fun stepAutoRotate(deltaDeg: Float) {
    if (_autoRotate3D.value) {
      _yawDeg.value = (_yawDeg.value + deltaDeg) % 360f
    }
  }

  fun toggleSyringe(enabled: Boolean? = null) {
    val next = enabled ?: !_syringeState.value.isEnabled
    audioEngine.playEffect(ClinicalSoundEffect.SYRINGE_TICK)
    if (next) {
      lastSyringeAudioStatus = null
      audioEngine.speak("شبیه‌ساز سرنگ فعال شد. نوک سرنگ را روی رگ قرار دهید.")
    }
    _syringeState.update { it.copy(isEnabled = next) }
  }

  fun updateSyringePosition(normX: Float, normY: Float, is3DContext: Boolean) {
    _syringeState.update { it.copy(normX = normX, normY = normY) }
    evaluateSyringe(is3DContext)
  }

  fun updateSyringeAngle(angle: Float, is3DContext: Boolean) {
    _syringeState.update { it.copy(angleDegrees = angle) }
    evaluateSyringe(is3DContext)
  }

  fun updateSyringeDepth(depthMm: Float, is3DContext: Boolean) {
    _syringeState.update { it.copy(depthMm = depthMm) }
    evaluateSyringe(is3DContext)
  }

  fun focusSyringeOnTargetSite(site: IvTargetSite) {
    val facingDorsal = site.position3D.z < 0f
    _yawDeg.value = if (facingDorsal) 180f else 0f
    _pitchDeg.value = 8f
    _zoom.value = 1.25f
    lastSyringeAudioStatus = null
    _syringeState.update {
      it.copy(
        isEnabled = true,
        normX = 0.5f,
        normY = 0.5f,
        angleDegrees = ((site.optimalAngleMin + site.optimalAngleMax) * 0.5f).coerceIn(15f, 28f),
        depthMm = site.targetDepthMm,
        matchedVeinNameFa = site.titleFa,
        feedbackStatus = SyringeFeedbackStatus.READY,
        feedbackMessageFa = site.clinicalTipFa,
      )
    }
    _selectedVein.value = AnatomyCatalog.veins.find { it.id == site.veinId }
    audioEngine.speak("${site.titleFa}. ${site.clinicalTipFa}", force = true)
  }

  fun selectPatientProfile(profile: PatientClinicalProfile) {
    _patientProfile.value = profile
    audioEngine.playEffect(ClinicalSoundEffect.LAYER_SWITCH)
    audioEngine.speak("پروفایل بیمار: ${profile.labelFa}")
  }

  private fun buildSnapshot(modeLabel: String): ProcedureSnapshot {
    val curSettings = _settings.value
    val curSyringe = _syringeState.value
    val curTracking = _trackingState.value
    val layers =
      buildList {
        if (curSettings.showSkinLayer) add("پوست")
        if (curSettings.showSuperficialVeins) add("سیاهرگ‌ها")
        if (curSettings.showMuscleLayer) add("ماهیچه‌ها")
        if (curSettings.showDeepVessels) add("شریان‌های عمقی")
      }.joinToString("، ")

    return ProcedureSnapshot(
      modeLabel = modeLabel,
      activeSectionFa = curSettings.activeSection.labelFa,
      selectedVeinFa = _selectedVein.value?.let { "${it.nameFa} (${it.nameLatin})" },
      syringeActive = curSyringe.isEnabled,
      syringeAngleDeg = curSyringe.angleDegrees,
      syringeDepthMm = curSyringe.depthMm,
      syringeStatusFa = curSyringe.feedbackMessageFa,
      visibleLayersFa = layers.ifEmpty { "عروق" },
      trackingSource = curTracking.detectionSource,
      patientProfile = _patientProfile.value,
      cameraBitmap = curTracking.frameBitmap,
    )
  }

  fun requestHealthcareProtocolAssessment(modeLabel: String) {
    val snapshot = buildSnapshot(modeLabel)
    viewModelScope.launch {
      _aiUiState.value = AiSupervisorUiState.Loading
      try {
        val assessment = aiSupervisor.assessHealthcareProtocol(snapshot)
        _aiUiState.value = AiSupervisorUiState.StructuredSuccess(assessment)
        when (assessment.safetyLevel) {
          "HIGH_RISK_STOP" -> audioEngine.playEffect(ClinicalSoundEffect.ARTERY_WARNING)
          "SAFE_OPTIMAL" -> audioEngine.playEffect(ClinicalSoundEffect.FLASHBACK_SUCCESS)
          else -> audioEngine.playEffect(ClinicalSoundEffect.LAYER_SWITCH)
        }
        audioEngine.speak("${assessment.safetyHeadlineFa}. ${assessment.nextActionFa}", force = true)
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Healthcare assessment timed out", e)
        _aiUiState.value =
          AiSupervisorUiState.Error("زمان ارزیابی بالینی به پایان رسید. لطفاً دوباره تلاش کنید.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Healthcare assessment failed", e)
        _aiUiState.value =
          AiSupervisorUiState.Error(e.localizedMessage ?: "خطا در ارزیابی پروتکل بالینی.")
      }
    }
  }

  fun requestAiSupervision(modeLabel: String, userQuestion: String? = null) {
    val snapshot = buildSnapshot(modeLabel)

    viewModelScope.launch {
      _aiUiState.value = AiSupervisorUiState.Loading
      try {
        val fullText =
          aiSupervisor.streamSupervision(snapshot, userQuestion) { partial ->
            _aiUiState.value = AiSupervisorUiState.Streaming(partial)
          }
        if (fullText.isNotBlank()) {
          _aiUiState.value = AiSupervisorUiState.Success(fullText)
          audioEngine.speak(fullText, force = true)
        } else {
          _aiUiState.value = AiSupervisorUiState.Error("پاسخی از هوش مصنوعی دریافت نشد.")
        }
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "AI supervision timed out", e)
        _aiUiState.value =
          AiSupervisorUiState.Error("زمان پاسخ‌گویی به پایان رسید. لطفاً دوباره تلاش کنید.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "AI supervision failed", e)
        _aiUiState.value =
          AiSupervisorUiState.Error(e.localizedMessage ?: "خطا در سرویس هوش مصنوعی Firebase.")
      }
    }
  }

  fun updateProjectedAr(
    veins: List<ProjectedArVein>,
    sites: List<ProjectedArSite>,
    viewportW: Float,
    viewportH: Float,
  ) {
    latestArVeins = veins
    latestArSites = sites
    if (viewportW > 0f && viewportH > 0f) {
      lastViewportW = viewportW
      lastViewportH = viewportH
    }
    if (_syringeState.value.isEnabled) {
      evaluateSyringe(is3DContext = false)
    }
  }

  fun updateProjected3D(
    veins: List<Projected3DVein>,
    sites: List<Projected3DSite>,
    viewportW: Float,
    viewportH: Float,
  ) {
    latest3DVeins = veins
    latest3DSites = sites
    if (viewportW > 0f && viewportH > 0f) {
      lastViewportW = viewportW
      lastViewportH = viewportH
    }
    if (_syringeState.value.isEnabled) {
      evaluateSyringe(is3DContext = true)
    }
  }

  private fun evaluateSyringe(is3DContext: Boolean) {
    val state = _syringeState.value
    val tip = Offset(state.normX * lastViewportW, state.normY * lastViewportH)

    var nearestVein: VeinSegment? = null
    var minDist = Float.MAX_VALUE

    if (is3DContext) {
      for (pv in latest3DVeins) {
        if (pv.avgDepth < -0.15f) continue
        val d = distanceToPolyline(tip, pv.points)
        if (d < minDist) {
          minDist = d
          nearestVein = pv.vein
        }
      }
      if (_settings.value.showDeepVessels) {
        for (site in latest3DSites.filter { it.site.suitability == IvSuitability.AVOID }) {
          val d = hypot(tip.x - site.offset.x, tip.y - site.offset.y)
          if (d < 46f) {
            setSyringeFeedback(
              status = SyringeFeedbackStatus.ARTERY_WARNING,
              veinName = site.site.titleFa,
              message = "هشدار! نزدیکی به شریان نبض‌دار — از رگ‌گیری در این نقطه خودداری کنید.",
              score = 0,
            )
            return
          }
        }
      }
    } else {
      for (pv in latestArVeins) {
        val d = distanceToPolyline(tip, pv.points)
        if (d < minDist) {
          minDist = d
          nearestVein = pv.vein
        }
      }
    }

    if (nearestVein == null || minDist > 48f) {
      setSyringeFeedback(
        status = SyringeFeedbackStatus.READY,
        veinName = "خارج از مسیر رگ",
        message = "نوک سرنگ را روی خط سیاهرگ یا نشانگر سبز سرم قرار دهید.",
        score = 0,
      )
      return
    }

    if (nearestVein.category == VesselCategory.DEEP_ARTERY) {
      setSyringeFeedback(
        status = SyringeFeedbackStatus.ARTERY_WARNING,
        veinName = nearestVein.nameFa,
        message = "خطر ورود به شریان! این رگ برای تزریق سرم ممنوع است.",
        score = 0,
      )
      return
    }

    val angleOk = state.angleDegrees in 12f..33f
    val depthDiff = state.depthMm - nearestVein.depthMm

    when {
      !angleOk -> {
        setSyringeFeedback(
          status = SyringeFeedbackStatus.ANGLE_SUBOPTIMAL,
          veinName = nearestVein.nameFa,
          message = "زاویه ${state.angleDegrees.toInt()}° مناسب نیست؛ زاویه بهینه بین ۱۵ تا ۳۰ درجه است.",
          score = 55,
        )
      }
      depthDiff < -0.9f -> {
        setSyringeFeedback(
          status = SyringeFeedbackStatus.SHALLOW_MISS,
          veinName = nearestVein.nameFa,
          message = "سوزن سطحی است (عمق لازم: ${nearestVein.depthMm} mm) — کمی جلوتر ببرید.",
          score = 65,
        )
      }
      depthDiff > 1.2f -> {
        setSyringeFeedback(
          status = SyringeFeedbackStatus.TOO_DEEP_BLOW,
          veinName = nearestVein.nameFa,
          message = "عمق بیش از حد! سوزن از دیواره پشتی ${nearestVein.nameFa} عبور کرد (خطر هماتوم).",
          score = 35,
        )
      }
      else -> {
        val proximityBonus = ((1f - minDist / 48f) * 20f).toInt()
        val finalScore = (80 + proximityBonus).coerceIn(82, 100)
        setSyringeFeedback(
          status = SyringeFeedbackStatus.OPTIMAL_FLASHBACK,
          veinName = "${nearestVein.nameFa} (${nearestVein.recommendedGauge})",
          message = "فلاش‌بک خون مشاهده شد! رگ‌گیری موفق و آماده اتصال سرم (${finalScore}٪ دقت).",
          score = finalScore,
        )
        // Debounce DataStore writes (at most once every 2.5 seconds)
        val now = System.currentTimeMillis()
        if (now - lastRecordedScoreTimestamp > 2500L) {
          lastRecordedScoreTimestamp = now
          viewModelScope.launch { prefsRepo.recordTrainingScore(finalScore) }
        }
      }
    }
  }

  private fun setSyringeFeedback(
    status: SyringeFeedbackStatus,
    veinName: String,
    message: String,
    score: Int,
  ) {
    if (status != lastSyringeAudioStatus) {
      when (status) {
        SyringeFeedbackStatus.OPTIMAL_FLASHBACK -> {
          audioEngine.playEffect(ClinicalSoundEffect.FLASHBACK_SUCCESS)
          audioEngine.speak("فلاش‌بک خون دیده شد. ورود به ${veinName} موفق بود.")
        }
        SyringeFeedbackStatus.ARTERY_WARNING,
        SyringeFeedbackStatus.TOO_DEEP_BLOW -> {
          audioEngine.playEffect(ClinicalSoundEffect.ARTERY_WARNING)
          audioEngine.speak(message)
        }
        else -> Unit
      }
      lastSyringeAudioStatus = status
    }

    _syringeState.update {
      it.copy(
        feedbackStatus = status,
        matchedVeinNameFa = veinName,
        feedbackMessageFa = message,
        accuracyScore = score,
      )
    }
  }

  private fun distanceToPolyline(p: Offset, poly: List<Offset>): Float {
    if (poly.isEmpty()) return Float.MAX_VALUE
    var best = Float.MAX_VALUE
    for (i in 0 until poly.size - 1) {
      val a = poly[i]
      val b = poly[i + 1]
      val dx = b.x - a.x
      val dy = b.y - a.y
      val lenSq = dx * dx + dy * dy
      val t = if (lenSq < 1e-3f) 0f else (((p.x - a.x) * dx + (p.y - a.y) * dy) / lenSq).coerceIn(0f, 1f)
      val projX = a.x + t * dx
      val projY = a.y + t * dy
      val d = hypot(p.x - projX, p.y - projY)
      if (d < best) best = d
    }
    return best
  }
}
