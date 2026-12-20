package com.example.virtualglobe

import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import android.view.ScaleGestureDetector

/**
 * One pointer rotates the globe. Two pointers are handled by ScaleGestureDetector.
 * Pointer IDs are used so a pointer-up cannot silently change the drag identity.
 */
class InteractiveGlobeView(context: Context) : GLSurfaceView(context) {

    val globeRenderer = VirtualGlobeRenderer(context.applicationContext)

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                globeRenderer.applyZoomFactor(detector.scaleFactor)
                requestRender()
                return true
            }
        }
    )

    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var previousX = 0f
    private var previousY = 0f

    private val degreesPerPixel = 0.35f

    init {
        setEGLContextClientVersion(2)
        setRenderer(globeRenderer)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    fun submitSensorOrientation(orientation: GlobeOrientation) {
        // This publishes renderer state only. It performs no GLES calls.
        globeRenderer.setSensorOrientation(orientation)
        requestRender()
    }

    fun setSensorModeEnabled(enabled: Boolean) {
        globeRenderer.setSensorModeEnabled(enabled)
        requestRender()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Feed every event to the scale detector, including pointer-up.
        scaleDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activePointerId = event.getPointerId(0)
                previousX = event.getX(0)
                previousY = event.getY(0)
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                // Keep the active pointer ID, but do not apply drag while two
                // pointers are present. Reset its baseline to avoid a jump
                // when the gesture returns to one pointer.
                val activeIndex = event.findPointerIndex(activePointerId)
                if (activeIndex >= 0) {
                    previousX = event.getX(activeIndex)
                    previousY = event.getY(activeIndex)
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount == 1 &&
                    !scaleDetector.isInProgress &&
                    activePointerId != MotionEvent.INVALID_POINTER_ID
                ) {
                    val pointerIndex = event.findPointerIndex(activePointerId)
                    if (pointerIndex >= 0) {
                        val x = event.getX(pointerIndex)
                        val y = event.getY(pointerIndex)
                        val dx = x - previousX
                        val dy = y - previousY

                        globeRenderer.addTouchRotation(
                            deltaYaw = dx * degreesPerPixel,
                            deltaPitch = dy * degreesPerPixel
                        )
                        requestRender()

                        previousX = x
                        previousY = y
                    }
                }
                return true
            }

            MotionEvent.ACTION_POINTER_UP -> {
                // If the tracked pointer leaves, track the remaining pointer.
                val leavingId = event.getPointerId(event.actionIndex)
                if (leavingId == activePointerId) {
                    val remainingIndex =
                        if (event.actionIndex == 0) 1 else 0

                    if (remainingIndex < event.pointerCount) {
                        activePointerId = event.getPointerId(remainingIndex)
                    } else {
                        activePointerId = MotionEvent.INVALID_POINTER_ID
                    }
                }

                // Whether the departing pointer was active or not, establish
                // a fresh baseline for the pointer that will continue dragging.
                if (activePointerId != MotionEvent.INVALID_POINTER_ID) {
                    val activeIndex = event.findPointerIndex(activePointerId)
                    if (activeIndex >= 0 && activeIndex != event.actionIndex) {
                        previousX = event.getX(activeIndex)
                        previousY = event.getY(activeIndex)
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                activePointerId = MotionEvent.INVALID_POINTER_ID
                return true
            }
        }

        return true
    }
}
