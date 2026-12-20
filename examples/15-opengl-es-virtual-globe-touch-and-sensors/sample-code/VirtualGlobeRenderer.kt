package com.example.virtualglobe

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Renders the same textured sphere for both touch and sensor input.
 * The renderer owns scene state; callbacks only update that state.
 *
 * This sample uses GLES20 because the GLSurfaceView explicitly requests
 * an OpenGL ES 2.0 context.
 */
class VirtualGlobeRenderer(context: Context) : GLSurfaceView.Renderer {

    private val appContext = context.applicationContext
    private var globe: TexturedLitSphere? = null

    private data class State(
        val touchYaw: Float = 0f,
        val touchPitch: Float = 0f,
        val zoom: Float = 1f,
        val sensorMode: Boolean = false,
        val sensor: GlobeOrientation = GlobeOrientation(0f, 0f, 0f)
    )

    private val stateLock = Any()

    @Volatile
    private var state = State()

    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val modelView = FloatArray(16)
    private val mvp = FloatArray(16)

    fun addTouchRotation(deltaYaw: Float, deltaPitch: Float) {
        synchronized(stateLock) {
            if (state.sensorMode) return

            state = state.copy(
                touchYaw = wrapDegrees(state.touchYaw + deltaYaw),
                touchPitch = (state.touchPitch + deltaPitch).coerceIn(-85f, 85f)
            )
        }
    }

    fun applyZoomFactor(factor: Float) {
        if (!factor.isFinite() || factor <= 0f) return

        synchronized(stateLock) {
            state = state.copy(
                zoom = (state.zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
            )
        }
    }

    fun setSensorModeEnabled(enabled: Boolean) {
        synchronized(stateLock) {
            state = state.copy(sensorMode = enabled)
        }
    }

    fun setSensorOrientation(orientation: GlobeOrientation) {
        synchronized(stateLock) {
            state = state.copy(sensor = orientation)
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.015f, 0.02f, 0.04f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDepthMask(true)

        // A current EGL context is available here. Recreate after context loss.
        globe = TexturedLitSphere(appContext, R.drawable.world)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        if (width <= 0 || height <= 0) return

        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.toFloat()

        Matrix.perspectiveM(
            projection, 0,
            45f, aspect,
            0.1f, 100f
        )
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(
            GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT
        )

        val snapshot = state
        val cameraDistance = BASE_CAMERA_DISTANCE / snapshot.zoom

        Matrix.setLookAtM(
            view, 0,
            0f, 0f, cameraDistance,
            0f, 0f, 0f,
            0f, 1f, 0f
        )

        Matrix.setIdentityM(model, 0)

        if (snapshot.sensorMode) {
            // This order/sign convention is deliberately explicit. Validate
            // each axis on a device; adjust signs if the globe feels inverted.
            Matrix.rotateM(model, 0, snapshot.sensor.azimuthDegrees, 0f, 0f, 1f)
            Matrix.rotateM(model, 0, snapshot.sensor.rollDegrees, 0f, 1f, 0f)
            Matrix.rotateM(model, 0, snapshot.sensor.pitchDegrees, 1f, 0f, 0f)
        } else {
            Matrix.rotateM(model, 0, snapshot.touchYaw, 0f, 1f, 0f)
            Matrix.rotateM(model, 0, snapshot.touchPitch, 1f, 0f, 0f)
        }

        Matrix.multiplyMM(modelView, 0, view, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, projection, 0, modelView, 0)

        globe?.draw(mvp, modelView)
    }

    fun release() {
        // Call from the GL thread when permanently disposing this renderer.
        globe?.release()
        globe = null
    }

    private fun wrapDegrees(value: Float): Float {
        return ((value % 360f) + 360f) % 360f
    }

    companion object {
        private const val BASE_CAMERA_DISTANCE = 6.2f
        private const val MIN_ZOOM = 0.65f
        private const val MAX_ZOOM = 2.2f
    }
}
