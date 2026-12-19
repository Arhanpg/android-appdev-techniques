package com.example.texturemapping;

/**
 * Bounded pinch-zoom state independent of Android and OpenGL.
 *
 * A factor greater than one zooms in; a factor below one zooms out.
 * The renderer can apply this as model scale or convert it to camera
 * distance, for example cameraDistance = baseDistance / zoomScale.
 */
public final class PinchZoomState {
    private final float minZoom;
    private final float maxZoom;
    private float zoomScale;

    public PinchZoomState(float minZoom, float maxZoom, float initialZoom) {
        if (!isFinite(minZoom) || !isFinite(maxZoom)
                || minZoom <= 0f || maxZoom < minZoom) {
            throw new IllegalArgumentException("zoom bounds must be finite, positive and ordered");
        }
        this.minZoom = minZoom;
        this.maxZoom = maxZoom;
        this.zoomScale = clamp(initialZoom);
    }

    public synchronized float applyScaleFactor(float scaleFactor) {
        if (!isFinite(scaleFactor) || scaleFactor <= 0f) {
            return zoomScale;
        }
        zoomScale = clamp(zoomScale * scaleFactor);
        return zoomScale;
    }

    public synchronized float getZoomScale() {
        return zoomScale;
    }

    public synchronized void reset(float initialZoom) {
        zoomScale = clamp(initialZoom);
    }

    private float clamp(float value) {
        if (!isFinite(value)) {
            return minZoom;
        }
        return Math.max(minZoom, Math.min(maxZoom, value));
    }

    private static boolean isFinite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }
}
