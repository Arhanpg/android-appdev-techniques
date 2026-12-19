package com.bennyplo.designgraphicswithopenglrotateobject;

import android.content.Context;
import android.opengl.GLSurfaceView;
import android.util.AttributeSet;
import android.view.MotionEvent;

/**
 * Recommended touch-driven extension for the uploaded dual-axis MyRenderer.
 *
 * This is an added teaching example, not a file copied from the RotateObject ZIP.
 * It uses a consistent drag mapping and hands renderer mutations to the GL thread.
 */
public class TouchRotationMyView extends GLSurfaceView {
    private static final float TOUCH_SCALE_FACTOR = 180.0f / 320.0f;

    private final MyRenderer renderer;
    private int activePointerId = MotionEvent.INVALID_POINTER_ID;
    private float previousX;
    private float previousY;
    private float rotationX;
    private float rotationY;

    public TouchRotationMyView(Context context) {
        this(context, null);
    }

    public TouchRotationMyView(Context context, AttributeSet attrs) {
        super(context, attrs);

        // The preserved sample uses GLES32 and GL_UNSIGNED_INT element indices.
        // Request ES 3.0 or convert the mesh indices to unsigned 16-bit for ES 2.0.
        setEGLContextClientVersion(3);

        renderer = new MyRenderer();
        setRenderer(renderer);
        setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                activePointerId = event.getPointerId(0);
                previousX = event.getX(0);
                previousY = event.getY(0);
                return true;
            }

            case MotionEvent.ACTION_MOVE: {
                final int pointerIndex = event.findPointerIndex(activePointerId);
                if (pointerIndex < 0) {
                    return true;
                }

                final float currentX = event.getX(pointerIndex);
                final float currentY = event.getY(pointerIndex);
                final float dx = currentX - previousX;
                final float dy = currentY - previousY;

                // Horizontal drag rotates around Y; vertical drag rotates around X.
                rotationY = wrapDegrees(rotationY + dx * TOUCH_SCALE_FACTOR);
                rotationX = wrapDegrees(rotationX + dy * TOUCH_SCALE_FACTOR);

                final float nextX = rotationX;
                final float nextY = rotationY;

                // Renderer state is changed on GLSurfaceView's GL thread.
                queueEvent(() -> {
                    renderer.setXAngle(nextX);
                    renderer.setYAngle(nextY);
                    requestRender();
                });

                previousX = currentX;
                previousY = currentY;
                return true;
            }

            case MotionEvent.ACTION_POINTER_UP: {
                final int liftedPointerId =
                        event.getPointerId(event.getActionIndex());

                if (liftedPointerId == activePointerId) {
                    // Switch to a remaining pointer so the drag does not jump.
                    final int replacementIndex =
                            event.getActionIndex() == 0 ? 1 : 0;

                    if (replacementIndex < event.getPointerCount()) {
                        activePointerId = event.getPointerId(replacementIndex);
                        previousX = event.getX(replacementIndex);
                        previousY = event.getY(replacementIndex);
                    } else {
                        activePointerId = MotionEvent.INVALID_POINTER_ID;
                    }
                }
                return true;
            }

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                activePointerId = MotionEvent.INVALID_POINTER_ID;
                performClick();
                return true;

            default:
                return true;
        }
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private static float wrapDegrees(float angle) {
        float result = angle % 360.0f;
        return result < 0.0f ? result + 360.0f : result;
    }
}
