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
import androidx.compose.ui.graphics.drawscope.clipPath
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
      textSize = 21f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
  }
  val subLabelPaint = remember {
    Paint().apply {
      isAntiAlias = true
      textSize = 15f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
  }
  val badgePaint = remember {
    Paint().apply {
      isAntiAlias = true
      style = Paint.Style.FILL
    }
  }
  val scanHintPaint = remember {
    Paint().apply {
      isAntiAlias = true
      textSize = 24f
      textAlign = Paint.Align.CENTER
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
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
          if (!tracking.isDetected) return@detectTapGestures
          var bestVein: VeinSegment? = null
          var bestDist = 60f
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

    // 3. STRICT GATE: When no real hand/arm is detected, NEVER show veins or serum markers!
    if (!tracking.isDetected) {
      drawScanningGuideReticle(w, h, pulse, scanHintPaint)
      latestProjectedVeins = emptyList()
      onProjectedVeinsUpdated?.invoke(emptyList(), emptyList())
      return@Canvas
    }

    // 4. Computer-Vision vessel ridge enhancement overlay (only when hand confirmed!)
    if (settings.enableCvEnhancement) {
      val vesselBmp = tracking.vesselOverlayBitmap
      if (vesselBmp != null) {
        drawImage(
          image = vesselBmp.asImageBitmap(),
          dstOffset = IntOffset(eyeParallaxOffsetPx.toInt(), 0),
          dstSize = IntSize(w.toInt(), h.toInt()),
          alpha = (0.38f + settings.prominenceIntensity * 0.45f).coerceIn(0.25f, 0.88f),
        )
      }
    }

    fun projectPoint(p: Vec3): Offset {
      val ex = tracking.elbowNormX * w
      val ey = tracking.elbowNormY * h
      val wx = tracking.wristNormX * w
      val wy = tracking.wristNormY * h
      val hx = tracking.handNormX * w
      val hy = tracking.handNormY * h

      val baseCenter =
        if (p.y <= -0.12f) {
          val t = ((p.y + 1.0f) / 0.88f).coerceIn(-0.15f, 1f)
          Offset(ex + (wx - ex) * t, ey + (wy - ey) * t)
        } else {
          val t = ((p.y + 0.12f) / 0.70f).coerceIn(0f, 1.35f)
          Offset(wx + (hx - wx) * t, wy + (hy - wy) * t)
        }

      val segDx = if (p.y <= -0.12f) (wx - ex) else (hx - wx)
      val segDy = if (p.y <= -0.12f) (wy - ey) else (hy - wy)
      val segLen = hypot(segDx, segDy).coerceAtLeast(1f)
      val perpX = -segDy / segLen
      val perpY = segDx / segLen

      val armWidthPx = tracking.forearmWidthNorm * w
      val taper =
        when {
          p.y < -0.12f -> 1.12f - ((p.y + 1.0f) / 0.88f) * 0.28f
          p.y < 0.35f -> 0.84f + ((p.y + 0.12f) / 0.47f) * 0.18f
          else -> 0.92f
        }

      val lateralScale = armWidthPx * taper * 1.45f
      val bendOffset = tracking.bendFactor * armWidthPx * 0.35f * (1f - p.y * p.y)
      val depthParallax = eyeParallaxOffsetPx * (1f + p.z * 0.65f)

      val xSigned = if (showDorsal) p.x else -p.x
      return Offset(
        x = baseCenter.x + perpX * (xSigned * lateralScale + bendOffset) + depthParallax,
        y = baseCenter.y + perpY * (xSigned * lateralScale + bendOffset),
      )
    }

    // 5. Light-Blue Hand Shadow + Dermal Tissue Texture + Crisp Hand & Finger Linear Contour
    val clarity = settings.handShadowClarity.coerceIn(0f, 1f)
    val handSilhouettePath =
      buildTrackedHandSilhouettePath(
        tracking = tracking,
        w = w,
        h = h,
        eyeParallaxOffsetPx = eyeParallaxOffsetPx,
        projectPoint = ::projectPoint,
      )

    if (settings.showSkinLayer && clarity > 0.02f) {
      val blueShadowAlpha = (clarity * 0.38f * (1.15f - settings.skinTransparency * 0.45f)).coerceIn(0.05f, 0.48f)
      val dermalTissueAlpha = (clarity * 0.24f * (1f - settings.skinTransparency * 0.65f)).coerceIn(0.03f, 0.28f)

      clipPath(handSilhouettePath) {
        // Light-blue soft biometric illumination shadow across the hand & forearm
        drawPath(
          path = handSilhouettePath,
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  Color(0xFF7DD3FC).copy(alpha = blueShadowAlpha),
                  Color(0xFF0EA5E9).copy(alpha = blueShadowAlpha * 0.62f),
                  Color(0xFF0369A1).copy(alpha = blueShadowAlpha * 0.28f),
                ),
              center = Offset(tracking.wristNormX * w, tracking.wristNormY * h),
              radius = maxOf(w, h) * 0.55f,
            ),
        )
        // Subtle warm dermal subsurface tint + fine anatomical tissue lines
        drawPath(
          path = handSilhouettePath,
          color = Color(0xFFD9A389).copy(alpha = dermalTissueAlpha),
        )

        // Micro-anatomical tissue texture grain & wrist/knuckle creases
        val tissueAlpha = (clarity * 0.22f).coerceIn(0.02f, 0.26f)
        val wristL = projectPoint(Vec3(-0.20f, -0.12f, 0f))
        val wristR = projectPoint(Vec3(0.20f, -0.12f, 0f))
        drawLine(
          color = Color(0xFFBAE6FD).copy(alpha = tissueAlpha),
          start = wristL,
          end = wristR,
          strokeWidth = 2.2f,
        )
        val knuckleL = projectPoint(Vec3(-0.22f, 0.44f, 0f))
        val knuckleR = projectPoint(Vec3(0.22f, 0.44f, 0f))
        drawLine(
          color = Color(0xFFBAE6FD).copy(alpha = tissueAlpha * 0.85f),
          start = knuckleL,
          end = knuckleR,
          strokeWidth = 1.8f,
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
        )
      }
    }

    // Linear Contour Outline around Hand & Fingers
    if (settings.showHandContour) {
      val contourGlowAlpha = (0.28f + clarity * 0.48f).coerceIn(0.2f, 0.78f)
      val contourLineAlpha = (0.55f + clarity * 0.45f).coerceIn(0.45f, 1.0f)
      drawPath(
        path = handSilhouettePath,
        color = Color(0xFF38BDF8).copy(alpha = contourGlowAlpha),
        style = Stroke(width = 7.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
      )
      drawPath(
        path = handSilhouettePath,
        color = Color(0xFFE0F2FE).copy(alpha = contourLineAlpha),
        style = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
      )

      // Also draw crisp anatomical finger boundary curves when ML Kit or PCA provides hand pose
      if (tracking.contourNorm.size < 16) {
        drawAnatomicalFingerOutlines(::projectPoint, contourLineAlpha)
      }
    }

    // 6. Layered Muscle Group Rendering (underneath superficial veins)
    if (settings.showMuscleLayer) {
      for (muscle in AnatomyCatalog.muscles) {
        val isFrontSide = if (showDorsal) muscle.center3D.z <= 0.05f else muscle.center3D.z >= -0.05f
        val muscleAlpha =
          (if (isFrontSide) 0.58f else 0.22f) * (0.45f + settings.skinTransparency * 0.55f)
        val baseMuscleColor = Color(muscle.colorHex).copy(alpha = muscleAlpha)

        for (fiber in muscle.fiberPoints3D) {
          val pts = fiber.map { projectPoint(it) }
          if (pts.size >= 2) {
            val fPath = buildSmoothPath(pts)
            drawPath(
              path = fPath,
              color = baseMuscleColor,
              style = Stroke(width = 12f * settings.veinWidthScale.coerceAtMost(1.5f), cap = StrokeCap.Round),
            )
            drawPath(
              path = fPath,
              color = Color(0xFFFFB3BA).copy(alpha = muscleAlpha * 0.35f),
              style = Stroke(width = 3f, cap = StrokeCap.Round),
            )
          }
        }
      }
    }

    val baseVeinColor = shiftHue(settings.veinColorPreset.primaryColor, settings.customHueShift)
    val highlightColor = shiftHue(settings.veinColorPreset.highlightColor, settings.customHueShift)
    val shadowTint = settings.veinColorPreset.shadowTint

    val projectedList = mutableListOf<ProjectedArVein>()

    // 7. Deep Vital Arteries
    if (settings.showDeepVessels) {
      for (vessel in AnatomyCatalog.veins.filter { it.category == VesselCategory.DEEP_ARTERY }) {
        val pts = vessel.points3D.map { projectPoint(it) }
        projectedList.add(ProjectedArVein(vessel, pts))
        val path = buildSmoothPath(pts)
        val pulseAlpha = (0.62f + 0.35f * sin(pulse * 2f * PI.toFloat()))
        drawPath(
          path = path,
          color = ArterialCrimson.copy(alpha = pulseAlpha * 0.38f),
          style = Stroke(width = 16f * settings.veinWidthScale, cap = StrokeCap.Round),
        )
        drawPath(
          path = path,
          color = ArterialCrimson.copy(alpha = pulseAlpha),
          style =
            Stroke(
              width = 6f * settings.veinWidthScale,
              cap = StrokeCap.Round,
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 9f), pulse * 25f),
            ),
        )
      }
    }

    // 8. Superficial Veins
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
          (7.2f * vein.baseWidthWeight * settings.veinWidthScale * (if (isSelected) 1.3f else 1f))
            .coerceIn(3f, 26f)
        val lightBoost = (0.68f + settings.lightIntensity * 0.45f) * settings.lightingEnvironment.glowBoost
        val mainAlpha =
          (0.84f * sideFactor * emphasisBoost * (0.45f + settings.skinTransparency * 0.55f))
            .coerceIn(0.10f, 0.98f)

        val path = buildSmoothPath(pts)

        val shadowOffset = 4f + settings.prominenceIntensity * 7.5f
        val shadowAlpha =
          (settings.prominenceIntensity * settings.lightingEnvironment.shadowOpacity * sideFactor)
            .coerceIn(0f, 0.85f)
        if (shadowAlpha > 0.03f) {
          val shadowPath = buildSmoothPath(pts.map { Offset(it.x + shadowOffset, it.y + shadowOffset * 1.15f) })
          drawPath(
            path = shadowPath,
            color = shadowTint.copy(alpha = shadowAlpha),
            style = Stroke(width = strokePx * 1.38f, cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
        }

        val glowAlpha = (0.30f * lightBoost * sideFactor * emphasisBoost).coerceIn(0.02f, 0.62f)
        drawPath(
          path = path,
          color = baseVeinColor.copy(alpha = glowAlpha),
          style = Stroke(width = strokePx * 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        drawPath(
          path = path,
          color = (if (isSelected) Color.White else baseVeinColor).copy(alpha = mainAlpha),
          style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        val ridgeAlpha = (settings.prominenceIntensity * 0.74f * lightBoost * sideFactor).coerceIn(0f, 0.92f)
        if (ridgeAlpha > 0.05f) {
          val ridgePath = buildSmoothPath(pts.map { Offset(it.x - strokePx * 0.14f, it.y - strokePx * 0.14f) })
          drawPath(
            path = ridgePath,
            color = highlightColor.copy(alpha = ridgeAlpha),
            style = Stroke(width = (strokePx * 0.34f).coerceAtLeast(1.4f), cap = StrokeCap.Round),
          )
        }
      }
    }

    // 9. Special IV / Serum Cannulation Target Markers (only when hand is confirmed!)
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

        val ringRadius = 14f + pulse * 15f
        drawCircle(
          color = markerColor.copy(alpha = (1f - pulse) * 0.75f),
          radius = ringRadius,
          center = pt,
          style = Stroke(width = 2.6f),
        )
        drawCircle(
          color = markerColor.copy(alpha = 0.28f),
          radius = 13f,
          center = pt,
        )
        drawCircle(
          color = markerColor.copy(alpha = 0.96f),
          radius = 5.5f,
          center = pt,
        )
        drawLine(
          color = Color.White.copy(alpha = 0.85f),
          start = Offset(pt.x - 10f, pt.y),
          end = Offset(pt.x + 10f, pt.y),
          strokeWidth = 1.8f,
        )
        drawLine(
          color = Color.White.copy(alpha = 0.85f),
          start = Offset(pt.x, pt.y - 10f),
          end = Offset(pt.x, pt.y + 10f),
          strokeWidth = 1.8f,
        )
      }
    }

    // 10. Compact Anatomical Nomenclature Callouts
    if (settings.showAnatomicalLabels && settings.showSuperficialVeins) {
      val labeledVeins =
        projectedList.filter {
          it.vein.category == VesselCategory.SUPERFICIAL_TARGET || it.vein.id == selectedVeinId
        }
      for ((idx, pv) in labeledVeins.withIndex()) {
        val anchorIdx = pv.vein.labelPointIndex.coerceIn(0, pv.points.lastIndex)
        val anchor = pv.points[anchorIdx]
        val offsetSide = if (idx % 2 == 0) 40f else -40f
        val labelCenter =
          Offset(
            x = (anchor.x + offsetSide).coerceIn(92f, w - 92f),
            y = (anchor.y - 16f).coerceIn(48f, h - 48f),
          )

        drawLine(
          color = Color.White.copy(alpha = 0.65f),
          start = anchor,
          end = labelCenter,
          strokeWidth = 1.6f,
        )

        val text = pv.vein.nameFa
        val latin = pv.vein.nameLatin
        val textWidth = maxOf(labelPaint.measureText(text), subLabelPaint.measureText(latin)) + 20f
        val boxLeft = labelCenter.x - textWidth / 2f
        val boxTop = labelCenter.y - 26f
        val boxRight = labelCenter.x + textWidth / 2f
        val boxBottom = labelCenter.y + 18f

        badgePaint.color = android.graphics.Color.argb(198, 8, 17, 26)
        drawContext.canvas.nativeCanvas.drawRoundRect(
          boxLeft,
          boxTop,
          boxRight,
          boxBottom,
          10f,
          10f,
          badgePaint,
        )

        labelPaint.color =
          (if (pv.vein.category == VesselCategory.DEEP_ARTERY) ArterialCrimson else baseVeinColor).toArgb()
        labelPaint.textAlign = Paint.Align.CENTER
        drawContext.canvas.nativeCanvas.drawText(text, labelCenter.x, labelCenter.y - 4f, labelPaint)

        subLabelPaint.color = Color(0xFFB7D1E2).toArgb()
        subLabelPaint.textAlign = Paint.Align.CENTER
        drawContext.canvas.nativeCanvas.drawText(latin, labelCenter.x, labelCenter.y + 12f, subLabelPaint)
      }
    }

    latestProjectedVeins = projectedList
    onProjectedVeinsUpdated?.invoke(projectedList, projectedSites)
  }
}

