package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AnatomySection
import com.example.model.ArViewMode
import com.example.model.BaseAnatomyStyle
import com.example.model.LightingEnvironment
import com.example.model.SimulationSettings
import com.example.model.VeinColorPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ragbin_prefs")

class PreferencesRepository(private val context: Context) {

  private object Keys {
    val VEIN_COLOR = stringPreferencesKey("vein_color")
    val VEIN_WIDTH = floatPreferencesKey("vein_width")
    val PROMINENCE = floatPreferencesKey("prominence")
    val SKIN_TRANSPARENCY = floatPreferencesKey("skin_transparency")
    val HAND_SHADOW_CLARITY = floatPreferencesKey("hand_shadow_clarity")
    val SHOW_HAND_CONTOUR = booleanPreferencesKey("show_hand_contour")
    val LIGHT_INTENSITY = floatPreferencesKey("light_intensity")
    val LIGHTING_ENV = stringPreferencesKey("lighting_env")
    val BASE_STYLE = stringPreferencesKey("base_style")
    val ACTIVE_SECTION = stringPreferencesKey("active_section")
    val SHOW_MUSCLES = booleanPreferencesKey("show_muscles")
    val SHOW_DEEP = booleanPreferencesKey("show_deep")
    val EMPHASIZE_VEINS = booleanPreferencesKey("emphasize_veins")
    val SHOW_LABELS = booleanPreferencesKey("show_labels")
    val SHOW_IV_MARKERS = booleanPreferencesKey("show_iv_markers")
    val CV_ENHANCE = booleanPreferencesKey("cv_enhance")
    val AR_VIEW_MODE = stringPreferencesKey("ar_view_mode")
    val VR_IPD = floatPreferencesKey("vr_ipd")
    val BEST_TRAINING_SCORE = intPreferencesKey("best_training_score")
    val COMPLETED_SITES_COUNT = intPreferencesKey("completed_sites_count")
  }

  val settingsFlow: Flow<SimulationSettings> =
    context.dataStore.data.map { prefs ->
      SimulationSettings(
        veinColorPreset =
          prefs[Keys.VEIN_COLOR]?.let { runCatching { VeinColorPreset.valueOf(it) }.getOrNull() }
            ?: VeinColorPreset.CLINICAL_CYAN,
        veinWidthScale = prefs[Keys.VEIN_WIDTH] ?: 1.15f,
        prominenceIntensity = prefs[Keys.PROMINENCE] ?: 0.84f,
        skinTransparency = prefs[Keys.SKIN_TRANSPARENCY] ?: 0.50f,
        handShadowClarity = prefs[Keys.HAND_SHADOW_CLARITY] ?: 0.78f,
        showHandContour = prefs[Keys.SHOW_HAND_CONTOUR] ?: true,
        lightIntensity = prefs[Keys.LIGHT_INTENSITY] ?: 0.90f,
        lightingEnvironment =
          prefs[Keys.LIGHTING_ENV]?.let {
            runCatching { LightingEnvironment.valueOf(it) }.getOrNull()
          } ?: LightingEnvironment.CLINICAL_ROOM,
        baseAnatomyStyle =
          prefs[Keys.BASE_STYLE]?.let {
            runCatching { BaseAnatomyStyle.valueOf(it) }.getOrNull()
          } ?: BaseAnatomyStyle.NATURAL_SKIN,
        activeSection =
          prefs[Keys.ACTIVE_SECTION]?.let {
            runCatching { AnatomySection.valueOf(it) }.getOrNull()
          } ?: AnatomySection.FULL_ARM,
        showMuscleLayer = prefs[Keys.SHOW_MUSCLES] ?: false,
        showDeepVessels = prefs[Keys.SHOW_DEEP] ?: true,
        emphasizeTargetVeins = prefs[Keys.EMPHASIZE_VEINS] ?: true,
        showAnatomicalLabels = prefs[Keys.SHOW_LABELS] ?: true,
        showIvMarkers = prefs[Keys.SHOW_IV_MARKERS] ?: true,
        enableCvEnhancement = prefs[Keys.CV_ENHANCE] ?: true,
        arViewMode =
          prefs[Keys.AR_VIEW_MODE]?.let { runCatching { ArViewMode.valueOf(it) }.getOrNull() }
            ?: ArViewMode.AUTO_TRACK,
        vrIpdNormalized = prefs[Keys.VR_IPD] ?: 0.5f,
      )
    }

  val bestTrainingScoreFlow: Flow<Int> =
    context.dataStore.data.map { it[Keys.BEST_TRAINING_SCORE] ?: 0 }

  suspend fun saveSettings(settings: SimulationSettings) {
    context.dataStore.edit { prefs ->
      prefs[Keys.VEIN_COLOR] = settings.veinColorPreset.name
      prefs[Keys.VEIN_WIDTH] = settings.veinWidthScale
      prefs[Keys.PROMINENCE] = settings.prominenceIntensity
      prefs[Keys.SKIN_TRANSPARENCY] = settings.skinTransparency
      prefs[Keys.HAND_SHADOW_CLARITY] = settings.handShadowClarity
      prefs[Keys.SHOW_HAND_CONTOUR] = settings.showHandContour
      prefs[Keys.LIGHT_INTENSITY] = settings.lightIntensity
      prefs[Keys.LIGHTING_ENV] = settings.lightingEnvironment.name
      prefs[Keys.BASE_STYLE] = settings.baseAnatomyStyle.name
      prefs[Keys.ACTIVE_SECTION] = settings.activeSection.name
      prefs[Keys.SHOW_MUSCLES] = settings.showMuscleLayer
      prefs[Keys.SHOW_DEEP] = settings.showDeepVessels
      prefs[Keys.EMPHASIZE_VEINS] = settings.emphasizeTargetVeins
      prefs[Keys.SHOW_LABELS] = settings.showAnatomicalLabels
      prefs[Keys.SHOW_IV_MARKERS] = settings.showIvMarkers
      prefs[Keys.CV_ENHANCE] = settings.enableCvEnhancement
      prefs[Keys.AR_VIEW_MODE] = settings.arViewMode.name
      prefs[Keys.VR_IPD] = settings.vrIpdNormalized
    }
  }

  suspend fun recordTrainingScore(score: Int) {
    context.dataStore.edit { prefs ->
      val currentBest = prefs[Keys.BEST_TRAINING_SCORE] ?: 0
      if (score > currentBest) {
        prefs[Keys.BEST_TRAINING_SCORE] = score
      }
      prefs[Keys.COMPLETED_SITES_COUNT] = (prefs[Keys.COMPLETED_SITES_COUNT] ?: 0) + 1
    }
  }
}
