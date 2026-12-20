package com.example.framebuffereffects

import android.opengl.GLES20

/**
 * GLES20 framebuffer target.
 *
 * Colour is stored in a sampleable RGBA texture. Depth is stored in a
 * renderbuffer because this sample only needs depth testing during capture;
 * it never samples depth in a later shader pass.
 *
 * All methods must be called on the GLSurfaceView GL thread with a current
 * EGL context.
 */
class FramebufferTarget {

    var framebufferId: Int = 0
        private set

    var colorTextureId: Int = 0
        private set

    var depthRenderbufferId: Int = 0
        private set

    var width: Int = 0
        private set

    var height: Int = 0
        private set

    val isCreated: Boolean
        get() = framebufferId != 0 && colorTextureId != 0 &&
            depthRenderbufferId != 0 && width > 0 && height > 0

    /**
     * Allocate or resize the attachments. Call while this target is not
     * currently bound for drawing.
     */
    fun resize(requestedWidth: Int, requestedHeight: Int) {
        require(requestedWidth > 0 && requestedHeight > 0) {
            "Framebuffer dimensions must be positive."
        }

        if (isCreated &&
            width == requestedWidth &&
            height == requestedHeight
        ) {
            return
        }

        release()

        val maxTextureSize = IntArray(1)
        GLES20.glGetIntegerv(
            GLES20.GL_MAX_TEXTURE_SIZE,
            maxTextureSize,
            0
        )
        require(
            requestedWidth <= maxTextureSize[0] &&
                requestedHeight <= maxTextureSize[0]
        ) {
            "Requested FBO size exceeds GL_MAX_TEXTURE_SIZE=" +
                maxTextureSize[0]
        }

        val previousFramebuffer = IntArray(1)
        val previousRenderbuffer = IntArray(1)
        val previousTexture2D = IntArray(1)

        GLES20.glGetIntegerv(
            GLES20.GL_FRAMEBUFFER_BINDING,
            previousFramebuffer,
            0
        )
        GLES20.glGetIntegerv(
            GLES20.GL_RENDERBUFFER_BINDING,
            previousRenderbuffer,
            0
        )
        GLES20.glGetIntegerv(
            GLES20.GL_TEXTURE_BINDING_2D,
            previousTexture2D,
            0
        )

        try {
            val textureIds = IntArray(1)
            GLES20.glGenTextures(1, textureIds, 0)
            colorTextureId = textureIds[0]
            check(colorTextureId != 0) { "glGenTextures returned 0." }

            GLES20.glBindTexture(
                GLES20.GL_TEXTURE_2D,
                colorTextureId
            )
            GLES20.glTexParameteri(
                GLES20.GL_TEXTURE_2D,
                GLES20.GL_TEXTURE_MIN_FILTER,
                GLES20.GL_NEAREST
            )
            GLES20.glTexParameteri(
                GLES20.GL_TEXTURE_2D,
                GLES20.GL_TEXTURE_MAG_FILTER,
                GLES20.GL_LINEAR
            )
            GLES20.glTexParameteri(
                GLES20.GL_TEXTURE_2D,
                GLES20.GL_TEXTURE_WRAP_S,
                GLES20.GL_CLAMP_TO_EDGE
            )
            GLES20.glTexParameteri(
                GLES20.GL_TEXTURE_2D,
                GLES20.GL_TEXTURE_WRAP_T,
                GLES20.GL_CLAMP_TO_EDGE
            )
            GLES20.glTexImage2D(
                GLES20.GL_TEXTURE_2D,
                0,
                GLES20.GL_RGBA,
                requestedWidth,
                requestedHeight,
                0,
                GLES20.GL_RGBA,
                GLES20.GL_UNSIGNED_BYTE,
                null
            )

            val renderbufferIds = IntArray(1)
            GLES20.glGenRenderbuffers(1, renderbufferIds, 0)
            depthRenderbufferId = renderbufferIds[0]
            check(depthRenderbufferId != 0) {
                "glGenRenderbuffers returned 0."
            }

            GLES20.glBindRenderbuffer(
                GLES20.GL_RENDERBUFFER,
                depthRenderbufferId
            )
            // GLES20 core uses DEPTH_COMPONENT16. The lecture's
            // DEPTH_COMPONENT24 example uses a higher GLES context.
            GLES20.glRenderbufferStorage(
                GLES20.GL_RENDERBUFFER,
                GLES20.GL_DEPTH_COMPONENT16,
                requestedWidth,
                requestedHeight
            )

            val framebufferIds = IntArray(1)
            GLES20.glGenFramebuffers(1, framebufferIds, 0)
            framebufferId = framebufferIds[0]
            check(framebufferId != 0) {
                "glGenFramebuffers returned 0."
            }

            GLES20.glBindFramebuffer(
                GLES20.GL_FRAMEBUFFER,
                framebufferId
            )
            GLES20.glFramebufferTexture2D(
                GLES20.GL_FRAMEBUFFER,
                GLES20.GL_COLOR_ATTACHMENT0,
                GLES20.GL_TEXTURE_2D,
                colorTextureId,
                0
            )
            GLES20.glFramebufferRenderbuffer(
                GLES20.GL_FRAMEBUFFER,
                GLES20.GL_DEPTH_ATTACHMENT,
                GLES20.GL_RENDERBUFFER,
                depthRenderbufferId
            )

            val status = GLES20.glCheckFramebufferStatus(
                GLES20.GL_FRAMEBUFFER
            )
            check(status == GLES20.GL_FRAMEBUFFER_COMPLETE) {
                "Framebuffer is incomplete. Status=0x" +
                    Integer.toHexString(status)
            }

            width = requestedWidth
            height = requestedHeight
        } catch (error: Throwable) {
            release()
            throw error
        } finally {
            // Restore the caller's bindings; do not leak setup state.
            GLES20.glBindTexture(
                GLES20.GL_TEXTURE_2D,
                previousTexture2D[0]
            )
            GLES20.glBindRenderbuffer(
                GLES20.GL_RENDERBUFFER,
                previousRenderbuffer[0]
            )
            GLES20.glBindFramebuffer(
                GLES20.GL_FRAMEBUFFER,
                previousFramebuffer[0]
            )
        }
    }

