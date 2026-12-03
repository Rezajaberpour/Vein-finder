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
  val detectionSource: String = "در انتظار دست...",
  val confidence: Float = 0f,
  val elbowNormX: Float = 0.50f,
  val elbowNormY: Float = 0.92f,
  val wristNormX: Float = 0.50f,
  val wristNormY: Float = 0.52f,
  val handNormX: Float = 0.50f,
  val handNormY: Float = 0.28f,
  val forearmWidthNorm: Float = 0.24f,
  val axisAngleRad: Float = 0f, // 0 = vertical forearm pointing up
  val bendFactor: Float = 0f, // wrist flexion/deviation
  val isDorsalView: Boolean = true,
  val skinMaskFraction: Float = 0f,
  val frameBitmap: Bitmap? = null, // downscaled AR / VR camera frame
  val vesselOverlayBitmap: Bitmap? = null, // CV-enhanced subcutaneous ridge map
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

  // Temporal EMA smoothed state
  private var smoothState = HandArmTrackingState()

  // Reusable pixel buffers to avoid GC pressure
  private var rgbBuffer = IntArray(0)
  private var vesselBuffer = IntArray(0)
  private var greenGrid = IntArray(0)
  private var skinGrid = BooleanArray(0)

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

    // 1. Run fast CV skin/vesselness processing synchronously while ImageProxy buffers are guaranteed open
    processCvFrame(imageProxy, rotationDeg)

    // 2. Kick off non-blocking ML Kit Pose inference if idle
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

    val targetLong = 144
    val targetShort = 108
    val outW = if (rotationDeg == 90 || rotationDeg == 270) targetShort else targetLong
    val outH = if (rotationDeg == 90 || rotationDeg == 270) targetLong else targetShort
    val totalPixels = outW * outH

    if (rgbBuffer.size != totalPixels) {
      rgbBuffer = IntArray(totalPixels)
      vesselBuffer = IntArray(totalPixels)
      greenGrid = IntArray(totalPixels)
      skinGrid = BooleanArray(totalPixels)
    }

    var skinCount = 0
    var sumX = 0f
    var sumY = 0f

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
        // Hemoglobin absorption signal: veins absorb green & blue more than red
        greenGrid[idx] = (r - g).coerceIn(-60, 120) + (255 - g) / 4

        val isSkin = yVal in 42..245 && crVal in 131..176 && cbVal in 75..129
        skinGrid[idx] = isSkin
        if (isSkin) {
          skinCount++
          sumX += ox.toFloat()
          sumY += oy.toFloat()
        }
      }
    }

    // Compute local ridge/vesselness contrast inside skin mask (OpenCV-style top-hat ridge filter)
    for (oy in 1 until outH - 1) {
      for (ox in 1 until outW - 1) {
        val idx = oy * outW + ox
        if (!skinGrid[idx]) {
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
        val alpha = (ridge * 12).coerceIn(0, 210)
        vesselBuffer[idx] =
          if (alpha > 18) AndroidColor.argb(alpha, 0, 229, 255) else 0
      }
    }

    val frameBmp = Bitmap.createBitmap(rgbBuffer, outW, outH, Bitmap.Config.ARGB_8888)
    val vesselBmp = Bitmap.createBitmap(vesselBuffer, outW, outH, Bitmap.Config.ARGB_8888)

    val skinFraction = skinCount.toFloat() / totalPixels.toFloat()

    // Check if ML Kit Pose has fresh arm landmarks (within 900ms)
    val pose = latestPose
    val poseFresh = pose != null && (System.currentTimeMillis() - latestPoseTimestamp) < 900L
    val mlArm = if (poseFresh && pose != null) extractMlKitArm(pose, latestPoseWidth, latestPoseHeight) else null

    val rawTarget =
      if (mlArm != null) {
        mlArm.copy(
          skinMaskFraction = skinFraction,
          frameBitmap = frameBmp,
          vesselOverlayBitmap = vesselBmp,
        )
      } else if (skinFraction > 0.08f && skinCount > 60) {
        // Fallback & close-up hand/wrist tracking via YCrCb Skin PCA
        val cx = sumX / skinCount
        val cy = sumY / skinCount
        var cxx = 0f
        var cyy = 0f
        var cxy = 0f
        for (oy in 0 until outH) {
          for (ox in 0 until outW) {
            if (skinGrid[oy * outW + ox]) {
              val dx = ox - cx
              val dy = oy - cy
              cxx += dx * dx
              cyy += dy * dy
              cxy += dx * dy
            }
          }
        }
        cxx /= skinCount
        cyy /= skinCount
        cxy /= skinCount

        val theta = 0.5f * atan2(2f * cxy, cxx - cyy)
        val trace = cxx + cyy
        val disc = sqrt(((cxx - cyy) * (cxx - cyy) + 4f * cxy * cxy).coerceAtLeast(0f))
        val lambda1 = ((trace + disc) * 0.5f).coerceAtLeast(1f)
        val lambda2 = ((trace - disc) * 0.5f).coerceAtLeast(1f)

        var dirX = cos(theta)
        var dirY = sin(theta)
        // Orient longitudinal axis upward (negative Y in screen space)
        if (dirY > 0f) {
          dirX = -dirX
          dirY = -dirY
        }

        val majorLen = (sqrt(lambda1) * 1.9f).coerceIn(outH * 0.16f, outH * 0.45f)
        val minorWidth = (sqrt(lambda2) * 2.1f).coerceIn(outW * 0.14f, outW * 0.46f)

        val normCx = (cx / outW).coerceIn(0.15f, 0.85f)
        val normCy = (cy / outH).coerceIn(0.15f, 0.85f)

        val elbowX = (normCx - dirX * (majorLen / outW) * 0.9f).coerceIn(0.05f, 0.95f)
        val elbowY = (normCy - dirY * (majorLen / outH) * 0.9f).coerceIn(0.1f, 0.98f)
        val wristX = (normCx + dirX * (majorLen / outW) * 0.1f).coerceIn(0.05f, 0.95f)
        val wristY = (normCy + dirY * (majorLen / outH) * 0.1f).coerceIn(0.1f, 0.95f)
        val handX = (normCx + dirX * (majorLen / outW) * 0.72f).coerceIn(0.05f, 0.95f)
        val handY = (normCy + dirY * (majorLen / outH) * 0.72f).coerceIn(0.05f, 0.90f)

        val axisAngle = atan2(dirX, -dirY)

        HandArmTrackingState(
          isDetected = true,
          detectionSource = "OpenCV Skin-PCA + Vesselness",
          confidence = (skinFraction * 2.1f).coerceIn(0.45f, 0.94f),
          elbowNormX = elbowX,
          elbowNormY = elbowY,
          wristNormX = wristX,
          wristNormY = wristY,
          handNormX = handX,
          handNormY = handY,
          forearmWidthNorm = (minorWidth / outW).coerceIn(0.16f, 0.44f),
          axisAngleRad = axisAngle,
          bendFactor = 0f,
          isDorsalView = true,
          skinMaskFraction = skinFraction,
          frameBitmap = frameBmp,
          vesselOverlayBitmap = vesselBmp,
        )
      } else {
        smoothState.copy(
          isDetected = false,
          detectionSource = "دوربین آماده — دست یا ساعد را در کادر بگیرید",
          confidence = 0f,
          skinMaskFraction = skinFraction,
          frameBitmap = frameBmp,
          vesselOverlayBitmap = vesselBmp,
        )
      }

    // Apply smooth temporal EMA filtering for jitter-free vein tracking
    val alpha = if (rawTarget.isDetected) 0.28f else 0.12f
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
          frameBitmap = rawTarget.frameBitmap,
          vesselOverlayBitmap = rawTarget.vesselOverlayBitmap,
        )
      }

    onTrackingUpdated(smoothState)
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
    if (wrist == null || bestLikelihood < 0.48f) return null

    val wx = (wrist.position.x / w).coerceIn(0.05f, 0.95f)
    val wy = (wrist.position.y / h).coerceIn(0.08f, 0.95f)

    val ex =
      if (elbow != null && elbow.inFrameLikelihood > 0.35f) {
        (elbow.position.x / w).coerceIn(0.02f, 0.98f)
      } else {
        wx
      }
    val ey =
      if (elbow != null && elbow.inFrameLikelihood > 0.35f) {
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

    // Heuristic dorsal vs palmar check using thumb vs pinky lateral ordering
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
      confidence = bestLikelihood.coerceIn(0.5f, 0.99f),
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
