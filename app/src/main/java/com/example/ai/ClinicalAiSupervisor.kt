package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "ClinicalAiSupervisor"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES =
  listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
  )

enum class PatientClinicalProfile(val labelFa: String, val clinicalNoteFa: String) {
  STANDARD_ADULT("بیمار بزرگسال", "وریدهای نرمال، سرم‌تراپی روتین"),
  GERIATRIC_FRAGILE("سالمند / رگ شکننده", "ریسک هماتوم بالا، زاویه کم و فشار ملایم"),
  EMERGENCY_TRAUMA("اورژانسی / شوک", "نیاز به کاتتر بزرگ ۱۸G در چین آرنج یا سفالیک"),
  PEDIATRIC_FINE("کودک / رگ ظریف", "نیاز به آنژیوکت ۲۲G–۲۴G و تثبیت دقیق"),
}

data class HealthcareAssessment(
  val safetyLevel: String, // SAFE_OPTIMAL, CAUTION_ADJUST, HIGH_RISK_STOP
  val safetyHeadlineFa: String,
  val recommendedVeinAndGaugeFa: String,
  val techniqueEvaluationFa: String,
  val protocolChecklist: List<String>,
  val anatomicalWarnings: List<String>,
  val nextActionFa: String,
)

sealed interface AiSupervisorUiState {
  data object Idle : AiSupervisorUiState
  data object Loading : AiSupervisorUiState
  data class Streaming(val text: String) : AiSupervisorUiState
  data class StructuredSuccess(val assessment: HealthcareAssessment) : AiSupervisorUiState
  data class Success(val text: String) : AiSupervisorUiState
  data class Error(val message: String) : AiSupervisorUiState
}

data class ProcedureSnapshot(
  val modeLabel: String,
  val activeSectionFa: String,
  val selectedVeinFa: String?,
  val syringeActive: Boolean,
  val syringeAngleDeg: Float,
  val syringeDepthMm: Float,
  val syringeStatusFa: String,
  val visibleLayersFa: String,
  val trackingSource: String,
  val patientProfile: PatientClinicalProfile,
  val cameraBitmap: Bitmap?,
)

class ClinicalAiSupervisor {

  private val supervisorInstruction =
    content {
      text(
        """
        شما «ناظر هوشمند بالینی رگ‌بین» هستید که بر پایه استانداردهای جهانی پرستاری تزریقات (INS و WHO) و آناتومی بالینی عروق دست و ساعد عمل می‌کنید.
        همیشه به زبان فارسی علمی، دقیق، دلسوزانه و کاربردی پاسخ دهید.
        توجه ویژه به ایمنی بیمار، جلوگیری از سوراخ شدن شریان رادیال/اولنار، پیشگیری از آسیب عصب مدین، انتخاب سایز مناسب آنژیوکت (Gauge) بر اساس پروفایل بیمار، زاویه و عمق ورود سوزن و گام‌های استریل داشته باشید.
        این ابزار آموزشی و شبیه‌ساز بالینی است و جایگزین قضاوت پزشک یا پرستار مسئول در شرایط واقعی نمی‌شود.
        """.trimIndent()
      )
    }

  private val healthcareSchema =
    Schema.obj(
      properties =
        mapOf(
          "safetyLevel" to
            Schema.enumeration(
              values = listOf("SAFE_OPTIMAL", "CAUTION_ADJUST", "HIGH_RISK_STOP"),
              description = "Overall patient safety status for the current venipuncture setup",
            ),
          "safetyHeadlineFa" to
            Schema.string(description = "Short 1-line Persian clinical safety headline"),
          "recommendedVeinAndGaugeFa" to
            Schema.string(
              description = "Best vein and angiocath gauge in Persian for this patient profile"
            ),
          "techniqueEvaluationFa" to
            Schema.string(
              description = "Assessment of needle angle, depth, and anatomical layer alignment in Persian"
            ),
          "protocolChecklist" to
            Schema.array(
              items = Schema.string(),
              description = "3 to 4 concise sequential INS/WHO sterile venipuncture steps in Persian",
            ),
          "anatomicalWarnings" to
            Schema.array(
              items = Schema.string(),
              description = "1 to 3 key nerve, artery, or hematoma warnings in Persian",
            ),
          "nextActionFa" to
            Schema.string(description = "Clear single next action for the trainee in Persian"),
        ),
    )

  private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      systemInstruction = supervisorInstruction,
      generationConfig =
        generationConfig {
          thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
    )

  private fun createHealthcareProtocolModel(
    modelName: String,
    level: ThinkingLevel,
  ): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      systemInstruction = supervisorInstruction,
      generationConfig =
        generationConfig {
          responseMimeType = "application/json"
          responseSchema = healthcareSchema
          maxOutputTokens = 4096
          thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
    )

