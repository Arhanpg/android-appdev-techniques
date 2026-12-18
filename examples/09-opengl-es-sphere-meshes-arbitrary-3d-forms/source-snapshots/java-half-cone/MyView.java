package com.bennyplo.designgraphicswithopengl;

import android.content.Context;
import android.opengl.GLSurfaceView;

public class MyView extends GLSurfaceView {
    private final MyRenderer mRenderer;

    public MyView(Context context) {
        super(context);
        setEGLContextClientVersion(2);
        mRenderer = new MyRenderer();
        setRenderer(mRenderer);
        setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
    }
}