private fun DrawScope.drawScanningGuideReticle(
  w: Float,
  h: Float,
  pulse: Float,
  hintPaint: Paint,
) {
  val boxW = w * 0.62f
  val boxH = h * 0.48f
  val left = (w - boxW) * 0.5f
  val top = (h - boxH) * 0.5f
  val right = left + boxW
  val bottom = top + boxH
  val corner = 34f
  val alpha = 0.42f + 0.25f * sin(pulse * 2f * PI.toFloat())
  val color = BiometricCyan.copy(alpha = alpha)

  // Four clean optical corner brackets
  drawLine(color, Offset(left, top), Offset(left + corner, top), strokeWidth = 3f, cap = StrokeCap.Round)
  drawLine(color, Offset(left, top), Offset(left, top + corner), strokeWidth = 3f, cap = StrokeCap.Round)

  drawLine(color, Offset(right, top), Offset(right - corner, top), strokeWidth = 3f, cap = StrokeCap.Round)
  drawLine(color, Offset(right, top), Offset(right, top + corner), strokeWidth = 3f, cap = StrokeCap.Round)

  drawLine(color, Offset(left, bottom), Offset(left + corner, bottom), strokeWidth = 3f, cap = StrokeCap.Round)
  drawLine(color, Offset(left, bottom), Offset(left, bottom - corner), strokeWidth = 3f, cap = StrokeCap.Round)

  drawLine(color, Offset(right, bottom), Offset(right - corner, bottom), strokeWidth = 3f, cap = StrokeCap.Round)
  drawLine(color, Offset(right, bottom), Offset(right, bottom - corner), strokeWidth = 3f, cap = StrokeCap.Round)

  // Subtle scanning beam
  val scanY = top + boxH * pulse
  drawLine(
    brush =
      Brush.horizontalGradient(
        listOf(Color.Transparent, BiometricCyan.copy(alpha = 0.45f), Color.Transparent)
      ),
    start = Offset(left + 12f, scanY),
    end = Offset(right - 12f, scanY),
    strokeWidth = 2.5f,
  )

  hintPaint.color = android.graphics.Color.argb(200, 178, 240, 255)
  drawContext.canvas.nativeCanvas.drawText(
    "دست یا ساعد را در کادر قرار دهید",
    w * 0.5f,
    bottom + 36f,
    hintPaint,
  )
}

