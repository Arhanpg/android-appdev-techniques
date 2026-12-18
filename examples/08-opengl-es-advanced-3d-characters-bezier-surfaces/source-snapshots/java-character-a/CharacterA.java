package com.bennyplo.designgraphicswithopengl;

import android.opengl.GLES32;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

public class CharacterA {
    private final String vertexShaderCode =
            "attribute vec3 aVertexPosition;" +
            "attribute vec4 aVertexColor;" +
            "uniform mat4 uMVPMatrix;" +
            "varying vec4 vColor;" +
            "void main() {" +
            "  gl_Position = uMVPMatrix * vec4(aVertexPosition, 1.0);" +
            "  vColor = aVertexColor;" +
            "}";

    private final String fragmentShaderCode =
            "precision mediump float;" +
            "varying vec4 vColor;" +
            "void main() {" +
            "  gl_FragColor = vColor;" +
            "}";

    private final FloatBuffer vertexBuffer, colorBuffer;
    private final IntBuffer indexBuffer;
    private final int mProgram;
    private int mPositionHandle, mColorHandle;
    private int mMVPMatrixHandle;

    static final int COORDS_PER_VERTEX = 3;
    static final int COLOR_PER_VERTEX = 4;

    private final int vertexStride = COORDS_PER_VERTEX * 4;
    private final int colorStride = COLOR_PER_VERTEX * 4;
    private int vertexCount;

    float CharAVertex[] = {
        -0.2f,  1.0f, -0.3f,
        -0.2f,  1.0f,  0.3f,
         0.2f,  1.0f, -0.3f,
         0.2f,  1.0f,  0.3f,
        -1.0f, -1.0f, -0.5f,
        -1.0f, -1.0f,  0.5f,
        -0.6f, -1.0f, -0.5f,
        -0.6f, -1.0f,  0.5f,
         0.6f, -1.0f,  0.5f,
         0.6f, -1.0f, -0.5f,
         1.0f, -1.0f,  0.5f,
         1.0f, -1.0f, -0.5f,
         0.0f,  0.8f,  0.3f,
         0.0f,  0.8f, -0.3f,
         0.25f, 0.1f,  0.382f,
         0.25f, 0.1f, -0.382f,
        -0.25f, 0.1f,  0.382f,
        -0.25f, 0.1f, -0.382f,
         0.32f, -0.1f,  0.41f,
         0.32f, -0.1f, -0.41f,
        -0.32f, -0.1f,  0.41f,
        -0.32f, -0.1f, -0.41f
    };

    static int CharIndex[] = {
        0,1,2, 2,3,1,
        0,4,5, 5,1,0,
        4,5,6, 6,7,5,
        1,5,7, 7,3,1,
        0,4,6, 6,2,0,
        3,10,11, 11,3,2,
        8,9,10, 10,11,9,
        3,10,8, 8,3,1,
        2,11,9, 9,2,0,
        12,13,6, 6,7,12,
        12,8,9, 9,13,12,
        14,15,16, 16,17,15,
        19,18,20, 20,21,19,
        14,18,20, 20,16,14,
        15,19,21, 21,17,15
    };

    static float CharAColor[] = {
        0f,0f,1f,1f,  0f,0f,1f,1f,
        0f,0f,1f,1f,  0f,0f,1f,1f,
        0f,1f,0f,1f,  0f,1f,0f,1f,
        0f,1f,0f,1f,  0f,1f,0f,1f,
        0f,1f,0f,1f,  0f,1f,0f,1f,
        0f,1f,0f,1f,  0f,1f,0f,1f,
        0f,0f,1f,1f,  0f,0f,1f,1f,
        0f,0f,1f,1f,  0f,0f,1f,1f,
        0f,0f,1f,1f,  0f,0f,1f,1f,
        0f,1f,0f,1f,  0f,1f,0f,1f,
        0f,1f,0f,1f,  0f,1f,0f,1f
    };

    public CharacterA() {
        ByteBuffer bb = ByteBuffer.allocateDirect(CharAVertex.length * 4);
        bb.order(ByteOrder.nativeOrder());
        vertexBuffer = bb.asFloatBuffer();
        vertexBuffer.put(CharAVertex);
        vertexBuffer.position(0);
        vertexCount = CharAVertex.length / COORDS_PER_VERTEX;

        ByteBuffer cb = ByteBuffer.allocateDirect(CharAColor.length * 4);
        cb.order(ByteOrder.nativeOrder());
        colorBuffer = cb.asFloatBuffer();
        colorBuffer.put(CharAColor);
        colorBuffer.position(0);

        // Snapshot of the uploaded teaching code: heap IntBuffer.
        IntBuffer ib = IntBuffer.allocate(CharIndex.length);
        indexBuffer = ib;
        indexBuffer.put(CharIndex);
        indexBuffer.position(0);

        int vertexShader = MyRenderer.loadShader(GLES32.GL_VERTEX_SHADER, vertexShaderCode);
        int fragmentShader = MyRenderer.loadShader(GLES32.GL_FRAGMENT_SHADER, fragmentShaderCode);

        mProgram = GLES32.glCreateProgram();
        GLES32.glAttachShader(mProgram, vertexShader);
        GLES32.glAttachShader(mProgram, fragmentShader);
        GLES32.glLinkProgram(mProgram);
        GLES32.glUseProgram(mProgram);

        mPositionHandle = GLES32.glGetAttribLocation(mProgram, "aVertexPosition");
        GLES32.glEnableVertexAttribArray(mPositionHandle);
        mColorHandle = GLES32.glGetAttribLocation(mProgram, "aVertexColor");
        GLES32.glEnableVertexAttribArray(mColorHandle);

        GLES32.glVertexAttribPointer(
            mColorHandle, COLOR_PER_VERTEX, GLES32.GL_FLOAT,
            false, colorStride, colorBuffer
        );

        mMVPMatrixHandle = GLES32.glGetUniformLocation(mProgram, "uMVPMatrix");
        MyRenderer.checkGlError("glGetUniformLocation");
    }

    public void draw(float[] mvpMatrix) {
        GLES32.glUseProgram(mProgram);
        GLES32.glUniformMatrix4fv(mMVPMatrixHandle, 1, false, mvpMatrix, 0);
        MyRenderer.checkGlError("glUniformMatrix4fv");

        GLES32.glVertexAttribPointer(
            mPositionHandle, COORDS_PER_VERTEX, GLES32.GL_FLOAT,
            false, vertexStride, vertexBuffer
        );

        // Preserved as uploaded: size=COORDS_PER_VERTEX (3), although RGBA needs 4.
        GLES32.glVertexAttribPointer(
            mColorHandle, COORDS_PER_VERTEX, GLES32.GL_FLOAT,
            false, colorStride, colorBuffer
        );

        GLES32.glDrawElements(
            GLES32.GL_TRIANGLES, CharIndex.length,
            GLES32.GL_UNSIGNED_INT, indexBuffer
        );
    }
}
