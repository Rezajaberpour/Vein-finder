package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
        .border(1.dp, BorderSubtle, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)),
    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    color = SurgicalSurface.copy(alpha = 0.97f),
    tonalElevation = 10.dp,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
      // Header (Google Maps Layers Drawer Style)
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier =
              Modifier.size(34.dp)
                .clip(CircleShape)
                .background(BiometricCyan.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Layers,
              contentDescription = null,
              tint = BiometricCyan,
              modifier = Modifier.size(19.dp),
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              text = "لایه‌ها و بخش‌های آناتومی دست",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = TextPrimary,
            )
            Text(
              text = "انتخاب نوع نقشه عروق، بخش‌بندی دست و جزئیات لایه‌ها",
              style = MaterialTheme.typography.labelMedium,
              color = TextSecondary,
            )
          }
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.size(38.dp).testTag("close_gmaps_layers_btn"),
        ) {
          Icon(Icons.Rounded.Close, contentDescription = "بستن", tint = TextSecondary)
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // SECTION 1: Map Type (Base Anatomy Style Tiles)
      Text(
        text = "نوع نمای پایه (Map Type)",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = BiometricCyan,
      )
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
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

      HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = BorderSubtle)

      // SECTION 2: Sectional Hand & Forearm Navigator (Google Maps Area Tiles)
      Text(
        text = "بخش‌های آناتومیک دست و ساعد (انتخاب بخش برای تمرکز)",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = InfraredEmerald,
      )
      Spacer(modifier = Modifier.height(8.dp))

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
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

      Spacer(modifier = Modifier.height(8.dp))
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = SurgicalSurfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.Place,
            contentDescription = null,
            tint = InfraredEmerald,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "${settings.activeSection.labelFa}: ${settings.activeSection.descriptionFa}",
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
          )
        }
      }

      HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = BorderSubtle)

      // SECTION 3: Map Details / Overlay Toggles (like Google Maps Traffic / Transit / Terrain)
      Text(
        text = "جزئیات و لایه‌های عبوری (Anatomy Details)",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = TextPrimary,
      )
      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
          label = "شریان عمقی",
          selected = settings.showDeepVessels,
          accent = ArterialCrimson,
          testTag = "gmap_detail_arteries",
          onClick = { onUpdateSettings { it.copy(showDeepVessels = !it.showDeepVessels) } },
          modifier = Modifier.weight(1f),
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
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
        DetailOverlayTile(
          label = "وضوح سیاهرگ",
          selected = settings.emphasizeTargetVeins,
          accent = Color(0xFFFFCA28),
          testTag = "gmap_detail_emphasis",
          onClick = {
            onUpdateSettings { it.copy(emphasizeTargetVeins = !it.emphasizeTargetVeins) }
          },
          modifier = Modifier.weight(1f),
        )
      }
      Spacer(modifier = Modifier.height(8.dp))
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
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .padding(2.dp)
        .testTag("gmap_base_${style.name}"),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(64.dp)
          .clip(RoundedCornerShape(14.dp))
          .border(
            width = if (selected) 2.5.dp else 1.dp,
            color = if (selected) BiometricCyan else BorderSubtle,
            shape = RoundedCornerShape(14.dp),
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
        // Stylized mini vessel preview line
        drawLine(
          color = if (style == BaseAnatomyStyle.ANGIOGRAPHY) Color(0xFF00E5FF) else Color(0xAA00E5FF),
          start = Offset(size.width * 0.25f, size.height * 0.85f),
          end = Offset(size.width * 0.65f, size.height * 0.2f),
          strokeWidth = 5f,
          cap = StrokeCap.Round,
        )
        drawLine(
          color = Color(0xAA00E676),
          start = Offset(size.width * 0.65f, size.height * 0.2f),
          end = Offset(size.width * 0.8f, size.height * 0.65f),
          strokeWidth = 3.5f,
          cap = StrokeCap.Round,
        )
      }
    }
    Spacer(modifier = Modifier.height(5.dp))
    Text(
      text = style.labelFa,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
      color = if (selected) BiometricCyan else TextPrimary,
      textAlign = TextAlign.Center,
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
      Modifier.width(90.dp)
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .padding(2.dp)
        .testTag("gmap_section_${section.name}"),
  ) {
    Box(
      modifier =
        Modifier.size(width = 86.dp, height = 66.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(ObsidianBg)
          .border(
            width = if (selected) 2.5.dp else 1.dp,
            color = if (selected) InfraredEmerald else BorderSubtle,
            shape = RoundedCornerShape(14.dp),
          )
    ) {
      // Mini anatomical arm schematic highlighting the selected section!
      Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width * 0.5f
        // Full arm silhouette vertical line
        drawLine(
          color = Color(0xFF284257),
          start = Offset(cx, size.height * 0.90f),
          end = Offset(cx, size.height * 0.14f),
          strokeWidth = 22f,
          cap = StrokeCap.Round,
        )
        val (hlTop, hlBottom) =
          when (section) {
            AnatomySection.FULL_ARM -> 0.14f to 0.90f
            AnatomySection.DORSAL_HAND -> 0.12f to 0.36f
            AnatomySection.WRIST_REGION -> 0.34f to 0.52f
            AnatomySection.FOREARM_VOLAR -> 0.50f to 0.74f
            AnatomySection.CUBITAL_FOSSA -> 0.70f to 0.90f
          }
        drawLine(
          color = if (selected) InfraredEmerald else BiometricCyan.copy(alpha = 0.7f),
          start = Offset(cx, size.height * hlBottom),
          end = Offset(cx, size.height * hlTop),
          strokeWidth = 24f,
          cap = StrokeCap.Round,
        )
        drawCircle(
          color = Color.White.copy(alpha = if (selected) 0.9f else 0.45f),
          radius = 12f,
          center = Offset(cx, size.height * ((hlTop + hlBottom) * 0.5f)),
          style = Stroke(width = 2.5f),
        )
      }
    }
    Spacer(modifier = Modifier.height(5.dp))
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
    shape = RoundedCornerShape(12.dp),
    color = if (selected) accent.copy(alpha = 0.20f) else SurgicalSurfaceVariant.copy(alpha = 0.55f),
    border =
      androidx.compose.foundation.BorderStroke(
        1.dp,
        if (selected) accent else BorderSubtle,
      ),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector =
          when {
            label.contains("سرم") -> Icons.Rounded.MedicalServices
            label.contains("نام") -> Icons.Rounded.Label
            label.contains("وضوح") -> Icons.Rounded.AutoAwesome
            else -> Icons.Rounded.Visibility
          },
        contentDescription = label,
        tint = if (selected) accent else TextSecondary,
        modifier = Modifier.size(15.dp),
      )
      Spacer(modifier = Modifier.width(5.dp))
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