private fun buildTrackedHandSilhouettePath(
  tracking: HandArmTrackingState,
  w: Float,
  h: Float,
  eyeParallaxOffsetPx: Float,
  projectPoint: (Vec3) -> Offset,
): Path {
  if (tracking.contourNorm.size >= 16) {
    val pts =
      tracking.contourNorm.map { (nx, ny) ->
        Offset(nx * w + eyeParallaxOffsetPx, ny * h)
      }
    val path = Path()
    val firstMid = Offset((pts.last().x + pts.first().x) * 0.5f, (pts.last().y + pts.first().y) * 0.5f)
    path.moveTo(firstMid.x, firstMid.y)
    for (i in pts.indices) {
      val cur = pts[i]
      val next = pts[(i + 1) % pts.size]
      val mid = Offset((cur.x + next.x) * 0.5f, (cur.y + next.y) * 0.5f)
      path.quadraticTo(cur.x, cur.y, mid.x, mid.y)
    }
    path.close()
    return path
  }

  // Fallback anatomical 5-finger + palm + wrist + forearm closed contour
  val outlineModel =
    listOf(
      Vec3(-0.30f, -0.96f, 0f),
      Vec3(-0.24f, -0.52f, 0f),
      Vec3(-0.19f, -0.12f, 0f),
      Vec3(-0.25f, 0.10f, 0f),
      Vec3(-0.39f, 0.34f, 0f),
      Vec3(-0.42f, 0.52f, 0f), // Thumb tip
      Vec3(-0.32f, 0.42f, 0f),
      Vec3(-0.24f, 0.46f, 0f),
      Vec3(-0.22f, 0.88f, 0f), // Index tip
      Vec3(-0.14f, 0.88f, 0f),
      Vec3(-0.12f, 0.52f, 0f),
      Vec3(-0.09f, 0.96f, 0f), // Middle tip
      Vec3(-0.01f, 0.96f, 0f),
      Vec3(0.02f, 0.51f, 0f),
      Vec3(0.05f, 0.89f, 0f), // Ring tip
      Vec3(0.13f, 0.88f, 0f),
      Vec3(0.14f, 0.48f, 0f),
      Vec3(0.19f, 0.77f, 0f), // Pinky tip
      Vec3(0.26f, 0.74f, 0f),
      Vec3(0.24f, 0.30f, 0f),
      Vec3(0.20f, -0.12f, 0f),
      Vec3(0.24f, -0.52f, 0f),
      Vec3(0.30f, -0.96f, 0f),
    )
  val pts = outlineModel.map(projectPoint)
  val path = Path()
  path.moveTo(pts.first().x, pts.first().y)
  for (i in 1 until pts.size) {
    val prev = pts[i - 1]
    val cur = pts[i]
    val mid = Offset((prev.x + cur.x) * 0.5f, (prev.y + cur.y) * 0.5f)
    path.quadraticTo(prev.x, prev.y, mid.x, mid.y)
  }
  path.close()
  return path
}

