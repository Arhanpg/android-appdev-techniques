package com.bennyplo.designgraphicswithopengl;

import android.content.Context;
import android.opengl.GLSurfaceView;

/** Requests an OpenGL ES 2.0 context and installs the pyramid renderer. */
public final class MyView extends GLSurfaceView {
    private final MyRenderer renderer;

    public MyView(Context context) {
        super(context);

        setEGLContextClientVersion(2);
        renderer = new MyRenderer(context.getApplicationContext());
        setRenderer(renderer);

        // This example is static: redraw only when the surface needs a frame.
        setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
    }

    public void requestSceneRender() {
        requestRender();
    }
}
