package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.AnatomySection
import com.example.model.BaseAnatomyStyle
import com.example.model.SimulationSettings
import com.example.ui.theme.ArterialCrimson
import com.example.ui.theme.BiometricCyan
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.InfraredEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurgicalSurface
import com.example.ui.theme.SurgicalSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun GoogleMapsStyleLayerSheet(
  settings: SimulationSettings,
  onSelectBaseStyle: (BaseAnatomyStyle) -> Unit,
  onSelectSection: (AnatomySection) -> Unit,
  onUpdateSettings: ((SimulationSettings) -> SimulationSettings) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .border(1.dp, BorderSubtle, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    color = SurgicalSurface.copy(alpha = 0.97f),
    tonalElevation = 10.dp,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
      // Handle Bar
      Box(
        modifier =
          Modifier.align(Alignment.CenterHorizontally)
            .width(38.dp)
            .height(4.dp)
            .clip(CircleShape)
            .background(BorderSubtle)
            .clickable(onClick = onDismiss)
      )
      Spacer(modifier = Modifier.height(6.dp))

      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Box(
            modifier =
              Modifier.size(28.dp)
                .clip(CircleShape)
                .background(BiometricCyan.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Layers,
              contentDescription = null,
              tint = BiometricCyan,
              modifier = Modifier.size(16.dp),
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Column {
            Text(
              text = "لایه‌ها و بخش‌های آناتومی دست",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = TextPrimary,
            )
            Text(
              text = "برای خروج، بیرون کادر یا بستن را لمس کنید",
              style = MaterialTheme.typography.labelMedium,
              color = TextSecondary,
            )
          }
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("close_gmaps_layers_btn"),
        ) {
          Icon(Icons.Rounded.Close, contentDescription = "بستن", tint = TextPrimary)
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // SECTION 1: Map Type (Base Anatomy Style Tiles)
      Text(
        text = "نوع نمای پایه",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = BiometricCyan,
      )
      Spacer(modifier = Modifier.height(5.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        BaseAnatomyStyle.entries.forEach { style ->
          val selected = settings.baseAnatomyStyle == style
          BaseStyleTile(
            style = style,
            selected = selected,
            onClick = { onSelectBaseStyle(style) },
            modifier = Modifier.weight(1f),
          )
        }
      }

      HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = BorderSubtle)

      // SECTION 2: Sectional Hand & Forearm Navigator
      Text(
        text = "بخش‌های آناتومیک دست و ساعد",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = InfraredEmerald,
      )
      Spacer(modifier = Modifier.height(5.dp))

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AnatomySection.entries.forEach { section ->
          val selected = settings.activeSection == section
          SectionMapTile(
            section = section,
            selected = selected,
            onClick = { onSelectSection(section) },
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = SurgicalSurfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.Place,
            contentDescription = null,
            tint = InfraredEmerald,
            modifier = Modifier.size(15.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "${settings.activeSection.labelFa}: ${settings.activeSection.descriptionFa}",
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
          )
        }
      }

      HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = BorderSubtle)

      // SECTION 3: Light-Blue Hand Shadow & Tissue Clarity Quick Slider
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "وضوح سایه آبی و بافت دست",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = Color(0xFF7DD3FC),
        )
        Text(
          text = "${(settings.handShadowClarity * 100).roundToInt()}%",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = BiometricCyan,
        )
      }
      Slider(
        value = settings.handShadowClarity,
        onValueChange = { v -> onUpdateSettings { it.copy(handShadowClarity = v) } },
        valueRange = 0f..1f,
        modifier = Modifier.height(26.dp).testTag("layers_hand_clarity_slider"),
        colors =
          SliderDefaults.colors(
            thumbColor = Color(0xFF7DD3FC),
            activeTrackColor = Color(0xFF38BDF8),
            inactiveTrackColor = SurgicalSurfaceVariant,
          ),
      )

      Spacer(modifier = Modifier.height(6.dp))

      // SECTION 4: Overlay Detail Toggles
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        DetailOverlayTile(
          label = "سیاهرگ‌ها",
          selected = settings.showSuperficialVeins,
          accent = BiometricCyan,
          testTag = "gmap_detail_veins",
          onClick = {
            onUpdateSettings { it.copy(showSuperficialVeins = !it.showSuperficialVeins) }
          },
          modifier = Modifier.weight(1f),
        )
        DetailOverlayTile(
          label = "ماهیچه‌ها",
          selected = settings.showMuscleLayer,
          accent = Color(0xFFFF8A80),
          testTag = "gmap_detail_muscles",
          onClick = { onUpdateSettings { it.copy(showMuscleLayer = !it.showMuscleLayer) } },
          modifier = Modifier.weight(1f),
        )
        DetailOverlayTile(
          label = "شریان حیاتی",
          selected = settings.showDeepVessels,
          accent = ArterialCrimson,
          testTag = "gmap_detail_arteries",
          onClick = { onUpdateSettings { it.copy(showDeepVessels = !it.showDeepVessels) } },
          modifier = Modifier.weight(1f),
        )
      }

      Spacer(modifier = Modifier.height(6.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        DetailOverlayTile(
          label = "خط دور دست",
          selected = settings.showHandContour,
          accent = Color(0xFF7DD3FC),
          testTag = "gmap_detail_contour",
          onClick = { onUpdateSettings { it.copy(showHandContour = !it.showHandContour) } },
          modifier = Modifier.weight(1f),
        )
        DetailOverlayTile(
          label = "نشانگر سرم",
          selected = settings.showIvMarkers,
          accent = InfraredEmerald,
          testTag = "gmap_detail_iv",
          onClick = { onUpdateSettings { it.copy(showIvMarkers = !it.showIvMarkers) } },
          modifier = Modifier.weight(1f),
        )
        DetailOverlayTile(
          label = "نام‌گذاری",
          selected = settings.showAnatomicalLabels,
          accent = BiometricCyan,
          testTag = "gmap_detail_labels",
          onClick = {
            onUpdateSettings { it.copy(showAnatomicalLabels = !it.showAnatomicalLabels) }
          },
          modifier = Modifier.weight(1f),
        )
      }

      Spacer(modifier = Modifier.height(10.dp))
      Button(
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth().height(38.dp).testTag("apply_close_layers_btn"),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = BiometricCyan.copy(alpha = 0.22f),
            contentColor = BiometricCyan,
          ),
      ) {
        Text("اعمال و بستن", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun BaseStyleTile(
  style: BaseAnatomyStyle,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier =
      modifier
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onClick)
        .padding(2.dp)
        .testTag("gmap_base_${style.name}"),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(44.dp)
          .clip(RoundedCornerShape(12.dp))
          .border(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) BiometricCyan else BorderSubtle,
            shape = RoundedCornerShape(12.dp),
          )
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val bgColors =
          when (style) {
            BaseAnatomyStyle.NATURAL_SKIN -> listOf(Color(0xFF543C31), Color(0xFF2B201C))
            BaseAnatomyStyle.MUSCULAR_ATLAS -> listOf(Color(0xFF7B2830), Color(0xFF331115))
            BaseAnatomyStyle.ANGIOGRAPHY -> listOf(Color(0xFF0A2433), Color(0xFF040C12))
          }
        drawRect(brush = Brush.linearGradient(bgColors))
        drawLine(
          color = Color(0xCC00E5FF),
          start = Offset(size.width * 0.25f, size.height * 0.85f),
          end = Offset(size.width * 0.65f, size.height * 0.2f),
          strokeWidth = 4f,
          cap = StrokeCap.Round,
        )
        drawLine(
          color = Color(0xAA00E676),
          start = Offset(size.width * 0.65f, size.height * 0.2f),
          end = Offset(size.width * 0.8f, size.height * 0.65f),
          strokeWidth = 3f,
          cap = StrokeCap.Round,
        )
      }
    }
    Spacer(modifier = Modifier.height(3.dp))
    Text(
      text = style.labelFa,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
      color = if (selected) BiometricCyan else TextPrimary,
      textAlign = TextAlign.Center,
      maxLines = 1,
    )
  }
}

