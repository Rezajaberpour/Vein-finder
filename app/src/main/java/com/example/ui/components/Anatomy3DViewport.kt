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
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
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
  val drawAction: DrawScope.() -> Unit,
)

private data class FingerRingSpec(
  val center: Vec3,
  val radiusX: Float,
  val radiusZ: Float,
  val hasNail: Boolean = false,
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
          animation = tween(1450, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "3d_iv_pulse",
    )

  val labelPaint = remember {
    Paint().apply {
      isAntiAlias = true
      textSize = 20f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
  }
  val subLabelPaint = remember {
    Paint().apply {
      isAntiAlias = true
      textSize = 14.5f
    }
  }
  val bgPaint = remember {
    Paint().apply {
      isAntiAlias = true
      style = Paint.Style.FILL
    }
  }

  // Sculpted high-resolution 3D forearm-wrist-palm mesh + 5 multi-phalanx tubular 3D finger meshes
  val armRings = remember { buildSculptedArmRings3D() }
  val fingerMeshes = remember { buildSculptedFingers3D() }
  val boneRadii = remember {
    listOf(
      listOf(Vec3(-0.085f, -1.02f, 0.0f), Vec3(-0.095f, -0.54f, 0.0f), Vec3(-0.08f, -0.12f, 0.0f)),
      listOf(Vec3(0.085f, -1.02f, 0.0f), Vec3(0.085f, -0.54f, 0.0f), Vec3(0.075f, -0.12f, 0.0f)),
    )
  }

  var latestVeins: List<Projected3DVein> = remember { emptyList() }

  val gestureModifier =
    if (interactiveGestures) {
      modifier
        .pointerInput(Unit) {
          detectTransformGestures { _, pan, gestureZoom, _ ->
            onTransformChange(pan.x * 0.45f, pan.y * 0.35f, gestureZoom)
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

    // Center & scale so the 3D arm + hand fills ~78% of viewport height without leaving bottom void
    val sectionYCenter = (settings.activeSection.yMin + settings.activeSection.yMax) * 0.5f
    val baseScale = minOf(w * 0.72f, h * 0.43f) * zoom
    val cy = h * 0.51f + sectionYCenter * baseScale * 0.48f

    val lightBoost = settings.lightIntensity * settings.lightingEnvironment.ambientMultiplier
    val clarity = settings.handShadowClarity.coerceIn(0f, 1f)

    // Subtle radial surgical backdrop + light-blue biometric glow behind hand
    drawRect(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              Color(0xFF0E2C42).copy(alpha = ((0.55f + clarity * 0.35f) * lightBoost).coerceIn(0.25f, 1f)),
              Color(0xFF06131E),
              Color(0xFF04080D),
            ),
          center = Offset(cx, cy),
          radius = maxOf(w, h) * 0.75f,
        )
    )

    val yawRad = Math.toRadians((yawDeg + eyeParallaxDeg).toDouble()).toFloat()
    val pitchRad = Math.toRadians(pitchDeg.toDouble()).toFloat()
    val cosY = cos(yawRad)
    val sinY = sin(yawRad)
    val cosP = cos(pitchRad)
    val sinP = sin(pitchRad)

    data class Proj3D(val screen: Offset, val rotZ: Float, val xRot: Float)

    fun rotateAndProject(v: Vec3): Proj3D {
      // Rotate around Y (360° pronation/supination), then X (pitch)
      val x1 = v.x * cosY + v.z * sinY
      val z1 = -v.x * sinY + v.z * cosY
      val y2 = v.y * cosP - z1 * sinP
      val z2 = v.y * sinP + z1 * cosP

      val cameraDist = 2.85f
      val persp = cameraDist / (cameraDist - z2).coerceAtLeast(0.65f)
      // Flip Y (-y2) so fingers (+Y) point UP naturally and forearm (-Y) goes DOWN!
      return Proj3D(
        screen = Offset(cx + x1 * baseScale * persp, cy - y2 * baseScale * persp),
        rotZ = z2,
        xRot = x1,
      )
    }

    val renderQueue = mutableListOf<Renderable3DSegment>()

    // 1. Deep Forearm Bones (Radius & Ulna)
    if (settings.showMuscleLayer || settings.showDeepVessels || settings.skinTransparency > 0.35f) {
      for (bone in boneRadii) {
        val projs = bone.map { rotateAndProject(it) }
        val avgZ = projs.map { it.rotZ }.average().toFloat() - 0.14f
        renderQueue.add(
          Renderable3DSegment(avgZ) {
            val pts = projs.map { it.screen }
            drawPath(
              path = buildSmoothPath(pts),
              color = Color(0xFFDCD8CC).copy(alpha = 0.24f * settings.skinTransparency.coerceAtLeast(0.25f)),
              style = Stroke(width = 14f * zoom, cap = StrokeCap.Round),
            )
          }
        )
      }
    }

    // 2. Sculpted 3D Arm, Wrist & Palm Skin Mesh (with realistic dermal tone + light-blue shadow clarity)
    val skinAlpha =
      if (settings.showSkinLayer) ((1f - settings.skinTransparency) * 0.78f + 0.16f).coerceIn(0.12f, 0.92f)
      else 0.10f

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

        val isRim = abs(avgZ) < 0.09f
        val shade = ((avgZ + 0.34f) * 1.48f * lightBoost).coerceIn(0.28f, 1.08f)
        // Subtle tissue micro-grain variation per quad
        val grain = if ((rIdx + s) % 2 == 0) 1.0f else 0.96f
        val blueShadowMix = (clarity * 0.34f).coerceIn(0f, 0.38f)

        val quadColor =
          Color(
            red = ((0.80f * (1f - blueShadowMix) + 0.22f * blueShadowMix) * shade * grain).coerceIn(0f, 1f),
            green = ((0.58f * (1f - blueShadowMix) + 0.68f * blueShadowMix) * shade * grain).coerceIn(0f, 1f),
            blue = ((0.49f * (1f - blueShadowMix) + 0.96f * blueShadowMix) * shade * grain).coerceIn(0f, 1f),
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
            if (clarity > 0.15f) {
              drawPath(
                path = quad,
                color = Color(0xFF7DD3FC).copy(alpha = clarity * 0.07f),
                style = Stroke(width = 0.8f),
              )
            }
            // Crisp linear rim outline around arm & hand
            if (settings.showHandContour && isRim) {
              drawLine(
                color = Color(0xFF7CE8FF).copy(alpha = (0.35f + clarity * 0.55f).coerceIn(0.3f, 0.95f)),
                start = p00.screen,
                end = p01.screen,
                strokeWidth = 2.6f,
                cap = StrokeCap.Round,
              )
            }
          }
        )
      }
    }

    // 2B. Sculpted 3D Tubular Multi-Phalanx Fingers (NO sticks!)
    for (fingerMesh in fingerMeshes) {
      for (rIdx in 0 until fingerMesh.size - 1) {
        val ringA = fingerMesh[rIdx]
        val ringB = fingerMesh[rIdx + 1]
        val segCount = ringA.size
        for (s in 0 until segCount) {
          val nextS = (s + 1) % segCount
          val p00 = rotateAndProject(ringA[s])
          val p10 = rotateAndProject(ringA[nextS])
          val p11 = rotateAndProject(ringB[nextS])
          val p01 = rotateAndProject(ringB[s])
          val avgZ = (p00.rotZ + p10.rotZ + p11.rotZ + p01.rotZ) * 0.25f

          val isRim = abs(avgZ) < 0.06f
          val shade = ((avgZ + 0.30f) * 1.45f * lightBoost).coerceIn(0.30f, 1.05f)
          val blueShadowMix = (clarity * 0.36f).coerceIn(0f, 0.40f)
          val quadColor =
            Color(
              red = ((0.79f * (1f - blueShadowMix) + 0.24f * blueShadowMix) * shade).coerceIn(0f, 1f),
              green = ((0.57f * (1f - blueShadowMix) + 0.70f * blueShadowMix) * shade).coerceIn(0f, 1f),
              blue = ((0.48f * (1f - blueShadowMix) + 0.96f * blueShadowMix) * shade).coerceIn(0f, 1f),
              alpha = skinAlpha,
            )

          renderQueue.add(
            Renderable3DSegment(avgZ - 0.01f) {
              val quad = Path().apply {
                moveTo(p00.screen.x, p00.screen.y)
                lineTo(p10.screen.x, p10.screen.y)
                lineTo(p11.screen.x, p11.screen.y)
                lineTo(p01.screen.x, p01.screen.y)
                close()
              }
              drawPath(path = quad, color = quadColor)

              // Joint crease ring & finger contour edge
              if (settings.showHandContour) {
                if (isRim) {
                  drawLine(
                    color = Color(0xFFBAE6FD).copy(alpha = (0.45f + clarity * 0.50f).coerceIn(0.35f, 0.95f)),
                    start = p00.screen,
                    end = p01.screen,
                    strokeWidth = 2.4f,
                    cap = StrokeCap.Round,
                  )
                }
                if (rIdx == 1 || rIdx == 2) {
                  drawLine(
                    color = Color(0xFF7DD3FC).copy(alpha = 0.16f + clarity * 0.16f),
                    start = p00.screen,
                    end = p10.screen,
                    strokeWidth = 1.2f,
                  )
                }
              }
            }
          )
        }
      }
    }

    // 3. 3D Muscle Layer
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
                style = Stroke(width = 12f * zoom, cap = StrokeCap.Round),
              )
              drawPath(
                path = fPath,
                color = Color(0xFFFFC1C8).copy(alpha = 0.34f * lightBoost.coerceIn(0.4f, 1.2f)),
                style = Stroke(width = 3.0f * zoom, cap = StrokeCap.Round),
              )
            }
          )
        }
      }
    }

    // 4. Vital Deep Arteries (Clearly highlighted & pulsating in 360°!)
    val projected3DVeins = mutableListOf<Projected3DVein>()
    if (settings.showDeepVessels) {
      for (artery in AnatomyCatalog.veins.filter { it.category == VesselCategory.DEEP_ARTERY }) {
        val organicPoints = subdivideOrganicSpline(artery.points3D, seed = artery.id.hashCode(), amplitude = 0.008f)
        val projs = organicPoints.map { rotateAndProject(it) }
        val pts = projs.map { it.screen }
        val avgZ = projs.map { it.rotZ }.average().toFloat()
        projected3DVeins.add(Projected3DVein(artery, pts, avgZ))

        val isSelected = artery.id == selectedVeinId
        renderQueue.add(
          Renderable3DSegment(avgZ + 0.04f) {
            val aPath = buildSmoothPath(pts)
            val pulseWave = 0.65f + 0.35f * sin(pulse * 2f * PI.toFloat())
            val strokeW = (5.8f * artery.baseWidthWeight * settings.veinWidthScale * zoom * (if (isSelected) 1.3f else 1f)).coerceIn(3f, 22f)

            // Arterial crimson aura
            drawPath(
              path = aPath,
              color = ArterialCrimson.copy(alpha = pulseWave * 0.42f),
              style = Stroke(width = strokeW * 2.3f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            // Arterial core
            drawPath(
              path = aPath,
              color = (if (isSelected) Color.White else Color(0xFFFF2E55)).copy(alpha = 0.94f),
              style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            // Animated pulse dash wave showing arterial blood flow direction
            drawPath(
              path = aPath,
              color = Color(0xFFFFB3C1).copy(alpha = 0.85f),
              style =
                Stroke(
                  width = (strokeW * 0.42f).coerceAtLeast(1.8f),
                  cap = StrokeCap.Round,
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 16f), -pulse * 30f),
                ),
            )
          }
        )
      }
    }

    // 5. Organic Tapered Superficial Veins with 3D Cylindrical Shading & Shadows
    val baseVeinColor = shiftHue(settings.veinColorPreset.primaryColor, settings.customHueShift)
    val highlightColor = shiftHue(settings.veinColorPreset.highlightColor, settings.customHueShift)
    val shadowTint = settings.veinColorPreset.shadowTint

    if (settings.showSuperficialVeins) {
      for (vein in AnatomyCatalog.veins.filter { it.category != VesselCategory.DEEP_ARTERY }) {
        val organicPoints = subdivideOrganicSpline(vein.points3D, seed = vein.id.hashCode(), amplitude = 0.011f)
        val projs = organicPoints.map { rotateAndProject(it) }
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
            else -> 0.56f
          }
        val depthFade = if (isFront) 1.0f else 0.28f
        val baseStrokePx =
          (6.6f * vein.baseWidthWeight * settings.veinWidthScale * zoom * (if (isSelected) 1.3f else 1f))
            .coerceIn(2.5f, 26f)

        renderQueue.add(
          Renderable3DSegment(avgZ + 0.06f) {
            val shadowOff = (3.0f + settings.prominenceIntensity * 6.5f) * zoom
            val shadowAlpha =
              (settings.prominenceIntensity * settings.lightingEnvironment.shadowOpacity * depthFade)
                .coerceIn(0f, 0.85f)
            val path = buildSmoothPath(pts)

            // A. Subdermal drop shadow
            if (shadowAlpha > 0.04f) {
              val sPath = buildSmoothPath(pts.map { Offset(it.x + shadowOff, it.y + shadowOff) })
              drawPath(
                path = sPath,
                color = shadowTint.copy(alpha = shadowAlpha),
                style = Stroke(width = baseStrokePx * 1.35f, cap = StrokeCap.Round, join = StrokeJoin.Round),
              )
            }

            // B. Perivascular translucent glow
            drawPath(
              path = path,
              color = baseVeinColor.copy(alpha = (0.30f * lightBoost * depthFade * emphasis).coerceIn(0.03f, 0.65f)),
              style = Stroke(width = baseStrokePx * 2.0f, cap = StrokeCap.Round),
            )

            // C. Tapered organic vessel body drawn segment-by-segment for smooth natural lumen taper
            val totalSegs = (pts.size - 1).coerceAtLeast(1)
            for (i in 0 until totalSegs) {
              val taperFactor = 1.08f - (i.toFloat() / totalSegs) * 0.24f
              val segW = (baseStrokePx * taperFactor).coerceAtLeast(2f)
              drawLine(
                color = (if (isSelected) Color.White else baseVeinColor).copy(alpha = (0.94f * depthFade * emphasis).coerceIn(0.1f, 1f)),
                start = pts[i],
                end = pts[i + 1],
                strokeWidth = segW,
                cap = StrokeCap.Round,
              )
            }

            // D. Specular cylindrical lumen ridge
            val ridgeAlpha = (settings.prominenceIntensity * 0.78f * lightBoost * depthFade).coerceIn(0f, 0.95f)
            if (ridgeAlpha > 0.05f) {
              val rPath = buildSmoothPath(pts.map { Offset(it.x - baseStrokePx * 0.14f, it.y - baseStrokePx * 0.14f) })
              drawPath(
                path = rPath,
                color = highlightColor.copy(alpha = ridgeAlpha),
                style = Stroke(width = (baseStrokePx * 0.30f).coerceAtLeast(1.3f), cap = StrokeCap.Round),
              )
            }
          }
        )
      }
    }

    // 6. IV / Serum Target Markers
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
        val alpha = if (isFront) 1f else 0.35f
        renderQueue.add(
          Renderable3DSegment(proj.rotZ + 0.09f) {
            drawCircle(
              color = markerColor.copy(alpha = (1f - pulse) * 0.78f * alpha),
              radius = (12f + pulse * 15f) * zoom,
              center = proj.screen,
              style = Stroke(width = 2.4f * zoom),
            )
            drawCircle(
              color = markerColor.copy(alpha = 0.25f * alpha),
              radius = 11f * zoom,
              center = proj.screen,
            )
            drawCircle(
              color = markerColor.copy(alpha = 0.96f * alpha),
              radius = 5f * zoom,
              center = proj.screen,
            )
          }
        )
      }
    }

    // Painter's Algorithm back-to-front depth sort
    renderQueue.sortBy { it.zDepth }
    for (item in renderQueue) {
      item.drawAction(this)
    }

    // 7. Compact Anatomical Nomenclature Labels (including vital arteries!)
    if (settings.showAnatomicalLabels && (settings.showSuperficialVeins || settings.showDeepVessels)) {
      val visibleLabels =
        projected3DVeins.filter { pv ->
          val isTargetOrSelected =
            pv.vein.category == VesselCategory.SUPERFICIAL_TARGET ||
              pv.vein.category == VesselCategory.DEEP_ARTERY ||
              pv.vein.id == selectedVeinId
          val visibleDepth =
            if (pv.vein.category == VesselCategory.DEEP_ARTERY) pv.avgDepth > -0.14f
            else pv.avgDepth > -0.02f
          visibleDepth && isTargetOrSelected
        }
      for ((idx, pv) in visibleLabels.withIndex()) {
        val scaledIdx =
          ((pv.vein.labelPointIndex.toFloat() / pv.vein.points3D.lastIndex.coerceAtLeast(1)) *
            pv.points.lastIndex)
            .toInt()
            .coerceIn(0, pv.points.lastIndex)
        val anchor = pv.points[scaledIdx]
        val sideX = if (idx % 2 == 0) 76f else -76f
        val lx = (anchor.x + sideX).coerceIn(90f, w - 90f)
        val ly = (anchor.y - 16f).coerceIn(48f, h - 48f)

        val isArtery = pv.vein.category == VesselCategory.DEEP_ARTERY
        drawLine(
          color = (if (isArtery) ArterialCrimson else Color.White).copy(alpha = 0.65f),
          start = anchor,
          end = Offset(lx, ly),
          strokeWidth = 1.6f,
        )

        val textW = maxOf(labelPaint.measureText(pv.vein.nameFa), subLabelPaint.measureText(pv.vein.nameLatin)) + 20f
        bgPaint.color =
          if (isArtery) android.graphics.Color.argb(215, 42, 10, 16)
          else android.graphics.Color.argb(205, 8, 17, 26)
        drawContext.canvas.nativeCanvas.drawRoundRect(
          lx - textW / 2f,
          ly - 25f,
          lx + textW / 2f,
          ly + 16f,
          10f,
          10f,
          bgPaint,
        )
        labelPaint.color = (if (isArtery) Color(0xFFFF6B81) else baseVeinColor).toArgb()
        labelPaint.textAlign = Paint.Align.CENTER
        drawContext.canvas.nativeCanvas.drawText(pv.vein.nameFa, lx, ly - 4f, labelPaint)

        subLabelPaint.color = Color(0xFFB7D1E2).toArgb()
        subLabelPaint.textAlign = Paint.Align.CENTER
        drawContext.canvas.nativeCanvas.drawText(pv.vein.nameLatin, lx, ly + 11f, subLabelPaint)
      }
    }

    latestVeins = projected3DVeins
    onProjectedUpdated?.invoke(projected3DVeins, projected3DSites)
  }
}

