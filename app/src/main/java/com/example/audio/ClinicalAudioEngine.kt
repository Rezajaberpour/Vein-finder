package com.example.audio

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "ClinicalAudio"

enum class ClinicalSoundEffect {
  FLASHBACK_SUCCESS,
  ARTERY_WARNING,
  SYRINGE_TICK,
  LAYER_SWITCH,
}

class ClinicalAudioEngine(context: Context) {
  private val appContext = context.applicationContext
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val _isMuted = MutableStateFlow(false)
  val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

  private val _ttsReady = MutableStateFlow(false)
  val ttsReady: StateFlow<Boolean> = _ttsReady.asStateFlow()

  private val _hasPersianVoice = MutableStateFlow(false)
  val hasPersianVoice: StateFlow<Boolean> = _hasPersianVoice.asStateFlow()

  private val _ttsLocaleLabel = MutableStateFlow("در حال راه‌اندازی سخنگوی فارسی...")
  val ttsLocaleLabel: StateFlow<String> = _ttsLocaleLabel.asStateFlow()

  private var tts: TextToSpeech? = null
  private var triedGoogleEngineFallback = false
  private var lastSpokenText: String = ""
  private var lastSpokenTimeMs: Long = 0L

  init {
    initTtsEngine(enginePackage = null)
  }

  private fun initTtsEngine(enginePackage: String?) {
    try {
      tts?.shutdown()
      tts =
        if (enginePackage != null) {
          TextToSpeech(appContext, { status -> onTtsInitStatus(status) }, enginePackage)
        } else {
          TextToSpeech(appContext) { status -> onTtsInitStatus(status) }
        }
    } catch (e: Exception) {
      Log.w(TAG, "TTS initialization failed", e)
      _ttsReady.value = false
      _hasPersianVoice.value = false
      _ttsLocaleLabel.value = "افکت صوتی بالینی فعال (سخنگو در دسترس نیست)"
    }
  }

  private fun onTtsInitStatus(status: Int) {
    val engine = tts
    if (status != TextToSpeech.SUCCESS || engine == null) {
      _ttsReady.value = false
      _hasPersianVoice.value = false
      _ttsLocaleLabel.value = "افکت صوتی بالینی فعال (TTS غیرفعال)"
      return
    }

    try {
      engine.setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_MEDIA)
          .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
          .build()
      )
      engine.setSpeechRate(0.95f)
      engine.setPitch(1.0f)

      val faIran = Locale("fa", "IR")
      val faOnly = Locale("fa")

      // 1. Try explicit voices list first for best Persian voice match
      val matchedVoice =
        runCatching { engine.voices }
          .getOrNull()
          ?.filter { it.locale.language.equals("fa", ignoreCase = true) }
          ?.sortedBy { if (it.isNetworkConnectionRequired) 1 else 0 }
          ?.firstOrNull()

      if (matchedVoice != null) {
        engine.voice = matchedVoice
        engine.language = matchedVoice.locale
        _ttsReady.value = true
        _hasPersianVoice.value = true
        _ttsLocaleLabel.value = "سخنگوی فارسی (${matchedVoice.locale.toLanguageTag()}) فعال"
        return
      }

      // 2. Try setLanguage for fa-IR / fa
      val resIran = engine.setLanguage(faIran)
      if (resIran != TextToSpeech.LANG_MISSING_DATA && resIran != TextToSpeech.LANG_NOT_SUPPORTED) {
        _ttsReady.value = true
        _hasPersianVoice.value = true
        _ttsLocaleLabel.value = "سخنگوی فارسی (fa-IR) فعال"
        return
      }

      val resFa = engine.setLanguage(faOnly)
      if (resFa != TextToSpeech.LANG_MISSING_DATA && resFa != TextToSpeech.LANG_NOT_SUPPORTED) {
        _ttsReady.value = true
        _hasPersianVoice.value = true
        _ttsLocaleLabel.value = "سخنگوی فارسی (fa) فعال"
        return
      }

      // 3. If default engine lacks Persian, try Google TTS engine explicitly once
      if (!triedGoogleEngineFallback) {
        val hasGoogleTts =
          runCatching { engine.engines }
            .getOrNull()
            ?.any { it.name == "com.google.android.tts" } == true
        val defaultPkg = runCatching { engine.defaultEngine }.getOrNull()
        if (hasGoogleTts && defaultPkg != "com.google.android.tts") {
          triedGoogleEngineFallback = true
          initTtsEngine("com.google.android.tts")
          return
        }
      }

