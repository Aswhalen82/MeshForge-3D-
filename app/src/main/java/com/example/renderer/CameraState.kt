package com.example.renderer

import android.opengl.Matrix
import kotlin.math.cos
import kotlin.math.sin

enum class CameraPreset(val label: String, val yawDeg: Float, val pitchDeg: Float) {
    ISO("Iso", 38f, 26f),
    FRONT("Front", 0f, 0f),
    RIGHT("Right", 90f, 0f),
    BACK("Back", 180f, 0f),
    LEFT("Left", -90f, 0f),
    TOP("Top", 0f, 86f)
}

data class CameraSnapshot(
    val yawDeg: Float = 38f,
    val pitchDeg: Float = 26f,
    val distance: Float = 5.4f,
    val targetX: Float = 0f,
    val targetY: Float = 0.85f,
    val targetZ: Float = 0f
)

/**
 * Thread-safe turntable orbit camera with smooth preset transitions, pan, zoom, and auto-turntable.
 */
class OrbitCamera {
    @Volatile var yawDeg: Float = 38f
        private set
    @Volatile var pitchDeg: Float = 26f
        private set
    @Volatile var distance: Float = 5.4f
        private set
    @Volatile var targetX: Float = 0f
        private set
    @Volatile var targetY: Float = 0.85f
        private set
    @Volatile var targetZ: Float = 0f
        private set

    private var desiredYaw: Float = yawDeg
    private var desiredPitch: Float = pitchDeg
    private var desiredDistance: Float = distance
    private var desiredTargetX: Float = targetX
    private var desiredTargetY: Float = targetY
    private var desiredTargetZ: Float = targetZ

    @Synchronized
    fun orbit(deltaYawDeg: Float, deltaPitchDeg: Float) {
        desiredYaw += deltaYawDeg
        desiredPitch = (desiredPitch + deltaPitchDeg).coerceIn(-88f, 88f)
        yawDeg = desiredYaw
        pitchDeg = desiredPitch
    }

    @Synchronized
    fun zoom(scaleFactor: Float) {
        if (scaleFactor <= 0.01f) return
        desiredDistance = (desiredDistance / scaleFactor).coerceIn(1.2f, 28f)
        distance = desiredDistance
    }

    @Synchronized
    fun pan(deltaRight: Float, deltaUp: Float) {
        val yawRad = Math.toRadians(yawDeg.toDouble())
        val pitchRad = Math.toRadians(pitchDeg.toDouble())

        // Camera right vector on XZ plane
        val rightX = cos(yawRad).toFloat()
        val rightZ = -sin(yawRad).toFloat()

        // Camera up vector perpendicular to view direction
        val upX = (-sin(yawRad) * sin(pitchRad)).toFloat()
        val upY = cos(pitchRad).toFloat()
        val upZ = (-cos(yawRad) * sin(pitchRad)).toFloat()

        val scale = distance * 0.0018f
        desiredTargetX += (rightX * deltaRight + upX * deltaUp) * scale
        desiredTargetY += (upY * deltaUp) * scale
        desiredTargetZ += (rightZ * deltaRight + upZ * deltaUp) * scale

        targetX = desiredTargetX
        targetY = desiredTargetY
        targetZ = desiredTargetZ
    }

    @Synchronized
    fun applyPreset(preset: CameraPreset) {
        desiredYaw = preset.yawDeg
        desiredPitch = preset.pitchDeg
    }

    @Synchronized
    fun focusOn(cx: Float, cy: Float, cz: Float, radius: Float) {
        desiredTargetX = cx
        desiredTargetY = cy
        desiredTargetZ = cz
        desiredDistance = (radius * 2.75f).coerceIn(2.6f, 16f)
    }

    @Synchronized
    fun reset() {
        desiredYaw = CameraPreset.ISO.yawDeg
        desiredPitch = CameraPreset.ISO.pitchDeg
        desiredDistance = 5.4f
        desiredTargetX = 0f
        desiredTargetY = 0.85f
        desiredTargetZ = 0f
    }

    @Synchronized
    fun step(dtSec: Float, autoRotate: Boolean) {
        if (autoRotate) {
            desiredYaw += dtSec * 26f
        }
        val lerp = (dtSec * 12f).coerceIn(0.05f, 1f)
        yawDeg += (desiredYaw - yawDeg) * lerp
        pitchDeg += (desiredPitch - pitchDeg) * lerp
        distance += (desiredDistance - distance) * lerp
        targetX += (desiredTargetX - targetX) * lerp
        targetY += (desiredTargetY - targetY) * lerp
        targetZ += (desiredTargetZ - targetZ) * lerp
    }

    @Synchronized
    fun computeViewMatrix(outViewMatrix: FloatArray, outEyePos: FloatArray) {
        val yawRad = Math.toRadians(yawDeg.toDouble())
        val pitchRad = Math.toRadians(pitchDeg.toDouble())
        val cosP = cos(pitchRad)
        val eyeX = targetX + (distance * cosP * sin(yawRad)).toFloat()
        val eyeY = targetY + (distance * sin(pitchRad)).toFloat()
        val eyeZ = targetZ + (distance * cosP * cos(yawRad)).toFloat()

        outEyePos[0] = eyeX
        outEyePos[1] = eyeY
        outEyePos[2] = eyeZ

        Matrix.setLookAtM(
            outViewMatrix, 0,
            eyeX, eyeY, eyeZ,
            targetX, targetY, targetZ,
            0f, 1f, 0f
        )
    }

    @Synchronized
    fun snapshot(): CameraSnapshot = CameraSnapshot(
        yawDeg = yawDeg,
        pitchDeg = pitchDeg,
        distance = distance,
        targetX = targetX,
        targetY = targetY,
        targetZ = targetZ
    )
}
