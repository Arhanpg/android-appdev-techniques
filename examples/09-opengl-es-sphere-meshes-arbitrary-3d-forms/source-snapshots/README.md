# Uploaded source snapshots — Java and Kotlin HalfCone examples

These files are copied from the two uploaded archives to preserve the exact implementation context for the lesson. They are companion circle/ring examples; they are not the lecture's latitude/longitude sphere generator or its two-sphere connector.

## Java archive: Design-Graphics-with-OpenGL-HalfCone_rev1.zip

- `java-half-cone/HalfCone.java`: builds circular band patches in four quadrants, using six repeated vertices per angular patch and drawing with `GL_TRIANGLES`.
- `java-half-cone/MyRenderer.java`: configures depth state, view/projection/model transforms and draws the HalfCone object.
- `java-half-cone/MyView.java`: requests an OpenGL ES 2.0 context and uses `RENDERMODE_WHEN_DIRTY`.
- `java-half-cone/MainActivity.java`: installs the GL view as Activity content.

Source review note: the Java HalfCone allocates capacity for 65,536 vertices but does not use the populated `circle_index` to set the draw count. With the supplied 5-degree loops the helper emits 444 vertices; the draw count is set from the array capacity instead. The lecture module explains the impact and correction.

## Kotlin archive: Test2(3).zip

- `kotlin-half-cone/HalfCone.kt`: stores outer/inner circular samples in an interleaved order and draws them using `GL_TRIANGLE_STRIP`.
- `kotlin-half-cone/OpenGLHalfConeRenderer.kt`: GLES20 shader setup, orthographic projection, camera, rotation, scale and draw loop.
- `kotlin-half-cone/OpenGLHalfConeSurfaceView.kt`: GLES2 surface setup, continuous render mode, touch rotation, auto-spin and reset.
- `kotlin-half-cone/HalfConeMathTest.kt`: tests a derived sample count and 30-degree sine/cosine values.

The Kotlin HalfCone produces 146 vertex records at its default 72 segments. It does not use a latitude/longitude sphere grid or an index buffer.

## Integration notes

`kotlin-half-cone/MainActivity-HalfCone-integration.md` records how the uploaded Activity binds the radius/rotation/scale controls and forwards them to the renderer.

`kotlin-half-cone/fragment_opengl_half_cone.xml` preserves the relevant layout structure.

## Scope

The full archives contain many unrelated layouts, app screens, resources, Gradle outputs and generated files. Only the source files needed to understand the geometry and its rendering path are copied here. The original uploaded archives remain the source of truth for the rest of the app.

The independent sphere and connector implementation is in [reference-implementation](../reference-implementation/SphereConnectorMesh.kt). It was written from the lecture's spherical-coordinate equations and the two-sphere/ring-connector method, not copied from the HalfCone sources.
