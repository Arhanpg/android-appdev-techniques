package com.example.texturemapping;

import android.opengl.GLES20;

/**
 * Binds one texture object to a chosen unit and points a sampler uniform
 * at that unit. Must run on the GL thread with the shader program current.
 *
 * unitIndex is the integer index (0 for GL_TEXTURE0, 1 for GL_TEXTURE1, ...),
 * not the GL_TEXTUREi enum and not the texture object ID.
 */
public final class TextureUnitBinding {
    private TextureUnitBinding() { }

    public static void bind2D(
            int textureId,
            int samplerUniformLocation,
            int unitIndex
    ) {
        if (textureId <= 0) {
            throw new IllegalArgumentException("textureId must be a valid generated texture");
        }
        if (samplerUniformLocation < 0) {
            throw new IllegalArgumentException("sampler uniform was not found in the linked program");
        }
        if (unitIndex < 0) {
            throw new IllegalArgumentException("unitIndex must be non-negative");
        }

        int[] maxUnits = new int[1];
        GLES20.glGetIntegerv(GLES20.GL_MAX_COMBINED_TEXTURE_IMAGE_UNITS, maxUnits, 0);
        if (unitIndex >= maxUnits[0]) {
            throw new IllegalArgumentException("texture unit exceeds GL_MAX_COMBINED_TEXTURE_IMAGE_UNITS");
        }

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unitIndex);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId);
        GLES20.glUniform1i(samplerUniformLocation, unitIndex);
    }
}
