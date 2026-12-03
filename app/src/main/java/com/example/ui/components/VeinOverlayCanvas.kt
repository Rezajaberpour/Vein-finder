package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.model.AnatomyCatalog
import com.example.model.ArViewMode
import com.example.model.IvSuitability
import com.example.model.IvTargetSite
import com.example.model.SimulationSettings
import com.example.model.Vec3
import com.example.model.VeinSegment
import com.example.model.VesselCategory
import com.example.ui.theme.ArterialCrimson
import com.example.ui.theme.BiometricCyan
import com.example.ui.theme.ClinicalAmber
import com.example.ui.theme.InfraredEmerald
import com.example.vision.HandArmTrackingState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class ProjectedArSite(
  val site: IvTargetSite,
  val offset: Offset,
)

data class ProjectedArVein(
  val vein: VeinSegment,
  val points: List<Offset>,
)

@Composable
fun VeinOverlayCanvas(
  tracking: HandArmTrackingState,
  settings: SimulationSettings,
  selectedVeinId: String?,
  modifier: Modifier = Modifier,
  drawCameraBitmap: Boolean = false,
  eyeParallaxOffsetPx: Float = 0f,
  onProjectedVeinsUpdated: ((List<ProjectedArVein>, List<ProjectedArSite>) -> Unit)? = null,
  onVeinTapped: (VeinSegment) -> Unit = {},
) {
  val infiniteTransition = rememberInfiniteTransition(label = "ar_pulse")
  val pulse by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(1400, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "pulse_ring",
    )

  val labelPaint = remember {
    Paint().apply {
      isAntiAlias = true
      textSize = 27f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
  }
  val subLabelPaint = remember {
    Paint().apply {
      isAntiAlias = true
      textSize = 20f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
  }
  val badgePaint = remember {
    Paint().apply {
      isAntiAlias = true
      style = Paint.Style.FILL
    }
  }

  val showDorsal =
    when (settings.arViewMode) {
      ArViewMode.AUTO_TRACK -> tracking.isDorsalView
      ArViewMode.DORSAL_HAND_WRIST -> true
      ArViewMode.VOLAR_FOREARM -> false
    }

  var latestProjectedVeins: List<ProjectedArVein> = remember { emptyList() }

  Canvas(
    modifier =
      modifier.fillMaxSize().pointerInput(tracking, settings, showDorsal) {
        detectTapGestures { tapOffset ->
          var bestVein: VeinSegment? = null
          var bestDist = 64f
          for (pv in latestProjectedVeins) {
            for (pt in pv.points) {
              val d = hypot(pt.x - tapOffset.x, pt.y - tapOffset.y)
              if (d < bestDist) {
                bestDist = d
                bestVein = pv.vein
              }
            }
          }
          if (bestVein != null) {
            onVeinTapped(bestVein)
          }
        }
      }
  ) {
    val w = size.width
    val h = size.height

    // 1. Optional camera bitmap passthrough (used in VR Split-Screen mode)
    if (drawCameraBitmap) {
      val camBmp = tracking.frameBitmap
      if (camBmp != null) {
        drawImage(
          image = camBmp.asImageBitmap(),
          dstOffset = IntOffset.Zero,
          dstSize = IntSize(w.toInt(), h.toInt()),
        )
      } else {
        drawRect(Color(0xFF060B10))
      }
    }

    // 2. Lighting environment atmospheric filter
    if (settings.lightingEnvironment.tintOverlay.alpha > 0f) {
      drawRect(settings.lightingEnvironment.tintOverlay)
    }

    // 3. Computer-Vision vessel ridge enhancement overlay
    if (settings.enableCvEnhancement) {
      val vesselBmp = tracking.vesselOverlayBitmap
      if (vesselBmp != null) {
        drawImage(
          image = vesselBmp.asImageBitmap(),
          dstOffset = IntOffset(eyeParallaxOffsetPx.toInt(), 0),
          dstSize = IntSize(w.toInt(), h.toInt()),
          alpha = (0.35f + settings.prominenceIntensity * 0.45f).coerceIn(0.2f, 0.85f),
        )
      }
    }

    // 4. Determine anchor coordinate transform (either live tracked arm or guided silhouette)
    val effectiveTracking =
      if (tracking.isDetected) {
        tracking
      } else {
        HandArmTrackingState(
          isDetected = false,
          elbowNormX = 0.50f,
          elbowNormY = 0.88f,
          wristNormX = 0.50f,
          wristNormY = 0.50f,
          handNormX = 0.50f,
          handNormY = 0.25f,
          forearmWidthNorm = 0.25f,
          axisAngleRad = 0f,
          bendFactor = 0f,
          isDorsalView = showDorsal,
        )
      }

    fun projectPoint(p: Vec3): Offset {
      // Map normalized 3D coordinates (y: -1..1, x: -0.35..0.35) onto tracked arm spline
      val ex = effectiveTracking.elbowNormX * w
      val ey = effectiveTracking.elbowNormY * h
      val wx = effectiveTracking.wristNormX * w
      val wy = effectiveTracking.wristNormY * h
      val hx = effectiveTracking.handNormX * w
      val hy = effectiveTracking.handNormY * h

      // Parameter t along arm: y=-1 -> elbow, y=-0.12 -> wrist, y=0.58 -> hand
      val baseCenter =
        if (p.y <= -0.12f) {
          val t = ((p.y + 1.0f) / 0.88f).coerceIn(-0.15f, 1f)
          Offset(ex + (wx - ex) * t, ey + (wy - ey) * t)
        } else {
          val t = ((p.y + 0.12f) / 0.70f).coerceIn(0f, 1.35f)
          Offset(wx + (hx - wx) * t, wy + (hy - wy) * t)
        }

      // Dynamic tangent & normal perpendicular to arm segment
      val segDx = if (p.y <= -0.12f) (wx - ex) else (hx - wx)
      val segDy = if (p.y <= -0.12f) (wy - ey) else (hy - wy)
      val segLen = hypot(segDx, segDy).coerceAtLeast(1f)
      val perpX = -segDy / segLen
      val perpY = segDx / segLen

      val armWidthPx = effectiveTracking.forearmWidthNorm * w
      val taper =
        when {
          p.y < -0.12f -> 1.12f - ((p.y + 1.0f) / 0.88f) * 0.28f
          p.y < 0.35f -> 0.84f + ((p.y + 0.12f) / 0.47f) * 0.18f
          else -> 0.92f
        }

      val lateralScale = armWidthPx * taper * 1.45f
      val bendOffset = effectiveTracking.bendFactor * armWidthPx * 0.35f * (1f - p.y * p.y)
      val depthParallax = eyeParallaxOffsetPx * (1f + p.z * 0.65f)

      // Flip X on dorsal vs volar view
      val xSigned = if (showDorsal) p.x else -p.x
      return Offset(
        x = baseCenter.x + perpX * (xSigned * lateralScale + bendOffset) + depthParallax,
        y = baseCenter.y + perpY * (xSigned * lateralScale + bendOffset),
      )
    }

    val overlayAlpha = if (tracking.isDetected) 1.0f else 0.45f

    // 5. Subcutaneous translucent skin glow tint when skin transparency is adjusted
    if (settings.showSkinLayer) {
      val skinTintAlpha = ((1f - settings.skinTransparency) * 0.32f * overlayAlpha).coerceIn(0f, 0.36f)
      if (skinTintAlpha > 0.02f) {
        val wristCenter = projectPoint(Vec3(0f, -0.12f, 0f))
        val handCenter = projectPoint(Vec3(0f, 0.25f, 0f))
        val elbowCenter = projectPoint(Vec3(0f, -0.85f, 0f))
        val skinRadius = effectiveTracking.forearmWidthNorm * w * 0.72f
        val skinPath = Path().apply {
          moveTo(elbowCenter.x - skinRadius * 1.1f, elbowCenter.y)
          lineTo(wristCenter.x - skinRadius * 0.78f, wristCenter.y)
          lineTo(handCenter.x - skinRadius * 0.92f, handCenter.y)
          lineTo(handCenter.x + skinRadius * 0.92f, handCenter.y)
          lineTo(wristCenter.x + skinRadius * 0.78f, wristCenter.y)
          lineTo(elbowCenter.x + skinRadius * 1.1f, elbowCenter.y)
          close()
        }
        drawPath(
          path = skinPath,
          color = Color(0xFFD8A58B).copy(alpha = skinTintAlpha),
        )
      }
    }

    // 6. Layered Muscle Group Rendering (underneath superficial veins!)
    if (settings.showMuscleLayer) {
      for (muscle in AnatomyCatalog.muscles) {
        val isFrontSide = if (showDorsal) muscle.center3D.z <= 0.05f else muscle.center3D.z >= -0.05f
        val muscleAlpha = (if (isFrontSide) 0.58f else 0.20f) * overlayAlpha * (0.45f + settings.skinTransparency * 0.55f)
        val baseMuscleColor = Color(muscle.colorHex).copy(alpha = muscleAlpha)

        // Draw muscle spindle fibers
        for (fiber in muscle.fiberPoints3D) {
          val pts = fiber.map { projectPoint(it) }
          if (pts.size >= 2) {
            val fPath = buildSmoothPath(pts)
            drawPath(
              path = fPath,
              color = baseMuscleColor,
              style = Stroke(width = 14f * settings.veinWidthScale.coerceAtMost(1.5f), cap = StrokeCap.Round),
            )
            drawPath(
              path = fPath,
              color = Color(0xFFFFB3BA).copy(alpha = muscleAlpha * 0.35f),
              style = Stroke(width = 3.5f, cap = StrokeCap.Round),
            )
          }
        }
      }
    }

    // 7. Filter veins appropriate for current dorsal/volar view (with translucent back-side depth)
    val baseVeinColor = shiftHue(settings.veinColorPreset.primaryColor, settings.customHueShift)
    val highlightColor = shiftHue(settings.veinColorPreset.highlightColor, settings.customHueShift)
    val shadowTint = settings.veinColorPreset.shadowTint

    val projectedList = mutableListOf<ProjectedArVein>()

    // Draw Deep Arteries first (if deep layer active)
    if (settings.showDeepVessels) {
      for (vessel in AnatomyCatalog.veins.filter { it.category == VesselCategory.DEEP_ARTERY }) {
        val pts = vessel.points3D.map { projectPoint(it) }
        projectedList.add(ProjectedArVein(vessel, pts))
        val path = buildSmoothPath(pts)
        val pulseAlpha = (0.55f + 0.35f * sin(pulse * 2f * PI.toFloat())) * overlayAlpha
        drawPath(
          path = path,
          color = ArterialCrimson.copy(alpha = pulseAlpha * 0.35f),
          style = Stroke(width = 18f * settings.veinWidthScale, cap = StrokeCap.Round),
        )
        drawPath(
          path = path,
          color = ArterialCrimson.copy(alpha = pulseAlpha),
          style =
            Stroke(
              width = 6.5f * settings.veinWidthScale,
              cap = StrokeCap.Round,
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 10f), pulse * 28f),
            ),
        )
      }
    }

    // Draw Superficial Veins
    if (settings.showSuperficialVeins) {
      val superficialVeins = AnatomyCatalog.veins.filter { it.category != VesselCategory.DEEP_ARTERY }
      for (vein in superficialVeins) {
        val avgZ = vein.points3D.map { it.z }.average().toFloat()
        val isFacingCamera = if (showDorsal) avgZ < 0.05f else avgZ > -0.05f

        val pts = vein.points3D.map { projectPoint(it) }
        if (isFacingCamera) {
          projectedList.add(ProjectedArVein(vein, pts))
        }

        val isSelected = vein.id == selectedVeinId
        val isPrimaryTarget = vein.category == VesselCategory.SUPERFICIAL_TARGET
        val avgY = vein.points3D.map { it.y }.average().toFloat()
        val inSection = avgY in settings.activeSection.yMin..settings.activeSection.yMax

        val sideFactor = if (isFacingCamera) 1f else 0.18f
        val emphasisBoost =
          when {
            !inSection -> 0.25f
            !settings.emphasizeTargetVeins -> 1f
            isPrimaryTarget -> 1.25f
            else -> 0.55f
          }

        val strokePx =
          (7.5f * vein.baseWidthWeight * settings.veinWidthScale * (if (isSelected) 1.3f else 1f))
            .coerceIn(3f, 28f)
        val lightBoost = (0.65f + settings.lightIntensity * 0.45f) * settings.lightingEnvironment.glowBoost
        val mainAlpha = (0.82f * sideFactor * emphasisBoost * overlayAlpha * (0.45f + settings.skinTransparency * 0.55f))
          .coerceIn(0.08f, 0.98f)

        val path = buildSmoothPath(pts)

        // A. Natural drop shadow (simulates 3D prominence & depth under ambient lighting)
        val shadowOffset = 4f + settings.prominenceIntensity * 8f
        val shadowAlpha =
          (settings.prominenceIntensity * settings.lightingEnvironment.shadowOpacity * sideFactor * overlayAlpha)
            .coerceIn(0f, 0.85f)
        if (shadowAlpha > 0.03f) {
          val shadowPath = buildSmoothPath(pts.map { Offset(it.x + shadowOffset, it.y + shadowOffset * 1.15f) })
          drawPath(
            path = shadowPath,
            color = shadowTint.copy(alpha = shadowAlpha),
            style = Stroke(width = strokePx * 1.38f, cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
        }

        // B. Outer subcutaneous glow halo
        val glowAlpha = (0.28f * lightBoost * sideFactor * emphasisBoost * overlayAlpha).coerceIn(0.02f, 0.6f)
        drawPath(
          path = path,
          color = baseVeinColor.copy(alpha = glowAlpha),
          style = Stroke(width = strokePx * 2.1f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // C. Core vessel body
        drawPath(
          path = path,
          color = (if (isSelected) Color.White else baseVeinColor).copy(alpha = mainAlpha),
          style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // D. 3D Specular lumen ridge (gives realistic cylindrical prominence!)
        val ridgeAlpha = (settings.prominenceIntensity * 0.72f * lightBoost * sideFactor * overlayAlpha)
          .coerceIn(0f, 0.92f)
        if (ridgeAlpha > 0.05f) {
          val ridgePath = buildSmoothPath(pts.map { Offset(it.x - strokePx * 0.14f, it.y - strokePx * 0.14f) })
          drawPath(
            path = ridgePath,
            color = highlightColor.copy(alpha = ridgeAlpha),
            style = Stroke(width = (strokePx * 0.34f).coerceAtLeast(1.5f), cap = StrokeCap.Round),
          )
        }
      }
    }

    // 8. Special IV / Serum Cannulation Target Markers for trainees
    val projectedSites = mutableListOf<ProjectedArSite>()
    if (settings.showIvMarkers) {
      for (site in AnatomyCatalog.ivTargetSites) {
        val isFacingCamera = if (showDorsal) site.position3D.z < 0.05f else site.position3D.z > -0.05f
        if (!isFacingCamera && site.suitability != IvSuitability.AVOID) continue
        if (site.suitability == IvSuitability.AVOID && !settings.showDeepVessels && !showDorsal) continue

        val pt = projectPoint(site.position3D)
        projectedSites.add(ProjectedArSite(site, pt))

        val markerColor =
          when (site.suitability) {
            IvSuitability.PRIMARY -> InfraredEmerald
            IvSuitability.SECONDARY -> BiometricCyan
            IvSuitability.CAUTION -> ClinicalAmber
            IvSuitability.AVOID -> ArterialCrimson
          }

        val ringRadius = 16f + pulse * 18f
        drawCircle(
          color = markerColor.copy(alpha = (1f - pulse) * 0.75f * overlayAlpha),
          radius = ringRadius,
          center = pt,
          style = Stroke(width = 3f),
        )
        drawCircle(
          color = markerColor.copy(alpha = 0.28f * overlayAlpha),
          radius = 15f,
          center = pt,
        )
        drawCircle(
          color = markerColor.copy(alpha = 0.95f * overlayAlpha),
          radius = 6.5f,
          center = pt,
        )
        // Crosshair ticks for IV cannulation alignment
        drawLine(
          color = Color.White.copy(alpha = 0.85f * overlayAlpha),
          start = Offset(pt.x - 12f, pt.y),
          end = Offset(pt.x + 12f, pt.y),
          strokeWidth = 2f,
        )
        drawLine(
          color = Color.White.copy(alpha = 0.85f * overlayAlpha),
          start = Offset(pt.x, pt.y - 12f),
          end = Offset(pt.x, pt.y + 12f),
          strokeWidth = 2f,
        )
      }
    }

    // 9. Anatomical Nomenclature Callouts (Persian + Latin)
    if (settings.showAnatomicalLabels && settings.showSuperficialVeins) {
      val labeledVeins =
        projectedList.filter {
          it.vein.category == VesselCategory.SUPERFICIAL_TARGET || it.vein.id == selectedVeinId
        }
      for ((idx, pv) in labeledVeins.withIndex()) {
        val anchorIdx = pv.vein.labelPointIndex.coerceIn(0, pv.points.lastIndex)
        val anchor = pv.points[anchorIdx]
        val offsetSide = if (idx % 2 == 0) 42f else -42f
        val labelCenter = Offset(
          x = (anchor.x + offsetSide).coerceIn(110f, w - 110f),
          y = (anchor.y - 18f).coerceIn(50f, h - 50f),
        )

        drawLine(
          color = Color.White.copy(alpha = 0.65f * overlayAlpha),
          start = anchor,
          end = labelCenter,
          strokeWidth = 2f,
        )

        val text = pv.vein.nameFa
        val latin = pv.vein.nameLatin
        val textWidth = maxOf(labelPaint.measureText(text), subLabelPaint.measureText(latin)) + 26f
        val boxLeft = labelCenter.x - textWidth / 2f
        val boxTop = labelCenter.y - 34f
        val boxRight = labelCenter.x + textWidth / 2f
        val boxBottom = labelCenter.y + 22f

        badgePaint.color = android.graphics.Color.argb((195 * overlayAlpha).toInt(), 8, 17, 26)
        drawContext.canvas.nativeCanvas.drawRoundRect(
          boxLeft,
          boxTop,
          boxRight,
          boxBottom,
          14f,
          14f,
          badgePaint,
        )

        labelPaint.color = baseVeinColor.copy(alpha = overlayAlpha).toArgb()
        labelPaint.textAlign = Paint.Align.CENTER
        drawContext.canvas.nativeCanvas.drawText(text, labelCenter.x, labelCenter.y - 6f, labelPaint)

        subLabelPaint.color = Color(0xFFB7D1E2).copy(alpha = overlayAlpha).toArgb()
        subLabelPaint.textAlign = Paint.Align.CENTER
        drawContext.canvas.nativeCanvas.drawText(latin, labelCenter.x, labelCenter.y + 15f, subLabelPaint)
      }
    }

    latestProjectedVeins = projectedList
    onProjectedVeinsUpdated?.invoke(projectedList, projectedSites)
  }
}

fun DrawScope.buildSmoothPath(points: List<Offset>): Path {
  val path = Path()
  if (points.isEmpty()) return path
  path.moveTo(points[0].x, points[0].y)
  if (points.size == 1) return path
  for (i in 0 until points.size - 1) {
    val p0 = points[i]
    val p1 = points[i + 1]
    val mid = Offset((p0.x + p1.x) * 0.5f, (p0.y + p1.y) * 0.5f)
    if (i == 0) {
      path.lineTo(mid.x, mid.y)
    } else {
      path.quadraticTo(p0.x, p0.y, mid.x, mid.y)
    }
  }
  path.lineTo(points.last().x, points.last().y)
  return path
}

fun shiftHue(color: Color, hueShiftDeg: Float): Color {
  if (kotlin.math.abs(hueShiftDeg) < 1f) return color
  val hsv = FloatArray(3)
  android.graphics.Color.colorToHSV(color.toArgb(), hsv)
  hsv[0] = ((hsv[0] + hueShiftDeg) % 360f + 360f) % 360f
  return Color(android.graphics.Color.HSVToColor((color.alpha * 255).toInt(), hsv))
}
