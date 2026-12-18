# Uploaded source snapshots

This folder preserves the relevant source files from the supplied course archives. These are reference snapshots, not a claim that every archived implementation is build-ready without changes.

## Java Character A project

Source archive: `Advanced-Android-MOOC-DesignGraphics-master.zip`

- `CharacterA.java`: 22 XYZ records, 15 two-triangle patches, 90 index values and blue/green per-vertex colors.
- `MyRenderer.java`: creates CharacterA in `onSurfaceCreated`, configures depth/projection/view/model matrices and draws it.
- `MyView.java`: requests an ES 2.0 context and uses `RENDERMODE_WHEN_DIRTY`.
- `MainActivity.java`: installs MyView as the Activity content.

The guide identifies the ES 2.0/GLES32/index-type mismatch, heap IntBuffer and color-pointer-width issue. The snapshots preserve the uploaded implementation so the findings can be checked against it.

## Java Character V project

Source archive: `Design-Graphics-with-OpenGL-CharacterV.zip`

- `CharacterV.java`: front/back V geometry, index array, colors and GLES32 draw method.
- `MyRenderer.java`: Java renderer configured to create and draw CharacterV.

This is a separate character example, not the S-curve lesson.

## Kotlin Character V project

Source archive: `Test2(2).zip`

- `CharacterV.kt`: direct FloatBuffer and ShortBuffer data, 12 positions, 54 indices and the draw call.
- `OpenGLCharacterVRenderer.kt`: GLES20 shaders, orthographic projection, camera and model rotations.
- `OpenGLCharacterVSurfaceView.kt`: touch rotation, auto-spin forwarding and reset forwarding.

The Kotlin path requests ES 2.0 and uses direct ShortBuffer data with GL_UNSIGNED_SHORT. This is the internally consistent index-buffer choice described in the guide.

## Scope note

Only the files necessary to study the character geometry and rendering path are copied here. Generated build outputs, Gradle caches, APKs, IDE state and the full unrelated application screens are deliberately excluded.
