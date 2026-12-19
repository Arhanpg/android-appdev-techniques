package com.bennyplo.designgraphicswithopengl;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.GLES20;
import android.opengl.GLUtils;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * Textured four-sided pyramid. Construct and draw only from the GL thread,
 * because the constructor creates GLES objects and uploads the texture.
 */
public final class Pyramid {
    private static final String VERTEX_SHADER =
            "attribute vec3 aVertexPosition;\n" +
            "attribute vec2 aTextureCoordinate;\n" +
            "uniform mat4 uMVPMatrix;\n" +
            "varying vec2 vTextureCoordinate;\n" +
            "void main() {\n" +
            "    gl_Position = uMVPMatrix * vec4(aVertexPosition, 1.0);\n" +
            "    vTextureCoordinate = aTextureCoordinate;\n" +
            "}\n";

    private static final String FRAGMENT_SHADER =
            "precision mediump float;\n" +
            "varying vec2 vTextureCoordinate;\n" +
            "uniform sampler2D uTextureSampler;\n" +
            "void main() {\n" +
            "    gl_FragColor = texture2D(uTextureSampler, vTextureCoordinate);\n" +
            "}\n";

    private final FloatBuffer vertexBuffer;
    private final FloatBuffer textureBuffer;
    private final int program;
    private final int positionHandle;
    private final int textureCoordinateHandle;
    private final int mvpMatrixHandle;
    private final int textureSamplerHandle;
    private final int textureId;

    public Pyramid(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("context must not be null");
        }

        float[] vertices = PyramidMesh.copyVertices();
        float[] uvs = PyramidMesh.copyUvs();

        if (vertices.length / PyramidMesh.COMPONENTS_PER_POSITION
                != uvs.length / PyramidMesh.COMPONENTS_PER_UV) {
            throw new IllegalStateException("Position and UV vertex counts do not match");
        }

        vertexBuffer = createFloatBuffer(vertices);
        textureBuffer = createFloatBuffer(uvs);