private fun subdivideOrganicSpline(
  points: List<Vec3>,
  seed: Int,
  amplitude: Float,
): List<Vec3> {
  if (points.size < 2) return points
  val out = ArrayList<Vec3>(points.size * 3)
  for (i in 0 until points.size - 1) {
    val p0 = points[(i - 1).coerceAtLeast(0)]
    val p1 = points[i]
    val p2 = points[i + 1]
    val p3 = points[(i + 2).coerceAtMost(points.lastIndex)]
    val steps = 3
    for (s in 0 until steps) {
      val t = s.toFloat() / steps
      val t2 = t * t
      val t3 = t2 * t
      val x =
        0.5f *
          ((2f * p1.x) +
            (-p0.x + p2.x) * t +
            (2f * p0.x - 5f * p1.x + 4f * p2.x - p3.x) * t2 +
            (-p0.x + 3f * p1.x - 3f * p2.x + p3.x) * t3)
      val y =
        0.5f *
          ((2f * p1.y) +
            (-p0.y + p2.y) * t +
            (2f * p0.y - 5f * p1.y + 4f * p2.y - p3.y) * t2 +
            (-p0.y + 3f * p1.y - 3f * p2.y + p3.y) * t3)
      val z =
        0.5f *
          ((2f * p1.z) +
            (-p0.z + p2.z) * t +
            (2f * p0.z - 5f * p1.z + 4f * p2.z - p3.z) * t2 +
            (-p0.z + 3f * p1.z - 3f * p2.z + p3.z) * t3)
      val wave = sin((i * steps + s) * 1.15f + (seed % 17)) * amplitude
      out.add(Vec3(x + wave, y, z))
    }
  }
  out.add(points.last())
  return out
}

