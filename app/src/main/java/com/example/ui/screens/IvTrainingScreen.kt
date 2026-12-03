package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.AnatomyCatalog
import com.example.model.IvSuitability
import com.example.model.IvTargetSite
import com.example.model.VeinSegment
import com.example.ui.VeinVisionViewModel
import com.example.ui.theme.ArterialCrimson
import com.example.ui.theme.BiometricCyan
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.ClinicalAmber
import com.example.ui.theme.InfraredEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurgicalSurface
import com.example.ui.theme.SurgicalSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun IvTrainingScreen(
  viewModel: VeinVisionViewModel,
  onStartPracticeIn3D: (IvTargetSite) -> Unit,
  onSelectVeinIn3D: (VeinSegment) -> Unit,
  modifier: Modifier = Modifier,
) {
  val bestScore by viewModel.bestTrainingScore.collectAsStateWithLifecycle()

  LazyColumn(
    modifier =
      modifier
        .fillMaxSize()
        .background(ObsidianBg)
        .windowInsetsPadding(WindowInsets.safeDrawing),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Hero Banner with Clinical Illustration & Best Score
    item {
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = SurgicalSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          Box(modifier = Modifier.fillMaxWidth().height(165.dp)) {
            Image(
              painter = painterResource(id = R.drawable.img_clinical_hero_1796327590853),
              contentDescription = "بنر آموزشی شبیه‌ساز عروق و سرم‌تراپی",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .background(
                    Brush.verticalGradient(
                      colors = listOf(Color.Transparent, SurgicalSurface.copy(alpha = 0.95f))
                    )
                  )
            )
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = ObsidianBg.copy(alpha = 0.85f),
              border = androidx.compose.foundation.BorderStroke(1.dp, InfraredEmerald.copy(alpha = 0.6f)),
              modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Rounded.School,
                  contentDescription = null,
                  tint = InfraredEmerald,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "بهترین دقت تزریق: ${bestScore}%",
                  style = MaterialTheme.typography.labelLarge,
                  color = InfraredEmerald,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }

          Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
              text = "اطلس بالینی رگ‌گیری و اتصال سرم",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text =
                "نقاط استاندارد اتصال آنژیوکت، سایز سوزن، عمق سیاهرگ و تمرین عملی قرارگیری سرنگ مجازی را روی مدل سه‌بعدی بررسی کنید.",
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary,
            )
          }
        }
      }
    }

    // Section Header: IV Target Sites
    item {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Icon(
          imageVector = Icons.Rounded.MedicalServices,
          contentDescription = null,
          tint = InfraredEmerald,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "نشانگرهای ویژه اتصال سرم (تمرین کارآموزان)",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = TextPrimary,
        )
      }
    }

    items(AnatomyCatalog.ivTargetSites, key = { it.id }) { site ->
      IvSiteTrainingCard(
        site = site,
        onPracticeClick = { onStartPracticeIn3D(site) },
      )
    }

    // Section Header: Complete Anatomical Vein Nomenclature
    item {
      Spacer(modifier = Modifier.height(6.dp))
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Rounded.Vaccines,
          contentDescription = null,
          tint = BiometricCyan,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "نام‌گذاری آناتومیک عروق دست، مچ و ساعد",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = TextPrimary,
        )
      }
    }

    items(AnatomyCatalog.veins, key = { it.id }) { vein ->
      AnatomicalVeinRowCard(
        vein = vein,
        onClick = { onSelectVeinIn3D(vein) },
      )
    }

    item { Spacer(modifier = Modifier.height(16.dp)) }
  }
}

@Composable
private fun IvSiteTrainingCard(
  site: IvTargetSite,
  onPracticeClick: () -> Unit,
) {
  val accentColor =
    when (site.suitability) {
      IvSuitability.PRIMARY -> InfraredEmerald
      IvSuitability.SECONDARY -> BiometricCyan
      IvSuitability.CAUTION -> ClinicalAmber
      IvSuitability.AVOID -> ArterialCrimson
    }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = SurgicalSurface,
    border = androidx.compose.foundation.BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Box(
            modifier =
              Modifier.size(36.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector =
                if (site.suitability == IvSuitability.AVOID) Icons.Rounded.Warning
                else Icons.Rounded.CheckCircle,
              contentDescription = null,
              tint = accentColor,
              modifier = Modifier.size(20.dp),
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              text = site.titleFa,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = TextPrimary,
            )
            Text(
              text = site.subtitleFa,
              style = MaterialTheme.typography.labelMedium,
              color = accentColor,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = site.clinicalTipFa,
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary,
      )
      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = SurgicalSurfaceVariant,
        ) {
          Text(
            text = "${site.recommendedGauge} • عمق ${site.targetDepthMm}mm",
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }

        if (site.suitability != IvSuitability.AVOID) {
          Button(
            onClick = onPracticeClick,
            modifier = Modifier.testTag("practice_${site.id}"),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = ObsidianBg,
              ),
          ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("تمرین سرنگ", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
private fun AnatomicalVeinRowCard(
  vein: VeinSegment,
  onClick: () -> Unit,
) {
  val accentColor =
    when (vein.suitability) {
      IvSuitability.PRIMARY -> InfraredEmerald
      IvSuitability.SECONDARY -> BiometricCyan
      IvSuitability.CAUTION -> ClinicalAmber
      IvSuitability.AVOID -> ArterialCrimson
    }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = SurgicalSurfaceVariant.copy(alpha = 0.65f),
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
        .clickable(onClick = onClick)
        .testTag("atlas_vein_${vein.id}"),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = vein.nameFa,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = TextPrimary,
        )
        Text(
          text = "${vein.nameLatin} • ${vein.region.labelFa}",
          style = MaterialTheme.typography.labelSmall,
          color = BiometricCyan,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = vein.clinicalNoteFa,
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
          maxLines = 2,
        )
      }
      Spacer(modifier = Modifier.width(10.dp))
      Column(horizontalAlignment = Alignment.End) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = accentColor.copy(alpha = 0.16f),
        ) {
          Text(
            text = vein.recommendedGauge,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "قطر ${vein.diameterMm}mm",
          style = MaterialTheme.typography.labelMedium,
          color = TextSecondary,
        )
      }
    }
  }
}
