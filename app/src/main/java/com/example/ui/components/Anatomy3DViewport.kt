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
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import com.example.model.AnatomyCatalog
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class Projected3DVein(
  val vein: VeinSegment,
  val points: List<Offset>,
  val avgDepth: Float,
)

data class Projected3DSite(
  val site: IvTargetSite,
  val offset: Offset,
  val depth: Float,
)

private data class Renderable3DSegment(
  val zDepth: Float,
  val drawAction: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit,
)

@Composable
fun Anatomy3DViewport(
  yawDeg: Float,
  pitchDeg: Float,
  zoom: Float,
  settings: SimulationSettings,
  selectedVeinId: String?,
  modifier: Modifier = Modifier,
  eyeParallaxDeg: Float = 0f,
  interactiveGestures: Boolean = true,
  onTransformChange: (yawDelta: Float, pitchDelta: Float, zoomFactor: Float) -> Unit = { _, _, _ -> },
  onProjectedUpdated: ((List<Projected3DVein>, List<Projected3DSite>) -> Unit)? = null,
  onVeinSelected: (VeinSegment) -> Unit = {},
) {
  val infiniteTransition = rememberInfiniteTransition(label = "3d_pulse")
  val pulse by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(1500, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "3d_iv_pulse",
    )

  val labelPaint = remember {
    Paint().apply {
      isAntiAlias = true
      textSize = 26f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
  }
  val subLabelPaint = remember {
    Paint().apply {
      isAntiAlias = true
      textSize = 19f
    }
  }
  val bgPaint = remember {
    Paint().apply {
      isAntiAlias = true
      style = Paint.Style.FILL
    }
  }

  // Precompute 3D volumetric arm shell rings (elbow -> forearm -> wrist -> hand) and 5 fingers
  val armRings = remember { buildArmRings3D() }
  val fingerBones = remember { buildFingers3D() }
  val boneRadii = remember {
    listOf(
      // Radius & Ulna pair inside deep forearm
      listOf(Vec3(-0.08f, -0.96f, 0.0f), Vec3(-0.09f, -0.52f, 0.0f), Vec3(-0.08f, -0.12f, 0.0f)),
      listOf(Vec3(0.08f, -0.96f, 0.0f), Vec3(0.08f, -0.52f, 0.0f), Vec3(0.07f, -0.12f, 0.0f)),
    )
  }

  var latestVeins: List<Projected3DVein> = remember { emptyList() }

  val gestureModifier =
    if (interactiveGestures) {
      modifier
        .pointerInput(Unit) {
          detectTransformGestures { _, pan, gestureZoom, _ ->
            onTransformChange(pan.x * 0.42f, pan.y * 0.32f, gestureZoom)
          }
        }
        .pointerInput(yawDeg, pitchDeg, zoom) {
          detectTapGestures { tap ->
            var best: VeinSegment? = null
            var bestDist = 56f
            for (pv in latestVeins) {
              if (pv.avgDepth < -0.18f) continue
              for (pt in pv.points) {
                val d = hypot(pt.x - tap.x, pt.y - tap.y)
                if (d < bestDist) {
                  bestDist = d
                  best = pv.vein
                }
              }
            }
            if (best != null) {
              onVeinSelected(best)
            }
          }
        }
    } else {
      modifier
    }

  Canvas(modifier = gestureModifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val sectionYCenter = (settings.activeSection.yMin + settings.activeSection.yMax) * 0.5f
    val baseScale = minOf(w, h) * 0.43f * zoom
    val cy = h * 0.52f - sectionYCenter * baseScale * 0.65f

    // Subtle surgical radial spotlight behind 3D model
    val lightBoost = settings.lightIntensity * settings.lightingEnvironment.ambientMultiplier
    drawRect(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              Color(0xFF0E2333).copy(alpha = (0.75f * lightBoost).coerceIn(0.25f, 1f)),
              Color(0xFF050A0F),
            ),
          center = Offset(cx, cy),
          radius = maxOf(w, h) * 0.72f,
        )
    )

    val yawRad = Math.toRadians((yawDeg + eyeParallaxDeg).toDouble()).toFloat()
    val pitchRad = Math.toRadians(pitchDeg.toDouble()).toFloat()
    val cosY = cos(yawRad)
    val sinY = sin(yawRad)
    val cosP = cos(pitchRad)
    val sinP = sin(pitchRad)

    data class Proj3D(val screen: Offset, val rotZ: Float, val normalZ: Float)

    fun rotateAndProject(v: Vec3): Proj3D {
      // Rotate around Y (360° pronation/supination), then X (pitch tilt)
      val x1 = v.x * cosY + v.z * sinY
      val z1 = -v.x * sinY + v.z * cosY
      val y2 = v.y * cosP - z1 * sinP
      val z2 = v.y * sinP + z1 * cosP

      val cameraDist = 2.65f
      val persp = cameraDist / (cameraDist - z2).coerceAtLeast(0.6f)
      return Proj3D(
        screen = Offset(cx + x1 * baseScale * persp, cy + y2 * baseScale * persp),
        rotZ = z2,
        normalZ = z2,
      )
    }

    val renderQueue = mutableListOf<Renderable3DSegment>()

    // 1. Deep Bones (Radius & Ulna) when muscles or deep vessels or translucent skin visible
    if (settings.showMuscleLayer || settings.showDeepVessels || settings.skinTransparency > 0.35f) {
      for (bone in boneRadii) {
        val projs = bone.map { rotateAndProject(it) }
        val avgZ = projs.map { it.rotZ }.average().toFloat() - 0.12f
        renderQueue.add(
          Renderable3DSegment(avgZ) {
            val pts = projs.map { it.screen }
            drawPath(
              path = buildSmoothPath(pts),
              color = Color(0xFFD8D6CC).copy(alpha = 0.25f * settings.skinTransparency.coerceAtLeast(0.25f)),
              style = Stroke(width = 16f * zoom, cap = StrokeCap.Round),
            )
          }
        )
      }
    }

    // 2. Volumetric 3D Arm / Hand Skin Mesh Rings & Fingers
    val skinAlpha =
      if (settings.showSkinLayer) ((1f - settings.skinTransparency) * 0.72f + 0.14f).coerceIn(0.10f, 0.88f)
      else 0.08f

    for (rIdx in 0 until armRings.size - 1) {
      val ringA = armRings[rIdx]
      val ringB = armRings[rIdx + 1]
      val segCount = ringA.size
      for (s in 0 until segCount) {
        val nextS = (s + 1) % segCount
        val p00 = rotateAndProject(ringA[s])
        val p10 = rotateAndProject(ringA[nextS])
        val p11 = rotateAndProject(ringB[nextS])
        val p01 = rotateAndProject(ringB[s])
        val avgZ = (p00.rotZ + p10.rotZ + p11.rotZ + p01.rotZ) * 0.25f

        // Simple directional diffuse lighting
        val shade = ((avgZ + 0.32f) * 1.4f * lightBoost).coerceIn(0.28f, 1.05f)
        val quadColor =
          Color(
            red = (0.76f * shade).coerceIn(0f, 1f),
            green = (0.55f * shade).coerceIn(0f, 1f),
            blue = (0.46f * shade).coerceIn(0f, 1f),
            alpha = skinAlpha,
          )

        renderQueue.add(
          Renderable3DSegment(avgZ - 0.02f) {
            val quad = Path().apply {
              moveTo(p00.screen.x, p00.screen.y)
              lineTo(p10.screen.x, p10.screen.y)
              lineTo(p11.screen.x, p11.screen.y)
              lineTo(p01.screen.x, p01.screen.y)
              close()
            }
            drawPath(path = quad, color = quadColor)
            drawPath(
              path = quad,
              color = Color(0xFF4BE8FF).copy(alpha = 0.06f),
              style = Stroke(width = 1f),
            )
          }
        )
      }
    }

    // 3D Fingers
    for (finger in fingerBones) {
      val projs = finger.points.map { rotateAndProject(it) }
      val avgZ = projs.map { it.rotZ }.average().toFloat()
      val shade = ((avgZ + 0.25f) * 1.3f * lightBoost).coerceIn(0.32f, 1f)
      renderQueue.add(
        Renderable3DSegment(avgZ - 0.01f) {
          val pts = projs.map { it.screen }
          drawPath(
            path = buildSmoothPath(pts),
            color = Color(0.75f * shade, 0.54f * shade, 0.45f * shade, skinAlpha),
            style = Stroke(width = finger.thickness * zoom * 68f, cap = StrokeCap.Round),
          )
          drawPath(
            path = buildSmoothPath(pts),
            color = BiometricCyan.copy(alpha = 0.12f),
            style = Stroke(width = finger.thickness * zoom * 68f, cap = StrokeCap.Round),
          )
        }
      )
    }

    // 3. 3D Muscle Layer (when Muscle Layer Icon is active!)
    if (settings.showMuscleLayer) {
      for (muscle in AnatomyCatalog.muscles) {
        for (fiber in muscle.fiberPoints3D) {
          val projs = fiber.map { rotateAndProject(it) }
          val avgZ = projs.map { it.rotZ }.average().toFloat()
          val mColor = Color(muscle.colorHex)
          renderQueue.add(
            Renderable3DSegment(avgZ + 0.02f) {
              val pts = projs.map { it.screen }
              val fPath = buildSmoothPath(pts)
              drawPath(
                path = fPath,
                color = mColor.copy(alpha = 0.78f),
                style = Stroke(width = 13f * zoom, cap = StrokeCap.Round),
              )
              drawPath(
                path = fPath,
                color = Color(0xFFFFC1C8).copy(alpha = 0.34f * lightBoost.coerceIn(0.4f, 1.2f)),
                style = Stroke(width = 3.2f * zoom, cap = StrokeCap.Round),
              )
            }
          )
        }
      }
    }

    // 4. Deep Arteries
    if (settings.showDeepVessels) {
      for (artery in AnatomyCatalog.veins.filter { it.category == VesselCategory.DEEP_ARTERY }) {
        val projs = artery.points3D.map { rotateAndProject(it) }
        val avgZ = projs.map { it.rotZ }.average().toFloat()
        renderQueue.add(
          Renderable3DSegment(avgZ + 0.03f) {
            val pts = projs.map { it.screen }
            val aPath = buildSmoothPath(pts)
            val pulseAlpha = 0.6f + 0.35f * sin(pulse * 2f * PI.toFloat())
            drawPath(
              path = aPath,
              color = ArterialCrimson.copy(alpha = pulseAlpha * 0.35f),
              style = Stroke(width = 14f * settings.veinWidthScale * zoom, cap = StrokeCap.Round),
            )
            drawPath(
              path = aPath,
              color = ArterialCrimson.copy(alpha = pulseAlpha),
              style =
                Stroke(
                  width = 5.5f * settings.veinWidthScale * zoom,
                  cap = StrokeCap.Round,
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 8f), pulse * 24f),
                ),
            )
          }
        )
      }
    }

    // 5. Superficial Veins with 3D lighting, prominence & shadows
    val baseVeinColor = shiftHue(settings.veinColorPreset.primaryColor, settings.customHueShift)
    val highlightColor = shiftHue(settings.veinColorPreset.highlightColor, settings.customHueShift)
    val shadowTint = settings.veinColorPreset.shadowTint
    val projected3DVeins = mutableListOf<Projected3DVein>()

    if (settings.showSuperficialVeins) {
      for (vein in AnatomyCatalog.veins.filter { it.category != VesselCategory.DEEP_ARTERY }) {
        val projs = vein.points3D.map { rotateAndProject(it) }
        val pts = projs.map { it.screen }
        val avgZ = projs.map { it.rotZ }.average().toFloat()
        projected3DVeins.add(Projected3DVein(vein, pts, avgZ))

        val isFront = avgZ >= -0.06f
        val isSelected = vein.id == selectedVeinId
        val avgY = vein.points3D.map { it.y }.average().toFloat()
        val inActiveSection = avgY in settings.activeSection.yMin..settings.activeSection.yMax
        val isPrimary = vein.category == VesselCategory.SUPERFICIAL_TARGET
        val emphasis =
          when {
            !inActiveSection -> 0.25f
            !settings.emphasizeTargetVeins -> 1f
            isPrimary -> 1.25f
            else -> 0.52f
          }
        val depthFade = if (isFront) 1.0f else 0.28f
        val strokePx =
          (7.2f * vein.baseWidthWeight * settings.veinWidthScale * zoom * (if (isSelected) 1.3f else 1f))
            .coerceIn(2.5f, 30f)

        renderQueue.add(
          Renderable3DSegment(avgZ + 0.05f) {
            val path = buildSmoothPath(pts)
            val shadowOff = (3.5f + settings.prominenceIntensity * 7.5f) * zoom
            val shadowAlpha =
              (settings.prominenceIntensity * settings.lightingEnvironment.shadowOpacity * depthFade)
                .coerceIn(0f, 0.85f)

            if (shadowAlpha > 0.04f) {
              val sPath = buildSmoothPath(pts.map { Offset(it.x + shadowOff, it.y + shadowOff) })
              drawPath(
                path = sPath,
                color = shadowTint.copy(alpha = shadowAlpha),
                style = Stroke(width = strokePx * 1.35f, cap = StrokeCap.Round, join = StrokeJoin.Round),
              )
            }

            drawPath(
              path = path,
              color = baseVeinColor.copy(alpha = (0.30f * lightBoost * depthFade * emphasis).coerceIn(0.03f, 0.65f)),
              style = Stroke(width = strokePx * 2.0f, cap = StrokeCap.Round),
            )

            drawPath(
              path = path,
              color = (if (isSelected) Color.White else baseVeinColor).copy(alpha = (0.94f * depthFade * emphasis).coerceIn(0.1f, 1f)),
              style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            val ridgeAlpha = (settings.prominenceIntensity * 0.78f * lightBoost * depthFade).coerceIn(0f, 0.95f)
            if (ridgeAlpha > 0.05f) {
              val rPath = buildSmoothPath(pts.map { Offset(it.x - strokePx * 0.14f, it.y - strokePx * 0.14f) })
              drawPath(
                path = rPath,
                color = highlightColor.copy(alpha = ridgeAlpha),
                style = Stroke(width = (strokePx * 0.34f).coerceAtLeast(1.4f), cap = StrokeCap.Round),
              )
            }
          }
        )
      }
    }

    // 6. IV / Serum Target Markers in 3D space
    val projected3DSites = mutableListOf<Projected3DSite>()
    if (settings.showIvMarkers) {
      for (site in AnatomyCatalog.ivTargetSites) {
        val proj = rotateAndProject(site.position3D)
        projected3DSites.add(Projected3DSite(site, proj.screen, proj.rotZ))
        val isFront = proj.rotZ >= -0.04f
        if (!isFront && site.suitability != IvSuitability.AVOID) continue

        val markerColor =
          when (site.suitability) {
            IvSuitability.PRIMARY -> InfraredEmerald
            IvSuitability.SECONDARY -> BiometricCyan
            IvSuitability.CAUTION -> ClinicalAmber
            IvSuitability.AVOID -> ArterialCrimson
          }
        val alpha = if (isFront) 1f else 0.32f
        renderQueue.add(
          Renderable3DSegment(proj.rotZ + 0.08f) {
            drawCircle(
              color = markerColor.copy(alpha = (1f - pulse) * 0.78f * alpha),
              radius = (14f + pulse * 17f) * zoom,
              center = proj.screen,
              style = Stroke(width = 2.8f * zoom),
            )
            drawCircle(
              color = markerColor.copy(alpha = 0.25f * alpha),
              radius = 13f * zoom,
              center = proj.screen,
            )
            drawCircle(
              color = markerColor.copy(alpha = 0.96f * alpha),
              radius = 5.5f * zoom,
              center = proj.screen,
            )
          }
        )
      }
    }

    // Execute Painter's Algorithm back-to-front depth sort
    renderQueue.sortBy { it.zDepth }
    for (item in renderQueue) {
      item.drawAction(this)
    }

    // 7. Anatomical Nomenclature Labels on front-facing target veins
    if (settings.showAnatomicalLabels && settings.showSuperficialVeins) {
      val visibleLabels =
        projected3DVeins.filter {
          it.avgDepth > -0.02f && (it.vein.category == VesselCategory.SUPERFICIAL_TARGET || it.vein.id == selectedVeinId)
        }
      for ((idx, pv) in visibleLabels.withIndex()) {
        val anchorIdx = pv.vein.labelPointIndex.coerceIn(0, pv.points.lastIndex)
        val anchor = pv.points[anchorIdx]
        val sideX = if (idx % 2 == 0) 85f else -85f
        val lx = (anchor.x + sideX).coerceIn(115f, w - 115f)
        val ly = (anchor.y - 20f).coerceIn(55f, h - 55f)

        drawLine(
          color = Color.White.copy(alpha = 0.65f),
          start = anchor,
          end = Offset(lx, ly),
          strokeWidth = 2f,
        )

        val textW = maxOf(labelPaint.measureText(pv.vein.nameFa), subLabelPaint.measureText(pv.vein.nameLatin)) + 26f
        bgPaint.color = android.graphics.Color.argb(205, 8, 17, 26)
        drawContext.canvas.nativeCanvas.drawRoundRect(
          lx - textW / 2f,
          ly - 32f,
          lx + textW / 2f,
          ly + 20f,
          12f,
          12f,
          bgPaint,
        )
        labelPaint.color = baseVeinColor.toArgb()
        labelPaint.textAlign = Paint.Align.CENTER
        drawContext.canvas.nativeCanvas.drawText(pv.vein.nameFa, lx, ly - 6f, labelPaint)

        subLabelPaint.color = Color(0xFFB7D1E2).toArgb()
        subLabelPaint.textAlign = Paint.Align.CENTER
        drawContext.canvas.nativeCanvas.drawText(pv.vein.nameLatin, lx, ly + 14f, subLabelPaint)
      }
    }

    latestVeins = projected3DVeins
    onProjectedUpdated?.invoke(projected3DVeins, projected3DSites)
  }
}

