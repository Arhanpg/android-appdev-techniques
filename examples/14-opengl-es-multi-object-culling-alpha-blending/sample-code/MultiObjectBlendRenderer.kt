package com.example.opengl.lesson14

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Two independently transformed objects:
 * - opaque red pyramid rendered first;
 * - semi-transparent blue cube rendered over it.
 *
 * All GL calls happen on the GLSurfaceView renderer thread.
 */
class MultiObjectBlendRenderer : GLSurfaceView.Renderer {
    @Volatile var rotationX = 20f
    @Volatile var rotationY = 30f
    @Volatile var backFaceCullingEnabled = true
    @Volatile var blendingEnabled = true

    private lateinit var pyramid: Pyramid3DObject
    private lateinit var cube: Cube3DObject

    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val modelView = FloatArray(16)
    private val mvp = FloatArray(16)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDepthMask(true)

        pyramid = Pyramid3DObject().also { it.createOnGlThread() }
        cube = Cube3DObject().also { it.createOnGlThread() }

        applyCullingState()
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
        Matrix.setLookAtM(
            view, 0,
            0f, 0f, 7f,
            0f, 0f, 0f,
            0f, 1f, 0f
        )
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        applyCullingState()

        // PASS 1 — opaque geometry. Depth test and depth writes are enabled.
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glDepthMask(true)

        buildMvp(
            x = -0.35f,
            y = 0f,
            z = 0f,
            scale = 0.85f,
            out = mvp
        )
        pyramid.draw(mvp)

        // PASS 2 — transparent geometry. Keep depth testing, but do not allow
        // transparent fragments to become depth blockers for later surfaces.
        if (blendingEnabled) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendEquation(GLES20.GL_FUNC_ADD)
            GLES20.glBlendFunc(
                GLES20.GL_SRC_ALPHA,
                GLES20.GL_ONE_MINUS_SRC_ALPHA
            )
            GLES20.glDepthMask(false)
        } else {
            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glDepthMask(true)
        }

        buildMvp(
            x = 0.35f,
            y = 0f,
            z = 0.15f,
            scale = 0.85f,
            out = mvp
        )
        cube.draw(mvp)

        // Restore state so the next frame / later renderer operations have a
        // predictable baseline.
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun applyCullingState() {
        if (backFaceCullingEnabled) {
            GLES20.glEnable(GLES20.GL_CULL_FACE)
            GLES20.glCullFace(GLES20.GL_BACK)
            GLES20.glFrontFace(GLES20.GL_CCW)
        } else {
            GLES20.glDisable(GLES20.GL_CULL_FACE)
        }
    }

    /**
     * Each call begins from identity. This is important: the pyramid's
     * translation must not accumulate into the cube's model transform.
     */
    private fun buildMvp(
        x: Float,
        y: Float,
        z: Float,
        scale: Float,
        out: FloatArray
    ) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        Matrix.rotateM(model, 0, rotationY, 0f, 1f, 0f)
        Matrix.rotateM(model, 0, rotationX, 1f, 0f, 0f)
        Matrix.scaleM(model, 0, scale, scale, scale)

        Matrix.multiplyMM(modelView, 0, view, 0, model, 0)
        Matrix.multiplyMM(out, 0, projection, 0, modelView, 0)
    }

    fun release() {
        // Call from the GL thread if the owning view is permanently disposed.
        if (::pyramid.isInitialized) pyramid.release()
        if (::cube.isInitialized) cube.release()
    }
}
