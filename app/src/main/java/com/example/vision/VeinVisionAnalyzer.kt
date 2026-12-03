package com.example.vision

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class HandArmTrackingState(
  val isDetected: Boolean = false,
  val detectionSource: String = "در انتظار دست یا ساعد...",
  val confidence: Float = 0f,
  val elbowNormX: Float = 0.50f,
  val elbowNormY: Float = 0.90f,
  val wristNormX: Float = 0.50f,
  val wristNormY: Float = 0.52f,
  val handNormX: Float = 0.50f,
  val handNormY: Float = 0.27f,
  val forearmWidthNorm: Float = 0.24f,
  val axisAngleRad: Float = 0f,
  val bendFactor: Float = 0f,
  val isDorsalView: Boolean = true,
  val skinMaskFraction: Float = 0f,
  val contourNorm: List<Pair<Float, Float>> = emptyList(),
  val frameBitmap: Bitmap? = null,
  val vesselOverlayBitmap: Bitmap? = null,
)

class VeinVisionAnalyzer(
  private val onTrackingUpdated: (HandArmTrackingState) -> Unit,
) : ImageAnalysis.Analyzer {

  private val poseDetector =
    PoseDetection.getClient(
      PoseDetectorOptions.Builder()
        .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
        .build()
    )

  private val isMlKitBusy = AtomicBoolean(false)

  @Volatile private var latestPose: Pose? = null
  @Volatile private var latestPoseTimestamp = 0L
  @Volatile private var latestPoseWidth = 1
  @Volatile private var latestPoseHeight = 1

  private var smoothState = HandArmTrackingState()
  private var validStreak = 0
  private var missStreak = 0

  private var rgbBuffer = IntArray(0)
  private var vesselBuffer = IntArray(0)
  private var greenGrid = IntArray(0)
  private var skinGrid = BooleanArray(0)
  private var cleanSkinGrid = BooleanArray(0)

  @OptIn(ExperimentalGetImage::class)
  override fun analyze(imageProxy: ImageProxy) {
    val mediaImage = imageProxy.image
    if (mediaImage == null) {
      imageProxy.close()
      return
    }

    val rotationDeg = imageProxy.imageInfo.rotationDegrees
    val srcWidth = imageProxy.width
    val srcHeight = imageProxy.height

    processCvFrame(imageProxy, rotationDeg)

    if (isMlKitBusy.compareAndSet(false, true)) {
      val inputImage = InputImage.fromMediaImage(mediaImage, rotationDeg)
      val rotatedW = if (rotationDeg == 90 || rotationDeg == 270) srcHeight else srcWidth
      val rotatedH = if (rotationDeg == 90 || rotationDeg == 270) srcWidth else srcHeight
      poseDetector
        .process(inputImage)
        .addOnSuccessListener { pose ->
          latestPose = pose
          latestPoseTimestamp = System.currentTimeMillis()
          latestPoseWidth = rotatedW
          latestPoseHeight = rotatedH
        }
        .addOnCompleteListener {
          isMlKitBusy.set(false)
          imageProxy.close()
        }
    } else {
      imageProxy.close()
    }
  }

  private fun processCvFrame(imageProxy: ImageProxy, rotationDeg: Int) {
    val planes = imageProxy.planes
    if (planes.size < 3) return

    val yPlane = planes[0]
    val uPlane = planes[1]
    val vPlane = planes[2]

    val yBuf = yPlane.buffer
    val uBuf = uPlane.buffer
    val vBuf = vPlane.buffer

    val yRowStride = yPlane.rowStride
    val uRowStride = uPlane.rowStride
    val vRowStride = vPlane.rowStride
    val uPixelStride = uPlane.pixelStride
    val vPixelStride = vPlane.pixelStride

    val srcW = imageProxy.width
    val srcH = imageProxy.height

    val targetLong = 192
    val targetShort = 144
    val outW = if (rotationDeg == 90 || rotationDeg == 270) targetShort else targetLong
    val outH = if (rotationDeg == 90 || rotationDeg == 270) targetLong else targetShort
    val totalPixels = outW * outH

    if (rgbBuffer.size != totalPixels) {
      rgbBuffer = IntArray(totalPixels)
      vesselBuffer = IntArray(totalPixels)
      greenGrid = IntArray(totalPixels)
      skinGrid = BooleanArray(totalPixels)
      cleanSkinGrid = BooleanArray(totalPixels)
    }

    for (oy in 0 until outH) {
      for (ox in 0 until outW) {
        val uNorm = ox.toFloat() / (outW - 1).coerceAtLeast(1)
        val vNorm = oy.toFloat() / (outH - 1).coerceAtLeast(1)

        val (sxNorm, syNorm) =
          when (rotationDeg) {
            90 -> Pair(vNorm, 1f - uNorm)
            180 -> Pair(1f - uNorm, 1f - vNorm)
            270 -> Pair(1f - vNorm, uNorm)
            else -> Pair(uNorm, vNorm)
          }

        val sx = (sxNorm * (srcW - 1)).toInt().coerceIn(0, srcW - 1)
        val sy = (syNorm * (srcH - 1)).toInt().coerceIn(0, srcH - 1)

        val yVal = yBuf.get(sy * yRowStride + sx).toInt() and 0xFF
        val uvx = sx shr 1
        val uvy = sy shr 1
        val cbVal = uBuf.get(uvy * uRowStride + uvx * uPixelStride).toInt() and 0xFF
        val crVal = vBuf.get(uvy * vRowStride + uvx * vPixelStride).toInt() and 0xFF

        val dCb = cbVal - 128
        val dCr = crVal - 128

        val r = (yVal + (1.402f * dCr)).toInt().coerceIn(0, 255)
        val g = (yVal - (0.344136f * dCb) - (0.714136f * dCr)).toInt().coerceIn(0, 255)
        val b = (yVal + (1.772f * dCb)).toInt().coerceIn(0, 255)

        val idx = oy * outW + ox
        rgbBuffer[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        // Hemoglobin absorption signal: deoxyhemoglobin absorbs green & blue more than red
        greenGrid[idx] = (r - g).coerceIn(-60, 120) + (255 - g) / 4

        val maxRgb = max(r, max(g, b))
        val minRgb = min(r, min(g, b))
        // Strict human skin tone classifier (rejects gray/black/white mice, metallic & neutral surfaces)
        val ycrcbSkin = yVal in 46..242 && crVal in 135..173 && cbVal in 78..126
        val rgbSkin = r > 72 && g > 38 && b > 20 && r > g && r > b && (r - g) >= 12 && (maxRgb - minRgb) >= 18
        skinGrid[idx] = ycrcbSkin && rgbSkin
      }
    }

    // Morphological 3x3 majority smoothing to strip background speckles
    var cleanCount = 0
    var sumX = 0f
    var sumY = 0f
    var minX = outW
    var maxX = 0
    var minY = outH
    var maxY = 0

    for (oy in 1 until outH - 1) {
      for (ox in 1 until outW - 1) {
        val idx = oy * outW + ox
        var neighbors = 0
        if (skinGrid[idx]) neighbors++
        if (skinGrid[idx - 1]) neighbors++
        if (skinGrid[idx + 1]) neighbors++
        if (skinGrid[idx - outW]) neighbors++
        if (skinGrid[idx + outW]) neighbors++
        if (skinGrid[idx - outW - 1]) neighbors++
        if (skinGrid[idx - outW + 1]) neighbors++
        if (skinGrid[idx + outW - 1]) neighbors++
        if (skinGrid[idx + outW + 1]) neighbors++

        val isCleanSkin = neighbors >= 5
        cleanSkinGrid[idx] = isCleanSkin
        if (isCleanSkin) {
          cleanCount++
          sumX += ox.toFloat()
          sumY += oy.toFloat()
          if (ox < minX) minX = ox
          if (ox > maxX) maxX = ox
          if (oy < minY) minY = oy
          if (oy > maxY) maxY = oy
        }
      }
    }

    // Compute subcutaneous ridge/vesselness contrast exclusively inside verified skin mask
    for (oy in 1 until outH - 1) {
      for (ox in 1 until outW - 1) {
        val idx = oy * outW + ox
        if (!cleanSkinGrid[idx]) {
          vesselBuffer[idx] = 0
          continue
        }
        val neighborAvg =
          (greenGrid[idx - 1] +
            greenGrid[idx + 1] +
            greenGrid[idx - outW] +
            greenGrid[idx + outW] +
            greenGrid[idx - outW - 1] +
            greenGrid[idx + outW + 1] +
            greenGrid[idx - outW + 1] +
            greenGrid[idx + outW - 1]) / 8
        val ridge = (greenGrid[idx] - neighborAvg).coerceAtLeast(0)
        val alpha = (ridge * 14).coerceIn(0, 225)
        vesselBuffer[idx] = if (alpha > 20) AndroidColor.argb(alpha, 32, 224, 255) else 0
      }
    }

    val frameBmp = Bitmap.createBitmap(rgbBuffer, outW, outH, Bitmap.Config.ARGB_8888)
    val vesselBmp = Bitmap.createBitmap(vesselBuffer, outW, outH, Bitmap.Config.ARGB_8888)
    val skinFraction = cleanCount.toFloat() / totalPixels.toFloat()

    // Extract live 48-point outer contour if skin mass is significant
    val liveContour =
      if (cleanCount >= 180) {
        extractOuterContour(cleanSkinGrid, outW, outH, sumX / cleanCount, sumY / cleanCount)
      } else {
        emptyList()
      }

    // Check ML Kit Pose landmarks (within 900ms)
    val pose = latestPose
    val poseFresh = pose != null && (System.currentTimeMillis() - latestPoseTimestamp) < 900L
    val mlArm =
      if (poseFresh && pose != null && skinFraction > 0.06f) {
        extractMlKitArm(pose, latestPoseWidth, latestPoseHeight)
      } else {
        null
      }

    // Strict Skin-PCA + Geometric Hand/Arm Verification (rejects mice, cups, small desk clutter)
    val cvArm =
      if (mlArm == null && skinFraction in 0.13f..0.84f && cleanCount >= 240) {
        verifyAndBuildCvArm(
          cleanSkinGrid = cleanSkinGrid,
          outW = outW,
          outH = outH,
          cleanCount = cleanCount,
          sumX = sumX,
          sumY = sumY,
          spanX = (maxX - minX).toFloat() / outW,
          spanY = (maxY - minY).toFloat() / outH,
          skinFraction = skinFraction,
          contour = liveContour,
        )
      } else {
        null
      }

    val candidate = mlArm ?: cvArm
    if (candidate != null) {
      validStreak = (validStreak + 1).coerceAtMost(10)
      missStreak = 0
    } else {
      missStreak = (missStreak + 1).coerceAtMost(10)
      if (missStreak >= 3) {
        validStreak = 0
      }
    }

    val confirmed = candidate != null && validStreak >= 3
    val rawTarget =
      if (confirmed && candidate != null) {
        candidate.copy(
          isDetected = true,
          skinMaskFraction = skinFraction,
          contourNorm = liveContour,
          frameBitmap = frameBmp,
          vesselOverlayBitmap = vesselBmp,
        )
      } else if (validStreak in 1..2 && smoothState.isDetected) {
        smoothState.copy(
          skinMaskFraction = skinFraction,
          frameBitmap = frameBmp,
          vesselOverlayBitmap = vesselBmp,
        )
      } else {
        smoothState.copy(
          isDetected = false,
          detectionSource = "در انتظار شناسایی واقعی دست یا ساعد...",
          confidence = 0f,
          skinMaskFraction = skinFraction,
          contourNorm = emptyList(),
          frameBitmap = frameBmp,
          vesselOverlayBitmap = vesselBmp,
        )
      }

    val alpha = if (rawTarget.isDetected) 0.28f else 0.14f
    smoothState =
      if (!smoothState.isDetected && rawTarget.isDetected) {
        rawTarget
      } else {
        HandArmTrackingState(
          isDetected = rawTarget.isDetected,
          detectionSource = rawTarget.detectionSource,
          confidence = lerp(smoothState.confidence, rawTarget.confidence, alpha),
          elbowNormX = lerp(smoothState.elbowNormX, rawTarget.elbowNormX, alpha),
          elbowNormY = lerp(smoothState.elbowNormY, rawTarget.elbowNormY, alpha),
          wristNormX = lerp(smoothState.wristNormX, rawTarget.wristNormX, alpha),
          wristNormY = lerp(smoothState.wristNormY, rawTarget.wristNormY, alpha),
          handNormX = lerp(smoothState.handNormX, rawTarget.handNormX, alpha),
          handNormY = lerp(smoothState.handNormY, rawTarget.handNormY, alpha),
          forearmWidthNorm = lerp(smoothState.forearmWidthNorm, rawTarget.forearmWidthNorm, alpha),
          axisAngleRad = lerpAngle(smoothState.axisAngleRad, rawTarget.axisAngleRad, alpha),
          bendFactor = lerp(smoothState.bendFactor, rawTarget.bendFactor, alpha),
          isDorsalView = rawTarget.isDorsalView,
          skinMaskFraction = rawTarget.skinMaskFraction,
          contourNorm = if (rawTarget.isDetected) rawTarget.contourNorm else emptyList(),
          frameBitmap = rawTarget.frameBitmap,
          vesselOverlayBitmap = rawTarget.vesselOverlayBitmap,
        )
      }

    onTrackingUpdated(smoothState)
  }

  private fun verifyAndBuildCvArm(
    cleanSkinGrid: BooleanArray,
    outW: Int,
    outH: Int,
    cleanCount: Int,
    sumX: Float,
    sumY: Float,
    spanX: Float,
    spanY: Float,
    skinFraction: Float,
    contour: List<Pair<Float, Float>>,
  ): HandArmTrackingState? {
    // Reject small compact objects (e.g. computer mouse, phone, cup)
    if (max(spanX, spanY) < 0.34f) return null

    val cx = sumX / cleanCount
    val cy = sumY / cleanCount
    var cxx = 0f
    var cyy = 0f
    var cxy = 0f
    for (oy in 1 until outH - 1) {
      for (ox in 1 until outW - 1) {
        if (cleanSkinGrid[oy * outW + ox]) {
          val dx = ox - cx
          val dy = oy - cy
          cxx += dx * dx
          cyy += dy * dy
          cxy += dx * dy
        }
      }
    }
    cxx /= cleanCount
    cyy /= cleanCount
    cxy /= cleanCount

    val theta = 0.5f * atan2(2f * cxy, cxx - cyy)
    val trace = cxx + cyy
    val disc = sqrt(((cxx - cyy) * (cxx - cyy) + 4f * cxy * cxy).coerceAtLeast(0f))
    val lambda1 = ((trace + disc) * 0.5f).coerceAtLeast(1f)
    val lambda2 = ((trace - disc) * 0.5f).coerceAtLeast(1f)

    val aspect = sqrt(lambda1 / lambda2)
    val majorLen = sqrt(lambda1) * 1.95f
    val minorWidth = sqrt(lambda2) * 2.15f

    // Human forearm+hand is elongated (aspect >= 1.32) OR close-up open palm with finger lobes
    val contourComplexity = computeContourComplexity(contour, cx / outW, cy / outH)
    if (aspect < 1.30f && contourComplexity < 0.14f) return null
    if (majorLen < outH * 0.25f) return null

    // Check bounding compactness: fill ratio inside bounding box should be anatomical (not solid wall or sparse noise)
    val bboxArea = (spanX * spanY).coerceAtLeast(0.05f)
    val fillRatio = skinFraction / bboxArea
    if (fillRatio < 0.24f || fillRatio > 0.94f) return null

    var dirX = cos(theta)
    var dirY = sin(theta)
    if (dirY > 0f) {
      dirX = -dirX
      dirY = -dirY
    }

    val clampedMajor = majorLen.coerceIn(outH * 0.24f, outH * 0.46f)
    val normCx = (cx / outW).coerceIn(0.15f, 0.85f)
    val normCy = (cy / outH).coerceIn(0.15f, 0.85f)

    val elbowX = (normCx - dirX * (clampedMajor / outW) * 0.88f).coerceIn(0.05f, 0.95f)
    val elbowY = (normCy - dirY * (clampedMajor / outH) * 0.88f).coerceIn(0.10f, 0.97f)
    val wristX = (normCx + dirX * (clampedMajor / outW) * 0.10f).coerceIn(0.05f, 0.95f)
    val wristY = (normCy + dirY * (clampedMajor / outH) * 0.10f).coerceIn(0.10f, 0.94f)
    val handX = (normCx + dirX * (clampedMajor / outW) * 0.72f).coerceIn(0.05f, 0.95f)
    val handY = (normCy + dirY * (clampedMajor / outH) * 0.72f).coerceIn(0.06f, 0.88f)

    val axisAngle = atan2(dirX, -dirY)
    val conf = (0.52f + skinFraction * 1.15f + contourComplexity * 0.45f).coerceIn(0.58f, 0.95f)

    return HandArmTrackingState(
      isDetected = true,
      detectionSource = "OpenCV Skin-PCA + Contour",
      confidence = conf,
      elbowNormX = elbowX,
      elbowNormY = elbowY,
      wristNormX = wristX,
      wristNormY = wristY,
      handNormX = handX,
      handNormY = handY,
      forearmWidthNorm = (minorWidth / outW).coerceIn(0.17f, 0.42f),
      axisAngleRad = axisAngle,
      bendFactor = 0f,
      isDorsalView = true,
    )
  }

  private fun extractOuterContour(
    grid: BooleanArray,
    w: Int,
    h: Int,
    cx: Float,
    cy: Float,
  ): List<Pair<Float, Float>> {
    val sectors = 48
    val maxSteps = max(w, h)
    val radii = FloatArray(sectors)
    val pts = ArrayList<Pair<Float, Float>>(sectors)

    for (s in 0 until sectors) {
      val angle = (s.toFloat() / sectors) * 2f * PI.toFloat()
      val dx = cos(angle)
      val dy = sin(angle)
      var lastHit = 0f
      var gap = 0
      for (step in 2 until maxSteps) {
        val px = (cx + dx * step).toInt()
        val py = (cy + dy * step).toInt()
        if (px <= 0 || px >= w - 1 || py <= 0 || py >= h - 1) {
          break
        }
        if (grid[py * w + px]) {
          lastHit = step.toFloat()
          gap = 0
        } else {
          gap++
          if (gap > 3 && lastHit > 0f) break
        }
      }
      radii[s] = lastHit
    }

    // Light 3-tap smoothing on radii while preserving finger tips
    for (s in 0 until sectors) {
      val prev = radii[(s - 1 + sectors) % sectors]
      val cur = radii[s]
      val next = radii[(s + 1) % sectors]
      val smoothR = cur * 0.6f + (prev + next) * 0.2f
      val angle = (s.toFloat() / sectors) * 2f * PI.toFloat()
      val nx = ((cx + cos(angle) * smoothR) / w).coerceIn(0.01f, 0.99f)
      val ny = ((cy + sin(angle) * smoothR) / h).coerceIn(0.01f, 0.99f)
      pts.add(nx to ny)
    }
    return pts
  }

  private fun computeContourComplexity(
    contour: List<Pair<Float, Float>>,
    cxNorm: Float,
    cyNorm: Float,
  ): Float {
    if (contour.size < 12) return 0f
    val dists = contour.map { (x, y) -> hypot(x - cxNorm, y - cyNorm) }
    val mean = dists.average().toFloat().coerceAtLeast(1e-4f)
    var variance = 0f
    for (d in dists) {
      val diff = d - mean
      variance += diff * diff
    }
    val stdDev = sqrt(variance / dists.size)
    return (stdDev / mean).coerceIn(0f, 1f)
  }

  private fun extractMlKitArm(pose: Pose, imgW: Int, imgH: Int): HandArmTrackingState? {
    val w = imgW.coerceAtLeast(1).toFloat()
    val h = imgH.coerceAtLeast(1).toFloat()

    val rElbow = pose.getPoseLandmark(PoseLandmark.RIGHT_ELBOW)
    val rWrist = pose.getPoseLandmark(PoseLandmark.RIGHT_WRIST)
    val rIndex = pose.getPoseLandmark(PoseLandmark.RIGHT_INDEX)
    val rPinky = pose.getPoseLandmark(PoseLandmark.RIGHT_PINKY)
    val rThumb = pose.getPoseLandmark(PoseLandmark.RIGHT_THUMB)

    val lElbow = pose.getPoseLandmark(PoseLandmark.LEFT_ELBOW)
    val lWrist = pose.getPoseLandmark(PoseLandmark.LEFT_WRIST)
    val lIndex = pose.getPoseLandmark(PoseLandmark.LEFT_INDEX)
    val lPinky = pose.getPoseLandmark(PoseLandmark.LEFT_PINKY)
    val lThumb = pose.getPoseLandmark(PoseLandmark.LEFT_THUMB)

    val rightScore =
      ((rWrist?.inFrameLikelihood ?: 0f) + (rElbow?.inFrameLikelihood ?: 0f)) * 0.5f
    val leftScore =
      ((lWrist?.inFrameLikelihood ?: 0f) + (lElbow?.inFrameLikelihood ?: 0f)) * 0.5f

    val useRight = rightScore >= leftScore
    val elbow = if (useRight) rElbow else lElbow
    val wrist = if (useRight) rWrist else lWrist
    val index = if (useRight) rIndex else lIndex
    val pinky = if (useRight) rPinky else lPinky
    val thumb = if (useRight) rThumb else lThumb

    val bestLikelihood = max(rightScore, leftScore)
    if (wrist == null || bestLikelihood < 0.58f) return null

    val wx = (wrist.position.x / w).coerceIn(0.05f, 0.95f)
    val wy = (wrist.position.y / h).coerceIn(0.08f, 0.95f)

    val ex =
      if (elbow != null && elbow.inFrameLikelihood > 0.42f) {
        (elbow.position.x / w).coerceIn(0.02f, 0.98f)
      } else {
        wx
      }
    val ey =
      if (elbow != null && elbow.inFrameLikelihood > 0.42f) {
        (elbow.position.y / h).coerceIn(0.1f, 0.98f)
      } else {
        (wy + 0.36f).coerceIn(0.2f, 0.98f)
      }

    val hx =
      when {
        index != null && pinky != null ->
          (((index.position.x + pinky.position.x) * 0.5f) / w).coerceIn(0.05f, 0.95f)
        index != null -> (index.position.x / w).coerceIn(0.05f, 0.95f)
        else -> (wx + (wx - ex) * 0.45f).coerceIn(0.05f, 0.95f)
      }
    val hy =
      when {
        index != null && pinky != null ->
          (((index.position.y + pinky.position.y) * 0.5f) / h).coerceIn(0.05f, 0.95f)
        index != null -> (index.position.y / h).coerceIn(0.05f, 0.95f)
        else -> (wy + (wy - ey) * 0.45f).coerceIn(0.05f, 0.95f)
      }

    val forearmLen = hypot(wx - ex, wy - ey).coerceAtLeast(0.14f)
    val forearmAngle = atan2(wx - ex, -(wy - ey))
    val handAngle = atan2(hx - wx, -(hy - wy))
    val bend = sin(handAngle - forearmAngle).coerceIn(-0.6f, 0.6f)

    val handWidth =
      if (index != null && pinky != null) {
        hypot((index.position.x - pinky.position.x) / w, (index.position.y - pinky.position.y) / h)
          .coerceIn(0.14f, 0.42f)
      } else {
        (forearmLen * 0.48f).coerceIn(0.16f, 0.38f)
      }

    val isDorsal =
      if (thumb != null && pinky != null) {
        val cross =
          (thumb.position.x - wrist.position.x) * (pinky.position.y - wrist.position.y) -
            (thumb.position.y - wrist.position.y) * (pinky.position.x - wrist.position.x)
        if (useRight) cross > 0f else cross < 0f
      } else {
        true
      }

    return HandArmTrackingState(
      isDetected = true,
      detectionSource = "ML Kit Deep Pose + CV",
      confidence = bestLikelihood.coerceIn(0.58f, 0.99f),
      elbowNormX = ex,
      elbowNormY = ey,
      wristNormX = wx,
      wristNormY = wy,
      handNormX = hx,
      handNormY = hy,
      forearmWidthNorm = (handWidth * 1.15f).coerceIn(0.16f, 0.42f),
      axisAngleRad = forearmAngle,
      bendFactor = bend,
      isDorsalView = isDorsal,
    )
  }

  fun close() {
    poseDetector.close()
  }

  private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

  private fun lerpAngle(a: Float, b: Float, t: Float): Float {
    var diff = (b - a) % (2f * PI.toFloat())
    if (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
    if (diff < -PI.toFloat()) diff += 2f * PI.toFloat()
    return a + diff * t
  }
}
