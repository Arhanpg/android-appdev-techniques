package com.bennyplo.designgraphicswithopengl;

import android.opengl.GLES32;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.util.Log;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** Renderer snapshot from the uploaded Java HalfCone project. */
public class MyRenderer implements GLSurfaceView.Renderer {
    private final float[] mMVPMatrix = new float[16];
    private final float[] mProjectionMatrix = new float[16];
    private final float[] mViewMatrix = new float[16];
    private final float[] mMVMatrix = new float[16];
    private final float[] mModelMatrix = new float[16];
    private HalfCone mhalfcone;

    @Override
    public void onSurfaceCreated(GL10 unused, EGLConfig config) {
        GLES32.glClearColor(0f, 0f, 0f, 1f);
        mhalfcone = new HalfCone();
    }

    public static void checkGlError(String operation) {
        int error = GLES32.glGetError();
        if (error != GLES32.GL_NO_ERROR) {
            Log.e("MyRenderer", operation + ": glError " + error);
        }
    }

    public static int loadShader(int type, String shaderCode) {
        int shader = GLES32.glCreateShader(type);
        GLES32.glShaderSource(shader, shaderCode);
        GLES32.glCompileShader(shader);
        return shader;
    }

    @Override
    public void onSurfaceChanged(GL10 unused, int width, int height) {
        GLES32.glViewport(0, 0, width, height);
        float ratio = (float) width / height;
        Matrix.frustumM(mProjectionMatrix, 0, -ratio, ratio, -1f, 1f, 1f, 8f);
    }

    @Override
    public void onDrawFrame(GL10 unused) {
        float[] rotationX = new float[16];
        float[] rotationY = new float[16];

        GLES32.glClear(GLES32.GL_COLOR_BUFFER_BIT | GLES32.GL_DEPTH_BUFFER_BIT);
        GLES32.glClearDepthf(1f);
        GLES32.glEnable(GLES32.GL_DEPTH_TEST);
        GLES32.glDepthFunc(GLES32.GL_LEQUAL);

        Matrix.setIdentityM(mMVPMatrix, 0);
        Matrix.setIdentityM(mMVMatrix, 0);
        Matrix.setIdentityM(mModelMatrix, 0);

        Matrix.setRotateM(rotationY, 0, 30f, 0f, 1f, 0f);
        Matrix.setRotateM(rotationX, 0, 30f, 1f, 0f, 0f);

        Matrix.setLookAtM(
            mViewMatrix, 0,
            0f, 0f, 1f,
            0f, 0f, 0f,
            0f, 1f, 0f
        );

        Matrix.translateM(mModelMatrix, 0, 0f, 0f, -5f);
        Matrix.multiplyMM(mModelMatrix, 0, mModelMatrix, 0, rotationX, 0);
        Matrix.multiplyMM(mModelMatrix, 0, mModelMatrix, 0, rotationY, 0);

        Matrix.multiplyMM(mMVMatrix, 0, mViewMatrix, 0, mModelMatrix, 0);
        Matrix.multiplyMM(mMVPMatrix, 0, mProjectionMatrix, 0, mMVMatrix, 0);
        mhalfcone.draw(mMVPMatrix);
    }
}
