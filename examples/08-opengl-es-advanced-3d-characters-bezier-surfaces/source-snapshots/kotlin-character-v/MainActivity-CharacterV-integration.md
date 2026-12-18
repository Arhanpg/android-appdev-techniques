# Kotlin MainActivity integration — Character V

The uploaded Test2 application has a larger MainActivity because it hosts multiple graphics demonstrations. The relevant method is `setupHomeCharacterVSection()`; the full Activity is intentionally not copied into this module because it also contains unrelated screens and controls.

## View binding

The Activity obtains the OpenGL surface and its controls from the Character V layout:

~~~kotlin
openGLCharacterVSurfaceView =
    layoutHomeCharacterV.findViewById(R.id.openGLCharacterVSurfaceView)

btnResetCharVRot =
    layoutHomeCharacterV.findViewById(R.id.btnResetCharVRot)

btnCharVAutoSpin =
    layoutHomeCharacterV.findViewById(R.id.btnCharVAutoSpin)

sbRotXCharV = layoutHomeCharacterV.findViewById(R.id.sbRotXCharV)
sbRotYCharV = layoutHomeCharacterV.findViewById(R.id.sbRotYCharV)
sbRotZCharV = layoutHomeCharacterV.findViewById(R.id.sbRotZCharV)
sbCharVScale = layoutHomeCharacterV.findViewById(R.id.sbCharVScale)
~~~

This is Android View binding, not an OpenGL operation. The Activity locates widgets, then forwards user intent to the renderer.

## Reset and auto-spin

The reset listener calls the surface view's reset method, resets the seek-bar positions, and updates the button label. The renderer returns to the assignment orientation:

- X = −25 degrees
- Y = 30 degrees
- Z = 0 degrees
- scale = 0.35
- auto-rotation = off

The auto-spin listener toggles the renderer's Boolean flag through `setAutoRotate()`. The render callback increments the Y rotation while that flag is true.

## Seek-bar mapping

The uploaded Activity maps rotation progress to degrees using:

~~~kotlin
val angle = progress - 180f
openGLCharacterVSurfaceView.renderer.rotX = angle
~~~

The same mapping is used for X, Y and Z. A progress value of 155 therefore means −25 degrees; 210 means +30 degrees.

Scale is mapped as:

~~~kotlin
val scale = (progress.coerceAtLeast(5)) / 100f
openGLCharacterVSurfaceView.renderer.scaleFactor = scale
~~~

The lower bound prevents a zero scale, which would collapse the model to a point.

## Threading note

These listeners update mutable renderer properties from the UI thread while the renderer reads them on the GL thread. For a robust implementation, forward these changes with `openGLCharacterVSurfaceView.queueEvent { ... }` or use a documented thread-safe state handoff. Keep all GLES calls inside the GL thread.