    fun bindForDrawing() {
        check(isCreated) { "FramebufferTarget.resize() must succeed first." }

        GLES20.glBindFramebuffer(
            GLES20.GL_FRAMEBUFFER,
            framebufferId
        )
        GLES20.glViewport(0, 0, width, height)
    }

    /**
     * The helper returns to framebuffer zero and restores the window viewport.
     * If the app has a different default render target, bind that target itself.
     */
    fun unbindToScreen(screenWidth: Int, screenHeight: Int) {
        require(screenWidth > 0 && screenHeight > 0)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, screenWidth, screenHeight)
    }

    /**
     * Delete resources on the GL thread, while the owning EGL context is current.
     */
    /**
     * Forget IDs after EGL has already destroyed the old context.
     * Do not call GLES delete functions here: these names belong to the lost
     * context and must not be used in the new one.
     */
    fun forgetLostContext() {
        framebufferId = 0
        depthRenderbufferId = 0
        colorTextureId = 0
        width = 0
        height = 0
    }

    fun release() {
        if (framebufferId != 0) {
            GLES20.glDeleteFramebuffers(
                1,
                intArrayOf(framebufferId),
                0
            )
        }

        if (depthRenderbufferId != 0) {
            GLES20.glDeleteRenderbuffers(
                1,
                intArrayOf(depthRenderbufferId),
                0
            )
        }

        if (colorTextureId != 0) {
            GLES20.glDeleteTextures(
                1,
                intArrayOf(colorTextureId),
                0
            )
        }

        framebufferId = 0
        depthRenderbufferId = 0
        colorTextureId = 0
        width = 0
        height = 0
    }
}
