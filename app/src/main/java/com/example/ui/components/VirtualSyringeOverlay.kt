package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.SyringeFeedbackStatus
import com.example.model.SyringeState
import com.example.ui.theme.ArterialCrimson
import com.example.ui.theme.BiometricCyan
import com.example.ui.theme.ClinicalAmber
import com.example.ui.theme.InfraredEmerald
import com.example.ui.theme.SurgicalSurface
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun VirtualSyringeCanvasOverlay(
  syringeState: SyringeState,
  onMoveNormalized: (normX: Float, normY: Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (!syringeState.isEnabled) return

  val reticleColor by
    animateColorAsState(
      targetValue =
        when (syringeState.feedbackStatus) {
          SyringeFeedbackStatus.OPTIMAL_FLASHBACK -> InfraredEmerald
          SyringeFeedbackStatus.ARTERY_WARNING,
          SyringeFeedbackStatus.TOO_DEEP_BLOW -> ArterialCrimson
          SyringeFeedbackStatus.ANGLE_SUBOPTIMAL,
          SyringeFeedbackStatus.SHALLOW_MISS -> ClinicalAmber
          SyringeFeedbackStatus.READY -> BiometricCyan
        },
      label = "reticle_color",
    )

  Canvas(
    modifier =
      modifier.fillMaxSize().pointerInput(syringeState.isEnabled) {
        detectDragGestures { change, dragAmount ->
          change.consume()
          val dx = dragAmount.x / size.width.toFloat().coerceAtLeast(1f)
          val dy = dragAmount.y / size.height.toFloat().coerceAtLeast(1f)
          onMoveNormalized(
            (syringeState.normX + dx).coerceIn(0.08f, 0.92f),
            (syringeState.normY + dy).coerceIn(0.12f, 0.88f),
          )
        }
      }
  ) {
    val tip = Offset(syringeState.normX * size.width, syringeState.normY * size.height)

    // 1. Insertion Point Target Reticle
    drawCircle(
      color = reticleColor.copy(alpha = 0.22f),
      radius = 34f,
      center = tip,
    )
    drawCircle(
      color = reticleColor,
      radius = 22f,
      center = tip,
      style = Stroke(width = 3f),
    )
    drawCircle(color = Color.White, radius = 4f, center = tip)

    // 2. Angle Arc Guide (Optimal 15°..30° band shown in emerald)
    drawArc(
      color = Color.White.copy(alpha = 0.28f),
      startAngle = -60f,
      sweepAngle = 55f,
      useCenter = false,
      topLeft = Offset(tip.x - 56f, tip.y - 56f),
      size = Size(112f, 112f),
      style = Stroke(width = 4f, cap = StrokeCap.Round),
    )
    drawArc(
      color = InfraredEmerald.copy(alpha = 0.85f),
      startAngle = -30f,
      sweepAngle = 15f,
      useCenter = false,
      topLeft = Offset(tip.x - 56f, tip.y - 56f),
      size = Size(112f, 112f),
      style = Stroke(width = 6f, cap = StrokeCap.Round),
    )

    // 3. Draw Realistic Virtual Syringe / Angiocath rotated by insertion angle
    val depthAdvancePx = (syringeState.depthMm * 4.5f).coerceIn(0f, 45f)
    rotate(degrees = -syringeState.angleDegrees, pivot = tip) {
      val needleStart = Offset(tip.x - depthAdvancePx * 0.25f, tip.y)
      val hubStart = Offset(tip.x + 48f - depthAdvancePx * 0.35f, tip.y)

      // Needle bevel & metallic shaft
      drawLine(
        color = Color(0xFFE3EFF7),
        start = needleStart,
        end = hubStart,
        strokeWidth = 4.2f,
        cap = StrokeCap.Round,
      )
      // Bevel tip glint
      drawCircle(
        color = if (syringeState.feedbackStatus == SyringeFeedbackStatus.OPTIMAL_FLASHBACK) InfraredEmerald else Color.White,
        radius = 4.5f,
        center = needleStart,
      )

      // Angiocath Hub + Blood Flashback Chamber
      val chamberStart = hubStart.x
      val chamberWidth = 34f
      drawRect(
        color = Color(0xCC1E3245),
        topLeft = Offset(chamberStart, tip.y - 9f),
        size = Size(chamberWidth, 18f),
      )
      if (syringeState.feedbackStatus == SyringeFeedbackStatus.OPTIMAL_FLASHBACK) {
        // Vivid Crimson Blood Flashback inside chamber!
        drawRect(
          color = Color(0xFFD5002B),
          topLeft = Offset(chamberStart + 2f, tip.y - 7f),
          size = Size(chamberWidth - 4f, 14f),
        )
      }
      drawRect(
        color = Color(0xFF90CAF9),
        topLeft = Offset(chamberStart, tip.y - 9f),
        size = Size(chamberWidth, 18f),
        style = Stroke(width = 2.2f),
      )

      // Syringe Barrel with mL markings
      val barrelStart = chamberStart + chamberWidth
      val barrelLen = 108f
      drawRect(
        color = Color(0x99EBF5FC),
        topLeft = Offset(barrelStart, tip.y - 16f),
        size = Size(barrelLen, 32f),
      )
      drawRect(
        color = Color.White.copy(alpha = 0.85f),
        topLeft = Offset(barrelStart, tip.y - 16f),
        size = Size(barrelLen, 32f),
        style = Stroke(width = 2.5f),
      )
      for (tick in 1..6) {
        val tx = barrelStart + tick * 15f
        drawLine(
          color = Color(0xFF102230),
          start = Offset(tx, tip.y - 15f),
          end = Offset(tx, tip.y - 4f),
          strokeWidth = 2f,
        )
      }

      // Plunger rod & thumb flange
      val plungerStart = barrelStart + barrelLen
      drawLine(
        color = Color(0xFFB0C8DA),
        start = Offset(barrelStart + 26f, tip.y),
        end = Offset(plungerStart + 42f, tip.y),
        strokeWidth = 8f,
      )
      drawLine(
        color = Color.White,
        start = Offset(plungerStart + 42f, tip.y - 18f),
        end = Offset(plungerStart + 42f, tip.y + 18f),
        strokeWidth = 6f,
        cap = StrokeCap.Round,
      )

      // Subtle bevel penetration shadow
      val shadowPath = Path().apply {
        moveTo(tip.x, tip.y + 8f)
        lineTo(tip.x + 120f, tip.y + 24f)
      }
      drawPath(
        path = shadowPath,
        color = Color.Black.copy(alpha = 0.25f),
        style = Stroke(width = 10f, cap = StrokeCap.Round),
      )
    }
  }
}

@Composable
fun SyringeControlCard(
  syringeState: SyringeState,
  onAngleChange: (Float) -> Unit,
  onDepthChange: (Float) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val statusColor =
    when (syringeState.feedbackStatus) {
      SyringeFeedbackStatus.OPTIMAL_FLASHBACK -> InfraredEmerald
      SyringeFeedbackStatus.ARTERY_WARNING,
      SyringeFeedbackStatus.TOO_DEEP_BLOW -> ArterialCrimson
      SyringeFeedbackStatus.ANGLE_SUBOPTIMAL,
      SyringeFeedbackStatus.SHALLOW_MISS -> ClinicalAmber
      SyringeFeedbackStatus.READY -> BiometricCyan
    }

  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .border(1.dp, statusColor.copy(alpha = 0.55f), RoundedCornerShape(20.dp)),
    shape = RoundedCornerShape(20.dp),
    color = SurgicalSurface.copy(alpha = 0.94f),
    tonalElevation = 6.dp,
  ) {
    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Box(
            modifier =
              Modifier.size(32.dp)
                .clip(CircleShape)
                .background(statusColor.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector =
                when (syringeState.feedbackStatus) {
                  SyringeFeedbackStatus.OPTIMAL_FLASHBACK -> Icons.Rounded.CheckCircle
                  SyringeFeedbackStatus.ARTERY_WARNING,
                  SyringeFeedbackStatus.TOO_DEEP_BLOW -> Icons.Rounded.Warning
                  else -> Icons.Rounded.Vaccines
                },
              contentDescription = "وضعیت سرنگ",
              tint = statusColor,
              modifier = Modifier.size(18.dp),
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Column {
            Text(
              text = syringeState.matchedVeinNameFa ?: "شبیه‌ساز سرنگ و آنژیوکت (سوزن را بکشید)",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = statusColor,
              maxLines = 1,
            )
            Text(
              text = syringeState.feedbackMessageFa,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 2,
            )
          }
        }
        IconButton(
          onClick = onClose,
          modifier = Modifier.size(36.dp).testTag("close_syringe_btn"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "بستن سرنگ",
            tint = TextSecondary,
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "زاویه ورود: ${syringeState.angleDegrees.roundToInt()}° (بهینه ۱۵-۳۰°)",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
          )
          Slider(
            value = syringeState.angleDegrees,
            onValueChange = onAngleChange,
            valueRange = 5f..60f,
            modifier = Modifier.height(28.dp).testTag("syringe_angle_slider"),
            colors =
              SliderDefaults.colors(
                thumbColor = BiometricCyan,
                activeTrackColor = BiometricCyan,
              ),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "عمق ورود: ${String.format("%.1f", syringeState.depthMm)} میلی‌متر",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
          )
          Slider(
            value = syringeState.depthMm,
            onValueChange = onDepthChange,
            valueRange = 0.2f..8.0f,
            modifier = Modifier.height(28.dp).testTag("syringe_depth_slider"),
            colors =
              SliderDefaults.colors(
                thumbColor = statusColor,
                activeTrackColor = statusColor,
              ),
          )
        }
      }
    }
  }
}