private data class Finger3D(val points: List<Vec3>, val thickness: Float)

private fun buildArmRings3D(): List<List<Vec3>> {
  // Cross-sections from proximal forearm (-0.98) -> wrist (-0.12) -> palm/hand (+0.48)
  val slices =
    listOf(
      Triple(-0.98f, 0.31f, 0.23f),
      Triple(-0.76f, 0.29f, 0.22f),
      Triple(-0.54f, 0.26f, 0.19f),
      Triple(-0.32f, 0.23f, 0.16f),
      Triple(-0.12f, 0.20f, 0.14f), // Wrist
      Triple(0.08f, 0.23f, 0.13f),
      Triple(0.28f, 0.26f, 0.11f), // Metacarpals
      Triple(0.48f, 0.24f, 0.09f), // Knuckles
    )
  val radialSegments = 14
  return slices.map { (y, rx, rz) ->
    (0 until radialSegments).map { i ->
      val theta = (i.toFloat() / radialSegments) * 2f * PI.toFloat()
      Vec3(cos(theta) * rx, y, sin(theta) * rz)
    }
  }
}

private fun buildFingers3D(): List<Finger3D> {
  return listOf(
    // Thumb (radial side)
    Finger3D(
      listOf(Vec3(-0.21f, 0.12f, 0.03f), Vec3(-0.31f, 0.30f, 0.01f), Vec3(-0.36f, 0.48f, -0.02f)),
      thickness = 0.145f,
    ),
    // Index finger
    Finger3D(
      listOf(Vec3(-0.17f, 0.48f, 0f), Vec3(-0.18f, 0.68f, -0.01f), Vec3(-0.18f, 0.86f, -0.02f)),
      thickness = 0.12f,
    ),
    // Middle finger
    Finger3D(
      listOf(Vec3(-0.06f, 0.50f, 0f), Vec3(-0.06f, 0.72f, -0.01f), Vec3(-0.06f, 0.93f, -0.02f)),
      thickness = 0.125f,
    ),
    // Ring finger
    Finger3D(
      listOf(Vec3(0.06f, 0.49f, 0f), Vec3(0.07f, 0.69f, -0.01f), Vec3(0.07f, 0.87f, -0.02f)),
      thickness = 0.115f,
    ),
    // Pinky finger
    Finger3D(
      listOf(Vec3(0.17f, 0.46f, 0f), Vec3(0.19f, 0.63f, -0.01f), Vec3(0.20f, 0.77f, -0.02f)),
      thickness = 0.10f,
    ),
  )
}