@Composable
private fun SectionMapTile(
  section: AnatomySection,
  selected: Boolean,
  onClick: () -> Unit,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier =
      Modifier.width(74.dp)
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onClick)
        .padding(2.dp)
        .testTag("gmap_section_${section.name}"),
  ) {
    Box(
      modifier =
        Modifier.size(width = 70.dp, height = 46.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(ObsidianBg)
          .border(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) InfraredEmerald else BorderSubtle,
            shape = RoundedCornerShape(12.dp),
          )
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width * 0.5f
        drawLine(
          color = Color(0xFF284257),
          start = Offset(cx, size.height * 0.88f),
          end = Offset(cx, size.height * 0.14f),
          strokeWidth = 18f,
          cap = StrokeCap.Round,
        )
        val (hlTop, hlBottom) =
          when (section) {
            AnatomySection.FULL_ARM -> 0.14f to 0.88f
            AnatomySection.DORSAL_HAND -> 0.12f to 0.36f
            AnatomySection.WRIST_REGION -> 0.34f to 0.52f
            AnatomySection.FOREARM_VOLAR -> 0.50f to 0.74f
            AnatomySection.CUBITAL_FOSSA -> 0.70f to 0.88f
          }
        drawLine(
          color = if (selected) InfraredEmerald else BiometricCyan.copy(alpha = 0.7f),
          start = Offset(cx, size.height * hlBottom),
          end = Offset(cx, size.height * hlTop),
          strokeWidth = 19f,
          cap = StrokeCap.Round,
        )
        drawCircle(
          color = Color.White.copy(alpha = if (selected) 0.9f else 0.45f),
          radius = 9f,
          center = Offset(cx, size.height * ((hlTop + hlBottom) * 0.5f)),
          style = Stroke(width = 2f),
        )
      }
    }
    Spacer(modifier = Modifier.height(3.dp))
    Text(
      text = section.shortLabelFa,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
      color = if (selected) InfraredEmerald else TextPrimary,
      textAlign = TextAlign.Center,
      maxLines = 1,
    )
  }
}

@Composable
private fun DetailOverlayTile(
  label: String,
  selected: Boolean,
  accent: Color,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    modifier = modifier.testTag(testTag),
    shape = RoundedCornerShape(10.dp),
    color = if (selected) accent.copy(alpha = 0.20f) else SurgicalSurfaceVariant.copy(alpha = 0.55f),
    border =
      androidx.compose.foundation.BorderStroke(
        1.dp,
        if (selected) accent else BorderSubtle,
      ),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector =
          when {
            label.contains("سرم") -> Icons.Rounded.MedicalServices
            label.contains("نام") -> Icons.Rounded.Label
            label.contains("دور") -> Icons.Rounded.AutoAwesome
            else -> Icons.Rounded.Visibility
          },
        contentDescription = label,
        tint = if (selected) accent else TextSecondary,
        modifier = Modifier.size(13.dp),
      )
      Spacer(modifier = Modifier.width(4.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        color = if (selected) accent else TextSecondary,
        maxLines = 1,
      )
    }
  }
}