      // 4. Fallback: mark ready for clinical voice prompts while indicating Persian pack missing
      engine.setLanguage(Locale.US)
      _ttsReady.value = true
      _hasPersianVoice.value = false
      _ttsLocaleLabel.value = "بسته صوتی فارسی روی گوشی نصب نیست (برای نصب لمس کنید)"
    } catch (e: Exception) {
      Log.w(TAG, "TTS configuration failed", e)
      _ttsReady.value = false
      _hasPersianVoice.value = false
      _ttsLocaleLabel.value = "خطا در راه‌اندازی سخنگو"
    }
  }

  fun requestInstallPersianVoice(context: Context) {
    runCatching {
      val installIntent =
        Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      context.startActivity(installIntent)
    }
  }

  fun toggleMute(): Boolean {
    val next = !_isMuted.value
    _isMuted.value = next
    if (next) {
      tts?.stop()
    } else {
      playEffect(ClinicalSoundEffect.LAYER_SWITCH)
      speak("سخنگوی فارسی رگ‌بین فعال شد.", force = true)
    }
    return next
  }

  fun speakTest() {
    if (_isMuted.value) {
      _isMuted.value = false
    }
    playEffect(ClinicalSoundEffect.FLASHBACK_SUCCESS)
    speak(
      "سخنگوی فارسی رگ‌بین فعال است. دست یا ساعد را در مقابل دوربین قرار دهید تا سیاهرگ‌ها مشخص شوند.",
      force = true,
    )
  }

  fun speak(text: String, force: Boolean = false) {
    if (_isMuted.value || text.isBlank()) return
    val now = System.currentTimeMillis()
    if (!force && text == lastSpokenText && now - lastSpokenTimeMs < 3500L) return
    lastSpokenText = text
    lastSpokenTimeMs = now

    if (_ttsReady.value) {
      try {
        val spoken =
          if (_hasPersianVoice.value) {
            text
          } else {
            // If OS lacks a Persian TTS voice pack, convert key clinical status to audible cues
            // so the speaker still provides vocal feedback rather than silent failure.
            toPhoneticClinicalCue(text)
          }
        tts?.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "ragbin_${now}")
      } catch (e: Exception) {
        Log.w(TAG, "TTS speak failed", e)
      }
    }
  }

  private fun toPhoneticClinicalCue(faText: String): String {
    return when {
      faText.contains("فلاش‌بک") || faText.contains("موفق") ->
        "Flashback confirmed. Vein cannulation successful."
      faText.contains("شریان") || faText.contains("ممنوع") || faText.contains("خطر") ->
        "Warning. Deep artery nearby. Avoid cannulation."
      faText.contains("سفالیک") -> "Cephalic vein selected."
      faText.contains("مدین کوبیتال") -> "Median cubital vein selected."
      faText.contains("بازیلیک") -> "Basilic vein selected. Use caution."
      faText.contains("قوس وریدی") -> "Dorsal venous arch selected."
      faText.contains("سرنگ") -> "Virtual syringe active. Align bevel over target vein."
      faText.contains("دست شناسایی") -> "Hand detected. Superficial veins highlighted."
      else -> "Rag bin Persian voice guide active."
    }
  }

  fun playEffect(effect: ClinicalSoundEffect) {
    if (_isMuted.value) return
    scope.launch {
      try {
        when (effect) {
          ClinicalSoundEffect.FLASHBACK_SUCCESS -> {
            playTone(freqHz = 660.0, durationMs = 95)
            playTone(freqHz = 880.0, durationMs = 160)
          }
          ClinicalSoundEffect.ARTERY_WARNING -> {
            playTone(freqHz = 340.0, durationMs = 110)
            playTone(freqHz = 280.0, durationMs = 150)
          }
          ClinicalSoundEffect.SYRINGE_TICK -> {
            playTone(freqHz = 1040.0, durationMs = 35)
          }
          ClinicalSoundEffect.LAYER_SWITCH -> {
            playTone(freqHz = 520.0, durationMs = 60)
          }
        }
      } catch (e: Exception) {
        Log.w(TAG, "AudioTrack tone failed", e)
      }
    }
  }

  private fun playTone(freqHz: Double, durationMs: Int) {
    val sampleRate = 22050
    val numSamples = (sampleRate * durationMs) / 1000
    val samples = ShortArray(numSamples)
    for (i in 0 until numSamples) {
      val env = exp(-4.0 * i / numSamples)
      val angle = 2.0 * PI * i * freqHz / sampleRate
      samples[i] = (sin(angle) * env * Short.MAX_VALUE * 0.35).toInt().toShort()
    }

    val track =
      AudioTrack.Builder()
        .setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        )
        .setAudioFormat(
          AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        )
        .setBufferSizeInBytes(samples.size * 2)
        .setTransferMode(AudioTrack.MODE_STATIC)
        .build()

    track.write(samples, 0, samples.size)
    track.play()
    Thread.sleep(durationMs.toLong() + 15L)
    track.stop()
    track.release()
  }

  fun release() {
    try {
      tts?.stop()
      tts?.shutdown()
    } catch (_: Exception) {
    }
  }
}
