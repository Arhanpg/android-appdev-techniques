package com.example.texturemapping;

import android.opengl.GLES20;

/**
 * Small OpenGL ES 2.0 render-state helper for straight-alpha transparent
 * geometry. The caller remains responsible for drawing opaque objects first
 * and sorting transparent objects approximately back-to-front.
 *
 * Keep depth testing enabled. Only depth writes are disabled during the
 * transparent pass so transparent fragments do not block later transparent
 * geometry from contributing.
 */
public final class TransparencyRenderPass {
    private TransparencyRenderPass() { }

    public static void beginOpaquePass() {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glDepthMask(true);
        GLES20.glDisable(GLES20.GL_BLEND);
    }

    public static void beginTransparentPass() {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(
                GLES20.GL_SRC_ALPHA,
                GLES20.GL_ONE_MINUS_SRC_ALPHA
        );
        GLES20.glDepthMask(false);
    }

    public static void endTransparentPass() {
        GLES20.glDepthMask(true);
        GLES20.glDisable(GLES20.GL_BLEND);
    }
}
