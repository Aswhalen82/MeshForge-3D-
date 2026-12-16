package com.example.renderer

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import kotlin.math.hypot

/**
 * Interactive 3D Viewport GLSurfaceView with Blender-style touch navigation:
 * - 1 finger drag: Orbit turntable (or Pan when panMode = true)
 * - 2 finger pinch: Zoom
 * - 2 finger drag: Pan
 * - Single tap: 3D raycast to pick/select part directly in the viewport
 * - Double tap: Smoothly frame / reset camera
 */
@SuppressLint("ViewConstructor")
class ViewportSurfaceView(
    context: Context,
    val camera: OrbitCamera,
    onCameraOrientationChanged: (yawDeg: Float, pitchDeg: Float) -> Unit,
    private val onObjectTapped: (String?) -> Unit,
    private val onDoubleTapReset: () -> Unit
) : GLSurfaceView(context) {

    val viewportRenderer: ViewportRenderer

    @Volatile
    var panToolActive: Boolean = false

    private var prevX = 0f
    private var prevY = 0f
    private var prevMidX = 0f
    private var prevMidY = 0f
    private var isMultiTouch = false
    private var activePointerId = MotionEvent.INVALID_POINTER_ID

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                camera.zoom(detector.scaleFactor)
                return true
            }
        }
    )

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                val hitId = viewportRenderer.pickObjectAt(e.x, e.y)
                if (hitId != null) {
                    onObjectTapped(hitId)
                }
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                onDoubleTapReset()
                return true
            }
        }
    )

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        preserveEGLContextOnPause = true
        viewportRenderer = ViewportRenderer(camera, onCameraOrientationChanged)
        setRenderer(viewportRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)
        scaleDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activePointerId = event.getPointerId(0)
                prevX = event.x
                prevY = event.y
                isMultiTouch = false
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.pointerCount >= 2) {
                    isMultiTouch = true
                    prevMidX = (event.getX(0) + event.getX(1)) * 0.5f
                    prevMidY = (event.getY(0) + event.getY(1)) * 0.5f
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount >= 2) {
                    val midX = (event.getX(0) + event.getX(1)) * 0.5f
                    val midY = (event.getY(0) + event.getY(1)) * 0.5f
                    if (isMultiTouch) {
                        val dx = midX - prevMidX
                        val dy = midY - prevMidY
                        if (hypot(dx.toDouble(), dy.toDouble()) < 220.0) {
                            camera.pan(-dx, dy)
                        }
                    }
                    prevMidX = midX
                    prevMidY = midY
                    isMultiTouch = true
                } else if (!isMultiTouch && event.pointerCount == 1) {
                    val pIdx = event.findPointerIndex(activePointerId).takeIf { it >= 0 } ?: 0
                    val x = event.getX(pIdx)
                    val y = event.getY(pIdx)
                    val dx = x - prevX
                    val dy = y - prevY
                    prevX = x
                    prevY = y
                    if (panToolActive) {
                        camera.pan(-dx, dy)
                    } else {
                        camera.orbit(deltaYawDeg = -dx * 0.42f, deltaPitchDeg = dy * 0.38f)
                    }
                }
            }

            MotionEvent.ACTION_POINTER_UP -> {
                if (event.pointerCount <= 2) {
                    val remainingIdx = if (event.actionIndex == 0) 1 else 0
                    if (remainingIdx < event.pointerCount) {
                        activePointerId = event.getPointerId(remainingIdx)
                        prevX = event.getX(remainingIdx)
                        prevY = event.getY(remainingIdx)
                    }
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                activePointerId = MotionEvent.INVALID_POINTER_ID
                isMultiTouch = false
            }
        }
        return true
    }
}
