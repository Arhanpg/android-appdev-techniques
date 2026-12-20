package com.example.stereoview

import com.example.framebuffereffects.FramebufferTarget

/**
 * Owns one colour/depth framebuffer target for each stereo eye.
 *
 * FramebufferTarget is shared with Module 16. Both targets are allocated
 * independently because each eye needs its own colour image and depth data.
 *
 * All methods that call GLES must run on the GLSurfaceView GL thread.
 */
class StereoFramebufferPair {

    private val leftTarget = FramebufferTarget()
    private val rightTarget = FramebufferTarget()

    private var screenWidth = 0
    private var screenHeight = 0

    /**
     * Allocate two targets from the full output surface dimensions.
     * The right eye receives the extra column when screenWidth is odd.
     */
    fun resize(
        newScreenWidth: Int,
        newScreenHeight: Int
    ) {
        require(newScreenWidth >= 2) {
            "Screen width must be at least two pixels for stereo output."
        }
        require(newScreenHeight > 0) {
            "Screen height must be positive."
        }

        val leftWidth = newScreenWidth / 2
        val rightWidth = newScreenWidth - leftWidth

        try {
            leftTarget.resize(leftWidth, newScreenHeight)
            rightTarget.resize(rightWidth, newScreenHeight)
            screenWidth = newScreenWidth
            screenHeight = newScreenHeight
        } catch (error: Throwable) {
            // Do not leave a half-initialised stereo pair.
            leftTarget.release()
            rightTarget.release()
            screenWidth = 0
            screenHeight = 0
            throw error
        }
    }

    /** Bind the requested eye target and set its own viewport. */
    fun bindForDrawing(eye: StereoEye) {
        requireReady()

        when (eye) {
            StereoEye.LEFT -> leftTarget.bindForDrawing()
            StereoEye.RIGHT -> rightTarget.bindForDrawing()
        }
    }

    /**
     * Return to the default framebuffer before compositing the eye textures.
     * The full-screen viewport is restored; the caller then sets each half.
     */
    fun unbindToScreen() {
        requireReady()

        leftTarget.unbindToScreen(
            screenWidth,
            screenHeight
        )
    }

    fun textureId(eye: StereoEye): Int {
        requireReady()

        return when (eye) {
            StereoEye.LEFT -> leftTarget.colorTextureId
            StereoEye.RIGHT -> rightTarget.colorTextureId
        }
    }

    fun eyeWidth(eye: StereoEye): Int {
        requireReady()

        return when (eye) {
            StereoEye.LEFT -> leftTarget.width
            StereoEye.RIGHT -> rightTarget.width
        }
    }

    fun eyeHeight(): Int {
        requireReady()
        return screenHeight
    }

    /**
     * Call from onSurfaceCreated after EGL context loss. The old context's
     * GL names are already invalid, so they must be forgotten, not deleted.
     * Call resize() afterwards to allocate fresh objects in the new context.
     */
    fun forgetLostContext() {
        leftTarget.forgetLostContext()
        rightTarget.forgetLostContext()
        screenWidth = 0
        screenHeight = 0
    }

    /** Permanently delete both eye targets on the current GL thread. */
    fun release() {
        leftTarget.release()
        rightTarget.release()
        screenWidth = 0
        screenHeight = 0
    }

    private fun requireReady() {
        check(
            screenWidth > 0 &&
                screenHeight > 0 &&
                leftTarget.isCreated &&
                rightTarget.isCreated
        ) {
            "Call resize() after creating the EGL context."
        }
    }
}