private fun DrawScope.drawAnatomicalFingerOutlines(
  projectPoint: (Vec3) -> Offset,
  alpha: Float,
) {
  val fingers =
    listOf(
      listOf(Vec3(-0.24f, 0.14f, 0f), Vec3(-0.36f, 0.34f, 0f), Vec3(-0.40f, 0.50f, 0f)),
      listOf(Vec3(-0.18f, 0.46f, 0f), Vec3(-0.18f, 0.68f, 0f), Vec3(-0.18f, 0.88f, 0f)),
      listOf(Vec3(-0.05f, 0.50f, 0f), Vec3(-0.05f, 0.74f, 0f), Vec3(-0.05f, 0.95f, 0f)),
      listOf(Vec3(0.08f, 0.48f, 0f), Vec3(0.08f, 0.70f, 0f), Vec3(0.09f, 0.88f, 0f)),
      listOf(Vec3(0.20f, 0.44f, 0f), Vec3(0.21f, 0.61f, 0f), Vec3(0.22f, 0.76f, 0f)),
    )
  for (f in fingers) {
    val pts = f.map(projectPoint)
    drawPath(
      path = buildSmoothPath(pts),
      color = Color(0xFFBAE6FD).copy(alpha = alpha * 0.65f),
      style = Stroke(width = 2.0f, cap = StrokeCap.Round),
    )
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
