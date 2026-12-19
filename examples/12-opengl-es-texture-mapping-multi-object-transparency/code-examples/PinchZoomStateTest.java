package com.example.texturemapping;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class PinchZoomStateTest {
    private static final float EPS = 1.0e-6f;

    @Test
    public void pinchIncreasesAndDecreasesZoom() {
        PinchZoomState state = new PinchZoomState(0.5f, 4f, 1f);
        assertEquals(2f, state.applyScaleFactor(2f), EPS);
        assertEquals(1f, state.applyScaleFactor(0.5f), EPS);
    }

    @Test
    public void zoomIsClampedToConfiguredBounds() {
        PinchZoomState state = new PinchZoomState(0.5f, 3f, 1f);
        assertEquals(3f, state.applyScaleFactor(100f), EPS);
        assertEquals(0.5f, state.applyScaleFactor(0.001f), EPS);
    }

    @Test
    public void invalidScaleFactorDoesNotChangeState() {
        PinchZoomState state = new PinchZoomState(0.5f, 3f, 1f);
        assertEquals(1f, state.applyScaleFactor(Float.NaN), EPS);
        assertEquals(1f, state.applyScaleFactor(0f), EPS);
        assertEquals(1f, state.getZoomScale(), EPS);
    }

    @Test
    public void resetClampsInitialValue() {
        PinchZoomState state = new PinchZoomState(0.5f, 3f, 1f);
        state.reset(9f);
        assertEquals(3f, state.getZoomScale(), EPS);
    }
}
