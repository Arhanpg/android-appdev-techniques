package com.example.framebuffereffects

import android.opengl.GLES20

/**
 * Coordinates the capture and display stages of an FBO effect.
 *
 * Typical renderer usage:
 *
 *   effects.resize(screenWidth, screenHeight, scale = 0.5f)
 *   effects.beginCapture()
 *   drawScene(reflectionMvp, reflectionModelView)
 *   effects.endCapture()
 *
 *   drawOriginalScene(screenMvp, screenModelView)
 *   effects.drawCapture(
 *       reflectionPlaneMvp,
 *       flipVertically = true,
 *       brightness = 0.8f,
 *       fadeEnabled = true
 *   )
 *
 * All methods must be called on the GLSurfaceView GL thread.
 */
class FramebufferEffectsPipeline {

    private val target = FramebufferTarget()
    private var displayQuad: FramebufferTextureQuad? = null

    private var screenWidth = 0
    private var screenHeight = 0
    private var captureInProgress = false

    /**
     * Call from Renderer.onSurfaceCreated(). The display shader program is
     * tied to the current EGL context and must be recreated after context loss.
     */
    fun initializeGlResources() {
        // onSurfaceCreated() can run after EGL context loss. The old GPU
        // names are already invalid, so forget them without glDelete calls.
        target.forgetLostContext()
        displayQuad = FramebufferTextureQuad()
    }

    /**
     * Call from Renderer.onSurfaceChanged().
     *
     * scale=1 gives a full-resolution capture; scale=0.5 gives half width and
     * half height (one quarter of the pixel count).
     */
    fun resize(
        newScreenWidth: Int,
        newScreenHeight: Int,
        scale: Float = 1f
    ) {
        require(newScreenWidth > 0 && newScreenHeight > 0)
        require(scale.isFinite() && scale > 0f && scale <= 1f)
        check(!captureInProgress) {
            "Do not resize the framebuffer during an active capture pass."
        }

        screenWidth = newScreenWidth
        screenHeight = newScreenHeight

        val targetWidth = (newScreenWidth * scale).toInt().coerceAtLeast(1)
        val targetHeight = (newScreenHeight * scale).toInt().coerceAtLeast(1)

        target.resize(targetWidth, targetHeight)
    }

    /**
     * Bind the off-screen target, set its viewport and clear stale pixels.
     * The caller then draws its scene normally.
     */
    fun beginCapture(
        clearRed: Float = 0f,
        clearGreen: Float = 0f,
        clearBlue: Float = 0f,
        clearAlpha: Float = 0f
    ) {
        check(!captureInProgress) { "A capture pass is already active." }
        check(target.isCreated) { "Call resize() before beginCapture()." }

        target.bindForDrawing()

        GLES20.glClearColor(
            clearRed,
            clearGreen,
            clearBlue,
            clearAlpha
        )
        GLES20.glClear(
            GLES20.GL_COLOR_BUFFER_BIT or
                GLES20.GL_DEPTH_BUFFER_BIT
        )

        captureInProgress = true
    }

    /**
     * Unbind the FBO before sampling its colour texture. The window viewport
     * is restored so the caller can draw the ordinary scene / reflection quad.
     */
    fun endCapture() {
        check(captureInProgress) { "No capture pass is active." }

        target.unbindToScreen(screenWidth, screenHeight)
        captureInProgress = false
    }

    /**
     * Draw the captured colour texture on the quad.
     *
     * Call only after endCapture(), otherwise the app would sample a texture
     * that is attached to the currently active draw framebuffer.
     */
    fun drawCapture(
        mvpMatrix: FloatArray,
        flipVertically: Boolean = false,
        brightness: Float = 1f,
        fadeEnabled: Boolean = false,
        fadeOffset: Float = 0f,
        discardNearBlack: Boolean = false,
        enableBlending: Boolean = true
    ) {
        check(!captureInProgress) {
            "Unbind the FBO with endCapture() before sampling its texture."
        }
        check(target.isCreated) { "Framebuffer target is not ready." }

        val quad = displayQuad
            ?: error("Call initializeGlResources() on the GL thread first.")

        if (enableBlending) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(
                GLES20.GL_SRC_ALPHA,
                GLES20.GL_ONE_MINUS_SRC_ALPHA
            )
            // Keep depth testing on, but do not let the translucent plane
            // prevent later transparent geometry from being drawn.
            GLES20.glDepthMask(false)
        }

        try {
            quad.draw(
                textureId = target.colorTextureId,
                mvpMatrix = mvpMatrix,
                flipVertically = flipVertically,
                brightness = brightness,
                fadeEnabled = fadeEnabled,
                fadeHeight = screenHeight.toFloat(),
                fadeOffset = fadeOffset,
                discardNearBlack = discardNearBlack
            )
        } finally {
            if (enableBlending) {
                GLES20.glDepthMask(true)
                GLES20.glDisable(GLES20.GL_BLEND)
            }
        }
    }

    fun framebufferTextureId(): Int = target.colorTextureId
    fun captureWidth(): Int = target.width
    fun captureHeight(): Int = target.height

    /** Call on the GL thread before permanently disposing this renderer. */
    fun release() {
        check(!captureInProgress) {
            "End the current capture pass before releasing its resources."
        }
        displayQuad?.release()
        displayQuad = null
        target.release()
        screenWidth = 0
        screenHeight = 0
    }
}
