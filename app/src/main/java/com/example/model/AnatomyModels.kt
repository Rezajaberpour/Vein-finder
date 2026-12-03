package com.example.model

import androidx.compose.ui.graphics.Color
import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float) {
  operator fun plus(other: Vec3) = Vec3(x + other.x, y + other.y, z + other.z)
  operator fun minus(other: Vec3) = Vec3(x - other.x, y - other.y, z - other.z)
  operator fun times(scalar: Float) = Vec3(x * scalar, y * scalar, z * scalar)
  fun length(): Float = sqrt(x * x + y * y + z * z)
  fun normalized(): Vec3 {
    val len = length().coerceAtLeast(1e-5f)
    return Vec3(x / len, y / len, z / len)
  }
}

enum class VesselCategory(val labelFa: String) {
  SUPERFICIAL_TARGET("سیاهرگ اصلی رگ‌گیری"),
  SUPERFICIAL_BRANCH("انشعاب سطحی وریدی"),
  DEEP_ARTERY("شریان عمقی (منطقه احتیاط)")
}

enum class IvSuitability(val labelFa: String, val priorityOrder: Int) {
  PRIMARY("مناسب‌ترین نقطه اتصال سرم", 1),
  SECONDARY("جایگزین مناسب رگ‌گیری", 2),
  CAUTION("نیازمند مهارت بالا / احتیاط", 3),
  AVOID("ممنوعه برای سرم (شریان/عصب)", 4)
}

enum class ArmRegion(val labelFa: String) {
  FOREARM_VOLAR("ساعد قدامی"),
  WRIST("مچ دست"),
  HAND_DORSAL("پشت دست")
}

data class VeinSegment(
  val id: String,
  val nameFa: String,
  val nameLatin: String,
  val region: ArmRegion,
  val category: VesselCategory,
  val suitability: IvSuitability,
  val recommendedGauge: String,
  val depthMm: Float,
  val diameterMm: Float,
  val clinicalNoteFa: String,
  val baseWidthWeight: Float,
  val points3D: List<Vec3>,
  val labelPointIndex: Int = points3D.size / 2,
)

data class MuscleGroup(
  val id: String,
  val nameFa: String,
  val nameLatin: String,
  val functionFa: String,
  val center3D: Vec3,
  val radiusX: Float,
  val radiusY: Float,
  val radiusZ: Float,
  val tiltAngleDeg: Float,
  val colorHex: Long,
  val fiberPoints3D: List<List<Vec3>>,
)

data class IvTargetSite(
  val id: String,
  val veinId: String,
  val titleFa: String,
  val subtitleFa: String,
  val position3D: Vec3,
  val suitability: IvSuitability,
  val recommendedGauge: String,
  val optimalAngleMin: Float,
  val optimalAngleMax: Float,
  val targetDepthMm: Float,
  val clinicalTipFa: String,
)

enum class VeinColorPreset(
  val labelFa: String,
  val primaryColor: Color,
  val highlightColor: Color,
  val shadowTint: Color,
) {
  CLINICAL_CYAN(
    labelFa = "فیروزه‌ای بالینی",
    primaryColor = Color(0xFF00E5FF),
    highlightColor = Color(0xFFB2F8FF),
    shadowTint = Color(0xFF003B4A),
  ),
  VENOUS_BLUE(
    labelFa = "آبی وریدی",
    primaryColor = Color(0xFF3D8BFF),
    highlightColor = Color(0xFFBAD6FF),
    shadowTint = Color(0xFF0A214D),
  ),
  NIR_EMERALD(
    labelFa = "سبز مادون قرمز",
    primaryColor = Color(0xFF00E676),
    highlightColor = Color(0xFFB9F6CA),
    shadowTint = Color(0xFF05381F),
  ),
  ARTERIAL_CRIMSON(
    labelFa = "قرمز کنتراست",
    primaryColor = Color(0xFFFF4D6D),
    highlightColor = Color(0xFFFFCCD5),
    shadowTint = Color(0xFF4D0815),
  ),
  DIAGNOSTIC_VIOLET(
    labelFa = "بنفش تشخیصی",
    primaryColor = Color(0xFFB388FF),
    highlightColor = Color(0xFFEDE7F6),
    shadowTint = Color(0xFF28124D),
  ),
  AMBER_GOLD(
    labelFa = "طلایی آموزشی",
    primaryColor = Color(0xFFFFCA28),
    highlightColor = Color(0xFFFFF3CD),
    shadowTint = Color(0xFF4D3800),
  ),
}

enum class LightingEnvironment(
  val labelFa: String,
  val ambientMultiplier: Float,
  val shadowOpacity: Float,
  val tintOverlay: Color,
  val glowBoost: Float,
) {
  CLINICAL_ROOM(
    labelFa = "نور کلینیک",
    ambientMultiplier = 1.0f,
    shadowOpacity = 0.55f,
    tintOverlay = Color(0x00000000),
    glowBoost = 1.0f,
  ),
  LOW_LIGHT(
    labelFa = "نور کم / شب",
    ambientMultiplier = 0.72f,
    shadowOpacity = 0.78f,
    tintOverlay = Color(0x3304101C),
    glowBoost = 1.45f,
  ),
  SURGICAL_BRIGHT(
    labelFa = "نور جراحی",
    ambientMultiplier = 1.35f,
    shadowOpacity = 0.42f,
    tintOverlay = Color(0x18FFFFFF),
    glowBoost = 0.85f,
  ),
  NIR_INFRARED(
    labelFa = "مادون قرمز NIR",
    ambientMultiplier = 0.9f,
    shadowOpacity = 0.85f,
    tintOverlay = Color(0x4400261E),
    glowBoost = 1.65f,
  ),
}