private fun buildSculptedArmRings3D(): List<List<Vec3>> {
  // Anatomical forearm -> wrist -> palm slices with asymmetric thenar/hypothenar pads
  data class Slice(val y: Float, val rx: Float, val rz: Float, val xOff: Float = 0f, val palmBulge: Float = 0f)
  val slices =
    listOf(
      Slice(-1.04f, 0.30f, 0.23f),
      Slice(-0.88f, 0.295f, 0.225f), // Cubital fossa
      Slice(-0.70f, 0.28f, 0.21f),
      Slice(-0.52f, 0.255f, 0.185f),
      Slice(-0.34f, 0.225f, 0.16f),
      Slice(-0.14f, 0.195f, 0.135f), // Wrist styloids
      Slice(0.04f, 0.225f, 0.125f, xOff = -0.01f, palmBulge = 0.03f), // Base of palm / thenar
      Slice(0.20f, 0.255f, 0.115f, xOff = -0.02f, palmBulge = 0.045f), // Mid palm + thenar pad
      Slice(0.36f, 0.255f, 0.10f, xOff = 0.0f, palmBulge = 0.025f), // Metacarpals
      Slice(0.49f, 0.235f, 0.088f, xOff = 0.005f, palmBulge = 0.01f), // Knuckle arch
    )
  val radialSegments = 20
  return slices.map { s ->
    (0 until radialSegments).map { i ->
      val theta = (i.toFloat() / radialSegments) * 2f * PI.toFloat()
      val cosT = cos(theta)
      val sinT = sin(theta)
      // Add organic thenar muscle bulge on volar radial (+z, -x) palm side
      val thenarFactor = if (sinT > 0f && cosT < 0f) exp(-((cosT + 0.65f) * (cosT + 0.65f)) * 4f) * s.palmBulge else 0f
      // Slight dorsal tendon flattening (-z)
      val zFlat = if (sinT < 0f) 0.90f else 1.0f
      Vec3(
        x = s.xOff + cosT * s.rx,
        y = s.y,
        z = sinT * s.rz * zFlat + thenarFactor,
      )
    }
  }
}

