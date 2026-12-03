package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ArViewMode
import com.example.model.LightingEnvironment
import com.example.model.SimulationSettings
import com.example.model.VeinColorPreset
import com.example.ui.theme.ArterialCrimson
import com.example.ui.theme.BiometricCyan
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.InfraredEmerald
import com.example.ui.theme.SurgicalSurface
import com.example.ui.theme.SurgicalSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun ControlDeckPanel(
  settings: SimulationSettings,
  isArMode: Boolean,
  onUpdateSettings: ((SimulationSettings) -> SimulationSettings) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .border(1.dp, BorderSubtle, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    color = SurgicalSurface.copy(alpha = 0.96f),
    tonalElevation = 8.dp,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.Tune,
            contentDescription = null,
            tint = BiometricCyan,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "تنظیمات رگ‌ها، نور و لایه‌های آناتومی",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
          )
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.size(40.dp).testTag("close_controls_btn"),
        ) {
          Icon(Icons.Rounded.Close, contentDescription = "بستن", tint = TextSecondary)
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Section 1: Layered Anatomy (Skin, Muscles, Superficial Veins, Deep Arteries)
      Text(
        text = "لایه‌های آناتومیک (پوست، ماهیچه و عروق عبوری)",
        style = MaterialTheme.typography.labelLarge,
        color = BiometricCyan,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        LayerChip(
          label = "ماهیچه‌ها",
          selected = settings.showMuscleLayer,
          accentColor = Color(0xFFE57373),
          testTag = "layer_muscles_chip",
          onClick = { onUpdateSettings { it.copy(showMuscleLayer = !it.showMuscleLayer) } },
        )
        LayerChip(
          label = "سیاهرگ‌های سطحی",
          selected = settings.showSuperficialVeins,
          accentColor = BiometricCyan,
          testTag = "layer_veins_chip",
          onClick = {
            onUpdateSettings { it.copy(showSuperficialVeins = !it.showSuperficialVeins) }
          },
        )
        LayerChip(
          label = "شریان عمقی",
          selected = settings.showDeepVessels,
          accentColor = ArterialCrimson,
          testTag = "layer_arteries_chip",
          onClick = { onUpdateSettings { it.copy(showDeepVessels = !it.showDeepVessels) } },
        )
        LayerChip(
          label = "لایه پوست",
          selected = settings.showSkinLayer,
          accentColor = Color(0xFFD8A58B),
          testTag = "layer_skin_chip",
          onClick = { onUpdateSettings { it.copy(showSkinLayer = !it.showSkinLayer) } },
        )
      }

      if (isArMode) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = "ناحیه اسکن دوربین",
          style = MaterialTheme.typography.labelLarge,
          color = BiometricCyan,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ArViewMode.entries.forEach { mode ->
            FilterChip(
              selected = settings.arViewMode == mode,
              onClick = { onUpdateSettings { it.copy(arViewMode = mode) } },
              label = { Text(mode.labelFa, style = MaterialTheme.typography.labelMedium) },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = BiometricCyan.copy(alpha = 0.22f),
                  selectedLabelColor = BiometricCyan,
                ),
            )
          }
        }
      }

      HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = BorderSubtle)

      // Section 2: Vein Color Presets & Hue
      Text(
        text = "رنگ خطوط رگ‌ها",
        style = MaterialTheme.typography.labelLarge,
        color = TextPrimary,
      )
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        VeinColorPreset.entries.forEach { preset ->
          val selected = settings.veinColorPreset == preset
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
              Modifier.clip(RoundedCornerShape(12.dp))
                .clickable {
                  onUpdateSettings { it.copy(veinColorPreset = preset, customHueShift = 0f) }
                }
                .padding(4.dp)
                .testTag("vein_color_${preset.name}"),
          ) {
            Box(
              modifier =
                Modifier.size(36.dp)
                  .clip(CircleShape)
                  .background(preset.primaryColor)
                  .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) Color.White else BorderSubtle,
                    shape = CircleShape,
                  ),
              contentAlignment = Alignment.Center,
            ) {
              if (selected) {
                Icon(
                  imageVector = Icons.Rounded.Check,
                  contentDescription = preset.labelFa,
                  tint = Color.Black,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = preset.labelFa,
              style = MaterialTheme.typography.labelSmall,
              color = if (selected) BiometricCyan else TextSecondary,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Section 3: Sliders (Width, Prominence & Shadow, Skin Transparency, Light Intensity)
      LabeledSlider(
        title = "عرض خطوط رگ‌ها",
        valueText = "${String.format("%.1f", settings.veinWidthScale)}x",
        value = settings.veinWidthScale,
        range = 0.6f..2.4f,
        testTag = "slider_vein_width",
        onValueChange = { v -> onUpdateSettings { it.copy(veinWidthScale = v) } },
      )

      LabeledSlider(
        title = "شدت برجستگی و سایه‌های طبیعی",
        valueText = "${(settings.prominenceIntensity * 100).roundToInt()}%",
        value = settings.prominenceIntensity,
        range = 0f..1f,
        testTag = "slider_prominence",
        onValueChange = { v -> onUpdateSettings { it.copy(prominenceIntensity = v) } },
      )

      LabeledSlider(
        title = "وضوح سایه آبی و بافت دست",
        valueText = "${(settings.handShadowClarity * 100).roundToInt()}%",
        value = settings.handShadowClarity,
        range = 0f..1f,
        testTag = "slider_hand_clarity",
        onValueChange = { v -> onUpdateSettings { it.copy(handShadowClarity = v) } },
      )

      LabeledSlider(
        title = "شفافیت پوست",
        valueText = "${(settings.skinTransparency * 100).roundToInt()}%",
        value = settings.skinTransparency,
        range = 0f..1f,
        testTag = "slider_skin_transparency",
        onValueChange = { v -> onUpdateSettings { it.copy(skinTransparency = v) } },
      )

      LabeledSlider(
        title = "شدت نور محیطی",
        valueText = "${(settings.lightIntensity * 100).roundToInt()}%",
        value = settings.lightIntensity,
        range = 0.3f..1.5f,
        testTag = "slider_light_intensity",
        onValueChange = { v -> onUpdateSettings { it.copy(lightIntensity = v) } },
      )

      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "شرایط نوری و فیلتر محیط",
        style = MaterialTheme.typography.labelLarge,
        color = TextPrimary,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        LightingEnvironment.entries.forEach { env ->
          FilterChip(
            selected = settings.lightingEnvironment == env,
            onClick = { onUpdateSettings { it.copy(lightingEnvironment = env) } },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.BrightnessHigh,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            label = { Text(env.labelFa, style = MaterialTheme.typography.labelMedium) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = BiometricCyan.copy(alpha = 0.22f),
                selectedLabelColor = BiometricCyan,
              ),
          )
        }
      }

      HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = BorderSubtle)

      // Section 4: Educational & Clinical Toggles
      ToggleRow(
        icon = Icons.Rounded.Layers,
        title = "لایه خطی دور دست و انگشتان",
        subtitle = "نمایش واضح کادر خطی اطراف دست و انگشتان",
        checked = settings.showHandContour,
        testTag = "toggle_hand_contour",
        onCheckedChange = { c -> onUpdateSettings { it.copy(showHandContour = c) } },
      )
      ToggleRow(
        icon = Icons.Rounded.AutoAwesome,
        title = "وضوح بیشتر سیاهرگ‌های رگ‌گیری",
        subtitle = "تمرکز آموزشی روی رگ‌های مناسب سرم",
        checked = settings.emphasizeTargetVeins,
        testTag = "toggle_vein_emphasis",
        onCheckedChange = { c -> onUpdateSettings { it.copy(emphasizeTargetVeins = c) } },
      )
      ToggleRow(
        icon = Icons.Rounded.MedicalServices,
        title = "نشانگرهای ویژه اتصال سرم",
        subtitle = "علامت‌گذاری نقاط مجاز و احتیاط برای کارآموزان",
        checked = settings.showIvMarkers,
        testTag = "toggle_iv_markers",
        onCheckedChange = { c -> onUpdateSettings { it.copy(showIvMarkers = c) } },
      )
      ToggleRow(
        icon = Icons.Rounded.Label,
        title = "نام‌گذاری آناتومیک عروق",
        subtitle = "نمایش نام فارسی و لاتین رگ‌ها",
        checked = settings.showAnatomicalLabels,
        testTag = "toggle_labels",
        onCheckedChange = { c -> onUpdateSettings { it.copy(showAnatomicalLabels = c) } },
      )
      if (isArMode) {
        ToggleRow(
          icon = Icons.Rounded.Opacity,
          title = "فیلتر بینایی ماشین (رگ‌یاب نوری)",
          subtitle = "تقویت کنتراست هموگلوبین روی پوست دوربین",
          checked = settings.enableCvEnhancement,
          testTag = "toggle_cv_enhance",
          onCheckedChange = { c -> onUpdateSettings { it.copy(enableCvEnhancement = c) } },
        )
      }
      Spacer(modifier = Modifier.height(10.dp))
    }
  }
}