enum class ArViewMode(val labelFa: String) {
  AUTO_TRACK("ردیابی خودکار دست و ساعد"),
  DORSAL_HAND_WRIST("پشت دست و مچ"),
  VOLAR_FOREARM("ساعد قدامی"),
}

enum class BaseAnatomyStyle(val labelFa: String, val subtitleFa: String) {
  NATURAL_SKIN("پوست طبیعی", "نمایش رگ‌ها زیر پوست نیمه‌شفاف"),
  MUSCULAR_ATLAS("اطلس ماهیچه‌ای", "نمایش ماهیچه‌ها و عروق عبوری"),
  ANGIOGRAPHY("آنژیوگرافی خالص", "تمرکز حداکثری بر شبکه عروقی"),
}

enum class AnatomySection(
  val labelFa: String,
  val shortLabelFa: String,
  val descriptionFa: String,
  val focusYawDeg: Float,
  val focusPitchDeg: Float,
  val focusZoom: Float,
  val yMin: Float,
  val yMax: Float,
) {
  FULL_ARM(
    labelFa = "تمام دست و ساعد",
    shortLabelFa = "نمای کامل",
    descriptionFa = "نمایش یکپارچه از چین آرنج تا نوک انگشتان",
    focusYawDeg = 180f,
    focusPitchDeg = 8f,
    focusZoom = 1.05f,
    yMin = -1.1f,
    yMax = 1.1f,
  ),
  DORSAL_HAND(
    labelFa = "بخش پشت دست",
    shortLabelFa = "پشت دست",
    descriptionFa = "قوس وریدی پشت دست و رگ‌های متاکارپال",
    focusYawDeg = 180f,
    focusPitchDeg = 14f,
    focusZoom = 1.55f,
    yMin = 0.08f,
    yMax = 0.72f,
  ),
  WRIST_REGION(
    labelFa = "بخش مچ دست",
    shortLabelFa = "مچ دست",
    descriptionFa = "شبکه مچ، انشعاب سفالیک فرعی و شریان رادیال",
    focusYawDeg = 155f,
    focusPitchDeg = 6f,
    focusZoom = 1.65f,
    yMin = -0.32f,
    yMax = 0.22f,
  ),
  FOREARM_VOLAR(
    labelFa = "بخش ساعد میانی",
    shortLabelFa = "ساعد",
    descriptionFa = "وریدهای سفالیک، بازیلیک و مدین ساعد روی ماهیچه‌ها",
    focusYawDeg = 0f,
    focusPitchDeg = 6f,
    focusZoom = 1.45f,
    yMin = -0.82f,
    yMax = -0.15f,
  ),
  CUBITAL_FOSSA(
    labelFa = "بخش چین آرنج",
    shortLabelFa = "چین آرنج",
    descriptionFa = "ورید مدین کوبیتال (اصلی‌ترین نقطه خون‌گیری و سرم)",
    focusYawDeg = 0f,
    focusPitchDeg = 12f,
    focusZoom = 1.68f,
    yMin = -1.05f,
    yMax = -0.65f,
  ),
}

data class SimulationSettings(
  val veinColorPreset: VeinColorPreset = VeinColorPreset.CLINICAL_CYAN,
  val customHueShift: Float = 0f, // -180..180 optional fine hue offset
  val veinWidthScale: Float = 1.15f, // 0.6f .. 2.4f
  val prominenceIntensity: Float = 0.84f, // 0f .. 1f (3D elevation & shadow)
  val skinTransparency: Float = 0.50f, // 0f .. 1f
  val handShadowClarity: Float = 0.78f, // 0f .. 1f (light-blue hand shadow & skin texture clarity)
  val showHandContour: Boolean = true, // crisp outline around hand and fingers
  val lightIntensity: Float = 0.90f, // 0.3f .. 1.5f
  val lightingEnvironment: LightingEnvironment = LightingEnvironment.CLINICAL_ROOM,
  val baseAnatomyStyle: BaseAnatomyStyle = BaseAnatomyStyle.NATURAL_SKIN,
  val activeSection: AnatomySection = AnatomySection.FULL_ARM,
  val showSkinLayer: Boolean = true,
  val showSuperficialVeins: Boolean = true,
  val showMuscleLayer: Boolean = false,
  val showDeepVessels: Boolean = true,
  val emphasizeTargetVeins: Boolean = true,
  val showAnatomicalLabels: Boolean = true,
  val showIvMarkers: Boolean = true,
  val enableCvEnhancement: Boolean = true,
  val arViewMode: ArViewMode = ArViewMode.AUTO_TRACK,
  val vrIpdNormalized: Float = 0.5f, // 0f (56mm) .. 1f (74mm)
  val vrLensDistortion: Float = 0.75f,
  val vrUseGyroscope: Boolean = true,
  val vrPassthroughCamera: Boolean = true,
)

enum class SyringeFeedbackStatus {
  READY,
  OPTIMAL_FLASHBACK,
  SHALLOW_MISS,
  TOO_DEEP_BLOW,
  ARTERY_WARNING,
  ANGLE_SUBOPTIMAL,
}

data class SyringeState(
  val isEnabled: Boolean = false,
  val normX: Float = 0.52f,
  val normY: Float = 0.48f,
  val angleDegrees: Float = 22f, // 5° .. 60°
  val depthMm: Float = 2.6f, // 0 .. 10 mm
  val selectedGauge: String = "20G (صورتی)",
  val feedbackStatus: SyringeFeedbackStatus = SyringeFeedbackStatus.READY,
  val matchedVeinNameFa: String? = null,
  val feedbackMessageFa: String = "سرنگ را روی یکی از نقاط نشانگر سرم قرار دهید",
  val accuracyScore: Int = 0,
)