  private val primaryChatModel by lazy {
    createChatModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackChatModel by lazy {
    createChatModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
  }

  private val primaryHealthcareModel by lazy {
    createHealthcareProtocolModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackHealthcareModel by lazy {
    createHealthcareProtocolModel(
      modelName = "gemini-3.5-flash-lite",
      level = ThinkingLevel.MINIMAL,
    )
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) return true
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    block: suspend (GenerativeModel) -> T,
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out; falling back to gemini-3.5-flash-lite", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) throw e
      Log.w(TAG, "Primary model transient failure; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
  }

  suspend fun assessHealthcareProtocol(snapshot: ProcedureSnapshot): HealthcareAssessment {
    val promptText = buildPromptText(snapshot, userQuestion = null, structured = true)
    val inputContent = buildMultimodalContent(snapshot.cameraBitmap, promptText)

    val jsonString =
      runWithFallback(primaryHealthcareModel, fallbackHealthcareModel) { model ->
        val buffer = StringBuilder()
        model.generateContentStream(inputContent).collect { chunk ->
          buffer.append(chunk.text.orEmpty())
        }
        buffer.toString()
      }

    if (jsonString.isBlank()) {
      throw IllegalStateException("پاسخ ساختاریافته بالینی خالی دریافت شد.")
    }

    val json = JSONObject(jsonString)
    val checklistArr = json.optJSONArray("protocolChecklist")
    val checklist =
      if (checklistArr != null) {
        (0 until checklistArr.length()).map { checklistArr.getString(it) }
      } else {
        emptyList()
      }

    val warningsArr = json.optJSONArray("anatomicalWarnings")
    val warnings =
      if (warningsArr != null) {
        (0 until warningsArr.length()).map { warningsArr.getString(it) }
      } else {
        emptyList()
      }

    return HealthcareAssessment(
      safetyLevel = json.optString("safetyLevel", "CAUTION_ADJUST"),
      safetyHeadlineFa = json.optString("safetyHeadlineFa", "بررسی بالینی تکمیل شد"),
      recommendedVeinAndGaugeFa = json.optString("recommendedVeinAndGaugeFa", ""),
      techniqueEvaluationFa = json.optString("techniqueEvaluationFa", ""),
      protocolChecklist = checklist,
      anatomicalWarnings = warnings,
      nextActionFa = json.optString("nextActionFa", ""),
    )
  }

  suspend fun streamSupervision(
    snapshot: ProcedureSnapshot,
    userQuestion: String?,
    onChunk: (String) -> Unit,
  ): String {
    val promptText = buildPromptText(snapshot, userQuestion, structured = false)
    val inputContent = buildMultimodalContent(snapshot.cameraBitmap, promptText)

    return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
      val accumulated = StringBuilder()
      model.generateContentStream(inputContent).collect { chunk ->
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) {
          accumulated.append(delta)
          onChunk(accumulated.toString())
        }
      }
      accumulated.toString()
    }
  }

  private fun buildPromptText(
    snapshot: ProcedureSnapshot,
    userQuestion: String?,
    structured: Boolean,
  ): String = buildString {
    appendLine("گزارش بالینی شبیه‌ساز رگ‌گیری (استاندارد INS / WHO):")
    appendLine("- پروفایل بیمار: ${snapshot.patientProfile.labelFa} (${snapshot.patientProfile.clinicalNoteFa})")
    appendLine("- حالت نمایش: ${snapshot.modeLabel}")
    appendLine("- بخش آناتومیک فعال: ${snapshot.activeSectionFa}")
    appendLine("- لایه‌های روشن: ${snapshot.visibleLayersFa}")
    appendLine("- ردیابی بینایی ماشین: ${snapshot.trackingSource}")
    appendLine("- رگ انتخابی: ${snapshot.selectedVeinFa ?: "هنوز رگی انتخاب نشده"}")
    if (snapshot.syringeActive) {
      appendLine(
        "- سرنگ مجازی: فعال | زاویه=${snapshot.syringeAngleDeg.toInt()}° | عمق=${String.format("%.1f", snapshot.syringeDepthMm)} mm"
      )
      appendLine("- وضعیت فعلی سرنگ: ${snapshot.syringeStatusFa}")
    } else {
      appendLine("- سرنگ مجازی: غیرفعال")
    }
    if (structured) {
      appendLine("لطفاً ارزیابی جامع پروتکل درمانی، چک‌لیست استریل، رگ و سایز آنژیوکت مناسب و هشدارهای آناتومیک را در قالب JSON تعیین‌شده برگردانید.")
    } else if (!userQuestion.isNullOrBlank()) {
      appendLine("سوال کاربر/کارآموز: $userQuestion")
    } else {
      appendLine("لطفاً نظارت کامل بالینی، اشکال‌زدایی تکنیک و پیشنهاد گام بعدی را ارائه دهید.")
    }
  }

  private fun buildMultimodalContent(cameraBitmap: Bitmap?, promptText: String) = content {
    val safeBitmap =
      cameraBitmap?.let { bmp ->
        if (bmp.width > 512 || bmp.height > 512) {
          Bitmap.createScaledBitmap(
            bmp,
            360,
            (360f * bmp.height / bmp.width).toInt().coerceAtLeast(1),
            true,
          )
        } else {
          bmp
        }
      }
    if (safeBitmap != null) {
      image(safeBitmap)
    }
    text(promptText)
  }
}