        int vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER);
        int fragmentShader;
        try {
            fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER);
        } catch (RuntimeException error) {
            GLES20.glDeleteShader(vertexShader);
            throw error;
        }

        int linkedProgram = GLES20.glCreateProgram();
        if (linkedProgram == 0) {
            GLES20.glDeleteShader(vertexShader);
            GLES20.glDeleteShader(fragmentShader);
            throw new IllegalStateException("Could not create OpenGL shader program");
        }

        GLES20.glAttachShader(linkedProgram, vertexShader);
        GLES20.glAttachShader(linkedProgram, fragmentShader);
        GLES20.glLinkProgram(linkedProgram);

        int[] linkStatus = new int[1];
        GLES20.glGetProgramiv(linkedProgram, GLES20.GL_LINK_STATUS, linkStatus, 0);
        String linkLog = GLES20.glGetProgramInfoLog(linkedProgram);

        GLES20.glDeleteShader(vertexShader);
        GLES20.glDeleteShader(fragmentShader);

        if (linkStatus[0] == 0) {
            GLES20.glDeleteProgram(linkedProgram);
            throw new IllegalStateException("Pyramid program link failed: " + linkLog);
        }

        program = linkedProgram;

        positionHandle = GLES20.glGetAttribLocation(program, "aVertexPosition");
        textureCoordinateHandle =
                GLES20.glGetAttribLocation(program, "aTextureCoordinate");
        mvpMatrixHandle = GLES20.glGetUniformLocation(program, "uMVPMatrix");
        textureSamplerHandle = GLES20.glGetUniformLocation(program, "uTextureSampler");

        if (positionHandle < 0 || textureCoordinateHandle < 0
                || mvpMatrixHandle < 0 || textureSamplerHandle < 0) {
            GLES20.glDeleteProgram(program);
            throw new IllegalStateException(
                    "A required pyramid shader attribute/uniform was not found");
        }

        textureId = loadTexture(context.getApplicationContext(), R.drawable.angkor);
    }

    private static FloatBuffer createFloatBuffer(float[] data) {
        ByteBuffer bytes = ByteBuffer
                .allocateDirect(data.length * Float.BYTES)
                .order(ByteOrder.nativeOrder());

        FloatBuffer buffer = bytes.asFloatBuffer();
        buffer.put(data);
        buffer.position(0);
        return buffer;
    }

    private static int compileShader(int type, String source) {
        int shader = GLES20.glCreateShader(type);
        if (shader == 0) {
            throw new IllegalStateException("Could not create shader type " + type);
        }

        GLES20.glShaderSource(shader, source);
        GLES20.glCompileShader(shader);

        int[] status = new int[1];
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0);

        if (status[0] == 0) {
            String log = GLES20.glGetShaderInfoLog(shader);
            GLES20.glDeleteShader(shader);
            throw new IllegalStateException("Pyramid shader compilation failed: " + log);
        }
        return shader;
    }

    private static int loadTexture(Context context, int resourceId) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;

        Bitmap bitmap = BitmapFactory.decodeResource(
                context.getResources(),
                resourceId,
                options
        );

        if (bitmap == null) {
            throw new IllegalArgumentException(
                    "Could not decode texture resource R.drawable.angkor");
        }

        int[] handles = new int[1];
        GLES20.glGenTextures(1, handles, 0);

        if (handles[0] == 0) {
            bitmap.recycle();
            throw new IllegalStateException("glGenTextures returned texture ID 0");
        }

        boolean uploaded = false;
        try {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, handles[0]);

            // The course sample uses nearest-neighbour texture filtering.
            GLES20.glTexParameteri(
                    GLES20.GL_TEXTURE_2D,
                    GLES20.GL_TEXTURE_MIN_FILTER,
                    GLES20.GL_NEAREST
            );
            GLES20.glTexParameteri(
                    GLES20.GL_TEXTURE_2D,
                    GLES20.GL_TEXTURE_MAG_FILTER,
                    GLES20.GL_NEAREST
            );
            GLES20.glTexParameteri(
                    GLES20.GL_TEXTURE_2D,
                    GLES20.GL_TEXTURE_WRAP_S,
                    GLES20.GL_CLAMP_TO_EDGE
            );
            GLES20.glTexParameteri(
                    GLES20.GL_TEXTURE_2D,
                    GLES20.GL_TEXTURE_WRAP_T,
                    GLES20.GL_CLAMP_TO_EDGE
            );

            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0);
            uploaded = true;
        } finally {
            bitmap.recycle();
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0);
            if (!uploaded) {
                GLES20.glDeleteTextures(1, handles, 0);
            }
        }

        return handles[0];
    }

    public void draw(float[] mvpMatrix) {
        if (mvpMatrix == null || mvpMatrix.length < 16) {
            throw new IllegalArgumentException("mvpMatrix must contain 16 floats");
        }

        GLES20.glUseProgram(program);
        GLES20.glUniformMatrix4fv(mvpMatrixHandle, 1, false, mvpMatrix, 0);

        GLES20.glEnableVertexAttribArray(positionHandle);
        GLES20.glVertexAttribPointer(
                positionHandle,
                PyramidMesh.COMPONENTS_PER_POSITION,
                GLES20.GL_FLOAT,
                false,
                PyramidMesh.COMPONENTS_PER_POSITION * Float.BYTES,
                vertexBuffer
        );

        GLES20.glEnableVertexAttribArray(textureCoordinateHandle);
        GLES20.glVertexAttribPointer(
                textureCoordinateHandle,
                PyramidMesh.COMPONENTS_PER_UV,
                GLES20.GL_FLOAT,
                false,
                PyramidMesh.COMPONENTS_PER_UV * Float.BYTES,
                textureBuffer
        );

        // Bind the image on unit zero, then point the sampler at unit index zero.
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId);
        GLES20.glUniform1i(textureSamplerHandle, 0);

        GLES20.glDrawArrays(
                GLES20.GL_TRIANGLES,
                0,
                PyramidMesh.VERTEX_COUNT
        );

        GLES20.glDisableVertexAttribArray(positionHandle);
        GLES20.glDisableVertexAttribArray(textureCoordinateHandle);
    }
}
