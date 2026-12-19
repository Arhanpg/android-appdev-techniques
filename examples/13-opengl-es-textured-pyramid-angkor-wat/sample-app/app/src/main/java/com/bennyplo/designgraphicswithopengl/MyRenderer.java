package com.bennyplo.designgraphicswithopengl;

import android.content.Context;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.util.Log;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** Owns the pyramid and all model/view/projection transformations. */
public final class MyRenderer implements GLSurfaceView.Renderer {
    private static final String TAG = "PyramidRenderer";

    private final Context applicationContext;
    private final float[] projectionMatrix = new float[16];
    private final float[] viewMatrix = new float[16];
    private final float[] modelMatrix = new float[16];
    private final float[] rotationX = new float[16];
    private final float[] rotationY = new float[16];
    private final float[] combinedRotation = new float[16];
    private final float[] modelViewMatrix = new float[16];
    private final float[] translatedModelMatrix = new float[16];
    private final float[] mvpMatrix = new float[16];

    private Pyramid pyramid;

    public MyRenderer(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("context must not be null");
        }
        applicationContext = context.getApplicationContext();
    }

    @Override
    public void onSurfaceCreated(GL10 unused, EGLConfig config) {
        GLES20.glClearColor(0f, 0f, 0f, 1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glDepthFunc(GLES20.GL_LEQUAL);

        // A current GL context is available here. Recreate GPU resources after
        // context loss as well as during the first surface creation.
        pyramid = new Pyramid(applicationContext);
        checkGlError("onSurfaceCreated");
    }

    @Override
    public void onSurfaceChanged(GL10 unused, int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }

        GLES20.glViewport(0, 0, width, height);
        float aspectRatio = width / (float) height;

        Matrix.frustumM(
                projectionMatrix,
                0,
                -aspectRatio,
                aspectRatio,
                -1f,
                1f,
                1f,
                8f
        );
    }

    @Override
    public void onDrawFrame(GL10 unused) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);

        Matrix.setLookAtM(
                viewMatrix, 0,
                0f, 0f, 1f,
                0f, 0f, 0f,
                0f, 1f, 0f
        );

        Matrix.setRotateM(rotationX, 0, 30f, 1f, 0f, 0f);
        Matrix.setRotateM(rotationY, 0, 30f, 0f, 1f, 0f);

        // Column-vector convention: right-most transform is applied first.
        // This creates Rx * Ry, so Y rotation is applied and then X rotation.
        Matrix.multiplyMM(
                combinedRotation, 0,
                rotationX, 0,
                rotationY, 0
        );

        Matrix.setIdentityM(modelMatrix, 0);
        Matrix.translateM(modelMatrix, 0, 0f, 0f, -3f);
        Matrix.multiplyMM(
                translatedModelMatrix, 0,
                modelMatrix, 0,
                combinedRotation, 0
        );
        System.arraycopy(translatedModelMatrix, 0, modelMatrix, 0, 16);

        Matrix.multiplyMM(
                modelViewMatrix, 0,
                viewMatrix, 0,
                modelMatrix, 0
        );
        Matrix.multiplyMM(
                mvpMatrix, 0,
                projectionMatrix, 0,
                modelViewMatrix, 0
        );

        if (pyramid != null) {
            pyramid.draw(mvpMatrix);
        }

        checkGlError("onDrawFrame");
    }

    private static void checkGlError(String operation) {
        int error;
        while ((error = GLES20.glGetError()) != GLES20.GL_NO_ERROR) {
            Log.e(TAG, operation + ": glError 0x" + Integer.toHexString(error));
        }
    }
}
