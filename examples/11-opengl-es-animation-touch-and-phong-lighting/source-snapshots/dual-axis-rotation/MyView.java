package com.bennyplo.designgraphicswithopenglrotateobject;

import android.content.Context;
import android.opengl.GLSurfaceView;

import java.util.Timer;
import java.util.TimerTask;

public class MyView extends GLSurfaceView {
    private final MyRenderer mRenderer;
    private Timer timer;
    public MyView(Context context) {
        super(context);
        setEGLContextClientVersion(2);// Create an OpenGL ES 2.0 context.
        mRenderer = new MyRenderer();// Set the Renderer for drawing on the GLSurfaceView
        setRenderer(mRenderer);
        // Render the view only when there is a change in the drawing data
        setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
        timer = new Timer();
        final MyView thisview = this;
        TimerTask task = new TimerTask() {
            float pxangle = 0;
            float pyangle = 90;

            @Override
            public void run() {
                pyangle += 1;//spining about the y-axis
                if (pyangle >= 360) pyangle = 0;
                pxangle++;//rotate about the x-axis
                if (pxangle >= 360) pxangle = 0;

                mRenderer.setXAngle(pxangle); //spining about the x-axis
                mRenderer.setYAngle(pyangle); //spining about the y-axis
                requestRender();

            }
        };
        timer.scheduleAtFixedRate(task, 0, 10);//trigger the timer every 10ms
    }
}