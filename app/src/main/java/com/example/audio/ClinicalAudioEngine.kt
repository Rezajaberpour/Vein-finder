package com.example.audio

import android.content.Context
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
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val _isMuted = MutableStateFlow(false)
  val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

  private val _ttsReady = MutableStateFlow(false)
  val ttsReady: StateFlow<Boolean> = _ttsReady.asStateFlow()

  private val _ttsLocaleLabel = MutableStateFlow("در حال راه‌اندازی صدا...")
  val ttsLocaleLabel: StateFlow<String> = _ttsLocaleLabel.asStateFlow()

  private var tts: TextToSpeech? = null
  private var lastSpokenText: String = ""
  private var lastSpokenTimeMs: Long = 0L

  init {
    try {
      tts =
        TextToSpeech(context.applicationContext) { status ->
          if (status == TextToSpeech.SUCCESS) {
            val engine = tts
            if (engine != null) {
              val faIran = Locale("fa", "IR")
              val faOnly = Locale("fa")
              val resIran = engine.setLanguage(faIran)
              if (resIran != TextToSpeech.LANG_MISSING_DATA && resIran != TextToSpeech.LANG_NOT_SUPPORTED) {
                _ttsReady.value = true
                _ttsLocaleLabel.value = "گوینده فارسی (fa-IR) فعال"
              } else {
                val resFa = engine.setLanguage(faOnly)
                if (resFa != TextToSpeech.LANG_MISSING_DATA && resFa != TextToSpeech.LANG_NOT_SUPPORTED) {
                  _ttsReady.value = true
                  _ttsLocaleLabel.value = "گوینده فارسی (fa) فعال"
                } else {
                  engine.setLanguage(Locale.US)
                  _ttsReady.value = true
                  _ttsLocaleLabel.value = "صدا فعال (جایگزین بدون بسته فارسی)"
                }
              }
              engine.setSpeechRate(0.95f)
            }
          } else {
            _ttsReady.value = false
            _ttsLocaleLabel.value = "افکت صوتی بالینی فعال (TTS غیرفعال)"
          }
        }
    } catch (e: Exception) {
      Log.w(TAG, "TTS initialization failed", e)
      _ttsLocaleLabel.value = "افکت صوتی بالینی فعال"
    }
  }

  fun toggleMute(): Boolean {
    val next = !_isMuted.value
    _isMuted.value = next
    if (next) {
      tts?.stop()
    }
    return next
  }

  fun speak(text: String, force: Boolean = false) {
    if (_isMuted.value || text.isBlank()) return
    val now = System.currentTimeMillis()
    if (!force && text == lastSpokenText && now - lastSpokenTimeMs < 3500L) return
    lastSpokenText = text
    lastSpokenTimeMs = now

    if (_ttsReady.value) {
      try {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ragbin_${now}")
      } catch (e: Exception) {
        Log.w(TAG, "TTS speak failed", e)
      }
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
