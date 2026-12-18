# MainActivity integration — Kotlin HalfCone screen

The uploaded Test2 application integrates the HalfCone example into a larger navigation-based Activity. The full Activity is not copied because most of it belongs to unrelated lessons. The following is the relevant control-to-renderer flow from `setupHomeHalfConeSection()`.

## View and widget binding

~~~kotlin
openGLHalfConeSurfaceView =
    layoutHomeHalfCone.findViewById(R.id.openGLHalfConeSurfaceView)

btnResetConeRot = layoutHomeHalfCone.findViewById(R.id.btnResetConeRot)
btnConeAutoSpin = layoutHomeHalfCone.findViewById(R.id.btnConeAutoSpin)

sbROuter = layoutHomeHalfCone.findViewById(R.id.sbROuter)
sbRInner = layoutHomeHalfCone.findViewById(R.id.sbRInner)
sbRotYCone = layoutHomeHalfCone.findViewById(R.id.sbRotYCone)
sbRotZCone = layoutHomeHalfCone.findViewById(R.id.sbRotZCone)
sbConeScale = layoutHomeHalfCone.findViewById(R.id.sbConeScale)
~~~

The Activity is responsible for locating UI widgets and translating the user's control changes into model parameters.

## Reset and auto-spin

The reset action restores:

- outer radius = 0.60;
- inner radius = 0.35;
- Y rotation = 30 degrees;
- Z rotation = 30 degrees;
- scale = 0.90;
- auto-spin = off.

The auto-spin button flips `renderer.isAutoRotating` using the SurfaceView's `setAutoRotate()` method. In the renderer, the Y angle is incremented by 1.5 degrees per frame while the flag is enabled.

## Radius sliders

The outer-radius slider maps progress to a floating-point radius:

~~~kotlin
val rOut = (progress.coerceAtLeast(10)) / 100f
openGLHalfConeSurfaceView.renderer.halfCone.rOuter = rOut
openGLHalfConeSurfaceView.renderer.halfCone.rebuildBuffers()
~~~

The inner-radius slider uses a lower bound of 0.05 and updates `rInner` in the same way.

This recalculates CPU-side FloatBuffers after each slider change. It is important that the buffer replacement be handed to the GL thread (for example with `queueEvent { ... }`) so the renderer cannot be reading the old buffer while the UI thread replaces the references.

## Rotation and scale sliders

The Y and Z rotation sliders map their progress directly to degrees. Scale maps progress to a positive multiplier:

~~~kotlin
val scale = (progress.coerceAtLeast(10)) / 100f
openGLHalfConeSurfaceView.renderer.scaleFactor = scale
~~~

The minimum value avoids collapsing the model to a zero-sized point.

## Rendering-thread note

The uploaded code writes renderer properties directly from Activity callbacks. This works in a simple demonstration but is not a robust cross-thread handoff. A production implementation should marshal state updates and buffer rebuilds onto the GL thread, and request a render when using `RENDERMODE_WHEN_DIRTY`.
