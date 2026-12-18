package com.bennyplo.designgraphicswithopengl;

import android.opengl.GLES32;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/** Uploaded Java teaching version of Character V. */
public class CharacterV {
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
    private int mPositionHandle, mColorHandle, mMVPMatrixHandle;
    static final int COORDS_PER_VERTEX = 3;
    static final int COLOR_PER_VERTEX = 4;
    private final int vertexStride = COORDS_PER_VERTEX * 4;
    private final int colorStride = COLOR_PER_VERTEX * 4;

    float CharVVertex[] = {
        -2,2,1,  -1,2,1,  0,0,1,  1,2,1,  2,2,1,  0,-2,1,
        -2,2,-1, -1,2,-1, 0,0,-1, 1,2,-1, 2,2,-1, 0,-2,-1
    };

    static int CharIndex[] = {
        0,1,5, 1,2,5,
        2,3,5, 3,4,5,
        6,7,11, 7,8,11,
        8,9,11, 9,10,11,
        0,1,6, 1,6,7,
        3,4,9, 4,9,10,
        1,7,2, 7,2,8,
        4,5,10, 10,11,5,
        0,6,5, 6,5,11,
        3,9,2, 9,8,2
    };

    static float CharVColor[] = {
        0f,0f,1f,1f, 0f,0f,1f,1f, 0f,0f,1f,1f,
        0f,0f,1f,1f, 0f,0f,1f,1f, 0f,0f,1f,1f,
        0f,1f,1f,1f, 0f,1f,1f,1f, 0f,1f,1f,1f,
        0f,1f,1f,1f, 0f,1f,1f,1f, 0f,1f,1f,1f
    };

    public CharacterV() {
        ByteBuffer bb = ByteBuffer.allocateDirect(CharVVertex.length * 4);
        bb.order(ByteOrder.nativeOrder());
        vertexBuffer = bb.asFloatBuffer();
        vertexBuffer.put(CharVVertex);
        vertexBuffer.position(0);

        ByteBuffer cb = ByteBuffer.allocateDirect(CharVColor.length * 4);
        cb.order(ByteOrder.nativeOrder());
        colorBuffer = cb.asFloatBuffer();
        colorBuffer.put(CharVColor);
        colorBuffer.position(0);

        // Preserved from the uploaded Java source: heap IntBuffer.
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