@Composable
private fun LayerChip(
  label: String,
  selected: Boolean,
  accentColor: Color,
  testTag: String,
  onClick: () -> Unit,
) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    modifier = Modifier.testTag(testTag),
    leadingIcon = {
      Icon(
        imageVector = Icons.Rounded.Layers,
        contentDescription = null,
        modifier = Modifier.size(16.dp),
        tint = if (selected) accentColor else TextSecondary,
      )
    },
    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
    colors =
      FilterChipDefaults.filterChipColors(
        selectedContainerColor = accentColor.copy(alpha = 0.22f),
        selectedLabelColor = accentColor,
      ),
  )
}

@Composable
private fun LabeledSlider(
  title: String,
  valueText: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  testTag: String,
  onValueChange: (Float) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(text = title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
      Text(
        text = valueText,
        style = MaterialTheme.typography.labelLarge,
        color = BiometricCyan,
        fontWeight = FontWeight.Bold,
      )
    }
    Slider(
      value = value,
      onValueChange = onValueChange,
      valueRange = range,
      modifier = Modifier.height(30.dp).testTag(testTag),
      colors =
        SliderDefaults.colors(
          thumbColor = BiometricCyan,
          activeTrackColor = BiometricCyan,
          inactiveTrackColor = SurgicalSurfaceVariant,
        ),
    )
  }
}

@Composable
private fun ToggleRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  checked: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (checked) InfraredEmerald else TextSecondary,
        modifier = Modifier.size(22.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Column {
        Text(text = title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Text(text = subtitle, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
      }
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
      colors =
        SwitchDefaults.colors(
          checkedThumbColor = Color.Black,
          checkedTrackColor = InfraredEmerald,
        ),
    )
  }
}