private fun buildSculptedFingers3D(): List<List<List<Vec3>>> {
  val fingerSpecs =
    listOf(
      // Thumb (radial abducted natural pose)
      listOf(
        FingerRingSpec(Vec3(-0.21f, 0.08f, 0.025f), 0.068f, 0.060f),
        FingerRingSpec(Vec3(-0.28f, 0.22f, 0.020f), 0.056f, 0.050f),
        FingerRingSpec(Vec3(-0.35f, 0.36f, 0.008f), 0.048f, 0.042f),
        FingerRingSpec(Vec3(-0.40f, 0.48f, -0.006f), 0.042f, 0.034f),
        FingerRingSpec(Vec3(-0.42f, 0.54f, -0.012f), 0.020f, 0.016f),
      ),
      // Index finger
      listOf(
        FingerRingSpec(Vec3(-0.18f, 0.47f, 0.0f), 0.048f, 0.045f),
        FingerRingSpec(Vec3(-0.185f, 0.62f, 0.004f), 0.043f, 0.040f),
        FingerRingSpec(Vec3(-0.185f, 0.77f, 0.002f), 0.038f, 0.035f),
        FingerRingSpec(Vec3(-0.185f, 0.89f, -0.004f), 0.032f, 0.028f),
        FingerRingSpec(Vec3(-0.185f, 0.94f, -0.008f), 0.014f, 0.012f),
      ),
      // Middle finger
      listOf(
        FingerRingSpec(Vec3(-0.06f, 0.50f, 0.0f), 0.050f, 0.047f),
        FingerRingSpec(Vec3(-0.06f, 0.67f, 0.005f), 0.045f, 0.042f),
        FingerRingSpec(Vec3(-0.06f, 0.83f, 0.002f), 0.039f, 0.036f),
        FingerRingSpec(Vec3(-0.06f, 0.96f, -0.004f), 0.033f, 0.029f),
        FingerRingSpec(Vec3(-0.06f, 1.01f, -0.008f), 0.015f, 0.013f),
      ),
      // Ring finger
      listOf(
        FingerRingSpec(Vec3(0.065f, 0.48f, 0.0f), 0.046f, 0.043f),
        FingerRingSpec(Vec3(0.07f, 0.64f, 0.004f), 0.041f, 0.038f),
        FingerRingSpec(Vec3(0.075f, 0.78f, 0.001f), 0.036f, 0.033f),
        FingerRingSpec(Vec3(0.078f, 0.90f, -0.004f), 0.030f, 0.026f),
        FingerRingSpec(Vec3(0.080f, 0.94f, -0.008f), 0.013f, 0.012f),
      ),
      // Pinky finger
      listOf(
        FingerRingSpec(Vec3(0.185f, 0.44f, 0.0f), 0.040f, 0.038f),
        FingerRingSpec(Vec3(0.195f, 0.56f, 0.004f), 0.036f, 0.034f),
        FingerRingSpec(Vec3(0.205f, 0.67f, 0.001f), 0.031f, 0.029f),
        FingerRingSpec(Vec3(0.212f, 0.77f, -0.004f), 0.026f, 0.024f),
        FingerRingSpec(Vec3(0.215f, 0.81f, -0.008f), 0.012f, 0.011f),
      ),
    )

  val radialSegs = 8
  return fingerSpecs.map { rings ->
    rings.map { spec ->
      (0 until radialSegs).map { s ->
        val angle = (s.toFloat() / radialSegs) * 2f * PI.toFloat()
        Vec3(
          x = spec.center.x + cos(angle) * spec.radiusX,
          y = spec.center.y,
          z = spec.center.z + sin(angle) * spec.radiusZ,
        )
      }
    }
  }
}
