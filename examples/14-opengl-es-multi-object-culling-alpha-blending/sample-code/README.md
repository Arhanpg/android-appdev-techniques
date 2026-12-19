# Kotlin GLES20 sample code

These files are a focused reference implementation to copy into an Android app that already provides an Activity and GLSurfaceView.

## Source files

- ColoredMeshObject.kt — reusable colour-mesh object. Each instance compiles and owns its own shader program.
- Cube3DObject.kt — 2 × 2 × 2 cube, blue with alpha 0.55.
- Pyramid3DObject.kt — four-sided red pyramid with outward-wound triangles.
- MultiObjectBlendRenderer.kt — draws the opaque pyramid, then the transparent cube using separate model matrices.
- AlphaCutout.frag — fragment shader for a PNG texture whose background has transparent alpha.
- BlendMath.kt — CPU-side blend and winding equations.
- MultiObjectBlendMathTest.kt — JUnit 4 tests for compositing and winding.

## Integration

1. Copy the Kotlin files into the same package or update their package declarations.
2. Install MultiObjectBlendRenderer on a GLSurfaceView.
3. Call createOnGlThread() only from onSurfaceCreated(), where a current EGL context is available.
4. Keep the supplied alpha value and blend factors together: the cube uses straight alpha and the renderer uses GL_SRC_ALPHA / GL_ONE_MINUS_SRC_ALPHA.
5. The renderer keeps depth testing on. It draws the opaque pyramid first, then disables depth writes while drawing the transparent cube, and restores them afterwards.
6. The back-face culling switch can be disabled if a mesh has not yet been verified for consistent outward winding.

The example uses a coloured cube/pyramid rather than the Gorilla image because the uploaded Test2(5).zip does not include that PNG asset. To use the alpha-cutout shader, add a PNG with a real transparent alpha channel to your app's drawable resources, upload it as a GLES20 texture, pass UVs to the shader and bind it to uTextureSampler.

## State and lifecycle

All shader compilation, GL program creation and draw operations must happen on the GLSurfaceView GL thread. If the EGL context is lost, recreate the objects/programs in onSurfaceCreated(). Call release() on the GL thread when permanently disposing the renderer.

The source is GLES 2.0 compatible. It deliberately avoids GLES32-only calls.
