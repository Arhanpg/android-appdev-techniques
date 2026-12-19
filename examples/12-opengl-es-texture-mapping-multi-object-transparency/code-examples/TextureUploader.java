package com.example.texturemapping;

import android.graphics.Bitmap;
import android.opengl.GLES20;
import android.opengl.GLUtils;

/**
 * Uploads a decoded Bitmap to a 2D OpenGL ES texture.
 *
 * GLES methods must run on a thread with the intended EGL context current,
 * normally GLSurfaceView's GL thread. Decode images before calling this class.
 */
public final class TextureUploader {
    private TextureUploader() { }

    /**
     * Uses ES 2.0-friendly non-mipmap filtering and clamp-to-edge wrapping.
     * The caller retains ownership of the Bitmap.
     */
    public static int uploadLinearClamped(Bitmap bitmap) {
        if (bitmap == null || bitmap.isRecycled()) {
            throw new IllegalArgumentException("bitmap must be non-null and available");
        }

        int[] textureIds = new int[1];
        GLES20.glGenTextures(1, textureIds, 0);
        if (textureIds[0] == 0) {
            throw new IllegalStateException("glGenTextures did not return a valid texture");
        }

        int textureId = textureIds[0];
        boolean uploaded = false;

        try {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,
                    GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,
                    GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,
                    GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,
                    GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);

            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0);
            uploaded = true;
            return textureId;
        } finally {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0);
            if (!uploaded) {
                GLES20.glDeleteTextures(1, textureIds, 0);
            }
        }
    }

    /** Delete an old texture ID on the GL thread. */
    public static void deleteTexture(int textureId) {
        if (textureId != 0) {
            GLES20.glDeleteTextures(1, new int[] { textureId }, 0);
        }
    }
}
