package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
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

sealed interface AiSupervisorUiState {
  data object Idle : AiSupervisorUiState
  data object Loading : AiSupervisorUiState
  data class Streaming(val text: String) : AiSupervisorUiState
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
  val cameraBitmap: Bitmap?,
)

class ClinicalAiSupervisor {

  private val supervisorInstruction =
    content {
      text(
        """
        شما «ناظر هوشمند بالینی رگ‌بین» هستید؛ یک استاد پرستاری و آناتومی عروق دست و ساعد.
        وظیفه شما نظارت دقیق بر مراحل رگ‌گیری، تزریق و اتصال سرم (IV Cannulation) است.
        همیشه به زبان فارسی روان، دقیق، حرفه‌ای و مختصر (حداکثر ۴ تا ۶ خط کاربردی) پاسخ دهید:
        ۱) وضعیت فعلی (زاویه، عمق، رگ انتخاب‌شده و بخش آناتومیک) را ارزیابی کنید.
        ۲) خطاهای احتمالی (خطر شریان رادیال/اولنار، پاره شدن دیواره خلفی رگ، زاویه نامناسب) را هشدار دهید.
        ۳) گام بعدی دقیق و عملی را پیشنهاد دهید.
        """.trimIndent()
      )
    }

  private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      systemInstruction = supervisorInstruction,
      generationConfig =
        generationConfig {
          thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
    )

  private val primaryModel by lazy {
    createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackModel by lazy {
    createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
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

  private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out; falling back to gemini-3.5-flash-lite", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) throw e
      Log.w(TAG, "Primary model transient failure; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
  }

  suspend fun streamSupervision(
    snapshot: ProcedureSnapshot,
    userQuestion: String?,
    onChunk: (String) -> Unit,
  ): String {
    val promptText = buildString {
      appendLine("گزارش لحظه‌ای وضعیت شبیه‌ساز:")
      appendLine("- حالت نمایش: ${snapshot.modeLabel}")
      appendLine("- بخش آناتومیک فعال: ${snapshot.activeSectionFa}")
      appendLine("- لایه‌های روشن: ${snapshot.visibleLayersFa}")
      appendLine("- ردیابی بینایی ماشین: ${snapshot.trackingSource}")
      appendLine("- رگ انتخابی: ${snapshot.selectedVeinFa ?: "هنوز رگی انتخاب نشده"}")
      if (snapshot.syringeActive) {
        appendLine("- سرنگ مجازی: فعال | زاویه=${snapshot.syringeAngleDeg.toInt()}° | عمق=${String.format("%.1f", snapshot.syringeDepthMm)} mm")
        appendLine("- وضعیت سرنگ: ${snapshot.syringeStatusFa}")
      } else {
        appendLine("- سرنگ مجازی: غیرفعال")
      }
      if (!userQuestion.isNullOrBlank()) {
        appendLine("سوال کاربر/کارآموز: $userQuestion")
      } else {
        appendLine("لطفاً نظارت کامل بالینی، اشکال‌زدایی تکنیک و پیشنهاد گام بعدی را ارائه دهید.")
      }
    }

    val safeBitmap = snapshot.cameraBitmap?.let { bmp ->
      if (bmp.width > 512 || bmp.height > 512) {
        Bitmap.createScaledBitmap(bmp, 360, (360f * bmp.height / bmp.width).toInt().coerceAtLeast(1), true)
      } else {
        bmp
      }
    }

    val inputContent = content {
      if (safeBitmap != null) {
        image(safeBitmap)
      }
      text(promptText)
    }

    return runWithFallback { model ->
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
}
